<script setup lang="ts">
import { nextTick, onBeforeUnmount, ref, watch, type Component } from 'vue'
import { Check, ChevronDown } from 'lucide-vue-next'
import AppButton from './AppButton.vue'

defineOptions({ name: 'AppDropdown' })

export interface AppDropdownItem {
  key: string
  label: string
  description?: string
  icon?: Component
  danger?: boolean
  disabled?: boolean
  divider?: boolean
  active?: boolean
}

const props = withDefaults(
  defineProps<{
    items: AppDropdownItem[]
    triggerText?: string
    placement?: 'bottom-start' | 'bottom-end'
    disabled?: boolean
    closeOnSelect?: boolean
    width?: string
  }>(),
  {
    triggerText: '选项',
    placement: 'bottom-start',
    disabled: false,
    closeOnSelect: true,
    width: '220px',
  }
)

const emit = defineEmits<{
  (e: 'select', key: string, item: AppDropdownItem): void
  (e: 'open-change', open: boolean): void
}>()

const open = ref(false)
const triggerRef = ref<HTMLElement | null>(null)
const menuRef = ref<HTMLElement | null>(null)
const menuStyle = ref<Record<string, string>>({})

function updatePosition(): void {
  const trigger = triggerRef.value
  if (!trigger) {
    return
  }
  const rect = trigger.getBoundingClientRect()
  const gap = 6
  const menuEl = menuRef.value
  const actualWidth = menuEl?.offsetWidth ?? 220
  const menuHeight = menuEl?.offsetHeight ?? 0
  let top = rect.bottom + gap
  if (menuHeight && top + menuHeight > window.innerHeight - 8) {
    top = Math.max(8, rect.top - menuHeight - gap)
  }
  let left = rect.left
  if (props.placement === 'bottom-end') {
    left = rect.right - actualWidth
  }
  left = Math.max(8, Math.min(left, window.innerWidth - actualWidth - 8))

  menuStyle.value = {
    top: `${top}px`,
    left: `${left}px`,
    width: props.width,
    maxWidth: 'calc(100vw - 16px)',
  }
}

function addGlobalListeners(): void {
  window.addEventListener('resize', updatePosition)
  window.addEventListener('scroll', updatePosition, true)
  document.addEventListener('pointerdown', handleOutsidePointerDown)
}

function removeGlobalListeners(): void {
  window.removeEventListener('resize', updatePosition)
  window.removeEventListener('scroll', updatePosition, true)
  document.removeEventListener('pointerdown', handleOutsidePointerDown)
}

function openMenu(focusFirst = false): void {
  if (props.disabled || open.value) {
    return
  }
  open.value = true
  emit('open-change', true)
  addGlobalListeners()
  void nextTick(() => {
    updatePosition()
    if (focusFirst) {
      focusItem(0)
    }
  })
}

function closeMenu(restoreFocus = false): void {
  if (!open.value) {
    return
  }
  open.value = false
  emit('open-change', false)
  removeGlobalListeners()
  if (restoreFocus) {
    focusTrigger()
  }
}

function toggleMenu(): void {
  if (open.value) {
    closeMenu()
  } else {
    openMenu()
  }
}

function handleOutsidePointerDown(event: PointerEvent): void {
  const target = event.target as Node | null
  if (!target) {
    return
  }
  if (triggerRef.value?.contains(target) || menuRef.value?.contains(target)) {
    return
  }
  closeMenu()
}

function focusTrigger(): void {
  const trigger = triggerRef.value
  if (!trigger) {
    return
  }
  const focusable = trigger.querySelector<HTMLElement>(
    'button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])'
  )
  focusable?.focus()
}

function getFocusableItems(): HTMLButtonElement[] {
  return Array.from(
    menuRef.value?.querySelectorAll<HTMLButtonElement>('.app-dropdown__item:not(:disabled)') ?? []
  )
}

function focusItem(index: number): void {
  const items = getFocusableItems()
  if (items.length === 0) {
    return
  }
  const target = items[Math.max(0, Math.min(index, items.length - 1))]
  target?.focus()
}

function moveFocus(step: number): void {
  const items = getFocusableItems()
  if (items.length === 0) {
    return
  }
  const current = items.indexOf(document.activeElement as HTMLButtonElement)
  let next: number
  if (current === -1) {
    next = step > 0 ? 0 : items.length - 1
  } else {
    next = (current + step + items.length) % items.length
  }
  items[next]?.focus()
}

function handleTriggerClick(): void {
  toggleMenu()
}

function handleTriggerKeydown(event: KeyboardEvent): void {
  if (props.disabled) {
    return
  }
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    if (open.value) {
      focusItem(0)
    } else {
      openMenu(true)
    }
  } else if (event.key === 'Escape' && open.value) {
    event.preventDefault()
    closeMenu(true)
  }
}

function handleMenuKeydown(event: KeyboardEvent): void {
  switch (event.key) {
    case 'ArrowDown':
      event.preventDefault()
      moveFocus(1)
      break
    case 'ArrowUp':
      event.preventDefault()
      moveFocus(-1)
      break
    case 'Home':
      event.preventDefault()
      focusItem(0)
      break
    case 'End': {
      event.preventDefault()
      const items = getFocusableItems()
      items[items.length - 1]?.focus()
      break
    }
    case 'Escape':
      event.preventDefault()
      closeMenu(true)
      break
    case 'Tab':
      closeMenu()
      break
    default:
      break
  }
}

function handleSelect(item: AppDropdownItem): void {
  if (item.disabled || item.divider) {
    return
  }
  emit('select', item.key, item)
  if (props.closeOnSelect) {
    closeMenu(true)
  }
}

watch(
  () => props.disabled,
  (disabled) => {
    if (disabled) {
      closeMenu()
    }
  }
)

onBeforeUnmount(() => {
  removeGlobalListeners()
})
</script>

<template>
  <span
    ref="triggerRef"
    class="app-dropdown__trigger"
    :class="{ 'is-open': open, 'is-disabled': props.disabled }"
    aria-haspopup="menu"
    :aria-expanded="open"
    @click="handleTriggerClick"
    @keydown="handleTriggerKeydown"
  >
    <slot name="trigger">
      <AppButton variant="secondary" size="sm" :disabled="props.disabled">
        {{ props.triggerText }}
        <ChevronDown :size="14" />
      </AppButton>
    </slot>
  </span>

  <Teleport to="body">
    <Transition name="app-dropdown">
      <div
        v-if="open"
        ref="menuRef"
        class="app-dropdown__menu"
        role="menu"
        :style="menuStyle"
        @keydown="handleMenuKeydown"
      >
        <template v-for="(item, index) in props.items" :key="item.key || `divider-${index}`">
          <div v-if="item.divider" class="app-dropdown__divider" role="separator" />
          <button
            v-else
            type="button"
            class="app-dropdown__item"
            :class="{ 'is-danger': item.danger, 'is-active': item.active }"
            role="menuitem"
            :disabled="item.disabled"
            @click="handleSelect(item)"
          >
            <component :is="item.icon" v-if="item.icon" :size="15" class="app-dropdown__icon" />
            <span class="app-dropdown__text">
              <span class="app-dropdown__label">{{ item.label }}</span>
              <span v-if="item.description" class="app-dropdown__desc">
                {{ item.description }}
              </span>
            </span>
            <Check v-if="item.active" :size="14" class="app-dropdown__check" />
          </button>
        </template>
        <div v-if="props.items.length === 0" class="app-dropdown__empty">暂无选项</div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped lang="scss">
.app-dropdown__trigger {
  display: inline-flex;
  align-items: center;
  vertical-align: middle;
  cursor: pointer;
}

.app-dropdown__trigger.is-disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.app-dropdown__menu {
  position: fixed;
  z-index: var(--z-dropdown);
  max-height: 320px;
  padding: 6px;
  overflow-y: auto;
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-md);
}

.app-dropdown__item {
  display: flex;
  gap: 10px;
  align-items: center;
  width: 100%;
  padding: 8px 10px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: var(--radius-sm);
  transition: background-color var(--transition-fast), color var(--transition-fast);
}

.app-dropdown__item:hover:not(:disabled),
.app-dropdown__item:focus-visible {
  color: var(--color-text);
  background-color: var(--color-panel-hover);
  outline: none;
}

.app-dropdown__item:focus-visible {
  box-shadow: inset 0 0 0 1px var(--color-primary-border);
}

.app-dropdown__item.is-danger {
  color: var(--color-danger);
}

.app-dropdown__item.is-active {
  color: var(--color-primary);
}

.app-dropdown__item:disabled {
  color: var(--color-muted);
  cursor: not-allowed;
  opacity: 0.6;
}

.app-dropdown__icon {
  flex-shrink: 0;
}

.app-dropdown__text {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.app-dropdown__label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-dropdown__desc {
  overflow: hidden;
  font-size: 11px;
  color: var(--color-muted);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-dropdown__check {
  flex-shrink: 0;
  margin-left: auto;
  color: var(--color-primary);
}

.app-dropdown__divider {
  height: 1px;
  margin: 5px 6px;
  background-color: var(--color-border);
}

.app-dropdown__empty {
  padding: 12px;
  font-size: var(--font-size-xs);
  color: var(--color-muted);
  text-align: center;
}

.app-dropdown-enter-active,
.app-dropdown-leave-active {
  transition:
    opacity var(--transition-fast),
    transform var(--transition-fast);
}

.app-dropdown-enter-from,
.app-dropdown-leave-to {
  opacity: 0;
  transform: translateY(-4px) scale(0.98);
}
</style>
