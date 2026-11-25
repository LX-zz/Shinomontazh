import torch 
# создание и обучение нейросети

import dgl
# работа с графами
from fastapi import FastAPI

from dgl.nn import GraphConv
from torch import nn

app = FastAPI(title="Shinomontazh AI Forecast")

torch.set_num_threads(1)


class ForecastModel(nn.Module):
    def __init__(self, features=2, hidden=32, horizon=7):
        super().__init__()
        # входные данные: features=2 (количество признаков, например, количество заказов и выручка)

        self.gcn = GraphConv(features, hidden)
        self.lstm = nn.LSTM(
            hidden,
            hidden,
            batch_first=True
        )
        # Анализ между днями и прогнозирование на следующие 7 дней, также анализ закномоерностей в данных

        self.output = nn.Linear(
            hidden,
            horizon * features
        )

        # преобразование скрытых данных в прогноз

        self.features = features
        self.horizon = horizon

        # результат прогноза будет иметь форму (batch, horizon, features)

    def forward(self, graph, x):
        batch, steps, features = x.shape

        x = x.reshape(batch * steps, features)
        x = torch.relu(self.gcn(graph, x))
        x = x.reshape(batch, steps, -1)

        x, _ = self.lstm(x)
        x = self.output(x[:, -1])

        return x.reshape(
            batch,
            self.horizon,
            self.features
        )


@app.get("/health")
def health():
    steps = 14

    src = list(range(steps - 1))
    dst = list(range(1, steps))

    for i in range(7, steps):
        src.append(i - 7)
        dst.append(i)

    graph = dgl.graph(
        (src, dst),
        num_nodes=steps
    )

    graph = dgl.add_self_loop(graph)

    model = ForecastModel()
    model.eval()

    with torch.no_grad():
        result = model(
            graph,
            torch.ones(1, steps, 2)
        )

    return {
        "status": "ok",
        "torch": torch.__version__,
        "dgl": dgl.__version__,
        "model": "GCN + LSTM",
        "graph_nodes": graph.num_nodes(),
        "graph_edges": graph.num_edges(),
        "output_shape": list(result.shape)
    }


import numpy as np
# работа с числовыми массивами
from datetime import date, timedelta
from pydantic import BaseModel, Field
# Проверка входных данных
from fastapi import HTTPException
# прием запросов и формирование ответов
from threading import Lock

WINDOW = 14 
# предидущие 14 дней
HORIZON = 7
# следующие 7 дней
EPOCHS = 30
# обучение модели по 30 проходов по данным
TRAIN_LOCK = Lock()


class DailyData(BaseModel):
    day: date
    orders: int = Field(ge=0)
    revenue: float = Field(ge=0, allow_inf_nan=False)


class ForecastRequest(BaseModel):
    days: list[DailyData] = Field(max_length=730)


def make_graph(): 
    # Происходит создание графа, где 1 узел -1 день, ребро между узлами - связь между днями (например, 7 дней назад)
    src = list(range(WINDOW - 1))
    dst = list(range(1, WINDOW))

    for i in range(7, WINDOW):
        src.append(i - 7)
        dst.append(i)

    graph = dgl.graph(
        (src, dst),
        num_nodes=WINDOW
    )

    return dgl.add_self_loop(graph)


def fit_model(values):
    # обучение нейросети
    torch.manual_seed(42)

    scale = np.maximum(
        values.max(axis=0),
        1.0
    )

    normalized = values / scale

    xs, ys = [], []

    for i in range(
        WINDOW,
        len(values) - HORIZON + 1
    ):
        xs.append(normalized[i-WINDOW:i])
        ys.append(normalized[i:i+HORIZON])

    x = torch.tensor(
        np.asarray(xs),
        dtype=torch.float32
    )

    y = torch.tensor(
        np.asarray(ys),
        dtype=torch.float32
    )

    model = ForecastModel()
    optimizer = torch.optim.Adam(
        model.parameters(),
        lr=0.005
    )
    # Адам алгоритм обновления весов нейросети, lr=0.005 - скорость обучения
    # МСЕлос функция, которая учитывает средний квадрат между ошибкой и реальным прогнозом

    criterion = nn.MSELoss()
    graph = make_graph()

    model.train()

    for epoch in range(EPOCHS):
        permutation = torch.randperm(len(x))

        for indexes in permutation.split(32):
            xb = x[indexes]
            yb = y[indexes]

            batch_graph = dgl.batch(
                [graph] * len(indexes)
            )

# Основной принцип оубчения
            optimizer.zero_grad()
# очичищение старых аргуемнтов
            prediction = model(
                batch_graph,
                xb
            )

            loss = criterion(prediction, yb)
            loss.backward()
# сравнение прогноза с реальными данными и вычисление ошибки и также вычисление ошибки по градиенту
            torch.nn.utils.clip_grad_norm_(
                model.parameters(), 1.0
            )
# Получение параметров модели и их нормализация, чтобы избежать взрыва градиентов
            optimizer.step()
# обновляем вес модели
    return model, scale


def predict(model, scale, values):
    model.eval()

    x = torch.tensor(
        values[-WINDOW:] / scale,
        dtype=torch.float32
    ).unsqueeze(0)

    with torch.no_grad():
        result = model(make_graph(), x)

    result = result[0].numpy() * scale

    return np.maximum(result, 0)


def train_forecast(days, source):
    days = sorted(days, key=lambda d: d.day)

    for a, b in zip(days, days[1:]):
        if b.day - a.day != timedelta(days=1):
            raise HTTPException(
                400,
                "Days must be consecutive"
            )

    active_days = sum(d.orders > 0 for d in days)

    if len(days) < 56 or active_days < 14:
        return {
            "status": "insufficient_data",
            "source": source,
            "available_days": len(days),
            "active_days": active_days,
            "required_days": 56,
            "required_active_days": 14
        }

    values = np.asarray([
        [d.orders, d.revenue]
        for d in days
    ], dtype=np.float32)

    train = values[:-HORIZON]
    test = values[-HORIZON:]

    with TRAIN_LOCK:
        model, scale = fit_model(train)

        validation = predict(
            model,
            scale,
            train
        )

        mae = np.mean(
            np.abs(validation - test),
            axis=0
        )

        baseline_mae = np.mean(
            np.abs(train[-HORIZON:] - test),
            axis=0
        )

        model, scale = fit_model(values)

        forecast = predict(
            model,
            scale,
            values
        )

    result = []

    for i, row in enumerate(forecast):
        forecast_date = days[-1].day + timedelta(
            days=i + 1
        )

        result.append({
            "date": forecast_date.isoformat(),
            "orders": round(float(row[0]), 1),
            "revenue": round(float(row[1]), 2)
        })

    return {
        "status": "ok",
        "source": source,
        "model": "DGL GCN + LSTM",
        "training_days": len(days),
        "epochs": EPOCHS,
        "validation_days": HORIZON,
        "mae_orders": round(float(mae[0]), 2),
        "mae_revenue": round(float(mae[1]), 2),
        "baseline_mae_orders": round(
            float(baseline_mae[0]), 2
        ),
        "baseline_mae_revenue": round(
            float(baseline_mae[1]), 2
        ),
        "total_orders": round(
            float(forecast[:, 0].sum()), 1
        ),
        "total_revenue": round(
            float(forecast[:, 1].sum()), 2
        ),
        "history": [
            {
                "date": d.day.isoformat(),
                "orders": d.orders,
                "revenue": d.revenue
            }
            for d in days[-14:]
        ],
        "forecast": result
    }


@app.post("/forecast")
def forecast_endpoint(data: ForecastRequest):
    return train_forecast(
        data.days,
        "historical"
    )


@app.post("/forecast/demo")
def demo_forecast():
    rng = np.random.default_rng(42)

    start = date.today() - timedelta(days=120)
    days = []

    for i in range(120):
        day = start + timedelta(days=i)

        weekend = 7 if day.weekday() >= 5 else 0

        orders = max(
            0,
            int(
                10 + weekend
                + i * 0.04
                + rng.normal(0, 2)
            )
        )

        revenue = orders * max(
            1000,
            rng.normal(2500, 300)
        )

        days.append(DailyData(
            day=day,
            orders=orders,
            revenue=round(revenue, 2)
        ))

    return train_forecast(days, "synthetic")
