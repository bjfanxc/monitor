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
      <span class="app-sidebar__mark" aria-hidden="true">
        <ShieldCheck :size="18" />
      </span>
      <span v-if="!isCollapsed" class="app-sidebar__title ds-truncate">
        {{ appTitle }}
      </span>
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
  gap: 10px;
  align-items: center;
  height: $header-height;
  padding: 0 14px;
  overflow: hidden;
  border-bottom: 1px solid var(--color-sidebar-border);
}

.app-sidebar.is-collapsed .app-sidebar__brand {
  justify-content: center;
  padding: 0;
}

.app-sidebar__mark {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  color: var(--color-primary);
  background-color: var(--color-primary-soft);
  border: 1px solid var(--color-primary-border);
  border-radius: var(--radius-sm);
}

.app-sidebar__title {
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  color: var(--color-sidebar-text-active);
  letter-spacing: 0.01em;
}

.app-sidebar__scroll {
  flex: 1;
  min-height: 0;
}

.app-sidebar__menu {
  padding: 8px 0;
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
  height: 40px;
  line-height: 40px;
  border-radius: var(--radius-sm);
}

.app-sidebar__menu :deep(.el-menu-item .el-icon),
.app-sidebar__menu :deep(.el-sub-menu__title .el-icon) {
  width: 18px;
  margin-right: 8px;
}

.app-sidebar.is-collapsed .app-sidebar__menu :deep(.el-menu-item .el-icon),
.app-sidebar.is-collapsed .app-sidebar__menu :deep(.el-sub-menu__title .el-icon) {
  margin-right: 0;
}
</style>
