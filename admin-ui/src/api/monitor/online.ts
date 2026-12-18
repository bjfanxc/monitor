import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface OnlineUser {
  tokenId?: string
  userName?: string
  deptName?: string
  ipaddr?: string
  loginLocation?: string
  browser?: string
  os?: string
  loginTime?: string
  [key: string]: unknown
}

export interface OnlineListResponse extends PageResult<OnlineUser> {
  rows?: OnlineUser[]
  total?: number
}

// 查询在线用户列表
export function listOnline(query: Record<string, unknown>): Promise<OnlineListResponse> {
  return request({
    url: '/monitor/online/list',
    method: 'get',
    params: query,
  })
}

// 强退用户
export function forceLogout(tokenId: string): Promise<ApiResponse> {
  return request({
    url: '/monitor/online/' + tokenId,
    method: 'delete',
  })
}
