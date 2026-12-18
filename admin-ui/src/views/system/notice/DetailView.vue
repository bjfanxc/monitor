<script setup lang="ts">
import { computed, ref } from 'vue'
import { vLoading } from 'element-plus'
import { Bell, FileText, MessageSquare } from 'lucide-vue-next'
import { getNotice, type SysNotice } from '@/api/system/notice'

defineOptions({ name: 'NoticeDetailView' })

type OpenPayload = SysNotice | number | string | null | undefined

const visible = ref(false)
const loading = ref(false)
const detail = ref<SysNotice | null>(null)

const isStatusNormal = computed(() => {
  const status = detail.value?.status
  return status === '0' || (status as unknown) === 0
})

const hasContent = computed(() => {
  const content = detail.value?.noticeContent
  return content != null && String(content).trim() !== ''
})

const typeMeta = computed(() => {
  const noticeType = detail.value?.noticeType
  if (noticeType === '1') {
    return { label: '通知', className: 'type-notify', icon: Bell }
  }
  if (noticeType === '2') {
    return { label: '公告', className: 'type-announce', icon: MessageSquare }
  }
  return { label: '消息', className: 'type-notify', icon: FileText }
})

function open(payload: OpenPayload): void {
  let id: number | string | null = null
  let preset: SysNotice | null = null
  if (payload != null && typeof payload === 'object') {
    id = payload.noticeId ?? null
    if (payload.noticeContent != null) {
      preset = payload
    }
  } else {
    id = payload ?? null
  }
  visible.value = true
  if (preset) {
    detail.value = preset
    loading.value = false
    return
  }
  if (id == null || id === '') {
    detail.value = null
    loading.value = false
    return
  }
  loading.value = true
  detail.value = null
  getNotice(id)
    .then((res) => {
      detail.value = res.data ?? null
    })
    .catch(() => {
      detail.value = null
    })
    .finally(() => {
      loading.value = false
    })
}

function handleClosed(): void {
  detail.value = null
  loading.value = false
}

defineExpose({ open })
</script>

<template>
  <el-drawer
    v-model="visible"
    title="公告详情"
    direction="rtl"
    size="50%"
    append-to-body
    class="notice-detail-drawer"
    @closed="handleClosed"
  >
    <div v-loading="loading" class="notice-detail-drawer__body">
      <div v-if="!detail" class="notice-empty">
        <FileText :size="28" />
        <span>暂无数据</span>
      </div>
      <div v-else class="notice-page">
        <div class="notice-type-wrap">
          <span :class="['notice-type-tag', typeMeta.className]">
            <component :is="typeMeta.icon" :size="12" />
            {{ typeMeta.label }}
          </span>
        </div>

        <h1 class="notice-title">{{ detail.noticeTitle }}</h1>

        <div class="notice-meta">
          <span class="meta-item">
            <span>{{ detail.createBy || '—' }}</span>
          </span>
          <span class="meta-item">
            <span>{{ detail.createTime || '—' }}</span>
          </span>
          <span class="meta-item">
            <span :class="['status-dot', isStatusNormal ? 'status-ok' : 'status-off']"></span>
            <span>{{ isStatusNormal ? '正常' : '已关闭' }}</span>
          </span>
        </div>

        <div class="notice-divider">
          <span class="notice-divider-dot"></span>
          <span class="notice-divider-dot"></span>
          <span class="notice-divider-dot"></span>
        </div>

        <div class="notice-body">
          <div v-if="hasContent" class="notice-content" v-html="detail.noticeContent" />
          <div v-else class="notice-empty notice-empty--inner">
            <FileText :size="28" />
            <span>暂无内容</span>
          </div>
        </div>
      </div>
    </div>
  </el-drawer>
</template>

<style scoped lang="scss">
.notice-detail-drawer__body {
  height: 100%;
  padding: 10px 16px 22px;
  overflow: auto;
}

.notice-page {
  max-width: 760px;
  margin: 0 auto;
  padding: 8px 8px 20px;
  animation: notice-fade-up 0.28s ease both;
}

@keyframes notice-fade-up {
  from {
    opacity: 0;
    transform: translateY(14px);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.notice-type-tag {
  display: inline-flex;
  gap: 5px;
  align-items: center;
  padding: 3px 12px;
  margin-bottom: 14px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1px;
  text-transform: uppercase;
  border-radius: 2px;
}

.type-notify {
  color: #f59e0b;
  background: rgba(217, 119, 6, 0.16);
  border-left: 3px solid #d97706;
}

.type-announce {
  color: #34d399;
  background: rgba(56, 161, 105, 0.16);
  border-left: 3px solid #38a169;
}

.notice-title {
  margin: 0 0 16px;
  font-size: 22px;
  font-weight: 700;
  line-height: 1.45;
  letter-spacing: -0.2px;
  color: var(--color-text);
}

.notice-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  align-items: center;
  padding: 12px 0;
  margin-bottom: 28px;
  border-top: 1px solid var(--color-border);
  border-bottom: 1px solid var(--color-border);
}

.meta-item {
  display: flex;
  gap: 5px;
  align-items: center;
  font-size: 12px;
  color: var(--color-text-secondary);
}

.status-dot {
  display: inline-block;
  width: 7px;
  height: 7px;
  margin-right: 4px;
  border-radius: 50%;
}

.status-ok {
  background: #38a169;
}

.status-off {
  background: #e53e3e;
}

.notice-divider {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 24px;
}

.notice-divider::before,
.notice-divider::after {
  flex: 1;
  height: 1px;
  content: '';
  background: linear-gradient(to right, transparent, var(--color-border), transparent);
}

.notice-divider-dot {
  width: 6px;
  height: 6px;
  background: var(--color-muted);
  border-radius: 50%;
}

.notice-body {
  min-height: 120px;
  padding: 28px 32px;
  background: var(--color-panel);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-sm);
}

.notice-content {
  font-size: 14px;
  line-height: 1.85;
  color: var(--color-text);
  word-break: break-word;
}

.notice-content :deep(p) {
  margin: 0 0 1em;
}

.notice-content :deep(h1),
.notice-content :deep(h2),
.notice-content :deep(h3) {
  margin: 1.4em 0 0.6em;
  font-weight: 700;
  color: var(--color-text);
}

.notice-content :deep(h1) {
  font-size: 18px;
}

.notice-content :deep(h2) {
  font-size: 16px;
}

.notice-content :deep(h3) {
  font-size: 14px;
}

.notice-content :deep(a) {
  color: var(--color-primary);
  text-decoration: underline;
}

.notice-content :deep(img) {
  max-width: 100%;
  margin: 8px 0;
  border-radius: 4px;
}

.notice-content :deep(ul),
.notice-content :deep(ol) {
  padding-left: 20px;
  margin: 0 0 1em;
}

.notice-content :deep(li) {
  margin-bottom: 4px;
}

.notice-content :deep(blockquote) {
  padding: 6px 16px;
  margin: 1em 0;
  color: var(--color-text-secondary);
  background: var(--color-bg-subtle);
  border-left: 3px solid var(--color-border);
}

.notice-content :deep(table) {
  width: 100%;
  margin: 1em 0;
  font-size: 13px;
  border-collapse: collapse;
}

.notice-content :deep(table th),
.notice-content :deep(table td) {
  padding: 7px 12px;
  border: 1px solid var(--color-border);
}

.notice-content :deep(table th) {
  font-weight: 600;
  background: var(--color-bg-subtle);
}

.notice-empty {
  display: flex;
  flex-direction: column;
  gap: 10px;
  align-items: center;
  padding: 40px 0;
  font-size: 13px;
  color: var(--color-muted);
}

.notice-empty--inner {
  padding: 32px 0;
}
</style>

<style lang="scss">
.notice-detail-drawer {
  .el-drawer__header {
    padding: 16px 20px;
    margin-bottom: 0;
    font-size: 16px;
    font-weight: 600;
    color: var(--color-text);
    border-bottom: 1px solid var(--color-border);
  }

  .el-drawer__body {
    background: var(--color-bg-subtle);
  }
}
</style>
