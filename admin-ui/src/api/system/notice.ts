import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface SysNotice {
  noticeId?: number
  noticeTitle?: string
  noticeType?: string
  noticeContent?: string
  status?: string
  createBy?: string
  createTime?: string
  updateBy?: string
  updateTime?: string
  remark?: string
  [key: string]: unknown
}

export interface NoticeReadUser {
  userId?: number
  userName?: string
  nickName?: string
  deptName?: string
  phonenumber?: string
  readTime?: string
  [key: string]: unknown
}

// 兼容旧引用：公告详情响应
export interface NoticeResponse extends ApiResponse<SysNotice> {
  data?: SysNotice
}

export interface NoticeListResponse extends PageResult<SysNotice> {
  rows?: SysNotice[]
  total?: number
}

export interface NoticeReadUserListResponse extends PageResult<NoticeReadUser> {
  rows?: NoticeReadUser[]
  total?: number
}

// 查询公告列表
export function listNotice(query: Record<string, unknown>): Promise<NoticeListResponse> {
  return request<NoticeListResponse>({
    url: '/system/notice/list',
    method: 'get',
    params: query,
  })
}

// 查询公告详细
export function getNotice(
  noticeId: number | string | Array<number | string>
): Promise<NoticeResponse> {
  return request<NoticeResponse>({
    url: '/system/notice/' + noticeId,
    method: 'get',
  })
}

// 新增公告
export function addNotice(data: SysNotice): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/notice',
    method: 'post',
    data,
  })
}

// 修改公告
export function updateNotice(data: SysNotice): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/notice',
    method: 'put',
    data,
  })
}

// 删除公告
export function delNotice(
  noticeId: number | string | Array<number | string>
): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/notice/' + noticeId,
    method: 'delete',
  })
}

// 首页顶部公告列表（带已读状态）
export function listNoticeTop(): Promise<ApiResponse<SysNotice[]>> {
  return request<ApiResponse<SysNotice[]>>({
    url: '/system/notice/listTop',
    method: 'get',
  })
}

// 标记公告已读
export function markNoticeRead(noticeId: number | string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/notice/markRead',
    method: 'post',
    params: { noticeId },
  })
}

// 批量标记已读
export function markNoticeReadAll(ids: number | string | Array<number | string>): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/notice/markReadAll',
    method: 'post',
    params: { ids },
  })
}

// 查询公告已读用户列表
export function listNoticeReadUsers(
  query: Record<string, unknown>
): Promise<NoticeReadUserListResponse> {
  return request<NoticeReadUserListResponse>({
    url: '/system/notice/readUsers/list',
    method: 'get',
    params: query,
  })
}
