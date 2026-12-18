import request from '@/utils/request'
import type { ApiResponse } from '@/types/api'

export interface SysDept {
  deptId?: number
  parentId?: number
  ancestors?: string
  deptName?: string
  orderNum?: number
  leader?: string
  phone?: string
  email?: string
  status?: string
  delFlag?: string
  parentName?: string
  children?: SysDept[]
  createTime?: string
  [key: string]: unknown
}

export interface DeptSortPayload {
  deptIds: string
  orderNums: string
}

// 查询部门列表
export function listDept(query?: Record<string, unknown>): Promise<ApiResponse<SysDept[]>> {
  return request<ApiResponse<SysDept[]>>({
    url: '/system/dept/list',
    method: 'get',
    params: query,
  })
}

// 查询部门列表（排除节点）
export function listDeptExcludeChild(deptId: number | string): Promise<ApiResponse<SysDept[]>> {
  return request<ApiResponse<SysDept[]>>({
    url: '/system/dept/list/exclude/' + deptId,
    method: 'get',
  })
}

// 查询部门详细
export function getDept(deptId: number | string): Promise<ApiResponse<SysDept>> {
  return request<ApiResponse<SysDept>>({
    url: '/system/dept/' + deptId,
    method: 'get',
  })
}

// 新增部门
export function addDept(data: SysDept): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dept',
    method: 'post',
    data,
  })
}

// 修改部门
export function updateDept(data: SysDept): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dept',
    method: 'put',
    data,
  })
}

// 保存部门排序
export function updateDeptSort(data: DeptSortPayload): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dept/updateSort',
    method: 'put',
    data,
  })
}

// 删除部门
export function delDept(deptId: number | string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/dept/' + deptId,
    method: 'delete',
  })
}
