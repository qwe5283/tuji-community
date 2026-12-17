import { ref } from 'vue'

const key = 'tuji-admin'
export const session = ref(JSON.parse(sessionStorage.getItem(key) || 'null'))

export function setSession(value) {
  session.value = value
  if (value) sessionStorage.setItem(key, JSON.stringify(value))
  else sessionStorage.removeItem(key)
}

export async function request(path, method = 'GET', body) {
  const token = session.value?.token
  const headers = {}
  if (body) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = 'Bearer ' + token
  let response
  try {
    response = await fetch('/api' + path, {
      method, headers, body: JSON.stringify(body), signal: AbortSignal.timeout(15000)
    })
  } catch {
    throw new Error('无法连接服务器，请稍后重试')
  }
  const result = await response.json().catch(() => null)
  if ([401, 403].some(code => code === response.status || code === result?.code)) {
    if (token === session.value?.token) setSession(null)
  }
  if (!response.ok || result?.code !== 200) {
    throw new Error(result?.message || '请求失败，请稍后重试')
  }
  return result.data
}
