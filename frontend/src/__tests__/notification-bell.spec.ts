import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it, vi, beforeEach } from 'vitest'
import NotificationBell from '@/components/navigation/NotificationBell.vue'
import {
  listNotifications,
  markNotificationRead,
  markAllNotificationsRead,
  type NotificationList,
} from '@/services/notifications'

vi.mock('@/services/notifications', () => ({
  notificationDemo: false,
  listNotifications: vi.fn(),
  markNotificationRead: vi.fn(),
  markAllNotificationsRead: vi.fn(),
}))

const listNotificationsMock = vi.mocked(listNotifications)
const markNotificationReadMock = vi.mocked(markNotificationRead)
const markAllNotificationsReadMock = vi.mocked(markAllNotificationsRead)

function makeRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/activities/:id', name: 'activity-detail', component: { template: '<div/>' } },
    ],
  })
}

function notice(overrides: Partial<NotificationList['items'][number]> = {}): NotificationList {
  return {
    items: [
      {
        id: 7,
        activityId: 42,
        type: 'REMINDER_HOUR',
        title: '校园音乐会',
        content: '你报名的《校园音乐会》将于 12-12 19:00 开始，快到时间了，准时前往参加吧！',
        read: false,
        createdAt: new Date().toISOString(),
        ...overrides,
      },
    ],
    unread: 1,
  }
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('NotificationBell', () => {
  it('hides the bell for guests (401)', async () => {
    listNotificationsMock.mockResolvedValue(null)
    const router = makeRouter()
    const view = mount(NotificationBell, { global: { plugins: [router] } })
    await flushPromises()
    expect(view.find('.bell-row').exists()).toBe(false)
    await view.unmount()
  })

  it('shows the unread badge and opens the panel with items', async () => {
    listNotificationsMock.mockResolvedValue(notice())
    const router = makeRouter()
    const view = mount(NotificationBell, { global: { plugins: [router] } })
    await flushPromises()

    const bell = view.get('.bell-row')
    expect(bell.attributes('aria-label')).toBe('通知，1 条未读')
    await bell.trigger('click')
    await flushPromises()
    expect(listNotificationsMock).toHaveBeenCalledTimes(2)

    const panel = document.querySelector('.notification-popover')
    expect(panel?.textContent).toContain('校园音乐会')
    expect(panel?.textContent).toContain('即将开始')
    expect(panel?.querySelector('.unread-dot')).toBeTruthy()
    await view.unmount()
  })

  it('marks a notification read and navigates to the activity on click', async () => {
    listNotificationsMock.mockResolvedValue(notice())
    markNotificationReadMock.mockResolvedValue({ unread: 0 })
    const router = makeRouter()
    await router.push('/explore')
    await router.isReady()
    const view = mount(NotificationBell, { global: { plugins: [router] } })
    await flushPromises()
    await view.get('.bell-row').trigger('click')
    await flushPromises()

    ;(document.querySelector('.notification-item') as HTMLButtonElement).click()
    await flushPromises()

    expect(markNotificationReadMock).toHaveBeenCalledWith(7)
    expect(router.currentRoute.value.path).toBe('/activities/42')
    expect(document.querySelector('.notification-popover')).toBeNull()
    await view.unmount()
  })

  it('marks everything read via the read-all button', async () => {
    listNotificationsMock.mockResolvedValue(notice())
    markAllNotificationsReadMock.mockResolvedValue({ unread: 0 })
    const router = makeRouter()
    const view = mount(NotificationBell, { global: { plugins: [router] } })
    await flushPromises()
    await view.get('.bell-row').trigger('click')
    await flushPromises()

    const button = document.querySelector('.read-all') as HTMLButtonElement
    expect(button).toBeTruthy()
    button.click()
    await flushPromises()
    expect(markAllNotificationsReadMock).toHaveBeenCalled()
    expect(document.querySelector('.unread-dot')).toBeNull()
    await view.unmount()
  })

  it('ignores an older refresh after marking all read and stays closed after Escape', async () => {
    let resolve!: (value: NotificationList) => void
    const pending = new Promise<NotificationList>((done) => {
      resolve = done
    })
    listNotificationsMock.mockResolvedValueOnce(notice()).mockReturnValueOnce(pending)
    markAllNotificationsReadMock.mockResolvedValue({ unread: 0 })
    const view = mount(NotificationBell, { global: { plugins: [makeRouter()] } })
    await flushPromises()
    await view.get('.bell-row').trigger('click')
    document.querySelector<HTMLButtonElement>('.read-all')!.click()
    await flushPromises()
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    resolve(notice())
    await flushPromises()
    expect(view.find('.bell-badge').exists()).toBe(false)
    expect(document.querySelector('.notification-popover')).toBeNull()
    view.unmount()
  })
})
