<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { vLoading } from 'element-plus'
import { Pencil, Plus, Search, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import {
  addPlan,
  delPlan,
  getPlan,
  listPlan,
  updatePlan,
  type MonitorPlan,
  type MonitorPlanQuery,
} from '@/api/monitor/plan'
import { resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'MonitorPlan' })

function createDefaultForm(): MonitorPlan {
  return {
    id: undefined,
    planCode: undefined,
    planName: undefined,
    maxAlertChannels: 0,
    maxApps: 0,
    scanIntervalMinutes: 5,
    sortOrder: 0,
    isDefault: 0,
    status: '0',
    remark: undefined,
  }
}

const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)
const single = ref(true)
const multiple = ref(true)
const ids = ref<number[]>([])
const planList = ref<MonitorPlan[]>([])
const title = ref('')
const open = ref(false)
const submitting = ref(false)

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()

const queryParams = reactive<MonitorPlanQuery>({
  pageNum: 1,
  pageSize: 10,
  planCode: undefined,
  planName: undefined,
  status: undefined,
})

const form = ref<MonitorPlan>(createDefaultForm())

const dict = reactive<{ sys_normal_disable: DictItem[] }>({
  sys_normal_disable: [],
})

const rules: FormRules = {
  planCode: [{ required: true, message: '套餐编码不能为空', trigger: 'blur' }],
  planName: [{ required: true, message: '套餐名称不能为空', trigger: 'blur' }],
  maxAlertChannels: [{ required: true, message: '群组上限不能为空', trigger: 'blur' }],
  maxApps: [{ required: true, message: '应用上限不能为空', trigger: 'blur' }],
  scanIntervalMinutes: [{ required: true, message: '扫描间隔不能为空', trigger: 'blur' }],
  sortOrder: [{ required: true, message: '排序号不能为空', trigger: 'blur' }],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_normal_disable')
  dict.sys_normal_disable = result.sys_normal_disable.value
}

function getList(): Promise<void> {
  loading.value = true
  return listPlan(queryParams)
    .then((response) => {
      planList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[monitor/plan] 获取套餐列表失败', error)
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

function handleSelectionChange(selection: MonitorPlan[]): void {
  ids.value = selection
    .map((item) => item.id)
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
  title.value = '新增套餐'
}

function handleUpdate(row?: MonitorPlan): void {
  reset()
  const id = row?.id ?? ids.value[0]
  if (id === undefined) return
  getPlan(id)
    .then((response) => {
      form.value = { ...createDefaultForm(), ...(response.data ?? {}) }
      open.value = true
      title.value = '修改套餐'
    })
    .catch((error) => {
      console.warn('[monitor/plan] 获取套餐详情失败', error)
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
    const isUpdate = form.value.id !== undefined && form.value.id !== null
    if (isUpdate) {
      await updatePlan(form.value)
    } else {
      await addPlan(form.value)
    }
    modal.msgSuccess(isUpdate ? '修改成功' : '新增成功')
    open.value = false
    await getList()
  } catch (error) {
    console.warn('[monitor/plan] 保存套餐失败', error)
  } finally {
    submitting.value = false
  }
}

function handleDelete(row?: MonitorPlan): void {
  const planIds = row?.id ?? ids.value
  modal
    .confirm(`是否确认删除套餐编号为"${planIds}"的数据项？`)
    .then(() => delPlan(planIds))
    .then(() => {
      modal.msgSuccess('删除成功')
      void getList()
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function cancel(): void {
  open.value = false
  reset()
}

onMounted(() => {
  void getList()
  void loadDict().catch((error) => {
    console.warn('[monitor/plan] 加载字典 sys_normal_disable 失败', error)
  })
})
</script>

<template>
  <div class="page-container plan-page">
    <AppPageHeader
      eyebrow="MONITOR"
      title="套餐管理"
      description="配置监控套餐的应用上限、群组上限与扫描间隔。"
    />

    <AppCard class="plan-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="80px"
        class="plan-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="套餐编码" prop="planCode">
          <el-input
            v-model="queryParams.planCode"
            class="query-field"
            placeholder="请输入套餐编码"
            clearable
          />
        </el-form-item>
        <el-form-item label="套餐名称" prop="planName">
          <el-input
            v-model="queryParams.planName"
            class="query-field"
            placeholder="请输入套餐名称"
            clearable
          />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select
            v-model="queryParams.status"
            class="query-field query-field--select"
            placeholder="请选择状态"
            clearable
          >
            <el-option
              v-for="item in dict.sys_normal_disable"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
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
            v-hasPermi="['monitor:plan:add']"
            variant="primary"
            size="sm"
            @click="handleAdd"
          >
            <template #icon><Plus :size="14" /></template>
            新增
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:plan:edit']"
            variant="secondary"
            size="sm"
            :disabled="single"
            @click="handleUpdate()"
          >
            <template #icon><Pencil :size="14" /></template>
            修改
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:plan:remove']"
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

    <AppCard class="plan-page__table" padding="sm">
      <el-table
        v-loading="loading"
        :data="planList"
        class="plan-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="ID" align="center" prop="id" width="80" />
        <el-table-column label="套餐编码" align="center" prop="planCode" min-width="120" />
        <el-table-column label="套餐名称" align="center" prop="planName" min-width="140" />
        <el-table-column label="群组上限" align="center" prop="maxAlertChannels" width="110" />
        <el-table-column label="应用上限" align="center" prop="maxApps" width="110" />
        <el-table-column label="扫描间隔(分钟)" align="center" prop="scanIntervalMinutes" width="130" />
        <el-table-column label="排序" align="center" prop="sortOrder" width="80" />
        <el-table-column label="默认套餐" align="center" prop="isDefault" width="100">
          <template #default="scope">
            <el-tag :type="scope.row.isDefault === 1 ? 'success' : 'info'">
              {{ scope.row.isDefault === 1 ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" prop="status" width="100">
          <template #default="scope">
            <DictTag :options="dict.sys_normal_disable" :value="scope.row.status" />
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
          width="180"
        >
          <template #default="scope">
            <el-button
              v-hasPermi="['monitor:plan:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['monitor:plan:remove']"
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

    <el-dialog v-model="open" :title="title" width="640px" append-to-body destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="套餐编码" prop="planCode">
              <el-input
                v-model="form.planCode"
                placeholder="例如 test / pro"
                :disabled="form.id !== undefined"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="套餐名称" prop="planName">
              <el-input v-model="form.planName" placeholder="请输入套餐名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="群组上限" prop="maxAlertChannels">
              <el-input-number
                v-model="form.maxAlertChannels"
                :min="0"
                :step="1"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="应用上限" prop="maxApps">
              <el-input-number
                v-model="form.maxApps"
                :min="0"
                :step="1"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="扫描间隔(分钟)" prop="scanIntervalMinutes">
              <el-input-number
                v-model="form.scanIntervalMinutes"
                :min="1"
                :step="1"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序号" prop="sortOrder">
              <el-input-number
                v-model="form.sortOrder"
                :min="0"
                :step="1"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="默认套餐" prop="isDefault">
              <el-radio-group v-model="form.isDefault">
                <el-radio :value="1">是</el-radio>
                <el-radio :value="0">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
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
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input
                v-model="form.remark"
                type="textarea"
                :rows="4"
                placeholder="请输入备注"
              />
            </el-form-item>
          </el-col>
        </el-row>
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
.plan-page {
  min-width: 0;
}

.plan-query-form {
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

.plan-page__table {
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
  .plan-query-form {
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
