<template>
  <div class="monitor-job-log-page">
    <AppPageHeader title="调度日志" description="查看定时任务的调度执行记录" />

    <AppCard padding="sm">
      <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="monitor-job-log-page__query">
        <el-form-item label="任务名称" prop="jobName">
          <el-input
            v-model="queryParams.jobName"
            placeholder="请输入任务名称"
            clearable
            style="width: 200px"
            @keyup.enter="handleQuery"
          />
        </el-form-item>
        <el-form-item label="任务组名" prop="jobGroup">
          <el-select v-model="queryParams.jobGroup" placeholder="请选择任务组名" clearable style="width: 200px">
            <el-option
              v-for="item in dict.sys_job_group"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="执行状态" prop="status">
          <el-select v-model="queryParams.status" placeholder="请选择执行状态" clearable style="width: 200px">
            <el-option
              v-for="item in dict.sys_common_status"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="执行时间">
          <el-date-picker
            v-model="dateRange"
            value-format="YYYY-MM-DD"
            type="daterange"
            range-separator="-"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 240px"
          />
        </el-form-item>
        <el-form-item>
          <AppButton variant="primary" :loading="loading" @click="handleQuery">
            <template #icon><Search :size="14" /></template>
            搜索
          </AppButton>
          <AppButton variant="ghost" @click="resetQuery">重置</AppButton>
        </el-form-item>
      </el-form>
    </AppCard>

    <AppCard padding="sm">
      <div class="monitor-job-log-page__toolbar">
        <AppButton
          v-hasPermi="['monitor:job:remove']"
          variant="danger"
          size="sm"
          :disabled="multiple"
          @click="handleDelete()"
        >
          <template #icon><Trash2 :size="14" /></template>
          删除
        </AppButton>
        <AppButton v-hasPermi="['monitor:job:remove']" variant="ghost" size="sm" @click="handleClean">
          <template #icon><Eraser :size="14" /></template>
          清空
        </AppButton>
        <AppButton v-hasPermi="['monitor:job:export']" variant="ghost" size="sm" @click="handleExport">
          <template #icon><Download :size="14" /></template>
          导出
        </AppButton>
        <AppButton variant="ghost" size="sm" @click="handleClose">
          <template #icon><X :size="14" /></template>
          关闭
        </AppButton>
      </div>

      <el-table v-loading="loading" :data="jobLogList" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" align="center" />
        <el-table-column label="日志编号" align="center" prop="jobLogId" width="100" />
        <el-table-column label="任务名称" align="center" prop="jobName" :show-overflow-tooltip="true" />
        <el-table-column label="任务组名" align="center" prop="jobGroup" :show-overflow-tooltip="true">
          <template #default="scope">
            <DictTag :options="dict.sys_job_group" :value="scope.row.jobGroup" />
          </template>
        </el-table-column>
        <el-table-column label="调用目标字符串" align="center" prop="invokeTarget" :show-overflow-tooltip="true" />
        <el-table-column label="日志信息" align="center" prop="jobMessage" :show-overflow-tooltip="true" />
        <el-table-column label="执行状态" align="center" prop="status">
          <template #default="scope">
            <DictTag :options="dict.sys_common_status" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="执行时间" align="center" prop="createTime" width="180">
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime) || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="100" class-name="small-padding fixed-width">
          <template #default="scope">
            <el-button
              v-hasPermi="['monitor:job:query']"
              link
              type="primary"
              size="small"
              @click="handleView(scope.row)"
            >
              详情
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <Pagination
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :total="total"
        @pagination="getList"
      />
    </AppCard>

    <!-- 调度日志详细 -->
    <JobDetail v-model:visible="open" :row="form" type="log" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { FormInstance } from 'element-plus'
import { Download, Eraser, Search, Trash2, X } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import { getJob } from '@/api/monitor/job'
import { cleanJobLog, delJobLog, listJobLog, type JobLog } from '@/api/monitor/jobLog'
import { download } from '@/utils/request'
import { addDateRange, parseTime } from '@/utils/ruoyi'
import { useDict, type DictItem } from '@/composables/useDict'
import modal from '@/utils/modal'
import tab from '@/utils/tab'
import JobDetail from './detail.vue'

defineOptions({ name: 'MonitorJobLog' })

interface JobLogQuery extends Record<string, unknown> {
  jobName?: string
  jobGroup?: string
  status?: string
  pageNum: number
  pageSize: number
}

const route = useRoute()

const queryFormRef = ref<FormInstance>()
const loading = ref(false)
const total = ref(0)
const jobLogList = ref<JobLog[]>([])
const ids = ref<number[]>([])
const multiple = ref(true)
const open = ref(false)
const dateRange = ref<string[]>([])
const form = ref<JobLog>({})

const dict = reactive<{ sys_job_group: DictItem[]; sys_common_status: DictItem[] }>({
  sys_job_group: [],
  sys_common_status: [],
})

const queryParams = ref<JobLogQuery>({
  jobName: undefined,
  jobGroup: undefined,
  status: undefined,
  pageNum: 1,
  pageSize: 10,
})

async function loadDict(): Promise<void> {
  const result = await useDict('sys_job_group', 'sys_common_status')
  dict.sys_job_group = result.sys_job_group.value
  dict.sys_common_status = result.sys_common_status.value
}

function getList(): void {
  loading.value = true
  listJobLog(addDateRange({ ...queryParams.value }, dateRange.value))
    .then((response) => {
      jobLogList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error: unknown) => {
      console.error('获取调度日志列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery(): void {
  queryParams.value.pageNum = 1
  getList()
}

function resetQuery(): void {
  queryFormRef.value?.resetFields()
  dateRange.value = []
  queryParams.value.jobName = undefined
  queryParams.value.jobGroup = undefined
  queryParams.value.status = undefined
  queryParams.value.pageNum = 1
  getList()
}

function handleSelectionChange(selection: JobLog[]): void {
  ids.value = selection
    .map((item) => item.jobLogId)
    .filter((jobLogId): jobLogId is number => jobLogId !== undefined)
  multiple.value = ids.value.length === 0
}

function handleView(row: JobLog): void {
  form.value = row
  open.value = true
}

function handleDelete(row?: JobLog): void {
  const jobLogIds = row?.jobLogId ?? ids.value
  modal
    .confirm('是否确认删除调度日志编号为"' + String(jobLogIds) + '"的数据项？')
    .then(() => delJobLog(jobLogIds))
    .then(() => {
      getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 用户取消或请求失败，无需额外处理
    })
}

function handleClean(): void {
  modal
    .confirm('是否确认清空所有调度日志数据项？')
    .then(() => cleanJobLog())
    .then(() => {
      getList()
      modal.msgSuccess('清空成功')
    })
    .catch(() => {
      // 用户取消或请求失败，无需额外处理
    })
}

function handleExport(): void {
  download(
    'monitor/jobLog/export',
    {
      ...queryParams.value,
    },
    `log_${Date.now()}.xlsx`
  )
}

function handleClose(): void {
  tab.closeOpenPage({ path: '/monitor/job' })
}

function firstParam(raw: unknown): string | undefined {
  if (Array.isArray(raw)) {
    const first: unknown = raw[0]
    if (typeof first === 'string' || typeof first === 'number') {
      return String(first)
    }
    return undefined
  }
  if (typeof raw === 'string' || typeof raw === 'number') {
    return String(raw)
  }
  return undefined
}

async function initJobInfo(): Promise<void> {
  const jobIdParam = firstParam(route.params.jobId ?? route.query.jobId)
  if (jobIdParam === undefined || jobIdParam === '' || jobIdParam === '0') {
    getList()
    return
  }
  try {
    const response = await getJob(jobIdParam)
    queryParams.value.jobName = response.data?.jobName
    queryParams.value.jobGroup = response.data?.jobGroup
  } catch (error: unknown) {
    console.error('获取定时任务信息失败', error)
  }
  getList()
}

onMounted(() => {
  void loadDict()
  void initJobInfo()
})
</script>

<style scoped lang="scss">
.monitor-job-log-page {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-gap);
}

.monitor-job-log-page__query {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
}

.monitor-job-log-page__query :deep(.el-form-item) {
  margin-bottom: 8px;
  margin-right: 0;
}

.monitor-job-log-page__toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}
</style>
