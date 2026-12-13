import { findMockActivity } from './activities'
import type { NotificationItem, NotificationType } from '@/services/notifications'

function sample(
  id: number,
  type: NotificationType,
  minutes: number,
  message: string,
): NotificationItem {
  const activity = findMockActivity(String(-id))!
  return {
    id,
    activityId: activity.id,
    type,
    title: activity.title,
    content: message + ' · ' + activity.campus + ' · ' + activity.location,
    createdAt: new Date(Date.now() - minutes * 60000).toISOString(),
    read: false,
  }
}

const items = [
  sample(1, 'REMINDER_HOUR', 5, '活动即将开始，请准时到场'),
  sample(3, 'REMINDER_DAY', 90, '活动将在明天开始'),
  sample(2, 'REGISTRATION', 180, '报名成功，记得提前安排时间'),
]

export function snapshot() {
  return {
    items: items.map((item) => ({ ...item })),
    unread: items.filter((item) => !item.read).length,
  }
}

export function markRead(id?: number) {
  for (const item of items) if (id === undefined || id === item.id) item.read = true
  return { unread: snapshot().unread }
}
