# 10 工具模块 - 系统接口（Swagger）

## 范围

迁移 Vue2 `ruoyi-ui/src/views/tool/swagger/index.vue` 到 `frontend-v3`，菜单路由继续由后端动态菜单下发（component 为 `tool/swagger/index`）。

## 修改文件清单

- `frontend-v3/src/views/tool/swagger/index.vue`（新增）
- 复用 `frontend-v3/src/components/iFrame/index.vue`（未修改）

## 核心实现说明

- 使用 v3 现成的 `iFrame` 组件承载后端接口文档页面，地址为
  `${import.meta.env.VITE_APP_BASE_API}/swagger-ui/index.html`，与 RuoYi 后端 Swagger 路径保持一致。
- 组件名固定为 `Swagger`，保证动态路由按组件名缓存/匹配时行为一致。
- 生产构建下通过 `/prod-api` 前缀代理访问后端页面；开发环境由 Vite 代理转发。

## 测试结果

- 已实测：
  - `npm run type-check`、`npm run build` 通过。
  - 浏览器 E2E（dist 静态服务 + 本地 mock 后端）：访问 `/tool/swagger` 页面正常渲染 iframe，无 Vue 运行时错误、无 ≥400 业务请求（仅忽略 favicon 404）。
- 未验证：
  - 真实后端 Swagger UI 页面加载、接口分组与在线调试。
  - 后端关闭 Swagger 或鉴权失效时的页面表现。

## 遗留问题

- 无已知功能问题。Swagger UI 本身由后端提供，前端仅负责 iframe 嵌入。
