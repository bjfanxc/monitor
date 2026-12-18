<script setup lang="ts">
import { RouterLink } from 'vue-router'
import AppButton from '@/components/app/AppButton.vue'
</script>

<template>
  <div class="err-page">
    <div class="err-code">404</div>
    <div class="err-title">页面不存在或已被移除</div>
    <div class="err-desc">请检查访问地址是否正确，或返回首页继续浏览。</div>
    <RouterLink to="/">
      <AppButton variant="primary">返回首页</AppButton>
    </RouterLink>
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
  font-size: var(--font-size-sm);
  color: var(--color-muted);
}
</style>
