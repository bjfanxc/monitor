import { defineStore } from 'pinia'
import cache from '@/utils/cache'

const sidebarStatusKey = 'sidebarStatus'
const sizeKey = 'size'

interface SidebarState {
  opened: boolean
  withoutAnimation: boolean
  hide: boolean
}

interface AppState {
  sidebar: SidebarState
  device: string
  size: string
}

export const useAppStore = defineStore('app', {
  state: (): AppState => ({
    sidebar: {
      opened: cache.local.get(sidebarStatusKey) ? cache.local.get(sidebarStatusKey) !== '0' : true,
      withoutAnimation: false,
      hide: false,
    },
    device: 'desktop',
    size: cache.local.get(sizeKey) || 'default',
  }),
  getters: {
    sidebarCollapsed(state): boolean {
      return !state.sidebar.opened
    },
  },
  actions: {
    toggleSideBar(): void {
      if (this.sidebar.hide) {
        return
      }
      this.sidebar.opened = !this.sidebar.opened
      this.sidebar.withoutAnimation = false
      cache.local.set(sidebarStatusKey, this.sidebar.opened ? '1' : '0')
    },
    closeSideBar(withoutAnimation: boolean): void {
      cache.local.set(sidebarStatusKey, '0')
      this.sidebar.opened = false
      this.sidebar.withoutAnimation = withoutAnimation
    },
    toggleSideBarHide(status: boolean): void {
      this.sidebar.hide = status
    },
    toggleDevice(device: string): void {
      this.device = device
    },
    setSize(size: string): void {
      this.size = size
      cache.local.set(sizeKey, size)
    },
    /** 兼容旧布局调用 */
    toggleSidebar(): void {
      this.toggleSideBar()
    },
  },
})
