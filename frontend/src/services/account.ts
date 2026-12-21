import { request } from './request'
export const accountBackend = import.meta.env.VITE_ACCOUNT_BACKEND === 'true'
export async function accountRequest<T>(path: string, method = 'GET', json?: unknown): Promise<T> {
  return request<T>(path, { method, json, session: true })
}
export function loginStudent(studentNo: string, password: string) {
  return accountRequest('/auth/login', 'POST', { studentNo, password })
}
export function sendRegistrationCode(studentNo: string, email: string) {
  return accountRequest('/auth/email-code', 'POST', { studentNo, email })
}
export function sendLoginCode(studentNo: string) {
  return accountRequest('/auth/login/email-code', 'POST', { studentNo })
}
export function loginStudentWithCode(studentNo: string, code: string) {
  return accountRequest('/auth/login/email', 'POST', { studentNo, code })
}
export function registerStudent(form: {
  name: string
  studentNo: string
  email: string
  password: string
  code: string
}) {
  return accountRequest('/auth/register', 'POST', form)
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
