<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import AppButton from '@/components/app/AppButton.vue'

const route = useRoute()
const router = useRouter()

function back(): void {
  if (route.query.noGoBack) {
    void router.push({ path: '/' })
  } else {
    router.go(-1)
  }
}
</script>

<template>
  <div class="err-page">
    <div class="err-code">401</div>
    <div class="err-title">您没有访问权限！</div>
    <div class="err-desc">对不起，您没有访问权限，请不要进行非法操作！您可以返回主页面</div>
    <div class="err-actions">
      <AppButton variant="primary" @click="back">返回</AppButton>
      <RouterLink to="/">
        <AppButton variant="outline">回首页</AppButton>
      </RouterLink>
    </div>
  </div>
</template>

<style scoped lang="scss">
.err-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
  align-items: center;
  justify-content: center;
  min-height: 100%;
  padding: 48px 24px;
  text-align: center;
  background-color: var(--color-bg);
}

.err-code {
  font-size: 72px;
  font-weight: var(--font-weight-bold);
  line-height: 1;
  color: var(--color-primary);
}

.err-title {
  font-size: var(--font-size-xl);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text);
}

.err-desc {
  max-width: 420px;
  font-size: var(--font-size-sm);
  color: var(--color-muted);
}

.err-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  justify-content: center;
  margin-top: 8px;
}
</style>
