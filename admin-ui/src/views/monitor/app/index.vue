<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules, UploadInstance, UploadUserFile } from 'element-plus'
import { ElMessageBox, vLoading } from 'element-plus'
import {
  Download,
  FilePlus,
  Link2,
  Pencil,
  Plus,
  Search,
  Trash2,
  Upload,
} from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import {
  addApp,
  assignAppAlertChannels,
  changeAppStatus,
  delApp,
  getAppFormOptions,
  getAppOverview,
  listApp,
  updateApp,
  type AppChannelOption,
  type AppOverview,
  type MonitorApp,
  type MonitorAppQuery,
} from '@/api/monitor/app'
import { getToken } from '@/utils/auth'
import { download } from '@/utils/request'
import { parseTime, resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'MonitorApp' })

interface SelectOption {
  label: string
  value: number
}

interface AppImportResult {
  handledIds?: number[]
}

interface AppImportResponse {
  code?: number
  msg?: string
  data?: AppImportResult
}

function isAppImportResponse(value: unknown): value is AppImportResponse {
  return typeof value === 'object' && value !== null
}

function createDefaultForm(): MonitorApp {
  return {
    id: undefined,
    productName: undefined,
    appLink: undefined,
    storePlatform: undefined,
    alertChannelIds: [],
    status: 1,
    remark: undefined,
  }
}

const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)
const single = ref(true)
const multiple = ref(true)
const ids = ref<number[]>([])
const appList = ref<MonitorApp[]>([])
const overview = ref<AppOverview>({})
const open = ref(false)
const importOpen = ref(false)
const assignOpen = ref(false)
const assignSubmitting = ref(false)
const title = ref('')
const assignTitle = ref('分配通知群组')
const alertChannelOptions = ref<SelectOption[]>([])
const uploading = ref(false)
const updateSupport = ref(false)
const uploadFileList = ref<UploadUserFile[]>([])

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()
const uploadRef = ref<UploadInstance>()

const uploadUrl = computed<string>(
  () => import.meta.env.VITE_APP_BASE_API + '/monitor/app/importData?updateSupport=' + (updateSupport.value ? '1' : '0')
)

const uploadHeaders = computed<Record<string, string>>(() => ({
  Authorization: 'Bearer ' + (getToken() ?? ''),
}))

const queryParams = reactive<MonitorAppQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  status: undefined,
  storePlatform: undefined,
})

const form = ref<MonitorApp>(createDefaultForm())

const assignForm = reactive<{ appIds: number[]; channelIds: number[] }>({
  appIds: [],
  channelIds: [],
})

const dict = reactive<{ monitor_store_type: DictItem[] }>({
  monitor_store_type: [],
})

const rules: FormRules = {
  productName: [{ required: true, message: '产品名称不能为空', trigger: 'blur' }],
  appLink: [{ required: true, message: '应用链接不能为空', trigger: 'blur' }],
  storePlatform: [{ required: true, message: '商店平台不能为空', trigger: 'change' }],
}

const storePlatformOptions = computed<Array<{ label: string; value: string }>>(() =>
  dict.monitor_store_type.map((item) => ({
    label: item.label,
    value: item.value,
  }))
)

async function loadDict(): Promise<void> {
  const result = await useDict('monitor_store_type')
  dict.monitor_store_type = result.monitor_store_type.value
}

function normalizeOptions(options: AppChannelOption[] | undefined): SelectOption[] {
  const list = Array.isArray(options) ? options : []
  return list
    .filter(
      (item) =>
        item && item.value !== undefined && item.value !== null && String(item.value) !== ''
    )
    .map((item) => ({
      label: item.label ?? '',
      value: Number(item.value),
    }))
}

function storePlatformLabel(value?: string): string {
  const target = dict.monitor_store_type.find((item) => item.value === value)
  return target ? target.label : (value ?? '')
}

function getFormOptions(): Promise<void> {
  return getAppFormOptions()
    .then((response) => {
      const data = response.data ?? {}
      alertChannelOptions.value = normalizeOptions(data.alertChannels)
    })
    .catch((error) => {
      console.warn('[monitor/app] 获取表单选项失败', error)
      alertChannelOptions.value = []
    })
}

function getOverview(): Promise<void> {
  return getAppOverview()
    .then((response) => {
      overview.value = response.data ?? {}
    })
    .catch((error) => {
      console.warn('[monitor/app] 获取概览数据失败', error)
    })
}

function getList(): Promise<void> {
  loading.value = true
  return listApp(queryParams)
    .then((response) => {
      appList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[monitor/app] 获取产品列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function refreshAppPageData(): void {
  void getFormOptions()
  void getOverview()
  void getList()
  window.dispatchEvent(new Event('monitor-quota-refresh'))
}

function reset(): void {
  form.value = createDefaultForm()
  void nextTick(() => {
    formRef.value?.clearValidate()
  })
}

function handleSelectionChange(selection: MonitorApp[]): void {
  ids.value = selection
    .map((item) => item.id)
    .filter((id): id is number => typeof id === 'number')
  single.value = selection.length !== 1
  multiple.value = selection.length === 0
}

function handleQuery(): void {
  queryParams.pageNum = 1
  void getList()
}

function resetQuery(): void {
  resetForm(queryFormRef.value)
  handleQuery()
}

function handleAdd(): void {
  reset()
  open.value = true
  title.value = '新增产品'
}

function handleUpdate(row?: MonitorApp): void {
  reset()
  const current = row ?? appList.value.find((item) => item.id === ids.value[0])
  if (!current) {
    return
  }
  form.value = {
    ...current,
    alertChannelIds: Array.isArray(current.alertChannelIds)
      ? current.alertChannelIds.map((item) => Number(item))
      : [],
  }
  open.value = true
  title.value = '修改产品'
}

function cancel(): void {
  open.value = false
  reset()
}

async function submitForm(): Promise<void> {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  const payload: MonitorApp = {
    ...form.value,
    alertChannelIds: (form.value.alertChannelIds ?? []).map((item) => Number(item)),
  }
  try {
    if (payload.id) {
      await updateApp(payload)
    } else {
      await addApp(payload)
    }
    modal.msgSuccess(payload.id ? '修改成功' : '新增成功')
    open.value = false
    refreshAppPageData()
  } catch (error) {
    console.warn('[monitor/app] 保存产品失败', error)
  }
}

function handleDelete(row?: MonitorApp): void {
  const target = row ?? appList.value.find((item) => item.id === ids.value[0])
  if (!target || target.id === undefined) {
    return
  }
  const targetId = target.id
  modal
    .confirm('确认删除产品 "' + (target.productName ?? '') + '" 吗？')
    .then(() => delApp(targetId))
    .then(() => {
      modal.msgSuccess('删除成功')
      refreshAppPageData()
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function handleStatusChange(row: MonitorApp): void {
  const id = row.id
  if (id === undefined) {
    return
  }
  const nextStatus = row.status === 1 ? 1 : 0
  const text = nextStatus === 1 ? '上架' : '下架'
  modal
    .confirm('确认将产品 "' + (row.productName ?? '') + '" 设置为' + text + '状态吗？')
    .then(() => changeAppStatus({ id, status: nextStatus }))
    .then(() => {
      modal.msgSuccess('状态修改成功')
      void getOverview()
    })
    .catch(() => {
      row.status = row.status === 1 ? 0 : 1
    })
}

function openImportDialog(): void {
  importOpen.value = true
  uploading.value = false
  updateSupport.value = false
  uploadFileList.value = []
  void nextTick(() => {
    uploadRef.value?.clearFiles()
  })
}

function handleDownloadTemplate(): void {
  void download('/monitor/app/importTemplate', {}, 'monitor_app_template.xlsx')
}

function submitFileForm(): void {
  if (uploading.value) {
    return
  }
  if (uploadFileList.value.length === 0) {
    return
  }
  uploading.value = true
  uploadRef.value?.submit()
}

function handleFileUploadProgress(): void {
  uploading.value = true
}

function handleFileError(): void {
  uploading.value = false
}

function handleFileSuccess(response: unknown): void {
  uploading.value = false
  importOpen.value = false
  uploadFileList.value = []
  uploadRef.value?.clearFiles()
  if (!isAppImportResponse(response)) {
    modal.msgError('导入失败')
    return
  }
  if (response.code !== 200) {
    modal.msgError(response.msg || '导入失败')
    return
  }
  ElMessageBox.alert(response.msg ?? '', '导入结果', {
    confirmButtonText: '确定',
    dangerouslyUseHTMLString: true
  }).catch(() => {
    // 关闭弹窗时忽略取消异常
  })
  const data = response.data ?? {}
  refreshAppPageData()
  if (
    alertChannelOptions.value.length > 0 &&
    Array.isArray(data.handledIds) &&
    data.handledIds.length > 0
  ) {
    openAssignDialog(data.handledIds, true)
  }
}

function openAssignDialog(appIds: Array<number | string | undefined>, fromImport = false): void {
  const normalizedIds = Array.isArray(appIds)
    ? appIds
        .filter((item): item is number | string => item !== undefined && item !== null && item !== '')
        .map((item) => Number(item))
    : []
  if (normalizedIds.length === 0) {
    modal.msgWarning('请先选择产品')
    return
  }
  const selectedRows = appList.value.filter(
    (item) => item.id !== undefined && normalizedIds.includes(item.id)
  )
  const currentChannelIds =
    fromImport || selectedRows.length !== 1
      ? []
      : (selectedRows[0]?.alertChannelIds ?? []).map((item) => Number(item))
  assignForm.appIds = normalizedIds
  assignForm.channelIds = currentChannelIds
  assignTitle.value = fromImport ? '导入完成，分配通知群组' : '分配通知群组'
  assignSubmitting.value = false
  assignOpen.value = true
}

async function submitAssign(): Promise<void> {
  if (assignSubmitting.value) {
    return
  }
  assignSubmitting.value = true
  try {
    await assignAppAlertChannels({
      appIds: assignForm.appIds,
      channelIds: assignForm.channelIds,
    })
    modal.msgSuccess('分配成功')
    assignOpen.value = false
    await getList()
  } catch (error) {
    console.warn('[monitor/app] 分配通知群组失败', error)
  } finally {
    assignSubmitting.value = false
  }
}

onMounted(() => {
  void loadDict().catch((error) => {
    console.warn('[monitor/app] 加载字典 monitor_store_type 失败', error)
  })
  void getFormOptions()
  void getOverview()
  void getList()
})
</script>

<template>
  <div class="page-container monitor-app-page">
    <AppPageHeader
      eyebrow="MONITOR"
      title="应用监控"
      description="维护被监控产品、商店平台与通知群组，并支持批量导入。"
    />

    <el-row :gutter="16" class="overview-row">
      <el-col :xs="24" :sm="8">
        <AppCard hoverable class="overview-card">
          <div class="overview-label">产品总数</div>
          <div class="overview-value">{{ overview.totalApps || 0 }}</div>
        </AppCard>
      </el-col>
      <el-col :xs="24" :sm="8">
        <AppCard hoverable class="overview-card online">
          <div class="overview-label">上架产品</div>
          <div class="overview-value">{{ overview.onlineApps || 0 }}</div>
        </AppCard>
      </el-col>
      <el-col :xs="24" :sm="8">
        <AppCard hoverable class="overview-card offline">
          <div class="overview-label">下架产品</div>
          <div class="overview-value">{{ overview.offlineApps || 0 }}</div>
        </AppCard>
      </el-col>
    </el-row>

    <AppCard class="monitor-app-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="72px"
        class="app-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="关键词" prop="keyword">
          <el-input
            v-model="queryParams.keyword"
            class="query-field query-field--keyword"
            placeholder="请输入产品名称或应用链接"
            clearable
          />
        </el-form-item>
        <el-form-item label="平台" prop="storePlatform">
          <el-select
            v-model="queryParams.storePlatform"
            class="query-field"
            placeholder="请选择商店平台"
            clearable
          >
            <el-option
              v-for="item in storePlatformOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select
            v-model="queryParams.status"
            class="query-field query-field--status"
            placeholder="请选择状态"
            clearable
          >
            <el-option label="上架" :value="1" />
            <el-option label="下架" :value="0" />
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
            v-hasPermi="['monitor:app:add']"
            variant="primary"
            size="sm"
            @click="handleAdd"
          >
            <template #icon><Plus :size="14" /></template>
            新增
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:app:edit']"
            variant="secondary"
            size="sm"
            :disabled="single"
            @click="handleUpdate()"
          >
            <template #icon><Pencil :size="14" /></template>
            修改
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:app:edit']"
            variant="outline"
            size="sm"
            :disabled="multiple"
            @click="openAssignDialog(ids)"
          >
            <template #icon><Link2 :size="14" /></template>
            分配群组
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:app:remove']"
            variant="danger"
            size="sm"
            :disabled="single"
            @click="handleDelete()"
          >
            <template #icon><Trash2 :size="14" /></template>
            删除
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:app:import']"
            variant="outline"
            size="sm"
            @click="openImportDialog"
          >
            <template #icon><Upload :size="14" /></template>
            导入
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:app:import']"
            variant="ghost"
            size="sm"
            @click="handleDownloadTemplate"
          >
            <template #icon><Download :size="14" /></template>
            模板
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="monitor-app-page__table" padding="sm">
      <el-table
        v-loading="loading"
        :data="appList"
        class="app-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="ID" align="center" prop="id" width="80" />
        <el-table-column
          label="产品名称"
          align="center"
          prop="productName"
          min-width="180"
          :show-overflow-tooltip="true"
        />
        <el-table-column
          label="应用链接"
          align="center"
          prop="appLink"
          min-width="260"
          :show-overflow-tooltip="true"
        >
          <template #default="scope">
            <a
              v-if="scope.row.appLink"
              class="link-type"
              :href="scope.row.appLink"
              target="_blank"
              rel="noopener noreferrer"
              >{{ scope.row.appLink }}</a
            >
          </template>
        </el-table-column>
        <el-table-column label="商店平台" align="center" prop="storePlatform" width="120">
          <template #default="scope">
            <span>{{ storePlatformLabel(scope.row.storePlatform) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="通知群组" align="center" min-width="220">
          <template #default="scope">
            <span v-if="scope.row.alertChannelNames">{{ scope.row.alertChannelNames }}</span>
            <span v-else class="empty-text">未分配</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" width="110">
          <template #default="scope">
            <el-switch
              v-model="scope.row.status"
              v-hasPermi="['monitor:app:status']"
              :active-value="1"
              :inactive-value="0"
              @change="handleStatusChange(scope.row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="最近扫描时间" align="center" prop="lastScanTime" width="170">
          <template #default="scope">
            <span>{{ parseTime(scope.row.lastScanTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column
          label="备注"
          align="center"
          prop="remark"
          min-width="180"
          :show-overflow-tooltip="true"
        />
        <el-table-column
          label="操作"
          align="center"
          class-name="small-padding fixed-width"
          width="260"
        >
          <template #default="scope">
            <el-button
              v-hasPermi="['monitor:app:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['monitor:app:edit']"
              link
              type="primary"
              size="small"
              :icon="Link2"
              @click="openAssignDialog([scope.row.id])"
            >
              分配群组
            </el-button>
            <el-button
              v-hasPermi="['monitor:app:remove']"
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

    <el-dialog v-model="open" :title="title" width="760px" append-to-body>
      <el-form ref="formRef" class="app-edit-form" :model="form" :rules="rules" label-width="110px">
        <el-row :gutter="16" class="app-edit-grid">
          <el-col :span="12">
            <el-form-item label="产品名称" prop="productName">
              <el-input v-model="form.productName" placeholder="请输入产品名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商店平台" prop="storePlatform">
              <el-select v-model="form.storePlatform" placeholder="请选择商店平台" style="width: 100%">
                <el-option
                  v-for="item in storePlatformOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="应用链接" prop="appLink">
              <el-input
                v-model="form.appLink"
                type="textarea"
                :rows="3"
                resize="none"
                placeholder="请输入应用链接"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="通知群组" prop="alertChannelIds">
              <el-select
                v-model="form.alertChannelIds"
                multiple
                collapse-tags
                clearable
                filterable
                placeholder="可多选告警群组"
                style="width: 100%"
              >
                <el-option
                  v-for="item in alertChannelOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
              <div class="form-tip">一个产品支持分配到多个通知群组，未分配则不会发送群组告警。</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">上架</el-radio>
                <el-radio :value="0">下架</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model="form.remark" type="textarea" :rows="4" placeholder="请输入备注" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="primary" size="sm" @click="submitForm">确定</AppButton>
          <AppButton variant="secondary" size="sm" @click="cancel">取消</AppButton>
        </div>
      </template>
    </el-dialog>

    <el-dialog v-model="importOpen" title="导入产品" width="420px" append-to-body>
      <el-upload
        ref="uploadRef"
        v-model:file-list="uploadFileList"
        drag
        :limit="1"
        accept=".xlsx,.xls"
        :headers="uploadHeaders"
        :action="uploadUrl"
        :disabled="uploading"
        :on-progress="handleFileUploadProgress"
        :on-success="handleFileSuccess"
        :on-error="handleFileError"
        :auto-upload="false"
      >
        <FilePlus :size="36" class="upload-icon" />
        <div class="el-upload__text">将文件拖到此处，或<em>点击上传</em></div>
        <template #tip>
          <div class="el-upload__tip">
            仅支持 xls、xlsx 文件
            <el-checkbox v-model="updateSupport" style="margin-left: 8px">更新已存在数据</el-checkbox>
          </div>
        </template>
      </el-upload>
      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="primary" size="sm" :loading="uploading" @click="submitFileForm">
            确定
          </AppButton>
          <AppButton variant="secondary" size="sm" :disabled="uploading" @click="importOpen = false">
            取消
          </AppButton>
        </div>
      </template>
    </el-dialog>

    <el-dialog v-model="assignOpen" :title="assignTitle" width="520px" append-to-body>
      <el-form label-width="92px">
        <el-form-item label="通知群组">
          <el-select
            v-model="assignForm.channelIds"
            multiple
            collapse-tags
            filterable
            clearable
            placeholder="请选择要通知的群组"
            style="width: 100%"
          >
            <el-option
              v-for="item in alertChannelOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
          <div class="form-tip">取消所有选择后提交，表示清空这些产品的告警群组。</div>
        </el-form-item>
        <el-alert
          :closable="false"
          type="info"
          show-icon
          :title="'已选择 ' + assignForm.appIds.length + ' 个产品'"
        />
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton
            variant="primary"
            size="sm"
            :loading="assignSubmitting"
            @click="submitAssign"
          >
            确定
          </AppButton>
          <AppButton
            variant="secondary"
            size="sm"
            :disabled="assignSubmitting"
            @click="assignOpen = false"
          >
            取消
          </AppButton>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.monitor-app-page {
  min-width: 0;
}

.overview-row {
  margin-bottom: 18px;
}

.overview-card {
  margin-bottom: 12px;
}

.overview-card.online {
  border-left: 4px solid var(--color-success);
}

.overview-card.offline {
  border-left: 4px solid var(--color-danger);
}

.overview-label {
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.overview-value {
  margin-top: 10px;
  font-size: 30px;
  font-weight: var(--font-weight-semibold);
  color: var(--color-text);
}

.app-query-form {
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
  width: 220px;
}

.query-field--keyword {
  width: 280px;
}

.query-field--status {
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

.monitor-app-page__table {
  min-width: 0;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.app-edit-form :deep(.el-form-item__label) {
  white-space: nowrap;
}

.form-tip {
  margin-top: 6px;
  font-size: var(--font-size-xs);
  line-height: 1.6;
  color: var(--color-muted);
}

.empty-text {
  color: var(--color-muted);
}

.upload-icon {
  margin-bottom: 8px;
  color: var(--color-text-secondary);
}

.dialog-footer {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}

@media (max-width: 768px) {
  .app-query-form {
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
  .query-field--keyword,
  .query-field--status {
    width: 100%;
  }

  .query-toolbar {
    justify-content: flex-start;
  }
}
</style>
