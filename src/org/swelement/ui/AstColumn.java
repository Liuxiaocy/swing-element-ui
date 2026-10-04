package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 垂直排列原语 —— 组件纵向堆叠的规范容器（确定性律 3/4）。
 *
 * 用法：
 *   AstColumn col = new AstColumn();      // gap=MD(16)=语义 element
 *   col.add(title); col.add(row);
 *   col.add(table, AstColumn.FILL_WIDTH); // 宽度吃满列宽
 *
 * 设计要点：
 *  - 子项水平一律靠左、宽度=各自 preferred（杜绝 BoxLayout X-stretching 陷阱，
 *    用户不再需要 setAlignmentX/setMaximumSize 防御——spec §6.2）
 *  - preferred 宽 = 最宽子项 preferred 宽；minimum = preferred（永不压缩）
 *  - 父容器强拉 Column 宽时子项仍靠左不变形；仅 FILL_WIDTH 子项宽度跟随列宽
 *  - FILL_WIDTH 口径：宽度无条件等于容器内容宽（容器小于其 preferred 时也<b>压缩</b>跟随）——
 *    列是块级语义，块级子项宽度跟随容器；与 {@link AstRow} FILL 容器过小时不压缩、
 *    溢出保内容完整的 inline 口径相反（两容器各自 javadoc 明示差异）
 *  - 容器 insets（如 setBorder 的 EmptyBorder）计入 preferred 并参与布局：子项从
 *    (insets.left, insets.top) 起排、FILL_WIDTH 扣除左右 insets——可直接用边框承担组间距
 *    （与 AstRow 同一套 insets 责任，AstListPage 头部块底距即由此承载）
 */
public class AstColumn extends AstContainerComponent {
    /** add(c, FILL_WIDTH)：子项宽度吃满列宽。 */
    public static final boolean FILL_WIDTH = true;

    /** 间距档位（默认 MD=16，即语义 element 档）。 */
    private final Space gap;
    /** 显式声明 FILL_WIDTH 的子项。 */
    private final List<Component> fills = new ArrayList<Component>();

    /** 默认构造：gap=MD(16)。 */
    public AstColumn() { this(Space.MD); }

    /** 指定间距档位。 */
    public AstColumn(Space gap) {
        this.gap = gap;
        setLayout(new ColumnLayout());
    }

    /** 自然宽度加入（清除 FILL_WIDTH 标记）。 */
    @Override public Component add(Component c) { fills.remove(c); return super.add(c); }

    /** 加入并声明是否 FILL_WIDTH。 */
    public Component add(Component c, boolean fillWidth) {
        Component r = super.add(c);
        if (fillWidth) { if (!fills.contains(c)) fills.add(c); } else { fills.remove(c); }
        return r;
    }

    @Override public void remove(Component c) { fills.remove(c); super.remove(c); }

    @Override public void removeAll() { fills.clear(); super.removeAll(); }

    @Override public Dimension getMinimumSize() { return getPreferredSize(); }

    private final class ColumnLayout implements LayoutManager {
        /**
         * LayoutManager 空实现（无操作）。
         */
        public void addLayoutComponent(String name, Component comp) { }
        /**
         * LayoutManager 空实现（无操作）。
         */
        public void removeLayoutComponent(Component comp) { }

        /**
         * 首选尺寸：宽 = 最宽可见子项、高 = 可见子项高之和 + 间隙 ×（n−1），insets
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
                w = Math.max(w, p.width);
                h += p.height;
                n++;
            }
            if (n > 1) h += g * (n - 1);
            // insets 计入首选（与 AstRow/FlowLayout 同责）：容器带边框时边框间距真实参与布局与尺寸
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
         * 纵向排布：可见子项自 insets 顶向下按首选高堆叠（间隙 = 主题 token），fill
         * 子项宽拉伸到容器内宽，其余按各自首选宽。
         */
        public void layoutContainer(Container parent) {
            int g = gap.resolve(theme());
            Insets in = parent.getInsets();
            int y = in.top;
            for (Component c : parent.getComponents()) {
                if (!c.isVisible()) continue;
                Dimension p = c.getPreferredSize();
                int cw = fills.contains(c) ? parent.getWidth() - in.left - in.right : p.width;
                c.setBounds(in.left, y, cw, p.height);
                y += p.height + g;
            }
        }
    }

    @Override protected void selfCheck() {
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstColumn col = new AstColumn();
                JLabel a = new JLabel("标题甲"); a.setFont(theme().getFontBase());
                JLabel b = new JLabel("内容乙更长一些"); b.setFont(theme().getFontBase());
                col.add(a); col.add(b);
                // gap 默认 MD(16)；preferred 宽=最宽子项
                col.setSize(col.getPreferredSize().width, 200); col.doLayout();
                int g = b.getY() - (a.getY() + a.getHeight());
                assert g == theme().getSpaceMd() : "默认 gap 应为 md=" + theme().getSpaceMd() + ", got " + g;
                assert col.getPreferredSize().width == b.getPreferredSize().width
                        : "preferred 宽=最宽子项, got " + col.getPreferredSize().width;
                assert col.getMinimumSize().width == col.getPreferredSize().width : "minimum=preferred";
                // 拉宽列：子项仍靠左、宽度不变形
                col.setSize(500, 200); col.doLayout();
                assert a.getX() == 0 && b.getX() == 0 : "子项水平靠左";
                assert a.getWidth() == a.getPreferredSize().width : "自然子项宽度不被拉伸";
                // FILL_WIDTH：宽度吃满列宽
                JTextField wide = new JTextField(10);
                col.add(wide, AstColumn.FILL_WIDTH);
                col.doLayout();
                assert wide.getWidth() == 500 : "FILL_WIDTH 应吃满列宽, got " + wide.getWidth();
                // 自定义 gap
                AstColumn c8 = new AstColumn(Space.SM);
                JLabel x1 = new JLabel("A"), x2 = new JLabel("B");
                c8.add(x1); c8.add(x2); c8.setSize(100, 200); c8.doLayout();
                assert x2.getY() - (x1.getY() + x1.getHeight()) == theme().getSpaceSm() : "SM gap=8";
                // —— 边框 insets：计入 preferred、子项从 (insets.left, insets.top) 起、FILL_WIDTH 扣除左右 ——
                AstColumn cB = new AstColumn();
                JLabel d1 = new JLabel("甲"), d2 = new JLabel("乙");
                cB.add(d1); cB.add(d2, AstColumn.FILL_WIDTH);
                cB.setBorder(BorderFactory.createEmptyBorder(6, 16, 8, 4));
                Dimension cBp = cB.getPreferredSize();
                assert cBp.width == Math.max(d1.getPreferredSize().width, d2.getPreferredSize().width) + 16 + 4
                        : "preferred 宽应含左右 insets, got " + cBp.width;
                assert cBp.height == d1.getPreferredSize().height + d2.getPreferredSize().height
                                + theme().getSpaceMd() + 6 + 8
                        : "preferred 高应含子项+gap+上下 insets, got " + cBp.height;
                cB.setSize(400, 200); cB.doLayout();
                assert d1.getX() == 16 && d1.getY() == 6
                        : "首子项应从 (insets.left, insets.top) 起排, got ("
                          + d1.getX() + "," + d1.getY() + ")";
                assert d2.getWidth() == 400 - 16 - 4 : "FILL_WIDTH 应扣除左右 insets, got " + d2.getWidth();
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstColumn self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstColumn().selfCheck(); }
}
