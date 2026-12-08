import type { InjectionKey, Ref } from 'vue'
export const themeKey: InjectionKey<{
  theme: Ref<'light' | 'dark'>
  toggleTheme: () => void
}> = Symbol('theme')
