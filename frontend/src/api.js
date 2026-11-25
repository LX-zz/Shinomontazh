const STORAGE_KEY = 'shinomontazh.session.v1'
let session = null
try { session = JSON.parse(sessionStorage.getItem(STORAGE_KEY) || 'null') } catch { session = null }
let refreshing = null

export function hasSession() { return Boolean(session?.accessToken || session?.refreshToken) }
export function saveSession(tokens) {
  session = tokens
  if (tokens) sessionStorage.setItem(STORAGE_KEY, JSON.stringify(tokens))
  else sessionStorage.removeItem(STORAGE_KEY)
}
export function clearSession() { saveSession(null) }

async function parseResponse(response) {
  if (response.status === 204) return null
  const type = response.headers.get('content-type') || ''
  if (type.includes('json')) return response.json()
  return response.text()
}

async function refresh() {
  if (!session?.refreshToken) throw new Error('Сессия завершена. Войдите снова.')
  if (!refreshing) {
    refreshing = (async () => {
      const response = await fetch('/api/auth/refresh', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: session.refreshToken }),
      })
      if (!response.ok) { clearSession(); throw new Error('Сессия завершена. Войдите снова.') }
      const data = await response.json()
      saveSession(data)
      return data
    })().finally(() => { refreshing = null })
  }
  return refreshing
}

export async function api(path, { body, headers = {}, raw = false, ...options } = {}, retry = true) {
  const isForm = body instanceof FormData
  const config = {
    ...options,
    headers: {
      ...(isForm || body === undefined ? {} : { 'Content-Type': 'application/json' }),
      ...(session?.accessToken ? { Authorization: `Bearer ${session.accessToken}` } : {}),
      ...headers,
    },
  }
  if (body !== undefined) config.body = isForm ? body : JSON.stringify(body)
  let response
  try { response = await fetch(path, config) }
  catch { throw new Error('Нет соединения с сервером. Проверь Docker и сеть.') }
  if (response.status === 401 && retry && session?.refreshToken && !['/api/auth/login', '/api/auth/register', '/api/auth/refresh', '/api/auth/logout'].includes(path)) {
    await refresh()
    return api(path, { body, headers, raw, ...options }, false)
  }
  if (!response.ok) {
    const error = await parseResponse(response).catch(() => null)
    const detail = error?.message || error?.detail || error?.error || (typeof error === 'string' ? error : null)
    const exception = new Error(detail || `Ошибка HTTP ${response.status}`)
    exception.status = response.status
    throw exception
  }
  return raw ? response : parseResponse(response)
}

export async function login(email, password) {
  const result = await api('/api/auth/login', { method: 'POST', body: { email, password } })
  saveSession(result)
  return result
}
export async function register(email, password) {
  const result = await api('/api/auth/register', { method: 'POST', body: { email, password } })
  saveSession(result)
  return result
}
export async function logout() {
  const token = session?.refreshToken
  try { if (token) await api('/api/auth/logout', { method: 'POST', body: { refreshToken: token } }) }
  finally { clearSession() }
}
export async function downloadCsv(path, filename = 'orders.csv') {
  const response = await api(path, { raw: true })
  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url; anchor.download = filename; anchor.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
export function queryString(params) {
  const search = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== null && value !== undefined && value !== '') search.set(key, String(value))
  })
  return search.toString()
}
