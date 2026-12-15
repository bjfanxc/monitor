# 06 基础设施迁移报告（Vue2 → Vue3）

- 迁移基准：`monitor-ui/`（原若依 Vue2 项目，唯一业务依据）
- 迁移目标：`frontend-v3/`
- 约束：不改后端接口地址与参数格式、不改 Token 认证机制、保留权限标识和菜单数据结构、保留原有业务行为；不新增第三方依赖（NProgress / file-saver / screenfull / sortablejs 均以原生能力替代）。
- 阶段结论：六类基础设施已迁移完成并通过类型检查、Lint、生产构建与基础浏览器冒烟验证；业务页面尚未迁移，动态路由中指向未迁移页面的组件会回退到 404 并输出告警。按要求在此暂停后续业务迁移。

## 一、迁移清单（新增 / 修改文件）

### 1. 登录认证

| 文件 | 说明 |
| --- | --- |
| `frontend-v3/src/utils/auth.ts` | 保持原项目 Cookie 名 `Admin-Token` 的 Token 读写实现（`js-cookie`） |
| `frontend-v3/src/api/auth.ts` | `/login`、`/register`、`/getInfo`、`/unlockscreen`、`/logout`、`/captchaImage`（timeout 20000） |
| `frontend-v3/src/api/menu.ts` | `/getRouters` 动态菜单接口与 `RouterMenu` 类型 |
| `frontend-v3/src/stores/user.ts` | 用户 / Token 状态：login、getInfo、logout、fedLogOut、resetState；头像拼接 `BASE_API`，空头像默认 `profile.jpg`，roles 为空默认 `['ROLE_DEFAULT']` |
| `frontend-v3/src/utils/request.ts` | 401 登录过期统一弹窗、退出并跳转 `/index` |
| `frontend-v3/src/views/login/index.vue` | 登录页（验证码开关、失败刷新验证码、redirect 跳转） |
| `frontend-v3/src/assets/images/profile.jpg` | 自原项目复制的默认头像 |

### 2. 请求封装

| 文件 | 说明 |
| --- | --- |
| `frontend-v3/src/utils/request.ts` | Axios 实例（`VITE_APP_BASE_API`、timeout 10000、JSON 头）；请求/响应拦截器；GET 参数通过 `tansParams` 拼接；POST/PUT 防重复提交（sessionStorage `sessionObj`、间隔 1000ms、5MB 限制）；`isToken: false` / `repeatSubmit: false` 支持；blob/arraybuffer 直返；错误码 401/500/601/其它；网络错误映射；`download(url, params, filename, config)` 与 `request<T>` |
| `frontend-v3/src/utils/cache.ts` | `createCache` 封装 sessionStorage / localStorage（set/get/setJSON/getJSON/remove） |
| `frontend-v3/src/utils/errorCode.ts` | 401/403/404/default 错误码文案 |
| `frontend-v3/src/utils/ruoyi.ts` | `blobValidate`、`tansParams` 等请求相关工具 |
| `frontend-v3/src/components/FileUpload/index.vue` | 文件上传组件：默认 `/common/upload`、Bearer Token、数量/大小/类型校验、逗号文件名校验、成功码 200 取 `fileName`、v-model（`modelValue` 兼容 `value`）、原生拖拽排序 |
| `frontend-v3/src/utils/download.ts` | 下载插件：`name` / `resource` / `zip` / `saveAs` / `printErrMsg`，保留 `/common/download`、`/common/download/resource` 接口与 `download-filename` 响应头解析 |

### 3. 路由系统

| 文件 | 说明 |
| --- | --- |
| `frontend-v3/src/router/index.ts` | Vue Router 4（history 模式、scrollBehavior） |
| `frontend-v3/src/router/routes.ts` | 静态路由 `/redirect`、`/login`、`/404`、`/401`、`/`→`/dashboard`、兼容重定向 `/index`→`/dashboard`；`dynamicRoutes` 5 条（保留原路径与权限标识） |
| `frontend-v3/src/types/router.d.ts` | `RouteMeta` 扩展（title/icon/permissions/roles/noCache/affix/link 等） |
| `frontend-v3/src/permission.ts` | 全局路由守卫：进度条、白名单 `['/login','/register']`、无 Token 跳转登录并携带 redirect、有 Token 时拉取用户信息与动态路由、失败清理并回首页、动态标题、afterEach 结束进度条 |
| `frontend-v3/src/views/redirect/index.vue` | 刷新中转页，读取 `params.path` 与 `query` 后 replace |
| `frontend-v3/src/views/error/404.vue` | 404 页面 |
| `frontend-v3/src/views/error/401.vue` | 401 无权限页（保留原返回逻辑与文案） |
| `frontend-v3/src/utils/progress.ts` | 轻量顶部进度条（替代 NProgress） |
| `frontend-v3/src/layout/index.vue` | Layout：动态侧边菜单、折叠、退出登录、KeepAlive 路由缓存、标签页状态采集（visited/cached/iframe、affix、持久化恢复）、`/dashboard` 缓存 |

### 4. 权限系统

| 文件 | 说明 |
| --- | --- |
| `frontend-v3/src/utils/permission.ts` | `checkPermi/checkRole`、`hasPermiOr/hasPermiAnd/hasRoleOr/hasRoleAnd`（`*:*:*` 与 `admin` 超级权限） |
| `frontend-v3/src/directives/permission.ts` | `v-hasPermi`、`v-hasRole` 指令（不满足时移除元素，非法值抛错） |
| `frontend-v3/src/directives/index.ts` | 指令注册 |
| `frontend-v3/src/stores/permission.ts` | 动态路由生成：`getRouters` 菜单深拷贝、`filterAsyncRouter`、`filterChildren`、`filterDynamicRoutes`、`addRoute` + 清理重注册、catch-all → `/404`、`routes/sidebarRouters/defaultRoutes/topbarRouters`、`resetRoutes`、`import.meta.glob` 路由懒加载 |
| `frontend-v3/src/layout/components/SidebarMenuItem.vue` | 递归动态菜单：hidden 过滤、单子菜单折叠、图标映射、外链/内部 query、`meta.link` 外链打开 |
| `frontend-v3/src/components/ParentView/index.vue` | `ParentView` 透传路由出口 |
| `frontend-v3/src/layout/components/InnerLink/index.vue` | `InnerLink` iframe 容器（读取 `meta.link`） |

### 5. 状态管理（Vuex → Pinia）

| 文件 | 原 Vuex 模块 | 说明 |
| --- | --- | --- |
| `frontend-v3/src/stores/user.ts` | `user.js` | token/id/name/nickName/avatar/roles/permissions/密码状态 |
| `frontend-v3/src/stores/permission.ts` | `permission.js` | 路由与菜单状态 |
| `frontend-v3/src/stores/dict.ts` | `dict.js` | Map 字典缓存 |
| `frontend-v3/src/stores/tagsView.ts` | `tagsView.js` | visitedViews/cachedViews/iframeViews，增删/关闭左右/其他/全部、持久化（`tags-view-visited`，仅非 affix） |
| `frontend-v3/src/stores/app.ts` | `app.js` | 侧栏折叠、设备、尺寸，持久化 `sidebarStatus`/`size` |
| `frontend-v3/src/stores/settings.ts` | `settings.js` | 全局配置（含 theme），初始化读取 `layout-setting`，`changeSetting`/`setTitle` |
| `frontend-v3/src/settings.ts` | `settings.js` 默认值 | 补充 `theme: '#409EFF'` 等 |
| `frontend-v3/src/utils/dynamicTitle.ts` | `utils/dynamicTitle.js` | 动态标题组合式函数 |
| `frontend-v3/src/stores/index.ts` | — | Pinia 实例 |

### 6. 若依工具函数与组合式封装

| 文件 | 说明 |
| --- | --- |
| `frontend-v3/src/utils/ruoyi.ts` | `parseTime`、`resetForm`、`addDateRange`、`selectDictLabel`、`selectDictLabels`、`sprintf`、`parseStrEmpty`、`mergeRecursive`、`handleTree`、`tansParams`、`getNormalPath`、`blobValidate` |
| `frontend-v3/src/utils/validate.ts` | `isPathMatch/isEmpty/isHttp/isExternal/validUsername/validURL/validEmail/...` |
| `frontend-v3/src/utils/cache.ts` | 本地/会话缓存 |
| `frontend-v3/src/utils/modal.ts` | `this.$modal` 的 Vue3 模块化替代（消息、通知、确认、Loading） |
| `frontend-v3/src/utils/tab.ts` | 原 `plugins/tab.js` 的 Vue3 替代：`refreshPage/closeOpenPage/closePage/closeAllPage/closeLeftPage/closeRightPage/closeOtherPage/openPage/updatePage` |
| `frontend-v3/src/utils/download.ts` | 原 `plugins/download.js` 的 Vue3 替代 |
| `frontend-v3/src/composables/useFullscreen.ts` | 原生 Fullscreen API 组合式函数（替代 `screenfull`） |
| `frontend-v3/src/composables/useDict.ts` | 字典加载/转换组合式函数（缓存优先、按类型加载） |
| `frontend-v3/src/types/dict.ts` | 字典类型定义 |
| `frontend-v3/src/components/DictTag/index.vue` | 字典标签组件（options/value/separator/showValue） |
| `frontend-v3/src/api/system/dict/data.ts` | `/system/dict/data/type/{dictType}` 等字典接口 |
| `frontend-v3/src/api/system/config.ts` | 配置接口（原项目同路径） |

### 7. 入口与文档

| 文件 | 说明 |
| --- | --- |
| `frontend-v3/src/main.ts` | 引入 `@/permission`、指令注册、Element Plus 样式补充 |
| `docs/refactor/06-infrastructure-migration.md` | 本报告 |

## 二、核心实现对照说明

### 1. 登录认证

- 登录接口：`POST /login`，请求体 `{ username, password, code, uuid }`，关闭 Token 头与重复提交校验；验证码接口 `/captchaImage` 超时 20s，路径与参数格式未改变。
- Token 存储：仍使用 Cookie `Admin-Token`（`js-cookie`），与 Vue2 一致，未改认证头格式。
- Token 自动携带：请求拦截器在 `headers.isToken !== false` 时设置 `Authorization: 'Bearer ' + token`。
- 登录状态判断：路由守卫以 `getToken()` 是否存在为准。
- 用户信息获取：`/getInfo`，头像非 http 时拼接 `VITE_APP_BASE_API`；空头像使用 `profile.jpg`；roles 为空时默认 `['ROLE_DEFAULT']`；保留 `isDefaultModifyPwd/isPasswordExpired` 状态字段。
- 退出登录：调用 `/logout`，`finally` 中清理本地状态与 Token；布局退出与守卫失败路径均会重置动态路由。
- 登录过期：响应拦截器 401 使用 `isRelogin.show` 防重入，确认后调用退出并 `window.location.href = '/index'`，同时新增 `/index` → `/dashboard` 兼容重定向。

### 2. 请求封装

- `baseURL = import.meta.env.VITE_APP_BASE_API`，`timeout = 10000`。
- GET 请求使用 `tansParams` 将 `params` 拼接到 URL 并清空 `config.params`。
- POST/PUT 默认防重复提交：以 `url + data + 时间戳` 为 key，间隔 1000ms，请求体序列化长度限制 5MB，重复时 reject `数据正在处理，请勿重复提交`；`headers.repeatSubmit === false` 跳过。
- 响应拦截器：blob/arraybuffer 直接返回 `res.data`；`code` 默认 200；500 错误提示；601 警告并 reject；其它非 200 通知并 reject；401 走登录过期流程；网络错误映射“后端接口连接异常 / 系统接口请求超时 / 系统接口xxx异常”。
- 文件下载：保留 `request.download(url, params, filename, config)`（urlencoded + blob + 错误解析）以及下载插件 `name/resource/zip`。
- 文件上传：`FileUpload` 默认 action `/common/upload`，`VITE_APP_BASE_API + action`，Bearer Token，成功码 200 使用 `res.fileName`，输出逗号分隔字符串。

### 3. 路由系统

- Vue Router 4 history 模式；静态路由保留原项目 redirect/login/404/401 语义，首页在原 Vue2 中为 `/index`，v3 骨架为 `/dashboard`，因此增加 `/index` 兼容重定向并保留 `/dashboard` 作为首页。
- 动态路由由 `getRouters` 返回菜单树生成；使用 `import.meta.glob('../views/**/*.vue')` 实现懒加载；找不到对应视图时告警并回退 404。
- `dynamicRoutes` 保留原 5 条路径与权限标识（`system:user:edit`、`system:role:edit`、`system:dict:list`、`monitor:job:list`、`tool:gen:edit`），因对应业务页面未迁移，组件以字符串路径延迟解析。
- 路由守卫与原 `permission.js` 流程一致：白名单、无 Token 重定向登录、有 Token 拉取用户信息后生成并注册动态路由，再以 `{ ...to, replace: true }` 重放导航；失败退出并回首页。
- 404 由 catch-all 路由重定向；路由缓存通过 Layout 的 `<KeepAlive :include="cachedViews">` 实现，Layout 监听路由维护 tagsView 状态并初始化 affix 标签。
- 刷新中转 `/redirect/:path(.*)` 保留。

### 4. 权限系统

- 角色与权限判断保留 `admin` 与 `*:*:*` 超级权限规则。
- `v-hasPermi` / `v-hasRole` 在 `mounted` 阶段判断，不满足移除 DOM；非法标签值抛错（提示与原项目一致）。
- 动态路由静态表按 `permissions` / `roles` 过滤（OR 语义，与原 `hasPermiOr/hasRoleOr` 一致）。
- 动态菜单加载：`sidebarRouters = constantRoutes.concat(sidebarRoutes)`，菜单组件递归渲染并支持 hidden、单子菜单折叠、外链与内部 query。
- 路由过滤：`filterChildren` 与原项目一致，对 `type=true` 的菜单展开 `ParentView` 子路由并拼接父路径；`sidebarRoutes` 与 `rewriteRoutes` 使用独立深拷贝，避免路径展开互相污染（对照原项目两次 `JSON.parse(JSON.stringify)` 的行为）。
- 新增 `resetRoutes()` 用于退出登录/重新登录时移除已注册动态路由，适配 Vue Router 4 无 `addRoutes`、只能逐条 `removeRoute` 的限制。

### 5. 状态管理

- Vuex 六个核心模块一一映射到 Pinia：`user/permission/dict/tagsView/app/settings`。
- `app` 保留 `sidebar.opened/withoutAnimation/hide`、`device`、`size` 与 localStorage 持久化。
- `settings` 保留原字段并补充 `theme`；`sideTheme` 处理与原项目一致（存储为 `theme-dark` 时回落 `theme-light`）。
- `tagsView` 持久化键为原项目使用的 `tags-view-visited`，仅保存非 affix 视图，全部关闭时清理。
- Vuex `Map` 字典缓存改用 Pinia state 中的 Map。

### 6. 若依工具函数

- 日期：`parseTime` 保留原格式占位符与补零逻辑，并为 `resetForm` 适配 Vue3 `FormInstance`。
- 字典：`selectDictLabel/selectDictLabels` + `useDict` + `DictTag`；原 `DictData` 混入以组合式 `useDict` 替代。
- 数据格式化/表格树：`handleTree`、`mergeRecursive`、`sprintf` 等行为与原 `utils/ruoyi.js` 一致。
- 下载：原生 Blob + `<a download>` 替代 `file-saver`，保留文件名响应头解析与错误 JSON 解析。
- 表单重置：`resetForm` 接收模板 ref 或 `FormInstance`。
- 全屏：原生 `document.fullscreenElement` / `requestFullscreen` / `exitFullscreen` 组合式函数，保留 `isFullscreen/isEnabled/toggle/enter/exit/onChange`。
- Vue2 插件迁移：`this.$modal`、`this.$tab`、`this.$auth`、`this.$cache`、`this.$download` 不再挂载全局原型，改为模块导出/组合式函数；其中 `modal/cache/download/tab/permission` 均已提供对应能力。

## 三、测试结果

### 已执行命令（真实结果）

在 `d:\ideaspace\monitor\frontend-v3` 下：

1. `npm run type-check` → 退出码 0，无类型错误。
2. `npm run lint` → 退出码 0，ESLint 无告警。
3. `npm run build` → 退出码 0，`4028 modules transformed`，产物生成成功；仅有两条非阻断告警：单个 chunk 超过 500 kB（dashboard 含 ECharts），以及 `request.ts` 动态导入 `stores` 的 `INEFFECTIVE_DYNAMIC_IMPORT`（为避免与 `user` 循环依赖保留，构建仍正常）。

### 浏览器冒烟测试（`npm run dev`，Vite 8.4.4，http://127.0.0.1:5173）

| 场景 | 结果 | 证据 |
| --- | --- | --- |
| 未登录访问首页 | 通过 | 地址栏重定向为 `/login?redirect=%2Fdashboard`；账号/密码/验证码/登录按钮与验证码图片正常渲染；`GET /dev-api/captchaImage` 200；控制台无 error |
| 登录失败链路 | 通过 | 填入测试账号/密码/验证码 `0000` 点击登录；发起 `POST /dev-api/login` 200；页面展示后端返回“验证码错误”；自动刷新验证码 `GET /dev-api/captchaImage` 200；地址保持在 `/login`；控制台无未捕获异常 |
| 开发服务器退出 | 通过 | 停止 dev 进程后 5173 端口监听数为 0 |

### 尚未实际运行验证（仅代码对照 / 编译通过）

- 使用真实账号完成登录成功 → Token 写入 Cookie → 跳转首页 → `/getInfo` → `/getRouters` → 动态菜单渲染（缺少可用测试账号，且业务视图尚未迁移）。
- 动态路由指向未迁移业务页面时的回退 404 实际效果、KeepAlive 实际缓存复用效果。
- 401 登录过期弹窗、确认退出、重复请求拦截、`download()` 与上传接口的真实文件流联调。
- 字典接口真实加载与 `DictTag` 渲染、`v-hasPermi/v-hasRole` 在真实菜单页中的 DOM 移除行为。
- 退出登录对动态路由清理的运行时验证（已通过类型检查与代码对照）。

## 四、遗留问题与后续事项

1. **业务页面未迁移**：`views/system`、`views/monitor`、`views/tool` 等尚未迁移，动态菜单访问时 `loadView` 会告警并回退到 404 页面；后续迁移业务页面时需保证组件名（`defineOptions({ name })`）与后端菜单路由 `name` 一致，否则 KeepAlive `include` 无法命中。
2. **锁屏与注册**：原项目 `/lock`（含 lock store 与 `unlockScreen` 调用）、`/register` 页面未迁移；路由白名单仍保留 `/register`，但暂无对应静态路由与页面。`/getInfo` 返回的 `isDefaultModifyPwd`、`isPasswordExpired` 已存入状态，但缺少个人中心页与首次登录/密码过期弹窗逻辑，需在用户中心阶段补齐。
3. **布局外围组件未迁移**：TagsView 标签栏 UI、Breadcrumb、Settings 设置抽屉、Logo 切换等尚未迁移；状态与 `utils/tab.ts` 已准备。因此标签页目前只维护状态与路由缓存，暂无可视标签栏。
4. **全局原型工具未挂载**：原 Vue2 的 `this.$modal/$tab/$auth/$cache/$download/$download` 改为模块导入。后续迁移业务组件时需按 Composition API 方式替换调用，或在需要时统一决定是否通过 `app.config.globalProperties` 兼容挂载（本阶段遵循组合式优先原则未挂载）。
5. **原 `DictData` 混入与字典类**：原 `components/DictData` 全局混入以及 `utils/dict/*` 类未按类迁移，统一以 `useDict` + `DictTag` + `selectDictLabel(s)` 组合式/工具函数替代；涉及直接引用 `DictMeta/DictOptions` 等类的业务代码需改用对应类型与组合式函数。
6. **原生替代实现的细节差异**：进度条、全屏、下载、上传拖拽均为无新增依赖的原生实现，视觉/交互细节与原依赖库（NProgress、screenfull、file-saver、sortablejs）可能有细微差异；401 页面未复制原 `401.gif` 图片，保留文案与返回逻辑。
7. **首页路径**：原项目首页 `/index`，v3 骨架使用 `/dashboard`；已添加 `/index` → `/dashboard` 重定向保证 401 跳转与旧链接可用，若后续要求完全一致可将首页路由迁回 `/index`。
8. **动态路由重置**：Vue Router 4 需逐条移除动态路由，已在 `permissionStore` 中通过 remove 回调实现 `resetRoutes()`；真实多账号切换/退出重登录场景建议在联调阶段重点验证。
9. **构建告警**：`request.ts` 对 Pinia store 的动态导入为打破循环依赖保留，构建提示不会拆包，属预期告警；dashboard chunk 体积偏大与 ECharts 整包引入有关，留待后续性能优化阶段处理。
