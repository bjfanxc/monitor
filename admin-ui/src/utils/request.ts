import axios, {
  type AxiosError,
  type AxiosInstance,
  type AxiosRequestConfig,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'
import { ElLoading, ElMessage, ElMessageBox, ElNotification } from 'element-plus'
import { getToken } from '@/utils/auth'
import errorCode from '@/utils/errorCode'
import cache from '@/utils/cache'
import { blobValidate, tansParams } from '@/utils/ruoyi'

// 是否显示重新登录
export const isRelogin = { show: false }

interface CustomRequestHeaders {
  isToken?: boolean | string
  repeatSubmit?: boolean | string
  interval?: number
}

type ConfigWithCustomHeaders = InternalAxiosRequestConfig &
  AxiosRequestConfig & {
    headers: InternalAxiosRequestConfig['headers'] & CustomRequestHeaders
  }

interface RepeatSubmitRecord {
  url?: string
  data?: string
  time: number
}

axios.defaults.headers['Content-Type'] = 'application/json;charset=utf-8'

const service: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_APP_BASE_API,
  timeout: 10000,
})

// request 拦截器
service.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const reqConfig = config as ConfigWithCustomHeaders
    const headers = reqConfig.headers || {}
    // 是否需要设置 token
    const isToken = headers.isToken === false || headers.isToken === 'false'
    // 是否需要防止数据重复提交
    const isRepeatSubmit = headers.repeatSubmit === false || headers.repeatSubmit === 'false'
    // 间隔时间(ms)，小于此时间视为重复提交
    const interval = headers.interval || 1000
    if (getToken() && !isToken) {
      headers['Authorization'] = 'Bearer ' + getToken()
    }
    // get 请求映射 params 参数（保持原项目行为）
    if (config.method === 'get' && config.params) {
      let url = config.url + '?' + tansParams(config.params as Record<string, unknown>)
      url = url.slice(0, -1)
      config.params = {}
      config.url = url
    }
    if (!isRepeatSubmit && (config.method === 'post' || config.method === 'put')) {
      const requestObj: RepeatSubmitRecord = {
        url: config.url,
        data: typeof config.data === 'object' ? JSON.stringify(config.data) : config.data,
        time: new Date().getTime(),
      }
      const requestSize = Object.keys(JSON.stringify(requestObj)).length
      const limitSize = 5 * 1024 * 1024
      if (requestSize >= limitSize) {
        console.warn(
          `[${config.url}]: ` + '请求数据大小超出允许的5M限制，无法进行防重复提交验证。'
        )
        return config
      }
      const sessionObj = cache.session.getJSON<RepeatSubmitRecord>('sessionObj')
      if (sessionObj === undefined || sessionObj === null) {
        cache.session.setJSON('sessionObj', requestObj)
      } else {
        const s_url = sessionObj.url
        const s_data = sessionObj.data
        const s_time = sessionObj.time
        if (
          s_data === requestObj.data &&
          requestObj.time - s_time < interval &&
          s_url === requestObj.url
        ) {
          const message = '数据正在处理，请勿重复提交'
          console.warn(`[${s_url}]: ` + message)
          return Promise.reject(new Error(message))
        } else {
          cache.session.setJSON('sessionObj', requestObj)
        }
      }
    }
    return config
  },
  (error) => {
    console.log(error)
    return Promise.reject(error)
  }
)

async function handleRelogin(): Promise<void> {
  if (isRelogin.show) {
    return
  }
  isRelogin.show = true
  try {
    await ElMessageBox.confirm(
      '登录状态已过期，您可以继续留在该页面，或者重新登录',
      '系统提示',
      {
        confirmButtonText: '重新登录',
        cancelButtonText: '取消',
        type: 'warning',
      }
    )
    isRelogin.show = false
    const { pinia } = await import('@/stores')
    const { useUserStore } = await import('@/stores/user')
    const userStore = useUserStore(pinia)
    try {
      await userStore.logout()
    } catch {
      userStore.fedLogOut()
    }
    window.location.href = '/index'
  } catch {
    isRelogin.show = false
  }
}

// 响应拦截器
service.interceptors.response.use(
  (res: AxiosResponse) => {
    // 未设置状态码则默认成功状态
    const code = res.data?.code || 200
    // 获取错误信息
    const msg = errorCode[code] || res.data?.msg || errorCode['default']
    // 二进制数据则直接返回
    if (res.config.responseType === 'blob' || res.config.responseType === 'arraybuffer') {
      return res.data
    }
    if (code === 401) {
      void handleRelogin()
      return Promise.reject('无效的会话，或者会话已过期，请重新登录。')
    } else if (code === 500) {
      ElMessage({ message: msg, type: 'error' })
      return Promise.reject(new Error(msg))
    } else if (code === 601) {
      ElMessage({ message: msg, type: 'warning' })
      return Promise.reject('error')
    } else if (code !== 200) {
      ElNotification.error({ title: msg })
      return Promise.reject('error')
    } else {
      return res.data
    }
  },
  (error: AxiosError) => {
    let message = error.message || ''
    if (message == 'Network Error') {
      message = '后端接口连接异常'
    } else if (message.includes('timeout')) {
      message = '系统接口请求超时'
    } else if (message.includes('Request failed with status code')) {
      message = '系统接口' + message.slice(-3) + '异常'
    }
    ElMessage({ message: message, type: 'error', duration: 5 * 1000 })
    return Promise.reject(error)
  }
)

/**
 * 统一请求入口（与若依原项目一致，返回服务端响应体 data）
 */
export async function request<T = unknown>(config: AxiosRequestConfig): Promise<T> {
  return (await service.request(config)) as T
}

function saveAs(blob: Blob, filename: string): void {
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  window.URL.revokeObjectURL(url)
}

// 通用下载方法
export function download(
  url: string,
  params: Record<string, unknown>,
  filename: string,
  config?: AxiosRequestConfig
): Promise<void> {
  const downloadLoadingInstance = ElLoading.service({
    text: '正在下载数据，请稍候',
    spinner: 'el-icon-loading',
    background: 'rgba(0, 0, 0, 0.7)',
  })
  return service
    .post(url, params, {
      transformRequest: [() => tansParams(params)],
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      responseType: 'blob',
      ...config,
    })
    .then(async (response) => {
      const data = response as unknown as Blob
      const isBlob = blobValidate(data)
      if (isBlob) {
        const blob = new Blob([data])
        saveAs(blob, filename)
      } else {
        const resText = await data.text()
        const rspObj = JSON.parse(resText) as { code?: number; msg?: string }
        const errMsg = errorCode[rspObj.code ?? ''] || rspObj.msg || errorCode['default']
        ElMessage.error(errMsg)
      }
      downloadLoadingInstance.close()
    })
    .catch((r: unknown) => {
      console.error(r)
      ElMessage.error('下载文件出现错误，请联系管理员！')
      downloadLoadingInstance.close()
    })
}

export default request
