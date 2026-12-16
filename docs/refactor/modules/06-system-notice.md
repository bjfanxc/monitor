# 业务模块迁移报告 06：系统管理 - 通知公告

- 迁移日期：2026-12-16
- 原页面：`monitor-ui/src/views/system/notice/index.vue`（Vue2 + Element UI，含 `ReadUsers.vue` 与 `layout/components/HeaderNotice/DetailView.vue`）
- 新页面：`frontend-v3/src/views/system/notice/index.vue`（本地组件 `DetailView.vue`、`ReadUsers.vue`）
- 路由：后端菜单 `component: "system/notice/index"` → `/system/notice`
- 状态：**已完成本模块迁移与自动化浏览器验证，等待确认后继续下一个模块**

---

## 一、修改文件清单

| 文件 | 操作 | 说明 |
| --- | --- | --- |
| `frontend-v3/src/api/system/notice.ts` | 新建 | 通知公告 API 与类型定义（`listNotice/getNotice/addNotice/updateNotice/delNotice/listNoticeTop/markNoticeRead/markNoticeReadAll/listNoticeReadUsers`），接口路径/方法/参数与原 `api/system/notice.js` 一致 |
| `frontend-v3/src/views/system/notice/index.vue` | 新建 | 通知公告管理页面完整迁移（查询/列表/分页/新增/修改/删除/详情入口/已读用户入口/富文本编辑/表单校验/权限控制） |
| `frontend-v3/src/views/system/notice/DetailView.vue` | 新建 | 公告详情抽屉本地组件（替代原 `HeaderNotice/DetailView.vue`，保留 `open(payload)` 调用约定） |
| `frontend-v3/src/views/system/notice/ReadUsers.vue` | 新建 | 已读用户弹窗本地组件（搜索、列表、分页、已读统计） |
| `docs/refactor/modules/06-system-notice.md` | 新建 | 本迁移报告 |

未修改原 Vue2 项目、未修改后端接口、未新增/升级依赖、未改动 layout 与路由权限架构；复用了既有的 `Editor`、`DictTag`、`Pagination`、`RightToolbar`、`AppButton`、`AppCard`、`AppPageHeader`、`useDict`、`modal`、`parseTime`、`resetForm`。

---

## 二、核心实现说明

### 1. API 层（`src/api/system/notice.ts`）

| 函数 | 接口 | 方法 | 参数/返回 |
| --- | --- | --- | --- |
| `listNotice(query)` | `/system/notice/list` | GET | `params: query`，返回 `NoticeListResponse`（`rows/total`） |
| `getNotice(noticeId)` | `/system/notice/{noticeId}` | GET | 路径参数，返回 `NoticeResponse` |
| `addNotice(data)` | `/system/notice` | POST | `data: SysNotice` |
| `updateNotice(data)` | `/system/notice` | PUT | `data: SysNotice` |
| `delNotice(noticeId)` | `/system/notice/{noticeId}` | DELETE | 路径参数，支持数组/逗号拼接 id |
| `listNoticeTop()` | `/system/notice/listTop` | GET | 保留 API 兼容（顶栏通知后续使用） |
| `markNoticeRead(noticeId)` | `/system/notice/markRead` | POST | `params: { noticeId }`（保留 API 兼容） |
| `markNoticeReadAll(ids)` | `/system/notice/markReadAll` | POST | `params: { ids }`（保留 API 兼容） |
| `listNoticeReadUsers(query)` | `/system/notice/readUsers/list` | GET | `params: query`，返回 `NoticeReadUserListResponse`（`rows/total`） |

类型：`SysNotice`、`NoticeReadUser`、`NoticeResponse`、`NoticeListResponse`、`NoticeReadUserListResponse`。

### 2. 通知公告页（`views/system/notice/index.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 查询条件 | 公告标题 `noticeTitle`（请输入公告标题）、操作人员 `createBy`（请输入操作人员）、类型 `noticeType`（字典 `sys_notice_type`，占位“公告类型”） | 完全一致（`el-form` + `.query-toolbar`） | 一致 |
| 查询/重置 | 搜索重置 `pageNum=1` 后查询；重置调用 `resetForm("queryForm")` 后查询 | 完全一致（`resetForm(queryFormRef)`） | 一致 |
| 工具栏 | 新增（`system:notice:add`）、修改（`system:notice:edit`，`:disabled="single"`）、删除（`system:notice:remove`，`:disabled="multiple"`）+ RightToolbar | 完全一致（`AppButton` + `v-hasPermi`） | 一致 |
| 表格列 | 多选（55）、序号 `noticeId`（100）、公告标题（可点击打开详情、溢出 tooltip）、公告类型 `DictTag sys_notice_type`（100）、状态 `DictTag sys_notice_status`（100）、创建者 `createBy`（100）、创建时间 `parseTime(createTime, '{y}-{m}-{d}')`（100）、操作（阅读用户/修改/删除） | 完全一致；操作列宽 240 容纳三个按钮 | 一致 |
| 行操作权限 | 阅读用户 `system:notice:list`、修改 `system:notice:edit`、删除 `system:notice:remove` | 完全一致 | 一致 |
| 分页 | `pageNum/pageSize`，`v-show="total>0"` | 复用 `Pagination`，`v-model:page/limit`，`v-show="total>0"` | 一致 |
| 默认表单 | `{ noticeId: undefined, noticeTitle: undefined, noticeType: undefined, noticeContent: undefined, status: "0" }` | 完全一致（`createDefaultForm()`） | 一致 |
| 表单校验 | `noticeTitle` required “公告标题不能为空”（blur）；`noticeType` required “公告类型不能为空”（change） | 完全一致 | 一致 |
| 新增/修改弹窗 | 标题“添加公告”/“修改公告”，`width 780px`、`append-to-body`；两列布局（标题/类型各 12 列）→ 状态单选一行 → 内容富文本一行；修改先 `getNotice` 回显再打开 | 完全一致；新增 `destroy-on-close` 避免富文本/校验残留 | 一致 |
| 富文本 | 原全局 `Editor` 组件 `v-model="form.noticeContent" :min-height="192"` | 复用项目已有 `@/components/Editor/index.vue`（`v-model` + `:min-height="192"`，支持字体/标题/加粗/列表/对齐/引用/代码/链接/图片/视频/字色/背景） | 一致（编辑器实现为 v3 既存组件，非本模块新写） |
| 状态单选 | `el-radio` 遍历 `sys_notice_status` | Element Plus `:value="item.value"` | 一致 |
| 提交 | 有 `noticeId` → `updateNotice` + “修改成功”；否则 `addNotice` + “新增成功”；关闭弹窗并刷新列表 | 完全一致（增加 `submitting` 防重复提交） | 一致 |
| 删除 | 确认文案 `是否确认删除公告编号为"${noticeIds}"的数据项？`；成功后刷新并提示“删除成功” | 完全一致 | 一致 |
| 公告详情 | 点击标题调用 `noticeViewRef.open(row)`，打开右侧抽屉（原 `HeaderNotice/DetailView.vue`） | 本地组件 `DetailView.vue`，保留 `row` 有 `noticeContent` 时直接展示、否则 `getNotice(id)` 拉取的逻辑 | 一致 |
| 已读用户 | 行内“阅读用户”调用 `readUsersRef.open(row)` | 本地组件 `ReadUsers.vue`，保留全部交互 | 一致 |
| 字典 | `dicts: ['sys_notice_status', 'sys_notice_type']` 混入 | `onMounted` 调用 `useDict('sys_notice_status', 'sys_notice_type')` 写入本地响应式字典 | 一致 |

### 3. 公告详情抽屉（`views/system/notice/DetailView.vue`）

| 功能 | 说明 |
| --- | --- |
| 打开接口 | `defineExpose({ open })`，支持 `SysNotice` 对象（含 `noticeContent` 直接作为 preset 展示；否则按 `noticeId` 请求 `getNotice`）或直接传 id；无 id 显示“暂无数据” |
| 抽屉 | `el-drawer` 标题“公告详情”、`direction="rtl"`、`size="50%"`、`append-to-body`；关闭后重置 `detail/loading` |
| 内容展示 | 类型标签：`1` 通知（Bell，琥珀色）、`2` 公告（MessageSquare，绿色）、其他 消息（FileText）；标题；meta（创建者、创建时间、状态圆点 + 正常/已关闭，空值显示 `—`）；分隔装饰线；正文 `v-html` 渲染并在无内容时显示“暂无内容” |
| 正文样式 | 适配 Dark SaaS 变量（`--color-panel/--color-border/--color-text/--color-bg-subtle` 等），保留原 p/h1-h3/a/img/ul/ol/li/blockquote/table 排版规则 |

### 4. 已读用户弹窗（`views/system/notice/ReadUsers.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 打开接口 | `open(row)`：记录 `noticeId/noticeTitle`，重置 `searchValue/pageNum=1`，打开弹窗并查询 | 完全一致（`defineExpose({ open })`） | 一致 |
| 弹窗 | 标题 `「${noticeTitle}」已读用户`，`width 760px`、`top 6vh`、`append-to-body`，关闭清理数据 | 完全一致，补充 `destroy-on-close`，`@closed` 清理列表/总数/searchValue | 一致 |
| 查询 | 输入框占位“登录名称 / 用户名称”，回车/清空触发查询；搜索/重置按钮 | 完全一致（Lucide `Search` 前缀图标，`AppButton`），重置后保留当前 `noticeId` | 一致 |
| 统计 | 右侧“共 **X** 人已读” | 完全一致（`total` 实时更新） | 一致 |
| 表格 | 小号 `stripe`、`height 340px`；列：序号（index，55）、登录名称 `userName`、用户名称 `nickName`、所属部门 `deptName`、手机号码 `phonenumber`（120）、阅读时间 `readTime`（160，`parseTime` 完整格式） | 完全一致 | 一致 |
| 分页 | `pageNum/pageSize`，`total>0` 显示 | 复用 `Pagination`，`v-model:page/limit` | 一致 |

### 5. Vue3 / Element Plus 适配差异

1. **弹窗/抽屉**：`:visible.sync` → `v-model`，补 `destroy-on-close`；抽屉关闭清理改用 `@closed`。
2. **插槽**：`slot-scope="scope"` → `#default="scope"`，`slot="footer"` → `<template #footer>`。
3. **图标**：Element UI 字体图标 → `lucide-vue-next`（`Plus/Pencil/Search/Trash2/UserRound/Bell/MessageSquare/FileText`）。
4. **按钮**：工具栏与弹窗使用 `AppButton`，表格行内 `type="text"` → `link`；标题链接保留 `<a>` 样式（主题主色 + hover 下划线）。
5. **单选框**：`el-radio :label` → `:value`。
6. **表单**：`this.$refs.form.validate` → `await formRef.value.validate()` + `try/catch`；`resetForm` 从 `@/utils/ruoyi` 导入。
7. **富文本**：复用 v3 已有 `Editor` 组件，未引入新依赖、未改动其实现。
8. **详情组件位置**：原 `layout/components/HeaderNotice/DetailView.vue` 同时被顶栏通知使用；本次不改动 layout，将详情抽屉复制迁移为 notice 目录本地组件以完成公告管理页，原 Vue2 文件保持不动。
9. **页面结构**：套用 `AppPageHeader` + `AppCard` 查询区/表格区 Dark SaaS 模板，保留原有字段布局与交互，补充 768px 以下响应式样式。
10. **安全提示**：`DetailView.vue` 使用 `v-html` 渲染公告正文，`npm run lint` 输出 1 条 `vue/no-v-html` warning（0 error），与原文功能一致，未改变渲染方式。

---

## 三、测试与验证结果

### 1. 静态检查与构建（已实际执行）

在 `frontend-v3` 目录执行：

| 命令 | 结果 |
| --- | --- |
| `npm run type-check` | 通过（exit 0） |
| `npm run lint` | 通过（exit 0，仅 `DetailView.vue` `v-html` warning 1 条） |
| `npm run build` | 通过（exit 0），产物包含 `notice/DetailView/ReadUsers` 页面 chunk；仅既有大 chunk / 动态导入提示 |

### 2. 浏览器端到端验证（已实际执行，12/12 通过）

验证方式：临时目录启动 Node mock 后端（端口 18099，按原若依接口返回结构模拟公告/字典/已读用户数据并记录请求）+ `VITE_PROXY_TARGET` 指向 mock 的 Vite dev server（端口 5180）+ 无头 Chrome（CDP，1440×900），注入 mock `Admin-Token` 后真实驱动页面交互；验证完毕已终止进程、删除临时目录，确认 5180/18099/19223 无监听。

覆盖项（全部通过，关键证据摘要）：

- **T1 首屏**：显示 `SYSTEM` / 通知公告；首屏 `GET /system/notice/list?pageNum=1&pageSize=10`，行数 10（含首行序号 1、标题、类型/状态标签、创建者、`2026-12-01` 格式化日期、操作按钮）；字典 `sys_notice_status`、`sys_notice_type` 均加载；通知/公告/正常/关闭标签正常渲染。
- **T2 查询/重置**：标题关键字请求带 `noticeTitle` 并过滤生效；操作人员请求带 `createBy`；类型选择“公告”请求带 `noticeType=2` 且结果均为公告；重置清空输入并恢复全量 10 行。
- **T3 分页**：点击第 2 页请求 `pageNum=2`，显示剩余 2 行，返回第 1 页正常。
- **T4 RightToolbar**：隐藏搜索后查询表单 `display:none`，再次点击恢复显示。
- **T5 新增校验**：新增弹窗标题“添加公告”，空提交显示“公告标题不能为空”“公告类型不能为空”；取消关闭。
- **T6 新增提交**：填写标题、类型、状态并在 `.editor` 输入 `<h2>E2E新增正文</h2><p>新增段落</p>`；`POST /system/notice` body 含 `noticeTitle/noticeType/noticeContent/status="0"`；提示“新增成功”，弹窗关闭，列表刷新并新增记录。
- **T7 修改**：首行“修改”打开“修改公告”，调用 `GET /system/notice/1`，标题与编辑器 HTML 回显正确；修改标题后 `PUT /system/notice` 含 `noticeId=1`、新标题与原内容；提示“修改成功”，列表刷新为新标题。
- **T8 详情抽屉**：点击标题打开“公告详情”抽屉，展示标题、类型标签“通知”、创建者/创建时间/状态“正常”，正文 HTML 渲染出 `h2=测试公告正文` 与段落；关闭正常。
- **T9 已读用户**：弹窗标题含公告标题“已读用户”；列为登录名称/用户名称/所属部门/手机号码/阅读时间；显示统计“共 12 人已读”；搜索请求带 `searchValue` 并过滤（统计更新为“共 1 人已读”）；重置恢复；第 2 页请求 `pageNum=2` 且分页数据正确；关闭清理正常。
- **T10 删除**：确认框文案含 `是否确认删除公告编号为"1"的数据项？`；确认后 `DELETE /system/notice/1`，提示“删除成功”，列表刷新。
- **T11 多选删除**：未勾选时工具栏修改/删除禁用；勾选 1 行均启用；勾选 2 行删除可用、修改禁用（`single` 语义一致）；确认框含 `是否确认删除公告编号为"2,3"的数据项？`，实际请求 `DELETE /system/notice/2,3` 并成功刷新。
- **T12 运行期错误**：`console.error` 0 条、未捕获异常 0 条、HTTP >= 400 0 条（忽略 favicon）。

### 3. 未验证项与说明

- 未连接真实后端联调（沿用 mock 验证接口契约与交互；真实环境接口字段若与 mock 有差异需联调确认）。
- 富文本编辑器图片上传（`/common/upload`）与粘贴图片未在本次 E2E 中覆盖（属于既有 `Editor` 公共组件能力，非本次新增逻辑）。
- 顶栏“消息通知”铃铛（原 `HeaderNotice`）及其 `listNoticeTop/markNoticeRead/markNoticeReadAll` 交互尚未迁移：不在本模块范围，当前 `AppTopbar.vue` 仍为占位实现；本次仅保留对应 API 函数以便后续顶栏通知模块复用。
- 未做真实权限角色下的按钮隐藏 E2E（页面沿用 `v-hasPermi`，mock 使用 `*:*:*` 权限）；权限指令本身既有，其他已迁移模块一致。

---

## 四、下一步

- 等待确认后继续迁移下一个系统管理模块（候选：角色管理 `system/role`、用户管理 `system/user`、操作日志 `monitor/operlog` 等）。
