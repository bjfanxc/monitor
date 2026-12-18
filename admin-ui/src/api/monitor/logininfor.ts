import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface Logininfor {
  infoId?: number
  userName?: string
  ipaddr?: string
  loginLocation?: string
  browser?: string
  os?: string
  status?: string
  msg?: string
  loginTime?: string
  [key: string]: unknown
}

export interface LogininforListResponse extends PageResult<Logininfor> {
  rows?: Logininfor[]
  total?: number
}

// 查询登录日志列表
export function listLogininfor(query: Record<string, unknown>): Promise<LogininforListResponse> {
  return request({
    url: '/monitor/logininfor/list',
    method: 'get',
    params: query,
  })
}

// 删除登录日志
export function delLogininfor(infoId: number | string | Array<number | string>): Promise<ApiResponse> {
  return request({
    url: '/monitor/logininfor/' + infoId,
    method: 'delete',
  })
}

// 解锁用户登录状态
export function unlockLogininfor(userName: string): Promise<ApiResponse> {
  return request({
    url: '/monitor/logininfor/unlock',
    method: 'put',
    data: { userName },
  })
}

// 清空登录日志
export function cleanLogininfor(): Promise<ApiResponse> {
  return request({
    url: '/monitor/logininfor/clean',
    method: 'delete',
  })
}
