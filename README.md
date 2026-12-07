# FAwoo

FAwoo 是一个面向 Android 的 Fur Affinity 非官方第三方客户端，仅供学习与个人使用。项目与 Fur Affinity 及其运营方无隶属、合作或授权关系。

## 当前能力

- Material 3 Expressive 卡片式界面与 Expressive Motion。左上角菜单按钮打开覆盖页面的导航抽屉。
- 简体中文与英文 UI，支持系统语言和应用内切换。
- 默认使用深色经典配色，背景为 #141414，强调色为 #FFA428。支持浅色、跟随系统和动态取色。启用动态取色后可选择调色板风格。
- 首页使用双列等宽瀑布流纯图卡片。支持浏览与搜索、关注动态、通知、私信入口、个人资料、画廊、草稿、收藏、日志、作品详情和评论。
- 浏览、搜索和关注共用顶部配置，支持评级多选、类型、元数据和标签屏蔽。评级可见范围由 Fur Affinity 账号设置决定，缺少标签的作品默认保留。
- 作者页保留头像和操作栏，画廊、随笔作品和收藏使用双列瀑布流，可切换作品标题。
- Fur Affinity 官方网页登录与账户管理。退出登录后清理应用内的 WebView 会话。
- 加密保存会话 Cookie，OkHttp、WebView 与 Coil 共用会话。
- 单件作品下载到 `Downloads/FAwoo`，支持分享官方作品链接。
- 后台通知默认关闭，启用后由 WorkManager 约每小时轮询一次。
- 设置 → 关于 → 版本更新支持手动检查 [GitHub Releases](https://github.com/NickWoluff/FAwoo/releases)，也可关闭默认启用的启动时检查。

## 构建

环境要求：

- JDK 21
- Android SDK Platform 37.2
- Android Studio 2026.2.2 或兼容环境

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

Debug APK 输出位置：

```text
app/build/outputs/apk/debug/FAwoo-v1.0.0-debug.apk
```

使用 `.\gradlew.bat assembleRelease` 构建 Release。该构建使用 R8 优化代码和资源，APK 输出到 `app/build/outputs/apk/release/FAwoo-v1.0.0-release.apk`。本地默认输出未签名 APK，发布时使用项目的发布密钥签名。

设备测试：

```powershell
.\tools\configure-emulator-proxy.ps1
.\gradlew.bat connectedDebugAndroidTest
```

`configure-emulator-proxy.ps1` 会读取 Windows 当前 WinINET 代理，在本机
在回环地址启动一个仅转发到该代理的 TCP 中继，并把模拟器代理设置为
`10.0.2.2:<relay-port>`。应用内 OkHttp 会读取
`Settings.Global.HTTP_PROXY`，WebView 则直接使用 Android 全局代理。
清除模拟器代理：

```powershell
.\tools\configure-emulator-proxy.ps1 -Clear
```

## 技术栈

- Kotlin、Jetpack Compose、Material 3 Expressive
- Hilt、Navigation Compose、Lifecycle、DataStore
- Room、WorkManager
- OkHttp、Jsoup、Coil

## 数据与隐私

- Fur Affinity 请求直连站点及其媒体域名。版本检查单独访问 GitHub 的公开接口。
- 密码只输入 Fur Affinity 官方网页，FAwoo 不可读取。
- 会话 Cookie 使用 Android Keystore 的 AES-GCM 密钥加密。
- 页面请求限制为每主机至少间隔 1 秒，不支持批量抓取或整画廊下载。
- 应用不包含统计、广告或行为追踪 SDK。

## 已知限制

- Fur Affinity 没有公开 API，页面结构变化可能导致部分功能暂时失效。
- Cloudflare 需要用户在内置浏览器中手动完成验证，应用不会绕过验证码。
- 投稿上传、资料编辑、Commission 管理、论坛发帖和复杂私信撰写不在首版范围内，可从界面跳转官方网页。
- 后台通知受 Android Doze、厂商省电策略和 Cloudflare 验证状态影响，不保证实时送达。

## 免责声明

FAwoo 是非官方第三方客户端，仅供学习与个人使用。所有作品及用户内容的版权归原作者所有。请在遵守 Fur Affinity 规则和当地法律的前提下使用本应用，不得用于批量抓取、冒充官方或侵犯创作者权益。
