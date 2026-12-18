<script setup lang="ts">
import { ref } from 'vue'
import { Search } from 'lucide-vue-next'
import { menuIconNames, resolveMenuIcon } from '@/layout/utils/menuIcon'

defineOptions({ name: 'IconSelect' })

const props = defineProps<{
  activeIcon?: string
}>()

const emit = defineEmits<{
  (e: 'selected', name: string): void
}>()

const name = ref('')
const iconList = ref<string[]>([...menuIconNames])

function filterIcons(): void {
  iconList.value = [...menuIconNames]
  if (name.value) {
    iconList.value = iconList.value.filter((item) => item.includes(name.value))
  }
}

function selectedIcon(iconName: string): void {
  emit('selected', iconName)
  document.body.click()
}

function reset(): void {
  name.value = ''
  iconList.value = [...menuIconNames]
}

defineExpose({ reset })
</script>

<template>
  <div class="icon-body">
    <el-input
      v-model="name"
      class="icon-search"
      clearable
      placeholder="请输入图标名称"
      @clear="filterIcons"
      @input="filterIcons"
    >
      <template #suffix>
        <Search class="el-input__icon" :size="14" />
      </template>
    </el-input>
    <div class="icon-list">
      <div class="list-container">
        <div
          v-for="(item, index) in iconList"
          :key="index"
          class="icon-item-wrapper"
          @click="selectedIcon(item)"
        >
          <div :class="['icon-item', { active: props.activeIcon === item }]">
            <component :is="resolveMenuIcon(item)" :size="16" class="icon" />
            <span>{{ item }}</span>
          </div>
        </div>
        <div v-if="iconList.length === 0" class="icon-empty">暂无匹配图标</div>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.icon-body {
  width: 100%;
  padding: 10px;

  .icon-search {
    position: relative;
    margin-bottom: 5px;
  }

  .icon-list {
    height: 200px;
    overflow: auto;

    .list-container {
      display: flex;
      flex-wrap: wrap;

      .icon-item-wrapper {
        display: flex;
        width: calc(100% / 3);
        height: 25px;
        line-height: 25px;
        cursor: pointer;

        .icon-item {
          display: flex;
          gap: 3px;
          align-items: center;
          max-width: 100%;
          height: 100%;
          padding: 0 5px;
          color: var(--color-text-secondary);

          &:hover {
            color: var(--color-text);
            background: var(--color-panel-hover);
            border-radius: 5px;
          }

          .icon {
            flex-shrink: 0;
          }

          span {
            display: inline-block;
            padding-left: 2px;
            overflow: hidden;
            text-overflow: ellipsis;
            white-space: nowrap;
          }
        }

        .icon-item.active {
          color: var(--color-primary);
          background: var(--color-primary-soft);
          border-radius: 5px;
        }
      }

      .icon-empty {
        width: 100%;
        padding: 16px 0;
        font-size: var(--font-size-xs);
        color: var(--color-muted);
        text-align: center;
      }
    }
  }
}
</style>
