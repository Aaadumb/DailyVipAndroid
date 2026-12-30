# 验证记录

日期：2026-12-30（北京时间）。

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

- 普通测试运行：26 项，0 failures，0 errors，1 skipped；跳过项是需显式启用的无账号网络探测。
- 使用 `RUN_NETWORK_PROBE=1` 并强制重跑：26 项，0 failures，0 errors，0 skipped。
- 联机探测输出：`Network probe OK: dfid length=24, QQ url length=560`。
- 覆盖：MD5/AES/签名/raw RSA 与固定版本 `kugoumusicapi` 的对照向量；VIP 状态解析、过期/未来窗口、已有概念跳过、仅畅听升级、无会员领取升级；QQ 回调与域名白名单；7 项账号/VIP 信息卡测试（未确认、未开通、仅畅听、仅概念、两档都有、缺省到期时间、日期/账号保留）。

### Lint

- 0 errors。
- 3 warnings：自适应图标 v26 目录冗余提示（minSdk 26），以及 v26 图标未带 monochrome 的提示；v33 变体已提供 monochrome 图标。

### APK

- 路径：`app/build/outputs/apk/debug/app-debug.apk`
- 大小：10,436,856 字节
- 包名：`com.moekoe.dailyvip`
- 版本：1.1.0（versionCode 4）
- minSdk 26 / targetSdk 35 / compileSdk 35
- 标签：每日畅听
- 权限：INTERNET（另有 AndroidX 自动加入的仅本应用动态接收器权限）
- `zipalign -c 4`：通过
- `apksigner verify`：通过，APK Signature Scheme v2，证书为 `CN=Android Debug`
- SHA-256：`19CE8C4576A92C9C8100BEAC5A131F8DFDCD6228ED4AABAF0A49BE16199C209F`

### QQ 登录页修复（1.0.1 + 1.0.2）

复现设备：`CHL-AN00`，Android 11，系统 WebView `Chrome/83.0.4103.106`。

- 复现 1：腾讯登录页 DOM 中存在可见的 `#go` “登录”按钮，但页面 `html/body` 的计算高度为 0，按钮没有被绘制。1.0.1 注入样式恢复页面高度和按钮绘制层级，并用原生白色容器消除页面外黑块，已在真机上看到蓝色“登录”按钮。
- 复现 2：在 Android 屏上键盘逐字符输入时，腾讯页面把账号/密码框的光标重置为 0。使用真实屏上键盘点按复现：账号框已有 `abc` 时点一次 `A`，值变为 `abca` 且 `selectionStart=0`；再点一次变为 `aabca`。仅用 adb 一次注入整串文字不会触发，因此第一轮修复没有覆盖这个路径。
- 修复 2：在 `beforeinput` 记录原光标和输入类型，在 `input` 后用 `setTimeout(0)` 等腾讯页面自己的 input 处理结束，再恢复预期光标位置；覆盖账号框 `#u` 和密码框 `#p`。不拦截回车，不改变腾讯页面原有的提交逻辑。
- 真机验证（1.0.2 调试构建，Android 11 / WebView 83）：账号框逐键点按后字符按序追加，`selectionStart/End` 随输入连续增加；密码框清空后逐键点按，值和光标连续变为 1、2、3，没有回到 0。修复后已移除 WebView 远程调试开关。
- 未验证：真实 QQ 账号密码提交、腾讯后续安全验证/授权确认、`openid/access_token` 回传和最终酷狗会话交换。

### 1.1.0 信息卡与退出程序

- 临时加入本机预览状态（验证后已从源码移除，未进入最终包）检查成功页和失败页：日期在信息卡顶部，账号、畅听 VIP、概念 VIP 三行完整显示；失败页同时有“重新尝试”和“退出程序”，无截断。
- 点击成功页“退出程序”：最近任务移除，应用进程退出（`adb shell pidof` 返回空），系统回到桌面；没有调用退出登录或清除会话。该验证使用了同一最终实现代码的预览构建。
- 账号名称来自登录响应中的酷狗昵称并用 Android Keystore 加密保存；旧会话没有昵称时显示 `UID <userid>`。
- 最终 APK 复测时重新安装：`versionCode=4`、`versionName=1.1.0`，启动正常并显示登录页，没有残留预览状态。

## 未验证

- 真实登录后的完整操作流程与不同屏幕尺寸适配、浅色模式实际显示（成功/失败页使用临时预览状态检查过深色模式排版）。
- 短信验证码发送、短信实际登录、多账号选择。
- QQ 真实账号登录、腾讯安全验证/授权确认流程、`openid/access_token` 回传。
- 真实账号下的会员查询、领取、升级与重复领取场景。
- Android Keystore 会话保存/恢复与真实账号的自动领取流程。

上述项目需要安装到设备后使用本人账号验证。
