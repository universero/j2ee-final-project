import { request } from './request'

export type RegistrationStatus = 'CONFIRMED' | 'CANCELLED'
export type ActionBlockReason =
  | 'LOGIN_REQUIRED'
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

export function fetchActivity(id: number, signal?: AbortSignal): Promise<Activity> {
  return request(`/activities/${id}`, { signal })
}

// No user ID or profile in the request: the backend uses the authenticated user.
// Return refreshed detail, including counts and action permissions.
export function registerActivity(id: number): Promise<Activity> {
  return request(`/activities/${id}/registrations`, { method: 'POST' })
}

export function cancelActivityRegistration(id: number): Promise<Activity> {
  return request(`/activities/${id}/registrations/me`, { method: 'DELETE' })
}

export type SimpleActivity = {
  id: string | number
  title: string
  coverUrl: string
  titleFont?: string
}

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
    (typeof activity.id === 'number' ||
      (typeof activity.id === 'string' && activity.id.trim() !== '')) &&
    'title' in activity &&
    typeof activity.title === 'string' &&
    activity.title.trim() !== '' &&
    'coverUrl' in activity &&
    typeof activity.coverUrl === 'string' &&
    activity.coverUrl.trim() !== ''
  )
}
