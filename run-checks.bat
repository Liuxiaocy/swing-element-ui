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

echo [1/121] Checking Java runtime...
"%JRUN%" -version >nul 2>nul || (echo ERROR: java not found & exit /b 1)
set /a TOTAL+=1

echo [2/121] Checking Easing...
"%JRUN%" -ea -cp out org.swelement.core.Easing || set /a FAILED+=1
set /a TOTAL+=1

echo [3/121] Checking AnimationClock...
"%JRUN%" -ea -cp out org.swelement.core.AnimationClock || set /a FAILED+=1
set /a TOTAL+=1


echo [4/121] Checking AstTriStateCheckBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstTriStateCheckBox || set /a FAILED+=1
set /a TOTAL+=1

echo [5/121] Checking AstProgressOverlay...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgressOverlay || set /a FAILED+=1
set /a TOTAL+=1

echo [6/121] Checking AstCircularProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstCircularProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [7/121] Checking AstRichTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltip || set /a FAILED+=1
set /a TOTAL+=1



echo [8/121] Checking ElementDarkTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementDarkTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [9/121] Checking PopupShadow...
"%JRUN%" -ea -cp out org.swelement.core.PopupShadow || set /a FAILED+=1
set /a TOTAL+=1

echo [10/121] Checking Animator...
"%JRUN%" -ea -cp out org.swelement.core.Animator || set /a FAILED+=1
set /a TOTAL+=1

echo [11/121] Checking ElementTheme...
"%JRUN%" -ea -cp out org.swelement.core.ElementTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [12/121] Checking ThemeManager...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeManager || set /a FAILED+=1
set /a TOTAL+=1

echo [13/121] Checking ThemeTransition...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTransition || set /a FAILED+=1
set /a TOTAL+=1

echo [14/121] Checking ElementLightTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementLightTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [15/121] Checking AnimationManager...
"%JRUN%" -ea -cp out org.swelement.core.AnimationManager || set /a FAILED+=1
set /a TOTAL+=1

echo [16/121] Checking SelfCheckBase...
"%JRUN%" -ea -cp out org.swelement.core.SelfCheckBase || set /a FAILED+=1
set /a TOTAL+=1

echo [17/121] Checking PaintingHelper...
"%JRUN%" -ea -cp out org.swelement.framework.util.PaintingHelper || set /a FAILED+=1
set /a TOTAL+=1

echo [18/121] Checking AstAbstractComponent...
"%JRUN%" -ea -cp out org.swelement.framework.AstAbstractComponent || set /a FAILED+=1
set /a TOTAL+=1


echo [19/121] Checking AstCloseButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstCloseButton || set /a FAILED+=1
set /a TOTAL+=1

echo [20/121] Checking AstTag...
"%JRUN%" -ea -cp out org.swelement.ui.AstTag || set /a FAILED+=1
set /a TOTAL+=1

echo [21/121] Checking AstAlert...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlert || set /a FAILED+=1
set /a TOTAL+=1

echo [22/121] Checking AstSwitch...
"%JRUN%" -ea -cp out org.swelement.ui.AstSwitch || set /a FAILED+=1
set /a TOTAL+=1

echo [23/121] Checking AstRadio...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadio || set /a FAILED+=1
set /a TOTAL+=1

echo [24/121] Checking AstCheckbox...
"%JRUN%" -ea -cp out org.swelement.ui.AstCheckbox || set /a FAILED+=1
set /a TOTAL+=1

echo [25/121] Checking AstButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstButton || set /a FAILED+=1
set /a TOTAL+=1

echo [26/121] Checking AstTextArea...
"%JRUN%" -ea -cp out org.swelement.ui.AstTextArea || set /a FAILED+=1
set /a TOTAL+=1

echo [27/121] Checking AstInput...
"%JRUN%" -ea -cp out org.swelement.ui.AstInput || set /a FAILED+=1
set /a TOTAL+=1

echo [28/121] Checking AstInputNumber...
"%JRUN%" -ea -cp out org.swelement.ui.AstInputNumber || set /a FAILED+=1
set /a TOTAL+=1

echo [29/121] Checking AstSelect...
"%JRUN%" -ea -cp out org.swelement.ui.AstSelect || set /a FAILED+=1
set /a TOTAL+=1

echo [30/121] Checking AstDatePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstDatePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [31/121] Checking AstSteps...
"%JRUN%" -ea -cp out org.swelement.ui.AstSteps || set /a FAILED+=1
set /a TOTAL+=1

echo [32/121] Checking AstBreadcrumb...
"%JRUN%" -ea -cp out org.swelement.ui.AstBreadcrumb || set /a FAILED+=1
set /a TOTAL+=1

echo [33/121] Checking AstTabs...
"%JRUN%" -ea -cp out org.swelement.ui.AstTabs || set /a FAILED+=1
set /a TOTAL+=1

echo [34/121] Checking AstPagination...
"%JRUN%" -ea -cp out org.swelement.ui.AstPagination || set /a FAILED+=1
set /a TOTAL+=1

echo [35/121] Checking AstCollapse...
"%JRUN%" -ea -cp out org.swelement.ui.AstCollapse || set /a FAILED+=1
set /a TOTAL+=1

echo [36/121] Checking AstLoading...
"%JRUN%" -ea -cp out org.swelement.ui.AstLoading || set /a FAILED+=1
set /a TOTAL+=1

echo [37/121] Checking AstTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstTooltip || set /a FAILED+=1
set /a TOTAL+=1

echo [38/121] Checking AstPopover...
"%JRUN%" -ea -cp out org.swelement.ui.AstPopover || set /a FAILED+=1
set /a TOTAL+=1

echo [39/121] Checking AstMessage...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessage || set /a FAILED+=1
set /a TOTAL+=1

echo [40/121] Checking AstDialog...
"%JRUN%" -ea -cp out org.swelement.ui.AstDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [41/121] Checking AstIcon...
"%JRUN%" -ea -cp out org.swelement.ui.AstIcon || set /a FAILED+=1
set /a TOTAL+=1

echo [42/121] Checking AstAvatar...
"%JRUN%" -ea -cp out org.swelement.ui.AstAvatar || set /a FAILED+=1
set /a TOTAL+=1

echo [43/121] Checking AstBadge...
"%JRUN%" -ea -cp out org.swelement.ui.AstBadge || set /a FAILED+=1
set /a TOTAL+=1

echo [44/121] Checking AstProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [45/121] Checking AstDivider...
"%JRUN%" -ea -cp out org.swelement.ui.AstDivider || set /a FAILED+=1
set /a TOTAL+=1

echo [46/121] Checking AstTimeline...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimeline || set /a FAILED+=1
set /a TOTAL+=1

echo [47/121] Checking AstCard...
"%JRUN%" -ea -cp out org.swelement.ui.AstCard || set /a FAILED+=1
set /a TOTAL+=1

echo [48/121] Checking AstCalendar...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendar || set /a FAILED+=1
set /a TOTAL+=1

echo [49/121] Checking AstCarousel...
"%JRUN%" -ea -cp out org.swelement.ui.AstCarousel || set /a FAILED+=1
set /a TOTAL+=1

echo [50/121] Checking AstTree...
"%JRUN%" -ea -cp out org.swelement.ui.AstTree || set /a FAILED+=1
set /a TOTAL+=1

echo [51/121] Checking AstTable...
"%JRUN%" -ea -cp out org.swelement.ui.AstTable || set /a FAILED+=1
set /a TOTAL+=1

echo [52/121] Checking AstContainer...
"%JRUN%" -ea -cp out org.swelement.ui.AstContainer || set /a FAILED+=1
set /a TOTAL+=1

echo [53/121] Checking AstSlider...
"%JRUN%" -ea -cp out org.swelement.ui.AstSlider || set /a FAILED+=1
set /a TOTAL+=1

echo [54/121] Checking AstRate...
"%JRUN%" -ea -cp out org.swelement.ui.AstRate || set /a FAILED+=1
set /a TOTAL+=1

echo [55/121] Checking AstMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [56/121] Checking AstForm...
"%JRUN%" -ea -cp out org.swelement.ui.AstForm || set /a FAILED+=1
set /a TOTAL+=1

echo [57/121] Checking AstDropdown...
"%JRUN%" -ea -cp out org.swelement.ui.AstDropdown || set /a FAILED+=1
set /a TOTAL+=1

echo [58/121] Checking AstTimePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [59/121] Checking AstCascader...
"%JRUN%" -ea -cp out org.swelement.ui.AstCascader || set /a FAILED+=1
set /a TOTAL+=1

echo [60/121] Checking AstTransfer...
"%JRUN%" -ea -cp out org.swelement.ui.AstTransfer || set /a FAILED+=1
set /a TOTAL+=1

echo [61/121] Checking AstMessageBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessageBox || set /a FAILED+=1
set /a TOTAL+=1

echo [62/121] Checking AstDrawer...
"%JRUN%" -ea -cp out org.swelement.ui.AstDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [63/121] Checking AstEmpty...
"%JRUN%" -ea -cp out org.swelement.ui.AstEmpty || set /a FAILED+=1
set /a TOTAL+=1

echo [64/121] Checking AstNotification...
"%JRUN%" -ea -cp out org.swelement.ui.AstNotification || set /a FAILED+=1
set /a TOTAL+=1

echo [65/121] Checking AstSegmented...
"%JRUN%" -ea -cp out org.swelement.ui.AstSegmented || set /a FAILED+=1
set /a TOTAL+=1

echo [66/121] Checking AstSplitButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplitButton || set /a FAILED+=1
set /a TOTAL+=1

echo [67/121] Checking AstFloatField...
"%JRUN%" -ea -cp out org.swelement.ui.AstFloatField || set /a FAILED+=1
set /a TOTAL+=1

echo [68/121] Checking AstStyledLabel...
"%JRUN%" -ea -cp out org.swelement.ui.AstStyledLabel || set /a FAILED+=1
set /a TOTAL+=1

echo [69/121] Checking AstAutoComplete...
"%JRUN%" -ea -cp out org.swelement.ui.AstAutoComplete || set /a FAILED+=1
set /a TOTAL+=1


echo [93/121] Checking ComponentShowcase...
"%JRUN%" -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck || set /a FAILED+=1
set /a TOTAL+=1


echo [94/121] Checking LinearScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearScale || set /a FAILED+=1
set /a TOTAL+=1

echo [95/121] Checking CategoryScale...
"%JRUN%" -ea -cp out org.swelement.chart.CategoryScale || set /a FAILED+=1
set /a TOTAL+=1

echo [96/121] Checking Series...
"%JRUN%" -ea -cp out org.swelement.chart.Series || set /a FAILED+=1
set /a TOTAL+=1

echo [97/121] Checking ChartData...
"%JRUN%" -ea -cp out org.swelement.chart.ChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [98/121] Checking ChartPalette...
"%JRUN%" -ea -cp out org.swelement.chart.ChartPalette || set /a FAILED+=1
set /a TOTAL+=1

echo [99/121] Checking AstChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstChart || set /a FAILED+=1
set /a TOTAL+=1

echo [100/121] Checking AstBarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [101/121] Checking AstLineChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstLineChart || set /a FAILED+=1
set /a TOTAL+=1

echo [102/121] Checking AstPieChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstPieChart || set /a FAILED+=1
set /a TOTAL+=1

echo [103/121] Checking AstSparkline...
"%JRUN%" -ea -cp out org.swelement.ui.AstSparkline || set /a FAILED+=1
set /a TOTAL+=1

echo [104/121] Checking AstStatistic...
"%JRUN%" -ea -cp out org.swelement.ui.AstStatistic || set /a FAILED+=1
set /a TOTAL+=1

echo [105/121] Compiling DocSnippetCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\DocSnippetCheck.java >nul 2>nul
set /a TOTAL+=1

echo [106/121] Checking docs consistency (snippets / links / commands)...
"%JRUN%" -cp out DocSnippetCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [107/121] Checking PolarCoord...
"%JRUN%" -ea -cp out org.swelement.chart.PolarCoord || set /a FAILED+=1
set /a TOTAL+=1

echo [108/121] Checking XYSeries...
"%JRUN%" -ea -cp out org.swelement.chart.XYSeries || set /a FAILED+=1
set /a TOTAL+=1

echo [109/121] Checking XYChartData...
"%JRUN%" -ea -cp out org.swelement.chart.XYChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [110/121] Checking AstRadarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [111/121] Checking AstScatterChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstScatterChart || set /a FAILED+=1
set /a TOTAL+=1

echo [112/121] Checking AstGauge...
"%JRUN%" -ea -cp out org.swelement.ui.AstGauge || set /a FAILED+=1
set /a TOTAL+=1

echo [113/121] Checking LinearColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [114/121] Checking HeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.HeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [115/121] Checking CalendarHeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.CalendarHeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [116/121] Checking AstHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [117/121] Checking AstCalendarHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendarHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [118/121] Checking AstFunnel...
"%JRUN%" -ea -cp out org.swelement.ui.AstFunnel || set /a FAILED+=1
set /a TOTAL+=1

echo [119/121] Checking ColorMode...
"%JRUN%" -ea -cp out org.swelement.chart.ColorMode || set /a FAILED+=1
set /a TOTAL+=1

echo [120/121] Checking Candle...
"%JRUN%" -ea -cp out org.swelement.chart.Candle || set /a FAILED+=1
set /a TOTAL+=1

echo [121/121] Checking CandleData...
"%JRUN%" -ea -cp out org.swelement.chart.CandleData || set /a FAILED+=1
set /a TOTAL+=1

echo [122/121] Checking ChartZoom...
"%JRUN%" -ea -cp out org.swelement.chart.ChartZoom || set /a FAILED+=1
set /a TOTAL+=1

echo [123/121] Checking AstCandlestickChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstCandlestickChart || set /a FAILED+=1
set /a TOTAL+=1

echo [124/121] Checking AstBoxPlotChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBoxPlotChart || set /a FAILED+=1
set /a TOTAL+=1

echo [125/121] Checking AstWaterfallChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaterfallChart || set /a FAILED+=1
set /a TOTAL+=1

echo [127/121] Checking TreemapNode...
"%JRUN%" -ea -cp out org.swelement.chart.TreemapNode || set /a FAILED+=1
set /a TOTAL+=1

echo [128/121] Checking Squarify...
"%JRUN%" -ea -cp out org.swelement.chart.Squarify || set /a FAILED+=1
set /a TOTAL+=1

echo [129/121] Checking SankeyData...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyData || set /a FAILED+=1
set /a TOTAL+=1

echo [130/121] Checking SankeyLayout...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyLayout || set /a FAILED+=1
set /a TOTAL+=1

echo [131/121] Checking AstTreemap...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreemap || set /a FAILED+=1
set /a TOTAL+=1

echo [132/121] Checking AstSankey...
"%JRUN%" -ea -cp out org.swelement.ui.AstSankey || set /a FAILED+=1
set /a TOTAL+=1

echo [133/121] Checking LogColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LogColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [134/121] Checking QuantileColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.QuantileColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [135/121] Checking ChartExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.ChartExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [136/121] Checking Space...
"%JRUN%" -ea -cp out org.swelement.core.theme.Space || set /a FAILED+=1
set /a TOTAL+=1

echo [137/121] Checking SizeTier...
"%JRUN%" -ea -cp out org.swelement.core.theme.SizeTier || set /a FAILED+=1
set /a TOTAL+=1

echo [138/121] Checking AstSpace...
"%JRUN%" -ea -cp out org.swelement.ui.AstSpace || set /a FAILED+=1
set /a TOTAL+=1

echo [139/121] Checking AstRow...
"%JRUN%" -ea -cp out org.swelement.ui.AstRow || set /a FAILED+=1
set /a TOTAL+=1

echo [140/121] Checking AstColumn...
"%JRUN%" -ea -cp out org.swelement.ui.AstColumn || set /a FAILED+=1
set /a TOTAL+=1

echo [141/121] Checking AstPanel...
"%JRUN%" -ea -cp out org.swelement.ui.AstPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [142/121] Checking AstSection...
"%JRUN%" -ea -cp out org.swelement.ui.AstSection || set /a FAILED+=1
set /a TOTAL+=1

echo [143/121] Checking AstGrid...
"%JRUN%" -ea -cp out org.swelement.ui.AstGrid || set /a FAILED+=1
set /a TOTAL+=1

echo [144/121] Checking AstListPage...
"%JRUN%" -ea -cp out org.swelement.ui.AstListPage || set /a FAILED+=1
set /a TOTAL+=1

echo [145/121] Checking AstSplit...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplit || set /a FAILED+=1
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
