<script setup lang="ts">
import { inject } from 'vue'
import { themeKey } from '@/composables/theme'
import { useRoute } from 'vue-router'
import { House, Compass, PlusSquare, UserRound, Ticket, Sun, Moon } from 'lucide-vue-next'
import NotificationBell from '@/components/navigation/NotificationBell.vue'

defineOptions({ name: 'AppSidebar' })

const route = useRoute()
const themeControl = inject(themeKey)

const navigation = [
  {
    name: 'Home',
    path: '/home',
    icon: House,
  },
  {
    name: 'Explore',
    path: '/explore',
    icon: Compass,
  },
  {
    name: 'My Actiful',
    path: '/me/activities',
    icon: Ticket,
  },
  {
    name: 'Create',
    path: '/create',
    icon: PlusSquare,
  },
]
</script>

<template>
  <aside
    class="app-sidebar absolute inset-y-0 left-0 z-10 grid grid-cols-[minmax(0,1fr)] grid-rows-[1fr_auto_1fr]"
  >
    <RouterLink to="/" aria-label="Actiful 首页" class="sidebar-brand sidebar-row self-start">
      <span class="sidebar-icon">
        <img src="/images/actiful-mark.webp" width="28" height="28" alt="" />
      </span>
      <span aria-hidden="true" class="sidebar-label text-[1.75rem] font-black tracking-tight"
        >Actiful</span
      >
    </RouterLink>

    <nav aria-label="App navigation" class="grid gap-3">
      <RouterLink
        v-for="item in navigation"
        :key="item.path"
        :to="item.path"
        :aria-label="item.name"
        class="sidebar-row sidebar-link"
        :class="{ 'sidebar-link--active': route.path === item.path }"
        :aria-current="route.path === item.path ? 'page' : undefined"
      >
        <span class="sidebar-icon">
          <component :is="item.icon" :size="28" :stroke-width="2" fill="none" aria-hidden="true" />
        </span>
        <span aria-hidden="true" class="sidebar-label">{{ item.name }}</span>
      </RouterLink>
    </nav>

    <div class="sidebar-footer self-end">
      <NotificationBell />
      <button
        v-if="themeControl"
        class="sidebar-row sidebar-link sidebar-theme-toggle"
        type="button"
        :aria-label="themeControl.theme.value === 'dark' ? '切换浅色主题' : '切换深色主题'"
        :title="themeControl.theme.value === 'dark' ? '切换浅色主题' : '切换深色主题'"
        @click="themeControl.toggleTheme"
      >
        <span class="sidebar-icon">
          <Sun
            v-if="themeControl.theme.value === 'dark'"
            :size="28"
            :stroke-width="2"
            aria-hidden="true"
          />
          <Moon v-else :size="28" :stroke-width="2" aria-hidden="true" />
        </span>
        <span aria-hidden="true" class="sidebar-label">{{
          themeControl.theme.value === 'dark' ? 'Light mode' : 'Dark mode'
        }}</span>
      </button>
      <RouterLink to="/login" aria-label="Log in" class="sidebar-row sidebar-link">
        <span class="sidebar-icon">
          <UserRound :size="28" :stroke-width="2" fill="none" aria-hidden="true" />
        </span>
        <span aria-hidden="true" class="sidebar-label">Log in</span>
      </RouterLink>
    </div>
  </aside>
</template>

<style scoped>
.app-sidebar {
  --sidebar-icon-size: 3.375rem;
  --sidebar-inset: calc((var(--app-sidebar-width) - var(--sidebar-icon-size)) / 2);
  width: var(--app-sidebar-width);
  overflow: hidden;
  border-right: 1px solid var(--border);
  background: color-mix(in srgb, var(--surface) 88%, transparent);
  backdrop-filter: blur(4px);
  transition: width 220ms ease-out;
}

:global([data-theme='light'] .app-sidebar) {
  background: var(--surface);
}

.app-sidebar:has(:focus-visible) {
  width: min(13rem, 72vw);
}

.sidebar-row {
  display: flex;
  align-items: center;
  min-width: 0;
  min-height: var(--sidebar-icon-size);
  margin-inline: var(--sidebar-inset);
  border-radius: 0.75rem;
  white-space: nowrap;
}

.sidebar-row:focus-visible {
  outline: 2px solid #e8d1fb;
  outline-offset: -2px;
}

.sidebar-brand {
  margin-block-start: 0.625rem;
}

.sidebar-icon {
  display: grid;
  width: var(--sidebar-icon-size);
  height: var(--sidebar-icon-size);
  flex: 0 0 var(--sidebar-icon-size);
  place-items: center;
}

/* Use a single outline so internal paths never create solid shapes. */
.sidebar-link .sidebar-icon > svg {
  grid-area: 1 / 1;
}

.sidebar-label {
  opacity: 0;
  transform: translateX(-0.35rem);
  transition:
    opacity 160ms ease,
    transform 200ms ease-out;
}

.app-sidebar:has(:focus-visible) .sidebar-label {
  opacity: 1;
  transform: none;
}

.sidebar-link {
  color: var(--foreground);
  font-size: 1rem;
  font-weight: 650;
  transition:
    background-color 180ms ease,
    color 180ms ease;
}

.sidebar-link:hover,
.sidebar-link--active {
  background: color-mix(in srgb, var(--accent) 14%, transparent);
}

.sidebar-link--active {
  box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--accent) 35%, transparent);
}

.sidebar-footer {
  margin-inline: var(--sidebar-inset);
  padding-block: 0.65rem;
  border-top: 1px solid var(--border);
}

.sidebar-theme-toggle {
  width: 100%;
  padding: 0;
  border: 0;
  background: transparent;
  cursor: pointer;
}

.sidebar-footer .sidebar-row {
  margin-inline: 0;
}

@media (hover: hover) {
  .app-sidebar:hover {
    width: min(13rem, 72vw);
  }

  .app-sidebar:hover .sidebar-label {
    opacity: 1;
    transform: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .app-sidebar,
  .sidebar-label,
  .sidebar-link {
    transition: none;
  }
}
</style>
