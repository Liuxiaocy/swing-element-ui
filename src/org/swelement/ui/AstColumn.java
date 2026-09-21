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
 * 注意：本布局管理器当前未处理容器 insets——勿直接对本组件 setBorder，边框间距不会参与布局（P3 收口）。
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
        public void addLayoutComponent(String name, Component comp) { }
        public void removeLayoutComponent(Component comp) { }

        public Dimension preferredLayoutSize(Container parent) {
            int g = gap.resolve(theme());
            int w = 0, h = 0, n = 0;
            for (Component c : parent.getComponents()) {
                if (!c.isVisible()) continue;
                Dimension p = c.getPreferredSize();
                w = Math.max(w, p.width);
                h += p.height;
                n++;
            }
            if (n > 1) h += g * (n - 1);
            return new Dimension(w, h);
        }

        public Dimension minimumLayoutSize(Container parent) { return preferredLayoutSize(parent); }

        public void layoutContainer(Container parent) {
            int g = gap.resolve(theme());
            int y = 0;
            for (Component c : parent.getComponents()) {
                if (!c.isVisible()) continue;
                Dimension p = c.getPreferredSize();
                int cw = fills.contains(c) ? parent.getWidth() : p.width;
                c.setBounds(0, y, cw, p.height);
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
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstColumn self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstColumn().selfCheck(); }
}
