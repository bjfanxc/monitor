<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Columns3, RefreshCw, Search } from 'lucide-vue-next'
import cache from '@/utils/cache'

defineOptions({ name: 'RightToolbar' })

export interface ToolbarColumn {
  label: string
  visible: boolean
  key?: string | number
  [key: string]: unknown
}

const props = withDefaults(
  defineProps<{
    showSearch?: boolean
    columns?: ToolbarColumn[] | Record<string, ToolbarColumn>
    search?: boolean
    showColumnsType?: string
    gutter?: number
    storageKey?: string
  }>(),
  {
    showSearch: true,
    columns: () => ({}),
    search: true,
    showColumnsType: 'checkbox',
    gutter: 10,
    storageKey: '',
  }
)

const emit = defineEmits<{
  (e: 'update:showSearch', value: boolean): void
  (e: 'queryTable'): void
}>()

const rootRef = ref<HTMLElement | null>(null)
const open = ref(false)
const title = '显示/隐藏'
const value = ref<number[]>([])

const columnEntries = computed<Array<{ index: number; key: string; column: ToolbarColumn }>>(() => {
  const columns = props.columns
  if (Array.isArray(columns)) {
    return columns.map((column, index) => ({
      index,
      key: String(index),
      column,
    }))
  }
  return Object.keys(columns).map((key, index) => ({
    index,
    key,
    column: columns[key],
  }))
})

const hasColumns = computed(() => columnEntries.value.length > 0)

const style = computed<Record<string, string>>(() => {
  const ret: Record<string, string> = {}
  if (props.gutter) {
    ret.marginRight = `${props.gutter / 2}px`
  }
  return ret
})

const isChecked = computed(() => {
  if (columnEntries.value.length === 0) {
    return false
  }
  return columnEntries.value.every((item) => item.column.visible)
})

const isIndeterminate = computed(() => {
  const entries = columnEntries.value
  return entries.some((item) => item.column.visible) && !isChecked.value
})

const transferData = computed(() =>
  columnEntries.value.map((item) => ({ key: item.index, label: item.column.label }))
)

function initState(): void {
  if (props.storageKey) {
    try {
      const saved = cache.local.getJSON<Record<string, boolean>>(props.storageKey)
      if (saved && typeof saved === 'object') {
        columnEntries.value.forEach((item) => {
          if (Array.isArray(props.columns)) {
            if (saved[item.index] !== undefined) {
              item.column.visible = saved[item.index]
            }
          } else if (saved[item.key] !== undefined) {
            item.column.visible = saved[item.key]
          }
        })
      }
    } catch {
      // 保持原项目容错逻辑：本地缓存异常不影响工具栏渲染
    }
  }
  if (props.showColumnsType === 'transfer') {
    value.value = columnEntries.value
      .filter((item) => item.column.visible === false)
      .map((item) => item.index)
  }
}

function animateSearch(el: HTMLElement, isHide: boolean): void {
  const DURATION = 260
  const TRANSITION = 'max-height 0.25s ease, opacity 0.2s ease'
  const clear = (): void => {
    el.style.transition = ''
    el.style.maxHeight = ''
    el.style.opacity = ''
    el.style.overflow = ''
  }
  el.style.overflow = 'hidden'
  el.style.transition = ''
  if (isHide) {
    el.style.maxHeight = `${el.scrollHeight}px`
    el.style.opacity = '1'
    el.style.transition = TRANSITION
    requestAnimationFrame(() => {
      el.style.maxHeight = '0'
      el.style.opacity = '0'
    })
    window.setTimeout(() => {
      emit('update:showSearch', false)
      clear()
    }, DURATION)
  } else {
    emit('update:showSearch', true)
    requestAnimationFrame(() => {
      el.style.maxHeight = '0'
      el.style.opacity = '0'
      requestAnimationFrame(() => {
        el.style.transition = TRANSITION
        el.style.maxHeight = `${el.scrollHeight}px`
        el.style.opacity = '1'
      })
    })
    window.setTimeout(clear, DURATION)
  }
}

function toggleSearch(): void {
  let el: HTMLElement | null = rootRef.value
  let formEl: HTMLElement | null = null
  while (el && el.parentElement && el !== document.body) {
    el = el.parentElement
    formEl = el.querySelector<HTMLElement>('.el-form')
    if (formEl) {
      break
    }
  }
  if (!formEl) {
    emit('update:showSearch', !props.showSearch)
    return
  }
  animateSearch(formEl, props.showSearch)
}

function refresh(): void {
  emit('queryTable')
}

function showColumn(): void {
  open.value = true
}

function saveStorage(): void {
  if (!props.storageKey) {
    return
  }
  try {
    const state: Record<string, boolean> = {}
    columnEntries.value.forEach((item) => {
      if (Array.isArray(props.columns)) {
        state[item.index] = item.column.visible
      } else {
        state[item.key] = item.column.visible
      }
    })
    cache.local.setJSON(props.storageKey, state)
  } catch {
    // 保持原项目容错逻辑：本地缓存写入异常忽略
  }
}

function dataChange(data: Array<string | number>): void {
  columnEntries.value.forEach((item) => {
    item.column.visible = !data.includes(item.index)
  })
  saveStorage()
}

function checkboxChange(visible: boolean, entryIndex: number): void {
  const entry = columnEntries.value[entryIndex]
  if (entry) {
    entry.column.visible = visible
  }
  saveStorage()
}

function toggleCheckAll(): void {
  const newValue = !isChecked.value
  columnEntries.value.forEach((item) => {
    item.column.visible = newValue
  })
  saveStorage()
}

onMounted(initState)
</script>

<template>
  <div ref="rootRef" class="top-right-btn" :style="style">
    <div class="toolbar-actions">
      <el-tooltip v-if="props.search" effect="dark" :content="props.showSearch ? '隐藏搜索' : '显示搜索'" placement="top">
        <el-button circle :aria-label="props.showSearch ? '隐藏搜索' : '显示搜索'" @click="toggleSearch">
          <Search :size="15" />
        </el-button>
      </el-tooltip>
      <el-tooltip effect="dark" content="刷新" placement="top">
        <el-button circle aria-label="刷新" @click="refresh">
          <RefreshCw :size="15" />
        </el-button>
      </el-tooltip>
      <el-tooltip v-if="hasColumns" effect="dark" content="显示列" placement="top">
        <el-button
          v-if="props.showColumnsType === 'transfer'"
          circle
          aria-label="显示列"
          @click="showColumn"
        >
          <Columns3 :size="15" />
        </el-button>
        <el-dropdown v-if="props.showColumnsType === 'checkbox'" trigger="click" :hide-on-click="false" class="toolbar-dropdown">
          <el-button circle aria-label="显示列">
            <Columns3 :size="15" />
          </el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item>
                <el-checkbox
                  :model-value="isChecked"
                  :indeterminate="isIndeterminate"
                  @change="toggleCheckAll"
                >
                  列展示
                </el-checkbox>
              </el-dropdown-item>
              <div class="check-line"></div>
              <el-dropdown-item v-for="entry in columnEntries" :key="entry.key">
                <el-checkbox
                  :model-value="entry.column.visible"
                  @change="(val: string | number | boolean) => checkboxChange(Boolean(val), entry.index)"
                >
                  {{ entry.column.label }}
                </el-checkbox>
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-tooltip>
    </div>
    <el-dialog v-model="open" :title="title" append-to-body width="520px">
      <div class="right-toolbar__transfer">
        <el-transfer
          v-model="value"
          :titles="['显示', '隐藏']"
          :data="transferData"
          @change="dataChange"
        />
      </div>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.top-right-btn {
  display: flex;
  align-items: center;
}

.toolbar-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.toolbar-dropdown {
  display: inline-flex;
  align-items: center;
}

.toolbar-actions :deep(.el-button.is-circle) {
  width: 32px;
  height: 32px;
  padding: 0;
  color: var(--color-text-secondary);
  background-color: transparent;
  border-color: var(--color-border);
  box-shadow: none;
}

.toolbar-actions :deep(.el-button.is-circle:hover) {
  color: var(--color-text);
  background-color: var(--color-panel-hover);
  border-color: var(--color-border-strong);
}

.check-line {
  width: 90%;
  height: 1px;
  margin: 3px auto;
  background-color: var(--color-border);
}

.right-toolbar__transfer {
  display: flex;
  justify-content: center;
  overflow-x: auto;
}

.right-toolbar__transfer :deep(.el-transfer__button) {
  display: block;
  padding: 12px;
  margin-left: 0;
  border-radius: 50%;
}

.right-toolbar__transfer :deep(.el-transfer__button:first-child) {
  margin-bottom: 10px;
}
</style>
