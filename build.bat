@echo off
rem 갤럭시 카메라 무음 앱 빌드 - 서명된 릴리스 APK
rem 결과물: app\build\outputs\apk\release\app-release.apk
rem 한글 사용자 폴더 문제를 피하려고 JDK/SDK/Gradle 캐시는 C:\AndroidDev 를 쓴다.
chcp 65001 >nul
set "JAVA_HOME=C:\AndroidDev\jdk17"
set "ANDROID_HOME=C:\AndroidDev\sdk"
set "GRADLE_USER_HOME=C:\AndroidDev\gradle-home"
cd /d "%~dp0"
call gradlew.bat assembleRelease %*
