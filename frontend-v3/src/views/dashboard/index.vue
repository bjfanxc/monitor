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
const textColor = cssVar('--color-muted', '#7e8598')
const borderColor = cssVar('--color-border', '#232834')
const primaryColor = cssVar('--color-primary', '#9b6cff')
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
    axisTick: { show: false },
  },
  yAxis: {
    type: 'value',
    axisLabel: { color: textColor },
    splitLine: { lineStyle: { color: borderColor, opacity: 0.6 } },
  },
  series: [
    {
      name: '示例指标 A',
      type: 'bar',
      data: [12, 18, 15, 22, 20, 16, 24],
      barWidth: 18,
      itemStyle: {
        color: {
          type: 'linear',
          x: 0,
          y: 0,
          x2: 0,
          y2: 1,
          colorStops: [
            { offset: 0, color: primaryColor },
            { offset: 1, color: 'rgba(155, 108, 255, 0.16)' },
          ],
        },
        borderRadius: [6, 6, 0, 0],
      },
    },
    {
      name: '示例指标 B',
      type: 'line',
      smooth: true,
      data: [10, 14, 13, 18, 17, 15, 21],
      symbol: 'circle',
      symbolSize: 6,
      itemStyle: { color: successColor },
      lineStyle: { width: 2.5, color: successColor },
      areaStyle: {
        color: {
          type: 'linear',
          x: 0,
          y: 0,
          x2: 0,
          y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(52, 211, 153, 0.24)' },
            { offset: 1, color: 'rgba(52, 211, 153, 0)' },
          ],
        },
      },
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

const heroMetrics = [
  { label: '在线服务', value: '128' },
  { label: '今日请求', value: '2.4M' },
  { label: '平均响应', value: '146ms' },
  { label: '待处理告警', value: '3' },
]

const stackItems = [
  { label: 'Vue 3 + TypeScript', desc: '组合式 API 与严格类型检查', icon: Layers },
  { label: 'Vite + Element Plus', desc: '按需导入与快速构建', icon: Zap },
  { label: 'Pinia + Router 4', desc: '状态管理与路由守卫', icon: ShieldCheck },
  { label: 'ECharts + Tailwind', desc: '图表与原子化样式', icon: Activity },
]
</script>

<template>
  <div class="page-container dashboard">
    <AppPageHeader
      eyebrow="OVERVIEW"
      title="工作台"
      description="查看系统运行概览、技术栈状态与示例指标（示例数据，非业务接口数据）。"
    >
      <template #extra>
        <AppTag variant="primary">运行正常</AppTag>
      </template>
    </AppPageHeader>

    <section class="hero-panel">
      <div class="hero-panel__content">
        <span class="hero-panel__badge">
          <span class="hero-panel__dot" aria-hidden="true" />
          LIVE WORKSPACE
        </span>
        <h2 class="hero-panel__title">系统运行全景</h2>
        <p class="hero-panel__desc">
          聚合服务健康度、请求流量与告警动态，快速定位异常并进入对应模块处理。
        </p>
        <ul class="hero-panel__chips">
          <li v-for="metric in heroMetrics" :key="metric.label" class="hero-chip">
            <span class="hero-chip__label">{{ metric.label }}</span>
            <span class="hero-chip__value">{{ metric.value }}</span>
          </li>
        </ul>
      </div>
      <div class="hero-panel__visual" aria-hidden="true">
        <span class="hero-panel__ring hero-panel__ring--outer" />
        <span class="hero-panel__ring hero-panel__ring--inner" />
        <span class="hero-panel__orb">
          <Activity :size="30" />
        </span>
        <span class="hero-panel__spark hero-panel__spark--a" />
        <span class="hero-panel__spark hero-panel__spark--b" />
      </div>
    </section>

    <div class="bento-grid">
      <AppStatCard
        v-for="item in stats"
        :key="item.label"
        class="dashboard-stat col-span-12 sm:col-span-6 xl:col-span-3"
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
        class="dashboard-chart col-span-12 xl:col-span-8"
        title="架构示例图表"
        description="静态示例数据，用于展示暗色主题下的图表样式"
      >
        <template #extra>
          <AppTag variant="primary">示例数据</AppTag>
        </template>
        <div ref="chartEl" class="h-[320px] w-full" />
      </AppCard>

      <AppCard class="dashboard-stack col-span-12 xl:col-span-4" title="技术栈">
        <ul class="stack-list">
          <li v-for="item in stackItems" :key="item.label" class="stack-list__item">
            <span class="stack-list__icon">
              <component :is="item.icon" :size="17" />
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
.hero-panel {
  position: relative;
  display: flex;
  gap: 24px;
  align-items: center;
  justify-content: space-between;
  padding: 28px;
  margin-bottom: var(--spacing-gap);
  overflow: hidden;
  background-image:
    radial-gradient(60% 120% at 100% 0%, var(--color-primary-glow), transparent 62%),
    linear-gradient(135deg, var(--color-panel) 0%, var(--color-bg-subtle) 100%);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
}

.hero-panel__content {
  position: relative;
  z-index: 1;
  min-width: 0;
  max-width: 620px;
}

.hero-panel__badge {
  display: inline-flex;
  gap: 8px;
  align-items: center;
  padding: 4px 12px;
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-semibold);
  color: var(--color-primary);
  text-transform: uppercase;
  letter-spacing: 0.1em;
  background-color: var(--color-primary-soft);
  border: 1px solid var(--color-primary-border);
  border-radius: var(--radius-pill);
}

.hero-panel__dot {
  width: 6px;
  height: 6px;
  background-color: var(--color-primary);
  border-radius: 50%;
  box-shadow: 0 0 10px var(--color-primary-glow);
}

.hero-panel__title {
  margin: 16px 0 0;
  font-size: var(--font-size-4xl);
  font-weight: var(--font-weight-bold);
  line-height: 1.1;
  color: var(--color-text);
  letter-spacing: -0.02em;
}

.hero-panel__desc {
  margin: 12px 0 0;
  font-size: var(--font-size-sm);
  line-height: 1.65;
  color: var(--color-muted-strong);
}

.hero-panel__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  padding: 0;
  margin: 20px 0 0;
  list-style: none;
}

.hero-chip {
  display: flex;
  gap: 10px;
  align-items: baseline;
  padding: 8px 14px;
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-md);
}

.hero-chip__label {
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

.hero-chip__value {
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text);
  font-variant-numeric: tabular-nums;
}

.hero-panel__visual {
  position: relative;
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 200px;
  height: 200px;
}

.hero-panel__ring {
  position: absolute;
  border-radius: 50%;
}

.hero-panel__ring--outer {
  inset: 0;
  border: 1px dashed var(--color-primary-border);
  opacity: 0.7;
}

.hero-panel__ring--inner {
  inset: 30px;
  background-color: var(--color-primary-soft);
  border: 1px solid var(--color-primary-border);
}

.hero-panel__orb {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 84px;
  height: 84px;
  color: var(--color-on-primary);
  background: var(--gradient-primary);
  border-radius: 26px;
  box-shadow:
    0 18px 44px var(--color-primary-glow),
    inset 0 1px 0 rgba(255, 255, 255, 0.24);
}

.hero-panel__spark {
  position: absolute;
  border-radius: 50%;
}

.hero-panel__spark--a {
  top: 22px;
  right: 36px;
  width: 10px;
  height: 10px;
  background-color: var(--color-info);
  box-shadow: 0 0 16px var(--color-info);
}

.hero-panel__spark--b {
  bottom: 26px;
  left: 44px;
  width: 8px;
  height: 8px;
  background-color: var(--color-success);
  box-shadow: 0 0 14px var(--color-success);
}

.dashboard-stat {
  position: relative;
  overflow: hidden;
  background-image: radial-gradient(
    120% 90% at 100% 0%,
    var(--stat-accent-soft),
    transparent 62%
  );
}

.dashboard-stat::after {
  position: absolute;
  top: 0;
  right: 0;
  left: 0;
  height: 2px;
  content: '';
  background-image: linear-gradient(90deg, var(--stat-accent), transparent 72%);
  opacity: 0.8;
}

.dashboard-chart {
  background-image:
    radial-gradient(70% 60% at 0% 0%, var(--color-primary-soft), transparent 62%),
    linear-gradient(180deg, var(--color-panel-secondary) 0%, transparent 34%);
}

.dashboard-stack {
  background-image: radial-gradient(
    90% 70% at 100% 0%,
    var(--color-primary-soft),
    transparent 60%
  );
}

.stack-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.stack-list__item {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 12px;
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-md);
  transition:
    background-color var(--transition-fast),
    border-color var(--transition-fast);
}

.stack-list__item:hover {
  background-color: var(--color-panel-hover);
  border-color: var(--color-primary-border);
}

.stack-list__icon {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  color: var(--color-primary);
  background-color: var(--color-primary-soft);
  border: 1px solid var(--color-primary-border);
  border-radius: var(--radius-sm);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.06);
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

@media (max-width: 900px) {
  .hero-panel__visual {
    width: 150px;
    height: 150px;
  }

  .hero-panel__ring--inner {
    inset: 22px;
  }

  .hero-panel__orb {
    width: 68px;
    height: 68px;
    border-radius: 22px;
  }
}

@media (max-width: 640px) {
  .hero-panel {
    flex-direction: column;
    align-items: flex-start;
    padding: 20px;
  }

  .hero-panel__title {
    font-size: var(--font-size-3xl);
  }

  .hero-panel__visual {
    display: none;
  }

  .col-span-12 {
    grid-column: span 12 / span 12;
  }
}
</style>
