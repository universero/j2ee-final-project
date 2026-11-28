<script setup lang="ts">
import { useRoute } from 'vue-router'
import {
  House,
  Compass,
  PlusSquare,
  UserRound,
} from 'lucide-vue-next'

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
    name: 'Create',
    path: '/create',
    icon: PlusSquare,
  },
]

</script>

<template>
  <aside class="flex h-full w-[60px] shrink-0 flex-col border-r border-white/10 bg-black">

    <!-- Logo -->
    <div class="flex h-16 items-center justify-center">
      <span class="text-2xl font-bold">Actiful</span>
    </div>

    <!-- Navigation -->
    <nav class="flex flex-1 flex-col items-center gap-3 py-4">

    <!-- 切换到对应的路由 -->
      <RouterLink
        v-for="item in navigation"
        :key="item.path"
        :to="item.path"
        class="flex h-10 w-10 items-center justify-center rounded-lg transition-colors duration-200"
        :class="route.path === item.path // 当前router样式处于激活状态
          ? 'bg-white/15 text-white'
          : 'text-neutral-500 hover:bg-white/10 hover:text-white'"
      >
        <!-- 动态组件, :is接收组件对象, 动态渲染-->
        <component :is="item.icon" :size="20" />
      </RouterLink>

    </nav>

    <!-- User -->
    <div class="flex h-16 items-center justify-center border-t border-white/10">
      <RouterLink
        to="/login"
        class="text-neutral-500 transition-colors hover:text-white"
      >
        <UserRound :size="20" />
      </RouterLink>
    </div>

  </aside>
</template>