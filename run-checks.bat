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

echo [1/147] Checking Java runtime...
"%JRUN%" -version >nul 2>nul || (echo ERROR: java not found & exit /b 1)
set /a TOTAL+=1

echo [2/147] Checking Easing...
"%JRUN%" -ea -cp out org.swelement.core.Easing || set /a FAILED+=1
set /a TOTAL+=1

echo [3/147] Checking AnimationClock...
"%JRUN%" -ea -cp out org.swelement.core.AnimationClock || set /a FAILED+=1
set /a TOTAL+=1

echo [4/147] Checking MacTrafficLights...
"%JRUN%" -ea -cp out org.swelement.ui.MacTrafficLights || set /a FAILED+=1
set /a TOTAL+=1

echo [5/147] Checking AstTriStateCheckBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstTriStateCheckBox || set /a FAILED+=1
set /a TOTAL+=1

echo [6/147] Checking AstProgressOverlay...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgressOverlay || set /a FAILED+=1
set /a TOTAL+=1

echo [7/147] Checking AstCircularProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstCircularProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [8/147] Checking AstRichTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstRichTooltip || set /a FAILED+=1
set /a TOTAL+=1

echo [9/147] Checking ElementMacTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementMacTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [10/147] Checking ElementMacDarkTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementMacDarkTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [11/147] Checking ElementDarkTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementDarkTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [12/147] Checking PopupShadow...
"%JRUN%" -ea -cp out org.swelement.core.PopupShadow || set /a FAILED+=1
set /a TOTAL+=1

echo [13/147] Checking Animator...
"%JRUN%" -ea -cp out org.swelement.core.Animator || set /a FAILED+=1
set /a TOTAL+=1

echo [14/147] Checking ElementTheme...
"%JRUN%" -ea -cp out org.swelement.core.ElementTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [15/147] Checking ThemeManager...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeManager || set /a FAILED+=1
set /a TOTAL+=1

echo [16/147] Checking ThemeTransition...
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTransition || set /a FAILED+=1
set /a TOTAL+=1

echo [17/147] Checking ElementLightTheme...
"%JRUN%" -ea -cp out org.swelement.core.theme.ElementLightTheme || set /a FAILED+=1
set /a TOTAL+=1

echo [18/147] Checking AnimationManager...
"%JRUN%" -ea -cp out org.swelement.core.AnimationManager || set /a FAILED+=1
set /a TOTAL+=1

echo [19/147] Checking SelfCheckBase...
"%JRUN%" -ea -cp out org.swelement.core.SelfCheckBase || set /a FAILED+=1
set /a TOTAL+=1

echo [20/147] Checking PaintingHelper...
"%JRUN%" -ea -cp out org.swelement.framework.util.PaintingHelper || set /a FAILED+=1
set /a TOTAL+=1

echo [21/147] Checking AstAbstractComponent...
"%JRUN%" -ea -cp out org.swelement.framework.AstAbstractComponent || set /a FAILED+=1
set /a TOTAL+=1


echo [22/147] Checking AstCloseButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstCloseButton || set /a FAILED+=1
set /a TOTAL+=1

echo [23/147] Checking AstTag...
"%JRUN%" -ea -cp out org.swelement.ui.AstTag || set /a FAILED+=1
set /a TOTAL+=1

echo [24/147] Checking AstAlert...
"%JRUN%" -ea -cp out org.swelement.ui.AstAlert || set /a FAILED+=1
set /a TOTAL+=1

echo [25/147] Checking AstSwitch...
"%JRUN%" -ea -cp out org.swelement.ui.AstSwitch || set /a FAILED+=1
set /a TOTAL+=1

echo [26/147] Checking AstRadio...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadio || set /a FAILED+=1
set /a TOTAL+=1

echo [27/147] Checking AstCheckbox...
"%JRUN%" -ea -cp out org.swelement.ui.AstCheckbox || set /a FAILED+=1
set /a TOTAL+=1

echo [28/147] Checking AstButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstButton || set /a FAILED+=1
set /a TOTAL+=1

echo [29/147] Checking AstTextArea...
"%JRUN%" -ea -cp out org.swelement.ui.AstTextArea || set /a FAILED+=1
set /a TOTAL+=1

echo [30/147] Checking AstInput...
"%JRUN%" -ea -cp out org.swelement.ui.AstInput || set /a FAILED+=1
set /a TOTAL+=1

echo [31/147] Checking AstInputNumber...
"%JRUN%" -ea -cp out org.swelement.ui.AstInputNumber || set /a FAILED+=1
set /a TOTAL+=1

echo [32/147] Checking AstSelect...
"%JRUN%" -ea -cp out org.swelement.ui.AstSelect || set /a FAILED+=1
set /a TOTAL+=1

echo [33/147] Checking AstDatePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstDatePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [34/147] Checking AstSteps...
"%JRUN%" -ea -cp out org.swelement.ui.AstSteps || set /a FAILED+=1
set /a TOTAL+=1

echo [35/147] Checking AstBreadcrumb...
"%JRUN%" -ea -cp out org.swelement.ui.AstBreadcrumb || set /a FAILED+=1
set /a TOTAL+=1

echo [36/147] Checking AstTabs...
"%JRUN%" -ea -cp out org.swelement.ui.AstTabs || set /a FAILED+=1
set /a TOTAL+=1

echo [37/147] Checking AstPagination...
"%JRUN%" -ea -cp out org.swelement.ui.AstPagination || set /a FAILED+=1
set /a TOTAL+=1

echo [38/147] Checking AstCollapse...
"%JRUN%" -ea -cp out org.swelement.ui.AstCollapse || set /a FAILED+=1
set /a TOTAL+=1

echo [39/147] Checking AstLoading...
"%JRUN%" -ea -cp out org.swelement.ui.AstLoading || set /a FAILED+=1
set /a TOTAL+=1

echo [40/147] Checking AstTooltip...
"%JRUN%" -ea -cp out org.swelement.ui.AstTooltip || set /a FAILED+=1
set /a TOTAL+=1

echo [41/147] Checking AstPopover...
"%JRUN%" -ea -cp out org.swelement.ui.AstPopover || set /a FAILED+=1
set /a TOTAL+=1

echo [42/147] Checking AstMessage...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessage || set /a FAILED+=1
set /a TOTAL+=1

echo [43/147] Checking AstDialog...
"%JRUN%" -ea -cp out org.swelement.ui.AstDialog || set /a FAILED+=1
set /a TOTAL+=1

echo [44/147] Checking AstIcon...
"%JRUN%" -ea -cp out org.swelement.ui.AstIcon || set /a FAILED+=1
set /a TOTAL+=1

echo [45/147] Checking AstAvatar...
"%JRUN%" -ea -cp out org.swelement.ui.AstAvatar || set /a FAILED+=1
set /a TOTAL+=1

echo [46/147] Checking AstBadge...
"%JRUN%" -ea -cp out org.swelement.ui.AstBadge || set /a FAILED+=1
set /a TOTAL+=1

echo [47/147] Checking AstProgress...
"%JRUN%" -ea -cp out org.swelement.ui.AstProgress || set /a FAILED+=1
set /a TOTAL+=1

echo [48/147] Checking AstDivider...
"%JRUN%" -ea -cp out org.swelement.ui.AstDivider || set /a FAILED+=1
set /a TOTAL+=1

echo [49/147] Checking AstTimeline...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimeline || set /a FAILED+=1
set /a TOTAL+=1

echo [50/147] Checking AstCard...
"%JRUN%" -ea -cp out org.swelement.ui.AstCard || set /a FAILED+=1
set /a TOTAL+=1

echo [51/147] Checking AstCalendar...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendar || set /a FAILED+=1
set /a TOTAL+=1

echo [52/147] Checking AstCarousel...
"%JRUN%" -ea -cp out org.swelement.ui.AstCarousel || set /a FAILED+=1
set /a TOTAL+=1

echo [53/147] Checking AstTree...
"%JRUN%" -ea -cp out org.swelement.ui.AstTree || set /a FAILED+=1
set /a TOTAL+=1

echo [54/147] Checking AstTable...
"%JRUN%" -ea -cp out org.swelement.ui.AstTable || set /a FAILED+=1
set /a TOTAL+=1

echo [55/147] Checking AstContainer...
"%JRUN%" -ea -cp out org.swelement.ui.AstContainer || set /a FAILED+=1
set /a TOTAL+=1

echo [56/147] Checking AstSlider...
"%JRUN%" -ea -cp out org.swelement.ui.AstSlider || set /a FAILED+=1
set /a TOTAL+=1

echo [57/147] Checking AstRate...
"%JRUN%" -ea -cp out org.swelement.ui.AstRate || set /a FAILED+=1
set /a TOTAL+=1

echo [58/147] Checking AstMenu...
"%JRUN%" -ea -cp out org.swelement.ui.AstMenu || set /a FAILED+=1
set /a TOTAL+=1

echo [59/147] Checking AstForm...
"%JRUN%" -ea -cp out org.swelement.ui.AstForm || set /a FAILED+=1
set /a TOTAL+=1

echo [60/147] Checking AstDropdown...
"%JRUN%" -ea -cp out org.swelement.ui.AstDropdown || set /a FAILED+=1
set /a TOTAL+=1

echo [61/147] Checking AstTimePicker...
"%JRUN%" -ea -cp out org.swelement.ui.AstTimePicker || set /a FAILED+=1
set /a TOTAL+=1

echo [62/147] Checking AstCascader...
"%JRUN%" -ea -cp out org.swelement.ui.AstCascader || set /a FAILED+=1
set /a TOTAL+=1

echo [63/147] Checking AstTransfer...
"%JRUN%" -ea -cp out org.swelement.ui.AstTransfer || set /a FAILED+=1
set /a TOTAL+=1

echo [64/147] Checking AstMessageBox...
"%JRUN%" -ea -cp out org.swelement.ui.AstMessageBox || set /a FAILED+=1
set /a TOTAL+=1

echo [65/147] Checking AstDrawer...
"%JRUN%" -ea -cp out org.swelement.ui.AstDrawer || set /a FAILED+=1
set /a TOTAL+=1

echo [66/147] Checking AstEmpty...
"%JRUN%" -ea -cp out org.swelement.ui.AstEmpty || set /a FAILED+=1
set /a TOTAL+=1

echo [67/147] Checking AstNotification...
"%JRUN%" -ea -cp out org.swelement.ui.AstNotification || set /a FAILED+=1
set /a TOTAL+=1

echo [68/147] Checking AstSegmented...
"%JRUN%" -ea -cp out org.swelement.ui.AstSegmented || set /a FAILED+=1
set /a TOTAL+=1

echo [69/147] Checking AstSplitButton...
"%JRUN%" -ea -cp out org.swelement.ui.AstSplitButton || set /a FAILED+=1
set /a TOTAL+=1

echo [70/147] Checking AstFloatField...
"%JRUN%" -ea -cp out org.swelement.ui.AstFloatField || set /a FAILED+=1
set /a TOTAL+=1

echo [71/147] Checking AstStyledLabel...
"%JRUN%" -ea -cp out org.swelement.ui.AstStyledLabel || set /a FAILED+=1
set /a TOTAL+=1

echo [72/147] Checking AstAutoComplete...
"%JRUN%" -ea -cp out org.swelement.ui.AstAutoComplete || set /a FAILED+=1
set /a TOTAL+=1

echo [73/147] Checking AstTabsDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstTabsDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [74/147] Checking AstMenuDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstMenuDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [75/147] Checking AstSegmentedDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstSegmentedDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [76/147] Checking AstSplitButtonDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstSplitButtonDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [77/147] Checking AstFloatFieldDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstFloatFieldDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [78/147] Checking MacTrafficLightsDemo...
"%JRUN%" -ea -cp out org.swelement.demo.MacTrafficLightsDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [79/147] Checking AstStepsDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstStepsDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [80/147] Checking AstTimelineDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstTimelineDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [81/147] Checking AstRadioDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstRadioDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [82/147] Checking AstCheckboxDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstCheckboxDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [83/147] Checking AstBreadcrumbDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstBreadcrumbDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [84/147] Checking AstCollapseDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstCollapseDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [85/147] Checking AstTimePickerDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstTimePickerDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [86/147] Checking AstDatePickerDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstDatePickerDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [87/147] Checking AstEmptyDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstEmptyDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [88/147] Checking AstNotificationDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstNotificationDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [89/147] Checking AstIconDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstIconDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [90/147] Checking AstTableDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstTableDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [91/147] Checking AstTriStateCheckBoxDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstTriStateCheckBoxDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [92/147] Checking AstProgressOverlayDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstProgressOverlayDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [93/147] Checking AstCircularProgressDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstCircularProgressDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [94/147] Checking AstRichTooltipDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstRichTooltipDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [95/147] Checking AstStyledLabelDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstStyledLabelDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [96/147] Checking AstCheckBoxTreeDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstCheckBoxTreeDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [97/147] Checking ComponentShowcase...
"%JRUN%" -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck || set /a FAILED+=1
set /a TOTAL+=1


echo [98/147] Checking LinearScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearScale || set /a FAILED+=1
set /a TOTAL+=1

echo [99/147] Checking CategoryScale...
"%JRUN%" -ea -cp out org.swelement.chart.CategoryScale || set /a FAILED+=1
set /a TOTAL+=1

echo [100/147] Checking Series...
"%JRUN%" -ea -cp out org.swelement.chart.Series || set /a FAILED+=1
set /a TOTAL+=1

echo [101/147] Checking ChartData...
"%JRUN%" -ea -cp out org.swelement.chart.ChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [102/147] Checking ChartPalette...
"%JRUN%" -ea -cp out org.swelement.chart.ChartPalette || set /a FAILED+=1
set /a TOTAL+=1

echo [103/147] Checking AstChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstChart || set /a FAILED+=1
set /a TOTAL+=1

echo [104/147] Checking AstBarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [105/147] Checking AstLineChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstLineChart || set /a FAILED+=1
set /a TOTAL+=1

echo [106/147] Checking AstPieChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstPieChart || set /a FAILED+=1
set /a TOTAL+=1

echo [107/147] Checking AstSparkline...
"%JRUN%" -ea -cp out org.swelement.ui.AstSparkline || set /a FAILED+=1
set /a TOTAL+=1

echo [108/147] Checking AstStatistic...
"%JRUN%" -ea -cp out org.swelement.ui.AstStatistic || set /a FAILED+=1
set /a TOTAL+=1

echo [109/147] Compiling DocSnippetCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\DocSnippetCheck.java >nul 2>nul
set /a TOTAL+=1

echo [110/147] Checking docs consistency (snippets / links / commands)...
"%JRUN%" -cp out DocSnippetCheck . || set /a FAILED+=1
set /a TOTAL+=1

echo [111/147] Checking PolarCoord...
"%JRUN%" -ea -cp out org.swelement.chart.PolarCoord || set /a FAILED+=1
set /a TOTAL+=1

echo [112/147] Checking XYSeries...
"%JRUN%" -ea -cp out org.swelement.chart.XYSeries || set /a FAILED+=1
set /a TOTAL+=1

echo [113/147] Checking XYChartData...
"%JRUN%" -ea -cp out org.swelement.chart.XYChartData || set /a FAILED+=1
set /a TOTAL+=1

echo [114/147] Checking AstRadarChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstRadarChart || set /a FAILED+=1
set /a TOTAL+=1

echo [115/147] Checking AstScatterChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstScatterChart || set /a FAILED+=1
set /a TOTAL+=1

echo [116/147] Checking AstGauge...
"%JRUN%" -ea -cp out org.swelement.ui.AstGauge || set /a FAILED+=1
set /a TOTAL+=1

echo [117/147] Checking LinearColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [118/147] Checking HeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.HeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [119/147] Checking CalendarHeatmapData...
"%JRUN%" -ea -cp out org.swelement.chart.CalendarHeatmapData || set /a FAILED+=1
set /a TOTAL+=1

echo [120/147] Checking AstHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [121/147] Checking AstCalendarHeatmap...
"%JRUN%" -ea -cp out org.swelement.ui.AstCalendarHeatmap || set /a FAILED+=1
set /a TOTAL+=1

echo [122/147] Checking AstFunnel...
"%JRUN%" -ea -cp out org.swelement.ui.AstFunnel || set /a FAILED+=1
set /a TOTAL+=1

echo [123/147] Checking ColorMode...
"%JRUN%" -ea -cp out org.swelement.chart.ColorMode || set /a FAILED+=1
set /a TOTAL+=1

echo [124/147] Checking Candle...
"%JRUN%" -ea -cp out org.swelement.chart.Candle || set /a FAILED+=1
set /a TOTAL+=1

echo [125/147] Checking CandleData...
"%JRUN%" -ea -cp out org.swelement.chart.CandleData || set /a FAILED+=1
set /a TOTAL+=1

echo [126/147] Checking ChartZoom...
"%JRUN%" -ea -cp out org.swelement.chart.ChartZoom || set /a FAILED+=1
set /a TOTAL+=1

echo [127/147] Checking AstCandlestickChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstCandlestickChart || set /a FAILED+=1
set /a TOTAL+=1

echo [128/147] Checking AstBoxPlotChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstBoxPlotChart || set /a FAILED+=1
set /a TOTAL+=1

echo [129/147] Checking AstWaterfallChart...
"%JRUN%" -ea -cp out org.swelement.ui.AstWaterfallChart || set /a FAILED+=1
set /a TOTAL+=1

echo [130/147] Checking AstChartDemo...
"%JRUN%" -ea -cp out org.swelement.demo.AstChartDemo --selfcheck || set /a FAILED+=1
set /a TOTAL+=1

echo [131/147] Checking TreemapNode...
"%JRUN%" -ea -cp out org.swelement.chart.TreemapNode || set /a FAILED+=1
set /a TOTAL+=1

echo [132/147] Checking Squarify...
"%JRUN%" -ea -cp out org.swelement.chart.Squarify || set /a FAILED+=1
set /a TOTAL+=1

echo [133/147] Checking SankeyData...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyData || set /a FAILED+=1
set /a TOTAL+=1

echo [134/147] Checking SankeyLayout...
"%JRUN%" -ea -cp out org.swelement.chart.SankeyLayout || set /a FAILED+=1
set /a TOTAL+=1

echo [135/147] Checking AstTreemap...
"%JRUN%" -ea -cp out org.swelement.ui.AstTreemap || set /a FAILED+=1
set /a TOTAL+=1

echo [136/147] Checking AstSankey...
"%JRUN%" -ea -cp out org.swelement.ui.AstSankey || set /a FAILED+=1
set /a TOTAL+=1

echo [137/147] Checking LogColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.LogColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [138/147] Checking QuantileColorScale...
"%JRUN%" -ea -cp out org.swelement.chart.QuantileColorScale || set /a FAILED+=1
set /a TOTAL+=1

echo [139/147] Checking ChartExportUtil...
"%JRUN%" -ea -cp out org.swelement.framework.util.ChartExportUtil || set /a FAILED+=1
set /a TOTAL+=1

echo [140/147] Checking Space...
"%JRUN%" -ea -cp out org.swelement.core.theme.Space || set /a FAILED+=1
set /a TOTAL+=1

echo [141/147] Checking SizeTier...
"%JRUN%" -ea -cp out org.swelement.core.theme.SizeTier || set /a FAILED+=1
set /a TOTAL+=1

echo [142/147] Checking AstSpace...
"%JRUN%" -ea -cp out org.swelement.ui.AstSpace || set /a FAILED+=1
set /a TOTAL+=1

echo [143/147] Checking AstRow...
"%JRUN%" -ea -cp out org.swelement.ui.AstRow || set /a FAILED+=1
set /a TOTAL+=1

echo [144/147] Checking AstColumn...
"%JRUN%" -ea -cp out org.swelement.ui.AstColumn || set /a FAILED+=1
set /a TOTAL+=1

echo [145/147] Checking AstPanel...
"%JRUN%" -ea -cp out org.swelement.ui.AstPanel || set /a FAILED+=1
set /a TOTAL+=1

echo [146/147] Checking AstSection...
"%JRUN%" -ea -cp out org.swelement.ui.AstSection || set /a FAILED+=1
set /a TOTAL+=1

echo [147/147] Checking AstGrid...
"%JRUN%" -ea -cp out org.swelement.ui.AstGrid || set /a FAILED+=1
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
