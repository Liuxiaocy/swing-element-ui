@echo off
rem ---- 一键构建并启动组件演示（用户无需手动管理 out/ 构建产物） ----
call "%~dp0build.bat"
if errorlevel 1 (
  echo 构建失败，未启动演示。请把上面的构建错误信息完整反馈。
  exit /b 1
)
if not exist "%~dp0out\org\swelement\demo\ComponentShowcase.class" (
  echo 异常：构建成功但演示类缺失，请把本提示反馈。
  exit /b 1
)
start "swing-element-ui demo" javaw -cp "%~dp0out" org.swelement.demo.ComponentShowcase
echo 演示已启动（如未弹出窗口，请稍候 1-2 秒或检查 javaw 进程）。
