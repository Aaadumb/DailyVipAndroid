# 验证记录

日期：2026-12-31（北京时间）。

## 构建环境

- JDK 21.0.7
- Gradle 8.13（通过 Gradle Wrapper 运行，已配置分发包 SHA-256）
- Android SDK Platform 35、Build-Tools 35.0.0

## 已执行

```text
gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

结果：`BUILD SUCCESSFUL`。

### 测试

- 普通测试运行：31 项，0 failures，0 errors，1 skipped；跳过项是需显式启用的无账号网络探测。
- 使用 `RUN_NETWORK_PROBE=1` 并强制重跑：31 项，0 failures，0 errors，0 skipped。
- 联机探测输出：`Network probe OK: dfid length=24, QQ url length=560`。
- 覆盖：MD5/AES/签名/raw RSA 与固定版本 `kugoumusicapi` 的对照向量；VIP 状态解析、过期/未来窗口、已有概念跳过、仅畅听升级、无会员领取升级；QQ 回调与域名白名单；7 项账号/VIP 信息卡测试；5 项每日门控测试（首次/跨天强制、当天后续状态判断、成功或今日已领取才记账、手动强制刷新）。

### Lint

- 0 errors。
- 3 warnings：自适应图标 v26 目录冗余提示（minSdk 26），以及 v26 图标未带 monochrome 的提示；v33 变体已提供 monochrome 图标。

### APK

- 路径：`app/build/outputs/apk/debug/app-debug.apk`
- 大小：10,455,020 字节
- 包名：`com.moekoe.dailyvip`
- 版本：1.1.1（versionCode 5）
- minSdk 26 / targetSdk 35 / compileSdk 35
- 标签：每日畅听
- 权限：INTERNET（另有 AndroidX 自动加入的仅本应用动态接收器权限）
- `zipalign -c 4`：通过
- `apksigner verify`：通过，APK Signature Scheme v2，证书为 `CN=Android Debug`
- SHA-256：`D1E54C3E6E03CD6318B5E49DE7DAEE20B5166DD0570B0A6C0BE14416493E068B`

### QQ 登录页修复（1.0.1 + 1.0.2）

复现环境：Android 11 真机，系统 WebView `Chrome/83.0.4103.106`。

- 复现 1：腾讯登录页 DOM 中存在可见的 `#go` “登录”按钮，但页面 `html/body` 的计算高度为 0，按钮没有被绘制。1.0.1 注入样式恢复页面高度和按钮绘制层级，并用原生白色容器消除页面外黑块，已在真机上看到蓝色“登录”按钮。
- 复现 2：在 Android 屏上键盘逐字符输入时，腾讯页面把账号/密码框的光标重置为 0。使用真实屏上键盘点按复现：账号框已有 `abc` 时点一次 `A`，值变为 `abca` 且 `selectionStart=0`；再点一次变为 `aabca`。仅用 adb 一次注入整串文字不会触发，因此第一轮修复没有覆盖这个路径。
- 修复 2：在 `beforeinput` 记录原光标和输入类型，在 `input` 后用 `setTimeout(0)` 等腾讯页面自己的 input 处理结束，再恢复预期光标位置；覆盖账号框 `#u` 和密码框 `#p`。不拦截回车，不改变腾讯页面原有的提交逻辑。
- 真机验证（1.0.2 调试构建，Android 11 / WebView 83）：账号框逐键点按后字符按序追加，`selectionStart/End` 随输入连续增加；密码框清空后逐键点按，值和光标连续变为 1、2、3，没有回到 0。修复后已移除 WebView 远程调试开关。
- 未验证：真实 QQ 账号密码提交、腾讯后续安全验证/授权确认、`openid/access_token` 回传和最终酷狗会话交换。

### 1.1.0 信息卡与退出程序

- 使用临时预览状态（验证后已从源码移除，未进入最终包）检查成功页和失败页：日期在信息卡顶部，账号、畅听 VIP、概念 VIP 三行完整显示；失败页同时有“重新尝试”和“退出程序”，无截断。
- 点击成功页“退出程序”：最近任务移除，应用进程退出（`adb shell pidof` 返回空），系统回到桌面；没有调用退出登录或清除会话。该验证使用了同一最终实现代码的预览构建。
- 账号名称来自登录响应中的酷狗昵称并用 Android Keystore 加密保存；旧会话没有昵称时显示 `UID <userid>`。
- 最终 APK 复测时重新安装：`versionCode=4`、`versionName=1.1.0`，启动正常并显示登录页，没有残留预览状态。

### 1.1.1 零点首次申请修复与强制刷新

- 问题：零点后酷狗客户端已按自然日显示会员失效，但 VIP 查询接口仍可能返回前一天的有效记录，原状态机会据此跳过领取；同时应用只在进程启动、登录或重试时运行，后台跨天再打开不会补做检查。
- 修复：新增按账号的 `DailyAttemptStore`，只记录领取被接受的北京日期。每天首次使用（或跨天回到前台）直接领取并尝试升级，不再被旧 VIP 状态跳过；领取成功或返回 `131001` 才写日期，网络异常和风控失败仍可重试。当天后续打开恢复原来的状态判断。成功页新增“强制刷新”按钮，位于“退出程序”上方，点击后忽略每日记录和查询结果，强制领取并尝试升级；等待页和失败页没有该按钮。
- 单元测试：新增 5 项 `DailyClaimPolicyTest`，覆盖首次/跨天强制申请、同日后续状态判断、领取接受条件，以及手动强制刷新；完整 31 项测试（包含联机探测）全部通过。
- 真机验证：1.1.1 测试 APK 已由维护者在 Android 真机验证通过，包括零点后的每日首次强制申请和成功页“强制刷新”；测试 APK 为 debug 签名，安装包版本 `1.1.1`、`versionCode=5`。

## 未验证

- 不同屏幕尺寸、字体缩放和浅色模式的系统化适配验证。
- 短信验证码发送、短信实际登录、多账号选择。
- QQ 真实账号登录、腾讯安全验证/授权确认流程、`openid/access_token` 回传。
- 真实账号下除零点首次申请和强制刷新外的其他边界场景（如活动结束、风控提示等）。
- Android Keystore 会话保存/恢复的专项验证。

上述项目需要安装到设备后使用本人账号验证。
