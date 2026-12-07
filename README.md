# 🐾 FAwoo

![Android](https://img.shields.io/badge/Android-12%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Material 3 Expressive](https://img.shields.io/badge/Material-3%20Expressive-6750A4?style=flat-square)
![Latest Release](https://img.shields.io/github/v/release/NickWoluff/FAwoo?style=flat-square&color=brightgreen)

FAwoo 是一款非官方 Fur Affinity Android 客户端，采用 Kotlin、Jetpack Compose 与 Material 3 Expressive 构建。它提供适合手机浏览的作品瀑布流、用户资料、关注列表和官方网页登录。

FAwoo 与 Fur Affinity 及其运营方没有隶属、合作或授权关系。

## ✨ 核心功能

- **作品浏览**：首页、搜索、关注动态、收藏与用户画廊使用双列瀑布流，支持下拉刷新和分页。
- **统一筛选**：浏览、搜索和关注共用评级、类型、类别、物种、性别及标签屏蔽设置，偏好保存在本机。
- **作品详情**：查看作品原图、作者、评级、描述、标签、评论和相关作品。支持收藏、评论、下载单件作品及分享。
- **用户资料**：查看简介、浏览和投稿等统计、个人资料、近期关注者与最近关注，或浏览画廊、草稿、收藏和日志。
- **账户交互**：通过 Fur Affinity 官方登录页登录，支持关注或取消关注、私信入口和账户管理网页。
- **Material 3 Expressive**：提供深色、浅色和跟随系统主题。默认采用经典配色，页面背景为 #141414，品牌强调色为 #FFA428。动态取色默认关闭。
- **本机缓存**：加密保存会话 Cookie，缓存已浏览的页面和用户头像。支持清理缓存、启动时检查 GitHub Releases 和可选的后台通知。
- **中英文界面**：应用界面提供简体中文与英文，作品和用户提交的内容保持原文。

## 👆 使用说明

1. 安装并打开 FAwoo，在左上角菜单中选择浏览、搜索、关注或其他功能。
2. 点按右上角配置按钮调整筛选及屏蔽标签。各列表使用同一组筛选设置。
3. 点按作品卡片查看详情，点按作者进入用户资料。
4. 需要账户功能时，通过应用中的官方网页登录入口登录 Fur Affinity。

如果 Fur Affinity 要求 Cloudflare 验证，FAwoo 会在内置网页中打开验证页。验证通过后，应用会同步网站会话并返回原页面重试。

## 📥 下载与安装

前往 [GitHub Releases](https://github.com/NickWoluff/FAwoo/releases) 获取正式版 APK。APK 使用项目发布证书签名。Android 可能会要求确认安装来自浏览器或文件管理器的应用。

当前版本为 **1.0.0**，最低支持 Android 12。

## 🛠️ 项目结构与构建

- app/src/main/java/com/nickwoluff/fawoo/ui/：Compose 页面、Material 3 Expressive 组件和导航。
- app/src/main/java/com/nickwoluff/fawoo/data/：Fur Affinity 网络访问、页面解析、缓存和数据模型。
- app/src/test/：页面解析、筛选和数据层单元测试。
- app/src/androidTest/：Compose 界面与设备端测试。
- tools/configure-emulator-proxy.ps1：将 Windows 当前 WinINET 代理转发给 Android 模拟器。
- tools/install-signed-release.ps1：构建、签名并可选地安装 Release APK。

需要 JDK 21、Android SDK Platform 37.2 和仓库自带的 Gradle Wrapper。

PowerShell 构建命令：

    .\gradlew.bat :app:testDebugUnitTest
    .\gradlew.bat :app:lintDebug
    .\gradlew.bat :app:assembleDebug

Debug APK 输出在 app/build/outputs/apk/debug/FAwoo-v1.0.0-debug.apk。Release APK 输出在 app/build/outputs/apk/release/FAwoo-v1.0.0-release.apk。Release 已启用 R8 优化。

连接 Android 模拟器与主机代理，然后运行仪器测试：

    .\tools/configure-emulator-proxy.ps1
    $env:ANDROID_SERIAL = "emulator-5554"
    .\gradlew.bat :app:connectedDebugAndroidTest

清除模拟器代理：

    .\tools/configure-emulator-proxy.ps1 -Clear

签名工具首次运行时会打开掩码口令窗口。口令用 Windows 当前用户 DPAPI 加密，保存在仓库之外的本机目录。缓存只适用于保存它的 Windows 用户账户。签名文件和密码不会加入 Git。

    .\tools/install-signed-release.ps1 -DeviceSerial "设备序列号"

## 🔐 隐私与安全

- 登录密码只提交给 Fur Affinity 官方网页，FAwoo 不读取或持久化密码。
- 会话 Cookie 使用 Android Keystore 的 AES-GCM 密钥加密。本机网络客户端、WebView 和图片加载共用站点会话。
- 页面请求至少间隔一秒。标签屏蔽在本地处理，不会上传自定义屏蔽词。
- Release 检查只请求项目公开 GitHub Releases 接口。
- FAwoo 不包含广告或行为追踪功能。

## ⚠️ 已知限制

Fur Affinity 没有公开 API，应用通过读取官网页面提供数据。网站结构变化、网络限制或 Cloudflare 验证可能暂时影响某项功能。此时应用提供重试或在官网打开的入口。

投稿上传、资料编辑、Commission 管理及复杂私信编辑暂由官网页面处理。后台通知默认关闭，开启后由 WorkManager 约每小时检查，实际执行时间仍受 Android 后台调度和设备省电策略影响。

## 📜 免责声明

FAwoo 是非官方项目，仅供学习与个人使用。Fur Affinity、作品和用户内容的相关权利归各自权利人所有。请遵守 Fur Affinity 的规则与当地法律。请勿将应用用于批量抓取内容或侵犯创作者权益。

依赖及其许可证见 [第三方组件说明](THIRD_PARTY_NOTICES.md)。

© 2026 Nick Woluff
