<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import type { FormInstance } from 'element-plus'
import { vLoading } from 'element-plus'
import { Search } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import { listAlert, type AlertQuery, type AlertRecord } from '@/api/monitor/alert'
import { parseTime, resetForm } from '@/utils/ruoyi'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'MonitorAlert' })

const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)
const alertList = ref<AlertRecord[]>([])
const queryFormRef = ref<FormInstance>()

const queryParams = reactive<AlertQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  channelType: undefined,
  alertType: undefined,
})

const dict = reactive<{ monitor_store_type: DictItem[] }>({
  monitor_store_type: [],
})

async function loadDict(): Promise<void> {
  const result = await useDict('monitor_store_type')
  dict.monitor_store_type = result.monitor_store_type.value
}

function storePlatformLabel(value?: string): string {
  const target = dict.monitor_store_type.find((item) => item.value === value)
  return target ? target.label : (value ?? '')
}

function getList(): Promise<void> {
  loading.value = true
  return listAlert(queryParams)
    .then((response) => {
      alertList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[monitor/alert] 获取告警记录列表失败', error)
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
  handleQuery()
}

onMounted(() => {
  void getList()
  void loadDict().catch((error) => {
    console.warn('[monitor/alert] 加载字典 monitor_store_type 失败', error)
  })
})
</script>

<template>
  <div class="page-container alert-page">
    <AppPageHeader
      eyebrow="MONITOR"
      title="告警记录"
      description="查看应用监控产生的告警记录，支持按关键词、渠道与类型筛选。"
    />

    <AppCard class="alert-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="72px"
        class="alert-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="关键词" prop="keyword">
          <el-input
            v-model="queryParams.keyword"
            class="query-field query-field--keyword"
            placeholder="请输入产品名称或应用链接"
            clearable
          />
        </el-form-item>
        <el-form-item label="渠道" prop="channelType">
          <el-input
            v-model="queryParams.channelType"
            class="query-field"
            placeholder="请输入告警渠道"
            clearable
          />
        </el-form-item>
        <el-form-item label="类型" prop="alertType">
          <el-input
            v-model="queryParams.alertType"
            class="query-field query-field--type"
            placeholder="请输入告警类型"
            clearable
          />
        </el-form-item>
        <el-form-item>
          <div class="query-form-actions">
            <AppButton variant="primary" size="sm" @click="handleQuery">
              <template #icon><Search :size="14" /></template>
              搜索
            </AppButton>
            <AppButton variant="secondary" size="sm" @click="resetQuery">重置</AppButton>
          </div>
        </el-form-item>
      </el-form>

      <div class="query-toolbar">
        <div class="query-toolbar__summary">告警记录列表</div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="alert-page__table" padding="sm">
      <el-table v-loading="loading" :data="alertList" class="alert-table">
        <el-table-column label="ID" align="center" prop="id" width="80" />
        <el-table-column
          label="产品名称"
          align="center"
          prop="productName"
          min-width="160"
          :show-overflow-tooltip="true"
        />
        <el-table-column
          label="应用链接"
          align="center"
          prop="appLink"
          min-width="260"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="平台" align="center" prop="storePlatform" width="120">
          <template #default="scope">
            <span>{{ storePlatformLabel(scope.row.storePlatform) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="渠道" align="center" prop="channelType" width="120" />
        <el-table-column label="类型" align="center" prop="alertType" width="140" />
        <el-table-column
          label="告警内容"
          align="center"
          prop="alertMessage"
          min-width="260"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="告警时间" align="center" prop="alertTime" width="160">
          <template #default="scope">
            <span>{{ parseTime(scope.row.alertTime) }}</span>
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
  </div>
</template>

<style scoped lang="scss">
.alert-page {
  min-width: 0;
}

.alert-query-form {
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
  width: 220px;
}

.query-field--keyword {
  width: 320px;
}

.query-field--type {
  width: 210px;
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

.query-toolbar__summary {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-semibold);
}

.alert-page__table {
  min-width: 0;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

@media (max-width: 768px) {
  .alert-query-form {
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
  .query-field--keyword,
  .query-field--type {
    width: 100%;
  }

  .query-toolbar {
    justify-content: flex-start;
  }
}
</style>
