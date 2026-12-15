# 07 - Dark SaaS Design System

> 阶段目标：为 `frontend-v3` 建立完整的 Dark SaaS Design System，统一设计 Token、公共 UI 组件、Element Plus 暗色主题与全局主题切换能力，并完成桌面优先的响应式适配。

## 0. 前置说明

- 用户指定的设计参考文件 `dark_saas_demo.html` 在工作区、附件目录及常见路径中均未找到（已检索确认），因此本阶段以需求中明确给出的色板、圆角、间距与组件规范为唯一设计依据。
- 本阶段未新增任何 npm 依赖，未升级已有依赖版本，未改变项目既有目录架构。

## 1. 设计 Token

定义位置：`src/styles/tokens.scss`

所有视觉变量均定义在 `:root, :root[data-theme='dark']` 与 `:root[data-theme='light']` 两个作用域下，业务组件只引用变量，不直接写死颜色。

### 1.1 颜色 Token（Dark 默认值）

| Token | 取值 | 用途 |
| --- | --- | --- |
| `--color-bg` | `#20212a` | 全局主背景（深灰黑，非纯黑） |
| `--color-bg-subtle` | `#1b1c24` | 侧边栏/更深的背景层 |
| `--color-panel` | `#292b36` | 卡片 / 面板背景 |
| `--color-panel-secondary` | `#30323e` | 次级卡片、表头、输入框背景 |
| `--color-panel-hover` | `#363946` | 面板 Hover 背景 |
| `--color-border` | `#3b3e4b` | 主边框（低对比度） |
| `--color-border-strong` | `#4a4e5e` | 强调边框 / Hover 边框 |
| `--color-border-subtle` | `#323541` | 弱分隔线 / 内边框 |
| `--color-text` | `#f2f3f7` | 主文字 |
| `--color-text-secondary` | `#c7cad7` | 次级正文 |
| `--color-muted` | `#9296a8` | 次要/说明文字 |
| `--color-muted-strong` | `#aeb2c3` | 次要文字 Hover |
| `--color-primary` | `#8b5cf6` | 紫色主强调色（Hover `#9d7bf8`，Active `#7c4ee0`，Soft `rgba(139,92,246,.14)`） |
| `--color-success` | `#34d399` | 绿色辅助强调 |
| `--color-info` | `#60a5fa` | 蓝色辅助强调 |
| `--color-warning` | `#f59e0b` | 橙色辅助强调 |
| `--color-danger` | `#f87171` | 危险 / 错误 |
| `--color-overlay` | `rgba(9, 10, 16, 0.72)` | 弹窗遮罩 |
| `--color-loading-mask` | `rgba(9, 10, 16, 0.6)` | 加载遮罩 |
| `--color-focus-ring` | `rgba(139, 92, 246, 0.45)` | 焦点环 |

每个语义色同时提供 `-hover`、`-active`、`-soft`、`-border`、`-on-*` 等派生变量，供组件统一消费。

### 1.2 圆角 / 间距 / 字体 / 阴影

- 圆角：`--radius-xs: 6px`、`--radius-sm: 8px`、`--radius-md: 10px`、`--radius-lg: 12px`、`--radius-xl: 16px`、`--radius-card: 14px`、`--radius-pill: 999px`。
- 间距：`--spacing-unit: 4px`，`--space-1` 至 `--space-16`；页面与卡片间距 `--spacing-page-x/y`（24px）、`--spacing-card`（20px）、`--spacing-card-sm`（16px）、`--spacing-gap`（16px）。
- 字体：`--font-family-base`（系统 + 中文无衬线栈）、`--font-mono`；字号 `--font-size-xs` ~ `--font-size-4xl`；行高 `--line-height-tight/base/relaxed`；字重 `--font-weight-normal/medium/semibold/bold`；排版组合 `--typography-body`、`--typography-title`。
- 阴影：`--shadow-none`、`--shadow-xs/sm/md/lg`（低对比、克制使用）、`--shadow-focus`、`--shadow-primary`。默认卡片只使用边框，不使用大面积阴影。
- 层级：`--z-header: 100`、`--z-dropdown: 1000`、`--z-dialog: 2000`、`--z-loading: 2500`、`--z-toast: 3000`。

### 1.3 Light Theme（预留）

`src/styles/tokens.scss` 中已提供完整的 `:root[data-theme='light']` 变量覆盖（背景 `#f4f5f9`、面板 `#ffffff`、文字 `#1c1f2c` 等），业务组件无需修改即可随主题切换。当前项目默认使用 Dark。

## 2. 主题管理

- 状态管理：`src/stores/theme.ts`
  - `ThemeMode = 'dark' | 'light'`
  - 持久化键：`localStorage['v3-theme-mode']`
  - Store：`useThemeStore`，提供 `mode`、`isDark`、`applyTheme()`、`initTheme()`、`setMode()`、`toggleTheme()`
  - 应用主题时同时维护：`html[data-theme]`、`html.dark`、`color-scheme` 与 `meta[name=theme-color]`。
- 组合式封装：`src/composables/useTheme.ts`，返回 `{ mode, isDark, setMode, toggleTheme, applyTheme }`。
- 防闪烁：`index.html` 在 `<head>` 内联脚本读取 `v3-theme-mode`，在首屏渲染前设置 `data-theme` / `dark` class / `color-scheme`；HTML 默认属性为 `data-theme="dark" class="dark"`。
- 初始化：`src/main.ts` 在挂载应用前调用 `useThemeStore(pinia).initTheme()`。
- 切换入口：`AppThemeToggle` 组件（Header 与登录页右上角）。

## 3. Element Plus 主题适配

适配原则：先改全局 CSS Variables，再对核心组件补充选择器样式，最后覆盖 Teleport 到 `body` 的浮层，保留 Element Plus 原有交互能力。

### 3.1 变量层：`src/styles/element-plus.scss`

- 在 `:root[data-theme='dark']` 与 `:root[data-theme='light']` 下，用 SCSS `color.mix()` 生成 `primary / success / warning / danger / error / info` 的 `light-3/5/7/8/9` 与 `dark-2` 色阶，覆盖 Element Plus 暗色变量（`--el-color-*`）。
- 映射基础变量：`--el-font-family`、`--el-font-size-*`、`--el-border-radius-*`、`--el-bg-color*`、`--el-text-color-*`、`--el-border-color-*`、`--el-fill-color-*`、`--el-disabled-*`、`--el-mask-color*`、`--el-overlay-color-lighter`、`--el-box-shadow*`。
- 通过 `html[data-theme]` 前缀提高选择器优先级，确保覆盖 Element Plus 自带的 `html.dark` 变量。

### 3.2 核心组件层

已统一暗色主题与 Hover / Focus / Active / Disabled 状态：

- 按钮：`.el-button`（primary/success/warning/danger/text/link 及禁用态）
- 表单：`.el-input`、`.el-textarea`、`.el-select`、`.el-select__wrapper`、`.el-select-dropdown__item`、`.el-form-item`
- 表格：`.el-table`（全套 `--el-table-*` 变量，表头次级面板色、Hover、当前行、边框、空态）
- 分页：`.el-pagination`（页码、上一页/下一页、当前页紫色高亮）
- 其他：`.el-card`、`.el-menu`（透明底 + 侧边栏变量）、`.el-tag`、`.el-link`、`.el-upload-dragger`、`.el-upload__tip`、`.el-empty`、`.el-checkbox`、`.el-radio`、`.el-switch`、`.el-avatar`、`.el-divider`

### 3.3 浮层/反馈层：`src/styles/element-plus-overlays.scss`

- `.el-overlay`、`.el-popper.is-light/is-dark`、`.el-dropdown-menu__item`、`.el-select-dropdown`、`.el-dialog`、`.el-drawer`、`.el-message-box`、`.el-message`、`.el-notification`、`.el-loading-mask`、`.el-picker-panel`（日期选择）、`.el-tabs`、`.el-alert`、`.el-table-filter`、`.el-scrollbar__thumb`。
- 解决了 Element Plus 弹窗/下拉/日期面板默认白色背景问题。

### 3.4 其他样式入口

- `src/styles/index.scss`：按顺序 `@use tokens.scss`、`element-plus.scss`、`element-plus-overlays.scss`、`mixins.scss`；提供基础 reset（body 使用 Token）、全局滚动条、`.page-container`、`.bento-grid`（12 列 Bento 网格）、`.ds-truncate`、`.ds-sr-only` 及响应式根变量。
- `src/styles/mixins.scss`：断点（480/640/768/1024/1280/1440/1600）、`respond-max/min`、`surface`、`focus-ring`、`text-ellipsis`、`scrollbar`。
- `tailwind.config.js`：扩展颜色、圆角、字体、阴影到 CSS 变量（保留 `preflight: false`，不破坏 Element Plus 基础样式）。
- `src/utils/progress.ts`、`src/utils/modal.ts`：进度条与 Loading 遮罩改为引用主题变量。

## 4. 公共 UI 组件清单

目录：`src/components/app/`，每个组件独立文件，`<script setup lang="ts">` + `defineOptions` + scoped SCSS。

| 组件 | 文件 | 主要 Props | 事件 / Slots |
| --- | --- | --- | --- |
| `AppButton` | `AppButton.vue` | `variant`(primary/secondary/ghost/outline/success/danger)、`size`(sm/md/lg)、`type`、`loading`、`disabled`、`block`、`iconOnly` | `click`；`icon`、默认 slot |
| `AppCard` | `AppCard.vue` | `title`、`description`、`padding`(none/sm/md/lg)、`surface`(panel/secondary)、`hoverable`、`bordered` | Slots：`header`、`extra`、默认、`footer` |
| `AppTag` | `AppTag.vue` | `variant`(neutral/primary/success/warning/danger/info)、`size`(sm/md)、`dot`、`rounded`(sm/pill) | 默认 slot |
| `AppBadge` | `AppBadge.vue` | `count`、`max`(默认 99)、`dot`、`variant`、`standalone` | 默认 slot（被包裹内容） |
| `AppInput` | `AppInput.vue` | `modelValue`、`label`、`type`、`placeholder`、`disabled`、`readonly`、`clearable`、`size`、`error`、`hint`、`prefixIcon`、`suffixIcon`、`name`、`autocomplete`、`maxlength`、`showPassword` | `update:modelValue`、`input`、`change`、`focus`、`blur`、`enter`、`clear`；暴露 `focus()` / `blur()` |
| `AppSearch` | `AppSearch.vue` | `modelValue`、`placeholder`、`size`、`disabled`、`loading`、`clearable`、`shortcut` | `update:modelValue`、`search`（Enter）、`clear`；暴露 `focus()` |
| `AppDropdown` | `AppDropdown.vue` | `items: AppDropdownItem[]`、`triggerText`、`placement`(bottom-start/bottom-end)、`disabled`、`closeOnSelect`、`width` | `select(key, item)`、`open-change(open)`；默认 slot 可替换触发器 |
| `AppDialog` | `AppDialog.vue` | `modelValue`、`title`、`description`、`size`(sm/md/lg/full)、`width`、`closeOnClickModal`、`closeOnEsc`、`showClose` | `update:modelValue`、`close`、`opened`、`closed`；Slots：`header`、默认、`footer` |
| `AppEmpty` | `AppEmpty.vue` | `title`、`description`、`icon`、`compact` | Slots：`icon`、默认（操作区） |
| `AppLoading` | `AppLoading.vue` | `text`、`size`(sm/md/lg)、`overlay`、`fullscreen` | — |
| `AppPageHeader` | `AppPageHeader.vue` | `title`、`description`、`eyebrow` | Slots：`extra`、默认 |
| `AppStatCard` | `AppStatCard.vue` | `label`、`value`、`suffix`、`hint`、`delta`、`trend`(up/down/flat)、`icon`、`accent`(primary/success/info/warning/danger) | — |
| `AppThemeToggle` | `AppThemeToggle.vue` | `compact` | —（直接调用 `useThemeStore`） |

补充说明：

- `AppDropdown` 使用 Teleport 到 `body` + fixed 定位，自动翻转与视口夹紧，支持键盘上下/Home/End/Enter/Escape/Tab 与外部点击关闭。
- `AppDialog` 使用 Teleport 遮罩、锁定 body 滚动、支持 ESC 与遮罩关闭，小屏自适应底部弹层。
- 图标统一使用 `lucide-vue-next`，组件中图标类型使用 Vue `Component`。

## 5. 响应式规范

- 桌面优先；断点：`xs 480`、`sm 640`、`md 768`、`lg 1024`、`xl 1280`、`xxl 1440`、`wide 1600`。
- 适配 1920 / 1440 / 1366：卡片网格使用 `grid-template-columns: repeat(12, minmax(0, 1fr))`，子项通过 `col-span-*` 跨列，`minmax(0, 1fr)` 防止内容撑破导致横向溢出。
- 1440px 以下 tokens 自动收紧页面/卡片间距；1024px 以下进一步收紧；768px 以下 `.bento-grid` 切换为单列并重置子项跨列。
- 布局层：`768px` 以下侧边栏变为固定 off-canvas 抽屉（240px），通过 Header 按钮打开，支持遮罩点击关闭与路由切换自动关闭。
- 表单、表格、分页：使用 `min-width: 0`、`flex-wrap`、`overflow-x: auto` 等手段，实测 1366 / 768 / 390 无横向溢出。

## 6. 已验证内容（实际运行）

开发环境预览页：`src/views/design-system/index.vue`，路由 `/design-system`（仅在 `import.meta.env.DEV` 下挂载，`permission.ts` 中仅 DEV 放行，生产路由表中不会注册）。该页面展示 Token、排版示例、全部公共组件与 Element Plus 表格/表单/下拉/日期/分页/消息框/通知/弹窗。

实际执行结果：

1. `npm run type-check`：通过。
2. `npm run lint`：通过。
3. `npm run build`：通过（存在既有的 ECharts 相关 chunk 体积提示；另因预览页动态 import 边存在，构建产物会生成一个未被生产路由引用的 `design-system` 分包，生产入口不会注册该路由、不可访问）。
4. 使用无头 Chrome 加载 `http://127.0.0.1:5173/design-system`：初始 DOM 为 `<html data-theme="dark" class="dark">`，`color-scheme: dark`，验证首屏即为暗色。
5. 浏览器实测：
   - 暗色模式：背景 `rgb(32,33,42)`、卡片 `rgb(41,43,54)`、边框 `rgb(59,62,75)`，Element Plus 表格、输入框、下拉、分页、弹窗、消息框均为暗色，无白色残留。
   - 公共组件：`AppButton / AppCard / AppTag / AppBadge / AppInput / AppSearch / AppDropdown / AppDialog / AppEmpty / AppLoading / AppPageHeader / AppStatCard / AppThemeToggle` 均正常渲染与交互；下拉菜单、弹窗打开/关闭正常。
   - 主题切换：Dark → Light → Dark 无需刷新即可完成，CSS 变量、`html.class`、`color-scheme` 同步切换；Light 下未检测到白字白底。
   - 响应式：在 1366 / 768 / 390 宽度下 `documentElement.scrollWidth === clientWidth`，无横向溢出；768 及以下侧边栏为 off-canvas 且能正常打开/关闭。
   - 浏览器控制台无 error/warning（仅 Vite 连接 debug 日志）。

## 7. 现有页面适配（已验证范围见下）

- `src/layout/index.vue`：移除 `el-menu` 硬编码浅色属性与全部硬编码颜色，接入 `AppThemeToggle`、移动端侧边栏抽屉。**已通过 `/design-system` 页面实际运行验证**（桌面与移动端布局、主题切换）。
- `src/views/login/index.vue`：保留原登录、验证码与表单校验逻辑，重构为 `AppCard` + Element Plus 表单 + `AppButton` + 主题切换，暗色适配。**仅完成静态改造与类型/构建检查，尚未连接后端实测登录流程。**
- `src/views/dashboard/index.vue`：保留 `useECharts` 图表示例，重构为 `AppPageHeader` + `AppStatCard` + Bento 网格 + `AppCard`，图表颜色从 CSS 变量读取。**仅完成静态改造与类型/构建检查，因需登录鉴权未在浏览器中实测。**
- `src/views/error/401.vue`、`404.vue`：替换硬编码颜色为 Token，并使用公共按钮。**仅完成静态改造与类型/构建检查，未单独路由实测。**
- `src/components/FileUpload/index.vue`：替换内联/硬编码颜色为语义变量。**仅完成静态改造与类型/构建检查，未在真实上传场景实测。**

## 8. 尚未验证 / 遗留问题

- 参考文件 `dark_saas_demo.html` 缺失，无法做像素级比对，仅按文字规范实现。
- 未连接真实后端进行登录/业务页面联调；`/login` 的接口行为未在本次主题阶段验证。
- 原生可调视口（非 iframe 模拟）仅在 599px 与无头 Chrome 竣工验收环境验证过；1366 / 768 / 390 为同源 iframe 内真实 CSS 布局测量，建议后续在浏览器 DevTools 设备模式下做一次目视确认。
- 生产构建会产出一个未被路由引用的 `design-system` 异步分包（不影响运行与访问，仅增加体积）；如需彻底移除可在后续阶段将该预览页移出源码或加构建排除条件。
- Light 主题为预留能力，成功绿色 `#10b981` 在白底上的文本对比度偏低（约 2.54:1，低于 WCAG AA），后续若正式启用 Light 主题需调整 `--color-success` 等语义色。
- ECharts 图表颜色在初始化时读取主题变量，切换主题后图表 Canvas 不会自动重绘为新主题色（页面结构 token 会实时切换）。
