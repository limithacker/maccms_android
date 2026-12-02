@echo off
rem 构建 + 安装 + 启动
setlocal
if not defined ANDROID_HOME set "ANDROID_HOME=D:\android_dev\sdk"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
if not defined GRADLE_USER_HOME set "GRADLE_USER_HOME=D:\android_dev\.gradle"
cd /d "%~dp0.."
call gradlew.bat :app:assembleDebug --console=plain %*
if errorlevel 1 exit /b 1
"%ANDROID_HOME%\platform-tools\adb.exe" install -r "%~dp0..\app\build\outputs\apk\debug\app-debug.apk"
"%ANDROID_HOME%\platform-tools\adb.exe" shell am force-stop com.biubiu.vodcms
"%ANDROID_HOME%\platform-tools\adb.exe" shell am start -n com.biubiu.vodcms/.MainActivity
