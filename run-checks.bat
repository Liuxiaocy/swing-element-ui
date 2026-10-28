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

echo [1/207] Checking Java runtime...
"%JRUN%" -version >nul 2>nul || (echo ERROR: java not found & exit /b 1)
set /a TOTAL+=1

echo [2/207] Checking Easing...
"%JRUN%" -ea -cp out org.swelement.core.Easing || set /a FAILED+=1
set /a TOTAL+=1

echo [3/207] Checking AnimationClock...
"%JRUN%" -ea -cp out org.swelement.core.AnimationClock || set /a FAILED+=1
set /a TOTAL+=1


echo [4/207] Checking AstTriStateCheckBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstTriStateCheckBox || set /a FAILED+=1
set /a TOTAL+=1

echo [5/207] Checking AstProgressOverlay...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgressOverlay || set /a FAILED+=1
set /a TOTAL+=1

echo [6/207] Checking AstCircularProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstCircularProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [7/207] Checking AstRichTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltip || set /a FAILED+=1
set /a TOTAL+=1



echo [8/207] Checking ElementDarkTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementDarkTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [9/207] Checking PopupShadow...
"%JRUN%" -ea -cp out org.swelement.core.PopupShadow || set /a FAILED+=1
set /a TOTAL+=1

echo [10/207] Checking Animator...
"%JRUN%" -ea -cp out org.swelement.core.Animator || set /a FAILED+=1
set /a TOTAL+=1

echo [11/207] Checking ElementTheme...
"%JRUN%" -ea -cp out org.swelement.core.ElementTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [12/207] Checking ThemeManager...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeManager || set /a FAILED+=1
set /a TOTAL+=1

echo [13/207] Checking ThemeTransition...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTransition || set /a FAILED+=1
set /a TOTAL+=1

echo [14/207] Checking ElementLightTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementLightTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [15/207] Checking AnimationManager...
"%JRUN%" -ea -cp out org.swelement.core.AnimationManager || set /a FAILED+=1
set /a TOTAL+=1

echo [16/207] Checking SelfCheckBase...
"%JRUN%" -ea -cp out org.swelement.core.SelfCheckBase || set /a FAILED+=1
set /a TOTAL+=1

echo [17/207] Checking PaintingHelper...
"%JRUN%" -ea -cp out org.swelement.framework.util.PaintingHelper || set /a FAILED+=1
set /a TOTAL+=1

echo [18/207] Checking Debouncer...
"%JRUN%" -ea -cp out org.swelement.framework.util.Debouncer || set /a FAILED+=1
set /a TOTAL+=1

echo [19/207] Checking Throttler...
"%JRUN%" -ea -cp out org.swelement.framework.util.Throttler || set /a FAILED+=1
set /a TOTAL+=1

echo [20/207] Checking AsyncTasks...
"%JRUN%" -ea -cp out org.swelement.framework.AsyncTasks || set /a FAILED+=1
set /a TOTAL+=1

echo [21/207] Checking TableExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.TableExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [22/207] Checking AstContextMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstContextMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [23/207] Checking AstMessages...
"%JRUN%" -ea -cp out org.swelement.framework.util.AstMessages || set /a FAILED+=1
set /a TOTAL+=1

echo [24/207] Checking AstAbstractComponent...
"%JRUN%" -ea -cp out org.swelement.framework.AstAbstractComponent || set /a FAILED+=1
set /a TOTAL+=1


echo [25/207] Checking AstCloseButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstCloseButton || set /a FAILED+=1
set /a TOTAL+=1

echo [26/207] Checking AstTag...
"%JRUN%" -ea -cp out org.swelement.ui.AstTag || set /a FAILED+=1
set /a TOTAL+=1

echo [27/207] Checking AstAlert...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlert || set /a FAILED+=1
set /a TOTAL+=1

echo [28/207] Checking AstSwitch...
"%JRUN%" -ea -cp out org.swelement.ui.AstSwitch || set /a FAILED+=1
set /a TOTAL+=1

echo [29/207] Checking AstRadio...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadio || set /a FAILED+=1
set /a TOTAL+=1

echo [30/207] Checking AstCheckbox...
"%JRUN%" -ea -cp out org.swelement.ui.AstCheckbox || set /a FAILED+=1
set /a TOTAL+=1

echo [31/207] Checking AstButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstButton || set /a FAILED+=1
set /a TOTAL+=1

echo [32/207] Checking AstTextArea...
"%JRUN%" -ea -cp out org.swelement.ui.AstTextArea || set /a FAILED+=1
set /a TOTAL+=1

echo [33/207] Checking AstInput...
"%JRUN%" -ea -cp out org.swelement.ui.AstInput || set /a FAILED+=1
set /a TOTAL+=1

echo [34/207] Checking AstInputNumber...
"%JRUN%" -ea -cp out org.swelement.ui.AstInputNumber || set /a FAILED+=1
set /a TOTAL+=1

echo [35/207] Checking AstSelect...
"%JRUN%" -ea -cp out org.swelement.ui.AstSelect || set /a FAILED+=1
set /a TOTAL+=1

echo [36/207] Checking AstDatePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstDatePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [37/207] Checking AstSteps...
"%JRUN%" -ea -cp out org.swelement.ui.AstSteps || set /a FAILED+=1
set /a TOTAL+=1

echo [38/207] Checking AstBreadcrumb...
"%JRUN%" -ea -cp out org.swelement.ui.AstBreadcrumb || set /a FAILED+=1
set /a TOTAL+=1

echo [39/207] Checking AstTabs...
"%JRUN%" -ea -cp out org.swelement.ui.AstTabs || set /a FAILED+=1
set /a TOTAL+=1

echo [40/207] Checking AstPagination...
"%JRUN%" -ea -cp out org.swelement.ui.AstPagination || set /a FAILED+=1
set /a TOTAL+=1

echo [41/207] Checking AstCollapse...
"%JRUN%" -ea -cp out org.swelement.ui.AstCollapse || set /a FAILED+=1
set /a TOTAL+=1

echo [42/207] Checking AstLoading...
"%JRUN%" -ea -cp out org.swelement.ui.AstLoading || set /a FAILED+=1
set /a TOTAL+=1

echo [43/207] Checking AstTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstTooltip || set /a FAILED+=1
set /a TOTAL+=1

echo [44/207] Checking AstPopover...
"%JRUN%" -ea -cp out org.swelement.ui.AstPopover || set /a FAILED+=1
set /a TOTAL+=1

echo [45/207] Checking AstMessage...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessage || set /a FAILED+=1
set /a TOTAL+=1

echo [46/207] Checking AstDialog...
"%JRUN%" -ea -cp out org.swelement.ui.AstDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [47/207] Checking AstIcon...
"%JRUN%" -ea -cp out org.swelement.ui.AstIcon || set /a FAILED+=1
set /a TOTAL+=1

echo [48/207] Checking AstAvatar...
"%JRUN%" -ea -cp out org.swelement.ui.AstAvatar || set /a FAILED+=1
set /a TOTAL+=1

echo [49/207] Checking AstBadge...
"%JRUN%" -ea -cp out org.swelement.ui.AstBadge || set /a FAILED+=1
set /a TOTAL+=1

echo [50/207] Checking AstProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [51/207] Checking AstDivider...
"%JRUN%" -ea -cp out org.swelement.ui.AstDivider || set /a FAILED+=1
set /a TOTAL+=1

echo [52/207] Checking AstTimeline...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimeline || set /a FAILED+=1
set /a TOTAL+=1

echo [53/207] Checking AstCard...
"%JRUN%" -ea -cp out org.swelement.ui.AstCard || set /a FAILED+=1
set /a TOTAL+=1

echo [54/207] Checking AstCalendar...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendar || set /a FAILED+=1
set /a TOTAL+=1

echo [55/207] Checking AstCarousel...
"%JRUN%" -ea -cp out org.swelement.ui.AstCarousel || set /a FAILED+=1
set /a TOTAL+=1

echo [56/207] Checking AstTree...
"%JRUN%" -ea -cp out org.swelement.ui.AstTree || set /a FAILED+=1
set /a TOTAL+=1

echo [57/207] Checking AstTable...
"%JRUN%" -ea -cp out org.swelement.ui.AstTable || set /a FAILED+=1
set /a TOTAL+=1

echo [58/207] Checking AstContainer...
"%JRUN%" -ea -cp out org.swelement.ui.AstContainer || set /a FAILED+=1
set /a TOTAL+=1

echo [59/207] Checking AstSlider...
"%JRUN%" -ea -cp out org.swelement.ui.AstSlider || set /a FAILED+=1
set /a TOTAL+=1

echo [60/207] Checking AstRate...
"%JRUN%" -ea -cp out org.swelement.ui.AstRate || set /a FAILED+=1
set /a TOTAL+=1

echo [61/207] Checking AstMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [62/207] Checking AstForm...
"%JRUN%" -ea -cp out org.swelement.ui.AstForm || set /a FAILED+=1
set /a TOTAL+=1

echo [63/207] Checking AstDropdown...
"%JRUN%" -ea -cp out org.swelement.ui.AstDropdown || set /a FAILED+=1
set /a TOTAL+=1

echo [64/207] Checking AstTimePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [65/207] Checking AstCascader...
"%JRUN%" -ea -cp out org.swelement.ui.AstCascader || set /a FAILED+=1
set /a TOTAL+=1

echo [66/207] Checking AstTransfer...
"%JRUN%" -ea -cp out org.swelement.ui.AstTransfer || set /a FAILED+=1
set /a TOTAL+=1

echo [67/207] Checking AstMessageBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessageBox || set /a FAILED+=1
set /a TOTAL+=1

echo [68/207] Checking AstDrawer...
"%JRUN%" -ea -cp out org.swelement.ui.AstDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [69/207] Checking AstEmpty...
"%JRUN%" -ea -cp out org.swelement.ui.AstEmpty || set /a FAILED+=1
set /a TOTAL+=1

echo [70/207] Checking AstNotification...
"%JRUN%" -ea -cp out org.swelement.ui.AstNotification || set /a FAILED+=1
set /a TOTAL+=1

echo [71/207] Checking AstSegmented...
"%JRUN%" -ea -cp out org.swelement.ui.AstSegmented || set /a FAILED+=1
set /a TOTAL+=1

echo [72/207] Checking AstSplitButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplitButton || set /a FAILED+=1
set /a TOTAL+=1

echo [73/207] Checking AstFloatField...
"%JRUN%" -ea -cp out org.swelement.ui.AstFloatField || set /a FAILED+=1
set /a TOTAL+=1

echo [74/207] Checking AstStyledLabel...
"%JRUN%" -ea -cp out org.swelement.ui.AstStyledLabel || set /a FAILED+=1
set /a TOTAL+=1

echo [75/207] Checking AstAutoComplete...
"%JRUN%" -ea -cp out org.swelement.ui.AstAutoComplete || set /a FAILED+=1
set /a TOTAL+=1


echo [76/207] Checking ComponentShowcase...
"%JRUN%" -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck || set /a FAILED+=1
set /a TOTAL+=1


echo [77/207] Checking LinearScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearScale || set /a FAILED+=1
set /a TOTAL+=1

echo [78/207] Checking CategoryScale...
"%JRUN%" -ea -cp out org.swelement.chart.CategoryScale || set /a FAILED+=1
set /a TOTAL+=1

echo [79/207] Checking Series...
"%JRUN%" -ea -cp out org.swelement.chart.Series || set /a FAILED+=1
set /a TOTAL+=1

echo [80/207] Checking ChartData...
"%JRUN%" -ea -cp out org.swelement.chart.ChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [81/207] Checking ChartPalette...
"%JRUN%" -ea -cp out org.swelement.chart.ChartPalette || set /a FAILED+=1
set /a TOTAL+=1

echo [82/207] Checking SpcStatistics...
"%JRUN%" -ea -cp out org.swelement.chart.SpcStatistics || set /a FAILED+=1
set /a TOTAL+=1

echo [83/207] Checking AstChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstChart || set /a FAILED+=1
set /a TOTAL+=1

echo [84/207] Checking AstBarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [85/207] Checking AstLineChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstLineChart || set /a FAILED+=1
set /a TOTAL+=1

echo [86/207] Checking AstControlChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstControlChart || set /a FAILED+=1
set /a TOTAL+=1

echo [87/207] Checking AstPieChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstPieChart || set /a FAILED+=1
set /a TOTAL+=1

echo [88/207] Checking AstSparkline...
"%JRUN%" -ea -cp out org.swelement.ui.AstSparkline || set /a FAILED+=1
set /a TOTAL+=1

echo [89/207] Checking AstStatistic...
"%JRUN%" -ea -cp out org.swelement.ui.AstStatistic || set /a FAILED+=1
set /a TOTAL+=1

echo [90/207] Compiling DocSnippetCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\DocSnippetCheck.java >nul 2>nul
set /a TOTAL+=1

echo [91/207] Checking docs consistency (snippets / links / commands)...
"%JRUN%" -cp out DocSnippetCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [92/207] Checking PolarCoord...
"%JRUN%" -ea -cp out org.swelement.chart.PolarCoord || set /a FAILED+=1
set /a TOTAL+=1

echo [93/207] Checking XYSeries...
"%JRUN%" -ea -cp out org.swelement.chart.XYSeries || set /a FAILED+=1
set /a TOTAL+=1

echo [94/207] Checking XYChartData...
"%JRUN%" -ea -cp out org.swelement.chart.XYChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [95/207] Checking AstRadarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [96/207] Checking AstScatterChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstScatterChart || set /a FAILED+=1
set /a TOTAL+=1

echo [97/207] Checking AstGauge...
"%JRUN%" -ea -cp out org.swelement.ui.AstGauge || set /a FAILED+=1
set /a TOTAL+=1

echo [98/207] Checking AstBulletChart (batch 33)...
"%JRUN%" -ea -cp out org.swelement.ui.AstBulletChart || set /a FAILED+=1
set /a TOTAL+=1

echo [99/207] Checking LinearColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [100/207] Checking HeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.HeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [101/207] Checking CalendarHeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.CalendarHeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [102/207] Checking AstHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [103/207] Checking AstCalendarHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendarHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [104/207] Checking AstFunnel...
"%JRUN%" -ea -cp out org.swelement.ui.AstFunnel || set /a FAILED+=1
set /a TOTAL+=1

echo [105/207] Checking ColorMode...
"%JRUN%" -ea -cp out org.swelement.chart.ColorMode || set /a FAILED+=1
set /a TOTAL+=1

echo [106/207] Checking Candle...
"%JRUN%" -ea -cp out org.swelement.chart.Candle || set /a FAILED+=1
set /a TOTAL+=1

echo [107/207] Checking CandleData...
"%JRUN%" -ea -cp out org.swelement.chart.CandleData || set /a FAILED+=1
set /a TOTAL+=1

echo [108/207] Checking ChartZoom...
"%JRUN%" -ea -cp out org.swelement.chart.ChartZoom || set /a FAILED+=1
set /a TOTAL+=1

echo [109/207] Checking AstCandlestickChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstCandlestickChart || set /a FAILED+=1
set /a TOTAL+=1

echo [110/207] Checking AstBoxPlotChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBoxPlotChart || set /a FAILED+=1
set /a TOTAL+=1

echo [111/207] Checking AstWaterfallChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaterfallChart || set /a FAILED+=1
set /a TOTAL+=1

echo [112/207] Checking TreemapNode...
"%JRUN%" -ea -cp out org.swelement.chart.TreemapNode || set /a FAILED+=1
set /a TOTAL+=1

echo [113/207] Checking Squarify...
"%JRUN%" -ea -cp out org.swelement.chart.Squarify || set /a FAILED+=1
set /a TOTAL+=1

echo [114/207] Checking SankeyData...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyData || set /a FAILED+=1
set /a TOTAL+=1

echo [115/207] Checking SankeyLayout...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyLayout || set /a FAILED+=1
set /a TOTAL+=1

echo [116/207] Checking AstTreemap...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreemap || set /a FAILED+=1
set /a TOTAL+=1

echo [117/207] Checking AstSankey...
"%JRUN%" -ea -cp out org.swelement.ui.AstSankey || set /a FAILED+=1
set /a TOTAL+=1

echo [118/207] Checking LogColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LogColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [119/207] Checking QuantileColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.QuantileColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [120/207] Checking ChartExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.ChartExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [121/207] Checking Space...
"%JRUN%" -ea -cp out org.swelement.core.theme.Space || set /a FAILED+=1
set /a TOTAL+=1

echo [122/207] Checking SizeTier...
"%JRUN%" -ea -cp out org.swelement.core.theme.SizeTier || set /a FAILED+=1
set /a TOTAL+=1

echo [123/207] Checking AstSpace...
"%JRUN%" -ea -cp out org.swelement.ui.AstSpace || set /a FAILED+=1
set /a TOTAL+=1

echo [124/207] Checking AstRow...
"%JRUN%" -ea -cp out org.swelement.ui.AstRow || set /a FAILED+=1
set /a TOTAL+=1

echo [125/207] Checking AstColumn...
"%JRUN%" -ea -cp out org.swelement.ui.AstColumn || set /a FAILED+=1
set /a TOTAL+=1

echo [126/207] Checking AstPanel...
"%JRUN%" -ea -cp out org.swelement.ui.AstPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [127/207] Checking AstSection...
"%JRUN%" -ea -cp out org.swelement.ui.AstSection || set /a FAILED+=1
set /a TOTAL+=1

echo [128/207] Checking AstGrid...
"%JRUN%" -ea -cp out org.swelement.ui.AstGrid || set /a FAILED+=1
set /a TOTAL+=1

echo [129/207] Checking AstListPage...
"%JRUN%" -ea -cp out org.swelement.ui.AstListPage || set /a FAILED+=1
set /a TOTAL+=1

echo [130/207] Checking AstSplit...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplit || set /a FAILED+=1
set /a TOTAL+=1

echo [131/207] Checking WaferMapData...
"%JRUN%" -ea -cp out org.swelement.chart.WaferMapData || set /a FAILED+=1
set /a TOTAL+=1

echo [132/207] Checking AstWaferMap...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaferMap || set /a FAILED+=1
set /a TOTAL+=1

echo [133/207] Checking GanttBar (P2-B)...
"%JRUN%" -ea -cp out org.swelement.chart.GanttBar || set /a FAILED+=1
set /a TOTAL+=1

echo [134/207] Checking GanttData (P2-B)...
"%JRUN%" -ea -cp out org.swelement.chart.GanttData || set /a FAILED+=1
set /a TOTAL+=1

echo [135/207] Checking AstGantt (P2-B)...
"%JRUN%" -ea -cp out org.swelement.ui.AstGantt || set /a FAILED+=1
set /a TOTAL+=1

echo [136/207] Checking AstParetoChart (P2-C)...
"%JRUN%" -ea -cp out org.swelement.ui.AstParetoChart || set /a FAILED+=1
set /a TOTAL+=1

echo [137/207] Checking AstDescriptions (P2-D)...
"%JRUN%" -ea -cp out org.swelement.ui.AstDescriptions || set /a FAILED+=1
set /a TOTAL+=1

echo [138/207] Checking AstScanField (P2-E)...
"%JRUN%" -ea -cp out org.swelement.ui.AstScanField || set /a FAILED+=1
echo [139/207] Checking AstBarcode (batch 26)...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarcode || set /a FAILED+=1
set /a TOTAL+=1
echo [140/207] Checking AstQrCode (batch 27)...
"%JRUN%" -ea -cp out org.swelement.ui.AstQrCode || set /a FAILED+=1
set /a TOTAL+=1

echo [141/207] Checking AstWatermark (batch 32)...
"%JRUN%" -ea -cp out org.swelement.ui.AstWatermark || set /a FAILED+=1
set /a TOTAL+=1

echo [142/207] Checking AstTour (batch 39)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTour || set /a FAILED+=1
set /a TOTAL+=1

echo [143/207] Checking AstResult (batch 45)...
"%JRUN%" -ea -cp out org.swelement.ui.AstResult || set /a FAILED+=1
set /a TOTAL+=1

echo [144/207] Checking AstFloatButton (batch 46)...
"%JRUN%" -ea -cp out org.swelement.ui.AstFloatButton || set /a FAILED+=1
set /a TOTAL+=1

echo [145/207] Checking AstAnchor (batch 48)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAnchor || set /a FAILED+=1
set /a TOTAL+=1

echo [146/207] Checking AstAffix (batch 51)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAffix || set /a FAILED+=1
set /a TOTAL+=1

echo [147/207] Checking AstAvatarGroup (batch 52)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAvatarGroup || set /a FAILED+=1
set /a TOTAL+=1
set /a TOTAL+=1

echo [148/207] Checking PrintUtil (P2-F)...
"%JRUN%" -ea -cp out org.swelement.framework.util.PrintUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [149/207] Checking AstAlarmPanel (P3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlarmPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [150/207] Checking AstDynamicForm (B3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstDynamicForm || set /a FAILED+=1
set /a TOTAL+=1

echo [151/207] Checking AstWizard (B3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstWizard || set /a FAILED+=1
set /a TOTAL+=1


echo [152/207] Checking AstUpload (V2 Upload)...
"%JRUN%" -ea -cp out org.swelement.ui.AstUpload || set /a FAILED+=1
set /a TOTAL+=1

echo [153/207] Checking AstTableCore (table core)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableCore || set /a FAILED+=1
set /a TOTAL+=1

echo [154/207] Checking AstTableModel...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableModel || set /a FAILED+=1
set /a TOTAL+=1

echo [155/207] Checking AstTableBridgeModel...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableBridgeModel || set /a FAILED+=1
set /a TOTAL+=1

echo [156/207] Checking BoxPlotData...
"%JRUN%" -ea -cp out org.swelement.chart.BoxPlotData || set /a FAILED+=1
set /a TOTAL+=1

echo [157/207] Checking AstRichTooltipManager...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltipManager || set /a FAILED+=1
set /a TOTAL+=1

echo [158/207] Compiling CompositeBoundaryCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\CompositeBoundaryCheck.java >nul 2>nul
set /a TOTAL+=1

echo [159/207] Checking AstFormDialog (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [160/207] Checking AstCrudPage (composite) + boundary...
"%JRUN%" -ea -cp out org.swelement.composite.AstCrudPage || set /a FAILED+=1
"%JRUN%" -cp out CompositeBoundaryCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [161/207] Checking AstKpiBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstKpiBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [162/207] Checking AstMasterDetailView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstMasterDetailView || set /a FAILED+=1
set /a TOTAL+=1

echo [163/207] Checking AstSpcAnalysisPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstSpcAnalysisPage || set /a FAILED+=1
set /a TOTAL+=1

echo [164/207] Checking AstDeviceMonitorView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstDeviceMonitorView || set /a FAILED+=1
set /a TOTAL+=1
echo [165/207] Checking AstWorkOrderReportPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstWorkOrderReportPage || set /a FAILED+=1
set /a TOTAL+=1

echo [166/207] Checking AstBomExplorerView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstBomExplorerView || set /a FAILED+=1
set /a TOTAL+=1

echo [167/207] Checking AstTraceabilityView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstTraceabilityView || set /a FAILED+=1
set /a TOTAL+=1

rem ---- 2026-10-04 清单补全：动态发现（tools/run-checks.py --discover）检出的
rem      漏项 4 个 + main 式辅助校验 3 个。此后新增组件自检建议先跑 --discover 核对。 ----
echo [168/207] Checking DataLoader (composite, discover)...
"%JRUN%" -ea -cp out org.swelement.composite.DataLoader || set /a FAILED+=1
set /a TOTAL+=1

echo [169/207] Checking GlassPane (discover)...
"%JRUN%" -ea -cp out org.swelement.core.GlassPane || set /a FAILED+=1
set /a TOTAL+=1

echo [170/207] Checking PopupPositioner (discover)...
"%JRUN%" -ea -cp out org.swelement.core.PopupPositioner || set /a FAILED+=1
set /a TOTAL+=1

echo [171/207] Checking AnimatedPopup (discover)...
"%JRUN%" -ea -cp out org.swelement.core.AnimatedPopup || set /a FAILED+=1
set /a TOTAL+=1

echo [172/207] Checking AstFilterBar (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFilterBar || set /a FAILED+=1
set /a TOTAL+=1

echo [173/207] Checking ShowcaseSections (demo matrix)...
"%JRUN%" -ea -cp out org.swelement.demo.ShowcaseSections || set /a FAILED+=1
set /a TOTAL+=1

echo [174/207] Checking SampleCodeCheck (sample-code drift gate)...
echo [175/207] Checking AstSkeleton (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstSkeleton || set /a FAILED+=1
set /a TOTAL+=1

echo [176/207] Checking AstSearchInput (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstSearchInput || set /a FAILED+=1
set /a TOTAL+=1

echo [177/207] Checking AstTreeSelect (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreeSelect || set /a FAILED+=1
set /a TOTAL+=1
echo.
"%JRUN%" -cp out org.swelement.demo.SampleCodeCheck || set /a FAILED+=1
set /a TOTAL+=1

echo [178/207] Checking AstShellPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstShellPage || set /a FAILED+=1
set /a TOTAL+=1

echo [179/207] Checking AstFormList (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormList || set /a FAILED+=1
set /a TOTAL+=1

echo [180/207] Checking AstFormDrawer (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [181/207] Checking AstRecordList (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstRecordList || set /a FAILED+=1
set /a TOTAL+=1

echo [182/207] Checking AstSectionCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstSectionCard || set /a FAILED+=1
set /a TOTAL+=1

echo [183/207] Checking AstDescCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstDescCard || set /a FAILED+=1
set /a TOTAL+=1

echo [184/207] Checking AstApprovalView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstApprovalView || set /a FAILED+=1
set /a TOTAL+=1

echo [185/207] Checking AstAndonBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstAndonBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [186/207] Checking AstHandoverLog (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstHandoverLog || set /a FAILED+=1
set /a TOTAL+=1

echo [187/207] Checking AstIqcCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstIqcCard || set /a FAILED+=1
set /a TOTAL+=1

echo [188/207] Checking AstScheduleBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstScheduleBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [189/207] Checking AstChecklistCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstChecklistCard || set /a FAILED+=1
set /a TOTAL+=1

echo [190/207] Checking AstToolLifeView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstToolLifeView || set /a FAILED+=1
set /a TOTAL+=1
echo [191/207] Checking KeyboardInputSource (a11y)...
"%JRUN%" -ea -cp out org.swelement.core.KeyboardInputSource || set /a FAILED+=1
set /a TOTAL+=1
echo [192/207] Checking ModalFocusTrap (a11y)...
"%JRUN%" -ea -cp out org.swelement.core.ModalFocusTrap || set /a FAILED+=1
set /a TOTAL+=1
echo [193/207] Checking KeyboardNavSupport (framework)...
"%JRUN%" -ea -cp out org.swelement.framework.util.KeyboardNavSupport || set /a FAILED+=1
set /a TOTAL+=1
echo [194/207] Checking AstPopconfirm (W1-1)...
"%JRUN%" -ea -cp out org.swelement.ui.AstPopconfirm || set /a FAILED+=1
set /a TOTAL+=1
echo [195/207] Checking AwaitUtil (W0-3)...
"%JRUN%" -ea -cp out org.swelement.framework.util.AwaitUtil || set /a FAILED+=1
set /a TOTAL+=1
echo [196/207] Checking AstBacktop (W1-3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstBacktop || set /a FAILED+=1
set /a TOTAL+=1
echo [197/207] Checking BrandTheme (W3-1)...
"%JRUN%" -ea -cp out org.swelement.core.theme.BrandTheme || set /a FAILED+=1
set /a TOTAL+=1
echo [198/207] Checking Density (W3-2)...
"%JRUN%" -ea -cp out org.swelement.core.theme.Density || set /a FAILED+=1
set /a TOTAL+=1
echo [199/207] Checking AstCommandPalette (W4-1)...
"%JRUN%" -ea -cp out org.swelement.ui.AstCommandPalette || set /a FAILED+=1
set /a TOTAL+=1
echo [200/207] Checking MiniJson (W4-2)...
"%JRUN%" -ea -cp out org.swelement.framework.util.MiniJson || set /a FAILED+=1
set /a TOTAL+=1
echo [201/207] Checking DynamicFormSchema (W4-2)...
"%JRUN%" -ea -cp out org.swelement.ui.DynamicFormSchema || set /a FAILED+=1
set /a TOTAL+=1
echo [202/207] Checking AstColorPicker (W4-3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstColorPicker || set /a FAILED+=1
set /a TOTAL+=1
echo [203/207] Checking AstBindings (A3)...
"%JRUN%" -ea -cp out org.swelement.framework.util.AstBindings || set /a FAILED+=1
set /a TOTAL+=1
echo [204/207] Checking ThemeTokenExporter (N5)...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTokenExporter || set /a FAILED+=1
set /a TOTAL+=1
echo [205/207] Checking AstImage (F6)...
"%JRUN%" -ea -cp out org.swelement.ui.AstImage || set /a FAILED+=1
set /a TOTAL+=1
echo [206/207] Checking AstEllipsis (F6)...
"%JRUN%" -ea -cp out org.swelement.ui.AstEllipsis || set /a FAILED+=1
set /a TOTAL+=1
echo [207/207] Checking ReportExporter (N4)...
"%JRUN%" -ea -cp out org.swelement.framework.util.ReportExporter || set /a FAILED+=1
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

