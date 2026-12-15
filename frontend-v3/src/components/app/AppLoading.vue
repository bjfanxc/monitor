<script setup lang="ts">
import { LoaderCircle } from 'lucide-vue-next'

defineOptions({ name: 'AppLoading' })

withDefaults(
  defineProps<{
    text?: string
    size?: 'sm' | 'md' | 'lg'
    overlay?: boolean
    fullscreen?: boolean
  }>(),
  {
    text: '加载中...',
    size: 'md',
    overlay: false,
    fullscreen: false,
  }
)
</script>

<template>
  <div
    class="app-loading"
    :class="{ 'is-overlay': overlay, 'is-fullscreen': fullscreen }"
    role="status"
    aria-live="polite"
  >
    <div class="app-loading__inner">
      <LoaderCircle class="app-loading__spinner" :size="size === 'sm' ? 18 : size === 'lg' ? 36 : 26" />
      <span v-if="text" class="app-loading__text">{{ text }}</span>
    </div>
  </div>
</template>

<style scoped lang="scss">
.app-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px 16px;
}

.app-loading.is-overlay {
  position: absolute;
  inset: 0;
  z-index: 10;
  padding: 0;
  background-color: var(--color-loading-mask);
}

.app-loading.is-fullscreen {
  position: fixed;
  inset: 0;
  z-index: var(--z-loading);
  padding: 0;
  background-color: var(--color-loading-mask);
}

.app-loading__inner {
  display: flex;
  flex-direction: column;
  gap: 10px;
  align-items: center;
}

.app-loading__spinner {
  color: var(--color-primary);
  animation: app-loading-spin 0.9s linear infinite;
}

.app-loading__text {
  font-size: var(--font-size-sm);
  color: var(--color-muted);
}

@keyframes app-loading-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
