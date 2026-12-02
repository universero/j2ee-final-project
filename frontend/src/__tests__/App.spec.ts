import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import App from '../App.vue'
import router from '../router'

describe('App', () => {
  it('opens an Explore sample through the named activity detail route', async () => {
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
    try {
      await router.push({ name: 'activity-detail', params: { id: -1 } })
      const wrapper = mount(App, { global: { plugins: [router] } })
      try {
        await vi.dynamicImportSettled()
        await flushPromises()
        expect(router.currentRoute.value.params.id).toBe('-1')
        expect(wrapper.get('main h1').text()).toBe('草地音乐会')
      } finally {
        wrapper.unmount()
      }
    } finally {
      scrollTo.mockRestore()
    }
  })
})
