import type { LocationQueryRaw } from 'vue-router'
import type { AppRouteRecord } from '@/router/routes'
import { checkPermi, checkRole } from '@/utils/permission'
import { isExternal } from '@/utils/validate'

export interface SearchMenuItem {
  path: string
  title: string
  icon?: string
  external?: boolean
  query?: LocationQueryRaw
}

/**
 * 与旧版若依 SidebarItem 保持一致的路径拼接规则
 */
export function resolveMenuPath(base: string, path: string): string {
  if (isExternal(path)) {
    return path
  }
  if (isExternal(base)) {
    return base
  }
  if (!path) {
    return base || '/'
  }
  if (path.startsWith('/')) {
    return path
  }
  if (!base || base === '/') {
    return '/' + path
  }
  return base.replace(/\/+$/, '') + '/' + path.replace(/^\/+/, '')
}

/**
 * 菜单 query 为 JSON 字符串时解析为路由 query
 */
export function parseMenuQuery(query?: string): LocationQueryRaw {
  if (!query) {
    return {}
  }
  try {
    return JSON.parse(query) as LocationQueryRaw
  } catch {
    return {}
  }
}

function isRouteAllowed(route: AppRouteRecord): boolean {
  if (route.permissions?.length && !checkPermi(route.permissions)) {
    return false
  }
  if (route.roles?.length && !checkRole(route.roles)) {
    return false
  }
  return true
}

/**
 * 过滤隐藏菜单与无权限菜单，保持原始路由结构不被修改
 */
export function filterVisibleMenus(routes: AppRouteRecord[]): AppRouteRecord[] {
  const result: AppRouteRecord[] = []
  routes.forEach((route) => {
    if (route.hidden || route.meta?.hidden === true || !isRouteAllowed(route)) {
      return
    }
    if (route.children && route.children.length > 0) {
      const children = filterVisibleMenus(route.children)
      if (children.length === 0) {
        return
      }
      result.push({ ...route, children })
      return
    }
    result.push(route)
  })
  return result
}

/**
 * 将可见菜单扁平化为搜索条目，处理单子节点折叠与外链
 */
export function flattenSearchMenus(routes: AppRouteRecord[], basePath = ''): SearchMenuItem[] {
  const result: SearchMenuItem[] = []
  routes.forEach((item) => {
    const fullPath = resolveMenuPath(basePath, item.path)
    const visibleChildren = (item.children ?? []).filter(
      (child) => !child.hidden && child.meta?.hidden !== true
    )
    const hasSingleChild = visibleChildren.length === 1 && !item.alwaysShow
    const isLeaf = visibleChildren.length === 0 || hasSingleChild

    if (isLeaf) {
      const target = hasSingleChild ? visibleChildren[0] : item
      const title = hasSingleChild ? target.meta?.title : item.meta?.title
      if (!title) {
        return
      }
      const path = hasSingleChild ? resolveMenuPath(fullPath, target.path) : fullPath
      const externalLink = isExternal(path) ? path : target.meta?.link
      result.push({
        path: externalLink || path,
        title,
        icon: target.meta?.icon ?? item.meta?.icon,
        external: Boolean(externalLink),
        query: externalLink ? undefined : parseMenuQuery(target.query),
      })
      return
    }

    result.push(...flattenSearchMenus(visibleChildren, fullPath))
  })
  return result
}
