import { defineStore } from 'pinia'
import defaultSettings, { type DefaultSettings } from '@/settings'
import cache from '@/utils/cache'

interface SettingPayload {
  key: keyof DefaultSettings
  value: DefaultSettings[keyof DefaultSettings]
}

const storageSetting = cache.local.getJSON<Partial<DefaultSettings>>('layout-setting') || {}

export const useSettingsStore = defineStore('settings', {
  state: (): DefaultSettings => ({
    title: storageSetting.title ?? defaultSettings.title,
    theme: storageSetting.theme ?? defaultSettings.theme,
    sideTheme:
      storageSetting.sideTheme === 'theme-dark'
        ? 'theme-light'
        : (storageSetting.sideTheme ?? defaultSettings.sideTheme),
    showSettings: storageSetting.showSettings ?? defaultSettings.showSettings,
    navType: storageSetting.navType ?? defaultSettings.navType,
    tagsView: storageSetting.tagsView ?? defaultSettings.tagsView,
    tagsViewPersist: storageSetting.tagsViewPersist ?? defaultSettings.tagsViewPersist,
    tagsIcon: storageSetting.tagsIcon ?? defaultSettings.tagsIcon,
    tagsViewStyle: storageSetting.tagsViewStyle ?? defaultSettings.tagsViewStyle,
    fixedHeader: storageSetting.fixedHeader ?? defaultSettings.fixedHeader,
    sidebarLogo: storageSetting.sidebarLogo ?? defaultSettings.sidebarLogo,
    dynamicTitle: storageSetting.dynamicTitle ?? defaultSettings.dynamicTitle,
    footerVisible: storageSetting.footerVisible ?? defaultSettings.footerVisible,
    footerContent: storageSetting.footerContent ?? defaultSettings.footerContent,
  }),
  actions: {
    changeSetting(payload: SettingPayload): void {
      const key = payload.key
      const value = payload.value
      const stateRecord = this.$state as unknown as Record<string, unknown>
      if (key in this.$state) {
        stateRecord[key] = value
      }
      const storage = cache.local.getJSON<Record<string, unknown>>('layout-setting') || {}
      storage[key] = value
      cache.local.setJSON('layout-setting', storage)
    },
    setTitle(title: string): void {
      this.title = title
      const baseTitle = import.meta.env.VITE_APP_TITLE || ''
      if (this.dynamicTitle) {
        document.title = title ? `${title} - ${baseTitle}` : baseTitle
      } else {
        document.title = baseTitle
      }
    },
    resetSettings(): void {
      Object.assign(this.$state, {
        ...defaultSettings,
        sideTheme:
          defaultSettings.sideTheme === 'theme-dark' ? 'theme-light' : defaultSettings.sideTheme,
      })
      cache.local.remove('layout-setting')
      document.title = defaultSettings.title
    },
  },
})
