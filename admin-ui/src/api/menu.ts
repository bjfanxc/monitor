import request from '@/utils/request'
import type { ApiResponse } from '@/types/api'

export interface RouterMenuMeta {
  title?: string
  icon?: string
  noCache?: boolean
  link?: string
  breadcrumb?: boolean
  activeMenu?: string
  affix?: boolean
}

export interface RouterMenu {
  name?: string
  path?: string
  hidden?: boolean
  redirect?: string
  component?: string
  alwaysShow?: boolean
  query?: string
  meta?: RouterMenuMeta
  children?: RouterMenu[]
  permissions?: string[]
  roles?: string[]
}

export interface RoutersResponse extends ApiResponse {
  data?: RouterMenu[]
}

export function getRouters(): Promise<RoutersResponse> {
  return request<RoutersResponse>({
    url: '/getRouters',
    method: 'get',
  })
}
