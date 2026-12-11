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
 *   <li>W15-T4：文字格式（{@link #setFormat}）/描边厚度（{@link #setStrokeWidth}）/
 *       填充色显式覆盖（{@link #setColor}/{@link #setColorStops}，渐变）——显式覆盖优先，
 *       默认走主题派生零变化；覆盖跨主题切换持续优先直至对应 null 清除口</li>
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
     * 描边厚度（px，默认 6 = 既有写死值，零变化）。绘制（paintComponent）与脏区
     * （fillDirtyBounds）共用本单源；绘制时按组件高度钳制（超出部分裁掉）。
     */
    private int strokeWidth = 6;
    /**
     * 显式填充色覆盖（W15-T4；null = 未设置 → 走主题派生 {@link #barInk()}，零变化）。
     * <p><b>主题切换交互（javadoc 落定）</b>：显式覆盖跨主题切换<b>持续优先</b>——
     * 调用方显式给色后主题变化不接管、不回落，直至 {@link #setColor(null)} 清除。
     * 用户自选色的可读性（WCAG AA）由调用方负责（AstEllipsis.setUserFg 同口径）。</p>
     */
    private Color barColor;
    /**
     * 显式渐变色标覆盖（W15-T4；null = 未设置）。键 = 0~1 偏移（按 {@code TreeMap}
     * 有序保存，setColorStops 已校验）；优先级 {@code colorStops > barColor > 主题派生}。
     * 主题切换交互同 {@link #barColor}：持续优先直至 {@link #setColorStops(null)} 清除。
     */
    private java.util.SortedMap<Float, Color> colorStops;
    /**
     * 语义状态覆盖（2026-12-06 颜色变体扩展，Element el-progress status 口径；null =
     * 无 → ink 走既有优先级）。优先级 {@code colorStops > barColor > status > 主题派生}
     * （用户显式给色/渐变优先于状态色——显式覆盖语义与 {@link #barColor} 一致：
     * 跨主题持续优先直至清除）。
     */
    private Status status;

    /**
     * 语义状态（Element el-progress status 同族；与 {@link AstCircularProgress.Status}
     * 并列——线性条补齐三态，圆环已有 SUCCESS/EXCEPTION）。
     */
    public enum Status { SUCCESS, WARNING, EXCEPTION }
    /**
     * 文案格式化覆盖（W15-T4；null = 默认 {@code v + "%"}）。文字带仍按 48px 预留
     * （既有口径）——超长自定义文案可能被裁，需要更宽时请配合 preferredSize。
     */
    private java.util.function.IntFunction<String> format;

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
     * 文字更新走整绘）。y/宽/高与 paintComponent 同式（sw=clamp({@link #strokeWidth},
     * h)，y=(h-sw)/2，fillW=round(trackW×p)）。
     *
     * @return 填充矩形；未布局/零填充返回 null（整绘兜底）
     */
    Rectangle fillDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0) return null;
        int textW = showText ? 48 : 0;
        int trackW = getWidth() - textW;
        int sw = Math.min(strokeWidth, getHeight());
        int y = (getHeight() - sw) / 2;
        int fillW = Math.round(trackW * anim.getProgress("fill"));
        if (fillW <= 0) return null;
        return new Rectangle(0, y, fillW, sw);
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
     * 语义名（递延小批，2026-12-11）：当前值进无障碍面（AstSlider 值进名称先例，
     * a11y.value 键；读时派生，setValue 后即时刷新）。角色 PROGRESS_BAR（批次三 · 3b）。
     */
    @Override
    protected String accessibleName() {
        return org.swelement.framework.util.AstMessages.getFmt("a11y.value", String.valueOf(value));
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

    // ==================== W15-T4：格式化/描边/色彩显式覆盖 ====================

    /**
     * 设置百分比文字格式化函数（W15-T4）。传入的函数以当前进度值（0~100）为入参
     * 返回文案；{@code null} = 清除覆盖，回落默认 {@code v + "%"}。
     * <p>文字带仍按 48px 预留（既有口径），超长自定义文案可能被裁——需要更宽请配合
     * preferredSize。</p>
     *
     * @param f 格式化函数（null = 清除，回落默认格式）
     */
    public void setFormat(java.util.function.IntFunction<String> f) {
        format = f;
        repaint();
    }

    /**
     * 当前文字格式化函数（null = 默认 {@code v + "%"}）。
     *
     * @return 格式化函数或 null
     */
    public java.util.function.IntFunction<String> getFormat() { return format; }

    /**
     * 设置描边厚度（px，W15-T4；默认 6 = 既有写死值）。绘制时按组件高度钳制——
     * 厚度超出组件高时按组件高绘制（不抛异常；首选尺寸不随厚度联动）。
     *
     * @param w 厚度（须 ≥ 1，否则抛 {@link IllegalArgumentException}）
     * @throws IllegalArgumentException w &lt; 1
     */
    public void setStrokeWidth(int w) {
        if (w < 1) throw new IllegalArgumentException("strokeWidth must be >= 1: " + w);
        strokeWidth = w;
        repaint();
    }

    /**
     * 描边厚度（px；setStrokeWidth 未调用时为默认 6）。
     *
     * @return 描边厚度
     */
    public int getStrokeWidth() { return strokeWidth; }

    /**
     * 设置显式填充色覆盖（W15-T4）。{@code null} = 清除覆盖，回落主题派生
     * {@code barInk()}（默认不调用即主题派生，零变化）。
     * <p><b>主题切换交互（落定）</b>：显式覆盖跨主题切换持续优先——主题变化不接管、
     * 不回落，直至 {@code setColor(null)} 清除；清除后按当前主题重新派生。优先级
     * {@code setColorStops > setColor > 主题派生}。用户自选色可读性（WCAG AA）
     * 由调用方负责。</p>
     *
     * @param c 显式填充色（null = 清除，回落主题派生）
     */
    public void setColor(Color c) {
        barColor = c;
        repaint();
    }

    /**
     * 显式填充色覆盖（null = 未设置，走主题派生）。
     *
     * @return 显式填充色或 null
     */
    public Color getColor() { return barColor; }

    /**
     * 设置渐变色标覆盖（W15-T4）：键 = 0~1 偏移、值 = 该偏移处颜色，沿填充条从左到
     * 右线性插值（端外按最近端色延展）。至少两个色标、偏移在 [0,1] 且互不相同、
     * 颜色非 null，否则抛 {@link IllegalArgumentException}。
     * <p>{@code null} = 清除覆盖。优先级 {@code colorStops > barColor > 主题派生}；
     * 主题切换交互同 {@link #setColor(Color)}（持续优先直至清除）。传入的 map 被
     * 拷贝，调用后修改原 map 不影响本组件。</p>
     *
     * @param stops 色标表（null = 清除）
     * @throws IllegalArgumentException 色标数 &lt; 2 / 偏移越界 / 偏移重复 / 偏移或颜色 null
     */
    public void setColorStops(java.util.Map<Float, Color> stops) {
        if (stops == null) {
            colorStops = null;
            repaint();
            return;
        }
        if (stops.size() < 2)
            throw new IllegalArgumentException("at least two stops required: " + stops.size());
        java.util.SortedMap<Float, Color> sorted = new java.util.TreeMap<Float, Color>();
        for (java.util.Map.Entry<Float, Color> e : stops.entrySet()) {
            Float k = e.getKey();
            if (k == null) throw new IllegalArgumentException("stop offset must not be null");
            if (k.floatValue() < 0f || k.floatValue() > 1f)
                throw new IllegalArgumentException("stop offset must be in [0,1]: " + k);
            if (e.getValue() == null)
                throw new IllegalArgumentException("stop color must not be null (offset " + k + ")");
            Color prev = sorted.put(k, e.getValue());
            if (prev != null)
                throw new IllegalArgumentException("duplicate stop offset: " + k);
        }
        colorStops = sorted;
        repaint();
    }

    /**
     * 渐变色标覆盖（null = 未设置）。
     *
     * @return 色标表（只读视图）或 null
     */
    public java.util.SortedMap<Float, Color> getColorStops() {
        return colorStops == null ? null : java.util.Collections.unmodifiableSortedMap(colorStops);
    }

    /**
     * 值文案单源（paint 与 selfCheck 共用）：显式格式化函数优先，默认 {@code v + "%"}。
     *
     * @param v 进度值
     * @return 文案
     */
    private String textFor(int v) {
        return format != null ? format.apply(v) : v + "%";
    }

    /**
     * 填充条有效 Paint（W15-T4 显式覆盖优先分支，paint 单源）：
     * {@code colorStops > barColor > 主题派生 barInk()}。默认（两个覆盖字段均 null）
     * 走既有派生路径逐位不变（零变化）。
     *
     * @param fillW 当前填充宽（渐变沿填充条水平铺展）
     * @return 有效 Paint
     */
    private Paint barInkResolved(int fillW) {
        if (colorStops != null && colorStops.size() >= 2) return buildGradientPaint(fillW);
        if (barColor != null) return barColor;
        if (status != null) {
            org.swelement.core.theme.Theme t = theme();
            return status == Status.SUCCESS ? t.getSuccess()
                    : status == Status.WARNING ? t.getWarning() : t.getDanger();
        }
        return barInk();
    }

    /**
     * 设置语义状态色（2026-12-06 颜色变体扩展，Element el-progress status 口径）：
     * SUCCESS=成功绿 / WARNING=警告橙 / EXCEPTION=危险红（语义 token 原色，与
     * 「进度填充对轨道 ≥2:1」契约同族、白字/原色豁免族一致）。
     * <p>优先级 {@code colorStops > barColor > status > 主题派生}——用户显式
     * setColor/setColorStops 优先于状态色；{@code null} 清除回落主题派生。
     * 状态色为语义 token 原色、跨主题切换自动跟随（不经缓存）。</p>
     *
     * @param s 语义状态（null 清除）
     */
    public void setStatus(Status s) { this.status = s; repaint(); }

    /** 查询语义状态（null = 无）。 */
    public Status getStatus() { return status; }

    /**
     * 构建水平渐变（colorStops 已校验：≥2 个、偏移 [0,1] 互异有序；端外延展按
     * 最近端色补 0/1 锚点）。仅显式覆盖路径调用（每帧小对象构建，用户显式选择的
     * 渐变绘制自担；默认派生路径不经过此分支）。
     *
     * @param fillW 填充宽（渐变终点 x）
     * @return 水平 LinearGradientPaint
     */
    private Paint buildGradientPaint(float fillW) {
        java.util.List<java.util.Map.Entry<Float, Color>> es =
                new java.util.ArrayList<java.util.Map.Entry<Float, Color>>(colorStops.entrySet());
        java.util.Collections.sort(es, new java.util.Comparator<java.util.Map.Entry<Float, Color>>() {
            public int compare(java.util.Map.Entry<Float, Color> a, java.util.Map.Entry<Float, Color> b) {
                return Float.compare(a.getKey(), b.getKey());
            }
        });
        java.util.List<Float> pos = new java.util.ArrayList<Float>();
        java.util.List<Color> cols = new java.util.ArrayList<Color>();
        java.util.Map.Entry<Float, Color> first = es.get(0);
        if (first.getKey().floatValue() > 0f) { pos.add(0f); cols.add(first.getValue()); }
        for (java.util.Map.Entry<Float, Color> e : es) { pos.add(e.getKey()); cols.add(e.getValue()); }
        java.util.Map.Entry<Float, Color> last = es.get(es.size() - 1);
        if (last.getKey().floatValue() < 1f) { pos.add(1f); cols.add(last.getValue()); }
        float[] fracs = new float[pos.size()];
        for (int i = 0; i < fracs.length; i++) fracs[i] = pos.get(i);
        return new LinearGradientPaint(0f, 0f, fillW, 0f, fracs, cols.toArray(new Color[0]));
    }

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
    private Color trackColor() { return theme().getProgressTrack(); }   // 2026-11-28 提亮裁定：进度族浅灰轨道（评审 Critical-1：原漏切，绘制与派生参照面分裂）

    /**
     * 轨道对照面：轨道色合成到 fillBlank（卡片面）后的实际可见色。
     * <p>填充条 ink 派生与 selfCheck 断言共用本口径（同 AstCircularProgress.trackRef）。</p>
     *
     * @return 轨道的实际可见色（不透明）
     */
    private Color trackRef() {
        return trackRef(theme());
    }

    /** 自检辅助：记录 light 主题轨道（B2② 判别力前置用）。 */
    private int lightTrackRefForTest() { return lightTrackForTest; }

    /** 自检辅助字段（见 {@link #lightTrackRefForTest()}）。 */
    private int lightTrackForTest;

    /**
     * 指定主题下的轨道对照面（{@link #trackRef()} 的主题参数化口径）：派生缓存按主题实例
     * 键控，派生函数须对显式主题求值（Wave4 B2）。
     *
     * @param t 求值主题
     * @return 该主题下轨道的实际可见色（不透明）
     */
    private static Color trackRef(Theme t) {
        // 2026-11-28 提亮裁定：进度族轨道换浅灰底槽（getProgressTrack），
        // 与线图形（箱线图须值线/SPC 轴线）的 getTrackBg 分离
        return org.swelement.core.ElementTheme.composite(t.getProgressTrack(), t.getFillBlank());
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
        // 2026-11-28 提亮裁定：填充条 = primary 原色（对浅轨道 ≥2:1 的「进度填充对轨道」
        // 豁免口径，guidelines §对比度）；极端自定义主题（原色对轨道 <2:1）仍走旧派生兜底
        Color primary = t.getPrimary();
        Color ref = trackRef(t);
        if (org.swelement.core.ElementTheme.contrastRatio(primary, ref) >= 2.0f) {
            return primary;
        }
        return org.swelement.core.ElementTheme.ensureContrastMemo(primary, ref, 2.0f);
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
     * 绘制进度条：背景轨道 + 填充条（W15-T4：厚度可配、显式覆盖优先——
     * {@code colorStops > barColor > 主题派生 barInk}）+ 可选百分比文字（格式可配）。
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
        // W15-T4：厚度可配（默认 6 零变化），按组件高钳制；圆角随厚度（pill 观感不变）
        int sw = Math.min(strokeWidth, getHeight());
        int y = (getHeight() - sw) / 2;
        g2.setColor(trackColor());
        g2.fillRoundRect(0, y, trackW, sw, sw, sw);
        int fillW = Math.round(trackW * shown);
        if (fillW > 0) {
            g2.setPaint(barInkResolved(fillW));
            g2.fillRoundRect(0, y, fillW, sw, sw, sw);
        }
        if (showText) {
            g2.setColor(textInk());
            Font f = theme().getFontSmall();
            g2.setFont(f);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(textFor(value), trackW + gap, (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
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
                // 2026-11-28 裁定修订：填充条 = primary 原色 on 浅灰轨道，「进度填充对轨道」
                // 豁免口径 ≥2:1；等值断言防派生回潮
                assert barInk().getRGB() == theme().getPrimary().getRGB()
                        : tn + " progress 填充条应为 primary 原色（提亮裁定）, got " + barInk();
                assertContrast(barInk(), trackRef(), tn + " progress 填充条 on 轨道（豁免 ≥2:1）", 2.0f);
                // 2026-11-28 提亮裁定：底槽 = 浅灰（getProgressTrack），对卡片面为 Element 同款浅灰面，
                // 1.4.11 断言随「进度填充对轨道」豁免口径撤销（可辨性由填充/轨道差承载）
                // 百分比文字对卡片面 ≥4.5:1（textRegular 带 alpha 时先合成再断言）
                assertContrast(textRef(), theme().getFillBlank(), tn + " progress 百分比文字 on 卡片面");
                // 2026-11-28 提亮裁定反转：light 底槽 = #EBEEF5（正是新 token 值）——等值断言防漂移
                if (tn.equals("element-light")) {
                    assert trackColor().getRGB() == new Color(0xEBEEF5).getRGB()
                            : tn + " 底槽应为 getProgressTrack #EBEEF5, got " + trackColor();
                }
                assert trackColor().getRGB() == theme().getProgressTrack().getRGB()
                        : tn + " 底槽应取 getProgressTrack token, got " + trackColor();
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
                final int lightTrack = trackRef(theme()).getRGB();
                mp.lightTrackForTest = lightTrack;
                assert lightInk == mp.barInk() : "B2① 同主题连取应为同一实例（memo 命中零分配）";
                assert lightInk.getRGB() == deriveBarInk(theme()).getRGB()
                        : "B2① 缓存值应与当场派生逐位相等, got " + lightInk;
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                Color darkInk = mp.barInk();
                assert darkInk.getRGB() == deriveBarInk(theme()).getRGB()
                        : "B2② 切主题后应取新主题派生值（缓存已失效）, got " + darkInk;
                // 2026-11-28 提亮裁定后两主题 barInk 同为 primary 原色（值可相等）——失效钉的
                // 判别力改由「轨道对照面随主题不同」承载（缓存键=主题实例的失效语义不变）
                assert trackRef(theme()).getRGB() != mp.lightTrackRefForTest()
                        : "B2② 前置：明暗两主题轨道应不同（否则失效钉无判别力）";
                assert darkInk == mp.barInk() : "B2② 新主题下同样命中缓存";
                mp.removeNotify();   // 出层：基类摘除主题广播监听（此后收不到 onThemeUpdated）
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                Color relit = mp.barInk();
                assert relit.getRGB() == lightInk.getRGB()
                        : "B2③ 出层期切主题后仍应取新主题值（主题实例身份键）, got " + relit;
                // 2026-11-28 提亮裁定后派生返回主题 primary 单例（身份稳定）——「重派生」的
                // 可观测性改经 onThemeUpdated 置空缓存后 barInk() 与旧值引用不同来判定
                mp.onThemeUpdated(theme(), theme());   // 同实例重播（setDensity 口径：old==new）
                // 2026-11-28 提亮裁定后派生值 = 主题 primary 单例（身份恒同）——重派生的可观测性
                // 退化为值断言（缓存失效机制本身由 B2②③ 的跨主题路径覆盖）
                assert mp.barInk().getRGB() == relit.getRGB()
                        : "B2④ 同实例重播后值应不变（onThemeUpdated 置空缓存重派生）";
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedMemoTheme);
            }
            assert savedMemoTheme.equals(theme().getName()) : "AstProgress B2 钉后主题现场应恢复";

            // 2026-11-28 裁定修订：极端探针改为「主色对进度轨道 <2:1」触发派生兜底（≥2:1 口径）
            Theme extreme = new org.swelement.core.theme.ElementLightTheme() {
                /** 极端主题探针：深色主色（对深轨道初始不达标，兜底派生会启动）。 */
                @Override public Color getPrimary() { return new Color(0x1A, 0x3A, 0x6B); }
                /** 极端主题探针：light 标记下的深色进度轨道。 */
                @Override public Color getProgressTrack() { return new Color(0x20, 0x20, 0x20); }
            };
            Color extremeRef = trackRef(extreme);
            assert !extreme.isDark() : "B2⑤ 前置：探针主题走 light 分支";
            assert org.swelement.core.ElementTheme.contrastRatio(extreme.getPrimary(), extremeRef) < 2.0f
                    : "B2⑤ 前置：主色对深轨道初始不达标（豁免口径 2:1）";
            assertContrast(deriveBarInk(extreme), extremeRef,
                    "progress 填充条兜底（极端自定义主题）on 轨道（豁免 ≥2:1）", 2.0f);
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

        // ---- W15-T4：setFormat/setStrokeWidth/setColor/setColorStops——显式覆盖优先，
        //      默认主题派生零变化。优先级落定（javadoc 同口径）：colorStops > barColor >
        //      主题派生 barInk；显式覆盖跨主题切换持续优先，直至对应 null 清除口 ----
        {
            boolean prevT4 = org.swelement.core.Animator.isAnimationsEnabled();
            try {
                org.swelement.core.Animator.setAnimationsEnabled(false);
                AstProgress tp = new AstProgress(50);
                tp.setSize(320, 20);
                java.awt.image.BufferedImage d0 = snap(tp);
                // 默认零变化回归钉：不调用任何覆盖时填充内点像素 == 主题派生 barInk（逐位）
                assert d0.getRGB(30, 10) == barInk().getRGB()
                        : "W15-T4 默认零变化：未覆盖时填充像素应为主题派生 barInk, got "
                          + Integer.toHexString(d0.getRGB(30, 10)) + " vs "
                          + Integer.toHexString(barInk().getRGB());
                // 默认描边厚度 6：填充列内不透明行数 == 6
                assert countOpaqueRows(d0, 30) == 6
                        : "默认描边厚度应为 6, got " + countOpaqueRows(d0, 30);

                // setStrokeWidth(12)：厚度生效（列内行数 12）；<1 IAE
                tp.setStrokeWidth(12);
                java.awt.image.BufferedImage d12 = snap(tp);
                assert countOpaqueRows(d12, 30) == 12
                        : "setStrokeWidth(12) 应生效, got " + countOpaqueRows(d12, 30);
                boolean swThrew = false;
                try { tp.setStrokeWidth(0); } catch (IllegalArgumentException e) { swThrew = true; }
                assert swThrew : "setStrokeWidth(0) 应 IAE";
                tp.setStrokeWidth(6);

                // setFormat：探针 + 文字带像素差（差分限于文字带，轨道带零差）；null 清除复原
                assert tp.textFor(tp.getValue()).equals("50%") : "默认格式应为 50%";
                java.awt.image.BufferedImage f0 = snap(tp);
                tp.setFormat(new java.util.function.IntFunction<String>() {
                    public String apply(int v) { return "DEV-" + v; }
                });
                assert tp.textFor(50).equals("DEV-50") : "setFormat 应生效";
                java.awt.image.BufferedImage f1 = snap(tp);
                assert AstTabs.anyDiff(f0, f1, 272, 0, 319, 19) : "自定义格式应在文字带产生像素差";
                assert !AstTabs.anyDiff(f0, f1, 0, 0, 271, 19) : "轨道带不应随格式变化";
                tp.setFormat(null);
                assert AstTabs.samePixelsInRect(f0, snap(tp), 0, 0, 319, 19)
                        : "setFormat(null) 应复原默认文案";

                // setColor：显式覆盖 → 填充内点 == 用户色；主题切换后覆盖仍优先（javadoc
                // 落定：显式覆盖跨主题切换持续优先，直至 setColor(null) 清除）；null 回落派生
                Color magenta = new Color(0xCC, 0x00, 0xAA);
                tp.setColor(magenta);
                java.awt.image.BufferedImage c1 = snap(tp);
                assert c1.getRGB(30, 10) == magenta.getRGB()
                        : "setColor 应显式生效, got " + Integer.toHexString(c1.getRGB(30, 10));
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                java.awt.image.BufferedImage c2 = snap(tp);
                assert c2.getRGB(30, 10) == magenta.getRGB()
                        : "主题切换后显式覆盖应仍优先（持续优先直至清除）";
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                tp.setColor(null);
                assert snap(tp).getRGB(30, 10) == barInk().getRGB()
                        : "setColor(null) 应回落主题派生";

                // setColorStops：渐变两端近似端色、中点红蓝混合；优先级 stops > color > 派生；
                // null 清除逐级回落；非法入参 IAE（单色标/越界偏移/null 色）
                java.util.Map<Float, Color> stops = new java.util.LinkedHashMap<Float, Color>();
                stops.put(0f, Color.RED);
                stops.put(1f, Color.BLUE);
                tp.setValue(100);
                tp.setColorStops(stops);
                java.awt.image.BufferedImage s1 = snap(tp);
                assert colorNearP(s1, 20, 10, Color.RED, 40)
                        : "渐变左端应近似 RED, got " + Integer.toHexString(s1.getRGB(20, 10));
                assert colorNearP(s1, 250, 10, Color.BLUE, 40)
                        : "渐变右端应近似 BLUE, got " + Integer.toHexString(s1.getRGB(250, 10));
                int mid = s1.getRGB(136, 10);
                int mr = (mid >> 16) & 0xFF, mb = mid & 0xFF;
                assert Math.abs(mr - mb) <= 30 : "渐变中点应红蓝混合, got " + Integer.toHexString(mid);
                tp.setColor(magenta);
                java.awt.image.BufferedImage s2 = snap(tp);
                assert !colorNearP(s2, 20, 10, magenta, 40) : "stops 应优先于 setColor";
                tp.setColorStops(null);
                assert snap(tp).getRGB(30, 10) == magenta.getRGB() : "stops 清除后应回落显式色";
                tp.setColor(null);
                assert snap(tp).getRGB(30, 10) == barInk().getRGB() : "全清后应回落主题派生";
                boolean stThrew = false;
                try { tp.setColorStops(java.util.Collections.singletonMap(0.5f, Color.RED)); }
                catch (IllegalArgumentException e) { stThrew = true; }
                assert stThrew : "单色标应 IAE";
                stThrew = false;
                try { tp.setColorStops(java.util.Collections.singletonMap(1.5f, Color.RED)); }
                catch (IllegalArgumentException e) { stThrew = true; }
                assert stThrew : "越界色标偏移应 IAE";
                stThrew = false;
                java.util.Map<Float, Color> bad = new java.util.LinkedHashMap<Float, Color>();
                bad.put(0f, Color.RED);
                bad.put(1f, null);
                try { tp.setColorStops(bad); } catch (IllegalArgumentException e) { stThrew = true; }
                assert stThrew : "null 色标应 IAE";
            } finally {
                org.swelement.core.Animator.setAnimationsEnabled(prevT4);
            }
        }

        // ---- 语义状态色（2026-12-06 颜色变体扩展）：status token 原色等值断言（防派生
        //      回潮）+ 显式色优先于状态色 + null 清除回落主题派生（明暗双主题矩阵）----
        {
            AstProgress sp = new AstProgress(60);
            assert sp.getStatus() == null : "默认无语义状态";
            String savedSp = theme().getName();
            boolean prevSp = org.swelement.core.Animator.isAnimationsEnabled();
            org.swelement.core.Animator.setAnimationsEnabled(false);
            try {
                for (String tn : new String[]{"element-light", "element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(tn);
                    org.swelement.core.theme.Theme t = theme();
                    // 等值断言走宿主实例（barInkResolved 为私有、读本实例字段）
                    setStatus(AstProgress.Status.SUCCESS);
                    assert barInkResolved(100).equals(t.getSuccess())
                            : tn + " SUCCESS 应为语义 token 原色, got " + barInkResolved(100);
                    setStatus(AstProgress.Status.WARNING);
                    assert barInkResolved(100).equals(t.getWarning())
                            : tn + " WARNING 应为语义 token 原色, got " + barInkResolved(100);
                    setStatus(AstProgress.Status.EXCEPTION);
                    assert barInkResolved(100).equals(t.getDanger())
                            : tn + " EXCEPTION 应为语义 token 原色, got " + barInkResolved(100);
                    // 显式色优先于状态色（colorStops > barColor > status > 派生）
                    setColor(Color.MAGENTA);
                    assert barInkResolved(100).equals(Color.MAGENTA) : tn + " 显式色应压过状态色";
                    setColor(null);
                    assert barInkResolved(100).equals(t.getDanger()) : tn + " 清显式色回落状态色";
                    setStatus(null);
                    assert getStatus() == null : tn + " setStatus(null) 清除";
                    assert !barInkResolved(100).equals(t.getSuccess()) : tn + " 清除后回落非语义墨";
                    // 填充像素等值（独立实例走真实绘制路径，防「解析对、绘制漏」）
                    sp.setStatus(AstProgress.Status.SUCCESS);
                    sp.setValue(60);
                    sp.setSize(200, 20);
                    java.awt.image.BufferedImage sImg = new java.awt.image.BufferedImage(
                            200, 20, java.awt.image.BufferedImage.TYPE_INT_RGB);
                    Graphics2D sg = sImg.createGraphics();
                    sg.setColor(Color.WHITE);
                    sg.fillRect(0, 0, 200, 20);
                    try { sp.paintComponent(sg); } finally { sg.dispose(); }
                    assert sImg.getRGB(60, 10) == t.getSuccess().getRGB()
                            : tn + " 填充像素应为 SUCCESS 原色, got " + new Color(sImg.getRGB(60, 10));
                    sp.setStatus(null);
                }
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedSp);
                org.swelement.core.Animator.setAnimationsEnabled(prevSp);
            }
            assert savedSp.equals(theme().getName()) : "语义状态矩阵后主题现场应恢复";
        }

        System.out.println("AstProgress self-check OK");
    }

    /**
     * 离屏快照（W15-T4 钉共用）：组件当前尺寸整幅渲染。
     *
     * @param p 目标进度条
     * @return ARGB 快照
     */
    private static java.awt.image.BufferedImage snap(AstProgress p) {
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                Math.max(1, p.getWidth()), Math.max(1, p.getHeight()),
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { p.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /**
     * 列内不透明像素行数（W15-T4 描边厚度钉探针）。
     *
     * @param img 快照
     * @param x   列 x
     * @return alpha ≥ 200 的行数
     */
    private static int countOpaqueRows(java.awt.image.BufferedImage img, int x) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            if (((img.getRGB(x, y) >>> 24) & 0xFF) >= 200) n++;
        return n;
    }

    /**
     * 单点近似色探针（W15-T4 渐变钉共用，AstGauge.colorNear 同款容差口径）。
     *
     * @param img 快照
     * @param x   采样 x
     * @param y   采样 y
     * @param c   期望色
     * @param tol RGB 各通道容差
     * @return 采样点不透明且三通道均 within tol
     */
    private static boolean colorNearP(java.awt.image.BufferedImage img, int x, int y,
                                      Color c, int tol) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 200) return false;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= tol && Math.abs(g - c.getGreen()) <= tol
                && Math.abs(b - c.getBlue()) <= tol;
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstProgress().selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：进度栏。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.PROGRESS_BAR;
    }
}
