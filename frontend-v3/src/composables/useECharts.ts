import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { EChartsOption } from 'echarts'
import { onBeforeUnmount, onMounted, type Ref } from 'vue'

echarts.use([
  BarChart,
  LineChart,
  PieChart,
  GridComponent,
  LegendComponent,
  TooltipComponent,
  CanvasRenderer,
])

export function useECharts(elRef: Ref<HTMLElement | null>, option: EChartsOption) {
  let chart: echarts.ECharts | null = null

  const resize = () => {
    chart?.resize()
  }

  onMounted(() => {
    if (!elRef.value) {
      return
    }
    chart = echarts.init(elRef.value)
    chart.setOption(option)
    window.addEventListener('resize', resize)
  })

  onBeforeUnmount(() => {
    window.removeEventListener('resize', resize)
    chart?.dispose()
    chart = null
  })

  return { resize }
}
