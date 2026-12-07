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
call "%~dp0tools\jdk8.bat"
cd /d "%~dp0"
if not exist out\org\swelement\ui\AstTag.class (
    echo out/ missing - run build.bat first
    exit /b 2
)
if not exist tools-out\VisualBaselineCheck.class (
    if not exist tools-out mkdir tools-out
    "%JAVAC%" -encoding UTF-8 -cp out -d tools-out tools\VisualBaselineCheck.java
    if errorlevel 1 (
        echo compile failed
        exit /b 2
    )
)
"%JRUN%" -cp "out;tools-out" VisualBaselineCheck %*
exit /b %errorlevel%
