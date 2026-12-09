package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * 统计数值（设计文档 §8.5）：label（caption/textSecondary）→ 大数字（fontTitle/
 * textPrimary，400ms 滚动动画）+ 趋势角标（▲ success / ▼ danger，手绘三角）→
 * 可选 AstSparkline（底部 40px）。内边距 getSpaceGroup()（S2 容器慷慨化）。
 */
public class AstStatistic extends AstDisplayComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstStatistic.class);

    /** 趋势角标三角边长（px）。 */
    private static final int TRI = 8;
    /** sparkline 区高（px）。 */
    private static final int SPARK_H = 40;

    private String label;
    private double value;
    private double displayed;
    /** 本次滚动起点（setValue 时的 displayed），先于 value 赋值。 */
    private double tweenFromValue;
    private java.text.Format format = NumberFormat.getNumberInstance(Locale.CHINA);
    private Double delta;
    private AstSparkline sparkline;

    /**
     * 构造统计卡：注册 count 滚动通道，初始显示值即目标值（无首帧滚动）。
     *
     * @param label 标签文字（null = 不画标签行）
     * @param value 初始数值
     */
    public AstStatistic(String label, double value) {
        anim.register("count", theme().getAnimSlow(), Easing::easeOut);
        this.label = label;
        this.value = value;
        this.displayed = value;
    }

    /**
     * 设置目标数值：从当前显示值起启动 count 通道滚动插值（禁动画时立即落终值），
     * 趋势角标不随值联动（由 {@link #setDelta} 独立指定）。
     *
     * @param v 新目标值
     */
    public void setValue(double v) {
        tweenFromValue = displayed;
        value = v;
        anim.go("count", 0f, 1f);
        updateDisplayed(); // 禁动画时 go 同步落 1，此处立即落终值；开动画时为起点值
        repaint();
    }

    /**
     * 目标数值（{@code setValue} 原样返回，非插值中的显示值）。
     */
    public double getValue() { return value; }

    /** 当前显示值（滚动插值后；自检/格式化用）。 */
    public double getDisplayed() { return displayed; }

    /** 依据滚动进度插值出当前显示值（paint 与 setValue 共用同一公式）。 */
    private void updateDisplayed() {
        float p = anim.getProgress("count");
        displayed = tweenFromValue + (value - tweenFromValue) * p;
    }

    // ==================== W15-T1：倒计时三件（startCountdown/stopCountdown/setOnFinish） ====================

    /** 倒计时驱动表（javax.swing.Timer，EDT 回调；null = 未在倒计时）。 */
    private javax.swing.Timer countdownTimer;
    /** 倒计时剩余值（每拍递减 1；EDT 专用）。 */
    private int countdownRemaining;
    /**
     * 倒计时节拍（ms；默认 1000 = 每秒递减——spec 口径）。私有测试缝（仅类内
     * selfCheck 经 40ms 缝实证倒计时节奏，默认值不受影响）。
     */
    private int countdownTickMs = 1000;
    /** 倒计时结束回调注册表（多播监听，强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<Runnable> finishListeners =
            new org.swelement.core.ListenerList<Runnable>();

    /**
     * 设置倒计时结束回调（W15-T1；单槽语义：二次设置覆盖，null 清除）。倒计时值
     * 递减至 0 时在 EDT 上触发该轮一次（{@link #stopCountdown} 中途停不触发；
     * 重复 {@link #startCountdown} 重置后各轮完成时各触发一次）。
     * <p>监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入；
     * 派发走快照多播 + 逐监听器异常隔离留痕（AstForm fireFieldChange
     * 先例）。</p>
     *
     * @param r 结束回调；null 清除
     */
    public void setOnFinish(Runnable r) {
        finishListeners.clear();
        if (r != null) finishListeners.add(r);
    }

    /**
     * 启动倒计时（W15-T1）。<b>起步语义 = seconds</b>（javadoc 写死）：经
     * {@link #setValue} 落起步值（复用既有 count 滚动通道与格式化显示——setValue
     * 通道语义为「设目标值并滚动插值」，倒计时为整数递减序列，若从当前值起步
     * （如 12345.6）既非秒语义也需上万拍，故不做「从当前值递减」）。
     * 此后每 {@code countdownTickMs}（默认 1000ms，即每秒）递减 1，每拍均走
     * {@link #setValue}（显示与 paint 同源），至 0 停表并触发 {@link #setOnFinish}
     * 回调。重复 start（倒计时中再调）重置：停旧表、按新 seconds 重起步；
     * seconds = 0 立即落 0 并同步触发回调（不启动 Timer）。须在 EDT 调用
     * （Timer 回调天然 EDT，库内组件一致口径）。
     *
     * @param seconds 起步秒数（≥ 0）
     * @throws IllegalArgumentException 如果 seconds &lt; 0
     */
    public void startCountdown(int seconds) {
        if (seconds < 0) throw new IllegalArgumentException("seconds must be >= 0: " + seconds);
        stopCountdown();   // 重复 start 重置
        setValue(seconds); // 起步 = seconds（走 count 滚动通道）
        if (seconds == 0) { fireCountdownFinish(); return; }
        countdownRemaining = seconds;
        countdownTimer = new javax.swing.Timer(countdownTickMs, new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { tickCountdown(); }
        });
        countdownTimer.setRepeats(true);
        countdownTimer.start();
    }

    /**
     * 停止倒计时（W15-T1）：停表并冻结当前值（值保持停时读数）；未在倒计时时
     * 无操作。<b>中途停不触发</b> {@link #setOnFinish} 回调。
     */
    public void stopCountdown() {
        if (countdownTimer != null) {
            countdownTimer.stop();
            countdownTimer = null;
        }
    }

    /** 每拍递减（Timer 回调，EDT）：-1 经 setValue 落值；至 0 停表并触发 onFinish。 */
    private void tickCountdown() {
        countdownRemaining--;
        setValue(countdownRemaining);
        if (countdownRemaining <= 0) {
            stopCountdown();
            fireCountdownFinish();
        }
    }

    /**
     * 倒计时结束派发（快照多播 + 逐监听器异常隔离留痕——AstForm fireFieldChange
     * 先例：单个回调异常不影响其余监听器，AstLog 附监听器类名留痕）。
     */
    private void fireCountdownFinish() {
        for (Runnable l : finishListeners.snapshot()) {
            try {
                l.run();
            } catch (RuntimeException e) {
                LOG.warn("countdown finish listener "
                        + l.getClass().getName() + " threw: " + e);
            }
        }
    }

    /**
     * 设置标签文字（null/空串 = 不画标签行，布局相应回收）。
     */
    public void setLabel(String label) {
        this.label = label;
        revalidate();   // 审计：首选宽随标签变化，布局重算（原只 repaint）
        repaint();
    }

    /**
     * 标签文字（可能为 null）。
     */
    public String getLabel() { return label; }

    /**
     * 名称钩子：批次三 · 3b C 类写点改钩子（数据派生、每次取用即刷新——AstChart 先例；
     * 旧写点仅构造期执行一次，setLabel/setValue 不刷新缺陷随迁移天然修复）；
     * 名称 = 标签 + 空格 + 格式化值。
     */
    @Override
    protected String accessibleName() {
        String v = format != null ? format.format(value)
                : java.text.NumberFormat.getNumberInstance().format(value);
        return (label == null ? "" : label) + " " + v;
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：标签。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.LABEL;
    }

    /**
     * 设置数值格式化器（大数字与首选宽测量共用）。
     *
     * @param f 新格式化器（null 回落中国区 NumberFormat 默认值）
     */
    public void setFormat(java.text.Format f) {
        format = f == null ? NumberFormat.getNumberInstance(Locale.CHINA) : f;
        revalidate();   // 审计：格式化文本宽随 format 变化
        repaint();
    }

    /**
     * 当前数值格式化器（永不为 null）。
     */
    public java.text.Format getFormat() { return format; }

    /** >0 ▲ success、<0 ▼ danger、0 无角标。 */
    public void setDelta(double percent) {
        delta = percent;
        revalidate();   // 审计：趋势角标宽随文本变化
        repaint();
    }

    /**
     * 清除趋势角标（不再绘制 ▲/▼ 与百分比）。
     */
    public void clearDelta() {
        delta = null;
        repaint();
    }

    /**
     * 趋势百分比（未设置时 0；>0 绘 ▲ success、<0 绘 ▼ danger）。
     */
    public double getDelta() { return delta == null ? 0d : delta; }

    /**
     * 挂载底部迷你趋势图（占位 SM 间隙 + 40px 高；本组件只负责定位与重绘，
     * 主题自适应由 sparkline 自身处理）。
     *
     * @param s 迷你图组件
     */
    public void attachSparkline(AstSparkline s) {
        sparkline = s;
        revalidate();
        repaint();
    }

    /**
     * 卸载底部迷你趋势图并回收占位。
     */
    public void detachSparkline() {
        sparkline = null;
        revalidate();
        repaint();
    }

    /**
     * 是否已挂载迷你趋势图。
     */
    public boolean hasSparkline() { return sparkline != null; }

    /**
     * 数值字体：fontLarge ×1.4 ≈ 25px BOLD（评审批 D：原 fontTitle 18 作为指标卡核心
     * 数字偏小，EP 生态惯例 24-28px；派生自 fontLarge 保持主题字号联动）。
     * 包私有供 selfCheck 断言。
     */
    Font valueFont() {
        Font large = theme().getFontLarge();
        return large.deriveFont(Font.BOLD, large.getSize2D() * 1.4f);
    }

    /**
     * 标签字体：fontSmall 14（评审批 D：原 fontCaption 12，层级拉开）。
     */
    Font labelFont() { return theme().getFontSmall(); }

    /**
     * 标签文字色：设计 spec §8.5 指定 textSecondary，但 WCAG AA（≥4.5:1）为规范最高
     * 优先级——element-light 的 #909399 对 fillBlank 仅 3.08:1，不达标时回退
     * textRegular（#606266，5.90:1）。与 {@link AstChart#axisTextColor} 同一策略。
     */
    private Color labelTextColor() {
        Color secondary = theme().getTextSecondary();
        return contrastRatio(secondary, theme().getFillBlank()) >= 4.5f
                ? secondary : theme().getTextRegular();
    }

    /**
     * 按内容测宽的首选尺寸：宽 = label 行与「数值 + 角标」行的较大者 + group 内距×2
     * （挂载 sparkline 时保底 160）；高 = 内距×2 + 数值行高 +（有标签）标签行高 + SM +
     * （挂载 sparkline）SM + 40。
     */
    @Override
    public Dimension getPreferredSize() {
        FontMetrics cap = getFontMetrics(labelFont());
        FontMetrics big = getFontMetrics(valueFont());
        // 宽按内容测量（V2 T7：原固定 160 会截断长数值）：label 行与「数值+角标」行的
        // 较大者 + 左右内边距；sparkline 挂载时保留 160 最小展示宽（过窄迷你图无意义）
        // 间距 S2：容器内边距 element(16)→group(24)，首选宽/高公式随 token 同步
        int w = theme().getSpaceGroup() * 2;
        String text = format.format(displayed); // 与 paintComponent 同源
        int valueW = big.stringWidth(text);
        if (delta != null && delta != 0d) {
            // 与 paintComponent 角标排版同构：spaceXs + 三角(TRI) + spaceXs + 百分比文字
            valueW += theme().getSpaceXs() + TRI + theme().getSpaceXs()
                    + cap.stringWidth(String.format(Locale.CHINA, "%.1f%%", Math.abs(delta)));
        }
        w += Math.max(cap.stringWidth(label == null ? "" : label), valueW);
        if (sparkline != null) w = Math.max(w, 160);
        // 角标与数值同行，不增高；label 为空时标题行也不占高（与 paint 一致）
        boolean hasLabel = label != null && !label.isEmpty();
        // S 快修（审查 R1）：label↔数值、数值↔sparkline 各让 SM(8)——与 paint 同源
        int gap = theme().getSpaceSm();
        int h = theme().getSpaceGroup() * 2 + big.getHeight()
                + (hasLabel ? cap.getHeight() + gap : 0)
                + (sparkline != null ? gap + SPARK_H : 0);
        return new Dimension(w, h);
    }

    /**
     * 自绘：标签行（fontSmall + 可访问性回退色）→ 大数字（fontLarge×1.4 BOLD，滚动
     * 插值中）与同行趋势角标（手绘三角 + 百分比，色经 ensureContrast 派生至 ≥4.5:1）→
     * 挂载的 sparkline 定位重绘。
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            int pad = theme().getSpaceGroup();   // S2：容器 element→group（16→24）
            updateDisplayed();
            FontMetrics cap = g2.getFontMetrics(labelFont());
            FontMetrics big = g2.getFontMetrics(valueFont());
            int y = pad;
            if (label != null && !label.isEmpty()) {
                g2.setColor(labelTextColor());
                g2.setFont(labelFont());
                g2.drawString(label, pad, y + cap.getAscent());
                y += cap.getHeight() + theme().getSpaceSm();   // S 快修：label↔数值让 SM
            }
            // 数值 + 角标同行
            String text = format.format(displayed);
            g2.setColor(theme().getTextPrimary());
            g2.setFont(valueFont());
            g2.drawString(text, pad, y + big.getAscent());
            int textW = big.stringWidth(text);
            if (delta != null && delta != 0d) {
                boolean up = delta > 0;
                // delta 色 ensureContrast 派生（AA 修复 2026-09-30）：生 success/danger 对
                // 白底仅 ~2.0:1/3.1:1 不达非文字 3:1 更不达文本 4.5:1——角标含 % 文本
                // （有文字语义），按文本档派生；AstKpiBoard 的 DeltaBadge 同策略先例
                Color dc = org.swelement.core.ElementTheme.ensureContrast(
                        up ? theme().getSuccess() : theme().getDanger(),
                        theme().getFillBlank(), 4.5f);
                assertContrast(dc, theme().getFillBlank(), "AstStatistic delta 角标");
                int tx = pad + textW + theme().getSpaceXs();
                int triCy = y + big.getAscent() - big.getAscent() / 3;
                g2.setColor(dc);
                Path2D tri = new Path2D.Float();
                if (up) {
                    tri.moveTo(tx, triCy + TRI / 2d);
                    tri.lineTo(tx + TRI, triCy + TRI / 2d);
                    tri.lineTo(tx + TRI / 2d, triCy - TRI / 2d);
                } else {
                    tri.moveTo(tx, triCy - TRI / 2d);
                    tri.lineTo(tx + TRI, triCy - TRI / 2d);
                    tri.lineTo(tx + TRI / 2d, triCy + TRI / 2d);
                }
                tri.closePath();
                g2.fill(tri);
                g2.setFont(labelFont());
                g2.drawString(String.format(Locale.CHINA, "%.1f%%", Math.abs(delta)),
                        tx + TRI + theme().getSpaceXs(), triCy + cap.getAscent() / 2f);
            }
            y += big.getHeight();
            if (sparkline != null) {
                y += theme().getSpaceSm();   // S 快修：数值↔sparkline 让 SM
                // 主题切换时 sparkline 自适应（其自身监听主题）；此处只负责定位
                sparkline.setSize(Math.max(0, w - pad * 2), SPARK_H);
                Graphics2D sg = (Graphics2D) g2.create(pad, y, Math.max(0, w - pad * 2), SPARK_H);
                try { sparkline.paint(sg); } finally { sg.dispose(); }
            }
        } finally {
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    /**
     * 断言自检（{@code java -ea}）：正/负角标派生色像素、禁动画 setValue 直落终值、
     * sparkline 挂载/卸载与首选高增量、clearDelta 后无角标、数值与标签文字对比度 ≥4.5:1、
     * 按内容测宽与字号层级（fontLarge×1.4 BOLD）；⑧ 倒计时三件（startCountdown 起步=
     * seconds、真 Timer 短间隔实证每拍递减、至 0 触发 onFinish 恰一次、stopCountdown
     * 中途停冻结不触发、重复 start 重置、零起步立即回调、负 seconds IAE）。
     */
    @Override
    protected void selfCheck() {
        java.text.DecimalFormat df = new java.text.DecimalFormat("#,##0.##");
        AstStatistic st = new AstStatistic("总销售额", 12345.6);
        st.setFormat(df);
        st.setSize(200, 120);
        assert "#12,345.6".substring(1).equals(df.format(12345.6)) : "格式化基准自证";

        // ① 数值与角标渲染：派生 success 三角像素出现（AA 修复后色 = ensureContrast 派生，
        // 与绘制路径同式；断言对比度而非原色——原色对白底 2.0:1 正是本修复的靶）
        st.setDelta(12.3);
        BufferedImage img = render(st);
        Color expectUp = org.swelement.core.ElementTheme.ensureContrast(
                theme().getSuccess(), theme().getFillBlank(), 4.5f);
        assert countColor(img, expectUp) > 0 : "正 delta 应有派生 success 三角";
        assert countColor(img, theme().getTextPrimary()) > 0 : "数值文字应有主文字色像素";

        // ② 负角标 danger（派生色，同 ① 口径）
        st.setDelta(-3.5);
        img = render(st);
        Color expectDown = org.swelement.core.ElementTheme.ensureContrast(
                theme().getDanger(), theme().getFillBlank(), 4.5f);
        assert countColor(img, expectDown) > 0 : "负 delta 应有派生 danger 三角";

        // ③ setValue 滚动（禁用动画直接落终值）
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            st.setValue(9999);
            assert st.getDisplayed() == 9999d : "禁用动画 setValue 应立即落终值";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        // ④ sparkline 挂载渲染
        int hNoSpark = st.getPreferredSize().height;
        AstSparkline sp = new AstSparkline(1, 3, 2, 5);
        st.attachSparkline(sp);
        assert st.hasSparkline() : "挂载生效";
        assert st.getPreferredSize().height == hNoSpark + org.swelement.core.theme.ThemeManager.getCurrent().getSpaceSm() + 40
            : "挂载 sparkline 应增高 SM 间隙 + 迷你图区高(40px)";   // S 快修：数值↔sparkline 让 SM（与 paint/pref 同源）
        render(st); // 不抛异常
        st.detachSparkline();
        assert !st.hasSparkline() : "detach 生效";

        // ⑤ clearDelta 后无角标色
        st.clearDelta();
        img = render(st);
        assert countColor(img, theme().getSuccess()) == 0
                && countColor(img, expectDown) == 0 : "clearDelta 后无角标";

        // ⑥ 文字对比度（fillBlank 面）：标签色按可访问性策略解析后须达标
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "statistic 数值", 4.5f);
        assertContrast(st.labelTextColor(), theme().getFillBlank(), "statistic 标签", 4.5f);

        // ⑦ 按内容测宽（V2 T7）：长数值首选宽应大于短数值
        AstStatistic longV = new AstStatistic("指标", 1234567890.12);
        longV.setFormat(new java.text.DecimalFormat("#,##0.##"));
        AstStatistic shortV = new AstStatistic("指标", 5);
        assert longV.getPreferredSize().width > shortV.getPreferredSize().width
                : "长数值应更宽, long=" + longV.getPreferredSize().width
                        + " short=" + shortV.getPreferredSize().width;
        // sparkline 挂载时保留 160 最小展示宽
        AstStatistic tiny = new AstStatistic("指标", 5);
        tiny.attachSparkline(new AstSparkline(1, 3, 2, 5));
        assert tiny.getPreferredSize().width >= 160
                : "sparkline 挂载时首选宽不应小于 160, got " + tiny.getPreferredSize().width;

        // 评审批 D：数值 ≈ fontLarge×1.4 BOLD、label fontSmall 14
        {
            Font vf = valueFont();
            assert vf.isBold() : "数值字重应为 BOLD";
            assert Math.abs(vf.getSize2D() - theme().getFontLarge().getSize2D() * 1.4f) < 0.01f
                    : "数值字号应为 fontLarge×1.4, got " + vf.getSize2D();
            assert labelFont().equals(theme().getFontSmall()) : "label 应为 fontSmall 14";
            assert vf.getSize2D() > labelFont().getSize2D() * 1.5f : "数值/label 层级应拉开";
        }

        // ===== ⑧ W15-T1 倒计时三件：startCountdown / stopCountdown / setOnFinish =====
        // 取法（报告注明）：真 Timer 短间隔实证——javax.swing.Timer 节拍经包私有缝
        // countdownTickMs（默认 1000ms）钉内降到 40ms，真实 EDT 拍驱动 setValue 递减，
        // 覆盖真实时钟路径（非抽内部驱动口 mock）。起步语义 = seconds（javadoc 写死）。
        {
            boolean prevAnim8 = org.swelement.core.Animator.isAnimationsEnabled();
            org.swelement.core.Animator.setAnimationsEnabled(false);   // setValue 同步落值（确定性）
            try {
                // -- 正钉：startCountdown(3) → 起步 3 → 每拍递减 → 至 0 触发 onFinish 恰一次 --
                final int[] fin8 = {0};
                AstStatistic cd = new AstStatistic("倒计时", 99);
                cd.setOnFinish(new Runnable() { public void run() { fin8[0]++; }});
                cd.countdownTickMs = 40;   // 短间隔实证缝（默认 1000）
                cd.startCountdown(3);
                assert cd.getValue() == 3d : "起步语义：startCountdown(3) 应 setValue(3), got " + cd.getValue();
                assert cd.getDisplayed() == 3d : "起步显示值应同步落 3（禁动画）, got " + cd.getDisplayed();
                assert cd.countdownTimer != null : "start 后倒计时 Timer 应运行中";
                long dl8 = System.currentTimeMillis() + 2000;
                while (fin8[0] == 0 && System.currentTimeMillis() < dl8) sleepMs(5);
                assert fin8[0] == 1 : "至 0 应触发 onFinish 恰一次, got " + fin8[0];
                assert cd.getValue() == 0d : "finish 时值应为 0, got " + cd.getValue();
                assert cd.countdownTimer == null : "finish 后 Timer 应已停";

                // -- 中途停：递减至少一拍后 stopCountdown → 冻结 + 不触发 onFinish --
                final int[] fin8b = {0};
                AstStatistic cd2 = new AstStatistic("中途停", 99);
                cd2.setOnFinish(new Runnable() { public void run() { fin8b[0]++; }});
                cd2.countdownTickMs = 40;
                cd2.startCountdown(5);
                long dl8b = System.currentTimeMillis() + 2000;
                while (cd2.getValue() == 5d && System.currentTimeMillis() < dl8b) sleepMs(5);
                cd2.stopCountdown();
                int vAtStop = (int) cd2.getValue();
                assert vAtStop < 5 : "中途停前应已递减至少一拍, got " + vAtStop;
                assert vAtStop > 0 : "中途停前置：应未走完, got " + vAtStop;
                sleepMs(400);   // 40ms 节拍下若未停早已走完 5 拍触发
                assert fin8b[0] == 0 : "stopCountdown 后不应触发 onFinish";
                assert cd2.getValue() == vAtStop : "停后值应冻结, got " + cd2.getValue() + " 停时 " + vAtStop;
                assert cd2.countdownTimer == null : "stop 后 Timer 应清空";

                // -- 重复 start 重置：倒计时中再 start → 停旧表按新 seconds 重起步 --
                cd2.countdownTickMs = 40;
                cd2.startCountdown(4);
                assert cd2.getValue() == 4d : "重复 start 应重置为 seconds, got " + cd2.getValue();
                assert cd2.countdownTimer != null : "重复 start 后新 Timer 应运行";
                cd2.stopCountdown();   // 收口防挂

                // -- setOnFinish(null) 清除：startCountdown(0) 立即至 0 → 无监听不炸 --
                AstStatistic cd3 = new AstStatistic("零起步", 7);
                cd3.setOnFinish(null);
                cd3.startCountdown(0);
                assert cd3.getValue() == 0d : "startCountdown(0) 应立即落 0";
                assert cd3.countdownTimer == null : "零起步不启动 Timer";

                // -- 守卫：负 seconds IAE --
                boolean cdThrew = false;
                try { cd3.startCountdown(-1); } catch (IllegalArgumentException e) { cdThrew = true; }
                assert cdThrew : "startCountdown(-1) 应 IAE";
            } finally {
                org.swelement.core.Animator.setAnimationsEnabled(prevAnim8);
            }
        }
        System.out.println("AstStatistic self-check OK");
    }

    private static BufferedImage render(AstStatistic c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private int countColor(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - c.getRed()) <= 30 && Math.abs(g - c.getGreen()) <= 30
                        && Math.abs(b - c.getBlue()) <= 30) n++;
            }
        return n;
    }

    /** 有界轮询/等待窗用休眠（AstAlarmPanel.sleep 同式：中断置位不外抛）。 */
    private static void sleepMs(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 自检入口：对示例实例执行 {@link #selfCheck}。
     */
    public static void main(String[] args) { new AstStatistic("示例", 1).selfCheck(); }
}
