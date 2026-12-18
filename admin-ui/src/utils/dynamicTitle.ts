import { useSettingsStore } from '@/stores/settings'

/**
 * 动态修改页面标题（替代原 Vue2 中的动态标题指令/混入）
 */
export function useDynamicTitle(): void {
  const settingsStore = useSettingsStore()
  const baseTitle = import.meta.env.VITE_APP_TITLE || ''
  if (settingsStore.dynamicTitle) {
    settingsStore.setTitle(settingsStore.title)
  } else {
    document.title = baseTitle
  }
}
