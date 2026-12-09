package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstAbstractComponent;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ChangeListener;
import javax.swing.event.EventListenerList;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 标签页组件 — 横向/竖向两种模式，支持指示器滑动动画与键盘方向键导航。
 *
 * 用法示例：
 * <pre>{@code
 * AstTabs tabs = new AstTabs(new String[]{"概览", "配置", "日志"}, 0);
 * tabs.addTab("详情", new JPanel());
 * tabs.setSelectedIndex(2);
 * tabs.addChangeListener(e -> System.out.println(tabs.getSelectedTitle()));
 * }</pre>
 *
 * 设计要点：
 * - 使用 CardLayout 管理内容面板，切换时播放内容透明度淡入淡出 + 指示器滑动动画。
 * - 横向模式（MODE_HORIZONTAL）：标签平铺于顶部（HEADER_H=40px），指示器为底部 2px 横条。
 * - 竖向模式（MODE_VERTICAL）：标签列表于左侧（sidebarWidth 宽），指示器为左侧 2px 竖条。
 * - 支持键盘方向键：横向左右、竖向上下，clamp 不回绕。
 * - 可关闭标签（B1）：{@link #setTabClosable(int, boolean)} 后标题尾部绘制 ×
 *   （{@link AstIcon.Type#CLOSE}，自绘命中区 = 标题尾部 16px——P2-E/报警面板自绘命中先例），
 *   点击 × 或 {@link #removeTab(int)} 关闭并通知多关闭监听器；关闭选中标签焦点移相邻。
 * - 对比度：未选中标签名 TEXT_PRIMARY on fillBlank 卡片底（主题 token，light=白/dark=#282828）；
 *   选中标签文字与指示器用 {@link #selectedInk()}——primary 沿"远离卡片底"方向推进到
 *   ≥ 4.5:1 的主题派生色（原直用 primary 对卡片底 light 仅 2.78:1，不达 AA；dark 达标）。
 */
public class AstTabs extends AstAbstractComponent {
    /** 横向模式：标签水平排列于组件顶部。 */
    public static final int MODE_HORIZONTAL = 0;
    /** 竖向模式：标签垂直排列于组件左侧。 */
    public static final int MODE_VERTICAL = 1;

    private static final int HEADER_H = 40;
    private static final int ROW_H = 40;               // 竖向模式每行高
    private static final int DEFAULT_SIDEBAR_W = 200;  // 竖向模式默认侧栏宽
    private static final int CONTENT_W = 280;          // 竖向模式预留内容区宽
    /** 横向标签文字左右内距（间距 S3/R6：12→16 = getSpaceMd() 尺码档，静态常量直取；
     *  竖向模式文字左距同值引用）。 */
    static final int TAB_PAD_X = 16;
    /** 指示条宽 = 文字宽 + 本值（评审批 D 保持；间距 S3 token 化：8 = getSpaceSm() 尺码档，值不变）。 */
    static final int IND_EXTRA = 8;
    /** × 命中区宽度（px）：可关闭标签标题尾部预留的自绘命中区（× 图标 12px 居中其中）。 */
    static final int CLOSE_HIT_W = 16;
    /** × 图标绘制尺寸（px），在 CLOSE_HIT_W 命中区与标题行内居中。 */
    private static final int CLOSE_ICON_SIZE = 12;

    /** 标签标题列表 */
    private final List<String> titles = new ArrayList<String>();
    /** 内容面板列表（与 titles 平行；removeTab 重排 CardLayout 键用） */
    private final List<JComponent> panels = new ArrayList<JComponent>();
    /** 可关闭标志列表（与 titles 平行；removeTab 时随索引同步移除） */
    private final List<Boolean> closableFlags = new ArrayList<Boolean>();
    /** 标签启停标志（批三 setTabEnabled；与 titles 平行同生命周期）：false = 灰显禁点。 */
    private final List<Boolean> enabledFlags = new ArrayList<Boolean>();
    /** 标签图标（2026-11-07 功能④；与 titles 平行同生命周期，null = 无图标）。 */
    private final List<AstIcon.Type> iconFlags = new ArrayList<AstIcon.Type>();
    /** 关闭事件监听器（多监听器）：收被关闭标签的（移除前）索引 */
    private final List<Consumer<Integer>> closeListeners = new ArrayList<Consumer<Integer>>();
    /** 监听器列表，用于派发选中变化事件 */
    private final EventListenerList listenerList = new EventListenerList();
    /** 指示器 X 坐标的起始/目标值（动画插值用） */
    private float indXFrom, indXTo, indWFrom, indWTo;
    /** 指示器 Y 坐标的起始/目标值（动画插值用） */
    private float indYFrom, indYTo, indHFrom, indHTo;
    /** 鼠标悬停标签下标（-1 = 无）。评审批 D：hover 文字 lerp 到 selectedInk 50%。 */
    private int hoverIndex = -1;
    /** 指示器是否已完成首次初始化 */
    private boolean indicatorInit;
    /** 当前选中的标签索引 */
    private int selected = 0;

    /**
     * 横向表头滚动偏移（2026-11-30 审计修复 Critical：多标签超宽时越界标签不可达）。
     * 滚轮在表头上滚动 / 选中标签自动滚入视野；命中测试与绘制统一扣减本偏移。
     */
    private int headerScrollX = 0;

    /** 表头滚动上限：max(0, 标签总宽 − 组件宽)（含左右 TAB_PAD_X 边距近似）。 */
    private int headerScrollMax() {
        int[] xs = tabPositions();
        int tabsW = xs.length > 0 ? xs[xs.length - 1] + TAB_PAD_X : 0;
        return Math.max(0, tabsW - getWidth() + TAB_PAD_X);
    }

    /** 把偏移钳回合法域（0..max）；表宽变化/删标签后调用。 */
    private void clampHeaderScroll() {
        headerScrollX = Math.max(0, Math.min(headerScrollX, headerScrollMax()));
    }

    /** 选中标签滚入视野（偏移随选中调整；键盘/点击选中路径共用）。 */
    private void scrollSelectedIntoView() {
        if (mode != MODE_HORIZONTAL || titles.isEmpty()) return;
        int[] xs = tabPositions();
        FontMetrics fm = getFontMetrics(theme().getFontSmall());
        int left = xs[Math.min(selected, xs.length - 1)] - TAB_PAD_X;
        int right = left + tabWidth(Math.min(selected, xs.length - 1), fm) + TAB_PAD_X * 2;
        if (left - headerScrollX < 0) headerScrollX = Math.max(0, left);
        else if (right - headerScrollX > getWidth()) headerScrollX = Math.max(0, right - getWidth());
        clampHeaderScroll();
    }
    /** 内容面板的卡片布局管理器 */
    private final CardLayout cards = new CardLayout();
    /** 内容面板集合，CardLayout 按索引切换显示 */
    private final JPanel cardPanel = new JPanel(cards) {
        /**
         * 内容面板绘制：按 content 通道进度做透明度合成（标签切换淡入）。
         *
         * @param g 画布
         */
        @Override
        protected void paintComponent(Graphics g) {
            float contentAlpha = anim.getProgress("content");
            ((Graphics2D) g).setComposite(AlphaComposite.SrcOver.derive(contentAlpha));
            super.paintComponent(g);
        }
    };

    /** 当前模式：横向或竖向 */
    private int mode = MODE_HORIZONTAL;
    /** 竖向模式下的侧栏宽度 */
    private int sidebarWidth = DEFAULT_SIDEBAR_W;

    /** 初始化动画寄存器：指示器 X/W/Y/H 平移缩放动画 + 内容透明度淡入淡出动画。 */
    @Override
    protected void initComponent() {
        super.initComponent();
        // M3#16 通道级脏区：指示器四通道共享同一供应商（指示条位移的像素全集）；
        // "content" 通道是整卡区 alpha 淡入淡出（视觉面 = 组件全界）→ 维持整绘。
        anim.register("indX", theme().getAnimBase(), Easing::easeInOut, this::indicatorDirtyBounds);
        anim.register("indW", theme().getAnimBase(), Easing::easeInOut, this::indicatorDirtyBounds);
        anim.register("indY", theme().getAnimBase(), Easing::easeInOut, this::indicatorDirtyBounds);   // 竖向模式指示器（左侧竖条）
        anim.register("indH", theme().getAnimBase(), Easing::easeInOut, this::indicatorDirtyBounds);
        anim.register("content", theme().getAnimBase(), Easing::easeInOut);
        anim.setProgress("content", 1f);
    }

    /**
     * 指示条脏区（M3#16，indX/indW/indY/indH 四通道共享）：起点矩形 ∪ 终点矩形 ∪
     * 当前插值矩形——位移全程可驻位置的全集包络（paint 以 [From,To] 插值 + Math.round
     * 落像素，floor/ceil 包络覆盖任一帧；管理器侧再叠加 per-channel 新旧并集记忆，
     * 双保险防残影）。竖向取左缘 2px 竖条、横向取底部 2px 横条（与 paintComponent
     * 同几何）。未布局/空表返回 null（整绘兜底）。
     */
    Rectangle indicatorDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0 || titles.isEmpty()) return null;
        float px = anim.getProgress("indX"), pw = anim.getProgress("indW");
        float py = anim.getProgress("indY"), ph = anim.getProgress("indH");
        float cx = indXFrom + (indXTo - indXFrom) * px;
        float cw = indWFrom + (indWTo - indWFrom) * pw;
        float cy = indYFrom + (indYTo - indYFrom) * py;
        float ch = indHFrom + (indHTo - indHFrom) * ph;
        if (mode == MODE_VERTICAL) {
            int y0 = (int) Math.floor(Math.min(Math.min(cy, indYFrom), indYTo));
            int y1 = (int) Math.ceil(Math.max(Math.max(cy + ch, indYFrom + indHFrom), indYTo + indHTo));
            return new Rectangle(0, y0, 2, y1 - y0);
        }
        int x0 = (int) Math.floor(Math.min(Math.min(cx, indXFrom), indXTo));
        int x1 = (int) Math.ceil(Math.max(Math.max(cx + cw, indXFrom + indWFrom), indXTo + indWTo));
        return new Rectangle(x0, HEADER_H - 2, x1 - x0, 2);
    }

    /**
     * 构造一个空的标签页组件，需通过 {@link #addTab(String, JComponent)} 手动添加标签。
     * 默认初始化为横向模式。
     */
    public AstTabs() {
        setLayout(new BorderLayout());
        // 卡片底走主题 token：light 下 fillBlank=白色（逐像素不变），dark 下为深色
        cardPanel.setBackground(theme().getFillBlank());
        cardPanel.setOpaque(false);
        applyModeBorders();
        add(cardPanel, BorderLayout.CENTER);
        setFocusable(true);
        addMouseListener(new MouseAdapter() {
            /**
             * 标签点击：先命中 × 关闭对应标签，否则命中标签即切换选中（禁用时忽略）。
             * W6 批次 B 起同时记录 tab 点击起点（× 命中标记 + 拖拽判据，见 release）。
             *
             * @param e 鼠标事件
             */
            public void mousePressed(MouseEvent e) {
                if (!isEnabled()) return;
                int closeIdx = closeHitAt(e.getX(), e.getY());
                tabClickPressClose = closeIdx >= 0;   // × 关闭语义优先（W6 批次 B：release 仲裁依据）
                if (e.getButton() == MouseEvent.BUTTON1) tabClickPress = e.getPoint();
                if (closeIdx >= 0) { removeTab(closeIdx); return; }
                int idx = tabIndexAt(e.getX(), e.getY());
                if (idx >= 0 && isTabEnabled(idx)) setSelectedIndex(idx);   // 批三：禁用标签不响应
            }
            /**
             * W6 批次 B（T4）：tab 点击 mouseReleased 左键无拖拽派发（AstHeatmap 统一口径）；
             * × 关闭区（press 已 removeTab，tabClickPressClose 记账）与禁用标签不派发——
             * 含重复点当前页（@tab-click 口径，与 setSelectedIndex 同序忽略解耦）。
             *
             * @param e 鼠标事件
             */
            public void mouseReleased(MouseEvent e) {
                boolean plainClick = e.getButton() == MouseEvent.BUTTON1
                        && tabClickPress != null
                        && tabClickPress.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                boolean wasClose = tabClickPressClose;
                tabClickPress = null;
                tabClickPressClose = false;
                if (!plainClick || wasClose || !isEnabled()) return;
                int idx = tabIndexAt(e.getX(), e.getY());
                if (idx >= 0 && isTabEnabled(idx)) fireTabClick(idx);
            }
            /**
             * 移出：清 hover 标签并重绘。
             *
             * @param e 鼠标事件（未使用）
             */
            public void mouseExited(MouseEvent e) {
                if (hoverIndex != -1) { hoverIndex = -1; repaint(); }
            }
        });
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            /**
             * 移动：hover 标签变化时更新并重绘（禁用时忽略）。
             *
             * @param e 鼠标事件
             */
            public void mouseMoved(MouseEvent e) {
                if (!isEnabled()) return;
                int idx = tabIndexAt(e.getX(), e.getY());
                if (idx != hoverIndex) { hoverIndex = idx; repaint(); }   // tabIndexAt 已扣表头偏移
            }
        });
        addKeyListener(new KeyAdapter() {
            /**
             * 键盘：方向键移动选中标签（竖向上下键 / 横向左右键）并消耗事件。
             *
             * @param e 按键事件
             */
            public void keyPressed(KeyEvent e) {
                if (!isEnabled() || titles.isEmpty()) return;
                int k = e.getKeyCode();
                if (mode == MODE_VERTICAL) {
                    if (k == KeyEvent.VK_DOWN) { moveActive(1); e.consume(); }
                    else if (k == KeyEvent.VK_UP) { moveActive(-1); e.consume(); }
                } else {
                    if (k == KeyEvent.VK_RIGHT) { moveActive(1); e.consume(); }
                    else if (k == KeyEvent.VK_LEFT) { moveActive(-1); e.consume(); }
                }
            }
        });
    }

    /**
     * 便捷构造器：根据标题数组创建标签页并自动添加空内容面板。
     *
     * @param tabTitles   标签标题数组，不能为 null
     * @param initialIndex 初始选中索引，范围为 0 到数组长度-1
     * @throws IllegalArgumentException 当 {@code tabTitles} 为 {@code null} 时抛出
     */
    public AstTabs(String[] tabTitles, int initialIndex) {
        this();
        if (tabTitles == null) throw failConstruction("tabTitles must not be null");
        for (String t : tabTitles) {
            JPanel p = new JPanel(new BorderLayout());
            p.setOpaque(false);
            addTab(t, p);
        }
        if (initialIndex >= 0 && initialIndex < tabTitles.length) {
            selected = initialIndex;
            if (initialIndex > 0) {
                // cards.show has been done by addTab for index 0 only, so switch if needed
                cards.show(cardPanel, String.valueOf(initialIndex));
            }
        }
    }

    /**
     * 添加一个标签及其对应的内容面板。
     *
     * @param title  标签标题
     * @param panel  内容面板
     */
    public void addTab(String title, JComponent panel) {
        titles.add(title);
        panels.add(panel);
        closableFlags.add(false);
        enabledFlags.add(true);
        iconFlags.add(null);
        cardPanel.add(panel, String.valueOf(titles.size() - 1));
        if (titles.size() == 1) cards.show(cardPanel, "0");
        // 2026-11-30 审计修复（Critical）：CardLayout.show 不触发布局，晚加页内容卡 bounds 停 0×0
        // （新标签可点、内容永久空白）——增删收口 revalidate
        revalidate();
        repaint();
    }

    /**
     * 设置指定标签是否可关闭（B1）：可关闭标签标题尾部绘制 ×（{@link AstIcon.Type#CLOSE}，
     * 自绘命中区 = 标题尾部 {@value #CLOSE_HIT_W}px），点击 × 关闭该标签（等同
     * {@link #removeTab(int)}），点击标题其余区域仍为选中。
     *
     * @param index    标签索引
     * @param closable true = 可关闭（默认 false）
     * @throws IllegalArgumentException 如果 index 越界（消息附值）
     */
    public void setTabClosable(int index, boolean closable) {
        checkTabIndex(index);
        closableFlags.set(index, closable);
        repaint();
    }

    /**
     * 判断指定标签是否可关闭。
     *
     * @param index 标签索引
     * @return 可关闭返回 true（默认 false）
     * @throws IllegalArgumentException 如果 index 越界（消息附值）
     */
    public boolean isTabClosable(int index) {
        checkTabIndex(index);
        return closableFlags.get(index);
    }

    /**
     * 设置指定标签是否可用（2026-11-06 批三）：false = 灰显（textDisabled）且点击/
     * 键盘不响应；不影响已选中态（禁用选中标签保持显示，仅阻止再进入）。
     *
     * @param index   标签索引
     * @param enabled true = 可用（默认）
     * @throws IllegalArgumentException 如果 index 越界
     */
    public void setTabEnabled(int index, boolean enabled) {
        checkTabIndex(index);
        enabledFlags.set(index, enabled);
        repaint();
    }

    /**
     * 查询指定标签是否可用（2026-11-06 批三）。
     *
     * @param index 标签索引
     * @return true 可用
     */
    public boolean isTabEnabled(int index) {
        checkTabIndex(index);
        return enabledFlags.get(index);
    }

    /**
     * 设置指定标签图标（2026-11-07 反馈功能④）：图标绘制在标题文字前置位，
     * 标签命中宽度自动计入（tabPositions/closeHitAt 同源不漂移）。null 清除。
     *
     * @param index 标签索引（越界抛 IAE）
     * @param icon  图标类型（null = 无图标）
     */
    public void setTabIcon(int index, AstIcon.Type icon) {
        checkTabIndex(index);
        iconFlags.set(index, icon);
        repaint();
    }

    /**
     * 查询指定标签图标（功能④；未设置 null）。
     */
    public AstIcon.Type getTabIcon(int index) {
        checkTabIndex(index);
        return iconFlags.get(index);
    }

    /**
     * 设置指定标签标题（W14-T4）：标题宽度变化联动表头命中几何（tabWidth/tabPositions
     * 同源实时计算，无额外缓存）与选中页指示条重排（{@link #slideIndicator} 按新文字宽
     * 重算居中位置——含改非选中页标题时前驱宽度变化的位移重排）。
     *
     * @param index 标签索引（越界抛 IAE，消息附值）
     * @param title 新标题
     * @throws IllegalArgumentException 如果 index 越界（消息附值）
     */
    public void setTabTitle(int index, String title) {
        checkTabIndex(index);
        titles.set(index, title);
        slideIndicator();
        repaint();
    }

    /**
     * 移除指定标签及其内容面板（B1）。移除后：
     * <ul>
     *   <li>关闭的是<b>选中</b>标签 → 选中（焦点）移到相邻标签（优先后继，末位取前驱），
     *       并触发 {@link ChangeListener}；</li>
     *   <li>关闭的是选中之前的标签 → 选中索引左移一格（原选中标签保持选中）；</li>
     *   <li>关闭的是选中之后的标签 → 选中不变；</li>
     *   <li>关闭监听器（{@link #addTabCloseListener(Consumer)}）收到<b>移除前</b>的索引。</li>
     * </ul>
     *
     * @param index 标签索引
     * @throws IllegalArgumentException 如果 index 越界（消息附值）
     */
    public void removeTab(int index) {
        checkTabIndex(index);
        titles.remove(index);
        closableFlags.remove(index);
        enabledFlags.remove(index);
        iconFlags.remove(index);
        cardPanel.remove(panels.remove(index));
        // CardLayout 按字符串索引键定位：移除后重排剩余面板的键，维持「索引即键」不变量
        for (int k = 0; k < panels.size(); k++) {
            cardPanel.add(panels.get(k), String.valueOf(k));
        }
        int old = selected;
        if (titles.isEmpty()) {
            selected = 0;
            indicatorInit = false;   // 复位：下次有标签时 paint 重新初始化指示器
        } else if (index == selected) {
            selected = Math.min(index, titles.size() - 1);   // 邻居：优先后继，末位取前驱
        } else if (index < selected) {
            selected = selected - 1;
        }
        if (!titles.isEmpty()) cards.show(cardPanel, String.valueOf(selected));
        revalidate();   // 审计同上：删页后剩余卡键重排，布局重算
        // 同索引接管（关选中标签后 selected 数值不变但指向已换）：内容已切换必须通知（2026-10-05 审查修复）
        if (selected != old || index == old) {
            slideIndicator();
            fireStateChanged();
        }
        repaint();
        for (Consumer<Integer> l : closeListeners) l.accept(index);
    }

    /**
     * 添加关闭事件监听器（多监听器）：标签被关闭（点击 × 或 {@link #removeTab(int)}）后
     * 回调，收被关闭标签的（移除前）索引。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addTabCloseListener(Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("close listener must not be null");
        closeListeners.add(l);
    }

    /**
     * 移除关闭事件监听器。
     *
     * @param l 监听器
     */
    public void removeTabCloseListener(Consumer<Integer> l) { closeListeners.remove(l); }

    // ==================== 表头 tab 点击回调（W6 批次 B，T4） ====================

    /**
     * tab 点击监听注册表（多播监听（强引用，开发规范 §8.1））。
     * 负载 = 页序（点击时的标签下标）。
     */
    private final org.swelement.core.ListenerList<Consumer<Integer>> tabClickListeners =
            new org.swelement.core.ListenerList<Consumer<Integer>>();

    /** tab 点击起点（拖拽判据，W6 批次 B）；null = 非 eligible press。 */
    private Point tabClickPress;

    /** 本次 press 是否命中 × 关闭区（关闭语义优先，release 不派发页点击）。 */
    private boolean tabClickPressClose;

    /**
     * 注册 tab 点击监听（W6 批次 B）：mouseReleased 左键、无拖拽（&lt;4px）且命中表头
     * 标签时回调页序——<b>含重复点当前页</b>（@tab-click 口径，与 {@link #setSelectedIndex}
     * 的同序忽略解耦）；× 关闭区/禁用标签/组件禁用不派发（既有语义优先）。
     *
     * @param l 监听器（null 抛 IAE——addTabCloseListener 同款先例）
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addTabClickListener(Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("tab click listener must not be null");
        tabClickListeners.add(l);
    }

    /** 注销 tab 点击监听（未注册时无操作）。 */
    public void removeTabClickListener(Consumer<Integer> l) { tabClickListeners.remove(l); }

    /** tab 点击派发（mouseReleased 左键无拖拽且命中标签时；内部）。 */
    private void fireTabClick(int tab) {
        for (Consumer<Integer> l : tabClickListeners.snapshot()) l.accept(Integer.valueOf(tab));
    }

    /** 校验标签索引，越界抛 IAE（消息附值）。 */
    private void checkTabIndex(int index) {
        if (index < 0 || index >= titles.size())
            throw new IllegalArgumentException("tab index out of range: " + index + " (size " + titles.size() + ")");
    }

    /**
     * 单个标签的命中宽度：2×TAB_PAD_X(32)（左内距+文字右内距）+ 标题文字宽，可关闭标签
     * 追加 × 命中区 {@value #CLOSE_HIT_W}px（tabPositions/tabIndexAt/slideIndicator 同源，避免漂移）。
     */
    int tabWidth(int i, FontMetrics fm) {
        AstIcon.Type ic = iconFlags.get(i);
        return 2 * TAB_PAD_X + fm.stringWidth(titles.get(i))
                + (ic != null ? tabIconSize() + theme().getSpaceSm() : 0)
                + (closableFlags.get(i) ? CLOSE_HIT_W : 0);
    }

    /** 标签图标尺寸（功能④）：标题行高内缩 md（与 Menu 项图标同口径）。 */
    private int tabIconSize() { return HEADER_H - theme().getSpaceMd(); }

    /**
     * × 命中测试（B1）：返回指针所在的<b>可关闭标签</b>索引；未落在任何 × 命中区返回 -1。
     * 横向 = 标题尾部 {@value #CLOSE_HIT_W}px；竖向 = 行右缘（侧栏宽内）尾部
     * {@value #CLOSE_HIT_W}px。包内可见，供 selfCheck 行为断言。
     */
    int closeHitAt(int px, int py) {
        if (titles.isEmpty() || px < 0 || py < 0) return -1;
        if (mode == MODE_VERTICAL) {
            if (py >= titles.size() * ROW_H || px < sidebarWidth - CLOSE_HIT_W || px >= sidebarWidth) return -1;
            int row = py / ROW_H;
            return closableFlags.get(row) ? row : -1;
        }
        if (py >= HEADER_H) return -1;
        FontMetrics fm = getFontMetrics(theme().getFontSmall());
        int x = 0;
        for (int i = 0; i < titles.size(); i++) {
            int w = tabWidth(i, fm);
            if (closableFlags.get(i) && px >= x + w - CLOSE_HIT_W && px < x + w) return i;
            x += w;
        }
        return -1;
    }

    /**
     * × 墨色（非文本元素）：textSecondary 派生到对卡片底（fillBlank）≥3:1
     * （双主题自动定向，selectedInk 同式派生口径）。
     */
    Color closeInk() {
        return ElementTheme.ensureContrast(theme().getTextSecondary(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 获取当前选中的标签索引。
     *
     * @return 选中索引，默认 0
     */
    public int getSelectedIndex() { return selected; }

    /** 页签数（2026-11-30 演示页新增的公开读口；titles 与 panels 恒等长）。 */
    public int getTabCount() { return titles.size(); }

    /**
     * 名称钩子：批次三 · 3b 读时写回型迁移，写点覆盖缺陷随迁移消除（3a AstChart 先例）；
     * 名称 = 选中页签名（每次取用即刷新——选择动态）；无选中页签时返回 null（保留清名语义）。
     */
    @Override
    protected String accessibleName() {
        return (selected >= 0 && selected < titles.size()) ? titles.get(selected) : null;
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：页标签列表。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.PAGE_TAB_LIST;
    }

    /**
     * 获取当前选中的标签标题。
     *
     * @return 选中标题，无选中标签时返回 null
     */
    public String getSelectedTitle() {
        return (selected >= 0 && selected < titles.size()) ? titles.get(selected) : null;
    }

    /**
     * 添加选中变化事件监听器。
     *
     * @param l 监听器
     */
    public void addChangeListener(ChangeListener l) { listenerList.add(ChangeListener.class, l); }

    /**
     * 移除选中变化事件监听器。
     *
     * @param l 监听器
     */
    public void removeChangeListener(ChangeListener l) { listenerList.remove(ChangeListener.class, l); }

    /** 派发选中变化事件给所有已注册的 ChangeListener。 */
    private void fireStateChanged() {
        ChangeListener[] ls = listenerList.getListeners(ChangeListener.class);
        if (ls.length == 0) return;
        javax.swing.event.ChangeEvent ev = new javax.swing.event.ChangeEvent(this);
        for (ChangeListener l : ls) l.stateChanged(ev);
    }

    // ==================== W14-T4：页签离开前拦截（before-leave veto） ====================

    /**
     * 页签离开前拦截器（W14-T4）：{@code test} 收<b>目标页</b>索引，返回 false 阻止本次
     * 切换（选中状态与 {@link ChangeListener} 通知均不变）；null = 不拦截（默认）。
     * <p><b>拦截点 = {@link #setSelectedIndex} 主路径单点收口</b>——三个切换入口统一经过：
     * 点击页签表头（mousePressed → setSelectedIndex）、键盘方向键（keyPressed :222 区 →
     * {@link #moveActive} → setSelectedIndex）、编程式 setSelectedIndex。
     * <b>× 关闭不经本拦截器</b>：关闭走独立 removeTab 通路（第 1 节裁决——切换拦截语义
     * 只管「换页」，不阻止「关页」）。</p>
     */
    private java.util.function.Predicate<Integer> beforeLeaveListener;

    /**
     * 设置页签离开前拦截器（W14-T4）。
     * <p>拦截范围写死：点击页签表头 / 键盘方向键 / 编程式 {@link #setSelectedIndex}
     * 三入口统一拦截（单点收口于 setSelectedIndex）；<b>× 关闭不受拦截</b>（独立
     * removeTab 通路，不征询拦截器）。返回 false 时选中状态与 ChangeListener 通知
     * 均保持不变。</p>
     *
     * @param l 拦截器（收目标页索引，返回 false 阻止切换；null = 清除）
     */
    public void setBeforeLeaveListener(java.util.function.Predicate<Integer> l) {
        this.beforeLeaveListener = l;
    }

    /**
     * 设置当前选中的标签索引。
     * <p>W14-T4：切换前征询 {@link #beforeLeaveListener}（三入口单点收口）——
     * 被否决时状态与通知均不变。</p>
     *
     * @param i 目标索引，超出范围或与当前值相同则忽略
     * @throws IndexOutOfBoundsException 如果 i 为负或 &gt;= 标签数量
     */
    public void setSelectedIndex(int i) {
        if (i < 0 || i >= titles.size() || i == selected) return;
        // W14-T4 三入口单点拦截：目标页被否决 → 本次切换整体取消（状态/通知均不变）
        if (beforeLeaveListener != null && !beforeLeaveListener.test(Integer.valueOf(i))) return;
        selected = i;
        cards.show(cardPanel, String.valueOf(i));
        anim.go("content", 0f, 1f);
        slideIndicator();
        scrollSelectedIntoView();   // 审计：选中标签滚入视野（表头溢出可达性）
        repaint();
        fireStateChanged();
    }

    /** 计算每个标签的 X 坐标位置数组，从左到右排列（可关闭标签含 × 命中区宽）。 */
    private int[] tabPositions() {
        FontMetrics fm = getFontMetrics(theme().getFontSmall());
        int[] xs = new int[titles.size()];
        int x = 0;
        for (int i = 0; i < titles.size(); i++) {
            xs[i] = x;
            x += tabWidth(i, fm);
        }
        return xs;
    }

    /** 命中测试：返回指针下的标签索引，越界/空白返回 -1。包内可见，供 selfCheck 行为断言。 */
    int tabIndexAt(int px, int py) {
        if (titles.isEmpty()) return -1;
        if (mode == MODE_VERTICAL) {
            if (px < 0 || px >= sidebarWidth) return -1;
            if (py < 0 || py >= titles.size() * ROW_H) return -1;
            return py / ROW_H;
        }
        if (py < 0 || py >= HEADER_H) return -1;
        int x = -headerScrollX;   // 审计：命中与绘制统一扣减表头滚动偏移
        FontMetrics fm = getFontMetrics(theme().getFontSmall());
        for (int i = 0; i < titles.size(); i++) {
            int w = tabWidth(i, fm);
            if (px >= x && px < x + w) return i;
            x += w;
        }
        return -1;
    }

    /**
     * 方向键在标签间移动 selected（clamp，不回绕）。
     *
     * @param dir 方向，1 表示下一个，-1 表示上一个
     */
    void moveActive(int dir) {
        if (titles.isEmpty()) return;
        int n = titles.size();
        int next = selected + dir;
        if (next < 0) next = 0;
        if (next >= n) next = n - 1;
        setSelectedIndex(next);
    }

    /** 获取当前选中索引（包内可见，供 selfCheck 行为断言）。 */
    int getActiveIndex() { return selected; }

    /**
     * 设置标签排列模式。
     *
     * @param m 模式，{@link #MODE_HORIZONTAL} 或 {@link #MODE_VERTICAL}
     * @throws IllegalArgumentException 如果传入非法模式值
     */
    public void setMode(int m) {
        if (m != MODE_HORIZONTAL && m != MODE_VERTICAL) throw new IllegalArgumentException("invalid mode: " + m);
        this.mode = m;
        applyModeBorders();
        revalidate();
        repaint();
    }
    /**
     * 获取当前模式。
     *
     * @return 当前模式（MODE_HORIZONTAL 或 MODE_VERTICAL）
     */
    public int getMode() { return mode; }
    /**
     * 判断是否为竖向模式。
     *
     * @return 竖向模式返回 true，否则返回 false
     */
    public boolean isVertical() { return mode == MODE_VERTICAL; }

    /**
     * 设置竖向模式下的侧栏宽度。
     *
     * @param w 侧栏宽度，必须大于 0
     * @throws IllegalArgumentException 如果 w &lt;= 0
     */
    public void setSidebarWidth(int w) {
        if (w <= 0) throw new IllegalArgumentException("sidebarWidth must be > 0");
        this.sidebarWidth = w;
        if (mode == MODE_VERTICAL) applyModeBorders();
        revalidate();
        repaint();
    }

    /** 根据当前模式为 cardPanel 设置对应的边距。 */
    private void applyModeBorders() {
        // 2026-11-30 间距审计：结构偏移（HEADER_H/sidebarWidth，非间距 token）之外，
        // 内容页统一 md(16) 左右/下呼吸（内容不再贴组件左右下缘）
        if (mode == MODE_VERTICAL) {
            // 结构尺寸豁免（spec §9.3）：左内距=sidebarWidth 布局偏移量，非间距 token。
            cardPanel.setBorder(new EmptyBorder(0, sidebarWidth, theme().getSpaceMd(), theme().getSpaceMd()));
        } else {
            // 结构尺寸豁免（spec §9.3）：上内距=HEADER_H 标题栏高度常量，非间距 token。
            cardPanel.setBorder(new EmptyBorder(HEADER_H, theme().getSpaceMd(),
                    theme().getSpaceMd(), theme().getSpaceMd()));
        }
    }

    /** 触发动画：将指示器移动到选中标签的位置（滑动效果）。 */
    private void slideIndicator() {
        FontMetrics fm = getFontMetrics(theme().getFontSmall());
        if (mode == MODE_VERTICAL) {
            int y = 0;
            for (int i = 0; i < titles.size(); i++) {
                int h = ROW_H;
                if (i == selected) {
                    indYFrom = indYFrom + (indYTo - indYFrom) * anim.getProgress("indY");
                    indHFrom = indHFrom + (indHTo - indHFrom) * anim.getProgress("indH");
                    indYTo = y;
                    indHTo = h;
                    anim.go("indY", 0f, 1f);
                    anim.go("indH", 0f, 1f);
                    return;
                }
                y += h;
            }
        } else {
            int x = 0;
            for (int i = 0; i < titles.size(); i++) {
                int w = tabWidth(i, fm);
                if (i == selected) {
                    indXFrom = indXFrom + (indXTo - indXFrom) * anim.getProgress("indX");
                    indWFrom = indWFrom + (indWTo - indWFrom) * anim.getProgress("indW");
                    // 评审批 D：指示条宽 = 内容宽 + IND_EXTRA(8)，在标签内居中。
                    // 功能④修正（2026-11-07）：内容宽 = 文字宽 +（图标 ? 图标宽+间距 : 0）
                    // ——有图标时指示条以「图标+文字」整体为中心（原式假设内容恒为纯文字，
                    // 图标把文字右移后指示条偏左、盖不满标题）。无图标时 contentW = textW，
                    // 起点化简回 x + (2*TAB_PAD_X − IND_EXTRA)/2（与原式逐位一致，零回归）。
                    // B1：可关闭标签的标签宽含 × 命中区，指示条仍以标题内容为中心。
                    AstIcon.Type sic = iconFlags.get(i);
                    int contentW = fm.stringWidth(titles.get(i))
                            + (sic != null ? tabIconSize() + theme().getSpaceSm() : 0);
                    indXTo = x + (w - contentW - IND_EXTRA) / 2;
                    indWTo = contentW + IND_EXTRA;
                    anim.go("indX", 0f, 1f);
                    anim.go("indW", 0f, 1f);
                    return;
                }
                x += w;
            }
        }
    }

    /** 自绘标签标题与滑动指示器。 */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float indX = indXFrom + (indXTo - indXFrom) * anim.getProgress("indX");
        float indW = indWFrom + (indWTo - indWFrom) * anim.getProgress("indW");
        float indY = indYFrom + (indYTo - indYFrom) * anim.getProgress("indY");
        float indH = indHFrom + (indHTo - indHFrom) * anim.getProgress("indH");
        // 卡片底走主题 token：light 下 fillBlank=白色（逐像素不变），dark 下为深色
        g2.setColor(theme().getFillBlank());
        g2.fillRect(0, 0, getWidth(), getHeight());
        // 2026-11-30 审计挂账清偿：零页签空态占位（paint 级——不引入子件，
        // SectionCard「切页签后无散落 JLabel」契约保持）
        if (titles.isEmpty()) {
            g2.setColor(theme().getTextPlaceholder());
            g2.setFont(theme().getFontSmall());
            FontMetrics efm = g2.getFontMetrics();
            String hint = org.swelement.framework.util.AstMessages.get("tabs.empty");
            String hint2 = org.swelement.framework.util.AstMessages.get("tabs.empty-desc");
            g2.drawString(hint, (getWidth() - efm.stringWidth(hint)) / 2f,
                    getHeight() / 2f - 4f);
            g2.setFont(theme().getFontSmall());
            g2.drawString(hint2, (getWidth() - g2.getFontMetrics().stringWidth(hint2)) / 2f,
                    getHeight() / 2f + 16f);
            g2.dispose();
            return;
        }
        g2.setFont(theme().getFontSmall()); // S-9：标签为行文字 → small 档 14
        FontMetrics fm = g2.getFontMetrics();
        int[] xs = tabPositions();
        // 审计：横向表头滚动偏移——标签行整体左移（滚轮调偏移），右缘裁剪；指示器随 xs 同步偏移
        if (mode == MODE_HORIZONTAL && headerScrollX > 0) {
            g2.translate(-headerScrollX, 0);
            g2.setClip(headerScrollX, 0, getWidth(), HEADER_H);
        }
        for (int i = 0; i < titles.size(); i++) {
            Color label;
            if (!enabledFlags.get(i)) {
                label = theme().getTextDisabled();   // 批三：禁用标签灰显
            } else {
                label = i == selected ? selectedInk()
                        : (i == hoverIndex ? hoverInk() : theme().getTextPrimary());
            }
            g2.setColor(label);
            assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstTabs unselected text on fillBlank");
            // 功能④（2026-11-07）：标签图标画在标题前，文字右移图标宽+间距（两模式同律）。
            // 横向模式 x 基准 = xs[i]；纵向 = 0。paintIcon 画在 (0,0)..(size)——先 translate
            int tx = TAB_PAD_X;
            AstIcon.Type tic = iconFlags.get(i);
            if (tic != null) {
                int iconBaseX = (mode == MODE_VERTICAL ? 0 : xs[i]) + tx;
                int iconY = (mode == MODE_VERTICAL ? i * ROW_H + (ROW_H - tabIconSize()) / 2
                        : (HEADER_H - tabIconSize()) / 2);
                Graphics2D ig = (Graphics2D) g2.create();
                ig.translate(iconBaseX, iconY);
                AstIcon.paintIcon(ig, tic, label, tabIconSize(), 0f);
                ig.dispose();
                tx += tabIconSize() + theme().getSpaceSm();
            }
            if (mode == MODE_VERTICAL) {
                g2.drawString(titles.get(i), tx, i * ROW_H + (ROW_H - fm.getHeight()) / 2f + fm.getAscent());
                if (closableFlags.get(i)) paintCloseIcon(g2, sidebarWidth - CLOSE_HIT_W, i * ROW_H + (ROW_H - CLOSE_ICON_SIZE) / 2);
            } else {
                g2.drawString(titles.get(i), xs[i] + tx, (HEADER_H - fm.getHeight()) / 2f + fm.getAscent());
                if (closableFlags.get(i)) {
                    int w = tabWidth(i, fm);
                    paintCloseIcon(g2, xs[i] + w - CLOSE_HIT_W + (CLOSE_HIT_W - CLOSE_ICON_SIZE) / 2,
                            (HEADER_H - CLOSE_ICON_SIZE) / 2);
                }
            }
        }
        if (!indicatorInit && !titles.isEmpty()) {
            indicatorInit = true;
            // 与 slideIndicator 同一居中公式：起点 = xs + (2*TAB_PAD_X − IND_EXTRA)/2（文字宽抵消，
            // 常量偏移）——原式漏 +textW 使长标题首绘指示条左溢出组件，公式化修正为两处同源
            indXFrom = xs[selected] + (2 * TAB_PAD_X - IND_EXTRA) / 2;
            indXTo = indXFrom;
            indWFrom = fm.stringWidth(titles.get(selected)) + IND_EXTRA; // 评审批 D：文字宽+IND_EXTRA
            indWTo = indWFrom;
            indYFrom = selected * ROW_H;
            indYTo = selected * ROW_H;
            indHFrom = ROW_H;
            indHTo = ROW_H;
        }
        g2.setColor(selectedInk());
        if (mode == MODE_VERTICAL) {
            g2.fillRect(0, Math.round(indY), 2, Math.round(indH));
        } else {
            g2.fillRect(Math.round(indX), HEADER_H - 2, Math.round(indW), 2);
        }
        g2.dispose();
    }

    /** 绘制 × 关闭图标（B1）：AstIcon.CLOSE 矢量，位置为图标左上角。 */
    private void paintCloseIcon(Graphics2D g2, int x, int y) {
        Graphics2D ig = (Graphics2D) g2.create();
        ig.translate(x, y);
        AstIcon.paintIcon(ig, AstIcon.Type.CLOSE, closeInk(), CLOSE_ICON_SIZE, 0f);
        ig.dispose();
    }

    // ==================== M3#16 像素不变断言工具（包内可见，各接入组件 selfCheck 复用；AstTableCore.regionEquals 包内复用先例） ====================

    /**
     * 两帧差异是否<b>完全限于</b> [x0..x1]×[y0..y1] 矩形内（含端点，矩形外逐位相同）
     * ——脏区供应商返回「视觉变化像素全集」的差分论证（P1 perf-table diffConfined 同款）。
     */
    static boolean diffConfined(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b,
                                int x0, int y0, int x1, int y1) {
        int w = Math.min(a.getWidth(), b.getWidth()), h = Math.min(a.getHeight(), b.getHeight());
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if ((x < x0 || x > x1 || y < y0 || y > y1) && a.getRGB(x, y) != b.getRGB(x, y))
                    return false;
        return true;
    }

    /** [x0..x1]×[y0..y1] 矩形内是否存在任一像素差异（防空转断言）。 */
    static boolean anyDiff(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b,
                           int x0, int y0, int x1, int y1) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) return true;
        return false;
    }

    /** 两图全幅逐像素一致（双路渲染等价证明：脏区裁剪重绘 == 整绘）。 */
    static boolean samePixels(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        for (int y = 0; y < a.getHeight(); y++)
            for (int x = 0; x < a.getWidth(); x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
        return true;
    }

    /**
     * 两图在 [x0..x1]×[y0..y1]（含端点）区域内逐像素一致（双路等价的区域版）。
     * <p>用于无背景填充的透明底组件：整绘会顺带重画带外静态内容，其 LCD 文字/AA
     * 边缘在旧帧上多累积一步（真实 Swing 全量重绘同样存在且收敛，脏区重绘严格更少
     * 累积）——带外差异属该既有属性，双路等价按「同前帧内容下脏区内逐位一致」断言。</p>
     */
    static boolean samePixelsInRect(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b,
                                    int x0, int y0, int x1, int y1) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
        return true;
    }

    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /**
     * 选中标签墨色（同时用于选中标签文字与指示器）：主色沿"远离卡片底"方向推进到
     * ≥ 4.5:1 的主题派生色。
     * <p>原实现直接用 {@code primary} 画选中标签与指示器，对卡片底（fillBlank）
     * light 仅 2.78:1 —— 文字不达 AA（4.5），light 连
     * 非文字元素的 3.0 都不到（dark 6.63:1 达标）。借
     * {@link ElementTheme#ensureContrast(Color, Color, float)} 按对照面明暗自动定向：
     * 浅色主题向黑加深、深色主题向白提亮，双主题派生后均 ≥ 4.5:1（指示器作为非文字
     * 元素 ≥ 3.0:1 的下限被同一派生色覆盖）。</p>
     */
    Color selectedInk() {
        return ElementTheme.ensureContrast(theme().getPrimary(), theme().getFillBlank(), 4.5f);
    }

    /**
     * hover 标签墨（评审批 D）：textPrimary lerp 到 selectedInk 50%——EP hover 文字变
     * primary 惯例的克制版（半程插值仍 ≥4.5:1，selfCheck 断言）。
     */
    Color hoverInk() {
        return lerp(theme().getTextPrimary(), selectedInk(), 0.5f);
    }

    /**
     * 获取 preferred size，竖向模式根据标签数量计算高度。
     * <p>横向模式（2026-11-30 审计修复）：原固定 480×240 与内容无关——多标签整段裁剪不可达、
     * 超大内容静默裁剪。现宽度 = max(480, 全部标签宽 + 边距)，高度 = max(240, 当前内容卡首选高)；
     * 超出容器宽的部分由外层滚动/裁剪承担（表头溢出滚动见 tabHeader 溢出兜底绘制说明）。</p>
     */
    @Override
    public Dimension getPreferredSize() {
        if (mode == MODE_VERTICAL) {
            int h = Math.max(titles.size() * ROW_H, 200);
            return new Dimension(sidebarWidth + CONTENT_W, h);
        }
        int[] xs = tabPositions();
        int tabsW = xs.length > 0 ? xs[xs.length - 1] + TAB_PAD_X : 0;
        int w = Math.max(480, tabsW + 2);
        Component cur = panels.isEmpty() ? null : panels.get(Math.min(selected, panels.size() - 1));
        int h = Math.max(240, cur != null ? cur.getPreferredSize().height : 0);
        return new Dimension(w, h);
    }

    // --- Self-check ---

    /** 自检：验证标签增删、选中切换、事件派发、绘制、对比度、竖向模式及边界参数等。 */
    @Override
    protected void selfCheck() {
        // ---- 2026-11-30 审计 Critical 钉（真窗：revalidate 仅对 displayable 组件生效）：
        // ① addTab 后内容卡已布局（原 CardLayout.show 不触发布局，晚加页 0×0 永久空白）；
        // ② 表头滚动后越界标签可达（原 12 标签只可点前几个）。----
        final Throwable[] tabsErr = {null};
        final JFrame[] tabsHolder = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstTabs at = new AstTabs(new String[]{"A"}, 0);
                    JPanel late = new JPanel();
                    late.setPreferredSize(new java.awt.Dimension(200, 100));
                    JFrame f = new JFrame("AstTabs audit SC");
                    f.getContentPane().add(at);
                    f.setSize(520, 300);
                    f.setLocation(-4000, -4000);
                    f.setVisible(true);
                    tabsHolder[0] = f;
                    at.addTab("晚加页", late);
                    at.setSelectedIndex(1);
                    f.validate();   // EDT 内同步校验（本钉整体经外层 invokeAndWait 在 EDT 跑——内层再泵会 invokeAndWait 崩）
                    assert late.getWidth() > 0 && late.getHeight() > 0
                            : "① addTab 后内容卡应已布局, got " + late.getSize();

                    AstTabs sw = new AstTabs(new String[]{"标签零", "标签一", "标签二", "标签三", "标签四",
                            "标签五", "标签六", "标签七", "标签八", "标签九", "标签十", "标签十一"}, 0);
                    JFrame f2 = new JFrame("AstTabs overflow SC");
                    f2.getContentPane().add(sw);
                    f2.setSize(520, 300);
                    f2.setLocation(-4000, -4000);
                    f2.setVisible(true);
                    f2.validate();   // EDT 内同步校验
                    int reachableBefore = 0;
                    for (int i = 0; i < 12; i++) {
                        int[] xs = sw.tabPositions();
                        FontMetrics fm = sw.getFontMetrics(sw.theme().getFontSmall());
                        int cx = xs[i] - sw.headerScrollX + fm.stringWidth(sw.titles.get(i)) / 2;
                        if (cx >= 0 && cx < sw.getWidth() && sw.tabIndexAt(cx, 10) == i) reachableBefore++;
                    }
                    sw.headerScrollX = sw.headerScrollMax();
                    int reachableAfter = 0;
                    int lastCx = -1;
                    for (int i = 0; i < 12; i++) {
                        int[] xs = sw.tabPositions();
                        FontMetrics fm = sw.getFontMetrics(sw.theme().getFontSmall());
                        int cx = xs[i] - sw.headerScrollX + fm.stringWidth(sw.titles.get(i)) / 2;
                        if (cx >= 0 && cx < sw.getWidth() && sw.tabIndexAt(cx, 10) == i) reachableAfter++;
                        if (i == 11) lastCx = cx;
                    }
                    assert reachableAfter >= reachableBefore
                            : "② 滚动偏移后可达标签数不得减少: " + reachableAfter + " < " + reachableBefore;
                    assert lastCx >= 0 && lastCx < sw.getWidth() && sw.tabIndexAt(lastCx, 10) == 11
                            : "② 满滚动后末标签应可达: cx=" + lastCx;
                    f.dispose();
                    f2.dispose();   // 两窗都拆：残留 displayable 窗会把 AWT 线程钉成非守护，JVM 退出挂死
                } catch (Throwable t) { tabsErr[0] = t; }
            }});
        } catch (Exception ignore) { }
        if (tabsErr[0] != null) throw new RuntimeException(tabsErr[0]);
        if (tabsHolder[0] != null) tabsHolder[0].dispose();

        // S-9 字号映射：标签行文字 = small 档 14（tabPositions 度量与 token 绑定）
        AstTabs f9 = new AstTabs(new String[]{"Tab1", "Tab2"}, 0);
        int[] xs = f9.tabPositions();
        assert xs[1] == 2 * TAB_PAD_X + f9.getFontMetrics(theme().getFontSmall()).stringWidth("Tab1")
                : "标签宽度度量应基于 small 档 14 + 2*TAB_PAD_X, xs[1]=" + xs[1];
        assert theme().getFontSmall().getSize2D() == 14f
                : "标签字号应为 small 档 14, got " + theme().getFontSmall().getSize2D();
        // S-10 时长 token：指示器滑动（indX/indH）= base 档
        assert f9.anim.get("indX").getBaseDurationMs() == theme().getAnimBase()
                : "Tabs 指示器时长应为 base 档, got " + f9.anim.get("indX").getBaseDurationMs();
        assert theme().getAnimBase() == 220 : "base 档应为 220ms";

        // Basic tab operations
        AstTabs tabs = new AstTabs(new String[]{"Tab1", "Tab2", "Tab3"}, 0);
        assert tabs.getSelectedIndex() == 0 : "initial index 0";
        assert "Tab1".equals(tabs.getSelectedTitle()) : "initial title";

        tabs.setSelectedIndex(1);
        assert tabs.getSelectedIndex() == 1 : "switched to 1";
        assert "Tab2".equals(tabs.getAccessibleContext().getAccessibleName())
                : "M3-14 语义名随选中页刷新";
        assert "Tab2".equals(tabs.getSelectedTitle()) : "title 2";

        tabs.setSelectedIndex(2);
        assert tabs.getSelectedIndex() == 2 : "switched to 2";

        // Invalid index ignored
        tabs.setSelectedIndex(-1);
        assert tabs.getSelectedIndex() == 2 : "invalid -1 ignored";
        tabs.setSelectedIndex(99);
        assert tabs.getSelectedIndex() == 2 : "invalid 99 ignored";

        // Same index ignored
        tabs.setSelectedIndex(2);
        assert tabs.getSelectedIndex() == 2 : "same index ignored";

        // Add tab after creation
        tabs.addTab("Tab4", new JPanel());
        assert tabs.getSelectedIndex() == 2 : "addTab doesn't change selection";

        // Change listener
        final int[] changed = {-1};
        tabs.addChangeListener(new ChangeListener() {
            /**
             * 自检探针：记录 ChangeEvent 触发后的选中索引。
             *
             * @param e 变化事件（未使用）
             */
            public void stateChanged(javax.swing.event.ChangeEvent e) {
                changed[0] = tabs.getSelectedIndex();
            }
        });
        tabs.setSelectedIndex(0);
        assert changed[0] == 0 : "listener fired";

        // Paint test on EDT
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstTabs t = new AstTabs(new String[]{"A", "B"}, 0);
            t.setBounds(0, 0, 400, 240);
            t.setSelectedIndex(1);
            t.anim.setProgress("indX", 1f); t.anim.setProgress("indW", 1f); // 指示器归位（自检不走时钟）
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(400, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = img.createGraphics();
            gg.setColor(Color.WHITE); gg.fillRect(0, 0, 400, 240);
            try { t.paint(gg); } finally { gg.dispose(); }
            // 指示器（非文字元素）对卡片底 ≥ 3.0:1：采样选中标签指示器条内一点实测。
            // 评审批 D 后指示条 = 文字宽+IND_EXTRA 且在标签内居中（起点 = xs[1] + (2*TAB_PAD_X-IND_EXTRA)/2），
            // 采样点取条起点 +4 落在条内。
            int indX1 = 2 * TAB_PAD_X + t.getFontMetrics(theme().getFontSmall()).stringWidth("A");
            Color ind = new Color(img.getRGB(indX1 + (2 * TAB_PAD_X - IND_EXTRA) / 2 + 4, HEADER_H - 1), true);
            assertContrast(ind, theme().getFillBlank(), "AstTabs indicator on fillBlank (non-text)", 3.0f);
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // Contrast: unselected tab text on themed card background (light: fillBlank=white, 不变)
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstTabs unselected text on fillBlank");

        // --- dark 分支（回归：卡片底/未选中标签文字曾硬编码白色，深色主题下不可见）---
        // 修复后卡片底 = theme().getFillBlank()（dark 下为深色）、文字 = textPrimary：
        // 切深色主题后重跑对比度断言与离屏绘制，采样标签区底色像素 == fillBlank，finally 恢复。
        String savedDarkTheme = ThemeManager.getCurrent().getName();
        try {
            ThemeManager.setCurrent("element-dark");
            assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                    "AstTabs unselected text on fillBlank (dark)");
            final Throwable[] derr = {null};
            final java.awt.image.BufferedImage[] dimgHolder = {null};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstTabs dt = new AstTabs(new String[]{"A", "B"}, 0);
                dt.setBounds(0, 0, 400, 240);
                dt.setSelectedIndex(1);
                java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                        400, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D dgg = dimg.createGraphics();
                try { dt.paint(dgg); } finally { dgg.dispose(); }
                dimgHolder[0] = dimg;
            }}); } catch (Throwable t) { derr[0] = t; }
            if (derr[0] != null) throw new RuntimeException(derr[0]);
            // 离屏绘制同时触发 paint 路径内的 assertContrast；采样底色像素应为 fillBlank
            java.awt.image.BufferedImage dimg = dimgHolder[0];
            Color dfb = ThemeManager.getCurrent().getFillBlank();
            int px = dimg.getRGB(200, 120);
            int dSample = Math.abs(((px >> 16) & 0xFF) - dfb.getRed())
                    + Math.abs(((px >> 8) & 0xFF) - dfb.getGreen())
                    + Math.abs((px & 0xFF) - dfb.getBlue());
            assert dSample <= 6 : "dark tabs bg should equal fillBlank, px=" + px
                    + " fillBlank=" + dfb.getRGB();
        } finally {
            ThemeManager.setCurrent(savedDarkTheme);
        }

        // --- 选中标签墨色/指示器：双主题对比度矩阵 ---
        // 背景：选中标签文字与指示器曾直接用 primary —— 对卡片底（fillBlank）light 仅 2.78:1，
        // 文字不达 AA 4.5（light 连非文字 3.0 都不到；dark
        // 6.63:1 达标）。修复为 selectedInk() 主题派生后，逐主题断言派生色 ≥ 4.5:1，并采样
        // 指示器像素印证"绘制确实使用了派生色"（文字与指示器同一派生色，4.5 覆盖非文字 3.0）。
        String savedInkTheme = theme().getName();
        try {
            for (String themeName : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(themeName);
                Color ink = selectedInk();
                assertContrast(ink, theme().getFillBlank(),
                        "AstTabs selectedInk on fillBlank [" + themeName + "]", 4.5f);
                final String fName = themeName;
                final java.awt.image.BufferedImage[] iimgHolder = {null};
                final Throwable[] ierr = {null};
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    AstTabs it = new AstTabs(new String[]{"A", "B"}, 0);
                    it.setBounds(0, 0, 400, 240);
                    it.setSelectedIndex(1);
                    it.anim.setProgress("indX", 1f); it.anim.setProgress("indW", 1f);
                    java.awt.image.BufferedImage iimg = new java.awt.image.BufferedImage(
                            400, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D igg = iimg.createGraphics();
                    try { it.paint(igg); } finally { igg.dispose(); }
                    iimgHolder[0] = iimg;
                }}); } catch (Throwable x) { ierr[0] = x; }
                if (ierr[0] != null) throw new RuntimeException(ierr[0]);
                // 指示器（选中标签 1）：评审批 D 后条 = 文字宽+IND_EXTRA 且在标签内居中
                //（起点 = xs[1] + (2*TAB_PAD_X-IND_EXTRA)/2），采样点取条起点 +4 落在条内
                int sx = 2 * TAB_PAD_X + getFontMetrics(theme().getFontSmall()).stringWidth("A")
                        + (2 * TAB_PAD_X - IND_EXTRA) / 2 + 4;
                Color sampled = new Color(iimgHolder[0].getRGB(sx, HEADER_H - 1), true);
                int dSample = Math.abs(sampled.getRed() - ink.getRed())
                        + Math.abs(sampled.getGreen() - ink.getGreen())
                        + Math.abs(sampled.getBlue() - ink.getBlue());
                assert dSample <= 6 : "[" + fName + "] 指示器应使用派生墨色, expect "
                        + ink + " got " + sampled;
                assertContrast(sampled, theme().getFillBlank(),
                        "AstTabs indicator pixel on fillBlank [" + fName + "]", 4.5f);
            }
        } finally {
            if (!theme().getName().equals(savedInkTheme)) {
                ThemeManager.setCurrent(savedInkTheme);
            }
        }

        // --- 竖向模式（与 AstMenu 同一 setMode 形状）---
        AstTabs vtabs = new AstTabs(new String[]{"Tab1", "Tab2", "Tab3"}, 0);
        vtabs.setMode(AstTabs.MODE_VERTICAL);
        Dimension vp = vtabs.getPreferredSize();
        assert vp.width == DEFAULT_SIDEBAR_W + CONTENT_W : "vertical width = sidebarWidth+CONTENT_W, got " + vp.width;
        assert vp.height == Math.max(3 * ROW_H, 200) : "vertical height, got " + vp.height;
        // 自定义侧栏宽传播（demo 迁移：组件原只断默认宽）
        vtabs.setSidebarWidth(200);
        Dimension vpc = vtabs.getPreferredSize();
        assert vpc.width == 200 + CONTENT_W
                : "自定义侧宽 vertical width = 200+CONTENT_W, got " + vpc.width;
        vtabs.setSidebarWidth(DEFAULT_SIDEBAR_W); // 现场恢复

        // 命中测试
        assert vtabs.tabIndexAt(10, 40) == 1 : "vertical row1 hit, got " + vtabs.tabIndexAt(10, 40);
        assert vtabs.tabIndexAt(10, 5) == 0 : "vertical row0 hit, got " + vtabs.tabIndexAt(10, 5);
        assert vtabs.tabIndexAt(10, 200) == -1 : "vertical out of range -> -1";
        assert vtabs.tabIndexAt(300, 10) == -1 : "vertical x out of sidebar -> -1";

        // 方向键 clamp（不回绕）
        vtabs.setSelectedIndex(0);
        vtabs.moveActive(1); assert vtabs.getActiveIndex() == 1 : "move down -> 1, got " + vtabs.getActiveIndex();
        vtabs.moveActive(1); vtabs.moveActive(1); assert vtabs.getActiveIndex() == 2 : "clamp at last, got " + vtabs.getActiveIndex();
        vtabs.moveActive(1); assert vtabs.getActiveIndex() == 2 : "no wrap past last, got " + vtabs.getActiveIndex();
        vtabs.setSelectedIndex(2); vtabs.moveActive(-1); assert vtabs.getActiveIndex() == 1 : "move up -> 1, got " + vtabs.getActiveIndex();
        vtabs.moveActive(-1); vtabs.moveActive(-1); assert vtabs.getActiveIndex() == 0 : "clamp at 0, got " + vtabs.getActiveIndex();

        // 键盘可达性：组件可聚焦（AstTabs 非切换型，无 Space/Enter 绑定，故只验证可聚焦 + 方向键逻辑）
        assert vtabs.isFocusable() : "AstTabs must be focusable for keyboard nav";

        // 离屏绘制竖向不抛异常
        final Throwable[] verr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstTabs t = new AstTabs(new String[]{"A", "B", "C"}, 0);
            t.setMode(AstTabs.MODE_VERTICAL);
            t.setBounds(0, 0, 480, 200);
            t.setSelectedIndex(1);
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(480, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = img.createGraphics();
            gg.setColor(Color.WHITE); gg.fillRect(0, 0, 480, 200);
            try { t.paint(gg); } finally { gg.dispose(); }
        }}); } catch (Throwable t) { verr[0] = t; }
        if (verr[0] != null) throw new RuntimeException(verr[0]);

        // 非法参数
        boolean threw = false;
        try { vtabs.setMode(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setMode(9) must throw";
        threw = false;
        try { vtabs.setSidebarWidth(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSidebarWidth(0) must throw";

        // --- B1 可关闭 Tabs：setTabClosable/removeTab/关闭监听（多监听器）+ × 自绘命中 ---
        AstTabs ct = new AstTabs(new String[]{"A", "B", "C"}, 0);
        assert !ct.isTabClosable(0) : "默认不可关闭, got " + ct.isTabClosable(0);
        ct.setTabClosable(0, true);
        ct.setTabClosable(2, true);
        assert ct.isTabClosable(0) && !ct.isTabClosable(1) && ct.isTabClosable(2) : "closable 标志";
        // 命中区宽度进 tabWidth（× 自绘命中区 = 标题尾部 ~16px）
        FontMetrics cfm = ct.getFontMetrics(theme().getFontSmall());
        assert ct.tabWidth(0, cfm) == 2 * TAB_PAD_X + cfm.stringWidth("A") + CLOSE_HIT_W
                : "closable tab 宽应含 × 命中区, got " + ct.tabWidth(0, cfm);
        assert ct.tabWidth(1, cfm) == 2 * TAB_PAD_X + cfm.stringWidth("B")
                : "非 closable tab 宽不含 × 命中区, got " + ct.tabWidth(1, cfm);
        int[] cxs = ct.tabPositions();
        // × 命中：tab0 尾部 16px 内 → 0；标题区 → 非 × 命中
        assert ct.closeHitAt(cxs[0] + ct.tabWidth(0, cfm) - 8, 10) == 0 : "× 命中区应命中 tab0";
        assert ct.closeHitAt(cxs[0] + 5, 10) == -1 : "标题区不应命中 ×";
        assert ct.closeHitAt(cxs[2] + ct.tabWidth(2, cfm) - 1, 10) == 2 : "tab2 × 命中";
        // IAE 附值
        boolean cthrew = false;
        try { ct.setTabClosable(-1, true); } catch (IllegalArgumentException e) {
            cthrew = String.valueOf(e.getMessage()).contains("-1");
        }
        assert cthrew : "setTabClosable(-1) 应 IAE 附值";
        cthrew = false;
        try { ct.setTabClosable(3, true); } catch (IllegalArgumentException e) {
            cthrew = String.valueOf(e.getMessage()).contains("3");
        }
        assert cthrew : "setTabClosable(3) 应 IAE 附值";
        cthrew = false;
        try { ct.removeTab(99); } catch (IllegalArgumentException e) {
            cthrew = String.valueOf(e.getMessage()).contains("99");
        }
        assert cthrew : "removeTab(99) 应 IAE 附值";
        // 多监听器：两个监听器都收被关闭的原索引
        final java.util.List<Integer> got1 = new ArrayList<Integer>();
        final java.util.List<Integer> got2 = new ArrayList<Integer>();
        java.util.function.Consumer<Integer> l1 = new java.util.function.Consumer<Integer>() {
            /**
             * 自检探针：关闭监听器 1 记录被关闭标签的原索引。
             *
             * @param i 被关闭标签的原索引
             */
            public void accept(Integer i) { got1.add(i); }
        };
        java.util.function.Consumer<Integer> l2 = new java.util.function.Consumer<Integer>() {
            /**
             * 自检探针：关闭监听器 2 记录被关闭标签的原索引（多监听器并存断言）。
             *
             * @param i 被关闭标签的原索引
             */
            public void accept(Integer i) { got2.add(i); }
        };
        ct.addTabCloseListener(l1);
        ct.addTabCloseListener(l2);
        // 真实点击路径：对 tab1（B，非选中）× 区合成 mousePressed → 关闭且不改选中
        ct.setTabClosable(1, true);
        int[] cx2 = ct.tabPositions();
        ct.dispatchEvent(new java.awt.event.MouseEvent(ct, java.awt.event.MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, cx2[1] + ct.tabWidth(1, cfm) - 8, 10, 1, false));
        assert got1.size() == 1 && got1.get(0) == 1 : "× 点击应触发监听器收原索引 1, got " + got1;
        assert got2.size() == 1 && got2.get(0) == 1 : "多监听器都应触发, got " + got2;
        assert ct.titles.size() == 2 : "removeTab 后剩 2 个标签, got " + ct.titles.size();
        assert "A".equals(ct.getSelectedTitle()) : "点击非选中 tab 的 × 不得改变选中, got " + ct.getSelectedTitle();
        // 关闭选中 tab → 焦点移相邻（优先后继，末位取前驱），并触发 ChangeListener
        final int[] selAfter = {-2};
        ct.addChangeListener(new ChangeListener() {
            /**
             * 自检探针：记录关闭选中标签后焦点迁移到的新索引。
             *
             * @param e 变化事件（未使用）
             */
            public void stateChanged(javax.swing.event.ChangeEvent e) { selAfter[0] = ct.getSelectedIndex(); }
        });
        ct.setSelectedIndex(1); // C
        assert selAfter[0] == 1 : "ChangeListener 应触发";
        ct.removeTab(1);        // 关闭选中 tab C → 邻居 A
        assert got1.size() == 2 && got1.get(1) == 1 : "关闭选中 tab 也应触发关闭监听, got " + got1;
        assert ct.getSelectedIndex() == 0 : "关闭选中 tab 应移到相邻 tab, got " + ct.getSelectedIndex();
        assert selAfter[0] == 0 : "选中移动应触发 ChangeListener";
        assert ct.titles.size() == 1 : "剩 A, got " + ct.titles;
        // 关最后一个 → 空表；再 addTab 恢复
        ct.removeTab(0);
        assert ct.titles.isEmpty() : "全部关闭后应空";
        assert ct.getSelectedTitle() == null : "空表无选中标题";
        assert ct.tabIndexAt(10, 10) == -1 : "空表命中 -1";
        ct.addTab("D", new JPanel());
        assert "D".equals(ct.getSelectedTitle()) : "空表后 addTab 应选中 0, got " + ct.getSelectedTitle();
        // 移除监听器
        ct.removeTabCloseListener(l2);
        ct.removeTab(0);
        assert got1.size() == 4 && got2.size() == 3 : "removeTabCloseListener 后 l2 不再触发, got " + got1 + "/" + got2;
        // × 自绘：closable 标签 × 区域有墨迹，非 closable 标签同区域为背景
        final Throwable[] cerr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstTabs xt = new AstTabs(new String[]{"A", "B"}, 0);
            xt.setTabClosable(0, true);
            xt.setBounds(0, 0, 400, 240);
            java.awt.image.BufferedImage ximg = new java.awt.image.BufferedImage(
                    400, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D xg = ximg.createGraphics();
            try { xt.paint(xg); } finally { xg.dispose(); }
            FontMetrics xf = xt.getFontMetrics(theme().getFontSmall());
            Color fb2 = theme().getFillBlank();
            // tab0（closable）：× 图标 12px 居中于尾部 16px 命中区 → 中心 ±4 应有墨迹
            int cx0 = xt.tabPositions()[0] + xt.tabWidth(0, xf) - 8;
            int ink0 = 0;
            for (int y = HEADER_H / 2 - 4; y <= HEADER_H / 2 + 4; y++)
                for (int dx = -4; dx <= 4; dx++) {
                    int p = ximg.getRGB(cx0 + dx, y);
                    int dS = Math.abs(((p >> 16) & 0xFF) - fb2.getRed())
                            + Math.abs(((p >> 8) & 0xFF) - fb2.getGreen())
                            + Math.abs((p & 0xFF) - fb2.getBlue());
                    if (dS > 24) ink0++;
                }
            assert ink0 > 0 : "closable 标签 × 区域应绘制墨迹, ink0=" + ink0;
            // tab1（非 closable）：尾部命中区中心为纯背景（文字尾端距中心 ≥4px）
            int cx1 = xt.tabPositions()[1] + xt.tabWidth(1, xf) - 8;
            int ink1 = 0;
            for (int y = HEADER_H / 2 - 4; y <= HEADER_H / 2 + 4; y++)
                for (int dx = 0; dx <= 4; dx++) {
                    int p = ximg.getRGB(cx1 + dx, y);
                    int dS = Math.abs(((p >> 16) & 0xFF) - fb2.getRed())
                            + Math.abs(((p >> 8) & 0xFF) - fb2.getGreen())
                            + Math.abs((p & 0xFF) - fb2.getBlue());
                    if (dS > 24) ink1++;
                }
            assert ink1 == 0 : "非 closable 标签尾部不应有 × 墨迹, ink1=" + ink1;
        }}); } catch (Throwable t) { cerr[0] = t; }
        if (cerr[0] != null) throw new RuntimeException(cerr[0]);
        // × 墨色（非文本元素）双主题 ≥3:1
        String savedCloseTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(ct.closeInk(), theme().getFillBlank(), tn + " AstTabs × 墨 on fillBlank", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCloseTheme);
        }
        assert savedCloseTheme.equals(theme().getName()) : "AstTabs × 主题现场应恢复";

        // 评审批 D：hover 墨 = textPrimary→selectedInk 50%，对 fillBlank ≥4.5
        assertContrast(hoverInk(), theme().getFillBlank(), "AstTabs hover 文字墨 on fillBlank");
        assert hoverInk().equals(lerp(theme().getTextPrimary(), selectedInk(), 0.5f))
                : "hover 墨应为 50% 插值";
        // 指示条宽 = 文字宽 + 8（评审批 D）：首次初始化（paint 内 indicatorInit）落位后
        // indWTo 应等于文字宽+8 —— 须先离屏 paint 触发初始化（setSelectedIndex(0) 在
        // 初始已选 0 时是空操作，不会走 slideIndicator）。
        {
            AstTabs tw = new AstTabs();
            tw.addTab("标签一", new javax.swing.JPanel());
            tw.addTab("标签二", new javax.swing.JPanel());
            tw.setSelectedIndex(0);
            tw.setSize(300, 120);
            java.awt.image.BufferedImage twImg = new java.awt.image.BufferedImage(
                    300, 120, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D twg = twImg.createGraphics();
            try { tw.paint(twg); } finally { twg.dispose(); }
            FontMetrics tfm = tw.getFontMetrics(theme().getFontSmall());
            assert Math.abs(tw.indWTo - (tfm.stringWidth("标签一") + IND_EXTRA)) < 0.51f
                    : "指示条宽应为文字宽+IND_EXTRA, got " + tw.indWTo;
            // hover 跟踪
            tw.dispatchEvent(new java.awt.event.MouseEvent(tw, java.awt.event.MouseEvent.MOUSE_MOVED,
                    System.currentTimeMillis(), 0, 5, 10, 0, false));
            assert tw.hoverIndex == 0 : "hover 应落在标签 0, got " + tw.hoverIndex;
            tw.dispatchEvent(new java.awt.event.MouseEvent(tw, java.awt.event.MouseEvent.MOUSE_EXITED,
                    System.currentTimeMillis(), 0, -1, -1, 0, false));
            assert tw.hoverIndex == -1 : "退出 hover 应清空";
        }
        // --- M3#16 指示器脏区像素不变：两帧差分 confined to 脏区 + 双路 samePixels ---
        // 协议：选中态先落定（setSelectedIndex 的整绘覆盖文字变色），随后仅驱动 indX/indW
        // 通道进度——两帧间唯一视觉变化 = 指示条位移，必须完全落在供应商脏区（起点∪终点包络）内；
        // 再证明「frame1 + 脏区裁剪重绘 == frame2 整绘」逐位一致（裁剪重绘即 RepaintManager
        // 区域调度的离屏等价物）。驱动用 anim.get(ch).go(v,1f)：go 同步输出 from，帧值确定。
        {
            AstTabs dt = new AstTabs(new String[]{"A", "BBBB", "C"}, 0);
            dt.setBounds(0, 0, 400, 240);
            dt.setSelectedIndex(2);   // slideIndicator 落 From=tab0 → To=tab2（文字变色已由整绘覆盖）
            dt.anim.get("indX").stop();   // 冻结起点帧值（progress 保留），隔离真实时钟 tick
            dt.anim.get("indW").stop();
            Rectangle r1 = dt.indicatorDirtyBounds();
            java.awt.image.BufferedImage i1 = paintTabsFrame(dt, 400, 240);
            dt.anim.get("indX").go(0.5f, 1f);   // 半程帧
            dt.anim.get("indW").go(0.5f, 1f);
            dt.anim.get("indX").stop();   // 冻结半程帧值
            dt.anim.get("indW").stop();
            Rectangle r2 = dt.indicatorDirtyBounds();
            java.awt.image.BufferedImage i2 = paintTabsFrameOver(dt, i1);
            Rectangle dirty = r1.union(r2);
            assert diffConfined(i1, i2, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "指示器两帧差分应限于脏区 " + dirty;
            assert anyDiff(i1, i2, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "指示器位移应在脏区内产生实际差异（防空转）";
            java.awt.image.BufferedImage i3 = new java.awt.image.BufferedImage(
                    400, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g3 = i3.createGraphics();
            g3.drawImage(i1, 0, 0, null);
            g3.setClip(dirty);
            try { dt.paint(g3); } finally { g3.dispose(); }
            assert samePixels(i3, i2) : "脏区裁剪重绘应与整绘逐位一致（双路等价）";
        }
        // 竖向分支：同一协议覆盖 indY/indH 通道
        {
            AstTabs dt = new AstTabs(new String[]{"A", "B", "C"}, 0);
            dt.setMode(AstTabs.MODE_VERTICAL);
            dt.setBounds(0, 0, 480, 200);
            dt.setSelectedIndex(2);
            dt.anim.get("indY").stop();
            dt.anim.get("indH").stop();
            Rectangle r1 = dt.indicatorDirtyBounds();
            java.awt.image.BufferedImage i1 = paintTabsFrame(dt, 480, 200);
            dt.anim.get("indY").go(0.5f, 1f);
            dt.anim.get("indH").go(0.5f, 1f);
            dt.anim.get("indY").stop();
            dt.anim.get("indH").stop();
            Rectangle r2 = dt.indicatorDirtyBounds();
            java.awt.image.BufferedImage i2 = paintTabsFrame(dt, 480, 200);
            Rectangle dirty = r1.union(r2);
            assert diffConfined(i1, i2, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "竖向指示器两帧差分应限于脏区 " + dirty;
            assert anyDiff(i1, i2, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "竖向指示器位移应在脏区内产生实际差异";
        }
                // 批三：setTabEnabled——标志 + 恢复可选 + 越界 IAE
        {
            AstTabs te = new AstTabs();
            te.addTab("t0", new javax.swing.JPanel());
            te.addTab("t1", new javax.swing.JPanel());
            te.setTabEnabled(1, false);
            assert !te.isTabEnabled(1) && te.isTabEnabled(0) : "enabled 标志";
            te.setSelectedIndex(0);
            te.setTabEnabled(1, true);
            te.setSelectedIndex(1);
            assert te.getSelectedIndex() == 1 : "恢复后可选";
            boolean enT = false;
            try { te.setTabEnabled(9, true); } catch (IllegalArgumentException e) { enT = true; }
            assert enT : "越界 IAE";
        }

        // ---- W6 批次 B（T4）：① addChangeListener 接线核实钉——注册 → 程序化
        //      setSelectedIndex → 断言收到（核实结论：已接线，setSelectedIndex/removeTab
        //      均调 fireStateChanged，:482 遍历 listenerList 派发——缺陷修复口径不适用，
        //      本钉为防回归巩固）；同序再设不通知（setSelectedIndex 既有语义）。
        //      ② addTabClickListener Robot 钉：正钉（点表头 tab → 恰派发页序）；
        //      重复点当前页 → 仍派发；× 反钉（点可关闭标签 × 区 → 不派发页点击且
        //      removeTab 关闭语义照旧）；拖拽反钉（±40px release 不派发）。真窗 +
        //      Robot 原生点击（AstChart ⑬ 先例形态，经 AstHeatmap 矩阵件共用 helper）；
        //      命中点由 tabPositions/tabWidth 换算（不写死坐标）。headless / Robot
        //      不可用环境跳过（打印说明）。----
        {
            AstTabs cv = new AstTabs(new String[]{"甲", "乙", "丙"}, 0);
            final int[] cvHits = {0};
            cv.addChangeListener(new ChangeListener() {
                public void stateChanged(javax.swing.event.ChangeEvent e) { cvHits[0]++; }
            });
            cv.setSelectedIndex(2);
            assert cvHits[0] == 1 : "核实：程序化 setSelectedIndex 应通知 ChangeListener, got " + cvHits[0];
            cv.setSelectedIndex(2);
            assert cvHits[0] == 1 : "核实：同序再设不应重复通知, got " + cvHits[0];
            cv.setSelectedIndex(0);
            assert cvHits[0] == 2 : "核实：再次切换应通知, got " + cvHits[0];
        }
        if (!GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot8 = null;
            try {
                robot8 = new java.awt.Robot();
            } catch (java.awt.AWTException ex) {
                System.out.println("AstTabs click pin skipped: Robot unavailable (" + ex + ")");
            }
            if (robot8 != null) {
                boolean animPrev8 = org.swelement.core.Animator.isAnimationsEnabled();
                JFrame pinFrame8 = null;
                try {
                    org.swelement.core.Animator.setAnimationsEnabled(false); // 指示器直接落终值——几何确定
                    robot8.setAutoDelay(40);
                    final AstTabs pin = new AstTabs(new String[]{"Tab1", "Tab2", "Tab3"}, 0);
                    pinFrame8 = AstHeatmap.selfCheckMatrixHostFrame(pin);
                    for (int i = 0; i < 20 && !pin.isShowing(); i++) AstChart.pumpEdt();
                    assert pin.isShowing() : "宿主窗应完成显示";
                    robot8.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 首轮屏上 paint 沉降
                    final FontMetrics fm8 = pin.getFontMetrics(theme().getFontSmall());
                    final int[] xs8 = pin.tabPositions();
                    final int tab1Cx8 = xs8[1] + pin.tabWidth(1, fm8) / 2;
                    final int headerCy8 = HEADER_H / 2;
                    final java.util.List<Integer> hits8 = java.util.Collections.synchronizedList(
                            new ArrayList<Integer>());
                    final java.util.function.Consumer<Integer> held8 =
                            new java.util.function.Consumer<Integer>() {
                                public void accept(Integer tab) { hits8.add(tab); }
                            };
                    pin.addTabClickListener(held8);
                    // 正钉：点 tab 1 表头 → 恰派发一次、页序 1、选中切到 1
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin, tab1Cx8, headerCy8,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "正钉 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits8.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits8.size() == 1 && hits8.get(0).intValue() == 1
                            : "正钉：点表头应派发页序 1, got " + hits8;
                    assert pin.getSelectedIndex() == 1 : "正钉：选中应切到 1, got " + pin.getSelectedIndex();
                    // 重复点当前页：仍派发（@tab-click 口径——含重复点同页）
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin, tab1Cx8, headerCy8,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "重复点 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits8.size() < 2; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits8.size() == 2 && hits8.get(1).intValue() == 1
                            : "重复点当前页仍应派发页序 1, got " + hits8;
                    assert pin.getSelectedIndex() == 1 : "重复点当前页选中不变";
                    // × 反钉：tab 1 设可关闭 → 点其 × 区（标题尾部 CLOSE_HIT_W）→ 不派发页点击，
                    //     removeTab 关闭语义照旧（3→2 个标签）
                    pin.setTabClosable(1, true);
                    final int tab1CxRe = pin.tabPositions()[1] + pin.tabWidth(1, fm8) - CLOSE_HIT_W / 2;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin, tab1CxRe, headerCy8,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "× 反钉 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits8.size() == 2 : "× 反钉：× 区点击不应派发页点击, got " + hits8.size();
                    assert pin.titles.size() == 2 : "× 反钉：removeTab 关闭语义应照旧（剩 2）, got " + pin.titles.size();
                    // 拖拽反钉：tab 1（现 "Tab3"，重算几何）press 后拖出 40px release → 不派发
                    final int tab1Cx2 = pin.tabPositions()[1] + pin.tabWidth(1, fm8) / 2;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin, tab1Cx2, headerCy8,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 40, 0)
                            : "拖拽反钉 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits8.size() == 2 : "拖拽反钉：拖拽释放不应派发, got " + hits8.size();
                } finally {
                    if (pinFrame8 != null) {
                        AstChart.selfCheckParkCursor(robot8, pinFrame8); // 停泊纪律（AstChart ⑬）
                        pinFrame8.dispose();
                    }
                    org.swelement.core.Animator.setAnimationsEnabled(animPrev8);
                }
            }
        }

        // ===== W14-T4：setTabTitle（改题重排 indicator）+ setBeforeLeaveListener（三入口拦截、× 不拦）=====
        {
            // --- ① setTabTitle：标题改写 + 指示条/命中几何重排 + 越界 IAE ---
            final AstTabs tt = new AstTabs(new String[]{"甲", "乙", "丙"}, 0);
            tt.setBounds(0, 0, 400, 240);
            tt.setSelectedIndex(1);
            tt.anim.setProgress("indX", 1f); tt.anim.setProgress("indW", 1f);
            java.awt.image.BufferedImage ttImg = new java.awt.image.BufferedImage(400, 240,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D ttG = ttImg.createGraphics();
            try { tt.paint(ttG); } finally { ttG.dispose(); }   // 触发 indicatorInit 落定
            FontMetrics ttfm = tt.getFontMetrics(theme().getFontSmall());
            tt.setTabTitle(1, "乙乙乙乙乙");
            assert "乙乙乙乙乙".equals(tt.titles.get(1)) : "setTabTitle 标题应改写, got " + tt.titles.get(1);
            assert Math.abs(tt.indWTo - (ttfm.stringWidth("乙乙乙乙乙") + IND_EXTRA)) < 0.51f
                    : "改题后指示条宽应重排为 新文字宽+IND_EXTRA, got " + tt.indWTo;
            assert tt.tabWidth(1, ttfm) == 2 * TAB_PAD_X + ttfm.stringWidth("乙乙乙乙乙")
                    : "命中几何应随新标题, got " + tt.tabWidth(1, ttfm);
            // 非 selected 页改题：前驱变宽 → 指示条 x 按新几何重排（slideIndicator 单点重算）
            float indXBefore = tt.indXTo;
            tt.setTabTitle(0, "甲甲甲甲甲甲甲甲");
            int[] ttxs = tt.tabPositions();
            int ttContentW = ttfm.stringWidth("乙乙乙乙乙");
            float expectIndX = ttxs[1] + (tt.tabWidth(1, ttfm) - ttContentW - IND_EXTRA) / 2f;
            assert Math.abs(tt.indXTo - expectIndX) < 0.51f
                    : "前驱改题后指示条 x 应按新几何重排, expect " + expectIndX + " got " + tt.indXTo;
            assert tt.indXTo != indXBefore : "前驱变宽应使指示条 x 实际移动";
            boolean ttThrew = false;
            try { tt.setTabTitle(3, "x"); } catch (IllegalArgumentException e) { ttThrew = true; }
            assert ttThrew : "setTabTitle(3) 越界应 IAE";
            ttThrew = false;
            try { tt.setTabTitle(-1, "x"); } catch (IllegalArgumentException e) { ttThrew = true; }
            assert ttThrew : "setTabTitle(-1) 越界应 IAE";

            // --- ② setBeforeLeaveListener：三入口拦截（编程/键盘/点击）+ × 不拦 ---
            // 三入口各自独立实例（互不污染；拦截器恒 false）；断言经收集器汇总——
            // 变异（删 setSelectedIndex 单点拦截）时单次运行三入口一致钉红。
            final java.util.List<Integer> vetoProg = new ArrayList<Integer>();
            final java.util.List<Integer> vetoKey = new ArrayList<Integer>();
            final java.util.List<Integer> vetoClick = new ArrayList<Integer>();
            final AstTabs blProg = new AstTabs(new String[]{"T0", "T1", "T2"}, 0);
            final AstTabs blKey = new AstTabs(new String[]{"T0", "T1", "T2"}, 0);
            final AstTabs blClick = new AstTabs(new String[]{"T0", "T1", "T2"}, 0);
            final int[] chProg = {0}, chKey = {0}, chClick = {0};
            blProg.addChangeListener(new ChangeListener() {
                public void stateChanged(javax.swing.event.ChangeEvent e) { chProg[0]++; }
            });
            blKey.addChangeListener(new ChangeListener() {
                public void stateChanged(javax.swing.event.ChangeEvent e) { chKey[0]++; }
            });
            blClick.addChangeListener(new ChangeListener() {
                public void stateChanged(javax.swing.event.ChangeEvent e) { chClick[0]++; }
            });
            blProg.setBeforeLeaveListener(new java.util.function.Predicate<Integer>() {
                public boolean test(Integer target) { vetoProg.add(target); return false; }
            });
            blKey.setBeforeLeaveListener(new java.util.function.Predicate<Integer>() {
                public boolean test(Integer target) { vetoKey.add(target); return false; }
            });
            blClick.setBeforeLeaveListener(new java.util.function.Predicate<Integer>() {
                public boolean test(Integer target) { vetoClick.add(target); return false; }
            });
            final java.util.List<String> blFailures = new ArrayList<String>();
            // 入口 1：编程 setSelectedIndex
            try {
                blProg.setSelectedIndex(1);
                if (blProg.getSelectedIndex() != 0) throw new AssertionError(
                        "beforeLeave=false 应拦截编程 setSelectedIndex, got " + blProg.getSelectedIndex());
                if (chProg[0] != 0) throw new AssertionError(
                        "拦截时 ChangeListener 不得触发, got " + chProg[0]);
                if (vetoProg.size() != 1 || vetoProg.get(0).intValue() != 1) throw new AssertionError(
                        "拦截器应收目标页索引 1, got " + vetoProg);
            } catch (AssertionError ae) { blFailures.add("编程入口: " + ae.getMessage()); }
            // 入口 2：键盘（keyPressed :222 区 → moveActive → setSelectedIndex 单漏斗）
            try {
                blKey.moveActive(1);
                if (blKey.getSelectedIndex() != 0) throw new AssertionError(
                        "beforeLeave=false 应拦截键盘 moveActive 入口, got " + blKey.getSelectedIndex());
                if (chKey[0] != 0) throw new AssertionError(
                        "键盘入口拦截时 ChangeListener 不得触发, got " + chKey[0]);
                if (vetoKey.size() != 1) throw new AssertionError(
                        "键盘入口应征询拦截器, got " + vetoKey);
            } catch (AssertionError ae) { blFailures.add("键盘入口: " + ae.getMessage()); }
            // 入口 3：点击页签表头（mousePressed → setSelectedIndex）
            try {
                FontMetrics blfm = blClick.getFontMetrics(theme().getFontSmall());
                int[] blxs = blClick.tabPositions();
                blClick.dispatchEvent(new MouseEvent(blClick, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0,
                        blxs[1] + blClick.tabWidth(1, blfm) / 2, HEADER_H / 2, 1, false));
                if (blClick.getSelectedIndex() != 0) throw new AssertionError(
                        "beforeLeave=false 应拦截点击页签入口, got " + blClick.getSelectedIndex());
                if (chClick[0] != 0) throw new AssertionError(
                        "点击入口拦截时 ChangeListener 不得触发, got " + chClick[0]);
                if (vetoClick.size() != 1) throw new AssertionError(
                        "点击入口应征询拦截器, got " + vetoClick);
            } catch (AssertionError ae) { blFailures.add("点击入口: " + ae.getMessage()); }
            if (!blFailures.isEmpty()) {
                throw new AssertionError("beforeLeave 三入口拦截钉失败: " + blFailures);
            }
            // × 关闭不受拦：tab 2 可关闭，点击 × → 独立 removeTab 通路照常关闭（不征询拦截器）
            blClick.setTabClosable(2, true);
            FontMetrics blfm2 = blClick.getFontMetrics(theme().getFontSmall());
            int[] blxs2 = blClick.tabPositions();
            blClick.dispatchEvent(new MouseEvent(blClick, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0,
                    blxs2[2] + blClick.tabWidth(2, blfm2) - CLOSE_HIT_W / 2, HEADER_H / 2, 1, false));
            assert blClick.titles.size() == 2
                    : "× 关闭不受 beforeLeave 拦截（独立 removeTab 通路）, got " + blClick.titles.size();
            assert blClick.getSelectedIndex() == 0 : "关闭非选中页选中不变, got " + blClick.getSelectedIndex();
            assert vetoClick.size() == 1 : "× 关闭不得征询拦截器, got " + vetoClick;
            assert chClick[0] == 0 : "关闭非选中页不得触发 change, got " + chClick[0];
            // 放行 → 恢复切换并通知；清除 → 默认放行
            blProg.setBeforeLeaveListener(new java.util.function.Predicate<Integer>() {
                public boolean test(Integer target) { return true; }
            });
            blProg.setSelectedIndex(1);
            assert blProg.getSelectedIndex() == 1 : "beforeLeave=true 应放行编程入口, got " + blProg.getSelectedIndex();
            assert chProg[0] == 1 : "放行后 ChangeListener 应触发, got " + chProg[0];
            blProg.setBeforeLeaveListener(null);
            blProg.setSelectedIndex(2);
            assert blProg.getSelectedIndex() == 2 : "清除拦截器后默认放行, got " + blProg.getSelectedIndex();
        }

        System.out.println("AstTabs self-check OK");
    }

    /** 自检辅助：组件整绘到 ARGB 画布（M3#16 两帧差分用）。 */
    private static java.awt.image.BufferedImage paintTabsFrame(AstTabs t, int w, int h) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { t.paint(g); } finally { g.dispose(); }
        return img;
    }

    /** 自检辅助：在上一帧内容之上无裁剪整绘（真实 RepaintManager 语义——整绘同样画在
     *  旧帧上，非透明底组件的 AA 边缘在两路下同等累积，双路等价才与屏幕行为一致）。 */
    private static java.awt.image.BufferedImage paintTabsFrameOver(AstTabs t,
            java.awt.image.BufferedImage prev) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                prev.getWidth(), prev.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.drawImage(prev, 0, 0, null);
        try { t.paint(g); } finally { g.dispose(); }
        return img;
    }

    /**
     * 自检入口：执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstTabs().selfCheck();
    }
}
