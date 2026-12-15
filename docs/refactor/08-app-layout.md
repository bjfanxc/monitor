# 08 - 主框架重构（AppLayout 系列组件）

> 阶段目标：基于已建立的 Dark SaaS Design System，重构若依 Vue3 项目的整体主框架，拆分为 8 个职责清晰的组件，并保留原有动态路由、菜单权限、标签页与路由缓存能力。

## 0. 前置说明

- 设计参考文件 `dark_saas_demo.html` 仍不存在于工作区、附件目录及常见路径，本阶段视觉严格沿用 `docs/refactor/07-design-system.md` 中已落地的 Token 与组件规范。
- 本阶段未新增任何 npm 依赖，未升级依赖版本，未改动 `src/router/routes.ts`、`src/stores/permission.ts`、`src/permission.ts`、`src/directives/permission.ts` 等动态路由与权限核心逻辑。
- 阶段内用于端到端验证的临时测试视图、mock 服务与测试脚本均已在验证完成后清理，未留在仓库中。

## 1. 组件清单与职责

| 组件 | 路径 | 职责 |
| --- | --- | --- |
| AppLayout | `src/layout/index.vue` | 整体页面骨架：侧边栏 + 顶部栏 + 标签栏 + 主内容区 + 页脚 + 设置抽屉；移动端断点监听、抽屉状态、affix 标签初始化、路由变化收集标签页 |
| AppSidebar | `src/layout/components/AppSidebar.vue` | 窄版垂直导航：品牌区、可折叠菜单、当前菜单高亮、动态菜单与权限过滤、Lucide 图标、移动端抽屉 |
| SidebarMenuItem | `src/layout/components/SidebarMenuItem.vue` | 递归菜单项：单子节点目录折叠、外链/iframe 链接、`meta.activeMenu` 与 `query` 支持、保留若依跳转逻辑 |
| AppTopbar | `src/layout/components/AppTopbar.vue` | 紧凑顶部工具栏：折叠按钮、面包屑、搜索入口（弹窗 + `Ctrl/Cmd + K`）、消息通知、主题切换、全局设置入口、用户菜单 |
| AppBreadcrumb | `src/layout/components/AppBreadcrumb.vue` | 基于 `route.matched` 的面包屑，自动前置「首页」，支持 `meta.breadcrumb === false` 隐藏 |
| AppTagsView | `src/layout/components/AppTagsView.vue` | 多标签页：新增/关闭/刷新/关闭其他/关闭左侧/关闭右侧/关闭全部、右键菜单、横向滚动、固定标签不可关闭、可选图标与卡片/chrome 样式 |
| AppMain | `src/layout/components/AppMain.vue` | 主内容区域：暗色背景、统一页面内边距、`RouterView` + `KeepAlive`（`tagsViewStore.cachedViews`）+ 过渡动画 |
| AppUserMenu | `src/layout/components/AppUserMenu.vue` | 用户菜单：头像 + 昵称、返回首页、退出登录（二次确认、清理路由/标签、跳转登录页） |
| AppSettings | `src/layout/components/AppSettings.vue` | 全局设置面板：右侧抽屉（Teleport + 遮罩 + Esc/滚动锁）、主题外观、界面布局、多标签页配置、恢复默认设置 |
| 菜单工具 | `src/layout/utils/menu.ts` | 菜单权限过滤 `filterVisibleMenus`、路径/query 解析、搜索用菜单扁平化 `flattenSearchMenus` |
| 图标映射 | `src/layout/utils/menuIcon.ts` | 若依菜单图标名 → Lucide Vue Next 组件映射 `resolveMenuIcon` |

## 2. 布局与设计规范

### 2.1 结构

```
app-layout
├── app-sidebar（固定左侧，220px / 折叠 64px / 移动端 240px 抽屉）
├── app-layout__mask（移动端抽屉遮罩）
├── app-layout__body
│   ├── app-layout__header
│   │   ├── AppTopbar（56px，左侧折叠按钮 + 面包屑，右侧搜索/通知/主题/设置/用户菜单）
│   │   └── AppTagsView（36px 标签栏，受 settingsStore.tagsView 控制）
│   ├── AppMain（background: var(--color-bg)，padding: var(--spacing-page-y) var(--spacing-page-x)，独立滚动）
│   └── footer（受 settingsStore.footerVisible 控制）
└── AppSettings（Teleport 到 body）
```

### 2.2 视觉

- 背景全部消费 Design System Token：`--color-bg`（主内容）、`--color-sidebar`（侧栏 `#1b1c24`）、`--color-header`（顶部栏/标签栏 `#23242e`），区域之间使用 `--color-border` / `--color-border-subtle` 细边框分隔。
- 主内容区不包裹白色面板，页面自身通过 `AppPageHeader` + `AppCard` 使用 `--color-panel` 等暗色层级。
- 表格、表单、弹窗等 Element Plus 暗色适配沿用上一阶段已完成的主题覆盖。

### 2.3 响应式

- `max-width: 768px` 视为移动端：侧栏转为 `position: fixed` 抽屉（`translateX(-100%)` → `.is-mobile-open`），显示遮罩；点击菜单或遮罩自动关闭。
- 桌面端侧栏折叠状态由 `useAppStore` 持久化（`sidebarStatus`）。
- 主内容区在移动端收紧内边距；顶栏搜索入口在 `<= 1024px` 收缩为图标按钮，用户名称在窄屏隐藏。
- `settingsStore.fixedHeader = false` 时，布局切换为整页滚动（`.is-scroll-page`），`AppMain` 取消独立滚动。

## 3. 关键技术实现

### 3.1 动态菜单与权限过滤

- 侧边栏数据源保持 `permissionStore.sidebarRouters`（由 `getRouters()` + `filterAsyncRouter` 生成），不改变原若依动态路由注册流程。
- 渲染前调用 `filterVisibleMenus()`：
  - 过滤 `hidden === true` 或 `meta.hidden === true` 的路由；
  - 按 `permissions` / `roles` 过滤（复用 `checkPermi` / `checkRole` 语义）；
  - 递归保留原结构，丢弃过滤后没有子菜单的目录。
- 单子节点目录（且未显式 `alwaysShow`）折叠为单个菜单项；外链（`path` 为 http(s) 或 `meta.link`）使用 `window.open`，内部路由使用 `router.push({ path, query })`，支持 `meta.activeMenu` 高亮。
- 顶部搜索使用同一份过滤后的菜单数据，扁平化后按标题/路径过滤，点击或回车跳转。

### 3.2 标签页与路由缓存

- 完全复用 `useTagsViewStore`（`visitedViews / cachedViews / iframeViews` 及全部增删方法）。
- 标签栏功能：
  - 点击 / Enter / Space 跳转；
  - 关闭按钮关闭非 affix 标签，若关闭的是当前页则跳转到最后访问的标签（无则回首页）；
  - 右键菜单：刷新页面、关闭当前、关闭其他、关闭左侧、关闭右侧、关闭全部；
  - 刷新：先 `delCachedView` 再 `router.replace('/redirect' + fullPath)`，强制重新挂载组件；
  - 支持 `tagsViewPersist` 持久化（从 localStorage 恢复）、`tagsIcon` 标签图标、`card / chrome` 两种样式。
- `AppMain` 使用 `<RouterView v-slot>` + `<KeepAlive :include="tagsViewStore.cachedViews">`，组件 `name` 与路由 `name` 一致时保留状态。

### 3.3 顶部栏功能

- 面包屑：`route.matched` 过滤 `meta.title` 且 `meta.breadcrumb !== false`，非首页时前置「首页」，最后一项为纯文本，其余为可点击链接。
- 搜索弹窗：基于 `AppDialog` + `AppSearch`，支持 `Ctrl/Cmd + K` 唤起、自动聚焦、空态、外链打开。
- 消息通知：自定义 popover，未读 0 时显示 `AppEmpty` 紧凑空态；点击外部、Esc 或路由变化关闭。
- 主题切换：复用 `AppThemeToggle` 与 `useThemeStore`（`html[data-theme]` + `html.dark`）。
- 用户菜单：`AppDropdown`，退出登录经过 `ElMessageBox` 二次确认，执行 `userStore.logout()`（失败兜底 `fedLogOut()`）、`permissionStore.resetRoutes()`、`tagsViewStore.delAllViews()`，最后 `router.replace('/login')`。

### 3.4 全局设置面板

- 通过 `Teleport to="body"` 渲染右侧抽屉，打开时锁定 body 滚动，支持遮罩点击与 Esc 关闭。
- 配置项全部写入 `useSettingsStore.changeSetting`（持久化到 `localStorage['layout-setting']`）：
  - 主题外观：深色 / 浅色（`themeStore.setMode`）；
  - 界面布局：折叠侧边栏、固定顶部栏、显示品牌 Logo、显示页脚；
  - 多标签页：启用多标签页、持久化标签页、显示标签图标、标签页样式（卡片/浏览器）。
- 「恢复默认设置」调用新增的 `settingsStore.resetSettings()`，同时恢复深色主题、清空标签页持久化缓存、恢复侧栏展开状态。

### 3.5 变更的公共文件

- `src/stores/settings.ts`：新增 `resetSettings()` action，重置为默认配置并同步 `document.title`，不清空 `title` 字段。

## 4. 修改文件清单

新增：

- `frontend-v3/src/layout/components/AppSidebar.vue`
- `frontend-v3/src/layout/components/AppTopbar.vue`
- `frontend-v3/src/layout/components/AppBreadcrumb.vue`
- `frontend-v3/src/layout/components/AppTagsView.vue`
- `frontend-v3/src/layout/components/AppMain.vue`
- `frontend-v3/src/layout/components/AppUserMenu.vue`
- `frontend-v3/src/layout/components/AppSettings.vue`
- `frontend-v3/src/layout/utils/menu.ts`
- `frontend-v3/src/layout/utils/menuIcon.ts`
- `docs/refactor/08-app-layout.md`

修改：

- `frontend-v3/src/layout/index.vue`：重写为 AppLayout 容器（保留原 affix 标签收集、移动端监听、路由写入标签页逻辑）
- `frontend-v3/src/layout/components/SidebarMenuItem.vue`：复用菜单工具与 Lucide 图标，保留若依跳转逻辑
- `frontend-v3/src/stores/settings.ts`：新增 `resetSettings()`

未修改：

- `src/router/routes.ts`、`src/router/index.ts`
- `src/stores/permission.ts`、`src/stores/tagsView.ts`、`src/stores/app.ts`
- `src/permission.ts`、`src/directives/permission.ts`、`src/utils/permission.ts`

## 5. 测试结果

### 5.1 静态检查（已实际执行，全部通过）

| 命令 | 结果 |
| --- | --- |
| `npm run type-check`（`vue-tsc --noEmit`） | 通过（exit 0） |
| `npm run lint`（`eslint .`） | 通过（exit 0） |
| `npm run build`（`vue-tsc --noEmit && vite build`） | 通过（exit 0）；仅有 500kB chunk 体积告警与 `request.ts` 动态导入告警（非错误） |

### 5.2 端到端实测（已实际执行：无头 Chrome + CDP，82/82 通过）

测试环境说明：真实后端 8080 开启了验证码且需要真实账号，无法自动化登录；因此使用临时 Node mock 服务（提供 `/captchaImage`、`/login`、`/getInfo`、`/getRouters`、`/logout`）配合独立 Vite dev server（代理指向 mock），以临时测试路由页面覆盖动态菜单、按钮权限、标签页与缓存。测试结束后已清理临时视图、mock 服务与测试进程，原有 5173 dev server 保持运行。

实际验证项与结果：

1. **登录后进入首页**：登录页为暗色主题；提交账号密码后进入 `/dashboard`；Layout / Sidebar / Topbar / Breadcrumb / TagsView / Main / UserMenu 均存在；`layout=rgb(32,33,42)`、`sidebar=rgb(27,28,36)`、`topbar=rgb(35,36,46)`、`main=rgb(32,33,42)`；主区域未扫描到面积 > 8000px² 的近白色面板；侧栏宽 220px、顶部栏高 56px；首页 affix 标签激活、面包屑为 `首页`。
2. **动态菜单加载**：`/getRouters` 返回的「系统管理」子菜单（用户管理/角色管理/权限测试）正常渲染并展开；单子节点目录折叠为「单页子菜单」；带无权限 `permissions` 的菜单与 `hidden` 菜单均不展示。
3. **菜单跳转**：菜单点击跳转 `/system/user`、`/system/role`、`/single/page` 均成功；当前菜单高亮、面包屑、标签激活与路由同步；标签点击可切回。
4. **按钮权限**：`v-hasPermi` 有权限按钮显示、无权限按钮从 DOM 移除；`v-hasRole` 有角色按钮显示、无角色按钮移除。
5. **标签页**：KeepAlive 保留页面计数与输入状态（切走再切回仍为 2 / keep-me）；右键菜单 6 项齐全；刷新页面后组件重新挂载（计数与输入清零）且路由不变；关闭当前跳转最后访问标签；关闭其他仅保留首页与当前标签；关闭左侧/关闭右侧/关闭全部/关闭按钮 X 均符合预期。
6. **页面刷新（F5）**：在动态路由 `/system/role` 刷新后仍停留在原路由，布局与页面正常渲染，动态菜单重新加载，非持久化默认下标签为「首页 + 当前页」，面包屑与菜单高亮保留。
7. **浏览器前进和后退**：依次前进/后退 `/system/user`、`/system/role`、`/system/perm`，路由、页面、菜单高亮、面包屑、激活标签均同步，标签列表不重复。
8. **顶部栏与设置**：搜索弹窗列出 5 个可见菜单并自动聚焦，关键词过滤与点击跳转正常，`Ctrl+K` 打开、`Esc` 关闭；通知面板展示「0 条未读 / 暂无新消息」且点击外部关闭；主题切换深/浅色正常；用户菜单显示「测试用户」、返回首页可用；设置面板三段分区齐全，主题切换、显示标签图标、恢复默认、Esc 关闭均生效；退出登录弹出确认框，确认后跳转 `/login` 并清除 Token，再访问受保护路由被重定向到 `/login?redirect=...`。
9. **响应式**：桌面侧栏折叠到 64px 后可恢复 220px；390×844 移动端侧栏默认收起无横向溢出，抽屉打开后点击菜单跳转并自动关闭，恢复桌面视口正常。
10. **控制台与网络**：全流程未捕获 `console.error`、未处理异常、失败请求或 4xx/5xx 响应（已忽略 favicon）。

### 5.3 未验证项（尚未自动化实测）

- 真实后端（8080，开启验证码）下的完整登录流程未实测，仅在 mock 接口结构一致的条件下验证。
- 外部链接菜单与 `meta.link` iframe 视图、`tagsViewPersist` 持久化恢复、关闭 `tagsView` / `fixedHeader` 后的滚动形态、页脚展示、`dynamicTitle` 动态标题未纳入本次自动化脚本。
- 移动端仅在 390×844 视口验证，其他平板/中间宽度未逐一截图检查。

## 6. 遗留问题

1. `dark_saas_demo.html` 仍未提供，若后续补入需再次对照校色。
2. 原若依 `settings.ts` 中 `navType`（顶部混合导航）、`sideTheme`、`theme` 主题色字段仍保留在 store 中，但新框架仅使用左侧导航与深/浅主题；若后续需要顶部导航模式或主题色自定义，需另开阶段接入。
3. 顶部消息通知目前为静态空态占位，尚未接入真实通知接口。
