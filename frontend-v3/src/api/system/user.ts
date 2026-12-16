import request from '@/utils/request'
import { parseStrEmpty } from '@/utils/ruoyi'
import type { ApiResponse, PageResult } from '@/types/api'

export interface SysUserDept {
  deptId?: number
  deptName?: string
  leader?: string
  parentId?: number
  ancestors?: string
  [key: string]: unknown
}

export interface SysUserRole {
  roleId?: number
  roleName?: string
  roleKey?: string
  roleSort?: number
  dataScope?: string
  status?: string
  flag?: boolean
  [key: string]: unknown
}

export interface SysUserPost {
  postId?: number
  postCode?: string
  postName?: string
  postSort?: number
  status?: string
  [key: string]: unknown
}

export interface SysUser {
  userId?: number
  deptId?: number
  userName?: string
  nickName?: string
  userType?: string
  email?: string
  phonenumber?: string
  sex?: string
  avatar?: string
  password?: string
  status?: string
  delFlag?: string
  loginIp?: string
  loginDate?: string
  dept?: SysUserDept
  roles?: SysUserRole[]
  roleIds?: number[]
  postIds?: number[]
  post?: SysUserPost
  remark?: string
  createBy?: string
  createTime?: string
  updateBy?: string
  updateTime?: string
  planCode?: string
  planName?: string
  planExpireTime?: string
  appCount?: number
  alertChannelCount?: number
  [key: string]: unknown
}

export interface UserQuery {
  pageNum: number
  pageSize: number
  userName?: string
  phonenumber?: string
  status?: string
  planCode?: string
  deptId?: number | string
  params?: Record<string, unknown>
  [key: string]: unknown
}

export interface UserDeptTreeOption {
  id: number
  label: string
  children?: UserDeptTreeOption[]
  [key: string]: unknown
}

export interface UserResponse extends ApiResponse<SysUser> {
  data?: SysUser
  posts?: SysUserPost[]
  roles?: SysUserRole[]
  postIds?: number[]
  roleIds?: number[]
  plans?: Array<Record<string, unknown>>
}

export interface UserListResponse extends PageResult<SysUser> {
  rows?: SysUser[]
  total?: number
}

export interface UserDeptTreeResponse extends ApiResponse<unknown> {
  data?: UserDeptTreeOption[]
}

export interface UserAuthRoleResponse extends ApiResponse<unknown> {
  user?: SysUser
  roles?: SysUserRole[]
}

export interface UserProfileResponse extends ApiResponse<unknown> {
  data?: SysUser
  roleGroup?: string
  postGroup?: string
}

// 查询用户列表
export function listUser(query: UserQuery | Record<string, unknown>): Promise<UserListResponse> {
  return request<UserListResponse>({
    url: '/system/user/list',
    method: 'get',
    params: query,
  })
}

// 查询用户详细
export function getUser(userId?: number | string): Promise<UserResponse> {
  return request<UserResponse>({
    url: '/system/user/' + parseStrEmpty(userId),
    method: 'get',
  })
}

// 新增用户
export function addUser(data: SysUser): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/user',
    method: 'post',
    data,
  })
}

// 修改用户
export function updateUser(data: SysUser): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/user',
    method: 'put',
    data,
  })
}

// 删除用户
export function delUser(
  userId: number | string | Array<number | string>
): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/user/' + userId,
    method: 'delete',
  })
}

// 用户密码重置
export function resetUserPwd(
  userId: number | string,
  password: string
): Promise<ApiResponse> {
  const data = {
    userId,
    password,
  }
  return request<ApiResponse>({
    url: '/system/user/resetPwd',
    method: 'put',
    data,
  })
}

// 用户状态修改
export function changeUserStatus(
  userId: number | string,
  status: string
): Promise<ApiResponse> {
  const data = {
    userId,
    status,
  }
  return request<ApiResponse>({
    url: '/system/user/changeStatus',
    method: 'put',
    data,
  })
}

// 查询用户个人信息
export function getUserProfile(): Promise<UserProfileResponse> {
  return request<UserProfileResponse>({
    url: '/system/user/profile',
    method: 'get',
  })
}

// 修改用户个人信息
export function updateUserProfile(data: SysUser): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/user/profile',
    method: 'put',
    data,
  })
}

// 用户密码重置
export function updateUserPwd(oldPassword: string, newPassword: string): Promise<ApiResponse> {
  const data = {
    oldPassword,
    newPassword,
  }
  return request<ApiResponse>({
    url: '/system/user/profile/updatePwd',
    method: 'put',
    data,
  })
}

// 用户头像上传
export interface UserAvatarResponse extends ApiResponse {
  imgUrl?: string
}

export function uploadAvatar(data: FormData): Promise<UserAvatarResponse> {
  return request<UserAvatarResponse>({
    url: '/system/user/profile/avatar',
    method: 'post',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    data,
  })
}

// 查询授权角色
export function getAuthRole(userId: number | string): Promise<UserAuthRoleResponse> {
  return request<UserAuthRoleResponse>({
    url: '/system/user/authRole/' + userId,
    method: 'get',
  })
}

// 保存授权角色
export function updateAuthRole(data: {
  userId?: number | string
  roleIds?: number | string
}): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/user/authRole',
    method: 'put',
    params: data,
  })
}

// 查询部门下拉树结构
export function deptTreeSelect(): Promise<UserDeptTreeResponse> {
  return request<UserDeptTreeResponse>({
    url: '/system/user/deptTree',
    method: 'get',
  })
}
