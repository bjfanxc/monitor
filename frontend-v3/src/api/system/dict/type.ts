import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface SysDictType {
  dictId?: number
  dictName?: string
  dictType?: string
  status?: string
  remark?: string
  createTime?: string
  updateTime?: string
  [key: string]: unknown
}

export interface DictTypeResponse extends ApiResponse<SysDictType> {
  data?: SysDictType
}

export interface DictTypeListResponse extends PageResult<SysDictType> {
  rows?: SysDictType[]
  total?: number
}

// 查询字典类型列表
export function listType(query: Record<string, unknown>): Promise<DictTypeListResponse> {
  return request<DictTypeListResponse>({
    url: '/system/dict/type/list',
    method: 'get',
    params: query,
  })
}

// 查询字典类型详细
export function getType(dictId: number | string | Array<number | string>): Promise<DictTypeResponse> {
  return request<DictTypeResponse>({
    url: '/system/dict/type/' + dictId,
    method: 'get',
  })
}

// 新增字典类型
export function addType(data: SysDictType): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dict/type',
    method: 'post',
    data,
  })
}

// 修改字典类型
export function updateType(data: SysDictType): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dict/type',
    method: 'put',
    data,
  })
}

// 删除字典类型
export function delType(dictId: number | string | Array<number | string>): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dict/type/' + dictId,
    method: 'delete',
  })
}

// 刷新字典缓存
export function refreshCache(): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dict/type/refreshCache',
    method: 'delete',
  })
}

// 获取字典选择框列表
export function optionselect(): Promise<ApiResponse<SysDictType[]>> {
  return request<ApiResponse<SysDictType[]>>({
    url: '/system/dict/type/optionselect',
    method: 'get',
  })
}
