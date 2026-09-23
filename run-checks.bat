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

echo [1/122] Checking Java runtime...
"%JRUN%" -version >nul 2>nul || (echo ERROR: java not found & exit /b 1)
set /a TOTAL+=1

echo [2/122] Checking Easing...
"%JRUN%" -ea -cp out org.swelement.core.Easing || set /a FAILED+=1
set /a TOTAL+=1

echo [3/122] Checking AnimationClock...
"%JRUN%" -ea -cp out org.swelement.core.AnimationClock || set /a FAILED+=1
set /a TOTAL+=1


echo [4/122] Checking AstTriStateCheckBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstTriStateCheckBox || set /a FAILED+=1
set /a TOTAL+=1

echo [5/122] Checking AstProgressOverlay...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgressOverlay || set /a FAILED+=1
set /a TOTAL+=1

echo [6/122] Checking AstCircularProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstCircularProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [7/122] Checking AstRichTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltip || set /a FAILED+=1
set /a TOTAL+=1



echo [8/122] Checking ElementDarkTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementDarkTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [9/122] Checking PopupShadow...
"%JRUN%" -ea -cp out org.swelement.core.PopupShadow || set /a FAILED+=1
set /a TOTAL+=1

echo [10/122] Checking Animator...
"%JRUN%" -ea -cp out org.swelement.core.Animator || set /a FAILED+=1
set /a TOTAL+=1

echo [11/122] Checking ElementTheme...
"%JRUN%" -ea -cp out org.swelement.core.ElementTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [12/122] Checking ThemeManager...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeManager || set /a FAILED+=1
set /a TOTAL+=1

echo [13/122] Checking ThemeTransition...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTransition || set /a FAILED+=1
set /a TOTAL+=1

echo [14/122] Checking ElementLightTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementLightTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [15/122] Checking AnimationManager...
"%JRUN%" -ea -cp out org.swelement.core.AnimationManager || set /a FAILED+=1
set /a TOTAL+=1

echo [16/122] Checking SelfCheckBase...
"%JRUN%" -ea -cp out org.swelement.core.SelfCheckBase || set /a FAILED+=1
set /a TOTAL+=1

echo [17/122] Checking PaintingHelper...
"%JRUN%" -ea -cp out org.swelement.framework.util.PaintingHelper || set /a FAILED+=1
set /a TOTAL+=1

echo [18/122] Checking Debouncer...
"%JRUN%" -ea -cp out org.swelement.framework.util.Debouncer || set /a FAILED+=1
set /a TOTAL+=1

echo [19/122] Checking AstAbstractComponent...
"%JRUN%" -ea -cp out org.swelement.framework.AstAbstractComponent || set /a FAILED+=1
set /a TOTAL+=1


echo [20/122] Checking AstCloseButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstCloseButton || set /a FAILED+=1
set /a TOTAL+=1

echo [21/122] Checking AstTag...
"%JRUN%" -ea -cp out org.swelement.ui.AstTag || set /a FAILED+=1
set /a TOTAL+=1

echo [22/122] Checking AstAlert...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlert || set /a FAILED+=1
set /a TOTAL+=1

echo [23/122] Checking AstSwitch...
"%JRUN%" -ea -cp out org.swelement.ui.AstSwitch || set /a FAILED+=1
set /a TOTAL+=1

echo [24/122] Checking AstRadio...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadio || set /a FAILED+=1
set /a TOTAL+=1

echo [25/122] Checking AstCheckbox...
"%JRUN%" -ea -cp out org.swelement.ui.AstCheckbox || set /a FAILED+=1
set /a TOTAL+=1

echo [26/122] Checking AstButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstButton || set /a FAILED+=1
set /a TOTAL+=1

echo [27/122] Checking AstTextArea...
"%JRUN%" -ea -cp out org.swelement.ui.AstTextArea || set /a FAILED+=1
set /a TOTAL+=1

echo [28/122] Checking AstInput...
"%JRUN%" -ea -cp out org.swelement.ui.AstInput || set /a FAILED+=1
set /a TOTAL+=1

echo [29/122] Checking AstInputNumber...
"%JRUN%" -ea -cp out org.swelement.ui.AstInputNumber || set /a FAILED+=1
set /a TOTAL+=1

echo [30/122] Checking AstSelect...
"%JRUN%" -ea -cp out org.swelement.ui.AstSelect || set /a FAILED+=1
set /a TOTAL+=1

echo [31/122] Checking AstDatePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstDatePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [32/122] Checking AstSteps...
"%JRUN%" -ea -cp out org.swelement.ui.AstSteps || set /a FAILED+=1
set /a TOTAL+=1

echo [33/122] Checking AstBreadcrumb...
"%JRUN%" -ea -cp out org.swelement.ui.AstBreadcrumb || set /a FAILED+=1
set /a TOTAL+=1

echo [34/122] Checking AstTabs...
"%JRUN%" -ea -cp out org.swelement.ui.AstTabs || set /a FAILED+=1
set /a TOTAL+=1

echo [35/122] Checking AstPagination...
"%JRUN%" -ea -cp out org.swelement.ui.AstPagination || set /a FAILED+=1
set /a TOTAL+=1

echo [36/122] Checking AstCollapse...
"%JRUN%" -ea -cp out org.swelement.ui.AstCollapse || set /a FAILED+=1
set /a TOTAL+=1

echo [37/122] Checking AstLoading...
"%JRUN%" -ea -cp out org.swelement.ui.AstLoading || set /a FAILED+=1
set /a TOTAL+=1

echo [38/122] Checking AstTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstTooltip || set /a FAILED+=1
set /a TOTAL+=1

echo [39/122] Checking AstPopover...
"%JRUN%" -ea -cp out org.swelement.ui.AstPopover || set /a FAILED+=1
set /a TOTAL+=1

echo [40/122] Checking AstMessage...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessage || set /a FAILED+=1
set /a TOTAL+=1

echo [41/122] Checking AstDialog...
"%JRUN%" -ea -cp out org.swelement.ui.AstDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [42/122] Checking AstIcon...
"%JRUN%" -ea -cp out org.swelement.ui.AstIcon || set /a FAILED+=1
set /a TOTAL+=1

echo [43/122] Checking AstAvatar...
"%JRUN%" -ea -cp out org.swelement.ui.AstAvatar || set /a FAILED+=1
set /a TOTAL+=1

echo [44/122] Checking AstBadge...
"%JRUN%" -ea -cp out org.swelement.ui.AstBadge || set /a FAILED+=1
set /a TOTAL+=1

echo [45/122] Checking AstProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [46/122] Checking AstDivider...
"%JRUN%" -ea -cp out org.swelement.ui.AstDivider || set /a FAILED+=1
set /a TOTAL+=1

echo [47/122] Checking AstTimeline...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimeline || set /a FAILED+=1
set /a TOTAL+=1

echo [48/122] Checking AstCard...
"%JRUN%" -ea -cp out org.swelement.ui.AstCard || set /a FAILED+=1
set /a TOTAL+=1

echo [49/122] Checking AstCalendar...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendar || set /a FAILED+=1
set /a TOTAL+=1

echo [50/122] Checking AstCarousel...
"%JRUN%" -ea -cp out org.swelement.ui.AstCarousel || set /a FAILED+=1
set /a TOTAL+=1

echo [51/122] Checking AstTree...
"%JRUN%" -ea -cp out org.swelement.ui.AstTree || set /a FAILED+=1
set /a TOTAL+=1

echo [52/122] Checking AstTable...
"%JRUN%" -ea -cp out org.swelement.ui.AstTable || set /a FAILED+=1
set /a TOTAL+=1

echo [53/122] Checking AstContainer...
"%JRUN%" -ea -cp out org.swelement.ui.AstContainer || set /a FAILED+=1
set /a TOTAL+=1

echo [54/122] Checking AstSlider...
"%JRUN%" -ea -cp out org.swelement.ui.AstSlider || set /a FAILED+=1
set /a TOTAL+=1

echo [55/122] Checking AstRate...
"%JRUN%" -ea -cp out org.swelement.ui.AstRate || set /a FAILED+=1
set /a TOTAL+=1

echo [56/122] Checking AstMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [57/122] Checking AstForm...
"%JRUN%" -ea -cp out org.swelement.ui.AstForm || set /a FAILED+=1
set /a TOTAL+=1

echo [58/122] Checking AstDropdown...
"%JRUN%" -ea -cp out org.swelement.ui.AstDropdown || set /a FAILED+=1
set /a TOTAL+=1

echo [59/122] Checking AstTimePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [60/122] Checking AstCascader...
"%JRUN%" -ea -cp out org.swelement.ui.AstCascader || set /a FAILED+=1
set /a TOTAL+=1

echo [61/122] Checking AstTransfer...
"%JRUN%" -ea -cp out org.swelement.ui.AstTransfer || set /a FAILED+=1
set /a TOTAL+=1

echo [62/122] Checking AstMessageBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessageBox || set /a FAILED+=1
set /a TOTAL+=1

echo [63/122] Checking AstDrawer...
"%JRUN%" -ea -cp out org.swelement.ui.AstDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [64/122] Checking AstEmpty...
"%JRUN%" -ea -cp out org.swelement.ui.AstEmpty || set /a FAILED+=1
set /a TOTAL+=1

echo [65/122] Checking AstNotification...
"%JRUN%" -ea -cp out org.swelement.ui.AstNotification || set /a FAILED+=1
set /a TOTAL+=1

echo [66/122] Checking AstSegmented...
"%JRUN%" -ea -cp out org.swelement.ui.AstSegmented || set /a FAILED+=1
set /a TOTAL+=1

echo [67/122] Checking AstSplitButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplitButton || set /a FAILED+=1
set /a TOTAL+=1

echo [68/122] Checking AstFloatField...
"%JRUN%" -ea -cp out org.swelement.ui.AstFloatField || set /a FAILED+=1
set /a TOTAL+=1

echo [69/122] Checking AstStyledLabel...
"%JRUN%" -ea -cp out org.swelement.ui.AstStyledLabel || set /a FAILED+=1
set /a TOTAL+=1

echo [70/122] Checking AstAutoComplete...
"%JRUN%" -ea -cp out org.swelement.ui.AstAutoComplete || set /a FAILED+=1
set /a TOTAL+=1


echo [71/122] Checking ComponentShowcase...
"%JRUN%" -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck || set /a FAILED+=1
set /a TOTAL+=1


echo [72/122] Checking LinearScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearScale || set /a FAILED+=1
set /a TOTAL+=1

echo [73/122] Checking CategoryScale...
"%JRUN%" -ea -cp out org.swelement.chart.CategoryScale || set /a FAILED+=1
set /a TOTAL+=1

echo [74/122] Checking Series...
"%JRUN%" -ea -cp out org.swelement.chart.Series || set /a FAILED+=1
set /a TOTAL+=1

echo [75/122] Checking ChartData...
"%JRUN%" -ea -cp out org.swelement.chart.ChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [76/122] Checking ChartPalette...
"%JRUN%" -ea -cp out org.swelement.chart.ChartPalette || set /a FAILED+=1
set /a TOTAL+=1

echo [77/122] Checking AstChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstChart || set /a FAILED+=1
set /a TOTAL+=1

echo [78/122] Checking AstBarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [79/122] Checking AstLineChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstLineChart || set /a FAILED+=1
set /a TOTAL+=1

echo [80/122] Checking AstPieChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstPieChart || set /a FAILED+=1
set /a TOTAL+=1

echo [81/122] Checking AstSparkline...
"%JRUN%" -ea -cp out org.swelement.ui.AstSparkline || set /a FAILED+=1
set /a TOTAL+=1

echo [82/122] Checking AstStatistic...
"%JRUN%" -ea -cp out org.swelement.ui.AstStatistic || set /a FAILED+=1
set /a TOTAL+=1

echo [83/122] Compiling DocSnippetCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\DocSnippetCheck.java >nul 2>nul
set /a TOTAL+=1

echo [84/122] Checking docs consistency (snippets / links / commands)...
"%JRUN%" -cp out DocSnippetCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [85/122] Checking PolarCoord...
"%JRUN%" -ea -cp out org.swelement.chart.PolarCoord || set /a FAILED+=1
set /a TOTAL+=1

echo [86/122] Checking XYSeries...
"%JRUN%" -ea -cp out org.swelement.chart.XYSeries || set /a FAILED+=1
set /a TOTAL+=1

echo [87/122] Checking XYChartData...
"%JRUN%" -ea -cp out org.swelement.chart.XYChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [88/122] Checking AstRadarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [89/122] Checking AstScatterChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstScatterChart || set /a FAILED+=1
set /a TOTAL+=1

echo [90/122] Checking AstGauge...
"%JRUN%" -ea -cp out org.swelement.ui.AstGauge || set /a FAILED+=1
set /a TOTAL+=1

echo [91/122] Checking LinearColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [92/122] Checking HeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.HeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [93/122] Checking CalendarHeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.CalendarHeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [94/122] Checking AstHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [95/122] Checking AstCalendarHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendarHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [96/122] Checking AstFunnel...
"%JRUN%" -ea -cp out org.swelement.ui.AstFunnel || set /a FAILED+=1
set /a TOTAL+=1

echo [97/122] Checking ColorMode...
"%JRUN%" -ea -cp out org.swelement.chart.ColorMode || set /a FAILED+=1
set /a TOTAL+=1

echo [98/122] Checking Candle...
"%JRUN%" -ea -cp out org.swelement.chart.Candle || set /a FAILED+=1
set /a TOTAL+=1

echo [99/122] Checking CandleData...
"%JRUN%" -ea -cp out org.swelement.chart.CandleData || set /a FAILED+=1
set /a TOTAL+=1

echo [100/122] Checking ChartZoom...
"%JRUN%" -ea -cp out org.swelement.chart.ChartZoom || set /a FAILED+=1
set /a TOTAL+=1

echo [101/122] Checking AstCandlestickChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstCandlestickChart || set /a FAILED+=1
set /a TOTAL+=1

echo [102/122] Checking AstBoxPlotChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBoxPlotChart || set /a FAILED+=1
set /a TOTAL+=1

echo [103/122] Checking AstWaterfallChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaterfallChart || set /a FAILED+=1
set /a TOTAL+=1

echo [104/122] Checking TreemapNode...
"%JRUN%" -ea -cp out org.swelement.chart.TreemapNode || set /a FAILED+=1
set /a TOTAL+=1

echo [105/122] Checking Squarify...
"%JRUN%" -ea -cp out org.swelement.chart.Squarify || set /a FAILED+=1
set /a TOTAL+=1

echo [106/122] Checking SankeyData...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyData || set /a FAILED+=1
set /a TOTAL+=1

echo [107/122] Checking SankeyLayout...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyLayout || set /a FAILED+=1
set /a TOTAL+=1

echo [108/122] Checking AstTreemap...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreemap || set /a FAILED+=1
set /a TOTAL+=1

echo [109/122] Checking AstSankey...
"%JRUN%" -ea -cp out org.swelement.ui.AstSankey || set /a FAILED+=1
set /a TOTAL+=1

echo [110/122] Checking LogColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LogColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [111/122] Checking QuantileColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.QuantileColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [112/122] Checking ChartExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.ChartExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [113/122] Checking Space...
"%JRUN%" -ea -cp out org.swelement.core.theme.Space || set /a FAILED+=1
set /a TOTAL+=1

echo [114/122] Checking SizeTier...
"%JRUN%" -ea -cp out org.swelement.core.theme.SizeTier || set /a FAILED+=1
set /a TOTAL+=1

echo [115/122] Checking AstSpace...
"%JRUN%" -ea -cp out org.swelement.ui.AstSpace || set /a FAILED+=1
set /a TOTAL+=1

echo [116/122] Checking AstRow...
"%JRUN%" -ea -cp out org.swelement.ui.AstRow || set /a FAILED+=1
set /a TOTAL+=1

echo [117/122] Checking AstColumn...
"%JRUN%" -ea -cp out org.swelement.ui.AstColumn || set /a FAILED+=1
set /a TOTAL+=1

echo [118/122] Checking AstPanel...
"%JRUN%" -ea -cp out org.swelement.ui.AstPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [119/122] Checking AstSection...
"%JRUN%" -ea -cp out org.swelement.ui.AstSection || set /a FAILED+=1
set /a TOTAL+=1

echo [120/122] Checking AstGrid...
"%JRUN%" -ea -cp out org.swelement.ui.AstGrid || set /a FAILED+=1
set /a TOTAL+=1

echo [121/122] Checking AstListPage...
"%JRUN%" -ea -cp out org.swelement.ui.AstListPage || set /a FAILED+=1
set /a TOTAL+=1

echo [122/122] Checking AstSplit...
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
