import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { expect, it, vi } from 'vitest'
import ExplorePage from '@/views/events/ExplorePage.vue'
import { listActivities } from '@/services/activity'

vi.mock('@/services/activity', () => ({ listActivities: vi.fn() }))

it('limits filtered previews, pages a single campus and restores the overview', async () => {
  vi.mocked(listActivities).mockImplementation(async ({ campus }, page) => {
    const total = campus === '临港校区' ? 5 : 15
    const items = Array.from({ length: Math.min(12, total - (page - 1) * 12) }, (_, i) => ({
      id: i + 12 * (page - 1) + 1,
      campus: campus!,
      title: campus + '音乐会' + i,
      category: 'ART' as const,
      location: '礼堂',
      participantCount: 8,
      startTime: '2026-12-15T10:00:00+08:00',
    }))
    return { items, page, total, totalPages: Math.ceil(total / 12), pageSize: 12 }
  })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/explore', name: 'explore', component: ExplorePage },
      { path: '/activities/:id', name: 'activity-detail', component: { template: '<div />' } },
    ],
  })
  await router.push('/explore?category=ART')
  const wrapper = mount(ExplorePage, {
    global: { plugins: [router], stubs: { ActivityAgent: true } },
  })
  await flushPromises()
  const counts = () => wrapper.findAll('ul').map((ul) => ul.findAll('li').length)
  expect(counts()).toEqual([8, 8, 5])
  expect(wrapper.findAll('a[aria-label^="探索更多"]')).toHaveLength(2)
  await wrapper.get('a[aria-label="探索更多闵行校区活动"]').trigger('click')
  await flushPromises()
  expect(counts()).toEqual([12])
  expect(wrapper.get('ul').classes()).toContain('lg:grid-cols-3')
  await wrapper.get('nav a').trigger('click')
  await flushPromises()
  expect(counts()).toEqual([3])
  expect(router.currentRoute.value.query).toMatchObject({
    view: 'Minhang',
    category: 'ART',
    page: '2',
  })
  await wrapper.get('#explore-activity-view a').trigger('click')
  await flushPromises()
  expect(counts()).toEqual([8, 8, 5])
  expect(router.currentRoute.value.query).toEqual({ category: 'ART' })
  wrapper.unmount()
})

it('keeps the previous results until all campuses settle and hides empty campuses', async () => {
  let finish!: () => void
  const delayed = new Promise<void>((resolve) => {
    finish = resolve
  })
  vi.mocked(listActivities).mockImplementation(async ({ campus, keyword }) => {
    if (keyword === 'test' && campus === '临港校区') await delayed
    const items =
      !keyword || (keyword === 'test' && campus === '闵行校区')
        ? [
            {
              id: 1,
              title: keyword || '原活动',
              campus: campus!,
              location: '礼堂',
              participantCount: 3,
              category: 'ART' as const,
              startTime: '2026-12-15T10:00:00+08:00',
            },
          ]
        : []
    return { items, page: 1, pageSize: 12, total: items.length, totalPages: items.length }
  })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/explore', name: 'explore', component: ExplorePage },
      { path: '/activities/:id', name: 'activity-detail', component: { template: '<div/>' } },
    ],
  })
  await router.push('/explore')
  const wrapper = mount(ExplorePage, {
    global: { plugins: [router], stubs: { ActivityAgent: true } },
  })
  await flushPromises()
  const hero = wrapper.get('.explore-hero').element
  await router.replace('/explore?keyword=test')
  await flushPromises()
  expect(wrapper.findAll('h2')).toHaveLength(3)
  expect(wrapper.text()).toContain('原活动')
  finish()
  await flushPromises()
  expect(wrapper.findAll('h2')).toHaveLength(1)
  expect(wrapper.get('h2').text()).toContain('闵行校区')
  await router.replace('/explore?keyword=none')
  await flushPromises()
  expect(wrapper.get('#explore-activity-view').text()).toBe('没有符合条件的活动')
  expect(wrapper.get('.explore-hero').element).toBe(hero)
  wrapper.unmount()
})
