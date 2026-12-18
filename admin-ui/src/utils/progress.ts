interface ProgressOptions {
  showSpinner?: boolean
}

let bar: HTMLDivElement | null = null
let timer: number | null = null

function createBar(): HTMLDivElement {
  const el = document.createElement('div')
  el.style.position = 'fixed'
  el.style.top = '0'
  el.style.left = '0'
  el.style.width = '0'
  el.style.height = '2px'
  el.style.background = 'var(--color-primary, #8b5cf6)'
  el.style.zIndex = '99999'
  el.style.transition = 'width 0.2s ease, opacity 0.2s ease'
  el.style.pointerEvents = 'none'
  document.body.appendChild(el)
  return el
}

/**
 * 轻量顶部进度条（替代原项目 NProgress，保持 start/done/configure 调用方式）
 */
const progress = {
  configure(options: ProgressOptions): void {
    // 忽略额外配置，保留调用兼容
    void options
  },
  start(): void {
    if (timer !== null) {
      window.clearTimeout(timer)
      timer = null
    }
    if (!bar) {
      bar = createBar()
    }
    bar.style.opacity = '1'
    bar.style.width = '30%'
    window.setTimeout(() => {
      if (bar) {
        bar.style.width = '70%'
      }
    }, 100)
  },
  done(): void {
    if (!bar) {
      return
    }
    const target = bar
    target.style.width = '100%'
    timer = window.setTimeout(() => {
      target.style.opacity = '0'
      window.setTimeout(() => {
        target.remove()
        if (bar === target) {
          bar = null
        }
      }, 250)
    }, 150)
  },
}

export default progress
