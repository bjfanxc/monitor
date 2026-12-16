<template>
  <div class="monitor-cache-page">
    <AppPageHeader title="缓存监控" description="查看 Redis 运行状态、命令统计与内存消耗" />

    <div class="monitor-cache-page__overview">
      <AppCard title="基本信息" padding="sm" class="monitor-cache-page__info-card">
        <div class="cache-info-list">
          <div class="cache-info-item">
            <span class="cache-info-label">Redis版本</span>
            <span class="cache-info-value">{{ cache.info?.redis_version ?? '-' }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">运行模式</span>
            <span class="cache-info-value">{{ redisModeLabel }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">端口</span>
            <span class="cache-info-value">{{ cache.info?.tcp_port ?? '-' }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">客户端数</span>
            <span class="cache-info-value">{{ cache.info?.connected_clients ?? '-' }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">运行时间(天)</span>
            <span class="cache-info-value">{{ cache.info?.uptime_in_days ?? '-' }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">使用内存</span>
            <span class="cache-info-value">{{ cache.info?.used_memory_human ?? '-' }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">使用CPU</span>
            <span class="cache-info-value">{{ usedCpu }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">内存配置</span>
            <span class="cache-info-value">{{ cache.info?.maxmemory_human ?? '-' }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">AOF是否开启</span>
            <span class="cache-info-value">{{ aofLabel }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">RDB是否成功</span>
            <span class="cache-info-value">{{ cache.info?.rdb_last_bgsave_status ?? '-' }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">Key数量</span>
            <span class="cache-info-value">{{ cache.dbSize ?? '-' }}</span>
          </div>
          <div class="cache-info-item">
            <span class="cache-info-label">网络入口/出口</span>
            <span class="cache-info-value">{{ networkLabel }}</span>
          </div>
        </div>
      </AppCard>

      <div class="monitor-cache-page__charts">
        <AppCard title="命令统计" padding="sm">
          <div ref="commandstatsEl" class="monitor-cache-page__chart" />
        </AppCard>
        <AppCard title="内存信息" padding="sm">
          <div ref="usedmemoryEl" class="monitor-cache-page__chart" />
        </AppCard>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts/core'
import type { EChartsCoreOption } from 'echarts/core'
import { GaugeChart, PieChart } from 'echarts/charts'
import { TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import { getCache, type CacheData } from '@/api/monitor/cache'
import modal from '@/utils/modal'

defineOptions({ name: 'MonitorCache' })

echarts.use([PieChart, GaugeChart, TooltipComponent, CanvasRenderer])

const cache = ref<CacheData>({})
const commandstatsEl = ref<HTMLDivElement>()
const usedmemoryEl = ref<HTMLDivElement>()

let commandChart: ReturnType<typeof echarts.init> | null = null
let memoryChart: ReturnType<typeof echarts.init> | null = null
let disposed = false

const redisModeLabel = computed(() => {
  const mode = cache.value.info?.redis_mode
  if (!mode) {
    return '-'
  }
  return mode === 'standalone' ? '单机' : '集群'
})

const usedCpu = computed(() => {
  const value = Number.parseFloat(String(cache.value.info?.used_cpu_user_children ?? '0'))
  return Number.isNaN(value) ? '-' : value.toFixed(2)
})

const aofLabel = computed(() => {
  const raw = cache.value.info?.aof_enabled
  if (raw === undefined || raw === null) {
    return '-'
  }
  return String(raw) === '0' ? '否' : '是'
})

const networkLabel = computed(() => {
  const input = cache.value.info?.instantaneous_input_kbps
  const output = cache.value.info?.instantaneous_output_kbps
  return `${input ?? '-'}kps/${output ?? '-'}kps`
})

function renderCharts(data: CacheData): void {
  const commandStats = data.commandStats ?? []
  if (commandstatsEl.value) {
    commandChart?.dispose()
    commandChart = echarts.init(commandstatsEl.value)
    const commandOption: EChartsCoreOption = {
      tooltip: {
        trigger: 'item',
        formatter: '{a} <br/>{b} : {c} ({d}%)',
      },
      series: [
        {
          name: '命令',
          type: 'pie',
          roseType: 'radius',
          radius: [15, 95],
          center: ['50%', '38%'],
          data: commandStats,
          animationEasing: 'cubicInOut',
          animationDuration: 1000,
        },
      ],
    }
    commandChart.setOption(commandOption)
  }

  if (usedmemoryEl.value) {
    memoryChart?.dispose()
    memoryChart = echarts.init(usedmemoryEl.value)
    const usedMemoryLabel = data.info?.used_memory_human ?? '-'
    const memoryValue = Number.parseFloat(String(data.info?.used_memory_human ?? '0'))
    const memoryOption: EChartsCoreOption = {
      tooltip: {
        formatter: `{b} <br/>{a} : ${usedMemoryLabel}`,
      },
      series: [
        {
          name: '峰值',
          type: 'gauge',
          min: 0,
          max: 1000,
          detail: {
            formatter: usedMemoryLabel,
          },
          data: [
            {
              value: Number.isNaN(memoryValue) ? 0 : memoryValue,
              name: '内存消耗',
            },
          ],
        },
      ],
    }
    memoryChart.setOption(memoryOption)
  }
}

function handleResize(): void {
  commandChart?.resize()
  memoryChart?.resize()
}

function getList(): void {
  modal.loading('正在加载缓存监控数据，请稍候！')
  getCache()
    .then(async (response) => {
      const data = response.data ?? {}
      cache.value = data
      await nextTick()
      if (disposed) {
        return
      }
      renderCharts(data)
    })
    .catch((error: unknown) => {
      console.error('获取缓存监控数据失败', error)
    })
    .finally(() => {
      modal.closeLoading()
    })
}

function disposeCharts(): void {
  commandChart?.dispose()
  commandChart = null
  memoryChart?.dispose()
  memoryChart = null
}

onMounted(() => {
  window.addEventListener('resize', handleResize)
  getList()
})

onBeforeUnmount(() => {
  disposed = true
  window.removeEventListener('resize', handleResize)
  disposeCharts()
})
</script>

<style scoped lang="scss">
.monitor-cache-page {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-gap);
}

.monitor-cache-page__overview {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-gap);
}

.cache-info-list {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px 24px;
}

.cache-info-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  font-size: var(--font-size-sm, 13px);
  line-height: 1.5;
}

.cache-info-label {
  flex: 0 0 110px;
  color: var(--color-text-secondary, #909399);
}

.cache-info-value {
  flex: 1;
  min-width: 0;
  color: var(--color-text, #303133);
  word-break: break-word;
}

.monitor-cache-page__charts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--spacing-gap);
}

.monitor-cache-page__chart {
  width: 100%;
  height: 420px;
}

@media (max-width: 1024px) {
  .cache-info-list {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .monitor-cache-page__charts {
    grid-template-columns: 1fr;
  }
}
</style>
