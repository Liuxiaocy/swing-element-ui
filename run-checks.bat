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

echo [1/215] Checking Java runtime...
"%JRUN%" -version >nul 2>nul || (echo ERROR: java not found & exit /b 1)
set /a TOTAL+=1

echo [2/215] Checking Easing...
"%JRUN%" -ea -cp out org.swelement.core.Easing || set /a FAILED+=1
set /a TOTAL+=1

echo [3/215] Checking AnimationClock...
"%JRUN%" -ea -cp out org.swelement.core.AnimationClock || set /a FAILED+=1
set /a TOTAL+=1


echo [4/215] Checking AstTriStateCheckBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstTriStateCheckBox || set /a FAILED+=1
set /a TOTAL+=1

echo [5/215] Checking AstProgressOverlay...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgressOverlay || set /a FAILED+=1
set /a TOTAL+=1

echo [6/215] Checking AstCircularProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstCircularProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [7/215] Checking AstRichTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltip || set /a FAILED+=1
set /a TOTAL+=1



echo [8/215] Checking ElementDarkTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementDarkTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [9/215] Checking PopupShadow...
"%JRUN%" -ea -cp out org.swelement.core.PopupShadow || set /a FAILED+=1
set /a TOTAL+=1

echo [10/215] Checking Animator...
"%JRUN%" -ea -cp out org.swelement.core.Animator || set /a FAILED+=1
set /a TOTAL+=1

echo [11/215] Checking ElementTheme...
"%JRUN%" -ea -cp out org.swelement.core.ElementTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [12/215] Checking ThemeManager...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeManager || set /a FAILED+=1
set /a TOTAL+=1

echo [13/215] Checking ThemeTransition...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTransition || set /a FAILED+=1
set /a TOTAL+=1

echo [14/215] Checking ElementLightTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementLightTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [15/215] Checking AnimationManager...
"%JRUN%" -ea -cp out org.swelement.core.AnimationManager || set /a FAILED+=1
set /a TOTAL+=1

echo [16/215] Checking SelfCheckBase...
"%JRUN%" -ea -cp out org.swelement.core.SelfCheckBase || set /a FAILED+=1
set /a TOTAL+=1

echo [17/215] Checking PaintingHelper...
"%JRUN%" -ea -cp out org.swelement.framework.util.PaintingHelper || set /a FAILED+=1
set /a TOTAL+=1

echo [18/215] Checking Debouncer...
"%JRUN%" -ea -cp out org.swelement.framework.util.Debouncer || set /a FAILED+=1
set /a TOTAL+=1

echo [19/215] Checking Throttler...
"%JRUN%" -ea -cp out org.swelement.framework.util.Throttler || set /a FAILED+=1
set /a TOTAL+=1

echo [20/215] Checking AsyncTasks...
"%JRUN%" -ea -cp out org.swelement.framework.AsyncTasks || set /a FAILED+=1
set /a TOTAL+=1

echo [21/215] Checking TableExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.TableExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [22/215] Checking AstContextMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstContextMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [23/215] Checking AstMessages...
"%JRUN%" -ea -cp out org.swelement.framework.util.AstMessages || set /a FAILED+=1
set /a TOTAL+=1

echo [24/215] Checking AstAbstractComponent...
"%JRUN%" -ea -cp out org.swelement.framework.AstAbstractComponent || set /a FAILED+=1
set /a TOTAL+=1


echo [25/215] Checking AstCloseButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstCloseButton || set /a FAILED+=1
set /a TOTAL+=1

echo [26/215] Checking AstTag...
"%JRUN%" -ea -cp out org.swelement.ui.AstTag || set /a FAILED+=1
set /a TOTAL+=1

echo [27/215] Checking AstAlert...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlert || set /a FAILED+=1
set /a TOTAL+=1

echo [28/215] Checking AstSwitch...
"%JRUN%" -ea -cp out org.swelement.ui.AstSwitch || set /a FAILED+=1
set /a TOTAL+=1

echo [29/215] Checking AstRadio...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadio || set /a FAILED+=1
set /a TOTAL+=1

echo [30/215] Checking AstCheckbox...
"%JRUN%" -ea -cp out org.swelement.ui.AstCheckbox || set /a FAILED+=1
set /a TOTAL+=1

echo [31/215] Checking AstButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstButton || set /a FAILED+=1
set /a TOTAL+=1

echo [32/215] Checking AstTextArea...
"%JRUN%" -ea -cp out org.swelement.ui.AstTextArea || set /a FAILED+=1
set /a TOTAL+=1

echo [33/215] Checking AstInput...
"%JRUN%" -ea -cp out org.swelement.ui.AstInput || set /a FAILED+=1
set /a TOTAL+=1

echo [34/215] Checking AstInputNumber...
"%JRUN%" -ea -cp out org.swelement.ui.AstInputNumber || set /a FAILED+=1
set /a TOTAL+=1

echo [35/215] Checking AstSelect...
"%JRUN%" -ea -cp out org.swelement.ui.AstSelect || set /a FAILED+=1
set /a TOTAL+=1

echo [36/215] Checking AstDatePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstDatePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [37/215] Checking AstSteps...
"%JRUN%" -ea -cp out org.swelement.ui.AstSteps || set /a FAILED+=1
set /a TOTAL+=1

echo [38/215] Checking AstBreadcrumb...
"%JRUN%" -ea -cp out org.swelement.ui.AstBreadcrumb || set /a FAILED+=1
set /a TOTAL+=1

echo [39/215] Checking AstTabs...
"%JRUN%" -ea -cp out org.swelement.ui.AstTabs || set /a FAILED+=1
set /a TOTAL+=1

echo [40/215] Checking AstPagination...
"%JRUN%" -ea -cp out org.swelement.ui.AstPagination || set /a FAILED+=1
set /a TOTAL+=1

echo [41/215] Checking AstCollapse...
"%JRUN%" -ea -cp out org.swelement.ui.AstCollapse || set /a FAILED+=1
set /a TOTAL+=1

echo [42/215] Checking AstLoading...
"%JRUN%" -ea -cp out org.swelement.ui.AstLoading || set /a FAILED+=1
set /a TOTAL+=1

echo [43/215] Checking AstTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstTooltip || set /a FAILED+=1
set /a TOTAL+=1

echo [44/215] Checking AstPopover...
"%JRUN%" -ea -cp out org.swelement.ui.AstPopover || set /a FAILED+=1
set /a TOTAL+=1

echo [45/215] Checking AstMessage...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessage || set /a FAILED+=1
set /a TOTAL+=1

echo [46/215] Checking AstDialog...
"%JRUN%" -ea -cp out org.swelement.ui.AstDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [47/215] Checking AstIcon...
"%JRUN%" -ea -cp out org.swelement.ui.AstIcon || set /a FAILED+=1
set /a TOTAL+=1

echo [48/215] Checking AstAvatar...
"%JRUN%" -ea -cp out org.swelement.ui.AstAvatar || set /a FAILED+=1
set /a TOTAL+=1

echo [49/215] Checking AstBadge...
"%JRUN%" -ea -cp out org.swelement.ui.AstBadge || set /a FAILED+=1
set /a TOTAL+=1

echo [50/215] Checking AstProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [51/215] Checking AstDivider...
"%JRUN%" -ea -cp out org.swelement.ui.AstDivider || set /a FAILED+=1
set /a TOTAL+=1

echo [52/215] Checking AstTimeline...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimeline || set /a FAILED+=1
set /a TOTAL+=1

echo [53/215] Checking AstCard...
"%JRUN%" -ea -cp out org.swelement.ui.AstCard || set /a FAILED+=1
set /a TOTAL+=1

echo [54/215] Checking AstCalendar...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendar || set /a FAILED+=1
set /a TOTAL+=1

echo [55/215] Checking AstCarousel...
"%JRUN%" -ea -cp out org.swelement.ui.AstCarousel || set /a FAILED+=1
set /a TOTAL+=1

echo [56/215] Checking AstTree...
"%JRUN%" -ea -cp out org.swelement.ui.AstTree || set /a FAILED+=1
set /a TOTAL+=1

echo [57/215] Checking AstTable...
"%JRUN%" -ea -cp out org.swelement.ui.AstTable || set /a FAILED+=1
set /a TOTAL+=1

echo [58/215] Checking AstContainer...
"%JRUN%" -ea -cp out org.swelement.ui.AstContainer || set /a FAILED+=1
set /a TOTAL+=1

echo [59/215] Checking AstSlider...
"%JRUN%" -ea -cp out org.swelement.ui.AstSlider || set /a FAILED+=1
set /a TOTAL+=1

echo [60/215] Checking AstRate...
"%JRUN%" -ea -cp out org.swelement.ui.AstRate || set /a FAILED+=1
set /a TOTAL+=1

echo [61/215] Checking AstMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [62/215] Checking AstForm...
"%JRUN%" -ea -cp out org.swelement.ui.AstForm || set /a FAILED+=1
set /a TOTAL+=1

echo [63/215] Checking AstDropdown...
"%JRUN%" -ea -cp out org.swelement.ui.AstDropdown || set /a FAILED+=1
set /a TOTAL+=1

echo [64/215] Checking AstTimePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [65/215] Checking AstCascader...
"%JRUN%" -ea -cp out org.swelement.ui.AstCascader || set /a FAILED+=1
set /a TOTAL+=1

echo [66/215] Checking AstTransfer...
"%JRUN%" -ea -cp out org.swelement.ui.AstTransfer || set /a FAILED+=1
set /a TOTAL+=1

echo [67/215] Checking AstMessageBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessageBox || set /a FAILED+=1
set /a TOTAL+=1

echo [68/215] Checking AstDrawer...
"%JRUN%" -ea -cp out org.swelement.ui.AstDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [69/215] Checking AstEmpty...
"%JRUN%" -ea -cp out org.swelement.ui.AstEmpty || set /a FAILED+=1
set /a TOTAL+=1

echo [70/215] Checking AstNotification...
"%JRUN%" -ea -cp out org.swelement.ui.AstNotification || set /a FAILED+=1
set /a TOTAL+=1

echo [71/215] Checking AstSegmented...
"%JRUN%" -ea -cp out org.swelement.ui.AstSegmented || set /a FAILED+=1
set /a TOTAL+=1

echo [72/215] Checking AstSplitButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplitButton || set /a FAILED+=1
set /a TOTAL+=1

echo [73/215] Checking AstFloatField...
"%JRUN%" -ea -cp out org.swelement.ui.AstFloatField || set /a FAILED+=1
set /a TOTAL+=1

echo [74/215] Checking AstStyledLabel...
"%JRUN%" -ea -cp out org.swelement.ui.AstStyledLabel || set /a FAILED+=1
set /a TOTAL+=1

echo [75/215] Checking AstAutoComplete...
"%JRUN%" -ea -cp out org.swelement.ui.AstAutoComplete || set /a FAILED+=1
set /a TOTAL+=1


echo [76/215] Checking ComponentShowcase...
"%JRUN%" -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck || set /a FAILED+=1
set /a TOTAL+=1


echo [77/215] Checking LinearScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearScale || set /a FAILED+=1
set /a TOTAL+=1

echo [78/215] Checking CategoryScale...
"%JRUN%" -ea -cp out org.swelement.chart.CategoryScale || set /a FAILED+=1
set /a TOTAL+=1

echo [79/215] Checking Series...
"%JRUN%" -ea -cp out org.swelement.chart.Series || set /a FAILED+=1
set /a TOTAL+=1

echo [80/215] Checking ChartData...
"%JRUN%" -ea -cp out org.swelement.chart.ChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [81/215] Checking ChartPalette...
"%JRUN%" -ea -cp out org.swelement.chart.ChartPalette || set /a FAILED+=1
set /a TOTAL+=1

echo [82/215] Checking SpcStatistics...
"%JRUN%" -ea -cp out org.swelement.chart.SpcStatistics || set /a FAILED+=1
set /a TOTAL+=1

echo [83/215] Checking AstChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstChart || set /a FAILED+=1
set /a TOTAL+=1

echo [84/215] Checking AstBarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [85/215] Checking AstLineChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstLineChart || set /a FAILED+=1
set /a TOTAL+=1

echo [86/215] Checking AstControlChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstControlChart || set /a FAILED+=1
set /a TOTAL+=1

echo [87/215] Checking AstPieChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstPieChart || set /a FAILED+=1
set /a TOTAL+=1

echo [88/215] Checking AstSparkline...
"%JRUN%" -ea -cp out org.swelement.ui.AstSparkline || set /a FAILED+=1
set /a TOTAL+=1

echo [89/215] Checking AstStatistic...
"%JRUN%" -ea -cp out org.swelement.ui.AstStatistic || set /a FAILED+=1
set /a TOTAL+=1

echo [90/215] Compiling DocSnippetCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\DocSnippetCheck.java >nul 2>nul
set /a TOTAL+=1

echo [91/215] Checking docs consistency (snippets / links / commands)...
"%JRUN%" -cp out DocSnippetCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [92/215] Checking PolarCoord...
"%JRUN%" -ea -cp out org.swelement.chart.PolarCoord || set /a FAILED+=1
set /a TOTAL+=1

echo [93/215] Checking XYSeries...
"%JRUN%" -ea -cp out org.swelement.chart.XYSeries || set /a FAILED+=1
set /a TOTAL+=1

echo [94/215] Checking XYChartData...
"%JRUN%" -ea -cp out org.swelement.chart.XYChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [95/215] Checking AstRadarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [96/215] Checking AstScatterChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstScatterChart || set /a FAILED+=1
set /a TOTAL+=1

echo [97/215] Checking AstGauge...
"%JRUN%" -ea -cp out org.swelement.ui.AstGauge || set /a FAILED+=1
set /a TOTAL+=1

echo [98/215] Checking AstBulletChart (batch 33)...
"%JRUN%" -ea -cp out org.swelement.ui.AstBulletChart || set /a FAILED+=1
set /a TOTAL+=1

echo [99/215] Checking LinearColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [100/215] Checking HeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.HeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [101/215] Checking CalendarHeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.CalendarHeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [102/215] Checking AstHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [103/215] Checking AstCalendarHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendarHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [104/215] Checking AstFunnel...
"%JRUN%" -ea -cp out org.swelement.ui.AstFunnel || set /a FAILED+=1
set /a TOTAL+=1

echo [105/215] Checking ColorMode...
"%JRUN%" -ea -cp out org.swelement.chart.ColorMode || set /a FAILED+=1
set /a TOTAL+=1

echo [106/215] Checking Candle...
"%JRUN%" -ea -cp out org.swelement.chart.Candle || set /a FAILED+=1
set /a TOTAL+=1

echo [107/215] Checking CandleData...
"%JRUN%" -ea -cp out org.swelement.chart.CandleData || set /a FAILED+=1
set /a TOTAL+=1

echo [108/215] Checking ChartZoom...
"%JRUN%" -ea -cp out org.swelement.chart.ChartZoom || set /a FAILED+=1
set /a TOTAL+=1

echo [109/215] Checking AstCandlestickChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstCandlestickChart || set /a FAILED+=1
set /a TOTAL+=1

echo [110/215] Checking AstBoxPlotChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBoxPlotChart || set /a FAILED+=1
set /a TOTAL+=1

echo [111/215] Checking AstWaterfallChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaterfallChart || set /a FAILED+=1
set /a TOTAL+=1

echo [112/215] Checking TreemapNode...
"%JRUN%" -ea -cp out org.swelement.chart.TreemapNode || set /a FAILED+=1
set /a TOTAL+=1

echo [113/215] Checking Squarify...
"%JRUN%" -ea -cp out org.swelement.chart.Squarify || set /a FAILED+=1
set /a TOTAL+=1

echo [114/215] Checking SankeyData...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyData || set /a FAILED+=1
set /a TOTAL+=1

echo [115/215] Checking SankeyLayout...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyLayout || set /a FAILED+=1
set /a TOTAL+=1

echo [116/215] Checking AstTreemap...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreemap || set /a FAILED+=1
set /a TOTAL+=1

echo [117/215] Checking AstSankey...
"%JRUN%" -ea -cp out org.swelement.ui.AstSankey || set /a FAILED+=1
set /a TOTAL+=1

echo [118/215] Checking LogColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LogColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [119/215] Checking QuantileColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.QuantileColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [120/215] Checking ChartExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.ChartExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [121/215] Checking Space...
"%JRUN%" -ea -cp out org.swelement.core.theme.Space || set /a FAILED+=1
set /a TOTAL+=1

echo [122/215] Checking SizeTier...
"%JRUN%" -ea -cp out org.swelement.core.theme.SizeTier || set /a FAILED+=1
set /a TOTAL+=1

echo [123/215] Checking AstSpace...
"%JRUN%" -ea -cp out org.swelement.ui.AstSpace || set /a FAILED+=1
set /a TOTAL+=1

echo [124/215] Checking AstRow...
"%JRUN%" -ea -cp out org.swelement.ui.AstRow || set /a FAILED+=1
set /a TOTAL+=1

echo [125/215] Checking AstColumn...
"%JRUN%" -ea -cp out org.swelement.ui.AstColumn || set /a FAILED+=1
set /a TOTAL+=1

echo [126/215] Checking AstPanel...
"%JRUN%" -ea -cp out org.swelement.ui.AstPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [127/215] Checking AstSection...
"%JRUN%" -ea -cp out org.swelement.ui.AstSection || set /a FAILED+=1
set /a TOTAL+=1

echo [128/215] Checking AstGrid...
"%JRUN%" -ea -cp out org.swelement.ui.AstGrid || set /a FAILED+=1
set /a TOTAL+=1

echo [129/215] Checking AstListPage...
"%JRUN%" -ea -cp out org.swelement.ui.AstListPage || set /a FAILED+=1
set /a TOTAL+=1

echo [130/215] Checking AstSplit...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplit || set /a FAILED+=1
set /a TOTAL+=1

echo [131/215] Checking WaferMapData...
"%JRUN%" -ea -cp out org.swelement.chart.WaferMapData || set /a FAILED+=1
set /a TOTAL+=1

echo [132/215] Checking AstWaferMap...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaferMap || set /a FAILED+=1
set /a TOTAL+=1

echo [133/215] Checking GanttBar (P2-B)...
"%JRUN%" -ea -cp out org.swelement.chart.GanttBar || set /a FAILED+=1
set /a TOTAL+=1

echo [134/215] Checking GanttData (P2-B)...
"%JRUN%" -ea -cp out org.swelement.chart.GanttData || set /a FAILED+=1
set /a TOTAL+=1

echo [135/215] Checking AstGantt (P2-B)...
"%JRUN%" -ea -cp out org.swelement.ui.AstGantt || set /a FAILED+=1
set /a TOTAL+=1

echo [136/215] Checking AstParetoChart (P2-C)...
"%JRUN%" -ea -cp out org.swelement.ui.AstParetoChart || set /a FAILED+=1
set /a TOTAL+=1

echo [137/215] Checking AstDescriptions (P2-D)...
"%JRUN%" -ea -cp out org.swelement.ui.AstDescriptions || set /a FAILED+=1
set /a TOTAL+=1

echo [138/215] Checking AstScanField (P2-E)...
"%JRUN%" -ea -cp out org.swelement.ui.AstScanField || set /a FAILED+=1
echo [139/215] Checking AstBarcode (batch 26)...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarcode || set /a FAILED+=1
set /a TOTAL+=1
echo [140/215] Checking AstQrCode (batch 27)...
"%JRUN%" -ea -cp out org.swelement.ui.AstQrCode || set /a FAILED+=1
set /a TOTAL+=1

echo [141/215] Checking AstWatermark (batch 32)...
"%JRUN%" -ea -cp out org.swelement.ui.AstWatermark || set /a FAILED+=1
set /a TOTAL+=1

echo [142/215] Checking AstTour (batch 39)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTour || set /a FAILED+=1
set /a TOTAL+=1

echo [143/215] Checking AstResult (batch 45)...
"%JRUN%" -ea -cp out org.swelement.ui.AstResult || set /a FAILED+=1
set /a TOTAL+=1

echo [144/215] Checking AstFloatButton (batch 46)...
"%JRUN%" -ea -cp out org.swelement.ui.AstFloatButton || set /a FAILED+=1
set /a TOTAL+=1

echo [145/215] Checking AstAnchor (batch 48)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAnchor || set /a FAILED+=1
set /a TOTAL+=1

echo [146/215] Checking AstAffix (batch 51)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAffix || set /a FAILED+=1
set /a TOTAL+=1

echo [147/215] Checking AstAvatarGroup (batch 52)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAvatarGroup || set /a FAILED+=1
set /a TOTAL+=1
set /a TOTAL+=1

echo [148/215] Checking PrintUtil (P2-F)...
"%JRUN%" -ea -cp out org.swelement.framework.util.PrintUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [149/215] Checking AstAlarmPanel (P3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlarmPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [150/215] Checking AstDynamicForm (B3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstDynamicForm || set /a FAILED+=1
set /a TOTAL+=1

echo [151/215] Checking AstWizard (B3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstWizard || set /a FAILED+=1
set /a TOTAL+=1


echo [152/215] Checking AstUpload (V2 Upload)...
"%JRUN%" -ea -cp out org.swelement.ui.AstUpload || set /a FAILED+=1
set /a TOTAL+=1

echo [153/215] Checking AstTableCore (table core)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableCore || set /a FAILED+=1
set /a TOTAL+=1

echo [154/215] Checking AstTableModel...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableModel || set /a FAILED+=1
set /a TOTAL+=1

echo [155/215] Checking AstTableBridgeModel...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableBridgeModel || set /a FAILED+=1
set /a TOTAL+=1

echo [156/215] Checking BoxPlotData...
"%JRUN%" -ea -cp out org.swelement.chart.BoxPlotData || set /a FAILED+=1
set /a TOTAL+=1

echo [157/215] Checking AstRichTooltipManager...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltipManager || set /a FAILED+=1
set /a TOTAL+=1

echo [158/215] Compiling CompositeBoundaryCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\CompositeBoundaryCheck.java >nul 2>nul
set /a TOTAL+=1

echo [159/215] Checking AstFormDialog (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [160/215] Checking AstCrudPage (composite) + boundary...
"%JRUN%" -ea -cp out org.swelement.composite.AstCrudPage || set /a FAILED+=1
"%JRUN%" -cp out CompositeBoundaryCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [161/215] Checking AstKpiBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstKpiBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [162/215] Checking AstMasterDetailView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstMasterDetailView || set /a FAILED+=1
set /a TOTAL+=1

echo [163/215] Checking AstSpcAnalysisPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstSpcAnalysisPage || set /a FAILED+=1
set /a TOTAL+=1

echo [164/215] Checking AstDeviceMonitorView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstDeviceMonitorView || set /a FAILED+=1
set /a TOTAL+=1
echo [165/215] Checking AstWorkOrderReportPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstWorkOrderReportPage || set /a FAILED+=1
set /a TOTAL+=1

echo [166/215] Checking AstBomExplorerView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstBomExplorerView || set /a FAILED+=1
set /a TOTAL+=1

echo [167/215] Checking AstTraceabilityView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstTraceabilityView || set /a FAILED+=1
set /a TOTAL+=1

rem ---- 2026-10-04 清单补全：动态发现（tools/run-checks.py --discover）检出的
rem      漏项 4 个 + main 式辅助校验 3 个。此后新增组件自检建议先跑 --discover 核对。 ----
echo [168/215] Checking DataLoader (composite, discover)...
"%JRUN%" -ea -cp out org.swelement.composite.DataLoader || set /a FAILED+=1
set /a TOTAL+=1

echo [169/215] Checking GlassPane (discover)...
"%JRUN%" -ea -cp out org.swelement.core.GlassPane || set /a FAILED+=1
set /a TOTAL+=1

echo [170/215] Checking PopupPositioner (discover)...
"%JRUN%" -ea -cp out org.swelement.core.PopupPositioner || set /a FAILED+=1
set /a TOTAL+=1

echo [171/215] Checking AnimatedPopup (discover)...
"%JRUN%" -ea -cp out org.swelement.core.AnimatedPopup || set /a FAILED+=1
set /a TOTAL+=1

echo [172/215] Checking AstFilterBar (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFilterBar || set /a FAILED+=1
set /a TOTAL+=1

echo [173/215] Checking ShowcaseSections (demo matrix)...
"%JRUN%" -ea -cp out org.swelement.demo.ShowcaseSections || set /a FAILED+=1
set /a TOTAL+=1

echo [174/215] Checking SampleCodeCheck (sample-code drift gate)...
echo [175/215] Checking AstSkeleton (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstSkeleton || set /a FAILED+=1
set /a TOTAL+=1

echo [176/215] Checking AstSearchInput (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstSearchInput || set /a FAILED+=1
set /a TOTAL+=1

echo [177/215] Checking AstTreeSelect (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreeSelect || set /a FAILED+=1
set /a TOTAL+=1
echo.
"%JRUN%" -cp out org.swelement.demo.SampleCodeCheck || set /a FAILED+=1
set /a TOTAL+=1

echo [178/215] Checking AstShellPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstShellPage || set /a FAILED+=1
set /a TOTAL+=1

echo [179/215] Checking AstFormList (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormList || set /a FAILED+=1
set /a TOTAL+=1

echo [180/215] Checking AstFormDrawer (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [181/215] Checking AstRecordList (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstRecordList || set /a FAILED+=1
set /a TOTAL+=1

echo [182/215] Checking AstSectionCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstSectionCard || set /a FAILED+=1
set /a TOTAL+=1

echo [183/215] Checking AstDescCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstDescCard || set /a FAILED+=1
set /a TOTAL+=1

echo [184/215] Checking AstApprovalView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstApprovalView || set /a FAILED+=1
set /a TOTAL+=1

echo [185/215] Checking AstAndonBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstAndonBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [186/215] Checking AstHandoverLog (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstHandoverLog || set /a FAILED+=1
set /a TOTAL+=1

echo [187/215] Checking AstIqcCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstIqcCard || set /a FAILED+=1
set /a TOTAL+=1

echo [188/215] Checking AstScheduleBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstScheduleBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [189/215] Checking AstChecklistCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstChecklistCard || set /a FAILED+=1
set /a TOTAL+=1

echo [190/215] Checking AstToolLifeView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstToolLifeView || set /a FAILED+=1
set /a TOTAL+=1
echo [191/215] Checking KeyboardInputSource (a11y)...
"%JRUN%" -ea -cp out org.swelement.core.KeyboardInputSource || set /a FAILED+=1
set /a TOTAL+=1
echo [192/215] Checking ModalFocusTrap (a11y)...
"%JRUN%" -ea -cp out org.swelement.core.ModalFocusTrap || set /a FAILED+=1
set /a TOTAL+=1
echo [193/215] Checking KeyboardNavSupport (framework)...
"%JRUN%" -ea -cp out org.swelement.framework.util.KeyboardNavSupport || set /a FAILED+=1
set /a TOTAL+=1
echo [194/215] Checking AstPopconfirm (W1-1)...
"%JRUN%" -ea -cp out org.swelement.ui.AstPopconfirm || set /a FAILED+=1
set /a TOTAL+=1
echo [195/215] Checking AwaitUtil (W0-3)...
"%JRUN%" -ea -cp out org.swelement.framework.util.AwaitUtil || set /a FAILED+=1
set /a TOTAL+=1
echo [196/215] Checking AstBacktop (W1-3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstBacktop || set /a FAILED+=1
set /a TOTAL+=1
echo [197/215] Checking BrandTheme (W3-1)...
"%JRUN%" -ea -cp out org.swelement.core.theme.BrandTheme || set /a FAILED+=1
set /a TOTAL+=1
echo [198/215] Checking Density (W3-2)...
"%JRUN%" -ea -cp out org.swelement.core.theme.Density || set /a FAILED+=1
set /a TOTAL+=1
echo [199/215] Checking AstCommandPalette (W4-1)...
"%JRUN%" -ea -cp out org.swelement.ui.AstCommandPalette || set /a FAILED+=1
set /a TOTAL+=1
echo [200/215] Checking MiniJson (W4-2)...
"%JRUN%" -ea -cp out org.swelement.framework.util.MiniJson || set /a FAILED+=1
set /a TOTAL+=1
echo [201/215] Checking DynamicFormSchema (W4-2)...
"%JRUN%" -ea -cp out org.swelement.ui.DynamicFormSchema || set /a FAILED+=1
set /a TOTAL+=1
echo [202/215] Checking AstColorPicker (W4-3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstColorPicker || set /a FAILED+=1
set /a TOTAL+=1
echo [203/215] Checking AstBindings (A3)...
"%JRUN%" -ea -cp out org.swelement.framework.util.AstBindings || set /a FAILED+=1
set /a TOTAL+=1
echo [204/215] Checking ThemeTokenExporter (N5)...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTokenExporter || set /a FAILED+=1
set /a TOTAL+=1
echo [205/215] Checking AstImage (F6)...
"%JRUN%" -ea -cp out org.swelement.ui.AstImage || set /a FAILED+=1
set /a TOTAL+=1
echo [206/215] Checking AstEllipsis (F6)...
"%JRUN%" -ea -cp out org.swelement.ui.AstEllipsis || set /a FAILED+=1
set /a TOTAL+=1
echo [207/215] Checking ReportExporter (N4)...
"%JRUN%" -ea -cp out org.swelement.framework.util.ReportExporter || set /a FAILED+=1
set /a TOTAL+=1
echo [208/215] Checking AstMentions (F8)...
"%JRUN%" -ea -cp out org.swelement.ui.AstMentions || set /a FAILED+=1
set /a TOTAL+=1
echo [209/215] CatalogGen --verify（docs/generated 与源同步）
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\CatalogGen.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -cp out CatalogGen --verify || set /a FAILED+=1
set /a TOTAL+=1
echo [210/215] CatalogGen selfCheck
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\CatalogGen.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out CatalogGen --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [211/215] UiVerifyTool selfCheck（agent 组件自检子进程，~10s 属正常）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\agent\UiVerifyTool.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.agent.UiVerifyTool --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [212/215] UiRenderTool selfCheck（L1+L3 渲染+快照+输出白名单）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\agent\CatalogRef.java src\org\swelement\agent\UiRenderTool.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.agent.UiRenderTool --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [213/215] CatalogTool selfCheck（组件目录查询）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\agent\CatalogRef.java src\org\swelement\agent\CatalogTool.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.agent.CatalogTool --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [214/215] ThemeTool selfCheck（主题/对比度预检）
"%JAVAC%" -encoding UTF-8 -cp out -d out src\org\swelement\agent\ThemeTool.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.agent.ThemeTool --selfcheck || set /a FAILED+=1
set /a TOTAL+=1
echo [215/215] McpServer selfCheck（stdio MCP server，7 工具映射四件套）
if not exist mcp-server\classes mkdir mcp-server\classes
"%JAVAC%" -encoding UTF-8 -cp out -d mcp-server\classes mcp-server\src\org\swelement\mcp\McpServer.java >nul 2>nul || set /a FAILED+=1
"%JRUN%" -ea -cp "out;mcp-server\classes" org.swelement.mcp.McpServer --selfcheck || set /a FAILED+=1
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

