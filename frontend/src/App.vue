<script setup lang="ts">
import { computed, provide, ref, watchEffect } from 'vue'
import { useRoute } from 'vue-router'
import { themeKey } from '@/composables/theme'
const theme = ref<'light' | 'dark'>(
  window.localStorage.getItem('actiful-theme') === 'light' ? 'light' : 'dark',
)
const route = useRoute()
const isLanding = computed(() => route.path === '/')
watchEffect(() => {
  document.documentElement.dataset.theme = isLanding.value ? 'dark' : theme.value
})
function toggleTheme() {
  theme.value = theme.value === 'dark' ? 'light' : 'dark'
  window.localStorage.setItem('actiful-theme', theme.value)
}
provide(themeKey, { theme, toggleTheme })
</script>
<template>
  <RouterView />
</template>
