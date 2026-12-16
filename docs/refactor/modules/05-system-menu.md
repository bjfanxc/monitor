# 业务模块迁移报告 05：系统管理 - 菜单管理

- 迁移日期：2026-12-16
- 原页面：`monitor-ui/src/views/system/menu/index.vue`（Vue2 + Element UI，树形表格 + 图标选择）
- 新页面：`frontend-v3/src/views/system/menu/index.vue`
- 路由：后端菜单 `component: "system/menu/index"` → `/system/menu`
- 状态：**已完成本模块迁移与自动化浏览器验证，等待确认后继续下一个模块**

---

## 一、修改文件清单

| 文件 | 操作 | 说明 |
| --- | --- | --- |
| `frontend-v3/src/api/system/menu.ts` | 新建 | 菜单 API 与类型定义（`listMenu/getMenu/treeselect/roleMenuTreeselect/addMenu/updateMenu/updateMenuSort/delMenu`），接口路径/方法/参数与原 `api/system/menu.js` 一致 |
| `frontend-v3/src/views/system/menu/index.vue` | 新建 | 菜单管理页面完整迁移（树形表格、查询、新增/行内新增、修改、删除、保存排序、展开/折叠、图标选择、字段条件显隐、RightToolbar、表单校验） |
| `docs/refactor/modules/05-system-menu.md` | 新建 | 本迁移报告 |

未修改原 Vue2 项目、未修改后端接口、未新增/升级依赖、未改动路由与权限架构、未影响其他业务页面；复用了既有的 `TreeSelect`、`IconSelect`、`SvgIcon`、`DictTag`、`RightToolbar`、`AppButton`、`AppCard`、`AppPageHeader`。

---

## 二、核心实现说明

### 1. API 层（`src/api/system/menu.ts`）

| 函数 | 接口 | 方法 | 参数/返回 |
| --- | --- | --- | --- |
| `listMenu(query?)` | `/system/menu/list` | GET | `params: query`，返回 `ApiResponse<SysMenu[]>`（列表接口返回 `data` 数组，无分页） |
| `getMenu(menuId)` | `/system/menu/{menuId}` | GET | 路径参数，返回菜单详情 |
| `treeselect()` | `/system/menu/treeselect` | GET | 返回菜单树形下拉数据（保留 API 兼容） |
| `roleMenuTreeselect(roleId)` | `/system/menu/roleMenuTreeselect/{roleId}` | GET | 返回角色菜单树（保留 API 兼容，供后续角色模块复用） |
| `addMenu(data)` | `/system/menu` | POST | `data: SysMenu` |
| `updateMenu(data)` | `/system/menu` | PUT | `data: SysMenu` |
| `updateMenuSort(data)` | `/system/menu/updateSort` | PUT | `data: { menuIds, orderNums }`（逗号拼接字符串） |
| `delMenu(menuId)` | `/system/menu/{menuId}` | DELETE | 路径参数 |

### 2. 菜单管理页（`views/system/menu/index.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 查询条件 | 菜单名称 `menuName`、状态 `status`（字典 `sys_normal_disable`） | 完全一致（`el-form` + `.query-toolbar`） | 一致 |
| 列表数据 | `listMenu(queryParams)` → `handleTree(response.data, 'menuId')`，无分页 | 完全一致；列表为空时使用 `[]` 兜底 | 一致 |
| 原始排序记录 | 递归记录 `originalOrders[menuId] = orderNum` | 完全一致（`recordOriginalOrders` 递归记录，key 转为字符串） | 一致 |
| 工具栏 | 新增（`system:menu:add`）、保存排序（`system:menu:edit`）、展开/折叠（无权限限制）、RightToolbar（显隐搜索/刷新） | 完全一致（`AppButton` + `v-hasPermi`） | 一致 |
| 树形表格 | `row-key="menuId"`、`:default-expand-all="isExpandAll"`（默认 `false` 折叠）、`:tree-props="{children:'children',hasChildren:'hasChildren'}"`，`v-if="refreshTable"` | 完全一致 | 一致 |
| 表格列 | 菜单名称（宽 220，`SvgIcon` + 名称）、类型（宽 100：目录/菜单/外链/按钮 tag）、排序（宽 200，行内 `el-input-number :min="0"`）、权限标识 `perms`（show-overflow-tooltip）、组件路径 `component`（show-overflow-tooltip）、状态（宽 80，`DictTag`）、操作（宽 200，修改/新增/删除） | 完全一致 | 一致 |
| 类型标签规则 | 目录 primary、菜单 success、外链 danger（`isFrame === '0'`）、按钮 warning | 完全一致（模板条件判断） | 一致 |
| 新增弹窗 | 标题“添加菜单”，`width 680px`、`append-to-body`；`handleAdd(row?)`：重置表单 → 请求 `listMenu()` 生成上级菜单选项（`[{ menuId: 0, menuName: '主类目', children: handleTree(data, 'menuId') }]`）→ 若传 row 则 `form.parentId = row.menuId` 否则 `0` → 打开弹窗 | 完全一致 | 一致 |
| 修改弹窗 | 标题“修改菜单”；重置 → 加载上级菜单选项 → `getMenu(menuId)` 回显（`{ ...默认表单, ...response.data }`）→ 打开弹窗 | 完全一致 | 一致 |
| 默认表单值 | `menuId: undefined, parentId: 0, menuName: undefined, icon: undefined, menuType: 'M', orderNum: undefined, isFrame: '1', isCache: '0', visible: '0', status: '0'` | 完全一致（`createDefaultForm()`） | 一致 |
| 字段条件显隐 | 菜单图标/是否外链/路由地址/显示状态/菜单状态：`menuType !== 'F'`；组件路径/路由名称/路由参数/是否缓存：`menuType === 'C'`；权限字符 `perms`：`menuType !== 'M'`；其余（菜单名称/显示排序/菜单类型/上级菜单）始终显示 | 完全一致（模板 `v-if`） | 一致 |
| 菜单图标 | `el-popover`（trigger click，width 460）+ `IconSelect`，`el-input` readonly 展示已选图标 + 前缀图标；`form.icon` 绑定；每次打开 popover 调用 `IconSelect.reset()` | 复用项目公共组件 `IconSelect`，通过 `defineExpose({ reset })` 与 `@selected` 保持相同交互 | 一致 |
| 上级菜单字段 | `Treeselect` 绑定 `form.parentId`，`show-count`，`normalizer` 将 `menuId/menuName/children` 映射为 `id/label/children` 并删除空 `children` 数组 | 使用项目内 `TreeSelect` 组件，`:show-count="true"`，`normalizer` 逻辑一致 | 一致 |
| 表单校验 | `menuName` required “菜单名称不能为空”；`orderNum` required “菜单顺序不能为空”；`path` required “路由地址不能为空” | 完全一致 | 一致 |
| 各字段 tooltip | 路由名称/是否外链/路由地址/组件路径/权限字符/路由参数/是否缓存/显示状态/菜单状态均带原 tooltip 说明 | 完全一致（`labelTips` 常量为原 tooltip 文案，`#label` 插槽 + `CircleHelp` 图标） | 一致 |
| 提交 | 有 `menuId` → `updateMenu` + “修改成功”；否则 `addMenu` + “新增成功”；关闭弹窗并刷新列表 | 完全一致 | 一致 |
| 保存排序 | 递归对比当前 `orderNum` 与 `originalOrders`，收集变更 `menuIds/orderNums`；无变更提示“未检测到排序修改”；有变更调用 `updateMenuSort`，成功后提示“排序保存成功”并重新记录原始排序 | 完全一致 | 一致 |
| 删除 | 确认文案 `是否确认删除名称为"${row.menuName}"的数据项？`；确认后 `delMenu(row.menuId)`，成功提示“删除成功”并刷新列表 | 完全一致 | 一致 |
| 展开/折叠 | `refreshTable=false` → 切换 `isExpandAll` → `nextTick` 设回 `true` 重渲染树表 | 完全一致（默认折叠） | 一致 |
| 字典 | `dicts: ['sys_show_hide', 'sys_normal_disable']` 混入 | `onMounted` 调用 `useDict('sys_show_hide', 'sys_normal_disable')` 写入本地响应式字典 | 一致 |

### 3. Vue3 / Element Plus 适配差异（均为语义等价修正，不改业务规则）

1. **弹窗显隐**：`:visible.sync` → `v-model`，补充 `destroy-on-close`。
2. **插槽语法**：`slot-scope="scope"` → `#default="scope"`，底部 `slot="footer"` → `<template #footer>`，表单项 `slot="label"` → `<template #label>`。
3. **树选择组件**：`@riophae/vue-treeselect` → 项目公共组件 `@/components/TreeSelect/index.vue`；通过等价的 `normalizer` 保持 `menuId/menuName/children` 映射与空 `children` 删除逻辑，`show-count` 保留。
4. **图标选择**：原页面使用 svg-icon + 自研 select 面板，新页面复用项目已有 `IconSelect` 公共组件（来自 `@/layout/utils/menuIcon` 的图标清单），保留 `el-popover` 点击触发、只读输入框回显与选中后回填 `form.icon` 的交互。
5. **按钮**：行内 `type="text"` → `link`；工具栏/弹窗按钮统一使用 `AppButton`，图标改为 `lucide-vue-next`：`Plus/Check/ChevronsUpDown/Pencil/Search/Trash2/CircleHelp`。
6. **单选框**：`el-radio :label="..."` → `:value="..."`（字典项与固定值均统一）。
7. **表单校验**：改为 `await formRef.value.validate()`，失败返回；重置采用重建默认表单对象 + `nextTick(() => formRef.value?.clearValidate())`。
8. **模板引用**：`this.$refs.form/queryForm/iconSelect` → `ref<FormInstance>()` 与 `ref<InstanceType<typeof IconSelect> | null>(null)`。
9. **工具函数**：`this.handleTree/resetForm` → 从 `@/utils/ruoyi` 导入。
10. **弹窗数据加载时序**：新增/修改均先重置表单、再加载上级菜单选项；修改时等待 `getMenu` 返回后回显再打开弹窗，避免先打开后回显造成的闪烁与校验态残留。
11. **新增按钮防传参**：工具栏新增使用 `@click="handleAdd()"`，避免点击事件对象被当作 `row` 传入；行内新增使用 `@click="handleAdd(scope.row)"`。
12. **页面结构**：按 `frontend-v3` Dark SaaS 规范使用 `AppPageHeader` + `AppCard` 查询区/表格区，保留原有交互与字段布局，并补充 768px 以下响应式样式。

---

## 三、测试与验证结果

### 1. 静态检查与构建（已实际执行，均通过）

在 `frontend-v3` 目录执行：

| 命令 | 结果 |
| --- | --- |
| `npm run type-check` | 通过（exit 0） |
| `npm run lint` | 通过（exit 0） |
| `npm run build` | 通过（exit 0），构建产物包含菜单页面 chunk |

### 2. 浏览器端到端验证（已实际执行，13/13 通过）

验证方式：临时目录启动 Node mock 后端（端口 18099，按原若依接口返回结构模拟菜单数据与查询过滤）+ `VITE_PROXY_TARGET` 指向 mock 的 Vite dev server（端口 5180）+ 无头 Chrome（CDP，1440×900），注入 mock `Admin-Token` 后真实驱动页面交互；验证完毕已终止进程、删除临时脚本与浏览器配置目录，确认 5180/18099/19223 无监听（仅 TIME_WAIT）。

覆盖项（全部通过）：

- **首屏加载**
  - 标题“菜单管理 / SYSTEM”显示；首屏调用 `GET /system/menu/list` 与 2 次字典请求（`sys_show_hide`、`sys_normal_disable`）。
  - 默认折叠仅渲染 1 行可见数据（系统管理），目录/正常标签正确，行内渲染排序输入框。
- **展开 / 折叠**
  - 展开后可见 5 行，用户管理=菜单、菜单查询=按钮、岗位管理=停用/菜单标签正确；再次折叠恢复 1 行，再展开恢复 5 行。
- **查询 / 重置**
  - 按菜单名称“用户”查询：过滤为 1 行“用户管理”，`GET /system/menu/list` 携带 `menuName=用户`。
  - 重置：清空输入并恢复全量；按状态“停用”查询：过滤为 1 行“岗位管理”，请求携带 `status=1`；再次重置恢复全量。
- **RightToolbar**
  - 点击隐藏搜索后查询表单 `display:none`；点击显示搜索后恢复。
- **保存排序**
  - 未修改排序时点击“保存排序”提示“未检测到排序修改”，且不调用 `updateSort`。
  - 将“菜单管理”排序改为 5 后点击“保存排序”，调用 `PUT /system/menu/updateSort`，请求体 `{ menuIds: "3", orderNums: "5" }`，提示“排序保存成功”；再次点击提示“未检测到排序修改”，确认原始排序已重新记录。
- **新增菜单**
  - 点击工具栏“新增”打开“添加菜单”弹窗，触发 `GET /system/menu/list` 加载上级菜单；上级菜单树默认回显“主类目”。
  - 目录类型默认显示字段（菜单图标/菜单名称/显示排序/是否外链/路由地址/显示状态/菜单状态）与隐藏字段（组件路径/权限字符/路由名称/路由参数/是否缓存）正确；默认单选为目录、否、显示、正常。
  - 空提交触发“菜单名称不能为空 / 菜单顺序不能为空 / 路由地址不能为空”。
  - 切换菜单类型“菜单”：出现组件路径/权限字符/路由名称/路由参数/是否缓存，默认是否缓存为“缓存”；切换“按钮”：隐藏图标/是否外链/路由地址/组件路径/路由名称/路由参数/是否缓存/显示状态/菜单状态，保留菜单名称/显示排序/权限字符。
  - 图标选择：打开 popover 渲染图标列表，点击 `user` 图标后只读输入框回填 `user`。
  - 上级菜单交互：展开“主类目”后选择“系统管理”，弹窗回显更新为“系统管理”。
  - 提交 `POST /system/menu`：请求体字段与预期全部一致（`menuName=测试菜单、menuType='C'、orderNum=9、path='test'、component='system/test/index'、perms='system:test:list'、routeName='Test'、query='{"id":1}'、isFrame='1'、isCache='1'、visible='0'、status='0'、parentId=1、icon='user'`），提示“新增成功”，弹窗关闭，表格刷新显示 6 行并新增“测试菜单”行（标签=菜单、权限标识正确）。
- **行内新增**
  - 行内点击“系统管理”行的“新增”打开“添加菜单”弹窗，上级菜单回显“系统管理”；点击取消关闭弹窗且不产生 POST 请求。
- **修改菜单**
  - 行内点击“用户管理”的“修改”打开“修改菜单”弹窗，调用 `GET /system/menu/2`，上级菜单回显“系统管理”。
  - 表单回显完整（菜单名称/排序/路由地址/组件路径/权限字符/路由名称，单选：菜单类型=菜单、是否外链=否、是否缓存=缓存、显示状态=显示、菜单状态=正常）。
  - 修改名称为“用户管理2”后提交 `PUT /system/menu`，请求体含 `menuId=2、menuName='用户管理2'、menuType='C'、path='user'` 等，提示“修改成功”，弹窗关闭，表格刷新显示“用户管理2”。
- **删除菜单**
  - 点击“菜单查询”删除，确认框文案为 `是否确认删除名称为"菜单查询"的数据项？`。
  - 确认后调用 `DELETE /system/menu/4`，提示“删除成功”，表格刷新移除该行（剩余 5 行）。
- **主题与稳定性**
  - 默认 Dark SaaS 主题生效（`data-theme="dark"` 且 `html.dark`）；1440 视口无横向溢出。
  - 全流程无 `console.error`、无未捕获异常、无 HTTP 4xx/5xx 响应。

> 说明：以上浏览器验证基于本地 mock 后端，验证了页面交互、请求路径/方法/参数/请求体、文案与基础样式；**未连接真实后端联调**。

---

## 四、遗留问题与未验证项

1. **真实后端未联调**：当前仅通过 mock 按原若依返回结构验证，真实环境中的菜单权限下发、真实菜单层级数据、`/system/menu/updateSort` 与菜单新增/修改后动态路由刷新需联调确认。
2. **`treeselect()` / `roleMenuTreeselect(roleId)` 仅保留 API 封装**：本页面未调用这两个接口（原页面同样未在本页调用），将在后续角色管理模块中按实际使用验证。
3. **图标清单差异**：`IconSelect` 复用项目既有 `menuIconNames` 清单，图标集合可能与 Vue2 项目内 svg-icon 全量清单不完全一致，需结合产品确认是否补齐所需图标。
4. **移动端小屏人工回归未执行**：已编写 768px 以下查询区/工具栏与弹窗响应式样式，但自动化仅在 1440×900 视口验证。
5. **树节点单行折叠箭头未逐一点击验证**：自动化验证了工具栏“展开/折叠”对整棵树的折叠/展开（Element Plus 通过隐藏子行实现，已按可见行断言），未逐一点击节点箭头，也未对超长菜单树做性能压测。
6. **既有全局问题沿用**：Element Plus 未配置中文 locale 等全局事项非本模块引入，未在本模块中擅自修改。

---

## 五、下一步

菜单管理模块迁移已完成并验证。请确认是否继续迁移下一个系统管理模块（按既定流程：逐模块迁移 → 静态检查 → 浏览器验证 → 输出模块报告 → 等待确认）。
