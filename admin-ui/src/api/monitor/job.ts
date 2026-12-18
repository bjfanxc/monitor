import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface Job {
  jobId?: number
  jobName?: string
  jobGroup?: string
  invokeTarget?: string
  cronExpression?: string
  misfirePolicy?: string | number
  concurrent?: string | number
  status?: string
  nextValidTime?: string
  createBy?: string
  createTime?: string
  updateBy?: string
  updateTime?: string
  remark?: string
  [key: string]: unknown
}

export interface JobListResponse extends PageResult<Job> {
  rows?: Job[]
  total?: number
}

export interface JobResponse extends ApiResponse<Job> {
  data?: Job
}

// 查询定时任务列表
export function listJob(query: Record<string, unknown>): Promise<JobListResponse> {
  return request({
    url: '/monitor/job/list',
    method: 'get',
    params: query,
  })
}

// 查询定时任务详细
export function getJob(jobId: number | string | Array<number | string>): Promise<JobResponse> {
  return request({
    url: '/monitor/job/' + jobId,
    method: 'get',
  })
}

// 新增定时任务
export function addJob(data: Job): Promise<ApiResponse> {
  return request({
    url: '/monitor/job',
    method: 'post',
    data,
  })
}

// 修改定时任务
export function updateJob(data: Job): Promise<ApiResponse> {
  return request({
    url: '/monitor/job',
    method: 'put',
    data,
  })
}

// 删除定时任务
export function delJob(jobId: number | string | Array<number | string>): Promise<ApiResponse> {
  return request({
    url: '/monitor/job/' + jobId,
    method: 'delete',
  })
}

// 任务状态修改
export function changeJobStatus(jobId?: number, status?: string): Promise<ApiResponse> {
  return request({
    url: '/monitor/job/changeStatus',
    method: 'put',
    data: { jobId, status },
  })
}

// 定时任务立即执行一次
export function runJob(jobId?: number, jobGroup?: string): Promise<ApiResponse> {
  return request({
    url: '/monitor/job/run',
    method: 'put',
    data: { jobId, jobGroup },
  })
}
