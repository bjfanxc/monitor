<script setup lang="ts">
/**
 * SvgIcon 兼容适配层
 * 原 Vue2 项目通过 <svg-icon icon-class="xxx" /> 渲染 assets/icons/svg 下的本地图标。
 * Vue3 项目统一使用 lucide-vue-next 图标，此处按原图标名称映射到对应的 Lucide 图标，
 * 保留 icon-class、class-name 等原调用方式。
 */
import { computed } from 'vue'
import { resolveMenuIcon } from '@/layout/utils/menuIcon'

defineOptions({ name: 'SvgIcon' })

const props = withDefaults(
  defineProps<{
    iconClass?: string
    className?: string
    /** 兼容原图标选择器的自定义样式能力 */
    color?: string
    size?: string | number
  }>(),
  {
    iconClass: '',
    className: '',
    color: undefined,
    size: undefined,
  }
)

const iconComponent = computed(() => resolveMenuIcon(props.iconClass))

const iconStyle = computed<Record<string, string>>(() => {
  const style: Record<string, string> = {}
  if (props.color) {
    style.color = props.color
  }
  if (props.size !== undefined) {
    style.fontSize = typeof props.size === 'number' ? `${props.size}px` : props.size
  }
  return style
})
</script>

<template>
  <span v-if="iconComponent" class="svg-icon" :style="iconStyle">
    <component :is="iconComponent" :class="className" :size="size ? undefined : '1em'" />
  </span>
</template>

<style scoped lang="scss">
.svg-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  vertical-align: -0.15em;
}
</style>
