package org.swelement.demo.showcase;

import org.swelement.chart.BoxPlotData;
import org.swelement.chart.CalendarHeatmapData;
import org.swelement.chart.Candle;
import org.swelement.chart.CandleData;
import org.swelement.chart.ChartData;
import org.swelement.chart.ColorMode;
import org.swelement.chart.GanttBar;
import org.swelement.chart.GanttData;
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.chart.LogColorScale;
import org.swelement.chart.SankeyData;
import org.swelement.chart.Series;
import org.swelement.chart.SpcStatistics.SpcRule;
import org.swelement.chart.TreemapNode;
import org.swelement.chart.WaferMapData;
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;
import org.swelement.composite.AstBomExplorerView;
import org.swelement.composite.AstChecklistCard;
import org.swelement.composite.AstCrudPage;
import org.swelement.composite.AstDeviceMonitorView;
import org.swelement.composite.AstFilterBar;
import org.swelement.composite.AstFormDialog;
import org.swelement.composite.AstFormDrawer;
import org.swelement.composite.AstRecordList;
import org.swelement.composite.AstAndonBoard;
import org.swelement.composite.AstHandoverLog;
import org.swelement.composite.AstIqcCard;
import org.swelement.composite.AstApprovalView;
import org.swelement.composite.AstDescCard;
import org.swelement.composite.AstSectionCard;
import org.swelement.composite.AstFormList;
import org.swelement.composite.AstKpiBoard;
import org.swelement.composite.AstMasterDetailView;
import org.swelement.composite.AstScheduleBoard;
import org.swelement.composite.AstShellPage;
import org.swelement.composite.AstSpcAnalysisPage;
import org.swelement.composite.AstToolLifeView;
import org.swelement.composite.AstTraceabilityView;
import org.swelement.composite.AstWorkOrderReportPage;
import org.swelement.composite.DataLoader;
import org.swelement.core.AnimatedPopup;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.Space;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.demo.ShowcaseRegistry.ExampleEntry;
import org.swelement.framework.AsyncTasks;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.ChartExportUtil;
import org.swelement.ui.AstAlarmPanel;
import org.swelement.ui.AstAffix;
import org.swelement.ui.AstAlert;
import org.swelement.ui.AstAnchor;
import org.swelement.ui.AstAutoComplete;
import org.swelement.ui.AstAvatar;
import org.swelement.ui.AstAvatarGroup;
import org.swelement.ui.AstBadge;
import org.swelement.ui.AstBarcode;
import org.swelement.ui.AstBarChart;
import org.swelement.ui.AstBoxPlotChart;
import org.swelement.ui.AstBreadcrumb;
import org.swelement.ui.AstBulletChart;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCalendar;
import org.swelement.ui.AstCalendarHeatmap;
import org.swelement.ui.AstCandlestickChart;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstCarousel;
import org.swelement.ui.AstCascader;
import org.swelement.ui.AstChart;
import org.swelement.ui.AstCheckbox;
import org.swelement.ui.AstCircularProgress;
import org.swelement.ui.AstCloseButton;
import org.swelement.ui.AstCollapse;
import org.swelement.ui.AstColumn;
import org.swelement.ui.AstContainer;
import org.swelement.ui.AstContextMenu;
import org.swelement.ui.AstControlChart;
import org.swelement.ui.AstDatePicker;
import org.swelement.ui.AstDescriptions;
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstDivider;
import org.swelement.ui.AstDrawer;
import org.swelement.ui.AstDropdown;
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstPopconfirm;
import org.swelement.ui.AstBacktop;
import org.swelement.ui.AstCommandPalette;
import org.swelement.ui.DynamicFormSchema;
import org.swelement.ui.AstColorPicker;
import org.swelement.core.theme.BrandTheme;
import org.swelement.ui.AstFloatButton;
import org.swelement.ui.AstFloatField;
import org.swelement.ui.AstForm;
import org.swelement.ui.AstFunnel;
import org.swelement.ui.AstGantt;
import org.swelement.ui.AstGauge;
import org.swelement.ui.AstGrid;
import org.swelement.ui.AstHeatmap;
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstInput;
import org.swelement.ui.AstInputNumber;
import org.swelement.ui.AstLineChart;
import org.swelement.ui.AstLoading;
import org.swelement.ui.AstMenu;
import org.swelement.ui.AstMessage;
import org.swelement.ui.AstMessageBox;
import org.swelement.ui.AstNotification;
import org.swelement.ui.AstPagination;
import org.swelement.ui.AstPanel;
import org.swelement.ui.AstParetoChart;
import org.swelement.ui.AstPieChart;
import org.swelement.ui.AstPopover;
import org.swelement.ui.AstProgress;
import org.swelement.ui.AstProgressOverlay;
import org.swelement.ui.AstQrCode;
import org.swelement.ui.AstRadarChart;
import org.swelement.ui.AstRadio;
import org.swelement.ui.AstRate;
import org.swelement.ui.AstResult;
import org.swelement.ui.AstRichTooltip;
import org.swelement.ui.AstRichTooltipManager;
import org.swelement.ui.AstRow;
import org.swelement.ui.AstSankey;
import org.swelement.ui.AstScanField;
import org.swelement.ui.AstScatterChart;
import org.swelement.ui.AstSearchInput;
import org.swelement.ui.AstSegmented;
import org.swelement.ui.AstSection;
import org.swelement.ui.AstSelect;
import org.swelement.ui.AstSkeleton;
import org.swelement.ui.AstSlider;
import org.swelement.ui.AstSpace;
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstSplit;
import org.swelement.ui.AstSplitButton;
import org.swelement.ui.AstStatistic;
import org.swelement.ui.AstSteps;
import org.swelement.ui.AstStyledLabel;
import org.swelement.ui.AstSwitch;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;
import org.swelement.ui.AstTabs;
import org.swelement.ui.AstTag;
import org.swelement.ui.AstTour;
import org.swelement.ui.AstTextArea;
import org.swelement.ui.AstTimePicker;
import org.swelement.ui.AstTimeline;
import org.swelement.ui.AstTooltip;
import org.swelement.ui.AstTransfer;
import org.swelement.ui.AstTree;
import org.swelement.ui.AstTreeSelect;
import org.swelement.ui.AstUpload;
import org.swelement.ui.AstTreemap;
import org.swelement.ui.AstTriStateCheckBox;
import org.swelement.ui.AstWaferMap;
import org.swelement.ui.AstWaterfallChart;
import org.swelement.ui.AstWatermark;
import org.swelement.ui.AstWizard;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.swelement.demo.ShowcaseRegistry;
import org.swelement.demo.ShowcaseSections;

import static org.swelement.demo.showcase.ShowcaseKit.*;

/**
 * Showcase 共享工具集（agent-ready P2 Task 3 自 ComponentShowcase 拆出）：
 * 分类键常量 / 示例代码片段常量 / 页面排版辅助（vstack·row·lbl·section·fixed·trigger）/
 * 图标网格（createIconGrid·buildIconGrid·IconGridCell）/ 跨页共享宿主状态
 * （frame·sharedPalette）与循环演示定时器熄火（stopXxx 四族）。
 * 全部 public static：原私有实现逐行搬移，仅可见性放开供分类页与宿主引用。
 */
public final class ShowcaseKit {
    private ShowcaseKit() { }

    /** 分类名（顺序即菜单顺序；「聚合组件」= 组合层 composite 包场景件；
     *  「布局」为布局体系 P1/P2 实景页，非单组件 ExampleEntry）。 */
    public static final String CAT_BASIC = "demo.category.basic";
    public static final String CAT_INPUT = "demo.category.input";
    public static final String CAT_DATA = "demo.category.data";
    public static final String CAT_CHART = "demo.category.chart";
    public static final String CAT_FEEDBACK = "demo.category.feedback";
    public static final String CAT_NAV = "demo.category.nav";
    public static final String CAT_OTHER = "demo.category.other";
    public static final String CAT_COMPOSITE = "demo.category.composite";
    public static final String CAT_LAYOUT = "demo.category.layout";
    /** 无障碍演示分类（批次三 · 3a：读屏语义演示页）。 */
    public static final String CAT_A11Y = "demo.category.a11y";
    /** 注册一条 ExampleEntry（name = 类名导航键；displayName = 菜单/概览显示的中文名）。 */
    public static void reg(String category, String name, String displayName, String keywords, Supplier<JComponent> factory) {
        ShowcaseRegistry.reg(category, name, displayName, keywords, factory);
    }

    /** 注册一条带示例代码片段的 ExampleEntry（试点组件，T3）。 */
    public static void reg(String category, String name, String displayName, String keywords,
                            Supplier<JComponent> factory, String codeSample) {
        ShowcaseRegistry.reg(category, name, displayName, keywords, factory, codeSample);
    }
    // ==================== 示例代码片段（T3，与页面内容一致；SampleCodeCheck 校验签名不漂移） ====================

    public static final String CODE_SAMPLE_BUTTON =
            "AstButton ok = new AstButton(\"确定\", AstButton.Type.PRIMARY, false);\n" +
            "AstButton plain = new AstButton(\"朴素\", AstButton.Type.PRIMARY, true);   // plain 朴素\n" +
            "AstButton text = new AstButton(\"文本按钮\");\n" +
            "text.setTextStyle(true);                 // 文本按钮（无边框）\n" +
            "ok.setSize(SizeTier.LARGE);              // 档位 LARGE/DEFAULT/SMALL（高 40/32/28）\n" +
            "ok.setRound(true);                       // 圆角\n" +
            "ok.setLoading(true);                     // 加载中\n" +
            "text.setEnabled(false);                  // 禁用\n" +
            "text.addActionListener(new java.awt.event.ActionListener() {\n" +
            "    public void actionPerformed(java.awt.event.ActionEvent e) { /* 点击回调 */ }\n" +
            "});";

    public static final String CODE_SAMPLE_INPUT =
            "AstInput input = new AstInput(\"请输入内容\");              // 占位提示\n" +
            "AstInput pwd = new AstInput(\"请输入密码\", AstInput.Mode.PASSWORD);\n" +
            "input.setColumns(16);                    // 建议列宽\n" +
            "input.setPrefixIcon(AstIcon.SEARCH);     // 前缀图标\n" +
            "input.setSize(SizeTier.SMALL);           // 档位 LARGE/DEFAULT/SMALL\n" +
            "pwd.setEnabled(false);                   // 禁用\n" +
            "input.setFormValue(\"element\");          // 表单口径写入（等价 setText）\n" +
            "pwd.setInvalid(true);                    // 校验失败态（红框提示）\n" +
            "String v = input.getText();              // 取值";

    public static final String CODE_SAMPLE_SELECT =
            "AstSelect single = new AstSelect(new String[]{\"北京\", \"上海\", \"广州\", \"深圳\"});\n" +
            "single.setSelectedValue(\"上海\");         // 按值选中\n" +
            "AstSelect multi = new AstSelect(true, true);   // 多选 + 可过滤\n" +
            "multi.addOption(new AstSelect.Option(\"Java\", \"java\"));\n" +
            "multi.addOption(new AstSelect.Option(\"Groovy\", \"groovy\", null, true));  // 第 4 参 = 禁用项\n" +
            "multi.addOption(new AstSelect.Option(\"后端\", \"backend\", \"研发\", false));  // 第 3 参 = 分组名\n" +
            "single.setSize(SizeTier.DEFAULT);        // 档位 LARGE/DEFAULT/SMALL\n" +
            "single.setEnabled(false);                // 禁用\n" +
            "single.clearSelection();                 // 清空选中\n" +
            "Object v = single.getSelectedValue();    // 读取选中值";

    public static final String CODE_SAMPLE_DATE_PICKER =
            "AstDatePicker dp = new AstDatePicker();          // 默认今天\n" +
            "dp.setSize(SizeTier.SMALL);              // 档位 LARGE/DEFAULT/SMALL\n" +
            "AstDatePicker withValue = new AstDatePicker(LocalDate.now().plusDays(7)); // sample: skip（LocalDate 非组件 API）\n" +
            "dp.setEnabled(false);                    // 禁用\n" +
            "dp.setDateRange(LocalDate.now(), LocalDate.now().plusDays(30)); // sample: skip（同上）\n" +
            "java.util.function.Consumer<LocalDate> onDate = new java.util.function.Consumer<LocalDate>() {\n" +
            "    public void accept(LocalDate d) { /* 选中日期回调 */ }\n" +
            "};\n" +
            "dp.addDateChangeListener(onDate);        // 注册（多播，注册序触发）";

    public static final String CODE_SAMPLE_DIALOG =
            "// owner: 宿主 Window（如 JFrame）；body 可为任意 JComponent\n" +
            "AstDialog.show(owner, \"自定义对话框\", new AstTextArea(\"备注内容…\", 3, 22),\n" +
            "        new AstDialog.ResultCallback() {\n" +
            "            public void onResult(int resultCode) {\n" +
            "                boolean ok = resultCode == AstDialog.RESULT_OK;   // 1=OK 2=CANCEL\n" +
            "            }\n" +
            "});\n" +
            "\n" +
            "// 自定义按钮文案（okText / cancelText 重载）\n" +
            "AstDialog.show(owner, \"删除确认\", \"删 除\", \"取 消\",\n" +
            "        new AstTextArea(\"该操作不可恢复\", 2, 22),\n" +
            "        new AstDialog.ResultCallback() {\n" +
            "            public void onResult(int resultCode) { /* 同一回调协议 */ }\n" +
            "});";

    public static final String CODE_SAMPLE_TABLE =
            "AstTable table = new AstTable(new AstTableColumn[]{\n" +
            "        new AstTableColumn(\"姓名\", 110),\n" +
            "        new AstTableColumn(\"工号\", 90, AstTable.Align.CENTER),\n" +
            "        new AstTableColumn(\"部门\", 150),\n" +
            "});\n" +
            "table.addRow(\"员工一\", 1001, \"平台研发\", \"2023-01-15\");   // 逐行追加\n" +
            "table.addRow(\"员工二\", 1002, \"业务中台\", \"2023-03-20\");\n" +
            "table.setSelectedRow(0);                 // 选中首行\n" +
            "int row = table.getSelectedRow();        // 读取选中行（数据视图口径）\n" +
            "table.setSize(SizeTier.DEFAULT);         // 档位 LARGE/DEFAULT/SMALL";

    public static final String CODE_SAMPLE_PAGINATION =
            "AstPagination pg = new AstPagination(200, 10, 3);   // 总条数 / 每页条数 / 当前页\n" +
            "pg.setSize(SizeTier.SMALL);              // 档位 LARGE/DEFAULT/SMALL\n" +
            "pg.setTotal(500);                        // 数据总量变化（重算总页数）\n" +
            "pg.setPageSize(20);                      // 每页条数变化\n" +
            "pg.addPageChangeListener(new java.util.function.IntConsumer() {\n" +
            "    public void accept(int page) { /* 翻页回调，page 为新页码 */ }\n" +
            "});\n" +
            "int size = pg.getPageSize();             // 读取当前每页条数";

    public static final String CODE_SAMPLE_FORM =
            "AstForm form = new AstForm();\n" +
            "AstInput user = new AstInput(\"请输入用户名\");\n" +
            "AstInput mail = new AstInput(\"请输入邮箱\");\n" +
            "form.addField(\"用户名\", user, new AstForm.RequiredRule(), new AstForm.MinLengthRule(3));\n" +
            "form.addField(\"邮箱\", mail, new AstForm.RequiredRule(), new AstForm.EmailRule());\n" +
            "boolean pass = form.validateForm();      // 整体校验\n" +
            "java.util.Map<String, String> errs = form.getErrors();   // 失败明细\n" +
            "form.setSize(SizeTier.DEFAULT);";

    // ---- 图表样本（暗色图表批 T3）：org.swelement.chart 数据类用 FQN（探针未 import 该包），
    //      非 Ast* 类型的方法调用行加 // sample: skip 豁免名称级校验（编译级仍全文真实编译）。----

    public static final String CODE_SAMPLE_BAR =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"一\", \"二\", \"三\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"A\", 10d, 30d, 20d));          // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"B\", 15d, 10d, 25d));          // sample: skip\n" +
            "AstBarChart bar = new AstBarChart(d);\n" +
            "bar.setTitle(\"月度收支\");                // 标题（AstChart 基类）\n" +
            "bar.setAxisNames(\"月份\", \"金额（元）\");    // 轴名称（null = 该轴不显示）\n" +
            "bar.setStacked(true);                    // 堆叠柱（false = 分组）\n" +
            "bar.setLegendVisible(true);              // 图例开关\n" +
            "bar.setPreferredSize(new Dimension(620, 340));   // 页面大展示位尺寸";

    public static final String CODE_SAMPLE_LINE =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"1月\", \"2月\", \"3月\", \"4月\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"北京\", 82d, 78d, 90d, 86d));  // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"上海\", 70d, 74d, 68d, 82d));  // sample: skip\n" +
            "AstLineChart line = new AstLineChart(d);\n" +
            "line.setTitle(\"季度趋势\");\n" +
            "line.setAxisNames(\"月份\", \"销量（吨）\");   // 轴名称（null = 该轴不显示）\n" +
            "line.setSmooth(true);                    // 平滑曲线\n" +
            "line.setArea(true);                      // 面积填充\n" +
            "line.setLegendVertical(true);            // 图例竖排\n" +
            "line.isLegendVisible();                  // 读取图例可见性";

    public static final String CODE_SAMPLE_PIE =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"甲\", \"乙\", \"丙\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"V\", 40d, 30d, 30d));          // sample: skip\n" +
            "AstPieChart pie = new AstPieChart(d);\n" +
            "pie.setTitle(\"流量来源\");\n" +
            "pie.setDonut(true);                      // 环形图（setDonutRatio 调内径占比）\n" +
            "pie.setLabelEnabled(true);               // 引导线标签\n" +
            "pie.setLabelLineLength(14);              // 引导线长度\n" +
            "pie.setLegendVertical(true);             // 图例竖排\n" +
            "pie.isDonut();                           // 读取环形态";

    public static final String CODE_SAMPLE_SCATTER =
            "org.swelement.chart.XYChartData d = new org.swelement.chart.XYChartData();  // sample: skip\n" +
            "d.addXYSeries(new org.swelement.chart.XYSeries(\"A\",   // sample: skip\n" +
            "        new double[]{10, 20}, new double[]{25, 40}));   // 每点 = {x, y}   // sample: skip\n" +
            "AstScatterChart scatter = new AstScatterChart(d);\n" +
            "scatter.setBubbleEnabled(true);          // 气泡模式（{x, y, size} 三维点）\n" +
            "scatter.setAxisNames(\"广告投入\", \"销量\");   // 轴名称（AstChart 基类）\n" +
            "scatter.setBrushEnabled(true);           // 框选刷选（与 dataZoom 并存，V5）\n" +
            "scatter.addBrushListener(new AstChart.BrushListener() {\n" +
            "    public void brushSelected(java.util.List<Integer> idx, java.util.List<double[]> pts) { }\n" +
            "    public void brushCleared() { }\n" +
            "});";

    public static final String CODE_SAMPLE_RADAR =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"产品\", \"价格\", \"服务\", \"速度\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"A\", 90d, 75d, 85d, 80d));     // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"B\", 78d, 88d, 70d, 92d));     // sample: skip\n" +
            "AstRadarChart radar = new AstRadarChart(d);\n" +
            "radar.setTitle(\"能力雷达\");\n" +
            "radar.setMax(100);                       // 固定最大值（缺省按系列值自适应）\n" +
            "radar.setLegendVisible(true);\n" +
            "radar.getChartData();                    // 读取数据";

    public static final String CODE_SAMPLE_BOX =
            "org.swelement.chart.BoxPlotData d = new org.swelement.chart.BoxPlotData();  // sample: skip\n" +
            "d.add(\"甲组\", 60, 70, 78, 85, 95);      // min / q1 / median / q3 / max   // sample: skip\n" +
            "d.addOutlier(\"甲组\", 52);                // 异常点：须线之外画空心圆   // sample: skip\n" +
            "d.addOutlier(\"甲组\", 102);               // sample: skip\n" +
            "d.add(\"乙组\", 55, 65, 72, 80, 88);      // sample: skip\n" +
            "d.addOutlier(\"乙组\", 45);                // sample: skip\n" +
            "AstBoxPlotChart box = new AstBoxPlotChart(d);\n" +
            "box.setTitle(\"三组评分分布\");\n" +
            "box.setLegendVisible(true);              // 图例开关（AstChart 基类）";

    public static final String CODE_SAMPLE_CANDLE =
            "org.swelement.chart.CandleData d = new org.swelement.chart.CandleData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"1日\", \"2日\", \"3日\"));   // sample: skip\n" +
            "d.addAll(java.util.Arrays.asList(   // sample: skip\n" +
            "        new org.swelement.chart.Candle(100, 104, 98, 103),   // open / high / low / close   // sample: skip\n" +
            "        new org.swelement.chart.Candle(103, 105, 101, 102)));  // sample: skip\n" +
            "AstCandlestickChart candle = new AstCandlestickChart(d);\n" +
            "candle.setTitle(\"近 12 日 K 线\");\n" +
            "candle.setZoomEnabled(true);             // dataZoom 缩放滑块\n" +
            "candle.setColorMode(org.swelement.chart.ColorMode.INTERNATIONAL);   // INTERNATIONAL / CHINA   // sample: skip\n" +
            "candle.getColorMode();                   // 读取当前涨跌配色";

    public static final String CODE_SAMPLE_WATERFALL =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"薪资\", \"副业\", \"房租\", \"日用\", \"结余\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"收支\", 120d, 80d, -40d, 60d, 220d));  // sample: skip\n" +
            "AstWaterfallChart wf = new AstWaterfallChart(d);\n" +
            "wf.setTitle(\"月度收支增量\");\n" +
            "wf.setTotalItem(4);                      // 末项标记为合计柱\n" +
            "wf.setColorMode(org.swelement.chart.ColorMode.CHINA);   // 涨跌配色   // sample: skip\n" +
            "int total = wf.getTotalItem();           // 读取合计柱下标";

    public static final String CODE_SAMPLE_FUNNEL =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"访问\", \"咨询\", \"成交\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"转化\", 100d, 60d, 30d));      // sample: skip\n" +
            "AstFunnel funnel = new AstFunnel(d);\n" +
            "funnel.setData(d);                       // 整体替换数据\n" +
            "funnel.getChartData();                   // 读取当前数据\n" +
            "funnel.setPreferredSize(new Dimension(620, 340));\n" +
            "funnel.setOpaque(false);                 // 透明底融入页面";

    public static final String CODE_SAMPLE_GAUGE =
            "AstGauge gauge = new AstGauge(72, 0, 100);   // 当前值 / min / max\n" +
            "gauge.setLabel(\"完成率\");                // 中心标签\n" +
            "gauge.setValue(88);                      // 更新数值（动画过渡到目标值）\n" +
            "gauge.setThresholds(60, 85);             // warn / danger 阈值（分段变色）\n" +
            "gauge.setColor(new Color(0x409EFF));     // 单色覆盖（null 恢复阈值配色）\n" +
            "double v = gauge.getValue();             // 读取当前值\n" +
            "double max = gauge.getMax();             // 读取量程上限\n" +
            "gauge.setPreferredSize(new Dimension(240, 200));";

    public static final String CODE_SAMPLE_HEATMAP =
            "org.swelement.chart.HeatmapData d = new org.swelement.chart.HeatmapData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"一\", \"二\", \"三\"),   // sample: skip\n" +
            "        java.util.Arrays.asList(\"A\", \"B\", \"C\", \"D\"),   // sample: skip\n" +
            "        new double[][]{{5d, 12d, 8d, 3d}, {9d, Double.NaN, 14d, 6d}, {2d, 7d, 11d, 16d}});   // NaN = 空格   // sample: skip\n" +
            "org.swelement.chart.LinearColorScale linear =\n" +
            "        org.swelement.chart.LinearColorScale.blueGreenRed();   // 线性预设色标   // sample: skip\n" +
            "AstHeatmap heat = new AstHeatmap(d, linear);\n" +
            "heat.setShowHeaders(true);               // 行 / 列表头\n" +
            "heat.setColorScale(new org.swelement.chart.LogColorScale(   // V6：对数色标热切换\n" +
            "        new Color(0x409EFF), new Color(0xF56C6C)));   // sample: skip\n" +
            "heat.getColorScale();                    // 读取当前色标";

    public static final String CODE_SAMPLE_CALENDAR =
            "org.swelement.chart.CalendarHeatmapData d =\n" +
            "        new org.swelement.chart.CalendarHeatmapData();   // sample: skip\n" +
            "d.put(LocalDate.now(), 2d);              // 单日数值   // sample: skip\n" +
            "d.put(LocalDate.now().minusDays(1), 5.5d);   // sample: skip\n" +
            "org.swelement.chart.LinearColorScale scale =\n" +
            "        org.swelement.chart.LinearColorScale.blueGreenRed();   // sample: skip\n" +
            "AstCalendarHeatmap cal = new AstCalendarHeatmap(d, scale);\n" +
            "cal.setLegendEnabled(true);              // 底部数值图例\n" +
            "cal.setColorScale(new org.swelement.chart.LogColorScale(   // V6：对数色标热切换\n" +
            "        new Color(0x409EFF), new Color(0xF56C6C)));   // sample: skip\n" +
            "cal.getColorScale();                     // 读取当前色标";

    public static final String CODE_SAMPLE_SANKEY =
            "org.swelement.chart.SankeyData d = new org.swelement.chart.SankeyData();  // sample: skip\n" +
            "d.addNode(\"火电\");                      // sample: skip\n" +
            "d.addNode(\"水电\");                      // sample: skip\n" +
            "d.addNode(\"电网\");                      // sample: skip\n" +
            "d.addNode(\"工业\");                      // sample: skip\n" +
            "d.addLink(\"火电\", \"电网\", 60);          // src / dst / value   // sample: skip\n" +
            "d.addLink(\"水电\", \"电网\", 40);          // sample: skip\n" +
            "d.addLink(\"电网\", \"工业\", 55);          // sample: skip\n" +
            "AstSankey sankey = new AstSankey(d);\n" +
            "sankey.setSankeyData(d);                 // 亦可整体替换数据\n" +
            "sankey.setPreferredSize(new Dimension(620, 360));";

    public static final String CODE_SAMPLE_TREEMAP =
            "org.swelement.chart.TreemapNode tree = org.swelement.chart.TreemapNode.group(\"全渠道\",   // sample: skip\n" +
            "        java.util.Arrays.asList(   // sample: skip\n" +
            "                org.swelement.chart.TreemapNode.group(\"华东\", java.util.Arrays.asList(   // sample: skip\n" +
            "                        org.swelement.chart.TreemapNode.leaf(\"上海\", 60),   // sample: skip\n" +
            "                        org.swelement.chart.TreemapNode.leaf(\"苏州\", 25))),   // sample: skip\n" +
            "                org.swelement.chart.TreemapNode.leaf(\"华南\", 30)));   // sample: skip\n" +
            "AstTreemap treemap = new AstTreemap(tree);\n" +
            "treemap.drillDown(0);                    // 按路径下钻到子树\n" +
            "treemap.drillUp();                       // 返回上一级\n" +
            "treemap.setPreferredSize(new Dimension(620, 360));";

    public static final String CODE_SAMPLE_SPARKLINE =
            "AstSparkline spark = new AstSparkline(5, 8, 6, 11, 9, 14, 12, 17);   // varargs 数值\n" +
            "spark.setType(AstSparkline.SparklineType.LINE);   // LINE 折线 / BAR 柱\n" +
            "spark.setColor(new Color(0x409EFF));     // 描线颜色\n" +
            "spark.setValues(new double[]{3, 5, 4, 8, 7, 10, 12, 11});   // 整体替换数据\n" +
            "double[] vals = spark.getValues();       // 读取数据（防御性副本）\n" +
            "spark.getType();                         // 读取当前形态\n" +
            "spark.setPreferredSize(new Dimension(160, 32));\n" +
            "spark.setOpaque(false);                  // 透明底（嵌入表格 / 指标卡）";
    public static final String CODE_SAMPLE_STATISTIC =
            "AstStatistic users = new AstStatistic(\"活跃用户\", 12864);\n" +            "users.setDelta(12.5);                      // 增长率（正负自动着色）\n" +            "users.setValue(15320);                     // 更新数值\n" +            "users.setLabel(\"日活\");                   // 更新标签\n" +            "users.setFormat(java.text.NumberFormat.getNumberInstance()); // 数值格式   // sample: skip";
    public static JFrame frame;
    /**
     * 垂直排布容器（透明、主题由宿主决定）。
     * <p>统一靠左（用户需求）：BoxLayout 的子块横向位置由 {@code alignmentX} 决定，
     * JPanel 默认 0.5（居中）——直加进本容器且未显式设左对齐的图表/面板块此前会居中，
     * 与 row() 行（LEFT）在同一页面混排。{@code addImpl} 入口统一强制
     * {@code LEFT_ALIGNMENT}，覆盖全部演示单元的所有直加子块。</p>
     * <p>子块竖向间隔（用户反馈 2026-09-27「不同功能演示挤在一起，看起来很凌乱」）：
     * {@code addImpl} 入口在已有子块时自动插入 MD(16) 竖向刚体间隔——首个子块前与
     * 末尾不加。选型说明：入口单点插入一次覆盖全部演示页与页面骨架，调用侧零改动；
     * 逐页调用侧插入需改百余处、漏改风险高。</p>
     */
    // ==================== 通用小部件（页面排版辅助） ====================

    public static JPanel vstack() {
        JPanel p = new JPanel() {
            @Override protected void addImpl(Component comp, Object constraints, int index) {
                if (comp instanceof JComponent) ((JComponent) comp).setAlignmentX(Component.LEFT_ALIGNMENT);
                if (getComponentCount() > 0) {   // 非首个子块：前置 MD 间隔（末尾自然不加）
                    super.addImpl(Box.createVerticalStrut(Space.MD.resolve(
                            ThemeManager.getCurrent())), null, getComponentCount());
                }
                super.addImpl(comp, constraints, index);
            }
        };
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(12, 16, 16, 16));
        return p;
    }
    /** 一行（可选说明前缀）：FlowLayout 左对齐；间距走 Space token（SM 水平/XS 垂直，
     *  2026-10-04 排版审查：原 (10,6) 魔法数与页面级 24 处 (8,4) 主流口径不一致）。 */
    public static JPanel row(Object caption, JComponent... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT,
                Space.SM.resolve(ThemeManager.getCurrent()), Space.XS.resolve(ThemeManager.getCurrent())));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (caption instanceof String) p.add(lbl((String) caption));
        for (JComponent c : cs) p.add(c);
        return p;
    }
    /** 小节标题。 */
    public static JLabel caption(String text) {
        JLabel l = new JLabel(text);
        l.setFont(ThemeManager.getCurrent().getFontBase().deriveFont(Font.BOLD));
        l.setForeground(ThemeManager.getCurrent().getTextPrimary());
        l.setBorder(new EmptyBorder(Space.SM.resolve(ThemeManager.getCurrent()), 0, 2, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }
    /** 主题正文色小标签（构建时取当前主题色；主题切换会整页重建）。 */
    public static JLabel lbl(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(ThemeManager.getCurrent().getTextRegular());
        l.setFont(ThemeManager.getCurrent().getFontSmall());
        return l;
    }
    /**
     * 折行段落标签（长提示文案专用）——自绘多行：CJK 任意字符断行、ASCII 词边界优先
     * （行内空格回退），preferred 宽恒 WRAP_W、高按行数。2026-10-04 排版审查：此前长
     * hint 用单行 lbl()，JLabel 首选宽 = 整段文本单行宽（最长 151 字 ≈1800px），把 6 个
     * 页面撑出横向滚动条；HTML body 定宽方案在 macOS JDK8 不参与 preferred 计算弃用。
     */
    public static JComponent lblWrap(String text) {
        WrapLabel l = new WrapLabel(text);
        l.setForeground(ThemeManager.getCurrent().getTextRegular());
        l.setFont(ThemeManager.getCurrent().getFontSmall());
        return l;
    }
    /** 折行宽度：页内容 948 − vstack 边框 32 − 竖滚动条 15 − 余量 = 848；section 内
     *  （948−32−50=866 可用）同样满足。中文标点行首禁则未实现（demo 提示文案可接受）。 */
    public static final int WRAP_W = 848;
    /** 自绘折行文本组件（lblWrap 的实现；字体/前景色由调用方设置）。 */
    public static final class WrapLabel extends JComponent {
        private final String text;
        private java.util.List<String> lines = java.util.Collections.emptyList();

        WrapLabel(String text) {
            this.text = text;
            setOpaque(false);
            setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        /** 贪心断行：不超宽则续；超宽时行内有空格则回退到最近空格（词优先），否则硬断。 */
        private void reflow() {
            FontMetrics fm = getFontMetrics(getFont());
            java.util.List<String> ls = new java.util.ArrayList<String>();
            StringBuilder cur = new StringBuilder();
            int lastSpace = -1;
            for (int i = 0; i < text.length(); i++) {
                char ch = text.charAt(i);
                if (ch == '\n') {                       // 显式换行尊重
                    ls.add(cur.toString());
                    cur.setLength(0);
                    lastSpace = -1;
                    continue;
                }
                if (fm.stringWidth(cur.toString() + ch) <= WRAP_W) {
                    if (ch == ' ') lastSpace = cur.length();
                    cur.append(ch);
                } else if (lastSpace > 0) {              // 词边界回退断行
                    ls.add(cur.substring(0, lastSpace));
                    cur.delete(0, lastSpace + 1);
                    cur.append(ch);
                    lastSpace = -1;
                } else {                                 // CJK/无空格：硬断
                    ls.add(cur.toString());
                    cur.setLength(0);
                    cur.append(ch);
                }
            }
            ls.add(cur.toString());
            lines = ls;
        }

        @Override public Dimension getPreferredSize() {
            reflow();
            FontMetrics fm = getFontMetrics(getFont());
            return new Dimension(WRAP_W, Math.max(1, lines.size()) * fm.getHeight() + 2);
        }

        @Override public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            reflow();
            Graphics2D g2 = (Graphics2D) g;
            g2.setFont(getFont());
            g2.setColor(getForeground());
            FontMetrics fm = g2.getFontMetrics();
            int y = fm.getAscent();
            for (String line : lines) {
                g2.drawString(line, 0, y);
                y += fm.getHeight();
            }
        }
    }
    /**
     * 功能演示区块面板（用户反馈 2026-09-27「不同功能演示挤在一起，看起来很凌乱」）：
     * 带标题的不透明子面板——fillLight 底 + borderLight 边框区分块面，内容内距取
     * Group 档 LG(24)，块内行间 SM(8)。作为 vstack 的子块，块间竖向间隔由 vstack
     * 统一插入 MD(16)。标题与三级正文色对 fillLight 的 ≥4.5:1 对比度由主题
     * 全状态对比度矩阵保证（ElementLightTheme / ElementDarkTheme selfCheck），
     * 区块内文字对比度不回退。
     *
     * <p>适用口径：各演示页的 caption 功能块（≥2 个功能块的页面整页面板化）；
     * ShowcaseSections 三工厂（尺寸档位 / 明暗对照 / 交互提示区）自带 AstSection
     * 标题结构，保持原样不双层面板。</p>
     */
    public static JComponent section(String title, Component... rows) {
        Theme t = ThemeManager.getCurrent();
        int pad = Space.LG.resolve(t);
        int gap = Space.SM.resolve(t);
        // 最大高动态跟随首选：内容运行时增高（如折叠面板全展开）不截断，
        // 外层 viewport/BoxLayout 拉伸时不纵向撑高。
        JPanel card = new JPanel() {
            @Override public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setOpaque(true);
        card.setBackground(t.getFillLight());
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(t.getBorderLight()),
                new EmptyBorder(pad, pad, pad, pad)));
        JLabel head = new JLabel(title);
        head.setFont(t.getFontBase().deriveFont(Font.BOLD));
        head.setForeground(t.getTextPrimary());
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.setBorder(new EmptyBorder(0, 0, gap, 0));
        card.add(head);
        for (int i = 0; i < rows.length; i++) {
            if (rows[i] instanceof JComponent) ((JComponent) rows[i]).setAlignmentX(Component.LEFT_ALIGNMENT);
            if (i > 0) card.add(Box.createVerticalStrut(gap));
            card.add(rows[i]);
        }
        return card;
    }
    /** 固定尺寸（preferred = max 同值：排版审查补 max 钳制——防拉伸容器中纵向/横向变形；
     *  所在 FlowLayout/GridLayout 场景不受影响）。 */
    public static JComponent fixed(JComponent c, int w, int h) {
        c.setPreferredSize(new Dimension(w, h));
        c.setMaximumSize(new Dimension(w, h));
        return c;
    }
    // ==================== AstIcon 方块网格 ====================
    /** 图标方块边长（px，72-80 视觉规格取 76）。 */
    public static final int ICON_TILE = 76;

    /** 方块内图标绘制边长（px，28-32 规格取 30，GridBagLayout 居中放置）。 */
    public static final int ICON_SIZE = 30;

    /** 每行图标格数：固定 10 枚，满 10 换行（竖向滚动浏览，消灭横向滚动条）。 */
    public static final int ICON_GRID_COLS = 10;

    /** 图标格名义宽度（px）：76 方块 + 两侧留白，中文名可完整显示。 */
    public static final int ICON_GRID_CELL_W = 96;

    /** 网格区块可视行数：JScrollPane 内一屏展示 3 行，余下纵向滚动。 */
    public static final int ICON_GRID_VISIBLE_ROWS = 3;
    /**
     * 图标显示名 i18n 键（demo 演示批键化：Type 枚举名小写 + 下划线转连字符，
     * 如 CHECK → demo.icon.check；112 枚举派生键 + 3 个直用键（demo.icon.all /
     * semantic / spin-hint——图标页分区标题与提示，非枚举成员）= 115 键，基础包与英文包
     * 两处同步；缺键时取回键名本身，自检输出里出现缺键告警由 tools/run-checks.py 判失败。注意：派生键 grep 不可见，
     * 删除任意 demo.icon.* 键前须核本方法调用链）。
     */
    public static String iconKey(AstIcon.Type t) {
        return "demo.icon." + t.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
    }
    /** 图标显示名（Type → 当前语言名）。 */
    public static String iconName(AstIcon.Type t) { return AstMessages.get(iconKey(t)); }
    /**
     * 图标方块格：76px 浅底描边方块（fillLight 底 + borderLighter 描边 token）内以
     * GridBagLayout（weight 双 1）四向等距居中放置 30px 图标，下方中文名
     * （fontSmall 14px + textRegular，页面底色上对比度达标）；
     * 格内方块与中文名间距取 {@code spaceSm} token。
     */
    public static final class IconGridCell extends JPanel {
        public final AstIcon.Type type;

        IconGridCell(AstIcon.Type type) {
            super(new GridBagLayout());
            this.type = type;
            setOpaque(false);
            Theme t = ThemeManager.getCurrent();

            // 方块：固定 76×76，自身只绘制浅底 + 描边；30px 图标作为子组件由 GridBag 居中
            // （修复：旧实现 AstIcon.paintIcon 以方块原点起绘，图标贴左上角无留白）
            JComponent tile = new JComponent() {
                @Override public Dimension getPreferredSize() { return new Dimension(ICON_TILE, ICON_TILE); }
                @Override public Dimension getMinimumSize() { return getPreferredSize(); }
                @Override public Dimension getMaximumSize() { return getPreferredSize(); }
                @Override protected void paintComponent(Graphics g) {
                    Theme th = ThemeManager.getCurrent();
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setColor(th.getFillLight());
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    g2.setColor(th.getBorderLighter());
                    g2.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
                    g2.dispose();
                }
            };
            tile.setOpaque(false);
            tile.setLayout(new GridBagLayout());    // JComponent 默认布局为 null，须显式 GridBag
            GridBagConstraints tileC = new GridBagConstraints();
            tileC.gridx = 0;
            tileC.gridy = 0;
            tileC.weightx = 1.0;                        // 水平 weight 1 → 水平居中
            tileC.weighty = 1.0;                        // 垂直 weight 1 → 垂直居中
            tile.add(new AstIcon(type, t.getTextRegular(), ICON_SIZE), tileC);

            JLabel name = new JLabel(iconName(type), SwingConstants.CENTER);
            // 中文名用 textRegular：textSecondary 对 fillBlank 仅 3.08:1（light）不达 AA 4.5:1，
            // 对比度是最高优先级 → 取双主题均已断言达标的正文 token
            name.setFont(t.getFontSmall());
            name.setForeground(t.getTextRegular());
            GridBagConstraints nameC = new GridBagConstraints();
            nameC.gridx = 0;
            nameC.gridy = 1;
            nameC.weightx = 1.0;
            nameC.insets = new Insets(t.getSpaceInline(), 0, 0, 0); // 格内行内间距（语义层 inline）：方块 ↔ 中文名一眼读为一组
            add(tile, tileC);
            add(name, nameC);
            // 名义格宽 96（76 方块 + 两侧留白）；格高 = 方块 + 格内行间距(inline) + 中文名行高
            setPreferredSize(new Dimension(ICON_GRID_CELL_W,
                    ICON_TILE + t.getSpaceInline() + name.getPreferredSize().height));
        }
    }
    /**
     * 构建全部 112 枚图标的方块网格面板：{@code GridLayout(0, 10, spaceInline, spaceInline)}
     * 固定每行 10 枚、满 10 换行（112 枚 = 12 行）；网格宽随容器均分格宽
     * （832-1032px 区间格宽在 76-96 间自适应），preferred 宽下限 = 方块可容宽，
     * 容器更窄时才降级出现横向滚动。demoIcon 与 selfcheck 共用。
     */
    public static JPanel createIconGrid() {
        AstIcon.Type[] types = AstIcon.Type.values();
        for (AstIcon.Type t : types) {   // 键化守卫：缺键时取回的是键名本身（非空），须与键名不同才是真键
            assert !iconName(t).isEmpty() && !iconName(t).equals(iconKey(t))
                    : "demo.icon.* 键缺失或为空: " + iconKey(t);
        }
        final int gap = ThemeManager.getCurrent().getSpaceInline();  // 格间距（语义层 inline：同一图标网格内条目之间的组内间距）
        // 方块可容下限：10 × 76 + 9 × 8 = 832，低于此宽方块被裁 → 降级横向滚动
        final int minGridW = ICON_GRID_COLS * ICON_TILE + (ICON_GRID_COLS - 1) * gap;
        JPanel grid = new JPanel(new GridLayout(0, ICON_GRID_COLS, gap, gap)) {
            @Override public Dimension getPreferredSize() {
                Dimension sup = super.getPreferredSize();
                // 已布局 → 网格宽随视口（下限 832，消灭横向滚动条）；未布局 → 名义最小宽
                return new Dimension(Math.max(minGridW, Math.max(getWidth(), 0)), sup.height);
            }
            @Override public Dimension getMinimumSize() {
                return new Dimension(minGridW, super.getMinimumSize().height);
            }
        };
        grid.setOpaque(false);
        for (AstIcon.Type t : types) grid.add(new IconGridCell(t));
        return grid;
    }
    /**
     * 构建图标网格展示区块：网格（每行 10 枚）经 GridBag wrapper 水平铺满视口、
     * 垂直居中，外包 JScrollPane —— 一屏可视 {@link #ICON_GRID_VISIBLE_ROWS} 行，
     * 余下纵向滚动；容器窄于方块可容下限时才降级出现横向滚动。
     * demoIcon 与 selfcheck 共用。
     */
    public static JComponent buildIconGrid() {
        Theme t = ThemeManager.getCurrent();
        JPanel grid = createIconGrid();
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = 0;
        gc.weightx = 1.0;
        gc.weighty = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;     // 网格宽 = 视口宽（格宽随容器均分）
        gc.anchor = GridBagConstraints.CENTER;
        wrapper.add(grid, gc);

        JScrollPane scroll = new JScrollPane(wrapper);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(t.getFillBlank());
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        // 一屏可视 3 行（方块 + 中文名 + 格间距），余下纵向滚动
        int cellH = grid.getComponentCount() > 0
                ? grid.getComponent(0).getPreferredSize().height : ICON_TILE;
        int rows = Math.min(ICON_GRID_VISIBLE_ROWS, grid.getComponentCount());
        scroll.setPreferredSize(new Dimension(grid.getPreferredSize().width,
                rows * cellH + (rows - 1) * t.getSpaceInline()));
        return scroll;
    }
    /** 设备监控墙「实时更新」演示的存活定时器：页面重建（主题切换等）重新进 demo 页时
     *  先停旧实例防累积（lineRealtimeTimer 同款周期任务自熄规范）。 */
    public static javax.swing.Timer deviceMonitorTimer;
    /** 停掉设备监控墙「实时更新」定时器（开关关闭 / 页面重建时调用；null 安全）。 */
    public static void stopDeviceMonitorTimer() {
        if (deviceMonitorTimer != null) {
            deviceMonitorTimer.stop();
            deviceMonitorTimer = null;
        }
    }
    /** 批次追溯「节点选择回显」演示的轮询定时器：页面重建（主题切换等）重新进 demo 页
     *  时先停旧实例防累积（deviceMonitorTimer 同款周期任务自熄规范）。 */
    public static javax.swing.Timer traceEchoTimer;
    /** 停掉批次追溯回显轮询定时器（null 安全）。 */
    public static void stopTraceEchoTimer() {
        if (traceEchoTimer != null) {
            traceEchoTimer.stop();
            traceEchoTimer = null;
        }
    }
    /** 全局命令面板实例（demo 页注册示例命令 + 挂 Showcase 窗承载 Ctrl+K）。 */
    public static AstCommandPalette sharedPalette;
    /** 静态弹出型组件的触发按钮。 */
    public static AstButton trigger(String text, final Runnable action) {
        AstButton b = new AstButton(text, AstButton.Type.PRIMARY, false);
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { action.run(); }
        });
        return b;
    }
    /** 折线图「实时」演示的存活定时器：主题切换整页重建会重新进 demo 页，先停旧实例防累积。 */
    public static javax.swing.Timer lineRealtimeTimer;
    /** 停掉折线图「实时」演示定时器（开关关闭 / 页面重建时调用；null 安全）。 */
    public static void stopLineRealtimeTimer() {
        if (lineRealtimeTimer != null) {
            lineRealtimeTimer.stop();
            lineRealtimeTimer = null;
        }
    }
    /** 实时监控实景页（W7 批次 B T3）的存活定时器：500ms 推 sparkline.appendValue /
     *  controlChart.appendSample。进页停旧 + 离页全局熄火（ComponentShowcase.navigate /
     *  buildSection 两路），Timer → ActionListener → 组件全链强持有（javax.swing.Timer
     *  本就强持监听器）——停表即整链可回收。 */
    public static javax.swing.Timer liveMonitorTimer;
    /** 停掉实时监控实景定时器（暂停开关 / 页面重建 / 离页时调用；null 安全）。 */
    public static void stopLiveMonitorTimer() {
        if (liveMonitorTimer != null) {
            liveMonitorTimer.stop();
            liveMonitorTimer = null;
        }
    }
    /** 走马灯「自动轮播」演示的存活实例（审查 R1）：autoplay 开启时组件内部循环 Timer 由
     *  共享 TimerQueue 强引用，整页重建若不停表则旧实例累积且不可 GC（lineRealtimeTimer 同款）。 */
    public static AstCarousel autoplayCarousel;
    /** 停掉走马灯自动轮播（页面重建时调用；null 安全，setAutoplay(false) 幂等）。 */
    public static void stopCarouselAutoplay() {
        if (autoplayCarousel != null) {
            autoplayCarousel.setAutoplay(false);
            autoplayCarousel = null;
        }
    }
    /** 打字机演示「流式上屏」的存活定时器（AI 组件族 B5）：页面重建（主题切换等）重新进
     *  demo 页时先停旧实例防累积（lineRealtimeTimer 同款周期任务自熄规范）。 */
    public static javax.swing.Timer typewriterDemoTimer;
    /** 停掉打字机流式演示定时器（null 安全）。 */
    public static void stopTypewriterDemoTimer() {
        if (typewriterDemoTimer != null) {
            typewriterDemoTimer.stop();
            typewriterDemoTimer = null;
        }
    }
    /** 聊天列表「模拟流式回复」的存活定时器（AI 组件族 B5）：分片 appendStreaming 与
     *  endStreaming 均由本 Timer 的 EDT 回调驱动（同一线程口径，防尾片丢失）。 */
    public static javax.swing.Timer chatStreamTimer;
    /** 停掉聊天流式回复定时器（null 安全；停表不补 endStreaming——离页后组件已弃用）。 */
    public static void stopChatStreamTimer() {
        if (chatStreamTimer != null) {
            chatStreamTimer.stop();
            chatStreamTimer = null;
        }
    }
    /** ModelStatus「模拟推理」的存活 Worker（AI 组件族 B5）：离页/页面重建 cancel(true)
     *  中断睡眠期 doInBackground（定时器族之外的 SwingWorker 版自熄）。 */
    public static javax.swing.SwingWorker<?, ?> modelStatusWorker;
    /** 停掉 ModelStatus 模拟推理 Worker（null 安全；cancel 幂等）。 */
    public static void stopModelStatusWorker() {
        if (modelStatusWorker != null) {
            modelStatusWorker.cancel(true);
            modelStatusWorker = null;
        }
    }
}
