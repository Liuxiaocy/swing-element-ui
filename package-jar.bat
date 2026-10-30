@echo off
setlocal enabledelayedexpansion
rem ---- Release jar packaging: clean staging compile (main sources only,
rem ---- excluding tests, demo and agent) + resources + manifest.
rem ---- Output: dist\swing-element-ui-<version>.jar (zero runtime deps).
rem ---- NOTE: out\ is NOT trusted (may contain test classes from run-tests.bat).
rem ---- NOTE: keep this file pure ASCII (GBK console mangles UTF-8 comments).

set "JAVA8=C:\Program Files\Java\jdk1.8.0_311"
set "JAVAC=javac"
set "JRUN=java"
set "JAR=jar"
if exist "%JAVA8%\bin\javac.exe" (
  set "JAVAC=%JAVA8%\bin\javac.exe"
  set "JRUN=%JAVA8%\bin\java.exe"
  set "JAR=%JAVA8%\bin\jar.exe"
) else (
  echo WARN: JDK 1.8 not found, falling back to PATH javac/java/jar
)
"%JAVAC%" -version >nul 2>nul || (echo ERROR: javac not found & exit /b 1)

rem ---- version parsed from pom.xml: the ONLY <version> line indented exactly
rem ---- 4 spaces (project version; plugin/dependency versions are nested deeper) ----
set "VER="
for /f "tokens=3 delims=<>" %%v in ('findstr /B /C:"    <version>" "%~dp0pom.xml"') do set "VER=%%v"
if not defined VER (echo ERROR: cannot parse version from pom.xml & exit /b 1)
echo Packaging version: %VER%

rem ---- 1) clean staging: all src *.java (tests excluded defensively if ever
rem ---- re-created under src; since batch 68 tests live at top-level test/java) ----
rem ---- agent/ excluded like demo/: the four agent tools are repo dev-environment
rem ---- helpers (read CWD-relative docs/generated, spawn "java -cp out", probe
rem ---- run-checks.bat) and UiRenderTool hard-references demo ShowcaseRegistry,
rem ---- which is itself excluded - so shipping them makes no sense for jar users
rem ---- and compiling them without demo breaks this clean staging (final review C1).
if exist dist rmdir /s /q dist
mkdir "dist\classes"
set "ARGFILE=dist\sources.txt"
type nul > "%ARGFILE%"
for /r src %%f in (*.java) do (
  set "rp=%%f"
  set "rp=!rp:%CD%\=!"
  set "rp=!rp:\=/!"
  echo !rp! | findstr /C:"src/test/java" >nul
  if errorlevel 1 (
    echo !rp! | findstr /C:"src/org/swelement/demo" >nul
    if errorlevel 1 (
      echo !rp! | findstr /C:"src/org/swelement/agent" >nul
      if errorlevel 1 >>"%ARGFILE%" echo !rp!
    )
  )
)
"%JAVAC%" -encoding UTF-8 -d "dist\classes" "@%ARGFILE%"
if errorlevel 1 (
  echo retry with --release 8
  "%JAVAC%" -encoding UTF-8 --release 8 -d "dist\classes" "@%ARGFILE%"
)
if errorlevel 1 (echo COMPILE FAILED & exit /b 1)

rem ---- 2) resources (i18n properties into package path) ----
if not exist "dist\classes\org\swelement\resources" mkdir "dist\classes\org\swelement\resources"
copy /Y "src\org\swelement\resources\messages*.properties" "dist\classes\org\swelement\resources\" >nul

rem ---- 3) manifest + jar (Automatic-Module-Name for JPMS consumers; no Main-Class) ----
> "dist\manifest.mf" (
echo Implementation-Title: Swing Element UI
echo Implementation-Version: %VER%
echo Specification-Title: swing-element-ui
echo Specification-Version: %VER%
echo Automatic-Module-Name: org.swelement
echo Build-Jdk-Spec: 1.8
echo.
)
"%JAR%" cfm "dist\swing-element-ui-%VER%.jar" "dist\manifest.mf" -C "dist\classes" .
if errorlevel 1 (echo JAR FAILED & exit /b 1)

rem ---- 4) acceptance: no test/demo/agent classes inside; smoke self-checks on jar alone ----
"%JAR%" tf "dist\swing-element-ui-%VER%.jar" | findstr /C:"Test.class" >nul
if not errorlevel 1 (echo ERROR: jar contains test classes & exit /b 1)
"%JAR%" tf "dist\swing-element-ui-%VER%.jar" | findstr /C:"/demo/" >nul
if not errorlevel 1 (echo ERROR: jar contains demo classes & exit /b 1)
"%JAR%" tf "dist\swing-element-ui-%VER%.jar" | findstr /C:"/agent/" >nul
if not errorlevel 1 (echo ERROR: jar contains agent classes & exit /b 1)
set "JARPATH=dist\swing-element-ui-%VER%.jar"
"%JRUN%" -ea -cp "%JARPATH%" org.swelement.core.theme.ThemeManager >nul 2>nul
if errorlevel 1 (echo ERROR: jar smoke failed ThemeManager & exit /b 1)
"%JRUN%" -ea -cp "%JARPATH%" org.swelement.ui.AstTag >nul 2>nul
if errorlevel 1 (echo ERROR: jar smoke failed AstTag & exit /b 1)
"%JRUN%" -ea -cp "%JARPATH%" org.swelement.ui.AstQrCode >nul 2>nul
if errorlevel 1 (echo ERROR: jar smoke failed AstQrCode & exit /b 1)

for %%s in ("%JARPATH%") do set "JARSIZE=%%~zs"
echo ------------------------------------------------------------
echo Packaging OK: %JARPATH% (%JARSIZE% bytes)
echo Usage: drop the jar on your project classpath (zero runtime deps)
echo ------------------------------------------------------------
endlocal & exit /b 0
