# 15 监控模块 - GCP / 告警 / 应用 / 套餐（Gcp / Alert / AlertChannel / App / Plan）

## 范围

迁移 GCP 主体管理、GCP 批量开通任务、告警记录、告警群组渠道、应用监控（产品导入/分配群组）、套餐管理模块。

## 修改文件清单

- `frontend-v3/src/api/monitor/gcp.ts`（新增）
- `frontend-v3/src/api/monitor/alert.ts`（新增）
- `frontend-v3/src/api/monitor/alertChannel.ts`（新增）
- `frontend-v3/src/api/monitor/app.ts`（新增）
- `frontend-v3/src/api/monitor/plan.ts`（新增）
- `frontend-v3/src/views/monitor/gcp/subject/index.vue`（新增）
- `frontend-v3/src/views/monitor/gcp/task/index.vue`（新增）
- `frontend-v3/src/views/monitor/alert/index.vue`（新增）
- `frontend-v3/src/views/monitor/alertChannel/index.vue`（新增）
- `frontend-v3/src/views/monitor/app/index.vue`（新增）
- `frontend-v3/src/views/monitor/plan/index.vue`（新增）
- 复用但未修改：`RightToolbar`、`Pagination`、`DictTag`、`useDict`、`utils/request`（`download`）、`utils/modal`

## 核心实现说明

- GCP 主体 `gcp/subject`：
  - 列表查询/分页/多选/删除；新增与修改弹窗支持企业主体信息填写、从本地选择母体 SA JSON（读取文件内容并填入）、同步 GCP 结算单、检测策略配置、一键豁免等操作。
  - 状态/校验类信息使用标签展示，敏感/长 JSON 内容做遮罩或弹窗展示。
- GCP 任务 `gcp/task`：
  - 顶部“发起批量开通”打开批次发起弹窗（填写地域/数量/套餐等参数并校验后提交“立即发起”）；支持“断点续跑”“续跑/重试失败任务”。
  - 任务列表展示状态、进度、统计信息；行内/弹窗支持查看 JSON、复制 JSON、下载、导出 Manifest JSON、打包下载 ZIP、验收、删除等操作。
- 告警记录 `alert`：
  - 条件查询（时间范围、关键字等）、分页列表，展示告警级别/状态标签；页面提供查询与重置。
- 告警群组 `alertChannel`：
  - 列表查询/分页/新增/修改/删除；“重新读取”重新拉取配置。
  - 新增弹窗支持接入方式切换（含“自定义手动添加”等），选择自定义方式时展示 Token/令牌输入项；Telegram 等模式按对应字段校验。
- 应用监控 `app`：
  - 产品列表查询/分页/新增/修改/删除；分配群组弹窗；Excel 导入弹窗（上传文件、导入结果使用确认框展示）、提供模板下载。
- 套餐 `plan`：
  - 套餐列表查询/分页/新增/修改/删除，弹窗内完成表单校验与提交。
- 修复点：
  - `app/index.vue` 导入结果 `ElMessageBox.alert` 增加 `confirmButtonText: '确定'`，避免默认英文按钮。
  - 各弹窗 `ElMessageBox.confirm` 统一中文按钮文案与类型化 promise 处理。

## 测试结果

- 已实测：
  - `npm run type-check`、`npm run lint`、`npm run build` 通过。
  - 浏览器 E2E（dist + mock 后端）：
    - `/monitor/gcp/subject`、`/monitor/gcp/task`、`/monitor/alert`、`/monitor/alertChannel`、`/monitor/app`、`/monitor/plan` 均正常渲染并有 mock 数据，无运行时错误。
    - GCP 主体：点击“新增企业主体”打开弹窗，关闭正常。
    - GCP 任务：点击“发起批量开通”打开发起弹窗，关闭正常。
    - 告警群组：点击“新增”打开弹窗；切换“自定义手动添加”后显示 Token 字段。
    - 应用监控：点击“新增”打开产品弹窗；点击“导入”打开导入产品弹窗。
    - 套餐管理：点击“新增”打开套餐弹窗。
- 未验证：
  - 真实后端 GCP 接口、SA JSON 真实内容解析与保存、结算单同步、检测策略、一键豁免、主体删除。
  - GCP 异步批量开通任务的实际提交、轮询进度、断点续跑、重试失败、ZIP/Manifest 下载、验收。
  - 告警记录真实查询与告警级别/时间筛选、告警群组真实 Telegram/机器人绑定与“重新读取”。
  - 应用 Excel 文件上传解析、导入结果展示、模板下载、分配群组真实保存。
  - 套餐新增/修改表单真实提交与删除。

## 遗留问题

- GCP 相关接口字段较多，本轮类型按现有页面与后端接口约定声明，真实联调时需核对批量任务统计字段与状态枚举。
- 告警群组不同接入方式的表单字段与校验规则需结合真实 Telegram 配置再回归一次；应用导入模板格式依赖后端，未做真实文件导入验证。
