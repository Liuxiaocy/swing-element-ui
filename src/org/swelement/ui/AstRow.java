package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 水平排列原语 —— 组件水平排布的规范容器（确定性律 3/4）。
 *
 * 用法：
 *   AstRow row = new AstRow();            // gap=SM(8)=语义 inline，垂直居中
 *   row.add(label); row.add(input);
 *   row.add(input, AstRow.FILL);          // 显式声明才吃剩余空间（多个 FILL 均分）
 *
 * 设计要点：
 *  - 手写 LayoutManager，不用 BoxLayout/FlowLayout：子项无需 setAlignmentX/setMaximumSize
 *    防御（BoxLayout 两大陷阱由组件内部消化——spec §6.1）
 *  - preferred = Σ子项宽 + gap×(n-1)，高 = 最高子项；minimum = preferred（永不压缩）
 *  - 无 FILL 时多余空间留尾部不分配；子项高度始终取各自 preferred（不纵向拉伸）
 *  - FILL 口径：仅在容器宽于行 preferred 时吃剩余空间（availW &gt; prefW 才分配 fillW）；
 *    容器小于 preferred 时 FILL 子项<b>不压缩</b>、行整体溢出容器——行是 inline 语义，
 *    溢出保内容完整优于硬塞（与 {@link AstColumn#FILL_WIDTH} 无条件压到容器宽的块级口径相反）
 */
public class AstRow extends AstContainerComponent {
    /** 垂直对齐方式。 */
    public enum VAlign { TOP, CENTER, BOTTOM }
    /** add(c, FILL)：子项声明吃剩余空间。 */
    public static final boolean FILL = true;

    /** 间距档位（默认 SM=8，即语义 inline 档）。 */
    private final Space gap;
    /** 垂直对齐（默认 CENTER：同档控件中心线共线，确定性律 2）。 */
    private final VAlign align;
    /** 显式声明 FILL 的子项。 */
    private final List<Component> fills = new ArrayList<Component>();

    /** 默认构造：gap=SM，垂直居中。 */
    public AstRow() { this(Space.SM, VAlign.CENTER); }

    /** 指定间距档位，垂直居中。 */
    public AstRow(Space gap) { this(gap, VAlign.CENTER); }

    /** 指定间距档位与垂直对齐。 */
    public AstRow(Space gap, VAlign align) {
        this.gap = gap;
        this.align = align;
        setLayout(new RowLayout());
    }

    /** 自然尺寸加入（清除该子项的 FILL 标记）。 */
    @Override public Component add(Component c) { fills.remove(c); return super.add(c); }

    /** 加入并声明是否 FILL。 */
    public Component add(Component c, boolean fill) {
        Component r = super.add(c);
        if (fill) { if (!fills.contains(c)) fills.add(c); } else { fills.remove(c); }
        return r;
    }

    @Override public void remove(Component c) { fills.remove(c); super.remove(c); }

    @Override public void removeAll() { fills.clear(); super.removeAll(); }

    @Override public Dimension getMinimumSize() { return getPreferredSize(); }

    private final class RowLayout implements LayoutManager {
        /**
         * LayoutManager 空实现（无操作）。
         */
        public void addLayoutComponent(String name, Component comp) { }
        /**
         * LayoutManager 空实现（无操作）。
         */
        public void removeLayoutComponent(Component comp) { }

        /**
         * 首选尺寸：宽 = 可见子项宽之和 + 间隙 ×（n−1）、高 = 最高可见子项，insets
         * 计入（容器带边框时真实参与）。
         *
         * @param parent 宿主容器
         * @return 首选尺寸
         */
        public Dimension preferredLayoutSize(Container parent) {
            int g = gap.resolve(theme());
            Insets in = parent.getInsets();
            int w = 0, h = 0, n = 0;
            for (Component c : parent.getComponents()) {
                if (!c.isVisible()) continue;
                Dimension p = c.getPreferredSize();
                w += p.width;
                h = Math.max(h, p.height);
                n++;
            }
            if (n > 1) w += g * (n - 1);
            // insets 计入首选（与 FlowLayout/BorderLayout 同责）：容器带边框时
            // 边框间距真实参与布局与尺寸（如 AstForm 按钮区的 GROUP 上边距）
            return new Dimension(w + in.left + in.right, h + in.top + in.bottom);
        }

        /**
         * 最小尺寸 = 首选尺寸（本布局不压缩）。
         *
         * @param parent 宿主容器
         * @return 首选尺寸
         */
        public Dimension minimumLayoutSize(Container parent) { return preferredLayoutSize(parent); }

        /**
         * 横向排布：可见子项自 insets 左向右按首选尺寸排列（间隙 = 主题 token），剩余
         * 宽度均分给 fill 子项，非 fill 子项按对齐方式纵向定位。
         */
        public void layoutContainer(Container parent) {
            Component[] cs = parent.getComponents();
            int g = gap.resolve(theme());
            Insets in = parent.getInsets();
            int prefW = 0, visible = 0, visibleFills = 0;
            for (Component c : cs) {
                if (!c.isVisible()) continue;
                prefW += c.getPreferredSize().width;
                visible++;
                if (fills.contains(c)) visibleFills++;
            }
            if (visible > 1) prefW += g * (visible - 1);
            int fillW = 0;
            int availW = parent.getWidth() - in.left - in.right;
            if (visibleFills > 0 && availW > prefW) {
                fillW = (availW - prefW) / visibleFills;
            }
            int x = in.left;
            int availH = parent.getHeight() - in.top - in.bottom;
            for (Component c : cs) {
                if (!c.isVisible()) continue;
                Dimension p = c.getPreferredSize();
                int cw = p.width + (fills.contains(c) ? fillW : 0);
                c.setBounds(x, in.top + alignY(availH, p.height), cw, p.height);
                x += cw + g;
            }
        }
    }

    /** 垂直对齐取 y（相对内容区顶）；子项高度恒为 preferred（不拉伸），容器过小时贴 0 不裁顶。 */
    private int alignY(int availH, int childH) {
        switch (align) {
            case TOP: return 0;
            case BOTTOM: return Math.max(0, availH - childH);
            default: return Math.max(0, (availH - childH) / 2);
        }
    }

    @Override protected void selfCheck() {
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                // —— 默认构造：gap=SM(8)、垂直居中、preferred 契约 ——
                AstRow row = new AstRow();
                AstButton b = new AstButton("保存");
                JLabel l = new JLabel("说明文字"); l.setFont(theme().getFontBase());
                row.add(l); row.add(b);
                int expectW = l.getPreferredSize().width + b.getPreferredSize().width + theme().getSpaceSm();
                assert row.getPreferredSize().width == expectW
                        : "preferred 宽=Σ+gap, 期望 " + expectW + " got " + row.getPreferredSize().width;
                assert row.getMinimumSize().width == expectW : "minimum=preferred（永不压缩）";
                row.setSize(500, 80); row.doLayout();
                int g = b.getX() - (l.getX() + l.getWidth());
                assert g == theme().getSpaceSm() : "默认 gap 应为 sm=" + theme().getSpaceSm() + ", got " + g;
                int lc = l.getY() + l.getHeight() / 2, bc = b.getY() + b.getHeight() / 2;
                // ±1 整数舍入容差：奇数高子项的真实中心是 n+0.5，整除对齐后与偶数高
                // 子项的中心线最多差 1px（macOS 逻辑字体下标签高 23 vs 按钮高 32 实证）
                assert Math.abs(lc - bc) <= 1
                        : "垂直居中：中心线应共线(±1 舍入), label=" + lc + " button=" + bc;
                // —— 无 FILL：多余空间留尾部不分配 ——
                assert l.getWidth() == l.getPreferredSize().width : "自然子项宽度不被拉伸";
                // —— FILL：吃满剩余；多个 FILL 均分 ——
                JTextField in = new JTextField(10); row.add(in, AstRow.FILL);
                row.doLayout();
                int tail = 500 - (in.getX() + in.getWidth());
                assert tail == 0 : "FILL 应吃满剩余, 尾部剩 " + tail;
                JTextField in2 = new JTextField(10); row.add(in2, AstRow.FILL);
                row.doLayout();
                assert Math.abs(in.getWidth() - in2.getWidth()) <= 1
                        : "两个 FILL 应均分剩余: " + in.getWidth() + " vs " + in2.getWidth();
                // —— 自定义 gap / VAlign ——
                AstRow r24 = new AstRow(Space.LG);
                JLabel a1 = new JLabel("A"), a2 = new JLabel("B");
                r24.add(a1); r24.add(a2); r24.setSize(300, 60); r24.doLayout();
                assert a2.getX() - (a1.getX() + a1.getWidth()) == theme().getSpaceLg() : "LG gap=24";
                AstRow rTop = new AstRow(Space.SM, VAlign.TOP);
                rTop.add(a1); rTop.add(a2); rTop.setSize(300, 60); rTop.doLayout();
                assert a1.getY() == 0 : "TOP 对齐应贴顶";
                // —— 容器小于 preferred 时子项宽度不压缩 ——
                AstRow tiny = new AstRow();
                tiny.add(a1); tiny.setSize(10, 20); tiny.doLayout();
                assert a1.getWidth() == a1.getPreferredSize().width : "容器小于 preferred 时子项宽度不压缩";
                // —— 边框 insets：计入 preferred、子项从 insets.left 起排、居中在内容区内 ——
                AstRow rB = new AstRow();
                JLabel c1 = new JLabel("甲"), c2 = new JLabel("乙");
                rB.add(c1); rB.add(c2);
                rB.setBorder(BorderFactory.createEmptyBorder(6, 16, 8, 4));
                Dimension bp = rB.getPreferredSize();
                int innerW = c1.getPreferredSize().width + c2.getPreferredSize().width + theme().getSpaceSm();
                assert bp.width == innerW + 16 + 4
                        : "preferred 应含左右 insets, got " + bp.width + " 期望 " + (innerW + 20);
                assert bp.height == Math.max(c1.getPreferredSize().height, c2.getPreferredSize().height) + 6 + 8
                        : "preferred 应含上下 insets, got " + bp.height;
                rB.setSize(400, 80); rB.doLayout();
                assert c1.getX() == 16 : "首子项 x 应=insets.left, got " + c1.getX();
                int innerH = 80 - 6 - 8;
                assert c1.getY() == 6 + (innerH - c1.getPreferredSize().height) / 2
                        : "居中应在内容区内, got " + c1.getY();
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstRow self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstRow().selfCheck(); }
}
