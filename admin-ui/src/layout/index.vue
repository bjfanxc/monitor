<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import type { AppRouteRecord } from '@/router/routes'
import type { TabTarget } from '@/stores/tagsView'
import { useAppStore } from '@/stores/app'
import { usePermissionStore } from '@/stores/permission'
import { useSettingsStore } from '@/stores/settings'
import { useTagsViewStore } from '@/stores/tagsView'
import AppSidebar from './components/AppSidebar.vue'
import AppTopbar from './components/AppTopbar.vue'
import AppTagsView from './components/AppTagsView.vue'
import AppMain from './components/AppMain.vue'
import AppSettings from './components/AppSettings.vue'
import { resolveMenuPath } from './utils/menu'

defineOptions({ name: 'AppLayout' })

const route = useRoute()
const appStore = useAppStore()
const permissionStore = usePermissionStore()
const settingsStore = useSettingsStore()
const tagsViewStore = useTagsViewStore()

const isMobile = ref(false)
const mobileSidebarOpen = ref(false)
const settingsOpen = ref(false)
let mediaQuery: MediaQueryList | null = null

function syncMobile(event: MediaQueryList | MediaQueryListEvent): void {
  isMobile.value = event.matches
  if (!event.matches) {
    mobileSidebarOpen.value = false
  }
}

onMounted(() => {
  mediaQuery = window.matchMedia('(max-width: 768px)')
  syncMobile(mediaQuery)
  mediaQuery.addEventListener('change', syncMobile)
})

onBeforeUnmount(() => {
  mediaQuery?.removeEventListener('change', syncMobile)
  mediaQuery = null
})

function handleToggleSidebar(): void {
  if (isMobile.value) {
    mobileSidebarOpen.value = !mobileSidebarOpen.value
    return
  }
  appStore.toggleSideBar()
}

function closeMobileSidebar(): void {
  mobileSidebarOpen.value = false
}

function collectAffixTags(routes: AppRouteRecord[], basePath = ''): TabTarget[] {
  const tags: TabTarget[] = []
  routes.forEach((item) => {
    const fullPath = resolveMenuPath(basePath, item.path)
    if (item.meta?.affix && item.name) {
      tags.push({
        path: fullPath,
        fullPath,
        name: item.name,
        meta: { ...item.meta },
      })
    }
    if (item.children && item.children.length > 0) {
      tags.push(...collectAffixTags(item.children, fullPath))
    }
  })
  return tags
}

function initTags(): void {
  if (settingsStore.tagsViewPersist) {
    tagsViewStore.loadPersistedViews()
  }
  const affixTags = collectAffixTags(permissionStore.routes)
  affixTags.forEach((tag) => {
    if (tag.name) {
      tagsViewStore.addAffixView(tag)
    }
  })
}

initTags()

watch(
  () => route.fullPath,
  () => {
    mobileSidebarOpen.value = false
    if (!route.name) {
      return
    }
    if (route.meta.link) {
      tagsViewStore.addIframeView(route)
    }
    tagsViewStore.addView(route)
    const current = tagsViewStore.visitedViews.find((item) => item.path === route.path)
    if (current && current.fullPath !== route.fullPath) {
      void tagsViewStore.updateVisitedView(route)
    }
  },
  { immediate: true }
)
</script>

<template>
  <div class="app-layout">
    <div
      v-if="isMobile && mobileSidebarOpen"
      class="app-layout__mask"
      aria-hidden="true"
      @click="closeMobileSidebar"
    />

    <AppSidebar
      :collapsed="appStore.sidebarCollapsed"
      :is-mobile="isMobile"
      :mobile-open="mobileSidebarOpen"
      @select="closeMobileSidebar"
    />

    <div
      class="app-layout__body"
      :class="{ 'is-scroll-page': !settingsStore.fixedHeader }"
    >
      <header class="app-layout__header">
        <AppTopbar
          :is-mobile="isMobile"
          @toggle-sidebar="handleToggleSidebar"
          @open-settings="settingsOpen = true"
        />
        <AppTagsView v-if="settingsStore.tagsView" />
      </header>

      <AppMain />

      <footer v-if="settingsStore.footerVisible" class="app-layout__footer">
        {{ settingsStore.footerContent }}
      </footer>
    </div>

    <AppSettings v-model="settingsOpen" />
  </div>
</template>

<style scoped lang="scss">
.app-layout {
  display: flex;
  width: 100%;
  height: 100%;
  overflow: hidden;
  background-color: var(--color-bg);
}

.app-layout__mask {
  position: fixed;
  inset: 0;
  z-index: 1100;
  background-color: var(--color-overlay);
}

.app-layout__body {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  height: 100%;
  overflow: hidden;
}

.app-layout__body.is-scroll-page {
  display: block;
  overflow-y: auto;
}

.app-layout__body.is-scroll-page :deep(.app-main) {
  overflow: visible;
}

.app-layout__header {
  flex-shrink: 0;
}

.app-layout__footer {
  flex-shrink: 0;
  padding: 12px 24px;
  font-size: var(--font-size-xs);
  color: var(--color-muted);
  text-align: center;
  background-color: var(--color-bg);
  border-top: 1px solid var(--color-border-subtle);
}
</style>
