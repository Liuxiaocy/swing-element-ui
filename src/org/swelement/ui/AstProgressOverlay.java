package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

/**
 * 任意组件加载遮罩 — WebLaF WebProgressOverlay 风格的静态工具（mac 批 3）。
 * <p>
 * {@link #install(JComponent)} 在目标的 {@link JLayeredPane} 中叠加一层半透明遮罩 +
 * 居中 AstLoading 风格 12 段旋转指示器（旋转与淡入均由共享
 * {@link org.swelement.core.AnimationClock} 经 {@link org.swelement.core.Animator} 驱动，
 * 回调在 EDT）；{@link Handle#remove()} 淡出后摘除遮罩并
 * {@link org.swelement.core.AnimationManager#dispose()} 收口，干净无泄漏。
 * <p>
 * <b>用法：</b>
 * <pre>{@code
 * AstProgressOverlay.Handle h = AstProgressOverlay.install(myPanel);
 * // ... 异步任务完成
 * h.remove();
 * }</pre>
 * <p>
 * <b>W14-T6 扩展</b>：{@link #install(JComponent, String)} 带文案安装 +
 * {@link Handle#setText(String)} 文案热更新；{@link #run(JComponent, String, Runnable)}
 * 同步任务「安装→执行→自动卸载」单行门面（finally 保证）。
 * <p>
 * <b>行为细节：</b>
 * <ul>
 *   <li>遮罩覆盖 target 的当前边界，随 target 移动/缩放自动同步（ComponentListener）</li>
 *   <li>遮罩位于 target 所在层的最顶部（position 0），天然拦截落在其上的鼠标事件</li>
 *   <li>重复 install 同一 target 幂等：返回既有 Handle</li>
 *   <li>遮罩底色取主题 token（浅色主题白底、深色主题用深色表面），指示器用
 *       {@code theme().getPrimary()}；环/遮罩无圆角</li>
 * </ul>
 */
public final class AstProgressOverlay {

    /** target 上记录活动 Handle 的 client property 键 */
    private static final String CLIENT_KEY = "swelement.progressOverlay.handle";

    /** 指示器旋转周期（ms/圈），与 AstLoading 节奏一致 */
    private static final int SPIN_CYCLE_MS = 1000;
    /** 指示器默认外径（px） */
    private static final int SPINNER_SIZE = 48;
    /** 遮罩底色 alpha（fade=1 时） */
    private static final int MASK_ALPHA = 178;

    private AstProgressOverlay() {
        throw new UnsupportedOperationException("utility class");
    }

    /**
     * 在 target 上安装加载遮罩。
     * <p>
     * target 必须已位于带 {@link JLayeredPane} 的容器层级中（窗口内组件均满足）；
     * 未满足时抛 {@link IllegalStateException}。同一 target 重复安装幂等。
     *
     * @param target 被遮罩的目标组件，不能为 null
     * @return 遮罩句柄，调用 {@link Handle#remove()} 恢复
     * @throws IllegalArgumentException target 为 null
     * @throws IllegalStateException    target 没有 JLayeredPane 祖先（尚未加入窗口层级）
     */
    public static Handle install(JComponent target) {
        if (target == null) throw new IllegalArgumentException("target must not be null");
        Object existing = target.getClientProperty(CLIENT_KEY);
        if (existing instanceof Handle && ((Handle) existing).isInstalled()) {
            return (Handle) existing; // 幂等
        }
        JLayeredPane layered = target instanceof JLayeredPane
                ? (JLayeredPane) target
                : (JLayeredPane) SwingUtilities.getAncestorOfClass(JLayeredPane.class, target);
        if (layered == null) {
            throw new IllegalStateException(
                    "target has no JLayeredPane ancestor; add it to a window hierarchy first");
        }
        Handle handle = new Handle(target, layered);
        target.putClientProperty(CLIENT_KEY, handle);
        handle.doInstall();
        return handle;
    }

    /**
     * 在 target 上安装带文案的加载遮罩（W14-T6）：遮罩内指示器下方渲染一行文案
     * （「拼命加载中」式提示）。安装链与幂等口径与 {@link #install(JComponent)} 完全一致
     * （重复 install 返回同一句柄，此时文案被更新为本次入参）；null 文案 = 无文案（同
     * 单参行为）。文案可随时经 {@link Handle#setText(String)} 热更新。
     *
     * @param target 被遮罩的目标组件，不能为 null
     * @param text   遮罩文案（null = 无文案）
     * @return 遮罩句柄
     * @throws IllegalArgumentException target 为 null
     * @throws IllegalStateException    target 没有 JLayeredPane 祖先
     */
    public static Handle install(JComponent target, String text) {
        Handle h = install(target);
        h.setText(text);
        return h;
    }

    /**
     * 同步便捷门面（W14-T6）：安装带文案遮罩 → 执行任务体 → <b>自动卸载</b>遮罩
     * （finally 保证——任务体抛异常也卸载）。适合包住一段同步加载逻辑；
     * 异步任务请用 {@code install(target,text)} + 完成回调里 {@link Handle#remove()}。
     *
     * @param target 被遮罩的目标组件
     * @param text   遮罩文案（null = 无文案）
     * @param body   任务体，不能为 null
     * @throws IllegalArgumentException target 或 body 为 null
     * @throws IllegalStateException    target 没有 JLayeredPane 祖先
     */
    public static void run(JComponent target, String text, Runnable body) {
        if (target == null) throw new IllegalArgumentException("target must not be null");
        if (body == null) throw new IllegalArgumentException("body must not be null");
        Handle h = install(target, text);
        try {
            body.run();
        } finally {
            h.remove();
        }
    }

    // ==================== 遮罩句柄 ====================

    /**
     * 遮罩句柄：持有安装上下文，{@link #remove()} 恢复原状。
     */
    public static final class Handle {
        private final JComponent target;
        private final JLayeredPane layered;
        private final Overlay overlay;

        private Handle(JComponent target, JLayeredPane layered) {
            this.target = target;
            this.layered = layered;
            this.overlay = new Overlay();
        }

        /** 执行安装（仅由 {@link #install(JComponent)} 调用，须在 EDT）。 */
        private void doInstall() {
            overlay.syncBounds(target, layered);
            layered.setLayer(overlay, layered.getLayer(target));
            layered.add(overlay);
            layered.moveToFront(overlay); // 同层最顶，覆盖 target
            overlay.installSyncListeners(target);
            overlay.setVisible(true);
            overlay.beginShow();
            target.revalidate();
            target.repaint();
        }

        /**
         * 移除遮罩：淡出 200ms 后从层中摘除、解除同步监听、清空 client property，
         * 并 {@code dispose()} 遮罩的 AnimationManager（动画注册清空，无泄漏）。
         * 可安全多次调用；移除完成后可重新 {@link #install(JComponent)}。
         */
        public void remove() {
            if (!isInstalled()) return;
            target.putClientProperty(CLIENT_KEY, null);
            overlay.beginHide(new Runnable() {
                /**
                 * 遮罩移除收尾：淡出完成后卸载同步监听、从层级摘除、销毁动画管理器并刷新目标容器。
                 */
                public void run() {
                    overlay.uninstallSyncListeners(target);
                    layered.remove(overlay);
                    overlay.disposeAnim(); // 显式销毁语义：注册清空，getProgress 归零
                    target.revalidate();
                    target.repaint();
                }
            });
        }

        /**
         * 查询遮罩是否仍在安装状态。
         *
         * @return true 表示已安装（含淡出过程中）
         */
        public boolean isInstalled() {
            return overlay.getParent() != null;
        }

        /**
         * 热更新遮罩文案（W14-T6）：null = 清除文案（回到无文案形态）。安装与否均可调用；
         * 已安装时立即重绘（EDT 调用）。
         *
         * @param t 新文案
         */
        public void setText(String t) {
            overlay.setText(t);
        }

        /** 当前遮罩文案（null = 无文案；selfCheck 断言用）。 */
        public String getText() {
            return overlay.getText();
        }

        /** 遮罩组件（包私有，供 selfCheck 断言）。 */
        Overlay overlay() { return overlay; }
    }

    // ==================== 遮罩组件 ====================

    /**
     * 遮罩本体：半透明底 + 居中 12 段旋转指示器（AstLoading 风格）。
     * 旋转相位直接取 "spin" 循环通道的线性进度（[0,1) 回绕）。
     */
    static final class Overlay extends AstAbstractComponent {

        /** 边界同步监听（挂在 target 上，remove 时解除） */
        private ComponentListener boundsListener;
        private PropertyChangeListener ancestorListener;
        /** 遮罩文案（W14-T6；null/空 = 不渲染文案行——install(target) 单参零变化）。 */
        private String text;

        /** 初始化：注册淡入淡出与旋转（循环）动画通道。 */
        @Override
        protected void initComponent() {
            super.initComponent();
            anim.register("fade", theme().getAnimBase(), Easing::easeOut); // S-10：遮罩淡入淡出=base（原 200）
            anim.register("spin", SPIN_CYCLE_MS, Easing::linear);
        }

        /** 自检在外层 {@code AstProgressOverlay.selfCheck()} 集中执行。 */
        @Override
        protected void selfCheck() { }

        // ---- 动画管理器的包私有转发（外层类非子类，不能直接访问 protected anim）----

        boolean animHas(String name) { return anim.has(name); }

        boolean animRunning(String name) {
            org.swelement.core.Animator a = anim.get(name);
            return a != null && a.isRunning();
        }

        float animProgress(String name) { return anim.getProgress(name); }

        void animStop(String name) {
            org.swelement.core.Animator a = anim.get(name);
            if (a != null) a.stop();
        }

        void animSetProgress(String name, float v) { anim.setProgress(name, v); }

        void disposeAnim() { anim.dispose(); }

        // ---- 文案槽（W14-T6）：指示器下方一行居中文案 ----

        /** 设置文案（null = 清除；已安装时重绘）。 */
        void setText(String t) {
            this.text = (t == null || t.isEmpty()) ? null : t;
            repaint();
        }

        /** 当前文案（null = 无）。 */
        String getText() { return text; }

        /** 包私有探针（selfCheck 断言用）。 */
        String textForTest() { return text; }

        /** 开始显示：启动旋转循环并淡入。 */
        void beginShow() {
            if (!anim.get("spin").isRunning()) anim.get("spin").goLoop(SPIN_CYCLE_MS);
            anim.goTo("fade", 1f);
            repaint();
        }

        /** 开始隐藏：停旋转、淡出，完成后执行 detach 回调（EDT）。 */
        void beginHide(final Runnable onDetached) {
            anim.get("spin").stop();
            anim.get("fade").go(anim.getProgress("fade"), 0f, onDetached);
        }

        /** 同步遮罩边界 = target 当前边界换算到 layered 坐标系。 */
        void syncBounds(JComponent target, JLayeredPane layered) {
            setBounds(overlayBounds(target, layered));
        }

        /** 计算遮罩在 layered 坐标系中的边界。 */
        private static Rectangle overlayBounds(JComponent target, JLayeredPane layered) {
            if (target.getParent() == null) {
                return new Rectangle(0, 0, target.getWidth(), target.getHeight());
            }
            return SwingUtilities.convertRectangle(target.getParent(), target.getBounds(), layered);
        }

        /** 安装边界/祖先同步监听（target 变化时跟随）。 */
        void installSyncListeners(final JComponent target) {
            boundsListener = new ComponentAdapter() {
                @Override public void componentResized(ComponentEvent e) { follow(target); }
                @Override public void componentMoved(ComponentEvent e) { follow(target); }
            };
            ancestorListener = new PropertyChangeListener() {
                /**
                 * ancestor 属性变化：遮罩跟随目标容器重新定位。
                 *
                 * @param evt 属性变化事件（未使用）
                 */
                public void propertyChange(PropertyChangeEvent evt) { follow(target); }
            };
            target.addComponentListener(boundsListener);
            target.addPropertyChangeListener("ancestor", ancestorListener);
        }

        /** 解除同步监听（挂在 target 上）。 */
        void uninstallSyncListeners(JComponent target) {
            if (boundsListener != null) target.removeComponentListener(boundsListener);
            if (ancestorListener != null) {
                target.removePropertyChangeListener("ancestor", ancestorListener);
            }
            boundsListener = null;
            ancestorListener = null;
        }

        private void follow(JComponent target) {
            Container parent = getParent();
            if (parent instanceof JLayeredPane) {
                syncBounds(target, (JLayeredPane) parent);
                repaint();
            }
        }

        /** 遮罩首选尺寸跟随宿主。 */
        @Override
        public Dimension getPreferredSize() {
            return getParent() != null
                    ? getParent().getSize()
                    : new Dimension(SPINNER_SIZE + 32, SPINNER_SIZE + 32);
        }

        /**
         * 旋转指示器前导段 ink：primary 派生到对遮罩底面 ≥3.0:1（WCAG 1.4.11 非文字对比度）。
         * <p>12 段尾迹 alpha 淡化为运动语义，达标/断言对象为前导全不透明段。</p>
         *
         * @return 派生后的指示器 ink
         */
        private Color spinInk() {
            Color base = theme().isDark() ? theme().getFillBase() : Color.WHITE;
            return org.swelement.core.ElementTheme.ensureContrast(theme().getPrimary(), base, 3.0f);
        }

        {
            // 遮罩期间拦截落在其上的鼠标事件（空白监听器即接管事件流，不再下传 target）
            MouseAdapter blocker = new MouseAdapter() { };
            addMouseListener(blocker);
            addMouseMotionListener(blocker);
            addMouseWheelListener(blocker);
        }

        /**
         * 自绘遮罩：主题派生遮罩底（alpha 随 fade 通道淡入淡出）+ 12 段旋转指示器
         * （段亮度随相位回绕，spinInk 派生色）。
         */
        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float fade = anim.getProgress("fade");
            if (fade <= 0.01f) return;
            Graphics2D g2 = createGraphics(g);

            // 遮罩底色：主题 token 派生（浅色=白、深色=暗表面），alpha 随 fade
            Color base = theme().isDark() ? theme().getFillBase() : Color.WHITE;
            g2.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(),
                    Math.round(MASK_ALPHA * fade)));
            g2.fillRect(0, 0, w, h);

            // 12 段旋转指示器（AstLoading 风格，spinInk 派生色，相位回绕）
            // 有文案时指示器上移 14px 给文案带让位（AstLoading 同款几何口径）
            boolean hasText = text != null;
            int spinner = Math.min(SPINNER_SIZE, Math.min(w, h) - 8);
            if (spinner >= 16) {
                Color primary = spinInk();
                int cx = w / 2, cy = h / 2 - (hasText ? 14 : 0);
                int lineLen = Math.max(4, Math.round(spinner * 12f / AstLoading.DEFAULT_SPINNER_SIZE));
                int r = Math.max(lineLen / 2 + 1, spinner / 2 - lineLen / 2);
                float strokeW = Math.max(2f, 4.5f * spinner / (float) AstLoading.DEFAULT_SPINNER_SIZE);
                float phase = anim.getProgress("spin"); // [0,1) 线性循环
                for (int i = 0; i < 12; i++) {
                    float baseT = i / 12f;
                    float theta = (phase + baseT) * 2f * (float) Math.PI;
                    float fadeSeg = (baseT + phase) % 1f;
                    float alphaSeg = 0.12f + 0.88f * (1f - fadeSeg);
                    int a = Math.round(255 * alphaSeg * fade);
                    if (a < 2) continue;
                    g2.setColor(new Color(primary.getRed(), primary.getGreen(), primary.getBlue(),
                            Math.min(255, a)));
                    g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    double cos = Math.cos(theta), sin = Math.sin(theta);
                    int x1 = (int) Math.round(cx + (r - lineLen / 2f) * cos);
                    int y1 = (int) Math.round(cy + (r - lineLen / 2f) * sin);
                    int x2 = (int) Math.round(cx + (r + lineLen / 2f) * cos);
                    int y2 = (int) Math.round(cy + (r + lineLen / 2f) * sin);
                    g2.drawLine(x1, y1, x2, y2);
                }
            }

            // 文案行（W14-T6）：指示器下方居中一行，超宽省略号截断（遮罩内文案建议调用方精简）；
            // 对遮罩底 AA 对比度由 selfCheck 双主题断言（B3：paint 期不做逐帧对比度计算）
            if (hasText) {
                g2.setColor(theme().getTextRegular());
                g2.setFont(theme().getFontBase());
                FontMetrics fm = g2.getFontMetrics();
                String t = text;
                int maxW = w - 24;
                if (fm.stringWidth(t) > maxW) {
                    String ell = "\u2026";
                    int ellW = fm.stringWidth(ell);
                    while (t.length() > 0 && fm.stringWidth(t) + ellW > maxW) t = t.substring(0, t.length() - 1);
                    t = t + ell;
                }
                int tx = (w - fm.stringWidth(t)) / 2;
                int ty = h / 2 - (hasText ? 14 : 0) + spinner / 2 + 18 + fm.getAscent();
                if (ty < h - 2) {   // 目标过矮放不下文案带：放弃绘制避免越界（指示器仍完整）
                    g2.drawString(t, tx, ty);
                }
            }
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    /**
     * 自检（EDT，五组断言）：
     * ① null / 无层级 target 抛异常；② install 后遮罩存在于 JLayeredPane、旋转活跃、覆盖 target；
     * ③ 绘制级：遮罩底 alpha、指示器像素存在；④ remove 后摘除 + AnimationManager dispose 收口；
     * ⑤ 幂等 install 返回同一句柄、remove 后可重装。
     */
    static void selfCheck() {
        // S-11 遮罩统一：非模态加载纱 alpha = 178（70%），本组件为该档基准
        assert MASK_ALPHA == 178 : "加载纱 alpha 应为 70%(178), got " + MASK_ALPHA;
        // ---- 组①：参数校验 ----
        boolean threw = false;
        try { install(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "install(null) 应抛 IllegalArgumentException";
        JComponent orphan = new JPanel();
        threw = false;
        try { install(orphan); } catch (IllegalStateException ise) { threw = true; }
        assert threw : "无 JLayeredPane 祖先应抛 IllegalStateException";

        final javax.swing.JFrame[] frameRef = new javax.swing.JFrame[1];
        final JPanel[] targetRef = new JPanel[1];
        final Handle[] handleRef = new Handle[1];
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame frame = new JFrame("AstProgressOverlay self-check");
                JPanel target = new JPanel();
                target.add(new JLabel("content"));
                target.setPreferredSize(new Dimension(200, 120));
                frame.getContentPane().setLayout(new BorderLayout());
                frame.getContentPane().add(target, BorderLayout.CENTER);
                frame.setSize(320, 240);
                frame.setVisible(true);
                frameRef[0] = frame;
                targetRef[0] = target;

                // ---- 组②：install ----
                Handle h = install(target);
                handleRef[0] = h;
                JLayeredPane lp = frame.getLayeredPane();
                assert h.overlay().getParent() == lp
                        : "遮罩应加入窗口 JLayeredPane, got " + h.overlay().getParent();
                assert h.isInstalled() : "install 后 isInstalled 应为 true";
                assert h.overlay().isVisible() : "遮罩应可见";
                assert h.overlay().getWidth() == target.getWidth()
                        && h.overlay().getHeight() == target.getHeight()
                        : "遮罩应覆盖 target 边界, overlay=" + h.overlay().getBounds()
                        + " target=" + target.getBounds();
                assert h.overlay().animRunning("spin") : "install 后旋转循环应活跃";
                assert h.overlay().animRunning("fade")
                        || h.overlay().animProgress("fade") > 0f : "淡入应已推进";

                // 幂等：二次 install 返回同一句柄
                assert install(target) == h : "重复 install 应幂等返回同一句柄";

                // 覆盖 target：遮罩自身区域命中（拦截事件前提）
                assert h.overlay().contains(5, 5) : "遮罩应命中自身区域";
            }});
        } catch (Throwable t) { throw new RuntimeException(t); }

        // ---- 组③：绘制级断言（遮罩底 alpha + 指示器像素）----
        final int[] maskAlpha = new int[1];
        final int[] spinnerPx = new int[1];
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                Overlay ov = handleRef[0].overlay();
                ov.animStop("fade");
                ov.animSetProgress("fade", 1f); // 强制满淡入（离屏断言确定性）
                BufferedImage img = new BufferedImage(ov.getWidth(), ov.getHeight(),
                        BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = img.createGraphics();
                try { ov.paint(g); } finally { g.dispose(); }
                maskAlpha[0] = (img.getRGB(2, 2) >>> 24) & 0xFF;
                // 指示器：中心横线上应存在比遮罩底更不透明的弧段像素
                int cx = ov.getWidth() / 2, cy = ov.getHeight() / 2;
                int count = 0;
                for (int dx = -ov.getWidth() / 2 + 2; dx < ov.getWidth() / 2 - 2; dx++) {
                    int a = (img.getRGB(cx + dx, cy) >>> 24) & 0xFF;
                    if (a > maskAlpha[0] + 20) count++;
                }
                spinnerPx[0] = count;
            }});
        } catch (Throwable t) { throw new RuntimeException(t); }
        assert maskAlpha[0] > 120
                : "遮罩底 alpha 应显著（fade=1 时约 178）, got " + maskAlpha[0];
        assert spinnerPx[0] > 0 : "中心扫描线应存在指示器像素, got " + spinnerPx[0];

        // ---- 组④⑤：remove 收口 + 重装 ----
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                handleRef[0].remove(); // 淡出后摘除
            }});
            AwaitUtil.edtAwait(() -> !handleRef[0].isInstalled() && handleRef[0].overlay().getParent() == null, 3000, "overlay removed after fade-out");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                Handle h = handleRef[0];
                assert !h.isInstalled() : "remove 后 isInstalled 应为 false";
                assert h.overlay().getParent() == null : "remove 后遮罩应从层中摘除";
                assert !h.overlay().animHas("spin")
                        : "remove 后 AnimationManager 应已 dispose（注册清空）";
                assert !h.overlay().animHas("fade") : "fade 注册也应清空";
                assert h.overlay().animProgress("fade") == 0f : "dispose 后 getProgress 应归零";
                assert targetRef[0].getClientProperty(CLIENT_KEY) == null : "client property 应清空";

                // remove 后可重装，再次 remove 收口
                Handle h2 = install(targetRef[0]);
                assert h2 != h && h2.isInstalled() : "remove 后应可重新 install";
                h2.remove();
            }});
            AwaitUtil.edtAwait(() -> !handleRef[0].isInstalled() && handleRef[0].overlay().getParent() == null, 3000, "overlay re-removed after fade-out");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                frameRef[0].dispose();
            }});
        } catch (Throwable t) { throw new RuntimeException(t); }

        assert SPIN_CYCLE_MS == 1000 : "旋转周期应与 AstLoading 一致（1000ms）";

        // ---- 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：旋转指示器（对绘制实际使用的色断言）----
        // 静态自检：按 spinInk() 同一公式直接走 ThemeManager（本类自检为 static 上下文）。
        // 尾迹 alpha 淡化为运动语义不断言，断言对象为前导全不透明段 vs 遮罩底面。
        String savedOverlayTheme = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                org.swelement.core.theme.Theme t =
                        org.swelement.core.theme.ThemeManager.getCurrent();
                Color base = t.isDark() ? t.getFillBase() : Color.WHITE;
                Color ink = org.swelement.core.ElementTheme.ensureContrast(t.getPrimary(), base, 3.0f);
                org.swelement.core.ElementTheme.assertContrast(
                        ink, base, tn + " progress-overlay 指示器前导段 on 遮罩", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedOverlayTheme);
        }

        // ---- W14-T6：install(target,text) 文案槽 + Handle.setText + run 自动卸载 ----
        final javax.swing.JFrame[] txFrame = {null};
        final JPanel[] txTarget = {null};
        final Handle[] txHandle = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame f = new JFrame("AstProgressOverlay text SC");
                JPanel target = new JPanel();
                target.setPreferredSize(new Dimension(280, 200));
                f.getContentPane().setLayout(new BorderLayout());
                f.getContentPane().add(target, BorderLayout.CENTER);
                f.setSize(460, 340);
                f.setVisible(true);
                txFrame[0] = f; txTarget[0] = target;
                Handle h = install(target, "拼命加载中");
                txHandle[0] = h;
                assert h.isInstalled() : "install(target,text) 应安装";
                assert "拼命加载中".equals(h.overlay().textForTest()) : "install(target,text) 文案应落 Overlay";
                // 幂等口径与 install(target) 一致：重复 install 返回同一句柄、文案更新
                assert install(target, "重复") == h : "install(target,text) 重复应幂等返回同一句柄";
                assert "重复".equals(h.overlay().textForTest()) : "重复 install 文案应更新";
                h.setText("文案更新");
                assert "文案更新".equals(h.overlay().textForTest()) : "Handle.setText 应更新文案";
            }});
        } catch (Throwable t) {
            disposeTxFrame(txFrame);   // 失败路径也先拆窗（防自检 JVM 挂死）
            throw new RuntimeException(t);
        }
        // 绘制级：文案带存在文字墨迹（遮罩底白 178α 之上深灰文字；spinner primary 蓝蓝通道高不误计）
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                Overlay ov = txHandle[0].overlay();
                ov.animStop("fade");
                ov.animSetProgress("fade", 1f);
                BufferedImage img = new BufferedImage(ov.getWidth(), ov.getHeight(), BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = img.createGraphics();
                try { ov.paint(g); } finally { g.dispose(); }
                int cy0 = ov.getHeight() / 2;
                int darkInk = 0;
                for (int y = cy0 + 20; y < ov.getHeight(); y++) {
                    for (int x = 4; x < ov.getWidth() - 4; x++) {
                        int p = img.getRGB(x, y);
                        if (((p >>> 24) & 0xFF) > 120
                                && ((p >> 16) & 0xFF) < 160 && ((p >> 8) & 0xFF) < 160 && (p & 0xFF) < 160) darkInk++;
                    }
                }
                assert darkInk > 0 : "文案带应存在文字墨迹（install(target,text) 渲染钉）, got " + darkInk;
                txHandle[0].remove();
            }});
            AwaitUtil.edtAwait(() -> !txHandle[0].isInstalled(), 3000, "text overlay removed after fade-out");
        } catch (Throwable t) {
            disposeTxFrame(txFrame);   // 失败路径也先拆窗（防自检 JVM 挂死）
            throw new RuntimeException(t);
        }
        // run：执行体跑完自动卸载
        final boolean[] ranBody = {false};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstProgressOverlay.run(txTarget[0], "run 中",
                        new Runnable() { public void run() { ranBody[0] = true; } });
            }});
            AwaitUtil.edtAwait(() -> txTarget[0].getClientProperty(CLIENT_KEY) == null, 3000, "run 自动卸载");
            assert ranBody[0] : "run 应执行任务体";
            boolean runThrew = false;
            try { run(txTarget[0], "x", null); } catch (IllegalArgumentException iae) { runThrew = true; }
            assert runThrew : "run null body 应 IAE";
        } catch (Throwable t) {
            disposeTxFrame(txFrame);   // 失败路径也先拆窗（防自检 JVM 挂死）
            throw new RuntimeException(t);
        }
        // 文案对比度（AA）：textRegular 对遮罩底（light=白 / dark=fillBase）双主题断言。
        // 切换 + 断言在 EDT 上（线程契约 §6.2）：txFrame 开着，主线程切换会被投递、断言读到旧主题。
        final String savedTxTheme = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    for (String tn : new String[]{"element-light", "element-dark"}) {
                        org.swelement.core.theme.ThemeManager.setCurrent(tn);
                        org.swelement.core.theme.Theme tt = org.swelement.core.theme.ThemeManager.getCurrent();
                        Color base = tt.isDark() ? tt.getFillBase() : Color.WHITE;
                        org.swelement.core.ElementTheme.assertContrast(tt.getTextRegular(), base,
                                tn + " progress-overlay 文案 on 遮罩底", 4.5f);
                    }
                } finally {
                    org.swelement.core.theme.ThemeManager.setCurrent(savedTxTheme);
                }
            }});
        } catch (java.lang.reflect.InvocationTargetException | InterruptedException e) {
            disposeTxFrame(txFrame);   // 失败路径先拆窗（与上方各 catch 同款），再抛
            throw new RuntimeException(e);
        }
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (txFrame[0] != null) txFrame[0].dispose();
            }});
        } catch (Throwable ignore) { }

        System.out.println("AstProgressOverlay self-check OK");
    }

    /** 自检辅助：拆掉 T6 文案钉宿主窗（失败路径防挂死——库内「真窗显式收尾」口径）。 */
    private static void disposeTxFrame(final javax.swing.JFrame[] f) {
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (f[0] != null) f[0].dispose();
            }});
        } catch (Throwable ignore) { }
    }

    /**
     * 程序入口：运行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
