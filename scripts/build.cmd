@echo off
rem Windows 下构建 videoagg（cmd 双击或命令行执行）
setlocal
if not defined ANDROID_HOME set "ANDROID_HOME=D:\android_dev\sdk"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
if not defined GRADLE_USER_HOME set "GRADLE_USER_HOME=D:\android_dev\.gradle"
cd /d "%~dp0.."
call gradlew.bat :app:assembleDebug --console=plain %*
