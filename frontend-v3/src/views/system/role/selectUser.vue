<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import type { FormInstance, TableInstance } from 'element-plus'
import { vLoading } from 'element-plus'
import { Search } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import {
  authUserSelectAll,
  unallocatedUserList,
  type RoleUser,
} from '@/api/system/role'
import { parseTime, resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'RoleSelectUser' })

interface SelectUserQuery {
  pageNum: number
  pageSize: number
  roleId?: number | string
  userName?: string
  phonenumber?: string
}

const props = defineProps<{
  roleId?: number | string
}>()

const emit = defineEmits<{
  (e: 'ok'): void
}>()

const visible = ref(false)
const loading = ref(false)
const userIds = ref<Array<number | string>>([])
const total = ref(0)
const userList = ref<RoleUser[]>([])
const queryFormRef = ref<FormInstance>()
const tableRef = ref<TableInstance>()

const queryParams = reactive<SelectUserQuery>({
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

// 显示弹框
function show(): void {
  queryParams.roleId = props.roleId
  void getList()
  visible.value = true
}

// 查询表数据
function getList(): Promise<void> {
  loading.value = true
  return unallocatedUserList(queryParams)
    .then((res) => {
      userList.value = res.rows ?? []
      total.value = res.total ?? 0
    })
    .catch((error) => {
      console.warn('[system/role] 获取未授权用户列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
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

function clickRow(row: RoleUser): void {
  tableRef.value?.toggleRowSelection(row)
}

// 多选框选中数据
function handleSelectionChange(selection: RoleUser[]): void {
  userIds.value = selection
    .map((item) => item.userId)
    .filter((id): id is number => id !== undefined)
}

// 选择授权用户操作
function handleSelectUser(): void {
  const roleId = queryParams.roleId
  const selectedUserIds = userIds.value.join(',')
  if (selectedUserIds === '') {
    modal.msgError('请选择要分配的用户')
    return
  }
  authUserSelectAll({ roleId, userIds: selectedUserIds })
    .then((res) => {
      modal.msgSuccess(res.msg ?? '')
      visible.value = false
      emit('ok')
    })
    .catch((error) => {
      console.warn('[system/role] 授权用户失败', error)
    })
}

onMounted(() => {
  void loadDict().catch((error) => {
    console.warn('[system/role] 加载字典 sys_normal_disable 失败', error)
  })
})

defineExpose({ show })
</script>

<template>
  <el-dialog
    v-model="visible"
    title="选择用户"
    width="800px"
    top="5vh"
    append-to-body
  >
    <el-form
      ref="queryFormRef"
      :model="queryParams"
      :inline="true"
      size="small"
      label-width="68px"
      class="select-user-query"
      @keyup.enter="handleQuery"
    >
      <el-form-item label="用户名称" prop="userName">
        <el-input
          v-model="queryParams.userName"
          placeholder="请输入用户名称"
          clearable
          class="query-field"
        />
      </el-form-item>
      <el-form-item label="手机号码" prop="phonenumber">
        <el-input
          v-model="queryParams.phonenumber"
          placeholder="请输入手机号码"
          clearable
          class="query-field"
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

    <el-table
      ref="tableRef"
      v-loading="loading"
      :data="userList"
      height="260px"
      class="select-user-table"
      @row-click="clickRow"
      @selection-change="handleSelectionChange"
    >
      <el-table-column type="selection" width="55" />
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
    </el-table>

    <Pagination
      v-show="total > 0"
      v-model:page="queryParams.pageNum"
      v-model:limit="queryParams.pageSize"
      :total="total"
      @pagination="getList"
    />

    <template #footer>
      <div class="dialog-footer">
        <AppButton variant="primary" size="sm" @click="handleSelectUser">
          确 定
        </AppButton>
        <AppButton variant="secondary" size="sm" @click="visible = false">
          取 消
        </AppButton>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
.select-user-query {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 12px;
  align-items: center;

  :deep(.el-form-item) {
    margin-right: 0;
    margin-bottom: 8px;
  }

  :deep(.el-form-item__label) {
    color: var(--color-text-secondary);
  }
}

.query-field {
  width: 180px;
}

.query-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.select-user-table {
  cursor: pointer;
}

.dialog-footer {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}
</style>
