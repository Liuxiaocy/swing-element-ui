@echo off
setlocal enabledelayedexpansion
rem ==== 新电脑首次设置：编译 + 拷贝资源 + 验证 ====
rem 在 IDEA 打开项目之前先跑一次此脚本，或 IDEA 报空白后跑一次再 Rebuild。

set "JAVA8=C:\Program Files\Java\jdk1.8.0_311"
set "JAVAC=javac"
set "JRUN=java"
if exist "%JAVA8%\bin\javac.exe" (
  set "JAVAC=%JAVA8%\bin\javac.exe"
  set "JRUN=%JAVA8%\bin\java.exe"
)

echo [1/4] Compiling...
if not exist out mkdir out
type nul > out\sources.txt
for /r src %%f in (*.java) do (
  set "rp=%%f"
  set "rp=!rp:%CD%\=!"
  set "rp=!rp:\=/!"
  >>out\sources.txt echo !rp!
)
"%JAVAC%" -encoding UTF-8 -d out "@out\sources.txt"
if errorlevel 1 (
  echo ERROR: Compilation failed.
  exit /b 1
)
echo OK

echo [2/4] Copying resources...
if not exist out\org\swelement\resources mkdir out\org\swelement\resources
copy /y src\org\swelement\resources\*.properties out\org\swelement\resources\ >nul
echo OK

echo [3/4] Verifying i18n...
"%JRUN%" -ea -cp out org.swelement.framework.util.AstMessages
if errorlevel 1 (
  echo WARN: i18n check failed, but DEFAULTS fallback will work.
)

echo [4/4] Smoke test (ThemeManager)...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeManager
if errorlevel 1 (
  echo ERROR: Smoke test failed.
  exit /b 1
)

echo.
echo ============================================
echo   Setup complete. Now in IDEA:
echo   1. Maven panel ^> Reload All Maven Projects
echo   2. Build ^> Rebuild Project
echo   3. Run ComponentShowcase
echo ============================================
