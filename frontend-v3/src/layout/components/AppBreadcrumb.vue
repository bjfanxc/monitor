<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { ChevronRight } from 'lucide-vue-next'

defineOptions({ name: 'AppBreadcrumb' })

interface BreadcrumbItem {
  title: string
  path: string
  redirect?: string
}

const route = useRoute()

const breadcrumbs = computed<BreadcrumbItem[]>(() => {
  const items: BreadcrumbItem[] = route.matched
    .filter((record) => record.meta?.title && record.meta?.breadcrumb !== false)
    .map((record) => ({
      title: String(record.meta.title),
      path: record.path,
      redirect: typeof record.redirect === 'string' ? record.redirect : undefined,
    }))

  if (items.length === 0) {
    const title = route.meta?.title
    return title ? [{ title: String(title), path: route.path }] : []
  }

  const first = items[0]
  if (first.title !== '首页' && route.path !== '/dashboard') {
    items.unshift({ title: '首页', path: '/dashboard' })
  }
  return items
})

function resolveTarget(item: BreadcrumbItem): string {
  return item.redirect || item.path
}
</script>

<template>
  <nav class="app-breadcrumb" aria-label="面包屑导航">
    <ol class="app-breadcrumb__list">
      <li
        v-for="(item, index) in breadcrumbs"
        :key="`${item.path}-${index}`"
        class="app-breadcrumb__item"
      >
        <ChevronRight
          v-if="index > 0"
          class="app-breadcrumb__separator"
          :size="13"
          aria-hidden="true"
        />
        <span v-if="index === breadcrumbs.length - 1" class="app-breadcrumb__current">
          {{ item.title }}
        </span>
        <RouterLink v-else :to="resolveTarget(item)" class="app-breadcrumb__link">
          {{ item.title }}
        </RouterLink>
      </li>
    </ol>
  </nav>
</template>

<style scoped lang="scss">
.app-breadcrumb {
  min-width: 0;
}

.app-breadcrumb__list {
  display: flex;
  align-items: center;
  min-width: 0;
  padding: 0;
  margin: 0;
  overflow: hidden;
  list-style: none;
}

.app-breadcrumb__item {
  display: inline-flex;
  flex-shrink: 0;
  gap: 6px;
  align-items: center;
  font-size: var(--font-size-sm);
  white-space: nowrap;
}

.app-breadcrumb__item:last-child {
  flex-shrink: 1;
  min-width: 0;
}

.app-breadcrumb__separator {
  flex-shrink: 0;
  color: var(--color-muted);
}

.app-breadcrumb__link {
  color: var(--color-muted);
  text-decoration: none;
  transition: color var(--transition-fast);
}

.app-breadcrumb__link:hover {
  color: var(--color-text);
}

.app-breadcrumb__link:focus-visible {
  outline: none;
  border-radius: var(--radius-xs);
  box-shadow: var(--shadow-focus);
}

.app-breadcrumb__current {
  overflow: hidden;
  font-weight: var(--font-weight-medium);
  color: var(--color-text);
  text-overflow: ellipsis;
}

@media (max-width: 640px) {
  .app-breadcrumb__item:not(:last-child):not(:nth-last-child(2)) {
    display: none;
  }
}
</style>
