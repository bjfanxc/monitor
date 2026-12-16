# 业务模块迁移报告 02：系统管理 - 岗位管理

- 迁移日期：2026-12-16
- 原页面：`monitor-ui/src/views/system/post/index.vue`（Vue2 + Element UI）
- 新页面：`frontend-v3/src/views/system/post/index.vue`（Vue3 + Element Plus + TypeScript）
- 路由：后端菜单 `component: "system/post"` → `frontend-v3/src/views/system/post/index.vue`
- 状态：**已完成本模块迁移与自动化浏览器验证，等待确认后继续下一个模块**

---

## 一、修改文件清单

| 文件 | 操作 | 说明 |
| --- | --- | --- |
| `frontend-v3/src/api/system/post.ts` | 新建 | 新增岗位模块 API 与 TypeScript 类型定义，接口路径/方法/参数与原 `api/system/post.js` 一致 |
| `frontend-v3/src/views/system/post/index.vue` | 新建 | 岗位管理页面完整迁移 |
| `frontend-v3/src/components/RightToolbar/index.vue` | 修改 | 修复既有模板内联 `@change` 处理器隐式 `any` 导致的 `vue-tsc` 报错（仅补参数类型注解，无运行时改动） |
| `docs/refactor/modules/02-system-post.md` | 新建 | 本迁移报告 |

未修改后端接口、未新增/升级依赖、未改动路由与权限架构、未影响其他业务页面。

---

## 二、核心实现说明

### 1. API 层（`src/api/system/post.ts`）

| 函数 | 接口 | 方法 | 参数 |
| --- | --- | --- | --- |
| `listPost` | `/system/post/list` | GET | `params: query` |
| `getPost` | `/system/post/{postId}` | GET | 路径参数 |
| `addPost` | `/system/post` | POST | `data` |
| `updatePost` | `/system/post` | PUT | `data` |
| `delPost` | `/system/post/{postId}` | DELETE | 逗号拼接 ids |

全部复用 `@/utils/request`，保持与原若依一致的 `res.data` 解包与错误处理。

### 2. 页面功能对照

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 查询条件：岗位编码 `postCode` | 输入框 | 输入框 | 一致 |
| 查询条件：岗位名称 `postName` | 输入框 | 输入框 | 一致 |
| 查询条件：状态 `status` | 下拉，字典 `sys_normal_disable` | 下拉，字典 `sys_normal_disable` | 一致 |
| 表格列 | selection、岗位编号、岗位编码、岗位名称、岗位排序、状态（DictTag）、创建时间（parseTime）、操作 | 完全一致 | 一致 |
| 工具栏操作 | 新增、修改、删除、导出、RightToolbar（显隐搜索/刷新） | 完全一致 | 一致 |
| 新增/修改弹窗 | 岗位名称、岗位编码、岗位顺序（`min=0`）、岗位状态（单选）、备注 | 完全一致，默认 `status = '0'`、`postSort = 0` | 一致 |
| 表单校验 | 岗位名称/岗位编码/岗位顺序 required + blur | 完全一致 | 一致 |
| 详情回显 | `getPost(postId)` 后回显 | 一致（`{...默认值, ...res.data}`） | 一致 |
| 删除 | 单条/批量，确认文案 `是否确认删除岗位编号为"${ids}"的数据项？` | 完全一致 | 一致 |
| 导出 | `download('system/post/export', queryParams, 'post_' + 时间戳 + '.xlsx')` | 完全一致（POST form-urlencoded + blob） | 一致 |
| 提示文案 | 新增成功 / 修改成功 / 删除成功 / 添加岗位 / 修改岗位 / 确 定 / 取 消 | 完全一致 | 一致 |
| 权限控制 | `system:post:add/edit/remove/export` | 完全一致（`v-hasPermi`） | 一致 |
| 分页 | `Pagination` 组件，`pageNum/pageSize/total` | 完全一致 | 一致 |

### 3. 适配 Vue3 / Element Plus 的实现差异（均为语义修正，不改业务规则）

1. **弹窗显隐**：`el-dialog` 使用 `v-model="open"` 替代 Vue2 的 `:visible.sync`，保留 `append-to-body`。
2. **表单重置**：采用重置数据对象 + `nextTick(() => formRef.value?.clearValidate())`，避免 Element Plus `resetFields()` 多次编辑后的回显污染。
3. **单选值绑定**：`el-radio` 使用 `:value="item.value"`，避免 Element Plus 2.x 的 `label` 废弃告警。
4. **按钮语义**：表格行内操作按钮由 `type="text"` 改为 `link`，样式由 Dark SaaS 设计系统统一接管。
5. **loading 指令**：显式 `import { vLoading } from 'element-plus'`。
6. **事件大小写**：模板使用 `@query-table`，与 ESLint `vue/v-on-event-hyphenation` 及 RightToolbar 的 `queryTable` emit 匹配。
7. **查询区布局**：查询表单与工具栏分行，`v-show="showSearch"` 仅隐藏查询表单，工具栏保持可见。
8. **字典加载**：`useDict('sys_normal_disable')` 在 `onMounted` 异步加载写入 reactive，避免顶层 await。

### 4. 视觉规范（Dark SaaS Design System）

- 复用统一组件 `AppPageHeader`、`AppCard`、`AppButton`、`DictTag`、`Pagination`、`RightToolbar`。
- 页面背景深色（实测 body `rgb(32, 33, 42)`），查询区、表格区为深色卡片，工具栏有分隔线；弹窗暗色主题沿用全局 `element-plus-overlays.scss`。
- 768px 以下查询/表单控件自适应 100% 宽度，页面无横向溢出。

---

## 三、验证结果

### 1. 静态检查（实测）

| 命令 | 结果 |
| --- | --- |
| `npm run type-check`（`vue-tsc --noEmit`） | exit 0，通过 |
| `npm run lint` | exit 0，通过（0 error / 0 warning） |
| `npm run build` | exit 0，通过（`vue-tsc` + `vite build`） |

说明：首次 `npm run build` 因既有的 `RightToolbar/index.vue` 第 261 行模板内联 `@change` 参数隐式 `any` 失败（TypeScript 报错与本模块无关），已补充参数类型注解后通过；另因本地 `frontend-v3/node_modules` 不存在，先执行了 `npm ci` 按 lockfile 安装依赖，未改动 `package.json`/`package-lock.json`。

### 2. 自动化浏览器验证（实测）

环境：临时 Node 脚本启动本机 mock 后端（127.0.0.1:18099，模拟 `/getInfo`、`/getRouters`、字典、岗位 CRUD 与导出接口协议）+ Vite dev（127.0.0.1:5180，代理至 mock）+ 无头 Chrome CDP；设置 `Admin-Token` Cookie 后直接访问 `/system/post`。验证脚本与临时目录验证后已清理。

结果：**23 项断言全部通过**。

通过项（摘要）：

- 页面：标题与主体渲染正常；首屏加载 10 条、分页总数 12；表格列与字典标签（“正常/停用”）渲染正确。
- 控制台：无 `console.error`、无未捕获异常、无 4xx/5xx 接口错误（favicon 404 非本页问题）。
- API：首屏 `GET /system/post/list?pageNum=1&pageSize=10`，字典 `GET /system/dict/data/type/sys_normal_disable`。
- 查询：按岗位名称筛选（`postName=岗位12`）返回 1 条；重置后清空条件并恢复默认列表。
- 选择与按钮状态：未选中时修改/删除禁用；选中单行后启用；批量删除确认文案为 `是否确认删除岗位编号为"1"的数据项？`（取消后不删除）。
- 新增：空提交触发“岗位名称不能为空/岗位编码不能为空”两条校验且不发请求；填写后 `POST /system/post` 请求体含 `postCode/postName/postSort:0/status:"0"/remark` 并提示 `新增成功`，列表刷新为 13 条。
- 修改：弹窗回显 `postId=1` 数据；提交 `PUT /system/post` 请求体正确并提示 `修改成功`，列表刷新为新值。
- 删除：行内删除确认后 `DELETE /system/post/1` 并提示 `删除成功`，列表刷新为 12 条。
- 导出：`POST /system/post/export`，表单参数含 `pageNum=1&pageSize=10`。
- 视觉与布局：深色主题生效、无横向溢出（1440 视口下 `scrollWidth === innerWidth`）。

既有非致命 warning（非本页面产生）：

- `[Vue Router warn]: No match found for location with path "/system/post"`：直接访问动态路由时 `/getRouters` 尚未注册路由的正常警告（工程路由架构现状）。
- `loadView` 告警（`system/user/authRole`、`system/role/authUser`、`system/dict/data`、`monitor/job/log`、`tool/gen/editTable`）：mock 的 `/getRouters` 返回了其余未迁移菜单，`permission.ts` 按设计 `console.warn` 并回退 404 页。

### 3. 尚未验证 / 未完成

1. **真实后端联调**：本次使用本地 mock 后端（协议与真实后端对齐），尚未连接真实若依后端联调。真实环境需额外确认：真实字典数据、分页总数与导出响应头文件名、有/无权限账号下的菜单与按钮下发。
2. **浏览器兼容性**：仅在无头 Chrome 验证；Edge/Firefox/Safari 及多分辨率组合将在最终交付测试阶段统一进行。
3. **响应式细节**：仅验证 1440 桌面视口无横向溢出，768px/390px 断点样式已按设计系统实现但未在本次脚本中断言。
4. **其他业务模块**：`system/user/authRole`、`system/role/authUser`、`system/dict/data`、`monitor/job/log`、`tool/gen/editTable` 等页面尚未迁移，动态路由会回退 404 并产生上述 `loadView` warning。

---

## 四、遗留问题

| 编号 | 问题 | 影响 | 计划 |
| --- | --- | --- | --- |
| 1 | 未迁移动态菜单页面触发 `loadView` console.warn 并回退 404 | 仅影响未迁移页面 | 随对应业务模块迁移逐个消除 |
| 2 | 直访动态路由产生一次 Vue Router "No match found" warning | 工程路由加载顺序现状，页面加载成功后正常 | 最终测试阶段评估是否在路由守卫中优化（不改变权限架构） |
| 3 | Element Plus 分页组件未配置中文 locale，实测显示英文 `Total 12 / 10/page / Go to`、`10/page` | 全站分页文案语言不统一（既有全局配置问题，参数配置页同样存在） | 最终交付阶段评估是否在应用入口统一配置 `zh-cn` locale（不在本模块擅改） |
| 4 | 真实后端端到端联调未执行 | 验证覆盖为 mock 协议级 | 最终交付测试阶段连接真实后端验证 |
| 5 | `docs/refactor/` 已存在 `08-app-layout.md`、`09-components-migration.md`，与最终阶段要求的 `08-test-report.md`、`09-migration-summary.md` 编号冲突 | 文档编号 | 最终交付阶段前与用户确认命名/编号方案 |

---

## 五、下一步

本模块迁移已完成并停止。请确认本报告后指定下一个要迁移的业务模块（建议顺序：字典管理 → 部门管理 → 菜单管理 → 角色管理 → 用户管理 → 日志管理 → 其他自定义业务模块，先简后繁）。
