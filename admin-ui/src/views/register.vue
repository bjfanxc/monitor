<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Lock, RefreshCw, ShieldCheck, User } from 'lucide-vue-next'
import { getCodeImg, register } from '@/api/auth'
import { useSettingsStore } from '@/stores/settings'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppThemeToggle from '@/components/app/AppThemeToggle.vue'

defineOptions({ name: 'Register' })

const router = useRouter()
const settingsStore = useSettingsStore()

const appTitle = import.meta.env.VITE_APP_TITLE || '监控管理系统'
const formRef = ref<FormInstance>()
const loading = ref(false)
const captchaEnabled = ref(true)
const codeUrl = ref('')

const registerForm = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  code: '',
  uuid: '',
})

function equalToPassword(_rule: unknown, value: string, callback: (error?: Error) => void): void {
  if (registerForm.password !== value) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const registerRules: FormRules = {
  username: [
    { required: true, trigger: 'blur', message: '请输入您的账号' },
    { min: 2, max: 20, message: '用户账号长度必须介于 2 和 20 之间', trigger: 'blur' },
  ],
  password: [
    { required: true, trigger: 'blur', message: '请输入您的密码' },
    { min: 5, max: 20, message: '用户密码长度必须介于 5 和 20 之间', trigger: 'blur' },
    {
      pattern: /^[^<>"'|\\]+$/,
      message: "不能包含非法字符：< > \" ' \\ |",
      trigger: 'blur',
    },
  ],
  confirmPassword: [
    { required: true, trigger: 'blur', message: '请再次输入您的密码' },
    { required: true, validator: equalToPassword, trigger: 'blur' },
  ],
  code: [{ required: true, trigger: 'change', message: '请输入验证码' }],
}

async function getCode(): Promise<void> {
  try {
    const res = await getCodeImg()
    captchaEnabled.value = res.captchaEnabled === undefined ? true : res.captchaEnabled
    if (captchaEnabled.value) {
      codeUrl.value = `data:image/gif;base64,${res.img ?? ''}`
      registerForm.uuid = res.uuid ?? ''
    }
  } catch {
    codeUrl.value = ''
  }
}

async function handleRegister(): Promise<void> {
  if (!formRef.value || loading.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  loading.value = true
  try {
    await register({
      username: registerForm.username,
      password: registerForm.password,
      confirmPassword: registerForm.confirmPassword,
      code: registerForm.code,
      uuid: registerForm.uuid,
    })
  } catch {
    loading.value = false
    if (captchaEnabled.value) {
      await getCode()
    }
    return
  }
  const username = registerForm.username
  await ElMessageBox.alert(
    `<font color='red'>恭喜你，您的账号 ${username} 注册成功！</font>`,
    '系统提示',
    {
      confirmButtonText: '确定',
      dangerouslyUseHTMLString: true,
      type: 'success',
    }
  ).catch(() => undefined)
  loading.value = false
  await router.push('/login')
}

onMounted(() => {
  void getCode()
})
</script>

<template>
  <div class="register-page">
    <div class="register-theme-toggle">
      <AppThemeToggle compact />
    </div>

    <div class="register-shell">
      <div class="register-brand">
        <span class="register-brand__badge">
          <ShieldCheck :size="14" />
          MONITOR PLATFORM
        </span>
        <h1 class="register-brand__title">{{ appTitle }}</h1>
        <p class="register-brand__desc">统一监控与运维管理平台，创建账号后即可登录使用。</p>
      </div>

      <AppCard class="register-card" padding="lg">
        <template #header>
          <div class="register-title">
            <span class="register-title__main">注册账号</span>
            <span class="register-title__sub">请填写以下信息完成账号注册</span>
          </div>
        </template>

        <el-form
          ref="formRef"
          :model="registerForm"
          :rules="registerRules"
          label-position="top"
          @submit.prevent
        >
          <el-form-item label="账号" prop="username">
            <el-input
              v-model="registerForm.username"
              placeholder="请输入账号"
              :prefix-icon="User"
              size="large"
              autocomplete="off"
              @keyup.enter="handleRegister"
            />
          </el-form-item>

          <el-form-item label="密码" prop="password">
            <el-input
              v-model="registerForm.password"
              type="password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              size="large"
              show-password
              autocomplete="off"
              @keyup.enter="handleRegister"
            />
          </el-form-item>

          <el-form-item label="确认密码" prop="confirmPassword">
            <el-input
              v-model="registerForm.confirmPassword"
              type="password"
              placeholder="请再次输入密码"
              :prefix-icon="Lock"
              size="large"
              show-password
              autocomplete="off"
              @keyup.enter="handleRegister"
            />
          </el-form-item>

          <el-form-item v-if="captchaEnabled" label="验证码" prop="code">
            <div class="flex w-full items-center gap-2">
              <el-input
                v-model="registerForm.code"
                placeholder="请输入验证码"
                size="large"
                autocomplete="off"
                @keyup.enter="handleRegister"
              />
              <button
                type="button"
                class="captcha-btn"
                aria-label="刷新验证码"
                @click="getCode"
              >
                <img v-if="codeUrl" :src="codeUrl" alt="验证码" class="captcha-img" />
                <RefreshCw v-else :size="18" />
              </button>
            </div>
          </el-form-item>

          <AppButton variant="primary" size="lg" block :loading="loading" @click="handleRegister">
            <span v-if="!loading">注 册</span>
            <span v-else>注 册 中...</span>
          </AppButton>

          <div class="register-login-link">
            <router-link class="link-type" to="/login">使用已有账户登录</router-link>
          </div>
        </el-form>
      </AppCard>
    </div>

    <div class="register-footer">
      <span>{{ settingsStore.footerContent }}</span>
    </div>
  </div>
</template>

<style scoped lang="scss">
.register-page {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100%;
  padding: 32px 16px 56px;
  background-color: var(--color-bg);
}

.register-theme-toggle {
  position: absolute;
  top: 20px;
  right: 20px;
}

.register-shell {
  display: flex;
  gap: 48px;
  align-items: center;
  justify-content: center;
  width: 100%;
  max-width: 900px;
}

.register-brand {
  flex: 1;
  min-width: 0;
}

.register-brand__badge {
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

.register-brand__title {
  margin: 16px 0 0;
  font-size: var(--font-size-4xl);
  font-weight: var(--font-weight-bold);
  line-height: 1.15;
  color: var(--color-text);
}

.register-brand__desc {
  max-width: 360px;
  margin: 12px 0 0;
  font-size: var(--font-size-base);
  line-height: 1.6;
  color: var(--color-muted);
}

.register-card {
  width: 100%;
  max-width: 400px;
}

.register-title {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.register-title__main {
  font-size: var(--font-size-xl);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text);
}

.register-title__sub {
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

.register-login-link {
  margin-top: 12px;
  text-align: right;
  font-size: var(--font-size-xs);
}

.register-footer {
  position: fixed;
  right: 0;
  bottom: 0;
  left: 0;
  height: 40px;
  font-size: 12px;
  line-height: 40px;
  color: var(--color-muted);
  text-align: center;
  letter-spacing: 1px;
}

@media (max-width: 860px) {
  .register-shell {
    flex-direction: column;
    gap: 28px;
    max-width: 420px;
  }

  .register-brand {
    text-align: center;
  }

  .register-brand__title {
    font-size: var(--font-size-2xl);
  }

  .register-brand__desc {
    margin-right: auto;
    margin-left: auto;
  }
}
</style>
