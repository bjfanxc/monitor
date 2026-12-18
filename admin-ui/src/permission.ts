import { ElMessage } from 'element-plus'
import router from '@/router'
import { pinia } from '@/stores'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import { useSettingsStore } from '@/stores/settings'
import { useLockStore } from '@/stores/lock'
import { getToken } from '@/utils/auth'
import { isPathMatch } from '@/utils/validate'
import { isRelogin } from '@/utils/request'
import progress from '@/utils/progress'

progress.configure({ showSpinner: false })

const whiteList = ['/login', '/register']

function isWhiteList(path: string): boolean {
  return whiteList.some((pattern) => isPathMatch(pattern, path))
}

router.beforeEach(async (to) => {
  progress.start()
  // 开发环境设计系统预览页无需登录与后端接口
  if (import.meta.env.DEV && to.path.startsWith('/design-system')) {
    progress.done()
    return true
  }
  const userStore = useUserStore(pinia)
  const permissionStore = usePermissionStore(pinia)
  const settingsStore = useSettingsStore(pinia)
  const lockStore = useLockStore(pinia)
  const token = getToken()

  if (token) {
    if (to.meta.title) {
      settingsStore.setTitle(to.meta.title)
    }
    if (to.path === '/login') {
      progress.done()
      return { path: '/' }
    }
    if (isWhiteList(to.path)) {
      return true
    }
    if (lockStore.isLock && to.path !== '/lock') {
      progress.done()
      return { path: '/lock' }
    }
    if (!lockStore.isLock && to.path === '/lock') {
      progress.done()
      return { path: '/' }
    }
    if (userStore.roles.length === 0) {
      isRelogin.show = true
      try {
        await userStore.getInfo()
        isRelogin.show = false
        await permissionStore.generateRoutes()
        return { ...to, replace: true }
      } catch (err) {
        isRelogin.show = false
        try {
          await userStore.logout()
        } catch {
          userStore.fedLogOut()
        }
        permissionStore.resetRoutes()
        ElMessage.error(err instanceof Error ? err.message : String(err))
        progress.done()
        return { path: '/' }
      }
    }
    return true
  }

  if (isWhiteList(to.path)) {
    return true
  }
  progress.done()
  return { path: '/login', query: { redirect: to.fullPath } }
})

router.afterEach(() => {
  progress.done()
})

router.onError(() => {
  progress.done()
})
