package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;

/**
 * 迷你图（设计文档 §8.4）：无轴无标签的微图表，尺寸跟随组件。
 * LINE（默认，淡面积）/ BAR 两型；颜色默认跟随主题 primary（显式 setColor 优先）。
 * 动画：值变更 400ms tween（可中断续接）；入场不单独做（嵌入表格场景频繁重建，无意义）。
 * 设计目标场景：AstTable 单元格、AstStatistic 底部（嵌入机制实现期核对，spec §13）。
 */
public class AstSparkline extends AstDisplayComponent {

    /** 迷你图类型。 */
    public enum SparklineType { LINE, BAR }

    /** 线宽（px，主题不管的图形量）。 */
    private static final int LINE_W = 2;
    /** 绘制内缩（px），防 AA 裁边。 */
    private static final int INSET = 2;
    /** 面积填充 alpha。 */
    private static final float AREA_ALPHA = 0.15f;
    /** 折线描边（LINE_W / 圆帽圆角）——常量静态共享（原每帧 new）。 */
    private static final BasicStroke LINE_STROKE = new BasicStroke(
            LINE_W, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    private double[] values = new double[0];
    private double[] tweenFrom;
    private SparklineType type = SparklineType.LINE;
    private Color color; // null = 主题 primary

    /** 滚动窗口上限（appendValue 超窗滑出；默认 200）。 */
    private int maxPoints = 200;

    /**
     * 构造迷你图：注册 tween 过渡通道并装载初始值序列。
     *
     * @param values 初始值序列（null/空 = 空态不绘制）
     */
    public AstSparkline(double... values) {
        anim.register("tween", theme().getAnimSlow(), Easing::easeInOut);
        setValues(values);
    }

    /**
     * 替换值序列：以当前显示值（可能处于上次 tween 中点）为新起点启动过渡，保证
     * 续接连续。
     *
     * @param values 新值序列（null 视为空数组）
     */
    public void setValues(double... values) {
        if (values != null && values.length > 0) {   // 非有限值跳过（2026-10-05 审查修复：单 NaN 毒化 min/max 整图塌斑）
            java.util.List<Double> finite = new java.util.ArrayList<Double>(values.length);
            for (double v : values) if (!Double.isNaN(v) && !Double.isInfinite(v)) finite.add(v);
            values = finite.isEmpty() ? new double[0] : new double[finite.size()];
            for (int i = 0; i < finite.size(); i++) values[i] = finite.get(i);
        }
        // 当前显示值（可能处于上次 tween 中点）作为新起点，保证续接连续
        this.tweenFrom = displayed();
        this.values = values == null ? new double[0] : Arrays.copyOf(values, values.length);
        anim.go("tween", 0f, 1f);
        repaint();
    }

    /**
     * 值序列副本（内部数组防御性拷贝，调用方改写不影响组件）。
     */
    public double[] getValues() { return Arrays.copyOf(values, values.length); }

    /**
     * 追加单值（W7 批次 B·实时数据流；实时滚动窗口：超 {@link #setMaxPoints} 滑出首部；
     * 不启 tween 通道——滚动本身即连续性，插值反致整线抖动）。非有限值跳过（setValues 同口径）。
     *
     * @param v 新值（NaN/±∞ 跳过不追加）
     */
    public void appendValue(double v) {
        if (!Double.isNaN(v) && !Double.isInfinite(v)) {   // 非有限值跳过（setValues 同口径）
            double[] next = new double[values.length >= maxPoints ? maxPoints : values.length + 1];
            int src = values.length >= maxPoints ? 1 : 0;   // 超窗丢首部
            System.arraycopy(values, src, next, 0, next.length - 1);
            next[next.length - 1] = v;
            this.tweenFrom = null;   // 关键：清插值起点——displayed() 直读 values，无 tween 通道
            this.values = next;
            repaint();
        }
    }

    /**
     * 设置滚动窗口上限（appendValue 超窗滑出；默认 200）。现有超窗部分即刻滑出（保尾部）。
     *
     * @param n 窗口上限（≥1）
     * @throws IllegalArgumentException n &lt; 1
     */
    public void setMaxPoints(int n) {
        if (n < 1) throw new IllegalArgumentException("maxPoints must be >= 1: " + n);
        this.maxPoints = n;
        // 现有超窗部分即刻滑出
        if (values.length > maxPoints) {
            this.tweenFrom = null;
            this.values = Arrays.copyOfRange(values, values.length - maxPoints, values.length);
            repaint();
        }
    }

    /** 当前滚动窗口上限（默认 200）。 */
    public int getMaxPoints() { return maxPoints; }

    /**
     * 设置绘制形态（折线/柱状）并重绘。
     *
     * @param t 新形态（null 抛 IAE）
     * @throws IllegalArgumentException t 为 null
     */
    public void setType(SparklineType t) {
        if (t == null) throw new IllegalArgumentException("type cannot be null");
        type = t;
        repaint();
    }

    /**
     * 当前绘制形态。
     */
    public SparklineType getType() { return type; }

    /** null = 跟随主题 primary。 */
    public void setColor(Color c) {
        color = c;
        repaint();
    }

    /**
     * 显式线条/柱色（null = 跟随主题 primary）。
     */
    public Color getColor() { return color; }

    private Color effectiveColor() {
        return color != null ? color : theme().getPrimary();
    }

    /** 当前显示值（tween 插值后）。 */
    private double[] displayed() {
        float p = anim.getProgress("tween");
        double[] out = new double[values.length];
        for (int i = 0; i < values.length; i++) {
            double v = values[i];
            if (p < 1f && tweenFrom != null && i < tweenFrom.length) v = tweenFrom[i] + (v - tweenFrom[i]) * p;
            out[i] = v;
        }
        return out;
    }

    /** 自检辅助：当前显示值（displayed() 直读/插值语义探针——无 tween 通道断言用）。 */
    double[] displayedForTest() { return displayed(); }

    /**
     * 固定首选尺寸 80×24。
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(80, 24); }

    /**
     * 自绘迷你图：值序列按 [min,max] 归一（全等值设防 ±1），LINE 形态画折线、
     * BAR 形态画自零基线起算的迷你柱，tween 过渡期间插值显示。
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            double[] vals = displayed();
            if (vals.length == 0) return;
            double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
            for (double v : vals) { min = Math.min(min, v); max = Math.max(max, v); }
            if (max - min < 1e-12) { min -= 1d; max += 1d; }
            Color c = effectiveColor();
            if (type == SparklineType.BAR) {
                int n = vals.length;
                double slot = (double) (w - INSET * 2) / n;
                int barW = Math.max(1, (int) (slot * 0.7));
                int zeroY = (int) (INSET + (h - INSET * 2) * (max / (max - min)));
                for (int i = 0; i < n; i++) {
                    int x = INSET + (int) (i * slot + (slot - barW) / 2);
                    int yv = INSET + (int) ((h - INSET * 2) * (1 - (vals[i] - min) / (max - min)));
                    int top = Math.min(zeroY, yv);
                    int bh = Math.max(1, Math.abs(yv - zeroY));
                    g2.setColor(c);
                    g2.fillRect(x, top, barW, bh);
                }
            } else {
                double spanX = w - INSET * 2;
                double spanY = h - INSET * 2;
                Path2D.Float path = new Path2D.Float();
                for (int i = 0; i < vals.length; i++) {
                    double x = INSET + (vals.length == 1 ? spanX / 2 : spanX * i / (vals.length - 1d));
                    double y = INSET + spanY * (1 - (vals[i] - min) / (max - min));
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                // 淡面积
                Path2D.Float fill = (Path2D.Float) path.clone();
                fill.lineTo(INSET + spanX, INSET + spanY);
                fill.lineTo(INSET, INSET + spanY);
                fill.closePath();
                g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(),
                        Math.round(AREA_ALPHA * 255f)));
                g2.fill(fill);
                g2.setColor(c);
                g2.setStroke(LINE_STROKE);
                g2.draw(path);
            }
        } finally {
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    /**
     * 断言自检：LINE/BAR 两形态有主题色像素、setValues 过渡直落终值、显式色优先于
     * 主题色等契约。
     */
    @Override
    protected void selfCheck() {
        AstSparkline sp = new AstSparkline(1, 3, 2, 5, 4);
        sp.setSize(80, 24);
        Color c = sp.effectiveColor();

        // ① LINE：有主题 primary 色像素
        BufferedImage img = render(sp);
        assert countColor(img, c) > 0 : "LINE 应有 primary 色像素";

        // ② BAR：同样有像素，且 setValues 触发过渡（禁用动画直接落终值）
        sp.setType(SparklineType.BAR);
        img = render(sp);
        assert countColor(img, c) > 0 : "BAR 应有 primary 色像素";
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            sp.setValues(5, 5, 5);
            assert sp.getValues()[0] == 5d : "setValues 生效";
            img = render(sp);
            assert countColor(img, c) > 0 : "新值渲染不抛异常且有像素";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        // ③ 显式色优先于主题色
        Color custom = Color.MAGENTA;
        sp.setColor(custom);
        img = render(sp);
        assert countColor(img, custom) > 0 : "显式色应生效";

        // ④ 空值安全 + setType(null) 抛异常
        new AstSparkline().setSize(80, 24);
        render(new AstSparkline());
        boolean threw = false;
        try { sp.setType(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setType(null) 应抛异常";

        // ⑤ 增量口（W7 批次 B·实时数据流）：appendValue 尾部追加 + 超窗滑出 + 不启 tween
        //    通道（滚动即连续性——displayed() 直读 values）+ setMaxPoints IAE/即刻滑出。
        boolean prevW7 = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            AstSparkline ap = new AstSparkline(1, 3, 2);
            ap.appendValue(9.0);
            double[] vals = ap.getValues();
            assert vals.length == 4 && vals[vals.length - 1] == 9.0 : "尾部应为新值";
            assert !ap.anim.get("tween").isRunning() : "append 不得启动 tween 通道";
            assert java.util.Arrays.equals(ap.displayedForTest(), vals)
                    : "append 后显示值应直读 values（无插值起点）";
            // 非有限值跳过（setValues 同口径）
            ap.appendValue(Double.NaN);
            ap.appendValue(Double.POSITIVE_INFINITY);
            assert ap.getValues().length == 4 : "NaN/∞ 应跳过不追加";
            // 千次 append 循环钉（W8-T1 ③，Wave7 验收收窄）：独立实例置于单次边界断言之前——
            //    窗口不变式恒成立（每次 append 后 length 恒 = min(已入窗数, maxPoints)）+
            //    滑出正确（千次后窗口恰为第 951..1000 次入窗值：首值=第 951 次 i%7、末值=
            //    第 1000 次 i%7）。判别变异（保封顶撤滑出 src=0）在此钉的窗口内容断言先红，
            //    不被后置单次边界断言抢跑。
            AstSparkline loopNail = new AstSparkline();
            loopNail.setMaxPoints(50);
            for (int i = 0; i < 1000; i++) {
                loopNail.appendValue(i % 7);
                assert loopNail.getValues().length == Math.min(i + 1, 50)
                        : "千次循环窗口不变式恒成立（min(已入窗,50)）: i=" + i
                          + " got " + loopNail.getValues().length;
            }
            double[] looped = loopNail.getValues();
            double[] expectWin = new double[50];
            for (int j = 0; j < 50; j++) expectWin[j] = (950 + j) % 7;
            assert java.util.Arrays.equals(looped, expectWin)
                    : "千次 append 后窗口应恰为第 951..1000 次入窗值, got "
                      + java.util.Arrays.toString(looped);
            assert looped[looped.length - 1] == 999 % 7 : "末值应为最后一次 append（999%7）";
            assert looped[0] == 950 % 7 : "首值应为第 951 次入窗值（950%7，滑出正确）";

            // 超窗滑出：预填 maxPoints 个再 append → length 恒 maxPoints、首部滑出
            double[] fill = new double[200];
            for (int i = 0; i < 200; i++) fill[i] = i;
            AstSparkline ap2 = new AstSparkline(fill);
            ap2.appendValue(999);
            double[] w2 = ap2.getValues();
            assert w2.length == 200 : "超窗应滑出（length 恒 maxPoints=200）, got " + w2.length;
            assert w2[0] == 1d && w2[199] == 999d : "首部应滑出、尾部为新值";
            // setMaxPoints：<1 IAE；即刻滑出保尾部
            threw = false;
            try { ap2.setMaxPoints(0); } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("maxPoints must be >= 1");
            }
            assert threw : "setMaxPoints(0) 应抛 IAE";
            ap2.setMaxPoints(50);
            double[] w3 = ap2.getValues();
            assert w3.length == 50 && w3[49] == 999d : "setMaxPoints 即刻滑出应保尾部 50";

            // 无 tween 钉（变异敏感形态）：tween 在途（开动画 setValues 刚重启、progress≈0、
            // tweenFrom=旧显示值非空）时 append——显示值应立即直读新 values；若未清 tweenFrom
            // 则显示值停在旧序列插值起点（红）
            org.swelement.core.Animator.setAnimationsEnabled(true);
            AstSparkline ap3 = new AstSparkline(1, 3, 2);
            ap3.setValues(4, 5, 6);   // tweenFrom={1,3,2}（非空）、tween 通道在途
            ap3.appendValue(7);
            double[] vals3 = ap3.getValues();
            assert vals3.length == 4 && vals3[3] == 7d : "在途 append 尾部应为新值";
            assert java.util.Arrays.equals(ap3.displayedForTest(), vals3)
                    : "tween 在途时 append 显示值也应直读 values（无 tween 通道参与）";
            render(ap3); // 在途 append 渲染不抛
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevW7);
        }

        System.out.println("AstSparkline self-check OK");
    }

    private static BufferedImage render(AstSparkline c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 40) return false; // 面积 alpha 低，放宽下限
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= 40 && Math.abs(g - c.getGreen()) <= 40
                && Math.abs(b - c.getBlue()) <= 40;
    }

    private int countColor(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                if (colorNear(img, x, y, c)) n++;
        return n;
    }

    /**
     * 自检入口：对示例序列执行 {@link #selfCheck}。
     */
    public static void main(String[] args) { new AstSparkline(1, 2, 3).selfCheck(); }
}
