<script setup lang="ts">
import { ref } from 'vue'
import type { EChartsOption } from 'echarts'
import { Activity, Layers, ShieldCheck, Zap } from 'lucide-vue-next'
import { useECharts } from '@/composables/useECharts'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import AppStatCard from '@/components/app/AppStatCard.vue'
import AppTag from '@/components/app/AppTag.vue'

defineOptions({ name: 'Dashboard' })

function cssVar(name: string, fallback: string): string {
  const value = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
  return value || fallback
}

const chartEl = ref<HTMLElement | null>(null)
const textColor = cssVar('--color-muted', '#9296a8')
const borderColor = cssVar('--color-border', '#3b3e4b')
const primaryColor = cssVar('--color-primary', '#8b5cf6')
const successColor = cssVar('--color-success', '#34d399')

const chartOption: EChartsOption = {
  tooltip: { trigger: 'axis' },
  legend: { data: ['示例指标 A', '示例指标 B'], textStyle: { color: textColor } },
  grid: { left: 40, right: 20, top: 40, bottom: 30 },
  xAxis: {
    type: 'category',
    data: ['周一', '周二', '周三', '周四', '周五', '周六', '周日'],
    axisLabel: { color: textColor },
    axisLine: { lineStyle: { color: borderColor } },
  },
  yAxis: {
    type: 'value',
    axisLabel: { color: textColor },
    splitLine: { lineStyle: { color: borderColor, opacity: 0.5 } },
  },
  series: [
    {
      name: '示例指标 A',
      type: 'bar',
      data: [12, 18, 15, 22, 20, 16, 24],
      itemStyle: { color: primaryColor, borderRadius: [4, 4, 0, 0] },
    },
    {
      name: '示例指标 B',
      type: 'line',
      smooth: true,
      data: [10, 14, 13, 18, 17, 15, 21],
      itemStyle: { color: successColor },
      lineStyle: { color: successColor },
    },
  ],
}

useECharts(chartEl, chartOption)

const stats = [
  { label: '在线服务', value: 128, suffix: '个', delta: '+6.2%', trend: 'up' as const, accent: 'primary' as const, icon: Layers, hint: '较上周' },
  { label: '今日请求量', value: '2.4M', delta: '+12.8%', trend: 'up' as const, accent: 'info' as const, icon: Zap, hint: '较昨日' },
  { label: '平均响应时间', value: 146, suffix: 'ms', delta: '-8.4%', trend: 'down' as const, accent: 'success' as const, icon: ShieldCheck, hint: '性能提升' },
  { label: '告警数量', value: 3, suffix: '条', delta: '持平', trend: 'flat' as const, accent: 'warning' as const, icon: Activity, hint: '待处理' },
]

const stackItems = [
  { label: 'Vue 3 + TypeScript', desc: '组合式 API 与严格类型检查', icon: Layers },
  { label: 'Vite + Element Plus', desc: '按需导入与快速构建', icon: Zap },
  { label: 'Pinia + Router 4', desc: '状态管理与路由守卫', icon: ShieldCheck },
  { label: 'ECharts + Tailwind', desc: '图表与原子化样式', icon: Activity },
]
</script>

<template>
  <div class="page-container">
    <AppPageHeader
      eyebrow="OVERVIEW"
      title="工作台"
      description="查看系统运行概览、技术栈状态与示例指标（示例数据，非业务接口数据）。"
    >
      <template #extra>
        <AppTag variant="primary">运行正常</AppTag>
      </template>
    </AppPageHeader>

    <div class="bento-grid">
      <AppStatCard
        v-for="item in stats"
        :key="item.label"
        class="col-span-12 sm:col-span-6 xl:col-span-3"
        :label="item.label"
        :value="item.value"
        :suffix="item.suffix"
        :delta="item.delta"
        :trend="item.trend"
        :accent="item.accent"
        :icon="item.icon"
        :hint="item.hint"
      />

      <AppCard
        class="col-span-12 xl:col-span-8"
        title="架构示例图表"
        description="静态示例数据，用于展示暗色主题下的图表样式"
      >
        <div ref="chartEl" class="h-[320px] w-full" />
      </AppCard>

      <AppCard class="col-span-12 xl:col-span-4" title="技术栈">
        <ul class="stack-list">
          <li v-for="item in stackItems" :key="item.label" class="stack-list__item">
            <span class="stack-list__icon">
              <component :is="item.icon" :size="16" />
            </span>
            <span class="stack-list__text">
              <span class="stack-list__label">{{ item.label }}</span>
              <span class="stack-list__desc">{{ item.desc }}</span>
            </span>
          </li>
        </ul>
      </AppCard>
    </div>
  </div>
</template>

<style scoped lang="scss">
.stack-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.stack-list__item {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 10px 12px;
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-md);
}

.stack-list__icon {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  color: var(--color-primary);
  background-color: var(--color-primary-soft);
  border-radius: var(--radius-sm);
}

.stack-list__text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.stack-list__label {
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-medium);
  color: var(--color-text);
}

.stack-list__desc {
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

/* Tailwind 基础跨度在窄屏兜底，避免横向溢出 */
@media (max-width: 640px) {
  .col-span-12 {
    grid-column: span 12 / span 12;
  }
}
</style>
