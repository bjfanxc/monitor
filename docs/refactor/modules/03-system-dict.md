# 业务模块迁移报告 03：系统管理 - 字典管理

- 迁移日期：2026-12-16
- 原页面：
  - `monitor-ui/src/views/system/dict/index.vue`（字典类型列表，Vue2 + Element UI）
  - `monitor-ui/src/views/system/dict/detail.vue`（字典数据抽屉）
  - `monitor-ui/src/views/system/dict/data.vue`（字典数据管理）
- 新页面：
  - `frontend-v3/src/views/system/dict/index.vue`
  - `frontend-v3/src/views/system/dict/detail.vue`
  - `frontend-v3/src/views/system/dict/data.vue`
- 路由：
  - 后端菜单 `component: "system/dict/index"` → `/system/dict`
  - 前端动态路由 `system/dict-data/index/:dictId` → `/system/dict-data/index/:dictId`
- 状态：**已完成本模块迁移与自动化浏览器验证，等待确认后继续下一个模块**

---

## 一、修改文件清单

| 文件 | 操作 | 说明 |
| --- | --- | --- |
| `frontend-v3/src/api/system/dict/type.ts` | 新建 | 字典类型 API 与类型定义（`listType/getType/addType/updateType/delType/refreshCache/optionselect`），接口路径/方法/参数与原 `api/system/dict/type.js` 一致 |
| `frontend-v3/src/api/system/dict/data.ts` | 修改 | `DictDataResponse` 补充 `rows/total` 类型；`getData`/`delData` 参数类型扩展支持数组（批量删除）；函数路径与方法保持不变，兼容既有 `useDict` 调用 |
| `frontend-v3/src/views/system/dict/index.vue` | 新建 | 字典类型管理页面完整迁移（查询、增删改、导出、刷新缓存、抽屉查看、跳转字典数据） |
| `frontend-v3/src/views/system/dict/detail.vue` | 新建 | 字典数据抽屉组件迁移（标题、统计卡片、条目列表、标签样式、关闭） |
| `frontend-v3/src/views/system/dict/data.vue` | 新建 | 字典数据管理页面完整迁移（按 `dictId` 初始化、类型下拉、增删改、导出、关闭返回） |
| `docs/refactor/modules/03-system-dict.md` | 新建 | 本迁移报告 |

未修改后端接口、未新增/升级依赖、未改动路由与权限架构、未影响其他业务页面。

---

## 二、核心实现说明

### 1. API 层

#### `src/api/system/dict/type.ts`（新建）

| 函数 | 接口 | 方法 | 参数 |
| --- | --- | --- | --- |
| `listType` | `/system/dict/type/list` | GET | `params: query` |
| `getType` | `/system/dict/type/{dictId}` | GET | 路径参数 |
| `addType` | `/system/dict/type` | POST | `data` |
| `updateType` | `/system/dict/type` | PUT | `data` |
| `delType` | `/system/dict/type/{dictId}` | DELETE | 逗号拼接 ids |
| `refreshCache` | `/system/dict/type/refreshCache` | DELETE | 无 |
| `optionselect` | `/system/dict/type/optionselect` | GET | 返回字典类型选项 |

#### `src/api/system/dict/data.ts`（修改）

- 新增函数未变：`listData/getData/getDicts/addData/updateData/delData` 路径与方法全部保持原样。
- `DictDataResponse` 增加 `rows?: DictRawData[]`、`total?: number`，匹配列表接口实际返回结构。
- `getData(dictCode)` 返回类型明确为 `Promise<ApiResponse<DictRawData>>`，参数支持 `number | string | Array<number | string>`。
- `delData(dictCode)` 参数扩展为 `number | string | Array<number | string>`，与若依单条/批量删除的 URL 逗号拼接约定一致。

### 2. 字典类型页（`views/system/dict/index.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 查询条件 | 字典名称 `dictName`、字典类型 `dictType`、状态 `status`（字典 `sys_normal_disable`）、创建日期范围 `dateRange` | 完全一致（`el-date-picker` `value-format` 适配为 `YYYY-MM-DD`） | 一致 |
| 表格列 | selection、字典编号 `dictId`、字典名称（tooltip）、字典类型（可点击打开抽屉）、状态（DictTag）、备注（tooltip）、创建时间（parseTime，宽 180）、操作 | 完全一致 | 一致 |
| 工具栏操作 | 新增、修改、删除、导出、刷新缓存、RightToolbar（显隐搜索/刷新） | 完全一致 | 一致 |
| 新增/修改弹窗 | 字典名称 `dictName`、字典类型 `dictType`（带说明 tooltip、`maxlength=100`）、状态单选、备注；标题“添加字典类型/修改字典类型” | 完全一致，默认 `status = '0'` | 一致 |
| 表单校验 | `dictName`/`dictType` required + blur，文案“字典名称不能为空/字典类型不能为空” | 完全一致 | 一致 |
| 删除 | 单条/批量，确认文案 `是否确认删除字典编号为"${dictIds}"的数据项？` | 完全一致 | 一致 |
| 导出 | `download('system/dict/type/export', {...queryParams}, 'type_' + 时间戳 + '.xlsx')` | 完全一致 | 一致 |
| 刷新缓存 | 调 `refreshCache()`，成功后提示“刷新成功”，并执行 `$store.dispatch('dict/cleanDict')` | 调 `refreshCache()`，提示“刷新成功”，并执行 `useDictStore().cleanDict()` | 一致 |
| 字典类型抽屉 | 点击 `dictType` 链接打开 `detail.vue` 抽屉 | 完全一致（`v-model:visible` 双向绑定） | 一致 |
| 列表跳转 | 点击“列表” → `$tab.openPage('字典数据', '/system/dict-data/index/' + row.dictId)` | 使用 `tab.openPage` 默认导出，路由与参数完全一致 | 一致 |
| 权限控制 | `system:dict:add/edit/remove/export` | 完全一致（`v-hasPermi`） | 一致 |
| 分页 | `Pagination`，`pageNum/pageSize/total` | 完全一致 | 一致 |

### 3. 字典数据抽屉（`views/system/dict/detail.vue`）

- 对应原 `detail.vue`：`el-drawer` 右侧 700px、`append-to-body`。
- 打开时按 `row.dictType` 请求 `listData({ dictType, pageSize: 100, pageNum: 1 })`，读取 `rows`。
- 保留原统计卡片（共计条目/正常/停用，停用为 0 时不显示第三列）与条目卡片（标签、键值、状态）。
- 标签按 `listClass` 映射 Element Plus tag 类型，`default` 或空值以纯文本展示；状态 `0` 正常 / 其他停用。
- 深色样式使用设计系统 CSS 变量并提供兜底色值，适配 Dark SaaS 主题。

### 4. 字典数据页（`views/system/dict/data.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 初始化 | `created` 读取 `$route.params.dictId`，`getType(dictId)` 获取当前 `dictType` 作为查询条件与重置默认值，同时加载类型选项 | `onMounted` 读取 `route.params.dictId`，`getDictType(dictId)` 设置 `queryParams.dictType` 与 `defaultDictType`，并调用 `getDictOptionselect()` | 一致 |
| 查询条件 | 字典名称（类型下拉，来自 `optionselect`）、字典标签、状态（字典 `sys_normal_disable`） | 完全一致 | 一致 |
| 表格列 | selection、字典编码、字典标签（默认样式纯文本，其余 `el-tag` 按 `listClass`/`cssClass` 渲染）、字典键值、字典排序、状态（DictTag）、备注（tooltip）、创建时间（parseTime）、操作 | 完全一致 | 一致 |
| 工具栏操作 | 新增、修改、删除、导出、关闭、RightToolbar | 完全一致；“关闭”调用 `tab.closeOpenPage({ path: '/system/dict' })` | 一致 |
| 新增/修改弹窗 | 字典类型（禁用回显）、数据标签、数据键值、样式属性 `cssClass`、显示排序（`el-input-number` `min=0`）、回显样式（默认/主要/成功/信息/警告/危险，显示 `label(value)`）、状态单选、备注；标题“添加字典数据/修改字典数据” | 完全一致，默认 `listClass = 'default'`、`dictSort = 0`、`status = '0'`；新增时 `form.dictType = queryParams.dictType` | 一致 |
| 表单校验 | `dictLabel`/`dictValue`/`dictSort` required + blur，文案与原页面一致 | 完全一致 | 一致 |
| 提交后缓存失效 | 新增/修改成功后 `$store.dispatch('dict/removeDict', queryParams.dictType)` | `useDictStore().removeDict(queryParams.dictType)`，提示“新增成功/修改成功”并刷新列表 | 一致 |
| 重置 | `resetForm` 后 `queryParams.dictType = defaultDictType` 再查询 | 完全一致 | 一致 |
| 删除 | 单条/批量，确认文案 `是否确认删除字典编码为"${dictCodes}"的数据项？`，成功后提示“删除成功”并移除字典缓存 | 完全一致 | 一致 |
| 导出 | `download('system/dict/data/export', {...queryParams}, 'data_' + 时间戳 + '.xlsx')` | 完全一致 | 一致 |
| 权限控制 | `system:dict:add/edit/remove/export` | 完全一致（`v-hasPermi`），关闭按钮保持无权限限制 | 一致 |
| 分页 | `Pagination`，`pageNum/pageSize/total` | 完全一致 | 一致 |

### 5. Vue3 / Element Plus 适配差异（均为语义等价修正，不改业务规则）

1. **弹窗显隐**：`:visible.sync` → `v-model`（`el-dialog`、`el-drawer`）。
2. **插槽语法**：`slot-scope="scope"` → `#default="scope"`，弹窗底部 `slot="footer"` → `<template #footer>`。
3. **按钮样式**：行内 `type="text"` → `link`；统一使用 `AppButton` 承载工具栏与弹窗按钮，保留原有权限指令与禁用逻辑。
4. **表单校验**：改为 `await formRef.value.validate()`，捕获失败后直接返回。
5. **重置逻辑**：使用重建默认表单对象 + `nextTick(() => formRef.value?.clearValidate())`，避免多次编辑后校验状态残留。
6. **单选框**：`el-radio :label` → `:value`。
7. **路由与缓存工具**：`$tab` → `@/utils/tab` 默认导出；`$store.dispatch('dict/...')` → `useDictStore()`。
8. **字典加载**：原 `dicts: ['sys_normal_disable']` 混入 → `onMounted` 中 `useDict('sys_normal_disable')` 写入本地响应式字典数组。
9. **图标**：Element UI 字体图标 → `lucide-vue-next` 组件图标（`Plus/Pencil/Trash2/Download/Search/RefreshCw/X/Loader2/FileText`）。
10. **日期格式**：`el-date-picker` 的 `value-format` 由 `yyyy-MM-dd` 调整为 Element Plus 的 `YYYY-MM-DD`，提交值格式不变。

---

## 三、测试与验证结果

### 1. 静态检查与构建（已实际执行，均通过）

在 `frontend-v3` 目录执行：

| 命令 | 结果 |
| --- | --- |
| `npm run type-check` | 通过（exit 0） |
| `npm run lint` | 通过（exit 0） |
| `npm run build` | 通过（exit 0） |

修复记录：

- `data.vue` 中 `el-option :value` 绑定 `SysDictType.dictType`（可选属性）导致 `vue-tsc` 类型报错，已改为 `item.dictType ?? ''`。
- `resolveTagType` 返回类型收敛为 `TagProps['type']`（回退 `'primary'`），满足 `el-tag` 类型约束。

### 2. 浏览器端到端验证（已实际执行，34/34 通过）

验证方式：临时目录启动 Node mock 后端（端口 18099，按原若依接口返回结构模拟）+ `VITE_PROXY_TARGET` 指向 mock 的 Vite dev server（端口 5180）+ 无头 Chrome（CDP），注入 mock `Admin-Token` 后真实驱动页面交互；验证完毕已终止进程并清理临时脚本与浏览器配置目录。

覆盖项（全部通过）：

- **字典类型页**
  - 标题与首屏数据渲染（用户性别/系统开关）、深色背景 `rgb(32, 33, 42)`、1440 视口无横向溢出。
  - 首屏请求 `GET /system/dict/type/list?pageNum=1&pageSize=10` 与 `GET /system/dict/data/type/sys_normal_disable`。
  - 新增：空提交触发“字典名称不能为空/字典类型不能为空”；填写后 `POST /system/dict/type`，请求体字段与默认值正确，列表刷新为 3 条，提示“新增成功”。
  - 修改：行内修改回显详情，修改后 `PUT /system/dict/type`，提示“修改成功”。
  - 抽屉：点击字典类型链接打开抽屉，标题含字典名称与类型，3 条数据项渲染，统计卡片为 `3/2/1`；请求 `GET /system/dict/data/list` 带 `dictType=sys_user_sex&pageSize=100&pageNum=1`；抽屉可正常关闭。
  - 刷新缓存：`DELETE /system/dict/type/refreshCache`，提示“刷新成功”。
  - 导出：发起 `POST /system/dict/type/export`，表单参数含 `pageNum=1`。
- **字典数据页**
  - 点击“列表”跳转 `/system/dict-data/index/1`，读取路由 `dictId` 后请求 `GET /system/dict/type/1`、`GET /system/dict/type/optionselect`、`GET /system/dict/data/list?dictType=sys_user_sex...`，列表渲染 3 条。
  - 深色背景生效、1440 视口无横向溢出。
  - 新增：弹窗字典类型禁用回显 `sys_user_sex`；空提交触发“数据标签不能为空/数据键值不能为空”；提交 `POST /system/dict/data`，默认 `listClass=default`、`dictSort=0`、`status=0`，提示“新增成功”，列表更新为 4 条。
  - 修改：回显“男”，修改后 `PUT /system/dict/data`（`dictCode=1`，`dictLabel=男性`），提示“修改成功”。
  - 查询/重置：按字典标签筛选得到 1 条；重置后恢复默认 `dictType=sys_user_sex` 且清空 `dictLabel`，列表回到 4 条。
  - 删除：确认文案与批量/单条编码拼接一致（`是否确认删除字典编码为"6"的数据项？`），确认后 `DELETE /system/dict/data/6`，提示“删除成功”，列表回到 3 条。
  - 导出：`POST /system/dict/data/export`，参数含 `pageNum=1&pageSize=10&dictType=sys_user_sex`。
  - 关闭：点击“关闭”返回 `/system/dict` 并重新加载字典类型列表。
  - 全流程无 `console.error`、无未捕获异常、无 4xx/5xx 接口响应。

> 说明：以上浏览器验证基于本地 mock 后端，验证了页面交互、请求路径/方法/参数/请求体、文案与基础样式；**未连接真实后端联调**。

---

## 四、遗留问题与未验证项

1. **真实后端未联调**：当前仅通过 mock 按原若依返回结构验证，真实环境中的权限菜单下发、数据量分页、导出文件内容需联调确认。
2. **导出文件内容未验证**：浏览器验证仅确认导出请求已发起且参数正确；mock 返回占位内容，实际 Excel 文件生成与下载内容依赖真实后端。
3. **Pinia 字典缓存失效未做运行时断言**：`removeDict`/`cleanDict` 调用路径已按原逻辑接入（与 `useDictStore` 实现核对），但浏览器自动化中未直接读取 Pinia 内部状态断言缓存已清除。
4. **移动端小屏人工回归未执行**：已编写 768px 以下查询区/工具栏响应式样式，但自动化仅在 1440×900 视口验证。
5. **既有全局问题沿用**：Element Plus 未配置中文 locale，分页控件仍显示英文（`Total / page / Go to`）；此项为全局配置问题，非本模块引入，未在本模块中擅自修改。
6. **抽屉样式细节**：抽屉卡片沿用原 Vue2 设计结构并适配深色变量，未做像素级视觉稿对照。

---

## 五、下一步

字典管理模块迁移已完成并验证。请确认是否继续迁移下一个系统管理模块（按既定流程：逐模块迁移 → 静态检查 → 浏览器验证 → 输出模块报告 → 等待确认）。
