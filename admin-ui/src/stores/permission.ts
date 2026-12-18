import { defineStore } from 'pinia'
import type { RouteComponent, RouteRecordRaw } from 'vue-router'
import router from '@/router'
import { constantRoutes, dynamicRoutes, type AppRouteRecord } from '@/router/routes'
import { getRouters, type RouterMenu } from '@/api/menu'
import { hasPermiOr, hasRoleOr } from '@/utils/permission'
import Layout from '@/layout/index.vue'
import ParentView from '@/components/ParentView/index.vue'
import InnerLink from '@/layout/components/InnerLink/index.vue'

const viewModules = import.meta.glob('../views/**/*.vue')
let removeRouteFns: Array<() => void> = []

/**
 * 动态加载 views 下的页面组件（保持原项目 component 路径规则）
 */
export function loadView(view: string): RouteComponent {
  const normalized = view.replace(/^\/+/, '').replace(/\.vue$/, '')
  const candidates = [
    `../views/${normalized}.vue`,
    `../views/${normalized}/index.vue`,
  ]
  for (const candidate of candidates) {
    const loader = viewModules[candidate]
    if (loader) {
      return loader as unknown as RouteComponent
    }
  }
  console.warn(`[router] 未找到视图组件：${view}，已回退到 404 页面`)
  return (() => import('@/views/error/404.vue')) as unknown as RouteComponent
}

function convertComponent(component: string): RouteComponent {
  if (component === 'Layout') {
    return Layout
  }
  if (component === 'ParentView') {
    return ParentView
  }
  if (component === 'InnerLink') {
    return InnerLink
  }
  return loadView(component)
}

function filterChildren(childrenMap: RouterMenu[], lastRouter?: RouterMenu): RouterMenu[] {
  let children: RouterMenu[] = []
  childrenMap.forEach((el) => {
    el.path = lastRouter ? (lastRouter.path ?? '') + '/' + (el.path ?? '') : (el.path ?? '')
    if (el.children && el.children.length > 0 && el.component === 'ParentView') {
      children = children.concat(filterChildren(el.children, el))
    } else {
      children.push(el)
    }
  })
  return children
}

function filterAsyncRouter(asyncRouterMap: RouterMenu[], type = false): AppRouteRecord[] {
  return asyncRouterMap.map((route) => {
    const mapped: AppRouteRecord = {
      path: route.path ?? '',
      name: route.name,
      redirect: route.redirect,
      hidden: route.hidden,
      alwaysShow: route.alwaysShow,
      query: route.query,
      permissions: route.permissions,
      roles: route.roles,
      meta: route.meta ? { ...route.meta } : undefined,
    }
    if (route.component) {
      mapped.component = convertComponent(route.component)
    }
    let childMenus = route.children
    if (type && childMenus) {
      childMenus = filterChildren(childMenus)
    }
    if (childMenus && childMenus.length > 0) {
      mapped.children = filterAsyncRouter(childMenus, type)
    } else {
      delete mapped.children
      delete mapped.redirect
    }
    return mapped
  })
}

function filterDynamicRoutes(routes: AppRouteRecord[]): AppRouteRecord[] {
  const res: AppRouteRecord[] = []
  routes.forEach((route) => {
    if (route.permissions) {
      if (hasPermiOr(route.permissions)) {
        res.push(route)
      }
    } else if (route.roles) {
      if (hasRoleOr(route.roles)) {
        res.push(route)
      }
    }
  })
  return res
}

function cloneMenus(menus: RouterMenu[]): RouterMenu[] {
  return JSON.parse(JSON.stringify(menus)) as RouterMenu[]
}

function addRoutesToRouter(routes: AppRouteRecord[]): void {
  routes.forEach((route) => {
    removeRouteFns.push(router.addRoute(route as unknown as RouteRecordRaw))
  })
}

function registerCatchAllRoute(): void {
  removeRouteFns.push(
    router.addRoute({
      path: '/:pathMatch(.*)*',
      redirect: '/404',
      meta: { hidden: true },
    })
  )
}

function resetAddedRoutes(): void {
  removeRouteFns.forEach((remove) => remove())
  removeRouteFns = []
}

interface PermissionState {
  routes: AppRouteRecord[]
  addRoutes: AppRouteRecord[]
  defaultRoutes: AppRouteRecord[]
  topbarRouters: AppRouteRecord[]
  sidebarRouters: AppRouteRecord[]
}

export const usePermissionStore = defineStore('permission', {
  state: (): PermissionState => ({
    routes: [],
    addRoutes: [],
    defaultRoutes: [],
    topbarRouters: [],
    sidebarRouters: [],
  }),
  actions: {
    setRoutes(routes: AppRouteRecord[]): void {
      this.addRoutes = routes
      this.routes = constantRoutes.concat(routes)
    },
    setDefaultRoutes(routes: AppRouteRecord[]): void {
      this.defaultRoutes = constantRoutes.concat(routes)
    },
    setTopbarRoutes(routes: AppRouteRecord[]): void {
      this.topbarRouters = routes
    },
    setSidebarRouters(routes: AppRouteRecord[]): void {
      this.sidebarRouters = routes
    },
    generateRoutes(): Promise<AppRouteRecord[]> {
      return getRouters().then((res) => {
        const menuData = res.data ?? []
        const sidebarRoutes = filterAsyncRouter(cloneMenus(menuData))
        const rewriteRoutes = filterAsyncRouter(cloneMenus(menuData), true)

        const dynamicMenuRoutes = filterDynamicRoutes(
          filterAsyncRouter(dynamicRoutes as unknown as RouterMenu[])
        )

        resetAddedRoutes()
        addRoutesToRouter([...rewriteRoutes, ...dynamicMenuRoutes])
        registerCatchAllRoute()

        this.setRoutes(rewriteRoutes)
        this.setSidebarRouters(constantRoutes.concat(sidebarRoutes))
        this.setDefaultRoutes(sidebarRoutes)
        this.setTopbarRoutes(sidebarRoutes)
        return rewriteRoutes
      })
    },
    resetRoutes(): void {
      resetAddedRoutes()
      this.routes = []
      this.addRoutes = []
      this.defaultRoutes = []
      this.topbarRouters = []
      this.sidebarRouters = []
    },
  },
})
