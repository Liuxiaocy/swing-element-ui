@echo off
rem ============================================================
rem run-visual.bat - 视觉回归基线比对（批三十六）
rem 同机跨版本视觉漂移捕捉（字体随机器差异，刻意不入 run-checks 主链）。
rem   首次/主题重构后：cmd /c run-visual.bat --refresh
rem   回归比对：        cmd /c run-visual.bat
rem 退出码 0=全过 / 1=有漂移 / 2=基线缺失
rem ============================================================
setlocal
cd /d "%~dp0"
if not exist out\org\swelement\ui\AstTag.class (
    echo out/ missing - run build.bat first
    exit /b 2
)
if not exist tools-out\VisualBaselineCheck.class (
    "%JAVAC%" -encoding UTF-8 -cp out -d tools-out tools\VisualBaselineCheck.java 2>nul
    if not exist "%JAVAC%" set JAVAC=javac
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
