import type { RouteComponent, RouteMeta, RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

export interface AppRouteRecord {
  path: string
  name?: string
  component?: string | RouteComponent
  redirect?: string
  hidden?: boolean
  alwaysShow?: boolean
  permissions?: string[]
  roles?: string[]
  query?: string
  meta?: RouteMeta
  children?: AppRouteRecord[]
  props?: boolean | Record<string, unknown>
}

/**
 * 公共路由（与 monitor-ui/src/router/index.js 的 constantRoutes 对照）
 */
export const constantRoutes: AppRouteRecord[] = [
  {
    path: '/redirect',
    component: Layout,
    hidden: true,
    children: [
      {
        path: '/redirect/:path(.*)',
        component: () => import('@/views/redirect/index.vue'),
      },
    ],
  },
  {
    path: '/login',
    component: () => import('@/views/login/index.vue'),
    hidden: true,
  },
  {
    path: '/register',
    component: () => import('@/views/register.vue'),
    hidden: true,
  },
  {
    path: '/404',
    component: () => import('@/views/error/404.vue'),
    hidden: true,
  },
  {
    path: '/401',
    component: () => import('@/views/error/401.vue'),
    hidden: true,
  },
  {
    path: '/lock',
    component: () => import('@/views/lock.vue'),
    hidden: true,
    meta: { title: '锁定屏幕' },
  },
  {
    path: '/index',
    redirect: '/dashboard',
    hidden: true,
  },
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        name: 'Dashboard',
        meta: { title: '首页', icon: 'dashboard', affix: true },
      },
    ],
  },
  {
    path: '/user',
    component: Layout,
    hidden: true,
    redirect: 'noredirect',
    children: [
      {
        path: 'profile',
        component: () => import('@/views/system/user/profile/index.vue'),
        name: 'Profile',
        meta: { title: '个人中心', icon: 'user' },
      },
    ],
  },
]

// 设计系统预览页仅在开发环境挂载，生产构建不包含该路由
if (import.meta.env.DEV) {
  constantRoutes.push({
    path: '/design-system',
    component: Layout,
    hidden: true,
    children: [
      {
        path: '',
        component: () => import('@/views/design-system/index.vue'),
        name: 'DesignSystem',
        meta: { title: '设计系统' },
      },
    ],
  })
}

/**
 * 动态路由（与 monitor-ui/src/router/index.js 的 dynamicRoutes 对照）
 * 权限标识与页面 component 路径保持不变，页面组件待业务迁移阶段补充
 */
export const dynamicRoutes: AppRouteRecord[] = [
  {
    path: '/system/user-auth',
    component: 'Layout',
    hidden: true,
    permissions: ['system:user:edit'],
    children: [
      {
        path: 'role/:userId(\\d+)',
        component: 'system/user/authRole',
        name: 'AuthRole',
        meta: { title: '分配角色', activeMenu: '/system/user' },
      },
    ],
  },
  {
    path: '/system/role-auth',
    component: 'Layout',
    hidden: true,
    permissions: ['system:role:edit'],
    children: [
      {
        path: 'user/:roleId(\\d+)',
        component: 'system/role/authUser',
        name: 'AuthUser',
        meta: { title: '分配用户', activeMenu: '/system/role' },
      },
    ],
  },
  {
    path: '/system/dict-data',
    component: 'Layout',
    hidden: true,
    permissions: ['system:dict:list'],
    children: [
      {
        path: 'index/:dictId(\\d+)',
        component: 'system/dict/data',
        name: 'Data',
        meta: { title: '字典数据', activeMenu: '/system/dict' },
      },
    ],
  },
  {
    path: '/monitor/job-log',
    component: 'Layout',
    hidden: true,
    permissions: ['monitor:job:list'],
    children: [
      {
        path: 'index/:jobId(\\d+)',
        component: 'monitor/job/log',
        name: 'JobLog',
        meta: { title: '调度日志', activeMenu: '/monitor/job' },
      },
    ],
  },
  {
    path: '/tool/gen-edit',
    component: 'Layout',
    hidden: true,
    permissions: ['tool:gen:edit'],
    children: [
      {
        path: 'index/:tableId(\\d+)',
        component: 'tool/gen/editTable',
        name: 'GenEdit',
        meta: { title: '修改生成配置', activeMenu: '/tool/gen' },
      },
    ],
  },
]

export type RouterModule = RouteRecordRaw
