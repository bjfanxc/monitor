<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Bell,
  ChevronRight,
  PanelLeftClose,
  PanelLeftOpen,
  Search,
  Settings2,
} from 'lucide-vue-next'
import AppDialog from '@/components/app/AppDialog.vue'
import AppEmpty from '@/components/app/AppEmpty.vue'
import AppSearch from '@/components/app/AppSearch.vue'
import AppThemeToggle from '@/components/app/AppThemeToggle.vue'
import { useAppStore } from '@/stores/app'
import { usePermissionStore } from '@/stores/permission'
import { useSettingsStore } from '@/stores/settings'
import AppBreadcrumb from './AppBreadcrumb.vue'
import AppUserMenu from './AppUserMenu.vue'
import { flattenSearchMenus, filterVisibleMenus, type SearchMenuItem } from '../utils/menu'
import { resolveMenuIcon } from '../utils/menuIcon'

defineOptions({ name: 'AppTopbar' })

const props = withDefaults(
  defineProps<{
    isMobile?: boolean
  }>(),
  {
    isMobile: false,
  }
)

const emit = defineEmits<{
  (e: 'toggle-sidebar'): void
  (e: 'open-settings'): void
}>()

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()
const permissionStore = usePermissionStore()
const settingsStore = useSettingsStore()

const searchOpen = ref(false)
const keyword = ref('')
const searchRef = ref<InstanceType<typeof AppSearch> | null>(null)
const noticeOpen = ref(false)
const noticeRef = ref<HTMLElement | null>(null)

const sidebarIcon = computed(() =>
  props.isMobile || appStore.sidebarCollapsed ? PanelLeftOpen : PanelLeftClose
)

const searchMenus = computed(() =>
  flattenSearchMenus(filterVisibleMenus(permissionStore.sidebarRouters))
)

const filteredResults = computed<SearchMenuItem[]>(() => {
  const query = keyword.value.trim().toLowerCase()
  if (!query) {
    return searchMenus.value
  }
  return searchMenus.value.filter(
    (item) =>
      item.title.toLowerCase().includes(query) || item.path.toLowerCase().includes(query)
  )
})

function openSearch(): void {
  noticeOpen.value = false
  searchOpen.value = true
}

function handleDialogOpened(): void {
  void nextTick(() => {
    searchRef.value?.focus()
  })
}

async function selectSearchItem(item: SearchMenuItem): Promise<void> {
  searchOpen.value = false
  keyword.value = ''
  if (item.external) {
    window.open(item.path, '_blank')
    return
  }
  await router.push({ path: item.path, query: item.query })
}

function handleSearchSubmit(): void {
  const first = filteredResults.value[0]
  if (first) {
    void selectSearchItem(first)
  }
}

function toggleNotice(): void {
  noticeOpen.value = !noticeOpen.value
}

function handleDocumentPointerDown(event: PointerEvent): void {
  if (!noticeOpen.value) {
    return
  }
  if (noticeRef.value && !noticeRef.value.contains(event.target as Node)) {
    noticeOpen.value = false
  }
}

function handleDocumentKeydown(event: KeyboardEvent): void {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
    event.preventDefault()
    openSearch()
    return
  }
  if (event.key === 'Escape' && noticeOpen.value) {
    noticeOpen.value = false
  }
}

watch(
  () => route.fullPath,
  () => {
    noticeOpen.value = false
  }
)

onMounted(() => {
  document.addEventListener('pointerdown', handleDocumentPointerDown)
  window.addEventListener('keydown', handleDocumentKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', handleDocumentPointerDown)
  window.removeEventListener('keydown', handleDocumentKeydown)
})
</script>

<template>
  <header class="app-topbar">
    <div class="app-topbar__left">
      <button
        type="button"
        class="app-topbar__icon-btn"
        :aria-label="appStore.sidebarCollapsed || props.isMobile ? '展开导航栏' : '折叠导航栏'"
        aria-controls="app-sidebar"
        @click="emit('toggle-sidebar')"
      >
        <component :is="sidebarIcon" :size="17" />
      </button>
      <AppBreadcrumb class="app-topbar__breadcrumb" />
    </div>

    <div class="app-topbar__right">
      <button
        type="button"
        class="app-topbar__search-trigger"
        aria-label="搜索菜单"
        @click="openSearch"
      >
        <Search :size="15" />
        <span class="app-topbar__search-text">搜索菜单</span>
        <kbd class="app-topbar__kbd">Ctrl K</kbd>
      </button>

      <div ref="noticeRef" class="app-topbar__notice">
        <button
          type="button"
          class="app-topbar__icon-btn"
          :class="{ 'is-active': noticeOpen }"
          aria-label="消息通知"
          aria-haspopup="dialog"
          :aria-expanded="noticeOpen"
          @click="toggleNotice"
        >
          <Bell :size="16" />
        </button>
        <Transition name="app-topbar-pop">
          <div
            v-if="noticeOpen"
            class="app-topbar__popover"
            role="dialog"
            aria-label="消息通知"
          >
            <div class="app-topbar__popover-header">
              <span class="app-topbar__popover-title">消息通知</span>
              <span class="app-topbar__popover-count">0 条未读</span>
            </div>
            <AppEmpty
              compact
              title="暂无新消息"
              description="新的系统通知会显示在这里"
              :icon="Bell"
            />
          </div>
        </Transition>
      </div>

      <AppThemeToggle compact />

      <button
        v-if="settingsStore.showSettings"
        type="button"
        class="app-topbar__icon-btn"
        aria-label="全局设置"
        @click="emit('open-settings')"
      >
        <Settings2 :size="16" />
      </button>

      <AppUserMenu />
    </div>

    <AppDialog
      v-model="searchOpen"
      title="搜索菜单"
      description="输入关键词快速跳转到对应页面"
      width="min(560px, calc(100vw - 32px))"
      @opened="handleDialogOpened"
      @closed="keyword = ''"
    >
      <div class="app-topbar__search-dialog">
        <AppSearch
          ref="searchRef"
          v-model="keyword"
          placeholder="搜索菜单名称或路径..."
          @search="handleSearchSubmit"
        />
        <div class="app-topbar__search-results" role="listbox" aria-label="菜单搜索结果">
          <button
            v-for="item in filteredResults"
            :key="`${item.title}-${item.path}`"
            type="button"
            class="app-topbar__search-item"
            role="option"
            @click="selectSearchItem(item)"
          >
            <span class="app-topbar__search-item-icon" aria-hidden="true">
              <component :is="resolveMenuIcon(item.icon) ?? Search" :size="15" />
            </span>
            <span class="app-topbar__search-item-main">
              <span class="app-topbar__search-item-title">{{ item.title }}</span>
              <span class="app-topbar__search-item-path">{{ item.path }}</span>
            </span>
            <ChevronRight :size="14" class="app-topbar__search-item-arrow" aria-hidden="true" />
          </button>
          <AppEmpty
            v-if="filteredResults.length === 0"
            compact
            title="未找到匹配的菜单"
            description="尝试更换关键词，或检查菜单访问权限"
            :icon="Search"
          />
        </div>
      </div>
    </AppDialog>
  </header>
</template>

<style scoped lang="scss">
@use '@/styles/variables.scss' as *;

.app-topbar {
  display: flex;
  flex-shrink: 0;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  height: $header-height;
  padding: 0 16px;
  background-color: var(--color-header);
  border-bottom: 1px solid var(--color-border);
}

.app-topbar__left {
  display: flex;
  flex: 1;
  gap: 10px;
  align-items: center;
  min-width: 0;
}

.app-topbar__breadcrumb {
  flex: 1;
  min-width: 0;
}

.app-topbar__right {
  display: flex;
  flex-shrink: 0;
  gap: 6px;
  align-items: center;
}

.app-topbar__icon-btn {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  color: var(--color-text-secondary);
  cursor: pointer;
  background-color: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition:
    color var(--transition-fast),
    background-color var(--transition-fast),
    border-color var(--transition-fast);
}

.app-topbar__icon-btn:hover,
.app-topbar__icon-btn.is-active {
  color: var(--color-text);
  background-color: var(--color-panel-secondary);
  border-color: var(--color-border);
}

.app-topbar__icon-btn:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-topbar__search-trigger {
  display: inline-flex;
  gap: 8px;
  align-items: center;
  width: 210px;
  height: 32px;
  padding: 0 8px 0 10px;
  font-size: var(--font-size-xs);
  color: var(--color-muted);
  cursor: pointer;
  background-color: var(--color-panel);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  transition:
    color var(--transition-fast),
    border-color var(--transition-fast),
    background-color var(--transition-fast);
}

.app-topbar__search-trigger:hover {
  color: var(--color-text-secondary);
  background-color: var(--color-panel-secondary);
  border-color: var(--color-border-strong);
}

.app-topbar__search-trigger:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-topbar__search-text {
  flex: 1;
  text-align: left;
}

.app-topbar__kbd {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 5px;
  font-family: var(--font-sans);
  font-size: 10px;
  color: var(--color-muted);
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xs);
}

.app-topbar__notice {
  position: relative;
}

.app-topbar__popover {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: var(--z-dropdown);
  width: min(300px, calc(100vw - 24px));
  background-color: var(--color-panel);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-md);
}

.app-topbar__popover-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid var(--color-border-subtle);
}

.app-topbar__popover-title {
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text);
}

.app-topbar__popover-count {
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

.app-topbar-pop-enter-active,
.app-topbar-pop-leave-active {
  transition:
    opacity var(--transition-fast),
    transform var(--transition-fast);
}

.app-topbar-pop-enter-from,
.app-topbar-pop-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

.app-topbar__search-dialog {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.app-topbar__search-results {
  display: flex;
  flex-direction: column;
  gap: 2px;
  max-height: 320px;
  overflow-y: auto;
}

.app-topbar__search-item {
  display: flex;
  gap: 10px;
  align-items: center;
  width: 100%;
  padding: 8px 10px;
  text-align: left;
  cursor: pointer;
  background-color: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition:
    background-color var(--transition-fast),
    border-color var(--transition-fast);
}

.app-topbar__search-item:hover {
  background-color: var(--color-panel-secondary);
  border-color: var(--color-border);
}

.app-topbar__search-item:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-topbar__search-item-icon {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  color: var(--color-primary);
  background-color: var(--color-primary-soft);
  border: 1px solid var(--color-primary-border);
  border-radius: var(--radius-sm);
}

.app-topbar__search-item-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.app-topbar__search-item-title {
  font-size: var(--font-size-sm);
  color: var(--color-text);
}

.app-topbar__search-item-path {
  overflow: hidden;
  font-size: var(--font-size-xs);
  color: var(--color-muted);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-topbar__search-item-arrow {
  flex-shrink: 0;
  color: var(--color-muted);
}

@media (max-width: 1024px) {
  .app-topbar__search-trigger {
    justify-content: center;
    width: 32px;
    padding: 0;
  }

  .app-topbar__search-text,
  .app-topbar__kbd {
    display: none;
  }
}

@media (max-width: 768px) {
  .app-topbar {
    gap: 6px;
    padding: 0 10px;
  }

  .app-topbar__left {
    gap: 4px;
  }

  .app-topbar__right {
    gap: 2px;
  }
}
</style>
