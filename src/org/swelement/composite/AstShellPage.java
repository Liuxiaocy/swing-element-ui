package org.swelement.composite;

import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.Space;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstBreadcrumb;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstColumn;
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstMenu;
import org.swelement.ui.AstRow;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 中后台工作台壳（组合层，场景后缀 <b>Page</b>）——Ant Design ProLayout + PageContainer
 * 对应：顶栏（折叠钮 + 产品名 + 弹性 + 右侧用户区）/ 可折叠侧栏（竖向 {@link AstMenu} 或
 * 图标列）/ 内容栈（CardLayout 换页，每页自带面包屑 + 页标题的 PageContainer 结构）。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstShellPage shell = new AstShellPage();
 *   shell.setTitle("MES 控制台");
 *   shell.setUserArea(avatarLabel);                       // 顶栏右区自备
 *   shell.setNav(Arrays.asList(
 *       new AstShellPage.NavItem("home", "首页", homePanel),
 *       new AstShellPage.NavItem("sys", "系统", null)     // 组节点：无内容、子项换页
 *           .child(new AstShellPage.NavItem("perm", "权限", permPanel))
 *           .child(new AstShellPage.NavItem("log", "日志", logPanel))));
 *   shell.addPageChangeListener(id -> refreshBreadCrumbEcho(id));
 *   shell.showPage("perm");                                // 菜单选中/面包屑自动联动
 * </pre></p>
 *
 * <p><b>折叠方案裁定（读源）</b>：{@link org.swelement.ui.AstSplit}（JSplitPane 包装）
 * 无单侧隐藏 API——BasicSplitPaneUI 分隔线常驻、left/right 组件构造期固定且不可控宽，
 * 其 160px 首组件最小宽钳制与 32px 图标列冲突，且未暴露 divider 位置控制；故按任务书
 * 备选通道落 <b>CardLayout 双态侧栏</b>：宽版 = 滚动竖向菜单，折叠版 = 图标列（宽
 * {@code getControlHeight(DEFAULT)}=32px 量级）。侧栏与内容区之间以 1px {@code borderBase}
 * 竖线分隔（与 AstSplit 分隔线同色同宽，视觉同源），主体弃 JSplitPane 改 BorderLayout.WEST
 * ——ProLayout 侧栏本为定宽非拖拽语义，报告申报。</p>
 *
 * <p><b>菜单/面包屑接线（读源裁定）</b>：{@link AstMenu} 无选中监听 API（无
 * SelectionListener / setCollapsed），选中经 item action 回调接线——叶子项
 * {@code addMenuItem(title, () -> showPage(id))}、二级子项经 {@code addSubMenu} 同构；
 * {@code showPage} 反向调 {@code menu.setActive(parent, sub)} 同步选中指示（setActive
 * 附带自动展开父组）。面包屑经 {@link AstBreadcrumb#setItems} 整表刷新：根 = 产品名
 * （{@link #setTitle} 值，未设取 i18n {@code shell.title.default}）+ NavItem 树路径
 * 逐级标题。</p>
 *
 * <p><b>内部布局与间距 token 表（组合层规范示范：内部间距一律 Space token，零裸数字）</b>：
 * <ul>
 *   <li>顶栏高 = {@code getControlHeight(DEFAULT)} + 2×{@code getSpaceSm()}（上下边距），
 *       底 1px {@code borderBase} 分隔线，底色 {@code fillBase}；顶栏行 gap =
 *       {@code getSpaceMd()}（AstRow(MD)）</li>
 *   <li>侧栏宽版 = {@link #WIDE_NAV_WIDTH}（对齐 AstMenu 竖向默认侧栏宽 200，其私有
 *       DEFAULT_SIDEBAR_W 数值锚定申报）；折叠宽 = {@code getControlHeight(DEFAULT)}；
 *       右缘 1px {@code borderBase}</li>
 *   <li>图标列行间距 = {@code getSpaceSm()}（inline 语义：同级导航项组）</li>
 *   <li>每页 = BorderLayout(vgap={@code getSpaceSm()})：NORTH 页头 / CENTER 内容；
 *       整页四边距 {@code getSpaceMd()}（V1 统一口径）；页头 = AstColumn(XS)：
 *       面包屑行 + 标题行（AstRow 默认 SM gap：页标题 + 弹性填充 + 预留操作区）</li>
 * </ul></p>
 *
 * <p><b>模式与边界（V1 申报）</b>：{@link #setNav} 菜单模式与 {@link #setContent}
 * 直内容模式（无面包屑/页头的裸内容）互斥，<b>后设生效</b>；直内容模式下侧栏整体隐藏、
 * 折叠钮禁用。{@code setNav} 后自动落首个含内容的 NavItem（DFS 首叶，ProLayout 同款）
 * 并触发一次 onPageChanged。菜单树 V1 支持<b>两级</b>（二级以深子项忽略仍显示自身）；
 * 折叠图标列点击：叶子换页、组节点回展侧栏；页头操作区 V1 预留位不设 API；侧栏 logo 区
 * 预留不做。未知页 id {@link #showPage} 抛 IAE 附 id。</p>
 *
 * <p><b>W17-T4 增补</b>：nav 静态树外增量 {@link #addPage}/{@link #removePage}
 * （setNav 全量装配外——节点挂到既有父级/按 id 摘除子树，重建走 setNav 既有装配函数；
 * AstMenu 无条目清空 API，重建换新实例同款口径）与页头操作区转正
 * {@link #setPageExtra}（id → 附加组件注册表，页卡装配时回挂、运行时即时换装——
 * V1 预留位的增量兑现）。移除当前显示页<b>退到父级页或 DFS 首页</b>（javadoc 写死，
 * 照库内导航惯例）；直内容模式下三个增量口均 IllegalStateException（无导航树）。</p>
 */
public class AstShellPage extends AstContainerComponent {

    /**
     * NavItem —— 菜单项/页面的声明单元：id（全局唯一）/ 标题 / 可选图标键（折叠图标列用）/
     * 内容组件（null = 纯组节点）/ 子项（二级）。
     */
    public static final class NavItem {
        private final String id;
        private final String title;
        private final JComponent content;
        private AstIcon.Type icon;
        private final List<NavItem> children = new ArrayList<NavItem>();

        /**
         * 构造菜单项/页面节点。
         *
         * @param id      全局唯一页 id（同一 setNav 树内重复即 IAE）
         * @param title   显示标题
         * @param content 页面内容组件；null = 纯组节点（仅聚合子项，不可为当前页）
         * @throws IllegalArgumentException id 空/null 或 title 为 null 时抛出
         */
        public NavItem(String id, String title, JComponent content) {
            if (id == null || id.isEmpty()) throw new IllegalArgumentException("nav id must not be null or empty");
            if (title == null) throw new IllegalArgumentException("nav title must not be null: " + id);
            this.id = id;
            this.title = title;
            this.content = content;
        }

        /**
         * 设置图标键（链式）：折叠图标列渲染用；未设回退 MORE（三点）图标。
         *
         * @param icon 图标类型，null = 回退默认
         * @return this
         */
        public NavItem icon(AstIcon.Type icon) { this.icon = icon; return this; }

        /**
         * 追加二级子项（链式）。
         *
         * @param c 子节点，不能为 null
         * @return this
         * @throws IllegalArgumentException c 为 null 时抛出
         */
        public NavItem child(NavItem c) {
            if (c == null) throw new IllegalArgumentException("nav child must not be null: " + id);
            children.add(c);
            return this;
        }

        /** 子项快照（副本）。 */
        public List<NavItem> children() { return new ArrayList<NavItem>(children); }
    }

    /** 宽版侧栏宽（px）：对齐 AstMenu 竖向默认侧栏宽 200（其私有 DEFAULT_SIDEBAR_W，数值锚定申报）。 */
    public static final int WIDE_NAV_WIDTH = 200;
    /** CardLayout 卡名：宽版菜单面板。 */
    private static final String WIDE_CARD = "wide";
    /** CardLayout 卡名：折叠图标列面板。 */
    private static final String RAIL_CARD = "rail";
    /** CardLayout 卡名：直内容模式裸内容卡。 */
    private static final String DIRECT_CARD = "direct";

    // ==================== 结构字段 ====================

    /** 产品名（null → i18n shell.title.default）。 */
    private String title;
    /** 顶栏（LinePanel：CENTER = AstRow 内容行，底 1px 自绘分隔线）。 */
    private final LinePanel topbar = new LinePanel(new BorderLayout(), LinePanel.EDGE_BOTTOM);
    /** 顶栏内容行（AstRow(MD)：折叠钮 + 产品名 + 弹性 + 用户区）。 */
    private AstRow topbarRow;
    /** 产品名标签（fontTitle + textPrimary）。 */
    private final JLabel titleLabel = new JLabel();
    /** 顶栏右侧用户区宿主（BorderLayout 整体换装）。 */
    private JPanel userHolder;
    /** 折叠切换钮（icon-only AstButton）。 */
    private AstButton collapseBtn;
    /** 主体（BorderLayout：WEST 侧栏 / CENTER 内容栈）。 */
    private final JPanel body = new JPanel(new BorderLayout());
    /** 侧栏（LinePanel：CENTER = CardLayout 双态卡，右缘 1px 自绘分隔线）。 */
    private final LinePanel sidebar = new LinePanel(new BorderLayout(), LinePanel.EDGE_EAST);
    /** 侧栏双态卡容器（宽版菜单 / 图标列）。 */
    private final JPanel sideCards = new JPanel(new CardLayout());
    /** 宽版卡宿主（BorderLayout：CENTER = 滚动菜单）。 */
    private final JPanel menuHolder = new JPanel(new BorderLayout());
    /** 折叠图标列（BoxLayout.Y：一级图标 + sm 间隔）。 */
    private JPanel rail;
    /** 滚动竖向菜单（宽版卡内容）。 */
    private JScrollPane menuScroll;
    /** 当前竖向菜单实例（setNav 重建换新；AstMenu 无清空 API）。 */
    private AstMenu menu;
    /** 内容栈（CardLayout：每 NavItem 一卡 + 直内容卡）。 */
    private final JPanel contentStack = new JPanel(new CardLayout());
    /** 直内容模式裸内容卡宿主。 */
    private JPanel directWrap;
    /** 页注册表（id → 卡；保持 setNav 装配序）。 */
    private final Map<String, PageCard> pages = new LinkedHashMap<String, PageCard>();
    /** id → 菜单坐标 {父项索引, 子项索引(-1=父项自身)}（showPage 反向同步选中）。 */
    private final Map<String, int[]> menuIndex = new HashMap<String, int[]>();
    /** 图标列项（applyTheme 递归刷新）。 */
    private final List<RailIcon> railIcons = new ArrayList<RailIcon>();
    /** nav 静态树（W17-T4：顶层列表防御性拷贝，节点对象沿用活引用口径——addPage/
     *  removePage 外增量的源树；直内容模式 null）。 */
    private List<NavItem> navTree;
    /** 页附加区注册表（W17-T4：id → extra；页卡装配时回挂、setPageExtra 即时换装；
     *  setNav 全量重装时清空——增量口存活于两次 setNav 之间）。 */
    private final Map<String, JComponent> pageExtras = new LinkedHashMap<String, JComponent>();

    // ==================== 状态字段 ====================

    /** 当前页 id（null = 无页/直内容模式）。 */
    private String currentPageId;
    /** 页变化回调（仅实际变化时触发）。 */
    private Consumer<String> onPageChanged;
    /** A5：页变化多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<String>> pageChangeListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<String>>();
    /** 折叠态（true = 图标列）。 */
    private boolean collapsed;
    /** 菜单模式（true = setNav；false = setContent 直内容）。 */
    private boolean navMode;

    // ==================== 构造与装配 ====================

    /** 构造空壳：顶栏 + 双态侧栏 + 空内容栈；内容经 setNav / setContent 装配。 */
    public AstShellPage() {
        setLayout(new BorderLayout());
        buildTopbar();
        buildBody();
        applyTheme();
    }

    /** 顶栏：AstRow(MD) + sm 上下边距（顶栏高 = 控件高 + 2×sm）。 */
    private void buildTopbar() {
        topbarRow = new AstRow(Space.MD);
        int sm = theme().getSpaceSm();
        topbarRow.setBorder(new EmptyBorder(sm, sm, sm, sm));
        collapseBtn = new AstButton("", AstButton.Type.DEFAULT, false);
        collapseBtn.setSize(SizeTier.DEFAULT);
        collapseBtn.setIcon(new AstIcon(AstIcon.Type.MENU, theme().getTextRegular(), 16));
        collapseBtn.addActionListener(e -> setCollapsed(!collapsed));
        topbarRow.add(collapseBtn);
        topbarRow.add(titleLabel);
        topbarRow.add(elastic(), AstRow.FILL);
        userHolder = new JPanel(new BorderLayout());
        userHolder.setOpaque(false);
        topbarRow.add(userHolder);
        topbar.setOpaque(true);
        topbar.add(topbarRow, BorderLayout.CENTER);
        add(topbar, BorderLayout.NORTH);
    }

    /** 主体：WEST 双态侧栏 + CENTER 内容栈；侧栏右缘 1px 分隔线（applyTheme 着色）。 */
    private void buildBody() {
        rail = new JPanel();
        rail.setLayout(new BoxLayout(rail, BoxLayout.Y_AXIS));
        sideCards.add(menuHolder, WIDE_CARD);
        sideCards.add(rail, RAIL_CARD);
        sidebar.add(sideCards, BorderLayout.CENTER);
        body.setOpaque(true);
        body.add(sidebar, BorderLayout.WEST);
        body.add(contentStack, BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);
    }

    /** 弹性填充件（AstRow FILL 声明用；零首选尺寸透明面板）。 */
    private static JPanel elastic() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(0, 0));
        return p;
    }

    /** 折叠图标列宽（px）= 控件高 DEFAULT 档（32）：图标列宽基准（spec 蓝图）。 */
    private int railWidth() { return theme().getControlHeight(SizeTier.DEFAULT); }

    // ==================== 公开 API ====================

    /**
     * 设置顶栏产品名（面包屑根同步刷新）。
     *
     * @param t 产品名，不能为 null（未调用时取 i18n shell.title.default）
     * @return this
     * @throws IllegalArgumentException t 为 null 时抛出
     */
    public AstShellPage setTitle(String t) {
        if (t == null) throw new IllegalArgumentException("title must not be null");
        title = t;
        titleLabel.setText(t);
        for (PageCard pc : pages.values()) pc.breadcrumb.setItems(breadcrumbItems(pc.path));
        repaint();
        return this;
    }

    /**
     * 设置顶栏右区（用户头像/退出按钮自备）；null = 清除。
     *
     * @param c 右区组件或 null
     * @return this
     */
    public AstShellPage setUserArea(JComponent c) {
        userHolder.removeAll();
        if (c != null) userHolder.add(c, BorderLayout.CENTER);
        userHolder.revalidate();
        repaint();
        return this;
    }

    /**
     * 设置菜单树进入菜单模式：树 → 竖向 AstMenu（unique-open 手风琴，ProLayout 同款）+
     * 折叠图标列 + 每个含内容的 NavItem 一张内容卡。与 {@link #setContent} 互斥（后设生效）。
     * 装配后自动落 DFS 首个含内容节点并触发一次 onPageChanged（无含内容节点则空内容区）。
     *
     * @param nav 一级节点列表（二级经 NavItem.child；三级以深子项忽略仍显示自身）
     * @return this
     * @throws IllegalArgumentException nav 为 null / 含 null 元素 / 树内 id 重复时抛出
     */
    public AstShellPage setNav(List<NavItem> nav) {
        if (nav == null) throw new IllegalArgumentException("nav must not be null");
        for (NavItem it : nav) {
            if (it == null) throw new IllegalArgumentException("nav item must not be null");
        }
        collectIds(nav, new HashSet<String>());
        navMode = true;
        collapsed = false;
        directWrap = null;
        navTree = new ArrayList<NavItem>(nav);   // W17-T4：增量口源树（顶层防御性拷贝）
        pageExtras.clear();                       // 全量重装：附加区注册表随树清空（增量口存活于两次 setNav 之间）
        pages.clear();
        menuIndex.clear();
        contentStack.removeAll();
        buildMenu(nav);          // 装配时写入 menuIndex（先清后建）
        buildRail(nav);
        registerPages(nav, new ArrayList<NavItem>());
        sidebar.setVisible(true);
        collapseBtn.setEnabled(true);
        ((CardLayout) sideCards.getLayout()).show(sideCards, WIDE_CARD);
        sidebar.setPreferredSize(new Dimension(WIDE_NAV_WIDTH, 0));
        String first = firstPageId(nav);
        if (first != null) {
            showPage(first);            // 自动落 DFS 首叶（触发一次 onPageChanged）
        } else {
            currentPageId = null;
        }
        updateCollapseTooltip();
        applyTheme();
        revalidate();
        repaint();
        return this;
    }

    /**
     * 直内容模式：内容不经菜单/面包屑/页头直接铺满内容区（与 {@link #setNav} 互斥，
     * 后设生效）；侧栏整体隐藏、折叠钮禁用；getCurrentPageId 置 null（不触发回调）。
     *
     * @param c 内容组件，不能为 null
     * @return this
     * @throws IllegalArgumentException c 为 null 时抛出
     */
    public AstShellPage setContent(JComponent c) {
        if (c == null) throw new IllegalArgumentException("content must not be null");
        navMode = false;
        collapsed = false;
        navTree = null;                 // 直内容模式无导航树（增量口 ISE 守卫依据）
        pages.clear();
        menuIndex.clear();
        currentPageId = null;           // 直内容模式无页语义（不触发回调）
        contentStack.removeAll();
        directWrap = new JPanel(new BorderLayout());
        // 2026-11-30 间距审计：setContent 直内容路径原四面全裸（nav PageCard 路径已有 md16）——
        // 统一 md(16) 外沿
        directWrap.setBorder(new EmptyBorder(theme().getSpaceMd(), theme().getSpaceMd(),
                theme().getSpaceMd(), theme().getSpaceMd()));
        directWrap.add(c, BorderLayout.CENTER);
        contentStack.add(directWrap, DIRECT_CARD);
        ((CardLayout) contentStack.getLayout()).show(contentStack, DIRECT_CARD);
        sidebar.setVisible(false);
        collapseBtn.setEnabled(false);
        applyTheme();
        revalidate();
        repaint();
        return this;
    }

    /**
     * 切换当前页：内容栈换卡 + 面包屑/菜单选中联动 + onPageChanged（仅实际变化触发）。
     *
     * @param id 页 id（NavItem id，须含内容组件）
     * @return this
     * @throws IllegalArgumentException id 为 null 或未注册时抛出（附 id）
     */
    public AstShellPage showPage(String id) {
        if (id == null) throw new IllegalArgumentException("page id must not be null");
        PageCard pc = pages.get(id);
        if (pc == null) throw new IllegalArgumentException("unknown page id: " + id);
        ((CardLayout) contentStack.getLayout()).show(contentStack, id);
        boolean changed = !id.equals(currentPageId);
        currentPageId = id;
        int[] mi = menuIndex.get(id);
        if (menu != null && mi != null) menu.setActive(mi[0], mi[1]);   // 选中联动（含自动展开父组）
        for (RailIcon ri : railIcons) ri.repaint();                     // 激活分支高亮刷新
        if (changed) {
            if (onPageChanged != null) onPageChanged.accept(id);   // legacy 槽先（原体）
            for (java.util.function.Consumer<String> l : pageChangeListeners.snapshot()) l.accept(id);   // A5 多播
        }
        return this;
    }

    /** 当前页 id（无页/直内容模式为 null）。 */
    public String getCurrentPageId() { return currentPageId; }

    /**
     * 设置页变化回调：仅页 id 实际变化时触发（同 id 重复 showPage 不触发）。
     *
     * @param l 回调，不能为 null
     * @throws IllegalArgumentException l 为 null 时抛出
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addPageChangeListener} /
     *     {@link #removePageChangeListener}。null 抛 IAE 语义原样保留。
     */
    @Deprecated
    public void setOnPageChanged(Consumer<String> l) {
        if (l == null) throw new IllegalArgumentException("onPageChanged must not be null");
        onPageChanged = l;
    }

    /** A5：注册页变化监听（多播，注册序触发；仅页 id 实际变化时触发——与旧 setter 同口径）。null 抛 IAE。 */
    public void addPageChangeListener(java.util.function.Consumer<String> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        pageChangeListeners.add(l);
    }

    /** A5：注销页变化监听。null/未注册无操作。 */
    public void removePageChangeListener(java.util.function.Consumer<String> l) { pageChangeListeners.remove(l); }

    /**
     * 折叠/展开侧栏（仅菜单模式有效，直内容模式无操作）：折叠 = 图标列（宽
     * {@code getControlHeight(DEFAULT)}），展开 = 宽版菜单；折叠钮 tooltip 随状态切换。
     *
     * @param b true = 折叠成图标列
     */
    public void setCollapsed(boolean b) {
        if (!navMode || collapsed == b) return;
        collapsed = b;
        ((CardLayout) sideCards.getLayout()).show(sideCards, b ? RAIL_CARD : WIDE_CARD);
        sidebar.setPreferredSize(new Dimension(b ? railWidth() : WIDE_NAV_WIDTH, 0));
        updateCollapseTooltip();
        revalidate();
        repaint();
    }

    /** 当前折叠态（直内容模式恒 false）。 */
    public boolean isCollapsed() { return collapsed; }

    // ==================== 动态页树与 extra 槽（W17-T4） ====================

    /**
     * nav 静态树外增量：挂一个页节点到既有父级（W17-T4，{@link #setNav} 全量装配外）。
     * 父级按 id 在现树内定位（含组节点与页节点；页节点挂子项后该行在菜单上转为子菜单
     * 形态——AstMenu 两级装配既有口径，父页仍注册、可 {@link #showPage} 但菜单选中联动
     * 仅覆盖子项）。挂载后按现树重建菜单/图标列/页卡（AstMenu 无条目清空 API——setNav
     * 重建先例）；<b>当前页保持</b>（仍在树内则原位恢复且不触发页变化回调——同页不触发
     * 既有口径）。id 全树唯一校验同 setNav（重复 IAE 附 id）；校验全过才落树（原子）。
     *
     * @param parentId 父级节点 id（现树内须存在，未知 IAE 附 id）
     * @param item     页节点（非 null 且须含内容组件——纯组节点请重建 setNav 树）
     * @return this
     * @throws IllegalArgumentException parentId/item 为 null、item 无内容、parentId 未知
     *     或 item.id 与现树重复时抛出（附 id）
     * @throws IllegalStateException 直内容模式（无导航树——先 {@link #setNav}）
     */
    public AstShellPage addPage(String parentId, NavItem item) {
        if (parentId == null) throw new IllegalArgumentException("parentId must not be null");
        if (item == null) throw new IllegalArgumentException("nav item must not be null");
        requireNavMode("addPage");
        if (item.content == null) {
            throw new IllegalArgumentException("addPage 需含内容组件的页节点: " + item.id);
        }
        NavItem parent = findNavItemById(parentId);
        if (parent == null) {
            throw new IllegalArgumentException("unknown parent id: " + parentId);
        }
        Set<String> seen = new HashSet<String>();
        collectIds(navTree, seen);          // 现树恒合法（setNav 校验 + 增量口维护），不会抛
        if (!seen.add(item.id)) {
            throw new IllegalArgumentException("duplicate nav id: " + item.id);
        }
        parent.children.add(item);          // 校验全过才落树（原子）
        rebuildNavPages();
        return this;
    }

    /**
     * nav 静态树外增量：按 id 摘除节点及其整个子树（W17-T4，{@link #setNav} 全量装配外）。
     * 摘除后按现树重建（同 {@link #addPage} 口径）；被摘子树的页附加区注册表项同步清出
     * （滞留=错值+引用泄漏，setData 清勾选同口径）。<b>移除当前显示页的语义（写死——照
     * 库内导航惯例）：退到父级页或首页</b>——被摘节点的父级含内容（父页）则退到父级页，
     * 否则（父级为组节点或节点在顶层）退到现树 DFS 首个含内容页；全树无页则当前页置
     * null（不触发回调）。移除非当前页时当前页保持、不触发页变化回调。
     *
     * @param id 页/组节点 id（现树内须存在，未知 IAE 附 id）
     * @return this
     * @throws IllegalArgumentException id 为 null 或未知时抛出（附 id）
     * @throws IllegalStateException 直内容模式（无导航树——先 {@link #setNav}）
     */
    public AstShellPage removePage(String id) {
        if (id == null) throw new IllegalArgumentException("page id must not be null");
        requireNavMode("removePage");
        List<NavItem> path = pathTo(navTree, id, new ArrayList<NavItem>());
        if (path == null) {
            throw new IllegalArgumentException("unknown page id: " + id);
        }
        NavItem victim = path.get(path.size() - 1);
        NavItem parent = path.size() >= 2 ? path.get(path.size() - 2) : null;
        boolean currentAffected = currentPageId != null && subtreeContainsId(victim, currentPageId);
        (parent != null ? parent.children : navTree).remove(victim);
        for (String subId : collectSubtreeIds(victim, new ArrayList<String>())) {
            pageExtras.remove(subId);       // 被摘子树附加区清出（滞留=错值+引用泄漏）
        }
        rebuildNavPages();                  // 当前页仍在树内则原位恢复（不触发回调）
        if (currentAffected) {
            String fallback = parent != null && parent.content != null ? parent.id : null;
            if (fallback == null) fallback = firstPageId(navTree);
            if (fallback != null) showPage(fallback);   // 实际换页 → 触发一次页变化回调
        }
        return this;
    }

    /**
     * 页头操作区写口（W17-T4，V1 预留位的增量兑现）：为指定页挂附加组件（页标题行右侧，
     * 业务自备：操作钮/状态标签等）。id → 组件注册表：页卡装配时回挂（addPage/removePage
     * 重建后存活），运行时即时换装；{@code extra == null} = 清除该页附加区
     * （{@link #setUserArea} 同款口径）。仅已注册页（含内容组件）可寻址——组节点与未知 id
     * 同 {@link #showPage} 口径 IAE 附 id。
     *
     * @param id    页 id（已注册）
     * @param extra 附加组件，null = 清除
     * @return this
     * @throws IllegalArgumentException id 为 null/未知（含组节点）时抛出
     * @throws IllegalStateException 直内容模式（无导航树——先 {@link #setNav}）
     */
    public AstShellPage setPageExtra(String id, JComponent extra) {
        if (id == null) throw new IllegalArgumentException("page id must not be null");
        requireNavMode("setPageExtra");
        if (!pages.containsKey(id)) {
            throw new IllegalArgumentException("unknown page id: " + id);
        }
        if (extra == null) {
            pageExtras.remove(id);
        } else {
            pageExtras.put(id, extra);
        }
        pages.get(id).mountExtra();
        revalidate();
        repaint();
        return this;
    }

    /** 导航树增量口菜单模式守卫（AstMasterDetailView.requireMemoryMode 先例：直内容
     *  模式无导航树，静默吞掉增量是陷阱——ISE 显式拒）。 */
    private void requireNavMode(String op) {
        if (!navMode) {
            throw new IllegalStateException(op + " 仅菜单模式可用（先 setNav；直内容模式无导航树）");
        }
    }

    /** 按 id DFS 定位节点（现树内首个命中；未命中 null）。 */
    private NavItem findNavItemById(String id) {
        List<NavItem> path = pathTo(navTree, id, new ArrayList<NavItem>());
        return path != null ? path.get(path.size() - 1) : null;
    }

    /** DFS 回溯定位 id 的根→节点路径（未命中 null；acc 为路径累积器）。 */
    private static List<NavItem> pathTo(List<NavItem> items, String id, List<NavItem> acc) {
        for (NavItem it : items) {
            acc.add(it);
            if (it.id.equals(id)) return acc;
            List<NavItem> deep = pathTo(it.children, id, acc);
            if (deep != null) return deep;
            acc.remove(acc.size() - 1);
        }
        return null;
    }

    /** 子树内是否含指定页 id（removePage 当前页影响判定）。 */
    private static boolean subtreeContainsId(NavItem node, String id) {
        if (node.id.equals(id)) return true;
        for (NavItem c : node.children) {
            if (subtreeContainsId(c, id)) return true;
        }
        return false;
    }

    /** 收集子树内全部节点 id（removePage 附加区清出用）。 */
    private static List<String> collectSubtreeIds(NavItem node, List<String> out) {
        out.add(node.id);
        for (NavItem c : node.children) collectSubtreeIds(c, out);
        return out;
    }

    /** 导航树外增量后的重建：菜单/图标列/页卡按现树重装（setNav 既有装配函数复用——
     *  AstMenu 无条目清空 API，重建换新实例同款口径）。当前页仍在树内则经 showPage 原位
     *  恢复（同 id：changed=false，不触发页变化回调）；不在（被摘）则置 null，由
     *  removePage 的退页口径接手。 */
    private void rebuildNavPages() {
        pages.clear();
        menuIndex.clear();
        contentStack.removeAll();
        buildMenu(navTree);
        buildRail(navTree);
        registerPages(navTree, new ArrayList<NavItem>());
        if (currentPageId != null && pages.containsKey(currentPageId)) {
            showPage(currentPageId);        // 同页恢复：changed=false 不触发回调
        } else {
            currentPageId = null;
        }
        applyTheme();
        revalidate();
        repaint();
    }

    // ==================== 内部装配 ====================

    /** 树内 id 重复校验（递归收集，重复即 IAE 附 id）。 */
    private void collectIds(List<NavItem> items, Set<String> seen) {
        for (NavItem it : items) {
            if (!seen.add(it.id)) {
                throw new IllegalArgumentException("duplicate nav id: " + it.id);
            }
            collectIds(it.children, seen);
        }
    }

    /** 面包屑路径项：[产品名, 路径各级标题…]。 */
    private List<String> breadcrumbItems(List<NavItem> path) {
        List<String> items = new ArrayList<String>();
        items.add(productTitle());
        for (NavItem it : path) items.add(it.title);
        return items;
    }

    /** 产品名（未设取 i18n 默认）。 */
    private String productTitle() { return title != null ? title : AstMessages.get("shell.title.default"); }

    /**
     * 构建/重建竖向菜单（AstMenu 无条目清空 API——setNav 重建新实例）。
     * 接线裁定：AstMenu 无选中监听 API，选中经 item action 回调——叶子
     * {@code addMenuItem(title, () -> showPage(id))}、二级经 {@code addSubMenu} 同构；
     * 组节点自身带内容也可程序寻址（菜单上点击组 = 展开语义，不入 menuIndex 选中映射）。
     */
    private void buildMenu(List<NavItem> nav) {
        menu = new AstMenu();
        menu.setMode(AstMenu.Mode.VERTICAL);
        menu.setUniqueOpen(true);       // 手风琴（ProLayout unique-opened 同款）
        menu.setSidebarWidth(WIDE_NAV_WIDTH);
        int i = 0;
        for (NavItem top : nav) {
            List<NavItem> kids = top.children;
            if (kids.isEmpty()) {
                final NavItem it = top;
                menu.addMenuItem(it.title, it.content != null ? (Runnable) () -> showPage(it.id) : null);
                if (top.content != null) menuIndex.put(top.id, new int[]{i, -1});
            } else {
                String[] labels = new String[kids.size()];
                Runnable[] actions = new Runnable[kids.size()];
                for (int j = 0; j < kids.size(); j++) {
                    final NavItem kid = kids.get(j);
                    labels[j] = kid.title;
                    actions[j] = kid.content != null ? (Runnable) () -> showPage(kid.id) : null;
                    if (kid.content != null) menuIndex.put(kid.id, new int[]{i, j});
                }
                menu.addSubMenu(top.title, labels, actions);
            }
            i++;
        }
        menuScroll = new JScrollPane(menu);
        menuScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        menuScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        menuScroll.setBorder(null);
        menuHolder.removeAll();
        menuHolder.add(menuScroll, BorderLayout.CENTER);
    }

    /** 构建/重建折叠图标列：一级项图标单元 + sm 间隔（inline 语义：同级导航组）。 */
    private void buildRail(List<NavItem> nav) {
        rail.removeAll();
        railIcons.clear();
        boolean first = true;
        for (NavItem top : nav) {
            if (!first) rail.add(Box.createVerticalStrut(theme().getSpaceSm()));
            RailIcon ri = new RailIcon(top);
            railIcons.add(ri);
            rail.add(ri);
            first = false;
        }
    }

    /** 递归注册页卡：每个含内容的 NavItem 一卡（含路径，供面包屑/激活判定）。 */
    private void registerPages(List<NavItem> items, List<NavItem> path) {
        for (NavItem it : items) {
            List<NavItem> next = new ArrayList<NavItem>(path);
            next.add(it);
            if (it.content != null) {
                PageCard pc = new PageCard(it, next);
                pages.put(it.id, pc);
                contentStack.add(pc.panel, it.id);
            }
            if (!it.children.isEmpty()) registerPages(it.children, next);
        }
    }

    /** DFS 首个含内容节点 id（自动落页用；无则 null）。 */
    private String firstPageId(List<NavItem> items) {
        for (NavItem it : items) {
            if (it.content != null) return it.id;
            String deep = firstPageId(it.children);
            if (deep != null) return deep;
        }
        return null;
    }

    /** 折叠钮 tooltip/accessible 随状态切换（i18n 双态键）。 */
    private void updateCollapseTooltip() {
        String tip = AstMessages.get(collapsed ? "shell.expand" : "shell.collapse");
        collapseBtn.setToolTipText(tip);
        collapseBtn.getAccessibleContext().setAccessibleName(tip);
    }

    /** PageCard：一张内容卡（页头 + 内容）。 */
    private final class PageCard {
        /** 页节点。 */
        final NavItem item;
        /** 树路径（不含产品名根）。 */
        final List<NavItem> path;
        /** 卡面板：BorderLayout(vgap=sm) + 四边 md 边距。 */
        final JPanel panel;
        /** 面包屑（路径自动生成）。 */
        final AstBreadcrumb breadcrumb = new AstBreadcrumb();
        /** 页标题标签。 */
        final JLabel titleLabel = new JLabel();
        /** 页头（AstColumn(XS)：面包屑行 + 标题行）。 */
        final AstColumn header;
        /** 标题行（AstRow SM：页标题 + 弹性 + 预留操作区）。 */
        final AstRow titleRow;
        /** 内容宿主（BorderLayout CENTER 整体承载 NavItem.content）。 */
        final JPanel contentHolder = new JPanel(new BorderLayout());
        /** 页头附加区当前挂载件（W17-T4；null = 未挂——换装时摘除用）。 */
        JComponent extraHost;

        PageCard(NavItem item, List<NavItem> path) {
            this.item = item;
            this.path = path;
            int sm = theme().getSpaceSm();
            int md = theme().getSpaceMd();
            panel = new JPanel(new BorderLayout(0, sm));
            panel.setBorder(new EmptyBorder(md, md, md, md));
            header = new AstColumn(Space.XS);
            breadcrumb.setItems(breadcrumbItems(path));
            header.add(breadcrumb);
            titleRow = new AstRow();   // 默认 SM gap：inline 语义
            titleLabel.setText(item.title);
            titleRow.add(titleLabel);
            titleRow.add(elastic(), AstRow.FILL);   // 弹性填充（操作区右推）
            mountExtra();              // W17-T4：附加区注册表回挂（V1 预留位转正）
            header.add(titleRow);
            panel.add(header, BorderLayout.NORTH);
            contentHolder.add(item.content, BorderLayout.CENTER);
            panel.add(contentHolder, BorderLayout.CENTER);
        }

        /** 页头附加区换装（页卡装配与 {@code setPageExtra} 共用单通道）：摘旧挂、按注册
         *  表回挂新件（titleRow 尾部自然宽——弹性填充左推，业务件自备尺寸）。 */
        void mountExtra() {
            if (extraHost != null) {
                titleRow.remove(extraHost);
                extraHost = null;
            }
            JComponent ex = pageExtras.get(item.id);
            if (ex != null) {
                titleRow.add(ex);
                extraHost = ex;
            }
            titleRow.revalidate();
            titleRow.repaint();
        }

        /** 主题刷新（页标题字/墨、面板底色）。 */
        void applyTheme(Theme t) {
            panel.setBackground(t.getFillBlank());
            contentHolder.setBackground(t.getFillBlank());
            titleLabel.setFont(t.getFontSubtitle());
            titleLabel.setForeground(t.getTextPrimary());
        }
    }

    /** 折叠图标列项：图标居中 32×32 单元，当前页所在分支高亮。 */
    private final class RailIcon extends org.swelement.framework.AstAbstractComponent {
        private final NavItem item;
        private boolean hovered;
        private AstIcon idleIcon;
        private AstIcon activeIcon;

        RailIcon(NavItem item) {
            this.item = item;
            setPreferredSize(new Dimension(railWidth(), theme().getControlHeight(SizeTier.DEFAULT)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(item.title);
            refreshTheme();
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
                @Override public void mousePressed(MouseEvent e) {
                    if (!isEnabled()) return;
                    if (item.children.isEmpty() && item.content != null) {
                        showPage(item.id);          // 叶子：直接换页
                    } else {
                        setCollapsed(false);        // 组节点：回展宽版侧栏再选
                    }
                }
            });
        }

        /** 主题/激活墨刷新（applyTheme 与构造共用）。 */
        void refreshTheme() {
            idleIcon = new AstIcon(iconType(), theme().getTextRegular(), 16);
            activeIcon = new AstIcon(iconType(), railActiveInk(), 16);
            repaint();
        }

        /** 图标键（未设回退 MORE 三点）。 */
        private AstIcon.Type iconType() { return item.icon != null ? item.icon : AstIcon.Type.MORE; }

        /** 激活态背景（AstMenu.activeFill 同式）。 */
        private Color activeFill() { return AstShellPage.this.railActiveFillForTest(); }

        /** 激活图标墨：primary 对激活底派生 ≥3:1（图标为非文字元素，WCAG 1.4.11）。 */
        private Color railActiveInk() { return AstShellPage.this.railActiveInkForTest(); }

        /** 本项是否处于当前页路径（祖先或自身）→ 高亮。 */
        private boolean isActive() {
            PageCard pc = currentPageId != null ? pages.get(currentPageId) : null;
            if (pc == null) return false;
            for (NavItem p : pc.path) {
                if (p == item) return true;
            }
            return false;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            boolean active = isActive();
            g2.setColor(active ? activeFill() : (hovered ? theme().getFillBase() : theme().getFillBlank()));
            g2.fillRect(0, 0, getWidth(), getHeight());
            Icon ic = active ? activeIcon : idleIcon;
            ic.paintIcon(this, g2, (getWidth() - 16) / 2, (getHeight() - 16) / 2);
            g2.dispose();
        }

        @Override protected void selfCheck() { }
    }

    // ==================== 主题 ====================

    /** 主题全量取色刷新（构造 + onThemeUpdated 共用）。 */
    private void applyTheme() {
        Theme t = theme();
        topbar.setBackground(t.getFillBase());
        topbar.setLineColor(t.getBorderBase());
        titleLabel.setFont(t.getFontTitle());
        titleLabel.setForeground(t.getTextPrimary());
        titleLabel.setText(productTitle());
        collapseBtn.setIcon(new AstIcon(AstIcon.Type.MENU, t.getTextRegular(), 16));
        sidebar.setBackground(t.getFillBlank());
        sidebar.setLineColor(t.getBorderBase());
        rail.setBackground(t.getFillBlank());
        menuHolder.setBackground(t.getFillBlank());
        if (menuScroll != null) {
            menuScroll.setBackground(t.getFillBlank());
            menuScroll.getViewport().setBackground(t.getFillBlank());
        }
        contentStack.setBackground(t.getFillBlank());
        if (directWrap != null) directWrap.setBackground(t.getFillBlank());
        for (RailIcon ri : railIcons) ri.refreshTheme();
        for (PageCard pc : pages.values()) pc.applyTheme(t);
        repaint();
    }

    /**
     * 自绘 1px 分隔线面板：底边/右缘 {@code borderBase} 细线<b>不占布局 insets</b>
     * （对比 MatteBorder 会把 1px 计入 insets，使顶栏高/侧栏宽偏离 token 派生值——
     * 顶栏高须严格等于 getControlHeight(DEFAULT)+2×getSpaceSm()，侧栏折叠宽严格等于
     * getControlHeight(DEFAULT)）。视觉与 AstSplit 分隔线同色同宽（borderBase/1px）。
     */
    private static final class LinePanel extends JPanel {
        /** 底边分隔线（顶栏）。 */
        static final int EDGE_BOTTOM = 0;
        /** 右缘分隔线（侧栏）。 */
        static final int EDGE_EAST = 1;

        private final int edge;
        private Color line = Color.WHITE;

        LinePanel(LayoutManager lm, int edge) {
            super(lm);
            this.edge = edge;
            setOpaque(true);
        }

        /** 分隔线着色（applyTheme 注入 borderBase）。 */
        void setLineColor(Color c) { line = c; }

        @Override protected void paintComponent(Graphics g) {
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(line);
            if (edge == EDGE_BOTTOM) g.drawLine(0, getHeight() - 1, getWidth() - 1, getHeight() - 1);
            else g.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight() - 1);
        }
    }

    /** 主题切换：全 token 重取色 + 重绘。 */
    @Override protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        applyTheme();
    }

    // ==================== 自检探针（包私有：绘制与断言同源，防两套算法漂移） ====================

    /** 自检探针：当前菜单实例。 */
    AstMenu menuForTest() { return menu; }
    /** 自检探针：顶栏面板。 */
    JPanel topbarForTest() { return topbar; }
    /** 自检探针：侧栏面板。 */
    JPanel sidebarForTest() { return sidebar; }
    /** 自检探针：折叠图标列面板。 */
    JPanel railForTest() { return rail; }
    /** 自检探针：宽版菜单卡宿主。 */
    JPanel menuHolderForTest() { return menuHolder; }
    /** 自检探针：内容栈。 */
    JPanel contentStackForTest() { return contentStack; }
    /** 自检探针：产品名标签。 */
    JLabel productLabelForTest() { return titleLabel; }
    /** 自检探针：折叠切换钮。 */
    AstButton collapseButtonForTest() { return collapseBtn; }
    /** 自检探针：指定页面包屑。 */
    AstBreadcrumb breadcrumbForTest(String id) {
        PageCard pc = pages.get(id);
        return pc != null ? pc.breadcrumb : null;
    }
    /** 自检探针：指定页标题标签。 */
    JLabel pageTitleForTest(String id) {
        PageCard pc = pages.get(id);
        return pc != null ? pc.titleLabel : null;
    }
    /** 自检探针：指定页卡面板。 */
    JPanel pagePanelForTest(String id) {
        PageCard pc = pages.get(id);
        return pc != null ? pc.panel : null;
    }
    /** 自检探针：指定页页头。 */
    AstColumn headerForTest(String id) {
        PageCard pc = pages.get(id);
        return pc != null ? pc.header : null;
    }
    /** 自检探针：指定页标题行。 */
    AstRow titleRowForTest(String id) {
        PageCard pc = pages.get(id);
        return pc != null ? pc.titleRow : null;
    }
    /** 自检探针：指定页内容宿主。 */
    JPanel contentHolderForTest(String id) {
        PageCard pc = pages.get(id);
        return pc != null ? pc.contentHolder : null;
    }
    /** 自检探针：图标列激活底（RailIcon 绘制同源：AstMenu.activeFill 同式）。 */
    Color railActiveFillForTest() {
        return theme().isDark() ? theme().getFillLight() : theme().getPrimaryFillTint();
    }
    /** 自检探针：图标列激活墨（RailIcon 绘制同源：primary 派生 ≥3:1）。 */
    Color railActiveInkForTest() {
        return ElementTheme.ensureContrast(theme().getPrimary(), railActiveFillForTest(), 3.0f);
    }

    // ==================== 自检 ====================

    /**
     * 自检：守卫 / 顶栏装配 / 菜单树→AstMenu / showPage 换页与面包屑路径 / onPageChanged /
     * 未知 id IAE / setContent 直内容互斥 / 折叠切换 / 间距 token 派生值 / 菜单真实点击接线 /
     * 双主题对比度 / 整壳渲染烟雾（真实窗口）/ W17-T4 动态页树 add·removePage 与 extra 槽。
     */
    @Override protected void selfCheck() {
        // ---- 0. 守卫（构造参数与入参防御）----
        boolean threw = false;
        try { new NavItem(null, "t", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "NavItem(null id) 应 IAE"; threw = false;
        try { new NavItem("", "t", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "NavItem(空 id) 应 IAE"; threw = false;
        try { new NavItem("id", null, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "NavItem(null title) 应 IAE"; threw = false;
        try { new NavItem("id", "t", null).child(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "NavItem.child(null) 应 IAE"; threw = false;
        AstShellPage bare = new AstShellPage();
        try { bare.setNav(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setNav(null) 应 IAE"; threw = false;
        try { bare.setNav(Arrays.asList((NavItem) null)); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setNav(含 null 元素) 应 IAE"; threw = false;
        try {
            bare.setNav(Arrays.asList(new NavItem("a", "甲", null), new NavItem("a", "乙", null)));
        } catch (IllegalArgumentException e) {
            threw = String.valueOf(e.getMessage()).contains("a");
        }
        assert threw : "setNav(重复 id) 应 IAE 附 id"; threw = false;
        try { bare.setContent(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setContent(null) 应 IAE"; threw = false;
        try { bare.setTitle(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTitle(null) 应 IAE"; threw = false;
        try { bare.setOnPageChanged(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setOnPageChanged(null) 应 IAE"; threw = false;
        try { bare.showPage(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "showPage(null) 应 IAE";
        // 默认产品名（i18n shell.title.default）
        assert "中后台工作台".equals(bare.productLabelForTest().getText())
                : "未 setTitle 时产品名应为 i18n 默认, got " + bare.productLabelForTest().getText();

        // ---- 1. 装配（真实窗口）----
        final JLabel homeContent = new JLabel("首页内容");
        final JLabel permContent = new JLabel("权限内容");
        final JLabel logContent = new JLabel("日志内容");
        final JLabel aboutContent = new JLabel("关于内容");
        final List<NavItem> nav = Arrays.asList(
                new NavItem("home", "首页", homeContent).icon(AstIcon.Type.SETTING),
                new NavItem("sys", "系统", null).icon(AstIcon.Type.SETTING)
                        .child(new NavItem("perm", "权限", permContent))
                        .child(new NavItem("log", "日志", logContent)),
                new NavItem("about", "关于", aboutContent));
        final JLabel directContent = new JLabel("直内容");
        final JFrame[] frameHolder = new JFrame[1];
        final AstShellPage[] shellHolder = new AstShellPage[1];
        final List<String> fired = new ArrayList<String>();
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame f = new JFrame("AstShellPage SC");
                f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                AstShellPage sh = new AstShellPage();
                sh.setOnPageChanged(new Consumer<String>() {
                    @Override public void accept(String id) { fired.add(id); }
                });
                sh.setUserArea(new JLabel("USER"));
                sh.setTitle("演示控制台");
                sh.setNav(nav);
                f.setContentPane(sh);
                f.setSize(1000, 640);
                f.setVisible(true);
                frameHolder[0] = f;
                shellHolder[0] = sh;
            }});
            final AstShellPage shell = shellHolder[0];
            final JFrame f = frameHolder[0];

            // ---- 2. 自动首页 + onPageChanged 初发 ----
            assert "home".equals(shell.getCurrentPageId())
                    : "setNav 后应自动落 DFS 首叶 home, got " + shell.getCurrentPageId();
            assert fired.equals(Arrays.asList("home"))
                    : "自动首页应触发一次 onPageChanged, got " + fired;
            assert homeContent.isVisible() : "自动首页内容应可见";

            // ---- 3. 顶栏装配（高度/产品名/折叠钮/userArea/底色边框）----
            int expectTopH = theme().getControlHeight(SizeTier.DEFAULT) + 2 * theme().getSpaceSm();
            assert shell.topbarForTest().getHeight() == expectTopH
                    : "顶栏高应=控件高+2×sm=" + expectTopH + ", got " + shell.topbarForTest().getHeight();
            assert "演示控制台".equals(shell.productLabelForTest().getText())
                    : "产品名应=setTitle 值, got " + shell.productLabelForTest().getText();
            assert theme().getFontTitle().equals(shell.productLabelForTest().getFont())
                    : "产品名字体应为 fontTitle";
            assert theme().getTextPrimary().equals(shell.productLabelForTest().getForeground())
                    : "产品名墨色应为 textPrimary";
            assert shell.topbarForTest().getBackground().equals(theme().getFillBase())
                    : "顶栏底色应为 fillBase";
            assert shell.collapseButtonForTest() != null && shell.collapseButtonForTest().isEnabled()
                    : "折叠钮应在位且可用";
            assert "USER".equals(((JLabel) ((java.awt.Container) ((java.awt.Container)
                    shell.topbarForTest().getComponent(0)).getComponent(3)).getComponent(0)).getText())
                    : "userArea 应挂入顶栏右区";

            // ---- 4. 菜单树 → AstMenu（项数/竖向/手风琴/二级展开）----
            AstMenu m = shell.menuForTest();
            assert m != null : "setNav 后应构建 AstMenu";
            assert m.getMode() == AstMenu.Mode.VERTICAL.ordinal() : "菜单应为竖向模式";
            assert m.isUniqueOpen() : "侧栏菜单应为手风琴（unique-open）";
            // 收起态首选高 = 3 项 × 父行高 40（AstMenu.ROW_H=40，其私有常量数值锚定）
            assert m.getPreferredSize().height == 3 * 40
                    : "菜单收起态高应=3×40, got " + m.getPreferredSize().height;
            m.toggleExpanded(1);
            final AstMenu m879 = m;
            AwaitUtil.edtAwait(() -> m879.getAnimationProgress("expand_1") > 0.99f, 3000, "shell menu expand_1 animation done");
            assert m.isExpanded(1) : "「系统」组应展开";
            // 展开态首选高 = 3×40 + 2 子项 × 36（AstMenu.SUB_ROW_H=36 数值锚定）
            assert Math.abs(m.getPreferredSize().height - (3 * 40 + 2 * 36)) <= 1
                    : "菜单展开态高应含 2 子行, got " + m.getPreferredSize().height;

            // ---- 5. showPage 换页 + 面包屑路径逐级 + 菜单选中联动 ----
            shell.showPage("log");
            assert "log".equals(shell.getCurrentPageId()) : "showPage(log) 后当前页应为 log";
            assert m.getActiveIndex() == 1 && m.getActiveSubIndex() == 1
                    : "showPage 应联动菜单选中 (1,1), got (" + m.getActiveIndex()
                      + "," + m.getActiveSubIndex() + ")";
            assert shell.breadcrumbForTest("log").getItems()
                    .equals(Arrays.asList("演示控制台", "系统", "日志"))
                    : "log 面包屑应为 产品名›系统›日志, got "
                      + shell.breadcrumbForTest("log").getItems();
            assert shell.pagePanelForTest("log").isVisible() && !shell.pagePanelForTest("home").isVisible()
                    : "内容栈应换卡（CardLayout 卡可见性翻转）, log="
                      + shell.pagePanelForTest("log").isVisible()
                      + " home=" + shell.pagePanelForTest("home").isVisible();
            assert "日志".equals(shell.pageTitleForTest("log").getText())
                    : "页标题应为 NavItem 标题";
            assert theme().getFontSubtitle().equals(shell.pageTitleForTest("log").getFont())
                    : "页标题字体应为 fontSubtitle";
            shell.showPage("home");
            assert shell.breadcrumbForTest("home").getItems()
                    .equals(Arrays.asList("演示控制台", "首页"))
                    : "home 面包屑应为 产品名›首页, got " + shell.breadcrumbForTest("home").getItems();
            assert m.getActiveIndex() == 0 && m.getActiveSubIndex() == -1
                    : "home 选中应回 (0,-1)";
            // onPageChanged：仅实际变化触发；同 id 重复不触发
            assert fired.equals(Arrays.asList("home", "log", "home"))
                    : "页变化回调序列应为 [home, log, home], got " + fired;
            shell.showPage("home");
            assert fired.size() == 3 : "同 id 重复 showPage 不得触发回调, got " + fired;

            // ---- 6. 未知 id IAE 附值 ----
            threw = false;
            try { shell.showPage("ghost"); } catch (IllegalArgumentException e) {
                threw = String.valueOf(e.getMessage()).contains("ghost");
            }
            assert threw : "showPage(未知 id) 应 IAE 附 id";

            // ---- 7. 间距 token 派生值断言（整页边距 md / 页头距 sm / 页头内距 xs）----
            java.awt.Insets pin = shell.pagePanelForTest("log").getInsets();
            assert pin.top == theme().getSpaceMd() && pin.left == theme().getSpaceMd()
                    && pin.bottom == theme().getSpaceMd() && pin.right == theme().getSpaceMd()
                    : "整页四边距应=md(" + theme().getSpaceMd() + "), got " + pin;
            int vgap = shell.contentHolderForTest("log").getY()
                    - (shell.headerForTest("log").getY() + shell.headerForTest("log").getHeight());
            assert vgap == theme().getSpaceSm()
                    : "页头与内容间距应=sm(" + theme().getSpaceSm() + "), got " + vgap;
            int hgap = shell.titleRowForTest("log").getY()
                    - (shell.breadcrumbForTest("log").getY()
                            + shell.breadcrumbForTest("log").getHeight());
            assert hgap == theme().getSpaceXs()
                    : "面包屑与标题行间距应=xs(" + theme().getSpaceXs() + "), got " + hgap;

            // ---- 8. 折叠切换（侧栏宽 32 ↔ 200 / 双态卡可见性 / tooltip 随态）----
            shell.setCollapsed(true);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.validate(); }});
            assert shell.isCollapsed() : "折叠态应置位";
            assert shell.sidebarForTest().getWidth() == theme().getControlHeight(SizeTier.DEFAULT)
                    : "折叠侧栏宽应=getControlHeight(DEFAULT)="
                      + theme().getControlHeight(SizeTier.DEFAULT)
                      + ", got " + shell.sidebarForTest().getWidth();
            assert shell.railForTest().isVisible() && !shell.menuHolderForTest().isVisible()
                    : "折叠应切换到图标列卡";
            assert AstMessages.get("shell.expand").equals(shell.collapseButtonForTest().getToolTipText())
                    : "折叠态 tooltip 应为展开文案, got " + shell.collapseButtonForTest().getToolTipText();
            shell.setCollapsed(false);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.validate(); }});
            assert !shell.isCollapsed() : "回展后折叠态应复位";
            assert shell.sidebarForTest().getWidth() == WIDE_NAV_WIDTH
                    : "回展侧栏宽应=" + WIDE_NAV_WIDTH + ", got " + shell.sidebarForTest().getWidth();
            assert shell.menuHolderForTest().isVisible() && !shell.railForTest().isVisible()
                    : "回展应切回宽版菜单卡";

            // ---- 9. setContent 直内容互斥（后设生效）----
            shell.setContent(directContent);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.validate(); }});
            assert !shell.sidebarForTest().isVisible() : "直内容模式侧栏应整体隐藏";
            assert !shell.collapseButtonForTest().isEnabled() : "直内容模式折叠钮应禁用";
            assert directContent.isVisible() : "直内容应铺满内容区";
            assert shell.getCurrentPageId() == null : "直内容模式当前页应置 null";
            assert shell.breadcrumbForTest("log") == null : "直内容模式页卡应清空";
            AstMenu oldMenu = shell.menuForTest();
            shell.setNav(nav);    // 再后设 → 菜单模式恢复（同一 NavItem 树重挂）
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.validate(); }});
            assert shell.sidebarForTest().isVisible() : "再 setNav 后侧栏应恢复";
            assert shell.collapseButtonForTest().isEnabled() : "再 setNav 后折叠钮应恢复可用";
            assert "home".equals(shell.getCurrentPageId()) : "再 setNav 应重新自动落首叶页";
            assert shell.menuForTest() != null && shell.menuForTest() != oldMenu
                    : "AstMenu 无清空 API，setNav 应重建新实例";

            // ---- 10. 菜单真实点击接线（展开态子行点击 → showPage → 回调）----
            m = shell.menuForTest();
            m.toggleExpanded(1);
            final AstMenu m977 = m;
            AwaitUtil.edtAwait(() -> m977.getAnimationProgress("expand_1") > 0.99f, 3000, "shell menu re-expand animation done");
            final AstMenu mm = m;
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                mm.doLayout();
                // 第 1 项（系统）父行 y=[40,80)，子块起 80：权限子行中心 y=80+36/2=98
                mm.dispatchEvent(new MouseEvent(mm, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 98, 1, false));
            }});
            long deadline = System.currentTimeMillis() + 2000;
            while (!"perm".equals(shell.getCurrentPageId())
                    && System.currentTimeMillis() < deadline) {
                try { Thread.sleep(10); } catch (InterruptedException ignore) {}
            }
            assert "perm".equals(shell.getCurrentPageId())
                    : "点击菜单子行应经 action 接线换页 perm, got " + shell.getCurrentPageId();
            assert "perm".equals(fired.get(fired.size() - 1))
                    : "菜单点击换页应触发回调, got " + fired;
            assert m.getActiveIndex() == 1 && m.getActiveSubIndex() == 0
                    : "点击后菜单选中应为 (1,0)";

            // ---- 11. 双主题对比度（顶栏/页标题/图标列墨）。切换 + 断言在 EDT 上（线程契约 §6.2）：
            //      整壳窗口开着，主线程切换会被投递、theme() 读到旧主题 ----
            final String savedTheme = theme().getName();
            try {
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        for (String tn : new String[]{"element-light", "element-dark"}) {
                            org.swelement.core.theme.ThemeManager.setCurrent(tn);
                            assertContrast(theme().getTextPrimary(), theme().getFillBase(),
                                    tn + " 顶栏产品名 on fillBase");
                            assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                                    tn + " 页标题 on fillBlank");
                            assertContrast(theme().getTextRegular(), theme().getFillBlank(),
                                    tn + " 图标列常态墨 on fillBlank", 3.0f);
                            assertContrast(shell.railActiveInkForTest(), shell.railActiveFillForTest(),
                                    tn + " 图标列激活墨 on 激活底", 3.0f);
                        }
                    } finally {
                        org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
                    }
                }});
            } catch (java.lang.reflect.InvocationTargetException | InterruptedException e) {
                throw new RuntimeException(e);
            }
            assert savedTheme.equals(theme().getName()) : "对比度矩阵后主题现场应恢复";

            // ---- 12. 整壳渲染烟雾（真实窗口 + 离屏全绘 + 折叠态变体）----
            try { Thread.sleep(150); } catch (InterruptedException ignore) {}
            paintAndCheckInk(shell);
            shell.setCollapsed(true);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.validate(); }});
            try { Thread.sleep(150); } catch (InterruptedException ignore) {}
            paintAndCheckInk(shell);
            shell.setCollapsed(false);

            // ---- 13. W17-T4：动态页树 addPage/removePage + extra 槽 setPageExtra ----
            int firedBefore13 = fired.size();
            shell.addPage("sys", new NavItem("audit", "审计", new JLabel("审计内容"))
                    .icon(AstIcon.Type.SETTING));
            assert shell.pagePanelForTest("audit") != null : "addPage 后新页应注册";
            assert "perm".equals(shell.getCurrentPageId()) && fired.size() == firedBefore13
                    : "addPage 重建应保持当前页且不触发页变化回调";
            shell.showPage("audit");
            assert "audit".equals(shell.getCurrentPageId()) : "addPage 后应可 showPage";
            assert shell.breadcrumbForTest("audit").getItems()
                    .equals(Arrays.asList("演示控制台", "系统", "审计"))
                    : "新页面包屑应含父级路径, got " + shell.breadcrumbForTest("audit").getItems();
            assert shell.menuForTest().getActiveIndex() == 1
                    && shell.menuForTest().getActiveSubIndex() == 2
                    : "新页菜单选中应联动 (1,2), got (" + shell.menuForTest().getActiveIndex()
                      + "," + shell.menuForTest().getActiveSubIndex() + ")";
            firedBefore13 = fired.size();
            // addPage 守卫
            threw = false;
            try { shell.addPage("ghost", new NavItem("x1", "x", new JLabel())); }
            catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("ghost"); }
            assert threw : "addPage 未知 parentId 应 IAE 附 id"; threw = false;
            try { shell.addPage("sys", new NavItem("audit", "重复", new JLabel())); }
            catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("audit"); }
            assert threw : "addPage 重复 id 应 IAE 附 id"; threw = false;
            try { shell.addPage("sys", new NavItem("x2", "x", null)); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "addPage 纯组节点（无内容）应 IAE"; threw = false;
            try { shell.addPage("sys", null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "addPage(null item) 应 IAE"; threw = false;
            try { shell.addPage(null, new NavItem("x3", "x", new JLabel())); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "addPage(null parentId) 应 IAE";
            // extra 槽：挂载 + 重建存活 + 清除 + 守卫
            javax.swing.JLabel extra17 = new javax.swing.JLabel("EXTRA-17");
            shell.setPageExtra("audit", extra17);
            assert java.util.Arrays.asList(shell.titleRowForTest("audit").getComponents()).contains(extra17)
                    : "extra 应挂载对应页页头标题行";
            shell.addPage("home", new NavItem("homesub", "首页子", new JLabel("首页子内容")));
            assert java.util.Arrays.asList(shell.titleRowForTest("audit").getComponents()).contains(extra17)
                    : "addPage 重建后既有 extra 应存活（注册表回挂）";
            assert shell.pagePanelForTest("homesub") != null : "挂到叶页的子项应注册为页";
            shell.showPage("home");
            assert "home".equals(shell.getCurrentPageId()) : "叶页加子项后父页仍应可 showPage";
            firedBefore13 = fired.size();   // showPage(home) 已入账——此后移除非当前页不得再触发
            shell.removePage("homesub");
            assert shell.pagePanelForTest("homesub") == null : "removePage 后页应注销";
            assert "home".equals(shell.getCurrentPageId()) : "移除非当前页不得换页";
            assert fired.size() == firedBefore13 : "移除非当前页不得触发页变化回调";
            // 移除当前页：退到父级（组无内容 → DFS 首页）
            shell.showPage("audit");
            firedBefore13 = fired.size();
            shell.removePage("audit");
            assert shell.pagePanelForTest("audit") == null : "移除当前页后应注销";
            assert "home".equals(shell.getCurrentPageId()) : "移除当前页应退到首页（父级 sys 为组）";
            assert fired.size() == firedBefore13 + 1 && "home".equals(fired.get(fired.size() - 1))
                    : "退页应触发一次页变化回调";
            threw = false;
            try { shell.setPageExtra("audit", new javax.swing.JLabel()); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "已移除页的 extra 写口应 IAE（unknown page id）";
            // 移除当前页：退到父级页（父级含内容）——重挂叶页子项再测父级页退路
            shell.addPage("home", new NavItem("homesub", "首页子", new JLabel("首页子内容")));
            shell.setPageExtra("homesub", new javax.swing.JLabel("EXTRA-SUB"));
            shell.showPage("homesub");
            shell.removePage("homesub");
            assert "home".equals(shell.getCurrentPageId())
                    : "移除当前页应退到父级页（home 含内容）";
            assert java.util.Arrays.asList(shell.titleRowForTest("home").getComponents())
                    .contains(extra17) == false : "home 的 extra 未设应不挂载";
            // 移除当前页：深子树退页（W18-T5）——当前页在被摘组节点（sys）的隔代子项
            // （perm 的子页 permsub，隔代深度的子树内页）：subtreeContainsId 递归口径 +
            // 退 DFS 首页 + 一次回调（摘祖组而非当前页本身）
            shell.addPage("perm", new NavItem("permsub", "权限子", new JLabel("权限子内容")));
            shell.showPage("permsub");
            assert "permsub".equals(shell.getCurrentPageId()) : "深子树钉前置：孙页应可 show";
            firedBefore13 = fired.size();
            shell.removePage("sys");
            assert shell.pagePanelForTest("perm") == null && shell.pagePanelForTest("permsub") == null
                    : "摘祖组应注销整棵子树（sys 下 perm 与隔代子项 permsub）";
            assert "home".equals(shell.getCurrentPageId())
                    : "当前页在被摘组节点隔代子项深处应退 DFS 首页（subtreeContainsId 递归）, got "
                      + shell.getCurrentPageId();
            assert fired.size() == firedBefore13 + 1 && "home".equals(fired.get(fired.size() - 1))
                    : "深子树退页应触发一次页变化回调";
            // 自检现场恢复（本钉摘掉 perm 后，后续 extra 守卫钉需要 perm/sys 在档）：
            // addPage/removePage 会原地改 NavItem 树（nav 列表指向的节点已被摘除），
            // 复用旧 nav 列表 setNav 恢复不回 perm——须按原结构重建全新 NavItem 树
            shell.setNav(java.util.Arrays.asList(
                    new NavItem("home", "首页", new JLabel("首页内容")).icon(AstIcon.Type.SETTING),
                    new NavItem("sys", "系统", null).icon(AstIcon.Type.SETTING)
                            .child(new NavItem("perm", "权限", new JLabel("权限内容")))
                            .child(new NavItem("log", "日志", new JLabel("日志内容"))),
                    new NavItem("about", "关于", new JLabel("关于内容"))));
            assert shell.pagePanelForTest("perm") != null : "setNav 恢复后 perm 应在档";
            // 移除守卫
            threw = false;
            try { shell.removePage("ghost"); } catch (IllegalArgumentException e) {
                threw = String.valueOf(e.getMessage()).contains("ghost");
            }
            assert threw : "removePage 未知 id 应 IAE 附 id"; threw = false;
            try { shell.removePage(null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "removePage(null) 应 IAE";
            // extra 守卫与清除
            threw = false;
            try { shell.setPageExtra("sys", new javax.swing.JLabel()); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "组节点（无内容）extra 写口应 IAE"; threw = false;
            try { shell.setPageExtra("ghost", new javax.swing.JLabel()); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "unknown id extra 写口应 IAE";
            javax.swing.JLabel permExtra17 = new javax.swing.JLabel("EXTRA-PERM");
            shell.setPageExtra("perm", permExtra17);
            assert java.util.Arrays.asList(shell.titleRowForTest("perm").getComponents()).contains(permExtra17)
                    : "extra 应挂 perm 页";
            shell.setPageExtra("perm", null);
            assert !java.util.Arrays.asList(shell.titleRowForTest("perm").getComponents()).contains(permExtra17)
                    : "setPageExtra(null) 应清除挂载";
            // 直内容模式 ISE 守卫（MasterDetail requireMemoryMode 先例）
            AstShellPage bare17 = new AstShellPage();
            threw = false;
            try { bare17.addPage("a", new NavItem("b", "b", new JLabel())); }
            catch (IllegalStateException e) { threw = true; }
            assert threw : "直内容模式 addPage 应 ISE"; threw = false;
            try { bare17.removePage("a"); } catch (IllegalStateException e) { threw = true; }
            assert threw : "直内容模式 removePage 应 ISE"; threw = false;
            try { bare17.setPageExtra("a", new javax.swing.JLabel()); } catch (IllegalStateException e) { threw = true; }
            assert threw : "直内容模式 setPageExtra 应 ISE";
            // 全移空：唯一页移除后无页（首页 fallback 落空 → currentPageId null）
            final AstShellPage[] sp17h = {null};
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstShellPage sp = new AstShellPage();
                sp.setNav(Arrays.asList(
                        new NavItem("p1", "唯一", new JLabel("一")),
                        new NavItem("grp", "组", null)
                                .child(new NavItem("p2", "子页", new JLabel("二")))));
                sp17h[0] = sp;
            }});
            final AstShellPage sp17 = sp17h[0];
            assert "p1".equals(sp17.getCurrentPageId()) : "前提：自动落首叶 p1";
            sp17.showPage("p2");
            assert "p2".equals(sp17.getCurrentPageId()) : "前提：组内子页可寻址";
            sp17.removePage("p2");
            assert "p1".equals(sp17.getCurrentPageId())
                    : "移除 p2 后应退到 DFS 首页（父级 grp 为组）, got " + sp17.getCurrentPageId();
            sp17.removePage("p1");
            assert sp17.getCurrentPageId() == null : "全部页移除后应无页, got " + sp17.getCurrentPageId();
            threw = false;
            try { sp17.showPage("p1"); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "空树 showPage 应 IAE（unknown page id）";
        } catch (Throwable t) {
            err[0] = t;
        } finally {
            if (frameHolder[0] != null) frameHolder[0].dispose();
        }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- A5：页变化回调多播（onPageChanged；样板同 AstInputNumber；
        //      触发走 setNav 自动落首叶 + showPage 翻页用户路径）----
        {
            final AstShellPage[] a5shell = {null};
            final List<String> a5order = new ArrayList<String>();
            final java.util.function.Consumer<String> a5s1 = new Consumer<String>() {
                /** 收听。 */
                @Override public void accept(String id) { a5order.add("一:" + id); }
            };
            final java.util.function.Consumer<String> a5s2 = new Consumer<String>() {
                /** 收听。 */
                @Override public void accept(String id) { a5order.add("二:" + id); }
            };
            final Throwable[] a5err = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    AstShellPage sp = new AstShellPage();
                    sp.addPageChangeListener(a5s1);
                    sp.addPageChangeListener(a5s2);
                    // 先挂回调再 setNav：自动落 DFS 首叶触发链不变（双监听都收）
                    sp.setNav(Arrays.asList(
                            new NavItem("p1", "页一", new JLabel("一")),
                            new NavItem("p2", "页二", new JLabel("二"))));
                    a5shell[0] = sp;
                }});
                final AstShellPage sp = a5shell[0];
                assert "p1".equals(sp.getCurrentPageId()) : "A5 前提：setNav 应自动落 DFS 首叶 p1";
                assert a5order.equals(Arrays.asList("一:p1", "二:p1"))
                        : "① 自动落首叶双监听注册序触发: " + a5order;
                // showPage 翻页双监听
                sp.showPage("p2");
                assert a5order.equals(Arrays.asList("一:p1", "二:p1", "一:p2", "二:p2"))
                        : "① showPage 翻页双监听触发: " + a5order;
                // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
                a5order.clear();
                sp.removePageChangeListener(a5s1);
                sp.removePageChangeListener(a5s1);
                sp.removePageChangeListener(null);
                sp.removePageChangeListener(id -> {});
                sp.showPage("p1");
                assert a5order.equals(Arrays.asList("二:p1")) : "③ remove 幂等后仅 s2: " + a5order;
                // 同 id 重复 showPage 不触发（触发链不变）
                sp.showPage("p1");
                assert a5order.size() == 1 : "同 id 重复 showPage 不得触发: " + a5order;
                // ④ add(null) IAE
                boolean a5threw = false;
                try { sp.addPageChangeListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
                assert a5threw : "④ addPageChangeListener(null) 应抛 IAE";
                // ⑤ 旧 setter 回归：null IAE 原样（文首已断言）；legacy 先/多播后
                a5order.clear();
                sp.setOnPageChanged(new Consumer<String>() {
                    /** 收听。 */
                    @Override public void accept(String id) { a5order.add("旧:" + id); }
                });
                sp.showPage("p2");
                assert a5order.equals(Arrays.asList("旧:p2", "二:p2")) : "⑤ legacy 先/多播后: " + a5order;
            } catch (Throwable t) {
                a5err[0] = t;
            }
            if (a5err[0] != null) throw new RuntimeException(a5err[0]);
        }
        System.out.println("AstShellPage self-check OK");
    }

    /**
     * 烟雾渲染辅助：整壳离屏全绘不抛异常且有墨迹（非全透明像素 > 1000）。
     */
    private static void paintAndCheckInk(AstShellPage shell) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(shell.getWidth(), 100), Math.max(shell.getHeight(), 100),
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { shell.paint(g); } finally { g.dispose(); }
        int ink = 0;
        for (int y = 0; y < img.getHeight(); y += 4) {
            for (int x = 0; x < img.getWidth(); x += 4) {
                if ((img.getRGB(x, y) >>> 24) != 0) ink++;
            }
        }
        assert ink > 1000 : "整壳渲染应有实质墨迹, sampled=" + ink;
    }

    /** 自检入口：运行 selfCheck。 */
    public static void main(String[] args) { new AstShellPage().selfCheck(); }
}
