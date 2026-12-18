import {
  ElLoading,
  ElMessage,
  ElMessageBox,
  ElNotification,
  type LoadingOptions,
  type ElMessageBoxOptions,
  type NotificationOptions,
} from 'element-plus'

let loadingInstance: ReturnType<typeof ElLoading.service> | null = null

const modal = {
  /** 消息提示 */
  msg(content: string): void {
    ElMessage.info(content)
  },
  /** 错误消息 */
  msgError(content: string): void {
    ElMessage.error(content)
  },
  /** 成功消息 */
  msgSuccess(content: string): void {
    ElMessage.success(content)
  },
  /** 警告消息 */
  msgWarning(content: string): void {
    ElMessage.warning(content)
  },
  /** 弹出提示 */
  alert(content: string, title?: string, options?: ElMessageBoxOptions): Promise<unknown> {
    return ElMessageBox.alert(content, title || '系统提示', {
      confirmButtonText: '确认',
      ...options,
    })
  },
  /** 错误提示 */
  alertError(content: string): Promise<unknown> {
    return ElMessageBox.alert(content, '系统提示', { type: 'error' })
  },
  /** 成功提示 */
  alertSuccess(content: string): Promise<unknown> {
    return ElMessageBox.alert(content, '系统提示', { type: 'success' })
  },
  /** 警告提示 */
  alertWarning(content: string): Promise<unknown> {
    return ElMessageBox.alert(content, '系统提示', { type: 'warning' })
  },
  /** 确认框 */
  confirm(content: string, title?: string, options?: ElMessageBoxOptions): Promise<unknown> {
    return ElMessageBox.confirm(content, title || '系统提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
      ...options,
    })
  },
  /** 输入框 */
  prompt(content: string, title?: string, options?: ElMessageBoxOptions): Promise<unknown> {
    return ElMessageBox.prompt(content, title || '系统提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      ...options,
    })
  },
  /** 系统通知 */
  notify(content: string, type?: string, options?: NotificationOptions): void {
    ElNotification({
      title: '系统提示',
      message: content,
      type: (type || 'info') as NotificationOptions['type'],
      ...options,
    })
  },
  /** 打开遮罩层 */
  loading(content = '正在加载...', options?: LoadingOptions): void {
    loadingInstance = ElLoading.service({
      lock: true,
      text: content,
      background: 'var(--color-overlay, rgba(9, 10, 16, 0.72))',
      ...options,
    })
  },
  /** 关闭遮罩层 */
  closeLoading(): void {
    loadingInstance?.close()
    loadingInstance = null
  },
}

export default modal
