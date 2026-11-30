<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import Sidebar from '@/components/navigation/Sidebar.vue'
const scrollContainer = ref<HTMLElement | null>(null)
const route = useRoute()
watch(
  () => route.fullPath,
  async () => {
    await nextTick()
    scrollContainer.value?.scrollTo({ top: 0 })
  },
)
</script>

<template>
  <div class="relative flex h-screen overflow-hidden bg-neutral-950 text-white [--app-sidebar-width:4 rem] sm:[--app-sidebar-width:4.55rem]">

    <!-- 左侧导航栏 -->
    <Sidebar />

    <!-- 右侧内容 -->
    <div class="flex min-w-0 flex-1 flex-col">
      <!-- 当前路由页面 -->
      <main ref="scrollContainer" class="app-scroll min-h-0 flex-1 overflow-y-auto">
        <RouterView :key="route.path" />
      </main>
    </div>
  </div>
</template>

<style scoped>
.app-shell {
  position: fixed;
  inset: 0;
  height: 100dvh;
  overscroll-behavior: none;
}
.app-scroll {
  overscroll-behavior: none;
  overflow-x: hidden;
}
</style>
