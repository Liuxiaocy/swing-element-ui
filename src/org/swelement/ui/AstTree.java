package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstInteractiveComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 树形控件 — Element UI Tree 的 Java 实现。
 * TreeNode 模型（带 children、expanded、selected），递归绘制；▶/▼ 展开图标。
 * 支持节点选中、连接线、自定义图标回调；折叠/展开为瞬时切换（无高度过渡动画）。
 * 可选复选模式（{@link #setCheckable(boolean)}，WebLaF TreeCheckingModel 语义）：
 * 每行前三态复选框，勾父全选子、子全勾父自动勾、部分子勾 = 父半选；勾选状态
 * 独立于节点数据模型（外部集合登记，不写 {@link TreeNode} 字段）。
 *
 * 用法：
 * <pre>{@code
 *   AstTree.TreeNode root = new AstTree.TreeNode("系统管理");
 *   AstTree.TreeNode users = new AstTree.TreeNode("用户", true);
 *   users.addChild(new AstTree.TreeNode("管理员"));
 *   users.addChild(new AstTree.TreeNode("普通用户"));
 *   root.addChild(users);
 *   root.addChild(new AstTree.TreeNode("角色管理"));
 *   AstTree tree = new AstTree(root);
 *   tree.addNodeClickListener(node -> System.out.println("点击: " + node.label));
 * }</pre>
 *
 * 设计要点：
 * - 扁平化渲染：将可见节点（根+已展开祖先的后代）按 DFS 序转为列表，记录 depth。
 * - 每行 ROW_H=26，可滚动。
 * - 展开图标 ▶/▼ 绘制在 depth*INDENT + 8 处；标签紧随其后。
 * - 选中行（S-8 选中态语言统一）：#ECF5FF 系浅底 + primary 派生文字 + 2px 左指示条；
 *   hover 用 PRIMARY 半透明覆盖。
 * - 折叠/展开为瞬时切换（行立即加入/移除扁平列表，无高度过渡动画）。
 */
public class AstTree extends AstInteractiveComponent {

    /** 当前行高（px，随档位 34/26/22；2026-10-05 实现合理性审查补充）。 */
    public int getRowHeight() { return rowH; }

    /** 层级虚线连接线开关（评审批 D）：默认关闭（EP 默认无连接线）。 */
    private boolean showGuideLines = false;

    /**
     * 设置层级虚线连接线开关（评审批 D）。默认关闭；开启后每行左侧绘制 2×2 虚线连接线。
     *
     * @param b true 显示虚线连接线
     */
    public void setShowGuideLines(boolean b) { this.showGuideLines = b; repaint(); }

    /**
     * 查询层级虚线连接线开关。
     *
     * @return true 显示虚线
     */
    public boolean isShowGuideLines() { return showGuideLines; }
    // --- Node model ---
    /**
     * 树节点数据模型。
     * 支持子节点管理、展开/折叠状态、选中状态以及自由数据字段。
     */
    public static final class TreeNode {
        public String label;
        private final List<TreeNode> children = new ArrayList<TreeNode>();
        boolean expanded;
        boolean selected;
        /** 懒装载标记（W2-4）：有子未载——画箭头，首次展开经 ChildLoader 取子。 */
        boolean lazyChildren;
        public Object userObject; // 自由数据

        /**
         * 创建树节点。
         * @param label 节点显示文本，不能为 null
         * @throws IllegalArgumentException 如果 label 为 null
         */
        public TreeNode(String label) {
            if (label == null) throw new IllegalArgumentException("label must not be null");
            this.label = label;
        }
        /**
         * 添加子节点。
         * @param c 子节点，不能为 null
         * @throws IllegalArgumentException 如果 c 为 null
         */
        public void addChild(TreeNode c) {
            if (c == null) throw new IllegalArgumentException("child must not be null");
            children.add(c);
        }
        /**
         * 返回子节点列表（只读）。
         *
         * @return 子节点列表
         */
        public List<TreeNode> getChildren() { return children; }
        /**
         * 判断当前节点是否有子节点。
         *
         * @return 有子节点返回 true，否则返回 false
         */
        public boolean hasChildren() { return lazyChildren || !children.isEmpty(); }
        /**
         * 判断当前节点是否处于展开状态。
         *
         * @return 展开状态返回 true，否则返回 false
         */
        public boolean isExpanded() { return expanded; }
        /**
         * 设置当前节点的展开/折叠状态。
         *
         * @param e 目标展开状态；true 表示展开、false 表示折叠
         */
        public void setExpanded(boolean e) { this.expanded = e; }
        /**
         * 判断当前节点是否处于选中状态。
         *
         * @return 选中状态返回 true，否则返回 false
         */
        public boolean isSelected() { return selected; }
        /**
         * 设置当前节点的选中状态。
         *
         * @param s 目标选中状态；true 表示选中、false 表示取消选中
         */
        public void setSelected(boolean s) { this.selected = s; }
        /**
         * 标记本节点为「有子未载」（懒装载，W2-4）：置位后 hasChildren 为 true（画展开箭头），
         * 首次展开（点击箭头 / 双击 / 键盘 →）触发 ChildLoader 取子；装载完成自动清除。
         * @param b 是否有未载子节点
         */
        public void setLazyChildren(boolean b) { this.lazyChildren = b; }
        /**
         * 是否为「有子未载」状态（懒装载）。
         * @return true 表示子节点尚未装载
         */
        public boolean isLazyChildren() { return lazyChildren; }
    }

    /**
     * 节点语义类型（批六追加 B1）：{@link #setNodeStyler} 的返回类型，
     * 映射到与 AstTag 五类型同源的主题类型色 token
     * （PRIMARY→primary、SUCCESS→success、WARNING→warning、DANGER→danger、INFO→info，
     * 同 AstTag 的类型色映射口径），绘制为节点前置类型点 + 类型语义深墨文字。
     */
    public enum NodeKind { PRIMARY, SUCCESS, WARNING, DANGER, INFO }

    // --- Fields ---
    private TreeNode root;
    private Consumer<TreeNode> nodeClickListener;
    /** II5 节点双击回调（null=未设置）。 */
    private Consumer<TreeNode> nodeDoubleClickListener;
    /** II5 节点右键菜单提供器（null=未设置且右键透传）。 */
    private java.util.function.Function<TreeNode, AstContextMenu> nodeContextMenuProvider;
    private Consumer<TreeNode> nodeToggleListener;
    /** A5：节点点击多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<TreeNode>> nodeClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<TreeNode>>();
    /** A5：节点双击多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<TreeNode>> nodeDoubleClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<TreeNode>>();
    /** A5：节点展开/折叠多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<TreeNode>> nodeToggleListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<TreeNode>>();
    // --- 节点级渲染定制（批六追加 B1） ---
    /** 节点 styler：userObject → NodeKind（未设 / userObject 为 null / 返回 null = 默认墨色现状）。 */
    private Function<Object, NodeKind> nodeStyler;
    /** 节点显示文案 formatter：userObject → 文案（未设 / userObject 为 null / 返回 null = 回退 node.label）。 */
    private Function<Object, String> nodeLabelFormatter;
    /** 节点自定义色（批三 setNodeColor；IdentityHashMap——TreeNode 无 equals 语义按实例同一定位）。
     *  渲染走 B1 类型点同通道：色点 + 对实际行底派生 AA 墨。 */
    private final java.util.IdentityHashMap<TreeNode, Color> nodeColors =
            new java.util.IdentityHashMap<TreeNode, Color>();
    /** 类型点直径（px）：画在标签前缀位（expander 列之后的文字起点，不与 ▶/▼ 冲突）。 */
    private static final int KIND_DOT_D = 6;
    /** 类型点与标签文字的间距（px）。 */
    private static final int KIND_DOT_GAP = 4;
    // 扁平化后的可见节点行
    private final List<FlatRow> flatRows = new ArrayList<FlatRow>();

    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    private static final int[] TIER_ROW_H = {34, 26, 22};
    private Font tierFont(int t) {
        return t == SIZE_LARGE ? theme().getFontBase() : theme().getFontSmall();
    }
    private int tier = SIZE_DEFAULT;
    private int rowH = 26;
    private Font nodeFont;
    private static final int INDENT = 20;       // 每级缩进
    private static final int EXPANDER_W = 16;    // 展开图标宽度
    private static final int LEFT_PAD = 4;       // 左侧基础内边距
    private static final int MAX_VISIBLE_ROWS_DEFAULT = 12;

    private int hoverIndex = -1;
    /** hover 动画当前作用的行（M3#16 脏区供应商用）：hoverIndex 置 -1（移出）后淡出
     *  动画仍作用在原行——行号须独立记忆，不随 hoverIndex 清空。 */
    private int hoverBandRow = -1;
    /** 行级交互禁用谓词（包内可见：兄弟组件 AstTreeSelect 标记弹层里不可选的节点；null = 全部行可交互）。 */
    private java.util.function.Predicate<TreeNode> rowDisabled;

    // --- 复选模式（WebLaF TreeCheckingModel 语义，mac 批 4） ---
    /** 复选框边长（px），与 AstTriStateCheckBox.BOX 一致 */
    static final int CHECK_BOX = 16;
    /** 复选框与展开图标 / 标签的间距（px） */
    private static final int CHECK_GAP = 4;
    /** 是否开启复选模式（默认关闭，关闭时行为与原版逐像素零变化） */
    private boolean checkable = false;
    /**
     * 已勾选节点集合（IdentityHashSet 语义——TreeNode 未覆写 equals）。
     * 独立于 TreeNode 数据模型：仅叶子/被显式勾选的子树成员在此登记，
     * 父节点状态一律由子节点派生（见 {@link #checkStateOf}）。
     */
    private final java.util.HashSet<TreeNode> checkedNodes = new java.util.HashSet<TreeNode>();
    /** 三态派生缓存（批二十二性能清偿：原 paint 每可见行每帧递归整棵子树 O(行×子树)）；
     *  勾选集或根结构变更时整体失效（checkEpoch 递增），IdentityHashMap 键随节点 GC。 */
    private final java.util.IdentityHashMap<TreeNode, CheckState> checkCache =
            new java.util.IdentityHashMap<TreeNode, CheckState>();
    private int checkEpoch = -1;
    private int cacheEpoch = -2;   // 与 checkEpoch 恒不等的首值（强制首算）
    /** 勾选变化监听器列表 */
    private final List<Consumer<TreeNode>> checkListeners = new ArrayList<Consumer<TreeNode>>();

    /** 节点勾选三态：未选 / 半选（部分子节点勾选）/ 已选 */
    enum CheckState { UNCHECKED, PARTIAL, CHECKED }

    /** 初始化组件：注册 hover 动画（M3#16：行带脏区）。 */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut, this::hoverRowDirtyBounds);
    }

    /**
     * hover 行带脏区（M3#16，"hover" 通道）：hover 淡染底 + 行墨 lerp 全限在 hover 行带内
     * （与 paintRow 同几何：y = 行号×rowH + 2，全组件宽）。原地 alpha 类——单 bounds 即可，
     * 行迁移（A→B）的旧行带由管理器 per-channel 并集记忆覆盖。
     *
     * @return 行带矩形；未布局/无 hover 记忆返回 null（整绘兜底）
     */
    Rectangle hoverRowDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0 || hoverBandRow < 0
                || hoverBandRow >= flatRows.size()) return null;
        return new Rectangle(0, hoverBandRow * rowH + 2, getWidth(), rowH);
    }

    /**
     * 构造函数。
     * @param root 树根节点，不能为 null
     * @throws IllegalArgumentException 如果 root 为 null
     */
    public AstTree(TreeNode root) {
        if (root == null) throw new IllegalArgumentException("root must not be null");
        this.root = root;
        // 根节点默认展开（仅首次挂根——与 setRoot 同口径；rebuild 不再强制，见 rebuildFlatRows）
        if (this.root.hasChildren()) this.root.setExpanded(true);
        invalidateCheckCache();
        rebuildFlatRows();
        applyTier();
        // 焦点由基类 AstInteractiveComponent.installKeyboardSupport() 统一设置
        addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) {
                // 批 B：置 -1 前记忆原行——淡出期间 paint 判定消费 hoverBandRow（渐出仍作用原行）
                if (hoverIndex >= 0) hoverBandRow = hoverIndex;
                hoverIndex = -1;
                anim.goTo("hover", 0f);
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                int idx = rowAtPoint(e.getPoint());
                // 行级禁用行不参与 hover 高亮（2026-11-27）
                if (idx >= 0 && idx < flatRows.size() && isRowDisabled(flatRows.get(idx).node)) idx = -1;
                if (idx != hoverIndex) {
                    hoverIndex = idx;
                    if (idx >= 0) hoverBandRow = idx;   // M3#16：淡出（idx<0）沿用原行记忆
                    anim.goTo("hover", idx >= 0 ? 1f : 0f);
                }
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (!AstTree.this.isEnabled()) return;   // 二审：禁用态不可交互
                Point p = e.getPoint();
                int idx = rowAtPoint(p);
                if (idx < 0 || idx >= flatRows.size()) return;
                FlatRow row = flatRows.get(idx);
                int expX = LEFT_PAD + row.depth * INDENT;
                int expW = EXPANDER_W;
                // 复选模式：复选框命中优先于展开/选中（仅 checkable 开启时，关闭零变化）
                if (checkable) {
                    int cbX = checkboxX(row.depth);
                    if (p.x >= cbX && p.x <= cbX + CHECK_BOX) {
                        // 行级禁用行的复选框不可点（2026-11-27）
                        if (!isRowDisabled(row.node)) toggleCheck(row.node);
                        return;
                    }
                }
                boolean clickedExpander = row.node.hasChildren()
                    && p.x >= expX && p.x <= expX + expW;
                if (SwingUtilities.isRightMouseButton(e)) {
                    // II5 右键：有 provider 才拦截弹出节点菜单，否则透传
                    if (nodeContextMenuProvider != null) {
                        AstContextMenu menu = nodeContextMenuProvider.apply(row.node);
                        if (menu != null) menu.show(AstTree.this, e.getX(), e.getY());
                    }
                    return;
                }
                if (clickedExpander) {
                    toggleNode(row.node);
                    if (nodeToggleListener != null) nodeToggleListener.accept(row.node);                               // legacy 槽先（原体）
                    for (java.util.function.Consumer<TreeNode> l : nodeToggleListeners.snapshot()) l.accept(row.node);   // A5 多播
                } else if (isRowDisabled(row.node)) {
                    // 行级禁用行的标签区点击：无动作——不选中、不派发单击/双击回调（2026-11-27）；
                    // 展开钮走上一分支照常可点（禁用的分支节点其子级可能可选）
                } else if (e.getClickCount() == 2 && (nodeDoubleClickListener != null || nodeDoubleClickListeners.liveCount() > 0)) {
                    // II5 双击：select + 双击回调（单击回调不触发，语义与 clickCount 分流）
                    // A5：分支条件扩容（legacy 或多播任一在册即入），legacy 行内加回空判——原语义逐字不变
                    selectNode(row.node);
                    if (nodeDoubleClickListener != null) nodeDoubleClickListener.accept(row.node);                     // legacy 槽先（原体）
                    for (java.util.function.Consumer<TreeNode> l : nodeDoubleClickListeners.snapshot()) l.accept(row.node);   // A5 多播
                } else {
                    // select
                    selectNode(row.node);
                    if (nodeClickListener != null) nodeClickListener.accept(row.node);                                 // legacy 槽先（原体）
                    for (java.util.function.Consumer<TreeNode> l : nodeClickListeners.snapshot()) l.accept(row.node);   // A5 多播
                }
            }
        });
    }

    // --- 行级交互禁用（2026-11-27；包内可见——AstTreeSelect 弹层不可选节点的底层支撑） ---

    /**
     * 该行节点是否被行级交互禁用谓词命中（null 安全；谓词每次求值，运行时变更即时生效）。
     *
     * @param n 行节点
     * @return true = 该行为交互禁用行
     */
    boolean isRowDisabled(TreeNode n) {
        return n != null && rowDisabled != null && rowDisabled.test(n);
    }

    /**
     * 行级禁用行的标签墨（AstSelect 禁用选项 disabledInk 同式）：light 沿用禁用项占位灰惯例
     * （textPlaceholder=#C0C4CC，WCAG 不要求禁用控件）；dark 派生 fadeUntilContrast(textRegular,
     * fillBlank, 4.5)——深底上浅灰不可读，派生后仍「比常规文字淡」且 ≥4.5:1。
     *
     * @return 当前主题下禁用行的标签墨
     */
    Color rowDisabledInk() {
        if (!theme().isDark()) return theme().getTextPlaceholder();
        return ElementTheme.fadeUntilContrast(theme().getTextRegular(), theme().getFillBlank(), 4.5f);
    }

    /**
     * 设置行级交互禁用谓词（包内可见）：{@code test} 为 true 的行——标签静音渲染、不参与 hover
     * 高亮、点击标签区不选中也不派发点击回调（展开钮照常可点：禁用的分支节点其子级可能可选）、
     * 复选框不可点、键盘导航绕开（↑↓ 跳过、→ 落到首个可交互子节点、← 回到最近的可交互祖先）。
     * 整树 {@link #setEnabled(boolean)} 之外的第一处节点级概念，供兄弟组件 AstTreeSelect 标记
     * 弹层里不可选的节点（此前无此通道，禁用节点在弹层里与普通行无异）。
     * 谓词每次求值：运行时变更后调 {@link #refreshRowDisabled()} 让静音渲染与 hover 高亮即时跟进
     * （本方法替换谓词时已自动调用）。传 null 清除（恢复全部行可交互）。
     *
     * @param p 行级禁用谓词（null = 清除）
     */
    void setRowDisabledPredicate(java.util.function.Predicate<TreeNode> p) {
        java.util.function.Predicate<TreeNode> old = rowDisabled;
        rowDisabled = p;
        if (old != p) refreshRowDisabled();   // 谓词变更：当前 hover 行可能已变禁用行
    }

    /**
     * 行级禁用态重估（包内可见，须在 EDT 调用——会改写 hover 状态）：可选谓词 / 节点禁用标志
     * 运行时变更后由宿主调用——当前 hover 行（含淡出记忆行）若已变禁用行则收回高亮（行号与
     * 记忆行一并清零，淡染立即消失、不随动画残留），并重绘静音渲染。
     * hover 行号本就是对当前行列表算出的，此处无需重建行列表。
     */
    void refreshRowDisabled() {
        boolean hit = isHoveredRowDisabled(hoverIndex) || isHoveredRowDisabled(hoverBandRow);
        if (hit) {
            hoverIndex = -1;
            hoverBandRow = -1;
            anim.goTo("hover", 0f);   // 进度归零，下次 hover 正常淡入
        }
        repaint();
    }

    /** 指定行号（若为有效 hover 行）当前是否已是行级禁用行。 */
    private boolean isHoveredRowDisabled(int idx) {
        return idx >= 0 && idx < flatRows.size() && isRowDisabled(flatRows.get(idx).node);
    }

    // --- Public API ---
    /**
     * 返回树根节点。
     *
     * @return 树根节点
     */
    /** M3-14 无障碍基础（批四十七回填）：语义名 = 根节点标签（数据派生，每次取用即刷新）。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new javax.swing.JComponent.AccessibleJComponent() { };
        }
        accessibleContext.setAccessibleName(root != null ? root.label : null);
        return accessibleContext;
    }

    public TreeNode getRoot() { return root; }

    /**
     * 设置新的树根节点。
     * @param root 新的根节点，不能为 null
     * @throws IllegalArgumentException 如果 root 为 null
     */
    public void setRoot(TreeNode root) {
        if (root == null) throw new IllegalArgumentException("root must not be null");
        this.root = root;
        // 根节点默认展开（仅首次挂根时——此后用户的折叠/展开状态在 rebuild 间保留；
        // 2026-11-30 用户实测缺陷修复：原 rebuildFlatRows 每次强制 root 展开，
        // 导致最上面的节点点了折叠又被弹回去、永远无法收起）
        if (this.root.hasChildren()) this.root.setExpanded(true);
        invalidateCheckCache();
        rebuildFlatRows();
        revalidate(); repaint();
    }

    // --- 搜索过滤（W14-T3）---
    /** 标签过滤谓词（null = 未过滤；{@link #filter(String)} 子串便捷口与
     *  {@link #setFilter(java.util.function.Predicate)} 谓词口共用一源——rebuildFlatRows 挂谓词）。 */
    private java.util.function.Predicate<String> labelFilter;

    /**
     * 按关键字过滤节点（W14-T3 便捷口）：对 {@code TreeNode.label} 做<b>子串包含匹配</b>
     * （大小写敏感、不 trim）；{@code null} 或空串等价
     * {@link #setFilter(java.util.function.Predicate) setFilter(null)} 清除过滤（全量恢复）。
     * 过滤语义（命中可见 + 命中路径自动展开、呈现层不改展开字段）见
     * {@link #setFilter(java.util.function.Predicate)}。
     *
     * @param keyword 关键字；null/空串清除过滤
     */
    public void filter(String keyword) {
        setFilter(keyword == null || keyword.isEmpty() ? null : new java.util.function.Predicate<String>() {
            public boolean test(String label) { return label.contains(keyword); }
        });
    }

    /**
     * 按谓词过滤可见节点（W14-T3；谓词对 {@code TreeNode.label} 取值）。
     * <p><b>呈现层语义</b>：命中节点与它的全部命中祖先链保持可见，<b>命中路径自动展开</b>
     * ——祖先链以展开态呈现（含原本折叠的），但<b>不修改</b>节点 {@code TreeNode.expanded}
     * 字段；无命中的子树整枝滤除（全树无命中 → 零可见行）。清除过滤（传 null）后按各节点
     * 自身既有展开态<b>全量恢复</b>。过滤激活期间选中/勾选态不受影响（命中被滤除的选中
     * 节点保留选中、仅不可见），展开/折叠/增删节点等写 API 照常可用，重建后的可见集仍按
     * 本谓词裁剪。</p>
     * <p>匹配对象为 {@code TreeNode.label} 本体（不经 {@link #setNodeLabelFormatter} 的
     * 显示文案改写）；懒装载未物化子节点的节点按已物化子集参与过滤（空子集 = 叶子语义，
     * 装载完成自动重滤）。</p>
     *
     * @param p 节点标签谓词；null 清除过滤（全量恢复）
     */
    public void setFilter(java.util.function.Predicate<String> p) {
        this.labelFilter = p;
        rebuildFlatRows();
        revalidate(); repaint();
    }

    // --- W7-T2（2026-11-12）：运行时增量口 ---

    /**
     * 追加子节点（W7-T2 增量口）：模型变更触发扁平行重建与重绘——运行时增删不必再
     * {@code setRoot(同根)} 绕路。展开/选中态存于节点自身字段，全树按节点身份保留：
     * 既有节点展开态下新子即时可见；折叠父下追加不增可见行（展开后一并可见）。
     * 结构写点与 setRoot 同一纪律：勾选派生态缓存失效重算（invalidateCheckCache）。
     * 树内校验（W8-T1 ④）：parent 必须在本树内（从 getRoot() 可达遍历含——含根自身，
     * 与 removeNode 树外 IAE 对称）——树外父静默追加会产生永不可见的幽灵子树
     * （不在根可达集内，扁平行重建不可见），及早 IAE。
     *
     * @param parent 父节点，不能为 null 且必须在本树内（根可达）
     * @param child  子节点，不能为 null
     * @throws IllegalArgumentException parent 或 child 为 null，或 parent 不在本树内
     */
    public void appendChild(TreeNode parent, TreeNode child) {
        if (parent == null || child == null) {
            throw new IllegalArgumentException("parent/child cannot be null");
        }
        if (!containsInTree(parent, root)) {
            throw new IllegalArgumentException("parent 不在本树内");
        }
        parent.addChild(child);
        invalidateCheckCache();
        rebuildFlatRows();
        revalidate(); repaint();
    }

    /**
     * 移除节点（含其子树）（W7-T2 增量口）：从父节点 children 中移除并重建重绘；
     * 兄弟节点的展开/选中态按节点身份保留。被移除子树的运行时登记一并清理
     * （展开/选中复位、勾选 {@code checkedNodes}、自定义色 {@code nodeColors}、
     * 在途懒装载 {@code loadingNodes}）——防悬空键：移出的节点重挂他处不带旧运行时状态。
     *
     * @param n 要移除的节点，不能为 null
     * @throws IllegalArgumentException n 为 null、n 是根节点，或 n 不在本树内
     */
    public void removeNode(TreeNode n) {
        if (n == null) throw new IllegalArgumentException("node cannot be null");
        if (n == root) throw new IllegalArgumentException("cannot remove root");
        TreeNode parent = parentOf(n, root);
        if (parent == null) {
            throw new IllegalArgumentException("node not in this tree: " + n.label);
        }
        parent.getChildren().remove(n);
        cleanupDetached(n);
        invalidateCheckCache();
        rebuildFlatRows();
        revalidate(); repaint();
    }

    /** 清理脱离子树的运行时状态：展开/选中复位、勾选/自定义色/在途装载登记出表。 */
    private void cleanupDetached(TreeNode n) {
        n.setExpanded(false);
        n.setSelected(false);
        checkedNodes.remove(n);
        nodeColors.remove(n);
        loadingNodes.remove(n);
        for (TreeNode c : n.getChildren()) cleanupDetached(c);
    }

    /**
     * 设置节点点击监听器。
     * 点击节点标签区域时回调。
     * @param l 监听器回调，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    /**
     * II5 节点双击回调：双击（左键）节点时触发一次（单击仍走 nodeClickListener）。
     *
     * @param l 双击回调，null 清除
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addNodeDoubleClickListener} /
     *     {@link #removeNodeDoubleClickListener}（null 清除语义由 remove 承接）。
     */
    @Deprecated
    public void setNodeDoubleClickListener(Consumer<TreeNode> l) { this.nodeDoubleClickListener = l; }

    /**
     * II5 节点右键菜单提供器：右键按下节点时在事件坐标弹出提供的
     * {@link AstContextMenu}（提供器返回 null 则不弹）。null = 右键透传默认行为。
     *
     * @param p 菜单提供器，null 清除
     */
    public void setNodeContextMenuProvider(java.util.function.Function<TreeNode, AstContextMenu> p) { this.nodeContextMenuProvider = p; }

    /**
     * 设置节点点击监听器。
     * 点击节点标签区域时回调。
     * @param l 监听器回调，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addNodeClickListener} /
     *     {@link #removeNodeClickListener}。
     */
    @Deprecated
    public void setNodeClickListener(Consumer<TreeNode> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.nodeClickListener = l;
    }

    /**
     * 设置节点展开/折叠监听器。
     * 点击展开图标（▶/▼）时回调。
     * @param l 监听器回调，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addNodeToggleListener} /
     *     {@link #removeNodeToggleListener}。
     */
    @Deprecated
    public void setNodeToggleListener(Consumer<TreeNode> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.nodeToggleListener = l;
    }

    /** A5：注册节点点击监听（多播，注册序触发）。null 抛 IAE。 */
    public void addNodeClickListener(java.util.function.Consumer<TreeNode> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        nodeClickListeners.add(l);
    }

    /** A5：注销节点点击监听。null/未注册无操作。 */
    public void removeNodeClickListener(java.util.function.Consumer<TreeNode> l) { nodeClickListeners.remove(l); }

    /** A5：注册节点双击监听（多播，注册序触发）。null 抛 IAE。 */
    public void addNodeDoubleClickListener(java.util.function.Consumer<TreeNode> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        nodeDoubleClickListeners.add(l);
    }

    /** A5：注销节点双击监听。null/未注册无操作。 */
    public void removeNodeDoubleClickListener(java.util.function.Consumer<TreeNode> l) { nodeDoubleClickListeners.remove(l); }

    /** A5：注册节点展开/折叠监听（多播，注册序触发）。null 抛 IAE。 */
    public void addNodeToggleListener(java.util.function.Consumer<TreeNode> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        nodeToggleListeners.add(l);
    }

    /** A5：注销节点展开/折叠监听。null/未注册无操作。 */
    public void removeNodeToggleListener(java.util.function.Consumer<TreeNode> l) { nodeToggleListeners.remove(l); }

    /**
     * 设置节点 styler（批六追加 B1）：绘制时每个可见节点以 {@code node.userObject}
     * <b>（非 null 时）</b>查询语义类型；返回非 null → 节点标签前绘制类型点（小圆点）
     * 且文字墨用该类型语义深墨（类型色 token 对<b>实际行底</b>——默认 fillBlank / 选中
     * selectedBg / hover 合成面——经 ensureContrast 派生 ≥4.5:1，类型点 ≥3:1，AA 断言入绘制路径）。
     * <p>回退契约：styler 为 null、节点 userObject 为 null 或 styler 返回 null →
     * 该节点按默认墨色现状渲染；未设 styler 的整树渲染与本批之前逐位一致
     * （自检以 samePixels 基线断言）。类型点画在<b>标签前缀位</b>（expander 列之后的
     * 文字起点，文字右移 KIND_DOT_D+KIND_DOT_GAP），与 ▶/▼ 展开箭头（expX..expX+16）
     * 不冲突，叶子节点的空 expander 槽保持原样（层级视觉对齐不变）。</p>
     * <p>颜色全部绘制期从当前主题派生（无缓存），主题切换经基类
     * {@code onThemeUpdated}（默认 repaint）自动按新主题重绘。与
     * {@link #setNodeLabelFormatter} 独立、可共存。</p>
     *
     * @param kindOf userObject → {@link NodeKind} 映射；传 null 清除（恢复默认渲染）
     */
    public void setNodeStyler(Function<Object, NodeKind> kindOf) {
        this.nodeStyler = kindOf;
        repaint();
    }

    /**
     * 设置节点显示文案 formatter（批六追加 B1）：绘制时每个可见节点以 {@code node.userObject}
     * <b>（非 null 时）</b>查询显示文案；返回非 null → 以该文案绘制（省略号截断规则不变）。
     * formatter 为 null、节点 userObject 为 null 或返回 null → 回退 {@code node.label} 默认现状。
     * 与 {@link #setNodeStyler} 独立、可共存。
     *
     * @param labelOf userObject → 显示文案映射；传 null 清除（恢复默认）
     */
    public void setNodeLabelFormatter(Function<Object, String> labelOf) {
        this.nodeLabelFormatter = labelOf;
        repaint();
    }

    /** 递归展开所有节点。 */
    public void expandAll() {
        expandAllRecursive(root);
        rebuildFlatRows();
        revalidate(); repaint();
    }

    /**
     * 设置懒装载供给器（W2-4）：展开 {@code setLazyChildren(true)} 的节点时按需取子
     * （增量 addChild，不清整树、不丢既有展开/选中态）。null 清除（未载节点回落叶子语义）。
     *
     * @param l 供给器
     */
    public void setChildLoader(ChildLoader l) { this.childLoader = l; }

    /**
     * 获取懒装载供给器。
     *
     * @return 供给器（未设置为 null）
     */
    public ChildLoader getChildLoader() { return childLoader; }

    /** 递归折叠所有节点（根节点保持展开）。 */
    public void collapseAll() {
        collapseAllRecursive(root);
        // root 默认展开
        root.setExpanded(true);
        rebuildFlatRows();
        revalidate(); repaint();
    }

    /**
     * 懒装载子节点供给契约（W2-4）：expandNode 遇 {@code isLazyChildren()} 节点时在 EDT 调用；
     * 实现方自行决定同步/异步，装载完成后<b>在 EDT</b> 上以结果回调（null/空列表 = 节点落成叶子，
     * 懒标记清除）。在途回调受 isDisposed 守卫（页面终局不落）。
     */
    public interface ChildLoader {
        /**
         * 装载子节点（EDT 调用；异步实现须保证回调在 EDT）。
         *
         * @param node     待装载节点
         * @param result   结果回调（EDT）：子节点列表；null/空 = 落叶
         */
        void loadChildren(TreeNode node, java.util.function.Consumer<List<TreeNode>> result);
    }

    /** 懒装载供给器（null = 无懒装载；展开未载节点为无操作叶子语义）。 */
    private ChildLoader childLoader;
    /** 装载在途节点集（防重入：同节点装载中重复展开被忽略）。 */
    private final java.util.Set<TreeNode> loadingNodes = new java.util.HashSet<TreeNode>();

    /**
     * 展开指定节点。
     * @param n 要展开的节点，不能为 null
     * @throws IllegalArgumentException 如果 n 为 null
     */
    public void expandNode(TreeNode n) {
        if (n == null) throw new IllegalArgumentException("node must not be null");
        if (n.isLazyChildren()) { startLazyLoad(n); return; }
        if (!n.hasChildren()) return;
        n.setExpanded(true);
        rebuildFlatRows();
        revalidate(); repaint();
    }

    /** W2-4 懒装载：首展未载节点——立即置展开（箭头态），EDT 调供给器；
     *  回调增量物化子节点并重建（null/空 = 落叶清标记）。同节点在途防重入。 */
    private void startLazyLoad(final TreeNode n) {
        if (childLoader == null || loadingNodes.contains(n)) { n.setLazyChildren(false); rebuildFlatRows(); revalidate(); repaint(); return; }
        loadingNodes.add(n);
        n.setExpanded(true);
        rebuildFlatRows();
        revalidate(); repaint();
        childLoader.loadChildren(n, new java.util.function.Consumer<List<TreeNode>>() {
            /** 装载完成（EDT）：增量物化。 */
            public void accept(List<TreeNode> children) {
                loadingNodes.remove(n);
                if (isDisposed()) return;   // A1 终局守卫
                n.setLazyChildren(false);
                if (children != null) for (TreeNode c : children) n.addChild(c);
                if (!n.hasChildren()) n.setExpanded(false);   // 空结果落叶（箭头收回）
                rebuildFlatRows();
                revalidate(); repaint();
            }
        });
    }

    /** A1 终局：清在途装载集（回调侧另有 isDisposed 守卫）。 */
    @Override
    protected void onDispose() {
        loadingNodes.clear();
        super.onDispose();
    }

    /**
     * 折叠指定节点。
     * @param n 要折叠的节点，不能为 null
     * @throws IllegalArgumentException 如果 n 为 null
     */
    public void collapseNode(TreeNode n) {
        if (n == null) throw new IllegalArgumentException("node must not be null");
        n.setExpanded(false);
        rebuildFlatRows();
        revalidate(); repaint();
    }

    /**
     * 切换指定节点的展开/折叠状态。
     * @param n 要切换的节点，不能为 null
     * @throws IllegalArgumentException 如果 n 为 null
     */
    public void toggleNode(TreeNode n) {
        if (n == null) throw new IllegalArgumentException("node must not be null");
        if (!n.hasChildren()) return;
        n.setExpanded(!n.isExpanded());
        rebuildFlatRows();
        revalidate(); repaint();
    }

    /**
     * II2 方向键盘（基类钩子接入，Swing JTree 惯例键位）：
     * ↑/↓ 在可见行间移动选中（clamp 不环绕）；← 折叠已展开节点 / 去父节点；
     * → 展开已折叠节点 / 去首个子节点。无可展开/折叠语义时为无操作。
     */
    @Override
    protected void installArrowKeyBindings(javax.swing.InputMap im) {
        javax.swing.ActionMap am = getActionMap();
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_UP, 0), "tree-up");
        am.put("tree-up", new javax.swing.AbstractAction() {
            /** ↑：可见行上移选中。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { if (isEnabled()) moveVertical(-1); }
        });
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DOWN, 0), "tree-down");
        am.put("tree-down", new javax.swing.AbstractAction() {
            /** ↓：可见行下移选中。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { if (isEnabled()) moveVertical(1); }
        });
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0), "tree-left");
        am.put("tree-left", new javax.swing.AbstractAction() {
            /** ←：折叠；已折叠则选中父节点。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { if (isEnabled()) collapseOrParent(); }
        });
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0), "tree-right");
        am.put("tree-right", new javax.swing.AbstractAction() {
            /** →：展开；已展开则选中首个子节点。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { if (isEnabled()) expandOrChild(); }
        });
    }

    /** ↑/↓：当前选中行 ±1（clamp 不环绕；无选中时从首行起）。 */
    private void moveVertical(int delta) {
        rebuildFlatRows();
        if (flatRows.isEmpty()) return;
        int idx = 0;
        TreeNode cur = getSelectedNode();
        if (cur != null) {
            idx = flatIndexOf(cur);
            if (idx < 0) idx = 0;
            else idx = org.swelement.framework.util.KeyboardNavSupport.clamp(idx, delta, flatRows.size());
        } else if (delta < 0) {
            idx = flatRows.size() - 1;
        }
        // 行级禁用行跳过（2026-11-27；AstDropdown ↑↓ 高亮跳过禁用项同款）：沿 delta 方向继续找首个可交互行
        while (idx >= 0 && idx < flatRows.size() && isRowDisabled(flatRows.get(idx).node)) idx += delta;
        if (idx < 0 || idx >= flatRows.size()) return;   // 该方向上再无可交互行：保持现选
        selectNode(flatRows.get(idx).node);
        // 键盘移动到的行滚入可视区（弹层限高可滚动时；无滚动祖先时为空操作）——2026-11-28
        scrollRectToVisible(new java.awt.Rectangle(0, 2 + idx * rowH, Math.max(1, getWidth()), rowH));
    }

    /** ←：选中节点有子级且已展开 → 折叠；已折叠/无子级 → 选中父节点（根无操作）。 */
    private void collapseOrParent() {
        TreeNode cur = getSelectedNode();
        if (cur == null) return;
        if (!cur.getChildren().isEmpty() && cur.isExpanded()) {
            cur.setExpanded(false);
            rebuildFlatRows();
            repaint();
        } else {
            // 回到父节点：跳过行级禁用的父节点，落到最近的可交互祖先（一路到根均禁用则不动）
            TreeNode p = parentOf(cur, root);
            while (p != null && isRowDisabled(p)) p = parentOf(p, root);
            if (p != null) selectNode(p);
        }
    }

    /** →：选中节点有子级且已折叠 → 展开；已展开 → 选中首个子节点。 */
    private void expandOrChild() {
        TreeNode cur = getSelectedNode();
        if (cur == null) return;
        if (!cur.getChildren().isEmpty()) {
            if (!cur.isExpanded()) {
                cur.setExpanded(true);
                rebuildFlatRows();
                repaint();
            } else {
                // → 进入子级：落到首个可交互子节点（跳过行级禁用的子节点；全禁用则不动）
                TreeNode first = null;
                for (TreeNode c : cur.getChildren()) {
                    if (!isRowDisabled(c)) { first = c; break; }
                }
                if (first != null) selectNode(first);
            }
        }
    }

    /** 节点在可见行列表中的索引（-1=不可见）。 */
    private int flatIndexOf(TreeNode n) {
        for (int i = 0; i < flatRows.size(); i++) if (flatRows.get(i).node == n) return i;
        return -1;
    }

    /** 在 root 子树中查 target 的父节点（找不到返回 null）。 */
    private TreeNode parentOf(TreeNode target, TreeNode from) {
        for (TreeNode c : from.getChildren()) {
            if (c == target) return from;
            TreeNode r = parentOf(target, c);
            if (r != null) return r;
        }
        return null;
    }

    /**
     * target 是否在 from 子树内（含 from 自身——W8-T1 ④：appendChild 树内校验用，
     * 从 getRoot() 可达即树内；与 removeNode 经 parentOf 的树外判定对称）。
     */
    private boolean containsInTree(TreeNode target, TreeNode from) {
        if (from == target) return true;
        for (TreeNode c : from.getChildren()) {
            if (containsInTree(target, c)) return true;
        }
        return false;
    }

    /**
     * 选中指定节点，同时取消其他所有节点的选中状态。
     * @param n 要选中的节点，不能为 null
     * @throws IllegalArgumentException 如果 n 为 null
     */
    public void selectNode(TreeNode n) {
        if (n == null) throw new IllegalArgumentException("node must not be null");
        clearSelectionRecursive(root);
        n.setSelected(true);
        repaint();
    }

    /**
     * 返回当前选中的节点，如果没有选中则返回 null。
     *
     * @return 当前选中的节点；无选中时为 null
     */
    public TreeNode getSelectedNode() {
        TreeNode[] found = new TreeNode[1];
        findSelectedRecursive(root, found);
        return found[0];
    }

    // --- 复选模式 API（WebLaF TreeCheckingModel 语义） ---

    /**
     * 开启/关闭复选模式。开启后每行节点前绘制三态复选框，点击切换勾选并按
     * TreeCheckingModel 语义父子传播：勾父全选子、子全勾父自动勾、部分子勾 = 父半选。
     * 勾选状态独立于节点数据模型（外部集合登记，不写 {@link TreeNode} 字段）。
     *
     * @param b true 开启复选模式；false 关闭（行为与未开启时完全一致）
     */
    public void setCheckable(boolean b) {
        this.checkable = b;
        repaint();
    }

    /**
     * 是否处于复选模式。
     *
     * @return 复选模式开启返回 true
     */
    public boolean isCheckable() { return checkable; }

    /**
     * 添加勾选变化监听器。用户点击复选框或编程式设置勾选后回调，
     * 参数为触发本次变化的节点。
     *
     * @param l 监听器回调，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addCheckListener(Consumer<TreeNode> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        checkListeners.add(l);
    }

    /**
     * 移除勾选变化监听器。
     *
     * @param l 要移除的监听器
     */
    public void removeCheckListener(Consumer<TreeNode> l) {
        checkListeners.remove(l);
    }

    /**
     * 返回当前处于「已勾选」状态的可见行号（半选父节点不计入）。
     * 复选模式未开启时恒返回空数组。
     *
     * @return 已勾选行号数组（按行序升序）
     */
    public int[] getCheckedRows() {
        if (!checkable) return new int[0];
        List<Integer> rows = new ArrayList<Integer>();
        for (int i = 0; i < flatRows.size(); i++) {
            if (checkStateOf(flatRows.get(i).node) == CheckState.CHECKED) rows.add(i);
        }
        int[] out = new int[rows.size()];
        for (int i = 0; i < out.length; i++) out[i] = rows.get(i);
        return out;
    }

    /**
     * 批量设置已勾选行（替换语义：先清空全部勾选，再勾选指定行及其全部后代）。
     * 勾选完成后触发一次勾选变化监听（首个被勾选行对应节点；空数组不触发）。
     *
     * @param rows 行号数组，不能为 null，行号须在可见行范围内
     * @throws IllegalArgumentException 如果 rows 为 null 或行号越界
     */
    public void setCheckedRows(int[] rows) {
        if (rows == null) throw new IllegalArgumentException("rows must not be null");
        for (int r : rows) {
            if (r < 0 || r >= flatRows.size()) throw new IllegalArgumentException("row out of range: " + r);
        }
        checkedNodes.clear();
        invalidateCheckCache();
        TreeNode first = null;
        for (int r : rows) {
            TreeNode n = flatRows.get(r).node;
            if (first == null) first = n;
            setSubtreeChecked(n, true);
        }
        if (first != null) fireCheckListeners(first);
        repaint();
    }

    /**
     * 设置单个节点的勾选状态（编程式入口，语义与点击复选框一致）：
     * 勾选该节点及其全部后代；父节点状态由子节点派生自动更新。
     * 触发一次勾选变化监听。
     *
     * @param n       目标节点，不能为 null
     * @param checked true 勾选子树，false 取消勾选子树
     * @throws IllegalArgumentException 如果 n 为 null
     */
    public void setNodeChecked(TreeNode n, boolean checked) {
        if (n == null) throw new IllegalArgumentException("node must not be null");
        setSubtreeChecked(n, checked);
        fireCheckListeners(n);
        repaint();
    }

    /**
     * 派生节点勾选三态：叶子节点取登记集合；父节点由子节点派生——
     * 全部子节点勾选 → CHECKED，部分勾选或存在半选子节点 → PARTIAL，否则 UNCHECKED。
     *
     * @param n 目标节点
     * @return 三态结果，不为 null
     */
    CheckState checkStateOf(TreeNode n) {
        if (cacheEpoch != checkEpoch) { checkCache.clear(); cacheEpoch = checkEpoch; }
        CheckState hit = checkCache.get(n);
        if (hit != null) return hit;
        CheckState result;
        if (!n.hasChildren()) {
            result = checkedNodes.contains(n) ? CheckState.CHECKED : CheckState.UNCHECKED;
        } else {
            boolean any = false, all = true;
            result = CheckState.UNCHECKED;
            for (TreeNode c : n.getChildren()) {
                CheckState s = checkStateOf(c);
                if (s == CheckState.PARTIAL) { result = CheckState.PARTIAL; break; }
                if (s == CheckState.CHECKED) any = true;
                else all = false;
            }
            if (result != CheckState.PARTIAL) {
                if (all) result = CheckState.CHECKED;
                else result = any ? CheckState.PARTIAL : CheckState.UNCHECKED;
            }
        }
        checkCache.put(n, result);
        return result;
    }

    /** 勾选集/根结构变更失效（所有写点调用）。 */
    private void invalidateCheckCache() {
        checkEpoch++;
    }

    /** 点击复选框切换：已选 → 取消子树；未选/半选 → 勾选子树。 */
    private void toggleCheck(TreeNode n) {
        setNodeChecked(n, checkStateOf(n) != CheckState.CHECKED);
    }

    /** 递归登记/清除节点及其全部后代的勾选状态。 */
    private void setSubtreeChecked(TreeNode n, boolean checked) {
        if (checked) checkedNodes.add(n);
        else checkedNodes.remove(n);
        invalidateCheckCache();
        for (TreeNode c : n.getChildren()) setSubtreeChecked(c, checked);
    }

    /** 通知全部勾选变化监听器。 */
    private void fireCheckListeners(TreeNode n) {
        for (Consumer<TreeNode> l : checkListeners) l.accept(n);
    }

    // ===================== 功能 API（2026-11-05 批二）：查找 / 定位 / 全勾 =====================

    /**
     * 按谓词查找节点（2026-11-05 批二）：整棵树 DFS 先序遍历（<b>含未展开子树</b>；
     * 懒装载未触发的子树不可查——装载后可查），返回首个命中。
     *
     * @param p 匹配谓词（null 抛 IllegalArgumentException）
     * @return 首个命中节点；无命中 null
     */
    public TreeNode findNode(java.util.function.Predicate<TreeNode> p) {
        if (p == null) throw new IllegalArgumentException("predicate must not be null");
        return deepFind(root, p);
    }

    /** findNode 的 DFS 先序递归体。 */
    private static TreeNode deepFind(TreeNode n, java.util.function.Predicate<TreeNode> p) {
        if (p.test(n)) return n;
        for (TreeNode c : n.getChildren()) {
            TreeNode hit = deepFind(c, p);
            if (hit != null) return hit;
        }
        return null;
    }

    /**
     * 按 userObject 查找节点（2026-11-05 批二；equals 匹配，null 与 null 匹配）。
     *
     * @param target 目标用户对象
     * @return 首个命中节点；无命中 null
     */
    public TreeNode findNodeByUserObject(Object target) {
        final Object t = target;
        return findNode(new java.util.function.Predicate<TreeNode>() {
            public boolean test(TreeNode n) {
                return n.userObject == null ? t == null : n.userObject.equals(t);
            }
        });
    }

    /**
     * 滚动定位到节点（2026-11-05 批二）：先展开其祖先链（未展开不可见），再滚动
     * 使该行可见（经外层 JScrollPane 的 scrollRectToVisible 链）。目标不可达
     * （不在树中 / null）时静默 no-op。
     *
     * @param target 目标节点
     */
    public void scrollToNode(TreeNode target) {
        if (target == null) return;
        java.util.List<TreeNode> path = pathTo(root, target);
        if (path == null) return;
        for (int i = 0; i < path.size() - 1; i++) path.get(i).setExpanded(true);
        rebuildFlatRows();
        revalidate();
        repaint();
        for (int i = 0; i < flatRows.size(); i++) {
            if (flatRows.get(i).node == target) {
                scrollRectToVisible(new Rectangle(0, 2 + i * rowH, Math.max(40, getWidth()), rowH));
                break;
            }
        }
    }

    /** root→target 路径（含两端；不可达 null）。 */
    private static java.util.List<TreeNode> pathTo(TreeNode n, TreeNode target) {
        if (n == target) {
            java.util.List<TreeNode> path = new ArrayList<TreeNode>();
            path.add(n);
            return path;
        }
        for (TreeNode c : n.getChildren()) {
            java.util.List<TreeNode> sub = pathTo(c, target);
            if (sub != null) {
                sub.add(0, n);
                return sub;
            }
        }
        return null;
    }

    /**
     * 全树勾选（2026-11-05 批二；{@link #setNodeChecked(TreeNode, boolean)} 的整树便捷口）。
     */
    public void checkAll() { setNodeChecked(root, true); }

    /**
     * 全树取消勾选（2026-11-05 批二）。
     */
    public void uncheckAll() { setNodeChecked(root, false); }

    /**
     * 按 label 路径定位节点（2026-11-06 批三）：自根起逐层按 label equals 匹配下行
     * （路径<b>不含根</b>——根是构造入参；空路径返回根）。与 getNodeByPath 互补：
     * 路径唯一时无需写谓词。
     *
     * @param labels 逐层 label 路径（不含根；空数组返回根）
     * @return 命中节点；任一层无匹配返回 null
     */
    public TreeNode getNodeByPath(String... labels) {
        TreeNode cur = root;
        if (labels == null) return root;
        for (String lab : labels) {
            TreeNode next = null;
            for (TreeNode c : cur.getChildren()) {
                if (c.label.equals(lab)) { next = c; break; }
            }
            if (next == null) return null;
            cur = next;
        }
        return cur;
    }

    /**
     * 设置节点自定义色（2026-11-06 批三）：走 B1 类型点同通道渲染（前置色点 +
     * 文字墨对实际行底派生 AA——消费方选色无需自保对比度，派生机制兜底）。
     * 优先于 setNodeStyler 的类型映射（显式单点设置胜过批量映射）；null 清除。
     *
     * @param n     目标节点（null 抛 IllegalArgumentException）
     * @param color 自定义色（null = 清除该节点设置）
     */
    public void setNodeColor(TreeNode n, Color color) {
        if (n == null) throw new IllegalArgumentException("node must not be null");
        if (color == null) nodeColors.remove(n);
        else nodeColors.put(n, color);
        repaint();
    }

    /**
     * 读回节点自定义色（2026-11-06 批三；未设置 null）。
     *
     * @param n 目标节点
     * @return 自定义色或 null
     */
    public Color getNodeColor(TreeNode n) { return n == null ? null : nodeColors.get(n); }

    /**
     * 计算组件的首选尺寸。
     * 高度基于可见行数和档位行高计算；可见行数默认封顶 {@link #MAX_VISIBLE_ROWS_DEFAULT}（12）行，
     * 宿主经 {@link #setPreferredRowCap(int)} 另设上限时不封顶。
     */
    @Override public Dimension getPreferredSize() {
        int rows = flatRows.size();
        int cap = prefRowCap >= 0 ? prefRowCap : MAX_VISIBLE_ROWS_DEFAULT;
        int visibleRows = Math.min(cap, Math.max(1, rows));
        int h = visibleRows * rowH + 4;
        int w = 320; // 默认宽度
        return new Dimension(w, h);
    }

    /**
     * 首选高度的可见行数上限（-1 = 类默认 12 行）。
     * <p>弹层宿主（树形选择）把树放进 JScrollPane 并在外层限高：那里树的首选高度必须反映全部可见行，
     * 否则视口只给到 12 行高、第 13 行起永远滚不到（2026-11-28 用户实测缺陷修复）。全局默认上限
     * 不改（{@code AstTraceabilityView} 等裸用 AstTree 的宿主依赖它），由宿主按实例放开。</p>
     *
     * @param rows 可见行数上限（负数 = 恢复类默认 12 行）
     */
    public void setPreferredRowCap(int rows) {
        int old = prefRowCap >= 0 ? prefRowCap : MAX_VISIBLE_ROWS_DEFAULT;
        prefRowCap = rows;
        int now = prefRowCap >= 0 ? prefRowCap : MAX_VISIBLE_ROWS_DEFAULT;
        if (old != now) revalidate();
    }

    /** 首选高度可见行数上限（-1 = 类默认）；见 {@link #setPreferredRowCap(int)}。 */
    private int prefRowCap = -1;

    /** 鼠标按下是否请求焦点（默认 true；弹层宿主可筛选时关闭，焦点留在筛选框）。 */
    private boolean focusOnPress = true;

    /**
     * 设置鼠标按下是否请求焦点（2026-11-28）。树形选择的可筛选弹层里，焦点应留在筛选输入框：
     * 点击展开钮 / 行把焦点抢到树上后，用户每展开一次就得点回输入框才能继续输入。
     *
     * @param focus true = 按下时请求焦点（默认）；false = 不抢焦点
     */
    public void setFocusOnPress(boolean focus) { focusOnPress = focus; }

    /** 按下时是否请求焦点：由 {@link #setFocusOnPress(boolean)} 控制（基类默认 true）。 */
    @Override protected boolean isFocusOnPressEnabled() { return focusOnPress; }

    /** 计算组件的最小尺寸：至少能显示两行。 */
    @Override public Dimension getMinimumSize() { return new Dimension(120, rowH * 2); }

    /**
     * 设置组件尺寸档位。
     * @param tier 尺寸档位：SIZE_LARGE(0)、SIZE_DEFAULT(1)、SIZE_SMALL(2)
     * @throws IllegalArgumentException 如果 tier 超出范围
     */
    public void setSize(int tier) {
        if (tier < SIZE_LARGE || tier > SIZE_SMALL) throw new IllegalArgumentException("tier out of range: " + tier);
        this.tier = tier;
        applyTier();
        revalidate();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /** 应用尺寸档位配置：行高和节点字体大小。 */
    private void applyTier() {
        this.rowH = TIER_ROW_H[tier];
        this.nodeFont = tierFont(tier);
    }

    /** 关闭优化绘制以支持自定义渲染。 */
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 绘制组件：绘制背景和所有可见行。
     * 每行绘制背景色（选中/悬停/默认）、连接线、展开图标和标签文本。
     */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        // 背景（主题 token：light 下 fillBlank=白色（逐像素不变），dark 下为深色底）
        g2.setColor(theme().getFillBlank());
        g2.fillRect(0, 0, getWidth(), getHeight());
        // 绘制每一可见行
        float hoverAlpha = anim.getProgress("hover");
        for (int i = 0; i < flatRows.size(); i++) {
            FlatRow row = flatRows.get(i);
            int y = i * rowH + 2;
            // 批 B：hover 判定消费记忆行——渐出期间 hoverIndex=-1 但 hoverBandRow 记住原行，
            // 淡染底随 goTo(0f) 渐隐而非瞬断（与 hoverRowDirtyBounds 同源）
            paintRow(g2, row, y, i == hoverIndex || i == hoverBandRow, hoverAlpha);
        }
        g2.dispose();
    }

    /**
     * 树控件不是切换型控件：组件级 selected 状态无意义（选中行由 TreeNode 维护）。
     * 覆写为 false，避免激活时翻转一个无人消费的状态字段。
     */
    @Override
    protected boolean isToggleMode() { return false; }

    /**
     * 绘制单个树节点行。
     * 按优先级绘制：选中背景 > 悬停背景 > 默认背景，同时绘制连接线、展开图标和标签文本。
     *
     * @param g2 图形上下文
     * @param row 当前行数据
     * @param y 行起始 Y 坐标
     * @param isHovered 当前行是否处于悬停状态
     * @param hoverAlpha 悬停渐变透明度
     */
    private void paintRow(Graphics2D g2, FlatRow row, int y, boolean isHovered, float hoverAlpha) {
        int w = getWidth();
        int depth = row.depth;
        int expX = LEFT_PAD + depth * INDENT;
        int expW = EXPANDER_W;
        // 背景：selected > hover > 默认（默认底走主题 token：light=白（逐像素不变）/dark=深色）
        Color bg = theme().getFillBlank();
        Color textColor = theme().getTextPrimary();
        boolean isSelected = row.node.isSelected();
        if (isSelected) {
            // S-8 选中态语言统一：#ECF5FF 系浅底 + primary 派生文字 + 2px 左指示条
            // （原「整行实心深 primary + 白字」视觉强度远超 EP 惯例，长列表中连成串重色块）
            bg = selectedBg();
            textColor = selectedInk();
            assertContrast(selectedInk(), selectedBg(), "AstTree selected row");
        } else if (isHovered && hoverAlpha > 0.01f) {
            int a = Math.round(18 * hoverAlpha);
            Color overlay = new Color(theme().getPrimary().getRed(), theme().getPrimary().getGreen(), theme().getPrimary().getBlue(), a);
            bg = overlay;
            textColor = lerp(theme().getTextPrimary(), hoverInk(), hoverAlpha * 0.7f);
            // 合成后的实际行底断言（评审轻微-5，AstSegmented composite 断言同款先例）：
            // 旧只断言 fillBlank 底——hover 底是 primary alpha 18 半透明叠加，深色主题
            // 合成后文字对比度跌破 4.5 也不会被发现
            Color hoverBg = ElementTheme.composite(overlay, theme().getFillBlank());
            assertContrast(textColor, hoverBg, "AstTree hover 合成行底");
        } else {
            assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstTree idle row");
        }
        g2.setColor(bg);
        g2.fillRect(0, y, w, rowH);
        // S-8：选中行 2px 左指示条（非文字图形，WCAG 1.4.11 ≥3:1 用派生墨；画在行底之上）
        if (isSelected) {
            g2.setColor(indicatorInk());
            g2.fillRect(0, y, 2, rowH);
        }
        // 连接线（dashed 竖线，评审批 D：层级虚线提供开关、默认关闭——EP 默认无连接线，
        // 深层级下左侧一片虚线属视觉噪点）
        if (showGuideLines) {
            g2.setColor(theme().getBorderBase());
            g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{2f, 2f}, 0f));
            for (int d = 0; d <= depth; d++) {
                int lx = LEFT_PAD + d * INDENT + EXPANDER_W / 2;
                g2.drawLine(lx, y, lx, y + rowH);
            }
            g2.setStroke(new BasicStroke(1f));
        }
        // 展开图标 ▶/▼
        if (row.node.hasChildren()) {
            AstIcon caret = row.node.isExpanded()
                    ? new AstIcon(AstIcon.Type.CARET_DOWN, textColor, EXPANDER_W)
                    : new AstIcon(AstIcon.Type.CARET_RIGHT, textColor, EXPANDER_W);
            int ix = expX + (EXPANDER_W - caret.getIconWidth()) / 2;
            int iy = y + (rowH - caret.getIconHeight()) / 2;
            caret.paintIcon(this, g2, ix, iy);
        }
        // 标签
        // （ setColor 位置是历史行为的一部分：checkable 模式下 paintCheckBox 会改写画笔色，
        //   旧实现标签实际继承复选框遗留墨——默认渲染逐位不变硬约束下本批保持原状，不顺势"修复"）
        Color labelInk = textColor;
        g2.setColor(labelInk);
        g2.setFont(nodeFont);
        FontMetrics fm = g2.getFontMetrics();
        int labelX = expX + EXPANDER_W + 8;   // 2026-11-30 间距审计：caret→文字 gap 4→8（对齐 AstButton SIZE_ICON_GAP，消除与同类控件的 gap 不一致）
        // 复选模式：展开图标与标签之间绘制三态复选框
        if (checkable) {
            paintCheckBox(g2, row.node, checkboxX(depth), y + (rowH - CHECK_BOX) / 2);
            labelX += CHECK_BOX + CHECK_GAP;
        }
        // B1 节点级着色：类型点画在标签前缀位（expander 列之后的文字起点，不与 ▶/▼ 冲突），
        // 文字墨改用类型语义深墨；默认路径（kind == null）绘制语句与原版逐位一致
        // 批三：setNodeColor 自定义色走同通道（优先于 styler——显式单点设置胜过批量映射）
        NodeKind kind = kindOf(row.node);
        Color nodeCustom = nodeColors.get(row.node);
        // 行级禁用行：标签静音（占位灰系），不走自定义色/类型色着色与类型点（2026-11-27）——
        // 此前禁用节点与普通行同墨，用户在弹层里看不出哪项不可选
        if (isRowDisabled(row.node)) {
            labelInk = rowDisabledInk();
            g2.setColor(labelInk);
        } else if (nodeCustom != null) {
            Color canvas = isSelected ? selectedBg()
                    : ElementTheme.composite(bg, theme().getFillBlank());
            labelInk = org.swelement.core.ElementTheme.ensureContrastMemo(nodeCustom, canvas, 4.5f);
            assertContrast(labelInk, canvas, "AstTree custom-colored row ink");
            Color dotInk = org.swelement.core.ElementTheme.ensureContrastMemo(nodeCustom, canvas, 3.0f);
            assertContrast(dotInk, canvas, "AstTree custom-colored dot", 3.0f);
            g2.setColor(dotInk);
            g2.fillOval(labelX, y + (rowH - KIND_DOT_D) / 2, KIND_DOT_D, KIND_DOT_D);
            labelX += KIND_DOT_D + KIND_DOT_GAP;
            g2.setColor(labelInk);
        } else if (kind != null) {
            // 实际行底（画布底）：默认 fillBlank / 选中 selectedBg / hover 半透明覆盖先合成
            Color canvas = isSelected ? selectedBg()
                    : ElementTheme.composite(bg, theme().getFillBlank());
            labelInk = kindInk(kind, canvas);
            assertContrast(labelInk, canvas, "AstTree typed row ink");
            Color dotInk = kindDotInk(kind, canvas);
            assertContrast(dotInk, canvas, "AstTree typed dot", 3.0f);
            g2.setColor(dotInk);
            g2.fillOval(labelX, y + (rowH - KIND_DOT_D) / 2, KIND_DOT_D, KIND_DOT_D);
            labelX += KIND_DOT_D + KIND_DOT_GAP;
            g2.setColor(labelInk);   // 新特性路径无历史包袱：类型墨显式落笔
        }
        int labelY = y + (rowH - fm.getHeight()) / 2 + fm.getAscent();
        String label = labelOf(row.node);
        int maxW = w - labelX - 8;
        if (fm.stringWidth(label) > maxW) {
            String ell = "\u2026";
            int ellW = fm.stringWidth(ell);
            while (label.length() > 0 && fm.stringWidth(label) + ellW > maxW) label = label.substring(0, label.length() - 1);
            label = label + ell;
        }
        g2.drawString(label, labelX, labelY);
    }

    // --- 复选框绘制（三态，视觉规范对齐 AstTriStateCheckBox） ---

    /** 指定深度行的复选框左缘 X 坐标（紧随展开图标，命中测试与绘制共用）。 */
    private int checkboxX(int depth) {
        return LEFT_PAD + depth * INDENT + EXPANDER_W + 2;
    }

    /**
     * 计算勾选符号底色：从主题 primary 出发逐级加深（×0.9），直至白色符号对比度 ≥ 4.5:1
     * （同 AstTriStateCheckBox.checkedFill，保证浅色主题上白对勾/白横线可达 WCAG AA）。
     */
    private Color checkedFill() {
        Color c = theme().getPrimary();
        int guard = 0;
        while (contrastRatio(Color.WHITE, c) < 4.5f && guard++ < 12) {
            c = new Color(Math.max(0, Math.round(c.getRed() * 0.9f)),
                    Math.max(0, Math.round(c.getGreen() * 0.9f)),
                    Math.max(0, Math.round(c.getBlue() * 0.9f)));
        }
        return c;
    }

    /**
     * 绘制单行复选框：圆角方框 + 状态符号。
     * 未选 = fillBlank 底 + controlBorder 派生墨描边（Wave3 ⑥ N2 ≥3:1）；半选 = 加深 primary 底 + 白色短横线；
     * 已选 = 加深 primary 底 + 白色对勾；禁用态灰化不画符号、描边回 borderBase（同 AstTriStateCheckBox）。
     *
     * @param g2 图形上下文
     * @param n  该行节点（状态由此派生）
     * @param x  方框左缘 X
     * @param y  方框上缘 Y
     */
    private void paintCheckBox(Graphics2D g2, TreeNode n, int x, int y) {
        CheckState st = checkStateOf(n);
        boolean enabled = isEnabled();
        Color fill = checkedFill();
        int arc = Math.max(4, theme().getRadiusSmall() * 2);
        RoundRectangle2D box = new RoundRectangle2D.Float(x, y, CHECK_BOX, CHECK_BOX, arc, arc);
        // 底色：启用按状态着色；禁用灰化
        Color bg = enabled && st != CheckState.UNCHECKED ? fill : theme().getFillBlank();
        if (!enabled) bg = theme().getFillBase();
        g2.setColor(bg);
        g2.fill(box);
        // 符号：仅启用态绘制（禁用灰化不画符号，同 AstTriStateCheckBox）
        if (enabled) {
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(Color.WHITE);
            if (st == CheckState.CHECKED) drawCheck(g2, x, y);
            else if (st == CheckState.PARTIAL) drawDash(g2, x, y);
        }
        // 描边（未选环 = controlBorder 派生墨，Wave3 ⑥ N2：borderBase 原值 1.33:1 不达 1.4.11）；
        // 禁用态回 borderBase（Wave3 终审 M1：与 AstTriStateCheckBox 禁用描边同口径——WCAG
        // 1.4.11 对 inactive 豁免，禁用统一轻描边「淡出」，不随未选环 token 加深）
        Color border = !enabled ? theme().getBorderBase()
                : (st != CheckState.UNCHECKED ? fill : theme().getControlBorder());
        g2.setColor(border);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(box);
    }

    /** 画对勾（短臂折线，16px 盒内居中，同 AstTriStateCheckBox）。 */
    private void drawCheck(Graphics2D g2, int x, int y) {
        int[] px = { x + 4, x + 7, x + 12 };
        int[] py = { y + 8, y + 11, y + 5 };
        for (int i = 0; i < 2; i++) {
            g2.drawLine(px[i], py[i], px[i + 1], py[i + 1]);
        }
    }

    /** 画半选短横线：2px 高圆角条（macOS 混选样式，整数像素边界保证纯白核心）。 */
    private void drawDash(Graphics2D g2, int x, int y) {
        g2.fill(new RoundRectangle2D.Float(x + 4, y + CHECK_BOX / 2 - 1, CHECK_BOX - 8, 2, 2, 2));
    }

    // --- Flat rows (visible) ---
    /** 扁平化后的可见行数据，记录节点及其深度层级。 */
    private static final class FlatRow {
        final TreeNode node;
        final int depth;
        /**
         * 创建扁平行。
         * @param node 对应的树节点
         * @param depth 节点在树中的深度（从 0 开始）
         */
        FlatRow(TreeNode node, int depth) { this.node = node; this.depth = depth; }
    }

    /** 重新构建可见节点扁平列表，root 默认自动展开；过滤谓词激活时走过滤分支（W14-T3）。 */
    private void rebuildFlatRows() {
        flatRows.clear();
        // 2026-11-30 审计修复：root 展开态不再被强制——折叠/展开完全尊重用户状态
        // （首次挂根的默认展开移至 setRoot）
        if (labelFilter != null) {
            // W14-T3：子树命中数后序累计一次（IdentityMap——TreeNode 无 equals 语义按实例
            // 定位，nodeColors 同款），避免过滤 DFS 逐节点重复递归计数的 O(n²)
            java.util.IdentityHashMap<TreeNode, Integer> hits =
                    new java.util.IdentityHashMap<TreeNode, Integer>();
            subtreeHits(root, hits);
            flattenFiltered(root, 0, hits);
        } else {
            flatten(root, 0);
        }
        // 可见行数变化 = 首选高度变化：统一在此重排并广播（2026-11-28）。鼠标/键盘/程序化
        // 展开、折叠、setRoot 全部经由本方法——此前键盘 ←/→ 分支只 repaint 不 revalidate，
        // 行数变了而组件高度不跟；弹层宿主（树形选择）监听 "visibleRows" 同步外层限高。
        revalidate();
        int n = flatRows.size();
        if (n != visibleRowsAnnounced) {
            int old = visibleRowsAnnounced;
            visibleRowsAnnounced = n;
            firePropertyChange("visibleRows", old, n);
        }
    }

    /** 最近一次广播的可见行数（"visibleRows" 属性变更判定用）。 */
    private int visibleRowsAnnounced;

    /** 递归将可见节点按 DFS 序添加至扁平列表。 */
    private void flatten(TreeNode n, int depth) {
        flatRows.add(new FlatRow(n, depth));
        if (!n.hasChildren() || !n.isExpanded()) return;
        for (TreeNode c : n.getChildren()) flatten(c, depth + 1);
    }

    /** 子树命中数后序累计（过滤重建专用）：节点自身命中 + 全部后代命中数，登记入 hits。 */
    private int subtreeHits(TreeNode n, java.util.IdentityHashMap<TreeNode, Integer> hits) {
        int c = labelFilter.test(n.label) ? 1 : 0;
        for (TreeNode kid : n.getChildren()) c += subtreeHits(kid, hits);
        hits.put(n, Integer.valueOf(c));
        return c;
    }

    /** 过滤版 flatten：命中子树的节点按 DFS 序入视图；<b>命中祖先链自动展开</b>（呈现层
     *  展开——不读节点 expanded、不改字段，清除过滤后按既有展开态全量恢复）；无命中子树
     *  整枝滤除（hits == 0 不入视图）。 */
    private void flattenFiltered(TreeNode n, int depth, java.util.IdentityHashMap<TreeNode, Integer> hits) {
        if (hits.get(n).intValue() == 0) return;
        flatRows.add(new FlatRow(n, depth));
        if (!n.hasChildren()) return;
        for (TreeNode kid : n.getChildren()) flattenFiltered(kid, depth + 1, hits);
    }

    /** 根据 Y 坐标计算对应的行索引。 */
    private int rowAtPoint(Point p) {
        if (p.y < 2) return -1;
        int idx = (p.y - 2) / rowH;
        if (idx < 0 || idx >= flatRows.size()) return -1;
        return idx;
    }

    // --- Recursion utilities ---

    /** 递归展开节点及其所有后代。 */
    private void expandAllRecursive(TreeNode n) {
        if (n == null) return;
        if (n.hasChildren()) { n.setExpanded(true); for (TreeNode c : n.getChildren()) expandAllRecursive(c); }
    }

    /** 递归折叠节点及其所有后代。 */
    private void collapseAllRecursive(TreeNode n) {
        if (n == null) return;
        if (n.hasChildren()) { n.setExpanded(false); for (TreeNode c : n.getChildren()) collapseAllRecursive(c); }
    }

    /** 递归清除指定节点及其所有后代的选中状态。 */
    private void clearSelectionRecursive(TreeNode n) {
        if (n == null) return;
        n.setSelected(false);
        for (TreeNode c : n.getChildren()) clearSelectionRecursive(c);
    }

    /** 递归查找已选中的节点，通过 out[0] 返回。 */
    private void findSelectedRecursive(TreeNode n, TreeNode[] out) {
        if (out[0] != null) return;
        if (n.isSelected()) { out[0] = n; return; }
        for (TreeNode c : n.getChildren()) findSelectedRecursive(c, out);
    }

    /**
     * 自检方法：覆盖参数校验、树结构构建、展开/折叠、选中、点击/切换监听器、尺寸档位、EDT 渲染等。
     */
    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /**
     * 选中行底色（S-8 选中态语言统一）：`#ECF5FF` 系浅底 = lerp(primary, fillBlank, 0.9)。
     * <p>原实现选中行为「整行实心深 primary + 白字」，视觉强度远超 EP 惯例（EP 树选中仅浅底/文字变色），
     * 长列表中形成一串重色块；现统一为列表/树/菜单类「浅底 + primary 派生文字 + 2px 左指示条」语言。
     * dark 下 fillBlank 为深底，lerp 结果为深色调底，公式自动适配。</p>
     */
    Color selectedBg() { return ElementTheme.lerp(theme().getPrimary(), theme().getFillBlank(), 0.9f); }

    /**
     * 选中行文字墨（S-8）：primary 派生到对选中浅底 selectedBg ≥ 4.5:1
     * （light 下参照面即 #ECF5FF，与 AstButton.textStyleFg 同参照；dark 下 primary 本达标时原样返回）。
     */
    Color selectedInk() { return ElementTheme.ensureContrastMemo(theme().getPrimary(), selectedBg(), 4.5f); }

    /**
     * 选中行左指示条墨（S-8）：2px 左指示条为非文字图形，primary 派生到对 selectedBg ≥ 3.0:1
     * （WCAG 1.4.11；light 生 primary 对 #ECF5FF 仅 2.53:1，需派生）。
     */
    Color indicatorInk() { return ElementTheme.ensureContrastMemo(theme().getPrimary(), selectedBg(), 3.0f); }

    /**
     * hover 末态墨：主色对"满 hover 淡染合成面"（α18 主色叠 fillBlank 行底）派生到 ≥ 4.5:1
     * （AstTabs.selectedInk 同族公式，对照面取实际行底）。深色主题 primary 本达标时原样返回。
     */
    Color hoverInk() {
        Color p = theme().getPrimary();
        Color hoverFill = ElementTheme.composite(
                new Color(p.getRed(), p.getGreen(), p.getBlue(), 18), theme().getFillBlank());
        return ElementTheme.ensureContrastMemo(p, hoverFill, 4.5f);
    }

    // --- B1 节点级着色派生（批六追加；包私有：自检用同一公式断言，避免绘制与断言两套算法漂移） ---

    /**
     * 类型 → 主题类型色 token（B1）：与 AstTag 五类型色同源映射
     * （PRIMARY→primary、SUCCESS→success、WARNING→warning、DANGER→danger、INFO→info）。
     */
    Color kindColor(NodeKind k) {
        switch (k) {
            case PRIMARY: return theme().getPrimary();
            case SUCCESS: return theme().getSuccess();
            case WARNING: return theme().getWarning();
            case DANGER:  return theme().getDanger();
            default:      return theme().getInfo();
        }
    }

    /**
     * 类型行文字墨（B1）：类型色对<b>实际行底</b>（画布底：默认 fillBlank / 选中 selectedBg /
     * hover 合成面）派生到 ≥4.5:1（WCAG AA，绘制路径断言；canvas 须不透明）。
     */
    Color kindInk(NodeKind k, Color canvas) {
        return ElementTheme.ensureContrastMemo(kindColor(k), canvas, 4.5f);
    }

    /**
     * 类型点墨（B1）：类型色对实际行底派生到 ≥3:1（WCAG 1.4.11 非文字图形，
     * 选中行左指示条 indicatorInk 同族口径；canvas 须不透明）。
     */
    Color kindDotInk(NodeKind k, Color canvas) {
        return ElementTheme.ensureContrastMemo(kindColor(k), canvas, 3.0f);
    }

    /** 节点类型解析（B1）：styler 未设 / userObject 为 null / 返回 null → null（默认渲染）。 */
    private NodeKind kindOf(TreeNode n) {
        if (nodeStyler == null || n.userObject == null) return null;
        return nodeStyler.apply(n.userObject);
    }

    /** 节点显示文案解析（B1）：formatter 未设 / userObject 为 null / 返回 null → 回退 node.label。 */
    private String labelOf(TreeNode n) {
        if (nodeLabelFormatter == null || n.userObject == null) return n.label;
        String s = nodeLabelFormatter.apply(n.userObject);
        return s != null ? s : n.label;
    }

    /**
     * 断言自检：null 根节点/监听器/节点参数的 IAE 契约、三层样例树的展开/折叠/
     * 选中与渲染像素。
     */
    /** 自检辅助：直驱 WHEN_FOCUSED 键绑定的 Action。 */
    private static void assertKeyBindingThenFire(AstTree target, int keyCode) {
        Object name = target.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                .get(javax.swing.KeyStroke.getKeyStroke(keyCode, 0));
        assert name != null : "缺少键绑定 " + keyCode;
        javax.swing.Action a = target.getActionMap().get(name);
        a.actionPerformed(new java.awt.event.ActionEvent(target, 0, "key"));
    }

    /**
     * selfCheck 辅助：图中指定矩形内的「深墨」像素数（不透明且 RGB 均值 &lt; 128）——
     * 常规文字墨命中、禁用项占位灰（#C0C4CC 系）不命中。
     *
     * @param img 图像
     * @param x   矩形左缘
     * @param y   矩形上缘
     * @param w   矩形宽
     * @param h   矩形高
     * @return 深墨像素数
     */
    private static int countDarkInk(java.awt.image.BufferedImage img, int x, int y, int w, int h) {
        int n = 0;
        for (int yy = y; yy < y + h && yy < img.getHeight(); yy++) {
            for (int xx = x; xx < x + w && xx < img.getWidth(); xx++) {
                int p = img.getRGB(xx, yy);
                int lum = (((p >> 16) & 255) + ((p >> 8) & 255) + (p & 255)) / 3;
                if ((p >>> 24) > 0 && lum < 128) n++;
            }
        }
        return n;
    }

    protected void selfCheck() {
        // Constructor null guard
        boolean threw = false;
        try { new AstTree(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null root"; threw = false;
        try { new AstTree(new TreeNode("x")).setNodeClickListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null node click listener"; threw = false;
        try { new AstTree(new TreeNode("x")).setNodeToggleListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null toggle listener"; threw = false;
        try { new AstTree(new TreeNode("x")).expandNode(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null expand node"; threw = false;
        try { new AstTree(new TreeNode("x")).collapseNode(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null collapse node"; threw = false;
        try { new AstTree(new TreeNode("x")).toggleNode(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null toggle node"; threw = false;
        try { new AstTree(new TreeNode("x")).selectNode(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null select node"; threw = false;
        try { new AstTree(new TreeNode("x")).setRoot(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null setRoot"; threw = false;

        // TreeNode label null guard
        threw = false;
        try { new TreeNode(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "TreeNode null label"; threw = false;
        threw = false;
        try { new TreeNode("x").addChild(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "TreeNode null child";

        // Build a 3-level tree
        TreeNode root = new TreeNode("root");
        TreeNode a = new TreeNode("A");
        TreeNode a1 = new TreeNode("A1");
        TreeNode a2 = new TreeNode("A2");
        a.addChild(a1); a.addChild(a2);
        a.setExpanded(true);
        TreeNode b = new TreeNode("B");
        b.addChild(new TreeNode("B1"));
        // B collapsed by default
        root.addChild(a); root.addChild(b);

        AstTree tree = new AstTree(root);
        // root has children → auto-expanded → flat should contain root, A, A1, A2, B (B1 hidden)
        assert tree.flatRows.size() == 5 : "flat rows=5 (root+A+A1+A2+B); actual=" + tree.flatRows.size();
        assert tree.flatRows.get(0).node == root : "row0 = root";
        assert tree.flatRows.get(0).depth == 0 : "root depth 0";
        assert tree.flatRows.get(1).node == a : "row1 = A";
        assert tree.flatRows.get(1).depth == 1 : "A depth 1";
        assert tree.flatRows.get(2).node == a1 : "row2 = A1";
        assert tree.flatRows.get(2).depth == 2 : "A1 depth 2";
        assert tree.flatRows.get(3).node == a2 : "row3 = A2";
        assert tree.flatRows.get(4).node == b : "row4 = B";

        // Toggle B open → B1 visible
        tree.toggleNode(b);
        assert tree.flatRows.size() == 6 : "after expand B: flat=6; actual=" + tree.flatRows.size();
        assert tree.flatRows.get(5).node.label.equals("B1") : "row5 = B1";
        assert tree.flatRows.get(5).depth == 2 : "B1 depth 2";
        assert b.isExpanded() : "B now expanded";

        // Toggle B closed again
        tree.toggleNode(b);
        assert tree.flatRows.size() == 5 : "after collapse B: flat=5";
        assert !b.isExpanded() : "B collapsed";

        // expandAll
        tree.expandAll();
        // root(1) + A(1) + A1(1) + A2(1) + B(1) + B1(1) = 6
        assert tree.flatRows.size() == 6 : "expandAll flat=6; actual=" + tree.flatRows.size();
        assert b.isExpanded() : "B expanded after expandAll";
        assert a.isExpanded() : "A expanded after expandAll";

        // collapseAll — root 保持展开，子节点折叠 → flat = root + A + B
        tree.collapseAll();
        assert root.isExpanded() : "root still expanded after collapseAll";
        assert !a.isExpanded() : "A collapsed after collapseAll";
        assert !b.isExpanded() : "B collapsed after collapseAll";
        // root 自动展开 → flat = root + A + B = 3
        assert tree.flatRows.size() == 3 : "after collapseAll flat=3; actual=" + tree.flatRows.size();

        // select + getSelectedNode
        tree.expandAll();
        tree.selectNode(a2);
        assert a2.isSelected() : "A2 selected";
        assert !a.isSelected() : "A unselected";
        assert tree.getSelectedNode() == a2 : "getSelectedNode = A2";
        // select another → previous cleared
        tree.selectNode(b);
        assert !a2.isSelected() : "A2 unselected after B selected";
        assert b.isSelected() : "B selected";
        assert tree.getSelectedNode() == b : "getSelectedNode = B";

        // setRoot rebuilds flat — newRoot 自动展开 → newRoot + c1 = 2
        TreeNode newRoot = new TreeNode("newRoot");
        newRoot.addChild(new TreeNode("c1"));
        tree.setRoot(newRoot);
        assert tree.flatRows.size() == 2 : "setRoot → flat=2 (newRoot+c1); actual=" + tree.flatRows.size();
        assert tree.flatRows.get(0).node == newRoot : "row0 = newRoot";

        // Listener tests
        final TreeNode[] clicked = new TreeNode[1];
        final TreeNode[] toggled = new TreeNode[1];
        tree.setNodeClickListener(n -> clicked[0] = n);
        tree.setNodeToggleListener(n -> toggled[0] = n);
        // Paint + click test on EDT — 用 try/finally 确保 jf.dispose() 总执行，防止 JVM 挂起
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("Tree SC");
            jf.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            jf.setSize(400, 500); jf.setVisible(true);
            try {
                TreeNode r2 = new TreeNode("r");
                TreeNode x = new TreeNode("x");
                x.addChild(new TreeNode("x1"));
                x.addChild(new TreeNode("x2"));
                x.setExpanded(true); // 展开以便 x1/x2 可见
                r2.addChild(x);
                r2.addChild(new TreeNode("y"));
                AstTree t2 = new AstTree(r2);
                t2.setNodeClickListener(n -> clicked[0] = n);
                t2.setNodeToggleListener(n -> toggled[0] = n);
                JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new BorderLayout());
                cp.add(t2, BorderLayout.CENTER); jf.pack();
                // Off-screen paint to trigger assertContrast paths
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(320, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try { t2.paint(gg); } finally { gg.dispose(); }
                // Verify flat: r, x, x1, x2, y (x 已展开)
                assert t2.flatRows.size() == 5 : "t2 flat=5; actual=" + t2.flatRows.size();
                // Click row 1 (x) on its label area (past expander) → should select
                int labelY = 2 + 1 * t2.rowH + t2.rowH / 2;
                int labelX = LEFT_PAD + 1 * INDENT + EXPANDER_W + 8;
                t2.dispatchEvent(new MouseEvent(t2, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0, labelX, labelY, 0, false));
                t2.dispatchEvent(new MouseEvent(t2, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, labelX, labelY, 1, false));
                try { Thread.sleep(30); } catch (Throwable ignore) {}
                assert clicked[0] == x : "clicked label → x selected";
                assert x.isSelected() : "x marked selected";
                // ---- II5 双击 / 右键 ----
                final TreeNode[] doubleClicked = new TreeNode[1];
                final int[] provided = {0};
                t2.setNodeDoubleClickListener(n -> doubleClicked[0] = n);
                t2.setNodeContextMenuProvider(n -> { provided[0]++; return null; });   // 返回 null 不弹（避免真实弹窗）
                // 单击不触发双击回调
                t2.dispatchEvent(new MouseEvent(t2, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, labelX, labelY, 1, false));
                assert doubleClicked[0] == null : "单击不得触发双击回调";
                // 双击（clickCount=2）
                t2.dispatchEvent(new MouseEvent(t2, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, labelX, labelY, 2, false));
                assert doubleClicked[0] == x : "双击应触发双击回调";
                // 右键 → provider 被调用（返回 null 不弹）
                t2.dispatchEvent(new MouseEvent(t2, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                        java.awt.event.InputEvent.BUTTON3_DOWN_MASK, labelX, labelY, 1, false, java.awt.event.MouseEvent.BUTTON3));
                assert provided[0] == 1 : "右键应调用 provider, got " + provided[0];
                // 双击回调不影响单回调注册（再单击仍走 click）
                clicked[0] = null;
                t2.dispatchEvent(new MouseEvent(t2, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, labelX, labelY, 1, false));
                assert clicked[0] == x : "注册双击后单击回调仍应工作";
                // Click expander of x → toggle (collapse)
                int expX = LEFT_PAD + 1 * INDENT + EXPANDER_W / 2;
                t2.dispatchEvent(new MouseEvent(t2, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, expX, labelY, 1, false));
                try { Thread.sleep(30); } catch (Throwable ignore) {}
                assert !x.isExpanded() : "x collapsed after expander click";
                assert toggled[0] == x : "toggled listener fired with x";
                // Now flat should be r, x, y (x1/x2 hidden)
                assert t2.flatRows.size() == 3 : "after collapse flat=3; actual=" + t2.flatRows.size();
            } finally {
                jf.dispose();
            }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // 尺寸档位（R1）：行高随档位单调缩放，非法档位抛异常
        AstTree t3 = new AstTree(new TreeNode("r"));
        t3.setSize(AstTree.SIZE_LARGE);
        int hL = t3.getPreferredSize().height;
        t3.setSize(AstTree.SIZE_DEFAULT);
        int hD = t3.getPreferredSize().height;
        t3.setSize(AstTree.SIZE_SMALL);
        int hS = t3.getPreferredSize().height;
        assert hL > hD && hD > hS : "AstTree 档位行高应单调递减 L>D>S, got " + hL + "," + hD + "," + hS;
        threw = false;
        try { t3.setSize(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstTree 非法档位应抛异常";

        // ==================== 复选模式（mac 批 4） ====================
        // 参数校验
        threw = false;
        try { new AstTree(new TreeNode("x")).addCheckListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null check listener"; threw = false;
        try { new AstTree(new TreeNode("x")).setNodeChecked(null, true); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null setNodeChecked"; threw = false;
        try { new AstTree(new TreeNode("x")).setCheckedRows(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null setCheckedRows"; threw = false;
        try { new AstTree(new TreeNode("x")).setCheckedRows(new int[]{3}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setCheckedRows 越界应抛异常";

        // 结构：R > CA(CA1,CA2) + CB(CB1)
        TreeNode croot = new TreeNode("R");
        TreeNode ca = new TreeNode("CA");
        TreeNode ca1 = new TreeNode("CA1");
        TreeNode ca2 = new TreeNode("CA2");
        ca.addChild(ca1); ca.addChild(ca2);
        TreeNode cb = new TreeNode("CB");
        TreeNode cb1 = new TreeNode("CB1");
        cb.addChild(cb1);
        croot.addChild(ca); croot.addChild(cb);
        AstTree ct = new AstTree(croot);
        ct.expandAll();
        // 可见行：R(0) CA(1) CA1(2) CA2(3) CB(4) CB1(5)
        assert ct.flatRows.size() == 6 : "复选结构 flat=6; actual=" + ct.flatRows.size();

        // 开关关闭：getCheckedRows 恒空、不污染数据模型、初始全空
        assert !ct.isCheckable() : "默认不开复选";
        assert ct.getCheckedRows().length == 0 : "未开启时 getCheckedRows 恒空";
        assert ct.checkStateOf(croot) == AstTree.CheckState.UNCHECKED : "初始全未勾选";
        assert !ca1.isSelected() && !ca.isSelected() : "勾选状态不写 TreeNode.selected";

        // 开启 + setCheckedRows：勾父 → 子全勾（行 1 = CA）
        ct.setCheckable(true);
        assert ct.isCheckable() : "setCheckable(true) 生效";
        ct.setCheckedRows(new int[]{1});
        assert ct.checkStateOf(ca) == AstTree.CheckState.CHECKED : "勾父后 CA CHECKED";
        assert ct.checkStateOf(ca1) == AstTree.CheckState.CHECKED : "勾父 → 子 CA1 全勾";
        assert ct.checkStateOf(ca2) == AstTree.CheckState.CHECKED : "勾父 → 子 CA2 全勾";
        assert ct.checkStateOf(croot) == AstTree.CheckState.PARTIAL : "CA 勾 CB 空 → R 半选";
        assert ct.checkStateOf(cb) == AstTree.CheckState.UNCHECKED : "CB 未受影响";
        int[] checked = ct.getCheckedRows();
        assert checked.length == 3 : "getCheckedRows = CA/CA1/CA2 三行, got " + checked.length;
        assert checked[0] == 1 && checked[1] == 2 && checked[2] == 3 : "getCheckedRows 行号 1/2/3";

        // 子取消 → 父半选；全子取消 → 父空
        ct.setNodeChecked(ca1, false);
        assert ct.checkStateOf(ca1) == AstTree.CheckState.UNCHECKED : "CA1 已取消";
        assert ct.checkStateOf(ca) == AstTree.CheckState.PARTIAL : "子取消 → CA 半选";
        assert ct.checkStateOf(croot) == AstTree.CheckState.PARTIAL : "半选向上传播 → R 半选";
        checked = ct.getCheckedRows();
        assert checked.length == 1 && checked[0] == 3 : "仅 CA2 仍勾选（行 3）";
        ct.setNodeChecked(ca2, false);
        assert ct.checkStateOf(ca) == AstTree.CheckState.UNCHECKED : "全子取消 → CA 空";
        assert ct.checkStateOf(croot) == AstTree.CheckState.UNCHECKED : "R 回到未选";

        // 子全勾 → 父自动勾
        ct.setNodeChecked(cb1, true);
        assert ct.checkStateOf(cb) == AstTree.CheckState.CHECKED : "唯一子勾 → CB 自动勾";
        ct.setNodeChecked(ca1, true);
        ct.setNodeChecked(ca2, true);
        assert ct.checkStateOf(ca) == AstTree.CheckState.CHECKED : "子全勾 → CA 自动勾";
        assert ct.checkStateOf(croot) == AstTree.CheckState.CHECKED : "子全勾 → R 自动勾";
        assert ct.getCheckedRows().length == 6 : "全树勾选 → 6 行";

        // 半选父节点点击 → 全选子树；已选点击 → 全不选
        ct.setNodeChecked(ca1, false);
        assert ct.checkStateOf(ca) == AstTree.CheckState.PARTIAL : "CA 回到半选";
        ct.toggleCheck(ca); // 包内可见，模拟复选框点击路径
        assert ct.checkStateOf(ca1) == AstTree.CheckState.CHECKED : "半选点击 → 子全勾";
        ct.toggleCheck(ca);
        assert ct.checkStateOf(ca) == AstTree.CheckState.UNCHECKED : "已选点击 → 子全不选";

        // setCheckedRows 替换语义：先清空再设置
        ct.setCheckedRows(new int[]{5});
        assert ct.checkStateOf(ca) == AstTree.CheckState.UNCHECKED : "替换语义：旧勾选被清";
        assert ct.checkStateOf(cb1) == AstTree.CheckState.CHECKED : "行 5 = CB1 勾选";

        // 监听器：用户/编程式勾选触发一次，参数为触发节点
        final TreeNode[] checkFired = {null};
        Consumer<TreeNode> cl = n -> checkFired[0] = n;
        ct.addCheckListener(cl);
        ct.setNodeChecked(ca1, true);
        assert checkFired[0] == ca1 : "setNodeChecked 触发监听";
        checkFired[0] = null;
        ct.setCheckedRows(new int[]{0});
        assert checkFired[0] == croot : "setCheckedRows 触发监听（首个节点）";
        checkFired[0] = null;
        ct.removeCheckListener(cl);
        ct.setNodeChecked(ca2, true);
        assert checkFired[0] == null : "removeCheckListener 后不再回调";

        // 复选框点击（EDT + 真实窗口）：复选框命中切换、标签区仍走选中
        final Throwable[] ckErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf2 = new JFrame("Tree Check SC");
            jf2.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            jf2.setSize(400, 500);
            try {
                TreeNode cr = new TreeNode("r");
                TreeNode px = new TreeNode("px");
                px.addChild(new TreeNode("p1"));
                px.addChild(new TreeNode("p2"));
                cr.addChild(px);
                cr.addChild(new TreeNode("q"));
                AstTree t4 = new AstTree(cr);
                t4.expandAll();
                t4.setCheckable(true);
                JPanel cp2 = (JPanel) jf2.getContentPane(); cp2.setLayout(new BorderLayout());
                cp2.add(t4, BorderLayout.CENTER); jf2.pack();
                // 复选模式下离屏渲染触发绘制路径（含复选框三态）
                java.awt.image.BufferedImage img2 = new java.awt.image.BufferedImage(320, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg2 = img2.createGraphics();
                try { t4.paint(gg2); } finally { gg2.dispose(); }
                // 行 1 = px；点复选框 → 勾选子树；标签区点击 → 选中（不触发勾选）
                int rowY = 2 + 1 * t4.rowH + t4.rowH / 2;
                int cbx = t4.checkboxX(1) + CHECK_BOX / 2;
                t4.dispatchEvent(new MouseEvent(t4, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, cbx, rowY, 1, false));
                assert t4.checkStateOf(px) == AstTree.CheckState.CHECKED : "复选框点击 → px 子树勾选";
                assert !px.isSelected() : "复选框点击不改变行选中";
                int lbx = t4.checkboxX(1) + CHECK_BOX + 8;
                t4.dispatchEvent(new MouseEvent(t4, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, lbx, rowY, 1, false));
                assert px.isSelected() : "标签区点击仍走行选中";
                assert t4.checkStateOf(px) == AstTree.CheckState.CHECKED : "标签点击不影响勾选";
            } finally {
                jf2.dispose();
            }
        }}); } catch (Throwable t) { ckErr[0] = t; }
        if (ckErr[0] != null) throw new RuntimeException(ckErr[0]);

        // 开关关闭零变化：getCheckedRows 恒空、点击行为回退为选中/展开、复选集合不再外显
        ct.setCheckable(false);
        assert !ct.isCheckable() : "setCheckable(false) 生效";
        assert ct.getCheckedRows().length == 0 : "关闭后 getCheckedRows 恒空";
        ct.collapseAll(); ct.expandAll();
        assert ct.flatRows.size() == 6 : "关闭复选后展开行为零变化";
        ct.selectNode(ca1);
        assert ca1.isSelected() && ct.getSelectedNode() == ca1 : "关闭复选后选中行为零变化";
        // 关闭态离屏渲染：无复选框符号（不出现勾选填充色）
        // 先清选中：TreeNode 选中态在共享模型上，选中行现在为浅色调底（S-8），不再与
        // checkedFill（加深 primary）相邻，但为保持「本断言只关心复选框填充」的单一前提仍先清选中
        ca1.setSelected(false);
        AstTree ctPlain = new AstTree(croot);
        ctPlain.setSize(320, 200);
        java.awt.image.BufferedImage img3 = new java.awt.image.BufferedImage(320, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg3 = img3.createGraphics();
        try { ctPlain.paint(gg3); } finally { gg3.dispose(); }
        assert countNear(img3, ctPlain.checkedFill(), 8) == 0 : "未开启复选不应出现勾选填充色";

        // 对比度：白符号 vs 加深 primary 底（三态复选框同规范）+ element-dark 跨主题
        assertContrast(Color.WHITE, ct.checkedFill(), "AstTree 复选白符号 vs 勾选底");
        String savedTreeTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            assertContrast(Color.WHITE, ct.checkedFill(), "AstTree 复选白符号 vs 勾选底 (element-dark)");
            // Wave3 ⑥ N2：未选环（controlBorder token，1.4.11 ≥3:1）
            assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                    "element-dark AstTree 未选环 on 行底 (1.4.11)", 3.0f);
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTreeTheme);
        }
        assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                "AstTree 未选环 on 行底 (1.4.11)", 3.0f);

        // Wave3 终审 M1 钉（绘制级像素，按行采样复选框带——避开文字 AA 灰阶串扰）：禁用树
        // 复选描边回 borderBase（与 AstTriStateCheckBox 同口径，inactive 豁免）——禁用带内
        // 不得出现 controlBorder 系描边（启用未选环才是它）；启用对照：未选环 controlBorder 系
        // 描边出现。撤回（禁用仍走 controlBorder）即红。
        // 注：AstTree 复选框几何无 0.5f 像素内缩（与 AstCheckbox 默认样式不同），1f 描边
        // 落在像素边界上呈 ~50% 覆盖——期望色按描边 token 对相邻底 50% 混合计（拖拽淡染
        // 像素钉同口径，tol 8 吸收取整差）。
        {
            TreeNode m1r = new TreeNode("m1");
            m1r.addChild(new TreeNode("a"));
            m1r.addChild(new TreeNode("b"));
            AstTree m1t = new AstTree(m1r);
            m1t.setCheckable(true);
            m1t.setSize(320, 200);
            m1t.setEnabled(false);
            java.awt.image.BufferedImage m1img = new java.awt.image.BufferedImage(
                    320, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D m1g = m1img.createGraphics();
            try { m1t.paint(m1g); } finally { m1g.dispose(); }
            // 禁用：描边 borderBase 对 fillBase 50% 混合出现；controlBorder 对 fillBase 混合（撤修签名）为 0
            Color m1DisExpect = ElementTheme.lerp(
                    m1t.theme().getBorderBase(), m1t.theme().getFillBase(), 0.5f);
            Color m1DisRevert = ElementTheme.lerp(
                    m1t.theme().getControlBorder(), m1t.theme().getFillBase(), 0.5f);
            int m1DisBase = 0, m1DisCtrl = 0;
            for (int i = 0; i < m1t.flatRows.size(); i++) {
                int d = m1t.flatRows.get(i).depth;
                java.awt.image.BufferedImage band = m1img.getSubimage(
                        m1t.checkboxX(d), 2 + i * m1t.rowH + (m1t.rowH - CHECK_BOX) / 2,
                        CHECK_BOX, CHECK_BOX);
                m1DisBase += countNear(band, m1DisExpect, 8);
                m1DisCtrl += countNear(band, m1DisRevert, 8);
            }
            assert m1DisBase > 0
                    : "M1：禁用复选描边应为 borderBase 系（TriState 同口径）";
            assert m1DisCtrl == 0
                    : "M1：禁用复选带不得出现 controlBorder 系描边（启用未选环专属）, px=" + m1DisCtrl;
            m1t.setEnabled(true);
            java.awt.image.BufferedImage m1img2 = new java.awt.image.BufferedImage(
                    320, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D m1g2 = m1img2.createGraphics();
            try { m1t.paint(m1g2); } finally { m1g2.dispose(); }
            // 启用对照：controlBorder 对 fillBlank 50% 混合出现
            Color m1EnExpect = ElementTheme.lerp(
                    m1t.theme().getControlBorder(), m1t.theme().getFillBlank(), 0.5f);
            int m1EnCtrl = 0;
            for (int i = 0; i < m1t.flatRows.size(); i++) {
                int d = m1t.flatRows.get(i).depth;
                java.awt.image.BufferedImage band = m1img2.getSubimage(
                        m1t.checkboxX(d), 2 + i * m1t.rowH + (m1t.rowH - CHECK_BOX) / 2,
                        CHECK_BOX, CHECK_BOX);
                m1EnCtrl += countNear(band, m1EnExpect, 8);
            }
            assert m1EnCtrl > 0 : "M1 对照：启用未选环描边为 controlBorder 系";
        }

        // ---- dark 分支（回归：行背景/行文字曾硬编码白色，深色主题下白底浅字不可见）----
        // 修复后行底 = theme().getFillBlank()（element-dark #141414）、
        // 行文字 = textPrimary：切深色主题后重跑对比度断言与离屏绘制，采样行底像素 == fillBlank，
        // finally 恢复原主题（无论成败）。
        final String savedDarkTheme = theme().getName();
        final Throwable[] darkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                String[] darkThemes = { "element-dark" };
                for (final String dark : darkThemes) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    // 对比度断言（dark：textPrimary 对 fillBlank 行底）
                    assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                            "AstTree idle row (" + dark + ")");
                    // 离屏绘制触发 paint 路径内全部 assertContrast，并采样行底像素 == fillBlank
                    AstTree dt = new AstTree(croot);
                    dt.expandAll();
                    dt.setCheckable(true);
                    Dimension dps = dt.getPreferredSize();
                    dt.setSize(dps.width, dps.height);
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            dps.width, dps.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dt.paint(dgg); } finally { dgg.dispose(); }
                    Color dfb = theme().getFillBlank();
                    // 首行中部像素（避开展开图标/复选框，纯行底区域）
                    int px = dimg.getRGB(dps.width - 20, dt.rowH / 2 + 2);
                    int dSample = Math.abs(((px >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((px >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((px & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " 行底应为 fillBlank, px=" + px
                            + " fillBlank=" + dfb.getRGB();
                    // 文字像素可见性：末行文字区应出现大量接近 textPrimary 的不透明像素
                    int textPixels = countNear(dimg, theme().getTextPrimary(), 60);
                    assert textPixels > 0 : dark + " 行文字应可见（textPrimary 像素缺失）";
                }
            } catch (Throwable t) { darkErr[0] = t; }
        }}); } catch (Throwable t) { darkErr[0] = t; }
        // finally 恢复原主题（无论成败）
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedDarkTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedDarkTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (darkErr[0] != null) throw new RuntimeException(darkErr[0]);
        assert savedDarkTheme.equals(theme().getName()) : "dark 分支后主题现场应恢复";

        assertKeyboardAccessible(this, "AstTree");

        // ---- S-8 选中态语言（像素级）：选中行 = 浅底 selectedBg + 2px 左指示条 indicatorInk
        //      + selectedInk 文字墨（对绘制实际使用的色断言，跨主题公式派生） ----
        TreeNode sroot = new TreeNode("sroot");
        TreeNode sleafA = new TreeNode("leaf甲");
        TreeNode sleafB = new TreeNode("leaf乙");
        sroot.addChild(sleafA); sroot.addChild(sleafB);
        AstTree st8 = new AstTree(sroot);
        st8.selectNode(sleafA);   // flatRows: sroot(0) sleafA(1) sleafB(2)，选中行 = 1
        st8.setSize(320, 120);
        java.awt.image.BufferedImage s8img = new java.awt.image.BufferedImage(
                320, 120, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D s8g = s8img.createGraphics();
        try { st8.paint(s8g); } finally { s8g.dispose(); }
        int s8y = st8.rowH + st8.rowH / 2 + 2;   // 选中行（行 1）中部
        Color s8bgPx = new Color(s8img.getRGB(160, s8y));
        assert nearColor8(s8bgPx, st8.selectedBg())
                : "S-8 选中行底应为浅底 selectedBg, px=" + s8bgPx + " expected=" + st8.selectedBg();
        Color s8indPx = new Color(s8img.getRGB(0, s8y));
        assert nearColor8(s8indPx, st8.indicatorInk())
                : "S-8 选中行左缘应为 2px 指示条 indicatorInk, px=" + s8indPx + " expected=" + st8.indicatorInk();
        assert countNear(s8img, st8.selectedInk(), 60) > 0
                : "S-8 选中行应有 selectedInk 文字墨像素";
        // 非选中行左缘不得出现指示条
        Color idleIndPx = new Color(s8img.getRGB(0, st8.rowH / 2 + 2));
        assert nearColor8(idleIndPx, theme().getFillBlank())
                : "S-8 非选中行左缘不应有指示条, px=" + idleIndPx;

        // ---- 四主题对比度矩阵：选中行文字/左指示条 on 浅选中底、hover 末态墨（对绘制实际使用的色断言）----
        String savedTreeInkTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(selectedInk(), selectedBg(), tn + " AstTree 选中行文字 on 选中浅底");
                assertContrast(indicatorInk(), selectedBg(), tn + " AstTree 左指示条 on 选中浅底", 3.0f);
                assertContrast(hoverInk(), theme().getFillBlank(), tn + " AstTree hover 末态墨 on 行底");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTreeInkTheme);
        }
        assert savedTreeInkTheme.equals(theme().getName()) : "Tree 对比度矩阵后主题现场应恢复";

        // 评审批 D：层级虚线开关默认关闭
        {
            AstTree gt = new AstTree(new AstTree.TreeNode("根节点"));
            assert !gt.isShowGuideLines() : "虚线连接线应默认关闭（评审批 D）";
            gt.setShowGuideLines(true);
            assert gt.isShowGuideLines() : "setShowGuideLines(true) 应生效";
        }
        // ---- M3#16 hover 行带脏区像素不变：两帧差分 confined + 双路 samePixels ----
        // 协议同 AstTabs：仅驱动 "hover" 通道进度（行墨 lerp + 淡染底是唯一视觉变化）。
        {
            TreeNode hr = new TreeNode("r");
            hr.addChild(new TreeNode("行一"));
            hr.addChild(new TreeNode("行二"));
            AstTree ht = new AstTree(hr);
            ht.setSize(240, 5 * 26 + 4);
            ht.hoverIndex = 2;
            ht.hoverBandRow = 2;   // 驱动通道（不派发鼠标事件，直接指定动画作用行）
            ht.anim.get("hover").go(0f, 1f);
            ht.anim.get("hover").stop();   // 冻结帧值，隔离真实时钟 tick
            Rectangle r1 = ht.hoverRowDirtyBounds();
            java.awt.image.BufferedImage i1 = new java.awt.image.BufferedImage(
                    ht.getWidth(), ht.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g1 = i1.createGraphics();
            try { ht.paint(g1); } finally { g1.dispose(); }
            ht.anim.get("hover").go(0.5f, 1f);
            ht.anim.get("hover").stop();   // 冻结半程帧值
            Rectangle r2 = ht.hoverRowDirtyBounds();
            // 双路参照：上一帧之上无裁剪整绘（真实 RepaintManager 语义）
            java.awt.image.BufferedImage i2 = new java.awt.image.BufferedImage(
                    ht.getWidth(), ht.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = i2.createGraphics();
            g2.drawImage(i1, 0, 0, null);
            try { ht.paint(g2); } finally { g2.dispose(); }
            Rectangle dirty = r1.union(r2);
            assert AstTabs.diffConfined(i1, i2, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "tree hover 两帧差分应限于行带 " + dirty;
            assert AstTabs.anyDiff(i1, i2, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "tree hover 应在行带内产生实际差异";
            java.awt.image.BufferedImage i3 = new java.awt.image.BufferedImage(
                    i1.getWidth(), i1.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g3 = i3.createGraphics();
            g3.drawImage(i1, 0, 0, null);
            g3.setClip(dirty);
            try { ht.paint(g3); } finally { g3.dispose(); }
            assert AstTabs.samePixels(i3, i2) : "tree hover 行带裁剪重绘应与整绘逐位一致";
            ht.anim.stopAll();
        }

        // ---- B1 节点级渲染定制（批六追加）：默认逐位不变 + 类型点/类型墨 + 文案 formatter + 双主题 AA ----
        {
            // 场景：根(无 userObject) > 甲("warn"→WARNING) / 乙("info"→INFO) / 丙(无 userObject)
            TreeNode kbRoot = new TreeNode("根");
            TreeNode kA = new TreeNode("甲"); kA.userObject = "warn";
            TreeNode kB = new TreeNode("乙"); kB.userObject = "info";
            TreeNode kC = new TreeNode("丙");
            kbRoot.addChild(kA); kbRoot.addChild(kB); kbRoot.addChild(kC);
            AstTree b1 = new AstTree(kbRoot);
            assert b1.flatRows.size() == 4 : "B1 前置 flat=4, actual=" + b1.flatRows.size();
            final int kW = 320, kH = 4 * 26 + 4;
            b1.setSize(kW, kH);
            java.awt.image.BufferedImage kDefault = new java.awt.image.BufferedImage(
                    kW, kH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D kg1 = kDefault.createGraphics();
            try { b1.paint(kg1); } finally { kg1.dispose(); }

            // ⑴ null 回退逐位一致：styler 返回 null + formatter 返回 null == 未设（samePixels 全图）
            b1.setNodeStyler(u -> null);
            b1.setNodeLabelFormatter(u -> null);
            java.awt.image.BufferedImage kNullBack = new java.awt.image.BufferedImage(
                    kW, kH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D kg2 = kNullBack.createGraphics();
            try { b1.paint(kg2); } finally { kg2.dispose(); }
            assert AstTabs.samePixels(kDefault, kNullBack)
                    : "B1 styler/formatter 返回 null 应逐位回退默认渲染";

            // ⑵ 类型点 + 类型墨：甲=WARNING、乙=INFO，丙（无 userObject）默认
            //    lambda 用 u.toString() 自证「库内只对非 null userObject 查询」契约（null 入参必 NPE）
            b1.setNodeStyler(u -> "warn".equals(u.toString()) ? NodeKind.WARNING
                    : ("info".equals(u.toString()) ? NodeKind.INFO : null));
            java.awt.image.BufferedImage kTyped = new java.awt.image.BufferedImage(
                    kW, kH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D kg3 = kTyped.createGraphics();
            try { b1.paint(kg3); } finally { kg3.dispose(); }
            int dotX = LEFT_PAD + 1 * INDENT + EXPANDER_W + 8 + KIND_DOT_D / 2;   // 深度 1 行标签前缀位圆心（caret→文字 gap 8 同步）
            Color expWarnDot = b1.kindDotInk(NodeKind.WARNING, theme().getFillBlank());
            Color expInfoDot = b1.kindDotInk(NodeKind.INFO, theme().getFillBlank());
            assert nearColor8(new Color(kTyped.getRGB(dotX, 2 + 26 + 13)), expWarnDot)
                    : "B1 甲行应出现 WARNING 类型点, px=" + new Color(kTyped.getRGB(dotX, 41))
                      + " expected=" + expWarnDot;
            assert nearColor8(new Color(kTyped.getRGB(dotX, 2 + 2 * 26 + 13)), expInfoDot)
                    : "B1 乙行应出现 INFO 类型点";
            // 未标记行（丙，无 userObject）：前缀位不得出现类型点（仍为行底）
            assert nearColor8(new Color(kTyped.getRGB(dotX, 2 + 3 * 26 + 13)), theme().getFillBlank())
                    : "B1 丙行（无 userObject）不应出现类型点";
            // 未标记行（根/丙）整行带逐位不变（默认墨色现状）
            assert AstTabs.samePixelsInRect(kDefault, kTyped, 0, 2, kW - 1, 2 + 26 - 1)
                    : "B1 根行（无 userObject）应逐位不变";
            assert AstTabs.samePixelsInRect(kDefault, kTyped, 0, 2 + 3 * 26, kW - 1, 2 + 4 * 26 - 1)
                    : "B1 丙行（无 userObject）应逐位不变";
            // 标记行文字墨 = 类型语义深墨（对画布底派生，行带内出现派生色像素）
            assert countNear(kTyped.getSubimage(0, 2 + 26, kW, 26),
                    b1.kindInk(NodeKind.WARNING, theme().getFillBlank()), 60) > 0
                    : "B1 甲行文字应为 WARNING 派生墨";
            assert countNear(kTyped.getSubimage(0, 2 + 2 * 26, kW, 26),
                    b1.kindInk(NodeKind.INFO, theme().getFillBlank()), 60) > 0
                    : "B1 乙行文字应为 INFO 派生墨";
            // 类型色 token 映射（AstTag 五类型色同源）
            assert b1.kindColor(NodeKind.PRIMARY).equals(theme().getPrimary())
                    && b1.kindColor(NodeKind.SUCCESS).equals(theme().getSuccess())
                    && b1.kindColor(NodeKind.WARNING).equals(theme().getWarning())
                    && b1.kindColor(NodeKind.DANGER).equals(theme().getDanger())
                    && b1.kindColor(NodeKind.INFO).equals(theme().getInfo())
                    : "B1 类型色映射应与主题 token 一致";

            // ⑶ setNodeStyler(null) 清除 → 全图逐位回默认
            b1.setNodeStyler(null);
            java.awt.image.BufferedImage kCleared = new java.awt.image.BufferedImage(
                    kW, kH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D kg4 = kCleared.createGraphics();
            try { b1.paint(kg4); } finally { kg4.dispose(); }
            assert AstTabs.samePixels(kDefault, kCleared) : "B1 setNodeStyler(null) 应逐位回默认";

            // ⑷ 文案 formatter：替换（u.length() 对 null 必 NPE，兼证「无 userObject 不查询」）
            b1.setNodeLabelFormatter(u -> "◆" + u + "号");
            java.awt.image.BufferedImage kFmt = new java.awt.image.BufferedImage(
                    kW, kH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D kg5 = kFmt.createGraphics();
            try { b1.paint(kg5); } finally { kg5.dispose(); }
            assert !AstTabs.samePixelsInRect(kDefault, kFmt, 0, 2 + 26, kW - 1, 2 + 2 * 26 - 1)
                    : "B1 formatter 应替换甲行文案（行带应有差异）";
            assert AstTabs.samePixelsInRect(kDefault, kFmt, 0, 2, kW - 1, 2 + 26 - 1)
                    && AstTabs.samePixelsInRect(kDefault, kFmt, 0, 2 + 3 * 26, kW - 1, 2 + 4 * 26 - 1)
                    : "B1 无 userObject 行文案不应被 formatter 改动";
            // formatter 返回 null → 回退 node.label（全图逐位）
            b1.setNodeLabelFormatter(u -> null);
            java.awt.image.BufferedImage kFmtNull = new java.awt.image.BufferedImage(
                    kW, kH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D kg6 = kFmtNull.createGraphics();
            try { b1.paint(kg6); } finally { kg6.dispose(); }
            assert AstTabs.samePixels(kDefault, kFmtNull) : "B1 formatter 返回 null 应逐位回默认";
            b1.setNodeLabelFormatter(null);

            // ⑸ 两 styler 共存：类型点 + 派生墨 + 替换文案同帧可见
            b1.setNodeStyler(u -> "warn".equals(u.toString()) ? NodeKind.DANGER
                    : ("info".equals(u.toString()) ? NodeKind.SUCCESS : null));
            b1.setNodeLabelFormatter(u -> "#" + u);
            java.awt.image.BufferedImage kBoth = new java.awt.image.BufferedImage(
                    kW, kH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D kg7 = kBoth.createGraphics();
            try { b1.paint(kg7); } finally { kg7.dispose(); }
            assert nearColor8(new Color(kBoth.getRGB(dotX, 2 + 26 + 13)),
                    b1.kindDotInk(NodeKind.DANGER, theme().getFillBlank()))
                    : "B1 共存：甲行应出现 DANGER 类型点";
            assert countNear(kBoth.getSubimage(0, 2 + 26, kW, 26),
                    b1.kindInk(NodeKind.DANGER, theme().getFillBlank()), 60) > 0
                    : "B1 共存：甲行文字应为 DANGER 派生墨";
            assert !AstTabs.samePixelsInRect(kTyped, kBoth, 54, 2 + 26, kW - 9, 2 + 2 * 26 - 1)
                    : "B1 共存：formatter 文案替换应同时可见";
            b1.setNodeStyler(null);
            b1.setNodeLabelFormatter(null);

            // ⑹ 选中行上的类型点/文字墨：对 selectedBg 派生（选中浅底上的类型墨）
            b1.setNodeStyler(u -> "warn".equals(u.toString()) ? NodeKind.WARNING : null);
            b1.selectNode(kA);
            java.awt.image.BufferedImage kSel = new java.awt.image.BufferedImage(
                    kW, kH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D kg8 = kSel.createGraphics();
            try { b1.paint(kg8); } finally { kg8.dispose(); }
            assert nearColor8(new Color(kSel.getRGB(dotX, 2 + 26 + 13)),
                    b1.kindDotInk(NodeKind.WARNING, b1.selectedBg()))
                    : "B1 选中行类型点应对 selectedBg 派生";
            assert countNear(kSel.getSubimage(0, 2 + 26, kW, 26),
                    b1.kindInk(NodeKind.WARNING, b1.selectedBg()), 60) > 0
                    : "B1 选中行文字应为 WARNING 对 selectedBg 的派生墨";
            kA.setSelected(false);
            b1.setNodeStyler(null);

            // ⑺ 明暗双主题 AA 矩阵 + 派生随主题（light ≠ dark）+ dark 离屏绘制触发绘制路径断言
            String savedB1Theme = theme().getName();
            Color b1InkLight = null, b1DotLight = null, b1InkDark = null, b1DotDark = null;
            try {
                for (String tn : new String[]{"element-light", "element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(tn);
                    for (NodeKind k : NodeKind.values()) {
                        assertContrast(kindInk(k, theme().getFillBlank()), theme().getFillBlank(),
                                tn + " B1 " + k + " 文字墨 on 行底");
                        assertContrast(kindDotInk(k, theme().getFillBlank()), theme().getFillBlank(),
                                tn + " B1 " + k + " 类型点 on 行底", 3.0f);
                        assertContrast(kindInk(k, selectedBg()), selectedBg(),
                                tn + " B1 " + k + " 文字墨 on 选中底");
                    }
                    if (tn.endsWith("light")) {
                        b1InkLight = kindInk(NodeKind.WARNING, theme().getFillBlank());
                        b1DotLight = kindDotInk(NodeKind.WARNING, theme().getFillBlank());
                    } else {
                        b1InkDark = kindInk(NodeKind.WARNING, theme().getFillBlank());
                        b1DotDark = kindDotInk(NodeKind.WARNING, theme().getFillBlank());
                    }
                }
                assert !b1InkLight.equals(b1InkDark) : "B1 类型墨派生应随主题变化（light≠dark）";
                assert !b1DotLight.equals(b1DotDark) : "B1 类型点派生应随主题变化（light≠dark）";
                // dark 离屏绘制（触发绘制路径 AA 断言）+ 采样类型点像素 = dark 派生色
                TreeNode dRoot = new TreeNode("根");
                TreeNode dA = new TreeNode("甲"); dA.userObject = "warn";
                dRoot.addChild(dA);
                AstTree b1d = new AstTree(dRoot);
                b1d.setNodeStyler(u -> "warn".equals(u.toString()) ? NodeKind.WARNING : null);
                b1d.setSize(kW, 2 * 26 + 4);
                java.awt.image.BufferedImage kDark = new java.awt.image.BufferedImage(
                        kW, 2 * 26 + 4, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D kg9 = kDark.createGraphics();
                try { b1d.paint(kg9); } finally { kg9.dispose(); }
                assert nearColor8(new Color(kDark.getRGB(dotX, 2 + 26 + 13)), b1DotDark)
                        : "B1 dark 主题类型点应取 dark 派生色, px="
                          + new Color(kDark.getRGB(dotX, 41)) + " expected=" + b1DotDark;
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedB1Theme);
            }
            assert savedB1Theme.equals(theme().getName()) : "B1 主题矩阵后主题现场应恢复";
        }

        // ---- 行级交互禁用（2026-11-27 用户实测缺陷修复；AstTreeSelect 弹层里不可选节点的底层支撑）----
        // 修复前 AstTree 只有整树启用/禁用、无节点级概念：AstTreeSelect 的禁用节点在弹层里与普通行
        // 无异（常规墨色、照常 hover 变底色），只在点击监听里被事后拒绝——用户看不出哪项不可选。
        // 契约（setRowDisabledPredicate 命中的行）：① 不参与 hover 高亮；② 点击标签区不选中、不派发
        // 点击回调（展开钮照常可点——禁用的分支节点其子级可能可选）；③ 标签静音渲染（无常规墨色像素）；
        // ④ 键盘导航绕开——↑↓ 跳过、→ 落到首个可交互子节点、← 回到最近的可交互祖先；
        // ⑤ 运行时变更（谓词 / 节点禁用标志）后正被 hover 的行若已变禁用行 → 高亮立即收回（记忆行
        // 一并清零，淡染不残留）；⑥ 复选模式下禁用行的复选框不可点。
        {
            TreeNode dRoot = new TreeNode("根");
            TreeNode okA = new TreeNode("可选甲");
            TreeNode off = new TreeNode("禁用项");
            TreeNode offChild = new TreeNode("禁用之子");
            TreeNode okC = new TreeNode("可选丙");
            TreeNode okB = new TreeNode("可选乙");
            off.addChild(offChild);
            off.addChild(okC);          // 禁用分支下的可选子节点
            dRoot.addChild(okA);
            dRoot.addChild(off);
            dRoot.addChild(okB);
            dRoot.setExpanded(true);
            AstTree dt = new AstTree(dRoot);
            dt.setSize(260, 7 * dt.getRowHeight() + 4);
            final List<TreeNode> clicks = new ArrayList<TreeNode>();
            dt.setNodeClickListener(new Consumer<TreeNode>() {
                public void accept(TreeNode n) { clicks.add(n); }
            });
            final boolean[] offNow = {false};   // 运行时开关：置 true 后「可选甲」变为禁用行
            dt.setRowDisabledPredicate(new java.util.function.Predicate<TreeNode>() {
                public boolean test(TreeNode n) { return n == off || n == offChild || (offNow[0] && n == okA); }
            });
            int rowMid = dt.getRowHeight() / 2;
            // 行序（禁用项展开后）：0 根 / 1 可选甲 / 2 禁用项 / 3 禁用之子 / 4 可选丙 / 5 可选乙
            // ① hover：行 2（禁用项）不高亮；行 1（可选甲）照常
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(),
                    0, 80, 2 * dt.getRowHeight() + 2 + rowMid, 0, false));
            assert dt.hoverIndex == -1 : "禁用行不得出现 hover 高亮, hoverIndex=" + dt.hoverIndex;
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(),
                    0, 80, 1 * dt.getRowHeight() + 2 + rowMid, 0, false));
            assert dt.hoverIndex == 1 : "可选行 hover 应照常, hoverIndex=" + dt.hoverIndex;
            // ② 点击：禁用行标签区不选中、不派发；可选行照常
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    0, 80, 2 * dt.getRowHeight() + 2 + rowMid, 1, false));
            assert !off.isSelected() && clicks.isEmpty() : "点击禁用行标签区不得选中、不得派发点击回调";
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    0, 80, 1 * dt.getRowHeight() + 2 + rowMid, 1, false));
            assert okA.isSelected() && clicks.size() == 1 && clicks.get(0) == okA
                    : "点击可选行应选中并派发点击回调, selected=" + dt.getSelectedNode() + " clicks=" + clicks;
            // 展开钮：禁用的分支节点仍可展开，且不派发点击回调
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    0, LEFT_PAD + INDENT + EXPANDER_W / 2, 2 * dt.getRowHeight() + 2 + rowMid, 1, false));
            assert off.isExpanded() : "禁用分支节点的展开钮应照常可点";
            assert clicks.size() == 1 : "点展开钮不派发点击回调, clicks=" + clicks;
            // ③ 渲染：禁用行标签无常规墨色（深色）像素；可选行有
            java.awt.image.BufferedImage dImg = new java.awt.image.BufferedImage(
                    dt.getWidth(), dt.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D dg = dImg.createGraphics();
            try { dt.paint(dg); } finally { dg.dispose(); }
            int labelX = LEFT_PAD + INDENT + EXPANDER_W + 8;   // caret→文字 gap 8 同步
            int offDark = countDarkInk(dImg, labelX, 2 * dt.getRowHeight() + 2, 120, dt.getRowHeight());
            int okDark = countDarkInk(dImg, labelX, 1 * dt.getRowHeight() + 2, 120, dt.getRowHeight());
            assert offDark == 0 : "禁用行标签应静音渲染（无常规墨色像素）, dark=" + offDark;
            assert okDark > 0 : "可选行标签应为常规墨色, dark=" + okDark;
            // dark 主题下静音墨须可读（禁用行仍承载信息；light 沿用禁用项占位灰惯例）
            String savedRowOffTheme = theme().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                assertContrast(dt.rowDisabledInk(), dt.theme().getFillBlank(), "AstTree 禁用行标签墨 dark");
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedRowOffTheme);
            }
            // ④a ↓/↑：自可选甲跳过两行禁用落到可选丙，再落到可选乙；↑ 原路跳回
            assertKeyBindingThenFire(dt, KeyEvent.VK_DOWN);
            assert dt.getSelectedNode() == okC : "↓ 应跳过禁用行落到首个可交互行, selected=" + dt.getSelectedNode();
            assertKeyBindingThenFire(dt, KeyEvent.VK_DOWN);
            assert dt.getSelectedNode() == okB : "↓ 可选丙 → 可选乙, selected=" + dt.getSelectedNode();
            assertKeyBindingThenFire(dt, KeyEvent.VK_UP);
            assert dt.getSelectedNode() == okC : "↑ 可选乙 → 可选丙, selected=" + dt.getSelectedNode();
            assertKeyBindingThenFire(dt, KeyEvent.VK_UP);
            assert dt.getSelectedNode() == okA : "↑ 应跳过禁用行, selected=" + dt.getSelectedNode();
            // ④b →：自禁用分支节点进入子级，落到首个可交互子节点（跳过禁用之子）
            dt.selectNode(off);
            assertKeyBindingThenFire(dt, KeyEvent.VK_RIGHT);
            assert dt.getSelectedNode() == okC : "→ 应落到首个可交互子节点, selected=" + dt.getSelectedNode();
            // ④c ←：自可选丙回父级，父节点禁用 → 落到最近的可交互祖先（根）
            assertKeyBindingThenFire(dt, KeyEvent.VK_LEFT);
            assert dt.getSelectedNode() == dRoot : "← 应回到最近的可交互祖先, selected=" + dt.getSelectedNode();
            // ⑤ 运行时变更：正被 hover 的「可选甲」变为禁用行 → 行号与记忆行一并清零（淡染立即消失）
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(),
                    0, 80, 5 * dt.getRowHeight() + 2 + rowMid, 0, false));
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(),
                    0, 80, 1 * dt.getRowHeight() + 2 + rowMid, 0, false));
            assert dt.hoverIndex == 1 && dt.hoverBandRow == 1 : "前提：可选甲处于 hover 态";
            offNow[0] = true;
            dt.refreshRowDisabled();      // 可选谓词 / 节点禁用标志运行时变更后的重估入口
            assert dt.hoverIndex == -1 && dt.hoverBandRow == -1
                    : "hover 行变为禁用行后高亮应立即收回: hoverIndex=" + dt.hoverIndex + " band=" + dt.hoverBandRow;
            offNow[0] = false;
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(),
                    0, 80, 1 * dt.getRowHeight() + 2 + rowMid, 0, false));
            assert dt.hoverIndex == 1 : "恢复可选后 hover 应照常, hoverIndex=" + dt.hoverIndex;
            dt.setRowDisabledPredicate(new java.util.function.Predicate<TreeNode>() {
                public boolean test(TreeNode n) { return n == okA; }
            });
            assert dt.hoverIndex == -1 && dt.hoverBandRow == -1
                    : "替换谓词后命中禁用的 hover 行应收回高亮: hoverIndex=" + dt.hoverIndex + " band=" + dt.hoverBandRow;
            dt.setRowDisabledPredicate(new java.util.function.Predicate<TreeNode>() {
                public boolean test(TreeNode n) { return n == off || n == offChild; }
            });
            // ⑥ 复选模式：禁用行的复选框不可点；可选行照常
            dt.setCheckable(true);
            int cbX = dt.checkboxX(1) + CHECK_BOX / 2;
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    0, cbX, 2 * dt.getRowHeight() + 2 + rowMid, 1, false));
            assert dt.getCheckedRows().length == 0
                    : "点击禁用行的复选框不得勾选, checked=" + java.util.Arrays.toString(dt.getCheckedRows());
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    0, cbX, 1 * dt.getRowHeight() + 2 + rowMid, 1, false));
            assert dt.getCheckedRows().length == 1 && dt.getCheckedRows()[0] == 1
                    : "点击可选行的复选框应勾选, checked=" + java.util.Arrays.toString(dt.getCheckedRows());
            dt.setCheckable(false);
            assert clicks.size() == 1 : "点复选框不派发点击回调, clicks=" + clicks;
        }

        // ---- 批 B：hover 渐出消费记忆行——mouseExited 后 hoverIndex=-1，淡出帧原行仍受染 ----
        {
            TreeNode hbRoot = new TreeNode("r");
            hbRoot.addChild(new TreeNode("一"));
            hbRoot.addChild(new TreeNode("二"));
            hbRoot.addChild(new TreeNode("三"));
            AstTree hbt = new AstTree(hbRoot);
            hbt.setSize(240, 3 * 26 + 4);
            hbt.hoverIndex = -1;                  // mouseExited 后现场
            hbt.hoverBandRow = 1;                 // 记忆行 = 原 hover 行
            hbt.anim.setProgress("hover", 0.5f);  // 淡出半程
            java.awt.image.BufferedImage hbImg = new java.awt.image.BufferedImage(
                    240, 3 * 26 + 4, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D hbg = hbImg.createGraphics();
            try { hbt.paint(hbg); } finally { hbg.dispose(); }
            Color hbp = theme().getPrimary();
            Color hbExpect = ElementTheme.composite(
                    new Color(hbp.getRed(), hbp.getGreen(), hbp.getBlue(), Math.round(18 * 0.5f)),
                    theme().getFillBlank());
            Color hbGot = new Color(hbImg.getRGB(200, 1 * 26 + 2 + 13));
            assert nearColor8(hbGot, hbExpect)
                    : "批B 渐出半程原行应仍受 hover 淡染, got " + hbGot + " expect " + hbExpect;
            Color hbIdle = new Color(hbImg.getRGB(200, 2 * 26 + 2 + 13));
            assert nearColor8(hbIdle, theme().getFillBlank())
                    : "批B 非记忆行不应受染, got " + hbIdle;
        }

        // ---- II2 方向键盘（JTree 惯例）：↑/↓ 行移 + ←/→ 折叠展开/父子跳转 ----
        // 自建独立树避免依赖前段展开状态：R(展开) > A(展开) > A1,A2；B(折叠) > B1
        TreeNode kr = new TreeNode("R");
        TreeNode ka = new TreeNode("A"); kr.addChild(ka);
        TreeNode ka1 = new TreeNode("A1"); ka.addChild(ka1);
        TreeNode ka2 = new TreeNode("A2"); ka.addChild(ka2);
        TreeNode kb = new TreeNode("B"); kr.addChild(kb);
        kb.addChild(new TreeNode("B1"));
        AstTree kt = new AstTree(kr);
        ka.setExpanded(true);   // 仅根自动展开；手动展开 A 使 A1/A2 可见（键动作会自 rebuild）
        org.swelement.framework.util.KeyboardNavSupport.assertArrowNavigable(kt,
                new int[]{java.awt.event.KeyEvent.VK_UP, java.awt.event.KeyEvent.VK_DOWN,
                        java.awt.event.KeyEvent.VK_LEFT, java.awt.event.KeyEvent.VK_RIGHT}, "AstTree");
        kt.selectNode(ka2);
        assertKeyBindingThenFire(kt, java.awt.event.KeyEvent.VK_DOWN);
        assert kt.getSelectedNode() == kb : "↓ 应选中 B（A2 的下一可见行）";
        assertKeyBindingThenFire(kt, java.awt.event.KeyEvent.VK_UP);
        assert kt.getSelectedNode() == ka2 : "↑ 应回 A2";
        kt.selectNode(kr);
        assertKeyBindingThenFire(kt, java.awt.event.KeyEvent.VK_UP);
        assert kt.getSelectedNode() == kr : "首行 ↑ 应保持（无环绕）";
        kt.selectNode(kb);
        assertKeyBindingThenFire(kt, java.awt.event.KeyEvent.VK_RIGHT);
        assert kb.isExpanded() : "→ 应展开 B";
        assert kt.getSelectedNode() == kb : "首次 → 只展开不改选中";
        assertKeyBindingThenFire(kt, java.awt.event.KeyEvent.VK_RIGHT);
        assert kt.getSelectedNode() == kb.getChildren().get(0) : "已展开再 → 应去首子";
        assertKeyBindingThenFire(kt, java.awt.event.KeyEvent.VK_LEFT);
        assert kt.getSelectedNode() == kb : "← 应回父 B";
        assertKeyBindingThenFire(kt, java.awt.event.KeyEvent.VK_LEFT);
        assert !kb.isExpanded() : "← 应折叠 B";
        kt.selectNode(kr);
        assertKeyBindingThenFire(kt, java.awt.event.KeyEvent.VK_LEFT);
        assert kt.getSelectedNode() == kr : "根 ← 应无操作";

        // ===== W2-4：懒装载（spec 2026-10-26-w2-batch §F2）=====
        AstTree.TreeNode ln = new AstTree.TreeNode("车间A");
        ln.setLazyChildren(true);
        assert ln.hasChildren() && ln.isLazyChildren() : "懒标记节点 hasChildren 应为 true（画箭头）";
        AstTree.TreeNode preExp = new AstTree.TreeNode("车间B");
        preExp.addChild(new AstTree.TreeNode("产线B1"));
        preExp.setExpanded(true);
        AstTree.TreeNode root2 = new AstTree.TreeNode("工厂");
        root2.addChild(ln); root2.addChild(preExp);
        preExp.getChildren().get(0).setSelected(true);
        // ① 同步装载：物化 + 展开 + 兄弟展开/选中保留
        final java.util.List<String> loadedLabels = new java.util.ArrayList<String>();
        final AstTree lt = new AstTree(root2);
        lt.setChildLoader(new AstTree.ChildLoader() {
            /** 同步装载：两产线。 */
            public void loadChildren(AstTree.TreeNode node, java.util.function.Consumer<List<AstTree.TreeNode>> result) {
                loadedLabels.add(node.label);
                List<AstTree.TreeNode> cs = new ArrayList<AstTree.TreeNode>();
                cs.add(new AstTree.TreeNode("产线A1")); cs.add(new AstTree.TreeNode("产线A2"));
                result.accept(cs);
            }
        });
        lt.expandNode(ln);
        assert !ln.isLazyChildren() && ln.isExpanded() && ln.getChildren().size() == 2 : "同步装载物化两子并展开";
        assert loadedLabels.contains("车间A") : "供给器按节点调用";
        assert preExp.isExpanded() && preExp.getChildren().get(0).isSelected()
                : "兄弟展开态与选中态不得因装载丢失（增量物化）";
        boolean sawA1 = false, sawB1 = false;
        lt.rebuildFlatRows();
        for (FlatRow fr : lt.flatRows) {
            String rl = fr.node.label;
            if ("产线A1".equals(rl)) sawA1 = true;
            if ("产线B1".equals(rl)) sawB1 = true;
        }
        assert sawA1 && sawB1 : "装载后行集含新子与既有子, A1=" + sawA1 + " B1=" + sawB1;
        // ② 空结果 → 落叶（箭头收回）
        AstTree.TreeNode emptyN = new AstTree.TreeNode("空车间");
        emptyN.setLazyChildren(true);
        AstTree lt2 = new AstTree(emptyN);
        lt2.setChildLoader(new AstTree.ChildLoader() {
            /** 空结果。 */
            public void loadChildren(AstTree.TreeNode node, java.util.function.Consumer<List<AstTree.TreeNode>> result) { result.accept(null); }
        });
        lt2.expandNode(emptyN);
        assert !emptyN.isLazyChildren() && !emptyN.hasChildren() && !emptyN.isExpanded()
                : "空结果落叶：懒标记清、无子、箭头收回";
        // ③ 无供给器：懒节点展开 → 落叶回落
        AstTree.TreeNode ln3 = new AstTree.TreeNode("无载车间");
        ln3.setLazyChildren(true);
        AstTree lt3 = new AstTree(ln3);
        lt3.expandNode(ln3);
        assert !ln3.isLazyChildren() && !ln3.hasChildren() : "无供给器回落叶子语义";
        // ④ 异步装载 + 终局守卫（回调引用直持——确定性 REV 靶点）
        final AstTree.TreeNode an = new AstTree.TreeNode("异步车间");
        an.setLazyChildren(true);
        final AstTree at = new AstTree(an);
        final java.util.List<java.util.function.Consumer<List<AstTree.TreeNode>>> pending = new ArrayList<java.util.function.Consumer<List<AstTree.TreeNode>>>();
        at.setChildLoader(new AstTree.ChildLoader() {
            /** 异步：扣住回调由测试择机投放。 */
            public void loadChildren(AstTree.TreeNode node, java.util.function.Consumer<List<AstTree.TreeNode>> result) { pending.add(result); }
        });
        at.expandNode(an);
        assert pending.size() == 1 : "展开即调供给器";
        at.dispose();   // 终局在途
        List<AstTree.TreeNode> late = new ArrayList<AstTree.TreeNode>();
        late.add(new AstTree.TreeNode("迟到子"));
        pending.get(0).accept(late);   // 迟到回调投放（EDT 守卫应拦截物化——label 仍无子）
        assert an.getChildren().isEmpty() : "dispose 后迟到回调不得物化（A1 守卫）";
        // 守卫在清懒标记之前返回——树已 dispose 弃用，标记存留无害（可观察面是子未物化）

        // 批二（2026-11-05）：findNode/findNodeByUserObject/scrollToNode/checkAll/uncheckAll
        {
            AstTree.TreeNode r = new AstTree.TreeNode("root");
            AstTree.TreeNode n1 = new AstTree.TreeNode("n1");
            AstTree.TreeNode n11 = new AstTree.TreeNode("n11");
            n1.userObject = "U-11";
            n1.addChild(n11);
            AstTree.TreeNode n2 = new AstTree.TreeNode("n2");
            r.addChild(n1);
            r.addChild(n2);
            n1.setExpanded(false);   // n11 折叠——findNode 仍应可查（深搜含未展开）
            AstTree ft = new AstTree(r);
            assert ft.findNode(new java.util.function.Predicate<AstTree.TreeNode>() {
                public boolean test(AstTree.TreeNode n) { return "n11".equals(n.label); }
            }) == n11 : "findNode 谓词命中（含折叠子树）";
            assert ft.findNodeByUserObject("U-11") == n1 : "findNodeByUserObject 命中";
            assert ft.findNodeByUserObject("nope") == null : "userObject 未命中 null";
            assert ft.findNodeByUserObject(null) == r : "null 目标匹配首个 null userObject 节点（null==null 语义）";
            boolean fpT = false;
            try { ft.findNode(null); } catch (IllegalArgumentException e) { fpT = true; }
            assert fpT : "findNode(null 谓词) 应 IAE";
            // scrollToNode：折叠链展开 + 行可见（无滚动容器时 scrollRectToVisible 为 no-op，断言展开态）
            ft.setSize(200, 500);
            ft.scrollToNode(n11);
            assert n1.isExpanded() : "scrollToNode 应展开祖先链";
            boolean foundVisible = false;
            for (int i = 0; i < ft.flatRows.size(); i++) {
                if (ft.flatRows.get(i).node == n11) { foundVisible = true; break; }
            }
            assert foundVisible : "scrollToNode 后目标应在可见行";
            ft.scrollToNode(null);   // null no-op 不炸
            // checkAll / uncheckAll（setCheckable 前提？——勾选族在 checkable=false 下的行为一致性由既有断言覆盖）
            ft.setCheckable(true);
            ft.checkAll();
            assert ft.getCheckedRows().length == ft.flatRows.size()
                    : "checkAll 后全部行勾选, got " + ft.getCheckedRows().length
                      + " of " + ft.flatRows.size();
            ft.uncheckAll();
            assert ft.getCheckedRows().length == 0 : "uncheckAll 后清空";
        }

                // 批三：getNodeByPath + setNodeColor
        {
            AstTree.TreeNode pr = new AstTree.TreeNode("root");
            AstTree.TreeNode pa = new AstTree.TreeNode("a");
            AstTree.TreeNode pb = new AstTree.TreeNode("b");
            AstTree.TreeNode pab = new AstTree.TreeNode("ab");
            pa.addChild(pab);
            pr.addChild(pa);
            pr.addChild(pb);
            AstTree pt = new AstTree(pr);
            assert pt.getNodeByPath("a", "ab") == pab : "路径命中深层";
            assert pt.getNodeByPath("b") == pb : "浅层命中";
            assert pt.getNodeByPath("a", "nope") == null : "断路 null";
            assert pt.getNodeByPath() == pr : "空路径=根";
            java.awt.Color nc = new java.awt.Color(0x11, 0x22, 0x33);
            pt.setNodeColor(pb, nc);
            assert nc.equals(pt.getNodeColor(pb)) : "nodeColor 读回";
            pt.setNodeColor(pb, null);
            assert pt.getNodeColor(pb) == null : "清除";
            boolean npT = false;
            try { pt.setNodeColor(null, nc); } catch (IllegalArgumentException e) { npT = true; }
            assert npT : "null node IAE";
        }

        // ---- A5：监听器多播（三槽 nodeClick/nodeDoubleClick/nodeToggle；样板同 AstInputNumber）----
        // 触发走用户路径：合成鼠标事件（标签区单击 / clickCount=2 双击 / 展开箭头），与上方既有用例同范式
        {
            final Throwable[] a5Err = {null};
            final TreeNode a5p = new TreeNode("p");
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    // 结构：r(展开) > p(展开: p1,p2) + y —— 行 0=r / 1=p / 2=p1 / 3=p2 / 4=y
                    TreeNode a5r = new TreeNode("r");
                    a5p.addChild(new TreeNode("p1"));
                    a5p.addChild(new TreeNode("p2"));
                    a5p.setExpanded(true);
                    a5r.addChild(a5p);
                    a5r.addChild(new TreeNode("y"));
                    final AstTree a5t = new AstTree(a5r);
                    final int a5LabelY = 2 + 1 * a5t.rowH + a5t.rowH / 2;
                    final int a5LabelX = LEFT_PAD + 1 * INDENT + EXPANDER_W + 8;   // 标签区（expander 之后）
                    final int a5ExpX = LEFT_PAD + 1 * INDENT + EXPANDER_W / 2;     // 展开箭头区
                    final java.util.List<String> a5click = new java.util.ArrayList<String>();
                    final java.util.List<String> a5dbl = new java.util.ArrayList<String>();
                    final java.util.List<String> a5tog = new java.util.ArrayList<String>();
                    java.util.function.Consumer<TreeNode> a5c1 = n -> a5click.add("一:" + n.label);
                    java.util.function.Consumer<TreeNode> a5c2 = n -> a5click.add("二:" + n.label);
                    java.util.function.Consumer<TreeNode> a5d1 = n -> a5dbl.add("一:" + n.label);
                    java.util.function.Consumer<TreeNode> a5d2 = n -> a5dbl.add("二:" + n.label);
                    java.util.function.Consumer<TreeNode> a5g1 = n -> a5tog.add("一:" + n.label);
                    java.util.function.Consumer<TreeNode> a5g2 = n -> a5tog.add("二:" + n.label);
                    a5t.addNodeClickListener(a5c1);
                    a5t.addNodeClickListener(a5c2);
                    a5t.addNodeDoubleClickListener(a5d1);
                    a5t.addNodeDoubleClickListener(a5d2);
                    a5t.addNodeToggleListener(a5g1);
                    a5t.addNodeToggleListener(a5g2);
                    // ① 双监听按注册序都触发（三槽；后注册不覆盖 = l1 仍收）
                    a5t.dispatchEvent(new MouseEvent(a5t, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, a5LabelX, a5LabelY, 1, false));
                    assert a5click.equals(java.util.Arrays.asList("一:p", "二:p"))
                            : "① click 双监听注册序: " + a5click;
                    assert a5dbl.isEmpty() : "① 单击不得触发双击槽: " + a5dbl;
                    a5t.dispatchEvent(new MouseEvent(a5t, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, a5LabelX, a5LabelY, 2, false));
                    assert a5dbl.equals(java.util.Arrays.asList("一:p", "二:p"))
                            : "① doubleClick 双监听注册序: " + a5dbl;
                    assert a5click.size() == 2 : "① 双击不得触发单击槽: " + a5click;
                    a5t.dispatchEvent(new MouseEvent(a5t, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, a5ExpX, a5LabelY, 1, false));
                    assert a5tog.equals(java.util.Arrays.asList("一:p", "二:p"))
                            : "① toggle 双监听注册序: " + a5tog;
                    assert !a5p.isExpanded() : "① 展开箭头点击后 p 应折叠";
                    // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果（三槽）
                    a5click.clear(); a5dbl.clear(); a5tog.clear();
                    a5t.removeNodeClickListener(a5c1);
                    a5t.removeNodeClickListener(a5c1);
                    a5t.removeNodeClickListener(null);
                    a5t.removeNodeClickListener(n -> {});
                    a5t.removeNodeDoubleClickListener(a5d1);
                    a5t.removeNodeDoubleClickListener(a5d1);
                    a5t.removeNodeDoubleClickListener(null);
                    a5t.removeNodeToggleListener(a5g1);
                    a5t.removeNodeToggleListener(a5g1);
                    a5t.removeNodeToggleListener(n -> {});
                    a5t.dispatchEvent(new MouseEvent(a5t, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, a5LabelX, a5LabelY, 1, false));
                    a5t.dispatchEvent(new MouseEvent(a5t, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, a5LabelX, a5LabelY, 2, false));
                    a5t.dispatchEvent(new MouseEvent(a5t, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, a5ExpX, a5LabelY, 1, false));
                    assert a5click.equals(java.util.Arrays.asList("二:p")) : "③ remove 后 click 仅 l2: " + a5click;
                    assert a5dbl.equals(java.util.Arrays.asList("二:p")) : "③ remove 后 double 仅 l2: " + a5dbl;
                    assert a5tog.equals(java.util.Arrays.asList("二:p")) : "③ remove 后 toggle 仅 l2: " + a5tog;
                    // ④ add(null) IAE（三槽）
                    boolean a5Threw = false;
                    try { a5t.addNodeClickListener(null); } catch (IllegalArgumentException e) { a5Threw = true; }
                    assert a5Threw : "④ addNodeClickListener(null) 应抛 IAE"; a5Threw = false;
                    try { a5t.addNodeDoubleClickListener(null); } catch (IllegalArgumentException e) { a5Threw = true; }
                    assert a5Threw : "④ addNodeDoubleClickListener(null) 应抛 IAE"; a5Threw = false;
                    try { a5t.addNodeToggleListener(null); } catch (IllegalArgumentException e) { a5Threw = true; }
                    assert a5Threw : "④ addNodeToggleListener(null) 应抛 IAE";
                    // ⑤ 旧 setter 回归：legacy 槽先/多播后（click/toggle 的 null IAE 已于文首断言）
                    a5click.clear(); a5dbl.clear(); a5tog.clear();
                    a5t.setNodeClickListener(n -> a5click.add("旧:" + n.label));
                    a5t.setNodeDoubleClickListener(n -> a5dbl.add("旧:" + n.label));
                    a5t.setNodeToggleListener(n -> a5tog.add("旧:" + n.label));
                    a5t.dispatchEvent(new MouseEvent(a5t, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, a5LabelX, a5LabelY, 1, false));
                    a5t.dispatchEvent(new MouseEvent(a5t, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, a5LabelX, a5LabelY, 2, false));
                    a5t.dispatchEvent(new MouseEvent(a5t, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, a5ExpX, a5LabelY, 1, false));
                    assert a5click.equals(java.util.Arrays.asList("旧:p", "二:p"))
                            : "⑤ click legacy 先/多播后: " + a5click;
                    assert a5dbl.equals(java.util.Arrays.asList("旧:p", "二:p"))
                            : "⑤ double legacy 先/多播后: " + a5dbl;
                    assert a5tog.equals(java.util.Arrays.asList("旧:p", "二:p"))
                            : "⑤ toggle legacy 先/多播后: " + a5tog;
                    // ⑤b setNodeDoubleClickListener(null) = 清除（原体：null 不抛 IAE），清除后仅多播 l2
                    a5t.setNodeDoubleClickListener(null);
                    a5dbl.clear();
                    a5t.dispatchEvent(new MouseEvent(a5t, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, a5LabelX, a5LabelY, 2, false));
                    assert a5dbl.equals(java.util.Arrays.asList("二:p"))
                            : "⑤b double null 清除后仅多播: " + a5dbl;
                } catch (Throwable t) { a5Err[0] = t; }
            }}); } catch (Throwable t) { a5Err[0] = t; }
            if (a5Err[0] != null) throw new RuntimeException(a5Err[0]);
        }

        // ===== W7-T2（2026-11-12）运行时增量口 appendChild / removeNode =====
        {
            // 结构：R(自动展开) > A(展开: A1,A2) + B(折叠: B1) → flat=5（B 折叠 B1 不可见）
            TreeNode w7r = new TreeNode("W7R");
            TreeNode w7a = new TreeNode("W7A");
            TreeNode w7a1 = new TreeNode("W7A1");
            TreeNode w7a2 = new TreeNode("W7A2");
            w7a.addChild(w7a1); w7a.addChild(w7a2);
            w7a.setExpanded(true);
            TreeNode w7b = new TreeNode("W7B");
            w7b.addChild(new TreeNode("W7B1"));
            w7r.addChild(w7a); w7r.addChild(w7b);
            AstTree w7t = new AstTree(w7r);
            assert w7t.flatRows.size() == 5
                    : "W7 前置 flat=5（B 折叠 B1 不可见）, actual=" + w7t.flatRows.size();
            // ① appendChild：展开父下追加 → 行数+1、新子按深度落位（变异抽查靶：删 rebuildFlatRows 即红）
            TreeNode w7a3 = new TreeNode("W7A3");
            w7t.appendChild(w7a, w7a3);
            assert w7t.flatRows.size() == 6
                    : "appendChild 后可见行应 +1, actual=" + w7t.flatRows.size();
            assert w7t.flatRows.get(4).node == w7a3 && w7t.flatRows.get(4).depth == 2
                    : "新子应紧随 A2 之后、深度 2";
            // 折叠父下追加 → 不增可见行；展开后一并可见
            w7t.appendChild(w7b, new TreeNode("W7B2"));
            assert w7t.flatRows.size() == 6 : "折叠父下追加不应增可见行";
            w7t.expandNode(w7b);
            assert w7t.flatRows.size() == 8
                    : "展开 B 后两子可见, actual=" + w7t.flatRows.size();
            // ② 展开态按节点身份保留：先展开某节点→remove 其兄弟→仍展开；remove 后行减
            w7t.removeNode(w7a);
            assert w7b.isExpanded() : "removeNode 兄弟子树后 B 展开态应保留（按节点身份）";
            assert w7t.flatRows.size() == 4
                    : "remove A 子树后 flat=4（R,B,B1,B2）, actual=" + w7t.flatRows.size();
            assert !w7a.isExpanded() : "被移除子树根展开态应清理（重挂不复活）";
            // ③ 悬空键清理：勾选/自定义色随被移除子树出登记（重挂不复活）
            TreeNode c7r = new TreeNode("C7R");
            TreeNode c7p = new TreeNode("C7P");
            TreeNode c7c = new TreeNode("C7C");
            c7p.addChild(c7c);
            c7r.addChild(c7p);
            c7p.setExpanded(true);
            AstTree c7t = new AstTree(c7r);
            c7t.setCheckable(true);
            c7t.setNodeChecked(c7c, true);
            c7t.setNodeColor(c7c, new Color(0x11, 0x22, 0x33));
            c7t.removeNode(c7p);
            c7t.appendChild(c7r, c7p);
            c7t.rebuildFlatRows();
            assert c7t.checkStateOf(c7c) == AstTree.CheckState.UNCHECKED
                    : "被移除子树勾选登记应清理（重挂不复活）";
            assert c7t.getNodeColor(c7c) == null : "被移除子树自定义色应清理";
            // ④ IAE 家族：appendChild null 参 ×2 / removeNode null/根/树外
            w7t.removeNode(w7b.getChildren().get(1));   // 撤 B2 → 行减
            assert w7t.flatRows.size() == 3
                    : "remove B2 后 flat=3, actual=" + w7t.flatRows.size();
            boolean w7threw = false;
            try { w7t.appendChild(null, new TreeNode("x")); } catch (IllegalArgumentException e) { w7threw = true; }
            assert w7threw : "appendChild(null,·) 应 IAE"; w7threw = false;
            try { w7t.appendChild(w7r, null); } catch (IllegalArgumentException e) { w7threw = true; }
            assert w7threw : "appendChild(·,null) 应 IAE"; w7threw = false;
            try { w7t.removeNode(null); } catch (IllegalArgumentException e) { w7threw = true; }
            assert w7threw : "removeNode(null) 应 IAE"; w7threw = false;
            try { w7t.removeNode(w7r); } catch (IllegalArgumentException e) { w7threw = true; }
            assert w7threw : "removeNode(根) 应 IAE"; w7threw = false;
            try { w7t.removeNode(new TreeNode("游离")); } catch (IllegalArgumentException e) { w7threw = true; }
            assert w7threw : "removeNode(树外节点) 应 IAE"; w7threw = false;
            // ⑤ appendChild 树内校验（W8-T1 ④，与 removeNode 树外 IAE 对称）：树外父追加 → IAE；
            //     树内判定含根自身（从 getRoot() 可达即树内）——根下追加照常生效
            try {
                w7t.appendChild(new TreeNode("游离父"), new TreeNode("子"));
            } catch (IllegalArgumentException e) {
                w7threw = e.getMessage() != null && e.getMessage().contains("parent 不在本树内");
            }
            assert w7threw : "appendChild(树外父,·) 应 IAE（与 removeNode 树外 IAE 对称）";
            TreeNode w7tail = new TreeNode("W7Tail");
            w7t.appendChild(w7r, w7tail);   // 根可达 → 树内（含根自身），照常追加
            assert w7t.flatRows.size() == 4 && w7t.flatRows.get(3).node == w7tail
                    : "根下追加应生效且落末行（树内判定不得误伤根自身）, actual=" + w7t.flatRows.size();
        }

        // ==================== W14-T3：filter(String)/setFilter(Predicate) 搜索过滤 ====================
        // 契约：命中节点可见 + 命中路径自动展开（呈现层虚拟展开——不改节点 expanded 字段，
        // 清除过滤后按既有展开态全量恢复）；无命中 → 零可见行；null/空关键字 = 清除。
        TreeNode ftrRoot = new TreeNode("系统");
        TreeNode ftrUsers = new TreeNode("用户管理");
        TreeNode ftrAdmin = new TreeNode("管理员");
        TreeNode ftrNormal = new TreeNode("普通用户");
        ftrUsers.addChild(ftrAdmin); ftrUsers.addChild(ftrNormal);
        ftrRoot.addChild(ftrUsers);
        ftrRoot.addChild(new TreeNode("角色管理"));
        AstTree ftr = new AstTree(ftrRoot);
        assert ftr.flatRows.size() == 3 : "前置：根展开、二层折叠（3 可见行）, got " + ftr.flatRows.size();
        ftr.filter("管理员");
        assert ftr.flatRows.size() == 3
                && ftr.flatRows.get(0).node == ftrRoot && ftr.flatRows.get(1).node == ftrUsers
                && ftr.flatRows.get(2).node == ftrAdmin
                : "命中节点可见+命中路径自动展开（系统→用户管理→管理员）, got " + ftr.flatRows.size();
        assert !ftrUsers.isExpanded() : "呈现层展开：节点 expanded 字段不被修改";
        ftr.setFilter(new java.util.function.Predicate<String>() {
            public boolean test(String label) { return label.contains("管理"); }
        });
        assert ftr.flatRows.size() == 4
                : "谓词口：管理×3 命中 + 根路径（4 可见行）, got " + ftr.flatRows.size();
        ftr.setFilter(null);
        assert ftr.flatRows.size() == 3 : "setFilter(null) 清除——按既有展开态全量恢复";
        ftr.filter("");
        assert ftr.flatRows.size() == 3 : "filter(\"\") 同清除（空关键字）";
        ftr.filter("不存在xx");
        assert ftr.flatRows.isEmpty() : "无命中 → 零可见行";
        ftr.filter(null);
        assert ftr.flatRows.size() == 3 : "filter(null) 清除恢复";
        // 过滤激活期间既有展开态交互：展开/折叠照常写字段（命中路径恒以展开呈现）
        ftr.filter("管理员");
        ftr.collapseAll();
        assert !ftrUsers.isExpanded() : "collapseAll 已实际折叠用户管理（字段翻转）";
        assert ftr.flatRows.size() == 3 && ftr.flatRows.get(2).node == ftrAdmin
                : "过滤激活下 collapseAll：命中路径仍以展开呈现（呈现层展开）, got " + ftr.flatRows.size();
        ftr.filter(null);
        boolean fAdminVisible = false;
        for (FlatRow r0 : ftr.flatRows) if (r0.node == ftrAdmin) fAdminVisible = true;
        assert ftr.flatRows.size() == 3 && ftr.flatRows.get(0).node == ftrRoot
                && ftr.flatRows.get(1).node == ftrUsers
                && "角色管理".equals(ftr.flatRows.get(2).node.label)
                && !fAdminVisible
                : "清除后按既有展开态恢复（用户管理折叠行可见、其子管理员隐藏）, got "
                  + ftr.flatRows.size();

        System.out.println("AstTree self-check OK");
    }

    /** S-8 像素采样容差比较（通道差之和 ≤6，与既有离屏采样断言同口径）。 */
    private static boolean nearColor8(Color a, Color b) {
        return Math.abs(a.getRed() - b.getRed()) + Math.abs(a.getGreen() - b.getGreen())
                + Math.abs(a.getBlue() - b.getBlue()) <= 6;
    }

    /** 统计与目标色接近（通道容差内）且不透明像素数（自检辅助，同 AstTriStateCheckBox）。 */
    private static int countNear(java.awt.image.BufferedImage img, Color c, int tol) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - c.getRed()) <= tol && Math.abs(g - c.getGreen()) <= tol
                        && Math.abs(b - c.getBlue()) <= tol) n++;
            }
        return n;
    }

    /**
     * 自检入口：对单根样例树执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        TreeNode root = new TreeNode("root");
        new AstTree(root).selfCheck();
    }
}
