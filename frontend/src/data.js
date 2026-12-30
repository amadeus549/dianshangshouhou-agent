import axios from 'axios'
export const states = {
  NEW: { name: '待分析', color: '#6988c8' },
  REVIEW: { name: '待审核', color: '#e6aa52' },
  INFO: { name: '待补充', color: '#a08bc1' },
  DONE: { name: '已解决', color: '#348568' },
  REJECTED: { name: '已驳回', color: '#c5726c' },
}
export const ticketNo = (id) => 'TK-' + id
export const stamp = (value) => value?.slice(5, 16).replace('T', ' ') || '—'
export const dayKey = (date) =>
  [
    date.getFullYear(),
    String(date.getMonth() + 1).padStart(2, '0'),
    String(date.getDate()).padStart(2, '0'),
  ].join('-')
const storageKey = 'echo.session'
export function getSession() {
  try { return JSON.parse(sessionStorage.getItem(storageKey)) } catch { return null }
}
export function saveSession(value) {
  if (value) sessionStorage.setItem(storageKey, JSON.stringify(value))
  else sessionStorage.removeItem(storageKey)
}

const http = axios.create({ baseURL: import.meta.env.VITE_API_BASE_URL || '/api', timeout: 45000 })
http.interceptors.request.use(config => {
  const token = getSession()?.token
  if (token && config.url !== 'auth/login') config.headers.Authorization = 'Bearer ' + token
  return config
})
http.interceptors.response.use(response => response, failure => {
  const status = failure.response?.status
  if (status === 401 && failure.config?.url !== 'auth/login') {
    saveSession(null)
    window.dispatchEvent(new Event('echo:signed-out'))
  }
  const error = new Error(failure.response?.data?.message || '服务连接失败，请稍后重试')
  error.status = status
  return Promise.reject(error)
})
export async function api(path, data) {
  const response = data === undefined ? await http.get(path) : await http.post(path, data)
  return response.data
}