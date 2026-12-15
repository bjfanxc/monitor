import { pinia } from '@/stores'
import { useUserStore } from '@/stores/user'

const ALL_PERMISSION = '*:*:*'
const SUPER_ADMIN = 'admin'

/**
 * 判断是否具备权限标识
 */
export function checkPermi(value: string[]): boolean {
  if (!Array.isArray(value) || value.length === 0) {
    return false
  }
  const userStore = useUserStore(pinia)
  const permissions = userStore.permissions
  if (!permissions || permissions.length === 0) {
    return false
  }
  return permissions.some(
    (permission) => permission === ALL_PERMISSION || value.includes(permission)
  )
}

/**
 * 判断是否具备角色
 */
export function checkRole(value: string[]): boolean {
  if (!Array.isArray(value) || value.length === 0) {
    return false
  }
  const userStore = useUserStore(pinia)
  const roles = userStore.roles
  if (!roles || roles.length === 0) {
    return false
  }
  return roles.some((role) => role === SUPER_ADMIN || value.includes(role))
}

export function hasPermi(value: string[]): boolean {
  return checkPermi(value)
}

export function hasPermiOr(value: string[]): boolean {
  return checkPermi(value)
}

export function hasPermiAnd(value: string[]): boolean {
  if (!Array.isArray(value) || value.length === 0) {
    return false
  }
  const userStore = useUserStore(pinia)
  const permissions = userStore.permissions
  if (!permissions || permissions.length === 0) {
    return false
  }
  if (permissions.includes(ALL_PERMISSION)) {
    return true
  }
  return value.every((item) => permissions.includes(item))
}

export function hasRole(value: string[]): boolean {
  return checkRole(value)
}

export function hasRoleOr(value: string[]): boolean {
  return checkRole(value)
}

export function hasRoleAnd(value: string[]): boolean {
  if (!Array.isArray(value) || value.length === 0) {
    return false
  }
  const userStore = useUserStore(pinia)
  const roles = userStore.roles
  if (!roles || roles.length === 0) {
    return false
  }
  if (roles.includes(SUPER_ADMIN)) {
    return true
  }
  return value.every((item) => roles.includes(item))
}

const auth = {
  hasPermi,
  hasPermiOr,
  hasPermiAnd,
  hasRole,
  hasRoleOr,
  hasRoleAnd,
}

export default auth
