package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;

import javax.swing.event.ChangeListener;
import javax.swing.event.EventListenerList;

/**
 * 进度条组件 — Element UI Progress 的 Java Swing 实现。
 * <p>
 * 显示一个带平滑填充动画的进度条，支持数值文字显示。
 * 进度值范围为 0~100，超出范围自动钳制。
 * </p>
 *
 * <p>用法示例：</p>
 * <pre>{@code
 * AstProgress progress = new AstProgress(60);
 * progress.setShowText(true);
 * progress.addChangeListener(e -> System.out.println("进度: " + progress.getValue()));
 * progress.setValue(80); // 带动画过渡到 80%
 * }</pre>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>继承 AstDisplayComponent，使用框架统一的主题与动画系统</li>
 *   <li>填充动画 300ms easeOut，视觉平滑</li>
 *   <li>默认尺寸 320×20，可通过 preferredSize 自定义</li>
 *   <li>所有状态满足 WCAG 2.1 AA 对比度要求</li>
 * </ul>
 */
public class AstProgress extends AstDisplayComponent {
    /** 状态变化监听器列表。 */
    private final EventListenerList listenerList = new EventListenerList();
    /** 当前进度值（0~100）。 */
    private int value;
    /** 是否在进度条右侧显示百分比文字。 */
    private boolean showText = true;

    /**
     * 初始化组件：注册填充动画通道（M3#16：填充条带脏区）。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("fill", theme().getAnimSlow(), Easing::easeOut, this::fillDirtyBounds);
    }

    /**
     * 填充条脏区（M3#16，fill 通道）：填充沿轨道伸缩，视觉变化 = 填充前缘推移——
     * 当前填充矩形（增/缩的旧前缘由管理器 per-channel 并集记忆覆盖；setValue 时的
     * 文字更新走整绘）。y/宽与 paintComponent 同式（y=(h-6)/2，fillW=round(trackW×p)）。
     *
     * @return 填充矩形；未布局/零填充返回 null（整绘兜底）
     */
    Rectangle fillDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0) return null;
        int textW = showText ? 48 : 0;
        int trackW = getWidth() - textW;
        int y = (getHeight() - 6) / 2;
        int fillW = Math.round(trackW * anim.getProgress("fill"));
        if (fillW <= 0) return null;
        return new Rectangle(0, y, fillW, 6);
    }

    /**
     * 创建默认进度条，初始值为 0。
     */
    public AstProgress() {
        setPreferredSize(new Dimension(320, 20));
    }

    /**
     * 创建指定初始值的进度条。
     *
     * @param initialValue 初始进度值（0~100），超出范围自动钳制
     */
    public AstProgress(int initialValue) {
        this();
        setValue(initialValue);
    }

    /**
     * 获取当前进度值。
     *
     * @return 当前进度值（0~100）
     */
    public int getValue() { return value; }

    /**
     * 设置进度值，自动钳制到 0~100 范围，并触发平滑动画过渡。
     * 值变化时通知所有 ChangeListener。
     *
     * @param v 目标进度值
     */
    public void setValue(int v) {
        int old = value;
        value = Math.max(0, Math.min(100, v));
        anim.goTo("fill", value / 100f);
        repaint();
        if (old != value) fireStateChanged();
    }

    /**
     * 设置是否显示百分比文字。
     *
     * @param b true 显示，false 隐藏
     */
    public void setShowText(boolean b) { showText = b; repaint(); }

    /**
     * @return 是否显示百分比文字
     */
    public boolean isShowText() { return showText; }

    /**
     * 添加进度变化监听器。
     *
     * @param l 变化监听器
     */
    public void addChangeListener(ChangeListener l) { listenerList.add(ChangeListener.class, l); }

    /**
     * 移除进度变化监听器。
     *
     * @param l 要移除的监听器
     */
    public void removeChangeListener(ChangeListener l) { listenerList.remove(ChangeListener.class, l); }

    /**
     * 触发状态变化事件，通知所有已注册的 ChangeListener。
     */
    private void fireStateChanged() {
        ChangeListener[] ls = listenerList.getListeners(ChangeListener.class);
        if (ls.length == 0) return;
        javax.swing.event.ChangeEvent ev = new javax.swing.event.ChangeEvent(this);
        for (ChangeListener l : ls) l.stateChanged(ev);
    }

    /**
     * 轨道底色（Wave3 ⑥ N6，1.4.11 ≥3:1）：轨道族 token {@code getTrackBg()}——
     * 原 borderLighter 直用对白底仅 1.16:1（dark 1.53:1），底槽是进度量程的图形载体；
     * 也是填充条的最不利相邻面。派生后仍是"浅灰底槽"观感（light ≈#939599）。
     *
     * @return 当前主题的轨道底色（不透明派生墨）
     */
    private Color trackColor() { return theme().getTrackBg(); }

    /**
     * 轨道对照面：轨道色合成到 fillBlank（卡片面）后的实际可见色。
     * <p>填充条 ink 派生与 selfCheck 断言共用本口径（同 AstCircularProgress.trackRef）。</p>
     *
     * @return 轨道的实际可见色（不透明）
     */
    private Color trackRef() {
        return trackRef(theme());
    }

    /**
     * 指定主题下的轨道对照面（{@link #trackRef()} 的主题参数化口径）：派生缓存按主题实例
     * 键控，派生函数须对显式主题求值（Wave4 B2）。
     *
     * @param t 求值主题
     * @return 该主题下轨道的实际可见色（不透明）
     */
    private static Color trackRef(Theme t) {
        return org.swelement.core.ElementTheme.composite(t.getTrackBg(), t.getFillBlank());
    }

    /**
     * 百分比文字 ink：textRegular token。
     * <p>light 主题该 token 即 {@code #606266}，与旧硬编码逐像素一致（零变化）；
     * dark 系主题自然取到亮文字（旧硬编码 #606266 对 #141414 仅 3.07:1，
     * 低于 WCAG AA 正文 4.5:1，此即本次 token 化的动因）。
     * token 带 alpha 时绘制直接合成在卡片面上（同 AstCircularProgress 口径）。</p>
     *
     * @return 当前主题的百分比文字色
     */
    private Color textInk() { return theme().getTextRegular(); }

    /**
     * 百分比文字对照面：textRegular 合成到 fillBlank（卡片面）后的实际可见色。
     * <p>带 alpha 的 textRegular 直接算亮度会虚高，断言前必须先合成
     * （口径同 {@link #trackRef()} 与 ElementTheme.composite 的 javadoc）。</p>
     *
     * @return 文字的实际可见色（不透明）
     */
    private Color textRef() {
        return org.swelement.core.ElementTheme.composite(theme().getTextRegular(), theme().getFillBlank());
    }

    /**
     * 填充条 ink 派生缓存的键（Wave4 B2）：缓存所依的主题实例（<b>身份</b>比较）。
     * <p>派生（{@link #deriveBarInk(Theme)}）是主题 token 的纯函数（primary / trackBg /
     * fillBlank / isDark，无实例级取色入参）——本组件无取色 setter，按主题实例缓存即完备
     * （AstColorPicker.svCache 键值字段同款）。失效两道：① {@link #barInk()} 每次取用按
     * 身份校验本键——组件出层期间（{@code removeNotify} 已摘除主题广播监听）发生的主题
     * 切换收不到 {@link #onThemeUpdated}，身份键保证重新入层后首帧即取新值；②
     * {@link #onThemeUpdated} 置空 {@link #barInkCache}——同实例重播（如
     * {@code ThemeManager.setDensity}）同样重派生。</p>
     */
    private transient Theme barInkTheme;

    /** 填充条 ink 派生缓存值（键见 {@link #barInkTheme}）；null = 未派生 / 已失效。 */
    private transient Color barInkCache;

    /**
     * 填充条 ink（Wave3 ⑥ N6 重派生）：primary 派生到对轨道 ≥3.0:1（WCAG 1.4.11）。
     * <p>showText 时百分比文字与填充条表达同一信息（冗余豁免口径），
     * 但 showText(false) 时填充条是唯一进度指示，故统一按达标派生。派生公式见
     * {@link #deriveBarInk(Theme)}。</p>
     * <p>Wave4 B2 memo 化：paint 每帧取用，原实现逐帧重跑 ×0.9 循环（每轮一次 composite、
     * 一次 new Color、一组对比度幂运算）；现按主题实例缓存，命中路径 = 取当前主题 + 引用
     * 比较，零派生零分配（失效口径见 {@link #barInkTheme}）。</p>
     *
     * @return 派生后的填充条 ink（同主题下恒为同一实例）
     */
    private Color barInk() {
        Theme t = theme();
        Color c = barInkCache;
        if (c == null || barInkTheme != t) {
            c = deriveBarInk(t);
            barInkCache = c;
            barInkTheme = t;
        }
        return c;
    }

    /**
     * 填充条 ink 派生公式（纯函数，只读入参主题的 token）。
     * <p>N6 后轨道为中灰派生墨，light 下 ensureContrast 会把 primary 推向白侧（近白填充
     * 观感错误），唯一正确方向是向黑深化（×0.9 循环，AstTriStateCheckBox.checkedFill
     * 先例，与 AstSlider.trackInk 同族观感）；dark 下轨道偏暗，ensureContrast 自动向白
     * 分支派生（亮蓝填充）。</p>
     * <p>兜底（Wave4 B2）：向黑深化只对「轨道比主色亮」的主题有解——自定义主题未覆写
     * {@code isDark()}（接口默认 false）却配深色轨道时，深化越走越贴近轨道，16 步后仍
     * 不达标。此时改由 {@code ensureContrast} 从 primary 原色按轨道明暗自选方向强制派生
     * （深化 16 步仍不达标 ⟹ 轨道亮度低于约 0.19 ⟹ 向白方向必可达 3:1——故 light 分支
     * 兜底后对任意主题恒 ≥3:1）。两内置主题不触发兜底，派生值与 Wave3 逐位一致。</p>
     *
     * @param t 求值主题
     * @return 填充条 ink——对内置两主题轨道 ≥3.0:1（light 分支兜底后对任意主题恒达标）；
     *         极端自定义主题（dark 分支）见循环兜底——ensureContrast 40 步上限内取最接近者
     */
    private static Color deriveBarInk(Theme t) {
        Color primary = t.getPrimary();
        Color ref = trackRef(t);
        if (t.isDark()) {
            return org.swelement.core.ElementTheme.ensureContrastMemo(primary, ref, 3.0f);
        }
        Color c = primary;
        int guard = 0;
        while (org.swelement.core.ElementTheme.contrastRatio(c, ref) < 3.0f && guard++ < 16) {
            c = new Color(Math.max(0, Math.round(c.getRed() * 0.9f)),
                    Math.max(0, Math.round(c.getGreen() * 0.9f)),
                    Math.max(0, Math.round(c.getBlue() * 0.9f)));
        }
        if (org.swelement.core.ElementTheme.contrastRatio(c, ref) < 3.0f) {
            c = org.swelement.core.ElementTheme.ensureContrast(primary, ref, 3.0f);   // 兜底：向黑深化不可达
        }
        return c;
    }

    /**
     * 主题变更：置空填充条 ink 缓存（Wave4 B2 失效点之二——跨实例切换另有 {@link #barInk()}
     * 的身份键兜住，此处覆盖同实例重播），再走基类重绘。
     */
    @Override
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        barInkCache = null;
        super.onThemeUpdated(oldTheme, newTheme);
    }

    /**
     * 绘制进度条：背景轨道 + 填充条 + 可选百分比文字。
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float shown = anim.getProgress("fill");
        // S2：轨道↔文字 6→8（sm token）；textW 预留同步 46→48（+2），文字起点 trackW+gap 公式不变
        int gap = theme().getSpaceSm();
        int textW = showText ? 48 : 0;
        int trackW = getWidth() - textW;
        int y = (getHeight() - 6) / 2;
        g2.setColor(trackColor());
        g2.fillRoundRect(0, y, trackW, 6, 6, 6);
        int fillW = Math.round(trackW * shown);
        g2.setColor(barInk());
        g2.fillRoundRect(0, y, fillW, 6, 6, 6);
        if (showText) {
            g2.setColor(textInk());
            Font f = theme().getFontSmall();
            g2.setFont(f);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(value + "%", trackW + gap, (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
        }
        g2.dispose();
    }

    /**
     * 自检：验证尺寸、值钳制、对比度等。
     */
    @Override
    protected void selfCheck() {
        AstProgress p = new AstProgress();
        assert p.getPreferredSize().width == 320 : "default width";
        assert p.getPreferredSize().height == 20 : "default height";
        p.setValue(50);
        assert p.getValue() == 50 : "setValue";
        p.setValue(200);
        assert p.getValue() == 100 : "setValue clamps to 100";
        p.setValue(-10);
        assert p.getValue() == 0 : "setValue clamps to 0";

        // ---- 四主题对比度矩阵：非文字（WCAG 1.4.11 ≥3.0）进度条填充 vs 相邻轨道
        //      （对照面用 trackRef 实际可见色；dark 系轨道随主题变暗后 ink 重派生）；
        //      正文（WCAG AA 4.5）百分比文字 vs 卡片面（textRef 先合成 alpha）----
        String savedProgressTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(barInk(), trackRef(), tn + " progress 填充条 on 轨道", 3.0f);
                // Wave3 ⑥ N6：底槽本身对卡片面 ≥3:1（原 borderLighter 直用 1.16/1.53 不达标）
                assertContrast(trackColor(), theme().getFillBlank(),
                        tn + " progress 底槽 on 卡片面 (1.4.11)", 3.0f);
                // 百分比文字对卡片面 ≥4.5:1（textRegular 带 alpha 时先合成再断言）
                assertContrast(textRef(), theme().getFillBlank(), tn + " progress 百分比文字 on 卡片面");
                // Wave3 ⑥ 起轨道底=派生墨（light 有意视觉变化），双主题均不得残留旧硬编码浅灰
                assert trackColor().getRGB() != new Color(0xEBEEF5).getRGB()
                        : tn + " 轨道底不得残留 light 硬编码 #EBEEF5（1.16:1 级不达标）";
                if (tn.equals("element-light")) {
                    assert theme().getTextRegular().getRGB() == new Color(0x606266).getRGB()
                            : "element-light textRegular 应等于旧硬编码 #606266（零变化），got " + theme().getTextRegular();
                }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedProgressTheme);
        }
        assert savedProgressTheme.equals(theme().getName()) : "AstProgress 自检应恢复原主题现场";

        // ---- Wave4 B2：barInk 派生 memo 化 + 兜底。派生是主题 token 的纯函数，原实现每帧
        //      paint 重跑 ×0.9 循环（逐轮 composite + new Color + 对比度幂运算）。五钉：
        //      ① 同主题连取同实例（命中路径零派生零分配——ThemeManager 测试 12.55 同款口径）；
        //      ② 切主题后取新值（与当场重派生逐位相等，且明暗两值不同——失效钉有判别力）；
        //      ③ 出层期切主题仍取新值：removeNotify 已摘除主题广播监听，收不到
        //         onThemeUpdated——只靠广播置空会返回旧主题的陈旧墨（主题实例身份键的判别钉）；
        //      ④ 同实例重播（setDensity 即 old==new==当前主题）经 onThemeUpdated 置空后重派生
        //         （light 派生每次产出新实例——以身份变化观测重派生）；
        //      ⑤ 兜底：light 标记 + 深色轨道 + 深色主色的极端自定义主题——向黑深化越走越贴近
        //         深轨道，16 步不可达 3:1，强制 ensureContrast 派生后达标 ----
        {
            String savedMemoTheme = theme().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                AstProgress mp = new AstProgress();
                Color lightInk = mp.barInk();
                assert lightInk == mp.barInk() : "B2① 同主题连取应为同一实例（memo 命中零分配）";
                assert lightInk.getRGB() == deriveBarInk(theme()).getRGB()
                        : "B2① 缓存值应与当场派生逐位相等, got " + lightInk;
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                Color darkInk = mp.barInk();
                assert darkInk.getRGB() == deriveBarInk(theme()).getRGB()
                        : "B2② 切主题后应取新主题派生值（缓存已失效）, got " + darkInk;
                assert darkInk.getRGB() != lightInk.getRGB()
                        : "B2② 前置：明暗两主题派生值应不同（否则失效钉无判别力）";
                assert darkInk == mp.barInk() : "B2② 新主题下同样命中缓存";
                mp.removeNotify();   // 出层：基类摘除主题广播监听（此后收不到 onThemeUpdated）
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                Color relit = mp.barInk();
                assert relit.getRGB() == lightInk.getRGB()
                        : "B2③ 出层期切主题后仍应取新主题值（主题实例身份键）, got " + relit;
                assert deriveBarInk(theme()) != deriveBarInk(theme())
                        : "B2④ 前置：light 派生每次产出新实例（身份变化可观测重派生）";
                mp.onThemeUpdated(theme(), theme());   // 同实例重播（setDensity 口径：old==new）
                assert mp.barInk() != relit && mp.barInk().getRGB() == relit.getRGB()
                        : "B2④ 同实例重播后应重派生（onThemeUpdated 置空缓存）、值不变";
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedMemoTheme);
            }
            assert savedMemoTheme.equals(theme().getName()) : "AstProgress B2 钉后主题现场应恢复";

            Theme extreme = new org.swelement.core.theme.ElementLightTheme() {
                /** 极端主题探针：深色主色（对深轨道初始即不达标，循环会启动）。 */
                @Override public Color getPrimary() { return new Color(0x1A, 0x3A, 0x6B); }
                /** 极端主题探针：light 标记下的深色轨道（向黑深化永不可达 3:1）。 */
                @Override public Color getTrackBg() { return new Color(0x20, 0x20, 0x20); }
            };
            Color extremeRef = trackRef(extreme);
            assert !extreme.isDark() : "B2⑤ 前置：探针主题走 light 分支（×0.9 循环）";
            assert org.swelement.core.ElementTheme.contrastRatio(extreme.getPrimary(), extremeRef) < 3.0f
                    : "B2⑤ 前置：主色对深轨道初始不达标";
            assertContrast(deriveBarInk(extreme), extremeRef,
                    "progress 填充条兜底（极端自定义主题）on 轨道", 3.0f);
        }

        // ---- M3#16 fill 通道脏区像素不变：两帧差分 confined + 双路等价（同前帧，脏区内逐位） ----
        {
            AstProgress fp = new AstProgress(60);
            fp.setSize(320, 20);
            fp.anim.get("fill").go(0.3f, 1f);
            fp.anim.get("fill").stop();   // 冻结起点帧值，隔离真实时钟 tick
            Rectangle r1 = fp.fillDirtyBounds();
            java.awt.image.BufferedImage i1 = new java.awt.image.BufferedImage(
                    320, 20, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g1 = i1.createGraphics();
            try { fp.paint(g1); } finally { g1.dispose(); }
            fp.anim.get("fill").go(0.65f, 1f);
            fp.anim.get("fill").stop();   // 冻结推进帧值
            Rectangle r2 = fp.fillDirtyBounds();
            java.awt.image.BufferedImage i2f = new java.awt.image.BufferedImage(
                    320, 20, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gf = i2f.createGraphics();
            try { fp.paint(gf); } finally { gf.dispose(); }
            Rectangle dirty = r1.union(r2);
            assert AstTabs.diffConfined(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "progress 两帧差分应限于填充带 " + dirty;
            assert AstTabs.anyDiff(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "progress 填充前缘应在脏区内产生实际差异";
            // 双路等价：同前帧内容下，整绘路 vs 裁剪路在脏区内逐位一致（文字带外 AA 累积
            // 属真实全量重绘同样存在的既有属性，见 AstTabs.samePixelsInRect 注释）
            java.awt.image.BufferedImage i2 = new java.awt.image.BufferedImage(
                    320, 20, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = i2.createGraphics();
            g2.drawImage(i1, 0, 0, null);
            try { fp.paint(g2); } finally { g2.dispose(); }
            java.awt.image.BufferedImage i3 = new java.awt.image.BufferedImage(
                    320, 20, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g3 = i3.createGraphics();
            g3.drawImage(i1, 0, 0, null);
            g3.setClip(dirty);
            try { fp.paint(g3); } finally { g3.dispose(); }
            assert AstTabs.samePixelsInRect(i2, i3, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "progress 填充带裁剪重绘应与整绘（同前帧）逐位一致";
            fp.anim.stopAll();
        }

        System.out.println("AstProgress self-check OK");
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstProgress().selfCheck();
    }
}
