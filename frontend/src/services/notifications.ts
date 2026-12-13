import { accountRequest } from './account'
import { ApiError } from './request'

export const notificationDemo =
  import.meta.env.DEV &&
  new URLSearchParams(window.location.search).get('demoNotifications') === '1'

/** 通知类型：报名成功确认 / 开始前 24 小时内提醒 / 开始前 1 小时内提醒。 */
export type NotificationType = 'REGISTRATION' | 'REMINDER_DAY' | 'REMINDER_HOUR'

export interface NotificationItem {
  id: number
  activityId: number
  type: NotificationType
  /** 活动标题快照。 */
  title: string
  content: string
  read: boolean
  /** ISO 8601 带时区时间。 */
  createdAt: string
}

export interface NotificationList {
  items: NotificationItem[]
  unread: number
}

/** 拉取最近 30 条通知和未读数。未登录返回 null，网络等错误向上抛出。 */
export async function listNotifications(): Promise<NotificationList | null> {
  if (notificationDemo) return (await import('@/mocks/notifications')).snapshot()
  try {
    return await accountRequest<NotificationList>('/me/notifications')
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) return null
    throw e
  }
}

export async function markNotificationRead(id: number) {
  if (notificationDemo) return (await import('@/mocks/notifications')).markRead(id)
  return accountRequest<{ unread: number }>(`/me/notifications/${id}/read`, 'POST')
}

export async function markAllNotificationsRead() {
  if (notificationDemo) return (await import('@/mocks/notifications')).markRead()
  return accountRequest<{ unread: number }>('/me/notifications/read-all', 'POST')
}
