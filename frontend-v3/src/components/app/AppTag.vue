<script setup lang="ts">
import { computed } from 'vue'

defineOptions({ name: 'AppTag' })

type TagVariant = 'neutral' | 'primary' | 'success' | 'warning' | 'danger' | 'info'

const props = withDefaults(
  defineProps<{
    variant?: TagVariant
    size?: 'sm' | 'md'
    dot?: boolean
    rounded?: 'sm' | 'pill'
  }>(),
  {
    variant: 'neutral',
    size: 'md',
    dot: false,
    rounded: 'pill',
  }
)

const classes = computed(() => [
  'app-tag',
  `app-tag--${props.variant}`,
  `app-tag--size-${props.size}`,
  `app-tag--round-${props.rounded}`,
])
</script>

<template>
  <span :class="classes">
    <span v-if="props.dot" class="app-tag__dot" aria-hidden="true" />
    <slot />
  </span>
</template>

<style scoped lang="scss">
.app-tag {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  max-width: 100%;
  height: 24px;
  padding: 0 10px;
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-medium);
  line-height: 1;
  white-space: nowrap;
  border: 1px solid transparent;
  border-radius: var(--radius-pill);
}

.app-tag--size-sm {
  height: 20px;
  padding: 0 8px;
  font-size: 11px;
}

.app-tag--round-sm {
  border-radius: var(--radius-xs);
}

.app-tag--round-pill {
  border-radius: var(--radius-pill);
}

.app-tag--neutral {
  color: var(--color-text-secondary);
  background-color: var(--color-panel-secondary);
  border-color: var(--color-border);
}

.app-tag--primary {
  color: var(--color-primary);
  background-color: var(--color-primary-soft);
  border-color: var(--color-primary-border);
}

.app-tag--success {
  color: var(--color-success);
  background-color: var(--color-success-soft);
  border-color: var(--color-success-border);
}

.app-tag--warning {
  color: var(--color-warning);
  background-color: var(--color-warning-soft);
  border-color: var(--color-warning-border);
}

.app-tag--danger {
  color: var(--color-danger);
  background-color: var(--color-danger-soft);
  border-color: var(--color-danger-border);
}

.app-tag--info {
  color: var(--color-info);
  background-color: var(--color-info-soft);
  border-color: var(--color-info-border);
}

.app-tag__dot {
  width: 6px;
  height: 6px;
  background-color: currentcolor;
  border-radius: 50%;
}
</style>
