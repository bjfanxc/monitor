import type { Ref } from 'vue'
import { storeToRefs } from 'pinia'
import { useThemeStore, type ThemeMode } from '@/stores/theme'

export function useTheme(): {
  mode: Ref<ThemeMode>
  isDark: Ref<boolean>
  setMode: (mode: ThemeMode) => void
  toggleTheme: () => void
  applyTheme: () => void
} {
  const store = useThemeStore()
  const { mode, isDark } = storeToRefs(store)
  return {
    mode,
    isDark,
    setMode: store.setMode,
    toggleTheme: store.toggleTheme,
    applyTheme: store.applyTheme,
  }
}
