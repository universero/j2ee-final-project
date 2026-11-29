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
  <aside class="sidebar-rail" aria-label="主导航">
    <div class="sidebar-panel">
      <RouterLink to="/home" class="sidebar-brand" aria-label="Actiful 首页">
        <span class="brand-symbol" aria-hidden="true">a<span>✱</span></span>
        <span class="sidebar-label brand-name">Actiful</span>
      </RouterLink>
      <nav class="sidebar-navigation" aria-label="功能导航">
        <RouterLink
          v-for="item in navigation"
          :key="item.path"
          :to="item.path"
          :aria-label="item.name"
          class="sidebar-link"
          :class="{
            active:
              route.path === item.path || (item.path === '/create' && route.path.endsWith('/edit')),
          }"
          :aria-current="route.path === item.path ? 'page' : undefined"
        >
          <span class="sidebar-icon"><component :is="item.icon" :size="22" /></span>
          <span class="sidebar-label">{{ item.name }}</span>
        </RouterLink>
      </nav>
      <div class="sidebar-account">
        <RouterLink to="/login" class="sidebar-link" aria-label="登录">
          <span class="sidebar-icon"><UserRound :size="22" /></span
          ><span class="sidebar-label">登录</span>
        </RouterLink>
      </div>
    </div>
  </aside>
</template>

<style scoped>
/* Reserve a narrow rail. Expand over the page so content never jumps on hover. */
.sidebar-rail {
  position: relative;
  flex: 0 0 64px;
  width: 64px;
  height: 100%;
  z-index: 30;
}
.sidebar-panel {
  position: absolute;
  inset: 0 auto 0 0;
  width: 64px;
  overflow: hidden;
  background: #101010;
  border-right: 1px solid #ffffff15;
  transition:
    width 220ms ease,
    box-shadow 220ms ease;
  color: #aaa8a4;
}
.sidebar-brand {
  position: absolute;
  top: 14px;
  left: 8px;
  height: 48px;
  display: flex;
  align-items: center;
  white-space: nowrap;
  color: #d5f57c;
  text-decoration: none;
}
.brand-symbol {
  display: flex;
  align-items: baseline;
  justify-content: center;
  flex: 0 0 48px;
  width: 48px;
  font-size: 34px;
  font-weight: 900;
  letter-spacing: -3px;
}
.brand-symbol span {
  font-size: 16px;
  letter-spacing: 0;
}
.brand-name {
  font-size: 23px;
  font-weight: 800;
  letter-spacing: -1px;
  color: #f2f0e8;
}
.sidebar-navigation {
  position: absolute;
  top: 50%;
  left: 8px;
  right: 8px;
  transform: translateY(-50%);
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.sidebar-link {
  display: flex;
  align-items: center;
  min-height: 48px;
  border-radius: 9px;
  white-space: nowrap;
  text-decoration: none;
  transition:
    background 160ms ease,
    color 160ms ease;
}
.sidebar-icon {
  flex: 0 0 48px;
  width: 48px;
  display: flex;
  justify-content: center;
  align-items: center;
}
.sidebar-label {
  opacity: 0;
  visibility: hidden;
  transform: translateX(-6px);
  transition:
    opacity 160ms ease,
    transform 160ms ease,
    visibility 160ms;
  font-size: 14px;
  font-weight: 550;
  padding-left: 10px;
  padding-right: 18px;
}
.sidebar-link:hover {
  background: #ffffff0b;
  color: white;
}
.sidebar-link.active {
  background: #ffffff12;
  color: #d5f57c;
}
.sidebar-account {
  position: absolute;
  bottom: 12px;
  left: 8px;
  right: 8px;
  border-top: 1px solid #ffffff15;
  padding-top: 12px;
}
.sidebar-panel:focus-within {
  width: 208px;
  box-shadow: 12px 0 28px #0002;
}
.sidebar-panel:focus-within .sidebar-label {
  opacity: 1;
  visibility: visible;
  transform: none;
}
.sidebar-brand:focus-visible,
.sidebar-link:focus-visible {
  outline: 2px solid #d5f57c;
  outline-offset: -2px;
}
@media (hover: hover) and (pointer: fine) {
  .sidebar-panel:hover {
    width: 208px;
    box-shadow: 12px 0 28px #0002;
  }
  .sidebar-panel:hover .sidebar-label {
    opacity: 1;
    visibility: visible;
    transform: none;
  }
}
@media (max-height: 420px) {
  .sidebar-navigation {
    gap: 2px;
  }
  .sidebar-link {
    min-height: 38px;
  }
  .sidebar-brand {
    top: 2px;
    height: 40px;
  }
  .sidebar-account {
    bottom: 2px;
    padding-top: 4px;
  }
}
@media (prefers-reduced-motion: reduce) {
  .sidebar-panel,
  .sidebar-label,
  .sidebar-link {
    transition: none;
  }
}
</style>
