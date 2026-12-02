#!/usr/bin/env bash
# 构建 + 安装 + 启动（手机需已开 USB 调试）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
"$ROOT/scripts/build.sh" "$@"

ADB="${ANDROID_HOME:-D:/android_dev/sdk}/platform-tools/adb.exe"
APK="$ROOT/app/build/outputs/apk/debug/app-debug.apk"

"$ADB" install -r "$APK"
"$ADB" shell am force-stop com.biubiu.vodcms
"$ADB" shell am start -n com.biubiu.vodcms/.MainActivity
