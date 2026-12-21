<script setup lang="ts">
import { computed } from 'vue'
import { LoaderCircle } from 'lucide-vue-next'

defineOptions({ name: 'AppButton' })

type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'outline' | 'success' | 'danger'
type ButtonSize = 'sm' | 'md' | 'lg'

const props = withDefaults(
  defineProps<{
    variant?: ButtonVariant
    size?: ButtonSize
    type?: 'button' | 'submit' | 'reset'
    loading?: boolean
    disabled?: boolean
    block?: boolean
    iconOnly?: boolean
  }>(),
  {
    variant: 'primary',
    size: 'md',
    type: 'button',
    loading: false,
    disabled: false,
    block: false,
    iconOnly: false,
  }
)

const emit = defineEmits<{
  (e: 'click', event: MouseEvent): void
}>()

const isDisabled = computed(() => props.disabled || props.loading)

const classes = computed(() => [
  'app-button',
  `app-button--${props.variant}`,
  `app-button--${props.size}`,
  {
    'is-block': props.block,
    'is-icon-only': props.iconOnly,
    'is-loading': props.loading,
  },
])

const iconSize = computed(() => (props.size === 'sm' ? 14 : props.size === 'lg' ? 18 : 16))

function handleClick(event: MouseEvent): void {
  if (isDisabled.value) {
    event.preventDefault()
    return
  }
  emit('click', event)
}
</script>

<template>
  <button
    :type="props.type"
    :class="classes"
    :disabled="isDisabled"
    :aria-busy="props.loading || undefined"
    @click="handleClick"
  >
    <LoaderCircle v-if="props.loading" class="app-button__spinner" :size="iconSize" />
    <span v-else-if="$slots.icon" class="app-button__icon">
      <slot name="icon" />
    </span>
    <span v-if="$slots.default || !props.iconOnly" class="app-button__label">
      <slot />
    </span>
  </button>
</template>

<style scoped lang="scss">
.app-button {
  display: inline-flex;
  gap: 8px;
  align-items: center;
  justify-content: center;
  height: 36px;
  padding: 0 14px;
  font-family: inherit;
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-medium);
  line-height: 1;
  white-space: nowrap;
  cursor: pointer;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  transition:
    background-color var(--transition-fast),
    border-color var(--transition-fast),
    color var(--transition-fast),
    box-shadow var(--transition-fast),
    transform var(--transition-fast);
}

.app-button:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-button:active:not(:disabled) {
  transform: translateY(1px);
}

.app-button:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.app-button.is-block {
  width: 100%;
}

.app-button.is-icon-only {
  width: 36px;
  padding: 0;
}

.app-button--sm {
  height: 30px;
  padding: 0 10px;
  font-size: var(--font-size-xs);
  border-radius: var(--radius-sm);
}

.app-button--sm.is-icon-only {
  width: 30px;
}

.app-button--lg {
  height: 42px;
  padding: 0 18px;
  font-size: var(--font-size-base);
}

.app-button--lg.is-icon-only {
  width: 42px;
}

.app-button--primary {
  color: var(--color-on-primary);
  background-color: var(--color-primary);
  border-color: var(--color-primary);
}

.app-button--primary:hover:not(:disabled) {
  background-color: var(--color-primary-hover);
  border-color: var(--color-primary-hover);
}

.app-button--primary:active:not(:disabled) {
  background-color: var(--color-primary-active);
  border-color: var(--color-primary-active);
}

.app-button--secondary {
  color: var(--color-text);
  background-color: var(--color-panel-secondary);
  border-color: var(--color-border);
}

.app-button--secondary:hover:not(:disabled) {
  background-color: var(--color-panel-hover);
  border-color: var(--color-border-strong);
}

.app-button--ghost {
  color: var(--color-text-secondary);
  background-color: transparent;
  border-color: var(--color-border);
}

.app-button--ghost:hover:not(:disabled) {
  color: var(--color-text);
  background-color: var(--color-panel-secondary);
  border-color: var(--color-border-strong);
}

.app-button--outline {
  color: var(--color-text);
  background-color: transparent;
  border-color: var(--color-border-strong);
}

.app-button--outline:hover:not(:disabled) {
  color: var(--color-primary);
  background-color: var(--color-primary-soft);
  border-color: var(--color-primary-border);
}

.app-button--success {
  color: var(--color-on-success);
  background-color: var(--color-success);
  border-color: var(--color-success);
}

.app-button--success:hover:not(:disabled) {
  filter: brightness(1.06);
}

.app-button--danger {
  color: var(--color-on-danger);
  background-color: var(--color-danger);
  border-color: var(--color-danger);
}

.app-button--danger:hover:not(:disabled) {
  filter: brightness(1.06);
}

.app-button__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.app-button__label {
  display: inline-flex;
  align-items: center;
}

.app-button__spinner {
  flex-shrink: 0;
  animation: app-button-spin 0.8s linear infinite;
}

@keyframes app-button-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
