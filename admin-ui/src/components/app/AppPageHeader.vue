<script setup lang="ts">
defineOptions({ name: 'AppPageHeader' })

withDefaults(
  defineProps<{
    title: string
    description?: string
    eyebrow?: string
  }>(),
  {
    description: '',
    eyebrow: '',
  }
)
</script>

<template>
  <header class="app-page-header">
    <div class="app-page-header__main">
      <span v-if="eyebrow" class="app-page-header__eyebrow">{{ eyebrow }}</span>
      <h1 class="app-page-header__title">{{ title }}</h1>
      <p v-if="description" class="app-page-header__desc">{{ description }}</p>
    </div>
    <div v-if="$slots.extra || $slots.default" class="app-page-header__extra">
      <slot name="extra" />
      <slot />
    </div>
  </header>
</template>

<style scoped lang="scss">
.app-page-header {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  align-items: flex-end;
  justify-content: space-between;
  margin-bottom: var(--spacing-gap);
}

.app-page-header__main {
  min-width: 0;
}

.app-page-header__eyebrow {
  display: inline-block;
  margin-bottom: 6px;
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-semibold);
  color: var(--color-primary);
  text-transform: uppercase;
  letter-spacing: 0.08em;
}

.app-page-header__title {
  margin: 0;
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
  line-height: var(--line-height-tight);
  color: var(--color-text);
}

.app-page-header__desc {
  margin: 6px 0 0;
  font-size: var(--font-size-sm);
  line-height: 1.55;
  color: var(--color-muted);
}

.app-page-header__extra {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

@media (max-width: 640px) {
  .app-page-header__title {
    font-size: var(--font-size-xl);
  }
}
</style>
