# 🐾 FAwoo

[![Latest Release](https://img.shields.io/github/v/release/NickWoluff/FAwoo?style=flat-square&color=brightgreen)](https://github.com/NickWoluff/FAwoo/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/NickWoluff/FAwoo/total?style=flat-square&label=Downloads&color=blue)](https://github.com/NickWoluff/FAwoo/releases)
![Android](https://img.shields.io/badge/Android-12%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Material 3 Expressive](https://img.shields.io/badge/Material-3%20Expressive-6750A4?style=flat-square)

FAwoo 是一款第三方 Fur Affinity Android 客户端，采用 Kotlin、Jetpack Compose 与 Material 3 Expressive 构建。它提供适合手机浏览的作品瀑布流、用户资料、关注列表和官方网页登录。

## ✨ 核心功能

- **作品浏览**：使用双列瀑布流展示作品，支持开关标题显示。
- **筛选屏蔽**：支持标签屏蔽功能，浏览、搜索和关注共用筛选及标签屏蔽设置。
- **作品详情**：查看作品原图、详情和相关作品。支持收藏、评论、下载作品及分享。
- **用户资料**：查看简介、浏览和投稿等统计、个人资料、新增粉丝与最近关注，或浏览画廊、草稿、收藏和日志。
- **账户交互**：通过 Fur Affinity 官方登录页登录，支持关注或取消关注、私信入口和账户管理网页。
- **现代界面**：遵循 Material 3 Expressive 设计规范，提供多种主题。默认采用经典配色，还原官网浏览体验。
- **本机缓存**：加密保存会话 Cookie，缓存已浏览的页面和用户头像。支持自动清理缓存和可选的后台通知。
- **语言支持**：应用界面提供简体中文与英文，作品和用户提交的内容保持原文。

## 👆 使用说明

1. 安装并打开 FAwoo，在左上角菜单中选择浏览、搜索、关注或其他功能。
2. 点按右上角配置按钮调整筛选及屏蔽标签。各列表使用同一组筛选设置。
3. 点按作品卡片查看详情，点按作者进入用户资料。
4. 需要账户功能时，通过应用中的官方网页登录入口登录 Fur Affinity。

如果 Fur Affinity 要求 Cloudflare 验证，FAwoo 会在内置网页中打开验证页。验证通过后，应用会同步网站会话并返回原页面重试。

## 📥 下载与安装

前往 [GitHub Releases](https://github.com/NickWoluff/FAwoo/releases) 下载最新 APK。

## 🛠️ 项目结构与构建

`app/` 包含 Android 应用源码、资源和测试。

安装 Android SDK 37.2 后，用仓库自带的 Gradle Wrapper 构建。Gradle Daemon 使用 JDK 25。

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

Debug APK 位于 `app/build/outputs/apk/debug/`。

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

使用条款见 [FAwoo 声明与用户协议](TERMS.md)。第三方组件及其许可证可在应用内「关于 → 引用」查看。

© 2026-2027 Nick Woluff. All Rights Reserved.
