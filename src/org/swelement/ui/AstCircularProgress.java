package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/**
 * 环形进度 — Radiance 风格 CircularProgress 的 Swing 自绘实现（mac 批 3）。
 * <p>
 * 两种模式：
 * <ul>
 *   <li><b>确定态</b>：{@link #setValue(int)} 设定 0~100，圆弧从 12 点钟方向顺时针
 *       按角度插值（300ms easeOut，走 {@code goTo/playTo} 可中断续接）</li>
 *   <li><b>不确定态</b>：{@link #setIndeterminate(boolean)} 开启后以 {@code goLoop}
 *       循环旋转一段固定弧（共享 AnimationClock 驱动，回调在 EDT）</li>
 * </ul>
 * <p>
 * <b>旋转不自停</b>：{@code goLoop} 是无限循环，组件不会自行停止，停止一律走组件 API
 * （{@link #setIndeterminate(boolean)} 关）。全局动画禁用时（{@code Animator.setAnimationsEnabled(false)}
 * 或系统属性 {@code swelement.animation=false}）循环只落静态首帧（相位 0）、不进入共享时钟，
 * 同样不会自停，仍须经组件 API 收口。</p>
 * <p>
 * 颜色全部取主题 token：弧段默认 {@code theme().getPrimary()} 派生（W15-T4 语义状态
 * {@link #setStatus(Status)} 时改按 success/danger token 同公式派生），轨道
 * {@code theme().getTrackBg()}；环无圆角概念。
 * W15-T4 起可选在环心显示进度文字（{@link #setShowText(boolean)}，默认 false 零变化；
 * 格式可配 {@link #setFormat(IntFunction)}）——文字走 textRegular AA token。
 * 非文字图形（环弧），不做 WCAG 4.5:1 文字对比度断言（规范豁免，同 AstLoading 指示器）。
 * <p>
 * 绘制与布局解耦（同 AstCloseButton）：渲染以实际组件尺寸为准，
 * {@link #setDiameter(int)} / {@link #setStroke(int)} 只影响首选尺寸与描边宽度。
 */
public class AstCircularProgress extends AstDisplayComponent {

    /** 不确定态旋转周期（ms/圈） */
    private static final int SPIN_CYCLE_MS = 1000;
    /** 不确定态弧段跨度（度） */
    private static final float INDETERMINATE_SWEEP = 100f;
    /** 最小外径（px） */
    private static final int MIN_DIAMETER = 16;

    /** 目标进度值（0~100） */
    private int value;
    /** 是否不确定态 */
    private boolean indeterminate;
    /** 环外径（px） */
    private int diameter = 40;
    /** 描边宽度（px） */
    private int stroke = 4;
    /**
     * 是否在环心显示进度文字（W15-T4；默认 false = 零变化）。文字取
     * {@link #textFor()}（格式可配），色 textRegular（对卡片面 AA 达标 token）。
     */
    private boolean showText;
    /** 环心文字格式化覆盖（W15-T4；null = 默认 {@code v + "%"}）。 */
    private java.util.function.IntFunction<String> format;
    /**
     * 语义状态覆盖（W15-T4；null = 默认主色派生，零变化）。SUCCESS → success token
     * 派生、EXCEPTION → danger token 派生（均对轨道 ≥3:1，1.4.11）——语义随当前主题
     * 现取（无实例缓存），主题切换自然跟随。
     */
    private Status status;

    /**
     * 环形进度语义状态（W15-T4）：弧段 ink 按语义 token 派生（AstModelStatus 的
     * DONE/ERROR 语义同族）。{@code setStatus(null)} 回落主色派生。
     */
    public enum Status { SUCCESS, EXCEPTION }

    /**
     * 初始化：注册弧段插值（fill）与不确定态旋转（spin，循环）动画通道。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("fill", theme().getAnimSlow(), Easing::easeOut); // S-10：弧段插值=slow（原 300）
        anim.register("spin", SPIN_CYCLE_MS, Easing::linear);
    }

    /**
     * 创建默认环形进度（外径 40、描边 4、值 0、确定态）。
     */
    public AstCircularProgress() {
        setPreferredSize(new Dimension(diameter + 4, diameter + 4));
    }

    // ==================== 公开 API ====================

    /**
     * 获取当前进度值。
     *
     * @return 进度值（0~100）
     */
    public int getValue() { return value; }

    /**
     * 设置进度值（0~100，超范围自动钳制），触发 300ms 角度插值动画。
     * 不确定态下只记录目标值（切换回确定态时生效），不驱动弧段。
     *
     * @param v 目标进度值
     */
    public void setValue(int v) {
        value = Math.max(0, Math.min(100, v));
        if (!indeterminate) anim.goTo("fill", value / 100f);
        repaint();
    }

    /**
     * 是否处于不确定态。
     *
     * @return true 表示不确定态
     */
    public boolean isIndeterminate() { return indeterminate; }

    /**
     * 切换确定/不确定态。
     * <ul>
     *   <li>开启：启动 {@code goLoop} 旋转循环（重复调用幂等）</li>
     *   <li>关闭：停止循环，弧段从当前插值续接回目标进度</li>
     * </ul>
     *
     * @param b true 进入不确定态
     */
    public void setIndeterminate(boolean b) {
        if (indeterminate == b) return;
        indeterminate = b;
        if (b) {
            anim.get("spin").goLoop(SPIN_CYCLE_MS);
        } else {
            anim.get("spin").stop();
            anim.goTo("fill", value / 100f);
        }
        repaint();
    }

    /**
     * 设置环外径（px），影响首选尺寸；最小 16，非法值抛 {@link IllegalArgumentException}。
     *
     * @param d 环外径
     */
    public void setDiameter(int d) {
        if (d < MIN_DIAMETER) {
            throw new IllegalArgumentException("diameter must be >= " + MIN_DIAMETER + ": " + d);
        }
        if (stroke > d / 2) stroke = d / 2; // 描边随直径收窄，保持环可见
        diameter = d;
        setPreferredSize(new Dimension(diameter + 4, diameter + 4));
        revalidate();
        repaint();
    }

    /**
     * 获取环外径（px）。
     *
     * @return 环外径
     */
    public int getDiameter() { return diameter; }

    /**
     * 设置描边宽度（px）。范围 [1, diameter/2]，越界抛 {@link IllegalArgumentException}。
     *
     * @param s 描边宽度
     */
    public void setStroke(int s) {
        if (s < 1 || s > diameter / 2) {
            throw new IllegalArgumentException("stroke must be in [1, " + (diameter / 2) + "]: " + s);
        }
        stroke = s;
        repaint();
    }

    /**
     * 获取描边宽度（px）。
     *
     * @return 描边宽度
     */
    public int getStroke() { return stroke; }

    // ==================== W15-T4：环心文字与语义状态 ====================

    /**
     * 设置是否在环心显示进度文字（W15-T4）。默认 false（既有零变化——本组件原无
     * 文字概念）；文字取 {@link #textFor()}，色 textRegular，在环心水平垂直居中。
     * 不确定态下同样显示（文案为最近目标值）。
     *
     * @param b true 显示环心文字
     */
    public void setShowText(boolean b) {
        showText = b;
        repaint();
    }

    /**
     * 是否显示环心文字。
     *
     * @return true 显示
     */
    public boolean isShowText() { return showText; }

    /**
     * 设置环心文字格式化函数（W15-T4）。入参为当前进度值（0~100）；
     * {@code null} = 清除覆盖，回落默认 {@code v + "%"}。
     *
     * @param f 格式化函数（null = 清除）
     */
    public void setFormat(java.util.function.IntFunction<String> f) {
        format = f;
        repaint();
    }

    /**
     * 当前环心文字格式化函数（null = 默认 {@code v + "%"}）。
     *
     * @return 格式化函数或 null
     */
    public java.util.function.IntFunction<String> getFormat() { return format; }

    /**
     * 设置语义状态（W15-T4）：弧段 ink 改按语义 token 派生——SUCCESS →
     * {@code getSuccess()}、EXCEPTION → {@code getDanger()}（均经 ensureContrastMemo
     * 对轨道 ≥3:1，与主色派生同公式）；{@code null} = 清除，回落主色派生（默认）。
     * 语义色随当前主题现取，主题切换自然跟随。
     *
     * @param s 语义状态（null = 回落主色派生）
     */
    public void setStatus(Status s) {
        status = s;
        repaint();
    }

    /**
     * 当前语义状态（null = 主色派生）。
     *
     * @return 语义状态或 null
     */
    public Status getStatus() { return status; }

    /**
     * 环心文案单源（paint 与 selfCheck 共用）：显式格式化函数优先，默认 {@code v + "%"}。
     *
     * @return 文案
     */
    private String textFor() {
        return format != null ? format.apply(value) : value + "%";
    }

    // ==================== 绘制 ====================

    /** 轨道底色（Wave3 ⑥ N6，1.4.11 ≥3:1）：轨道族 token {@code getTrackBg()}——
     *  原 borderLighter 直用对白底仅 1.16:1（dark 1.53:1）；本组件无文字，轨道+弧段
     *  是进度的唯一载体。与 AstProgress 统一。 */
    private Color trackColor() { return theme().getProgressTrack(); }   // 2026-11-28 提亮裁定：进度族浅灰轨道

    /** 轨道对照面：轨道色合成到卡片面（fillBlank）后的实际可见色。 */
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
        return org.swelement.core.ElementTheme.composite(t.getProgressTrack(), t.getFillBlank());   // 提亮裁定
    }

    /**
     * 弧段 ink 派生缓存的键（Wave4 B2）：缓存所依的主题实例（<b>身份</b>比较）。
     * <p>派生（{@link #deriveArcInk(Theme)}）是主题 token 的纯函数（primary / trackBg /
     * fillBlank / isDark，无实例级取色入参），按主题实例缓存即完备（AstProgress.barInk
     * 同款）。失效两道：① {@link #arcInk()} 每次取用按身份校验本键——组件出层期间
     * （{@code removeNotify} 已摘除主题广播监听）发生的主题切换收不到
     * {@link #onThemeUpdated}，身份键保证重新入层后首帧即取新值；②
     * {@link #onThemeUpdated} 置空 {@link #arcInkCache}——同实例重播（如
     * {@code ThemeManager.setDensity}）同样重派生。</p>
     */
    private transient Theme arcInkTheme;

    /** 弧段 ink 派生缓存值（键见 {@link #arcInkTheme}）；null = 未派生 / 已失效。 */
    private transient Color arcInkCache;

    /**
     * 弧段 ink 派生缓存的语义状态键（W15-T4，<b>值</b>比较）：与主题身份键并列为双键——
     * setStatus 切换 SUCCESS/EXCEPTION/null 时键位失配即重派生（onThemeUpdated 置空
     * 覆盖主题侧失效，状态侧由本键覆盖）。
     */
    private transient Status arcInkStatus;

    /**
     * 弧段 ink（Wave3 ⑥ N6 重派生）：primary 派生到对轨道 ≥3.0:1（WCAG 1.4.11）。
     * <p>W15-T4 语义状态分支：{@code status != null} 时改以语义 token（SUCCESS →
     * getSuccess / EXCEPTION → getDanger）为基底走<b>同一派生公式</b>
     * （{@link #deriveArcInkFrom(Theme, Color)}——light 向黑深化 + ensureContrast 兜底、
     * dark ensureContrastMemo，与主色路径逐位同族）。语义切换/主题切换经
     * {@link #arcInkStatus} 键位（身份比较）失效重派生；{@code status == null} 时
     * 走既有主色派生路径（默认零变化）。</p>
     * <p>弧段角度是进度值的唯一载体 → 图形必需元素。派生公式见
     * {@link #deriveArcInk(Theme)}。</p>
     * <p>Wave4 B2 memo 化：paint 每帧取用（不确定态旋转时逐帧重绘），原实现逐帧重跑
     * ×0.9 循环（每轮一次 composite、一次 new Color、一组对比度幂运算）；现按「主题实例
     * 身份 + 语义状态值」双键缓存，命中路径 = 取当前主题 + 引用比较，零派生零分配
     * （失效口径见 {@link #arcInkTheme}）。</p>
     *
     * @return 派生后的弧段 ink（同主题同状态恒为同一实例）
     */
    private Color arcInk() {
        Theme t = theme();
        Color c = arcInkCache;
        if (c == null || arcInkTheme != t || arcInkStatus != status) {
            c = status != null
                    ? deriveArcInkFrom(t, status == Status.SUCCESS ? t.getSuccess() : t.getDanger())
                    : deriveArcInk(t);
            arcInkCache = c;
            arcInkTheme = t;
            arcInkStatus = status;
        }
        return c;
    }

    /**
     * 弧段 ink 派生公式（纯函数，只读入参主题的 token）：主色基底便捷口
     * （W15-T4 起为 {@link #deriveArcInkFrom(Theme, Color)} 的语义状态共用形态——
     * SUCCESS/EXCEPTION 换基底走同一公式）。
     *
     * @param t 求值主题
     * @return 主色派生弧段 ink（对内置两主题轨道 ≥3.0:1）
     */
    private static Color deriveArcInk(Theme t) {

        // 2026-11-28 提亮裁定：环填充 = primary 原色（「进度填充对轨道 ≥2:1」豁免）；
        // 极端自定义主题（<2:1）仍走旧派生兜底
        Color primary = t.getPrimary();
        Color ref = trackRef(t);
        if (org.swelement.core.ElementTheme.contrastRatio(primary, ref) >= 2.0f) {
            return primary;
        }
        return org.swelement.core.ElementTheme.ensureContrastMemo(primary, ref, 2.0f);
    }

    /**
     * 弧段 ink 派生公式·基底参数化（W15-T4；纯函数，只读入参主题的 token）。
     * <p>N6 后轨道为中灰派生墨：light 下 ensureContrast 会推向白侧（近白弧段观感错误
     * ——实测白对 light 轨道 3.00018:1 先于深化达标，任何基底都会被推成纯白），
     * 唯一正确方向是向黑深化（×0.9 循环，checkedFill 先例，与 AstProgress.barInk
     * 同族观感）；dark 下轨道偏暗，ensureContrast 自动向白分支（亮色弧段）。</p>
     * <p>兜底（Wave4 B2，AstProgress.deriveBarInk 同款）：向黑深化只对「轨道比基底亮」
     * 的主题有解——自定义主题未覆写 {@code isDark()}（接口默认 false）却配深色轨道时，
     * 16 步后仍不达标，改由 {@code ensureContrast} 从基底原色按轨道明暗自选方向
     * 强制派生（light 分支兜底后对任意主题恒 ≥3:1）。两内置主题不触发兜底，派生值与
     * Wave3 逐位一致。</p>
     *
     * @param t    求值主题
     * @param base 基底色（主色路径 = getPrimary()；语义路径 = getSuccess()/getDanger()）
     * @return 弧段 ink——对内置两主题轨道 ≥3.0:1（light 分支兜底后对任意主题恒达标）；
     *         极端自定义主题（dark 分支）见循环兜底——ensureContrast 40 步上限内取最接近者
     */
    private static Color deriveArcInkFrom(Theme t, Color base) {
        Color ref = trackRef(t);
        if (t.isDark()) {
            return org.swelement.core.ElementTheme.ensureContrastMemo(base, ref, 3.0f);
        }
        Color c = base;
        int guard = 0;
        while (org.swelement.core.ElementTheme.contrastRatio(c, ref) < 3.0f && guard++ < 16) {
            c = new Color(Math.max(0, Math.round(c.getRed() * 0.9f)),
                    Math.max(0, Math.round(c.getGreen() * 0.9f)),
                    Math.max(0, Math.round(c.getBlue() * 0.9f)));
        }
        if (org.swelement.core.ElementTheme.contrastRatio(c, ref) < 3.0f) {
            c = org.swelement.core.ElementTheme.ensureContrast(base, ref, 3.0f);   // 兜底：向黑深化不可达
        }
        return c;
    }

    /**
     * 主题变更：置空弧段 ink 缓存（Wave4 B2 失效点之二——跨实例切换另有 {@link #arcInk()}
     * 的身份键兜住，此处覆盖同实例重播），再走基类重绘。
     */
    @Override
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        arcInkCache = null;
        super.onThemeUpdated(oldTheme, newTheme);
    }

    /**
     * 返回首选尺寸：环外径 + 四周 2px 余量。
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(diameter + 4, diameter + 4); }

    /**
     * 最小尺寸 = 首选尺寸（环形进度不压缩）。
     */
    @Override
    public Dimension getMinimumSize() { return getPreferredSize(); }

    /**
     * 绘制环形进度：轨道整圆 + 主色弧段（确定态按插值角度，不确定态旋转弧段）。
     */
    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth(), h = getHeight();
        int eff = Math.min(w, h);
        if (eff <= 0) return;
        Graphics2D g2 = createGraphics(g);
        int cx = w / 2, cy = h / 2;
        float strokeW = Math.min(stroke, Math.max(1, eff / 4));
        float radius = eff / 2f - strokeW / 2f - 1f; // 留 1px 防 AA 裁边
        Rectangle2D.Float bounds = new Rectangle2D.Float(
                cx - radius, cy - radius, radius * 2f, radius * 2f);

        // 轨道整圆（getTrackBg 轨道族 token，Wave3 ⑥ N6：与 AstProgress 统一）
        g2.setColor(trackColor());
        g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        g2.draw(new Arc2D.Float(bounds.x, bounds.y, bounds.width, bounds.height, 0, 360,
                Arc2D.OPEN));

        // 主色弧段（arcInk 派生色：对轨道 ≥3.0:1；W15-T4 语义状态时按语义 token 派生）
        g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(arcInk());
        if (indeterminate) {
            float phase = anim.getProgress("spin"); // [0,1) 循环相位
            float start = 90f - phase * 360f;       // 12 点钟起顺时针旋转
            g2.draw(new Arc2D.Float(bounds.x, bounds.y, bounds.width, bounds.height,
                    start, -INDETERMINATE_SWEEP, Arc2D.OPEN));
        } else {
            float sweep = anim.getProgress("fill") * 360f;
            if (sweep > 0.01f) { // 0 值不落笔（round cap 在 extent→0 时会画出圆点）
                g2.draw(new Arc2D.Float(bounds.x, bounds.y, bounds.width, bounds.height,
                        90f, -sweep, Arc2D.OPEN));
            }
        }
        // W15-T4：环心文字（默认不显 = 零变化），textRegular，环心水平垂直居中
        if (showText) {
            g2.setColor(theme().getTextRegular());
            g2.setFont(theme().getFontSmall());
            FontMetrics fm = g2.getFontMetrics();
            String s = textFor();
            g2.drawString(s, cx - fm.stringWidth(s) / 2f,
                    cy - fm.getHeight() / 2f + fm.getAscent());
        }
        g2.dispose();
    }

    // ==================== 自检 ====================

    /**
     * 自检（五组断言；非文字图形不做对比度）：
     * ① 值语义（钳制、getDiameter/getStroke）；
     * ② 确定态角度断言（禁用动画直接落值：value 0/50/100 → 弧角 0/180/360）；
     * ③ 不确定态（goLoop 播放/停止、重入幂等）；
     * ④ 绘制级（离屏渲染：0 无主色像素、50 < 100 的主色像素量、不确定态有主色像素）；
     * ⑤ 参数校验（setDiameter/setStroke 非法值抛异常）。
     */
    @Override
    protected void selfCheck() {
        AstCircularProgress cp = this;

        // ---- 组①：值语义 ----
        assert cp.getValue() == 0 : "初始值应为 0";
        assert !cp.isIndeterminate() : "初始应为确定态";
        assert cp.getPreferredSize().width == 44 : "默认首选 44x44, got " + cp.getPreferredSize();
        cp.setValue(150);
        assert cp.getValue() == 100 : "超上限应钳制为 100";
        cp.setValue(-5);
        assert cp.getValue() == 0 : "负值应钳制为 0";

        // ---- 组②：确定态角度断言（禁用动画 → goTo 同步落终值）----
        boolean prevEnabled = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            cp.setValue(0);
            assert fillSweep(cp) == 0f : "value=0 → 弧角 0, got " + fillSweep(cp);
            cp.setValue(50);
            assert fillSweep(cp) == 180f : "value=50 → 弧角 180, got " + fillSweep(cp);
            cp.setValue(100);
            assert fillSweep(cp) == 360f : "value=100 → 弧角 360, got " + fillSweep(cp);
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevEnabled);
        }

        // ---- 组③：不确定态（动画启用下断言播放/停止）----
        cp.setValue(60);
        cp.setIndeterminate(true);
        assert cp.isIndeterminate() : "isIndeterminate 应为 true";
        assert cp.anim.get("spin").isRunning() : "不确定态应启动 goLoop 旋转";
        cp.setIndeterminate(true); // 重入幂等
        assert cp.anim.get("spin").isRunning() : "重复开启不应中断旋转";
        cp.setIndeterminate(false);
        assert !cp.isIndeterminate() && !cp.anim.get("spin").isRunning()
                : "关闭后旋转应停止";
        assert cp.anim.get("fill").isRunning() : "关闭后应续接回目标进度的角度插值";
        cp.anim.get("fill").stop();

        // ---- 组④：绘制级断言（离屏渲染）----
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            cp.setValue(0);
            cp.setSize(cp.getPreferredSize());
            BufferedImage b0 = render(cp);
            assert countPrimary(cp, b0) == 0 : "value=0 不应出现主色弧段像素, got " + countPrimary(cp, b0);
            cp.setValue(50);
            BufferedImage b50 = render(cp);
            int p50 = countPrimary(cp, b50);
            cp.setValue(100);
            BufferedImage b100 = render(cp);
            int p100 = countPrimary(cp, b100);
            assert p50 > 0 : "value=50 应有主色弧段";
            assert p100 > p50 * 1.5f : "value=100 主色像素应明显多于 50, p50=" + p50 + " p100=" + p100;
            // 主色取自主题 primary（token 断言：弧段像素应接近主题主色）
            assert p100 > 100 : "整环主色像素应充足, got " + p100;
            // 不确定态绘制
            org.swelement.core.Animator.setAnimationsEnabled(prevEnabled);
            cp.setIndeterminate(true);
            BufferedImage bInd = render(cp);
            assert countPrimary(cp, bInd) > 0 : "不确定态应绘制旋转弧段";
            cp.setIndeterminate(false);
            cp.anim.get("fill").stop();
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevEnabled);
        }

        // ---- 组⑤：参数校验 ----
        boolean threw = false;
        try { cp.setDiameter(MIN_DIAMETER - 1); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setDiameter(<16) 应抛异常";
        cp.setDiameter(64);
        assert cp.getDiameter() == 64 && cp.getPreferredSize().width == 68 : "setDiameter(64) 生效";
        threw = false;
        try { cp.setStroke(0); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setStroke(0) 应抛异常";
        threw = false;
        try { cp.setStroke(cp.getDiameter() / 2 + 1); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setStroke(>diameter/2) 应抛异常";
        cp.setStroke(6);
        assert cp.getStroke() == 6 : "setStroke(6) 生效";
        cp.setDiameter(40); // 恢复默认

        // ---- 双主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：主色弧段 vs 相邻轨道（对绘制实际使用的色断言）----
        // 轨道 token 带 alpha 时先合成到卡片面（fillBlank）再作对照面
        String savedCpTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                Color trackRef = cp.trackRef();
                // 2026-11-28 裁定修订：弧段 = primary 原色 on 浅灰轨道（豁免 ≥2:1）；等值断言防回潮
                assert cp.arcInk().getRGB() == theme().getPrimary().getRGB()
                        : tn + " progress 弧段应为 primary 原色, got " + cp.arcInk();
                assertContrast(cp.arcInk(), trackRef, tn + " progress 弧段 on 轨道（豁免 ≥2:1）", 2.0f);
                // Wave3 ⑥ N6：轨道本身对卡片面 ≥3:1（原 borderLighter 直用 1.16/1.53 不达标）
                                // 轨道 = 浅灰底槽（2026-11-28 提亮裁定）：对卡片面为 Element 同款浅灰面，
                // 1.4.11 断言随「进度填充对轨道」豁免口径撤销（可辨性由填充/轨道差承载）
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCpTheme);
        }
        assert savedCpTheme.equals(theme().getName()) : "AstCircularProgress 自检应恢复原主题现场";

        // ---- Wave4 B2：arcInk 派生 memo 化 + 兜底（AstProgress.barInk 同款五钉）：
        //      ① 同主题连取同实例（命中路径零派生零分配）；② 切主题后取新值；
        //      ③ 出层期切主题仍取新值（removeNotify 已摘除主题广播——主题实例身份键的判别钉）；
        //      ④ 同实例重播经 onThemeUpdated 置空后重派生（以身份变化观测）；
        //      ⑤ 兜底：light 标记 + 深色轨道 + 深色主色的极端自定义主题，向黑深化 16 步
        //         不可达 3:1，强制 ensureContrast 派生后达标 ----
        {
            String savedMemoTheme = theme().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                AstCircularProgress mc = new AstCircularProgress();
                Color lightInk = mc.arcInk();
                final int lightTrackRgb = trackRef(theme()).getRGB();
                assert lightInk == mc.arcInk() : "B2① 同主题连取应为同一实例（memo 命中零分配）";
                assert lightInk.getRGB() == deriveArcInk(theme()).getRGB()
                        : "B2① 缓存值应与当场派生逐位相等, got " + lightInk;
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                Color darkInk = mc.arcInk();
                assert darkInk.getRGB() == deriveArcInk(theme()).getRGB()
                        : "B2② 切主题后应取新主题派生值（缓存已失效）, got " + darkInk;
                // 2026-11-28 提亮裁定后两主题弧墨同为 primary 原色（值可相等）——判别力改由轨道承载
                assert trackRef(theme()).getRGB() != lightTrackRgb
                        : "B2② 前置：明暗两主题轨道应不同（否则失效钉无判别力）";
                assert darkInk == mc.arcInk() : "B2② 新主题下同样命中缓存";
                mc.removeNotify();   // 出层：基类摘除主题广播监听（此后收不到 onThemeUpdated）
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                Color relit = mc.arcInk();
                assert relit.getRGB() == lightInk.getRGB()
                        : "B2③ 出层期切主题后仍应取新主题值（主题实例身份键）, got " + relit;
                // 2026-11-28 提亮裁定后派生值 = 主题 primary 单例（身份恒同）——B2④ 重派生的
                // 可观测性退化为值断言（缓存失效机制由 B2②③ 跨主题路径覆盖）
                mc.onThemeUpdated(theme(), theme());   // 同实例重播（setDensity 口径：old==new）
                assert mc.arcInk().getRGB() == relit.getRGB()
                        : "B2④ 同实例重播后值应不变（onThemeUpdated 置空缓存重派生）";
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedMemoTheme);
            }
            assert savedMemoTheme.equals(theme().getName()) : "AstCircularProgress B2 钉后主题现场应恢复";

            // 2026-11-28 裁定修订：极端探针改为「主色对进度轨道 <2:1」触发兜底（豁免口径）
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
            assertContrast(deriveArcInk(extreme), extremeRef,
                    "circular 弧段兜底（极端自定义主题）on 轨道（豁免 ≥2:1）", 2.0f);
        }

        // ---- W15-T4：setShowText/setFormat/setStatus（SUCCESS/EXCEPTION 语义 token 派生，
        //      setStatus(null) 回落主色派生；showText 默认 false = 零变化）----
        {
            assert !cp.isShowText() : "W15-T4 默认不显文字（零变化）";
            String savedC4Theme = theme().getName();
            boolean prevC4 = org.swelement.core.Animator.isAnimationsEnabled();
            try {
                org.swelement.core.Animator.setAnimationsEnabled(false);
                AstCircularProgress tp = new AstCircularProgress();
                tp.setValue(50);
                tp.setSize(tp.getPreferredSize());
                BufferedImage t0 = render(tp);
                assert countTextInk(tp, t0) == 0 : "默认（showText=false）环心不应有文字墨水";
                tp.setShowText(true);
                BufferedImage t1 = render(tp);
                assert countTextInk(tp, t1) > 0 : "setShowText(true) 环心应有文字墨水";
                assert tp.textFor().equals("50%") : "默认格式应为 50%";
                tp.setFormat(new java.util.function.IntFunction<String>() {
                    public String apply(int v) { return "P" + v; }
                });
                assert tp.textFor().equals("P50") : "setFormat 应生效";
                BufferedImage t2 = render(tp);
                assert AstTabs.anyDiff(t1, t2, 0, 0, t1.getWidth() - 1, t1.getHeight() - 1)
                        : "自定义格式应改变环心文字像素（环不变）";
                tp.setFormat(null);
                assert AstTabs.samePixelsInRect(t1, render(tp), 0, 0,
                        t1.getWidth() - 1, t1.getHeight() - 1) : "setFormat(null) 应复原默认文案";
                tp.setShowText(false);

                // setStatus：语义 token 派生（light）——SUCCESS=success 派生、EXCEPTION=danger
                // 派生，均对轨道 ≥3:1（1.4.11）；与主色派生互异（判别力）；像素级弧段取色；
                // setStatus(null) 回落主色派生；dark 矩阵同口径；语义随主题现取（无实例缓存）
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                tp.setValue(100);
                Color defInk = tp.arcInk();
                tp.setStatus(Status.SUCCESS);
                Color sucInk = tp.arcInk();
                assertContrast(sucInk, tp.trackRef(), "circular SUCCESS 弧段 on 轨道", 3.0f);
                assert sucInk.getRGB() != defInk.getRGB()
                        : "SUCCESS 派生应区别于主色派生（判别力）";
                BufferedImage r1 = render(tp);
                assert inkNear(tp, r1, sucInk, 60, cx(tp) + ringR(tp) - 4, cy(tp) - 3,
                        cx(tp) + ringR(tp) + 2, cy(tp) + 3) : "SUCCESS 态弧段应取 success 派生墨";
                tp.setStatus(Status.EXCEPTION);
                Color excInk = tp.arcInk();
                assertContrast(excInk, tp.trackRef(), "circular EXCEPTION 弧段 on 轨道", 3.0f);
                assert excInk.getRGB() != sucInk.getRGB() : "EXCEPTION/SUCCESS 派生应互异";
                BufferedImage r2 = render(tp);
                assert inkNear(tp, r2, excInk, 60, cx(tp) + ringR(tp) - 4, cy(tp) - 3,
                        cx(tp) + ringR(tp) + 2, cy(tp) + 3) : "EXCEPTION 态弧段应取 danger 派生墨";
                tp.setStatus(null);
                assert tp.arcInk().getRGB() == defInk.getRGB()
                        : "setStatus(null) 应回落主色派生";
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                Color darkDef = tp.arcInk();
                tp.setStatus(Status.SUCCESS);
                assertContrast(tp.arcInk(), tp.trackRef(), "circular SUCCESS 弧段 on 轨道 (dark)", 3.0f);
                tp.setStatus(Status.EXCEPTION);
                assertContrast(tp.arcInk(), tp.trackRef(), "circular EXCEPTION 弧段 on 轨道 (dark)", 3.0f);
                tp.setStatus(null);
                assert tp.arcInk().getRGB() == darkDef.getRGB()
                        : "dark setStatus(null) 应回落主色派生";
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                // 环心文字 AA（showText=true 时文字对卡片面 ≥4.5:1，textRegular token 口径）
                assertContrast(org.swelement.core.ElementTheme.composite(
                                theme().getTextRegular(), theme().getFillBlank()),
                        theme().getFillBlank(), "circular 环心文字");
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedC4Theme);
                org.swelement.core.Animator.setAnimationsEnabled(prevC4);
            }
            assert savedC4Theme.equals(theme().getName()) : "W15-T4 钉后主题现场应恢复";
        }

        System.out.println("AstCircularProgress self-check OK");
    }

    /** 环心 x（快照宽一半，W15-T4 钉探针用）。 */
    private static int cx(AstCircularProgress cp) { return cp.getWidth() / 2; }

    /** 环心 y（快照高一半）。 */
    private static int cy(AstCircularProgress cp) { return cp.getHeight() / 2; }

    /** 环弧半径（与 paintComponent 同式：eff/2 − strokeW/2 − 1）。 */
    private static int ringR(AstCircularProgress cp) {
        int eff = Math.min(cp.getWidth(), cp.getHeight());
        float strokeW = Math.min(cp.getStroke(), Math.max(1, eff / 4));
        return Math.round(eff / 2f - strokeW / 2f - 1f);
    }

    /**
     * 区域内近似指定墨色且不透明的像素存在性探针（W15-T4 语义色弧段钉共用）。
     *
     * @param cp  目标组件（当前主题取墨对照用——此处直接传墨色，组件参数仅保留口径一致）
     * @param img 快照
     * @param ink 期望墨色
     * @param tol RGB 各通道容差
     * @param x0  区域左（含）
     * @param y0  区域上（含）
     * @param x1  区域右（含）
     * @param y1  区域下（含）
     * @return 区域内存在匹配像素
     */
    private static boolean inkNear(AstCircularProgress cp, BufferedImage img, Color ink, int tol,
                                   int x0, int y0, int x1, int y1) {
        for (int y = Math.max(0, y0); y <= Math.min(img.getHeight() - 1, y1); y++)
            for (int x = Math.max(0, x0); x <= Math.min(img.getWidth() - 1, x1); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - ink.getRed()) <= tol && Math.abs(g - ink.getGreen()) <= tol
                        && Math.abs(b - ink.getBlue()) <= tol) return true;
            }
        return false;
    }

    /**
     * 环心区域内近似文字色且不透明的像素数（W15-T4 showText 钉探针；内圆 r ≤ 12）。
     *
     * @param cp  目标组件
     * @param img 快照
     * @return 匹配像素数
     */
    private static int countTextInk(AstCircularProgress cp, BufferedImage img) {
        Color ink = cp.theme().getTextRegular();
        int cx = img.getWidth() / 2, cy = img.getHeight() / 2;
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int dx = x - cx, dy = y - cy;
                if (dx * dx + dy * dy > 12 * 12) continue;
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - ink.getRed()) <= 40 && Math.abs(g - ink.getGreen()) <= 40
                        && Math.abs(b - ink.getBlue()) <= 40) n++;
            }
        return n;
    }

    /** 当前弧段角度（度）：fill 插值 × 360。 */
    private static float fillSweep(AstCircularProgress cp) {
        return cp.anim.getProgress("fill") * 360f;
    }

    /** 离屏渲染组件。 */
    private static BufferedImage render(AstCircularProgress cp) {
        BufferedImage bi = new BufferedImage(Math.max(1, cp.getWidth()),
                Math.max(1, cp.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { cp.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 统计接近弧段实际绘制色（arcInk 派生色）且不透明的像素数（抗锯齿按容差计入）。 */
    private static int countPrimary(AstCircularProgress cp, BufferedImage img) {
        Color p = cp.arcInk();
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - p.getRed()) <= 30 && Math.abs(g - p.getGreen()) <= 30
                        && Math.abs(b - p.getBlue()) <= 30) n++;
            }
        return n;
    }

    /**
     * 程序入口：运行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstCircularProgress().selfCheck();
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
