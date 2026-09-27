package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.PopupPositioner;
import org.swelement.framework.AstAbstractComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.HashMap;
import java.util.IdentityHashMap;

/**
 * Tooltip 提示。通过 attach 静态方法为 JComponent 绑定文本和方向/主题。
 * 共享全局单例 AnimatedPopup（避免每次 hover 创建新 HeavyWeight Window）。
 * 用法：
 *   AstTooltip.attach(btn, "点此保存");
 *   AstTooltip.attach(btn, "编辑内容", AnimatedPopup.Direction.RIGHT, AstTooltip.Effect.LIGHT);
 *   AstTooltip.detach(btn);
 */
public class AstTooltip {

    /**
     * Tooltip 显示主题效果枚举。
     * <ul>
     *   <li>DARK — 深色背景（#303133）+ 白色文字，适用于大多数场景</li>
     *   <li>LIGHT — 白色背景 + 主题主色文字 + 边框，适用于浅色容器内的 Tooltip</li>
     * </ul>
     */
    public enum Effect { DARK, LIGHT }

    private static final HashMap<JComponent, Attached> attached = new HashMap<JComponent, Attached>();
    private static final IdentityHashMap<JComponent, MouseAdapter> mouseAdapters = new IdentityHashMap<JComponent, MouseAdapter>();
    private static final IdentityHashMap<JComponent, Timer> pendingTimers = new IdentityHashMap<JComponent, Timer>();
    /**
     * 气泡内边距：上下 8px / 左右 16px。
     * 间距 S3/R1：左右 12→16 = getSpaceMd() 尺码档；上下 6→8 = getSpaceSm() 尺码档
     * （文字↔边框慷慨化；静态常量直取）。文本不得贴气泡边（bug 回归：显示框与文本高度一样）。
     */
    private static final int PAD_X = 16, PAD_Y = 8;
    private static final AnimatedPopup sharedPopup;
    private static final AstAbstractComponent balloon;
    private static String currentText;
    private static Effect currentEffect;
    private static JComponent currentInvoker;

    static {
        sharedPopup = new AnimatedPopup();
        balloon = new AstAbstractComponent() {
            @Override protected void selfCheck() {}
            @Override public boolean isOptimizedDrawingEnabled() { return false; }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = createGraphics(g);
                Effect eff = currentEffect;
                Color bg; Color fg; Color borderC;
                if (eff == Effect.DARK) {
                    bg = new Color(0x30, 0x31, 0x33, 0xFF);
                    fg = Color.WHITE;
                    borderC = null;
                } else {
                    // plain 气泡底 = 主题 overlaySurface（浮层表面：light 0xFFFFFF=浅色 fillBlank
                    // 零视觉变化；dark 0x262727 提亮一级，不再白底浅字且与窗口底分层）
                    bg = theme().getOverlaySurface();
                    fg = theme().getTextPrimary();
                    borderC = theme().getBorderBase();
                }
                assertContrast(fg, bg, "AstTooltip balloon text");
                // S-6 圆角语义统一：浮层档 arc=直径语义 radiusBase*2（半径 4px，与 Dialog/Popover 一致）
                int r = theme().getRadiusBase() * 2;
                RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth()-1.5f, getHeight()-1.5f, r, r);
                g2.setColor(bg); g2.fill(rect);
                if (borderC != null) {
                    g2.setColor(borderC);
                    g2.setStroke(new BasicStroke(1f));
                    g2.draw(rect);
                }
                // Centered single-line text at x=PAD_X, y=height/2 baseline
                g2.setColor(fg);
                g2.setFont(theme().getFontSmall()); // S-9：tooltip 为辅助信息 → small 档 14
                FontMetrics fm = g2.getFontMetrics();
                int baseY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                String t = currentText == null ? "" : currentText;
                if (fm.stringWidth(t) > getWidth() - 2 * PAD_X) {
                    // ellipsize
                    String ellipsis = "\u2026";
                    int ellW = fm.stringWidth(ellipsis);
                    while (t.length() > 0 && fm.stringWidth(t) + ellW > getWidth() - 2 * PAD_X) {
                        t = t.substring(0, t.length() - 1);
                    }
                    t = t + ellipsis;
                }
                g2.drawString(t, PAD_X, baseY);
                g2.dispose();
            }
            @Override public Dimension getPreferredSize() {
                Font f = theme().getFontSmall(); // S-9：与绘制同字体度量
                FontMetrics fm = getFontMetrics(f);
                int w = 2 * PAD_X + fm.stringWidth(currentText == null ? "" : currentText);
                int h = fm.getHeight() + 2 * PAD_Y;
                w = Math.min(320, Math.max(48, w));
                return new Dimension(w, h);
            }
            @Override public Dimension getMinimumSize() { return getPreferredSize(); }
        };
        sharedPopup.getContent().setLayout(new BorderLayout());
        sharedPopup.getContent().add(balloon, BorderLayout.CENTER);
        AnimatedPopup.registerGlobal(sharedPopup, AnimatedPopup.PopupLayer.TOOL);
    }

    /** 私有构造：工具类，禁止实例化。 */
    private AstTooltip() {}

    /**
     * 为指定的 JComponent 绑定 Tooltip 提示。
     * 使用默认方向（下方）和深色主题。
     *
     * @param target 要绑定 Tooltip 的组件，不能为 null
     * @param text   Tooltip 显示的文本内容，不能为 null
     * @throws IllegalArgumentException 如果 target 或 text 为 null
     */
    public static void attach(JComponent target, String text) {
        attach(target, text, AnimatedPopup.Direction.BELOW, Effect.DARK);
    }

    /**
     * 为指定的 JComponent 绑定 Tooltip 提示。
     * 使用指定方向和默认深色主题。
     *
     * @param target 要绑定 Tooltip 的组件，不能为 null
     * @param text   Tooltip 显示的文本内容，不能为 null
     * @param dir    Tooltip 弹出的方向，不能为 null
     * @throws IllegalArgumentException 如果 target、text 或 dir 为 null
     */
    public static void attach(JComponent target, String text, AnimatedPopup.Direction dir) {
        attach(target, text, dir, Effect.DARK);
    }

    /**
     * 为指定的 JComponent 绑定 Tooltip 提示。
     * 鼠标悬停时通过 300ms 延迟后显示弹出层（评审批 D 200→300），使用共享全局单例 AnimatedPopup 避免频繁创建 HeavyWeight Window。
     * 如果目标组件已绑定过 Tooltip，会先自动 detach 再重新绑定。
     *
     * @param target   要绑定 Tooltip 的组件，不能为 null
     * @param text     Tooltip 显示的文本内容，不能为 null
     * @param dir      Tooltip 弹出的方向，不能为 null
     * @param effect   Tooltip 的主题效果（DARK 深色 / LIGHT 浅色），不能为 null
     * @throws IllegalArgumentException 如果任意参数为 null
     */
    public static void attach(JComponent target, String text, AnimatedPopup.Direction dir, Effect effect) {
        if (target == null) throw new IllegalArgumentException("target JComponent must not be null");
        if (text == null) throw new IllegalArgumentException("tooltip text must not be null");
        if (dir == null) throw new IllegalArgumentException("direction must not be null");
        if (effect == null) throw new IllegalArgumentException("effect must not be null");
        // Detach any previous for this target first
        detach(target);
        attached.put(target, new Attached(text, dir, effect));
        MouseAdapter ma = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                scheduleShow(target);
            }
            @Override public void mouseExited(MouseEvent e) {
                cancelPendingAndHide(target);
            }
            @Override public void mousePressed(MouseEvent e) {
                cancelPendingAndHide(target);
            }
        };
        target.addMouseListener(ma);
        mouseAdapters.put(target, ma);
    }

    /**
     * 解除目标组件上之前绑定的 Tooltip。
     * 停止待触发的显示定时器、移除鼠标监听器、隐藏弹出的 Tooltip。
     *
     * @param target 要解绑 Tooltip 的组件，不能为 null
     * @throws IllegalArgumentException 如果 target 为 null
     */
    public static void detach(JComponent target) {
        if (target == null) throw new IllegalArgumentException("target JComponent must not be null");
        MouseAdapter ma = mouseAdapters.remove(target);
        if (ma != null) target.removeMouseListener(ma);
        Timer t = pendingTimers.remove(target);
        if (t != null) t.stop();
        attached.remove(target);
        if (currentInvoker == target) {
            sharedPopup.hideWithAnimation(null);
            currentInvoker = null;
        }
    }

    /** 内部类：保存 Tooltip 绑定信息。 */
    private static final class Attached {
        final String text;
        final AnimatedPopup.Direction dir;
        final Effect effect;
        Attached(String t, AnimatedPopup.Direction d, Effect e) { text=t; dir=d; effect=e; }
    }

    /** 显示延迟（ms）：评审批 D 200→300，与 AstRichTooltipManager（500ms）统一到 300-500 区间下限。 */
    static final int SHOW_DELAY_MS = 300;

    /** 延迟指定时间后显示 Tooltip 弹出层。 */
    private static void scheduleShow(final JComponent target) {
        cancelPendingTimer(target);
        Timer tm = new Timer(SHOW_DELAY_MS, null); // 评审批 D：200→300（与 RichTooltip 统一 300-500）
        tm.setRepeats(false);
        final Attached at = attached.get(target);
        if (at == null) return;
        tm.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) {
            pendingTimers.remove(target);
            showPopupFor(target, at);
        }});
        pendingTimers.put(target, tm);
        tm.start();
    }

    /** 取消待触发的显示定时器。 */
    private static void cancelPendingTimer(JComponent target) {
        Timer old = pendingTimers.remove(target);
        if (old != null) old.stop();
    }

    /** 取消待触发定时器并立即隐藏当前目标组件的弹出层。 */
    private static void cancelPendingAndHide(JComponent target) {
        cancelPendingTimer(target);
        if (currentInvoker == target) {
            sharedPopup.hideWithAnimation(null);
            currentInvoker = null;
        }
    }

    /** 为目标组件和绑定信息实际显示弹出层。 */
    private static void showPopupFor(JComponent target, Attached at) {
        if (!target.isShowing()) return;
        currentInvoker = target;
        currentText = at.text;
        currentEffect = at.effect;
        // 注意：不得对 sharedPopup 调 setPreferredSize(balloon 首选尺寸) ——
        // AnimatedPopup.show 把弹层首选尺寸当作含 2×阴影外扩(8px)的总 bounds 使用，
        // 显式设置会把 balloon 每边压缩 8px（实测文本高 18px 时 balloon 只剩 15px，
        // 垂直留白 -3px，文本被裁、气泡框和文字一样高）。
        // 正确做法：不设置，弹层总尺寸由布局自动累加
        // （balloon 首选尺寸 fm.height+12 × 文本宽+24 + 2×阴影外扩），
        // 气泡实际留白即 getPreferredSize 里的 6px 上下 / 12px 左右。
        balloon.setSize(balloon.getPreferredSize());
        sharedPopup.show(target, at.dir);
    }

    /** 递归遍历容器子组件，按类名包含的片段查找匹配组件，返回第 idx 个匹配项。用于测试场景。 */
    private static Component findChildByName(Container c, String namePart, int idx) {
        if (c == null) return null;
        java.util.ArrayList<Component> out = new java.util.ArrayList<Component>();
        java.util.Queue<Container> q = new java.util.LinkedList<Container>(); q.add(c);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch.getClass().getName().contains(namePart)) out.add(ch);
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return idx < out.size() ? out.get(idx) : null;
    }

    /** 自检方法：校验参数校验逻辑、EDT 下 Tooltip 显示/隐藏流程、DARK/LIGHT 主题渲染等。 */
    static void selfCheck() {
        boolean threw = false;
        try { AstTooltip.attach(null, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null target must throw IAE"; threw = false;
        try { AstTooltip.attach(new JLabel(), null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null text must throw IAE"; threw = false;
        try { AstTooltip.attach(new JLabel(), "x", null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null dir must throw IAE"; threw = false;
        try { AstTooltip.attach(new JLabel(), "x", AnimatedPopup.Direction.ABOVE, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null effect must throw IAE";
        try { AstTooltip.detach(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw;

        final Throwable[] err = {null};
        final JFrame[] jfHolder = {null};
        final JButton[] btnHolder = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                jfHolder[0] = new JFrame("Tooltip self-check");
                jfHolder[0].setSize(800, 600);
                jfHolder[0].setVisible(true);
                JButton b = new JButton("HOVER ME");
                b.setBounds(200, 200, 120, 36);
                jfHolder[0].getContentPane().setLayout(null);
                jfHolder[0].getContentPane().add(b);
                btnHolder[0] = b;
                AstTooltip.attach(b, "Hi tooltip!", AnimatedPopup.Direction.BELOW, AstTooltip.Effect.DARK);
                b.dispatchEvent(new MouseEvent(b, MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(), 0, 2, 2, 0, false));
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // 评审批 D：显示延迟 200→300 —— 等待必须覆盖新延迟（原 260ms < 300ms，弹层未加即断言失败）
        try { Thread.sleep(SHOW_DELAY_MS + 150); } catch (InterruptedException ignore) {}

        final boolean[] foundHolder = {false};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                JLayeredPane lp = jfHolder[0].getLayeredPane();
                AnimatedPopup shown = null;
                for (int i = 0; i < lp.getComponentCount(); i++) {
                    Component c = lp.getComponent(i);
                    if (c instanceof AnimatedPopup) { foundHolder[0] = true; shown = (AnimatedPopup) c; break; }
                }
                assert foundHolder[0] : "tooltip popup not added after show delay";
                // --- 回归：气泡留白不被阴影外扩吞掉（bug：显示框与文本高度一样）---
                // 弹层总尺寸 = balloon 首选尺寸 + 2×阴影外扩；balloon 按首选尺寸完整布局，
                // 内边距（上下 6 / 左右 12）原样保留。
                int shadowPad = AnimatedPopup.shadowPad();
                assert shown.getHeight() == balloon.getPreferredSize().height + 2 * shadowPad
                        : "弹层高应为 balloon 首选高 + 2×阴影外扩，实际=" + shown.getHeight()
                          + " 期望=" + (balloon.getPreferredSize().height + 2 * shadowPad);
                assert balloon.getHeight() == balloon.getPreferredSize().height
                        : "balloon 应按首选高完整布局（留白不得被压缩），实际=" + balloon.getHeight()
                          + " 首选=" + balloon.getPreferredSize().height;
                JButton b = btnHolder[0];
                b.dispatchEvent(new MouseEvent(b, MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, 2, 2, 0, false));
                AstTooltip.detach(b);
                currentText = "DARK effect 对比度测试"; currentEffect = Effect.DARK;
                balloon.setSize(balloon.getPreferredSize());
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(Math.max(1, balloon.getWidth()), Math.max(1, balloon.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try { balloon.paint(gg); } finally { gg.dispose(); }
                int darkPx = img.getRGB(10, Math.max(1, balloon.getHeight()/2));
                int darkAlpha = (darkPx >>> 24) & 0xFF;
                assert darkAlpha > 120 : "dark balloon painted; alpha="+darkAlpha;
                currentText = "LIGHT effect 对比度测试"; currentEffect = Effect.LIGHT;
                balloon.setSize(balloon.getPreferredSize());
                img = new java.awt.image.BufferedImage(Math.max(1, balloon.getWidth()), Math.max(1, balloon.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                gg = img.createGraphics();
                try { balloon.paint(gg); } finally { gg.dispose(); }
                int lightPx = img.getRGB(10, Math.max(1, balloon.getHeight()/2));
                int lightAlpha = (lightPx >>> 24) & 0xFF;
                assert lightAlpha > 120 : "light balloon painted; alpha="+lightAlpha;

                // --- 暗色分层：plain 气泡底 overlaySurface 化后，深色主题下气泡底应为 overlaySurface ---
                // （= 0x262727 提亮一级，与窗口底 fillBlank 0x141414 分层；离屏采样验证 → finally 恢复主题）
                String savedTipTheme = org.swelement.core.theme.ThemeManager.getCurrent().getName();
                try {
                    for (final String dark : new String[]{"element-dark"}) {
                        org.swelement.core.theme.ThemeManager.setCurrent(dark);
                        Color dfb = org.swelement.core.theme.ThemeManager.getCurrent().getOverlaySurface();
                        currentText = "plain 气泡 dark 回归"; currentEffect = Effect.LIGHT;
                        balloon.setSize(balloon.getPreferredSize());
                        java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                                Math.max(1, balloon.getWidth()), Math.max(1, balloon.getHeight()),
                                java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D dgg = dimg.createGraphics();
                        try { balloon.paint(dgg); } finally { dgg.dispose(); }
                        int dpx = dimg.getRGB(10, Math.max(1, balloon.getHeight()/2));
                        int dSample = Math.abs(((dpx >> 16) & 0xFF) - dfb.getRed())
                                + Math.abs(((dpx >> 8) & 0xFF) - dfb.getGreen())
                                + Math.abs((dpx & 0xFF) - dfb.getBlue());
                        assert dSample <= 6 : dark + " plain 气泡底应为 overlaySurface, px=" + dpx;
                    }
                } finally {
                    if (!savedTipTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                        org.swelement.core.theme.ThemeManager.setCurrent(savedTipTheme);
                    }
                }

                // --- 回归（像素级）：文本上下留白 ≈ PAD_Y(8px)，不得与气泡边齐平 ---
                currentText = "Ag"; currentEffect = Effect.DARK;
                Dimension bp = balloon.getPreferredSize();
                balloon.setSize(bp);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        bp.width, bp.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D bg2 = bi.createGraphics();
                try { balloon.paint(bg2); } finally { bg2.dispose(); }
                int top = -1, bot = -1;
                for (int y = 0; y < bp.height; y++) {
                    boolean textRow = false;
                    for (int x = 0; x < bp.width; x++) {
                        int p = bi.getRGB(x, y);
                        if (((p >> 16) & 0xFF) > 200 && ((p >> 8) & 0xFF) > 200 && (p & 0xFF) > 200) { textRow = true; break; }
                    }
                    if (textRow) { if (top < 0) top = y; bot = y; }
                }
                assert top >= PAD_Y - 1 && bp.height - 1 - bot >= PAD_Y - 1
                        : "气泡文本上下留白应≈8px（bug 回归：显示框与文本高度一样）：top=" + top
                          + " bottom=" + (bp.height - 1 - bot) + " h=" + bp.height;
                currentText = "Hi tooltip!";

                } finally {
                    // 收尾：强制收起共享弹层（会停掉 openAnim/closeAnim 与待触发的 185ms 隐藏定时器）。
                    // 否则这些 Swing Timer 会让 AWT 事件线程一直存活（非 daemon），自检 JVM 无法退出，
                    // 在批量自检里表现为超时挂死（rc=124）。收尾放 finally：上面任何断言失败也必须
                    // dispose，否则可见窗口同样挂住 JVM（AstCollapse 同款教训）。
                    sharedPopup.setVisible(false);
                    assert sharedPopup.getParent() == null : "shared popup must be detached after self-check";
                    if (jfHolder[0] != null) jfHolder[0].dispose();
                }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstTooltip self-check OK");
    }
    public static void main(String[] args) { selfCheck(); }
}
