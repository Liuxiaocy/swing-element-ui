package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.AffineTransform;
import java.awt.geom.RoundRectangle2D;

/**
 * 全局加载遮罩组件 — Element UI Loading 风格的 Swing 实现。
 * <p>
 * 两种模式：
 * <ul>
 *   <li>{@link Mode#WRAP} — 包裹任意 JComponent，调用
 *       {@link #showLoading(String)} / {@link #hideLoading()} 显示覆盖层</li>
 *   <li>{@link Mode#FULLSCREEN} — 作为 JFrame 的 GlassPane，全屏锁定 + 遮罩</li>
 * </ul>
 *
 * <p>核心特性：
 * <ul>
 *   <li>Spinner：12 段弧线旋转指示器（Element UI 经典环形进度）</li>
 *   <li>Text：可选文字提示（如 "加载中…"），支持动态更新</li>
 *   <li>Fade Animator：显隐 220ms opacity 过渡</li>
 *   <li>延迟显示（{@link #setDelay(int)}）：短请求不闪烁</li>
 *   <li>冻结层：loading 期间拦截鼠标/键盘事件</li>
 *   <li>可自定义遮罩颜色和指示器尺寸</li>
 * </ul>
 *
 * <p>使用方式：
 * <pre>
 *   // wrap 模式
 *   AstLoading loader = new AstLoading(Mode.WRAP, myTargetComp);
 *   loader.showLoading("数据加载中…");
 *   loader.hideLoading();
 *
 *   // fullscreen 模式
 *   AstLoading loader = new AstLoading(Mode.FULLSCREEN, null);
 *   myFrame.setGlassPane(loader);
 *   loader.showLoading("正在提交请求…");
 *   loader.hideLoading();
 * </pre>
 */
public class AstLoading extends AstAbstractComponent {
    /** 加载模式枚举：WRAP（包裹目标组件）或 FULLSCREEN（全屏 GlassPane）。 */
    public enum Mode { WRAP, FULLSCREEN }

    /** 加载模式。 */
    private final Mode mode;
    /** WRAP 模式下被包裹的目标组件；FULLSCREEN 模式为 null。 */
    private final JComponent target; // wrap mode target; FULLSCREEN uses null

    /** 旋转循环动画（共享时钟 Animator）：驱动 spinner 弧线旋转。 */
    private final Animator spinLoop;
    /** 当前旋转角度（弧度，0..2π）。 */
    private float angle;  // radians
    /**
     * 旋转周期（ms/圈）：Element UI 常规节奏约 1s 一圈。
     * Bug 10：旧实现 449ms/圈（30ms tick × 0.42 rad/tick ≈ 2 圈/秒），用户长期反馈过快，
     * Phase D 迁移 Animator.goLoop 时逐毫秒保留了旧速——本修复只改传入周期参数，不动 Animator。
     */
    private static final int SPIN_CYCLE_MS = 1000;

    /** 当前是否处于显示（加载中）状态。 */
    private boolean visible = false;
    /** 加载提示文字。 */
    private String text = "";

    /** 默认遮罩底色（FULLSCREEN 模式，light 惯例）：半透明浅灰亮纱。
     *  S-11 遮罩统一：alpha 0xA0(63%)→0xB2(178，70%)，与 AstProgressOverlay 非模态加载纱同档。 */
    private static final Color MASK_FULLSCREEN = new Color(0xE9, 0xEB, 0xEF, 0xB2);
    /** dark 深纱 alpha：须显著高于亮纱（0xE0=88%，保持），才能在暗页面上压住内容、突出 spinner。 */
    private static final int MASK_ALPHA_DARK = 0xE0;
    /** 默认指示器外径（px）。评审批 D：68→48（与 AstProgressOverlay 统一，原同族两档）。 */
    public static final int DEFAULT_SPINNER_SIZE = 48;
    /** 加载卡基础宽度（px）。 */
    private static final int CARD_W = 220;
    /** 加载卡基础高度（px）。 */
    private static final int CARD_H = 160;
    /** 文案单行最大宽度（px）：超过即按卡宽逐字换行（换行优先于截断，信息不丢）。 */
    private static final int TEXT_MAX_W = 200;
    /** 文案最大行数：超限末行省略号截断，完整文案转 tooltip。 */
    private static final int MAX_TEXT_LINES = 5;
    /** 多行文案行距附加值（px）：行高 = 字体高度 + 此值。S2 token 化：= Space.XS（4，值不变）。 */
    private static final int TEXT_LINE_GAP = 4;
    /** spinner↔文字垂直间距（px）。S2：22→24（= Space.LG，R5 收编）。 */
    private static final int SPINNER_TEXT_GAP = 24;
    /** 加载卡横向内边距合计（px）：单行/换行卡宽公式共用。S2 token 化：= LG(24)+MD(16)（值不变）。 */
    private static final int CARD_PAD_X_TOTAL = 24 + 16;
    /** 单行文案测量加成（px，文字两侧呼吸）。S2 token 化：= LG(24)（值不变）。 */
    private static final int TEXT_W_BREATHE = 24;

    /** 自定义遮罩底色（含 alpha）。null 表示使用模式默认色。 */
    private Color bgColor;                       // null = 用模式默认色
    /** 环形指示器外径（px）。默认 48（评审批 D，与 AstProgressOverlay 统一）。 */
    private int spinnerSize = DEFAULT_SPINNER_SIZE;
    /** 延迟显示毫秒数（0 = 立即显示）。 */
    private int showDelay;                       // 0 = 立即显示
    /** 延迟显示计时器（非重复）。 */
    private Timer delayTimer;                     // 延迟显示计时器（非重复）
    /** 已调用 showLoading 但延迟期未到（尚未淡入）。 */
    private boolean pendingShow;                  // 已 showLoading 但延迟未到（尚未淡入）

    /**
     * 冻结层：loading 激活期间拦截鼠标/键盘事件。
     * FULLSCREEN：消费窗口内一切鼠标与键盘事件（用户明确要求"冻结屏幕，防止用户操作"）。
     * WRAP：仅消费落在 wrap 边界内的鼠标事件，遮罩区域不可交互。
     * 常驻注册 + isFreezing() 快速短路，无需管理注册/注销时序。
     */
    private final java.awt.event.AWTEventListener freezeListener = new java.awt.event.AWTEventListener() {
        /**
         * 冻结监听（常驻注册）：FREEZING 态下 FULLSCREEN 消费一切鼠标事件，WRAP 仅消费 wrap 边界内事件。
         *
         * @param ev 待分派的 AWT 事件
         */
        public void eventDispatched(AWTEvent ev) {
            if (!isFreezing()) return;
            if (ev instanceof java.awt.event.MouseEvent) {
                if (mode == Mode.FULLSCREEN) { ((java.awt.event.MouseEvent) ev).consume(); return; }
                Component src = ((java.awt.event.MouseEvent) ev).getComponent();
                if (src == null || !isShowing()) return;
                java.awt.Point p = SwingUtilities.convertPoint(
                        src, ((java.awt.event.MouseEvent) ev).getPoint(), AstLoading.this);
                if (p.x >= 0 && p.y >= 0 && p.x < getWidth() && p.y < getHeight()) {
                    ((java.awt.event.MouseEvent) ev).consume();
                }
            } else if (ev instanceof java.awt.event.KeyEvent && mode == Mode.FULLSCREEN) {
                ((java.awt.event.KeyEvent) ev).consume();
            }
        }
    };

    /** 遮罩仍显著（含淡出过程）且逻辑上处于 loading 时视为冻结。 */
    private boolean isFreezing() { return visible || anim.getProgress("fade") > 0.3f; }

    /**
     * 初始化组件：注册 fade 动画通道。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("fade", theme().getAnimBase(), Easing::easeOut);
    }

    /**
     * 构造加载遮罩组件。
     *
     * @param mode   加载模式：{@link Mode#WRAP} 或 {@link Mode#FULLSCREEN}
     * @param target WRAP 模式下被包裹的目标组件；FULLSCREEN 模式传 null
     * @throws IllegalArgumentException 参数不合法时抛出
     */
    public AstLoading(Mode mode, JComponent target) {
        if (mode == null) throw failConstruction("mode must not be null");
        this.mode = mode;
        this.target = target;
        // setOpaque(false) handled by AstAbstractComponent
        // Initially not visible; caller shows via showLoading
        setVisible(false);
        if (mode == Mode.WRAP) {
            if (target == null) throw failConstruction("target must not be null in WRAP mode");
            setLayout(new BorderLayout());
            add(target, BorderLayout.CENTER);
        } else {
            setLayout(null);
        }
        // 旋转收编共享时钟：angle 由循环相位 v∈[0,1) 映射为 0..2π（旧实现 angle 从任意相位继续，
        // 新实现每轮从 0 起步——旋转是周期的，视觉等价；angle 无外部依赖）。
        // fade 门控保留旧 spinTimer 语义：遮罩 alpha ≤ 0.01（淡出后）不重绘。
        spinLoop = new Animator(SPIN_CYCLE_MS, Easing::linear, new Animator.Listener() {
            /**
             * 旋转循环回调：把相位 v 映射为 0..2π 旋转角；遮罩淡出后（fade ≤ 0.01）不重绘。
             *
             * @param v 循环相位 [0,1)
             */
            public void update(float v) {
                angle = v * 2f * (float) Math.PI;
                float fade = anim.getProgress("fade");
                if (fade <= 0.01f) return;                // 淡出后不重绘（原门控）
                if (fade < 0.99f || mode == Mode.FULLSCREEN) {
                    repaint();                            // 淡入/淡出中（遮罩与文字 alpha 变化）或
                    return;                               // 全屏模式（卡几何复杂且低频）——全域
                }
                repaint(spinnerDirtyRect());              // 常驻 WRAP：仅 spinner 旋转脏区（M3-16，
                                                           // 遮罩覆盖宿主全域时每帧全量重绘是热点）
            }
        });
        Toolkit.getDefaultToolkit().addAWTEventListener(freezeListener,
                AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK
                        | AWTEvent.MOUSE_WHEEL_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
    }

    /**
     * spinner 旋转脏区（M3-16 脏矩形优化）：与 paintComponent 的 WRAP 模式 spinner 几何
     * 同源（中心 cx=W/2、cy=H/2−(有文案?14:0)，外延 r+lineLen/2+strokeW/2），加 2px AA
     * 余量并钳到组件边界。FULLSCREEN 模式不走此路（回调内已分流全域）。
     *
     * @return spinner 外接脏矩形（组件坐标）
     */
    java.awt.Rectangle spinnerDirtyRect() {
        int W = getWidth(), H = getHeight();
        if (W <= 0 || H <= 0) return new java.awt.Rectangle(0, 0, 0, 0);
        int cx = W / 2;
        int cy = H / 2 - (text.isEmpty() ? 0 : 14);
        float scale = spinnerSize / (float) DEFAULT_SPINNER_SIZE;
        int lineLen = Math.max(4, Math.round(spinnerSize * 12f / DEFAULT_SPINNER_SIZE));
        int r = Math.max(lineLen / 2 + 1, spinnerSize / 2 - lineLen / 2);
        float strokeW = Math.max(2f, 4.5f * scale);
        int ext = Math.round(r + lineLen / 2f + strokeW / 2f) + 2;   // +2 AA 余量
        int x = Math.max(0, cx - ext), y = Math.max(0, cy - ext);
        int w = Math.min(W, cx + ext) - x, h = Math.min(H, cy + ext) - y;
        return new java.awt.Rectangle(x, y, Math.max(1, w), Math.max(1, h));
    }

    /**
     * 获取加载模式。
     *
     * @return 当前 {@link Mode}
     */
    public Mode getMode() { return mode; }

    /**
     * 获取 WRAP 模式下的目标组件。
     *
     * @return 目标组件，FULLSCREEN 模式返回 null
     */
    public JComponent getTarget() { return target; }

    /**
     * 获取当前加载提示文字。
     *
     * @return 提示文字
     */
    public String getText() { return text; }

    /**
     * 判断 loading 遮罩是否处于显示状态。
     *
     * @return true 表示正在显示
     */
    public boolean isLoadingVisible() { return visible; }

    /**
     * 获取当前遮罩透明度（0.0 ~ 1.0）。
     *
     * @return overlay alpha 值
     */
    public float getOverlayAlpha() { return anim.getProgress("fade"); }

    /**
     * 设置自定义遮罩底色（含 alpha）。传 null 恢复模式默认色。
     *
     * @param c 遮罩颜色，null 表示使用默认色
     */
    public void setBgColor(Color c) { bgColor = c; repaint(); }

    /**
     * 返回实际生效的遮罩底色（未自定义时为模式默认色）。
     * <p>WRAP 默认 = 主题 fillBlank（light #FFFFFF 与旧白一致；dark 下不再白罩刺眼）；
     * FULLSCREEN 默认 = 亮纱/深纱随主题（见 {@link #defaultFullscreenMask()}）。</p>
     *
     * @return 当前遮罩颜色
     */
    public Color getBgColor() {
        return bgColor != null ? bgColor
                : (mode == Mode.FULLSCREEN ? defaultFullscreenMask() : theme().getFillBlank());
    }

    /**
     * FULLSCREEN 模式默认纱罩：light 亮纱（历史值 0xE9EBEF α0xA0，零变化）；
     * dark 深纱（fillBase α0xE0）——全屏纱在暗页面上应偏暗，亮纱刺眼且压不住内容。
     * alpha 取高值：半透明深纱会透出纱下亮内容（与亮纱同病）。
     *
     * @return 当前主题的 FULLSCREEN 默认纱色
     */
    private Color defaultFullscreenMask() {
        if (!theme().isDark()) return MASK_FULLSCREEN;
        Color fb = theme().getFillBase();
        return new Color(fb.getRed(), fb.getGreen(), fb.getBlue(), MASK_ALPHA_DARK);
    }

    /**
     * 遮罩之下宿主面的合成参考（spin ink 的 composite 基准）：light 惯例白页面（历史值，
     * 零变化）；dark 取 fillBlank —— 全屏 glassPane 之下即应用页面，页面底≈fillBlank。
     * 对不透明纱（WRAP/dark 深纱高 α）合成结果≈纱色本身，参考面仅对半透明纱起作用。
     *
     * @return 宿主参考面
     */
    private Color maskHostRef() {
        return theme().isDark() ? theme().getFillBlank() : Color.WHITE;
    }

    /**
     * 旋转指示器前导段 ink：primary 派生到对遮罩合成面 ≥3.0:1（WCAG 1.4.11 非文字对比度）。
     * <p>12 段沿旋转方向做 alpha 尾迹淡化（0.12~1.0，运动语义，淡化段不作断言对象），
     * 达标对象为前导全不透明段；「加载中」文字与指示器表达同一状态（冗余），
     * 但 text 为空时指示器是唯一指示，故统一按达标派生。</p>
     *
     * @return 派生后的指示器 ink
     */
    private Color spinInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getPrimary(),
                org.swelement.core.ElementTheme.composite(getBgColor(), maskHostRef()), 3.0f);
    }

    /**
     * 设置环形指示器外径（px）。弧线长度和线宽按比例缩放，最小 16。
     *
     * @param px 外径值（px），必须 &gt;= 16
     */
    public void setSpinnerSize(int px) {
        if (px < 16) throw new IllegalArgumentException("spinner size must be >= 16: " + px);
        spinnerSize = px;
        repaint();
    }

    /**
     * 获取环形指示器外径（px）。
     *
     * @return 外径值
     */
    public int getSpinnerSize() { return spinnerSize; }

    /**
     * 设置延迟显示毫秒数。请求在 delay 内结束时完全不显示遮罩，避免短请求闪烁。
     *
     * @param ms 延迟毫秒数，必须 &gt;= 0
     */
    public void setDelay(int ms) {
        if (ms < 0) throw new IllegalArgumentException("delay must be >= 0: " + ms);
        showDelay = ms;
    }

    /**
     * 获取延迟显示毫秒数。
     *
     * @return 延迟毫秒数
     */
    public int getDelay() { return showDelay; }

    // ==================== service 便捷门面（W14-T6） ====================

    /**
     * <b>service 门面</b>（W14-T6）：一步创建 FULLSCREEN 加载遮罩并挂到 owner 所在窗口的
     * glassPane 上立即显示——「开始转圈」的单行写法；返回实例供调用方在任务完成时调
     * {@link #hideLoading()} 收口（<b>生命周期归调用方</b>：本方法不登记任何全局表，
     * 不调 hideLoading 则遮罩一直在）。等价于文档用法
     * {@code new AstLoading(Mode.FULLSCREEN, null) + setGlassPane + showLoading(text)}。
     * <p>注意：会<b>替换</b>宿主窗口既有 glassPane（调用方如需还原自行暂存）；
     * {@link #hideLoading()} 只隐藏不还原 glassPane 装配。EDT 调用（库内一致口径）。</p>
     *
     * @param owner 任意已入窗口层级的组件或窗口本身（定位宿主 window），不能为 null
     * @param text 加载文案（null 视为空串）
     * @return 已显示的 FULLSCREEN 加载遮罩实例（调用方持有并负责 {@link #hideLoading()}）
     * @throws IllegalArgumentException owner 为 null，或不在任何窗口层级中
     */
    public static AstLoading service(Component owner, String text) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        Window w = owner instanceof Window ? (Window) owner : SwingUtilities.getWindowAncestor(owner);
        if (!(w instanceof javax.swing.RootPaneContainer)) {
            throw new IllegalArgumentException("owner must be attached to a window hierarchy");
        }
        AstLoading loading = new AstLoading(Mode.FULLSCREEN, null);
        ((javax.swing.RootPaneContainer) w).getRootPane().setGlassPane(loading);
        loading.showLoading(text);
        return loading;
    }

    /**
     * 显示加载遮罩。若设置了延迟，则延迟期满后才开始淡入。
     *
     * @param loadingText 加载提示文字，null 视为空串
     */
    public void showLoading(String loadingText) {
        if (loadingText == null) loadingText = "";
        this.text = loadingText;
        updateTextTooltip();
        this.visible = true;
        cancelDelay();
        if (showDelay > 0) {
            // 延迟期内不落笔；到期仍 visible 才开始淡入
            pendingShow = true;
            delayTimer = new Timer(showDelay, new ActionListener() { public void actionPerformed(ActionEvent e) {
                ((Timer) e.getSource()).stop();
                delayTimer = null;
                if (!visible) { pendingShow = false; return; }
                pendingShow = false;
                beginShow();
            }});
            delayTimer.setRepeats(false);
            delayTimer.start();
            return;
        }
        beginShow();
    }

    /**
     * 取消延迟显示计时器。
     */
    private void cancelDelay() {
        if (delayTimer != null) { delayTimer.stop(); delayTimer = null; }
        pendingShow = false;
    }

    /**
     * 执行淡入显示：启动旋转定时器、触发 fade 动画。
     * WRAP 模式在淡入完成后隐藏 target 组件以防止闪烁。
     */
    private void beginShow() {
        // ensure parent sizing in wrap mode (target size + overlay same size)
        if (mode == Mode.WRAP) {
            setSize(getParent() != null ? getParent().getSize() : getPreferredSize());
        }
        anim.get("fade").stop();
        if (mode == Mode.WRAP) {
            // 淡入完成后藏起 target：不透明子组件（如 AstProgress）的 paintImmediately
            // 会绕过 paintChildren 里的 overlay 直接上屏，动画透过遮罩闪烁的根因。
            // 遮罩此时已完全不透明，视觉无差别，但 target 不再产生 dirty region。
            anim.get("fade").go(anim.getProgress("fade"), 1f, new Runnable() { public void run() {
                if (visible && target != null && target.isVisible()) {
                    target.setVisible(false);
                    repaint();
                }
            }});
        } else {
            anim.goTo("fade", 1f);
        }
        if (!spinLoop.isRunning()) spinLoop.goLoop(SPIN_CYCLE_MS);
        // For FULLSCREEN GlassPane usage: we become visible
        if (mode == Mode.FULLSCREEN) {
            setVisible(true);
        }
        // For WRAP mode: setVisible to true (overlay + target both inside self)
        if (mode == Mode.WRAP) {
            setVisible(true);
        }
        requestRepaintAll();
    }

    /**
     * 隐藏加载遮罩：停止旋转定时器，触发 fade 淡出动画。
     * WRAP 模式在淡出前恢复 target 组件可见性。
     */
    public void hideLoading() {
        cancelDelay();
        this.visible = false;
        setToolTipText(null); // tooltip 只在 loading 期间携带完整文案
        if (mode == Mode.WRAP && target != null && !target.isVisible()) {
            // 恢复 target：遮罩尚在（将淡出），先画回来再渐隐，无闪空帧。
            // BorderLayout 对不可见组件不布局，恢复后需重排。
            target.setVisible(true);
            revalidate();
            doLayout();
        }
        if (spinLoop.isRunning()) spinLoop.stop();
        anim.get("fade").stop();
        anim.get("fade").go(anim.getProgress("fade"), 0f, new Runnable() { public void run() {
            if (mode == Mode.FULLSCREEN) {
                setVisible(false);
            }
            requestRepaintAll();
        }});
    }

    /**
     * 请求自身及父组件重绘。
     */
    private void requestRepaintAll() {
        repaint();
        if (getParent() != null) getParent().repaint();
    }

    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    @Override public Dimension getPreferredSize() {
        if (mode == Mode.WRAP && target != null) return target.getPreferredSize();
        return new Dimension(420, 280);
    }

    @Override public Dimension getMinimumSize() {
        if (mode == Mode.WRAP && target != null) return target.getMinimumSize();
        return new Dimension(160, 140);
    }

    @Override protected void paintChildren(Graphics g) {
        // Wrap mode: paint children (target JComponent) normally FIRST
        if (mode == Mode.WRAP) {
            super.paintChildren(g);
        }
        // Then paint overlay OVER the target / glass pane background
        if (anim.getProgress("fade") > 0.01f) {
            paintOverlay(g);
        }
    }

    @Override protected void paintComponent(Graphics g) {
        if (mode == Mode.FULLSCREEN) {
            // Fullscreen: paint background mask in paintComponent too (for when no children exist)
            if (anim.getProgress("fade") > 0.01f) {
                paintOverlayBgOnly(g);
            }
        }
        // Wrap mode: component itself has no background; target is painted in paintChildren
    }

    /**
     * 铺遮罩底色：自定义 setBgColor 优先，否则用模式默认色，alpha 再乘淡入进度。
     *
     * @param g2 目标画布
     * @param w  宽度
     * @param h  高度
     */
    private void paintMask(Graphics2D g2, int w, int h) {
        Color base = getBgColor();
        float overlay = anim.getProgress("fade");
        g2.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(),
                Math.round(base.getAlpha() * overlay)));
        g2.fillRect(0, 0, w, h);
    }

    private void paintOverlayBgOnly(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        paintMask(g2, getWidth(), getHeight());
        g2.dispose();
    }

    private void paintOverlay(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int W = getWidth(), H = getHeight();
        float overlay = anim.getProgress("fade");

        // Background mask
        paintMask(g2, W, H);

        // 居中卡片：220×160（spinner + 文字，Element UI 观感）；
        // 长文案按卡宽换行、卡高随行数增长（上限 MAX_TEXT_LINES 行，超限省略号 + tooltip），
        // 旧实现文字单行 drawString 会超出加载卡/窗口边界（用户反馈缺陷）。
        FontMetrics fm = null;
        String[] lines = null;
        int cardW = CARD_W, cardH = CARD_H;
        if (!text.isEmpty()) {
            fm = g2.getFontMetrics(theme().getFontBase());
            lines = textLines(fm);
            Dimension cs = cardSize(fm, lines);
            cardW = cs.width;
            cardH = cs.height;
        }
        int cardX = (W - cardW) / 2;
        int cardY = (H - cardH) / 2;
        // Wrap mode: transparent rounded light card, not visible separately from bg — skip the card rectangle
        // Fullscreen mode: draw subtle rounded card
        if (mode == Mode.FULLSCREEN) {
            int aCard = Math.round(0xFF * overlay);
            // 全屏模式卡片底 = 主题 fillBlank（light #FFFFFF 零变化；dark 下不再白卡）
            Color fbCard = theme().getFillBlank();
            g2.setColor(new Color(fbCard.getRed(), fbCard.getGreen(), fbCard.getBlue(), aCard));
            int radius = theme().getRadiusBase();
            RoundRectangle2D card = new RoundRectangle2D.Float(cardX, cardY, cardW, cardH, radius * 2, radius * 2);
            g2.fill(card);
            Color borderBase = theme().getBorderBase();
            g2.setColor(new Color(borderBase.getRed(), borderBase.getGreen(), borderBase.getBlue(), Math.round(0xFF * overlay)));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(card);
            assertContrast(theme().getTextRegular(), fbCard, "AstLoading fullscreen card text on fillBlank");
        }

        // Spinner: 12-segment rotating arcs (Element UI ring indicator)
        int cx = W / 2;
        int cyBase = (mode == Mode.FULLSCREEN) ? cardY + 56 : H / 2 - (text.isEmpty() ? 0 : 14);
        float scale = spinnerSize / (float) DEFAULT_SPINNER_SIZE;
        int lineLen = Math.max(4, Math.round(spinnerSize * 12f / DEFAULT_SPINNER_SIZE));
        int r = Math.max(lineLen / 2 + 1, spinnerSize / 2 - lineLen / 2); // 半径按外径反推，含线长补偿
        float strokeW = Math.max(2f, 4.5f * scale); // 弧线粗细同步缩放，小尺寸不至于糊成一团
        float spinOffset = angle;

        Color primary = spinInk();
        for (int i = 0; i < 12; i++) {
            float baseT = (float) i / 12f;  // 0..1 going around
            float theta = spinOffset + baseT * 2f * (float) Math.PI;
            // Tail fades: segments ahead of rotation direction are brighter
            float fadeSeg = ((baseT + (spinOffset / (2f * (float) Math.PI))) % 1f);
            // fadeSeg 0 = brightest at leading edge, 1 = dimmest at trailing
            float alphaSeg = 0.12f + 0.88f * (1f - fadeSeg);
            int a = Math.round((0xFF * alphaSeg) * overlay);
            if (a < 2) continue;
            // segment color = PRIMARY (lighter via alpha)
            Color segC = new Color(primary.getRed(), primary.getGreen(), primary.getBlue(), Math.min(255, a));
            g2.setColor(segC);
            g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            double cos = Math.cos(theta), sin = Math.sin(theta);
            int x1 = (int) Math.round(cx + (r - lineLen/2f) * cos);
            int y1 = (int) Math.round(cyBase + (r - lineLen/2f) * sin);
            int x2 = (int) Math.round(cx + (r + lineLen/2f) * cos);
            int y2 = (int) Math.round(cyBase + (r + lineLen/2f) * sin);
            g2.drawLine(x1, y1, x2, y2);
        }

        // Text below spinner：逐行居中绘制（长文案已按卡宽换行，行数封顶见 textLines）
        if (!text.isEmpty()) {
            int aText = Math.round(0xFF * 0.85f * overlay);
            Color textRegular = theme().getTextRegular();
            Color tc = new Color(textRegular.getRed(), textRegular.getGreen(), textRegular.getBlue(), Math.min(255, Math.max(0, aText)));
            g2.setColor(tc);
            g2.setFont(theme().getFontBase());
            int lineStep = fm.getHeight() + TEXT_LINE_GAP;
            int tb = cyBase + r + SPINNER_TEXT_GAP + fm.getAscent();
            for (String ln : lines) {
                int tx = cx - fm.stringWidth(ln) / 2;
                g2.drawString(ln, tx, tb);
                tb += lineStep;
            }
        }
        g2.dispose();
    }

    // ==================== 文案换行与卡片度量（绘制与自检共用同一公式，避免两套算法漂移）====================

    /**
     * 当前文案按 {@link #TEXT_MAX_W} 宽折行、{@link #MAX_TEXT_LINES} 行封顶后的行数组。
     * 超限时末行以省略号截断（完整文案经 tooltip 保留，见 {@link #updateTextTooltip()}）。
     */
    private String[] textLines(FontMetrics fm) {
        return wrapLines(fm, text, TEXT_MAX_W, MAX_TEXT_LINES);
    }

    /**
     * 加载卡尺寸：无文案 220×160；单行短文案保持旧公式（宽度随文字微涨、封顶 240）；
     * 换行文案宽度封顶 240，高度随行数增长（基础 160 + 每增一行一个行距）。
     */
    private Dimension cardSize(FontMetrics fm, String[] lines) {
        int w = CARD_W, h = CARD_H;
        if (lines.length == 1) {
            int tw = Math.min(TEXT_MAX_W, fm.stringWidth(text) + TEXT_W_BREATHE);
            w = Math.max(CARD_W, tw + CARD_PAD_X_TOTAL);
        } else {
            w = TEXT_MAX_W + CARD_PAD_X_TOTAL;
            h = CARD_H + (lines.length - 1) * (fm.getHeight() + TEXT_LINE_GAP);
        }
        return new Dimension(w, h);
    }

    /**
     * 文案超行省略时把完整文案挂到 tooltip（信息不丢的兜底通道）；未超行或无文案时清除。
     * 在 {@link #showLoading(String)} 设置文案时调用（EDT），绘制路径不做组件状态变更。
     */
    private void updateTextTooltip() {
        if (text.isEmpty()) { setToolTipText(null); return; }
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        boolean over = wrapAll(fm, text, TEXT_MAX_W).size() > MAX_TEXT_LINES;
        setToolTipText(over ? text : null);
    }

    /**
     * 按宽度自动折行（CJK 逐字友好，同 AstAlert.wrapLines 配方），不封顶。
     * 支持换行符 {@code \n} 强制分行。
     */
    private static java.util.List<String> wrapAll(FontMetrics fm, String text, int maxW) {
        java.util.List<String> raw = new java.util.ArrayList<String>();
        if (text == null || text.isEmpty()) return raw;
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\n') { raw.add(cur.toString()); cur.setLength(0); continue; }
            if (fm.stringWidth(cur.toString() + ch) > maxW && cur.length() > 0) {
                raw.add(cur.toString());
                cur = new StringBuilder(String.valueOf(ch));
            } else {
                cur.append(ch);
            }
        }
        if (cur.length() > 0) raw.add(cur.toString());
        return raw;
    }

    /**
     * 按宽度自动折行，返回最多 {@code maxLines} 行；超出时末行合并余下内容并以省略号截断。
     *
     * @param fm       字体度量
     * @param text     待折行文本
     * @param maxW     最大行宽（px）
     * @param maxLines 最大行数
     * @return 行数组（长度 ≤ maxLines）
     */
    private static String[] wrapLines(FontMetrics fm, String text, int maxW, int maxLines) {
        java.util.List<String> raw = wrapAll(fm, text, maxW);
        if (raw.isEmpty()) return new String[]{""};
        if (raw.size() <= maxLines) return raw.toArray(new String[0]);
        String[] out = new String[maxLines];
        for (int i = 0; i < maxLines - 1; i++) out[i] = raw.get(i);
        StringBuilder sb = new StringBuilder(raw.get(maxLines - 1));
        for (int i = maxLines; i < raw.size(); i++) sb.append(raw.get(i));
        out[maxLines - 1] = truncate(fm, sb.toString(), maxW);
        return out;
    }

    /** 截断字符串：超出宽度时以省略号（…）结尾。 */
    private static String truncate(FontMetrics fm, String s, int maxW) {
        if (s == null) return "";
        if (fm.stringWidth(s) <= maxW) return s;
        String ell = "\u2026";
        int ellW = fm.stringWidth(ell);
        while (s.length() > 0 && fm.stringWidth(s) + ellW > maxW) s = s.substring(0, s.length() - 1);
        return s + ell;
    }

    /**
     * 离屏渲染遮罩（强制 overlay=1 且停掉淡入动画），用于绘制级断言。
     *
     * @param l 加载组件实例
     * @param w 宽度
     * @param h 高度
     * @return 渲染后的 BufferedImage
     */
    private static java.awt.image.BufferedImage renderOverlay(AstLoading l, int w, int h) {
        l.setSize(w, h);
        l.doLayout();
        l.anim.get("fade").stop();
        l.anim.setProgress("fade", 1f);
        java.awt.image.BufferedImage img =
            new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { l.paint(g); } finally { g.dispose(); }
        return img;
    }

    /**
     * 计算指定色相像素的外接框宽度。
     *
     * @param img  图像
     * @param hue  色相：0=蓝（PRIMARY 指示器），1=红
     * @return 外接框宽度（px），无匹配返回 0
     */
    private static int hueBoxWidth(java.awt.image.BufferedImage img, int hue) {
        int minX = Integer.MAX_VALUE, maxX = -1;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (!isHue(img.getRGB(x, y), hue)) continue;
                if (x < minX) minX = x;
                if (x > maxX) maxX = x;
            }
        }
        return maxX < 0 ? 0 : (maxX - minX + 1);
    }

    /**
     * 统计指定色相的像素总数。
     *
     * @param img  图像
     * @param hue  色相：0=蓝，1=红
     * @return 像素总数
     */
    private static int countHue(java.awt.image.BufferedImage img, int hue) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (isHue(img.getRGB(x, y), hue)) n++;
            }
        }
        return n;
    }

    /**
     * 判断像素是否属于指定色相。
     *
     * @param p   ARGB 像素值
     * @param hue 色相：0=蓝（b > r+40 && b > g+20），1=红（r > g+40 && r > b+40）
     * @return 匹配返回 true
     */
    private static boolean isHue(int p, int hue) {
        int a = (p >>> 24) & 0xFF;
        if (a < 40) return false;
        int r = (p >>> 16) & 0xFF, g = (p >>> 8) & 0xFF, b = p & 0xFF;
        return hue == 1 ? (r > g + 40 && r > b + 40) : (b > r + 40 && b > g + 20);
    }

    /**
     * 断言自检：WRAP 模式 null 目标与 null 模式 IAE、遮罩 alpha 档位（亮 70%/暗
     * 88%）、EDT 实窗两模式的显示/隐藏与目标包裹。
     */
    /** 二审修复：Toolkit 全局监听器随 removeNotify 注销；批二十一复审补两件——
     *  ① freezeListener 改 addNotify 注册（先摘后挂防重），reparent 后冻结保护不再静默失效；
     *  ② 直持 spinLoop 的 goLoop 出层停表（基类 stopAll 只管 AnimationManager 通道，
     *     loading 显示中被摘层且未调 hideLoading → 共享时钟永久空转）。 */
    @Override
    public void addNotify() {
        super.addNotify();
        Toolkit.getDefaultToolkit().removeAWTEventListener(freezeListener);
        Toolkit.getDefaultToolkit().addAWTEventListener(freezeListener,
                java.awt.AWTEvent.MOUSE_EVENT_MASK | java.awt.AWTEvent.MOUSE_MOTION_EVENT_MASK
                        | java.awt.AWTEvent.MOUSE_WHEEL_EVENT_MASK | java.awt.AWTEvent.KEY_EVENT_MASK);
    }

    @Override
    public void removeNotify() {
        Toolkit.getDefaultToolkit().removeAWTEventListener(freezeListener);
        if (spinLoop != null && spinLoop.isRunning()) spinLoop.stop();
        super.removeNotify();
    }

    protected void selfCheck() {
        // M3-16：spinner 脏区断言——WRAP 模式下脏区在组件内且显著小于全域（遮罩覆盖宿主时
        // 每帧全量重绘是热点）；文本空/非空两种中心几何都不越界
        setSize(400, 300);
        java.awt.Rectangle dr = spinnerDirtyRect();
        assert dr.x >= 0 && dr.y >= 0 && dr.x + dr.width <= 400 && dr.y + dr.height <= 300
                : "spinner 脏区须在组件内: " + dr;
        assert dr.width < 400 && dr.height < 300
                : "spinner 脏区应显著小于全域: " + dr;
        setSpinnerSize(64);
        java.awt.Rectangle drBig = spinnerDirtyRect();
        assert drBig.contains(200, 150, 1, 1) : "spinner 脏区应包含中心: " + drBig;
        assert drBig.width >= 64 : "64px spinner 脏区外延应不小于 spinner 直径: " + drBig;
        setSpinnerSize(DEFAULT_SPINNER_SIZE);
        // Constructor null checks (can run outside EDT — pure argument validation)
        boolean threw = false;
        try { new AstLoading(Mode.WRAP, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "WRAP mode null target should throw";
        threw = false;
        try { new AstLoading(null, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null mode should throw";

        // S-11 遮罩统一：非模态加载纱 light=70%（178，与 AstProgressOverlay 同档）、dark=88%（224，保持）
        assert MASK_FULLSCREEN.getAlpha() == 178
                : "FULLSCREEN 亮纱 alpha 应为 70%(178), got " + MASK_FULLSCREEN.getAlpha();
        assert MASK_ALPHA_DARK == 224 : "FULLSCREEN 深纱 alpha 应为 88%(224), got " + MASK_ALPHA_DARK;

        final boolean[] checks = {false, false, false, false, false, false};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                // WRAP mode: wrap a JLabel
                JLabel lbl = new JLabel("target content");
                lbl.setFont(theme().getFontBase());
                AstLoading wrap = new AstLoading(Mode.WRAP, lbl);
                checks[0] = (wrap.getMode() == Mode.WRAP);
                checks[1] = (wrap.getTarget() == lbl);
                checks[2] = !wrap.isLoadingVisible();

                // FULLSCREEN mode: no target, null allowed
                AstLoading fs = new AstLoading(Mode.FULLSCREEN, null);
                checks[3] = (fs.getMode() == Mode.FULLSCREEN);
                checks[4] = (fs.getTarget() == null);
                checks[5] = fs.getText().isEmpty();

                // Manually set sizes (no layout manager interference)
                wrap.setSize(640, 480);
                wrap.doLayout();
                wrap.showLoading("加载中…");
                assert wrap.spinLoop.isRunning() : "showLoading 后 spin 循环应运行（共享时钟）";
                // Bypass fade animation: force overlay=1, stop anim timer
                wrap.anim.get("fade").stop();
                wrap.anim.setProgress("fade", 1f);
                // Offscreen paint — translate graphics to simulate (0,0) origin
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(640, 480, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                gg.setClip(0, 0, 640, 480);
                try {
                    // Ensure paintChildren uses our 640x480: temporarily force size via Graphics clip + size
                    wrap.setSize(640, 480);
                    wrap.paintChildren(gg);
                } finally { gg.dispose(); }
                int topLeft = img.getRGB(10, 10);
                int tlA = (topLeft >>> 24) & 0xFF;
                assert tlA > 100 : "wrap overlay alpha should be opaqueish after showLoading, got " + tlA
                    + " (W=" + wrap.getWidth() + " H=" + wrap.getHeight() + " overlay=" + wrap.getOverlayAlpha() + ")";
                wrap.hideLoading();
                assert !wrap.spinLoop.isRunning() : "hideLoading 后 spin 循环应停止";
                wrap.anim.get("fade").stop();
                wrap.anim.setProgress("fade", 0f);

                // FULLSCREEN glass pane mode paint offscreen
                fs.setSize(640, 480);
                fs.showLoading("全屏加载");
                fs.anim.get("fade").stop();
                fs.anim.setProgress("fade", 1f);
                img = new java.awt.image.BufferedImage(640, 480, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                gg = img.createGraphics();
                gg.setClip(0, 0, 640, 480);
                try {
                    fs.setSize(640, 480);
                    fs.paintComponent(gg);
                    fs.paintChildren(gg);
                } finally { gg.dispose(); }
                int bgPx = img.getRGB(320, 240); int bgA = (bgPx >>> 24) & 0xFF;
                assert bgA > 120 : "fullscreen overlay bg mask should render opaque after showLoading, got " + bgA
                    + " (W=" + fs.getWidth() + " H=" + fs.getHeight() + " overlay=" + fs.getOverlayAlpha() + ")";
                assert "全屏加载".equals(fs.getText());
                fs.hideLoading();
                fs.anim.get("fade").stop();
                fs.anim.setProgress("fade", 0f);

                // Additional WRAP API tests on EDT
                wrap.showLoading(null);
                assert "".equals(wrap.getText()) : "null text should default to empty string";
                wrap.hideLoading();
                wrap.anim.get("fade").stop();
                assert wrap.getPreferredSize() != null;
                assert wrap.getMinimumSize() != null;

                // --- F3: setBgColor（绘制级）---
                assert wrap.getBgColor().equals(theme().getFillBlank())
                        : "WRAP default mask should be theme fillBlank, got " + wrap.getBgColor();
                java.awt.image.BufferedImage plain = renderOverlay(wrap, 320, 240);
                int plainPx = plain.getRGB(6, 6);
                assert ((plainPx >>> 16) & 0xFF) > 240 && ((plainPx >>> 8) & 0xFF) > 240 && (plainPx & 0xFF) > 240
                    : "default WRAP mask should be white at (6,6), got " + Integer.toHexString(plainPx);
                wrap.setBgColor(new Color(255, 0, 0));
                java.awt.image.BufferedImage red = renderOverlay(wrap, 320, 240);
                int redPx = red.getRGB(6, 6);
                assert ((redPx >>> 16) & 0xFF) > 240 && ((redPx >>> 8) & 0xFF) < 20 && (redPx & 0xFF) < 20
                    : "custom bg color must paint red mask at (6,6), got " + Integer.toHexString(redPx);
                wrap.setBgColor(null);
                assert wrap.getBgColor().equals(theme().getFillBlank()) : "setBgColor(null) restores mode default";
                boolean threwSize = false;
                try { wrap.setSpinnerSize(8); } catch (IllegalArgumentException iae) { threwSize = true; }
                assert threwSize : "spinner size < 16 must throw";

                // --- F3: setSpinnerSize（绘制级：外径随设置变化）---
                wrap.setBgColor(Color.WHITE);
                wrap.setSpinnerSize(DEFAULT_SPINNER_SIZE);
                java.awt.image.BufferedImage bigImg = renderOverlay(wrap, 320, 240);
                wrap.setSpinnerSize(34);
                java.awt.image.BufferedImage smallImg = renderOverlay(wrap, 320, 240);
                int wBig = hueBoxWidth(bigImg, 0);
                int wSmall = hueBoxWidth(smallImg, 0);
                int pxBig = countHue(bigImg, 0);
                int pxSmall = countHue(smallImg, 0);
                assert wBig > 10 : "default spinner should paint visible blue arcs, got " + wBig;
                // 评审批 D 后默认外径 68→48：48 vs 34 实测宽度差 ≈13，阈值随新档位收紧为 +8
                assert wBig > wSmall + 8 : "spinner 48 must be wider than 34, got " + wBig + " vs " + wSmall;
                // 半径之外：线段长度与描边粗细也必须随之缩小（否则小尺寸只是变矮、弧线仍又长又粗）
                // 48/34 面积比 ≈2.0，阈值 2.2 不可达 → 按新档位收紧为 1.5（仍要求"大尺寸显著更多墨"）
                assert pxBig > pxSmall * 1.5f
                    : "spinner 48 must paint more arc pixels than 34, got " + pxBig + " vs " + pxSmall;
                wrap.setSpinnerSize(DEFAULT_SPINNER_SIZE);
            }});
        } catch (Throwable t) { throw new RuntimeException(t); }

        // --- 用户反馈缺陷修复回归：长文案按卡宽换行、行数封顶省略、墨迹不超卡边界 ---
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                // 50+ 字长文案：换行（>1 行）、每行不超 TEXT_MAX_W、卡高随行数增长
                String longText = "这是一段用于验证加载遮罩长文案换行行为的超长提示文字，"
                        + "共五十字以上，旧实现单行绘制会超出加载卡与窗口边界，现在必须按卡宽逐字换行。";
                assert longText.length() >= 50 : "前提：长文案 50+ 字";
                AstLoading fsL = new AstLoading(Mode.FULLSCREEN, null);
                fsL.showLoading(longText);
                FontMetrics fmL = fsL.getFontMetrics(theme().getFontBase());
                String[] ls = fsL.textLines(fmL);
                java.util.List<String> rawL = wrapAll(fmL, longText, TEXT_MAX_W);
                assert ls.length == Math.min(rawL.size(), MAX_TEXT_LINES)
                        : "行数应 = 未封顶折行数与上限的较小值, got " + ls.length;
                assert ls.length > 1 : "50+ 字长文案应折成多行, got " + ls.length;
                for (String ln : ls) assert fmL.stringWidth(ln) <= TEXT_MAX_W
                        : "每行宽不得超 TEXT_MAX_W=" + TEXT_MAX_W + ", got " + fmL.stringWidth(ln);
                Dimension csL = fsL.cardSize(fmL, ls);
                assert csL.width == TEXT_MAX_W + 40 : "换行文案卡宽应封顶 240, got " + csL.width;
                assert csL.height == CARD_H + (ls.length - 1) * (fmL.getHeight() + TEXT_LINE_GAP)
                        : "卡高应随行数增长, got " + csL.height;
                // 像素级：文字墨迹 bbox ⊆ 卡片 bbox。文字墨 = textRegular 对卡底 fillBlank 的 0.85 合成；
                // 指示器为 primary 派生蓝，与灰墨色距须足够远（前提断言），避免误分类。
                java.awt.image.BufferedImage imgL = renderOverlay(fsL, 640, 480);
                int cw = csL.width, chh = csL.height, cxL = (640 - cw) / 2, cyL = (480 - chh) / 2;
                Color tr = theme().getTextRegular();
                Color fbC = theme().getFillBlank();
                Color ink = new Color(tr.getRed(), tr.getGreen(), tr.getBlue(), Math.round(255 * 0.85f));
                Color expect = org.swelement.core.ElementTheme.composite(ink, fbC);
                Color spinExpect = org.swelement.core.ElementTheme.composite(spinInk(), fbC);
                int spinDist = Math.abs(spinExpect.getRed() - expect.getRed())
                        + Math.abs(spinExpect.getGreen() - expect.getGreen())
                        + Math.abs(spinExpect.getBlue() - expect.getBlue());
                assert spinDist > 180 : "前提：指示器墨与文字墨色距应足够远, got " + spinDist;
                int minX = Integer.MAX_VALUE, maxX = -1, minY = Integer.MAX_VALUE, maxY = -1;
                for (int y = 0; y < 480; y++) {
                    for (int x = 0; x < 640; x++) {
                        int px = imgL.getRGB(x, y);
                        if (((px >>> 24) & 0xFF) < 40) continue;
                        int d = Math.abs(((px >> 16) & 0xFF) - expect.getRed())
                                + Math.abs(((px >> 8) & 0xFF) - expect.getGreen())
                                + Math.abs((px & 0xFF) - expect.getBlue());
                        if (d <= 90) {
                            if (x < minX) minX = x;
                            if (x > maxX) maxX = x;
                            if (y < minY) minY = y;
                            if (y > maxY) maxY = y;
                        }
                    }
                }
                assert maxX >= 0 : "应存在文字墨迹像素";
                assert minX >= cxL && maxX < cxL + cw && minY >= cyL && maxY < cyL + chh
                        : "文字墨迹必须完整落在加载卡内: bbox=[" + minX + "," + minY + " .. " + maxX + "," + maxY
                          + "] card=[" + cxL + "," + cyL + " " + cw + "x" + chh + "]";
                // 超限：行数封顶、末行省略号、完整文案挂 tooltip
                StringBuilder huge = new StringBuilder();
                for (int i = 0; i < 30; i++) huge.append("超长文案第").append(i).append("段内容；");
                AstLoading fsH = new AstLoading(Mode.FULLSCREEN, null);
                fsH.showLoading(huge.toString());
                FontMetrics fmH = fsH.getFontMetrics(theme().getFontBase());
                String[] lh = fsH.textLines(fmH);
                assert lh.length == MAX_TEXT_LINES : "超限文案应封顶 " + MAX_TEXT_LINES + " 行, got " + lh.length;
                assert lh[MAX_TEXT_LINES - 1].endsWith("…") : "超限末行应以省略号结尾, got " + lh[MAX_TEXT_LINES - 1];
                assert huge.toString().equals(fsH.getToolTipText()) : "超限完整文案应挂 tooltip";
                fsH.hideLoading();
                assert fsH.getToolTipText() == null : "hideLoading 后 tooltip 应清除";
                // 短文案行为零变化（回归）：单行、卡宽旧公式、无 tooltip
                AstLoading fsS = new AstLoading(Mode.FULLSCREEN, null);
                fsS.showLoading("加载中");
                FontMetrics fmS = fsS.getFontMetrics(theme().getFontBase());
                String[] ss = fsS.textLines(fmS);
                assert ss.length == 1 && "加载中".equals(ss[0]) : "短文案应保持单行";
                Dimension csS = fsS.cardSize(fmS, ss);
                assert csS.width == Math.max(CARD_W, Math.min(TEXT_MAX_W, fmS.stringWidth("加载中") + 24) + 40)
                        : "短文案卡宽应保持旧公式, got " + csS.width;
                assert fsS.getToolTipText() == null : "未超行文案不应设 tooltip";
                fsS.hideLoading();
                fsL.hideLoading();
            }});
        } catch (Throwable t) { throw new RuntimeException(t); }

        // --- F3: setDelay（需跨线程等待真实 Timer）---
        final AstLoading[] dref = new AstLoading[1];
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                dref[0] = new AstLoading(Mode.WRAP, new JLabel("t"));
                dref[0].setDelay(300);
                dref[0].showLoading("延迟显示");
            }});
            Thread.sleep(120);
            final float[] mid = new float[1];
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { mid[0] = dref[0].getOverlayAlpha(); }});
            assert mid[0] == 0f : "before delay elapses overlay must stay 0, got " + mid[0];
            AwaitUtil.edtAwait(() -> dref[0].getOverlayAlpha() > 0.05f, 3000, "delayed overlay faded in");
            final float[] after = new float[1];
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { after[0] = dref[0].getOverlayAlpha(); }});
            assert after[0] > 0.05f : "after delay elapses overlay must fade in, got " + after[0];

            // 延迟期内 hideLoading → 全程不落笔（防短请求闪烁）
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                dref[0].hideLoading();
                dref[0].anim.get("fade").stop();
                dref[0].anim.setProgress("fade", 0f);
                dref[0].setDelay(300);
                dref[0].showLoading("延迟显示2");
            }});
            Thread.sleep(120);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { dref[0].hideLoading(); }});
            Thread.sleep(500);
            final float[] cancelled = new float[1];
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { cancelled[0] = dref[0].getOverlayAlpha(); }});
            assert cancelled[0] == 0f : "cancel within delay must never fade in, got " + cancelled[0];
            boolean threwDelay = false;
            try { dref[0].setDelay(-1); } catch (IllegalArgumentException iae) { threwDelay = true; }
            assert threwDelay : "negative delay must throw";
        } catch (Throwable t) { throw new RuntimeException(t); }
        assert checks[0] : "wrap mode != WRAP";
        assert checks[1] : "wrap target mismatch";
        assert checks[2] : "wrap should not be loading visible initially";
        assert checks[3] : "fs mode != FULLSCREEN";
        assert checks[4] : "fs target should be null";
        assert checks[5] : "fs initial text should be empty";

        // 特征断言：旋转周期 ~1000ms/圈（Bug 10：旧 449ms/圈用户反馈过快，调整为 Element UI 常规节奏）
        assert SPIN_CYCLE_MS == 1000 : "spin 周期应为 1000ms, got " + SPIN_CYCLE_MS;

        // ---- 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：旋转指示器（对绘制实际使用的色断言）----
        // 指示器 12 段沿旋转方向做 alpha 尾迹淡化（0.12~1.0，运动语义，无断言意义）；
        // 断言对象为前导全不透明段的实际颜色 vs 遮罩合成面。
        String savedLoadingTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                Color maskRef = org.swelement.core.ElementTheme.composite(getBgColor(), maskHostRef());
                assertContrast(spinInk(), maskRef, tn + " loading 指示器前导段 on 遮罩", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedLoadingTheme);
        }
        assert savedLoadingTheme.equals(theme().getName()) : "AstLoading 自检应恢复原主题现场";

        // ---- dark 白底回归：WRAP 遮罩默认底 token 化后，深色主题下遮罩应为 fillBlank ----
        // （WRAP 默认遮罩曾硬编码纯白，dark 下白罩刺眼；离屏采样验证 → finally 恢复主题）
        String savedLoadDarkTheme = theme().getName();
        final Throwable[] loadDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    AstLoading dwrap = new AstLoading(Mode.WRAP, new JLabel("test"));
                    dwrap.showLoading(null);
                    java.awt.image.BufferedImage dimg = renderOverlay(dwrap, 320, 240); // 内部置 fade=1f
                    int dpx = dimg.getRGB(6, 6);
                    int dSample = Math.abs(((dpx >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((dpx >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((dpx & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " WRAP 遮罩默认底应为 fillBlank, px=" + dpx;
                    dwrap.hideLoading();
                    dwrap.anim.get("fade").stop();
                }
            } catch (Throwable t) { loadDarkErr[0] = t; }
        }}); } catch (Throwable t) { loadDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedLoadDarkTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedLoadDarkTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (loadDarkErr[0] != null) throw new RuntimeException(loadDarkErr[0]);
        assert savedLoadDarkTheme.equals(theme().getName()) : "AstLoading dark 分支后主题现场应恢复";

        // ---- dark 白底回归（C 类裁定）：FULLSCREEN 默认纱罩 dark 应偏暗（fillBase 高 α）----
        // light 亮纱保持历史值（零变化证据）；dark 离屏整幅绘制采样 (10,10)（中央卡之外，纯纱）：
        // 纱像素近乎不透明且 RGB 偏暗，旧亮纱 0xE9EBEF 必不达标。
        String savedFsTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstLoading fsx = new AstLoading(Mode.FULLSCREEN, null);
                if (!theme().isDark()) {
                    assert fsx.getBgColor().equals(MASK_FULLSCREEN)
                            : tn + " FULLSCREEN 亮纱应保持历史值（零变化）";
                    continue;
                }
                Color fb = theme().getFillBase();
                Color m = fsx.getBgColor();
                int mS = Math.abs(m.getRed() - fb.getRed()) + Math.abs(m.getGreen() - fb.getGreen())
                        + Math.abs(m.getBlue() - fb.getBlue());
                assert mS <= 6 && m.getAlpha() > 200
                        : tn + " FULLSCREEN 深纱应为 fillBase 高α, got " + m;
                fsx.showLoading("加载");
                java.awt.image.BufferedImage fimg = renderOverlay(fsx, 320, 240);
                int mp = fimg.getRGB(10, 10);
                int lumSum = ((mp >> 16) & 0xFF) + ((mp >> 8) & 0xFF) + (mp & 0xFF);
                assert ((mp >>> 24) & 0xFF) > 180 : tn + " 深纱应近乎不透明, px=" + Integer.toHexString(mp);
                assert lumSum < 0xE0 : tn + " 深纱合成像素应偏暗, px=" + Integer.toHexString(mp);
                fsx.hideLoading();
                fsx.anim.get("fade").stop();
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedFsTheme);
        }
        assert savedFsTheme.equals(theme().getName()) : "AstLoading FULLSCREEN 回归后主题现场应恢复";

        // ---- W14-T6：static service(owner,text)——全屏遮罩 + 文案（生命周期归调用方 hideLoading）----
        final Throwable[] svcErr = {null};
        final AstLoading[] svcHolder = {null};
        final JFrame[] svcFrame = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame f = new JFrame("AstLoading service SC");
                    f.setSize(400, 300);
                    f.setVisible(true);
                    svcFrame[0] = f;
                    AstLoading svc = AstLoading.service(f, "服务加载中");
                    svcHolder[0] = svc;
                    assert svc != null && svc.getMode() == Mode.FULLSCREEN : "service 应返回 FULLSCREEN 实例";
                    assert f.getRootPane().getGlassPane() == svc : "service 应装为宿主 glassPane";
                    assert svc.isLoadingVisible() : "service 应立即进入加载态";
                    assert "服务加载中".equals(svc.getText()) : "service 文案应生效";
                    assert svc.isVisible() : "FULLSCREEN glassPane 加载期应可见";
                    // 生命周期归调用方：hideLoading 收口
                    svc.hideLoading();
                    svc.anim.get("fade").stop();
                    svc.anim.setProgress("fade", 0f);
                    assert !svc.isLoadingVisible() : "调用方 hideLoading 后应退出加载态";
                } catch (Throwable t) { svcErr[0] = t; }
            }});
        } catch (Throwable t) { svcErr[0] = t; }
        boolean svcThrew = false;
        try { AstLoading.service(null, "x"); } catch (IllegalArgumentException iae) { svcThrew = true; }
        assert svcThrew : "service null owner 应 IAE";
        svcThrew = false;
        try { AstLoading.service(new JLabel("离层 owner"), "x"); } catch (IllegalArgumentException iae) { svcThrew = true; }
        assert svcThrew : "service 非窗口层级 owner 应 IAE";
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (svcFrame[0] != null) svcFrame[0].dispose();   // 失败路径也先拆窗（防自检 JVM 挂死）
            }});
        } catch (Throwable ignore) { }
        if (svcErr[0] != null) throw new RuntimeException(svcErr[0]);

        System.out.println("AstLoading self-check OK");
    }
    /**
     * 自检入口：验证构造器参数校验、两种模式的显隐流程、遮罩颜色、
     * 指示器尺寸缩放及延迟显示逻辑。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstLoading(Mode.WRAP, new JLabel("test")).selfCheck();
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
