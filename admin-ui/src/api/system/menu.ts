import request from '@/utils/request'
import type { ApiResponse } from '@/types/api'

export interface SysMenu {
  menuId?: number
  menuName?: string
  parentId?: number
  orderNum?: number
  path?: string
  component?: string
  query?: string
  isFrame?: string
  isCache?: string
  menuType?: string
  visible?: string
  status?: string
  perms?: string
  icon?: string
  routeName?: string
  children?: SysMenu[]
  createTime?: string
  [key: string]: unknown
}

export interface MenuSortPayload {
  menuIds: string
  orderNums: string
}

export interface MenuTreeOption {
  id: number
  label: string
  children?: MenuTreeOption[]
  [key: string]: unknown
}

export interface MenuTreeselectResponse extends ApiResponse<MenuTreeOption[]> {
  data?: MenuTreeOption[]
}

export interface RoleMenuTreeselectResponse extends ApiResponse<unknown> {
  menus?: MenuTreeOption[]
  checkedKeys?: number[]
}

// 查询菜单列表
export function listMenu(query?: Record<string, unknown>): Promise<ApiResponse<SysMenu[]>> {
  return request<ApiResponse<SysMenu[]>>({
    url: '/system/menu/list',
    method: 'get',
    params: query,
  })
}

// 查询菜单详细
export function getMenu(menuId: number | string): Promise<ApiResponse<SysMenu>> {
  return request<ApiResponse<SysMenu>>({
    url: '/system/menu/' + menuId,
    method: 'get',
  })
}

// 查询菜单下拉树结构
export function treeselect(): Promise<MenuTreeselectResponse> {
  return request<MenuTreeselectResponse>({
    url: '/system/menu/treeselect',
    method: 'get',
  })
}

// 根据角色ID查询菜单下拉树结构
export function roleMenuTreeselect(roleId: number | string): Promise<RoleMenuTreeselectResponse> {
  return request<RoleMenuTreeselectResponse>({
    url: '/system/menu/roleMenuTreeselect/' + roleId,
    method: 'get',
  })
}

// 新增菜单
export function addMenu(data: SysMenu): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/menu',
    method: 'post',
    data,
  })
}

// 修改菜单
export function updateMenu(data: SysMenu): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/menu',
    method: 'put',
    data,
  })
}

// 保存菜单排序
export function updateMenuSort(data: MenuSortPayload): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/menu/updateSort',
    method: 'put',
    data,
  })
}

// 删除菜单
export function delMenu(menuId: number | string): Promise<ApiResponse> {
  return request<ApiResponse>({
    url: '/system/menu/' + menuId,
    method: 'delete',
  })
}
