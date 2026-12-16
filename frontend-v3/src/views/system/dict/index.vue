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
import DictDataDrawer from './detail.vue'
import {
  addType,
  delType,
  getType,
  listType,
  refreshCache,
  updateType,
  type SysDictType,
} from '@/api/system/dict/type'
import { addDateRange, parseTime, resetForm } from '@/utils/ruoyi'
import { download } from '@/utils/request'
import tab from '@/utils/tab'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'
import { useDictStore } from '@/stores/dict'

defineOptions({ name: 'SystemDict' })

interface DictQuery extends DateRangeParamsLike {
  pageNum: number
  pageSize: number
  dictName?: string
  dictType?: string
  status?: string
  params?: Record<string, unknown>
}

interface DateRangeParamsLike {
  params?: Record<string, unknown>
  [key: string]: unknown
}

function createDefaultForm(): SysDictType {
  return {
    dictId: undefined,
    dictName: undefined,
    dictType: undefined,
    status: '0',
    remark: undefined,
  }
}

const dictStore = useDictStore()

const loading = ref(false)
const showSearch = ref(true)
const ids = ref<number[]>([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const typeList = ref<SysDictType[]>([])
const open = ref(false)
const title = ref('')
const submitting = ref(false)
const dateRange = ref<string[]>([])
const drawerVisible = ref(false)
const drawerRow = ref<SysDictType>({})

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()

const queryParams = reactive<DictQuery>({
  pageNum: 1,
  pageSize: 10,
  dictName: undefined,
  dictType: undefined,
  status: undefined,
})

const form = ref<SysDictType>(createDefaultForm())

const dict = reactive<{ sys_normal_disable: DictItem[] }>({
  sys_normal_disable: [],
})

const rules: FormRules = {
  dictName: [{ required: true, message: '字典名称不能为空', trigger: 'blur' }],
  dictType: [{ required: true, message: '字典类型不能为空', trigger: 'blur' }],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_normal_disable')
  dict.sys_normal_disable = result.sys_normal_disable.value
}

function getList(): Promise<void> {
  loading.value = true
  return listType(addDateRange(queryParams, dateRange.value))
    .then((response) => {
      typeList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[system/dict] 获取字典类型列表失败', error)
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
  dateRange.value = []
  resetForm(queryFormRef.value)
  queryParams.params = undefined
  handleQuery()
}

function handleSelectionChange(selection: SysDictType[]): void {
  ids.value = selection
    .map((item) => item.dictId)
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
  title.value = '添加字典类型'
}

function handleUpdate(row?: SysDictType): void {
  reset()
  const dictId = row?.dictId ?? ids.value
  if (dictId === undefined) return
  getType(dictId)
    .then((response) => {
      form.value = { ...createDefaultForm(), ...(response.data ?? {}) }
      open.value = true
      title.value = '修改字典类型'
    })
    .catch((error) => {
      console.warn('[system/dict] 获取字典类型详情失败', error)
    })
}

function viewData(row: SysDictType): void {
  drawerRow.value = row
  drawerVisible.value = true
}

function handleDataList(row: SysDictType): void {
  void tab.openPage('字典数据', '/system/dict-data/index/' + row.dictId)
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
    if (form.value.dictId !== undefined && form.value.dictId !== null) {
      await updateType(form.value)
      modal.msgSuccess('修改成功')
    } else {
      await addType(form.value)
      modal.msgSuccess('新增成功')
    }
    open.value = false
    await getList()
  } catch (error) {
    console.warn('[system/dict] 保存字典类型失败', error)
  } finally {
    submitting.value = false
  }
}

function cancel(): void {
  open.value = false
  reset()
}

function handleDelete(row?: SysDictType): void {
  const dictIds = row?.dictId ?? ids.value
  modal
    .confirm('是否确认删除字典编号为"' + dictIds + '"的数据项？')
    .then(() => delType(dictIds))
    .then(() => {
      void getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function handleExport(): void {
  download('system/dict/type/export', { ...queryParams }, `type_${new Date().getTime()}.xlsx`)
}

function handleRefreshCache(): void {
  refreshCache()
    .then(() => {
      modal.msgSuccess('刷新成功')
      dictStore.cleanDict()
    })
    .catch((error) => {
      console.warn('[system/dict] 刷新字典缓存失败', error)
    })
}

onMounted(() => {
  void getList()
  void loadDict().catch((error) => {
    console.warn('[system/dict] 加载字典 sys_normal_disable 失败', error)
  })
})
</script>

<template>
  <div class="page-container dict-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="字典管理"
      description="维护字典类型及其数据项，支持缓存刷新。"
    />

    <AppCard class="dict-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="72px"
        class="dict-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="字典名称" prop="dictName">
          <el-input
            v-model="queryParams.dictName"
            class="query-field"
            placeholder="请输入字典名称"
            clearable
          />
        </el-form-item>
        <el-form-item label="字典类型" prop="dictType">
          <el-input
            v-model="queryParams.dictType"
            class="query-field"
            placeholder="请输入字典类型"
            clearable
          />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select
            v-model="queryParams.status"
            class="query-field query-field--select"
            placeholder="字典状态"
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
        <el-form-item label="创建时间">
          <el-date-picker
            v-model="dateRange"
            class="query-field query-field--date"
            value-format="YYYY-MM-DD"
            type="daterange"
            range-separator="-"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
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
            v-hasPermi="['system:dict:add']"
            variant="primary"
            size="sm"
            @click="handleAdd"
          >
            <template #icon><Plus :size="14" /></template>
            新增
          </AppButton>
          <AppButton
            v-hasPermi="['system:dict:edit']"
            variant="secondary"
            size="sm"
            :disabled="single"
            @click="handleUpdate()"
          >
            <template #icon><Pencil :size="14" /></template>
            修改
          </AppButton>
          <AppButton
            v-hasPermi="['system:dict:remove']"
            variant="danger"
            size="sm"
            :disabled="multiple"
            @click="handleDelete()"
          >
            <template #icon><Trash2 :size="14" /></template>
            删除
          </AppButton>
          <AppButton
            v-hasPermi="['system:dict:export']"
            variant="outline"
            size="sm"
            @click="handleExport"
          >
            <template #icon><Download :size="14" /></template>
            导出
          </AppButton>
          <AppButton
            v-hasPermi="['system:dict:remove']"
            variant="danger"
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

    <AppCard class="dict-page__table" padding="sm">
      <el-table
        v-loading="loading"
        :data="typeList"
        class="dict-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="字典编号" align="center" prop="dictId" width="100" />
        <el-table-column
          label="字典名称"
          align="center"
          prop="dictName"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="字典类型" align="center" :show-overflow-tooltip="true">
          <template #default="scope">
            <a class="link-type dict-type-link" @click="viewData(scope.row)">
              {{ scope.row.dictType }}
            </a>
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
          :show-overflow-tooltip="true"
        />
        <el-table-column label="创建时间" align="center" prop="createTime" width="180">
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column
          label="操作"
          align="center"
          width="220"
          class-name="small-padding fixed-width"
        >
          <template #default="scope">
            <el-button
              v-hasPermi="['system:dict:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['system:dict:edit']"
              link
              type="primary"
              size="small"
              @click="handleDataList(scope.row)"
            >
              列表
            </el-button>
            <el-button
              v-hasPermi="['system:dict:remove']"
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

    <el-dialog v-model="open" :title="title" width="500px" append-to-body destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="字典名称" prop="dictName">
          <el-input v-model="form.dictName" placeholder="请输入字典名称" />
        </el-form-item>
        <el-form-item prop="dictType">
          <template #label>
            <el-tooltip content="数据存储中的Key值，如：sys_user_sex" placement="top">
              <span class="label-with-tip">字典类型</span>
            </el-tooltip>
          </template>
          <el-input v-model="form.dictType" placeholder="请输入字典类型" maxlength="100" />
        </el-form-item>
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
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" placeholder="请输入内容" :rows="3" />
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

    <DictDataDrawer v-model:visible="drawerVisible" :row="drawerRow" />
  </div>
</template>

<style scoped lang="scss">
.dict-page {
  min-width: 0;
}

.dict-query-form {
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

.query-field--date {
  width: 240px;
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

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.dict-type-link {
  color: var(--color-accent, #a78bfa);
  cursor: pointer;
}

.dict-type-link:hover {
  text-decoration: underline;
}

.label-with-tip {
  cursor: help;
  border-bottom: 1px dashed var(--color-text-secondary);
}

.dialog-footer {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}

@media (max-width: 768px) {
  .dict-query-form {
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
  .query-field--date {
    width: 100%;
  }

  .query-toolbar {
    justify-content: flex-start;
  }
}
</style>
