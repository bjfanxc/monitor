<script setup lang="ts">
import { ref } from 'vue'
import { LoaderCircle, Search } from 'lucide-vue-next'
import AppInput from './AppInput.vue'

defineOptions({ name: 'AppSearch' })

const props = withDefaults(
  defineProps<{
    modelValue?: string
    placeholder?: string
    size?: 'sm' | 'md' | 'lg'
    disabled?: boolean
    loading?: boolean
    clearable?: boolean
    shortcut?: string
  }>(),
  {
    modelValue: '',
    placeholder: '搜索...',
    size: 'md',
    disabled: false,
    loading: false,
    clearable: true,
    shortcut: 'Enter',
  }
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void
  (e: 'search', value: string): void
  (e: 'clear'): void
}>()

const inputRef = ref<InstanceType<typeof AppInput> | null>(null)

function handleUpdate(value: string): void {
  emit('update:modelValue', value)
}

function handleEnter(): void {
  if (props.disabled || props.loading) {
    return
  }
  emit('search', props.modelValue)
}

function handleClear(): void {
  emit('clear')
}

function focus(): void {
  inputRef.value?.focus()
}

defineExpose({ focus })
</script>

<template>
  <div class="app-search" role="search">
    <AppInput
      ref="inputRef"
      :model-value="props.modelValue"
      :placeholder="props.placeholder"
      :size="props.size"
      :disabled="props.disabled"
      :clearable="props.clearable"
      :prefix-icon="Search"
      type="search"
      @update:model-value="handleUpdate"
      @enter="handleEnter"
      @clear="handleClear"
    >
      <template #suffix>
        <LoaderCircle v-if="props.loading" :size="15" class="app-search__spinner" />
        <kbd v-else-if="props.shortcut" class="app-search__shortcut">{{ props.shortcut }}</kbd>
      </template>
    </AppInput>
  </div>
</template>

<style scoped lang="scss">
.app-search {
  width: 100%;
  min-width: 0;
}

.app-search :deep(.app-input__control) {
  border-radius: var(--radius-lg);
}

.app-search__shortcut {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 6px;
  font-family: var(--font-sans);
  font-size: 10px;
  font-weight: var(--font-weight-medium);
  color: var(--color-muted);
  background-color: var(--color-panel);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xs);
}

.app-search__spinner {
  color: var(--color-primary);
  animation: app-search-spin 0.8s linear infinite;
}

@keyframes app-search-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
