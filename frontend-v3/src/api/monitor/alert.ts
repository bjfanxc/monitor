import request from '@/utils/request'
import type { PageResult } from '@/types/api'

export interface AlertRecord {
  id?: number
  productName?: string
  appLink?: string
  storePlatform?: string
  channelType?: string
  alertType?: string
  alertMessage?: string
  alertTime?: string
  createTime?: string
  [key: string]: unknown
}

export interface AlertQuery extends Record<string, unknown> {
  pageNum?: number
  pageSize?: number
  keyword?: string
  channelType?: string
  alertType?: string
}

export function listAlert(query: AlertQuery): Promise<PageResult<AlertRecord>> {
  return request<PageResult<AlertRecord>>({
    url: '/monitor/alert/list',
    method: 'get',
    params: query,
  })
}
