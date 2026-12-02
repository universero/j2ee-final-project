import { describe, it, expect, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import ActivityCalendar from '@/components/event/ActivityCalendar.vue'
import { installRouteGuards } from '@/router/guards'
import { startDemoSession } from '@/services/session'
import { activityReturnPath } from '@/utils/activityNavigation'
import { listActivities } from '@/services/activity'
vi.mock('@/services/activity', () => ({ listActivities: vi.fn(), getActivityDetail: vi.fn() }))

describe('activity entry and return navigation', () => {
  it.each(['/home', '/explore?campus=Putuo', '/me/activities?tab=drafts', '/'])(
    'remembers entry from %s',
    async (source) => {
      startDemoSession()
      const component = { template: '<div />' }
      const router = createRouter({
        history: createMemoryHistory(),
        routes: [
          { path: '/', name: 'landing', component },
          { path: '/home', name: 'home', component },
          { path: '/explore', name: 'explore', component },
          { path: '/me/activities', name: 'my-activities', component },
          { path: '/activities/:id', name: 'activity-detail', component },
        ],
      })
      installRouteGuards(router)
      await router.push(source)
      await router.push('/activities/123')
      expect(router.currentRoute.value.query.returnTo).toBe(source)
      const url = router.currentRoute.value.fullPath
      await router.replace(url)
      expect(activityReturnPath(router.currentRoute.value.query.returnTo)).toBe(source)
    },
  )
  it.each(['https://example.com', '//example.com', '/activities/1', '/login', '/home\\evil'])(
    'rejects invalid return path %s',
    (path) => {
      expect(activityReturnPath(path)).toBe('/explore')
    },
  )
})

describe('personal month calendar', () => {
  it('uses supplied personal activities, filters other months and never fetches public events', async () => {
    vi.mocked(listActivities).mockClear()
    const now = new Date()
    const key = new Intl.DateTimeFormat('sv-SE', {
      timeZone: 'Asia/Shanghai',
      year: 'numeric',
      month: '2-digit',
    }).format(now)
    const base = { category: 'OTHER' as const, campus: '', location: '', participantCount: 0 }
    const wrapper = mount(ActivityCalendar, {
      props: {
        currentMonthOnly: true,
        personalItems: [
          {
            ...base,
            id: 'mine',
            title: '本月自己的活动',
            startTime: `${key}-10T12:00:00+08:00`,
            relationship: '我创建的',
          },
          { ...base, id: 'past', title: '其他月份活动', startTime: '2001-01-01T12:00:00+08:00' },
        ],
      },
      global: { stubs: { RouterLink: { template: '<a><slot /></a>' }, Teleport: true } },
    })
    await flushPromises()
    expect(wrapper.text()).toContain('本月自己的活动')
    expect(wrapper.text()).toContain('我创建的')
    expect(wrapper.text()).not.toContain('其他月份活动')
    expect(wrapper.find('[aria-label="上个月"]').exists()).toBe(false)
    expect(wrapper.find('[aria-label="下个月"]').exists()).toBe(false)
    expect(listActivities).not.toHaveBeenCalled()
    wrapper.unmount()
  })
})
