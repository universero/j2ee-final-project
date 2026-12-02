import { request } from './request'
export const accountBackend = import.meta.env.VITE_ACCOUNT_BACKEND === 'true'
export async function accountRequest<T>(path: string, method = 'GET', json?: unknown): Promise<T> {
  let headers: Record<string, string> | undefined
  if (!['GET', 'HEAD'].includes(method)) {
    const csrf = await request<{ token: string }>('/auth/csrf', { session: true })
    headers = { 'X-CSRF-Token': csrf.token }
  }
  return request<T>(path, { method, json, headers, session: true })
}
export async function logoutAccount() {
  await accountRequest('/auth/logout', 'POST')
}
export async function closeAccount() {
  await accountRequest('/me', 'DELETE', { confirmation: '注销账号' })
}
export async function loginDevelopmentAccount(userId: number) {
  await accountRequest('/auth/dev-login', 'POST', { userId })
}
