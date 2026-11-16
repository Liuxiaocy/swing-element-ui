package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.PopupPositioner;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Popconfirm 气泡确认框 — 点击触发件弹出带【取消】【确定】两钮的小卡片，
 * 确认后才执行危险操作（表格行删除、废弃单据等）。比 Dialog 轻（非模态、不打断上下文），
 * 比「点了就删」安全；与 {@link AstPopover} 的区别：内容固定为「图标 + 消息 + 按钮行」，
 * 无标题栏，且<b>只有点【确定】才触发回调</b>（取消 / Esc / 弹层外点击均只关闭）。
 *
 * <p>用法（wrap 既有触发件——推荐，表格行删除按钮等）：</p>
 * <pre>
 * AstPopconfirm pc = new AstPopconfirm(deleteBtn, "确认删除该工单？");
 * pc.setConfirmType(AstButton.Type.DANGER);   // 危险操作红色确认钮（默认 PRIMARY）
 * pc.setOnConfirm(new Runnable() { public void run() { deleteRow(); } });
 * frame.add(pc);                              // 组件尺寸 = 触发件尺寸，原位替换触发件挂载
 * </pre>
 *
 * <p>用法（自建触发钮）：</p>
 * <pre>
 * AstPopconfirm pc = new AstPopconfirm("确认提交报工？", "提交");  // 触发文案 null 走 i18n 默认
 * </pre>
 *
 * <p>设计（spec: docs/superpowers/specs/2026-10-26-popconfirm-design.md）：</p>
 * <ul>
 *   <li>弹层机制复刻 {@link AstPopover} 范式：{@link AnimatedPopup}（自带阴影与开合动画、
 *       外部点击关闭、全局 Esc 栈）、懒注册（首次 show 入全局栈，未打开实例不滞留）、
 *       wrap 触发件事件接管；本件零自建 Timer/Animator。</li>
 *   <li>卡片：overlaySurface 底 + borderBase 边框 + radiusBase*2 圆角（与 Popover CardPanel 同款）；
 *       消息行 = AstIcon（默认 QUESTION，primary 色）+ 文字（fontBody / textPrimary，AA 断言）；
 *       按钮行右对齐【取消】DEFAULT +【确定】（默认 PRIMARY，可 DANGER）SMALL 档。</li>
 *   <li>EDT 约定：show/hide/toggle 及回调均在 EDT。</li>
 * </ul>
 */
public class AstPopconfirm extends AstAbstractComponent {
    /** 确认提问消息文案（不可空）。 */
    private String message;
    /** 确认钮类型（默认 PRIMARY，危险操作建议 DANGER）。 */
    private AstButton.Type confirmType = AstButton.Type.PRIMARY;
    /** 消息行图标类型（默认 QUESTION；null 恢复默认）。 */
    private AstIcon.Type iconType = AstIcon.Type.QUESTION;
    /** 弹出方位（默认 ABOVE，Element 同款；仅下次 show 生效）。 */
    private AnimatedPopup.Direction dir = AnimatedPopup.Direction.ABOVE;
    /** 确认钮文案覆盖（null = i18n {@code popconfirm.confirm}）。 */
    private String confirmTextOverride;
    /** 取消钮文案覆盖（null = i18n {@code popconfirm.cancel}）。 */
    private String cancelTextOverride;
    /** 确认回调（点【确定】后先关弹层再回调；null 无回调）。 */
    private Runnable onConfirm;
    /** 取消回调（点【取消】后触发；Esc/外部点击关闭不触发；null 无回调）。 */
    private Runnable onCancel;
    /** 弹层实例（随组件终身）。 */
    private final AnimatedPopup popup;
    /** 弹层是否已懒注册到全局栈（首次 show 时）。 */
    private boolean popupRegistered;
    /** 弹层是否打开。 */
    private boolean open;
    /** 真正的触发组件（wrap 进来的 JComponent 或自建按钮）。 */
    private JComponent invokerComp;
    /** 当前卡片上的确认/取消钮（每次 show 重建；包内 selfCheck 直访程序化点击）。 */
    AstButton confirmBtn;
    AstButton cancelBtn;

    /**
     * 以既有 JComponent 为触发件的气泡确认框（推荐入口）。
     *
     * @param invoker 触发件（点击 toggle 弹层；AstButton 走 ActionListener，其余走 mousePressed）
     * @param message 确认提问消息
     * @throws IllegalArgumentException invoker / message 为 null
     */
    public AstPopconfirm(JComponent invoker, String message) {
        if (invoker == null) throw new IllegalArgumentException("invoker must not be null");
        if (message == null) throw new IllegalArgumentException("message must not be null");
        this.message = message;
        this.popup = new AnimatedPopup();
        popup.setDismissListener(new Runnable() {
            /** 外部点击 / Esc 关闭：仅同步 open 态，不触发任何回调。 */
            public void run() { open = false; }
        });
        this.invokerComp = invoker;
        installInvoker(invoker, invoker instanceof AstButton);
        setLayout(new BorderLayout());
        add(invoker, BorderLayout.CENTER);
    }

    /**
     * 自建 DEFAULT 触发钮的气泡确认框。
     *
     * @param message      确认提问消息
     * @param triggerText 触发钮文案（null 回落 i18n {@code popconfirm.default-trigger}）
     */
    public AstPopconfirm(String message, String triggerText) {
        this(new AstButton(triggerText == null ? AstMessages.get("popconfirm.default-trigger") : triggerText,
                AstButton.Type.DEFAULT, false), message);
    }

    /**
     * 静态包装入口（与 {@code new AstPopconfirm(invoker, message)} 等价，链式场景用）。
     *
     * @param invoker 触发件
     * @param message 确认提问消息
     * @return 配置好的 AstPopconfirm 实例
     * @throws IllegalArgumentException invoker / message 为 null
     */
    public static AstPopconfirm wrap(JComponent invoker, String message) {
        return new AstPopconfirm(invoker, message);
    }

    /**
     * 安装触发件点击监听：AstButton 走 ActionListener，其余组件走 mousePressed（均为 toggle）。
     *
     * @param c        触发组件
     * @param isButton 是否 AstButton
     */
    private void installInvoker(final JComponent c, boolean isButton) {
        if (isButton && c instanceof AstButton) {
            ((AstButton) c).addActionListener(new ActionListener() {
                /** 触发钮点击：toggle 弹层（再点关闭，不触发任何回调）。 */
                public void actionPerformed(ActionEvent e) { toggle(); }
            });
        } else {
            c.addMouseListener(new MouseAdapter() {
                /** 非按钮触发件按下：toggle 弹层。 */
                @Override public void mousePressed(MouseEvent e) { toggle(); }
            });
        }
    }

    /**
     * 设置确认提问消息（弹层打开时热更新）。
     *
     * @param m 消息文本
     * @throws IllegalArgumentException m 为 null
     */
    public void setMessage(String m) {
        if (m == null) throw new IllegalArgumentException("message must not be null");
        this.message = m;
        if (open) updatePopupContent();
    }

    /**
     * 设置确认钮类型（默认 PRIMARY；删除等危险操作建议 DANGER）。
     *
     * @param t 按钮类型
     * @throws IllegalArgumentException t 为 null
     */
    public void setConfirmType(AstButton.Type t) {
        if (t == null) throw new IllegalArgumentException("confirmType must not be null");
        this.confirmType = t;
        if (open) updatePopupContent();
    }

    /**
     * 设置消息行图标（null 恢复默认 QUESTION）。
     *
     * @param t 图标类型
     */
    public void setIconType(AstIcon.Type t) { this.iconType = t; if (open) updatePopupContent(); }

    /**
     * 设置弹出方位（默认 ABOVE；仅对<b>下次</b> show 生效，已开弹层不重定位）。
     *
     * @param d 弹出方位
     * @throws IllegalArgumentException d 为 null
     */
    public void setDirection(AnimatedPopup.Direction d) {
        if (d == null) throw new IllegalArgumentException("direction must not be null");
        this.dir = d;
    }

    /**
     * 覆盖确认钮文案（null 回落 i18n {@code popconfirm.confirm}，zh「确定」/ en「OK」）。
     *
     * @param t 确认钮文案
     */
    public void setConfirmText(String t) { this.confirmTextOverride = t; if (open) updatePopupContent(); }

    /**
     * 覆盖取消钮文案（null 回落 i18n {@code popconfirm.cancel}，zh「取消」/ en「Cancel」）。
     *
     * @param t 取消钮文案
     */
    public void setCancelText(String t) { this.cancelTextOverride = t; if (open) updatePopupContent(); }

    /**
     * 生效确认钮文案（覆盖值或 i18n 默认）。
     *
     * @return 确认钮文案
     */
    public String getConfirmText() {
        return confirmTextOverride != null ? confirmTextOverride : AstMessages.get("popconfirm.confirm");
    }

    /**
     * 生效取消钮文案（覆盖值或 i18n 默认）。
     *
     * @return 取消钮文案
     */
    public String getCancelText() {
        return cancelTextOverride != null ? cancelTextOverride : AstMessages.get("popconfirm.cancel");
    }

    /**
     * 设置确认回调（点【确定】后<b>先关弹层再回调</b>——回调里弹 Message/Dialog 不与关闭链冲突）。
     *
     * @param r 回调（null 清除）
     */
    public void setOnConfirm(Runnable r) { this.onConfirm = r; }

    /**
     * 设置取消回调（仅点【取消】触发；Esc / 弹层外点击 / 再点触发件关闭<b>不</b>触发）。
     *
     * @param r 回调（null 清除）
     */
    public void setOnCancel(Runnable r) { this.onCancel = r; }

    /**
     * 获取确认提问消息。
     *
     * @return 消息文本
     */
    public String getMessage() { return message; }

    /**
     * 获取确认钮类型。
     *
     * @return 按钮类型
     */
    public AstButton.Type getConfirmType() { return confirmType; }

    /**
     * 获取弹出方位。
     *
     * @return 弹出方位
     */
    public AnimatedPopup.Direction getDirection() { return dir; }

    /**
     * 显示气泡确认卡片（EDT）。重复调用不重复打开。
     */
    public void showPopconfirm() {
        if (!popupRegistered) {   // 懒注册：首次 show 入全局栈（未打开实例不滞留静态栈——Popover 同款）
            AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
            popupRegistered = true;
        }
        if (open) return;
        open = true;
        updatePopupContent();
        popup.show(this, dir);
    }

    /**
     * <b>虚拟锚</b>显示气泡确认卡片（W14-T6，与 {@link AstPopover#showPopover(JComponent, Rectangle)}
     * 统一 SPI）：程序化把确认卡片弹到指定锚定区——{@code anchor} 为逻辑锚（定位基准）、
     * {@code area} 为命中区（anchor 坐标系的锚定矩形，<b>覆盖</b> anchor 自身 bounds 作为
     * 弹出基准，表格行内「删除」按钮等场景无需把本组件挂进行布局）。已打开时 no-op；
     * 锚不在窗口层级时回落 {@link #showPopconfirm()} 的内部触发件锚定。
     *
     * @param anchor 逻辑锚组件（须已入窗口层级以取屏幕坐标），不能为 null
     * @param area   锚定区（anchor 坐标系），不能为 null
     * @throws IllegalArgumentException anchor 或 area 为 null
     */
    public void showPopconfirm(JComponent anchor, Rectangle area) {
        if (anchor == null) throw new IllegalArgumentException("anchor must not be null");
        if (area == null) throw new IllegalArgumentException("area must not be null");
        if (!popupRegistered) {   // 懒注册：首次 show 入全局栈（未打开实例不滞留静态栈——Popover 同款）
            AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
            popupRegistered = true;
        }
        if (open) return;
        open = true;
        updatePopupContent();
        if (!showAnchoredToArea(anchor, area)) popup.show(this, dir);   // 锚离层：回落内部触发件锚定
    }

    /**
     * 面积锚定定位（虚拟锚路径）：area 换算屏幕矩形后跑 {@link PopupPositioner}
     * （默认 ABOVE、放不下回退链与窗口内钳制同方向模式），落点换回 anchor 坐标系后经
     * 坐标模式 {@code popup.show(anchor, x, y)} 挂载（上下文监听宿主 = anchor）。
     *
     * @return false = anchor 不在窗口层级（无法取屏幕坐标），调用方回落
     */
    private boolean showAnchoredToArea(JComponent anchor, Rectangle area) {
        Window w = SwingUtilities.getWindowAncestor(anchor);
        if (!(w instanceof RootPaneContainer)) return false;
        JLayeredPane lp = ((RootPaneContainer) w).getLayeredPane();
        Dimension size = popup.getPreferredSize();
        Point anchorTopLeft = new Point(area.x, area.y);
        SwingUtilities.convertPointToScreen(anchorTopLeft, anchor);   // 原地换算（void 返回）
        Rectangle areaScreen = new Rectangle(anchorTopLeft, area.getSize());
        Rectangle host = new Rectangle(lp.getLocationOnScreen(), lp.getSize());
        if (host.width <= 0 || host.height <= 0) {
            // 分层窗格未定界的极端兜底：退回默认屏约束（AstTooltip.showAnchored 同款退路）
            host = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
        }
        PopupPositioner.Result r = new PopupPositioner(size, host).calc(areaScreen, dir);
        int x = Math.max(host.x, Math.min(r.location.x, host.x + host.width - size.width));
        int y = Math.max(host.y, Math.min(r.location.y, host.y + host.height - size.height));
        Point p = new Point(x, y);
        SwingUtilities.convertPointFromScreen(p, anchor);
        popup.show(anchor, p.x, p.y);
        return true;
    }

    /**
     * 关闭气泡确认卡片（EDT，带关闭动画）。
     */
    public void hidePopconfirm() {
        if (!open) return;
        open = false;
        popup.hideWithAnimation(null);
    }

    /**
     * 切换弹层显隐（触发件点击路径）。
     */
    public void toggle() { if (open) hidePopconfirm(); else showPopconfirm(); }

    /**
     * 弹层是否打开。
     *
     * @return true 表示打开
     */
    public boolean isOpen() { return open; }

    @Override public Dimension getPreferredSize() { return invokerComp.getPreferredSize(); }
    @Override public Dimension getMinimumSize() { return invokerComp.getMinimumSize(); }
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 重建卡片并装入弹层（每次 show / 打开态热更新时调用）。
     * <p>不得对 popup 设 setPreferredSize（AnimatedPopup.show 把弹层首选尺寸当含 2×阴影外扩的
     * 总 bounds 使用——AstPopover 同款注释与实测教训）。</p>
     */
    private void updatePopupContent() {
        Container cc = popup.getContent();
        cc.removeAll();
        ConfirmCard card = new ConfirmCard(this);
        cc.add(card, BorderLayout.CENTER);
        this.confirmBtn = card.confirmBtn;
        this.cancelBtn = card.cancelBtn;
    }

    /**
     * 确认钮点击路径：先关弹层，再回调（回调异常向上传播，ActionListener 语义）。
     */
    void confirmClicked() {
        hidePopconfirm();
        Runnable r = onConfirm;
        if (r != null) r.run();
    }

    /**
     * 取消钮点击路径：先关弹层，再回调（null 安全）。
     */
    void cancelClicked() {
        hidePopconfirm();
        Runnable r = onCancel;
        if (r != null) r.run();
    }

    // --- 确认卡片：消息行 + 按钮行 ---

    /**
     * 气泡确认卡片内部类：overlaySurface 圆角底（与 Popover CardPanel 同款绘制），
     * NORTH 消息行（图标 + 文字），CENTER 按钮行（右对齐【取消】【确定】SMALL 档）。
     */
    static final class ConfirmCard extends AstAbstractComponent {
        private final AstPopconfirm owner;

        /** 当前卡片上的确认/取消钮（构造时接线，随卡片重建）。 */
        final AstButton cancelBtn;
        final AstButton confirmBtn;

        /**
         * 创建确认卡片。
         *
         * @param owner 宿主 AstPopconfirm（取消息/类型/文案并接收按钮点击）
         */
        ConfirmCard(AstPopconfirm owner) {
            this.owner = owner;
            setLayout(new BorderLayout(0, theme().getSpaceSm()));
            // 消息行：图标 + 文字，左对齐
            JPanel msgRow = new JPanel(new FlowLayout(FlowLayout.LEFT, theme().getSpaceSm(), 0));
            msgRow.setOpaque(false);
            if (owner.iconType != null) {
                msgRow.add(new AstIcon(owner.iconType, theme().getPrimary(), 16));
            }
            JLabel msg = new JLabel(owner.message);
            msg.setFont(theme().getFontBody());
            msg.setForeground(theme().getTextPrimary());
            msgRow.add(msg);
            // 按钮行：右对齐【取消】【确定】SMALL 档
            JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, theme().getSpaceSm(), 0));
            btnRow.setOpaque(false);
            cancelBtn = new AstButton(owner.getCancelText(), AstButton.Type.DEFAULT, false);
            cancelBtn.setSize(SizeTier.SMALL);
            cancelBtn.addActionListener(new ActionListener() {
                /** 取消钮点击：关闭 + onCancel 回调。 */
                public void actionPerformed(ActionEvent e) { owner.cancelClicked(); }
            });
            confirmBtn = new AstButton(owner.getConfirmText(), owner.confirmType, false);
            confirmBtn.setSize(SizeTier.SMALL);
            confirmBtn.addActionListener(new ActionListener() {
                /** 确认钮点击：关闭 + onConfirm 回调。 */
                public void actionPerformed(ActionEvent e) { owner.confirmClicked(); }
            });
            btnRow.add(cancelBtn);
            btnRow.add(confirmBtn);
            add(msgRow, BorderLayout.NORTH);
            add(btnRow, BorderLayout.CENTER);
            setBorder(new EmptyBorder(theme().getSpaceSm(), theme().getSpaceMd(), theme().getSpaceSm(), theme().getSpaceMd()));
        }

        @Override protected void selfCheck() {}

        /** 首选尺寸 = BorderLayout 聚合 + 最小宽 180（Element popconfirm 紧凑形态）。 */
        @Override public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(Math.max(d.width, 280), d.height);
        }

        /** 自定义绘制：overlaySurface 底圆角矩形（light 0xFFFFFF；dark 0x262727 与窗口底分层）
         *  + borderBase 边框（与 AstPopover.CardPanel 同款）。 */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            int r = theme().getRadiusBase() * 2;
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1.5f, getHeight() - 1.5f, r, r);
            g2.setColor(theme().getOverlaySurface());
            g2.fill(rect);
            g2.setColor(theme().getBorderBase());
            g2.setStroke(new BasicStroke(1f));
            g2.draw(rect);
            // 消息文字对比度（AA）：textPrimary vs overlaySurface（双主题由 selfCheck 显式断言，此处兜底）
            // B3：assertContrast 移至 selfCheck（paint 期不再逐帧计算对比度）
            g2.dispose();
        }
    }

    /**
     * 断言自检（spec §6）：IAE 家族 / 默认语义 / EDT 实窗三路径回调计数（确认 / 取消 /
     * 外部点击不触发）/ 触发件真实点击 toggle / 卡片布局与双主题绘制对比度。
     */
    @Override
    protected void selfCheck() {
        // ---- 1) IAE 家族 ----
        boolean threw = false;
        try { new AstPopconfirm((JComponent) null, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null invoker must throw"; threw = false;
        try { new AstPopconfirm(new JButton("x"), null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null message must throw"; threw = false;
        try { AstPopconfirm.wrap(null, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "wrap null invoker must throw"; threw = false;
        AstPopconfirm pc0 = new AstPopconfirm(new JButton("x"), "m");
        try { pc0.setMessage(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setMessage null must throw"; threw = false;
        try { pc0.setConfirmType(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setConfirmType null must throw"; threw = false;
        try { pc0.setDirection(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setDirection null must throw";

        // ---- 2) 默认语义 ----
        assert pc0.getConfirmType() == AstButton.Type.PRIMARY : "确认钮默认 PRIMARY";
        assert pc0.getDirection() == AnimatedPopup.Direction.ABOVE : "默认方位 ABOVE";
        assert "m".equals(pc0.getMessage());
        assert pc0.getConfirmText().equals(AstMessages.get("popconfirm.confirm")) : "确认文案默认走 i18n";
        assert pc0.getCancelText().equals(AstMessages.get("popconfirm.cancel")) : "取消文案默认走 i18n";
        pc0.setConfirmText("好的");
        assert "好的".equals(pc0.getConfirmText()) : "覆盖文案生效";
        pc0.setConfirmText(null);
        assert pc0.getConfirmText().equals(AstMessages.get("popconfirm.confirm")) : "null 覆盖回落 i18n";

        // ---- 3) EDT 实窗：确认 / 取消 / 外部点击三路径 + 触发件 toggle ----
        final int[] confirmed = {0};
        final int[] cancelled = {0};
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstPopconfirm SC"); jf.setSize(800, 600); jf.setVisible(true);
                    try {
                        AstButton del = new AstButton("删除", AstButton.Type.DANGER, false);
                        final AstPopconfirm pc = new AstPopconfirm(del, "确认删除该工单？");
                        pc.setConfirmType(AstButton.Type.DANGER);
                        pc.setOnConfirm(new Runnable() { public void run() { confirmed[0]++; } });
                        pc.setOnCancel(new Runnable() { public void run() { cancelled[0]++; } });
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(pc); jf.validate();

                        // 打开：弹层挂 layeredPane、卡片按首选尺寸完整布局（+2×阴影外扩口径，Popover 同款）
                        pc.showPopconfirm();
                        assert pc.isOpen() : "showPopconfirm 应打开";
                        final JLayeredPane lp = jf.getLayeredPane();
                        AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                            public boolean getAsBoolean() {
                                for (int i = 0; i < lp.getComponentCount(); i++) {
                                    Component c = lp.getComponent(i);
                                    if (c instanceof AnimatedPopup && c.getWidth() > 0) return true;
                                }
                                return false;
                            }
                        }, 2000, "popup mounted & sized on layeredPane");
                        AnimatedPopup found = null;
                        for (int i = 0; i < lp.getComponentCount(); i++) {
                            Component c = lp.getComponent(i);
                            if (c instanceof AnimatedPopup) { found = (AnimatedPopup) c; break; }
                        }
                        assert found != null : "popup 已挂载到 layered pane";
                        int shadowPad = AnimatedPopup.shadowPad();
                        Container cardShown = (Container) ((Container) found.getComponent(0)).getComponent(0);
                        Dimension cardPref = cardShown.getPreferredSize();
                        assert found.getWidth() == cardPref.width + 2 * shadowPad
                                && found.getHeight() == cardPref.height + 2 * shadowPad
                                : "弹层尺寸应为 卡片首选 + 2×阴影外扩，实际=" + found.getWidth() + "x" + found.getHeight()
                                  + " 期望=" + (cardPref.width + 2 * shadowPad) + "x" + (cardPref.height + 2 * shadowPad);
                        assert pc.confirmBtn != null && pc.cancelBtn != null : "卡片应含两颗按钮";
                        assert cardShown.getWidth() >= 180 : "卡片最小宽 180，实际=" + cardShown.getWidth();

                        // 路径①：确认——回调 1 次、取消 0 次、关闭
                        pc.confirmBtn.doClick();
                        assert confirmed[0] == 1 && cancelled[0] == 0 : "确认路径只触发 onConfirm";
                        assert !pc.isOpen() : "确认后应关闭";

                        // 路径②：取消——回调各 1 次、关闭
                        pc.showPopconfirm();
                        assert pc.isOpen() && pc.cancelBtn != null : "重开重建卡片";
                        pc.cancelBtn.doClick();
                        assert cancelled[0] == 1 && confirmed[0] == 1 : "取消路径只触发 onCancel";
                        assert !pc.isOpen() : "取消后应关闭";

                        // 路径③：弹层外真实鼠标点击（postEvent 经 EQ 派发，AnimatedPopup 全局 AWT 监听收口）
                        // ——只关闭、不触发任何回调。合成事件必须用 9 参构造器显式给 button：
                        // 8 参构造 getButton()=NOBUTTON，经 LightweightDispatcher.isMouseGrab
                        // → getMaskForButton(0) 直接抛 IAE（自检实测，项目合成事件既定口径）。
                        pc.showPopconfirm();
                        assert pc.isOpen();
                        Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                                new MouseEvent(jf, MouseEvent.MOUSE_PRESSED,
                                        System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                                        2, 2, 1, false, MouseEvent.BUTTON1));
                        AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                            public boolean getAsBoolean() { return !pc.isOpen(); }
                        }, 2000, "outside click dismisses popup");
                        assert confirmed[0] == 1 && cancelled[0] == 1
                                : "外部点击关闭不得触发任何回调，confirm=" + confirmed[0] + " cancel=" + cancelled[0];

                        // 触发件真实点击 toggle：按下+释放（AstButton 点击路径）
                        pc.showPopconfirm();
                        assert pc.isOpen();
                        del.dispatchEvent(new MouseEvent(del, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                                del.getWidth() / 2, del.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
                        del.dispatchEvent(new MouseEvent(del, MouseEvent.MOUSE_RELEASED,
                                System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                                del.getWidth() / 2, del.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
                        assert !pc.isOpen() : "触发件再点应关闭（toggle），且不触发回调";
                        assert confirmed[0] == 1 && cancelled[0] == 1 : "toggle 关闭不触发回调";
                    } finally {
                        jf.dispose();
                    }
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- 4) 离屏双主题绘制：卡片底 = overlaySurface（不透明）+ 消息文字 AA 断言 ----
        String savedTheme = theme().getName();
        final Throwable[] paintErr = {null};
        try {
            for (final String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(theme().getTextPrimary(), theme().getOverlaySurface(),
                        "AstPopconfirm message (" + tn + ")");
                AstPopconfirm holder = new AstPopconfirm(new JButton("x"), "确认删除该工单？");
                ConfirmCard card = new ConfirmCard(holder);
                card.setSize(card.getPreferredSize());
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                        Math.max(1, card.getWidth()), Math.max(1, card.getHeight()),
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try { card.paint(gg); } finally { gg.dispose(); }
                int px = img.getRGB(6, 6);   // 左上圆角内侧避让边框取底色
                int a = (px >>> 24) & 0xFF;
                assert a > 200 : tn + " 卡片绘制不透明 alpha=" + a;
                Color expect = theme().getOverlaySurface();
                int drift = Math.abs(((px >> 16) & 0xFF) - expect.getRed())
                        + Math.abs(((px >> 8) & 0xFF) - expect.getGreen())
                        + Math.abs((px & 0xFF) - expect.getBlue());
                assert drift <= 6 : tn + " 卡片底应为 overlaySurface，px=" + Integer.toHexString(px);
            }
        } catch (Throwable t) { paintErr[0] = t; }
        try {
            if (!savedTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
            }
        } catch (Throwable ignore) { }
        if (paintErr[0] != null) throw new RuntimeException(paintErr[0]);
        assert savedTheme.equals(theme().getName()) : "selfCheck 后主题现场应恢复";

        // ---- W14-T6：虚拟锚 showPopconfirm(anchor, area)（与 Popover 统一 SPI）----
        final Throwable[] pcErr = {null};
        final JFrame[] pcFrame = {null};
        final AstPopconfirm[] pcHolder = {null};
        final JLabel[] pcAnchor = {null};
        final int[] pcConfirmed = {0};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame f = new JFrame("AstPopconfirm T6 SC");
                    f.setSize(800, 600);
                    f.getContentPane().setLayout(null);
                    f.setVisible(true);
                    JLabel anchor = new JLabel("行内锚点");
                    anchor.setBounds(300, 260, 100, 30);
                    f.getContentPane().add(anchor);
                    pcFrame[0] = f; pcAnchor[0] = anchor;
                    // 锚保持独立入窗（Popconfirm 构造器会把 invoker 收编进自身——虚拟锚场景
                    // 本组件本体不入布局，正是该 SPI 的适用形态）：用自建触发钮形态构造
                    AstPopconfirm pc = new AstPopconfirm("确认删除该行？", "删除");
                    pcHolder[0] = pc;   // pc 组件本体不入窗：虚拟锚路径弹层锚定 area 而非 pc 自身
                    pc.setOnConfirm(new Runnable() { public void run() { pcConfirmed[0]++; } });
                    // 默认 ABOVE：弹层内容底缘 = area 顶缘 − MARGIN(8)（PopupPositioner 既有口径）
                    pc.showPopconfirm(anchor, new Rectangle(0, 0, 100, 30));
                    assert pc.isOpen() : "虚拟锚 showPopconfirm 应打开";
                    final JLayeredPane lp = f.getLayeredPane();
                    AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                        public boolean getAsBoolean() {
                            for (int i = 0; i < lp.getComponentCount(); i++) {
                                Component c = lp.getComponent(i);
                                if (c instanceof AnimatedPopup && c.getWidth() > 0) return true;
                            }
                            return false;
                        }
                    }, 3000, "虚拟锚弹层挂载且定界");
                    AnimatedPopup found = null;
                    for (int i = 0; i < lp.getComponentCount(); i++) {
                        Component c = lp.getComponent(i);
                        if (c instanceof AnimatedPopup) { found = (AnimatedPopup) c; break; }
                    }
                    assert found != null : "虚拟锚路径弹层应挂载 layeredPane";
                    Point areaTopLeft = new Point(0, 0);
                    SwingUtilities.convertPointToScreen(areaTopLeft, anchor);
                    // ABOVE 结构钉（避免与阴影外扩/MARGIN 实现常量像素耦合）：
                    // ① 弹层整体在 area 上方；② 间距 ≤ MARGIN(8)+2×阴影外扩；③ 与 area 水平居中对齐
                    int areaTopScreen = areaTopLeft.y;
                    int popupBottomScreen = found.getLocationOnScreen().y + found.getHeight();
                    assert popupBottomScreen < areaTopScreen : "虚拟锚 ABOVE: 弹层整体应在 area 上方, bottom="
                            + popupBottomScreen + " areaTop=" + areaTopScreen;
                    int gap = areaTopScreen - popupBottomScreen;
                    assert gap <= 8 + 2 * AnimatedPopup.shadowPad()
                            : "虚拟锚 ABOVE: 间距应= MARGIN+阴影口径上界, got " + gap;
                    int areaCx = areaTopLeft.x + 50;   // area 宽 100 中心
                    int popupCx = found.getLocationOnScreen().x + found.getWidth() / 2;
                    // 容差 = 阴影外扩：坐标模式 show() 对 positioner 落点整体 −SP（库内既有口径）
                    assert Math.abs(popupCx - areaCx) <= AnimatedPopup.shadowPad()
                            : "虚拟锚 ABOVE: 弹层应与 area 水平居中对齐, popupCx=" + popupCx + " areaCx=" + areaCx;
                    // 虚拟锚弹层内卡片照常工作（确认路径）
                    assert pc.confirmBtn != null : "虚拟锚弹层应装配确认卡";
                    pc.confirmBtn.doClick();
                    assert !pc.isOpen() && pcConfirmed[0] == 1 : "虚拟锚弹层确认路径照常";
                } catch (Throwable t) { pcErr[0] = t; }
            }});
        } catch (Throwable t) { pcErr[0] = t; }
        boolean pcVae = false;
        try { pcHolder[0].showPopconfirm(null, new Rectangle(0, 0, 1, 1)); } catch (IllegalArgumentException iae) { pcVae = true; }
        assert pcVae : "虚拟锚 null anchor 应 IAE";
        pcVae = false;
        try { pcHolder[0].showPopconfirm(pcAnchor[0], null); } catch (IllegalArgumentException iae) { pcVae = true; }
        assert pcVae : "虚拟锚 null area 应 IAE";
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (pcFrame[0] != null) pcFrame[0].dispose();   // 失败路径也先拆窗（防自检 JVM 挂死）
            }});
        } catch (Throwable ignore) { }
        if (pcErr[0] != null) throw new RuntimeException(pcErr[0]);

        System.out.println("AstPopconfirm self-check OK");
    }

    /**
     * 自检入口：执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        new AstPopconfirm(new JButton("t"), "m").selfCheck();
    }
}
