# 04 迁移实施计划（Vue2 + Webpack → Vue3 + Vite + Element Plus）

## 1. 迁移原则与约束

1. **不删除任何原有业务功能**：所有页面、菜单、按钮权限、公共组件、工具页面、投屏模块功能保持可用。
2. **不修改后端接口**：API 路径、请求方法、参数结构、响应码约定、WebSocket 路径（`/ws/scrcpy/video`）保持不变；仅调整前端调用方式/环境变量配置。
3. **不凭空推断项目结构**：以当前代码审计结果为准；运行时动态菜单数据、第三方库兼容性等不确定项在对应阶段开始前确认（标注**待确认**）。
4. **不擅自改变架构与依赖升级范围**：默认保持 Vuex 4（是否改 Pinia 需确认）、保持 Options API 写法（后续是否引入 Composition API 另行确认）；依赖版本在方案确认后锁定。
5. **每个阶段必须可验证**：完成阶段后执行构建、类型检查（若引入 TS/或 vue-tsc 需确认）、lint/单测/关键页面手工回归；区分"已实际验证"与"尚未验证"。
6. **每阶段输出**：修改文件清单、核心实现说明、测试结果、遗留问题与待确认项。
7. **回滚策略**：每个阶段在独立分支/提交中完成，保留可回退基线；不在同一提交中混入无关重构。

## 2. 阶段总览

| 阶段 | 目标 | 主要风险 |
| --- | --- | --- |
| 阶段 0 | 基线冻结、环境确认、范围确认 | 需求/版本未确认导致返工 |
| 阶段 1 | Vite + Vue3 基础工具链与依赖框架搭建 | 构建链路、环境变量、SVG/样式 |
| 阶段 2 | 应用入口、全局 API/插件/指令/字典/请求层迁移 | `Vue.prototype`、`Vue.set`、`$tab` 路由 API |
| 阶段 3 | 路由、菜单与权限链路迁移 | 动态路由注册、后端菜单兼容 |
| 阶段 4 | 布局与公共组件迁移（Element Plus 适配） | 插槽/`.sync`/图标/上传/树选择/富文本 |
| 阶段 5 | 系统管理、工具模块、仪表盘迁移 | 大量表格插槽、表单构建器/代码生成器 |
| 阶段 6 | 监控业务模块迁移（含投屏 WebCodecs） | 复杂页面、`$set`、动态 ref、WebCodecs 联调 |
| 阶段 7 | 构建产物、样式、图标、环境配置收尾与全量回归 | 打包产物差异、浏览器兼容 |
| 阶段 8 | 验收与遗留问题关闭 | 动态菜单/后端联调依赖 |

## 3. 分阶段实施计划

### 阶段 0：基线冻结与范围确认（本阶段已完成审计输入）

**目标**：确认迁移范围、目标版本与验收标准，避免返工。

**工作项**：
- 基于已交付文档确认：
  - Vue3 / Vite / Element Plus / Vue Router 4 / Vuex 4 目标版本矩阵（**待确认** D1）；
  - 状态管理是否保留 Vuex 4（**待确认** D2）；
  - 树选择组件、头像裁剪组件替代方案（**待确认** D3/D4）；
  - 是否同步升级代码生成器模板与表单构建器生成模板（**待确认** M3）；
  - `views/index_v1.vue` 及未确认引用组件（`RuoYi/Doc`、`RuoYi/Git`、`PanThumb`、`dashboard/*`）的处理方式（**待确认** M2/M4）；
  - 后端运行环境导出 `/getRouters` 菜单数据用于迁移联调对照（**待确认** M1）。
- 建立迁移分支与基线提交；记录当前可构建基线（若允许在后续阶段执行安装与构建）。
- 确认测试/验收环境与回归清单（含投屏设备联调环境与浏览器要求）。

**验证**：版本矩阵与范围确认纪要；基线代码可回退。
**风险**：版本不明确会影响阶段 1 依赖安装与阶段 4 组件适配。

### 阶段 1：Vite + Vue3 工具链与基础依赖搭建

**目标**：在不改动业务逻辑的前提下，建立可运行的 Vue3 + Vite + Element Plus 构建骨架。

**涉及文件/配置（预计新增/修改）**：
- 新增 `vite.config.js`（或 `.ts`）：别名 `@` → `src`、`server.proxy`（按现 `vue.config.js` 迁移）、`@vitejs/plugin-vue`、SVG 图标插件、压缩插件、SCSS 配置。
- 调整 `package.json`：框架与构建依赖替换（`vue@3`、`element-plus`、`vue-router@4`、`vuex@4`、Vite 及插件、`@vue/compiler-sfc` 等）；移除 Vue CLI/Webpack 专用包；脚本改为 `vite`/`vite build`（保留 staging 模式对应脚本）。
- 调整 `index.html`（从 `public/index.html` 迁移/改造）：标题等模板变量替换为 Vite 可用方式。
- 调整环境变量文件 `.env.development`、`.env.production`、`.env.staging`：增加/映射 `VITE_*` 变量（保留 `VUE_APP_*` 对应值，待阶段 2 统一替换代码访问方式）。
- 调整 `src/assets/icons/index.js`：`require.context` → `import.meta.glob` + SVG 图标注册插件。
- 保留 `babel.config.js` 评估是否仍需（Vite 下通常移除或改为仅测试用途）。

**验证**：
- `npm install`（或确认的包管理器）成功；
- 空壳/最小入口可 `vite build` 成功（阶段 1 允许业务页面暂未完全迁移，但需明确记录未通过项）；
- 明确记录所有被替换依赖的版本与来源。

**回滚**：依赖与构建配置独立提交，可恢复 Vue CLI 配置。

### 阶段 2：入口、全局 API、插件、指令、字典与请求层迁移

**目标**：完成应用启动与公共基础设施的 Vue3 适配。

**涉及文件（预计）**：
- `src/main.js`：`createApp`、`app.use/component/directive/mixin`、`app.config.globalProperties` 替代 `Vue.prototype`、`Vue.use`。
- `src/App.vue`：入口挂载与根组件适配。
- `src/store/index.js`：`Vue.use(Vuex)` / `new Vuex.Store` → `createStore`。
- `src/router/index.js`：`Vue.use(Router)` → `createRouter`，`mode: 'history'` → `createWebHistory()`；`*` 路由 → `/:pathMatch(.*)*`。
- `src/plugins/index.js`、`auth.js`、`cache.js`、`modal.js`、`tab.js`、`download.js`：
  - 全局属性挂载方式调整；
  - `$tab` 中 `router.currentRoute` 改为 `router.currentRoute.value`（或等价适配）；
  - Element UI 导入改为 Element Plus（`ElMessage`/`ElMessageBox`/`ElNotification`/`ElLoading`）。
- `src/utils/dict/index.js`、`Dict.js`、`DictMeta.js`、`DictData.js`、`DictOptions.js`、`DictConverter.js`：`Vue.mixin` → `app.mixin`（或显式安装函数接收 `app`）；移除 3 处 `Vue.set`，改为直接响应式赋值；核对 `$options`/原型依赖。
- `src/components/DictData/index.js`：`DictData.install()` 适配 `app` 参数。
- `src/directive/index.js`、`permission/hasPermi.js`、`hasRole.js`、`module/clipboard.js`、`dialog/drag*.js`：指令钩子 `bind/inserted/update/unbind` → `beforeMount/mounted/updated/unmounted`。
- `src/utils/request.js`：`process.env.VUE_APP_BASE_API` → `import.meta.env.VITE_*`；Element UI 导入替换；保持请求/响应拦截器与错误码逻辑不变。
- `src/utils/auth.js`、`src/api/login.js`：保持 Token 存取与接口路径不变。
- `src/components/Editor`、`FileUpload`、`ImageUpload`、`ImagePreview` 中的 `process.env` 先行映射（组件本体迁移在阶段 4）。
- `src/settings.js`、`src/views/login.vue`、`register.vue`、`layout/components/Sidebar/Logo.vue` 等 `process.env` 引用统一替换。

**验证**：
- 编译通过；
- 登录、退出、Token 注入、基础请求/响应拦截、下载/上传工具函数可用（实际运行回归）；
- 字典全局方法、`v-hasPermi`/`v-hasRole` 生效；
- 明确记录未验证项。

**风险**：`$set` 移除后的响应式更新、`$tab` 对路由对象的依赖、字典 mixin 生命周期时机。

### 阶段 3：路由、动态菜单与权限链路迁移

**目标**：保持现有登录认证与动态路由行为完全一致。

**涉及文件（预计）**：
- `src/permission.js`：
  - `router.addRoutes(accessRoutes)` → 逐个 `router.addRoute(route)`（并处理重复登录/刷新时旧动态路由清理）；
  - 保持白名单、锁屏、`GetInfo`/`GenerateRoutes` 时序；
- `src/store/modules/permission.js`：
  - `filterAsyncRouter`/`loadView` 改造：开发/生产统一的 `import.meta.glob`（或 `() => import(...)` 规则），确保后端返回的 `component` 字符串路径仍能正确匹配全部 `src/views/**`；
  - `filterDynamicRoutes`、`rewriteRoutes` 适配 `*` → `/:pathMatch(.*)*`；
  - 路由 `meta`、`permissions`、`roles` 字段保持不变。
- `src/store/modules/user.js`：`GetInfo`/`LogOut` 与 Token、路由重置逻辑适配（若需要 `router.removeRoute` 清理）。
- `src/router/index.js` 动态路由部分与路由重写 `Router.prototype.push/replace` 的迁移（Vue Router 4 可直接处理导航失败 Promise，确认是否保留防重复点击行为）。
- `src/views/system/user/profile/index.vue` 及跳转处：处理 `params` 未声明问题（改为 `query` 或声明路由参数，保持用户可感知行为一致，**待确认**方案）。
- `src/layout/components/Sidebar/*`、`TopNav`/`TopBar` 相关路由链接：
  - `router-link tag="span"` 改为兼容 Vue Router 4 的写法；
  - 菜单高亮/跳转逻辑回归。
- `src/plugins/tab.js` 路由对象访问回归。

**验证**：
- 使用真实后端 `/getRouters` 数据联调（或确认的测试数据）验证菜单显示、路由跳转、刷新后动态路由恢复；
- 验证未登录重定向、401 重新登录、锁屏/解锁、退出登录；
- 验证 `v-hasPermi`/`v-hasRole` 与动态路由权限过滤；
- 验证 404 兜底与隐藏路由（`authRole`、`authUser`、`dict/data`、`job/log`、`gen/editTable`）可直接访问。

**风险**：Vue Router 4 丢弃未声明 `params`、`addRoute` 清理不彻底导致刷新后路由重复或丢失。

### 阶段 4：布局与公共组件迁移（Element Plus 适配）

**目标**：全部公共组件与布局在 Vue3 + Element Plus 下功能等价。

**涉及文件（预计）**：
- 全局公共组件：
  - `src/components/Pagination/index.vue`
  - `src/components/RightToolbar/index.vue`
  - `src/components/DictTag/index.vue`（移除 `filters`，改方法/computed）
  - `src/components/SvgIcon/index.vue`（`$listeners` → `$attrs`/`useAttrs` 逻辑核对）
  - `src/components/Editor/index.vue`（`value/input` → 兼容或 `modelValue`；移除 `$children`，改用 ref；`process.env` 替换；`beforeDestroy` → `beforeUnmount`；修正/确认既有 `this.quill.format` 问题需走缺陷确认，不能擅自行为改变）
  - `src/components/FileUpload/index.vue`、`ImageUpload/index.vue`、`ImagePreview/index.vue`（`v-model`、插槽、Sortable、Element Plus Upload 结构/图标/尺寸）
  - `src/components/TreePanel/index.vue` 及 `@riophae/vue-treeselect` 替换接入
  - `src/components/IconSelect/*`（`requireIcons.js` → `import.meta.glob`）
  - `src/components/Crontab/*`
  - `src/components/ExcelImportDialog/index.vue`
  - `src/components/Breadcrumb`、`Hamburger`、`HeaderSearch`、`iFrame`、`PanThumb`、`ParentView`、`Screenfull`、`SizeSelect`、`ThemePicker`、`RuoYi/Doc`、`RuoYi/Git`
- 布局：
  - `src/layout/index.vue`
  - `src/layout/components/AppMain.vue`、`Navbar.vue`、`Sidebar/**`、`TagsView/**`、`Settings/**`、`TopBar/**`、`TopNav/**`、`HeaderNotice/**`、`HeaderQuota.vue`、`IframeToggle`、`InnerLink`、`Copyright`
  - `layout/mixin/ResizeHandler.js`（生命周期改名）
- 样式：
  - `src/assets/styles/element-variables.scss` 迁移到 Element Plus 主题变量方案；
  - 所有 `::v-deep` → `:deep()`（12 文件 46 处）；
  - 检查 Element Plus 组件类名/尺寸差异。

**验证**：
- 每个公共组件单独确认 props/事件/插槽行为与 Vue3/Element Plus 一致；
- 全局注册组件在业务页可正常渲染；
- 图标（`el-icon-*` 与 svg 图标）全部可用；
- `el-dialog` 的 `.sync` 迁移为 `v-model` 后开关行为一致；`el-upload` 上传、回显、删除、排序一致；
- 富文本双向绑定与图片上传/预览一致；
- 布局响应式、标签页、设置抽屉、通知/配额正常；
- 记录尚未验证的组件/场景。

**风险**：Element Plus 版本 API 差异、上传组件内部结构变化、树选择替换后的交互差异、TagsView ref 数组行为。

### 阶段 5：系统管理、工具模块、仪表盘迁移

**目标**：系统管理页面与工具页面功能完整迁移。

**涉及页面**：
- `src/views/system/**`（config、dept、dict、menu、notice、post、role、user、profile、view、ReadUsers、selectUser 等全部）。
- `src/views/tool/**`（build 表单构建器全部子组件、gen 代码生成全部子组件、swagger）。
- `src/views/dashboard/**`（图表、PanelGroup、resize mixin）与 `views/index.vue`、`views/index_v1.vue`。
- `src/views/login.vue`、`register.vue`、`lock.vue`、`redirect.vue`、`error/401.vue`、`error/404.vue`。

**改造内容**：
- 模板：`.sync` → `v-model:prop`；`slot="..."`/`slot-scope` → `v-slot`/`#default`；`.native` 移除并核对事件；`el-icon-*`/`icon="el-icon-*"` 替换；`size="mini"` 调整。
- 脚本：`this.$set` 移除（如 `system/user/index.vue`、`tool/build/DraggableItem.vue`、`RightPanel.vue`）；`beforeDestroy` → `beforeUnmount`；`$listeners`/`$attrs` 透传改造；`process.env` 全量替换。
- 组件：`vue-cropper` 替换/升级接入（`profile/userAvatar.vue`）；`vuedraggable@4` 接入（`tool/build`）；`vue-count-to` 替换（`PanelGroup.vue`）；`echarts` 组件生命周期与方法适配。
- 表单/弹窗：Element Plus `el-radio`/`el-checkbox`/`el-select`/`el-upload`/`el-dialog`/`el-drawer` 等 API 逐项核对。
- 保持所有 API 调用路径、参数、权限指令不变。

**验证**：
- 系统管理各页面增删改查、导入、导出、树选择、角色授权、个人中心（含头像裁剪、改密）回归；
- 代码生成器列表/导入/创建/编辑/预览/下载代码回归；表单构建器拖拽、属性编辑、图标选择、生成代码预览回归；
- 登录/注册/锁屏/错误页回归；
- 每页验证后记录已验证/未验证清单。

**风险**：`tool/build` 与 `tool/gen` 逻辑复杂、`vuedraggable` 升级兼容、代码模板字段绑定。

### 阶段 6：监控业务模块与投屏模块迁移

**目标**：`monitor/**` 全部业务页面与投屏功能迁移并实机回归。

**涉及页面**：
- `views/monitor/alert/index.vue`
- `views/monitor/alertChannel/index.vue`
- `views/monitor/app/index.vue`
- `views/monitor/cache/index.vue`、`list.vue`
- `views/monitor/device/index.vue`
- `views/monitor/druid/index.vue`
- `views/monitor/gcp/subject/index.vue`、`views/monitor/gcp/task/index.vue`
- `views/monitor/job/index.vue`、`detail.vue`、`log.vue`
- `views/monitor/logininfor/index.vue`
- `views/monitor/mirror/index.vue`、`MirrorTile.vue`、`player.js`
- `views/monitor/online/index.vue`
- `views/monitor/operlog/index.vue`、`detail.vue`
- `views/monitor/plan/index.vue`
- `views/monitor/server/index.vue`

**改造内容**：
- 统一处理模板旧语法（`.sync`、`slot`/`slot-scope`、`.native`）、图标、尺寸、Element Plus API。
- `views/monitor/mirror/index.vue`：
  - 11 处 `this.$set` → 直接响应式赋值（确保 `activeMap`/`hiddenMap` 响应式，可预先声明或使用新对象替换）；
  - `:ref="'tile-' + item.serial"` → 函数 ref 或 `Map`/对象收集，避免 Vue3 数组 ref 行为差异；
  - `el-radio-button label`、`el-switch active-color`、`el-icon-*` 等按 Element Plus API 适配。
- `views/monitor/mirror/MirrorTile.vue`：`.sync`、`custom-class`、`slot="footer"`、`.native`、`size="mini"`、图标适配；`player` 生命周期与方法保持不变。
- `views/monitor/mirror/player.js`：
  - `process.env.VUE_APP_BASE_API` → `import.meta.env.VITE_*`（保持 ws/http 地址解析结果与当前一致）；
  - WebCodecs/WebSocket/重连/心跳逻辑不改，仅做兼容性核对；
  - 保持 `/ws/scrcpy/video` 协议与 `token` 查询参数不变。
- `device/index.vue` 等页面 `$set`、`beforeDestroy`、`::v-deep` 适配。
- iframe 页面（druid、swagger、iFrame 组件）核对环境变量 URL 拼接与路由跳转。

**验证**：
- 各监控页面列表、筛选、分页、弹窗、导出/下载回归；
- 设备管理：设备列表、截图、重启、APK 安装、模拟器启停等按现有权限/接口回归（需确认测试设备/模拟器环境，**待确认**）；
- 投屏：多窗口/单窗口切换、开始/停止/全部开始/停止、会话恢复、触摸/按键/文本输入、重连/心跳、窗口关闭/恢复、放大/还原；在 Chrome/Edge 支持 WebCodecs 的版本实测；
- 明确记录实机已验证项与未验证项。

**风险**：WebCodecs 播放依赖真实设备与后端会话；`mirror` 动态 ref 与响应式对象改造易引入状态不同步。

### 阶段 7：构建产物、样式、环境与清理验证

**目标**：生产/预发构建与运行行为稳定，收尾技术债。

**工作项**：
- 核对 `vite.config.js` 构建配置：base、别名、proxy、gzip、分包/体积（如需要）、静态资源路径。
- 核对 `.env.*` 与 `import.meta.env` 全部映射无遗漏（18 文件 22 处已识别）。
- 核对 SVG 图标注册与图标名称全量可用；全局 SCSS/Element Plus 主题样式一致。
- 核对 `index.html` 标题/元信息/脚本注入等价。
- 核对 `preview` 脚本与 `build/index.js` 处理（**待确认** D8）。
- 清理迁移遗留（仅限空兼容层/已确认无引用项，且不删除任何业务功能；删除项需逐项确认）。
- 全量 `git diff` 审查，确保未修改后端接口、未删功能、未擅自改架构。

**验证**：
- `vite build`（production/staging）成功，无致命告警；
- 输出产物可本地预览启动；
- 静态资源/图标/样式无 404；
- 文档记录最终验证结果。

### 阶段 8：验收与遗留问题关闭

**目标**：完整验收，形成交付记录。

**工作项**：
- 按业务模块回归清单逐项签字/记录（系统管理、监控、工具、投屏、认证权限、上传下载）。
- 对比迁移前后功能与接口行为：API 路径、请求头、权限码、动态路由结果一致。
- 汇总未解决/待确认项与风险，明确后续处理。
- 输出阶段交付：修改文件清单、核心实现说明、测试结果（区分已验证/未验证）、遗留问题。

## 4. 关键验证检查清单

### 4.1 认证与权限
- [ ] 登录、验证码、注册、锁屏/解锁、退出
- [ ] Token Cookie `Admin-Token` 读写与请求头 `Authorization: Bearer`
- [ ] `/getInfo`、`/getRouters`、`/logout` 调用与状态更新
- [ ] 动态菜单渲染、路由跳转、刷新恢复、404 兜底
- [ ] `v-hasPermi`、`v-hasRole`、`checkPermi`、`checkRole`、超级权限 `*:*:*`/`admin`
- [ ] 401 重新登录弹窗与防重复弹窗

### 4.2 请求与文件
- [ ] 请求拦截（GET params 拼接、防重复提交）
- [ ] 响应码 200/401/500/601/其他及网络错误处理
- [ ] `download()` 与 `$download.name/resource/zip`
- [ ] 文件上传、图片上传、回显、删除、排序、预览
- [ ] 200 以外 blob 错误解析

### 4.3 公共组件
- [ ] Pagination、RightToolbar、DictTag、DictData 字典
- [ ] Editor（quill）内容双向绑定、图片上传
- [ ] TreePanel / 树选择替代组件
- [ ] FileUpload / ImageUpload / ImagePreview
- [ ] IconSelect/SvgIcon 图标
- [ ] Crontab、ExcelImportDialog、iFrame
- [ ] 全局 `$auth/$cache/$modal/$tab/$download` 与指令

### 4.4 业务模块
- [ ] 系统管理全部页面 CRUD/导入导出/授权
- [ ] 监控中心全部页面功能
- [ ] 工具（表单构建、代码生成、Swagger）
- [ ] 首页/仪表盘（按确认后的使用范围）
- [ ] 投屏模块多窗口/单窗口与设备交互（真实设备/模拟器环境）
- [ ] 权限控制下的按钮显隐、菜单可见性

### 4.5 构建与兼容
- [ ] `vite dev` / `vite build` / staging 构建
- [ ] 环境变量 `VITE_*` 映射无遗漏
- [ ] SVG 图标、Element Plus 图标、全局样式、响应式布局
- [ ] 浏览器兼容（含 WebCodecs 支持浏览器）

## 5. 风险与应对

| 风险 | 影响 | 应对 |
| --- | --- | --- |
| 动态菜单组件路径与前端视图映射失效 | 页面 404/空白 | 阶段 3 基于真实 `/getRouters` 数据联调，`import.meta.glob` 规则覆盖全部 `views/**` 并写对照表 |
| Element Plus 组件 API 差异 | 交互异常/样式错乱 | 阶段 4 建立公共组件对照替换表，逐组件回归；锁定版本后统一 API 用法 |
| 树选择/裁剪/拖拽等 Vue2 插件替换 | 功能缺失或行为变化 | 迁移前确认替代选型并用功能清单验收（多选、搜索、异步、裁剪交互、拖拽排序） |
| 响应式写法变化（`$set` 移除） | 状态更新不触发视图刷新 | 阶段 6 重点检查 `mirror/index.vue`、`device`、`user`、`tool/build` 的响应式结构 |
| 动态路由刷新/切换账号残留 | 路由缺失或重复 | 阶段 3 设计 `addRoute`/`removeRoute` 清理逻辑并回归登录-退出-重登流程 |
| WebCodecs 投屏兼容 | 投屏黑屏/无法连接 | 保持 `player.js` 核心协议不变，仅替换环境变量；准备支持 WebCodecs 的 Chrome/Edge 与真实设备联调 |
| Vite 环境变量/代理行为差异 | 接口地址错误/跨域 | 阶段 1/7 对照 `.env.*` 与 `vue.config.js` 逐条核对，保留后端接口地址与代理语义 |
| 工具模块代码模板/生成器复杂 | 迁移工作量大、遗漏 | 阶段 5 单独排期与回归，保留所有现有生成/构建功能 |

## 6. 待确认事项（迁移前需拍板）

| 编号 | 事项 | 关联文档 |
| --- | --- | --- |
| Q1 | 后端 `/getRouters` 实际菜单数据与组件路径清单 | `01-project-audit.md`、`02-business-modules.md` |
| Q2 | Vue3/Vite/Element Plus/Vue Router 4/Vuex 4 具体版本与 Node 版本 | `03-dependency-analysis.md` |
| Q3 | 状态管理保留 Vuex 4 还是迁移 Pinia | `03-dependency-analysis.md` |
| Q4 | `@riophae/vue-treeselect` 替代选型（功能覆盖） | `03-dependency-analysis.md` |
| Q5 | `vue-cropper` Vue3 兼容方案 | `03-dependency-analysis.md` |
| Q6 | `axios` 是否升级至 1.x | `03-dependency-analysis.md` |
| Q7 | `script-ext-html-webpack-plugin` 用途与 Vite HTML 方案、`path` 模块 4 处引用处理 | `03-dependency-analysis.md` |
| Q8 | `views/index_v1.vue`、`dashboard/*`、`RuoYi/Doc`、`RuoYi/Git`、`PanThumb` 的实际使用范围与保留方式 | `02-business-modules.md` |
| Q9 | 代码生成器/表单构建器生成的代码模板是否同步升级到 Vue3 | `02-business-modules.md` |
| Q10 | `Profile` 路由 `activeTab` 参数方案（`query` 或声明路由参数） | `01-project-audit.md` |
| Q11 | `preview` 脚本依赖的 `build/index.js` 是否存在及替代方案 | `01-project-audit.md`、`03-dependency-analysis.md` |
| Q12 | 投屏模块回归所需的真实设备/模拟器环境与浏览器范围 | `02-business-modules.md` |

## 7. 本阶段（审计阶段）交付说明

- 已新增文档：
  - `docs/refactor/01-project-audit.md`
  - `docs/refactor/02-business-modules.md`
  - `docs/refactor/03-dependency-analysis.md`
  - `docs/refactor/04-migration-plan.md`
- 未修改任何代码、配置、依赖或后端接口。
- 本阶段未执行安装、编译、类型检查、单测或浏览器测试；上述验证项均为后续迁移阶段的计划验证内容，不代表已完成验证。
