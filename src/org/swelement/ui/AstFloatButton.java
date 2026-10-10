package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstInteractiveComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * 悬浮按钮（批四十六，AntD FloatButton 对齐）——悬浮于内容之上的圆形快捷动作钮：
 * 40px 圆形底（primary 填充）+ 白色图标（{@link AstIcon} 复用），hover 微放大 +
 * 影深动画；固定于宿主容器的角位（默认右下，四角可配）。回到顶部 / 快捷报工 /
 * 新建工单等全局动作。
 * <p>
 * <b>形态</b>：非模态锚定件——加入任意容器后按 {@link #setCorner(Corner)} 与边距
 * 独立定位（Absolute 布局由宿主承担：本件只负责画与交互，不劫持宿主布局——V1
 * 申报：以 {@code getPreferredSize()} 40×40 参与宿主布局，角位吸附需要宿主给
 * Absolute 定位或 JLayer 层；demo 给出右下角定位实例）。
 * <p>
 * <b>视觉</b>：圆底 primary（hover 派生加亮）+ 图标白（对 primary 的对比度经
 * {@code ElementTheme.ensureContrast} 既有口径保证——图标为字形非文本）；hover
 * 放大 1.0→1.08 + 影深（animBase 通道，全局禁用直落终值）。
 * <p>
 * 用法：
 * <pre>
 *   AstFloatButton top = new AstFloatButton(AstIcon.Type.CARET_UP, "回到顶部");
 *   top.addActionListener(e -&gt; scrollPane.getVerticalScrollBar().setValue(0));
 *   layeredPane.add(top, Integer.valueOf(100));   // 悬浮层
 * </pre>
 * <p>
 * V1 边界：单钮（无成组 FloatGroup / 气泡菜单展开——V2）；无拖拽换位；无
 * tooltip 悬浮卡（title 提示走原生 tooltip）。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstFloatButton extends AstInteractiveComponent {

    /** 角位。 */
    public enum Corner { BOTTOM_RIGHT, BOTTOM_LEFT, TOP_RIGHT, TOP_LEFT }

    /** 直径（px）。 */
    private static final int D = 40;
    /** 图标型。 */
    private AstIcon.Type icon;
    /** 原生 tooltip。 */
    private final String tooltip;
    /** 角位（视觉语义申报——定位归宿主）。 */
    private Corner corner = Corner.BOTTOM_RIGHT;
    /** 监听器。 */
    private final List<ActionListener> listeners = new ArrayList<ActionListener>();
    /** hover 缩放进度（0..1）。 */
    private float hoverT;

    /**
     * 构造悬浮钮。
     *
     * @param icon    图标型，null 抛 IllegalArgumentException
     * @param tooltip 原生 tooltip（可 null）
     */
    public AstFloatButton(AstIcon.Type icon, String tooltip) {
        if (icon == null) throw new IllegalArgumentException("icon must not be null");
        this.icon = icon;
        this.tooltip = tooltip;
        if (tooltip != null && !tooltip.trim().isEmpty()) setToolTipText(tooltip);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        anim.register("hover", theme().getAnimBase(), Easing::easeOut);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                anim.goTo("hover", 1f);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                anim.goTo("hover", 0f);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                fireClicked();
            }
        });
    }

    // ==================== 属性 API ====================

    /**
     * 换图标。
     *
     * @param i 图标型，null 抛 IllegalArgumentException
     */
    public void setIcon(AstIcon.Type i) {
        if (i == null) throw new IllegalArgumentException("icon must not be null");
        if (i == icon) return;
        this.icon = i;
        repaint();
    }

    /** @return 图标型 */
    public AstIcon.Type getIcon() { return icon; }

    /** @return tooltip（构造入参，可能 null） */
    public String getTooltip() { return tooltip; }

    /**
     * 角位（视觉语义；实际定位由宿主布局承担）。
     *
     * @param c 角位，null 抛 IllegalArgumentException
     */
    public void setCorner(Corner c) {
        if (c == null) throw new IllegalArgumentException("corner must not be null");
        if (c == corner) return;
        this.corner = c;
        repaint();
    }

    /** @return 角位 */
    public Corner getCorner() { return corner; }

    /**
     * 注册点击监听（幂等去重）。
     *
     * @param l 监听器，null 抛 IllegalArgumentException
     */
    public void addActionListener(ActionListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        if (!listeners.contains(l)) listeners.add(l);
    }

    /**
     * 注销监听。
     *
     * @param l 监听器
     */
    public void removeActionListener(ActionListener l) {
        listeners.remove(l);
    }

    /** 点击触发（监听器快照遍历）。 */
    private void fireClicked() {
        for (ActionListener l : new ArrayList<ActionListener>(listeners)) {
            l.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "click"));
        }
    }

    /** M3-14：惰性 AccessibleJComponent + 语义名 = tooltip。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() { };
            accessibleContext.setAccessibleName(tooltip != null ? tooltip : icon.name());
        }
        return accessibleContext;
    }

    // ==================== 尺寸与绘制 ====================

    /** 首选尺寸：40×40 方。 */
    @Override
    public Dimension getPreferredSize() { return new Dimension(D, D); }

    /** 绘制：圆形 primary 底（hover 加亮 + 放大 + 影）+ 白色图标。 */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            hoverT = anim.getProgress("hover");
            float scale = 1f + 0.08f * hoverT;
            int d = Math.round(D * scale);
            int off = (D - d) / 2;
            // 影（hover 加深）
            g2.setColor(new Color(0, 0, 0, Math.round(40 + 50 * hoverT)));
            g2.fillOval(off + 2, off + 3, d, d);
            // 圆底：primary → hover 加亮（RGB 各向白拉 12%×hoverT）
            Color base = theme().getPrimary();
            Color fill = new Color(
                    lerp(base.getRed(), 255, 0.12f * hoverT),
                    lerp(base.getGreen(), 255, 0.12f * hoverT),
                    lerp(base.getBlue(), 255, 0.12f * hoverT));
            g2.setColor(fill);
            g2.fillOval(off, off, d, d);
            // 图标白（对 primary 对比度走 ElementTheme 既有口径——图标非文字）
            g2.setColor(Color.WHITE);
            AstIcon.paintIcon(g2, icon, Color.WHITE, d - 12, 0f);
        } finally {
            g2.dispose();
        }
    }

    private static int lerp(int a, int b, float t) {
        return Math.round(a + (b - a) * t);
    }

    // ==================== 自检 ====================

    /**
     * 自检（批四十六）：构造/参数 IAE / 首选尺寸 / 角位语义 / 监听注册去重与注销 /
     * 点击触发 / tooltip 联动 / 双主题渲染烟雾（primary 圆底像素 + 白图标像素存在）。
     * EDT 岛。
     */
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstFloatButton self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① IAE 家族 ----
        threw = false;
        try { new AstFloatButton(null, "t"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 图标应 IAE";
        AstFloatButton fb = new AstFloatButton(AstIcon.Type.CARET_UP, "回到顶部");
        threw = false;
        try { fb.setIcon(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setIcon(null) 应 IAE";
        threw = false;
        try { fb.setCorner(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setCorner(null) 应 IAE";
        threw = false;
        try { fb.addActionListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 监听应 IAE";

        // ---- ② 基础属性 ----
        assert fb.getIcon() == AstIcon.Type.CARET_UP && "回到顶部".equals(fb.getTooltip()) : "基础访问器";
        assert fb.getPreferredSize().equals(new Dimension(40, 40)) : "首选 40×40";
        assert fb.getCorner() == Corner.BOTTOM_RIGHT : "默认右下";
        fb.setCorner(Corner.TOP_LEFT);
        assert fb.getCorner() == Corner.TOP_LEFT : "换角位";
        fb.setIcon(AstIcon.Type.PLUS);
        assert fb.getIcon() == AstIcon.Type.PLUS : "换图标";
        assert "回到顶部".equals(fb.getToolTipText()) : "原生 tooltip 联动";

        // ---- ③ 监听：注册去重 / 点击触发 / 注销 ----
        final int[] fired = {0};
        ActionListener l = new ActionListener() {
            public void actionPerformed(ActionEvent e) { fired[0]++; }
        };
        fb.addActionListener(l);
        fb.addActionListener(l);   // 重复注册幂等去重
        fb.fireClickedForTest();
        assert fired[0] == 1 : "注册去重后单次点击恰一次回调, got " + fired[0];
        fb.removeActionListener(l);
        fb.fireClickedForTest();
        assert fired[0] == 1 : "注销后不再回调";

        // ---- ④ 双主题渲染烟雾 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstFloatButton probe = new AstFloatButton(AstIcon.Type.CARET_UP, "top");
                probe.setSize(probe.getPreferredSize());
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        40, 44, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = bi.createGraphics();
                try { probe.paint(g); } finally { g.dispose(); }
                Color p = theme().getPrimary();
                int primaryPx = 0, whitePx = 0;
                for (int y = 0; y < 44; y++) {
                    for (int x = 0; x < 40; x++) {
                        int px = bi.getRGB(x, y);
                        if (Math.abs(((px >> 16) & 0xFF) - p.getRed()) < 14
                                && Math.abs(((px >> 8) & 0xFF) - p.getGreen()) < 14
                                && Math.abs((px & 0xFF) - p.getBlue()) < 14) primaryPx++;
                        if (((px >>> 24) & 0xFF) > 200
                                && ((px >> 16) & 0xFF) > 235
                                && ((px >> 8) & 0xFF) > 235
                                && ((px & 0xFF) > 235)) whitePx++;
                    }
                }
                assert primaryPx > 300 : tn + " primary 圆底像素, got " + primaryPx;
                assert whitePx > 20 : tn + " 白图标像素, got " + whitePx;
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "自检应恢复主题现场";
    }

    /** 自检辅助：直触点击（私有 fireClicked 的包私有桥）。 */
    void fireClickedForTest() { fireClicked(); }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstFloatButton host = new AstFloatButton(AstIcon.Type.CARET_UP, "自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含动画通道 + EDT 的重量级自检显式退出——库内既定口径
    }
}
