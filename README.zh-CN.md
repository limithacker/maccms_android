<p align="center">
  <img src="app/src/main/res/mipmap-xxhdpi/ic_launcher.png" width="96" alt="应用图标">
</p>

<h1 align="center">影视聚合 · maccms_android</h1>

<p align="center">
  基于 maccms10 采集接口的轻量 Android 影视客户端。<br>
  自备数据源，浏览、播放 m3u8 内容，并支持离线下载。
</p>

<p align="center">
  <a href="https://github.com/limithacker/maccms_android/releases/latest">
    <img src="https://img.shields.io/github/v/release/limithacker/maccms_android?style=flat-square&label=release" alt="最新版本">
  </a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white&style=flat-square" alt="Android 7.0+">
  <img src="https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?logo=kotlin&logoColor=white&style=flat-square" alt="Kotlin">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white&style=flat-square" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/Media3-1.11.1-FF6F00?style=flat-square" alt="Media3">
  <img src="https://img.shields.io/badge/License-MIT-2ea44f?style=flat-square" alt="MIT License">
  <a href="https://github.com/limithacker/maccms_android/stargazers">
    <img src="https://img.shields.io/github/stars/limithacker/maccms_android?style=flat-square" alt="GitHub stars">
  </a>
</p>

<p align="center"><a href="README.md">English</a> · <strong>简体中文</strong></p>

> [!WARNING]
> **本项目不内置任何数据源。**
> 使用前必须自行准备并导入 maccms10 采集接口地址
> （例如 `https://your-server.com/api.php/provide/vod`）。
> 本项目不提供、不托管、不推荐任何影视内容；
> 第三方数据源的可用性与合法性由使用者自行负责。

## 截图

| 主页 | 播放器 |
|:---:|:---:|
| <img src="docs/screenshots/home.png" width="250" alt="主页"> | <img src="docs/screenshots/player.png" width="250" alt="播放器"> |
| **下载** | **离线详情** |
| <img src="docs/screenshots/downloads.png" width="250" alt="下载列表"> | <img src="docs/screenshots/offline-detail.png" width="250" alt="离线详情"> |

## 功能

- **数据源管理**：新增、编辑、删除、切换 maccms10 源；按 host/path/`from` 去重；支持 JSON 列表批量导入。
- **浏览与搜索**：侧边分类抽屉（多级分类）、分页网格、关键词搜索、封面竖屏/横屏比例。
- **播放器**：Media3 HLS/m3u8 播放；双击播放/暂停；横向滑动快进快退（整屏宽度约 90 秒）；左/右半屏竖滑调亮度/音量；长按倍速；全屏方向可配置；从历史进度续播。
- **收藏与历史**：跨源收藏、观看历史、续播、清空历史；青少年模式（隐藏成人源条目）。
- **离线下载**：下载当前集到应用私有 Media3 缓存；暂停/继续/取消；最多 2 个并发，超出排队；离线详情页只列出已下载的集。
- **持久化**：DataStore 存 JSON（数据源、设置、收藏/历史、下载元数据），不引入 Room/Hilt。

## 数据源（必须自行准备）

本应用只是客户端。首次使用前，请准备至少一个 maccms10 采集接口：

1. 打开 **设置 → 数据源设置**。
2. 点 **+**，填写名称和接口地址。
3. 支持的地址写法：
   - `https://host/api.php/provide/vod`
   - `https://host/api.php/provide/vod/from/<flag>/at/json`
   - `host/api.php/provide/vod`（自动补 `https://`）
4. 点 **激活**。

只使用 `m3u8` 播放组；XML 接口会被忽略。

批量导入格式（JSON 数组）：

```json
[
  {
    "title": "我的数据源",
    "url": "https://your-server.com/api.php/provide/vod",
    "audit": false
  }
]
```

`audit: true` 标记为成人源；开启青少年模式后，其收藏/历史会被隐藏。

> [!NOTE]
> 公开的 maccms 接口经常不稳定、速度慢或被地区限制。
> 加载失败时请换一个源，这通常不是 App 的问题。

## 安装

1. 打开 [Releases](https://github.com/limithacker/maccms_android/releases/latest) 下载最新 APK。
2. 在手机上允许浏览器/文件管理器 **安装未知应用**。
3. 安装并打开。

系统要求：**Android 7.0（API 24）及以上**。APK 使用自签名 release key，未上架 Google Play；Play Protect 可能弹出风险提示。

## 从源码构建

### 环境

- JDK 17
- Android SDK Platform 37（`compileSdk = 37`）
- Android Studio，或使用仓库自带的 Gradle wrapper（Gradle 9.1 / AGP 9.0.1）

### Debug

```bash
git clone https://github.com/limithacker/maccms_android.git
cd maccms_android

# 指向本机 SDK（Android Studio 通常会自动生成该文件）
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

./gradlew :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

### Release

从示例复制签名配置，填入你自己的 keystore 信息：

```bash
cp keystore.properties.example keystore.properties
# storeFile=keystore/release.jks
# storePassword=...
# keyAlias=...
# keyPassword=...

./gradlew :app:assembleRelease
```

产物：`app/build/outputs/apk/release/app-release.apk`

> [!CAUTION]
> 不要把 `keystore.properties`、`*.jks` 或签名密码提交到仓库。
> keystore 丢失后将无法给已安装用户发布升级包。

## 技术栈

| 领域 | 选型 |
|---|---|
| 语言 | Kotlin 2.3.20、协程 |
| UI | Jetpack Compose + Material 3、edge-to-edge |
| 导航 | Navigation 3 |
| 媒体 | Media3 1.11.1（ExoPlayer、HLS、UI、DownloadManager） |
| 网络 | OkHttp 5.5.1、kotlinx.serialization |
| 图片 | Coil 3 |
| 存储 | DataStore Preferences（JSON）+ Media3 `SimpleCache` |
| 构建 | AGP 9.0.1、Gradle 9.1、minSdk 24 / targetSdk 36 / compileSdk 37 |

## 目录结构

```text
app/src/main/kotlin/com/biubiu/vodcms/
├─ App.kt                 Application + AppContainer
├─ MainActivity.kt
├─ Navigation.kt          底部导航 + 路由栈
├─ core/                  采集地址解析
├─ data/
│  ├─ model/              可序列化模型
│  ├─ remote/             maccms API 客户端
│  ├─ repo/               源、设置、收藏/历史、下载
│  └─ store/              DataStore 持久化
└─ ui/
   ├─ home/ detail/ downloads/ library/ search/ settings/ components/ theme/
```

## 已知限制

- 仅支持 JSON + m3u8 播放源，XML 接口不解析。
- 下载内容保存在应用私有 Media3 缓存中，**不是 MP4**，无法用其它播放器直接打开。
- 下载仅在前台进行，没有后台服务/通知。
- 不内置任何数据源，首次使用必须自行添加。
- 第三方源可能缓慢、受地区限制或永久失效。

## 免责声明

本项目仅供学习与个人使用，不托管、不提供、不传播任何影视内容。使用者需自行对添加的数据源负责，并遵守所在地区法律法规；因使用第三方服务产生的一切后果由使用者自行承担。软件按“现状”提供，不附带任何担保。

## 许可证

本项目基于 [MIT License](LICENSE) 开源。

## 相关链接

- [Releases](https://github.com/limithacker/maccms_android/releases)
- [Issues](https://github.com/limithacker/maccms_android/issues)
- [English README](README.md)
