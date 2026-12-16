import request, { download } from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

// ==================== 主体与结算单 ====================

export interface GcpSubject {
  id?: number
  subjectName?: string
  orgId?: string
  folderId?: string
  parentResource?: string
  masterSaEmail?: string
  masterSaJson?: string
  orgPolicyStatus?: string
  orgPolicyMsg?: string
  status?: string
  lastCheckTime?: string
  remark?: string
  [key: string]: unknown
}

export interface GcpBillingAccount {
  id?: number
  subjectId?: number
  billingAccountId?: string
  displayName?: string
  currencyCode?: string
  isOpen?: number
  linkedCount?: number
  maxProjectLimit?: number
  priority?: number
  status?: string
  [key: string]: unknown
}

export interface GcpSubjectQuery extends Record<string, unknown> {
  pageNum?: number
  pageSize?: number
  subjectName?: string
  orgId?: string
  orgPolicyStatus?: string
}

export function listGcpSubject(query: GcpSubjectQuery): Promise<PageResult<GcpSubject>> {
  return request<PageResult<GcpSubject>>({
    url: '/monitor/gcp/subject/list',
    method: 'get',
    params: query,
  })
}

export function getGcpSubjectOptions(): Promise<ApiResponse<GcpSubject[]>> {
  return request<ApiResponse<GcpSubject[]>>({
    url: '/monitor/gcp/subject/options',
    method: 'get',
  })
}

export function getGcpSubject(id: number | string): Promise<ApiResponse<GcpSubject>> {
  return request<ApiResponse<GcpSubject>>({
    url: '/monitor/gcp/subject/' + id,
    method: 'get',
  })
}

export function addGcpSubject(data: GcpSubject): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/gcp/subject',
    method: 'post',
    data,
  })
}

export function updateGcpSubject(data: GcpSubject): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/gcp/subject',
    method: 'put',
    data,
  })
}

export function delGcpSubject(ids: number | number[] | string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/gcp/subject/' + ids,
    method: 'delete',
  })
}

export function listGcpBilling(query: Record<string, unknown>): Promise<ApiResponse<GcpBillingAccount[]>> {
  return request<ApiResponse<GcpBillingAccount[]>>({
    url: '/monitor/gcp/subject/billing/list',
    method: 'get',
    params: query,
  })
}

export function syncGcpBilling(subjectId: number | string): Promise<ApiResponse<GcpBillingAccount[]>> {
  return request<ApiResponse<GcpBillingAccount[]>>({
    url: '/monitor/gcp/subject/' + subjectId + '/billing/sync',
    method: 'post',
    timeout: 60000,
  })
}

export function updateGcpBilling(data: Partial<GcpBillingAccount>): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/gcp/subject/billing',
    method: 'put',
    data,
  })
}

export function checkGcpOrgPolicy(subjectId: number | string): Promise<ApiResponse<GcpSubject>> {
  return request<ApiResponse<GcpSubject>>({
    url: '/monitor/gcp/subject/' + subjectId + '/policy/check',
    method: 'post',
    timeout: 60000,
  })
}

export function exemptGcpOrgPolicy(subjectId: number | string): Promise<ApiResponse<GcpSubject>> {
  return request<ApiResponse<GcpSubject>>({
    url: '/monitor/gcp/subject/' + subjectId + '/policy/exempt',
    method: 'post',
    timeout: 60000,
  })
}

// ==================== 批量开通任务与 JSON ====================

export interface GcpTask {
  id?: number
  taskNo?: string
  subjectId?: number
  subjectName?: string
  billingAccountId?: number
  parentResource?: string
  projectPrefix?: string
  targetCount?: number
  successCount?: number
  failCount?: number
  taskStatus?: string
  enableApis?: string
  saNamePrefix?: string
  grantRole?: string
  autoVerify?: number
  verifyModel?: string
  verifyLocation?: string
  createTime?: string
  [key: string]: unknown
}

export interface GcpTaskQuery extends Record<string, unknown> {
  pageNum?: number
  pageSize?: number
  subjectId?: number | string
  taskStatus?: string
}

export interface GcpTaskCreatePayload {
  subjectId?: number
  billingAccountId?: number
  parentResource?: string
  projectPrefix?: string
  targetCount?: number
  enableApis?: string
  saNamePrefix?: string
  grantRole?: string
  autoVerify?: number
  verifyModel?: string
  verifyLocation?: string
  [key: string]: unknown
}

export interface GcpTaskItem {
  id?: number
  taskId?: number
  billingAccountId?: string
  billingAccountName?: string
  projectId?: string
  projectNumber?: string
  stepCreateProject?: string
  stepEnableApi?: string
  stepCreateSa?: string
  stepGrantRole?: string
  stepStatus?: string
  lastSuccessStep?: string
  verifyStatus?: string
  verifyMsg?: string
  errorMsg?: string
  hasKeyJson?: boolean
  saEmail?: string
  createTime?: string
  [key: string]: unknown
}

export interface GcpTaskItemQuery extends Record<string, unknown> {
  pageNum?: number
  pageSize?: number
  taskId?: number | string
  verifyStatus?: string
  stepStatus?: string
  projectId?: string
}

export interface GcpItemKeyJson {
  projectId?: string
  saEmail?: string
  json?: string
  [key: string]: unknown
}

export function listGcpTask(query: GcpTaskQuery): Promise<PageResult<GcpTask>> {
  return request<PageResult<GcpTask>>({
    url: '/monitor/gcp/task/list',
    method: 'get',
    params: query,
  })
}

export function getGcpTask(id: number | string): Promise<ApiResponse<GcpTask>> {
  return request<ApiResponse<GcpTask>>({
    url: '/monitor/gcp/task/' + id,
    method: 'get',
  })
}

export function createGcpTask(data: GcpTaskCreatePayload): Promise<ApiResponse<GcpTask>> {
  return request<ApiResponse<GcpTask>>({
    url: '/monitor/gcp/task',
    method: 'post',
    data,
  })
}

export function delGcpTask(ids: number | number[] | string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/gcp/task/' + ids,
    method: 'delete',
  })
}

export function retryGcpTaskFailed(taskId: number | string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/gcp/task/' + taskId + '/retryFailed',
    method: 'post',
  })
}

export function listGcpItems(query: GcpTaskItemQuery): Promise<PageResult<GcpTaskItem>> {
  return request<PageResult<GcpTaskItem>>({
    url: '/monitor/gcp/task/item/list',
    method: 'get',
    params: query,
  })
}

export function retryGcpItem(itemId: number | string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/gcp/task/item/' + itemId + '/retry',
    method: 'post',
  })
}

export function verifyGcpItem(itemId: number | string): Promise<ApiResponse<GcpTaskItem>> {
  return request<ApiResponse<GcpTaskItem>>({
    url: '/monitor/gcp/task/item/' + itemId + '/verify',
    method: 'post',
    timeout: 90000,
  })
}

export function getGcpItemKeyJson(itemId: number | string): Promise<ApiResponse<GcpItemKeyJson>> {
  return request<ApiResponse<GcpItemKeyJson>>({
    url: '/monitor/gcp/task/item/' + itemId + '/keyJson',
    method: 'get',
  })
}

export function downloadGcpItemJson(itemId: number | string, projectId?: string): Promise<void> {
  return download(
    '/monitor/gcp/task/item/' + itemId + '/download',
    {},
    (projectId || 'gcp-sa') + '.json'
  )
}

export function exportGcpTaskZip(taskId: number | string, taskNo?: string): Promise<void> {
  return download(
    '/monitor/gcp/task/' + taskId + '/exportZip',
    {},
    (taskNo || 'gcp-task') + '_credentials.zip'
  )
}

export function exportGcpTaskManifest(taskId: number | string, taskNo?: string): Promise<void> {
  return download(
    '/monitor/gcp/task/' + taskId + '/exportManifest',
    {},
    (taskNo || 'gcp-task') + '_manifest.json'
  )
}
