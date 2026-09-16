package org.swelement.demo;

import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstBarChart;
import org.swelement.ui.AstLineChart;
import org.swelement.ui.AstPieChart;
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstStatistic;
import org.swelement.ui.AstSwitch;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * 数据可视化 V1 统一 Demo：柱状（分组/堆叠切换）、折线（平滑/面积切换）、
 * 饼图/环形、Sparkline、Statistic 五区。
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
        JFrame f = new JFrame("AstChart Demo — 数据可视化 V1");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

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
        final AstSwitch donut = new AstSwitch();
        donut.addItemListener(e -> pie.setDonut(donut.isSelected()));

        JPanel toggles1 = row(new JLabel("堆叠"), stacked);
        JPanel toggles2 = row(new JLabel("平滑"), smooth, new JLabel("面积"), area);
        JPanel toggles3 = row(new JLabel("环形"), donut);

        JPanel charts = new JPanel(new GridLayout(1, 3, 12, 12));
        charts.add(withToggles(bar, toggles1));
        charts.add(withToggles(line, toggles2));
        charts.add(withToggles(pie, toggles3));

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

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        root.add(charts, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.add(row(new JLabel("迷你图："), spark), BorderLayout.NORTH);
        bottom.add(stats, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);

        f.setContentPane(root);
        // 单行三图（约 320 高 + 开关行）+ 底部迷你图/统计区：620 高恰好，760 会纵向留白
        f.setSize(1180, 620);
        f.setMinimumSize(new Dimension(980, 520));
        f.setLocationRelativeTo(null);
        f.setVisible(true);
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
            // 五组件逐一离屏渲染：非空像素 + 不抛异常
            check("AstBarChart", buildBar());
            check("AstLineChart", buildLine());
            check("AstPieChart", buildPie());
            check("AstSparkline", spark());
            check("AstStatistic", statistic());
            // 深色主题渲染（动画已禁用 → ThemeManager.setCurrent 同步生效）
            String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                check("AstBarChart-dark", buildBar());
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
