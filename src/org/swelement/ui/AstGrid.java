package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 定宽列栅格 —— 表单/筛选区专用的结构栅格（spec §7.1）。
 *
 * 用法：
 *   AstGrid grid = new AstGrid(2);        // 2 列，列距 MD(16)（语义 element），行距 MD(16)（间距 S1：SM→MD，行列等距，EP 惯例）
 *   grid.add(fieldA); grid.add(fieldB);   // 行优先顺序填充
 *   grid.add(memo, 2);                    // 跨 2 列
 *
 * 设计要点：
 *  - 列等宽：布局时可用宽度均分给各列（±1px）；preferred 宽=各列自然需求之和
 *  - 栅格是"块级"语义：填满父容器宽度（与 AstRow 的"不拉伸"相反，javadoc 已明示）
 *  - 子项在格内水平拉伸填满格宽（表单控件期望等宽）；行高=行内最大 preferred，顶部对齐
 *  - minimum = preferred（确定性律 4：永不压缩）；span 超出剩余列自动换行起排
 *  - 容器 insets（如 setBorder 的 EmptyBorder）计入 preferred 并参与布局：栅格铺满内容区
 *    （宽-insets.left-insets.right），余数仍归首列——与 AstRow/AstColumn 同一套 insets 责任
 *  - add(c, span) 覆盖 Container.add(Component,int) 的 index 语义：本组件无 index 用途
 */
public class AstGrid extends AstContainerComponent {
    /** 列数（1..8；构造设定，运行时可经 {@link #setColumns} 变更）。 */
    private int columns;
    /** 列间距档位（默认 MD=16=语义 element）。 */
    private final Space hGap;
    /** 行间距档位（间距 S1：默认 SM(8)→MD(16)，行列等距；显式全参构造不受影响）。 */
    private final Space vGap;
    /** 顺序条目（含 span）。 */
    private final List<Item> items = new ArrayList<Item>();
    /** B5 反馈修复：填满容器宽模式——minimum 不再钉在 preferred，允许容器把栅格压窄。 */
    private boolean fillWidth = false;

    /**
     * B5 反馈修复：填满容器宽模式。layoutContainer 本就按容器实际宽等分列（余数归首列），
     * 窄容器截断的根因是 minimum=preferred 把视口/父容器钉在首选宽——开启后 minimum 放开
     * （每列最低 1px），栅格可随容器收缩、列宽实时重分（卡片墙自适应场景）。
     *
     * @param b 是否允许随容器收缩填满
     */
    public void setFillWidth(boolean b) { this.fillWidth = b; revalidate(); repaint(); }

    /**
     * 是否填满容器宽模式。
     *
     * @return true 表示填满
     */
    public boolean isFillWidth() { return fillWidth; }

    private static final class Item {
        final Component c; final int span;
        Item(Component c, int span) { this.c = c; this.span = span; }
    }

    /** 默认列距/行距均 MD(16)（间距 S1：行距 SM→MD，行列等距）。 */
    public AstGrid(int columns) { this(columns, Space.MD, Space.MD); }

    /** 全参构造。columns 越界（<1 或 >8）抛 IAE。 */
    public AstGrid(int columns, Space hGap, Space vGap) {
        if (columns < 1 || columns > 8) throw new IllegalArgumentException("columns: " + columns);
        this.columns = columns;
        this.hGap = hGap;
        this.vGap = vGap;
        setLayout(new Grid2Layout());
    }

    /**
     * 运行时改列数（W10-T2）：栅格重排。分箱/首选尺寸/排布每次均按列数现算，故实现为
     * 改列数 + revalidate + repaint，<b>不重挂任何子项</b>——子项及其顺序、可见性不变
     * （重复 {@code add(c, span)} 会令子项从容器消失的既有陷阱零接触）。
     * 新列数小于既有子项 span 时，该子项在布局期按列数钳制为满行宽（不越容器；
     * 构造路径 span ≤ 列数恒成立，钳制为恒等变换，既有排布零变化）。
     *
     * @param columns 新列数（1..8）
     * @throws IllegalArgumentException columns &lt; 1 或 &gt; 8（同构造器口径；抛出时列数不变）
     */
    public void setColumns(int columns) {
        if (columns < 1 || columns > 8) throw new IllegalArgumentException("columns: " + columns);
        this.columns = columns;
        revalidate();
        repaint();
    }

    /** 当前列数（W11 getters；构造/setColumns 定格）。
     * @return 列数（1..8） */
    public int getColumns() { return columns; }

    /** 顺序填充，span=1。 */
    @Override public Component add(Component c) { return add(c, 1); }

    /** 顺序填充并跨列。span 越界（<1 或 >columns）抛 IAE。 */
    @Override public Component add(Component c, int span) {
        if (c == null) throw new IllegalArgumentException("child must not be null");
        if (span < 1 || span > columns) {
            throw new IllegalArgumentException("span " + span + " 超出列数 " + columns);
        }
        items.add(new Item(c, span));
        return super.add(c);
    }

    @Override public void remove(Component c) {
        for (int i = items.size() - 1; i >= 0; i--) if (items.get(i).c == c) items.remove(i);
        super.remove(c);
    }

    @Override public void removeAll() { items.clear(); super.removeAll(); }

    /** 默认 minimum=preferred（不压缩）；fillWidth 模式放开宽度下限（B5，详见布局器）。 */
    @Override public Dimension getMinimumSize() {
        if (fillWidth) return getLayout().minimumLayoutSize(this);
        return getPreferredSize();
    }

    /** 布局期有效 span：按当前列数钳制（setColumns 收窄后既有 span 可能超列；构造路径恒等）。 */
    private int spanOf(Item it) { return Math.min(it.span, columns); }

    /** 行主序分箱：span 放不进当前行剩余列则换行。 */
    private List<List<Item>> rowsOf() {
        List<List<Item>> rows = new ArrayList<List<Item>>();
        List<Item> cur = new ArrayList<Item>();
        int used = 0;
        for (Item it : items) {
            if (!it.c.isVisible()) continue;
            int sp = spanOf(it);
            if (used + sp > columns) { rows.add(cur); cur = new ArrayList<Item>(); used = 0; }
            cur.add(it);
            used += sp;
        }
        if (!cur.isEmpty()) rows.add(cur);
        return rows;
    }

    private final class Grid2Layout implements LayoutManager {
        /**
         * LayoutManager 空实现（无操作）。
         */
        public void addLayoutComponent(String name, Component comp) { }
        /**
         * LayoutManager 空实现（无操作）。
         */
        public void removeLayoutComponent(Component comp) { }

        /**
         * 首选尺寸：列宽 = 各行同列项（跨列项宽度均摊到覆盖列）的最大值 + 列距，
         * 高 = 各行最高项之和 + 行距，insets 计入。
         *
         * @param parent 宿主容器
         * @return 首选尺寸
         */
        public Dimension preferredLayoutSize(Container parent) {
            int hg = hGap.resolve(theme()), vg = vGap.resolve(theme());
            Insets in = parent.getInsets();
            int[] colW = new int[columns];
            int h = 0, rows = 0;
            for (List<Item> row : rowsOf()) {
                int rowH = 0;
                int col = 0;
                for (Item it : row) {
                    Dimension p = it.c.getPreferredSize();
                    rowH = Math.max(rowH, p.height);
                    // 跨列项宽度均摊到覆盖列（近似：每列承担 width/span 再减跨列 gap）
                    int sp = spanOf(it);
                    int share = (p.width - (sp - 1) * hg) / sp;
                    for (int k = 0; k < sp && col + k < columns; k++) {
                        colW[col + k] = Math.max(colW[col + k], share);
                    }
                    col += sp;
                }
                h += rowH;
                rows++;
            }
            if (rows > 1) h += vg * (rows - 1);
            int w = 0;
            for (int cw : colW) w += cw;
            // 全 invisible（rows==0）时无可布局内容：preferred 宽不含列距，与 h 的 rows 守卫同口径
            if (rows > 0 && columns > 1) w += hg * (columns - 1);
            // insets 计入首选（与 AstRow/AstColumn 同责）：容器带边框时边框间距真实参与布局与尺寸
            return new Dimension(w + in.left + in.right, h + in.top + in.bottom);
        }

        /**
         * 最小尺寸：默认 = 首选尺寸（不压缩）；fillWidth 模式放开宽度下限
         * （每列最低 1px + 列距 + insets，B5），视口/父容器可把栅格压窄、列宽实时重分。
         *
         * @param parent 宿主容器
         * @return 最小尺寸
         */
        public Dimension minimumLayoutSize(Container parent) {
            Dimension p = preferredLayoutSize(parent);
            if (!fillWidth) return p;
            int hg = hGap.resolve(theme());
            Insets in = parent.getInsets();
            return new Dimension(in.left + in.right + hg * (columns - 1) + columns, p.height);
        }

        /**
         * 栅格排布：等分内容区宽为 columns 列（余数归首列），跨 span 列的项横跨邻列
         * （含中间列距），各行按行内最高项排高，行距/列距走主题 token。
         */
        public void layoutContainer(Container parent) {
            int hg = hGap.resolve(theme()), vg = vGap.resolve(theme());
            Insets in = parent.getInsets();
            int availW = parent.getWidth() - in.left - in.right;
            int colW = Math.max(1, (availW - hg * (columns - 1)) / columns);
            int rem = (availW - hg * (columns - 1)) - colW * columns; // 余数归首列（每行均从第 0 列起）
            int y = in.top;
            for (List<Item> row : rowsOf()) {
                int rowH = 0, col = 0;
                for (Item it : row) rowH = Math.max(rowH, it.c.getPreferredSize().height);
                for (Item it : row) {
                    // 首列占 colW+rem，其余列各占 colW，相邻间隙恒为 hg，行满铺内容区 availW：
                    // col==0: x=in.left；col>0: x=in.left+rem+col*(colW+hg)（越过加宽的首列）
                    int x = (col == 0) ? in.left : in.left + rem + col * (colW + hg);
                    int sp = spanOf(it);
                    int width = colW * sp + hg * (sp - 1) + (col == 0 ? rem : 0);
                    it.c.setBounds(x, y, width, it.c.getPreferredSize().height);
                    col += sp;
                }
                y += rowH + vg;
            }
        }
    }

    @Override protected void selfCheck() {
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                // W11 getters 钉：getColumns 读回
                AstGrid w11g = new AstGrid(3);
                assert w11g.getColumns() == 3 : "构造列数读回";
                w11g.setColumns(4);
                assert w11g.getColumns() == 4 : "setColumns 后 getColumns 读回";

                // 两列均分 + 列距 + 行距
                AstGrid g2 = new AstGrid(2);
                JTextField f1 = new JTextField(10), f2 = new JTextField(10);
                JTextField f3 = new JTextField(10);
                g2.add(f1); g2.add(f2); g2.add(f3); // 3 项：第一行 2 个，第二行 1 个
                g2.setSize(400, 300); g2.doLayout();
                int expectCol = (400 - theme().getSpaceMd()) / 2;
                assert Math.abs(f1.getWidth() - expectCol) <= 1
                        : "格宽应=列宽 " + expectCol + "±1（水平拉伸填满格）, got " + f1.getWidth();
                int hGapPx = f2.getX() - (f1.getX() + f1.getWidth());
                assert Math.abs(hGapPx - theme().getSpaceMd()) <= 1
                        : "列距应为 md=" + theme().getSpaceMd() + ", got " + hGapPx;
                assert f1.getY() == f2.getY() : "行优先：前两项同行";
                int vGapPx = f3.getY() - (f1.getY() + f1.getHeight());
                assert vGapPx == theme().getSpaceMd()
                        : "行距应为 md=" + theme().getSpaceMd() + ", got " + vGapPx; // S1：默认行距 sm→md
                // 跨列
                AstGrid g3 = new AstGrid(2);
                JTextField full = new JTextField(10);
                g3.add(full, 2);
                g3.setSize(400, 100); g3.doLayout();
                assert Math.abs(full.getWidth() - 400) <= 1
                        : "span=2 应满宽, got " + full.getWidth();
                // 越界抛 IAE
                boolean threw = false;
                try { g3.add(new JTextField(), 3); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "span>columns 必须抛 IAE";
                threw = false;
                try { new AstGrid(0); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "columns=0 必须抛 IAE";
                // minimum=preferred
                AstGrid g4 = new AstGrid(2);
                g4.add(new JTextField(10)); g4.add(new JTextField(10));
                assert g4.getMinimumSize().width == g4.getPreferredSize().width : "minimum=preferred";
                // rem>0 回归：余数归首列，行满铺 W（2 列 W=401 → avail=385, colW=192, rem=1）
                AstGrid g5 = new AstGrid(2);
                JTextField r1 = new JTextField(10), r2 = new JTextField(10);
                g5.add(r1); g5.add(r2);
                g5.setSize(401, 100); g5.doLayout();
                int md = theme().getSpaceMd();
                int colW5 = (401 - md) / 2, rem5 = (401 - md) - colW5 * 2;
                assert rem5 > 0 : "前置：W=401 应产生余数, rem=" + rem5;
                assert r1.getX() == 0 : "首格应从 0 起, got " + r1.getX();
                assert r1.getWidth() == colW5 + rem5
                        : "首列宽应含余数 " + (colW5 + rem5) + ", got " + r1.getWidth();
                assert r2.getX() == colW5 + rem5 + md
                        : "次列 x 应=" + (colW5 + rem5 + md) + ", got " + r2.getX();
                assert r2.getWidth() == colW5 : "次列宽应=" + colW5 + ", got " + r2.getWidth();
                assert r2.getX() + r2.getWidth() == 401
                        : "行右缘应满铺 W=401, got " + (r2.getX() + r2.getWidth());
                assert r2.getX() - (r1.getX() + r1.getWidth()) == md : "rem>0 时相邻列距恒为 hg";
                // 满宽 span 在 rem>0 时也不溢出：x=0、宽=W
                AstGrid g6 = new AstGrid(2);
                JTextField full5 = new JTextField(10);
                g6.add(full5, 2);
                g6.setSize(401, 100); g6.doLayout();
                assert full5.getX() == 0 && full5.getWidth() == 401
                        : "span 满宽 rem>0 应 x=0 宽=W, got x=" + full5.getX() + " w=" + full5.getWidth();
                // span<1 抛 IAE
                threw = false;
                try { g6.add(new JTextField(), 0); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "span<1 必须抛 IAE";
                // —— 边框 insets：preferred 含 insets、栅格从 (insets.left, insets.top) 起、
                //    rem 归首列的几何在内容区内保持（行右缘=内容区右缘）——
                AstGrid gB = new AstGrid(2);
                JTextField b1 = new JTextField(10), b2 = new JTextField(10);
                gB.add(b1); gB.add(b2);
                gB.setBorder(BorderFactory.createEmptyBorder(6, 16, 8, 4));
                Dimension gBp = gB.getPreferredSize();
                assert gBp.width == b1.getPreferredSize().width + b2.getPreferredSize().width + md + 16 + 4
                        : "preferred 宽应含各列自然需求+列距+左右 insets, got " + gBp.width;
                assert gB.getMinimumSize().width == gBp.width : "带边框 minimum=preferred";
                int rowPrefH = Math.max(b1.getPreferredSize().height, b2.getPreferredSize().height);
                assert gBp.height == rowPrefH + 6 + 8
                        : "preferred 高应含上下 insets, got " + gBp.height;
                gB.setSize(501, 100); gB.doLayout();
                int availB = 501 - 16 - 4;
                int colWB = (availB - md) / 2, remB = (availB - md) - colWB * 2;
                assert remB > 0 : "前置：availW 应产生余数, rem=" + remB;
                assert b1.getX() == 16 && b1.getY() == 6
                        : "首格应从 (insets.left, insets.top) 起, got (" + b1.getX() + "," + b1.getY() + ")";
                assert b1.getWidth() == colWB + remB
                        : "首列宽应含余数 " + (colWB + remB) + ", got " + b1.getWidth();
                assert b2.getX() == 16 + colWB + remB + md
                        : "次列 x 应越过含余数首列, got " + b2.getX();
                assert b2.getWidth() == colWB : "次列宽应=" + colWB + ", got " + b2.getWidth();
                assert b2.getX() + b2.getWidth() == 501 - 4
                        : "行右缘应满铺内容区右缘 " + (501 - 4) + ", got " + (b2.getX() + b2.getWidth());
                // 带边框满宽 span：x=insets.left、宽=内容区宽（不侵入右 insets）
                AstGrid gB2 = new AstGrid(2);
                JTextField fullB = new JTextField(10);
                gB2.add(fullB, 2);
                gB2.setBorder(BorderFactory.createEmptyBorder(6, 16, 8, 4));
                gB2.setSize(501, 100); gB2.doLayout();
                assert fullB.getX() == 16 && fullB.getWidth() == 501 - 16 - 4
                        : "带边框 span 满宽应 x=insets.left 宽=availW, got x=" + fullB.getX()
                          + " w=" + fullB.getWidth();
                // —— columns 上界：9 抛 IAE（0/9 两端都钉住）——
                threw = false;
                try { new AstGrid(9); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "columns=9 必须抛 IAE";
                // —— 全 invisible：无可布局内容，preferred=(0,0)（宽不含列距，P3 T7 守卫）——
                AstGrid g7 = new AstGrid(3);
                JTextField hid = new JTextField(10);
                g7.add(hid);
                hid.setVisible(false);
                Dimension p7 = g7.getPreferredSize();
                assert p7.width == 0 && p7.height == 0
                        : "全 invisible 栅格 preferred 应=(0,0), got " + p7.width + "x" + p7.height;
                // —— 行中 span 超剩余列：自动换行起排，[a(1), b(2)] 两列 → b 独占第二行满宽 ——
                AstGrid g8 = new AstGrid(2);
                JTextField a8 = new JTextField(10), b8 = new JTextField(10);
                g8.add(a8); g8.add(b8, 2);
                g8.setSize(400, 200); g8.doLayout();
                assert b8.getY() > a8.getY() : "span 超剩余列应换行, a.y=" + a8.getY() + " b.y=" + b8.getY();
                assert b8.getX() == 0 && Math.abs(b8.getWidth() - 400) <= 1
                        : "换行后 span=2 应独占第二行满宽, got x=" + b8.getX() + " w=" + b8.getWidth();
                // —— B5 fillWidth：默认 minimum=preferred（钉宽）；开启后 minimum 放开、
                //    压窄容器列宽实时重分且行右缘满铺（窄容器不截断右列）——
                AstGrid g9 = new AstGrid(2);
                JTextField w1 = new JTextField(10), w2 = new JTextField(10);
                g9.add(w1); g9.add(w2);
                assert g9.getMinimumSize().width == g9.getPreferredSize().width
                        : "前置：默认 minimum=preferred";
                g9.setFillWidth(true);
                assert g9.isFillWidth() : "fillWidth 开关可读回";
                assert g9.getMinimumSize().width < g9.getPreferredSize().width
                        : "fillWidth 后 minimum 应放开（允许容器压窄）, min=" + g9.getMinimumSize().width
                          + " pref=" + g9.getPreferredSize().width;
                g9.setSize(120, 100); g9.doLayout();   // 远小于 preferred（~400+md）
                int expectW2 = 120 - md - (120 - md) / 2;   // 次列宽 = colW
                assert w2.getX() + w2.getWidth() == 120
                        : "压窄后行右缘应满铺 120, got " + (w2.getX() + w2.getWidth());
                assert w2.getWidth() == expectW2
                        : "压窄后列宽应重分 colW=" + expectW2 + ", got " + w2.getWidth();
                g9.setFillWidth(false);
                assert g9.getMinimumSize().width == g9.getPreferredSize().width
                        : "关闭 fillWidth 恢复 minimum=preferred";
                // —— W10-T2 setColumns 运行时重排：只改列数、不重挂子项（重复 add(c,span)
                //    会令子项消失的既有陷阱零接触）——2 列两行 → 4 列一行，子项数不变 ——
                AstGrid g10 = new AstGrid(2);
                JTextField q1 = new JTextField(10), q2 = new JTextField(10);
                JTextField q3 = new JTextField(10), q4 = new JTextField(10);
                g10.add(q1); g10.add(q2); g10.add(q3); g10.add(q4);
                g10.setSize(400, 200); g10.doLayout();
                assert q1.getY() == q2.getY() && q3.getY() > q1.getY() && q3.getY() == q4.getY()
                        : "前置：2 列应排成两行";
                int visBefore = 0;
                for (Component ch : g10.getComponents()) if (ch.isVisible()) visBefore++;
                g10.setColumns(4);
                g10.doLayout();
                int colW10 = (400 - 3 * md) / 4;
                assert q1.getY() == q2.getY() && q2.getY() == q3.getY() && q3.getY() == q4.getY()
                        : "setColumns(4) 后四项应同排一行";
                assert Math.abs(q1.getWidth() - colW10) <= 1
                        : "4 列格宽应=" + colW10 + "±1, got " + q1.getWidth();
                assert Math.abs(q2.getX() - (colW10 + md)) <= 1
                        : "第 2 项 x 应在次列位 " + (colW10 + md) + ", got " + q2.getX();
                assert q4.getX() + q4.getWidth() == 400
                        : "末项右缘应满铺 400, got " + (q4.getX() + q4.getWidth());
                int visAfter = 0;
                for (Component ch : g10.getComponents()) if (ch.isVisible()) visAfter++;
                assert visAfter == visBefore && visAfter == 4 && g10.getComponentCount() == 4
                        : "重排前后子项可见数应不变（4）, before=" + visBefore + " after=" + visAfter;
                assert q1.getParent() == g10 && q4.getParent() == g10 : "子项仍挂在栅格上";
                // 往返：4 → 2 回到两行（重排可逆）
                g10.setColumns(2);
                g10.doLayout();
                assert q1.getY() == q2.getY() && q3.getY() > q1.getY() : "setColumns(2) 应回到两行";
                // 收窄到小于既有 span：布局期 span 钳制为列数，不越容器右缘
                AstGrid g11 = new AstGrid(3);
                JTextField wide11 = new JTextField(10), tail11 = new JTextField(10);
                g11.add(wide11, 3); g11.add(tail11);
                g11.setColumns(2);
                g11.setSize(400, 200); g11.doLayout();
                assert wide11.getX() == 0 && wide11.getWidth() == 400
                        : "span 超新列数应钳制为满宽且不越界, got x=" + wide11.getX()
                          + " w=" + wide11.getWidth();
                assert tail11.getY() > wide11.getY() : "钳制满宽项后续项应换行";
                // 列数校验同构造器口径（1..8）；被拒调用不改动既有排布
                threw = false;
                try { g10.setColumns(0); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "setColumns(0) 必须抛 IAE";
                threw = false;
                try { g10.setColumns(9); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "setColumns(9) 必须抛 IAE（同构造器 1..8）";
                g10.doLayout();
                assert q1.getY() == q2.getY() && q3.getY() > q1.getY() : "被拒 setColumns 不得改动列数";
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstGrid self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstGrid(2).selfCheck(); }
}
