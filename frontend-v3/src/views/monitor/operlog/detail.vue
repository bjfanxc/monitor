<template>
  <el-dialog
    :model-value="props.visible"
    title="操作日志详细"
    width="780px"
    append-to-body
    @update:model-value="updateVisible"
  >
    <div class="operlog-detail">
      <section class="operlog-detail__card">
        <div class="operlog-detail__card-title">
          <Info :size="15" />
          <span>操作信息</span>
        </div>
        <div class="operlog-detail__grid">
          <div class="operlog-detail__item">
            <span class="operlog-detail__label">操作模块</span>
            <span class="operlog-detail__value">{{ form.title || '-' }}</span>
          </div>
          <div class="operlog-detail__item">
            <span class="operlog-detail__label">操作类型</span>
            <span class="operlog-detail__value">
              <el-tag v-if="typeLabel" type="info" size="small">{{ typeLabel }}</el-tag>
              <span v-else>-</span>
            </span>
          </div>
          <div class="operlog-detail__item">
            <span class="operlog-detail__label">操作人员</span>
            <span class="operlog-detail__value">{{ form.operName || '-' }}</span>
          </div>
          <div class="operlog-detail__item">
            <span class="operlog-detail__label">所属部门</span>
            <span class="operlog-detail__value">{{ form.deptName || '-' }}</span>
          </div>
          <div class="operlog-detail__item">
            <span class="operlog-detail__label">操作地址</span>
            <span class="operlog-detail__value">
              {{ form.operIp || '-' }}
              <template v-if="form.operLocation"> / {{ form.operLocation }}</template>
            </span>
          </div>
          <div class="operlog-detail__item">
            <span class="operlog-detail__label">执行状态</span>
            <span class="operlog-detail__value">
              <el-tag :type="isNormalStatus ? 'success' : 'danger'" size="small">
                {{ isNormalStatus ? '正常' : '异常' }}
              </el-tag>
            </span>
          </div>
          <div class="operlog-detail__item">
            <span class="operlog-detail__label">请求地址</span>
            <span class="operlog-detail__value">{{ form.operUrl || '-' }}</span>
          </div>
          <div class="operlog-detail__item">
            <span class="operlog-detail__label">请求方式</span>
            <span class="operlog-detail__value">
              <el-tag v-if="form.requestMethod" type="info" size="small">{{ form.requestMethod }}</el-tag>
              <span v-else>-</span>
            </span>
          </div>
          <div class="operlog-detail__item operlog-detail__item--full">
            <span class="operlog-detail__label">操作方法</span>
            <span class="operlog-detail__value operlog-detail__value--code">{{ form.method || '-' }}</span>
          </div>
          <div class="operlog-detail__item">
            <span class="operlog-detail__label">操作时间</span>
            <span class="operlog-detail__value">{{ parseTime(form.operTime) || '-' }}</span>
          </div>
          <div class="operlog-detail__item">
            <span class="operlog-detail__label">消耗时间</span>
            <span class="operlog-detail__value">
              {{ form.costTime === undefined ? '-' : `${form.costTime} 毫秒` }}
            </span>
          </div>
        </div>
      </section>

      <section class="operlog-detail__card">
        <div class="operlog-detail__card-title">
          <FileText :size="15" />
          <span>请求参数</span>
        </div>
        <div class="operlog-detail__code-wrap">
          <div class="operlog-detail__code-head">
            <span class="operlog-detail__code-title">请求参数</span>
            <el-button
              link
              type="primary"
              size="small"
              @click="copyText(form.operParam ? formatJson(form.operParam) : '')"
            >
              <Copy :size="13" />
              <span>复制</span>
            </el-button>
          </div>
          <pre class="operlog-detail__code">{{ formatJson(form.operParam) }}</pre>
        </div>
      </section>

      <section class="operlog-detail__card">
        <div class="operlog-detail__card-title">
          <Braces :size="15" />
          <span>返回参数</span>
        </div>
        <div class="operlog-detail__code-wrap">
          <div class="operlog-detail__code-head">
            <span class="operlog-detail__code-title">返回参数</span>
            <el-button link type="primary" size="small" @click="copyText(formatJson(form.jsonResult))">
              <Copy :size="13" />
              <span>复制</span>
            </el-button>
          </div>
          <pre class="operlog-detail__code">{{ formatJson(form.jsonResult) }}</pre>
        </div>
      </section>

      <section v-if="!isNormalStatus" class="operlog-detail__card">
        <div class="operlog-detail__card-title">
          <TriangleAlert :size="15" />
          <span>异常信息</span>
        </div>
        <div class="operlog-detail__code-wrap">
          <div class="operlog-detail__code-head">
            <span class="operlog-detail__code-title operlog-detail__code-title--error">异常信息</span>
            <el-button link type="primary" size="small" @click="copyText(form.errorMsg)">
              <Copy :size="13" />
              <span>复制</span>
            </el-button>
          </div>
          <pre class="operlog-detail__code operlog-detail__code--error">{{ form.errorMsg || '（无数据）' }}</pre>
        </div>
      </section>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive } from 'vue'
import { Braces, Copy, FileText, Info, TriangleAlert } from 'lucide-vue-next'
import { ElMessage } from 'element-plus'
import type { Operlog } from '@/api/monitor/operlog'
import { useDict, type DictItem } from '@/composables/useDict'
import { parseTime } from '@/utils/ruoyi'

defineOptions({ name: 'MonitorOperlogDetail' })

const props = withDefaults(
  defineProps<{
    visible?: boolean
    row?: Operlog
  }>(),
  {
    visible: false,
    row: () => ({}),
  }
)

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
}>()

const dict = reactive<{ sys_oper_type: DictItem[] }>({
  sys_oper_type: [],
})

const form = computed<Operlog>(() => props.row)

const isNormalStatus = computed(() => Number(form.value.status) === 0)

const typeLabel = computed(() => {
  const value = form.value.businessType
  if (value === undefined || value === null) {
    return ''
  }
  const matched = dict.sys_oper_type.find((item) => String(item.value) === String(value))
  return matched?.label ?? ''
})

function updateVisible(value: boolean): void {
  emit('update:visible', value)
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_oper_type')
  dict.sys_oper_type = result.sys_oper_type.value
}

function formatJson(value?: string): string {
  if (!value) {
    return '（无数据）'
  }
  try {
    const parsed: unknown = JSON.parse(value)
    return JSON.stringify(parsed, null, 2)
  } catch {
    return value
  }
}

function copyText(text?: string): void {
  if (!text) {
    return
  }
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard
      .writeText(text)
      .then(() => {
        ElMessage({ message: '已复制', type: 'success', duration: 1500 })
      })
      .catch(() => {
        ElMessage({ message: '复制失败', type: 'error', duration: 1500 })
      })
    return
  }
  ElMessage({ message: '当前环境不支持复制', type: 'warning', duration: 1500 })
}

onMounted(() => {
  void loadDict()
})
</script>

<style scoped lang="scss">
.operlog-detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.operlog-detail__card {
  border: 1px solid var(--color-border, #ebeef5);
  border-radius: var(--radius-md, 8px);
  padding: 16px;
  background: var(--color-bg-subtle, #fafafa);
}

.operlog-detail__card-title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
  font-size: var(--font-size-sm, 14px);
  font-weight: 600;
  color: var(--color-text, #303133);
}

.operlog-detail__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 16px;
}

.operlog-detail__item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  min-width: 0;
  font-size: var(--font-size-sm, 13px);
  line-height: 1.5;
}

.operlog-detail__item--full {
  grid-column: 1 / -1;
}

.operlog-detail__label {
  flex: 0 0 96px;
  color: var(--color-text-secondary, #909399);
}

.operlog-detail__value {
  flex: 1;
  min-width: 0;
  color: var(--color-text, #303133);
  word-break: break-word;
}

.operlog-detail__value--code {
  font-family: 'SFMono-Regular', Consolas, 'Liberation Mono', Menlo, monospace;
}

.operlog-detail__code-wrap {
  border: 1px solid var(--color-border, #ebeef5);
  border-radius: var(--radius-md, 8px);
  overflow: hidden;
  background: #fff;
}

.operlog-detail__code-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  background: #f5f7fa;
  border-bottom: 1px solid var(--color-border, #ebeef5);
}

.operlog-detail__code-title {
  font-size: 13px;
  font-weight: 600;
}

.operlog-detail__code-title--error {
  color: var(--color-danger, #f56c6c);
}

.operlog-detail__code {
  margin: 0;
  padding: 12px;
  max-height: 280px;
  overflow: auto;
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
  color: #303133;
}

.operlog-detail__code--error {
  color: var(--color-danger, #f56c6c);
  background: #fef0f0;
}
</style>
