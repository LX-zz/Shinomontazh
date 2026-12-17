import torch
import dgl
import numpy as np
from fastapi import FastAPI, HTTPException
from dgl.nn import GraphConv
from torch import nn
from datetime import date, timedelta
from pydantic import BaseModel, Field
from threading import Lock

app = FastAPI(title="Shinomontazh AI Forecast")
torch.set_num_threads(1)
WINDOW = 14
# кол-во предидущх дней
HORIZON = 7
# прогноз на 7 дней
EPOCHS = 30
# полные проходы по обучающей выборке
TRAIN_LOCK = Lock()
# запрещает одновременное обучение нескольких моделей

class ForecastModel(nn.Module):
    def __init__(self, features=2, hidden=32, horizon=7):
        super().__init__()
        # три обуч слоя
        self.gcn = GraphConv(features, hidden)
        self.lstm = nn.LSTM(hidden, hidden, batch_first=True)
        self.output = nn.Linear(hidden, horizon * features)
        self.features = features
        self.horizon = horizon

    def forward(self, graph, x):

        batch, steps, features = x.shape
        x = x.reshape(batch * steps, features)
        x = torch.relu(self.gcn(graph, x))
        x = x.reshape(batch, steps, -1)
        x, _ = self.lstm(x)
        x = self.output(x[:, -1])
        return x.reshape(batch, self.horizon, self.features)


class DailyData(BaseModel):
    day: date
    orders: int = Field(ge=0)
    revenue: float = Field(ge=0, allow_inf_nan=False)


class ForecastRequest(BaseModel):
    days: list[DailyData] = Field(max_length=730)


def make_graph():
    src = list(range(WINDOW - 1))
    dst = list(range(1, WINDOW))
    for i in range(7, WINDOW):
        src.append(i - 7)
        dst.append(i)
    graph = dgl.graph((src, dst), num_nodes=WINDOW)
    return dgl.add_self_loop(graph)


@app.get("/health")
def health():
    graph = make_graph()
    model = ForecastModel()
    model.eval()
    with torch.no_grad():
        result = model(graph, torch.ones(1, WINDOW, 2))
    return {
        "status": "ok", "torch": torch.__version__, "dgl": dgl.__version__,
        "model": "GCN + LSTM", "graph_nodes": graph.num_nodes(),
        "graph_edges": graph.num_edges(), "output_shape": list(result.shape)
    }

# обучение нейросети
def fit_model(values):
    torch.manual_seed(42)
    scale = np.maximum(values.max(axis=0), 1.0)
    normalized = values / scale
    xs, ys = [], []
    for i in range(WINDOW, len(values) - HORIZON + 1):
        xs.append(normalized[i-WINDOW:i])
        ys.append(normalized[i:i+HORIZON])
    x = torch.tensor(np.asarray(xs), dtype=torch.float32)
    y = torch.tensor(np.asarray(ys), dtype=torch.float32)
    model = ForecastModel()
    # создание модели оптимизатора и функции потерь
    optimizer = torch.optim.Adam(model.parameters(), lr=0.05)
    criterion = nn.MSELoss()
    # средняя квадратичная ошибка
    graph = make_graph()
    model.train()
    for epoch in range(EPOCHS):
        permutation = torch.randperm(len(x))
        for indexes in permutation.split(32):
            xb = x[indexes]
            yb = y[indexes]
            batch_graph = dgl.batch([graph] * len(indexes))

            optimizer.zero_grad()
            prediction = model(batch_graph, xb)
            # прямое расспространенеи - прогноз
            loss = criterion(prediction, yb)
            # ошибка междуп прогнозом и фактом
            loss.backward()
            # обратное распространение ошибки
            torch.nn.utils.clip_grad_norm_(model.parameters(), 1.0)
            optimizer.step()
            # обновляем веса модели
    return model, scale


def predict(model, scale, values):
    model.eval()
    x = torch.tensor(values[-WINDOW:] / scale, dtype=torch.float32).unsqueeze(0)
    with torch.no_grad():
        result = model(make_graph(), x)
    result = result[0].numpy() * scale
    return np.maximum(result, 0)


# Условная производительность: 25 заказов в день.
DAILY_CAPACITY = 25
HIGH_LOAD_THRESHOLD = 20


def regression_metrics(actual, predicted):
    actual = np.asarray(actual, dtype=np.float64)
    predicted = np.asarray(predicted, dtype=np.float64)
    errors = predicted - actual
    # разница между прогнозомр и фактическими значениями
    mae = np.mean(np.abs(errors), axis=0)
    # средняя абсолютная ошибка
    rmse = np.sqrt(np.mean(errors ** 2, axis=0))
    # корень из средней квадратичной ошибки
    ss_res = np.sum(errors ** 2, axis=0)
    # сумма квадратов ошибки
    ss_tot = np.sum((actual - actual.mean(axis=0)) ** 2, axis=0)
    # сумма квадратов отклонения от среднего значения
    result = {}
    for i, name in enumerate(("orders", "revenue")):
        result[f"mae_{name}"] = round(float(mae[i]), 2)
        result[f"rmse_{name}"] = round(float(rmse[i]), 2)
        # R² не определён, если фактические значения постоянны.
        result[f"r2_{name}"] = (
            round(float(1 - ss_res[i] / ss_tot[i]), 4)
            if ss_tot[i] > 0 else None
            # проверка деления на ноль
        )
    return result


def workload_metrics(actual_orders, predicted_orders):
    actual = np.asarray(actual_orders) >= HIGH_LOAD_THRESHOLD
    # классы загруженности
    predicted = np.asarray(predicted_orders) >= HIGH_LOAD_THRESHOLD
    # определяем предсказанные классы загруженности
    tp = int(np.sum(actual & predicted))
    # истинно положительные
    fp = int(np.sum(~actual & predicted))
    # ложно положительные
    fn = int(np.sum(actual & ~predicted))
    # ложно отрицательные
    tn = int(np.sum(~actual & ~predicted))
    # истинно отрицательные
    denominator = 2 * tp + fp + fn
    return {
        # процент загрузки
        "f1_workload": round(2 * tp / denominator, 4) if denominator else None,
        "precision_workload": round(tp / (tp + fp), 4) if tp + fp else None,
        "recall_workload": round(tp / (tp + fn), 4) if tp + fn else None,
        "tp": tp, "fp": fp, "fn": fn, "tn": tn,
        "positive_days": tp + fn
    }


def workload_fields(orders):
    return {
        # процент заказов в класс
        "workload_percent": round(float(orders) / DAILY_CAPACITY * 100, 1),
        "workload_class": "HIGH" if orders >= HIGH_LOAD_THRESHOLD else "NORMAL"
    }


def train_forecast(days, source):
    days = sorted(days, key=lambda d: d.day)
    for a, b in zip(days, days[1:]):
        if b.day - a.day != timedelta(days=1):
            raise HTTPException(400, "Days must be consecutive")

    active_days = sum(d.orders > 0 for d in days)
    if len(days) < 56 or active_days < 14:
        return {
            "status": "insufficient_data", "source": source,
            "available_days": len(days), "active_days": active_days,
            "required_days": 56, "required_active_days": 14
        }

    values = np.asarray([[d.orders, d.revenue] for d in days], dtype=np.float32)
    # Последние 2 или 4 недели не участвуют в первом обучении.
    validation_days = 28 if len(days) >= 84 else 14
    split = len(values) - validation_days
    train = values[:split]
    test = values[split:]

    with TRAIN_LOCK:
        model, scale = fit_model(train)
        predictions = []
        baselines = []
        # Каждую неделю прогнозируем только из уже доступной истории.
        # Веса и нормализация на проверочном периоде не меняются.
        for start in range(split, len(values), HORIZON):
            history = values[:start]
            predictions.append(predict(model, scale, history))
            baselines.append(history[-HORIZON:])
        validation = np.concatenate(predictions, axis=0)
        baseline = np.concatenate(baselines, axis=0)

        metrics = regression_metrics(test, validation)
        # Мае РМСЕ Р2
        metrics.update(workload_metrics(test[:, 0], validation[:, 0]))
        baseline_metrics = regression_metrics(test, baseline)
        baseline_metrics.update(workload_metrics(test[:, 0], baseline[:, 0]))

        # После оценки обучаем новую модель на всей истории.
        model, scale = fit_model(values)
        forecast = predict(model, scale, values)

    result = []
    for i, row in enumerate(forecast):
        forecast_date = days[-1].day + timedelta(days=i + 1)
        result.append({
            "date": forecast_date.isoformat(),
            "orders": round(float(row[0]), 1),
            "revenue": round(float(row[1]), 2),
            **workload_fields(row[0])
        })

    return {
        "status": "ok", "source": source,
        "model": "DGL GCN + LSTM", "training_days": len(days),
        "epochs": EPOCHS, "validation_days": validation_days,
        "daily_capacity": DAILY_CAPACITY,
        "high_load_threshold": HIGH_LOAD_THRESHOLD,
        **metrics,
        **{f"baseline_{key}": value for key, value in baseline_metrics.items()},
        "total_orders": round(float(forecast[:, 0].sum()), 1),
        "total_revenue": round(float(forecast[:, 1].sum()), 2),
        "history": [
            {"date": d.day.isoformat(), "orders": d.orders, "revenue": d.revenue,
             **workload_fields(d.orders)}
            for d in days[-14:]
        ],
        "forecast": result
    }


@app.post("/forecast")
def forecast_endpoint(data: ForecastRequest):
    return train_forecast(data.days, "historical")


@app.post("/forecast/demo")
def demo_forecast():
    rng = np.random.default_rng(42)
    start = date.today() - timedelta(days=180)
    days = []
    for i in range(180):
        day = start + timedelta(days=i)
        # Будни, выходные, плавный тренд, сезонные колебания и шум.
        weekend = 12 if day.weekday() >= 5 else 0
        season = 2.0 * np.sin(2 * np.pi * i / 60)
        orders = max(0, int(round(
            11 + weekend + i * 0.025 + season + rng.normal(0, 1.5)
        )))
        revenue = orders * max(1000, rng.normal(2500, 300))
        days.append(DailyData(day=day, orders=orders, revenue=round(revenue, 2)))
    return train_forecast(days, "synthetic")
