package org.swelement.ui;

import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 子弹图（批三十三，第 20 图）——KPI 达成度的标准图式：每行一指标，定性区间带
 * （背景色阶）+ 实际值粗条（primary）+ 目标值竖线标记（danger）。制造场景：OEE /
 * 产出 / 直通率的目标对比——比仪表盘多「目标」维度、比柱状图省空间（一行一指标）。
 * 独立轻量组件（extends AstDisplayComponent，同 AstGauge 模式）：无系列/图例/tooltip。
 * <p>
 * <b>几何</b>：行高 44px；标签列固定 110px；数值文本右置（实际值 + 可选单位后缀）。
 * 区间带 = [min, b1, b2, …, max] 依次铺色（fillBlank 与 fillBase 交替——弱色阶不抢
 * 主条视线）；实际条自 min 起（量条语义，非增量条）；目标标记为 2px 竖线（danger）。
 * actual/target 域外钳制到 [min,max]（与 AstGauge 同口径）。
 * <p>
 * 用法：
 * <pre>
 *   AstBulletChart chart = new AstBulletChart(
 *           new AstBulletChart.BulletRow("OEE", 82.5, 85, 0, 100, 60, 80),
 *           new AstBulletChart.BulletRow("产出（件）", 1240, 1500, 0, 2000, 800, 1400));
 *   chart.setUnit("%");      // 仅 OEE 适用——单行场景建议后缀并入标签
 * </pre>
 * <p>
 * V1 边界：横向子弹（竖向不做）；无负值下限语义（min 可为负但条自 min 起——增量
 * 语义不做）；无 tooltip / 图例（轻量口径）。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstBulletChart extends AstDisplayComponent {

    /** 行高（px）。 */
    static final int ROW_H = 44;
    /** 标签列宽（px）。 */
    static final int LABEL_W = 110;
    /** 实际条厚度（px）。 */
    static final int BAR_H = 14;
    /** 目标标记线宽（px）。 */
    static final int TARGET_W = 2;
    /** 数值文本列宽预留（px）。 */
    static final int VALUE_W = 86;

    /** 单行指标 schema。 */
    public static final class BulletRow {
        /** 标签（必填）。 */
        private final String label;
        /** 实际值（渲染时钳制到 [min,max]）。 */
        private final double actual;
        /** 目标值（渲染时钳制）。 */
        private final double target;
        /** 量程下限。 */
        private final double min;
        /** 量程上限。 */
        private final double max;
        /** 区间带分界（升序，均在 (min,max) 内）。 */
        private final double[] rangeBreaks;

        /**
         * 构造单行指标。
         *
         * @param label       标签，null/空白抛 IllegalArgumentException
         * @param actual      实际值
         * @param target      目标值
         * @param min         量程下限
         * @param max         量程上限（须 &gt; min）
         * @param rangeBreaks 区间带分界（升序且均在开区间 (min,max) 内；可空 = 单带）
         * @throws IllegalArgumentException min ≥ max / 分界非升序或越域
         */
        public BulletRow(String label, double actual, double target,
                double min, double max, double... rangeBreaks) {
            if (label == null || label.trim().isEmpty()) {
                throw new IllegalArgumentException("label must not be null or empty");
            }
            if (min >= max) {
                throw new IllegalArgumentException("min must be < max: " + min + " >= " + max);
            }
            double[] breaks = rangeBreaks == null ? new double[0] : rangeBreaks.clone();
            for (int i = 0; i < breaks.length; i++) {
                if (breaks[i] <= min || breaks[i] >= max) {
                    throw new IllegalArgumentException("range break must be inside (min,max): "
                            + breaks[i] + " not in (" + min + "," + max + ")");
                }
                if (i > 0 && breaks[i] <= breaks[i - 1]) {
                    throw new IllegalArgumentException("range breaks must be ascending: "
                            + breaks[i - 1] + " -> " + breaks[i]);
                }
            }
            this.label = label;
            this.actual = actual;
            this.target = target;
            this.min = min;
            this.max = max;
            this.rangeBreaks = breaks;
        }

        /** @return 标签 */
        public String getLabel() { return label; }
        /** @return 实际值（原值，未钳制） */
        public double getActual() { return actual; }
        /** @return 目标值（原值） */
        public double getTarget() { return target; }
        /** @return 量程下限 */
        public double getMin() { return min; }
        /** @return 量程上限 */
        public double getMax() { return max; }
        /** @return 区间带分界（升序；可能空数组） */
        public double[] getRangeBreaks() { return rangeBreaks.clone(); }
    }

    /** 行数据（数据源）。 */
    private final List<BulletRow> rows = new ArrayList<BulletRow>();
    /** 数值单位后缀（可空）。 */
    private String unit = "";

    /**
     * 构造子弹图（≥1 行）。
     *
     * @param rows 行，null 数组 / 空数组 / 含 null 元素抛 IllegalArgumentException
     */
    public AstBulletChart(BulletRow... rows) {
        try {
            setRows(rows);   // 校验在 setRows 里：构造期抛出要先摘监听
        } catch (RuntimeException e) {
            throw failConstruction(e);
        }
    }

    /**
     * 全量写入行（重建重绘）。
     *
     * @param newRows 行（≥1，元素非 null）
     * @return this（链式）
     */
    public AstBulletChart setRows(BulletRow... newRows) {
        if (newRows == null || newRows.length == 0) {
            throw new IllegalArgumentException("rows must not be null or empty");
        }
        for (BulletRow r : newRows) {
            if (r == null) throw new IllegalArgumentException("row must not be null");
        }
        rows.clear();
        rows.addAll(Arrays.asList(newRows));
        revalidate();
        repaint();
        return this;
    }

    /** @return 行数 */
    public int getRowCount() { return rows.size(); }

    /**
     * 取行。
     *
     * @param i 下标
     * @return 行；越界 IndexOutOfBoundsException
     */
    public BulletRow getRow(int i) { return rows.get(i); }

    /**
     * 数值单位后缀（如 "%"——拼在行尾数值后）。
     *
     * @param u 后缀，null 归一空串
     */
    public void setUnit(String u) {
        this.unit = u == null ? "" : u;
        repaint();
    }

    /** @return 单位后缀（"" = 无） */
    public String getUnit() { return unit; }

    // ==================== 几何（包私有供自检） ====================

    /** 轨道区横向范围 [x0, x1)（标签列与数值列之间）。 */
    int trackStartX() { return LABEL_W; }

    int trackEndX(int width) { return width - VALUE_W; }

    /** 值 → 轨道 x 坐标（钳制 + 线性映射）。 */
    int xOf(double v, BulletRow r, int width) {
        double clamped = Math.max(r.min, Math.min(r.max, v));
        double frac = (clamped - r.min) / (r.max - r.min);
        return trackStartX() + (int) Math.round(frac * (trackEndX(width) - trackStartX()));
    }

    /** 行 i 的实际条竖向中心。 */
    int rowCenterY(int i) { return i * ROW_H + ROW_H / 2; }

    /** 首选尺寸：宽 460 × 高 行数×44 + 8 边距。 */
    @Override
    public Dimension getPreferredSize() {
        return new Dimension(460, rows.size() * ROW_H + 8);
    }

    // ==================== 绘制 ====================

    /** 绘制：逐行 [标签 | 区间带 + 实际条 + 目标线 | 数值]。 */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            org.swelement.core.theme.Theme t = theme();
            Color[] bandFills = {t.getFillBlank(), t.getFillBase()};
            int x0 = trackStartX(), x1 = trackEndX(w);
            for (int i = 0; i < rows.size(); i++) {
                BulletRow r = rows.get(i);
                int cy = rowCenterY(i);
                // 标签（textPrimary；超宽省略号截断）
                g2.setFont(t.getFontBase());
                FontMetrics fm = g2.getFontMetrics();
                String label = r.getLabel();
                if (fm.stringWidth(label) > LABEL_W - 8) {
                    while (label.length() > 1 && fm.stringWidth(label + "…") > LABEL_W - 8) {
                        label = label.substring(0, label.length() - 1);
                    }
                    label = label + "…";
                }
                g2.setColor(t.getTextPrimary());
                g2.drawString(label, 2, cy + fm.getAscent() / 2 - 1);
                // 区间带（fillBlank/fillBase 交替——弱色阶）
                double[] edges = new double[r.rangeBreaks.length + 2];
                edges[0] = r.min;
                System.arraycopy(r.rangeBreaks, 0, edges, 1, r.rangeBreaks.length);
                edges[edges.length - 1] = r.max;
                int bandH = 22;
                for (int b = 0; b < edges.length - 1; b++) {
                    int bx0 = xOf(edges[b], r, w);
                    int bx1 = xOf(edges[b + 1], r, w);
                    g2.setColor(bandFills[b % 2]);
                    g2.fillRect(bx0, cy - bandH / 2, Math.max(1, bx1 - bx0), bandH);
                }
                // 实际条（primary，自 min 起）
                g2.setColor(t.getPrimary());
                g2.fillRect(x0, cy - BAR_H / 2, Math.max(1, xOf(r.actual, r, w) - x0), BAR_H);
                // 目标线（danger 2px 竖线，超出带高）
                int tx = xOf(r.target, r, w);
                g2.setColor(t.getDanger());
                g2.fillRect(tx - TARGET_W / 2, cy - bandH / 2 - 3, TARGET_W, bandH + 6);
                // 数值（textPrimary 等宽风格右对齐）
                String val = fmt(r.actual) + unit;
                g2.setColor(t.getTextPrimary());
                g2.drawString(val, x1 + VALUE_W - fm.stringWidth(val) - 2, cy + fm.getAscent() / 2 - 1);
                // 行分隔线（最后一行不画）
                if (i < rows.size() - 1) {
                    g2.setColor(t.getBorderBase());
                    g2.drawLine(2, (i + 1) * ROW_H, w - 2, (i + 1) * ROW_H);
                }
            }
        } finally {
            g2.dispose();
        }
    }

    /** 数值格式：整数无小数、非整数保留一位。 */
    static String fmt(double v) {
        if (v == Math.rint(v) && !Double.isInfinite(v)) {
            return String.valueOf((long) v);
        }
        return String.format(java.util.Locale.US, "%.1f", v);
    }

    // ==================== 自检 ====================

    /**
     * 自检（批三十三）：BulletRow IAE 家族（标签/min≥max/分界越域/分界非升序）/
     * setRows IAE / 钳制映射（xOf 域内外）/ 首选尺寸公式 / 双主题渲染烟雾
     * （区间带 + primary 实际条 + danger 目标线像素均存在且落位正确）。EDT 岛。
     */
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstBulletChart self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① BulletRow IAE ----
        threw = false;
        try { new BulletRow(null, 1, 1, 0, 10); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 标签应 IAE";
        threw = false;
        try { new BulletRow(" ", 1, 1, 0, 10); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空白标签应 IAE";
        threw = false;
        try { new BulletRow("x", 1, 1, 10, 10); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "min == max 应 IAE";
        threw = false;
        try { new BulletRow("x", 1, 1, 10, 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "min > max 应 IAE";
        threw = false;
        try { new BulletRow("x", 1, 1, 0, 10, 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "分界 == min 应 IAE";
        threw = false;
        try { new BulletRow("x", 1, 1, 0, 10, 10); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "分界 == max 应 IAE";
        threw = false;
        try { new BulletRow("x", 1, 1, 0, 10, 3, 3); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "分界非升序应 IAE";

        // ---- ② setRows IAE + 行访问 ----
        threw = false;
        try { new AstBulletChart(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空行集应 IAE";
        AstBulletChart chart = new AstBulletChart(
                new BulletRow("OEE", 82.5, 85, 0, 100, 60, 80));
        threw = false;
        try { chart.setRows(new BulletRow("x", 0, 0, 0, 1), null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "含 null 行应 IAE";
        chart.setRows(
                new BulletRow("OEE", 82.5, 85, 0, 100, 60, 80),
                new BulletRow("产出", 1240, 1500, 0, 2000, 800, 1400));
        assert chart.getRowCount() == 2 && "OEE".equals(chart.getRow(0).getLabel()) : "行访问";
        threw = false;
        try { chart.getRow(2); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "行越界 IOOBE";
        chart.setUnit("%");
        assert "%".equals(chart.getUnit()) : "单位后缀";
        chart.setUnit(null);
        assert "".equals(chart.getUnit()) : "null 单位归一空串";

        // ---- ③ 钳制映射 ----
        BulletRow r = chart.getRow(0);
        int width = 460;
        assert chart.xOf(0, r, width) == chart.trackStartX() : "min 端起 x0";
        assert chart.xOf(100, r, width) == chart.trackEndX(width) : "max 端到 x1";
        assert chart.xOf(-50, r, width) == chart.trackStartX() : "域外下钳";
        assert chart.xOf(150, r, width) == chart.trackEndX(width) : "域外上钳";
        int mid = chart.xOf(50, r, width);
        int expectMid = (chart.trackStartX() + chart.trackEndX(width)) / 2;
        assert Math.abs(mid - expectMid) <= 1 : "中点线性映射";
        assert chart.rowCenterY(0) == ROW_H / 2 && chart.rowCenterY(1) == ROW_H + ROW_H / 2 : "行中心";

        // ---- ④ 首选尺寸 ----
        Dimension pref = chart.getPreferredSize();
        assert pref.width == 460 && pref.height == 2 * ROW_H + 8
                : "首选尺寸公式, got " + pref;

        // ---- ⑤ 数值格式 ----
        assert "82.5".equals(fmt(82.5)) && "1240".equals(fmt(1240.0)) && "0".equals(fmt(0.0)) : "数值格式";

        // ---- ⑥ 双主题渲染烟雾：带/条/目标线像素存在且落位 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstBulletChart probe = new AstBulletChart(
                        new BulletRow("OEE", 80, 90, 0, 100, 60));
                probe.setSize(probe.getPreferredSize());
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        probe.getWidth(), probe.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = bi.createGraphics();
                try { probe.paint(g); } finally { g.dispose(); }
                org.swelement.core.theme.Theme t =
                        org.swelement.core.theme.ThemeManager.getCurrent();
                int barPx = 0, targetPx = 0;
                int cy = probe.rowCenterY(0);
                for (int x = probe.trackStartX(); x < probe.trackEndX(probe.getWidth()); x++) {
                    int px = bi.getRGB(x, cy);
                    if (near(px, t.getPrimary())) barPx++;
                    if (near(px, t.getDanger())) targetPx++;
                }
                assert barPx > 100 : tn + " 实际条像素, got " + barPx;
                assert targetPx >= TARGET_W && targetPx <= TARGET_W + 2
                        : tn + " 目标线像素宽度, got " + targetPx;
                // 目标线 x 落位（±1px）
                int tx = probe.xOf(90, probe.getRow(0), probe.getWidth());
                assert near(bi.getRGB(tx, cy), t.getDanger())
                        || near(bi.getRGB(tx - 1, cy), t.getDanger())
                        || near(bi.getRGB(tx + 1, cy), t.getDanger())
                        : tn + " 目标线 x 落位";
                // 区间带存在（带区上下沿有非透明像素）
                int bandPx = 0;
                for (int x = probe.trackStartX(); x < probe.trackEndX(probe.getWidth()); x += 2) {
                    if (((bi.getRGB(x, cy - 10) >>> 24) & 0xFF) > 0) bandPx++;
                }
                assert bandPx > 30 : tn + " 区间带像素, got " + bandPx;
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "自检应恢复主题现场";
    }

    /** 像素近似色判定（±14）。 */
    private static boolean near(int px, Color c) {
        return Math.abs(((px >> 16) & 0xFF) - c.getRed()) < 14
                && Math.abs(((px >> 8) & 0xFF) - c.getGreen()) < 14
                && Math.abs((px & 0xFF) - c.getBlue()) < 14
                && ((px >>> 24) & 0xFF) > 200;
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstBulletChart(new BulletRow("SELF", 50, 60, 0, 100)).selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：画布。
     * 图形近似件直挂 AstDisplayComponent（不挂 AstChart），基类声明不覆盖，须各自声明。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.CANVAS;
    }
}
