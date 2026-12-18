import { onBeforeUnmount, onMounted, ref, type Ref } from 'vue'

export interface UseFullscreenReturn {
  isFullscreen: Ref<boolean>
  isEnabled: boolean
  toggle: () => Promise<void>
  enter: () => Promise<void>
  exit: () => Promise<void>
  onChange: (callback: (fullscreen: boolean) => void) => void
}

function getFullscreenElement(): Element | null {
  const doc = document as Document & {
    webkitFullscreenElement?: Element
    mozFullScreenElement?: Element
    msFullscreenElement?: Element
  }
  return (
    doc.fullscreenElement ||
    doc.webkitFullscreenElement ||
    doc.mozFullScreenElement ||
    doc.msFullscreenElement ||
    null
  )
}

function getFullscreenElementFor(target: HTMLElement): HTMLElement & {
  webkitRequestFullscreen?: () => Promise<void> | void
  msRequestFullscreen?: () => Promise<void> | void
} {
  const el = target as HTMLElement & {
    webkitRequestFullscreen?: () => Promise<void> | void
    msRequestFullscreen?: () => Promise<void> | void
    requestFullscreen?: () => Promise<void>
  }
  return el
}

export function requestFullscreen(target: HTMLElement = document.documentElement): void {
  const el = getFullscreenElementFor(target)
  if (el.requestFullscreen) {
    void el.requestFullscreen()
  } else if (el.webkitRequestFullscreen) {
    el.webkitRequestFullscreen()
  } else if (el.msRequestFullscreen) {
    el.msRequestFullscreen()
  }
}

export function exitFullscreen(): void {
  const doc = document as Document & {
    webkitExitFullscreen?: () => Promise<void> | void
    msExitFullscreen?: () => Promise<void> | void
  }
  if (document.exitFullscreen) {
    void document.exitFullscreen()
  } else if (doc.webkitExitFullscreen) {
    doc.webkitExitFullscreen()
  } else if (doc.msExitFullscreen) {
    doc.msExitFullscreen()
  }
}

export function isFullscreenEnabled(): boolean {
  const doc = document as Document & {
    webkitFullscreenEnabled?: boolean
    msFullscreenEnabled?: boolean
  }
  return Boolean(document.fullscreenEnabled || doc.webkitFullscreenEnabled || doc.msFullscreenEnabled)
}

/**
 * 全屏功能（替代原项目 Screenfull 组件对 screenfull 依赖的封装）
 */
export function useFullscreen(options?: { onChange?: (fullscreen: boolean) => void }): UseFullscreenReturn {
  const isFullscreen = ref(Boolean(getFullscreenElement()))
  const isEnabled = isFullscreenEnabled()

  function sync(): void {
    const fullscreen = Boolean(getFullscreenElement())
    isFullscreen.value = fullscreen
    options?.onChange?.(fullscreen)
  }

  function onFullscreenChange(): void {
    sync()
  }

  async function enter(): Promise<void> {
    if (isFullscreen.value) {
      return
    }
    const el = getFullscreenElementFor(document.documentElement)
    try {
      if (el.requestFullscreen) {
        await el.requestFullscreen()
      } else if (el.webkitRequestFullscreen) {
        el.webkitRequestFullscreen()
      } else if (el.msRequestFullscreen) {
        el.msRequestFullscreen()
      }
    } finally {
      sync()
    }
  }

  async function exit(): Promise<void> {
    if (!isFullscreen.value) {
      return
    }
    try {
      if (document.exitFullscreen) {
        await document.exitFullscreen()
      } else {
        exitFullscreen()
      }
    } finally {
      sync()
    }
  }

  async function toggle(): Promise<void> {
    if (isFullscreen.value) {
      await exit()
    } else {
      await enter()
    }
  }

  function onChange(callback: (fullscreen: boolean) => void): void {
    options = { ...options, onChange: callback }
  }

  onMounted(() => {
    document.addEventListener('fullscreenchange', onFullscreenChange)
    document.addEventListener('webkitfullscreenchange', onFullscreenChange)
    sync()
  })

  onBeforeUnmount(() => {
    document.removeEventListener('fullscreenchange', onFullscreenChange)
    document.removeEventListener('webkitfullscreenchange', onFullscreenChange)
  })

  return { isFullscreen, isEnabled, toggle, enter, exit, onChange }
}
