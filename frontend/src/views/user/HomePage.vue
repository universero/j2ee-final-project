
<script setup lang="ts">
import { ref } from 'vue'

const username = ref('User')
</script>

<template>
  <div class="min-h-screen bg-neutral-950 p-8 pl-[calc(var(--app-sidebar-width)+2rem)] text-white">
    <h1 class="text-3xl font-bold">
      Welcome back, {{ username }}!
    </h1>

    <p class="mt-3 text-neutral-400">
      Discover what's happening around you.
    </p>
  </div>
</template>

<style scoped>
</style>
