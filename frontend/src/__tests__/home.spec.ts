import { beforeEach, describe, expect, it } from 'vitest'
import {
  changeLocalRegistration,
  emptyActivityForm,
  getLocalDetail,
  getMyActivities,
  saveOwnedActivity,
} from '@/services/myActivities'
import { endDemoSession, hasDemoSession, startDemoSession } from '@/services/session'
import { getProfile, saveDemoProfile } from '@/services/profile'

describe('personal home demo', () => {
  beforeEach(() => {
    window.localStorage.clear()
    window.sessionStorage.clear()
  })
  it('persists an avatar and nickname without assigning admin permissions', async () => {
    const p = await getProfile()
    saveDemoProfile({
      ...p,
      nickname: '新昵称',
      avatarUrl: 'data:image/png;base64,AA',
      roles: ['SYSTEM_ADMIN'],
    })
    const saved = await getProfile()
    expect(saved.nickname).toBe('新昵称')
    expect(saved.avatarUrl).toContain('data:image/png')
    expect(saved.roles).toEqual(['USER'])
  })
  it('rejects registration for a created activity without changing the joined list', async () => {
    startDemoSession()
    const at = (d: number) => new Date(Date.now() + d * 86400000).toISOString()
    const event = await saveOwnedActivity(
      {
        ...emptyActivityForm(),
        title: '我创建的',
        registrationStart: at(-1),
        registrationEnd: at(1),
        startTime: at(2),
        endTime: at(3),
        capacity: 20,
      },
      undefined,
      true,
    )
    expect(getLocalDetail(event.id).cannotRegisterReason).toBe('ACTIVITY_CREATOR')
    expect(() => changeLocalRegistration(event.id, false)).toThrow()
    const list = await getMyActivities()
    expect(list.created.map((e) => e.id)).toContain(event.id)
    expect(list.joined).toEqual([])
    expect(getLocalDetail('demo').canRegister).toBe(true)
  })
  it('ends the session without deleting profile or activity data', async () => {
    startDemoSession()
    const p = await getProfile()
    saveDemoProfile({ ...p, nickname: '保留资料' })
    endDemoSession()
    expect(hasDemoSession()).toBe(false)
    expect((await getProfile()).nickname).toBe('保留资料')
  })
})
