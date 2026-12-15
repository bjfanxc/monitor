<script setup lang="ts">
import { computed, ref, useId, type Component } from 'vue'
import { Eye, EyeOff, X } from 'lucide-vue-next'

defineOptions({ name: 'AppInput' })

type InputSize = 'sm' | 'md' | 'lg'
type InputType = 'text' | 'password' | 'email' | 'number' | 'search' | 'tel' | 'url'

const props = withDefaults(
  defineProps<{
    modelValue?: string | number
    label?: string
    type?: InputType
    placeholder?: string
    disabled?: boolean
    readonly?: boolean
    clearable?: boolean
    size?: InputSize
    error?: string
    hint?: string
    prefixIcon?: Component
    suffixIcon?: Component
    name?: string
    autocomplete?: string
    maxlength?: number
    showPassword?: boolean
  }>(),
  {
    modelValue: '',
    label: '',
    type: 'text',
    placeholder: '',
    disabled: false,
    readonly: false,
    clearable: false,
    size: 'md',
    error: '',
    hint: '',
    prefixIcon: undefined,
    suffixIcon: undefined,
    name: '',
    autocomplete: undefined,
    maxlength: undefined,
    showPassword: false,
  }
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void
  (e: 'input', value: string): void
  (e: 'change', value: string): void
  (e: 'focus', event: FocusEvent): void
  (e: 'blur', event: FocusEvent): void
  (e: 'enter', event: KeyboardEvent): void
  (e: 'clear'): void
}>()

const inputId = useId()
const inputRef = ref<HTMLInputElement | null>(null)
const focused = ref(false)
const passwordVisible = ref(false)

const isPassword = computed(() => props.type === 'password')
const currentType = computed(() => {
  if (isPassword.value) {
    return passwordVisible.value ? 'text' : 'password'
  }
  return props.type
})

const hasValue = computed(
  () => props.modelValue !== undefined && props.modelValue !== null && String(props.modelValue) !== ''
)

const showClear = computed(() => props.clearable && hasValue.value && !props.disabled && !props.readonly)
const showPasswordToggle = computed(() => (isPassword.value && props.showPassword) || false)
const iconSize = computed(() => (props.size === 'sm' ? 14 : props.size === 'lg' ? 18 : 16))

const wrapperClasses = computed(() => [
  'app-input__control',
  `app-input__control--${props.size}`,
  {
    'is-focused': focused.value,
    'is-disabled': props.disabled,
    'is-readonly': props.readonly,
    'is-error': Boolean(props.error),
  },
])

function handleInput(event: Event): void {
  const value = (event.target as HTMLInputElement).value
  emit('update:modelValue', value)
  emit('input', value)
}

function handleChange(event: Event): void {
  emit('change', (event.target as HTMLInputElement).value)
}

function handleClear(): void {
  emit('update:modelValue', '')
  emit('input', '')
  emit('change', '')
  emit('clear')
  inputRef.value?.focus()
}

function togglePassword(): void {
  passwordVisible.value = !passwordVisible.value
}

function handleFocus(event: FocusEvent): void {
  focused.value = true
  emit('focus', event)
}

function handleBlur(event: FocusEvent): void {
  focused.value = false
  emit('blur', event)
}

function handleEnter(event: KeyboardEvent): void {
  emit('enter', event)
}

defineExpose({
  focus: () => inputRef.value?.focus(),
  blur: () => inputRef.value?.blur(),
})
</script>

<template>
  <div class="app-input">
    <label v-if="props.label" class="app-input__label" :for="inputId">{{ props.label }}</label>
    <div :class="wrapperClasses">
      <span v-if="props.prefixIcon || $slots.prefix" class="app-input__affix app-input__affix--prefix">
        <slot name="prefix">
          <component :is="props.prefixIcon" v-if="props.prefixIcon" :size="iconSize" />
        </slot>
      </span>

      <input
        :id="inputId"
        ref="inputRef"
        class="app-input__input"
        :type="currentType"
        :value="props.modelValue"
        :placeholder="props.placeholder"
        :disabled="props.disabled"
        :readonly="props.readonly"
        :name="props.name || undefined"
        :autocomplete="props.autocomplete"
        :maxlength="props.maxlength"
        :aria-invalid="Boolean(props.error) || undefined"
        @input="handleInput"
        @change="handleChange"
        @focus="handleFocus"
        @blur="handleBlur"
        @keyup.enter="handleEnter"
      />

      <button
        v-if="showClear"
        type="button"
        class="app-input__action"
        aria-label="清空输入"
        @mousedown.prevent
        @click="handleClear"
      >
        <X :size="iconSize" />
      </button>

      <button
        v-if="showPasswordToggle"
        type="button"
        class="app-input__action"
        :aria-label="passwordVisible ? '隐藏密码' : '显示密码'"
        @click="togglePassword"
      >
        <EyeOff v-if="passwordVisible" :size="iconSize" />
        <Eye v-else :size="iconSize" />
      </button>

      <span v-if="props.suffixIcon || $slots.suffix" class="app-input__affix app-input__affix--suffix">
        <slot name="suffix">
          <component :is="props.suffixIcon" v-if="props.suffixIcon" :size="iconSize" />
        </slot>
      </span>
    </div>
    <p v-if="props.error" class="app-input__message app-input__message--error">{{ props.error }}</p>
    <p v-else-if="props.hint" class="app-input__message">{{ props.hint }}</p>
  </div>
</template>

<style scoped lang="scss">
.app-input {
  display: flex;
  flex-direction: column;
  gap: 6px;
  width: 100%;
  min-width: 0;
}

.app-input__label {
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-secondary);
}

.app-input__control {
  display: flex;
  gap: 8px;
  align-items: center;
  min-width: 0;
  height: 36px;
  padding: 0 10px;
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  transition:
    border-color var(--transition-fast),
    box-shadow var(--transition-fast),
    background-color var(--transition-fast);
}

.app-input__control--sm {
  height: 30px;
  padding: 0 8px;
  border-radius: var(--radius-sm);
}

.app-input__control--lg {
  height: 42px;
  padding: 0 12px;
}

.app-input__control:hover:not(.is-disabled) {
  border-color: var(--color-border-strong);
}

.app-input__control.is-focused {
  border-color: var(--color-primary);
  box-shadow: var(--shadow-focus);
}

.app-input__control.is-error {
  border-color: var(--color-danger);
}

.app-input__control.is-error.is-focused {
  box-shadow: 0 0 0 3px var(--color-danger-soft);
}

.app-input__control.is-disabled {
  cursor: not-allowed;
  background-color: var(--color-panel);
  opacity: 0.65;
}

.app-input__input {
  flex: 1;
  min-width: 0;
  height: 100%;
  padding: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  background: transparent;
  border: none;
  outline: none;
}

.app-input__control--sm .app-input__input {
  font-size: var(--font-size-xs);
}

.app-input__input::placeholder {
  color: var(--color-muted);
}

.app-input__input:disabled {
  cursor: not-allowed;
}

.app-input__affix {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  color: var(--color-muted);
}

.app-input__action {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  padding: 0;
  color: var(--color-muted);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: var(--radius-xs);
  transition: color var(--transition-fast), background-color var(--transition-fast);
}

.app-input__action:hover {
  color: var(--color-text);
  background-color: var(--color-panel-hover);
}

.app-input__action:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-input__message {
  margin: 0;
  font-size: var(--font-size-xs);
  line-height: 1.4;
  color: var(--color-muted);
}

.app-input__message--error {
  color: var(--color-danger);
}
</style>
