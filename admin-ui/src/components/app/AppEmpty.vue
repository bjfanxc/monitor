<script setup lang="ts">
import type { Component } from 'vue'
import { Inbox } from 'lucide-vue-next'

defineOptions({ name: 'AppEmpty' })

withDefaults(
  defineProps<{
    title?: string
    description?: string
    icon?: Component
    compact?: boolean
  }>(),
  {
    title: '暂无数据',
    description: '',
    icon: undefined,
    compact: false,
  }
)
</script>

<template>
  <div class="app-empty" :class="{ 'is-compact': compact }" role="status">
    <div class="app-empty__icon" aria-hidden="true">
      <slot name="icon">
        <component :is="icon ?? Inbox" :size="compact ? 28 : 36" :stroke-width="1.5" />
      </slot>
    </div>
    <p class="app-empty__title">{{ title }}</p>
    <p v-if="description" class="app-empty__desc">{{ description }}</p>
    <div v-if="$slots.default" class="app-empty__action">
      <slot />
    </div>
  </div>
</template>

<style scoped lang="scss">
.app-empty {
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: center;
  justify-content: center;
  padding: 48px 24px;
  text-align: center;
}

.app-empty.is-compact {
  padding: 28px 16px;
}

.app-empty__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 64px;
  height: 64px;
  color: var(--color-muted);
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-xl);
}

.app-empty.is-compact .app-empty__icon {
  width: 48px;
  height: 48px;
  border-radius: var(--radius-lg);
}

.app-empty__title {
  margin: 8px 0 0;
  font-size: var(--font-size-base);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-secondary);
}

.app-empty__desc {
  max-width: 360px;
  margin: 0;
  font-size: var(--font-size-xs);
  line-height: 1.6;
  color: var(--color-muted);
}

.app-empty__action {
  margin-top: 8px;
}
</style>
