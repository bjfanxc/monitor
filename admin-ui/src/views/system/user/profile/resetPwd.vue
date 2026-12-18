<script setup lang="ts">
import { reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import AppButton from '@/components/app/AppButton.vue'
import { updateUserPwd } from '@/api/system/user'
import modal from '@/utils/modal'
import tab from '@/utils/tab'

defineOptions({ name: 'ProfileResetPwd' })

const formRef = ref<FormInstance>()
const submitting = ref(false)

const form = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

function equalToPassword(_rule: unknown, value: string, callback: (error?: Error) => void): void {
  if (value === '') {
    callback(new Error('确认密码不能为空'))
  } else if (value !== form.newPassword) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules: FormRules = {
  oldPassword: [{ required: true, message: '旧密码不能为空', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '新密码不能为空', trigger: 'blur' },
    { min: 6, max: 20, message: '长度在 6 到 20 个字符', trigger: 'blur' },
    {
      pattern: /^[^<>"'|\\]+$/,
      message: "不能包含非法字符：< > \" ' \\ |",
      trigger: 'blur',
    },
  ],
  confirmPassword: [{ required: true, validator: equalToPassword, trigger: 'blur' }],
}

function submit(): void {
  if (!formRef.value || submitting.value) return
  formRef.value
    .validate()
    .then(() => {
      submitting.value = true
      return updateUserPwd(form.oldPassword, form.newPassword)
        .then(() => {
          modal.msgSuccess('修改成功')
        })
        .finally(() => {
          submitting.value = false
        })
    })
    .catch(() => {
      // 表单校验失败或接口异常时忽略
    })
}

function close(): void {
  tab.closePage()
}
</script>

<template>
  <el-form ref="formRef" :model="form" :rules="rules" label-width="80px" class="profile-pwd-form">
    <el-form-item label="旧密码" prop="oldPassword">
      <el-input v-model="form.oldPassword" placeholder="请输入旧密码" type="password" show-password />
    </el-form-item>
    <el-form-item label="新密码" prop="newPassword">
      <el-input v-model="form.newPassword" placeholder="请输入新密码" type="password" show-password />
    </el-form-item>
    <el-form-item label="确认密码" prop="confirmPassword">
      <el-input
        v-model="form.confirmPassword"
        placeholder="请确认新密码"
        type="password"
        show-password
      />
    </el-form-item>
    <el-form-item>
      <div class="profile-form-actions">
        <AppButton variant="primary" size="sm" :loading="submitting" @click="submit">
          保存
        </AppButton>
        <AppButton variant="danger" size="sm" @click="close">关闭</AppButton>
      </div>
    </el-form-item>
  </el-form>
</template>

<style scoped lang="scss">
.profile-pwd-form {
  max-width: 560px;
  padding-top: 4px;
}

.profile-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}
</style>
