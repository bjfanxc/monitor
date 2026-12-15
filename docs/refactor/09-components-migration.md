# 09 公共组件迁移（Vue2 → Vue3 + Element Plus）

本阶段以 `monitor-ui/src/components` 实际存在的公共组件为基准，迁移到 `frontend-v3/src/components`，统一使用 Vue 3 `<script setup lang="ts">` + Composition API + TypeScript Props/Emits + Element Plus，并保留原调用方式、接口参数、业务校验与交互行为。

## 一、迁移原则

1. 原 Vue2 Options API 全部改为 Vue3 Composition API（`<script setup lang="ts">`）。
2. Element UI 替换为 Element Plus，并处理事件签名、`v-model` 和插槽语法变化。
3. 所有组件使用 TypeScript 定义 Props / Emits，并通过 `vue-tsc --noEmit` 严格类型检查。
4. 保留原组件名称与调用方式；对已移除依赖（`vue-treeselect`、`quill`、`sortablejs`）提供兼容适配层或等价实现。
5. 保留原接口参数、业务校验（文件大小/类型/数量、表单校验等）和交互行为；不删除无法理解的逻辑。
6. 本阶段未新增或升级任何依赖。

## 二、已迁移组件清单

| 原组件（monitor-ui/src/components） | 新组件（frontend-v3/src/components） | 状态 | 验证情况 |
| --- | --- | --- | --- |
| `Pagination/index.vue` | `Pagination/index.vue` | 已迁移 | 浏览器交互实测通过 |
| `RightToolbar/index.vue` | `RightToolbar/index.vue` | 已迁移 | 浏览器交互实测通过 |
| `DictTag/index.vue` | `DictTag/index.vue` | 已迁移 | 浏览器交互实测通过 |
| `ImagePreview/index.vue` | `ImagePreview/index.vue` | 已迁移 | 浏览器交互实测通过 |
| `ImageUpload/index.vue` | `ImageUpload/index.vue` | 已迁移 | 浏览器交互实测通过（上传/校验/进度/预览） |
| `FileUpload/index.vue` | `FileUpload/index.vue` | 已迁移（补充 `progress` 事件） | 浏览器交互实测通过（上传/大小/类型/进度） |
| `ExcelImportDialog/index.vue` | `ExcelImportDialog/index.vue` | 已迁移 | 浏览器交互实测通过（打开/类型校验/上传/结果提示/success） |
| `TreeSelect/index.vue` | `TreeSelect/index.vue` | 已迁移（`el-tree-select` 兼容 `vue-treeselect`） | 浏览器交互实测通过（展开/showCount/选择/change） |
| `Editor/index.vue` | `Editor/index.vue` | 已迁移（无 quill 依赖的兼容实现） | 浏览器交互实测通过（输入/事件同步） |
| `IconSelect/index.vue` | `IconSelect/index.vue` | 已迁移 | 浏览器交互实测通过（搜索/选择） |
| `TreePanel/index.vue` | `TreePanel/index.vue` | 已迁移 | 浏览器交互实测通过（点击/搜索过滤/事件） |
| `Crontab/*`（9 个文件） | `Crontab/index.vue` + `second/min/hour/day/month/week/year/result.vue` + `types.ts` | 已迁移 | 浏览器交互实测通过（解析/切换/确定/重置/取消） |
| `iFrame/index.vue` | `iFrame/index.vue` | 已迁移 | 浏览器交互实测通过 |
| `ParentView/index.vue` | `ParentView/index.vue` | 已迁移 | 类型检查/构建通过 |
| （v3 新增兼容层） | `SvgIcon/index.vue` | 新增 lucide 兼容适配层 | 浏览器渲染实测通过 |

> `SvgIcon` 用于兼容原项目 26 处 `<svg-icon icon-class="..." />` 用法，基于 `src/layout/utils/menuIcon.ts` 将原图标名映射到 `lucide-vue-next` 图标。对照原 `src/assets/icons/svg` 后补齐了 `enter`、`slider` 两个映射，原项目所有 svg 图标名均可解析。

### 表格 / 表单能力说明

原 Vue2 项目**不存在**独立的 `QueryForm` / `DataTable` 等重型表格、表单公共组件，实际使用方式为页面内 `el-form` + `el-table` 模板模式，配合以下公共组件与工具函数：

| 能力 | 承载方式（v3） |
| --- | --- |
| 查询表单 | `el-form`（inline / `label-width`）+ `AppSearch`（设计系统阶段） |
| 数据表格 | `el-table` / `el-table-column` |
| 多选 | `el-table-column type="selection"` + `el-table` 选择事件 |
| 排序 | `el-table-column sortable` / `sort-change` / 后端 `orderByColumn`、`isAsc` |
| 分页 | `Pagination` 组件 |
| 操作按钮 | `el-table` 操作列 + `el-button`（`link` / `AppButton`） |
| 列显隐 | `RightToolbar`（支持对象/数组 columns、localStorage 持久化） |
| 导出 | `utils/request.ts` 的 `download()`（复用原接口参数与 blob 下载逻辑） |
| 查询/刷新工具栏 | `RightToolbar`（`v-model:showSearch`、`@queryTable`） |
| 表单校验 | `el-form` + `rules` + `formRef.validate()` / `resetFields()` |
| 表单重置 | `utils/ruoyi.ts` 的 `resetForm()` |
| 新增和编辑 | `el-dialog` / `AppDialog` + `reset()` + `getUser()` 页面模式 |
| 日期范围 | `el-date-picker type="daterange"` + `utils/ruoyi.ts` 的 `addDateRange()` |
| 下拉选择 | `el-select` / `el-option` |
| 远程搜索 | `el-select filterable remote` + `remote-method` |
| 树形选择 | `TreeSelect` 组件 |
| 导入 | `ExcelImportDialog` 组件 |

因此本阶段未新建原项目不存在的重型表格/表单封装，避免改变原有页面调用方式与架构。

## 三、暂未迁移 / 替代组件清单

| 原组件 | 说明 |
| --- | --- |
| 地区选择器 | 原 Vue2 项目不存在独立通用地区选择组件，不适用，不迁移。 |
| `Breadcrumb` | 已由阶段 08 主框架 `layout/components/AppBreadcrumb.vue` 替代，不再单独迁移。 |
| `Hamburger` | 已由阶段 08 `layout/components/AppTopbar.vue` 侧栏折叠按钮替代。 |
| `HeaderSearch` | 已由阶段 08 顶栏能力替代（菜单搜索）。 |
| `ThemePicker` | 已由设计系统 `AppThemeToggle` / `AppSettings` 主题设置替代。 |
| `SizeSelect` | 已由阶段 08 `AppSettings` 布局尺寸配置替代。 |
| `Screenfull` | 原项目有组件，但 v3 主框架当前未内置全屏按钮；暂未单独迁移，如需恢复全屏交互将在主框架阶段补入。 |
| `PanThumb` | 原项目 0 处引用，头像展示由 `AppUserMenu` / `el-avatar` 承担，暂未单独迁移。 |
| `DictData/index.js` | 原项目 0 处引用；字典能力由 `composables/useDict.ts` + `DictTag` 承担，暂未单独迁移。 |
| `RuoYi/Doc`、`RuoYi/Git` | 原项目 0 处引用（若依外链文档/源码悬浮入口），暂未迁移。 |
| 数据统计卡片 | 原项目无公共统计卡片组件；复用设计系统阶段 `components/app/AppStatCard.vue`。 |
| 弹窗 | 通用弹窗直接使用 Element Plus `el-dialog` 或设计系统 `components/app/AppDialog.vue`，不重复封装。 |

## 四、API 变化说明

### 通用变化

- **调用方式**：保持模板标签与主要 props 名称不变；`v-model` 语法统一为 Vue3 规范（`v-model:xxx`），同时保留 `input` / `update:value` 兼容事件用于旧写法迁移。
- **事件**：原 `:visible.sync` / `.sync` 改为 `v-model`；组件自定义事件保留原名（如 `pagination`、`queryTable`、`selected`、`fill`、`hide`、`success`）。
- **插槽**：`slot="xxx"` / `slot-scope` 改为 `<template #xxx>`；Element Plus 组件插槽改名（如 `el-upload` 的 `tip` 插槽、`el-dialog` 的 `footer` 插槽）已在组件内部适配。
- **类型**：所有组件均导出/声明 TypeScript Props 与 Emits 类型；`TreePanel`、`RightToolbar` 等同时导出业务类型 `ToolbarColumn`、`CheckedInfo` 等。
- **加载与异常**：上传、导入、iframe 等统一维护 `loading/uploading` 状态；失败统一通过 `ElMessage` 给出错误提示，不再静默失败。

### 逐组件 API 变化

| 组件 | Props（保留/新增） | Emits / Expose | 关键变化 |
| --- | --- | --- | --- |
| `Pagination` | `total`、`page`、`limit`、`pageSizes`、`pagerCount`、`layout`、`background`、`autoScroll`、`hidden` | `update:page`、`update:limit`、`pagination({page,limit})` | Element UI `el-pagination` → Element Plus；保留自动滚动与 `hidden` 逻辑；使用 `v-model:page`、`v-model:limit`。 |
| `RightToolbar` | `showSearch`、`columns`（对象或数组）、`search`、`showColumnsType`、`gutter`、`storageKey` | `update:showSearch`、`queryTable` | `search` 控制搜索区显隐，`columns` 支持数组（修复原数组分支 key 错位，按 index 处理）；支持列显隐持久化。 |
| `DictTag` | `options`、`value`、`separator`、`showValue` | — | 兼容原 `dictLabel/dictValue/listClass` 与归一化 `label/value/tagType`；映射 Element Plus Tag 样式；支持数组值与分隔符。 |
| `ImagePreview` | `src`、`width`、`height` | — | 保留 `isExternal` 判断与原 `VITE_APP_BASE_API` 拼接规则；多图取第一张；错误状态使用 lucide `ImageOff` 与 `.image-slot` 兼容双插槽（`el-image` 2.14 错误插槽结构变化）。 |
| `ImageUpload` | `modelValue` / `value`、`action`、`data`、`limit`、`fileSize`、`fileType`、`isShowTip`、`disabled`、`drag` | `input`、`update:value`、`update:modelValue`、`progress({percent,filename,file})` | Element Plus `el-upload`；修复原上传失败时 `number` 未递减导致卡住的问题；无 `sortablejs` 依赖，使用原生 HTML5 拖拽 + MutationObserver 实现拖拽排序。 |
| `FileUpload` | 同 `ImageUpload` | 同 `ImageUpload`（新增 `progress`） | 保留文件大小/类型/数量校验与下载预览；新增 `progress` 事件上报上传进度（`percent` 取整）。 |
| `ExcelImportDialog` | `title`、`action`、`templateAction`、`templateFileName`、`updateSupportLabel`、`width` | `success`、`progress({percent,filename})`；`defineExpose({ open, reset })` | 保留 xls/xlsx 类型校验、是否更新已有数据勾选、模板下载、结果 HTML 弹窗；`before-upload` 与 `on-change` 校验逻辑保持原行为。 |
| `TreeSelect` | `modelValue` / `value`、`options`、`normalizer`、`props`、`placeholder`、`clearable`、`disabled`、`disableBranchNodes`、`showCount`、`searchable`、`checkStrictly`、`multiple`、`defaultExpandAll` | `input`、`update:value`、`update:modelValue`、`change` | 使用 Element Plus `el-tree-select` 实现原 `@riophae/vue-treeselect` 兼容：支持 `normalizer`、字段映射 `props`、`showCount`、`disableBranchNodes`、`checkStrictly`；默认折叠与原 `vue-treeselect` 一致（`defaultExpandAll: false`）。 |
| `Editor` | `value` / `modelValue`、`height`、`minHeight`、`readOnly`、`fileSize`、`type`（`url` / `base64`） | `input`、`update:modelValue`、`on-change({html,text,quill})`、`on-text-change`、`on-selection-change({index,length})`、`on-editor-change` | 项目无 quill 依赖：以 `contenteditable` + `execCommand` 兼容实现工具栏与编辑行为，`quill` 为轻量适配对象；保留 props、事件、校验、图片上传（大小限制与 url/base64 模式）逻辑。 |
| `IconSelect` | `activeIcon` | `selected(name)`；`defineExpose({ reset })` | 图标列表来自 `menuIconNames`（覆盖原 svg 图标名并映射 lucide），保留搜索过滤、点击后关闭、空状态（新增“暂无匹配图标”）。 |
| `SvgIcon` | `iconClass`、`className`、`color`、`size` | — | 新增 lucide 兼容层：`resolveMenuIcon(iconClass)` 解析图标，支持颜色/大小/类名；替代原 webpack svg sprite。 |
| `TreePanel` | `data`、`props`、`label`、`emptyText`、`expandAll`、`filterable`、`searchPlaceholder` 等原 props | `node-click(data,node,event)`、`check(data,{checkedKeys,checkedNodes,halfCheckedKeys,halfCheckedNodes})`、`node-expand(data,node,nodeInstance)`、`node-collapse(data,node,nodeInstance)` | `el-tree` 迁移；`node-click` 事件第三参取 Element Plus 第 4 参 `MouseEvent`；`node-expand/node-collapse` 第三参为 Element Plus 的 `nodeInstance`；搜索过滤保持原逻辑，`filter-node-method` 过滤后父节点仅在有匹配子节点时可见；`treeProps` 内部通过 `TreeOptionProps` 适配 class 字段类型差异。 |
| `Crontab`（含 7 个子组件 + result） | `expression`、`hideComponent` | `hide`、`fill(value)` | Options API → `<script setup>`；子组件状态由 `$refs` 直接操作 data 改为 `defineExpose` 暴露可写 ref（父组件统一映射），保留原交叉联动（小时→分/秒、日↔周等）与表达式解析/计算算法；原把字符串赋给 number 字段的写法统一 `Number()` 解析并带默认值兜底；重置后因原“小时→分/秒”联动实际结果为 `0 0 * * * ?`（与原 Vue2 组件行为一致）。 |
| `iFrame` | `src` | — | 修复原高度拼接 `"px;"` 的写法；保留 loading 状态与窗口 resize 监听、卸载清理定时器/监听。 |
| `ParentView` | — | — | 改为 `<RouterView />`，保留组件名便于路由占位兼容。 |

## 五、组件使用示例

### 1. Pagination + RightToolbar

```vue
<right-toolbar
  v-model:showSearch="showSearch"
  :columns="columns"
  storage-key="user-table-columns"
  @query-table="getList"
/>

<el-table :data="list" @selection-change="handleSelectionChange">
  <el-table-column type="selection" width="55" align="center" />
  <el-table-column v-if="columns.name.visible" label="用户名称" prop="userName" sortable />
</el-table>

<pagination
  v-model:page="queryParams.pageNum"
  v-model:limit="queryParams.pageSize"
  :total="total"
  @pagination="getList"
/>
```

### 2. DictTag

```vue
<dict-tag :options="statusOptions" :value="row.status" />
```

### 3. ImageUpload / FileUpload

```vue
<image-upload v-model="form.avatar" :limit="1" :file-size="5" :file-type="['png', 'jpg']" />
<file-upload v-model="form.attachment" :limit="3" :file-size="20" @progress="onProgress" />
```

### 4. ImagePreview

```vue
<image-preview :src="row.imageUrl" :width="60" :height="60" />
```

### 5. ExcelImportDialog

```vue
<excel-import-dialog
  ref="importRef"
  title="用户导入"
  action="/system/user/importData"
  template-action="/system/user/importTemplate"
  template-file-name="用户数据模板"
  update-support-label="是否更新已经存在的用户数据"
  @success="getList"
/>
```

### 6. TreeSelect

```vue
<tree-select
  v-model="form.deptId"
  :options="deptOptions"
  :props="{ value: 'id', label: 'label', children: 'children' }"
  :show-count="true"
  placeholder="请选择归属部门"
  @change="handleDeptChange"
/>
```

### 7. Editor

```vue
<editor v-model="form.content" :height="300" :file-size="5" type="url" @on-change="handleChange" />
```

### 8. IconSelect + SvgIcon

```vue
<el-input v-model="form.icon">
  <template #prefix>
    <svg-icon :icon-class="form.icon" />
  </template>
</el-input>
<el-popover placement="bottom-start" :width="500" trigger="click">
  <template #reference>
    <el-button>选择图标</el-button>
  </template>
  <icon-select :active-icon="form.icon" @selected="(name) => (form.icon = name)" />
</el-popover>
```

### 9. TreePanel

```vue
<tree-panel
  :data="deptTree"
  :props="{ label: 'label', children: 'children' }"
  label="部门名称"
  searchable
  @node-click="handleNodeClick"
/>
```

### 10. Crontab

```vue
<crontab :expression="form.cronExpression" @fill="handleCronFill" @hide="cronVisible = false" />
```

## 六、验证记录

### 已实测

- 临时测试页（验证后已删除）挂载 15 类组件，使用本地 mock 接口 + 无头 Chrome CDP 逐项交互断言，**36 项断言全部通过**：
  - Pagination：页码/每页条数切换、`pagination` 事件。
  - RightToolbar：刷新事件、搜索区显隐、列显隐下拉、取消勾选隐藏表格列。
  - DictTag：字典标签渲染、数组值/分隔符。
  - ImagePreview：图片渲染、错误插槽渲染。
  - ImageUpload：类型/大小校验、上传成功回填、进度事件、图片预览。
  - FileUpload：类型/大小校验、上传成功回填、进度事件。
  - ExcelImportDialog：打开、类型校验、上传成功、结果提示、`success` 事件。
  - TreeSelect：下拉展开、`showCount` 节点计数、展开子节点选择、`change` 事件。
  - TreePanel：节点点击、搜索过滤、搜索事件、节点点击事件。
  - Editor：内容输入同步、`on-change` 事件。
  - IconSelect：图标列表、搜索过滤、选择事件。
  - Crontab：表达式解析、标签切换、确定回填、重置（保留原联动）、取消隐藏。
  - SvgIcon：lucide 映射渲染。
  - iFrame：渲染。
  - 全流程无未捕获运行时异常。
- `npm run type-check`、`npm run lint`、`npm run build` 全部通过。

### 尚未浏览器实测

- `ImageUpload` / `FileUpload` 的拖拽排序（原生 HTML5 drag + MutationObserver）未纳入 CDP 自动化断言，仅代码与类型检查通过。
- `Editor` 富文本工具栏全部按钮、图片上传交互、剪贴板粘贴仅验证基础输入与事件，未逐按钮实测。
- `Crontab` 各标签页内所有复杂表达式组合（如年/周组合、`result` 计算结果明细）未穷举浏览器验证；核心解析/重置/确定/取消已实测。
- `web-hash` 以外的异常分支（如后端返回非 200 的导入/上传失败提示）通过代码审查确认，未逐一制造接口异常实测。

## 七、遗留问题

1. 原布局类组件 `Screenfull` 未迁移；如后续需要全屏功能，建议在主框架 `AppTopbar` 中补充并接入。
2. 原 `PanThumb`、`DictData`、`RuoYi/Doc`、`RuoYi/Git` 在原 Vue2 项目 0 处引用，未迁移；如后续确认有外部页面/文档使用，再按原逻辑补齐。
3. 地区选择器原项目不存在，无需迁移。
4. `Editor` 无 quill 依赖，采用兼容实现；若后续需要完整的富文本高级能力（表格、视频、协同等），需在允许引入依赖后重新评估（本阶段未新增依赖）。
5. 原 `ImageUpload` / `FileUpload` 拖拽排序、`Editor` 各工具栏按钮尚未做完整浏览器自动化测试，建议在业务页面接入时补充回归。
