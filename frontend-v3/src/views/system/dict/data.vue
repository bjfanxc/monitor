<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { FormInstance, FormRules, TagProps } from 'element-plus'
import { vLoading } from 'element-plus'
import { Download, Pencil, Plus, Search, Trash2, X } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import {
  addData,
  delData,
  getData,
  listData,
  updateData,
} from '@/api/system/dict/data'
import {
  getType as getDictType,
  optionselect as getDictOptionselect,
  type SysDictType,
} from '@/api/system/dict/type'
import { parseTime, resetForm } from '@/utils/ruoyi'
import { download } from '@/utils/request'
import tab from '@/utils/tab'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'
import { useDictStore } from '@/stores/dict'
import type { DictRawData } from '@/types/dict'

defineOptions({ name: 'SystemDictData' })

interface DictDataQuery {
  pageNum: number
  pageSize: number
  dictType?: string
  dictLabel?: string
  status?: string
}

interface ListClassOption {
  value: string
  label: string
}

function createDefaultForm(): DictRawData {
  return {
    dictCode: undefined,
    dictType: undefined,
    dictLabel: undefined,
    dictValue: undefined,
    cssClass: undefined,
    listClass: 'default',
    dictSort: 0,
    status: '0',
    remark: undefined,
  }
}

const listClassOptions: ListClassOption[] = [
  { value: 'default', label: '默认' },
  { value: 'primary', label: '主要' },
  { value: 'success', label: '成功' },
  { value: 'info', label: '信息' },
  { value: 'warning', label: '警告' },
  { value: 'danger', label: '危险' },
]

const tagTypes = ['primary', 'success', 'info', 'warning', 'danger'] as const

const route = useRoute()
const dictStore = useDictStore()

const loading = ref(false)
const showSearch = ref(true)
const ids = ref<number[]>([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const dataList = ref<DictRawData[]>([])
const defaultDictType = ref('')
const title = ref('')
const open = ref(false)
const submitting = ref(false)
const typeOptions = ref<SysDictType[]>([])

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()

const queryParams = reactive<DictDataQuery>({
  pageNum: 1,
  pageSize: 10,
  dictType: undefined,
  dictLabel: undefined,
  status: undefined,
})

const form = ref<DictRawData>(createDefaultForm())

const dict = reactive<{ sys_normal_disable: DictItem[] }>({
  sys_normal_disable: [],
})

const rules: FormRules = {
  dictLabel: [{ required: true, message: '数据标签不能为空', trigger: 'blur' }],
  dictValue: [{ required: true, message: '数据键值不能为空', trigger: 'blur' }],
  dictSort: [{ required: true, message: '数据顺序不能为空', trigger: 'blur' }],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_normal_disable')
  dict.sys_normal_disable = result.sys_normal_disable.value
}

function resolveTagType(listClass?: string): TagProps['type'] {
  if (listClass && (tagTypes as readonly string[]).includes(listClass)) {
    return listClass as TagProps['type']
  }
  return 'primary'
}

function showPlainLabel(row: DictRawData): boolean {
  const listClass = row.listClass
  const cssClass = row.cssClass
  return (
    (listClass === '' || listClass === 'default') &&
    (cssClass === '' || cssClass === null || cssClass === undefined)
  )
}

/** 查询字典类型详细 */
function loadType(dictId: string | number): void {
  getDictType(dictId)
    .then((response) => {
      const dictType = response.data?.dictType
      queryParams.dictType = dictType
      defaultDictType.value = dictType ?? ''
      void getList()
    })
    .catch((error) => {
      console.warn('[system/dict/data] 获取字典类型详情失败', error)
    })
}

/** 查询字典类型列表 */
function getTypeList(): void {
  getDictOptionselect()
    .then((response) => {
      typeOptions.value = response.data ?? []
    })
    .catch((error) => {
      console.warn('[system/dict/data] 获取字典类型选项失败', error)
    })
}

/** 查询字典数据列表 */
function getList(): Promise<void> {
  loading.value = true
  return listData(queryParams)
    .then((response) => {
      dataList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[system/dict/data] 获取字典数据列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery(): void {
  queryParams.pageNum = 1
  void getList()
}

function handleClose(): void {
  void tab.closeOpenPage({ path: '/system/dict' })
}

function resetQuery(): void {
  resetForm(queryFormRef.value)
  queryParams.dictType = defaultDictType.value
  handleQuery()
}

function handleSelectionChange(selection: DictRawData[]): void {
  ids.value = selection
    .map((item) => item.dictCode)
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
  title.value = '添加字典数据'
  form.value.dictType = queryParams.dictType
}

function handleUpdate(row?: DictRawData): void {
  reset()
  const dictCode = row?.dictCode ?? ids.value
  if (dictCode === undefined || (Array.isArray(dictCode) && dictCode.length === 0)) {
    return
  }
  getData(dictCode)
    .then((response) => {
      form.value = { ...createDefaultForm(), ...(response.data ?? {}) }
      open.value = true
      title.value = '修改字典数据'
    })
    .catch((error) => {
      console.warn('[system/dict/data] 获取字典数据详情失败', error)
    })
}

function removeDictCache(): void {
  if (queryParams.dictType) {
    dictStore.removeDict(queryParams.dictType)
  }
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
    if (form.value.dictCode !== undefined && form.value.dictCode !== null) {
      await updateData(form.value)
      removeDictCache()
      modal.msgSuccess('修改成功')
    } else {
      await addData(form.value)
      removeDictCache()
      modal.msgSuccess('新增成功')
    }
    open.value = false
    await getList()
  } catch (error) {
    console.warn('[system/dict/data] 保存字典数据失败', error)
  } finally {
    submitting.value = false
  }
}

function cancel(): void {
  open.value = false
  reset()
}

function handleDelete(row?: DictRawData): void {
  const dictCodes = row?.dictCode ?? ids.value
  modal
    .confirm('是否确认删除字典编码为"' + dictCodes + '"的数据项？')
    .then(() => delData(dictCodes))
    .then(() => {
      void getList()
      modal.msgSuccess('删除成功')
      removeDictCache()
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function handleExport(): void {
  download('system/dict/data/export', { ...queryParams }, `data_${new Date().getTime()}.xlsx`)
}

onMounted(() => {
  const dictId = Array.isArray(route.params.dictId)
    ? route.params.dictId[0]
    : route.params.dictId
  if (dictId) {
    loadType(dictId)
  }
  getTypeList()
  void loadDict().catch((error) => {
    console.warn('[system/dict/data] 加载字典 sys_normal_disable 失败', error)
  })
})
</script>

<template>
  <div class="page-container dict-data-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="字典数据"
      description="维护当前字典类型下的数据项、标签样式与显示顺序。"
    />

    <AppCard class="dict-data-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="68px"
        class="dict-data-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="字典名称" prop="dictType">
          <el-select
            v-model="queryParams.dictType"
            class="query-field query-field--select"
            placeholder="请选择字典名称"
          >
            <el-option
              v-for="item in typeOptions"
              :key="item.dictId"
              :label="item.dictName"
              :value="item.dictType ?? ''"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="字典标签" prop="dictLabel">
          <el-input
            v-model="queryParams.dictLabel"
            class="query-field"
            placeholder="请输入字典标签"
            clearable
          />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select
            v-model="queryParams.status"
            class="query-field query-field--select"
            placeholder="数据状态"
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
          <AppButton variant="secondary" size="sm" @click="handleClose">
            <template #icon><X :size="14" /></template>
            关闭
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="dict-data-page__table" padding="sm">
      <el-table
        v-loading="loading"
        :data="dataList"
        class="dict-data-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="字典编码" align="center" prop="dictCode" width="110" />
        <el-table-column label="字典标签" align="center" prop="dictLabel">
          <template #default="scope">
            <span v-if="showPlainLabel(scope.row)">{{ scope.row.dictLabel }}</span>
            <el-tag v-else :type="resolveTagType(scope.row.listClass)" :class="scope.row.cssClass">
              {{ scope.row.dictLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="字典键值" align="center" prop="dictValue" />
        <el-table-column label="字典排序" align="center" prop="dictSort" width="110" />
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
          width="160"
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
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="字典类型">
          <el-input v-model="form.dictType" :disabled="true" />
        </el-form-item>
        <el-form-item label="数据标签" prop="dictLabel">
          <el-input v-model="form.dictLabel" placeholder="请输入数据标签" />
        </el-form-item>
        <el-form-item label="数据键值" prop="dictValue">
          <el-input v-model="form.dictValue" placeholder="请输入数据键值" />
        </el-form-item>
        <el-form-item label="样式属性" prop="cssClass">
          <el-input v-model="form.cssClass" placeholder="请输入样式属性" />
        </el-form-item>
        <el-form-item label="显示排序" prop="dictSort">
          <el-input-number
            v-model="form.dictSort"
            controls-position="right"
            :min="0"
          />
        </el-form-item>
        <el-form-item label="回显样式" prop="listClass">
          <el-select v-model="form.listClass">
            <el-option
              v-for="item in listClassOptions"
              :key="item.value"
              :label="item.label + '(' + item.value + ')'"
              :value="item.value"
            />
          </el-select>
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
  </div>
</template>

<style scoped lang="scss">
.dict-data-page {
  min-width: 0;
}

.dict-data-query-form {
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

.dict-data-page__table {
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
  .dict-data-query-form {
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
