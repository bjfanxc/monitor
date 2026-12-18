<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import AppButton from '@/components/app/AppButton.vue'
import { updateUserProfile, type SysUser } from '@/api/system/user'
import modal from '@/utils/modal'
import tab from '@/utils/tab'

defineOptions({ name: 'ProfileUserInfo' })

const props = defineProps<{
  user?: SysUser
}>()

const emit = defineEmits<{
  (e: 'updated', payload: Partial<SysUser>): void
}>()

const formRef = ref<FormInstance>()
const submitting = ref(false)

const form = reactive<SysUser>({
  nickName: undefined,
  phonenumber: undefined,
  email: undefined,
  sex: undefined,
})

const rules: FormRules = {
  nickName: [{ required: true, message: '用户昵称不能为空', trigger: 'blur' }],
  email: [
    { required: true, message: '邮箱地址不能为空', trigger: 'blur' },
    { type: 'email', message: '请输入正确的邮箱地址', trigger: ['blur', 'change'] },
  ],
  phonenumber: [
    { required: true, message: '手机号码不能为空', trigger: 'blur' },
    {
      pattern: /^1[3|4|5|6|7|8|9][0-9]\d{8}$/,
      message: '请输入正确的手机号码',
      trigger: 'blur',
    },
  ],
}

watch(
  () => props.user,
  (user) => {
    if (!user) return
    form.nickName = user.nickName
    form.phonenumber = user.phonenumber
    form.email = user.email
    form.sex = user.sex
  },
  { immediate: true }
)

function submit(): void {
  if (!formRef.value || submitting.value) return
  formRef.value
    .validate()
    .then(() => {
      submitting.value = true
      return updateUserProfile({ ...form })
        .then(() => {
          modal.msgSuccess('修改成功')
          emit('updated', {
            nickName: form.nickName,
            phonenumber: form.phonenumber,
            email: form.email,
            sex: form.sex,
          })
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
  <el-form ref="formRef" :model="form" :rules="rules" label-width="80px" class="profile-info-form">
    <el-form-item label="用户昵称" prop="nickName">
      <el-input v-model="form.nickName" maxlength="30" />
    </el-form-item>
    <el-form-item label="手机号码" prop="phonenumber">
      <el-input v-model="form.phonenumber" maxlength="11" />
    </el-form-item>
    <el-form-item label="邮箱" prop="email">
      <el-input v-model="form.email" maxlength="50" />
    </el-form-item>
    <el-form-item label="性别">
      <el-radio-group v-model="form.sex">
        <el-radio value="0">男</el-radio>
        <el-radio value="1">女</el-radio>
      </el-radio-group>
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
.profile-info-form {
  max-width: 560px;
  padding-top: 4px;
}

.profile-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}
</style>
