import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface Operlog {
  operId?: number
  title?: string
  businessType?: number
  method?: string
  requestMethod?: string
  operatorType?: number
  operName?: string
  deptName?: string
  operUrl?: string
  operIp?: string
  operLocation?: string
  operParam?: string
  jsonResult?: string
  status?: number
  errorMsg?: string
  operTime?: string
  costTime?: number
  [key: string]: unknown
}

export interface OperlogListResponse extends PageResult<Operlog> {
  rows?: Operlog[]
  total?: number
}

// 查询操作日志列表
export function listOperlog(query: Record<string, unknown>): Promise<OperlogListResponse> {
  return request({
    url: '/monitor/operlog/list',
    method: 'get',
    params: query,
  })
}

// 删除操作日志
export function delOperlog(operId: number | string | Array<number | string>): Promise<ApiResponse> {
  return request({
    url: '/monitor/operlog/' + operId,
    method: 'delete',
  })
}

// 清空操作日志
export function cleanOperlog(): Promise<ApiResponse> {
  return request({
    url: '/monitor/operlog/clean',
    method: 'delete',
  })
}
