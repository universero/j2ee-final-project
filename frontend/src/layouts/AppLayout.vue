<script setup lang="ts">
import Sidebar from '@/components/navigation/Sidebar.vue'
</script>

<template>
  <div class="flex h-screen overflow-hidden bg-neutral-950 text-white">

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