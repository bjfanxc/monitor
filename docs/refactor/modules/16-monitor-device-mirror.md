# 16 监控模块 - 设备管理与投屏监控（Device / Mirror）

## 范围

迁移设备管理页面与投屏监控页面（含投屏播放器与多窗口 tile），覆盖设备列表、统计、详情、设备操作以及投屏 WebSocket/WebCodecs 播放链路。

## 修改文件清单

- `frontend-v3/src/api/monitor/device.ts`（新增）
- `frontend-v3/src/api/monitor/mirror.ts`（新增）
- `frontend-v3/src/views/monitor/device/index.vue`（新增）
- `frontend-v3/src/views/monitor/mirror/index.vue`（新增）
- `frontend-v3/src/views/monitor/mirror/MirrorTile.vue`（新增）
- `frontend-v3/src/views/monitor/mirror/player.ts`（新增）

## 核心实现说明

- 设备管理 `device/index.vue`：
  - 根据设备列表计算顶部统计（设备总数/在线/离线/异常）；支持状态筛选、按型号搜索、手动刷新与定时自动刷新（可开关、切换间隔，组件卸载时清理定时器）。
  - 卡片展示实例名、vmIndex、serial、Android 版本、状态等；点击“详情”打开弹窗展示实例/ADB/连接/分辨率/启动状态等信息。
  - 设备操作按钮（启动、关闭、进程重启、截图、系统重启、安装、一键启动全部）均显式携带目标设备 `serial` 调用接口，遵循设备操作隔离要求；高危操作带确认与 loading/错误处理；安装流程使用选择 APK 的弹窗。
  - “投屏”跳转 `/monitor/mirror?serial=xxx`，并将目标设备 serial 传入投屏页。
- 投屏监控 `mirror/index.vue`：
  - 读取路由 query 中的 serial 定位目标设备；以多 tile 方式展示设备投屏，支持全部开始/停止、刷新、恢复已关闭窗口。
  - 关闭的 tile 记录到隐藏列表，可恢复；tile 与设备状态轮询/刷新结合。
- `MirrorTile.vue`：
  - 提供开始投屏、停止、刷新状态、重新连接、放大/还原、关闭窗口、键盘文字发送等交互；展示连接状态与错误状态。
  - 放大模式弹层内支持输入并发送文本到设备。
- `player.ts`：
  - `MirrorPlayer` 封装投屏连接：WebSocket 建连、自动重连、状态回调（connecting/open/reconnecting/closed）、错误回调、帧统计（`PlayerFrameInfo`）与资源释放。
  - 使用浏览器 WebCodecs（`VideoDecoder`）解码 H.264 视频帧并渲染；提供 `isWebCodecsSupported()` 能力检测；不支持的浏览器返回明确能力提示。

## 测试结果

- 已实测：
  - `npm run type-check`、`npm run lint`、`npm run build` 通过。
  - 浏览器 E2E（dist + mock 后端）：
    - `/monitor/device` 正常渲染统计卡片与设备卡片，mock 下在线设备统计正确；无运行时错误。
    - 点击“详情”打开设备详情弹窗，包含实例/ADB/状态等字段。
    - 点击“投屏”成功跳转到 `/monitor/mirror?serial=...`，投屏页渲染 tile 与操作区。
    - 投屏页在 mock 环境无 WS 后端时出现的 WebSocket 握手失败日志已识别为环境限制，页面未抛异常。
- 未验证：
  - 真实 MuMu 模拟器 / 设备环境下的设备列表、启动/关闭/进程重启/截图/系统重启/安装操作（依赖真实 adb 与 MuMu API）。
  - 真实投屏 WebSocket 服务下的建连、H.264 解码渲染、断线重连、放大、发送文本、状态刷新与资源释放。
  - 定时自动刷新长时间运行及多设备并发投屏性能。
  - 不支持 WebCodecs 的浏览器下的降级提示实际展示。

## 遗留问题

- 投屏播放链路高度依赖后端 WS 协议与 WebCodecs 支持，本轮仅验证页面渲染与跳转，真实视频流需在具备模拟器与投屏服务的环境联调。
- 设备操作接口的返回结构与错误码按现有约定适配，真实 MuMu 版本若接口字段变化需再回归。
