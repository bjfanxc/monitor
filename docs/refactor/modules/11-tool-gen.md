# 11 工具模块 - 代码生成（Gen）

## 范围

迁移 Vue2 代码生成模块全部页面与接口：表列表、表导入、建表、编辑表（基本信息 / 字段信息 / 生成信息）、代码预览。

## 修改文件清单

- `frontend-v3/src/api/tool/gen.ts`（新增）：代码生成全部接口封装
- `frontend-v3/src/views/tool/gen/index.vue`（新增）
- `frontend-v3/src/views/tool/gen/editTable.vue`（新增）
- `frontend-v3/src/views/tool/gen/importTable.vue`（新增）
- `frontend-v3/src/views/tool/gen/createTable.vue`（新增）
- `frontend-v3/src/views/tool/gen/basicInfoForm.vue`（新增）
- `frontend-v3/src/views/tool/gen/genInfoForm.vue`（新增）
- `frontend-v3/package.json` / `package-lock.json`：新增 `highlight.js`（代码预览高亮，已获授权）
- 复用但未修改：`src/components/RightToolbar/index.vue`、`src/components/Pagination`、`src/utils/request.ts`（`download`）、`src/composables/useDict.ts`、`DictTag`、`AppPageHeader`/`AppCard`/`AppButton`

## 核心实现说明

- `api/tool/gen.ts`：封装表列表 `GET /tool/gen/list`、表信息 `GET /tool/gen/{tableId}`、库表列表 `GET /tool/gen/db/list`、导入表 `POST /tool/gen/importTable`、新增/修改 `POST|PUT /tool/gen`、删除 `DELETE /tool/gen/{tableIds}`、预览 `GET /tool/gen/preview/{tableId}`、下载 `GET /tool/gen/download/{tableName}`、同步 `GET /tool/gen/syncdb/{tableName}`、批量生成 `GET /tool/gen/batchGenCode` 等接口，统一使用 v3 `request` 与 `ApiResponse`/`PageResult` 类型。
- `index.vue`：查询表单 + 分页表格；支持多选、修改、删除、同步、代码预览、导入、建表、批量生成/下载；代码预览弹窗按模板文件分 tab 展示，使用 `highlight.js` 做语法高亮。
- `importTable.vue`：加载数据库表列表，支持表名前缀/注释筛选、多选导入，导入后刷新列表。
- `createTable.vue`：通过表单配置表名、表注释、字段列表生成建表 SQL 并提交创建。
- `editTable.vue` + 三个子表单组件：
  - `basicInfoForm.vue`：表基本信息（表名、注释、实体类名等）。
  - 字段信息：可编辑列配置（字段名、类型、Java/TS 类型、主键/自增、查询/列表/表单显示条件、字典类型、控件类型等）。
  - `genInfoForm.vue`：生成信息（模板类型、包路径、模块名、业务名、功能名、作者、上级菜单、字典等），使用 `useDict` 加载字典，`TreeSelect` 选择上级菜单。
- 修复点：
  - `genInfoForm.vue` 中 `const form = computed<GenTable>(() => form.value)` 的自引用导致 TS7022/TS7024，已改为 `() => props.info`；`getModel()` 正常返回表单模型。
  - Vue2 的 `this.$refs`、`v-model` 修饰符与 Element UI API 已按 Vue3 + Element Plus 2.14 重写；事件/插槽使用 `#default`、`v-model:xxx`。

## 测试结果

- 已实测：
  - `npm run type-check` 通过（包含本次修复的 `genInfoForm.vue`）。
  - `npm run lint` 无 error；`genInfoForm.vue` 中代码预览的 `v-html` 为有意高亮渲染，保留 ESLint warning。
  - `npm run build` 通过。
  - 浏览器 E2E（dist + mock 后端）：
    - `/tool/gen`、`/tool/gen` 编辑路由渲染正常，表格有数据、无运行时错误。
    - 点击行内“预览”打开“代码预览”弹窗，代码区域高亮内容长度 > 0，关闭正常。
    - 点击“导入”打开导入弹窗并加载数据库表列表（行数 > 0），关闭正常。
- 未验证：
  - 真实后端下的库表列表、表导入、建表 DDL、同步、批量生成与 `/download` 文件流下载。
  - 编辑页保存、字典下拉真实数据、菜单树真实数据、字段拖拽/批量编辑等细节交互。
  - 代码预览中多文件 tab 切换、不同模板分组的高亮效果（本地 mock 仅返回固定样例）。

## 遗留问题

- 真实下载文件名/内容类型依赖后端 `Content-Disposition`，当前 `utils/request` 的 `download` 已按 blob 实现，但未对接真实后端验证。
- 导入/编辑弹窗在窄屏下的表格横向滚动与列宽适配尚未做专项视觉验收。
