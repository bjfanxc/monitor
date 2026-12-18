import router from '@/router'
import { useTagsViewStore } from '@/stores/tagsView'
import type { TabTarget } from '@/stores/tagsView'
import type { LocationQueryRaw, RouteLocationNormalized, RouteLocationRaw } from 'vue-router'

type TabPage = TabTarget | RouteLocationNormalized

const tab = {
  // 刷新当前tab页签
  refreshPage(obj?: TabPage): Promise<void> {
    const currentRoute = router.currentRoute.value
    const { path, query, matched } = currentRoute
    // 防止在重定向过程中重复刷新
    if (path.startsWith('/redirect/')) {
      return Promise.resolve()
    }
    let target: TabTarget | undefined = obj
      ? {
          path: obj.path,
          fullPath: obj.fullPath,
          name: obj.name,
          query: obj.query,
          meta: obj.meta,
        }
      : undefined
    if (obj === undefined) {
      matched.forEach((m) => {
        const component = m.components?.default as { name?: string } | undefined
        if (component?.name) {
          if (!['Layout', 'ParentView'].includes(component.name)) {
            target = { name: component.name, path, query }
          }
        }
      })
    }
    const tagsViewStore = useTagsViewStore()
    return tagsViewStore.delCachedView(target ?? currentRoute).then(() => {
      const targetPath = target?.path ?? path
      const targetQuery = target?.query ?? query
      void router.replace({
        path: '/redirect' + targetPath,
        query: targetQuery,
      })
    })
  },
  // 关闭当前tab页签，打开新页签
  closeOpenPage(obj?: RouteLocationRaw): Promise<unknown> {
    const tagsViewStore = useTagsViewStore()
    void tagsViewStore.delView(router.currentRoute.value)
    if (obj !== undefined) {
      return router.push(obj)
    }
    return Promise.resolve()
  },
  // 关闭指定tab页签
  closePage(obj?: TabPage): Promise<unknown> {
    const tagsViewStore = useTagsViewStore()
    if (obj === undefined) {
      return tagsViewStore.delView(router.currentRoute.value).then(({ visitedViews }) => {
        const latestView = visitedViews.slice(-1)[0]
        if (latestView) {
          return router.push(latestView.fullPath)
        }
        return router.push('/')
      })
    }
    return tagsViewStore.delView(obj)
  },
  // 关闭所有tab页签
  closeAllPage(): Promise<{ visitedViews: unknown[]; cachedViews: string[] }> {
    return useTagsViewStore().delAllViews()
  },
  // 关闭左侧tab页签
  closeLeftPage(obj?: TabPage): Promise<unknown[]> {
    return useTagsViewStore().delLeftTags(obj ?? router.currentRoute.value)
  },
  // 关闭右侧tab页签
  closeRightPage(obj?: TabPage): Promise<unknown[]> {
    return useTagsViewStore().delRightTags(obj ?? router.currentRoute.value)
  },
  // 关闭其他tab页签
  closeOtherPage(obj?: TabPage): Promise<unknown> {
    return useTagsViewStore().delOthersViews(obj ?? router.currentRoute.value)
  },
  // 添加tab页签
  openPage(title: string, url: string, params?: LocationQueryRaw): Promise<unknown> {
    useTagsViewStore().addView({ path: url, meta: { title } })
    return router.push({ path: url, query: params })
  },
  // 修改tab页签
  updatePage(obj: TabPage): Promise<void> {
    return useTagsViewStore().updateVisitedView(obj)
  },
}

export default tab
