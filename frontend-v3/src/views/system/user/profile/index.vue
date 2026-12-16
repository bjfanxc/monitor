<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { Building2, CalendarDays, Mail, Phone, User, Users } from 'lucide-vue-next'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import { getUserProfile, type SysUser } from '@/api/system/user'
import UserAvatar from './userAvatar.vue'
import UserInfo from './userInfo.vue'
import ResetPwd from './resetPwd.vue'

defineOptions({ name: 'Profile' })

const route = useRoute()

const user = ref<SysUser>({})
const roleGroup = ref('')
const postGroup = ref('')
const selectedTab = ref('userinfo')

function resolveActiveTab(): void {
  const queryTab = route.query.activeTab
  const legacyTab = (route.params as Record<string, unknown>).activeTab
  const activeTab =
    typeof queryTab === 'string'
      ? queryTab
      : typeof legacyTab === 'string'
        ? legacyTab
        : ''
  if (activeTab) {
    selectedTab.value = activeTab
  }
}

function getUser(): void {
  getUserProfile()
    .then((response) => {
      user.value = response.data ?? {}
      roleGroup.value = response.roleGroup ?? ''
      postGroup.value = response.postGroup ?? ''
    })
    .catch((error) => {
      console.warn('[system/profile] 获取个人信息失败', error)
    })
}

function handleUserUpdated(payload: Partial<SysUser>): void {
  user.value = { ...user.value, ...payload }
}

onMounted(() => {
  resolveActiveTab()
  getUser()
})
</script>

<template>
  <div class="user-profile-page">
    <AppPageHeader title="个人中心" description="维护个人资料、登录密码与头像" />

    <div class="user-profile-grid">
      <AppCard title="个人信息" padding="sm">
        <div class="profile-avatar">
          <UserAvatar />
        </div>
        <ul class="profile-list">
          <li class="profile-list__item">
            <span class="profile-list__label">
              <User :size="15" />
              用户名称
            </span>
            <span class="profile-list__value">{{ user.userName || '-' }}</span>
          </li>
          <li class="profile-list__item">
            <span class="profile-list__label">
              <Phone :size="15" />
              手机号码
            </span>
            <span class="profile-list__value">{{ user.phonenumber || '-' }}</span>
          </li>
          <li class="profile-list__item">
            <span class="profile-list__label">
              <Mail :size="15" />
              用户邮箱
            </span>
            <span class="profile-list__value">{{ user.email || '-' }}</span>
          </li>
          <li class="profile-list__item">
            <span class="profile-list__label">
              <Building2 :size="15" />
              所属部门
            </span>
            <span class="profile-list__value">
              <template v-if="user.dept">{{ user.dept.deptName }} / {{ postGroup }}</template>
              <template v-else>-</template>
            </span>
          </li>
          <li class="profile-list__item">
            <span class="profile-list__label">
              <Users :size="15" />
              所属角色
            </span>
            <span class="profile-list__value">{{ roleGroup || '-' }}</span>
          </li>
          <li class="profile-list__item">
            <span class="profile-list__label">
              <CalendarDays :size="15" />
              创建日期
            </span>
            <span class="profile-list__value">{{ user.createTime || '-' }}</span>
          </li>
        </ul>
      </AppCard>

      <AppCard title="基本资料" padding="sm">
        <el-tabs v-model="selectedTab" class="profile-tabs">
          <el-tab-pane label="基本资料" name="userinfo">
            <UserInfo :user="user" @updated="handleUserUpdated" />
          </el-tab-pane>
          <el-tab-pane label="修改密码" name="resetPwd">
            <ResetPwd />
          </el-tab-pane>
        </el-tabs>
      </AppCard>
    </div>
  </div>
</template>

<style scoped lang="scss">
.user-profile-page {
  min-width: 0;
}

.user-profile-grid {
  display: grid;
  grid-template-columns: minmax(280px, 340px) minmax(0, 1fr);
  gap: 16px;
  margin-top: 16px;
  align-items: start;
}

@media (max-width: 992px) {
  .user-profile-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

.profile-avatar {
  display: flex;
  justify-content: center;
  padding: 4px 0 18px;
}

.profile-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.profile-list__item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 11px 4px;
  font-size: var(--font-size-sm);
  border-bottom: 1px solid var(--color-border);

  &:last-child {
    border-bottom: none;
  }
}

.profile-list__label {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
  color: var(--color-muted);
}

.profile-list__value {
  min-width: 0;
  text-align: right;
  color: var(--color-text);
  word-break: break-word;
}

.profile-tabs {
  margin-top: -6px;
}
</style>
