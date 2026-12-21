<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { vLoading } from 'element-plus'
import {
  CreditCard,
  LockOpen,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  ShieldCheck,
  Trash2,
  Upload,
} from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import {
  acceptGcpBilling,
  addManualGcpBilling,
  addGcpSubject,
  checkGcpSubjectConnectivity,
  checkGcpOrgPolicy,
  delGcpBilling,
  delGcpSubject,
  exemptGcpOrgPolicy,
  getGcpSubject,
  listGcpBilling,
  listGcpSubject,
  syncGcpBilling,
  updateGcpBilling,
  updateGcpSubject,
  type GcpBillingAccount,
  type GcpSubject,
  type GcpSubjectQuery,
} from '@/api/monitor/gcp'
import { resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'GcpSubject' })

type PolicyTagType = 'success' | 'danger' | 'warning' | 'info'

function createDefaultForm(): GcpSubject {
  return {
    id: undefined,
    subjectName: undefined,
    orgId: undefined,
    folderId: undefined,
    masterSaJson: undefined,
    status: '0',
    remark: undefined,
  }
}

const loading = ref(false)
const ids = ref<number[]>([])
const multiple = ref(true)
const showSearch = ref(true)
const total = ref(0)
const subjectList = ref<GcpSubject[]>([])
const title = ref('')
const open = ref(false)
const submitting = ref(false)

const billingDrawerVisible = ref(false)
const billingLoading = ref(false)
const syncingBilling = ref(false)
const currentSubject = ref<GcpSubject>({})
const billingList = ref<GcpBillingAccount[]>([])

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()
const saFileInput = ref<HTMLInputElement | null>(null)

const queryParams = reactive<GcpSubjectQuery>({
  pageNum: 1,
  pageSize: 10,
  subjectName: undefined,
  orgId: undefined,
  orgPolicyStatus: undefined,
})

const form = ref<GcpSubject>(createDefaultForm())

const dict = reactive<{ sys_normal_disable: DictItem[] }>({
  sys_normal_disable: [],
})

function validateSaJson(
  _rule: unknown,
  value: string | undefined,
  callback: (error?: Error) => void
): void {
  if (!form.value.id && !value) {
    callback(new Error('请填写或上传母体 SA JSON'))
    return
  }
  if (value) {
    try {
      const parsed: unknown = JSON.parse(value)
      if (typeof parsed !== 'object' || parsed === null) {
        callback(new Error('JSON 必须包含 type=service_account、client_email 和 private_key'))
        return
      }
      const record = parsed as Record<string, unknown>
      if (!record.type || record.type !== 'service_account' || !record.client_email || !record.private_key) {
        callback(new Error('JSON 必须包含 type=service_account、client_email 和 private_key'))
        return
      }
    } catch {
      callback(new Error('母体 SA JSON 格式错误'))
      return
    }
  }
  callback()
}

const rules: FormRules = {
  subjectName: [{ required: true, message: '主体名称不能为空', trigger: 'blur' }],
  masterSaJson: [{ validator: validateSaJson, trigger: 'blur' }],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_normal_disable')
  dict.sys_normal_disable = result.sys_normal_disable.value
}

function policyTagType(status?: string): PolicyTagType {
  if (status === 'ALLOWED') return 'success'
  if (status === 'BLOCKED') return 'danger'
  if (status === 'ERROR') return 'warning'
  return 'info'
}

function policyLabel(status?: string): string {
  const map: Record<string, string> = {
    ALLOWED: '允许建Key',
    BLOCKED: '策略拦截',
    ERROR: '检测异常',
    UNKNOWN: '未体检',
  }
  if (status && map[status]) {
    return map[status]
  }
  return status || '未体检'
}

function getList(): Promise<void> {
  loading.value = true
  return listGcpSubject(queryParams)
    .then((res) => {
      subjectList.value = res.rows ?? []
      total.value = res.total ?? 0
    })
    .catch((error) => {
      console.warn('[monitor/gcp/subject] 获取企业主体列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery(): void {
  queryParams.pageNum = 1
  void getList()
}

function resetQuery(): void {
  resetForm(queryFormRef.value)
  handleQuery()
}

function handleSelectionChange(selection: GcpSubject[]): void {
  ids.value = selection
    .map((item) => item.id)
    .filter((id): id is number => typeof id === 'number')
  multiple.value = !selection.length
}

function reset(): void {
  form.value = createDefaultForm()
  void nextTick(() => {
    formRef.value?.clearValidate()
    if (saFileInput.value) {
      saFileInput.value.value = ''
    }
  })
}

function handleAdd(): void {
  reset()
  open.value = true
  title.value = '新增企业主体'
}

function handleUpdate(row: GcpSubject): void {
  reset()
  if (row.id === undefined) {
    return
  }
  getGcpSubject(row.id)
    .then((res) => {
      form.value = {
        ...createDefaultForm(),
        ...(res.data ?? {}),
        masterSaJson: undefined,
      }
      open.value = true
      title.value = '修改企业主体'
    })
    .catch((error) => {
      console.warn('[monitor/gcp/subject] 获取企业主体详情失败', error)
    })
}

function triggerSaFileSelect(): void {
  saFileInput.value?.click()
}

function handleSaFileChange(event: Event): void {
  const target = event.target as HTMLInputElement
  const file = target.files && target.files[0]
  if (!file) return
  const reader = new FileReader()
  reader.onload = (e: ProgressEvent<FileReader>) => {
    const result = e.target?.result
    if (typeof result === 'string') {
      form.value.masterSaJson = result
    } else if (result !== null && result !== undefined) {
      form.value.masterSaJson = String(result)
    }
    modal.msgSuccess('已读取 JSON 文件：' + file.name)
  }
  reader.onerror = () => {
    modal.msgError('读取 JSON 文件失败')
  }
  reader.readAsText(file)
  target.value = ''
}

async function submitForm(): Promise<void> {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    if (form.value.id) {
      await updateGcpSubject(form.value)
      modal.msgSuccess('修改成功')
    } else {
      await addGcpSubject(form.value)
      modal.msgSuccess('新增成功，建议接着点击“结算单”同步并“检测策略”')
    }
    open.value = false
    void getList()
  } catch (error) {
    console.warn('[monitor/gcp/subject] 保存企业主体失败', error)
  } finally {
    submitting.value = false
  }
}

function cancel(): void {
  open.value = false
  reset()
}

function handleDelete(row?: GcpSubject): void {
  const deleteIds = row && row.id ? row.id : ids.value
  modal
    .confirm('确认删除选中的企业主体吗？')
    .then(() => delGcpSubject(deleteIds))
    .then(() => {
      void getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function handleCheckPolicy(row: GcpSubject): void {
  if (row.id === undefined) {
    return
  }
  const subjectId = row.id
  modal.loading('正在向 GCP 检测密钥策略...')
  checkGcpOrgPolicy(subjectId)
    .then((res) => {
      modal.closeLoading()
      const updated = res.data ?? {}
      modal
        .alert(
          updated.orgPolicyMsg || '检测完成',
          '策略检测结果：' + policyLabel(updated.orgPolicyStatus),
          { type: updated.orgPolicyStatus === 'ALLOWED' ? 'success' : 'warning' }
        )
        .catch(() => {
          // 关闭弹窗时忽略取消异常
        })
      void getList()
    })
    .catch((error) => {
      console.warn('[monitor/gcp/subject] 检测密钥策略失败', error)
      modal.closeLoading()
    })
}

function handleExemptPolicy(row: GcpSubject): void {
  modal
    .confirm(
      '将尝试通过 Org Policy API v2 在该主体的 Organization/Folder 上设置 iam.disableServiceAccountKeyCreation = enforce:false，是否继续？'
    )
    .then(() => {
      if (row.id === undefined) {
        return
      }
      const subjectId = row.id
      modal.loading('正在尝试一键豁免密钥策略...')
      return exemptGcpOrgPolicy(subjectId)
        .then((res) => {
          modal.closeLoading()
          const updated = res.data ?? {}
          modal
            .alert(
              updated.orgPolicyMsg || '操作完成',
              '一键豁免结果：' + policyLabel(updated.orgPolicyStatus),
              { type: updated.orgPolicyStatus === 'ALLOWED' ? 'success' : 'warning' }
            )
            .catch(() => {
              // 关闭弹窗时忽略取消异常
            })
          void getList()
        })
        .catch((error) => {
          console.warn('[monitor/gcp/subject] 一键豁免密钥策略失败', error)
          modal.closeLoading()
        })
    })
    .catch(() => {
      // 取消操作
    })
}

function loadBillingList(): void {
  if (!currentSubject.value.id) return
  billingLoading.value = true
  listGcpBilling({ subjectId: currentSubject.value.id })
    .then((res) => {
      billingList.value = res.data ?? []
    })
    .catch((error) => {
      console.warn('[monitor/gcp/subject] 获取结算单列表失败', error)
    })
    .finally(() => {
      billingLoading.value = false
    })
}

function openBillingDrawer(row: GcpSubject): void {
  currentSubject.value = row
  billingDrawerVisible.value = true
  loadBillingList()
}

function handleSyncBilling(): void {
  if (!currentSubject.value.id) return
  if (syncingBilling.value) return
  syncingBilling.value = true
  syncGcpBilling(currentSubject.value.id)
    .then((res) => {
      billingList.value = res.data ?? []
      modal.msgSuccess('已同步 ' + billingList.value.length + ' 个结算单')
    })
    .catch((error) => {
      console.warn('[monitor/gcp/subject] 同步结算单失败', error)
    })
    .finally(() => {
      syncingBilling.value = false
    })
}

function handleSaveBillingConfig(row: GcpBillingAccount): void {
  updateGcpBilling({
    id: row.id,
    maxProjectLimit: row.maxProjectLimit,
    priority: row.priority,
    status: row.status,
    settlementType: row.settlementType,
    settlementCountry: row.settlementCountry,
    paymentProfileStatus: row.paymentProfileStatus,
    monthlyEligible: row.monthlyEligible,
    acceptNote: row.acceptNote,
  })
    .then(() => {
      modal.msgSuccess('结算单配置已更新')
    })
    .catch((error) => {
      console.warn('[monitor/gcp/subject] 保存结算单配置失败', error)
    })
}

function settlementLabel(type?: string): string {
  const map: Record<string, string> = {
    SELF: '自助扣款',
    MONTHLY: '月结发票',
    CONTRACT: '合同/合作伙伴',
  }
  if (type && map[type]) {
    return map[type]
  }
  return type || '自助扣款'
}

function handleConnectivityCheck(row: GcpSubject): void {
  if (row.id === undefined) return
  modal.loading('正在校验母体 SA、组织与项目清单...')
  checkGcpSubjectConnectivity(row.id)
    .then((res) => {
      modal.closeLoading()
      const data = res.data ?? {}
      const lines: string[] = []
      lines.push(String(data.message ?? ''))
      if (data.orgDisplayName) {
        lines.push('组织：' + String(data.orgDisplayName) + '（' + String(data.orgState ?? '-') + '）')
      }
      if (data.folderDisplayName) {
        lines.push('文件夹：' + String(data.folderDisplayName))
      }
      if (data.projectCount !== undefined) {
        lines.push('项目数：' + String(data.projectCount))
      }
      if (data.folderError) {
        lines.push(String(data.folderError))
      }
      if (data.projectError) {
        lines.push(String(data.projectError))
      }
      modal
        .alert(lines.join('\n'), data.passed ? '连通性自检通过' : '连通性自检未通过', {
          type: data.passed ? 'success' : 'warning',
        })
        .catch(() => {
          // 忽略关闭
        })
      void getList()
    })
    .catch((error) => {
      console.warn('[monitor/gcp/subject] 连通性自检失败', error)
      modal.closeLoading()
    })
}

function handleAcceptBilling(row: GcpBillingAccount): void {
  if (row.id === undefined) return
  modal.loading('正在核对结算账号状态与付款资料...')
  acceptGcpBilling(row.id)
    .then((res) => {
      modal.closeLoading()
      const data = res.data ?? {}
      modal
        .alert(String(data.message ?? '核对完成'), data.verified ? '结算单验收通过' : '结算单验收需关注', {
          type: data.verified ? 'success' : 'warning',
        })
        .catch(() => {
          // 忽略关闭
        })
    })
    .catch((error) => {
      console.warn('[monitor/gcp/subject] 结算单验收核对失败', error)
      modal.closeLoading()
    })
}

function handleDeleteBilling(row: GcpBillingAccount): void {
  if (row.id === undefined) return
  const billingId = row.id
  modal
    .confirm('确认删除结算单 ' + (row.billingAccountId ?? '') + ' 吗？已绑定项目的结算单不允许删除。')
    .then(() => delGcpBilling(billingId))
    .then(() => {
      modal.msgSuccess('删除成功')
      loadBillingList()
    })
    .catch(() => {
      // 取消或接口异常
    })
}

const manualBillingOpen = ref(false)
const manualBillingSubmitting = ref(false)
const manualBillingForm = reactive<GcpBillingAccount>({
  billingAccountId: undefined,
  displayName: undefined,
  currencyCode: 'USD',
  settlementType: 'SELF',
  settlementCountry: undefined,
  paymentProfileStatus: 'UNVERIFIED',
  monthlyEligible: 0,
  maxProjectLimit: 0,
  priority: 10,
  status: '0',
})

function openManualBilling(): void {
  manualBillingForm.billingAccountId = undefined
  manualBillingForm.displayName = undefined
  manualBillingForm.currencyCode = 'USD'
  manualBillingForm.settlementType = 'SELF'
  manualBillingForm.settlementCountry = undefined
  manualBillingForm.paymentProfileStatus = 'UNVERIFIED'
  manualBillingForm.monthlyEligible = 0
  manualBillingForm.maxProjectLimit = 0
  manualBillingForm.priority = 10
  manualBillingForm.status = '0'
  manualBillingOpen.value = true
}

function submitManualBilling(): void {
  if (!currentSubject.value.id) return
  if (!manualBillingForm.billingAccountId) {
    modal.msgWarning('请填写结算账号 ID')
    return
  }
  manualBillingSubmitting.value = true
  addManualGcpBilling({ ...manualBillingForm, subjectId: currentSubject.value.id })
    .then(() => {
      modal.msgSuccess('结算单已手动录入')
      manualBillingOpen.value = false
      loadBillingList()
    })
    .catch((error) => {
      console.warn('[monitor/gcp/subject] 手动录入结算单失败', error)
    })
    .finally(() => {
      manualBillingSubmitting.value = false
    })
}

onMounted(() => {
  void getList()
  void loadDict().catch((error) => {
    console.warn('[monitor/gcp/subject] 加载字典 sys_normal_disable 失败', error)
  })
})
</script>

<template>
  <div class="page-container gcp-subject-page">
    <AppPageHeader
      eyebrow="GCP"
      title="企业主体"
      description="维护 GCP 企业主体、母体服务账号与组织密钥策略体检。"
    />

    <el-alert
      title="企业主体接入提示：上传母体 Service Account JSON 并配置 Organization ID / Folder ID。系统默认支持对新组织常见的禁用密钥策略（constraints/iam.disableServiceAccountKeyCreation）进行体检与一键尝试豁免。"
      type="info"
      show-icon
      :closable="false"
      class="page-alert"
    />

    <AppCard class="gcp-subject-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="90px"
        class="subject-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="主体名称" prop="subjectName">
          <el-input
            v-model="queryParams.subjectName"
            class="query-field"
            placeholder="请输入主体名称"
            clearable
          />
        </el-form-item>
        <el-form-item label="组织ID" prop="orgId">
          <el-input
            v-model="queryParams.orgId"
            class="query-field"
            placeholder="请输入 Organization ID"
            clearable
          />
        </el-form-item>
        <el-form-item label="密钥策略" prop="orgPolicyStatus">
          <el-select
            v-model="queryParams.orgPolicyStatus"
            class="query-field query-field--select"
            placeholder="全部状态"
            clearable
          >
            <el-option label="允许创建(ALLOWED)" value="ALLOWED" />
            <el-option label="受限拦截(BLOCKED)" value="BLOCKED" />
            <el-option label="未检测(UNKNOWN)" value="UNKNOWN" />
            <el-option label="检测异常(ERROR)" value="ERROR" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <div class="query-form-actions">
            <AppButton variant="primary" size="sm" @click="handleQuery">
              <template #icon><Search :size="14" /></template>
              搜索
            </AppButton>
            <AppButton variant="secondary" size="sm" @click="resetQuery">重置</AppButton>
          </div>
        </el-form-item>
      </el-form>

      <div class="query-toolbar">
        <div class="query-toolbar__actions">
          <AppButton
            v-hasPermi="['monitor:gcp:subject:add']"
            variant="primary"
            size="sm"
            @click="handleAdd"
          >
            <template #icon><Plus :size="14" /></template>
            新增企业主体
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:gcp:subject:remove']"
            variant="danger"
            size="sm"
            :disabled="multiple"
            @click="handleDelete()"
          >
            <template #icon><Trash2 :size="14" /></template>
            删除
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="gcp-subject-page__table" padding="sm">
      <el-table
        v-loading="loading"
        :data="subjectList"
        class="subject-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="50" align="center" />
        <el-table-column label="ID" align="center" prop="id" width="70" />
        <el-table-column
          label="主体名称"
          align="left"
          prop="subjectName"
          min-width="150"
          show-overflow-tooltip
        />
        <el-table-column label="父级资源 (Org / Folder)" align="left" prop="parentResource" min-width="180">
          <template #default="scope">
            <span v-if="scope.row.parentResource">{{ scope.row.parentResource }}</span>
            <el-tag v-else type="info" size="small">未绑定层级</el-tag>
          </template>
        </el-table-column>
        <el-table-column
          label="母体服务账号"
          align="left"
          prop="masterSaEmail"
          min-width="220"
          show-overflow-tooltip
        />
        <el-table-column label="密钥创建策略" align="center" prop="orgPolicyStatus" width="140">
          <template #default="scope">
            <el-tooltip :content="scope.row.orgPolicyMsg || '尚未执行组织策略体检'" placement="top">
              <el-tag :type="policyTagType(scope.row.orgPolicyStatus)" size="small">
                {{ policyLabel(scope.row.orgPolicyStatus) }}
              </el-tag>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" prop="status" width="80">
          <template #default="scope">
            <DictTag :options="dict.sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="最后体检时间" align="center" prop="lastCheckTime" width="160" />
        <el-table-column label="操作" align="center" width="360" fixed="right">
          <template #default="scope">
            <el-button
              v-hasPermi="['monitor:gcp:subject:query']"
              link
              type="primary"
              size="small"
              :icon="CreditCard"
              @click="openBillingDrawer(scope.row)"
            >
              结算单
            </el-button>
            <el-button
              v-hasPermi="['monitor:gcp:subject:sync']"
              link
              type="primary"
              size="small"
              :icon="ShieldCheck"
              @click="handleCheckPolicy(scope.row)"
            >
              检测策略
            </el-button>
            <el-button
              v-hasPermi="['monitor:gcp:subject:query']"
              link
              type="primary"
              size="small"
              @click="handleConnectivityCheck(scope.row)"
            >
              连通性自检
            </el-button>
            <el-button
              v-hasPermi="['monitor:gcp:subject:sync']"
              link
              type="primary"
              size="small"
              :icon="LockOpen"
              @click="handleExemptPolicy(scope.row)"
            >
              一键豁免
            </el-button>
            <el-button
              v-hasPermi="['monitor:gcp:subject:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['monitor:gcp:subject:remove']"
              link
              type="danger"
              size="small"
              :icon="Trash2"
              @click="handleDelete(scope.row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pagination">
        <Pagination
          v-show="total > 0"
          v-model:page="queryParams.pageNum"
          v-model:limit="queryParams.pageSize"
          :total="total"
          @pagination="getList"
        />
      </div>
    </AppCard>

    <el-dialog v-model="open" :title="title" width="680px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="130px">
        <el-form-item label="主体名称" prop="subjectName">
          <el-input v-model="form.subjectName" placeholder="例如：XX公司GCP主组织" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="Organization ID" prop="orgId">
              <el-input v-model="form.orgId" placeholder="例如：123456789012" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="默认 Folder ID" prop="folderId">
              <el-input v-model="form.folderId" placeholder="可选，填写则优先建在该文件夹下" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="读取 JSON 文件">
          <input
            ref="saFileInput"
            type="file"
            accept=".json,application/json"
            style="display: none"
            @change="handleSaFileChange"
          />
          <AppButton variant="secondary" size="sm" @click="triggerSaFileSelect">
            <template #icon><Upload :size="14" /></template>
            从本地选择母体 SA JSON
          </AppButton>
          <span class="form-tip form-tip--inline">JSON 将使用 AES-GCM 加密入库</span>
        </el-form-item>
        <el-form-item label="母体 SA JSON" prop="masterSaJson">
          <el-input
            v-model="form.masterSaJson"
            type="textarea"
            :rows="7"
            :placeholder="
              form.id
                ? '留空表示保持原母体 JSON 不变，如需更换请粘贴新的 service_account JSON'
                : '请粘贴完整的 Google Cloud Service Account JSON（type 为 service_account）'
            "
          />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio
                  v-for="item in dict.sys_normal_disable"
                  :key="item.value"
                  :value="item.value"
                >
                  {{ item.label }}
                </el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            placeholder="可记录主体权限、结算主体说明等"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="primary" size="sm" :loading="submitting" @click="submitForm">
            确 定
          </AppButton>
          <AppButton variant="secondary" size="sm" :disabled="submitting" @click="cancel">
            取 消
          </AppButton>
        </div>
      </template>
    </el-dialog>

    <el-drawer
      v-model="billingDrawerVisible"
      :title="'结算单管理 - ' + (currentSubject.subjectName ?? '')"
      size="65%"
    >
      <div class="billing-drawer">
        <div class="billing-drawer__header">
          <span class="billing-drawer__subject">
            母体：{{ currentSubject.masterSaEmail || '-' }}
          </span>
          <AppButton
            v-hasPermi="['monitor:gcp:subject:edit']"
            variant="secondary"
            size="sm"
            @click="openManualBilling"
          >
            <template #icon><Plus :size="14" /></template>
            手动录入结算单
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:gcp:subject:sync']"
            variant="primary"
            size="sm"
            :loading="syncingBilling"
            @click="handleSyncBilling"
          >
            <template #icon><RefreshCw :size="14" /></template>
            从 GCP 同步结算单
          </AppButton>
        </div>

        <el-table v-loading="billingLoading" :data="billingList" border>
          <el-table-column label="结算账号 ID" prop="billingAccountId" min-width="170" />
          <el-table-column
            label="显示名称"
            prop="displayName"
            min-width="150"
            show-overflow-tooltip
          />
          <el-table-column label="币种" prop="currencyCode" width="75" align="center" />
          <el-table-column label="结算方式" width="120" align="center">
            <template #default="scope">
              <el-select v-model="scope.row.settlementType" size="small" style="width: 108px">
                <el-option label="自助扣款" value="SELF" />
                <el-option label="月结发票" value="MONTHLY" />
                <el-option label="合同/伙伴" value="CONTRACT" />
              </el-select>
              <div
                v-if="scope.row.settlementType && scope.row.settlementType !== 'SELF' && scope.row.monthlyEligible !== 1"
                class="form-tip form-tip--warn"
                :title="settlementLabel(scope.row.settlementType) + '需先向 Google 确认资格'"
              >
                资格待确认
              </div>
            </template>
          </el-table-column>
          <el-table-column label="结算国家" width="110" align="center">
            <template #default="scope">
              <el-input v-model="scope.row.settlementCountry" size="small" placeholder="CN" />
            </template>
          </el-table-column>
          <el-table-column label="付款资料" width="120" align="center">
            <template #default="scope">
              <el-select v-model="scope.row.paymentProfileStatus" size="small" style="width: 108px">
                <el-option label="未核对" value="UNVERIFIED" />
                <el-option label="已核对" value="VERIFIED" />
                <el-option label="不一致" value="MISMATCH" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="月结资格" width="90" align="center">
            <template #default="scope">
              <el-switch v-model="scope.row.monthlyEligible" :active-value="1" :inactive-value="0" />
            </template>
          </el-table-column>
          <el-table-column label="GCP 状态" prop="isOpen" width="95" align="center">
            <template #default="scope">
              <el-tag :type="scope.row.isOpen === 1 ? 'success' : 'danger'" size="small">
                {{ scope.row.isOpen === 1 ? '开启' : '关闭' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="已绑/上限" width="110" align="center">
            <template #default="scope">
              {{ scope.row.linkedCount }} /
              {{ scope.row.maxProjectLimit === 0 ? '不限' : scope.row.maxProjectLimit }}
            </template>
          </el-table-column>
          <el-table-column label="绑定上限(0不限)" width="140" align="center">
            <template #default="scope">
              <el-input-number
                v-model="scope.row.maxProjectLimit"
                :min="0"
                :step="1"
                size="small"
                style="width: 110px"
              />
            </template>
          </el-table-column>
          <el-table-column label="优先级" width="120" align="center">
            <template #default="scope">
              <el-input-number
                v-model="scope.row.priority"
                :min="1"
                :step="1"
                size="small"
                style="width: 95px"
              />
            </template>
          </el-table-column>
          <el-table-column label="启用" width="80" align="center">
            <template #default="scope">
              <el-switch v-model="scope.row.status" active-value="0" inactive-value="1" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="140" align="center" fixed="right">
            <template #default="scope">
              <el-button
                v-hasPermi="['monitor:gcp:subject:edit']"
                link
                type="primary"
                size="small"
                @click="handleSaveBillingConfig(scope.row)"
              >
                保存
              </el-button>
              <el-button
                v-hasPermi="['monitor:gcp:subject:sync']"
                link
                type="primary"
                size="small"
                @click="handleAcceptBilling(scope.row)"
              >
                验收
              </el-button>
              <el-button
                v-hasPermi="['monitor:gcp:subject:remove']"
                link
                type="danger"
                size="small"
                @click="handleDeleteBilling(scope.row)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-drawer>
    <el-dialog
      v-model="manualBillingOpen"
      title="手动录入结算单"
      width="560px"
      append-to-body
    >
      <el-alert
        title="母体 SA 缺少 billingAccounts.list 权限或使用合同/合作伙伴结算时，可手动录入。手动录入的结算单无法通过 API 自动核对状态。"
        type="info"
        show-icon
        :closable="false"
        class="page-alert"
      />
      <el-form :model="manualBillingForm" label-width="120px">
        <el-form-item label="结算账号 ID">
          <el-input
            v-model="manualBillingForm.billingAccountId"
            placeholder="例如 01ABCD-EFGH23-IJKL45"
          />
        </el-form-item>
        <el-form-item label="显示名称">
          <el-input v-model="manualBillingForm.displayName" placeholder="例如 XX公司结算账号" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="币种">
              <el-input v-model="manualBillingForm.currencyCode" placeholder="USD" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结算方式">
              <el-select v-model="manualBillingForm.settlementType" style="width: 100%">
                <el-option label="自助扣款" value="SELF" />
                <el-option label="月结发票" value="MONTHLY" />
                <el-option label="合同/合作伙伴" value="CONTRACT" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="结算国家">
              <el-input v-model="manualBillingForm.settlementCountry" placeholder="例如 CN" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="月结资格">
              <el-switch
                v-model="manualBillingForm.monthlyEligible"
                :active-value="1"
                :inactive-value="0"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="绑定上限(0不限)">
              <el-input-number
                v-model="manualBillingForm.maxProjectLimit"
                :min="0"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="优先级">
              <el-input-number v-model="manualBillingForm.priority" :min="1" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="验收备注">
          <el-input
            v-model="manualBillingForm.acceptNote"
            type="textarea"
            :rows="2"
            placeholder="可记录付款资料核对、发票信息等"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton
            variant="primary"
            size="sm"
            :loading="manualBillingSubmitting"
            @click="submitManualBilling"
          >
            确 定
          </AppButton>
          <AppButton
            variant="secondary"
            size="sm"
            :disabled="manualBillingSubmitting"
            @click="manualBillingOpen = false"
          >
            取 消
          </AppButton>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.gcp-subject-page {
  min-width: 0;
}

.page-alert {
  margin-bottom: 16px;
}

.subject-query-form {
  display: flex;
  flex-wrap: wrap;
  gap: 12px var(--spacing-gap);
  align-items: center;
  width: 100%;

  :deep(.el-form-item) {
    margin-right: 0;
    margin-bottom: 0;
  }

  :deep(.el-form-item__label) {
    color: var(--color-text-secondary);
  }
}

.query-field {
  width: 200px;
}

.query-field--select {
  width: 180px;
}

.query-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.query-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  padding-top: 14px;
  margin-top: 14px;
  border-top: 1px solid var(--color-border-subtle);
}

.query-toolbar__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.gcp-subject-page__table {
  min-width: 0;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.form-tip {
  font-size: var(--font-size-xs);
  line-height: 1.6;
  color: var(--color-muted);
}

.form-tip--inline {
  margin-left: 10px;
}

.form-tip--warn {
  margin-top: 2px;
  font-size: var(--font-size-xs);
  color: var(--color-warning, #e6a23c);
}

.dialog-footer {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}

.billing-drawer {
  padding: 0 20px 20px;
}

.billing-drawer__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.billing-drawer__subject {
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

@media (max-width: 768px) {
  .subject-query-form {
    gap: 10px;

    :deep(.el-form-item) {
      width: 100%;
    }

    :deep(.el-form-item__content) {
      flex: 1;
      min-width: 0;
    }
  }

  .query-field,
  .query-field--select {
    width: 100%;
  }

  .query-toolbar {
    justify-content: flex-start;
  }
}
</style>
