<script setup lang="ts">
import { useRoute } from 'vue-router'
import { House, Compass, PlusSquare, UserRound, Ticket } from 'lucide-vue-next'

defineOptions({ name: 'AppSidebar' })

const route = useRoute()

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
    name: '我的活动',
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
    <RouterLink to="/home" aria-label="Actiful" class="sidebar-brand sidebar-row self-start">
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
      >
        <span class="sidebar-icon">
          <component
            :is="item.icon"
            :size="28"
            color="none"
            fill="var(--sidebar-icon-fill)"
            aria-hidden="true"
          />
          <component
            :is="item.icon"
            :size="28"
            color="var(--sidebar-icon-stroke)"
            aria-hidden="true"
          />
        </span>
        <span aria-hidden="true" class="sidebar-label">{{ item.name }}</span>
      </RouterLink>
    </nav>

    <div class="sidebar-footer self-end">
      <RouterLink to="/login" aria-label="Log in" class="sidebar-row sidebar-link">
        <span class="sidebar-icon">
          <UserRound :size="28" color="none" fill="var(--sidebar-icon-fill)" aria-hidden="true" />
          <UserRound :size="28" color="var(--sidebar-icon-stroke)" aria-hidden="true" />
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
  border-right: 1px solid rgb(255 255 255 / 12%);
  background: rgb(0 0 0 / 45%);
  backdrop-filter: blur(4px);
  transition: width 220ms ease-out;
}

.app-sidebar:has(.sidebar-row:focus-visible) {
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

/* 先铺填充层，再画描边，让房门、指针等内部线条仍然可见。 */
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

.app-sidebar:has(.sidebar-row:focus-visible) .sidebar-label {
  opacity: 1;
  transform: none;
}

.sidebar-link {
  --sidebar-icon-stroke: #fff;
  --sidebar-icon-fill: #000;
  color: rgb(255 255 255 / 60%);
  font-size: 1rem;
  font-weight: 650;
  transition:
    background-color 180ms ease,
    color 180ms ease;
}

.sidebar-link:hover,
.sidebar-link--active {
  background: rgb(255 255 255 / 12%);
  color: white;
}

.sidebar-link--active {
  --sidebar-icon-stroke: #000;
  --sidebar-icon-fill: #fff;
  box-shadow: inset 0 0 0 1px rgb(255 255 255 / 12%);
}

.sidebar-footer {
  margin-inline: var(--sidebar-inset);
  padding-block: 0.65rem;
  border-top: 1px solid rgb(255 255 255 / 12%);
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
