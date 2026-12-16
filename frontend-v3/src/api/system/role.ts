import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface SysRole {
  roleId?: number
  roleName?: string
  roleKey?: string
  roleSort?: number
  dataScope?: string
  menuCheckStrictly?: boolean
  deptCheckStrictly?: boolean
  menuIds?: number[]
  deptIds?: number[]
  status?: string
  createBy?: string
  createTime?: string
  updateBy?: string
  updateTime?: string
  remark?: string
  [key: string]: unknown
}

export interface RoleUser {
  userId?: number
  userName?: string
  nickName?: string
  email?: string
  phonenumber?: string
  status?: string
  createTime?: string
  [key: string]: unknown
}

export interface RoleQuery {
  pageNum: number
  pageSize: number
  roleName?: string
  roleKey?: string
  status?: string
  params?: Record<string, unknown>
  [key: string]: unknown
}

export interface RoleUserQuery {
  pageNum: number
  pageSize: number
  roleId?: number | string
  userName?: string
  phonenumber?: string
  [key: string]: unknown
}

export interface DeptTreeOption {
  id: number
  label: string
  children?: DeptTreeOption[]
  [key: string]: unknown
}

export interface RoleResponse extends ApiResponse<SysRole> {
  data?: SysRole
}

export interface RoleListResponse extends PageResult<SysRole> {
  rows?: SysRole[]
  total?: number
}

export interface RoleUserListResponse extends PageResult<RoleUser> {
  rows?: RoleUser[]
  total?: number
}

export interface DeptTreeSelectResponse extends ApiResponse<unknown> {
  depts?: DeptTreeOption[]
  checkedKeys?: number[]
}

// 查询角色列表
export function listRole(query: RoleQuery | Record<string, unknown>): Promise<RoleListResponse> {
  return request<RoleListResponse>({
    url: '/system/role/list',
    method: 'get',
    params: query,
  })
}

// 查询角色详细
export function getRole(roleId: number | string | Array<number | string>): Promise<RoleResponse> {
  return request<RoleResponse>({
    url: '/system/role/' + roleId,
    method: 'get',
  })
}

// 新增角色
export function addRole(data: SysRole): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/role',
    method: 'post',
    data,
  })
}

// 修改角色
export function updateRole(data: SysRole): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/role',
    method: 'put',
    data,
  })
}

// 角色数据权限
export function dataScope(data: SysRole): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/role/dataScope',
    method: 'put',
    data,
  })
}

// 角色状态修改
export function changeRoleStatus(
  roleId: number | string,
  status: string
): Promise<ApiResponse> {
  const data = {
    roleId,
    status,
  }
  return request<ApiResponse>({
    url: '/system/role/changeStatus',
    method: 'put',
    data,
  })
}

// 删除角色
export function delRole(
  roleId: number | string | Array<number | string>
): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/role/' + roleId,
    method: 'delete',
  })
}

// 查询角色已授权用户列表
export function allocatedUserList(
  query: RoleUserQuery | Record<string, unknown>
): Promise<RoleUserListResponse> {
  return request<RoleUserListResponse>({
    url: '/system/role/authUser/allocatedList',
    method: 'get',
    params: query,
  })
}

// 查询角色未授权用户列表
export function unallocatedUserList(
  query: RoleUserQuery | Record<string, unknown>
): Promise<RoleUserListResponse> {
  return request<RoleUserListResponse>({
    url: '/system/role/authUser/unallocatedList',
    method: 'get',
    params: query,
  })
}

// 取消用户授权角色
export function authUserCancel(data: {
  userId?: number | string
  roleId?: number | string
}): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/role/authUser/cancel',
    method: 'put',
    data,
  })
}

// 批量取消用户授权角色
export function authUserCancelAll(data: {
  roleId?: number | string
  userIds?: string
}): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/role/authUser/cancelAll',
    method: 'put',
    params: data,
  })
}

// 授权用户选择
export function authUserSelectAll(data: {
  roleId?: number | string
  userIds?: string
}): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/role/authUser/selectAll',
    method: 'put',
    params: data,
  })
}

// 根据角色ID查询部门树结构
export function deptTreeSelect(roleId: number | string): Promise<DeptTreeSelectResponse> {
  return request<DeptTreeSelectResponse>({
    url: '/system/role/deptTree/' + roleId,
    method: 'get',
  })
}
