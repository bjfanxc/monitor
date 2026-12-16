<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { vLoading } from 'element-plus'
import { Check, ChevronsUpDown, CircleHelp, Pencil, Plus, Search, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import IconSelect from '@/components/IconSelect/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import SvgIcon from '@/components/SvgIcon/index.vue'
import TreeSelect from '@/components/TreeSelect/index.vue'
import type { TreeSelectNormalized } from '@/components/TreeSelect/index.vue'
import {
  addMenu,
  delMenu,
  getMenu,
  listMenu,
  updateMenu,
  updateMenuSort,
  type SysMenu,
} from '@/api/system/menu'
import { handleTree, resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'SystemMenu' })

interface MenuQuery {
  menuName?: string
  status?: string
}

const labelTips = {
  routeName:
    '默认不填则和路由地址相同：如地址为：`user`，则名称为`User`（注意：为避免名字的冲突，特殊情况下请自定义，保证唯一性）',
  isFrame: '选择是外链则路由地址需要以`http(s)://`开头',
  path: '访问的路由地址，如：`user`，如外网地址需内链访问则以`http(s)://`开头',
  component: '访问的组件路径，如：`system/user/index`，默认在`views`目录下',
  perms: "控制器中定义的权限字符，如：@PreAuthorize(`@ss.hasPermi('system:user:list')`)",
  query: '访问路由的默认传递参数，如：`{"id": 1, "name": "ry"}`',
  isCache: '选择是则会被`keep-alive`缓存，需要匹配组件的`name`和地址保持一致',
  visible: '选择隐藏则路由将不会出现在侧边栏，但仍然可以访问',
  status: '选择停用则路由将不会出现在侧边栏，也不能被访问',
}

function createDefaultForm(): SysMenu {
  return {
    menuId: undefined,
    parentId: 0,
    menuName: undefined,
    icon: undefined,
    menuType: 'M',
    orderNum: undefined,
    isFrame: '1',
    isCache: '0',
    visible: '0',
    status: '0',
  }
}

const loading = ref(false)
const showSearch = ref(true)
const menuList = ref<SysMenu[]>([])
const menuOptions = ref<SysMenu[]>([])
const open = ref(false)
const title = ref('')
const submitting = ref(false)
// 是否展开，默认折叠
const isExpandAll = ref(false)
// 重新渲染表格状态
const refreshTable = ref(true)
// 记录原始排序，用于对比变更
const originalOrders = ref<Record<string, number>>({})

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()
const iconSelectRef = ref<InstanceType<typeof IconSelect> | null>(null)

const queryParams = reactive<MenuQuery>({
  menuName: undefined,
  status: undefined,
})

const form = ref<SysMenu>(createDefaultForm())

const dict = reactive<{ sys_show_hide: DictItem[]; sys_normal_disable: DictItem[] }>({
  sys_show_hide: [],
  sys_normal_disable: [],
})

const rules: FormRules = {
  menuName: [{ required: true, message: '菜单名称不能为空', trigger: 'blur' }],
  orderNum: [{ required: true, message: '菜单顺序不能为空', trigger: 'blur' }],
  path: [{ required: true, message: '路由地址不能为空', trigger: 'blur' }],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_show_hide', 'sys_normal_disable')
  dict.sys_show_hide = result.sys_show_hide.value
  dict.sys_normal_disable = result.sys_normal_disable.value
}

function recordOriginalOrders(list: SysMenu[]): void {
  const orders: Record<string, number> = {}
  const walk = (items: SysMenu[]): void => {
    items.forEach((item) => {
      if (item.menuId !== undefined) {
        orders[String(item.menuId)] = Number(item.orderNum ?? 0)
      }
      if (item.children?.length) {
        walk(item.children)
      }
    })
  }
  walk(list)
  originalOrders.value = orders
}

function getList(): Promise<void> {
  loading.value = true
  return listMenu(queryParams)
    .then((response) => {
      menuList.value = handleTree(response.data ?? [], 'menuId')
      recordOriginalOrders(menuList.value)
    })
    .catch((error) => {
      console.warn('[system/menu] 获取菜单列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function getTreeselect(): Promise<void> {
  return listMenu()
    .then((response) => {
      const data = handleTree(response.data ?? [], 'menuId')
      menuOptions.value = [{ menuId: 0, menuName: '主类目', children: data }]
    })
    .catch((error) => {
      console.warn('[system/menu] 获取菜单下拉树失败', error)
    })
}

function normalizer(node: Record<string, unknown>): TreeSelectNormalized {
  const menu = node as unknown as SysMenu
  if (menu.children && !menu.children.length) {
    delete menu.children
  }
  return {
    id: menu.menuId,
    label: menu.menuName,
    children: menu.children as unknown as TreeSelectNormalized[] | undefined,
  }
}

function handleQuery(): void {
  void getList()
}

function resetQuery(): void {
  resetForm(queryFormRef.value)
  handleQuery()
}

function reset(): void {
  form.value = createDefaultForm()
  void nextTick(() => {
    formRef.value?.clearValidate()
  })
}

function handleAdd(row?: SysMenu): void {
  reset()
  void getTreeselect()
  if (row !== undefined && row !== null) {
    form.value.parentId = row.menuId
  } else {
    form.value.parentId = 0
  }
  open.value = true
  title.value = '添加菜单'
}

function handleUpdate(row?: SysMenu): void {
  reset()
  if (!row?.menuId) return
  void getTreeselect()
  getMenu(row.menuId)
    .then((response) => {
      form.value = { ...createDefaultForm(), ...(response.data ?? {}) }
      open.value = true
      title.value = '修改菜单'
    })
    .catch((error) => {
      console.warn('[system/menu] 获取菜单详情失败', error)
    })
}

function submitForm(): void {
  if (!formRef.value) return
  formRef.value.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      if (form.value.menuId !== undefined && form.value.menuId !== null) {
        await updateMenu(form.value)
        modal.msgSuccess('修改成功')
      } else {
        await addMenu(form.value)
        modal.msgSuccess('新增成功')
      }
      open.value = false
      await getList()
    } catch (error) {
      console.warn('[system/menu] 保存菜单失败', error)
    } finally {
      submitting.value = false
    }
  })
}

function cancel(): void {
  open.value = false
  reset()
}

function handleSaveSort(): void {
  const changedIds: string[] = []
  const changedOrders: string[] = []
  const walk = (items: SysMenu[]): void => {
    items.forEach((item) => {
      if (item.menuId === undefined) return
      const key = String(item.menuId)
      const current = Number(item.orderNum ?? 0)
      const original = originalOrders.value[key]
      if (original !== undefined && Number(original) !== Number(current)) {
        changedIds.push(key)
        changedOrders.push(String(current))
      }
      if (item.children?.length) {
        walk(item.children)
      }
    })
  }
  walk(menuList.value)
  if (changedIds.length === 0) {
    modal.msgWarning('未检测到排序修改')
    return
  }
  updateMenuSort({ menuIds: changedIds.join(','), orderNums: changedOrders.join(',') })
    .then(() => {
      modal.msgSuccess('排序保存成功')
      recordOriginalOrders(menuList.value)
    })
    .catch((error) => {
      console.warn('[system/menu] 保存菜单排序失败', error)
    })
}

function handleDelete(row?: SysMenu): void {
  if (!row?.menuId) return
  modal
    .confirm(`是否确认删除名称为"${row.menuName ?? ''}"的数据项？`)
    .then(() => delMenu(row.menuId as number))
    .then(() => {
      void getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function toggleExpandAll(): void {
  refreshTable.value = false
  isExpandAll.value = !isExpandAll.value
  void nextTick(() => {
    refreshTable.value = true
  })
}

function handleIconPopoverShow(): void {
  iconSelectRef.value?.reset()
}

function selected(name: string): void {
  form.value.icon = name
}

onMounted(() => {
  void getList()
  void loadDict().catch((error) => {
    console.warn('[system/menu] 加载字典失败', error)
  })
})
</script>

<template>
  <div class="page-container menu-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="菜单管理"
      description="维护系统菜单目录、功能权限与显示状态。"
    />

    <AppCard class="menu-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="72px"
        class="menu-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="菜单名称" prop="menuName">
          <el-input
            v-model="queryParams.menuName"
            class="query-field"
            placeholder="请输入菜单名称"
            clearable
          />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select
            v-model="queryParams.status"
            class="query-field query-field--select"
            placeholder="菜单状态"
            clearable
          >
            <el-option
              v-for="item in dict.sys_normal_disable"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <div class="query-form-actions">
            <AppButton variant="primary" size="sm" @click="handleQuery">
              <template #icon><Search :size="14" /></template>
              搜索
            </AppButton>
            <AppButton variant="secondary" size="sm" @click="resetQuery">
              重置
            </AppButton>
          </div>
        </el-form-item>
      </el-form>

      <div class="query-toolbar">
        <div class="query-toolbar__actions">
          <AppButton
            v-hasPermi="['system:menu:add']"
            variant="primary"
            size="sm"
            @click="handleAdd()"
          >
            <template #icon><Plus :size="14" /></template>
            新增
          </AppButton>
          <AppButton
            v-hasPermi="['system:menu:edit']"
            variant="secondary"
            size="sm"
            @click="handleSaveSort"
          >
            <template #icon><Check :size="14" /></template>
            保存排序
          </AppButton>
          <AppButton variant="outline" size="sm" @click="toggleExpandAll">
            <template #icon><ChevronsUpDown :size="14" /></template>
            展开/折叠
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="menu-page__table" padding="sm">
      <el-table
        v-if="refreshTable"
        v-loading="loading"
        :data="menuList"
        class="menu-table"
        row-key="menuId"
        :default-expand-all="isExpandAll"
        :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
      >
        <el-table-column
          label="菜单名称"
          prop="menuName"
          width="220"
          :show-overflow-tooltip="true"
        >
          <template #default="scope">
            <SvgIcon :icon-class="scope.row.icon" />
            <span class="menu-name-text">{{ scope.row.menuName }}</span>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100" align="center">
          <template #default="scope">
            <el-tag
              v-if="scope.row.menuType === 'M' && scope.row.isFrame === '0'"
              type="danger"
              size="small"
            >
              外链
            </el-tag>
            <el-tag v-else-if="scope.row.menuType === 'M'" type="primary" size="small">
              目录
            </el-tag>
            <el-tag
              v-else-if="scope.row.menuType === 'C' && scope.row.isFrame === '0'"
              type="danger"
              size="small"
            >
              外链
            </el-tag>
            <el-tag v-else-if="scope.row.menuType === 'C'" type="success" size="small">
              菜单
            </el-tag>
            <el-tag v-else-if="scope.row.menuType === 'F'" type="warning" size="small">
              按钮
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="排序" width="200" align="center">
          <template #default="scope">
            <el-input-number
              v-model="scope.row.orderNum"
              class="menu-order-input"
              controls-position="right"
              :min="0"
              size="small"
            />
          </template>
        </el-table-column>
        <el-table-column
          label="权限标识"
          prop="perms"
          :show-overflow-tooltip="true"
        />
        <el-table-column
          label="组件路径"
          prop="component"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="状态" width="80" align="center" prop="status">
          <template #default="scope">
            <DictTag :options="dict.sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column
          label="操作"
          align="center"
          width="200"
          class-name="small-padding fixed-width"
        >
          <template #default="scope">
            <el-button
              v-hasPermi="['system:menu:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['system:menu:add']"
              link
              type="primary"
              size="small"
              :icon="Plus"
              @click="handleAdd(scope.row)"
            >
              新增
            </el-button>
            <el-button
              v-hasPermi="['system:menu:remove']"
              link
              type="danger"
              size="small"
              :icon="Trash2"
              @click="handleDelete(scope.row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </AppCard>

    <!-- 添加或修改菜单对话框 -->
    <el-dialog
      v-model="open"
      :title="title"
      width="680px"
      append-to-body
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="20">
          <el-col :span="24">
            <el-form-item label="上级菜单" prop="parentId">
              <TreeSelect
                v-model="form.parentId"
                :options="menuOptions"
                :normalizer="normalizer"
                :show-count="true"
                placeholder="选择上级菜单"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="菜单类型" prop="menuType">
              <el-radio-group v-model="form.menuType">
                <el-radio value="M">目录</el-radio>
                <el-radio value="C">菜单</el-radio>
                <el-radio value="F">按钮</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'F'" :span="24">
            <el-form-item label="菜单图标" prop="icon">
              <el-popover
                placement="bottom-start"
                :width="460"
                trigger="click"
                @show="handleIconPopoverShow"
              >
                <template #reference>
                  <el-input
                    v-model="form.icon"
                    placeholder="点击选择图标"
                    readonly
                  >
                    <template #prefix>
                      <SvgIcon v-if="form.icon" :icon-class="form.icon" :size="18" />
                      <Search v-else :size="14" />
                    </template>
                  </el-input>
                </template>
                <IconSelect
                  ref="iconSelectRef"
                  :active-icon="form.icon"
                  @selected="selected"
                />
              </el-popover>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单名称" prop="menuName">
              <el-input v-model="form.menuName" placeholder="请输入菜单名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="显示排序" prop="orderNum">
              <el-input-number
                v-model="form.orderNum"
                controls-position="right"
                :min="0"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item prop="isFrame">
              <template #label>
                <span class="menu-form-label">
                  <el-tooltip :content="labelTips.isFrame" placement="top">
                    <CircleHelp :size="14" class="menu-form-label__icon" />
                  </el-tooltip>
                  <span>是否外链</span>
                </span>
              </template>
              <el-radio-group v-model="form.isFrame">
                <el-radio value="0">是</el-radio>
                <el-radio value="1">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item prop="path">
              <template #label>
                <span class="menu-form-label">
                  <el-tooltip :content="labelTips.path" placement="top">
                    <CircleHelp :size="14" class="menu-form-label__icon" />
                  </el-tooltip>
                  <span>路由地址</span>
                </span>
              </template>
              <el-input v-model="form.path" placeholder="请输入路由地址" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType === 'C'" :span="12">
            <el-form-item prop="component">
              <template #label>
                <span class="menu-form-label">
                  <el-tooltip :content="labelTips.component" placement="top">
                    <CircleHelp :size="14" class="menu-form-label__icon" />
                  </el-tooltip>
                  <span>组件路径</span>
                </span>
              </template>
              <el-input v-model="form.component" placeholder="请输入组件路径" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'M'" :span="12">
            <el-form-item prop="perms">
              <template #label>
                <span class="menu-form-label">
                  <el-tooltip :content="labelTips.perms" placement="top">
                    <CircleHelp :size="14" class="menu-form-label__icon" />
                  </el-tooltip>
                  <span>权限字符</span>
                </span>
              </template>
              <el-input
                v-model="form.perms"
                placeholder="请输入权限标识"
                maxlength="100"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType === 'C'" :span="12">
            <el-form-item prop="routeName">
              <template #label>
                <span class="menu-form-label">
                  <el-tooltip :content="labelTips.routeName" placement="top">
                    <CircleHelp :size="14" class="menu-form-label__icon" />
                  </el-tooltip>
                  <span>路由名称</span>
                </span>
              </template>
              <el-input v-model="form.routeName" placeholder="请输入路由名称" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType === 'C'" :span="12">
            <el-form-item prop="query">
              <template #label>
                <span class="menu-form-label">
                  <el-tooltip :content="labelTips.query" placement="top">
                    <CircleHelp :size="14" class="menu-form-label__icon" />
                  </el-tooltip>
                  <span>路由参数</span>
                </span>
              </template>
              <el-input
                v-model="form.query"
                placeholder="请输入路由参数"
                maxlength="255"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType === 'C'" :span="12">
            <el-form-item prop="isCache">
              <template #label>
                <span class="menu-form-label">
                  <el-tooltip :content="labelTips.isCache" placement="top">
                    <CircleHelp :size="14" class="menu-form-label__icon" />
                  </el-tooltip>
                  <span>是否缓存</span>
                </span>
              </template>
              <el-radio-group v-model="form.isCache">
                <el-radio value="0">缓存</el-radio>
                <el-radio value="1">不缓存</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item prop="visible">
              <template #label>
                <span class="menu-form-label">
                  <el-tooltip :content="labelTips.visible" placement="top">
                    <CircleHelp :size="14" class="menu-form-label__icon" />
                  </el-tooltip>
                  <span>显示状态</span>
                </span>
              </template>
              <el-radio-group v-model="form.visible">
                <el-radio
                  v-for="item in dict.sys_show_hide"
                  :key="item.value"
                  :value="item.value"
                >
                  {{ item.label }}
                </el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item prop="status">
              <template #label>
                <span class="menu-form-label">
                  <el-tooltip :content="labelTips.status" placement="top">
                    <CircleHelp :size="14" class="menu-form-label__icon" />
                  </el-tooltip>
                  <span>菜单状态</span>
                </span>
              </template>
              <el-radio-group v-model="form.status">
                <el-radio
                  v-for="item in dict.sys_normal_disable"
                  :key="item.value"
                  :value="item.value"
                >
                  {{ item.label }}
                </el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="primary" size="sm" :loading="submitting" @click="submitForm">
            确 定
          </AppButton>
          <AppButton variant="secondary" size="sm" @click="cancel">取 消</AppButton>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.menu-page {
  min-width: 0;
}

.menu-query-form {
  display: flex;
  flex-wrap: wrap;
  gap: 12px var(--spacing-gap);
  align-items: center;
  width: 100%;

  :deep(.el-form-item) {
    margin-right: 0;
    margin-bottom: 0;
  }

  :deep(.el-form-item__label) {
    color: var(--color-text-secondary);
  }
}

.query-field {
  width: 200px;
}

.query-field--select {
  width: 180px;
}

.query-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.query-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  padding-top: 14px;
  margin-top: 14px;
  border-top: 1px solid var(--color-border-subtle);
}

.query-toolbar__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.menu-page__table {
  min-width: 0;
}

.menu-name-text {
  margin-left: 5px;
}

.menu-order-input {
  width: 88px;

  :deep(.el-input__wrapper) {
    padding: 0 6px;
  }
}

.menu-form-label {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  white-space: nowrap;
}

.menu-form-label__icon {
  color: var(--color-text-secondary);
  cursor: help;
}

.dialog-footer {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}

@media (max-width: 768px) {
  .menu-query-form {
    gap: 10px;

    :deep(.el-form-item) {
      width: 100%;
    }

    :deep(.el-form-item__content) {
      flex: 1;
      min-width: 0;
    }
  }

  .query-field,
  .query-field--select {
    width: 100%;
  }

  .query-toolbar {
    justify-content: flex-start;
  }
}
</style>
