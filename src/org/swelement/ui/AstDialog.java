package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.GlassPane;
import org.swelement.core.ModalFocusTrap;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedList;
import java.util.Queue;
import java.util.function.BooleanSupplier;

/**
 * 模态对话框 — 基于 GlassPane 全屏遮罩 + 居中圆角卡片。
 * 用法：
 *   AstDialog.show(frame, "保存确认", bodyContentPanel, new AstDialog.ResultCallback() {
 *       public void onResult(int resultCode) {
 *           if (resultCode == AstDialog.RESULT_OK) save();
 *           else cancel();
 *       }
 *   });
 */
public class AstDialog {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstDialog.class);

    /** 用户点击"确定"按钮的返回码。 */
    public static final int RESULT_OK = 1;
    /** 用户点击"取消"按钮或关闭对话框的返回码。 */
    public static final int RESULT_CANCEL = 2;
    private static final String GP_KEY = AstDialog.class.getName() + ".gp";
    private static final String CARD_KEY = AstDialog.class.getName() + ".card";
    /** II1 默认点遮罩关闭（模态保守：默认 false，业务侧显式开启）。 */
    private static boolean defaultDismissOnMaskClick = false;
    /** II1 默认标题栏拖动卡片（默认 false）。 */
    private static boolean defaultDragEnabled = false;

    /**
     * 设置「点击遮罩关闭」全局默认（II1 弹层元能力；Element close-on-click-modal 对应物）。
     * 开启后点击卡片外的遮罩区等价取消（RESULT_CANCEL）。默认 false（模态防误触）。
     *
     * @param v true 开启
     */
    public static void setDefaultDismissOnMaskClick(boolean v) { defaultDismissOnMaskClick = v; }

    /** 「点击遮罩关闭」当前全局默认。 */
    public static boolean isDefaultDismissOnMaskClick() { return defaultDismissOnMaskClick; }

    /**
     * 设置「标题栏拖动卡片」全局默认（II1）。开启后可按住标题栏拖动卡片在遮罩区内移动
     * （clamp 在玻璃区内，不脱出宿主窗口）。默认 false。
     *
     * @param v true 开启
     */
    public static void setDefaultDragEnabled(boolean v) { defaultDragEnabled = v; }

    /** 「标题栏拖动卡片」当前全局默认。 */
    public static boolean isDefaultDragEnabled() { return defaultDragEnabled; }

    /**
     * 对话框结果回调接口。用户点击按钮或关闭对话框时触发。
     */
    public interface ResultCallback {
        /**
         * 当用户做出选择时被调用。
         *
         * @param resultCode 结果码，{@link #RESULT_OK} 或 {@link #RESULT_CANCEL}
         */
        void onResult(int resultCode);
    }

    /** A3：确认通道——用户点确定/按 Enter 时由组件在 EDT 上回调；耗时操作自起线程，完成后调用 done 结算。 */
    public interface ConfirmHandler {
        /** @param done 结算句柄（success/fail 只第一次生效；任意线程可调） */
        void onConfirm(Completion done);
    }

    /** A3：一次确认的结算句柄。只有第一次调用生效；卡片已关闭后到达的结算静默忽略。 */
    public interface Completion {
        /** 关闭弹窗（ResultCallback 收到 RESULT_OK）。 */
        void success();
        /** 不关闭，确定按钮恢复可点（不弹提示）。 */
        void fail();
        /** 同 fail()，并以 AstMessage.error(owner, message) 提示；message 为 null/空串时等同 fail()。 */
        void fail(String message);
    }

    /**
     * 显示模态对话框（使用默认"确定"/"取消"按钮文字）。
     *
     * @param owner 对话框所属的父窗口（JFrame/JDialog 等）
     * @param title 对话框标题
     * @param body  对话框内容区组件
     * @param cb    结果回调，用户点击按钮或关闭时触发
     * @throws IllegalArgumentException 如果 owner 或 title 为 null，或 owner 不是 RootPaneContainer
     */
    public static void show(Window owner, String title, JComponent body, final ResultCallback cb) {
        show(owner, title, AstMessages.get("messagebox.button.ok"),
                AstMessages.get("messagebox.button.cancel"), body, cb);
    }

    /**
     * 显示模态对话框（自定义按钮文字）。
     * 在 GlassPane 上显示全屏遮罩 + 居中圆角卡片，阻塞用户与其他窗口交互。
     *
     * @param owner    对话框所属的父窗口
     * @param title    对话框标题
     * @param okText   确定按钮文字
     * @param cancelText 取消按钮文字，传 null 或空字符串则不显示取消按钮
     * @param body     对话框内容区组件
     * @param cb       结果回调，用户点击按钮或关闭时触发
     * @throws IllegalArgumentException 如果 owner、title、okText 为 null，或 owner 不是 RootPaneContainer
     */
    public static void show(final Window owner, final String title, final String okText, final String cancelText,
                            final JComponent body, final ResultCallback cb) {
        show(owner, title, okText, cancelText, body, cb, null);
    }

    /**
     * A3：显示模态对话框并接管确认通道——用户点确定/按 Enter 时不直接关窗，先在 EDT 上回调
     * {@code onConfirm(done)}；onConfirm 返回时未结算则进入处理中（确定按钮 loading、用户关闭
     * 锁定、忽略重复确认），由后台调用 done.success()/fail() 结算。onConfirm 传 null 时与六参
     * 版完全一致。
     *
     * @param owner     对话框所属的父窗口
     * @param title     对话框标题
     * @param okText    确定按钮文字
     * @param cancelText 取消按钮文字，传 null 或空字符串则不显示取消按钮
     * @param body      对话框内容区组件
     * @param cb        结果回调，用户点击按钮或关闭时触发
     * @param onConfirm 确认通道回调（EDT 上调用），null = 直连关窗（六参版行为）
     * @throws IllegalArgumentException 如果 owner、title、okText 为 null，或 owner 不是 RootPaneContainer
     */
    public static void show(final Window owner, final String title, final String okText, final String cancelText,
                            final JComponent body, final ResultCallback cb, final ConfirmHandler onConfirm) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (title == null) throw new IllegalArgumentException("title must not be null");
        if (okText == null) throw new IllegalArgumentException("okText must not be null");
        if (!(owner instanceof RootPaneContainer)) throw new IllegalArgumentException("owner must be a RootPaneContainer (JFrame/JDialog/...)");
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() {
                show(owner, title, okText, cancelText, body, cb, onConfirm);
            }});
            return;
        }
        final RootPaneContainer rpc = (RootPaneContainer) owner;
        // Get or install GlassPane
        GlassPane tempGp = (GlassPane) rpc.getRootPane().getClientProperty(GP_KEY);
        if (tempGp == null || rpc.getGlassPane() != tempGp) {
            tempGp = GlassPane.install(rpc);
            rpc.getRootPane().putClientProperty(GP_KEY, tempGp);
        }
        final GlassPane gp = tempGp;
        final JComponent[] cardHolder = new JComponent[1];
        // I2 焦点陷阱：Tab/Shift-Tab 循环限定卡片子树内，初始焦点=确认按钮；卡片关闭时卸载
        final ModalFocusTrap[] trapHolder = new ModalFocusTrap[1];
        // II1 点遮罩关闭监听（默认关；挂在 gp 上、落点在卡外才触发，onClosed 成对摘除）
        final boolean maskDismiss = defaultDismissOnMaskClick;
        final java.awt.event.MouseListener[] maskListenerHolder = new java.awt.event.MouseListener[1];
        final JComponent card = makeCard(title, okText, cancelText, body, cb, onConfirm, new Runnable() { public void run() {
            // Called once card fade exits; remove from glass pane + deactivate modal glass
            if (trapHolder[0] != null) { trapHolder[0].uninstall(); trapHolder[0] = null; }
            if (maskListenerHolder[0] != null) { gp.removeMouseListener(maskListenerHolder[0]); maskListenerHolder[0] = null; }
            gp.setActive(false);
            gp.remove(cardHolder[0]);
            rpc.getRootPane().putClientProperty(CARD_KEY, null);
            gp.repaint();
        }});
        cardHolder[0] = card;
        // 二次 show 防吞卡（审核 F03）：同步清算前卡——立即回调取消结果并执行其 onClosed。
        // 不走异步淡出：前卡的 onClosed 会在新卡激活后误关 GlassPane。
        // 注意读取顺序：须在覆盖 CARD_KEY 之前取旧值。
        Component prevCard = (Component) rpc.getRootPane().getClientProperty(CARD_KEY);
        if (prevCard instanceof DialogCardPanel && prevCard != card) {
            ((DialogCardPanel) prevCard).finalizeCancel();
        }
        rpc.getRootPane().putClientProperty(CARD_KEY, card);
        gp.removeAll(); // just to be safe — only one card at a time; removes any lingering previous
        gp.setLayout(null); // absolute positioning: card centered by onShow animator
        gp.add(card);
        // Activate glass pane AFTER adding card so that the first paint sees children
        gp.setActive(true);
        // Position card centered inside glass pane
        Dimension rootSize = gp.getSize();
        if (rootSize.width <= 0 || rootSize.height <= 0) { // fallback: owner's size
            rootSize = owner.getSize();
        }
        card.setSize(card.getPreferredSize());
        int cx = Math.max(0, (rootSize.width - card.getWidth()) / 2);
        int cy = Math.max(0, (rootSize.height - card.getHeight()) / 2);
        card.setLocation(cx, cy);
        // 2026-11-30 用户实测缺陷修复（二次 show 白板）：gp 已可见时 setVisible(true) 是空操作，
        // RepaintManager 验证不发生，卡内子件（标题栏/正文/按钮栏）bounds 停在 0×0——paintComponent
        // 只画出白底圆角卡（面板全白、无任何内容）。同步校验布局：立即按首选尺寸落位子件。
        card.validate();
        // Trigger fade-in of card by starting its cardAnimator via public startFadeIn method
        DialogCardPanel dcp = (DialogCardPanel) card;
        dcp.startFadeIn();
        // I2 焦点陷阱：安装（初始焦点=确认按钮；二次 show 前卡经 finalizeCancel 同步卸载自己的陷阱）
        trapHolder[0] = ModalFocusTrap.install(card, owner, dcp.defaultFocusComponent());
        // II1 点遮罩关闭：默认关；开启时落点在卡片 bounds 外 → 取消（GlassPane.processMouseEvent
        // 的 consume 不影响监听器通知，AstDrawer maskCloser 同款）
        if (maskDismiss) {
            java.awt.event.MouseAdapter maskClick = new java.awt.event.MouseAdapter() {
                @Override public void mousePressed(java.awt.event.MouseEvent e) {
                    JComponent cur = cardHolder[0];
                    if (cur instanceof DialogCardPanel && cur.getParent() == gp
                            && !cur.getBounds().contains(e.getPoint())) {
                        ((DialogCardPanel) cur).triggerCancel();
                    }
                }
            };
            maskListenerHolder[0] = maskClick;
            gp.addMouseListener(maskClick);
        }
        // Esc=取消（AntD Modal 对齐）：GlassPane 内置 Esc 通道（setEscapeAction——Toolkit
        // 级键监听，激活期窗口级生效，setActive(false) 自动清除）；Enter 装在卡片层
        // （见 installKeyBindings），不装窗口级——会劫持正文输入框的 Enter。
        gp.setEscapeAction(new Runnable() { public void run() {
            JComponent cur = cardHolder[0];
            if (cur instanceof DialogCardPanel && cur.getParent() == gp) ((DialogCardPanel) cur).triggerCancel();
        }});
    }

    /**
     * 创建对话框卡片面板。供 AstMessageBox 等子组件复用。
     *
     * @param title     标题文字
     * @param okText    确定按钮文字
     * @param cancelText 取消按钮文字，可为 null
     * @param body      内容区组件
     * @param cb        结果回调，可为 null
     * @param onClosed  卡片关闭动画完成后的回调
     * @return 对话框卡片面板组件
     */
    public static JComponent makeCard(String title, String okText, String cancelText, JComponent body, final ResultCallback cb, final Runnable onClosed) {
        return makeCard(title, okText, cancelText, body, cb, null, onClosed);
    }

    /**
     * 创建对话框卡片面板（A3 确认通道形态）。供 AstDialog 七参 show 复用。
     *
     * @param title      标题文字
     * @param okText     确定按钮文字
     * @param cancelText 取消按钮文字，可为 null
     * @param body       内容区组件
     * @param cb         结果回调，可为 null
     * @param onConfirm  确认通道回调，null = 直连关窗（六参版行为）
     * @param onClosed   卡片关闭动画完成后的回调
     * @return 对话框卡片面板组件
     */
    public static JComponent makeCard(String title, String okText, String cancelText, JComponent body, final ResultCallback cb, final ConfirmHandler onConfirm, final Runnable onClosed) {
        return new DialogCardPanel(title, okText, cancelText, body, cb, onConfirm, onClosed);
    }

    // ==================== A3：编程式关闭与状态查询 ====================

    /** A3：关闭 owner 上当前对话框（按取消结算：ResultCallback 收到 RESULT_CANCEL，淡出）。幂等。 */
    public static void close(Window owner) { close(owner, RESULT_CANCEL); }

    /**
     * A3：以指定结果码关闭 owner 上当前对话框（淡出路径与按钮关闭一致）。
     *
     * @param owner      宿主窗口（非 null；非 RootPaneContainer 时无操作）
     * @param resultCode 只能是 {@link #RESULT_OK} 或 {@link #RESULT_CANCEL}
     * @throws IllegalArgumentException owner 为 null 或 resultCode 非法
     */
    public static void close(final Window owner, final int resultCode) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (resultCode != RESULT_OK && resultCode != RESULT_CANCEL) {
            throw new IllegalArgumentException("resultCode must be RESULT_OK or RESULT_CANCEL, got " + resultCode);
        }
        if (SwingUtilities.isEventDispatchThread()) {
            closeOnEdt(owner, resultCode);
        } else {
            SwingUtilities.invokeLater(new Runnable() { public void run() { closeOnEdt(owner, resultCode); }});
        }
    }

    private static void closeOnEdt(Window owner, int resultCode) {
        DialogCardPanel card = currentCard(owner);
        if (card == null) return;                     // 无卡片 / 非 RPC：无操作
        card.finishFromOutside(resultCode);
    }

    /**
     * A3：owner 上是否有对话框正在显示。口径为 CARD_KEY 收口：卡片从 GlassPane 摘除、
     * CARD_KEY 清空后才返回 false——关闭结算发起（用户关闭或 {@link #close(Window, int)}）
     * 后仍有一段淡出窗口（{@code animBase}=220ms 量级）可能返回 true；二次 show 清算前卡
     * 时同步换卡、无残余窗口。须在 EDT 调用（读宿主 RootPane 客户端属性，非线程安全）。
     *
     * @param owner 宿主窗口（非 null）
     * @throws IllegalArgumentException owner 为 null
     */
    public static boolean isShowing(Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        return currentCard(owner) != null;
    }

    /** 按 CARD_KEY 定位当前对话框卡片；owner 非 RootPaneContainer / 无卡片返回 null（EDT 调用）。 */
    static DialogCardPanel currentCard(Window owner) {
        if (!(owner instanceof RootPaneContainer)) return null;
        Object card = ((RootPaneContainer) owner).getRootPane().getClientProperty(CARD_KEY);
        return card instanceof DialogCardPanel ? (DialogCardPanel) card : null;
    }

    /**
     * A3：允许/禁止用户关闭当前对话框（取消按钮、×、Esc、点遮罩）。程序 close 不受影响。
     * 只作用于当前卡片；卡片关闭后失效，下次 show 默认允许。
     *
     * @param owner 宿主窗口（非 null；非 RootPaneContainer / 无卡片时无操作）
     * @param enabled true 允许用户关闭
     * @throws IllegalArgumentException owner 为 null
     */
    public static void setUserCloseEnabled(final Window owner, final boolean enabled) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            setUserCloseEnabledOnEdt(owner, enabled);
        } else {
            SwingUtilities.invokeLater(new Runnable() { public void run() { setUserCloseEnabledOnEdt(owner, enabled); }});
        }
    }

    private static void setUserCloseEnabledOnEdt(Window owner, boolean enabled) {
        DialogCardPanel card = currentCard(owner);
        if (card != null) card.setUserClosable(enabled);
    }

    /**
     * A3：开发者锁当前值（不含处理中的临时锁）。无对话框时返回 true。须在 EDT 调用。
     *
     * @param owner 宿主窗口（非 null）
     * @throws IllegalArgumentException owner 为 null
     */
    public static boolean isUserCloseEnabled(Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        DialogCardPanel card = currentCard(owner);
        return card == null || card.isUserClosable();
    }

    /**
     * W14-T5 统一 veto 契约：设置/清除当前对话框的用户关闭前拦截器。
     * <p>
     * <b>统一 veto 契约</b>（与 {@link AstDrawer#setBeforeCloseHandler} 同名 API 同语义，javadoc 写死）：
     * <ul>
     *   <li>仅<b>用户关闭路径</b>征询 handler——取消按钮、×、Esc（GlassPane 通道）、点遮罩
     *       （含 alert 形态下 Esc 退化确认路径）；确定按钮/Enter 确认是主行动非关闭路径，不征询。</li>
     *   <li>{@code handler.getAsBoolean()} 返回 false 阻止本次关闭（弹窗保持显示），true 放行；
     *       handler 抛 RuntimeException 时按阻止处理并单行留痕（A6 同口径，不打断 EDT 监听链）。</li>
     *   <li><b>程序关闭不征询不受拦</b>——{@link #close(Window)} / {@link #close(Window, int)} 直达结算。</li>
     *   <li>handler 传 null = 清除拦截（默认）；拦截器随卡片生命周期——卡片关闭即失效，
     *       下次 show 默认无拦截（须对新卡重新设置）。</li>
     * </ul>
     * 典型用途：表单未保存/后台处理中时阻止用户经 × /Esc/遮罩误关（Element before-close 对应物）。
     *
     * @param owner   宿主窗口（非 null；非 RootPaneContainer / 无卡片时无操作）
     * @param handler 拦截器（null = 清除，无拦截）
     * @throws IllegalArgumentException owner 为 null
     */
    public static void setBeforeCloseHandler(final Window owner, final BooleanSupplier handler) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            setBeforeCloseHandlerOnEdt(owner, handler);
        } else {
            SwingUtilities.invokeLater(new Runnable() { public void run() { setBeforeCloseHandlerOnEdt(owner, handler); }});
        }
    }

    private static void setBeforeCloseHandlerOnEdt(Window owner, BooleanSupplier handler) {
        DialogCardPanel card = currentCard(owner);
        if (card != null) card.setBeforeCloseHandler(handler);
    }

    // --- Inner classes -----------------------------------------------------

    /**
     * 对话框卡片面板组件。包含标题栏（含关闭按钮）、内容区、底部按钮栏。
     * 整卡通过 "fade" 动画通道统一淡入淡出，避免各部分消失不同步。
     * <p>
     * 布局：BorderLayout，标题栏（NORTH，48px）、内容区（CENTER，24px 内边距）、
     * 按钮栏（SOUTH，64px）。卡片背景为白色圆角矩形，带 1px 边框。
     */
    public static final class DialogCardPanel extends AstAbstractComponent {
        private final String title;
        final JComponent body;
        final Runnable onClosed;
        final ResultCallback resultCallback;
        private final String okText, cancelText;
        /** 按钮动作（buildLayout 装配）：键盘触发与按钮点击共用同一动作源。 */
        private Runnable okAction, cancelAction;
        /** 防重入结算闸：Esc/Enter/按钮多通道并发触发只结算一次。 */
        private boolean finished;
        /** A3 确认通道；null = 直连关窗（现状行为）。 */
        final ConfirmHandler confirmHandler;
        /** A3 开发者锁：false = 用户不可关闭（取消/×/Esc/遮罩；代码 close 不受限）。随卡生命周期，新卡默认 true。 */
        private boolean userClosable = true;
        /** A3 处理中：onConfirm 返回未结算 → true；锁用户关闭、忽略重复确认（enterProcessing/exitProcessing 驱动）。 */
        private boolean processing = false;
        /** 确认按钮引用（buildLayout 装配）：焦点陷阱初始焦点目标。 */
        private AstButton okButton;
        /** A3：取消按钮与 × 引用（锁状态刷新用；可能为 null——无取消按钮形态）。 */
        private AstButton cancelButton;
        private AstCloseButton closeXRef;
        /** W14-T5 统一 veto：用户关闭前拦截器（null = 无拦截；随卡片生命周期，见 setBeforeCloseHandler 契约）。 */
        private BooleanSupplier beforeCloseHandler;

        /**
         * 卡片初始化：注册 fade 关闭过渡通道。
         */
        @Override
        protected void initComponent() {
            super.initComponent();
            anim.register("fade", theme().getAnimBase(), Easing::easeOut);
        }

        /**
         * 卡片自检：断言标题/正文文字对卡片底（overlaySurface）对比度达标。
         */
        @Override
        protected void selfCheck() {
            assertCardContrast();
        }

        /** 自检辅助：断言当前主题下标题/正文文字与卡片底（overlaySurface token）对比度达标。 */
        void assertCardContrast() {
            assertContrast(theme().getTextPrimary(), theme().getOverlaySurface(), "AstDialog title on card bg");
            assertContrast(theme().getTextRegular(), theme().getOverlaySurface(), "AstDialog body on card bg");
        }

        /**
         * 构造对话框卡片面板。
         *
         * @param title      标题文字
         * @param okText     确定按钮文字
         * @param cancelText 取消按钮文字，可为 null
         * @param body       内容区组件，传 null 则使用空面板
         * @param cb         结果回调
         * @param onConfirm  A3 确认通道回调，null = 直连关窗（现状行为）
         * @param onClosed   卡片关闭动画完成后的回调
         */
        DialogCardPanel(final String title, final String okText, final String cancelText, JComponent body, final ResultCallback cb, final ConfirmHandler onConfirm, final Runnable onClosed) {
            this.title = title;
            this.okText = okText;
            this.cancelText = cancelText;
            this.body = body == null ? new JPanel() : body;
            this.resultCallback = cb;
            this.confirmHandler = onConfirm;
            this.onClosed = onClosed;
            buildLayout();
        }

        /** 设置卡片整体透明度（0~1）。 */
        void setCardAlpha(float v) { anim.setProgress("fade", v); }
        /** 获取当前卡片整体透明度。 */
        float getCardAlpha() { return anim.getProgress("fade"); }

        /** 启动淡入动画。 */
        void startFadeIn() {
            anim.goTo("fade", 1f);
        }

        /**
         * 启动淡出动画，动画完成后执行指定回调。
         *
         * @param after 淡出动画完成后的回调，可为 null
         */
        void startFadeOut(final Runnable after) {
            anim.get("fade").go(anim.getProgress("fade"), 0f, new Runnable() { public void run() {
                if (after != null) after.run();
            }});
        }

        /**
         * 构建卡片内部布局：标题栏、内容区、按钮栏。
         */
        private void buildLayout() {
            setLayout(new BorderLayout());
            setBorder(BorderFactory.createEmptyBorder()); // 归零内衬：非间距值，用标准空边框（spec §9.3 结构例外）
            // Title: NORTH, height 48, bold 16, separator 1px at bottom, left padding 24, right padding 24
            final AstCloseButton closeX = new AstCloseButton(20);
            this.closeXRef = closeX;
            // W14-T5 统一 veto：× 为用户关闭路径——锁闸之后征询 beforeCloseHandler（false=保持显示）
            closeX.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { if (isCancelUsable() && beforeCloseAllowed()) finish(RESULT_CANCEL); }});
            final JPanel titleBar = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = createGraphics(g);
                    // Paint the 48px top section of the card background (rounded corners handled by outer card)
                    // 卡片底走 overlaySurface token：light 下=白色（与浅色 fillBlank 等值，逐像素不变），
                    // dark 下 0x262727 提亮一级（与窗口底分层）
                    g2.setColor(theme().getOverlaySurface());
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    g2.setColor(theme().getBorderBase());
                    g2.drawLine(0, getHeight()-1, getWidth(), getHeight()-1);
                    g2.setColor(theme().getTextPrimary());
                    assertContrast(theme().getTextPrimary(), theme().getOverlaySurface(), "AstDialog title");
                    g2.setFont(theme().getFontLarge().deriveFont(Font.BOLD));
                    FontMetrics fm = g2.getFontMetrics();
                    int baseY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(title, theme().getSpaceGroup(), baseY);
                    g2.dispose();
                }
                @Override public Dimension getPreferredSize() { return new Dimension(480, 48); }
                @Override public Dimension getMinimumSize() { return new Dimension(200, 48); }
                @Override public void doLayout() {
                    super.doLayout();
                    closeX.setBounds(getWidth() - 16 - 20, (getHeight() - 20) / 2, 20, 20);
                }
            };
            titleBar.setOpaque(false);
            titleBar.setLayout(null); // closeX 绝对定位
            titleBar.add(closeX);
            // II1 标题栏拖动卡片（默认关；开启后 MOVE 光标 + 拖动改卡片 location，clamp 玻璃区内）
            if (AstDialog.isDefaultDragEnabled()) {
                titleBar.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                final Point[] dragOrigin = new Point[1];
                titleBar.addMouseListener(new MouseAdapter() {
                    /** 左键按下：记录拖动起点（相对标题栏坐标）。 */
                    @Override public void mousePressed(MouseEvent e) {
                        if (SwingUtilities.isLeftMouseButton(e)) dragOrigin[0] = e.getPoint();
                    }
                    /** 释放：结束拖动。 */
                    @Override public void mouseReleased(MouseEvent e) { dragOrigin[0] = null; }
                });
                titleBar.addMouseMotionListener(new MouseMotionAdapter() {
                    /** 拖动：卡片跟随指针位移，clamp 在玻璃（遮罩）区内不脱出宿主窗口。 */
                    @Override public void mouseDragged(MouseEvent e) {
                        if (dragOrigin[0] == null) return;
                        Container glass = getParent();
                        if (glass == null) return;
                        int nx = getX() + e.getX() - dragOrigin[0].x;
                        int ny = getY() + e.getY() - dragOrigin[0].y;
                        nx = Math.max(0, Math.min(nx, glass.getWidth() - getWidth()));
                        ny = Math.max(0, Math.min(ny, glass.getHeight() - getHeight()));
                        setLocation(nx, ny);
                    }
                });
            }
            add(titleBar, BorderLayout.NORTH);

            // Body: CENTER, padding 24 top/bottom, 24 left/right
            // 2026-11-30 审计修复（Critical）：大正文原被 720×640 卡片钳制静默裁掉底部/右侧
            //（无滚动无指示）——包 JScrollPane 兜底（AstDrawer 同款做法）；小正文无滚动条不显
            final JScrollPane bodyScroll = new JScrollPane(this.body,
                    JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
            bodyScroll.setBorder(null);
            bodyScroll.setOpaque(false);
            bodyScroll.getViewport().setOpaque(false);
            bodyScroll.getVerticalScrollBar().setUnitIncrement(16);
            final JPanel bodyWrap = new JPanel(new BorderLayout());
            int pad = theme().getSpaceGroup(); // 语义 group → lg=24，与 AstDrawer 同源
            bodyWrap.setBorder(new EmptyBorder(pad, pad, pad, pad));
            bodyWrap.setOpaque(false);
            bodyWrap.add(bodyScroll, BorderLayout.CENTER);
            add(bodyWrap, BorderLayout.CENTER);

            // Footer: SOUTH, height 64, right-aligned buttons, separator line at top, 24px right pad
            final JPanel footer = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = createGraphics(g);
                    g2.setColor(theme().getBorderBase());
                    g2.drawLine(0, 0, getWidth(), 0);
                    g2.dispose();
                }
                @Override public boolean isOptimizedDrawingEnabled() { return false; }
                @Override public Dimension getPreferredSize() { return new Dimension(480, 64); }
                @Override public Dimension getMinimumSize() { return new Dimension(200, 64); }
            };
            // 语义：按钮间 inline→md(16)、垂直 base→lg(24)（token 化微调，spec §7.4 已更正）
            footer.setLayout(new FlowLayout(FlowLayout.RIGHT, theme().getSpaceMd(), theme().getSpaceLg()));
            footer.setOpaque(false);
            AstButton okBtn = new AstButton(okText, AstButton.Type.PRIMARY, false);
            this.okButton = okBtn;
            this.okAction = new Runnable() { public void run() { confirmPressed(); }};
            okBtn.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { okAction.run(); }});
            boolean hasCancel = cancelText != null && cancelText.length() > 0;
            if (hasCancel) {
                AstButton cancelBtn = new AstButton(cancelText, AstButton.Type.DEFAULT, false);
                this.cancelButton = cancelBtn;
                // W14-T5 统一 veto：取消按钮同属用户关闭路径（与 setUserCloseEnabled 家族口径一致）
                this.cancelAction = new Runnable() { public void run() { if (isCancelUsable() && beforeCloseAllowed()) finish(RESULT_CANCEL); }};
                cancelBtn.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { cancelAction.run(); }});
                footer.add(cancelBtn);
            }
            footer.add(okBtn);
            add(footer, BorderLayout.SOUTH);
            installKeyBindings();
        }

        /**
         * 键位（AntD Modal 对齐）：
         * <ul>
         *   <li>Enter=确认——WHEN_ANCESTOR：焦点在卡片内任一组件（确认/取消按钮）时命中；
         *       刻意不装窗口级，避免劫持正文输入框的 Enter。</li>
         *   <li>Esc=取消装在 GlassPane 上（见 show）——模态期 gp.setActive 会抢焦点，
         *       gp 才是焦点属主；卡片的 WHEN_IN_FOCUSED_WINDOW 注册在该焦点结构下不生效。</li>
         * </ul>
         */
        private void installKeyBindings() {
            getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0), "ast-dialog-ok");
            getActionMap().put("ast-dialog-ok", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { triggerConfirm(); }
            });
        }

        /** 键盘触发（Enter）：等价点击确认按钮（经 okAction 汇聚——按钮/键盘同一动作源；组合层经 ConfirmHandler 承载（A3））。 */
        void triggerConfirm() { if (okAction != null) okAction.run(); }

        /** A3：确认入口（按钮/键盘共用）——无 ConfirmHandler 走现状直关；有则回调通道。 */
        void confirmPressed() {
            if (finished) return;
            if (processing) return;                    // 处理中：忽略重复确认
            if (confirmHandler != null) {
                final CompletionHandle done = createCompletion();
                try {
                    confirmHandler.onConfirm(done);
                } catch (RuntimeException ex) {
                    // A6 同口径：单行标记附消息、不打栈；无消息用静态回退文案（不打异常类名）
                    LOG.warn("ConfirmHandler threw (kept open): "
                            + (ex.getMessage() != null ? ex.getMessage() : "(无消息异常)"));
                    done.fail();                       // 经句柄 CAS：已结算则静默，未结算按 fail 落地
                    return;
                }
                if (!done.isSettled()) enterProcessing();   // 返回时未结算 → 处理中（EDT 同步语义）
                return;
            }
            finish(RESULT_OK);
        }

        /** A3：进入处理中——确定按钮 loading（禁用+文案切换）、锁用户关闭。 */
        void enterProcessing() {
            processing = true;
            if (okButton != null) {
                okButton.setLoadingText(AstMessages.get("formdialog.saving"));
                okButton.setLoading(true);
            }
            updateCloseAffordances();
        }

        /** A3：退出处理中——恢复确定按钮、解用户关闭锁。 */
        void exitProcessing() {
            processing = false;
            if (okButton != null) okButton.setLoading(false);
            updateCloseAffordances();
        }

        /** A3：创建本次确认的结算句柄——每次确认一个新句柄（一次性闸在句柄级，fail 后重试天然成立）。 */
        CompletionHandle createCompletion() {
            return new CompletionHandle();
        }

        /**
         * A3：单次确认的结算句柄。「只第一次生效」在句柄级（AtomicBoolean CAS——任意线程并发
         * 结算只有第一个进 settleCompletion，get() 带 volatile 读语义保证后台结算对 EDT 可见）；
         * 「过期忽略」在卡片级（settleOnEdt 的 finished——卡片已开始关闭即静默忽略）。
         */
        private final class CompletionHandle implements AstDialog.Completion {
            /** 一次性闸：CAS 判重，多线程并发结算只放行第一次。 */
            private final java.util.concurrent.atomic.AtomicBoolean settled =
                    new java.util.concurrent.atomic.AtomicBoolean(false);

            public void success() { settle(true, null); }
            public void fail() { settle(false, null); }
            public void fail(String message) { settle(false, message); }

            private void settle(boolean ok, String message) {
                if (!settled.compareAndSet(false, true)) return;   // 只第一次生效
                settleCompletion(ok, message);
            }

            /** 本句柄是否已结算（confirmPressed 判「onConfirm 返回时未结算→进处理中」用）。 */
            boolean isSettled() { return settled.get(); }
        }

        /** 结算（EDT 化；一次性在句柄级 CAS，过期在卡片级 finished）。 */
        void settleCompletion(final boolean ok, final String message) {
            if (SwingUtilities.isEventDispatchThread()) {
                settleOnEdt(ok, message);
            } else {
                SwingUtilities.invokeLater(new Runnable() { public void run() { settleOnEdt(ok, message); }});
            }
        }

        private void settleOnEdt(boolean ok, String message) {
            if (finished) return;                      // 卡片已开始关闭：过期结算静默忽略（卡片级）
            if (processing) exitProcessing();
            if (ok) { finish(RESULT_OK); return; }
            if (message != null && !message.isEmpty()) AstMessage.error(getWindow(), message);
        }

        /** 本卡片所属窗口（结算提示定位用）。 */
        Window getWindow() {
            Component c = this;
            while (c != null && !(c instanceof Window)) c = c.getParent();
            return (Window) c;
        }

        /**
         * 焦点陷阱初始焦点目标：确认按钮（AntD Modal defaultButton 语义；无确认钮场景返回 null
         * 由陷阱回落首个可聚焦组件）。
         *
         * @return 确认按钮，未装配时 null
         */
        Component defaultFocusComponent() { return okButton; }

        /**
         * 键盘触发（Esc）：等价点击取消按钮；无取消按钮时——确认通道下按取消结算（A3：Esc ≠
         * 意外提交），无通道时退化为确认（现状语义，MessageBox.alert 等）。锁定期（isCancelUsable=false）无操作。
         * <p>W14-T5 统一 veto 征询恰一次（评审修复轮 1）：有取消按钮形态委托 {@code cancelAction}
         * ——其内部已征询，本方法不重复征询（带副作用 handler 单次 Esc/遮罩只回调一次）；
         * 仅无取消按钮分支（确认通道按取消 / 退化确认）在本方法征询。</p>
         */
        void triggerCancel() {
            if (!isCancelUsable()) return;             // A3 锁闸（Task 2）
            if (cancelAction != null) { cancelAction.run(); return; }   // 委托分支：cancelAction 内已征询 veto（恰一次）
            if (!beforeCloseAllowed()) return;         // W14-T5 统一 veto：无取消按钮形态（Esc/遮罩）的用户关闭征询
            if (confirmHandler != null) finish(RESULT_CANCEL);   // A3：确认通道下 Esc ≠ 意外提交
            else triggerConfirm();                     // 现状语义保留（MessageBox.alert 等）
        }

        /**
         * 二次 show 的同步清算（审核 F03）：立即回调取消结果并执行 onClosed，
         * 不启动淡出动画——异步淡出的 onClosed 会在新卡激活后误关 GlassPane。
         */
        void finalizeCancel() {
            if (finished) return;
            finished = true;
            if (resultCallback != null) {
                try { resultCallback.onResult(RESULT_CANCEL); } catch (Throwable ignore) { }
            }
            if (onClosed != null) {
                try { onClosed.run(); } catch (Throwable ignore) { }
            }
        }

        /**
         * 用户点击按钮后触发：调用结果回调，然后启动淡出动画并执行清理。
         *
         * @param resultCode 结果码（RESULT_OK 或 RESULT_CANCEL）
         */
        private void finish(int resultCode) {
            if (finished) return;   // 防重入：Esc/Enter/按钮多通道并发触发只结算一次
            finished = true;
            if (resultCallback != null) {
                try { resultCallback.onResult(resultCode); } catch (Throwable ignore) { /* swallow — never leak up to dialog internals */ }
            }
            startFadeOut(new Runnable() { public void run() {
                if (onClosed != null) {
                    try { onClosed.run(); } catch (Throwable ignore) {}
                }
            }});
        }

        /** A3：程序化关闭入口（不走按钮/键盘通道；与用户路径共用 finish 的防重入与淡出收口）。 */
        void finishFromOutside(int resultCode) { finish(resultCode); }

        /** A3：设置开发者锁（EDT）。 */
        void setUserClosable(boolean v) {
            userClosable = v;
            updateCloseAffordances();
        }

        /** A3：当前用户关闭是否可用（开发者锁；处理中锁由确认通道叠加，见 isCancelUsable）。 */
        boolean isUserClosable() { return userClosable; }

        /** W14-T5 统一 veto：设置拦截器（EDT；随卡片生命周期，null = 清除）。 */
        void setBeforeCloseHandler(BooleanSupplier h) { beforeCloseHandler = h; }

        /**
         * W14-T5 统一 veto 征询点（仅用户关闭路径调用；程序 finishFromOutside 不经此）：
         * handler null = 放行；{@code getAsBoolean()} = false 阻止；抛 RuntimeException
         * 按阻止处理并单行留痕（A6 同口径：附消息不打栈，无消息用静态回退文案）。
         */
        boolean beforeCloseAllowed() {
            if (beforeCloseHandler == null) return true;
            try {
                return beforeCloseHandler.getAsBoolean();
            } catch (RuntimeException ex) {
                LOG.warn("beforeCloseHandler threw (kept open): "
                        + (ex.getMessage() != null ? ex.getMessage() : "(无消息异常)"));
                return false;
            }
        }

        /** A3：用户关闭是否可用（开发者锁 && 非处理中；两把锁独立判定点）。 */
        boolean isCancelUsable() { return userClosable && !processing; }

        /** A3：按锁状态刷新取消按钮与 × 的可用性。 */
        void updateCloseAffordances() {
            boolean usable = isCancelUsable();
            if (cancelButton != null) cancelButton.setEnabled(usable);
            if (closeXRef != null) closeXRef.setEnabled(usable);
        }

        /**
         * 返回卡片首选尺寸。宽度取内容与最小宽度的较大值（上限 720px），
         * 高度包含标题栏、按钮栏、内容区和内边距（上限 640px）。
         *
         * @return 首选尺寸
         */
        @Override public Dimension getPreferredSize() {
            Dimension bp = body.getPreferredSize();
            int w = Math.max(320, Math.max(480, bp.width + 48 + 40));
            int minBody = 100;
            int h = 48 + 64 + 24 + 24 + Math.max(minBody, bp.height);
            w = Math.min(w, 720);
            h = Math.min(h, 640);
            return new Dimension(w, h);
        }
        /**
         * 返回卡片最小尺寸。
         *
         * @return 最小尺寸（320×260）
         */
        @Override public Dimension getMinimumSize() { return new Dimension(320, 260); }

        @Override public boolean isOptimizedDrawingEnabled() { return false; }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            int a = 255; // 整卡透明度由 paint() 的 AlphaComposite 统一控制，避免页头/按钮最后消失
            // 卡片底走 overlaySurface token：light 下=白色（与浅色 fillBlank 等值，逐像素不变），
            // dark 下 0x262727 提亮一级（与窗口底分层）
            Color overlaySurface = theme().getOverlaySurface();
            Color cardBg = new Color(overlaySurface.getRed(), overlaySurface.getGreen(), overlaySurface.getBlue(), a);
            Color borderBase = theme().getBorderBase();
            Color borderC = new Color(borderBase.getRed(), borderBase.getGreen(), borderBase.getBlue(), a);
            assertContrast(theme().getTextRegular(), overlaySurface, "AstDialog body on card bg");
            int r = theme().getRadiusBase() * 2;
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth()-1.5f, getHeight()-1.5f, r, r);
            g2.setColor(cardBg);
            g2.fill(rect);
            g2.setColor(borderC);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(rect);
            g2.dispose();
        }

        /** 整卡（标题栏/正文/页脚/按钮）随 cardAlpha 统一淡入淡出，避免各部分消失不同步。 */
        @Override public void paint(Graphics g) {
            float cardAlpha = anim.getProgress("fade");
            if (cardAlpha >= 0.999f) { super.paint(g); return; }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, cardAlpha))));
            super.paint(g2);
            g2.dispose();
        }
    }

    // --- Helpers used by self-check and MessageBox sub-components ---

    /**
     * 在组件树中递归查找指定文字的子组件（支持 JLabel、AstButton、AbstractButton）。
     *
     * @param c    根容器
     * @param text 要匹配的文字
     * @return 匹配的组件，未找到返回 null
     */
    private static Component findChildByText(Container c, String text) {
        if (c == null || text == null) return null;
        Queue<Container> q = new LinkedList<Container>(); q.add(c);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof JLabel) {
                    if (text.equals(((JLabel) ch).getText())) return ch;
                } else if (ch instanceof AstButton) {
                    if (text.equals(((AstButton) ch).getText())) return ch;
                } else if (ch instanceof AbstractButton) {
                    if (text.equals(((AbstractButton) ch).getText())) return ch;
                }
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return null;
    }

    /**
     * 获取容器中第一个有子组件的面板子组件。用于自检时定位卡片。
     *
     * @param c 根容器
     * @return 第一个非空面板子组件，未找到返回 null
     */
    private static Component firstPanelChild(Container c) {
        if (c == null) return null;
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component ch = c.getComponent(i);
            if (ch instanceof Container && ((Container) ch).getComponentCount() > 0) return ch;
        }
        return null;
    }

    /**
     * 模拟点击组件（发送 MOUSE_PRESSED/RELEASED/CLICKED 事件）。
     * 用于自检时触发按钮点击。
     *
     * @param c 要点击的组件
     */
    private static void clickComponent(Component c) {
        if (c == null) return;
        if (c instanceof AbstractButton) {
            ((AbstractButton) c).doClick(50);
            try { Thread.sleep(70); } catch (Throwable ignore) {}
            return;
        }
        int x = Math.min(10, c.getWidth()/2);
        int y = Math.min(10, c.getHeight()/2);
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
        try { Thread.sleep(15); } catch (Throwable ignore) {}
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1));
        try { Thread.sleep(15); } catch (Throwable ignore) {}
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1));
        try { Thread.sleep(15); } catch (Throwable ignore) {}
    }

    /**
     * 自检辅助：向事件队列投递按键（与真实键盘同路径——KFM 键位解析可用），并等待分发完成。
     *
     * @param target  按键目标（事件源；Enter 场景传焦点所在按钮）
     * @param keyCode KeyEvent 键码
     */
    private static void pressKey(Component target, int keyCode) throws Exception {
        char keyChar = keyCode == KeyEvent.VK_ENTER ? '\n' : '\u001b';
        java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                new KeyEvent(target, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, keyCode, keyChar));
        if (SwingUtilities.isEventDispatchThread()) {
            Thread.sleep(150);   // EDT 上不能 invokeAndWait 屏障，sleep 让队列推进（post 事件在其后排队）
        } else {
            Thread.sleep(120);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
        }
    }

    /**
     * A3 自检辅助：Esc 直喂 GlassPane 键盘监听器（与 T4 降级路径同一动作链，避免平台差异）。
     * 本用例在 EDT 块内调用——invokeAndWait 在 EDT 上抛 Error 且不执行 Runnable，
     * 故 EDT 上直接执行喂入（同线程同步派发，动作链不变），非 EDT 走屏障。
     */
    private static void pressKeyEscSafe(final JFrame jf) {
        final Runnable feed = new Runnable() { public void run() {
            if (jf.getGlassPane() instanceof GlassPane) {
                ((GlassPane) jf.getGlassPane()).escKeyListenerForTest().eventDispatched(
                        new KeyEvent(jf, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0,
                                KeyEvent.VK_ESCAPE, '\u001b'));
            }
        }};
        if (SwingUtilities.isEventDispatchThread()) feed.run();
        else { try { SwingUtilities.invokeAndWait(feed); } catch (Throwable ignore) { } }
    }

    /** 自检辅助：构造简单内容区（键位相 T4/T5 用）。 */
    private static JComponent simpleBody() {
        JPanel b = new JPanel(new BorderLayout());
        JLabel info = new JLabel("内容区", JLabel.CENTER);
        info.setFont(ThemeManager.getCurrent().getFontSmall());
        info.setForeground(ThemeManager.getCurrent().getTextRegular());
        b.add(info, BorderLayout.CENTER);
        return b;
    }

    /**
     * 自检方法：验证对话框的参数校验、按钮显示、关闭交互、重新打开等功能。
     */
    static void selfCheck() {
        ThemeManager.ensureDefaultTheme();
        // Constructor argument validation: null owner → IAE, null title → IAE, owner not RPC → IAE
        boolean threw = false;
        try { AstDialog.show(null, "T", new JPanel(), null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null owner"; threw = false;
        try { AstDialog.show(new JFrame(), null, new JPanel(), null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null title"; threw = false;
        try { AstDialog.show(new Window((Frame)null) { }, "T", new JPanel(), null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "non-RPC owner"; threw = false;

        // ---- 2026-11-30 用户实测缺陷修复钉：模态鼠标阻断 + 二次 show 白板 ----
        // ① 模态穿透：修复前 GlassPane 零监听零掩码，AWT 派发器跳过它——真实 EventQueue 投递
        //    的背景按钮 MOUSE_PRESSED/RELEASED 仍触发按钮（计数>0）。修复后玻璃面板成为事件目标、
        //    consume 吃掉，背景计数恒 0。
        // ② 二次 show 白板：未关首卡再 show，新卡子件（标题/正文/按钮栏）bounds 应已布局
        //    （修复前停 0×0——paintComponent 只画白底圆角卡）。
        final Throwable[] d2Err = {null};
        try {
            final JFrame mf = new JFrame("AstDialog D2 SC");
            mf.setSize(500, 360);
            final int[] bgHits = {0};
            JButton behind = new JButton("behind");
            behind.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) { bgHits[0]++; }
            });
            mf.getContentPane().add(behind);
            mf.setVisible(true);
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { } }); } catch (Exception ignore) { }
            java.awt.EventQueue q = java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue();
            // 真实路径：源 = 宿主窗（重量容器），坐标 = 按钮中心换算到窗——LightweightDispatcher
            // 在窗的 dispatchEvent 里找最深事件目标（源=按钮的直投不经派发器，测不到穿透）
            Point bc = new Point(behind.getWidth() / 2, behind.getHeight() / 2);
            SwingUtilities.convertPointToScreen(bc, behind);
            SwingUtilities.convertPointFromScreen(bc, mf);
            q.postEvent(new java.awt.event.MouseEvent(mf, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                    bc.x, bc.y, 1, false, java.awt.event.MouseEvent.BUTTON1));
            q.postEvent(new java.awt.event.MouseEvent(mf, java.awt.event.MouseEvent.MOUSE_RELEASED,
                    System.currentTimeMillis() + 20, java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                    bc.x, bc.y, 1, false, java.awt.event.MouseEvent.BUTTON1));
            q.postEvent(new java.awt.event.MouseEvent(mf, java.awt.event.MouseEvent.MOUSE_CLICKED,
                    System.currentTimeMillis() + 30, java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                    bc.x, bc.y, 1, false, java.awt.event.MouseEvent.BUTTON1));
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { } }); } catch (Exception ignore) { }
            assert bgHits[0] == 1 : "D2① 前置：无弹框时背景按钮应可点, hits=" + bgHits[0];
            // 弹框（模态）打开
            final AstDialog[] dlg = new AstDialog[1];
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    AstDialog.show(mf, "D2 标题", new javax.swing.JLabel("正文内容"), null);
                }});
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { } }); } catch (Exception ignore) { }
                // 模态期真实路径再点背景按钮——应被玻璃面板吃掉
                q.postEvent(new java.awt.event.MouseEvent(mf, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                        bc.x, bc.y, 1, false, java.awt.event.MouseEvent.BUTTON1));
                q.postEvent(new java.awt.event.MouseEvent(mf, java.awt.event.MouseEvent.MOUSE_RELEASED,
                        System.currentTimeMillis() + 20, java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                        bc.x, bc.y, 1, false, java.awt.event.MouseEvent.BUTTON1));
                q.postEvent(new java.awt.event.MouseEvent(mf, java.awt.event.MouseEvent.MOUSE_CLICKED,
                        System.currentTimeMillis() + 30, java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                        bc.x, bc.y, 1, false, java.awt.event.MouseEvent.BUTTON1));
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { } }); } catch (Exception ignore) { }
                assert bgHits[0] == 1 : "D2① 模态期背景按钮不得触发（穿透根因）, hits=" + bgHits[0];
                // ② 未关闭首卡再 show：新卡子件应已布局
                final AstDialog[] dlg2 = new AstDialog[1];
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    AstDialog.show(mf, "D2 二次", new javax.swing.JLabel("第二张正文"), null);
                }});
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { } }); } catch (Exception ignore) { }
                Component card2 = (Component) mf.getRootPane().getClientProperty(
                        mf.getRootPane().getClientProperty("swelement.dialog.card") == null ? "nokey" : "swelement.dialog.card");
                // 经 CARD_KEY 通用名取不到时退回遍历 glass pane
                if (card2 == null) {
                    Component gp = mf.getRootPane().getGlassPane();
                    if (gp instanceof Container && ((Container) gp).getComponentCount() > 0) {
                        card2 = ((Container) gp).getComponent(0);
                    }
                }
                assert card2 != null : "D2② 前置：应找到弹框卡";
                int laid = 0;
                for (Component c : ((Container) card2).getComponents()) {
                    if (c.getBounds().width > 0 && c.getBounds().height > 0) laid++;
                }
                assert ((Container) card2).getComponentCount() > 0 && laid == ((Container) card2).getComponentCount()
                        : "D2② 二次 show 卡内子件应全部布局（修复前 0×0 白板）: laid=" + laid
                          + "/" + ((Container) card2).getComponentCount();
                AstDialog.close(mf);
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { } }); } catch (Exception ignore) { }
            } finally {
                final JFrame f2 = mf;
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { f2.dispose(); } }); }
                catch (Exception ignore) { }
            }
        } catch (Throwable t) { d2Err[0] = t; }
        if (d2Err[0] != null) throw new RuntimeException(d2Err[0]);

        // A3 守卫：close/isShowing/setUserCloseEnabled 的 null owner → IAE；非法 resultCode → IAE；
        // 非 RPC owner：close 无操作、isShowing 返回 false
        threw = false;
        try { AstDialog.close(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 close(null) IAE"; threw = false;
        try { AstDialog.close(new JFrame(), 0); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 close(owner, 0) IAE"; threw = false;
        try { AstDialog.isShowing(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 isShowing(null) IAE"; threw = false;
        try { AstDialog.setUserCloseEnabled(null, false); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 setUserCloseEnabled(null) IAE"; threw = false;
        Window nonRpc3 = new Window((Frame) null) { };
        AstDialog.close(nonRpc3);                       // 无操作不抛
        assert !AstDialog.isShowing(nonRpc3) : "非 RPC owner isShowing=false";

        final Throwable[] err = {null};
        final int[] res = {0};
        final JFrame[] jfHolder = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("Dialog self-check"); jf.setSize(800, 600); jf.setVisible(true);
            jfHolder[0] = jf;
            JPanel body = new JPanel(new BorderLayout());
            JLabel info = new JLabel("<html>内容区<br>多行文字信息<br>第三行</html>", JLabel.CENTER);
            info.setFont(ThemeManager.getCurrent().getFontSmall()); info.setForeground(ThemeManager.getCurrent().getTextRegular());
            body.add(info, BorderLayout.CENTER);
            AstDialog.show(jf, "对话框标题", "保存", "取消", body, new AstDialog.ResultCallback() {
                public void onResult(int resultCode) { res[0] = resultCode; }
            });
            AwaitUtil.edtAwait(() -> jf.getGlassPane() != null && jf.getGlassPane().isVisible(), 3000, "dialog glass pane visible");
            Component gp = jf.getGlassPane();
            assert gp != null && gp.isVisible() : "glass pane visible";
            Container c = (Container) gp;
            Component card = firstPanelChild(c);
            assert card != null : "card child found";
            Component ok = findChildByText((Container) card, "保存");
            Component cancel = findChildByText((Container) card, "取消");
            assert ok != null : "保存 button present"; assert cancel != null : "取消 button present";
            Component closeX = null;
            Queue<Container> bfs = new LinkedList<Container>(); bfs.add((Container) card);
            while (!bfs.isEmpty() && closeX == null) {
                Container cur = bfs.poll();
                for (int i = 0; i < cur.getComponentCount(); i++) {
                    Component ch = cur.getComponent(i);
                    if (ch instanceof AstCloseButton) { closeX = ch; break; }
                    if (ch instanceof Container) bfs.add((Container) ch);
                }
            }
            assert closeX != null : "close × present in dialog title bar";
            clickComponent(cancel);
            AwaitUtil.edtAwait(() -> res[0] != 0, 3000, "cancel result received");
            assert res[0] == RESULT_CANCEL : "canceled → result should be RESULT_CANCEL="+RESULT_CANCEL+" actual="+res[0];

            // Second call: default overload — default OK/Cancel buttons with "确定"/"取消" label
            AstDialog.show(jf, "T2", body, new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
            AwaitUtil.edtAwait(() -> jf.getGlassPane() != null && jf.getGlassPane().isVisible(), 3000, "dialog glass pane visible");
            gp = jf.getGlassPane(); c = (Container) gp;
            card = firstPanelChild(c);
            Component ok2 = findChildByText((Container) card, AstMessages.get("messagebox.button.ok"));
            assert ok2 != null : "确定 button present";
            Component closeX2 = null;
            Queue<Container> bfs2 = new LinkedList<Container>(); bfs2.add((Container) card);
            while (!bfs2.isEmpty() && closeX2 == null) {
                Container cur = bfs2.poll();
                for (int i = 0; i < cur.getComponentCount(); i++) {
                    Component ch = cur.getComponent(i);
                    if (ch instanceof AstCloseButton) { closeX2 = ch; break; }
                    if (ch instanceof Container) bfs2.add((Container) ch);
                }
            }
            assert closeX2 != null : "close × present (second dialog)";
            res[0] = 0;   // T2 前重置：T1 残留 RESULT_CANCEL 与目标同值
            clickComponent(closeX2);
            AwaitUtil.edtAwait(() -> res[0] != 0, 3000, "x-close result received");
            assert res[0] == RESULT_CANCEL : "× click should cancel, actual=" + res[0];
            // 第三次：重新打开验证 ok 按钮仍正常
            AstDialog.show(jf, "T3", body, new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
            AwaitUtil.edtAwait(() -> jf.getGlassPane() != null && jf.getGlassPane().isVisible(), 3000, "dialog glass pane visible");
            card = firstPanelChild((Container) jf.getGlassPane());
            Component ok3 = findChildByText((Container) card, AstMessages.get("messagebox.button.ok"));
            clickComponent(ok3);
            AwaitUtil.edtAwait(() -> res[0] != 0, 3000, "ok result received");
            assert res[0] == RESULT_OK : "OK still works after × cancel, actual=" + res[0];

            // ---- A3：编程式关闭与状态查询 ----
            AstDialog.show(jf, "A3-close", simpleBody(), new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
            AwaitUtil.edtAwait(() -> AstDialog.isShowing(jf), 3000, "A3 dialog visible via isShowing");
            assert AstDialog.isShowing(jf) : "isShowing 应为 true";
            res[0] = 0;
            AstDialog.close(jf);
            AwaitUtil.edtAwait(() -> !AstDialog.isShowing(jf), 3000, "A3 closed via close(owner)");
            assert res[0] == RESULT_CANCEL : "close(owner) 默认按取消结算, got " + res[0];

            AstDialog.show(jf, "A3-close-ok", simpleBody(), new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
            AwaitUtil.edtAwait(() -> AstDialog.isShowing(jf), 3000, "A3 dialog 2 visible");
            AstDialog.close(jf, RESULT_OK);
            AwaitUtil.edtAwait(() -> res[0] == RESULT_OK, 3000, "close(owner, RESULT_OK) settles OK");
            // 卡片关闭后 isShowing 恒 false；重复 close 幂等
            AstDialog.close(jf); AstDialog.close(jf);
            assert res[0] == RESULT_OK : "重复 close 不应二次结算（幂等）, got " + res[0];
            // 等淡出收口（onClosed 摘卡置 CARD_KEY=null）再断言——结算回调是同步的，
            // 而 isShowing 按卡注册计，淡出期间（~220ms）短暂仍为 true（brief Step 3 语义说明）
            AwaitUtil.edtAwait(() -> !AstDialog.isShowing(jf), 3000, "A3-2 fade-out finished and card removed");
            assert !AstDialog.isShowing(jf) : "关闭后 isShowing 应为 false";

            // ---- A3：用户关闭锁 —— 取消/×/Esc/遮罩四路全锁，代码 close 可关 ----
            // 遮罩关闭默认须在 show 之前置位：show 当下捕获 maskDismiss 才安装遮罩监听器，
            // 事后切换静态默认不补装（下方点遮罩断言会空转）；捕获后即复位，监听器随卡生命周期
            AstDialog.setDefaultDismissOnMaskClick(true);
            try {
                AstDialog.show(jf, "A3-lock", "保存", "取消", simpleBody(),
                        new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
            } finally { AstDialog.setDefaultDismissOnMaskClick(false); }
            AwaitUtil.edtAwait(() -> AstDialog.isShowing(jf), 3000, "A3 lock dialog visible");
            AstDialog.setUserCloseEnabled(jf, false);
            assert !AstDialog.isUserCloseEnabled(jf) : "开发者锁已置位";
            res[0] = 0;
            DialogCardPanel lockCard = currentCard(jf);
            Container lockRoot = lockCard;
            Component cancelBtn2 = findChildByText(lockRoot, "取消");
            Component closeX3 = null;
            Queue<Container> bfs3 = new LinkedList<Container>(); bfs3.add(lockRoot);
            while (!bfs3.isEmpty() && closeX3 == null) {
                Container cur = bfs3.poll();
                for (int i = 0; i < cur.getComponentCount(); i++) {
                    Component ch = cur.getComponent(i);
                    if (ch instanceof AstCloseButton) { closeX3 = ch; break; }
                    if (ch instanceof Container) bfs3.add((Container) ch);
                }
            }
            assert closeX3 != null && !closeX3.isEnabled() : "锁定期 × 应禁用";
            assert cancelBtn2 != null && !cancelBtn2.isEnabled() : "锁定期取消按钮应禁用";
            clickComponent(cancelBtn2);                              // 锁住：点了也不关
            clickComponent(closeX3);
            try { Thread.sleep(200); } catch (InterruptedException ignore) {}   // 存量范式允许（等待关闭传播）
            assert res[0] == 0 : "锁定期取消/× 不应结算, got " + res[0];
            assert AstDialog.isShowing(jf) : "锁定期弹窗仍在";
            GlassPane gpLock = (GlassPane) jf.getGlassPane();       // 遮罩监听器已随 show 安装（见上）
            gpLock.dispatchEvent(new java.awt.event.MouseEvent(gpLock,
                    java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    0, 1, 1, 1, false, java.awt.event.MouseEvent.BUTTON1));   // (1,1) 卡外 → maskClick → triggerCancel → 锁闸
            try { Thread.sleep(200); } catch (InterruptedException ignore) {}
            assert res[0] == 0 : "锁定期点遮罩不应结算";
            pressKeyEscSafe(jf);                                     // Esc 亦锁
            try { Thread.sleep(200); } catch (InterruptedException ignore) {}
            assert res[0] == 0 && AstDialog.isShowing(jf) : "锁定期 Esc 不应关窗";
            AstDialog.setUserCloseEnabled(jf, true);                 // 解锁后恢复
            assert AstDialog.isUserCloseEnabled(jf);
            assert cancelBtn2.isEnabled() && closeX3.isEnabled() : "解锁后按钮恢复";
            AstDialog.close(jf);                                     // 代码关闭不受锁
            AwaitUtil.edtAwait(() -> res[0] == RESULT_CANCEL, 3000, "代码 close 越锁关闭");
            // 等淡出收口再离开 EDT 块（与上文 A3-2 同因）：旧卡 pending 的 onClosed 会在
            // 淡出完成后清 CARD_KEY/setActive(false)，若下个用例（T4）已 show 会误拆其现场
            AwaitUtil.edtAwait(() -> !AstDialog.isShowing(jf), 3000, "A3-lock fade-out finished and card removed");

            // ---- A3：确认通道 —— 同步结算不进处理中 ----
            res[0] = 0;
            final boolean[] syncHandled = {false};
            AstDialog.show(jf, "A3-sync", "确定", "取消", simpleBody(),
                    new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                    new AstDialog.ConfirmHandler() {
                        public void onConfirm(final AstDialog.Completion done) {
                            syncHandled[0] = true;
                            done.success();          // 同步结算
                        }
                    });
            AwaitUtil.edtAwait(() -> currentCard(jf) != null, 3000, "A3 sync card mounted");
            // 触发确认：onConfirm 只在用户确认（按钮/Enter）时回调，须点确定（brief 漏此步）
            clickComponent(findChildByText(currentCard(jf), "确定"));
            AwaitUtil.edtAwait(() -> res[0] == RESULT_OK, 3000, "A3 sync success settles OK");
            assert syncHandled[0] : "ConfirmHandler 被调用";

            // 同步 fail：不关、不进处理中（brief 漏 res 重置——上例残留 RESULT_OK 会令断言假失败）
            res[0] = 0;
            AstDialog.show(jf, "A3-syncfail", "确定", "取消", simpleBody(),
                    new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                    new AstDialog.ConfirmHandler() {
                        public void onConfirm(AstDialog.Completion done) { done.fail(); }
                    });
            AwaitUtil.edtAwait(() -> currentCard(jf) != null, 3000, "A3 syncfail card mounted");
            Component okBtn4 = findChildByText(currentCard(jf), "确定");
            clickComponent(okBtn4);
            try { Thread.sleep(250); } catch (InterruptedException ignore) {}
            assert res[0] == 0 : "同步 fail 不结算回调";
            assert currentCard(jf) != null : "同步 fail 保窗";
            assert okBtn4.isEnabled() : "未进处理中：按钮仍可用";
            AstDialog.close(jf);
            AwaitUtil.edtAwait(() -> res[0] == RESULT_CANCEL, 3000, "syncfail case cleanup");

            // ---- A3：确认通道 —— onConfirm 抛异常 → 按 fail 处理（保窗、不结算、不进处理中）----
            res[0] = 0;
            AstDialog.show(jf, "A3-throw", "确定", "取消", simpleBody(),
                    new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                    new AstDialog.ConfirmHandler() {
                        public void onConfirm(AstDialog.Completion done) { throw new RuntimeException("确认处理炸了"); }
                    });
            AwaitUtil.edtAwait(() -> currentCard(jf) != null, 3000, "A3 throw card mounted");
            clickComponent(findChildByText(currentCard(jf), "确定"));
            try { Thread.sleep(250); } catch (InterruptedException ignore) {}
            assert res[0] == 0 : "onConfirm 异常不应结算回调";
            assert currentCard(jf) != null : "onConfirm 异常保窗";
            assert currentCard(jf).isCancelUsable() : "onConfirm 异常后未进处理中（用户关闭可用）";
            AstDialog.close(jf);
            AwaitUtil.edtAwait(() -> res[0] == RESULT_CANCEL, 3000, "A3 throw case cleanup");
            // 等淡出收口再离开 EDT 块（A3-lock 同因）：旧卡 pending 的 onClosed 不得误拆下个用例现场
            AwaitUtil.edtAwait(() -> !AstDialog.isShowing(jf), 3000, "A3 confirm-block fade-out finished and card removed");
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- 键位相（AntD Modal 对齐）：Esc=取消 / Enter=确认 ----
        // 必须在 EDT 外投递按键：EDT 被 invokeAndWait 占用时队列事件无法分发
        // （2026-09-28 实证；与 AnimatedPopup selfCheck 同构）
        final JFrame jf = jfHolder[0];
        // 第四次：Esc=取消（GlassPane 内置 Esc 通道，窗口级命中）
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "T4", simpleBody(), new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> jf.getGlassPane() != null && jf.getGlassPane().isVisible(), 3000, "dialog glass pane visible");
        try { pressKey(jf, KeyEvent.VK_ESCAPE); } catch (Exception e) { throw new RuntimeException(e); }
        try { Thread.sleep(300); } catch (InterruptedException ignore) {}
        if (res[0] != RESULT_CANCEL) {
            // 自适应回退：无焦点窗口的合成 KeyEvent 在 macOS 不经 Toolkit 监听器分发
            //（Windows 正常派发），投递超时后直喂 GlassPane 的 ESC 监听器走同一动作链
            System.err.println("[AstDialog] 自检降级：ESC 系统队列投递未达（平台不向无焦点窗口分发键事件），改为直喂 GlassPane escKeyListener");
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (jf.getGlassPane() instanceof GlassPane) {
                    ((GlassPane) jf.getGlassPane()).escKeyListenerForTest().eventDispatched(
                            new KeyEvent(jf, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0,
                                    KeyEvent.VK_ESCAPE, '\u001b'));
                }
            }}); } catch (Throwable t) { err[0] = t; }
            AwaitUtil.edtAwait(() -> res[0] == RESULT_CANCEL, 3000, "esc degraded-feed cancel received");
        }
        assert res[0] == RESULT_CANCEL : "Esc should cancel, actual=" + res[0];
        // 第五次：Enter=确认（焦点在确认按钮上时派发）
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "T5", simpleBody(), new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> jf.getGlassPane() != null && jf.getGlassPane().isVisible(), 3000, "dialog glass pane visible");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            Component card5 = firstPanelChild((Container) jf.getGlassPane());
            Component ok5 = findChildByText((Container) card5, AstMessages.get("messagebox.button.ok"));
            assert ok5 != null : "T5 ok button present";
            // 真实用户点击确认按钮后焦点即在按钮上——先聚焦再派发 Enter（gp 抢焦点不还原，
            // 是评审 F13 的已知行为；本相只验证 Enter→确认链路）
            ok5.requestFocusInWindow();
            try { Thread.sleep(100); } catch (InterruptedException ignore) {}
            try { pressKey(ok5, KeyEvent.VK_ENTER); } catch (Exception e) { throw new RuntimeException(e); }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { Thread.sleep(300); } catch (InterruptedException ignore) {}
        if (res[0] != RESULT_OK) {
            // 自适应回退（T4 同因）：直执行卡片 InputMap 绑定的 ast-dialog-ok 动作
            //（WHEN_ANCESTOR 绑定依赖焦点链，无焦点窗口的合成 Enter 不可达）
            System.err.println("[AstDialog] 自检降级：Enter 系统队列投递未达（平台不向无焦点窗口分发键事件），改为直执行 InputMap ast-dialog-ok 动作");
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                Component card5 = firstPanelChild((Container) jf.getGlassPane());
                if (card5 instanceof javax.swing.JComponent) {
                    javax.swing.JComponent jc5 = (javax.swing.JComponent) card5;
                    Object k5 = jc5.getInputMap(javax.swing.JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                            .get(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
                    javax.swing.Action a5 = k5 == null ? null : jc5.getActionMap().get(k5);
                    if (a5 != null) a5.actionPerformed(
                            new java.awt.event.ActionEvent(card5, java.awt.event.ActionEvent.ACTION_PERFORMED, "Enter"));
                }
            }}); } catch (Throwable t) { err[0] = t; }
            AwaitUtil.edtAwait(() -> res[0] == RESULT_OK, 3000, "enter degraded-feed ok received");
        }
        assert res[0] == RESULT_OK : "Enter on OK should confirm, actual=" + res[0];

        // ---- A3：确认通道 —— 异步处理中：锁关闭、防重复提交、只结算一次、过期忽略 ----
        res[0] = 0;   // T5 残留 RESULT_OK 会让中途「不结算」断言假失败（brief 漏重置）
        final java.util.concurrent.CountDownLatch busy = new java.util.concurrent.CountDownLatch(1);
        final int[] a3Calls = {0};
        final AstDialog.Completion[] doneRef = new AstDialog.Completion[1];
        final AstDialog.Completion[] staleDone = new AstDialog.Completion[1];
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "A3-async", "确定", "取消", simpleBody(),
                new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                new AstDialog.ConfirmHandler() {
                    public void onConfirm(AstDialog.Completion done) {
                        a3Calls[0]++;
                        doneRef[0] = done;
                        busy.countDown();             // 通知主线程：已进入处理中
                    }
                });
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> currentCard(jf) != null, 3000, "A3 async card mounted");
        // 触发首次确认：onConfirm 只在用户确认时回调，须点确定（brief 漏此步）
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            clickComponent(findChildByText(currentCard(jf), "确定"));
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> doneRef[0] != null, 3000, "A3 async confirm entered");
        try { busy.await(); } catch (InterruptedException ignore) {}
        // 处理中：用户关闭全锁 + 二次确认不重复回调
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            DialogCardPanel pcard = currentCard(jf);
            assert pcard != null : "处理中卡片仍在";
            // loading 期确定按钮已禁用且文字切换为「保存中…」——findChildByText("确定") 必落空、
            // 点击路径全被禁用闸拦截；唯一可达的重复确认路径是 Enter 键位（triggerConfirm），直调真触达
            assert findChildByText(pcard, "确定") == null : "loading 期按钮文字应已切换";
            pcard.triggerConfirm();                      // 二次确认（Enter 通道）：应被忽略（不重复回调）
            assert a3Calls[0] == 1 : "处理中重复确认不应再回调, calls=" + a3Calls[0];
            assert !pcard.isCancelUsable() && pcard.isUserClosable()
                    : "处理中：用户关闭不可用（处理锁）且开发者锁独立（仍 true）";
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        // 后台线程 fail：恢复按钮 + 解处理中锁
        final Thread bg = new Thread(new Runnable() { public void run() { doneRef[0].fail(); }});
        bg.start();
        try { bg.join(2000); } catch (InterruptedException ignore) {}
        AwaitUtil.edtAwait(() -> {
            DialogCardPanel c = currentCard(jf);
            return c != null && c.isCancelUsable();
        }, 3000, "A3 async fail restored closable");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.Completion d = doneRef[0];
            d.success(); d.fail();                    // 二次结算：静默忽略
            staleDone[0] = d;
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { Thread.sleep(200); } catch (InterruptedException ignore) {}
        assert res[0] == 0 : "二次结算不应再触发回调";
        // 过期结算：关闭后再 success → 静默忽略
        AstDialog.close(jf);
        AwaitUtil.edtAwait(() -> res[0] == RESULT_CANCEL, 3000, "A3 async case closed");
        staleDone[0].success();                       // 已关：不抛、不再回调
        try { Thread.sleep(150); } catch (InterruptedException ignore) {}
        assert res[0] == RESULT_CANCEL : "过期 success 静默忽略";
        AwaitUtil.edtAwait(() -> !AstDialog.isShowing(jf), 3000, "A3 async fade-out finished and card removed");

        // ---- A3：确认通道 —— fail 后重试：新句柄新一轮 onConfirm，这次 success 能关窗 ----
        // （一次性闸在句柄级：卡片级旗标会让第二次确认跳过处理中、且其结算被吞——弹窗永无法确认关闭）
        final int[] retryCalls = {0};
        final AstDialog.Completion[] retryDone = new AstDialog.Completion[1];
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "A3-retry", "确定", "取消", simpleBody(),
                new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                new AstDialog.ConfirmHandler() {
                    public void onConfirm(AstDialog.Completion done) {
                        retryCalls[0]++;
                        if (retryCalls[0] == 1) done.fail();      // 第一次：同步 fail（不关窗）
                        else retryDone[0] = done;                 // 第二次：留待后台 success
                    }
                });
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> currentCard(jf) != null, 3000, "A3 retry card mounted");
        res[0] = 0;
        // 第一次确认：同步 fail → 不结算回调、保窗、未进处理中
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            clickComponent(findChildByText(currentCard(jf), "确定"));
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { Thread.sleep(250); } catch (InterruptedException ignore) {}
        assert retryCalls[0] == 1 : "第一次确认应回调 onConfirm";
        assert res[0] == 0 && currentCard(jf) != null : "fail 后保窗";
        assert currentCard(jf).isCancelUsable() : "同步 fail 未进处理中";
        // 第二次确认（重试）：新句柄未结算 → 应进处理中（loading 文案 + 处理锁，开发者锁独立）
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            DialogCardPanel rcard = currentCard(jf);
            assert rcard != null : "重试卡片仍在";
            clickComponent(findChildByText(rcard, "确定"));
            assert findChildByText(rcard, AstMessages.get("formdialog.saving")) != null : "重试应进入处理中（loading 文案）";
            assert !rcard.isCancelUsable() && rcard.isUserClosable() : "重试处理中：用户关闭锁生效且开发者锁独立";
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> retryCalls[0] == 2 && retryDone[0] != null, 3000, "A3 retry second onConfirm");
        final Thread bg2 = new Thread(new Runnable() { public void run() { retryDone[0].success(); }});
        bg2.start();
        try { bg2.join(2000); } catch (InterruptedException ignore) {}
        AwaitUtil.edtAwait(() -> res[0] == RESULT_OK, 3000, "A3 retry success settles OK and closes");
        AwaitUtil.edtAwait(() -> !AstDialog.isShowing(jf), 3000, "A3 retry fade-out finished and card removed");

        // ---- A3：确认通道 —— fail(message) 弹 AstMessage.error Toast；fail("") 等同 fail() 不弹 ----
        final int[] msgCalls = {0};
        final int[] toastBefore = {0};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "A3-msgfail", "确定", "取消", simpleBody(),
                new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                new AstDialog.ConfirmHandler() {
                    public void onConfirm(AstDialog.Completion done) {
                        msgCalls[0]++;
                        if (msgCalls[0] == 1) done.fail("保存失败：网络超时");   // 带 message → error Toast
                        else done.fail("");                                     // 空串 → 等同 fail()，不弹
                    }
                });
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> currentCard(jf) != null, 3000, "A3 msgfail card mounted");
        res[0] = 0;
        // 第一次：fail(message) → error Toast 可见（Toast 挂 ScreenLayer，不占对话框卡片）且不关窗
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            toastBefore[0] = AstMessage.getVisibleCount(jf);
            clickComponent(findChildByText(currentCard(jf), "确定"));
            assert AstMessage.getVisibleCount(jf) == toastBefore[0] + 1 : "fail(message) 应弹 error Toast";
            assert res[0] == 0 && currentCard(jf) != null : "fail(message) 不结算回调、保窗";
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        // 第二次：fail("") 等同 fail() —— 不新增 Toast（Toast 同步挂载，立即+余量双查）
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            toastBefore[0] = AstMessage.getVisibleCount(jf);
            clickComponent(findChildByText(currentCard(jf), "确定"));
            assert AstMessage.getVisibleCount(jf) == toastBefore[0] : "空串消息不应弹 Toast";
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { Thread.sleep(400); } catch (InterruptedException ignore) {}
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            assert AstMessage.getVisibleCount(jf) == toastBefore[0] : "空串消息仍不应弹 Toast（余量复查）";
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AstDialog.close(jf);
        AwaitUtil.edtAwait(() -> res[0] == RESULT_CANCEL, 3000, "A3 msgfail case cleanup");
        AwaitUtil.edtAwait(() -> AstMessage.getVisibleCount(jf) == 0, 6000, "A3 msgfail toast drained");
        AwaitUtil.edtAwait(() -> !AstDialog.isShowing(jf), 3000, "A3 msgfail fade-out finished and card removed");

        // ---- A3：无取消按钮 + 确认通道 → Esc 走取消而非触发确认 ----
        final boolean[] escConfirmCalled = {false};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "A3-noCancel", "确定", "", simpleBody(),
                new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                new AstDialog.ConfirmHandler() {
                    public void onConfirm(AstDialog.Completion done) { escConfirmCalled[0] = true; done.success(); }
                });
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> currentCard(jf) != null, 3000, "A3 noCancel card mounted");
        res[0] = 0;
        pressKeyEscSafe(jf);
        try { Thread.sleep(250); } catch (InterruptedException ignore) {}
        assert res[0] == RESULT_CANCEL : "无取消按钮+确认通道：Esc 应按取消结算, got " + res[0];
        assert !escConfirmCalled[0] : "Esc 不应触发确认通道";
        AwaitUtil.edtAwait(() -> !AstDialog.isShowing(jf), 3000, "A3 noCancel fade-out finished and card removed");

        // ---- 二次 show 防吞卡（审核 F03）：前卡回调同步清算 + 新卡正常工作 ----
        final int[] resA = {Integer.MIN_VALUE};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "T6", simpleBody(), new ResultCallback() { public void onResult(int resultCode) { resA[0] = resultCode; }});
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> jf.getGlassPane() != null && jf.getGlassPane().isVisible(), 3000, "dialog glass pane visible");
        final int[] resB = {Integer.MIN_VALUE};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "T6b", simpleBody(), new ResultCallback() { public void onResult(int resultCode) { resB[0] = resultCode; }});
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { Thread.sleep(260); } catch (InterruptedException ignore) {}
        assert resA[0] == RESULT_CANCEL : "二次 show 应同步清算前卡回调, resA=" + resA[0];
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            Container gpNow = (Container) jf.getGlassPane();
            Component card6 = firstPanelChild(gpNow);
            assert card6 != null && gpNow.getComponentCount() == 1
                : "二次 show 后 GlassPane 应只有一张卡, count=" + gpNow.getComponentCount();
            Component ok6 = findChildByText((Container) card6, AstMessages.get("messagebox.button.ok"));
            clickComponent(ok6);
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> resB[0] == RESULT_OK, 3000, "second-dialog ok received");
        assert resB[0] == RESULT_OK : "新卡确认应正常, resB=" + resB[0];

        // ---- I2 焦点陷阱：开=陷阱 policy（初始焦点=确认钮、域外钳制），关=policy 还原 ----
        final java.awt.FocusTraversalPolicy[] savedPolicy = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            savedPolicy[0] = jf.getFocusTraversalPolicy();
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "T7", simpleBody(), new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        res[0] = 0;   // T7 前重置：T5 残留 RESULT_OK 会令「!=0」条件假通过
        AwaitUtil.edtAwait(() -> jf.getGlassPane() != null && jf.getGlassPane().isVisible(), 3000, "dialog glass pane visible");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            java.awt.FocusTraversalPolicy pol = jf.getFocusTraversalPolicy();
            assert pol != savedPolicy[0] : "开卡期宿主 policy 应为焦点陷阱";
            Component card7 = firstPanelChild((Container) jf.getGlassPane());
            Component ok7 = findChildByText((Container) card7, AstMessages.get("messagebox.button.ok"));
            assert ok7 != null : "T7 ok button present";
            assert pol.getFirstComponent(jf) == ok7 : "陷阱初始焦点应为确认按钮";
            // 域外钳制：玻璃面板（scope 外）的 After 必须钳回确认钮，Tab 不可逃逸
            assert pol.getComponentAfter(jf, jf.getGlassPane()) == ok7 : "域外组件应钳回首组件";
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            Component card7 = firstPanelChild((Container) jf.getGlassPane());
            clickComponent(findChildByText((Container) card7, AstMessages.get("messagebox.button.ok")));
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> jf.getFocusTraversalPolicy() == savedPolicy[0], 3000, "T7 closed and focus policy restored");
        assert res[0] == RESULT_OK : "T7 ok should confirm, actual=" + res[0];
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            assert jf.getFocusTraversalPolicy() == savedPolicy[0] : "关卡后 policy 应还原安装前引用";
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- II1 点遮罩关闭（默认关不误关 → 开启后点遮罩=取消）+ 标题栏拖动 ----
        final int[] resII = {0};
        // T8：默认关——点 (5,5)（卡外遮罩区）不关闭
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "T8", simpleBody(), new ResultCallback() { public void onResult(int rc) { resII[0] = rc; }});
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> jf.getGlassPane() != null && jf.getGlassPane().isVisible(), 3000, "dialog glass pane visible");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            Component gp8 = jf.getGlassPane();
            gp8.dispatchEvent(new MouseEvent(gp8, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, 5, 5, 1, false, MouseEvent.BUTTON1));
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { Thread.sleep(200); } catch (InterruptedException ignore) {}
        assert resII[0] == 0 : "默认关时点遮罩不得关闭, got " + resII[0];
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            Component card8 = firstPanelChild((Container) jf.getGlassPane());
            clickComponent(findChildByText((Container) card8, AstMessages.get("messagebox.button.ok")));
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> resII[0] == RESULT_OK, 3000, "T8 ok received");
        assert resII[0] == RESULT_OK : "T8 正常确认应不受影响, got " + resII[0];
        // T9：开启——点遮罩 = 取消
        AstDialog.setDefaultDismissOnMaskClick(true);
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "T9", simpleBody(), new ResultCallback() { public void onResult(int rc) { resII[0] = rc; }});
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> jf.getGlassPane() != null && jf.getGlassPane().isVisible(), 3000, "dialog glass pane visible");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            Component gp9 = jf.getGlassPane();
            gp9.dispatchEvent(new MouseEvent(gp9, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, 5, 5, 1, false, MouseEvent.BUTTON1));
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> resII[0] == RESULT_CANCEL, 3000, "mask-click cancel received");
        assert resII[0] == RESULT_CANCEL : "开启后点遮罩应取消, got " + resII[0];
        AstDialog.setDefaultDismissOnMaskClick(false);   // 现场恢复
        // T10：拖动——开启后按住标题栏拖 (+40,+30)，卡片位移一致（窗口 800x600 卡居中不触 clamp）
        AstDialog.setDefaultDragEnabled(true);
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "T10", simpleBody(), new ResultCallback() { public void onResult(int rc) { resII[0] = rc; }});
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> jf.getGlassPane() != null && jf.getGlassPane().isVisible(), 3000, "dialog glass pane visible");
        final int[] beforeXY = {0, 0};
        final Throwable[] dragErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                Container card10 = (Container) firstPanelChild((Container) jf.getGlassPane());
                beforeXY[0] = card10.getX(); beforeXY[1] = card10.getY();
                Component tb = ((BorderLayout) card10.getLayout()).getLayoutComponent(BorderLayout.NORTH);
                assert tb != null : "标题栏应存在";
                long now = System.currentTimeMillis();
                tb.dispatchEvent(new MouseEvent(tb, MouseEvent.MOUSE_PRESSED, now,
                        java.awt.event.InputEvent.BUTTON1_DOWN_MASK, Math.max(1, tb.getWidth() / 2), 12, 1, false, MouseEvent.BUTTON1));
                tb.dispatchEvent(new MouseEvent(tb, MouseEvent.MOUSE_DRAGGED, now + 20,
                        java.awt.event.InputEvent.BUTTON1_DOWN_MASK, Math.max(1, tb.getWidth() / 2) + 40, 42, 0, false));
                tb.dispatchEvent(new MouseEvent(tb, MouseEvent.MOUSE_RELEASED, now + 40, 0,
                        Math.max(1, tb.getWidth() / 2) + 40, 42, 1, false, MouseEvent.BUTTON1));
                int dx = card10.getX() - beforeXY[0], dy = card10.getY() - beforeXY[1];
                assert dx == 40 && dy == 30 : "拖动位移应为 (+40,+30), got (" + dx + "," + dy + ")";
            } catch (Throwable t) { dragErr[0] = t; }
        }}); } catch (Throwable t) { dragErr[0] = t; }
        if (dragErr[0] != null) throw new RuntimeException(dragErr[0]);
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            Container card10b = (Container) firstPanelChild((Container) jf.getGlassPane());
            clickComponent(findChildByText(card10b, AstMessages.get("messagebox.button.ok")));
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> resII[0] == RESULT_OK, 3000, "T10 ok received");
        assert resII[0] == RESULT_OK : "T10 确认应正常, got " + resII[0];
        AstDialog.setDefaultDragEnabled(false);   // 现场恢复
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { jf.dispose(); }}); } catch (Throwable ignore) { }

        // ---- W14-T5 veto：beforeCloseHandler=false → ×/Esc/遮罩三路全拦（统一契约，与 AstDrawer
        //      同名 API 同语义）；程序 close 不征询不受拦。三路独立实例逐一钉死（收集器汇总断言，
        //      变异单次运行三路一致钉红）。----
        final Throwable[] verr = {null};
        final java.util.List<String> vetoFails = new LinkedList<String>();
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                final JFrame vf = new JFrame("Dialog veto"); vf.setSize(800, 600); vf.setVisible(true);
                final int[] vres = {0};
                final int[] vconsults = {0};
                // 路径①：× —— handler false 拦截 + 必被征询
                AstDialog.show(vf, "veto-x", "确定", "取消", simpleBody(),
                        new ResultCallback() { public void onResult(int rc) { vres[0] = rc; }});
                AwaitUtil.edtAwait(() -> currentCard(vf) != null, 3000, "veto-x dialog mounted");
                AstDialog.setBeforeCloseHandler(vf, () -> { vconsults[0]++; return false; });
                Component vxX = null;
                Queue<Container> vq = new LinkedList<Container>(); vq.add(currentCard(vf));
                while (!vq.isEmpty() && vxX == null) {
                    Container cur = vq.poll();
                    for (int i = 0; i < cur.getComponentCount(); i++) {
                        Component ch = cur.getComponent(i);
                        if (ch instanceof AstCloseButton) { vxX = ch; break; }
                        if (ch instanceof Container) vq.add((Container) ch);
                    }
                }
                assert vxX != null : "veto × present";
                clickComponent(vxX);
                try { Thread.sleep(200); } catch (InterruptedException ignore) {}
                if (vconsults[0] == 0) vetoFails.add("×: handler 未被征询");
                if (vres[0] != 0) vetoFails.add("×: handler=false 仍被关闭");
                if (!AstDialog.isShowing(vf)) vetoFails.add("×: handler=false 弹窗未保持显示");
                AstDialog.close(vf);   // 程序口：不受拦
                AwaitUtil.edtAwait(() -> vres[0] == RESULT_CANCEL, 3000, "veto-x program close passes veto");
                AwaitUtil.edtAwait(() -> !AstDialog.isShowing(vf), 3000, "veto-x fade-out finished");
                // 路径②：Esc（GlassPane Esc 通道直喂——既有降级路径同链）
                vres[0] = 0; vconsults[0] = 0;
                AstDialog.show(vf, "veto-esc", "确定", "取消", simpleBody(),
                        new ResultCallback() { public void onResult(int rc) { vres[0] = rc; }});
                AwaitUtil.edtAwait(() -> currentCard(vf) != null, 3000, "veto-esc dialog mounted");
                AstDialog.setBeforeCloseHandler(vf, () -> { vconsults[0]++; return false; });
                pressKeyEscSafe(vf);
                try { Thread.sleep(200); } catch (InterruptedException ignore) {}
                if (vconsults[0] == 0) vetoFails.add("Esc: handler 未被征询");
                if (vres[0] != 0) vetoFails.add("Esc: handler=false 仍被关闭");
                AstDialog.close(vf);
                AwaitUtil.edtAwait(() -> vres[0] == RESULT_CANCEL && !AstDialog.isShowing(vf), 3000, "veto-esc cleanup");
                // 路径③：遮罩（点遮罩关闭需 show 前置位，捕获后即复位——A3-lock 同款）
                vres[0] = 0; vconsults[0] = 0;
                AstDialog.setDefaultDismissOnMaskClick(true);
                try {
                    AstDialog.show(vf, "veto-mask", "确定", "取消", simpleBody(),
                            new ResultCallback() { public void onResult(int rc) { vres[0] = rc; }});
                } finally { AstDialog.setDefaultDismissOnMaskClick(false); }
                AwaitUtil.edtAwait(() -> currentCard(vf) != null, 3000, "veto-mask dialog mounted");
                AstDialog.setBeforeCloseHandler(vf, () -> { vconsults[0]++; return false; });
                GlassPane vmGp = (GlassPane) vf.getGlassPane();
                vmGp.dispatchEvent(new java.awt.event.MouseEvent(vmGp,
                        java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                        0, 5, 5, 1, false, java.awt.event.MouseEvent.BUTTON1));   // (5,5) 卡外 → maskClick → triggerCancel → veto
                try { Thread.sleep(200); } catch (InterruptedException ignore) {}
                if (vconsults[0] == 0) vetoFails.add("遮罩: handler 未被征询");
                if (vres[0] != 0) vetoFails.add("遮罩: handler=false 仍被关闭");
                AstDialog.close(vf);
                AwaitUtil.edtAwait(() -> vres[0] == RESULT_CANCEL && !AstDialog.isShowing(vf), 3000, "veto-mask cleanup");
                // 恰一次钉（评审修复轮 1）：带取消按钮形态下 Esc/遮罩单次操作 → handler 恰一次征询
                // （撤修复回双重征询——triggerCancel 顶部再征询一次——则放行路径计 2 红；false 阻断
                // 路径新旧实现均恰一次，钉不出双调，故须用放行 handler 计数）
                vres[0] = 0; vconsults[0] = 0;
                AstDialog.show(vf, "veto-once-esc", "确定", "取消", simpleBody(),
                        new ResultCallback() { public void onResult(int rc) { vres[0] = rc; }});
                AwaitUtil.edtAwait(() -> currentCard(vf) != null, 3000, "veto-once-esc dialog mounted");
                AstDialog.setBeforeCloseHandler(vf, () -> { vconsults[0]++; return true; });
                pressKeyEscSafe(vf);
                AwaitUtil.edtAwait(() -> vres[0] == RESULT_CANCEL, 3000, "veto-once-esc closes");
                if (vconsults[0] != 1) vetoFails.add("Esc×取消按钮: handler 应恰一次征询, got " + vconsults[0]);
                AwaitUtil.edtAwait(() -> !AstDialog.isShowing(vf), 3000, "veto-once-esc fade-out finished");
                vres[0] = 0; vconsults[0] = 0;
                AstDialog.setDefaultDismissOnMaskClick(true);
                try {
                    AstDialog.show(vf, "veto-once-mask", "确定", "取消", simpleBody(),
                            new ResultCallback() { public void onResult(int rc) { vres[0] = rc; }});
                } finally { AstDialog.setDefaultDismissOnMaskClick(false); }
                AwaitUtil.edtAwait(() -> currentCard(vf) != null, 3000, "veto-once-mask dialog mounted");
                AstDialog.setBeforeCloseHandler(vf, () -> { vconsults[0]++; return true; });
                GlassPane vomGp = (GlassPane) vf.getGlassPane();
                vomGp.dispatchEvent(new java.awt.event.MouseEvent(vomGp,
                        java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                        0, 5, 5, 1, false, java.awt.event.MouseEvent.BUTTON1));
                AwaitUtil.edtAwait(() -> vres[0] == RESULT_CANCEL, 3000, "veto-once-mask closes");
                if (vconsults[0] != 1) vetoFails.add("遮罩×取消按钮: handler 应恰一次征询, got " + vconsults[0]);
                AwaitUtil.edtAwait(() -> !AstDialog.isShowing(vf), 3000, "veto-once-mask fade-out finished");
                // 正钉：handler=true 放行（× 可关，且必被征询）
                vres[0] = 0; vconsults[0] = 0;
                AstDialog.show(vf, "veto-pass", "确定", "取消", simpleBody(),
                        new ResultCallback() { public void onResult(int rc) { vres[0] = rc; }});
                AwaitUtil.edtAwait(() -> currentCard(vf) != null, 3000, "veto-pass dialog mounted");
                AstDialog.setBeforeCloseHandler(vf, () -> { vconsults[0]++; return true; });
                Component vpX = null;
                Queue<Container> vq2 = new LinkedList<Container>(); vq2.add(currentCard(vf));
                while (!vq2.isEmpty() && vpX == null) {
                    Container cur = vq2.poll();
                    for (int i = 0; i < cur.getComponentCount(); i++) {
                        Component ch = cur.getComponent(i);
                        if (ch instanceof AstCloseButton) { vpX = ch; break; }
                        if (ch instanceof Container) vq2.add((Container) ch);
                    }
                }
                clickComponent(vpX);
                AwaitUtil.edtAwait(() -> vres[0] == RESULT_CANCEL, 3000, "handler=true × closes");
                if (vconsults[0] == 0) vetoFails.add("handler=true: × 未征询 handler");
                AwaitUtil.edtAwait(() -> !AstDialog.isShowing(vf), 3000, "veto-pass fade-out finished");
                // null = 清除拦截（程序 close 直关，不再征询）
                vres[0] = 0; vconsults[0] = 0;
                AstDialog.show(vf, "veto-null", "确定", "取消", simpleBody(),
                        new ResultCallback() { public void onResult(int rc) { vres[0] = rc; }});
                AwaitUtil.edtAwait(() -> currentCard(vf) != null, 3000, "veto-null dialog mounted");
                AstDialog.setBeforeCloseHandler(vf, null);
                AstDialog.close(vf);
                AwaitUtil.edtAwait(() -> vres[0] == RESULT_CANCEL, 3000, "null handler clears veto");
                if (vconsults[0] != 0) vetoFails.add("null handler: 不应再征询");
                // 守卫：null owner → IAE
                boolean vthrew = false;
                try { AstDialog.setBeforeCloseHandler(null, () -> true); } catch (IllegalArgumentException iae) { vthrew = true; }
                if (!vthrew) vetoFails.add("setBeforeCloseHandler(null owner) 应抛 IAE");
                vf.dispose();
            } catch (Throwable t) { verr[0] = t; }
        }}); } catch (Throwable t) { verr[0] = t; }
        if (verr[0] != null) throw new RuntimeException(verr[0]);
        assert vetoFails.isEmpty() : "W14-T5 Dialog veto 三路拦截钉失败: " + vetoFails;

        // ---- dark 分支（回归：卡片底/标题/正文曾硬编码白色，深色主题下白字白底不可见）----
        // 修复后卡片底 = theme().getOverlaySurface()（dark 下 0x262727 提亮一级，与窗口底分层）、
        // 文字 = textPrimary/Regular：断言当前主题 token 对比度达标，
        // 并离屏绘制采样卡片中心像素 == overlaySurface。
        final String savedDarkTheme = ThemeManager.getCurrent().getName();
        final Throwable[] derr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                ThemeManager.setCurrent("element-dark");
                JPanel dbody = new JPanel();
                dbody.setOpaque(false);
                JComponent dcard = AstDialog.makeCard("深色标题", "确定", "取消", dbody, null, null);
                ((DialogCardPanel) dcard).setCardAlpha(1f);
                dcard.setSize(dcard.getPreferredSize());
                // 对比度断言（dark：文字 token 对 overlaySurface 卡片底）
                ((DialogCardPanel) dcard).assertCardContrast();
                // 离屏绘制（同时触发 paint 路径内的 assertContrast）并采样：卡片中心应为 overlaySurface
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                        dcard.getWidth(), dcard.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try { dcard.paint(gg); } finally { gg.dispose(); }
                Color fb = ThemeManager.getCurrent().getOverlaySurface();
                int px = img.getRGB(dcard.getWidth() / 2, dcard.getHeight() / 2);
                int dSample = Math.abs(((px >> 16) & 0xFF) - fb.getRed())
                        + Math.abs(((px >> 8) & 0xFF) - fb.getGreen())
                        + Math.abs((px & 0xFF) - fb.getBlue());
                assert ((px >>> 24) & 0xFF) > 200 : "dark card bg painted, alpha=" + ((px >>> 24) & 0xFF);
                assert dSample <= 6 : "dark card bg should equal overlaySurface, px=" + px + " overlaySurface=" + fb.getRGB();
            } catch (Throwable t) { derr[0] = t; }
        }}); } catch (Throwable t) { derr[0] = t; }
        // finally 恢复原主题（无论成败）
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedDarkTheme.equals(ThemeManager.getCurrent().getName())) ThemeManager.setCurrent(savedDarkTheme);
        }}); } catch (Throwable ignore) { }
        if (derr[0] != null) throw new RuntimeException(derr[0]);

        // makeCard public: test offscreen paint
        JComponent card = AstDialog.makeCard("X", "A", "B", new JLabel("body"), null, null);
        card.setSize(480, 240);
        ((DialogCardPanel)card).setCardAlpha(1f); // skip fade animation directly to 1
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(480, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { card.paint(gg); } finally { gg.dispose(); }
        int px = img.getRGB(40, 120);
        int a = (px >>> 24) & 0xFF;
        assert a > 120 : "card bg painted opaque alpha="+a;
        System.out.println("AstDialog self-check OK");
    }
    /**
     * 程序入口：运行自检方法。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) { selfCheck(); }
}
