<script setup lang="ts">
import { onMounted, ref, computed } from 'vue'
import { Plus, ArrowUpRight, Ticket, FolderOpen, FilePenLine, LoaderCircle } from 'lucide-vue-next'
import { activityDemoMode, getMyActivities, type ActivityListItem } from '@/services/myActivities'
import { activityTitleFont } from '@/constants/activityFonts'
import { ApiError } from '@/services/request'
import { useRouter, useRoute } from 'vue-router'
const router = useRouter()
const route = useRoute()
const joined = ref<ActivityListItem[]>([])
const created = ref<ActivityListItem[]>([])
const loading = ref(true)
const error = ref('')
const filter = ref(route.query.tab === 'drafts' ? 'drafts' : 'published')
const drafts = computed(() => created.value.filter((a) => a.publishStatus === 'draft'))
const archived = computed(() =>
  created.value.filter((a) => a.publishStatus === 'offline' || a.publishStatus === 'cancelled'),
)
const visible = computed(() =>
  created.value.filter(
    (a) => a.publishStatus === (filter.value === 'drafts' ? 'draft' : 'published'),
  ),
)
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
  <div class="my-page">
    <header class="page-header">
      <div>
        <span class="eyebrow">YOUR NEXT GOOD TIME</span>
        <h1>My Actiful<span>✱</span></h1>
        <p>想去的活动，和你发起的热闹，都在这里。</p>
      </div>
      <RouterLink to="/create" class="primary-button"><Plus :size="18" />创建活动</RouterLink>
    </header>
    <p v-if="activityDemoMode" class="mode-banner">
      演示模式 · 活动与报名保存在当前浏览器，不会发布到真实服务器。
    </p>
    <p v-if="route.query.saved" class="success-message" role="status">
      {{
        route.query.saved === 'published'
          ? '活动已发布，可以查看活动详情了。'
          : '草稿已保存，可在草稿箱继续编辑。'
      }}
    </p>
    <div v-if="loading" class="loading" role="status">
      <LoaderCircle class="spin" />正在加载你的活动…
    </div>
    <div v-else-if="error" class="empty-card" role="alert">
      <p>{{ error }}</p>
      <button class="text-button" @click="load">重新加载 →</button>
    </div>
    <div v-else class="activity-columns">
      <section>
        <div class="section-heading">
          <h2>
            <Ticket :size="20" />我报名的<span>{{ joined.length }}</span>
          </h2>
        </div>
        <div v-if="!joined.length" class="empty-card">
          <Ticket :size="28" />
          <h3>下一场活动，还在等你</h3>
          <p>报名成功的活动会出现在这里。</p>
          <RouterLink
            :to="
              activityDemoMode && created.some((a) => a.publishStatus === 'published')
                ? link(created.find((a) => a.publishStatus === 'published')!)
                : '/explore'
            "
            class="text-button"
            >去看看活动 <ArrowUpRight :size="16"
          /></RouterLink>
        </div>
        <RouterLink v-for="item in joined" :key="item.id" :to="link(item)" class="activity-item"
          ><img
            :src="item.coverUrl || '/images/campus-club-fair.webp'"
            alt=""
            @error.once="imageError" />
          <div>
            <span class="item-state">已报名</span>
            <h3 :style="{ fontFamily: activityTitleFont(item.titleFont) }">{{ item.title }}</h3>
          </div>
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
</template>
<style scoped>
.my-page {
  min-height: 100%;
  padding: 60px 6%;
  background: radial-gradient(ellipse at 90% 0%, #b7a1db0e, transparent 50%), var(--background);
  color: var(--foreground);
}
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
}
.eyebrow {
  font-size: 10px;
  letter-spacing: 2.5px;
  color: var(--accent-text);
}
h1 {
  font-size: 48px;
  font-weight: 800;
  letter-spacing: -2px;
  margin: 16px 0;
}
h1 span {
  color: var(--accent-text);
  margin-left: 18px;
}
.page-header p,
.section-intro {
  font-size: 13px;
  color: var(--muted);
  line-height: 1.8;
}
.primary-button {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 14px 22px;
  background: #c6b2df;
  color: #202516;
  border-radius: 9px;
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
}
.mode-banner {
  margin-top: 32px;
  border: 1px solid #cab4ed30;
  padding: 13px 17px;
  border-radius: 8px;
  color: var(--accent-text);
  font-size: 12px;
}
.success-message {
  color: var(--accent-text);
  font-size: 13px;
  margin-top: 20px;
}
.activity-columns {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6%;
  margin-top: 50px;
}
.section-heading {
  margin-bottom: 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  height: 36px;
}
.section-heading h2 {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 20px;
  font-weight: 650;
}
.section-heading h2 > span {
  font-size: 12px;
  color: var(--muted);
  border: 1px solid var(--border);
  border-radius: 30px;
  padding: 2px 8px;
}
.section-heading svg {
  color: var(--accent-text);
}
.section-intro {
  margin: 10px 0 22px;
}
.icon-button {
  color: var(--accent-text);
}
.filter-bar {
  display: flex;
  gap: 6px;
  margin-bottom: 20px;
  padding: 5px;
  border: 1px solid var(--border);
  border-radius: 10px;
  width: max-content;
}
.filter-bar button {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 8px 13px;
  font-size: 12px;
  color: var(--muted);
  border-radius: 6px;
  cursor: pointer;
}
.filter-bar button.selected {
  background: var(--surface-hover);
  color: var(--foreground);
}
.filter-bar button span {
  font-size: 10px;
  color: var(--accent-text);
}
.empty-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 260px;
  border: 1px dashed var(--border);
  border-radius: 14px;
  padding: 24px;
  text-align: center;
  color: var(--accent-text);
}
.empty-card h3 {
  font-size: 16px;
  color: var(--foreground);
  margin-top: 20px;
}
.empty-card p {
  font-size: 12px;
  color: var(--muted);
  margin: 12px 0;
  line-height: 1.8;
}
.text-button {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: var(--accent-text);
  font-size: 12px;
  margin-top: 10px;
  cursor: pointer;
}
.activity-item {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 17px 0;
  border-bottom: 1px solid var(--border);
}
.activity-item img {
  width: 82px;
  height: 82px;
  object-fit: cover;
  border-radius: 9px;
  flex-shrink: 0;
}
.activity-item > div {
  flex: 1;
  min-width: 0;
}
.activity-item h3 {
  font-size: 17px;
  line-height: 1.5;
  margin-top: 7px;
  overflow-wrap: anywhere;
}
.item-state {
  font-size: 10px;
  color: var(--accent-text);
}
.activity-item > svg {
  color: var(--muted);
  flex-shrink: 0;
}
.activity-item:hover h3 {
  color: var(--accent-text);
}
.page-footer {
  border-top: 1px solid var(--border);
  margin-top: 90px;
  padding-top: 23px;
  display: flex;
  justify-content: space-between;
  font-size: 9px;
  color: var(--muted);
  letter-spacing: 1.5px;
}
.loading {
  padding: 100px 0;
  display: flex;
  gap: 12px;
  justify-content: center;
  color: var(--accent-text);
}
.spin {
  animation: spin 1s linear infinite;
}
@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}
a:focus-visible,
button:focus-visible {
  outline: 2px solid #c6b2df;
  outline-offset: 5px;
}
@media (max-width: 800px) {
  .activity-columns {
    grid-template-columns: 1fr;
    gap: 45px;
  }
  .my-page {
    padding: 35px 6%;
  }
  h1 {
    font-size: 36px;
  }
  .page-header {
    align-items: flex-start;
  }
  .primary-button {
    padding: 11px;
    font-size: 11px;
  }
  .page-footer {
    gap: 15px;
    font-size: 8px;
    line-height: 1.8;
  }
}
@media (prefers-reduced-motion: reduce) {
  .spin {
    animation: none;
  }
}
</style>
