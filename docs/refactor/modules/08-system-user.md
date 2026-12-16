# 业务模块迁移报告 08：系统管理 - 用户管理

- 迁移日期：2026-12-16
- 原页面：`monitor-ui/src/views/system/user/index.vue`（Vue2 + Element UI，含 `view.vue` 详情抽屉、`authRole.vue` 分配角色）
- 新页面：`frontend-v3/src/views/system/user/index.vue`（本地组件 `view.vue`、`authRole.vue`）
- 路由：后端菜单 `component: "system/user/index"` → `/system/user`；分配角色 `component: "system/user/authRole"` → `/system/user-auth/role/:userId`
- 状态：**已完成本模块迁移与自动化浏览器验证，等待确认后继续下一个模块**
- 范围说明：个人中心 `profile/*` 页面按要求暂不迁移，属于本模块遗留项（`src/api/system/user.ts` 已保留对应 API 函数供后续复用）。

---

## 一、修改文件清单

| 文件 | 操作 | 说明 |
| --- | --- | --- |
| `frontend-v3/src/api/system/user.ts` | 新建 | 用户管理 API 与类型定义（`listUser/getUser/addUser/updateUser/delUser/resetUserPwd/changeUserStatus/getUserProfile/updateUserProfile/updateUserPwd/uploadAvatar/getAuthRole/updateAuthRole/deptTreeSelect`），接口路径/方法/参数与原 `api/system/user.js` 一致 |
| `frontend-v3/src/views/system/user/index.vue` | 新建 | 用户管理页面完整迁移（部门树/查询/列表/分页/详情抽屉/新增/修改/重置密码/分配角色跳转/状态切换/删除/导入/导出/权限控制） |
| `frontend-v3/src/views/system/user/view.vue` | 新建 | 用户信息详情抽屉迁移（基本信息 + 其他信息，岗位/角色/性别/状态展示） |
| `frontend-v3/src/views/system/user/authRole.vue` | 新建 | 分配角色页面迁移（基本信息禁用回显/角色表格勾选与禁用/行点击切换/提交/返回） |
| `frontend-v3/src/components/ExcelImportDialog/index.vue` | 修改 | 修复上传地址未携带 `updateSupport` 参数的问题：`uploadUrl` 改为计算属性 `${baseUrl}${action}?updateSupport=${updateSupport ? 1 : 0}`，与原 Vue2 组件 `this.action + '?updateSupport=' + (this.updateSupport ? 1 : 0)` 对齐 |
| `docs/refactor/modules/08-system-user.md` | 新建 | 本迁移报告 |

未修改原 Vue2 项目、未修改后端接口、未新增/升级依赖、未改动 layout 与路由权限架构；复用了既有的 `AppPageHeader`、`AppCard`、`AppButton`、`TreePanel`、`TreeSelect`、`ExcelImportDialog`、`Pagination`、`RightToolbar`、`useDict`、`modal`、`parseTime`、`resetForm`、`addDateRange`、`parseStrEmpty`、`download`、`tab`、`checkPermi`/`v-hasPermi`。

---

## 二、核心实现说明

### 1. API 层（`src/api/system/user.ts`）

| 函数 | 接口 | 方法 | 参数/返回 |
| --- | --- | --- | --- |
| `listUser(query)` | `/system/user/list` | GET | `params: query`，返回 `UserListResponse`（`rows/total`） |
| `getUser(userId?)` | `/system/user/{userId}` | GET | 路径参数（空值时 `parseStrEmpty` 走 `/system/user/`），返回 `UserResponse`（`data/posts/roles/postIds/roleIds/plans`） |
| `addUser(data)` | `/system/user` | POST | `data: SysUser` |
| `updateUser(data)` | `/system/user` | PUT | `data: SysUser` |
| `delUser(userId)` | `/system/user/{userId}` | DELETE | 路径参数，支持数组/逗号拼接 id |
| `resetUserPwd(userId, password)` | `/system/user/resetPwd` | PUT | body `{ userId, password }` |
| `changeUserStatus(userId, status)` | `/system/user/changeStatus` | PUT | body `{ userId, status }` |
| `getAuthRole(userId)` | `/system/user/authRole/{userId}` | GET | 返回 `UserAuthRoleResponse`（`user/roles`） |
| `updateAuthRole(data)` | `/system/user/authRole` | PUT | query（`params`）`{ userId, roleIds }` |
| `deptTreeSelect()` | `/system/user/deptTree` | GET | 返回 `UserDeptTreeResponse`（顶层 `data`） |
| `getUserProfile/updateUserProfile/updateUserPwd/uploadAvatar` | `/system/user/profile*` | GET/PUT/POST | 与原 API 对齐，供后续个人中心迁移复用，本模块页面未调用 |

类型：`SysUser`、`SysUserDept`、`SysUserRole`、`SysUserPost`、`UserQuery`、`UserDeptTreeOption`、`UserResponse`、`UserListResponse`、`UserDeptTreeResponse`、`UserAuthRoleResponse`、`UserProfileResponse`。

### 2. 用户管理页（`views/system/user/index.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 布局 | 左侧部门树 + 右侧查询/工具栏/表格 | 左侧复用 `TreePanel`（标题“组织机构”，`node-key="id"`，默认展开，节点点击/刷新事件），右侧 `AppCard` 查询区 + 工具栏 + 表格 | 一致（Dark SaaS 模板） |
| 部门树 | `deptTreeSelect()` 渲染部门树，节点点击 `queryParams.deptId = id` 并查询；重置时清空 `deptId` 与当前节点 | 完全一致；额外过滤 `disabled` 节点生成“归属部门”下拉选项 | 一致 |
| 查询条件 | 用户名称 `userName`、手机号码 `phonenumber`、状态 `status`（`sys_normal_disable`）、套餐 `planCode`（取 `getUser().plans`）、创建时间 `dateRange`；搜索/重置 | 完全一致（`el-date-picker` `type="daterange"`、`value-format="YYYY-MM-DD"`，经 `addDateRange` 注入 `params[beginTime]/params[endTime]`） | 一致 |
| 工具栏 | 新增 `system:user:add`、修改 `system:user:edit`（`:disabled="single"`）、删除 `system:user:remove`（`:disabled="multiple"`）、导入 `system:user:import`、导出 `system:user:export` + `RightToolbar` | 完全一致（`AppButton` + `v-hasPermi`） | 一致 |
| 导出 | `download('system/user/export', addDateRange(queryParams, dateRange), 'user_'+时间戳+'.xlsx')` | 完全一致 | 一致 |
| 表格列 | 多选、用户编号 `userId`、用户名称 `userName`（可点击打开详情抽屉）、用户昵称 `nickName`、部门 `dept.deptName`、手机号码 `phonenumber`、套餐 `planName`、应用数 `appCount`、群组数 `alertChannelCount`、到期时间 `planExpireTime`、状态 `el-switch`（`active-value="0"`/`inactive-value="1"`）、创建时间 `parseTime`、操作 | 完全一致 | 一致 |
| 行操作 | `userId !== 1` 显示：修改、删除、更多（重置密码、分配角色） | 完全一致；`userId===1` 行不渲染操作区 | 一致 |
| 分页 | `pageNum/pageSize`，`v-show="total>0"` | 复用 `Pagination`，`v-model:page/limit` | 一致 |
| 默认表单 | `status: '0'`、`postIds/roleIds: []`，其余 `undefined` | 完全一致（`createDefaultForm()`） | 一致 |
| 表单校验 | `userName` 必填 + 2~20 位；`nickName` 必填；`password` 必填 + 5~20 位 + 禁止 `< > " ' \ |`；`email` 邮箱格式；`phonenumber` 手机号格式 | 完全一致 | 一致 |
| 新增 | `reset()` → `getUser()` 取 `posts/roles/plans` → 打开“添加用户”，默认密码取 `sys.user.initPassword`；提交 `addUser` → “新增成功” → 关闭并刷新 | 完全一致（`submitting` 防重复提交） | 一致 |
| 修改 | `getUser(userId)` 回显用户信息、`postIds/roleIds`、`posts/roles/plans`；不显示“用户名称/用户密码”项；提交 `updateUser` → “修改成功” | 完全一致（提交 body 中 `password: ''` 与原 Vue2 一致） | 一致 |
| 新增/修改弹窗 | 标题“添加用户/修改用户”，字段：用户昵称、归属部门（`TreeSelect`）、手机号码、邮箱、用户名/用户密码（仅新增）、用户性别（`sys_user_sex`）、状态单选、岗位多选、角色多选、套餐、到期时间（`datetime`）、备注 | 完全一致 | 一致 |
| 详情抽屉 | 点击用户名称打开 `view.vue` 抽屉，标题“用户信息详情”，展示基本信息（用户名称=昵称、归属部门、手机、邮箱、登录账号、状态、岗位、性别、角色）与其他信息（创建者/时间、更新者/时间、最后登录 IP/时间、备注） | 完全一致（保留原页面“用户名称”取 `nickName` 的既有展示逻辑） | 一致 |
| 重置密码 | 行内更多 → `ElMessageBox.prompt` 输入新密码，校验 5~20 位与非法字符 → `resetUserPwd` → 提示 `修改成功，新密码是：${value}` | 完全一致 | 一致 |
| 分配角色跳转 | 行内更多 → `router.push('/system/user-auth/role/' + userId)` | 完全一致 | 一致 |
| 状态切换 | 确认文案 `确认要"${text}""${row.userName}"用户吗？` → `changeUserStatus` → `${text}成功`；取消/失败回滚 `row.status` | 完全一致 | 一致 |
| 删除 | 确认文案 `是否确认删除用户编号为"${userIds}"的数据项？` → `delUser` → “删除成功” + 刷新 | 完全一致 | 一致 |
| 导入 | 复用 `ExcelImportDialog`：`title="用户导入"`、`action="system/user/importData"`、`templateAction="system/user/importTemplate"`、`updateSupportLabel="是否更新已经存在的用户数据"`，成功后刷新列表 | 完全一致；依赖的 `ExcelImportDialog` 已补齐 `updateSupport` 查询参数 | 一致 |
| 字典 | `dicts: ['sys_normal_disable', 'sys_user_sex']` 混入 | `onMounted` 调用 `useDict('sys_normal_disable', 'sys_user_sex')` 写入本地响应式字典 | 一致 |

### 3. 分配角色页（`views/system/user/authRole.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 路由参数 | 读取 `$route.params.userId` 请求 `getAuthRole` | 读取 `route.params.userId` 并 `watch` 路由参数变化重新加载 | 一致（增强路由复用） |
| 基本信息 | 用户昵称、登录账号两个 disabled 输入框 | 完全一致 | 一致 |
| 角色表格 | 序号、多选（`reserve-selection`、`selectable` 仅 `status==='0'` 可选）、角色编号、角色名称、权限字符、创建时间 `parseTime`；`row-key` 由 `getRowKey` 返回 | 完全一致；`getRowKey` 返回 `String(row.roleId ?? '')` 满足 Element Plus 类型要求 | 一致 |
| 选中与行点击 | `@row-click="clickRow"` 仅可选行切换选中；回显 `flag` 为真的角色 | 完全一致（`tableRef.toggleRowSelection`，`nextTick` 后按 `flag` 勾选） | 一致 |
| 分页 | 前端按 `pageNum/pageSize` 切片 | 完全一致（`pagedRoles` 计算属性） | 一致 |
| 提交/返回 | `updateAuthRole({ userId, roleIds: roleIds.join(',') })` → “授权成功” → `$tab.closeOpenPage({ path: '/system/user' })`；返回按钮同样关闭 | 完全一致（`tab.closeOpenPage`） | 一致 |

### 4. Vue3 / Element Plus 适配差异

1. **弹窗/抽屉**：`:visible.sync` → `v-model`；保留原 `append-to-body`；`view.vue` 使用 `el-drawer`（`direction="rtl"`、`size="68%"`）并保留原 `v-loading` 加载态。
2. **下拉/树选择**：归属部门复用 `TreeSelect`（`check-strictly`、`default-expand-all=false`、`render-after-expand=false`），选项由 `deptTreeSelect()` 结果转换为 `id/label/children`；禁用的部门节点在新增/修改选项中过滤。
3. **表单项**：`el-radio :label` → `:value`；`el-date-picker` `value-format` 使用 Day.js 格式 `YYYY-MM-DD` / `YYYY-MM-DD HH:mm:ss`；`el-switch` 直接绑定 `scope.row.status`。
4. **插槽**：`slot-scope="scope"` → `#default="scope"`；`slot="footer"` → `<template #footer>`；行内操作使用 `el-button link`，更多菜单使用 `el-dropdown` + `@command`。
5. **图标/按钮**：Element UI 字体图标 → `lucide-vue-next`（`Plus/Pencil/Trash2/Upload/Download/Search/MoreHorizontal`）；工具栏与弹窗 footer 使用 `AppButton`。
6. **表单校验/提交**：`this.$refs.form.validate(valid => ...)` → `formRef.value.validate()` Promise 风格；`submitForm` 统一处理新增/修改并显示 `新增成功`/`修改成功`。
7. **权限渲染**：页面按钮沿用 `v-hasPermi`；下拉菜单项使用 `v-if="checkPermi([...])"`，避免在 `el-dropdown-item` 上使用指令的运行时告警，权限语义不变。
8. **页面结构**：套用 `AppPageHeader` + `AppCard` + Dark SaaS 样式变量，保留原字段与交互，补充窄屏响应式布局。
9. **导入组件修复**：`ExcelImportDialog/index.vue` 的 `uploadUrl` 改为计算属性携带 `updateSupport`，确保“是否更新已经存在的用户数据”勾选状态真实传给后端（原 Vue2 组件已有该参数，新组件此前缺失）。

---

## 三、测试与验证结果

### 1. 静态检查与构建（已实际执行）

在 `frontend-v3` 目录执行：

| 命令 | 结果 |
| --- | --- |
| `npm run type-check` | 通过（exit 0） |
| `npm run lint` | 通过（exit 0，仅既有 `notice/DetailView.vue` 的 `v-html` warning 1 条，本模块 0 error） |
| `npm run build` | 通过（exit 0），产物包含 `user/index`、`user/view`、`user/authRole` 页面 chunk；仅既有大 chunk / 动态导入提示 |

首次检查发现并修复的 TypeScript 问题（均在本模块内）：
- `authRole.vue` `row-key` 返回类型统一为 `string`；
- `UserQuery` 增加 `planCode?: string` 字段；
- 岗位/角色下拉 `el-option :value` 使用 `item.postId ?? 0` / `item.roleId ?? 0`；
- 移除 `view.vue` 未使用的 `handleClose`。

### 2. 浏览器端到端验证（已实际执行，A~N 共 71 项检查全部通过）

验证方式：临时目录（`C:\Users\38625\AppData\Local\Temp\n8-user-e2e`）启动 Node mock 后端（端口 18099，按若依接口约定模拟 13 个用户、部门树、岗位/角色/套餐、字典、授权角色、导入/导出接口并记录请求）+ `VITE_PROXY_TARGET` 指向 mock 的 Vite dev server（端口 5180）+ 无头 Chrome（CDP 端口 19223，1440×900），注入 mock `Admin-Token` 后真实驱动页面交互；验证完毕已关闭进程、删除临时目录，确认 5180/18099/19223 无 LISTENING（`NO_LISTENING_PORTS`）。

覆盖项与关键证据摘要：

- **A 首屏**：`/system/user` 表格渲染 10 行、分页 `Total 13`；首行 admin 展示 `管理员 / 研发部门 / 15888888888 / 专业版 / 应用数 1 / 群组数 1 / 2027-12-31 23:59:59 / 状态开关 is-checked / 2026-12-01 09:00:00`；第二行 ry/若依正确；部门树 7 个节点；表头 12 列含多选与操作列；加载调用 `/getInfo`、`/getRouters`、`/system/user/list?pageNum=1&pageSize=10`、`/system/user/deptTree`、`/system/user/`、`sys_normal_disable`/`sys_user_sex` 字典、`configKey/sys.user.initPassword`。
- **B 部门树**：点击“研发部门”发出 `deptId=103` 查询，结果 5 行且均为研发部门，树节点高亮；重置后请求移除 `deptId`、恢复 10 行并清除树高亮。
- **C 查询条件**：用户名称 `userName=test` 得 test1/test2 共 2 条、`Total 2`；手机号码 `phonenumber=13800000009` 得 ops1；状态“停用”`status=1` 得 test1/sales 且开关均为未选中；套餐“专业版”`planCode=pro` 得 4 条且展示专业版；通过 CDP 真实鼠标点开日期范围选择器并选择 `2026-12-01 ~ 2026-12-05`，请求带 `params[beginTime]=2026-12-01&params[endTime]=2026-12-05`，结果 admin/ry/test1/test2/operator；重置后日期输入清空、恢复 10 行 `Total 13`。
- **D 分页**：点击第 2 页请求 `pageNum=2`，展示 3 行 ops1/guest/temp。
- **E 详情抽屉**：点击 ry 用户名称请求 `GET /system/user/2`，抽屉标题“用户信息详情”，基本信息（归属部门/手机/邮箱/登录账号/状态/岗位“董事长、项目经理”/性别/角色）与其他信息（创建者/创建时间/最后登录 IP/时间/备注）全部匹配；关闭按钮可关闭。
- **F 新增**：点击新增请求 `GET /system/user/`，弹窗标题“添加用户”，用户密码默认回显配置值 `123456`，性别为下拉选择；清空密码后空提交出现 `用户昵称不能为空`、`用户名称不能为空`、`用户密码不能为空`，未发 POST；填写昵称/手机/邮箱/用户名/密码/备注，展开 TreeSelect 选择“研发部门”，选择性别“男”、岗位“董事长”、角色“普通角色”、套餐“专业版”，状态默认“正常”；提交 `POST /system/user` body 含 `deptId=103`、`postIds=[1]`、`roleIds=[2]`、`planCode=pro`、`sex=0`、`status=0`、`remark=E2E新增备注` 等字段；提示“新增成功”，弹窗关闭并刷新 `Total 14`。
- **G 修改**：ry 行点击修改请求 `GET /system/user/2`，弹窗标题“修改用户”，不显示“用户名称/用户密码”项，昵称/手机/邮箱/部门/性别/岗位/角色/套餐/到期时间 `2027-03-15 08:30:00`/备注/状态全部回显；改昵称为“若依改”提交 `PUT /system/user`，body 含 `userId=2`、`postIds=[1,2]`、`roleIds=[2]`、`planCode=basic`、`deptId=103`；提示“修改成功”，列表刷新昵称更新。
- **H 重置密码**：行内更多 → 重置密码，弹窗标题“提示”、内容 `请输入"ry"的新密码`；空值提示 `用户密码长度必须介于 5 和 20 之间`；输入 `abc<>12` 提示 `不能包含非法字符：< > " ' \ |`，校验失败均不发请求；输入 `newpass1` 提交 `PUT /system/user/resetPwd` body `{userId:2,password:"newpass1"}`，提示 `修改成功，新密码是：newpass1`。
- **I 分配角色**：行内更多 → 分配角色跳转 `/system/user-auth/role/2`，页面标题“分配角色”；基本信息禁用回显（昵称“若依改”、登录账号 ry）；请求 `GET /system/user/authRole/2`，5 行角色勾选状态与 `flag` 一致（1/2/5 勾选，3 停用行 `is-disabled` 且未勾选，4 未勾选）；点击第 4 行切换勾选、点击停用行不可选；提交 `PUT /system/user/authRole?userId=2&roleIds=1,2,5,4`，提示“授权成功”，关闭后返回 `/system/user`。
- **J 状态切换**：点击 test2 开关确认框 `确认要"停用""test2"用户吗？`，取消后开关回滚且无请求；确认后 `PUT /system/user/changeStatus` body `{userId:4,status:"1"}`，提示“停用成功”，表格开关更新为未选中。
- **K 删除**：未选行时工具栏删除按钮禁用，勾选 operator 行后启用；确认框 `是否确认删除用户编号为"5"的数据项？`，确认后 `DELETE /system/user/5`，提示“删除成功”，刷新 `Total 13` 且行消失；行内删除 dev1 确认框 `是否确认删除用户编号为"7"的数据项？`，`DELETE /system/user/7` 后刷新 `Total 12`。
- **L 导入**：打开弹窗标题“用户导入”，含“是否更新已经存在的用户数据”勾选框与文件输入；未选文件点确定提示“请先选择要导入的文件”；点击“下载模板”发起 `POST /system/user/importTemplate`；勾选更新并选择 `user_import.xlsx` 后文件名回显；确定后 `POST /system/user/importData?updateSupport=1`，弹出“导入结果”并展示接口返回“导入成功”，关闭后弹窗与提示框均关闭且列表刷新。
- **M 导出**：点击导出发起 `POST /system/user/export`，请求体含 `pageNum=1&pageSize=10`；完成后无残留 loading。
- **N 运行期异常**：未 mock 的未知请求 0 个；页面 `console.error` 0 条（已过滤浏览器自动请求 `/favicon.ico` 产生的 404 静态资源日志）；未捕获页面异常 0 条；HTTP >= 400 0 条（已过滤 1 次 `/favicon.ico` 404）；所有业务请求均有对应 mock 路由命中。

### 3. 验证边界与未验证项

- 未连接真实 Java 后端联调，接口契约以 mock 按若依原约定验证；真实后端返回字段（尤其 `getUser()` 无 id 时返回 `posts/roles/plans`、`/system/user/authRole/{userId}` 顶层 `user/roles` 与角色 `flag`、`/system/user/deptTree` 顶层 `data`）需联调确认。
- 导入仅验证了文件选择、`updateSupport` 参数透传与成功/结果弹窗流程，mock 未解析真实 xlsx 内容，未验证真实后端导入业务结果；导出仅验证调用与 loading 释放，未解析真实 `user_*.xlsx` 文件内容（依赖既有 `download` 公共方法）。
- 未做真实非管理员权限角色下的按钮隐藏与下拉项隐藏 E2E（沿用 `v-hasPermi`/`checkPermi`，与已迁移模块一致）。
- 个人中心 `profile/*` 页面（个人资料、修改密码、头像上传）按要求暂不迁移；`src/api/system/user.ts` 已保留对应 API。
- Element Plus 弹窗内部组件细节（如 `el-dialog` 过渡动画）未做视觉回归对比，仅通过 1440×900 截图人工核对列表与新增弹窗布局及暗色主题显示正常。

---

## 四、下一步

- 等待确认后继续迁移下一个系统管理模块（候选：个人中心 `profile`、操作日志 `monitor/operlog`、登录日志 `monitor/logininfor` 等）。
