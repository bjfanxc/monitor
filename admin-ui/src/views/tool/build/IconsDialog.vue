<template>
  <div class="icon-dialog">
    <el-dialog
      v-bind="$attrs"
      v-model="dialogVisible"
      width="980px"
      :append-to-body="false"
      @open="onOpen"
      @close="onClose"
    >
      <template #header>
        <div class="icon-dialog-header">
          选择图标
          <el-input
            v-model="key"
            size="small"
            :style="{ width: '260px' }"
            placeholder="请输入图标名称"
            :prefix-icon="Search"
            clearable
          />
        </div>
      </template>
      <ul class="icon-ul">
        <li
          v-for="icon in filteredIconList"
          :key="icon"
          :class="active === icon ? 'active-item' : ''"
          @click="onSelect(icon)"
        >
          <el-icon v-if="displayIcon(icon)" class="icon-glyph" :size="24">
            <component :is="displayIcon(icon)" />
          </el-icon>
          <div>{{ icon }}</div>
        </li>
      </ul>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import type { Component } from 'vue'
import { Search } from 'lucide-vue-next'
import { iconList } from '@/utils/generator/icons'
import { resolveMenuIcon } from '@/layout/utils/menuIcon'

defineOptions({
  inheritAttrs: false
})

const props = defineProps<{
  visible: boolean
  current?: string
}>()

const emit = defineEmits<{
  (e: 'update:visible', visible: boolean): void
  (e: 'select', icon: string): void
}>()

const originList = iconList.map(name => `el-icon-${name}`)

const key = ref('')
const active = ref<string | null>(null)

const dialogVisible = computed({
  get: () => props.visible,
  set: (val: boolean) => emit('update:visible', val)
})

const filteredIconList = computed(() => {
  if (key.value) {
    return originList.filter(name => name.indexOf(key.value) > -1)
  }
  return originList
})

function displayIcon(icon: string): Component | null {
  return resolveMenuIcon(icon.replace('el-icon-', ''))
}

function onOpen(): void {
  active.value = props.current ?? null
  key.value = ''
}

function onClose(): void {
  // 保留原组件的空实现
}

function onSelect(icon: string): void {
  active.value = icon
  emit('select', icon)
  emit('update:visible', false)
}
</script>

<style lang="scss" scoped>
.icon-dialog-header {
  display: flex;
  align-items: center;
  gap: 12px;
}
.icon-ul {
  margin: 0;
  padding: 0;
  font-size: 0;
  li {
    list-style-type: none;
    text-align: center;
    font-size: 14px;
    display: inline-block;
    width: 16.66%;
    box-sizing: border-box;
    height: 108px;
    padding: 15px 6px 6px 6px;
    cursor: pointer;
    overflow: hidden;
    &:hover {
      background: var(--color-panel-hover);
    }
    &.active-item {
      background: var(--color-primary-soft);
      color: var(--color-primary);
    }
    > .icon-glyph {
      font-size: 30px;
      line-height: 50px;
      height: 50px;
    }
  }
}
.icon-dialog {
  :deep(.el-dialog) {
    border-radius: 8px;
    margin-bottom: 0;
    margin-top: 4vh !important;
    display: flex;
    flex-direction: column;
    max-height: 92vh;
    overflow: hidden;
    box-sizing: border-box;
    .el-dialog__header {
      padding-top: 14px;
    }
    .el-dialog__body {
      margin: 0 20px 20px 20px;
      padding: 0;
      overflow: auto;
    }
  }
}
</style>
