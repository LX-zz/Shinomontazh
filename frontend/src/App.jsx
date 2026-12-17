import ForecastPanel from './ForecastPanel.jsx'

function normalizeRuPhone(value) {
  let digits = String(value ?? '').replace(/\D/g, '');
  if (!digits) return '';
  if (digits[0] === '8' || digits[0] === '7') {
    digits = digits.slice(1);
  }
  return '+7' + digits.slice(0, 10);
}

function formatRuPhone(value) {
  const phone = normalizeRuPhone(value);
  if (!phone) return '';
  const d = phone.slice(2);

  return '+7' +
    (d.length ? ' (' + d.slice(0, 3) : '') +
    (d.length >= 3 ? ')' : '') +
    (d.length > 3 ? ' ' + d.slice(3, 6) : '') +
    (d.length > 6 ? '-' + d.slice(6, 8) : '') +
    (d.length > 8 ? '-' + d.slice(8, 10) : '');
}

function isValidRuPhone(value) {
  return /^\+7\d{10}$/.test(value);
}

import { useCallback, useEffect, useMemo, useState } from 'react'
import { api, clearSession, downloadCsv, hasSession, login, logout, queryString, register } from './api'
import './App.css'

const STATUS = { NEW: 'Новый', IN_PROGRESS: 'В работе', DONE: 'Готов', CANCELLED: 'Отменён' }
const ROLE = { VIEWER: 'Просмотр', USER: 'Сотрудник', ADMIN: 'Администратор' }
const money = (value) => new Intl.NumberFormat('ru-RU', { style: 'currency', currency: 'RUB', maximumFractionDigits: 0 }).format(Number(value || 0))
const date = (value) => value ? new Date(value).toLocaleString('ru-RU', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : '—'
const canEdit = (me) => me?.role === 'USER' || me?.role === 'ADMIN'
const isAdmin = (me) => me?.role === 'ADMIN'
const initialOrder = { carBrand: '', carNumber: '', serviceType: 'Шиномонтаж', status: 'NEW', price: '', clientId: '', priority: false }

const paths = {
  dashboard: <><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/></>,
  orders: <><rect x="5" y="4" width="14" height="17" rx="2"/><path d="M9 4V2h6v2M9 10h6M9 14h6M9 18h4"/></>,
  clients: <><circle cx="9" cy="8" r="3"/><path d="M3 21v-2a6 6 0 0 1 12 0v2M17 5a3 3 0 0 1 0 6M19 15a5 5 0 0 1 2 4v2"/></>,
  chart: <><path d="M4 20V10M10 20V4M16 20v-8M22 20v-5M2 20h22"/></>,
  csv: <><path d="M7 3h7l5 5v13H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM14 3v6h5M9 14h6M9 18h6"/></>,
  users: <><circle cx="12" cy="8" r="4"/><path d="M4 21v-2a8 8 0 0 1 16 0v2"/></>,
  audit: <><path d="M12 3a9 9 0 1 0 9 9M12 7v5l3 2M17 3h4v4"/></>,
  settings: <><circle cx="12" cy="12" r="3"/><path d="M19 12a7 7 0 0 0-.1-1l2-1.5-2-3.5-2.3.9a8 8 0 0 0-1.8-1L14.5 3h-4L10 5.9a8 8 0 0 0-1.8 1l-2.3-.9-2 3.5L6 11a8 8 0 0 0 0 2l-2.1 1.5 2 3.5 2.3-.9a8 8 0 0 0 1.8 1l.5 2.9h4l.5-2.9a8 8 0 0 0 1.8-1l2.3.9 2-3.5-2-1.5a7 7 0 0 0 .1-1z"/></>,
  plus: <path d="M12 5v14M5 12h14"/>,
  search: <><circle cx="11" cy="11" r="7"/><path d="m16 16 5 5"/></>,
  arrow: <path d="M5 12h14m-6-6 6 6-6 6"/>,
  logout: <><path d="M9 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h4M16 17l5-5-5-5M21 12H9"/></>,
  close: <path d="M5 5l14 14M19 5 5 19"/>,
  car: <><path d="m5 11 2-5h10l2 5M3 11h18v7H3zM6 18v2M18 18v2"/><circle cx="7" cy="14.5" r="1"/><circle cx="17" cy="14.5" r="1"/></>,
  bolt: <path d="M13 2 4 13h7l-1 9 10-12h-7l0-8z"/>,
  check: <path d="m4 12 5 5L20 6"/>,
  menu: <path d="M4 6h16M4 12h16M4 18h16"/>,
}
function Icon({ name, size = 19 }) { return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name] || paths.dashboard}</svg> }
function Alert({ text, kind = 'error' }) { return text ? <div className={`alert ${kind}`}>{text}</div> : null }
function Spinner() { return <div className="spinner" aria-label="Загрузка" /> }
function Badge({ status }) { return <span className={`status status-${status?.toLowerCase()}`}>{STATUS[status] || status || '—'}</span> }
function Empty({ title = 'Нет данных', subtitle = 'Записи появятся здесь после добавления.' }) { return <div className="empty"><div className="empty-icon"><Icon name="orders" size={27}/></div><h3>{title}</h3><p>{subtitle}</p></div> }
function Modal({ title, onClose, children, wide = false }) {
  return <div className="modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose() }}>
    <section className={`modal ${wide ? 'modal-wide' : ''}`} role="dialog" aria-modal="true" aria-label={title}>
      <div className="modal-head"><h2>{title}</h2><button className="icon-button" onClick={onClose} aria-label="Закрыть"><Icon name="close"/></button></div>
      {children}
    </section>
  </div>
}
function Field({ label, children }) { return <label className="field"><span>{label}</span>{children}</label> }
function PageTitle({ eyebrow, title, subtitle, action }) { return <div className="page-title"><div><span className="eyebrow">{eyebrow}</span><h1>{title}</h1><p>{subtitle}</p></div>{action && <div className="title-actions">{action}</div>}</div> }

function AuthScreen({ onReady }) {
  const [mode, setMode] = useState('login')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  async function submit(event) {
    event.preventDefault();setError('');setBusy(true)
    try { if (mode === 'login') await login(email, password); else await register(email, password); await onReady() }
    catch (e) { setError(e.message) } finally { setBusy(false) }
  }
  return <main className="auth-layout"><section className="auth-brand"><div className="brand-lockup"><div className="brand-mark"><Icon name="car" size={28}/></div><span>ШИНО<span className="brand-accent">МОНТАЖ</span></span></div>
    <div className="auth-brand-copy"><span className="eyebrow light">ЕДИНАЯ СИСТЕМА УПРАВЛЕНИЯ</span><h1>Мастерская<br/>под контролем.</h1><p>Заказы, клиенты, аналитика и команда — в одном рабочем пространстве.</p></div>
    <div className="auth-feature"><span className="auth-feature-icon"><Icon name="bolt"/></span><span>Быстрее обрабатывайте заявки.<br/>Контролируйте каждый заказ.</span></div>
    <div className="auth-orbit orbit-one"/><div className="auth-orbit orbit-two"/>
  </section><section className="auth-panel"><div className="auth-form-wrap"><div className="mobile-brand"><Icon name="car"/> ШИНОМОНТАЖ</div><span className="eyebrow">ДОБРО ПОЖАЛОВАТЬ</span><h2>{mode === 'login' ? 'Вход в систему' : 'Новая учётная запись'}</h2><p className="muted">{mode === 'login' ? 'Введите данные, чтобы продолжить работу.' : 'Создайте аккаунт для просмотра. Администратор сможет назначить права сотрудника.'}</p>
    <div className="auth-tabs"><button className={mode === 'login' ? 'selected' : ''} onClick={() => { setMode('login');setError('') }}>Вход</button><button className={mode === 'register' ? 'selected' : ''} onClick={() => { setMode('register');setError('') }}>Регистрация</button></div>
    <form onSubmit={submit} className="stack"><Field label="Электронная почта"><input type="email" autoComplete="username" required value={email} onChange={e => setEmail(e.target.value)} placeholder="you@example.com" /></Field><Field label="Пароль"><input type="password" autoComplete={mode === 'login' ? 'current-password' : 'new-password'} required minLength={mode === 'register' ? 12 : undefined} value={password} onChange={e => setPassword(e.target.value)} placeholder="Введите пароль" /></Field>
      {mode === 'register' && <p className="form-hint">От 12 символов: заглавная и строчная буквы, цифра и спецсимвол.</p>}
      <Alert text={error}/><button disabled={busy} className="btn primary full" type="submit">{busy ? 'Подождите...' : mode === 'login' ? 'Войти в систему' : 'Создать аккаунт'} <Icon name="arrow" size={18}/></button></form>
    <div className="auth-footer">Шиномонтаж · Контрольная работа №3</div>
  </div></section></main>
}

function Dashboard({ onNavigate }) {
  const [data, setData] = useState(null)
  const [recent, setRecent] = useState([])
  const [error, setError] = useState('')
  useEffect(() => { let active = true; Promise.all([api('/api/analytics/summary'), api('/api/orders/search?size=5&sortBy=createDate&direction=desc')])
    .then(([summary, orders]) => { if (active) { setData(summary);setRecent(orders.content) } })
    .catch(e => { if (active) setError(e.message) }); return () => { active = false } }, [])
  return <><PageTitle eyebrow="ОБЗОР МАСТЕРСКОЙ" title="Панель управления" subtitle="Ключевые показатели и последние заказы." action={<button className="btn primary" onClick={() => onNavigate('orders')}><Icon name="plus"/> Заказы</button>}/><Alert text={error}/>
    {!data ? <Spinner/> : <><div className="stats-grid">
      <Stat label="Всего заказов" value={data.total} icon="orders" tone="blue" hint="За всё время"/>
      <Stat label="Активные" value={data.active} icon="car" tone="green" hint="В текущей работе"/>
      <Stat label="Приоритетные" value={data.priority} icon="bolt" tone="orange" hint="Требуют внимания"/>
      <Stat label="Выручка" value={money(data.totalRevenue)} icon="chart" tone="violet" hint="По выполненным заказам"/>
    </div><div className="two-columns"><section className="panel"><div className="panel-head"><div><h2>Последние заказы</h2><p>Недавняя активность мастерской</p></div><button className="link-button" onClick={() => onNavigate('orders')}>Все заказы <Icon name="arrow" size={15}/></button></div>
      {recent.length ? <div className="table-scroll"><table><thead><tr><th>Автомобиль</th><th>Номер</th><th>Статус</th><th>Стоимость</th></tr></thead><tbody>{recent.map(o => <tr key={o.publicId}><td className="strong">{o.carBrand}</td><td>{o.carNumber}</td><td><Badge status={o.status}/></td><td className="strong">{money(o.price)}</td></tr>)}</tbody></table></div> : <Empty title="Пока нет заказов"/>}
    </section><section className="panel"><div className="panel-head"><div><h2>Статусы заказов</h2><p>Распределение активных заявок</p></div></div><div className="chart-list">{Object.entries(STATUS).map(([key, label]) => <Bar key={key} label={label} value={data.byStatus?.[key] || 0} max={Math.max(1, ...Object.values(data.byStatus || {}))}/>)}</div></section></div></>}
  </>
}
function Stat({ label, value, icon, tone, hint }) { return <div className="stat"><div className="stat-top"><span>{label}</span><div className={`stat-icon ${tone}`}><Icon name={icon}/></div></div><div className="stat-value">{value}</div><div className="stat-hint">{hint}</div></div> }
function Bar({ label, value, max }) { return <div className="bar-item"><div className="bar-label"><span>{label}</span><strong>{value}</strong></div><div className="bar-track"><div className="bar-fill" style={{ width: `${Math.max(0, Math.min(100, (Number(value) / max) * 100))}%` }}/></div></div> }

function OrderForm({ order, clients, onClose, onSaved }) {
  const [form, setForm] = useState(order ? { ...order, price: String(order.price) } : { ...initialOrder, clientId: clients.find(c => c.active)?.id || '' })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  function update(key, value) { setForm(prev => ({ ...prev, [key]: value })) }
  async function submit(event) {
    event.preventDefault();setBusy(true);setError('')
    const body = { carBrand: form.carBrand, carNumber: form.carNumber, serviceType: form.serviceType, price: Number(form.price), clientId: Number(form.clientId), priority: Boolean(form.priority) }
    if (order) { body.status = form.status;body.version = form.version }
    try { await api(order ? `/api/orders/${order.id}` : '/api/orders', { method: order ? 'PUT' : 'POST', body });onSaved() }
    catch (e) { setError(e.message) } finally { setBusy(false) }
  }
  return <Modal title={order ? `Редактирование ${order.orderCode}` : 'Новый заказ'} onClose={onClose}>
    <form onSubmit={submit} className="stack"><div className="form-grid"><Field label="Марка автомобиля"><input required maxLength={40} value={form.carBrand} onChange={e => update('carBrand', e.target.value)} placeholder="Audi"/></Field><Field label="Госномер"><input required maxLength={10} value={form.carNumber} onChange={e => update('carNumber', e.target.value)} placeholder="А123АА777"/></Field></div>
      <Field label="Услуга"><input required maxLength={20} value={form.serviceType} onChange={e => update('serviceType', e.target.value)} placeholder="Шиномонтаж"/></Field>
      <div className="form-grid"><Field label="Клиент"><select required value={form.clientId} onChange={e => update('clientId', e.target.value)}><option value="">Выберите клиента</option>{clients.filter(c => c.active || c.id === Number(form.clientId)).map(c => <option key={c.id} value={c.id}>{c.fullName} · #{c.id}</option>)}</select></Field><Field label="Стоимость, ₽"><input type="number" required min="0" step="0.01" value={form.price} onChange={e => update('price', e.target.value)}/></Field></div>
      {order && <Field label="Статус"><select value={form.status} onChange={e => update('status', e.target.value)}>{Object.entries(STATUS).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></Field>}
      <label className="checkbox-row"><input type="checkbox" checked={form.priority} onChange={e => update('priority', e.target.checked)}/> Приоритетный заказ</label>
      <Alert text={error}/><div className="modal-actions"><button type="button" className="btn ghost" onClick={onClose}>Отмена</button><button disabled={busy} className="btn primary" type="submit">{busy ? 'Сохраняем...' : 'Сохранить'}</button></div>
    </form>
  </Modal>
}
function Notes({ order, me, onClose }) {
  const [items, setItems] = useState([])
  const [body, setBody] = useState('')
  const [pinned, setPinned] = useState(false)
  const [error, setError] = useState('')
  const base = `/api/orders/uuid/${order.publicId}/notes`
  const reload = useCallback(async () => { try { setItems(await api(base));setError('') } catch(e) { setError(e.message) } }, [base])
  useEffect(() => { reload() }, [reload])
  async function add(event) { event.preventDefault();try { await api(base, { method: 'POST', body: { body, pinned } });setBody('');setPinned(false);await reload() } catch(e) { setError(e.message) } }
  async function remove(id) { if (!window.confirm('Удалить заметку?')) return;try { await api(`${base}/${id}`, { method: 'DELETE' });await reload() } catch(e) { setError(e.message) } }
  async function edit(note) { const updated = window.prompt('Текст заметки', note.body);if (updated === null) return;try { await api(`${base}/${note.id}`, { method: 'PUT', body: { body: updated, pinned: note.pinned } });await reload() } catch(e) { setError(e.message) } }
  return <Modal title={`Заметки · ${order.orderCode}`} onClose={onClose} wide><Alert text={error}/>
    {canEdit(me) && <form onSubmit={add} className="stack"><Field label="Новая заметка"><textarea required maxLength={2000} rows={3} value={body} onChange={e => setBody(e.target.value)} placeholder="Комментарий к заказу..."/></Field><div className="between"><label className="checkbox-row"><input type="checkbox" checked={pinned} onChange={e => setPinned(e.target.checked)}/> Закрепить</label><button className="btn primary" type="submit">Добавить заметку</button></div></form>}
    <div className="notes-list">{items.length ? items.map(n => <article className="note" key={n.id}><div className="note-head"><strong>{n.authorEmail}</strong><span>{n.pinned && 'Закреплено · '}{date(n.createdAt)}</span></div><p>{n.body}</p>{canEdit(me) && (n.authorUserId === me.id || isAdmin(me)) && <div className="note-actions"><button onClick={() => edit(n)}>Изменить</button><button onClick={() => remove(n.id)}>Удалить</button></div>}</article>) : <Empty title="Заметок пока нет"/>}</div>
  </Modal>
}

function PaymentButton({ order }) {
  const [payment, setPayment] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const url = `/api/orders/uuid/${order.publicId}/payment`

  async function check() {
    try {
      setPayment(await api(url))
      setError('')
    } catch (e) {
      setError(e.message)
    }
  }

  useEffect(() => {
    let alive = true

    const refresh = () => api(url)
      .then(p => { if (alive) setPayment(p) })
      .catch(() => {})

    refresh()
    window.addEventListener('focus', refresh)

    return () => {
      alive = false
      window.removeEventListener('focus', refresh)
    }
  }, [url])

  async function pay() {
    const tab = window.open('about:blank', '_blank')
    setBusy(true)
    setError('')

    try {
      const p = await api(url, { method: 'POST' })
      setPayment(p)

      if (p.status === 'pending' && p.confirmationUrl) {
        if (tab) tab.location.href = p.confirmationUrl
        else window.location.assign(p.confirmationUrl)
      } else if (tab) {
        tab.close()
      }
    } catch (e) {
      if (tab) tab.close()
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  if (payment?.status === 'succeeded') {
    return <span className="tag">Оплачено</span>
  }

  return <span style={{
    display: 'inline-flex',
    gap: 5,
    alignItems: 'center',
    flexWrap: 'wrap'
  }}>
    <button disabled={busy} onClick={pay}>
      {busy
        ? 'Подождите...'
        : payment?.status === 'pending'
          ? 'Продолжить оплату'
          : 'Оплатить'}
    </button>

    {payment?.status === 'pending' &&
      <button disabled={busy} onClick={check}>Проверить</button>}

    {error &&
      <span className="small" title={error}
        style={{ color: '#d94b4b' }}>
        Ошибка оплаты
      </span>}
  </span>
}

function Orders({ me }) {
  const [filters, setFilters] = useState({ query: '', status: '', archived: false, priority: '', sortBy: 'id', direction: 'desc' })
  const [page, setPage] = useState(0)
  const [result, setResult] = useState(null)
  const [clients, setClients] = useState([])
  const [selected, setSelected] = useState([])
  const [editing, setEditing] = useState(undefined)
  const [notes, setNotes] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [revision, setRevision] = useState(0)
  const reload = () => { setRevision(n => n + 1);setSelected([]) }
  const params = useMemo(() => queryString({ ...filters, page, size: 10 }), [filters, page])
  useEffect(() => { let active = true;api(`/api/orders/search?${params}`).then(data => { if (active) { setResult(data);setError('') } }).catch(e => { if (active) setError(e.message) });return () => { active = false } }, [params, revision])
  useEffect(() => { api('/api/clients').then(setClients).catch(() => {}) }, [])
  const rows = result?.content || []
  const filter = (key, value) => { setFilters(prev => ({ ...prev, [key]: value }));setPage(0);setSelected([]) }
  async function changeArchive(order) {
    if (!window.confirm(order.archived ? 'Восстановить заказ?' : 'Переместить заказ в архив?')) return
    try { await api(`/api/orders/uuid/${order.publicId}${order.archived ? '/restore' : ''}`, { method: order.archived ? 'POST' : 'DELETE' });reload() }
    catch(e) { setError(e.message) }
  }
  async function permanent(order) {
    if (!window.confirm(`Безвозвратно удалить ${order.orderCode}? Это действие нельзя отменить.`)) return
    try { await api(`/api/orders/uuid/${order.publicId}/permanent`, { method: 'DELETE' });reload() } catch(e) { setError(e.message) }
  }
  async function bulk(action) {
    if (!selected.length) return
    let status, tag
    if (action === 'SET_STATUS') { status = window.prompt('Статус: NEW, IN_PROGRESS, DONE, CANCELLED', 'IN_PROGRESS');if (!status) return }
    if (action === 'ADD_TAG' || action === 'REMOVE_TAG') { tag = window.prompt('Тег', 'срочно');if (!tag) return }
    setBusy(true)
    try { const result = await api('/api/orders/bulk', { method: 'POST', body: { ids: selected, action, status, tag } });if (result.failed) setError(`Успешно: ${result.successful}. Ошибок: ${result.failed}. ${Object.values(result.errors).join('; ')}`);else setError('');reload() }
    catch(e) { setError(e.message) } finally { setBusy(false) }
  }
  const exportParams = queryString({ query: filters.query, status: filters.status, archived: filters.archived, priority: filters.priority })
  return <><PageTitle eyebrow="ОПЕРАЦИИ" title="Заказы" subtitle="Поиск, управление статусами и история обслуживания." action={<div className="actions"><button className="btn ghost" onClick={() => downloadCsv(`/api/orders/export?${exportParams}`).catch(e => setError(e.message))}>Экспорт CSV</button>{canEdit(me) && <button className="btn primary" onClick={() => setEditing(null)}><Icon name="plus"/> Новый заказ</button>}</div>}/>
    <Alert text={error}/><section className="panel"><div className="toolbar"><div className="search-box"><Icon name="search" size={17}/><input aria-label="Поиск заказов" placeholder="Марка, госномер, код, услуга..." value={filters.query} onChange={e => filter('query', e.target.value)}/></div>
      <select aria-label="Статус" value={filters.status} onChange={e => filter('status', e.target.value)}><option value="">Все статусы</option>{Object.entries(STATUS).map(([key, value]) => <option key={key} value={key}>{value}</option>)}</select>
      <select aria-label="Приоритет" value={filters.priority} onChange={e => filter('priority', e.target.value)}><option value="">Любой приоритет</option><option value="true">Приоритетные</option><option value="false">Обычные</option></select>
      <label className="checkbox-row"><input type="checkbox" checked={filters.archived} onChange={e => filter('archived', e.target.checked)}/> Архив</label>
    </div>
    {canEdit(me) && selected.length > 0 && <div className="bulk-bar"><strong>Выбрано: {selected.length}</strong><button disabled={busy} onClick={() => bulk('ARCHIVE')}>В архив</button><button disabled={busy} onClick={() => bulk('RESTORE')}>Восстановить</button><button disabled={busy} onClick={() => bulk('SET_STATUS')}>Изменить статус</button><button disabled={busy} onClick={() => bulk('ADD_TAG')}>+ Тег</button><button disabled={busy} onClick={() => bulk('REMOVE_TAG')}>− Тег</button></div>}
    {result ? rows.length ? <div className="table-scroll"><table><thead><tr>{canEdit(me) && <th><input aria-label="Выбрать все" type="checkbox" checked={rows.length > 0 && rows.every(o => selected.includes(o.publicId))} onChange={e => setSelected(e.target.checked ? rows.map(o => o.publicId) : [])}/></th>}<th>Заказ</th><th>Автомобиль</th><th>Клиент</th><th>Статус</th><th>Цена</th><th>Приоритет</th><th>Дата</th><th>Действия</th></tr></thead><tbody>{rows.map(o => <tr key={o.publicId}>{canEdit(me) && <td><input type="checkbox" checked={selected.includes(o.publicId)} onChange={e => setSelected(prev => e.target.checked ? [...prev, o.publicId] : prev.filter(id => id !== o.publicId))}/></td>}<td><strong>{o.orderCode}</strong><div className="small muted">{o.serviceType}</div>{o.tags?.length > 0 && <div className="tag-list">{o.tags.map(t => <span key={t} className="tag">{t}</span>)}</div>}</td><td><strong>{o.carBrand}</strong><div className="small muted">{o.carNumber}</div></td><td>{clients.find(c => c.id === o.clientId)?.fullName || `#${o.clientId}`}</td><td><Badge status={o.status}/></td><td className="strong">{money(o.price)}</td><td>{o.priority ? <span className="priority">Высокий</span> : <span className="muted">Обычный</span>}</td><td className="small">{date(o.createDate)}</td><td><div className="table-actions"><button onClick={() => setNotes(o)}>Заметки</button>{canEdit(me) && !o.archived && <PaymentButton order={o}/>} {canEdit(me) && !o.archived && <button onClick={() => setEditing(o)}>Изменить</button>}{canEdit(me) && <button onClick={() => changeArchive(o)}>{o.archived ? 'Вернуть' : 'Архив'}</button>}{isAdmin(me) && o.archived && <button className="danger-text" onClick={() => permanent(o)}>Удалить</button>}</div></td></tr>)}</tbody></table></div> : <Empty title="Заказов не найдено" subtitle="Измените фильтры или добавьте новый заказ."/> : <Spinner/>}
    <div className="table-footer"><span>Всего: {result?.totalElements ?? '—'}</span><div className="pagination"><select value={filters.sortBy} onChange={e => filter('sortBy', e.target.value)} aria-label="Сортировка"><option value="id">По ID</option><option value="createDate">По дате</option><option value="price">По цене</option><option value="carBrand">По марке</option></select><button className="page-button" onClick={() => filter('direction', filters.direction === 'asc' ? 'desc' : 'asc')}>{filters.direction === 'asc' ? '↑' : '↓'}</button><button className="page-button" disabled={page === 0} onClick={() => setPage(n => n - 1)}>Назад</button><span>{page + 1} / {Math.max(1, result?.totalPages || 1)}</span><button className="page-button" disabled={!result || page + 1 >= result.totalPages} onClick={() => setPage(n => n + 1)}>Далее</button></div></div></section>
    {editing !== undefined && <OrderForm order={editing} clients={clients} onClose={() => setEditing(undefined)} onSaved={() => { setEditing(undefined);reload() }}/>} {notes && <Notes order={notes} me={me} onClose={() => setNotes(null)}/>}
  </>
}

function ClientForm({ client, onClose, onSaved }) {
  const [form, setForm] = useState(client ? { fullName: client.fullName, phone: client.phone, email: client.email || '' } : { fullName: '', phone: '', email: '' })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  async function submit(event) { event.preventDefault();
    if (!isValidRuPhone(normalizeRuPhone(form.phone))) {
      setError('Введите полный номер: +7 (999) 123-45-67');
      return;
    }
    setBusy(true);try { await api(client ? `/api/clients/${client.id}` : '/api/clients', { method: client ? 'PUT' : 'POST', body: form });onSaved() } catch(e) { setError(e.message) } finally { setBusy(false) } }
  return <Modal title={client ? 'Редактировать клиента' : 'Добавить клиента'} onClose={onClose}><form className="stack" onSubmit={submit}><Field label="ФИО клиента"><input required maxLength={50} value={form.fullName} onChange={e => setForm({ ...form, fullName: e.target.value })}/></Field><Field label="Телефон"><input
  required
  type="tel"
  inputMode="numeric"
  autoComplete="tel"
  maxLength={18}
  value={formatRuPhone(form.phone)}
  onChange={e => setForm(prev => ({
    ...prev,
    phone: normalizeRuPhone(e.target.value)
  }))}
  placeholder="+7 (999) 123-45-67"
/></Field><Field label="Email"><input type="email" maxLength={50} value={form.email} onChange={e => setForm({ ...form, email: e.target.value })}/></Field><Alert text={error}/><div className="modal-actions"><button type="button" className="btn ghost" onClick={onClose}>Отмена</button><button className="btn primary" disabled={busy} type="submit">Сохранить</button></div></form></Modal>
}
function Clients({ me }) {
  const [rows, setRows] = useState(null)
  const [search, setSearch] = useState('')
  const [editing, setEditing] = useState(undefined)
  const [error, setError] = useState('')
  const [revision, setRevision] = useState(0)
  const reload = () => setRevision(n => n + 1)
  useEffect(() => { api('/api/clients').then(setRows).catch(e => setError(e.message)) }, [revision])
  const filtered = rows?.filter(c => `${c.fullName} ${c.phone} ${c.email}`.toLowerCase().includes(search.toLowerCase())) || []
  async function toggle(client) { try { await api(`/api/clients/${client.id}/active`, { method: 'PATCH', body: { active: !client.active } });reload() } catch(e) { setError(e.message) } }
  return <><PageTitle eyebrow="СПРАВОЧНИК" title="Клиенты" subtitle="Контакты владельцев автомобилей и история обслуживания." action={isAdmin(me) && <button className="btn primary" onClick={() => setEditing(null)}><Icon name="plus"/> Добавить клиента</button>}/><Alert text={error}/><section className="panel"><div className="toolbar"><div className="search-box"><Icon name="search"/><input placeholder="Поиск по имени, телефону, email" value={search} onChange={e => setSearch(e.target.value)}/></div><span className="muted small">{filtered.length} клиентов</span></div>{rows ? filtered.length ? <div className="table-scroll"><table><thead><tr><th>ID</th><th>ФИО</th><th>Телефон</th><th>Email</th><th>Статус</th>{isAdmin(me) && <th>Действия</th>}</tr></thead><tbody>{filtered.map(c => <tr key={c.id}><td>#{c.id}</td><td className="strong">{c.fullName}</td><td>{c.phone}</td><td>{c.email || '—'}</td><td><span className={`status ${c.active ? 'status-done' : 'status-cancelled'}`}>{c.active ? 'Активен' : 'Отключён'}</span></td>{isAdmin(me) && <td><div className="table-actions"><button onClick={() => setEditing(c)}>Изменить</button><button onClick={() => toggle(c)}>{c.active ? 'Отключить' : 'Включить'}</button></div></td>}</tr>)}</tbody></table></div> : <Empty title="Клиентов не найдено"/> : <Spinner/>}</section>{editing !== undefined && <ClientForm client={editing} onClose={() => setEditing(undefined)} onSaved={() => { setEditing(undefined);reload() }}/>}</>
}
function Analytics() {
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  useEffect(() => { api('/api/analytics/summary').then(setData).catch(e => setError(e.message)) }, [])
  return <><PageTitle eyebrow="ПОКАЗАТЕЛИ" title="Аналитика" subtitle="Сводная статистика работы мастерской."/>
<ForecastPanel api={api}/>
<Alert text={error}/>{data ? <><div className="stats-grid"><Stat label="Всего заказов" value={data.total} icon="orders" tone="blue" hint="Все записи"/><Stat label="Активных" value={data.active} icon="car" tone="green" hint="Не в архиве"/><Stat label="В архиве" value={data.archived} icon="audit" tone="orange" hint="Исторические записи"/><Stat label="Средний чек" value={money(data.averagePrice)} icon="chart" tone="violet" hint="По активным заказам"/></div><div className="two-columns"><section className="panel padded"><h2>По статусам</h2><p className="muted">Активные заказы</p><div className="chart-list">{Object.entries(STATUS).map(([key, label]) => <Bar key={key} label={label} value={data.byStatus?.[key] || 0} max={Math.max(1, ...Object.values(data.byStatus || {}))}/>)}</div></section><section className="panel padded"><h2>По срочности</h2><p className="muted">Расчётный показатель</p><div className="chart-list">{[['HIGH','Высокая'],['MEDIUM','Средняя'],['LOW','Низкая']].map(([key, label]) => <Bar key={key} label={label} value={data.byUrgency?.[key] || 0} max={Math.max(1, ...Object.values(data.byUrgency || {}))}/>)}</div></section></div><section className="panel padded"><h2>Распределение по клиентам</h2><div className="chart-list">{Object.entries(data.byClient || {}).length ? Object.entries(data.byClient).sort((a,b) => b[1]-a[1]).slice(0,15).map(([label, value]) => <Bar key={label} label={label} value={value} max={Math.max(1,...Object.values(data.byClient))}/>) : <Empty title="Нет данных"/>}</div></section></> : <Spinner/>}</>
}
function CsvPage({ me }) {
  const [file, setFile] = useState(null)
  const [mode, setMode] = useState('CREATE_ONLY')
  const [preview, setPreview] = useState(null)
  const [applied, setApplied] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  async function submit(action) {
    if (!file) return setError('Выберите CSV-файл')
    setBusy(true);setError('');setApplied(null)
    const form = new FormData();form.append('file', file)
    try { const result = await api(`/api/orders/import/${action}?mode=${mode}`, { method: 'POST', body: form });if (action === 'preview') setPreview(result);else { setApplied(result);setPreview(null) } }
    catch(e) { setError(e.message) } finally { setBusy(false) }
  }
  return <><PageTitle eyebrow="ДАННЫЕ" title="Импорт и экспорт CSV" subtitle="Переносите заказы между таблицами и системой."/><Alert text={error}/><div className="two-columns"><section className="panel padded"><h2>Экспорт заказов</h2><p className="muted">Скачайте данные с кодами заказов, клиентами, статусами, ценами и тегами.</p><button className="btn primary" onClick={() => downloadCsv('/api/orders/export').catch(e => setError(e.message))}>Скачать CSV</button></section><section className="panel padded"><h2>Импорт заказов</h2><p className="muted">Сначала проверьте файл, затем подтвердите загрузку. До 2 МБ и 1000 строк.</p><div className="stack"><Field label="Файл CSV"><input type="file" accept=".csv,text/csv" onChange={e => { setFile(e.target.files?.[0] || null);setPreview(null);setApplied(null) }}/></Field><Field label="Режим"><select value={mode} onChange={e => { setMode(e.target.value);setPreview(null) }}><option value="CREATE_ONLY">Только новые записи</option><option value="UPSERT">Обновить по коду заказа</option></select></Field><div className="actions"><button className="btn ghost" disabled={busy} onClick={() => submit('preview')}>Проверить файл</button>{canEdit(me) && <button className="btn primary" disabled={busy || !preview || preview.errorCount > 0} onClick={() => submit('apply')}>Применить импорт</button>}</div></div></section></div>
    {preview && <section className="panel padded"><h2>Результат проверки</h2><p>Корректных строк: <strong>{preview.validCount}</strong> · Ошибок: <strong>{preview.errorCount}</strong></p>{preview.errors?.map((e, i) => <p key={i} className="error-text">Строка {e.line}: {e.message}</p>)}{preview.errorCount === 0 && <Alert kind="success" text="Файл прошёл предварительную проверку. Можно применить импорт."/>}</section>}
    {applied && <section className="panel padded"><h2>Результат импорта</h2><p>Успешно: {applied.successful} · Ошибок: {applied.failed}</p>{applied.errors?.map((e,i) => <p className="error-text" key={i}>Строка {e.line}: {e.message}</p>)}</section>}
    <section className="panel padded"><h2>Столбцы CSV</h2><code className="code-line">orderCode,carBrand,carNumber,serviceType,status,price,clientId,priority,tags</code><p className="muted small">Для нескольких тегов используйте разделитель |. Сначала добавьте клиента в справочник.</p></section>
  </>
}
function Users() {
  const [users, setUsers] = useState([])
  const [error, setError] = useState('')
  const [created, setCreated] = useState(null)
  const [form, setForm] = useState({ email: '', displayName: '', role: 'VIEWER' })
  const [showCreate, setShowCreate] = useState(false)
  const reload = useCallback(() => api('/api/admin/users').then(setUsers).catch(e => setError(e.message)), [])
  useEffect(() => { reload() }, [reload])
  async function change(id, path, body) { try { await api(`/api/admin/users/${id}/${path}`, { method: 'PATCH', body });reload() } catch(e) { setError(e.message) } }
  async function create(event) { event.preventDefault();try { const result = await api('/api/admin/users', { method: 'POST', body: form });setCreated(result);setShowCreate(false);setForm({ email: '', displayName: '', role: 'VIEWER' });reload() } catch(e) { setError(e.message) } }
  async function editProfile(user) {
    const email = window.prompt('Новый email', user.email)
    if (email === null) return
    const displayName = window.prompt('Отображаемое имя', user.displayName || '')
    if (displayName === null) return
    try { await api(`/api/admin/users/${user.id}`, { method: 'PUT', body: { email, displayName } });reload() }
    catch(e) { setError(e.message) }
  }
  async function reset(id) { if (!window.confirm('Сбросить пароль пользователя?')) return;try { setCreated(await api(`/api/admin/users/${id}/reset-password`, { method: 'POST' }));reload() } catch(e) { setError(e.message) } }
  return <><PageTitle eyebrow="АДМИНИСТРИРОВАНИЕ" title="Пользователи" subtitle="Управление ролями, доступом и временными паролями." action={<button className="btn primary" onClick={() => setShowCreate(true)}><Icon name="plus"/> Создать пользователя</button>}/><Alert text={error}/>{created && <section className="panel padded credential-box"><h2>Временный пароль — покажем один раз</h2><p>{created.user.email}</p><code>{created.temporaryPassword}</code><p className="muted small">Передайте пароль пользователю безопасным способом. При входе система потребует сменить его.</p><button className="btn ghost" onClick={() => setCreated(null)}>Закрыть</button></section>}
    <section className="panel"><div className="table-scroll"><table><thead><tr><th>ID</th><th>Email</th><th>Имя</th><th>Роль</th><th>Активность</th><th>Пароль</th><th>Действия</th></tr></thead><tbody>{users.map(u => <tr key={u.id}><td>#{u.id}</td><td className="strong">{u.email}</td><td>{u.displayName || '—'}</td><td><select value={u.role} onChange={e => change(u.id, 'role', { role: e.target.value })}>{Object.entries(ROLE).map(([k,v]) => <option key={k} value={k}>{v}</option>)}</select></td><td><span className={`status ${u.enabled ? 'status-done' : 'status-cancelled'}`}>{u.enabled ? 'Активен' : 'Заблокирован'}</span></td><td>{u.mustChangePassword ? 'Временный' : 'Постоянный'}</td><td><div className="table-actions"><button onClick={() => change(u.id, 'enabled', { enabled: !u.enabled })}>{u.enabled ? 'Блокировать' : 'Включить'}</button><button onClick={() => editProfile(u)}>Профиль</button><button onClick={() => reset(u.id)}>Сброс пароля</button></div></td></tr>)}</tbody></table></div></section>
    {showCreate && <Modal title="Новый пользователь" onClose={() => setShowCreate(false)}><form className="stack" onSubmit={create}><Field label="Email"><input type="email" required value={form.email} onChange={e => setForm({ ...form, email: e.target.value })}/></Field><Field label="Имя"><input maxLength={120} value={form.displayName} onChange={e => setForm({ ...form, displayName: e.target.value })}/></Field><Field label="Роль"><select value={form.role} onChange={e => setForm({ ...form, role: e.target.value })}>{Object.entries(ROLE).map(([k,v]) => <option key={k} value={k}>{v}</option>)}</select></Field><div className="modal-actions"><button className="btn ghost" type="button" onClick={() => setShowCreate(false)}>Отмена</button><button className="btn primary" type="submit">Создать</button></div></form></Modal>}
  </>
}
function Audit() {
  const [result, setResult] = useState(null)
  const [page, setPage] = useState(0)
  const [actor, setActor] = useState('')
  const [error, setError] = useState('')
  useEffect(() => { let active = true;api(`/api/admin/audit?${queryString({ page, size: 20, actor })}`).then(r => { if (active) setResult(r) }).catch(e => { if (active) setError(e.message) });return () => { active = false } }, [page, actor])
  return <><PageTitle eyebrow="БЕЗОПАСНОСТЬ" title="Журнал аудита" subtitle="Входы, изменения заказов и действия сотрудников."/><Alert text={error}/><section className="panel"><div className="toolbar"><div className="search-box"><Icon name="search"/><input placeholder="Поиск по email пользователя" value={actor} onChange={e => { setActor(e.target.value);setPage(0) }}/></div></div>{result ? result.content.length ? <div className="table-scroll"><table><thead><tr><th>Дата</th><th>Событие</th><th>Пользователь</th><th>Объект</th><th>Описание</th><th>Request ID</th></tr></thead><tbody>{result.content.map(e => <tr key={e.id}><td>{date(e.createdAt)}</td><td className="strong">{e.eventType}</td><td>{e.actorEmail || 'Система'}</td><td>{e.entityType}</td><td>{e.description}</td><td className="small muted">{e.correlationId?.slice(0, 12) || '—'}</td></tr>)}</tbody></table></div> : <Empty title="Событий не найдено"/> : <Spinner/>}<div className="table-footer"><span>Всего событий: {result?.totalElements ?? '—'}</span><div className="pagination"><button className="page-button" disabled={page === 0} onClick={() => setPage(n => n - 1)}>Назад</button><span>{page + 1} / {Math.max(1, result?.totalPages || 1)}</span><button className="page-button" disabled={!result || page + 1 >= result.totalPages} onClick={() => setPage(n => n + 1)}>Далее</button></div></div></section></>
}
function Settings({ me, onPasswordChanged, required = false }) {
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  async function submit(event) { event.preventDefault();setBusy(true);setError('');try { await api('/api/auth/password', { method: 'PUT', body: { currentPassword, newPassword } });onPasswordChanged() } catch(e) { setError(e.message) } finally { setBusy(false) } }
  return <><PageTitle eyebrow="ПРОФИЛЬ" title={required ? 'Смена временного пароля' : 'Настройки'} subtitle={required ? 'Для продолжения работы необходимо задать постоянный пароль.' : 'Профиль и безопасность учётной записи.'}/><section className="panel padded settings-panel"><div className="profile-row"><div className="avatar big">{me?.email?.slice(0, 1).toUpperCase()}</div><div><h2>{me?.displayName || me?.email}</h2><p className="muted">{ROLE[me?.role]} · {me?.email}</p></div></div><h2>Сменить пароль</h2><form className="stack" onSubmit={submit}><Field label="Текущий пароль"><input required type="password" autoComplete="current-password" value={currentPassword} onChange={e => setCurrentPassword(e.target.value)}/></Field><Field label="Новый пароль"><input required type="password" autoComplete="new-password" minLength={12} value={newPassword} onChange={e => setNewPassword(e.target.value)}/></Field><p className="form-hint">Минимум 12 символов: заглавная и строчная буквы, цифра, спецсимвол.</p><Alert text={error}/><button className="btn primary" disabled={busy} type="submit">Сохранить новый пароль</button></form></section></>
}

const NAV = [
  { key: 'dashboard', label: 'Главная', icon: 'dashboard' },
  { key: 'orders', label: 'Заказы', icon: 'orders' },
  { key: 'clients', label: 'Клиенты', icon: 'clients' },
  { key: 'analytics', label: 'Аналитика', icon: 'chart' },
  { key: 'csv', label: 'Импорт / экспорт', icon: 'csv' },
  { key: 'users', label: 'Пользователи', icon: 'users', admin: true },
  { key: 'audit', label: 'Журнал аудита', icon: 'audit', admin: true },
  { key: 'settings', label: 'Настройки', icon: 'settings' },
]
function App() {
  const [me, setMe] = useState(null)
  const [booting, setBooting] = useState(true)
  const [tab, setTab] = useState('dashboard')
  const [mobileMenu, setMobileMenu] = useState(false)
  const [globalError, setGlobalError] = useState('')
  const loadMe = useCallback(async () => { const user = await api('/api/auth/me');setMe(user);return user }, [])
  useEffect(() => { if (!hasSession()) { setBooting(false);return };loadMe().catch(() => { clearSession();setMe(null) }).finally(() => setBooting(false)) }, [loadMe])
  async function signOut() { try { await logout() } catch { clearSession() } setMe(null);setTab('dashboard') }
  async function passwordChanged() { clearSession();setMe(null);setTab('dashboard');setGlobalError('Пароль изменён. Войдите с новым паролем.') }
  if (booting) return <div className="boot"><Spinner/></div>
  if (!me) return <><AuthScreen onReady={async () => { await loadMe();setGlobalError('') }}/>{globalError && <div className="fixed-message"><Alert kind="success" text={globalError}/></div>}</>
  const required = me.mustChangePassword
  return <div className="app-shell"><aside className={`sidebar ${mobileMenu ? 'open' : ''}`}><div className="sidebar-logo"><div className="brand-mark"><Icon name="car" size={25}/></div><div><strong>ШИНОМОНТАЖ</strong><small>WORKSPACE</small></div></div><div className="nav-section-label">РАБОЧЕЕ ПРОСТРАНСТВО</div><nav className="sidebar-nav">{NAV.filter(n => !n.admin || isAdmin(me)).map(n => <button key={n.key} className={`nav-link ${tab === n.key ? 'active' : ''}`} onClick={() => { setTab(n.key);setMobileMenu(false) }} disabled={required && n.key !== 'settings'}><Icon name={n.icon}/><span>{n.label}</span>{tab === n.key && <span className="nav-dot"/>}</button>)}</nav><div className="sidebar-bottom"><div className="sidebar-help"><div className="help-icon"><Icon name="bolt"/></div><strong>Всё под контролем</strong><p>Ваш сервис работает в единой системе.</p></div><button className="logout-link" onClick={signOut}><Icon name="logout"/> Выйти из аккаунта</button></div></aside>
    {mobileMenu && <div className="mobile-shade" onClick={() => setMobileMenu(false)}/>}
    <div className="main-area"><header className="topbar"><button className="mobile-menu icon-button" onClick={() => setMobileMenu(!mobileMenu)} aria-label="Меню"><Icon name="menu"/></button><div className="breadcrumbs">Панель управления <span>/</span> <strong>{NAV.find(n => n.key === tab)?.label}</strong></div><div className="topbar-right"><span className="server-state"><span/> Система онлайн</span><div className="user-chip"><div className="avatar">{me.email?.slice(0, 1).toUpperCase()}</div><div><strong>{me.displayName || me.email.split('@')[0]}</strong><small>{ROLE[me.role]}</small></div></div></div></header><main className="content">
      {required ? <Settings me={me} required onPasswordChanged={passwordChanged}/> : <>
        {tab === 'dashboard' && <Dashboard onNavigate={setTab}/>}
        {tab === 'orders' && <Orders me={me}/>}
        {tab === 'clients' && <Clients me={me}/>}
        {tab === 'analytics' && <Analytics/>}
        {tab === 'csv' && <CsvPage me={me}/>}
        {tab === 'users' && isAdmin(me) && <Users/>}
        {tab === 'audit' && isAdmin(me) && <Audit/>}
        {tab === 'settings' && <Settings me={me} onPasswordChanged={passwordChanged}/>}
      </>}
    </main><footer className="main-footer">Шиномонтаж © 2026 <span>КР №3 · Spring Boot + React + PostgreSQL</span></footer></div>
  </div>
}
export default App
