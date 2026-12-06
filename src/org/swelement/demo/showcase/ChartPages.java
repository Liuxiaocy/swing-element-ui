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
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.swelement.demo.ShowcaseRegistry;
import org.swelement.demo.ShowcaseSections;

import static org.swelement.demo.showcase.ShowcaseKit.*;

/**
 * Showcase「demo.category.chart」分类页（agent-ready P2 Task 3 自 ComponentShowcase 拆出）。
 * register() = 原 buildRegistry 内本分类 reg() 调用块原样搬移（注册顺序不变）；
 * 示例工厂方法逐行搬移，面板构造逻辑零改动。
 */
public final class ChartPages {
    private ChartPages() { }

    /** 注册本分类全部示例条目（顺序 = 原 buildRegistry 内注册顺序）。 */
    public static void register() {
        // ---------- 图表（数据可视化 V4-V7）：每图一页；页构建代码恢复自退役 AstChartDemo
        // （git d582830）适配 showcase 的 reg()/Supplier 模式；V6 对数色标开关与 V7 导出 PNG 按钮随页回归 ----
        reg(CAT_CHART, "AstBarChart", AstMessages.get("demo.component.bar"), AstMessages.get("demo.keywords.bar"),
                new Supplier<JComponent>() { public JComponent get() { return demoBarChart(); } }, CODE_SAMPLE_BAR);
        reg(CAT_CHART, "AstLineChart", AstMessages.get("demo.component.line"), AstMessages.get("demo.keywords.line"),
                new Supplier<JComponent>() { public JComponent get() { return demoLineChart(); } }, CODE_SAMPLE_LINE);
        reg(CAT_CHART, "AstPieChart", AstMessages.get("demo.component.pie"), AstMessages.get("demo.keywords.pie"),
                new Supplier<JComponent>() { public JComponent get() { return demoPieChart(); } }, CODE_SAMPLE_PIE);
        reg(CAT_CHART, "AstScatterChart", AstMessages.get("demo.component.scatter"), AstMessages.get("demo.keywords.scatter"),
                new Supplier<JComponent>() { public JComponent get() { return demoScatterChart(); } }, CODE_SAMPLE_SCATTER);
        reg(CAT_CHART, "AstRadarChart", AstMessages.get("demo.component.radar"), AstMessages.get("demo.keywords.radar"),
                new Supplier<JComponent>() { public JComponent get() { return demoRadarChart(); } }, CODE_SAMPLE_RADAR);
        reg(CAT_CHART, "AstBoxPlotChart", AstMessages.get("demo.component.box-plot"), AstMessages.get("demo.keywords.box-plot"),
                new Supplier<JComponent>() { public JComponent get() { return demoBoxPlotChart(); } }, CODE_SAMPLE_BOX);
        reg(CAT_CHART, "AstCandlestickChart", AstMessages.get("demo.component.candlestick"), AstMessages.get("demo.keywords.candlestick"),
                new Supplier<JComponent>() { public JComponent get() { return demoCandlestickChart(); } }, CODE_SAMPLE_CANDLE);
        reg(CAT_CHART, "AstWaterfallChart", AstMessages.get("demo.component.waterfall"), AstMessages.get("demo.keywords.waterfall"),
                new Supplier<JComponent>() { public JComponent get() { return demoWaterfallChart(); } }, CODE_SAMPLE_WATERFALL);
        reg(CAT_CHART, "AstFunnel", AstMessages.get("demo.component.funnel"), AstMessages.get("demo.keywords.funnel"),
                new Supplier<JComponent>() { public JComponent get() { return demoFunnel(); } }, CODE_SAMPLE_FUNNEL);
        // 批三十三：子弹图（第 20 图——KPI 目标 vs 实际 vs 区间带）
        reg(CAT_CHART, "AstBulletChart", AstMessages.get("demo.component.bullet-chart"), AstMessages.get("demo.keywords.bullet-chart"),
                new Supplier<JComponent>() { public JComponent get() { return demoBulletChart(); } });
        reg(CAT_CHART, "AstGauge", AstMessages.get("demo.component.gauge"), AstMessages.get("demo.keywords.gauge"),
                new Supplier<JComponent>() { public JComponent get() { return demoGauge(); } }, CODE_SAMPLE_GAUGE);
        reg(CAT_CHART, "AstHeatmap", AstMessages.get("demo.component.heatmap"), AstMessages.get("demo.keywords.heatmap"),
                new Supplier<JComponent>() { public JComponent get() { return demoHeatmap(); } }, CODE_SAMPLE_HEATMAP);
        reg(CAT_CHART, "AstCalendarHeatmap", AstMessages.get("demo.component.calendar-heatmap"), AstMessages.get("demo.keywords.calendar-heatmap"),
                new Supplier<JComponent>() { public JComponent get() { return demoCalendarHeatmap(); } }, CODE_SAMPLE_CALENDAR);
        reg(CAT_CHART, "AstSankey", AstMessages.get("demo.component.sankey"), AstMessages.get("demo.keywords.sankey"),
                new Supplier<JComponent>() { public JComponent get() { return demoSankey(); } }, CODE_SAMPLE_SANKEY);
        reg(CAT_CHART, "AstTreemap", AstMessages.get("demo.component.treemap"), AstMessages.get("demo.keywords.treemap"),
                new Supplier<JComponent>() { public JComponent get() { return demoTreemap(); } }, CODE_SAMPLE_TREEMAP);
        reg(CAT_CHART, "AstSparkline", AstMessages.get("demo.component.sparkline"), AstMessages.get("demo.keywords.sparkline"),
                new Supplier<JComponent>() { public JComponent get() { return demoSparkline(); } }, CODE_SAMPLE_SPARKLINE);
        // MES 图表扩展批：SPC 控制图 / 帕累托 / 晶圆图 / 甘特（每图一页，同 chartCompare + 导出惯例）
        reg(CAT_CHART, "AstControlChart", AstMessages.get("demo.component.control"), AstMessages.get("demo.keywords.control"),
                new Supplier<JComponent>() { public JComponent get() { return demoControlChart(); } });
        reg(CAT_CHART, "AstParetoChart", AstMessages.get("demo.component.pareto"), AstMessages.get("demo.keywords.pareto"),
                new Supplier<JComponent>() { public JComponent get() { return demoParetoChart(); } });
        reg(CAT_CHART, "AstWaferMap", AstMessages.get("demo.component.wafer"), AstMessages.get("demo.keywords.wafer"),
                new Supplier<JComponent>() { public JComponent get() { return demoWaferMap(); } });
        reg(CAT_CHART, "AstGantt", AstMessages.get("demo.component.gantt"), AstMessages.get("demo.keywords.gantt"),
                new Supplier<JComponent>() { public JComponent get() { return demoGantt(); } });
        // W6 批次 B（T5）：图表点击回调集中演示页——基类 addChartClickListener 一处注册，
        // 10 系列子类（Bar/Line/Pie/Scatter/Radar/BoxPlot/Candlestick/Waterfall/Pareto/Control）零改动受益
        reg(CAT_CHART, "ChartClick", AstMessages.get("demo.component.chart-click"), AstMessages.get("demo.keywords.chart-click"),
                new Supplier<JComponent>() { public JComponent get() { return demoChartClick(); } });
        // W7 批次 B（T3）：实时监控实景集中演示页——javax.swing.Timer 500ms 推
        // Sparkline appendValue（随机游走）+ ControlChart appendSample（在线采样）
        reg(CAT_CHART, "LiveMonitor", AstMessages.get("demo.component.live-monitor"), AstMessages.get("demo.keywords.live-monitor"),
                new Supplier<JComponent>() { public JComponent get() { return demoLiveMonitor(); } });
    }

    /** 12 个月标签（复用 calendar.month.short：zh「1月」/ en「1M」）。 */
    private static List<String> monthLabels() {
        List<String> ms = new ArrayList<String>();
        for (int i = 1; i <= 12; i++) ms.add(AstMessages.getFmt("calendar.month.short", String.valueOf(i)));
        return ms;
    }
    /** K 线 12 日标签（demo.chart.day：zh「1日」/ en「Day 1」）。 */
    private static List<String> dayLabels() {
        List<String> ds = new ArrayList<String>();
        for (int i = 1; i <= 12; i++) ds.add(AstMessages.getFmt("demo.chart.day", i));
        return ds;
    }
    // ==================== 图表示例（CAT_CHART，暗色图表批 T3） ====================
    //
    // 15 个图表页自退役 AstChartDemo（git d582830）恢复改写：每图一页（用户裁定形态），
    // 样本数据逐字保留原 demo；V6/V7 能力随页回归——热力 / 日历热力页内置「对数色标」
    // AstSwitch 热切换（setColorScale），每个图表页内置「导出 PNG」按钮（ChartExportUtil）。
    // 图表组件本体零改动：色标 / 导出均为 demo 层调用既有公开 API。

    /** 图表主展示位尺寸（showcase 页面内容宽约 948，取 620×360 留边）。 */
    private static final int CHART_W = 620;
    private static final int CHART_H = 360;
    /**
     * 「导出 PNG」按钮（V7 能力回归，照抄退役 AstChartDemo 的导出实现，仅导出对象从整页
     * 收敛为当前图表）：JFileChooser 选目标文件（默认名 = 组件类名 + ".png"，用户取消静默返回），
     * {@link ChartExportUtil#writePNG} 以 scale = 2 高分辨率导出（背景 null = 当前主题 fillBlank）；
     * 成功 / 失败经 JOptionPane 回显。文件对话框只在点击时弹出——selfCheck 仅构建与离屏绘制，
     * 无头路径零弹窗。
     */
    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

    private static AstButton exportPngButton(final String name, final JComponent chart) {
        AstButton b = new AstButton(AstMessages.get("demo.chart.export"));
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                JFileChooser chooser = new JFileChooser();
                chooser.setSelectedFile(new File(name + ".png"));
                if (chooser.showSaveDialog(chart) != JFileChooser.APPROVE_OPTION) return;   // 用户取消：静默
                try {
                    File out = ChartExportUtil.writePNG(chart, chooser.getSelectedFile(), 2, null);
                    JOptionPane.showMessageDialog(chart, AstMessages.getFmt("demo.chart.exported", out.getAbsolutePath()),
                            AstMessages.get("demo.chart.export-title"), JOptionPane.INFORMATION_MESSAGE);
                } catch (IOException ex) {
                    JOptionPane.showMessageDialog(chart, AstMessages.getFmt("demo.common.export-failed", String.valueOf(ex.getMessage())),
                            AstMessages.get("demo.chart.export-error-title"), JOptionPane.ERROR_MESSAGE);
                }
            }
        });
        return b;
    }
    /**
     * 图表页明暗主题对照分区：图表已全面 token 化，{@link ShowcaseSections#themeCompare} 直接适用。
     * unit = 同款图重建并缩至快照钳制（460×300）内的对照尺寸。
     */
    private static JComponent chartCompare(String cacheKey, final Supplier<JComponent> chartFactory,
                                           final int w, final int h) {
        return ShowcaseSections.themeCompare(cacheKey, new Supplier<JComponent>() {
            public JComponent get() {
                JComponent c = chartFactory.get();
                c.setPreferredSize(new Dimension(w, h));
                return c;
            }
        });
    }
    // ---- 19 个图表页（Entry 工厂；15 个暗色图表批样本数据与开关接线逐字恢复自退役
    //      AstChartDemo，4 个 MES 扩展批新写——SPC/帕累托/晶圆/甘特） ----
    private static JComponent demoBarChart() {
        final AstBarChart bar = newBarChart();
        bar.setTitle(AstMessages.get("demo.chart.bar.title"));
        bar.setAxisNames(AstMessages.get("demo.chart.bar.axis-x"), AstMessages.get("demo.chart.bar.axis-y"));   // 轴名称（AstChart 基类）
        // 选中/取消都触发 ItemEvent：统一读 isSelected() 应用，保证开/关双向生效（退役 demo 惯例）
        final AstSwitch stacked = new AstSwitch();
        stacked.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { bar.setStacked(stacked.isSelected()); }
        });
        // 「副轴」开关（通用双 Y 轴 V2）：开 = 「达成率」系列 setSeriesAxis(s, 1) 登记右副轴
        // + setSecondaryAxisName——金额（元）与百分比量纲分离，不互相压扁量程；
        // 默认关：系列隐藏 + 主轴登记，既有单轴观感零回归
        final Series rateSeries = new Series(AstMessages.get("demo.chart.bar.rate"), 96.2d, 104.8d, 88.5d);
        rateSeries.setVisible(false);
        final AstSwitch dualAxis = new AstSwitch();
        dualAxis.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                ChartData d = bar.getChartData();
                if (dualAxis.isSelected()) {
                    if (!d.getSeries().contains(rateSeries)) d.addSeries(rateSeries);
                    bar.setSeriesAxis(rateSeries, 1);
                    bar.setSecondaryAxisName(AstMessages.get("demo.chart.bar.rate"));
                } else {
                    bar.setSeriesAxis(rateSeries, 0);
                    bar.setSecondaryAxisName(null);
                    d.removeSeries(rateSeries);
                }
            }
        });
        // 「横排」开关（批次④）：setHorizontal(true) 转横向条形图——类目轴换到纵轴，
        // 类别名长 / 类目多时更易读；关 = 回竖向柱状
        final AstSwitch horizontal = new AstSwitch();
        horizontal.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { bar.setHorizontal(horizontal.isSelected()); }
        });
        // 「自定义配色」开关（批次④）：setPalette(Color...) 组件级色板覆写（V6 唯一入口，
        // 槽位 = 系列绝对序，超槽循环取模；主题切换后覆写仍生效），关 = clearPalette() 回主题默认表
        final AstSwitch palette = new AstSwitch();
        palette.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (palette.isSelected()) {
                    bar.setPalette(new Color(0x00A6A6), new Color(0xE6A23C));   // 青 / 琥珀 MES 双系列
                } else {
                    bar.clearPalette();
                }
            }
        });
        // 「参考线」开关（批次④；审查 R2 改可增删单开关）：addReferenceLine 四参重载——
        // 目标线（实线）/ 阈值线（dashed 虚线），标签随值画在轴侧；移除走
        // clearReferenceLines()（清除全部——成对添加成对清除）
        final AstButton refLines = new AstButton(AstMessages.get("demo.chart.add-refline"));
        refLines.addActionListener(new java.awt.event.ActionListener() {
            boolean added = false;
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!added) {
                    bar.addReferenceLine(20d, AstMessages.get("demo.chart.refline-target"), new Color(0x67C23A), false);
                    bar.addReferenceLine(28d, AstMessages.get("demo.chart.refline-threshold"), new Color(0xF56C6C), true);
                    added = true;
                    refLines.setText(AstMessages.get("demo.chart.clear-refline"));
                } else {
                    bar.clearReferenceLines();
                    added = false;
                    refLines.setText(AstMessages.get("demo.chart.add-refline"));
                }
            }
        });
        // 「钉死值域」（W16-T1 轴范围族）：setYRange(0, 50) 钉死值轴域精确 [0,50]——取代
        // 含 0 基线派生全程（域=钉死值本身不复对 nice，值 50 柱顶贴绘图区顶）；setAutoRange()
        // 清除恢复派生（本族唯一有解除口的组件）
        final JLabel barRangeEcho = lbl(AstMessages.getFmt("demo.chart.bar.w16-echo", "auto"));
        final AstButton barPinBtn = new AstButton(AstMessages.get("demo.chart.bar.w16-range"), AstButton.Type.PRIMARY, false);
        final AstButton barAutoBtn = new AstButton(AstMessages.get("demo.chart.bar.w16-auto"));
        barPinBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                bar.setYRange(0d, 50d);
                barRangeEcho.setText(AstMessages.getFmt("demo.chart.bar.w16-echo", "0..50"));
            }
        });
        barAutoBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                bar.setAutoRange();
                barRangeEcho.setText(AstMessages.getFmt("demo.chart.bar.w16-echo", "auto"));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.bar.section")));
        p.add(row(null, fixed(bar, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstBarChart", bar),
                lbl(AstMessages.get("demo.chart.stacked")), stacked, lbl(AstMessages.get("demo.chart.secondary-axis")), dualAxis, lbl(AstMessages.get("demo.chart.bar.secondary-hint"))));
        p.add(row(AstMessages.get("demo.common.props"), lbl(AstMessages.get("demo.chart.horizontal")), horizontal, lbl(AstMessages.get("demo.chart.custom-palette")), palette,
                refLines, lbl(AstMessages.get("demo.chart.refline-hint"))));
        p.add(row(AstMessages.get("demo.chart.w16"), barPinBtn, barAutoBtn, barRangeEcho));
        p.add(chartCompare("AstBarChart", new Supplier<JComponent>() {
            public JComponent get() { return newBarChart(); }
        }, 440, 260));
        return p;
    }
    private static JComponent demoLineChart() {
        stopLineRealtimeTimer();   // 页面重建（主题切换等）进入：上一实例的实时定时器必须停
        final AstLineChart line = newLineChart();
        line.setTitle(AstMessages.get("demo.chart.line.title"));
        line.setAxisNames(AstMessages.get("demo.chart.bar.axis-x"), AstMessages.get("demo.chart.line.axis-y"));   // 轴名称（AstChart 基类）
        final AstSwitch smooth = new AstSwitch();
        smooth.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { line.setSmooth(smooth.isSelected()); }
        });
        final AstSwitch area = new AstSwitch();
        area.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { line.setArea(area.isSelected()); }
        });
        // 「副轴」开关（通用双 Y 轴 V2）：开 = 「不良率」系列登记右副轴 + 副轴名称——
        // 销量（吨）与百分比量纲分离；默认关：系列隐藏，既有单轴观感零回归
        final Series rateSeries = new Series(AstMessages.get("demo.chart.line.defect-rate"),
                2.4d, 2.1d, 2.8d, 2.2d, 1.9d, 2.6d, 2.3d, 2.0d, 2.5d, 2.2d, 1.8d, 2.1d);
        rateSeries.setVisible(false);
        final AstSwitch dualAxis = new AstSwitch();
        dualAxis.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                ChartData d = line.getChartData();
                if (dualAxis.isSelected()) {
                    if (!d.getSeries().contains(rateSeries)) d.addSeries(rateSeries);
                    line.setSeriesAxis(rateSeries, 1);
                    line.setSecondaryAxisName(AstMessages.get("demo.chart.line.defect-rate"));
                } else {
                    line.setSeriesAxis(rateSeries, 0);
                    line.setSecondaryAxisName(null);
                    d.removeSeries(rateSeries);
                }
            }
        });
        // 「实时」开关（ChartData 滑动窗口）：开 = setWindowSize(40) 后 100ms 定时
        // append(时间戳, 值)，窗口满后最早采样滑出、曲线平滑左移；关 = 停定时器
        final AstSwitch realtime = new AstSwitch();
        realtime.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                stopLineRealtimeTimer();
                if (!realtime.isSelected()) return;
                final ChartData d = line.getChartData();
                d.setWindowSize(40);
                // append 的 values 长度必须等于系列数（含副轴开关追加的不良率）——逐系列生成
                lineRealtimeTimer = new javax.swing.Timer(100, new java.awt.event.ActionListener() {
                    private int seq;
                    public void actionPerformed(java.awt.event.ActionEvent ev) {
                        double[] vals = new double[d.getSeriesCount()];
                        for (int i = 0; i < vals.length; i++) {   // 各系列相位错开的模拟产线节拍
                            vals[i] = 70d + 40d * Math.abs(Math.sin((seq + i * 3) / 5.0));
                        }
                        seq++;
                        d.append(new java.text.SimpleDateFormat("HH:mm:ss")
                                .format(new java.util.Date()), vals);
                    }
                });
                lineRealtimeTimer.start();
            }
        });
        // 「钉死轴域」（W16-T1 轴范围族）：setXRange(4, 9) 钉死 X 窗口（类目指数 [4,9) 排他
        // ——仅 5-9 月带位，钉死域为 dataZoom 分数基准）；setYRange(0, 150) 钉死主轴值域精确。
        // 两口均无解除门面（钉死随实例生命周期持续——登记长尾候选），按钮点击后自禁用，
        // 恢复 auto 派生请新建实例（主题切换整页重建即新实例）
        final JLabel linePinEcho = lbl(AstMessages.getFmt("demo.chart.line.w16-echo", "auto", "auto"));
        final boolean[] xPinned = {false};
        final AstButton pinXBtn = new AstButton(AstMessages.get("demo.chart.line.w16-pin-x"), AstButton.Type.PRIMARY, false);
        final AstButton pinYBtn = new AstButton(AstMessages.get("demo.chart.line.w16-pin-y"), AstButton.Type.PRIMARY, false);
        pinXBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                line.setXRange(4d, 9d);
                xPinned[0] = true;
                pinXBtn.setEnabled(false);
                linePinEcho.setText(AstMessages.getFmt("demo.chart.line.w16-echo", "[4,9)", "auto"));
            }
        });
        pinYBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                line.setYRange(0d, 150d);
                pinYBtn.setEnabled(false);
                linePinEcho.setText(AstMessages.getFmt("demo.chart.line.w16-echo",
                        xPinned[0] ? "[4,9)" : "auto", "[0,150]"));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.line.section")));
        p.add(row(null, fixed(line, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstLineChart", line), lbl(AstMessages.get("demo.chart.smooth")), smooth,
                lbl(AstMessages.get("demo.chart.area")), area, lbl(AstMessages.get("demo.chart.secondary-axis")), dualAxis, lbl(AstMessages.get("demo.chart.realtime")), realtime,
                lbl(AstMessages.get("demo.chart.realtime-hint"))));
        p.add(row(AstMessages.get("demo.chart.w16"), pinXBtn, pinYBtn, linePinEcho, lbl(AstMessages.get("demo.chart.line.w16-hint"))));
        p.add(chartCompare("AstLineChart", new Supplier<JComponent>() {
            public JComponent get() { return newLineChart(); }
        }, 440, 260));
        return p;
    }
    private static JComponent demoPieChart() {
        final AstPieChart pie = newPieChart();
        pie.setTitle(AstMessages.get("demo.chart.pie.title"));
        pie.setLabelEnabled(true);          // V3：引导线标签
        pie.setLabelLineLength(14);
        final AstSwitch donut = new AstSwitch();
        donut.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { pie.setDonut(donut.isSelected()); }
        });
        // 图例竖排：标签过长或图例项多时逐项下行更易读（退役 demo 用户需求）
        final AstSwitch vLegend = new AstSwitch();
        vLegend.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { pie.setLegendVertical(vLegend.isSelected()); }
        });
        // 「切片显隐」（W16-T2 显隐门面）：setSliceVisible(0, visible) 与图例/标签点击同一
        // 状态源（itemVisible BitSet 单源——渲染/图例/标签三源恒一致）；isSliceVisible(0)
        // 读回。关闭唯一可见切片被「至少一个可见」守卫静默忽略（与图例点击同口径）
        final JLabel sliceEcho = lbl(AstMessages.getFmt("demo.chart.pie.w16-hide-echo",
                Boolean.valueOf(pie.isSliceVisible(0))));
        final AstSwitch hideSlice = new AstSwitch();
        hideSlice.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                pie.setSliceVisible(0, hideSlice.isSelected());
                sliceEcho.setText(AstMessages.getFmt("demo.chart.pie.w16-hide-echo",
                        Boolean.valueOf(pie.isSliceVisible(0))));
            }
        });
        // 「持久高亮」（W16-T2）：setHighlightedSlice(2) 为 hover 之外的持久态——视觉沿用
        // hover 外扩语言但为静态全量；并存规则=高亮优先于 hover（悬停其他切片时 C 仍外扩）；
        // -1 为规范清除值
        final JLabel hlEcho = lbl(AstMessages.getFmt("demo.chart.pie.w16-highlight-echo",
                AstMessages.get("demo.chart.cat-c")));
        final AstSwitch hlSlice = new AstSwitch();
        hlSlice.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                pie.setHighlightedSlice(hlSlice.isSelected() ? 2 : -1);
                hlEcho.setText(AstMessages.getFmt("demo.chart.pie.w16-highlight-echo",
                        hlSlice.isSelected() ? AstMessages.get("demo.chart.cat-c") : "-"));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.pie.section")));
        p.add(row(null, fixed(pie, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstPieChart", pie),
                lbl(AstMessages.get("demo.chart.donut")), donut, lbl(AstMessages.get("demo.chart.v-legend")), vLegend));
        p.add(row(AstMessages.get("demo.chart.w16"), lbl(AstMessages.get("demo.chart.pie.w16-hide")), hideSlice, sliceEcho,
                lbl(AstMessages.get("demo.chart.pie.w16-highlight")), hlSlice, hlEcho,
                lbl(AstMessages.get("demo.chart.pie.w16-hint"))));
        p.add(chartCompare("AstPieChart", new Supplier<JComponent>() {
            public JComponent get() { return newPieChart(); }
        }, 440, 260));
        return p;
    }
    private static JComponent demoScatterChart() {
        final AstScatterChart scatter = newScatterChart();
        scatter.setTitle(AstMessages.get("demo.chart.scatter.title"));
        scatter.setAxisNames(AstMessages.get("demo.chart.scatter.axis-x"), AstMessages.get("demo.chart.scatter.axis-y"));   // 轴名称（AstChart 基类）
        // 框选刷选开关（V5）：AstSwitch 接 setBrushEnabled，BrushListener 回调回显命中数
        final JLabel brushInfo = lbl(AstMessages.get("demo.chart.brush-off"));
        final AstSwitch brush = new AstSwitch();
        brush.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                scatter.setBrushEnabled(brush.isSelected());
                brushInfo.setText(brush.isSelected() ? AstMessages.get("demo.chart.brush-on") : AstMessages.get("demo.chart.brush-off"));
            }
        });
        scatter.addBrushListener(new AstChart.BrushListener() {
            public void brushSelected(List<Integer> indices, List<double[]> points) {
                brushInfo.setText(AstMessages.getFmt("demo.chart.brush-selected", indices.size()));
            }
            public void brushCleared() { brushInfo.setText(AstMessages.get("demo.chart.brush-cleared")); }
        });
        // 「副轴」开关（散点双 Y 轴 V2+）：散点走 XYSeries，登记用 AstScatterChart 自有的
        // setSeriesAxis(XYSeries, 1)（基类 Series 版不适用），副轴名称仍走基类——
        // 销量（件）与转化率（%）量纲分离；默认关：系列隐藏，既有观感零回归
        final XYSeries rateSeries = new XYSeries(AstMessages.get("demo.chart.conversion"),
                new double[]{10, 4.2}, new double[]{20, 5.1},
                new double[]{15, 4.6}, new double[]{30, 5.8}, new double[]{6, 3.2});
        rateSeries.setVisible(false);
        final AstSwitch dualAxis = new AstSwitch();
        dualAxis.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                XYChartData d = scatter.getXYData();
                if (dualAxis.isSelected()) {
                    if (!d.getXYSeries().contains(rateSeries)) d.addXYSeries(rateSeries);
                    scatter.setSeriesAxis(rateSeries, 1);
                    scatter.setSecondaryAxisName(AstMessages.get("demo.chart.conversion"));
                } else {
                    scatter.setSeriesAxis(rateSeries, 0);
                    scatter.setSecondaryAxisName(null);
                    d.removeXYSeries(rateSeries);
                }
            }
        });
        // 「钉死轴域」（W16-T1 轴范围族，同 Line 款）：setXRange(5, 40) 钉死 X 域精确
        // （数据坐标，取代可见点极值派生）、setYRange(0, 60) 钉死 Y 域——均无解除口
        // （钉死随实例生命周期持续），点击后自禁用；钉死域外新点不绘制/不命中（既有过滤）
        final JLabel scPinEcho = lbl(AstMessages.getFmt("demo.chart.scatter.w16-echo", "auto", "auto"));
        final boolean[] scX = {false};
        final AstButton scPinX = new AstButton(AstMessages.get("demo.chart.scatter.w16-pin-x"), AstButton.Type.PRIMARY, false);
        final AstButton scPinY = new AstButton(AstMessages.get("demo.chart.scatter.w16-pin-y"), AstButton.Type.PRIMARY, false);
        scPinX.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                scatter.setXRange(5d, 40d);
                scX[0] = true;
                scPinX.setEnabled(false);
                scPinEcho.setText(AstMessages.getFmt("demo.chart.scatter.w16-echo", "[5,40]", "auto"));
            }
        });
        scPinY.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                scatter.setYRange(0d, 60d);
                scPinY.setEnabled(false);
                scPinEcho.setText(AstMessages.getFmt("demo.chart.scatter.w16-echo",
                        scX[0] ? "[5,40]" : "auto", "[0,60]"));
            }
        });
        // 「追加点」（W16-T2 实时流门面）：appendPoint(0, x, y) 走 XYSeries 写入通道并触发
        // XYChartData 变更通知（tween 入场 + 重绘免手动 fireChanged）；固定种子确定 X 递增；
        // 初值 3 = 系列 A 既有三点（W16-T5 评审勘误：原 0 与实况不符）
        final JLabel appendEcho = lbl(AstMessages.getFmt("demo.chart.scatter.w16-append-echo", 3));
        final int[] appendSeq = {0};
        final AstButton appendBtn = new AstButton(AstMessages.get("demo.chart.scatter.w16-append"), AstButton.Type.PRIMARY, false);
        appendBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int n = appendSeq[0]++;
                scatter.appendPoint(0, 45d + 3d * n, 30d + 4d * (n % 4));
                appendEcho.setText(AstMessages.getFmt("demo.chart.scatter.w16-append-echo", 3 + appendSeq[0]));
            }
        });
        // 「系列显隐」（W16-T2 纯门面 + 行为变化）：setXYSeriesVisible(0, visible) 直写
        // XYSeries.setVisible 状态源（渲染/命中/图例全链过滤）——基类 setSeriesVisible 对
        // 散点原抛 no chart data，本门面使其可用化（随 W16 CHANGELOG 声明；API 无守卫/
        // 图例点击保留「至少一个可见」守卫）
        final AstSwitch serVisible = new AstSwitch();
        serVisible.setSelected(true);
        serVisible.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                scatter.setXYSeriesVisible(0, serVisible.isSelected());
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.scatter.section")));
        p.add(row(null, fixed(scatter, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstScatterChart", scatter), lbl(AstMessages.get("demo.chart.brush")), brush,
                lbl(AstMessages.get("demo.chart.secondary-axis")), dualAxis, brushInfo));
        p.add(row(AstMessages.get("demo.chart.w16"), scPinX, scPinY, scPinEcho, appendBtn, appendEcho,
                lbl(AstMessages.get("demo.chart.scatter.w16-visible")), serVisible));
        p.add(chartCompare("AstScatterChart", new Supplier<JComponent>() {
            public JComponent get() { return newScatterChart(); }
        }, 440, 260));
        return p;
    }
    private static JComponent demoRadarChart() {
        final AstRadarChart radar = newRadarChart();
        radar.setTitle(AstMessages.get("demo.chart.radar.title"));
        // 「分维锁定」（W16-T4）：setMax(0, 60) 仅锁第 0 维（产品）值域上界——显式优先
        // 三级（分维 > 全局 100 > 自适应），该维两系列值 90/78 超出 60 按上界截读；
        // clearMax(0) 恢复该维回落全局锁定
        final JLabel dimEcho = lbl(AstMessages.getFmt("demo.chart.radar.w16-echo", "100"));
        final AstButton dimPin = new AstButton(AstMessages.get("demo.chart.radar.w16-dim"), AstButton.Type.PRIMARY, false);
        final AstButton dimClear = new AstButton(AstMessages.get("demo.chart.radar.w16-dim-clear"));
        dimPin.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                radar.setMax(0, 60d);
                dimEcho.setText(AstMessages.getFmt("demo.chart.radar.w16-echo", "60"));
            }
        });
        dimClear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                radar.clearMax(0);
                dimEcho.setText(AstMessages.getFmt("demo.chart.radar.w16-echo", "100"));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.radar.section")));
        p.add(row(null, fixed(radar, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstRadarChart", radar)));
        p.add(row(AstMessages.get("demo.chart.w16"), dimPin, dimClear, dimEcho));
        p.add(chartCompare("AstRadarChart", new Supplier<JComponent>() {
            public JComponent get() { return newRadarChart(); }
        }, 440, 260));
        return p;
    }
    private static JComponent demoBoxPlotChart() {
        final AstBoxPlotChart box = newBoxPlotChart();
        box.setTitle(AstMessages.get("demo.chart.box.title"));
        // 「样本组压缩」（W16-T4）：BoxPlotData.fromSamples(类目, 样本[])——Tukey hinges
        // 四分位 + 1.5·IQR 自动异常点（须尖取栅栏内极值）；样本 9 个（102 越上栅栏 97.5
        // 自动成异常点），setBoxPlotData 换数据实景
        final JLabel boxEcho = lbl(" ");
        final AstButton fromBtn = new AstButton(AstMessages.get("demo.chart.box.w16-from"), AstButton.Type.PRIMARY, false);
        final AstButton resetBtn = new AstButton(AstMessages.get("demo.common.refresh"));
        fromBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                box.setBoxPlotData(BoxPlotData.fromSamples(AstMessages.get("demo.chart.box.w16-group"),
                        new double[]{52, 60, 65, 70, 72, 75, 78, 85, 102}));
                boxEcho.setText(AstMessages.getFmt("demo.chart.box.w16-echo", 1));
            }
        });
        resetBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                box.setBoxPlotData(newBoxPlotData());
                boxEcho.setText(" ");
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.box.section")));
        p.add(row(null, fixed(box, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstBoxPlotChart", box)));
        p.add(row(AstMessages.get("demo.chart.w16"), fromBtn, resetBtn, boxEcho,
                lbl(AstMessages.get("demo.chart.box.w16-hint"))));
        p.add(chartCompare("AstBoxPlotChart", new Supplier<JComponent>() {
            public JComponent get() { return newBoxPlotChart(); }
        }, 440, 260));
        return p;
    }
    private static JComponent demoCandlestickChart() {
        final AstCandlestickChart candle = newCandlestickChart();
        candle.setTitle(AstMessages.get("demo.chart.candle.title"));
        // 涨跌配色切换：INTERNATIONAL（绿涨红跌）/ CHINA（红涨绿跌），统一读 isSelected() 双向生效
        final AstSwitch intl = new AstSwitch();
        intl.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                candle.setColorMode(intl.isSelected() ? ColorMode.INTERNATIONAL : ColorMode.CHINA);
            }
        });
        // 「滚动窗口」（W16-T4 CandleData 类目同步契约）：append(c) 同步追加自动类目名
        // （"K"+1 起序）——两列表长度耦合；removeOldest() 头部同步各 −1。新烛按末烛收盘
        // 确定派生（阳线 open=close−2 high=close+1 low=close−3）
        final CandleData cd = candle.getCandleData();
        final JLabel candleEcho = lbl(candleCountText(cd));
        final AstButton candleAppend = new AstButton(AstMessages.get("demo.chart.candle.w16-append"), AstButton.Type.PRIMARY, false);
        final AstButton candleRemove = new AstButton(AstMessages.get("demo.chart.candle.w16-remove"));
        candleAppend.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                Candle last = cd.get(cd.size() - 1);
                double close = last.getClose();
                cd.append(new Candle(close - 2d, close + 1d, close - 3d, close + 0.5d));
                candleEcho.setText(candleCountText(cd));
            }
        });
        candleRemove.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                cd.removeOldest();
                candleEcho.setText(candleCountText(cd));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.candle.section")));
        p.add(row(null, fixed(candle, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstCandlestickChart", candle), lbl(AstMessages.get("demo.chart.intl")), intl));
        p.add(row(AstMessages.get("demo.chart.w16"), candleAppend, candleRemove, candleEcho));
        p.add(chartCompare("AstCandlestickChart", new Supplier<JComponent>() {
            public JComponent get() { return newCandlestickChart(); }
        }, 440, 260));
        return p;
    }
    /** K 线滚动窗口回显（W16-T5）：根数 × 类目数（append/removeOldest 两列表长度耦合的读证）。 */
    private static String candleCountText(CandleData d) {
        return AstMessages.getFmt("demo.chart.candle.w16-echo",
                Integer.valueOf(d.size()), Integer.valueOf(d.getCategories().size()));
    }
    /** Treemap drill 状态回显（W16-T5）：当前根名 × children 下标链 × 可上钻。 */
    private static String drillStateText(AstTreemap t) {
        return AstMessages.getFmt("demo.chart.treemap.w16-echo",
                t.getCurrentNode().getName(), java.util.Arrays.toString(t.getDrillPath()),
                Boolean.valueOf(t.canDrillUp()));
    }
    private static JComponent demoWaterfallChart() {
        final AstWaterfallChart waterfall = newWaterfallChart();
        waterfall.setTitle(AstMessages.get("demo.chart.waterfall.title"));
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.waterfall.section")));
        p.add(row(null, fixed(waterfall, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstWaterfallChart", waterfall)));
        p.add(chartCompare("AstWaterfallChart", new Supplier<JComponent>() {
            public JComponent get() { return newWaterfallChart(); }
        }, 440, 260));
        return p;
    }
    private static JComponent demoFunnel() {
        final AstFunnel funnel = newFunnel();
        // ---- 段点击回调（W6 批次 B）：addStageClickListener——左键无拖拽命中梯形段回调段序
        //      （负值重排后段序与类目序不同，业务侧按 lastNames 语义对齐）；段间空隙不派发 ----
        final JLabel stageEcho = lbl(AstMessages.get("demo.chart.click.funnel-echo-init"));
        final Consumer<Integer> onStageClick = new Consumer<Integer>() {
            public void accept(Integer stage) {
                stageEcho.setText(AstMessages.getFmt("demo.chart.click.funnel-echo", stage));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        funnel.putClientProperty("demo.a5.funnelStageClick", onStageClick);
        funnel.addStageClickListener(onStageClick);
        // 「组件级色板覆写」（W16-T4）：setPalette(Color...) 自建口（本组件不继承 AstChart）
        // ——槽位=绘制段序，主题切换后覆写仍生效（onThemeUpdated 只重解析默认表不动覆写）；
        // clearPalette() 恢复主题默认表
        final JLabel palEcho = lbl(AstMessages.getFmt("demo.chart.funnel.w16-echo", Boolean.FALSE));
        final AstSwitch palOverride = new AstSwitch();
        palOverride.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (palOverride.isSelected()) {
                    funnel.setPalette(new Color(0x00A6A6), new Color(0xE6A23C), new Color(0x67C23A));
                } else {
                    funnel.clearPalette();
                }
                palEcho.setText(AstMessages.getFmt("demo.chart.funnel.w16-echo",
                        Boolean.valueOf(funnel.isPaletteOverridden())));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.funnel.section")));
        p.add(row(null, fixed(funnel, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstFunnel", funnel), stageEcho));
        p.add(row(AstMessages.get("demo.chart.w16"), lbl(AstMessages.get("demo.chart.funnel.w16-palette")), palOverride, palEcho));
        p.add(chartCompare("AstFunnel", new Supplier<JComponent>() {
            public JComponent get() { return newFunnel(); }
        }, 440, 260));
        return p;
    }
    private static JComponent demoBulletChart() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.bulletchart.section")));
        final AstBulletChart chart = new AstBulletChart(
                new AstBulletChart.BulletRow("OEE", 82.5, 85, 0, 100, 60, 80),
                new AstBulletChart.BulletRow("FPY 直通率", 93.2, 95, 0, 100, 85, 92),
                new AstBulletChart.BulletRow("产出（件）", 1240, 1500, 0, 2000, 800, 1400),
                new AstBulletChart.BulletRow("能耗（kWh）", 4200, 3800, 0, 6000, 4500, 5200));
        p.add(row(null, fixed(chart, chart.getPreferredSize().width, chart.getPreferredSize().height)));
        p.add(row(null, lbl(AstMessages.get("demo.bulletchart.hint"))));
        return p;
    }
    private static JComponent demoGauge() {
        final AstGauge gauge = newGauge();
        // 「拖动设定」滑块（批次④）：setValue 驱动指针动画（animSlow 缓动，值域越界自动钳制）；
        // AstSlider 联动 + 回显当前值——拖动跨 60/85 阈值可见分段变色
        final AstSlider gaugeSlider = new AstSlider(0, 100, 72);
        final JLabel gaugeEcho = lbl(AstMessages.get("demo.chart.gauge.load-init"));
        gaugeSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent e) {
                int v = gaugeSlider.getValue();
                gauge.setValue(v);
                gaugeEcho.setText(AstMessages.getFmt("demo.chart.gauge.load", v));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.gauge.section")));
        p.add(row(null, fixed(gauge, 300, 240)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstGauge", gauge),
                fixed(gaugeSlider, 200, 36), gaugeEcho, lbl(AstMessages.get("demo.chart.gauge.hint"))));

        // ---- 单色覆盖（颜色变体展示批）：setColor 弧与指针恒为自定义紫（88 已越 danger 阈值
        //      仍保持单色，证明覆盖优先于分段变色）；传 null 回落阈值三段语义配色 ----
        AstGauge monoGauge = new AstGauge(88, 0, 100);
        monoGauge.setColor(new Color(0x9254DE));
        monoGauge.setLabel(AstMessages.get("demo.chart.gauge.label"));
        p.add(row(null, fixed(monoGauge, 240, 200), lbl(AstMessages.get("demo.chart.gauge.color-hint"))));

        // ---- 运行时 setRange（W10 批次 D）：刻度标签缓存按新量程重建；当前值出界钳制
        //     （按 setValue 语义滚动过去）；warn/danger 阈值不随量程联动——绝对值 60/85
        //     保持，量程切到 0-250 后分段占比缩小（可见阈值带整体左移）。
        final AstGauge w10Gauge = new AstGauge(72, 0, 100);
        w10Gauge.setThresholds(60, 85);
        w10Gauge.setLabel(AstMessages.get("demo.chart.gauge.label"));
        final JLabel w10GaugeEcho = lbl(AstMessages.getFmt("demo.gauge.w10-echo", "0", "100", "72"));
        final boolean[] wideRange = {false};
        AstButton w10RangeBtn = new AstButton(AstMessages.get("demo.gauge.w10-toggle"), AstButton.Type.PRIMARY, false);
        w10RangeBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                wideRange[0] = !wideRange[0];
                w10Gauge.setRange(0, wideRange[0] ? 250 : 100);
                w10GaugeEcho.setText(AstMessages.getFmt("demo.gauge.w10-echo",
                        String.valueOf((int) w10Gauge.getMin()), String.valueOf((int) w10Gauge.getMax()),
                        String.valueOf((int) w10Gauge.getValue())));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.gauge.w10-tip"),
                row(null, fixed(w10Gauge, 240, 200), w10RangeBtn, w10GaugeEcho)
        ));

        // ---- 尺寸口与格式化（W15-T4）：setGaugeSize 便捷口直写 preferredSize 客户属性
        //      （坑②行为修正后 getPreferredSize 尊重客户属性——原写死 200×180 使客户
        //      setPreferredSize 静默失效，修正随 W15 CHANGELOG 声明）；setPreferredSize(null)
        //      天然复位回落 200×180；setDecimals/setUnit 文案（formatter 全责优先，未设走
        //      内建）----
        final AstGauge w15Gauge = new AstGauge(30, 0, 100);
        final JLabel w15GaugeEcho = lbl(AstMessages.getFmt("demo.gauge.w15-echo",
                Integer.valueOf(w15Gauge.getPreferredSize().width),
                Integer.valueOf(w15Gauge.getPreferredSize().height)));
        AstButton w15SizeBtn = new AstButton(AstMessages.get("demo.gauge.w15-size"), AstButton.Type.PRIMARY, false);
        w15SizeBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Gauge.setGaugeSize(300, 260);   // 等效 setPreferredSize(new Dimension(300,260))
                w15GaugeEcho.setText(AstMessages.getFmt("demo.gauge.w15-echo",
                        Integer.valueOf(w15Gauge.getPreferredSize().width),
                        Integer.valueOf(w15Gauge.getPreferredSize().height)));
            }
        });
        AstButton w15ResetBtn = new AstButton(AstMessages.get("demo.gauge.w15-reset"));
        w15ResetBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Gauge.setPreferredSize(null);   // 清除客户属性回落 200×180
                w15GaugeEcho.setText(AstMessages.getFmt("demo.gauge.w15-echo",
                        Integer.valueOf(w15Gauge.getPreferredSize().width),
                        Integer.valueOf(w15Gauge.getPreferredSize().height)));
            }
        });
        final boolean[] w15Unit = {false};
        AstButton w15UnitBtn = new AstButton(AstMessages.get("demo.gauge.w15-unit"));
        w15UnitBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Unit[0] = !w15Unit[0];
                w15Gauge.setDecimals(w15Unit[0] ? 2 : -1);   // -1 = auto 内建口径
                w15Gauge.setUnit(w15Unit[0] ? " km" : null);   // 中心文案 30.00 km / 30
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.gauge.w15-tip"),
                row(null, w15Gauge, w15SizeBtn, w15ResetBtn, w15UnitBtn, w15GaugeEcho)
        ));
        p.add(chartCompare("AstGauge", new Supplier<JComponent>() {
            public JComponent get() { return newGauge(); }
        }, 240, 200));
        return p;
    }
    private static JComponent demoHeatmap() {
        final AstHeatmap heat = newHeatmap();
        // 「对数色标」开关（V6 能力回归）：AstSwitch 热切换 ColorScale——开 = LogColorScale
        // （色端点与 blueGreenRed 同款，右偏数据低值区获更多色阶分辨率），关 = 线性预设
        final AstSwitch logScale = new AstSwitch();
        logScale.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                heat.setColorScale(logScale.isSelected()
                        ? new LogColorScale(new Color(0x409EFF), new Color(0xF56C6C))
                        : LinearColorScale.blueGreenRed());
            }
        });
        // ---- 格子点击回调（W6 批次 B）：addCellClickListener——左键无拖拽命中已绘制格时
        //      回调 (行, 列, 值, MouseEvent)；空格/网格区外不派发（命中几何与 hover 同源 cellAt）----
        final JLabel cellEcho = lbl(AstMessages.get("demo.chart.click.cell-echo-init"));
        final AstHeatmap.CellClickListener onCellClick = new AstHeatmap.CellClickListener() {
            public void cellClicked(int row, int col, java.lang.Double value, java.awt.event.MouseEvent e) {
                cellEcho.setText(AstMessages.getFmt("demo.chart.click.cell-echo", row, col, value));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        heat.putClientProperty("demo.a5.heatCellClick", onCellClick);
        heat.addCellClickListener(onCellClick);
        // ---- 单格增量更新（W7 批次 B）：setValue(行, 列, 值)——随机改一格；偶发 NaN
        //      演示空格语义（置空不画不命中），色阶按新极值重归一 ----
        final JLabel setEcho = lbl(" ");
        final AstButton setCell = new AstButton(AstMessages.get("demo.chart.heatmap.live-btn"));
        final java.util.Random rnd = new java.util.Random(20261113L);
        setCell.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                int r = rnd.nextInt(3), c = rnd.nextInt(4);   // 样本矩阵 3 行 × 4 列
                double v = rnd.nextDouble() < 0.12
                        ? Double.NaN                          // 偶发置空格（模型空格语义）
                        : Math.round((1 + rnd.nextDouble() * 17) * 10.0) / 10.0;
                heat.setValue(r, c, v);
                setEcho.setText(AstMessages.getFmt("demo.chart.heatmap.live-echo",
                        Integer.valueOf(r), Integer.valueOf(c), Double.valueOf(v)));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.heatmap.section")));
        p.add(row(null, fixed(heat, CHART_W, 240)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstHeatmap", heat),
                lbl(AstMessages.get("demo.chart.log-scale")), logScale, setCell, cellEcho, setEcho));
        // ---- 固定值域 + 值格式化器（W16-T4）：setValueRange(0, 24) 锁定着色归一域——
        //      单元格着色与右侧色条 min/max 标注同源走固定域（域外值归一分钳 [0,1]）；
        //      setValueFormatter 改 hover tooltip 值与色条标注两处文案（同一 formatValue
        //      单源），null 清除回落 String.valueOf。formatter 字段为组件强持有（非 A5
        //      弱监听面），client property 仅循本页强持有纪律同款挂备 ----
        final java.util.function.DoubleFunction<String> fmt = new java.util.function.DoubleFunction<String>() {
            public String apply(double v) {
                return Double.isNaN(v) ? "-" : AstMessages.getFmt("demo.chart.heatmap.w16-fmt-val", (int) v);
            }
        };
        heat.putClientProperty("demo.a5.heatValueFmt", fmt);
        final AstSwitch fixedRange = new AstSwitch();
        fixedRange.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (fixedRange.isSelected()) heat.setValueRange(0d, 24d);
                else heat.clearValueRange();
            }
        });
        final JLabel fmtEcho = lbl(AstMessages.getFmt("demo.chart.heatmap.w16-fmt-echo", "-"));
        final AstSwitch fmtSwitch = new AstSwitch();
        fmtSwitch.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                heat.setValueFormatter(fmtSwitch.isSelected() ? fmt : null);
                fmtEcho.setText(AstMessages.getFmt("demo.chart.heatmap.w16-fmt-echo",
                        fmtSwitch.isSelected() ? "v=N" : "-"));
            }
        });
        p.add(row(AstMessages.get("demo.chart.w16"), lbl(AstMessages.get("demo.chart.heatmap.w16-range")), fixedRange,
                lbl(AstMessages.get("demo.chart.heatmap.w16-fmt")), fmtSwitch, fmtEcho,
                lbl(AstMessages.get("demo.chart.heatmap.w16-hint"))));
        p.add(chartCompare("AstHeatmap", new Supplier<JComponent>() {
            public JComponent get() { return newHeatmap(); }
        }, 440, 200));
        return p;
    }
    private static JComponent demoCalendarHeatmap() {
        final AstCalendarHeatmap cal = newCalendarHeatmap();
        // 「对数色标」开关（V6 能力回归，T3 补齐——退役 demo 日历页无开关，按任务口径与热力页对齐）
        final AstSwitch logScale = new AstSwitch();
        logScale.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                cal.setColorScale(logScale.isSelected()
                        ? new LogColorScale(new Color(0x409EFF), new Color(0xF56C6C))
                        : LinearColorScale.blueGreenRed());
            }
        });
        // ---- 日历格点击回调（W6 批次 B）：addCellClickListener——左键无拖拽命中已绘制
        //      日历格时回调 (日期, 值)；无数据/零值日回调 0，未来格不派发 ----
        final JLabel calEcho = lbl(AstMessages.get("demo.chart.click.cal-echo-init"));
        final BiConsumer<LocalDate, Integer> onCalCell = new BiConsumer<LocalDate, Integer>() {
            public void accept(LocalDate date, Integer value) {
                calEcho.setText(AstMessages.getFmt("demo.chart.click.cal-echo", date, value));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        cal.putClientProperty("demo.a5.calCellClick", onCalCell);
        cal.addCellClickListener(onCalCell);
        // ---- 悬浮提示文案定制（W13 终审 I-1）：setTooltipFormatter——hover 日历格浮出
        //      提示浮层；开关闭合 → formatter 产出「M月d日：N 次」，断开 → null 回默认
        //      「ISO 日期 + 取整值」双列（formatter 字段为组件强持有，非 A5 弱监听面，
        //      client property 仅循本页强持有纪律同款挂备） ----
        final AstSwitch calTipFmt = new AstSwitch();
        final BiFunction<LocalDate, Integer, String> onCalTip = new BiFunction<LocalDate, Integer, String>() {
            public String apply(LocalDate date, Integer value) {
                return AstMessages.getFmt("demo.chart.calendar-heatmap.tip", date, value);
            }
        };
        cal.putClientProperty("demo.a5.calTipFmt", onCalTip);
        calTipFmt.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                cal.setTooltipFormatter(calTipFmt.isSelected() ? onCalTip : null);
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.calendar-heatmap.section")));
        p.add(row(null, fixed(cal, CHART_W, 140)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstCalendarHeatmap", cal),
                lbl(AstMessages.get("demo.chart.log-scale")), logScale,
                lbl(AstMessages.get("demo.chart.calendar-heatmap.tip-toggle")), calTipFmt, calEcho));
        p.add(chartCompare("AstCalendarHeatmap", new Supplier<JComponent>() {
            public JComponent get() { return newCalendarHeatmap(); }
        }, 440, 120));
        return p;
    }
    private static JComponent demoSankey() {
        // 数据引用本页持有（W16-T5）：构造即订阅 SankeyData.addListener——数据 addNode/
        // addLink 后自动惰性失效布局缓存 + 合并去抖单次重排，免手动 refresh
        final SankeyData sd = newSankeyData();
        final AstSankey sankey = new AstSankey(sd);
        // ---- 节点/连线点击回调（W6 批次 B）：addNodeClickListener / addLinkClickListener
        //      双注册——左键无拖拽命中节点矩形回调节点名，未中节点而中缎带回调 Link；节点命中优先 ----
        final JLabel sankeyEcho = lbl(AstMessages.get("demo.chart.click.sankey-echo-init"));
        final Consumer<String> onSankeyNode = new Consumer<String>() {
            public void accept(String node) {
                sankeyEcho.setText(AstMessages.getFmt("demo.chart.click.sankey-node", node));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        sankey.putClientProperty("demo.a5.sankeyNodeClick", onSankeyNode);
        sankey.addNodeClickListener(onSankeyNode);
        final Consumer<SankeyData.Link> onSankeyLink = new Consumer<SankeyData.Link>() {
            public void accept(SankeyData.Link link) {
                sankeyEcho.setText(AstMessages.getFmt("demo.chart.click.sankey-link",
                        link.getSrc(), link.getDst()));
            }
        };
        sankey.putClientProperty("demo.a5.sankeyLinkClick", onSankeyLink);
        sankey.addLinkClickListener(onSankeyLink);
        // ---- 自动重排（W16-T4）：追加节点+连线（重名 IAE——计数器保证唯一名），数据监听
        //      触发自动重排（W6 点击命中态随新布局同步重建）；refresh() 手动口不经去抖窗口 ----
        final JLabel layoutEcho = lbl(AstMessages.getFmt("demo.chart.sankey.w16-echo",
                Integer.valueOf(sd.nodeCount()), Integer.valueOf(sd.linkCount())));
        final int[] newSeq = {0};
        final AstButton addNode = new AstButton(AstMessages.get("demo.chart.sankey.w16-add"), AstButton.Type.PRIMARY, false);
        addNode.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                newSeq[0]++;
                String name = AstMessages.getFmt("demo.chart.sankey.w16-new-node", newSeq[0]);
                sd.addNode(name);                                   // 自动重排（数据监听）
                sd.addLink(AstMessages.get("demo.chart.grid"), name, 20d);
                layoutEcho.setText(AstMessages.getFmt("demo.chart.sankey.w16-echo",
                        Integer.valueOf(sd.nodeCount()), Integer.valueOf(sd.linkCount())));
            }
        });
        final AstButton refreshBtn = new AstButton(AstMessages.get("demo.chart.sankey.w16-refresh"));
        refreshBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { sankey.refresh(); }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.sankey.section")));
        p.add(row(null, fixed(sankey, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstSankey", sankey), sankeyEcho));
        p.add(row(AstMessages.get("demo.chart.w16"), addNode, refreshBtn, layoutEcho));
        p.add(chartCompare("AstSankey", new Supplier<JComponent>() {
            public JComponent get() { return newSankey(); }
        }, 440, 260));
        return p;
    }
    private static JComponent demoTreemap() {
        final AstTreemap treemap = newTreemap();
        JLabel hint = lbl(AstMessages.get("demo.chart.treemap.hint"));
        AstButton up = new AstButton(AstMessages.get("demo.chart.up"));
        up.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) { treemap.drillUp(); }
        });
        // ---- 叶子点击回调（W6 批次 B）：addLeafClickListener——左键无拖拽命中叶子矩形回调
        //      路径名链（相对当前根，下钻后链变短）；与既有 press 下钻并存：点叶子同时下钻并派发 ----
        final JLabel leafEcho = lbl(AstMessages.get("demo.chart.click.treemap-echo-init"));
        final Consumer<String[]> onLeafClick = new Consumer<String[]>() {
            public void accept(String[] chain) {
                leafEcho.setText(AstMessages.getFmt("demo.chart.click.treemap-echo", Arrays.toString(chain)));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        treemap.putClientProperty("demo.a5.treemapLeafClick", onLeafClick);
        treemap.addLeafClickListener(onLeafClick);
        // ---- drill 状态监听（W16-T4 A5 四件套）：三条触发路径全覆盖（叶子点击自动下钻/
        //      drillDown/drillUp——均派发；setRoot 换根不派发）；回显 getCurrentNode（当前
        //      根名）/getDrillPath（children 下标链，与 drillDown 入参同构）/canDrillUp ----
        final JLabel drillEcho = lbl(drillStateText(treemap));
        final Consumer<TreemapNode> onDrill = new Consumer<TreemapNode>() {
            public void accept(TreemapNode node) { drillEcho.setText(drillStateText(treemap)); }
        };
        treemap.putClientProperty("demo.a5.treemapDrill", onDrill);
        treemap.addDrillListener(onDrill);
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.treemap.section")));
        p.add(row(null, fixed(treemap, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstTreemap", treemap), up, hint, leafEcho));
        p.add(row(AstMessages.get("demo.chart.w16"), drillEcho));
        p.add(chartCompare("AstTreemap", new Supplier<JComponent>() {
            public JComponent get() { return newTreemap(); }
        }, 440, 260));
        return p;
    }
    private static JComponent demoSparkline() {
        final AstSparkline line = new AstSparkline(5, 8, 6, 11, 9, 14, 12, 17);
        line.setPreferredSize(new Dimension(240, 64));
        final AstSparkline bars = new AstSparkline(3, 5, 4, 8, 7, 10, 12, 11);
        bars.setType(AstSparkline.SparklineType.BAR);
        bars.setPreferredSize(new Dimension(240, 64));
        // 「固定值域」（W16-T4，锚 BAR 实例）：setValueRange(2, 10) 锁定归一域——固定域不含
        // 0 时 BAR 零基线反算越出画布即钳画布缘（柱自底缘起算）、越界值（12/11>10）钳顶缘；
        // clearValueRange 恢复数据自适应
        final JLabel sparkEcho = lbl(AstMessages.getFmt("demo.chart.sparkline.w16-echo", Boolean.FALSE));
        final AstSwitch fixedRange = new AstSwitch();
        fixedRange.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (fixedRange.isSelected()) bars.setValueRange(2d, 10d);
                else bars.clearValueRange();
                sparkEcho.setText(AstMessages.getFmt("demo.chart.sparkline.w16-echo",
                        Boolean.valueOf(bars.isValueRangeFixed())));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.sparkline.section")));
        p.add(row(null, line, bars));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstSparkline", line),
                lbl(AstMessages.get("demo.chart.sparkline.hint"))));
        p.add(row(AstMessages.get("demo.chart.w16"), lbl(AstMessages.get("demo.chart.sparkline.w16-range")), fixedRange, sparkEcho));

        // ---- 三色静态行（颜色变体展示批）：setColor 描线/柱显式色（null 回落主题 primary），
        //      success / warning / danger 语义 token（页面随主题重建，取构建时 token 值）----
        Theme spTint = ThemeManager.getCurrent();
        AstSparkline spOk = new AstSparkline(5, 8, 6, 11, 9, 14, 12, 17);
        spOk.setColor(spTint.getSuccess());
        spOk.setPreferredSize(new Dimension(160, 40));
        AstSparkline spWarn = new AstSparkline(14, 11, 13, 9, 12, 8, 10, 7);
        spWarn.setColor(spTint.getWarning());
        spWarn.setPreferredSize(new Dimension(160, 40));
        AstSparkline spBad = new AstSparkline(8, 5, 7, 4, 6, 3, 5, 2);
        spBad.setType(AstSparkline.SparklineType.BAR);
        spBad.setColor(spTint.getDanger());
        spBad.setPreferredSize(new Dimension(160, 40));
        p.add(row(null, spOk, spWarn, spBad, lbl(AstMessages.get("demo.chart.sparkline.color-hint"))));
        p.add(chartCompare("AstSparkline", new Supplier<JComponent>() {
            public JComponent get() {
                AstSparkline s = new AstSparkline(5, 8, 6, 11, 9, 14, 12, 17);
                s.setPreferredSize(new Dimension(240, 64));
                return s;
            }
        }, 240, 64));
        return p;
    }
    // ---- W6 批次 B（T5）：图表点击回调集中演示页——AstChart 基类 addChartClickListener
    //      一处注册（mouseReleased 左键无拖拽、命中几何与 hover 同口径），柱状（2 系列）+
    //      折线（3 系列）两实例实景；命中 → 状态标签「类目 i · 系列 j」。A5 弱引用纪律：
    //      匿名监听器经 putClientProperty 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）。
    private static JComponent demoChartClick() {
        final AstBarChart bar = newBarChart();
        bar.setTitle(AstMessages.get("demo.chart.bar.title"));
        final AstLineChart line = newLineChart();
        line.setTitle(AstMessages.get("demo.chart.line.title"));
        final AstPieChart pie = newPieChart();
        pie.setTitle(AstMessages.get("demo.chart.pie.title"));
        final JLabel echo = lbl(AstMessages.get("demo.chart.click.echo-init"));
        final AstChart.ChartClickListener onBarClick = new AstChart.ChartClickListener() {
            public void chartClicked(AstChart.ChartClickEvent e) {
                echo.setText(AstMessages.getFmt("demo.chart.click.echo", e.getCategory(), e.getSeries()));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        bar.putClientProperty("demo.a5.chartClickBar", onBarClick);
        bar.addChartClickListener(onBarClick);
        final AstChart.ChartClickListener onLineClick = new AstChart.ChartClickListener() {
            public void chartClicked(AstChart.ChartClickEvent e) {
                echo.setText(AstMessages.getFmt("demo.chart.click.echo", e.getCategory(), e.getSeries()));
            }
        };
        line.putClientProperty("demo.a5.chartClickLine", onLineClick);
        line.addChartClickListener(onLineClick);
        // 饼图第三实景：命中语义 = 扇区类目（series 恒 -1）——基类事件对不同图元几何通用
        final AstChart.ChartClickListener onPieClick = new AstChart.ChartClickListener() {
            public void chartClicked(AstChart.ChartClickEvent e) {
                echo.setText(AstMessages.getFmt("demo.chart.click.echo", e.getCategory(), e.getSeries()));
            }
        };
        pie.putClientProperty("demo.a5.chartClickPie", onPieClick);
        pie.addChartClickListener(onPieClick);
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.click.section")));
        p.add(row(null, fixed(bar, 310, 240), fixed(line, 310, 240), fixed(pie, 310, 240)));
        p.add(row(AstMessages.get("demo.common.ops"), echo,
                lbl(AstMessages.get("demo.chart.click.tip"))));
        return p;
    }
    // ---- W7 批次 B（T3）：实时监控实景集中演示页——javax.swing.Timer（500ms）推
    //      Sparkline appendValue（节拍随机游走，setMaxPoints(60) 滚动）+ ControlChart
    //      appendSample（关键外径在线采样，setMaxSamples(120)，控制限随窗口重算）。
    //      持有链：Kit.liveMonitorTimer（静态字段）→ ActionListener → spark/cc——全链
    //      强持有（javax.swing.Timer 本就强持监听器，无 A5 弱引用面）；进页停旧 +
    //      离页全局熄火（ComponentShowcase.navigate/buildSection 两路）防泄漏。
    private static JComponent demoLiveMonitor() {
        stopLiveMonitorTimer();   // 页面重建（主题切换等）进入：上一实例的推送定时器必须停
        final AstSparkline spark = new AstSparkline(45.2, 45.6, 44.9, 45.3, 45.1, 44.8, 45.4);
        spark.setMaxPoints(60);   // 滚动窗口：超 60 点首部滑出（保尾部）
        spark.setPreferredSize(new Dimension(300, 64));
        final AstControlChart cc = new AstControlChart();
        cc.setTitle(AstMessages.get("demo.live-monitor.dim"));
        cc.setAxisNames(null, "mm");
        // 装配期基线 20 样本（12.72 附近微噪声）：控制限就绪，进场即可见判异语境
        double[] base = new double[20];
        for (int i = 0; i < base.length; i++) base[i] = 12.72 + Math.sin(i / 3.0) * 0.012;
        cc.setSamples(base);
        cc.setMaxSamples(120);    // 滚动窗口：超 120 样本首部滑出 + 控制限按窗口重算
        final JLabel tickEcho = lbl(AstMessages.getFmt("demo.live-monitor.tick", 0));
        final java.util.Random rnd = new java.util.Random(20261113L);   // 固定种子：推送序列可复现
        final double[] takt = {45.2};   // 节拍随机游走状态
        final double[] dim = {12.72};   // 关键外径随机游走状态
        final int[] pushed = {0};
        // Timer 的 ActionListener 持有 spark/cc 引用（页面级强持有——brief 口径）：
        // 监听器被静态 Timer 强持 → 组件全生命周期可达，停表即整链可回收
        final java.awt.event.ActionListener push = new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                takt[0] = Math.round((takt[0] + (rnd.nextDouble() - 0.5) * 1.6) * 10.0) / 10.0;
                dim[0] = Math.round((dim[0] + (rnd.nextDouble() - 0.5) * 0.06) * 1000.0) / 1000.0;
                spark.appendValue(takt[0]);      // 实时滚动：超 maxPoints 滑出首部，不启 tween
                cc.appendSample(dim[0]);         // SPC 在线采样：控制限按窗口重算
                pushed[0]++;
                tickEcho.setText(AstMessages.getFmt("demo.live-monitor.tick", Integer.valueOf(pushed[0])));
            }
        };
        liveMonitorTimer = new javax.swing.Timer(500, push);
        liveMonitorTimer.start();   // 进页即推（监控实景）
        // 「暂停」开关：选中 = 停表；取消选中 = 重建 Timer 续推（随机游走状态不重置）
        final AstSwitch pause = new AstSwitch();
        pause.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (pause.isSelected()) {
                    stopLiveMonitorTimer();
                } else if (liveMonitorTimer == null) {
                    liveMonitorTimer = new javax.swing.Timer(500, push);
                    liveMonitorTimer.start();
                }
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.live-monitor.section")));
        p.add(row(null, lbl(AstMessages.get("demo.live-monitor.takt")), fixed(spark, 300, 64)));
        p.add(row(null, fixed(cc, CHART_W, 300)));
        p.add(row(AstMessages.get("demo.common.ops"),
                lbl(AstMessages.get("demo.live-monitor.pause")), pause, tickEcho,
                lbl(AstMessages.get("demo.live-monitor.hint"))));
        return p;
    }
    // ---- MES 图表扩展批（SPC 控制图 / 帕累托 / 晶圆图 / 甘特；开关接线沿用退役 demo 惯例） ----

    private static JComponent demoControlChart() {
        final AstControlChart cc = newControlChart();
        final JLabel info = lbl(" ");
        // 「MR 副图」开关（I-MR 联图）：开 = 主图下方追加移动极差副图（MR 柱 + MR UCL 虚线）
        final AstSwitch mr = new AstSwitch();
        mr.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { cc.setShowMr(mr.isSelected()); }
        });
        // 判异规则组合（Nelson 1-4 任选非空子集，默认全四）：全四 / 仅 R1（单点越 3σ）
        final AstSegmented rules = new AstSegmented();
        rules.addItem(AstMessages.get("demo.chart.control.nelson-all"));
        rules.addItem(AstMessages.get("demo.chart.control.r1-only"));
        rules.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int index) {
                cc.setViolationRules(index == 1
                        ? java.util.EnumSet.of(SpcRule.R1)
                        : java.util.EnumSet.allOf(SpcRule.class));
                refreshControlInfo(cc, info);
            }
        });
        rules.setSelectedIndex(0);
        // 「自定义规则」按钮：登记/注销「连续 3 点递增」自定义判异（与 Nelson 并行判定——
        // 违规并集标红，hover 归因显示规则 id），登记即重算
        final String runUpId = AstMessages.get("demo.chart.control.custom-id");
        final AstButton customBtn = new AstButton(AstMessages.get("demo.chart.control.custom-btn"));
        customBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                if (cc.getCustomRuleIds().contains(runUpId)) {
                    cc.removeCustomRule(runUpId);
                } else {
                    cc.addCustomRule(new AstControlChart.CustomRule() {
                        public String id() { return runUpId; }
                        public List<Integer> violations(double[] v, double cl, double sigma) {
                            List<Integer> hits = new ArrayList<Integer>();
                            for (int i = 2; i < v.length; i++) {
                                if (v[i] > v[i - 1] && v[i - 1] > v[i - 2]) hits.add(i);
                            }
                            return hits;
                        }
                    });
                }
                refreshControlInfo(cc, info);
            }
        });
        refreshControlInfo(cc, info);
        // ---- 固定控制限（W16-T3）：setControlLimitsFixed(12.72, 12.86, 12.58) 三参精确生效
        //      ——判异 σ=(UCL−CL)/3 反推、限不随 appendSample 滚动重算（「限固定、数据滚动」）；
        //      clearControlLimitsFixed() 恢复派生。仅 I 模式（本页未设子组——合法）
        final JLabel fixedEcho = lbl(controlLimitsText(cc));
        final AstSwitch fixedLimits = new AstSwitch();
        fixedLimits.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (fixedLimits.isSelected()) cc.setControlLimitsFixed(12.72d, 12.86d, 12.58d);
                else cc.clearControlLimitsFixed();
                fixedEcho.setText(controlLimitsText(cc));
                refreshControlInfo(cc, info);
            }
        });
        // ---- 违例快照监听（W16-T3 A5 弱引用多播）：appendSample/setSamples 判异后派发
        //      违例索引快照（其余判异重算入口不派发）。「追加样本」按钮现场派发——12.65 落
        //      固定限 LCL 12.58 之上不越 R1，看快照随数据滚动更新；初值读当前判异
        //      （注册不派发——派发时机钉在两个数据入口） ----
        final JLabel violEcho = lbl(AstMessages.getFmt("demo.chart.control.w16-viol-echo",
                Integer.valueOf(cc.getViolations().size())));
        final Consumer<List<Integer>> onViolations = new Consumer<List<Integer>>() {
            public void accept(List<Integer> snap) {
                violEcho.setText(AstMessages.getFmt("demo.chart.control.w16-viol-echo", snap.size()));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        cc.putClientProperty("demo.a5.ccViolation", onViolations);
        cc.addViolationListener(onViolations);
        final AstButton appendSampleBtn = new AstButton(AstMessages.get("demo.chart.control.w16-append"), AstButton.Type.PRIMARY, false);
        appendSampleBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { cc.appendSample(12.65d); }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.control.section")));
        p.add(row(null, fixed(cc, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstControlChart", cc),
                lbl(AstMessages.get("demo.chart.control.mr")), mr, lbl(AstMessages.get("demo.chart.control.rules")), rules, customBtn));
        p.add(row(null, info));
        p.add(row(AstMessages.get("demo.chart.w16"), lbl(AstMessages.get("demo.chart.control.w16-fixed")), fixedLimits,
                fixedEcho, appendSampleBtn, violEcho, lbl(AstMessages.get("demo.chart.control.w16-hint"))));
        p.add(chartCompare("AstControlChart", new Supplier<JComponent>() {
            public JComponent get() { return newControlChart(); }
        }, 440, 260));
        return p;
    }
    /** 控制图页信息行刷新：判异点数（启用规则 ∪ 自定义规则并集）+ Cp/Cpk 能力摘要。 */
    private static void refreshControlInfo(AstControlChart cc, JLabel info) {
        String cap = cc.getCapabilitySummary();
        info.setText(AstMessages.getFmt("demo.chart.control.info", cc.getViolations().size(),
                cap.isEmpty() ? "" : AstMessages.getFmt("demo.chart.control.cap", cap)));
    }
    /** 控制限三参回显（W16-T5）：getControlLimits 单源（固定限生效回传固定值）。 */
    private static String controlLimitsText(AstControlChart cc) {
        double[] lm = cc.getControlLimits();
        return lm == null ? "-" : AstMessages.getFmt("demo.chart.control.w16-fixed-echo",
                Double.valueOf(lm[0]), Double.valueOf(lm[1]), Double.valueOf(lm[2]));
    }
    private static JComponent demoParetoChart() {
        final AstParetoChart pareto = newParetoChart();
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.pareto.section")));
        p.add(row(null, fixed(pareto, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstParetoChart", pareto),
                lbl(AstMessages.get("demo.chart.pareto.hint"))));
        p.add(chartCompare("AstParetoChart", new Supplier<JComponent>() {
            public JComponent get() { return newParetoChart(); }
        }, 440, 260));
        return p;
    }
    /** 晶圆图对照单元：注册 MES 中文类别 + 平边缺口 + 当前批数据（页面与明暗对照共用）。 */
    private static AstWaferMap newWaferComponent() {
        AstWaferMap w = new AstWaferMap();
        // setCategory 的色参须非 null（业务覆盖色）——取 categoryColor 读出的默认 token
        // 派生墨回注，仅换中文标签、配色与默认逐值一致（构建时解析，主题切换随整页重建）
        w.setCategory(1, AstMessages.get("demo.chart.wafer.good"), w.categoryColor(1));
        w.setCategory(2, AstMessages.get("demo.chart.wafer.defect"), w.categoryColor(2));
        // 类目 3 自定义覆盖色（颜色变体展示批）：边缘环显式橙不参与主题派生（其余类目默认回注）
        w.setCategory(3, AstMessages.get("demo.chart.wafer.edge"), new Color(0xE6A23C));
        w.setNotch(AstWaferMap.NotchType.FLAT, AstWaferMap.Orientation.S);
        w.setWaferData(newWaferCodes(0));
        return w;
    }
    private static JComponent demoWaferMap() {
        final AstWaferMap wafer = newWaferComponent();
        // 「比对模式」开关（V2 比对）：设基线后逐 die 差分——异码全彩红框、同码降饱和；
        // 悬停气泡追加「基线: X」行
        final WaferMapData baseline = newWaferCodes(5);   // 基线批：缺陷散布错位几格
        final AstSwitch compare = new AstSwitch();
        compare.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (compare.isSelected()) wafer.setCompareAgainst(baseline);
                else wafer.clearCompareAgainst();
            }
        });
        // ---- die 点击回调（W6 批次 B）：addDieClickListener——左键无拖拽命中已绘制 die 时
        //      回调 (行, 列)；圆外/NONE/未装数据不派发（命中几何与 hover 气泡同 dieAt）----
        final JLabel dieEcho = lbl(AstMessages.get("demo.chart.click.wafer-echo-init"));
        final BiConsumer<Integer, Integer> onDieClick = new BiConsumer<Integer, Integer>() {
            public void accept(Integer row, Integer col) {
                dieEcho.setText(AstMessages.getFmt("demo.chart.click.wafer-echo", row, col));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        wafer.putClientProperty("demo.a5.waferDieClick", onDieClick);
        wafer.addDieClickListener(onDieClick);
        // ---- 单 die 增量改码（W7 批次 B）：setDieCode(行, 列, 码)——随机挑一枚圆内 die
        //      在 良品(1)/缺陷(2)/边缘(3) 间改码；图例计数为读时派生，数据替换即重分桶 ----
        final JLabel setEcho = lbl(" ");
        final AstButton setDie = new AstButton(AstMessages.get("demo.chart.wafer.live-btn"));
        final java.util.Random rnd = new java.util.Random(20261113L);
        setDie.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                int r = 0, c = 0;
                do {   // 随机重挑直到命中圆内 die（NONE = 圆外，不参与演示）
                    r = rnd.nextInt(wafer.getWaferData().getRows());
                    c = rnd.nextInt(wafer.getWaferData().getCols());
                } while (wafer.getWaferData().getCode(r, c) == WaferMapData.NONE);
                int code = 1 + rnd.nextInt(3);   // 1 良品 / 2 缺陷 / 3 边缘
                wafer.setDieCode(r, c, code);
                setEcho.setText(AstMessages.getFmt("demo.chart.wafer.live-echo",
                        Integer.valueOf(r), Integer.valueOf(c), Integer.valueOf(code)));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.wafer.section")));
        p.add(row(null, fixed(wafer, 340, 320)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstWaferMap", wafer),
                lbl(AstMessages.get("demo.chart.wafer.compare")), compare,
                lbl(AstMessages.get("demo.chart.wafer.hint")), setDie, dieEcho, setEcho));
        p.add(row(null, lbl(AstMessages.get("demo.chart.category-color-hint"))));
        p.add(chartCompare("AstWaferMap", new Supplier<JComponent>() {
            public JComponent get() { return newWaferComponent(); }
        }, 320, 300));
        return p;
    }
    private static JComponent demoGantt() {
        final AstGantt gantt = newGantt();
        // ---- 任务条点击回调（W6 批次 B）：addTaskClickListener——左键无拖拽（press→release
        //      <4px）且 barAt 命中条体时回调 (行号, 行内条序)；拖拽平移/单端调整后的 release
        //      不派发（拖拽手势 ≥4px 仲裁例外）；命中几何与 hover 气泡同源 ----
        final JLabel taskEcho = lbl(AstMessages.get("demo.chart.click.gantt-echo-init"));
        final BiConsumer<Integer, Integer> onTaskClick = new BiConsumer<Integer, Integer>() {
            public void accept(Integer row, Integer bar) {
                taskEcho.setText(AstMessages.getFmt("demo.chart.click.gantt-echo", row, bar));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        gantt.putClientProperty("demo.a5.ganttTaskClick", onTaskClick);
        gantt.addTaskClickListener(onTaskClick);
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.gantt.section")));
        p.add(row(null, fixed(gantt, CHART_W, 300)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstGantt", gantt),
                lbl(AstMessages.get("demo.chart.gantt.hint")), taskEcho));
        p.add(row(null, lbl(AstMessages.get("demo.chart.category-color-hint"))));

        // ---- 选择三件+滚动定位+时间范围（W15-T5）：索引 = 行优先展平（-1 清除、越界 IOOBE）；
        //      选中环 = 条可视矩形外扩 3px focusRing；getBarBounds 组件坐标可视矩形；
        //      scrollToBar 经 scrollRectToVisible 父链寻视口（本景置于 JScrollPane 内——
        //      无视口时 no-op）；setTimeRange 显式窗口原样使用（不加派生域 ±5% 边距），
        //      越界条渲染裁剪 + bounds 钳制；无清除口——重置 = 新实例或重设窗口 ----
        final AstGantt w15Gantt = newGantt();
        javax.swing.JScrollPane w15Sp = new javax.swing.JScrollPane(w15Gantt);
        w15Sp.setPreferredSize(new Dimension(520, 140));
        final JLabel ganttSelEcho = lbl(AstMessages.get("demo.chart.gantt.w15-none"));
        AstButton ganttSelect = new AstButton(AstMessages.get("demo.chart.gantt.w15-select"), AstButton.Type.PRIMARY, false);
        ganttSelect.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Gantt.setSelectedBar(2);   // 行 1 条 0（行优先展平）
                Rectangle rb = w15Gantt.getBarBounds(2);   // 组件坐标可视矩形
                ganttSelEcho.setText(AstMessages.getFmt("demo.chart.gantt.w15-sel",
                        Integer.valueOf(w15Gantt.getSelectedBar()),
                        Integer.valueOf(rb.x), Integer.valueOf(rb.y),
                        Integer.valueOf(rb.width), Integer.valueOf(rb.height)));
            }
        });
        AstButton ganttClearSel = new AstButton(AstMessages.get("demo.chart.gantt.w15-clear"));
        ganttClearSel.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Gantt.clearSelection();   // 环消失、读回 -1
                ganttSelEcho.setText(AstMessages.get("demo.chart.gantt.w15-none"));
            }
        });
        AstButton ganttScroll = new AstButton(AstMessages.get("demo.chart.gantt.w15-scroll"));
        ganttScroll.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Gantt.scrollToBar(6);   // 末条（行 5 终检）滚入视口
            }
        });
        final boolean[] ganttNarrow = {false};
        AstButton ganttRange = new AstButton(AstMessages.get("demo.chart.gantt.w15-range"));
        ganttRange.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                long t0 = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault())
                        .toInstant().toEpochMilli();
                long H = 3600_000L;
                ganttNarrow[0] = !ganttNarrow[0];
                if (ganttNarrow[0]) {
                    w15Gantt.setTimeRange(t0 + 10 * H, t0 + 18 * H);   // 收窄窗口：越窗部分裁剪
                } else {
                    w15Gantt.setTimeRange(t0 + 8 * H, t0 + 34 * H);    // 回全窗（显式重设）
                }
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.chart.gantt.w15-tip"),
                row(null, w15Sp, ganttSelect, ganttClearSel, ganttScroll, ganttRange, ganttSelEcho)
        ));
        p.add(chartCompare("AstGantt", new Supplier<JComponent>() {
            public JComponent get() { return newGantt(); }
        }, 440, 240));
        return p;
    }
    // ---- 图表数据工厂（样本数据逐字保留自退役 AstChartDemo buildX；页面与明暗对照共用） ----

    private static AstBarChart newBarChart() {
        ChartData d = new ChartData(Arrays.asList(AstMessages.get("demo.chart.sample-one"),
                AstMessages.get("demo.chart.sample-two"), AstMessages.get("demo.chart.sample-three")));
        d.addSeries(new Series("A", 10d, 30d, 20d));
        d.addSeries(new Series("B", 15d, 10d, 25d));
        return new AstBarChart(d);
    }
    /** 3 系列 × 12 月销量对比（退役 demo multiLinePage 样本）。 */
    private static AstLineChart newLineChart() {
        ChartData d = new ChartData(monthLabels());
        d.addSeries(new Series(AstMessages.get("demo.city.beijing"), 82d, 78d, 90d, 86d, 95d, 102d,
                118d, 112d, 96d, 88d, 92d, 108d));
        d.addSeries(new Series(AstMessages.get("demo.city.shanghai"), 70d, 74d, 68d, 82d, 88d, 94d,
                105d, 99d, 108d, 96d, 84d, 90d));
        d.addSeries(new Series(AstMessages.get("demo.city.guangzhou"), 55d, 60d, 64d, 58d, 72d, 80d,
                86d, 92d, 84d, 76d, 68d, 74d));
        return new AstLineChart(d);
    }
    private static AstPieChart newPieChart() {
        ChartData d = new ChartData(Arrays.asList(AstMessages.get("demo.chart.cat-a"),
                AstMessages.get("demo.chart.cat-b"), AstMessages.get("demo.chart.cat-c")));
        d.addSeries(new Series("V", 40d, 30d, 30d));
        return new AstPieChart(d);
    }
    private static AstRadarChart newRadarChart() {
        ChartData d = new ChartData(Arrays.asList(AstMessages.get("demo.common.product"),
                AstMessages.get("demo.chart.radar.price"), AstMessages.get("demo.chart.radar.service"),
                AstMessages.get("demo.chart.radar.speed")));
        d.addSeries(new Series("A", 90d, 75d, 85d, 80d));
        d.addSeries(new Series("B", 78d, 88d, 70d, 92d));
        AstRadarChart c = new AstRadarChart(d);
        c.setMax(100);
        return c;
    }
    private static AstScatterChart newScatterChart() {
        XYChartData d = new XYChartData();
        d.addXYSeries(new XYSeries("A",
                new double[]{10, 20}, new double[]{25, 40}, new double[]{40, 15}));
        d.addXYSeries(new XYSeries("B",
                new double[]{15, 30, 6}, new double[]{35, 10, 3}, new double[]{28, 18, 8}));
        AstScatterChart c = new AstScatterChart(d);
        c.setBubbleEnabled(true);
        return c;
    }
    private static AstGauge newGauge() {
        AstGauge g = new AstGauge(72, 0, 100);
        g.setLabel(AstMessages.get("demo.chart.gauge.label"));
        return g;
    }
    private static AstFunnel newFunnel() {
        ChartData d = new ChartData(Arrays.asList(AstMessages.get("demo.chart.visit"),
                AstMessages.get("demo.chart.consult"), AstMessages.get("demo.chart.deal")));
        d.addSeries(new Series(AstMessages.get("demo.chart.conversion-series"), 100d, 60d, 30d));
        return new AstFunnel(d);
    }
    /** 12 根构造烛（阴阳混合），开 dataZoom 展示缩放滑块（退役 demo 样本）。 */
    private static AstCandlestickChart newCandlestickChart() {
        CandleData d = new CandleData(dayLabels());
        d.addAll(Arrays.asList(
                new Candle(100, 104, 98, 103),
                new Candle(103, 105, 101, 102),
                new Candle(102, 106, 100, 105),
                new Candle(105, 107, 103, 104),
                new Candle(104, 110, 103, 109),
                new Candle(109, 112, 107, 111),
                new Candle(111, 113, 106, 107),
                new Candle(107, 108, 102, 103),
                new Candle(103, 109, 102, 108),
                new Candle(108, 114, 107, 113),
                new Candle(113, 115, 110, 111),
                new Candle(111, 117, 110, 116)));
        AstCandlestickChart c = new AstCandlestickChart(d);
        c.setZoomEnabled(true);
        return c;
    }
    /** 月度收支增量样本（正负混合）：120+80−40+60 = 220，末项标记合计柱。 */
    private static AstWaterfallChart newWaterfallChart() {
        ChartData d = new ChartData(Arrays.asList(AstMessages.get("demo.chart.salary"),
                AstMessages.get("demo.chart.side-job"), AstMessages.get("demo.chart.rent"),
                AstMessages.get("demo.chart.daily"), AstMessages.get("demo.chart.balance")));
        d.addSeries(new Series(AstMessages.get("demo.chart.cashflow"), 120d, 80d, -40d, 60d, 220d));
        AstWaterfallChart c = new AstWaterfallChart(d);
        c.setTotalItem(4);
        return c;
    }
    /** 3 类目五数 + 各 1-2 异常点（异常点在须线之外，验证空心圆绘制）。 */
    private static AstBoxPlotChart newBoxPlotChart() {
        return new AstBoxPlotChart(newBoxPlotData());
    }
    /** 箱线数据工厂（W16-T5 从 newBoxPlotChart 抽出——页面与换数据实景共用）。 */
    private static BoxPlotData newBoxPlotData() {
        BoxPlotData d = new BoxPlotData();
        d.add(AstMessages.get("demo.chart.group-a"), 60, 70, 78, 85, 95);
        d.addOutlier(AstMessages.get("demo.chart.group-a"), 52);
        d.addOutlier(AstMessages.get("demo.chart.group-a"), 102);
        d.add(AstMessages.get("demo.chart.group-b"), 55, 65, 72, 80, 88);
        d.addOutlier(AstMessages.get("demo.chart.group-b"), 45);
        d.add(AstMessages.get("demo.chart.group-c"), 62, 71, 76, 83, 92);
        d.addOutlier(AstMessages.get("demo.chart.group-c"), 99);
        return d;
    }
    private static AstHeatmap newHeatmap() {
        HeatmapData d = new HeatmapData(
                Arrays.asList(AstMessages.get("demo.chart.sample-one"),
                        AstMessages.get("demo.chart.sample-two"), AstMessages.get("demo.chart.sample-three")),
                Arrays.asList("A", "B", "C", "D"),
                new double[][]{{5d, 12d, 8d, 3d}, {9d, Double.NaN, 14d, 6d}, {2d, 7d, 11d, 16d}});
        return new AstHeatmap(d, LinearColorScale.blueGreenRed());
    }
    /** 近 8 周日值（周末低值）样本。 */
    private static AstCalendarHeatmap newCalendarHeatmap() {
        CalendarHeatmapData d = new CalendarHeatmapData();
        LocalDate today = LocalDate.now();
        for (int i = 55; i >= 0; i--) {   // 近 8 周
            LocalDate day = today.minusDays(i);
            d.put(day, day.getDayOfWeek().getValue() >= 6 ? 0.5d : 2d + (i % 7) * 1.8d);
        }
        return new AstCalendarHeatmap(d, LinearColorScale.blueGreenRed());
    }
    /** 两层树样本：根 → 华东{3 叶}/华北{2 叶}/华南 叶——点击分组矩形可下钻。 */
    private static AstTreemap newTreemap() {
        TreemapNode tree = TreemapNode.group(AstMessages.get("demo.chart.all-channels"), Arrays.asList(
                TreemapNode.group(AstMessages.get("demo.chart.east-cn"), Arrays.asList(
                        TreemapNode.leaf(AstMessages.get("demo.city.shanghai"), 60), TreemapNode.leaf(AstMessages.get("demo.chart.suzhou"), 25),
                        TreemapNode.leaf(AstMessages.get("demo.region.hangzhou"), 18))),
                TreemapNode.group(AstMessages.get("demo.chart.north-cn"), Arrays.asList(
                        TreemapNode.leaf(AstMessages.get("demo.city.beijing"), 45), TreemapNode.leaf(AstMessages.get("demo.chart.tianjin"), 20))),
                TreemapNode.leaf(AstMessages.get("demo.chart.south-cn"), 30)));
        return new AstTreemap(tree);
    }
    /** 能量流三列样本：源 2（火电/水电）→ 中 1（电网）→ 目标 2（工业/民用）。 */
    private static AstSankey newSankey() {
        return new AstSankey(newSankeyData());
    }
    /** 桑基数据工厂（W16-T5 从 newSankey 抽出——页面持引用演示数据变更自动重排）。 */
    private static SankeyData newSankeyData() {
        SankeyData d = new SankeyData();
        d.addNode(AstMessages.get("demo.chart.thermal"));
        d.addNode(AstMessages.get("demo.chart.hydro"));
        d.addNode(AstMessages.get("demo.chart.grid"));
        d.addNode(AstMessages.get("demo.chart.industry"));
        d.addNode(AstMessages.get("demo.chart.residential"));
        d.addLink(AstMessages.get("demo.chart.thermal"), AstMessages.get("demo.chart.grid"), 60);
        d.addLink(AstMessages.get("demo.chart.hydro"), AstMessages.get("demo.chart.grid"), 40);
        d.addLink(AstMessages.get("demo.chart.grid"), AstMessages.get("demo.chart.industry"), 55);
        d.addLink(AstMessages.get("demo.chart.grid"), AstMessages.get("demo.chart.residential"), 45);
        return d;
    }
    /**
     * SPC 控制图样本：OP40 孔径 24 件抽检（mm）——第 5-8 点爬升触发 Nelson R3（6 点单调
     * 之前先被自定义「连续 3 点递增」捕获）、第 21 点 12.90 越出 UCL 触发 R1，
     * 规格限 12.60-12.80 供 Cp/Cpk 角标。
     */
    // ---- MES 图表扩展批数据工厂（页面与明暗对照共用；样本均为车间语义） ----

    private static AstControlChart newControlChart() {
        AstControlChart c = new AstControlChart();
        c.setTitle(AstMessages.get("demo.chart.control.title"));
        // X 轴名称在 I-MR 联图下定位 V1 未适配（组件 javadoc 口径），联图页不设
        c.setAxisNames(null, AstMessages.get("demo.chart.control.axis-y"));
        c.setSamples(new double[]{
                12.70, 12.72, 12.69, 12.71, 12.73, 12.74, 12.76, 12.78, 12.80, 12.77,
                12.75, 12.72, 12.71, 12.70, 12.68, 12.69, 12.71, 12.73, 12.74, 12.72,
                12.90, 12.71, 12.70, 12.69});
        c.setSpecLimits(12.80, 12.60);
        return c;
    }
    /** 帕累托样本：一周不良品按类目件数（组件内稳定降序 + 累积 % 自算）。 */
    private static AstParetoChart newParetoChart() {
        AstParetoChart c = new AstParetoChart();
        c.setTitle(AstMessages.get("demo.chart.pareto.title"));
        c.setParetoData(
                new String[]{AstMessages.get("demo.chart.scratch"), AstMessages.get("demo.chart.oot"),
                        AstMessages.get("demo.chart.burr"), AstMessages.get("demo.chart.stain"),
                        AstMessages.get("demo.chart.misassembly"), AstMessages.get("demo.chart.cold-solder"),
                        AstMessages.get("demo.chart.others")},
                new double[]{86, 54, 31, 18, 12, 8, 5});
        return c;
    }
    /**
     * 晶圆 die 码矩阵（20×14，确定性伪随机缺陷散布）：die 中心出圆 = NONE 不画、
     * 边缘环 = 3、缺陷 = 2、其余良品 = 1；defectShift 错位散布——基线批与当前批
     * 各传不同值即可得到「几格差异」的比对样本。
     */
    private static WaferMapData newWaferCodes(int defectShift) {
        int rows = 20, cols = 14;
        int[][] codes = new int[rows][cols];
        double cx = (cols - 1) / 2.0, cy = (rows - 1) / 2.0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                double dx = (c - cx) / cx, dy = (r - cy) / cy;
                double dist = dx * dx + dy * dy;
                if (dist > 1.0) {
                    codes[r][c] = WaferMapData.NONE;      // 圆外：组件不画该 die
                } else if (dist > 0.82) {
                    codes[r][c] = 3;                       // 边缘环
                } else {
                    codes[r][c] = ((r * 31 + c * 17 + defectShift) % 19 == 0) ? 2 : 1;
                }
            }
        }
        return new WaferMapData(rows, cols, codes);
    }
    /**
     * 甘特样本：工单 WO-2609-018 六道工序——OP20 两班组并行、OP40 热处理外协延误
     * （cat 2）、次 日 OP60 终检待开工（cat 4）；当前线定在今日 14:00。
     * 时间域按「今天 08:00」起算，明暗对照两次构建同日内数值一致。
     */
    private static AstGantt newGantt() {
        long t0 = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli();
        long H = 3600_000L;
        List<List<GanttBar>> rows = new ArrayList<List<GanttBar>>();
        rows.add(Arrays.asList(new GanttBar(t0 + 8 * H, t0 + 11 * H, AstMessages.get("demo.chart.gantt.blanking"), 3)));
        rows.add(Arrays.asList(                       // 并行工序：两班组同占一行
                new GanttBar(t0 + 11 * H, t0 + 14 * H, AstMessages.get("demo.chart.gantt.turning-1"), 1),
                new GanttBar(t0 + 11 * H, t0 + 13 * H, AstMessages.get("demo.chart.gantt.turning-2"), 1)));
        rows.add(Arrays.asList(new GanttBar(t0 + 14 * H, t0 + 17 * H, AstMessages.get("demo.chart.gantt.keyway"), 4)));
        rows.add(Arrays.asList(new GanttBar(t0 + 13 * H, t0 + 21 * H, AstMessages.get("demo.chart.gantt.heat"), 2)));
        rows.add(Arrays.asList(new GanttBar(t0 + 21 * H, t0 + 24 * H, AstMessages.get("demo.chart.gantt.grinding"), 1)));
        rows.add(Arrays.asList(new GanttBar(t0 + 32 * H, t0 + 34 * H, AstMessages.get("demo.chart.gantt.final"), 4)));
        AstGantt g = new AstGantt();
        g.setGanttData(new GanttData(
                Arrays.asList(AstMessages.get("demo.chart.gantt.op10"), AstMessages.get("demo.chart.gantt.op20"),
                        AstMessages.get("demo.chart.gantt.op30"),
                        AstMessages.get("demo.chart.gantt.op40"), AstMessages.get("demo.chart.gantt.op50"),
                        AstMessages.get("demo.chart.gantt.op60")),
                rows));
        g.setCategory(1, AstMessages.get("demo.chart.gantt.in-progress"), g.categoryColor(1));   // 色取默认 token 派生墨回注（setCategory 须非 null）
        g.setCategory(2, AstMessages.get("demo.chart.gantt.delayed"), g.categoryColor(2));
        g.setCategory(3, AstMessages.get("demo.common.completed"), g.categoryColor(3));
        // 类目 4 自定义覆盖色（颜色变体展示批）：显式紫不参与主题派生（其余类目保持默认派生回注）
        g.setCategory(4, AstMessages.get("demo.chart.gantt.pending"), new Color(0x9254DE));
        g.setNowLine(Long.valueOf(t0 + 14 * H));
        return g;
    }
}
