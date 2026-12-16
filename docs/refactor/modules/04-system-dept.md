# 业务模块迁移报告 04：系统管理 - 部门管理

- 迁移日期：2026-12-16
- 原页面：`monitor-ui/src/views/system/dept/index.vue`（Vue2 + Element UI，树形表格）
- 新页面：`frontend-v3/src/views/system/dept/index.vue`
- 路由：后端菜单 `component: "system/dept/index"` → `/system/dept`
- 状态：**已完成本模块迁移与自动化浏览器验证，等待确认后继续下一个模块**

---

## 一、修改文件清单

| 文件 | 操作 | 说明 |
| --- | --- | --- |
| `frontend-v3/src/api/system/dept.ts` | 新建 | 部门 API 与类型定义（`listDept/listDeptExcludeChild/getDept/addDept/updateDept/updateDeptSort/delDept`），接口路径/方法/参数与原 `api/system/dept.js` 一致 |
| `frontend-v3/src/views/system/dept/index.vue` | 新建 | 部门管理页面完整迁移（树形表格、查询、新增/行内新增、修改、删除、保存排序、展开/折叠、RightToolbar、表单校验） |
| `docs/refactor/modules/04-system-dept.md` | 新建 | 本迁移报告 |

未修改原 Vue2 项目、未修改后端接口、未新增/升级依赖、未改动路由与权限架构、未影响其他业务页面。

---

## 二、核心实现说明

### 1. API 层（`src/api/system/dept.ts`）

| 函数 | 接口 | 方法 | 参数/返回 |
| --- | --- | --- | --- |
| `listDept(query?)` | `/system/dept/list` | GET | `params: query`，返回 `ApiResponse<SysDept[]>`（列表接口返回 `data` 数组，无分页） |
| `listDeptExcludeChild(deptId)` | `/system/dept/list/exclude/{deptId}` | GET | 路径参数，返回可选上级部门列表 |
| `getDept(deptId)` | `/system/dept/{deptId}` | GET | 路径参数，返回详情（含 `parentName`） |
| `addDept(data)` | `/system/dept` | POST | `data: SysDept` |
| `updateDept(data)` | `/system/dept` | PUT | `data: SysDept` |
| `updateDeptSort(data)` | `/system/dept/updateSort` | PUT | `data: { deptIds, orderNums }`（逗号拼接字符串） |
| `delDept(deptId)` | `/system/dept/{deptId}` | DELETE | 路径参数 |

### 2. 部门管理页（`views/system/dept/index.vue`）

| 功能 | Vue2 原页面 | Vue3 新页面 | 对齐情况 |
| --- | --- | --- | --- |
| 查询条件 | 部门名称 `deptName`、状态 `status`（字典 `sys_normal_disable`） | 完全一致（`el-form` + `.query-toolbar`） | 一致 |
| 列表数据 | `listDept(queryParams)` → `handleTree(response.data, 'deptId')`，无分页 | 完全一致；列表为空时使用 `[]` 兜底 | 一致 |
| 原始排序记录 | 递归记录 `originalOrders[deptId] = orderNum` | 完全一致（`recordOriginalOrders` 递归记录） | 一致 |
| 工具栏 | 新增（`system:dept:add`）、保存排序（`system:dept:edit`）、展开/折叠（无权限限制）、RightToolbar（显隐搜索/刷新） | 完全一致（`AppButton` + `v-hasPermi`） | 一致 |
| 树形表格 | `row-key="deptId"`、`default-expand-all`、`:tree-props="{children:'children',hasChildren:'hasChildren'}"`，`v-if="refreshTable"` | 完全一致 | 一致 |
| 表格列 | 部门名称 `deptName`（宽 260）、排序 `orderNum`（宽 200，行内 `el-input-number :min="0"`）、状态（宽 100，`DictTag`）、创建时间（宽 200，`parseTime`）、操作（修改/新增/删除，删除仅 `parentId != 0` 显示） | 完全一致 | 一致 |
| 操作列按钮 | 修改 `handleUpdate(row)`、新增 `handleAdd(row)`、删除 `handleDelete(row)`（无权限限制外均按原权限标识） | 完全一致 | 一致 |
| 新增弹窗 | 标题“添加部门”，`width 600px`、`append-to-body`；`handleAdd(row?)`：重置表单 → 若传 row 则 `form.parentId = row.deptId` → 打开弹窗 → 请求 `listDept()` 生成 `deptOptions` | 完全一致 | 一致 |
| 修改弹窗 | 标题“修改部门”；`getDept(deptId)` 回显 → 打开弹窗 → `listDeptExcludeChild(deptId)` 加载选项；若选项为空则补入 `{ deptId: parentId, deptName: parentName, children: [] }` | 完全一致 | 一致 |
| 上级部门字段 | `form.parentId !== 0` 时显示，`Treeselect` 绑定 `form.parentId`，`normalizer` 将 `deptId/deptName/children` 映射为 `id/label/children` 并删除空 `children` 数组 | 使用项目内 `TreeSelect` 组件，`normalizer` 逻辑一致 | 一致 |
| 表单字段 | 上级部门 `parentId`、部门名称 `deptName`、显示排序 `orderNum`、负责人 `leader`（maxlength 20）、联系电话 `phone`（maxlength 11）、邮箱 `email`（maxlength 50）、部门状态 `status` 单选（默认 `'0'`） | 完全一致 | 一致 |
| 表单校验 | `parentId/deptName/orderNum` required；手机号 `pattern /^1[3|4|5|6|7|8|9][0-9]\d{8}$/`；邮箱 `type: 'email'`；文案与原页面一致 | 完全一致 | 一致 |
| 提交 | 有 `deptId` → `updateDept` + “修改成功”；否则 `addDept` + “新增成功”；关闭弹窗并刷新列表 | 完全一致 | 一致 |
| 保存排序 | 递归对比当前 `orderNum` 与 `originalOrders`，收集变更 `deptIds/orderNums`；无变更时提示“未检测到排序修改”；有变更调用 `updateDeptSort`，成功后提示“排序保存成功”并重新记录原始排序 | 完全一致 | 一致 |
| 删除 | 仅非根部门显示；确认文案 `是否确认删除名称为"${row.deptName}"的数据项？`；确认后 `delDept(row.deptId)`，成功提示“删除成功”并刷新列表 | 完全一致 | 一致 |
| 展开/折叠 | `refreshTable=false` → 切换 `isExpandAll` → `nextTick` 设回 `true` 重渲染树表 | 完全一致 | 一致 |
| 字典 | `dicts: ['sys_normal_disable']` 混入 | `onMounted` 调用 `useDict('sys_normal_disable')` 写入本地响应式字典 | 一致 |

### 3. Vue3 / Element Plus 适配差异（均为语义等价修正，不改业务规则）

1. **弹窗显隐**：`:visible.sync` → `v-model`。
2. **插槽语法**：`slot-scope="scope"` → `#default="scope"`，底部 `slot="footer"` → `<template #footer>`。
3. **树选择组件**：`@riophae/vue-treeselect` 及其 CSS → 项目公共组件 `@/components/TreeSelect/index.vue`；通过等价的 `normalizer` 保持 `deptId/deptName/children` 映射与空 `children` 删除逻辑。
4. **按钮**：行内 `type="text"` → `link`；工具栏/弹窗按钮统一使用 `AppButton`（保留原禁用/加载状态与图标语义，图标改为 `lucide-vue-next`：`Plus/Check/ChevronsUpDown/Pencil/Search/Trash2`）。
5. **单选框**：`el-radio :label="dict.value"` → `:value="dict.value"`。
6. **表单校验**：改为 `await formRef.value.validate()`，失败返回；重置采用重建默认表单对象 + `nextTick(() => formRef.value?.clearValidate())`。
7. **模板引用**：`this.$refs.form/queryForm` → `ref<FormInstance>()`。
8. **工具函数**：`this.handleTree/parseTime/resetForm` → 从 `@/utils/ruoyi` 导入。
9. **删除按钮显示条件**：模板 `v-if="scope.row.parentId != 0"` 由 `canDeleteDept(row)`（`Number(row.parentId) !== 0`）实现，语义一致。
10. **新增按钮防传参**：工具栏新增使用 `@click="handleAdd()"`，避免点击事件对象被当作 `row` 传入。
11. **页面结构**：按 `frontend-v3` Dark SaaS 规范使用 `AppPageHeader` + `AppCard` 查询区/表格区，保留原有交互与字段布局，并补充 768px 以下响应式样式。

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

- `dept/index.vue` 中 `el-col` 的 `v-if` 属性顺序触发 ESLint `vue/attributes-order` 告警，已调整 `v-if` 在 `:span` 之前。

### 2. 浏览器端到端验证（已实际执行，49/49 通过）

验证方式：临时目录启动 Node mock 后端（端口 18099，按原若依接口返回结构模拟）+ `VITE_PROXY_TARGET` 指向 mock 的 Vite dev server（端口 5180）+ 无头 Chrome（CDP，1440×900），注入 mock `Admin-Token` 后真实驱动页面交互；验证完毕已终止进程并清理临时脚本与浏览器配置目录。

覆盖项（全部通过）：

- **首屏渲染与基线**
  - 标题“部门管理 / SYSTEM”显示；首屏调用 `GET /system/dept/list` 与 `GET /system/dict/data/type/sys_normal_disable`。
  - 树形表格默认展开全部 5 行，正确渲染部门名称、状态标签（正常/停用）、创建时间格式化。
  - 根部门（`parentId=0`）不显示删除按钮；其余 4 个非根部门均显示删除按钮。
  - 默认 Dark SaaS 主题生效；1440 视口无横向溢出。
- **查询 / 重置**
  - 按部门名称“研发”查询：过滤为 1 行“研发部门”，请求携带 `deptName`。
  - 重置：清空输入并恢复 5 行，请求不携带 `deptName`。
  - 按状态“停用”查询：过滤为 1 行“长沙分公司”，请求携带 `status=1`；重置恢复全量。
- **RightToolbar**
  - 点击隐藏搜索后查询表单 `display:none`；点击显示搜索后恢复。
- **展开 / 折叠**
  - 点击“展开/折叠”后可见行数由 5 变为 1；再次点击恢复为 5。
- **新增部门**
  - 点击工具栏“新增”打开“添加部门”弹窗，同时请求 `GET /system/dept/list` 加载上级部门选项。
  - 弹窗包含上级部门、部门名称、显示排序、负责人、联系电话、邮箱、部门状态全部字段，默认状态单选为“正常”。
  - 空提交触发“上级部门不能为空 / 部门名称不能为空 / 显示排序不能为空”。
  - 选择上级部门“若依科技”，填写字段后提交 `POST /system/dept`，请求体字段与默认值正确（`parentId=100、deptName=测试部门、orderNum=9、status='0'` 等），提示“新增成功”，弹窗关闭，表格刷新为 6 行。
- **行内新增**
  - 行内点击“新增”打开“添加部门”弹窗，并预填上级部门为当前行“深圳分公司”；取消可正常关闭。
- **修改部门**
  - 行内点击“修改”打开“修改部门”弹窗，调用 `GET /system/dept/104` 与 `GET /system/dept/list/exclude/104`。
  - 表单回显完整（负责人/电话/邮箱/状态）；当排除子部门接口返回空数组时，兜底补入 `parentName` 节点，上级部门正确回显“深圳分公司”。
  - 非法手机号/邮箱触发“请输入正确的手机号码 / 请输入正确的邮箱地址”校验。
  - 修正后提交 `PUT /system/dept`，请求体字段正确，提示“修改成功”，弹窗关闭，表格刷新显示“市场部门改”。
- **保存排序**
  - 未修改排序时点击“保存排序”提示“未检测到排序修改”，且不调用接口。
  - 将“研发部门”排序改为 7 后点击“保存排序”，调用 `PUT /system/dept/updateSort`，请求体 `{ deptIds: "103", orderNums: "7" }`，提示“排序保存成功”。
  - 保存成功后再次点击提示“未检测到排序修改”，确认原始排序已重新记录。
- **删除部门**
  - 点击“长沙分公司”删除，确认框文案为 `是否确认删除名称为"长沙分公司"的数据项？`。
  - 确认后调用 `DELETE /system/dept/102`，提示“删除成功”，行从表格移除，剩余 5 行。
- **稳定性**
  - 交互结束后 1440 视口仍无横向溢出。
  - 全流程无 `console.error`、无未捕获异常、无 HTTP 4xx/5xx 响应。

> 说明：以上浏览器验证基于本地 mock 后端，验证了页面交互、请求路径/方法/参数/请求体、文案与基础样式；**未连接真实后端联调**。

---

## 四、遗留问题与未验证项

1. **真实后端未联调**：当前仅通过 mock 按原若依返回结构验证，真实环境中的菜单权限下发、真实部门层级数据量、`/system/dept/list/exclude/{id}` 真实返回结构需联调确认。
2. **移动端小屏人工回归未执行**：已编写 768px 以下查询区/工具栏响应式样式，但自动化仅在 1440×900 视口验证。
3. **树表节点单独折叠交互未逐项点击验证**：自动化验证了“展开/折叠”工具栏对整棵树的折叠/展开（Element Plus 通过隐藏子行实现，已按可见行断言），未逐一点击节点箭头，也未对长列表的滚动性能做压测。
4. **树选择组件视觉细节**：`TreeSelect` 为项目公共组件，替代原 `@riophae/vue-treeselect`；下拉面板样式与交互已通过新增/修改流程验证，但未与旧组件做像素级视觉对照。
5. **既有全局问题沿用**：Element Plus 未配置中文 locale 等全局事项非本模块引入，未在本模块中擅自修改。

---

## 五、下一步

部门管理模块迁移已完成并验证。请确认是否继续迁移下一个系统管理模块（按既定流程：逐模块迁移 → 静态检查 → 浏览器验证 → 输出模块报告 → 等待确认）。
