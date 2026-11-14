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
        applyFirstMinimumSize();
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
     *
     * @param weight 权重，须在 [0.0, 1.0] 内
     * @throws IllegalArgumentException 如果 weight 越界
     */
    public void setResizeWeight(double weight) {
        if (weight < 0.0 || weight > 1.0)
            throw new IllegalArgumentException("resizeWeight must be in [0.0, 1.0]: " + weight);
        split.setResizeWeight(weight);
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
        applyFirstMinimumSize();
        ratioApplied = false;
        applyRatio();
    }

    /** 获取当前分栏方向。 */
    public int getOrientation() { return split.getOrientation(); }

    /**
     * 按当前方向重算首组件最小尺寸（遗留清理 2026-09-23：构造期冻结 → 每次换向重算）：
     * 水平→首（左）组件最小宽 {@value #MIN_FIRST_SIZE}px，高取其**当下**自然最小高；
     * 垂直→首（上）组件最小尺寸交还自然值（{@code setMinimumSize(null)} 后不再钳制），
     * 沿分隔轴的塌缩下限由组件自身最小尺寸语义决定。
     */
    private void applyFirstMinimumSize() {
        Component first = split.getLeftComponent();
        // 先清上次钳制，读组件"当下"的自然最小值——而非冻结构造期快照
        first.setMinimumSize(null);
        if (split.getOrientation() == JSplitPane.HORIZONTAL_SPLIT) {
            Dimension natural = first.getMinimumSize();
            first.setMinimumSize(new Dimension(MIN_FIRST_SIZE, natural.height));
        }
    }

    /** 分隔线主题化：底色 = borderBase（divider 由 L&F 自行着色，需显式跟随）。 */
    private void applyDividerTheme() {
        Color base = theme().getBorderBase();
        split.setBackground(base);
        if (split.getUI() instanceof BasicSplitPaneUI) {
            ((BasicSplitPaneUI) split.getUI()).getDivider().setBackground(base);
        }
    }

    /** 按当前方向把剩余空间按 resizeWeight 比例落到 divider 位置（仅在首次定尺寸时调用）。 */
    private void applyRatio() {
        int avail = (split.getOrientation() == JSplitPane.HORIZONTAL_SPLIT) ? getWidth() : getHeight();
        if (avail <= 0) return;
        ratioApplied = true;
        split.setDividerLocation((int) Math.round(avail * split.getResizeWeight()));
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
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstSplit self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstSplit(fixedPanel(300, 150), fixedPanel(300, 150)).selfCheck(); }
}
