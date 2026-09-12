package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.PopupPositioner;
import org.swelement.core.ScreenLayer;
import org.swelement.framework.AstAbstractComponent;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * 全局消息 Toast（不拦截后台操作）。
 * 默认：顶部居中（TOP_CENTER），3s 自动关闭，淡出动画 + 下滑进入。
 *   AstMessage.show(frame, MessageType.SUCCESS, "保存成功");
 *   AstMessage.show(frame, MessageType.INFO, "自定义时长", 800);
 */
public class AstMessage {
    public enum MessageType { INFO, SUCCESS, WARNING, ERROR }

    /**
     * 同一条 Toast 的浮层 / 屏幕级宿主 / 自动关闭定时器。
     * <p>
     * <b>宿主是屏幕级 {@link ScreenLayer} 而不再是 owner 的 JLayeredPane</b> ——
     * 原先挂在 JLayeredPane 上会被 owner 窗口边界裁剪，表现为「面板不放大就看不到消息」。
     */
    static final class Toast {
        AnimatedPopup popup;
        ScreenLayer layer;
        Timer timer;
        Toast(AnimatedPopup p, ScreenLayer l) { popup = p; layer = l; }
    }

    // Track open toasts per owner → next Y position offset
    private static final IdentityHashMap<Window, List<Toast>> openPerOwner =
            new IdentityHashMap<Window, List<Toast>>();
    private static final int TOAST_OFFSET = 56; // vertical spacing per stacked toast
    private static final int DEFAULT_DURATION = 3000;

    public static void show(Window owner, MessageType type, String text) {
        show(owner, type, text, DEFAULT_DURATION);
    }

    public static void show(final Window owner, final MessageType type, final String text, int durationMs) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (type == null) throw new IllegalArgumentException("type must not be null");
        if (text == null) throw new IllegalArgumentException("text must not be null");
        if (durationMs <= 0) durationMs = DEFAULT_DURATION;
        if (durationMs < 500) durationMs = 500;
        if (!(owner instanceof RootPaneContainer)) throw new IllegalArgumentException("owner must be RootPaneContainer");
        if (!SwingUtilities.isEventDispatchThread()) {
            final int dur = durationMs;
            SwingUtilities.invokeLater(new Runnable() { public void run() { show(owner, type, text, dur); }});
            return;
        }
        final RootPaneContainer rpc = (RootPaneContainer) owner;
        final ToastCard card = new ToastCard(type, text);
        final AnimatedPopup popup = new AnimatedPopup();
        // Toast 靠计时器自行消失，不参与「外部点击关闭」，否则触发按钮的 MOUSE_PRESSED
        // 会立刻打掉刚弹出的 Toast（旧根因：多次点击只剩最后一个 Toast 且位置持续下移）。
        popup.setDismissOnOutsideClick(false);
        AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.TOOL);
        popup.getContent().setLayout(new BorderLayout());
        popup.getContent().add(card, BorderLayout.CENTER);
        popup.setPreferredSize(card.getPreferredSize());
        // Compute Y offset: existing open count × 56
        List<Toast> open = openPerOwner.get(owner);
        if (open == null) { open = new ArrayList<Toast>(); openPerOwner.put(owner, open); }
        final List<Toast> openList = open;
        purgeDisposed(openList);
        int idx = openList.size();
        // Positioning: 基于 owner 所在屏幕顶端居中，叠加 idx × TOAST_OFFSET
        // 阴影补偿：AnimatedPopup 自带 shadowPad 外扩边框，窗口须比卡片大 2×shadowPad()，
        // 卡片才以其完整 preferred size 渲染（与无阴影边框时逐像素一致）；
        // 定位以含阴影的窗口为基准，与 repositionUpward 使用的 layer.getSize() 保持一致。
        Rectangle screen = screenOf(owner);
        int pad = AnimatedPopup.shadowPad();
        Dimension winSize = new Dimension(card.getPreferredSize().width + 2 * pad,
                                          card.getPreferredSize().height + 2 * pad);
        PopupPositioner pp = new PopupPositioner(winSize, screen);
        Rectangle invokerBounds = new Rectangle(owner.getLocationOnScreen(), owner.getSize());
        PopupPositioner.Result r = pp.calc(invokerBounds, AnimatedPopup.Direction.TOP_CENTER);
        Point screenPt = new Point(r.location.x, r.location.y + idx * TOAST_OFFSET);
        final ScreenLayer layer = ScreenLayer.forOwner(owner);
        final Toast toast = new Toast(popup, layer);
        layer.setContent(popup, winSize.width, winSize.height);
        layer.setScreenLocation(screenPt.x, screenPt.y);   // 屏幕坐标：不再换算进 JLayeredPane
        layer.show();
        openList.add(toast);
        card.startIn();
        // Auto close timer
        Timer closeT = new Timer(durationMs, null);
        closeT.setRepeats(false);
        toast.timer = closeT;                              // 关闭时统一 stop，避免残留定时器拖住 AWT 线程
        final ActionListener doHide = new ActionListener() { public void actionPerformed(ActionEvent e) {
            closeT.stop();
            popup.hideWithAnimation(new Runnable() { public void run() {
                openList.remove(toast);
                try { toast.layer.dispose(); } catch (Throwable ignore) { }
                repositionUpward(owner, openList);
            }});
            // 兜底：hideWithAnimation 的回调在 180ms 关闭动画的 onComplete（或淡出被
            // 打断时的兜底路径）里执行，这里保证屏幕级窗口一定被释放，
            // 否则 AWT 事件线程（非 daemon）会让自检进程永不退出。
            if (popup.getParent() == null) { try { toast.layer.dispose(); } catch (Throwable ignore) { } }
        }};
        closeT.addActionListener(doHide);
        closeT.start();
    }

    /** 清掉已释放/宿主已关的陈旧条目，避免堆叠位置被它们占住。 */
    private static void purgeDisposed(List<Toast> list) {
        for (int i = list.size() - 1; i >= 0; i--) {
            Toast t = list.get(i);
            boolean dead = t.layer == null || t.layer.isDisposed();
            if (dead) {
                if (t.timer != null) { try { t.timer.stop(); } catch (Throwable ignore) { } }
                if (t.layer != null) { try { t.layer.dispose(); } catch (Throwable ignore) { } }
                list.remove(i);
            }
        }
    }

    /** 仅供自检：强制关闭并释放全部 Toast（否则屏幕级窗口会让 AWT 线程常驻）。 */
    static void disposeAllForTest() {
        for (List<Toast> list : openPerOwner.values()) {
            for (Toast t : list) {
                if (t.timer != null) { try { t.timer.stop(); } catch (Throwable ignore) { } }
                if (t.layer != null) { try { t.layer.dispose(); } catch (Throwable ignore) { } }
            }
            list.clear();
        }
        openPerOwner.clear();
    }

    /** 自检用：当前该 owner 上仍未释放的 Toast 数。 */
    static int openCount(Window owner) {
        List<Toast> l = openPerOwner.get(owner);
        return l == null ? 0 : l.size();
    }

    /** owner 所在屏幕边界（多显示器时定位在窗口所在屏，而非仅主屏）。 */
    private static Rectangle screenOf(Window owner) {
        GraphicsConfiguration gc = owner.getGraphicsConfiguration();
        if (gc != null) return gc.getBounds();
        return java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration().getBounds();
    }

    private static void repositionUpward(Window owner, List<Toast> open) {
        // For toast index i, its y should be (base TOP_CENTER y) + i*TOAST_OFFSET
        if (open.isEmpty()) return;
        if (owner == null || !owner.isShowing()) return;
        try {
            Rectangle screen = screenOf(owner);
            Dimension size = open.get(0).layer.getSize();
            int baseX = screen.x + screen.width / 2 - size.width / 2;
            int baseY = screen.y + 20;
            for (int i = 0; i < open.size(); i++) {
                Toast t = open.get(i);
                if (t.layer == null || t.layer.isDisposed()) continue;
                t.layer.setScreenLocation(baseX, baseY + i * TOAST_OFFSET);   // 屏幕坐标，不做换算
            }
        } catch (Throwable ignore) { }
    }

    // ---------- Internal ToastCard paint component ----------
    static final class ToastCard extends AstAbstractComponent {
        final MessageType type;
        final String text;

        @Override
        protected void initComponent() {
            super.initComponent();
            anim.register("in", 220, Easing::easeOut);
        }

        @Override
        protected void selfCheck() {}

        ToastCard(MessageType t, String s) {
            type = t; text = s;
        }
        void startIn() { anim.go("in", 0f, 1f); }

        void setInProgress(float v) { anim.setProgress("in", v); }
        float getInProgress() { return anim.getProgress("in"); }

        @Override public Dimension getPreferredSize() {
            Font f = theme().getFontBase().deriveFont(14f);
            FontMetrics fm = getFontMetrics(f);
            int textW = fm.stringWidth(text);
            int w = 32 + 12 + 8 + textW + 32; // icon 32x32 + 12 icon pad + 8 gap + textW + 32 right pad
            w = Math.max(280, Math.min(640, w));
            return new Dimension(w, 48);
        }
        @Override public Dimension getMinimumSize() { return new Dimension(280, 48); }

        @Override public boolean isOptimizedDrawingEnabled() { return false; }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            // Toast card: white bg with 8px corner; light 1px BORDER_BASE; left accent stripe of type color 4px wide
            int a = Math.min(255, Math.max(0, Math.round(255 * anim.getProgress("in"))));
            Color bg = new Color(0xFF, 0xFF, 0xFF, a);
            Color borderBase = theme().getBorderBase();
            Color border = new Color(borderBase.getRed(), borderBase.getGreen(), borderBase.getBlue(), a);
            assertContrast(theme().getTextPrimary(), Color.WHITE, "AstMessage toast text");
            int r = theme().getRadiusBase();
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth()-1.5f, getHeight()-1.5f, r, r);
            g2.setColor(bg); g2.fill(rect);
            g2.setColor(border); g2.setStroke(new BasicStroke(1f)); g2.draw(rect);
            // Left accent stripe 4px: type color, alpha = a
            Color accent = colorFor(type);
            Color accentA = new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), a);
            g2.setColor(accentA);
            g2.fillRect(0, 0, 4, getHeight());
            // AstBadge icon 24x24, left=16, vertical center
            int iconX = 20, iconY = (getHeight() - 24) / 2;
            Color iconBg = accentA;
            Color fg = pickTextColorForBg(accent);
            assertContrast(fg, accent, "AstMessage toast badge "+type);
            Ellipse2D circ = new Ellipse2D.Float(iconX, iconY, 24, 24);
            g2.setColor(iconBg); g2.fill(circ);
            String glyph = glyphFor(type);
            Font f = theme().getFontBase().deriveFont(Font.BOLD, 14f);
            g2.setFont(f);
            FontMetrics fm = g2.getFontMetrics(f);
            int gx = iconX + 12 - fm.stringWidth(glyph)/2;
            int gy = iconY + (24 - fm.getHeight())/2 + fm.getAscent();
            g2.setColor(new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), a));
            g2.drawString(glyph, gx, gy);
            // Text right of icon, at x = 20 + 24 + 8 = 52
            int tx = 52;
            Color textMain = theme().getTextPrimary();
            Color tc = new Color(textMain.getRed(), textMain.getGreen(), textMain.getBlue(), a);
            g2.setColor(tc);
            Font tf = theme().getFontBase().deriveFont(14f);
            g2.setFont(tf);
            FontMetrics tm = g2.getFontMetrics(tf);
            int ty = (getHeight() - tm.getHeight())/2 + tm.getAscent();
            String shown = text;
            int maxW = Math.max(20, getWidth() - tx - 20);
            if (tm.stringWidth(shown) > maxW) {
                String ell = "\u2026"; int ellW = tm.stringWidth(ell);
                while (shown.length() > 0 && tm.stringWidth(shown) + ellW > maxW) shown = shown.substring(0, shown.length()-1);
                shown = shown + ell;
            }
            g2.drawString(shown, tx, ty);
            g2.dispose();
        }

        Color colorFor(MessageType t) {
            switch (t) {
                case INFO: return theme().getPrimary();
                case SUCCESS: return theme().getSuccess();
                case WARNING: return theme().getWarning();
                case ERROR: return theme().getDanger();
            }
            return theme().getPrimary();
        }
        static String glyphFor(MessageType t) {
            switch (t) {
                case INFO: return "i";
                case SUCCESS: return "√";
                case WARNING: return "!";
                case ERROR: return "×";
            }
            return "i";
        }
    }

    static void selfCheck() {
        // Null guards
        boolean threw = false;
        try { AstMessage.show(null, MessageType.INFO, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw; threw = false;
        try { AstMessage.show(new JFrame(), null, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw; threw = false;
        try { AstMessage.show(new JFrame(), MessageType.INFO, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw; threw = false;
        try { AstMessage.show(new Window((Frame)null) { }, MessageType.INFO, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "non-RPC";

        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("AstMessage self-check OK (headless：跳过窗口定位断言)");
            return;
        }

        final Throwable[] err = {null};
        final boolean[] asserted = {false};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = null;
            try {
                jf = new JFrame("Toast SC");
                // 关键：面板刻意缩到很小 —— 用户报的场景「面板不放大就无法看到通知」
                jf.setSize(240, 160);
                jf.setLocation(80, 80);
                jf.setVisible(true);

                AstMessage.show(jf, MessageType.SUCCESS, "保存成功");
                try { Thread.sleep(320); } catch (InterruptedException ignore) {}

                // (1) 不得再挂进 owner 的 JLayeredPane —— 那里会被窗口边界裁剪
                JLayeredPane lp = jf.getLayeredPane();
                int inLp = 0;
                for (int i = 0; i < lp.getComponentCount(); i++) {
                    if (lp.getComponent(i) instanceof AnimatedPopup) inLp++;
                }
                assert inLp == 0 : "Toast 不得挂在 owner 的 JLayeredPane 上（会被边界裁剪），实际=" + inLp;

                List<Toast> list = openPerOwner.get(jf);
                assert list != null && list.size() == 1 : "应有 1 条 Toast，实际 " + (list == null ? 0 : list.size());
                Toast t0 = list.get(0);
                assert !t0.layer.isDisposed() : "屏幕层不应已释放";
                assert t0.layer.isShowing() : "屏幕层窗口应可见";

                // (2) 顶部居中，且**在**这个小 owner 之外可达的屏幕位置上（旧实现会被裁掉）
                Point loc = t0.layer.getScreenLocation();
                Dimension sz = t0.layer.getSize();
                Rectangle scr = screenOf(jf);
                int expectX = scr.x + scr.width / 2 - sz.width / 2;
                assert Math.abs(loc.x - expectX) <= 2 : "Toast 顶部居中 x 应为 " + expectX + "，实际 " + loc.x;
                assert loc.x < jf.getX() || loc.x + sz.width > jf.getX() + jf.getWidth()
                        : "Toast 水平方向应超出这个小 owner（否则等于被裁剪）：Toast=["
                          + loc.x + "," + (loc.x + sz.width) + "]，owner=["
                          + jf.getX() + "," + (jf.getX() + jf.getWidth()) + "]";

                // (3) 离屏绘制：强制完全显示态后采样背景不透明度
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                        sz.width, sz.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Rectangle oldB = t0.popup.getBounds();
                Container content = t0.popup.getContent();
                for (int ci = 0; ci < content.getComponentCount(); ci++) {
                    Component cc = content.getComponent(ci);
                    if (cc instanceof ToastCard) { ((ToastCard) cc).setInProgress(1f); }
                }
                Graphics2D gg = img.createGraphics();
                try {
                    t0.popup.setBounds(0, 0, sz.width, sz.height);
                    t0.popup.paint(gg);
                } finally { gg.dispose(); }
                t0.popup.setBounds(oldB);
                int a = (img.getRGB(40, Math.min(24, sz.height - 1)) >>> 24) & 0xFF;
                assert a >= 120 : "toast bg opaque enough; alpha=" + a;

                // (4) 第二条：堆叠偏移仍在屏幕上 > 40px
                AstMessage.show(jf, MessageType.INFO, "第二条信息", 800);
                try { Thread.sleep(320); } catch (InterruptedException ignore) {}
                assert openCount(jf) == 2 : "应有 2 条 Toast，实际 " + openCount(jf);
                Toast t1 = openPerOwner.get(jf).get(1);
                int diff = Math.abs(t1.layer.getScreenLocation().y - loc.y);
                assert diff >= 40 : "toasts y-offset by ≥40px; diff=" + diff;
                asserted[0] = true;
            } catch (Throwable t) { err[0] = t; }
            finally {
                disposeAllForTest();
                if (jf != null) { try { jf.dispose(); } catch (Throwable ignore) { } }
            }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        assert asserted[0] : "窗口相关断言未执行（不应发生）";
        disposeAllForTest();
        System.out.println("AstMessage self-check OK");
    }
    public static void main(String[] args) { selfCheck(); }
}
