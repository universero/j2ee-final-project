import { ApiError, apiBaseUrl, request } from './request'

export type RegistrationStatus = 'CONFIRMED' | 'CANCELLED'
export type ActionBlockReason =
  | 'LOGIN_REQUIRED'
  | 'ACTIVITY_CREATOR'
  | 'NOT_PUBLISHED'
  | 'ACTIVITY_CANCELLED'
  | 'REGISTRATION_NOT_STARTED'
  | 'REGISTRATION_CLOSED'
  | 'ACTIVITY_STARTED'
  | 'ALREADY_REGISTERED'
  | 'CAPACITY_FULL'
  | 'NOT_REGISTERED'

export interface Registration {
  id: number
  activityId: number
  status: RegistrationStatus
  registeredAt: string
  cancelledAt: string | null
}

// All timestamps use ISO 8601 with an explicit offset, e.g. +08:00.
export interface Activity {
  id: number
  titleFont?: string
  summary?: string
  title: string
  coverUrl: string
  category: string // Display name retained for existing consumers.
  categoryId: number // One leaf category; nature is its parent.
  campus: string
  department: string
  location: string
  startTime: string
  endTime: string
  registrationStart: string
  registrationEnd: string
  description: string
  organizer: { name: string } // Free text; never used for authorization.
  createdBy: number
  publishStatus: 'published' | 'draft' | 'offline' | 'cancelled'
  participantCount: number // CONFIRMED records only.
  capacity: number // Positive integer; no unlimited capacity in this version.
  createdAt: string
  updatedAt: string
  joined: boolean // Derived from myRegistration.status === 'CONFIRMED'.
  myRegistration: Registration | null
  canRegister: boolean
  cannotRegisterReason: ActionBlockReason | null
  canCancel: boolean
  cannotCancelReason: ActionBlockReason | null
  serverTime: string
}

export type SimpleActivity = {
  id: string | number
  title: string
  coverUrl: string
  titleFont?: string
}

interface HotActivityQuery {
  /** 省略时返回全部校区的热门活动。 */
  campus?: string
  /** 返回条数，范围 1–20，后端默认 6。 */
  limit?: number
}

const landingActivitiesOverride: string | undefined =
  import.meta.env.VITE_LANDING_ACTIVITIES_URL || import.meta.env.VITE_LANDING_EVENTS_URL

export const hasLandingActivitiesEndpoint = Boolean(apiBaseUrl || landingActivitiesOverride)

/**
 * GET /activities/hot
 * 按报名人数降序排列，同人数时按开始时间升序。
 * 首页只消费 ActivitySummary 中与封面展示有关的字段。
 * 接口可匿名访问，登录后的 accessToken 通过 Authorization 请求头发送。
 */
export async function fetchLandingActivities(
  signal?: AbortSignal,
  { campus, limit }: HotActivityQuery = {},
  accessToken?: string,
): Promise<SimpleActivity[]> {
  if (!hasLandingActivitiesEndpoint) return []

  const activities = await request(landingActivitiesOverride || '/activities/hot', {
    query: { campus, limit },
    signal,
    headers: accessToken ? { Authorization: `Bearer ${accessToken}` } : undefined,
    allowBareResponse: Boolean(landingActivitiesOverride),
  })

  if (!Array.isArray(activities) || !activities.every(isHotActivity)) {
    throw new Error('热门活动接口返回了无效的活动列表')
  }

  return activities.map(({ id, title, titleFont, coverImageUrl, coverUrl }) => ({
    id,
    title,
    titleFont,
    coverUrl: coverImageUrl?.trim() || coverUrl?.trim() || '/images/landing-party.png',
  }))
}

interface HotActivityCover {
  id: SimpleActivity['id']
  titleFont?: string
  title: string
  coverImageUrl?: string | null
  /** 旧首页接口使用的图片字段。 */
  coverUrl?: string | null
}

function isHotActivity(activity: unknown): activity is HotActivityCover {
  if (typeof activity !== 'object' || activity === null) return false

  return (
    'id' in activity &&
    (typeof activity.id === 'number' ||
      (typeof activity.id === 'string' && activity.id.trim() !== '')) &&
    'title' in activity &&
    typeof activity.title === 'string' &&
    activity.title.trim() !== '' &&
    (!('titleFont' in activity) || typeof activity.titleFont === 'string') &&
    (!('coverImageUrl' in activity) ||
      activity.coverImageUrl === null ||
      typeof activity.coverImageUrl === 'string') &&
    (!('coverUrl' in activity) ||
      activity.coverUrl === null ||
      typeof activity.coverUrl === 'string')
  )
}

export type ActivityCategory =
  'LECTURE' | 'COMPETITION' | 'SPORTS' | 'CLUB' | 'VOLUNTEER' | 'ART' | 'OTHER'

/** GET /activities 的筛选条件，日期按 YYYY-MM-DD 传给后端。 */
export interface ActivityFilters {
  keyword?: string
  campus?: string
  category?: ActivityCategory
  startDate?: string
  endDate?: string
  sort?: 'START_TIME_ASC' | 'HOT_DESC' | 'CREATED_AT_DESC'
}

/** ActivitySummary 中供活动列表展示的字段。正文 description 由详情接口提供。 */
export interface ActivityListItem {
  id: number
  title: string
  coverImageUrl?: string | null
  category: ActivityCategory
  campus: string
  location: string
  /** 开发示例可提供简介，正式列表默认显示地点。 */
  description?: string
  startTime: string
  participantCount: number
}

interface ActivityPage {
  items: ActivityListItem[]
  page: number
  pageSize: number
  total: number
  totalPages: number
}

export interface ActivityDetail extends ActivityListItem {
  description: string
  endTime: string
}

/** 页码从 1 开始，按 totalPages 判断是否还有下一页。 */
export async function listActivities(
  filters: ActivityFilters,
  page: number,
  signal?: AbortSignal,
  { mockOnEmpty = false }: { mockOnEmpty?: boolean } = {},
): Promise<ActivityPage> {
  const pageSize = 12
  const canUseMock = import.meta.env.DEV && import.meta.env.VITE_SHOWCASE !== 'true' && page === 1
  try {
    const result = await request<ActivityPage>('/activities', {
      query: { ...filters, page, pageSize },
      signal,
    })
    if (!canUseMock || !mockOnEmpty || signal?.aborted || result.items.length) return result
  } catch (error) {
    if (!canUseMock || signal?.aborted) throw error
  }

  // 开发环境只在第一页使用示例，避免把示例追加到真实结果之后。
  const { listMockActivities } = await import('@/mocks/activities')
  return listMockActivities(filters, pageSize)
}

export function fetchActivity(id: number, signal?: AbortSignal): Promise<Activity> {
  return request(`/activities/${id}`, { signal, session: true, allowBareResponse: true })
}

export function registerActivity(id: number): Promise<Activity> {
  return request(`/activities/${id}/registrations`, {
    method: 'POST',
    session: true,
    allowBareResponse: true,
  })
}

export function cancelActivityRegistration(id: number): Promise<Activity> {
  return request(`/activities/${id}/registrations/me`, {
    method: 'DELETE',
    session: true,
    allowBareResponse: true,
  })
}

export async function getActivityDetail(
  id: string,
  signal?: AbortSignal,
): Promise<ActivityDetail | Activity> {
  // 示例使用负数 ID，和接口中大于零的真实活动 ID 区分。
  if (import.meta.env.DEV && /^-[1-9]\d*$/.test(id)) {
    const { findMockActivity } = await import('@/mocks/activities')
    const activity = findMockActivity(id)
    if (!activity) throw new ApiError(404)
    return activity
  }

  return fetchActivity(Number(id), signal)
}
