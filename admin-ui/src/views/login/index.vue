<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { Lock, RefreshCw, ShieldCheck, User } from 'lucide-vue-next'
import { getCodeImg } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppThemeToggle from '@/components/app/AppThemeToggle.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const appTitle = import.meta.env.VITE_APP_TITLE || '监控管理系统'
const formRef = ref<FormInstance>()
const loading = ref(false)
const captchaEnabled = ref(true)
const captchaUrl = ref('')
const form = reactive({
  username: '',
  password: '',
  code: '',
  uuid: '',
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  code: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
}

async function refreshCaptcha(): Promise<void> {
  try {
    const res = await getCodeImg()
    captchaEnabled.value = res.captchaEnabled !== false
    captchaUrl.value = res.img ? `data:image/gif;base64,${res.img}` : ''
    form.uuid = res.uuid ?? ''
    form.code = ''
  } catch {
    captchaEnabled.value = false
  }
}

async function handleLogin(): Promise<void> {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  loading.value = true
  try {
    await userStore.login({
      username: form.username,
      password: form.password,
      code: captchaEnabled.value ? form.code : undefined,
      uuid: form.uuid,
    })
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.replace(redirect)
  } catch {
    if (captchaEnabled.value) {
      await refreshCaptcha()
    }
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void refreshCaptcha()
})
</script>

<template>
  <div class="login-page">
    <div class="login-theme-toggle">
      <AppThemeToggle compact />
    </div>

    <div class="login-shell">
      <div class="login-brand">
        <span class="login-brand__badge">
          <ShieldCheck :size="14" />
          MONITOR PLATFORM
        </span>
        <h1 class="login-brand__title">{{ appTitle }}</h1>
        <p class="login-brand__desc">统一监控与运维管理平台，保障系统运行状态清晰可见。</p>
      </div>

      <AppCard class="login-card" padding="lg">
        <template #header>
          <div class="login-title">
            <span class="login-title__main">账号登录</span>
            <span class="login-title__sub">请输入您的账号信息以继续</span>
          </div>
        </template>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
          <el-form-item label="账号" prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入账号"
              :prefix-icon="User"
              size="large"
              autocomplete="username"
            />
          </el-form-item>

          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              size="large"
              show-password
              autocomplete="current-password"
              @keyup.enter="handleLogin"
            />
          </el-form-item>

          <el-form-item v-if="captchaEnabled" label="验证码" prop="code">
            <div class="flex w-full items-center gap-2">
              <el-input
                v-model="form.code"
                placeholder="请输入验证码"
                size="large"
                @keyup.enter="handleLogin"
              />
              <button
                type="button"
                class="captcha-btn"
                aria-label="刷新验证码"
                @click="refreshCaptcha"
              >
                <img v-if="captchaUrl" :src="captchaUrl" alt="验证码" class="captcha-img" />
                <RefreshCw v-else :size="18" />
              </button>
            </div>
          </el-form-item>

          <AppButton variant="primary" size="lg" block :loading="loading" @click="handleLogin">
            登录
          </AppButton>
        </el-form>
      </AppCard>
    </div>
  </div>
</template>

<style scoped lang="scss">
.login-page {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100%;
  padding: 32px 16px;
  background-color: var(--color-bg);
}

.login-theme-toggle {
  position: absolute;
  top: 20px;
  right: 20px;
}

.login-shell {
  display: flex;
  gap: 48px;
  align-items: center;
  justify-content: center;
  width: 100%;
  max-width: 900px;
}

.login-brand {
  flex: 1;
  min-width: 0;
}

.login-brand__badge {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  padding: 4px 10px;
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-semibold);
  color: var(--color-primary);
  letter-spacing: 0.06em;
  background-color: var(--color-primary-soft);
  border: 1px solid var(--color-primary-border);
  border-radius: var(--radius-pill);
}

.login-brand__title {
  margin: 16px 0 0;
  font-size: var(--font-size-4xl);
  font-weight: var(--font-weight-bold);
  line-height: 1.15;
  color: var(--color-text);
}

.login-brand__desc {
  max-width: 360px;
  margin: 12px 0 0;
  font-size: var(--font-size-base);
  line-height: 1.6;
  color: var(--color-muted);
}

.login-card {
  width: 100%;
  max-width: 400px;
}

.login-title {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.login-title__main {
  font-size: var(--font-size-xl);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text);
}

.login-title__sub {
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

.captcha-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  width: 120px;
  height: 40px;
  padding: 0;
  overflow: hidden;
  color: var(--color-muted);
  cursor: pointer;
  background-color: var(--color-panel-secondary);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  transition: border-color var(--transition-fast);

  &:hover {
    border-color: var(--color-border-strong);
  }
}

.captcha-img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transform: scale(1.06);
}

@media (max-width: 860px) {
  .login-shell {
    flex-direction: column;
    gap: 28px;
    max-width: 420px;
  }

  .login-brand {
    text-align: center;
  }

  .login-brand__title {
    font-size: var(--font-size-2xl);
  }

  .login-brand__desc {
    margin-right: auto;
    margin-left: auto;
  }
}
</style>
