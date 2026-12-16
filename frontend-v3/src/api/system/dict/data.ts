import request from '@/utils/request'
import type { ApiResponse } from '@/types/api'
import type { DictRawData } from '@/types/dict'

export interface DictDataResponse extends ApiResponse {
  data?: DictRawData[]
  rows?: DictRawData[]
  total?: number
}

// 查询字典数据列表
export function listData(query: Record<string, unknown>): Promise<DictDataResponse> {
  return request<DictDataResponse>({
    url: '/system/dict/data/list',
    method: 'get',
    params: query,
  })
}

// 查询字典数据详细
export function getData(
  dictCode: number | string | Array<number | string>
): Promise<ApiResponse<DictRawData>> {
  return request<ApiResponse<DictRawData>>({
    url: '/system/dict/data/' + dictCode,
    method: 'get',
  })
}

// 根据字典类型查询字典数据信息
export function getDicts(dictType: string): Promise<DictDataResponse> {
  return request<DictDataResponse>({
    url: '/system/dict/data/type/' + dictType,
    method: 'get',
  })
}

// 新增字典数据
export function addData(data: DictRawData): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dict/data',
    method: 'post',
    data,
  })
}

// 修改字典数据
export function updateData(data: DictRawData): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dict/data',
    method: 'put',
    data,
  })
}

// 删除字典数据
export function delData(
  dictCode: number | string | Array<number | string>
): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dict/data/' + dictCode,
    method: 'delete',
  })
}
