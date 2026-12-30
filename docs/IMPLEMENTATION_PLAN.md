# 每日畅听 Android 实现计划（1.1.0）

## 目标与范围

交付一个独立的原生 Android 应用，使用 Kotlin + Jetpack Compose：

- 首次启动或会话失效时显示登录页，支持短信登录和 QQ 授权登录。
- 有有效会话时启动即自动执行：
  1. 查询当前 VIP；
  2. 无畅听或概念 VIP：领取畅听 VIP，然后尝试升级概念 VIP；
  3. 有畅听但没有概念 VIP：只尝试升级；
  4. 已有概念 VIP：不再领取或升级。
- 最终成功只看权益查询结果：有效 `svip`（概念 VIP）或 `tvip`/`wvip`（畅听等级）为成功；升级失败不推翻已存在的畅听权益。
- 成功显示绿色大勾，失败显示红色大叉和简短原因并提供重新尝试。成功页和失败页共用信息卡，依次显示日期、账号昵称、畅听 VIP 到期时间和概念 VIP 到期时间；等待页不显示账号/VIP 信息卡。
- 主页面右上角固定提供“退出登录”，底部提供“退出程序”。“退出程序”会取消当前网络请求和任务、清理 QQ WebView Cookie、移除最近任务并结束进程，但不退出登录。
- 交付源码和调试签名 APK。不做播放器、定时领取、账号云同步或自有后端。

## 参考依据

- [MoeKoeMusic](https://github.com/MoeKoeMusic/MoeKoeMusic) 自动领取入口：`src/components/player/Helpers.js`。
- MoeKoeMusic 手动领取和状态查询：`src/views/Library.vue`。
- MoeKoeMusic 短信登录与会话结构：`src/views/Login.vue`、`src/stores/store.js`。
- 固定依赖 `kugoumusicapi@43136d7` 的 `module/youth_day_vip.js`、`module/youth_day_vip_upgrade.js`、`module/user_vip_detail.js`、`module/login_cellphone.js`、`module/login_qq.js`、`module/register_dev.js` 与 `util/` 下的签名/加密实现。
- 本项目不依赖 MoeKoeMusic 的 Node 服务；只移植完成本流程所需的协议。

## 架构

- `protocol/`：纯 Kotlin 协议层，含 MD5/AES/RSA、请求签名、设备登记、短信/QQ 登录、会员查询、领取、升级和错误码解释。可用 JVM 测试。
- `data/`：Android Keystore 加密的会话存储，普通设备标识存储。
- `ui/`：Compose 登录、QQ 授权 WebView、自动处理中、成功、失败界面、账号/VIP 信息卡及主题。
- `MainViewModel`：单个权益状态机和登录流程编排；每次启动重新检查，不缓存“今天已尝试”；退出程序时取消请求和后台任务。
- QQ 使用腾讯官方页面：先向酷狗代理身份对应的 QQ 授权入口取得腾讯登录页，在受限 WebView 中完成，再通过酷狗开放平台换会话。登录页注入样式与光标保护逻辑，以兼容旧版 WebView 的按钮绘制和输入法行为。

## 视觉与交互要求

- 极简主界面并支持系统深浅色，核心结果位于屏幕视觉中心；文字与颜色同时表达成功/失败。
- 处理中显示进度并更新阶段文案；不可重复触发同一自动流程。
- 登录表单保留已输入内容，显示验证码倒计时；多账号时使用原生选择弹窗。
- 所有正文、按钮和图标具备可读标签；按钮触控高度至少 48dp；小屏内容可纵向滚动；跟随系统深色模式时保持足够对比度。
- 成功/失败页信息卡顶部只显示北京时间日期；下方显示账号、畅听 VIP 和概念 VIP 信息；领取日期固定按北京时间计算。
- 主页面（处理中、成功、失败）的退出登录只放在顶栏右侧同一位置，底部提供退出程序；登录页和 QQ 登录页没有退出登录。

## TDD Route

- Mode: off（项目未要求测试先行）。
- Decision: skipped。
- 测试姿态：采用实现后回归测试，包含协议单元测试、JVM 网络只读探测、Gradle 构建、APK 签名/内容校验；真实登录和领取留给真机测试。

## 实施任务

1. 创建 Gradle/Android 工程、主题、资源、Manifest 与网络安全配置。
2. 实现并单测 `KugouCrypto`、签名和协议请求层；验证设备登记与 QQ 授权页可获取。
3. 实现加密会话存储与 ViewModel 状态机；测试“仅升级”“不重复执行”“重复领取但权益有效”等分支。
4. 实现 Compose 登录、账号选择、QQ WebView、处理中/成功/失败、账号/VIP 信息卡、固定退出登录和底部退出程序入口。
5. 构建 debug APK，运行单测、Lint、`aapt2` 和 `apksigner` 校验；整理源码与 APK 交付。

## 验证与停止条件

- 成功标准：Gradle 构建成功、单测通过、APK 可解析且签名有效、源码与 APK 路径可交付、README 说明构建与真机测试步骤。
- 未覆盖项必须如实记录：没有 Android 设备和测试账号时，短信、QQ 实际登录、会员领取升级、UI 截图和真机交互不能宣称已验证。
- 若酷狗或腾讯线上接口拒绝无账号探测，不伪称通过；保留已通过的密码学/签名向量与构建验证，并在验证记录中列出。
