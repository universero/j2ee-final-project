import { expect, it, vi } from 'vitest'
import { findMockActivity } from '@/mocks/activities'

it('tests all notification types and read state without contacting the backend', async () => {
  const url = location.href
  history.replaceState(null, '', '/explore?demoNotifications=1')
  const fetch = vi.spyOn(window, 'fetch')
  try {
    const api = await import('@/services/notifications')
    const data = await api.listNotifications()
    expect(data?.unread).toBe(3)
    expect(data?.items.map((item) => item.type)).toEqual([
      'REMINDER_HOUR',
      'REMINDER_DAY',
      'REGISTRATION',
    ])
    for (const item of data!.items) {
      expect(findMockActivity(String(item.activityId))?.title).toBe(item.title)
    }
    expect(await api.markNotificationRead(1)).toEqual({ unread: 2 })
    expect((await api.listNotifications())?.items[0]?.read).toBe(true)
    expect(await api.markAllNotificationsRead()).toEqual({ unread: 0 })
    expect((await api.listNotifications())?.items.every((item) => item.read)).toBe(true)
    expect(fetch).not.toHaveBeenCalled()
  } finally {
    fetch.mockRestore()
    history.replaceState(null, '', url)
  }
})
