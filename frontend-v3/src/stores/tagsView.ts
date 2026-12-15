import { defineStore } from 'pinia'
import type { LocationQuery, RouteLocationNormalized, RouteMeta } from 'vue-router'
import cache from '@/utils/cache'
import { useSettingsStore } from '@/stores/settings'

export interface TagView {
  path: string
  fullPath: string
  name?: string
  query?: LocationQuery
  meta?: RouteMeta
  title?: string
  uid?: number
}

export interface TabTarget {
  path: string
  fullPath?: string
  name?: string | symbol | null
  query?: LocationQuery
  meta?: RouteMeta
  title?: string
  uid?: number
}

type ViewInput = TagView | RouteLocationNormalized | TabTarget

interface TagsViewState {
  visitedViews: TagView[]
  cachedViews: string[]
  iframeViews: TagView[]
}

const PERSIST_KEY = 'tags-view-visited'

function isPersistEnabled(): boolean {
  return useSettingsStore().tagsViewPersist
}

function saveVisitedViews(views: TagView[]): void {
  if (!isPersistEnabled()) {
    return
  }
  const toSave = views
    .filter((v) => !(v.meta && v.meta.affix))
    .map((v) => ({
      path: v.path,
      fullPath: v.fullPath,
      name: v.name,
      title: v.title,
      query: v.query,
      meta: v.meta,
    }))
  cache.local.setJSON(PERSIST_KEY, toSave)
}

function loadVisitedViews(): TagView[] {
  return cache.local.getJSON<TagView[]>(PERSIST_KEY) || []
}

function clearVisitedViews(): void {
  cache.local.remove(PERSIST_KEY)
}

function normalizeView(view: ViewInput): TagView {
  const rawName = view.name
  const name = rawName === null || rawName === undefined ? undefined : String(rawName)
  const viewTitle = 'title' in view ? view.title : undefined
  return {
    path: view.path,
    fullPath: 'fullPath' in view && view.fullPath ? view.fullPath : view.path,
    name,
    query: view.query,
    meta: view.meta,
    title: viewTitle || view.meta?.title || 'no-name',
  }
}

export const useTagsViewStore = defineStore('tagsView', {
  state: (): TagsViewState => ({
    visitedViews: [],
    cachedViews: [],
    iframeViews: [],
  }),
  actions: {
    addView(view: ViewInput): void {
      this.addVisitedView(view)
      this.addCachedView(view)
    },
    addIframeView(view: ViewInput): void {
      const target = normalizeView(view)
      if (this.iframeViews.some((v) => v.path === target.path)) {
        return
      }
      this.iframeViews.push(target)
    },
    addVisitedView(view: ViewInput): void {
      const target = normalizeView(view)
      if (this.visitedViews.some((v) => v.path === target.path)) {
        return
      }
      this.visitedViews.push(target)
      saveVisitedViews(this.visitedViews)
    },
    addAffixView(view: ViewInput): void {
      const target = normalizeView(view)
      if (this.visitedViews.some((v) => v.path === target.path)) {
        return
      }
      this.visitedViews.unshift(target)
    },
    addCachedView(view: ViewInput): void {
      const name = typeof view.name === 'string' ? view.name : ''
      if (!name || !view.meta || view.meta.noCache) {
        return
      }
      if (this.cachedViews.includes(name)) {
        return
      }
      this.cachedViews.push(name)
    },
    delView(view: ViewInput): Promise<{ visitedViews: TagView[]; cachedViews: string[] }> {
      return new Promise((resolve) => {
        this.delVisitedView(view)
        this.delCachedView(view)
        resolve({
          visitedViews: [...this.visitedViews],
          cachedViews: [...this.cachedViews],
        })
      })
    },
    delVisitedView(view: ViewInput): Promise<TagView[]> {
      return new Promise((resolve) => {
        const index = this.visitedViews.findIndex((v) => v.path === view.path)
        if (index > -1) {
          this.visitedViews.splice(index, 1)
        }
        this.iframeViews = this.iframeViews.filter((item) => item.path !== view.path)
        saveVisitedViews(this.visitedViews)
        resolve([...this.visitedViews])
      })
    },
    delIframeView(view: ViewInput): Promise<TagView[]> {
      return new Promise((resolve) => {
        this.iframeViews = this.iframeViews.filter((item) => item.path !== view.path)
        resolve([...this.iframeViews])
      })
    },
    delCachedView(view: ViewInput): Promise<string[]> {
      return new Promise((resolve) => {
        const name = typeof view.name === 'string' ? view.name : ''
        const index = this.cachedViews.indexOf(name)
        if (index > -1) {
          this.cachedViews.splice(index, 1)
        }
        resolve([...this.cachedViews])
      })
    },
    delOthersViews(view: ViewInput): Promise<{ visitedViews: TagView[]; cachedViews: string[] }> {
      return new Promise((resolve) => {
        this.delOthersVisitedViews(view)
        this.delOthersCachedViews(view)
        resolve({
          visitedViews: [...this.visitedViews],
          cachedViews: [...this.cachedViews],
        })
      })
    },
    delOthersVisitedViews(view: ViewInput): Promise<TagView[]> {
      return new Promise((resolve) => {
        this.visitedViews = this.visitedViews.filter(
          (v) => v.meta?.affix || v.path === view.path
        )
        this.iframeViews = this.iframeViews.filter((item) => item.path === view.path)
        saveVisitedViews(this.visitedViews)
        resolve([...this.visitedViews])
      })
    },
    delOthersCachedViews(view: ViewInput): Promise<string[]> {
      return new Promise((resolve) => {
        const name = typeof view.name === 'string' ? view.name : ''
        const index = this.cachedViews.indexOf(name)
        if (index > -1) {
          this.cachedViews = this.cachedViews.slice(index, index + 1)
        } else {
          this.cachedViews = []
        }
        resolve([...this.cachedViews])
      })
    },
    delAllViews(): Promise<{ visitedViews: TagView[]; cachedViews: string[] }> {
      return new Promise((resolve) => {
        this.delAllVisitedViews()
        this.delAllCachedViews()
        resolve({
          visitedViews: [...this.visitedViews],
          cachedViews: [...this.cachedViews],
        })
      })
    },
    delAllVisitedViews(): Promise<TagView[]> {
      return new Promise((resolve) => {
        const affixTags = this.visitedViews.filter((tag) => tag.meta?.affix)
        this.visitedViews = affixTags
        this.iframeViews = []
        clearVisitedViews()
        resolve([...this.visitedViews])
      })
    },
    delAllCachedViews(): Promise<string[]> {
      return new Promise((resolve) => {
        this.cachedViews = []
        resolve([])
      })
    },
    updateVisitedView(view: ViewInput): Promise<void> {
      return new Promise((resolve) => {
        const target = normalizeView(view)
        const index = this.visitedViews.findIndex((v) => v.path === target.path)
        if (index > -1) {
          this.visitedViews[index] = { ...this.visitedViews[index], ...target }
        }
        resolve()
      })
    },
    delRightTags(view: ViewInput): Promise<TagView[]> {
      return new Promise((resolve) => {
        const index = this.visitedViews.findIndex((v) => v.path === view.path)
        if (index !== -1) {
          this.visitedViews = this.visitedViews.filter((item, idx) => {
            if (idx <= index || item.meta?.affix) {
              return true
            }
            const cachedIndex = this.cachedViews.indexOf(item.name ?? '')
            if (cachedIndex > -1) {
              this.cachedViews.splice(cachedIndex, 1)
            }
            if (item.meta?.link) {
              this.iframeViews = this.iframeViews.filter((v) => v.path !== item.path)
            }
            return false
          })
          saveVisitedViews(this.visitedViews)
        }
        resolve([...this.visitedViews])
      })
    },
    delLeftTags(view: ViewInput): Promise<TagView[]> {
      return new Promise((resolve) => {
        const index = this.visitedViews.findIndex((v) => v.path === view.path)
        if (index !== -1) {
          this.visitedViews = this.visitedViews.filter((item, idx) => {
            if (idx >= index || item.meta?.affix) {
              return true
            }
            const cachedIndex = this.cachedViews.indexOf(item.name ?? '')
            if (cachedIndex > -1) {
              this.cachedViews.splice(cachedIndex, 1)
            }
            if (item.meta?.link) {
              this.iframeViews = this.iframeViews.filter((v) => v.path !== item.path)
            }
            return false
          })
          saveVisitedViews(this.visitedViews)
        }
        resolve([...this.visitedViews])
      })
    },
    // 恢复持久化的 tags
    loadPersistedViews(): void {
      if (!isPersistEnabled()) {
        return
      }
      const views = loadVisitedViews()
      views.forEach((view) => {
        this.addVisitedView(view)
      })
    },
  },
})
