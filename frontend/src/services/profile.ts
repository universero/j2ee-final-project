import { apiBaseUrl } from './request'
import { accountBackend, accountRequest } from './account'
import { activityDemoMode } from './myActivities'

export const roleLabels = {
  USER: '普通用户',
  SYSTEM_ADMIN: '系统管理员',
  SCHOOL_ACTIVITY_ADMIN: '学校活动管理',
  COLLEGE_ACTIVITY_ADMIN: '学院活动管理',
  CLUB_ACTIVITY_ADMIN: '社团活动管理',
}
export interface Profile {
  id: number
  nickname: string
  name: string
  studentNo: string
  studentLogin?: boolean
  userType: 'STUDENT' | 'TEACHER'
  department: string
  email: string
  avatarUrl: string
  roles: (keyof typeof roleLabels)[]
}
const key = 'actiful.profile.demo.v1'
export function readDemoProfile(): Profile {
  const fallback: Profile = {
    id: 1,
    nickname: '校园漫游者',
    name: '张同学',
    studentNo: '',
    userType: 'STUDENT',
    department: '计算机科学与技术学院',
    email: 'student1@example.edu.cn',
    avatarUrl: '',
    roles: ['USER'],
  }
  const raw = window.localStorage.getItem(key)
  if (!raw) return fallback
  return { ...fallback, ...JSON.parse(raw), id: 1, roles: ['USER'] }
}
export async function getProfile(): Promise<Profile> {
  if (accountBackend) return accountRequest<Profile>('/me')
  if (!activityDemoMode) throw new Error('个人资料接口尚未接入。')
  return readDemoProfile()
}
export function saveDemoProfile(profile: Profile) {
  if (!activityDemoMode) throw new Error('个人资料保存接口尚未接入。')
  window.localStorage.setItem(key, JSON.stringify(profile))
}

export type ProfileEdit = Pick<
  Profile,
  'nickname' | 'name' | 'studentNo' | 'userType' | 'department'
>
export async function updateProfile(value: ProfileEdit): Promise<Profile> {
  if (accountBackend) return accountRequest<Profile>('/me', 'PATCH', value)
  const result = { ...readDemoProfile(), ...value }
  saveDemoProfile(result)
  return result
}

export async function uploadAvatar(file: File): Promise<string> {
  const csrf = await accountRequest<{ token: string }>('/auth/csrf')
  const body = new FormData()
  body.append('file', file)
  const response = await fetch(`${apiBaseUrl || '/api'}/me/avatar`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'X-CSRF-Token': csrf.token },
    body,
  })
  const result = await response.json()
  if (!response.ok) throw new Error(result.message || '头像上传失败')
  return result.data.avatarUrl
}
export async function resetAvatar() {
  await accountRequest('/me/avatar', 'DELETE')
}
