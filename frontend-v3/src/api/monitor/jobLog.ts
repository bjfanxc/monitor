import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface JobLog {
  jobLogId?: number
  jobName?: string
  jobGroup?: string
  invokeTarget?: string
  jobMessage?: string
  status?: string
  exceptionInfo?: string
  startTime?: string
  endTime?: string
  createTime?: string
  [key: string]: unknown
}

export interface JobLogListResponse extends PageResult<JobLog> {
  rows?: JobLog[]
  total?: number
}

// 查询调度日志列表
export function listJobLog(query: Record<string, unknown>): Promise<JobLogListResponse> {
  return request({
    url: '/monitor/jobLog/list',
    method: 'get',
    params: query,
  })
}

// 删除调度日志
export function delJobLog(jobLogId: number | string | Array<number | string>): Promise<ApiResponse> {
  return request({
    url: '/monitor/jobLog/' + jobLogId,
    method: 'delete',
  })
}

// 清空调度日志
export function cleanJobLog(): Promise<ApiResponse> {
  return request({
    url: '/monitor/jobLog/clean',
    method: 'delete',
  })
}
