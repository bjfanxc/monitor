import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface SysPost {
  postId?: number
  postCode?: string
  postName?: string
  postSort?: number
  status?: string
  remark?: string
  createTime?: string
  updateTime?: string
  [key: string]: unknown
}

// 兼容旧引用：岗位详情响应
export interface PostResponse extends ApiResponse<SysPost> {
  data?: SysPost
}

export interface PostListResponse extends PageResult<SysPost> {
  rows?: SysPost[]
  total?: number
}

// 查询岗位列表
export function listPost(query: Record<string, unknown>): Promise<PostListResponse> {
  return request<PostListResponse>({
    url: '/system/post/list',
    method: 'get',
    params: query,
  })
}

// 查询岗位详细
export function getPost(postId: number | string | Array<number | string>): Promise<PostResponse> {
  return request<PostResponse>({
    url: '/system/post/' + postId,
    method: 'get',
  })
}

// 新增岗位
export function addPost(data: SysPost): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/post',
    method: 'post',
    data,
  })
}

// 修改岗位
export function updatePost(data: SysPost): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/post',
    method: 'put',
    data,
  })
}

// 删除岗位
export function delPost(
  postId: number | string | Array<number | string>
): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/post/' + postId,
    method: 'delete',
  })
}
