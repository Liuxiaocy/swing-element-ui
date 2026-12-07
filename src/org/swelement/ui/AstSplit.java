package org.swelement.ui;

import org.swelement.core.theme.Theme;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import java.awt.*;

/**
 * 主从分栏 —— JSplitPane 的主题化包装（布局体系 T9）。
 *
 * 用法：
 *   AstSplit split = new AstSplit(treePanel, detailPanel); // 水平，默认比例 0.3
 *   split.setResizeWeight(0.4);                            // 可选：改默认比例（0.0~1.0）
 *   split.setOrientation(JSplitPane.VERTICAL_SPLIT);       // 可选：上下分栏
 *
 * 设计要点：
 *  - 1px 分隔线（dividerSize=1 + setBorder(null)），颜色取 {@code theme().getBorderBase()}，
 *    主题切换（onThemeUpdated）时刷新——分隔线与全库边框同色同宽
 *  - continuousLayout(true)：拖动实时重排；oneTouch 不开：保持 1px 极简分隔线
 *  - 首个（左）组件最小宽 {@value #MIN_FIRST_SIZE}px（setMinimumSize），拖动不再塌缩；
 *    垂直方向时首（上）组件最小尺寸交还其自然值，方向切换时重算（不冻结构造期快照）
 *  - 默认比例 0.3 在首次获得真实尺寸时按当前方向一次性应用（doLayout 钩子），
 *    之后交还用户拖动；resizeWeight 继续负责窗口缩放时的增量分配；
 *    同值 setOrientation 为无操作（不重播比例、不清用户拖动位）
 *  - 折叠族（W15-T3）：setFirstCollapsed/setSecondCollapsed/isCollapsed（记录折叠前
 *    分隔线位置、展开恢复）/setFirstMinimumSize/setSecondMinimumSize（显式覆盖钳制，
 *    null 恢复默认语义）/setInitialRatio（首显比例，默认 0.3 零变化）
 */
public class AstSplit extends AstContainerComponent {

    /** 默认分割比例：左/上（first）组件占 30%。 */
    public static final double DEFAULT_RESIZE_WEIGHT = 0.3;
    /** 水平方向首组件最小宽（垂直方向交还自然最小尺寸）（px）。 */
    public static final int MIN_FIRST_SIZE = 160;
    /** 分隔线宽（px）。 */
    public static final int DIVIDER_SIZE = 1;

    private final JSplitPane split;
    /** 默认比例是否已应用（首次获得真实尺寸时应用一次，此后不再干预用户拖动）。 */
    private boolean ratioApplied;
    /** 首显比例（W15-T3，默认 {@link #DEFAULT_RESIZE_WEIGHT} 零变化）：首次定尺寸一次性落位。 */
    private double initialRatio = DEFAULT_RESIZE_WEIGHT;
    /** first 折叠态（W15-T3）。 */
    private boolean firstCollapsed;
    /** second 折叠态（W15-T3）。 */
    private boolean secondCollapsed;
    /** 折叠前分隔线位置（恢复锚；-1 = 无记录）。 */
    private int lastUserDivider = -1;
    /** 用户显式 first 最小尺寸（null = 默认钳制语义；W15-T3）。 */
    private Dimension userFirstMin;
    /** 用户显式 second 最小尺寸（null = 自然值；W15-T3）。 */
    private Dimension userSecondMin;

    /**
     * 构造水平主从分栏，默认比例 first:second = 0.3:0.7。
     *
     * @param first  左/上组件，不能为 null
     * @param second 右/下组件，不能为 null
     * @throws IllegalArgumentException 如果 first 或 second 为 null
     */
    public AstSplit(Component first, Component second) {
        if (first == null) throw new IllegalArgumentException("first must not be null");
        if (second == null) throw new IllegalArgumentException("second must not be null");
        setLayout(new BorderLayout());
        split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, first, second);
        applyMinimums();
        split.setContinuousLayout(true);
        split.setOneTouchExpandable(false);
        split.setResizeWeight(DEFAULT_RESIZE_WEIGHT);
        split.setDividerSize(DIVIDER_SIZE);
        split.setBorder(null);
        split.setOpaque(false);
        applyDividerTheme();
        add(split, BorderLayout.CENTER);
    }

    /** 左/上组件（W11 getters；构造入参原引用——JComponent 直通，无包装层）。
     * @return first 组件 */
    public Component getFirstComponent() { return split.getLeftComponent(); }

    /** 右/下组件（W11 getters；构造入参原引用）。
     * @return second 组件 */
    public Component getSecondComponent() { return split.getRightComponent(); }

    /**
     * 设置窗口缩放时的增量分配权重（0.0=增量全给 second，1.0=全给 first）。
     * 同步更新首显比例 {@link #setInitialRatio}（W15-T3 耦合随修：首显比例历史上即
     * resizeWeight——applyRatio 旧实现按权重落位，AstTraceabilityView(0.6)/
     * AstMasterDetailView(0.4)/AstBomExplorerView/AstSpcAnalysisPage(0.55) 依赖首显
     * 按权重落位，同步保证零行为变化；显式 {@code setInitialRatio} 仅改首显、不动本权重）。
     *
     * @param weight 权重，须在 [0.0, 1.0] 内
     * @throws IllegalArgumentException 如果 weight 越界
     */
    public void setResizeWeight(double weight) {
        if (weight < 0.0 || weight > 1.0)
            throw new IllegalArgumentException("resizeWeight must be in [0.0, 1.0]: " + weight);
        split.setResizeWeight(weight);
        initialRatio = weight;   // 首显比例与既有权重耦合随修（W15-T3，见 javadoc）
    }

    /** 获取增量分配权重。 */
    public double getResizeWeight() { return split.getResizeWeight(); }

    /**
     * 设置分栏方向（沿用 {@link JSplitPane#HORIZONTAL_SPLIT}/{@link JSplitPane#VERTICAL_SPLIT}）。
     * 已有真实尺寸时立即按新方向重放当前比例，分隔线宽与主题色保持不变；
     * 首组件最小尺寸随方向重算（不冻结构造期快照）。
     * 同值调用为无操作——不重播比例、不清用户已拖动的分隔线位置
     * （遗留清理 2026-09-23：旧实现无条件重置 ratioApplied，同值调用会把用户拖动位打回 0.3）。
     *
     * @param orientation {@link JSplitPane#HORIZONTAL_SPLIT} 或 {@link JSplitPane#VERTICAL_SPLIT}
     */
    public void setOrientation(int orientation) {
        if (orientation == split.getOrientation()) return; // 同值早退：保护用户拖动位
        split.setOrientation(orientation);
        split.setDividerSize(DIVIDER_SIZE); // 部分 L&F 换向时会重置分隔线宽
        applyMinimums();
        ratioApplied = false;
        applyRatio();
    }

    /** 获取当前分栏方向。 */
    public int getOrientation() { return split.getOrientation(); }

    /**
     * 统一最小尺寸应用（W15-T3 由 applyFirstMinimumSize 扩展）：先清两侧钳制读「当下」
     * 自然值，再按优先级落位——水平默认 first 最小宽 {@value #MIN_FIRST_SIZE}px（既有
     * 语义不变；垂直交还自然值）→ 用户显式 {@link #setFirstMinimumSize}/
     * {@link #setSecondMinimumSize} 覆盖 → 折叠态（{@link #setFirstCollapsed}/
     * {@link #setSecondCollapsed}）钳零优先级最高（展开时上面各分支自动恢复）。
     */
    private void applyMinimums() {
        Component first = split.getLeftComponent();
        Component second = split.getRightComponent();
        // 先清上次钳制，读组件"当下"的自然最小值——而非冻结构造期快照
        first.setMinimumSize(null);
        second.setMinimumSize(null);
        if (split.getOrientation() == JSplitPane.HORIZONTAL_SPLIT) {
            Dimension natural = first.getMinimumSize();
            if (userFirstMin != null) first.setMinimumSize(new Dimension(userFirstMin));
            else first.setMinimumSize(new Dimension(MIN_FIRST_SIZE, natural.height));
        } else if (userFirstMin != null) {
            first.setMinimumSize(new Dimension(userFirstMin));
        }
        if (userSecondMin != null) second.setMinimumSize(new Dimension(userSecondMin));
        // 折叠态钳零（最高优先级——折叠沿最小尺寸塌缩到 0，展开时恢复）
        if (firstCollapsed) first.setMinimumSize(new Dimension(0, 0));
        if (secondCollapsed) second.setMinimumSize(new Dimension(0, 0));
    }

    // ==================== 折叠族（W15-T3） ====================

    /**
     * 设置首显比例（W15-T3）：首次获得真实尺寸时按此比例一次性落位（{@code 0.0=first
     * 全让给 second，1.0=second 全让给 first}），默认 {@link #DEFAULT_RESIZE_WEIGHT}
     * （0.3，零变化）。窗口缩放时的增量分配仍由 {@link #setResizeWeight} 负责。
     * 尚未定尺寸时设置仅在首显生效；已定尺寸（首显已应用）时立即按当前方向重放。
     *
     * @param ratio 首显比例，须在 [0.0, 1.0] 内
     * @throws IllegalArgumentException 如果 ratio 越界
     */
    public void setInitialRatio(double ratio) {
        if (ratio < 0.0 || ratio > 1.0)
            throw new IllegalArgumentException("initialRatio must be in [0.0, 1.0]: " + ratio);
        initialRatio = ratio;
        applyRatio();   // 未定尺寸时 avail<=0 直返（首显生效）；已定尺寸立即重放
    }

    /** @return 首显比例（默认 {@link #DEFAULT_RESIZE_WEIGHT}，W15-T3） */
    public double getInitialRatio() { return initialRatio; }

    /**
     * 折叠/展开 first（左/上）组件（W15-T3）：折叠即分隔线推到 0（first 宽/高归零），
     * 折叠前的分隔线位置被记录、展开时恢复；折叠态下 first 最小尺寸钳零（展开恢复
     * 用户钳制或默认 {@link #MIN_FIRST_SIZE} 语义）。同值调用无操作。
     *
     * @param collapsed true 折叠，false 展开
     */
    public void setFirstCollapsed(boolean collapsed) {
        setCollapsedSide(true, collapsed);
    }

    /**
     * 折叠/展开 second（右/下）组件（W15-T3）：折叠即分隔线推到最大位置（second 宽/高
     * 归零），折叠前的分隔线位置被记录、展开时恢复；折叠态下 second 最小尺寸钳零。
     * 同值调用无操作。
     *
     * @param collapsed true 折叠，false 展开
     */
    public void setSecondCollapsed(boolean collapsed) {
        setCollapsedSide(false, collapsed);
    }

    /**
     * 是否有任一侧处于折叠态（W15-T3）。
     *
     * @return first 或 second 折叠时返回 true
     */
    public boolean isCollapsed() { return firstCollapsed || secondCollapsed; }

    /**
     * 设置 first 最小尺寸（W15-T3）：覆盖水平默认 {@link #MIN_FIRST_SIZE} 钳制（垂直
     * 交还自然值的既有语义同样被覆盖）；{@code null} 恢复默认语义（水平钳制/垂直自然）。
     * 折叠态钳零优先级最高——展开后本设置重新生效。
     *
     * @param min 最小尺寸（防御性拷贝）；null = 恢复默认语义
     */
    public void setFirstMinimumSize(Dimension min) {
        userFirstMin = min == null ? null : new Dimension(min);
        applyMinimums();
        split.revalidate();
        split.repaint();
    }

    /**
     * 设置 second 最小尺寸（W15-T3）：second 默认无钳制（自然最小值），本设置显式覆盖；
     * {@code null} 交还自然值。折叠态钳零优先级最高。
     *
     * @param min 最小尺寸（防御性拷贝）；null = 交还自然值
     */
    public void setSecondMinimumSize(Dimension min) {
        userSecondMin = min == null ? null : new Dimension(min);
        applyMinimums();
        split.revalidate();
        split.repaint();
    }

    /** 折叠/展开单侧（内部）：记录/恢复折叠前分隔线位置 + 最小尺寸钳制切换。 */
    private void setCollapsedSide(boolean firstSide, boolean collapsed) {
        if (firstSide ? firstCollapsed == collapsed : secondCollapsed == collapsed) return;
        if (firstSide) firstCollapsed = collapsed;
        else secondCollapsed = collapsed;
        applyMinimums();
        if (collapsed) {
            lastUserDivider = split.getDividerLocation();
            collapseNow();
        } else {
            restoreDivider();
        }
        split.revalidate();
        split.repaint();
    }

    /** 立即落位折叠态：first → 0；second → 最大分隔位置（未定尺寸时交给 applyRatio 兜底）。 */
    private void collapseNow() {
        int avail = (split.getOrientation() == JSplitPane.HORIZONTAL_SPLIT) ? getWidth() : getHeight();
        if (avail <= 0) return;
        if (firstCollapsed) {
            split.setDividerLocation(0);
        } else if (secondCollapsed) {
            int max = split.getMaximumDividerLocation();
            split.setDividerLocation(Math.max(0, max));
        }
    }

    /** 展开恢复：回到折叠前位置（无记录时按首显比例）；两侧仍折叠时不干预。 */
    private void restoreDivider() {
        if (firstCollapsed || secondCollapsed) return;   // 另一侧仍折叠——保持现状
        int avail = (split.getOrientation() == JSplitPane.HORIZONTAL_SPLIT) ? getWidth() : getHeight();
        if (avail <= 0) return;
        int target = lastUserDivider >= 0
                ? lastUserDivider
                : (int) Math.round(avail * initialRatio);
        split.setDividerLocation(target);
    }

    /** 分隔线主题化：底色 = borderBase（divider 由 L&F 自行着色，需显式跟随）。 */
    private void applyDividerTheme() {
        if (split == null) return;   // 构造未完成的孤儿监听器（构造抛出后残留）——无分隔条可着色
        Color base = theme().getBorderBase();
        split.setBackground(base);
        if (split.getUI() instanceof BasicSplitPaneUI) {
            ((BasicSplitPaneUI) split.getUI()).getDivider().setBackground(base);
        }
    }

    /**
     * 按当前方向把剩余空间按首显比例落到 divider 位置（首次定尺寸或换向重放/显式
     * setInitialRatio 时调用；W15-T3 起比例源 = {@link #initialRatio}，默认
     * {@link #DEFAULT_RESIZE_WEIGHT} 与旧 resizeWeight 落位逐位一致；折叠态钳位）。
     */
    private void applyRatio() {
        int avail = (split.getOrientation() == JSplitPane.HORIZONTAL_SPLIT) ? getWidth() : getHeight();
        if (avail <= 0) return;
        ratioApplied = true;
        int loc = (int) Math.round(avail * initialRatio);
        if (firstCollapsed) loc = 0;
        else if (secondCollapsed) loc = Math.max(0, split.getMaximumDividerLocation());
        split.setDividerLocation(loc);
    }

    @Override public void doLayout() {
        super.doLayout();
        if (!ratioApplied) applyRatio();
    }

    @Override protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        applyDividerTheme();
        repaint();
    }

    /** 构造定尺寸测试面板。 */
    private static JPanel fixedPanel(int w, int h) {
        JPanel p = new JPanel();
        p.setPreferredSize(new Dimension(w, h));
        return p;
    }

    /**
     * 自检：divider 宽 1、默认比例 0.3（getResizeWeight + dividerLocation ≈ 0.3W±2）、
     * setResizeWeight 越界 IAE、垂直方向可用、首组件最小宽、分隔线主题色、
     * 首组件最小尺寸按方向重算、同值 setOrientation 不清用户拖动位。
     */
    @Override protected void selfCheck() {
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            // —— W11 getters 钉：getFirst/SecondComponent 同引用 ——
            JPanel w11first = fixedPanel(100, 50);
            JPanel w11second = fixedPanel(100, 50);
            AstSplit w11sp = new AstSplit(w11first, w11second);
            assert w11sp.getFirstComponent() == w11first : "getFirstComponent 同引用";
            assert w11sp.getSecondComponent() == w11second : "getSecondComponent 同引用";

            JFrame f = new JFrame();
            try {
                final AstSplit s = new AstSplit(fixedPanel(300, 150), fixedPanel(300, 150));
                f.setContentPane(s);
                f.setSize(900, 600);
                f.setVisible(true);
                f.validate(); // 强制同步一轮：确保 doLayout 里应用的比例已落位
                int w = s.getWidth();

                // —— 默认比例 0.3 ——
                assert Math.abs(s.getResizeWeight() - DEFAULT_RESIZE_WEIGHT) < 1e-9
                        : "默认 resizeWeight 应为 0.3, got " + s.getResizeWeight();
                assert Math.abs(s.split.getDividerLocation() - Math.round(w * DEFAULT_RESIZE_WEIGHT)) <= 2
                        : "dividerLocation 应 ≈0.3W(" + Math.round(w * DEFAULT_RESIZE_WEIGHT)
                          + "), got " + s.split.getDividerLocation();
                Component first = s.split.getLeftComponent();
                Component second = s.split.getRightComponent();
                assert Math.abs(first.getWidth() - Math.round(w * DEFAULT_RESIZE_WEIGHT)) <= 2
                        : "first 宽应 ≈0.3W, got " + first.getWidth() + "/" + w;

                // —— divider 物理宽 1 ——
                assert s.split.getDividerSize() == DIVIDER_SIZE
                        : "dividerSize 应为 1, got " + s.split.getDividerSize();
                int gap = second.getX() - (first.getX() + first.getWidth());
                assert gap == DIVIDER_SIZE : "divider 物理宽应 1, got " + gap;

                // —— 分隔线主题色 ——
                assert s.split.getBackground().equals(theme().getBorderBase())
                        : "split 背景应为 borderBase, got " + s.split.getBackground();
                if (s.split.getUI() instanceof BasicSplitPaneUI) {
                    assert ((BasicSplitPaneUI) s.split.getUI()).getDivider().getBackground()
                            .equals(theme().getBorderBase())
                            : "divider 背景应为 borderBase, got "
                              + ((BasicSplitPaneUI) s.split.getUI()).getDivider().getBackground();
                }

                // —— 首组件最小宽 ——
                assert first.getMinimumSize().width == MIN_FIRST_SIZE
                        : "first 最小宽应 " + MIN_FIRST_SIZE + ", got " + first.getMinimumSize().width;

                // —— setResizeWeight 越界 IAE ——
                boolean threw = false;
                try { s.setResizeWeight(1.5); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "setResizeWeight(1.5) 应 IAE"; threw = false;
                try { s.setResizeWeight(-0.1); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "setResizeWeight(-0.1) 应 IAE";

                // —— 垂直方向可用：first 在上、≈0.3H、横向吃满、分隔线仍 1px ——
                s.setOrientation(JSplitPane.VERTICAL_SPLIT);
                f.validate();
                assert s.getOrientation() == JSplitPane.VERTICAL_SPLIT : "方向应为 VERTICAL";
                int h = s.getHeight();
                assert Math.abs(s.split.getDividerLocation() - Math.round(h * DEFAULT_RESIZE_WEIGHT)) <= 2
                        : "垂直 dividerLocation 应 ≈0.3H, got " + s.split.getDividerLocation();
                assert first.getWidth() == w : "垂直时 first 应横向吃满, got " + first.getWidth() + "/" + w;
                int vgap = second.getY() - (first.getY() + first.getHeight());
                assert vgap == DIVIDER_SIZE : "垂直 divider 物理宽应 1, got " + vgap;

                // —— 首组件最小尺寸按方向重算（遗留清理 2026-09-23）：——
                // 垂直：首（上）组件最小尺寸交还自然值（不再钳制 160 宽 / 不再冻结构造期高）
                Dimension natMin = fixedPanel(300, 150).getMinimumSize();
                Dimension firstMin = first.getMinimumSize();
                assert firstMin.width == natMin.width && firstMin.height == natMin.height
                        : "垂直方向首组件最小尺寸应交还自然值 " + natMin + ", got " + firstMin;

                // —— 切回水平：比例重放 + 最小宽重算 ——
                s.setOrientation(JSplitPane.HORIZONTAL_SPLIT);
                f.validate();
                assert Math.abs(s.split.getLeftComponent().getWidth()
                        - Math.round(s.getWidth() * DEFAULT_RESIZE_WEIGHT)) <= 2
                        : "切回水平后 first 宽应 ≈0.3W, got " + s.split.getLeftComponent().getWidth();
                assert first.getMinimumSize().width == MIN_FIRST_SIZE
                        : "切回水平后首组件最小宽应重算为 " + MIN_FIRST_SIZE
                          + ", got " + first.getMinimumSize().width;

                // —— 同值方向早退（遗留清理 2026-09-23）：不重播比例、不清用户拖动位 ——
                s.split.setDividerLocation(s.split.getDividerLocation() + 100); // 模拟用户拖动
                int dragged = s.split.getDividerLocation();
                s.setOrientation(JSplitPane.HORIZONTAL_SPLIT); // 同值
                f.validate();
                assert s.getOrientation() == JSplitPane.HORIZONTAL_SPLIT : "方向应保持 HORIZONTAL";
                assert s.split.getDividerLocation() == dragged
                        : "同值 setOrientation 不得重播比例清掉用户拖动位, got "
                          + s.split.getDividerLocation() + " expected " + dragged;
            } finally { f.dispose(); }

            // —— W15-T3 折叠族：setInitialRatio / setFirst·SecondCollapsed / isCollapsed /
            //    setFirst·SecondMinimumSize ——（同岛续跑：EDT 纪律一致）
            AstSplit sp15 = new AstSplit(fixedPanel(300, 150), fixedPanel(300, 150));
            // setResizeWeight 同步首显比例（W15-T3 耦合随修回归钉——AstTraceabilityView
            // 0.6 等既有调用方依赖首显按权重落位，首跑门禁红已实证此耦合承重）
            AstSplit spRw = new AstSplit(fixedPanel(300, 150), fixedPanel(300, 150));
            spRw.setResizeWeight(0.6);
            assert Math.abs(spRw.getInitialRatio() - 0.6) < 1e-9
                    : "setResizeWeight 应同步首显比例（既有调用方零行为变化）, got "
                      + spRw.getInitialRatio();
            sp15.setInitialRatio(0.6);
            assert Math.abs(sp15.getInitialRatio() - 0.6) < 1e-9 : "getInitialRatio 读回";
            boolean threw15 = false;
            try { sp15.setInitialRatio(1.5); } catch (IllegalArgumentException e) { threw15 = true; }
            assert threw15 : "setInitialRatio(1.5) 应 IAE"; threw15 = false;
            try { sp15.setInitialRatio(-0.1); } catch (IllegalArgumentException e) { threw15 = true; }
            assert threw15 : "setInitialRatio(-0.1) 应 IAE";
            JFrame f15 = new JFrame();
            try {
                f15.setContentPane(sp15);
                f15.setSize(900, 600);
                f15.setVisible(true);
                f15.validate();
                int w15 = sp15.getWidth();
                // 首显比例 0.6（未 applyRatio 前设置——首次定尺寸按 initialRatio 落位）
                assert Math.abs(sp15.split.getDividerLocation() - Math.round(w15 * 0.6)) <= 2
                        : "setInitialRatio(0.6) 首显比例应落位 ≈0.6W(" + Math.round(w15 * 0.6)
                          + "), got " + sp15.split.getDividerLocation();
                // setFirstCollapsed(true)：first 宽 0 + isCollapsed 读回
                sp15.setFirstCollapsed(true);
                f15.validate();
                assert sp15.isCollapsed() : "isCollapsed 读回（first 折叠）";
                assert sp15.split.getLeftComponent().getWidth() == 0
                        : "first 折叠后宽应为 0, got " + sp15.split.getLeftComponent().getWidth();
                // setFirstCollapsed(false)：展开回折叠前位置（≈0.6W）
                sp15.setFirstCollapsed(false);
                f15.validate();
                assert Math.abs(sp15.split.getLeftComponent().getWidth() - Math.round(w15 * 0.6)) <= 2
                        : "展开应回到折叠前位置 ≈0.6W, got " + sp15.split.getLeftComponent().getWidth();
                assert !sp15.isCollapsed() : "展开后 isCollapsed 应 false";
                // setSecondCollapsed(true)：second 宽 0
                sp15.setSecondCollapsed(true);
                f15.validate();
                assert sp15.isCollapsed() : "isCollapsed 读回（second 折叠）";
                assert sp15.split.getRightComponent().getWidth() == 0
                        : "second 折叠后宽应为 0, got " + sp15.split.getRightComponent().getWidth();
                sp15.setSecondCollapsed(false);
                f15.validate();
                assert sp15.split.getRightComponent().getWidth() == w15
                        - Math.round(w15 * 0.6) - DIVIDER_SIZE
                        : "second 展开应占剩余宽度, got " + sp15.split.getRightComponent().getWidth()
                          + " expect " + (w15 - Math.round(w15 * 0.6) - DIVIDER_SIZE);
                // setFirstMinimumSize：用户覆盖钳制 / null 恢复默认 MIN_FIRST_SIZE
                sp15.setFirstMinimumSize(new Dimension(200, 50));
                assert sp15.split.getLeftComponent().getMinimumSize().equals(new Dimension(200, 50))
                        : "setFirstMinimumSize 应覆盖默认钳制, got "
                          + sp15.split.getLeftComponent().getMinimumSize();
                sp15.setFirstMinimumSize(null);
                assert sp15.split.getLeftComponent().getMinimumSize().width == MIN_FIRST_SIZE
                        : "setFirstMinimumSize(null) 应回落默认钳制 " + MIN_FIRST_SIZE + ", got "
                          + sp15.split.getLeftComponent().getMinimumSize().width;
                // setSecondMinimumSize：默认自然值 → 用户覆盖 → null 交还自然值
                Dimension secondNatural = fixedPanel(300, 150).getMinimumSize();
                sp15.setSecondMinimumSize(new Dimension(90, 40));
                assert sp15.split.getRightComponent().getMinimumSize().equals(new Dimension(90, 40))
                        : "setSecondMinimumSize 应生效, got "
                          + sp15.split.getRightComponent().getMinimumSize();
                sp15.setSecondMinimumSize(null);
                assert sp15.split.getRightComponent().getMinimumSize().equals(secondNatural)
                        : "setSecondMinimumSize(null) 应回自然值 " + secondNatural + ", got "
                          + sp15.split.getRightComponent().getMinimumSize();
            } finally { f15.dispose(); }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstSplit self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstSplit(fixedPanel(300, 150), fixedPanel(300, 150)).selfCheck(); }
}
