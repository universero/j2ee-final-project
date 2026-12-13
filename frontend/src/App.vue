<script setup lang="ts">
import { computed, nextTick, provide, ref, watchEffect } from 'vue'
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
function applyTheme() {
  theme.value = theme.value === 'dark' ? 'light' : 'dark'
  window.localStorage.setItem('actiful-theme', theme.value)
}

function toggleTheme(event: MouseEvent) {
  const root = document.documentElement
  if (
    !document.startViewTransition ||
    window.matchMedia('(prefers-reduced-motion: reduce)').matches
  ) {
    applyTheme()
    return
  }
  if (root.classList.contains('theme-reveal')) return

  // Anchor the reveal to the icon even when the sidebar is expanded or activated by keyboard.
  const button = event.currentTarget as HTMLElement
  const { left, top, width, height } = (
    button.querySelector('svg') ?? button
  ).getBoundingClientRect()
  const x = left + width / 2
  const y = top + height / 2
  const radius = Math.hypot(Math.max(x, window.innerWidth - x), Math.max(y, window.innerHeight - y))

  root.style.setProperty('--theme-origin', `${x}px ${y}px`)
  root.style.setProperty('--theme-radius', `${Math.ceil(radius)}px`)
  root.classList.add('theme-reveal')
  const transition = document.startViewTransition(async () => {
    applyTheme()
    await nextTick()
  })
  void transition.finished.finally(() => {
    root.classList.remove('theme-reveal')
    root.style.removeProperty('--theme-origin')
    root.style.removeProperty('--theme-radius')
  })
}

provide(themeKey, { theme, toggleTheme })
</script>
<template>
  <RouterView />
</template>
