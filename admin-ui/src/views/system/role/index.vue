<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { FormInstance, FormRules, TreeInstance } from 'element-plus'
import { vLoading } from 'element-plus'
import {
  CircleCheck,
  CircleHelp,
  Download,
  MoreHorizontal,
  Pencil,
  Plus,
  Search,
  Trash2,
  UserRound,
} from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import {
  addRole,
  changeRoleStatus,
  dataScope,
  delRole,
  deptTreeSelect,
  getRole,
  listRole,
  updateRole,
  type DeptTreeOption,
  type RoleQuery,
  type SysRole,
} from '@/api/system/role'
import {
  roleMenuTreeselect,
  treeselect as menuTreeselect,
  type MenuTreeOption,
} from '@/api/system/menu'
import { addDateRange, parseTime, resetForm } from '@/utils/ruoyi'
import { download } from '@/utils/request'
import { checkPermi } from '@/utils/permission'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'SystemRole' })

interface DataScopeOption {
  value: string
  label: string
}

function createDefaultForm(): SysRole {
  return {
    roleId: undefined,
    roleName: undefined,
    roleKey: undefined,
    roleSort: 0,
    dataScope: '1',
    menuCheckStrictly: true,
    deptCheckStrictly: true,
    menuIds: [],
    deptIds: [],
    status: '0',
  }
}

const router = useRouter()

const loading = ref(false)
const showSearch = ref(true)
const ids = ref<number[]>([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const roleList = ref<SysRole[]>([])
const open = ref(false)
const openDataScope = ref(false)
const title = ref('')
const submitting = ref(false)
const dataScopeSubmitting = ref(false)

const menuExpand = ref(false)
const menuNodeAll = ref(false)
const deptExpand = ref(true)
const deptNodeAll = ref(false)
const menuOptions = ref<MenuTreeOption[]>([])
const deptOptions = ref<DeptTreeOption[]>([])
const dateRange = ref<string[]>([])

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()
const menuTreeRef = ref<TreeInstance>()
const deptTreeRef = ref<TreeInstance>()

const dataScopeOptions: DataScopeOption[] = [
  { value: '1', label: '全部数据权限' },
  { value: '2', label: '自定数据权限' },
  { value: '3', label: '本部门数据权限' },
  { value: '4', label: '本部门及以下数据权限' },
  { value: '5', label: '仅本人数据权限' },
]

const queryParams = reactive<RoleQuery>({
  pageNum: 1,
  pageSize: 10,
  roleName: undefined,
  roleKey: undefined,
  status: undefined,
})

const form = ref<SysRole>(createDefaultForm())

const dict = reactive<{ sys_normal_disable: DictItem[] }>({
  sys_normal_disable: [],
})

const rules: FormRules = {
  roleName: [{ required: true, message: '角色名称不能为空', trigger: 'blur' }],
  roleKey: [{ required: true, message: '权限字符不能为空', trigger: 'blur' }],
  roleSort: [{ required: true, message: '角色顺序不能为空', trigger: 'blur' }],
}

const defaultProps = {
  children: 'children',
  label: 'label',
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_normal_disable')
  dict.sys_normal_disable = result.sys_normal_disable.value
}

function getList(): Promise<void> {
  loading.value = true
  return listRole(addDateRange({ ...queryParams }, dateRange.value))
    .then((response) => {
      roleList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[system/role] 获取角色列表失败', error)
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
  handleQuery()
}

function handleSelectionChange(selection: SysRole[]): void {
  ids.value = selection
    .map((item) => item.roleId)
    .filter((id): id is number => typeof id === 'number')
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

function reset(): void {
  form.value = createDefaultForm()
  menuExpand.value = false
  menuNodeAll.value = false
  deptExpand.value = true
  deptNodeAll.value = false
  menuOptions.value = []
  deptOptions.value = []
  menuTreeRef.value?.setCheckedKeys([])
  deptTreeRef.value?.setCheckedKeys([])
  void nextTick(() => {
    formRef.value?.clearValidate()
  })
}

function handleAdd(): void {
  reset()
  menuTreeselect()
    .then((response) => {
      menuOptions.value = response.data ?? []
      open.value = true
      title.value = '添加角色'
    })
    .catch((error) => {
      console.warn('[system/role] 获取菜单树失败', error)
    })
}

function handleUpdate(row?: SysRole): void {
  reset()
  const roleId = row?.roleId ?? ids.value[0]
  if (roleId === undefined) return
  Promise.all([getRole(roleId), roleMenuTreeselect(roleId)])
    .then(async ([roleRes, menuRes]) => {
      form.value = { ...createDefaultForm(), ...(roleRes.data ?? {}) }
      menuOptions.value = menuRes.menus ?? []
      open.value = true
      title.value = '修改角色'
      await nextTick()
      menuRes.checkedKeys?.forEach((key) => {
        menuTreeRef.value?.setChecked(key, true, false)
      })
    })
    .catch((error) => {
      console.warn('[system/role] 获取角色信息失败', error)
    })
}

function handleDataScope(row?: SysRole): void {
  reset()
  const roleId = row?.roleId ?? ids.value[0]
  if (roleId === undefined) return
  getRole(roleId)
    .then(async (roleRes) => {
      form.value = { ...createDefaultForm(), ...(roleRes.data ?? {}) }
      const deptRes = await deptTreeSelect(roleId)
      deptOptions.value = deptRes.depts ?? []
      openDataScope.value = true
      title.value = '分配数据权限'
      await nextTick()
      deptRes.checkedKeys?.forEach((key) => {
        deptTreeRef.value?.setChecked(key, true, false)
      })
    })
    .catch((error) => {
      console.warn('[system/role] 获取数据权限信息失败', error)
    })
}

function handleStatusChange(row: SysRole): void {
  if (row.roleId === undefined) return
  const text = row.status === '0' ? '启用' : '停用'
  modal
    .confirm(`确认要"${text}""${row.roleName}"角色吗？`)
    .then(() => changeRoleStatus(row.roleId as number, row.status ?? '0'))
    .then(() => {
      modal.msgSuccess(`${text}成功`)
    })
    .catch(() => {
      row.status = row.status === '0' ? '1' : '0'
    })
}

function submitForm(): void {
  if (!formRef.value) return
  formRef.value
    .validate()
    .then(() => {
      submitting.value = true
      form.value.menuIds = getMenuAllCheckedKeys()
      if (form.value.roleId !== undefined && form.value.roleId !== null) {
        return updateRole(form.value).then(() => {
          modal.msgSuccess('修改成功')
        })
      }
      return addRole(form.value).then(() => {
        modal.msgSuccess('新增成功')
      })
    })
    .then(() => {
      open.value = false
      void getList()
    })
    .catch((error) => {
      console.warn('[system/role] 保存角色失败或校验未通过', error)
    })
    .finally(() => {
      submitting.value = false
    })
}

function submitDataScope(): void {
  if (form.value.roleId === undefined) return
  dataScopeSubmitting.value = true
  form.value.deptIds = getDeptAllCheckedKeys()
  dataScope(form.value)
    .then(() => {
      modal.msgSuccess('修改成功')
      openDataScope.value = false
      void getList()
    })
    .catch((error) => {
      console.warn('[system/role] 保存数据权限失败', error)
    })
    .finally(() => {
      dataScopeSubmitting.value = false
    })
}

function cancel(): void {
  open.value = false
  reset()
}

function cancelDataScope(): void {
  openDataScope.value = false
  reset()
}

function handleDelete(row?: SysRole): void {
  const roleIds = row?.roleId ?? ids.value
  modal
    .confirm(`是否确认删除角色编号为"${roleIds}"的数据项？`)
    .then(() => delRole(roleIds))
    .then(() => {
      void getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function handleExport(): void {
  download(
    'system/role/export',
    addDateRange({ ...queryParams }, dateRange.value),
    `role_${new Date().getTime()}.xlsx`
  )
}

function handleCommand(command: string | number | object, row: SysRole): void {
  if (command === 'handleDataScope') {
    handleDataScope(row)
  } else if (command === 'handleAuthUser') {
    handleAuthUser(row)
  }
}

function handleAuthUser(row?: SysRole): void {
  const roleId = row?.roleId ?? ids.value[0]
  if (roleId === undefined) return
  void router.push(`/system/role-auth/user/${roleId}`)
}

function collectTreeIds(
  nodes: Array<{ id: number; children?: unknown }>
): number[] {
  const keys: number[] = []
  const walk = (list: Array<{ id: number; children?: unknown }>): void => {
    list.forEach((node) => {
      keys.push(node.id)
      if (Array.isArray(node.children)) {
        walk(node.children as Array<{ id: number; children?: unknown }>)
      }
    })
  }
  walk(nodes)
  return keys
}

function getMenuAllCheckedKeys(): number[] {
  const tree = menuTreeRef.value
  if (!tree) return []
  const checkedKeys = tree.getCheckedKeys() as number[]
  const halfCheckedKeys = tree.getHalfCheckedKeys() as number[]
  checkedKeys.unshift(...halfCheckedKeys)
  return checkedKeys
}

function getDeptAllCheckedKeys(): number[] {
  const tree = deptTreeRef.value
  if (!tree) return []
  const checkedKeys = tree.getCheckedKeys() as number[]
  const halfCheckedKeys = tree.getHalfCheckedKeys() as number[]
  checkedKeys.unshift(...halfCheckedKeys)
  return checkedKeys
}

function handleCheckedTreeExpand(value: string | number | boolean, type: 'menu' | 'dept'): void {
  const tree = type === 'menu' ? menuTreeRef.value : deptTreeRef.value
  const options = type === 'menu' ? menuOptions.value : deptOptions.value
  if (!tree) return
  options.forEach((item) => {
    const node = tree.getNode(item.id)
    if (value) {
      node?.expand()
    } else {
      node?.collapse()
    }
  })
}

function handleCheckedTreeNodeAll(value: string | number | boolean, type: 'menu' | 'dept'): void {
  const tree = type === 'menu' ? menuTreeRef.value : deptTreeRef.value
  const options = type === 'menu' ? menuOptions.value : deptOptions.value
  if (!tree) return
  tree.setCheckedKeys(value ? collectTreeIds(options) : [])
}

function handleCheckedTreeConnect(value: string | number | boolean, type: 'menu' | 'dept'): void {
  if (type === 'menu') {
    form.value.menuCheckStrictly = Boolean(value)
  } else {
    form.value.deptCheckStrictly = Boolean(value)
  }
}

function dataScopeSelectChange(value: string): void {
  if (value !== '2') {
    deptTreeRef.value?.setCheckedKeys([])
  }
}

onMounted(() => {
  void getList()
  void loadDict().catch((error) => {
    console.warn('[system/role] 加载字典 sys_normal_disable 失败', error)
  })
})
</script>

<template>
  <div class="page-container role-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="角色管理"
      description="维护系统角色、菜单权限与数据范围，并为角色分配用户。"
    />

    <AppCard class="role-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="72px"
        class="role-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="角色名称" prop="roleName">
          <el-input
            v-model="queryParams.roleName"
            class="query-field"
            placeholder="请输入角色名称"
            clearable
          />
        </el-form-item>
        <el-form-item label="权限字符" prop="roleKey">
          <el-input
            v-model="queryParams.roleKey"
            class="query-field"
            placeholder="请输入权限字符"
            clearable
          />
        </el-form-item>
        <el-form-item label="角色状态" prop="status">
          <el-select
            v-model="queryParams.status"
            class="query-field query-field--select"
            placeholder="角色状态"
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
            v-hasPermi="['system:role:add']"
            variant="primary"
            size="sm"
            @click="handleAdd"
          >
            <template #icon><Plus :size="14" /></template>
            新增
          </AppButton>
          <AppButton
            v-hasPermi="['system:role:edit']"
            variant="secondary"
            size="sm"
            :disabled="single"
            @click="handleUpdate()"
          >
            <template #icon><Pencil :size="14" /></template>
            修改
          </AppButton>
          <AppButton
            v-hasPermi="['system:role:remove']"
            variant="danger"
            size="sm"
            :disabled="multiple"
            @click="handleDelete()"
          >
            <template #icon><Trash2 :size="14" /></template>
            删除
          </AppButton>
          <AppButton
            v-hasPermi="['system:role:export']"
            variant="outline"
            size="sm"
            @click="handleExport"
          >
            <template #icon><Download :size="14" /></template>
            导出
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="role-page__table" padding="sm">
      <el-table
        v-loading="loading"
        :data="roleList"
        class="role-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="角色编号" align="center" prop="roleId" width="100" />
        <el-table-column
          label="角色名称"
          align="center"
          prop="roleName"
          :show-overflow-tooltip="true"
        />
        <el-table-column
          label="权限字符"
          align="center"
          prop="roleKey"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="显示顺序" align="center" prop="roleSort" width="100" />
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
        <el-table-column label="创建时间" align="center" prop="createTime" width="160">
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime, '{y}-{m}-{d}') }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="200" class-name="small-padding fixed-width">
          <template #default="scope">
            <div v-if="scope.row.roleId !== 1" class="row-actions">
              <el-button
                v-hasPermi="['system:role:edit']"
                link
                type="primary"
                size="small"
                :icon="Pencil"
                @click="handleUpdate(scope.row)"
              >
                修改
              </el-button>
              <el-button
                v-hasPermi="['system:role:remove']"
                link
                type="danger"
                size="small"
                :icon="Trash2"
                @click="handleDelete(scope.row)"
              >
                删除
              </el-button>
              <el-dropdown
                trigger="click"
                @command="(command: string | number | object) => handleCommand(command, scope.row)"
              >
                <el-button link type="primary" size="small" :icon="MoreHorizontal">
                  更多
                </el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item
                      command="handleDataScope"
                      :icon="CircleCheck"
                      :disabled="scope.row.roleId === 1"
                    >
                      数据权限
                    </el-dropdown-item>
                    <el-dropdown-item
                      v-if="checkPermi(['system:role:edit'])"
                      command="handleAuthUser"
                      :icon="UserRound"
                    >
                      分配用户
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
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

    <!-- 添加或修改角色对话框 -->
    <el-dialog v-model="open" :title="title" width="500px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" placeholder="请输入角色名称" />
        </el-form-item>
        <el-form-item prop="roleKey">
          <template #label>
            <span class="label-with-tip">
              <el-tooltip
                content="控制器中定义的权限字符，如：@PreAuthorize(`@ss.hasRole('admin')`)"
                placement="top"
              >
                <el-icon class="label-tip-icon"><CircleHelp :size="14" /></el-icon>
              </el-tooltip>
              <span>权限字符</span>
            </span>
          </template>
          <el-input v-model="form.roleKey" placeholder="请输入权限字符" />
        </el-form-item>
        <el-form-item label="角色顺序" prop="roleSort">
          <el-input-number
            v-model="form.roleSort"
            controls-position="right"
            :min="0"
            class="role-sort-input"
          />
        </el-form-item>
        <el-form-item label="状态">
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
        <el-form-item label="菜单权限">
          <div class="role-tree-toolbar">
            <el-checkbox v-model="menuExpand" @change="(value) => handleCheckedTreeExpand(value, 'menu')">
              展开/折叠
            </el-checkbox>
            <el-checkbox v-model="menuNodeAll" @change="(value) => handleCheckedTreeNodeAll(value, 'menu')">
              全选/全不选
            </el-checkbox>
            <el-checkbox v-model="form.menuCheckStrictly" @change="(value) => handleCheckedTreeConnect(value, 'menu')">
              父子联动
            </el-checkbox>
          </div>
          <div class="role-tree-box">
            <el-tree
              ref="menuTreeRef"
              :data="menuOptions"
              :props="defaultProps"
              show-checkbox
              node-key="id"
              :check-strictly="!form.menuCheckStrictly"
              :expand-on-click-node="false"
              empty-text="加载中，请稍候"
              class="tree-border"
            />
          </div>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" placeholder="请输入内容" />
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

    <!-- 分配数据权限对话框 -->
    <el-dialog v-model="openDataScope" :title="title" width="500px" append-to-body>
      <el-form :model="form" label-width="80px">
        <el-form-item label="角色名称">
          <el-input v-model="form.roleName" disabled />
        </el-form-item>
        <el-form-item label="权限字符">
          <el-input v-model="form.roleKey" disabled />
        </el-form-item>
        <el-form-item label="权限范围">
          <el-select v-model="form.dataScope" @change="dataScopeSelectChange">
            <el-option
              v-for="item in dataScopeOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-show="form.dataScope === '2'" label="数据权限">
          <div class="role-tree-toolbar">
            <el-checkbox v-model="deptExpand" @change="(value) => handleCheckedTreeExpand(value, 'dept')">
              展开/折叠
            </el-checkbox>
            <el-checkbox v-model="deptNodeAll" @change="(value) => handleCheckedTreeNodeAll(value, 'dept')">
              全选/全不选
            </el-checkbox>
            <el-checkbox v-model="form.deptCheckStrictly" @change="(value) => handleCheckedTreeConnect(value, 'dept')">
              父子联动
            </el-checkbox>
          </div>
          <div class="role-tree-box">
            <el-tree
              ref="deptTreeRef"
              :data="deptOptions"
              :props="defaultProps"
              show-checkbox
              node-key="id"
              :check-strictly="!form.deptCheckStrictly"
              :expand-on-click-node="false"
              default-expand-all
              empty-text="加载中，请稍候"
              class="tree-border"
            />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton
            variant="primary"
            size="sm"
            :loading="dataScopeSubmitting"
            @click="submitDataScope"
          >
            确 定
          </AppButton>
          <AppButton
            variant="secondary"
            size="sm"
            :disabled="dataScopeSubmitting"
            @click="cancelDataScope"
          >
            取 消
          </AppButton>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.role-page {
  min-width: 0;
}

.role-query-form {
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

.role-page__table {
  min-width: 0;
}

.row-actions {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px;
}

.row-actions :deep(.el-button + .el-button) {
  margin-left: 0;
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

.label-with-tip {
  display: inline-flex;
  gap: 4px;
  align-items: center;
}

.label-tip-icon {
  color: var(--color-muted);
  cursor: help;
}

.role-sort-input {
  width: 100%;
}

.role-tree-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
  align-items: center;
  width: 100%;
  margin-bottom: 8px;
}

.role-tree-box {
  width: 100%;
  max-height: 280px;
  overflow: auto;
  background: var(--color-panel);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.tree-border {
  padding: 6px;
  background: transparent;
  border: none;
}

:deep(.tree-border .el-tree-node__content) {
  height: 30px;
  border-radius: var(--radius-xs);
}

:deep(.tree-border .el-tree-node__content:hover) {
  background: var(--color-bg-subtle);
}

@media (max-width: 768px) {
  .role-query-form {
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
