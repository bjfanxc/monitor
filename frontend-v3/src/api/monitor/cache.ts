import request from '@/utils/request'
import type { ApiResponse } from '@/types/api'

export interface CacheInfo {
  redis_version?: string
  redis_mode?: string
  tcp_port?: string | number
  connected_clients?: string | number
  uptime_in_days?: string | number
  used_memory_human?: string
  used_cpu_user_children?: string | number
  maxmemory_human?: string
  aof_enabled?: string | number
  rdb_last_bgsave_status?: string
  instantaneous_input_kbps?: string | number
  instantaneous_output_kbps?: string | number
  [key: string]: unknown
}

export interface CacheCommandStat {
  value: number
  name: string
}

export interface CacheData {
  info?: CacheInfo
  dbSize?: number
  commandStats?: CacheCommandStat[]
}

export interface CacheName {
  cacheName: string
  remark?: string
}

export interface CacheValue {
  cacheName?: string
  cacheKey?: string
  cacheValue?: string
}

export interface CacheResponse extends ApiResponse<CacheData> {
  data?: CacheData
}

export interface CacheNamesResponse extends ApiResponse<CacheName[]> {
  data?: CacheName[]
}

export interface CacheKeysResponse extends ApiResponse<string[]> {
  data?: string[]
}

export interface CacheValueResponse extends ApiResponse<CacheValue> {
  data?: CacheValue
}

// 查询缓存详细
export function getCache(): Promise<CacheResponse> {
  return request({
    url: '/monitor/cache',
    method: 'get',
  })
}

// 查询缓存名称列表
export function listCacheName(): Promise<CacheNamesResponse> {
  return request({
    url: '/monitor/cache/getNames',
    method: 'get',
  })
}

// 查询缓存键名列表
export function listCacheKey(cacheName: string): Promise<CacheKeysResponse> {
  return request({
    url: '/monitor/cache/getKeys/' + cacheName,
    method: 'get',
  })
}

// 查询缓存内容
export function getCacheValue(cacheName: string, cacheKey: string): Promise<CacheValueResponse> {
  return request({
    url: '/monitor/cache/getValue/' + cacheName + '/' + cacheKey,
    method: 'get',
  })
}

// 清理指定名称缓存
export function clearCacheName(cacheName: string): Promise<ApiResponse> {
  return request({
    url: '/monitor/cache/clearCacheName/' + cacheName,
    method: 'delete',
  })
}

// 清理指定键名缓存
export function clearCacheKey(cacheKey: string): Promise<ApiResponse> {
  return request({
    url: '/monitor/cache/clearCacheKey/' + cacheKey,
    method: 'delete',
  })
}

// 清理全部缓存
export function clearCacheAll(): Promise<ApiResponse> {
  return request({
    url: '/monitor/cache/clearCacheAll',
    method: 'delete',
  })
}
