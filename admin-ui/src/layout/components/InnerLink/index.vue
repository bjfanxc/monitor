<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

defineOptions({ name: 'InnerLink' })

const props = defineProps<{
  iframeId?: string
  src?: string
}>()

const route = useRoute()

const iframeSrc = computed(() => props.src || route.meta.link || '')
const frameId = computed(() => props.iframeId || `iframe-${route.path}`)
</script>

<template>
  <div class="inner-link" style="height: calc(100vh - 84px)">
    <iframe :id="frameId" :src="iframeSrc" frameborder="0" width="100%" height="100%" />
  </div>
</template>
