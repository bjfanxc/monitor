import request from '@/utils/request'
import type { ApiResponse } from '@/types/api'

export interface ServerCpu {
  cpuNum?: number
  used?: number
  sys?: number
  free?: number
}

export interface ServerMem {
  total?: number
  used?: number
  free?: number
  usage?: number
}

export interface ServerJvm {
  total?: number
  used?: number
  free?: number
  usage?: number
  name?: string
  version?: string
  startTime?: string
  runTime?: string
  home?: string
  inputArgs?: string
}

export interface ServerSys {
  computerName?: string
  osName?: string
  computerIp?: string
  osArch?: string
  userDir?: string
}

export interface ServerSysFile {
  dirName?: string
  sysTypeName?: string
  typeName?: string
  total?: string
  free?: string
  used?: string
  usage?: number
}

export interface ServerInfo {
  cpu?: ServerCpu
  mem?: ServerMem
  jvm?: ServerJvm
  sys?: ServerSys
  sysFiles?: ServerSysFile[]
}

export interface ServerResponse extends ApiResponse<ServerInfo> {
  data?: ServerInfo
}

// 查询服务器详细
export function getServer(): Promise<ServerResponse> {
  return request({
    url: '/monitor/server',
    method: 'get',
  })
}
