import React, { useState } from 'react'

const rub = value => Number(value || 0).toLocaleString(
  'ru-RU',
  {
    style: 'currency',
    currency: 'RUB',
    maximumFractionDigits: 0
  }
)

const num = value => Number(value || 0).toLocaleString(
  'ru-RU',
  { maximumFractionDigits: 2 }
)

const score = value => value == null ? '—' : Number(value).toLocaleString(
  'ru-RU', { maximumFractionDigits: 4 }
)

export default function ForecastPanel({ api }) {
  const [result, setResult] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [metric, setMetric] = useState('orders')

  async function run(demo) {
    setBusy(true)
    setError('')
    setResult(null)

    try {
      const data = await api(
        `/api/analytics/forecast?demo=${demo}`
      )
      setResult(data)
    } catch (e) {
      setError(e.message || 'Ошибка прогнозирования')
    } finally {
      setBusy(false)
    }
  }

  const rows = result?.status === 'ok' ? [
    ...result.history.map(
      d => ({ ...d, predicted: false })
    ),
    ...result.forecast.map(
      d => ({ ...d, predicted: true })
    )
  ] : []

  const max = Math.max(
    1, ...rows.map(d => Number(d[metric]))
  )

  return <section className="panel padded"
    style={{ marginBottom: 24 }}>

    <div style={{
      display: 'flex',
      justifyContent: 'space-between',
      alignItems: 'center',
      flexWrap: 'wrap',
      gap: 12
    }}>
      <div>
        <div className="small muted">
          ИСКУССТВЕННЫЙ ИНТЕЛЛЕКТ
        </div>

        <h2>Нейросетевое прогнозирование</h2>

        <p className="muted">
          DGL GraphConv + LSTM · Прогноз на 7 дней
        </p>
      </div>

      <span className="tag">AI / ML</span>
    </div>

    <div className="actions" style={{
      flexWrap: 'wrap',
      marginTop: 16,
      marginBottom: 16
    }}>
      <button className="btn primary"
        disabled={busy}
        onClick={() => run(false)}>
        Прогноз по заказам
      </button>

      <button className="btn ghost"
        disabled={busy}
        onClick={() => run(true)}>
        Демонстрационный прогноз
      </button>
    </div>

    {busy && <div style={{ padding: 24 }}>
      <strong>Обучение нейросети...</strong>
      <p className="muted">
        Построение графа DGL, обучение LSTM,
        проверка точности и расчёт прогноза.
      </p>
      <progress style={{ width: '100%' }}/>
    </div>}

    {error && <p style={{ color: '#dc6262' }}>
      {error}
    </p>}

    {result?.status === 'insufficient_data' &&
      <div style={{
        padding: 20,
        border: '1px solid #b68b46',
        borderRadius: 12
      }}>
        <h3>Недостаточно истории заказов</h3>

        <p>
          Календарных дней:
          {' '}{result.available_days}
          {' из '}{result.required_days}
        </p>

        <p>
          Дней с заказами:
          {' '}{result.active_days}
          {' из '}{result.required_active_days}
        </p>

        <p className="muted">
          Для проверки алгоритма запустите
          демонстрационный прогноз.
        </p>
      </div>
    }

    {result?.status === 'ok' && <>
      <p style={{
        padding: 12,
        borderRadius: 8,
        background: 'rgba(100,130,200,0.12)'
      }}>
        {result.source === 'synthetic'
          ? 'Демонстрационный режим: синтетические данные'
          : 'Источник: история заказов PostgreSQL'}
      </p>

      <div style={{
        display: 'grid',
        gridTemplateColumns:
          'repeat(auto-fit,minmax(180px,1fr))',
        gap: 12,
        margin: '20px 0'
      }}>
        {[
          ['Прогноз заказов', num(result.total_orders)],
          ['Стоимость заказов', rub(result.total_revenue)],
          ['История, дней', result.training_days],
          ['Эпох обучения', result.epochs]
        ].map(([label, value]) =>
          <div key={label} style={{
            padding: 16,
            border: '1px solid rgba(128,128,128,.25)',
            borderRadius: 12
          }}>
            <div className="small muted">{label}</div>
            <strong style={{ fontSize: 25 }}>{value}</strong>
          </div>
        )}
      </div>

      <div className="actions">
        <button className="btn ghost"
          onClick={() => setMetric('orders')}>
          Количество заказов
        </button>

        <button className="btn ghost"
          onClick={() => setMetric('revenue')}>
          Стоимость заказов
        </button>
      </div>

      <h3 style={{ marginTop: 20 }}>
        История и прогноз на 7 дней
      </h3>

      <div className="small muted">
        Серый — история · Синий — прогноз нейросети
      </div>

      <div style={{ overflowX: 'auto' }}>
        <div style={{
          display: 'flex',
          alignItems: 'flex-end',
          gap: 6,
          minWidth: 700,
          padding: '20px 0'
        }}>
          {rows.map(d => <div key={d.date}
            title={`${d.date}: ${metric === 'orders'
              ? num(d.orders) : rub(d.revenue)}`}
            style={{
              flex: 1,
              minWidth: 26,
              textAlign: 'center'
            }}>

            <div style={{
              height: 180,
              display: 'flex',
              alignItems: 'flex-end'
            }}>
              <div style={{
                width: '100%',
                height: `${d[metric] / max * 100}%`,
                background: d.predicted
                  ? '#648cff' : '#89919e',
                borderRadius: '5px 5px 0 0'
              }}/>
            </div>

            <div className="small muted"
              style={{ fontSize: 10, marginTop: 7 }}>
              {d.date.slice(8)}.{d.date.slice(5,7)}
            </div>
          </div>)}
        </div>
      </div>

      <h3>Прогноз по дням</h3>

      <div className="table-scroll">
        <table>
          <thead>
            <tr>
              <th>Дата</th>
              <th>Заказы</th>
              <th>Стоимость</th>
              <th>Загрузка</th>
              <th>Класс загрузки</th>
            </tr>
          </thead>
          <tbody>
            {result.forecast.map(d =>
              <tr key={d.date}>
                <td>{d.date}</td>
                <td>{num(d.orders)}</td>
                <td>{rub(d.revenue)}</td>
                <td>{num(d.workload_percent)}%</td>
                <td style={{ color: d.workload_class === 'HIGH' ? '#dc6262' : undefined }}>
                  {d.workload_class === 'HIGH' ? 'Высокая' : 'Обычная'}
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      <h3 style={{ marginTop: 24 }}>
        Оценка качества модели
      </h3>
      <p className="small muted">
        Проверка на последних {result.validation_days} днях: прогнозы по 7 дней,
        без обучения на проверочном периоде. Простой прогноз — предыдущая неделя.
      </p>
      <div className="table-scroll">
        <table>
          <thead><tr><th>Метрика</th><th>DGL + LSTM</th><th>Простой прогноз</th></tr></thead>
          <tbody>
            {[
              ['MAE — заказы', 'mae_orders', num],
              ['MAE — стоимость', 'mae_revenue', rub],
              ['RMSE — заказы', 'rmse_orders', num],
              ['RMSE — стоимость', 'rmse_revenue', rub],
              ['R² — заказы', 'r2_orders', score],
              ['R² — стоимость', 'r2_revenue', score],
              ['F1 — высокая загруженность', 'f1_workload', score],
              ['Precision', 'precision_workload', score],
              ['Recall', 'recall_workload', score]
            ].map(([label, key, format]) => <tr key={key}>
              <td>{label}</td>
              <td>{result[key] == null ? '—' : format(result[key])}</td>
              <td>{result['baseline_' + key] == null ? '—' : format(result['baseline_' + key])}</td>
            </tr>)}
          </tbody>
        </table>
      </div>
      <h3 style={{ marginTop: 24 }}>Классификация загруженности</h3>
      <p className="small muted">
        Условная производительность: {result.daily_capacity} заказов в день.
        Высокая загрузка: от {result.high_load_threshold} заказов.
        Фактически высокозагруженных дней: {result.positive_days}.
      </p>
      <div className="table-scroll">
        <table>
          <thead><tr><th>Факт / прогноз</th><th>Обычная</th><th>Высокая</th></tr></thead>
          <tbody>
            <tr><th>Обычная</th><td>{result.tn}</td><td>{result.fp}</td></tr>
            <tr><th>Высокая</th><td>{result.fn}</td><td>{result.tp}</td></tr>
          </tbody>
        </table>
      </div>
      <p className="small muted">
        MAE и RMSE: меньше — лучше. R² и F1: ближе к 1 — лучше.
        «—» означает, что метрика не определена. R² может быть отрицательным.
        Загруженность — оценка спроса по числу заказов, а не измерение занятости постов. Класс рассчитывается до округления прогноза.
      </p>
    </>}
  </section>
}
