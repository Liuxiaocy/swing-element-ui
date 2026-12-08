package org.swelement.composite;

import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.core.Animator;
import org.swelement.core.AstLog;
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
 * <p><b>边界现状</b>（批十二/十四清偿后）：折叠为动画（animBase 档；全局禁动画瞬时）；
 * split 分栏方向可水平/垂直（setSplitOrientation）；折叠态下 setLoading 仍切卡但 body
 * 整体隐藏（视觉不变）。间距全沿用 AstCard/AstTabs 自身 token，本件零裸数字。
 *
 * <p><b>W17-T4 增补</b>：页签/折叠变化公开回调 {@link #setOnTabChanged}/
 * {@link #setOnCollapsedChanged}（内部 AstTabs ChangeListener / setCollapsed 状态翻转
 * 落点既有形态转公开，单槽、异常留痕）与运行时改题 {@link #setTitle}（补转发——
 * composite 未转发 ui/AstCard 运行时改题口，{@link #getTitle} 读回同源）。</p>
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstSectionCard extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstSectionCard.class);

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
    /** 页签切换公开回调（W17-T4 单槽；null = 未配/清除）。 */
    private java.util.function.BiConsumer<Integer, Integer> onTabChanged;
    /** 折叠变化公开回调（W17-T4 单槽；null = 未配/清除）。 */
    private java.util.function.Consumer<Boolean> onCollapsedChanged;
    /** 上次已知页签下标（tab 回调 old 值追踪基线；setTabs 随初选复位；回调清除期间
     *  仍无条件跟随切换——W17-T4 评审修复，保证重挂后首次通知 (old,new) 不失真）。
     *  留痕（W18-T6）：AstTabs 有 {@code removeTab(int)} 但本类从不调用（无页签删除
     *  通道）；现状 removeTab 对选中平移（含同索引接管）派发选中变化、对关闭选中之后
     *  的标签不派发（选中号未变，基线仍指同一标签，语义成立）。未来若接入删除通道或
     *  AstTabs 删除通知语义变动，本基线与回调 old 值的失真面需复核。 */
    private int lastNotifiedTab;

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
            throw failConstruction("title must not be null or empty");
        }
        card = new AstCard(title, true, true);
        // 2026-11-30 间距审计：AstCard 带 hover 阴影时常驻内缩 10px（SHADOW_PAD 环带），
        // 叠加默认正文 24 → 实际 34，与 Card/Dialog/Drawer 的 24 口径不齐——补偿回 24
        card.setBodyPadding(new java.awt.Insets(14, 14, 14, 14));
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
        lastNotifiedTab = tabs.getSelectedIndex();   // 初选第 0 页为通知基线（装配非切换）
        tabs.addChangeListener(new ChangeListener() {
            public void stateChanged(ChangeEvent e) {
                int nw = tabs.getSelectedIndex();
                if (nw == lastNotifiedTab) return;
                int od = lastNotifiedTab;
                lastNotifiedTab = nw;   // 基线无条件追踪（W17-T4 评审修复：回调清除期间
                                        // 切换不失真——重挂后首次通知 old 为最近实际选中）
                if (onTabChanged == null) return;
                notifyTabChanged(od, nw);   // W17-T4：负载 (old, new)
            }
        });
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
     * 后设生效；方向经 setSplitOrientation 水平/垂直。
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
                // 宽报 bodyCards 实宽：报 0 会让 AstCard 首选宽落 240 地板、宽内容被裁（审查 S4）
                return new Dimension(bodyCards.getPreferredSize().width, h);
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
     * 折叠/展开（动画：animBase 档 easeInOut，状态语义即时、视觉随动画收敛；全局禁动画
     * 直接跳终值；收起终值隐藏内容体触发 AstCard 隐藏补丁）。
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
        notifyCollapsedChanged(b);               // W17-T4：折叠变化公开回调（状态语义即时）
        if (!b) bodyWrapComp.setVisible(true);   // 展开起点先复显（收起终态曾隐藏）
        Animator ch = anim.get(CHANNEL_COLLAPSE);
        if (ch != null) {
            ch.go(anim.getProgress(CHANNEL_COLLAPSE), b ? 0f : 1f,
                    b ? wrapHide : null);        // 收起终值回调隐藏（不依赖 paint，禁动画同步触发）
        }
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

    /** 语言切换：折叠钮/取消钮文案按新语言重建（批二十四 V2——构造期缓存文案重写示范）。 */
    @Override
    protected void onLocaleUpdated(java.util.Locale oldLocale, java.util.Locale newLocale) {
        super.onLocaleUpdated(oldLocale, newLocale);
        syncCollapseButton();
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

    // ==================== 标题与状态回调（W17-T4） ====================

    /**
     * 运行时更新卡标题（W17-T4 补转发——composite 未转发 ui/AstCard 运行时改题口，
     * 此前改标题只能销毁重建）：直转 {@link AstCard#setTitle}（W10-T1 既有，标题自绘
     * 无标题子标签，null 归一空串同口径），{@link #getTitle()} 读回同源。与构造器的
     * 非空校验不同（构造期空白题 IAE），运行时改题沿用 AstCard 口径允许 null/空串
     * （空题即无头卡片形态）。
     *
     * @param t 新标题，null 归一空串
     * @return this（链式）
     */
    public AstSectionCard setTitle(String t) {
        card.setTitle(t);
        return this;
    }

    /**
     * 设页签切换公开回调（W17-T4，内部 AstTabs ChangeListener 既有形态转公开）：负载为
     * <b>(old 下标, new 下标)</b>。触发通道 = AstTabs 选中变化（点击页签表头/键盘方向键/
     * 程序 {@link #setSelectedTab} 三入口单点收口，均经 AstTabs.setSelectedIndex 派发）；
     * 仅实际变化触发（同页签重复选中 AstTabs 同序忽略）；{@link #setTabs} 装配初选
     * 第 0 页为基线<b>不触发</b>（装配非切换）。回调清除（null）期间发生的切换
     * <b>基线仍无条件追踪</b>（不通知但 old 基线跟随）——重挂后首次切换回调收
     * <b>(最近实际选中, 新选中)</b>，负载契约不失真（W17-T4 评审修复，钉：null→切页→
     * 重挂→首次回调收正确 (old,new)）。回调异常经 AstLog 留痕不外抛（AstIqcCard
     * 广播留痕先例）。传 {@code null} 清除回调。
     *
     * @param cb 页签切换回调（null = 清除）
     */
    public void setOnTabChanged(java.util.function.BiConsumer<Integer, Integer> cb) {
        this.onTabChanged = cb;
    }

    /**
     * 设折叠变化公开回调（W17-T4，挂 {@link #setCollapsed} 状态翻转落点上——程序调用与
     * 折叠钮点击同路统一覆盖）：负载为 <b>折叠态</b>（true=已折叠）。仅实际翻转触发
     * （同态重复设置幂等守卫不回调）；{@link #setCollapsible(false)} 内部展开收口经
     * setCollapsed 同样触发。回调随<b>状态语义</b>即时触发（视觉随动画收敛——本件既有
     * 口径）。回调异常经 AstLog 留痕不外抛。传 {@code null} 清除回调。
     *
     * @param cb 折叠变化回调（null = 清除）
     */
    public void setOnCollapsedChanged(java.util.function.Consumer<Boolean> cb) {
        this.onCollapsedChanged = cb;
    }

    /** 页签切换回调通知（W17-T4）：负载为 (old, new)；回调异常 AstLog 留痕不外抛
     *  （AstIqcCard 广播留痕先例）。 */
    private void notifyTabChanged(int oldIdx, int newIdx) {
        java.util.function.BiConsumer<Integer, Integer> cb = onTabChanged;
        if (cb == null) return;
        try {
            cb.accept(oldIdx, newIdx);
        } catch (RuntimeException e) {
            LOG.warn("onTabChanged listener threw: " + e);
        }
    }

    /** 折叠变化回调通知（W17-T4）：负载为折叠态；回调异常 AstLog 留痕不外抛
     *  （同 {@link #notifyTabChanged} 口径）。 */
    private void notifyCollapsedChanged(boolean collapsedNow) {
        java.util.function.Consumer<Boolean> cb = onCollapsedChanged;
        if (cb == null) return;
        try {
            cb.accept(collapsedNow);
        } catch (RuntimeException e) {
            LOG.warn("onCollapsedChanged listener threw: " + e);
        }
    }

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

    /** 收起终值回调：藏 wrap（触发 AstCard 隐藏内容补丁，扣除终态体边距——审查 S3）。 */
    private final Runnable wrapHide = new Runnable() {
        public void run() {
            if (collapsed) {
                bodyWrapComp.setVisible(false);
                revalidate();
            }
        }
    };

    /** 出层自愈（审查 S2，AstSkeleton reveal 同款）：折叠动画被 removeNotify 的 stopAll 打断后，
     *  重挂经此向当前 collapsed 目标续接（否则卡片永久半高、isCollapsed 与视觉不一致）。 */
    @Override
    public void addNotify() {
        super.addNotify();
        float target = collapsed ? 0f : 1f;
        if (anim.getProgress(CHANNEL_COLLAPSE) != target) {
            if (!collapsed) bodyWrapComp.setVisible(true);
            laidOutCollapseProgress = -1f;   // 强制下次 paint 触发 revalidate
            Animator ch = anim.get(CHANNEL_COLLAPSE);
            if (ch != null) {
                ch.go(anim.getProgress(CHANNEL_COLLAPSE), target, collapsed ? wrapHide : null);
            }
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
    /** 自检（审查 S5/S11 口径：状态变更与断言读全在 EDT 岛，动画等待走主线程 waitUntil
     *  轮询——不在 EDT 上 sleep 堵共享时钟）。 */
    protected void selfCheck() {
        try {
            runStaticChecks();
            runAnimationChecks();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        System.out.println("AstSectionCard self-check OK");
    }

    /** EDT 岛：单段状态变更 + 断言。 */
    private static void edt(Runnable r) {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** 主线程轮询等待（条件在 EDT 上求值；不 sleep 在 EDT）。 */
    private static boolean waitUntil(final java.util.function.BooleanSupplier cond, long timeoutMs)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        final boolean[] ok = {false};
        while (System.currentTimeMillis() < deadline) {
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() { ok[0] = cond.getAsBoolean(); }});
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            if (ok[0]) return true;
            Thread.sleep(30);
        }
        return false;
    }

    /** 静态段（单 EDT 岛）：①-⑤⑦⑧b + 烟雾——无动画等待。 */
    private void runStaticChecks() {
        edt(new Runnable() { public void run() {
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
            AstSectionCard single2 = new AstSectionCard("单内容");
            single2.setContent(new JPanel());
            threw = false;
            try { single2.setTabContent(0, new JPanel()); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "单内容模式 setTabContent 应 IAE";
            threw = false;
            try { single2.getSelectedTab(); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "单内容模式 getSelectedTab 应 IAE";

            // ---- ④ 模式互斥（页签 → 单内容）----
            sc.setContent(new javax.swing.JLabel("BACK-TO-SINGLE"));
            assert sc.getTabCount() == 0 && findDescendant(sc, AstTabs.class) == null
                    : "单内容后页签体移除";

            // ---- ⑤ 附加区（清场后真断言——审查 S8）----
            sc.setContent(new JPanel());   // 清掉 BACK 标签：卡内无 JLabel 才能断言 extra 落位
            javax.swing.JLabel extra = new javax.swing.JLabel("EXTRA");
            sc.addExtra(extra);
            assert findDescendant(sc, javax.swing.JLabel.class) == extra : "附加区组件应在卡头";
            threw = false;
            try { sc.addExtra(null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "addExtra(null) 应 IAE";

            // ---- ⑦ 加载三态卡 ----
            sc.setLoading(true);
            assert sc.isLoading() : "loading 标志";
            sc.setLoading(false);
            assert !sc.isLoading() : "退出加载态";
            sc.setCollapsible(true);
            sc.setCollapsed(true);
            sc.setLoading(true);
            sc.setLoading(false);
            sc.setCollapsed(false);
            assert !sc.isLoading() && !sc.isCollapsed() : "正交切换后复位";

            // ---- ⑧b split 分栏：装配/互斥/IAE/垂直 ----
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

            // ---- ⑧c W17-T4：setTitle 补转发 + tab/折叠公开回调 ----
            sc.setTitle("设备总览-改");
            assert "设备总览-改".equals(sc.getTitle()) : "setTitle 应直转 card（getTitle 读回同源）";
            assert "".equals(sc.setTitle(null).getTitle()) : "setTitle(null) 归一空串（AstCard 同口径）";
            sc.setTitle("设备总览");   // 还原现场
            AstSectionCard tc17 = new AstSectionCard("页签回调");
            final List<int[]> tabEvents = new ArrayList<int[]>();
            tc17.setOnTabChanged(new java.util.function.BiConsumer<Integer, Integer>() {
                public void accept(Integer oldIdx, Integer newIdx) {
                    tabEvents.add(new int[]{oldIdx.intValue(), newIdx.intValue()});
                }
            });
            tc17.setTabs("甲", "乙", "丙");
            assert tabEvents.isEmpty() : "装配（setTabs 初选第 0 页）不得触发 tab 回调";
            tc17.setSelectedTab(2);
            assert tabEvents.size() == 1 && tabEvents.get(0)[0] == 0 && tabEvents.get(0)[1] == 2
                    : "setSelectedTab(2) 应回调 (0,2)";
            tc17.setSelectedTab(2);
            assert tabEvents.size() == 1 : "同页签重复选中不得回调（AstTabs 同序忽略）";
            tc17.setSelectedTab(0);
            assert tabEvents.size() == 2 && tabEvents.get(1)[0] == 2 && tabEvents.get(1)[1] == 0
                    : "切回页签 0 应回调 (2,0)";
            tc17.setOnTabChanged(null);
            tc17.setSelectedTab(1);
            assert tabEvents.size() == 2 : "null 清除后不再回调";
            // 清除→切页→重挂序列（W17-T4 评审修复钉）：基线无条件追踪——清除期间发生的
            // 切换静默跟随基线，重挂后首次切换回调收正确 (old,new)（基线若停留旧值，
            // 首次通知 old 失真——违反 javadoc "(old,new)" 负载契约）
            tc17.setSelectedTab(2);             // 回调 null 期间切换（基线须静默跟随 1→2）
            assert tabEvents.size() == 2 : "清除期间切换不得回调";
            tc17.setOnTabChanged(new java.util.function.BiConsumer<Integer, Integer>() {
                public void accept(Integer oldIdx, Integer newIdx) {
                    tabEvents.add(new int[]{oldIdx.intValue(), newIdx.intValue()});
                }
            });
            assert tabEvents.size() == 2 : "重挂不得触发回调";
            tc17.setSelectedTab(1);
            assert tabEvents.size() == 3 && tabEvents.get(2)[0] == 2 && tabEvents.get(2)[1] == 1
                    : "重挂后首次切换应回调 (2,1), got ("
                      + tabEvents.get(2)[0] + "," + tabEvents.get(2)[1] + ")";
            AstSectionCard cc17 = new AstSectionCard("折叠回调");
            cc17.setContent(new JPanel());
            final List<Boolean> colEvents = new ArrayList<Boolean>();
            cc17.setOnCollapsedChanged(new java.util.function.Consumer<Boolean>() {
                public void accept(Boolean b) { colEvents.add(b); }
            });
            cc17.setCollapsible(true);
            assert colEvents.isEmpty() : "开折叠模式（未翻转折叠态）不得回调";
            cc17.setCollapsed(true);
            assert colEvents.size() == 1 && Boolean.TRUE.equals(colEvents.get(0))
                    : "setCollapsed(true) 应回调 true";
            cc17.setCollapsed(true);
            assert colEvents.size() == 1 : "同态重复设置不得回调（幂等守卫）";
            cc17.setCollapsed(false);
            assert colEvents.size() == 2 && Boolean.FALSE.equals(colEvents.get(1))
                    : "setCollapsed(false) 应回调 false";
            cc17.setOnCollapsedChanged(null);
            cc17.setCollapsed(true);
            assert colEvents.size() == 2 : "null 清除后不再回调";

            // ---- 烟雾：双主题构建 + 宽度补偿断言（审查 S4）----
            String savedTheme = ThemeManager.getCurrent().getName();
            try {
                for (String tn : new String[]{"element-light", "element-dark"}) {
                    ThemeManager.setCurrent(tn);
                    AstSectionCard smoke = new AstSectionCard("烟雾");
                    smoke.setTabs("A", "B");
                    smoke.setTabContent(0, new javax.swing.JLabel("内容 A"));
                    smoke.setSize(320, 240);
                    java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                            320, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    java.awt.Graphics2D g = bi.createGraphics();
                    try { smoke.paint(g); } finally { g.dispose(); }
                    final int wideContent = 500;
                    AstSectionCard wide = new AstSectionCard("宽内容");
                    wide.setContent(new javax.swing.JLabel("X") {
                        @Override public java.awt.Dimension getPreferredSize() {
                            return new java.awt.Dimension(wideContent, 20);
                        }
                    });
                    assert wide.getPreferredSize().width > wideContent
                            : "首选宽应跟随宽内容（不再落 240 地板）, got " + wide.getPreferredSize().width;
                }
            } finally {
                ThemeManager.setCurrent(savedTheme);
            }
        }});
    }

    /** 动画段：分步 EDT 岛 + waitUntil（折叠收敛/展开恢复/终态隐藏/禁动画瞬时/摘层自愈）。 */
    private void runAnimationChecks() throws InterruptedException {
        final AstSectionCard[] box = {null};
        final int[] hOpen = {0};
        edt(new Runnable() { public void run() {
            boolean threw = false;
            try { new AstSectionCard("x").setCollapsed(true); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "非折叠模式 setCollapsed 应 IAE";
            AstSectionCard sc = new AstSectionCard("折叠");
            sc.setContent(new javax.swing.JLabel("BODY"));
            sc.setCollapsible(true);
            assert countDescendants(sc, AstButton.class) >= 1 : "折叠钮应出现";
            box[0] = sc;
            hOpen[0] = sc.getPreferredSize().height;
            sc.setCollapsed(true);
        }});
        final AstSectionCard sc = box[0];
        assert waitUntil(new java.util.function.BooleanSupplier() {
            public boolean getAsBoolean() { return sc.anim.getProgress(CHANNEL_COLLAPSE) <= 0f; }
        }, 2000) : "折叠动画应收敛到 0";
        edt(new Runnable() { public void run() {
            assert sc.isCollapsed() : "折叠态";
            assert sc.getPreferredSize().height < hOpen[0] : "折叠后首选高应收缩";
            assert !sc.bodyWrapComp.isVisible() : "收起终值应隐藏内容体（触发 AstCard 补丁）";
        }});
        edt(new Runnable() { public void run() { sc.setCollapsed(false); }});
        assert waitUntil(new java.util.function.BooleanSupplier() {
            public boolean getAsBoolean() { return sc.anim.getProgress(CHANNEL_COLLAPSE) >= 1f; }
        }, 2000) : "展开动画应收敛到 1";
        edt(new Runnable() { public void run() {
            assert !sc.isCollapsed() && sc.getPreferredSize().height == hOpen[0] : "展开后恢复高度";
            assert sc.bodyWrapComp.isVisible() : "展开后内容体复显";
            sc.setCollapsible(false);
            assert !sc.isCollapsible() && !sc.isCollapsed() : "关折叠模式（折叠态先展开）";
            AstButton anyBtn = findDescendant(sc, AstButton.class);
            assert anyBtn != null && !anyBtn.isVisible() : "关折叠后折叠钮应隐藏（藏而不拆——审查 S9）";
        }});

        // 进度中值高度（确定性：setProgress 直驱）
        edt(new Runnable() { public void run() {
            sc.setCollapsible(true);
            sc.anim.setProgress(CHANNEL_COLLAPSE, 0.5f);
        }});
        final int[] full = {0};
        edt(new Runnable() { public void run() {
            full[0] = sc.bodyCards.getPreferredSize().height;
            int mid = sc.bodyWrapComp.getPreferredSize().height;
            assert Math.abs(mid - Math.round(full[0] * 0.5f)) <= 1
                    : "进度 0.5 wrap 高应=半, full=" + full[0] + " mid=" + mid;
            sc.anim.setProgress(CHANNEL_COLLAPSE, 1f);
        }});

        // 全局禁动画：瞬时（含终值隐藏同步触发）
        final boolean savedAnim = Animator.isAnimationsEnabled();
        edt(new Runnable() { public void run() {
            Animator.setAnimationsEnabled(false);
            try {
                sc.setCollapsed(true);
                assert sc.bodyWrapComp.getPreferredSize().height <= 1 : "禁动画折叠应瞬时零高";
                assert !sc.bodyWrapComp.isVisible() : "禁动画收起终值隐藏同步触发";
                sc.setCollapsed(false);
                assert sc.bodyWrapComp.getPreferredSize().height >= full[0] - 1 : "禁动画展开应瞬时全高";
            } finally {
                Animator.setAnimationsEnabled(savedAnim);
            }
        }});

        // 摘层自愈（审查 S2）：半途打断 → 重挂续接到目标
        final javax.swing.JFrame[] frame = {null};
        edt(new Runnable() { public void run() {
            javax.swing.JFrame f = new javax.swing.JFrame("AstSectionCard heal self-check");
            f.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
            f.getContentPane().add(sc);
            f.setSize(360, 300);
            f.setVisible(true);
            frame[0] = f;
        }});
        edt(new Runnable() { public void run() {
            sc.setCollapsed(true);
            sc.anim.setProgress(CHANNEL_COLLAPSE, 0.5f);   // 模拟半途被打断
        }});
        edt(new Runnable() { public void run() { frame[0].getContentPane().remove(sc); }});
        edt(new Runnable() { public void run() {
            float stuck = sc.anim.getProgress(CHANNEL_COLLAPSE);
            assert Math.abs(stuck - 0.5f) < 0.01f : "摘层（stopAll）后停在半途, got " + stuck;
        }});
        edt(new Runnable() { public void run() {
            frame[0].getContentPane().add(sc);
            frame[0].revalidate();
        }});
        assert waitUntil(new java.util.function.BooleanSupplier() {
            public boolean getAsBoolean() { return sc.anim.getProgress(CHANNEL_COLLAPSE) <= 0f; }
        }, 2000) : "重挂后折叠动画应自愈收敛到 0";
        edt(new Runnable() { public void run() {
            assert sc.getPreferredSize().height < hOpen[0] : "自愈后卡高与折叠态一致";
            frame[0].dispose();
        }});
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
