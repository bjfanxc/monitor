import request from '@/utils/request'
import type { ApiResponse } from '@/types/api'
import type { UserInfo } from '@/types/user'

export interface LoginParams {
  username: string
  password: string
  code?: string
  uuid?: string
}

export interface LoginResponse extends ApiResponse {
  token?: string
}

export interface GetInfoResponse extends ApiResponse {
  user?: UserInfo
  roles?: string[]
  permissions?: string[]
  isDefaultModifyPwd?: boolean
  isPasswordExpired?: boolean
}

export interface CaptchaResponse extends ApiResponse {
  captchaEnabled?: boolean
  img?: string
  uuid?: string
}

// 登录方法
export function login(params: LoginParams): Promise<LoginResponse> {
  return request<LoginResponse>({
    url: '/login',
    headers: {
      isToken: false,
      repeatSubmit: false,
    },
    method: 'post',
    data: params,
  })
}

// 注册方法
export function register(data: Record<string, unknown>): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/register',
    headers: {
      isToken: false,
    },
    method: 'post',
    data,
  })
}

// 获取用户详细信息
export function getInfo(): Promise<GetInfoResponse> {
  return request<GetInfoResponse>({
    url: '/getInfo',
    method: 'get',
  })
}

// 解锁屏幕
export function unlockScreen(password: string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/unlockscreen',
    method: 'post',
    data: { password },
  })
}

// 退出方法
export function logout(): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/logout',
    method: 'post',
  })
}

// 获取验证码
export function getCodeImg(): Promise<CaptchaResponse> {
  return request<CaptchaResponse>({
    url: '/captchaImage',
    headers: {
      isToken: false,
    },
    method: 'get',
    timeout: 20000,
  })
}
