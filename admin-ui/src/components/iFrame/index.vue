<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

defineOptions({ name: 'IFrame' })

const props = defineProps<{
  src: string
}>()

const offset = 94.5
const height = ref(`${document.documentElement.clientHeight - offset}px`)
const loading = ref(true)
let loadingTimer: number | undefined

function updateHeight(): void {
  height.value = `${document.documentElement.clientHeight - offset}px`
}

onMounted(() => {
  loadingTimer = window.setTimeout(() => {
    loading.value = false
  }, 300)
  updateHeight()
  window.addEventListener('resize', updateHeight)
})

onBeforeUnmount(() => {
  if (loadingTimer !== undefined) {
    window.clearTimeout(loadingTimer)
  }
  window.removeEventListener('resize', updateHeight)
})
</script>

<template>
  <div v-loading="loading" class="app-iframe" :style="{ height }">
    <iframe :src="props.src" frameborder="no" style="width: 100%; height: 100%" scrolling="auto" />
  </div>
</template>

<style scoped lang="scss">
.app-iframe {
  width: 100%;
  min-height: 240px;
  overflow: hidden;
  background-color: var(--color-panel);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
}
</style>
