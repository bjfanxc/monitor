<script setup lang="ts">
import { computed, ref } from 'vue'
import { vLoading } from 'element-plus'
import { getUser, type SysUser } from '@/api/system/user'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'UserViewDrawer' })

const visible = ref(false)
const loading = ref(false)
const info = ref<SysUser>({})
const postOptions = ref<Array<{ postId?: number; postName?: string }>>([])
const roleOptions = ref<Array<{ roleId?: number; roleName?: string }>>([])
const sexOptions = ref<DictItem[]>([])

const sexLabel = computed(() => {
  const item = sexOptions.value.find((dict) => dict.value === info.value.sex)
  return item?.label || '-'
})

const postNames = computed(() => {
  if (!postOptions.value.length) return ''
  const ids = info.value.postIds || []
  return (
    postOptions.value
      .filter((post) => post.postId !== undefined && ids.includes(post.postId))
      .map((post) => post.postName)
      .filter(Boolean)
      .join('、') || ''
  )
})

const roleNames = computed(() => {
  if (!roleOptions.value.length) return ''
  const ids = info.value.roleIds || []
  return (
    roleOptions.value
      .filter((role) => role.roleId !== undefined && ids.includes(role.roleId))
      .map((role) => role.roleName)
      .filter(Boolean)
      .join('、') || ''
  )
})

function open(userId: number | string): void {
  visible.value = true
  loading.value = true
  getUser(userId)
    .then((response) => {
      const data: SysUser = { ...(response.data ?? {}) }
      data.postIds = response.postIds ?? []
      data.roleIds = response.roleIds ?? []
      info.value = data
      postOptions.value = response.posts ?? []
      roleOptions.value = response.roles ?? []
    })
    .catch((error) => {
      console.warn('[system/user] 获取用户详情失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

useDict('sys_user_sex')
  .then((result) => {
    sexOptions.value = result.sys_user_sex.value
  })
  .catch((error) => {
    console.warn('[system/user] 加载性别字典失败', error)
  })

defineExpose({ open })
</script>

<template>
  <el-drawer
    v-model="visible"
    title="用户信息详情"
    direction="rtl"
    size="68%"
    append-to-body
    class="detail-drawer"
  >
    <div v-loading="loading" class="drawer-content">
      <h4 class="section-header">基本信息</h4>
      <el-row :gutter="20" class="mb8">
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">用户名称：</label>
            <span class="info-value plaintext">{{ info.nickName }}</span>
          </div>
        </el-col>
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">归属部门：</label>
            <span class="info-value plaintext">{{ info.dept && info.dept.deptName }}</span>
          </div>
        </el-col>
      </el-row>
      <el-row :gutter="20" class="mb8">
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">手机号码：</label>
            <span class="info-value plaintext">{{ info.phonenumber }}</span>
          </div>
        </el-col>
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">邮箱：</label>
            <span class="info-value plaintext">{{ info.email }}</span>
          </div>
        </el-col>
      </el-row>
      <el-row :gutter="20" class="mb8">
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">登录账号：</label>
            <span class="info-value plaintext">{{ info.userName }}</span>
          </div>
        </el-col>
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">用户状态：</label>
            <span class="info-value plaintext">
              <el-tag size="small" :type="info.status === '0' ? 'success' : 'danger'">
                {{ info.status === '0' ? '正常' : '停用' }}
              </el-tag>
            </span>
          </div>
        </el-col>
      </el-row>
      <el-row :gutter="20" class="mb8">
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">岗位：</label>
            <span class="info-value plaintext">{{ postNames || '无岗位' }}</span>
          </div>
        </el-col>
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">用户性别：</label>
            <span class="info-value plaintext">{{ sexLabel }}</span>
          </div>
        </el-col>
      </el-row>
      <el-row :gutter="20" class="mb8">
        <el-col :span="24">
          <div class="info-item full-width">
            <label class="info-label">角色：</label>
            <span class="info-value plaintext">{{ roleNames || '无角色' }}</span>
          </div>
        </el-col>
      </el-row>
      <h4 class="section-header">其他信息</h4>
      <el-row :gutter="20" class="mb8">
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">创建者：</label>
            <span class="info-value plaintext">{{ info.createBy }}</span>
          </div>
        </el-col>
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">创建时间：</label>
            <span class="info-value plaintext">{{ info.createTime }}</span>
          </div>
        </el-col>
      </el-row>
      <el-row :gutter="20" class="mb8">
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">更新者：</label>
            <span class="info-value plaintext">{{ info.updateBy }}</span>
          </div>
        </el-col>
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">更新时间：</label>
            <span class="info-value plaintext">{{ info.updateTime }}</span>
          </div>
        </el-col>
      </el-row>
      <el-row :gutter="20" class="mb8">
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">最后登录IP：</label>
            <span class="info-value plaintext">{{ info.loginIp }}</span>
          </div>
        </el-col>
        <el-col :span="12">
          <div class="info-item">
            <label class="info-label">最后登录时间：</label>
            <span class="info-value plaintext">{{ info.loginDate }}</span>
          </div>
        </el-col>
      </el-row>
      <el-row :gutter="20" class="mb8">
        <el-col :span="24">
          <div class="info-item full-width">
            <label class="info-label">备注：</label>
            <span class="info-value plaintext">{{ info.remark }}</span>
          </div>
        </el-col>
      </el-row>
    </div>
  </el-drawer>
</template>

<style scoped lang="scss">
.drawer-content {
  padding: 4px 8px 24px;
}

.section-header {
  margin: 8px 0 16px;
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text-primary, #1f2937);
}

.section-header:not(:first-child) {
  margin-top: 24px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border, rgba(219, 228, 239, 0.95));
}

.mb8 {
  margin-bottom: 8px;
}

.info-item {
  display: flex;
  align-items: flex-start;
  min-height: 32px;
  line-height: 32px;
}

.info-label {
  flex-shrink: 0;
  width: 104px;
  text-align: right;
  color: var(--color-text-secondary, #6b7280);
}

.info-value {
  flex: 1;
  min-width: 0;
  color: var(--color-text-primary, #1f2937);
  word-break: break-word;
}

.info-value.plaintext {
  white-space: pre-wrap;
}

.full-width {
  width: 100%;
}
</style>
