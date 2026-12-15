import { defineStore } from 'pinia'

export type ThemeMode = 'dark' | 'light'

const STORAGE_KEY = 'v3-theme-mode'

function readStoredTheme(): ThemeMode {
  try {
    return window.localStorage.getItem(STORAGE_KEY) === 'light' ? 'light' : 'dark'
  } catch {
    return 'dark'
  }
}

function applyThemeAttribute(mode: ThemeMode): void {
  const root = document.documentElement
  root.dataset.theme = mode
  root.classList.toggle('dark', mode === 'dark')
  root.style.colorScheme = mode
  const meta = document.querySelector<HTMLMetaElement>('meta[name="theme-color"]')
  if (meta) {
    meta.content = mode === 'dark' ? '#20212a' : '#f4f5f9'
  }
}

interface ThemeState {
  mode: ThemeMode
}

export const useThemeStore = defineStore('theme', {
  state: (): ThemeState => ({
    mode: readStoredTheme(),
  }),
  getters: {
    isDark: (state): boolean => state.mode === 'dark',
  },
  actions: {
    applyTheme(): void {
      applyThemeAttribute(this.mode)
    },
    initTheme(): void {
      this.mode = readStoredTheme()
      this.applyTheme()
    },
    setMode(mode: ThemeMode): void {
      this.mode = mode
      this.applyTheme()
      try {
        window.localStorage.setItem(STORAGE_KEY, mode)
      } catch {
        // 忽略存储不可用场景
      }
    },
    toggleTheme(): void {
      this.setMode(this.mode === 'dark' ? 'light' : 'dark')
    },
  },
})
