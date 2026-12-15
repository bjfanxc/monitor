import axios, { type AxiosResponse } from 'axios'
import { ElLoading, ElMessage } from 'element-plus'
import { getToken } from '@/utils/auth'
import errorCode from '@/utils/errorCode'
import { blobValidate } from '@/utils/ruoyi'

const baseURL = import.meta.env.VITE_APP_BASE_API
let downloadLoadingInstance: ReturnType<typeof ElLoading.service> | undefined

function saveAs(text: Blob, name: string): void {
  const url = window.URL.createObjectURL(text)
  const link = document.createElement('a')
  link.href = url
  link.download = name
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  window.URL.revokeObjectURL(url)
}

async function printErrMsg(data: Blob): Promise<void> {
  const resText = await data.text()
  const rspObj = JSON.parse(resText) as { code?: number; msg?: string }
  const errMsg = errorCode[rspObj.code ?? ''] || rspObj.msg || errorCode['default']
  ElMessage.error(errMsg)
}

function authHeaders(): Record<string, string> {
  return {
    Authorization: 'Bearer ' + getToken(),
  }
}

function getDownloadFileName(res: AxiosResponse, fallback: string): string {
  const header = res.headers?.['download-filename']
  if (typeof header === 'string' && header) {
    return decodeURIComponent(header)
  }
  return fallback
}

export default {
  // 根据文件名下载文件
  name(name: string, isDelete = true): Promise<void> {
    const url =
      baseURL + '/common/download?fileName=' + encodeURIComponent(name) + '&delete=' + isDelete
    return axios({
      method: 'get',
      url,
      responseType: 'blob',
      headers: authHeaders(),
    }).then(async (res) => {
      const data = res.data as Blob
      if (blobValidate(data)) {
        const blob = new Blob([data])
        saveAs(blob, getDownloadFileName(res, name))
      } else {
        await printErrMsg(data)
      }
    })
  },
  // 根据资源路径下载文件
  resource(resource: string): Promise<void> {
    const url = baseURL + '/common/download/resource?resource=' + encodeURIComponent(resource)
    return axios({
      method: 'get',
      url,
      responseType: 'blob',
      headers: authHeaders(),
    }).then(async (res) => {
      const data = res.data as Blob
      if (blobValidate(data)) {
        const blob = new Blob([data])
        saveAs(blob, getDownloadFileName(res, resource))
      } else {
        await printErrMsg(data)
      }
    })
  },
  // 下载 zip 相关数据
  zip(url: string, name: string): Promise<void> {
    const fullUrl = baseURL + url
    downloadLoadingInstance = ElLoading.service({
      text: '正在下载数据，请稍候',
      background: 'rgba(0, 0, 0, 0.7)',
    })
    return axios({
      method: 'get',
      url: fullUrl,
      responseType: 'blob',
      headers: authHeaders(),
    })
      .then(async (res) => {
        const data = res.data as Blob
        if (blobValidate(data)) {
          const blob = new Blob([data], { type: 'application/zip' })
          saveAs(blob, name)
        } else {
          await printErrMsg(data)
        }
      })
      .catch((r: unknown) => {
        console.error(r)
        ElMessage.error('下载文件出现错误，请联系管理员！')
      })
      .finally(() => {
        downloadLoadingInstance?.close()
        downloadLoadingInstance = undefined
      })
  },
  saveAs,
  printErrMsg,
}
