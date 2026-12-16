<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import type { TableInstance } from 'element-plus'
import { vLoading } from 'element-plus'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import Pagination from '@/components/Pagination/index.vue'
import {
  getAuthRole,
  updateAuthRole,
  type SysUser,
  type SysUserRole,
} from '@/api/system/user'
import { parseTime } from '@/utils/ruoyi'
import tab from '@/utils/tab'
import modal from '@/utils/modal'

defineOptions({ name: 'SystemUserAuthRole' })

const route = useRoute()

const loading = ref(false)
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const roleIds = ref<number[]>([])
const roles = ref<SysUserRole[]>([])
const form = ref<SysUser>({})
const tableRef = ref<TableInstance>()
const submitting = ref(false)

const pagedRoles = computed(() =>
  roles.value.slice((pageNum.value - 1) * pageSize.value, pageNum.value * pageSize.value)
)

function getRowKey(row: SysUserRole): string {
  return String(row.roleId ?? '')
}

function checkSelectable(row: SysUserRole): boolean {
  return row.status === '0'
}

function clickRow(row: SysUserRole): void {
  if (checkSelectable(row)) {
    tableRef.value?.toggleRowSelection(row)
  }
}

function handleSelectionChange(selection: SysUserRole[]): void {
  roleIds.value = selection
    .map((item) => item.roleId)
    .filter((id): id is number => typeof id === 'number')
}

function loadAuthRole(userId: string | number): void {
  loading.value = true
  getAuthRole(userId)
    .then((response) => {
      form.value = response.user ?? {}
      roles.value = response.roles ?? []
      total.value = roles.value.length
      void nextTick(() => {
        roles.value.forEach((row) => {
          if (row.flag) {
            tableRef.value?.toggleRowSelection(row, true)
          }
        })
      })
    })
    .catch((error) => {
      console.warn('[system/user] 获取用户角色授权信息失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function submitForm(): void {
  const userId = form.value.userId
  if (userId === undefined) return
  submitting.value = true
  const ids = roleIds.value.join(',')
  updateAuthRole({ userId, roleIds: ids })
    .then(() => {
      modal.msgSuccess('授权成功')
      close()
    })
    .catch((error) => {
      console.warn('[system/user] 保存角色授权失败', error)
    })
    .finally(() => {
      submitting.value = false
    })
}

function close(): void {
  void tab.closeOpenPage({ path: '/system/user' })
}

function syncRoleId(): void {
  const raw = route.params.userId
  const userId = Array.isArray(raw) ? raw[0] : raw
  if (userId) {
    loadAuthRole(userId)
  }
}

onMounted(syncRoleId)
watch(() => route.params.userId, syncRoleId)
</script>

<template>
  <div class="page-container user-auth-role-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="分配角色"
      description="为用户分配可用的系统角色。"
    />

    <AppCard padding="sm">
      <h4 class="form-header">基本信息</h4>
      <el-form :model="form" label-width="80px" class="auth-role-form">
        <el-row :gutter="24">
          <el-col :span="8" :offset="2">
            <el-form-item label="用户昵称" prop="nickName">
              <el-input v-model="form.nickName" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="8" :offset="2">
            <el-form-item label="登录账号" prop="userName">
              <el-input v-model="form.userName" disabled />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </AppCard>

    <AppCard padding="sm">
      <h4 class="form-header">角色信息</h4>
      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="pagedRoles"
        :row-key="getRowKey"
        @row-click="clickRow"
        @selection-change="handleSelectionChange"
      >
        <el-table-column label="序号" type="index" align="center" width="80">
          <template #default="scope">
            <span>{{ (pageNum - 1) * pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column
          type="selection"
          :reserve-selection="true"
          :selectable="checkSelectable"
          width="55"
          align="center"
        />
        <el-table-column label="角色编号" align="center" prop="roleId" />
        <el-table-column label="角色名称" align="center" prop="roleName" />
        <el-table-column label="权限字符" align="center" prop="roleKey" />
        <el-table-column label="创建时间" align="center" prop="createTime" width="180">
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime) }}</span>
          </template>
        </el-table-column>
      </el-table>

      <Pagination
        v-show="total > 0"
        v-model:page="pageNum"
        v-model:limit="pageSize"
        :total="total"
      />

      <div class="auth-role-actions">
        <AppButton variant="primary" :loading="submitting" @click="submitForm">
          提交
        </AppButton>
        <AppButton variant="secondary" @click="close">返回</AppButton>
      </div>
    </AppCard>
  </div>
</template>

<style scoped lang="scss">
.user-auth-role-page {
  min-width: 0;
}

.form-header {
  margin: 4px 0 16px;
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text-primary, #1f2937);
}

.auth-role-form {
  margin-bottom: 8px;
}

.auth-role-actions {
  display: flex;
  justify-content: center;
  gap: 12px;
  margin: 28px 0 8px;
}
</style>
