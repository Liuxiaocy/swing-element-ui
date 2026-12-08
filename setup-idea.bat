@echo off
setlocal enabledelayedexpansion
rem New PC setup: compile + resources + verify
call "%~dp0tools\jdk8.bat"

echo [1/4] Compiling...
if not exist out mkdir out
type nul > out\sources.txt
for /r src %%f in (*.java) do (
  set "rp=%%f"
  set "rp=!rp:%CD%\=!"
  set "rp=!rp:\=/!"
  >>out\sources.txt echo !rp!
)
rem Try --release 8 first (works on JDK 9+); JDK 8 javac does not know --release so falls back
"%JAVAC%" -encoding UTF-8 --release 8 -d out "@out\sources.txt" 2>nul
if errorlevel 1 (
  "%JAVAC%" -encoding UTF-8 -d out "@out\sources.txt"
)
if errorlevel 1 (
  echo ERROR: Compilation failed.
  pause
  exit /b 1
)
echo OK (Java 8 bytecode)

echo [2/4] Copying resources...
if not exist out\org\swelement\resources mkdir out\org\swelement\resources
copy /y src\org\swelement\resources\*.properties out\org\swelement\resources\ >nul
echo OK

echo [3/4] i18n check...
"%JRUN%" -ea -cp out org.swelement.framework.util.AstMessages
if errorlevel 1 echo WARN: i18n self-check failed - the UI will show raw keys.

echo [4/4] Smoke test...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeManager
if errorlevel 1 (
  echo ERROR: Smoke test failed.
  pause
  exit /b 1
)

echo.
echo ==============================
echo   Setup OK! In IDEA: Reload + Rebuild + Run
echo ==============================
pause
