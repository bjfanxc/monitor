<template>
  <div class="monitor-logininfor-page">
    <AppPageHeader title="登录日志" description="查看系统用户登录记录与状态" />

    <AppCard padding="sm">
      <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="monitor-logininfor-page__query">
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
        <el-form-item label="状态" prop="status">
          <el-select v-model="queryParams.status" placeholder="登录状态" clearable style="width: 200px">
            <el-option
              v-for="item in dict.sys_common_status"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="登录时间">
          <el-date-picker
            v-model="dateRange"
            value-format="YYYY-MM-DD HH:mm:ss"
            type="daterange"
            range-separator="-"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            :default-time="defaultTime"
            style="width: 300px"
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
      <div class="monitor-logininfor-page__toolbar">
        <AppButton
          v-hasPermi="['monitor:logininfor:remove']"
          variant="danger"
          size="sm"
          :disabled="multiple"
          @click="handleDelete()"
        >
          <template #icon><Trash2 :size="14" /></template>
          删除
        </AppButton>
        <AppButton v-hasPermi="['monitor:logininfor:remove']" variant="ghost" size="sm" @click="handleClean">
          <template #icon><Eraser :size="14" /></template>
          清空
        </AppButton>
        <AppButton
          v-hasPermi="['monitor:logininfor:unlock']"
          variant="secondary"
          size="sm"
          :disabled="single"
          @click="handleUnlock()"
        >
          <template #icon><LockOpen :size="14" /></template>
          解锁
        </AppButton>
        <AppButton v-hasPermi="['monitor:logininfor:export']" variant="ghost" size="sm" @click="handleExport">
          <template #icon><Download :size="14" /></template>
          导出
        </AppButton>
      </div>

      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="logininforList"
        :default-sort="defaultSort"
        @selection-change="handleSelectionChange"
        @sort-change="handleSortChange"
      >
        <el-table-column type="selection" width="50" align="center" />
        <el-table-column label="访问编号" align="center" prop="infoId" width="100" />
        <el-table-column
          label="用户名称"
          align="center"
          prop="userName"
          :show-overflow-tooltip="true"
          sortable="custom"
          :sort-orders="sortOrders"
        />
        <el-table-column label="登录地址" align="center" prop="ipaddr" width="130" :show-overflow-tooltip="true" />
        <el-table-column label="登录地点" align="center" prop="loginLocation" :show-overflow-tooltip="true" />
        <el-table-column label="浏览器" align="center" prop="browser" :show-overflow-tooltip="true" />
        <el-table-column label="操作系统" align="center" prop="os" />
        <el-table-column label="登录状态" align="center" prop="status">
          <template #default="scope">
            <DictTag :options="dict.sys_common_status" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作信息" align="center" prop="msg" :show-overflow-tooltip="true" />
        <el-table-column
          label="登录日期"
          align="center"
          prop="loginTime"
          sortable="custom"
          :sort-orders="sortOrders"
          width="180"
        >
          <template #default="scope">
            <span>{{ parseTime(scope.row.loginTime) }}</span>
          </template>
        </el-table-column>
      </el-table>

      <Pagination
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :total="total"
        @pagination="getList"
      />
    </AppCard>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import type { FormInstance, TableInstance } from 'element-plus'
import { Download, Eraser, LockOpen, Search, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import {
  cleanLogininfor,
  delLogininfor,
  listLogininfor,
  unlockLogininfor,
  type Logininfor,
} from '@/api/monitor/logininfor'
import { download } from '@/utils/request'
import { addDateRange, parseTime, resetForm } from '@/utils/ruoyi'
import { useDict, type DictItem } from '@/composables/useDict'
import modal from '@/utils/modal'

defineOptions({ name: 'MonitorLogininfor' })

interface LogininforQuery extends Record<string, unknown> {
  ipaddr?: string
  userName?: string
  status?: string
  orderByColumn?: string
  isAsc?: string
  pageNum: number
  pageSize: number
}

interface SortChangePayload {
  prop?: string | null
  order?: string | null
}

const queryFormRef = ref<FormInstance>()
const tableRef = ref<TableInstance>()
const loading = ref(false)
const total = ref(0)
const logininforList = ref<Logininfor[]>([])
const ids = ref<number[]>([])
const selectName = ref<string[]>([])
const single = ref(true)
const multiple = ref(true)
const dateRange = ref<string[]>([])

const defaultSort = { prop: 'loginTime', order: 'descending' as const }
const sortOrders: Array<'ascending' | 'descending'> = ['descending', 'ascending']
const defaultTime: [Date, Date] = [new Date(2000, 1, 1, 0, 0, 0), new Date(2000, 1, 1, 23, 59, 59)]

const dict = reactive<{ sys_common_status: DictItem[] }>({
  sys_common_status: [],
})

const queryParams = ref<LogininforQuery>({
  ipaddr: undefined,
  userName: undefined,
  status: undefined,
  orderByColumn: undefined,
  isAsc: undefined,
  pageNum: 1,
  pageSize: 10,
})

async function loadDict(): Promise<void> {
  const result = await useDict('sys_common_status')
  dict.sys_common_status = result.sys_common_status.value
}

function getList(): void {
  loading.value = true
  listLogininfor(addDateRange({ ...queryParams.value }, dateRange.value))
    .then((response) => {
      logininforList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error: unknown) => {
      console.error('获取登录日志列表失败', error)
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
  dateRange.value = []
  resetForm(queryFormRef.value)
  queryParams.value.pageNum = 1
  queryParams.value.orderByColumn = defaultSort.prop
  queryParams.value.isAsc = defaultSort.order
  if (tableRef.value) {
    tableRef.value.sort(defaultSort.prop, defaultSort.order)
  } else {
    getList()
  }
}

function handleSortChange({ prop, order }: SortChangePayload): void {
  queryParams.value.orderByColumn = prop ?? undefined
  queryParams.value.isAsc = order ?? undefined
  getList()
}

function handleSelectionChange(selection: Logininfor[]): void {
  ids.value = selection
    .map((item) => item.infoId)
    .filter((infoId): infoId is number => infoId !== undefined)
  selectName.value = selection
    .map((item) => item.userName)
    .filter((userName): userName is string => typeof userName === 'string' && userName.length > 0)
  single.value = ids.value.length !== 1
  multiple.value = ids.value.length === 0
}

function handleDelete(): void {
  const infoIds = ids.value
  modal
    .confirm('是否确认删除访问编号为"' + String(infoIds) + '"的数据项？')
    .then(() => delLogininfor(infoIds))
    .then(() => {
      getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 用户取消或请求失败，无需额外处理
    })
}

function handleClean(): void {
  modal
    .confirm('是否确认清空所有登录日志数据项？')
    .then(() => cleanLogininfor())
    .then(() => {
      getList()
      modal.msgSuccess('清空成功')
    })
    .catch(() => {
      // 用户取消或请求失败，无需额外处理
    })
}

function handleUnlock(): void {
  const username = selectName.value.join(',')
  if (!username) {
    return
  }
  modal
    .confirm('是否确认解锁用户"' + username + '"数据项?')
    .then(() => unlockLogininfor(username))
    .then(() => {
      modal.msgSuccess('用户' + username + '解锁成功')
    })
    .catch(() => {
      // 用户取消或请求失败，无需额外处理
    })
}

function handleExport(): void {
  download(
    'monitor/logininfor/export',
    {
      ...queryParams.value,
    },
    `logininfor_${Date.now()}.xlsx`
  )
}

onMounted(() => {
  void loadDict()
  getList()
})
</script>

<style scoped lang="scss">
.monitor-logininfor-page {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-gap);
}

.monitor-logininfor-page__query {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
}

.monitor-logininfor-page__query :deep(.el-form-item) {
  margin-bottom: 8px;
  margin-right: 0;
}

.query-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.monitor-logininfor-page__toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}
</style>
