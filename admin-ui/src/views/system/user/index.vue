<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox, vLoading } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  Download,
  MoreHorizontal,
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
import TreePanel from '@/components/TreePanel/index.vue'
import TreeSelect from '@/components/TreeSelect/index.vue'
import ExcelImportDialog from '@/components/ExcelImportDialog/index.vue'
import {
  addUser,
  changeUserStatus,
  delUser,
  deptTreeSelect,
  getUser,
  listUser,
  resetUserPwd,
  updateUser,
  type SysUser,
  type UserDeptTreeOption,
  type UserQuery,
} from '@/api/system/user'
import { getConfigKey } from '@/api/system/config'
import { addDateRange, parseTime, resetForm } from '@/utils/ruoyi'
import { download } from '@/utils/request'
import { checkPermi } from '@/utils/permission'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'
import UserViewDrawer from './view.vue'

defineOptions({ name: 'SystemUser' })

interface PlanOption {
  label: string
  value: string
}

interface ToolbarColumn {
  label: string
  visible: boolean
  key?: string | number
  [key: string]: unknown
}

function createDefaultForm(): SysUser {
  return {
    userId: undefined,
    deptId: undefined,
    userName: undefined,
    nickName: undefined,
    password: undefined,
    phonenumber: undefined,
    email: undefined,
    sex: undefined,
    status: '0',
    remark: undefined,
    planCode: undefined,
    planExpireTime: undefined,
    postIds: [],
    roleIds: [],
  }
}

const router = useRouter()

const loading = ref(false)
const showSearch = ref(true)
const ids = ref<number[]>([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const userList = ref<SysUser[]>([])
const open = ref(false)
const title = ref('')
const initPassword = ref<string | undefined>(undefined)
const dateRange = ref<string[]>([])
const postOptions = ref<Array<{ postId?: number; postName?: string; status?: string }>>([])
const roleOptions = ref<Array<{ roleId?: number; roleName?: string; status?: string }>>([])
const planOptions = ref<PlanOption[]>([])
const deptOptions = ref<UserDeptTreeOption[]>([])
const enabledDeptOptions = ref<UserDeptTreeOption[]>([])
const submitting = ref(false)

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()
const deptTreeRef = ref<InstanceType<typeof TreePanel>>()
const userViewRef = ref<InstanceType<typeof UserViewDrawer>>()
const importUserRef = ref<InstanceType<typeof ExcelImportDialog>>()

const columns: Record<string, ToolbarColumn> = {
  userId: { label: '用户编号', visible: true },
  userName: { label: '用户名称', visible: true },
  nickName: { label: '用户昵称', visible: true },
  deptName: { label: '部门', visible: true },
  phonenumber: { label: '手机号码', visible: true },
  planName: { label: '套餐', visible: true },
  appCount: { label: '应用数', visible: true },
  alertChannelCount: { label: '群组数', visible: true },
  planExpireTime: { label: '到期时间', visible: true },
  status: { label: '状态', visible: true },
  createTime: { label: '创建时间', visible: true },
}

const queryParams = reactive<UserQuery>({
  pageNum: 1,
  pageSize: 10,
  userName: undefined,
  phonenumber: undefined,
  status: undefined,
  planCode: undefined,
  deptId: undefined,
})

const form = ref<SysUser>(createDefaultForm())

const dict = reactive<{
  sys_normal_disable: DictItem[]
  sys_user_sex: DictItem[]
}>({
  sys_normal_disable: [],
  sys_user_sex: [],
})

const rules: FormRules = {
  userName: [
    { required: true, message: '用户名称不能为空', trigger: 'blur' },
    { min: 2, max: 20, message: '用户名称长度必须介于 2 和 20 之间', trigger: 'blur' },
  ],
  nickName: [{ required: true, message: '用户昵称不能为空', trigger: 'blur' }],
  password: [
    { required: true, message: '用户密码不能为空', trigger: 'blur' },
    { min: 5, max: 20, message: '用户密码长度必须介于 5 和 20 之间', trigger: 'blur' },
    {
      pattern: /^[^<>"'|\\]+$/,
      message: "不能包含非法字符：< > \" ' \\ |",
      trigger: 'blur',
    },
  ],
  email: [
    {
      type: 'email',
      message: '请输入正确的邮箱地址',
      trigger: ['blur', 'change'],
    },
  ],
  phonenumber: [
    {
      pattern: /^1[3|4|5|6|7|8|9][0-9]\d{8}$/,
      message: '请输入正确的手机号码',
      trigger: 'blur',
    },
  ],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_normal_disable', 'sys_user_sex')
  dict.sys_normal_disable = result.sys_normal_disable.value
  dict.sys_user_sex = result.sys_user_sex.value
}

function refreshCurrentQuota(): void {
  window.dispatchEvent(new Event('monitor-quota-refresh'))
}

function getList(): Promise<void> {
  loading.value = true
  return listUser(addDateRange({ ...queryParams }, dateRange.value))
    .then((response) => {
      userList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[system/user] 获取用户列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function filterDisabledDept(deptList: UserDeptTreeOption[]): UserDeptTreeOption[] {
  return deptList.filter((dept) => {
    if (dept.disabled) {
      return false
    }
    if (dept.children && dept.children.length) {
      dept.children = filterDisabledDept(dept.children)
    }
    return true
  })
}

function getDeptTree(): Promise<void> {
  return deptTreeSelect()
    .then((response) => {
      const data = response.data ?? []
      deptOptions.value = data
      enabledDeptOptions.value = filterDisabledDept(
        JSON.parse(JSON.stringify(data)) as UserDeptTreeOption[]
      )
    })
    .catch((error) => {
      console.warn('[system/user] 获取部门树失败', error)
    })
}

function loadPlanOptions(): void {
  getUser()
    .then((response) => {
      planOptions.value = (response.plans as PlanOption[] | undefined) ?? []
    })
    .catch((error) => {
      console.warn('[system/user] 获取套餐选项失败', error)
    })
}

function handleNodeClick(data: Record<string, unknown>): void {
  queryParams.deptId = data.id as number
  handleQuery()
}

function handleStatusChange(row: SysUser): void {
  if (row.userId === undefined) return
  const text = row.status === '0' ? '启用' : '停用'
  modal
    .confirm(`确认要"${text}""${row.userName}"用户吗？`)
    .then(() => changeUserStatus(row.userId as number, row.status ?? '0'))
    .then(() => {
      modal.msgSuccess(`${text}成功`)
    })
    .catch(() => {
      row.status = row.status === '0' ? '1' : '0'
    })
}

function reset(): void {
  form.value = createDefaultForm()
  void nextTick(() => {
    formRef.value?.clearValidate()
  })
}

function cancel(): void {
  open.value = false
  reset()
}

function handleQuery(): void {
  queryParams.pageNum = 1
  void getList()
}

function resetQuery(): void {
  dateRange.value = []
  resetForm(queryFormRef.value)
  queryParams.deptId = undefined
  deptTreeRef.value?.setCurrentKey(null)
  handleQuery()
}

function handleSelectionChange(selection: SysUser[]): void {
  ids.value = selection
    .map((item) => item.userId)
    .filter((id): id is number => typeof id === 'number')
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

function handleCommand(command: string | number | object, row: SysUser): void {
  switch (command) {
    case 'handleResetPwd':
      handleResetPwd(row)
      break
    case 'handleAuthRole':
      handleAuthRole(row)
      break
    default:
      break
  }
}

function handleAdd(): void {
  reset()
  getUser()
    .then((response) => {
      postOptions.value = response.posts ?? []
      roleOptions.value = response.roles ?? []
      planOptions.value = (response.plans as PlanOption[] | undefined) ?? []
      open.value = true
      title.value = '添加用户'
      form.value.password = initPassword.value
    })
    .catch((error) => {
      console.warn('[system/user] 获取新增用户选项失败', error)
    })
}

function handleUpdate(row?: SysUser): void {
  reset()
  const userId = row?.userId ?? ids.value[0]
  if (userId === undefined) return
  getUser(userId)
    .then((response) => {
      form.value = {
        ...createDefaultForm(),
        ...(response.data ?? {}),
        postIds: response.postIds ?? [],
        roleIds: response.roleIds ?? [],
        password: '',
      }
      postOptions.value = response.posts ?? []
      roleOptions.value = response.roles ?? []
      planOptions.value = (response.plans as PlanOption[] | undefined) ?? []
      open.value = true
      title.value = '修改用户'
    })
    .catch((error) => {
      console.warn('[system/user] 获取用户详情失败', error)
    })
}

function handleResetPwd(row: SysUser): void {
  if (row.userId === undefined) return
  ElMessageBox.prompt(`请输入"${row.userName}"的新密码`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    closeOnClickModal: false,
    inputPattern: /^.{5,20}$/,
    inputErrorMessage: '用户密码长度必须介于 5 和 20 之间',
    inputValidator: (value: string) => {
      if (/<|>|"|'|\||\\/.test(value)) {
        return "不能包含非法字符：< > \" ' \\ |"
      }
      return true
    },
  })
    .then((result) => {
      const value = (result as { value?: string }).value ?? ''
      return resetUserPwd(row.userId as number, value).then(() => {
        modal.msgSuccess(`修改成功，新密码是：${value}`)
      })
    })
    .catch(() => {
      // 取消输入或校验失败时忽略
    })
}

function handleAuthRole(row: SysUser): void {
  if (row.userId === undefined) return
  void router.push(`/system/user-auth/role/${row.userId}`)
}

function submitForm(): void {
  if (!formRef.value) return
  formRef.value
    .validate()
    .then(() => {
      submitting.value = true
      if (form.value.userId !== undefined && form.value.userId !== null) {
        return updateUser(form.value).then(() => {
          modal.msgSuccess('修改成功')
        })
      }
      return addUser(form.value).then(() => {
        modal.msgSuccess('新增成功')
      })
    })
    .then(() => {
      open.value = false
      void getList()
      refreshCurrentQuota()
    })
    .catch((error) => {
      console.warn('[system/user] 保存用户失败或校验未通过', error)
    })
    .finally(() => {
      submitting.value = false
    })
}

function handleDelete(row?: SysUser): void {
  const userIds = row?.userId ?? ids.value
  modal
    .confirm(`是否确认删除用户编号为"${userIds}"的数据项？`)
    .then(() => delUser(userIds))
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
    'system/user/export',
    { ...queryParams },
    `user_${new Date().getTime()}.xlsx`
  )
}

function handleViewData(row: SysUser): void {
  if (row.userId === undefined) return
  userViewRef.value?.open(row.userId)
}

function handleImport(): void {
  importUserRef.value?.open()
}

onMounted(() => {
  void getList()
  void getDeptTree()
  loadPlanOptions()
  getConfigKey('sys.user.initPassword')
    .then((response) => {
      initPassword.value = response.msg || response.data || undefined
    })
    .catch((error) => {
      console.warn('[system/user] 获取默认密码失败', error)
    })
  void loadDict().catch((error) => {
    console.warn('[system/user] 加载字典失败', error)
  })
})
</script>

<template>
  <div class="page-container user-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="用户管理"
      description="维护后台用户账号、归属部门、套餐信息与角色权限。"
    />

    <div class="user-workspace">
      <div class="user-workspace__tree">
        <TreePanel
          ref="deptTreeRef"
          title="组织机构"
          :tree-data="deptOptions"
          search-placeholder="请输入部门名称"
          storage-key="dept-sidebar-width"
          :default-expand-all="true"
          @node-click="handleNodeClick"
          @refresh="getDeptTree"
        />
      </div>

      <div class="user-workspace__content">
        <AppCard padding="sm">
          <el-form
            v-show="showSearch"
            ref="queryFormRef"
            :model="queryParams"
            :inline="true"
            label-width="72px"
            class="user-query-form"
            @keyup.enter="handleQuery"
          >
            <el-form-item label="用户名称" prop="userName">
              <el-input
                v-model="queryParams.userName"
                class="query-field"
                placeholder="请输入用户名称"
                clearable
              />
            </el-form-item>
            <el-form-item label="手机号码" prop="phonenumber">
              <el-input
                v-model="queryParams.phonenumber"
                class="query-field"
                placeholder="请输入手机号码"
                clearable
              />
            </el-form-item>
            <el-form-item label="状态" prop="status">
              <el-select
                v-model="queryParams.status"
                class="query-field query-field--select"
                placeholder="用户状态"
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
            <el-form-item label="套餐" prop="planCode">
              <el-select
                v-model="queryParams.planCode"
                class="query-field query-field--select"
                placeholder="请选择套餐"
                clearable
              >
                <el-option
                  v-for="item in planOptions"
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
                v-hasPermi="['system:user:add']"
                variant="primary"
                size="sm"
                @click="handleAdd"
              >
                <template #icon><Plus :size="14" /></template>
                新增
              </AppButton>
              <AppButton
                v-hasPermi="['system:user:edit']"
                variant="secondary"
                size="sm"
                :disabled="single"
                @click="handleUpdate()"
              >
                <template #icon><Pencil :size="14" /></template>
                修改
              </AppButton>
              <AppButton
                v-hasPermi="['system:user:remove']"
                variant="danger"
                size="sm"
                :disabled="multiple"
                @click="handleDelete()"
              >
                <template #icon><Trash2 :size="14" /></template>
                删除
              </AppButton>
              <AppButton
                v-hasPermi="['system:user:import']"
                variant="secondary"
                size="sm"
                @click="handleImport"
              >
                <template #icon><Upload :size="14" /></template>
                导入
              </AppButton>
              <AppButton
                v-hasPermi="['system:user:export']"
                variant="secondary"
                size="sm"
                @click="handleExport"
              >
                <template #icon><Download :size="14" /></template>
                导出
              </AppButton>
            </div>
            <RightToolbar
              v-model:show-search="showSearch"
              :columns="columns"
              @query-table="getList"
            />
          </div>
        </AppCard>

        <AppCard padding="sm">
          <el-table
            v-loading="loading"
            :data="userList"
            class="user-table"
            @selection-change="handleSelectionChange"
          >
            <el-table-column type="selection" width="50" align="center" />
            <el-table-column
              v-if="columns.userId.visible"
              label="用户编号"
              align="center"
              prop="userId"
              min-width="90"
            />
            <el-table-column
              v-if="columns.userName.visible"
              label="用户名称"
              align="center"
              :show-overflow-tooltip="true"
              min-width="130"
            >
              <template #default="scope">
                <button
                  type="button"
                  class="link-btn"
                  @click="handleViewData(scope.row)"
                >
                  {{ scope.row.userName }}
                </button>
              </template>
            </el-table-column>
            <el-table-column
              v-if="columns.nickName.visible"
              label="用户昵称"
              align="center"
              prop="nickName"
              :show-overflow-tooltip="true"
              min-width="120"
            />
            <el-table-column
              v-if="columns.deptName.visible"
              label="部门"
              align="center"
              prop="dept.deptName"
              :show-overflow-tooltip="true"
              min-width="130"
            />
            <el-table-column
              v-if="columns.phonenumber.visible"
              label="手机号码"
              align="center"
              prop="phonenumber"
              min-width="130"
            />
            <el-table-column
              v-if="columns.planName.visible"
              label="套餐"
              align="center"
              prop="planName"
              min-width="120"
            />
            <el-table-column
              v-if="columns.appCount.visible"
              label="应用数"
              align="center"
              prop="appCount"
              min-width="90"
            />
            <el-table-column
              v-if="columns.alertChannelCount.visible"
              label="群组数"
              align="center"
              prop="alertChannelCount"
              min-width="90"
            />
            <el-table-column
              v-if="columns.planExpireTime.visible"
              label="到期时间"
              align="center"
              prop="planExpireTime"
              min-width="170"
            >
              <template #default="scope">
                <span>{{ parseTime(scope.row.planExpireTime) || '-' }}</span>
              </template>
            </el-table-column>
            <el-table-column
              v-if="columns.status.visible"
              label="状态"
              align="center"
              min-width="80"
            >
              <template #default="scope">
                <el-switch
                  v-model="scope.row.status"
                  active-value="0"
                  inactive-value="1"
                  @change="handleStatusChange(scope.row)"
                />
              </template>
            </el-table-column>
            <el-table-column
              v-if="columns.createTime.visible"
              label="创建时间"
              align="center"
              prop="createTime"
              min-width="170"
            >
              <template #default="scope">
                <span>{{ parseTime(scope.row.createTime) }}</span>
              </template>
            </el-table-column>
            <el-table-column
              label="操作"
              align="center"
              min-width="200"
              class-name="small-padding fixed-width"
            >
              <template #default="scope">
                <div v-if="scope.row.userId !== 1" class="row-actions">
                  <el-button
                    v-hasPermi="['system:user:edit']"
                    link
                    type="primary"
                    size="small"
                    @click="handleUpdate(scope.row)"
                  >
                    <Pencil :size="13" />
                    修改
                  </el-button>
                  <el-button
                    v-hasPermi="['system:user:remove']"
                    link
                    type="danger"
                    size="small"
                    @click="handleDelete(scope.row)"
                  >
                    <Trash2 :size="13" />
                    删除
                  </el-button>
                  <el-dropdown
                    v-if="checkPermi(['system:user:resetPwd', 'system:user:edit'])"
                    trigger="click"
                    @command="(command) => handleCommand(command, scope.row)"
                  >
                    <el-button link type="primary" size="small">
                      <MoreHorizontal :size="13" />
                      更多
                    </el-button>
                    <template #dropdown>
                      <el-dropdown-menu>
                        <el-dropdown-item
                          v-if="checkPermi(['system:user:resetPwd'])"
                          command="handleResetPwd"
                        >
                          重置密码
                        </el-dropdown-item>
                        <el-dropdown-item
                          v-if="checkPermi(['system:user:edit'])"
                          command="handleAuthRole"
                        >
                          分配角色
                        </el-dropdown-item>
                      </el-dropdown-menu>
                    </template>
                  </el-dropdown>
                </div>
              </template>
            </el-table-column>
          </el-table>
          <Pagination
            v-show="total > 0"
            v-model:page="queryParams.pageNum"
            v-model:limit="queryParams.pageSize"
            :total="total"
            @pagination="getList"
          />
        </AppCard>
      </div>
    </div>

    <!-- 添加或修改用户配置对话框 -->
    <el-dialog v-model="open" :title="title" width="600px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="用户昵称" prop="nickName">
              <el-input
                v-model="form.nickName"
                placeholder="请输入用户昵称"
                maxlength="30"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="归属部门" prop="deptId">
              <TreeSelect
                v-model="form.deptId"
                :options="enabledDeptOptions"
                :show-count="true"
                placeholder="请选择归属部门"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="手机号码" prop="phonenumber">
              <el-input
                v-model="form.phonenumber"
                placeholder="请输入手机号码"
                maxlength="11"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input
                v-model="form.email"
                placeholder="请输入邮箱"
                maxlength="50"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item
              v-if="form.userId === undefined || form.userId === null"
              label="用户名称"
              prop="userName"
            >
              <el-input
                v-model="form.userName"
                placeholder="请输入用户名称"
                maxlength="30"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
              v-if="form.userId === undefined || form.userId === null"
              label="用户密码"
              prop="password"
            >
              <el-input
                v-model="form.password"
                placeholder="请输入用户密码"
                type="password"
                maxlength="20"
                show-password
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="用户性别">
              <el-select v-model="form.sex" placeholder="请选择性别">
                <el-option
                  v-for="item in dict.sys_user_sex"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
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
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="岗位">
              <el-select
                v-model="form.postIds"
                multiple
                placeholder="请选择岗位"
              >
                <el-option
                  v-for="item in postOptions"
                  :key="item.postId"
                  :label="item.postName"
                  :value="item.postId ?? 0"
                  :disabled="item.status == '1'"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="角色">
              <el-select
                v-model="form.roleIds"
                multiple
                placeholder="请选择角色"
              >
                <el-option
                  v-for="item in roleOptions"
                  :key="item.roleId"
                  :label="item.roleName"
                  :value="item.roleId ?? 0"
                  :disabled="item.status == '1'"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="套餐" prop="planCode">
              <el-select
                v-model="form.planCode"
                clearable
                placeholder="请选择套餐"
                class="full-width"
              >
                <el-option
                  v-for="item in planOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="到期时间" prop="planExpireTime">
              <el-date-picker
                v-model="form.planExpireTime"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="请选择套餐到期时间"
                class="full-width"
                clearable
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input
                v-model="form.remark"
                type="textarea"
                placeholder="请输入内容"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="primary" :loading="submitting" @click="submitForm">
            确 定
          </AppButton>
          <AppButton variant="secondary" @click="cancel">取 消</AppButton>
        </div>
      </template>
    </el-dialog>

    <!-- 用户详情抽屉 -->
    <UserViewDrawer ref="userViewRef" />
    <!-- 用户导入对话框 -->
    <ExcelImportDialog
      ref="importUserRef"
      title="用户导入"
      action="/system/user/importData"
      template-action="/system/user/importTemplate"
      template-file-name="user_template"
      update-support-label="是否更新已经存在的用户数据"
      @success="getList"
    />
  </div>
</template>

<style scoped lang="scss">
.user-page {
  min-width: 0;
}

.user-workspace {
  display: flex;
  align-items: stretch;
  gap: 16px;
  min-width: 0;
}

.user-workspace__tree {
  display: flex;
  flex-shrink: 0;
  min-width: 0;
}

.user-workspace__content {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.query-field {
  width: 220px;
}

.query-field--select {
  width: 200px;
}

.query-field--date {
  width: 260px;
}

.query-form-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.query-toolbar {
  width: 100%;
  margin-top: 6px;
  padding-top: 14px;
  border-top: 1px solid var(--color-border, rgba(219, 228, 239, 0.95));
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.query-toolbar__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.link-btn {
  padding: 0;
  border: none;
  background: transparent;
  color: var(--color-primary);
  cursor: pointer;
  font: inherit;
}

.link-btn:hover {
  text-decoration: underline;
}

.row-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  justify-content: center;
}

.row-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.row-actions :deep(.el-button) {
  gap: 4px;
}

.full-width {
  width: 100%;
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 1200px) {
  .user-workspace {
    flex-direction: column;
  }

  .user-workspace__tree {
    max-height: 320px;
  }
}
</style>
