import { reactive, ref, type Ref } from 'vue'
import type { TagProps } from 'element-plus'
import { getDicts } from '@/api/system/dict/data'
import { pinia } from '@/stores'
import { useDictStore } from '@/stores/dict'
import type { DictRawData } from '@/types/dict'

export interface DictItem {
  label: string
  value: string
  elTagType: TagProps['type'] | ''
  elTagClass: string
  raw: DictRawData
}

export type DictResult<T extends string> = Record<T, Ref<DictItem[]>> & {
  loading: Ref<boolean>
  reload: (type?: T) => Promise<void>
}

function toTagType(listClass: string | undefined): TagProps['type'] | '' {
  if (!listClass || listClass === 'default') {
    return ''
  }
  const allowed: Array<NonNullable<TagProps['type']>> = [
    'primary',
    'success',
    'info',
    'warning',
    'danger',
  ]
  return (allowed as string[]).includes(listClass)
    ? (listClass as NonNullable<TagProps['type']>)
    : ''
}

function toDictItem(raw: DictRawData): DictItem {
  return {
    label: raw.dictLabel ?? '',
    value: raw.dictValue ?? '',
    elTagType: toTagType(raw.listClass),
    elTagClass: raw.cssClass ?? '',
    raw,
  }
}

export function mapDictData(data: DictRawData[]): DictItem[] {
  return data.map(toDictItem)
}

/**
 * 字典组合式函数（替代原项目 DictData 全局混入 / this.dict）
 * 用法：const { sys_normal_disable } = await useDict('sys_normal_disable')
 */
export async function useDict<T extends string>(...types: T[]): Promise<DictResult<T>> {
  const dictStore = useDictStore(pinia)
  const loading = ref(false)
  const dict = reactive({}) as Record<T, Ref<DictItem[]>>
  types.forEach((type) => {
    dict[type] = ref<DictItem[]>([])
  })

  async function load(type: T): Promise<void> {
    const cached = dictStore.searchDictByKey(type)
    if (cached) {
      dict[type].value = mapDictData(cached)
      return
    }
    const res = await getDicts(type)
    const data = res.data ?? []
    dictStore.setDict({ key: type, value: data })
    dict[type].value = mapDictData(data)
  }

  async function reload(type?: T): Promise<void> {
    loading.value = true
    try {
      const targetTypes = type ? [type] : types
      await Promise.all(
        targetTypes.map(async (item) => {
          if (type) {
            dictStore.removeDict(item)
          }
          await load(item)
        })
      )
    } finally {
      loading.value = false
    }
  }

  loading.value = true
  try {
    await Promise.all(types.map((type) => load(type)))
  } finally {
    loading.value = false
  }

  return {
    ...dict,
    loading,
    reload,
  } as DictResult<T>
}
