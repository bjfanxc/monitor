# 17 认证页面 - 注册与锁屏（Register / Lock）

## 范围

迁移注册页与锁屏页，并补齐路由、路由守卫、锁屏状态 store、用户菜单入口与类型声明适配。

## 修改文件清单

- `frontend-v3/src/views/register.vue`（新增）
- `frontend-v3/src/views/lock.vue`（新增）
- `frontend-v3/src/stores/lock.ts`（新增）
- `frontend-v3/src/router/routes.ts`（修改）：新增 `/register`、`/lock` 常量路由
- `frontend-v3/src/permission.ts`（修改）：锁屏期间访问业务路由重定向 `/lock`；未锁屏访问 `/lock` 重定向 `/`
- `frontend-v3/src/layout/components/AppUserMenu.vue`（修改）：新增“锁定屏幕”入口（调用 `lockScreen(currentRoute.fullPath)` 后进入 `/lock`）
- `frontend-v3/src/env.d.ts`（修改）：补充全局 `*.vue` 模块声明
- 复用既有 `src/api/auth.ts` 中的 `register`、`unlockScreen` 接口（未新增后端接口）

## 核心实现说明

- 注册页 `register.vue`：
  - 深色/浅色主题视觉沿用登录页设计 token；表单包含账号、密码、确认密码、验证码（根据 `/captchaImage` 返回的 `captchaEnabled` 动态显示），带必填、长度、两次密码一致性校验。
  - 提交调用 `register`；成功后 `ElMessageBox.alert`（已补充 `confirmButtonText: '确定'`）提示注册成功并跳转 `/login`；失败时刷新验证码。
  - 页面提供返回登录入口。
- 锁屏页 `lock.vue`：
  - 输入密码后调用 `unlockScreen(password)`；空密码提示“请输入密码”，失败展示后端错误信息并清空/聚焦输入框。
  - 解锁成功后调用 `lockStore.unlockScreen()` 清除锁屏状态，并通过 `router.replace(lockPath || '/index')` 回到锁屏前页面。
  - 支持“返回登录”退出登录；背景粒子动画在组件卸载时取消 animationFrame 并移除 resize 监听，避免资源泄漏。
- 锁屏状态 `stores/lock.ts`：
  - 使用本地缓存持久化 `screen-lock` 与 `screen-lock-path`，刷新页面后仍保持锁屏状态；`lockScreen` 记录当前路径，`unlockScreen` 重置状态与路径。
- 路由守卫 `permission.ts`：
  - 已登录且处于锁屏状态访问非 `/lock` 页面时重定向 `/lock`；未锁屏访问 `/lock` 重定向 `/`。

## 测试结果

- 已实测：
  - `npm run type-check`、`npm run lint`、`npm run build` 通过。
  - 浏览器 E2E（dist + mock 后端）：
    - 未登录访问 `/register` 正常渲染；空表单提交触发多条校验提示；填写账号/密码/确认密码后提交成功弹出“注册成功”提示，点击“确定”后跳转 `/login`；无运行时错误。
    - 已登录访问 `/monitor/job`，通过用户菜单点击“锁定屏幕”进入 `/lock`，同时 localStorage 正确记录 `screen-lock=true` 与来源路径 `/monitor/job`。
    - 锁屏页空密码点击解锁提示“请输入密码”；输入密码解锁后清除锁屏状态并返回 `/monitor/job`；无运行时错误。
    - 未登录访问 `/register`、`/login` 的正常渲染已纳入 smoke E2E。
- 未验证：
  - 真实后端 `/register`、`/unlockscreen`、`/captchaImage` 联调（含验证码开关启用时的图形验证码刷新、错误密码提示）。
  - 注册成功后的后端账号实际入库与自动登录策略。
  - 锁屏页在不同分辨率/主题下的粒子动画性能与视觉细节。

## 遗留问题

- 注册页背景视觉使用与登录页统一的 v3 主题实现，未逐像素复刻 Vue2 原背景图，属于有意的设计适配。
- 锁屏状态下若其他标签页解除登录/令牌失效，需在真实多标签页场景回归一次重定向与退出登录行为。
