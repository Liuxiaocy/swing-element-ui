package org.swelement.ui;

import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;

/**
 * 页面容器组件 — 提供标准的页头、侧边栏、主内容区、页脚布局。
 * 支持水平（侧边栏在左/右）和垂直（侧边栏在上）两种布局方向。
 *
 * 用法：
 *   AstContainer c = new AstContainer(AstContainer.HORIZONTAL);
 *   c.setHeader(myHeader);
 *   c.setAside(mySidebar);
 *   c.setMain(myContent);
 *   c.setFooter(myFooter);
 *
 * 设计要点：
 *  - 页头高度固定 64px，页脚高度固定 48px，侧边栏宽度固定 220px（水平模式）
 *  - 各区域自动设置边框和背景色，与主题保持一致
 *  - 使用 BorderLayout 组合各区域，主内容区自动填充剩余空间
 */
public class AstContainer extends AstContainerComponent {
    /** 垂直布局方向（侧边栏在上方）。 */
    public static final int VERTICAL = 0;
    /**
     * 水平布局方向（侧边栏在左侧）。
     */
    public static final int HORIZONTAL = 1;
    /**
     * 页头固定高度（像素）。
     */
    public static final int HEADER_H = 64;
    /**
     * 侧边栏固定宽度（像素）。
     */
    public static final int ASIDE_W = 220;
    /**
     * 页脚固定高度（像素）。
     */
    public static final int FOOTER_H = 48;

    private final int direction;
    private JComponent header, aside, mainComp, footer;
    private final JPanel north, south, west, center;
    private final JPanel centerStack;

    /**
     * 构造页面容器。
     *
     * @param direction 布局方向，{@link #VERTICAL} 或 {@link #HORIZONTAL}
     */
    public AstContainer(int direction) {
        this.direction = direction;
        setBackground(theme().getFillBlank());
        north = new JPanel(new BorderLayout()); north.setOpaque(false);
        south = new JPanel(new BorderLayout()); south.setOpaque(false);
        west  = new JPanel(new BorderLayout()); west.setOpaque(false);
        center = new JPanel(new BorderLayout()); center.setOpaque(false);
        centerStack = new JPanel(new BorderLayout()); centerStack.setOpaque(false);
        super.setLayout(new BorderLayout());
        super.add(north, BorderLayout.NORTH);
        super.add(south, BorderLayout.SOUTH);
        super.add(centerStack, BorderLayout.CENTER);
        if (direction == HORIZONTAL) {
            centerStack.add(west,   BorderLayout.WEST);
            centerStack.add(center, BorderLayout.CENTER);
        } else {
            centerStack.add(west,   BorderLayout.NORTH);
            centerStack.add(center, BorderLayout.CENTER);
        }
    }

    /**
     * 设置页头组件。会自动设置高度、边框和背景色。
     *
     * @param h 页头组件，不能为 null
     * @throws IllegalArgumentException 如果 h 为 null
     */
    public void setHeader(JComponent h) {
        if (h == null) throw new IllegalArgumentException("header must not be null");
        if (header != null) north.remove(header);
        header = h;
        h.setBorder(new MatteBorder(0, 0, 1, 0, theme().getBorderBase()));
        h.setPreferredSize(new Dimension(h.getPreferredSize().width, HEADER_H));
        if (h.getBackground() == null || theme().getFillBlank().equals(h.getBackground()) || Color.WHITE.equals(h.getBackground())) {
            h.setBackground(theme().getFillBase());
        }
        if (h.isOpaque() == false) h.setOpaque(true);
        north.add(h, BorderLayout.CENTER);
        revalidate();
    }

    /**
     * 设置侧边栏组件。会自动设置宽度/高度、边框和背景色。
     * 水平模式下宽度为 {@link #ASIDE_W}，垂直模式下高度至少 40px。
     *
     * @param a 侧边栏组件，不能为 null
     * @throws IllegalArgumentException 如果 a 为 null
     */
    public void setAside(JComponent a) {
        if (a == null) throw new IllegalArgumentException("aside must not be null");
        if (aside != null) west.remove(aside);
        aside = a;
        if (direction == HORIZONTAL) {
            a.setPreferredSize(new Dimension(ASIDE_W, Math.max(a.getPreferredSize().height, 400)));
            a.setBorder(new MatteBorder(0, 0, 0, 1, theme().getBorderBase()));
        } else {
            a.setPreferredSize(new Dimension(Math.max(a.getPreferredSize().width, 400), 40));
            a.setBorder(new MatteBorder(0, 0, 1, 0, theme().getBorderBase()));
        }
        if (a.isOpaque() == false) a.setOpaque(true);
        if (a.getBackground() == null || theme().getFillBlank().equals(a.getBackground()) || Color.WHITE.equals(a.getBackground())) {
            a.setBackground(theme().getFillBase());
        }
        west.add(a, BorderLayout.CENTER);
        revalidate();
    }

    /**
     * 设置主内容区组件。会自动设置内边距：四边统一 {@code getSpaceElement()}=16
     * （评审批 D 间距项：原上下 16/左右 20 混用，与 AstCard 统一 16 的决策矛盾）。
     *
     * @param m 主内容组件，不能为 null
     * @throws IllegalArgumentException 如果 m 为 null
     */
    public void setMain(JComponent m) {
        if (m == null) throw new IllegalArgumentException("main must not be null");
        if (mainComp != null) center.remove(mainComp);
        mainComp = m;
        int pad = theme().getSpaceElement();
        m.setBorder(new EmptyBorder(pad, pad, pad, pad));
        center.add(m, BorderLayout.CENTER);
        revalidate();
    }

    /**
     * 设置页脚组件。会自动设置高度、边框和背景色。
     *
     * @param f 页脚组件，不能为 null
     * @throws IllegalArgumentException 如果 f 为 null
     */
    public void setFooter(JComponent f) {
        if (f == null) throw new IllegalArgumentException("footer must not be null");
        if (footer != null) south.remove(footer);
        footer = f;
        f.setPreferredSize(new Dimension(f.getPreferredSize().width, FOOTER_H));
        if (f.isOpaque() == false) f.setOpaque(true);
        if (f.getBackground() == null || theme().getFillBlank().equals(f.getBackground()) || Color.WHITE.equals(f.getBackground())) {
            f.setBackground(theme().getFillBase());
        }
        f.setBorder(new MatteBorder(1, 0, 0, 0, theme().getBorderBase()));
        south.add(f, BorderLayout.CENTER);
        revalidate();
    }

    /**
     * 获取当前布局方向。
     *
     * @return {@link #VERTICAL} 或 {@link #HORIZONTAL}
     */
    public int getDirection() { return direction; }

    /**
     * 自检方法：验证容器的布局方向、各区域尺寸、组件层级关系等功能。
     */
    @Override
    protected void selfCheck() {
        final AstContainer c = this;
        final JPanel h = new JPanel(); h.setBackground(Color.white);
        final JPanel a = new JPanel(); a.setBackground(Color.white);
        final JPanel m = new JPanel(); m.setBackground(Color.white);
        final JPanel f = new JPanel(); f.setBackground(Color.white);
        c.setHeader(h); c.setAside(a); c.setMain(m); c.setFooter(f);
        final int[] dims = new int[4];
        final boolean[] err = {false};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame jf = new JFrame();
                jf.setContentPane(c);
                jf.setSize(900, 600);
                jf.pack();
                dims[0] = h.getHeight();
                dims[1] = a.getWidth();
                dims[2] = f.getHeight();
                dims[3] = c.getComponentCount();
                jf.dispose();
            }});
        } catch (Exception e) { err[0] = true; }
        assert !err[0] : "EDT invokeAndWait failed";
        assert dims[0] == HEADER_H : "header height, got "+dims[0]+" expected "+HEADER_H;
        assert dims[1] == ASIDE_W : "aside width, got "+dims[1]+" expected "+ASIDE_W;
        assert dims[2] == FOOTER_H : "footer height, got "+dims[2]+" expected "+FOOTER_H;
        assert dims[3] == 3 : "top-level should have 3 regions (north/south/centerStack)";

        // 主内容区内边距四边统一 getSpaceElement()（评审批 D：间距 token 化，不再 16/20 混用）
        java.awt.Insets mi = m.getInsets();
        int pad = theme().getSpaceElement();
        assert mi.top == pad && mi.left == pad && mi.bottom == pad && mi.right == pad
                : "main 内边距应四边统一 " + pad + ", got " + mi;

        final boolean[] vertOk = {false};
        final int[] vertHeights = new int[2];
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstContainer cv = new AstContainer(VERTICAL);
                JPanel hv = new JPanel(); hv.setBackground(Color.white);
                JPanel av = new JPanel(); av.setBackground(Color.WHITE);
                JPanel mv = new JPanel(); mv.setBackground(Color.WHITE);
                JPanel fv = new JPanel(); fv.setBackground(Color.WHITE);
                cv.setHeader(hv); cv.setAside(av); cv.setMain(mv); cv.setFooter(fv);
                JFrame jfv = new JFrame();
                jfv.setContentPane(cv);
                jfv.setSize(900, 600);
                jfv.pack();
                vertHeights[0] = hv.getHeight();
                vertHeights[1] = av.getHeight();
                vertOk[0] = (cv.isAncestorOf(hv) && cv.isAncestorOf(av) && cv.isAncestorOf(mv) && cv.isAncestorOf(fv));
                jfv.dispose();
                assert cv.getDirection() == VERTICAL : "direction";
            }});
        } catch (Exception e) { err[0] = true; }
        assert !err[0] : "EDT invokeAndWait failed for VERTICAL";
        assert vertOk[0] : "VERTICAL: header+aside+main+footer must ALL be descendants of AstContainer (header was orphaned by overlap bug)";
        assert vertHeights[0] == HEADER_H : "VERTICAL header height, got "+vertHeights[0];
        assert vertHeights[1] >= 40 : "VERTICAL aside height >= 40, got "+vertHeights[1];
        System.out.println("AstContainer self-check OK");
    }
    /**
     * 程序入口：运行自检方法。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstContainer(HORIZONTAL).selfCheck();
    }
}
