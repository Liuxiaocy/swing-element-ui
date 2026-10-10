@echo off
setlocal enabledelayedexpansion
rem ---- Use Java 8 if available (target JDK 1.8) ----
set "JAVA8=C:\Program Files\Java\jdk1.8.0_311"
set "JAVAC=javac"
set "JRUN=java"
if exist "%JAVA8%\bin\javac.exe" (
  set "JAVAC=%JAVA8%\bin\javac.exe"
  set "JRUN=%JAVA8%\bin\java.exe"
) else (
  echo WARN: 未找到 JDK 1.8，回退使用 PATH 上的 javac/java
)

echo ========================================
echo   Swing Element UI - Self-Check Suite
echo ========================================
echo.

set FAILED=0
set TOTAL=0

echo [1/187] Checking Java runtime...
"%JRUN%" -version >nul 2>nul || (echo ERROR: java not found & exit /b 1)
set /a TOTAL+=1

echo [2/187] Checking Easing...
"%JRUN%" -ea -cp out org.swelement.core.Easing || set /a FAILED+=1
set /a TOTAL+=1

echo [3/187] Checking AnimationClock...
"%JRUN%" -ea -cp out org.swelement.core.AnimationClock || set /a FAILED+=1
set /a TOTAL+=1


echo [4/187] Checking AstTriStateCheckBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstTriStateCheckBox || set /a FAILED+=1
set /a TOTAL+=1

echo [5/187] Checking AstProgressOverlay...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgressOverlay || set /a FAILED+=1
set /a TOTAL+=1

echo [6/187] Checking AstCircularProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstCircularProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [7/187] Checking AstRichTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltip || set /a FAILED+=1
set /a TOTAL+=1



echo [8/187] Checking ElementDarkTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementDarkTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [9/187] Checking PopupShadow...
"%JRUN%" -ea -cp out org.swelement.core.PopupShadow || set /a FAILED+=1
set /a TOTAL+=1

echo [10/187] Checking Animator...
"%JRUN%" -ea -cp out org.swelement.core.Animator || set /a FAILED+=1
set /a TOTAL+=1

echo [11/187] Checking ElementTheme...
"%JRUN%" -ea -cp out org.swelement.core.ElementTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [12/187] Checking ThemeManager...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeManager || set /a FAILED+=1
set /a TOTAL+=1

echo [13/187] Checking ThemeTransition...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTransition || set /a FAILED+=1
set /a TOTAL+=1

echo [14/187] Checking ElementLightTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementLightTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [15/187] Checking AnimationManager...
"%JRUN%" -ea -cp out org.swelement.core.AnimationManager || set /a FAILED+=1
set /a TOTAL+=1

echo [16/187] Checking SelfCheckBase...
"%JRUN%" -ea -cp out org.swelement.core.SelfCheckBase || set /a FAILED+=1
set /a TOTAL+=1

echo [17/187] Checking PaintingHelper...
"%JRUN%" -ea -cp out org.swelement.framework.util.PaintingHelper || set /a FAILED+=1
set /a TOTAL+=1

echo [18/187] Checking Debouncer...
"%JRUN%" -ea -cp out org.swelement.framework.util.Debouncer || set /a FAILED+=1
set /a TOTAL+=1

echo [19/187] Checking Throttler...
"%JRUN%" -ea -cp out org.swelement.framework.util.Throttler || set /a FAILED+=1
set /a TOTAL+=1

echo [20/187] Checking AsyncTasks...
"%JRUN%" -ea -cp out org.swelement.framework.AsyncTasks || set /a FAILED+=1
set /a TOTAL+=1

echo [21/187] Checking TableExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.TableExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [22/187] Checking AstContextMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstContextMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [23/187] Checking AstMessages...
"%JRUN%" -ea -cp out org.swelement.framework.util.AstMessages || set /a FAILED+=1
set /a TOTAL+=1

echo [24/187] Checking AstAbstractComponent...
"%JRUN%" -ea -cp out org.swelement.framework.AstAbstractComponent || set /a FAILED+=1
set /a TOTAL+=1


echo [25/187] Checking AstCloseButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstCloseButton || set /a FAILED+=1
set /a TOTAL+=1

echo [26/187] Checking AstTag...
"%JRUN%" -ea -cp out org.swelement.ui.AstTag || set /a FAILED+=1
set /a TOTAL+=1

echo [27/187] Checking AstAlert...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlert || set /a FAILED+=1
set /a TOTAL+=1

echo [28/187] Checking AstSwitch...
"%JRUN%" -ea -cp out org.swelement.ui.AstSwitch || set /a FAILED+=1
set /a TOTAL+=1

echo [29/187] Checking AstRadio...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadio || set /a FAILED+=1
set /a TOTAL+=1

echo [30/187] Checking AstCheckbox...
"%JRUN%" -ea -cp out org.swelement.ui.AstCheckbox || set /a FAILED+=1
set /a TOTAL+=1

echo [31/187] Checking AstButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstButton || set /a FAILED+=1
set /a TOTAL+=1

echo [32/187] Checking AstTextArea...
"%JRUN%" -ea -cp out org.swelement.ui.AstTextArea || set /a FAILED+=1
set /a TOTAL+=1

echo [33/187] Checking AstInput...
"%JRUN%" -ea -cp out org.swelement.ui.AstInput || set /a FAILED+=1
set /a TOTAL+=1

echo [34/187] Checking AstInputNumber...
"%JRUN%" -ea -cp out org.swelement.ui.AstInputNumber || set /a FAILED+=1
set /a TOTAL+=1

echo [35/187] Checking AstSelect...
"%JRUN%" -ea -cp out org.swelement.ui.AstSelect || set /a FAILED+=1
set /a TOTAL+=1

echo [36/187] Checking AstDatePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstDatePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [37/187] Checking AstSteps...
"%JRUN%" -ea -cp out org.swelement.ui.AstSteps || set /a FAILED+=1
set /a TOTAL+=1

echo [38/187] Checking AstBreadcrumb...
"%JRUN%" -ea -cp out org.swelement.ui.AstBreadcrumb || set /a FAILED+=1
set /a TOTAL+=1

echo [39/187] Checking AstTabs...
"%JRUN%" -ea -cp out org.swelement.ui.AstTabs || set /a FAILED+=1
set /a TOTAL+=1

echo [40/187] Checking AstPagination...
"%JRUN%" -ea -cp out org.swelement.ui.AstPagination || set /a FAILED+=1
set /a TOTAL+=1

echo [41/187] Checking AstCollapse...
"%JRUN%" -ea -cp out org.swelement.ui.AstCollapse || set /a FAILED+=1
set /a TOTAL+=1

echo [42/187] Checking AstLoading...
"%JRUN%" -ea -cp out org.swelement.ui.AstLoading || set /a FAILED+=1
set /a TOTAL+=1

echo [43/187] Checking AstTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstTooltip || set /a FAILED+=1
set /a TOTAL+=1

echo [44/187] Checking AstPopover...
"%JRUN%" -ea -cp out org.swelement.ui.AstPopover || set /a FAILED+=1
set /a TOTAL+=1

echo [45/187] Checking AstMessage...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessage || set /a FAILED+=1
set /a TOTAL+=1

echo [46/187] Checking AstDialog...
"%JRUN%" -ea -cp out org.swelement.ui.AstDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [47/187] Checking AstIcon...
"%JRUN%" -ea -cp out org.swelement.ui.AstIcon || set /a FAILED+=1
set /a TOTAL+=1

echo [48/187] Checking AstAvatar...
"%JRUN%" -ea -cp out org.swelement.ui.AstAvatar || set /a FAILED+=1
set /a TOTAL+=1

echo [49/187] Checking AstBadge...
"%JRUN%" -ea -cp out org.swelement.ui.AstBadge || set /a FAILED+=1
set /a TOTAL+=1

echo [50/187] Checking AstProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [51/187] Checking AstDivider...
"%JRUN%" -ea -cp out org.swelement.ui.AstDivider || set /a FAILED+=1
set /a TOTAL+=1

echo [52/187] Checking AstTimeline...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimeline || set /a FAILED+=1
set /a TOTAL+=1

echo [53/187] Checking AstCard...
"%JRUN%" -ea -cp out org.swelement.ui.AstCard || set /a FAILED+=1
set /a TOTAL+=1

echo [54/187] Checking AstCalendar...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendar || set /a FAILED+=1
set /a TOTAL+=1

echo [55/187] Checking AstCarousel...
"%JRUN%" -ea -cp out org.swelement.ui.AstCarousel || set /a FAILED+=1
set /a TOTAL+=1

echo [56/187] Checking AstTree...
"%JRUN%" -ea -cp out org.swelement.ui.AstTree || set /a FAILED+=1
set /a TOTAL+=1

echo [57/187] Checking AstTable...
"%JRUN%" -ea -cp out org.swelement.ui.AstTable || set /a FAILED+=1
set /a TOTAL+=1

echo [58/187] Checking AstContainer...
"%JRUN%" -ea -cp out org.swelement.ui.AstContainer || set /a FAILED+=1
set /a TOTAL+=1

echo [59/187] Checking AstSlider...
"%JRUN%" -ea -cp out org.swelement.ui.AstSlider || set /a FAILED+=1
set /a TOTAL+=1

echo [60/187] Checking AstRate...
"%JRUN%" -ea -cp out org.swelement.ui.AstRate || set /a FAILED+=1
set /a TOTAL+=1

echo [61/187] Checking AstMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [62/187] Checking AstForm...
"%JRUN%" -ea -cp out org.swelement.ui.AstForm || set /a FAILED+=1
set /a TOTAL+=1

echo [63/187] Checking AstDropdown...
"%JRUN%" -ea -cp out org.swelement.ui.AstDropdown || set /a FAILED+=1
set /a TOTAL+=1

echo [64/187] Checking AstTimePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [65/187] Checking AstCascader...
"%JRUN%" -ea -cp out org.swelement.ui.AstCascader || set /a FAILED+=1
set /a TOTAL+=1

echo [66/187] Checking AstTransfer...
"%JRUN%" -ea -cp out org.swelement.ui.AstTransfer || set /a FAILED+=1
set /a TOTAL+=1

echo [67/187] Checking AstMessageBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessageBox || set /a FAILED+=1
set /a TOTAL+=1

echo [68/187] Checking AstDrawer...
"%JRUN%" -ea -cp out org.swelement.ui.AstDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [69/187] Checking AstEmpty...
"%JRUN%" -ea -cp out org.swelement.ui.AstEmpty || set /a FAILED+=1
set /a TOTAL+=1

echo [70/187] Checking AstNotification...
"%JRUN%" -ea -cp out org.swelement.ui.AstNotification || set /a FAILED+=1
set /a TOTAL+=1

echo [71/187] Checking AstSegmented...
"%JRUN%" -ea -cp out org.swelement.ui.AstSegmented || set /a FAILED+=1
set /a TOTAL+=1

echo [72/187] Checking AstSplitButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplitButton || set /a FAILED+=1
set /a TOTAL+=1

echo [73/187] Checking AstFloatField...
"%JRUN%" -ea -cp out org.swelement.ui.AstFloatField || set /a FAILED+=1
set /a TOTAL+=1

echo [74/187] Checking AstStyledLabel...
"%JRUN%" -ea -cp out org.swelement.ui.AstStyledLabel || set /a FAILED+=1
set /a TOTAL+=1

echo [75/187] Checking AstAutoComplete...
"%JRUN%" -ea -cp out org.swelement.ui.AstAutoComplete || set /a FAILED+=1
set /a TOTAL+=1


echo [76/187] Checking ComponentShowcase...
"%JRUN%" -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck || set /a FAILED+=1
set /a TOTAL+=1


echo [77/187] Checking LinearScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearScale || set /a FAILED+=1
set /a TOTAL+=1

echo [78/187] Checking CategoryScale...
"%JRUN%" -ea -cp out org.swelement.chart.CategoryScale || set /a FAILED+=1
set /a TOTAL+=1

echo [79/187] Checking Series...
"%JRUN%" -ea -cp out org.swelement.chart.Series || set /a FAILED+=1
set /a TOTAL+=1

echo [80/187] Checking ChartData...
"%JRUN%" -ea -cp out org.swelement.chart.ChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [81/187] Checking ChartPalette...
"%JRUN%" -ea -cp out org.swelement.chart.ChartPalette || set /a FAILED+=1
set /a TOTAL+=1

echo [82/187] Checking SpcStatistics...
"%JRUN%" -ea -cp out org.swelement.chart.SpcStatistics || set /a FAILED+=1
set /a TOTAL+=1

echo [83/187] Checking AstChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstChart || set /a FAILED+=1
set /a TOTAL+=1

echo [84/187] Checking AstBarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [85/187] Checking AstLineChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstLineChart || set /a FAILED+=1
set /a TOTAL+=1

echo [86/187] Checking AstControlChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstControlChart || set /a FAILED+=1
set /a TOTAL+=1

echo [87/187] Checking AstPieChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstPieChart || set /a FAILED+=1
set /a TOTAL+=1

echo [88/187] Checking AstSparkline...
"%JRUN%" -ea -cp out org.swelement.ui.AstSparkline || set /a FAILED+=1
set /a TOTAL+=1

echo [89/187] Checking AstStatistic...
"%JRUN%" -ea -cp out org.swelement.ui.AstStatistic || set /a FAILED+=1
set /a TOTAL+=1

echo [90/187] Compiling DocSnippetCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\DocSnippetCheck.java >nul 2>nul
set /a TOTAL+=1

echo [91/187] Checking docs consistency (snippets / links / commands)...
"%JRUN%" -cp out DocSnippetCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [92/187] Checking PolarCoord...
"%JRUN%" -ea -cp out org.swelement.chart.PolarCoord || set /a FAILED+=1
set /a TOTAL+=1

echo [93/187] Checking XYSeries...
"%JRUN%" -ea -cp out org.swelement.chart.XYSeries || set /a FAILED+=1
set /a TOTAL+=1

echo [94/187] Checking XYChartData...
"%JRUN%" -ea -cp out org.swelement.chart.XYChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [95/187] Checking AstRadarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [96/187] Checking AstScatterChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstScatterChart || set /a FAILED+=1
set /a TOTAL+=1

echo [97/187] Checking AstGauge...
"%JRUN%" -ea -cp out org.swelement.ui.AstGauge || set /a FAILED+=1
set /a TOTAL+=1

echo [98/187] Checking AstBulletChart (batch 33)...
"%JRUN%" -ea -cp out org.swelement.ui.AstBulletChart || set /a FAILED+=1
set /a TOTAL+=1

echo [99/187] Checking LinearColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [100/187] Checking HeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.HeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [101/187] Checking CalendarHeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.CalendarHeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [102/187] Checking AstHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [103/187] Checking AstCalendarHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendarHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [104/187] Checking AstFunnel...
"%JRUN%" -ea -cp out org.swelement.ui.AstFunnel || set /a FAILED+=1
set /a TOTAL+=1

echo [105/187] Checking ColorMode...
"%JRUN%" -ea -cp out org.swelement.chart.ColorMode || set /a FAILED+=1
set /a TOTAL+=1

echo [106/187] Checking Candle...
"%JRUN%" -ea -cp out org.swelement.chart.Candle || set /a FAILED+=1
set /a TOTAL+=1

echo [107/187] Checking CandleData...
"%JRUN%" -ea -cp out org.swelement.chart.CandleData || set /a FAILED+=1
set /a TOTAL+=1

echo [108/187] Checking ChartZoom...
"%JRUN%" -ea -cp out org.swelement.chart.ChartZoom || set /a FAILED+=1
set /a TOTAL+=1

echo [109/187] Checking AstCandlestickChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstCandlestickChart || set /a FAILED+=1
set /a TOTAL+=1

echo [110/187] Checking AstBoxPlotChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBoxPlotChart || set /a FAILED+=1
set /a TOTAL+=1

echo [111/187] Checking AstWaterfallChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaterfallChart || set /a FAILED+=1
set /a TOTAL+=1

echo [112/187] Checking TreemapNode...
"%JRUN%" -ea -cp out org.swelement.chart.TreemapNode || set /a FAILED+=1
set /a TOTAL+=1

echo [113/187] Checking Squarify...
"%JRUN%" -ea -cp out org.swelement.chart.Squarify || set /a FAILED+=1
set /a TOTAL+=1

echo [114/187] Checking SankeyData...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyData || set /a FAILED+=1
set /a TOTAL+=1

echo [115/187] Checking SankeyLayout...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyLayout || set /a FAILED+=1
set /a TOTAL+=1

echo [116/187] Checking AstTreemap...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreemap || set /a FAILED+=1
set /a TOTAL+=1

echo [117/187] Checking AstSankey...
"%JRUN%" -ea -cp out org.swelement.ui.AstSankey || set /a FAILED+=1
set /a TOTAL+=1

echo [118/187] Checking LogColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LogColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [119/187] Checking QuantileColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.QuantileColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [120/187] Checking ChartExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.ChartExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [121/187] Checking Space...
"%JRUN%" -ea -cp out org.swelement.core.theme.Space || set /a FAILED+=1
set /a TOTAL+=1

echo [122/187] Checking SizeTier...
"%JRUN%" -ea -cp out org.swelement.core.theme.SizeTier || set /a FAILED+=1
set /a TOTAL+=1

echo [123/187] Checking AstSpace...
"%JRUN%" -ea -cp out org.swelement.ui.AstSpace || set /a FAILED+=1
set /a TOTAL+=1

echo [124/187] Checking AstRow...
"%JRUN%" -ea -cp out org.swelement.ui.AstRow || set /a FAILED+=1
set /a TOTAL+=1

echo [125/187] Checking AstColumn...
"%JRUN%" -ea -cp out org.swelement.ui.AstColumn || set /a FAILED+=1
set /a TOTAL+=1

echo [126/187] Checking AstPanel...
"%JRUN%" -ea -cp out org.swelement.ui.AstPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [127/187] Checking AstSection...
"%JRUN%" -ea -cp out org.swelement.ui.AstSection || set /a FAILED+=1
set /a TOTAL+=1

echo [128/187] Checking AstGrid...
"%JRUN%" -ea -cp out org.swelement.ui.AstGrid || set /a FAILED+=1
set /a TOTAL+=1

echo [129/187] Checking AstListPage...
"%JRUN%" -ea -cp out org.swelement.ui.AstListPage || set /a FAILED+=1
set /a TOTAL+=1

echo [130/187] Checking AstSplit...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplit || set /a FAILED+=1
set /a TOTAL+=1

echo [131/187] Checking WaferMapData...
"%JRUN%" -ea -cp out org.swelement.chart.WaferMapData || set /a FAILED+=1
set /a TOTAL+=1

echo [132/187] Checking AstWaferMap...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaferMap || set /a FAILED+=1
set /a TOTAL+=1

echo [133/187] Checking GanttBar (P2-B)...
"%JRUN%" -ea -cp out org.swelement.chart.GanttBar || set /a FAILED+=1
set /a TOTAL+=1

echo [134/187] Checking GanttData (P2-B)...
"%JRUN%" -ea -cp out org.swelement.chart.GanttData || set /a FAILED+=1
set /a TOTAL+=1

echo [135/187] Checking AstGantt (P2-B)...
"%JRUN%" -ea -cp out org.swelement.ui.AstGantt || set /a FAILED+=1
set /a TOTAL+=1

echo [136/187] Checking AstParetoChart (P2-C)...
"%JRUN%" -ea -cp out org.swelement.ui.AstParetoChart || set /a FAILED+=1
set /a TOTAL+=1

echo [137/187] Checking AstDescriptions (P2-D)...
"%JRUN%" -ea -cp out org.swelement.ui.AstDescriptions || set /a FAILED+=1
set /a TOTAL+=1

echo [138/187] Checking AstScanField (P2-E)...
"%JRUN%" -ea -cp out org.swelement.ui.AstScanField || set /a FAILED+=1
echo [139/187] Checking AstBarcode (batch 26)...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarcode || set /a FAILED+=1
set /a TOTAL+=1
echo [140/187] Checking AstQrCode (batch 27)...
"%JRUN%" -ea -cp out org.swelement.ui.AstQrCode || set /a FAILED+=1
set /a TOTAL+=1

echo [141/187] Checking AstWatermark (batch 32)...
"%JRUN%" -ea -cp out org.swelement.ui.AstWatermark || set /a FAILED+=1
set /a TOTAL+=1

echo [142/187] Checking AstTour (batch 39)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTour || set /a FAILED+=1
set /a TOTAL+=1

echo [143/187] Checking AstResult (batch 45)...
"%JRUN%" -ea -cp out org.swelement.ui.AstResult || set /a FAILED+=1
set /a TOTAL+=1

echo [144/187] Checking AstFloatButton (batch 46)...
"%JRUN%" -ea -cp out org.swelement.ui.AstFloatButton || set /a FAILED+=1
set /a TOTAL+=1

echo [145/187] Checking AstAnchor (batch 48)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAnchor || set /a FAILED+=1
set /a TOTAL+=1
set /a TOTAL+=1

echo [146/187] Checking PrintUtil (P2-F)...
"%JRUN%" -ea -cp out org.swelement.framework.util.PrintUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [147/187] Checking AstAlarmPanel (P3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlarmPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [148/187] Checking AstDynamicForm (B3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstDynamicForm || set /a FAILED+=1
set /a TOTAL+=1

echo [149/187] Checking AstWizard (B3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstWizard || set /a FAILED+=1
set /a TOTAL+=1


echo [150/187] Checking AstUpload (V2 Upload)...
"%JRUN%" -ea -cp out org.swelement.ui.AstUpload || set /a FAILED+=1
set /a TOTAL+=1

echo [151/187] Checking AstTableCore (table core)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableCore || set /a FAILED+=1
set /a TOTAL+=1

echo [152/187] Checking AstTableModel...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableModel || set /a FAILED+=1
set /a TOTAL+=1

echo [153/187] Checking AstTableBridgeModel...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableBridgeModel || set /a FAILED+=1
set /a TOTAL+=1

echo [154/187] Checking BoxPlotData...
"%JRUN%" -ea -cp out org.swelement.chart.BoxPlotData || set /a FAILED+=1
set /a TOTAL+=1

echo [155/187] Checking AstRichTooltipManager...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltipManager || set /a FAILED+=1
set /a TOTAL+=1

echo [156/187] Compiling CompositeBoundaryCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\CompositeBoundaryCheck.java >nul 2>nul
set /a TOTAL+=1

echo [157/187] Checking AstFormDialog (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [158/187] Checking AstCrudPage (composite) + boundary...
"%JRUN%" -ea -cp out org.swelement.composite.AstCrudPage || set /a FAILED+=1
"%JRUN%" -cp out CompositeBoundaryCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [159/187] Checking AstKpiBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstKpiBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [160/187] Checking AstMasterDetailView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstMasterDetailView || set /a FAILED+=1
set /a TOTAL+=1

echo [161/187] Checking AstSpcAnalysisPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstSpcAnalysisPage || set /a FAILED+=1
set /a TOTAL+=1

echo [162/187] Checking AstDeviceMonitorView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstDeviceMonitorView || set /a FAILED+=1
set /a TOTAL+=1
echo [163/187] Checking AstWorkOrderReportPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstWorkOrderReportPage || set /a FAILED+=1
set /a TOTAL+=1

echo [164/187] Checking AstBomExplorerView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstBomExplorerView || set /a FAILED+=1
set /a TOTAL+=1

echo [165/187] Checking AstTraceabilityView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstTraceabilityView || set /a FAILED+=1
set /a TOTAL+=1

rem ---- 2026-10-04 清单补全：动态发现（tools/run-checks.py --discover）检出的
rem      漏项 4 个 + main 式辅助校验 3 个。此后新增组件自检建议先跑 --discover 核对。 ----
echo [166/187] Checking DataLoader (composite, discover)...
"%JRUN%" -ea -cp out org.swelement.composite.DataLoader || set /a FAILED+=1
set /a TOTAL+=1

echo [167/187] Checking GlassPane (discover)...
"%JRUN%" -ea -cp out org.swelement.core.GlassPane || set /a FAILED+=1
set /a TOTAL+=1

echo [168/187] Checking PopupPositioner (discover)...
"%JRUN%" -ea -cp out org.swelement.core.PopupPositioner || set /a FAILED+=1
set /a TOTAL+=1

echo [169/187] Checking AnimatedPopup (discover)...
"%JRUN%" -ea -cp out org.swelement.core.AnimatedPopup || set /a FAILED+=1
set /a TOTAL+=1

echo [170/187] Checking AstFilterBar (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFilterBar || set /a FAILED+=1
set /a TOTAL+=1

echo [171/187] Checking ShowcaseSections (demo matrix)...
"%JRUN%" -ea -cp out org.swelement.demo.ShowcaseSections || set /a FAILED+=1
set /a TOTAL+=1

echo [172/187] Checking SampleCodeCheck (sample-code drift gate)...
echo [173/187] Checking AstSkeleton (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstSkeleton || set /a FAILED+=1
set /a TOTAL+=1

echo [174/187] Checking AstSearchInput (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstSearchInput || set /a FAILED+=1
set /a TOTAL+=1

echo [175/187] Checking AstTreeSelect (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreeSelect || set /a FAILED+=1
set /a TOTAL+=1
echo.
"%JRUN%" -cp out org.swelement.demo.SampleCodeCheck || set /a FAILED+=1
set /a TOTAL+=1

echo [176/187] Checking AstShellPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstShellPage || set /a FAILED+=1
set /a TOTAL+=1

echo [177/187] Checking AstFormList (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormList || set /a FAILED+=1
set /a TOTAL+=1

echo [178/187] Checking AstFormDrawer (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [179/187] Checking AstRecordList (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstRecordList || set /a FAILED+=1
set /a TOTAL+=1

echo [180/187] Checking AstSectionCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstSectionCard || set /a FAILED+=1
set /a TOTAL+=1

echo [181/187] Checking AstDescCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstDescCard || set /a FAILED+=1
set /a TOTAL+=1

echo [182/187] Checking AstApprovalView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstApprovalView || set /a FAILED+=1
set /a TOTAL+=1

echo [183/187] Checking AstAndonBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstAndonBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [184/187] Checking AstHandoverLog (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstHandoverLog || set /a FAILED+=1
set /a TOTAL+=1

echo [185/187] Checking AstIqcCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstIqcCard || set /a FAILED+=1
set /a TOTAL+=1

echo [186/187] Checking AstScheduleBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstScheduleBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [187/187] Checking AstChecklistCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstChecklistCard || set /a FAILED+=1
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
