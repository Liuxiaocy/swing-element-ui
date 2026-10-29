@echo off
rem ============================================================
rem all-gates.bat - 一键全门禁（批三十五）
rem 串行执行三条门禁链，任何一条失败即停并回传非零退出码：
rem   [1/3] build.bat      全量编译 + selfcheck 链 + 文档一致性
rem   [2/3] run-checks.bat 全部自检门禁（项数以 run-checks.bat 清单为准）
rem   [3/3] run-tests.bat  数据层 JUnit
rem 用法：cmd /c all-gates.bat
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
