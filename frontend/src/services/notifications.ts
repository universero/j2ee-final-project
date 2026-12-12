import { accountRequest } from './account'
import { ApiError } from './request'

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
  try {
    return await accountRequest<NotificationList>('/me/notifications')
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) return null
    throw e
  }
}

export function markNotificationRead(id: number) {
  return accountRequest<{ unread: number }>(`/me/notifications/${id}/read`, 'POST')
}

export function markAllNotificationsRead() {
  return accountRequest<{ unread: number }>('/me/notifications/read-all', 'POST')
}
