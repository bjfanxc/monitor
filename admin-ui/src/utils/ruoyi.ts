import { isRef, type Ref } from 'vue'
import type { FormInstance } from 'element-plus'
import type { DictOption } from '@/types/dict'

type TimeValue = number | string | Date

/**
 * 日期格式化（与若依 parseTime 行为保持一致）
 */
export function parseTime(time?: TimeValue | null, pattern?: string): string | null {
  if (arguments.length === 0 || !time) {
    return null
  }
  const format = pattern || '{y}-{m}-{d} {h}:{i}:{s}'
  let date: Date
  if (typeof time === 'object') {
    date = time
  } else {
    let value: string | number = time
    if (typeof value === 'string' && /^[0-9]+$/.test(value)) {
      value = parseInt(value)
    } else if (typeof value === 'string') {
      value = value
        .replace(new RegExp(/-/gm), '/')
        .replace('T', ' ')
        .replace(new RegExp(/\.[\d]{3}/gm), '')
    }
    if (typeof value === 'number' && value.toString().length === 10) {
      value = value * 1000
    }
    date = new Date(value)
  }
  const formatObj: Record<string, number> = {
    y: date.getFullYear(),
    m: date.getMonth() + 1,
    d: date.getDate(),
    h: date.getHours(),
    i: date.getMinutes(),
    s: date.getSeconds(),
    a: date.getDay(),
  }
  return format.replace(/{(y|m|d|h|i|s|a)+}/g, (result, key: string) => {
    if (key === 'a') {
      return ['日', '一', '二', '三', '四', '五', '六'][formatObj.a]
    }
    const rawValue: number | string = formatObj[key]
    if (result.length > 0 && rawValue < 10) {
      return '0' + rawValue
    }
    return String(rawValue || 0)
  })
}

/**
 * 表单重置（Vue3 中不再通过 this.$refs 获取表单，直接传入表单实例或 ref）
 */
export function resetForm(
  formRef: FormInstance | Ref<FormInstance | undefined> | undefined | null
): void {
  const form = isRef(formRef) ? formRef.value : formRef
  if (form) {
    form.resetFields()
  }
}

export interface DateRangeParams {
  params?: Record<string, unknown>
  [key: string]: unknown
}

/**
 * 添加日期范围
 */
export function addDateRange<T extends DateRangeParams>(
  params: T,
  dateRange?: string[],
  propName?: string
): T {
  const search = params
  search.params =
    typeof search.params === 'object' && search.params !== null && !Array.isArray(search.params)
      ? search.params
      : {}
  const range = Array.isArray(dateRange) ? dateRange : []
  if (typeof propName === 'undefined') {
    search.params['beginTime'] = range[0]
    search.params['endTime'] = range[1]
  } else {
    search.params[`begin${propName}`] = range[0]
    search.params[`end${propName}`] = range[1]
  }
  return search
}

/**
 * 回显数据字典（单值）
 */
export function selectDictLabel(datas: DictOption[], value: unknown): string {
  if (value === undefined) {
    return ''
  }
  const actions: string[] = []
  Object.keys(datas).some((key) => {
    const item = datas[Number(key)]
    if (item && item.value === '' + value) {
      actions.push(item.label)
      return true
    }
    return false
  })
  if (actions.length === 0) {
    actions.push(String(value))
  }
  return actions.join('')
}

/**
 * 回显数据字典（字符串、数组）
 */
export function selectDictLabels(
  datas: DictOption[],
  value?: string | string[],
  separator?: string
): string {
  if (value === undefined || value.length === 0) {
    return ''
  }
  const source = Array.isArray(value) ? value.join(',') : value
  const actions: string[] = []
  const currentSeparator = separator === undefined ? ',' : separator
  const temp = source.split(currentSeparator)
  temp.forEach((val) => {
    let match = false
    datas.some((item) => {
      if (item.value === '' + val) {
        actions.push(item.label + currentSeparator)
        match = true
        return true
      }
      return false
    })
    if (!match) {
      actions.push(val + currentSeparator)
    }
  })
  const result = actions.join('')
  return result.substring(0, result.length - 1)
}

/**
 * 字符串格式化（%s）
 */
export function sprintf(str: string, ...args: unknown[]): string {
  let flag = true
  let i = 0
  const result = str.replace(/%s/g, () => {
    const arg = args[i++]
    if (typeof arg === 'undefined') {
      flag = false
      return ''
    }
    return String(arg)
  })
  return flag ? result : ''
}

/**
 * 转换字符串，undefined、null 等转化为 ""
 */
export function parseStrEmpty(str: unknown): string {
  if (!str || str === 'undefined' || str === 'null') {
    return ''
  }
  return String(str)
}

type PlainObject = Record<string, unknown>

/**
 * 数据合并
 */
export function mergeRecursive<T extends PlainObject>(source: T, target: PlainObject): T {
  for (const p in target) {
    const targetValue = target[p]
    const sourceValue = (source as PlainObject)[p]
    try {
      if (
        targetValue !== null &&
        typeof targetValue === 'object' &&
        targetValue.constructor === Object
      ) {
        ;(source as PlainObject)[p] = mergeRecursive(
          (sourceValue as PlainObject) || {},
          targetValue as PlainObject
        )
      } else {
        ;(source as PlainObject)[p] = targetValue
      }
    } catch {
      ;(source as PlainObject)[p] = targetValue
    }
  }
  return source
}

export type TreeRecord = Record<string, unknown> & { children?: TreeRecord[] }

/**
 * 构造树型结构数据
 */
export function handleTree<T extends PlainObject>(
  data: T[],
  id?: string,
  parentId?: string,
  children?: string
): T[] {
  const config = {
    id: id || 'id',
    parentId: parentId || 'parentId',
    childrenList: children || 'children',
  }
  const childrenListMap: Record<string, T> = {}
  const tree: T[] = []
  for (const d of data) {
    const itemId = String(d[config.id])
    childrenListMap[itemId] = d
    if (!d[config.childrenList]) {
      ;(d as PlainObject)[config.childrenList] = []
    }
  }
  for (const d of data) {
    const parent = childrenListMap[String(d[config.parentId])]
    if (!parent) {
      tree.push(d)
    } else {
      ;(parent[config.childrenList] as T[]).push(d)
    }
  }
  return tree
}

/**
 * 参数处理（保持与若依 tansParams 一致的编码行为）
 */
export function tansParams(params: PlainObject): string {
  let result = ''
  for (const propName of Object.keys(params)) {
    const value = params[propName]
    const part = encodeURIComponent(propName) + '='
    if (value !== null && value !== '' && typeof value !== 'undefined') {
      if (typeof value === 'object') {
        for (const key of Object.keys(value as PlainObject)) {
          const subValue = (value as PlainObject)[key]
          if (subValue !== null && subValue !== '' && typeof subValue !== 'undefined') {
            const nestedName = propName + '[' + key + ']'
            const subPart = encodeURIComponent(nestedName) + '='
            result += subPart + encodeURIComponent(String(subValue)) + '&'
          }
        }
      } else {
        result += part + encodeURIComponent(String(value)) + '&'
      }
    }
  }
  return result
}

/**
 * 返回项目路径
 */
export function getNormalPath(p: string): string {
  if (p.length === 0 || !p || p === 'undefined') {
    return p
  }
  const res = p.replace('//', '/')
  if (res[res.length - 1] === '/') {
    return res.slice(0, res.length - 1)
  }
  return res
}

/**
 * 验证是否为 blob 格式
 */
export function blobValidate(data: Blob): boolean {
  return data.type !== 'application/json'
}
