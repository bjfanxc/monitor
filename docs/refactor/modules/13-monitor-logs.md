# 13 监控模块 - 日志与在线（Job / Operlog / Logininfor / Online）

## 范围

迁移定时任务（含详情、调度日志）、操作日志（含详情）、登录日志、在线用户四个监控模块。

## 修改文件清单

- `frontend-v3/src/api/monitor/job.ts`（新增）
- `frontend-v3/src/api/monitor/jobLog.ts`（新增）
- `frontend-v3/src/api/monitor/operlog.ts`（新增）
- `frontend-v3/src/api/monitor/logininfor.ts`（新增）
- `frontend-v3/src/api/monitor/online.ts`（新增）
- `frontend-v3/src/views/monitor/job/index.vue`（新增）
- `frontend-v3/src/views/monitor/job/detail.vue`（新增）
- `frontend-v3/src/views/monitor/job/log.vue`（新增）
- `frontend-v3/src/views/monitor/operlog/index.vue`（新增）
- `frontend-v3/src/views/monitor/operlog/detail.vue`（新增）
- `frontend-v3/src/views/monitor/logininfor/index.vue`（新增）
- `frontend-v3/src/views/monitor/online/index.vue`（新增）
- 复用但未修改：`src/components/Pagination`、`src/components/RightToolbar`、`src/components/Crontab`、`src/components/DictTag`、`src/composables/useDict`、`src/utils/request`（`download`）、`src/utils/modal`

## 核心实现说明

- 定时任务 `job`：
  - 任务列表支持条件查询（任务名称、分组、状态）、分页、多选；新增/修改弹窗包含任务名称、调用目标、Cron 表达式、执行策略、状态开关等；`Crontab` 组件生成 Cron 表达式（“生成表达式”弹窗）。
  - 支持单次执行、状态切换、删除、导出、查看调度日志（路由跳转携带 `jobId`）。
  - `detail.vue` 展示任务详情，关键内容支持复制。
  - `log.vue` 按 `jobId` 加载调度日志，支持查询、删除、清空、导出、查看执行详情（JSON 展示/复制）。
- 操作日志 `operlog`：条件查询、分页、多选删除、清空、导出；行内“详细”打开 `detail.vue` 弹窗，展示请求参数/返回结果 JSON 并支持复制。
- 登录日志 `logininfor`：条件查询、分页、多选删除、清空、导出、解锁账户。
- 在线用户 `online`：条件查询（登录地址/用户名）、分页、强退（二次确认后调用强退接口并刷新）。
- 导出均使用 v3 `download` 封装，下载请求携带当前 token；清空/删除使用 `modal.confirm` 统一确认框。

## 测试结果

- 已实测：
  - `npm run type-check`、`npm run lint`、`npm run build` 通过。
  - 浏览器 E2E（dist + mock 后端）：
    - `/monitor/job`、`/monitor/job-log`、`/monitor/operlog`、`/monitor/logininfor`、`/monitor/online` 列表均正常渲染且有数据，无运行时错误。
    - 定时任务：点击任务名打开任务详情弹窗；点击“新增”打开任务表单弹窗；点击“生成表达式”打开 Cron 生成器弹窗，关闭均正常。
    - 操作日志：点击行内“详细”打开日志详情弹窗，关闭正常。
- 未验证：
  - 真实后端下的任务新增/修改保存、单次执行、状态切换、Cron 解析结果。
  - 导出 Excel 文件下载、清空/删除真实响应、调度日志按 jobId 的真实过滤与删除。
  - 登录日志解锁账户、在线用户强退的真实接口行为。
  - 非 mock 环境下操作日志详情中长 JSON 的换行/滚动效果。

## 遗留问题

- 调度日志页面与任务列表之间的 `jobId` 路由传参按 RuoYi 约定使用 query 参数，真实动态路由下需再回归一次跳转与刷新保留参数。
- 导出文件名与格式依赖后端返回，本轮未验证真实文件内容。
