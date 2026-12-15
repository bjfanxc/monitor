<script setup lang="ts">
import { RouterView } from 'vue-router'
import { useTagsViewStore } from '@/stores/tagsView'

defineOptions({ name: 'AppMain' })

const tagsViewStore = useTagsViewStore()
</script>

<template>
  <main class="app-main" role="main">
    <RouterView v-slot="{ Component, route }">
      <Transition name="app-main-fade" mode="out-in">
        <KeepAlive :include="tagsViewStore.cachedViews">
          <component :is="Component" :key="route.path" />
        </KeepAlive>
      </Transition>
    </RouterView>
  </main>
</template>

<style scoped lang="scss">
.app-main {
  flex: 1;
  min-width: 0;
  min-height: 0;
  padding: var(--spacing-page-y) var(--spacing-page-x);
  overflow: auto;
  color: var(--color-text);
  background-color: var(--color-bg);
}

.app-main-fade-enter-active,
.app-main-fade-leave-active {
  transition:
    opacity var(--transition-fast),
    transform var(--transition-fast);
}

.app-main-fade-enter-from {
  opacity: 0;
  transform: translateY(4px);
}

.app-main-fade-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

@media (max-width: 768px) {
  .app-main {
    padding: 12px;
  }
}
</style>
