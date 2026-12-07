import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import ActivityAgent from '@/components/event/ActivityAgent.vue'
import { accountRequest } from '@/services/account'

vi.mock('@/services/account', () => ({ accountRequest: vi.fn() }))

it('sends selected options alone and combines a later selection with custom text', async () => {
  const view = mount(ActivityAgent, { global: { stubs: { RouterLink: true } } })
  await view.get('.launcher').trigger('click')
  const send = view.get('button[aria-label="发送"]')
  expect(send.attributes('disabled')).toBeDefined()
  await view.get('.chips button').trigger('click')
  expect(view.get('.composer .tag').text()).toBe('交流体验')
  expect(send.attributes('disabled')).toBeUndefined()
  await view.get('form').trigger('submit')
  expect(view.get('strong').text()).toContain('哪段时间')
  await view.get('button[aria-pressed="false"]').trigger('click')
  await view.get('input').setValue('下午两点以后')
  await view.get('input').trigger('blur')
  expect(view.findAll('.composer .tag').map((tag) => tag.text())).toEqual(['今天', '下午两点以后'])
  vi.mocked(accountRequest).mockResolvedValue({
    answers: ['交流体验', '今天下午两点以后', '', ''],
    items: [],
  })
  await view.get('form').trigger('submit')
  await flushPromises()
  expect(accountRequest).toHaveBeenCalledWith(
    '/activity-agent',
    'POST',
    expect.objectContaining({
      answers: ['交流体验', '今天', '', ''],
      input: '下午两点以后',
    }),
  )
})
