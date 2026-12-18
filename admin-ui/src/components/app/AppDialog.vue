<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { X } from 'lucide-vue-next'

defineOptions({ name: 'AppDialog' })

type DialogSize = 'sm' | 'md' | 'lg' | 'full'

const props = withDefaults(
  defineProps<{
    modelValue: boolean
    title?: string
    description?: string
    size?: DialogSize
    width?: string
    closeOnClickModal?: boolean
    closeOnEsc?: boolean
    showClose?: boolean
  }>(),
  {
    title: '',
    description: '',
    size: 'md',
    width: '',
    closeOnClickModal: true,
    closeOnEsc: true,
    showClose: true,
  }
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'close'): void
  (e: 'opened'): void
  (e: 'closed'): void
}>()

const panelRef = ref<HTMLElement | null>(null)
let previousOverflow = ''

const panelStyle = computed(() => {
  if (props.width) {
    return { width: props.width }
  }
  switch (props.size) {
    case 'sm':
      return { width: '420px' }
    case 'lg':
      return { width: '780px' }
    case 'full':
      return { width: 'min(1200px, calc(100vw - 32px))' }
    default:
      return { width: '560px' }
  }
})

function close(): void {
  emit('update:modelValue', false)
  emit('close')
}

function handleOverlayClick(): void {
  if (props.closeOnClickModal) {
    close()
  }
}

function handleKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && props.closeOnEsc && props.modelValue) {
    event.preventDefault()
    close()
  }
}

function lockBodyScroll(): void {
  previousOverflow = document.body.style.overflow
  document.body.style.overflow = 'hidden'
  window.addEventListener('keydown', handleKeydown)
}

function unlockBodyScroll(): void {
  document.body.style.overflow = previousOverflow
  window.removeEventListener('keydown', handleKeydown)
}

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      lockBodyScroll()
      void nextTick(() => {
        panelRef.value?.focus()
        emit('opened')
      })
    } else {
      unlockBodyScroll()
      emit('closed')
    }
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  unlockBodyScroll()
})
</script>

<template>
  <Teleport to="body">
    <Transition name="app-dialog">
      <div
        v-if="props.modelValue"
        class="app-dialog__overlay"
        role="presentation"
        @mousedown.self="handleOverlayClick"
      >
        <div
          ref="panelRef"
          class="app-dialog__panel"
          :class="`app-dialog__panel--${props.size}`"
          :style="panelStyle"
          role="dialog"
          aria-modal="true"
          :aria-label="props.title || '对话框'"
          tabindex="-1"
        >
          <header v-if="props.title || props.description || $slots.header || props.showClose" class="app-dialog__header">
            <slot name="header">
              <div class="app-dialog__heading">
                <h2 v-if="props.title" class="app-dialog__title">{{ props.title }}</h2>
                <p v-if="props.description" class="app-dialog__description">
                  {{ props.description }}
                </p>
              </div>
            </slot>
            <button
              v-if="props.showClose"
              type="button"
              class="app-dialog__close"
              aria-label="关闭对话框"
              @click="close"
            >
              <X :size="18" />
            </button>
          </header>

          <div class="app-dialog__body">
            <slot />
          </div>

          <footer v-if="$slots.footer" class="app-dialog__footer">
            <slot name="footer" />
          </footer>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped lang="scss">
.app-dialog__overlay {
  position: fixed;
  inset: 0;
  z-index: var(--z-dialog);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  background-color: var(--color-overlay);
}

.app-dialog__panel {
  display: flex;
  flex-direction: column;
  max-width: calc(100vw - 32px);
  max-height: calc(100vh - 32px);
  overflow: hidden;
  color: var(--color-text);
  background-color: var(--color-panel);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  outline: none;
  box-shadow: var(--shadow-lg);
}

.app-dialog__panel--full {
  height: min(86vh, 900px);
}

.app-dialog__header {
  display: flex;
  gap: 12px;
  align-items: flex-start;
  justify-content: space-between;
  padding: 20px 20px 14px;
  border-bottom: 1px solid var(--color-border-subtle);
}

.app-dialog__heading {
  min-width: 0;
}

.app-dialog__title {
  margin: 0;
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
  line-height: 1.4;
  color: var(--color-text);
}

.app-dialog__description {
  margin: 4px 0 0;
  font-size: var(--font-size-xs);
  line-height: 1.5;
  color: var(--color-muted);
}

.app-dialog__close {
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
  border: none;
  border-radius: var(--radius-sm);
  transition: color var(--transition-fast), background-color var(--transition-fast);
}

.app-dialog__close:hover {
  color: var(--color-text);
  background-color: var(--color-panel-secondary);
}

.app-dialog__close:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-dialog__body {
  flex: 1;
  min-height: 0;
  padding: 18px 20px;
  overflow-y: auto;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.app-dialog__footer {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: flex-end;
  padding: 14px 20px 20px;
  border-top: 1px solid var(--color-border-subtle);
}

.app-dialog-enter-active,
.app-dialog-leave-active {
  transition: opacity var(--transition-base);
}

.app-dialog-enter-active .app-dialog__panel,
.app-dialog-leave-active .app-dialog__panel {
  transition:
    transform var(--transition-base),
    opacity var(--transition-base);
}

.app-dialog-enter-from,
.app-dialog-leave-to {
  opacity: 0;
}

.app-dialog-enter-from .app-dialog__panel,
.app-dialog-leave-to .app-dialog__panel {
  opacity: 0;
  transform: translateY(8px) scale(0.98);
}

@media (max-width: 640px) {
  .app-dialog__overlay {
    align-items: flex-end;
    padding: 12px;
  }

  .app-dialog__panel {
    width: 100% !important;
    max-width: 100%;
    max-height: calc(100vh - 24px);
    border-radius: var(--radius-xl);
  }

  .app-dialog__header {
    padding: 16px 16px 12px;
  }

  .app-dialog__body {
    padding: 14px 16px;
  }

  .app-dialog__footer {
    padding: 12px 16px 16px;
  }
}
</style>
