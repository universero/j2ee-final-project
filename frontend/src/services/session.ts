// Demo session only. Real authentication remains a backend integration task.
const key = 'actiful.demo.signed-in'
export function hasDemoSession() {
  return window.sessionStorage.getItem(key) === 'true'
}
export function startDemoSession() {
  window.sessionStorage.setItem(key, 'true')
}
export function safeReturnPath(value: unknown) {
  if (
    typeof value !== 'string' ||
    !value.startsWith('/') ||
    value.startsWith('//') ||
    /[\\\\\u0000-\u0020]/.test(value) ||
    value.split('?')[0] === '/login'
  )
    return '/home'
  return value
}

export function endDemoSession() {
  window.sessionStorage.removeItem(key)
}
