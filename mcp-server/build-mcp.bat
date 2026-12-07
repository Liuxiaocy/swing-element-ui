@echo off
setlocal enabledelayedexpansion
rem ---- Build the stdio MCP server (org.swelement.mcp.McpServer) against ..\out.
rem ---- JDK 8 comes from the shared locator ..\tools\jdk8.bat (same chain as find_java()
rem ----      in tools\run-checks.py): JAVA8_HOME -> JAVA8 -> JAVA_HOME (only when it is a JDK 8)
rem ----      -> Program Files / Program Files (x86) -> PATH.
rem ---- Output: mcp-server\classes. Safe to run from anywhere (cd to script dir).
rem ---- NOTE: keep this file pure ASCII (GBK console mangles UTF-8 comments).

cd /d "%~dp0"

call "%~dp0..\tools\jdk8.bat"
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
