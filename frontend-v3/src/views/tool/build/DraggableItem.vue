<template>
  <el-col
    v-if="currentElement.layout === 'colFormItem'"
    :span="currentElement.span"
    :class="colClassName"
    @click.stop="onActive"
  >
    <el-form-item
      :label-width="currentElement.labelWidth ? `${currentElement.labelWidth}px` : undefined"
      :label="currentElement.label"
      :required="currentElement.required"
    >
      <Render
        :key="currentElement.renderKey"
        :conf="currentElement"
        @input="onInput"
      />
    </el-form-item>
    <span class="drawing-item-copy" title="复制" @click.stop="onCopy">
      <el-icon><Copy /></el-icon>
    </span>
    <span class="drawing-item-delete" title="删除" @click.stop="onDelete">
      <el-icon><Trash2 /></el-icon>
    </span>
  </el-col>
  <el-col v-else-if="currentElement.layout === 'rowFormItem'" :span="currentElement.span">
    <el-row
      :gutter="currentElement.gutter"
      :class="rowClassName"
      @click.stop="onActive"
    >
      <span class="component-name">{{ currentElement.componentName }}</span>
      <draggable
        v-model="childrenModel"
        :item-key="getItemKey"
        :animation="340"
        group="componentsGroup"
        class="drag-wrapper"
        :style="flexStyle"
      >
        <template #item="{ element: child, index: childIndex }">
          <DraggableItem
            :key="child.renderKey ?? child.formId ?? childIndex"
            :element="child"
            :index="childIndex"
            :drawing-list="childrenModel"
            :active-id="activeId"
            :form-conf="formConf"
            @active-item="onChildActive"
            @copy-item="onChildCopy"
            @delete-item="onChildDelete"
          />
        </template>
      </draggable>
      <span class="drawing-item-copy" title="复制" @click.stop="onCopy">
        <el-icon><Copy /></el-icon>
      </span>
      <span class="drawing-item-delete" title="删除" @click.stop="onDelete">
        <el-icon><Trash2 /></el-icon>
      </span>
    </el-row>
  </el-col>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { CSSProperties } from 'vue'
import draggable from 'vuedraggable'
import { Copy, Trash2 } from 'lucide-vue-next'
import Render from '@/utils/generator/render'
import type { FormConf, FormItemConfig } from '@/utils/generator/types'

defineOptions({
  name: 'DraggableItem'
})

const props = defineProps<{
  element: FormItemConfig
  index: number
  drawingList: FormItemConfig[]
  activeId: number
  formConf: FormConf
}>()

const currentElement = computed<FormItemConfig>(() => props.element)

const emit = defineEmits<{
  (e: 'active-item', element: FormItemConfig): void
  (e: 'copy-item', element: FormItemConfig, parent: FormItemConfig[]): void
  (e: 'delete-item', index: number, parent: FormItemConfig[]): void
}>()

const FLEX_JUSTIFY: Record<string, string> = {
  start: 'flex-start',
  end: 'flex-end',
  center: 'center',
  'space-around': 'space-around',
  'space-between': 'space-between',
  'space-evenly': 'space-evenly'
}

const FLEX_ALIGN: Record<string, string> = {
  top: 'flex-start',
  middle: 'center',
  bottom: 'flex-end'
}

const colClassName = computed(() => {
  let className = props.activeId === props.element.formId ? 'drawing-item active-from-item' : 'drawing-item'
  if (props.formConf.unFocusedComponentBorder) className += ' unfocus-bordered'
  return className
})

const rowClassName = computed(() => {
  return props.activeId === props.element.formId ? 'drawing-row-item active-from-item' : 'drawing-row-item'
})

const flexStyle = computed<CSSProperties>(() => {
  if (props.element.type !== 'flex') return {}
  return {
    display: 'flex',
    justifyContent: FLEX_JUSTIFY[props.element.justify ?? ''] ?? 'flex-start',
    alignItems: FLEX_ALIGN[props.element.align ?? ''] ?? 'flex-start'
  }
})

const childrenModel = computed<FormItemConfig[]>({
  get: () => props.element.children ?? [],
  set: (val: FormItemConfig[]) => {
    currentElement.value.children = val
  }
})

function getItemKey(item: FormItemConfig): string | number {
  return item.renderKey ?? item.formId ?? 0
}

function onActive(): void {
  emit('active-item', props.element)
}

function onInput(event: unknown): void {
  currentElement.value.defaultValue = event
}

function onCopy(): void {
  emit('copy-item', props.element, props.drawingList)
}

function onDelete(): void {
  emit('delete-item', props.index, props.drawingList)
}

function onChildActive(element: FormItemConfig): void {
  emit('active-item', element)
}

function onChildCopy(element: FormItemConfig, parent: FormItemConfig[]): void {
  emit('copy-item', element, parent)
}

function onChildDelete(index: number, parent: FormItemConfig[]): void {
  emit('delete-item', index, parent)
}
</script>
