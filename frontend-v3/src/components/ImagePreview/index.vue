<script setup lang="ts">
import { computed } from 'vue'
import { ImageOff } from 'lucide-vue-next'
import { isExternal } from '@/utils/validate'

defineOptions({ name: 'ImagePreview' })

const props = withDefaults(
  defineProps<{
    src?: string
    width?: number | string
    height?: number | string
  }>(),
  {
    src: '',
    width: '',
    height: '',
  }
)

const baseApi = import.meta.env.VITE_APP_BASE_API

function resolveSrc(raw: string): string {
  if (isExternal(raw)) {
    return raw
  }
  return `${baseApi}${raw}`
}

const realSrc = computed<string | undefined>(() => {
  if (!props.src) {
    return undefined
  }
  const realSrcValue = props.src.split(',')[0]
  if (!realSrcValue) {
    return undefined
  }
  return resolveSrc(realSrcValue)
})

const realSrcList = computed<string[]>(() => {
  if (!props.src) {
    return []
  }
  return props.src
    .split(',')
    .filter((item) => item !== '')
    .map((item) => resolveSrc(item))
})

const realWidth = computed(() =>
  typeof props.width === 'string' ? props.width : `${props.width}px`
)

const realHeight = computed(() =>
  typeof props.height === 'string' ? props.height : `${props.height}px`
)
</script>

<template>
  <el-image
    class="image-preview"
    :src="realSrc"
    fit="cover"
    :style="{ width: realWidth, height: realHeight }"
    :preview-src-list="realSrcList"
  >
    <template #error>
      <div class="image-slot">
        <ImageOff :size="28" />
      </div>
    </template>
  </el-image>
</template>

<style scoped lang="scss">
.image-preview {
  overflow: hidden;
  cursor: pointer;
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border-subtle);
  border-radius: 5px;
}

.image-preview :deep(.el-image__inner) {
  cursor: pointer;
  transition: transform var(--transition-fast);
}

.image-preview :deep(.el-image__inner:hover) {
  transform: scale(1.12);
}

.image-preview :deep(.image-slot) {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  font-size: 30px;
  color: var(--color-muted);
}
</style>
