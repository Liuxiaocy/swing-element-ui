package org.swelement.ui;

import org.swelement.framework.AstDisplayComponent;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 富文本标签 — WebLaF WebStyledLabel 风格的分段样式单行标签（mac 批 4 第二批）。
 *
 * <p>通过 {@link #addStyleRange(int, int, StyleRange)} 对文本区间应用前景色 / 背景色 /
 * 粗体 / 下划线样式；绘制时按区间分段渲染（bold 派生字体、下划线画线、bg 填充段背景），
 * 无样式区间使用默认区间前景（用户 {@code setForeground} 基准优先，未设置走主题
 * {@code getTextRegular}，W15-T3）。<b>单行组件，不做折行</b>：
 * 超出首选宽度的文本按 Swing 惯例向右溢出，不换行。</p>
 *
 * <p>字体/前景基准（W15-T3）：{@code setFont}/{@code setForeground} 显式设置即为基准，
 * 主题切换后保留（onThemeUpdated 不再强制重置）；未设置走主题 token；
 * {@code null} 清除恢复主题（对称口径）。</p>
 *
 * <h3>功能特性：</h3>
 * <ul>
 *   <li>{@code addStyleRange(int start, int length, StyleRange)}：区间样式
 *       （start/length 越界时钳制到文本边界；负值抛 {@link IllegalArgumentException}）</li>
 *   <li>{@code StyleRange.builder()}：不可变样式对象（fg / bg / bold / underline），
 *       fg/bg 可空（空 = 沿用默认前景色 / 不填充背景）</li>
 *   <li>重叠区间：后添加的样式覆盖先添加的（按字符粒度，最后写入胜出）</li>
 *   <li>{@code setText} / {@code getText}：文本读写（已添加的样式区间保留，
 *       绘制时按新文本长度钳制）</li>
 * </ul>
 *
 * <p>对比度约定：默认区间文字色取主题 token（对 fillBlank ≥ 4.5:1，自检断言）；
 * 调用方经 {@code StyleRange} 自选的 fg/bg 组合，其可读性（WCAG AA）由调用方负责——
 * 组件不拦截任意颜色组合（与 WebLaF WebStyledLabel 行为一致）。</p>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * AstStyledLabel label = new AstStyledLabel("大小写敏感匹配");
 * label.addStyleRange(0, 3, AstStyledLabel.StyleRange.builder()
 *         .bold(true).build());
 * label.addStyleRange(4, 5, AstStyledLabel.StyleRange.builder()
 *         .fg(ThemeManager.getCurrent().getLink()).underline(true).build());   // 链接文字走 getLink token
 * }</pre>
 *
 * <p>结构照库内模式：{@link AstDisplayComponent} 自绘 + theme() token 取色 + selfCheck + main。</p>
 */
public class AstStyledLabel extends AstDisplayComponent {

    /** 水平内边距 */
    static final int PAD_X = 8;
    /** 垂直内边距（评审批 D：5 不在 4/8 间距栅格，收敛为 4） */
    static final int PAD_Y = 4;
    /** 下划线与文字基线的间距 */
    static final int UNDERLINE_GAP = 1;
    /** 下划线粗细 */
    static final int UNDERLINE_THICKNESS = 1;

    /** 标签文本 */
    private String text = "";
    /** 用户基准字体（null = 未设置，回落主题 {@code getFontBase()}——token 回落纪律）。 */
    private Font userFont;
    /** 用户基准前景色（null = 未设置，默认区间回落主题 {@code getTextRegular()}）。 */
    private Color userFg;
    /** 已添加的区间样式（添加顺序保留；重叠时后添加覆盖先添加） */
    private final List<RangeStyle> ranges = new ArrayList<RangeStyle>();

    /** 一个区间样式记录（start/length + 样式对象）。内部用。 */
    private static final class RangeStyle {
        final int start;
        final int length;
        final StyleRange style;
        RangeStyle(int start, int length, StyleRange style) {
            this.start = start;
            this.length = length;
            this.style = style;
        }
    }

    /**
     * 区间样式对象（不可变）：前景色 / 背景色 / 粗体 / 下划线。
     * fg、bg 可为 null（null = 沿用默认前景色 / 不填充段背景）。
     */
    public static final class StyleRange {
        /** 前景色，null = 默认前景色 */
        private final Color fg;
        /** 背景色，null = 不填充段背景 */
        private final Color bg;
        /** 是否粗体 */
        private final boolean bold;
        /** 是否下划线 */
        private final boolean underline;

        private StyleRange(Color fg, Color bg, boolean bold, boolean underline) {
            this.fg = fg;
            this.bg = bg;
            this.bold = bold;
            this.underline = underline;
        }

        /** @return 前景色，null 表示沿用默认 */
        public Color getFg() { return fg; }

        /** @return 背景色，null 表示不填充 */
        public Color getBg() { return bg; }

        /** @return 是否粗体 */
        public boolean isBold() { return bold; }

        /** @return 是否下划线 */
        public boolean isUnderline() { return underline; }

        /** @return 新 Builder */
        public static Builder builder() { return new Builder(); }

        /** Builder（流式构造不可变 StyleRange）。 */
        public static final class Builder {
            private Color fg;
            private Color bg;
            private boolean bold;
            private boolean underline;

            /** @param fg 前景色（null = 默认） @return this */
            public Builder fg(Color fg) { this.fg = fg; return this; }

            /** @param bg 背景色（null = 不填充） @return this */
            public Builder bg(Color bg) { this.bg = bg; return this; }

            /** @return this（开启粗体） */
            public Builder bold() { this.bold = true; return this; }

            /** @param bold 是否粗体 @return this */
            public Builder bold(boolean bold) { this.bold = bold; return this; }

            /** @return this（开启下划线） */
            public Builder underline() { this.underline = true; return this; }

            /** @param underline 是否下划线 @return this */
            public Builder underline(boolean underline) { this.underline = underline; return this; }

            /** @return 构造完成的不可变 StyleRange */
            public StyleRange build() { return new StyleRange(fg, bg, bold, underline); }
        }
    }

    /** 绘制段：同一 StyleRange 覆盖的连续字符（含 x 起点）。内部用；包私有字段供自检断言。 */
    static final class Run {
        final int start;        // 起始字符下标
        final int length;       // 字符数
        final StyleRange style; // 可为 null（默认区间）
        final String text;      // 段文本
        Run(int start, int length, StyleRange style, String text) {
            this.start = start;
            this.length = length;
            this.style = style;
            this.text = text;
        }
    }

    /**
     * 构造空标签。
     */
    public AstStyledLabel() { }

    /**
     * 初始化：swing 字体对齐主题基准（paint 基线与字体度量一致性依赖它；不经
     * {@link #setFont(Font)}——不标记用户基准，未设置时继续随主题 token 走，W15-T3）；
     * W6 批次 B 起挂范围点击手势（press 记点 + release 左键无拖拽派发——见
     * {@link #addRangeClickListener}）。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        super.setFont(theme().getFontBase()); // swing 字体 = 主题基准（paint 基线 / FM 一致性依赖它）
        addMouseListener(new java.awt.event.MouseAdapter() {
            private java.awt.Point press;
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                if (e.getButton() == java.awt.event.MouseEvent.BUTTON1) press = e.getPoint();   // 点击起点（拖拽判据，W6 批次 B）
            }
            @Override public void mouseReleased(java.awt.event.MouseEvent e) {
                boolean plainClick = e.getButton() == java.awt.event.MouseEvent.BUTTON1
                        && press != null
                        && press.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                press = null;
                if (!plainClick) return;
                int idx = getCharIndexAt(e.getPoint());
                if (idx < 0) return;
                StyleRange style = styleRangeAt(idx);
                if (style == null) return;   // 默认区间（范围外普通文字）不派发
                fireRangeClick(idx, style);
            }
        });
    }

    /**
     * 构造指定文本的标签。
     *
     * @param text 标签文本，null 视为空串
     */
    public AstStyledLabel(String text) {
        setText(text);
    }

    // ==================== 公开 API ====================

    /**
     * 设置标签文本（已添加的样式区间保留，绘制时按新文本长度钳制）。
     *
     * @param text 标签文本，null 视为空串
     */
    public void setText(String text) {
        this.text = text == null ? "" : text;
        revalidate();
        repaint();
    }

    /**
     * 获取标签文本。
     *
     * @return 标签文本
     */
    public String getText() { return text; }

    /**
     * 设置标签字体基准（W15-T3）：显式设置的字体成为分段度量（computeRuns/
     * getCharIndexAt/getPreferredSize/paint 分段字体派生）的基准字体，主题切换后保留；
     * {@code null} 清除恢复主题 {@code getFontBase()}（对称口径，javadoc 写死）。
     *
     * @param f 基准字体；null = 清除恢复主题
     */
    @Override
    public void setFont(Font f) {
        userFont = f;
        super.setFont(effectiveBaseFont());   // swing 字体与有效基准对齐（paint 基线一致性）
        revalidate();
        repaint();
    }

    /**
     * 设置默认区间前景色基准（W15-T3）：无样式区间（及样式区间未指定 fg 时）的回落色；
     * 显式设置后主题切换保留，其对主题底色的可读性（WCAG AA）由调用方负责（类 javadoc
     * 既有口径——组件不拦截任意颜色组合）；{@code null} 清除恢复主题
     * {@code getTextRegular()}（对称口径，javadoc 写死）。
     *
     * @param c 默认区间前景色；null = 清除恢复主题
     */
    @Override
    public void setForeground(Color c) {
        userFg = c;
        repaint();
    }

    /**
     * 为 [start, start+length) 区间添加样式。
     *
     * @param start  起始字符下标（≥ 0）
     * @param length 区间长度（≥ 1），越界部分钳制到文本末尾
     * @param style  样式对象，不能为 null
     * @return this（链式调用）
     * @throws IllegalArgumentException 当 start 为负、length 非 正 或 style 为 null 时
     */
    public AstStyledLabel addStyleRange(int start, int length, StyleRange style) {
        if (start < 0) throw new IllegalArgumentException("start must be >= 0: " + start);
        if (length <= 0) throw new IllegalArgumentException("length must be >= 1: " + length);
        if (style == null) throw new IllegalArgumentException("style must not be null");
        ranges.add(new RangeStyle(start, length, style));
        repaint();
        return this;
    }

    /** 清除全部区间样式。 */
    public void clearStyleRanges() {
        ranges.clear();
        repaint();
    }

    // ==================== 字符定位 + 范围点击（W6 批次 B，T4） ====================

    /**
     * 组件坐标 → 字符下标（W6 批次 B 提公开，审计 P1）：包装包私有
     * {@link #computeRuns()}/{@link #fontFor(Font, StyleRange)} 分段几何——自
     * {@link #PAD_X} 起按段字体度量累加分段宽度，段内逐字符 {@code charWidth} 精定位
     * （与 paint 分段绘制同源）。单行组件，y 不参与判定。
     *
     * @param p 组件坐标点（null 返回 -1）
     * @return 命中字符下标（0-based）；左内边距外 / 文本末端外 / 空文本返回 -1
     */
    public int getCharIndexAt(java.awt.Point p) {
        if (p == null) return -1;
        List<Run> runs = computeRuns();
        float x = PAD_X;
        for (Run run : runs) {
            FontMetrics fm = getFontMetrics(fontFor(getBaseFont(), run.style));
            int runW = fm.stringWidth(run.text);
            if (p.x < x + runW) {
                if (p.x < x) return -1;   // 段起点左侧（首段=左内边距外）不命中
                for (int k = 0; k < run.text.length(); k++) {
                    int cw = fm.charWidth(run.text.charAt(k));
                    if (p.x < x + cw) return run.start + k;
                    x += cw;
                }
                return run.start + run.length - 1;   // 段尾舍入兜底（段宽与逐字符累加的 ±1px 差）
            }
            x += runW;
        }
        return -1;
    }

    /** 字符下标 → 覆盖该字符的样式区间（后添加覆盖先添加；null = 默认区间）。 */
    private StyleRange styleRangeAt(int charIdx) {
        for (Run run : computeRuns()) {
            if (charIdx >= run.start && charIdx < run.start + run.length) return run.style;
        }
        return null;
    }

    /** 范围点击监听注册表（多播监听（强引用，开发规范 §8.1））。 */
    private final org.swelement.core.ListenerList<java.util.function.BiConsumer<Integer, StyleRange>> rangeClickListeners =
            new org.swelement.core.ListenerList<java.util.function.BiConsumer<Integer, StyleRange>>();

    /**
     * 注册范围点击监听（W6 批次 B）：mouseReleased 左键、无拖拽（&lt;4px）且命中字符落在
     * 某样式区间内（{@link #addStyleRange} 登记者，重叠后添加者胜出）时回调
     * {@code (字符序, 该范围对象)}；范围外普通文字（默认区间）不派发。
     *
     * @param l 监听器（null 抛 IAE——本件无既有监听器先例，取 W6 批次 B 主流口径）
     * @throws IllegalArgumentException l 为 null
     */
    public void addRangeClickListener(java.util.function.BiConsumer<Integer, StyleRange> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        rangeClickListeners.add(l);
    }

    /** 注销范围点击监听（未注册时无操作）。 */
    public void removeRangeClickListener(java.util.function.BiConsumer<Integer, StyleRange> l) {
        rangeClickListeners.remove(l);
    }

    /** 范围点击派发（mouseReleased 左键无拖拽且命中区间字符时；内部）。 */
    private void fireRangeClick(int charIdx, StyleRange style) {
        for (java.util.function.BiConsumer<Integer, StyleRange> l : rangeClickListeners.snapshot()) {
            l.accept(Integer.valueOf(charIdx), style);
        }
    }

    /**
     * 获取已添加的样式区间数。
     *
     * @return 区间数
     */
    public int getStyleRangeCount() { return ranges.size(); }

    // ==================== 布局与分段 ====================

    /**
     * 首选尺寸：各样式段的串宽之和（按段字体分别度量）+ 左右内距，高 = 基准行高 +
     * 上下内距。
     */
    @Override
    public Dimension getPreferredSize() {
        int w = 0;
        for (Run run : computeRuns()) {
            FontMetrics fm = getFontMetrics(fontFor(getBaseFont(), run.style));
            w += fm.stringWidth(run.text);
        }
        FontMetrics fm = getFontMetrics(getBaseFont());
        return new Dimension(w + PAD_X * 2, fm.getHeight() + PAD_Y * 2);
    }

    /**
     * 有效基准字体（bold 由 paint 时派生，不改基准）：用户 {@link #setFont(Font)} 设置
     * 优先，未设置回落主题 {@code getFontBase()}（W15-T3 token 回落纪律——分段度量、
     * 首选尺寸、paint、字符定位同源）。
     */
    private Font getBaseFont() { return effectiveBaseFont(); }

    /** 用户基准优先取字体；未设置回落主题 fontBase。 */
    private Font effectiveBaseFont() { return userFont != null ? userFont : theme().getFontBase(); }

    /** 默认区间前景：用户设置优先，未设置回落主题 textRegular。 */
    private Color defaultFg() { return userFg != null ? userFg : theme().getTextRegular(); }

    /**
     * 计算绘制段：把字符下标按样式分组合并为连续 Run。
     * 字符 i 的样式 = 最后一个覆盖 i 的 RangeStyle 的 style（后添加覆盖先添加），
     * 无覆盖 → null（默认样式）。越界区间按文本长度钳制。包私有：自检断言分段边界用。
     *
     * @return 分段列表（至少 1 段；文本为空时 0 段）
     */
    List<Run> computeRuns() {
        int n = text.length();
        List<Run> runs = new ArrayList<Run>();
        if (n == 0) return runs;
        StyleRange[] perChar = new StyleRange[n]; // null = 默认
        for (RangeStyle rs : ranges) {
            int from = Math.max(0, rs.start);
            int to = Math.min(n, rs.start + rs.length);
            for (int i = from; i < to; i++) perChar[i] = rs.style;
        }
        int runStart = 0;
        StyleRange cur = perChar[0];
        for (int i = 1; i < n; i++) {
            if (perChar[i] != cur) { // 引用相等即同一样式对象（StyleRange 不可变）
                runs.add(new Run(runStart, i - runStart, cur, text.substring(runStart, i)));
                runStart = i;
                cur = perChar[i];
            }
        }
        runs.add(new Run(runStart, n - runStart, cur, text.substring(runStart)));
        return runs;
    }

    /** 派生段字体：bold 时由基准字体派生 BOLD。包私有：自检断言字体派生用。 */
    static Font fontFor(Font base, StyleRange style) {
        return (style != null && style.isBold()) ? base.deriveFont(Font.BOLD) : base;
    }

    // ==================== 绘制 ====================

    /**
     * 自绘富文本标签：按 computeRuns 分段，逐段应用前景色/段背景/粗斜体/下划线
     * （未指定前景色回落默认区间前景——用户 {@code setForeground} 基准优先，未设置走
     * 主题 textRegular，W15-T3），段背景先于文字填充。
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        try {
            FontMetrics fm = g2.getFontMetrics();
            float baseline = PAD_Y + fm.getAscent();
            float x = PAD_X;
            for (Run run : computeRuns()) {
                Font runFont = fontFor(getBaseFont(), run.style);
                FontMetrics rfm = g2.getFontMetrics(runFont);
                g2.setFont(runFont);
                Color fg = (run.style != null && run.style.getFg() != null)
                        ? run.style.getFg() : defaultFg();
                // 段背景填充（先于文字）
                if (run.style != null && run.style.getBg() != null) {
                    g2.setColor(run.style.getBg());
                    g2.fillRect(Math.round(x), PAD_Y / 2, Math.round(rfm.stringWidth(run.text)),
                            getHeight() - PAD_Y / 2);
                }
                // 段文字
                g2.setColor(fg);
                g2.drawString(run.text, x, baseline);
                // 下划线（画在基线下方）
                if (run.style != null && run.style.isUnderline()) {
                    g2.drawLine(Math.round(x), Math.round(baseline) + UNDERLINE_GAP,
                            Math.round(x + rfm.stringWidth(run.text)),
                            Math.round(baseline) + UNDERLINE_GAP);
                }
                x += rfm.stringWidth(run.text);
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * 主题切换：未设用户基准时 swing 字体随新主题基准对齐并重排、重绘（W15-T3——
     * 用户 {@code setFont}/{@code setForeground} 基准保留，不再强制重置；未设置走
     * 新主题 token）。
     */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        if (userFont == null) super.setFont(newTheme.getFontBase());   // 未设置才回落（用户基准保留）
        revalidate();
        repaint();
    }

    // ==================== 自检 ====================

    /**
     * 自检（五组断言 + 对比度）：
     * ① API 契约（setText/getText、addStyleRange 越界钳制、负值/null 抛异常、重叠覆盖）；
     * ② 分段正确性（computeRuns 边界与内容：默认区间 + 样式区间 + 重叠覆盖）；
     * ③ 字体派生（bold → Font.BOLD，非 bold → 原字体）；
     * ④ 像素采样：按 x 坐标验证段背景填充起止（bg 只出现在样式区间内）、
     *    下划线像素、bold 笔画更粗（同字符 bold 与 regular 墨量对比）；
     * ⑤ 单行声明（长文本首选高度仍为一行；超宽不折行）；
     * ⑥ 对比度（默认文字 / 自检样式配色 × 默认主题 + element-dark 分支）。
     */
    @Override
    protected void selfCheck() {
        // ---- 组①：API 契约 ----
        AstStyledLabel l = new AstStyledLabel("Hello World");
        assert "Hello World".equals(l.getText()) : "构造文本";
        l.setText("大小写敏感匹配");
        assert "大小写敏感匹配".equals(l.getText()) : "setText/getText";
        l.setText(null);
        assert l.getText().isEmpty() : "setText(null) 视为空串";

        boolean threw = false;
        try { l.addStyleRange(-1, 2, StyleRange.builder().build()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "负 start 应抛 IllegalArgumentException";
        threw = false;
        try { l.addStyleRange(0, 0, StyleRange.builder().build()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "length=0 应抛 IllegalArgumentException";
        threw = false;
        try { l.addStyleRange(0, 1, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null style 应抛 IllegalArgumentException";

        l.setText("Hello World");
        StyleRange bold = StyleRange.builder().bold().build();
        l.addStyleRange(0, 100, bold); // 越界钳制到文本末尾
        assert l.getStyleRangeCount() == 1 : "addStyleRange 应记录区间";
        List<Run> runs = l.computeRuns();
        assert runs.size() == 1 && runs.get(0).length == 11
                : "越界区间应钳制到文本末尾, got " + runs.size() + " runs";
        l.clearStyleRanges();
        assert l.getStyleRangeCount() == 0 : "clearStyleRanges 应清空";

        // ---- 组②：分段正确性 ----
        l.setText("abcdef");
        StyleRange red = StyleRange.builder().fg(Color.RED).build();
        StyleRange blue = StyleRange.builder().fg(Color.BLUE).underline().build();
        l.addStyleRange(2, 2, red);   // [2,4) red
        l.addStyleRange(4, 2, blue);  // [4,6) blue
        runs = l.computeRuns();
        assert runs.size() == 3 : "应分为 3 段, got " + runs.size();
        assert runs.get(0).start == 0 && runs.get(0).length == 2 && runs.get(0).style == null
                : "段 0 应为默认区间 [0,2)";
        assert runs.get(1).start == 2 && runs.get(1).length == 2 && runs.get(1).style == red
                : "段 1 应为 [2,4) red";
        assert runs.get(2).start == 4 && runs.get(2).length == 2 && runs.get(2).style == blue
                : "段 2 应为 [4,6) blue";
        assert "ab".equals(runs.get(0).text) && "cd".equals(runs.get(1).text)
                && "ef".equals(runs.get(2).text) : "分段文本内容";
        // 重叠：后添加覆盖先添加
        l.clearStyleRanges();
        StyleRange green = StyleRange.builder().fg(Color.GREEN).build();
        l.addStyleRange(0, 4, red);
        l.addStyleRange(2, 2, green); // [2,4) 覆盖 red
        runs = l.computeRuns();
        assert runs.size() == 3 : "重叠后应分为 3 段, got " + runs.size();
        assert runs.get(0).style == red && runs.get(0).length == 2 : "[0,2) 保留 red";
        assert runs.get(1).style == green && runs.get(1).length == 2 : "[2,4) 后添加者胜出";
        assert runs.get(2).style == null && runs.get(2).length == 2 : "[4,6) 默认区间";

        // ---- 组③：字体派生 ----
        Font base = theme().getFontBase();
        assert fontFor(base, null).isBold() == base.isBold() : "无样式沿用基准字体";
        assert fontFor(base, bold).isBold() : "bold 样式应派生 BOLD 字体";
        assert !fontFor(base, red).isBold() : "非 bold 样式不派生 BOLD";

        // ---- 组④：像素采样（按 x 坐标验证分段绘制）----
        // 布局：字形 'l' + bg 样式空格×2（无字形 → 背景纯色）+ 默认空格×2 + 字形 'l'。
        // 采样点全落在空格区中部，避开字形笔画与侧承（side bearing）不确定性。
        AstStyledLabel s = new AstStyledLabel("l    l");
        StyleRange bgOnly = StyleRange.builder()
                .bg(theme().getTextPrimary())          // 深色底（各主题对 fillBlank 均达标）
                .fg(theme().getFillBlank())            // 底色文字（反白）
                .build();
        s.addStyleRange(1, 2, bgOnly);                 // 仅前两个空格着色
        Dimension ps = s.getPreferredSize();
        s.setSize(ps.width, ps.height);
        BufferedImage bi = snap(s);
        List<Run> sruns = s.computeRuns();
        assert sruns.size() == 3 : "bg 采样文本应分 3 段, got " + sruns.size();
        FontMetrics fm = s.getFontMetrics(s.getBaseFont());
        int x0 = PAD_X;                                            // 字形 'l' 起点
        int x1 = x0 + fm.stringWidth("l");                         // bg 段起点
        int bgW = fm.stringWidth("  ");                            // bg 段宽（2 空格）
        int x2 = x1 + bgW;                                         // 默认空格段起点
        int midY = ps.height / 2;
        Color textPrimary = theme().getTextPrimary();
        // bg 段内（空格区中部）→ 段背景色
        int[] bgPx = rgb(bi, x1 + bgW / 2, midY);
        assert near(bgPx, textPrimary, 30) : "bg 段空格区应填充段背景, expect "
                + hex(textPrimary) + " got " + hex(bgPx);
        // bg 段结束后（默认空格区中部）→ 透明：填充严格止于段边界
        int argbAfter = bi.getRGB(x2 + fm.stringWidth("  ") / 2, midY);
        assert ((argbAfter >>> 24) & 0xFF) < 40 : "bg 段结束后背景应停止, got alpha="
                + ((argbAfter >>> 24) & 0xFF);
        // 组件左内边距（任何段之前）→ 透明：无整体底填充
        int argbLeft = bi.getRGB(1, midY);
        assert ((argbLeft >>> 24) & 0xFF) < 40 : "组件不应有整体底填充, got alpha="
                + ((argbLeft >>> 24) & 0xFF);

        // 下划线：整串下划线样式，空格区基线下应有 fg 色横线
        AstStyledLabel u = new AstStyledLabel("A    B");
        StyleRange underlineStyle = StyleRange.builder().fg(theme().getTextPrimary()).underline().build();
        u.addStyleRange(0, 6, underlineStyle);
        Dimension ups = u.getPreferredSize();
        u.setSize(ups.width, ups.height);
        BufferedImage ub = snap(u);
        FontMetrics ufm = u.getFontMetrics(u.getBaseFont());
        int uBaseline = PAD_Y + ufm.getAscent();
        int uy = uBaseline + UNDERLINE_GAP;
        int[] ulPx = rgb(ub, PAD_X + ufm.stringWidth("A") + 4, uy); // 空格区中部的下划线
        assert near(ulPx, theme().getTextPrimary(), 40)
                : "下划线应画在基线下方, expect " + hex(theme().getTextPrimary()) + " got " + hex(ulPx);
        int[] noUlPx = rgb(ub, PAD_X + ufm.stringWidth("A") + 4, uy + 3); // 下划线下方应无线
        assert !near(noUlPx, theme().getTextPrimary(), 40) : "下划线只应占 1px 粗细附近";

        // bold 笔画更粗：同字符 "l"（竖笔画），bold 墨量应大于 regular
        AstStyledLabel b1 = new AstStyledLabel("l");
        AstStyledLabel b2 = new AstStyledLabel("l");
        b2.addStyleRange(0, 1, StyleRange.builder().bold().build());
        assert inkRatio(b1) < inkRatio(b2) : "bold 字符墨量应大于 regular（字体派生生效）";

        // ---- 组⑤：单行声明（不折行）----
        AstStyledLabel longLabel = new AstStyledLabel("这是一段非常长的文本用于验证不折行单行声明 ABCDEFG 0123456789");
        int singleH = longLabel.getPreferredSize().height;
        FontMetrics lfm = longLabel.getFontMetrics(longLabel.getBaseFont());
        assert singleH == lfm.getHeight() + PAD_Y * 2
                : "长文本首选高应仍为一行, got " + singleH;
        longLabel.setSize(50, singleH); // 宽度远小于文本宽
        BufferedImage lb = snap(longLabel);
        assert lb.getWidth() == 50 && lb.getHeight() == singleH : "窄容器内不折行（高度不变）";

        // ---- 组⑤b：内容完整可见（首选高必须容得下 ascent + descent + 上下内边距）----
        AstStyledLabel padCheck = new AstStyledLabel("Ay");
        FontMetrics pfm = padCheck.getFontMetrics(padCheck.getBaseFont());
        assert padCheck.getPreferredSize().height >= PAD_Y * 2 + pfm.getAscent() + pfm.getDescent()
                : "首选高必须容得下完整字形与上下内边距, got " + padCheck.getPreferredSize().height;

        // ---- 组⑥：对比度（默认主题）----
        Color bgc = theme().getFillBlank();
        assertContrast(theme().getTextRegular(), bgc, "AstStyledLabel default-text");
        // 自检样式配色：反白段（fillBlank 文字 on textPrimary 底）
        assertContrast(theme().getFillBlank(), textPrimary, "AstStyledLabel styled-fg/bg");
        // 下划线样例（textPrimary 线 on fillBlank）；调用方自选 fg 的对比度由调用方负责（javadoc 已注明）
        assertContrast(theme().getTextPrimary(), bgc, "AstStyledLabel underline-fg");

        // dark 主题分支（切主题 + finally 恢复现场）
        String saved = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            Color dbg = theme().getFillBlank();
            assertContrast(theme().getTextRegular(), dbg, "AstStyledLabel[dark] default-text");
            assertContrast(theme().getFillBlank(), theme().getTextPrimary(),
                    "AstStyledLabel[dark] styled-fg/bg");
        } finally {
            if (!theme().getName().equals(saved)) {
                org.swelement.core.theme.ThemeManager.setCurrent(saved);
            }
        }
        assert saved.equals(theme().getName()) : "dark 自检应恢复原主题现场";

        // ---- 组⑦：W6 批次 B 字符定位 + 范围点击钉（T4）——getCharIndexAt 分段几何单元钉
        //      （段内/段界/左内边距外/文本末端外）+ addRangeClickListener Robot 钉：正钉
        //      （已知范围文字中点左键单击 → 恰派发一次、(字符序,范围对象) 一致）；范围外反钉
        //      （默认区间文字 → 不派发）；右键反钉；拖拽反钉（±40px release 不派发）。
        //      真窗（JFrame+pack 宿主）+ Robot 原生点击（AstChart ⑬ 先例形态，经
        //      AstHeatmap 矩阵件共用 helper）；命中点由 fontMetrics 分段宽度累加换算
        //      （与 paint/computeRuns 同源，不写死坐标）；finally 停泊光标。
        //      headless / Robot 不可用环境跳过（打印说明）。----
        {
            AstStyledLabel r = new AstStyledLabel("abcdef");
            StyleRange rRed = StyleRange.builder().fg(Color.RED).build();
            r.addStyleRange(2, 2, rRed);   // [2,4) red（组② 同构夹具）
            FontMetrics rfm = r.getFontMetrics(r.getBaseFont());
            int wAb = rfm.stringWidth("ab");
            int wC = rfm.stringWidth("c");
            int wAll = rfm.stringWidth("abcdef");
            // getCharIndexAt：段内字符 / 段首边界 / 左内边距外 / 文本末端外 / null
            assert r.getCharIndexAt(new java.awt.Point(PAD_X + wAb + wC / 2, 8)) == 2
                    : "⑦ 段内中点应定位字符 2";
            assert r.getCharIndexAt(new java.awt.Point(PAD_X + wAb + wC + rfm.stringWidth("d") / 2, 8)) == 3
                    : "⑦ 次段中点应定位字符 3";
            assert r.getCharIndexAt(new java.awt.Point(PAD_X - 1, 8)) == -1 : "⑦ 左内边距外应 -1";
            assert r.getCharIndexAt(new java.awt.Point(PAD_X + wAll + 5, 8)) == -1 : "⑦ 文本末端外应 -1";
            assert r.getCharIndexAt(null) == -1 : "⑦ null 应 -1";
            assert new AstStyledLabel().getCharIndexAt(new java.awt.Point(PAD_X, 4)) == -1
                    : "⑦ 空文本应 -1";
        }
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot7 = null;
            try {
                robot7 = new java.awt.Robot();
            } catch (java.awt.AWTException ex) {
                System.out.println("AstStyledLabel click pin skipped: Robot unavailable (" + ex + ")");
            }
            if (robot7 != null) {
                javax.swing.JFrame pinFrame7 = null;
                try {
                    robot7.setAutoDelay(40);
                    final AstStyledLabel pin = new AstStyledLabel("abcdef");
                    final StyleRange pinRed = StyleRange.builder().fg(Color.RED).build();
                    pin.addStyleRange(2, 2, pinRed);   // [2,4) red = "cd"
                    pinFrame7 = AstHeatmap.selfCheckMatrixHostFrame(pin);
                    for (int i = 0; i < 20 && !pin.isShowing(); i++) AstChart.pumpEdt();
                    assert pin.isShowing() : "⑦ 宿主窗应完成显示";
                    robot7.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 首轮屏上 paint 沉降
                    // 命中点：red 段首字符 'c' 的中点（分段宽度累加与 paint/computeRuns 同源）
                    FontMetrics pfm7 = pin.getFontMetrics(pin.getBaseFont());
                    final int redMidX = PAD_X + pfm7.stringWidth("ab") + pfm7.stringWidth("c") / 2;
                    final int midY7 = pin.getHeight() / 2;
                    assert pin.getCharIndexAt(new java.awt.Point(redMidX, midY7)) == 2
                            : "⑦ 前置：red 段中点应定位字符 2, got "
                              + pin.getCharIndexAt(new java.awt.Point(redMidX, midY7));
                    final java.util.List<Object[]> hits7 = java.util.Collections.synchronizedList(
                            new ArrayList<Object[]>());
                    final java.util.function.BiConsumer<Integer, StyleRange> held7 =
                            new java.util.function.BiConsumer<Integer, StyleRange>() {
                                public void accept(Integer idx, StyleRange range) {
                                    hits7.add(new Object[]{idx, range});
                                }
                            };
                    pin.addRangeClickListener(held7);
                    // 正钉：red 段中点左键单击 → 恰派发一次、(字符序, 范围对象) 一致
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot7, pin, redMidX, midY7,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑦ 正钉 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits7.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits7.size() == 1 : "⑦ 正钉：范围点击应恰派发一次, got " + hits7.size();
                    assert Integer.valueOf(2).equals(hits7.get(0)[0]) && pinRed == hits7.get(0)[1]
                            : "⑦ 正钉：(字符序,范围对象) 应为 (2, red), got (" + hits7.get(0)[0] + ","
                              + hits7.get(0)[1] + ")";
                    // 范围外反钉：默认区间 'a' 中点 → 不派发（普通文字不派发）
                    final int plainMidX = PAD_X + pfm.stringWidth("a") / 2;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot7, pin, plainMidX, midY,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑦ 范围外反钉 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits7.size() == 1 : "⑦ 范围外反钉：默认区间点击不应派发, got " + hits7.size();
                    // 右键反钉：red 段中点 BUTTON3 → 不派发
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot7, pin, redMidX, midY,
                            java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 0, 0)
                            : "⑦ 右键反钉 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits7.size() == 1 : "⑦ 右键反钉：右键点击不应派发, got " + hits7.size();
                    // 拖拽反钉：red 段中点 press 后拖出 40px 再 release → 不派发
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot7, pin, redMidX, midY,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 40, 0)
                            : "⑦ 拖拽反钉 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits7.size() == 1 : "⑦ 拖拽反钉：拖拽释放不应派发, got " + hits7.size();
                } finally {
                    if (pinFrame7 != null) {
                        AstChart.selfCheckParkCursor(robot7, pinFrame7); // 停泊纪律（AstChart ⑬）
                        pinFrame7.dispose();
                    }
                }
            }
        }

        // ---- 组⑧ W15-T3：setFont/setForeground 作基准 + 主题切换基准保留 ----
        {
            AstStyledLabel w15 = new AstStyledLabel("基准甲");
            Font themeBase = theme().getFontBase();
            // ① 未设置：回落主题 token（首选高 = fontBase 行高 + 上下内距）
            assert w15.getPreferredSize().height == w15.getFontMetrics(themeBase).getHeight() + PAD_Y * 2
                    : "⑧ 未设置字体应回落主题 fontBase, got " + w15.getPreferredSize().height;
            // ② setFont(大号) 作基准：首选高按用户字体度量
            Font bigW15 = themeBase.deriveFont(28f);
            assert w15.getFontMetrics(bigW15).getHeight() > w15.getFontMetrics(themeBase).getHeight()
                    : "⑧ 前置：大号字体行高应更大";
            w15.setFont(bigW15);
            assert w15.getPreferredSize().height == w15.getFontMetrics(bigW15).getHeight() + PAD_Y * 2
                    : "⑧ setFont 应作基准（首选高按用户字体）, got " + w15.getPreferredSize().height;
            // setFont(null) 清除恢复主题
            w15.setFont(null);
            assert w15.getPreferredSize().height == w15.getFontMetrics(themeBase).getHeight() + PAD_Y * 2
                    : "⑧ setFont(null) 应回落主题 fontBase";
            // ③ setForeground(绿) 作默认区间前景（无样式区间像素变绿）；null 清除回落 textRegular
            java.awt.Color greenW15 = new java.awt.Color(0, 150, 0);
            w15.setForeground(greenW15);
            Dimension pW15 = w15.getPreferredSize();
            w15.setSize(pW15.width, pW15.height);
            BufferedImage gw = snap(w15);
            assert hasPixelNear(gw, greenW15, 60) : "⑧ setForeground 应作默认区间前景（绿色像素）";
            w15.setForeground(null);
            BufferedImage gn = snap(w15);
            assert !hasPixelNear(gn, greenW15, 60) : "⑧ setForeground(null) 应清除（绿像素消失）";
            assert hasPixelNear(gn, theme().getTextRegular(), 60)
                    : "⑧ setForeground(null) 应回落主题 textRegular";
            // ④ 主题切换后用户基准保留（onThemeUpdated 不再强制重置——W15-T3 钉）
            w15.setForeground(greenW15);
            w15.setFont(bigW15);
            String saved8 = theme().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent(
                        "element-light".equals(saved8) ? "element-dark" : "element-light");
                assert w15.getPreferredSize().height == w15.getFontMetrics(bigW15).getHeight() + PAD_Y * 2
                        : "⑧ 主题切换后用户字体基准应保留（不得强制重置）, got " + w15.getPreferredSize().height;
                Dimension pw8 = w15.getPreferredSize();
                w15.setSize(pw8.width, pw8.height);
                BufferedImage g8 = snap(w15);
                assert hasPixelNear(g8, greenW15, 60) : "⑧ 主题切换后用户前景基准应保留（绿像素仍在）";
            } finally {
                if (!theme().getName().equals(saved8)) {
                    org.swelement.core.theme.ThemeManager.setCurrent(saved8);
                }
            }
            assert saved8.equals(theme().getName()) : "⑧ 主题现场应恢复";
        }

        System.out.println("AstStyledLabel self-check OK");
    }

    /** W15-T3 组⑧辅助：图中是否存在与 target 距离 ≤ tol 的不透明像素（逐通道距离）。 */
    private static boolean hasPixelNear(BufferedImage bi, Color target, int tol) {
        for (int y = 0; y < bi.getHeight(); y++) {
            for (int x = 0; x < bi.getWidth(); x++) {
                int px = bi.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 60) continue;
                if (Math.abs(((px >> 16) & 0xFF) - target.getRed()) <= tol
                        && Math.abs(((px >> 8) & 0xFF) - target.getGreen()) <= tol
                        && Math.abs((px & 0xFF) - target.getBlue()) <= tol) return true;
            }
        }
        return false;
    }

    // ==================== 自检辅助 ====================

    /** 字符墨量占比（非透明像素比例）：bold 与 regular 同字符对比，验证字体派生生效。 */
    private static double inkRatio(AstStyledLabel label) {
        Dimension ps = label.getPreferredSize();
        label.setSize(ps.width, ps.height);
        BufferedImage bi = snap(label);
        int ink = 0;
        for (int y = 0; y < bi.getHeight(); y++)
            for (int x = 0; x < bi.getWidth(); x++)
                if (((bi.getRGB(x, y) >>> 24) & 0xFF) > 40) ink++;
        return (double) ink / (bi.getWidth() * bi.getHeight());
    }

    private static BufferedImage snap(AstStyledLabel comp) {
        BufferedImage bi = new BufferedImage(Math.max(1, comp.getWidth()), Math.max(1, comp.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D gx = bi.createGraphics();
        comp.paint(gx);
        gx.dispose();
        return bi;
    }

    private static int[] rgb(BufferedImage bi, int x, int y) {
        int px = bi.getRGB(x, y);
        return new int[] { (px >> 16) & 0xFF, (px >> 8) & 0xFF, px & 0xFF };
    }

    private static boolean near(int[] a, Color b, int tol) {
        return Math.abs(a[0] - b.getRed()) <= tol
                && Math.abs(a[1] - b.getGreen()) <= tol
                && Math.abs(a[2] - b.getBlue()) <= tol;
    }

    private static String hex(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    private static String hex(int[] c) {
        return String.format("#%02X%02X%02X", c[0], c[1], c[2]);
    }

    /**
     * 程序入口：运行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstStyledLabel("自检").selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：标签。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.LABEL;
    }
}
