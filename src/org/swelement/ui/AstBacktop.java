package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.AdjustmentEvent;
import java.awt.event.AdjustmentListener;
import java.awt.event.KeyEvent;

/**
 * Backtop 回顶按钮 — 绑定滚动容器，纵向滚动超过阈值时浮现，点击平滑回到顶部（AntD BackTop 对齐）。
 * 视觉与交互基座继承 {@link AstFloatButton}（40px 圆底 + hover 放大 + 点击分发 + 语义名）；
 * 本件新增滚动状态机与回顶动画。
 *
 * <pre>
 * AstBacktop top = new AstBacktop();          // 默认 CARET_UP + i18n「回到顶部」tooltip
 * top.bind(scrollPane);                       // 挂竖向滚动监听（滚过 400px 浮现）
 * layeredPane.add(top, Integer.valueOf(100)); // 角位定位由宿主承担（FloatButton 同款哲学）
 * </pre>
 *
 * <p>设计（spec: docs/superpowers/specs/2026-10-26-w1-batch-design.md §B）：</p>
 * <ul>
 *   <li><b>可见性</b>：绑定容器纵向滚动值 &gt; {@link #getVisibilityHeight()}（默认 400，Element
 *       visibility-height 同款）→ 显示；≤ 阈值（含回顶动画途中路过）→ 隐藏。</li>
 *   <li><b>回顶</b>：默认平滑——一次性 {@link Animator}（{@code animSlow} + easeOut，约 300ms）
 *       逐帧插值滚动条值，完成自释放（perf-idle 口径：一次性动画不构成空闲负担；
 *       {@link #isScrollAnimating()} 停点可查）；{@link #setSmoothScrollEnabled(false)} 直跳。</li>
 *   <li><b>绑定生命周期</b>：bind 幂等（先解旧）；unbind 幂等；未 bind 时点击 no-op。</li>
 *   <li><b>V1 边界</b>：右下角距/尺寸不配置（宿主定位）；监听器生命周期沿用 AstAnchor 显式
 *       unbind 口径（A1 dispose 批统一收口）。</li>
 * </ul>
 *
 * <p>线程口径：所有公开方法 EDT。</p>
 */
public class AstBacktop extends AstFloatButton {
    /** 默认浮现阈值（px）——Element visibility-height 同款。 */
    public static final int DEFAULT_VISIBILITY_HEIGHT = 120;

    /** 绑定的滚动容器（null = 未绑定）。 */
    private JScrollPane bound;
    /** 滚动监听（bind 时挂）。 */
    private AdjustmentListener scrollSpy;
    /** 浮现阈值（px，> 阈值显现）。 */
    private int visibilityHeight = DEFAULT_VISIBILITY_HEIGHT;
    /** 平滑回顶开关（默认 true）。 */
    private boolean smooth = true;
    /** 回顶动画（一次性，完成自释放；字段持有供停点查询）。 */
    private Animator scrollAnim;

    /**
     * 默认构造：CARET_UP 图标 + i18n「回到顶部」tooltip。
     */
    public AstBacktop() {
        this(AstIcon.Type.CARET_UP, AstMessages.get("backtop.tooltip"));
    }

    /**
     * 自定图标与 tooltip。
     *
     * @param icon    图标型（null IAE——FloatButton 构造契约）
     * @param tooltip 原生 tooltip（可 null）
     */
    public AstBacktop(AstIcon.Type icon, String tooltip) {
        super(icon, tooltip);
        setVisible(false);   // bind 前不出现（可见性由滚动状态机管理）
        super.addActionListener(new ActionListener() {
            /** 点击（含继承的键盘激活路径）：回顶。 */
            public void actionPerformed(ActionEvent e) { backToTop(); }
        });
    }

    /**
     * 设置浮现阈值。
     *
     * @param px 像素阈值（≥0；滚动值 &gt; 阈值显现）
     * @throws IllegalArgumentException px &lt; 0
     */
    public void setVisibilityHeight(int px) {
        if (px < 0) throw new IllegalArgumentException("visibilityHeight must be >= 0, got " + px);
        this.visibilityHeight = px;
        syncVisibility();
    }

    /**
     * 获取浮现阈值。
     *
     * @return 像素阈值
     */
    public int getVisibilityHeight() { return visibilityHeight; }

    /**
     * 平滑回顶开关（默认 true：animSlow + easeOut 插值；false 直跳）。
     *
     * @param b 是否平滑
     */
    public void setSmoothScrollEnabled(boolean b) { this.smooth = b; }

    /**
     * 是否平滑回顶。
     *
     * @return true 表示平滑
     */
    public boolean isSmoothScrollEnabled() { return smooth; }

    /**
     * 绑定滚动容器（挂竖向滚动条监听——滚动联动可见性；AstAnchor 同款范式）。
     *
     * @param sp 滚动容器，null 抛 IllegalArgumentException；重复 bind 幂等（先解旧）
     */
    public void bind(JScrollPane sp) {
        if (sp == null) throw new IllegalArgumentException("scrollPane must not be null");
        unbind();
        bound = sp;
        scrollSpy = new AdjustmentListener() {
            /** 滚动：按阈值联动可见性。 */
            public void adjustmentValueChanged(AdjustmentEvent e) { syncVisibility(); }
        };
        sp.getVerticalScrollBar().addAdjustmentListener(scrollSpy);
        syncVisibility();
    }

    /** 解绑（幂等）。解绑后可见性不再随滚动变化。 */
    public void unbind() {
        if (bound != null && scrollSpy != null) {
            bound.getVerticalScrollBar().removeAdjustmentListener(scrollSpy);
        }
        bound = null;
        scrollSpy = null;
    }

    /**
     * 当前绑定的滚动容器。
     *
     * @return 容器（未绑定为 null）
     */
    public JScrollPane getBoundScrollPane() { return bound; }

    /**
     * 回顶动画是否进行中（停点查询——perf-idle 断言入口）。
     *
     * @return true 表示动画进行中
     */
    public boolean isScrollAnimating() { return scrollAnim != null && scrollAnim.isRunning(); }

    /** 可见性状态机：滚动值 > 阈值 → 显示（未绑定恒隐藏）。 */
    void syncVisibility() {
        setVisible(bound != null && bound.getVerticalScrollBar().getValue() > visibilityHeight);
    }

    /**
     * 回顶（公开口，W11-T2 键盘可达性：程序化回顶入口——鼠标/键盘/程序三通道同源）：
     * 未绑定 no-op；值 ≤0 直落；平滑关直跳；平滑开一次性 Animator 插值（from 点击时捕获）。
     */
    public void backToTop() {
        if (bound == null) return;
        final JScrollBar bar = bound.getVerticalScrollBar();
        final int from = bar.getValue();
        if (from <= 0 || !smooth) {
            bar.setValue(0);
            syncVisibility();
            return;
        }
        scrollAnim = new Animator(theme().getAnimSlow(), Easing::easeOut, new Animator.Listener() {
            /** 逐帧：值向 0 插值（v: 0→1 eased）。 */
            public void update(float v) { bar.setValue(Math.round(from * (1f - v))); }
        });
        scrollAnim.go(0f, 1f, null);   // 一次性：完成自释放，无常驻负担
    }

    /**
     * 断言自检：IAE / 阈值-可见性联动（EDT 实窗真实滚动条）/ 点击平滑回顶（AwaitUtil 等值归零）/
     * 直跳模式 / unbind 幂等与断联 / 动画停点（完成后 isScrollAnimating()==false）。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        AstBacktop bt0 = new AstBacktop();
        assert bt0.getVisibilityHeight() == DEFAULT_VISIBILITY_HEIGHT : "默认阈值 400";
        assert bt0.isSmoothScrollEnabled() : "默认平滑";
        assert !bt0.isVisible() : "bind 前不显示";
        try { bt0.bind(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "bind null must throw"; threw = false;
        try { bt0.setVisibilityHeight(-1); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "negative visibilityHeight must throw";
        bt0.setVisibilityHeight(200);
        assert bt0.getVisibilityHeight() == 200 : "阈值可设";
        // W11-T2：backToTop 必须为 public（程序化回顶公开口——结构钉，反射对修饰符断言）
        try {
            assert java.lang.reflect.Modifier.isPublic(
                    AstBacktop.class.getMethod("backToTop").getModifiers())
                    : "[API FAIL AstBacktop] backToTop() 应为 public";
        } catch (NoSuchMethodException nsm) {
            throw new AssertionError("[API FAIL AstBacktop] backToTop() 方法缺失", nsm);
        }
        bt0.backToTop();   // 未 bind：no-op 不抛

        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstBacktop SC"); jf.setSize(600, 420); jf.setVisible(true);
                    try {
                        final javax.swing.JLayeredPane layers = jf.getLayeredPane();
                        javax.swing.JTextArea area = new javax.swing.JTextArea(60, 30);
                        area.setText("line\n");
                        for (int i = 1; i < 60; i++) area.append("line " + i + "\n");
                        final JScrollPane sp = new JScrollPane(area);
                        final AstBacktop bt = new AstBacktop();
                        layers.add(sp, javax.swing.JLayeredPane.DEFAULT_LAYER);
                        layers.add(bt, Integer.valueOf(100));
                        // 手工布点（宿主定位哲学；demo 同款 componentResized 模式的静态版）
                        sp.setBounds(10, 10, 560, 360);
                        bt.setBounds(500, 300, bt.getPreferredSize().width, bt.getPreferredSize().height);
                        jf.validate();
                        final JScrollBar bar = sp.getVerticalScrollBar();
                        bt.bind(sp);
                        assert !bt.isVisible() : "顶部（0）不应显示";

                        bar.setValue(800);   // 程序化滚动同样触发 adjustment
                        AwaitUtil.edtAwait(() -> bt.isVisible(), 2000, "scrolled past threshold → visible");
                        bar.setValue(0);
                        AwaitUtil.edtAwait(() -> !bt.isVisible(), 2000, "back to top → hidden");

                        // 平滑回顶：滚深 → 点击 → 值归零 + 停点
                        bar.setValue(1200);
                        AwaitUtil.edtAwait(() -> bt.isVisible(), 2000, "deep scroll → visible");
                        bt.dispatchEvent(new java.awt.event.MouseEvent(bt, java.awt.event.MouseEvent.MOUSE_CLICKED,
                                System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                                bt.getWidth() / 2, bt.getHeight() / 2, 1, false, java.awt.event.MouseEvent.BUTTON1));
                        AwaitUtil.edtAwait(() -> bar.getValue() == 0, 5000, "click → scroll back to top");
                        AwaitUtil.edtAwait(() -> !bt.isScrollAnimating(), 2000, "one-shot animator self-released");
                        assert !bt.isVisible() : "回顶后应隐藏";

                        // 直跳模式
                        bt.setSmoothScrollEnabled(false);
                        bar.setValue(1500);
                        AwaitUtil.edtAwait(() -> bt.isVisible(), 2000, "deep again → visible");
                        bt.dispatchEvent(new java.awt.event.MouseEvent(bt, java.awt.event.MouseEvent.MOUSE_CLICKED,
                                System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                                bt.getWidth() / 2, bt.getHeight() / 2, 1, false, java.awt.event.MouseEvent.BUTTON1));
                        assert bar.getValue() == 0 : "直跳模式应即刻归零";

                        // W11-T2 键盘派发钉（Ruling-4 dispatchEvent 直派形态）：SPACE/ENTER →
                        // 基类 ACTION_ACTIVATE → doClick → onActionPerformed 钩子（FloatButton 派发）
                        // → fireClicked → 构造监听 → backToTop()。直跳模式下断言即刻归零（确定性）。
                        bar.setValue(1500);
                        AwaitUtil.edtAwait(() -> bt.isVisible(), 2000, "键盘钉前置：深滚应可见");
                        bt.requestFocusInWindow();
                        AwaitUtil.edtAwait(() -> bt.isFocusOwner(), 3000, "Backtop 键盘钉前置：应获焦点");
                        bt.dispatchEvent(new KeyEvent(bt, KeyEvent.KEY_PRESSED,
                                System.currentTimeMillis(), 0, KeyEvent.VK_SPACE, ' '));
                        assert bar.getValue() == 0
                                : "[KEYBOARD FAIL AstBacktop] SPACE 应派发 backToTop, value=" + bar.getValue();
                        bar.setValue(1500);
                        AwaitUtil.edtAwait(() -> bt.isVisible(), 2000, "键盘钉前置（ENTER）：深滚应可见");
                        bt.requestFocusInWindow();   // 归零后隐藏过：可见恢复后需再取焦点
                        AwaitUtil.edtAwait(() -> bt.isFocusOwner(), 3000, "Backtop 键盘钉前置（ENTER）：应获焦点");
                        bt.dispatchEvent(new KeyEvent(bt, KeyEvent.KEY_PRESSED,
                                System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
                        assert bar.getValue() == 0
                                : "[KEYBOARD FAIL AstBacktop] ENTER 应派发 backToTop, value=" + bar.getValue();

                        // unbind 幂等 + 断联
                        bt.unbind(); bt.unbind();
                        bar.setValue(2000);
                        try { Thread.sleep(120); } catch (InterruptedException ignore) { }
                        assert !bt.isVisible() : "解绑后不再随滚动浮现";
                        assert bt.getBoundScrollPane() == null : "解绑后容器引用清空";
                    } finally { jf.dispose(); }
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        System.out.println("AstBacktop self-check OK");
    }

    /**
     * 自检入口：执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        new AstBacktop().selfCheck();
    }
}
