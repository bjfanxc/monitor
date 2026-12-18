<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { TagProps } from 'element-plus'
import { FileText, Loader2 } from 'lucide-vue-next'
import { listData } from '@/api/system/dict/data'
import type { DictRawData } from '@/types/dict'
import type { SysDictType } from '@/api/system/dict/type'

defineOptions({ name: 'DictDataDrawer' })

const props = withDefaults(
  defineProps<{
    visible: boolean
    row?: SysDictType
  }>(),
  {
    row: () => ({}),
  }
)

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
}>()

const loading = ref(false)
const dataList = ref<DictRawData[]>([])

const localVisible = computed({
  get: () => props.visible,
  set: (value: boolean) => emit('update:visible', value),
})

const drawerTitle = computed(() => {
  return (props.row.dictName ?? '') + '　' + (props.row.dictType || '')
})

const normalCount = computed(() => dataList.value.filter((r) => r.status === '0').length)
const disabledCount = computed(() => dataList.value.filter((r) => r.status !== '0').length)

function tagType(listClass?: string): TagProps['type'] {
  if (!listClass || listClass === 'default') return 'primary'
  const allowed: Array<NonNullable<TagProps['type']>> = [
    'primary',
    'success',
    'info',
    'warning',
    'danger',
  ]
  return (allowed as string[]).includes(listClass)
    ? (listClass as NonNullable<TagProps['type']>)
    : 'primary'
}

function loadData(): void {
  if (!props.row || !props.row.dictType) return
  loading.value = true
  dataList.value = []
  listData({ dictType: props.row.dictType, pageSize: 100, pageNum: 1 })
    .then((response) => {
      dataList.value = response.rows ?? []
    })
    .catch(() => {
      // 接口异常已由请求拦截器提示
    })
    .finally(() => {
      loading.value = false
    })
}

watch(
  () => props.visible,
  (val) => {
    if (val) {
      loadData()
    } else {
      dataList.value = []
    }
  }
)
</script>

<template>
  <el-drawer
    v-model="localVisible"
    :title="drawerTitle"
    direction="rtl"
    size="700px"
    append-to-body
  >
    <div class="drawer-wrap">
      <div v-if="loading" class="drawer-loading">
        <Loader2 :size="16" class="spin" />
        <span>加载中...</span>
      </div>
      <div v-else-if="!dataList.length" class="drawer-empty">
        <FileText :size="36" />
        <div>暂无字典数据</div>
      </div>
      <template v-else>
        <el-row :gutter="12" class="stat-row">
          <el-col :span="disabledCount > 0 ? 8 : 12">
            <div class="stat-card">
              <div class="stat-num">{{ dataList.length }}</div>
              <div class="stat-label">共计条目</div>
            </div>
          </el-col>
          <el-col :span="disabledCount > 0 ? 8 : 12">
            <div class="stat-card">
              <div class="stat-num success">{{ normalCount }}</div>
              <div class="stat-label">正常</div>
            </div>
          </el-col>
          <el-col v-if="disabledCount > 0" :span="8">
            <div class="stat-card">
              <div class="stat-num danger">{{ disabledCount }}</div>
              <div class="stat-label">停用</div>
            </div>
          </el-col>
        </el-row>
        <div v-for="item in dataList" :key="item.dictCode" class="dict-item">
          <div class="dict-cell">
            <div class="dict-cell-key">标签</div>
            <div class="dict-cell-val">
              <el-tag
                v-if="item.listClass && item.listClass !== 'default'"
                :type="tagType(item.listClass)"
                size="small"
              >
                {{ item.dictLabel }}
              </el-tag>
              <span v-else>{{ item.dictLabel }}</span>
            </div>
          </div>
          <div class="dict-cell">
            <div class="dict-cell-key">键值</div>
            <div class="dict-cell-val">{{ item.dictValue }}</div>
          </div>
          <div class="dict-cell">
            <div class="dict-cell-key">状态</div>
            <div class="dict-cell-val">
              <el-tag :type="item.status === '0' ? 'success' : 'danger'" size="small">
                {{ item.status === '0' ? '正常' : '停用' }}
              </el-tag>
            </div>
          </div>
        </div>
      </template>
    </div>
  </el-drawer>
</template>

<style scoped lang="scss">
.drawer-wrap {
  padding: 0 20px 20px;
}

.drawer-loading {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: center;
  height: 120px;
  font-size: 13px;
  color: var(--color-text-secondary, #9296a8);
}

.spin {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.drawer-empty {
  padding: 60px 0;
  font-size: 13px;
  color: var(--color-text-secondary, #9296a8);
  text-align: center;

  svg {
    display: block;
    margin: 0 auto 8px;
  }
}

.stat-row {
  margin-bottom: 16px;
}

.stat-card {
  padding: 10px 14px;
  text-align: center;
  background: var(--color-bg-subtle, #30323e);
  border: 1px solid var(--color-border-subtle, #3b3e4b);
  border-radius: 8px;
}

.stat-num {
  font-size: 22px;
  font-weight: 700;
  color: var(--color-text-primary, #f2f3f7);

  &.success {
    color: var(--color-success, #34d399);
  }

  &.danger {
    color: var(--color-danger, #f87171);
  }
}

.stat-label {
  margin-top: 4px;
  font-size: 11px;
  color: var(--color-text-secondary, #9296a8);
}

.dict-item {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  margin-bottom: 8px;
  overflow: hidden;
  border: 1px solid var(--color-border-subtle, #3b3e4b);
  border-radius: 8px;
}

.dict-cell {
  display: grid;
  grid-template-columns: 70px 1fr;
  border-right: 1px solid var(--color-border-subtle, #3b3e4b);

  &:last-child {
    border-right: 0;
  }
}

.dict-cell-key {
  padding: 9px 14px;
  font-size: 12px;
  color: var(--color-text-secondary, #9296a8);
  background: var(--color-bg-subtle, #30323e);
  border-right: 1px solid var(--color-border-subtle, #3b3e4b);
}

.dict-cell-val {
  display: flex;
  align-items: center;
  padding: 9px 14px;
  font-size: 13px;
  color: var(--color-text-primary, #f2f3f7);
  word-break: break-all;
}
</style>
