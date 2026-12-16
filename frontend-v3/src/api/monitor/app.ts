import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface MonitorApp {
  id?: number
  productName?: string
  appLink?: string
  storePlatform?: string
  alertChannelNames?: string
  alertChannelIds?: Array<number | string>
  status?: number | string
  lastScanTime?: string
  remark?: string
  createTime?: string
  [key: string]: unknown
}

export interface MonitorAppQuery extends Record<string, unknown> {
  pageNum?: number
  pageSize?: number
  keyword?: string
  storePlatform?: string
  status?: number
}

export interface AppOverview {
  totalApps?: number
  onlineApps?: number
  offlineApps?: number
  [key: string]: unknown
}

export interface AppChannelOption {
  label?: string
  value?: number | string
  [key: string]: unknown
}

export interface AppFormOptions {
  alertChannels?: AppChannelOption[]
  [key: string]: unknown
}

export interface AssignChannelsPayload {
  appIds: number[]
  channelIds: number[]
  [key: string]: unknown
}

export function getAppOverview(): Promise<ApiResponse<AppOverview>> {
  return request<ApiResponse<AppOverview>>({
    url: '/monitor/app/overview',
    method: 'get',
  })
}

export function listApp(query: MonitorAppQuery): Promise<PageResult<MonitorApp>> {
  return request<PageResult<MonitorApp>>({
    url: '/monitor/app/list',
    method: 'get',
    params: query,
  })
}

export function getAppFormOptions(): Promise<ApiResponse<AppFormOptions>> {
  return request<ApiResponse<AppFormOptions>>({
    url: '/monitor/app/options',
    method: 'get',
  })
}

export function addApp(data: MonitorApp): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/app',
    method: 'post',
    data,
  })
}

export function updateApp(data: MonitorApp): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/app',
    method: 'put',
    data,
  })
}

export function assignAppAlertChannels(data: AssignChannelsPayload): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/app/assignChannels',
    method: 'put',
    data,
  })
}

export function changeAppStatus(data: { id: number; status: number }): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/app/status',
    method: 'put',
    data,
  })
}

export function delApp(id: number): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/app/' + id,
    method: 'delete',
  })
}
