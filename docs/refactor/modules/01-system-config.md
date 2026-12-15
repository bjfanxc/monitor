# 业务模块迁移报告 01：系统管理 - 参数配置

- 迁移日期：2026-12-16
- 原页面：`monitor-ui/src/views/system/config/index.vue`（Vue2 + Element UI）
- 新页面：`frontend-v3/src/views/system/config/index.vue`（Vue3 + Element Plus + TypeScript）
- 路由：后端菜单 `component: "system/config"` → `frontend-v3/src/views/system/config/index.vue`
- 状态：**已完成本模块迁移与自动化浏览器验证，等待确认后继续下一个模块**

---

## 一、修改文件清单

| 文件 | 操作 | 说明 |
| --- | --- | --- |
| `frontend-v3/src/api/system/config.ts` | 修改 | 保留全部接口路径、HTTP 方法、参数与返回结构，补充 TypeScript 类型定义 |
| `frontend-v3/src/views/system/config/index.vue` | 新建 | 参数配置页面完整迁移 |
| `frontend-v3/src/styles/element-plus-overlays.scss` | 修改 | 弹窗增加 `max-width: calc(100vw - 32px)`，防止小屏横向溢出 |
| `docs/refactor/modules/01-system-config.md` | 新建 | 本迁移报告 |

未修改后端接口、未新增/升级依赖、未改动路由与权限架构。

---

## 二、核心实现说明

### 1. API 层（`src/api/system/config.ts`）

| 函数 | 接口 | 方法 | 参数 |
| --- | --- | --- | --- |
| `listConfig` | `/system/config/list` | GET | `params: query` |
| `getConfig` | `/system/config/{configId}` | GET | 路径参数 |
| `getConfigKey` | `/system/config/configKey/{configKey}` | GET | 路径参数（保留） |
| `addConfig` | `/system/config` | POST | `data` |
| `updateConfig` | `/system/config` | PUT | `data` |
| `delConfig` | `/system/config/{configIds}` | DELETE | 逗号拼接 ids |
| `refreshCache` | `/system/config/refreshCache` | DELETE | 无 |

全部复用 `@/utils/request`，保持与原若依一致的 `res.data` 解包与错误处理。

### 2. 页面功能对照

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 查询条件：参数名称 `configName` | 输入框 | 输入框 | 一致 |
| 查询条件：参数键名 `configKey` | 输入框 | 输入框 | 一致 |
| 查询条件：系统内置 `configType` | 下拉，字典 `sys_yes_no` | 下拉，字典 `sys_yes_no` | 一致 |
| 查询条件：创建时间 `dateRange` | `daterange`，格式 `yyyy-MM-dd` | `daterange`，`value-format="YYYY-MM-DD"`，经 `addDateRange` 注入 `params.beginTime/endTime` | 一致 |
| 表格列 | selection、参数主键、参数名称、参数键名、参数键值、系统内置（DictTag）、备注、创建时间（parseTime）、操作 | 完全一致 | 一致 |
| 工具栏操作 | 新增、修改、删除、导出、刷新缓存、RightToolbar（显隐搜索/刷新） | 完全一致 | 一致 |
| 新增/修改弹窗 | 参数名称、参数键名、参数键值、系统内置（单选 Y/N）、备注 | 完全一致，默认 `configType = 'Y'` | 一致 |
| 表单校验 | 参数名称/参数键名/参数键值 required + blur | 完全一致 | 一致 |
| 详情回显 | `getConfig(configId)` 后回显 | 一致（`{...默认值, ...res.data}`） | 一致 |
| 删除 | 单条/批量，确认文案 `是否确认删除参数编号为"${ids}"的数据项？` | 完全一致 | 一致 |
| 导出 | `download('system/config/export', queryParams, 'config_' + 时间戳 + '.xlsx')` | 完全一致（POST form-urlencoded + blob，复用 `@/utils/request` 的 `download`） | 一致 |
| 刷新缓存 | `DELETE /system/config/refreshCache`，提示 `刷新成功` | 完全一致 | 一致 |
| 提示文案 | 新增成功 / 修改成功 / 删除成功 / 刷新成功 / 添加参数 / 修改参数 / 确 定 / 取 消 | 完全一致 | 一致 |
| 权限控制 | `system:config:add/edit/remove/export`，刷新缓存复用 `system:config:remove` | 完全一致（`v-hasPermi`） | 一致 |
| 分页 | `Pagination` 组件，`pageNum/pageSize/total` | 完全一致 | 一致 |

### 3. 适配 Vue3 / Element Plus 的实现差异（均为语义修正，不改业务规则）

1. **弹窗显隐**：`el-dialog` 使用 `v-model="open"`，并保留 `append-to-body`（Vue2 的 `:visible.sync` 在 Vue3 中不可用）。
2. **表单重置**：Element Plus 的 `resetFields()` 会恢复到首次挂载时的初值，多次编辑后可能产生回显污染。因此 `reset()` 采用重置数据对象 + `nextTick(() => formRef.value?.clearValidate())`，校验行为与原页一致。
3. **单选值绑定**：`el-radio` 使用 `:value="item.value"`，避免 Element Plus 2.x 中 `label` 作为值绑定的废弃告警。
4. **按钮语义**：表格行内操作按钮由 `type="text"` 改为 `link`，视觉由 Dark SaaS 样式统一接管。
5. **loading 指令**：显式 `import { vLoading } from 'element-plus'`（工程当前自动导入只覆盖组件，未覆盖指令）。
6. **事件大小写**：模板使用 `@query-table`（同时满足 ESLint `vue/v-on-event-hyphenation`，与 RightToolbar 的 `queryTable` emit 匹配）。
7. **查询区布局**：查询表单与工具栏分行，使用 `v-show="showSearch"` 仅隐藏查询表单；原 Vue2 页面在隐藏搜索时会把工具栏一起隐藏在查询卡片内，此处工具栏保持可见以便恢复搜索。
8. **字典加载**：`useDict('sys_yes_no')` 在 `onMounted` 中异步加载写入 reactive，避免 `<script setup>` 顶层 await（工程无 Suspense 包裹）。

### 4. 视觉规范（Dark SaaS Design System）

- 使用统一组件 `AppPageHeader`、`AppCard`、`AppButton`、`DictTag`、`Pagination`、`RightToolbar`。
- 页面背景深色（实测 body `rgb(32, 33, 42)`，卡片 `rgb(41, 43, 54)`），无白色残留。
- 查询区、表格区分别为深色卡片，查询条件等宽排列，工具栏有分隔线。
- 弹窗与表单统一暗色主题（全局 `element-plus-overlays.scss` 已覆盖）。
- 768px 以下查询/表单控件自适应 100% 宽度，页面无横向溢出；弹窗在 390px 视口下左右各留 16px 未超视口。

---

## 三、验证结果

### 1. 静态检查（实测）

| 命令 | 结果 |
| --- | --- |
| `npm run type-check`（`vue-tsc --noEmit`） | exit 0，通过 |
| `npm run lint` | exit 0，通过（0 error / 0 warning） |

### 2. 自动化浏览器验证（实测）

环境：临时 Node 脚本启动本机 mock 后端（127.0.0.1:8099，模拟 `/getInfo`、`/getRouters`、字典、参数配置 CRUD 与导出等真实接口协议）+ Vite dev（127.0.0.1:5180，代理至 mock）+ 无头 Chrome CDP；设置 `Admin-Token` Cookie 后直接访问 `/system/config`。验证脚本与临时目录验证后已清理。

结果：**38 项断言中 37 项通过，1 项失败**。

通过项（摘要）：

- 控制台：无 `console.error`、无未捕获异常、无 4xx/5xx（除 favicon 404，非本页问题）。
- 视觉：深色主题生效、无白底残留、表格文字对比度 8.61、移动端 390px 无横向溢出、弹窗未超视口。
- API：首屏请求 `GET /system/config/list?pageNum=1&pageSize=10`，字典请求 `GET /system/dict/data/type/sys_yes_no`。
- 数据：初始 12 条数据渲染 10 条、总数 12；字典标签正确显示“是/否”。
- 查询：按参数名称筛选（`configName=验证码`）返回 1 条；按系统内置筛选（`configType=N`）返回 6 条；重置清空条件并恢复默认列表。
- 分页：切至第 2 页请求 `pageNum=2` 返回 2 条。
- 选择与批量操作：未选中时修改/删除禁用；选中 2 条后修改禁用、删除可用；确认文案正确、请求 `DELETE /system/config/1,2`。
- 新增：空提交出现 3 条校验错误且不发请求；填写后 POST 请求体含 `configType:"Y"` 等字段并提示 `新增成功`。
- 编辑：正确回显（`configId=3`）；提交 PUT 请求体含 `configId=3`、`edited-value` 并提示 `修改成功`。
- 行内删除：确认后 `DELETE /system/config/3` 并提示 `删除成功`。
- 导出：`POST /system/config/export`，`application/x-www-form-urlencoded`，无错误提示。
- 刷新缓存：`DELETE /system/config/refreshCache`。
- 搜索区显隐：隐藏搜索后工具栏仍可见，恢复后查询表单重新显示。
- 权限：无任何 `system:config:*` 权限时新增/修改/删除/导出/刷新缓存按钮全部移除，搜索/重置按钮保留；恢复权限后按钮全部重现。

失败项（唯一）：

- **控制台无 warning 断言**。捕获到的 warning 均为工程既有、非本页产生的告警：
  - `[Vue Router warn]: No match found for location with path "/system/config"`：直接访问动态路由时 `/getRouters` 尚未注册路由产生的正常路由警告（工程路由架构现状）。
  - `[router] 未找到视图组件：system/user/authRole`、`system/role/authUser`、`system/dict/data`、`monitor/job/log`、`tool/gen/editTable`：mock `/getRouters` 返回了其余菜单，这些业务页面尚未迁移，`permission.ts` 的 `loadView` 按设计输出 `console.warn` 并回退 404 页。
- 本页面自身未产生任何控制台错误或警告。未修改权限/路由架构来屏蔽这些告警。

### 3. 尚未验证 / 未完成

1. **真实后端联调**：本次浏览器验证使用本地 mock 后端（协议与真实后端对齐），尚未连接真实若依后端进行端到端联调。真实环境中需额外确认：导出响应头文件名、刷新缓存的真实返回值、真实字典数据、以及有/无权限账号下的菜单下发。
2. **浏览器兼容性**：仅在无头 Chrome 验证，Edge/Firefox/Safari 及不同分辨率组合尚未在本模块阶段测试（将在最终交付测试阶段统一进行）。
3. **图片/文件相关**：参数配置页无文件上传、图片预览功能，无需验证。
4. **其他业务模块**：`system/user/authRole`、`system/role/authUser`、`system/dict/data`、`monitor/job/log`、`tool/gen/editTable` 等页面尚未迁移，其动态路由目前会回退到 404 并产生上述 `loadView` warning。

---

## 四、遗留问题

| 编号 | 问题 | 影响 | 计划 |
| --- | --- | --- | --- |
| 1 | 未迁移动态菜单页面触发 `loadView` console.warn 并回退 404 | 仅影响未迁移页面，不影响已迁移页面 | 随对应业务模块迁移逐个消除 |
| 2 | 直访动态路由产生一次 Vue Router "No match found" warning | 工程路由加载顺序现状，页面加载成功后正常 | 最终测试阶段评估是否在路由守卫中优化（不改变权限架构） |
| 3 | favicon 404 | 全局静态资源问题 | 最终工程检查阶段统一处理 |
| 4 | 真实后端端到端联调未执行 | 验证覆盖为 mock 协议级 | 最终交付测试阶段连接真实后端验证 |
| 5 | `docs/refactor/` 已存在 `08-app-layout.md`、`09-components-migration.md`，与最终阶段要求的 `08-test-report.md`、`09-migration-summary.md` 编号冲突 | 文档编号 | 最终交付阶段前与用户确认命名/编号方案 |

---

## 五、下一步

本模块迁移已完成并停止。请确认本报告后指定下一个要迁移的业务模块（建议顺序：岗位管理 → 字典管理 → 部门管理 → 菜单管理 → 角色管理 → 用户管理 → 日志管理 → 其他自定义业务模块，先简后繁）。
