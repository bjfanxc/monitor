<script setup lang="ts">
import { computed } from 'vue'
import { Moon, Sun } from 'lucide-vue-next'
import { useThemeStore } from '@/stores/theme'

defineOptions({ name: 'AppThemeToggle' })

const props = withDefaults(
  defineProps<{
    compact?: boolean
  }>(),
  {
    compact: false,
  }
)

const themeStore = useThemeStore()

const label = computed(() =>
  themeStore.isDark ? '切换为浅色主题' : '切换为深色主题'
)

function handleToggle(): void {
  themeStore.toggleTheme()
}
</script>

<template>
  <button
    type="button"
    class="app-theme-toggle"
    :class="{ 'is-compact': props.compact }"
    :aria-label="label"
    :title="label"
    @click="handleToggle"
  >
    <Moon v-if="themeStore.isDark" :size="props.compact ? 16 : 18" />
    <Sun v-else :size="props.compact ? 16 : 18" />
    <span v-if="!props.compact" class="app-theme-toggle__text">
      {{ themeStore.isDark ? '深色' : '浅色' }}
    </span>
  </button>
</template>

<style scoped lang="scss">
.app-theme-toggle {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  justify-content: center;
  height: 32px;
  padding: 0 10px;
  color: var(--color-text-secondary);
  cursor: pointer;
  background-color: transparent;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  transition:
    background-color var(--transition-fast),
    border-color var(--transition-fast),
    color var(--transition-fast);
}

.app-theme-toggle:hover {
  color: var(--color-text);
  background-color: var(--color-panel-secondary);
  border-color: var(--color-border-strong);
}

.app-theme-toggle:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-theme-toggle.is-compact {
  width: 32px;
  padding: 0;
}

.app-theme-toggle__text {
  font-size: var(--font-size-xs);
}
</style>
