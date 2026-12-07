@echo off
rem JUnit fast lane (batch 23): data-layer tests and headless-safe component tests -
rem no windows, no EDT pumping, any CI runner. Needs main build output out/ (run build.bat first).
setlocal
set JAVAC=javac
set JRUN=java
if exist "C:\Program Files\Java\jdk1.8.0_311\bin\javac.exe" set JAVAC=C:\Program Files\Java\jdk1.8.0_311\bin\javac.exe
if exist "C:\Program Files\Java\jdk1.8.0_311\bin\java.exe" set JRUN=C:\Program Files\Java\jdk1.8.0_311\bin\java.exe

if not exist out\org\swelement\core\Animator.class (
  echo [pre-check] main build output out\ missing, run build.bat first
  exit /b 2
)

echo [1/2] Compiling data-layer tests...
if not exist out-test mkdir out-test
"%JAVAC%" -encoding UTF-8 -cp "out;lib\junit-4.13.2.jar;lib\hamcrest-core-1.3.jar" -d out-test test\java\org\swelement\chart\SquarifyTest.java test\java\org\swelement\chart\SpcStatisticsTest.java test\java\org\swelement\chart\SankeyDataTest.java test\java\org\swelement\framework\util\TableExportUtilTest.java test\java\org\swelement\core\EasingTest.java test\java\org\swelement\core\ListenerListTest.java test\java\org\swelement\ui\AstFormFieldChangeTest.java test\java\org\swelement\ui\AstRichTooltipManagerTest.java test\java\org\swelement\core\ElementThemeTest.java test\java\org\swelement\core\theme\SpaceSizeTierTest.java test\java\org\swelement\ui\AstFormAsyncTest.java test\java\org\swelement\composite\DataLoaderTest.java test\java\org\swelement\composite\PageSchemaTest.java test\java\org\swelement\ui\BarcodeEncoderTest.java test\java\org\swelement\ui\QrEncoderTest.java test\java\org\swelement\chart\GanttDataTest.java test\java\org\swelement\chart\CandleDataTest.java test\java\org\swelement\chart\LinearScaleTest.java test\java\org\swelement\chart\ChartMiscDataTest.java test\java\org\swelement\framework\util\AwaitUtilTest.java test\java\org\swelement\framework\HoverRelayTest.java test\java\org\swelement\framework\util\MiniJsonTest.java test\java\org\swelement\ui\DynamicFormSchemaTest.java
if errorlevel 1 (
  echo test compile FAILED
  exit /b 1
)

echo [2/2] Running JUnit suite...
"%JRUN%" -cp "out;out-test;lib\junit-4.13.2.jar;lib\hamcrest-core-1.3.jar" org.junit.runner.JUnitCore org.swelement.chart.SquarifyTest org.swelement.chart.SpcStatisticsTest org.swelement.chart.SankeyDataTest org.swelement.framework.util.TableExportUtilTest org.swelement.core.EasingTest org.swelement.core.ListenerListTest org.swelement.ui.AstFormFieldChangeTest org.swelement.ui.AstRichTooltipManagerTest org.swelement.core.ElementThemeTest org.swelement.core.theme.SpaceSizeTierTest org.swelement.ui.AstFormAsyncTest org.swelement.composite.DataLoaderTest org.swelement.composite.PageSchemaTest org.swelement.ui.BarcodeEncoderTest org.swelement.ui.QrEncoderTest org.swelement.chart.GanttDataTest org.swelement.chart.CandleDataTest org.swelement.chart.LinearScaleTest org.swelement.chart.ChartMiscDataTest org.swelement.framework.util.AwaitUtilTest org.swelement.framework.HoverRelayTest org.swelement.framework.util.MiniJsonTest org.swelement.ui.DynamicFormSchemaTest
if errorlevel 1 (
  echo ========================================
  echo   DATA-LAYER TESTS FAILED
  echo ========================================
  exit /b 1
)
echo ========================================
echo   ALL DATA-LAYER TESTS PASSED
echo ========================================
exit /b 0
