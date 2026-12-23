<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { vLoading } from 'element-plus'
import { Copy, Download, Plus, RefreshCw } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import Pagination from '@/components/Pagination/index.vue'
import {
  applyGcpItemBudget,
  bindGcpItemsBilling,
  createGcpTask,
  delGcpTask,
  downloadGcpItemJson,
  exportGcpAuthScripts,
  exportGcpTaskManifest,
  exportGcpTaskZip,
  getGcpItemKeyJson,
  getGcpSubjectOptions,
  listGcpBilling,
  listGcpItems,
  listGcpTask,
  precheckGcpItem,
  retryGcpItem,
  retryGcpTaskFailed,
  revokeGcpItemKey,
  verifyGcpBatch,
  verifyGcpItem,
  type GcpBillingAccount,
  type GcpItemKeyJson,
  type GcpSubject,
  type GcpTask,
  type GcpTaskCreatePayload,
  type GcpTaskItem,
  type GcpTaskItemQuery,
  type GcpTaskQuery,
} from '@/api/monitor/gcp'
import modal from '@/utils/modal'

defineOptions({ name: 'GcpProvisionTask' })

interface SubjectSelectOption {
  value: number
  label: string
}

interface BillingSelectOption {
  value: number
  label: string
  disabled: boolean
}

function createDefaultCreateForm(): GcpTaskCreatePayload {
  return {
    subjectId: undefined,
    billingAccountId: undefined,
    parentResource: undefined,
    projectPrefix: 'corp-gemini',
    targetCount: 5,
    enableApis: '["iam.googleapis.com","aiplatform.googleapis.com"]',
    saNamePrefix: 'vertex-gemini-runner',
    grantRole: 'roles/aiplatform.user',
    autoVerify: 1,
    verifyModel: 'gemini-3.8-flash',
    verifyLocation: 'global',
    authMode: 'JSON_KEY',
    createKey: 1,
    precheckVerify: 1,
    budgetEnabled: 0,
    budgetAmount: undefined,
    budgetCurrency: 'USD',
    budgetThresholds: '50,90,100',
    keyValidityDays: 90,
  }
}

const subjectOptions = ref<GcpSubject[]>([])
const billingOptions = ref<GcpBillingAccount[]>([])
const billingLoading = ref(false)

const taskLoading = ref(false)
const taskList = ref<GcpTask[]>([])
const taskTotal = ref(0)
const taskQuery = reactive<GcpTaskQuery>({
  pageNum: 1,
  pageSize: 10,
  subjectId: undefined,
  taskStatus: undefined,
})
const selectedTask = ref<GcpTask | null>(null)

const itemLoading = ref(false)
const itemList = ref<GcpTaskItem[]>([])
const itemTotal = ref(0)
const selectedItems = ref<GcpTaskItem[]>([])
const itemQuery = reactive<GcpTaskItemQuery>({
  pageNum: 1,
  pageSize: 20,
  taskId: undefined,
})

const createOpen = ref(false)
const submitting = ref(false)
const createFormRef = ref<FormInstance>()
const createForm = ref<GcpTaskCreatePayload>(createDefaultCreateForm())

const previewOpen = ref(false)
const previewData = ref<GcpItemKeyJson>({
  projectId: '',
  saEmail: '',
  json: '',
})

let pollTimer: ReturnType<typeof setInterval> | null = null

const subjectSelectOptions = computed<SubjectSelectOption[]>(() =>
  subjectOptions.value
    .filter((s): s is GcpSubject & { id: number } => typeof s.id === 'number')
    .map((s) => ({
      value: s.id,
      label: (s.subjectName ?? '') + ' (' + (s.parentResource || '无Org') + ')',
    }))
)

function mapBillingSelectOptions(list: GcpBillingAccount[]): BillingSelectOption[] {
  return list
    .filter((b): b is GcpBillingAccount & { id: number } => typeof b.id === 'number')
    .map((b) => ({
      value: b.id,
      label:
        (b.displayName ?? '') +
        ' (' +
        (b.billingAccountId ?? '') +
        ') 已绑 ' +
        (b.linkedCount ?? 0) +
        ((b.maxProjectLimit ?? 0) > 0 ? '/' + b.maxProjectLimit : ''),
      disabled: b.isOpen !== 1 || b.status !== '0',
    }))
}

const billingSelectOptions = computed<BillingSelectOption[]>(() =>
  mapBillingSelectOptions(billingOptions.value)
)

const selectedSubjectInfo = computed<GcpSubject | null>(() => {
  return subjectOptions.value.find((s) => s.id === createForm.value.subjectId) ?? null
})

const createRules: FormRules = {
  subjectId: [{ required: true, message: '请选择企业主体', trigger: 'change' }],
  projectPrefix: [
    { required: true, message: '请输入项目ID前缀', trigger: 'blur' },
    {
      pattern: /^[a-z][a-z0-9-]{1,15}$/,
      message: '须以小写字母开头，仅含小写字母/数字/连字符(2-16位)',
      trigger: 'blur',
    },
  ],
  targetCount: [{ required: true, message: '请输入创建数量', trigger: 'blur' }],
}

function loadSubjectOptions(): Promise<void> {
  return getGcpSubjectOptions()
    .then((res) => {
      subjectOptions.value = res.data ?? []
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 获取企业主体选项失败', error)
    })
}

function stopPolling(): void {
  if (pollTimer !== null) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

function syncPollingState(): void {
  const hasRunning = taskList.value.some(
    (t) => t.taskStatus === 'RUNNING' || t.taskStatus === 'PENDING'
  )
  if (hasRunning && pollTimer === null) {
    pollTimer = setInterval(() => {
      void getTaskList()
      if (selectedTask.value) {
        void getItemList()
      }
    }, 4000)
  } else if (!hasRunning) {
    stopPolling()
  }
}

function getTaskList(): Promise<void> {
  taskLoading.value = true
  return listGcpTask(taskQuery)
    .then((res) => {
      taskList.value = res.rows ?? []
      taskTotal.value = res.total ?? 0
      if (selectedTask.value) {
        const currentId = selectedTask.value.id
        const updated = taskList.value.find((t) => t.id === currentId)
        if (updated) {
          selectedTask.value = updated
        }
      } else if (taskList.value.length > 0) {
        handleSelectTask(taskList.value[0] ?? null)
      }
      syncPollingState()
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 获取批量任务列表失败', error)
    })
    .finally(() => {
      taskLoading.value = false
    })
}

function handleSelectTask(row: GcpTask | null): void {
  if (!row) return
  selectedTask.value = row
  itemQuery.taskId = row.id
  itemQuery.pageNum = 1
  selectedItems.value = []
  void getItemList()
}

function handleItemSelectionChange(selection: GcpTaskItem[]): void {
  selectedItems.value = selection
}

function getItemList(): Promise<void> {
  if (!selectedTask.value) return Promise.resolve()
  itemLoading.value = true
  return listGcpItems(itemQuery)
    .then((res) => {
      itemList.value = res.rows ?? []
      itemTotal.value = res.total ?? 0
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 获取项目明细失败', error)
    })
    .finally(() => {
      itemLoading.value = false
    })
}

function openCreateDialog(): void {
  void loadSubjectOptions()
  billingOptions.value = []
  billingLoading.value = false
  createForm.value = createDefaultCreateForm()
  createOpen.value = true
  void nextTick(() => {
    createFormRef.value?.clearValidate()
  })
}

function handleSubjectChange(subjectId: number | string | undefined): void {
  createForm.value.billingAccountId = undefined
  if (!subjectId) {
    billingOptions.value = []
    billingLoading.value = false
    return
  }
  billingLoading.value = true
  listGcpBilling({ subjectId })
    .then((res) => {
      if (createForm.value.subjectId === subjectId) {
        billingOptions.value = res.data ?? []
      }
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 获取结算单列表失败', error)
    })
    .finally(() => {
      if (createForm.value.subjectId === subjectId) {
        billingLoading.value = false
      }
    })
}

async function submitCreateTask(): Promise<void> {
  if (!createFormRef.value) return
  try {
    await createFormRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    const res = await createGcpTask(createForm.value)
    createOpen.value = false
    modal.msgSuccess('批量开通任务已发起，后台异步执行中')
    selectedTask.value = res.data ?? null
    void getTaskList()
    if (res.data && res.data.id) {
      itemQuery.taskId = res.data.id
      void getItemList()
    }
  } catch (error) {
    console.warn('[monitor/gcp/task] 发起批量开通任务失败', error)
  } finally {
    submitting.value = false
  }
}

function handleRetryFailed(row: GcpTask): void {
  if (row.id === undefined) return
  const taskId = row.id
  retryGcpTaskFailed(taskId)
    .then(() => {
      modal.msgSuccess('已提交失败项断点续跑')
      void getTaskList()
      if (selectedTask.value && selectedTask.value.id === taskId) {
        void getItemList()
      }
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 续跑失败项失败', error)
    })
}

function handleRetryItem(row: GcpTaskItem): void {
  if (row.id === undefined) return
  retryGcpItem(row.id)
    .then(() => {
      modal.msgSuccess('已提交单项目断点续跑')
      void getTaskList()
      void getItemList()
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 单项目断点续跑失败', error)
    })
}

function handleVerifyItem(row: GcpTaskItem): void {
  if (row.id === undefined) return
  modal.loading('正在调用 Vertex Gemini 验证连通性...')
  verifyGcpItem(row.id)
    .then((res) => {
      modal.closeLoading()
      const updated = res.data ?? {}
      modal.msg(
        updated.verifyStatus === 'PASS'
          ? '验收通过：' + (updated.verifyMsg ?? '')
          : '验收未通过：' + (updated.verifyMsg ?? '')
      )
      void getItemList()
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 验收项目失败', error)
      modal.closeLoading()
    })
}

function handlePreviewJson(row: GcpTaskItem): void {
  if (row.id === undefined) return
  getGcpItemKeyJson(row.id)
    .then((res) => {
      const data: GcpItemKeyJson = { ...(res.data ?? {}) }
      if (typeof data.json === 'string') {
        try {
          data.json = JSON.stringify(JSON.parse(data.json) as unknown, null, 2)
        } catch {
          // keep raw
        }
      }
      previewData.value = data
      previewOpen.value = true
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 获取 SA 密钥 JSON 失败', error)
    })
}

function copyPreviewJson(): void {
  const json = previewData.value.json ?? ''
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard
      .writeText(json)
      .then(() => {
        modal.msgSuccess('JSON 已复制到剪贴板')
      })
      .catch((error) => {
        console.warn('[monitor/gcp/task] 复制 JSON 失败', error)
        modal.msgError('复制失败，请手动复制')
      })
  } else {
    modal.msgWarning('当前浏览器不支持剪贴板 API，请手动复制')
  }
}

function handleDownloadItemJson(row: GcpTaskItem): void {
  if (row.id === undefined) return
  void downloadGcpItemJson(row.id, row.projectId)
}

function handleExportZip(): void {
  if (!selectedTask.value || selectedTask.value.id === undefined) return
  void exportGcpTaskZip(selectedTask.value.id, selectedTask.value.taskNo)
}

function handleExportManifest(): void {
  if (!selectedTask.value || selectedTask.value.id === undefined) return
  void exportGcpTaskManifest(selectedTask.value.id, selectedTask.value.taskNo)
}

function handleExportAuthScripts(): void {
  if (!selectedTask.value || selectedTask.value.id === undefined) return
  void exportGcpAuthScripts(selectedTask.value.id, selectedTask.value.taskNo)
}

function handleVerifyBatch(): void {
  if (!selectedTask.value || selectedTask.value.id === undefined) return
  const taskId = selectedTask.value.id
  const ids = selectedItems.value.map((i) => i.id).filter((id): id is number => typeof id === 'number')
  const scopeText = ids.length > 0 ? '选中的 ' + ids.length + ' 个项目' : '整批全部项目'
  modal
    .confirm('将对' + scopeText + '调用 Vertex 验收，项目较多时耗时较长，是否继续？')
    .then(() => {
      modal.loading('正在批量验收，请稍候...')
      return verifyGcpBatch(taskId, ids.length > 0 ? ids : undefined)
        .then((res) => {
          modal.closeLoading()
          const data = res.data ?? {}
          modal
            .alert(
              '通过 ' + (data.passCount ?? 0) + ' 个，失败 ' + (data.failCount ?? 0) + ' 个，跳过 ' + (data.skippedCount ?? 0) + ' 个',
              '批量验收结果',
              { type: (data.failCount as number) > 0 ? 'warning' : 'success' }
            )
            .catch(() => {
              // 关闭弹窗时忽略取消异常
            })
          void getItemList()
          void getTaskList()
        })
        .catch((error) => {
          console.warn('[monitor/gcp/task] 批量验收失败', error)
          modal.closeLoading()
        })
    })
    .catch(() => {
      // 取消操作
    })
}

function handlePrecheck(row: GcpTaskItem): void {
  if (row.id === undefined) return
  modal.loading('正在校验结算账号与 Vertex API 启用状态...')
  precheckGcpItem(row.id)
    .then((res) => {
      modal.closeLoading()
      const data = res.data ?? {}
      modal
        .alert(String(data.message ?? '校验完成'), data.passed ? '前置校验通过' : '前置校验未通过', {
          type: data.passed ? 'success' : 'warning',
        })
        .catch(() => {
          // 忽略关闭
        })
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 前置校验失败', error)
      modal.closeLoading()
    })
}

function handleRevokeKey(row: GcpTaskItem): void {
  if (row.id === undefined) return
  modal
    .confirm(
      '将吊销项目 ' + (row.projectId ?? '') + ' 的 SA 密钥 JSON，并尝试删除 GCP 云端密钥。此操作不可恢复，是否继续？'
    )
    .then(() => {
      if (row.id === undefined) return
      const itemId = row.id
      modal.loading('正在吊销密钥...')
      return revokeGcpItemKey(itemId)
        .then(() => {
          modal.closeLoading()
          modal.msgSuccess('密钥已吊销')
          void getItemList()
        })
        .catch((error) => {
          console.warn('[monitor/gcp/task] 吊销密钥失败', error)
          modal.closeLoading()
        })
    })
    .catch(() => {
      // 取消操作
    })
}

const budgetOpen = ref(false)
const budgetSubmitting = ref(false)
const budgetTarget = ref<GcpTaskItem | null>(null)
const budgetForm = reactive({
  amount: '',
  currency: 'USD',
  thresholds: '50,90,100',
})

const bindBillingOpen = ref(false)
const bindBillingSubmitting = ref(false)
const bindBillingLoading = ref(false)
const bindBillingOptions = ref<GcpBillingAccount[]>([])
const bindBillingItemIds = ref<number[]>([])
const bindBillingForm = reactive<{ billingAccountId?: number }>({
  billingAccountId: undefined,
})
const bindBillingSelectOptions = computed<BillingSelectOption[]>(() =>
  mapBillingSelectOptions(bindBillingOptions.value)
)

function openBindBillingDialog(): void {
  if (!selectedTask.value || selectedTask.value.id === undefined) return
  const ids = selectedItems.value
    .map((i) => i.id)
    .filter((id): id is number => typeof id === 'number')
  if (ids.length === 0) {
    modal.msgWarning('请先在项目明细中勾选需要绑定结算单的项目')
    return
  }
  const subjectId = selectedTask.value.subjectId
  if (subjectId === undefined) {
    modal.msgWarning('当前批次缺少企业主体信息')
    return
  }
  bindBillingItemIds.value = ids
  bindBillingForm.billingAccountId = undefined
  bindBillingOptions.value = []
  bindBillingOpen.value = true
  bindBillingLoading.value = true
  listGcpBilling({ subjectId })
    .then((res) => {
      bindBillingOptions.value = res.data ?? []
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 获取结算单列表失败', error)
    })
    .finally(() => {
      bindBillingLoading.value = false
    })
}

function submitBindBilling(): void {
  if (!selectedTask.value || selectedTask.value.id === undefined) return
  if (bindBillingForm.billingAccountId === undefined) {
    modal.msgWarning('请选择要绑定的结算单')
    return
  }
  const taskId = selectedTask.value.id
  const billingAccountId = bindBillingForm.billingAccountId
  const itemIds = [...bindBillingItemIds.value]
  bindBillingSubmitting.value = true
  bindGcpItemsBilling(taskId, { itemIds, billingAccountId })
    .then((res) => {
      const data = res.data ?? {}
      const successCount = Number(data.successCount ?? 0)
      const failCount = Number(data.failCount ?? 0)
      const skippedCount = Number(data.skippedCount ?? 0)
      bindBillingOpen.value = false
      if (failCount > 0) {
        const failures = Array.isArray(data.failures)
          ? (data.failures as Array<{ itemId?: number; projectId?: string; message?: string }>)
          : []
        const detail = failures
          .slice(0, 5)
          .map((f) => (f.projectId || f.itemId || '') + ': ' + (f.message || '绑定失败'))
          .join('\n')
        modal
          .alert(
            '成功 ' +
              successCount +
              ' 个，失败 ' +
              failCount +
              ' 个' +
              (skippedCount > 0 ? '，跳过已绑定 ' + skippedCount + ' 个' : '') +
              (detail ? '\n' + detail : ''),
            '批量绑定结算单结果',
            { type: 'warning' }
          )
          .catch(() => {
            // 忽略关闭
          })
      } else {
        modal.msgSuccess(
          '结算单绑定成功 ' +
            successCount +
            ' 个项目' +
            (skippedCount > 0 ? '，跳过已绑定 ' + skippedCount + ' 个' : '')
        )
      }
      void getItemList()
      void getTaskList()
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 批量绑定结算单失败', error)
    })
    .finally(() => {
      bindBillingSubmitting.value = false
    })
}

function openBudgetDialog(row: GcpTaskItem): void {
  budgetTarget.value = row
  budgetForm.amount = ''
  budgetForm.currency = 'USD'
  budgetForm.thresholds = '50,90,100'
  budgetOpen.value = true
}

function submitBudget(): void {
  if (!budgetTarget.value || budgetTarget.value.id === undefined) return
  if (!budgetForm.amount || Number(budgetForm.amount) <= 0) {
    modal.msgWarning('请填写大于 0 的预算金额')
    return
  }
  budgetSubmitting.value = true
  applyGcpItemBudget(budgetTarget.value.id, {
    amount: budgetForm.amount,
    currency: budgetForm.currency,
    thresholds: budgetForm.thresholds,
  })
    .then(() => {
      modal.msgSuccess('预算告警已配置')
      budgetOpen.value = false
    })
    .catch((error) => {
      console.warn('[monitor/gcp/task] 配置预算失败', error)
    })
    .finally(() => {
      budgetSubmitting.value = false
    })
}

function handleDeleteTask(row: GcpTask): void {
  if (row.id === undefined) return
  const taskId = row.id
  modal
    .confirm('确认删除批次任务 ' + (row.taskNo ?? '') + ' 及其项目记录吗？（不会删除 GCP 云上已创建的项目）')
    .then(() => delGcpTask(taskId))
    .then(() => {
      if (selectedTask.value && selectedTask.value.id === taskId) {
        selectedTask.value = null
        itemList.value = []
      }
      void getTaskList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function taskTagType(status?: string): 'success' | 'warning' | 'danger' | 'primary' {
  if (status === 'DONE') return 'success'
  if (status === 'RUNNING' || status === 'PENDING') return 'primary'
  if (status === 'PARTIAL_FAIL') return 'warning'
  if (status === 'INTERRUPTED') return 'warning'
  return 'danger'
}

function taskStatusLabel(status?: string): string {
  const map: Record<string, string> = {
    PENDING: '排队中',
    RUNNING: '执行中',
    DONE: '已完成',
    PARTIAL_FAIL: '部分失败',
    FAILED: '失败',
    INTERRUPTED: '已中断',
  }
  if (status && map[status]) {
    return map[status]
  }
  return status || ''
}

function authModeLabel(mode?: string): string {
  const map: Record<string, string> = {
    JSON_KEY: 'JSON密钥',
    ADC: 'ADC',
    WIF: '工作负载身份',
  }
  if (mode && map[mode]) {
    return map[mode]
  }
  return mode || 'JSON密钥'
}

function keyStatusTagType(status?: string): 'success' | 'danger' | 'info' | 'warning' {
  if (status === 'ACTIVE') return 'success'
  if (status === 'REVOKED') return 'danger'
  if (status === 'NONE') return 'info'
  return 'warning'
}

function stepTagType(step?: string): 'success' | 'danger' | 'info' | 'primary' {
  if (step === 'SUCCESS') return 'success'
  if (step === 'FAILED') return 'danger'
  if (step === 'INIT') return 'info'
  return 'primary'
}

function stepLabel(step?: string): string {
  const map: Record<string, string> = {
    INIT: '初始化',
    PROJECT_CREATED: '已建项目',
    BILLING_LINKED: '已绑结算',
    API_ENABLED: '已开API',
    SA_CREATED: '已建SA',
    KEY_CREATED: '已出Key',
    SUCCESS: '已完成',
    FAILED: '失败',
  }
  if (step && map[step]) {
    return map[step]
  }
  return step || ''
}

function verifyTagType(status?: string): 'success' | 'danger' | 'info' | 'warning' {
  if (status === 'PASS') return 'success'
  if (status === 'FAIL') return 'danger'
  if (status === 'SKIPPED') return 'info'
  return 'warning'
}

onMounted(() => {
  void loadSubjectOptions()
  void getTaskList()
})

onBeforeUnmount(() => {
  stopPolling()
})
</script>

<template>
  <div class="page-container gcp-task-page">
    <AppPageHeader
      eyebrow="GCP"
      title="批量开通任务"
      description="发起 GCP 项目批量开通、查看项目明细与 SA 密钥 JSON 产物。"
    />

    <el-row :gutter="16" class="task-layout">
      <el-col :xs="24" :lg="10" class="task-layout__left">
        <AppCard class="task-panel" padding="sm">
          <div class="panel-header">
            <span class="panel-header__title">批量开通批次</span>
            <div class="panel-header__actions">
              <AppButton
                v-hasPermi="['monitor:gcp:task:add']"
                variant="primary"
                size="sm"
                @click="openCreateDialog"
              >
                <template #icon><Plus :size="14" /></template>
                发起批量开通
              </AppButton>
              <AppButton variant="secondary" size="sm" @click="getTaskList">
                <template #icon><RefreshCw :size="14" /></template>
                刷新
              </AppButton>
            </div>
          </div>

          <el-form :model="taskQuery" :inline="true" class="task-filter">
            <el-form-item>
              <el-select
                v-model="taskQuery.subjectId"
                placeholder="按主体筛选"
                clearable
                class="task-filter__subject"
                @change="getTaskList"
              >
                <el-option
                  v-for="s in subjectSelectOptions"
                  :key="s.value"
                  :label="s.label"
                  :value="s.value"
                />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-select
                v-model="taskQuery.taskStatus"
                placeholder="任务状态"
                clearable
                class="task-filter__status"
                @change="getTaskList"
              >
                <el-option label="执行中" value="RUNNING" />
                <el-option label="全部完成" value="DONE" />
                <el-option label="部分失败" value="PARTIAL_FAIL" />
                <el-option label="失败" value="FAILED" />
                <el-option label="已中断" value="INTERRUPTED" />
              </el-select>
            </el-form-item>
          </el-form>

          <el-table
            v-loading="taskLoading"
            :data="taskList"
            highlight-current-row
            class="task-table"
            @current-change="handleSelectTask"
          >
            <el-table-column label="任务编号 / 主体" min-width="150">
              <template #default="scope">
                <div class="task-no">{{ scope.row.taskNo }}</div>
                <div class="task-sub">
                  {{ scope.row.subjectName || '-' }} · {{ scope.row.projectPrefix }} ·
                  {{ authModeLabel(scope.row.authMode) }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="进度" width="100" align="center">
              <template #default="scope">
                <span class="task-success">{{ scope.row.successCount }}</span>
                <span> / {{ scope.row.targetCount }}</span>
                <div v-if="scope.row.failCount > 0" class="task-fail">
                  失败 {{ scope.row.failCount }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90" align="center">
              <template #default="scope">
                <el-tag :type="taskTagType(scope.row.taskStatus)" size="small">{{
                  taskStatusLabel(scope.row.taskStatus)
                }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="95" align="center">
              <template #default="scope">
                <el-button
                  v-if="scope.row.failCount > 0 || scope.row.taskStatus === 'INTERRUPTED'"
                  v-hasPermi="['monitor:gcp:task:retry']"
                  link
                  type="primary"
                  size="small"
                  @click.stop="handleRetryFailed(scope.row)"
                >
                  续跑
                </el-button>
                <el-button
                  v-hasPermi="['monitor:gcp:task:remove']"
                  link
                  type="danger"
                  size="small"
                  @click.stop="handleDeleteTask(scope.row)"
                >
                  删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="table-pagination">
            <Pagination
              v-show="taskTotal > 0"
              v-model:page="taskQuery.pageNum"
              v-model:limit="taskQuery.pageSize"
              :total="taskTotal"
              layout="total, prev, pager, next"
              @pagination="getTaskList"
            />
          </div>
        </AppCard>
      </el-col>

      <el-col :xs="24" :lg="14" class="task-layout__right">
        <AppCard class="task-panel" padding="sm">
          <div class="panel-header panel-header--wrap">
            <div class="panel-header__title-group">
              <span class="panel-header__title">项目明细与 JSON 产物</span>
              <el-tag v-if="selectedTask" size="small" class="task-no-tag">{{
                selectedTask.taskNo
              }}</el-tag>
            </div>
            <div v-if="selectedTask" class="panel-header__actions">
              <AppButton
                v-hasPermi="['monitor:gcp:task:export']"
                variant="primary"
                size="sm"
                @click="handleExportZip"
              >
                <template #icon><Download :size="14" /></template>
                打包下载 ZIP
              </AppButton>
              <AppButton
                v-hasPermi="['monitor:gcp:task:export']"
                variant="secondary"
                size="sm"
                @click="handleExportManifest"
              >
                <template #icon><Copy :size="14" /></template>
                导出 Manifest JSON
              </AppButton>
              <AppButton
                v-hasPermi="['monitor:gcp:task:export']"
                variant="secondary"
                size="sm"
                @click="handleExportAuthScripts"
              >
                <template #icon><Download :size="14" /></template>
                导出认证脚本
              </AppButton>
              <AppButton
                v-hasPermi="['monitor:gcp:task:retry']"
                variant="secondary"
                size="sm"
                @click="handleVerifyBatch"
              >
                批量验收
              </AppButton>
              <AppButton
                v-hasPermi="['monitor:gcp:task:retry']"
                variant="secondary"
                size="sm"
                @click="openBindBillingDialog"
              >
                批量绑定结算单
              </AppButton>
              <AppButton variant="ghost" size="sm" @click="getItemList">
                <template #icon><RefreshCw :size="14" /></template>
                刷新
              </AppButton>
            </div>
          </div>

          <div v-if="!selectedTask" class="task-empty">
            请在左侧选择一个批次任务，或点击“发起批量开通”
          </div>

          <template v-else>
            <el-table
              v-loading="itemLoading"
              :data="itemList"
              border
              @selection-change="handleItemSelectionChange"
            >
              <el-table-column type="selection" width="42" align="center" />
              <el-table-column label="Project ID / Number" min-width="190">
                <template #default="scope">
                  <div class="project-id">{{ scope.row.projectId }}</div>
                  <div class="project-sub">
                    No: {{ scope.row.projectNumber || '-' }}
                    <span v-if="scope.row.billingAccountName">
                      · 结算:
                      {{ scope.row.billingAccountName.replace('billingAccounts/', '') }}
                    </span>
                    <span v-else class="billing-unbound"> · 未绑定结算单</span>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="流水线阶段" width="130" align="center">
                <template #default="scope">
                  <el-tag :type="stepTagType(scope.row.stepStatus)" size="small">{{
                    stepLabel(scope.row.stepStatus)
                  }}</el-tag>
                  <div v-if="scope.row.stepStatus === 'FAILED'" class="step-break">
                    断点: {{ stepLabel(scope.row.lastSuccessStep) }}
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="Vertex 验收" width="110" align="center">
                <template #default="scope">
                  <el-tooltip :content="scope.row.verifyMsg || '未验收'" placement="top">
                    <el-tag :type="verifyTagType(scope.row.verifyStatus)" size="small">{{
                      scope.row.verifyStatus
                    }}</el-tag>
                  </el-tooltip>
                  <div v-if="scope.row.verifyErrorType && scope.row.verifyErrorType !== 'NONE'" class="step-break">
                    {{ scope.row.verifyErrorType }}
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="密钥" width="120" align="center">
                <template #default="scope">
                  <el-tag :type="keyStatusTagType(scope.row.keyStatus)" size="small">
                    {{ scope.row.keyStatus || 'NONE' }}
                  </el-tag>
                  <el-tooltip
                    v-if="scope.row.keyExpireTime"
                    :content="'创建 ' + (scope.row.keyCreateTime || '-') + '，到期 ' + scope.row.keyExpireTime"
                    placement="top"
                  >
                    <div class="step-break">{{ (scope.row.keyExpireTime || '').slice(0, 10) }}</div>
                  </el-tooltip>
                </template>
              </el-table-column>
              <el-table-column
                label="错误信息"
                prop="errorMsg"
                min-width="150"
                show-overflow-tooltip
              />
              <el-table-column label="操作" width="260" align="center" fixed="right">
                <template #default="scope">
                  <el-button
                    v-if="scope.row.hasKeyJson"
                    v-hasPermi="['monitor:gcp:task:export']"
                    link
                    type="primary"
                    size="small"
                    @click="handlePreviewJson(scope.row)"
                  >
                    查看JSON
                  </el-button>
                  <el-button
                    v-if="scope.row.hasKeyJson"
                    v-hasPermi="['monitor:gcp:task:export']"
                    link
                    type="primary"
                    size="small"
                    @click="handleDownloadItemJson(scope.row)"
                  >
                    下载
                  </el-button>
                  <el-button
                    v-if="scope.row.hasKeyJson"
                    v-hasPermi="['monitor:gcp:task:retry']"
                    link
                    type="primary"
                    size="small"
                    @click="handleVerifyItem(scope.row)"
                  >
                    验收
                  </el-button>
                  <el-button
                    v-hasPermi="['monitor:gcp:task:query']"
                    link
                    type="primary"
                    size="small"
                    @click="handlePrecheck(scope.row)"
                  >
                    前置校验
                  </el-button>
                  <el-button
                    v-if="scope.row.projectNumber"
                    v-hasPermi="['monitor:gcp:task:retry']"
                    link
                    type="primary"
                    size="small"
                    @click="openBudgetDialog(scope.row)"
                  >
                    预算
                  </el-button>
                  <el-button
                    v-if="scope.row.keyStatus === 'ACTIVE'"
                    v-hasPermi="['monitor:gcp:task:retry']"
                    link
                    type="danger"
                    size="small"
                    @click="handleRevokeKey(scope.row)"
                  >
                    吊销
                  </el-button>
                  <el-button
                    v-if="scope.row.stepStatus === 'FAILED'"
                    v-hasPermi="['monitor:gcp:task:retry']"
                    link
                    type="warning"
                    size="small"
                    @click="handleRetryItem(scope.row)"
                  >
                    断点续跑
                  </el-button>
                </template>
              </el-table-column>
            </el-table>

            <div class="table-pagination">
              <Pagination
                v-show="itemTotal > 0"
                v-model:page="itemQuery.pageNum"
                v-model:limit="itemQuery.pageSize"
                :total="itemTotal"
                @pagination="getItemList"
              />
            </div>
          </template>
        </AppCard>
      </el-col>
    </el-row>

    <el-dialog v-model="createOpen" title="发起 GCP 批量开通任务" width="660px" append-to-body>
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="135px">
        <el-form-item label="企业主体" prop="subjectId">
          <el-select
            v-model="createForm.subjectId"
            placeholder="请选择企业主体"
            style="width: 100%"
            @change="handleSubjectChange"
          >
            <el-option
              v-for="s in subjectSelectOptions"
              :key="s.value"
              :label="s.label"
              :value="s.value"
            />
          </el-select>
          <div
            v-if="selectedSubjectInfo && selectedSubjectInfo.orgPolicyStatus === 'BLOCKED'"
            class="policy-warning"
          >
            注意：该主体密钥创建策略处于受限拦截(BLOCKED)，请先在“企业主体与结算单”页面点击“一键豁免”。
          </div>
        </el-form-item>

        <el-form-item label="绑定结算单（可选）" prop="billingAccountId">
          <el-select
            v-model="createForm.billingAccountId"
            placeholder="可留空，创建项目后手动绑定结算单"
            clearable
            :loading="billingLoading"
            style="width: 100%"
          >
            <el-option
              v-for="b in billingSelectOptions"
              :key="b.value"
              :label="b.label"
              :value="b.value"
              :disabled="b.disabled"
            />
          </el-select>
          <div
            v-if="createForm.subjectId && !billingLoading && billingOptions.length === 0"
            class="form-tip-inline"
          >
            该主体暂无可用结算单，可先创建项目，稍后在项目明细中勾选并手动绑定结算单。
          </div>
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="项目ID前缀" prop="projectPrefix">
              <el-input v-model="createForm.projectPrefix" placeholder="例如 corp-gemini" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="批量创建数量" prop="targetCount">
              <el-input-number
                v-model="createForm.targetCount"
                :min="1"
                :max="100"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="目标父级(可选)" prop="parentResource">
          <el-input
            v-model="createForm.parentResource"
            placeholder="留空默认使用主体的 Org/Folder，可填 folders/123456"
          />
        </el-form-item>

        <el-form-item label="启用 API 服务" prop="enableApis">
          <el-input
            v-model="createForm.enableApis"
            placeholder='JSON数组或逗号分隔，默认 ["iam.googleapis.com","aiplatform.googleapis.com"]'
          />
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="SA 名称前缀" prop="saNamePrefix">
              <el-input
                v-model="createForm.saNamePrefix"
                placeholder="默认 vertex-gemini-runner"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="授予项目角色" prop="grantRole">
              <el-input v-model="createForm.grantRole" placeholder="默认 roles/aiplatform.user" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="生成后自动验收">
              <el-switch
                v-model="createForm.autoVerify"
                :active-value="1"
                :inactive-value="0"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="验收模型" label-width="80px">
              <el-input
                v-model="createForm.verifyModel"
                placeholder="gemini-3.8-flash"
                :disabled="createForm.autoVerify !== 1"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="端点地区" label-width="80px">
              <el-input
                v-model="createForm.verifyLocation"
                placeholder="global"
                :disabled="createForm.autoVerify !== 1"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="认证方式" prop="authMode">
              <el-select v-model="createForm.authMode" style="width: 100%">
                <el-option label="JSON 密钥（默认）" value="JSON_KEY" />
                <el-option label="ADC（组织禁止建 Key 时）" value="ADC" />
                <el-option label="工作负载身份联合" value="WIF" />
              </el-select>
              <div v-if="createForm.authMode !== 'JSON_KEY'" class="policy-warning">
                该方式不创建 JSON 密钥，验收将标记为 SKIPPED，请按文档 07 章本地配置 ADC 或工作负载身份。
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="密钥有效期(天)">
              <el-input-number
                v-model="createForm.keyValidityDays"
                :min="0"
                :max="3650"
                :disabled="createForm.authMode !== 'JSON_KEY'"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="验收前置校验">
          <el-switch v-model="createForm.precheckVerify" :active-value="1" :inactive-value="0" />
          <span class="form-tip-inline">发提示词前先校验项目结算账号与 aiplatform API 启用状态</span>
        </el-form-item>

        <el-form-item label="预算告警">
          <el-switch v-model="createForm.budgetEnabled" :active-value="1" :inactive-value="0" />
          <span class="form-tip-inline">项目创建后自动配置预算与阈值告警（文档 04 章步骤 2）</span>
        </el-form-item>
        <el-row v-if="createForm.budgetEnabled === 1" :gutter="16">
          <el-col :span="8">
            <el-form-item label="预算金额" label-width="90px">
              <el-input v-model.number="createForm.budgetAmount" placeholder="例如 1000" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="币种" label-width="70px">
              <el-input v-model="createForm.budgetCurrency" placeholder="USD" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="阈值%" label-width="70px">
              <el-input v-model="createForm.budgetThresholds" placeholder="50,90,100" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="primary" size="sm" :loading="submitting" @click="submitCreateTask">
            立即发起
          </AppButton>
          <AppButton variant="secondary" size="sm" :disabled="submitting" @click="createOpen = false">
            取 消
          </AppButton>
        </div>
      </template>
    </el-dialog>

    <el-dialog
      v-model="budgetOpen"
      :title="'配置预算告警 - ' + (budgetTarget?.projectId ?? '')"
      width="520px"
      append-to-body
    >
      <el-form :model="budgetForm" label-width="110px">
        <el-form-item label="预算金额">
          <el-input v-model="budgetForm.amount" placeholder="例如 1000" />
        </el-form-item>
        <el-form-item label="币种">
          <el-input v-model="budgetForm.currency" placeholder="USD" />
        </el-form-item>
        <el-form-item label="告警阈值(%)">
          <el-input v-model="budgetForm.thresholds" placeholder="50,90,100" />
          <div class="form-tip-inline">
            文档 04 章建议配置 50%、90%、100% 实际用量告警，并明确接收人。
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="primary" size="sm" :loading="budgetSubmitting" @click="submitBudget">
            确 定
          </AppButton>
          <AppButton variant="secondary" size="sm" :disabled="budgetSubmitting" @click="budgetOpen = false">
            取 消
          </AppButton>
        </div>
      </template>
    </el-dialog>

    <el-dialog v-model="bindBillingOpen" title="批量绑定结算单" width="560px" append-to-body>
      <el-form label-width="100px">
        <el-form-item label="已选项目">
          <span>已选择 {{ bindBillingItemIds.length }} 个项目，仅对未绑定结算单的项目生效</span>
        </el-form-item>
        <el-form-item label="结算单">
          <el-select
            v-model="bindBillingForm.billingAccountId"
            placeholder="请选择要绑定的结算单"
            :loading="bindBillingLoading"
            style="width: 100%"
          >
            <el-option
              v-for="b in bindBillingSelectOptions"
              :key="b.value"
              :label="b.label"
              :value="b.value"
              :disabled="b.disabled"
            />
          </el-select>
          <div
            v-if="!bindBillingLoading && bindBillingOptions.length === 0"
            class="form-tip-inline"
          >
            该主体暂无可用的结算单，请先在“企业主体与结算单”页面同步或启用结算单。
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton
            variant="primary"
            size="sm"
            :loading="bindBillingSubmitting"
            @click="submitBindBilling"
          >
            确认绑定
          </AppButton>
          <AppButton
            variant="secondary"
            size="sm"
            :disabled="bindBillingSubmitting"
            @click="bindBillingOpen = false"
          >
            取 消
          </AppButton>
        </div>
      </template>
    </el-dialog>

    <el-dialog
      v-model="previewOpen"
      :title="'SA 密钥 JSON - ' + (previewData.projectId ?? '')"
      width="660px"
      append-to-body
    >
      <div class="preview-email">Service Account: {{ previewData.saEmail }}</div>
      <el-input
        v-model="previewData.json"
        type="textarea"
        :rows="16"
        readonly
        class="preview-json"
      />
      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="primary" size="sm" @click="copyPreviewJson">
            <template #icon><Copy :size="14" /></template>
            复制 JSON
          </AppButton>
          <AppButton variant="secondary" size="sm" @click="previewOpen = false">关 闭</AppButton>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.gcp-task-page {
  min-width: 0;
}

.task-layout {
  row-gap: 16px;
}

.task-panel {
  min-width: 0;
}

.panel-header {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 12px;
  margin-bottom: 12px;
  border-bottom: 1px solid var(--color-border-subtle);
}

.panel-header--wrap {
  flex-wrap: wrap;
}

.panel-header__title-group {
  display: flex;
  gap: 8px;
  align-items: center;
}

.panel-header__title {
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text);
}

.panel-header__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.task-no-tag {
  margin-left: 8px;
}

.task-filter {
  margin-bottom: 4px;

  :deep(.el-form-item) {
    margin-right: 8px;
    margin-bottom: 8px;
  }
}

.task-filter__subject {
  width: 150px;
}

.task-filter__status {
  width: 120px;
}

.task-table {
  width: 100%;
}

.task-no {
  font-weight: 600;
  color: var(--color-text);
}

.task-sub {
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

.task-success {
  font-weight: 600;
  color: var(--color-success);
}

.task-fail {
  font-size: var(--font-size-xs);
  color: var(--color-danger);
}

.task-empty {
  padding: 60px 0;
  color: var(--color-muted);
  text-align: center;
}

.project-id {
  font-family: monospace;
  font-weight: 600;
}

.project-sub {
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

.billing-unbound {
  color: var(--color-warning);
}

.step-break {
  margin-top: 4px;
  font-size: 11px;
  color: var(--color-muted);
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.policy-warning {
  margin-top: 4px;
  font-size: var(--font-size-xs);
  color: var(--color-danger);
}

.form-tip-inline {
  margin-left: 10px;
  font-size: var(--font-size-xs);
  line-height: 1.6;
  color: var(--color-muted);
}

.preview-email {
  margin-bottom: 10px;
  font-size: 13px;
  color: var(--color-text-secondary);
}

.preview-json :deep(.el-textarea__inner) {
  font-family: monospace;
}

.dialog-footer {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}

@media (max-width: 1200px) {
  .task-layout__left {
    margin-bottom: 16px;
  }
}
</style>
