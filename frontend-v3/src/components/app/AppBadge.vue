<script setup lang="ts">
import { computed } from 'vue'

defineOptions({ name: 'AppBadge' })

type BadgeVariant = 'primary' | 'success' | 'warning' | 'danger' | 'info' | 'neutral'

const props = withDefaults(
  defineProps<{
    count?: number | string
    max?: number
    dot?: boolean
    variant?: BadgeVariant
    standalone?: boolean
  }>(),
  {
    count: undefined,
    max: 99,
    dot: false,
    variant: 'primary',
    standalone: false,
  }
)

const hasContent = computed(() => props.dot || (props.count !== undefined && props.count !== ''))
const isStandalone = computed(() => props.standalone)
const displayCount = computed(() => {
  if (props.count === undefined || props.count === '') {
    return ''
  }
  const numeric = Number(props.count)
  if (Number.isNaN(numeric)) {
    return String(props.count)
  }
  return numeric > props.max ? `${props.max}+` : String(numeric)
})
</script>

<template>
  <span
    class="app-badge"
    :class="{ 'app-badge--standalone': isStandalone, 'app-badge--dot': props.dot }"
  >
    <slot />
    <span v-if="hasContent" class="app-badge__bubble" :class="`app-badge__bubble--${props.variant}`">
      <template v-if="props.dot">
        <span class="ds-sr-only">状态</span>
      </template>
      <template v-else>{{ displayCount }}</template>
    </span>
  </span>
</template>

<style scoped lang="scss">
.app-badge {
  position: relative;
  display: inline-flex;
  align-items: center;
  vertical-align: middle;
}

.app-badge__bubble {
  position: absolute;
  top: -6px;
  right: -8px;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  font-size: 11px;
  font-weight: var(--font-weight-semibold);
  line-height: 1;
  color: var(--color-on-primary);
  border-radius: var(--radius-pill);
  box-shadow: 0 0 0 2px var(--color-panel);
}

.app-badge--standalone .app-badge__bubble {
  position: static;
  box-shadow: none;
}

.app-badge--dot .app-badge__bubble {
  top: -2px;
  right: -2px;
  min-width: 8px;
  width: 8px;
  height: 8px;
  padding: 0;
}

.app-badge__bubble--primary {
  background-color: var(--color-primary);
  color: var(--color-on-primary);
}

.app-badge__bubble--success {
  background-color: var(--color-success);
  color: var(--color-on-success);
}

.app-badge__bubble--warning {
  background-color: var(--color-warning);
  color: var(--color-on-warning);
}

.app-badge__bubble--danger {
  background-color: var(--color-danger);
  color: var(--color-on-danger);
}

.app-badge__bubble--info {
  background-color: var(--color-info);
  color: var(--color-on-info);
}

.app-badge__bubble--neutral {
  background-color: var(--color-border-strong);
  color: var(--color-text);
}
</style>
