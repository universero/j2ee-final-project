<script setup lang="ts">
import { computed, ref, nextTick, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { CalendarDays, List, SlidersHorizontal, UsersRound } from 'lucide-vue-next'
import { listActivities, type ActivityFilters, type ActivityListItem } from '@/services/activity'
import ActivityCalendar from '@/components/event/ActivityCalendar.vue'
import ActivityAgent from '@/components/event/ActivityAgent.vue'
import { formatActivityTime, getActivityDate } from '@/utils/activityTime'

const campuses = [
  { name: 'Putuo', label: '普陀校区' },
  { name: 'Minhang', label: '闵行校区' },
  { name: 'Lingang', label: '临港校区' },
]

const categories = {
  LECTURE: '讲座',
  COMPETITION: '竞赛',
  SPORTS: '体育',
  CLUB: '社团',
  VOLUNTEER: '志愿服务',
  ART: '文艺',
  OTHER: '其他',
}

interface ActivityGroup {
  name: string
  campus?: string
  items: ActivityListItem[]
  page: number
  totalPages: number
  total: number
  failed: boolean
}

const keyword = ref('')
const campus = ref('')
const category = ref<NonNullable<ActivityFilters['category']> | ''>('')
const startDate = ref('')
const endDate = ref('')
const filterError = ref('')
const filterHovered = ref(false)
const filterOpened = ref(false)
const filterPanelVisible = computed(() => filterHovered.value || filterOpened.value)
const filters = ref<ActivityFilters>({})
const groups = ref<ActivityGroup[]>([])
const loading = ref(false)
const calendarOpen = ref(false)
const calendarStart = ref<string>()

function toggleCalendar() {
  if (!calendarOpen.value) {
    const firstActivity = groups.value.find((group) => group.items.length)?.items[0]
    calendarStart.value =
      filters.value.startDate ??
      (firstActivity ? getActivityDate(firstActivity.startTime) : filters.value.endDate)
    closeFilterPanel()
  }
  calendarOpen.value = !calendarOpen.value
  if (!calendarOpen.value && !groups.value.length) void loadPage()
}
const route = useRoute()
const router = useRouter()
const previewSize = 8
const expanded = computed(() => campuses.find((c) => c.name === route.query.view))
const page = computed(() => {
  const n = Number(route.query.page)
  return expanded.value && Number.isSafeInteger(n) && n > 0 ? n : 1
})
function destination(view?: string, number = 1) {
  return {
    name: 'explore',
    query: { ...route.query, view, page: number > 1 ? String(number) : undefined },
  }
}
const hasFailed = computed(() => groups.value.some((group) => group.failed))
const visibleGroups = computed(() => groups.value.filter((group) => group.items.length))
const resultVersion = ref(0)
let controller: AbortController

function toggleFilters() {
  filterOpened.value = !filterOpened.value
  filterHovered.value = false
}

function closeFilterPanel() {
  filterHovered.value = false
  filterOpened.value = false
}

function closeFiltersOnFocusOut(event: FocusEvent) {
  const disclosure = event.currentTarget as HTMLElement
  if (!disclosure.contains(event.relatedTarget as Node | null)) closeFilterPanel()
}

function applyFilters() {
  if (startDate.value && endDate.value && startDate.value > endDate.value) {
    filterError.value = '结束日期不能早于开始日期。'
    return
  }

  filterError.value = ''
  const stay = expanded.value && campus.value === expanded.value.label
  void router.replace({
    name: 'explore',
    query: {
      keyword: keyword.value.trim() || undefined,
      campus: stay ? route.query.campus : campus.value || undefined,
      category: category.value || undefined,
      startDate: startDate.value || undefined,
      endDate: endDate.value || undefined,
      view: stay ? expanded.value?.name : undefined,
    },
  })
}

async function loadPage(retry = false) {
  if (loading.value) return

  const next: ActivityGroup[] = retry
    ? groups.value.map((group) => ({ ...group }))
    : campuses
        .filter((c) => !filters.value.campus || c.label === filters.value.campus)
        .map(({ name, label }) => ({
          name,
          campus: label,
          items: [],
          page: page.value,
          total: 0,
          totalPages: 0,
          failed: false,
        }))
  const pending = next.filter((group) => group.failed === retry)
  if (!pending.length) return

  const { signal } = controller
  const currentFilters = filters.value
  loading.value = true

  await Promise.all(
    pending.map(async (group) => {
      group.failed = false
      try {
        const result = await listActivities(
          { ...currentFilters, campus: group.campus ?? currentFilters.campus },
          group.page,
          signal,
          { mockOnEmpty: Object.values(currentFilters).some(Boolean) },
        )
        if (signal.aborted) return

        group.items = expanded.value ? result.items : result.items.slice(0, previewSize)
        group.total = result.total
        group.totalPages = result.totalPages
        if (expanded.value && result.totalPages > 0 && group.page > result.totalPages)
          void router.replace(destination(group.name, result.totalPages))
      } catch {
        if (!signal.aborted) group.failed = true
      }
    }),
  )

  if (signal.aborted) return
  groups.value = next
  resultVersion.value++
  loading.value = false
}

watch(
  () => route.query,
  (q, before, onCleanup) => {
    if (route.name !== 'explore') return
    const text = (value: unknown) => (typeof value === 'string' ? value : '')
    keyword.value = text(q.keyword)
    campus.value =
      expanded.value?.label ??
      campuses.find((c) => c.label === q.campus || c.name === q.campus)?.label ??
      ''
    category.value =
      (Object.keys(categories).find((k) => k === q.category) as keyof typeof categories) || ''
    startDate.value = text(q.startDate)
    endDate.value = text(q.endDate)
    filters.value = {
      keyword: keyword.value || undefined,
      campus: campus.value || undefined,
      category: category.value || undefined,
      startDate: startDate.value || undefined,
      endDate: endDate.value || undefined,
    }
    const requestController = new AbortController()
    controller = requestController
    onCleanup(() => requestController.abort())
    if (calendarOpen.value) groups.value = []
    loading.value = false
    if (!calendarOpen.value) void loadPage()
    if (
      before &&
      (before.view !== q.view || before.page !== q.page) &&
      ['keyword', 'category', 'campus', 'startDate', 'endDate'].every(
        (key) => before[key] === q[key],
      )
    ) {
      void nextTick(() =>
        document.getElementById('explore-activity-view')?.scrollIntoView({ block: 'start' }),
      )
    }
  },
  { immediate: true },
)
</script>

<template>
  <div class="min-h-full bg-neutral-950">
    <section
      aria-labelledby="explore-title"
      :class="expanded ? 'min-h-[32svh]' : 'min-h-[55svh]'"
      class="explore-hero campus-gradient prism-top prism-top--loop z-[1] grid place-items-center py-8 pr-5 pl-[calc(var(--app-sidebar-width)+1.25rem)] text-center sm:pr-10 sm:pl-[calc(var(--app-sidebar-width)+2.5rem)]"
    >
      <div class="w-full max-w-6xl">
        <h1
          id="explore-title"
          class="text-[clamp(3rem,6.5vw,5.75rem)] leading-none font-black tracking-[-0.075em]"
        >
          explore
        </h1>

        <p class="mt-5 text-lg font-medium text-white/90 sm:text-2xl">
          Discover events across campuses
        </p>

        <div class="explore-tools">
          <form
            class="explore-search relative grid grid-cols-[minmax(0,1fr)_auto_auto] items-center gap-2"
            @submit.prevent="applyFilters"
            @pointerleave="$event.pointerType === 'mouse' && closeFilterPanel()"
            @focusout="closeFiltersOnFocusOut"
            @keydown.esc.stop="closeFilterPanel"
          >
            <div
              class="search-field flex min-w-0 flex-1 gap-2 rounded-full border border-white/35 bg-black/20 p-1.5 focus-within:border-white/80"
            >
              <input
                v-model="keyword"
                type="search"
                aria-label="搜索活动"
                placeholder="Search activities"
                class="min-w-0 flex-1 bg-transparent px-3 text-sm outline-none"
              />
              <button
                type="submit"
                class="rounded-full bg-white px-4 py-1.5 text-sm font-semibold text-black"
              >
                Find
              </button>
            </div>

            <div class="contents">
              <button
                type="button"
                aria-label="活动筛选"
                aria-controls="explore-filters"
                :aria-expanded="filterPanelVisible"
                class="filter-surface inline-flex size-11 items-center justify-center rounded-[1.2rem] border border-white/35 text-white hover:border-white/70"
                @pointerenter="filterHovered = $event.pointerType === 'mouse'"
                @click="toggleFilters"
              >
                <SlidersHorizontal :size="17" aria-hidden="true" />
              </button>

              <Transition name="filter-pop">
                <div
                  v-show="filterPanelVisible"
                  id="explore-filters"
                  class="filter-dropdown absolute inset-x-0 top-full z-10 pt-2 text-left"
                >
                  <div
                    class="filter-surface grid grid-cols-2 gap-3 rounded-xl border border-white/35 p-3 shadow-lg sm:grid-cols-4"
                  >
                    <label class="filter-label">
                      校区
                      <select v-model="campus" class="filter-control" @change="applyFilters">
                        <option value="">全部校区</option>
                        <option v-for="item in campuses" :key="item.name" :value="item.label">
                          {{ item.label }}
                        </option>
                      </select>
                    </label>
                    <label class="filter-label">
                      类型
                      <select v-model="category" class="filter-control" @change="applyFilters">
                        <option value="">全部类型</option>
                        <option v-for="(label, value) in categories" :key="value" :value="value">
                          {{ label }}
                        </option>
                      </select>
                    </label>
                    <label class="filter-label">
                      开始日期
                      <input
                        v-model="startDate"
                        type="date"
                        class="filter-control"
                        @change="applyFilters"
                      />
                    </label>
                    <label class="filter-label">
                      结束日期
                      <input
                        v-model="endDate"
                        type="date"
                        class="filter-control"
                        @change="applyFilters"
                      />
                    </label>
                  </div>
                </div>
              </Transition>
            </div>
            <button
              type="button"
              :aria-label="calendarOpen ? '切换到活动列表' : '切换到月历'"
              :aria-pressed="calendarOpen"
              aria-controls="explore-activity-view"
              class="filter-surface inline-flex size-11 shrink-0 items-center justify-center rounded-[1.2rem] border border-white/35 text-white hover:border-white/70 aria-pressed:border-white"
              @click="toggleCalendar"
            >
              <List v-if="calendarOpen" :size="18" aria-hidden="true" />
              <CalendarDays v-else :size="18" aria-hidden="true" />
            </button>
          </form>
          <ActivityAgent />
        </div>
        <p v-if="filterError" role="alert" class="mt-3 text-sm text-rose-100">{{ filterError }}</p>
      </div>
    </section>

    <div
      class="-mt-2 pr-4 pl-[calc(var(--app-sidebar-width)+1rem)] sm:pr-6 sm:pl-[calc(var(--app-sidebar-width)+1.5rem)]"
    >
      <div id="explore-activity-view" class="scroll-mt-8">
        <Transition name="activity-view" mode="out-in">
          <ActivityCalendar v-if="calendarOpen" :filters="filters" :initial-date="calendarStart" />
          <div v-else :aria-busy="loading">
            <div :key="resultVersion" class="activity-results">
              <RouterLink
                v-if="expanded && (visibleGroups.length || hasFailed)"
                :to="destination()"
                class="inline-flex items-center gap-2 rounded-full border border-white/20 px-4 py-2 text-sm text-white hover:bg-white/10"
              >
                ← 返回校区概览
              </RouterLink>
              <div
                v-if="visibleGroups.length"
                class="grid gap-5 lg:gap-6"
                :class="{
                  'lg:grid-cols-3': visibleGroups.length === 3,
                  'lg:grid-cols-2': visibleGroups.length === 2,
                }"
              >
                <section v-for="group in visibleGroups" :key="group.name" class="min-w-0">
                  <h2 class="mb-3 text-center">
                    <span class="block text-4xl font-bold tracking-tight lg:text-5xl">{{
                      group.name
                    }}</span>
                    <span class="mt-1 block text-base font-medium text-neutral-400">{{
                      group.campus
                    }}</span>
                  </h2>
                  <ul
                    class="grid gap-4"
                    :class="{ 'md:grid-cols-2 lg:grid-cols-3': visibleGroups.length === 1 }"
                  >
                    <li v-for="activity in group.items" :key="activity.id">
                      <RouterLink
                        :to="{ name: 'activity-detail', params: { id: activity.id } }"
                        class="flex overflow-hidden rounded-xl border border-white/10 bg-neutral-900 transition-colors hover:border-white/30 hover:bg-neutral-800 focus-visible:outline-2 focus-visible:outline-white"
                      >
                        <img
                          :src="activity.coverImageUrl || '/images/landing-party.png'"
                          alt=""
                          loading="lazy"
                          class="size-[clamp(8rem,13vw,11rem)] shrink-0 object-cover lg:size-[clamp(9.5rem,13vw,11rem)]"
                        />
                        <div class="flex min-w-0 flex-1 flex-col px-2.5 pt-3 pb-1.5 sm:px-3">
                          <h3 class="line-clamp-2 leading-tight font-bold text-white lg:text-lg">
                            {{ activity.title }}
                          </h3>
                          <p
                            class="mt-1 line-clamp-1 text-sm leading-snug text-neutral-400 sm:line-clamp-2"
                          >
                            {{ activity.description || activity.location }}
                          </p>
                          <time
                            :datetime="activity.startTime"
                            class="mt-1.5 block truncate text-sm font-medium text-neutral-300"
                          >
                            {{ formatActivityTime(activity.startTime) }}
                          </time>
                          <p
                            class="mt-auto flex items-center gap-1 pt-1 text-xs text-neutral-300 sm:text-sm"
                          >
                            <UsersRound
                              :size="16"
                              class="hidden shrink-0 min-[360px]:block"
                              aria-hidden="true"
                            />
                            {{ activity.participantCount }} 人参加
                          </p>
                        </div>
                      </RouterLink>
                    </li>
                  </ul>
                  <RouterLink
                    v-if="!expanded && group.total > previewSize"
                    :to="destination(group.name)"
                    class="mt-5 flex w-full items-center justify-center gap-2 rounded-xl border border-white/15 py-3 text-sm font-medium text-white transition-colors hover:border-white/40 hover:bg-white/10"
                    :aria-label="'探索更多' + group.campus + '活动'"
                  >
                    探索更多 <span aria-hidden="true">→</span>
                  </RouterLink>
                  <nav
                    v-if="expanded && group.totalPages > 1"
                    aria-label="校区活动分页"
                    class="mt-7 flex items-center justify-center gap-6 text-sm"
                  >
                    <RouterLink
                      v-if="group.page > 1"
                      :to="destination(group.name, group.page - 1)"
                      class="rounded-full border border-white/20 px-4 py-2 hover:bg-white/10"
                      >上一页</RouterLink
                    >
                    <span class="text-neutral-300"
                      >第 {{ group.page }} / {{ group.totalPages }} 页 · 共
                      {{ group.total }} 场</span
                    >
                    <RouterLink
                      v-if="group.page < group.totalPages"
                      :to="destination(group.name, group.page + 1)"
                      class="rounded-full border border-white/20 px-4 py-2 hover:bg-white/10"
                      >下一页</RouterLink
                    >
                  </nav>
                </section>
              </div>

              <div class="py-6 text-center text-sm text-neutral-400" aria-live="polite">
                <p v-if="loading && !groups.length">正在加载活动…</p>
                <div v-else-if="hasFailed">
                  <p>有活动暂时无法加载。</p>
                  <button type="button" class="mt-2 text-white underline" @click="loadPage(true)">
                    重试
                  </button>
                </div>
                <p v-else-if="!visibleGroups.length">没有符合条件的活动</p>
              </div>
            </div>
          </div>
        </Transition>
      </div>
    </div>
  </div>
</template>

<style scoped>
@media (prefers-reduced-motion: no-preference) {
  .activity-results {
    animation: results-in 240ms ease-out;
  }
  @keyframes results-in {
    from {
      opacity: 0.45;
      transform: translateY(6px);
    }
  }
}

.activity-view-enter-active,
.activity-view-leave-active {
  transition:
    opacity 170ms ease,
    transform 170ms ease;
}

.activity-view-enter-from,
.activity-view-leave-to {
  opacity: 0;
  transform: translateY(0.45rem);
}

@media (prefers-reduced-motion: reduce) {
  .activity-view-enter-active,
  .activity-view-leave-active {
    transition: none;
  }
}

.filter-surface {
  background: rgb(0 0 0 / 25%);
}

.filter-dropdown {
  transform-origin: 86% top;
}
.filter-pop-enter-active {
  transition:
    opacity 180ms ease,
    transform 240ms cubic-bezier(0.2, 0.8, 0.2, 1);
}
.filter-pop-leave-active {
  pointer-events: none;
  transition:
    opacity 140ms ease,
    transform 140ms ease;
}
.filter-pop-enter-from,
.filter-pop-leave-to {
  opacity: 0;
  transform: translateY(-0.55rem) scale(0.98);
}
@media (prefers-reduced-motion: reduce) {
  .filter-pop-enter-active,
  .filter-pop-leave-active {
    transition: none;
  }
}
:global([data-theme='light'] .explore-hero p) {
  color: var(--foreground);
}
:global([data-theme='light'] .explore-hero .search-field),
:global([data-theme='light'] .explore-hero button.filter-surface) {
  background: rgb(255 255 255 / 65%);
}
:global([data-theme='light'] .explore-hero .search-field button) {
  background: var(--foreground);
  color: white;
}
.filter-dropdown .filter-surface {
  background: var(--surface);
  border-color: var(--border);
  box-shadow: 0 12px 36px rgb(22 15 42 / 16%);
}
.filter-label {
  display: grid;
  gap: 0.25rem;
  font-size: 0.75rem;
  font-weight: 600;
  color: var(--foreground);
  min-width: 0;
}

.filter-control {
  width: 100%;
  min-width: 0;
  min-height: 2.55rem;
  border: 1px solid var(--border);
  border-radius: 0.75rem;
  background: transparent;
  padding: 0.35rem 0.65rem;
  font-size: 0.875rem;
}

.filter-control option {
  background: var(--surface);
}
</style>

<style scoped>
.explore-tools {
  --agent-gap: 1.25rem;
  /* 与 ActivityAgent 收起时的宽度保持一致：左右内边距 0.25rem × 2 + 吉祥物 4rem + 边框 1px × 2 */
  --agent-collapsed-width: calc(4.5rem + 2px);
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  align-items: start;
  gap: 1.25rem;
  max-width: 32rem;
  margin: 1.5rem auto 0;
}
.explore-search {
  margin: 0;
}
.explore-tools :deep(.ticket-agent) {
  width: 100%;
  margin: 0;
}
.explore-tools :deep(.launcher) {
  min-height: 2.75rem;
}
@media (min-width: 901px) {
  .explore-tools {
    display: flex;
    justify-content: center;
    align-items: flex-start;
    gap: 0;
    max-width: none;
  }
  .explore-search {
    flex: 0 1 32rem;
    min-width: 0;
  }
  .explore-tools :deep(.ticket-agent) {
    flex: 0 0 auto;
    width: auto;
    margin: 0 0 0 var(--agent-gap);
  }
}
/* 可悬停的桌面端：助手默认收起，在搜索栏左侧垫一块等宽占位，让搜索栏保持居中；
   助手展开变宽后整行重新居中，搜索栏随之向左让位 */
@media (hover: hover) and (min-width: 901px) {
  .explore-tools::before {
    content: '';
    flex: 0 0 calc(var(--agent-collapsed-width) + var(--agent-gap));
  }
}
</style>
