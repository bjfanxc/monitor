<script setup lang="ts">
import { computed } from 'vue'

defineOptions({ name: 'TreeSelect' })

export interface TreeSelectNormalized {
  id?: string | number
  value?: string | number
  label?: string
  children?: TreeSelectNormalized[]
  isDisabled?: boolean
  disabled?: boolean
  [key: string]: unknown
}

export interface TreeSelectPropsConfig {
  value?: string
  label?: string
  children?: string
  disabled?: string
}

interface SelectNode {
  id: string | number
  label: string
  isDisabled: boolean
  children?: SelectNode[]
}

interface RawNode {
  [key: string]: unknown
}

const props = withDefaults(
  defineProps<{
    modelValue?: string | number | null
    value?: string | number | null
    options?: RawNode[]
    normalizer?: ((node: RawNode) => TreeSelectNormalized) | null
    props?: TreeSelectPropsConfig
    placeholder?: string
    clearable?: boolean
    disabled?: boolean
    disableBranchNodes?: boolean
    showCount?: boolean
    searchable?: boolean
    checkStrictly?: boolean
    multiple?: boolean
    defaultExpandAll?: boolean
  }>(),
  {
    modelValue: undefined,
    value: undefined,
    options: () => [],
    normalizer: null,
    props: () => ({ value: 'id', label: 'label', children: 'children', disabled: 'disabled' }),
    placeholder: '请选择',
    clearable: true,
    disabled: false,
    disableBranchNodes: false,
    showCount: false,
    searchable: true,
    checkStrictly: true,
    multiple: false,
    defaultExpandAll: false,
  }
)

const emit = defineEmits<{
  (e: 'input', value: string | number | null): void
  (e: 'update:value', value: string | number | null): void
  (e: 'update:modelValue', value: string | number | null): void
  (e: 'change', value: string | number | null): void
}>()

function countDescendants(nodes?: SelectNode[]): number {
  if (!nodes || nodes.length === 0) {
    return 0
  }
  return nodes.reduce((total, node) => total + 1 + countDescendants(node.children), 0)
}

function normalizeNodes(nodes: RawNode[], disableBranchNodes: boolean, showCount: boolean): SelectNode[] {
  return nodes.map((node) => {
    let id: string | number | undefined
    let label = ''
    let children: RawNode[] | undefined
    let disabled = false

    if (props.normalizer) {
      const normalized = props.normalizer(node)
      id = normalized.id ?? normalized.value
      label = normalized.label ?? ''
      children = normalized.children as RawNode[] | undefined
      disabled = Boolean(normalized.isDisabled ?? normalized.disabled)
    } else {
      const config = props.props
      const rawId = node[config.value ?? 'id'] ?? node.id
      const rawLabel = node[config.label ?? 'label'] ?? ''
      const rawChildren = node[config.children ?? 'children']
      const rawDisabled = node[config.disabled ?? 'disabled']
      id = rawId as string | number | undefined
      label = typeof rawLabel === 'string' ? rawLabel : String(rawLabel ?? '')
      children = Array.isArray(rawChildren) ? (rawChildren as RawNode[]) : undefined
      disabled = Boolean(rawDisabled)
    }

    const normalizedChildren = children && children.length ? normalizeNodes(children, disableBranchNodes, showCount) : undefined
    const count = showCount && normalizedChildren?.length ? countDescendants(normalizedChildren) : 0
    const isDisabled = disabled || (disableBranchNodes && Boolean(normalizedChildren?.length))
    const result: SelectNode = {
      id: id ?? '',
      label: count > 0 ? `${label} (${count})` : label,
      isDisabled,
    }
    if (normalizedChildren && normalizedChildren.length > 0) {
      result.children = normalizedChildren
    }
    return result
  })
}

const selectData = computed<SelectNode[]>(() => {
  if (!props.options || props.options.length === 0) {
    return []
  }
  return normalizeNodes(props.options, props.disableBranchNodes, props.showCount)
})

const selectProps = computed(() => ({
  label: 'label',
  children: 'children',
  disabled: 'isDisabled',
}))

const selectedValue = computed(() => props.modelValue ?? props.value ?? null)

function handleUpdateValue(value: string | number | null): void {
  emit('input', value)
  emit('update:value', value)
  emit('update:modelValue', value)
  emit('change', value)
}
</script>

<template>
  <el-tree-select
    class="tree-select"
    :model-value="selectedValue"
    :data="selectData"
    :props="selectProps"
    node-key="id"
    :placeholder="props.placeholder"
    :clearable="props.clearable"
    :disabled="props.disabled"
    :filterable="props.searchable"
    :multiple="props.multiple"
    :check-strictly="props.checkStrictly"
    :default-expand-all="props.defaultExpandAll"
    :render-after-expand="false"
    @update:model-value="handleUpdateValue"
  />
</template>

<style scoped lang="scss">
.tree-select {
  width: 100%;
}
</style>
