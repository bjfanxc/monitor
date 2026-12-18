<script setup lang="ts">
import { onBeforeUnmount, watch } from 'vue'
import {
  Check,
  Moon,
  PanelLeftClose,
  RotateCcw,
  Settings2,
  Sun,
  X,
} from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import { useAppStore } from '@/stores/app'
import { useSettingsStore } from '@/stores/settings'
import { useThemeStore, type ThemeMode } from '@/stores/theme'
import cache from '@/utils/cache'

defineOptions({ name: 'AppSettings' })

type BooleanSettingKey =
  | 'tagsView'
  | 'tagsViewPersist'
  | 'tagsIcon'
  | 'fixedHeader'
  | 'sidebarLogo'
  | 'footerVisible'

const props = defineProps<{
  modelValue: boolean
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const appStore = useAppStore()
const settingsStore = useSettingsStore()
const themeStore = useThemeStore()

let previousOverflow = ''

function close(): void {
  emit('update:modelValue', false)
}

function handleKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && props.modelValue) {
    event.preventDefault()
    close()
  }
}

function lockBody(): void {
  previousOverflow = document.body.style.overflow
  document.body.style.overflow = 'hidden'
  window.addEventListener('keydown', handleKeydown)
}

function unlockBody(): void {
  document.body.style.overflow = previousOverflow
  window.removeEventListener('keydown', handleKeydown)
}

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      lockBody()
    } else {
      unlockBody()
    }
  },
  { immediate: true }
)

function setThemeMode(mode: ThemeMode): void {
  themeStore.setMode(mode)
}

function setSidebarCollapsed(collapsed: boolean): void {
  if (collapsed !== appStore.sidebarCollapsed) {
    appStore.toggleSideBar()
  }
}

function setFlag(key: BooleanSettingKey, value: boolean): void {
  settingsStore.changeSetting({ key, value })
  if (key === 'tagsViewPersist' && !value) {
    cache.local.remove('tags-view-visited')
  }
}

function setTagsViewStyle(style: 'card' | 'chrome'): void {
  settingsStore.changeSetting({ key: 'tagsViewStyle', value: style })
}

function handleReset(): void {
  settingsStore.resetSettings()
  themeStore.setMode('dark')
  cache.local.remove('tags-view-visited')
  if (appStore.sidebarCollapsed) {
    appStore.toggleSideBar()
  }
}

onBeforeUnmount(() => {
  if (props.modelValue) {
    unlockBody()
  }
})
</script>

<template>
  <Teleport to="body">
    <Transition name="app-settings">
      <div
        v-if="modelValue"
        class="app-settings"
        role="dialog"
        aria-modal="true"
        aria-label="全局设置"
      >
        <div class="app-settings__overlay" @click="close" />

        <aside class="app-settings__panel">
          <header class="app-settings__header">
            <div class="app-settings__heading">
              <span class="app-settings__heading-icon" aria-hidden="true">
                <Settings2 :size="16" />
              </span>
              <div>
                <h2 class="app-settings__title">全局设置</h2>
                <p class="app-settings__subtitle">主题与界面偏好将保存在本地</p>
              </div>
            </div>
            <button
              type="button"
              class="app-settings__close"
              aria-label="关闭设置面板"
              @click="close"
            >
              <X :size="16" />
            </button>
          </header>

          <div class="app-settings__body">
            <section class="app-settings__section">
              <h3 class="app-settings__section-title">主题外观</h3>
              <div class="app-settings__segmented" role="group" aria-label="主题模式">
                <button
                  type="button"
                  class="app-settings__segment"
                  :class="{ 'is-active': themeStore.isDark }"
                  :aria-pressed="themeStore.isDark"
                  @click="setThemeMode('dark')"
                >
                  <Moon :size="14" />
                  <span>深色</span>
                  <Check v-if="themeStore.isDark" :size="13" class="app-settings__segment-check" />
                </button>
                <button
                  type="button"
                  class="app-settings__segment"
                  :class="{ 'is-active': !themeStore.isDark }"
                  :aria-pressed="!themeStore.isDark"
                  @click="setThemeMode('light')"
                >
                  <Sun :size="14" />
                  <span>浅色</span>
                  <Check v-if="!themeStore.isDark" :size="13" class="app-settings__segment-check" />
                </button>
              </div>
            </section>

            <section class="app-settings__section">
              <h3 class="app-settings__section-title">界面布局</h3>
              <div class="app-settings__rows">
                <div class="app-settings__row">
                  <div class="app-settings__row-label">
                    <span class="app-settings__row-title">折叠侧边栏</span>
                    <span class="app-settings__row-desc">收起导航仅保留图标</span>
                  </div>
                  <button
                    type="button"
                    class="app-settings__switch"
                    :class="{ 'is-on': appStore.sidebarCollapsed }"
                    role="switch"
                    :aria-checked="appStore.sidebarCollapsed"
                    aria-label="折叠侧边栏"
                    @click="setSidebarCollapsed(!appStore.sidebarCollapsed)"
                  >
                    <span class="app-settings__switch-thumb" />
                  </button>
                </div>

                <div class="app-settings__row">
                  <div class="app-settings__row-label">
                    <span class="app-settings__row-title">固定顶部栏</span>
                    <span class="app-settings__row-desc">滚动时保持顶部工具栏可见</span>
                  </div>
                  <button
                    type="button"
                    class="app-settings__switch"
                    :class="{ 'is-on': settingsStore.fixedHeader }"
                    role="switch"
                    :aria-checked="settingsStore.fixedHeader"
                    aria-label="固定顶部栏"
                    @click="setFlag('fixedHeader', !settingsStore.fixedHeader)"
                  >
                    <span class="app-settings__switch-thumb" />
                  </button>
                </div>

                <div class="app-settings__row">
                  <div class="app-settings__row-label">
                    <span class="app-settings__row-title">显示品牌 Logo</span>
                    <span class="app-settings__row-desc">在侧边栏顶部展示系统标识</span>
                  </div>
                  <button
                    type="button"
                    class="app-settings__switch"
                    :class="{ 'is-on': settingsStore.sidebarLogo }"
                    role="switch"
                    :aria-checked="settingsStore.sidebarLogo"
                    aria-label="显示品牌 Logo"
                    @click="setFlag('sidebarLogo', !settingsStore.sidebarLogo)"
                  >
                    <span class="app-settings__switch-thumb" />
                  </button>
                </div>

                <div class="app-settings__row">
                  <div class="app-settings__row-label">
                    <span class="app-settings__row-title">显示页脚</span>
                    <span class="app-settings__row-desc">在主内容底部展示版权信息</span>
                  </div>
                  <button
                    type="button"
                    class="app-settings__switch"
                    :class="{ 'is-on': settingsStore.footerVisible }"
                    role="switch"
                    :aria-checked="settingsStore.footerVisible"
                    aria-label="显示页脚"
                    @click="setFlag('footerVisible', !settingsStore.footerVisible)"
                  >
                    <span class="app-settings__switch-thumb" />
                  </button>
                </div>
              </div>
            </section>

            <section class="app-settings__section">
              <h3 class="app-settings__section-title">
                <span class="app-settings__section-title-inline">
                  <PanelLeftClose :size="14" />
                  多标签页
                </span>
              </h3>
              <div class="app-settings__rows">
                <div class="app-settings__row">
                  <div class="app-settings__row-label">
                    <span class="app-settings__row-title">启用多标签页</span>
                    <span class="app-settings__row-desc">在顶部展示已访问页面标签</span>
                  </div>
                  <button
                    type="button"
                    class="app-settings__switch"
                    :class="{ 'is-on': settingsStore.tagsView }"
                    role="switch"
                    :aria-checked="settingsStore.tagsView"
                    aria-label="启用多标签页"
                    @click="setFlag('tagsView', !settingsStore.tagsView)"
                  >
                    <span class="app-settings__switch-thumb" />
                  </button>
                </div>

                <div class="app-settings__row" :class="{ 'is-disabled': !settingsStore.tagsView }">
                  <div class="app-settings__row-label">
                    <span class="app-settings__row-title">持久化标签页</span>
                    <span class="app-settings__row-desc">刷新浏览器后恢复已打开标签</span>
                  </div>
                  <button
                    type="button"
                    class="app-settings__switch"
                    :class="{ 'is-on': settingsStore.tagsViewPersist }"
                    role="switch"
                    :aria-checked="settingsStore.tagsViewPersist"
                    :disabled="!settingsStore.tagsView"
                    aria-label="持久化标签页"
                    @click="setFlag('tagsViewPersist', !settingsStore.tagsViewPersist)"
                  >
                    <span class="app-settings__switch-thumb" />
                  </button>
                </div>

                <div class="app-settings__row" :class="{ 'is-disabled': !settingsStore.tagsView }">
                  <div class="app-settings__row-label">
                    <span class="app-settings__row-title">显示标签图标</span>
                    <span class="app-settings__row-desc">在标签文字前展示菜单图标</span>
                  </div>
                  <button
                    type="button"
                    class="app-settings__switch"
                    :class="{ 'is-on': settingsStore.tagsIcon }"
                    role="switch"
                    :aria-checked="settingsStore.tagsIcon"
                    :disabled="!settingsStore.tagsView"
                    aria-label="显示标签图标"
                    @click="setFlag('tagsIcon', !settingsStore.tagsIcon)"
                  >
                    <span class="app-settings__switch-thumb" />
                  </button>
                </div>

                <div class="app-settings__row app-settings__row--stack">
                  <div class="app-settings__row-label">
                    <span class="app-settings__row-title">标签页样式</span>
                    <span class="app-settings__row-desc">切换标签的边框与圆角风格</span>
                  </div>
                  <div
                    class="app-settings__segmented app-settings__segmented--sm"
                    :class="{ 'is-disabled': !settingsStore.tagsView }"
                    role="group"
                    aria-label="标签页样式"
                  >
                    <button
                      type="button"
                      class="app-settings__segment"
                      :class="{ 'is-active': settingsStore.tagsViewStyle === 'card' }"
                      :aria-pressed="settingsStore.tagsViewStyle === 'card'"
                      :disabled="!settingsStore.tagsView"
                      @click="setTagsViewStyle('card')"
                    >
                      卡片
                    </button>
                    <button
                      type="button"
                      class="app-settings__segment"
                      :class="{ 'is-active': settingsStore.tagsViewStyle === 'chrome' }"
                      :aria-pressed="settingsStore.tagsViewStyle === 'chrome'"
                      :disabled="!settingsStore.tagsView"
                      @click="setTagsViewStyle('chrome')"
                    >
                      浏览器
                    </button>
                  </div>
                </div>
              </div>
            </section>
          </div>

          <footer class="app-settings__footer">
            <AppButton variant="secondary" block @click="handleReset">
              <RotateCcw :size="14" />
              恢复默认设置
            </AppButton>
          </footer>
        </aside>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped lang="scss">
.app-settings {
  position: fixed;
  inset: 0;
  z-index: var(--z-dialog);
}

.app-settings__overlay {
  position: absolute;
  inset: 0;
  background-color: var(--color-overlay);
}

.app-settings__panel {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  display: flex;
  flex-direction: column;
  width: min(340px, calc(100vw - 24px));
  background-color: var(--color-panel);
  border-left: 1px solid var(--color-border);
  box-shadow: var(--shadow-lg);
}

.app-settings__header {
  display: flex;
  flex-shrink: 0;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  padding: 16px;
  border-bottom: 1px solid var(--color-border);
}

.app-settings__heading {
  display: flex;
  gap: 10px;
  align-items: center;
  min-width: 0;
}

.app-settings__heading-icon {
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

.app-settings__title {
  margin: 0;
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text);
}

.app-settings__subtitle {
  margin: 2px 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

.app-settings__close {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  color: var(--color-muted);
  cursor: pointer;
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition:
    color var(--transition-fast),
    background-color var(--transition-fast),
    border-color var(--transition-fast);
}

.app-settings__close:hover {
  color: var(--color-text);
  background-color: var(--color-panel-secondary);
  border-color: var(--color-border);
}

.app-settings__close:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-settings__body {
  flex: 1;
  min-height: 0;
  padding: 16px;
  overflow-y: auto;
}

.app-settings__section + .app-settings__section {
  padding-top: 16px;
  margin-top: 16px;
  border-top: 1px solid var(--color-border-subtle);
}

.app-settings__section-title {
  margin: 0 0 10px;
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-semibold);
  color: var(--color-muted);
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.app-settings__section-title-inline {
  display: inline-flex;
  gap: 6px;
  align-items: center;
}

.app-settings__segmented {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px;
  padding: 3px;
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
}

.app-settings__segmented--sm {
  width: 100%;
}

.app-settings__segmented.is-disabled {
  opacity: 0.5;
}

.app-settings__segment {
  position: relative;
  display: inline-flex;
  gap: 6px;
  align-items: center;
  justify-content: center;
  height: 32px;
  padding: 0 10px;
  font-size: var(--font-size-sm);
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

.app-settings__segment:hover:not(:disabled) {
  color: var(--color-text);
}

.app-settings__segment.is-active {
  color: var(--color-text);
  background-color: var(--color-panel);
  border-color: var(--color-border);
}

.app-settings__segment:disabled {
  cursor: not-allowed;
}

.app-settings__segment:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-settings__segment-check {
  color: var(--color-primary);
}

.app-settings__rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.app-settings__row {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-md);
}

.app-settings__row--stack {
  flex-direction: column;
  align-items: stretch;
}

.app-settings__row.is-disabled {
  opacity: 0.55;
}

.app-settings__row-label {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.app-settings__row-title {
  font-size: var(--font-size-sm);
  color: var(--color-text);
}

.app-settings__row-desc {
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

.app-settings__switch {
  position: relative;
  flex-shrink: 0;
  width: 36px;
  height: 20px;
  padding: 0;
  cursor: pointer;
  background-color: var(--color-border);
  border: none;
  border-radius: var(--radius-pill);
  transition: background-color var(--transition-fast);
}

.app-settings__switch.is-on {
  background-color: var(--color-primary);
}

.app-settings__switch:disabled {
  cursor: not-allowed;
}

.app-settings__switch:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-settings__switch-thumb {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 16px;
  height: 16px;
  background-color: var(--color-panel);
  border-radius: var(--radius-pill);
  transition: transform var(--transition-fast);
}

.app-settings__switch.is-on .app-settings__switch-thumb {
  transform: translateX(16px);
}

.app-settings__footer {
  flex-shrink: 0;
  padding: 12px 16px;
  border-top: 1px solid var(--color-border);
}

.app-settings-enter-active,
.app-settings-leave-active {
  transition: opacity var(--transition-base);
}

.app-settings-enter-active .app-settings__panel,
.app-settings-leave-active .app-settings__panel {
  transition: transform var(--transition-base);
}

.app-settings-enter-from,
.app-settings-leave-to {
  opacity: 0;
}

.app-settings-enter-from .app-settings__panel,
.app-settings-leave-to .app-settings__panel {
  transform: translateX(100%);
}
</style>
