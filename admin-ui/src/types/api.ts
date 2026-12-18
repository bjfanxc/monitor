export interface ApiResponse<T = unknown> {
  code?: number
  msg?: string
  data?: T
  token?: string
}

export interface PageResult<T = unknown> {
  rows?: T[]
  total?: number
  code?: number
  msg?: string
}
