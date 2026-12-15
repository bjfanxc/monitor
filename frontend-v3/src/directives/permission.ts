import type { Directive } from 'vue'
import { checkPermi, checkRole } from '@/utils/permission'

function parseValue(value: unknown, message: string): string[] {
  if (!Array.isArray(value) || value.length === 0) {
    throw new Error(message)
  }
  return value.map((item) => String(item))
}

export const hasPermi: Directive<HTMLElement, string[]> = {
  mounted(el, binding) {
    const value = parseValue(binding.value, '请设置操作权限标签值')
    if (!checkPermi(value)) {
      el.parentNode?.removeChild(el)
    }
  },
}

export const hasRole: Directive<HTMLElement, string[]> = {
  mounted(el, binding) {
    const value = parseValue(binding.value, '请设置角色权限标签值')
    if (!checkRole(value)) {
      el.parentNode?.removeChild(el)
    }
  },
}
