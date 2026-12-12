<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { AlarmClock, Bell, CalendarClock, TicketCheck } from 'lucide-vue-next'
import {
  listNotifications,
  markAllNotificationsRead,
  markNotificationRead,
  type NotificationItem,
  type NotificationType,
} from '@/services/notifications'

const route = useRoute()
const router = useRouter()

const loggedIn = ref(false)
const open = ref(false)
const items = ref<NotificationItem[]>([])
const unread = ref(0)
const bellButton = ref<HTMLElement>()
const panelStyle = ref<Record<string, string>>({})
let timer: ReturnType<typeof setInterval> | undefined
let lastCheck = 0

const typeMeta: Record<NotificationType, { label: string; icon: Component }> = {
  REGISTRATION: { label: '报名成功', icon: TicketCheck },
  REMINDER_DAY: { label: '开始提醒', icon: CalendarClock },
  REMINDER_HOUR: { label: '即将开始', icon: AlarmClock },
}
function meta(type: NotificationType) {
  return typeMeta[type] ?? { label: '通知', icon: Bell }
}

function relative(iso: string) {
  const then = new Date(iso).getTime()
  if (Number.isNaN(then)) return ''
  const diff = Date.now() - then
  if (diff < 60_000) return '刚刚'
  if (diff < 3_600_000) return `${Math.floor(diff / 60_000)} 分钟前`
  if (diff < 86_400_000) return `${Math.floor(diff / 3_600_000)} 小时前`
  const date = new Date(then)
  const pad = (value: number) => String(value).padStart(2, '0')
  const sameYear = date.getFullYear() === new Date().getFullYear()
  return `${sameYear ? '' : `${date.getFullYear()}-`}${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

async function refresh() {
  lastCheck = Date.now()
  try {
    const data = await listNotifications()
    if (!data) {
      loggedIn.value = false
      open.value = false
      return
    }
    loggedIn.value = true
    items.value = data.items
    unread.value = data.unread
  } catch {
    // 网络抖动保持现状，等待下一轮轮询。
  }
}

// 面板贴着铃铛右侧、向上展开；窄屏时回退到视口内。
function place() {
  const anchor = bellButton.value
  if (!anchor) return
  const rect = anchor.getBoundingClientRect()
  const width = Math.min(340, window.innerWidth - 16)
  let left = rect.right + 10
  if (left + width > window.innerWidth - 8) left = window.innerWidth - width - 8
  const bottom = window.innerHeight - rect.top + 8
  panelStyle.value = {
    left: `${Math.max(left, 8)}px`,
    bottom: `${Math.max(bottom, 8)}px`,
    width: `${width}px`,
  }
}

async function toggle() {
  if (open.value) {
    open.value = false
    return
  }
  await refresh()
  if (!loggedIn.value) return
  place()
  open.value = true
  await nextTick()
  document.querySelector<HTMLElement>('.notification-popover')?.focus({ preventScroll: true })
}

function onOutside(event: PointerEvent) {
  if (!open.value) return
  const target = event.target as Node
  if (bellButton.value?.contains(target)) return
  if ((event.target as Element | null)?.closest('.notification-popover')) return
  open.value = false
}
function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') open.value = false
}

async function openItem(item: NotificationItem) {
  if (!item.read) {
    try {
      const result = await markNotificationRead(item.id)
      item.read = true
      unread.value = result.unread
    } catch {
      // 标记失败不影响跳转。
    }
  }
  open.value = false
  await router.push({ name: 'activity-detail', params: { id: item.activityId } })
}

async function readAll() {
  try {
    const result = await markAllNotificationsRead()
    unread.value = result.unread
    items.value = items.value.map((item) => ({ ...item, read: true }))
  } catch {
    // 保持现状，等待下一轮轮询。
  }
}

watch(
  () => route.path,
  () => {
    open.value = false
    // 登录状态变化（登录页跳转等）后尽快恢复角标。
    if (!loggedIn.value && Date.now() - lastCheck > 15_000) void refresh()
  },
)

onMounted(() => {
  document.addEventListener('pointerdown', onOutside, true)
  document.addEventListener('keydown', onKeydown)
  void refresh()
  timer = setInterval(() => void refresh(), 60_000)
})
onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', onOutside, true)
  document.removeEventListener('keydown', onKeydown)
  if (timer) clearInterval(timer)
})
</script>

<template>
  <div v-if="loggedIn" class="notification-root">
    <button
      ref="bellButton"
      type="button"
      class="bell-row"
      :class="{ 'is-open': open }"
      :aria-expanded="open"
      :aria-label="unread ? `通知，${unread} 条未读` : '通知'"
      @click="toggle"
    >
      <span class="bell-icon">
        <Bell :size="26" :stroke-width="2" aria-hidden="true" />
        <span v-if="unread" class="bell-badge" aria-hidden="true">{{
          unread > 99 ? '99+' : unread
        }}</span>
      </span>
      <span aria-hidden="true" class="bell-label">通知</span>
    </button>

    <Teleport to="body">
      <Transition name="notification-pop">
        <div
          v-if="open"
          class="notification-popover"
          :style="panelStyle"
          role="dialog"
          aria-label="通知中心"
          tabindex="-1"
        >
          <header class="popover-head">
            <strong>通知</strong>
            <span v-if="unread" class="head-unread">{{ unread }} 条未读</span>
            <button v-if="unread" type="button" class="read-all" @click="readAll">全部已读</button>
          </header>
          <ul v-if="items.length" class="notification-list">
            <li v-for="item in items" :key="item.id">
              <button
                type="button"
                class="notification-item"
                :class="{ 'is-unread': !item.read }"
                @click="openItem(item)"
              >
                <span class="item-icon" aria-hidden="true">
                  <component :is="meta(item.type).icon" :size="15" />
                </span>
                <span class="item-body">
                  <span class="item-top">
                    <span class="item-title">{{ item.title }}</span>
                    <time class="item-time">{{ relative(item.createdAt) }}</time>
                  </span>
                  <span class="item-content">{{ item.content }}</span>
                  <span class="item-type">{{ meta(item.type).label }}</span>
                </span>
                <span v-if="!item.read" class="unread-dot" aria-hidden="true"></span>
              </button>
            </li>
          </ul>
          <p v-else class="empty">暂时没有通知</p>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>

<style scoped>
.bell-row {
  display: flex;
  align-items: center;
  min-width: 0;
  min-height: var(--sidebar-icon-size);
  border: 0;
  border-radius: 0.75rem;
  background: transparent;
  color: var(--foreground);
  font-size: 1rem;
  font-weight: 650;
  white-space: nowrap;
  cursor: pointer;
  padding: 0;
  transition:
    background-color 180ms ease,
    color 180ms ease;
}

.bell-row:hover,
.bell-row.is-open {
  background: color-mix(in srgb, var(--accent) 14%, transparent);
}

.bell-row:focus-visible {
  outline: 2px solid #e8d1fb;
  outline-offset: -2px;
}

.bell-icon {
  position: relative;
  display: grid;
  width: var(--sidebar-icon-size);
  height: var(--sidebar-icon-size);
  flex: 0 0 var(--sidebar-icon-size);
  place-items: center;
}

.bell-badge {
  position: absolute;
  top: 20%;
  right: 12%;
  display: grid;
  place-items: center;
  min-width: 1rem;
  height: 1rem;
  padding: 0 0.25rem;
  border-radius: 999px;
  background: #e5484d;
  color: #fff;
  font-size: 0.62rem;
  font-weight: 700;
  line-height: 1;
}

.bell-label {
  opacity: 0;
  transform: translateX(-0.35rem);
  transition:
    opacity 160ms ease,
    transform 200ms ease-out;
}

.app-sidebar:hover .bell-label,
.bell-row:focus-visible .bell-label,
.bell-row.is-open .bell-label {
  opacity: 1;
  transform: none;
}

.notification-popover {
  position: fixed;
  z-index: 60;
  display: flex;
  flex-direction: column;
  max-height: min(28rem, 60vh);
  overflow-y: auto;
  overscroll-behavior: contain;
  border: 1px solid var(--border);
  border-radius: 1.1rem;
  background: color-mix(in srgb, var(--surface) 92%, transparent);
  box-shadow: 0 18px 48px -12px rgb(0 0 0 / 45%);
  scrollbar-width: thin;
  padding: 0.35rem;
  cursor: default;
}

.notification-popover:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 0;
}

.notification-pop-enter-active,
.notification-pop-leave-active {
  transition:
    opacity 180ms ease,
    transform 180ms cubic-bezier(0.2, 0, 0, 1);
}

.notification-pop-enter-from,
.notification-pop-leave-to {
  opacity: 0;
  transform: translateY(0.4rem) scale(0.97);
}

.popover-head {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.55rem 0.7rem 0.5rem;
  border-bottom: 1px solid var(--border);
  font-size: 0.95rem;
}

.head-unread {
  font-size: 0.78rem;
  color: var(--muted);
}

.read-all {
  margin-left: auto;
  border: 0;
  background: transparent;
  color: var(--accent-text);
  font-size: 0.8rem;
  font-weight: 600;
  cursor: pointer;
  padding: 0.2rem 0.45rem;
  border-radius: 999px;
}

.read-all:hover {
  background: color-mix(in srgb, var(--accent) 16%, transparent);
}

.read-all:focus-visible,
.notification-item:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: -2px;
}

.notification-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.notification-item {
  position: relative;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  gap: 0.6rem;
  align-items: start;
  width: 100%;
  border: 0;
  background: transparent;
  color: inherit;
  text-align: left;
  padding: 0.6rem 0.7rem;
  border-radius: 0.8rem;
  cursor: pointer;
}

.notification-item:hover {
  background: var(--surface-hover);
}

.notification-item.is-unread {
  background: color-mix(in srgb, var(--accent) 10%, transparent);
}

.notification-item.is-unread:hover {
  background: color-mix(in srgb, var(--accent) 16%, transparent);
}

.item-icon {
  display: grid;
  place-items: center;
  width: 1.7rem;
  height: 1.7rem;
  margin-top: 0.1rem;
  border-radius: 0.6rem;
  background: color-mix(in srgb, var(--accent) 20%, transparent);
  color: var(--accent-text);
}

.item-body {
  display: grid;
  gap: 0.2rem;
  min-width: 0;
}

.item-top {
  display: flex;
  align-items: baseline;
  gap: 0.5rem;
}

.item-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-weight: 650;
  font-size: 0.88rem;
}

.is-unread .item-title {
  font-weight: 750;
}

.item-time {
  flex: none;
  font-size: 0.72rem;
  color: var(--muted);
}

.item-content {
  font-size: 0.8rem;
  line-height: 1.45;
  color: color-mix(in srgb, var(--foreground) 82%, transparent);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.item-type {
  justify-self: start;
  font-size: 0.7rem;
  font-weight: 600;
  color: var(--accent-text);
  background: color-mix(in srgb, var(--accent) 14%, transparent);
  border-radius: 999px;
  padding: 0.1rem 0.5rem;
}

.unread-dot {
  width: 0.5rem;
  height: 0.5rem;
  margin-top: 0.45rem;
  border-radius: 50%;
  background: var(--accent-text);
}

.empty {
  margin: 0;
  padding: 1.4rem 0.7rem 1.2rem;
  text-align: center;
  font-size: 0.85rem;
  color: var(--muted);
}

@media (prefers-reduced-motion: reduce) {
  .notification-pop-enter-active,
  .notification-pop-leave-active {
    transition: none;
  }
}
</style>
