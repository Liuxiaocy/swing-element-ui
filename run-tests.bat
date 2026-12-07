@echo off
rem JUnit fast lane: compiles every test\java\**\*.java into out-test and runs
rem the *Test classes with JUnitCore. Needs the main build output out\ (run
rem build.bat first). Keep this file pure ASCII and CRLF.
rem Class-name derivation does not support repo paths containing "!" or an extra test\java segment earlier in the absolute path.
setlocal enabledelayedexpansion
cd /d "%~dp0"
call "%~dp0tools\jdk8.bat"
if not exist out\org\swelement\core\Animator.class (
  echo [pre-check] main build output out\ missing, run build.bat first
  exit /b 2
)

set "SOURCES="
set "CLASSES="
for /r test\java %%f in (*.java) do (
  set "SOURCES=!SOURCES! "%%f""
  set "fq=%%f"
  set "fq=!fq:*test\java\=!"
  set "fq=!fq:\=.!"
  set "fq=!fq:~0,-5!"
  if "!fq:~-4!" == "Test" set "CLASSES=!CLASSES! !fq!"
)
if not defined CLASSES (
  echo no *Test.java found under test\java
  exit /b 2
)

echo [1/2] Compiling tests...
if not exist out-test mkdir out-test
"%JAVAC%" -encoding UTF-8 -cp "out;lib\junit-4.13.2.jar;lib\hamcrest-core-1.3.jar" -d out-test !SOURCES!
if errorlevel 1 (
  echo test compile FAILED
  exit /b 1
)

echo [2/2] Running JUnit suite...
"%JRUN%" -cp "out;out-test;lib\junit-4.13.2.jar;lib\hamcrest-core-1.3.jar" org.junit.runner.JUnitCore !CLASSES!
if errorlevel 1 (
  echo ========================================
  echo   JUNIT TESTS FAILED
  echo ========================================
  exit /b 1
)
echo ========================================
echo   ALL JUNIT TESTS PASSED
echo ========================================
exit /b 0
