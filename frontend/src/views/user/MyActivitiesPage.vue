<script setup lang="ts">
import { onMounted, ref, computed } from 'vue'
import { Plus, ArrowLeft, ArrowUpRight } from 'lucide-vue-next'
import { getMyActivities, type ActivityListItem } from '@/services/myActivities'
import { activityTitleFont } from '@/constants/activityFonts'
import { ApiError } from '@/services/request'
import { useRouter, useRoute } from 'vue-router'
const router = useRouter()
const route = useRoute()
const joined = ref<ActivityListItem[]>([])
const created = ref<ActivityListItem[]>([])
const loading = ref(true)
const error = ref('')
<<<<<<< Updated upstream
const filter = ref(route.query.tab === 'drafts' ? 'drafts' : 'published')
const drafts = computed(() => created.value.filter((a) => a.publishStatus === 'draft'))
const archived = computed(() =>
  created.value.filter((a) => a.publishStatus === 'offline' || a.publishStatus === 'cancelled'),
)
const visible = computed(() =>
  created.value.filter(
    (a) => a.publishStatus === (filter.value === 'drafts' ? 'draft' : 'published'),
  ),
=======
const sections = computed(() => [
  { key: 'joined', title: '我参加的', items: joined.value },
  { key: 'created', title: '我创建的', items: created.value },
])
const activeSection = computed(
  () =>
    sections.value.find((section) => section.key === route.query.section) ??
    (route.query.tab === 'drafts' || route.query.tab === 'published'
      ? sections.value[1]
      : undefined),
>>>>>>> Stashed changes
)
const visibleSections = computed(() =>
  activeSection.value ? [activeSection.value] : sections.value,
)
const draftsOnly = computed(
  () => activeSection.value?.key === 'created' && route.query.tab === 'drafts',
)
const formatter = new Intl.DateTimeFormat('zh-CN', {
  timeZone: 'Asia/Shanghai',
  dateStyle: 'medium',
  timeStyle: 'short',
})
function eventTime(value: string) {
  const time = new Date(value)
  return Number.isNaN(time.getTime()) ? '举办时间待定' : formatter.format(time)
}
async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await getMyActivities()
    joined.value = data.joined
    created.value = data.created
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) {
      await router.push({ path: '/login', query: { redirect: route.fullPath } })
      return
    }
    error.value = e instanceof Error ? e.message : '暂时无法加载活动'
  } finally {
    loading.value = false
  }
}
function link(item: ActivityListItem) {
  return item.publishStatus === 'draft' ? `/activities/${item.id}/edit` : `/activities/${item.id}`
}
function imageError(event: Event) {
  ;(event.target as HTMLImageElement).src = '/images/campus-club-fair.webp'
}
onMounted(load)
</script>
<template>
  <main class="my-page">
    <header class="page-header">
      <h1>My Actiful</h1>
      <RouterLink to="/create" class="primary-button"><Plus :size="18" />创建活动</RouterLink>
    </header>
    <RouterLink v-if="activeSection" to="/me/activities" class="heading-link back-link">
      <ArrowLeft :size="16" />返回总览
    </RouterLink>
    <p v-if="route.query.saved" class="feedback" role="status">
      {{ route.query.saved === 'published' ? '活动已发布。' : '草稿已保存。' }}
    </p>
    <p v-if="loading" class="feedback" role="status">正在加载活动…</p>
    <div v-else-if="error" class="feedback" role="alert">
      {{ error }} <button type="button" @click="load">重新加载</button>
    </div>
    <section
      v-for="section in !loading && !error ? visibleSections : []"
      :key="section.key"
      class="activity-section"
    >
      <h2>
        <RouterLink
          v-if="!activeSection"
          :to="{ query: { section: section.key } }"
          class="heading-link"
        >
          {{ section.title }}<ArrowUpRight :size="18" />
        </RouterLink>
        <template v-else>{{ section.title }}</template>
      </h2>
      <nav v-if="activeSection?.key === 'created'" class="filters" aria-label="筛选创建的活动">
        <RouterLink
          :to="{ query: { section: 'created' } }"
          :aria-current="!draftsOnly ? 'page' : undefined"
          >全部</RouterLink
        >
        <RouterLink
          :to="{ query: { section: 'created', tab: 'drafts' } }"
          :aria-current="draftsOnly ? 'page' : undefined"
          >草稿箱</RouterLink
        >
      </nav>
      <div :class="activeSection ? 'activity-list' : 'activity-strip'">
        <RouterLink
          v-for="item in draftsOnly
            ? section.items.filter((activity) => activity.publishStatus === 'draft')
            : section.items"
          :key="item.id"
          :to="link(item)"
          class="activity-card"
        >
          <img
            :src="item.coverUrl || '/images/campus-club-fair.webp'"
            alt=""
            @error.once="imageError"
          />
          <div class="activity-copy">
            <h3 :style="{ fontFamily: activityTitleFont(item.titleFont) }">{{ item.title }}</h3>
            <span v-if="item.publishStatus === 'draft'" class="draft">草稿</span>
            <span v-else-if="item.publishStatus === 'offline'" class="draft">已下架</span>
            <span v-else-if="item.publishStatus === 'cancelled'" class="draft">已取消</span>
            <template v-if="activeSection">
              <p class="event-time">{{ eventTime(item.startTime) }}</p>
              <div class="location-tags">
                <span>{{ item.campus || '校区待定' }}</span>
                <span>{{ item.location || '地点待定' }}</span>
              </div>
            </template>
          </div>
<<<<<<< Updated upstream
          <ArrowUpRight :size="19"
        /></RouterLink>
      </section>
      <section>
        <div class="section-heading">
          <h2>
            <FolderOpen :size="20" />我创建的<span>{{ created.length }}</span>
          </h2>
          <RouterLink to="/create" aria-label="创建一个新活动" class="icon-button"
            ><Plus :size="20"
          /></RouterLink>
        </div>
        <div class="filter-bar" role="group" aria-label="我创建的活动筛选">
          <button
            :class="{ selected: filter === 'published' }"
            :aria-pressed="filter === 'published'"
            @click="filter = 'published'"
          >
            已发布 <span>{{ created.length - drafts.length - archived.length }}</span></button
          ><button
            :class="{ selected: filter === 'drafts' }"
            :aria-pressed="filter === 'drafts'"
            @click="filter = 'drafts'"
          >
            <FilePenLine :size="14" />草稿箱 <span>{{ drafts.length }}</span>
          </button>
        </div>
        <div v-if="!visible.length" class="empty-card">
          <FolderOpen :size="28" />
          <h3>{{ filter === 'drafts' ? '把灵感先放在这里' : '你的第一场活动，从这里开始' }}</h3>
          <p>
            {{
              filter === 'drafts'
                ? '没写完也没关系，保存草稿后随时继续。'
                : '发起一场讲座、音乐会，或一次新的相遇。'
            }}
          </p>
          <RouterLink to="/create" class="text-button">创建活动 <Plus :size="16" /></RouterLink>
        </div>
        <RouterLink v-for="item in visible" :key="item.id" :to="link(item)" class="activity-item"
          ><img
            :src="item.coverUrl || '/images/campus-club-fair.webp'"
            alt=""
            @error.once="imageError" />
          <div>
            <span class="item-state">{{
              item.publishStatus === 'draft' ? '草稿 · 继续编辑' : '已发布'
            }}</span>
            <h3 :style="{ fontFamily: activityTitleFont(item.titleFont) }">{{ item.title }}</h3>
          </div>
          <ArrowUpRight :size="19"
        /></RouterLink>
        <details v-if="archived.length" class="mt-5">
          <summary class="cursor-pointer">已下架与已取消（{{ archived.length }}）</summary>
          <div v-for="item in archived" :key="item.id" class="activity-item">
            <span class="item-state">{{ item.publishStatus === 'offline' ? '已下架' : '已取消' }}</span>
            <h3>{{ item.title }}</h3>
          </div>
        </details>
      </section>
    </div>
    <footer class="page-footer">MAKE A LITTLE ROOM FOR GOOD TIMES. <span>✱ ACTIFUL</span></footer>
  </div>
=======
          <ArrowUpRight v-if="activeSection" :size="20" class="row-arrow" aria-hidden="true" />
        </RouterLink>
        <p
          v-if="
            !section.items.length ||
            (draftsOnly && !section.items.some((item) => item.publishStatus === 'draft'))
          "
          class="feedback"
        >
          {{ draftsOnly ? '暂无草稿' : '暂无活动' }}
        </p>
      </div>
    </section>
  </main>
>>>>>>> Stashed changes
</template>

<style scoped>
.my-page {
  min-width: 0;
  min-height: 100%;
  padding: clamp(24px, 5vw, 60px) 6%;
  color: var(--foreground);
}
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
}
h1 {
  font-size: clamp(32px, 5vw, 48px);
  font-weight: 800;
  letter-spacing: -0.04em;
}
h2 {
  font-size: 20px;
  font-weight: 700;
  margin-bottom: 14px;
}
.primary-button,
.heading-link {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.primary-button {
  padding: 10px 15px;
  background: #c6b2df;
  color: #202516;
  border-radius: 9px;
  font-weight: 700;
}
.heading-link svg,
.row-arrow,
.back-link,
.draft {
  color: var(--accent-text);
}
.back-link {
  margin-top: 16px;
}
.activity-section {
  margin-top: 32px;
  min-width: 0;
}
.activity-strip {
  display: flex;
  gap: 16px;
  overflow-x: auto;
  padding: 5px 5px 14px;
}
.activity-strip .activity-card {
  flex: 0 0 clamp(105px, 15vw, 156px);
  min-width: 0;
}
.activity-strip img {
  width: 100%;
  aspect-ratio: 1;
}
.activity-strip h3 {
  margin-top: 8px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.activity-card img {
  display: block;
  object-fit: cover;
  border-radius: 10px;
}
.activity-card:hover h3 {
  color: var(--accent-text);
}
.activity-list {
  display: grid;
  gap: 12px;
  max-width: 740px;
}
.activity-list .activity-card {
  display: flex;
  align-items: center;
  gap: clamp(10px, 2vw, 18px);
  padding: 12px;
  border: 1px solid var(--border);
  border-radius: 12px;
}
.activity-list .activity-card:hover {
  background: var(--surface-hover);
}
.activity-list img {
  width: clamp(52px, 10vw, 96px);
  aspect-ratio: 1;
  flex-shrink: 0;
}
.activity-copy {
  min-width: 0;
  overflow-wrap: anywhere;
}
h3 {
  font-weight: 650;
}
.row-arrow {
  margin-inline-start: auto;
  flex-shrink: 0;
}
.feedback,
.event-time {
  color: var(--muted);
  margin-top: 6px;
  font-size: 14px;
}
.feedback button {
  color: var(--accent-text);
  cursor: pointer;
}
.location-tags,
.filters {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}
.location-tags span,
.filters a,
.draft {
  border: 1px solid var(--border);
  border-radius: 6px;
  padding: 2px 7px;
  font-size: 12px;
}
.filters {
  margin-bottom: 12px;
}
.filters [aria-current='page'] {
  background: var(--surface-hover);
  color: var(--accent-text);
}
.draft {
  display: inline-block;
  margin-top: 4px;
}
a:focus-visible,
button:focus-visible {
  outline: 2px solid var(--accent-text);
  outline-offset: 2px;
}
</style>
