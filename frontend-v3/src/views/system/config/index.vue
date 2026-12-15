<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { vLoading } from 'element-plus'
import { Download, Pencil, Plus, RefreshCw, Search, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import {
  addConfig,
  delConfig,
  getConfig,
  listConfig,
  refreshCache,
  updateConfig,
  type SysConfig,
} from '@/api/system/config'
import { addDateRange, parseTime, resetForm, type DateRangeParams } from '@/utils/ruoyi'
import { download } from '@/utils/request'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'SystemConfig' })

interface ConfigQuery extends DateRangeParams {
  pageNum: number
  pageSize: number
  configName?: string
  configKey?: string
  configType?: string
}

function createDefaultForm(): SysConfig {
  return {
    configId: undefined,
    configName: '',
    configKey: '',
    configValue: '',
    configType: 'Y',
    remark: '',
  }
}

const loading = ref(false)
const showSearch = ref(true)
const ids = ref<number[]>([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const configList = ref<SysConfig[]>([])
const dateRange = ref<string[]>([])
const open = ref(false)
const title = ref('')
const submitting = ref(false)

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()

const queryParams = reactive<ConfigQuery>({
  pageNum: 1,
  pageSize: 10,
  configName: undefined,
  configKey: undefined,
  configType: undefined,
})

const form = ref<SysConfig>(createDefaultForm())

const dict = reactive<{ sys_yes_no: DictItem[] }>({
  sys_yes_no: [],
})

const rules: FormRules = {
  configName: [{ required: true, message: '参数名称不能为空', trigger: 'blur' }],
  configKey: [{ required: true, message: '参数键名不能为空', trigger: 'blur' }],
  configValue: [{ required: true, message: '参数键值不能为空', trigger: 'blur' }],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_yes_no')
  dict.sys_yes_no = result.sys_yes_no.value
}

function getList(): Promise<void> {
  loading.value = true
  return listConfig(addDateRange(queryParams, dateRange.value))
    .then((response) => {
      configList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[system/config] 获取参数配置列表失败', error)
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
  dateRange.value = []
  handleQuery()
}

function handleSelectionChange(selection: SysConfig[]): void {
  ids.value = selection
    .map((item) => item.configId)
    .filter((id): id is number => typeof id === 'number')
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

function reset(): void {
  form.value = createDefaultForm()
  void nextTick(() => {
    formRef.value?.clearValidate()
  })
}

function handleAdd(): void {
  reset()
  open.value = true
  title.value = '添加参数'
}

function handleUpdate(row?: SysConfig): void {
  reset()
  const configId = row?.configId ?? ids.value[0]
  if (configId === undefined) return
  getConfig(configId)
    .then((response) => {
      form.value = { ...createDefaultForm(), ...(response.data ?? {}) }
      open.value = true
      title.value = '修改参数'
    })
    .catch((error) => {
      console.warn('[system/config] 获取参数配置详情失败', error)
    })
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
    if (form.value.configId !== undefined && form.value.configId !== null) {
      await updateConfig(form.value)
      modal.msgSuccess('修改成功')
    } else {
      await addConfig(form.value)
      modal.msgSuccess('新增成功')
    }
    open.value = false
    await getList()
  } catch (error) {
    console.warn('[system/config] 保存参数配置失败', error)
  } finally {
    submitting.value = false
  }
}

function cancel(): void {
  open.value = false
  reset()
}

function handleDelete(row?: SysConfig): void {
  const configIds = row?.configId ?? ids.value
  modal
    .confirm(`是否确认删除参数编号为"${configIds}"的数据项？`)
    .then(() => delConfig(configIds))
    .then(() => {
      void getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function handleExport(): void {
  download('system/config/export', { ...queryParams }, `config_${new Date().getTime()}.xlsx`)
}

function handleRefreshCache(): void {
  refreshCache()
    .then(() => {
      modal.msgSuccess('刷新成功')
    })
    .catch((error) => {
      console.warn('[system/config] 刷新参数缓存失败', error)
    })
}

onMounted(() => {
  void getList()
  void loadDict().catch((error) => {
    console.warn('[system/config] 加载字典 sys_yes_no 失败', error)
  })
})
</script>

<template>
  <div class="page-container config-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="参数设置"
      description="管理系统运行参数，支持按参数名称、键名与系统内置类型检索。"
    />

    <AppCard class="config-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="68px"
        class="config-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="参数名称" prop="configName">
          <el-input
            v-model="queryParams.configName"
            class="query-field"
            placeholder="请输入参数名称"
            clearable
          />
        </el-form-item>
        <el-form-item label="参数键名" prop="configKey">
          <el-input
            v-model="queryParams.configKey"
            class="query-field"
            placeholder="请输入参数键名"
            clearable
          />
        </el-form-item>
        <el-form-item label="系统内置" prop="configType">
          <el-select
            v-model="queryParams.configType"
            class="query-field query-field--select"
            placeholder="请选择系统内置"
            clearable
          >
            <el-option
              v-for="item in dict.sys_yes_no"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="创建时间">
          <el-date-picker
            v-model="dateRange"
            class="query-field query-field--date"
            type="daterange"
            range-separator="-"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
          />
        </el-form-item>
        <el-form-item>
          <div class="query-form-actions">
            <AppButton variant="primary" size="sm" @click="handleQuery">
              <template #icon><Search :size="14" /></template>
              搜索
            </AppButton>
            <AppButton variant="secondary" size="sm" @click="resetQuery">
              重置
            </AppButton>
          </div>
        </el-form-item>
      </el-form>

      <div class="query-toolbar">
        <div class="query-toolbar__actions">
          <AppButton
            v-hasPermi="['system:config:add']"
            variant="primary"
            size="sm"
            @click="handleAdd"
          >
            <template #icon><Plus :size="14" /></template>
            新增
          </AppButton>
          <AppButton
            v-hasPermi="['system:config:edit']"
            variant="secondary"
            size="sm"
            :disabled="single"
            @click="handleUpdate()"
          >
            <template #icon><Pencil :size="14" /></template>
            修改
          </AppButton>
          <AppButton
            v-hasPermi="['system:config:remove']"
            variant="danger"
            size="sm"
            :disabled="multiple"
            @click="handleDelete()"
          >
            <template #icon><Trash2 :size="14" /></template>
            删除
          </AppButton>
          <AppButton
            v-hasPermi="['system:config:export']"
            variant="outline"
            size="sm"
            @click="handleExport"
          >
            <template #icon><Download :size="14" /></template>
            导出
          </AppButton>
          <AppButton
            v-hasPermi="['system:config:remove']"
            variant="outline"
            size="sm"
            @click="handleRefreshCache"
          >
            <template #icon><RefreshCw :size="14" /></template>
            刷新缓存
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="config-page__table" padding="sm">
      <el-table
        v-loading="loading"
        :data="configList"
        class="config-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="参数主键" align="center" prop="configId" width="100" />
        <el-table-column
          label="参数名称"
          align="center"
          prop="configName"
          :show-overflow-tooltip="true"
        />
        <el-table-column
          label="参数键名"
          align="center"
          prop="configKey"
          :show-overflow-tooltip="true"
        />
        <el-table-column
          label="参数键值"
          align="center"
          prop="configValue"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="系统内置" align="center" prop="configType" width="100">
          <template #default="scope">
            <DictTag :options="dict.sys_yes_no" :value="scope.row.configType" />
          </template>
        </el-table-column>
        <el-table-column
          label="备注"
          align="center"
          prop="remark"
          :show-overflow-tooltip="true"
        />
        <el-table-column
          label="创建时间"
          align="center"
          prop="createTime"
          width="180"
        >
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column
          label="操作"
          align="center"
          width="160"
          class-name="small-padding fixed-width"
        >
          <template #default="scope">
            <el-button
              v-hasPermi="['system:config:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['system:config:remove']"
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

    <el-dialog
      v-model="open"
      :title="title"
      width="500px"
      append-to-body
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="参数名称" prop="configName">
          <el-input v-model="form.configName" placeholder="请输入参数名称" />
        </el-form-item>
        <el-form-item label="参数键名" prop="configKey">
          <el-input v-model="form.configKey" placeholder="请输入参数键名" />
        </el-form-item>
        <el-form-item label="参数键值" prop="configValue">
          <el-input v-model="form.configValue" placeholder="请输入参数键值" />
        </el-form-item>
        <el-form-item label="系统内置" prop="configType">
          <el-radio-group v-model="form.configType">
            <el-radio v-for="item in dict.sys_yes_no" :key="item.value" :value="item.value">
              {{ item.label }}
            </el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            placeholder="请输入内容"
            :rows="3"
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
  </div>
</template>

<style scoped lang="scss">
.config-page {
  min-width: 0;
}

.config-query-form {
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

:deep(.el-date-editor.query-field--date) {
  width: 260px;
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

.config-page__table {
  min-width: 0;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.dialog-footer {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}

@media (max-width: 768px) {
  .config-query-form {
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
  .query-field--select,
  :deep(.el-date-editor.query-field--date) {
    width: 100%;
  }

  .query-toolbar {
    justify-content: flex-start;
  }
}
</style>
