import { readFileSync } from 'node:fs'

export const base = 'http://127.0.0.1:' + (process.env.API_PORT || 8080)

export async function call(path, token, body, method) {
  const headers = {}
  if (token) headers.Authorization = 'Bearer ' + token
  if (body !== undefined && !(body instanceof FormData)) {
    headers['Content-Type'] = 'application/json'
    body = JSON.stringify(body)
  }
  const response = await fetch(base + '/api' + path, {
    method: method || (body === undefined ? 'GET' : 'POST'), headers, body, signal: AbortSignal.timeout(15000)
  })
  const result = await response.json()
  if (!response.ok || result.code !== 200) {
    throw Object.assign(new Error(path + ' — ' + result.message), { status: response.status, code: result.code })
  }
  return result.data
}

export async function upload(token, n = 1) {
  const form = new FormData()
  const bytes = readFileSync(new URL('./fixtures/' + n + '.jpg', import.meta.url))
  form.append('file', new Blob([bytes], { type: 'image/jpeg' }), n + '.jpg')
  return (await call('/upload/image', token, form)).url
}

export async function login(username, password) {
  return call('/user/login', null, { username, password })
}
