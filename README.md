# 每日畅听（DailyVipAndroid）

面向**酷狗音乐概念版每日会员活动**的独立原生 Android 工具：登录自己的酷狗账号后，应用会在启动时检查会员状态，按需领取每日畅听 VIP，并尝试升级概念版 VIP。

> 非酷狗官方应用，与酷狗、腾讯均无关联。核心接口由第三方逆向实现移植而来，可能随官方接口变化而失效；仅应使用自己的账号。

## 适用范围

本项目主要面向**酷狗音乐概念版**的每日会员活动，领取每日畅听 VIP，并尝试升级概念版 VIP。它不处理酷狗音乐主站的豪华 VIP、超级 VIP 或其他会员权益。

## 运行规则

每天首次使用和后续打开都会自动执行，正常流程不需要手动点击领取：

1. 每天首次使用（或应用跨天后从后台返回）时，直接领取每日畅听 VIP 并尝试升级概念 VIP，不被旧的 VIP 查询结果跳过。
2. 只有领取成功或返回 `131001`（今日已领取）时才记录当天已申请；网络异常、风控等失败仍可重试。
3. 当天后续打开时先查询会员权益：没有畅听或概念 VIP 时领取并尝试升级；已有畅听但没有概念时只尝试升级；已有概念时不再领取或升级。
4. 最终只按实际权益判定成功：有效的概念 `svip`、畅听 `tvip` 或 `wvip` 都算成功；升级失败不推翻已确认的畅听权益。
5. `131001` 不算领取失败；仍按权益查询结果判定最终是否成功。

界面行为：

- 首次启动或会话失效：显示登录页，支持短信验证码登录与 QQ 官方授权页登录；多账号手机号会弹出原生的账号选择框。
- QQ 授权页：修复了腾讯页面在部分 WebView 中不绘制登录按钮的问题，显示蓝色“登录”按钮；同时修复了 Android 输入法提交字符后光标跳回开头、导致文字倒序插入的问题。
- 处理中：居中进度圈和当前阶段（检查权益 / 领取畅听 / 尝试升级 / 确认权益），不显示账号/VIP 信息卡。
- 成功：居中的绿色大勾、结果说明和信息卡；信息卡顶部只保留日期，下面显示账号昵称、畅听 VIP 到期时间、概念 VIP 到期时间；底部依次为“强制刷新”和“退出程序”。
- 失败：居中的红色大叉、简短原因、同样的日期/账号/VIP 信息卡和“重新尝试”按钮。
- 成功页的“强制刷新”按钮位于“退出程序”上方：忽略当日申请记录和 VIP 查询结果，直接重新领取并尝试升级；等待页和失败页没有该按钮。
- 成功与失败页面的“退出程序”按钮位于底部信息卡下方；处理中页面底部也有“退出程序”。取消进行中的请求、清理 QQ WebView Cookie、移除最近任务并结束进程。它不会退出登录或删除已保存会话。
- 处理中、成功、失败页面的“退出登录”入口固定在右上角；登录页与 QQ 授权页没有退出登录。

信息卡顶部日期是**本次确认或申请完成时的北京时间日期**，不代表酷狗最初发放权益的时间。领取日期固定按北京时间计算。

## 技术结构

- Kotlin + Jetpack Compose，`minSdk 26` / `targetSdk 35`。
- 无 Node、无本地 HTTP 服务、无第三方后端；协议请求直接发往酷狗。仅 QQ 登录使用腾讯官方页面的 WebView。
- `protocol/`：AES/RSA/MD5/签名、设备登记、短信登录、QQ 换会话、会员查询、领取和升级。
- `data/SessionStore`：会话使用 Android Keystore 的 AES-256-GCM 加密后存入私有 SharedPreferences。设备标识不含账号密码。`DailyAttemptStore` 按账号记录最近一次领取被接受的北京日期。
- `MainViewModel`：单一权益状态机和登录流程编排；每日首次使用直接申请并尝试升级，只有领取被接受才记录日期；当天后续打开再按权益状态判断，跨天回到前台会重新触发。
- 明文 HTTP 仅为酷狗验证码发送域名 `login.user.kugou.com` 单独开放；其他域名保持仅 HTTPS。

## 构建

环境：JDK 17 或更高、Android SDK Platform 35、Build-Tools 35.0.0。

在项目根目录执行：

```text
# macOS / Linux
sh gradlew :app:assembleDebug

# Windows
gradlew.bat :app:assembleDebug
```

APK 输出位置：

```text
app/build/outputs/apk/debug/app-debug.apk
```

安装到已开启 USB 调试的设备：

```bat
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

这是 debug 签名 APK；正式发布需自行生成并保管 release keystore。

## 验证

已实际执行：

```text
# macOS / Linux
sh gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

# Windows
gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

- 30 项 JVM 测试默认运行；设置 `RUN_NETWORK_PROBE=1` 后，31 项测试（含无账号联机探测）全部通过。联机探测确认设备登记接口返回 24 位 `dfid`，QQ 授权页可正常取得。测试覆盖 AES/MD5/签名/raw RSA 与参考实现对照、VIP 状态解析及四种分支、QQ 回调解析、账号/VIP 信息卡内容、每日首次申请和强制刷新门控。
- Android Lint 0 errors（仅保留 3 个启动图标资源类提示），APK 已通过 `zipalign`、`aapt2` 与 `apksigner` 校验。
- 已在 Android 11 真机（系统 WebView 83）验证 QQ 登录页显示与输入光标修复、成功/失败页排版、“退出程序”结束进程并移除任务。
- 1.1.1 的零点后每日首次申请和成功页“强制刷新”已通过真机验证。
- 短信登录、多账号选择、会话恢复等分支未逐项系统验证；腾讯后续安全验证与授权回调仍取决于实际页面。

## 参考项目

- 桌面项目：[MoeKoeMusic](https://github.com/MoeKoeMusic/MoeKoeMusic)，相关领取逻辑位于其 `src/views/Library.vue` 与 `src/components/player/Helpers.js`。
- 协议参考：[KuGouMusicApi](https://github.com/MakcRe/KuGouMusicApi)，基于提交 `43136d7efbdecf46db9f15669237f082a70e2e6d`，项目声明 MIT License。
- 本项目只移植了完成本流程需要的协议调用，没有引入原项目的 Node 服务。

## 更新记录

- **1.1.1**：修复零点后每日首次使用被旧 VIP 查询结果跳过的问题；按账号记录当天已接受领取，失败可重试，支持跨天回前台自动检查和成功页“强制刷新”按钮。
- **1.1.0**：成功/失败页加入日期、账号昵称和两档 VIP 到期信息；主页面底部加入“退出程序”，清理当前任务并结束进程，但保留登录状态。
- **1.0.2**：修复 QQ 授权页账号/密码输入框在 Android 输入法提交一个字符后光标跳回开头、文字倒序插入的问题；保留正常回车提交行为。
- **1.0.1**：修复 QQ 授权页在 Android 11 / 旧版 WebView 上不显示登录按钮、页面黑块的问题。
- **1.0.0**：首个可用版本。
