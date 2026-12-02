<p align="center">
  <img src="app/src/main/res/mipmap-xxhdpi/ic_launcher.png" width="96" alt="App icon">
</p>

<h1 align="center">影视聚合 · maccms_android</h1>

<p align="center">
  A lightweight Android client for maccms10-compatible VOD APIs.<br>
  Browse, stream and download m3u8 content from sources you provide.
</p>

<p align="center">
  <a href="https://github.com/limithacker/maccms_android/releases/latest">
    <img src="https://img.shields.io/github/v/release/limithacker/maccms_android?style=flat-square&label=release" alt="Latest release">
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

<p align="center"><strong>English</strong> · <a href="README.zh-CN.md">简体中文</a></p>

> [!WARNING]
> **This app ships with no data source.**
> You must prepare and import your own maccms10-compatible API address
> (for example `https://your-server.com/api.php/provide/vod`).
> The project does not host, provide, recommend, or legalize any content.
> Availability and legality of third-party sources are entirely your responsibility.

## Screenshots

| Home | Player |
|:---:|:---:|
| <img src="docs/screenshots/home.png" width="250" alt="Home screen"> | <img src="docs/screenshots/player.png" width="250" alt="Player"> |
| **Downloads** | **Offline detail** |
| <img src="docs/screenshots/downloads.png" width="250" alt="Downloads"> | <img src="docs/screenshots/offline-detail.png" width="250" alt="Offline detail"> |

## Features

- **Source management** — add, edit, delete and switch maccms10 sources; dedupe by host/path/`from`; bulk import from a JSON list.
- **Browse & search** — category drawer with multi-level types, paged grid, keyword search, portrait/landscape cover ratio.
- **Player** — HLS/m3u8 playback via Media3, double-tap play/pause, horizontal swipe to seek (full width ≈ 90 s), vertical swipe for brightness/volume, long-press speed boost, fullscreen with configurable rotation, resume from history.
- **Library** — favourites and watch history across sources, resume playback, clear history, kid mode.
- **Offline downloads** — download the current episode to an app-private Media3 cache, pause/resume/cancel, 2 concurrent downloads with queueing, offline detail page that only lists downloaded episodes.
- **Persistence** — DataStore JSON blobs for sources, settings, library and download metadata; no Room, no Hilt.

## Data sources

The app is a **client only**. Before the first use, prepare at least one maccms10 VOD API endpoint yourself:

1. Open **Settings → 数据源设置** (Source settings).
2. Tap **+**, enter a name and the API address.
3. Supported address forms:
   - `https://host/api.php/provide/vod`
   - `https://host/api.php/provide/vod/from/<flag>/at/json`
   - `host/api.php/provide/vod` (the app adds `https://`)
4. Tap **激活** (Activate).

Only `m3u8` play groups are used; XML responses are intentionally ignored.

Bulk import accepts a JSON array:

```json
[
  {
    "title": "My source",
    "url": "https://your-server.com/api.php/provide/vod",
    "audit": false
  }
]
```

`audit: true` marks a source as adult-only; kid mode hides its favourites/history.

> [!NOTE]
> Many public maccms endpoints are unstable, slow, or region-blocked.
> If a source fails to load, try another one — this is not an app bug.

## Install

1. Open [Releases](https://github.com/limithacker/maccms_android/releases/latest) and download the latest APK.
2. On the phone, allow **Install unknown apps** for the browser or file manager.
3. Install and launch.

Requirements: **Android 7.0 (API 24) or newer**. The APK is signed with a self-signed release key and is not distributed through Google Play; Play Protect may show a warning.

## Build from source

### Requirements

- JDK 17
- Android SDK Platform 37 (`compileSdk = 37`)
- Android Studio or the included Gradle wrapper (Gradle 9.1, AGP 9.0.1)

### Debug build

```bash
git clone https://github.com/limithacker/maccms_android.git
cd maccms_android

# Point to your SDK (Android Studio usually generates this file for you)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

### Release build

Create `keystore.properties` from the example and fill in your own signing details:

```bash
cp keystore.properties.example keystore.properties
# storeFile=keystore/release.jks
# storePassword=...
# keyAlias=...
# keyPassword=...

./gradlew :app:assembleRelease
```

APK: `app/build/outputs/apk/release/app-release.apk`

> [!CAUTION]
> Never commit `keystore.properties`, `*.jks` or your keystore passwords.
> Losing the keystore means you can no longer ship updates to existing installs.

## Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.3.20, coroutines |
| UI | Jetpack Compose + Material 3, edge-to-edge |
| Navigation | Navigation 3 |
| Media | Media3 1.11.1 (ExoPlayer, HLS, UI, DownloadManager) |
| Networking | OkHttp 5.5.1, kotlinx.serialization |
| Images | Coil 3 |
| Storage | DataStore Preferences (JSON blobs) + Media3 `SimpleCache` |
| Build | AGP 9.0.1, Gradle 9.1, minSdk 24 / targetSdk 36 / compileSdk 37 |

## Project structure

```text
app/src/main/kotlin/com/biubiu/vodcms/
├─ App.kt                 Application + AppContainer
├─ MainActivity.kt
├─ Navigation.kt          Bottom tabs + route stack
├─ core/                  Source URL parsing
├─ data/
│  ├─ model/              Serializable models
│  ├─ remote/             maccms API client
│  ├─ repo/               Sources, settings, library, downloads
│  └─ store/              DataStore persistence
└─ ui/
   ├─ home/ detail/ downloads/ library/ search/ settings/ components/ theme/
```

## Known limitations

- Only JSON + m3u8 playback sources are supported; XML APIs are ignored.
- Downloads are stored in an app-private Media3 cache. They are **not** MP4 files and cannot be opened by other players.
- Downloads only run while the app is in the foreground; there is no background service or notification.
- No data source is bundled — the app is empty until you add one.
- Third-party sources may be slow, geo-blocked, or permanently offline.

## Disclaimer

This project is provided for learning and personal use. It does not host, provide or distribute any video content. You are responsible for the sources you add, for complying with the laws of your region, and for any consequences of using third-party services. The software is provided "as is", without warranty of any kind.

## License

Released under the [MIT License](LICENSE).

## Links

- [Releases](https://github.com/limithacker/maccms_android/releases)
- [Issues](https://github.com/limithacker/maccms_android/issues)
- [Chinese README](README.zh-CN.md)
