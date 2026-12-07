@echo off
setlocal enabledelayedexpansion
rem ---- JDK 8 toolchain (shared locator: JAVA8_HOME -> JAVA8 -> JAVA_HOME -> Program Files -> PATH) ----
call "%~dp0tools\jdk8.bat"

rem 失败重试一次：:chk 子例程（Wave5 ①，flake 类 UI 探针全覆盖；异形行暂不重试——文件扫描/工具项未观测到 flake）
rem ---- W8-T2 计数口径：[n/T] 编号段=真实自检数（每编号恰一条 TOTAL+=1），
rem      -version 探测与 javac 编译行是前置步骤（不编号不计数）；tools/run-checks.py
rem      parse_bat_commands() 与本口径同源——双入口尾行 ALL 225 CHECKS PASSED 同数 ----

echo ========================================
echo   Swing Element UI - Self-Check Suite
echo ========================================
echo.

set FAILED=0
set TOTAL=0

echo Checking Java runtime...
"%JRUN%" -version >nul 2>nul || (echo ERROR: java not found & exit /b 1)

echo [1/225] Checking Easing...
call :chk org.swelement.core.Easing
set /a TOTAL+=1

echo [2/225] Checking AnimationClock...
call :chk org.swelement.core.AnimationClock
set /a TOTAL+=1


echo [3/225] Checking AstTriStateCheckBox...
call :chk org.swelement.ui.AstTriStateCheckBox
set /a TOTAL+=1

echo [4/225] Checking AstProgressOverlay...
call :chk org.swelement.ui.AstProgressOverlay
set /a TOTAL+=1

echo [5/225] Checking AstCircularProgress...
call :chk org.swelement.ui.AstCircularProgress
set /a TOTAL+=1

echo [6/225] Checking AstRichTooltip...
call :chk org.swelement.ui.AstRichTooltip
set /a TOTAL+=1



echo [7/225] Checking ElementDarkTheme...
call :chk org.swelement.core.theme.ElementDarkTheme
set /a TOTAL+=1

echo [8/225] Checking PopupShadow...
call :chk org.swelement.core.PopupShadow
set /a TOTAL+=1

echo [9/225] Checking Animator...
call :chk org.swelement.core.Animator
set /a TOTAL+=1

echo [10/225] Checking ElementTheme...
call :chk org.swelement.core.ElementTheme
set /a TOTAL+=1

echo [11/225] Checking ThemeManager...
call :chk org.swelement.core.theme.ThemeManager
set /a TOTAL+=1

echo [12/225] Checking ThemeTransition...
call :chk org.swelement.core.theme.ThemeTransition
set /a TOTAL+=1

echo [13/225] Checking ElementLightTheme...
call :chk org.swelement.core.theme.ElementLightTheme
set /a TOTAL+=1

echo [14/225] Checking AnimationManager...
call :chk org.swelement.core.AnimationManager
set /a TOTAL+=1

echo [15/225] Checking SelfCheckBase...
call :chk org.swelement.core.SelfCheckBase
set /a TOTAL+=1

echo [16/225] Checking PaintingHelper...
call :chk org.swelement.framework.util.PaintingHelper
set /a TOTAL+=1

echo [17/225] Checking Debouncer...
call :chk org.swelement.framework.util.Debouncer
set /a TOTAL+=1

echo [18/225] Checking Throttler...
call :chk org.swelement.framework.util.Throttler
set /a TOTAL+=1

echo [19/225] Checking AsyncTasks...
call :chk org.swelement.framework.AsyncTasks
set /a TOTAL+=1

echo [20/225] Checking TableExportUtil...
call :chk org.swelement.framework.util.TableExportUtil
set /a TOTAL+=1

echo [21/225] Checking AstContextMenu...
call :chk org.swelement.ui.AstContextMenu
set /a TOTAL+=1

echo [22/225] Checking AstMessages...
call :chk org.swelement.framework.util.AstMessages
set /a TOTAL+=1
echo [23/225] Checking HoverRelay...
call :chk org.swelement.framework.HoverRelay
set /a TOTAL+=1
echo [24/225] Checking PinyinTable...
call :chk org.swelement.framework.util.PinyinTable
set /a TOTAL+=1

echo [25/225] Checking AstAbstractComponent...
call :chk org.swelement.framework.AstAbstractComponent
set /a TOTAL+=1


echo [26/225] Checking AstCloseButton...
call :chk org.swelement.ui.AstCloseButton
set /a TOTAL+=1

echo [27/225] Checking AstTag...
call :chk org.swelement.ui.AstTag
set /a TOTAL+=1

echo [28/225] Checking AstAlert...
call :chk org.swelement.ui.AstAlert
set /a TOTAL+=1

echo [29/225] Checking AstSwitch...
call :chk org.swelement.ui.AstSwitch
set /a TOTAL+=1

echo [30/225] Checking AstRadio...
call :chk org.swelement.ui.AstRadio
set /a TOTAL+=1

echo [31/225] Checking AstCheckbox...
call :chk org.swelement.ui.AstCheckbox
set /a TOTAL+=1

echo [32/225] Checking AstButton...
call :chk org.swelement.ui.AstButton
set /a TOTAL+=1

echo [33/225] Checking AstTextArea...
call :chk org.swelement.ui.AstTextArea
set /a TOTAL+=1

echo [34/225] Checking AstInput...
call :chk org.swelement.ui.AstInput
set /a TOTAL+=1

echo [35/225] Checking AstInputNumber...
call :chk org.swelement.ui.AstInputNumber
set /a TOTAL+=1

echo [36/225] Checking AstSelect...
call :chk org.swelement.ui.AstSelect
set /a TOTAL+=1

echo [37/225] Checking AstDatePicker...
call :chk org.swelement.ui.AstDatePicker
set /a TOTAL+=1

echo [38/225] Checking AstSteps...
call :chk org.swelement.ui.AstSteps
set /a TOTAL+=1

echo [39/225] Checking AstBreadcrumb...
call :chk org.swelement.ui.AstBreadcrumb
set /a TOTAL+=1

echo [40/225] Checking AstTabs...
call :chk org.swelement.ui.AstTabs
set /a TOTAL+=1

echo [41/225] Checking AstPagination...
call :chk org.swelement.ui.AstPagination
set /a TOTAL+=1

echo [42/225] Checking AstCollapse...
call :chk org.swelement.ui.AstCollapse
set /a TOTAL+=1

echo [43/225] Checking AstLoading...
call :chk org.swelement.ui.AstLoading
set /a TOTAL+=1

echo [44/225] Checking AstTooltip...
call :chk org.swelement.ui.AstTooltip
set /a TOTAL+=1

echo [45/225] Checking AstPopover...
call :chk org.swelement.ui.AstPopover
set /a TOTAL+=1

echo [46/225] Checking AstMessage...
call :chk org.swelement.ui.AstMessage
set /a TOTAL+=1

echo [47/225] Checking AstDialog...
call :chk org.swelement.ui.AstDialog
set /a TOTAL+=1

echo [48/225] Checking AstIcon...
call :chk org.swelement.ui.AstIcon
set /a TOTAL+=1

echo [49/225] Checking AstAvatar...
call :chk org.swelement.ui.AstAvatar
set /a TOTAL+=1

echo [50/225] Checking AstBadge...
call :chk org.swelement.ui.AstBadge
set /a TOTAL+=1

echo [51/225] Checking AstProgress...
call :chk org.swelement.ui.AstProgress
set /a TOTAL+=1

echo [52/225] Checking AstDivider...
call :chk org.swelement.ui.AstDivider
set /a TOTAL+=1

echo [53/225] Checking AstTimeline...
call :chk org.swelement.ui.AstTimeline
set /a TOTAL+=1

echo [54/225] Checking AstCard...
call :chk org.swelement.ui.AstCard
set /a TOTAL+=1

echo [55/225] Checking AstCalendar...
call :chk org.swelement.ui.AstCalendar
set /a TOTAL+=1

echo [56/225] Checking AstCarousel...
call :chk org.swelement.ui.AstCarousel
set /a TOTAL+=1

echo [57/225] Checking AstTree...
call :chk org.swelement.ui.AstTree
set /a TOTAL+=1

echo [58/225] Checking AstTable...
call :chk org.swelement.ui.AstTable
set /a TOTAL+=1

echo [59/225] Checking AstContainer...
call :chk org.swelement.ui.AstContainer
set /a TOTAL+=1

echo [60/225] Checking AstSlider...
call :chk org.swelement.ui.AstSlider
set /a TOTAL+=1

echo [61/225] Checking AstRate...
call :chk org.swelement.ui.AstRate
set /a TOTAL+=1

echo [62/225] Checking AstMenu...
call :chk org.swelement.ui.AstMenu
set /a TOTAL+=1

echo [63/225] Checking AstPageHeader...
call :chk org.swelement.ui.AstPageHeader
set /a TOTAL+=1

echo [64/225] Checking AstForm...
call :chk org.swelement.ui.AstForm
set /a TOTAL+=1

echo [65/225] Checking AstDropdown...
call :chk org.swelement.ui.AstDropdown
set /a TOTAL+=1

echo [66/225] Checking AstTimePicker...
call :chk org.swelement.ui.AstTimePicker
set /a TOTAL+=1

echo [67/225] Checking AstCascader...
call :chk org.swelement.ui.AstCascader
set /a TOTAL+=1

echo [68/225] Checking AstTransfer...
call :chk org.swelement.ui.AstTransfer
set /a TOTAL+=1

echo [69/225] Checking AstMessageBox...
call :chk org.swelement.ui.AstMessageBox
set /a TOTAL+=1

echo [70/225] Checking AstDrawer...
call :chk org.swelement.ui.AstDrawer
set /a TOTAL+=1

echo [71/225] Checking AstEmpty...
call :chk org.swelement.ui.AstEmpty
set /a TOTAL+=1

echo [72/225] Checking AstNotification...
call :chk org.swelement.ui.AstNotification
set /a TOTAL+=1

echo [73/225] Checking AstSegmented...
call :chk org.swelement.ui.AstSegmented
set /a TOTAL+=1

echo [74/225] Checking AstSplitButton...
call :chk org.swelement.ui.AstSplitButton
set /a TOTAL+=1

echo [75/225] Checking AstFloatField...
call :chk org.swelement.ui.AstFloatField
set /a TOTAL+=1

echo [76/225] Checking AstStyledLabel...
call :chk org.swelement.ui.AstStyledLabel
set /a TOTAL+=1

echo [77/225] Checking AstAutoComplete...
call :chk org.swelement.ui.AstAutoComplete
set /a TOTAL+=1


echo [78/225] Checking ComponentShowcase...
"%JRUN%" -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck || set /a FAILED+=1
set /a TOTAL+=1


echo [79/225] Checking LinearScale...
call :chk org.swelement.chart.LinearScale
set /a TOTAL+=1

echo [80/225] Checking CategoryScale...
call :chk org.swelement.chart.CategoryScale
set /a TOTAL+=1

echo [81/225] Checking Series...
call :chk org.swelement.chart.Series
set /a TOTAL+=1

echo [82/225] Checking ChartData...
call :chk org.swelement.chart.ChartData
set /a TOTAL+=1

echo [83/225] Checking ChartPalette...
call :chk org.swelement.chart.ChartPalette
set /a TOTAL+=1

echo [84/225] Checking SpcStatistics...
call :chk org.swelement.chart.SpcStatistics
set /a TOTAL+=1

echo [85/225] Checking AstChart...
call :chk org.swelement.ui.AstChart
set /a TOTAL+=1

echo [86/225] Checking AstBarChart...
call :chk org.swelement.ui.AstBarChart
set /a TOTAL+=1

echo [87/225] Checking AstLineChart...
call :chk org.swelement.ui.AstLineChart
set /a TOTAL+=1

echo [88/225] Checking AstControlChart...
call :chk org.swelement.ui.AstControlChart
set /a TOTAL+=1

echo [89/225] Checking AstPieChart...
call :chk org.swelement.ui.AstPieChart
set /a TOTAL+=1

echo [90/225] Checking AstSparkline...
call :chk org.swelement.ui.AstSparkline
set /a TOTAL+=1

echo [91/225] Checking AstStatistic...
call :chk org.swelement.ui.AstStatistic
set /a TOTAL+=1

echo Compiling DocSnippetCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\DocSnippetCheck.java >nul 2>nul

echo [92/225] Checking docs consistency (snippets / links / commands)...
"%JRUN%" -cp out DocSnippetCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo Compiling VersionCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\VersionCheck.java >nul 2>nul
echo [93/225] Checking version consistency (pom / README / CHANGELOG / scm tag)...
"%JRUN%" -cp out VersionCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [94/225] Checking PolarCoord...
call :chk org.swelement.chart.PolarCoord
set /a TOTAL+=1

echo [95/225] Checking XYSeries...
call :chk org.swelement.chart.XYSeries
set /a TOTAL+=1

echo [96/225] Checking XYChartData...
call :chk org.swelement.chart.XYChartData
set /a TOTAL+=1

echo [97/225] Checking AstRadarChart...
call :chk org.swelement.ui.AstRadarChart
set /a TOTAL+=1

echo [98/225] Checking AstScatterChart...
call :chk org.swelement.ui.AstScatterChart
set /a TOTAL+=1

echo [99/225] Checking AstGauge...
call :chk org.swelement.ui.AstGauge
set /a TOTAL+=1

echo [100/225] Checking AstBulletChart (batch 33)...
call :chk org.swelement.ui.AstBulletChart
set /a TOTAL+=1

echo [101/225] Checking LinearColorScale...
call :chk org.swelement.chart.LinearColorScale
set /a TOTAL+=1

echo [102/225] Checking HeatmapData...
call :chk org.swelement.chart.HeatmapData
set /a TOTAL+=1

echo [103/225] Checking CalendarHeatmapData...
call :chk org.swelement.chart.CalendarHeatmapData
set /a TOTAL+=1

echo [104/225] Checking AstHeatmap...
call :chk org.swelement.ui.AstHeatmap
set /a TOTAL+=1

echo [105/225] Checking AstCalendarHeatmap...
call :chk org.swelement.ui.AstCalendarHeatmap
set /a TOTAL+=1

echo [106/225] Checking AstFunnel...
call :chk org.swelement.ui.AstFunnel
set /a TOTAL+=1

echo [107/225] Checking ColorMode...
call :chk org.swelement.chart.ColorMode
set /a TOTAL+=1

echo [108/225] Checking Candle...
call :chk org.swelement.chart.Candle
set /a TOTAL+=1

echo [109/225] Checking CandleData...
call :chk org.swelement.chart.CandleData
set /a TOTAL+=1

echo [110/225] Checking ChartZoom...
call :chk org.swelement.chart.ChartZoom
set /a TOTAL+=1

echo [111/225] Checking AstCandlestickChart...
call :chk org.swelement.ui.AstCandlestickChart
set /a TOTAL+=1

echo [112/225] Checking AstBoxPlotChart...
call :chk org.swelement.ui.AstBoxPlotChart
set /a TOTAL+=1

echo [113/225] Checking AstWaterfallChart...
call :chk org.swelement.ui.AstWaterfallChart
set /a TOTAL+=1

echo [114/225] Checking TreemapNode...
call :chk org.swelement.chart.TreemapNode
set /a TOTAL+=1

echo [115/225] Checking Squarify...
call :chk org.swelement.chart.Squarify
set /a TOTAL+=1

echo [116/225] Checking SankeyData...
call :chk org.swelement.chart.SankeyData
set /a TOTAL+=1

echo [117/225] Checking SankeyLayout...
call :chk org.swelement.chart.SankeyLayout
set /a TOTAL+=1

echo [118/225] Checking AstTreemap...
call :chk org.swelement.ui.AstTreemap
set /a TOTAL+=1

echo [119/225] Checking AstSankey...
call :chk org.swelement.ui.AstSankey
set /a TOTAL+=1

echo [120/225] Checking LogColorScale...
call :chk org.swelement.chart.LogColorScale
set /a TOTAL+=1

echo [121/225] Checking QuantileColorScale...
call :chk org.swelement.chart.QuantileColorScale
set /a TOTAL+=1

echo [122/225] Checking ChartExportUtil...
call :chk org.swelement.framework.util.ChartExportUtil
set /a TOTAL+=1

echo [123/225] Checking Space...
call :chk org.swelement.core.theme.Space
set /a TOTAL+=1

echo [124/225] Checking SizeTier...
call :chk org.swelement.core.theme.SizeTier
set /a TOTAL+=1

echo [125/225] Checking AstSpace...
call :chk org.swelement.ui.AstSpace
set /a TOTAL+=1

echo [126/225] Checking AstRow...
call :chk org.swelement.ui.AstRow
set /a TOTAL+=1

echo [127/225] Checking AstColumn...
call :chk org.swelement.ui.AstColumn
set /a TOTAL+=1

echo [128/225] Checking AstPanel...
call :chk org.swelement.ui.AstPanel
set /a TOTAL+=1

echo [129/225] Checking AstSection...
call :chk org.swelement.ui.AstSection
set /a TOTAL+=1

echo [130/225] Checking AstGrid...
call :chk org.swelement.ui.AstGrid
set /a TOTAL+=1

echo [131/225] Checking AstListPage...
call :chk org.swelement.ui.AstListPage
set /a TOTAL+=1

echo [132/225] Checking AstSplit...
call :chk org.swelement.ui.AstSplit
set /a TOTAL+=1

echo [133/225] Checking WaferMapData...
call :chk org.swelement.chart.WaferMapData
set /a TOTAL+=1

echo [134/225] Checking AstWaferMap...
call :chk org.swelement.ui.AstWaferMap
set /a TOTAL+=1

echo [135/225] Checking GanttBar (P2-B)...
call :chk org.swelement.chart.GanttBar
set /a TOTAL+=1

echo [136/225] Checking GanttData (P2-B)...
call :chk org.swelement.chart.GanttData
set /a TOTAL+=1

echo [137/225] Checking AstGantt (P2-B)...
call :chk org.swelement.ui.AstGantt
set /a TOTAL+=1

echo [138/225] Checking AstParetoChart (P2-C)...
call :chk org.swelement.ui.AstParetoChart
set /a TOTAL+=1

echo [139/225] Checking AstDescriptions (P2-D)...
call :chk org.swelement.ui.AstDescriptions
set /a TOTAL+=1

echo [140/225] Checking AstScanField (P2-E)...
call :chk org.swelement.ui.AstScanField
set /a TOTAL+=1
echo [141/225] Checking AstBarcode (batch 26)...
call :chk org.swelement.ui.AstBarcode
set /a TOTAL+=1
echo [142/225] Checking AstQrCode (batch 27)...
call :chk org.swelement.ui.AstQrCode
set /a TOTAL+=1

echo [143/225] Checking AstWatermark (batch 32)...
call :chk org.swelement.ui.AstWatermark
set /a TOTAL+=1

echo [144/225] Checking AstTour (batch 39)...
call :chk org.swelement.ui.AstTour
set /a TOTAL+=1

echo [145/225] Checking AstResult (batch 45)...
call :chk org.swelement.ui.AstResult
set /a TOTAL+=1

echo [146/225] Checking AstFloatButton (batch 46)...
call :chk org.swelement.ui.AstFloatButton
set /a TOTAL+=1

echo [147/225] Checking AstAnchor (batch 48)...
call :chk org.swelement.ui.AstAnchor
set /a TOTAL+=1

echo [148/225] Checking AstAffix (batch 51)...
call :chk org.swelement.ui.AstAffix
set /a TOTAL+=1

echo [149/225] Checking AstAvatarGroup (batch 52)...
call :chk org.swelement.ui.AstAvatarGroup
set /a TOTAL+=1

echo [150/225] Checking PrintUtil (P2-F)...
call :chk org.swelement.framework.util.PrintUtil
set /a TOTAL+=1

echo [151/225] Checking AstAlarmPanel (P3)...
call :chk org.swelement.ui.AstAlarmPanel
set /a TOTAL+=1

echo [152/225] Checking AstDynamicForm (B3)...
call :chk org.swelement.ui.AstDynamicForm
set /a TOTAL+=1

echo [153/225] Checking AstWizard (B3)...
call :chk org.swelement.ui.AstWizard
set /a TOTAL+=1


echo [154/225] Checking AstUpload (V2 Upload)...
call :chk org.swelement.ui.AstUpload
set /a TOTAL+=1

echo [155/225] Checking AstTableCore (table core)...
call :chk org.swelement.ui.AstTableCore
set /a TOTAL+=1

echo [156/225] Checking AstTableModel...
call :chk org.swelement.ui.AstTableModel
set /a TOTAL+=1

echo [157/225] Checking AstTableBridgeModel...
call :chk org.swelement.ui.AstTableBridgeModel
set /a TOTAL+=1

echo [158/225] Checking BoxPlotData...
call :chk org.swelement.chart.BoxPlotData
set /a TOTAL+=1

echo [159/225] Checking AstRichTooltipManager...
call :chk org.swelement.ui.AstRichTooltipManager
set /a TOTAL+=1

echo Compiling CompositeBoundaryCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\CompositeBoundaryCheck.java >nul 2>nul

echo [160/225] Checking AstFormDialog (composite)...
call :chk org.swelement.composite.AstFormDialog
set /a TOTAL+=1

echo [161/225] Checking AstCrudPage (composite)...
call :chk org.swelement.composite.AstCrudPage
set /a TOTAL+=1

echo [162/225] Checking composite boundary (CompositeBoundaryCheck)...
"%JRUN%" -cp out CompositeBoundaryCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [163/225] Checking AstKpiBoard (composite)...
call :chk org.swelement.composite.AstKpiBoard
set /a TOTAL+=1

echo [164/225] Checking AstMasterDetailView (composite)...
call :chk org.swelement.composite.AstMasterDetailView
set /a TOTAL+=1

echo [165/225] Checking AstSpcAnalysisPage (composite)...
call :chk org.swelement.composite.AstSpcAnalysisPage
set /a TOTAL+=1

echo [166/225] Checking AstDeviceMonitorView (composite)...
call :chk org.swelement.composite.AstDeviceMonitorView
set /a TOTAL+=1
echo [167/225] Checking AstWorkOrderReportPage (composite)...
call :chk org.swelement.composite.AstWorkOrderReportPage
set /a TOTAL+=1

echo [168/225] Checking AstBomExplorerView (composite)...
call :chk org.swelement.composite.AstBomExplorerView
set /a TOTAL+=1

echo [169/225] Checking AstTraceabilityView (composite)...
call :chk org.swelement.composite.AstTraceabilityView
set /a TOTAL+=1

rem ---- 2026-10-04 清单补全：动态发现（tools/run-checks.py --discover）检出的
rem      漏项 4 个 + main 式辅助校验 3 个。此后新增组件自检建议先跑 --discover 核对。 ----
echo [170/225] Checking DataLoader (composite, discover)...
call :chk org.swelement.composite.DataLoader
set /a TOTAL+=1

echo [171/225] Checking GlassPane (discover)...
call :chk org.swelement.core.GlassPane
set /a TOTAL+=1

echo [172/225] Checking PopupPositioner (discover)...
call :chk org.swelement.core.PopupPositioner
set /a TOTAL+=1

echo [173/225] Checking AnimatedPopup (discover)...
call :chk org.swelement.core.AnimatedPopup
set /a TOTAL+=1

echo [174/225] Checking AstFilterBar (composite)...
call :chk org.swelement.composite.AstFilterBar
set /a TOTAL+=1

echo [175/225] Checking ShowcaseSections (demo matrix)...
call :chk org.swelement.demo.ShowcaseSections
set /a TOTAL+=1

echo [176/225] Checking AstSkeleton (new component)...
call :chk org.swelement.ui.AstSkeleton
set /a TOTAL+=1

echo [177/225] Checking AstSearchInput (new component)...
call :chk org.swelement.ui.AstSearchInput
set /a TOTAL+=1

echo [178/225] Checking AstTreeSelect (new component)...
call :chk org.swelement.ui.AstTreeSelect
set /a TOTAL+=1
echo.
echo [179/225] Checking SampleCodeCheck (sample-code drift gate)...
"%JRUN%" -cp out org.swelement.demo.SampleCodeCheck || set /a FAILED+=1
set /a TOTAL+=1

echo [180/225] Checking AstShellPage (composite)...
call :chk org.swelement.composite.AstShellPage
set /a TOTAL+=1

echo [181/225] Checking AstFormList (composite)...
call :chk org.swelement.composite.AstFormList
set /a TOTAL+=1

echo [182/225] Checking AstFormDrawer (composite)...
call :chk org.swelement.composite.AstFormDrawer
set /a TOTAL+=1

echo [183/225] Checking AstRecordList (composite)...
call :chk org.swelement.composite.AstRecordList
set /a TOTAL+=1

echo [184/225] Checking AstSectionCard (composite)...
call :chk org.swelement.composite.AstSectionCard
set /a TOTAL+=1

echo [185/225] Checking AstDescCard (composite)...
call :chk org.swelement.composite.AstDescCard
set /a TOTAL+=1

echo [186/225] Checking AstApprovalView (composite)...
call :chk org.swelement.composite.AstApprovalView
set /a TOTAL+=1

echo [187/225] Checking AstAndonBoard (composite)...
call :chk org.swelement.composite.AstAndonBoard
set /a TOTAL+=1

echo [188/225] Checking AstHandoverLog (composite)...
call :chk org.swelement.composite.AstHandoverLog
set /a TOTAL+=1

echo [189/225] Checking AstIqcCard (composite)...
call :chk org.swelement.composite.AstIqcCard
set /a TOTAL+=1

echo [190/225] Checking AstScheduleBoard (composite)...
call :chk org.swelement.composite.AstScheduleBoard
set /a TOTAL+=1

echo [191/225] Checking AstChecklistCard (composite)...
call :chk org.swelement.composite.AstChecklistCard
set /a TOTAL+=1

echo [192/225] Checking AstToolLifeView (composite)...
call :chk org.swelement.composite.AstToolLifeView
set /a TOTAL+=1
echo [193/225] Checking KeyboardInputSource (a11y)...
call :chk org.swelement.core.KeyboardInputSource
set /a TOTAL+=1
echo [194/225] Checking ModalFocusTrap (a11y)...
call :chk org.swelement.core.ModalFocusTrap
set /a TOTAL+=1
echo [195/225] Checking KeyboardNavSupport (framework)...
call :chk org.swelement.framework.util.KeyboardNavSupport
set /a TOTAL+=1
echo [196/225] Checking AstPopconfirm (W1-1)...
call :chk org.swelement.ui.AstPopconfirm
set /a TOTAL+=1
echo [197/225] Checking AwaitUtil (W0-3)...
call :chk org.swelement.framework.util.AwaitUtil
set /a TOTAL+=1
echo [198/225] Checking AstBacktop (W1-3)...
call :chk org.swelement.ui.AstBacktop
set /a TOTAL+=1
echo [199/225] Checking BrandTheme (W3-1)...
call :chk org.swelement.core.theme.BrandTheme
set /a TOTAL+=1
echo [200/225] Checking Density (W3-2)...
call :chk org.swelement.core.theme.Density
set /a TOTAL+=1
echo [201/225] Checking AstCommandPalette (W4-1)...
call :chk org.swelement.ui.AstCommandPalette
set /a TOTAL+=1
echo [202/225] Checking MiniJson (W4-2)...
call :chk org.swelement.framework.util.MiniJson
set /a TOTAL+=1
echo [203/225] Checking DynamicFormSchema (W4-2)...
call :chk org.swelement.ui.DynamicFormSchema
set /a TOTAL+=1
echo [204/225] Checking AstColorPicker (W4-3)...
call :chk org.swelement.ui.AstColorPicker
set /a TOTAL+=1
echo [205/225] Checking AstBindings (A3)...
call :chk org.swelement.framework.util.AstBindings
set /a TOTAL+=1
echo [206/225] Checking ThemeTokenExporter (N5)...
call :chk org.swelement.core.theme.ThemeTokenExporter
set /a TOTAL+=1
echo [207/225] Checking AstImage (F6)...
call :chk org.swelement.ui.AstImage
set /a TOTAL+=1
echo [208/225] Checking AstEllipsis (F6)...
call :chk org.swelement.ui.AstEllipsis
set /a TOTAL+=1
echo [209/225] Checking ReportExporter (N4)...
call :chk org.swelement.framework.util.ReportExporter
set /a TOTAL+=1
echo [210/225] Checking AstMentions (F8)...
call :chk org.swelement.ui.AstMentions
set /a TOTAL+=1
echo [211/225] CatalogGen --verify（docs/generated 与源同步）
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\CatalogGen.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -cp out CatalogGen --verify || set /a FAILED+=1
set /a TOTAL+=1
echo [212/225] CatalogGen selfCheck
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\CatalogGen.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out CatalogGen --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [213/225] UiVerifyTool selfCheck（agent 组件自检子进程，~10s 属正常）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\agent\UiVerifyTool.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.agent.UiVerifyTool --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [214/225] UiRenderTool selfCheck（L1+L3 渲染+快照+输出白名单）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\agent\CatalogRef.java src\org\swelement\agent\UiRenderTool.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.agent.UiRenderTool --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [215/225] CatalogTool selfCheck（组件目录查询）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\agent\CatalogRef.java src\org\swelement\agent\CatalogTool.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.agent.CatalogTool --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [216/225] ThemeTool selfCheck（主题/对比度预检）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\agent\ThemeTool.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.agent.ThemeTool --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [217/225] McpServer selfCheck（stdio MCP server，9 工具映射四件套）
if not exist mcp-server\classes mkdir mcp-server\classes
"%JAVAC%" -encoding UTF-8 -cp out -d mcp-server\classes mcp-server\src\org\swelement\mcp\McpServer.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp "out;mcp-server\classes" org.swelement.mcp.McpServer --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [218/225] PageSchema selfCheck（封闭词汇表页面 schema 校验与错误回喂）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\composite\PageSchema.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.composite.PageSchema --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [219/225] SchemaRunner selfCheck（schema 直出窗口与离屏 PNG 双模式）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\agent\SchemaRunner.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.agent.SchemaRunner --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [220/225] ImpactTool selfCheck（import 静态扫描影响面反查）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\agent\ImpactTool.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.agent.ImpactTool --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [221/225] AstScrollBarUI selfCheck（主题化滚动条 UI · B4 反馈修复）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\ui\AstScrollBarUI.java >nul 2>nul || set /a FAILED+=1
call :chk org.swelement.ui.AstScrollBarUI
set /a TOTAL+=1
echo [222/225] AstTypewriter selfCheck（流式打字机文本 · AI 组件族 B1）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\ui\AstTypewriter.java >nul 2>nul || set /a FAILED+=1
call :chk org.swelement.ui.AstTypewriter
set /a TOTAL+=1
echo [223/225] AstMarkdown selfCheck（零依赖 markdown 渲染 · AI 组件族 B2）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\ui\AstMarkdown.java >nul 2>nul || set /a FAILED+=1
call :chk org.swelement.ui.AstMarkdown
set /a TOTAL+=1

echo [224/225] AstChatList selfCheck（聊天气泡列表 · AI 组件族 B3）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\ui\AstChatList.java >nul 2>nul || set /a FAILED+=1
call :chk org.swelement.ui.AstChatList
set /a TOTAL+=1

echo [225/225] AstModelStatus selfCheck（模型推理状态指示器 · AI 组件族 B4）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\ui\AstModelStatus.java >nul 2>nul || set /a FAILED+=1
call :chk org.swelement.ui.AstModelStatus
set /a TOTAL+=1
echo.
echo ========================================
if %FAILED%==0 (
    echo   ALL %TOTAL% CHECKS PASSED
) else (
    echo   %FAILED% of %TOTAL% CHECKS FAILED
)
echo ========================================
if %FAILED%==0 exit /b 0
exit /b 1

rem ---- :chk 子例程：统一模式自检失败重试一次（Wave5 ①，对齐 tools/run-checks.py run_one）----
:chk
"%JRUN%" -ea -cp out %1 || goto :chkretry
goto :eof
:chkretry
echo   ^>^> RETRY %1 (first attempt failed, retrying once)
"%JRUN%" -ea -cp out %1 || set /a FAILED+=1
goto :eof
