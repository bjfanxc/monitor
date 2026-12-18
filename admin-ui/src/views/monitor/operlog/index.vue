<template>
  <div class="monitor-operlog-page">
    <AppPageHeader title="操作日志" description="记录系统操作行为与请求响应信息" />

    <AppCard padding="sm">
      <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="monitor-operlog-page__query">
        <el-form-item label="操作地址" prop="operIp">
          <el-input
            v-model="queryParams.operIp"
            placeholder="请输入操作地址"
            clearable
            style="width: 200px"
            @keyup.enter="handleQuery"
          />
        </el-form-item>
        <el-form-item label="系统模块" prop="title">
          <el-input
            v-model="queryParams.title"
            placeholder="请输入系统模块"
            clearable
            style="width: 200px"
            @keyup.enter="handleQuery"
          />
        </el-form-item>
        <el-form-item label="操作人员" prop="operName">
          <el-input
            v-model="queryParams.operName"
            placeholder="请输入操作人员"
            clearable
            style="width: 200px"
            @keyup.enter="handleQuery"
          />
        </el-form-item>
        <el-form-item label="类型" prop="businessType">
          <el-select v-model="queryParams.businessType" placeholder="操作类型" clearable style="width: 200px">
            <el-option
              v-for="item in dict.sys_oper_type"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="queryParams.status" placeholder="操作状态" clearable style="width: 200px">
            <el-option
              v-for="item in dict.sys_common_status"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="操作时间">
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
      <div class="monitor-operlog-page__toolbar">
        <AppButton
          v-hasPermi="['monitor:operlog:remove']"
          variant="danger"
          size="sm"
          :disabled="multiple"
          @click="handleDelete()"
        >
          <template #icon><Trash2 :size="14" /></template>
          删除
        </AppButton>
        <AppButton v-hasPermi="['monitor:operlog:remove']" variant="ghost" size="sm" @click="handleClean">
          <template #icon><Eraser :size="14" /></template>
          清空
        </AppButton>
        <AppButton v-hasPermi="['monitor:operlog:export']" variant="ghost" size="sm" @click="handleExport">
          <template #icon><Download :size="14" /></template>
          导出
        </AppButton>
      </div>

      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="operlogList"
        :default-sort="defaultSort"
        @selection-change="handleSelectionChange"
        @sort-change="handleSortChange"
      >
        <el-table-column type="selection" width="50" align="center" />
        <el-table-column label="日志编号" align="center" prop="operId" width="100" />
        <el-table-column label="系统模块" align="center" prop="title" :show-overflow-tooltip="true" />
        <el-table-column label="操作类型" align="center" prop="businessType">
          <template #default="scope">
            <DictTag :options="dict.sys_oper_type" :value="scope.row.businessType" />
          </template>
        </el-table-column>
        <el-table-column
          label="操作人员"
          align="center"
          prop="operName"
          width="110"
          :show-overflow-tooltip="true"
          sortable="custom"
          :sort-orders="sortOrders"
        />
        <el-table-column label="操作地址" align="center" prop="operIp" width="130" :show-overflow-tooltip="true" />
        <el-table-column label="操作地点" align="center" prop="operLocation" :show-overflow-tooltip="true" />
        <el-table-column label="操作状态" align="center" prop="status">
          <template #default="scope">
            <DictTag :options="dict.sys_common_status" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column
          label="操作日期"
          align="center"
          prop="operTime"
          sortable="custom"
          :sort-orders="sortOrders"
          width="160"
        >
          <template #default="scope">
            <span>{{ parseTime(scope.row.operTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column
          label="消耗时间"
          align="center"
          prop="costTime"
          width="110"
          :show-overflow-tooltip="true"
          sortable="custom"
          :sort-orders="sortOrders"
        >
          <template #default="scope">
            <span>{{ scope.row.costTime }}毫秒</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="100" class-name="small-padding fixed-width">
          <template #default="scope">
            <el-button
              v-hasPermi="['monitor:operlog:query']"
              link
              type="primary"
              size="small"
              @click="handleView(scope.row)"
            >
              详细
            </el-button>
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

    <!-- 操作日志详细 -->
    <OperlogDetail v-model:visible="open" :row="form" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import type { FormInstance, TableInstance } from 'element-plus'
import { Download, Eraser, Search, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import { cleanOperlog, delOperlog, listOperlog, type Operlog } from '@/api/monitor/operlog'
import { download } from '@/utils/request'
import { addDateRange, parseTime, resetForm } from '@/utils/ruoyi'
import { useDict, type DictItem } from '@/composables/useDict'
import modal from '@/utils/modal'
import OperlogDetail from './detail.vue'

defineOptions({ name: 'MonitorOperlog' })

interface OperlogQuery extends Record<string, unknown> {
  operIp?: string
  title?: string
  operName?: string
  businessType?: string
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
const operlogList = ref<Operlog[]>([])
const ids = ref<number[]>([])
const multiple = ref(true)
const open = ref(false)
const form = ref<Operlog>({})
const dateRange = ref<string[]>([])

const defaultSort = { prop: 'operTime', order: 'descending' as const }
const sortOrders: Array<'ascending' | 'descending'> = ['descending', 'ascending']
const defaultTime: [Date, Date] = [new Date(2000, 1, 1, 0, 0, 0), new Date(2000, 1, 1, 23, 59, 59)]

const dict = reactive<{ sys_oper_type: DictItem[]; sys_common_status: DictItem[] }>({
  sys_oper_type: [],
  sys_common_status: [],
})

const queryParams = ref<OperlogQuery>({
  operIp: undefined,
  title: undefined,
  operName: undefined,
  businessType: undefined,
  status: undefined,
  orderByColumn: undefined,
  isAsc: undefined,
  pageNum: 1,
  pageSize: 10,
})

async function loadDict(): Promise<void> {
  const result = await useDict('sys_oper_type', 'sys_common_status')
  dict.sys_oper_type = result.sys_oper_type.value
  dict.sys_common_status = result.sys_common_status.value
}

function getList(): void {
  loading.value = true
  listOperlog(addDateRange({ ...queryParams.value }, dateRange.value))
    .then((response) => {
      operlogList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error: unknown) => {
      console.error('获取操作日志列表失败', error)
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

function handleSelectionChange(selection: Operlog[]): void {
  ids.value = selection
    .map((item) => item.operId)
    .filter((operId): operId is number => operId !== undefined)
  multiple.value = ids.value.length === 0
}

function handleView(row: Operlog): void {
  form.value = row
  open.value = true
}

function handleDelete(row?: Operlog): void {
  const operIds = row?.operId ?? ids.value
  modal
    .confirm('是否确认删除日志编号为"' + String(operIds) + '"的数据项？')
    .then(() => delOperlog(operIds))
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
    .confirm('是否确认清空所有操作日志数据项？')
    .then(() => cleanOperlog())
    .then(() => {
      getList()
      modal.msgSuccess('清空成功')
    })
    .catch(() => {
      // 用户取消或请求失败，无需额外处理
    })
}

function handleExport(): void {
  download(
    'monitor/operlog/export',
    {
      ...queryParams.value,
    },
    `operlog_${Date.now()}.xlsx`
  )
}

onMounted(() => {
  void loadDict()
  getList()
})
</script>

<style scoped lang="scss">
.monitor-operlog-page {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-gap);
}

.monitor-operlog-page__query {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
}

.monitor-operlog-page__query :deep(.el-form-item) {
  margin-bottom: 8px;
  margin-right: 0;
}

.query-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.monitor-operlog-page__toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}
</style>
