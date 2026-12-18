<script setup lang="ts">
import { computed } from 'vue'
import type { DictItem } from '@/composables/useDict'
import type { DictRawData } from '@/types/dict'

defineOptions({ name: 'DictTag' })

type DictOptionInput = Partial<DictItem> & Partial<DictRawData>

const props = withDefaults(
  defineProps<{
    options?: DictOptionInput[]
    value?: string | number | boolean | Array<string | number | boolean>
    separator?: string
    showValue?: boolean
  }>(),
  {
    options: () => [],
    value: undefined,
    separator: ',',
    showValue: false,
  }
)

interface NormalizedOption {
  label: string
  value: string
  elTagType: DictItem['elTagType']
  elTagClass: string
}

const normalizedOptions = computed<NormalizedOption[]>(() =>
  props.options.map((item) => {
    const label = item.label ?? item.dictLabel ?? ''
    const value = item.value ?? item.dictValue ?? ''
    const rawType = item.elTagType ?? item.listClass ?? ''
    const allowed = ['primary', 'success', 'info', 'warning', 'danger']
    const elTagType =
      rawType && rawType !== 'default' && allowed.includes(rawType)
        ? (rawType as DictItem['elTagType'])
        : ''
    return {
      label,
      value,
      elTagType,
      elTagClass: item.elTagClass ?? item.cssClass ?? '',
    }
  })
)

const values = computed<string[]>(() => {
  if (props.value === undefined || props.value === null) {
    return []
  }
  if (Array.isArray(props.value)) {
    return props.value.map((item) => String(item))
  }
  return String(props.value).split(props.separator)
})

const matchedItems = computed(() =>
  normalizedOptions.value.filter((item) => values.value.includes(item.value))
)

const unmatchedValues = computed(() =>
  values.value.filter(
    (value) => !normalizedOptions.value.some((item) => item.value === value)
  )
)
</script>

<template>
  <div class="dict-tag">
    <template v-for="(item, index) in matchedItems" :key="index">
      <span v-if="item.elTagType === ''" :class="item.elTagClass">{{ item.label }}</span>
      <el-tag v-else :type="item.elTagType" :class="item.elTagClass">{{ item.label }}</el-tag>
    </template>
    <template v-if="unmatchedValues.length > 0 && showValue">
      <span>{{ unmatchedValues.join(separator) }}</span>
    </template>
  </div>
</template>

<style scoped lang="scss">
.dict-tag {
  display: inline-flex;
  flex-wrap: wrap;
  gap: 4px;
  align-items: center;
}
</style>
