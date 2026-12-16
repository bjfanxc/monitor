# 业务模块迁移报告 07：系统管理 - 角色管理

- 迁移日期：2026-12-16
- 原页面：`monitor-ui/src/views/system/role/index.vue`（Vue2 + Element UI，含 `authUser.vue`、`selectUser.vue`）
- 新页面：`frontend-v3/src/views/system/role/index.vue`（本地组件 `authUser.vue`、`selectUser.vue`）
- 路由：后端菜单 `component: "system/role/index"` → `/system/role`；分配用户 `component: "system/role/authUser"` → `/system/role-auth/user/:roleId`
- 状态：**已完成本模块迁移与自动化浏览器验证，等待确认后继续下一个模块**

---

## 一、修改文件清单

| 文件 | 操作 | 说明 |
| --- | --- | --- |
| `frontend-v3/src/api/system/role.ts` | 新建 | 角色管理 API 与类型定义（`listRole/getRole/addRole/updateRole/dataScope/changeRoleStatus/delRole/allocatedUserList/unallocatedUserList/authUserCancel/authUserCancelAll/authUserSelectAll/deptTreeSelect`），接口路径/方法/参数与原 `api/system/role.js` 一致 |
| `frontend-v3/src/api/system/menu.ts` | 修改（仅类型） | 为现有 `treeselect()` / `roleMenuTreeselect(roleId)` 补充精确返回类型 `MenuTreeselectResponse`、`RoleMenuTreeselectResponse` 及 `MenuTreeOption`，未改请求路径/参数/实现；菜单管理页已通过类型检查 |
| `frontend-v3/src/views/system/role/index.vue` | 新建 | 角色管理页面完整迁移（查询/列表/分页/新增/修改/菜单权限树/数据权限弹窗与部门树/状态切换/删除/导出/分配用户跳转/权限控制） |
| `frontend-v3/src/views/system/role/authUser.vue` | 新建 | 分配用户页面迁移（已授权用户查询/分页/单条取消授权/批量取消授权/添加用户入口/关闭返回） |
| `frontend-v3/src/views/system/role/selectUser.vue` | 新建 | 选择用户弹窗迁移（未授权用户查询/分页/行点击与勾选/提交授权/空选提示） |
| `docs/refactor/modules/07-system-role.md` | 新建 | 本迁移报告 |

未修改原 Vue2 项目、未修改后端接口、未新增/升级依赖、未改动 layout 与路由权限架构；复用了既有的 `AppPageHeader`、`AppCard`、`AppButton`、`DictTag`、`Pagination`、`RightToolbar`、`useDict`、`modal`、`parseTime`、`resetForm`、`addDateRange`、`download`、`tab`、`checkPermi`。

---

## 二、核心实现说明

### 1. API 层（`src/api/system/role.ts`）

| 函数 | 接口 | 方法 | 参数/返回 |
| --- | --- | --- | --- |
| `listRole(query)` | `/system/role/list` | GET | `params: query`，返回 `RoleListResponse`（`rows/total`） |
| `getRole(roleId)` | `/system/role/{roleId}` | GET | 路径参数，返回 `RoleResponse`（`data: SysRole`） |
| `addRole(data)` | `/system/role` | POST | `data: SysRole` |
| `updateRole(data)` | `/system/role` | PUT | `data: SysRole` |
| `dataScope(data)` | `/system/role/dataScope` | PUT | `data: SysRole`（含 `dataScope/deptIds/deptCheckStrictly`） |
| `changeRoleStatus(roleId, status)` | `/system/role/changeStatus` | PUT | body `{ roleId, status }` |
| `delRole(roleId)` | `/system/role/{roleId}` | DELETE | 路径参数，支持数组/逗号拼接 id |
| `allocatedUserList(query)` | `/system/role/authUser/allocatedList` | GET | `params: query`，返回 `RoleUserListResponse` |
| `unallocatedUserList(query)` | `/system/role/authUser/unallocatedList` | GET | `params: query`，返回 `RoleUserListResponse` |
| `authUserCancel(data)` | `/system/role/authUser/cancel` | PUT | body `{ userId, roleId }` |
| `authUserCancelAll(data)` | `/system/role/authUser/cancelAll` | PUT | query `{ roleId, userIds }` |
| `authUserSelectAll(data)` | `/system/role/authUser/selectAll` | PUT | query `{ roleId, userIds }` |
| `deptTreeSelect(roleId)` | `/system/role/deptTree/{roleId}` | GET | 返回 `DeptTreeSelectResponse`（顶层 `depts/checkedKeys`） |

类型：`SysRole`、`RoleUser`、`RoleQuery`、`RoleUserQuery`、`DeptTreeOption`、`RoleResponse`、`RoleListResponse`、`RoleUserListResponse`、`DeptTreeSelectResponse`。

### 2. 角色管理页（`views/system/role/index.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 查询条件 | 角色名称 `roleName`（请输入角色名称）、权限字符 `roleKey`（请输入权限字符）、角色状态 `status`（字典 `sys_normal_disable`，占位“角色状态”）、创建时间 `dateRange` | 完全一致（`el-date-picker` 使用 `value-format="YYYY-MM-DD"`，查询时经 `addDateRange` 注入参数） | 一致 |
| 查询/重置 | 搜索 `pageNum=1` 后查询；重置清空 `dateRange` 与表单后查询 | 完全一致（`resetForm(queryFormRef)`） | 一致 |
| 工具栏 | 新增（`system:role:add`）、修改（`system:role:edit`，`:disabled="single"`）、删除（`system:role:remove`，`:disabled="multiple"`）、导出（`system:role:export`）+ RightToolbar | 完全一致（`AppButton` + `v-hasPermi`） | 一致 |
| 导出 | `download('system/role/export', addDateRange(queryParams, dateRange), 'role_'+时间戳+'.xlsx')` | 完全一致 | 一致 |
| 表格列 | 多选 55、角色编号 `roleId` 100、角色名称 `roleName`（溢出 tooltip）、权限字符 `roleKey`（溢出 tooltip）、显示顺序 `roleSort` 100、状态 `el-switch`（`active-value="0"`/`inactive-value="1"`，change 触发状态修改）、创建时间 `parseTime(createTime, '{y}-{m}-{d}')` 160、操作 200 | 完全一致 | 一致 |
| 行操作 | 当 `roleId !== 1` 显示：修改（`system:role:edit`）、删除（`system:role:remove`）、更多（下拉：数据权限、分配用户 `system:role:edit`） | 完全一致；`roleId=1` 行不渲染操作区；“数据权限”保留 `disabled` 判断 | 一致 |
| 分页 | `pageNum/pageSize`，`v-show="total>0"` | 复用 `Pagination`，`v-model:page/limit`，`v-show="total>0"` | 一致 |
| 默认表单 | `roleId/roleName/roleKey: undefined`、`roleSort: 0`、`dataScope: '1'`、`menuCheckStrictly/deptCheckStrictly: true`、`menuIds/deptIds: []`、`status: '0'` | 完全一致（`createDefaultForm()`） | 一致 |
| 表单校验 | `roleName` 必填“角色名称不能为空”（blur）；`roleKey` 必填“权限字符不能为空”（blur）；`roleSort` 必填“角色顺序不能为空”（blur） | 完全一致 | 一致 |
| 新增/修改弹窗 | 标题“添加角色/修改角色”，`width 500px`、`append-to-body`；字段：角色名称、权限字符（label 带 tooltip “控制器中定义的权限字符，如：@PreAuthorize(`@ss.hasRole('admin')`)”）、角色顺序 `el-input-number`（min 0）、状态单选 `sys_normal_disable`、菜单权限（展开/折叠 `menuExpand`、全选/全不选 `menuNodeAll`、父子联动 `form.menuCheckStrictly`；`el-tree` `node-key="id"` `show-checkbox` `:check-strictly="!form.menuCheckStrictly"`）、备注 textarea | 完全一致；树展开/折叠改用 `getNode(id)?.expand()/collapse()`，全选/全不选改用 `setCheckedKeys(全部节点id/[])`（EP 下实现与原 `setCheckedNodes` 等效的父子级联） | 一致 |
| 新增 | `reset()` → `getMenuTreeselect()` → 打开“添加角色”；提交 `form.menuIds = getMenuAllCheckedKeys()`（已选 + 半选父节点）→ `addRole` → “新增成功” → 关闭并刷新 | 完全一致（`submitting` 防重复提交） | 一致 |
| 修改 | `getRole(roleId)` + `roleMenuTreeselect(roleId)` 回显表单与树，`checkedKeys` 逐项 `setChecked(key, true, false)`；提交 `form.menuIds = getMenuAllCheckedKeys()` → `updateRole` → “修改成功” | 完全一致；工具栏修改取 `row?.roleId ?? ids[0]` | 一致 |
| 数据权限弹窗 | 标题“分配数据权限”，`width 500px`、`append-to-body`；`getRole` + `deptTreeSelect`；角色名称/权限字符 disabled 输入框；权限范围 select 五项（1 全部数据权限、2 自定数据权限、3 本部门数据权限、4 本部门及以下数据权限、5 仅本人数据权限）；`dataScope === '2'` 显示部门树（展开/折叠默认 true、全选/全不选、父子联动、`default-expand-all`）；切换非 `'2'` 清空树勾选；提交 `form.deptIds = getDeptAllCheckedKeys()` → `dataScope` → “修改成功” → 关闭并刷新 | 完全一致 | 一致 |
| 状态切换 | 确认文案 `确认要"${text}""${row.roleName}"角色吗？` → `changeRoleStatus(row.roleId, row.status)` → `${text}成功`；取消/失败回滚 `row.status` | 完全一致 | 一致 |
| 删除 | 确认文案 `是否确认删除角色编号为"${roleIds}"的数据项？` → `delRole(roleIds)` → “删除成功” + 刷新 | 完全一致 | 一致 |
| 分配用户跳转 | `$router.push('/system/role-auth/user/' + roleId)` | `router.push(\`/system/role-auth/user/${roleId}\`)` | 一致 |
| 字典 | `dicts: ['sys_normal_disable']` 混入 | `onMounted` 调用 `useDict('sys_normal_disable')` 写入本地响应式字典 | 一致 |

### 3. 分配用户页（`views/system/role/authUser.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 路由参数 | `created` 取 `$route.params.roleId` | 读取 `route.params.roleId`，并 `watch` 路由参数变化时同步 `queryParams.roleId` 并重新查询 | 一致（增强路由复用） |
| 查询条件 | 用户名称 `userName`（请输入用户名称）、手机号码 `phonenumber`（请输入手机号码）；搜索/重置 | 完全一致 | 一致 |
| 工具栏 | 添加用户（`system:role:add`，打开选择用户弹窗）、批量取消授权（`system:role:remove`，`:disabled="multiple"`）、关闭（`tab.closeOpenPage({ path: '/system/role' })`）+ RightToolbar | 完全一致 | 一致 |
| 表格 | 多选 55、用户名称 `userName`、用户昵称 `nickName`、邮箱 `email`、手机号码 `phonenumber`、状态 `DictTag sys_normal_disable`、创建时间 `parseTime(createTime)` 180、操作“取消授权”（`system:role:remove`） | 完全一致 | 一致 |
| 分页 | `pageNum/pageSize`，`v-show="total>0"` | 复用 `Pagination` | 一致 |
| 取消单行 | 确认 `确认要取消该用户"${row.userName}"角色吗？` → `authUserCancel({ userId, roleId })` → “取消授权成功” + 重查 | 完全一致 | 一致 |
| 批量取消 | 确认 `是否取消选中用户授权数据项？` → `authUserCancelAll({ roleId, userIds: ids.join(',') })` → “取消授权成功” + 重查 | 完全一致 | 一致 |
| 选择用户弹窗 | `<select-user ref="select" :roleId="queryParams.roleId" @ok="handleQuery" />` | 同构本地子组件，`:role-id` + `@ok="handleQuery"`，`defineExpose({ show })` | 一致 |

### 4. 选择用户弹窗（`views/system/role/selectUser.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 打开 | `show()` 设置 `queryParams.roleId = props.roleId` → `getList()` → 显示弹窗 | 完全一致（`defineExpose({ show })`） | 一致 |
| 弹窗 | 标题“选择用户”、`width 800px`、`top 5vh`、`append-to-body` | 完全一致 | 一致 |
| 查询 | 用户名称/手机号码输入框；搜索/重置 | 完全一致 | 一致 |
| 表格 | 多选 55、用户名称、用户昵称、邮箱、手机号码、状态 `DictTag sys_normal_disable`、创建时间 `parseTime(createTime)` 180；`height="260px"`；`@row-click="clickRow"` 调用 `toggleRowSelection(row)` | 完全一致（`TableInstance.toggleRowSelection`） | 一致 |
| 分页 | `pageNum/pageSize` | 复用 `Pagination` | 一致 |
| 提交 | 未选用户提示“请选择要分配的用户”；否则 `authUserSelectAll({ roleId, userIds: ids.join(',') })` → 提示接口 `res.msg` → 关闭 → `emit('ok')` | 完全一致 | 一致 |
| footer | 确定/取消 | 完全一致（`AppButton`） | 一致 |

### 5. Vue3 / Element Plus 适配差异

1. **弹窗**：`:visible.sync` → `v-model`；保留原 `append-to-body` 与未加 `destroy-on-close`（与 Vue2 行为一致，维持树/表格引用）。
2. **树组件**：`this.$refs.menu.store.nodesMap[id].expanded = value` 不再直接操作内部 store，改用公开的 `tree.getNode(id)?.expand()/collapse()`；`setCheckedNodes(选项列表)` 改用 `setCheckedKeys(递归收集全部 id / [])`（Element Plus 的 `_setCheckedKeys` 同样执行父子级联）；`getNode`/`getCheckedKeys`/`getHalfCheckedKeys`/`setChecked` 类型通过 `TreeInstance` 约束。
3. **表单项**：`el-radio :label` → `:value`；`el-date-picker` `value-format` 由 `yyyy-MM-dd` 改为 Day.js 格式 `YYYY-MM-DD`；`el-switch` 的 `v-model` 直接绑定 `scope.row.status`，`@change` 不传值改为触发 `handleStatusChange(scope.row)`。
4. **插槽**：`slot-scope="scope"` → `#default="scope"`；`slot="footer"` → `<template #footer>`。
5. **图标/按钮**：Element UI 字体图标 → `lucide-vue-next`（`Plus/Pencil/Search/Trash2/Download/MoreHorizontal/UserRound/CircleCheck/CircleHelp/X`）；工具栏与弹窗 footer 使用 `AppButton`；表格行内与分页操作使用 `el-button link`。
6. **表单校验/提交**：`this.$refs.form.validate(valid => ...)` → `formRef.value.validate()` Promise 风格，提交前统一执行 `form.value.menuIds = getMenuAllCheckedKeys()`（已选 + 半选父节点），与 Vue2 一致。
7. **权限渲染**：页面按钮沿用 `v-hasPermi`；下拉菜单中的“分配用户”使用 `v-if="checkPermi(['system:role:edit'])"`（复用 `@/utils/permission`），避免在 `el-dropdown-item` 组件上使用指令触发 Vue 运行时告警，权限语义不变。
8. **页面结构**：套用 `AppPageHeader` + `AppCard` 查询区/表格区 Dark SaaS 模板，保留原字段与交互，补充窄屏响应式样式。
9. **标签关闭**：沿用项目既有 `@/utils/tab` 的 `tab.closeOpenPage({ path: '/system/role' })`，行为与原 `$tab.closeOpenPage` 一致。

---

## 三、测试与验证结果

### 1. 静态检查与构建（已实际执行）

在 `frontend-v3` 目录执行：

| 命令 | 结果 |
| --- | --- |
| `npm run type-check` | 通过（exit 0） |
| `npm run lint` | 通过（exit 0，仅既有 `notice/DetailView.vue` 的 `v-html` warning 1 条，本模块 0 error） |
| `npm run build` | 通过（exit 0），产物包含 `role`、`authUser`、`selectUser` 页面 chunk；仅既有大 chunk / 动态导入提示 |

首次检查发现并修复的 TypeScript 问题（均在本模块内）：
- `authUser.vue` / `selectUser.vue` 选择项 id 过滤的谓词类型收窄为 `number`；
- `index.vue` 移除未使用导入 `DictTag`，并实际调用 `getMenuAllCheckedKeys()` 赋值 `form.menuIds`（补齐原 Vue2 的提交逻辑）；
- 修改/数据权限/分配用户处 `roleId` 统一取 `row?.roleId ?? ids.value[0]`，消除 `number | number[]` 类型错误。

### 2. 浏览器端到端验证（已实际执行，A~M 共 13 个场景全部通过）

验证方式：临时目录（`C:\Users\38625\AppData\Local\Temp\n7-role-e2e`）启动 Node mock 后端（端口 18099，按原若依接口模拟角色/用户/菜单树/部门树/字典并记录请求）+ `VITE_PROXY_TARGET` 指向 mock 的 Vite dev server（端口 5180）+ 无头 Chrome（CDP 端口 19223，1440×900），注入 mock `Admin-Token` 后真实驱动页面交互；验证完毕已关闭进程、删除临时目录，确认 5180/18099/19223 无 LISTENING（仅残留 TIME_WAIT）。

覆盖项与关键证据摘要：

- **A 首屏**：`/system/role` 表格 10 行（roleId 1~10），roleId=1 行无修改/删除/更多，其他行完整；10 个状态开关；分页 `Total 12`；字典 `sys_normal_disable` 选项 `正常/停用`；请求 `/getInfo`、`/getRouters`、`/system/role/list`、字典接口。
- **B 查询与重置**：`roleName=测试` 过滤得 roleId=3；`roleKey=sales` 得 roleId=5；状态“停用”得 roleId 3,6；真实点选日期范围 `2026-12-01 ~ 2026-12-05`，请求带 `params[beginTime]`/`params[endTime]` 并得 roleId 1~5；重置清空后恢复 12 条。
- **C 分页**：第 2 页请求 `pageNum=2`，渲染 roleId 11,12。
- **D 新增校验与提交**：弹窗“添加角色”；空提交出现“角色名称不能为空”“权限字符不能为空”，未发 POST；勾选菜单父节点联动子节点、取消叶子后父节点半选；`POST /system/role` body 含 `roleName/roleKey/roleSort=0/dataScope="1"/menuCheckStrictly=true/menuIds=[1,100,1000,1001,1002,101,1010]`（含半选父 1、100）；提示“新增成功”，列表刷新为 13 条。
- **E 修改回显与提交**：请求 `GET /system/role/2` 与 `/system/menu/roleMenuTreeselect/2`；回显名称/权限字符/顺序/状态/备注，菜单树已勾选角色查询与角色新增且父节点半选；改名后 `PUT /system/role` 带 `menuIds=[1,100,1000,1001]`，提示“修改成功”。
- **F 数据权限**：请求 `GET /system/role/2` 与 `/system/role/deptTree/2`；标题“分配数据权限”，角色名称/权限字符禁用，5 个权限范围选项；选“自定数据权限”显示部门树并联动勾选/半选；`PUT /system/role/dataScope` body `dataScope:"2"`、`deptIds=[100,101,103,105]`（含半选父 100）、`deptCheckStrictly:true`，提示“修改成功”；重开回显已选与半选状态；切非“2”隐藏树、切回“自定”清空勾选；取消不发请求。
- **G 状态切换**：点击开关确认框 `确认要"停用""仓库管理员"角色吗？`；取消后开关回滚、无请求；确认后 `PUT /system/role/changeStatus` body `{roleId:4,status:"1"}`，提示“停用成功”。
- **H 删除**：未选行时工具栏修改/删除禁用；勾选 roleId=10 后启用；工具栏删除确认框 `是否确认删除角色编号为"10"的数据项？`；行内删除确认后 `DELETE /system/role/10`，提示“删除成功”，列表刷新不含 roleId=10，工具栏恢复禁用。
- **I 分配用户入口**：行内更多 → 分配用户跳转 `/system/role-auth/user/2`，请求 `allocatedList?pageNum=1&pageSize=10&roleId=2`，表格 10 行、`Total 11`，工具栏未选时批量取消禁用。
- **J 分配用户页**：用户名/手机号查询带 `roleId` 且结果正确；行内取消确认框 `确认要取消该用户"user05"角色吗？`，确认后 `PUT /system/role/authUser/cancel` body `{"userId":5,"roleId":"2"}`，提示“取消授权成功”并刷新；批量取消确认框 `是否取消选中用户授权数据项？`，确认后 `PUT /system/role/authUser/cancelAll?roleId=2&userIds=6,7`，提示成功并刷新。
- **K 选择用户弹窗**：打开请求 `unallocatedList?pageNum=1&pageSize=10&roleId=2`，标题“选择用户”、10 行、`Total 17`；未选确定提示“请选择要分配的用户”且无请求；查询/重置正常；点击行触发选中；确定后 `PUT /system/role/authUser/selectAll?roleId=2&userIds=12,13`，提示接口 msg，弹窗关闭且父页重查；重开弹窗选中状态清空。
- **L 关闭返回**：点击“关闭”回到 `/system/role` 并重新请求角色列表。
- **M 运行期异常**：页面 `console.error` 0 条、未捕获异常 0 条、HTTP >= 400 0 条；共记录 49 个页面请求。

### 3. E2E 后的最小调整及验证边界

- E2E 全部通过后，仅将下拉项“分配用户”的权限写法由 `v-hasPermi` 调整为 `v-if="checkPermi(['system:role:edit'])"`，以消除测试中观察到的 Element Plus `ElDropdownItem` 运行时指令告警（607 条 warning，无功能影响）。
- 该一行调整后已重新执行 `type-check`/`lint`/`build` 全部通过；**未在浏览器中重新回放 E2E**，但权限判断逻辑与原指令等价（mock 为 `*:*:*` 管理员权限）。
- 控制台 warning（非 error）：首屏路由动态注册前 `No match found for location with path "/system/role"` 一次（既有路由守卫行为）；`routes.ts` 中未迁移模块（`system/user/authRole`、`monitor/job/log`、`tool/gen/editTable`）回退 404 提示，与角色模块无关；场景 D 故意触发前端校验时 `handleAdd` catch 打印的 `console.warn`，属预期。

### 4. 未验证项与遗留问题

- 未连接真实 Java 后端联调，接口契约以 mock 按若依原约定验证；真实后端返回字段（尤其 `getRole` 是否返回 `menuCheckStrictly/deptCheckStrictly`、`roleMenuTreeselect` 顶层 `menus/checkedKeys`、`deptTree/{roleId}` 顶层 `depts/checkedKeys`）需联调确认。
- 导出功能仅验证按钮/调用路径未报错，未解析真实 `role_*.xlsx` 文件内容（依赖既有 `download` 公共方法）。
- 未做真实非管理员权限角色下的按钮隐藏与下拉项隐藏 E2E（沿用 `v-hasPermi`/`checkPermi`，与已迁移模块一致）。
- 用户管理 `system/user`、用户授权角色相关页面尚未迁移，不在本模块范围。

---

## 四、下一步

- 等待确认后继续迁移下一个系统管理模块（候选：用户管理 `system/user`、操作日志 `monitor/operlog` 等）。
