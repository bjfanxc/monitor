<template>
  <div class="monitor-cache-list-page">
    <AppPageHeader title="缓存列表" description="查看并清理缓存名称、缓存键名与缓存内容" />

    <div class="monitor-cache-list-page__grid">
      <AppCard title="缓存列表" padding="sm">
        <template #extra>
          <AppButton variant="ghost" size="sm" @click="refreshCacheNames">
            <template #icon><RefreshCw :size="14" /></template>
            刷新
          </AppButton>
        </template>
        <el-table
          v-loading="loading"
          :data="cacheNames"
          :height="tableHeight"
          highlight-current-row
          @row-click="getCacheKeys"
        >
          <el-table-column label="序号" width="60" type="index" align="center" />
          <el-table-column label="缓存名称" align="center" prop="cacheName">
            <template #default="scope">
              <span>{{ nameFormatter(scope.row) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="备注" align="center" prop="remark" :show-overflow-tooltip="true" />
          <el-table-column label="操作" width="80" align="center" class-name="small-padding fixed-width">
            <template #default="scope">
              <el-button link type="danger" size="small" @click.stop="handleClearCacheName(scope.row)">
                清理
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </AppCard>

      <AppCard title="键名列表" padding="sm">
        <template #extra>
          <AppButton variant="ghost" size="sm" @click="refreshCacheKeys">
            <template #icon><RefreshCw :size="14" /></template>
            刷新
          </AppButton>
        </template>
        <el-table
          v-loading="keyLoading"
          :data="cacheKeyRows"
          :height="tableHeight"
          highlight-current-row
          @row-click="handleCacheValue"
        >
          <el-table-column label="序号" width="60" type="index" align="center" />
          <el-table-column label="缓存键名" align="center" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ keyFormatter(scope.row) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80" align="center" class-name="small-padding fixed-width">
            <template #default="scope">
              <el-button link type="danger" size="small" @click.stop="handleClearCacheKey(scope.row)">
                清理
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </AppCard>

      <AppCard title="缓存内容" padding="sm">
        <template #extra>
          <AppButton variant="ghost" size="sm" @click="handleClearCacheAll">
            <template #icon><Trash2 :size="14" /></template>
            清理全部
          </AppButton>
        </template>
        <el-form :model="cacheForm" label-width="90px" class="monitor-cache-list-page__form">
          <el-form-item label="缓存名称" prop="cacheName">
            <el-input v-model="cacheForm.cacheName" readonly />
          </el-form-item>
          <el-form-item label="缓存键名" prop="cacheKey">
            <el-input v-model="cacheForm.cacheKey" readonly />
          </el-form-item>
          <el-form-item label="缓存内容" prop="cacheValue">
            <el-input v-model="cacheForm.cacheValue" type="textarea" :rows="8" readonly />
          </el-form-item>
        </el-form>
      </AppCard>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RefreshCw, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import {
  clearCacheAll,
  clearCacheKey,
  clearCacheName,
  getCacheValue,
  listCacheKey,
  listCacheName,
  type CacheName,
  type CacheValue,
} from '@/api/monitor/cache'
import modal from '@/utils/modal'

defineOptions({ name: 'MonitorCacheList' })

const loading = ref(false)
const keyLoading = ref(false)
const cacheNames = ref<CacheName[]>([])
const cacheKeys = ref<string[]>([])
const cacheKeyRows = computed(() => cacheKeys.value.map((key) => ({ key })))
const nowCacheName = ref('')
const tableHeight = ref(Math.max(window.innerHeight - 200, 320))
const cacheForm = ref<CacheValue>({
  cacheName: '',
  cacheKey: '',
  cacheValue: '',
})

function updateTableHeight(): void {
  tableHeight.value = Math.max(window.innerHeight - 200, 320)
}

function getCacheNames(): void {
  loading.value = true
  listCacheName()
    .then((response) => {
      cacheNames.value = response.data ?? []
    })
    .catch((error: unknown) => {
      console.error('获取缓存名称列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function getCacheKeys(row?: CacheName): void {
  const cacheName = row?.cacheName ?? nowCacheName.value
  if (!cacheName) {
    return
  }
  nowCacheName.value = cacheName
  keyLoading.value = true
  listCacheKey(cacheName)
    .then((response) => {
      cacheKeys.value = response.data ?? []
      cacheForm.value = {
        cacheName,
        cacheKey: '',
        cacheValue: '',
      }
    })
    .catch((error: unknown) => {
      console.error('获取缓存键名列表失败', error)
    })
    .finally(() => {
      keyLoading.value = false
    })
}

function getRowCacheKey(row: unknown): string {
  if (typeof row === 'string') {
    return row
  }
  if (typeof row === 'object' && row !== null && 'key' in row) {
    const cacheKey = (row as { key?: unknown }).key
    if (typeof cacheKey === 'string') {
      return cacheKey
    }
  }
  return ''
}

function handleCacheValue(row: unknown): void {
  const cacheKey = getRowCacheKey(row)
  if (!nowCacheName.value || !cacheKey) {
    return
  }
  getCacheValue(nowCacheName.value, cacheKey)
    .then((response) => {
      cacheForm.value = response.data ?? {
        cacheName: nowCacheName.value,
        cacheKey,
        cacheValue: '',
      }
    })
    .catch((error: unknown) => {
      console.error('获取缓存内容失败', error)
    })
}

function refreshCacheNames(): void {
  getCacheNames()
  modal.msgSuccess('刷新缓存列表成功')
}

function refreshCacheKeys(): void {
  getCacheKeys()
  modal.msgSuccess('刷新键名列表成功')
}

function handleClearCacheName(row: unknown): void {
  const cacheName = getRowCacheName(row)
  if (!cacheName) {
    return
  }
  clearCacheName(cacheName)
    .then(() => {
      modal.msgSuccess('清理缓存名称[' + cacheName + ']成功')
      getCacheKeys()
    })
    .catch((error: unknown) => {
      console.error('清理缓存名称失败', error)
    })
}

function handleClearCacheKey(row: unknown): void {
  const cacheKey = getRowCacheKey(row)
  if (!cacheKey) {
    return
  }
  clearCacheKey(cacheKey)
    .then(() => {
      modal.msgSuccess('清理缓存键名[' + cacheKey + ']成功')
      getCacheKeys()
    })
    .catch((error: unknown) => {
      console.error('清理缓存键名失败', error)
    })
}

function handleClearCacheAll(): void {
  clearCacheAll()
    .then(() => {
      modal.msgSuccess('清理全部缓存成功')
    })
    .catch((error: unknown) => {
      console.error('清理全部缓存失败', error)
    })
}

function getRowCacheName(row: unknown): string {
  if (typeof row === 'object' && row !== null && 'cacheName' in row) {
    const cacheName = (row as { cacheName?: unknown }).cacheName
    if (typeof cacheName === 'string') {
      return cacheName
    }
  }
  return ''
}

function nameFormatter(row: unknown): string {
  return getRowCacheName(row).replace(':', '')
}

function keyFormatter(row: unknown): string {
  const cacheKey = getRowCacheKey(row)
  if (!nowCacheName.value) {
    return cacheKey
  }
  return cacheKey.replace(nowCacheName.value, '')
}

onMounted(() => {
  window.addEventListener('resize', updateTableHeight)
  getCacheNames()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', updateTableHeight)
})
</script>

<style scoped lang="scss">
.monitor-cache-list-page {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-gap);
}

.monitor-cache-list-page__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--spacing-gap);
}

.monitor-cache-list-page__form {
  padding-top: 4px;
}

@media (max-width: 1200px) {
  .monitor-cache-list-page__grid {
    grid-template-columns: 1fr;
  }
}
</style>
