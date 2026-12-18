<template>
  <el-dialog
    :model-value="props.visible"
    :title="dialogTitle"
    width="780px"
    append-to-body
    @update:model-value="updateVisible"
  >
    <div class="job-detail">
      <section class="job-detail__card">
        <div class="job-detail__card-title">
          <Info :size="15" />
          <span>基本信息</span>
        </div>
        <div class="job-detail__grid">
          <div class="job-detail__item">
            <span class="job-detail__label">任务名称</span>
            <span class="job-detail__value">{{ form.jobName || '-' }}</span>
          </div>
          <div class="job-detail__item">
            <span class="job-detail__label">任务组名</span>
            <span class="job-detail__value">
              <DictTag :options="dict.sys_job_group" :value="form.jobGroup" />
            </span>
          </div>
          <div v-if="props.type === 'job'" class="job-detail__item">
            <span class="job-detail__label">任务编号</span>
            <span class="job-detail__value">{{ form.jobId ?? '-' }}</span>
          </div>
          <div v-if="props.type === 'log'" class="job-detail__item">
            <span class="job-detail__label">日志编号</span>
            <span class="job-detail__value">{{ form.jobLogId ?? '-' }}</span>
          </div>
          <div v-if="props.type === 'job'" class="job-detail__item">
            <span class="job-detail__label">任务状态</span>
            <span class="job-detail__value">
              <DictTag :options="dict.sys_job_status" :value="form.status" />
            </span>
          </div>
          <div v-if="props.type === 'job'" class="job-detail__item">
            <span class="job-detail__label">是否并发</span>
            <span class="job-detail__value">
              {{ String(form.concurrent) === '0' ? '允许' : '禁止' }}
            </span>
          </div>
          <div v-if="props.type === 'job'" class="job-detail__item">
            <span class="job-detail__label">执行策略</span>
            <span class="job-detail__value">
              {{ misfirePolicyLabel }}
            </span>
          </div>
          <div v-if="props.type === 'log'" class="job-detail__item">
            <span class="job-detail__label">执行状态</span>
            <span class="job-detail__value">
              <DictTag :options="dict.sys_common_status" :value="form.status" />
            </span>
          </div>
          <div v-if="props.type === 'log'" class="job-detail__item">
            <span class="job-detail__label">开始时间</span>
            <span class="job-detail__value">{{ form.startTime || '-' }}</span>
          </div>
          <div v-if="props.type === 'log'" class="job-detail__item">
            <span class="job-detail__label">结束时间</span>
            <span class="job-detail__value">{{ form.endTime || '-' }}</span>
          </div>
          <div v-if="props.type === 'log'" class="job-detail__item">
            <span class="job-detail__label">记录时间</span>
            <span class="job-detail__value">{{ form.createTime || '-' }}</span>
          </div>
          <div
            v-if="props.type === 'log' && String(form.status) === '0' && form.startTime && form.endTime"
            class="job-detail__item"
          >
            <span class="job-detail__label">执行耗时</span>
            <span class="job-detail__value">{{ costTime === null ? '-' : `${costTime} 毫秒` }}</span>
          </div>
          <div class="job-detail__item job-detail__item--full">
            <span class="job-detail__label">{{ props.type === 'log' ? '调用目标' : '执行方法' }}</span>
            <span class="job-detail__value job-detail__value--code">{{ form.invokeTarget || '（无）' }}</span>
          </div>
          <div v-if="props.type === 'job'" class="job-detail__item job-detail__item--full">
            <span class="job-detail__label">cron 表达式</span>
            <span class="job-detail__value job-detail__value--code">{{ form.cronExpression || '-' }}</span>
          </div>
          <div v-if="props.type === 'job'" class="job-detail__item job-detail__item--full">
            <span class="job-detail__label">下次执行时间</span>
            <span class="job-detail__value">{{ parseTime(form.nextValidTime) || '-' }}</span>
          </div>
          <div v-if="props.type === 'log'" class="job-detail__item job-detail__item--full">
            <span class="job-detail__label">日志信息</span>
            <span class="job-detail__value">{{ form.jobMessage || '-' }}</span>
          </div>
          <div v-if="props.type === 'job'" class="job-detail__item job-detail__item--full">
            <span class="job-detail__label">备注</span>
            <span class="job-detail__value">{{ form.remark || '-' }}</span>
          </div>
        </div>
      </section>

      <section v-if="props.type === 'log' && String(form.status) === '1'" class="job-detail__card">
        <div class="job-detail__card-title">
          <FileText :size="15" />
          <span class="job-detail__title--error">异常信息</span>
        </div>
        <div class="job-detail__code-wrap">
          <div class="job-detail__code-head">
            <span class="job-detail__code-title job-detail__code-title--error">异常信息</span>
            <el-button link type="primary" size="small" @click="copyText(form.exceptionInfo)">
              <Copy :size="13" />
              <span>复制</span>
            </el-button>
          </div>
          <pre class="job-detail__code job-detail__code--error">{{ form.exceptionInfo }}</pre>
        </div>
      </section>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive } from 'vue'
import { Copy, FileText, Info } from 'lucide-vue-next'
import { ElMessage } from 'element-plus'
import DictTag from '@/components/DictTag/index.vue'
import { useDict, type DictItem } from '@/composables/useDict'
import { parseTime } from '@/utils/ruoyi'

defineOptions({ name: 'MonitorJobDetail' })

interface JobDetailRow {
  jobId?: number
  jobLogId?: number
  jobName?: string
  jobGroup?: string
  invokeTarget?: string
  cronExpression?: string
  misfirePolicy?: string | number
  concurrent?: string | number
  status?: string
  nextValidTime?: string
  startTime?: string
  endTime?: string
  createTime?: string
  jobMessage?: string
  exceptionInfo?: string
  updateBy?: string
  updateTime?: string
  remark?: string
}

const props = withDefaults(
  defineProps<{
    visible?: boolean
    row?: JobDetailRow
    type?: 'job' | 'log'
  }>(),
  {
    visible: false,
    row: () => ({}),
    type: 'job',
  }
)

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
}>()

const dict = reactive<{
  sys_job_group: DictItem[]
  sys_job_status: DictItem[]
  sys_common_status: DictItem[]
}>({
  sys_job_group: [],
  sys_job_status: [],
  sys_common_status: [],
})

const form = computed<JobDetailRow>(() => props.row)

const dialogTitle = computed(() => (props.type === 'log' ? '调度日志详细' : '任务详细'))

const misfirePolicyLabel = computed(() => {
  const value = String(form.value.misfirePolicy ?? '')
  if (value === '1') return '立即执行'
  if (value === '2') return '执行一次'
  if (value === '3') return '放弃执行'
  return '-'
})

const costTime = computed<number | null>(() => {
  const start = form.value.startTime ? new Date(form.value.startTime).getTime() : Number.NaN
  const end = form.value.endTime ? new Date(form.value.endTime).getTime() : Number.NaN
  if (Number.isNaN(start) || Number.isNaN(end)) {
    return null
  }
  return end - start
})

function updateVisible(value: boolean): void {
  emit('update:visible', value)
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_job_group', 'sys_job_status', 'sys_common_status')
  dict.sys_job_group = result.sys_job_group.value
  dict.sys_job_status = result.sys_job_status.value
  dict.sys_common_status = result.sys_common_status.value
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
.job-detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.job-detail__card {
  border: 1px solid var(--color-border, #ebeef5);
  border-radius: var(--radius-md, 8px);
  padding: 16px;
  background: var(--color-bg-subtle, #fafafa);
}

.job-detail__card-title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
  font-size: var(--font-size-sm, 14px);
  font-weight: 600;
  color: var(--color-text, #303133);
}

.job-detail__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 16px;
}

.job-detail__item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  min-width: 0;
  font-size: var(--font-size-sm, 13px);
  line-height: 1.5;
}

.job-detail__item--full {
  grid-column: 1 / -1;
}

.job-detail__label {
  flex: 0 0 112px;
  color: var(--color-text-secondary, #909399);
}

.job-detail__value {
  flex: 1;
  min-width: 0;
  color: var(--color-text, #303133);
  word-break: break-word;
}

.job-detail__value--code {
  font-family: 'SFMono-Regular', Consolas, 'Liberation Mono', Menlo, monospace;
}

.job-detail__code-wrap {
  border: 1px solid var(--color-border, #ebeef5);
  border-radius: var(--radius-md, 8px);
  overflow: hidden;
  background: #fff;
}

.job-detail__code-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  background: #f5f7fa;
  border-bottom: 1px solid var(--color-border, #ebeef5);
}

.job-detail__code-title {
  font-size: 13px;
  font-weight: 600;
}

.job-detail__code-title--error {
  color: var(--color-danger, #f56c6c);
}

.job-detail__code {
  margin: 0;
  padding: 12px;
  max-height: 300px;
  overflow: auto;
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
  color: #303133;
}

.job-detail__code--error {
  color: var(--color-danger, #f56c6c);
  background: #fef0f0;
}

.job-detail__title--error {
  color: var(--color-danger, #f56c6c);
}
</style>
