<script setup lang="ts">
import { computed } from 'vue'

defineOptions({ name: 'AppCard' })

const props = withDefaults(
  defineProps<{
    title?: string
    description?: string
    padding?: 'none' | 'sm' | 'md' | 'lg'
    surface?: 'panel' | 'secondary'
    hoverable?: boolean
    bordered?: boolean
  }>(),
  {
    title: '',
    description: '',
    padding: 'md',
    surface: 'panel',
    hoverable: false,
    bordered: true,
  }
)

const classes = computed(() => [
  'app-card',
  `app-card--${props.padding}`,
  `app-card--${props.surface}`,
  {
    'is-hoverable': props.hoverable,
    'is-borderless': !props.bordered,
  },
])
</script>

<template>
  <section :class="classes">
    <header
      v-if="props.title || props.description || $slots.header || $slots.extra"
      class="app-card__header"
    >
      <slot name="header">
        <div class="app-card__heading">
          <h3 v-if="props.title" class="app-card__title">{{ props.title }}</h3>
          <p v-if="props.description" class="app-card__description">{{ props.description }}</p>
        </div>
      </slot>
      <div v-if="$slots.extra" class="app-card__extra">
        <slot name="extra" />
      </div>
    </header>
    <div class="app-card__body">
      <slot />
    </div>
    <footer v-if="$slots.footer" class="app-card__footer">
      <slot name="footer" />
    </footer>
  </section>
</template>

<style scoped lang="scss">
.app-card {
  --card-pad: var(--spacing-card);
  --card-gap: 14px;
  display: flex;
  flex-direction: column;
  min-width: 0;
  color: var(--color-text);
  background-color: var(--color-panel);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  transition:
    background-color var(--transition-base),
    border-color var(--transition-fast);
}

.app-card--none {
  --card-pad: 0px;
  --card-gap: 12px;
}

.app-card--sm {
  --card-pad: var(--spacing-card-sm);
}

.app-card--lg {
  --card-pad: var(--space-6);
}

.app-card--secondary {
  background-color: var(--color-panel-secondary);
}

.app-card.is-borderless {
  border-color: transparent;
}

.app-card.is-hoverable:hover {
  background-color: var(--color-panel-hover);
  border-color: var(--color-border-strong);
}

.app-card__header {
  display: flex;
  gap: 12px;
  align-items: flex-start;
  justify-content: space-between;
  min-width: 0;
  padding: var(--card-pad) var(--card-pad) 0;
}

.app-card__heading {
  min-width: 0;
}

.app-card__title {
  margin: 0;
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  line-height: var(--line-height-tight);
  color: var(--color-text);
}

.app-card__description {
  margin: 4px 0 0;
  font-size: var(--font-size-xs);
  line-height: 1.5;
  color: var(--color-muted);
}

.app-card__extra {
  flex-shrink: 0;
}

.app-card__body {
  flex: 1;
  min-width: 0;
  padding: var(--card-pad);
}

.app-card__header + .app-card__body {
  padding-top: var(--card-gap);
}

.app-card__footer {
  padding: 14px 0 var(--card-pad);
  margin: 0 var(--card-pad);
  border-top: 1px solid var(--color-border-subtle);
}

.app-card--none .app-card__footer {
  padding-top: 12px;
  padding-bottom: 0;
}
</style>
