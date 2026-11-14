package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstInteractiveComponent;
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
 * }</pre>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>继承 {@link AstInteractiveComponent}，实现 FormValueProvider/FormInvalidMarker 表单接口
 *       （getFormValue = getSelectedPath，setFormValue = setSelectedPath）</li>
 *   <li>触发框 AstSelect 同款输入框外观：fillBlank 底 + borderBase 圆角边框（展开时 2px 焦点
 *       描边）+ 右侧旋转 caret + 占位符 textPlaceholder 色；hover 且有选中时手绘 × 淡入，点击清空</li>
 *   <li>弹层 {@link AnimatedPopup}：与触发框同宽，高度按树 preferred 高（限高 10 行×档位行高 超出滚动）；
 *       选中节点 / Esc / 点击弹层外部自动关闭（Esc 与外部点击由 AnimatedPopup 全局通道处理）</li>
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
    /** 选中模型节点（null = 未选）。 */
    private Node selected;
    /** 当前筛选文本（trim 后；空 = 未筛选）。 */
    private String filterText = "";

    private boolean filterable = false;
    /** 占位符（i18n：未另造键，复用 cascader.placeholder「请选择」——AstSelect 同口径）。 */
    private String placeholder = AstMessages.get("cascader.placeholder");
    /** 选择变化监听器（路径口径，与 AstCascader.setSelectionListener 同形）。 */
    private Consumer<String> selectionListener;
    /** A5：选择变化多播监听（弱引用——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。 */
    private final org.swelement.core.WeakListenerList<java.util.function.Consumer<String>> selectionListeners =
            new org.swelement.core.WeakListenerList<java.util.function.Consumer<String>>();

    private boolean popupShown;
    private boolean invalid;
    private boolean hovering;

    /** 弹层（Esc / 外部点击关闭由 AnimatedPopup 全局通道 + dismissListener 收口）。 */
    private final AnimatedPopup popup = new AnimatedPopup();
    /** 弹层内树（setTree 首次落地时创建，之后换根复用）。 */
    private AstTree tree;
    /** 树滚动面板（限高 300，超出滚动）。 */
    private final JScrollPane treeScroll = new JScrollPane();
    /** 筛选搜索框（setFilterable(true) 时创建，弹层顶部）。 */
    private AstInput searchField;
    /** 搜索框内层文本组件（document 监听挂接点，AstAutoComplete.findEditor 同法）。 */
    private JTextComponent searchEditor;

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
                hovering = true;
                updateClear();
            }
            /**
             * hover 退出：撤 hovering 并刷新清空 × 显隐。
             *
             * @param e 鼠标事件（未使用）
             */
            public void mouseExited(MouseEvent e) {
                hovering = false;
                updateClear();
            }
        });
        // 统一按下处理：命中 × 清空，否则展开/收起弹层（AstSelect handlePress 同款）
        addMouseListener(new MouseAdapter() {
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
        });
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
        setTree(root);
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
        masterRoot = convert(root, masterByNode);
        // 选中闭环：实例仍在树中则保留（并同步视图选中标记），否则清空
        if (selected != null && masterByNode.get(selected) == null) selected = null;
        filterText = "";
        if (searchEditor != null) setSearchTextProgrammatic("");
        if (tree == null) {
            refreshView();
            tree = new AstTree(viewRoot != null ? viewRoot : masterRoot);
            tree.setCheckable(false);   // 单选模式（spec：节点选中→关闭弹层）
            tree.setSize(tier);
            tree.setNodeClickListener(tn -> {
                Node n = (tn.userObject instanceof Node) ? (Node) tn.userObject : null;
                if (n == null) return;
                applySelection(n);
                resetFilter();      // 选中即收起，筛选词不残留到下次打开
                hidePopup();
            });
        } else {
            refreshView();   // 内部 tree.setRoot（master 或筛选副本）
        }
        syncMasterSelection();
        updateDisplay();
        if (popupShown) {
            rebuildPopupLayout();
            popup.relayout();
        }
    }

    /**
     * @return 选中节点（用户模型 Node 实例）；未选时为 null
     */
    public Node getSelected() { return selected; }

    /**
     * @return 选中路径（"根/父/子" 格式，"/" 分隔，含根节点）；未选时为 ""
     */
    public String getSelectedPath() {
        return selected == null ? "" : pathOf(selected);
    }

    /**
     * 按路径设置选中（"/" 分隔，自根逐级按 label 匹配，如 "华东区/上海/浦东"）。
     * <p>路径为空串 → 清空；任一段不匹配 → 清空（不做部分选中）。</p>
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
     * 清空选中（触发框回到占位文案；表单值回到 ""）。
     */
        /** 按节点实例设置选中（身份写入口——不依赖 label 路径，label 含 "/" 时安全）。null 清空。 */
    public void setSelected(Node node) {
        if (node == null) { clearSelection(); return; }
        applySelection(node);
    }

    /** 按路径清空选中。 */
public void clearSelection() {
        applySelection(null);
    }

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
     * @return 表单值 = {@link #getSelectedPath()}（未选为 ""）
     */
    @Override public String getFormValue() { return getSelectedPath(); }

    /**
     * 表单回填 = {@link #setSelectedPath(String)}；null 视为清空（AstSelect 同口径）。
     *
     * @param v 表单值
     */
    @Override public void setFormValue(String v) { setSelectedPath(v == null ? "" : v); }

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
        if (tree != null) tree.setSize(t);
        if (searchField != null) searchField.setSize(t);
        revalidate();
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
        updateClear();
    }

    // ==================== 选中同步 ====================

    /**
     * 统一选中写点：更新 selected、同步主视图选中标记、刷新触发框、
     * 路径实际变化时通知监听器（同值重设不触发）。
     *
     * @param n 新选中节点（null = 清空）
     */
    private void applySelection(Node n) {
        String oldPath = getSelectedPath();
        selected = n;
        syncMasterSelection();
        updateDisplay();
        String newPath = getSelectedPath();
        if (!oldPath.equals(newPath)) {
            if (selectionListener != null) selectionListener.accept(newPath);                                      // legacy 槽先（原体）
            for (java.util.function.Consumer<String> l : selectionListeners.snapshot()) l.accept(newPath);   // A5 多播
        }
    }

    /** 主视图选中标记同步：全清后置当前（视图标记只落在 master 节点上，筛选副本重建时另行标记）。 */
    private void syncMasterSelection() {
        if (masterRoot == null) return;
        clearSelectedRecursive(masterRoot);
        if (selected != null) {
            AstTree.TreeNode m = masterByNode.get(selected);
            if (m != null) m.setSelected(true);
        }
        if (tree != null) tree.repaint();
    }

    /** 递归清除节点及后代的选中标记。 */
    private static void clearSelectedRecursive(AstTree.TreeNode n) {
        n.setSelected(false);
        for (AstTree.TreeNode c : n.getChildren()) clearSelectedRecursive(c);
    }

    /** Node → TreeNode 转换（视图节点 userObject 回挂 Node 实例，选中/点击回溯用）。 */
    private AstTree.TreeNode convert(Node n, Map<Node, AstTree.TreeNode> registry) {
        AstTree.TreeNode tn = new AstTree.TreeNode(n.label);
        tn.userObject = n;
        registry.put(n, tn);
        for (Node c : n.children) tn.addChild(convert(c, registry));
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

    /** 筛选副本上标记当前选中（userObject 实例比对）。 */
    private void markSelectedInView(AstTree.TreeNode n) {
        if (selected != null && n.userObject == selected) n.setSelected(true);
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
        popup.show(this, 0, getHeight());
        popupShown = true;
        anim.goTo("arrow", 1f);
        if (filterable && searchEditor != null) searchEditor.requestFocusInWindow();
        repaint();
    }

    /**
     * 收起弹层（公开口，W11-T2 键盘可达性；淡出）并复位箭头。
     */
    public void hidePopup() {
        if (!popupShown) return;
        popupShown = false;
        popup.setVisible(false);
        anim.goTo("arrow", 0f);
        repaint();
    }

    /**
     * 弹层关闭收口（Esc / 点击外部路径，AnimatedPopup 全局通道回调）：
     * 复位 popupShown 与箭头。幂等（重复调用安全）。
     */
    private void onPopupDismissed() {
        if (!popupShown) return;
        popupShown = false;
        anim.goTo("arrow", 0f);
        repaint();
    }

    /**
     * 重建弹层内容与尺寸（每次展开 / 筛选变化时）：
     * NORTH = filterable 搜索框（AstInput）；CENTER = 树滚动面板（限高 300）
     * 或空态标签（无树 / 无匹配）。
     * <p>尺寸口径：宽度钉在 CENTER 组件的 preferredSize（= 触发框同宽），弹层总尺寸
     * 由 content 布局自然累加（不对 popup 本身 setPreferredSize，AstCascader 同教训）。</p>
     */
    private void rebuildPopupLayout() {
        JPanel cc = popup.getContent();
        cc.removeAll();
        cc.setLayout(new BorderLayout(0, theme().getSpaceXs()));
        cc.setBorder(new EmptyBorder(theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm()));
        int w = Math.max(180, getWidth());

        if (filterable && searchField == null) {
            searchField = new AstInput(AstMessages.get("tree-select.filter-hint"));
            searchField.setSize(tier);
            searchEditor = findEditor(searchField);
            assert searchEditor != null : "AstInput 内未找到文本组件";
            searchEditor.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { filterChanged(); }
                @Override public void removeUpdate(DocumentEvent e) { filterChanged(); }
                @Override public void changedUpdate(DocumentEvent e) { }
            });
        }
        if (filterable && searchField != null) {
            cc.add(searchField, BorderLayout.NORTH);
        }

        // 树 / 空态：无树 = 暂无数据；筛选无匹配 = 无匹配数据；否则滚动树（限高 300）
        boolean noMatch = masterRoot != null && !filterText.isEmpty() && !subtreeMatches(modelRoot, filterText);
        if (masterRoot == null) {
            cc.add(popupEmptyLabel(AstMessages.get("empty.default"), w), BorderLayout.CENTER);
        } else if (noMatch) {
            cc.add(popupEmptyLabel(AstMessages.get("select.no-match"), w), BorderLayout.CENTER);
        } else {
            refreshView();
            treeScroll.setViewportView(tree);
            int treeH = tree.getPreferredSize().height;
            treeScroll.setPreferredSize(new Dimension(w, Math.min(treeH, MAX_VISIBLE_TREE_ROWS * tree.getRowHeight())));
            cc.add(treeScroll, BorderLayout.CENTER);
        }
        cc.revalidate();
        cc.repaint();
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
     * 触发框显示文本：未选 = 占位符（i18n「请选择」），已选 = 路径（"/" 连接）。
     * 包私有：selfCheck 断言用。
     *
     * @return 显示文本
     */
    String displayText() {
        return selected == null ? placeholder : getSelectedPath();
    }

    /** 刷新触发框展示（tooltip / AccessibleName / 清空 × / 重绘）。 */
    private void updateDisplay() {
        setToolTipText(selected == null ? null : getSelectedPath());
        updateAccessibleName();
        updateClear();
        repaint();
    }

    /**
     * M3-14 无障碍基础：触发框 AccessibleName 单一来源——未选 = 占位符，
     * 已选 = 选中路径（屏幕阅读器感知当前选择）。
     */
    private void updateAccessibleName() {
        getAccessibleContext().setAccessibleName(displayText());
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
        if (selected == null || !isEnabled()) return false;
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

    /** 更新清空 × 淡入动画进度（hover 且有选中且启用 → 1，否则 → 0）。 */
    private void updateClear() {
        float target = (selected != null && hovering && isEnabled()) ? 1f : 0f;
        anim.get("clear").go(anim.getProgress("clear"), target, this::repaint);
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
        g2.setStroke(new BasicStroke(highlighted ? 2f : 1f));
        g2.draw(shape);

        // 文本：已选路径 textRegular（AA 断言）；占位符 textPlaceholder（提示文字豁免，AstInput 同口径）
        boolean has = selected != null;
        g2.setFont(tierFont(tier));
        FontMetrics fm = g2.getFontMetrics();
        int textX = theme().getSpaceMd();
        String s = AstSelect.ellipsize(fm, displayText(), Math.max(0, getWidth() - textX - ICON_RESERVE));
        if (has) {
            assertContrast(theme().getTextRegular(),
                    isEnabled() ? theme().getFillBlank() : theme().getFillBase(),
                    "AstTreeSelect trigger path text");
        }
        g2.setColor(has ? theme().getTextRegular() : theme().getTextPlaceholder());
        g2.drawString(s, textX, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());

        // 右侧 caret（随 arrow 进度旋转）/ 清空 ×（随 clear 进度淡入）——AstSelect 同款
        float clearP = anim.getProgress("clear");
        float ax = getWidth() - 18f, ay = getHeight() / 2f;
        if (clearP < 0.5f) {
            Graphics2D a2 = (Graphics2D) g2.create();
            a2.rotate(Math.PI * arrowAngle, ax, ay);
            a2.setColor(theme().getTextPlaceholder());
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
