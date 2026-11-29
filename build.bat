@echo off
setlocal enabledelayedexpansion
rem ---- 只允许原生 Java 8 编译/运行（项目目标 JDK 1.8）----
set "JAVA8=C:\Program Files\Java\jdk1.8.0_311"
set "JAVAC=javac"
set "JRUN=java"
if exist "%JAVA8%\bin\javac.exe" (
  set "JAVAC=%JAVA8%\bin\javac.exe"
  set "JRUN=%JAVA8%\bin\java.exe"
) else (
  echo WARN: 未找到 JDK 1.8，回退使用 PATH 上的 javac/java
)
"%JAVAC%" -version >nul 2>nul || (echo ERROR: javac not found & exit /b 1)
if not exist out mkdir out

rem ---- 动态收集 src 下的所有 .java 源文件（避免手工清单遗漏/失效）----
rem NOTE: too many files can exceed the cmd 8191-char command line limit,
rem so write a javac argfile instead. Use relative paths with forward
rem slashes to avoid quoted-space-path and backslash-escaping problems.
set "ARGFILE=out\sources.txt"
type nul > "%ARGFILE%"
rem Batch 68: JUnit layer moved OUT to top-level test/java (compiled by run-tests.bat);
rem src/ is now pure main sources -- no filter needed
for /r src %%f in (*.java) do (
  set "rp=%%f"
  set "rp=!rp:%CD%\=!"
  set "rp=!rp:\=/!"
  >>"%ARGFILE%" echo !rp!
)

rem JDK 1.8 直接编译即可（默认 -source/-target 8）；若回退到高版本 JDK 则用 --release 8 兜底
"%JAVAC%" -encoding UTF-8 -d out "@%ARGFILE%"
if errorlevel 1 (
  echo retry with --release 8
  "%JAVAC%" -encoding UTF-8 --release 8 -d out "@%ARGFILE%"
)
if errorlevel 1 (echo BUILD FAILED & exit /b 1)
echo BUILD OK

rem ---- P1-E：i18n 资源拷贝（properties → out） ----
if not exist "out\org\swelement\resources" mkdir "out\org\swelement\resources"
copy /Y "src\org\swelement\resources\messages*.properties" "out\org\swelement\resources\" >nul
rem ---- pinyin table (Unihan-generated; regenerate via tools/PinyinGen.java) ----
copy /Y "src\org\swelement\resources\pinyin.txt" "out\org\swelement\resources\" >nul

echo --- ThemeManager self-check ---
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeManager
if %ERRORLEVEL% NEQ 0 ( echo ThemeManager self-check FAILED & exit /b 1 )

echo --- ElementLightTheme self-check ---
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementLightTheme
if %ERRORLEVEL% NEQ 0 ( echo ElementLightTheme self-check FAILED & exit /b 1 )

echo --- AnimationManager self-check ---
"%JRUN%" -ea -cp out org.swelement.core.AnimationManager
if %ERRORLEVEL% NEQ 0 ( echo AnimationManager self-check FAILED & exit /b 1 )

echo --- SelfCheckBase self-check ---
"%JRUN%" -ea -cp out org.swelement.core.SelfCheckBase
if %ERRORLEVEL% NEQ 0 ( echo SelfCheckBase self-check FAILED & exit /b 1 )

echo --- PaintingHelper self-check ---
"%JRUN%" -ea -cp out org.swelement.framework.util.PaintingHelper
if %ERRORLEVEL% NEQ 0 ( echo PaintingHelper self-check FAILED & exit /b 1 )

echo --- Debouncer self-check ---
"%JRUN%" -ea -cp out org.swelement.framework.util.Debouncer
if %ERRORLEVEL% NEQ 0 ( echo Debouncer self-check FAILED & exit /b 1 )

echo --- Throttler self-check ---
"%JRUN%" -ea -cp out org.swelement.framework.util.Throttler
if %ERRORLEVEL% NEQ 0 ( echo Throttler self-check FAILED & exit /b 1 )

echo --- AsyncTasks self-check ---
"%JRUN%" -ea -cp out org.swelement.framework.AsyncTasks
if %ERRORLEVEL% NEQ 0 ( echo AsyncTasks self-check FAILED & exit /b 1 )

echo --- TableExportUtil self-check ---
"%JRUN%" -ea -cp out org.swelement.framework.util.TableExportUtil
if %ERRORLEVEL% NEQ 0 ( echo TableExportUtil self-check FAILED & exit /b 1 )

echo --- AstContextMenu self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstContextMenu
if %ERRORLEVEL% NEQ 0 ( echo AstContextMenu self-check FAILED & exit /b 1 )

echo --- CloseButton self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstCloseButton
if %ERRORLEVEL% NEQ 0 ( echo CloseButton self-check FAILED & exit /b 1 )

echo --- Tag self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstTag
if %ERRORLEVEL% NEQ 0 ( echo Tag self-check FAILED & exit /b 1 )

echo --- Alert self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstAlert
if %ERRORLEVEL% NEQ 0 ( echo Alert self-check FAILED & exit /b 1 )

echo --- Input self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstInput
if %ERRORLEVEL% NEQ 0 ( echo Input self-check FAILED & exit /b 1 )

echo --- TextArea self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstTextArea
if %ERRORLEVEL% NEQ 0 ( echo TextArea self-check FAILED & exit /b 1 )

echo --- AstContainer self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstContainer
if %ERRORLEVEL% NEQ 0 ( echo AstContainer self-check FAILED & exit /b 1 )

echo --- AstAvatar self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstAvatar
if %ERRORLEVEL% NEQ 0 ( echo AstAvatar self-check FAILED & exit /b 1 )

echo --- AstCard self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstCard
if %ERRORLEVEL% NEQ 0 ( echo AstCard self-check FAILED & exit /b 1 )

echo --- AstLoading self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstLoading
if %ERRORLEVEL% NEQ 0 ( echo AstLoading self-check FAILED & exit /b 1 )

echo --- AnimatedPopup self-check ---
"%JRUN%" -ea -cp out org.swelement.core.AnimatedPopup
if %ERRORLEVEL% NEQ 0 ( echo AnimatedPopup self-check FAILED & exit /b 1 )

echo --- AstTooltip self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstTooltip
if %ERRORLEVEL% NEQ 0 ( echo AstTooltip self-check FAILED & exit /b 1 )

echo --- AstDropdown self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstDropdown
if %ERRORLEVEL% NEQ 0 ( echo AstDropdown self-check FAILED & exit /b 1 )

echo --- AstDialog self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstDialog
if %ERRORLEVEL% NEQ 0 ( echo AstDialog self-check FAILED & exit /b 1 )

echo --- AstMessageBox self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstMessageBox
if %ERRORLEVEL% NEQ 0 ( echo AstMessageBox self-check FAILED & exit /b 1 )

echo --- AstMessage self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstMessage
if %ERRORLEVEL% NEQ 0 ( echo AstMessage self-check FAILED & exit /b 1 )

echo --- AstCascader self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstCascader
if %ERRORLEVEL% NEQ 0 ( echo AstCascader self-check FAILED & exit /b 1 )

echo --- AstDatePicker self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstDatePicker
if %ERRORLEVEL% NEQ 0 ( echo AstDatePicker self-check FAILED & exit /b 1 )

echo --- AstForm self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstForm
if %ERRORLEVEL% NEQ 0 ( echo AstForm self-check FAILED & exit /b 1 )

echo --- AstTree self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstTree
if %ERRORLEVEL% NEQ 0 ( echo AstTree self-check FAILED & exit /b 1 )

echo --- AstTable self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstTable
if %ERRORLEVEL% NEQ 0 ( echo AstTable self-check FAILED & exit /b 1 )

echo --- AstDivider self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstDivider
if %ERRORLEVEL% NEQ 0 ( echo AstDivider self-check FAILED & exit /b 1 )

echo --- AstIcon self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstIcon
if %ERRORLEVEL% NEQ 0 ( echo AstIcon self-check FAILED & exit /b 1 )

echo --- AstRate self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstRate
if %ERRORLEVEL% NEQ 0 ( echo AstRate self-check FAILED & exit /b 1 )

echo --- AstBreadcrumb self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstBreadcrumb
if %ERRORLEVEL% NEQ 0 ( echo AstBreadcrumb self-check FAILED & exit /b 1 )

echo --- AstSteps self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstSteps
if %ERRORLEVEL% NEQ 0 ( echo AstSteps self-check FAILED & exit /b 1 )

echo --- AstCollapse self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstCollapse
if %ERRORLEVEL% NEQ 0 ( echo AstCollapse self-check FAILED & exit /b 1 )

echo --- AstInputNumber self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstInputNumber
if %ERRORLEVEL% NEQ 0 ( echo AstInputNumber self-check FAILED & exit /b 1 )

echo --- AstPopover self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstPopover
if %ERRORLEVEL% NEQ 0 ( echo AstPopover self-check FAILED & exit /b 1 )
echo --- AstPopconfirm self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstPopconfirm
if %ERRORLEVEL% NEQ 0 ( echo AstPopconfirm self-check FAILED & exit /b 1 )
echo --- AwaitUtil self-check ---
"%JRUN%" -ea -cp out org.swelement.framework.util.AwaitUtil
if %ERRORLEVEL% NEQ 0 ( echo AwaitUtil self-check FAILED & exit /b 1 )
echo --- AstBacktop self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstBacktop
if %ERRORLEVEL% NEQ 0 ( echo AstBacktop self-check FAILED & exit /b 1 )
echo --- BrandTheme self-check ---
"%JRUN%" -ea -cp out org.swelement.core.theme.BrandTheme
if %ERRORLEVEL% NEQ 0 ( echo BrandTheme self-check FAILED & exit /b 1 )
echo --- Density self-check ---
"%JRUN%" -ea -cp out org.swelement.core.theme.Density
if %ERRORLEVEL% NEQ 0 ( echo Density self-check FAILED & exit /b 1 )
echo --- AstCommandPalette self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstCommandPalette
if %ERRORLEVEL% NEQ 0 ( echo AstCommandPalette self-check FAILED & exit /b 1 )
echo --- MiniJson self-check ---
"%JRUN%" -ea -cp out org.swelement.framework.util.MiniJson
if %ERRORLEVEL% NEQ 0 ( echo MiniJson self-check FAILED & exit /b 1 )
echo --- DynamicFormSchema self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.DynamicFormSchema
if %ERRORLEVEL% NEQ 0 ( echo DynamicFormSchema self-check FAILED & exit /b 1 )
echo --- AstColorPicker self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstColorPicker
if %ERRORLEVEL% NEQ 0 ( echo AstColorPicker self-check FAILED & exit /b 1 )
echo --- AstBindings self-check ---
"%JRUN%" -ea -cp out org.swelement.framework.util.AstBindings
if %ERRORLEVEL% NEQ 0 ( echo AstBindings self-check FAILED & exit /b 1 )
echo --- ThemeTokenExporter self-check ---
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTokenExporter
if %ERRORLEVEL% NEQ 0 ( echo ThemeTokenExporter self-check FAILED & exit /b 1 )
echo --- AstImage self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstImage
if %ERRORLEVEL% NEQ 0 ( echo AstImage self-check FAILED & exit /b 1 )
echo --- AstEllipsis self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstEllipsis
if %ERRORLEVEL% NEQ 0 ( echo AstEllipsis self-check FAILED & exit /b 1 )
echo --- ReportExporter self-check ---
"%JRUN%" -ea -cp out org.swelement.framework.util.ReportExporter
if %ERRORLEVEL% NEQ 0 ( echo ReportExporter self-check FAILED & exit /b 1 )
echo --- AstMentions self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstMentions
if %ERRORLEVEL% NEQ 0 ( echo AstMentions self-check FAILED & exit /b 1 )

echo --- AstDrawer self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstDrawer
if %ERRORLEVEL% NEQ 0 ( echo AstDrawer self-check FAILED & exit /b 1 )

echo --- AstEmpty self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstEmpty
if %ERRORLEVEL% NEQ 0 ( echo AstEmpty self-check FAILED & exit /b 1 )

echo --- AstNotification self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstNotification
if %ERRORLEVEL% NEQ 0 ( echo AstNotification self-check FAILED & exit /b 1 )

echo --- AstTimePicker self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstTimePicker
if %ERRORLEVEL% NEQ 0 ( echo AstTimePicker self-check FAILED & exit /b 1 )

echo --- AstTransfer self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstTransfer
if %ERRORLEVEL% NEQ 0 ( echo AstTransfer self-check FAILED & exit /b 1 )

echo --- AstTimeline self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstTimeline
if %ERRORLEVEL% NEQ 0 ( echo AstTimeline self-check FAILED & exit /b 1 )

echo --- AstCalendar self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendar
if %ERRORLEVEL% NEQ 0 ( echo AstCalendar self-check FAILED & exit /b 1 )

echo --- AstCarousel self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstCarousel
if %ERRORLEVEL% NEQ 0 ( echo AstCarousel self-check FAILED & exit /b 1 )

echo --- AstBadge self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstBadge
if %ERRORLEVEL% NEQ 0 ( echo AstBadge self-check FAILED & exit /b 1 )

echo --- AstSwitch self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstSwitch
if %ERRORLEVEL% NEQ 0 ( echo AstSwitch self-check FAILED & exit /b 1 )

echo --- AstRadio self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstRadio
if %ERRORLEVEL% NEQ 0 ( echo AstRadio self-check FAILED & exit /b 1 )

echo --- AstCheckbox self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstCheckbox
if %ERRORLEVEL% NEQ 0 ( echo AstCheckbox self-check FAILED & exit /b 1 )

echo --- AstButton self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstButton
if %ERRORLEVEL% NEQ 0 ( echo AstButton self-check FAILED & exit /b 1 )

echo --- LinearScale self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.LinearScale
if %ERRORLEVEL% NEQ 0 ( echo LinearScale self-check FAILED & exit /b 1 )

echo --- CategoryScale self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.CategoryScale
if %ERRORLEVEL% NEQ 0 ( echo CategoryScale self-check FAILED & exit /b 1 )

echo --- ChartData self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.ChartData
if %ERRORLEVEL% NEQ 0 ( echo ChartData self-check FAILED & exit /b 1 )

echo --- Series self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.Series
if %ERRORLEVEL% NEQ 0 ( echo Series self-check FAILED & exit /b 1 )

echo --- ChartPalette self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.ChartPalette
if %ERRORLEVEL% NEQ 0 ( echo ChartPalette self-check FAILED & exit /b 1 )

echo --- SpcStatistics self-check（P1-D②）---
"%JRUN%" -ea -cp out org.swelement.chart.SpcStatistics
if %ERRORLEVEL% NEQ 0 ( echo SpcStatistics self-check FAILED & exit /b 1 )

echo --- AstChart base self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstChart
if %ERRORLEVEL% NEQ 0 ( echo AstChart self-check FAILED & exit /b 1 )

echo --- AstBarChart/AstLineChart/AstPieChart/AstSparkline/AstStatistic self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstBarChart
if %ERRORLEVEL% NEQ 0 ( echo AstBarChart self-check FAILED & exit /b 1 )
"%JRUN%" -ea -cp out org.swelement.ui.AstLineChart
if %ERRORLEVEL% NEQ 0 ( echo AstLineChart self-check FAILED & exit /b 1 )
"%JRUN%" -ea -cp out org.swelement.ui.AstPieChart
if %ERRORLEVEL% NEQ 0 ( echo AstPieChart self-check FAILED & exit /b 1 )
"%JRUN%" -ea -cp out org.swelement.ui.AstSparkline
if %ERRORLEVEL% NEQ 0 ( echo AstSparkline self-check FAILED & exit /b 1 )
"%JRUN%" -ea -cp out org.swelement.ui.AstStatistic
if %ERRORLEVEL% NEQ 0 ( echo AstStatistic self-check FAILED & exit /b 1 )

echo --- AstControlChart self-check（P1-D③）---
"%JRUN%" -ea -cp out org.swelement.ui.AstControlChart
if %ERRORLEVEL% NEQ 0 ( echo AstControlChart self-check FAILED & exit /b 1 )

echo --- PolarCoord self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.PolarCoord
if %ERRORLEVEL% NEQ 0 ( echo PolarCoord self-check FAILED & exit /b 1 )

echo --- XYSeries/XYChartData self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.XYSeries
if %ERRORLEVEL% NEQ 0 ( echo XYSeries self-check FAILED & exit /b 1 )
"%JRUN%" -ea -cp out org.swelement.chart.XYChartData
if %ERRORLEVEL% NEQ 0 ( echo XYChartData self-check FAILED & exit /b 1 )

echo --- AstRadarChart self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstRadarChart
if %ERRORLEVEL% NEQ 0 ( echo AstRadarChart self-check FAILED & exit /b 1 )

echo --- AstScatterChart self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstScatterChart
if %ERRORLEVEL% NEQ 0 ( echo AstScatterChart self-check FAILED & exit /b 1 )

echo --- AstGauge self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstGauge
if %ERRORLEVEL% NEQ 0 ( echo AstGauge self-check FAILED & exit /b 1 )

echo --- AstTable self-check（V2 renderer 注入）---
"%JRUN%" -ea -cp out org.swelement.ui.AstTable
if %ERRORLEVEL% NEQ 0 ( echo AstTable self-check FAILED & exit /b 1 )

echo --- LinearColorScale self-check（V3）---
"%JRUN%" -ea -cp out org.swelement.chart.LinearColorScale
if %ERRORLEVEL% NEQ 0 ( echo LinearColorScale self-check FAILED & exit /b 1 )

echo --- HeatmapData self-check（V3）---
"%JRUN%" -ea -cp out org.swelement.chart.HeatmapData
if %ERRORLEVEL% NEQ 0 ( echo HeatmapData self-check FAILED & exit /b 1 )

echo --- CalendarHeatmapData self-check（V3）---
"%JRUN%" -ea -cp out org.swelement.chart.CalendarHeatmapData
if %ERRORLEVEL% NEQ 0 ( echo CalendarHeatmapData self-check FAILED & exit /b 1 )

echo --- AstHeatmap self-check（V3）---
"%JRUN%" -ea -cp out org.swelement.ui.AstHeatmap
if %ERRORLEVEL% NEQ 0 ( echo AstHeatmap self-check FAILED & exit /b 1 )

echo --- AstCalendarHeatmap self-check（V3）---
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendarHeatmap
if %ERRORLEVEL% NEQ 0 ( echo AstCalendarHeatmap self-check FAILED & exit /b 1 )

echo --- AstFunnel self-check（V3）---
"%JRUN%" -ea -cp out org.swelement.ui.AstFunnel
if %ERRORLEVEL% NEQ 0 ( echo AstFunnel self-check FAILED & exit /b 1 )

echo --- ColorMode self-check（V4）---
"%JRUN%" -ea -cp out org.swelement.chart.ColorMode
if %ERRORLEVEL% NEQ 0 ( echo ColorMode self-check FAILED & exit /b 1 )

echo --- Candle self-check（V4）---
"%JRUN%" -ea -cp out org.swelement.chart.Candle
if %ERRORLEVEL% NEQ 0 ( echo Candle self-check FAILED & exit /b 1 )

echo --- CandleData self-check（V4）---
"%JRUN%" -ea -cp out org.swelement.chart.CandleData
if %ERRORLEVEL% NEQ 0 ( echo CandleData self-check FAILED & exit /b 1 )

echo --- ChartZoom self-check（V4）---
"%JRUN%" -ea -cp out org.swelement.chart.ChartZoom
if %ERRORLEVEL% NEQ 0 ( echo ChartZoom self-check FAILED & exit /b 1 )

echo --- AstCandlestickChart self-check（V4）---
"%JRUN%" -ea -cp out org.swelement.ui.AstCandlestickChart
if %ERRORLEVEL% NEQ 0 ( echo AstCandlestickChart self-check FAILED & exit /b 1 )

echo --- AstBoxPlotChart self-check（V4）---
"%JRUN%" -ea -cp out org.swelement.ui.AstBoxPlotChart
if %ERRORLEVEL% NEQ 0 ( echo AstBoxPlotChart self-check FAILED & exit /b 1 )

echo --- AstWaterfallChart self-check（V4）---
"%JRUN%" -ea -cp out org.swelement.ui.AstWaterfallChart
if %ERRORLEVEL% NEQ 0 ( echo AstWaterfallChart self-check FAILED & exit /b 1 )

echo --- TreemapNode self-check（V5）---
"%JRUN%" -ea -cp out org.swelement.chart.TreemapNode
if %ERRORLEVEL% NEQ 0 ( echo TreemapNode self-check FAILED & exit /b 1 )

echo --- Squarify self-check（V5）---
"%JRUN%" -ea -cp out org.swelement.chart.Squarify
if %ERRORLEVEL% NEQ 0 ( echo Squarify self-check FAILED & exit /b 1 )

echo --- SankeyData self-check（V5）---
"%JRUN%" -ea -cp out org.swelement.chart.SankeyData
if %ERRORLEVEL% NEQ 0 ( echo SankeyData self-check FAILED & exit /b 1 )

echo --- SankeyLayout self-check（V5）---
"%JRUN%" -ea -cp out org.swelement.chart.SankeyLayout
if %ERRORLEVEL% NEQ 0 ( echo SankeyLayout self-check FAILED & exit /b 1 )

echo --- AstTreemap self-check（V5）---
"%JRUN%" -ea -cp out org.swelement.ui.AstTreemap
if %ERRORLEVEL% NEQ 0 ( echo AstTreemap self-check FAILED & exit /b 1 )

echo --- AstSankey self-check（V5）---
"%JRUN%" -ea -cp out org.swelement.ui.AstSankey
if %ERRORLEVEL% NEQ 0 ( echo AstSankey self-check FAILED & exit /b 1 )

echo --- LogColorScale self-check（V6）---
"%JRUN%" -ea -cp out org.swelement.chart.LogColorScale
if %ERRORLEVEL% NEQ 0 ( echo LogColorScale self-check FAILED & exit /b 1 )

echo --- QuantileColorScale self-check（V6）---
"%JRUN%" -ea -cp out org.swelement.chart.QuantileColorScale
if %ERRORLEVEL% NEQ 0 ( echo QuantileColorScale self-check FAILED & exit /b 1 )

echo --- ChartExportUtil self-check（V7）---
"%JRUN%" -ea -cp out org.swelement.framework.util.ChartExportUtil
if %ERRORLEVEL% NEQ 0 ( echo ChartExportUtil self-check FAILED & exit /b 1 )

echo --- WaferMapData self-check（P2-A）---
"%JRUN%" -ea -cp out org.swelement.chart.WaferMapData
if %ERRORLEVEL% NEQ 0 ( echo WaferMapData self-check FAILED & exit /b 1 )

echo --- AstWaferMap self-check（P2-A）---
"%JRUN%" -ea -cp out org.swelement.ui.AstWaferMap
if %ERRORLEVEL% NEQ 0 ( echo AstWaferMap self-check FAILED & exit /b 1 )

echo --- GanttBar self-check（P2-B）---
"%JRUN%" -ea -cp out org.swelement.chart.GanttBar
if %ERRORLEVEL% NEQ 0 ( echo GanttBar self-check FAILED & exit /b 1 )

echo --- GanttData self-check（P2-B）---
"%JRUN%" -ea -cp out org.swelement.chart.GanttData
if %ERRORLEVEL% NEQ 0 ( echo GanttData self-check FAILED & exit /b 1 )

echo --- AstGantt self-check（P2-B）---
"%JRUN%" -ea -cp out org.swelement.ui.AstGantt
if %ERRORLEVEL% NEQ 0 ( echo AstGantt self-check FAILED & exit /b 1 )

echo --- AstParetoChart self-check（P2-C）---
"%JRUN%" -ea -cp out org.swelement.ui.AstParetoChart
if %ERRORLEVEL% NEQ 0 ( echo AstParetoChart self-check FAILED & exit /b 1 )

echo --- AstDescriptions self-check（P2-D）---
"%JRUN%" -ea -cp out org.swelement.ui.AstDescriptions
if %ERRORLEVEL% NEQ 0 ( echo AstDescriptions self-check FAILED & exit /b 1 )

echo --- AstScanField self-check（P2-E）---
"%JRUN%" -ea -cp out org.swelement.ui.AstScanField
if %ERRORLEVEL% NEQ 0 ( echo AstScanField self-check FAILED & exit /b 1 )

echo --- PrintUtil self-check（P2-F）---
"%JRUN%" -ea -cp out org.swelement.framework.util.PrintUtil
if %ERRORLEVEL% NEQ 0 ( echo PrintUtil self-check FAILED & exit /b 1 )

echo --- AstAlarmPanel self-check（P3）---
"%JRUN%" -ea -cp out org.swelement.ui.AstAlarmPanel
if %ERRORLEVEL% NEQ 0 ( echo AstAlarmPanel self-check FAILED & exit /b 1 )

echo --- AstDynamicForm self-check（B3）---
"%JRUN%" -ea -cp out org.swelement.ui.AstDynamicForm
if %ERRORLEVEL% NEQ 0 ( echo AstDynamicForm self-check FAILED & exit /b 1 )

echo --- AstWizard self-check（B3）---
"%JRUN%" -ea -cp out org.swelement.ui.AstWizard
if %ERRORLEVEL% NEQ 0 ( echo AstWizard self-check FAILED & exit /b 1 )

echo --- AstUpload self-check（V2）---
"%JRUN%" -ea -cp out org.swelement.ui.AstUpload
if %ERRORLEVEL% NEQ 0 ( echo AstUpload self-check FAILED & exit /b 1 )

echo --- Docs consistency (snippets / links / commands) ---
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\DocSnippetCheck.java
if %ERRORLEVEL% NEQ 0 ( echo DocSnippetCheck compile FAILED & exit /b 1 )
"%JRUN%" -cp out DocSnippetCheck .
if %ERRORLEVEL% NEQ 0 ( echo Docs consistency FAILED & exit /b 1 )

echo --- CatalogGen catalog sync (docs/generated) ---
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\CatalogGen.java
if %ERRORLEVEL% NEQ 0 ( echo CatalogGen compile FAILED & exit /b 1 )
"%JRUN%" -cp out CatalogGen --verify
if %ERRORLEVEL% NEQ 0 ( echo CatalogGen verify FAILED & exit /b 1 )

echo --- Sample code signature check ---
"%JRUN%" -cp out org.swelement.demo.SampleCodeCheck
if %ERRORLEVEL% NEQ 0 ( echo SampleCodeCheck FAILED & exit /b 1 )
