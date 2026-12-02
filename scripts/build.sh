#!/usr/bin/env bash
# 以 Git Bash 构建 videoagg（自动带上 SDK / Gradle 缓存路径）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export ANDROID_HOME="${ANDROID_HOME:-D:/android_dev/sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-D:/android_dev/.gradle}"

cd "$ROOT"
exec ./gradlew :app:assembleDebug --console=plain "$@"
