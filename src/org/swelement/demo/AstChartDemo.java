package org.swelement.demo;

import org.swelement.chart.BoxPlotData;
import org.swelement.chart.CalendarHeatmapData;
import org.swelement.chart.Candle;
import org.swelement.chart.CandleData;
import org.swelement.chart.ChartData;
import org.swelement.chart.ColorMode;
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.chart.LogColorScale;
import org.swelement.chart.SankeyData;
import org.swelement.chart.Series;
import org.swelement.chart.TreemapNode;
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;
import org.swelement.framework.util.ChartExportUtil;
import org.swelement.ui.AstBarChart;
import org.swelement.ui.AstBoxPlotChart;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCalendarHeatmap;
import org.swelement.ui.AstCandlestickChart;
import org.swelement.ui.AstChart;
import org.swelement.ui.AstFunnel;
import org.swelement.ui.AstGauge;
import org.swelement.ui.AstHeatmap;
import org.swelement.ui.AstLineChart;
import org.swelement.ui.AstPieChart;
import org.swelement.ui.AstRadarChart;
import org.swelement.ui.AstSankey;
import org.swelement.ui.AstScatterChart;
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstStatistic;
import org.swelement.ui.AstSwitch;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTreemap;
import org.swelement.ui.AstWaterfallChart;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 数据可视化 V4 统一 Demo：菜单栏导航 + CardLayout 每图一页。
 * JMenuBar 分类菜单（基础图表 / 极坐标 / 分布统计 / 热力日历 / 集成展示），
 * 内容区 CardLayout：每页 CENTER 大展示位（首选 860×520）+ SOUTH 该图专属开关行
 * （无开关图页居中留白）。页注册表 {@code LinkedHashMap<String, PageSpec>}
 * （label 显示名 + menuGroup 分类菜单 + builder）为菜单分组/菜单项/显示名与自检的
 * 唯一共源——buildMenuBar 遍历注册表按 menuGroup 分组生成，次序即注册表插入序；
 * 菜单栏最右另有独立「导出」菜单（导出当前页为 PNG，V7 T2——Demo 层演示，
 * 文件对话框无法 headless，不进 selfCheck）；
 * selfCheck 遍历注册表逐页离屏渲染，明 / 暗主题两轮（替代原硬编码 check 列表，
 * 覆盖为原列表的超集）。
 * 页清单：bar / line / pie / radar / gauge / scatter（brush 框选开关 + 命中数回显）/
 * funnel / candle（K 线：dataZoom + 涨跌配色切换）/ waterfall（增量瀑布：末项合计柱）/
 * box（箱线：五数 + 异常点）/ heatmap / calendar / stats（迷你图 + Statistic + 表格趋势列
 * 合页）/ radar12（12 维目检页）/ treemap（两层树下钻 + drillUp 按钮）/ sankey（能量流三列）
 * ——新页在注册表注册即同时进菜单与自检。
 * 开关用 {@link AstSwitch} + {@code addItemListener}（AstCheckbox 无 addActionListener）。
 *
 * 自检：java -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
 */
public class AstChartDemo {

    // ==================== 页注册表（菜单与自检共源） ====================

    /** 页描述：菜单显示名 + 所属分类菜单 + 页 builder——菜单与自检共源的唯一结构。 */
    private static final class PageSpec {
        final String label;
        final String menuGroup;
        final Supplier<JComponent> supplier;
        PageSpec(String label, String menuGroup, Supplier<JComponent> supplier) {
            this.label = label;
            this.menuGroup = menuGroup;
            this.supplier = supplier;
        }
    }

    /** 页注册表：key → 页描述。菜单分组/菜单项/显示名与 selfCheck 全部从本表派生，T9 扩新页只改本表。 */
    private static final Map<String, PageSpec> PAGES = new LinkedHashMap<String, PageSpec>();

    /** 页内图表大展示位首选尺寸。 */
    private static final Dimension PAGE_CHART_SIZE = new Dimension(860, 520);

    /** 自检离屏渲染一页所用尺寸。 */
    private static final Dimension CHECK_PAGE_SIZE = new Dimension(900, 620);

    /** 当前显示页 key（导出默认文件名用）：初始值 = 注册表首页，菜单项切页时同步更新。 */
    private static String currentPage;

    // ==================== 分类菜单名常量（V5 T2） ====================

    /**
     * 五个分类菜单名常量：注册表 menuGroup 字段的唯一合法取值
     * （selfCheck 校验注册表值 ∈ 五常量，防手滑写错分组名令菜单多出新组）。
     */
    static final String MENU_BASIC = "基础图表";
    static final String MENU_POLAR = "极坐标";
    static final String MENU_STAT = "分布统计";
    static final String MENU_HEAT = "热力日历";
    static final String MENU_INTEGRATED = "集成展示";

    static {
        PAGES.put("bar", new PageSpec("柱状图（分组 / 堆叠）", MENU_BASIC, AstChartDemo::barPage));
        PAGES.put("line", new PageSpec("折线图（平滑 / 面积）", MENU_BASIC, AstChartDemo::linePage));
        PAGES.put("multiline", new PageSpec("折线图（多系列对比 / 点位辅助线）", MENU_BASIC, AstChartDemo::multiLinePage));
        PAGES.put("pie", new PageSpec("饼图 / 环形图", MENU_BASIC, AstChartDemo::piePage));
        PAGES.put("pieSmall", new PageSpec("饼图（多小扇区 / 标签防重叠）", MENU_BASIC, AstChartDemo::pieSmallPage));
        PAGES.put("radar", new PageSpec("雷达图", MENU_POLAR, AstChartDemo::radarPage));
        PAGES.put("gauge", new PageSpec("仪表盘", MENU_POLAR, AstChartDemo::gaugePage));
        PAGES.put("scatter", new PageSpec("散点图 / 气泡图", MENU_STAT, AstChartDemo::scatterPage));
        PAGES.put("funnel", new PageSpec("转化漏斗", MENU_STAT, AstChartDemo::funnelPage));
        PAGES.put("candle", new PageSpec("K 线图（涨跌 / dataZoom）", MENU_STAT, AstChartDemo::candlePage));
        PAGES.put("waterfall", new PageSpec("瀑布图（增量 / 合计）", MENU_STAT, AstChartDemo::waterfallPage));
        PAGES.put("box", new PageSpec("箱线图（五数 / 异常点）", MENU_STAT, AstChartDemo::boxPage));
        PAGES.put("heatmap", new PageSpec("访问热力图", MENU_HEAT, AstChartDemo::heatmapPage));
        PAGES.put("calendar", new PageSpec("日历热力图", MENU_HEAT, AstChartDemo::calendarPage));
        PAGES.put("stats", new PageSpec("统计总览（迷你图 · 指标 · 趋势表）", MENU_INTEGRATED, AstChartDemo::statsPage));
        PAGES.put("radar12", new PageSpec("12 维雷达目检", MENU_INTEGRATED, AstChartDemo::radar12Page));
        PAGES.put("treemap", new PageSpec("矩形树图（点击下钻）", MENU_INTEGRATED, AstChartDemo::treemapPage));
        PAGES.put("sankey", new PageSpec("桑基图（能量流）", MENU_INTEGRATED, AstChartDemo::sankeyPage));
    }

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstChart Demo — 数据可视化 V4");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 内容区：CardLayout，每页一图（注册表顺序即默认次序，首页 bar）
        final JPanel cards = new JPanel(new CardLayout());
        for (Map.Entry<String, PageSpec> e : PAGES.entrySet())
            cards.add(e.getValue().supplier.get(), e.getKey());

        // 当前页初始 = 注册表首页（不硬编码 key，注册表扩页/调序即自动跟随）
        currentPage = PAGES.keySet().iterator().next();

        f.setJMenuBar(buildMenuBar(cards));
        f.setContentPane(cards);
        f.setSize(960, 720);
        f.setMinimumSize(new Dimension(880, 640));
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    /** 分类菜单：遍历注册表按 menuGroup 分组生成（分组次序与组内条目序 = 注册表插入序）。 */
    private static JMenuBar buildMenuBar(final JPanel cards) {
        JMenuBar mb = new JMenuBar();
        Map<String, JMenu> groups = new LinkedHashMap<String, JMenu>();
        for (Map.Entry<String, PageSpec> e : PAGES.entrySet()) {
            JMenu m = groups.get(e.getValue().menuGroup);
            if (m == null) {
                m = new JMenu(e.getValue().menuGroup);
                groups.put(e.getValue().menuGroup, m);
                mb.add(m);
            }
            final String key = e.getKey();
            JMenuItem item = new JMenuItem(e.getValue().label);
            item.addActionListener(a -> {
                ((CardLayout) cards.getLayout()).show(cards, key);
                currentPage = key;   // 记录当前页：导出默认文件名取此 key
            });
            m.add(item);
        }
        // 菜单栏最右独立「导出」菜单（V7 T2）：导出当前页为 PNG——Demo 层演示，不进 selfCheck
        JMenu export = new JMenu("导出");
        JMenuItem exportItem = new JMenuItem("导出当前页为 PNG…");
        exportItem.addActionListener(a -> exportCurrentPage(cards));
        export.add(exportItem);
        mb.add(export);
        return mb;
    }

    /**
     * 导出当前显示页为 PNG（V7 T2）：导出对象 = cards 面板（整页含开关行，ChartExportUtil
     * 接受任一 JComponent），scale = 2 高分辨率导出，背景 null = 当前主题 fillBlank。
     * JFileChooser 默认文件名 = 当前页 key + ".png"；用户取消静默返回；
     * IOException → JOptionPane 错误提示；成功 → JOptionPane 提示导出路径。
     * ActionListener 回调在 EDT 上执行，满足 ChartExportUtil 的 EDT 线程约定。
     */
    private static void exportCurrentPage(JComponent cards) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(currentPage + ".png"));
        if (chooser.showSaveDialog(cards) != JFileChooser.APPROVE_OPTION) return;   // 用户取消：静默
        try {
            File out = ChartExportUtil.writePNG(cards, chooser.getSelectedFile(), 2, null);
            JOptionPane.showMessageDialog(cards, "已导出：" + out.getAbsolutePath(),
                    "导出成功", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(cards, "导出失败：" + String.valueOf(ex.getMessage()),
                    "导出错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ==================== 页 builder（注册表值；菜单展示与自检渲染同源） ====================

    private static JComponent barPage() {
        AstBarChart bar = buildBar();
        bar.setTitle("月度收支");
        final AstSwitch stacked = new AstSwitch();
        // 选中/取消都触发 ItemEvent：统一读 isSelected() 应用，保证开/关双向生效
        stacked.addItemListener(e -> bar.setStacked(stacked.isSelected()));
        return page(pageSize(bar), row(new JLabel("堆叠"), stacked));
    }

    private static JComponent linePage() {
        AstLineChart line = buildLine();
        line.setTitle("季度趋势");
        final AstSwitch smooth = new AstSwitch();
        smooth.addItemListener(e -> line.setSmooth(smooth.isSelected()));
        final AstSwitch area = new AstSwitch();
        area.addItemListener(e -> line.setArea(area.isSelected()));
        return page(pageSize(line), row(new JLabel("平滑"), smooth, new JLabel("面积"), area));
    }

    /** 多系列折线演示（用户需求「多折线演示」）：3 系列 × 12 月销量对比，
     *  悬停可看点位辅助线（crosshair）与跟随 tooltip 联动效果。 */
    private static JComponent multiLinePage() {
        ChartData d = new ChartData(java.util.Arrays.asList(
                "1月", "2月", "3月", "4月", "5月", "6月",
                "7月", "8月", "9月", "10月", "11月", "12月"));
        d.addSeries(new Series("北京", 82d, 78d, 90d, 86d, 95d, 102d,
                118d, 112d, 96d, 88d, 92d, 108d));
        d.addSeries(new Series("上海", 70d, 74d, 68d, 82d, 88d, 94d,
                105d, 99d, 108d, 96d, 84d, 90d));
        d.addSeries(new Series("广州", 55d, 60d, 64d, 58d, 72d, 80d,
                86d, 92d, 84d, 76d, 68d, 74d));
        AstLineChart line = new AstLineChart(d);
        line.setTitle("2025 年城市月度销量对比（吨）");
        line.setSize(520, 360);
        line.setPreferredSize(new Dimension(520, 360));
        JLabel hint = new JLabel("悬停数据点：十字辅助线定位当前查看的点位，提示框跟随鼠标平滑移动");
        hint.setFont(hint.getFont().deriveFont(12f));
        return page(pageSize(line), row(hint));
    }

    private static JComponent piePage() {
        AstPieChart pie = buildPie();
        pie.setTitle("流量来源");
        pie.setLabelEnabled(true);      // V3：引导线标签（沿用窗口示例设置）
        pie.setLabelLineLength(14);
        final AstSwitch donut = new AstSwitch();
        donut.addItemListener(e -> pie.setDonut(donut.isSelected()));
        // 图例竖排（用户需求）：标签过长或图例项多时逐项下行更易读
        final AstSwitch vLegend = new AstSwitch();
        vLegend.addItemListener(e -> pie.setLegendVertical(vLegend.isSelected()));
        return page(pageSize(pie), row(new JLabel("环形"), donut, new JLabel("图例竖排"), vLegend));
    }

    /** 多小扇区演示（用户需求）：多个相邻小占比扇区，目检引导线标签经 compressByY
     *  同侧压缩后是否重叠；图例竖排配合 9 项长名称。 */
    private static JComponent pieSmallPage() {
        ChartData d = new ChartData(java.util.Arrays.asList(
                "搜索引擎", "直接访问", "外部链接", "社交媒体", "广告投放",
                "邮件推广", "联盟广告", "视频号", "线下扫码"));
        d.addSeries(new Series("访问量", 30d, 22d, 12d, 9d, 8d, 7d, 6d, 4d, 2d));
        AstPieChart pie = new AstPieChart(d);
        pie.setTitle("流量渠道构成（多小扇区）");
        pie.setLabelEnabled(true);
        pie.setLabelLineLength(18);
        pie.setLegendVertical(true); // 竖排图例：9 项逐行下行
        pie.setSize(520, 400);
        pie.setPreferredSize(new Dimension(520, 400));
        JLabel hint = new JLabel("相邻小扇区标签同侧自动压缩（最小间距 = 行高），不应重叠");
        hint.setFont(hint.getFont().deriveFont(12f));
        return page(pageSize(pie), row(hint));
    }

    private static JComponent radarPage() {
        AstRadarChart radar = buildRadar();
        radar.setTitle("能力雷达");
        return page(pageSize(radar), null);
    }

    private static JComponent gaugePage() { return page(pageSize(buildGauge()), null); }

    private static JComponent scatterPage() {
        AstScatterChart scatter = buildScatter();
        scatter.setTitle("销售分布");
        scatter.setAxisLabels("广告投入", "销量");
        // 框选刷选开关（V5 T9）：AstSwitch 接 setBrushEnabled，BrushListener 回调
        // 把命中数量刷到 JLabel——Demo 演示 brushSelected/brushCleared 回调接线
        final JLabel brushInfo = new JLabel("框选关");
        final AstSwitch brush = new AstSwitch();
        brush.addItemListener(e -> {
            scatter.setBrushEnabled(brush.isSelected());
            brushInfo.setText(brush.isSelected() ? "拖拽绘图区选择数据点" : "框选关");
        });
        scatter.addBrushListener(new AstChart.BrushListener() {
            public void brushSelected(List<Integer> indices, List<double[]> points) {
                brushInfo.setText("框选：选中 " + indices.size() + " 个点");
            }
            public void brushCleared() { brushInfo.setText("框选：选区已清除"); }
        });
        return page(pageSize(scatter), row(new JLabel("框选"), brush, brushInfo));
    }

    private static JComponent funnelPage() { return page(titledCell("转化漏斗", pageSize(buildFunnel())), null); }

    private static JComponent candlePage() {
        AstCandlestickChart candle = buildCandle();
        candle.setTitle("近 12 日 K 线（滑块缩放）");
        final AstSwitch intl = new AstSwitch();
        // 选中/取消都触发 ItemEvent：统一读 isSelected() 应用（bar 页堆叠开关先例），开/关双向生效
        intl.addItemListener(e -> candle.setColorMode(
                intl.isSelected() ? ColorMode.INTERNATIONAL : ColorMode.CHINA));
        return page(pageSize(candle), row(new JLabel("国际配色"), intl));
    }

    private static JComponent waterfallPage() {
        AstWaterfallChart waterfall = buildWaterfall();
        waterfall.setTitle("月度收支增量");
        return page(pageSize(waterfall), null);
    }

    private static JComponent boxPage() {
        AstBoxPlotChart box = buildBox();
        box.setTitle("三组评分分布");
        return page(pageSize(box), null);
    }

    private static JComponent heatmapPage() {
        AstHeatmap heatmap = buildHeatmap();
        // 「对数色标」开关（V6）：AstSwitch 热切换 ColorScale——开 = LogColorScale
        // （色端点保持 blueGreenRed 同款色对，右偏数据低值区获更多色阶分辨率），关 = 线性预设。
        // 选中/取消都触发 ItemEvent：统一读 isSelected() 应用（bar 页堆叠开关先例），开/关双向生效
        final AstSwitch logScale = new AstSwitch();
        logScale.addItemListener(e -> heatmap.setColorScale(logScale.isSelected()
                ? new LogColorScale(new Color(0x409EFF), new Color(0xF56C6C))
                : LinearColorScale.blueGreenRed()));
        return page(titledCell("访问热力", pageSize(heatmap)), row(new JLabel("对数色标"), logScale));
    }

    private static JComponent calendarPage() { return page(titledCell("近 8 周活跃", pageSize(buildCalendar())), null); }

    private static JComponent statsPage() { return page(pageSize(buildStats()), null); }

    private static JComponent radar12Page() {
        return page(titledCell("12 维雷达（12 类目 × 1 系列）", pageSize(buildRadar12())), null);
    }

    /** 矩形树图页（V5 T9）：两层树样本 + 下钻提示 +「返回上一级」按钮（drillUp API 演示）。 */
    private static JComponent treemapPage() {
        AstTreemap treemap = buildTreemap();
        JLabel hint = new JLabel("点击矩形下钻，drillUp 返回");
        AstButton up = new AstButton("返回上一级");
        up.addActionListener(e -> treemap.drillUp());
        return page(titledCell("渠道分布（两层树）", pageSize(treemap)),
                row(new JLabel("操作："), up, hint));
    }

    private static JComponent sankeyPage() {
        return page(titledCell("能量流（电源 → 电网 → 用途）", pageSize(buildSankey())), null);
    }

    /** 每页结构：CENTER 大展示位（首选 860×520）+ SOUTH 该图开关行；无开关 → 图表按首选尺寸居中留白。 */
    private static JComponent page(JComponent center, JPanel toggles) {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        if (toggles != null) {
            p.add(center, BorderLayout.CENTER);
            p.add(toggles, BorderLayout.SOUTH);
        } else {
            // 无约束 GridBagLayout：子组件按首选尺寸居中，四周留白
            JPanel centerAlign = new JPanel(new GridBagLayout());
            centerAlign.add(center);
            p.add(centerAlign, BorderLayout.CENTER);
        }
        return p;
    }

    /** 图表设为页大展示位首选尺寸（860×520）。 */
    private static JComponent pageSize(JComponent c) {
        c.setPreferredSize(PAGE_CHART_SIZE);
        return c;
    }

    // ==================== buildX 工厂（原样本数据保留；页面与自检共用） ====================

    private static AstBarChart buildBar() {
        ChartData d = new ChartData(java.util.Arrays.asList("一", "二", "三"));
        d.addSeries(new Series("A", 10d, 30d, 20d));
        d.addSeries(new Series("B", 15d, 10d, 25d));
        AstBarChart c = new AstBarChart(d);
        c.setSize(320, 240);
        return c;
    }

    private static AstLineChart buildLine() {
        ChartData d = new ChartData(java.util.Arrays.asList("一", "二", "三"));
        d.addSeries(new Series("A", 5d, 12d, 8d));
        AstLineChart c = new AstLineChart(d);
        c.setSize(320, 240);
        return c;
    }

    private static AstPieChart buildPie() {
        ChartData d = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
        d.addSeries(new Series("V", 40d, 30d, 30d));
        AstPieChart c = new AstPieChart(d);
        c.setSize(320, 240);
        return c;
    }

    private static AstRadarChart buildRadar() {
        ChartData d = new ChartData(java.util.Arrays.asList("产品", "价格", "服务", "速度"));
        d.addSeries(new Series("A", 90d, 75d, 85d, 80d));
        d.addSeries(new Series("B", 78d, 88d, 70d, 92d));
        AstRadarChart c = new AstRadarChart(d);
        c.setMax(100);
        c.setSize(320, 240);
        return c;
    }

    private static AstScatterChart buildScatter() {
        XYChartData d = new XYChartData();
        d.addXYSeries(new XYSeries("A", new double[]{10, 20}, new double[]{25, 40}, new double[]{40, 15}));
        d.addXYSeries(new XYSeries("B", new double[]{15, 30, 6}, new double[]{35, 10, 3}, new double[]{28, 18, 8}));
        AstScatterChart c = new AstScatterChart(d);
        c.setBubbleEnabled(true);
        c.setSize(320, 240);
        return c;
    }

    private static AstGauge buildGauge() {
        AstGauge g = new AstGauge(72, 0, 100);
        g.setLabel("完成率");
        g.setSize(180, 150);
        return g;
    }

    private static AstFunnel buildFunnel() {
        ChartData d = new ChartData(java.util.Arrays.asList("访问", "咨询", "成交"));
        d.addSeries(new Series("转化", 100d, 60d, 30d));
        AstFunnel c = new AstFunnel(d);
        c.setSize(320, 240);
        return c;
    }

    /** 12 根构造烛（阴阳混合），开 dataZoom 展示缩放滑块。 */
    private static AstCandlestickChart buildCandle() {
        CandleData d = new CandleData(java.util.Arrays.asList(
                "1日", "2日", "3日", "4日", "5日", "6日",
                "7日", "8日", "9日", "10日", "11日", "12日"));
        d.addAll(java.util.Arrays.asList(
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
        c.setSize(320, 240);
        return c;
    }

    /** 月度收支增量样本（正负混合）：120+80−40+60 = 220，末项标记合计柱。 */
    private static AstWaterfallChart buildWaterfall() {
        ChartData d = new ChartData(java.util.Arrays.asList("薪资", "副业", "房租", "日用", "结余"));
        d.addSeries(new Series("收支", 120d, 80d, -40d, 60d, 220d));
        AstWaterfallChart c = new AstWaterfallChart(d);
        c.setTotalItem(4);
        c.setSize(320, 240);
        return c;
    }

    /** 3 类目五数 + 各 1-2 异常点（异常点在须线之外，验证空心圆绘制）。 */
    private static AstBoxPlotChart buildBox() {
        BoxPlotData d = new BoxPlotData();
        d.add("甲组", 60, 70, 78, 85, 95);
        d.addOutlier("甲组", 52);
        d.addOutlier("甲组", 102);
        d.add("乙组", 55, 65, 72, 80, 88);
        d.addOutlier("乙组", 45);
        d.add("丙组", 62, 71, 76, 83, 92);
        d.addOutlier("丙组", 99);
        AstBoxPlotChart c = new AstBoxPlotChart(d);
        c.setSize(320, 240);
        return c;
    }

    private static AstHeatmap buildHeatmap() {
        HeatmapData d = new HeatmapData(
                java.util.Arrays.asList("一", "二", "三"),
                java.util.Arrays.asList("A", "B", "C", "D"),
                new double[][]{{5d, 12d, 8d, 3d}, {9d, Double.NaN, 14d, 6d}, {2d, 7d, 11d, 16d}});
        AstHeatmap c = new AstHeatmap(d, LinearColorScale.blueGreenRed());
        c.setSize(320, 240);
        return c;
    }

    private static AstCalendarHeatmap buildCalendar() {
        CalendarHeatmapData d = new CalendarHeatmapData();
        LocalDate today = LocalDate.now();
        for (int i = 55; i >= 0; i--) {   // 近 8 周
            LocalDate day = today.minusDays(i);
            d.put(day, day.getDayOfWeek().getValue() >= 6 ? 0.5d : 2d + (i % 7) * 1.8d);
        }
        AstCalendarHeatmap c = new AstCalendarHeatmap(d, LinearColorScale.blueGreenRed());
        c.setSize(320, 120);
        return c;
    }

    private static AstRadarChart buildRadar12() {
        ChartData d = new ChartData(java.util.Arrays.asList(
                "攻", "防", "速", "巧", "体", "精", "命", "闪", "暴", "格", "愈", "抗"));
        d.addSeries(new Series("评估", 82d, 64d, 77d, 58d, 90d, 71d, 66d, 73d, 85d, 60d, 79d, 68d));
        AstRadarChart c = new AstRadarChart(d);
        c.setMax(100);
        c.setSize(440, 360); // 放大（用户需求）
        return c;
    }

    /** 两层树样本（V5 T9）：根 → 华东{3 叶}/华北{2 叶}/华南 叶——点击分组矩形可下钻。 */
    private static AstTreemap buildTreemap() {
        TreemapNode tree = TreemapNode.group("全渠道", java.util.Arrays.asList(
                TreemapNode.group("华东", java.util.Arrays.asList(
                        TreemapNode.leaf("上海", 60), TreemapNode.leaf("苏州", 25),
                        TreemapNode.leaf("杭州", 18))),
                TreemapNode.group("华北", java.util.Arrays.asList(
                        TreemapNode.leaf("北京", 45), TreemapNode.leaf("天津", 20))),
                TreemapNode.leaf("华南", 30)));
        AstTreemap c = new AstTreemap(tree);
        c.setSize(320, 240);
        return c;
    }

    /** 能量流三列样本（V5 T9）：源 2（火电/水电）→ 中 1（电网）→ 目标 2（工业/民用）。 */
    private static AstSankey buildSankey() {
        SankeyData d = new SankeyData();
        d.addNode("火电");
        d.addNode("水电");
        d.addNode("电网");
        d.addNode("工业");
        d.addNode("民用");
        d.addLink("火电", "电网", 60);
        d.addLink("水电", "电网", 40);
        d.addLink("电网", "工业", 55);
        d.addLink("电网", "民用", 45);
        AstSankey c = new AstSankey(d);
        c.setSize(320, 240);
        return c;
    }

    /** 统计集成页工厂：迷你图 + 三张 Statistic + AstTable 趋势列表格（原底部集成区合页）。 */
    private static JComponent buildStats() {
        AstSparkline spark = new AstSparkline(5, 8, 6, 11, 9, 14, 12, 17);
        spark.setPreferredSize(new Dimension(160, 32));

        JPanel stats = new JPanel(new GridLayout(1, 3, 12, 12));
        AstStatistic s1 = new AstStatistic("总销售额", 998123.45);
        s1.setDelta(12.3);
        s1.attachSparkline(new AstSparkline(3, 5, 4, 8, 7, 10, 12, 11, 15));
        AstStatistic s2 = new AstStatistic("订单量", 2841);
        s2.setDelta(-2.8);
        AstStatistic s3 = new AstStatistic("转化率", 3.6);
        stats.add(s1);
        stats.add(s2);
        stats.add(s3);

        // 表格趋势面板（T6 官方通道：趋势列值携带 double[]，renderer 内挂 AstSparkline）
        AstTable trendTable = new AstTable(new AstTable.Column[] {
                new AstTable.Column("名称", 120),
                new AstTable.Column("趋势", 140),
                new AstTable.Column("数值", 80, AstTable.Align.RIGHT),
        });
        trendTable.addRow("季度销售", new double[]{3, 5, 4, 8, 7, 10, 12, 11}, 128);
        trendTable.addRow("月度活跃", new double[]{8, 6, 9, 5, 11, 9, 13, 15}, 96);
        trendTable.setColumnRenderer("趋势", sparklineRenderer());

        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.add(row(new JLabel("迷你图："), spark), BorderLayout.NORTH);
        p.add(stats, BorderLayout.CENTER);
        JPanel trendPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        trendPanel.add(trendTable);
        p.add(trendPanel, BorderLayout.SOUTH);
        return p;
    }

    /** V3 新组件（漏斗/热力/日历）与 12 维雷达无内置标题：TitledBorder 外框包裹。 */
    private static JPanel titledCell(String title, JComponent c) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(2, 2, 2, 2)));
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    /** T6 官方示例写法：趋势列 renderer — 列值 double[] → 复用单个透明 AstSparkline。 */
    private static javax.swing.table.TableCellRenderer sparklineRenderer() {
        return new javax.swing.table.DefaultTableCellRenderer() {
            private final AstSparkline spark = new AstSparkline();
            { spark.setOpaque(false); }
            @Override
            public java.awt.Component getTableCellRendererComponent(javax.swing.JTable table,
                    Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                if (value instanceof double[]) spark.setValues((double[]) value);
                return spark;
            }
        };
    }

    private static JPanel row(Component... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        for (Component c : cs) p.add(c);
        return p;
    }

    // ==================== 联合自检 ====================

    private static void selfCheck() {
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            // ④（V5 T2）menuGroup 常量化：注册表分组值必须 ∈ 五常量（常量互异），
            // 防手滑写错分组名令菜单栏多出一个新组
            java.util.Set<String> legalGroups = new java.util.HashSet<String>(java.util.Arrays.asList(
                    MENU_BASIC, MENU_POLAR, MENU_STAT, MENU_HEAT, MENU_INTEGRATED));
            assert legalGroups.size() == 5 : "五分类菜单常量应互不相同";
            for (Map.Entry<String, PageSpec> e : PAGES.entrySet())
                assert legalGroups.contains(e.getValue().menuGroup)
                        : "menuGroup 应 ∈ 五常量, got " + e.getValue().menuGroup;
            // 遍历注册表：逐页取 builder 组件离屏渲染（非空像素 + 不抛异常），菜单与自检同源于 PAGES
            for (Map.Entry<String, PageSpec> e : PAGES.entrySet())
                checkPage(e.getKey(), e.getValue().supplier);
            // 深色主题全页渲染（动画已禁用 → ThemeManager.setCurrent 同步生效），
            // 覆盖原 AstBarChart-dark / AstRadarChart-dark 两项并扩为全部页
            String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                for (Map.Entry<String, PageSpec> e : PAGES.entrySet())
                    checkPage(e.getKey() + "-dark", e.getValue().supplier);
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(saved);
            }
            assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved) : "主题现场应恢复";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstChartDemo self-check OK (" + (PAGES.size() * 2) + " checks = "
                + PAGES.size() + " pages x light/dark)");
    }

    /** 离屏渲染一页：按页尺寸递归布局后走 check()（同 AstTable T6 教训：无布局则子组件绘制为空）。 */
    private static void checkPage(String name, Supplier<JComponent> page) {
        JComponent c = page.get();
        c.setSize(CHECK_PAGE_SIZE);
        layoutDeep(c);
        check(name, c);
    }

    private static void check(String name, JComponent c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        int colored = 0;
        for (int y = 0; y < bi.getHeight(); y += 2)
            for (int x = 0; x < bi.getWidth(); x += 2)
                if ((bi.getRGB(x, y) >>> 24) != 0) colored++;
        assert colored > 20 : name + " 应渲染出内容, colored=" + colored;
        System.out.println("  " + name + " OK (colored=" + colored + ")");
    }

    /** 离屏渲染前递归布局（同 AstTable selfCheck 的 layoutDeep）。 */
    private static void layoutDeep(Container c) {
        c.doLayout();
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component ch = c.getComponent(i);
            if (ch instanceof Container) layoutDeep((Container) ch);
        }
    }
}
