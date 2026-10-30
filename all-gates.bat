@echo off
rem ============================================================
rem all-gates.bat - one-shot full gate chain (batch 35)
rem Runs three gate chains in series; stops and returns a non-zero
rem exit code as soon as any chain fails:
rem   [1/3] build.bat      full compile + selfcheck chain + doc consistency
rem   [2/3] run-checks.bat all self-check gates (item count per run-checks.bat)
rem   [3/3] run-tests.bat  data-layer JUnit
rem Usage: cmd /c all-gates.bat
rem ============================================================
setlocal
cd /d "%~dp0"

echo ============================================================
echo  [1/3] build.bat
echo ============================================================
call build.bat
if errorlevel 1 (
    echo.
    echo  ALL-GATES: BUILD FAILED
    exit /b 1
)

echo.
echo ============================================================
echo  [2/3] run-checks.bat
echo ============================================================
call run-checks.bat
if errorlevel 1 (
    echo.
    echo  ALL-GATES: CHECKS FAILED
    exit /b 2
)

echo.
echo ============================================================
echo  [3/3] run-tests.bat
echo ============================================================
call run-tests.bat
if errorlevel 1 (
    echo.
    echo  ALL-GATES: TESTS FAILED
    exit /b 3
)

echo.
echo ============================================================
echo  ALL GATES PASSED  (build + checks + tests)
echo ============================================================
exit /b 0
