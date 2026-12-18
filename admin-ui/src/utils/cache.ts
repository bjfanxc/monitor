interface CacheStorageLike {
  set(key: string, value: string): void
  get(key: string): string | null
  setJSON<T>(key: string, value: T): void
  getJSON<T>(key: string): T | null
  remove(key: string): void
}

function createCache(getStorage: () => Storage | undefined): CacheStorageLike {
  return {
    set(key, value) {
      const storage = getStorage()
      if (!storage || key == null || value == null) {
        return
      }
      storage.setItem(key, value)
    },
    get(key) {
      const storage = getStorage()
      if (!storage || key == null) {
        return null
      }
      return storage.getItem(key)
    },
    setJSON<T>(key: string, value: T) {
      if (value != null) {
        this.set(key, JSON.stringify(value))
      }
    },
    getJSON<T>(key: string): T | null {
      const value = this.get(key)
      if (value != null) {
        try {
          return JSON.parse(value) as T
        } catch {
          return null
        }
      }
      return null
    },
    remove(key) {
      const storage = getStorage()
      if (storage) {
        storage.removeItem(key)
      }
    },
  }
}

const cache = {
  session: createCache(() => (typeof sessionStorage === 'undefined' ? undefined : sessionStorage)),
  local: createCache(() => (typeof localStorage === 'undefined' ? undefined : localStorage)),
}

export default cache
