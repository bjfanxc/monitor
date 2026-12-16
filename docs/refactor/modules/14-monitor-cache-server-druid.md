# 14 监控模块 - 缓存 / 服务 / 数据监控（Cache / Server / Druid）

## 范围

迁移缓存监控（缓存信息 + 缓存列表）、服务监控、Druid 数据监控页面。

## 修改文件清单

- `frontend-v3/src/api/monitor/cache.ts`（新增）
- `frontend-v3/src/api/monitor/server.ts`（新增）
- `frontend-v3/src/views/monitor/cache/index.vue`（新增）
- `frontend-v3/src/views/monitor/cache/list.vue`（新增）
- `frontend-v3/src/views/monitor/server/index.vue`（新增）
- `frontend-v3/src/views/monitor/druid/index.vue`（新增）
- 复用但未修改：`src/components/iFrame/index.vue`、`echarts`

## 核心实现说明

- 缓存监控 `cache/index.vue`：
  - 调用 `/monitor/cache` 获取 Redis 基本信息、内存信息、命令统计、键空间等。
  - 使用 `echarts` 绘制内存仪表盘、命令调用次数图表等，并在组件卸载时正确释放图表实例和 resize 监听。
  - 数据按 v3 主题样式排版，字段缺失时兜底展示。
- 缓存列表 `cache/list.vue`：
  - 左侧加载缓存名称树/列表，右侧加载对应键名列表；支持查询键值、新增/修改缓存、删除/清理、清理全部。
  - 值查看区域按缓存类型展示（字符串/列表/集合/哈希等），对超长/JSON 内容做展示适配。
  - 所有删除/清理操作使用确认框；请求封装包含 loading 与错误提示。
- 服务监控 `server/index.vue`：
  - 调用 `/monitor/server` 获取 CPU、内存、JVM、服务器信息、磁盘文件系统等数据。
  - 以卡片 + 进度条/进度环形展示使用率，对数值做格式化与空值兜底。
- Druid 数据监控 `druid/index.vue`：
  - 复用 `iFrame` 组件，地址为 `${VITE_APP_BASE_API}/druid/login.html`，与后端 Druid 监控入口一致。

## 测试结果

- 已实测：
  - `npm run type-check`、`npm run lint`、`npm run build` 通过。
  - 浏览器 E2E（dist + mock 后端）：
    - `/monitor/cache` 正常渲染图表与指标区，无运行时错误。
    - `/monitor/cache-list`（动态路由 `monitor/cache/list`）正常渲染左右面板与操作按钮。
    - `/monitor/server` 正常渲染服务指标卡片与进度组件。
    - `/monitor/druid` 正常渲染 iframe 容器。
- 未验证：
  - 真实 Redis 数据下的键名树/键值读写、TTL 展示、新增/删除/清理操作。
  - 真实服务器指标数据与磁盘列表（含多磁盘场景）展示。
  - 真实 Druid 控制台登录页加载与后端代理配置。
  - 图表在窗口缩放/主题切换下的动态重绘效果。

## 遗留问题

- mock 环境下缓存列表使用固定样例数据，真实 Redis 下缓存名与键名的层级结构需联调确认。
- 缓存值编辑表单对所有 Redis 数据结构的边界情况（超大 hash/list）尚未做性能压测。
