<template>
  <div class="monitor-online-page">
    <AppPageHeader title="在线用户" description="查看当前在线会话并支持强制退出" />

    <AppCard padding="sm">
      <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="monitor-online-page__query">
        <el-form-item label="登录地址" prop="ipaddr">
          <el-input
            v-model="queryParams.ipaddr"
            placeholder="请输入登录地址"
            clearable
            style="width: 200px"
            @keyup.enter="handleQuery"
          />
        </el-form-item>
        <el-form-item label="用户名称" prop="userName">
          <el-input
            v-model="queryParams.userName"
            placeholder="请输入用户名称"
            clearable
            style="width: 200px"
            @keyup.enter="handleQuery"
          />
        </el-form-item>
        <el-form-item>
          <div class="query-form-actions">
            <AppButton variant="primary" size="sm" :loading="loading" @click="handleQuery">
              <template #icon><Search :size="14" /></template>
              搜索
            </AppButton>
            <AppButton variant="secondary" size="sm" @click="resetQuery">重置</AppButton>
          </div>
        </el-form-item>
      </el-form>
    </AppCard>

    <AppCard padding="sm">
      <el-table v-loading="loading" :data="paginatedList">
        <el-table-column
          label="序号"
          align="center"
          width="80"
          type="index"
          :index="handleIndex"
        />
        <el-table-column label="会话编号" align="center" prop="tokenId" :show-overflow-tooltip="true" />
        <el-table-column label="登录名称" align="center" prop="userName" :show-overflow-tooltip="true" />
        <el-table-column label="部门名称" align="center" prop="deptName" :show-overflow-tooltip="true" />
        <el-table-column label="主机" align="center" prop="ipaddr" :show-overflow-tooltip="true" />
        <el-table-column label="登录地点" align="center" prop="loginLocation" :show-overflow-tooltip="true" />
        <el-table-column label="浏览器" align="center" prop="browser" />
        <el-table-column label="操作系统" align="center" prop="os" />
        <el-table-column label="登录时间" align="center" prop="loginTime" width="180">
          <template #default="scope">
            <span>{{ parseTime(scope.row.loginTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="100" class-name="small-padding fixed-width">
          <template #default="scope">
            <el-button
              v-hasPermi="['monitor:online:forceLogout']"
              link
              type="danger"
              size="small"
              @click="handleForceLogout(scope.row)"
            >
              强退
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <Pagination
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :total="total"
      />
    </AppCard>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { FormInstance } from 'element-plus'
import { Search } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import Pagination from '@/components/Pagination/index.vue'
import { forceLogout, listOnline, type OnlineUser } from '@/api/monitor/online'
import { parseTime, resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'

defineOptions({ name: 'MonitorOnline' })

interface OnlineQuery extends Record<string, unknown> {
  ipaddr?: string
  userName?: string
  pageNum: number
  pageSize: number
}

const queryFormRef = ref<FormInstance>()
const loading = ref(false)
const total = ref(0)
const onlineList = ref<OnlineUser[]>([])

const queryParams = ref<OnlineQuery>({
  ipaddr: undefined,
  userName: undefined,
  pageNum: 1,
  pageSize: 10,
})

const paginatedList = computed(() => {
  const start = (queryParams.value.pageNum - 1) * queryParams.value.pageSize
  const end = start + queryParams.value.pageSize
  return onlineList.value.slice(start, end)
})

function handleIndex(index: number): number {
  return (queryParams.value.pageNum - 1) * queryParams.value.pageSize + index + 1
}

function getList(): void {
  loading.value = true
  listOnline({
    ipaddr: queryParams.value.ipaddr,
    userName: queryParams.value.userName,
  })
    .then((response) => {
      onlineList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error: unknown) => {
      console.error('获取在线用户列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery(): void {
  queryParams.value.pageNum = 1
  getList()
}

function resetQuery(): void {
  resetForm(queryFormRef.value)
  queryParams.value.ipaddr = undefined
  queryParams.value.userName = undefined
  queryParams.value.pageNum = 1
  getList()
}

function handleForceLogout(row: OnlineUser): void {
  const tokenId = row.tokenId ?? ''
  if (!tokenId) {
    return
  }
  modal
    .confirm('是否确认强退名称为"' + (row.userName ?? '') + '"的用户？')
    .then(() => forceLogout(tokenId))
    .then(() => {
      modal.msgSuccess('强退成功')
      getList()
    })
    .catch(() => {
      // 用户取消或请求失败，无需额外处理
    })
}

onMounted(() => {
  getList()
})
</script>

<style scoped lang="scss">
.monitor-online-page {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-gap);
}

.monitor-online-page__query {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
}

.monitor-online-page__query :deep(.el-form-item) {
  margin-bottom: 8px;
  margin-right: 0;
}

.query-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}
</style>
