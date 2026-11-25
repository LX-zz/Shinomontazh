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
            </tr>
          </thead>
          <tbody>
            {result.forecast.map(d =>
              <tr key={d.date}>
                <td>{d.date}</td>
                <td>{num(d.orders)}</td>
                <td>{rub(d.revenue)}</td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      <h3 style={{ marginTop: 24 }}>
        Оценка точности модели (MAE)
      </h3>

      <div className="table-scroll">
        <table>
          <thead>
            <tr>
              <th>Метрика</th>
              <th>DGL + LSTM</th>
              <th>Простой прогноз</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>Ошибка по заказам</td>
              <td>{num(result.mae_orders)}</td>
              <td>{num(result.baseline_mae_orders)}</td>
            </tr>
            <tr>
              <td>Ошибка по стоимости</td>
              <td>{rub(result.mae_revenue)}</td>
              <td>{rub(result.baseline_mae_revenue)}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <p className="small muted">
        Проверка на последних {result.validation_days} днях.
        Чем меньше MAE, тем точнее прогноз.
      </p>
    </>}
  </section>
}
