<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage, ElMessageBox, ElNotification } from 'element-plus'
import { Bell, Plus, Settings, Trash2 } from 'lucide-vue-next'
import AppBadge from '@/components/app/AppBadge.vue'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppDialog from '@/components/app/AppDialog.vue'
import AppDropdown, { type AppDropdownItem } from '@/components/app/AppDropdown.vue'
import AppEmpty from '@/components/app/AppEmpty.vue'
import AppInput from '@/components/app/AppInput.vue'
import AppLoading from '@/components/app/AppLoading.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import AppSearch from '@/components/app/AppSearch.vue'
import AppStatCard from '@/components/app/AppStatCard.vue'
import AppTag from '@/components/app/AppTag.vue'
import AppThemeToggle from '@/components/app/AppThemeToggle.vue'

defineOptions({ name: 'DesignSystem' })

const inputValue = ref('')
const searchValue = ref('')
const dialogVisible = ref(false)
const selectedDropdown = ref('')
const tablePage = ref(1)

const dropdownItems: AppDropdownItem[] = [
  { key: 'edit', label: '编辑', description: '修改当前记录', icon: Settings },
  { key: 'duplicate', label: '复制', description: '创建一条副本' },
  { key: 'divider', label: '', divider: true },
  { key: 'delete', label: '删除', description: '不可恢复', icon: Trash2, danger: true },
]

const tableData = [
  { id: 1, name: '生产监控节点 A', status: '运行中', region: '华东', updated: '2026-12-15 10:24' },
  { id: 2, name: '测试监控节点 B', status: '告警', region: '华北', updated: '2026-12-15 09:12' },
  { id: 3, name: '灾备监控节点 C', status: '已停止', region: '华南', updated: '2026-12-14 22:08' },
]

const tokens = [
  { name: '--color-bg', value: 'var(--color-bg)', desc: '主背景' },
  { name: '--color-panel', value: 'var(--color-panel)', desc: '卡片背景' },
  { name: '--color-panel-secondary', value: 'var(--color-panel-secondary)', desc: '次级卡片背景' },
  { name: '--color-border', value: 'var(--color-border)', desc: '低对比边框' },
  { name: '--color-text', value: 'var(--color-text)', desc: '主文字' },
  { name: '--color-muted', value: 'var(--color-muted)', desc: '次级文字' },
  { name: '--color-primary', value: 'var(--color-primary)', desc: '紫色主强调' },
  { name: '--color-success', value: 'var(--color-success)', desc: '绿色辅助' },
  { name: '--color-info', value: 'var(--color-info)', desc: '蓝色辅助' },
  { name: '--color-warning', value: 'var(--color-warning)', desc: '橙色辅助' },
  { name: '--color-danger', value: 'var(--color-danger)', desc: '危险色' },
]

function statusVariant(status: string): 'success' | 'warning' | 'neutral' {
  if (status === '运行中') {
    return 'success'
  }
  if (status === '告警') {
    return 'warning'
  }
  return 'neutral'
}

function handleSearch(): void {
  ElMessage.success(`搜索：${searchValue.value || '（空）'}`)
}

function handleDropdownSelect(key: string): void {
  selectedDropdown.value = key
  if (key === 'delete') {
    ElMessage.warning('已选择删除操作（仅演示）')
  } else {
    ElMessage.success(`已选择：${key}`)
  }
}

function openMessageBox(): void {
  ElMessageBox.confirm('确认执行该示例操作吗？', '确认提示', {
    confirmButtonText: '确认',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(() => ElMessage.success('已确认'))
    .catch(() => ElMessage.info('已取消'))
}

function openNotification(): void {
  ElNotification({ title: '系统通知', message: '这是一条暗色主题通知示例', type: 'info' })
}
</script>

<template>
  <div class="page-container">
    <AppPageHeader
      eyebrow="DESIGN SYSTEM"
      title="Dark SaaS Design System"
      description="设计 Token、公共组件与 Element Plus 暗色主题预览（仅开发环境可见）。"
    >
      <template #extra>
        <AppThemeToggle />
        <AppButton variant="secondary" @click="dialogVisible = true">
          <template #icon><Plus :size="15" /></template>
          打开弹窗
        </AppButton>
      </template>
    </AppPageHeader>

    <!-- Tokens -->
    <AppCard title="设计 Token" description="所有组件通过 CSS 变量引用，不写死颜色">
      <div class="token-grid">
        <div v-for="item in tokens" :key="item.name" class="token-item">
          <span class="token-swatch" :style="{ background: item.value }" />
          <div class="token-meta">
            <code class="token-name">{{ item.name }}</code>
            <span class="token-desc">{{ item.desc }}</span>
          </div>
        </div>
      </div>
    </AppCard>

    <!-- Stats -->
    <div class="bento-grid">
      <AppStatCard
        class="col-span-12 sm:col-span-6 xl:col-span-3"
        label="今日活跃用户"
        :value="12840"
        delta="+9.2%"
        trend="up"
        accent="primary"
        :icon="Bell"
        hint="较昨日"
      />
      <AppStatCard
        class="col-span-12 sm:col-span-6 xl:col-span-3"
        label="成功任务"
        :value="98.6"
        suffix="%"
        delta="+1.4%"
        trend="up"
        accent="success"
        :icon="Plus"
        hint="近 24 小时"
      />
      <AppStatCard
        class="col-span-12 sm:col-span-6 xl:col-span-3"
        label="平均耗时"
        :value="132"
        suffix="ms"
        delta="-5.1%"
        trend="down"
        accent="info"
        hint="性能优化"
      />
      <AppStatCard
        class="col-span-12 sm:col-span-6 xl:col-span-3"
        label="待处理告警"
        :value="4"
        suffix="条"
        delta="持平"
        trend="flat"
        accent="warning"
        hint="需关注"
      />
    </div>

    <!-- Buttons & tags -->
    <div class="bento-grid">
      <AppCard class="col-span-12 xl:col-span-6" title="按钮 AppButton">
        <div class="demo-row">
          <AppButton variant="primary">主按钮</AppButton>
          <AppButton variant="secondary">次按钮</AppButton>
          <AppButton variant="outline">描边</AppButton>
          <AppButton variant="ghost">幽灵</AppButton>
          <AppButton variant="success">成功</AppButton>
          <AppButton variant="danger">危险</AppButton>
          <AppButton variant="primary" loading>加载中</AppButton>
          <AppButton variant="primary" disabled>禁用</AppButton>
          <AppButton variant="secondary" icon-only aria-label="设置">
            <template #icon><Settings :size="16" /></template>
          </AppButton>
        </div>
        <div class="demo-row">
          <AppButton size="sm">小号</AppButton>
          <AppButton size="md">默认</AppButton>
          <AppButton size="lg">大号</AppButton>
        </div>
      </AppCard>

      <AppCard class="col-span-12 xl:col-span-6" title="标签 AppTag 与徽标 AppBadge">
        <div class="demo-row">
          <AppTag variant="neutral">默认</AppTag>
          <AppTag variant="primary" dot>进行中</AppTag>
          <AppTag variant="success" dot>运行中</AppTag>
          <AppTag variant="warning">告警</AppTag>
          <AppTag variant="danger" rounded="sm">异常</AppTag>
          <AppTag variant="info">信息</AppTag>
        </div>
        <div class="demo-row">
          <AppBadge :count="12">
            <AppButton variant="secondary">消息</AppButton>
          </AppBadge>
          <AppBadge :count="128" :max="99" variant="danger">
            <AppButton variant="secondary">通知</AppButton>
          </AppBadge>
          <AppBadge dot variant="success" standalone>在线</AppBadge>
        </div>
      </AppCard>
    </div>

    <!-- Inputs -->
    <div class="bento-grid">
      <AppCard class="col-span-12 xl:col-span-6" title="输入 AppInput 与搜索 AppSearch">
        <div class="demo-stack">
          <AppInput v-model="inputValue" label="名称" placeholder="请输入名称" hint="支持清空与前后缀" clearable />
          <AppInput
            v-model="inputValue"
            label="错误状态"
            placeholder="示例错误"
            error="该字段为必填项"
            size="sm"
          />
          <AppInput
            v-model="inputValue"
            label="禁用状态"
            placeholder="不可编辑"
            disabled
          />
          <AppSearch
            v-model="searchValue"
            placeholder="搜索节点、指标或日志..."
            clearable
            @search="handleSearch"
          />
        </div>
      </AppCard>

      <AppCard class="col-span-12 xl:col-span-6" title="下拉 AppDropdown">
        <div class="demo-row">
          <AppDropdown
            :items="dropdownItems"
            trigger-text="更多操作"
            @select="handleDropdownSelect"
          />
          <AppDropdown :items="dropdownItems" trigger-text="右上对齐" placement="bottom-end" />
          <span class="demo-hint">最近选择：{{ selectedDropdown || '无' }}</span>
        </div>
      </AppCard>
    </div>

    <!-- Empty & Loading -->
    <div class="bento-grid">
      <AppCard class="col-span-12 xl:col-span-6" title="空状态 AppEmpty">
        <AppEmpty description="当前筛选条件下没有匹配的监控节点">
          <AppButton size="sm" variant="outline">刷新数据</AppButton>
        </AppEmpty>
      </AppCard>
      <AppCard class="col-span-12 xl:col-span-6" title="加载 AppLoading">
        <div class="demo-loading-box">
          <AppLoading text="正在加载监控数据..." />
        </div>
        <AppLoading size="sm" text="紧凑加载" />
      </AppCard>
    </div>

    <!-- Element Plus -->
    <AppCard title="Element Plus 暗色适配" description="表格、表单、分页、消息与浮层均使用主题变量">
      <div class="ep-toolbar">
        <el-space wrap>
          <el-button type="primary">主要按钮</el-button>
          <el-button type="success">成功</el-button>
          <el-button type="warning">警告</el-button>
          <el-button type="danger">危险</el-button>
          <el-button>默认</el-button>
          <el-button type="primary" plain>朴素</el-button>
          <el-button disabled>禁用</el-button>
        </el-space>
        <el-space wrap>
          <el-button @click="openMessageBox">消息框</el-button>
          <el-button @click="openNotification">通知</el-button>
          <el-button @click="dialogVisible = true">自定义弹窗</el-button>
        </el-space>
      </div>

      <div class="ep-form-grid">
        <el-form label-position="top">
          <el-form-item label="下拉框">
            <el-select placeholder="请选择区域" clearable style="width: 100%">
              <el-option label="华东" value="east" />
              <el-option label="华北" value="north" />
              <el-option label="华南" value="south" />
            </el-select>
          </el-form-item>
        </el-form>
        <el-form label-position="top">
          <el-form-item label="日期选择">
            <el-date-picker type="date" placeholder="选择日期" style="width: 100%" />
          </el-form-item>
        </el-form>
        <el-form label-position="top">
          <el-form-item label="开关 / 多选 / 单选">
            <el-space wrap>
              <el-switch :model-value="true" />
              <el-checkbox :model-value="true">启用</el-checkbox>
              <el-radio :model-value="'a'" value="a">选项 A</el-radio>
            </el-space>
          </el-form-item>
        </el-form>
      </div>

      <el-table :data="tableData" stripe style="width: 100%; margin-top: 16px">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="name" label="节点名称" min-width="180" />
        <el-table-column prop="status" label="状态" width="120">
          <template #default="{ row }">
            <AppTag :variant="statusVariant(row.status)" size="sm" dot>{{ row.status }}</AppTag>
          </template>
        </el-table-column>
        <el-table-column prop="region" label="区域" width="100" />
        <el-table-column prop="updated" label="更新时间" min-width="160" />
        <el-table-column label="操作" width="140" fixed="right">
          <template #default>
            <el-button size="small" link type="primary">查看</el-button>
            <el-button size="small" link type="danger">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="ep-pagination">
        <el-pagination
          v-model:current-page="tablePage"
          layout="total, prev, pager, next, jumper"
          :total="68"
          background
        />
      </div>
    </AppCard>

    <AppDialog
      v-model="dialogVisible"
      title="AppDialog 示例"
      description="支持遮罩关闭、ESC 关闭与滚动内容区域"
      size="md"
    >
      <div class="dialog-body-demo">
        <p>这是自定义弹窗内容区域，采用设计系统面板背景与低对比边框。</p>
        <AppInput v-model="inputValue" label="备注" placeholder="请输入备注信息" />
      </div>
      <template #footer>
        <div class="dialog-footer-demo">
          <AppButton variant="ghost" @click="dialogVisible = false">取消</AppButton>
          <AppButton variant="primary" @click="dialogVisible = false">确认</AppButton>
        </div>
      </template>
    </AppDialog>
  </div>
</template>

<style scoped lang="scss">
.token-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 12px;
}

.token-item {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 10px;
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-md);
}

.token-swatch {
  flex-shrink: 0;
  width: 36px;
  height: 36px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.token-meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.token-name {
  font-family: var(--font-mono);
  font-size: var(--font-size-xs);
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.token-desc {
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

.demo-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.demo-row + .demo-row {
  margin-top: 14px;
}

.demo-stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.demo-hint {
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

.demo-loading-box {
  background-color: var(--color-panel-secondary);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-md);
}

.ep-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  justify-content: space-between;
}

.ep-form-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 16px;
  margin-top: 16px;
}

.ep-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
  overflow-x: auto;
}

.dialog-body-demo {
  display: flex;
  flex-direction: column;
  gap: 14px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.dialog-footer-demo {
  display: flex;
  gap: 8px;
  justify-content: flex-end;
}
</style>
