# 01 项目结构与技术审计

## 1. 审计范围与说明

- 审计对象：`monitor-ui/` 前端工程（若依 RuoYi-Vue 风格管理后台）。
- 审计方式：只读分析当前仓库源码与配置文件，未修改任何业务代码、未修改后端接口。
- 审计基线日期：2026-12-15。
- 说明：本阶段未执行 `npm install`、构建、lint、单测或浏览器运行验证；本文所有结论均来自静态代码阅读。涉及后端动态下发数据（如 `/getRouters` 菜单数据）或第三方库未来版本适配的结论，均标注 **待确认**。

## 2. 项目概览

| 项目 | 值 | 依据 |
| --- | --- | --- |
| 包名 | `ruoyi` | `monitor-ui/package.json` |
| 版本 | `3.9.2` | `monitor-ui/package.json` |
| 描述 | 监控管理系统 | `monitor-ui/package.json` |
| 技术栈 | Vue 2 + Element UI + Vue Router 3 + Vuex 3 + Axios + Webpack（Vue CLI 4） | `monitor-ui/package.json`、`vue.config.js` |
| 语言 | JavaScript（无 TypeScript 配置/源码） | 目录与源码扫描 |
| API 风格 | Options API（`export default { data, computed, methods, ... }`），未发现 Composition API / `<script setup>` | 全量视图与组件扫描 |
| 路由模式 | `history` | `src/router/index.js` |
| 认证方式 | 前端 Cookie 保存 JWT Token（键 `Admin-Token`），请求头 `Authorization: Bearer <token>` | `src/utils/auth.js`、`src/utils/request.js` |

## 3. 目录结构

```text
monitor-ui/
├── package.json
├── babel.config.js
├── vue.config.js
├── .env.development / .env.production / .env.staging
├── public/
│   └── index.html                # EJS 模板变量（htmlWebpackPlugin.options.title）
└── src/
    ├── main.js                   # 应用入口
    ├── App.vue
    ├── permission.js             # 全局路由守卫
    ├── settings.js               # 默认设置
    ├── api/                      # 接口封装（login、menu、system/**、monitor/**、tool/**）
    ├── assets/                   # 图标 svg、图片、全局样式
    ├── components/               # 公共业务组件
    ├── directive/                # 全局指令
    ├── layout/                   # 后台布局
    ├── plugins/                  # $auth/$cache/$modal/$tab/$download
    ├── router/                   # 静态路由与动态路由定义
    ├── store/                    # Vuex 模块
    ├── utils/                    # request、auth、ruoyi、dict、generator 等
    └── views/                    # 业务页面
```

### 3.1 目录职责与关键文件

| 分类 | 路径 | 说明 |
| --- | --- | --- |
| 入口文件 | `src/main.js` | 引入 Vue、Element UI、全局样式、Store、Router、指令、插件、图标、权限守卫；挂载全局方法与组件 |
| 根组件 | `src/App.vue` | 路由出口 `<router-view />` |
| 路由 | `src/router/index.js` | `constantRoutes`、`dynamicRoutes`，重写 `Router.prototype.push/replace` 吞掉重复导航异常 |
| 路由守卫 | `src/permission.js` | Token 校验、白名单、锁定页、拉取用户信息与动态路由 |
| 状态管理 | `src/store/index.js`、`src/store/modules/*` | `app`、`settings`、`user`、`permission`、`tagsView`、`dict`、`lock` |
| 请求封装 | `src/utils/request.js` | Axios 实例、请求/响应拦截器、通用 `download` |
| 认证工具 | `src/utils/auth.js` | Cookie 读写 Token |
| 权限控制 | `src/permission.js`、`src/store/modules/permission.js`、`src/utils/permission.js`、`src/directive/permission/*` | 动态路由、权限判断、按钮指令 |
| 公共组件 | `src/components/*` | 分页、字典、上传、图片、富文本、树选择、表格工具等 |
| 全局插件 | `src/plugins/*` | `$auth`、`$cache`、`$modal`、`$tab`、`$download` |
| 业务页面 | `src/views/*` | `monitor`、`system`、`tool`、`dashboard`、登录/注册/锁屏等 |
| 图标 | `src/assets/icons` | `index.js` 使用 `require.context` 批量注册 SVG |
| 布局 | `src/layout` | 侧边栏、顶栏、TagsView、主区域、设置抽屉、通知等 |

## 4. 入口与启动流程

`src/main.js` 启动链路：

1. 引入全局样式与 Element UI 主题变量。
2. 挂载全局方法到 `Vue.prototype`：`getDicts`、`getConfigKey`、`parseTime`、`resetForm`、`addDateRange`、`selectDictLabel`、`selectDictLabels`、`download`、`handleTree`。
3. 全局注册组件：`DictTag`、`Pagination`、`RightToolbar`、`Editor`、`FileUpload`、`ImageUpload`、`ImagePreview`。
4. `Vue.use(directive)`、`Vue.use(plugins)`、`DictData.install()`、`Vue.use(Element, { size: Cookies.get('size') || 'medium' })`。
5. 引入 `./assets/icons`、`./permission`。
6. `new Vue({ el: '#app', router, store, render })`。

**Vue3 迁移影响（详见第 10 节）**：入口需改为 `createApp(App).use(...)`；`Vue.prototype` 需改为 `app.config.globalProperties`；`Vue.use/mixin/component/directive` 需改为实例方法；`Vue.set` 与 `Vue.mixin` 用法需重构。

## 5. 依赖版本确认

依据 `monitor-ui/package.json`：

### 5.1 运行时依赖

| 依赖 | 版本 | 用途 |
| --- | --- | --- |
| `vue` | `2.6.12` | 核心框架 |
| `element-ui` | `2.15.14` | UI 组件库 |
| `vue-router` | `3.4.9` | 路由 |
| `vuex` | `3.6.0` | 状态管理 |
| `axios` | `0.30.3` | HTTP 请求 |
| `@riophae/vue-treeselect` | `0.4.0` | 树形下拉 |
| `vuedraggable` | `2.24.3` | 拖拽排序 |
| `vue-count-to` | `1.0.13` | 数字滚动 |
| `vue-cropper` | `0.5.5` | 头像裁剪 |
| `echarts` | `5.4.0` | 图表 |
| `quill` | `2.0.2` | 富文本编辑器 |
| `sortablejs` | `1.10.2` | 拖拽（上传组件排序） |
| `clipboard` | `2.0.8` | 复制 |
| `fuse.js` | `6.4.3` | 模糊搜索（HeaderSearch） |
| `highlight.js` | `9.18.5` | 代码高亮 |
| `js-beautify` | `1.13.0` | 代码格式化（表单构建器） |
| `js-cookie` | `3.0.1` | Cookie 操作 |
| `jsencrypt` | `3.0.0-rc.1` | RSA 加密（登录） |
| `nprogress` | `0.2.0` | 路由进度条 |
| `screenfull` | `5.0.2` | 全屏 |
| `file-saver` | `2.0.5` | 文件保存 |
| `core-js` | `3.37.1` | polyfill |

### 5.2 开发/构建依赖

| 依赖 | 版本 | 用途 |
| --- | --- | --- |
| `@vue/cli-service` | `4.4.6` | Vue CLI / Webpack 4 构建 |
| `@vue/cli-plugin-babel` | `4.4.6` | Babel 插件 |
| `vue-template-compiler` | `2.6.12` | Vue 2 模板编译 |
| `sass` | `1.32.13` | Sass 编译 |
| `sass-loader` | `10.1.1` | Sass loader |
| `compression-webpack-plugin` | `6.1.2` | Gzip 压缩 |
| `script-ext-html-webpack-plugin` | `2.1.5` | 脚本内联/控制 |
| `svg-sprite-loader` | `5.1.1` | SVG 雪碧图 |
| `babel-plugin-dynamic-import-node` | `2.3.3` | 按需加载转换 |
| `chalk` | `4.1.0` | 终端输出 |
| `connect` | `3.6.6` | 本地预览服务依赖（`build/index.js`） |

> 注：`package.json` 中 `preview` 脚本引用 `node build/index.js --preview`，当前仓库未在本次清单中确认 `monitor-ui/build/` 目录是否存在，**待确认**。

## 6. API 风格识别

- 全项目页面与组件均使用 Vue 2 Options API：`data()`、`computed`、`watch`、`methods`、生命周期钩子、`mixins`。
- 未发现 `setup()`、`ref`、`reactive`、`computed`（组合式）、`<script setup>` 或 TypeScript 文件。
- 结论：**纯 Options API 项目**。迁移 Vue3 后 Options API 仍受支持，可在迁移期保持 Options API 以降低风险；后续是否引入 Composition API 需另行确认。

## 7. 登录认证流程

### 7.1 Token 存储

- 文件：`src/utils/auth.js`。
- 使用 `js-cookie` 读写 Cookie，Token 键名为 `Admin-Token`。
- 提供 `getToken()`、`setToken(token)`、`removeToken()`。

### 7.2 登录页

- 文件：`src/views/login.vue`。
- 调用 `src/api/login.js` 的 `login()`（`POST /login`）。
- 登录表单含验证码（`GET /captchaImage`）与"记住密码"（Cookies 保存账号密码）。
- 登录成功后调用 `setToken(res.token)`，随后进入路由守卫拉取用户信息及动态路由。
- 密码传输：登录页引入 `jsencrypt` 工具，按配置决定是否加密（具体开关以 `login.vue` 源码为准）。

### 7.3 路由守卫认证链路

文件：`src/permission.js`。

1. `router.beforeEach` 启动 NProgress。
2. 无 Token 时：
   - 命中白名单 `/login`、`/register` 直接放行；
   - 否则重定向 `/login?redirect=<fullPath>`。
3. 有 Token 时：
   - 设置页面标题（`settings/setTitle`）；
   - 访问 `/login` 重定向 `/`；
   - 锁屏状态检查（`store.getters.isLock` 与 `/lock` 路由）；
   - 若 `store.getters.roles.length === 0`：
     - `store.dispatch('GetInfo')` 拉取用户信息（`GET /getInfo`）；
     - 成功后 `store.dispatch('GenerateRoutes')` 生成可访问路由；
     - `router.addRoutes(accessRoutes)` 动态注册；
     - `next({ ...to, replace: true })` 重新进入目标路由；
     - 失败则 `store.dispatch('LogOut')` 并提示错误。
4. `router.afterEach` 关闭 NProgress。

### 7.4 用户信息获取

- `src/store/modules/user.js` 中 `GetInfo`：
  - 调用 `src/api/login.js` 的 `getInfo()`（`GET /getInfo`）；
  - 写入 `roles`、`permissions`、`user` 等状态；
  - 配合 `getters.js` 暴露给页面与权限判断。
- 退出：`LogOut` 调用 `logout()`（`POST /logout`），清理 Token 与路由状态。
- 锁屏/解锁：`src/api/login.js` 提供 `unlockScreen`（`/unlockscreen`），`src/store/modules/lock.js` 管理锁屏状态。

## 8. 路由与权限控制

### 8.1 静态路由

`src/router/index.js`：

- `constantRoutes`：`/redirect/:path(.*)`、`/login`、`/register`、`/404`、`/401`、首页 `index`、`/lock`、`/user/profile`。
- `dynamicRoutes`：需要权限的隐藏页面，包括：
  - `/system/user-auth`（`system:user:edit`）
  - `/system/role-auth`（`system:role:edit`）
  - `/system/dict-data`（`system:dict:list`）
  - `/monitor/job-log`（`monitor:job:list`）
  - `/tool/gen-edit`（`tool:gen:edit`）
- 路由模式 `history`；`scrollBehavior` 返回顶部。
- 重写 `Router.prototype.push/replace`，捕获并忽略重复导航错误。

### 8.2 动态路由与菜单权限

- 文件：`src/store/modules/permission.js`。
- `GenerateRoutes` 调用 `src/api/menu.js` 的 `getRouters()`（`GET /getRouters`）从后端获取菜单/路由树。
- `filterAsyncRouter` 递归转换后端菜单数据：
  - `component: 'Layout'` → 布局组件；
  - `component: 'ParentView'` → `ParentView`；
  - `component: 'InnerLink'` → `InnerLink`；
  - 其他组件路径通过 `loadView(view)` 动态加载：
    - 生产环境使用 `() => import('@/views/' + view)`；
    - 开发环境使用动态 `require([`@/views/${view}`], resolve)`。
- `filterDynamicRoutes` 按 `permissions`、`roles` 过滤静态 `dynamicRoutes`。
- `rewriteRoutes` 在末尾追加 `{ path: '*', redirect: '/404', hidden: true }` 兜底。
- 菜单渲染：`src/layout/components/Sidebar` 基于 `permission.routes` 渲染；`TopNav`/`TopBar` 提供顶部导航模式。

### 8.3 按钮权限与角色权限

- 指令：
  - `v-hasPermi`（`src/directive/permission/hasPermi.js`）：判断权限标识，无权限时移除元素；
  - `v-hasRole`（`src/directive/permission/hasRole.js`）：判断角色。
- 工具函数：`src/utils/permission.js` 提供 `checkPermi`、`checkRole`。
- 超级权限：
  - 权限含 `*:*:*` 视为拥有全部权限；
  - 角色含 `admin` 视为超级管理员。
- 路由级权限：动态路由由后端菜单下发；`dynamicRoutes` 按 `permissions` 字段过滤。

## 9. Axios 请求封装、上传与下载

### 9.1 Axios 实例

文件：`src/utils/request.js`。

- `baseURL: process.env.VUE_APP_BASE_API`；
- `timeout: 10000`；
- 默认 `Content-Type: application/json;charset=utf-8`。

### 9.2 请求拦截器

1. 若存在 Token 且请求头未设置 `isToken: false`，注入 `Authorization: Bearer <token>`。
2. GET 请求通过 `tansParams` 将 `params` 拼接到 URL，并清空 `config.params`。
3. 防重复提交：
   - 默认对 `POST`/`PUT` 生效，可通过请求头 `isToken`/`repeatSubmit`/`interval` 控制；
   - 使用 `sessionStorage`（`plugins/cache`）在 `interval`（默认 1000ms）内比较 `url + data`；
   - 重复时 `Promise.reject(new Error('数据正在处理，请勿重复提交'))`；
   - 请求体超过 5MB 时跳过防重校验。

### 9.3 响应拦截器与错误处理

- 默认成功码 `200`；错误文案优先取 `errorCode[code]`，其次 `res.data.msg`。
- 二进制响应（`blob`/`arraybuffer`）直接返回 `res.data`。
- `code === 401`：
  - 使用 `MessageBox.confirm` 提示"登录状态已过期"；确认后 `LogOut` 并跳转 `/index`；
  - 通过模块级 `isRelogin.show` 防止重复弹窗；
  - `Promise.reject('无效的会话，或者会话已过期，请重新登录。')`。
- `code === 500`：`Message.error` 并 reject。
- `code === 601`：`Message.warning` 并 reject。
- 其他非 200：`Notification.error` 并 reject。
- 网络异常：根据 `error.message` 映射为"后端接口连接异常 / 系统接口请求超时 / 系统接口XXX异常"，`Message.error` 提示 5 秒。

### 9.4 文件下载

- `src/utils/request.js` 导出 `download(url, params, filename, config)`：
  - `POST`，`application/x-www-form-urlencoded`，`responseType: 'blob'`；
  - 显示 `Loading.service`；
  - `blobValidate` 校验后 `file-saver` 保存；否则解析 JSON 错误消息；
  - 异常时提示"下载文件出现错误，请联系管理员！"。
- `src/plugins/download.js` 挂载 `$download`：
  - `name(name, isDelete)` → `/common/download`；
  - `resource(resource)` → `/common/download/resource`；
  - `zip(url, name)` → 自定义 zip 下载；
  - 均使用 `axios` 直连并手动携带 Bearer Token，`responseType: 'blob'`。

### 9.5 文件上传

- 公共组件 `FileUpload`、`ImageUpload` 使用 Element UI `el-upload`：
  - 上传地址基于 `process.env.VUE_APP_BASE_API` 拼接 `/common/upload`；
  - 请求头携带 `Authorization: Bearer <token>`；
  - 上传成功回调解析返回的文件名/URL；
  - 上传组件支持拖拽排序（`sortablejs`）、删除、预览。
- 业务页面（如 `views/system/user/profile/userAvatar.vue`）也有独立的头像上传逻辑。

## 10. 若依公共组件审计

| 组件 | 路径 | 主要职责 | 已知 Vue2/Element UI 用法 | 迁移注意 |
| --- | --- | --- | --- | --- |
| 分页 | `src/components/Pagination/index.vue` | 列表分页，双向同步 `page`/`limit` | `:visible.sync`（内部或关联弹窗）、`$attrs`/`$listeners` 透传 | Vue3 使用 `v-model:page` / `v-model:limit` 或保持 props+emit；Element Plus Pagination API 调整 |
| 右工具栏 | `src/components/RightToolbar/index.vue` | 表格搜索显隐、列显隐、刷新 | `slot="..."`、`::v-deep`、`el-icon-*`、`:visible.sync` | 插槽改 `v-slot`；`::v-deep` 改 `:deep()`；图标替换 |
| 字典标签 | `src/components/DictTag/index.vue` | 字典值转标签渲染 | 唯一使用 `filters` 与模板管道 `handleArray` | Vue3 移除 `filters`，需改为方法调用或 computed |
| 字典安装 | `src/components/DictData/index.js`、`src/utils/dict/*` | 全局字典插件、`getDicts`、`Dict`/`DictMeta`/`DictData`/`DictOptions`/`DictConverter` | `Vue.mixin` 全局混入、`Vue.set` 3 处 | `Vue.mixin` → `app.mixin`；`Vue.set` 响应式可直接赋值/使用 `reactive` |
| 图标 | `src/components/SvgIcon/index.vue`、`src/components/IconSelect/*` | SVG 图标渲染与选择 | `require.context`、`$listeners`、`:class` 动态类、`el-icon-*` | `import.meta.glob` 替代 `require.context`；Element Plus 图标改为组件引入 |
| 富文本 | `src/components/Editor/index.vue` | 基于 `quill` 的编辑器 | `value` + `$emit('input')`、`$children[0].$refs.input.click()`、`beforeDestroy`、`process.env`、`::v-deep`（组件内样式）、既有 `this.quill.format` 小写 bug | `v-model` 子组件需适配 `modelValue` 或使用兼容；移除 `$children`；`beforeDestroy` → `beforeUnmount`；排查 quill 2 与 Vue3 生命周期 |
| 文件上传 | `src/components/FileUpload/index.vue` | 多文件上传、拖拽排序、提示插槽 | `value`/`input`、`slot="tip"`、`process.env`、`Sortable`、`transition-group tag="ul"`、`beforeDestroy` | `v-model` 适配；插槽语法；Element Plus Upload 文件列表插槽/属性变化 |
| 图片上传 | `src/components/ImageUpload/index.vue` | 图片上传、预览、排序 | `value`/`input`、`:visible.sync`、`slot="tip"`、`::v-deep`、`el-icon-plus`、`Sortable` | 同上；图标替换；`el-dialog` 用 `v-model` |
| 图片预览 | `src/components/ImagePreview/index.vue` | 图片预览 | `slot="error"`、`process.env`、`::v-deep` | 插槽与样式语法适配 |
| 图片裁剪 | `src/components/ImagePreview/index.vue` 旁接 `vue-cropper` 的使用方（个人中心头像） | 头像裁剪 | `vue-cropper@0.5.5` | 需核对 Vue3 兼容版本，**待确认** |
| 树形选择 | `src/components/TreePanel/index.vue`、`@riophae/vue-treeselect` | 部门/菜单树选择 | `slot-scope`、`::v-deep`、`beforeDestroy`、直接修改 tree node `expanded` | `vue-treeselect` 仅 Vue2，需替换为 Vue3 版本/替代库，**待确认** |
| 树形选择（第三方） | `@riophae/vue-treeselect@0.4.0` | 下拉树 | Vue2 专用组件 | 迁移需替换，**待确认** |
| 定时任务 | `src/components/Crontab/*` | Cron 表达式生成 | `v-model`（组件内部 props）、Element UI 组件、`slot` | Element Plus API 与 `v-model` 更新事件适配 |
| Excel 导入 | `src/components/ExcelImportDialog/index.vue` | Excel 导入弹窗 | `slot-attr`、`:visible.sync`、`process.env` | 插槽与 Dialog API 适配；确认后端接口不变 |
| 代码生成器组件 | `src/views/tool/*`、`src/utils/generator/*` | 表单构建、代码生成 | `$listeners`、大量 `v-model`、`slot`、`el-icon-*`、`$set` | 迁移重点区域，重构量较大 |
| 其他公共组件 | `Breadcrumb`、`Hamburger`、`HeaderSearch`、`iFrame`、`PanThumb`、`ParentView`、`Screenfull`、`SizeSelect`、`ThemePicker`、`RuoYi/Doc`、`RuoYi/Git` | 布局/工具组件 | 混用 `.native`、`::v-deep`、`$listeners`、`beforeDestroy`、`fuse.js` | 按 Vue3 语法逐项适配 |

> 表格组件：项目未封装独立 Table 组件，业务页面直接使用 Element UI `el-table` + `Pagination` + `RightToolbar`。Vue3 迁移需逐页适配 `el-table` 插槽（`slot-scope` → `#default`）与 `el-icon-*`。

## 11. 全局基础设施

### 11.1 插件

| 插件 | 文件 | 说明 |
| --- | --- | --- |
| `$auth` | `src/plugins/auth.js` | 权限/角色判断封装 |
| `$cache` | `src/plugins/cache.js` | localStorage/sessionStorage 封装，支持 JSON |
| `$modal` | `src/plugins/modal.js` | `Message`、`MessageBox`、`Notification` 封装 |
| `$tab` | `src/plugins/tab.js` | 标签页/路由跳转操作，使用 `router.currentRoute`（6 处） |
| `$download` | `src/plugins/download.js` | 文件下载 |

### 11.2 指令

| 指令 | 文件 | 说明 |
| --- | --- | --- |
| `v-hasPermi` | `src/directive/permission/hasPermi.js` | 按钮权限 |
| `v-hasRole` | `src/directive/permission/hasRole.js` | 角色权限 |
| `v-clipboard` | `src/directive/module/clipboard.js` | 复制 |
| `v-dialogDrag` | `src/directive/dialog/drag.js` | 弹窗拖拽 |
| `v-dialogDragHeight` / `v-dialogDragWidth` | `src/directive/dialog/dragHeight.js`、`dragWidth.js` | 弹窗高度/宽度拖拽 |

Vue3 指令生命周期钩子名称变化：`bind` → `beforeMount`、`inserted` → `mounted`、`update` → `updated`（`componentUpdated` → `updated`、`unbind` → `unmounted`），需要逐指令适配。

### 11.3 状态管理模块

| 模块 | 文件 | 职责 |
| --- | --- | --- |
| `app` | `src/store/modules/app.js` | 侧边栏展开、设备类型、尺寸 |
| `settings` | `src/store/modules/settings.js` | 布局设置、标题、主题 |
| `user` | `src/store/modules/user.js` | Token、用户信息、角色、权限、登录/退出 |
| `permission` | `src/store/modules/permission.js` | 动态路由生成与过滤 |
| `tagsView` | `src/store/modules/tagsView.js` | 多标签页状态 |
| `dict` | `src/store/modules/dict.js` | 字典缓存 |
| `lock` | `src/store/modules/lock.js` | 锁屏状态 |

### 11.4 布局组件

`src/layout/index.vue` 及 `layout/components/`：`AppMain`、`Navbar`、`Sidebar`（`SidebarItem`、`Link`、`Logo`、`Item`、`FixiOSBug`）、`TagsView`（含 `ScrollPane`）、`Settings`、`TopBar`、`TopNav`、`HeaderNotice`（含 `DetailView`）、`HeaderQuota`、`IframeToggle`、`InnerLink`、`Copyright`；混入 `layout/mixin/ResizeHandler.js`。

已发现的 Vue2/旧语法点：
- `Sidebar/Link.vue` 使用 `<router-link tag="span">`（Vue Router 4 移除 `tag` prop）；
- `SidebarItem.vue` 使用 `slot="title"`（旧插槽语法）；
- `TagsView/index.vue` 使用 `v-for` + `this.$refs.tag` 数组（Vue3 不再自动收集数组 ref）；
- 多个布局组件使用 `beforeDestroy`、`::v-deep`、`popper-append-to-body` 等；
- `Layout` 使用 `path` 模块（需 Vite 侧替代）。

### 11.5 构建与配置

- `vue.config.js`：Vue CLI 配置（devServer proxy、别名 `@` → `src`、`svg-sprite-loader`、`compression-webpack-plugin`、`script-ext-html-webpack-plugin`、CSS/SCSS 配置等）。
- `babel.config.js`：Babel 预设与动态导入插件。
- `.env.development` / `.env.production` / `.env.staging`：定义 `VUE_APP_*` 变量（含 `VUE_APP_BASE_API` 等）。
- `public/index.html`：使用 EJS 模板变量与 `htmlWebpackPlugin.options.title`。
- `src/assets/icons/index.js`：`require.context('./svg', false, /\.svg$/)` 批量注册 SVG。
- `src/assets/styles/element-variables.scss`：Element UI 主题变量文件，迁移 Element Plus 时需替换为 Element Plus 的 SCSS 变量体系。

## 12. Vue2 → Vue3 不兼容代码扫描结果

以下统计基于对 `monitor-ui/src` 的静态模式扫描（计数为模式匹配出现次数，可能受注释/生成器模板字符串影响，具体以逐文件核对为准）：

| 模式 | 命中次数 | 涉及文件数 | 说明/迁移影响 |
| --- | --- | --- | --- |
| `.sync` | 124 | 42 | Vue3 移除 `.sync`，改 `v-model:propName`；主要用于 `el-dialog :visible.sync`、`Pagination` 等 |
| `slot="..."`（旧插槽属性） | 121 | 47 | Vue3 移除 `slot` 属性，改 `v-slot`/`#`；含 `slot="footer"`、`slot="tip"`、`slot="title"`、`slot="error"` 等 |
| `slot-scope` | 113 | 29 | Vue3 移除 `slot-scope`，改 `#default="scope"`；集中于业务表格 |
| `.native` | 61 | 33 | Vue3 移除 `.native` 修饰符，事件需通过 `emits`/透传处理 |
| `beforeDestroy` | 20 | 20 | Vue3 改为 `beforeUnmount` |
| `Vue.set` / `this.$set` | 3 + 28 | 8 | Vue3 移除 `Vue.set`/`$set`，改为直接赋值或响应式结构重构；`$set` 集中于 `mirror/index.vue`（11 处）、`tool/build/RightPanel.vue`（11 处）等 |
| `filters` / 管道 | 1 | 1 | `components/DictTag/index.vue` 使用 `filters` 与模板管道，Vue3 移除 `filters` |
| `$children` | 1 | 1 | `components/Editor/index.vue` 访问子组件，Vue3 移除 `$children` |
| `$listeners` | 9 | 6 | Vue3 合并 `$attrs` 并移除 `$listeners`；涉及 `SvgIcon`、生成器模板、`tool/build` 弹窗组件 |
| `$attrs` | 5 | 5 | Vue3 `$attrs` 行为变化（含 `class`/`style`/事件），需核对透传逻辑 |
| `Vue.prototype` | 14 | 2 | `main.js`、`plugins/index.js`，Vue3 改 `app.config.globalProperties` |
| `Vue.mixin` | 1 | 1 | `utils/dict/index.js`，Vue3 改 `app.mixin` |
| `addRoutes` | 5 | 2 | `permission.js`、`store/modules/permission.js`，Vue Router 4 移除 `Router.prototype.addRoutes`，改用 `router.addRoute` 并逐个移除旧路由 |
| `require.context` / 动态 `require` | 3 | 3 | `assets/icons/index.js`、`components/IconSelect/requireIcons.js`、`store/modules/permission.js`；Vite 用 `import.meta.glob` |
| `process.env` | 22 | 18 | Vite 使用 `import.meta.env`；涉及请求 baseURL、上传地址、WS 地址、设置项等 |
| `::v-deep` | 46 | 12 | Vue3 SFC 使用 `:deep()`；集中于 `ImageUpload`、`TreePanel`、`HeaderNotice/DetailView`、`device`、`mirror` 等 |
| `el-icon-*` / icon 属性 | 411 | 62 | Element Plus 图标改为 `@element-plus/icons-vue` 组件；`icon="el-icon-*"` 属性变为图标组件插槽/prop |
| `router.currentRoute` | 6 | 1 | `plugins/tab.js`，Vue Router 4 中 `currentRoute` 为 ref，需 `.value` |
| v-for 字符串 ref 数组 | 1 | 1 | `views/monitor/mirror/index.vue` 使用 `:ref="'tile-' + item.serial"`，Vue3 需函数 ref |
| `v-model` 子组件 `value`/`input` | 8 | 4 | `Editor`、`FileUpload`、`ImageUpload` 及生成器模板，Vue3 默认 `modelValue`/`update:modelValue`，需兼容 |
| `mixins` | 6 | 6 | 布局与 dashboard 图表组件；Vue3 仍支持 `mixins`，但需检查生命周期名与实例属性 |
| `v-model`（含 Element 组件） | 447 | 59 | 大部分 Element Plus 仍支持 `v-model`，但需逐组件核对绑定语义（如 `el-radio` 的 `label`、`el-dialog` 的 `visible` → `v-model`） |
| `new Vue` | 2 | 2 | `main.js`、`store/index.js`，改为 `createApp` 与 `createStore` |
| `Vue.use` | 7 | 5 | 改为 `app.use` |
| `destroyed` | 0 | 0 | 未发现 |
| `v-slot` | 0 | 0 | 项目未使用新式 `v-slot`，全部为旧插槽语法 |

### 12.1 其他已确认的 Vue2/Element UI 特有用法（按文件/范围）

- `el-dialog` 使用 `:visible.sync`、`custom-class`、`append-to-body`；Element Plus 中 `custom-class` 改为 `class` 或 `modal-class` 相关属性（需核对具体版本 API），`visible` 改为 `model-value`/`v-model`。
- `el-upload` 的 `slot="tip"`、`this.$refs.upload.$children[0].$refs.input.click()`（Editor）、文件列表结构变化。
- `el-switch` 的 `active-color` / `inactive-color` 在 Element Plus 改为 `active-color` 仍可用？需按 Element Plus 版本核对，**待确认**。
- `el-submenu` 在 Element Plus 改为 `el-sub-menu`。
- `el-icon-*` 图标类名与 `icon="el-icon-..."` 属性需全部替换为 SVG/图标组件。
- `size="mini"` 在 Element Plus 已移除，`mini` 需映射为 `small` 或自定义尺寸。
- `el-radio-button label="..."` / `el-radio label="..."`：Element Plus 中 `label` 作为值语义与 `value` 变化（2.6+ 推荐 `value`），**待确认**项目锁定的 Element Plus 版本后统一处理。
- `popper-append-to-body` 在 Element Plus 中部分组件改为 `teleported`，**待确认**。
- `router-link tag="span"`：Vue Router 4 移除 `tag`，需改为自定义标签包 `<router-link custom v-slot="{ navigate }">` 或 `<router-link>` + 样式。
- 动态路由 `addRoutes` 改为 `addRoute`；Vue Router 4 中 `path: '*'` 需改为 `/:pathMatch(.*)*`。
- `src/views/system/user/profile`：路由 `Profile` 未定义 `:activeTab` 路径参数，而代码中存在 `router.push({ name: 'Profile', params: { activeTab: 'resetPwd' } })`；Vue Router 4 会丢弃未在路径中声明的 `params`，需改为 `query` 或在路由中声明参数，**待确认**最终方案（不改变用户可感知行为）。
- `src/utils/dict/Dict.js` 中 `Vue.set` 需移除；`Vue.mixin` 全局字典混入在 Vue3 可保留 `app.mixin`，但需检查对 `$options`/实例属性的依赖。
- `src/utils/generator/*` 生成的是 Vue2 代码模板，属于代码生成器输出模板，需单独评估是否随生成器一起升级（属于工具功能，不能删除）。
- `echarts@5.4.0` 为框架无关库，但 `dashboard` 图表组件使用 Vue2 生命周期与 `mixins`，需适配。
- `vue-cropper@0.5.5`、`@riophae/vue-treeselect@0.4.0`、`vue-count-to@1.0.13`、`vuedraggable@2.24.3`、`element-ui@2.15.14` 均为 Vue2 生态依赖，需替换/升级，详见 `03-dependency-analysis.md`。

## 13. 审计发现的既有问题（仅记录，未修改）

1. `src/components/Editor/index.vue` 中 `this.quill.format("image", false)` 使用小写 `quill`，与实例 `this.Quill` 不一致，存在既有功能缺陷；同时依赖 `$children`，Vue3 下必然失效。
2. `src/views/system/user/profile` 的 `Profile` 路由未声明 `:activeTab` 参数，与 `params` 跳转方式组合在 Vue Router 4 下行为不一致（见 12.1）。
3. `package.json` 的 `preview` 脚本依赖 `build/index.js`，该文件/目录是否保留 **待确认**。
4. 项目存在未使用的 `src/views/index_v1.vue`（未被路由或页面引用），迁移时可按"不删除原有业务功能"原则保留或确认后再处理，**待确认**。

## 14. 不确定项 / 待确认清单

| 编号 | 事项 | 原因 | 影响阶段 |
| --- | --- | --- | --- |
| Q1 | 后端 `/getRouters` 实际返回的菜单与组件路径清单 | 动态菜单由运行环境后端下发，静态代码无法确认全部映射 | 业务模块迁移、路由联调 |
| Q2 | `Element Plus` 目标版本及对应 API 细节（`el-radio` label/value、`el-upload`、`popper` 等） | 尚未确定升级目标版本 | 组件迁移 |
| Q3 | `@riophae/vue-treeselect`、`vue-cropper`、`vue-count-to`、`vuedraggable` 的 Vue3 替代方案 | 需核实各库 Vue3 版本兼容性/维护状态 | 依赖替换 |
| Q4 | 是否保留 Vuex 4 或迁移 Pinia | 涉及状态管理架构决策，需确认 | 状态管理迁移 |
| Q5 | Vite 主版本、Node 版本要求、包管理器（npm/pnpm/yarn） | 构建工具链方案未定 | 工具链迁移 |
| Q6 | `src/views/index_v1.vue`、`src/views/tool/build` 等工具页面是否全部纳入首轮迁移 | 需业务方确认优先级与范围 | 迁移排期 |
| Q7 | `preview` 脚本依赖的 `build/index.js` 是否存在/保留 | 本次未确认目录内容 | 构建脚本迁移 |
| Q8 | 投屏 WebCodecs 播放器依赖的浏览器/网络策略与后端 WebSocket 路径是否保持不变 | 不改后端接口前提下保持 `/ws/scrcpy/video` 协议，但需运行时验证 | 投屏模块回归 |

## 15. 本阶段验证状态

- 未修改任何项目代码、配置或依赖。
- 未执行 `npm install`、`npm run build`、lint、单元测试或浏览器验证。
- 本文档结论均为静态审计结果；迁移阶段需为每项结论补充编译与运行时验证。
