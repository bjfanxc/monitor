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
  --el-menu-base-level-padding: 12px;
  --el-menu-level-padding: 16px;
  --el-menu-icon-width: 16px;
  padding: 8px 0 12px;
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

/* 通用菜单项基础样式 */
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

/* ---------- 一级菜单：更亮、更大、更重 ---------- */
.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-0),
.app-sidebar__menu :deep(.el-sub-menu.sidebar-node--depth-0 > .el-sub-menu__title) {
  height: 40px;
  line-height: 40px;
  padding-left: 12px !important;
  font-size: var(--font-size-base);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-secondary);
  letter-spacing: 0.01em;
  border-radius: var(--radius-md);
}

.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-0 .el-icon),
.app-sidebar__menu
  :deep(.el-sub-menu.sidebar-node--depth-0 > .el-sub-menu__title .el-icon:not(.el-sub-menu__icon-arrow)) {
  width: 17px;
  margin-right: 10px;
  font-size: 17px;
  opacity: 0.9;
}

.app-sidebar__menu :deep(.el-sub-menu.sidebar-node--depth-0:not(.is-opened) > .el-sub-menu__title:hover) {
  color: var(--color-sidebar-text-active);
}

/* 展开的父级：浅背景 + 主色图标 */
.app-sidebar__menu :deep(.el-sub-menu.is-opened > .el-sub-menu__title) {
  font-weight: var(--font-weight-semibold);
  color: var(--color-sidebar-text-active);
  background-color: var(--color-sidebar-hover);
}

.app-sidebar__menu :deep(.el-sub-menu.is-opened > .el-sub-menu__title .el-icon:not(.el-sub-menu__icon-arrow)) {
  color: var(--color-primary);
  opacity: 1;
}

/* 一级叶子菜单选中态 */
.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-0.is-active) {
  font-weight: var(--font-weight-semibold);
  color: var(--color-sidebar-text-active);
  background-color: var(--color-sidebar-active);
}

.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-0.is-active .el-icon) {
  color: var(--color-primary);
  opacity: 1;
}

/* ---------- 二级菜单：缩进、收敛、带引导线 ---------- */
.app-sidebar__menu :deep(.el-menu--inline) {
  position: relative;
  padding: 2px 0 6px;
  background-color: transparent;
}

.app-sidebar__menu :deep(.el-menu--inline)::before {
  position: absolute;
  top: 4px;
  bottom: 8px;
  left: 30px;
  width: 1px;
  content: '';
  background-color: var(--color-border);
  border-radius: var(--radius-pill);
}

.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-1),
.app-sidebar__menu :deep(.el-sub-menu.sidebar-node--depth-1 > .el-sub-menu__title) {
  height: 34px;
  line-height: 34px;
  margin: 1px 10px;
  padding-left: 42px !important;
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-regular);
  color: var(--color-sidebar-text);
  letter-spacing: 0;
  border-radius: var(--radius-sm);
}

.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-1 .el-icon),
.app-sidebar__menu
  :deep(.el-sub-menu.sidebar-node--depth-1 > .el-sub-menu__title .el-icon:not(.el-sub-menu__icon-arrow)) {
  width: 14px;
  margin-right: 8px;
  font-size: 14px;
  opacity: 0.7;
}

.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-1:hover),
.app-sidebar__menu :deep(.el-sub-menu.sidebar-node--depth-1 > .el-sub-menu__title:hover) {
  color: var(--color-sidebar-text-active);
  background-color: var(--color-sidebar-hover);
}

/* 二级子项选中：主色文字 + 浅主色背景 + 引导线上的主色指示条 */
.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-1.is-active) {
  position: relative;
  font-weight: var(--font-weight-medium);
  color: var(--color-primary-hover);
  background-color: var(--color-primary-soft);
}

.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-1.is-active .el-icon) {
  color: var(--color-primary-hover);
  opacity: 1;
}

.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-1.is-active)::before {
  position: absolute;
  top: 50%;
  left: 19px;
  width: 3px;
  height: 16px;
  content: '';
  background-color: var(--color-primary);
  border-radius: var(--radius-pill);
  transform: translateY(-50%);
}

/* 三级菜单（如有）：进一步缩进 */
.app-sidebar__menu :deep(.el-menu-item.sidebar-node--depth-2),
.app-sidebar__menu :deep(.el-sub-menu.sidebar-node--depth-2 > .el-sub-menu__title) {
  padding-left: 58px !important;
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-regular);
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
  justify-content: center;
  width: auto;
  margin: 2px 10px;
  padding: 0 !important;
}

.app-sidebar.is-collapsed .app-sidebar__menu :deep(.el-menu-tooltip__trigger) {
  justify-content: center;
  width: 100%;
  padding: 0 !important;
}

.app-sidebar.is-collapsed .app-sidebar__menu :deep(.el-menu-item .el-icon),
.app-sidebar.is-collapsed .app-sidebar__menu :deep(.el-sub-menu__title .el-icon:not(.el-sub-menu__icon-arrow)) {
  width: 16px;
  margin: 0 !important;
}
</style>
