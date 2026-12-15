# 02 业务模块清单

## 1. 说明

- 统计范围：`monitor-ui/src/views` 下全部 `.vue` 页面、`monitor-ui/src/components` 与 `monitor-ui/src/layout` 公共组件。
- 路由归属判定依据：`src/router/index.js` 中的 `constantRoutes`/`dynamicRoutes`（静态可确认）；其余菜单页面由后端 `GET /getRouters` 动态下发并在 `src/store/modules/permission.js` 中按 `component` 路径加载，前端仅能确认视图文件与 API/组件依赖，**具体菜单名称、层级、权限标识以运行时后端菜单数据为准（待确认）**。
- 所有 API 路径均保持现状审计，不代表迁移时允许修改后端接口；本阶段未做任何改动。

## 2. 页面总览统计

- `src/views` 下页面/组件文件合计：**64 个 `.vue`**（含 `dashboard` 子组件、弹窗子组件、`profile` 子页面等）。
- 其中：
  - 路由可达页面（静态 + 动态静态路由可确认）：`login`、`register`、`lock`、`redirect`、`error/401`、`error/404`、`index`、`system/user/profile/index`、`system/user/authRole`、`system/role/authUser`、`system/dict/data`、`monitor/job/log`、`tool/gen/editTable`。
  - 后端菜单动态加载的业务页面：`views/monitor/**`、`views/system/**`、`views/tool/**` 的大部分列表页，以及 `dashboard` 相关页面（具体以 `/getRouters` 返回为准）。
  - 页面内部子组件/弹窗：`dashboard/*Chart.vue`、`dashboard/PanelGroup.vue`、`system/user/profile/*.vue`、`system/user/view.vue`、`system/notice/ReadUsers.vue`、`system/role/authUser.vue`、`system/role/selectUser.vue`、`system/dict/detail.vue`、`monitor/job/detail.vue`、`monitor/operlog/detail.vue`、`monitor/cache/list.vue`、`monitor/mirror/MirrorTile.vue`、`tool/build/*Dialog.vue`/`DraggableItem.vue`/`RightPanel.vue`、`tool/gen/*.vue`。
  - `views/index_v1.vue`：未被路由与页面引用（**待确认**是否保留/清理）。

## 3. 模块一：框架基础页面

| 视图文件 | 组件名/用途 | 静态路由 | API 依赖 | 公共组件/其他依赖 |
| --- | --- | --- | --- | --- |
| `views/login.vue` | 登录页 | `/login` | `@/api/login` | Element UI 表单、验证码、`jsencrypt` |
| `views/register.vue` | 注册页 | `/register` | `@/api/login` | Element UI 表单 |
| `views/lock.vue` | 锁屏页 | `/lock` | `@/api/login` | `store/modules/lock` |
| `views/redirect.vue` | 重定向中转 | `/redirect/:path(.*)` | 无 | 无 |
| `views/error/401.vue` | 401 页面 | `/401` | 无 | 图片资源 |
| `views/error/404.vue` | 404 页面 | `/404` | 无 | 图片资源 |
| `views/index.vue` | 自定义首页/监控概览 | `/` → `index`（`constantRoutes`） | `@/api/monitor/app`、`@/api/monitor/alert` | Element UI、`el-icon-*` |
| `views/index_v1.vue` | 旧版首页（未在路由中引用） | 未发现引用 | 无 | **待确认** |

## 4. 模块二：仪表盘 Dashboard

| 视图文件 | 用途 | 路由归属 | API 依赖 | 公共组件/依赖 |
| --- | --- | --- | --- | --- |
| `views/dashboard/PanelGroup.vue` | 面板统计卡片 | 由动态菜单或旧首页使用？**待确认** | 无直接 API | `vue-count-to`、`el-icon-*` |
| `views/dashboard/BarChart.vue` | 柱状图 | 同上**待确认** | 无 | `echarts`、`mixins`、`beforeDestroy`、`resize` mixin |
| `views/dashboard/LineChart.vue` | 折线图 | 同上**待确认** | 无 | `echarts`、`mixins`、`beforeDestroy` |
| `views/dashboard/PieChart.vue` | 饼图 | 同上**待确认** | 无 | `echarts`、`mixins`、`beforeDestroy` |
| `views/dashboard/RaddarChart.vue` | 雷达图 | 同上**待确认** | 无 | `echarts`、`mixins`、`beforeDestroy` |
| `views/dashboard/mixins/resize.js` | 图表自适应混入 | — | 无 | 被上述图表引用 |

> 注：`dashboard` 目录下未发现独立 `index.vue`；是否仍被后端菜单/页面引用需运行时确认，**待确认**。

## 5. 模块三：监控中心（monitor）

业务页面共 15 个（不含 `mirror/MirrorTile.vue` 子组件）：
`alert`、`alertChannel`、`app`、`cache`、`device`、`druid`、`gcp/subject`、`gcp/task`、`job`、`logininfor`、`mirror`、`online`、`operlog`、`plan`、`server`。

| 视图文件 | 功能 | 静态路由 | API 模块及接口 | 公共组件/布局依赖 | 迁移重点 |
| --- | --- | --- | --- | --- | --- |
| `views/monitor/alert/index.vue` | 告警列表/处理 | 动态菜单**待确认** | `@/api/monitor/alert`（`/monitor/alert/list` 等） | `Pagination`、`DictTag`、`RightToolbar`（全局注册，业务页使用） | 旧插槽、`.sync`、`.native`、`el-icon-*` |
| `views/monitor/alertChannel/index.vue` | 告警渠道（Telegram 等） | 动态菜单**待确认** | `@/api/monitor/alertChannel` | 同上 | `.sync` 4 处、`slot-scope` 5 处、`el-icon-*` |
| `views/monitor/app/index.vue` | 应用监控/管理 | 动态菜单**待确认** | `@/api/monitor/app` | 同上 | `.sync` 6 处、`slot-scope` 6 处、`process.env`、`el-icon-*` |
| `views/monitor/cache/index.vue` | 缓存监控概览 | 动态菜单**待确认** | `@/api/monitor/cache` | 全局组件 | 旧插槽、`el-icon-*` |
| `views/monitor/cache/list.vue` | 缓存键列表/详情 | 子组件/内联页面 | `@/api/monitor/cache` | 全局组件 | `slot-scope`、旧插槽、`el-icon-*` |
| `views/monitor/device/index.vue` | 设备（模拟器）管理、截图、安装 APK、重启等 | 动态菜单**待确认** | `@/api/monitor/device` | 全局组件 | `$set`、`beforeDestroy`、`::v-deep`、`.sync`、`slot-scope`、`el-icon-*` |
| `views/monitor/druid/index.vue` | Druid 监控内嵌页 | 动态菜单**待确认** | 无（iframe） | `@/components/iFrame` | 内嵌 iframe，Vite 下需确认 `iFrame` 的 `src` 拼接方式与 `process.env` |
| `views/monitor/gcp/subject/index.vue` | GCP 主体/账单/组织策略管理 | 动态菜单**待确认** | `@/api/monitor/gcp` | 全局组件 | `.sync` 8 处、`slot-scope` 10 处、`$set`、`.native`、`el-icon-*` |
| `views/monitor/gcp/task/index.vue` | GCP 任务/条目/导出 | 动态菜单**待确认** | `@/api/monitor/gcp` | 全局组件 | `.sync` 7 处、`slot-scope` 8 处、`beforeDestroy`、`el-icon-*` |
| `views/monitor/job/index.vue` | 定时任务管理 | 动态菜单**待确认** | `@/api/monitor/job` | `@/components/Crontab`、全局组件 | `.sync` 6 处、`slot-scope`、旧插槽、`.native`、`el-icon-*` |
| `views/monitor/job/detail.vue` | 任务详情弹窗 | 页面内组件 | 无 | 无 | 旧插槽、`.sync`、`el-icon-*` |
| `views/monitor/job/log.vue` | 调度日志 | `/monitor/job-log/index/:jobId(\d+)`（`dynamicRoutes`，`monitor:job:list`） | `@/api/monitor/job`、`@/api/monitor/jobLog` | 全局组件 | `.sync` 4 处、`slot-scope` 4 处、`.native`、`el-icon-*` |
| `views/monitor/logininfor/index.vue` | 登录日志 | 动态菜单**待确认** | `@/api/monitor/logininfor` | 全局组件 | `.sync` 3 处、`slot-scope`、`.native` |
| `views/monitor/mirror/index.vue` | 实时投屏多窗口/单窗口控制台 | 动态菜单**待确认** | `@/api/monitor/device`（设备列表）、`@/api/monitor/mirror`（投屏会话） | `./MirrorTile`、`./player` | `this.$set` 11 处、`:ref="'tile-' + serial"`、`.sync`、`::v-deep`、`beforeDestroy`、`el-icon-*`、`el-switch active-color`、`el-radio-button label` |
| `views/monitor/mirror/MirrorTile.vue` | 单设备投屏卡片（WebCodecs 播放、触摸/按键/文本输入） | 子组件 | `@/api/monitor/mirror` | `./player` | `.sync`、`.native`、`slot="footer"`、`el-icon-*`、`size="mini"`、`custom-class`、`beforeDestroy` |
| `views/monitor/mirror/player.js` | 原生 WebCodecs + WebSocket 播放器（非 Vue 组件） | — | `@/utils/auth` | 无 | 使用 `process.env.VUE_APP_BASE_API` 构造 ws 地址，需迁移为 `import.meta.env`；核心逻辑框架无关 |
| `views/monitor/online/index.vue` | 在线用户 | 动态菜单**待确认** | `@/api/monitor/online` | 全局组件 | `.sync` 3 处、`slot-scope` 3 处、`.native` |
| `views/monitor/operlog/index.vue` | 操作日志 | 动态菜单**待确认** | `@/api/monitor/operlog` | 全局组件 | `.sync` 4 处、`slot-scope` 5 处、`.native` |
| `views/monitor/operlog/detail.vue` | 操作日志详情 | 页面内组件 | 无 | 无 | `.sync`、`el-icon-*` |
| `views/monitor/plan/index.vue` | 计划/配额管理 | 动态菜单**待确认** | `@/api/monitor/plan` | 全局组件 | `.sync` 4 处、`slot-scope` 3 处、`.native` |
| `views/monitor/server/index.vue` | 服务器监控 | 动态菜单**待确认** | `@/api/monitor/server` | 全局组件 | 旧插槽、`el-icon-*` |

### 5.1 monitor 模块 API 明细

| API 文件 | 主要接口 | 使用页面 |
| --- | --- | --- |
| `api/monitor/alert.js` | `/monitor/alert/list` 等 | `monitor/alert/index.vue`、`views/index.vue` |
| `api/monitor/alertChannel.js` | `/monitor/alert/channel/telegram/list`、`bindingInfo`、`discoverChats`、`/monitor/alert/channel/telegram` | `monitor/alertChannel/index.vue` |
| `api/monitor/app.js` | `/monitor/app/overview`、`list`、`options`、`assignChannels`、`status` 等 | `monitor/app/index.vue`、`views/index.vue` |
| `api/monitor/cache.js` | `/monitor/cache`、`getNames`、`getKeys`、`getValue`、`clearCacheName/Key/All` | `monitor/cache/index.vue`、`list.vue` |
| `api/monitor/device.js` | `/monitor/device/list`、详情、状态、截图、重启、安装 APK、模拟器 `emulator/list`、`startAll` 等 | `monitor/device/index.vue`、`monitor/mirror/index.vue` |
| `api/monitor/gcp.js` | `/monitor/gcp/subject/*`、`billing/*`、`task/*`、`item/*`、导出/下载等 | `monitor/gcp/subject/index.vue`、`monitor/gcp/task/index.vue` |
| `api/monitor/job.js` | `/monitor/job/list`、增删改、`changeStatus`、`run` | `monitor/job/index.vue`、`job/log.vue` |
| `api/monitor/jobLog.js` | `/monitor/jobLog/list`、删除、清空 | `monitor/job/log.vue` |
| `api/monitor/logininfor.js` | `/monitor/logininfor/list`、删除、解锁、清空 | `monitor/logininfor/index.vue` |
| `api/monitor/mirror.js` | `/scrcpy/video/start/`、`stop/`、`restart/`、`status/`、`sessions`、`stopAll`；设备操作 `/monitor/device/` 下的 tap/swipe/key/text 等 | `monitor/mirror/index.vue`、`MirrorTile.vue`、`player.js` |
| `api/monitor/online.js` | `/monitor/online/list`、强退 | `monitor/online/index.vue` |
| `api/monitor/operlog.js` | `/monitor/operlog/list`、删除、清空 | `monitor/operlog/index.vue` |
| `api/monitor/plan.js` | `/monitor/plan/list`、增删改、`currentQuota` | `monitor/plan/index.vue` |
| `api/monitor/server.js` | `/monitor/server` | `monitor/server/index.vue` |

## 6. 模块四：系统管理（system）

| 视图文件 | 功能 | 路由 | API 模块 | 公共组件/依赖 |
| --- | --- | --- | --- | --- |
| `views/system/config/index.vue` | 参数配置 | 动态菜单**待确认** | `@/api/system/config` | 全局组件 |
| `views/system/dept/index.vue` | 部门管理 | 动态菜单**待确认** | `@/api/system/dept` | 全局组件 |
| `views/system/dict/index.vue` | 字典类型 | 动态菜单**待确认** | `@/api/system/dict/type` | 全局组件 |
| `views/system/dict/data.vue` | 字典数据 | `/system/dict-data/index/:dictId(\d+)`（`dynamicRoutes`，`system:dict:list`） | `@/api/system/dict/data`、`@/api/system/dict/type` | 全局组件 |
| `views/system/dict/detail.vue` | 字典详情弹窗 | 页面内组件 | `@/api/system/dict/data` | 全局组件 |
| `views/system/menu/index.vue` | 菜单管理（含图标选择） | 动态菜单**待确认** | `@/api/system/menu` | `@/components/IconSelect`（`requireIcons.js`） |
| `views/system/notice/index.vue` | 通知公告 | 动态菜单**待确认** | `@/api/system/notice` | `@/layout/components/HeaderNotice/DetailView` |
| `views/system/notice/ReadUsers.vue` | 已读用户列表 | 页面内组件 | `@/api/system/notice` | 全局组件 |
| `views/system/post/index.vue` | 岗位管理 | 动态菜单**待确认** | `@/api/system/post` | 全局组件 |
| `views/system/role/index.vue` | 角色管理/数据权限 | 动态菜单**待确认** | `@/api/system/role`、`@/api/system/menu` | 全局组件 |
| `views/system/role/authUser.vue` | 角色分配用户 | `/system/role-auth/user/:roleId(\d+)`（`dynamicRoutes`，`system:role:edit`） | `@/api/system/role` | 全局组件 |
| `views/system/role/selectUser.vue` | 选择用户弹窗 | 页面内组件 | `@/api/system/role` | 全局组件 |
| `views/system/user/index.vue` | 用户管理（部门树、导入） | 动态菜单**待确认** | `@/api/system/user` | `@/components/TreePanel`、`@/components/ExcelImportDialog`、全局组件 |
| `views/system/user/view.vue` | 用户详情 | 页面内组件 | `@/api/system/user` | 全局组件 |
| `views/system/user/authRole.vue` | 分配角色 | `/system/user-auth/role/:userId(\d+)`（`dynamicRoutes`，`system:user:edit`） | `@/api/system/user` | 全局组件 |
| `views/system/user/profile/index.vue` | 个人中心布局 | `/user/profile`（`constantRoutes`，name `Profile`） | `@/api/system/user` | 子路由/子组件 `userInfo`、`resetPwd`、`userAvatar`；注意 `activeTab` 路由参数问题（见 `01-project-audit.md`） |
| `views/system/user/profile/userInfo.vue` | 个人资料 | 子组件 | `@/api/system/user` | 全局组件 |
| `views/system/user/profile/resetPwd.vue` | 修改密码 | 子组件 | `@/api/system/user` | 全局组件 |
| `views/system/user/profile/userAvatar.vue` | 头像裁剪/上传 | 子组件 | `@/api/system/user` | `vue-cropper`、`process.env`、`.sync`、`el-icon-*` |

### 6.1 system 模块 API 明细

| API 文件 | 接口路径前缀/用途 | 使用页面 |
| --- | --- | --- |
| `api/system/config.js` | `/system/config/*` | `system/config/index.vue` |
| `api/system/dept.js` | `/system/dept/*` | `system/dept/index.vue` |
| `api/system/dict/type.js` | `/system/dict/type/*` | `system/dict/index.vue`、`data.vue`、`tool/gen/editTable.vue` |
| `api/system/dict/data.js` | `/system/dict/data/*`（含 `getDicts` 供全局字典使用） | `system/dict/data.vue`、`detail.vue`、`main.js` 全局方法 |
| `api/system/menu.js` | `/system/menu/*` | `system/menu/index.vue`、`system/role/index.vue`、`tool/gen/editTable.vue` |
| `api/system/notice.js` | `/system/notice/*` | `system/notice/index.vue`、`ReadUsers.vue` |
| `api/system/post.js` | `/system/post/*` | `system/post/index.vue` |
| `api/system/role.js` | `/system/role/*`、`authUser/*`、`deptTree` | `system/role/index.vue`、`authUser.vue`、`selectUser.vue` |
| `api/system/user.js` | `/system/user/*`、`profile/*`、`authRole`、`deptTree` | `system/user/index.vue`、`view.vue`、`authRole.vue`、`profile/*.vue` |

## 7. 模块五：系统工具（tool）

| 视图文件 | 功能 | 路由 | API 模块 | 公共组件/依赖 |
| --- | --- | --- | --- | --- |
| `views/tool/build/index.vue` | 表单构建器 | 动态菜单**待确认** | 无 | `@/utils/generator/*`、`DraggableItem.vue`、`RightPanel.vue`、`CodeTypeDialog.vue`、`IconsDialog.vue`、`TreeNodeDialog.vue`、`vuedraggable`、`js-beautify`、`highlight.js`、`$set`、`$listeners`、`beforeDestroy` |
| `views/tool/build/DraggableItem.vue` | 拖拽项 | 子组件 | 无 | `vuedraggable`、`$listeners`、`$set` |
| `views/tool/build/RightPanel.vue` | 属性面板 | 子组件 | 无 | `this.$set` 11 处、`slot-scope`、`slot`、`el-icon-*`、`::v-deep` |
| `views/tool/build/CodeTypeDialog.vue` | 代码类型弹窗 | 子组件 | 无 | `slot`、`$listeners`、`$attrs` |
| `views/tool/build/IconsDialog.vue` | 图标选择弹窗 | 子组件 | 无 | `slot`、`$listeners`、`$attrs`、`::v-deep` |
| `views/tool/build/TreeNodeDialog.vue` | 树节点弹窗 | 子组件 | 无 | `slot`、`$listeners`、`$attrs` |
| `views/tool/gen/index.vue` | 代码生成列表 | 动态菜单**待确认** | `@/api/tool/gen` | 全局组件、`el-icon-*` |
| `views/tool/gen/editTable.vue` | 修改生成配置 | `/tool/gen-edit/index/:tableId(\d+)`（`dynamicRoutes`，`tool:gen:edit`） | `@/api/tool/gen`、`@/api/system/dict/type`、`@/api/system/menu` | 子组件 `basicInfoForm`、`genInfoForm`；`slot-scope` 11 处 |
| `views/tool/gen/createTable.vue` | 创建表 | 页面内组件 | `@/api/tool/gen` | 弹窗、`.sync`、`slot` |
| `views/tool/gen/importTable.vue` | 导入表 | 页面内组件 | `@/api/tool/gen` | `.sync` 3 处、`.native`、`slot` |
| `views/tool/gen/basicInfoForm.vue` | 基本信息表单 | 子组件 | 无 | `v-model` |
| `views/tool/gen/genInfoForm.vue` | 字段配置表单 | 子组件 | 无 | `slot` 18 处、`.native`、`el-icon-*` |
| `views/tool/swagger/index.vue` | Swagger 内嵌页 | 动态菜单**待确认** | 无（iframe） | `@/components/iFrame`、`process.env` |

### 7.1 tool 模块 API 明细

| API 文件 | 接口路径前缀/用途 | 使用页面 |
| --- | --- | --- |
| `api/tool/gen.js` | `/tool/gen/list`、`db/list`、`importTable`、`createTable`、`preview`、`genCode`、`synchDb` 等 | `tool/gen/*.vue` |

## 8. 模块六：认证与其他 API

| API 文件 | 接口 | 使用页面/模块 |
| --- | --- | --- |
| `api/login.js` | `/login`、`/register`、`/getInfo`、`/unlockscreen`、`/logout`、`/captchaImage` | `login.vue`、`register.vue`、`lock.vue`、`store/modules/user.js`、`store/modules/lock.js` |
| `api/menu.js` | `/getRouters` | `store/modules/permission.js` |

> API 模块合计：`api/` 下 27 个 JS 文件（含 `menu.js`、`login.js`、`monitor/*`、`system/*`、`tool/*`）。

## 9. 公共组件清单与依赖关系

### 9.1 公共组件目录（`src/components`）

| 组件 | 类型 | 被哪些模块使用（基于源码静态引用 + 全局注册） |
| --- | --- | --- |
| `Pagination/index.vue` | 全局注册 | `main.js` 全局注册，业务列表页通用（`monitor/**`、`system/**`、`tool/gen`） |
| `RightToolbar/index.vue` | 全局注册 | 同上 |
| `DictTag/index.vue` | 全局注册 | 业务页及 `DictData` 字典体系 |
| `Editor/index.vue` | 全局注册 | 富文本编辑页面（具体使用页按源码 import/标签出现为准；组件在 `main.js` 全局注册） |
| `FileUpload/index.vue` | 全局注册 | 文件上传业务页 |
| `ImageUpload/index.vue` | 全局注册 | 图片上传业务页 |
| `ImagePreview/index.vue` | 全局注册 | 图片预览业务页 |
| `DictData/index.js` | 全局安装 | `main.js` 调用 `DictData.install()` |
| `Crontab/index.vue`（及 `second/minute/hour/day/month/week/year/result.vue`） | 局部引入 | `views/monitor/job/index.vue` |
| `IconSelect/index.vue` + `requireIcons.js` | 局部引入 | `views/system/menu/index.vue`、`views/tool/build/*`（图标选择） |
| `TreePanel/index.vue` | 局部引入 | `views/system/user/index.vue`（部门树） |
| `ExcelImportDialog/index.vue` | 局部引入 | `views/system/user/index.vue` |
| `iFrame/index.vue` | 局部引入 | `views/monitor/druid/index.vue`、`views/tool/swagger/index.vue` |
| `Breadcrumb/index.vue` | 布局/页面 | 布局面包屑 |
| `Hamburger/index.vue` | 布局 | `Navbar`/`TopBar` |
| `HeaderSearch/index.vue` | 布局 | `Navbar` 搜索（`fuse.js`） |
| `Screenfull/index.vue` | 布局 | 全屏按钮 |
| `SizeSelect/index.vue` | 布局 | 尺寸选择 |
| `ThemePicker/index.vue` | 布局 | 主题选择 |
| `PanThumb/index.vue` | 通用 | 头像/缩略图展示（具体引用见源码） |
| `ParentView/index.vue` | 路由 | 动态路由 `ParentView` 容器 |
| `RuoYi/Doc/index.vue`、`RuoYi/Git/index.vue` | 参考 | 若依文档/Git 外链组件（动态路由或布局中按配置使用） |

### 9.2 布局组件（`src/layout`）

| 文件 | 职责 | 依赖 |
| --- | --- | --- |
| `layout/index.vue` | 整体布局壳 | `Sidebar`、`Navbar`、`TagsView`、`AppMain`、`Settings` 等、`ResizeHandler` mixin |
| `layout/components/AppMain.vue` | 主内容区 `<router-view>` + `keep-alive` + `transition` | store `tagsView` |
| `layout/components/Navbar.vue` | 顶部导航 | `Breadcrumb`、`HeaderSearch`、`Screenfull`、`SizeSelect`、`ThemePicker`、`HeaderNotice`、`HeaderQuota`、用户菜单 |
| `layout/components/Sidebar/index.vue` | 侧边栏容器 | `Logo`、`SidebarItem`、`el-menu` |
| `layout/components/Sidebar/SidebarItem.vue` | 菜单项/子菜单递归 | `Item`、`Link`、`:collapse`、旧 `slot="title"` |
| `layout/components/Sidebar/Link.vue` | 菜单链接 | `router-link tag="span"`（Vue2 语法） |
| `layout/components/Sidebar/Item.vue` | 菜单图标/标题 | `SvgIcon` |
| `layout/components/Sidebar/Logo.vue` | Logo | `process.env.VUE_APP_LOGO`（若有） |
| `layout/components/Sidebar/FixiOSBug.js` | iOS 菜单修复 mixin | — |
| `layout/components/TagsView/index.vue` | 多标签页 | `ScrollPane`、`v-for` + `$refs.tag` 数组、`.native`、`beforeDestroy` |
| `layout/components/TagsView/ScrollPane.vue` | 标签滚动 | `.native`、`beforeDestroy`、`::v-deep` |
| `layout/components/Settings/index.vue` | 布局设置抽屉 | `el-drawer`、`v-model`、`el-icon-*` |
| `layout/components/TopBar/index.vue` | 顶栏（TopNav 模式） | `Hamburger`、`Breadcrumb`、`HeaderNotice`、`HeaderQuota`、`beforeDestroy`、`slot` |
| `layout/components/TopNav/index.vue` | 顶部菜单导航 | `el-menu`、`slot`、`beforeDestroy` |
| `layout/components/HeaderNotice/index.vue`、`DetailView.vue` | 通知 | `DetailView` 被 `system/notice/index.vue` 引用，19 处 `::v-deep` |
| `layout/components/HeaderQuota.vue` | 配额显示 | store/API（按源码）、`slot`、`beforeDestroy` |
| `layout/components/IframeToggle/index.vue` | iframe 切换 | — |
| `layout/components/InnerLink/index.vue` | 内链容器 | 路由 `InnerLink` |
| `layout/components/Copyright/index.vue` | 版权 | — |
| `layout/mixin/ResizeHandler.js` | 响应式侧边栏 | `beforeDestroy` |

### 9.3 公共样式与生成器

- `src/assets/styles/index.scss`、`ruoyi.scss`、`element-variables.scss`、`sidebar.scss` 等 9 个样式文件。
- `src/utils/generator/*`：代码生成/表单构建器的模板与配置（`config.js`、`html.js`、`js.js`、`css.js`、`render.js`、`drawingDefault.js`、`icon.json`），被 `views/tool/build/*` 使用；其中含旧版 Vue2 代码模板字符串与 `$listeners`/`slot` 等文本，需确认是否一并升级生成模板。

## 10. 业务模块依赖关系总结

```text
main.js
 ├─ api/system/dict/data.js (getDicts) ──> 全局字典方法
 ├─ api/system/config.js (getConfigKey) ──> 全局方法
 ├─ utils/ruoyi.js ──> parseTime/resetForm/addDateRange/selectDictLabel(s)/handleTree
 ├─ utils/request.js (download) ──> 全局下载
 ├─ components/{Pagination,RightToolbar,DictTag,Editor,FileUpload,ImageUpload,ImagePreview}
 ├─ components/DictData/install ──> 全局字典
 ├─ directive/* ──> v-hasPermi/v-hasRole/v-clipboard/v-dialogDrag*
 ├─ plugins/* ──> $auth/$cache/$modal/$tab/$download
 ├─ router/index.js ──> Layout + constantRoutes/dynamicRoutes
 └─ permission.js ──> store/modules/user.js ──> store/modules/permission.js
                         └─ api/menu.js (/getRouters) ──> loadView 动态加载 src/views/**

views/monitor/*   ──> api/monitor/* (14 个模块) + 全局组件/Pagination/DictTag/RightToolbar
views/system/*    ──> api/system/* (9 个模块) + 全局组件 + TreePanel/IconSelect/ExcelImportDialog/HeaderNotice.DetailView
views/tool/*      ──> api/tool/gen + utils/generator/* + vuedraggable + js-beautify/highlight.js
views/dashboard/* ──> echarts + resize mixin
views/login|register|lock|redirect|error/* ──> api/login 或纯静态
views/monitor/mirror/* ──> api/monitor/device + api/monitor/mirror + player.js (WebCodecs/WebSocket)
```

## 11. 待确认项（业务模块）

| 编号 | 事项 | 说明 |
| --- | --- | --- |
| M1 | 各业务页面在后端菜单中的实际名称、层级、权限标识、组件路径 | 动态菜单由后端 `/getRouters` 返回，前端无法仅靠静态代码确认；需导出运行时菜单数据核对 |
| M2 | `views/index.vue` 与 `views/index_v1.vue`、`views/dashboard/*` 的实际使用关系 | 静态路由只指向 `views/index`；`index_v1.vue` 未发现引用；`dashboard` 组件是否仍被菜单/页面引用需运行时确认 |
| M3 | `tool/build` 表单构建器与 `tool/gen` 代码生成器生成模板的目标版本 | 是否随本次升级同步生成 Vue3 模板，需业务/开发确认（不能删除现有功能） |
| M4 | `RuoYi/Doc`、`RuoYi/Git`、`PanThumb` 等公共组件的实际引用位置 | 本次静态依赖扫描未命中直接 import，可能通过动态路由/全局配置使用，需运行时/全量搜索确认 |
| M5 | 业务页面中 `Editor`、`FileUpload`、`ImageUpload`、`ImagePreview` 的具体使用页面 | 组件在 `main.js` 全局注册，业务页以标签方式使用；迁移时需全量核对模板用法与 `v-model` 绑定 |
| M6 | `monitor/mirror` 投屏模块的后端会话协议与 WebCodecs 浏览器兼容范围 | 不改后端接口，但迁移后需实机/模拟器联调确认 `/scrcpy/video/*` 与 `/ws/scrcpy/video` 行为一致 |
