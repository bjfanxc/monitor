import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface SysConfig {
  configId?: number
  configName?: string
  configKey?: string
  configValue?: string
  configType?: string
  remark?: string
  createTime?: string
  updateTime?: string
  [key: string]: unknown
}

// 兼容旧引用：参数配置详情响应
export interface ConfigResponse extends ApiResponse<SysConfig> {
  data?: SysConfig
}

export interface ConfigKeyResponse extends ApiResponse<string> {
  data?: string
}

export interface ConfigListResponse extends PageResult<SysConfig> {
  rows?: SysConfig[]
  total?: number
}

// 查询参数列表
export function listConfig(query: Record<string, unknown>): Promise<ConfigListResponse> {
  return request<ConfigListResponse>({
    url: '/system/config/list',
    method: 'get',
    params: query,
  })
}

// 查询参数详细
export function getConfig(configId: number | string): Promise<ConfigResponse> {
  return request<ConfigResponse>({
    url: '/system/config/' + configId,
    method: 'get',
  })
}

// 根据参数键名查询参数值
export function getConfigKey(configKey: string): Promise<ConfigKeyResponse> {
  return request<ConfigKeyResponse>({
    url: '/system/config/configKey/' + configKey,
    method: 'get',
  })
}

// 新增参数配置
export function addConfig(data: SysConfig): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/config',
    method: 'post',
    data,
  })
}

// 修改参数配置
export function updateConfig(data: SysConfig): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/config',
    method: 'put',
    data,
  })
}

// 删除参数配置
export function delConfig(configId: number | string | Array<number | string>): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/config/' + configId,
    method: 'delete',
  })
}

// 刷新参数缓存
export function refreshCache(): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/config/refreshCache',
    method: 'delete',
  })
}
