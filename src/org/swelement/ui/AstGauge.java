package org.swelement.ui;

import org.swelement.chart.LinearScale;
import org.swelement.chart.PolarCoord;
import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.image.BufferedImage;
import java.util.Locale;

/**
 * 仪表盘（V2 spec §7）：240° 弧形色带（图表角 240°→480°，即左下 8 点钟 → 右下 4 点钟
 * 经顶部，值增大顺时针扫，ECharts 惯例；留底部 120° 开口放数值）+ 指针 + 中心当前值
 * 大数字 + 弧带刻度。
 * 默认三段语义色（success/warning/danger，阈值可配），setColor 切单色。
 * 独立轻量组件（extends AstDisplayComponent）：单值指标无系列/图例/tooltip。
 * 动画："count" 通道 400ms easeOut 滚动（同 AstStatistic 模式）；全局禁用直接落终值。
 * W15-T4：中心值格式化三件（{@link #setValueFormatter} 全责 / {@link #setUnit} /
 * {@link #setDecimals}）与尺寸口 {@link #setGaugeSize}（=写 preferredSize 客户属性；
 * getPreferredSize 尊重客户属性——坑②行为修正，未设置回退 200×180）。
 */
public class AstGauge extends AstDisplayComponent {

    /** 弧带起始图表角（度，12 点钟=0 顺时针）：240° = 左下 8 点钟方向（min 值端）。 */
    private static final float START_ANGLE = 240f;
    /** 弧带总扫角（度）：240°，留底部 120° 开口放数值。 */
    private static final float SWEEP_ANGLE = 240f;
    /** 弧带厚度（px，主题不管的图形量）。 */
    private static final int STROKE = 12;
    /** 刻度档数。 */
    private static final int TICK_COUNT = 5;
    /** 刻度线长度（径向=垂直于弧带；数字位于刻度线外端之外——参照 ECharts 仪表盘样式）。 */
    private static final int TICK_LEN = 8;
    /** 指针基座半宽（px）。 */
    private static final int NEEDLE_BASE = 5;
    // 常量描边静态共享（性能，2026-09-29：原弧带/基座描边各每帧 new BasicStroke）
    /** 弧带描边（STROKE / 平帽斜接）。 */
    private static final BasicStroke BAND_STROKE = new BasicStroke(
            STROKE, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL);
    /** 指针基座描边（1.5px）。 */
    private static final BasicStroke BASE_RING_STROKE = new BasicStroke(1.5f);

    private double min, max;
    private double value;
    private double displayed;
    /** 本次滚动起点（setValue 时的 displayed），先于 value 赋值。 */
    private double tweenFromValue;
    private double warn, danger;
    private Color singleColor;
    private String label;
    /**
     * 中心值文案格式化覆盖（W15-T4；null = 内建格式）。设置后<b>全责</b>——
     * {@link #setDecimals}/{@link #setUnit} 不参与（javadoc 落定）。
     */
    private java.util.function.DoubleFunction<String> valueFormatter;
    /** 中心值单位后缀（W15-T4；null = 无）。追加在内建格式文案之后。 */
    private String unit;
    /**
     * 中心值小数位数（W15-T4；-1 = auto 内建口径零变化，0..6 显式指定位数）。
     * 显式位数覆盖 auto 的「整数取整/一位小数」分支。
     */
    private int decimals = -1;
    /**
     * 刻度格式化串缓存（性能，2026-09-29）：刻度集是 (min,max) 的纯函数——首帧格式化
     * 一次，此后滚动动画逐帧复用（原每帧每刻度一遍 BigDecimal 链）。
     * min/max 仅在构造器与 {@link #setRange} 赋值（setThresholds 只改 warn/danger）；
     * setRange 负责把本缓存置空失效、下一帧按新量程重建——绘制期的「档数变化」守卫
     * 感知不到等档数的量程变更（如 0..100 → 100..200 同为 6 档），不能替代主动失效。
     */
    private String[] tickLabelCache;

    /**
     * 构造仪表盘：注册 count 滚动通道，warn/danger 阈值默认取量程的 60%/85%。
     *
     * @param value 初始值（域外将被钳制到 [min,max]）
     * @param min   量程下限
     * @param max   量程上限（必须 > min）
     * @throws IllegalArgumentException min ≥ max
     */
    public AstGauge(double value, double min, double max) {
        if (min >= max) throw failConstruction("min must be < max: " + min + " >= " + max);
        anim.register("count", theme().getAnimSlow(), Easing::easeOut);
        this.min = min;
        this.max = max;
        this.warn = min + (max - min) * 0.6d;
        this.danger = min + (max - min) * 0.85d;
        setValue(value);
    }

    /**
     * 设置目标值：域外钳制到 [min,max]，从当前显示值起启动 count 通道滚动插值
     * （禁动画时立即落终值）。
     *
     * @param v 新目标值
     */
    public void setValue(double v) {
        tweenFromValue = displayed;
        value = Math.max(min, Math.min(max, v));
        anim.go("count", 0f, 1f);
        updateDisplayed(); // 禁动画时 go 同步落 1，此处立即落终值；开动画时为起点值
        repaint();
    }

    private void updateDisplayed() {
        displayed = tweenFromValue + (value - tweenFromValue) * anim.getProgress("count");
    }

    /**
     * 目标值（钳制后；{@code setValue} 语义，非插值中的显示值）。
     */
    public double getValue() { return value; }

    /** 当前显示值（滚动插值后）。 */
    public double getDisplayed() { return displayed; }

    /**
     * 量程下限。
     */
    public double getMin() { return min; }

    /**
     * 量程上限。
     */
    public double getMax() { return max; }

    /**
     * 运行时改量程（W10-T2）。变更后：刻度标签缓存失效（下一帧按新量程重建）；
     * 当前值在新量程内保持不动，出界则钳制到新界（按 {@link #setValue} 语义从当前
     * 显示值滚动过去，禁动画时立即落终值）；repaint。
     * warn/danger 阈值不随量程联动（数据不动——需同步请另行 {@link #setThresholds}）。
     *
     * @param newMin 新量程下限
     * @param newMax 新量程上限（必须 &gt; newMin）
     * @throws IllegalArgumentException newMin ≥ newMax（与构造器同口径；抛出时量程不变）
     */
    public void setRange(double newMin, double newMax) {
        if (newMin >= newMax)
            throw new IllegalArgumentException("min must be < max: " + newMin + " >= " + newMax);
        this.min = newMin;
        this.max = newMax;
        tickLabelCache = null; // 失效：下一帧按新量程重建（见字段注释）
        if (value < newMin || value > newMax) setValue(value); // 出界钳制（复用 setValue 的滚动 + repaint）
        else repaint();
    }

    /** 分段阈值：绝对值，按 [min,max] 钳制后须 warn < danger（NaN 钳制不消解，须拒绝）。 */
    public void setThresholds(double warn, double danger) {
        double w = Math.max(min, Math.min(max, warn));
        double d = Math.max(min, Math.min(max, danger));
        if (Double.isNaN(w) || Double.isNaN(d) || w >= d)
            throw new IllegalArgumentException("warn must be < danger after clamp: " + w + " >= " + d);
        this.warn = w;
        this.danger = d;
        repaint();
    }

    /** null = 回三段语义色。 */
    public void setColor(Color c) {
        singleColor = c;
        repaint();
    }

    /**
     * 单色模式色（null = 三段语义色：success/warning/danger 按阈值分段）。
     */
    public Color getColor() { return singleColor; }

    /**
     * 设置中心下方标签文字（null = 不画）。
     */
    public void setLabel(String label) {
        this.label = label;
        repaint();
    }

    /**
     * 标签文字（可能为 null）。
     */
    public String getLabel() { return label; }

    // ==================== W15-T4：尺寸口与格式化三件 ====================

    /**
     * 设置中心值文案格式化函数（W15-T4）。入参为当前显示值（滚动插值中），返回的
     * 文案原样绘制在表盘中心；{@code null} = 清除覆盖，回落内建格式（auto 小数位 +
     * 可选单位）。<b>设置后 formatter 全责</b>——{@link #setDecimals(int)}/
     * {@link #setUnit(String)} 不参与（javadoc 落定）。
     *
     * @param f 格式化函数（null = 清除，回落内建格式）
     */
    public void setValueFormatter(java.util.function.DoubleFunction<String> f) {
        valueFormatter = f;
        repaint();
    }

    /**
     * 中心值文案格式化函数（null = 内建格式）。
     *
     * @return 格式化函数或 null
     */
    public java.util.function.DoubleFunction<String> getValueFormatter() { return valueFormatter; }

    /**
     * 设置中心值单位后缀（W15-T4；null = 清除）。追加在内建格式文案之后
     * （如 {@code "30 km"}）；formatter 显式在场时不参与。
     *
     * @param u 单位后缀（null = 清除）
     */
    public void setUnit(String u) {
        unit = u;
        repaint();
    }

    /**
     * 中心值单位后缀（null = 无）。
     *
     * @return 单位后缀或 null
     */
    public String getUnit() { return unit; }

    /**
     * 设置中心值小数位数（W15-T4）。显式位数（0~6）覆盖内建 auto 的
     * 「整数取整/一位小数」分支；{@code -1} = 显式回落 auto（内建口径，零变化）。
     * formatter 显式在场时不参与。
     *
     * @param d 小数位数（-1..6，越界抛 {@link IllegalArgumentException}）
     * @throws IllegalArgumentException d &lt; -1 或 d &gt; 6
     */
    public void setDecimals(int d) {
        if (d < -1 || d > 6)
            throw new IllegalArgumentException("decimals must be in [-1(auto), 6]: " + d);
        decimals = d;
        repaint();
    }

    /**
     * 中心值小数位数（-1 = auto 内建口径）。
     *
     * @return 小数位数
     */
    public int getDecimals() { return decimals; }

    /**
     * 表盘尺寸便捷口（W15-T4）：<b>等效 {@code setPreferredSize(new Dimension(w, h))}</b>——
     * 直写 preferredSize 客户属性（javadoc 落定）。坑②修正后 {@link #getPreferredSize()}
     * 尊重客户属性，本口即按给定尺寸生效；{@code setPreferredSize(null)} 可清除回落
     * 200×180 默认。w/h 必须均为正。
     *
     * @param w 首选宽（须 &gt; 0）
     * @param h 首选高（须 &gt; 0）
     * @throws IllegalArgumentException w ≤ 0 或 h ≤ 0
     */
    public void setGaugeSize(int w, int h) {
        if (w <= 0 || h <= 0)
            throw new IllegalArgumentException("gauge size must be positive: " + w + "x" + h);
        setPreferredSize(new Dimension(w, h));
    }

    /**
     * 首选尺寸（W15-T4 坑②行为修正）：显式 {@code setPreferredSize}/
     * {@link #setGaugeSize} 客户属性优先——原实现写死 200×180 使客户 setPreferredSize
     * 静默失效（W14 Carousel 同款行为修正）；未设置回退 200×180（容纳刻度线与外移
     * 刻度数字的既有默认，零变化）。
     */
    @Override
    public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        return new Dimension(200, 180); // 放大（用户需求）：容纳刻度线+外移数字
    }

    /**
     * 中心值文案单源（paint 与 selfCheck 共用）：formatter 全责优先；内建路径 =
     * 显式小数位（或 auto 内建口径）+ 可选单位后缀。
     *
     * @param v 当前显示值
     * @return 中心文案
     */
    private String centerText(double v) {
        if (valueFormatter != null) return valueFormatter.apply(v);
        String s = decimals >= 0
                ? String.format(Locale.CHINA, "%." + decimals + "f", v)
                : formatValue(v);
        if (unit != null) s += unit;
        return s;
    }

    /**
     * 自检探针（W15-T4）：中心值文案（paint 同源 {@link #centerText(double)}，
     * 以当前显示值取文）。包私有供 selfCheck 断言。
     *
     * @return 中心文案
     */
    String centerTextForTest() { return centerText(displayed); }

    /** 值 → 图表角（度）：min→240°，max→240°+240°=480°≡120°（值增大顺时针经顶部）。
     * ≥360° 保留原值不取模——PolarCoord.toCartesian 与 Arc2D 对角度均周期安全，
     * 取模反而引入浮点噪声。 */
    double angleOf(double v) {
        double frac = (v - min) / (max - min);
        return START_ANGLE + frac * SWEEP_ANGLE;
    }

    /**
     * 刻度/标签文字色：spec 指定 textSecondary，但 WCAG AA（≥4.5:1）为最高优先级——
     * element-light 的 #909399 对 fillBlank 仅 3.08:1，不达标时回退 textRegular（5.90:1）。
     * AstGauge 非 AstChart 子类，按 {@link AstStatistic#labelTextColor} 先例本地实现同一策略
     * （与 AstChart#axisTextColor 语义一致）。
     */
    private Color labelTextColor() {
        Color secondary = theme().getTextSecondary();
        return contrastRatio(secondary, theme().getFillBlank()) >= 4.5f
                ? secondary : theme().getTextRegular();
    }

    /**
     * 自绘仪表盘：上半 240° 弧形色带（单色或三段语义色）、径向刻度线 + 外侧刻度数字、
     * 值方向指针、中心数值（滚动插值中）与可选标签。
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            updateDisplayed();
            // 圆心 h/2+10、半径按高推导：色带只占上半 240°（8 点钟→4 点钟经顶部），
            // 下压的圆心让顶部弧带与底部数值/标签在 160×142 首选尺寸内都有留白
            int cx = w / 2, cy = h / 2 + 10;
            g2.setFont(theme().getFontCaption());
            FontMetrics fm = g2.getFontMetrics();
            // 半径预留 = 刻度线全长 + 间距 + 半个行高（参照 ECharts 仪表盘样式：径向刻度线
            // 垂直于弧带自外沿伸出，数字位于刻度线外端之外——预留不足则数字越出组件缘）
            int r = Math.min(w / 2, h / 2 + 10) - STROKE / 2 - 1 - TICK_LEN - gap4()
                    - fm.getAscent() / 2;
            // 色带：三段或单色。图表角 θ → Arc2D 数学角 = 90 − θ；值增方向为顺时针扫 → extent 取负
            float bandStart = START_ANGLE;
            float bandEnd = START_ANGLE + SWEEP_ANGLE; // = 480（≡120°，右下 4 点钟）
            if (singleColor != null) {
                paintBand(g2, cx, cy, r, bandStart, bandEnd, singleColor);
            } else {
                paintBand(g2, cx, cy, r, angleOf(min), angleOf(warn), theme().getSuccess());
                paintBand(g2, cx, cy, r, angleOf(warn), angleOf(danger), theme().getWarning());
                paintBand(g2, cx, cy, r, angleOf(danger), angleOf(max), theme().getDanger());
            }
            // 刻度：TICK_COUNT 档。径向刻度线自弧带外沿 +1 伸出 TICK_LEN（垂直于弧带），
            // 数字中心位于刻度线外端 + 间距 + 半行高（数字远离弧带，参照 ECharts 样式）。
            // 数字锚点钳制在组件内缘（用户反馈「20 的 2、80 的 0 被遮挡」：±72° 处
            // sin≈0.95，居中文字半宽越出组件左右缘被裁）
            double[] ticks = LinearScale.niceTicks(min, max, TICK_COUNT);
            if (tickLabelCache == null || tickLabelCache.length != ticks.length) {
                double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
                String[] labels = new String[ticks.length];
                for (int i = 0; i < ticks.length; i++) {
                    labels[i] = LinearScale.formatTick(ticks[i], step);
                }
                tickLabelCache = labels; // 量程不变期间一次格式化持续复用（setRange 置空失效）
            }
            g2.setColor(labelTextColor());
            int bandOuter = r + STROKE / 2;
            for (int i = 0; i < ticks.length; i++) {
                double t = ticks[i];
                // 刻度线：径向、垂直于弧带，自外沿 +1 伸出 TICK_LEN
                double[] t0 = PolarCoord.toCartesian(cx, cy, bandOuter + 1, angleOf(t));
                double[] t1 = PolarCoord.toCartesian(cx, cy, bandOuter + 1 + TICK_LEN, angleOf(t));
                g2.drawLine((int) Math.round(t0[0]), (int) Math.round(t0[1]),
                        (int) Math.round(t1[0]), (int) Math.round(t1[1]));
                double[] lp = PolarCoord.toCartesian(cx, cy,
                        bandOuter + 1 + TICK_LEN + gap4() + fm.getAscent() / 2.0, angleOf(t));
                String s = tickLabelCache[i];
                float lx = (float) (lp[0] - fm.stringWidth(s) / 2.0);
                float ly = (float) (lp[1] + fm.getAscent() / 2.0);
                lx = Math.max(2f, Math.min(lx, w - fm.stringWidth(s) - 2f));
                ly = Math.max(fm.getAscent(), Math.min(ly, h - 2f));
                g2.drawString(s, lx, ly);
            }
            // 指针：三角（尖端 r−10，基座 ±NEEDLE_BASE 垂直偏移），textSecondary 非文字豁免
            double theta = Math.toRadians(angleOf(displayed));
            double dx = Math.sin(theta), dy = -Math.cos(theta);
            double px = Math.cos(theta), py = Math.sin(theta);
            int tipR = r - 10;
            int[] xs = {(int) Math.round(cx + dx * tipR),
                    (int) Math.round(cx + px * NEEDLE_BASE),
                    (int) Math.round(cx - px * NEEDLE_BASE)};
            int[] ys = {(int) Math.round(cy + dy * tipR),
                    (int) Math.round(cy + py * NEEDLE_BASE),
                    (int) Math.round(cy - py * NEEDLE_BASE)};
            g2.setColor(theme().getTextSecondary());
            g2.fillPolygon(xs, ys, 3);
            // 基座圆钮（评审批 D）：6px 半径 textSecondary 填充 + fillBlank 1.5px 描边
            //（ECharts 惯例，指针不再像悬浮的针）
            g2.setColor(theme().getTextSecondary());
            g2.fillOval(cx - 6, cy - 6, 12, 12);
            g2.setColor(theme().getFillBlank());
            g2.setStroke(BASE_RING_STROKE);
            g2.drawOval(cx - 6, cy - 6, 12, 12);
            // 中心当前值 + 标签（评审批 D：基线偏移按 FontMetrics 派生 = 行高一半，
            // 原硬编码 cy+12 按实测度量写死、字号变化即错位）
            // W15-T4：文案单源 centerText——formatter 全责优先；内建 = 显式小数位（或
            // auto）+ 可选单位后缀
            String text = centerText(displayed);
            g2.setColor(theme().getTextPrimary());
            g2.setFont(theme().getFontTitle());
            FontMetrics big = g2.getFontMetrics();
            int valueTop = cy + valueTopOffset(big);
            g2.drawString(text, cx - big.stringWidth(text) / 2f, valueTop + big.getAscent());
            if (label != null && !label.isEmpty()) {
                g2.setColor(labelTextColor());
                g2.setFont(theme().getFontCaption());
                FontMetrics cap = g2.getFontMetrics();
                g2.drawString(label, cx - cap.stringWidth(label) / 2f,
                        valueTop + big.getHeight() + 2 + cap.getAscent());
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * 中心数值文本顶相对表盘中心的偏移：行高一半（评审批 D，FontMetrics 派生替代
     * 硬编码 12px，字号变化时随度量缩放）。包私有供 selfCheck 断言。
     */
    int valueTopOffset(FontMetrics big) { return Math.round(big.getHeight() * 0.5f); }

    /**
     * 自检探针（W10-T2）：当前刻度标签缓存（null = 尚未构建或已被 setRange 失效；
     * 只读勿改写）——setRange 缓存失效/重建的可观测口。包私有供 selfCheck 断言。
     */
    String[] tickLabelsForTest() { return tickLabelCache; }

    /** 一段弧带（chartStart < chartEnd，顺时针扫——与 angleOf 值增方向一致）。 */
    private void paintBand(Graphics2D g2, int cx, int cy, int r, double chartStart, double chartEnd, Color color) {
        float start = (float) (90 - chartStart);
        float extent = (float) -(chartEnd - chartStart);
        if (extent >= 0f || extent <= -360f) return;
        g2.setColor(color);
        g2.setStroke(BAND_STROKE);
        g2.draw(new Arc2D.Float(cx - r, cy - r, r * 2f, r * 2f, start, extent, Arc2D.OPEN));
    }

    private int gap4() { return theme().getSpaceXs(); } // 刻度与弧带间距（token 引用）

    private String formatValue(double v) {
        double range = max - min;
        if (range >= 1000 || (v == Math.floor(v) && !Double.isInfinite(v) && Math.abs(v) < 1e6
                && (max == Math.floor(max)))) {
            return String.format(Locale.CHINA, "%.0f", v);
        }
        return String.format(Locale.CHINA, "%.1f", v);
    }

    // ==================== 自检 ====================

    /**
     * 断言自检：角度数学（min→240°/max→480°/中值→360°）、三段色带弧带像素、指针
     * 像素、单色模式整带同色、滚动直落终值与域外钳制、阈值校验等契约。
     */
    @Override
    protected void selfCheck() {
        AstGauge gauge = new AstGauge(30, 0, 100);
        gauge.setSize(160, 130);
        assert gauge.getMin() == 0d && gauge.getMax() == 100d : "域读写";

        // ① 角度数学：min→240°（8 点钟）、max→480°（≡120°=4 点钟，保留原值比较）、
        // 中值→360°（≡0°=12 点钟）；angleOf 不取模（周期安全，见方法注释）
        assert Math.abs(gauge.angleOf(0) - 240d) < 1e-9 : "min → 240°";
        assert Math.abs(gauge.angleOf(100) - 480d) < 1e-9 : "max → 480°≡120°";
        assert Math.abs(gauge.angleOf(50) - 360d) < 1e-9 : "中值 → 360°≡0°";

        // ② 三段色带：v=30（success 段）在 angleOf(30)=312° 弧带上应为 success 色
        BufferedImage img = render(gauge);
        assert colorOnArc(img, gauge, 30d, theme().getSuccess()) : "success 段弧带应为 success 色";
        assert colorOnArc(img, gauge, 92d, theme().getDanger()) : "danger 段弧带应为 danger 色";

        // ③ 指针：值方向内侧应有 textSecondary 像素
        assert needlePixelPresent(img, gauge) : "值方向应有指针像素";

        // ④ 单色模式
        Color orange = Color.ORANGE;
        gauge.setColor(orange);
        img = render(gauge);
        assert colorOnArc(img, gauge, 30d, orange) && colorOnArc(img, gauge, 92d, orange)
                : "单色模式整条弧带应为该色";
        gauge.setColor(null);

        // ⑤ 滚动（禁动画直接落终值）+ 越界钳制
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            gauge.setValue(999);
            assert gauge.getValue() == 100d : "越界钳制到 max";
            assert gauge.getDisplayed() == 100d : "禁动画应立即落终值";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        // ⑥ 参数校验
        boolean threw = false;
        try { new AstGauge(0, 100, 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "min>=max 应抛异常";
        threw = false;
        try { gauge.setThresholds(90, 20); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "warn>=danger 应抛异常";
        threw = false;
        try { gauge.setThresholds(Double.NaN, 90); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "warn NaN 钳制后不应通过校验";

        // ⑦ 数值文字对比度
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "gauge 数值", 4.5f);

        // 评审批 D：数值基线 FontMetrics 派生（不再硬编码 12）
        {
            FontMetrics vm = getFontMetrics(theme().getFontTitle());
            assert valueTopOffset(vm) == Math.round(vm.getHeight() * 0.5f)
                    : "数值顶偏移应为行高一半, got " + valueTopOffset(vm);
            assert valueTopOffset(vm) != 12 || vm.getHeight() == 24
                    : "偏移应随字体度量缩放（非固定 12）";
        }

        // ⑧ V4 T1：刻度文字带应在弧带外（半径区间分离，常量推导）+ 300°方向附近刻度墨水采样
        {
            img = render(gauge); // 刷新 img（此前最后一次渲染为 ④ 的单色图）
            int cx8 = gauge.getWidth() / 2, cy8 = gauge.getHeight() / 2 + 10;
            FontMetrics fm8 = getFontMetrics(theme().getFontCaption());
            int r8 = Math.min(gauge.getWidth() / 2, gauge.getHeight() / 2 + 10)
                    - STROKE / 2 - 1 - TICK_LEN - gap4() - fm8.getAscent() / 2; // 与 paintComponent 同式
            int bandOuter = r8 + STROKE / 2; // 弧带外沿半径
            int tickCenter = r8 + STROKE / 2 + 1 + TICK_LEN + gap4() + fm8.getAscent() / 2; // 刻度文字中心半径
            // 刻度文字中心距弧带外沿 = 刻度线全长(1+TICK_LEN) + 间距 + 半行高
            //（文字位于径向刻度线外端之外，参照 ECharts 仪表盘样式）
            assert tickCenter - bandOuter >= 1 + TICK_LEN + gap4() + fm8.getAscent() / 2
                    : "刻度中心距弧带外沿应含刻度线全长+间距+半行高, got " + (tickCenter - bandOuter);
            // 288°方向（值 20 档，ticks=[0,20,40,60,80,100] 中最接近 brief 所述 300° 的实际刻度）
            // 刻度中心处应有刻度文字墨水（外移+半径预留后仍存在且可见）
            double[] tp = PolarCoord.toCartesian(cx8, cy8, tickCenter, gauge.angleOf(20d));
            boolean tickInk = false;
            for (int ddy = -3; ddy <= 3 && !tickInk; ddy++)
                for (int ddx = -3; ddx <= 3 && !tickInk; ddx++)
                    tickInk = colorNear(img, (int) Math.round(tp[0]) + ddx,
                            (int) Math.round(tp[1]) + ddy, labelTextColor(), 60);
            assert tickInk : "288°方向刻度中心应有刻度文字像素";
            // 像素级探针（判别性）：弧带外沿与刻度文字盒之间的空隙环带（半径 bandOuter+1..+2）
            // 在**相邻刻度中点角度**（240+24+48k = 264/312/360/408/456——距刻度线 ±0.9°、
            // 距文字角部可达区 ±3° 均 ≥15°，对两者均无歧义）不应有任何刻度墨水——
            // V4 T1 缺陷（文字盒径向内半侵入弧带）会在刻度自身角度附近漏墨，中点角度
            // 探针保留该判别力（几何不变式另由上方 tickCenter−bandOuter 断言守护）
            boolean leaked = false;
            for (int a = 264; a <= 456 && !leaked; a += 48) {
                for (int rr = bandOuter + 1; rr <= bandOuter + 2 && !leaked; rr++) {
                    double[] gp = PolarCoord.toCartesian(cx8, cy8, rr, a);
                    leaked = colorNear(img, (int) Math.round(gp[0]), (int) Math.round(gp[1]),
                            labelTextColor(), 60);
                }
            }
            assert !leaked : "弧带外沿空隙环带内不应有刻度文字墨水（外移生效）";
        }

        // ⑨（用户需求）刻度线：弧带外沿与数字之间的径向短线应有墨（探针 = 刻度角方向
        // 弧带外沿 +2 处，刻度线占 bandOuter+1..+4）
        {
            img = render(gauge);
            int cx9 = gauge.getWidth() / 2, cy9 = gauge.getHeight() / 2 + 10;
            FontMetrics fm9 = getFontMetrics(theme().getFontCaption());
            int r9 = Math.min(gauge.getWidth() / 2, gauge.getHeight() / 2 + 10)
                    - STROKE / 2 - gap4() - fm9.getAscent() / 2;
            int bandOuter9 = r9 + STROKE / 2;
            double[] tlp = PolarCoord.toCartesian(cx9, cy9, bandOuter9 + 2, gauge.angleOf(20d));
            boolean tickLineInk = false;
            for (int ddy = -2; ddy <= 2 && !tickLineInk; ddy++)
                for (int ddx = -2; ddx <= 2 && !tickLineInk; ddx++)
                    tickLineInk = colorNear(img, (int) Math.round(tlp[0]) + ddx,
                            (int) Math.round(tlp[1]) + ddy, labelTextColor(), 60);
            assert tickLineInk : "刻度角方向弧带外沿应有径向刻度线";
        }

        // ⑩（用户反馈）刻度数字钳制：组件最外 1 列（x=0/1/w−1）不得有任何刻度数字墨水
        // ——修复前 20/80 位于 ±72°（sin≈0.95），居中文字半宽越出左右缘（20 的 2、80 的 0 被裁）
        {
            int w10 = gauge.getWidth(), h10 = gauge.getHeight();
            boolean edgeInk = false;
            for (int y = 0; y < h10 && !edgeInk; y++)
                for (int x : new int[]{0, 1, w10 - 1}) {
                    edgeInk = colorNear(img, x, y, labelTextColor(), 60);
                    if (edgeInk) break;
                }
            assert !edgeInk : "组件最外缘不得有刻度数字墨水（钳制生效）";
        }

        // ⑪（W10-T2）setRange 运行时量程：读写 / 刻度缓存失效重建 / 值钳制 / 参数校验
        {
            AstGauge gr = new AstGauge(30, 0, 100);
            gr.setSize(160, 130);
            render(gr); // 首帧构建刻度缓存
            String[] cache0 = gr.tickLabelsForTest();
            assert cache0 != null && cache0.length == 6
                    && "0".equals(cache0[0]) && "100".equals(cache0[5])
                    : "前置：0..100 量程刻度缓存应为 0/20/…/100, got " + java.util.Arrays.toString(cache0);
            gr.setRange(100, 200);
            assert gr.getMin() == 100d && gr.getMax() == 200d : "setRange 后量程读回";
            // 失效：setRange 后缓存立即作废（下一帧按新量程重建）
            assert gr.tickLabelsForTest() == null : "setRange 后刻度缓存应失效";
            // 重建（判别性）：100..200 与旧 0..100 同为 6 档——绘制期的「档数变化」守卫
            // 感知不到本次量程变更，只有 setRange 主动失效才能换新标签
            render(gr);
            String[] cache1 = gr.tickLabelsForTest();
            assert cache1 != null && cache1.length == 6
                    && "100".equals(cache1[0]) && "200".equals(cache1[5])
                    : "setRange 后刻度缓存应按新量程重建为 100/120/…/200, got "
                      + java.util.Arrays.toString(cache1);
            // 值钳制：原值在新量程内不动；超新量程钳到新界（禁动画直落终值）
            boolean prevR = org.swelement.core.Animator.isAnimationsEnabled();
            try {
                org.swelement.core.Animator.setAnimationsEnabled(false);
                AstGauge gv = new AstGauge(80, 0, 100);
                gv.setRange(0, 200);
                assert gv.getMin() == 0d && gv.getMax() == 200d : "setRange(0,200) 量程读回";
                assert gv.getValue() == 80d : "原值在新量程内不应变动, got " + gv.getValue();
                gv.setValue(150);
                assert gv.getValue() == 150d && gv.getDisplayed() == 150d
                        : "新量程内 150 应原样保留（不按旧量程钳到 100）, got " + gv.getValue();
                gv.setRange(0, 40);
                assert gv.getValue() == 40d : "原值超新量程应钳到新 max, got " + gv.getValue();
                assert gv.getDisplayed() == 40d : "钳制后显示值应同步落终值, got " + gv.getDisplayed();
                gv.setRange(60, 90);
                assert gv.getValue() == 60d : "原值低于新量程应钳到新 min, got " + gv.getValue();
            } finally {
                org.swelement.core.Animator.setAnimationsEnabled(prevR);
            }
            // min ≥ max IAE（同构造器口径）；被拒调用不得改动既有量程
            boolean rangeThrew = false;
            try { gr.setRange(150, 150); } catch (IllegalArgumentException e) { rangeThrew = true; }
            assert rangeThrew : "setRange(min==max) 应抛异常";
            rangeThrew = false;
            try { gr.setRange(200, 100); } catch (IllegalArgumentException e) { rangeThrew = true; }
            assert rangeThrew : "setRange(min>max) 应抛异常";
            assert gr.getMin() == 100d && gr.getMax() == 200d : "被拒 setRange 不得改动量程";
            render(gr); // 新量程渲染不抛
        }
        // ---- W15-T4：坑② getPreferredSize 尊重客户属性（W14 Carousel 同款行为修正）+
        //      setGaugeSize 便捷口（=写 preferredSize 客户属性，javadoc 落定）+ 格式化三件
        //      （valueFormatter 全责 > decimals/unit 参与的默认格式）----
        {
            boolean prevG4 = org.swelement.core.Animator.isAnimationsEnabled();
            try {
                org.swelement.core.Animator.setAnimationsEnabled(false);
                AstGauge gs = new AstGauge(30, 0, 100);
                // 坑②回归钉（未设置零变化）：构造不置客户属性 → 回退 200×180
                assert !gs.isPreferredSizeSet() : "前置：构造不应置显式 preferredSize";
                assert gs.getPreferredSize().width == 200 && gs.getPreferredSize().height == 180
                        : "W15-T4 坑②：未设置应回退 200×180, got " + gs.getPreferredSize();
                // setPreferredSize 优先生效（行为修正——曾写死 200×180 静默失效）
                gs.setPreferredSize(new Dimension(100, 100));
                assert gs.isPreferredSizeSet() : "setPreferredSize 应置客户属性";
                assert gs.getPreferredSize().width == 100 && gs.getPreferredSize().height == 100
                        : "坑②：setPreferredSize 应优先生效, got " + gs.getPreferredSize();
                gs.setPreferredSize(null);
                assert gs.getPreferredSize().width == 200 && gs.getPreferredSize().height == 180
                        : "坑②：清除后应回落 200×180, got " + gs.getPreferredSize();
                // setGaugeSize：便捷口写 preferredSize 客户属性（读落定）
                gs.setGaugeSize(300, 260);
                assert gs.getPreferredSize().width == 300 && gs.getPreferredSize().height == 260
                        : "setGaugeSize(300,260) 应生效, got " + gs.getPreferredSize();
                assert gs.isPreferredSizeSet() : "setGaugeSize 应写 preferredSize 客户属性";
                boolean szThrew = false;
                try { gs.setGaugeSize(0, 10); } catch (IllegalArgumentException e) { szThrew = true; }
                assert szThrew : "setGaugeSize(0,·) 应 IAE";
                szThrew = false;
                try { gs.setGaugeSize(10, -3); } catch (IllegalArgumentException e) { szThrew = true; }
                assert szThrew : "setGaugeSize(·,-3) 应 IAE";
                gs.setGaugeSize(160, 130); // 沿用既有渲染尺寸供后续像素钉

                // 格式化三件：探针 = paint 同源 centerTextForTest；formatter 全责（decimals/
                // unit 不参与）；setDecimals(-1) 回落 auto；越界 IAE
                AstGauge gf = new AstGauge(30, 0, 100);
                gf.setSize(160, 130);
                gf.setValue(30);
                assert gf.centerTextForTest().equals("30")
                        : "默认 auto 整数零变化, got " + gf.centerTextForTest();
                gf.setValue(30.5d);
                assert gf.centerTextForTest().equals("30.5")
                        : "默认 auto 一位小数, got " + gf.centerTextForTest();
                gf.setValue(30);
                gf.setDecimals(2);
                assert gf.centerTextForTest().equals("30.00")
                        : "setDecimals(2) 应覆盖 auto, got " + gf.centerTextForTest();
                gf.setUnit(" km");
                assert gf.centerTextForTest().equals("30.00 km")
                        : "setUnit 应追加单位, got " + gf.centerTextForTest();
                gf.setDecimals(-1);
                assert gf.centerTextForTest().equals("30 km")
                        : "setDecimals(-1) 应回落 auto 且 unit 保留, got " + gf.centerTextForTest();
                // 像素：formatter 改文案 → 中心区像素变化；formatter(null) 复原（对照 =
                // formatter 前的内建文案基线整幅一致）
                BufferedImage g0 = render(gf); // formatter 前基线："30 km"
                gf.setValueFormatter(new java.util.function.DoubleFunction<String>() {
                    public String apply(double v) { return "Q" + (int) v; }
                });
                assert gf.centerTextForTest().equals("Q30")
                        : "formatter 应全责（decimals/unit 不参与）, got " + gf.centerTextForTest();
                boolean fmtThrew = false;
                try { gf.setDecimals(7); } catch (IllegalArgumentException e) { fmtThrew = true; }
                assert fmtThrew : "setDecimals(7) 应 IAE";
                fmtThrew = false;
                try { gf.setDecimals(-2); } catch (IllegalArgumentException e) { fmtThrew = true; }
                assert fmtThrew : "setDecimals(-2) 应 IAE";
                BufferedImage gA = render(gf); // "Q30"
                assert AstTabs.anyDiff(gA, g0, 20, 70, 139, 110)
                        : "formatter 应改变中心文案像素";
                gf.setValueFormatter(null);
                assert gf.centerTextForTest().equals("30 km")
                        : "formatter(null) 应回落内建文案, got " + gf.centerTextForTest();
                assert AstTabs.samePixelsInRect(g0, render(gf), 0, 0, 159, 129)
                        : "formatter(null) 应回落默认文案（整幅复原）";
            } finally {
                org.swelement.core.Animator.setAnimationsEnabled(prevG4);
            }
        }
        System.out.println("AstGauge self-check OK");
    }

    /** 弧带上 v 值对应角度处采样，应接近期望色（cy/r 与 paintComponent 同一公式）。 */
    private boolean colorOnArc(BufferedImage img, AstGauge gauge, double v, Color expect) {
        int w = gauge.getWidth(), h = gauge.getHeight();
        int cx = w / 2, cy = h / 2 + 10;
        int r = Math.min(w / 2, h / 2 + 10) - STROKE / 2 - 1 - TICK_LEN - gap4()
                - gauge.getFontMetrics(gauge.theme().getFontCaption()).getAscent() / 2;
        double[] xy = PolarCoord.toCartesian(cx, cy, r, gauge.angleOf(v));
        int x = (int) Math.round(xy[0]), y = (int) Math.round(xy[1]);
        for (int ddy = -3; ddy <= 3; ddy++)
            for (int ddx = -3; ddx <= 3; ddx++)
                if (colorNear(img, x + ddx, y + ddy, expect, 40)) return true;
        return false;
    }

    /** 值方向 r/2 处应有 textSecondary 近似色（指针）。 */
    private boolean needlePixelPresent(BufferedImage img, AstGauge gauge) {
        int w = gauge.getWidth(), h = gauge.getHeight();
        int cx = w / 2, cy = h / 2 + 10;
        double[] xy = PolarCoord.toCartesian(cx, cy, 20, gauge.angleOf(gauge.getDisplayed()));
        int x = (int) Math.round(xy[0]), y = (int) Math.round(xy[1]);
        Color c = gauge.theme().getTextSecondary();
        for (int ddy = -4; ddy <= 4; ddy++)
            for (int ddx = -4; ddx <= 4; ddx++)
                if (colorNear(img, x + ddx, y + ddy, c, 40)) return true;
        return false;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c, int tol) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 200) return false;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= tol && Math.abs(g - c.getGreen()) <= tol
                && Math.abs(b - c.getBlue()) <= tol;
    }

    private static BufferedImage render(AstGauge c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /**
     * 自检入口：对 0~100 量程示例执行 {@link #selfCheck}。
     */
    public static void main(String[] args) { new AstGauge(50, 0, 100).selfCheck(); }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：进度栏。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.PROGRESS_BAR;
    }
}
