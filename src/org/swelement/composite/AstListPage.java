package org.swelement.composite;

import org.swelement.core.theme.Space;
import org.swelement.framework.AstContainerComponent;
import org.swelement.ui.AstColumn;
import org.swelement.ui.AstPagination;
import org.swelement.ui.AstPanel;
import org.swelement.ui.AstTable;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntConsumer;

/**
 * 列表页模板 —— 筛选区、工具行、表格、分页器四槽纵向组装的页面骨架（布局体系 T8）。
 *
 * <p><b>组合层语义注记</b>（2026-09-30 自 {@code org.swelement.ui} 迁入，内容零行为改动）：
 * 本类位于组合层 {@code org.swelement.composite}（聚合组件层，与 ui/core/framework/chart 平级），
 * 类名场景后缀 <b>Page</b> 属组合层封闭后缀词表（Page/Dialog/Bar/Board/View）——四槽容器是它的
 * 本职（纯布局场景继续用它）；CRUD 三通道向上生长在子类 {@link AstCrudPage}（DataLoader 双模式 /
 * CRUD 操作通道 / 声明式 FilterBar / 脏行 DirtyBar）。{@code org.swelement.ui.AstListPage} 留
 * 薄弃用别名 extends 本类（bind 等既有调用零破坏，下个大版本删除）。依赖方向
 * composite → ui/core/framework 单向，依赖方向（全部五个包的产品代码，含全限定名内联引用）由 {@code tools/LayerBoundaryCheck.java} 门禁断言。</p>
 *
 * 用法：
 *   AstListPage page = new AstListPage();
 *   page.setFilter(myGrid);        // 筛选区（建议 AstGrid）
 *   page.setToolbar(myRow);        // 可选工具行（建议 AstRow）
 *   page.setTable(myTable);        // 表格（建议 AstTable），居中拉伸填满剩余空间
 *   page.setPagination(myPager);   // 可选分页器（建议 AstPagination），右对齐
 *   AstListPage.bind(myTable, myPager, allRows, 10); // 全量数据翻页样板
 *
 * 设计要点：
 *  - 槽间距语义唯一定义（确定性律 1）：筛选区→表格 = GROUP(24)、工具行→表格 = INLINE(8)、
 *    表格→分页器 = ELEMENT(16)；头部内部（筛选区↔工具行）= SM(8)
 *  - 表格占 CENTER 拉伸填满剩余空间；分页器 SOUTH 右对齐
 *  - 非 JComponent 子件经 AstPanel 自动包装（主题安全接入，spec §6.5）
 *  - {@link #bind} 提供"全量数据 + 每页切片"的最简翻页接线：pager.setTotal(总行数)，
 *    翻页回调按页 table.setRows(切片副本)；同一 pager 重复 bind 为单槽语义
 *    （先移除上次的切片闭包再挂新的，见 {@link #BOUND_SLICES}）
 */
public class AstListPage extends AstContainerComponent {

    /**
     * 每个 pager 最近一次 {@link #bind} 挂上的切片闭包（单槽语义的记档）。
     * <p>注意：勿在分页器的页变化回调内对同一分页器 re-bind（迭代中修改监听器列表会抛
     * ConcurrentModificationException）；re-bind 应由筛选/刷新等回调外动作触发。
     * <p>re-bind 先经 {@link AstPagination#removePageChangeListener} 移除旧闭包再挂新——
     * 否则 N 次 bind 会在 pager 上积累 N 个闭包：各自 pin 着旧 table/数据源阻止 GC，
     * 且每次翻页逐个执行。WeakHashMap 以 pager 为键：pager 被回收后记档随之消失，不泄漏。</p>
     */
    private static final Map<AstPagination, IntConsumer> BOUND_SLICES =
            new WeakHashMap<AstPagination, IntConsumer>();

    /** 筛选区（包装后）。 */
    private JComponent filter;
    /** 可选工具行（包装后）。 */
    private JComponent toolbar;
    /** 表格（包装后）。 */
    private JComponent table;
    /** 可选分页器（包装后）。 */
    private JComponent pager;

    /** 构造列表页模板：BorderLayout 骨架，背景透明由父级决定。 */
    public AstListPage() {
        setLayout(new BorderLayout());
        setOpaque(false);
    }

    /**
     * 设置筛选区（建议 AstGrid）。作为头部块首项，与表格间距 GROUP(24)
     * （头部块另有工具行时，由工具行以 INLINE(8) 贴近表格）。
     * <p>查询/重置等按钮行为属业务层，模板只负责布局与间距。
     *
     * @param f 筛选区组件，不能为 null
     * @throws IllegalArgumentException 如果 f 为 null
     */
    public void setFilter(Component f) {
        if (f == null) throw new IllegalArgumentException("filter must not be null");
        filter = wrap(f);
        relayout();
    }

    /**
     * 设置可选工具行（建议 AstRow）。头部块末项，与表格间距 INLINE(8)。
     *
     * @param b 工具行组件，不能为 null
     * @throws IllegalArgumentException 如果 b 为 null
     */
    public void setToolbar(Component b) {
        if (b == null) throw new IllegalArgumentException("toolbar must not be null");
        toolbar = wrap(b);
        relayout();
    }

    /**
     * 设置表格（建议 AstTable）。占 CENTER 拉伸填满剩余空间。
     *
     * @param t 表格组件，不能为 null
     * @throws IllegalArgumentException 如果 t 为 null
     */
    public void setTable(Component t) {
        if (t == null) throw new IllegalArgumentException("table must not be null");
        table = wrap(t);
        relayout();
    }

    /**
     * 设置可选分页器（建议 AstPagination）。SOUTH 右对齐，与表格间距 ELEMENT(16)。
     *
     * @param p 分页器组件，不能为 null
     * @throws IllegalArgumentException 如果 p 为 null
     */
    public void setPagination(Component p) {
        if (p == null) throw new IllegalArgumentException("pager must not be null");
        pager = wrap(p);
        relayout();
    }

    /**
     * 全量数据翻页样板：一次性接好分页器与表格——
     * 把 {@code pager} 的页大小同步为 {@code pageSize}、总条数设为 {@code allRows.size()}
     * （页数由分页器内部换算），
     * 翻页回调把对应页的行切片（防御性副本）灌入 {@code table}，并立即完成首屏装载。
     * <p>单槽语义：同一 {@code pager} 重复 bind 时先移除上一次挂上的切片闭包再挂新闭包
     * （旧闭包随之可被 GC）——re-bind N 次也只保留 1 个监听器，不积累、不泄漏。</p>
     *
     * @param table    数据表格
     * @param pager    分页器
     * @param allRows  全量行数据，每行列数须与表格列数一致
     * @param pageSize 每页行数，须 ≥ 1
     * @throws IllegalArgumentException 如果 table/pager/allRows 为 null，或 pageSize &lt; 1
     */
    public static void bind(final AstTable table, final AstPagination pager,
                            final List<Object[]> allRows, final int pageSize) {
        if (table == null || pager == null || allRows == null)
            throw new IllegalArgumentException("bind args must not be null");
        pager.setCurrentPage(1);   // 重绑数据变少时高页码致空表（2026-10-05 审查修复，须在 null 校验后）
        if (pageSize < 1) throw new IllegalArgumentException("pageSize: " + pageSize);
        final IntConsumer slice = new IntConsumer() {
            public void accept(int page) {
                int from = Math.min((page - 1) * pageSize, allRows.size());
                int to = Math.min(from + pageSize, allRows.size());
                table.setRows(new java.util.ArrayList<Object[]>(allRows.subList(from, to)));
            }
        };
        pager.setPageSize(pageSize); // 同步页大小：重调 bind 换 pageSize 时页数才会跟着变（否则出现空白页）
        pager.setTotal(allRows.size());
        IntConsumer prev = BOUND_SLICES.remove(pager);
        if (prev != null) pager.removePageChangeListener(prev); // 单槽：先卸上次 bind 的旧闭包
        pager.addPageChangeListener(slice);
        BOUND_SLICES.put(pager, slice);
        slice.accept(pager.getCurrentPage()); // 首屏
    }

    /** 裸 AWT/非 JComponent 经 AstPanel（透明分组模式）包装，获得正确主题行为。 */
    private JComponent wrap(Component c) {
        if (!(c instanceof JComponent)) {
            AstPanel p = new AstPanel(new BorderLayout());
            p.add(c);
            return p;
        }
        return (JComponent) c;
    }

    // ==================== 槽位读回（W11 getters） ====================

    /** 筛选区槽（wrap 后引用——JComponent 直通原引用；未设返回 null）。 */
    public JComponent getFilter() { return filter; }

    /** 工具行槽（wrap 后引用；未设返回 null）。 */
    public JComponent getToolbar() { return toolbar; }

    /** 表格槽（wrap 后引用；未设返回 null）。子类 {@link AstCrudPage} 覆写返回其接线的 AstTable。 */
    public JComponent getTable() { return table; }

    /** 分页器槽（wrap 后引用；未设返回 null）。子类 {@link AstCrudPage} 覆写返回内部驱动的 AstPagination。 */
    public JComponent getPagination() { return pager; }

    /**
     * 表格槽为 AstTable 时的选中行（数据视图行号，委托 {@link AstTable#getSelectedRows()}）；
     * 未设表格或非 AstTable 槽返回空数组。
     *
     * @return 选中数据视图行数组（升序）；无表/无选中为空数组
     */
    public int[] getSelectedRows() {
        if (table instanceof AstTable) return ((AstTable) table).getSelectedRows();
        return new int[0];
    }

    /** 按当前四槽状态重建布局（任一槽位变更后整体重排）。 */
    private void relayout() {
        removeAll();
        if (filter != null || toolbar != null) {
            AstColumn head = new AstColumn(Space.SM);
            if (filter != null) head.add(filter);
            if (toolbar != null) head.add(toolbar, AstColumn.FILL_WIDTH);
            // 头部块底部补白由 Column 自身边框承载（其 insets 已计入首选并参与布局）：
            // 块末元素→表格的语义间距（有工具行=INLINE(SM)，无工具行=GROUP）
            int bottom = (toolbar != null) ? theme().getSpaceSm() : theme().getSpaceGroup();
            head.setBorder(BorderFactory.createEmptyBorder(0, 0, bottom, 0));
            add(head, BorderLayout.NORTH);
        }
        if (table != null) add(table, BorderLayout.CENTER);
        if (pager != null) {
            JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            south.setOpaque(false);
            south.setBorder(BorderFactory.createEmptyBorder(theme().getSpaceElement(), 0, 0, 0));
            south.add(pager);
            add(south, BorderLayout.SOUTH);
        }
        revalidate();
        repaint();
    }

    /** 构造定尺寸测试面板。 */
    private static JPanel fixedPanel(int w, int h) {
        JPanel p = new JPanel();
        p.setPreferredSize(new Dimension(w, h));
        return p;
    }

    /**
     * 自检：四槽间距像素级断言（filter→表格 GROUP、toolbar→表格 INLINE、表格→分页 ELEMENT）、
     * bind 三页切片行数精确断言、re-bind 单槽（不积累监听器）行为断言、
     * null 参数 IAE、非 JComponent 包装路径。
     */
    @Override protected void selfCheck() {
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                // —— W11 四槽 getter 钉：set 后 get 同引用（JComponent 直通 wrap 原引用） ——
                AstListPage pageG = new AstListPage();
                JPanel gFilter = fixedPanel(120, 20);
                JPanel gToolbar = fixedPanel(120, 20);
                JPanel gTable = fixedPanel(320, 80);
                AstPagination gPager = new AstPagination();
                pageG.setFilter(gFilter);
                pageG.setToolbar(gToolbar);
                pageG.setTable(gTable);
                pageG.setPagination(gPager);
                assert pageG.getFilter() == gFilter : "getFilter 同引用";
                assert pageG.getToolbar() == gToolbar : "getToolbar 同引用";
                assert pageG.getTable() == gTable : "getTable 同引用";
                assert pageG.getPagination() == gPager : "getPagination 同引用";
                AstListPage pageE = new AstListPage();
                assert pageE.getFilter() == null && pageE.getToolbar() == null
                        && pageE.getTable() == null && pageE.getPagination() == null
                        : "未设槽位 get 应 null";
                assert pageE.getSelectedRows().length == 0 : "无表槽 getSelectedRows 空";
                AstTable selT = new AstTable(new AstTable.Column[]{ new AstTable.Column("名称", 120) });
                java.util.List<Object[]> selRows = new java.util.ArrayList<Object[]>();
                selRows.add(new Object[]{ "甲" });
                selRows.add(new Object[]{ "乙" });
                selRows.add(new Object[]{ "丙" });
                selT.setRows(selRows);
                selT.setSelectionMode(AstTable.SELECTION_MULTIPLE);
                selT.setSelectedRows(new int[]{ 1 });
                AstListPage pageS = new AstListPage();
                pageS.setTable(selT);
                assert java.util.Arrays.equals(pageS.getSelectedRows(), new int[]{ 1 })
                        : "AstTable 槽 getSelectedRows 委托读回";

                // —— 筛选区→表格 = GROUP(24)（无工具行时筛选区为块末元素）——
                AstListPage pageA = new AstListPage();
                JPanel filterA = fixedPanel(200, 40);
                JPanel tableA = fixedPanel(400, 120);
                pageA.setFilter(filterA);
                pageA.setTable(tableA);
                JFrame fa = new JFrame();
                try {
                    fa.setContentPane(pageA);
                    fa.setSize(600, 400);
                    fa.setVisible(true);
                    int gapA = tableA.getY()
                            - SwingUtilities.convertPoint(filterA, 0, filterA.getHeight(), pageA).y;
                    assert gapA == theme().getSpaceGroup()
                            : "filter→表格间距应为 GROUP(" + theme().getSpaceGroup() + "), got " + gapA;
                } finally { fa.dispose(); }

                // —— 工具行→表格 = INLINE(8)；头部内部 SM(8)；工具行 FILL_WIDTH 吃满 ——
                AstListPage pageB = new AstListPage();
                JPanel filterB = fixedPanel(200, 40);
                JPanel toolbarB = fixedPanel(300, 24);
                JPanel tableB = fixedPanel(400, 120);
                pageB.setFilter(filterB);
                pageB.setToolbar(toolbarB);
                pageB.setTable(tableB);
                JFrame fb = new JFrame();
                try {
                    fb.setContentPane(pageB);
                    fb.setSize(600, 400);
                    fb.setVisible(true);
                    int headGap = SwingUtilities.convertPoint(toolbarB, 0, 0, pageB).y
                            - SwingUtilities.convertPoint(filterB, 0, filterB.getHeight(), pageB).y;
                    assert headGap == theme().getSpaceSm()
                            : "头部内部 filter→toolbar 间距应为 SM(" + theme().getSpaceSm() + "), got " + headGap;
                    int gapB = tableB.getY()
                            - SwingUtilities.convertPoint(toolbarB, 0, toolbarB.getHeight(), pageB).y;
                    assert gapB == theme().getSpaceSm()
                            : "toolbar→表格间距应为 INLINE(" + theme().getSpaceSm() + "), got " + gapB;
                    assert toolbarB.getWidth() == pageB.getWidth()
                            : "工具行应 FILL_WIDTH 吃满页宽, got " + toolbarB.getWidth()
                              + " vs " + pageB.getWidth();
                } finally { fb.dispose(); }

                // —— 表格→分页器 = ELEMENT(16)；分页器右对齐 ——
                AstListPage pageC = new AstListPage();
                JPanel tableC = fixedPanel(400, 120);
                AstPagination pagerC = new AstPagination();
                pageC.setTable(tableC);
                pageC.setPagination(pagerC);
                JFrame fc = new JFrame();
                try {
                    fc.setContentPane(pageC);
                    fc.setSize(600, 400);
                    fc.setVisible(true);
                    int gapC = SwingUtilities.convertPoint(pagerC, 0, 0, pageC).y
                            - (tableC.getY() + tableC.getHeight());
                    assert gapC == theme().getSpaceElement()
                            : "表格→分页器间距应为 ELEMENT(" + theme().getSpaceElement() + "), got " + gapC;
                    assert pagerC.getX() + pagerC.getWidth() == pageC.getWidth()
                            : "分页器应右对齐, right=" + (pagerC.getX() + pagerC.getWidth())
                              + " pageW=" + pageC.getWidth();
                } finally { fc.dispose(); }

                // —— bind：全量 25 行、每页 10 → 三页切片 10/10/5，首屏自动装载 ——
                AstTable bindTable = new AstTable(new AstTable.Column[]{ new AstTable.Column("名称", 120) });
                AstPagination bindPager = new AstPagination();
                java.util.List<Object[]> all = new java.util.ArrayList<Object[]>();
                for (int i = 1; i <= 25; i++) all.add(new Object[]{ "行" + i });
                AstListPage.bind(bindTable, bindPager, all, 10);
                assert bindPager.getTotalCount() == 25 : "bind 后分页器 total=25, got " + bindPager.getTotalCount();
                assert bindTable.getRowCount() == 10 : "首屏应装载 10 行, got " + bindTable.getRowCount();
                bindPager.setCurrentPage(2);
                assert bindTable.getRowCount() == 10 : "第 2 页应 10 行, got " + bindTable.getRowCount();
                assert "行11".equals(bindTable.getValueAt(0, 0)) : "第 2 页首行应为 行11, got " + bindTable.getValueAt(0, 0);
                bindPager.setCurrentPage(3);
                assert bindTable.getRowCount() == 5 : "第 3 页应 5 行, got " + bindTable.getRowCount();
                assert "行21".equals(bindTable.getValueAt(0, 0)) : "第 3 页首行应为 行21, got " + bindTable.getValueAt(0, 0);

                // —— bind 单槽语义（全新 pager、干净状态）：re-bind 先移除旧切片闭包再挂新——
                //    此前 N 次 bind 积累 N 个闭包，各自 pin 旧 table/allRows 阻止 GC。
                //    行为断言（不碰 pager 内部结构）：probe 在 re-bind 前挂上、翻页时先于新 slice
                //    执行（单槽移除旧 slice 后 probe 恰位于新 slice 之前）——若旧闭包仍活着，
                //    它会先把表格刷成旧数据源第 2 页，probe 看到的首行是"行11"而非首屏"新行1"。
                AstTable slotTable = new AstTable(new AstTable.Column[]{ new AstTable.Column("名称", 120) });
                AstPagination slotPager = new AstPagination();
                java.util.List<Object[]> allB = new java.util.ArrayList<Object[]>();
                for (int i = 1; i <= 30; i++) allB.add(new Object[]{ "新行" + i });
                AstListPage.bind(slotTable, slotPager, all, 10);
                final String[] probeSeen = { null };
                slotPager.addPageChangeListener(new IntConsumer() {
                    public void accept(int page) { probeSeen[0] = String.valueOf(slotTable.getValueAt(0, 0)); }
                });
                AstListPage.bind(slotTable, slotPager, allB, 10);
                assert slotPager.getTotalCount() == 30
                        : "re-bind 后 total 应跟随新数据源=30, got " + slotPager.getTotalCount();
                slotPager.setCurrentPage(2);
                assert "新行11".equals(slotTable.getValueAt(0, 0))
                        : "re-bind 后翻页应只按新数据源切片, got " + slotTable.getValueAt(0, 0);
                assert "新行1".equals(probeSeen[0])
                        : "probe 在新 slice 执行前应看到 re-bind 首屏（旧 slice 已被移除）, got " + probeSeen[0];

                // —— 非 JComponent 自动 AstPanel 包装 ——
                AstListPage pageW = new AstListPage();
                Component legacy = new Canvas();
                pageW.setFilter(legacy);
                assert pageW.isAncestorOf(legacy) : "非 JComponent 应经 AstPanel 包装后进入层级";

                // —— null 参数与非法 pageSize 一律 IAE ——
                boolean threw = false;
                try { new AstListPage().setFilter(null); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "setFilter(null) 应 IAE"; threw = false;
                try { new AstListPage().setToolbar(null); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "setToolbar(null) 应 IAE"; threw = false;
                try { new AstListPage().setTable(null); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "setTable(null) 应 IAE"; threw = false;
                try { new AstListPage().setPagination(null); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "setPagination(null) 应 IAE"; threw = false;
                try { AstListPage.bind(null, bindPager, all, 10); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "bind(null table) 应 IAE"; threw = false;
                try { AstListPage.bind(bindTable, null, all, 10); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "bind(null pager) 应 IAE"; threw = false;
                try { AstListPage.bind(bindTable, bindPager, null, 10); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "bind(null rows) 应 IAE"; threw = false;
                try { AstListPage.bind(bindTable, bindPager, all, 0); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "bind(pageSize=0) 应 IAE"; threw = false;
                try { AstListPage.bind(bindTable, bindPager, all, -1); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "bind(pageSize=-1) 应 IAE";
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstListPage self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstListPage().selfCheck(); }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：列表。
     * ui 侧 org.swelement.ui.AstListPage extends 本类白得，无需重复声明。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.LIST;
    }
}
