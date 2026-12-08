package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.HoverRelay;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 树形选择组件 — Element UI TreeSelect 的 Java Swing 实现。
 * <p>
 * 下拉弹层内嵌 {@link AstTree}，用于选择层级数据（部门树 / 分类树 / 区域树）：
 * 触发框显示选中路径（"根/父/子"，"/" 分隔）或占位文案；点击展开弹层，
 * 点选树节点后弹层自动收起；filterable 时弹层顶部搜索框实时过滤
 * （隐藏不匹配的节点，匹配节点的祖先保持可见）。
 * </p>
 *
 * <p>用法示例：</p>
 * <pre>{@code
 * // 构造区域树：华东区 > 上海(浦东, 徐汇) / 杭州市
 * AstTreeSelect.Node root = new AstTreeSelect.Node("华东区");
 * AstTreeSelect.Node sh = new AstTreeSelect.Node("上海");
 * sh.addChild(new AstTreeSelect.Node("浦东"));
 * sh.addChild(new AstTreeSelect.Node("徐汇"));
 * root.addChild(sh);
 * root.addChild(new AstTreeSelect.Node("杭州市"));
 *
 * AstTreeSelect ts = new AstTreeSelect(root);
 * ts.setFilterable(true);                     // 弹层顶部搜索框实时过滤
 * ts.setSelectedPath("华东区/上海/浦东");      // 按路径设置选中
 * String path = ts.getSelectedPath();         // "华东区/上海/浦东"
 * ts.clearSelection();                        // 清空回到占位「请选择」
 *
 * // 多选（W12-T4）：点击翻转选中、触发框渲染标签、回调带集合
 * AstTreeSelect.Node d = new AstTreeSelect.Node("不可选");
 * d.setDisabled(true);                        // 禁用节点不可选
 * ts.setMultiple(true);
 * ts.setSelectedNodes(java.util.Arrays.asList(pudong, xuhui));
 * ts.setNodeSelectable(n -> n.hasChildren() == false);  // 可选谓词（可选）
 * }</pre>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>继承 {@link AstInteractiveComponent}，实现 FormValueProvider/FormInvalidMarker 表单接口
 *       （getFormValue = getSelectedPath，setFormValue = setSelectedPath）</li>
 *   <li>触发框 AstSelect 同款输入框外观：fillBlank 底 + borderBase 圆角边框（展开时 1px 焦点
 *       描边）+ 右侧旋转 caret + 占位符 textPlaceholder 色；hover 且有选中时手绘 × 淡入，点击清空</li>
 *   <li>弹层 {@link AnimatedPopup}：与触发框同宽，高度按树 preferred 高（限高 10 行×档位行高 超出滚动）；
 *       选中节点 / Esc / 点击弹层外部自动关闭（Esc 与外部点击由 AnimatedPopup 全局通道处理；
 *       多选点击为翻转语义、弹层保持打开——W12-T4）</li>
 *   <li>多选（W12-T4）：选中存储 = 集合（单选为 size ≤ 1 收敛形态零破坏）；触发框 AstTag
 *       标签流（点 × 移除；放不下时尾部收成「+N」折叠标签，不越出边框/caret——完整名单见
 *       tooltip 与弹层树）；回调 = {@link #addNodesSelectionListener} 集合快照（仅多选触发），
 *       单选路径回调通道不变；Node.disabled / {@link #setNodeSelectable(Predicate)} 在选中
 *       写点单点收口拒绝（不入选、已选中不回退），且这类不可选节点在弹层树里静音渲染、
 *       不参与 hover 高亮、点击无动作（展开钮照常）</li>
 *   <li>Node → {@link AstTree.TreeNode} 转换：视图节点 userObject 回挂 Node 模型实例，
 *       选中路径按 label 从根逐级匹配（"/" 分隔）</li>
 *   <li>筛选：键入 → 深度优先剪枝（子树无匹配即剪）→ 匹配节点的祖先保留且全展开 →
 *       AstTree setRoot 重建；清空恢复全树（用户手动展开/折叠状态保留在主视图上不受影响）</li>
 *   <li>尺寸档位：SIZE_LARGE(40) / SIZE_DEFAULT(32) / SIZE_SMALL(28)，联动弹层内
 *       搜索框与树行高（AstTree 同档）</li>
 * </ul>
 *
 * @see AstTree
 * @see AstSelect
 * @see AstCascader
 */
public class AstTreeSelect extends AstInteractiveComponent implements FormValueProvider, FormInvalidMarker {

    // ==================== 数据模型 ====================

    /**
     * 树节点数据模型（与 {@link AstTree.TreeNode} 同一语义的轻量版）。
     * <p>label + children + 自由数据 data；children 可后续 {@link #addChild} 追加。</p>
     */
    public static class Node {
        /** 节点显示文本。 */
        public final String label;
        /** 子节点列表（构造拷贝入可变列表，addChild 可后续追加）。 */
        public final List<Node> children;
        /** 自由数据（业务载荷，组件不解释）。 */
        public Object data;
        /** 禁用标志（W12-T4，Cascader Option.setDisabled 就地置位先例）：禁用节点不可选
         *  （{@code AstTreeSelect} 选中写点单点收口拒绝）；既有选中不因禁用变更回退。 */
        private boolean disabled;
        /** 所属组件的弱引用（装载时回挂；禁用标志变更时刷新弹层树的静音渲染）。用弱引用：模型树
         *  可比组件长寿，强回挂会让一棵长期持有的节点树把最后一次装载它的组件连窗口一起钉住。 */
        java.lang.ref.WeakReference<AstTreeSelect> ownerView;

        /**
         * 置位/撤销禁用（W12-T4）：禁用节点在弹层与程序写入口均不可选中（不入选、已选中不回退）；
         * 弹层树里该行静音渲染、不参与 hover 高亮、点击无动作。运行时切换即时生效并刷新弹层
         * （须在 EDT 调用——刷新会重估弹层树的 hover 状态）。
         *
         * @param d true 禁用
         */
        public void setDisabled(boolean d) {
            if (this.disabled == d) return;
            this.disabled = d;
            AstTreeSelect owner = ownerView == null ? null : ownerView.get();
            if (owner != null) owner.repaintTreeView();
        }

        /**
         * @return 是否禁用（禁用节点不可选）
         */
        public boolean isDisabled() { return disabled; }

        /**
         * 创建叶子节点。
         *
         * @param label 显示文本，不能为 null
         * @throws IllegalArgumentException 如果 label 为 null
         */
        public Node(String label) { this(label, null); }

        /**
         * 创建带子节点的节点。
         *
         * @param label    显示文本，不能为 null
         * @param children 子节点列表（防御性拷贝；null / 含 null 项抛 IAE）
         * @throws IllegalArgumentException 如果 label 为 null 或 children 含 null 项
         */
        public Node(String label, List<Node> children) {
            if (label == null) throw new IllegalArgumentException("label must not be null");
            this.label = label;
            this.children = new ArrayList<Node>();
            if (children != null) {
                for (Node c : children) {
                    if (c == null) throw new IllegalArgumentException("child must not be null");
                    this.children.add(c);
                }
            }
        }

        /**
         * 追加子节点。
         *
         * @param c 子节点，不能为 null
         * @throws IllegalArgumentException 如果 c 为 null
         */
        public void addChild(Node c) {
            if (c == null) throw new IllegalArgumentException("child must not be null");
            children.add(c);
        }

        /**
         * @return 子节点列表（可变，直接暴露供调用方构建/遍历）
         */
        public List<Node> getChildren() { return children; }

        /**
         * @return 是否有子节点
         */
        public boolean hasChildren() { return !children.isEmpty(); }
    }

    // ==================== 字段 ====================

    /** 用户模型根（null = 空树）。 */
    private Node modelRoot;
    /** 主视图根（Node 模型转换出的 AstTree.TreeNode，无筛选时显示；用户的展开/折叠状态记在其上）。 */
    private AstTree.TreeNode masterRoot;
    /** Node → 主视图节点（选中态同步用；Node 未覆写 equals，IdentityHashMap 显式按实例）。 */
    private final Map<Node, AstTree.TreeNode> masterByNode = new IdentityHashMap<Node, AstTree.TreeNode>();
    /** 当前显示根（master 或筛选副本；null = 空树）。 */
    private AstTree.TreeNode viewRoot;
    /**
     * 选中集合（W12-T4 选中存储单点→多点泛化的单一来源）：单选 = 集合 size ≤ 1 的收敛形态
     * （{@link #getSelected()}/{@link #getSelectedPath()} 语义零变化），多选 = 按选中序累积。
     */
    private final List<Node> selectedNodes = new ArrayList<Node>();
    /** 多选开关（W12-T4；默认 false 单选零破坏）。 */
    private boolean multiple = false;
    /** 可选谓词（W12-T4；null = 全部可选）。拒≠的节点在任何写入口被单点收口拒绝。 */
    private java.util.function.Predicate<Node> nodeSelectable;
    /** 当前筛选文本（trim 后；空 = 未筛选）。 */
    private String filterText = "";

    private boolean filterable = false;
    /** 占位符（i18n：未另造键，复用 cascader.placeholder「请选择」——AstSelect 同口径）。 */
    private String placeholder = AstMessages.get("cascader.placeholder");
    /** 选择变化监听器（路径口径，与 AstCascader.setSelectionListener 同形；仅单选模式触发——多选载荷歧义，改走 nodesSelectionListeners）。 */
    private Consumer<String> selectionListener;
    /** A5：选择变化多播监听（强引用，开发规范 §8.1；仅单选模式触发）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<String>> selectionListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<String>>();
    /** W12-T4：多选变化多播监听（强引用，开发规范 §8.1；仅多选模式触发，载荷 = 当前选中集合快照，选中序）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<List<Node>>> nodesSelectionListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<List<Node>>>();

    // --- 多选触发器标签区（W12-T4；仅 multiple 时挂载为唯一子组件） ---
    /** 多选标签容器（FlowLayout 单行 + 垂直居中；AstSelect tagsPanel 兄弟形态）。 */
    private final JPanel tagsPanel = new JPanel();
    /** 标签间距（AstSelect TAG_GAP 同值）。 */
    private static final int TAG_GAP = 4;
    /** 多选标签档位（AstSelect TIER_TAG 同表：默认档用 DEFAULT 标签，小档用 SMALL）。 */
    private static final int[] TIER_TAG = {AstTag.SIZE_DEFAULT, AstTag.SIZE_SMALL, AstTag.SIZE_SMALL};
    private static final AstTag.Type TAG_TYPE = AstTag.Type.INFO;
    private static final AstTag.Effect TAG_EFFECT = AstTag.Effect.LIGHT;
    /** 「+N」折叠标签（2026-11-27）：标签放不下时收在尾部的汇总标签，恒为标签容器末位子件；
     *  显隐/文案/位置由标签布局按可用宽决定；不计入 {@link #tags()}（业务与自检取到的仍是已选标签）。 */
    private final AstTag moreTag = createMoreTag();

    private boolean popupShown;
    private boolean invalid;
    private boolean hovering;

    /** 弹层（Esc / 外部点击关闭由 AnimatedPopup 全局通道 + dismissListener 收口）。 */
    private final AnimatedPopup popup = new AnimatedPopup();
    /** 弹层内树（setTree 首次落地时创建，之后换根复用）。 */
    private AstTree tree;
    /** 树滚动面板（限高 10 行 × 档位行高，超出滚动；步幅 = 行高）。 */
    private final JScrollPane treeScroll = new JScrollPane();
    /** 筛选搜索框（setFilterable(true) 时创建，弹层顶部）。 */
    private AstInput searchField;
    /** 搜索框内层文本组件（document 监听挂接点，AstAutoComplete.findEditor 同法）。 */
    private JTextComponent searchEditor;
    /** 弹层内容区当前的 CENTER 组件（树滚动面板 / 空态标签）：重建时只替换它，NORTH 的搜索框不动。 */
    private Component popupCenter;
    /** 弹层内树的宿主配置是否已做（首选行数上限 / visibleRows 监听 / 滚动步幅，见 configPopupTree）。 */
    private boolean popupTreeConfigured;

    // --- 尺寸档位（对齐 Element UI，与 AstSelect/AstInput/AstCascader 一致）---
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    private int tier = SIZE_DEFAULT;
    /** 三档触发框高度唯一来源 = theme().getControlHeight(SizeTier.of(t))（布局 T11 口径）。 */
    private int tierHeight(int t) {
        return theme().getControlHeight(SizeTier.of(t));
    }
    private Font tierFont(int t) {
        return t == SIZE_LARGE ? theme().getFontBase() : theme().getFontSmall();
    }

    /** 默认宽度（与 AstSelect 同款 248）。 */
    private static final int DEFAULT_W = 248;
    /** 弹层内树的最大高度（超出滚动；spec：限高 10 行×档位行高）。 */
    /** 弹层内树的最大高度——按可见行数×档位行高推导（与 AstSelect MAX_VISIBLE_ROWS 口径对齐）。 */
    private static final int MAX_VISIBLE_TREE_ROWS = 10;
    /** 触发框文字右侧预留（caret / 清空 × 绘制区）。 */
    private static final int ICON_RESERVE = 28;

    // ==================== 构造与初始化 ====================

    /**
     * 初始化组件：仅注册动画通道（基类构造期调用，实例字段尚未初始化——
     * 界面/监听装配在 {@link #setupUI()}，由本类构造器在字段就绪后调用）。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("arrow", theme().getAnimBase(), Easing::easeInOut);
        anim.register("clear", theme().getAnimFast(), Easing::easeInOut);
    }

    /**
     * 装配界面与监听（构造器调用；基类构造期 initComponent 时实例字段尚未初始化）：
     * hover 清空 ×、统一按下处理、焦点收起、弹层与滚动面板配置、AccessibleName。
     */
    private void setupUI() {
        // hover 清空 ×（AstSelect 同款：hover 且有选中淡入 ×，点击清空）
        addMouseListener(new MouseAdapter() {
            /**
             * hover 进入：置 hovering 并刷新清空 × 显隐。
             *
             * @param e 鼠标事件（未使用）
             */
            public void mouseEntered(MouseEvent e) {
                setHovering(true);
            }
            /**
             * hover 退出：撤 hovering 并刷新清空 × 显隐。
             *
             * @param e 鼠标事件（未使用）
             */
            public void mouseExited(MouseEvent e) {
                setHovering(false);
            }
        });
        // 叶子悬停接力（HoverRelay）：JDK 只把 enter/exit 发给光标下最深的叶子、不发给祖先——
        // 多选模式下标签面板铺满触发框，叶子永远是它或标签 ×，本组件收不到 ENTERED，hovering 恒 false，
        // 清空 × 从不淡入（2026-11-28 排查发现）。接力把任意子孙叶子的悬停进出交回本组件。
        HoverRelay.track(this, new HoverRelay.Host() {
            @Override public void descendantEntered() { setHovering(true); }
            @Override public void descendantExited()  { setHovering(false); }
        });
        // 统一按下处理：命中 × 清空，否则展开/收起弹层（AstSelect handlePress 同款）。
        // 同一处理器共享给多选标签容器（W12-T4：tagsPanel 铺满触发框，标签区空白处的按下
        // 目标是 tagsPanel——不转发则多选态触发框永不展开弹层）
        java.awt.event.MouseListener pressHandler = new MouseAdapter() {
            /**
             * 按下处理：命中清空 × → 清空选中；否则切换弹层。
             *
             * @param e 鼠标事件
             */
            public void mousePressed(MouseEvent e) {
                if (!isEnabled()) return;
                if (isClearHit(e.getX(), e.getY())) clearOnClick();
                else togglePopup();
            }
        };
        addMouseListener(pressHandler);
        tagsPanel.setOpaque(false);
        tagsPanel.setLayout(new java.awt.LayoutManager() {
            /** 空实现（无形参约束）。 */
            public void addLayoutComponent(String name, Component comp) { }
            /** 空实现（无形参约束）。 */
            public void removeLayoutComponent(Component comp) { }
            /** 首选尺寸 = 标签流宽 + 内边距（高度取最高标签 + 内边距）；「+N」折叠标签不计入
             *  （仅在放不下时出现，不应撑大首选宽）。 */
            public Dimension preferredLayoutSize(Container parent) {
                Insets in = parent.getInsets();
                int w = in.left + in.right, h = in.top + in.bottom;
                for (int i = 0; i < parent.getComponentCount(); i++) {
                    Component c = parent.getComponent(i);
                    if (c == moreTag) continue;
                    Dimension d = c.getPreferredSize();
                    w += d.width + (i > 0 ? TAG_GAP : 0);
                    h = Math.max(h, d.height + in.top + in.bottom);
                }
                return new Dimension(w, h);
            }
            /** 最小尺寸 = 内边距（宽度可压缩）。 */
            public Dimension minimumLayoutSize(Container parent) {
                Insets in = parent.getInsets();
                return new Dimension(in.left + in.right, in.top + in.bottom);
            }
            /**
             * 单行从左排布、整体垂直居中（档位高度恒定，不换行）。
             * <p>溢出收成「+N」（2026-11-27 用户实测缺陷修复）：修复前完全不看可用宽，放不下的标签一直
             * 铺到组件最外缘、画在右边框线上（最右标签突破输入框右侧）。现按内容区可用宽
             * （组件宽 − 左右内边距，已让开边框与右侧 caret）整标签排布——首个放不下的标签起全部
             * 隐藏，尾部放「+N」汇总（N = 隐藏数）；「+N」也放不下时逐个让出末位已放标签；
             * 全部放得下时「+N」隐藏。</p>
             */
            public void layoutContainer(Container parent) {
                Insets in = parent.getInsets();
                int avail = Math.max(0, parent.getWidth() - in.left - in.right);   // 内容区可用宽
                int left = in.left, right = in.left + avail;
                Component[] cs = parent.getComponents();
                // 已选标签数：末位的 moreTag 不计入
                int n = cs.length - (cs.length > 0 && cs[cs.length - 1] == moreTag ? 1 : 0);
                int x = left, i = 0;
                for (; i < n; i++) {                       // 已选标签：整标签放得下才放
                    Component c = cs[i];
                    Dimension d = c.getPreferredSize();
                    if (x + d.width > right) break;
                    c.setVisible(true);
                    c.setBounds(x, rowTop(parent, in, d.height), d.width, d.height);
                    x += d.width + TAG_GAP;
                }
                int hidden = n - i;
                for (int j = i; j < n; j++) cs[j].setVisible(false);   // 放不下：自此全部收起
                if (hidden == 0) {
                    moreTag.setVisible(false);
                    return;
                }
                // 「+N」：先排到末位已放标签之后；放不下则逐个让出已放标签（隐藏数随之增加）
                moreTag.setText(AstMessages.getFmt("select.moreTags", Integer.valueOf(hidden)));
                int mx = i == 0 ? left : cs[i - 1].getX() + cs[i - 1].getWidth() + TAG_GAP;
                while (i > 0 && mx + moreTag.getPreferredSize().width > right) {
                    i--;
                    cs[i].setVisible(false);
                    hidden++;
                    mx = cs[i].getX();
                    moreTag.setText(AstMessages.getFmt("select.moreTags", Integer.valueOf(hidden)));
                }
                Dimension md = moreTag.getPreferredSize();
                if (mx + md.width > right) {               // 一个标签都不留仍放不下（触发框极窄）：整体不显示
                    moreTag.setVisible(false);
                    return;
                }
                moreTag.setVisible(true);
                moreTag.setBounds(mx, rowTop(parent, in, md.height), md.width, md.height);
            }

            /** 标签在容器内的 y：于上下内边距之间垂直居中。 */
            private int rowTop(Container parent, Insets in, int tagH) {
                return in.top + Math.max(0, (parent.getHeight() - in.top - in.bottom - tagH) / 2);
            }
        });
        tagsPanel.setBorder(new EmptyBorder(2, theme().getSpaceMd(), 2, ICON_RESERVE));
        tagsPanel.addMouseListener(pressHandler);
        installFocusDismiss();

        // 弹层关闭收口（Esc / 点击外部由 AnimatedPopup 全局通道触发 dismissListener）
        popup.setDismissListener(new Runnable() {
            public void run() { onPopupDismissed(); }
        });
        AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);

        treeScroll.setBorder(null);
        treeScroll.setOpaque(false);
        treeScroll.getViewport().setOpaque(false);
        treeScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        treeScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);

        // M3-14 无障碍基础：构造期即确立触发框 AccessibleName（空选择 → 占位「请选择」）
        updateAccessibleName();
    }

    /**
     * 创建空树选择组件（可后续 {@link #setTree} 装载树数据；空树弹层显示「暂无数据」）。
     */
    public AstTreeSelect() {
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(DEFAULT_W, tierHeight(tier)));
        setupUI();
    }

    /**
     * 创建树形选择组件并装载根节点。
     *
     * @param root 树根节点，不能为 null（空树请用无参构造 + setTree）
     * @throws IllegalArgumentException 如果 root 为 null
     */
    public AstTreeSelect(Node root) {
        this();
        try {
            setTree(root);   // 校验在 setTree 里：构造期抛出要先摘监听
        } catch (RuntimeException e) {
            throw failConstruction(e);
        }
    }

    // ==================== 数据 API ====================

    /**
     * 装载/替换树数据（重建视图；选中节点若仍在新树中按实例保留，否则清空）。
     *
     * @param root 新树根节点，不能为 null
     * @throws IllegalArgumentException 如果 root 为 null
     */
    public void setTree(Node root) {
        if (root == null) throw new IllegalArgumentException("root must not be null");
        modelRoot = root;
        masterByNode.clear();
        masterRoot = convert(root, masterByNode, new java.lang.ref.WeakReference<AstTreeSelect>(this));
        // 选中闭环：实例仍在树中则保留（并同步视图选中标记），否则清空（多选按实例逐个保留）
        selectedNodes.retainAll(masterByNode.keySet());
        filterText = "";
        if (searchEditor != null) setSearchTextProgrammatic("");
        if (tree == null) {
            refreshView();
            tree = new AstTree(viewRoot != null ? viewRoot : masterRoot);
            tree.setCheckable(false);   // 单选模式（spec：节点选中→关闭弹层；多选为翻转语义不关）
            tree.setSize(tier);
            // 行级禁用（2026-11-27 用户实测缺陷修复）：不可选节点（disabled / 可选谓词拒）在弹层里
            // 静音渲染、不参与 hover 高亮、点击标签区无动作（展开钮照常可点）——此前模型→视图转换
            // 不传禁用态，禁用行与普通行无异，用户看不出哪项不可选。谓词按 userObject 动态求值：
            // setNodeSelectable / Node.setDisabled 的运行时变更即时生效（筛选副本同样回挂 userObject）。
            tree.setRowDisabledPredicate(new java.util.function.Predicate<AstTree.TreeNode>() {
                public boolean test(AstTree.TreeNode tn) {
                    return tn.userObject instanceof Node && !isNodeSelectable((Node) tn.userObject);
                }
            });
            tree.setNodeClickListener(new java.util.function.Consumer<AstTree.TreeNode>() {
                @Override public void accept(AstTree.TreeNode tn) { activateTreeNode(tn); }
            });
        } else {
            refreshView();   // 内部 tree.setRoot（master 或筛选副本）
        }
        configPopupTree();
        syncMasterSelection();
        updateDisplay();
        if (popupShown) {
            rebuildPopupLayout();
            popup.relayout();
        }
    }

    /**
     * 弹层内树节点的激活语义（鼠标点击行 / 筛选框 Enter 共用）：多选 = 翻转勾选、弹层保持
     * （Element tree-select 同款）；单选 = 落值并收起，筛选词不残留到下次打开；
     * 不可选节点 = 无动作（弹层保持打开）。
     *
     * @param tn 弹层树节点（userObject 为模型 Node）
     */
    private void activateTreeNode(AstTree.TreeNode tn) {
        Node n = (tn.userObject instanceof Node) ? (Node) tn.userObject : null;
        if (n == null) return;
        if (multiple) {
            toggleNodeSelection(n);   // W12-T4 多选：翻转 + 弹层保持
            return;
        }
        if (!isNodeSelectable(n)) {
            // 修复轮 1：单选拒绝路径同步清除 AstTree 点击的瞬时选中标记（对齐多选
            // toggleNodeSelection 拒绝行为——否则禁用/被拒行高亮跨弹层会话残留）；
            // 弹层保持打开（禁用点击 = 无动作语义，与多选一致）
            syncMasterSelection();
            return;
        }
        applySelection(n);
        resetFilter();
        hidePopup();
    }

    /**
     * 弹层内树的宿主配置（setTree 后调用，幂等）：① 首选高度不封顶——AstTree 默认封顶 12 行，
     * 放进滚动面板后视口只拿到 12 行高，第 13 行起永远滚不到（2026-11-28 用户实测缺陷修复）；
     * ② 监听可见行数变化，展开 / 折叠后同步弹层高度（此前高度只在打开时算一次，原地展开后弹层
     * 不长高、出现滚动条且步幅只有 1px，与重新打开后的全高展示不一致）；③ 滚动步幅 = 档位行高；
     * ④ 可筛选时点击树不抢焦点（焦点留在筛选框）。
     */
    private void configPopupTree() {
        applyScrollUnit();
        if (popupTreeConfigured) return;
        popupTreeConfigured = true;
        tree.setPreferredRowCap(Integer.MAX_VALUE);
        tree.addPropertyChangeListener("visibleRows", new java.beans.PropertyChangeListener() {
            @Override public void propertyChange(java.beans.PropertyChangeEvent e) { syncPopupHeight(); }
        });
        if (filterable) tree.setFocusOnPress(false);
    }

    /** 滚动步幅 = 树行高：JScrollPane 对非 Scrollable 视图取 JScrollBar 默认 1px，滚轮一格只走 3px。 */
    private void applyScrollUnit() {
        if (tree != null) treeScroll.getVerticalScrollBar().setUnitIncrement(tree.getRowHeight());
    }

    /** 可见行数变化后同步弹层高度：限高重算 + 按原锚点重排（不重播入场动画）；弹层未开时无操作。 */
    private void syncPopupHeight() {
        if (!popupShown || tree == null || popupCenter != treeScroll) return;
        sizeTreeScroll(Math.max(180, getWidth()));
        popup.relayout();
        popup.revalidate();
        popup.repaint();
    }

    /**
     * @return 选中节点（用户模型 Node 实例）；未选时为 null。
     * 多选模式（{@link #setMultiple(boolean)}）下返回<b>首个</b>选中（选中序）或 null。
     */
    public Node getSelected() { return selectedNodes.isEmpty() ? null : selectedNodes.get(0); }

    /**
     * @return 选中路径（"根/父/子" 格式，"/" 分隔，含根节点）；未选时为 ""。
     * 多选模式下为全部选中路径按 "," 连接（与 {@link #getFormValue()} 同源）。
     */
    public String getSelectedPath() {
        if (selectedNodes.isEmpty()) return "";
        if (!multiple) return pathOf(selectedNodes.get(0));
        StringBuilder sb = new StringBuilder();
        for (Node n : selectedNodes) {
            if (sb.length() > 0) sb.append(',');
            sb.append(pathOf(n));
        }
        return sb.toString();
    }

    /**
     * 按路径设置选中（"/" 分隔，自根逐级按 label 匹配，如 "华东区/上海/浦东"）。
     * <p>路径为空串 → 清空；任一段不匹配 → 清空（不做部分选中）。
     * 多选模式下为<b>并入</b>语义（不移除既有选中）；目标节点不可选
     * （disabled / {@link #setNodeSelectable(Predicate)} 拒≠）时静默 no-op。</p>
     *
     * @param path 选中路径，不能为 null（null 抛 IAE；表单回填空值请传 ""）
     * @throws IllegalArgumentException 如果 path 为 null
     */
    public void setSelectedPath(String path) {
        if (path == null) throw new IllegalArgumentException("path must not be null");
        String trimmed = path.trim();
        applySelection(trimmed.isEmpty() ? null : findByPath(trimmed));
    }

    /**
     * 按节点实例设置选中（身份写入口——不依赖 label 路径，label 含 "/" 时安全）。null 清空。
     * <p>多选模式下为<b>并入</b>语义（重复并入幂等）；目标不可选时静默 no-op。</p>
     *
     * @param node 目标节点（null 清空）
     */
    public void setSelected(Node node) {
        if (node == null) { clearSelection(); return; }
        applySelection(node);
    }

    /**
     * 清空选中（双模式：单选清单值、多选清集合；触发框回到占位文案；表单值回到 ""）。
     */
    public void clearSelection() {
        applySelection(null);
    }

    // ==================== W12-T4 多选 API ====================

    /**
     * 开启/关闭多选（W12-T4）：多选下弹层树点击为<b>翻转</b>语义（选中⇄取消，弹层保持打开），
     * 触发框渲染已选标签（AstTag 可关闭，点 × 移除该选中）；单选行为零变化。
     * <p>模式切换最小破坏：单→多保留当前选中为集合唯一元素；多→单保留首个选中、其余丢弃；
     * 切换本身不触发任何回调。</p>
     *
     * @param m true 多选
     */
    public void setMultiple(boolean m) {
        if (this.multiple == m) return;
        this.multiple = m;
        if (!m && selectedNodes.size() > 1) selectedNodes.subList(1, selectedNodes.size()).clear();
        updateTagsVisibility();
        syncMasterSelection();
        updateDisplay();
    }

    /**
     * @return 是否多选模式（默认 false）
     */
    public boolean isMultiple() { return multiple; }

    /**
     * 按节点实例集合设置选中（W12-T4 替换语义——以给定集合为准重建选中集）。
     * <p>null / 空集合 → 清空；不可选节点（disabled / 谓词拒≠）被剔除；
     * 单选模式下至多保留首个（集合收敛为 size ≤ 1，仅首个元素生效——等价单值
     * {@link #setSelected(Node)} 语义）；重复项按实例去重（Node 未覆写 equals，同实例去重）。
     * 集合实际变化时触发回调：多选走 {@link #addNodesSelectionListener}（集合快照）；
     * 单选走既有路径回调且按路径串判等同值守卫（重名兄弟切换路径串相等不触发）。</p>
     *
     * @param nodes 选中节点集合（null 视为清空；null 元素按不可选剔除）
     */
    public void setSelectedNodes(java.util.Collection<Node> nodes) {
        replaceSelection(nodes == null ? new ArrayList<Node>() : new ArrayList<Node>(nodes));
    }

    /**
     * @return 当前选中集合快照（选中序拷贝；未选为空集合。单选模式下 0 或 1 个元素）
     */
    public List<Node> getSelectedNodes() { return new ArrayList<Node>(selectedNodes); }

    /**
     * 设置可选谓词（W12-T4）：{@code test} 返回 false 的节点不可选——弹层点击、
     * 程序写入口（{@link #setSelected(Node)}/{@link #setSelectedPath(String)}/
     * {@link #setSelectedNodes(java.util.Collection)}/{@link #setFormValue(String)}）
     * 均在选中写点单点收口拒绝。与 {@link Node#setDisabled(boolean)} 叠加判定
     * （任一拒绝即不可选）。传 null 清除（恢复全可选）。
     * <p>谓词/禁用变更<b>不回退</b>既有选中（DatePicker A2「已设禁用值不回退」同口径），
     * 仅新写入口被拒。</p>
     *
     * @param p 可选谓词（null = 全部可选）
     */
    public void setNodeSelectable(java.util.function.Predicate<Node> p) {
        this.nodeSelectable = p;
        repaintTreeView();   // 弹层树的行级禁用标记按谓词动态求值——变更后静音渲染即时跟进
    }

    /** 刷新弹层树（可选谓词 / 节点禁用标志运行时变更后：静音渲染即时跟进，正被 hover 的行若已不可选则收回高亮；树未创建时无操作）。 */
    private void repaintTreeView() {
        if (tree != null) tree.refreshRowDisabled();
    }

    /**
     * @return 当前可选谓词（未设置为 null）
     */
    public java.util.function.Predicate<Node> getNodeSelectable() { return nodeSelectable; }

    /**
     * 节点当前是否可选（包内可见：自检与写点守卫共用同一判定，避免两套口径漂移）：
     * 非 null 且未禁用且通过可选谓词（未设谓词 = 通过）。
     *
     * @param n 目标节点
     * @return true 可选
     */
    boolean isNodeSelectable(Node n) {
        return n != null && !n.isDisabled() && (nodeSelectable == null || nodeSelectable.test(n));
    }

    /**
     * W12-T4：注册多选变化监听（多播，注册序触发；<b>仅多选模式</b>触发——载荷为当前选中
     * 集合快照（选中序拷贝），集合实际变化才回调（同集合重设/幂等并入不触发）。
     * 单选模式回调通道不变（路径口径 {@link #addSelectionListener(Consumer)}），多选模式下
     * 路径回调静默（单路径载荷语义歧义——javadoc 写死）。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addNodesSelectionListener(java.util.function.Consumer<List<Node>> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        nodesSelectionListeners.add(l);
    }

    /** W12-T4：注销多选变化监听。null/未注册无操作。 */
    public void removeNodesSelectionListener(java.util.function.Consumer<List<Node>> l) { nodesSelectionListeners.remove(l); }

    /**
     * 开启/关闭筛选。开启后弹层顶部显示搜索框，键入实时过滤树节点
     * （隐藏不匹配的节点，匹配节点的祖先保持可见且展开）；关闭时清空筛选恢复全树。
     *
     * @param filterable true 开启筛选
     */
    public void setFilterable(boolean filterable) {
        if (this.filterable == filterable) return;
        this.filterable = filterable;
        if (!filterable) resetFilter();
        // 可筛选时点击弹层里的树不抢焦点（焦点留在筛选框）
        if (tree != null) tree.setFocusOnPress(!filterable);
        if (popupShown) {
            rebuildPopupLayout();
            popup.relayout();
        }
    }

    /**
     * @return 是否开启筛选
     */
    public boolean isFilterable() { return filterable; }

    /**
     * 设置占位符文本（未选中时触发框显示）。
     *
     * @param s 占位符文本，不能为 null
     * @throws IllegalArgumentException 如果 s 为 null
     */
    public void setPlaceholder(String s) {
        if (s == null) throw new IllegalArgumentException("placeholder must not be null");
        this.placeholder = s;
        updateDisplay();
    }

    /**
     * @return 占位符文本
     */
    public String getPlaceholder() { return placeholder; }

    /**
     * 设置选择变化监听器：选中路径<b>实际变化</b>时回调完整路径
     * （"/" 连接；清空类路径回调 ""），同值重设不触发。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addSelectionListener} /
     *     {@link #removeSelectionListener}。
     */
    @Deprecated
    public void setSelectionListener(Consumer<String> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.selectionListener = l;
    }

    /** A5：注册选择变化监听（多播，注册序触发；路径实际变化才回调，同值守卫同旧口径）。null 抛 IAE。 */
    public void addSelectionListener(java.util.function.Consumer<String> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        selectionListeners.add(l);
    }

    /** A5：注销选择变化监听。null/未注册无操作。 */
    public void removeSelectionListener(java.util.function.Consumer<String> l) { selectionListeners.remove(l); }

    // ==================== 表单接口 ====================

    /**
     * @return 表单值 = {@link #getSelectedPath()}（未选为 ""；多选模式为全部选中路径
     * 按 "," 连接——AstSelect 多选表单值逗号连接同口径）
     */
    @Override public String getFormValue() { return getSelectedPath(); }

    /**
     * 表单回填；null 视为清空（AstSelect 同口径）。多选模式下按 "," 分段解析
     * （每段一条完整路径），<b>替换语义</b>——以可解析段为准重建选中集（不可选段剔除、
     * 既有选中一并替换），<b>全段不匹配 → 清空</b>；并入选中（不移除既有选中）请用
     * {@link #setSelectedPath(String)}（多选下为并入）、整体替换用
     * {@link #setSelectedNodes(java.util.Collection)}；单选模式转发
     * {@link #setSelectedPath(String)}。
     *
     * @param v 表单值
     */
    @Override public void setFormValue(String v) {
        if (v == null || v.trim().isEmpty()) { clearSelection(); return; }
        if (!multiple) { setSelectedPath(v); return; }
        List<Node> acc = new ArrayList<Node>();
        for (String seg : v.split(",")) {
            Node n = findByPath(seg.trim());
            if (n != null) acc.add(n);
        }
        replaceSelection(acc);
    }

    /**
     * 设置校验失败态（触发框红描边）。
     *
     * @param inv true 显示错误态
     */
    @Override public void setInvalid(boolean inv) {
        this.invalid = inv;
        repaint();
    }

    // ==================== 尺寸档位 ====================

    /**
     * 设置尺寸档位：触发框高 40/32/28，联动弹层内搜索框与树行高。
     *
     * @param t 尺寸档位（SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL）
     * @throws IllegalArgumentException 如果档位越界
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        this.tier = t;
        if (tree != null) {
            tree.setSize(t);
            applyScrollUnit();   // 行高随档位变化（34/26/22），滚动步幅同步
        }
        if (searchField != null) searchField.setSize(t);
        rebuildTags();   // W12-T4：标签随档位重建（TIER_TAG 档位联动，AstSelect :476 同口径）
        revalidate();
        if (popupShown) syncPopupHeight();   // 限高 = 10 行 × 行高，随档位重算
        repaint();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，序数与 int 档位一致）。
     *
     * @param tier 尺寸档位，不能为 null
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /**
     * 首选尺寸：宽 248（AstSelect 同款），高 = 档位高度。
     *
     * @return 首选尺寸
     */
    @Override public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        d.height = tierHeight(tier);
        return d;
    }

    /**
     * 最小尺寸：宽度可压缩，高度不低于档位高度（不压缩）。
     *
     * @return 最小尺寸
     */
    @Override public Dimension getMinimumSize() {
        return new Dimension(super.getMinimumSize().width, getPreferredSize().height);
    }

    /**
     * 禁用联动（Swing setEnabled 不传染子组件，AstDropdown F13 同款）：
     * 弹层内树与搜索框同步禁用；禁用态不可展开弹层。
     *
     * @param enabled true 启用，false 禁用
     */
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (tree != null) tree.setEnabled(enabled);
        if (searchField != null) searchField.setEnabled(enabled);
        for (AstTag t : tags()) t.setEnabled(enabled);   // W12-T4：多选标签灰化联动（AstSelect :486 同口径）
        moreTag.setEnabled(enabled);
        updateClear();
    }

    // ==================== 选中同步 ====================

    /**
     * 统一单值选中写点（W12-T4 双模式单点收口）：null = 清空；目标不可选
     * （{@link #isNodeSelectable} 拒绝）时静默 no-op；单选 = 替换（原语义零变化），
     * 多选 = 并入（幂等）。
     *
     * @param n 目标节点（null = 清空）
     */
    private void applySelection(Node n) {
        if (n == null) { replaceSelection(new ArrayList<Node>()); return; }
        if (!isNodeSelectable(n)) return;   // 单点收口：disabled / 谓词拒≠ → 任何写入口静默拒绝
        if (multiple) {
            if (selectedNodes.contains(n)) return;   // 幂等
            List<Node> next = new ArrayList<Node>(selectedNodes);
            next.add(n);
            replaceSelection(next);
        } else {
            replaceSelection(java.util.Collections.singletonList(n));
        }
    }

    /**
     * 多选弹层树点击翻转（W12-T4，仅 multiple 调用）：可选节点在选中⇄取消间翻转，
     * 弹层保持打开；不可选节点拒绝并清除 AstTree 点击路径的瞬时选中标记
     * （AstTree.mousePressed 先 selectNode 再通知监听器——拒绝路径必须回同步）。
     *
     * @param n 被点击节点
     */
    private void toggleNodeSelection(Node n) {
        if (!isNodeSelectable(n)) { syncMasterSelection(); return; }
        List<Node> next = new ArrayList<Node>(selectedNodes);
        if (!next.remove(n)) next.add(n);
        replaceSelection(next);
    }

    /**
     * 替换写口（清空 / 回显 / 并入 / 翻转的统一落点）：剔除不可选与重复节点
     * （单选截断到首个）、同步视图标记与触发框、集合实际变化时按模式通知
     * （单选 = 既有路径回调零变化；多选 = nodesSelectionListeners 集合快照）。
     *
     * @param target 目标集合（元素非 null）
     */
    private void replaceSelection(List<Node> target) {
        List<Node> next = new ArrayList<Node>();
        for (Node n : target) {
            if (!isNodeSelectable(n)) continue;   // 替换语义：不可选项剔除
            if (!next.contains(n)) next.add(n);
        }
        if (!multiple && next.size() > 1) next.subList(1, next.size()).clear();   // 单选收敛
        List<Node> before = new ArrayList<Node>(selectedNodes);
        String oldPath = getSelectedPath();
        selectedNodes.clear();
        selectedNodes.addAll(next);
        syncMasterSelection();
        updateDisplay();
        if (sameNodeSet(before, next)) return;   // 同值守卫：集合未实际变化不触发（双模式）
        if (!multiple) {
            String newPath = getSelectedPath();
            if (oldPath.equals(newPath)) return;   // 修复轮 1：单选守卫回退原体「路径串判等」口径
            if (selectionListener != null) selectionListener.accept(newPath);                                      // legacy 槽先（原体）
            for (java.util.function.Consumer<String> l : selectionListeners.snapshot()) l.accept(newPath);   // A5 多播
        } else {
            List<Node> snapshot = new ArrayList<Node>(selectedNodes);
            for (java.util.function.Consumer<List<Node>> l : nodesSelectionListeners.snapshot()) l.accept(snapshot);
        }
    }

    /** 选中集合等值（Node 未覆写 equals——同实例即同节点，身份判定）。 */
    private static boolean sameNodeSet(List<Node> a, List<Node> b) {
        if (a.size() != b.size()) return false;
        for (Node n : a) if (!b.contains(n)) return false;
        return true;
    }

    /** 主视图选中标记同步：全清后置当前集合（视图标记只落在 master 节点上，筛选副本重建时另行标记）。 */
    private void syncMasterSelection() {
        if (masterRoot == null) return;
        clearSelectedRecursive(masterRoot);
        for (Node n : selectedNodes) {
            AstTree.TreeNode m = masterByNode.get(n);
            if (m != null) m.setSelected(true);
        }
        if (tree != null) tree.repaint();
    }

    /** 递归清除节点及后代的选中标记。 */
    private static void clearSelectedRecursive(AstTree.TreeNode n) {
        n.setSelected(false);
        for (AstTree.TreeNode c : n.getChildren()) clearSelectedRecursive(c);
    }

    /**
     * Node → TreeNode 转换（视图节点 userObject 回挂 Node 实例，选中/点击回溯用）。
     *
     * @param n        模型节点
     * @param registry Node → 视图节点登记表
     * @param owner    本次装载的组件弱引用（整棵树共用一个——禁用标志运行时变更时据此刷新弹层树）
     * @return 视图节点
     */
    private AstTree.TreeNode convert(Node n, Map<Node, AstTree.TreeNode> registry,
                                     java.lang.ref.WeakReference<AstTreeSelect> owner) {
        AstTree.TreeNode tn = new AstTree.TreeNode(n.label);
        tn.userObject = n;
        n.ownerView = owner;
        registry.put(n, tn);
        for (Node c : n.children) tn.addChild(convert(c, registry, owner));
        return tn;
    }

    /** 选中路径（"/" 连接，含根）。目标不在树中返回 ""（防御）。 */
    private String pathOf(Node target) {
        StringBuilder sb = new StringBuilder();
        if (buildPath(modelRoot, target, sb)) return sb.toString();
        return "";
    }

    /** DFS 构造路径（回溯删除未命中分支的贡献）。 */
    private boolean buildPath(Node n, Node target, StringBuilder sb) {
        int mark = sb.length();
        if (sb.length() > 0) sb.append('/');
        sb.append(n.label);
        if (n == target) return true;
        for (Node c : n.children) if (buildPath(c, target, sb)) return true;
        sb.setLength(mark);
        return false;
    }

    /** 按路径查找节点："/" 分隔，自根逐级按 label 匹配；任一段不匹配返回 null。 */
    private Node findByPath(String path) {
        if (modelRoot == null) return null;
        String[] segs = path.split("/");
        if (segs.length == 0 || !modelRoot.label.equals(segs[0])) return null;
        Node cur = modelRoot;
        for (int i = 1; i < segs.length; i++) {
            Node next = null;
            for (Node c : cur.children) {
                if (c.label.equals(segs[i])) { next = c; break; }
            }
            if (next == null) return null;
            cur = next;
        }
        return cur;
    }

    // ==================== 筛选 ====================

    /** 子树是否含匹配节点（自身 label 或任一后代匹配，忽略大小写）。 */
    private boolean subtreeMatches(Node n, String f) {
        if (AstSelect.matches(n.label, f)) return true;
        for (Node c : n.children) if (subtreeMatches(c, f)) return true;
        return false;
    }

    /**
     * 筛选副本转换：只保留「子树含匹配」的后代（匹配节点的祖先链保持可见），
     * 有子节点的全部展开（匹配项立即可见）。
     */
    private AstTree.TreeNode convertFiltered(Node n) {
        AstTree.TreeNode tn = new AstTree.TreeNode(n.label);
        tn.userObject = n;
        for (Node c : n.children) {
            if (subtreeMatches(c, filterText)) tn.addChild(convertFiltered(c));
        }
        if (tn.hasChildren()) tn.setExpanded(true);
        return tn;
    }

    /** 筛选副本上标记当前选中（userObject 实例比对；多选逐个标记）。 */
    private void markSelectedInView(AstTree.TreeNode n) {
        if (n.userObject instanceof Node && selectedNodes.contains(n.userObject)) n.setSelected(true);
        for (AstTree.TreeNode c : n.getChildren()) markSelectedInView(c);
    }

    /**
     * 应用筛选文本：空 → 显示主视图（用户的展开/折叠状态保留在主视图上）；
     * 非空 → 构建筛选副本 setRoot 重建。弹层开着时同步重排。
     *
     * @param text 筛选文本（null 视为空）
     */
    private void applyFilter(String text) {
        filterText = text == null ? "" : text.trim();
        refreshView();
        if (popupShown) {
            rebuildPopupLayout();
            popup.relayout();
        }
    }

    /** 按当前 filterText 刷新视图根与 AstTree。 */
    private void refreshView() {
        if (masterRoot == null) {
            viewRoot = null;
            return;
        }
        if (filterText.isEmpty()) {
            viewRoot = masterRoot;
        } else {
            viewRoot = convertFiltered(modelRoot);
            markSelectedInView(viewRoot);
        }
        if (tree != null) tree.setRoot(viewRoot);
    }

    /** 清空筛选（含搜索框文本，程序性写入不触发重复重建）。 */
    private void resetFilter() {
        filterText = "";
        if (searchEditor != null) setSearchTextProgrammatic("");
        refreshView();
    }

    /** 程序性写搜索框文本（避免 document 监听重复 rebuild：先置守卫再 setText）。 */
    private void setSearchTextProgrammatic(String text) {
        suppressFilterEvent = true;
        try {
            searchEditor.setText(text);
        } finally {
            suppressFilterEvent = false;
        }
    }

    /** document 监听守卫（程序性 setText 不触发 applyFilter）。 */
    private boolean suppressFilterEvent;

    // ==================== 弹层 ====================

    /**
     * 切换弹层显示/隐藏。
     */
    private void togglePopup() {
        if (popupShown) hidePopup();
        else showPopup();
    }

    /**
     * 展开弹层（公开口，W11-T2 键盘可达性）：重建内容（搜索框 / 树 / 空态）与尺寸，
     * 播放箭头动画；filterable 时焦点进搜索框（键入即过滤）。
     */
    public void showPopup() {
        rebuildPopupLayout();
        // 焦点进搜索框须等展开动画结束（2026-11-28 排查发现）：入场快照期弹层内容被临时置为
        // 不可见，其间 requestFocusInWindow 被 JDK 以「递归不可见」拒绝——可筛选模式打开后从不自动获焦。
        if (filterable && searchEditor != null) {
            popup.setAfterOpen(new Runnable() {
                @Override public void run() {
                    if (searchEditor.isShowing()) searchEditor.requestFocusInWindow();
                }
            });
        }
        popup.show(this, 0, getHeight());
        popupShown = true;
        anim.goTo("arrow", 1f);
        // 每次打开从头看起：上次的滚动位置不跨次残留（否则「重新打开」与「首次打开」观感不一致）
        treeScroll.getViewport().setViewPosition(new Point(0, 0));
        repaint();
    }

    /**
     * 收起弹层（公开口，W11-T2 键盘可达性；淡出）并复位箭头与筛选词。
     */
    public void hidePopup() {
        if (!popupShown) return;
        popupShown = false;
        popup.setVisible(false);
        anim.goTo("arrow", 0f);
        resetFilterOnClose();
        repaint();
    }

    /**
     * 弹层关闭收口（Esc / 点击外部路径，AnimatedPopup 全局通道回调）：
     * 复位 popupShown、箭头与筛选词。幂等（重复调用安全）。
     */
    private void onPopupDismissed() {
        if (!popupShown) return;
        popupShown = false;
        anim.goTo("arrow", 0f);
        resetFilterOnClose();
        repaint();
    }

    /** 关闭弹层时清空筛选（2026-11-28）：筛选词与筛选视图不残留到下次打开（Esc / 外部点击关闭同口径）。 */
    private void resetFilterOnClose() {
        if (!filterText.isEmpty() || (searchEditor != null && !searchEditor.getText().isEmpty())) resetFilter();
    }

    /**
     * 自检辅助：按真实按键路径投递（{@code postEvent} → 经 KeyboardFocusManager 路由到焦点宿主）。
     * 直接 {@code dispatchEvent} 会绕过焦点归属判定（JComponent.processKeyBindings 不校验焦点宿主），
     * 掩盖失焦缺陷。
     *
     * @param src 事件源组件（自检持有的编辑器引用）
     * @param vk  按键虚拟键码（KEY_PRESSED）；{@link KeyEvent#VK_UNDEFINED} 表示只投 TYPED
     * @param ch  字符
     */
    private static void postKey(java.awt.Component src, int vk, char ch) {
        java.awt.EventQueue q = java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue();
        long t = System.currentTimeMillis();
        q.postEvent(new KeyEvent(src, KeyEvent.KEY_PRESSED, t, 0, vk, ch));
        if (ch != KeyEvent.CHAR_UNDEFINED) q.postEvent(new KeyEvent(src, KeyEvent.KEY_TYPED, t, 0, KeyEvent.VK_UNDEFINED, ch));
        q.postEvent(new KeyEvent(src, KeyEvent.KEY_RELEASED, t, 0, vk, ch));
    }

    /**
     * 重建弹层内容与尺寸（每次展开 / 筛选变化时）：
     * NORTH = filterable 搜索框（AstInput）；CENTER = 树滚动面板（限高 10 行 × 档位行高）
     * 或空态标签（无树 / 无匹配）。
     * <p>尺寸口径：宽度钉在 CENTER 组件的 preferredSize（= 触发框同宽），弹层总尺寸
     * 由 content 布局自然累加（不对 popup 本身 setPreferredSize，AstCascader 同教训）。</p>
     * <p><b>只替换 CENTER、不动 NORTH</b>（2026-11-28 用户实测缺陷修复）：筛选每敲一键都会走到这里。
     * 原实现整面板 {@code removeAll()} 后把同一个搜索框再挂回去——搜索框是焦点宿主（内层文本域）
     * 的祖先，移除即 {@code removeNotify}，JDK 把永久焦点转给下一个可聚焦组件（触发框）：每输入
     * 一个字符就失焦，必须重新点击才能继续输入。布局管理器与边框只在空面板时设置：BorderLayout
     * 的方位约束记在布局实例上，换新实例会让已挂载的搜索框失去约束、被布局成 0×0。</p>
     */
    private void rebuildPopupLayout() {
        JPanel cc = popup.getContent();
        if (cc.getComponentCount() == 0) {
            cc.setLayout(new BorderLayout(0, theme().getSpaceXs()));
            cc.setBorder(new EmptyBorder(theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm()));
        }
        int w = Math.max(180, getWidth());

        if (filterable && searchField == null) {
            searchField = new AstInput(AstMessages.get("tree-select.filter-hint"));
            searchField.setSize(tier);
            searchEditor = findEditor(searchField);
            if (searchEditor == null) {
                throw new IllegalStateException("AstInput 内未找到文本组件");
            }
            searchEditor.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { filterChanged(); }
                @Override public void removeUpdate(DocumentEvent e) { filterChanged(); }
                @Override public void changedUpdate(DocumentEvent e) { }
            });
        }
        // 搜索框只在未挂载时挂：对已挂载组件重复 add 会先摘再挂，同样触发 removeNotify 失焦；
        // 关闭筛选时摘除（评审 Important-3：原只挂不摘，运行时 setFilterable(false) 后残留在弹层顶部）
        if (filterable && searchField != null && searchField.getParent() != cc) {
            cc.add(searchField, BorderLayout.NORTH);
        } else if (!filterable && searchField != null && searchField.getParent() == cc) {
            cc.remove(searchField);
        }
        if (filterable && tree != null && searchEditor != null) installFilterKeyBridge();

        if (popupCenter != null && popupCenter.getParent() == cc) cc.remove(popupCenter);
        // 树 / 空态：无树 = 暂无数据；筛选无匹配 = 无匹配数据；否则滚动树（限高 10 行 × 行高）
        boolean noMatch = masterRoot != null && !filterText.isEmpty() && !subtreeMatches(modelRoot, filterText);
        if (masterRoot == null) {
            popupCenter = popupEmptyLabel(AstMessages.get("empty.default"), w);
        } else if (noMatch) {
            popupCenter = popupEmptyLabel(AstMessages.get("select.no-match"), w);
        } else {
            refreshView();
            treeScroll.setViewportView(tree);
            sizeTreeScroll(w);
            popupCenter = treeScroll;
        }
        cc.add(popupCenter, BorderLayout.CENTER);
        cc.revalidate();
        cc.repaint();
    }

    /** 树滚动面板限高：min(树首选高, 10 行 × 档位行高)；宽度 = 触发框同宽（下限 180）。 */
    private void sizeTreeScroll(int w) {
        int rowH = tree.getRowHeight();
        int treeH = tree.getPreferredSize().height;
        treeScroll.setPreferredSize(new Dimension(w, Math.min(treeH, MAX_VISIBLE_TREE_ROWS * rowH)));
    }

    /**
     * 筛选框内的树键位桥接（2026-11-28，键盘可达）：可筛选时焦点留在筛选框，↑/↓/←/→ 直接驱动树
     * （移动选中标记 / 折叠 / 展开），Enter 选中树当前标记节点（等价点击该行）。此前弹层开着时
     * 这两组键在筛选框里全无动作，键盘用户无法在筛选结果里选择。幂等（重复调用覆盖同名绑定）。
     */
    private void installFilterKeyBridge() {
        if (tree == null || searchEditor == null) return;
        javax.swing.InputMap im = searchEditor.getInputMap(JComponent.WHEN_FOCUSED);
        javax.swing.ActionMap am = searchEditor.getActionMap();
        String[][] names = {{"tree-up", "ts-tree-up"}, {"tree-down", "ts-tree-down"},
                {"tree-left", "ts-tree-left"}, {"tree-right", "ts-tree-right"}};
        int[] keys = {KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT};
        for (int i = 0; i < names.length; i++) {
            final boolean horizontal = i >= 2;
            final javax.swing.Action treeAction = tree.getActionMap().get(names[i][0]);
            if (treeAction == null) continue;   // 评审 Nit-8：树侧键位缺失时静默不桥接（改名防误挂）
            im.put(javax.swing.KeyStroke.getKeyStroke(keys[i], 0), names[i][1]);
            am.put(names[i][1], new javax.swing.AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) {
                    // ←/→ 仅在筛选词为空时桥接树（评审 Nit-8：改词中保留方向键移动光标）
                    if (horizontal && searchEditor.getText().length() > 0) return;
                    treeAction.actionPerformed(e);
                }
            });
        }
        im.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "ts-tree-enter");
        am.put("ts-tree-enter", new javax.swing.AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { commitTreeMarker(); }
        });
    }

    /** 筛选框 Enter：树当前标记节点按点击语义选中（单选 = 落值收起；多选 = 翻转，弹层保持）。 */
    private void commitTreeMarker() {
        AstTree.TreeNode tn = tree == null ? null : tree.getSelectedNode();
        if (tn == null || !(tn.userObject instanceof Node)) return;
        activateTreeNode(tn);
    }

    /** 弹层空态标签（次级文字，左对齐，宽度钉住触发框同宽）。 */
    private JLabel popupEmptyLabel(String text, int w) {
        JLabel l = new JLabel(text);
        l.setForeground(theme().getTextSecondary());
        l.setFont(theme().getFontSmall());
        Dimension d = l.getPreferredSize();
        l.setPreferredSize(new Dimension(w, d.height));
        return l;
    }

    /**
     * 筛选输入变化（document 事件）：守卫程序性写入，实时重建视图（V1 同步不去抖）。
     */
    private void filterChanged() {
        if (suppressFilterEvent) return;
        applyFilter(searchEditor.getText());
    }

    /**
     * 焦点离开「触发框 + 弹层」整体时才收起弹层（AstSelect installFocusDismiss 同款：
     * 弹层内搜索框/树的焦点算作仍在组件内）。
     */
    private void installFocusDismiss() {
        addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                if (e.isTemporary()) return;
                // 焦点可能落到弹层里的搜索框/树，延后一拍再判断最终归属
                SwingUtilities.invokeLater(new Runnable() { public void run() {
                    if (!popupShown) return;
                    Component fo = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                    if (isWithin(fo, AstTreeSelect.this) || isWithin(fo, popup.getContent())) return;
                    hidePopup();
                }});
            }
        });
    }

    /** 沿父链判断组件 c 是否在 root 之内（含 c == root）。 */
    private static boolean isWithin(Component c, Component root) {
        for (Component p = c; p != null; p = p.getParent()) if (p == root) return true;
        return false;
    }

    /** 递归查找容器内首个文本组件（AstAutoComplete.findEditor 同法）。 */
    private static JTextComponent findEditor(Container c) {
        for (Component cc : c.getComponents()) {
            if (cc instanceof JTextComponent) return (JTextComponent) cc;
            if (cc instanceof Container) {
                JTextComponent r = findEditor((Container) cc);
                if (r != null) return r;
            }
        }
        return null;
    }

    // ==================== 触发框绘制与清空 ====================

    /**
     * 触发框显示文本：未选 = 占位符（i18n「请选择」），已选 = 路径（"/" 连接）；
     * 多选已选 = 全部 label 按 ", " 连接（tooltip 全量可见通道——触发框绘制区多选由
     * 标签组件承载，文本回退不再画）。包私有：selfCheck 断言用。
     *
     * @return 显示文本
     */
    String displayText() {
        if (selectedNodes.isEmpty()) return placeholder;
        if (!multiple) return getSelectedPath();
        StringBuilder sb = new StringBuilder();
        for (Node n : selectedNodes) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(n.label);
        }
        return sb.toString();
    }

    /** 刷新触发框展示（tooltip / AccessibleName / 清空 × / 多选标签 / 重绘）。 */
    private void updateDisplay() {
        setToolTipText(selectedNodes.isEmpty() ? null : displayText());
        updateAccessibleName();
        updateClear();
        rebuildTags();
        repaint();
    }

    /**
     * M3-14 无障碍基础：触发框 AccessibleName 单一来源——未选 = 占位符，
     * 单选已选 = 选中路径；多选 = {@code select.selected.count} 已选概要
     * （AstSelect 多选触发框 a11y 同口径，标签组件不可逐个聚焦）。
     */
    private void updateAccessibleName() {
        getAccessibleContext().setAccessibleName(
                multiple && !selectedNodes.isEmpty()
                        ? AstMessages.getFmt("select.selected.count", selectedNodes.size())
                        : displayText());
    }

    /**
     * {@inheritDoc}
     * <p>照 JPanel/AstButton 口径惰性创建（Component 默认返回 null）。</p>
     */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new JComponent.AccessibleJComponent() { };
        }
        return accessibleContext;
    }

    /**
     * 命中测试：组件坐标是否落在可清空 × 区域内（AstSelect isClearHit 同款几何：
     * × 心 (w-18, h/2)，命中半径 10；清空 × 未淡入过半时不命中）。
     *
     * @param x 组件 x 坐标
     * @param y 组件 y 坐标
     * @return 是否命中清空按钮
     */
    boolean isClearHit(int x, int y) {
        if (selectedNodes.isEmpty() || !isEnabled()) return false;
        if (anim.getProgress("clear") < 0.5f) return false;
        float cx = getWidth() - 18f, cy = getHeight() / 2f;
        return Math.hypot(x - cx, y - cy) <= 10;
    }

    /**
     * 清空 × 点击（AstSelect clearOnClick 同款契约）：只清数据（选中 + 筛选词），
     * 不做组件树操作；空选择再清空不触发监听（applySelection 同值守卫）。
     */
    private void clearOnClick() {
        applySelection(null);
        resetFilter();
    }

    /** 更新清空 × 淡入动画进度（hover 且有选中（双模式）且启用 → 1，否则 → 0）。 */
    private void updateClear() {
        float target = (!selectedNodes.isEmpty() && hovering && isEnabled()) ? 1f : 0f;
        anim.get("clear").go(anim.getProgress("clear"), target, this::repaint);
    }

    /** 悬停进出单一出口（自有监听与叶子接力共用）：置 hovering 并刷新清空 × 显隐。 */
    private void setHovering(boolean h) {
        hovering = h;
        updateClear();
    }

    // ==================== W12-T4 多选触发器标签 ====================

    /** 按模式挂载/摘除标签容器（setMultiple 写点）：多选挂载为唯一子组件（BorderLayout.CENTER）。 */
    private void updateTagsVisibility() {
        if (multiple) {
            if (tagsPanel.getParent() != this) add(tagsPanel, BorderLayout.CENTER);
        } else {
            if (tagsPanel.getParent() == this) remove(tagsPanel);
        }
        revalidate();
        repaint();
    }

    /** 重建多选标签流（updateDisplay 写点；单选 no-op——触发框文本绘制承载）。 */
    private void rebuildTags() {
        if (!multiple) return;
        tagsPanel.removeAll();
        for (Node n : selectedNodes) tagsPanel.add(createTag(n));
        moreTag.setSize(TIER_TAG[tier]);   // 档位联动（随标签一并重建）
        tagsPanel.add(moreTag);            // 恒为末位子件
        tagsPanel.revalidate();
        tagsPanel.repaint();
    }

    /**
     * 构造「+N」折叠标签（AstSelect createMoreTag 兄弟形态）：INFO·LIGHT、不带 ×、初始隐藏。
     * 档位尺寸由 {@link #rebuildTags()} 随标签一并设置（本方法自字段初始化期调用，早于 tier 初始化，
     * 此处不读档位）。点击事件上溯标签容器 → 展开/收起弹层（弹层树里可见并管理全部已选）。
     *
     * @return 折叠标签
     */
    private AstTag createMoreTag() {
        AstTag tag = new AstTag("", TAG_TYPE, false);
        tag.setEffect(TAG_EFFECT);
        tag.setVisible(false);
        return tag;
    }

    /**
     * @return 「+N」折叠标签（仅溢出时可见；自检渲染钉用）
     */
    AstTag moreTag() { return moreTag; }

    /**
     * 构造多选已选节点的标签（AstSelect createTag 兄弟形态）：AstTag 可关闭 +
     * LIGHT 效果 + 档位尺寸；点 × → 只移除该选中（事件止于 AstCloseButton 自带监听器），
     * 点标签主体 → 事件上溯 tagsPanel 统一按下处理 → 展开/收起弹层。
     *
     * @param n 已选节点
     * @return 可关闭标签
     */
    private AstTag createTag(Node n) {
        AstTag tag = new AstTag(n.label, TAG_TYPE, true);
        tag.setEffect(TAG_EFFECT);
        tag.setSize(TIER_TAG[tier]);
        tag.setEnabled(isEnabled());
        tag.setOnClosed(() -> toggleNodeSelection(n));   // 翻转写点：已选 → 移除（幂等安全）
        return tag;
    }

    /**
     * @return 当前多选标签（按已选顺序；单选模式恒为空。自检渲染钉用——
     * AstSelect getTags 同款探针）
     */
    List<AstTag> tags() {
        List<AstTag> out = new ArrayList<AstTag>();
        for (Component c : tagsPanel.getComponents()) {
            if (c instanceof AstTag && c != moreTag) out.add((AstTag) c);   // 折叠标签不计入
        }
        return out;
    }

    /**
     * 树形选择不是切换型控件：覆写为 false（点击展开弹层，不翻转基类 selected 状态）。
     *
     * @return false
     */
    @Override protected boolean isToggleMode() { return false; }

    /**
     * 键盘激活派发（W11-T2 键盘可达性）：Space/Enter 经基类
     * {@code ACTION_ACTIVATE → doClick → performAction → onActionPerformed} 通道到达本钩子，
     * 闭合态按下即展开弹层——与鼠标点开等价（键盘激活不再无响应）。开态守卫 no-op：
     * 弹层开着时 Space/Enter 不做任何事（既有开态键位零变化；弹层内树/搜索框各自导航）。
     */
    @Override
    protected void onActionPerformed() {
        if (!popupShown) showPopup();
    }

    /**
     * 闭合态展开键（W11-T2，结构对齐 AstSelect 闭合态装载口径）：DOWN 在触发框聚焦时
     * 展开弹层（AstSelect 的 DOWN→showPopup 同款）。装载在基类 WHEN_FOCUSED InputMap
     * （基类 installKeyboardSupport 经本钩子转发 im），开态由 Action 守卫 no-op。
     *
     * @param im 触发框的 WHEN_FOCUSED InputMap（基类转发）
     */
    @Override
    protected void installArrowKeyBindings(InputMap im) {
        KeyStroke down = KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0);
        im.put(down, "asttreeselect-open");
        getActionMap().put("asttreeselect-open", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                if (!popupShown) showPopup();
            }
        });
    }

    /**
     * 绘制触发框：圆角边框（AstSelect 同款）+ 路径/占位文本（超宽省略号）+
     * 右侧旋转 caret / 清空 ×（随动画进度切换）。
     *
     * @param g 画布
     */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float arrowAngle = anim.getProgress("arrow");
        boolean highlighted = popupShown;
        Color border = isEnabled() ? (highlighted ? borderInk() : theme().getControlBorder())
                                   : theme().getBorderLight();
        if (invalid) border = invalidInk();
        int radius = theme().getRadiusBase() * 2;
        Shape shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, radius, radius);
        g2.setColor(isEnabled() ? theme().getFillBlank() : theme().getFillBase());
        g2.fill(shape);
        g2.setColor(border);
        // 高亮只变色不变宽（2026-11-27 用户实测缺陷修复）：描边恒 1px——原实现展开时切 2px，
        // 展开/聚焦瞬间边框变粗。高亮态仅靠描边色（controlBorder→borderInk）表达。
        g2.setStroke(new BasicStroke(1f));
        g2.draw(shape);

        // 文本：已选路径 textRegular（AA 断言）；占位符 textPlaceholder（提示文字豁免，AstInput 同口径）。
        // 多选已选态文本由标签组件承载（W12-T4）——画布文字退场，仅画底/边框/caret/×
        boolean has = !selectedNodes.isEmpty();
        boolean drawText = !multiple || !has;
        g2.setFont(tierFont(tier));
        FontMetrics fm = g2.getFontMetrics();
        int textX = theme().getSpaceMd();
        String s = drawText ? AstSelect.ellipsize(fm, displayText(), Math.max(0, getWidth() - textX - ICON_RESERVE)) : "";
        Color trigInk = !isEnabled() ? theme().getTextDisabled()
                : (has ? theme().getTextRegular() : theme().getTextPlaceholder());
        if (!isEnabled()) {
            assertContrast(trigInk, theme().getFillBase(), "AstTreeSelect trigger disabled text", 3.0f);
        } else if (has) {
            assertContrast(trigInk, theme().getFillBlank(), "AstTreeSelect trigger path text");
        }
        g2.setColor(trigInk);
        if (drawText) g2.drawString(s, textX, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());

        // 右侧 caret（随 arrow 进度旋转）/ 清空 ×（随 clear 进度淡入）——AstSelect 同款
        float clearP = anim.getProgress("clear");
        float ax = getWidth() - 18f, ay = getHeight() / 2f;
        if (clearP < 0.5f) {
            Graphics2D a2 = (Graphics2D) g2.create();
            a2.rotate(Math.PI * arrowAngle, ax, ay);
            a2.setColor(isEnabled() ? theme().getTextPlaceholder() : theme().getTextDisabled());
            a2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            a2.drawLine(Math.round(ax - 4), Math.round(ay - 1), Math.round(ax), Math.round(ay + 2));
            a2.drawLine(Math.round(ax + 4), Math.round(ay - 1), Math.round(ax), Math.round(ay + 2));
            a2.dispose();
        } else {
            int alphaInt = Math.min(255, Math.round((clearP - 0.5f) * 2f * 255f));
            Graphics2D c2 = (Graphics2D) g2.create();
            Color xInk = theme().getTextSecondary();
            c2.setColor(new Color(xInk.getRed(), xInk.getGreen(), xInk.getBlue(), alphaInt));
            c2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            c2.drawLine(Math.round(ax - 5), Math.round(ay - 5), Math.round(ax + 5), Math.round(ay + 5));
            c2.drawLine(Math.round(ax + 5), Math.round(ay - 5), Math.round(ax - 5), Math.round(ay + 5));
            c2.dispose();
        }
        g2.dispose();
    }

    // ==================== 颜色派生（包私有：自检用同一公式断言） ====================

    /** 展开/焦点描边 ink（AstSelect 同式）：primary 派生到对 fillBlank ≥3.0:1（非文字）。 */
    Color borderInk() { return ElementTheme.ensureContrastMemo(theme().getPrimary(), theme().getFillBlank(), 3.0f); }

    /** invalid 描边 ink（AstSelect 同式）：danger 派生到对 fillBlank ≥3.0:1。 */
    Color invalidInk() { return ElementTheme.ensureContrastMemo(theme().getDanger(), theme().getFillBlank(), 3.0f); }

    // ==================== selfCheck 探针（包私有） ====================

    /**
     * @return 当前显示根（master 或筛选副本；null = 空树）。selfCheck 筛选断言用。
     */
    AstTree.TreeNode currentView() { return viewRoot; }

    /**
     * @return 弹层是否展开。selfCheck 用（包私有历史口径 → 委托 W11-T2 公开口）。
     */
    boolean isPopupShown() { return isPopupVisible(); }

    /**
     * 弹层是否展开（公开口，W11-T2 键盘可达性：与 {@link #showPopup()}/{@link #hidePopup()}
     * 配套的可见态查询——AstSelect.isPopupVisible 同形）。
     *
     * @return true 表示弹层当前展开
     */
    public boolean isPopupVisible() { return popupShown; }

    /**
     * @return 弹层内树组件（无树时为 null）。selfCheck 用。
     */
    AstTree treeView() { return tree; }

    /** 弹层内容区直接子级中找 JLabel（文本精确匹配；不深搜——AstInput 内部亦可能有 JLabel）。 */
    private static JLabel directLabel(Container cc, String text) {
        for (Component c : cc.getComponents()) {
            if (c instanceof JLabel && text.equals(((JLabel) c).getText())) return (JLabel) c;
        }
        return null;
    }

    /** 弹层内容区直接子级中是否存在 AstInput 搜索框。 */
    private static boolean hasDirectAstInput(Container cc) {
        for (Component c : cc.getComponents()) if (c instanceof AstInput) return true;
        return false;
    }

    // ==================== 自检 ====================

    /**
     * 自检：空构造/有根构造、setTree/getSelected/getSelectedPath/setSelectedPath/clearSelection
     * 闭环、触发框显示路径或占位、弹层打开/关闭/选中后自动关、filterable 过滤行为
     * （匹配/不匹配/清空恢复）、表单 getFormValue/setFormValue、null 参数 IAE、
     * 键盘可达性与对比度。
     */
    @Override
    protected void selfCheck() {
        // ---- 高亮只变色不变宽（2026-11-27 用户实测缺陷修复）----
        // 修复前展开态描边切到 2px（输入家族同族缺陷）。契约：展开态左缘中点处恰 1 列边框墨、
        // 第 2 列即底色（宽度与收起态相同，仅颜色 controlBorder→borderInk）。
        {
            AstTreeSelect.Node hr = new AstTreeSelect.Node("根");
            hr.addChild(new AstTreeSelect.Node("甲"));
            AstTreeSelect hh = new AstTreeSelect(hr);
            hh.setSize(hh.getPreferredSize());
            hh.popupShown = true;
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                    hh.getWidth(), hh.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            try { hh.paint(g2); } finally { g2.dispose(); }
            hh.popupShown = false;
            int y = hh.getHeight() / 2;
            int edge = img.getRGB(0, y), inner = img.getRGB(1, y), inner2 = img.getRGB(2, y);
            assert (edge & 0xFFFFFF) != theme().getFillBlank().getRGB()
                    : "展开态左缘第 1 列应为边框墨, got " + Integer.toHexString(edge);
            assert inner == theme().getFillBlank().getRGB() && inner2 == inner
                    : "展开描边应保持 1px（第 2 列起应为底色）, got " + Integer.toHexString(inner)
                      + " / " + Integer.toHexString(inner2);
        }
        // ---- ① null 参数 IAE ----
        boolean threw = false;
        try { new AstTreeSelect(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null root 构造应抛 IAE"; threw = false;
        try { new AstTreeSelect().setTree(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTree(null) 应抛 IAE"; threw = false;
        try { new AstTreeSelect().setSelectedPath(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSelectedPath(null) 应抛 IAE"; threw = false;
        try { new AstTreeSelect().setSelectionListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSelectionListener(null) 应抛 IAE"; threw = false;
        try { new AstTreeSelect().setPlaceholder(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setPlaceholder(null) 应抛 IAE"; threw = false;
        try { new Node(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "Node(null) 应抛 IAE"; threw = false;
        try { new Node("x").addChild(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addChild(null) 应抛 IAE"; threw = false;
        try { new Node("x", java.util.Arrays.asList(new Node(null))); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "children 含 null 项应抛 IAE"; threw = false;

        // ---- ② 空构造：未选态 + 占位 ----
        AstTreeSelect empty = new AstTreeSelect();
        assert empty.getSelected() == null : "空构造 getSelected 应为 null";
        assert empty.getSelectedPath().isEmpty() : "空构造 getSelectedPath 应为空串";
        assert empty.getFormValue().isEmpty() : "空构造 getFormValue 应为空串";
        assert AstMessages.get("cascader.placeholder").equals(empty.displayText())
                : "空构造触发框应显示占位「请选择」, got " + empty.displayText();
        assert empty.currentView() == null : "空构造无视图根";
        assert empty.isPopupShown() == false : "空构造弹层应关闭";

        // ---- ③ 样例树：闭环（setTree/getSelected/getSelectedPath/setSelectedPath/clearSelection）----
        // 结构：华东区 > 上海(浦东, 徐汇) / 杭州市
        final Node root = new Node("华东区");
        final Node sh = new Node("上海");
        final Node pudong = new Node("浦东");
        final Node xuhui = new Node("徐汇");
        sh.addChild(pudong);
        sh.addChild(xuhui);
        root.addChild(sh);
        root.addChild(new Node("杭州市"));
        final AstTreeSelect ts = new AstTreeSelect(root);
        assert ts.getSelected() == null : "构造后未选";
        assert "华东区".equals(ts.currentView().label) : "视图根应为模型根";
        ts.setSelectedPath("华东区/上海/浦东");
        assert ts.getSelected() == pudong : "getSelected 应为用户模型 Node 实例（身份相等）";
        assert "华东区/上海/浦东".equals(ts.getSelectedPath())
                : "getSelectedPath 应为完整路径, got " + ts.getSelectedPath();
        assert "华东区/上海/浦东".equals(ts.getFormValue())
                : "getFormValue = getSelectedPath, got " + ts.getFormValue();
        assert "华东区/上海/浦东".equals(ts.displayText())
                : "触发框应显示路径, got " + ts.displayText();
        assert "华东区/上海/浦东".equals(ts.getToolTipText())
                : "完整路径应经 tooltip 可见, got " + ts.getToolTipText();
        // 监听器：路径实际变化才触发（同值重设不触发）
        final List<String> fired = new ArrayList<String>();
        ts.setSelectionListener(new Consumer<String>() {
            public void accept(String p) { fired.add(p); }
        });
        ts.setSelectedPath("华东区/上海/浦东");
        assert fired.isEmpty() : "同值重设不应触发监听";
        ts.setSelectedPath("华东区/杭州市");
        assert fired.size() == 1 && "华东区/杭州市".equals(fired.get(0))
                : "切换选中应触发一次新路径, got " + fired;
        // 不匹配路径 → 清空；部分前缀合法（根可选中）
        ts.setSelectedPath("华东区/上海/不存在");
        assert ts.getSelected() == null && ts.getSelectedPath().isEmpty()
                : "不匹配路径应清空选中";
        ts.setSelectedPath("华东区");
        assert ts.getSelected() == root : "仅根路径应选中根节点";
        assert "华东区".equals(ts.getSelectedPath()) : "根路径回读";
        ts.clearSelection();
        assert ts.getSelected() == null : "clearSelection 后未选";
        assert AstMessages.get("cascader.placeholder").equals(ts.displayText())
                : "清空后触发框应回到占位";
        assert ts.getToolTipText() == null : "清空后应无 tooltip";
        // setTree 替换：选中实例不在新树中 → 清空
        Node root2 = new Node("新根");
        root2.addChild(new Node("子甲"));
        ts.setTree(root2);
        assert ts.getSelected() == null : "setTree 后旧选中不在新树应清空";
        ts.setSelectedPath("新根/子甲");
        assert "新根/子甲".equals(ts.getSelectedPath()) : "新树路径选中";
        ts.setTree(root);
        assert ts.getSelected() == null : "换回原树，选中已清空（实例不再匹配）";

        // ---- ④ 表单闭环：getFormValue/setFormValue ----
        AstTreeSelect fv = new AstTreeSelect(root);
        fv.setFormValue("华东区/上海/徐汇");
        assert "华东区/上海/徐汇".equals(fv.getFormValue()) : "setFormValue → getFormValue 闭环";
        assert fv.getSelected() == xuhui : "setFormValue 选中模型实例";
        fv.setFormValue("");
        assert fv.getFormValue().isEmpty() && fv.getSelected() == null : "setFormValue('') 清空";
        fv.setFormValue("华东区/上海/徐汇");
        fv.setFormValue(null);
        assert fv.getFormValue().isEmpty() : "setFormValue(null) 应按空串清空（表单 reset 口径）";
        fv.setInvalid(true);
        fv.setInvalid(false);

        // ---- ⑤ 触发框占位/路径绘制 + 弹层打开/关闭/选中自动关（EDT + 真实窗口）----
        final Throwable[] err = {null};
        final JFrame[] holder = {null};
        final AstTreeSelect live = new AstTreeSelect(root);
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame f = new JFrame("TreeSelect SC");
                    f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                    JPanel p = new JPanel(new BorderLayout());
                    p.setBorder(new EmptyBorder(theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm()));
                    p.add(live, BorderLayout.NORTH);
                    f.setContentPane(p);
                    f.setSize(340, 240);
                    f.setLocation(-3000, -3000);   // 屏幕外，避免自检闪窗抢焦点
                    f.setVisible(true);
                    f.validate();
                    holder[0] = f;

                    // ⑤a 离屏绘制：触发框为 fillBlank 底的圆角输入框（占位态中心采样）
                    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                            live.getWidth(), live.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D gg = img.createGraphics();
                    try { live.paint(gg); } finally { gg.dispose(); }
                    Color fieldBg = theme().getFillBlank();
                    int px = img.getRGB(Math.max(1, live.getWidth() / 4), live.getHeight() / 2) & 0xFFFFFF;
                    assert px == (fieldBg.getRGB() & 0xFFFFFF)
                            : "触发框底应为 fillBlank, sampled 0x" + Integer.toHexString(px);

                    // ⑤b 点击触发框 → 弹层展开（layered pane 中出现 AnimatedPopup，内含 AstTree）
                    live.dispatchEvent(new MouseEvent(live, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 10, live.getHeight() / 2, 1, false));
                    assert live.isPopupShown() : "点击触发框后弹层应展开";
                    JLayeredPane lp = f.getLayeredPane();
                    AnimatedPopup pop = null;
                    for (int i = 0; i < lp.getComponentCount(); i++) {
                        Component c = lp.getComponent(i);
                        if (c instanceof AnimatedPopup) { pop = (AnimatedPopup) c; break; }
                    }
                    assert pop != null : "layered pane 中应找到 AnimatedPopup";
                    AstTree pt = live.treeView();
                    assert pt != null && pt.getRoot() == live.currentView() : "弹层树显示当前视图根";
                    // 弹层宽度与触发框同宽（AstSelect 同式口径）
                    int pad = AnimatedPopup.shadowPad();
                    assert pop.getWidth() >= live.getWidth()
                            : "弹层内容宽应 ≥ 触发框宽（同宽 + 阴影外扩）, pop=" + pop.getWidth()
                              + " trigger=" + live.getWidth() + " pad=" + pad;

                    // ⑤c 点击树上节点（行 2 = 杭州市，depth 1，label 区 x=80）→ 选中 + 弹层自动关
                    // AstTree 默认档行高 26（TIER_ROW_H[SIZE_DEFAULT]），行 i 的 y 中心 = 2 + i*26 + 13
                    int rowY = 2 + 2 * 26 + 13;
                    pt.dispatchEvent(new MouseEvent(pt, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 80, rowY, 1, false));
                    assert !live.isPopupShown() : "选中节点后弹层应自动关闭";
                    assert "华东区/杭州市".equals(live.getSelectedPath())
                            : "点击树节点应选中杭州市, got " + live.getSelectedPath();
                    assert live.getSelected().label.equals("杭州市") : "选中节点实例正确";

                    // ⑤d 再点开 → 程序化收起（hidePopup 幂等）
                    live.dispatchEvent(new MouseEvent(live, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 10, live.getHeight() / 2, 1, false));
                    assert live.isPopupShown() : "再次点击应重新展开";
                    live.hidePopup();
                    assert !live.isPopupShown() : "hidePopup 后应关闭";
                    live.hidePopup();
                    assert !live.isPopupShown() : "hidePopup 幂等";

                    // ⑤e Esc/外部点击收口：dismissListener 状态复位路径（onPopupDismissed）
                    live.showPopup();
                    assert live.isPopupShown() : "showPopup 前置";
                    live.onPopupDismissed();
                    assert !live.isPopupShown() : "dismiss 收口应复位 popupShown";
                    live.hidePopup();

                    // ⑤f 清空 ×：hover 淡入后命中几何（AstSelect S-14 同配方）
                    live.setSelectedPath("华东区/上海/浦东");
                    live.anim.setProgress("clear", 1f);
                    live.setSize(200, 32);
                    assert live.isClearHit(200 - 18, 16) : "× 心必命中";
                    assert live.isClearHit(200 - 18 - 9, 16) : "距 × 心 9px 应命中（r=10）";
                    assert !live.isClearHit(200 - 18 - 11, 16) : "距 × 心 11px 不应命中";
                    live.anim.setProgress("clear", 0f);
                    assert !live.isClearHit(200 - 18, 16) : "× 未淡入过半不应命中";
                    live.clearOnClick();
                    assert live.getSelected() == null && live.getSelectedPath().isEmpty()
                            : "清空 × 路径应清空选中";

                    // ⑤g W11-T2 闭合态键盘展开钉（Ruling-4 dispatchEvent 直派形态：真窗+焦点+直派）：
                    //    SPACE/ENTER（基类 ACTION_ACTIVATE → doClick → onActionPerformed 钩子）与
                    //    DOWN（installArrowKeyBindings 装载的 asttreeselect-open）都应展开弹层；
                    //    弹层开时既有键位零变化（开态 SPACE 守卫 no-op、不二次开）。
                    assert !live.isPopupVisible() : "键盘钉前置：弹层应为闭合态";
                    live.requestFocusInWindow();
                    AwaitUtil.edtAwait(() -> live.isFocusOwner(), 3000, "TreeSelect 键盘钉前置：应获焦点");
                    live.dispatchEvent(new KeyEvent(live, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_SPACE, ' '));
                    assert live.isPopupVisible() : "[KEYBOARD FAIL AstTreeSelect] 闭合态 SPACE 应展开弹层";
                    live.hidePopup();
                    live.dispatchEvent(new KeyEvent(live, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
                    assert live.isPopupVisible() : "[KEYBOARD FAIL AstTreeSelect] 闭合态 ENTER 应展开弹层";
                    live.hidePopup();
                    live.dispatchEvent(new KeyEvent(live, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
                    assert live.isPopupVisible() : "[KEYBOARD FAIL AstTreeSelect] 闭合态 DOWN 应展开弹层";
                    // 开态守卫：SPACE 不再触发二次开/关（onActionPerformed 仅闭合态动作）
                    live.dispatchEvent(new KeyEvent(live, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_SPACE, ' '));
                    assert live.isPopupVisible() : "开态 SPACE 应保持弹层展开（守卫 no-op）";
                    live.dispatchEvent(new KeyEvent(live, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
                    assert live.isPopupVisible() : "开态 DOWN 应保持弹层展开（守卫 no-op）";
                    live.hidePopup();
                    assert !live.isPopupVisible() : "hidePopup 公开口应收起";
                } finally {
                    if (holder[0] != null) { holder[0].dispose(); holder[0] = null; }
                }
            }});
        } catch (Throwable t) { err[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holder[0] != null) { holder[0].dispose(); holder[0] = null; }
            } }); } catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
        }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- ⑥ filterable 过滤行为（匹配 / 不匹配 / 清空恢复；EDT + 真实窗口）----
        final Throwable[] errF = {null};
        final JFrame[] holderF = {null};
        final AstTreeSelect ft = new AstTreeSelect(root);
        ft.setFilterable(true);
        assert ft.isFilterable() : "setFilterable(true) 生效";
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame f = new JFrame("TreeSelect Filter SC");
                    f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                    JPanel p = new JPanel(new BorderLayout());
                    p.add(ft, BorderLayout.NORTH);
                    f.setContentPane(p);
                    f.setSize(340, 260);
                    f.setLocation(-3000, -3000);
                    f.setVisible(true);
                    f.validate();
                    holderF[0] = f;

                    ft.showPopup();
                    assert ft.isPopupShown() : "筛选自检前置：弹层展开";
                    // 弹层顶部应出现 AstInput 搜索框（内容区直接子级）
                    assert hasDirectAstInput(ft.popup.getContent())
                            : "filterable 弹层顶部应有 AstInput 搜索框";
                    // 未输入：视图 = 全量主视图
                    assert ft.currentView() == ft.treeView().getRoot() : "未筛选时应显示主视图";

                    // ⑥a 键入「浦东」：只保留 上海(浦东) 分支——杭州市/徐汇被剪，祖先全展开
                    javax.swing.text.JTextComponent ed = editorOf(ft);
                    ed.setText("浦东");
                    AstTree.TreeNode vr = ft.currentView();
                    assert ft.treeView().getRoot() == vr : "AstTree 根应为筛选副本";
                    assert "华东区".equals(vr.label) : "筛选副本根仍为模型根";
                    assert vr.getChildren().size() == 1 && "上海".equals(vr.getChildren().get(0).label)
                            : "筛选后根下应只剩上海分支, got " + vr.getChildren().size();
                    AstTree.TreeNode fsh = vr.getChildren().get(0);
                    assert fsh.getChildren().size() == 1 && "浦东".equals(fsh.getChildren().get(0).label)
                            : "上海分支下应只剩浦东（徐汇剪除）";
                    assert fsh.isExpanded() : "筛选视图祖先应展开（匹配项可见）";

                    // ⑥b 无匹配：弹层显示「无匹配数据」空态（AstSelect select.no-match 复用键）
                    ed.setText("不存在的关键词");
                    JLabel noMatch = directLabel(ft.popup.getContent(), AstMessages.get("select.no-match"));
                    assert noMatch != null : "无匹配时应显示无匹配数据空态";

                    // ⑥c 清空恢复：回到主视图全量（用户展开状态记在主视图不受影响）
                    ed.setText("");
                    assert ft.currentView() == ft.treeView().getRoot() : "清空筛选应回主视图";
                    assert ft.treeView().getRoot().getChildren().size() == 2 : "主视图全量恢复（上海/杭州）";

                    // ⑥d 筛选中点击匹配节点：选中落在正确的模型实例上 + 弹层自动关 + 筛选复位
                    ed.setText("杭州");
                    AstTree.TreeNode fz = ft.currentView();
                    assert fz.getChildren().size() == 1 : "杭州筛选后仅一分支";
                    AstTree pt2 = ft.treeView();
                    // 行 1 = 杭州市（depth 1），label 区 x=80，行 y 中心 = 2 + 1*26 + 13
                    pt2.dispatchEvent(new MouseEvent(pt2, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 80, 2 + 1 * 26 + 13, 1, false));
                    assert !ft.isPopupShown() : "筛选视图选中后弹层应自动关闭";
                    assert "华东区/杭州市".equals(ft.getSelectedPath())
                            : "筛选视图点击应选中正确节点, got " + ft.getSelectedPath();
                    assert ft.getSelected().label.equals("杭州市") : "选中实例为模型节点";
                    assert ft.currentView() == ft.treeView().getRoot() : "选中后筛选应复位回主视图";
                    ft.hidePopup();
                } finally {
                    if (holderF[0] != null) { holderF[0].dispose(); holderF[0] = null; }
                }
            }});
        } catch (Throwable t) { errF[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holderF[0] != null) { holderF[0].dispose(); holderF[0] = null; }
            } }); } catch (Throwable ignored) { }
        }
        if (errF[0] != null) throw new RuntimeException(errF[0]);

        // ---- ⑥e 弹层高度 / 滚动步幅 / 长树可达 / 筛选框焦点（2026-11-28 用户实测缺陷修复）----
        // 修复前：① 弹层高度只在打开时算一次，原地展开后不长高（出现滚动条、步幅仅 1px），与重新
        // 打开后的全高展示不一致；② JScrollPane 对非 Scrollable 视图取滚动条默认步幅 1px，滚轮一格
        // 只走 3px；③ AstTree 首选高度封顶 12 行，放进滚动面板后第 13 行起永远滚不到；④ 筛选每敲
        // 一键整面板 removeAll，搜索框（焦点宿主的祖先）被摘再挂 → removeNotify → 每字符失焦；
        // ⑤ 可筛选模式打开时的焦点请求落在入场动画期（内容不可见）被拒，从不自动获焦；⑥ 关闭后
        // 筛选词残留；⑦ 筛选框里 ↑↓/Enter 无动作。真实窗口 + 真实按键（postEvent 经焦点管理器路由）。
        final Throwable[] errH = {null};
        final JFrame[] holderH = {null};
        final AstTreeSelect hsel = new AstTreeSelect(root);
        hsel.setFilterable(true);
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame f = new JFrame("TreeSelect Height SC");
                    f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                    JPanel p = new JPanel(new BorderLayout());
                    p.add(hsel, BorderLayout.NORTH);
                    f.setContentPane(p);
                    f.setSize(340, 420);
                    f.setLocation(60, 60);
                    f.setVisible(true);
                    f.validate();
                    holderH[0] = f;
                    hsel.showPopup();
                } catch (Throwable t) { errH[0] = t; }
            }});
            if (errH[0] != null) throw new RuntimeException(errH[0]);
            AwaitUtil.edtAwait(() -> !hsel.popup.isSnapshotAnimating(), 3000, "⑥e 弹层展开动画应结束");
            // ⑤ 可筛选模式打开后搜索框应自动获焦
            AwaitUtil.edtAwait(() -> hsel.searchEditor.isFocusOwner(), 3000, "⑥e 打开后搜索框应获焦");
            final int[] rowH0 = {26};
            final int[] h3 = {0}, p3 = {0};
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                rowH0[0] = hsel.tree.getRowHeight();
                // ① 初始 3 行（根 + 上海 + 杭州市）：滚动面板高 = 树首选高，无滚动条
                h3[0] = hsel.treeScroll.getPreferredSize().height;
                p3[0] = hsel.popup.getHeight();
                assert h3[0] == 3 * rowH0[0] + 4 : "⑥e 初始 3 行高应 = 3×行高 + 4（树首选高含上下留白）, got " + h3[0];
                assert hsel.tree.getPreferredSize().height == h3[0] : "⑥e 树首选高应 = 滚动面板高（未超限高）";
                // ② 滚动步幅 = 行高
                assert hsel.treeScroll.getVerticalScrollBar().getUnitIncrement() == rowH0[0]
                        : "⑥e 滚动步幅应 = 行高, got " + hsel.treeScroll.getVerticalScrollBar().getUnitIncrement();
                // 原地点击「上海」行的展开钮（行 1，depth 1：x = 4 + 20 + 8）
                hsel.tree.dispatchEvent(new MouseEvent(hsel.tree, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 32, 2 + 1 * rowH0[0] + rowH0[0] / 2, 1, false));
            }});
            // ① 展开 2 行后弹层原地长高 2×行高（此前停在 3 行高并出现滚动条）
            AwaitUtil.edtAwait(() -> hsel.treeScroll.getPreferredSize().height == 5 * rowH0[0] + 4, 3000,
                    "⑥e 展开后滚动面板应长到 5 行高（+4 留白）, got " + hsel.treeScroll.getPreferredSize().height);
            AwaitUtil.edtAwait(() -> hsel.popup.getHeight() == p3[0] + 2 * rowH0[0], 3000,
                    "⑥e 展开后弹层应原地长高 2×行高: popup=" + hsel.popup.getHeight() + " expect=" + (p3[0] + 2 * rowH0[0]));
            // ④ 真实键入两个字符：焦点保持在搜索框、两字符都落入
            final javax.swing.text.JTextComponent hed = hsel.searchEditor;
            postKey(hed, KeyEvent.VK_H, 'h');   // 「h」不匹配任何节点文案，仅验焦点链路
            AwaitUtil.edtAwait(() -> hed.getText().length() == 1, 3000, "⑥e 第 1 个字符应落入搜索框, got '" + hed.getText() + "'");
            postKey(hed, KeyEvent.VK_D, 'd');
            AwaitUtil.edtAwait(() -> hed.getText().length() == 2, 3000, "⑥e 第 2 个字符应落入搜索框（不失焦）, got '" + hed.getText() + "'");
            AwaitUtil.edtAwait(() -> hed.isFocusOwner(), 3000, "⑥e 连续键入后搜索框应仍持焦点");
            // ⑥ 关闭即清筛选词与筛选视图
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert !hed.getText().isEmpty() : "⑥e 前置：筛选词非空";
                hsel.hidePopup();
                assert hed.getText().isEmpty() : "⑥e 关闭后筛选词应清空, got '" + hed.getText() + "'";
                assert hsel.currentView() == hsel.treeView().getRoot() : "⑥e 关闭后应回主视图";
            }});
            // ⑦ + ⑤ 重开：搜索框获焦；筛选「杭」后在筛选框里 ↓ ↓ Enter 选中「杭州市」
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { hsel.showPopup(); }});
            AwaitUtil.edtAwait(() -> !hsel.popup.isSnapshotAnimating(), 3000, "⑥e 重开动画应结束");
            AwaitUtil.edtAwait(() -> hed.isFocusOwner(), 3000, "⑥e 重开后搜索框应获焦");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { hed.setText("杭"); }});
            AwaitUtil.edtAwait(() -> hed.isFocusOwner(), 3000, "⑥e 程序筛选后搜索框应仍持焦点");
            postKey(hed, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED);
            AwaitUtil.edtAwait(() -> hsel.tree.getSelectedNode() != null && "华东区".equals(hsel.tree.getSelectedNode().label),
                    3000, "⑥e 筛选框 ↓ 应把树的选中标记移到首行");
            postKey(hed, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED);
            AwaitUtil.edtAwait(() -> hsel.tree.getSelectedNode() != null && "杭州市".equals(hsel.tree.getSelectedNode().label),
                    3000, "⑥e 筛选框 ↓↓ 应把选中标记移到「杭州市」");
            postKey(hed, KeyEvent.VK_ENTER, '\n');
            AwaitUtil.edtAwait(() -> !hsel.isPopupShown(), 3000, "⑥e 筛选框 Enter 应选中并收起");
            assert "华东区/杭州市".equals(hsel.getSelectedPath()) : "⑥e Enter 应选中标记节点, got " + hsel.getSelectedPath();

            // ③ 长树（14 个顶层子节点）：树首选高不封顶，最后一行可滚到；限高 = 10 行 × 行高
            final Node bigRoot = new Node("大根");
            for (int i = 0; i < 14; i++) bigRoot.addChild(new Node("项" + i));
            final AstTreeSelect bt = new AstTreeSelect(bigRoot);
            final JFrame[] holderB = {null};
            final int[] rowH = {26};
            final boolean[] lastReachable = {false};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JFrame f = new JFrame("TreeSelect Big SC");
                        JPanel p = new JPanel(new BorderLayout());
                        p.add(bt, BorderLayout.NORTH);
                        f.setContentPane(p);
                        f.setSize(340, 420);
                        f.setLocation(60, 60);
                        f.setVisible(true);
                        holderB[0] = f;
                        bt.showPopup();
                        rowH[0] = bt.tree.getRowHeight();
                        assert bt.tree.getPreferredSize().height == 15 * rowH[0] + 4
                                : "③ 弹层内树首选高应反映全部 15 行（根行 + 14 子行）, got " + bt.tree.getPreferredSize().height;
                        assert bt.treeScroll.getPreferredSize().height == 10 * rowH[0]
                                : "③ 滚动面板限高应 = 10 行 × 行高, got " + bt.treeScroll.getPreferredSize().height;
                        assert bt.treeScroll.getVerticalScrollBar().getUnitIncrement() == rowH[0]
                                : "③ 滚动步幅应 = 行高";
                        // 档位联动：行高变了步幅跟着变
                        bt.setSize(SIZE_LARGE);
                        int lgRow = bt.tree.getRowHeight();
                        assert lgRow != rowH[0] && bt.treeScroll.getVerticalScrollBar().getUnitIncrement() == lgRow
                                : "③ LARGE 档滚动步幅应随行高: " + bt.treeScroll.getVerticalScrollBar().getUnitIncrement() + " vs " + lgRow;
                        bt.setSize(SIZE_DEFAULT);
                    } catch (Throwable t) { errH[0] = t; }
                }});
                if (errH[0] != null) throw new RuntimeException(errH[0]);
                AwaitUtil.edtAwait(() -> !bt.popup.isSnapshotAnimating(), 3000, "③ 长树弹层动画应结束");
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    // 最后一行（根行 + 14 子行共 15 行，index 14）滚入可视区：可视矩形下缘须覆盖该行
                    Rectangle last = new Rectangle(0, 2 + 14 * rowH[0], 10, rowH[0]);
                    bt.tree.scrollRectToVisible(last);
                }});
                Thread.sleep(80);
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    Rectangle vis = bt.tree.getVisibleRect();
                    lastReachable[0] = vis.y + vis.height >= 2 + 15 * rowH[0];
                    assert lastReachable[0] : "③ 最后一行应可滚到, vis=" + vis + " treeH=" + bt.tree.getHeight();
                }});
            } finally {
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (holderB[0] != null) holderB[0].dispose();
                } }); } catch (Throwable ignored) { }
            }
        } catch (Throwable t) { errH[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holderH[0] != null) { holderH[0].dispose(); holderH[0] = null; }
            } }); } catch (Throwable ignored) { }
        }
        if (errH[0] != null) throw new RuntimeException(errH[0]);

        // setFilterable(false)：关闭筛选并复位视图
        AstTreeSelect uf = new AstTreeSelect(root);
        uf.setFilterable(true);
        uf.setFilterable(false);
        assert !uf.isFilterable() : "setFilterable(false) 生效";
        assert uf.currentView() != null && "华东区".equals(uf.currentView().label) : "关闭筛选视图正常";

        // ---- ⑦ 空树弹层空态 + 尺寸档位 ----
        final Throwable[] errE = {null};
        final JFrame[] holderE = {null};
        final AstTreeSelect et = new AstTreeSelect();
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame f = new JFrame("TreeSelect Empty SC");
                    f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                    JPanel p = new JPanel(new BorderLayout());
                    p.add(et, BorderLayout.NORTH);
                    f.setContentPane(p);
                    f.setSize(340, 220);
                    f.setLocation(-3000, -3000);
                    f.setVisible(true);
                    f.validate();
                    holderE[0] = f;
                    et.showPopup();
                    assert et.isPopupShown() : "空树弹层可展开";
                    JLabel emptyL = directLabel(et.popup.getContent(), AstMessages.get("empty.default"));
                    assert emptyL != null : "空树应显示暂无数据空态";
                    et.hidePopup();
                    // setTree 装载后空态消失
                    et.setTree(root);
                    et.showPopup();
                    assert et.treeView() != null && et.treeView().getRoot() == et.currentView()
                            : "setTree 装载后弹层应显示树";
                    et.hidePopup();
                } finally {
                    if (holderE[0] != null) { holderE[0].dispose(); holderE[0] = null; }
                }
            }});
        } catch (Throwable t) { errE[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holderE[0] != null) { holderE[0].dispose(); holderE[0] = null; }
            } }); } catch (Throwable ignored) { }
        }
        if (errE[0] != null) throw new RuntimeException(errE[0]);

        // 尺寸档位：触发框高度 40/32/28 单调 + 越界 IAE
        AstTreeSelect sz = new AstTreeSelect(root);
        int hDef = sz.getPreferredSize().height;
        sz.setSize(AstTreeSelect.SIZE_LARGE);
        int hL = sz.getPreferredSize().height;
        sz.setSize(AstTreeSelect.SIZE_SMALL);
        int hS = sz.getPreferredSize().height;
        assert hL > hDef && hDef > hS
                : "档位高度应单调 L>D>S, got " + hL + "/" + hDef + "/" + hS;
        assert hL == 40 && hDef == 32 && hS == 28
                : "档位高度应为 40/32/28, got " + hL + "/" + hDef + "/" + hS;
        threw = false;
        try { sz.setSize(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "非法档位应抛 IAE";

        // ---- ⑧ 键盘可达性 + a11y + 对比度 ----
        assertKeyboardAccessible(this, "AstTreeSelect");
        AstTreeSelect a11y = new AstTreeSelect(root);
        assert AstMessages.get("cascader.placeholder").equals(a11y.getAccessibleContext().getAccessibleName())
                : "未选态 AccessibleName 应为占位, got " + a11y.getAccessibleContext().getAccessibleName();
        a11y.setSelectedPath("华东区/上海/浦东");
        assert "华东区/上海/浦东".equals(a11y.getAccessibleContext().getAccessibleName())
                : "选中后 AccessibleName 应为路径, got " + a11y.getAccessibleContext().getAccessibleName();
        assert "请选择".equals(a11y.getPlaceholder()) : "默认占位应为「请选择」";
        a11y.setPlaceholder("请选择部门");
        a11y.clearSelection();
        assert "请选择部门".equals(a11y.displayText()) : "setPlaceholder 生效（未选态显示新占位）";
        assert "请选择部门".equals(a11y.getAccessibleContext().getAccessibleName())
                : "占位符联动 AccessibleName";

        // 对比度：触发框路径文字 on fillBlank / disabled fillBase（占位符提示文字豁免）；双主题
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(theme().getTextRegular(), theme().getFillBlank(),
                        tn + " AstTreeSelect 触发框路径文字 on fillBlank");
                // Wave3 ⑥ N1：默认描边（controlBorder token，1.4.11 ≥3:1）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstTreeSelect 默认描边 on fillBlank (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "对比度矩阵后主题现场应恢复";

        // ---- A5：监听器多播（selectionListener；样板同 AstInputNumber）----
        // 触发走用户路径：弹层内树节点合成点击（⑤c 同款几何与入口——setNodeClickListener → applySelection → fire）
        {
            Node a5root = new Node("华东区");
            a5root.addChild(new Node("上海"));
            a5root.addChild(new Node("杭州市"));
            final AstTreeSelect a5ts = new AstTreeSelect(a5root);
            final AstTree a5pt = a5ts.treeView();
            assert a5pt != null : "A5 前提：弹层内树已随 setTree 创建";
            final int a5ySh = 2 + 1 * 26 + 13;   // 行 1 = 上海（depth 1）
            final int a5yHz = 2 + 2 * 26 + 13;   // 行 2 = 杭州市（depth 1）
            final java.util.List<String> a5order = new java.util.ArrayList<String>();
            java.util.function.Consumer<String> a5l1 = p -> a5order.add("一:" + p);
            java.util.function.Consumer<String> a5l2 = p -> a5order.add("二:" + p);
            final Throwable[] a5Err = {null};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    a5ts.addSelectionListener(a5l1);
                    a5ts.addSelectionListener(a5l2);
                    // ① 双监听按注册序都触发（路径实际变化：未选 → 杭州市）
                    a5pt.dispatchEvent(new MouseEvent(a5pt, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 80, a5yHz, 1, false));
                    assert a5order.equals(java.util.Arrays.asList("一:华东区/杭州市", "二:华东区/杭州市"))
                            : "① 双监听注册序: " + a5order;
                    // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果（路径变化：杭州市 → 上海）
                    a5order.clear();
                    a5ts.removeSelectionListener(a5l1);
                    a5ts.removeSelectionListener(a5l1);
                    a5ts.removeSelectionListener(null);
                    a5ts.removeSelectionListener(p -> {});
                    a5pt.dispatchEvent(new MouseEvent(a5pt, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 80, a5ySh, 1, false));
                    assert a5order.equals(java.util.Arrays.asList("二:华东区/上海"))
                            : "③ remove 幂等后仅 l2: " + a5order;
                    // ④ add(null) IAE
                    boolean a5Threw = false;
                    try { a5ts.addSelectionListener(null); } catch (IllegalArgumentException e) { a5Threw = true; }
                    assert a5Threw : "④ addSelectionListener(null) 应抛 IAE";
                    // ⑤ 旧 setter 回归：legacy 槽先/多播后（null IAE 已于文首断言；路径变化：上海 → 杭州市）
                    a5order.clear();
                    a5ts.setSelectionListener(p -> a5order.add("旧:" + p));
                    a5pt.dispatchEvent(new MouseEvent(a5pt, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 80, a5yHz, 1, false));
                    assert a5order.equals(java.util.Arrays.asList("旧:华东区/杭州市", "二:华东区/杭州市"))
                            : "⑤ legacy 先/多播后: " + a5order;
                    // ⑤b 同值守卫回归（原体行为）：再点同一节点（杭州市）不触发任何监听
                    a5order.clear();
                    a5pt.dispatchEvent(new MouseEvent(a5pt, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 80, a5yHz, 1, false));
                    assert a5order.isEmpty() : "⑤b 同值重设不应触发（原体行为）: " + a5order;
                } catch (Throwable t) { a5Err[0] = t; }
            }}); } catch (Throwable t) { a5Err[0] = t; }
            if (a5Err[0] != null) throw new RuntimeException(a5Err[0]);
        }

        // ==================== W12-T4：多选 + 节点禁用 + 可选谓词 ====================
        {
            // 专用树（引用齐全）：M根 > 甲 / 乙 / 丙 / 禁
            Node mRoot = new Node("M根");
            Node mA = new Node("甲");
            Node mB = new Node("乙");
            Node mC = new Node("丙");
            Node mDis = new Node("禁");
            mRoot.addChild(mA);
            mRoot.addChild(mB);
            mRoot.addChild(mC);
            mRoot.addChild(mDis);

            // ---- ① 存储面：默认单选 / setMultiple 回读 / 单值写口收敛 ----
            AstTreeSelect mt = new AstTreeSelect(mRoot);
            assert !mt.isMultiple() : "默认应为单选（构造默认零破坏）";
            assert mt.getSelectedNodes().isEmpty() : "未选时 getSelectedNodes 空集合";
            assert mt.getSelected() == null : "单选收敛形态：未选 getSelected null";
            mt.setMultiple(true);
            assert mt.isMultiple() : "setMultiple(true) 回读";

            // ---- ② 回调带集合：setSelectedNodes 一次写点一次集合快照 ----
            final List<List<Node>> nodeFired = new ArrayList<List<Node>>();
            java.util.function.Consumer<List<Node>> nListener = new java.util.function.Consumer<List<Node>>() {
                public void accept(List<Node> l) { nodeFired.add(new ArrayList<Node>(l)); }
            };
            mt.addNodesSelectionListener(nListener);
            mt.setSelectedNodes(java.util.Arrays.asList(mA, mB));
            List<Node> got = mt.getSelectedNodes();
            assert got.size() == 2 && got.get(0) == mA && got.get(1) == mB
                    : "setSelectedNodes → getSelectedNodes 等值往返（身份相等）, got " + got;
            assert nodeFired.size() == 1 && nodeFired.get(0).size() == 2
                    && nodeFired.get(0).get(0) == mA && nodeFired.get(0).get(1) == mB
                    : "多选回调应带选中集合快照, got " + nodeFired;

            // ---- ③ 渲染面：触发器多标签（AstTag 组件 + 可关闭 + tooltip/formValue 同源）----
            List<AstTag> mTags = mt.tags();
            assert mTags.size() == 2 : "多选触发器应渲染 2 个标签, got " + mTags.size();
            assert "甲".equals(mTags.get(0).getText()) && "乙".equals(mTags.get(1).getText())
                    : "标签文案按已选序, got " + mTags.get(0).getText() + "/" + mTags.get(1).getText();
            String mTip = mt.getToolTipText();
            assert mTip != null && mTip.contains("甲") && mTip.contains("乙")
                    : "多选 tooltip 应含全部已选 label, got " + mTip;
            assert "M根/甲,M根/乙".equals(mt.getFormValue())
                    : "多选表单值 = 逗号连接路径, got " + mt.getFormValue();
            assert mt.getSelected() == mA : "多选下 getSelected = 首个选中（收敛读口）";
            assert "已选 2 项".equals(mt.getAccessibleContext().getAccessibleName())
                    : "多选 AccessibleName = 已选概要, got " + mt.getAccessibleContext().getAccessibleName();

            // ---- ③b 叶子悬停接力（2026-11-28）：多选触发框的悬停清空 × 必须能出现 ----
            // 多选时标签面板铺满触发框、叶子永远是它（或标签 ×）——JDK 只把 enter/exit 发给最深叶子、
            // 不发给祖先，监听只挂在本组件上时 hovering 恒 false、清空 × 从不淡入。按真实派发语义
            //（tagsPanel ENTERED、本组件零事件）验证 hovering 置位、clear 进度到 1；tagsPanel EXITED
            // 且无后继进入回落为 0。
            org.swelement.core.Animator.setAnimationsEnabled(false);   // 直接落终值：断言确定性
            try {
                long ht = System.currentTimeMillis();
                assert !mt.hovering && mt.anim.getProgress("clear") == 0f : "未悬停时 clear 应为 0";
                mt.tagsPanel.dispatchEvent(new java.awt.event.MouseEvent(mt.tagsPanel,
                        java.awt.event.MouseEvent.MOUSE_ENTERED, ht, 0, 5, 5, 0, false));
                assert mt.hovering && mt.anim.getProgress("clear") > 0.99f
                        : "光标进入多选标签面板应保持悬停并淡入清空 ×, hovering=" + mt.hovering
                          + " clear=" + mt.anim.getProgress("clear");
                mt.tagsPanel.dispatchEvent(new java.awt.event.MouseEvent(mt.tagsPanel,
                        java.awt.event.MouseEvent.MOUSE_EXITED, ht, 0, 5, 5, 0, false));
                assert !mt.hovering && mt.anim.getProgress("clear") < 0.01f
                        : "离开触发框后清空 × 应淡出, clear=" + mt.anim.getProgress("clear");
            } finally { org.swelement.core.Animator.setAnimationsEnabled(true); }

            // ---- ④ 单值写口在多选下 = 并入（幂等）；同集合重设不触发 ----
            mt.setSelected(mC);
            assert mt.getSelectedNodes().size() == 3 : "多选下 setSelected 应并入, got " + mt.getSelectedNodes();
            int firedMark = nodeFired.size();
            mt.setSelected(mC);
            assert mt.getSelectedNodes().size() == 3 && nodeFired.size() == firedMark
                    : "重复并入幂等且不触发";
            mt.setSelectedNodes(java.util.Arrays.asList(mA, mB));
            assert mt.getSelectedNodes().size() == 2 && nodeFired.size() == firedMark + 1
                    : "setSelectedNodes 替换语义（多余项移除）+ 差异才触发";

            // ---- ⑤ 真窗块：弹层树点击翻转（多选不收起）+ 禁用不可选不高亮 ----
            final Throwable[] mErr = {null};
            final JFrame[] mHolder = {null};
            final AstTreeSelect live5 = new AstTreeSelect(mRoot);
            live5.setMultiple(true);
            live5.setSelectedNodes(java.util.Arrays.asList(mA, mB));
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JFrame f = new JFrame("TreeSelect Multi SC");
                        f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                        JPanel p = new JPanel(new BorderLayout());
                        p.add(live5, BorderLayout.NORTH);
                        f.setContentPane(p);
                        f.setSize(340, 240);
                        f.setLocation(-3000, -3000);
                        f.setVisible(true);
                        f.validate();
                        mHolder[0] = f;

                        live5.showPopup();
                        assert live5.isPopupShown() : "多选弹层展开";
                        // AstTag × 关闭钮在入窗口（addNotify）时创建——真窗内补结构钉
                        List<AstTag> liveTags = live5.tags();
                        assert liveTags.size() == 2 && liveTags.get(0).getComponentCount() == 1
                                && liveTags.get(0).getComponent(0) instanceof AstCloseButton
                                : "多选标签应为可关闭 AstTag（含 AstCloseButton, 入窗口后）";
                        AstTree pt5 = live5.treeView();
                        // 行 1 = 甲 / 行 2 = 乙（depth 1，label 区 x=80，行 y 中心 = 2 + i*26 + 13）
                        pt5.dispatchEvent(new MouseEvent(pt5, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 80, 2 + 1 * 26 + 13, 1, false));
                        assert live5.isPopupShown() : "多选点击已选项后弹层应保持打开";
                        assert live5.getSelectedNodes().size() == 1
                                : "点击已选节点应翻转移除（乙保留）, got " + live5.getSelectedNodes();
                        assert live5.tags().size() == 1 : "移除后触发器应只剩 1 个标签";
                        pt5.dispatchEvent(new MouseEvent(pt5, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 80, 2 + 1 * 26 + 13, 1, false));
                        assert live5.getSelectedNodes().size() == 2
                                : "再次点击应翻转加回（甲）, got " + live5.getSelectedNodes();
                        live5.hidePopup();

                        // 禁用钉：disabled 节点点击不可选 + 树行不残留选中标记（不高亮）
                        mDis.setDisabled(true);
                        assert mDis.isDisabled() : "Node.setDisabled 回读（Cascader Option.setDisabled 先例）";
                        live5.showPopup();
                        AstTree pt6 = live5.treeView();
                        pt6.dispatchEvent(new MouseEvent(pt6, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 80, 2 + 4 * 26 + 13, 1, false));
                        assert live5.getSelectedNodes().size() == 2
                                : "禁用节点点击不得改选, got " + live5.getSelectedNodes();
                        AstTree.TreeNode disView = live5.masterByNode.get(mDis);
                        assert disView != null && !disView.isSelected()
                                : "禁用行不得残留选中标记（AstTree 瞬时标记应被同步清除）";
                        live5.hidePopup();
                    } finally {
                        if (mHolder[0] != null) { mHolder[0].dispose(); mHolder[0] = null; }
                    }
                }});
            } catch (Throwable t) { mErr[0] = t; }
            finally {
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (mHolder[0] != null) { mHolder[0].dispose(); mHolder[0] = null; }
                } }); } catch (Throwable ignored) { }
            }
            if (mErr[0] != null) throw new RuntimeException(mErr[0]);

            // ---- ⑥ 禁用节点程序路径拒绝 + 已选中不回退（DatePicker A2 同口径）----
            AstTreeSelect pd = new AstTreeSelect(mRoot);
            mDis.setDisabled(true);
            pd.setSelected(mDis);
            assert pd.getSelected() == null : "禁用节点 setSelected 应拒绝";
            pd.setSelectedPath("M根/禁");
            assert pd.getSelected() == null : "禁用节点 setSelectedPath 应拒绝";
            pd.setSelected(mA);
            mDis.setDisabled(false);
            mDis.setDisabled(true);
            assert pd.getSelected() == mA : "禁用变更不回退既有选中（DatePicker A2 已设禁用值不回退同口径）";
            // setTree 重载后：禁用选中节点随「实例仍在树中保留」口径保留
            pd.setTree(mRoot);
            assert pd.getSelected() == mA : "setTree 后选中实例保留（禁用与否不影响保留）";

            // ---- ⑦ setNodeSelectable 谓词：拒≠的节点不可选（单点收口；剔除钉在多选下验——
            //      单选集合收敛「至多保留首个」语义另钉）----
            AstTreeSelect ps = new AstTreeSelect(mRoot);
            ps.setMultiple(true);
            ps.setNodeSelectable(new java.util.function.Predicate<Node>() {
                public boolean test(Node n) { return n != mB; }
            });
            ps.setSelected(mB);
            assert ps.getSelected() == null : "谓词拒≠的节点 setSelected 应拒绝";
            ps.setSelectedPath("M根/乙");
            assert ps.getSelected() == null : "谓词拒≠的节点 setSelectedPath 应拒绝";
            ps.setSelectedNodes(java.util.Arrays.asList(mA, mB, mC));
            List<Node> pGot = ps.getSelectedNodes();
            assert pGot.size() == 2 && pGot.get(0) == mA && pGot.get(1) == mC
                    : "setSelectedNodes 应剔除谓词拒≠项, got " + pGot;
            ps.setSelected(mA);
            assert ps.getSelected() == mA && ps.getSelectedNodes().size() == 2 : "谓词通过项并入可选";
            ps.setNodeSelectable(null);
            ps.setSelected(mB);
            assert ps.getSelectedNodes().size() == 3 : "清除谓词（null）恢复全可选";
            // 单选集合收敛：setSelectedNodes 多元素 → 至多保留首个（javadoc 写死）
            AstTreeSelect p2 = new AstTreeSelect(mRoot);
            p2.setSelectedNodes(java.util.Arrays.asList(mA, mB, mC));
            assert p2.getSelectedNodes().size() == 1 && p2.getSelectedNodes().get(0) == mA
                    : "单选模式 setSelectedNodes 至多保留首个";

            // ---- ⑧ clearSelection 双模式 + setMultiple 往返（最小破坏：保首个）----
            AstTreeSelect cm = new AstTreeSelect(mRoot);
            cm.setMultiple(true);
            cm.setSelectedNodes(java.util.Arrays.asList(mA, mB, mC));
            cm.clearSelection();
            assert cm.getSelectedNodes().isEmpty() && cm.getSelected() == null
                    : "多选 clearSelection 清空集合";
            assert cm.getFormValue().isEmpty() : "多选清空后表单值空";
            cm.setSelectedNodes(java.util.Arrays.asList(mA, mB));
            cm.setMultiple(false);
            assert !cm.isMultiple() && cm.getSelectedNodes().size() == 1 && cm.getSelectedNodes().get(0) == mA
                    : "多→单保留首个（最小破坏）";
            cm.setMultiple(true);
            assert cm.getSelectedNodes().size() == 1 && cm.getSelectedNodes().get(0) == mA
                    : "单→多保留原选中";
            cm.setMultiple(false);
            final List<String> singleFired = new ArrayList<String>();
            cm.setSelectionListener(new Consumer<String>() {
                public void accept(String p) { singleFired.add(p); }
            });
            cm.setSelected(mB);
            assert singleFired.size() == 1 && "M根/乙".equals(singleFired.get(0))
                    : "切回单选后路径回调恢复（单选回调零变化）";

            // ---- ⑨ 多选表单回填：逗号分段解析 + 全不匹配清空 ----
            AstTreeSelect fm = new AstTreeSelect(mRoot);
            fm.setMultiple(true);
            fm.setFormValue("M根/甲,M根/丙");
            List<Node> fGot = fm.getSelectedNodes();
            assert fGot.size() == 2 && fGot.get(0) == mA && fGot.get(1) == mC
                    : "多选 setFormValue 逗号分段回填, got " + fGot;
            assert "M根/甲,M根/丙".equals(fm.getFormValue()) : "多选表单值往返";
            fm.setFormValue("M根/不存在");
            assert fm.getSelectedNodes().isEmpty() : "全段不匹配应清空（单选口径集合版）";
            fm.setFormValue(null);
            assert fm.getSelectedNodes().isEmpty() : "setFormValue(null) 清空（原口径）";

            // ---- ⑩ 修复轮 1：单选弹层点击禁用节点——瞬时标记清除 + 弹层保持（无跨会话残留）----
            mDis.setDisabled(true);
            final AstTreeSelect sr = new AstTreeSelect(mRoot);
            sr.setSelected(mA);
            final Throwable[] srErr = {null};
            final JFrame[] srHolder = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JFrame f = new JFrame("TreeSelect SingleReject SC");
                        f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                        JPanel p = new JPanel(new BorderLayout());
                        p.add(sr, BorderLayout.NORTH);
                        f.setContentPane(p);
                        f.setSize(340, 240);
                        f.setLocation(-3000, -3000);
                        f.setVisible(true);
                        f.validate();
                        srHolder[0] = f;
                        sr.showPopup();
                        assert sr.isPopupShown() : "前置：单选弹层展开";
                        AstTree pt7 = sr.treeView();
                        // 行 4 = 禁（depth 1，label 区 x=80）
                        pt7.dispatchEvent(new MouseEvent(pt7, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 80, 2 + 4 * 26 + 13, 1, false));
                        assert sr.getSelected() == mA : "单选点击禁用节点不得改选";
                        AstTree.TreeNode srDis = sr.masterByNode.get(mDis);
                        assert srDis != null && !srDis.isSelected()
                                : "单选拒绝路径应清除 AstTree 瞬时选中标记（不残留高亮）";
                        assert sr.isPopupShown() : "单选禁用点击弹层保持（无动作语义，与多选一致）";
                        // 重开弹层无残留（评审指出既有禁用钉只打在多选实例——本钉补单选面）
                        sr.hidePopup();
                        sr.showPopup();
                        assert sr.masterByNode.get(mDis).isSelected() == false : "重开弹层禁用行无残留高亮";
                        assert sr.getSelected() == mA : "重开后选中不变";
                        sr.hidePopup();
                    } finally {
                        if (srHolder[0] != null) { srHolder[0].dispose(); srHolder[0] = null; }
                    }
                }});
            } catch (Throwable t) { srErr[0] = t; }
            finally {
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (srHolder[0] != null) { srHolder[0].dispose(); srHolder[0] = null; }
                } }); } catch (Throwable ignored) { }
            }
            if (srErr[0] != null) throw new RuntimeException(srErr[0]);

            // ---- ⑪ 修复轮 1 Minor：单选同值守卫 = 路径串判等（重名兄弟切换同串不触发）----
            Node dupRoot = new Node("D根");
            Node dupA = new Node("同名");
            Node dupB = new Node("同名");
            dupRoot.addChild(dupA);
            dupRoot.addChild(dupB);
            AstTreeSelect dup = new AstTreeSelect(dupRoot);
            dup.setSelected(dupA);
            final List<String> dupFired = new ArrayList<String>();
            dup.setSelectionListener(new Consumer<String>() {
                public void accept(String p) { dupFired.add(p); }
            });
            dup.setSelected(dupB);
            assert dup.getSelected() == dupB : "前提：重名兄弟切换身份确实变化";
            assert dupFired.isEmpty() : "重名兄弟切换路径串相等不应触发（原体判等口径）, got " + dupFired;
        }

        // ==================== 2026-11-27 用户实测缺陷修复：不可选行的可见提示 + 多选标签溢出不越界 ====================
        {
            Node fxRoot = new Node("华东区");
            Node fxSh = new Node("上海");
            Node fxPd = new Node("浦东");
            Node fxXh = new Node("徐汇");
            Node fxHz = new Node("杭州");
            Node fxNj = new Node("南京");
            Node fxSz = new Node("苏州");
            Node fxWx = new Node("无锡");
            fxXh.setDisabled(true);
            fxSh.addChild(fxPd);
            fxSh.addChild(fxXh);
            fxRoot.addChild(fxSh);
            fxRoot.addChild(fxHz);
            fxRoot.addChild(fxNj);
            fxRoot.addChild(fxSz);
            fxRoot.addChild(fxWx);

            // ---- ⓵ 不可选节点（disabled / 可选谓词拒）在弹层树里是行级禁用行 ----
            // 修复前模型→视图转换不传禁用态：徐汇/根节点在弹层里与普通行无异（常规墨色、照常 hover
            // 变底色），只在点击监听里被事后拒绝——用户看不出哪项不可选。
            AstTreeSelect fd = new AstTreeSelect(fxRoot);
            fd.setMultiple(true);
            fd.setNodeSelectable(new java.util.function.Predicate<Node>() {
                public boolean test(Node n) { return n != fxRoot; }   // 根节点经可选谓词拒绝
            });
            AstTree ftree = fd.treeView();
            assert ftree != null && ftree.isRowDisabled(fd.masterByNode.get(fxXh)) : "disabled 节点应为行级禁用行";
            assert ftree.isRowDisabled(fd.masterByNode.get(fxRoot)) : "可选谓词拒绝的节点应为行级禁用行";
            assert !ftree.isRowDisabled(fd.masterByNode.get(fxPd)) && !ftree.isRowDisabled(fd.masterByNode.get(fxWx))
                    : "可选节点不应被标记为禁用行";
            // 动态求值：谓词与 disabled 标志的运行时变更即时反映（非转换期快照）
            fd.setNodeSelectable(null);
            assert !ftree.isRowDisabled(fd.masterByNode.get(fxRoot)) && ftree.isRowDisabled(fd.masterByNode.get(fxXh))
                    : "清除谓词后仅 disabled 节点保持禁用行";
            fxHz.setDisabled(true);
            assert ftree.isRowDisabled(fd.masterByNode.get(fxHz)) : "运行时 setDisabled(true) 应即时反映为禁用行";
            fxHz.setDisabled(false);
            assert !ftree.isRowDisabled(fd.masterByNode.get(fxHz)) : "运行时 setDisabled(false) 应即时解除";

            // ---- ⓶ 多选标签溢出不越界：尾部收成「+N」 ----
            // 修复前标签单行布局完全不看可用宽：放不下的标签一直铺到组件最外缘、画在右边框线上
            //（最右标签突破输入框右侧）。契约：任意可见标签右缘 ≤ 内容区右界（组件宽 − 右内边距，
            // 即让开右边框与 caret）；放不下的尾部收成「+N」（N = 隐藏标签数）；完整名单仍在 tooltip；
            // 宽度足够时全部可见、无 +N。
            AstTreeSelect fo = new AstTreeSelect(fxRoot);
            fo.setMultiple(true);
            fo.setSelectedNodes(java.util.Arrays.asList(fxPd, fxXh, fxHz, fxNj, fxSz, fxWx));   // 徐汇禁用 → 被剔除
            assert fo.tags().size() == 5 : "前提：5 个可选节点入选（禁用的徐汇被剔除）, got " + fo.tags().size();
            Dimension foPref = fo.getPreferredSize();
            fo.setSize(200, foPref.height);      // 窄触发框：放不下全部标签（有露出、有折叠）
            fo.doLayout();
            fo.tagsPanel.doLayout();
            Insets fin = fo.tagsPanel.getInsets();
            int rightBound = fo.tagsPanel.getWidth() - fin.right;
            int shown = 0, hidden = 0;
            for (AstTag t : fo.tags()) {
                if (t.isVisible()) {
                    shown++;
                    assert t.getX() >= fin.left && t.getX() + t.getWidth() <= rightBound
                            : "可见标签不得越出内容区（边框/caret 之前）: '" + t.getText() + "' x=" + t.getX()
                              + " right=" + (t.getX() + t.getWidth()) + " bound=" + rightBound;
                } else {
                    hidden++;
                }
            }
            assert hidden > 0 && shown < 5 : "窄触发框下放不下的标签应收起, shown=" + shown;
            AstTag more = fo.moreTag();
            assert more.isVisible() && more.getX() + more.getWidth() <= rightBound
                    : "+N 折叠标签应可见且不越界: visible=" + more.isVisible();
            assert more.getText().equals(AstMessages.getFmt("select.moreTags", Integer.valueOf(hidden)))
                    : "+N 的 N 应等于隐藏标签数: text=" + more.getText() + " hidden=" + hidden;
            String foTip = String.valueOf(fo.getToolTipText());
            for (AstTag t : fo.tags()) assert foTip.contains(t.getText()) : "tooltip 应仍含全部已选: " + foTip;
            // 宽度足够（按标签实际首选宽累加——离屏未入窗时关闭钮尚未创建，组件首选宽会低估）：
            // 全部可见、无 +N
            int needW = fin.left + fin.right + TAG_GAP * (fo.tags().size() - 1);
            for (AstTag t : fo.tags()) needW += t.getPreferredSize().width;
            fo.setSize(needW + 40, foPref.height);
            fo.doLayout();
            fo.tagsPanel.doLayout();
            for (AstTag t : fo.tags()) assert t.isVisible() : "宽度足够时标签应全部可见: " + t.getText();
            assert !fo.moreTag().isVisible() : "无溢出时不应出现 +N";
        }

        System.out.println("AstTreeSelect self-check OK");
    }

    /** 取筛选搜索框内层文本组件（自检探针）。 */
    private static javax.swing.text.JTextComponent editorOf(AstTreeSelect ts) {
        for (Component c : ts.popup.getContent().getComponents()) {
            if (c instanceof AstInput) return findEditor((Container) c);
        }
        return null;
    }

    /**
     * 自检入口：空树组件上执行 selfCheck。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstTreeSelect().selfCheck();
    }
}
