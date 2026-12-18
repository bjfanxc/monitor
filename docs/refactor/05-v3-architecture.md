# Vue3 新技术架构说明

本阶段在仓库根目录下新增独立的 `../../admin-ui` 工程，作为若依 Vue2 前端（`../../admin-ui-vue2`）向 Vue3 技术栈升级的基础骨架。本阶段未修改 Java 后端、数据库、`../../admin-ui-vue2` 原有代码，也未虚构任何后端接口。

## 1. 隔离方式评估

当前仓库结构为：

- 根目录：Java 后端工程与 `../../admin-ui-vue2`（Vue2 + Vue CLI 4 / Webpack 4）
- 不存在前端 Monorepo / 多入口结构，`../../admin-ui-vue2` 与后端通过静态资源目录和接口路径耦合

评估结论：

- 采用独立的 `../../admin-ui` 目录，拥有独立的 `package.json`、构建配置和依赖树。
- 原 `../../admin-ui-vue2` 保持原样，可继续作为旧版前端独立启动和构建。
- 新旧前端可并行开发、并行部署，后续按模块逐步迁移，迁移完成后再统一切换。
- 不引入 Monorepo 工具（pnpm workspace / turbo 等），避免在原项目架构上增加不必要的改动。

## 2. 技术栈与版本

| 分类 | 技术 | 版本（package.json 声明） |
| --- | --- | --- |
| 框架 | Vue | ^3.5.47 |
| 语言 | TypeScript | ^6.0.3 |
| 构建 | Vite | ^8.4.4 |
| 构建插件 | @vitejs/plugin-vue | ^6.1.1 |
| UI 组件 | Element Plus | ^2.14.9 |
| 路由 | Vue Router | ^4.6.5（按要求固定 4.x） |
| 状态管理 | Pinia | ^4.1.0 |
| HTTP | Axios | ^1.22.0 |
| Cookie | js-cookie | ^3.0.8 |
| 样式 | SCSS（sass） | ^1.109.0 |
| 原子化 CSS | Tailwind CSS | ^3.4.19 |
| 图标 | Lucide Vue Next | ^1.0.0 |
| 图表 | ECharts | ^5.6.0 |
| 类型检查 | vue-tsc | ^3.4.1 |
| 按需导入 | unplugin-auto-import / unplugin-vue-components | ^21.1.0 / ^32.1.0 |
| 规范 | ESLint 9 + typescript-eslint + eslint-plugin-vue + Prettier | 见 package.json |

Node 版本要求：`>=20.19.0`（当前验证环境 Node v24.22.0 / npm 11.19.1）。

## 3. 目录结构

```text
frontend-v3/
├─ .env.development          # 开发环境变量
├─ .env.production           # 生产环境变量
├─ .env.staging              # 预发（staging）环境变量
├─ eslint.config.js          # ESLint 9 Flat Config
├─ postcss.config.js         # Tailwind + Autoprefixer
├─ tailwind.config.js        # Tailwind 配置（关闭 preflight）
├─ tsconfig.json             # TypeScript 严格模式配置
├─ vite.config.ts            # Vite 配置（插件、别名、代理、构建）
├─ index.html
└─ src/
   ├─ api/                   # 接口封装（仅真实存在的接口）
   │  ├─ auth.ts             # /login /getInfo /logout /captchaImage
   │  └─ menu.ts             # /getRouters
   ├─ assets/                # 静态资源
   ├─ components/            # 通用组件
   ├─ composables/           # 组合式函数（useECharts）
   ├─ directives/            # 全局指令（hasPermi 权限指令）
   ├─ layout/                # 布局外壳
   ├─ router/                # 路由与守卫
   ├─ stores/                # Pinia 状态（app / user）
   ├─ styles/                # Tailwind 入口、SCSS 变量与全局样式
   ├─ types/                 # 类型定义（api / user / router）
   ├─ utils/                 # 工具（auth Token、request Axios 封装）
   ├─ views/                 # 页面（login / dashboard / error）
   ├─ App.vue
   ├─ main.ts
   └─ env.d.ts
```

## 4. 配置说明

### 4.1 Vite 开发服务器与生产构建

`vite.config.ts` 主要配置：

- `plugins`：
  - `@vitejs/plugin-vue`
  - `unplugin-auto-import`：自动导入 `vue`、`vue-router`、`pinia` API 及 Element Plus 函数式 API，声明文件输出至 `src/types/auto-imports.d.ts`
  - `unplugin-vue-components`：自动按需注册 `src/components` 组件与 Element Plus 组件，声明文件输出至 `src/types/components.d.ts`
- `resolve.alias`：`@` 指向 `src/`。
- `server`：
  - `host: '0.0.0.0'`
  - `port: Number(env.VITE_PORT || 5173)`
  - 代理配置沿用原项目结构（见 4.2）
- `build`：
  - `outDir: 'dist'`
  - `assetsDir: 'static'`
  - `sourcemap: false`

构建脚本：

- `npm run dev`：启动 Vite 开发服务器
- `npm run build`：`vue-tsc --noEmit && vite build`
- `npm run build:stage`：`vue-tsc --noEmit && vite build --mode staging`
- `npm run preview`：预览构建产物
- `npm run type-check`：仅类型检查
- `npm run lint` / `lint:fix`：ESLint 检查 / 自动修复
- `npm run format` / `format:check`：Prettier 格式化 / 校验

### 4.2 环境变量与 API 代理

环境变量（沿用原项目标题与 Base API 结构，前缀改为 Vite 规范的 `VITE_`）：

| 文件 | 变量 |
| --- | --- |
| `.env.development` | `VITE_APP_TITLE=监控管理系统`、`VITE_APP_BASE_API=/dev-api`、`VITE_PORT=5173`、`VITE_PROXY_TARGET=http://127.0.0.1:8080` |
| `.env.production` | `VITE_APP_TITLE=监控管理系统`、`VITE_APP_BASE_API=/prod-api` |
| `.env.staging` | `VITE_APP_TITLE=监控管理系统`、`VITE_APP_BASE_API=/stage-api` |

开发代理（`vite.config.ts`）：

- 代理目标读取顺序：`VITE_PROXY_TARGET` → `process.env.VUE_APP_PROXY_TARGET` → 默认 `http://127.0.0.1:8080`，保持与原 `../../admin-ui-vue2` 相同的后端地址配置方式。
- `[VITE_APP_BASE_API]`（默认 `/dev-api`）代理到目标地址：
  - `changeOrigin: true`
  - `ws: true`（兼容投屏 `/ws/scrcpy/video` WebSocket）
  - `rewrite` 去除前缀（等价原 `pathRewrite`）
- `^/v3/api-docs/(.*)` 代理到同一目标地址。

### 4.3 TypeScript 严格模式

`tsconfig.json` 已启用：

- `strict: true`
- `noUnusedLocals: true`
- `noUnusedParameters: true`
- `noFallthroughCasesInSwitch: true`
- `moduleResolution: "bundler"`、`isolatedModules: true`、`noEmit: true`
- 路径别名：`"@/*": ["./src/*"]`

历史项目类型迁移策略：

- 新代码统一使用 TypeScript，所有接口响应、Store 状态、路由 Meta 均已建立类型。
- 接口层只定义已验证的真实字段，历史 Vue2 中未确认字段不在本阶段编造。
- 旧模块迁移时优先为 API 与 Store 补类型；对于复杂第三方组件或历史临时数据，可在局部使用类型断言/`unknown` 收窄，而不是关闭全局严格模式。
- 当前新工程 `src/` 中无 `any` 与 `@ts-ignore`。

### 4.4 Element Plus 按需导入

- 组件通过 `unplugin-vue-components` + `ElementPlusResolver` 按需引入并自动注入样式。
- `ElMessage`、`ElMessageBox` 属于函数式 API，在 `src/main.ts` 中显式引入对应样式（`message/style/css`、`message-box/style/css`），在 `src/utils/request.ts` 中显式导入，保证手动导入场景样式正常。
- 生成声明文件 `src/types/auto-imports.d.ts`、`src/types/components.d.ts` 已加入 `.gitignore`，由开发/构建自动生成；已验证即使声明文件不存在，`vue-tsc --noEmit` 仍可通过。

### 4.5 Tailwind CSS 与 SCSS

- `tailwind.config.js`：`content` 覆盖 `index.html` 和 `src/**/*.{vue,js,ts,jsx,tsx}`；关闭 `corePlugins.preflight`，避免 Tailwind 基础重置与 Element Plus 样式冲突。
- `postcss.config.js`：`tailwindcss` + `autoprefixer`。
- `src/styles/tailwind.css`：Tailwind 三行指令，在 `main.ts` 中引入。
- `src/styles/variables.scss`：SCSS 变量（侧边栏宽度、顶栏高度、主色）。
- `src/styles/index.scss`：全局盒模型、字体、背景等基础样式，通过 `@use` 引入变量。
- 组件内使用 `<style scoped lang="scss">`，可 `@use '@/styles/variables.scss' as *;` 复用变量。

### 4.6 Pinia 与 Vue Router

- `src/stores/index.ts` 创建并导出 `pinia` 实例；`main.ts` 中 `app.use(pinia)`。
- `useAppStore`：侧边栏折叠状态。
- `useUserStore`：token、用户信息、角色、权限；`login()` 调用真实 `/login`，`getInfo()` 调用 `/getInfo`，`logout()` 调用 `/logout` 并在 `finally` 中清理状态与 Cookie。
- Token 沿用原项目 Cookie 键 `Admin-Token`，请求头沿用 `Authorization: Bearer <token>`（`src/utils/auth.ts`、`src/utils/request.ts`）。
- 路由（`src/router/index.ts`）：
  - `/login`：登录页（`meta.public = true`）
  - `/`：布局页，重定向 `/dashboard`
  - `/dashboard`：首页
  - `/:pathMatch(.*)*`：404 页面
- 全局前置守卫：
  - 动态设置 `document.title`（`meta.title` + `VITE_APP_TITLE`）
  - 公开路由放行；已登录访问 `/login` 重定向首页
  - 无 Token 跳转 `/login?redirect=...`
  - 有 Token 且用户信息未加载时调用 `getInfo()`，失败则清理 Token 并回到登录页
- 动态路由接口 `getRouters()` 已完成类型化封装（`src/api/menu.ts`），本阶段未接入动态菜单，留待业务迁移阶段。

### 4.7 认证与权限基础设施

- `src/api/auth.ts` 仅封装原项目已确认的真实接口：
  - `POST /login`（`isToken: false`、`repeatSubmit: false`）
  - `GET /getInfo`
  - `POST /logout`
  - `GET /captchaImage`（`isToken: false`，超时 20s）
- `src/utils/request.ts` 保留原项目的响应码处理逻辑：`200` 返回响应体、`401` 重新登录确认、`500` 错误提示、`601` 警告提示，以及超时 / 网络异常提示。
- `src/directives/permission.ts` 提供 `v-hasPermi` 权限指令，支持 `*:*:*` 超级权限，无权限时移除元素。
- `src/composables/useECharts.ts` 按需注册 `BarChart / LineChart / PieChart`、`GridComponent / LegendComponent / TooltipComponent` 与 `CanvasRenderer`，并在组件卸载时释放实例与 resize 监听。

### 4.8 ESLint 与 Prettier

- ESLint 9 Flat Config（`eslint.config.js`）：
  - `@eslint/js` 推荐规则
  - `typescript-eslint` 推荐规则
  - `eslint-plugin-vue` `flat/recommended`
  - `eslint-config-prettier` 关闭与 Prettier 冲突的规则
  - 忽略 `dist/`、`node_modules/` 及自动生成的类型声明
- Prettier（`.prettierrc.json`）：无分号、单引号、`printWidth: 100`、`trailingComma: "es5"`、箭头函数参数始终带括号。
- `.prettierignore` 忽略构建产物、依赖及自动生成声明。

## 5. 示例页面说明

- 登录页（`src/views/login/index.vue`）：调用真实 `/captchaImage` 与 `/login`；根据 `captchaEnabled` 决定是否展示验证码；登录成功后按 `redirect` 跳转。
- 布局页（`src/layout/index.vue`）：侧边栏折叠、用户信息展示、退出登录；使用 Lucide 图标。
- 首页（`src/views/dashboard/index.vue`）：技术栈卡片与 ECharts 示例图表，图表数据为**静态架构示例数据，非业务接口数据**。
- 404 页（`src/views/error/404.vue`）。

## 6. 启动与构建方式

```bash
cd frontend-v3
npm install
npm run dev      # 开发服务器，默认 http://localhost:5173
npm run build    # 类型检查 + 生产构建，产物在 dist/
npm run preview  # 预览生产构建
```

如需指定后端地址，可在启动前设置环境变量 `VITE_PROXY_TARGET`（或兼容原变量 `VUE_APP_PROXY_TARGET`），例如：

```powershell
$env:VITE_PROXY_TARGET = "http://127.0.0.1:8080"
npm run dev
```

## 7. 本阶段验证结果

| 检查项 | 结果 | 说明 |
| --- | --- | --- |
| `npm install` | 通过 | 生成 `package-lock.json` |
| `npm run dev` | 通过 | Vite 8.4.4 启动成功，监听 5173；`GET /` 返回 200，`GET /src/main.ts` 返回 200；验证后已停止进程 |
| `npm run build` | 通过 | `vue-tsc --noEmit` 无错误；Vite 构建 3988 个模块，生成 `dist/` |
| `npm run type-check` | 通过 | 包含移除自动生成声明文件后的复测，均无错误 |
| `npm run lint` | 通过 | 0 error / 0 warning |
| `npm run format:check` | 通过 | 全部匹配文件符合 Prettier 规范 |

验证过程中修复的实际问题：

1. TypeScript 6 报 `baseUrl` 已弃用：移除 `baseUrl`，并将 `paths` 改为相对路径 `"@/*": ["./src/*"]`。
2. 安装时解析到 Vue Router 5：按要求降级并固定为 Vue Router `^4.6.5`。
3. Vite 8 不再接受 SCSS 的 `api: 'modern-compiler'` 配置：移除该配置项，使用 Vite 默认 Sass 编译方式。

尚未验证的内容（需在后续阶段结合实际后端确认）：

- 未启动 Java 后端进行真实 `/login`、`/getInfo`、`/captchaImage` 联调，代理转发链路仅完成配置与启动验证。
- 未进行浏览器端手工点击与 UI 交互回归。
- 未验证生产环境 Nginx `/prod-api` 反向代理部署。

## 8. 遗留问题与后续建议

1. **构建体积提示**：`dashboard` 路由 chunk 生产构建后约 518 kB（含 ECharts），超过 Vite 500 kB 提示阈值。建议后续按需引入 ECharts 图表类型或使用手动分包优化。
2. **lucide-vue-next 弃用提示**：npm 安装时提示 `lucide-vue-next@1.0.0` 已弃用并建议 `@lucide/vue`。本阶段按目标技术栈保留 `lucide-vue-next`，图标实际构建通过；后续如确认可切换，再统一评估替换。
3. **ESLint 9 版本提示**：npm 提示 ESLint 9.39.5 已结束支持；当前 lint 通过，是否升级 ESLint 需后续单独确认（本阶段不擅自升级）。
4. **npm audit**：存在 1 个 moderate 级别依赖告警，未执行 `npm audit fix --force` 以避免破坏性升级，后续单独评估。
5. **登录页与原项目差异**：
   - 原项目 `getInfo` 中的默认头像处理、`process.env.VUE_APP_BASE_API + avatar` 拼接、初始密码/密码过期弹窗提示尚未迁移。本阶段仅保留接口类型字段，具体交互待用户信息与个人中心模块迁移时补齐。
   - 原项目登录后 `lock/unlockScreen` 调用涉及锁屏模块，待对应模块迁移时接入。
6. **动态路由与菜单**：`/getRouters` 接口已封装但未接入路由生成与菜单渲染，属于下一阶段业务迁移范围。
7. **历史业务模块**：原 Vue2 各业务页面、组件、权限按钮、WebSocket 投屏等尚未迁移，本阶段仅完成架构骨架。
