<script setup lang="ts">
import { computed } from 'vue'

defineOptions({ name: 'Pagination' })

const props = withDefaults(
  defineProps<{
    total: number
    page?: number
    limit?: number
    pageSizes?: number[]
    pagerCount?: number
    layout?: string
    background?: boolean
    autoScroll?: boolean
    hidden?: boolean
  }>(),
  {
    page: 1,
    limit: 20,
    pageSizes: () => [10, 20, 30, 50],
    pagerCount: () => (typeof document !== 'undefined' && document.body.clientWidth < 992 ? 5 : 7),
    layout: 'total, sizes, prev, pager, next, jumper',
    background: true,
    autoScroll: true,
    hidden: false,
  }
)

const emit = defineEmits<{
  (e: 'update:page', value: number): void
  (e: 'update:limit', value: number): void
  (e: 'pagination', payload: { page: number; limit: number }): void
}>()

const currentPage = computed({
  get: () => props.page,
  set: (value: number) => emit('update:page', value),
})

const pageSize = computed({
  get: () => props.limit,
  set: (value: number) => emit('update:limit', value),
})

function scrollToTop(duration: number): void {
  const startTime = Date.now()
  const startPos =
    window.pageYOffset || document.documentElement.scrollTop || document.body.scrollTop || 0
  const requestAnimFrame = window.requestAnimationFrame.bind(window)

  function step(): void {
    const nowTime = Date.now()
    const relative = Math.min(1, (nowTime - startTime) / duration)
    const ease = 1 - Math.pow(1 - relative, 3)
    const scrollTop = Math.floor(startPos * (1 - ease))
    document.documentElement.scrollTop = scrollTop
    document.body.scrollTop = scrollTop
    if (relative < 1) {
      requestAnimFrame(step)
    }
  }

  requestAnimFrame(step)
}

function handleSizeChange(val: number): void {
  if (currentPage.value * val > props.total) {
    currentPage.value = 1
  }
  emit('pagination', { page: currentPage.value, limit: val })
  if (props.autoScroll) {
    scrollToTop(800)
  }
}

function handleCurrentChange(val: number): void {
  emit('pagination', { page: val, limit: pageSize.value })
  if (props.autoScroll) {
    scrollToTop(800)
  }
}
</script>

<template>
  <div :class="{ hidden: props.hidden }" class="pagination-container">
    <el-pagination
      v-model:current-page="currentPage"
      v-model:page-size="pageSize"
      :background="props.background"
      :layout="props.layout"
      :page-sizes="props.pageSizes"
      :pager-count="props.pagerCount"
      :total="props.total"
      @size-change="handleSizeChange"
      @current-change="handleCurrentChange"
    />
  </div>
</template>

<style scoped lang="scss">
.pagination-container {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  padding: 16px 0 0;
  background: transparent;
}

.pagination-container.hidden {
  display: none;
}

@media (max-width: 768px) {
  .pagination-container {
    justify-content: center;
    overflow-x: auto;
  }
}
</style>
