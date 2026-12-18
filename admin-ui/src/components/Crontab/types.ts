/**
 * Crontab 公共类型（由原 Vue2 组件迁移而来）
 */
export interface CrontabValue {
  second: string
  min: string
  hour: string
  day: string
  month: string
  week: string
  year: string
}

export type CrontabField = keyof CrontabValue

export type CheckNumber = (value: number, minLimit: number, maxLimit: number) => number

/**
 * 子组件通过 defineExpose 暴露的可写状态（与父组件 changeRadio 的赋值字段保持一致）
 */
export interface CrontabUnitExpose {
  radioValue: number
  cycle01: number
  cycle02: number
  average01: number
  average02: number
  checkboxList: Array<string | number>
  workday: number
  weekday: number
}

/**
 * 原组件 checkNumber 的默认实现（与父组件传入的 checkNumber 行为一致）
 */
export const defaultCheckNumber: CheckNumber = (value, minLimit, maxLimit) => {
  let result = Math.floor(value)
  if (result < minLimit) {
    result = minLimit
  } else if (result > maxLimit) {
    result = maxLimit
  }
  return result
}
