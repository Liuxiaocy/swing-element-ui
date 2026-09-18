package org.swelement.demo;

import org.swelement.chart.CalendarHeatmapData;
import org.swelement.chart.ChartData;
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.chart.Series;
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;
import org.swelement.ui.AstBarChart;
import org.swelement.ui.AstCalendarHeatmap;
import org.swelement.ui.AstFunnel;
import org.swelement.ui.AstGauge;
import org.swelement.ui.AstHeatmap;
import org.swelement.ui.AstLineChart;
import org.swelement.ui.AstPieChart;
import org.swelement.ui.AstRadarChart;
import org.swelement.ui.AstScatterChart;
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstStatistic;
import org.swelement.ui.AstSwitch;
import org.swelement.ui.AstTable;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.LocalDate;

/**
 * 数据可视化 V3 统一 Demo：三行九图 — 柱状（分组/堆叠）、折线（平滑/面积）、
 * 饼图/环形（V1 三格，引导线标签）+ 雷达、散点/气泡、仪表盘（V2 三格）+
 * 漏斗、热力图、日历热力图（V3 第三行）；
 * 底部为迷你图行、12 维雷达目检面板、三张 Statistic 与 AstTable 表格趋势面板
 * （趋势列 sparkline renderer）。
 * 开关用 {@link AstSwitch} + {@code addItemListener}（AstCheckbox 无addActionListener）。
 *
 * 自检：java -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
 */
public class AstChartDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstChart Demo — 数据可视化 V3");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // ---- 第一行（V1 三格，带开关）----
        ChartData barData = new ChartData(java.util.Arrays.asList("一月", "二月", "三月", "四月"));
        barData.addSeries(new Series("收入", 120d, 200d, 150d, 180d));
        barData.addSeries(new Series("支出", 90d, 130d, 110d, 95d));
        final AstBarChart bar = new AstBarChart(barData);
        bar.setTitle("月度收支");
        final AstSwitch stacked = new AstSwitch();
        // 选中/取消都触发 ItemEvent：统一读 isSelected() 应用，保证开/关双向生效
        stacked.addItemListener(e -> bar.setStacked(stacked.isSelected()));

        ChartData lineData = new ChartData(java.util.Arrays.asList("Q1", "Q2", "Q3", "Q4"));
        lineData.addSeries(new Series("营收", 320d, 410d, 380d, 470d));
        lineData.addSeries(new Series("利润", 80d, 140d, 120d, 190d));
        final AstLineChart line = new AstLineChart(lineData);
        line.setTitle("季度趋势");
        final AstSwitch smooth = new AstSwitch();
        smooth.addItemListener(e -> line.setSmooth(smooth.isSelected()));
        final AstSwitch area = new AstSwitch();
        area.addItemListener(e -> line.setArea(area.isSelected()));

        ChartData pieData = new ChartData(java.util.Arrays.asList("直接访问", "邮件营销", "联盟广告", "搜索引擎"));
        pieData.addSeries(new Series("访问量", 335d, 310d, 234d, 400d));
        final AstPieChart pie = new AstPieChart(pieData);
        pie.setTitle("流量来源");
        pie.setLabelEnabled(true);      // V3：引导线标签
        pie.setLabelLineLength(14);
        final AstSwitch donut = new AstSwitch();
        donut.addItemListener(e -> pie.setDonut(donut.isSelected()));

        JPanel toggles1 = row(new JLabel("堆叠"), stacked);
        JPanel toggles2 = row(new JLabel("平滑"), smooth, new JLabel("面积"), area);
        JPanel toggles3 = row(new JLabel("环形"), donut);

        // ---- 第二行（V2 三格：雷达/散点/仪表盘，标题内置，仪表盘不套开关）----
        ChartData radarData = new ChartData(java.util.Arrays.asList("产品", "价格", "服务", "速度"));
        radarData.addSeries(new Series("我们", 90d, 75d, 85d, 80d));
        radarData.addSeries(new Series("竞品", 78d, 88d, 70d, 92d));
        AstRadarChart radar = new AstRadarChart(radarData);
        radar.setTitle("能力雷达");
        radar.setMax(100);

        XYChartData scatterData = new XYChartData();
        scatterData.addXYSeries(new XYSeries("系列A",
                new double[]{10, 20}, new double[]{25, 40}, new double[]{40, 15}));
        scatterData.addXYSeries(new XYSeries("系列B",
                new double[]{15, 30, 6}, new double[]{35, 10, 3}, new double[]{28, 18, 8}));
        AstScatterChart scatter = new AstScatterChart(scatterData);
        scatter.setTitle("销售分布");
        scatter.setAxisLabels("广告投入", "销量");
        scatter.setBubbleEnabled(true);

        AstGauge gauge = new AstGauge(72, 0, 100);
        gauge.setLabel("完成率");

        // ---- 第三行（V3 三格：漏斗/热力图/日历热力图，无内置标题 → TitledBorder 外框）----
        ChartData funnelData = new ChartData(java.util.Arrays.asList("访问", "咨询", "成交"));
        funnelData.addSeries(new Series("转化", 100d, 60d, 30d));
        AstFunnel funnel = new AstFunnel(funnelData);

        HeatmapData heatData = new HeatmapData(
                java.util.Arrays.asList("周一", "周三", "周五"),
                java.util.Arrays.asList("9点", "11点", "14点", "17点"),
                new double[][]{{5d, 12d, 8d, 3d}, {9d, Double.NaN, 14d, 6d}, {2d, 7d, 11d, 16d}});
        AstHeatmap heat = new AstHeatmap(heatData, LinearColorScale.blueGreenRed());

        CalendarHeatmapData calData = new CalendarHeatmapData();
        LocalDate today = LocalDate.now();
        for (int i = 55; i >= 0; i--) {   // 近 8 周（56 天）
            LocalDate d = today.minusDays(i);
            // 工作日活跃随周内变化，周末低值 → 目检可辨色阶梯度
            calData.put(d, d.getDayOfWeek().getValue() >= 6 ? 0.5d : 2d + (i % 7) * 1.8d);
        }
        AstCalendarHeatmap calendar = new AstCalendarHeatmap(calData, LinearColorScale.blueGreenRed());

        JPanel charts = new JPanel(new GridLayout(3, 3, 12, 12));
        charts.add(withToggles(bar, toggles1));
        charts.add(withToggles(line, toggles2));
        charts.add(withToggles(pie, toggles3));
        charts.add(radar);
        charts.add(scatter);
        charts.add(gauge);
        charts.add(titledCell("转化漏斗", funnel));
        charts.add(titledCell("访问热力", heat));
        charts.add(titledCell("近 8 周活跃", calendar));

        // ---- 12 维雷达（bottom 区独立行，供人工目检）----
        ChartData radar12Data = new ChartData(java.util.Arrays.asList(
                "攻击", "防御", "速度", "技巧", "体力", "精神",
                "命中", "闪避", "暴击", "格挡", "回复", "抗性"));
        radar12Data.addSeries(new Series("全域评估",
                82d, 64d, 77d, 58d, 90d, 71d, 66d, 73d, 85d, 60d, 79d, 68d));
        AstRadarChart radar12 = new AstRadarChart(radar12Data);
        radar12.setMax(100);
        radar12.setPreferredSize(new Dimension(460, 190));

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

        // ---- 表格趋势面板（T6 官方通道：趋势列值携带 double[]，renderer 内挂 AstSparkline）----
        AstTable trendTable = new AstTable(new AstTable.Column[] {
                new AstTable.Column("名称", 120),
                new AstTable.Column("趋势", 140),
                new AstTable.Column("数值", 80, AstTable.Align.RIGHT),
        });
        trendTable.addRow("季度销售", new double[]{3, 5, 4, 8, 7, 10, 12, 11}, 128);
        trendTable.addRow("月度活跃", new double[]{8, 6, 9, 5, 11, 9, 13, 15}, 96);
        trendTable.setColumnRenderer("趋势", sparklineRenderer());

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        root.add(charts, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        JPanel topBlock = new JPanel(new BorderLayout(0, 8));
        topBlock.add(row(new JLabel("迷你图："), spark), BorderLayout.NORTH);
        topBlock.add(row(new JLabel("12 维雷达（12 类目 × 1 系列）："), radar12), BorderLayout.SOUTH);
        bottom.add(topBlock, BorderLayout.NORTH);
        bottom.add(stats, BorderLayout.CENTER);
        JPanel trendPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        trendPanel.add(trendTable);
        bottom.add(trendPanel, BorderLayout.SOUTH);
        root.add(bottom, BorderLayout.SOUTH);

        f.setContentPane(root);
        // 三行九图（第三行≈240 高）+ 底部迷你图/12维雷达/统计/趋势表（≈500）+ 边距
        f.setSize(1180, 1320);
        f.setMinimumSize(new Dimension(980, 1180));
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    /** V3 新组件（漏斗/热力/日历）无内置标题：TitledBorder 外框包裹，与上两行内置标题视觉对齐。 */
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

    private static JPanel withToggles(JComponent chart, JPanel toggles) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.add(toggles, BorderLayout.NORTH);
        p.add(chart, BorderLayout.CENTER);
        return p;
    }

    // ==================== 联合自检 ====================

    private static void selfCheck() {
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            // 组件逐一离屏渲染：非空像素 + 不抛异常
            check("AstBarChart", buildBar());
            check("AstLineChart", buildLine());
            check("AstPieChart", buildPie());
            check("AstSparkline", spark());
            check("AstStatistic", statistic());
            // V2 新组件：雷达 / 散点（气泡开）/ 仪表盘 / AstTable+sparkline 趋势列
            check("AstRadarChart", buildRadar());
            check("AstScatterChart-bubble", buildScatter());
            check("AstGauge", buildGauge());
            check("AstTable-sparkline", trendTable());
            // V3 新组件：漏斗 / 热力图（含 NaN 空格）/ 日历热力图 / 12 维雷达
            check("AstFunnel", buildFunnel());
            check("AstHeatmap", buildHeatmap());
            check("AstCalendarHeatmap", buildCalendar());
            check("AstRadarChart-12dim", buildRadar12());
            // 深色主题渲染（动画已禁用 → ThemeManager.setCurrent 同步生效）
            String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                check("AstBarChart-dark", buildBar());
                check("AstRadarChart-dark", buildRadar());
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(saved);
            }
            assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved) : "主题现场应恢复";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstChartDemo self-check OK");
    }

    private static JComponent buildBar() {
        ChartData d = new ChartData(java.util.Arrays.asList("一", "二", "三"));
        d.addSeries(new Series("A", 10d, 30d, 20d));
        d.addSeries(new Series("B", 15d, 10d, 25d));
        AstBarChart c = new AstBarChart(d);
        c.setSize(320, 240);
        return c;
    }

    private static JComponent buildLine() {
        ChartData d = new ChartData(java.util.Arrays.asList("一", "二", "三"));
        d.addSeries(new Series("A", 5d, 12d, 8d));
        AstLineChart c = new AstLineChart(d);
        c.setSize(320, 240);
        return c;
    }

    private static JComponent buildPie() {
        ChartData d = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
        d.addSeries(new Series("V", 40d, 30d, 30d));
        AstPieChart c = new AstPieChart(d);
        c.setSize(320, 240);
        return c;
    }

    private static JComponent buildRadar() {
        ChartData d = new ChartData(java.util.Arrays.asList("产品", "价格", "服务", "速度"));
        d.addSeries(new Series("A", 90d, 75d, 85d, 80d));
        d.addSeries(new Series("B", 78d, 88d, 70d, 92d));
        AstRadarChart c = new AstRadarChart(d);
        c.setMax(100);
        c.setSize(320, 240);
        return c;
    }

    private static JComponent buildScatter() {
        XYChartData d = new XYChartData();
        d.addXYSeries(new XYSeries("A", new double[]{10, 20}, new double[]{25, 40}, new double[]{40, 15}));
        d.addXYSeries(new XYSeries("B", new double[]{15, 30, 6}, new double[]{35, 10, 3}, new double[]{28, 18, 8}));
        AstScatterChart c = new AstScatterChart(d);
        c.setBubbleEnabled(true);
        c.setSize(320, 240);
        return c;
    }

    private static JComponent buildGauge() {
        AstGauge g = new AstGauge(72, 0, 100);
        g.setLabel("完成率");
        g.setSize(180, 150);
        return g;
    }

    private static JComponent buildFunnel() {
        ChartData d = new ChartData(java.util.Arrays.asList("访问", "咨询", "成交"));
        d.addSeries(new Series("转化", 100d, 60d, 30d));
        AstFunnel c = new AstFunnel(d);
        c.setSize(320, 240);
        return c;
    }

    private static JComponent buildHeatmap() {
        HeatmapData d = new HeatmapData(
                java.util.Arrays.asList("一", "二", "三"),
                java.util.Arrays.asList("A", "B", "C", "D"),
                new double[][]{{5d, 12d, 8d, 3d}, {9d, Double.NaN, 14d, 6d}, {2d, 7d, 11d, 16d}});
        AstHeatmap c = new AstHeatmap(d, LinearColorScale.blueGreenRed());
        c.setSize(320, 240);
        return c;
    }

    private static JComponent buildCalendar() {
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

    private static JComponent buildRadar12() {
        ChartData d = new ChartData(java.util.Arrays.asList(
                "攻", "防", "速", "巧", "体", "精", "命", "闪", "暴", "格", "愈", "抗"));
        d.addSeries(new Series("评估", 82d, 64d, 77d, 58d, 90d, 71d, 66d, 73d, 85d, 60d, 79d, 68d));
        AstRadarChart c = new AstRadarChart(d);
        c.setMax(100);
        c.setSize(320, 240);
        return c;
    }

    private static JComponent trendTable() {
        AstTable t = new AstTable(new AstTable.Column[] {
                new AstTable.Column("名称", 120),
                new AstTable.Column("趋势", 140),
                new AstTable.Column("数值", 80, AstTable.Align.RIGHT),
        });
        t.addRow("季度销售", new double[]{3, 5, 4, 8, 7, 10, 12, 11}, 128);
        t.addRow("月度活跃", new double[]{8, 6, 9, 5, 11, 9, 13, 15}, 96);
        t.setColumnRenderer("趋势", sparklineRenderer());
        t.setSize(360, 130);
        layoutDeep(t);   // 递归布局：无布局时子组件无界，整表绘制为空（同 AstTable T6 教训）
        return t;
    }

    /** 离屏渲染前递归布局（同 AstTable selfCheck 的 layoutDeep）。 */
    private static void layoutDeep(Container c) {
        c.doLayout();
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component ch = c.getComponent(i);
            if (ch instanceof Container) layoutDeep((Container) ch);
        }
    }

    private static AstSparkline spark() {
        AstSparkline s = new AstSparkline(1, 3, 2, 5, 4, 6);
        s.setSize(120, 28);
        return s;
    }

    private static AstStatistic statistic() {
        AstStatistic s = new AstStatistic("示例指标", 1234.5);
        s.setDelta(5.2);
        s.setSize(200, 120);
        return s;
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
}
