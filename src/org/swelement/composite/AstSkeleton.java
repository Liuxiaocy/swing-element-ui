package org.swelement.composite;

import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.RepaintManager;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * 骨架屏（ProSkeleton 对应，批七追加 P2）——数据未就绪时的占位灰块组件。
 * <p>
 * 六型（{@link Kind}）：
 * <ul>
 *   <li>{@code TEXT}——N 根全宽文本灰条（行高 = {@link Theme#getControlHeight(SizeTier)}
 *       SMALL 档）；</li>
 *   <li>{@code TITLE}——标题灰条（行高 DEFAULT 档，宽 50%——标题语义短行）；</li>
 *   <li>{@code AVATAR}——单圆（直径 = controlHeight DEFAULT 档，ProSkeleton 单头像语义；
 *       <b>rows 不参与几何</b>，V1 申报）；</li>
 *   <li>{@code CARD}——外框灰壳（fillBlank 壳底 + borderBase 1px radiusBase 浅描边）+
 *       内 TITLE 条 + N 根 TEXT 条；</li>
 *   <li>{@code TABLE}——表头带（{@link Theme#getFillLight()}——token 阶梯上 fillBase 的
 *       下一档；纯装饰灰块无文字、无 AA 要求）+ N 根斑马行（偶行 fillBase / 奇行
 *       fillLight）；</li>
 *   <li>{@code LIST}——每行 = 头像圆 + 两根 TEXT 灰条（图标+双行文本的骨架语义；
 *       主条全宽、次条 60%），行高 = max(头像直径, 2×行高+条距)。</li>
 * </ul>
 * <p>
 * <b>呼吸动画（读源裁定）</b>：{@link AnimationManager 风格}命名通道 {@code "pulse"}
 * （{@code anim.register("pulse", getAnimBase(), easeInOut)}——AstLoading fade 同款注册
 * 范式）+ {@link Animator#goLoop(int)} 循环（周期 = 2×animBase = 单腿 animBase 档的
 * 完整往返），alpha = {@value #PULSE_ALPHA_MIN}↔1.0 经
 * {@code 0.55 + 0.45×|sin(π·phase)|} 映射（AstAlarmPanel 呼吸竖条同款——周期边界
 * |sin| 连续无跳变）。注册通道经 AnimationManager 自动装配 showingGate：宿主不在显示
 * 中时循环零帧驱动。全局动画禁用（{@link Animator#isAnimationsEnabled()} 口径）时静态
 * alpha {@value #PULSE_ALPHA_STATIC}。
 * <p>
 * <b>生命周期（库内纪律）</b>：addNotify 启动 pulse 循环；removeNotify 由基类
 * {@code anim.stopAll()} 停止（注册保留），重挂 addNotify 恢复。
 * <p>
 * <b>间距全 token</b>：上下/左右边距 = {@link Theme#getSpaceMd()}、行距 =
 * {@link Theme#getSpaceSm()}、LIST 双条距 = {@link Theme#getSpaceXs()}、头像-文本距 =
 * getSpaceSm()；圆角 = {@link Theme#getRadiusBase()}；灰块色 =
 * {@link Theme#getFillBase()}。首选尺寸按 Kind+rows 公式派生（见
 * {@link #getPreferredSize()}）。
 * <p>
 * 纯装饰件无文字——无对比度断言对象（组件设计规范 AA 条款对本件不适用）；无障碍经
 * AccessibleName 暴露（M3-14 口径，键 {@code skeleton.accessible.name}）。
 * <p>
 * 用法示例：
 * <pre>
 *   AstSkeleton sk = AstSkeleton.of(AstSkeleton.Kind.TABLE, 4);
 *   panel.add(sk);                    // 数据就绪后移除换真实内容
 *   sk.setRows(8);                    // 链式，刷新首选尺寸并重绘
 * </pre>
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 * <p>
 * V1 范围裁定：AVATAR 恒单圆（rows 不参与几何）；无 shimmer 波纹（仅整体呼吸）；
 * 无 loading→内容切换封装（由业务方自行换装）。
 */
public class AstSkeleton extends AstAbstractComponent {

    // ==================== 公共类型 ====================

    /** 骨架型：TEXT 文本条 / TITLE 标题条 / AVATAR 头像圆 / CARD 卡片壳 / TABLE 表格 / LIST 列表行。 */
    public enum Kind { TEXT, TITLE, AVATAR, CARD, TABLE, LIST }

    // ==================== 常量 ====================

    /** 呼吸通道名（AnimationManager 命名通道）。 */
    private static final String CHANNEL_PULSE = "pulse";
    /** 呼吸 alpha 下限（spec：0.55↔1.0 往返）。 */
    static final float PULSE_ALPHA_MIN = 0.55f;
    /** 全局动画禁用时的静态 alpha（spec：禁动画静态 0.85）。 */
    static final float PULSE_ALPHA_STATIC = 0.85f;
    /** TITLE 灰条宽度比例（标题语义短行）。 */
    static final float TITLE_W_RATIO = 0.5f;
    /** LIST 次条宽度比例（双行文本：主行长、次行短）。 */
    static final float LIST_SUB_RATIO = 0.6f;
    /** TEXT 型首选宽（px；间距全 token，宽为文档化常量）。 */
    static final int PREF_W_TEXT = 240;
    /** TITLE 型首选宽（px）。 */
    static final int PREF_W_TITLE = 240;
    /** CARD 型首选宽（px）。 */
    static final int PREF_W_CARD = 280;
    /** TABLE 型首选宽（px）。 */
    static final int PREF_W_TABLE = 320;
    /** LIST 型首选宽（px）。 */
    static final int PREF_W_LIST = 280;

    // ==================== 状态 ====================

    /** 骨架型（构造期定死）。 */
    private final Kind kind;
    /** 行数（TEXT/TITLE/CARD 内文本行/TABLE 行/LIST 行；AVATAR 不参与几何）。 */
    private int rows;

    // ==================== 构造与 API ====================

    /**
     * 构造骨架屏：按型取默认行数（TEXT 3 / TITLE 1 / AVATAR 1 / CARD 3 / TABLE 4 / LIST 3）。
     *
     * @param kind 骨架型，null 抛 IllegalArgumentException
     */
    public AstSkeleton(Kind kind) {
        if (kind == null) {
            throw new IllegalArgumentException("kind cannot be null");
        }
        this.kind = kind;
        this.rows = defaultRows(kind);
        updateAccessibleName();
    }

    /** 各型默认行数。 */
    private static int defaultRows(Kind k) {
        switch (k) {
            case TEXT: return 3;
            case TITLE: return 1;
            case AVATAR: return 1;
            case CARD: return 3;
            case TABLE: return 4;
            case LIST: return 3;
            default: return 3;
        }
    }

    /**
     * 快捷工厂：指定型与行数。
     *
     * @param kind 骨架型
     * @param rows 行数（≥1；AVATAR 型不参与几何）
     * @return 新骨架屏实例
     */
    public static AstSkeleton of(Kind kind, int rows) {
        return new AstSkeleton(kind).setRows(rows);
    }

    /**
     * 设置行数（链式）：刷新首选尺寸（revalidate）并重绘。
     *
     * @param rows 行数，&lt; 1 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstSkeleton setRows(int rows) {
        if (rows < 1) {
            throw new IllegalArgumentException("rows must be >= 1, got " + rows);
        }
        this.rows = rows;
        revalidate();
        repaint();
        return this;
    }

    /** @return 骨架型 */
    public Kind getKind() { return kind; }

    /** @return 当前行数 */
    public int getRows() { return rows; }

    // ==================== 生命周期 ====================

    /**
     * 构造期注册 pulse 呼吸通道（AstLoading fade 同款注册范式）：animBase 档 + easeInOut。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register(CHANNEL_PULSE, theme().getAnimBase(), Easing::easeInOut);
    }

    /**
     * 入显示层级：启动 pulse 循环（goLoop 周期 = 2×animBase，单腿 animBase 档的完整往返）。
     * 全局禁动画时不进时钟（Animator.beginLoop 既有降级口径），绘制走静态 alpha。
     */
    @Override
    public void addNotify() {
        super.addNotify();
        startPulse();
    }

    /** 启动呼吸循环（幂等：已在运行不重启相位）。 */
    private void startPulse() {
        Animator a = anim.get(CHANNEL_PULSE);
        if (a == null) {
            return;
        }
        if (Animator.isAnimationsEnabled() && !a.isRunning()) {
            a.goLoop(theme().getAnimBase() * 2);
        }
    }

    // ==================== 尺寸 ====================

    /**
     * 首选尺寸（派生公式，间隔全 token；pad=spaceMd、gap=spaceSm、
     * Lt=controlHeight(SMALL)、Ld=controlHeight(DEFAULT)、n=rows、xs=spaceXs）：
     * <ul>
     *   <li>TEXT：{@code (PREF_W_TEXT, 2pad + n·Lt + (n-1)·gap)}</li>
     *   <li>TITLE：{@code (PREF_W_TITLE, 2pad + n·Ld + (n-1)·gap)}</li>
     *   <li>AVATAR：{@code (2pad+Ld, 2pad+Ld)}（rows 不参与）</li>
     *   <li>CARD：{@code (PREF_W_CARD, 2pad + Ld + gap + n·Lt + (n-1)·gap)}</li>
     *   <li>TABLE：{@code (PREF_W_TABLE, 2pad + Lt + gap + n·Lt + (n-1)·gap)}</li>
     *   <li>LIST：{@code (PREF_W_LIST, 2pad + n·R + (n-1)·gap)}，
     *       R = {@code max(Ld, 2·Lt + xs)}</li>
     * </ul>
     */
    @Override
    public Dimension getPreferredSize() {
        Theme t = theme();
        int pad = t.getSpaceMd(), gap = t.getSpaceSm();
        int lt = t.getControlHeight(SizeTier.SMALL), ld = t.getControlHeight(SizeTier.DEFAULT);
        int n = rows;
        int w, h;
        switch (kind) {
            case TEXT:
                w = PREF_W_TEXT;
                h = 2 * pad + n * lt + (n - 1) * gap;
                break;
            case TITLE:
                w = PREF_W_TITLE;
                h = 2 * pad + n * ld + (n - 1) * gap;
                break;
            case AVATAR:
                w = 2 * pad + ld;   // 单圆：rows 不参与（V1 申报）
                h = w;
                break;
            case CARD:
                w = PREF_W_CARD;
                h = 2 * pad + ld + gap + n * lt + (n - 1) * gap;
                break;
            case TABLE:
                w = PREF_W_TABLE;
                h = 2 * pad + lt + gap + n * lt + (n - 1) * gap;
                break;
            case LIST:
                w = PREF_W_LIST;
                int rowH = Math.max(ld, 2 * lt + t.getSpaceXs());
                h = 2 * pad + n * rowH + (n - 1) * gap;
                break;
            default:
                throw new IllegalStateException("unknown kind: " + kind);
        }
        return new Dimension(w, h);
    }

    // ==================== 绘制 ====================

    /**
     * 绘制六型灰块（fillBase + radiusBase 圆角；TABLE 表头/奇行 fillLight），
     * 全部灰块色乘呼吸 alpha。
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        Graphics2D g2 = createGraphics(g);
        try {
            Theme t = theme();
            float alpha = pulseAlpha();
            Color block = withAlpha(t.getFillBase(), alpha);      // 灰块
            Color light = withAlpha(t.getFillLight(), alpha);     // 表头带 / 斑马奇行
            int pad = t.getSpaceMd(), gap = t.getSpaceSm();
            int lt = t.getControlHeight(SizeTier.SMALL), ld = t.getControlHeight(SizeTier.DEFAULT);
            int radius = t.getRadiusBase();
            int inner = Math.max(0, w - 2 * pad);
            g2.setColor(block);
            switch (kind) {
                case TEXT:
                    for (int i = 0; i < rows; i++) {
                        fillRoundRect(g2, pad, pad + i * (lt + gap), inner, lt, radius);
                    }
                    break;
                case TITLE: {
                    int bw = Math.round(inner * TITLE_W_RATIO);
                    for (int i = 0; i < rows; i++) {
                        fillRoundRect(g2, pad, pad + i * (ld + gap), bw, ld, radius);
                    }
                    break;
                }
                case AVATAR:
                    g2.fill(new Ellipse2D.Float(pad, pad, ld, ld));
                    break;
                case CARD:
                    // 壳：fillBlank 底（表面语义，不参与呼吸）+ borderBase 浅描边（同乘呼吸 alpha）
                    g2.setColor(t.getFillBlank());
                    fillRoundRect(g2, 0, 0, w - 1, h - 1, radius);
                    g2.setColor(withAlpha(t.getBorderBase(), alpha));
                    g2.setStroke(new BasicStroke(1f));
                    drawRoundRect(g2, 0, 0, w - 1, h - 1, radius);
                    // 内：TITLE 条 + rows 根 TEXT 条
                    g2.setColor(block);
                    fillRoundRect(g2, pad, pad, Math.round(inner * TITLE_W_RATIO), ld, radius);
                    int rowsY = pad + ld + gap;
                    for (int i = 0; i < rows; i++) {
                        fillRoundRect(g2, pad, rowsY + i * (lt + gap), inner, lt, radius);
                    }
                    break;
                case TABLE:
                    // 表头带（fillLight：token 阶梯 fillBase 下一档）+ 斑马行（偶 fillBase/奇 fillLight）
                    g2.setColor(light);
                    fillRoundRect(g2, pad, pad, inner, lt, radius);
                    int rowsTop = pad + lt + gap;
                    for (int i = 0; i < rows; i++) {
                        g2.setColor(i % 2 == 0 ? block : light);
                        fillRoundRect(g2, pad, rowsTop + i * (lt + gap), inner, lt, radius);
                    }
                    break;
                case LIST: {
                    int xs = t.getSpaceXs();
                    int rowH = Math.max(ld, 2 * lt + xs);
                    int textX = pad + ld + gap;
                    int tw = Math.max(0, w - textX - pad);
                    for (int i = 0; i < rows; i++) {
                        int yTop = pad + i * (rowH + gap);
                        int cy = yTop + rowH / 2;
                        g2.fill(new Ellipse2D.Float(pad, cy - ld / 2f, ld, ld));
                        fillRoundRect(g2, textX, yTop, tw, lt, radius);
                        fillRoundRect(g2, textX, yTop + lt + xs,
                                Math.round(tw * LIST_SUB_RATIO), lt, radius);
                    }
                    break;
                }
                default:
                    throw new IllegalStateException("unknown kind: " + kind);
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * 当前呼吸 alpha：全局禁动画 → 静态 {@value #PULSE_ALPHA_STATIC}；否则
     * {@code PULSE_ALPHA_MIN + (1-MIN)×|sin(π·pulse 相位)|}（0.55↔1.0 往返，
     * 周期边界 |sin| 连续无跳变）。
     */
    private float pulseAlpha() {
        if (!Animator.isAnimationsEnabled()) {
            return PULSE_ALPHA_STATIC;
        }
        float phase = anim.getProgress(CHANNEL_PULSE);
        return PULSE_ALPHA_MIN + (1f - PULSE_ALPHA_MIN)
                * Math.abs((float) Math.sin(Math.PI * phase));
    }

    /** 灰块色 × alpha（fill 系 token 为不透明色，直接重装 alpha 通道）。 */
    private static Color withAlpha(Color c, float alpha) {
        float clamped = Math.max(0f, Math.min(1f, alpha));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(),
                Math.round(255f * clamped));
    }

    // ==================== 无障碍（M3-14 口径） ====================

    /**
     * M3-14 无障碍基础：JComponent 默认返回 null，照 AstSwitch/AstWizard 口径惰性创建
     * {@link JComponent.AccessibleJComponent}，本组件语义经 AccessibleName 暴露。
     */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new JComponent.AccessibleJComponent() { };
        }
        return accessibleContext;
    }

    /** AccessibleName = 加载中（键 skeleton.accessible.name，纯装饰件一句语义）。 */
    private void updateAccessibleName() {
        getAccessibleContext().setAccessibleName(AstMessages.get("skeleton.accessible.name"));
    }

    // ==================== 自检 ====================

    /**
     * 自检入口：EDT 上跑 {@code runSelfCheck}（六型装配/尺寸公式/像素几何/呼吸通道/
     * 生命周期/无障碍），异常聚拢为 RuntimeException 抛出。
     */
    @Override
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstSkeleton self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        Theme t = ThemeManager.getCurrent();

        // ---- ① 六型装配：默认行数 + 型别 + null 守卫 ----
        assert new AstSkeleton(Kind.TEXT).getRows() == 3 : "TEXT 默认 3 行";
        assert new AstSkeleton(Kind.TITLE).getRows() == 1 : "TITLE 默认 1 行";
        assert new AstSkeleton(Kind.AVATAR).getRows() == 1 : "AVATAR 默认 1 行";
        assert new AstSkeleton(Kind.CARD).getRows() == 3 : "CARD 默认 3 行";
        assert new AstSkeleton(Kind.TABLE).getRows() == 4 : "TABLE 默认 4 行";
        assert new AstSkeleton(Kind.LIST).getRows() == 3 : "LIST 默认 3 行";
        assert of(Kind.LIST, 7).getKind() == Kind.LIST && of(Kind.LIST, 7).getRows() == 7
                : "of 快捷应装配型别与行数";
        boolean threw = false;
        try { new AstSkeleton(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstSkeleton(null) 应 IAE";

        // ---- ② 首选尺寸 = 派生公式（token 直算，间隔全 token）----
        int pad = t.getSpaceMd(), gap = t.getSpaceSm(), xs = t.getSpaceXs();
        int lt = t.getControlHeight(SizeTier.SMALL), ld = t.getControlHeight(SizeTier.DEFAULT);
        int listRowH = Math.max(ld, 2 * lt + xs);
        assert of(Kind.TEXT, 5).getPreferredSize()
                .equals(new Dimension(PREF_W_TEXT, 2 * pad + 5 * lt + 4 * gap))
                : "TEXT(5) 首选尺寸应=行×行高+行距+spaceMd 边距, got " + of(Kind.TEXT, 5).getPreferredSize();
        assert of(Kind.TITLE, 5).getPreferredSize()
                .equals(new Dimension(PREF_W_TITLE, 2 * pad + 5 * ld + 4 * gap))
                : "TITLE(5) 首选尺寸（DEFAULT 档行高）, got " + of(Kind.TITLE, 5).getPreferredSize();
        assert of(Kind.AVATAR, 1).getPreferredSize()
                .equals(new Dimension(2 * pad + ld, 2 * pad + ld))
                : "AVATAR 首选 = 直径+2×spaceMd, got " + of(Kind.AVATAR, 1).getPreferredSize();
        assert of(Kind.AVATAR, 5).getPreferredSize().equals(of(Kind.AVATAR, 1).getPreferredSize())
                : "AVATAR rows 不参与几何（V1 申报）";
        assert of(Kind.CARD, 5).getPreferredSize()
                .equals(new Dimension(PREF_W_CARD, 2 * pad + ld + gap + 5 * lt + 4 * gap))
                : "CARD(5) = 壳内边距+TITLE+gap+行, got " + of(Kind.CARD, 5).getPreferredSize();
        assert of(Kind.TABLE, 5).getPreferredSize()
                .equals(new Dimension(PREF_W_TABLE, 2 * pad + lt + gap + 5 * lt + 4 * gap))
                : "TABLE(5) = 表头+gap+斑马行, got " + of(Kind.TABLE, 5).getPreferredSize();
        assert of(Kind.LIST, 5).getPreferredSize()
                .equals(new Dimension(PREF_W_LIST, 2 * pad + 5 * listRowH + 4 * gap))
                : "LIST(5) = 行×max(头像径,双条高)+行距, got " + of(Kind.LIST, 5).getPreferredSize();

        // ---- ③ setRows：链式 + 尺寸刷新 + 重绘 + IAE 守卫 ----
        RepaintManager savedRm = RepaintManager.currentManager(null);
        RecordingRepaintManager rec = new RecordingRepaintManager();
        RepaintManager.setCurrentManager(rec);
        try {
            AstSkeleton sk = of(Kind.TEXT, 2);
            sk.setSize(sk.getPreferredSize());
            rec.reset();
            AstSkeleton ret = sk.setRows(6);
            assert ret == sk : "setRows 应链式返回 this";
            assert sk.getRows() == 6 : "setRows(6) 应生效";
            assert sk.getPreferredSize().height == 2 * pad + 6 * lt + 5 * gap
                    : "setRows 后首选尺寸应刷新, got " + sk.getPreferredSize();
            assert rec.dirty(sk) != null : "setRows 应触发重绘";
            threw = false;
            try { sk.setRows(0); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setRows(0) 应 IAE";
            threw = false;
            try { sk.setRows(-1); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setRows(-1) 应 IAE";
        } finally {
            RepaintManager.setCurrentManager(savedRm);
        }

        // ---- ④ 呼吸通道注册：pulse @ animBase 档 ----
        assert anim.has(CHANNEL_PULSE) : "构造期应注册 pulse 通道";
        assert anim.get(CHANNEL_PULSE) != null
                && anim.get(CHANNEL_PULSE).getBaseDurationMs() == theme().getAnimBase()
                : "pulse 通道时长应为 animBase 档, got "
                  + (anim.get(CHANNEL_PULSE) == null ? "null" : anim.get(CHANNEL_PULSE).getBaseDurationMs());

        // ---- ⑤ alpha 映射：|sin(π·phase)| 往返 0.55↔1.0 + 禁动画静态 0.85 优先 ----
        boolean prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(true);
        try {
            AstSkeleton sk5 = of(Kind.TEXT, 3);
            sk5.anim.setProgress(CHANNEL_PULSE, 0f);
            assertPixel(render(sk5), pad + 5, pad + lt / 2, t.getFillBase(),
                    Math.round(255f * PULSE_ALPHA_MIN), "pulse 相位 0 → 呼吸谷值 0.55");
            sk5.anim.setProgress(CHANNEL_PULSE, 0.5f);
            assertPixel(render(sk5), pad + 5, pad + lt / 2, t.getFillBase(), 255,
                    "pulse 相位 0.5 → 呼吸峰值 1.0");
            float quarter = PULSE_ALPHA_MIN + (1f - PULSE_ALPHA_MIN)
                    * Math.abs((float) Math.sin((float) Math.PI * 0.25f));
            sk5.anim.setProgress(CHANNEL_PULSE, 0.25f);
            assertPixel(render(sk5), pad + 5, pad + lt / 2, t.getFillBase(),
                    Math.round(255f * quarter), "pulse 相位 0.25 → |sin| 中间值");
            // 禁动画静态优先（进度仍 0.25，但绘制取静态 0.85）
            Animator.setAnimationsEnabled(false);
            assertPixel(render(sk5), pad + 5, pad + lt / 2, t.getFillBase(),
                    Math.round(255f * PULSE_ALPHA_STATIC), "禁动画 → 静态 alpha 0.85");
            Animator.setAnimationsEnabled(true);
        } finally {
            Animator.setAnimationsEnabled(prevAnim);
        }

        // ---- ⑥ 禁动画静态像素：六型几何逐像素（灰块 rgbNear fillBase@0.85，行距/边距不绘制）----
        prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        try {
            Theme t6 = ThemeManager.getCurrent();
            int expA = Math.round(255f * PULSE_ALPHA_STATIC);

            // TEXT 4 行：行几何 = pad + i·(行高+行距)，行间/上下边距不绘制
            AstSkeleton text = of(Kind.TEXT, 4);
            BufferedImage img = render(text);
            for (int i = 0; i < 4; i++) {
                assertPixel(img, pad + 5, pad + i * (lt + gap) + lt / 2, t6.getFillBase(), expA,
                        "TEXT 行 " + i + " 中心");
            }
            assertBlank(img, pad + 5, pad + lt + gap / 2, "TEXT 行距空白");
            assertBlank(img, text.getWidth() / 2, pad / 2, "TEXT 上边距空白");
            assertBlank(img, text.getWidth() / 2, text.getHeight() - pad / 2, "TEXT 下边距空白");

            // TITLE：DEFAULT 档行高 + 50% 宽（右半空白）
            AstSkeleton title = of(Kind.TITLE, 2);
            img = render(title);
            assertPixel(img, pad + 5, pad + ld / 2, t6.getFillBase(), expA, "TITLE 行 0 中心");
            int titleW = Math.round((title.getWidth() - 2 * pad) * TITLE_W_RATIO);
            assertBlank(img, pad + titleW + 5, pad + ld / 2, "TITLE 50% 宽右侧空白");

            // AVATAR：圆心 fillBase、圆外角空白
            AstSkeleton avatar = of(Kind.AVATAR, 1);
            img = render(avatar);
            assertPixel(img, pad + ld / 2, pad + ld / 2, t6.getFillBase(), expA, "AVATAR 圆心");
            assertBlank(img, pad + 2, pad + 2, "AVATAR 圆外角落空白");

            // CARD：壳内 TITLE 条 + 首根 TEXT 条；壳底 fillBlank 满铺（间隙=壳底色非透明）；
            // 灰块叠在不透明壳底上 → 期望像素 = fillBase@0.85 对 fillBlank 的合成色
            AstSkeleton card = of(Kind.CARD, 3);
            img = render(card);
            Color cardBlock = blendOver(t6.getFillBase(), t6.getFillBlank(), PULSE_ALPHA_STATIC);
            assertPixel(img, pad + 5, pad + ld / 2, cardBlock, 255, "CARD 内 TITLE 条");
            assertPixel(img, pad + 5, pad + ld + gap + lt / 2, cardBlock, 255,
                    "CARD 内首根 TEXT 条");
            assertPixel(img, card.getWidth() / 2, pad / 2, t6.getFillBlank(), 255,
                    "CARD 上边距 = fillBlank 壳底");

            // TABLE：表头 fillLight（token 阶梯提亮一档）+ 斑马行 偶 fillBase/奇 fillLight
            AstSkeleton table = of(Kind.TABLE, 3);
            img = render(table);
            assertPixel(img, pad + 5, pad + lt / 2, t6.getFillLight(), expA,
                    "TABLE 表头带 fillLight");
            assertPixel(img, pad + 5, pad + lt + gap + lt / 2, t6.getFillBase(), expA,
                    "TABLE 斑马行 0 fillBase");
            assertPixel(img, pad + 5, pad + lt + gap + (lt + gap) + lt / 2, t6.getFillLight(),
                    expA, "TABLE 斑马行 1 fillLight");
            assertBlank(img, pad + 5, pad + lt + gap / 2, "TABLE 表头-首行行距空白");

            // LIST：行 = 头像圆 + 双 TEXT 条；条距/头像-文本距空白
            AstSkeleton list = of(Kind.LIST, 2);
            img = render(list);
            int textX = pad + ld + gap;
            assertPixel(img, pad + ld / 2, pad + listRowH / 2, t6.getFillBase(), expA,
                    "LIST 行 0 头像圆心");
            assertPixel(img, textX + 5, pad + lt / 2, t6.getFillBase(), expA,
                    "LIST 行 0 主条（全宽）");
            assertPixel(img, textX + 5, pad + lt + xs + lt / 2, t6.getFillBase(), expA,
                    "LIST 行 0 次条（60% 宽）");
            assertBlank(img, textX + 5, pad + lt + xs / 2, "LIST 双条距空白");
            assertBlank(img, pad + ld + gap / 2, pad + lt / 2, "LIST 头像-文本距空白");
        } finally {
            Animator.setAnimationsEnabled(prevAnim);
        }

        // ---- ⑦ 呼吸生命周期：addNotify 启动 / removeNotify 停 / 重挂恢复（真窗口）----
        prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(true);
        JFrame lifeFrame = null;
        try {
            AstSkeleton life = of(Kind.TABLE, 4);
            lifeFrame = new JFrame("AstSkeleton pulse lifecycle self-check");
            lifeFrame.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
            lifeFrame.getContentPane().add(life);
            lifeFrame.setSize(360, 260);
            lifeFrame.setVisible(true);
            assert life.anim.get(CHANNEL_PULSE).isRunning()
                    : "addNotify 后 pulse 循环应运行（goLoop）";
            lifeFrame.getContentPane().remove(life);
            assert !life.anim.get(CHANNEL_PULSE).isRunning()
                    : "removeNotify（基类 stopAll）后 pulse 应停（注册保留）";
            assert life.anim.has(CHANNEL_PULSE) : "removeNotify 后 pulse 注册应保留";
            lifeFrame.getContentPane().add(life);
            lifeFrame.revalidate();
            assert life.anim.get(CHANNEL_PULSE).isRunning() : "重挂后 pulse 应恢复";
            // 收尾：摘层停循环（Timeline 教训：goLoop 不停 → JVM 挂住）
            lifeFrame.getContentPane().remove(life);
            life.anim.stopAll();

            // 禁动画时 addNotify 不得进时钟
            Animator.setAnimationsEnabled(false);
            AstSkeleton frozen = of(Kind.TEXT, 2);
            JFrame frozenFrame = new JFrame("AstSkeleton frozen self-check");
            frozenFrame.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
            frozenFrame.getContentPane().add(frozen);
            frozenFrame.setSize(200, 120);
            frozenFrame.setVisible(true);
            assert !frozen.anim.get(CHANNEL_PULSE).isRunning()
                    : "禁动画时 pulse 不得进时钟（goLoop 既有降级口径）";
            frozenFrame.getContentPane().remove(frozen);
            frozenFrame.dispose();
            Animator.setAnimationsEnabled(true);
        } finally {
            if (lifeFrame != null) lifeFrame.dispose();
            Animator.setAnimationsEnabled(prevAnim);
        }

        // ---- ⑧ 无障碍名：AccessibleName = skeleton.accessible.name ----
        assert AstMessages.get("skeleton.accessible.name")
                .equals(of(Kind.TEXT, 1).getAccessibleContext().getAccessibleName())
                : "AccessibleName 应为 skeleton.accessible.name 取值, got "
                  + of(Kind.TEXT, 1).getAccessibleContext().getAccessibleName();

        // ---- ⑨ 整件渲染烟雾：六型 × 双主题，无异常且灰块像素存在（禁动画取静态 0.85 确定）----
        String savedTheme = ThemeManager.getCurrent().getName();
        prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        try {
            for (String themeName : new String[]{savedTheme,
                    "element-light".equals(savedTheme) ? "element-dark" : "element-light"}) {
                ThemeManager.setCurrent(themeName);
                Theme th = ThemeManager.getCurrent();
                for (Kind k : Kind.values()) {
                    AstSkeleton sk = of(k, 3);
                    BufferedImage bi = render(sk);
                    assert bi != null && bi.getWidth() > 0 && bi.getHeight() > 0;
                    assert countColored(bi) > 100
                            : k + " @ " + themeName + " 渲染应有足量灰块像素";
                    Color expect = k == Kind.CARD
                            ? blendOver(th.getFillBase(), th.getFillBlank(), PULSE_ALPHA_STATIC)
                            : th.getFillBase();
                    int expectA = k == Kind.CARD ? 255 : Math.round(255f * PULSE_ALPHA_STATIC);
                    assert countNearAlpha(bi, expect, expectA) > 0
                            : k + " @ " + themeName + " 应有 fillBase 灰块像素";
                }
            }
        } finally {
            ThemeManager.setCurrent(savedTheme);
            Animator.setAnimationsEnabled(prevAnim);
        }
    }

    // ==================== 自检辅助 ====================

    /** 离屏渲染：首选尺寸 + 直接 paint（无子组件/无边框，等价 paintComponent）。 */
    private static BufferedImage render(AstSkeleton sk) {
        sk.setSize(sk.getPreferredSize());
        sk.doLayout();
        BufferedImage bi = new BufferedImage(sk.getWidth(), sk.getHeight(),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            sk.paint(g);
        } finally {
            g.dispose();
        }
        return bi;
    }

    /** 像素断言：rgb 通道 ±6 近似色 + alpha 通道 ±6。 */
    private static void assertPixel(BufferedImage img, int x, int y, Color rgb, int alpha,
                                    String where) {
        int px = img.getRGB(x, y);
        int a = (px >>> 24) & 0xFF;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        assert Math.abs(a - alpha) <= 6
                && Math.abs(r - rgb.getRed()) <= 6
                && Math.abs(g - rgb.getGreen()) <= 6
                && Math.abs(b - rgb.getBlue()) <= 6
                : where + " 像素不符: got argb(" + a + "," + r + "," + g + "," + b
                  + ") expect ~(" + alpha + "," + rgb.getRed() + "," + rgb.getGreen() + ","
                  + rgb.getBlue() + ") at (" + x + "," + y + ")";
    }

    /** 空白断言：该点不得绘制（alpha == 0——行距/边距/圆外区）。 */
    private static void assertBlank(BufferedImage img, int x, int y, String where) {
        int a = (img.getRGB(x, y) >>> 24) & 0xFF;
        assert a == 0 : where + " 不得绘制, got alpha " + a + " at (" + x + "," + y + ")";
    }

    /** src@alpha 合成到不透明 dst 上的颜色（Java2D src-over 数学，自检期望值计算）。 */
    private static Color blendOver(Color src, Color dst, float alpha) {
        return new Color(
                Math.round(src.getRed() * alpha + dst.getRed() * (1f - alpha)),
                Math.round(src.getGreen() * alpha + dst.getGreen() * (1f - alpha)),
                Math.round(src.getBlue() * alpha + dst.getBlue() * (1f - alpha)));
    }

    /** 非透明像素计数（烟雾：整件确有绘制）。 */
    private static int countColored(BufferedImage img) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 0) n++;
            }
        }
        return n;
    }

    /** 近似色（rgb ±8）且 alpha ±10 的像素计数（fillBase 灰块存在性）。 */
    private static int countNearAlpha(BufferedImage img, Color c, int alpha) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                int a = (px >>> 24) & 0xFF;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(a - alpha) <= 10 && Math.abs(r - c.getRed()) <= 8
                        && Math.abs(g - c.getGreen()) <= 8 && Math.abs(b - c.getBlue()) <= 8) {
                    n++;
                }
            }
        }
        return n;
    }

    /** 录制版 RepaintManager：记录组件收到的 addDirtyRegion 并集（setRows 重绘断言）。 */
    private static final class RecordingRepaintManager extends RepaintManager {
        private final Map<JComponent, Rectangle> regions = new HashMap<JComponent, Rectangle>();

        @Override
        public void addDirtyRegion(JComponent c, int x, int y, int w, int h) {
            synchronized (regions) {
                Rectangle cur = regions.get(c);
                Rectangle add = new Rectangle(x, y, Math.max(0, w), Math.max(0, h));
                regions.put(c, cur != null && !cur.isEmpty() ? cur.union(add) : add);
            }
            super.addDirtyRegion(c, x, y, w, h);
        }

        Rectangle dirty(JComponent c) {
            synchronized (regions) {
                Rectangle r = regions.get(c);
                return r != null ? new Rectangle(r) : null;
            }
        }

        void reset() { synchronized (regions) { regions.clear(); } }
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstSkeleton(Kind.TEXT).selfCheck();
    }
}
