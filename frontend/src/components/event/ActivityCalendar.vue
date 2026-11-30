<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { ChevronLeft, ChevronRight } from 'lucide-vue-next'
import {
  getActivityDetail,
  listActivities,
  type ActivityFilters,
  type ActivityListItem,
} from '@/services/activity'
import { formatActivityTime, getActivityDate } from '@/utils/activityTime'

const props = defineProps<{ filters: ActivityFilters; initialDate?: string }>()
const initial = new Date(
  `${props.initialDate ?? getActivityDate(new Date().toISOString())}T00:00:00Z`,
)
const month = ref(new Date(Date.UTC(initial.getUTCFullYear(), initial.getUTCMonth(), 1)))
const activities = ref<ActivityListItem[]>([])
const loading = ref(true)
const failed = ref(false)
const retry = ref(0)
const weekdays = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']

function dateKey(date: Date) {
  return date.toISOString().slice(0, 10)
}

const monthLabel = computed(
  () => `${month.value.getUTCFullYear()} 年 ${month.value.getUTCMonth() + 1} 月`,
)
const days = computed(() => {
  const year = month.value.getUTCFullYear()
  const monthIndex = month.value.getUTCMonth()
  const firstWeekday = (month.value.getUTCDay() + 6) % 7
  const lastDay = new Date(Date.UTC(year, monthIndex + 1, 0)).getUTCDate()
  const count = Math.ceil((firstWeekday + lastDay) / 7) * 7
  const byDate = new Map<string, ActivityListItem[]>()
  for (const activity of activities.value) {
    const key = getActivityDate(activity.startTime)
    const dayActivities = byDate.get(key) ?? []
    dayActivities.push(activity)
    byDate.set(key, dayActivities)
  }

  return Array.from({ length: count }, (_, index) => {
    const date = new Date(Date.UTC(year, monthIndex, index - firstWeekday + 1))
    const key = dateKey(date)
    const inMonth = date.getUTCMonth() === monthIndex
    return {
      key,
      number: date.getUTCDate(),
      inMonth,
      activities: inMonth ? (byDate.get(key) ?? []) : [],
    }
  })
})

function moveMonth(offset: number) {
  month.value = new Date(
    Date.UTC(month.value.getUTCFullYear(), month.value.getUTCMonth() + offset, 1),
  )
}

interface ActivityPreview {
  activity: ActivityListItem
  description?: string
  left: number
  top: number
  width: number
}

const preview = ref<ActivityPreview>()
const descriptions = new Map<number, string>()
let previewRequest: AbortController | undefined
let previewTimer: ReturnType<typeof setTimeout> | undefined

function closePreview() {
  clearTimeout(previewTimer)
  previewRequest?.abort()
  preview.value = undefined
}

function showPreview(activity: ActivityListItem, event: Event) {
  if (event instanceof PointerEvent && event.pointerType === 'touch') return

  closePreview()
  const entry = event.currentTarget as HTMLElement
  const bounds = entry.getBoundingClientRect()
  const day = entry.closest('.calendar-day')?.getBoundingClientRect() ?? bounds
  const margin = 12
  const leftSpace = day.left - margin * 2
  const rightSpace = window.innerWidth - day.right - margin * 2
  const sideSpace = Math.max(leftSpace, rightSpace)
  const beside = sideSpace >= 240
  const width = Math.min(380, beside ? sideSpace : window.innerWidth - margin * 2)
  const previewHeight = width * 0.625 + 112
  const left = beside
    ? rightSpace >= leftSpace
      ? day.right + margin
      : day.left - width - margin
    : Math.max(margin, Math.min(bounds.left, window.innerWidth - width - margin))
  const top = beside
    ? bounds.top
    : window.innerHeight - day.bottom >= day.top
      ? day.bottom + margin
      : day.top - previewHeight - margin
  const description = activity.description || descriptions.get(activity.id)
  preview.value = {
    activity,
    description,
    left,
    top: Math.max(margin, Math.min(top, window.innerHeight - previewHeight - margin)),
    width,
  }

  if (description) return

  const controller = new AbortController()
  previewRequest = controller
  previewTimer = setTimeout(async () => {
    try {
      const detail = await getActivityDetail(String(activity.id), controller.signal)
      if (controller.signal.aborted || preview.value?.activity.id !== activity.id) return
      descriptions.set(activity.id, detail.description)
      preview.value.description = detail.description
    } catch {
      // 列表提供的地点仍可在预览中显示。
    }
  }, 150)
}

watch(
  () => props.filters,
  ({ startDate, endDate }) => {
    const first = dateKey(month.value)
    const last = dateKey(
      new Date(Date.UTC(month.value.getUTCFullYear(), month.value.getUTCMonth() + 1, 0)),
    )
    const boundary =
      startDate && startDate > last ? startDate : endDate && endDate < first ? endDate : undefined
    if (boundary) month.value = new Date(`${boundary.slice(0, 7)}-01T00:00:00Z`)
  },
)

watch(
  [month, () => props.filters, retry],
  async ([first, filters], _, onCleanup) => {
    const controller = new AbortController()
    const { signal } = controller
    onCleanup(() => controller.abort())
    closePreview()
    activities.value = []
    failed.value = false
    loading.value = true

    const monthStart = dateKey(first)
    const monthEnd = dateKey(new Date(Date.UTC(first.getUTCFullYear(), first.getUTCMonth() + 1, 0)))
    const startDate =
      filters.startDate && filters.startDate > monthStart ? filters.startDate : monthStart
    const endDate = filters.endDate && filters.endDate < monthEnd ? filters.endDate : monthEnd

    try {
      if (startDate > endDate) return

      const seen = new Set<number>()
      let page = 1
      while (!signal.aborted) {
        const result = await listActivities({ ...filters, startDate, endDate }, page, signal, {
          mockOnEmpty: true,
        })
        if (signal.aborted) return

        for (const activity of result.items) {
          if (seen.has(activity.id)) continue
          seen.add(activity.id)
          activities.value.push(activity)
        }

        if (result.page >= result.totalPages) break
        page = Math.max(page, result.page) + 1
      }
    } catch {
      if (!signal.aborted) failed.value = true
    } finally {
      if (!signal.aborted) loading.value = false
    }
  },
  { immediate: true },
)

onMounted(() => window.addEventListener('scroll', closePreview, true))
onUnmounted(() => {
  window.removeEventListener('scroll', closePreview, true)
  closePreview()
})
</script>

<template>
  <section aria-labelledby="activity-calendar-title" class="flex h-svh flex-col pb-4">
    <header class="mb-4 flex shrink-0 items-center justify-between gap-3">
      <div class="flex items-baseline gap-3">
        <h2 id="activity-calendar-title" class="text-xl font-bold sm:text-3xl">活动日历</h2>
        <p class="hidden text-sm text-neutral-400 sm:block">看看这个月校园里有什么活动。</p>
      </div>
      <div class="flex items-center gap-1 sm:gap-3">
        <button type="button" class="calendar-arrow" aria-label="上个月" @click="moveMonth(-1)">
          <ChevronLeft :size="18" aria-hidden="true" />
        </button>
        <p class="whitespace-nowrap text-sm font-semibold sm:text-base" aria-live="polite">
          {{ monthLabel }}
        </p>
        <button type="button" class="calendar-arrow" aria-label="下个月" @click="moveMonth(1)">
          <ChevronRight :size="18" aria-hidden="true" />
        </button>
      </div>
    </header>

    <div class="calendar-scroll min-h-0 flex-1 overflow-x-auto rounded-xl border border-white/12">
      <div
        class="grid h-full min-w-[44rem] grid-cols-7 gap-px bg-white/10"
        :style="{ gridTemplateRows: `auto repeat(${days.length / 7}, minmax(0, 1fr))` }"
      >
        <div
          v-for="day in weekdays"
          :key="day"
          class="bg-neutral-900 p-2 text-center text-xs font-semibold text-neutral-300"
        >
          {{ day }}
        </div>
        <div
          v-for="day in days"
          :key="day.key"
          class="calendar-day relative min-h-0 min-w-0"
          :class="day.inMonth ? 'bg-neutral-950' : 'bg-neutral-900/95 text-neutral-600'"
        >
          <div class="absolute inset-0 flex flex-col p-1.5 sm:p-2">
            <time :datetime="day.key" class="mb-1.5 block px-0.5 text-xs font-semibold">
              {{ day.number }}
            </time>
            <ul
              v-if="day.activities.length"
              class="calendar-day-activities grid gap-1.5"
              :class="{ 'calendar-day-activities--multiple': day.activities.length > 1 }"
            >
              <li v-for="activity in day.activities" :key="activity.id" class="min-w-0">
                <RouterLink
                  :to="{ name: 'activity-detail', params: { activityId: activity.id } }"
                  :aria-describedby="
                    preview?.activity.id === activity.id ? 'calendar-activity-preview' : undefined
                  "
                  class="calendar-entry flex min-w-0 gap-1.5 rounded-md bg-white/8 p-1 text-xs font-semibold text-white hover:bg-white/15 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-white"
                  @pointerenter="showPreview(activity, $event)"
                  @pointerleave="closePreview"
                  @focus="showPreview(activity, $event)"
                  @blur="closePreview"
                  @keydown.esc.stop="closePreview"
                >
                  <img
                    :src="activity.coverImageUrl || '/images/landing-party.png'"
                    alt=""
                    loading="lazy"
                    class="calendar-entry-cover shrink-0 rounded object-cover"
                  />
                  <span class="min-w-0 truncate">{{ activity.title }}</span>
                </RouterLink>
              </li>
            </ul>
          </div>
        </div>
      </div>
    </div>

    <div class="shrink-0 text-sm text-neutral-400 not-empty:mt-3" aria-live="polite">
      <p v-if="loading">正在加载本月活动…</p>
      <p v-else-if="failed">
        本月活动暂时无法完整加载。
        <button type="button" class="text-white underline" @click="retry += 1">重试</button>
      </p>
      <p v-else-if="!activities.length">本月没有符合条件的活动。</p>
    </div>

    <Teleport to="body">
      <div
        v-if="preview"
        id="calendar-activity-preview"
        role="tooltip"
        class="pointer-events-none fixed z-50 overflow-hidden rounded-xl border border-white/15 bg-neutral-900 text-sm text-white shadow-xl"
        :style="{ left: `${preview.left}px`, top: `${preview.top}px`, width: `${preview.width}px` }"
      >
        <img
          :src="preview.activity.coverImageUrl || '/images/landing-party.png'"
          alt=""
          class="aspect-[8/5] w-full object-cover"
        />
        <div class="p-3">
          <p class="truncate font-bold">{{ preview.activity.title }}</p>
          <div class="mt-1 flex flex-wrap gap-x-3 gap-y-1 text-xs text-neutral-300">
            <time :datetime="preview.activity.startTime">
              {{ formatActivityTime(preview.activity.startTime) }}
            </time>
            <span>{{ preview.activity.participantCount }} 人参加</span>
          </div>
          <p class="mt-2 line-clamp-3 text-xs leading-relaxed text-neutral-400">
            {{ preview.description || preview.activity.location }}
          </p>
        </div>
      </div>
    </Teleport>
  </section>
</template>

<style scoped>
.calendar-scroll,
.calendar-day-activities {
  scrollbar-width: none;
}

.calendar-day-activities {
  min-height: 0;
  flex: 1;
  align-content: start;
  overflow-y: auto;
  overscroll-behavior-y: contain;
  overflow-anchor: none;
}

.calendar-entry {
  flex-direction: column;
}

.calendar-entry-cover {
  width: 100%;
  aspect-ratio: 3 / 2;
}

.calendar-day-activities--multiple .calendar-entry {
  flex-direction: row;
  align-items: center;
}

.calendar-day-activities--multiple .calendar-entry-cover {
  width: 36%;
  aspect-ratio: 1;
}

.calendar-arrow {
  display: grid;
  min-width: 2rem;
  height: 2rem;
  place-items: center;
  border: 1px solid rgb(255 255 255 / 16%);
  border-radius: 0.55rem;
  cursor: pointer;
}

.calendar-arrow:hover {
  background: rgb(255 255 255 / 12%);
}
</style>
