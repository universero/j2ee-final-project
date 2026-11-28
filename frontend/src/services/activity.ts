// 活动定义
export interface Activity {
  id: number              // 活动ID
  title: string           // 活动标题
  coverUrl: string
  category: string        // 活动类别
  campus: string          // 活动校区
  department: string      // 活动主办部门
  location: string        // 活动地点
  startTime: string       // 活动开始时间
  endTime: string         // 活动结束时间
  description: string     // 活动描述
  organizer: {
    id: number            // 组织者ID
    name: string          // 组织者名称
    type: string          // 组织者类型
  }
  publishStatus: 'published' | 'draft'  // 活动发布状态
  participantCount: number  // 活动参与人数
  capacity: number          // 活动容量
  createdAt: string         // 活动创建时间
  updatedAt: string         // 活动更新时间
  joined: boolean           // 当前用户是否已加入活动
}

export type SimpleActivity = Pick<Activity, 'id' | 'title' | 'coverUrl'>

// Set VITE_LANDING_ACTIVITIES_URL to an endpoint returning a JSON array of SimpleActivity.
const landingActivitiesUrl: string | undefined =
  import.meta.env.VITE_LANDING_ACTIVITIES_URL || import.meta.env.VITE_LANDING_EVENTS_URL

export const hasLandingActivitiesEndpoint = Boolean(landingActivitiesUrl)

export async function fetchLandingActivities(signal?: AbortSignal): Promise<SimpleActivity[]> {
  if (!landingActivitiesUrl) return []

  const response = await fetch(landingActivitiesUrl, {
    headers: { Accept: 'application/json' },
    signal,
  })

  if (!response.ok) {
    throw new Error(`Landing activities request failed (${response.status})`)
  }

  const activities: unknown = await response.json()
  if (!Array.isArray(activities) || !activities.every(isLandingActivity)) {
    throw new Error('Invalid landing activities response')
  }

  return activities
}

function isLandingActivity(activity: unknown): activity is SimpleActivity {
  if (typeof activity !== 'object' || activity === null) return false

  return (
    'id' in activity &&
    typeof activity.id === 'number' &&
    'title' in activity &&
    typeof activity.title === 'string' &&
    activity.title.trim() !== '' &&
    'coverUrl' in activity &&
    typeof activity.coverUrl === 'string' &&
    activity.coverUrl.trim() !== ''
  )
}
