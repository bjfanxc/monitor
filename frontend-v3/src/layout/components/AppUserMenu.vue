<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { House, Lock, LogOut, UserRound } from 'lucide-vue-next'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import { useTagsViewStore } from '@/stores/tagsView'
import { useLockStore } from '@/stores/lock'
import AppDropdown, { type AppDropdownItem } from '@/components/app/AppDropdown.vue'

defineOptions({ name: 'AppUserMenu' })

const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()
const tagsViewStore = useTagsViewStore()
const lockStore = useLockStore()

const loggingOut = ref(false)

const displayName = computed(() => userStore.displayName)

const avatarText = computed(() => displayName.value.slice(0, 1).toUpperCase())

const roleLabel = computed(() => {
  const roles = userStore.roles.filter((role) => role && role !== 'ROLE_DEFAULT')
  return roles.length > 0 ? roles.join(' / ') : '已登录用户'
})

const items = computed<AppDropdownItem[]>(() => [
  {
    key: 'profile',
    label: '个人中心',
    icon: UserRound,
  },
  {
    key: 'lock',
    label: '锁定屏幕',
    icon: Lock,
  },
  {
    key: 'home',
    label: '返回首页',
    description: roleLabel.value,
    icon: House,
  },
  {
    key: 'divider',
    label: '',
    divider: true,
  },
  {
    key: 'logout',
    label: '退出登录',
    icon: LogOut,
    danger: true,
  },
])

async function handleSelect(key: string): Promise<void> {
  if (key === 'profile') {
    if (router.currentRoute.value.path !== '/user/profile') {
      await router.push('/user/profile')
    }
    return
  }
  if (key === 'lock') {
    lockStore.lockScreen(router.currentRoute.value.fullPath)
    await router.push('/lock')
    return
  }
  if (key === 'home') {
    if (router.currentRoute.value.path !== '/dashboard') {
      await router.push('/dashboard')
    }
    return
  }
  if (key === 'logout') {
    await handleLogout()
  }
}

async function handleLogout(): Promise<void> {
  if (loggingOut.value) {
    return
  }
  try {
    await ElMessageBox.confirm('确定要退出当前账号吗？', '退出登录', {
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    return
  }
  loggingOut.value = true
  try {
    await userStore.logout()
  } catch {
    userStore.fedLogOut()
  }
  permissionStore.resetRoutes()
  await tagsViewStore.delAllViews()
  loggingOut.value = false
  await router.replace('/login')
}
</script>

<template>
  <div class="app-user-menu">
    <AppDropdown :items="items" placement="bottom-end" width="208px" @select="handleSelect">
      <template #trigger>
        <button
          type="button"
          class="app-user-menu__trigger"
          :disabled="loggingOut"
          aria-label="用户菜单"
        >
          <span class="app-user-menu__avatar">
            <img
              v-if="userStore.avatar"
              :src="userStore.avatar"
              :alt="displayName"
              class="app-user-menu__avatar-img"
            />
            <span v-else>{{ avatarText }}</span>
          </span>
          <span class="app-user-menu__name ds-truncate">{{ displayName }}</span>
        </button>
      </template>
    </AppDropdown>
  </div>
</template>

<style scoped lang="scss">
.app-user-menu {
  display: inline-flex;
}

.app-user-menu__trigger {
  display: inline-flex;
  gap: 8px;
  align-items: center;
  max-width: 180px;
  height: 32px;
  padding: 0 8px 0 4px;
  color: var(--color-text-secondary);
  cursor: pointer;
  background-color: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition:
    color var(--transition-fast),
    background-color var(--transition-fast),
    border-color var(--transition-fast);
}

.app-user-menu__trigger:hover {
  color: var(--color-text);
  background-color: var(--color-panel-secondary);
  border-color: var(--color-border);
}

.app-user-menu__trigger:focus-visible {
  outline: none;
  box-shadow: var(--shadow-focus);
}

.app-user-menu__trigger:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.app-user-menu__avatar {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  overflow: hidden;
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-semibold);
  color: var(--color-primary);
  background-color: var(--color-primary-soft);
  border: 1px solid var(--color-primary-border);
  border-radius: var(--radius-pill);
}

.app-user-menu__avatar-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.app-user-menu__name {
  font-size: var(--font-size-sm);
}

@media (max-width: 768px) {
  .app-user-menu__trigger {
    padding: 0 2px;
  }

  .app-user-menu__name {
    display: none;
  }
}
</style>
