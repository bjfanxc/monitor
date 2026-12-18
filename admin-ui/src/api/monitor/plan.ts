import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface MonitorPlan {
  id?: number
  planCode?: string
  planName?: string
  maxAlertChannels?: number
  maxApps?: number
  scanIntervalMinutes?: number
  sortOrder?: number
  isDefault?: number
  status?: string
  remark?: string
  createTime?: string
  [key: string]: unknown
}

export interface MonitorPlanQuery extends Record<string, unknown> {
  pageNum?: number
  pageSize?: number
  planCode?: string
  planName?: string
  status?: string
}

export function listPlan(query: MonitorPlanQuery): Promise<PageResult<MonitorPlan>> {
  return request<PageResult<MonitorPlan>>({
    url: '/monitor/plan/list',
    method: 'get',
    params: query,
  })
}

export function getPlan(id: number | string): Promise<ApiResponse<MonitorPlan>> {
  return request<ApiResponse<MonitorPlan>>({
    url: '/monitor/plan/' + id,
    method: 'get',
  })
}

export function addPlan(data: MonitorPlan): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/plan',
    method: 'post',
    data,
  })
}

export function updatePlan(data: MonitorPlan): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/plan',
    method: 'put',
    data,
  })
}

export function delPlan(id: number | number[] | string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/plan/' + id,
    method: 'delete',
  })
}

export function getCurrentQuota(): Promise<ApiResponse<Record<string, unknown>>> {
  return request<ApiResponse<Record<string, unknown>>>({
    url: '/monitor/plan/currentQuota',
    method: 'get',
  })
}
