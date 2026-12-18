@echo off
cd /d "%~dp0"
where gradle >nul 2>nul
if errorlevel 1 (
  echo Install JDK 17 and Gradle 8.8, or use GitHub Actions.
  pause
  exit /b 1
)
call gradle --no-daemon --stacktrace clean build
if errorlevel 1 (
  echo Build failed. Read the Gradle errors above.
  pause
  exit /b 1
)
echo JAR is in build\libs
where python >nul 2>nul
if not errorlevel 1 python packaging\bundle.py
pause
