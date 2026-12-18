<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ChevronLeft,
  ChevronRight,
  CircleX,
  RefreshCw,
  RotateCcw,
  X,
} from 'lucide-vue-next'
import type { TagView } from '@/stores/tagsView'
import { useSettingsStore } from '@/stores/settings'
import { useTagsViewStore } from '@/stores/tagsView'
import { resolveMenuIcon } from '../utils/menuIcon'

defineOptions({ name: 'AppTagsView' })

interface ContextMenuState {
  visible: boolean
  x: number
  y: number
  tag: TagView | null
}

const route = useRoute()
const router = useRouter()
const settingsStore = useSettingsStore()
const tagsViewStore = useTagsViewStore()

const scrollRef = ref<HTMLElement | null>(null)
const menuRef = ref<HTMLElement | null>(null)
const contextMenu = ref<ContextMenuState>({
  visible: false,
  x: 0,
  y: 0,
  tag: null,
})

const visitedViews = computed(() => tagsViewStore.visitedViews)

const contextTagIndex = computed(() => {
  const tag = contextMenu.value.tag
  if (!tag) {
    return -1
  }
  return visitedViews.value.findIndex((item) => item.path === tag.path)
})

function isActive(tag: TagView): boolean {
  return tag.path === route.path
}

function isAffix(tag: TagView): boolean {
  return Boolean(tag.meta?.affix)
}

function tagTitle(tag: TagView): string {
  return tag.title || tag.meta?.title || '未命名页面'
}

function tagIcon(tag: TagView) {
  if (!settingsStore.tagsIcon) {
    return null
  }
  return resolveMenuIcon(tag.meta?.icon)
}

function scrollActiveIntoView(): void {
  const container = scrollRef.value
  if (!container) {
    return
  }
  const active = container.querySelector<HTMLElement>('.app-tags-view__tag.is-active')
  if (!active) {
    return
  }
  const targetLeft = active.offsetLeft - (container.clientWidth - active.offsetWidth) / 2
  container.scrollTo({ left: Math.max(0, targetLeft), behavior: 'smooth' })
}

function handleTagClick(tag: TagView): void {
  closeContextMenu()
  if (!isActive(tag)) {
    void router.push(tag.fullPath)
  }
}

async function closeSelectedTag(tag: TagView): Promise<void> {
  if (isAffix(tag)) {
    return
  }
  const wasActive = isActive(tag)
  await tagsViewStore.delView(tag)
  if (wasActive) {
    toLastView(tagsViewStore.visitedViews, tag)
  }
}

function toLastView(visited: TagView[], view?: TagView | null): void {
  const latest = visited[visited.length - 1]
  if (latest) {
    void router.push(latest.fullPath)
    return
  }
  if (view?.fullPath.startsWith('/redirect')) {
    void router.replace(view.fullPath)
    return
  }
  void router.push('/')
}

async function refreshSelectedTag(tag: TagView): Promise<void> {
  await tagsViewStore.delCachedView(tag)
  await nextTick()
  void router.replace(`/redirect${tag.fullPath}`)
}

async function closeOtherTags(tag: TagView): Promise<void> {
  await tagsViewStore.delOthersViews(tag)
  if (!isActive(tag)) {
    void router.push(tag.fullPath)
  }
}

async function closeLeftTags(tag: TagView): Promise<void> {
  await tagsViewStore.delLeftTags(tag)
  if (!visitedViews.value.some((item) => item.path === route.path)) {
    void router.push(tag.fullPath)
  }
}

async function closeRightTags(tag: TagView): Promise<void> {
  await tagsViewStore.delRightTags(tag)
  if (!visitedViews.value.some((item) => item.path === route.path)) {
    void router.push(tag.fullPath)
  }
}

async function closeAllTags(tag: TagView): Promise<void> {
  await tagsViewStore.delAllViews()
  if (!tagsViewStore.visitedViews.some((item) => item.path === route.path)) {
    toLastView(tagsViewStore.visitedViews, tag)
  }
}

function openContextMenu(event: MouseEvent, tag: TagView): void {
  contextMenu.value = {
    visible: true,
    x: event.clientX,
    y: event.clientY,
    tag,
  }
  addGlobalListeners()
  void nextTick(() => {
    const menu = menuRef.value
    if (!menu) {
      return
    }
    contextMenu.value.x = Math.max(
      8,
      Math.min(event.clientX, window.innerWidth - menu.offsetWidth - 8)
    )
    contextMenu.value.y = Math.max(
      8,
      Math.min(event.clientY, window.innerHeight - menu.offsetHeight - 8)
    )
  })
}

function closeContextMenu(): void {
  if (!contextMenu.value.visible) {
    return
  }
  contextMenu.value.visible = false
  contextMenu.value.tag = null
  removeGlobalListeners()
}

function handleOutsidePointerDown(event: PointerEvent): void {
  if (menuRef.value?.contains(event.target as Node)) {
    return
  }
  closeContextMenu()
}

function handleContextKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') {
    closeContextMenu()
  }
}

function addGlobalListeners(): void {
  window.addEventListener('pointerdown', handleOutsidePointerDown)
  window.addEventListener('scroll', closeContextMenu, true)
  window.addEventListener('resize', closeContextMenu)
  window.addEventListener('keydown', handleContextKeydown)
}

function removeGlobalListeners(): void {
  window.removeEventListener('pointerdown', handleOutsidePointerDown)
  window.removeEventListener('scroll', closeContextMenu, true)
  window.removeEventListener('resize', closeContextMenu)
  window.removeEventListener('keydown', handleContextKeydown)
}

function runContextAction(action: 'refresh' | 'close' | 'others' | 'left' | 'right' | 'all'): void {
  const tag = contextMenu.value.tag
  closeContextMenu()
  if (!tag) {
    return
  }
  switch (action) {
    case 'refresh':
      void refreshSelectedTag(tag)
      break
    case 'close':
      void closeSelectedTag(tag)
      break
    case 'others':
      void closeOtherTags(tag)
      break
    case 'left':
      void closeLeftTags(tag)
      break
    case 'right':
      void closeRightTags(tag)
      break
    case 'all':
      void closeAllTags(tag)
      break
  }
}

function scrollBy(direction: -1 | 1): void {
  const container = scrollRef.value
  if (!container) {
    return
  }
  container.scrollBy({ left: direction * 200, behavior: 'smooth' })
}

function handleWheel(event: WheelEvent): void {
  const container = scrollRef.value
  if (!container || container.scrollWidth <= container.clientWidth) {
    return
  }
  event.preventDefault()
  container.scrollLeft += event.deltaY
}

watch(
  () => [route.path, visitedViews.value.length],
  () => {
    void nextTick(scrollActiveIntoView)
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  removeGlobalListeners()
})
</script>

<template>
  <div
    class="app-tags-view"
    :class="`is-style-${settingsStore.tagsViewStyle || 'card'}`"
    role="tablist"
    aria-label="已打开页面"
  >
    <button
      type="button"
      class="app-tags-view__scroll-btn"
      aria-label="向左滚动标签"
      @click="scrollBy(-1)"
    >
      <ChevronLeft :size="15" />
    </button>

    <div ref="scrollRef" class="app-tags-view__track" @wheel="handleWheel">
      <div
        v-for="tag in visitedViews"
        :key="tag.path"
        class="app-tags-view__tag"
        :class="{ 'is-active': isActive(tag), 'is-affix': isAffix(tag) }"
        role="tab"
        :aria-selected="isActive(tag)"
        tabindex="0"
        @click="handleTagClick(tag)"
        @keydown.enter.prevent="handleTagClick(tag)"
        @keydown.space.prevent="handleTagClick(tag)"
        @contextmenu.prevent="openContextMenu($event, tag)"
      >
        <span v-if="isActive(tag)" class="app-tags-view__dot" aria-hidden="true" />
        <component :is="tagIcon(tag)" v-if="tagIcon(tag)" :size="13" class="app-tags-view__icon" />
        <span class="app-tags-view__title">{{ tagTitle(tag) }}</span>
        <button
          v-if="!isAffix(tag)"
          type="button"
          class="app-tags-view__close"
          :aria-label="`关闭 ${tagTitle(tag)}`"
          @click.stop="closeSelectedTag(tag)"
        >
          <X :size="12" />
        </button>
      </div>
    </div>

    <button
      type="button"
      class="app-tags-view__scroll-btn"
      aria-label="向右滚动标签"
      @click="scrollBy(1)"
    >
      <ChevronRight :size="15" />
    </button>

    <Teleport to="body">
      <div
        v-if="contextMenu.visible && contextMenu.tag"
        ref="menuRef"
        class="app-tags-view__context"
        role="menu"
        :style="{ left: `${contextMenu.x}px`, top: `${contextMenu.y}px` }"
      >
        <button
          type="button"
          class="app-tags-view__context-item"
          role="menuitem"
          @click="runContextAction('refresh')"
        >
          <RefreshCw :size="14" />
          <span>刷新页面</span>
        </button>
        <button
          type="button"
          class="app-tags-view__context-item"
          role="menuitem"
          :disabled="isAffix(contextMenu.tag)"
          @click="runContextAction('close')"
        >
          <X :size="14" />
          <span>关闭当前</span>
        </button>
        <div class="app-tags-view__context-divider" role="separator" />
        <button
          type="button"
          class="app-tags-view__context-item"
          role="menuitem"
          @click="runContextAction('others')"
        >
          <CircleX :size="14" />
          <span>关闭其他</span>
        </button>
        <button
          type="button"
          class="app-tags-view__context-item"
          role="menuitem"
          :disabled="contextTagIndex <= 0"
          @click="runContextAction('left')"
        >
          <ChevronLeft :size="14" />
          <span>关闭左侧</span>
        </button>
        <button
          type="button"
          class="app-tags-view__context-item"
          role="menuitem"
          :disabled="contextTagIndex >= visitedViews.length - 1"
          @click="runContextAction('right')"
        >
          <ChevronRight :size="14" />
          <span>关闭右侧</span>
        </button>
        <div class="app-tags-view__context-divider" role="separator" />
        <button
          type="button"
          class="app-tags-view__context-item"
          role="menuitem"
          @click="runContextAction('all')"
        >
          <RotateCcw :size="14" />
          <span>关闭全部</span>
        </button>
      </div>
    </Teleport>
  </div>
</template>

<style scoped lang="scss">
.app-tags-view {
  display: flex;
  flex-shrink: 0;
  gap: 2px;
  align-items: center;
  height: 36px;
  padding: 0 8px;
  background-color: var(--color-header);
  border-bottom: 1px solid var(--color-border);
}

.app-tags-view__scroll-btn {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  padding: 0;
  color: var(--color-muted);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: var(--radius-xs);
  transition:
    color var(--transition-fast),
    background-color var(--transition-fast);
}

.app-tags-view__scroll-btn:hover {
  color: var(--color-text);
  background-color: var(--color-panel-secondary);
}

.app-tags-view__scroll-btn:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-tags-view__track {
  display: flex;
  flex: 1;
  gap: 6px;
  align-items: center;
  min-width: 0;
  height: 100%;
  overflow-x: auto;
  overflow-y: hidden;
  scrollbar-width: none;
}

.app-tags-view__track::-webkit-scrollbar {
  display: none;
}

.app-tags-view__tag {
  display: inline-flex;
  flex-shrink: 0;
  gap: 6px;
  align-items: center;
  height: 26px;
  padding: 0 8px;
  font-size: var(--font-size-xs);
  color: var(--color-muted);
  cursor: pointer;
  background-color: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition:
    color var(--transition-fast),
    background-color var(--transition-fast),
    border-color var(--transition-fast);
}

.app-tags-view__tag:hover {
  color: var(--color-text-secondary);
  background-color: var(--color-panel-secondary);
}

.app-tags-view__tag.is-active {
  color: var(--color-text);
  background-color: var(--color-panel-secondary);
  border-color: var(--color-border);
}

.app-tags-view.is-style-chrome .app-tags-view__tag {
  border-radius: var(--radius-sm) var(--radius-sm) 2px 2px;
}

.app-tags-view.is-style-chrome .app-tags-view__tag.is-active {
  border-color: var(--color-primary-border);
}

.app-tags-view__tag:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-tags-view__dot {
  width: 6px;
  height: 6px;
  background-color: var(--color-primary);
  border-radius: var(--radius-pill);
}

.app-tags-view__icon {
  flex-shrink: 0;
  color: var(--color-muted);
}

.app-tags-view__tag.is-active .app-tags-view__icon {
  color: var(--color-primary);
}

.app-tags-view__title {
  max-width: 140px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-tags-view__close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
  padding: 0;
  margin-right: -3px;
  color: var(--color-muted);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: var(--radius-pill);
  transition:
    color var(--transition-fast),
    background-color var(--transition-fast);
}

.app-tags-view__close:hover {
  color: var(--color-text);
  background-color: var(--color-panel-hover);
}

.app-tags-view__context {
  position: fixed;
  z-index: var(--z-dropdown);
  width: 160px;
  padding: 4px;
  background-color: var(--color-panel);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-md);
}

.app-tags-view__context-item {
  display: flex;
  gap: 8px;
  align-items: center;
  width: 100%;
  height: 30px;
  padding: 0 8px;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: var(--radius-xs);
  transition:
    color var(--transition-fast),
    background-color var(--transition-fast);
}

.app-tags-view__context-item:hover:not(:disabled) {
  color: var(--color-text);
  background-color: var(--color-panel-secondary);
}

.app-tags-view__context-item:disabled {
  cursor: not-allowed;
  opacity: 0.4;
}

.app-tags-view__context-divider {
  height: 1px;
  margin: 4px 6px;
  background-color: var(--color-border-subtle);
}
</style>
