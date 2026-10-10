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

echo [1/178] Checking Java runtime...
"%JRUN%" -version >nul 2>nul || (echo ERROR: java not found & exit /b 1)
set /a TOTAL+=1

echo [2/178] Checking Easing...
"%JRUN%" -ea -cp out org.swelement.core.Easing || set /a FAILED+=1
set /a TOTAL+=1

echo [3/178] Checking AnimationClock...
"%JRUN%" -ea -cp out org.swelement.core.AnimationClock || set /a FAILED+=1
set /a TOTAL+=1


echo [4/178] Checking AstTriStateCheckBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstTriStateCheckBox || set /a FAILED+=1
set /a TOTAL+=1

echo [5/178] Checking AstProgressOverlay...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgressOverlay || set /a FAILED+=1
set /a TOTAL+=1

echo [6/178] Checking AstCircularProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstCircularProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [7/178] Checking AstRichTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltip || set /a FAILED+=1
set /a TOTAL+=1



echo [8/178] Checking ElementDarkTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementDarkTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [9/178] Checking PopupShadow...
"%JRUN%" -ea -cp out org.swelement.core.PopupShadow || set /a FAILED+=1
set /a TOTAL+=1

echo [10/178] Checking Animator...
"%JRUN%" -ea -cp out org.swelement.core.Animator || set /a FAILED+=1
set /a TOTAL+=1

echo [11/178] Checking ElementTheme...
"%JRUN%" -ea -cp out org.swelement.core.ElementTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [12/178] Checking ThemeManager...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeManager || set /a FAILED+=1
set /a TOTAL+=1

echo [13/178] Checking ThemeTransition...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTransition || set /a FAILED+=1
set /a TOTAL+=1

echo [14/178] Checking ElementLightTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementLightTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [15/178] Checking AnimationManager...
"%JRUN%" -ea -cp out org.swelement.core.AnimationManager || set /a FAILED+=1
set /a TOTAL+=1

echo [16/178] Checking SelfCheckBase...
"%JRUN%" -ea -cp out org.swelement.core.SelfCheckBase || set /a FAILED+=1
set /a TOTAL+=1

echo [17/178] Checking PaintingHelper...
"%JRUN%" -ea -cp out org.swelement.framework.util.PaintingHelper || set /a FAILED+=1
set /a TOTAL+=1

echo [18/178] Checking Debouncer...
"%JRUN%" -ea -cp out org.swelement.framework.util.Debouncer || set /a FAILED+=1
set /a TOTAL+=1

echo [19/178] Checking Throttler...
"%JRUN%" -ea -cp out org.swelement.framework.util.Throttler || set /a FAILED+=1
set /a TOTAL+=1

echo [20/178] Checking AsyncTasks...
"%JRUN%" -ea -cp out org.swelement.framework.AsyncTasks || set /a FAILED+=1
set /a TOTAL+=1

echo [21/178] Checking TableExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.TableExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [22/178] Checking AstContextMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstContextMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [23/178] Checking AstMessages...
"%JRUN%" -ea -cp out org.swelement.framework.util.AstMessages || set /a FAILED+=1
set /a TOTAL+=1

echo [24/178] Checking AstAbstractComponent...
"%JRUN%" -ea -cp out org.swelement.framework.AstAbstractComponent || set /a FAILED+=1
set /a TOTAL+=1


echo [25/178] Checking AstCloseButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstCloseButton || set /a FAILED+=1
set /a TOTAL+=1

echo [26/178] Checking AstTag...
"%JRUN%" -ea -cp out org.swelement.ui.AstTag || set /a FAILED+=1
set /a TOTAL+=1

echo [27/178] Checking AstAlert...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlert || set /a FAILED+=1
set /a TOTAL+=1

echo [28/178] Checking AstSwitch...
"%JRUN%" -ea -cp out org.swelement.ui.AstSwitch || set /a FAILED+=1
set /a TOTAL+=1

echo [29/178] Checking AstRadio...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadio || set /a FAILED+=1
set /a TOTAL+=1

echo [30/178] Checking AstCheckbox...
"%JRUN%" -ea -cp out org.swelement.ui.AstCheckbox || set /a FAILED+=1
set /a TOTAL+=1

echo [31/178] Checking AstButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstButton || set /a FAILED+=1
set /a TOTAL+=1

echo [32/178] Checking AstTextArea...
"%JRUN%" -ea -cp out org.swelement.ui.AstTextArea || set /a FAILED+=1
set /a TOTAL+=1

echo [33/178] Checking AstInput...
"%JRUN%" -ea -cp out org.swelement.ui.AstInput || set /a FAILED+=1
set /a TOTAL+=1

echo [34/178] Checking AstInputNumber...
"%JRUN%" -ea -cp out org.swelement.ui.AstInputNumber || set /a FAILED+=1
set /a TOTAL+=1

echo [35/178] Checking AstSelect...
"%JRUN%" -ea -cp out org.swelement.ui.AstSelect || set /a FAILED+=1
set /a TOTAL+=1

echo [36/178] Checking AstDatePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstDatePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [37/178] Checking AstSteps...
"%JRUN%" -ea -cp out org.swelement.ui.AstSteps || set /a FAILED+=1
set /a TOTAL+=1

echo [38/178] Checking AstBreadcrumb...
"%JRUN%" -ea -cp out org.swelement.ui.AstBreadcrumb || set /a FAILED+=1
set /a TOTAL+=1

echo [39/178] Checking AstTabs...
"%JRUN%" -ea -cp out org.swelement.ui.AstTabs || set /a FAILED+=1
set /a TOTAL+=1

echo [40/178] Checking AstPagination...
"%JRUN%" -ea -cp out org.swelement.ui.AstPagination || set /a FAILED+=1
set /a TOTAL+=1

echo [41/178] Checking AstCollapse...
"%JRUN%" -ea -cp out org.swelement.ui.AstCollapse || set /a FAILED+=1
set /a TOTAL+=1

echo [42/178] Checking AstLoading...
"%JRUN%" -ea -cp out org.swelement.ui.AstLoading || set /a FAILED+=1
set /a TOTAL+=1

echo [43/178] Checking AstTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstTooltip || set /a FAILED+=1
set /a TOTAL+=1

echo [44/178] Checking AstPopover...
"%JRUN%" -ea -cp out org.swelement.ui.AstPopover || set /a FAILED+=1
set /a TOTAL+=1

echo [45/178] Checking AstMessage...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessage || set /a FAILED+=1
set /a TOTAL+=1

echo [46/178] Checking AstDialog...
"%JRUN%" -ea -cp out org.swelement.ui.AstDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [47/178] Checking AstIcon...
"%JRUN%" -ea -cp out org.swelement.ui.AstIcon || set /a FAILED+=1
set /a TOTAL+=1

echo [48/178] Checking AstAvatar...
"%JRUN%" -ea -cp out org.swelement.ui.AstAvatar || set /a FAILED+=1
set /a TOTAL+=1

echo [49/178] Checking AstBadge...
"%JRUN%" -ea -cp out org.swelement.ui.AstBadge || set /a FAILED+=1
set /a TOTAL+=1

echo [50/178] Checking AstProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [51/178] Checking AstDivider...
"%JRUN%" -ea -cp out org.swelement.ui.AstDivider || set /a FAILED+=1
set /a TOTAL+=1

echo [52/178] Checking AstTimeline...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimeline || set /a FAILED+=1
set /a TOTAL+=1

echo [53/178] Checking AstCard...
"%JRUN%" -ea -cp out org.swelement.ui.AstCard || set /a FAILED+=1
set /a TOTAL+=1

echo [54/178] Checking AstCalendar...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendar || set /a FAILED+=1
set /a TOTAL+=1

echo [55/178] Checking AstCarousel...
"%JRUN%" -ea -cp out org.swelement.ui.AstCarousel || set /a FAILED+=1
set /a TOTAL+=1

echo [56/178] Checking AstTree...
"%JRUN%" -ea -cp out org.swelement.ui.AstTree || set /a FAILED+=1
set /a TOTAL+=1

echo [57/178] Checking AstTable...
"%JRUN%" -ea -cp out org.swelement.ui.AstTable || set /a FAILED+=1
set /a TOTAL+=1

echo [58/178] Checking AstContainer...
"%JRUN%" -ea -cp out org.swelement.ui.AstContainer || set /a FAILED+=1
set /a TOTAL+=1

echo [59/178] Checking AstSlider...
"%JRUN%" -ea -cp out org.swelement.ui.AstSlider || set /a FAILED+=1
set /a TOTAL+=1

echo [60/178] Checking AstRate...
"%JRUN%" -ea -cp out org.swelement.ui.AstRate || set /a FAILED+=1
set /a TOTAL+=1

echo [61/178] Checking AstMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [62/178] Checking AstForm...
"%JRUN%" -ea -cp out org.swelement.ui.AstForm || set /a FAILED+=1
set /a TOTAL+=1

echo [63/178] Checking AstDropdown...
"%JRUN%" -ea -cp out org.swelement.ui.AstDropdown || set /a FAILED+=1
set /a TOTAL+=1

echo [64/178] Checking AstTimePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [65/178] Checking AstCascader...
"%JRUN%" -ea -cp out org.swelement.ui.AstCascader || set /a FAILED+=1
set /a TOTAL+=1

echo [66/178] Checking AstTransfer...
"%JRUN%" -ea -cp out org.swelement.ui.AstTransfer || set /a FAILED+=1
set /a TOTAL+=1

echo [67/178] Checking AstMessageBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessageBox || set /a FAILED+=1
set /a TOTAL+=1

echo [68/178] Checking AstDrawer...
"%JRUN%" -ea -cp out org.swelement.ui.AstDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [69/178] Checking AstEmpty...
"%JRUN%" -ea -cp out org.swelement.ui.AstEmpty || set /a FAILED+=1
set /a TOTAL+=1

echo [70/178] Checking AstNotification...
"%JRUN%" -ea -cp out org.swelement.ui.AstNotification || set /a FAILED+=1
set /a TOTAL+=1

echo [71/178] Checking AstSegmented...
"%JRUN%" -ea -cp out org.swelement.ui.AstSegmented || set /a FAILED+=1
set /a TOTAL+=1

echo [72/178] Checking AstSplitButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplitButton || set /a FAILED+=1
set /a TOTAL+=1

echo [73/178] Checking AstFloatField...
"%JRUN%" -ea -cp out org.swelement.ui.AstFloatField || set /a FAILED+=1
set /a TOTAL+=1

echo [74/178] Checking AstStyledLabel...
"%JRUN%" -ea -cp out org.swelement.ui.AstStyledLabel || set /a FAILED+=1
set /a TOTAL+=1

echo [75/178] Checking AstAutoComplete...
"%JRUN%" -ea -cp out org.swelement.ui.AstAutoComplete || set /a FAILED+=1
set /a TOTAL+=1


echo [76/178] Checking ComponentShowcase...
"%JRUN%" -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck || set /a FAILED+=1
set /a TOTAL+=1


echo [77/178] Checking LinearScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearScale || set /a FAILED+=1
set /a TOTAL+=1

echo [78/178] Checking CategoryScale...
"%JRUN%" -ea -cp out org.swelement.chart.CategoryScale || set /a FAILED+=1
set /a TOTAL+=1

echo [79/178] Checking Series...
"%JRUN%" -ea -cp out org.swelement.chart.Series || set /a FAILED+=1
set /a TOTAL+=1

echo [80/178] Checking ChartData...
"%JRUN%" -ea -cp out org.swelement.chart.ChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [81/178] Checking ChartPalette...
"%JRUN%" -ea -cp out org.swelement.chart.ChartPalette || set /a FAILED+=1
set /a TOTAL+=1

echo [82/178] Checking SpcStatistics...
"%JRUN%" -ea -cp out org.swelement.chart.SpcStatistics || set /a FAILED+=1
set /a TOTAL+=1

echo [83/178] Checking AstChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstChart || set /a FAILED+=1
set /a TOTAL+=1

echo [84/178] Checking AstBarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [85/178] Checking AstLineChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstLineChart || set /a FAILED+=1
set /a TOTAL+=1

echo [86/178] Checking AstControlChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstControlChart || set /a FAILED+=1
set /a TOTAL+=1

echo [87/178] Checking AstPieChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstPieChart || set /a FAILED+=1
set /a TOTAL+=1

echo [88/178] Checking AstSparkline...
"%JRUN%" -ea -cp out org.swelement.ui.AstSparkline || set /a FAILED+=1
set /a TOTAL+=1

echo [89/178] Checking AstStatistic...
"%JRUN%" -ea -cp out org.swelement.ui.AstStatistic || set /a FAILED+=1
set /a TOTAL+=1

echo [90/178] Compiling DocSnippetCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\DocSnippetCheck.java >nul 2>nul
set /a TOTAL+=1

echo [91/178] Checking docs consistency (snippets / links / commands)...
"%JRUN%" -cp out DocSnippetCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [92/178] Checking PolarCoord...
"%JRUN%" -ea -cp out org.swelement.chart.PolarCoord || set /a FAILED+=1
set /a TOTAL+=1

echo [93/178] Checking XYSeries...
"%JRUN%" -ea -cp out org.swelement.chart.XYSeries || set /a FAILED+=1
set /a TOTAL+=1

echo [94/178] Checking XYChartData...
"%JRUN%" -ea -cp out org.swelement.chart.XYChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [95/178] Checking AstRadarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [96/178] Checking AstScatterChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstScatterChart || set /a FAILED+=1
set /a TOTAL+=1

echo [97/178] Checking AstGauge...
"%JRUN%" -ea -cp out org.swelement.ui.AstGauge || set /a FAILED+=1
set /a TOTAL+=1

echo [98/178] Checking LinearColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [99/178] Checking HeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.HeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [100/178] Checking CalendarHeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.CalendarHeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [101/178] Checking AstHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [102/178] Checking AstCalendarHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendarHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [103/178] Checking AstFunnel...
"%JRUN%" -ea -cp out org.swelement.ui.AstFunnel || set /a FAILED+=1
set /a TOTAL+=1

echo [104/178] Checking ColorMode...
"%JRUN%" -ea -cp out org.swelement.chart.ColorMode || set /a FAILED+=1
set /a TOTAL+=1

echo [105/178] Checking Candle...
"%JRUN%" -ea -cp out org.swelement.chart.Candle || set /a FAILED+=1
set /a TOTAL+=1

echo [106/178] Checking CandleData...
"%JRUN%" -ea -cp out org.swelement.chart.CandleData || set /a FAILED+=1
set /a TOTAL+=1

echo [107/178] Checking ChartZoom...
"%JRUN%" -ea -cp out org.swelement.chart.ChartZoom || set /a FAILED+=1
set /a TOTAL+=1

echo [108/178] Checking AstCandlestickChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstCandlestickChart || set /a FAILED+=1
set /a TOTAL+=1

echo [109/178] Checking AstBoxPlotChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBoxPlotChart || set /a FAILED+=1
set /a TOTAL+=1

echo [110/178] Checking AstWaterfallChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaterfallChart || set /a FAILED+=1
set /a TOTAL+=1

echo [111/178] Checking TreemapNode...
"%JRUN%" -ea -cp out org.swelement.chart.TreemapNode || set /a FAILED+=1
set /a TOTAL+=1

echo [112/178] Checking Squarify...
"%JRUN%" -ea -cp out org.swelement.chart.Squarify || set /a FAILED+=1
set /a TOTAL+=1

echo [113/178] Checking SankeyData...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyData || set /a FAILED+=1
set /a TOTAL+=1

echo [114/178] Checking SankeyLayout...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyLayout || set /a FAILED+=1
set /a TOTAL+=1

echo [115/178] Checking AstTreemap...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreemap || set /a FAILED+=1
set /a TOTAL+=1

echo [116/178] Checking AstSankey...
"%JRUN%" -ea -cp out org.swelement.ui.AstSankey || set /a FAILED+=1
set /a TOTAL+=1

echo [117/178] Checking LogColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LogColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [118/178] Checking QuantileColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.QuantileColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [119/178] Checking ChartExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.ChartExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [120/178] Checking Space...
"%JRUN%" -ea -cp out org.swelement.core.theme.Space || set /a FAILED+=1
set /a TOTAL+=1

echo [121/178] Checking SizeTier...
"%JRUN%" -ea -cp out org.swelement.core.theme.SizeTier || set /a FAILED+=1
set /a TOTAL+=1

echo [122/178] Checking AstSpace...
"%JRUN%" -ea -cp out org.swelement.ui.AstSpace || set /a FAILED+=1
set /a TOTAL+=1

echo [123/178] Checking AstRow...
"%JRUN%" -ea -cp out org.swelement.ui.AstRow || set /a FAILED+=1
set /a TOTAL+=1

echo [124/178] Checking AstColumn...
"%JRUN%" -ea -cp out org.swelement.ui.AstColumn || set /a FAILED+=1
set /a TOTAL+=1

echo [125/178] Checking AstPanel...
"%JRUN%" -ea -cp out org.swelement.ui.AstPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [126/178] Checking AstSection...
"%JRUN%" -ea -cp out org.swelement.ui.AstSection || set /a FAILED+=1
set /a TOTAL+=1

echo [127/178] Checking AstGrid...
"%JRUN%" -ea -cp out org.swelement.ui.AstGrid || set /a FAILED+=1
set /a TOTAL+=1

echo [128/178] Checking AstListPage...
"%JRUN%" -ea -cp out org.swelement.ui.AstListPage || set /a FAILED+=1
set /a TOTAL+=1

echo [129/178] Checking AstSplit...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplit || set /a FAILED+=1
set /a TOTAL+=1

echo [130/178] Checking WaferMapData...
"%JRUN%" -ea -cp out org.swelement.chart.WaferMapData || set /a FAILED+=1
set /a TOTAL+=1

echo [131/178] Checking AstWaferMap...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaferMap || set /a FAILED+=1
set /a TOTAL+=1

echo [132/178] Checking GanttBar (P2-B)...
"%JRUN%" -ea -cp out org.swelement.chart.GanttBar || set /a FAILED+=1
set /a TOTAL+=1

echo [133/178] Checking GanttData (P2-B)...
"%JRUN%" -ea -cp out org.swelement.chart.GanttData || set /a FAILED+=1
set /a TOTAL+=1

echo [134/178] Checking AstGantt (P2-B)...
"%JRUN%" -ea -cp out org.swelement.ui.AstGantt || set /a FAILED+=1
set /a TOTAL+=1

echo [135/178] Checking AstParetoChart (P2-C)...
"%JRUN%" -ea -cp out org.swelement.ui.AstParetoChart || set /a FAILED+=1
set /a TOTAL+=1

echo [136/178] Checking AstDescriptions (P2-D)...
"%JRUN%" -ea -cp out org.swelement.ui.AstDescriptions || set /a FAILED+=1
set /a TOTAL+=1

echo [137/178] Checking AstScanField (P2-E)...
"%JRUN%" -ea -cp out org.swelement.ui.AstScanField || set /a FAILED+=1
echo [138/178] Checking AstBarcode (batch 26)...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarcode || set /a FAILED+=1
set /a TOTAL+=1
set /a TOTAL+=1

echo [139/178] Checking PrintUtil (P2-F)...
"%JRUN%" -ea -cp out org.swelement.framework.util.PrintUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [140/178] Checking AstAlarmPanel (P3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlarmPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [141/178] Checking AstDynamicForm (B3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstDynamicForm || set /a FAILED+=1
set /a TOTAL+=1

echo [142/178] Checking AstWizard (B3)...
"%JRUN%" -ea -cp out org.swelement.ui.AstWizard || set /a FAILED+=1
set /a TOTAL+=1


echo [143/178] Checking AstUpload (V2 Upload)...
"%JRUN%" -ea -cp out org.swelement.ui.AstUpload || set /a FAILED+=1
set /a TOTAL+=1

echo [144/178] Checking AstTableCore (table core)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableCore || set /a FAILED+=1
set /a TOTAL+=1

echo [145/178] Checking AstTableModel...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableModel || set /a FAILED+=1
set /a TOTAL+=1

echo [146/178] Checking AstTableBridgeModel...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableBridgeModel || set /a FAILED+=1
set /a TOTAL+=1

echo [147/178] Checking BoxPlotData...
"%JRUN%" -ea -cp out org.swelement.chart.BoxPlotData || set /a FAILED+=1
set /a TOTAL+=1

echo [148/178] Checking AstRichTooltipManager...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltipManager || set /a FAILED+=1
set /a TOTAL+=1

echo [149/178] Compiling CompositeBoundaryCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\CompositeBoundaryCheck.java >nul 2>nul
set /a TOTAL+=1

echo [150/178] Checking AstFormDialog (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [151/178] Checking AstCrudPage (composite) + boundary...
"%JRUN%" -ea -cp out org.swelement.composite.AstCrudPage || set /a FAILED+=1
"%JRUN%" -cp out CompositeBoundaryCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [152/178] Checking AstKpiBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstKpiBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [153/178] Checking AstMasterDetailView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstMasterDetailView || set /a FAILED+=1
set /a TOTAL+=1

echo [154/178] Checking AstSpcAnalysisPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstSpcAnalysisPage || set /a FAILED+=1
set /a TOTAL+=1

echo [155/178] Checking AstDeviceMonitorView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstDeviceMonitorView || set /a FAILED+=1
set /a TOTAL+=1
echo [156/178] Checking AstWorkOrderReportPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstWorkOrderReportPage || set /a FAILED+=1
set /a TOTAL+=1

echo [157/178] Checking AstBomExplorerView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstBomExplorerView || set /a FAILED+=1
set /a TOTAL+=1

echo [158/178] Checking AstTraceabilityView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstTraceabilityView || set /a FAILED+=1
set /a TOTAL+=1

rem ---- 2026-10-04 清单补全：动态发现（tools/run-checks.py --discover）检出的
rem      漏项 4 个 + main 式辅助校验 3 个。此后新增组件自检建议先跑 --discover 核对。 ----
echo [159/178] Checking DataLoader (composite, discover)...
"%JRUN%" -ea -cp out org.swelement.composite.DataLoader || set /a FAILED+=1
set /a TOTAL+=1

echo [160/178] Checking GlassPane (discover)...
"%JRUN%" -ea -cp out org.swelement.core.GlassPane || set /a FAILED+=1
set /a TOTAL+=1

echo [161/178] Checking PopupPositioner (discover)...
"%JRUN%" -ea -cp out org.swelement.core.PopupPositioner || set /a FAILED+=1
set /a TOTAL+=1

echo [162/178] Checking AnimatedPopup (discover)...
"%JRUN%" -ea -cp out org.swelement.core.AnimatedPopup || set /a FAILED+=1
set /a TOTAL+=1

echo [163/178] Checking AstFilterBar (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFilterBar || set /a FAILED+=1
set /a TOTAL+=1

echo [164/178] Checking ShowcaseSections (demo matrix)...
"%JRUN%" -ea -cp out org.swelement.demo.ShowcaseSections || set /a FAILED+=1
set /a TOTAL+=1

echo [165/178] Checking SampleCodeCheck (sample-code drift gate)...
echo [166/178] Checking AstSkeleton (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstSkeleton || set /a FAILED+=1
set /a TOTAL+=1

echo [167/178] Checking AstSearchInput (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstSearchInput || set /a FAILED+=1
set /a TOTAL+=1

echo [168/178] Checking AstTreeSelect (new component)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreeSelect || set /a FAILED+=1
set /a TOTAL+=1
echo.
"%JRUN%" -cp out org.swelement.demo.SampleCodeCheck || set /a FAILED+=1
set /a TOTAL+=1

echo [169/178] Checking AstShellPage (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstShellPage || set /a FAILED+=1
set /a TOTAL+=1

echo [170/178] Checking AstFormList (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormList || set /a FAILED+=1
set /a TOTAL+=1

echo [171/178] Checking AstFormDrawer (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstFormDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [172/178] Checking AstRecordList (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstRecordList || set /a FAILED+=1
set /a TOTAL+=1

echo [173/178] Checking AstSectionCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstSectionCard || set /a FAILED+=1
set /a TOTAL+=1

echo [174/178] Checking AstDescCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstDescCard || set /a FAILED+=1
set /a TOTAL+=1

echo [175/178] Checking AstApprovalView (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstApprovalView || set /a FAILED+=1
set /a TOTAL+=1

echo [176/178] Checking AstAndonBoard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstAndonBoard || set /a FAILED+=1
set /a TOTAL+=1

echo [177/178] Checking AstHandoverLog (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstHandoverLog || set /a FAILED+=1
set /a TOTAL+=1

echo [178/178] Checking AstIqcCard (composite)...
"%JRUN%" -ea -cp out org.swelement.composite.AstIqcCard || set /a FAILED+=1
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
