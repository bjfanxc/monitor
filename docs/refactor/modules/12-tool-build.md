# 12 工具模块 - 表单构建（Build）

## 范围

迁移 Vue2 `ruoyi-ui/src/views/tool/build` 及 `utils/generator`，提供拖拽式表单设计、组件属性配置、图标/树/代码类型弹窗、代码生成与复制/导出。

## 修改文件清单

- `frontend-v3/src/views/tool/build/index.vue`（新增）
- `frontend-v3/src/views/tool/build/RightPanel.vue`（新增）
- `frontend-v3/src/views/tool/build/DraggableItem.vue`（新增）
- `frontend-v3/src/views/tool/build/CodeTypeDialog.vue`（新增）
- `frontend-v3/src/views/tool/build/IconsDialog.vue`（新增）
- `frontend-v3/src/views/tool/build/TreeNodeDialog.vue`（新增）
- `frontend-v3/src/utils/generator/config.ts`（新增）
- `frontend-v3/src/utils/generator/css.ts`（新增）
- `frontend-v3/src/utils/generator/drawingDefault.ts`（新增）
- `frontend-v3/src/utils/generator/html.ts`（新增）
- `frontend-v3/src/utils/generator/icons.ts`（新增）
- `frontend-v3/src/utils/generator/js.ts`（新增）
- `frontend-v3/src/utils/generator/render.ts`（新增）
- `frontend-v3/src/utils/generator/types.ts`（新增）
- `frontend-v3/src/utils/generator/utils.ts`（新增）
- `frontend-v3/package.json` / `package-lock.json`：新增已授权依赖 `sortablejs`、`@types/sortablejs`、`vuedraggable`、`js-beautify`、`@types/js-beautify`

## 核心实现说明

- 使用 `vuedraggable` 替代 Vue2 `draggable`：左侧组件列表克隆拖拽/点击添加，中间画布支持排序与嵌套 row 容器，绑定 `item-key` 稳定 key；拖拽结束回调 `onEnd` 同步激活组件。
- `config.ts` 定义输入型/选择型/布局型组件配置与 `formConf` 默认表单配置；`drawingDefault.ts` 提供默认画布初始化与清理；`types.ts` 用严格 TS 类型描述 `FormConfig`/`FormItemConfig`/`FormConf`。
- `DraggableItem.vue` 递归渲染画布组件，支持选中、复制、删除及 row 子项；`RightPanel.vue` 按当前组件类型动态展示属性表单（字段名、标题、占位提示、栅格、校验规则、选项、图标等），修改同步到 `activeData`。
- 代码生成：`html.ts`/`js.ts`/`css.ts` 根据配置拼装 Vue 模板、脚本与样式；`render.ts` 负责运行态组件渲染；`js-beautify` 格式化生成代码；`CodeTypeDialog.vue` 选择生成类型（文件/弹窗）与文件名。
- 操作栏：
  - 导出 vue 文件：调用 v3 `download` 工具生成并保存 `.vue` 文件。
  - 复制代码：优先 `navigator.clipboard.writeText`，非安全上下文/失败时回退 `textarea + execCommand('copy')`，成功后 `ElNotification` 提示。
  - 清空：`ElMessageBox.confirm` 二次确认后清空画布并重置激活项。
- 修复点：
  - 按钮 `type="text"` 在 Element Plus 2.14 会产生 `type.text is about to be deprecated` 警告且类型不合法，统一改为 `link type="primary"`（`index.vue` 3 处、`RightPanel.vue` 3 处）。
  - `ElMessageBox.confirm` 显式配置 `confirmButtonText: '确定'` / `cancelButtonText: '取消'`，避免未配置 Element Plus locale 时显示默认英文按钮。
  - 使用 `resolveMenuIcon` 解析图标名称，避免动态图标组件在严格 TS 下类型报错。

## 测试结果

- 已实测：
  - `npm run type-check`、`npm run lint`、`npm run build` 通过。
  - 浏览器 E2E（dist + mock 后端）：
    - `/tool/build` 正常渲染，画布初始默认组件存在，无控制台 warning/error。
    - 点击“清空”弹出中文确认框，确认后画布清空并显示空提示。
    - 点击左侧组件可将组件添加至画布（`.drawing-item` 数量 > 0）。
    - 点击“复制代码”打开“选择生成类型”弹窗，确认后生成代码并写入剪贴板（读取剪贴板文本长度 1167），出现成功通知。
- 未验证：
  - 真实鼠标拖拽排序、拖入嵌套 row 布局、跨容器拖拽的交互体验。
  - `IconsDialog`、`TreeNodeDialog`、`RightPanel` 各类组件（级联、滑块、上传等）属性联动逐项验收。
  - 导出 `.vue` 文件下载在真实浏览器的文件保存行为。
  - 生成代码在目标项目中的编译运行验证。

## 遗留问题

- 生成代码的目标组件库仍为 Element UI 风格模板（与 Vue2 原逻辑保持一致），若后续需要直接生成 Element Plus 代码需单独评估改造。
- 剪贴板 API 依赖页面获得焦点/安全上下文，已提供 `execCommand` 回退；极端受限浏览器的复制行为仍需人工确认。
