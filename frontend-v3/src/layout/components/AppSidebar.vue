<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { ShieldCheck } from 'lucide-vue-next'
import { usePermissionStore } from '@/stores/permission'
import { useSettingsStore } from '@/stores/settings'
import SidebarMenuItem from './SidebarMenuItem.vue'
import { filterVisibleMenus } from '../utils/menu'

defineOptions({ name: 'AppSidebar' })

const props = withDefaults(
  defineProps<{
    collapsed?: boolean
    isMobile?: boolean
    mobileOpen?: boolean
  }>(),
  {
    collapsed: false,
    isMobile: false,
    mobileOpen: false,
  }
)

const emit = defineEmits<{
  (e: 'select', path: string): void
}>()

const route = useRoute()
const permissionStore = usePermissionStore()
const settingsStore = useSettingsStore()

const isCollapsed = computed(() => props.collapsed && !props.isMobile)

const menus = computed(() => filterVisibleMenus(permissionStore.sidebarRouters))

const activeMenu = computed(() => {
  const active = route.meta.activeMenu
  return typeof active === 'string' && active ? active : route.path
})

const appTitle = computed(() => settingsStore.title || '监控管理系统')

function handleSelect(index: string): void {
  emit('select', index)
}
</script>

<template>
  <aside
    id="app-sidebar"
    class="app-sidebar"
    :class="{
      'is-collapsed': isCollapsed,
      'is-mobile': props.isMobile,
      'is-mobile-open': props.mobileOpen,
    }"
    aria-label="主导航"
  >
    <div v-if="settingsStore.sidebarLogo" class="app-sidebar__brand">
      <div class="app-sidebar__brand-pill">
        <span class="app-sidebar__mark" aria-hidden="true">
          <ShieldCheck :size="16" />
        </span>
        <span v-if="!isCollapsed" class="app-sidebar__title ds-truncate">
          {{ appTitle }}
        </span>
      </div>
    </div>

    <el-scrollbar class="app-sidebar__scroll">
      <el-menu
        class="app-sidebar__menu"
        :default-active="activeMenu"
        :collapse="isCollapsed"
        :collapse-transition="false"
        @select="handleSelect"
      >
        <SidebarMenuItem v-for="item in menus" :key="item.path" :item="item" />
      </el-menu>
      <p v-if="menus.length === 0" class="app-sidebar__empty">暂无可用菜单</p>
    </el-scrollbar>
  </aside>
</template>

<style scoped lang="scss">
@use '@/styles/variables.scss' as *;

.app-sidebar {
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  width: $sidebar-width;
  height: 100%;
  overflow: hidden;
  color: var(--color-sidebar-text);
  background-color: var(--color-sidebar);
  border-right: 1px solid var(--color-sidebar-border);
  transition: width var(--transition-base), transform var(--transition-base);
}

.app-sidebar.is-collapsed {
  width: $sidebar-collapsed-width;
}

.app-sidebar.is-mobile {
  position: fixed;
  top: 0;
  bottom: 0;
  left: 0;
  z-index: 1200;
  width: 240px;
  transform: translateX(-100%);
}

.app-sidebar.is-mobile.is-mobile-open {
  transform: translateX(0);
}

.app-sidebar__brand {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  height: $header-height;
  padding: 0 10px;
  overflow: hidden;
}

.app-sidebar__brand-pill {
  display: flex;
  gap: 8px;
  align-items: center;
  width: 100%;
  height: 38px;
  padding: 0 10px;
  overflow: hidden;
  background-color: var(--color-sidebar-hover);
  border: 1px solid var(--color-sidebar-border);
  border-radius: var(--radius-md);
}

.app-sidebar.is-collapsed .app-sidebar__brand-pill {
  justify-content: center;
  padding: 0;
}

.app-sidebar__mark {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  color: var(--color-primary);
  background-color: transparent;
  border: none;
  border-radius: 0;
}

.app-sidebar__title {
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-semibold);
  color: var(--color-sidebar-text-active);
  letter-spacing: 0.01em;
}

.app-sidebar__scroll {
  flex: 1;
  min-height: 0;
}

.app-sidebar__menu {
  --el-menu-base-level-padding: 10px;
  --el-menu-level-padding: 14px;
  --el-menu-icon-width: 16px;
  padding: 4px 0 12px;
  border-right: none;
}

.app-sidebar__empty {
  margin: 24px 0;
  font-size: var(--font-size-xs);
  color: var(--color-muted);
  text-align: center;
}

.app-sidebar.is-collapsed .app-sidebar__empty {
  display: none;
}

.app-sidebar__menu :deep(.el-menu-item),
.app-sidebar__menu :deep(.el-sub-menu__title) {
  height: 36px;
  line-height: 36px;
  margin: 2px 10px;
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-medium);
  color: var(--color-sidebar-text);
  letter-spacing: 0.005em;
  border-radius: var(--radius-sm);
  transition:
    background-color var(--transition-fast),
    color var(--transition-fast);
}

.app-sidebar__menu :deep(.el-menu-item:hover),
.app-sidebar__menu :deep(.el-sub-menu__title:hover) {
  color: var(--color-sidebar-text-active);
  background-color: var(--color-sidebar-hover);
}

.app-sidebar__menu :deep(.el-menu-item.is-active) {
  font-weight: var(--font-weight-semibold);
  color: var(--color-sidebar-text-active);
  background-color: var(--color-sidebar-active);
}

.app-sidebar__menu :deep(.el-sub-menu.is-active > .el-sub-menu__title) {
  color: var(--color-sidebar-text-active);
}

.app-sidebar__menu :deep(.el-menu-item .el-icon),
.app-sidebar__menu :deep(.el-sub-menu__title .el-icon) {
  flex-shrink: 0;
  width: 16px;
  margin-right: 10px;
  font-size: 16px;
  color: inherit;
  opacity: 0.85;
}

.app-sidebar__menu :deep(.el-menu-item.is-active .el-icon),
.app-sidebar__menu :deep(.el-menu-item:hover .el-icon),
.app-sidebar__menu :deep(.el-sub-menu__title:hover .el-icon) {
  opacity: 1;
}

.app-sidebar__menu :deep(.el-sub-menu__icon-arrow) {
  font-size: 12px;
  color: currentColor;
  opacity: 0.55;
}

.app-sidebar__menu :deep(.el-menu--inline) {
  background-color: transparent;
}

.app-sidebar:not(.is-collapsed) .app-sidebar__menu :deep(.el-menu-item > span),
.app-sidebar:not(.is-collapsed) .app-sidebar__menu :deep(.el-sub-menu__title > span) {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-sidebar.is-collapsed .app-sidebar__brand {
  padding: 0 10px;
}

.app-sidebar.is-collapsed .app-sidebar__menu {
  width: 100%;
}

.app-sidebar.is-collapsed .app-sidebar__menu :deep(.el-menu-item),
.app-sidebar.is-collapsed .app-sidebar__menu :deep(.el-sub-menu__title) {
  width: auto;
  margin: 2px 10px;
}

.app-sidebar.is-collapsed .app-sidebar__menu :deep(.el-menu-tooltip__trigger) {
  justify-content: center;
  width: 100%;
  padding: 0;
}

.app-sidebar.is-collapsed .app-sidebar__menu :deep(.el-menu-item .el-icon),
.app-sidebar.is-collapsed .app-sidebar__menu :deep(.el-sub-menu__title .el-icon) {
  margin-right: 0;
}
</style>
