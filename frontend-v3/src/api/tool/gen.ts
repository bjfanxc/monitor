import request from '@/utils/request'
import type { ApiResponse, PageResult } from '@/types/api'

export interface GenTableColumn {
  columnId?: number
  tableId?: number
  columnName?: string
  columnComment?: string
  columnType?: string
  javaType?: string
  javaField?: string
  isPk?: string
  isIncrement?: string
  isRequired?: string
  isInsert?: string
  isEdit?: string
  isList?: string
  isQuery?: string
  queryType?: string
  htmlType?: string
  dictType?: string
  sort?: number
  capJavaField?: string
  createTime?: string
  updateTime?: string
  [key: string]: unknown
}

export interface GenTable {
  tableId?: number
  tableName?: string
  tableComment?: string
  className?: string
  tplCategory?: string
  tplWebType?: string
  packageName?: string
  moduleName?: string
  businessName?: string
  functionName?: string
  functionAuthor?: string
  genType?: string
  genPath?: string
  parentMenuId?: string | number | null
  parentMenuName?: string
  view?: boolean
  treeCode?: string
  treeParentCode?: string
  treeName?: string
  subTableName?: string
  subTableFkName?: string
  formColNum?: number | string
  remark?: string
  createTime?: string
  updateTime?: string
  columns?: GenTableColumn[]
  params?: Record<string, unknown>
  [key: string]: unknown
}

export interface GenTableQuery {
  pageNum?: number
  pageSize?: number
  tableName?: string
  tableComment?: string
  orderByColumn?: string
  isAsc?: string
  params?: Record<string, unknown>
  [key: string]: unknown
}

export interface GenTableData {
  info?: GenTable
  rows?: GenTableColumn[]
  tables?: GenTable[]
}

export interface GenTableInfoResponse extends ApiResponse<GenTableData> {
  data?: GenTableData
}

export interface GenTableListResponse extends PageResult<GenTable> {
  rows?: GenTable[]
  total?: number
}

export interface GenTableDbListResponse extends PageResult<GenTable> {
  rows?: GenTable[]
  total?: number
}

export interface PreviewTableResponse extends ApiResponse<Record<string, string>> {
  data?: Record<string, string>
}

export interface ImportTableParams {
  tables: string
  tplWebType?: string
}

export interface CreateTableParams {
  sql: string
  tplWebType?: string
}

// 查询生成表数据
export function listTable(query: GenTableQuery): Promise<GenTableListResponse> {
  return request<GenTableListResponse>({
    url: '/tool/gen/list',
    method: 'get',
    params: query,
  })
}

// 查询db数据库列表
export function listDbTable(query: GenTableQuery): Promise<GenTableDbListResponse> {
  return request<GenTableDbListResponse>({
    url: '/tool/gen/db/list',
    method: 'get',
    params: query,
  })
}

// 查询表详细信息
export function getGenTable(tableId: number | string): Promise<GenTableInfoResponse> {
  return request<GenTableInfoResponse>({
    url: '/tool/gen/' + tableId,
    method: 'get',
  })
}

// 修改代码生成信息
export function updateGenTable(data: GenTable): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/tool/gen',
    method: 'put',
    data,
  })
}

// 导入表
export function importTable(data: ImportTableParams): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/tool/gen/importTable',
    method: 'post',
    params: data,
  })
}

// 创建表
export function createTable(data: CreateTableParams): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/tool/gen/createTable',
    method: 'post',
    params: data,
  })
}

// 预览生成代码
export function previewTable(tableId: number | string): Promise<PreviewTableResponse> {
  return request<PreviewTableResponse>({
    url: '/tool/gen/preview/' + tableId,
    method: 'get',
  })
}

// 删除表数据
export function delTable(
  tableId: number | string | Array<number | string>
): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/tool/gen/' + tableId,
    method: 'delete',
  })
}

// 生成代码（自定义路径）
export function genCode(tableName: string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/tool/gen/genCode/' + tableName,
    method: 'get',
  })
}

// 同步数据库
export function synchDb(tableName: string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/tool/gen/synchDb/' + tableName,
    method: 'get',
  })
}
