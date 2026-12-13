import { hasDemoSession } from './session'
import { request } from './request'
import { accountBackend, accountRequest } from './account'
import type { Activity } from './activity'
import { activityCategories } from '@/constants/activityCategories'

// Disable explicitly when backend endpoints and authentication are ready.
export const activityDemoMode = import.meta.env.VITE_ACTIVITY_DEMO !== 'false'
export interface ActivityForm {
  titleFont: string
  title: string
  coverUrl: string
  categoryId: number | null
  campus: string
  location: string
  organizerName: string
  summary: string
  description: string
  registrationStart: string
  registrationEnd: string
  startTime: string
  endTime: string
  capacity: number | null
}
export interface OwnedActivity extends ActivityForm {
  id: string
  publishStatus: 'draft' | 'published'
  updatedAt: string
}
export interface ActivityListItem {
  id: string
  titleFont?: string
  title: string
  coverUrl: string
  startTime: string
<<<<<<< Updated upstream
=======
  campus?: string
  location?: string
>>>>>>> Stashed changes
  publishStatus: 'draft' | 'published' | 'offline' | 'cancelled'
  joined?: boolean
}
interface DemoDatabase {
  events: OwnedActivity[]
  joined: string[]
  studentActivitiesSeeded?: boolean
}
const key = 'actiful.activities.demo.v1'
export function emptyActivityForm(): ActivityForm {
  return {
    title: '',
    titleFont: 'sans',
    coverUrl: '',
    categoryId: null,
    campus: '',
    location: '',
    organizerName: '',
    summary: '',
    description: '',
    registrationStart: '',
    registrationEnd: '',
    startTime: '',
    endTime: '',
    capacity: null,
  }
}
function sampleActivity(): OwnedActivity {
  const at = (days: number) => new Date(Date.now() + days * 86400000).toISOString()
  return {
    ...emptyActivityForm(),
    id: 'demo',
    title: '把周末，交给音乐。',
    coverUrl: '/images/campus-music-portrait.webp',
    categoryId: 104,
    campus: '主校区',
    location: '大学生活动中心 · 露天草坪',
    organizerName: '校学生会 · 校园音乐社',
    description:
      '晚风、草坪，还有喜欢的旋律。\n\n和校园乐队一起，在草坪上找到同频的人。活动免费，建议提前 15 分钟到场。',
    registrationStart: at(-3),
    registrationEnd: at(5),
    startTime: at(7),
    endTime: at(7 + 2 / 24),
    capacity: 120,
    publishStatus: 'published',
    updatedAt: at(-1),
  }
}
const studentActivities = [
  { id: 'demo', joined: true },
  {
    id: 'local-student-volunteer',
    joined: true,
    title: '校园志愿服务日',
    campus: '主校区',
    location: '青年志愿者服务中心',
    image: 'campus-volunteers.webp',
    category: 301,
  },
  {
    id: 'local-student-club-fair',
    joined: true,
    title: '校园社团开放日',
    campus: '东校区',
    location: '学生活动广场',
    image: 'campus-club-fair.webp',
    category: 104,
  },
  {
    id: 'local-student-music',
    joined: false,
    title: '草坪音乐分享会',
    campus: '主校区',
    location: '图书馆南侧草坪',
    image: 'campus-music.webp',
    category: 104,
  },
  {
    id: 'local-student-cleanup',
    joined: false,
    title: '校园环保行动',
    campus: '东校区',
    location: '东门志愿服务站',
    image: 'campus-volunteers-portrait.webp',
    category: 301,
  },
  {
    id: 'local-student-book-club',
    joined: false,
    title: '周末读书交流会',
    campus: '主校区',
    location: '图书馆二楼研讨室',
    image: 'campus-club-fair-portrait.webp',
    category: 101,
  },
] as const

function seedStudentActivities(db: DemoDatabase) {
  if (db.studentActivitiesSeeded) return
  studentActivities.forEach((sample, index) => {
    if (sample.id !== 'demo') {
      const base = sampleActivity()
      const start = Date.parse(base.startTime) + index * 86400000
      db.events.push({
        ...base,
        id: sample.id,
        title: sample.title,
        campus: sample.campus,
        location: sample.location,
        coverUrl: '/images/' + sample.image,
        categoryId: sample.category,
        organizerName: sample.joined ? '校园活动中心' : '张同学',
        description: '请提前 10 分钟到达活动地点签到。',
        startTime: new Date(start).toISOString(),
        endTime: new Date(start + 7200000).toISOString(),
      })
    }
    if (sample.joined && !db.joined.includes(sample.id)) db.joined.push(sample.id)
  })
  db.studentActivitiesSeeded = true
  writeDemo(db)
}

function isOtherOrganizer(id: string) {
  return studentActivities.some((sample) => sample.id === id && sample.joined)
}

function readDemo(): DemoDatabase {
  const raw = window.localStorage.getItem(key)
  if (raw) {
    try {
      const value = JSON.parse(raw)
      if (Array.isArray(value.events) && Array.isArray(value.joined)) {
        if (!value.events.some((e: OwnedActivity) => e.id === 'demo'))
          value.events.push(sampleActivity())
        return value
      }
    } catch {
      /* Report corrupt data; never overwrite it silently. */
    }
    throw new Error('活动数据无法读取，请检查浏览器存储。')
  }
  return { events: [sampleActivity()], joined: [] }
}
function writeDemo(db: DemoDatabase) {
  try {
    window.localStorage.setItem(key, JSON.stringify(db))
  } catch {
    throw new Error('保存失败：浏览器存储空间不足或已禁用，请缩小图片后重试。')
  }
}
function asList(event: OwnedActivity): ActivityListItem {
  return { ...event, title: event.title || '未命名活动' }
}
export async function getMyActivities(): Promise<{
  joined: ActivityListItem[]
  created: ActivityListItem[]
}> {
  if (!activityDemoMode)
    return request('/me/activities', { session: true, allowBareResponse: true })
  const isStudent =
    import.meta.env.DEV && accountBackend && (await accountRequest<{ id: number }>('/me')).id === 1
  const db = readDemo()
  if (isStudent) seedStudentActivities(db)
  const visible = db.events.filter(
    (event) =>
      !db.studentActivitiesSeeded ||
      isStudent ||
      !studentActivities.some((sample) => sample.id === event.id),
  )
  return {
    joined: visible
      .filter((e) => db.joined.includes(e.id) && e.publishStatus === 'published')
      .map(asList),
    created: visible
      .filter((e) => !isOtherOrganizer(e.id))
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
      .map(asList),
  }
}
export async function getOwnedActivity(id: string): Promise<OwnedActivity> {
  if (!activityDemoMode)
    return request(`/me/activities/${encodeURIComponent(id)}`, {
      session: true,
      allowBareResponse: true,
    })
  const event = readDemo().events.find((e) => e.id === id && e.id !== 'demo')
  if (!event) throw new Error('草稿不存在，或不属于当前用户。')
  return { ...emptyActivityForm(), ...event }
}
export async function saveOwnedActivity(
  form: ActivityForm,
  id?: string,
  publish = false,
): Promise<OwnedActivity> {
  if (!activityDemoMode) {
    // Save and publish atomically; a draft does not become public until validation succeeds.
    return request(id ? `/me/activities/${encodeURIComponent(id)}` : '/me/activities', {
      method: id ? 'PUT' : 'POST',
      session: true,
      allowBareResponse: true,
      json: { ...form, publishStatus: publish ? 'published' : 'draft' },
    })
  }
  const db = readDemo()
  const existing = id ? db.events.find((e) => e.id === id) : undefined
  if (id && (!existing || existing.publishStatus !== 'draft'))
    throw new Error('只能编辑自己的草稿。')
  const event: OwnedActivity = {
    ...form,
    id: id || `local-${crypto.randomUUID()}`,
    publishStatus: publish ? 'published' : 'draft',
    updatedAt: new Date().toISOString(),
  }
  db.events = [event, ...db.events.filter((e) => e.id !== event.id)]
  writeDemo(db)
  return { ...emptyActivityForm(), ...event }
}
export function getLocalDetail(id: string): Activity {
  const db = readDemo()
  const e = db.events.find((e) => e.id === id && e.publishStatus === 'published')
  if (!e) throw new Error('活动不存在或尚未发布。')
  const joined = db.joined.includes(id)
  const now = Date.now()
  const reason = !hasDemoSession()
    ? 'LOGIN_REQUIRED'
    : !isOtherOrganizer(e.id)
      ? 'ACTIVITY_CREATOR'
      : joined
        ? 'ALREADY_REGISTERED'
        : now < Date.parse(e.registrationStart)
          ? 'REGISTRATION_NOT_STARTED'
          : now >= Date.parse(e.registrationEnd)
            ? 'REGISTRATION_CLOSED'
            : null
  return {
    ...e,
    id: 1,
    categoryId: e.categoryId!,
    capacity: e.capacity!,
    category:
      activityCategories.flatMap((g) => [...g.children]).find((c) => c.id === e.categoryId)?.name ||
      '',
    department: '',
    organizer: { name: e.organizerName },
    createdBy: isOtherOrganizer(e.id) ? 2 : 1,
    createdAt: e.updatedAt,
    participantCount: (e.id === 'demo' ? 86 : 0) + (joined ? 1 : 0),
    joined,
    myRegistration: joined
      ? { id: 1, activityId: 1, status: 'CONFIRMED', registeredAt: e.updatedAt, cancelledAt: null }
      : null,
    canRegister: !reason,
    cannotRegisterReason: reason,
    canCancel:
      joined && now >= Date.parse(e.registrationStart) && now < Date.parse(e.registrationEnd),
    cannotCancelReason: !joined
      ? 'NOT_REGISTERED'
      : now >= Date.parse(e.registrationEnd)
        ? 'REGISTRATION_CLOSED'
        : now < Date.parse(e.registrationStart)
          ? 'REGISTRATION_NOT_STARTED'
          : null,
    serverTime: new Date().toISOString(),
  }
}
export function changeLocalRegistration(id: string, cancel: boolean): Activity {
  if (!hasDemoSession()) throw new Error('请先登录演示账号。')
  const current = getLocalDetail(id)
  if (cancel ? !current.canCancel : !current.canRegister)
    throw new Error('当前不可操作，请刷新活动状态。')
  const db = readDemo()
  db.joined = cancel ? db.joined.filter((v) => v !== id) : [...new Set([...db.joined, id])]
  writeDemo(db)
  return getLocalDetail(id)
}

export interface PublicActivityItem extends ActivityListItem {
  campus: string
  categoryId: number | null
  summary?: string
}
export async function getPublishedActivities(): Promise<PublicActivityItem[]> {
  if (!activityDemoMode)
    return request('/activities').then((value) => (value as { items: PublicActivityItem[] }).items)
  return readDemo()
    .events.filter((event) => event.publishStatus === 'published')
    .sort((a, b) => a.startTime.localeCompare(b.startTime))
    .map((event) => ({
      ...asList(event),
      campus: event.campus,
      categoryId: event.categoryId,
      summary: event.summary || event.description,
    }))
}
