import request from '@/utils/request'
import type { ApiResponse } from '@/types/api'

// 设备信息（后端 MonitorDeviceVo 中页面实际使用的字段）
export interface MonitorDevice {
  serial: string
  online?: boolean
  state?: string
  model?: string
  instanceName?: string
  vmIndex?: number
  processStarted?: boolean
  product?: string
  device?: string
  transportId?: string
  androidVersion?: string
  sdkLevel?: string
  screenResolution?: string
  screenDensity?: string
  bootCompleted?: string
  checkedAt?: string
  adbEndpoint?: string
}

// 查询 ADB 识别到的全部设备（后端并行补全型号、系统版本、分辨率等详情）
export function listDevice(): Promise<ApiResponse<MonitorDevice[]>> {
  return request<ApiResponse<MonitorDevice[]>>({
    url: '/monitor/device/list',
    method: 'get'
  })
}

// 查询单台设备详细信息
export function getDeviceInfo(serial: string): Promise<ApiResponse<MonitorDevice>> {
  return request<ApiResponse<MonitorDevice>>({
    url: '/monitor/device/' + serial + '/info',
    method: 'get'
  })
}

// 查询单台设备连接状态
export function getDeviceStatus(serial: string): Promise<ApiResponse<MonitorDevice>> {
  return request<ApiResponse<MonitorDevice>>({
    url: '/monitor/device/' + serial + '/status',
    method: 'get'
  })
}

// 获取设备截图，响应类型为二进制图片流（不使用 Base64）
export function getDeviceScreenshot(serial: string): Promise<Blob> {
  return request<Blob>({
    url: '/monitor/device/' + serial + '/screenshot',
    method: 'get',
    responseType: 'blob'
  })
}

// 重启设备 Android 系统（异步下发指令）
export function rebootDevice(serial: string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/device/' + serial + '/reboot',
    method: 'post'
  })
}

// 上传并安装 APK（异步执行）
export function installDeviceApk(serial: string, data: FormData): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/device/' + serial + '/install',
    method: 'post',
    headers: { 'Content-Type': 'multipart/form-data' },
    data
  })
}

// 查询全部 MuMu 实例（包含未启动实例），合并 ADB 在线状态与详情
export function listEmulator(): Promise<ApiResponse<MonitorDevice[]>> {
  return request<ApiResponse<MonitorDevice[]>>({
    url: '/monitor/device/emulator/list',
    method: 'get'
  })
}

// 启动指定下标的 MuMu 实例（进程级启动）
export function startEmulator(index: number): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/device/emulator/' + index + '/start',
    method: 'post'
  })
}

// 一键启动全部未运行的 MuMu 实例（后端异步执行）
export function startAllEmulator(): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/device/emulator/startAll',
    method: 'post'
  })
}

// 关闭指定下标的 MuMu 实例（进程级关闭，区别于 Android 系统重启）
export function shutdownEmulator(index: number): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/device/emulator/' + index + '/shutdown',
    method: 'post'
  })
}

// 重启指定下标的 MuMu 实例（进程级重启）
export function restartEmulator(index: number): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/monitor/device/emulator/' + index + '/restart',
    method: 'post'
  })
}
