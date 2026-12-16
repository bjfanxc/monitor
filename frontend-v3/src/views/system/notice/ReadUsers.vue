<script setup lang="ts">
import { reactive, ref } from 'vue'
import type { FormInstance } from 'element-plus'
import { vLoading } from 'element-plus'
import { Search } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import Pagination from '@/components/Pagination/index.vue'
import {
  listNoticeReadUsers,
  type NoticeReadUser,
  type SysNotice,
} from '@/api/system/notice'
import { parseTime, resetForm } from '@/utils/ruoyi'

defineOptions({ name: 'NoticeReadUsers' })

interface ReadUserQuery {
  pageNum: number
  pageSize: number
  noticeId?: number
  searchValue?: string
}

const visible = ref(false)
const loading = ref(false)
const noticeId = ref<number | undefined>(undefined)
const noticeTitle = ref('')
const total = ref(0)
const userList = ref<NoticeReadUser[]>([])
const queryFormRef = ref<FormInstance>()

const queryParams = reactive<ReadUserQuery>({
  pageNum: 1,
  pageSize: 10,
  noticeId: undefined,
  searchValue: undefined,
})

function getList(): Promise<void> {
  loading.value = true
  return listNoticeReadUsers(queryParams)
    .then((res) => {
      userList.value = res.rows ?? []
      total.value = res.total ?? 0
    })
    .catch((error) => {
      console.warn('[system/notice] 获取已读用户列表失败', error)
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
  queryParams.noticeId = noticeId.value
  handleQuery()
}

function handleClosed(): void {
  userList.value = []
  total.value = 0
  queryParams.searchValue = undefined
}

function open(row: SysNotice): void {
  noticeId.value = row.noticeId
  noticeTitle.value = row.noticeTitle ?? ''
  queryParams.noticeId = row.noticeId
  queryParams.searchValue = undefined
  queryParams.pageNum = 1
  visible.value = true
  void getList()
}

defineExpose({ open })
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="`「${noticeTitle}」已读用户`"
    width="760px"
    top="6vh"
    append-to-body
    destroy-on-close
    @closed="handleClosed"
  >
    <el-form
      ref="queryFormRef"
      :model="queryParams"
      :inline="true"
      size="small"
      class="read-users-query"
    >
      <el-form-item prop="searchValue">
        <el-input
          v-model="queryParams.searchValue"
          placeholder="登录名称 / 用户名称"
          clearable
          class="read-users-search"
          @keyup.enter="handleQuery"
          @clear="handleQuery"
        >
          <template #prefix>
            <Search :size="14" />
          </template>
        </el-input>
      </el-form-item>
      <el-form-item>
        <div class="read-users-actions">
          <AppButton variant="primary" size="sm" @click="handleQuery">
            <template #icon><Search :size="14" /></template>
            搜索
          </AppButton>
          <AppButton variant="secondary" size="sm" @click="resetQuery">
            重置
          </AppButton>
        </div>
      </el-form-item>
      <el-form-item class="read-users-stat-item">
        <span class="read-stat">
          共 <strong>{{ total }}</strong> 人已读
        </span>
      </el-form-item>
    </el-form>

    <el-table
      v-loading="loading"
      :data="userList"
      size="small"
      stripe
      height="340px"
    >
      <el-table-column type="index" label="序号" width="55" align="center" />
      <el-table-column
        label="登录名称"
        prop="userName"
        align="center"
        :show-overflow-tooltip="true"
      />
      <el-table-column
        label="用户名称"
        prop="nickName"
        align="center"
        :show-overflow-tooltip="true"
      />
      <el-table-column
        label="所属部门"
        prop="deptName"
        align="center"
        :show-overflow-tooltip="true"
      />
      <el-table-column label="手机号码" prop="phonenumber" align="center" width="120" />
      <el-table-column label="阅读时间" prop="readTime" align="center" width="160">
        <template #default="scope">
          <span>{{ parseTime(scope.row.readTime) }}</span>
        </template>
      </el-table-column>
    </el-table>

    <Pagination
      v-show="total > 0"
      v-model:page="queryParams.pageNum"
      v-model:limit="queryParams.pageSize"
      :total="total"
      class="read-users-pagination"
      @pagination="getList"
    />
  </el-dialog>
</template>

<style scoped lang="scss">
.read-users-query {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 12px;
  align-items: center;
  margin-bottom: 4px;

  :deep(.el-form-item) {
    margin-right: 0;
    margin-bottom: 0;
  }
}

.read-users-search {
  width: 220px;
}

.read-users-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.read-users-stat-item {
  margin-left: auto;
}

.read-stat {
  font-size: 13px;
  line-height: 28px;
  color: var(--color-text-secondary);

  strong {
    margin: 0 2px;
    font-size: 15px;
    color: var(--color-primary);
  }
}

.read-users-pagination {
  padding: 6px 0;
}
</style>
