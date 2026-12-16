<script setup lang="ts">
import { computed, type Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { AppRouteRecord } from '@/router/routes'
import { isExternal } from '@/utils/validate'
import { parseMenuQuery, resolveMenuPath } from '../utils/menu'
import { resolveMenuIcon } from '../utils/menuIcon'

defineOptions({ name: 'SidebarMenuItem' })

const props = withDefaults(
  defineProps<{
    item: AppRouteRecord
    basePath?: string
    depth?: number
  }>(),
  {
    basePath: '',
    depth: 0,
  }
)

const nodeClass = computed(() => ['sidebar-node', `sidebar-node--depth-${Math.min(props.depth, 2)}`])

const route = useRoute()
const router = useRouter()

const fullPath = computed(() => resolveMenuPath(props.basePath ?? '', props.item.path))

const visibleChildren = computed(() =>
  (props.item.children ?? []).filter(
    (child) => !child.hidden && child.meta?.hidden !== true
  )
)

const hasSingleChild = computed(
  () => visibleChildren.value.length === 1 && !props.item.alwaysShow
)

const isLeaf = computed(() => visibleChildren.value.length === 0)

const leafTarget = computed<AppRouteRecord>(() => {
  if (hasSingleChild.value) {
    return visibleChildren.value[0]
  }
  return props.item
})

const leafFullPath = computed(() => {
  if (hasSingleChild.value) {
    return resolveMenuPath(fullPath.value, visibleChildren.value[0].path)
  }
  return fullPath.value
})

const leafTitle = computed(() => {
  if (isLeaf.value) {
    return props.item.meta?.title ?? ''
  }
  return leafTarget.value.meta?.title ?? ''
})

const leafIcon = computed<Component | null>(() => {
  const iconName = isLeaf.value ? props.item.meta?.icon : leafTarget.value.meta?.icon
  return resolveMenuIcon(iconName)
})

const groupIcon = computed<Component | null>(() => resolveMenuIcon(props.item.meta?.icon))

function handleSelect(index: string): void {
  if (isExternal(index)) {
    window.open(index, '_blank')
    return
  }
  const link = leafTarget.value.meta?.link
  if (link) {
    window.open(link, '_blank')
    return
  }
  if (route.path !== index) {
    void router.push({ path: index, query: parseMenuQuery(leafTarget.value.query) })
  }
}
</script>

<template>
  <el-menu-item
    v-if="visibleChildren.length === 0 || hasSingleChild"
    :class="nodeClass"
    :index="leafFullPath"
    @click="handleSelect(leafFullPath)"
  >
    <el-icon v-if="leafIcon">
      <component :is="leafIcon" :size="16" />
    </el-icon>
    <template #title>
      <span>{{ leafTitle }}</span>
    </template>
  </el-menu-item>
  <el-sub-menu v-else :class="nodeClass" :index="fullPath">
    <template #title>
      <el-icon v-if="groupIcon">
        <component :is="groupIcon" :size="16" />
      </el-icon>
      <span>{{ item.meta?.title }}</span>
    </template>
    <SidebarMenuItem
      v-for="child in visibleChildren"
      :key="child.path"
      :item="child"
      :base-path="fullPath"
      :depth="props.depth + 1"
    />
  </el-sub-menu>
</template>
