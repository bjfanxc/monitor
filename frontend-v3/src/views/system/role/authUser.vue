<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import type { FormInstance } from 'element-plus'
import { vLoading } from 'element-plus'
import { CircleX, Plus, Search, X } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import SelectUser from './selectUser.vue'
import {
  allocatedUserList,
  authUserCancel,
  authUserCancelAll,
  type RoleUser,
  type RoleUserQuery,
} from '@/api/system/role'
import { parseTime, resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'
import tab from '@/utils/tab'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'RoleAuthUser' })

const route = useRoute()

const loading = ref(false)
const showSearch = ref(true)
const ids = ref<Array<number | string>>([])
const multiple = ref(true)
const total = ref(0)
const userList = ref<RoleUser[]>([])
const queryFormRef = ref<FormInstance>()
const selectUserRef = ref<InstanceType<typeof SelectUser>>()

const queryParams = reactive<RoleUserQuery>({
  pageNum: 1,
  pageSize: 10,
  roleId: undefined,
  userName: undefined,
  phonenumber: undefined,
})

const dict = reactive<{ sys_normal_disable: DictItem[] }>({
  sys_normal_disable: [],
})

async function loadDict(): Promise<void> {
  const result = await useDict('sys_normal_disable')
  dict.sys_normal_disable = result.sys_normal_disable.value
}

// 查询用户列表
function getList(): Promise<void> {
  loading.value = true
  return allocatedUserList(queryParams)
    .then((response) => {
      userList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[system/role] 获取已授权用户列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

// 关闭按钮操作
function handleClose(): void {
  void tab.closeOpenPage({ path: '/system/role' })
}

// 搜索按钮操作
function handleQuery(): void {
  queryParams.pageNum = 1
  void getList()
}

// 重置按钮操作
function resetQuery(): void {
  resetForm(queryFormRef.value)
  handleQuery()
}

function handleSelectionChange(selection: RoleUser[]): void {
  ids.value = selection
    .map((item) => item.userId)
    .filter((id): id is number => id !== undefined)
  multiple.value = !selection.length
}

// 取消授权按钮操作
function cancelAuthUser(row: RoleUser): void {
  const roleId = queryParams.roleId
  modal
    .confirm(`确认要取消该用户"${row.userName}"角色吗？`)
    .then(() => authUserCancel({ userId: row.userId, roleId }))
    .then(() => {
      void getList()
      modal.msgSuccess('取消授权成功')
    })
    .catch(() => {
      // 取消操作或接口异常
    })
}

// 批量取消授权按钮操作
function cancelAuthUserAll(): void {
  const roleId = queryParams.roleId
  const userIds = ids.value.join(',')
  modal
    .confirm('是否取消选中用户授权数据项？')
    .then(() => authUserCancelAll({ roleId, userIds }))
    .then(() => {
      void getList()
      modal.msgSuccess('取消授权成功')
    })
    .catch(() => {
      // 取消操作或接口异常
    })
}

// 选择用户
function openSelectUser(): void {
  selectUserRef.value?.show()
}

function syncRoleIdFromRoute(): void {
  const routeRoleId = route.params.roleId
  if (routeRoleId !== undefined && routeRoleId !== '') {
    queryParams.roleId = Array.isArray(routeRoleId) ? routeRoleId[0] : routeRoleId
  }
}

watch(
  () => route.params.roleId,
  (roleId) => {
    if (roleId === undefined || roleId === '') return
    queryParams.roleId = Array.isArray(roleId) ? roleId[0] : roleId
    queryParams.pageNum = 1
    void getList()
  }
)

onMounted(() => {
  syncRoleIdFromRoute()
  if (queryParams.roleId) {
    void getList()
  }
  void loadDict().catch((error) => {
    console.warn('[system/role] 加载字典 sys_normal_disable 失败', error)
  })
})
</script>

<template>
  <div class="page-container role-auth-user-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="分配用户"
      description="管理当前角色已授权的用户，可添加新用户或取消已有授权。"
    />

    <AppCard padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="68px"
        class="role-auth-query"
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
            @click="openSelectUser"
          >
            <template #icon><Plus :size="14" /></template>
            添加用户
          </AppButton>
          <AppButton
            v-hasPermi="['system:role:remove']"
            variant="danger"
            size="sm"
            :disabled="multiple"
            @click="cancelAuthUserAll"
          >
            <template #icon><CircleX :size="14" /></template>
            批量取消授权
          </AppButton>
          <AppButton variant="outline" size="sm" @click="handleClose">
            <template #icon><X :size="14" /></template>
            关闭
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard padding="sm">
      <el-table
        v-loading="loading"
        :data="userList"
        class="role-auth-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="用户名称" prop="userName" :show-overflow-tooltip="true" />
        <el-table-column label="用户昵称" prop="nickName" :show-overflow-tooltip="true" />
        <el-table-column label="邮箱" prop="email" :show-overflow-tooltip="true" />
        <el-table-column label="手机" prop="phonenumber" :show-overflow-tooltip="true" />
        <el-table-column label="状态" align="center" prop="status">
          <template #default="scope">
            <DictTag :options="dict.sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="创建时间" align="center" prop="createTime" width="180">
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column
          label="操作"
          align="center"
          width="120"
          class-name="small-padding fixed-width"
        >
          <template #default="scope">
            <el-button
              v-hasPermi="['system:role:remove']"
              link
              type="danger"
              size="small"
              :icon="CircleX"
              @click="cancelAuthUser(scope.row)"
            >
              取消授权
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

    <SelectUser ref="selectUserRef" :role-id="queryParams.roleId" @ok="handleQuery" />
  </div>
</template>

<style scoped lang="scss">
.role-auth-user-page {
  min-width: 0;
}

.role-auth-query {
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

.role-auth-table {
  min-width: 0;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

@media (max-width: 768px) {
  .role-auth-query {
    gap: 10px;

    :deep(.el-form-item) {
      width: 100%;
    }

    :deep(.el-form-item__content) {
      flex: 1;
      min-width: 0;
    }
  }

  .query-field {
    width: 100%;
  }

  .query-toolbar {
    justify-content: flex-start;
  }
}
</style>
