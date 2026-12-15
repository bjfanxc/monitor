# 03 依赖兼容性分析

## 1. 说明

- 依赖版本取自 `monitor-ui/package.json`（未修改）。
- 兼容性结论分为：
  - **必须替换/升级**：Vue2 专用，Vue3 不可用或 API 不兼容；
  - **可保留/低风险**：框架无关或已确认提供 Vue3 兼容用法，但仍需版本/用法核对；
  - **待确认**：能否升级及其目标版本需要进一步验证。
- 本阶段未安装/升级任何依赖，未做实测构建；下列迁移版本仅为建议方向，最终版本锁定需在迁移阶段确认。

## 2. 依赖清单与兼容性矩阵

### 2.1 框架与 UI

| 依赖 | 当前版本 | Vue3/Vite 兼容性 | 迁移方案 | 风险 |
| --- | --- | --- | --- | --- |
| `vue` | `2.6.12` | 必须升级 | 升级至 Vue 3.x（具体小版本**待确认**） | 高（全量语法迁移） |
| `element-ui` | `2.15.14` | 仅 Vue2 | 替换为 `element-plus`（版本**待确认**，建议按 Vue3 兼容的稳定版锁定） | 高（组件 API/插槽/图标/尺寸/事件全面适配） |
| `vue-router` | `3.4.9` | 仅 Vue3 可用 v4 | 升级至 `vue-router@4` | 高（`addRoutes`、`*` 路由、`router-link tag`、`currentRoute`、`params` 行为） |
| `vuex` | `3.6.0` | 仅 Vue3 可用 v4 | 升级至 `vuex@4`；是否改用 Pinia **待确认**（默认建议保留 Vuex 4 以降低架构变更） | 中 |
| `vue-template-compiler` | `2.6.12` | Vue3 不再使用 | 移除，改用 `@vue/compiler-sfc` / Vite 插件 | 高（构建链路） |

### 2.2 Vue2 专用组件库

| 依赖 | 当前版本 | Vue3/Vite 兼容性 | 迁移方案 | 风险 / 待确认 |
| --- | --- | --- | --- | --- |
| `@riophae/vue-treeselect` | `0.4.0` | 仅 Vue2 | 替换为 Vue3 可用的树选择实现：如 `treeselectjs` / `vue3-treeselect` / Element Plus `el-tree-select`（需评估功能覆盖：搜索、异步、多选、清除等） | 高；具体选型**待确认**，需保证部门/菜单树选择功能不缺失 |
| `vuedraggable` | `2.24.3` | Vue2 专用 | 升级 `vuedraggable@4`（基于 `sortablejs` 的 Vue3 版本） | 中；需核对 `tool/build` 拖拽与上传排序行为 |
| `vue-count-to` | `1.0.13` | Vue2 组件 | 使用 `vue3-count-to` 或基于 `@vueuse/core`/requestAnimationFrame 自研等价组件 | 低；`dashboard/PanelGroup` 数字滚动效果需保持 |
| `vue-cropper` | `0.5.5` | 需核对 Vue3 版本 | 核对是否已有 Vue3 兼容版本（如 `vue-cropper@next` 等），否则替换为 Vue3 兼容的裁剪库 | 中；**待确认**；影响个人中心头像裁剪 |

### 2.3 框架无关或工具库

| 依赖 | 当前版本 | Vue3/Vite 兼容性 | 迁移方案 | 风险 / 备注 |
| --- | --- | --- | --- | --- |
| `axios` | `0.30.3` | 可在 Vue3/Vite 中继续使用 | 保留现有封装；是否升级到 1.x **待确认**（升级需核对拦截器/配置/错误对象差异） | 低 |
| `echarts` | `5.4.0` | 框架无关 | 保留；仅需适配图表容器组件生命周期 | 低 |
| `quill` | `2.0.2` | 框架无关，但需核对与 Vue3 生命周期/组件封装的配合 | 保留 quill 2，重写 `Editor` 封装 | 中 |
| `sortablejs` | `1.10.2` | 框架无关 | 保留；与 `FileUpload`/`ImageUpload` 或 `vuedraggable@4` 配合 | 低 |
| `clipboard` | `2.0.8` | 框架无关 | 保留；`v-clipboard` 指令生命周期需适配 Vue3 | 低 |
| `fuse.js` | `6.4.3` | 框架无关 | 保留 | 低 |
| `highlight.js` | `9.18.5` | 框架无关 | 保留；如后续升级需核对样式/API | 低 |
| `js-beautify` | `1.13.0` | 框架无关 | 保留 | 低 |
| `js-cookie` | `3.0.1` | 框架无关 | 保留 | 低 |
| `jsencrypt` | `3.0.0-rc.1` | 框架无关 | 保留；登录加密逻辑不变 | 低 |
| `nprogress` | `0.2.0` | 框架无关 | 保留 | 低 |
| `screenfull` | `5.0.2` | 框架无关 | 保留；如需升级需核对 API | 低 |
| `file-saver` | `2.0.5` | 框架无关 | 保留 | 低 |
| `core-js` | `3.37.1` | 可在 Vite 中使用 | 评估是否保留（Vite 下按需 polyfill 方案需确认） | 低 |

## 3. 构建工具链迁移分析（Webpack → Vite）

### 3.1 当前构建配置

- `@vue/cli-service@4.4.6`（Vue CLI 4，Webpack 4）。
- `vue.config.js` 包含：devServer proxy、SVG `svg-sprite-loader`、`compression-webpack-plugin`、`script-ext-html-webpack-plugin`、别名 `@` → `src`、SCSS 配置等。
- `babel.config.js`：`@vue/cli-plugin-babel/preset` 等。
- `.env.development` / `.env.production` / `.env.staging`：`VUE_APP_*` 环境变量（至少 `VUE_APP_BASE_API`、`VUE_APP_TITLE` 等，以文件内容为准）。
- `public/index.html`：使用 EJS 模板变量（`<%= htmlWebpackPlugin.options.title %>` 等）。
- `src/assets/icons/index.js`：`require.context` 注册 SVG。

### 3.2 迁移到 Vite 的改造点

| Webpack/Vue CLI 特性 | 目标方案（Vite） | 影响文件/说明 |
| --- | --- | --- |
| `@vue/cli-service` / `vue.config.js` | 新建 `vite.config.js`（或 `.ts`），配置 `@vitejs/plugin-vue`、`@vitejs/plugin-vue-jsx`（若需要）、`resolve.alias`、`server.proxy`、`build` | 构建入口整体替换；devServer proxy 需按当前 `vue.config.js` 规则逐条迁移，保持后端地址不变 |
| `.env` `VUE_APP_*` | `import.meta.env.VITE_*`（Vite 默认仅暴露 `VITE_` 前缀） | 18 个文件、22 处 `process.env`（含 `request.js`、`download.js`、上传组件、`player.js`、`login/register`、`swagger/druid`、`settings.js` 等）；需逐项映射并保留原有环境语义 |
| `require.context` / 动态 `require` | `import.meta.glob` | `assets/icons/index.js`、`components/IconSelect/requireIcons.js`、`store/modules/permission.js` 的 `loadView`；动态视图加载需改为 `import.meta.glob('@/views/**/*.vue')` 并保持组件路径匹配规则 |
| `svg-sprite-loader` | `vite-plugin-svg-icons` 或等价方案 | 保持 `SvgIcon` 的 `<use xlink:href="#icon-xxx">` 渲染方式与现有图标名称 |
| `compression-webpack-plugin` | `vite-plugin-compression` | 保持生产 gzip 输出（按需确认阈值/算法，**待确认**） |
| `script-ext-html-webpack-plugin` | 移除或通过 Vite HTML 注入策略替代 | 核对 `public/index.html` 中内联脚本目的（**待确认**） |
| `babel-plugin-dynamic-import-node` | Vite 原生动态导入，移除 | 需确认原有按需加载/测试用途 |
| `sass` / `sass-loader` | 安装 `sass`（Dart Sass） | 现有 `.scss` 使用 `::v-deep`、Element UI 主题变量，迁移时同步适配 |
| EJS `index.html` | 使用 Vite 环境变量替换语法（`%VITE_*%` 或 `transformIndexHtml`） | 保持页面标题等行为一致 |
| Node 内置模块 `path` 引用 | Vite 侧替换或浏览器 polyfill | 4 个文件引用 `path`（需逐项确认用途，通常用于生成器或工具函数；**待确认**） |
| 全局 `Vue` 引用 | 通过 ESM `import { createApp } from 'vue'` | `main.js`、`store/index.js`、`router/index.js`、指令、插件等 |
| Webpack 特有 `require`/`module.exports` | 统一 ESM | 全项目（当前业务代码主要为 ESM，生成器模板字符串除外） |

### 3.3 Node 与包管理器

- `package.json` 当前声明 `engines.node >= 8.9`、`npm >= 3.0.0`，与 Vite/Vue3/Element Plus 现代工具链不匹配。
- 建议确定升级工具链时同步锁定 Node LTS 版本与包管理器；具体版本**待确认**。

## 4. 主要兼容性风险排序

### 高风险（阻塞迁移）

1. **Vue 2 → Vue 3 全局入口与响应式 API**：`new Vue`、`Vue.prototype`、`Vue.use/mixin/component`、`Vue.set`/`$set`、`$children`、`$listeners`。
2. **模板语法**：`.sync`（124 处/42 文件）、旧 `slot`（121 处/47 文件）、`slot-scope`（113 处/29 文件）、`.native`（61 处/33 文件）、`filters`（`DictTag`）。
3. **Vue Router 4**：`addRoutes`（`permission.js`、`store/modules/permission.js`）、`path: '*'`、`router-link tag`、`router.currentRoute`（`plugins/tab.js` 6 处）、`params` 行为变化。
4. **Element UI → Element Plus**：全量组件事件/插槽/属性/图标/尺寸差异（`el-icon-*` 411 处/62 文件、`el-dialog`/`el-upload`/`el-submenu`/`el-radio`/`el-upload` 文件列表等）。
5. **动态视图加载与图标**：`require.context`/动态 `require` → `import.meta.glob`，影响路由动态组件加载与 SVG 图标注册。
6. **Vue2 专用第三方组件**：`@riophae/vue-treeselect`、`vuedraggable@2`、`vue-count-to`、`vue-cropper`（兼容性**待确认**）。
7. **构建链路整体替换**：Vue CLI/Webpack → Vite，环境变量、代理、SVG、SCSS 主题、HTML 模板全部需重建。
8. **工具类页面（`tool/build`、`tool/gen`）**：大量 `$set`、`$listeners`、拖拽、动态代码模板，迁移复杂度高。

### 中风险

1. **样式**：`::v-deep`（46 处/12 文件）需改 `:deep()`；Element UI 主题 SCSS 变量需换 Element Plus 变量体系。
2. **生命周期**：`beforeDestroy`（20 处/20 文件）→ `beforeUnmount`。
3. **插件/指令**：`$tab` 的 `router.currentRoute`、`$modal`/`$download`/`$auth` 的 `Vue.prototype` 挂载；自定义指令钩子改名；`v-dialogDrag*` DOM 逻辑需回归。
4. **`process.env`**：22 处/18 文件迁移到 `import.meta.env`，涉及 API baseURL、上传、WS、iframe、设置项。
5. **`v-for` ref 数组**：`TagsView` 与 `monitor/mirror/index.vue` 的字符串 ref 在 Vue3 行为变化。
6. **`v-model` 子组件**：`Editor`、`FileUpload`、`ImageUpload` 仍使用 `value`/`input`，Vue3 下需改为 `modelValue`/`update:modelValue` 或兼容写法。
7. **`el-radio`/`el-radio-button` label 语义**：Element Plus 中值绑定相关 API 变化，需按目标版本核对。

### 低风险

1. 框架无关库（`axios`、`echarts`、`sortablejs`、`js-cookie`、`jsencrypt`、`nprogress`、`file-saver`、`screenfull`、`clipboard`、`fuse.js`、`highlight.js`、`js-beautify`）。
2. 原生 JS 投屏播放器 `views/monitor/mirror/player.js`（WebCodecs/WebSocket，与 Vue 版本无关；仅 `process.env` 访问和引入路径需适配）。

## 5. 依赖替换建议清单（仅方案，不在本阶段执行）

| 当前依赖 | 目标方案 | 备注 |
| --- | --- | --- |
| `vue@2.6.12` | `vue@3.x` | 版本锁定**待确认** |
| `element-ui@2.15.14` | `element-plus` | 按目标版本适配组件 API；全量替换 `el-icon-*` |
| `vue-router@3.4.9` | `vue-router@4` | 路由 API 重构 |
| `vuex@3.6.0` | `vuex@4`（或 Pinia，**待确认**） | 建议保留 Vuex 以降低架构变化 |
| `vue-template-compiler@2.6.12` | 移除，使用 `@vue/compiler-sfc` | Vite 插件内置处理 SFC |
| `@riophae/vue-treeselect@0.4.0` | Vue3 树选择替代方案 | **待确认**选型，功能覆盖需评估 |
| `vuedraggable@2.24.3` | `vuedraggable@4` | 核对 props/事件/插槽 |
| `vue-count-to@1.0.13` | `vue3-count-to` 或等价实现 | 保持动画效果 |
| `vue-cropper@0.5.5` | 核对 Vue3 兼容版本/替代库 | **待确认** |
| `@vue/cli-service@4.4.6` 等 | Vite + 对应插件 | 新增 `vite`、`@vitejs/plugin-vue`、`vite-plugin-svg-icons`、`vite-plugin-compression` 等（版本**待确认**） |
| `babel-plugin-dynamic-import-node` | 移除 | Vite 原生支持 |
| `script-ext-html-webpack-plugin` | 移除/替代 | 先确认用途 |
| `svg-sprite-loader` | `vite-plugin-svg-icons` 或等价 | 保持 `SvgIcon` 使用方式 |
| `compression-webpack-plugin` | `vite-plugin-compression` | 保持产物压缩策略 |

## 6. 第三方插件 Vue3 兼容结论速览

- **明确必须替换**：`element-ui`、`@riophae/vue-treeselect`、`vuedraggable@2`、`vue-count-to`、`vue-router@3`、`vuex@3`、`vue@2`。
- **框架无关、可保留**：`axios`、`echarts`、`quill`、`sortablejs`、`clipboard`、`fuse.js`、`highlight.js`、`js-beautify`、`js-cookie`、`jsencrypt`、`nprogress`、`screenfull`、`file-saver`、`core-js`（使用方式需核对）。
- **待确认**：`vue-cropper@0.5.5` 的 Vue3 版本/替代品；`axios` 是否升级至 1.x；`@riophae/vue-treeselect` 替换选型；Vite/Element Plus/Node 具体版本；`quill@2.0.2` 在 Vue3 封装下的稳定用法。

## 7. 待确认项汇总

| 编号 | 事项 | 需确认内容 |
| --- | --- | --- |
| D1 | Vue3、Vite、Element Plus、Vue Router、Vuex 目标版本 | 统一版本矩阵与 Node 版本要求 |
| D2 | 状态管理选型 | Vuex 4 还是 Pinia（默认倾向 Vuex 4 以保持现有 store 结构） |
| D3 | 树选择组件选型 | 替换 `@riophae/vue-treeselect` 的具体库及功能覆盖（多选、异步、搜索、禁用等） |
| D4 | 头像裁剪组件 | `vue-cropper` Vue3 兼容性及替代方案 |
| D5 | `script-ext-html-webpack-plugin` 用途 | 是否仍需内联脚本，决定 Vite HTML 处理方案 |
| D6 | `path` 模块 4 处引用用途 | 决定 Vite 下替换/浏览器 polyfill |
| D7 | `axios` 版本策略 | 保留 0.30.3 还是升级 1.x（升级需回归所有 API 与拦截器行为） |
| D8 | `preview` 脚本依赖的 `build/index.js` | 是否存在及 Vite 下预览脚本替代方案 |
