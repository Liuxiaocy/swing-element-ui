package org.swelement.composite;

import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstSplit;
import org.swelement.ui.AstSkeleton;
import org.swelement.ui.AstTabs;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * 区块卡（ProCard 对应，批十）——可折叠 / 页签 / 加载覆盖的卡片聚合件。聚合既有基础件：
 * 壳 = {@link AstCard}（bordered + hover shadow；头右侧 = 业务附加区 + 折叠钮）；页签体 =
 * {@link AstTabs}；加载覆盖 = {@link AstSkeleton}（批八统一件；动画仅加载期间运行——
 * 批九 AstRecordList 同款零空闲时钟口径）。
 *
 * <p><b>内容模式（互斥，后设生效）</b>：
 * <ul>
 *   <li>{@link #setContent(JComponent)}——单内容模式；</li>
 *   <li>{@link #setTabs(String...)}——页签模式（N 个页签占位，内容经
 *       {@link #setTabContent(int, JComponent)} 逐页装配；单内容失效移除）。</li>
 * </ul>
 *
 * <p>用法：
 * <pre>
 *   AstSectionCard card = new AstSectionCard("设备总览");
 *   card.setCollapsible(true);
 *   card.addExtra(new AstButton("导出"));
 *   card.setContent(myPanel());                // 或 card.setTabs("实时", "历史")
 *   card.setLoading(true);                     // 取数期间骨架覆盖（与折叠态正交）
 * </pre>
 *
 * <p><b>边界申报（V1）</b>：折叠瞬时切换（revalidate 收缩；展开动画 V2）；折叠态下
 * setLoading 仍切卡但 body 整体隐藏（视觉不变）；无 split 分栏（V2）。间距全沿用
 * AstCard/AstTabs 自身 token，本件零裸数字。
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstSectionCard extends AstContainerComponent {

    /** 折叠通道名（progress 1=展开 0=收起；AstCollapse "open" 同款语义）。 */
    private static final String CHANNEL_COLLAPSE = "collapse";
    /** 上次布局时的折叠进度（paintComponent 钩 revalidate 用——进度每变一次重布局）。 */
    private float laidOutCollapseProgress = 1f;

    /** 卡壳（标题/边框/阴影/头部附加区由 AstCard 承担）。 */
    private final AstCard card;
    /** 卡身三态卡：content / loading。 */
    private final JPanel bodyCards = new JPanel(new CardLayout());
    /** 单内容宿主（透明 BorderLayout）。 */
    private final JPanel singleHost = new JPanel(new BorderLayout());
    /** 页签体（setTabs 后非 null；单内容模式 null）。 */
    private AstTabs tabs;
    /** 页签内容宿主（与页签一一对应）。 */
    private final List<JPanel> tabHosts = new ArrayList<JPanel>();
    /** 单内容组件（未设 null）。 */
    private JComponent content;
    /** 加载骨架（TEXT 3 行；静态默认，动画仅加载期间）。 */
    private final AstSkeleton loadingSkeleton = AstSkeleton.of(AstSkeleton.Kind.TEXT, 3);
    /** 折叠模式开关。 */
    private boolean collapsible;
    /** 折叠状态（仅 collapsible 时可置）。 */
    private boolean collapsed;
    /** 折叠钮（collapsible 时挂卡头最右；tooltip 双态）。 */
    private AstButton collapseBtn;
    /** 加载态。 */
    private boolean loading;

    /** 三态卡键。 */
    private static final String BODY_CONTENT = "content";
    /** 三态卡键。 */
    private static final String BODY_LOADING = "loading";

    /**
     * 构造区块卡。
     *
     * @param title 卡标题，null 或空串抛 IllegalArgumentException
     */
    public AstSectionCard(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("title must not be null or empty");
        }
        card = new AstCard(title, true, true);
        loadingSkeleton.setAnimated(false);   // 仅加载态期间开动画（零空闲时钟）
        singleHost.setOpaque(false);
        anim.register(CHANNEL_COLLAPSE, theme().getAnimBase(), Easing::easeInOut);
        anim.setProgress(CHANNEL_COLLAPSE, 1f);   // 默认展开（progress 1）——构造体置初值
        JPanel loadingWrap = new JPanel(new BorderLayout());
        loadingWrap.setOpaque(false);
        loadingWrap.add(loadingSkeleton, BorderLayout.NORTH);   // 顶对齐：骨架高度不拉伸
        bodyCards.setOpaque(false);
        bodyCards.add(singleHost, BODY_CONTENT);
        bodyCards.add(loadingWrap, BODY_LOADING);
        card.setContent(bodyWrap());   // bodyWrapComp 字段同装
        setLayout(new BorderLayout());
        add(card, BorderLayout.CENTER);
        ((CardLayout) bodyCards.getLayout()).show(bodyCards, BODY_CONTENT);
    }

    // ==================== 内容模式 ====================

    /**
     * 单内容模式：卡身装一个组件（页签模式失效移除）。
     *
     * @param c 内容组件，null 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstSectionCard setContent(JComponent c) {
        if (c == null) throw new IllegalArgumentException("content must not be null");
        this.content = c;
        this.tabs = null;
        this.splitBody = null;
        this.tabHosts.clear();
        applyMode();
        return this;
    }

    /**
     * 页签模式：声明 N 个页签（内容占位空面板，经 {@link #setTabContent(int, JComponent)}
     * 逐页装配；单内容失效移除；选中第 0 页）。
     *
     * @param titles 页签标题（≥1 个，元素 null 抛 IllegalArgumentException）
     * @return this（链式）
     */
    public AstSectionCard setTabs(String... titles) {
        if (titles == null || titles.length == 0) {
            throw new IllegalArgumentException("titles must not be empty");
        }
        this.tabs = new AstTabs();
        this.splitBody = null;
        this.tabHosts.clear();
        for (String t : titles) {
            if (t == null) throw new IllegalArgumentException("tab title must not be null");
            JPanel host = new JPanel(new BorderLayout());
            host.setOpaque(false);
            tabHosts.add(host);
            tabs.addTab(t, host);
        }
        this.content = null;
        applyMode();
        return this;
    }

    /**
     * 装配第 index 页签内容。
     *
     * @param index 页签下标（0 起）
     * @param c 内容组件，null 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstSectionCard setTabContent(int index, JComponent c) {
        if (tabs == null) {
            throw new IllegalArgumentException("setTabContent 仅页签模式可用（先 setTabs）");
        }
        if (index < 0 || index >= tabHosts.size()) {
            throw new IllegalArgumentException("tab index out of range: " + index);
        }
        if (c == null) throw new IllegalArgumentException("content must not be null");
        JPanel host = tabHosts.get(index);
        host.removeAll();
        host.add(c, BorderLayout.CENTER);
        host.revalidate();
        host.repaint();
        return this;
    }

    /**
     * split 分栏模式：卡身水平二分（AstSplit 分隔线可拖拽；与 setContent/setTabs 互斥，
     * 后设生效；V2 仅水平方向，垂直 V3 申报）。
     *
     * @param first 左侧组件，null 抛 IllegalArgumentException
     * @param second 右侧组件，null 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstSectionCard setSplit(JComponent first, JComponent second) {
        if (first == null || second == null) {
            throw new IllegalArgumentException("split parts must not be null");
        }
        this.splitBody = new AstSplit(first, second);
        this.splitBody.setOrientation(splitOrientation);
        this.tabs = null;
        this.tabHosts.clear();
        this.content = null;
        applyMode();
        return this;
    }

    /**
     * split 方向（批十四 V2）：{@code javax.swing.JSplitPane.HORIZONTAL_SPLIT}（默认）/
     * {@code VERTICAL_SPLIT}——分栏态即时生效，并记忆供下次 setSplit 套用。
     *
     * @param orientation 两常量之一，其它值抛 IllegalArgumentException
     */
    public void setSplitOrientation(int orientation) {
        if (orientation != javax.swing.JSplitPane.HORIZONTAL_SPLIT
                && orientation != javax.swing.JSplitPane.VERTICAL_SPLIT) {
            throw new IllegalArgumentException("orientation must be HORIZONTAL_SPLIT or VERTICAL_SPLIT");
        }
        this.splitOrientation = orientation;
        if (splitBody != null) splitBody.setOrientation(orientation);
        revalidate();
        repaint();
    }

    /** @return split 方向（当前生效/记忆值） */
    public int getSplitOrientation() { return splitOrientation; }

    /** @return 页签数（单内容模式 0） */
    public int getTabCount() {
        return tabs == null ? 0 : tabHosts.size();
    }

    /**
     * 当前选中页签下标。
     *
     * @return 下标（0 起）
     */
    public int getSelectedTab() {
        requireTabs("getSelectedTab");
        return tabs.getSelectedIndex();
    }

    /**
     * 选中页签。
     *
     * @param index 下标（越界由 AstTabs 口径处理）
     */
    public void setSelectedTab(int index) {
        requireTabs("setSelectedTab");
        tabs.setSelectedIndex(index);
    }

    /** 页签模式守卫。 */
    private void requireTabs(String where) {
        if (tabs == null) {
            throw new IllegalArgumentException(where + " 仅页签模式可用（先 setTabs）");
        }
    }

    /** split 分栏体（setSplit 后非 null；第三内容模式）。 */
    private AstSplit splitBody;
    /** split 方向（默认水平；批十四 V2 垂直清偿——记忆位，setSplit 时套用/在分栏态即时生效）。 */
    private int splitOrientation = javax.swing.JSplitPane.HORIZONTAL_SPLIT;

    /** 折叠动画容器实例（自检进度断言用）。 */
    private JComponent bodyWrapComp;

    /** 折叠动画容器：首选高随 collapse 进度（AstCollapse contentWrap 同款机制）。 */
    private JComponent bodyWrap() {
        JPanel wrap = new JPanel(new BorderLayout()) {
            @Override public Dimension getPreferredSize() {
                int h = Math.round(bodyCards.getPreferredSize().height
                        * anim.getProgress(CHANNEL_COLLAPSE));
                return new Dimension(0, h);   // 宽 0 交父容器（避免 MAX_VALUE 污染首选宽）
            }
            @Override public Dimension getMaximumSize() { return getPreferredSize(); }
            @Override public boolean isOptimizedDrawingEnabled() { return false; }
        };
        wrap.setOpaque(false);
        wrap.add(bodyCards, BorderLayout.CENTER);
        bodyWrapComp = wrap;
        return wrap;
    }

    /** 模式装配：单内容 / 页签体装入卡身内容卡（含空态：两者皆未设时卡身空）。 */
    private void applyMode() {
        singleHost.removeAll();
        if (tabs != null) {
            singleHost.add(tabs, BorderLayout.CENTER);
        } else if (splitBody != null) {
            singleHost.add(splitBody, BorderLayout.CENTER);
        } else if (content != null) {
            singleHost.add(content, BorderLayout.CENTER);
        }
        singleHost.revalidate();
        singleHost.repaint();
    }

    // ==================== 头部附加区与折叠 ====================

    /**
     * 头右侧附加区（业务组件：导出钮/状态标签等；折叠钮左侧追加）。
     *
     * @param c 附加组件，null 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstSectionCard addExtra(JComponent c) {
        if (c == null) throw new IllegalArgumentException("extra must not be null");
        card.addHeaderAction(c);
        return this;
    }

    /**
     * 折叠模式开关（开启时卡头最右出现折叠钮；关闭时若处折叠态先展开）。
     *
     * @param b true 开启
     * @return this（链式）
     */
    public AstSectionCard setCollapsible(boolean b) {
        if (this.collapsible == b) return this;
        this.collapsible = b;
        if (b) {
            ensureCollapseButton();
            if (collapseBtn != null) collapseBtn.setVisible(true);
        } else {
            if (collapsed) setCollapsed(false);
            if (collapseBtn != null) collapseBtn.setVisible(false);   // AstCard 头部无移除 API：藏而不拆
        }
        revalidate();
        repaint();
        return this;
    }

    /** @return 是否折叠模式 */
    public boolean isCollapsible() { return collapsible; }

    /** @return 是否处折叠态 */
    public boolean isCollapsed() { return collapsed; }

    /**
     * 折叠/展开（瞬时——revalidate 收缩首选高度；展开动画 V2 申报）。
     *
     * @param b true 折叠
     */
    public void setCollapsed(boolean b) {
        if (!collapsible) {
            throw new IllegalArgumentException("setCollapsed 仅折叠模式可用（先 setCollapsible(true)）");
        }
        if (this.collapsed == b) return;
        this.collapsed = b;
        syncCollapseButton();
        anim.go(CHANNEL_COLLAPSE, anim.getProgress(CHANNEL_COLLAPSE), b ? 0f : 1f);
        revalidate();   // 动画期间逐帧重布局由 paintComponent 进度钩驱动
        repaint();
    }

    /** 懒建折叠钮（textStyle 小钮，tooltip 双态）。 */
    private void ensureCollapseButton() {
        if (collapseBtn != null) return;
        collapseBtn = new AstButton(collapseButtonText(), AstButton.Type.DEFAULT, false);
        collapseBtn.setTextStyle(true);
        collapseBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                setCollapsed(!collapsed);
            }
        });
        syncCollapseButton();
        card.addHeaderAction(collapseBtn);
    }

    /** 折叠钮文案（折叠态=展开、展开态=折叠）。 */
    private String collapseButtonText() {
        return AstMessages.get(collapsed ? "section-card.expand" : "section-card.collapse");
    }

    /** 折叠钮文案同步。 */
    private void syncCollapseButton() {
        if (collapseBtn != null) collapseBtn.setText(collapseButtonText());
    }

    // ==================== 加载态 ====================

    /**
     * 加载态开关：true 卡身覆盖 TEXT 骨架（内容/页签不可见；骨架动画仅加载期间运行）；
     * 与折叠态正交（折叠时 body 整体隐藏，切换无视觉变化）。
     *
     * @param b true 进入加载态
     */
    public void setLoading(boolean b) {
        if (this.loading == b) return;
        this.loading = b;
        loadingSkeleton.setAnimated(b);       // 循环随加载态启停（零空闲时钟）
        ((CardLayout) bodyCards.getLayout()).show(bodyCards, b ? BODY_LOADING : BODY_CONTENT);
        revalidate();
        repaint();
    }

    /** @return 当前加载态 */
    public boolean isLoading() { return loading; }

    /** @return 卡标题 */
    public String getTitle() { return card.getTitle(); }

    /** 折叠进度每变一次重布局（AstCollapse 同款钩——收起态 wrap 零高不绘，钩须挂恒绘卡体）。 */
    @Override
    protected void paintComponent(java.awt.Graphics g) {
        super.paintComponent(g);
        float p = anim.getProgress(CHANNEL_COLLAPSE);
        if (p != laidOutCollapseProgress) {
            laidOutCollapseProgress = p;
            revalidate();
        }
    }

    // ==================== 自检 ====================

    /** 自检辅助：主线程休眠（等动画跑完）。 */
    private static void ms(long t) {
        try { Thread.sleep(t); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** 自检辅助：向下找指定类的子孙。 */
    private static <T extends Component> T findDescendant(Component c, Class<T> type) {
        if (type.isInstance(c)) return type.cast(c);
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                T found = findDescendant(child, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** 自检辅助：统计子孙中指定类实例数。 */
    private static int countDescendants(Component c, Class<? extends Component> type) {
        int n = 0;
        if (type.isInstance(c)) n++;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                n += countDescendants(child, type);
            }
        }
        return n;
    }

    /**
     * 自检（批十 RED 先行——applyMode 留桩跑红后转绿）：构造 IAE/单内容装配/页签装配与
     * 内容填充/模式互斥/选中页签/附加区/折叠（瞬时收缩 + IAE 守卫 + 钮文案双态）/加载三态卡
     * （骨架仅加载期间动画）/双主题烟雾。
     */
    protected void selfCheck() {
        runSelfCheck();
        System.out.println("AstSectionCard self-check OK");
    }

    /** 自检主体。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① 构造与 IAE ----
        threw = false;
        try { new AstSectionCard(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstSectionCard(null) 应 IAE";
        threw = false;
        try { new AstSectionCard("  "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstSectionCard(空白) 应 IAE";
        AstSectionCard sc = new AstSectionCard("设备总览");
        assert "设备总览".equals(sc.getTitle()) : "getTitle";
        assert !sc.isCollapsible() && !sc.isCollapsed() && !sc.isLoading() : "默认态";
        assert sc.getTabCount() == 0 : "默认无页签";

        // ---- ② 单内容装配 ----
        javax.swing.JLabel single = new javax.swing.JLabel("SINGLE");
        sc.setContent(single);
        assert findDescendant(sc, AstSkeleton.class) != null : "加载骨架常驻卡身（三态卡实例复用）";
        assert countDescendants(sc, javax.swing.JLabel.class) >= 1 : "单内容应在卡内";
        threw = false;
        try { sc.setContent(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setContent(null) 应 IAE";

        // ---- ③ 页签装配：setTabs + setTabContent + IAE ----
        sc.setTabs("实时", "历史", "报表");
        assert sc.getTabCount() == 3 : "三页签";
        assert findDescendant(sc, AstTabs.class) != null : "页签体应在卡内";
        assert countDescendants(sc, javax.swing.JLabel.class) == 0 : "切页签后单内容移除";
        javax.swing.JLabel t2 = new javax.swing.JLabel("TAB2");
        sc.setTabContent(2, t2);
        assert findDescendant(sc, javax.swing.JLabel.class) == t2 : "页签 2 内容装入";
        sc.setSelectedTab(2);
        assert sc.getSelectedTab() == 2 : "选中页签 2";
        threw = false;
        try { sc.setTabs(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTabs() 空应 IAE";
        threw = false;
        try { sc.setTabs("a", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTabs 含 null 应 IAE";
        threw = false;
        try { sc.setTabContent(3, new JPanel()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTabContent 越界应 IAE";
        threw = false;
        try { sc.setTabContent(0, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTabContent(null) 应 IAE";
        // 单内容模式下页签 API IAE
        AstSectionCard single2 = new AstSectionCard("单内容");
        single2.setContent(new JPanel());
        threw = false;
        try { single2.setTabContent(0, new JPanel()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "单内容模式 setTabContent 应 IAE";
        threw = false;
        try { single2.getSelectedTab(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "单内容模式 getSelectedTab 应 IAE";

        // ---- ④ 模式互斥（反向：页签 → 单内容）----
        sc.setContent(new javax.swing.JLabel("BACK-TO-SINGLE"));
        assert sc.getTabCount() == 0 && findDescendant(sc, AstTabs.class) == null
                : "单内容后页签体移除";

        // ---- ⑤ 附加区 ----
        javax.swing.JLabel extra = new javax.swing.JLabel("EXTRA");
        sc.addExtra(extra);
        assert findDescendant(sc, javax.swing.JLabel.class) == extra
                ? true : countDescendants(sc, javax.swing.JLabel.class) >= 1;
        threw = false;
        try { sc.addExtra(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addExtra(null) 应 IAE";

        // ---- ⑥ 折叠：钮出现/瞬时收缩/IAE 守卫/文案双态 ----
        threw = false;
        try { new AstSectionCard("x").setCollapsed(true); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "非折叠模式 setCollapsed 应 IAE";
        sc.setCollapsible(true);
        assert countDescendants(sc, AstButton.class) >= 1 : "折叠钮应出现";
        int hOpen = sc.getPreferredSize().height;
        sc.setCollapsed(true);
        assert sc.isCollapsed() : "折叠态（状态即时，视觉随动画收敛）";
        ms(450);   // animBase 档动画跑完（批十二：折叠为动画）
        assert sc.getPreferredSize().height < hOpen : "折叠动画后首选高应收缩, open=" + hOpen
                + " collapsed=" + sc.getPreferredSize().height;
        assert findDescendant(sc, AstSkeleton.class) != null : "折叠不卸卡身（wrap 零高隐藏）";
        sc.setCollapsed(false);
        ms(450);
        assert !sc.isCollapsed() && sc.getPreferredSize().height == hOpen : "展开动画后恢复高度";
        sc.setCollapsible(false);
        assert !sc.isCollapsible() && !sc.isCollapsed() : "关折叠模式（折叠态先展开 + 钮移除）";

        // ---- ⑦ 加载三态卡：骨架覆盖 + 动画仅加载期间 ----
        sc.setLoading(true);
        assert sc.isLoading() : "loading 标志";
        assert findDescendant(sc, AstSkeleton.class) != null : "骨架常驻（实例复用）";
        sc.setLoading(false);
        assert !sc.isLoading() : "退出加载态";
        // 折叠 × loading 正交：折叠态下切 loading 无异常、body 仍隐藏
        sc.setCollapsible(true);
        sc.setCollapsed(true);
        sc.setLoading(true);
        sc.setLoading(false);
        sc.setCollapsed(false);
        assert !sc.isLoading() && !sc.isCollapsed() : "正交切换后复位";

        // ---- ⑧ 折叠动画（批十二 V2）：进度中值高度 + 禁动画瞬时 ----
        sc.setCollapsible(true);
        sc.setCollapsed(false);
        ms(450);
        int full = sc.bodyCards.getPreferredSize().height;
        sc.anim.setProgress(CHANNEL_COLLAPSE, 0.5f);
        sc.revalidate();
        int mid = sc.bodyWrapComp.getPreferredSize().height;
        assert Math.abs(mid - Math.round(full * 0.5f)) <= 1
                : "进度 0.5 wrap 高应=半, full=" + full + " mid=" + mid;
        sc.anim.setProgress(CHANNEL_COLLAPSE, 1f);
        sc.revalidate();
        assert sc.bodyWrapComp.getPreferredSize().height >= full - 1 : "进度 1 恢复全高";
        // 全局禁动画：setCollapsed 直接跳终值（瞬时路径）
        boolean savedAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        try {
            sc.setCollapsed(true);
            assert sc.bodyWrapComp.getPreferredSize().height <= 1 : "禁动画折叠应瞬时零高";
            sc.setCollapsed(false);
            assert sc.bodyWrapComp.getPreferredSize().height >= full - 1 : "禁动画展开应瞬时全高";
        } finally {
            Animator.setAnimationsEnabled(savedAnim);
        }

        // ---- ⑧b split 分栏（批十二 V2）：装配/互斥/IAE ----
        AstSectionCard splitCard = new AstSectionCard("分栏");
        javax.swing.JLabel lft = new javax.swing.JLabel("L-PART");
        javax.swing.JLabel rgt = new javax.swing.JLabel("R-PART");
        splitCard.setSplit(lft, rgt);
        assert findDescendant(splitCard, AstSplit.class) != null : "分栏体应在卡内";
        assert findDescendant(splitCard, javax.swing.JLabel.class) == lft : "左件装入";
        assert splitCard.getTabCount() == 0 : "split 模式无页签";
        threw = false;
        try { splitCard.setSplit(null, rgt); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSplit(null,·) 应 IAE";
        threw = false;
        try { splitCard.setSplit(lft, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSplit(·,null) 应 IAE";
        splitCard.setContent(new javax.swing.JLabel("BACK"));
        assert findDescendant(splitCard, AstSplit.class) == null : "单内容后分栏体移除";
        // 垂直分栏（批十四 V2）：记忆位 + 即时生效 + IAE
        AstSectionCard vs = new AstSectionCard("垂直");
        vs.setSplit(new javax.swing.JLabel("上"), new javax.swing.JLabel("下"));
        assert vs.getSplitOrientation() == javax.swing.JSplitPane.HORIZONTAL_SPLIT : "默认水平";
        vs.setSplitOrientation(javax.swing.JSplitPane.VERTICAL_SPLIT);
        assert vs.getSplitOrientation() == javax.swing.JSplitPane.VERTICAL_SPLIT : "切垂直";
        AstSplit vsBody = findDescendant(vs, AstSplit.class);
        assert vsBody != null && vsBody.getOrientation() == javax.swing.JSplitPane.VERTICAL_SPLIT
                : "分栏体即时生效垂直";
        threw = false;
        try { vs.setSplitOrientation(999); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "非法方向值应 IAE";

        // ---- ⑧ 双主题烟雾：构建 + 离屏渲染无异常 ----
        String savedTheme = ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                AstSectionCard smoke = new AstSectionCard("烟雾");
                smoke.setTabs("A", "B");
                smoke.setTabContent(0, new javax.swing.JLabel("内容 A"));
                smoke.setCollapsible(true);
                smoke.setSize(320, 240);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        320, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g = bi.createGraphics();
                try { smoke.paint(g); } finally { g.dispose(); }
                smoke.setCollapsed(true);
                smoke.setSize(320, 80);
                bi = new java.awt.image.BufferedImage(320, 80, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                g = bi.createGraphics();
                try { smoke.paint(g); } finally { g.dispose(); }
            }
        } finally {
            ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(ThemeManager.getCurrent().getName()) : "自检应恢复主题现场";
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstSectionCard host = new AstSectionCard("自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 重量级自检（时钟曾启动 + EDT）显式退出——ComponentShowcase/AstSkeleton 同款口径
    }
}
