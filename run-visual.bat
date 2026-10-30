@echo off
rem ============================================================
rem run-visual.bat - visual regression baseline comparison (batch 36)
rem Same-machine cross-version visual drift detection (fonts differ
rem per machine, deliberately kept out of the run-checks main chain).
rem   First run / after theme refactor: cmd /c run-visual.bat --refresh
rem   Regression comparison:                 cmd /c run-visual.bat
rem Exit code 0 = all pass / 1 = drift / 2 = baseline missing
rem ============================================================
setlocal
cd /d "%~dp0"
if not exist out\org\swelement\ui\AstTag.class (
    echo out/ missing - run build.bat first
    exit /b 2
)
rem Prefer the JAVA_HOME toolchain so compile and run use the same JDK
rem (mixing a newer PATH javac with an older JAVA_HOME java yields class
rem version mismatches); fall back to PATH when JAVA_HOME is unset.
set JAVAC=javac
if exist "%JAVA_HOME%\bin\javac.exe" set JAVAC=%JAVA_HOME%\bin\javac.exe
if not exist tools-out\VisualBaselineCheck.class (
    if not exist tools-out mkdir tools-out
    "%JAVAC%" -encoding UTF-8 -cp out -d tools-out tools\VisualBaselineCheck.java
    if errorlevel 1 (
        echo compile failed
        exit /b 2
    )
)
set JRUN=java
if exist "%JAVA_HOME%\bin\java.exe" set JRUN=%JAVA_HOME%\bin\java.exe
"%JRUN%" -cp "out;tools-out" VisualBaselineCheck %*
exit /b %errorlevel%
