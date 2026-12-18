<template>
  <div class="monitor-job-page">
    <AppPageHeader title="定时任务" description="管理调度任务的执行配置与运行状态" />

    <AppCard padding="sm">
      <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="monitor-job-page__query">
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
        <el-form-item label="任务状态" prop="status">
          <el-select v-model="queryParams.status" placeholder="请选择任务状态" clearable style="width: 200px">
            <el-option
              v-for="item in dict.sys_job_status"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <div class="query-form-actions">
            <AppButton variant="primary" size="sm" :loading="loading" @click="handleQuery">
              <template #icon><Search :size="14" /></template>
              搜索
            </AppButton>
            <AppButton variant="secondary" size="sm" @click="resetQuery">重置</AppButton>
          </div>
        </el-form-item>
      </el-form>
    </AppCard>

    <AppCard padding="sm" class="monitor-job-page__table-card">
      <div class="monitor-job-page__toolbar">
        <AppButton v-hasPermi="['monitor:job:add']" variant="primary" size="sm" @click="handleAdd">
          <template #icon><Plus :size="14" /></template>
          新增
        </AppButton>
        <AppButton
          v-hasPermi="['monitor:job:edit']"
          variant="secondary"
          size="sm"
          :disabled="single"
          @click="handleUpdate()"
        >
          <template #icon><Pencil :size="14" /></template>
          修改
        </AppButton>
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
        <AppButton v-hasPermi="['monitor:job:export']" variant="ghost" size="sm" @click="handleExport">
          <template #icon><Download :size="14" /></template>
          导出
        </AppButton>
        <AppButton v-hasPermi="['monitor:job:query']" variant="ghost" size="sm" @click="handleJobLog()">
          <template #icon><ScrollText :size="14" /></template>
          日志
        </AppButton>
      </div>

      <el-table v-loading="loading" :data="jobList" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" align="center" />
        <el-table-column label="任务编号" align="center" prop="jobId" width="100" />
        <el-table-column label="任务名称" align="center" prop="jobName" :show-overflow-tooltip="true">
          <template #default="scope">
            <a class="monitor-job-page__link" @click="handleView(scope.row)">{{ scope.row.jobName }}</a>
          </template>
        </el-table-column>
        <el-table-column label="任务组名" align="center" prop="jobGroup">
          <template #default="scope">
            <DictTag :options="dict.sys_job_group" :value="scope.row.jobGroup" />
          </template>
        </el-table-column>
        <el-table-column label="调用目标字符串" align="center" prop="invokeTarget" :show-overflow-tooltip="true" />
        <el-table-column
          label="cron执行表达式"
          align="center"
          prop="cronExpression"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="状态" align="center" width="100">
          <template #default="scope">
            <el-switch
              v-model="scope.row.status"
              active-value="0"
              inactive-value="1"
              @change="handleStatusChange(scope.row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="200" class-name="small-padding fixed-width">
          <template #default="scope">
            <el-button
              v-hasPermi="['monitor:job:edit']"
              link
              type="primary"
              size="small"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['monitor:job:remove']"
              link
              type="danger"
              size="small"
              @click="handleDelete(scope.row)"
            >
              删除
            </el-button>
            <el-dropdown
              v-hasPermi="['monitor:job:changeStatus', 'monitor:job:query']"
              size="small"
              class="monitor-job-page__more"
              @command="(command: string | number | object) => handleCommand(command, scope.row)"
            >
              <span class="monitor-job-page__more-link">更多<ChevronDown :size="14" /></span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-hasPermi="['monitor:job:changeStatus']" command="handleRun">
                    执行一次
                  </el-dropdown-item>
                  <el-dropdown-item v-hasPermi="['monitor:job:query']" command="handleJobLog">
                    调度日志
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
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

    <!-- 添加或修改定时任务对话框 -->
    <el-dialog v-model="open" :title="title" width="780px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="任务名称" prop="jobName">
              <el-input v-model="form.jobName" placeholder="请输入任务名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="任务分组" prop="jobGroup">
              <el-select v-model="form.jobGroup" placeholder="请选择任务分组" style="width: 100%">
                <el-option
                  v-for="item in dict.sys_job_group"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item prop="invokeTarget">
              <template #label>
                <span class="monitor-job-page__invoke-label">
                  调用方法
                  <el-tooltip placement="top">
                    <template #content>
                      <div>
                        Bean调用示例：ryTask.ryParams('ry')<br />
                        Class类调用示例：com.ruoyi.quartz.task.RyTask.ryParams('ry')<br />
                        参数说明：支持字符串，布尔类型，长整型，浮点型，整型
                      </div>
                    </template>
                    <span class="monitor-job-page__tip-icon">?</span>
                  </el-tooltip>
                </span>
              </template>
              <el-input v-model="form.invokeTarget" placeholder="请输入调用目标字符串" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="cron表达式" prop="cronExpression">
              <el-input v-model="form.cronExpression" placeholder="请输入cron执行表达式">
                <template #append>
                  <el-button type="primary" @click="handleShowCron">
                    生成表达式
                    <Clock :size="14" class="monitor-job-page__cron-icon" />
                  </el-button>
                </template>
              </el-input>
            </el-form-item>
          </el-col>
          <el-col v-if="form.jobId !== undefined" :span="24">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio
                  v-for="item in dict.sys_job_status"
                  :key="item.value"
                  :value="item.value"
                >
                  {{ item.label }}
                </el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="执行策略" prop="misfirePolicy">
              <el-radio-group v-model="form.misfirePolicy" size="small">
                <el-radio-button value="1">立即执行</el-radio-button>
                <el-radio-button value="2">执行一次</el-radio-button>
                <el-radio-button value="3">放弃执行</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否并发" prop="concurrent">
              <el-radio-group v-model="form.concurrent" size="small">
                <el-radio-button value="0">允许</el-radio-button>
                <el-radio-button value="1">禁止</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="monitor-job-page__dialog-footer">
          <AppButton variant="primary" :loading="submitting" @click="submitForm">确 定</AppButton>
          <AppButton variant="ghost" @click="cancel">取 消</AppButton>
        </div>
      </template>
    </el-dialog>

    <!-- 添加或修改定时任务对话框（Cron表达式生成器） -->
    <el-dialog v-model="openCron" title="Cron表达式生成器" append-to-body destroy-on-close>
      <Crontab
        :expression="expression"
        @hide="openCron = false"
        @fill="crontabFill"
      />
    </el-dialog>

    <!-- 任务详情 -->
    <JobDetail v-model:visible="openView" :row="form" type="job" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { ChevronDown, Clock, Download, Pencil, Plus, Search, ScrollText, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import Crontab from '@/components/Crontab/index.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import { addJob, changeJobStatus, delJob, getJob, listJob, runJob, updateJob, type Job } from '@/api/monitor/job'
import { download } from '@/utils/request'
import { useDict, type DictItem } from '@/composables/useDict'
import modal from '@/utils/modal'
import JobDetail from './detail.vue'

defineOptions({ name: 'MonitorJob' })

interface JobQuery extends Record<string, unknown> {
  jobId?: number
  jobName?: string
  jobGroup?: string
  status?: string
  pageNum: number
  pageSize: number
}

const router = useRouter()

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()
const loading = ref(false)
const submitting = ref(false)
const total = ref(0)
const jobList = ref<Job[]>([])
const ids = ref<number[]>([])
const single = ref(true)
const multiple = ref(true)
const open = ref(false)
const openCron = ref(false)
const openView = ref(false)
const title = ref('')
const expression = ref('')

const dict = reactive<{ sys_job_group: DictItem[]; sys_job_status: DictItem[] }>({
  sys_job_group: [],
  sys_job_status: [],
})

const queryParams = ref<JobQuery>({
  jobId: undefined,
  jobName: undefined,
  jobGroup: undefined,
  status: undefined,
  pageNum: 1,
  pageSize: 10,
})

function createDefaultForm(): Job {
  return {
    jobId: undefined,
    jobName: '',
    jobGroup: '',
    invokeTarget: '',
    cronExpression: '',
    misfirePolicy: '1',
    concurrent: '1',
    status: '0',
  }
}

const form = ref<Job>(createDefaultForm())

const rules: FormRules<Job> = {
  jobName: [{ required: true, message: '任务名称不能为空', trigger: 'blur' }],
  invokeTarget: [{ required: true, message: '调用目标字符串不能为空', trigger: 'blur' }],
  cronExpression: [{ required: true, message: 'cron执行表达式不能为空', trigger: 'blur' }],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_job_group', 'sys_job_status')
  dict.sys_job_group = result.sys_job_group.value
  dict.sys_job_status = result.sys_job_status.value
}

function getList(): void {
  loading.value = true
  listJob({ ...queryParams.value })
    .then((response) => {
      jobList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error: unknown) => {
      console.error('获取定时任务列表失败', error)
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
  queryParams.value.jobId = undefined
  queryParams.value.jobName = undefined
  queryParams.value.jobGroup = undefined
  queryParams.value.status = undefined
  queryParams.value.pageNum = 1
  getList()
}

function handleSelectionChange(selection: Job[]): void {
  ids.value = selection
    .map((item) => item.jobId)
    .filter((jobId): jobId is number => jobId !== undefined)
  single.value = ids.value.length !== 1
  multiple.value = ids.value.length === 0
}

function handleStatusChange(row: Job): void {
  const text = row.status === '0' ? '启用' : '停用'
  modal
    .confirm(`确认要"${text}""${row.jobName ?? ''}"任务吗？`)
    .then(() => changeJobStatus(row.jobId, row.status))
    .then(() => {
      modal.msgSuccess(text + '成功')
    })
    .catch(() => {
      row.status = row.status === '0' ? '1' : '0'
    })
}

function resetFormState(): void {
  form.value = createDefaultForm()
  formRef.value?.resetFields()
}

function cancel(): void {
  open.value = false
  resetFormState()
}

function handleAdd(): void {
  resetFormState()
  open.value = true
  title.value = '添加任务'
}

function handleUpdate(row?: Job): void {
  resetFormState()
  const jobId = row?.jobId ?? ids.value[0]
  if (jobId === undefined) {
    return
  }
  getJob(jobId)
    .then((response) => {
      form.value = response.data ?? createDefaultForm()
      open.value = true
      title.value = '修改任务'
    })
    .catch((error: unknown) => {
      console.error('获取定时任务详情失败', error)
    })
}

function submitForm(): void {
  if (!formRef.value) {
    return
  }
  formRef.value.validate((valid: boolean) => {
    if (!valid) {
      return
    }
    submitting.value = true
    const request = form.value.jobId ? updateJob(form.value) : addJob(form.value)
    request
      .then(() => {
        modal.msgSuccess(form.value.jobId ? '修改成功' : '新增成功')
        open.value = false
        getList()
      })
      .catch((error: unknown) => {
        console.error('保存定时任务失败', error)
      })
      .finally(() => {
        submitting.value = false
      })
  })
}

function handleDelete(row?: Job): void {
  const jobIds = row?.jobId ?? ids.value
  modal
    .confirm('是否确认删除定时任务编号为"' + String(jobIds) + '"的数据项？')
    .then(() => delJob(jobIds))
    .then(() => {
      getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 用户取消或请求失败，无需额外处理
    })
}

function handleExport(): void {
  download(
    'monitor/job/export',
    {
      ...queryParams.value,
    },
    `job_${Date.now()}.xlsx`
  )
}

function handleJobLog(row?: Job): void {
  const jobId = row?.jobId ?? 0
  void router.push('/monitor/job-log/index/' + jobId)
}

function handleCommand(command: string | number | object, row: Job): void {
  if (command === 'handleRun') {
    handleRun(row)
    return
  }
  if (command === 'handleView') {
    handleView(row)
    return
  }
  if (command === 'handleJobLog') {
    handleJobLog(row)
  }
}

function handleRun(row: Job): void {
  modal
    .confirm('确认要立即执行一次"' + (row.jobName ?? '') + '"任务吗？')
    .then(() => runJob(row.jobId, row.jobGroup))
    .then(() => {
      modal.msgSuccess('执行成功')
    })
    .catch(() => {
      // 用户取消或请求失败，无需额外处理
    })
}

function handleView(row: Job): void {
  form.value = { ...row }
  openView.value = true
}

function handleShowCron(): void {
  expression.value = form.value.cronExpression ?? ''
  openCron.value = true
}

function crontabFill(value: string): void {
  form.value.cronExpression = value
}

onMounted(() => {
  void loadDict()
  getList()
})
</script>

<style scoped lang="scss">
.monitor-job-page {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-gap);
}

.monitor-job-page__query {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
}

.monitor-job-page__query :deep(.el-form-item) {
  margin-bottom: 8px;
  margin-right: 0;
}

.query-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.monitor-job-page__toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.monitor-job-page__link {
  color: var(--color-primary);
  cursor: pointer;
}

.monitor-job-page__invoke-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.monitor-job-page__tip-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 14px;
  height: 14px;
  font-size: 11px;
  line-height: 1;
  color: var(--color-text-secondary, #909399);
  border: 1px solid var(--color-text-secondary, #909399);
  border-radius: 50%;
  cursor: pointer;
}

.monitor-job-page__more {
  vertical-align: middle;
}

.monitor-job-page__more-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  margin-left: 12px;
  color: var(--color-primary);
  font-size: var(--font-size-sm);
  cursor: pointer;
}

.monitor-job-page__cron-icon {
  margin-left: 4px;
  vertical-align: middle;
}

.monitor-job-page__dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
