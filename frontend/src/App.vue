<script setup lang="ts">
import { ref } from 'vue'
import { Sun, Moon } from 'lucide-vue-next'
const theme = ref(window.localStorage.getItem('actiful-theme') === 'light' ? 'light' : 'dark')
document.documentElement.dataset.theme = theme.value
function toggleTheme() {
  theme.value = theme.value === 'dark' ? 'light' : 'dark'
  document.documentElement.dataset.theme = theme.value
  window.localStorage.setItem('actiful-theme', theme.value)
}
</script>
<template>
  <RouterView />
  <button class="theme-toggle" type="button" :aria-label="theme === 'dark' ? '切换白色背景' : '切换黑色背景'" @click="toggleTheme">
    <Sun v-if="theme === 'dark'" :size="18" /><Moon v-else :size="18" />
    {{ theme === 'dark' ? '浅色' : '深色' }}
  </button>
</template>
