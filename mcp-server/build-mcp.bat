@echo off
setlocal enabledelayedexpansion
rem ---- Build the stdio MCP server (org.swelement.mcp.McpServer) against ..\out.
rem ---- JDK8 fallback chain mirrors UiVerifyTool.defaultJava (source of truth for
rem ----      the gate JVM): JAVA8_HOME -> JAVA8 -> C:\Program Files\Java\jdk1.8.0_311 -> PATH.
rem ---- PATH javac on this machine is JDK26 (run-checks.py:60-64 lesson) - the
rem ----      explicit probe order above keeps bytecode at release 8 where possible.
rem ---- Output: mcp-server\classes. Safe to run from anywhere (cd to script dir).
rem ---- NOTE: keep this file pure ASCII (GBK console mangles UTF-8 comments).

cd /d "%~dp0"

set "JAVAC=javac"
if defined JAVA8_HOME if exist "%JAVA8_HOME%\bin\javac.exe" set "JAVAC=%JAVA8_HOME%\bin\javac.exe"
if "%JAVAC%"=="javac" if defined JAVA8 if exist "%JAVA8%\bin\javac.exe" set "JAVAC=%JAVA8%\bin\javac.exe"
if "%JAVAC%"=="javac" if exist "C:\Program Files\Java\jdk1.8.0_311\bin\javac.exe" set "JAVAC=C:\Program Files\Java\jdk1.8.0_311\bin\javac.exe"
echo Using javac: %JAVAC%
"%JAVAC%" -version >nul 2>nul || (echo ERROR: javac not found & exit /b 1)

rem ---- PRECONDITION (W4 review): the repo-root build.bat must have been run once.
rem ---- out\ is gitignored and EMPTY on a fresh clone; this script deliberately
rem ---- does not replicate build.bat's full source set (the agent four-piece
rem ---- depends on core/framework/demo classes outside this compile set), so a
rem ---- missing out\ is a hard stop with a one-line pointer, not a silent fail. ----
if not exist "..\out\org\swelement" (
  echo ERROR: ..\out is not populated - run build.bat at the repo root first, then retry.
  exit /b 2
)

rem ---- 1) refresh the agent tool set into ..\out (the thin-shell targets;
rem ----    assumes out\ pre-populated by build.bat - this is a refresh, not a
rem ----    clean-checkout bootstrap. P4: +ImpactTool/SchemaRunner/PageSchema
rem ----    (McpServer page_preview/impact depend on them) ----
"%JAVAC%" -encoding UTF-8 -cp ..\out -d ..\out ^
  ..\src\org\swelement\agent\CatalogRef.java ^
  ..\src\org\swelement\agent\CatalogTool.java ^
  ..\src\org\swelement\agent\ThemeTool.java ^
  ..\src\org\swelement\agent\UiRenderTool.java ^
  ..\src\org\swelement\agent\UiVerifyTool.java ^
  ..\src\org\swelement\agent\ImpactTool.java ^
  ..\src\org\swelement\agent\SchemaRunner.java ^
  ..\src\org\swelement\composite\PageSchema.java
if errorlevel 1 (echo ERROR: agent tools compile failed & exit /b 1)

rem ---- 2) compile the MCP server (all sources under src\; javac does NOT glob
rem ----    source args on Windows - collect quoted paths via for /r) ----
if exist classes rmdir /s /q classes
mkdir classes
set "SRCS="
for /r src %%f in (*.java) do set "SRCS=!SRCS! "%%f""
"%JAVAC%" -encoding UTF-8 -cp ..\out -d classes !SRCS!
if errorlevel 1 (echo ERROR: mcp server compile failed & exit /b 1)

echo ------------------------------------------------------------
echo Build OK: mcp-server\classes
echo Selfcheck (from repo root): java -ea -cp "out;mcp-server\classes" org.swelement.mcp.McpServer --selfcheck
echo Serve     (from repo root): java -cp "out;mcp-server\classes" org.swelement.mcp.McpServer
echo ------------------------------------------------------------
endlocal & exit /b 0
