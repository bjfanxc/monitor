# 09 系统管理 - 个人中心（profile）迁移报告

- 状态：已完成（待确认）
- 迁移日期：2026-12-16
- 原 Vue2 页面：`monitor-ui/src/views/system/user/profile/`
  - `index.vue`、`userInfo.vue`、`resetPwd.vue`、`userAvatar.vue`
- 新 Vue3 页面：`frontend-v3/src/views/system/user/profile/`
  - `index.vue`、`userInfo.vue`、`resetPwd.vue`、`userAvatar.vue`
- 路由：`/user/profile`（`constantRoutes` 中 `/user` 下隐藏子路由 `profile`）

## 一、修改文件清单

| 文件 | 类型 | 说明 |
| --- | --- | --- |
| `frontend-v3/src/views/system/user/profile/index.vue` | 新增 | 个人中心页面：左侧个人信息卡片 + 头像，右侧基本资料/修改密码页签 |
| `frontend-v3/src/views/system/user/profile/userInfo.vue` | 新增 | 基本资料表单、校验、提交更新与关闭页签 |
| `frontend-v3/src/views/system/user/profile/resetPwd.vue` | 新增 | 修改密码表单、校验、提交与关闭页签 |
| `frontend-v3/src/views/system/user/profile/userAvatar.vue` | 新增 | 头像展示、头像裁剪弹窗、实时预览、旋转缩放、选择图片与上传 |
| `frontend-v3/src/router/routes.ts` | 修改 | `constantRoutes` 新增隐藏路由 `/user` → `profile`（name `Profile`，meta 标题“个人中心”） |
| `frontend-v3/src/layout/components/AppUserMenu.vue` | 修改 | 顶栏用户下拉菜单新增首项“个人中心”，跳转 `/user/profile`（已在该页面时不重复跳转） |
| `frontend-v3/src/api/system/user.ts` | 修改 | 新增 `UserAvatarResponse`，`uploadAvatar` 返回 `Promise<UserAvatarResponse>` |
| `frontend-v3/src/types/vue-cropper.d.ts` | 新增 | `vue-cropper` 模块类型声明 |
| `frontend-v3/src/env.d.ts` | 修改 | 增加 `declare module '*.vue'`，解决 `vue-cropper` 包内 typings 引用 `.vue` 文件的 TS7016 |
| `frontend-v3/package.json`、`frontend-v3/package-lock.json` | 修改 | 新增依赖 `vue-cropper@1.1.4`（未升级任何已有依赖） |
| `docs/refactor/modules/09-system-profile.md` | 新增 | 本迁移报告 |

未修改 Vue2 工程、后端代码与项目整体架构，未删除或覆盖已有业务代码。

## 二、核心实现说明

### 1. 页面结构与数据加载（`index.vue`）
- 左右两栏布局：左侧“个人信息”卡片包含头像、用户名称、手机号码、用户邮箱、所属部门（`dept.deptName / postGroup`）、所属角色（`roleGroup`）、创建日期；右侧“基本资料”卡片包含 `基本资料`（`userinfo`）与 `修改密码`（`resetPwd`）两个页签。
- 进入页面调用 `getUserProfile()`（`GET /system/user/profile`），写入 `user`、`roleGroup`、`postGroup`。
- 页签默认选中 `userinfo`；`resolveActiveTab()` 同时兼容 `route.query.activeTab` 与 `route.params.activeTab`（与 Vue2 `$route.params.activeTab` 行为对齐）。
- 复用 `AppPageHeader`、`AppCard` 等 v3 已有公共组件；左栏展示字段为空时显示 `-`（仅展示兜底，不改业务数据）。

### 2. 基本资料（`userInfo.vue`）
- `watch(user, { immediate: true })` 同步表单字段 `nickName / phonenumber / email / sex`。
- 校验规则与 Vue2 一致：
  - 用户昵称必填；
  - 邮箱必填、邮箱格式校验；
  - 手机号码必填、正则 `/^1[3|4|5|6|7|8|9][0-9]\d{8}$/`。
- 提交调用 `updateUserProfile({ ...form })`（`PUT /system/user/profile`），成功后 `modal.msgSuccess('修改成功')`，并向父组件 `emit('updated', ...)` 同步左侧信息（手机号、邮箱等）。
- “关闭”调用 `tab.closePage()`，与 Vue2 关闭当前页签行为一致。

### 3. 修改密码（`resetPwd.vue`）
- 字段：`oldPassword`、`newPassword`、`confirmPassword`；确认密码 placeholder 为 `请确认新密码`。
- 校验规则与 Vue2 对齐：
  - 旧密码必填；
  - 新密码必填、长度 6~20、非法字符校验；
  - 确认密码必填且与新密码一致（`两次输入的密码不一致`）。
- 提交调用 `updatePwd({ oldPassword, newPassword })`（`PUT /system/user/profile/updatePwd`），成功后 `modal.msgSuccess('修改成功')` 并重置表单。
- “关闭”调用 `tab.closePage()`。

### 4. 头像与裁剪弹窗（`userAvatar.vue`）
- 头像区域展示 `userStore.avatar`，点击打开 `el-dialog`（标题“修改头像”，宽 `800px`，`append-to-body`）。
- 打开动画结束（`@opened`）显示 `vue-cropper` 并监听 `window resize`（100ms 防抖调用 `refresh()`）；关闭时重置 `options.img = userStore.avatar`、隐藏 cropper、移除 resize 监听并清理定时器；组件卸载时同样清理监听与定时器。
- `vue-cropper` 参数与 Vue2 对齐：`:img="options.img"`、`:info="true"`、`:auto-crop="true"`、`:auto-crop-width="200"`、`:auto-crop-height="200"`、`:fixed-box="true"`、`:output-type="'png'"`、`@real-time="realTime"`。
- 右侧 `.avatar-upload-preview` 使用 `realTime` 返回的 `url` 与 `img` 样式实时预览 200×200 圆形区域。
- 操作区：选择（`el-upload` `before-upload` 拦截）、放大/缩小（`changeScale(1/-1)`）、向左/向右旋转（`rotateLeft/rotateRight`）、提交（`提 交`）。
- `beforeUpload`：非 `image/*` 文件提示 `文件格式错误，请上传图片类型,如：JPG，PNG后缀的文件。` 并返回 `false`；图片通过 `FileReader.readAsDataURL` 设置为 `options.img` 并记录 `filename`，返回 `false` 阻止 `el-upload` 默认上传。
- `uploadImg`：`getCropBlob` 得到 PNG Blob → `FormData` 追加 `avatarfile`（文件名取 `options.filename`）→ `uploadAvatar(formData)`；成功后关闭弹窗、`options.img` 与 `userStore.avatar` 更新为 `VITE_APP_BASE_API + response.imgUrl`、提示 `修改成功`，并恢复提交按钮 loading 状态。
- 引入 `vue-cropper/dist/index.css`（组件样式必需，原因见第四节）。

### 5. 路由与入口
- `routes.ts` 在 `constantRoutes` 增加：
  - `/user`：`Layout`，`hidden: true`，`redirect: 'noredirect'`；
  - 子路由 `profile`：`name: 'Profile'`，`meta: { title: '个人中心', icon: 'user' }`。
- `AppUserMenu.vue` 用户下拉新增“个人中心”项（`UserRound` 图标），点击后 `router.push('/user/profile')`，若当前已在 `/user/profile` 则不重复跳转。

## 三、与 Vue2 实现对齐表

| 功能点 | Vue2 原行为 | v3 新实现 | 对齐情况 |
| --- | --- | --- | --- |
| 路由 | `/user/profile` 隐藏路由，name `Profile` | 同样挂在 `constantRoutes /user/profile` | 一致 |
| 左侧信息 | 用户名/手机号/用户邮箱/所属部门/所属角色/创建日期 | 字段与接口一致 | 一致 |
| 基本资料校验 | 昵称、手机号、邮箱规则 | 规则与提示文案一致 | 一致 |
| 基本资料提交 | `PUT /system/user/profile`，成功提示“修改成功”，更新父级手机号/邮箱 | 同上，并同步更多字段（昵称/性别）到父级数据 | 一致（展示字段一致） |
| 修改密码 | 旧密码/新密码（6-20、非法字符）/确认密码一致性 | 规则、文案、placeholder“请确认新密码”一致 | 一致 |
| 关闭按钮 | `closePage()` 关闭当前页签 | 复用 `utils/tab.ts` 的 `closePage()` | 一致 |
| 头像弹窗 | 标题“修改头像”、宽 800、append-to-body、opened 后初始化 | 同上 | 一致 |
| 裁剪参数 | `autoCrop 200×200 / fixedBox / outputType png / info` | 同上 | 一致 |
| 缩放/旋转 | `changeScale(1/-1)`、`rotateLeft/rotateRight` | 同上 | 一致 |
| 图片格式校验 | 非图片提示指定文案 | 同文案，且不触发上传请求 | 一致 |
| 选择图片 | FileReader dataURL 替换 `options.img/filename` | 同上 | 一致 |
| 提交头像 | `getCropBlob` → FormData `avatarfile` → `uploadAvatar` → 关闭弹窗、更新 `SET_AVATAR`、提示“修改成功” | 同上，更新 `userStore.avatar` | 一致 |
| 关闭弹窗 | 重置 `options.img` 为已保存头像、移除 resize 监听 | 同上，并清理防抖定时器 | 一致并增强清理 |
| resize 刷新 | 100ms 防抖后 `cropper.refresh()` | 同上 | 一致 |

## 四、适配差异与实现修复

1. **新增依赖**：按确认方案安装 Vue3 版 `vue-cropper@1.1.4`（仅新增，不升级既有依赖）。
2. **必须引入组件样式**：`userAvatar.vue` 中显式 `import 'vue-cropper/dist/index.css'`。E2E 定位到缺少样式时 `.vue-cropper` 容器高度为 0，导致初始 `scale=0`、裁剪预览与旋转预览异常；补齐样式后初始缩放与旋转预览正常。
3. **TypeScript 类型兼容**：`vue-cropper` 包内 `lib/index.ts` 引用 `../vue-cropper.vue` 触发 TS7016，已在 `src/env.d.ts` 增加 `declare module '*.vue'`，并新增 `src/types/vue-cropper.d.ts` 作为模块声明。
4. **移除 `accept="image/*"`**：E2E 发现 `accept` 会让浏览器直接过滤非图片文件，导致无法走到原 Vue2 的格式错误提示逻辑；已移除该属性，恢复“可选任意文件、由 `beforeUpload` 校验并提示”的原行为。
5. **上传请求头**：`uploadAvatar` 保留原接口中 `Content-Type: application/x-www-form-urlencoded` 配置；axios 浏览器端对 `FormData` 会自动交由浏览器生成 `multipart/form-data; boundary=...`（E2E 已捕获并断言实际请求头、字段名 `avatarfile` 与文件名）。
6. **图标与视觉**：原 `svg-icon` 替换为 v3 使用的 `lucide-vue-next` 图标；头像 hover 遮罩显示“更换头像”（原为 `+`），功能不变。
7. **loading 与异常兜底**：提交头像期间禁用重复提交并展示 loading；上传失败时 `console.warn` 并恢复按钮状态（原 Vue2 无失败分支处理）。
8. **`vue-cropper` 预览节流说明**：该库 `showPreview` 内部有 16ms 节流，极短间隔（<16ms）连续触发旋转可能出现一次预览未刷新；E2E 中在点击间加入 120ms 间隔后行为稳定，正常人工操作节奏无影响，未修改第三方库源码。

## 五、验证结果

### 5.1 静态检查（实测）
- `npm run type-check`：通过。
- `npm run lint`：通过，0 error；仅 1 条既有 `views/system/notice/DetailView.vue` 的 `vue/no-v-html` warning（非本模块文件）。
- `npm run build`：通过（构建产物生成成功；有 1 条 Rollup 关于 `stores/user.ts` 动态/静态混合导入的提示，不影响构建结果）。

### 5.2 浏览器 E2E（实测，临时 mock 后端 + Vite 5180 + 无头 Chrome CDP）
结果：**94 / 94 项检查全部通过**，覆盖：

- **A 页面与数据**：`/user/profile` 正常渲染，调用 `/getInfo`、`/getRouters`、`GET /system/user/profile`；左侧 6 项信息与接口数据一致；头像与顶栏头像加载正常。
- **B 基本资料**：空值/格式错误校验提示；保存请求 `PUT /system/user/profile` 的 body 字段正确；成功提示“修改成功”；左侧手机号/邮箱同步更新。
- **C 修改密码**：页签切换；旧密码/新密码/确认密码校验（长度、非法字符、两次不一致）；提交 `PUT /system/user/profile/updatePwd` 字段正确且携带 Bearer token；成功提示。
- **D 头像裁剪弹窗（D1~D24）**：弹窗打开与标题；预览生成；放大/缩小预览 transform 变化；向左旋转 `rotateZ(-90deg)`、向右旋转恢复 `rotateZ(0deg)`；选择非图片文件提示指定错误且无上传请求、预览不变；选择新图片后预览更新；提交时实际请求为 `multipart/form-data` 带 boundary，包含 `avatarfile` 字段、文件名 `new-avatar.png`、内容为有效 PNG、携带 Bearer token；成功提示“修改成功”、弹窗关闭、头像 `src` 更新为 `/dev-api/profile/avatar/new.png`、顶栏头像同步、新头像资源可加载。
- **E 重新打开与关闭清理**：重新打开弹窗重新加载当前已保存头像；派发 `resize` 后 100ms 防抖触发 `refresh()`；未提交的选择不会污染已保存头像；关闭弹窗重置 `options.img`；关闭后移除 resize 监听（再次派发 `resize` 不再触发刷新请求）。
- **F 菜单入口与页签**：SPA 跳转到 `/design-system` 后，用户菜单点击“个人中心”回到 `/user/profile`；基本资料“关闭”关闭当前页签并回到上一页签；直接访问 `?activeTab=resetPwd` 激活“修改密码”页签；修改密码“关闭”返回上一页签。
- **G 运行时健康**：无未知 mock 请求、无 HTTP >= 400 响应、无未捕获异常、无 `console.error`、无浏览器 `Log` error、无失败网络请求。

说明：
- E2E 中出现的 3 条 `[Vue warn]: Invalid event arguments ... blur` 来自测试脚本派发的 `new Event('blur')` 非 `FocusEvent`，不是页面实现问题。
- E1/E6 的重开重载同时通过预览 blob URL 重建校验；浏览器内存缓存可能使重复图片不产生新的网络请求，因此未将网络请求计数作为这两项的唯一判据。
- E2/E5 的 resize 监听行为通过网络请求计数验证。

### 5.3 未在当前环境验证的项目（未实测）
- 真实后端接口联调（目前仅通过 mock 校验请求协议、字段、响应处理）。
- 头像上传失败（网络错误/业务错误码）时的页面提示与交互表现（仅验证了代码异常兜底与状态恢复逻辑，未在浏览器触发失败分支）。
- 真实系统文件选择对话框（E2E 通过 CDP 向 input 注入文件模拟）与移动端/窄屏响应式布局。
- 生产环境部署后的接口前缀与静态资源路径表现（仅本地 dev server + mock 验证）。

## 六、遗留问题

1. 头像上传失败分支目前只做 `console.warn` 与 loading 恢复，未单独弹错误提示（依赖全局请求拦截行为）；如需与后端错误码联动提示，需后续确认交互规范。
2. 浏览器对同一头像 URL 存在内存缓存时，重新打开裁剪弹窗可能不会重新发起 GET 请求（组件已重新创建预览 blob）；如必须强制拉取可后续评估缓存参数，本轮未擅自改动原行为。
3. `vue-cropper@1.1.4` 内部 16ms 预览节流在极短时间内连续点击旋转时理论上可能跳过一次预览刷新，属第三方库行为；未修改第三方源码，人工操作节奏不受影响。
4. 移动端/窄屏下裁剪弹窗 350px 高度与两列布局未做专项浏览器实测。

## 七、清理记录

- 临时 E2E 脚本、mock 图片与临时目录已删除。
- 临时启动的 Vite（5180）、mock（18099）、无头 Chrome 调试端口（19223）均已结束，无残留监听。
