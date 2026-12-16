import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface AlertChannel {
  id?: number
  accessMode?: string
  name?: string
  chatId?: string
  botToken?: string
  createBy?: string
  enabled?: number
  remark?: string
  createTime?: string
  updateTime?: string
  [key: string]: unknown
}

export interface AlertChannelQuery extends Record<string, unknown> {
  pageNum?: number
  pageSize?: number
  name?: string
  enabled?: number
}

export interface AlertBindingInfo {
  botLink?: string
  botUsername?: string
  bindKeyword?: string
  tokenConfigured?: boolean
  [key: string]: unknown
}

export interface DiscoveredTelegramChat {
  chatId?: string
  name?: string
  [key: string]: unknown
}

export interface TelegramChatDiscoverPayload {
  botToken: string
  [key: string]: unknown
}

export function listAlertChannel(query: AlertChannelQuery): Promise<PageResult<AlertChannel>> {
  return request<PageResult<AlertChannel>>({
    url: '/monitor/alert/channel/telegram/list',
    method: 'get',
    params: query,
  })
}

export function getAlertBindingInfo(): Promise<ApiResponse<AlertBindingInfo>> {
  return request<ApiResponse<AlertBindingInfo>>({
    url: '/monitor/alert/channel/telegram/bindingInfo',
    method: 'get',
  })
}

export function discoverTelegramChats(
  data: TelegramChatDiscoverPayload
): Promise<ApiResponse<DiscoveredTelegramChat[]>> {
  return request<ApiResponse<DiscoveredTelegramChat[]>>({
    url: '/monitor/alert/channel/telegram/discoverChats',
    method: 'post',
    headers: {
      repeatSubmit: false,
      interval: 300,
    },
    data,
  })
}

export function addAlertChannel(data: AlertChannel): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/alert/channel/telegram',
    method: 'post',
    data,
  })
}

export function updateAlertChannel(data: AlertChannel): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/alert/channel/telegram',
    method: 'put',
    data,
  })
}

export function delAlertChannel(id: number | string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/alert/channel/telegram/' + id,
    method: 'delete',
  })
}
