package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.GlassPane;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstAbstractComponent;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedList;
import java.util.Queue;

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
    /** 用户点击"确定"按钮的返回码。 */
    public static final int RESULT_OK = 1;
    /** 用户点击"取消"按钮或关闭对话框的返回码。 */
    public static final int RESULT_CANCEL = 2;
    private static final String GP_KEY = AstDialog.class.getName() + ".gp";
    private static final String CARD_KEY = AstDialog.class.getName() + ".card";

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
        show(owner, title, "确定", "取消", body, cb);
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
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (title == null) throw new IllegalArgumentException("title must not be null");
        if (okText == null) throw new IllegalArgumentException("okText must not be null");
        if (!(owner instanceof RootPaneContainer)) throw new IllegalArgumentException("owner must be a RootPaneContainer (JFrame/JDialog/...)");
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() {
                show(owner, title, okText, cancelText, body, cb);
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
        final JComponent card = makeCard(title, okText, cancelText, body, cb, new Runnable() { public void run() {
            // Called once card fade exits; remove from glass pane + deactivate modal glass
            gp.setActive(false);
            gp.remove(cardHolder[0]);
            rpc.getRootPane().putClientProperty(CARD_KEY, null);
            gp.repaint();
        }});
        cardHolder[0] = card;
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
        // Trigger fade-in of card by starting its cardAnimator via public startFadeIn method
        DialogCardPanel dcp = (DialogCardPanel) card;
        dcp.startFadeIn();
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
        return new DialogCardPanel(title, okText, cancelText, body, cb, onClosed);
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
        /** 标题栏（含关闭件）：提升为字段以便主题切换时联动显隐 mac 交通灯 / 关闭 ×。 */
        private JPanel titleBar;
        /** 非 mac 关闭件（标题栏右侧 ×）。mac 模式下不可见。 */
        private AstCloseButton closeX;
        /** mac 交通灯：RED=关闭（走既有关闭路径），YELLOW/GREEN 默认隐藏。非 mac 模式下不可见。 */
        private MacTrafficLights lights;
        /** 当前头部模式：true = mac 交通灯，false = 右侧关闭 ×。 */
        private boolean macHeader;

        @Override
        protected void initComponent() {
            super.initComponent();
            anim.register("fade", theme().getAnimBase(), Easing::easeOut);
        }

        /**
         * 主题切换联动：切换 mac / 非 mac 头部模式（交通灯 vs 关闭 ×），
         * 其余绘制差异交给既有主题重绘路径。
         */
        @Override
        protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme, org.swelement.core.theme.Theme newTheme) {
            super.onThemeUpdated(oldTheme, newTheme);
            boolean mac = newTheme.isMacStyle();
            if (mac != macHeader) {
                macHeader = mac;
                applyHeaderMode();
                revalidate();
            }
        }

        /** 按当前 macHeader 模式设置两个关闭件的可见性（不可见者不绘制、不命中）。 */
        private void applyHeaderMode() {
            if (closeX != null) closeX.setVisible(!macHeader);
            if (lights != null) lights.setVisible(macHeader);
            if (titleBar != null) titleBar.repaint();
        }

        @Override
        protected void selfCheck() {
            assertCardContrast();
        }

        /** 自检辅助：断言当前主题下标题/正文文字与卡片底（fillBlank token）对比度达标。 */
        void assertCardContrast() {
            assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstDialog title on card bg");
            assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstDialog body on card bg");
        }

        /**
         * 构造对话框卡片面板。
         *
         * @param title     标题文字
         * @param okText    确定按钮文字
         * @param cancelText 取消按钮文字，可为 null
         * @param body      内容区组件，传 null 则使用空面板
         * @param cb        结果回调
         * @param onClosed  卡片关闭动画完成后的回调
         */
        DialogCardPanel(final String title, final String okText, final String cancelText, JComponent body, final ResultCallback cb, final Runnable onClosed) {
            this.title = title;
            this.okText = okText;
            this.cancelText = cancelText;
            this.body = body == null ? new JPanel() : body;
            this.resultCallback = cb;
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
            setBorder(new EmptyBorder(0, 0, 0, 0));
            // Title: NORTH, height 48, bold 16, separator 1px at bottom, left padding 24, right padding 24
            final AstCloseButton closeX = new AstCloseButton(20);
            closeX.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { finish(RESULT_CANCEL); }});
            // mac 交通灯：RED=关闭（走既有关闭路径），YELLOW/GREEN 默认隐藏（可配）。
            final MacTrafficLights lights = new MacTrafficLights();
            lights.setLampAction(MacTrafficLights.Lamp.RED, new Runnable() { public void run() { finish(RESULT_CANCEL); }});
            lights.setLampVisible(MacTrafficLights.Lamp.YELLOW, false);
            lights.setLampVisible(MacTrafficLights.Lamp.GREEN, false);
            final JPanel titleBar = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = createGraphics(g);
                    // Paint the 48px top section of the card background (rounded corners handled by outer card)
                    // 卡片底走主题 token：light 下 fillBlank=白色（逐像素不变），mac-dark 下为 #282828
                    g2.setColor(theme().getFillBlank());
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    g2.setColor(theme().getBorderBase());
                    g2.drawLine(0, getHeight()-1, getWidth(), getHeight()-1);
                    g2.setColor(theme().getTextPrimary());
                    assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstDialog title");
                    g2.setFont(theme().getFontLarge().deriveFont(Font.BOLD));
                    FontMetrics fm = g2.getFontMetrics();
                    int baseY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(title, theme().getSpaceGroup(), baseY);
                    g2.dispose();
                }
                @Override public Dimension getPreferredSize() { return new Dimension(480, 48); }
                @Override public Dimension getMinimumSize() { return new Dimension(200, 48); }
                @Override public boolean isOptimizedDrawingEnabled() { return false; }
                @Override public void doLayout() {
                    super.doLayout();
                    closeX.setBounds(getWidth() - 16 - 20, (getHeight() - 20) / 2, 20, 20);
                    // 交通灯与非 mac 关闭 × 同位替换（右缘对齐 × 槽位，垂直居中）
                    Dimension ld = lights.getPreferredSize();
                    lights.setBounds(getWidth() - 16 - ld.width, (getHeight() - ld.height) / 2, ld.width, ld.height);
                }
            };
            titleBar.setOpaque(false);
            titleBar.setLayout(null); // closeX/lights 绝对定位
            titleBar.add(closeX);
            titleBar.add(lights);
            // 头部字段提升 + 初始模式按当前主题：mac → 交通灯，非 mac → 右侧关闭 ×
            this.titleBar = titleBar;
            this.closeX = closeX;
            this.lights = lights;
            macHeader = theme().isMacStyle();
            applyHeaderMode();
            add(titleBar, BorderLayout.NORTH);

            // Body: CENTER, padding 24 top/bottom, 24 left/right
            final JPanel bodyWrap = new JPanel(new BorderLayout());
            int pad = theme().getSpaceGroup(); // 语义 group → lg=24，与 AstDrawer 同源
            bodyWrap.setBorder(new EmptyBorder(pad, pad, pad, pad));
            bodyWrap.setOpaque(false);
            bodyWrap.add(this.body, BorderLayout.CENTER);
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
            AstButton okBtn = new AstButton(okText, AstButton.PRIMARY, false);
            okBtn.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { finish(RESULT_OK); }});
            boolean hasCancel = cancelText != null && cancelText.length() > 0;
            if (hasCancel) {
                AstButton cancelBtn = new AstButton(cancelText, AstButton.DEFAULT, false);
                cancelBtn.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { finish(RESULT_CANCEL); }});
                footer.add(cancelBtn);
            }
            footer.add(okBtn);
            add(footer, BorderLayout.SOUTH);
        }

        /**
         * 用户点击按钮后触发：调用结果回调，然后启动淡出动画并执行清理。
         *
         * @param resultCode 结果码（RESULT_OK 或 RESULT_CANCEL）
         */
        private void finish(int resultCode) {
            if (resultCallback != null) {
                try { resultCallback.onResult(resultCode); } catch (Throwable ignore) { /* swallow — never leak up to dialog internals */ }
            }
            startFadeOut(new Runnable() { public void run() {
                if (onClosed != null) {
                    try { onClosed.run(); } catch (Throwable ignore) {}
                }
            }});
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
            // 卡片底走主题 token：light 下 fillBlank=白色（逐像素不变），mac-dark 下为 #282828
            Color fillBlank = theme().getFillBlank();
            Color cardBg = new Color(fillBlank.getRed(), fillBlank.getGreen(), fillBlank.getBlue(), a);
            Color borderBase = theme().getBorderBase();
            Color borderC = new Color(borderBase.getRed(), borderBase.getGreen(), borderBase.getBlue(), a);
            assertContrast(theme().getTextRegular(), fillBlank, "AstDialog body on card bg");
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
     * 在组件树中递归查找第一个 {@link MacTrafficLights} 实例（自检用）。
     *
     * @param c 根容器
     * @return 匹配的组件，未找到返回 null
     */
    private static MacTrafficLights findMacLights(Container c) {
        if (c == null) return null;
        Queue<Container> q = new LinkedList<Container>(); q.add(c);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof MacTrafficLights) return (MacTrafficLights) ch;
                if (ch instanceof Container) q.add((Container) ch);
            }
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

        final Throwable[] err = {null};
        final int[] res = {0};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("Dialog self-check"); jf.setSize(800, 600); jf.setVisible(true);
            JPanel body = new JPanel(new BorderLayout());
            JLabel info = new JLabel("<html>内容区<br>多行文字信息<br>第三行</html>", JLabel.CENTER);
            info.setFont(ThemeManager.getCurrent().getFontSmall()); info.setForeground(ThemeManager.getCurrent().getTextRegular());
            body.add(info, BorderLayout.CENTER);
            AstDialog.show(jf, "对话框标题", "保存", "取消", body, new AstDialog.ResultCallback() {
                public void onResult(int resultCode) { res[0] = resultCode; }
            });
            try { Thread.sleep(260); } catch (InterruptedException ignore) {}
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
            // 非 mac：交通灯组件可挂载（为主题切换联动预留）但必须不可见
            MacTrafficLights lights0 = findMacLights((Container) card);
            assert lights0 == null || !lights0.isVisible() : "非 mac 下交通灯不得显示";
            clickComponent(cancel);
            try { Thread.sleep(300); } catch (InterruptedException ignore) {}
            assert res[0] == RESULT_CANCEL : "canceled → result should be RESULT_CANCEL="+RESULT_CANCEL+" actual="+res[0];

            // Second call: default overload — default OK/Cancel buttons with "确定"/"取消" label
            AstDialog.show(jf, "T2", body, new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
            try { Thread.sleep(260); } catch (InterruptedException ignore) {}
            gp = jf.getGlassPane(); c = (Container) gp;
            card = firstPanelChild(c);
            Component ok2 = findChildByText((Container) card, "确定");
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
            clickComponent(closeX2);
            try { Thread.sleep(300); } catch (InterruptedException ignore) {}
            assert res[0] == RESULT_CANCEL : "× click should cancel, actual=" + res[0];
            // 第三次：重新打开验证 ok 按钮仍正常
            AstDialog.show(jf, "T3", body, new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
            try { Thread.sleep(260); } catch (InterruptedException ignore) {}
            card = firstPanelChild((Container) jf.getGlassPane());
            Component ok3 = findChildByText((Container) card, "确定");
            clickComponent(ok3);
            try { Thread.sleep(300); } catch (InterruptedException ignore) {}
            assert res[0] == RESULT_OK : "OK still works after × cancel, actual=" + res[0];
            jf.dispose();
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- mac 分支（element-mac）：标题栏交通灯接入既有关闭路径 + 主题切换联动 ----
        final String savedTheme = ThemeManager.getCurrent().getName();
        final Throwable[] merr = {null};
        final int[] mres = {0};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame mjf = new JFrame("Dialog mac self-check"); mjf.setSize(800, 600); mjf.setVisible(true);
            JPanel mbody = new JPanel();
            try {
                // 以非 mac 主题建卡：交通灯应已挂载但不可见
                AstDialog.show(mjf, "联动-非mac", "确定", "取消", mbody, new ResultCallback() {
                    public void onResult(int resultCode) { mres[0] = resultCode; }});
                try { Thread.sleep(260); } catch (InterruptedException ignore) {}
                DialogCardPanel card1 = (DialogCardPanel) firstPanelChild((Container) mjf.getGlassPane());
                final MacTrafficLights lights1 = findMacLights(card1);
                assert lights1 != null : "交通灯组件应已挂载（非 mac 下隐藏）";
                assert !lights1.isVisible() : "非 mac 下交通灯应不可见";

                // 切 mac：已打开卡片应联动切换为交通灯
                ThemeManager.setCurrent("element-mac");
                try { Thread.sleep(120); } catch (InterruptedException ignore) {}
                assert lights1.isVisible() : "切 mac 后交通灯应可见";
                assert lights1.isLampVisible(MacTrafficLights.Lamp.RED) : "RED 灯应可见";
                assert !lights1.isLampVisible(MacTrafficLights.Lamp.YELLOW)
                        && !lights1.isLampVisible(MacTrafficLights.Lamp.GREEN)
                        : "YELLOW/GREEN 默认隐藏";

                // RED 灯按下 → 走既有关闭路径（RESULT_CANCEL + 关闭动画）
                lights1.dispatchEvent(new MouseEvent(lights1, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK, 6, 6, 1, false, MouseEvent.BUTTON1));
                try { Thread.sleep(400); } catch (InterruptedException ignore) {}
                assert mres[0] == RESULT_CANCEL : "RED 灯应触发关闭, actual=" + mres[0];

                // mac 下新建卡片：交通灯直接可见；切回原主题后联动隐藏
                AstDialog.show(mjf, "联动-mac", "确定", null, mbody, new ResultCallback() {
                    public void onResult(int resultCode) { mres[0] = resultCode; }});
                try { Thread.sleep(260); } catch (InterruptedException ignore) {}
                DialogCardPanel card2 = (DialogCardPanel) firstPanelChild((Container) mjf.getGlassPane());
                final MacTrafficLights lights2 = findMacLights(card2);
                assert lights2 != null && lights2.isVisible() : "mac 下新建卡片应有可见交通灯";
                ThemeManager.setCurrent(savedTheme);
                try { Thread.sleep(120); } catch (InterruptedException ignore) {}
                assert !lights2.isVisible() : "切回非 mac 后交通灯应隐藏";
                mjf.dispose();
            } catch (Throwable t) {
                try { mjf.dispose(); } catch (Throwable ignore) {}
                merr[0] = t;
            }
        }}); } catch (Throwable t) { merr[0] = t; }
        if (merr[0] != null) {
            // 兜底：无论自检成败都恢复原主题
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (!savedTheme.equals(ThemeManager.getCurrent().getName())) ThemeManager.setCurrent(savedTheme);
            }}); } catch (Throwable ignore) { }
            throw new RuntimeException(merr[0]);
        }

        // ---- mac-dark 分支（回归：卡片底/标题/正文曾硬编码白色，深色主题下白字白底不可见）----
        // 修复后卡片底 = theme().getFillBlank()（mac-dark #282828）、文字 = textPrimary/Regular：
        // 断言当前主题 token 对比度达标，并离屏绘制采样卡片中心像素 == fillBlank。
        final String savedDarkTheme = ThemeManager.getCurrent().getName();
        final Throwable[] derr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                ThemeManager.setCurrent("element-mac-dark");
                JPanel dbody = new JPanel();
                dbody.setOpaque(false);
                JComponent dcard = AstDialog.makeCard("深色标题", "确定", "取消", dbody, null, null);
                ((DialogCardPanel) dcard).setCardAlpha(1f);
                dcard.setSize(dcard.getPreferredSize());
                // 对比度断言（mac-dark：文字 token 对 fillBlank 卡片底）
                ((DialogCardPanel) dcard).assertCardContrast();
                // 离屏绘制（同时触发 paint 路径内的 assertContrast）并采样：卡片中心应为深色 fillBlank
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                        dcard.getWidth(), dcard.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try { dcard.paint(gg); } finally { gg.dispose(); }
                Color fb = ThemeManager.getCurrent().getFillBlank();
                int px = img.getRGB(dcard.getWidth() / 2, dcard.getHeight() / 2);
                int dSample = Math.abs(((px >> 16) & 0xFF) - fb.getRed())
                        + Math.abs(((px >> 8) & 0xFF) - fb.getGreen())
                        + Math.abs((px & 0xFF) - fb.getBlue());
                assert ((px >>> 24) & 0xFF) > 200 : "dark card bg painted, alpha=" + ((px >>> 24) & 0xFF);
                assert dSample <= 6 : "dark card bg should equal fillBlank, px=" + px + " fillBlank=" + fb.getRGB();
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
