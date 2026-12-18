import { defineStore } from 'pinia'
import cache from '@/utils/cache'

const LOCK_KEY = 'screen-lock'
const LOCK_PATH_KEY = 'screen-lock-path'
const DEFAULT_LOCK_PATH = '/index'

function readIsLock(): boolean {
  const stored = cache.local.getJSON<unknown>(LOCK_KEY)
  return stored === true
}

function readLockPath(): string {
  const stored = cache.local.get(LOCK_PATH_KEY)
  return stored || DEFAULT_LOCK_PATH
}

interface LockState {
  isLock: boolean
  lockPath: string
}

export const useLockStore = defineStore('lock', {
  state: (): LockState => ({
    isLock: readIsLock(),
    lockPath: readLockPath(),
  }),
  actions: {
    // 锁定屏幕，同时记录当前路径
    lockScreen(currentPath?: string): void {
      this.lockPath = currentPath || DEFAULT_LOCK_PATH
      cache.local.set(LOCK_PATH_KEY, this.lockPath)
      this.isLock = true
      cache.local.setJSON(LOCK_KEY, true)
    },
    // 解锁屏幕，重置路径
    unlockScreen(): void {
      this.isLock = false
      cache.local.setJSON(LOCK_KEY, false)
      this.lockPath = DEFAULT_LOCK_PATH
      cache.local.set(LOCK_PATH_KEY, DEFAULT_LOCK_PATH)
    },
  },
})
