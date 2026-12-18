<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { TreeInstance, TreeOptionProps } from 'element-plus'
import {
  Building2,
  ChevronDown,
  ChevronUp,
  ChevronsLeft,
  ChevronsRight,
  FileText,
  Folder,
  RefreshCw,
  Search,
} from 'lucide-vue-next'

defineOptions({ name: 'TreeSidebar' })

interface TreePropsConfig {
  children?: string
  label?: string
  disabled?: string
  isLeaf?: string
  class?: string
  [key: string]: unknown
}

interface InternalTreeNode {
  expanded?: boolean
  childNodes?: InternalTreeNode[]
  expand?: (recursive?: boolean, callback?: () => void) => void
  collapse?: () => void
}

interface CheckedInfo {
  checkedKeys: Array<string | number>
  checkedNodes: unknown[]
  halfCheckedKeys: Array<string | number>
  halfCheckedNodes: unknown[]
}

const props = withDefaults(
  defineProps<{
    treeData?: Array<Record<string, unknown>>
    title?: string
    titleIconClass?: string
    showSearch?: boolean
    searchPlaceholder?: string
    defaultCollapsed?: boolean
    treeProps?: TreePropsConfig
    nodeKey?: string
    expandOnClickNode?: boolean
    showCheckbox?: boolean
    checkStrictly?: boolean
    defaultExpandAll?: boolean
    defaultExpandedKeys?: Array<string | number>
    defaultWidth?: number
    collapsedWidth?: number
    minWidth?: number
    maxWidth?: number
    storageKey?: string
    enableStorage?: boolean
    filterMethod?: ((value: string, data: Record<string, unknown>) => boolean) | null
  }>(),
  {
    treeData: () => [],
    title: '树形结构',
    titleIconClass: 'el-icon-office-building',
    showSearch: true,
    searchPlaceholder: '请输入名称',
    defaultCollapsed: false,
    treeProps: () => ({
      children: 'children',
      label: 'label',
    }),
    nodeKey: 'id',
    expandOnClickNode: false,
    showCheckbox: false,
    checkStrictly: false,
    defaultExpandAll: false,
    defaultExpandedKeys: () => [],
    defaultWidth: 220,
    collapsedWidth: 20,
    minWidth: 180,
    maxWidth: 400,
    storageKey: 'tree-sidebar-width',
    enableStorage: true,
    filterMethod: null,
  }
)

const emit = defineEmits<{
  (e: 'collapsed-change', value: boolean): void
  (e: 'expanded-all-change', value: boolean): void
  (e: 'refresh'): void
  (e: 'node-click', data: Record<string, unknown>, node: unknown, event?: MouseEvent): void
  (e: 'check', data: Record<string, unknown>, checkedInfo: CheckedInfo): void
  (e: 'node-expand', data: Record<string, unknown>, node: unknown, nodeInstance?: unknown): void
  (e: 'node-collapse', data: Record<string, unknown>, node: unknown, nodeInstance?: unknown): void
  (e: 'search', value: string): void
}>()

const treeRef = ref<TreeInstance>()
const treeBindProps = computed<TreeOptionProps>(() => props.treeProps as unknown as TreeOptionProps)
const searchKeyword = ref('')
const collapsed = ref(props.defaultCollapsed)
const sidebarWidth = ref(props.defaultCollapsed ? props.collapsedWidth : props.defaultWidth)
const isResizing = ref(false)
const isLoadingFromStorage = ref(false)
const expandedAll = ref(props.defaultExpandAll)

let startX = 0
let startWidth = 0
let saveWidthTimer: number | null = null
let rafId: number | null = null

const isExpandedAll = ref(props.defaultExpandAll)

function getSavedWidth(): number | null {
  if (!props.enableStorage) {
    return null
  }
  try {
    const savedWidth = localStorage.getItem(props.storageKey)
    if (savedWidth) {
      const width = parseInt(savedWidth, 10)
      if (!Number.isNaN(width) && width >= props.minWidth && width <= props.maxWidth) {
        return width
      }
    }
  } catch (error) {
    console.warn(`Failed to load sidebar width from storage with key ${props.storageKey}:`, error)
  }
  return null
}

function saveWidthToStorage(): void {
  if (collapsed.value || !props.enableStorage) return
  try {
    localStorage.setItem(props.storageKey, sidebarWidth.value.toString())
  } catch (error) {
    console.warn(`Failed to save sidebar width to storage with key ${props.storageKey}:`, error)
  }
}

function handleCollapseChange(isCollapsed: boolean): void {
  if (isCollapsed) {
    saveWidthToStorage()
    sidebarWidth.value = props.collapsedWidth
  } else {
    const savedWidth = getSavedWidth()
    sidebarWidth.value = savedWidth !== null ? savedWidth : props.defaultWidth
  }
}

function getTreeRoot(): InternalTreeNode | null {
  const tree = treeRef.value as unknown as
    | { root?: InternalTreeNode; store?: { root?: InternalTreeNode } }
    | undefined
  if (!tree) {
    return null
  }
  return tree.root ?? tree.store?.root ?? null
}

function getAllNodes(rootNode: InternalTreeNode | null): InternalTreeNode[] {
  const nodes: InternalTreeNode[] = []
  const traverse = (node: InternalTreeNode | null | undefined): void => {
    if (!node) return
    nodes.push(node)
    if (node.childNodes && node.childNodes.length) {
      node.childNodes.forEach((child) => traverse(child))
    }
  }
  traverse(rootNode)
  return nodes
}

function expandAllNodes(): void {
  if (!treeRef.value) return
  const allNodes = getAllNodes(getTreeRoot())
  allNodes.forEach((node) => {
    if (node.expanded !== undefined && !node.expanded) {
      if (typeof node.expand === 'function') {
        node.expand()
      } else {
        node.expanded = true
      }
    }
  })
}

function collapseAllNodes(): void {
  if (!treeRef.value) return
  const allNodes = getAllNodes(getTreeRoot())
  allNodes.forEach((node) => {
    if (node.expanded !== undefined && node.expanded) {
      if (typeof node.collapse === 'function') {
        node.collapse()
      } else {
        node.expanded = false
      }
    }
  })
}

function clearTimers(): void {
  if (rafId !== null) {
    cancelAnimationFrame(rafId)
    rafId = null
  }
  if (saveWidthTimer !== null) {
    window.clearTimeout(saveWidthTimer)
    saveWidthTimer = null
  }
}

function toggleCollapsed(): void {
  collapsed.value = !collapsed.value
}

function toggleExpandAll(): void {
  isExpandedAll.value = !isExpandedAll.value
  expandedAll.value = isExpandedAll.value
}

function filterNodeMethod(value: string, data: Record<string, unknown>): boolean {
  if (props.filterMethod) {
    return props.filterMethod(value, data)
  }
  if (!value) return true
  const labelKey = props.treeProps.label ?? 'label'
  const label = data[labelKey]
  return typeof label === 'string' && label.indexOf(value) !== -1
}

function handleRefresh(): void {
  emit('refresh')
}

function onNodeClick(
  data: Record<string, unknown>,
  node: unknown,
  _nodeInstance?: unknown,
  evt?: MouseEvent
): void {
  emit('node-click', data, node, evt)
}

function onCheck(data: Record<string, unknown>, checkedInfo: CheckedInfo): void {
  emit('check', data, checkedInfo)
}

function onNodeExpand(data: Record<string, unknown>, node: unknown, nodeInstance?: unknown): void {
  emit('node-expand', data, node, nodeInstance)
}

function onNodeCollapse(data: Record<string, unknown>, node: unknown, nodeInstance?: unknown): void {
  emit('node-collapse', data, node, nodeInstance)
}

function hasChildren(data: Record<string, unknown>): boolean {
  const key = props.treeProps.children ?? 'children'
  const children = data[key]
  return Array.isArray(children) && children.length > 0
}

function setCurrentKey(key: string | number | null): void {
  treeRef.value?.setCurrentKey(key ?? undefined)
}

function getCurrentNode(): unknown {
  return treeRef.value?.getCurrentNode() ?? null
}

function getCurrentKey(): string | number | null {
  return treeRef.value?.getCurrentKey() ?? null
}

function setCheckedKeys(keys: Array<string | number>): void {
  if (treeRef.value && props.showCheckbox) {
    treeRef.value.setCheckedKeys(keys)
  }
}

function getCheckedKeys(): Array<string | number> {
  if (treeRef.value && props.showCheckbox) {
    return treeRef.value.getCheckedKeys() ?? []
  }
  return []
}

function getCheckedNodes(): unknown[] {
  if (treeRef.value && props.showCheckbox) {
    return treeRef.value.getCheckedNodes() ?? []
  }
  return []
}

function clearSearch(): void {
  searchKeyword.value = ''
  treeRef.value?.filter('')
}

function filter(value: string): void {
  searchKeyword.value = value
}

function disableUserSelect(): void {
  document.body.style.userSelect = 'none'
}

function enableUserSelect(): void {
  document.body.style.userSelect = ''
}

function handleResizeMove(e: MouseEvent | TouchEvent): void {
  if (!isResizing.value) return
  if (rafId !== null) {
    cancelAnimationFrame(rafId)
  }
  const clientX = 'touches' in e && e.touches.length > 0 ? e.touches[0]!.clientX : (e as MouseEvent).clientX
  rafId = requestAnimationFrame(() => {
    if (e.cancelable) {
      e.preventDefault()
    }
    const deltaX = clientX - startX
    const newWidth = startWidth + deltaX
    const clampedWidth = Math.max(props.minWidth, Math.min(props.maxWidth, newWidth))
    if (Math.abs(clampedWidth - sidebarWidth.value) >= 1) {
      sidebarWidth.value = clampedWidth
    }
    rafId = null
  })
}

function stopResize(): void {
  if (!isResizing.value) return
  isResizing.value = false
  if (rafId !== null) {
    cancelAnimationFrame(rafId)
    rafId = null
  }
  startX = 0
  startWidth = 0
  document.removeEventListener('mousemove', handleResizeMove)
  document.removeEventListener('mouseup', stopResize)
  document.removeEventListener('touchmove', handleResizeMove)
  document.removeEventListener('touchend', stopResize)
  enableUserSelect()
  saveWidthToStorage()
}

function startResize(e: MouseEvent | TouchEvent): void {
  e.preventDefault()
  e.stopPropagation()
  isResizing.value = true
  startX = 'touches' in e && e.touches.length > 0 ? e.touches[0]!.clientX : (e as MouseEvent).clientX
  startWidth = sidebarWidth.value

  if (e.type === 'mousedown') {
    document.addEventListener('mousemove', handleResizeMove)
    document.addEventListener('mouseup', stopResize)
  } else {
    document.addEventListener('touchmove', handleResizeMove, { passive: false })
    document.addEventListener('touchend', stopResize)
  }
  disableUserSelect()
}

function resetWidth(): void {
  sidebarWidth.value = props.defaultWidth
  saveWidthToStorage()
}

function getCurrentWidth(): number {
  return sidebarWidth.value
}

function setWidth(width: number): void {
  if (typeof width === 'number' && width >= props.minWidth && width <= props.maxWidth) {
    sidebarWidth.value = width
    if (!collapsed.value) {
      saveWidthToStorage()
    }
  }
}

watch(collapsed, (newVal, oldVal) => {
  if (newVal !== oldVal) {
    handleCollapseChange(newVal)
    emit('collapsed-change', newVal)
  }
})

watch(expandedAll, (newVal) => {
  isExpandedAll.value = newVal
  requestAnimationFrame(() => {
    if (newVal) {
      expandAllNodes()
    } else {
      collapseAllNodes()
    }
  })
  emit('expanded-all-change', newVal)
})

watch(searchKeyword, (val) => {
  if (treeRef.value) {
    treeRef.value.filter(val)
    emit('search', val)
  }
})

onMounted(() => {
  isLoadingFromStorage.value = true
  if (!collapsed.value && props.enableStorage) {
    const savedWidth = getSavedWidth()
    if (savedWidth !== null) {
      sidebarWidth.value = savedWidth
    }
  }
  requestAnimationFrame(() => {
    isLoadingFromStorage.value = false
  })
  if (expandedAll.value) {
    requestAnimationFrame(() => {
      expandAllNodes()
    })
  }
})

onBeforeUnmount(() => {
  clearTimers()
  document.removeEventListener('mousemove', handleResizeMove)
  document.removeEventListener('mouseup', stopResize)
  document.removeEventListener('touchmove', handleResizeMove)
  document.removeEventListener('touchend', stopResize)
  enableUserSelect()
})

defineExpose({
  resetWidth,
  getCurrentWidth,
  setWidth,
  getSavedWidth,
  saveWidthToStorage,
  toggleCollapsed,
  toggleExpandAll,
  expandAllNodes,
  collapseAllNodes,
  handleRefresh,
  setCurrentKey,
  getCurrentNode,
  getCurrentKey,
  setCheckedKeys,
  getCheckedKeys,
  getCheckedNodes,
  clearSearch,
  filter,
})
</script>

<template>
  <div
    class="tree-sidebar"
    :class="{
      collapsed: collapsed,
      resizing: isResizing,
      'no-initial-transition': isLoadingFromStorage,
    }"
    :style="{ width: sidebarWidth + 'px' }"
  >
    <div
      v-if="!collapsed"
      class="resize-handle"
      :class="{ active: isResizing }"
      @mousedown="startResize"
      @touchstart="startResize"
    />
    <div class="tree-header">
      <span v-show="!collapsed" class="tree-title" :data-icon-class="props.titleIconClass">
        <Building2 :size="14" class="tree-title-icon" />
        {{ props.title }}
      </span>
      <div v-show="!collapsed" class="tree-actions">
        <el-tooltip :content="isExpandedAll ? '收起全部' : '展开全部'" placement="right">
          <button
            type="button"
            class="tree-action-icon"
            :aria-label="isExpandedAll ? '收起全部' : '展开全部'"
            @click="toggleExpandAll"
          >
            <ChevronDown v-if="isExpandedAll" :size="14" />
            <ChevronUp v-else :size="14" />
          </button>
        </el-tooltip>
        <el-tooltip content="刷新" placement="right">
          <button type="button" class="tree-action-icon" aria-label="刷新" @click="handleRefresh">
            <RefreshCw :size="14" />
          </button>
        </el-tooltip>
        <slot name="actions"></slot>
      </div>
    </div>

    <div class="collapse-button-container">
      <el-tooltip :content="collapsed ? '展开' : '收起'" placement="right">
        <button
          type="button"
          class="collapse-button"
          :aria-label="collapsed ? '展开' : '收起'"
          @click="toggleCollapsed"
        >
          <ChevronsRight v-if="collapsed" :size="13" />
          <ChevronsLeft v-else :size="13" />
        </button>
      </el-tooltip>
    </div>

    <div v-if="props.showSearch" v-show="!collapsed" class="tree-search">
      <el-input
        v-model="searchKeyword"
        :placeholder="props.searchPlaceholder"
        clearable
        size="small"
      >
        <template #prefix>
          <Search class="el-input__icon" :size="13" />
        </template>
      </el-input>
    </div>

    <div v-show="!collapsed" class="tree-wrap">
      <el-tree
        ref="treeRef"
        :data="props.treeData"
        :props="treeBindProps"
        :expand-on-click-node="props.expandOnClickNode"
        :filter-node-method="filterNodeMethod"
        :default-expand-all="props.defaultExpandAll"
        :default-expanded-keys="props.defaultExpandedKeys"
        :node-key="props.nodeKey"
        :check-strictly="props.checkStrictly"
        :show-checkbox="props.showCheckbox"
        @node-click="onNodeClick"
        @check="onCheck"
        @node-expand="onNodeExpand"
        @node-collapse="onNodeCollapse"
      >
        <template #default="{ node, data }">
          <span class="tree-node">
            <slot name="node" :node="node" :data="data">
              <Folder
                v-if="hasChildren(data)"
                :size="14"
                class="node-icon is-folder"
              />
              <FileText v-else :size="14" class="node-icon" />
              <span class="node-label" :title="node.label">{{ node.label }}</span>
            </slot>
          </span>
        </template>
      </el-tree>
    </div>
  </div>
</template>

<style scoped lang="scss">
.tree-sidebar {
  position: relative;
  display: flex;
  flex-shrink: 0;
  flex-direction: column;
  width: 220px;
  overflow: hidden;
  background: var(--color-panel);
  border-right: 1px solid var(--color-border);
  transition: width 0.25s ease;

  &.collapsed {
    width: 42px;
  }

  &.resizing {
    transition: none;
    will-change: width;

    * {
      pointer-events: none !important;
    }
  }

  &.no-initial-transition {
    transition: none;
  }
}

.resize-handle {
  position: absolute;
  top: 0;
  right: 0;
  z-index: 20;
  width: 6px;
  height: 100%;
  cursor: col-resize;
  background: transparent;
  transition: background 0.2s;

  &:hover {
    background: var(--color-primary-border);
  }

  &.active {
    background: var(--color-primary);
  }
}

.collapse-button-container {
  position: absolute;
  top: 50%;
  right: 0;
  z-index: 100;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 15px;
  height: 20px;
  background: var(--color-panel-secondary);
  border: 1px solid var(--color-border);
  border-right: none;
  border-radius: 4px 0 0 4px;
  box-shadow: var(--shadow-xs);
  transform: translateY(-50%);
  transition: all 0.2s ease;

  .tree-sidebar.resizing & {
    pointer-events: none;
  }
}

.collapse-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  color: var(--color-muted);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 4px;
  transition: all 0.2s;

  &:hover {
    color: var(--color-primary);
    background: var(--color-primary-soft);
  }
}

.tree-header {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: space-between;
  height: 40px;
  padding: 0 10px;
  background: var(--color-panel-secondary);
  border-bottom: 1px solid var(--color-border);

  .tree-title {
    display: flex;
    gap: 5px;
    align-items: center;
    overflow: hidden;
    font-size: 13px;
    font-weight: 600;
    color: var(--color-text);
    white-space: nowrap;
  }

  .tree-title-icon {
    flex-shrink: 0;
    color: var(--color-primary);
  }

  .tree-actions {
    display: flex;
    flex-shrink: 0;
    gap: 4px;
    align-items: center;
  }
}

.tree-action-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 4px;
  color: var(--color-muted);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 4px;
  transition: all 0.2s;

  &:hover {
    color: var(--color-primary);
    background: var(--color-primary-soft);
  }
}

.tree-search {
  flex-shrink: 0;
  padding: 10px 10px 4px;
}

.tree-wrap {
  flex: 1;
  padding: 6px 6px 12px;
  overflow-y: auto;

  .tree-sidebar.resizing & {
    overflow: hidden;
  }

  &::-webkit-scrollbar {
    width: 4px;
  }

  &::-webkit-scrollbar-thumb {
    background: var(--color-border-strong);
    border-radius: 4px;

    &:hover {
      background: var(--color-muted);
    }
  }

  :deep(.el-tree) {
    background: transparent;
  }

  :deep(.el-tree-node__content) {
    height: 32px;
    margin-bottom: 1px;
    border-radius: 4px;

    &:hover {
      background: var(--color-panel-hover);
    }
  }

  :deep(.el-tree-node.is-current > .el-tree-node__content) {
    font-weight: 600;
    color: var(--color-primary);
    background: var(--color-primary-soft);

    .node-icon {
      color: var(--color-primary) !important;
    }
  }
}

.tree-node {
  display: flex;
  gap: 5px;
  align-items: center;
  overflow: hidden;
  font-size: 13px;

  .node-icon {
    flex-shrink: 0;
    color: var(--color-muted);
  }

  .node-icon.is-folder {
    color: var(--color-warning);
  }

  .node-label {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}
</style>
