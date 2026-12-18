<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { vLoading } from 'element-plus'
import { Check, ChevronsUpDown, Pencil, Plus, Search, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import TreeSelect from '@/components/TreeSelect/index.vue'
import type { TreeSelectNormalized } from '@/components/TreeSelect/index.vue'
import {
  addDept,
  delDept,
  getDept,
  listDept,
  listDeptExcludeChild,
  updateDept,
  updateDeptSort,
  type SysDept,
} from '@/api/system/dept'
import { handleTree, parseTime, resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'SystemDept' })

interface DeptQuery {
  deptName?: string
  status?: string
}

function createDefaultForm(): SysDept {
  return {
    deptId: undefined,
    parentId: undefined,
    deptName: undefined,
    orderNum: undefined,
    leader: undefined,
    phone: undefined,
    email: undefined,
    status: '0',
  }
}

const loading = ref(false)
const showSearch = ref(true)
const deptList = ref<SysDept[]>([])
const deptOptions = ref<SysDept[]>([])
const title = ref('')
const open = ref(false)
const isExpandAll = ref(true)
const refreshTable = ref(true)
const submitting = ref(false)
let originalOrders: Record<string, unknown> = {}

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()

const queryParams = reactive<DeptQuery>({
  deptName: undefined,
  status: undefined,
})

const form = ref<SysDept>(createDefaultForm())

const dict = reactive<{ sys_normal_disable: DictItem[] }>({
  sys_normal_disable: [],
})

const rules: FormRules = {
  parentId: [{ required: true, message: '上级部门不能为空', trigger: 'blur' }],
  deptName: [{ required: true, message: '部门名称不能为空', trigger: 'blur' }],
  orderNum: [{ required: true, message: '显示排序不能为空', trigger: 'blur' }],
  email: [
    {
      type: 'email',
      message: '请输入正确的邮箱地址',
      trigger: ['blur', 'change'],
    },
  ],
  phone: [
    {
      pattern: /^1[3|4|5|6|7|8|9][0-9]\d{8}$/,
      message: '请输入正确的手机号码',
      trigger: 'blur',
    },
  ],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_normal_disable')
  dict.sys_normal_disable = result.sys_normal_disable.value
}

/** 递归记录原始排序 */
function recordOriginalOrders(list: SysDept[]): void {
  list.forEach((item) => {
    originalOrders[String(item.deptId)] = item.orderNum
    if (item.children && item.children.length) {
      recordOriginalOrders(item.children)
    }
  })
}

/** 转换部门数据结构 */
function normalizer(node: Record<string, unknown>): TreeSelectNormalized {
  const dept = node as unknown as SysDept
  if (dept.children && !dept.children.length) {
    delete dept.children
  }
  return {
    id: dept.deptId,
    label: dept.deptName,
    children: dept.children as unknown as TreeSelectNormalized[] | undefined,
  }
}

function canDeleteDept(row: SysDept): boolean {
  return Number(row.parentId) !== 0
}

/** 查询部门列表 */
function getList(): Promise<void> {
  loading.value = true
  return listDept(queryParams)
    .then((response) => {
      deptList.value = handleTree(response.data ?? [], 'deptId')
      originalOrders = {}
      recordOriginalOrders(deptList.value)
    })
    .catch((error) => {
      console.warn('[system/dept] 获取部门列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery(): void {
  void getList()
}

function resetQuery(): void {
  resetForm(queryFormRef.value)
  handleQuery()
}

function reset(): void {
  form.value = createDefaultForm()
  void nextTick(() => {
    formRef.value?.clearValidate()
  })
}

/** 新增按钮操作 */
function handleAdd(row?: SysDept): void {
  reset()
  if (row !== undefined) {
    form.value.parentId = row.deptId
  }
  open.value = true
  title.value = '添加部门'
  listDept()
    .then((response) => {
      deptOptions.value = handleTree(response.data ?? [], 'deptId')
    })
    .catch((error) => {
      console.warn('[system/dept] 获取上级部门选项失败', error)
    })
}

/** 展开/折叠操作 */
function toggleExpandAll(): void {
  refreshTable.value = false
  isExpandAll.value = !isExpandAll.value
  void nextTick(() => {
    refreshTable.value = true
  })
}

/** 修改按钮操作 */
function handleUpdate(row: SysDept): void {
  reset()
  if (row.deptId === undefined) return
  getDept(row.deptId)
    .then((response) => {
      form.value = { ...createDefaultForm(), ...(response.data ?? {}) }
      open.value = true
      title.value = '修改部门'
      return listDeptExcludeChild(row.deptId as number).then((res) => {
        deptOptions.value = handleTree(res.data ?? [], 'deptId')
        if (deptOptions.value.length === 0) {
          deptOptions.value.push({
            deptId: form.value.parentId,
            deptName: form.value.parentName,
            children: [],
          })
        }
      })
    })
    .catch((error) => {
      console.warn('[system/dept] 获取部门详情失败', error)
    })
}

/** 提交按钮 */
async function submitForm(): Promise<void> {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    if (form.value.deptId !== undefined && form.value.deptId !== null) {
      await updateDept(form.value)
      modal.msgSuccess('修改成功')
    } else {
      await addDept(form.value)
      modal.msgSuccess('新增成功')
    }
    open.value = false
    await getList()
  } catch (error) {
    console.warn('[system/dept] 保存部门失败', error)
  } finally {
    submitting.value = false
  }
}

function cancel(): void {
  open.value = false
  reset()
}

/** 保存排序 */
function handleSaveSort(): void {
  const changedDeptIds: number[] = []
  const changedOrderNums: Array<number | undefined> = []
  const collectChanged = (list: SysDept[]): void => {
    list.forEach((item) => {
      if (String(originalOrders[String(item.deptId)]) !== String(item.orderNum)) {
        if (item.deptId !== undefined) {
          changedDeptIds.push(item.deptId)
        }
        changedOrderNums.push(item.orderNum)
      }
      if (item.children && item.children.length) {
        collectChanged(item.children)
      }
    })
  }
  collectChanged(deptList.value)
  if (changedDeptIds.length === 0) {
    modal.msgWarning('未检测到排序修改')
    return
  }
  updateDeptSort({
    deptIds: changedDeptIds.join(','),
    orderNums: changedOrderNums.join(','),
  })
    .then(() => {
      modal.msgSuccess('排序保存成功')
      originalOrders = {}
      recordOriginalOrders(deptList.value)
    })
    .catch((error) => {
      console.warn('[system/dept] 保存排序失败', error)
    })
}

/** 删除按钮操作 */
function handleDelete(row: SysDept): void {
  modal
    .confirm('是否确认删除名称为"' + row.deptName + '"的数据项？')
    .then(() => {
      if (row.deptId === undefined) return
      return delDept(row.deptId)
    })
    .then(() => {
      void getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

onMounted(() => {
  void getList()
  void loadDict().catch((error) => {
    console.warn('[system/dept] 加载字典 sys_normal_disable 失败', error)
  })
})
</script>

<template>
  <div class="page-container dept-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="部门管理"
      description="维护组织部门层级、负责人信息与显示排序。"
    />

    <AppCard class="dept-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="72px"
        class="dept-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="部门名称" prop="deptName">
          <el-input
            v-model="queryParams.deptName"
            class="query-field"
            placeholder="请输入部门名称"
            clearable
          />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select
            v-model="queryParams.status"
            class="query-field query-field--select"
            placeholder="部门状态"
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
            v-hasPermi="['system:dept:add']"
            variant="primary"
            size="sm"
            @click="handleAdd()"
          >
            <template #icon><Plus :size="14" /></template>
            新增
          </AppButton>
          <AppButton
            v-hasPermi="['system:dept:edit']"
            variant="secondary"
            size="sm"
            @click="handleSaveSort"
          >
            <template #icon><Check :size="14" /></template>
            保存排序
          </AppButton>
          <AppButton variant="secondary" size="sm" @click="toggleExpandAll">
            <template #icon><ChevronsUpDown :size="14" /></template>
            展开/折叠
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="dept-page__table" padding="sm">
      <el-table
        v-if="refreshTable"
        v-loading="loading"
        :data="deptList"
        class="dept-table"
        row-key="deptId"
        :default-expand-all="isExpandAll"
        :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
      >
        <el-table-column prop="deptName" label="部门名称" width="260" />
        <el-table-column prop="orderNum" label="排序" width="200">
          <template #default="scope">
            <el-input-number
              v-model="scope.row.orderNum"
              controls-position="right"
              :min="0"
              size="small"
              class="dept-order-input"
            />
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <DictTag :options="dict.sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="创建时间" align="center" prop="createTime" width="200">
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
              v-hasPermi="['system:dept:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['system:dept:add']"
              link
              type="primary"
              size="small"
              :icon="Plus"
              @click="handleAdd(scope.row)"
            >
              新增
            </el-button>
            <el-button
              v-if="canDeleteDept(scope.row)"
              v-hasPermi="['system:dept:remove']"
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
    </AppCard>

    <el-dialog
      v-model="open"
      :title="title"
      width="600px"
      append-to-body
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-row>
          <el-col v-if="form.parentId !== 0" :span="24">
            <el-form-item label="上级部门" prop="parentId">
              <TreeSelect
                v-model="form.parentId"
                :options="deptOptions"
                :normalizer="normalizer"
                placeholder="选择上级部门"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="部门名称" prop="deptName">
              <el-input v-model="form.deptName" placeholder="请输入部门名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="显示排序" prop="orderNum">
              <el-input-number
                v-model="form.orderNum"
                controls-position="right"
                :min="0"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="负责人" prop="leader">
              <el-input
                v-model="form.leader"
                placeholder="请输入负责人"
                maxlength="20"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="phone">
              <el-input
                v-model="form.phone"
                placeholder="请输入联系电话"
                maxlength="11"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input
                v-model="form.email"
                placeholder="请输入邮箱"
                maxlength="50"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="部门状态">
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
.dept-page {
  min-width: 0;
}

.dept-query-form {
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

.dept-page__table {
  min-width: 0;
}

.dept-order-input {
  width: 88px;

  :deep(.el-input__wrapper) {
    padding: 0 6px;
  }
}

.dialog-footer {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}

@media (max-width: 768px) {
  .dept-query-form {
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
