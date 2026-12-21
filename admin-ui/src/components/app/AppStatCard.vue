<script setup lang="ts">
import { computed, type Component } from 'vue'
import { ArrowDownRight, ArrowUpRight, Minus } from 'lucide-vue-next'
import AppCard from './AppCard.vue'

defineOptions({ name: 'AppStatCard' })

type Accent = 'primary' | 'success' | 'info' | 'warning' | 'danger'
type Trend = 'up' | 'down' | 'flat'

const props = withDefaults(
  defineProps<{
    label: string
    value: string | number
    suffix?: string
    hint?: string
    delta?: string
    trend?: Trend
    icon?: Component
    accent?: Accent
  }>(),
  {
    suffix: '',
    hint: '',
    delta: '',
    trend: 'flat',
    icon: undefined,
    accent: 'primary',
  }
)

const trendIcon = computed(() => {
  if (props.trend === 'up') {
    return ArrowUpRight
  }
  if (props.trend === 'down') {
    return ArrowDownRight
  }
  return Minus
})
</script>

<template>
  <AppCard class="app-stat" :class="`app-stat--${props.accent}`" padding="sm" hoverable>
    <div class="app-stat__top">
      <span class="app-stat__label">{{ props.label }}</span>
      <span v-if="props.icon" class="app-stat__icon" aria-hidden="true">
        <component :is="props.icon" :size="18" />
      </span>
    </div>
    <div class="app-stat__value-row">
      <span class="app-stat__value">{{ props.value }}</span>
      <span v-if="props.suffix" class="app-stat__suffix">{{ props.suffix }}</span>
    </div>
    <div v-if="props.delta || props.hint" class="app-stat__meta">
      <span
        v-if="props.delta"
        class="app-stat__delta"
        :class="`app-stat__delta--${props.trend}`"
      >
        <component :is="trendIcon" :size="14" />
        {{ props.delta }}
      </span>
      <span v-if="props.hint" class="app-stat__hint">{{ props.hint }}</span>
    </div>
  </AppCard>
</template>

<style scoped lang="scss">
.app-stat {
  --stat-accent: var(--color-primary);
  --stat-accent-soft: var(--color-primary-soft);
  position: relative;
  overflow: hidden;
  background-image: radial-gradient(
    120% 90% at 100% 0%,
    var(--stat-accent-soft),
    transparent 62%
  );
}

.app-stat::after {
  position: absolute;
  top: 0;
  right: 0;
  left: 0;
  height: 2px;
  content: '';
  background-image: linear-gradient(90deg, var(--stat-accent), transparent 72%);
  opacity: 0.8;
}

.app-stat--success {
  --stat-accent: var(--color-success);
  --stat-accent-soft: var(--color-success-soft);
}

.app-stat--info {
  --stat-accent: var(--color-info);
  --stat-accent-soft: var(--color-info-soft);
}

.app-stat--warning {
  --stat-accent: var(--color-warning);
  --stat-accent-soft: var(--color-warning-soft);
}

.app-stat--danger {
  --stat-accent: var(--color-danger);
  --stat-accent-soft: var(--color-danger-soft);
}

.app-stat__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.app-stat__label {
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-medium);
  color: var(--color-muted);
}

.app-stat__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  color: var(--stat-accent);
  background-color: var(--stat-accent-soft);
  border-radius: var(--radius-sm);
}

.app-stat__value-row {
  display: flex;
  gap: 6px;
  align-items: baseline;
  margin-top: 10px;
}

.app-stat__value {
  font-size: var(--font-size-3xl);
  font-weight: var(--font-weight-semibold);
  line-height: 1.1;
  color: var(--color-text);
  font-variant-numeric: tabular-nums;
}

.app-stat__suffix {
  font-size: var(--font-size-sm);
  color: var(--color-muted);
}

.app-stat__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-top: 10px;
  font-size: var(--font-size-xs);
}

.app-stat__delta {
  display: inline-flex;
  gap: 2px;
  align-items: center;
  font-weight: var(--font-weight-medium);
}

.app-stat__delta--up {
  color: var(--color-success);
}

.app-stat__delta--down {
  color: var(--color-danger);
}

.app-stat__delta--flat {
  color: var(--color-muted);
}

.app-stat__hint {
  color: var(--color-muted);
}
</style>
