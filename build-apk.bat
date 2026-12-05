@echo off
setlocal enabledelayedexpansion

cd /d "%~dp0"

if not exist debug.keystore if exist debug.keystore.base64 (
  certutil -decode debug.keystore.base64 debug.keystore >nul
)

if not exist .env if exist .env.example (
  copy /Y .env.example .env >nul
)

if exist gradlew.bat (
  call gradlew.bat :app:assembleDebug --no-daemon
) else (
  java -Xmx64m -Xms64m "-Dorg.gradle.appname=gradlew" -classpath "gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain :app:assembleDebug --no-daemon
)
if errorlevel 1 (
  echo Failed to build LyriPulse APK. Make sure JDK 21 and Android SDK are installed.
  exit /b 1
)

if not exist dist mkdir dist
set "APK_FOUND="
for /r "app\build\outputs\apk\debug" %%F in (*.apk) do (
  set "APK_FOUND=%%F"
  goto :found
)

:found
if "%APK_FOUND%"=="" (
  echo Build finished, but no APK was found under app\build\outputs\apk\debug.
  exit /b 1
)

copy /Y "%APK_FOUND%" "dist\LyriPulse-android.apk" >nul
echo Built APK ready at: %cd%\dist\LyriPulse-android.apk
