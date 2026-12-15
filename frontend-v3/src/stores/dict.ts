import { defineStore } from 'pinia'
import type { DictRawData } from '@/types/dict'

interface DictState {
  dict: Map<string, DictRawData[]>
}

export const useDictStore = defineStore('dict', {
  state: (): DictState => ({
    dict: new Map<string, DictRawData[]>(),
  }),
  actions: {
    setDict(payload: { key: string; value: DictRawData[] }): void {
      this.dict.set(payload.key, payload.value)
    },
    removeDict(key: string): void {
      this.dict.delete(key)
    },
    cleanDict(): void {
      this.dict.clear()
    },
    searchDictByKey(key: string | null | undefined): DictRawData[] | null {
      if (key == null) {
        return null
      }
      try {
        return this.dict.get(key) ?? null
      } catch {
        return null
      }
    },
  },
})
