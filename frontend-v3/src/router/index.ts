import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { constantRoutes, type AppRouteRecord } from './routes'

function toRouteRecord(route: AppRouteRecord): RouteRecordRaw {
  return route as unknown as RouteRecordRaw
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  scrollBehavior: () => ({ top: 0 }),
  routes: constantRoutes.map(toRouteRecord),
})

export default router
