<script setup lang="ts">
import Sidebar from '@/components/navigation/Sidebar.vue'
</script>

<template>
  <div class="relative flex h-screen overflow-hidden bg-neutral-950 text-white [--app-sidebar-width:4 rem] sm:[--app-sidebar-width:4.55rem]">

    <!-- 左侧导航栏 -->
    <Sidebar />

    <!-- 右侧内容 -->
    <div class="flex min-w-0 flex-1 flex-col">

      <!-- 当前路由页面 -->
      <main class="min-h-0 flex-1 overflow-y-auto">
        <RouterView />
      </main>

    </div>

  </div>
</template>