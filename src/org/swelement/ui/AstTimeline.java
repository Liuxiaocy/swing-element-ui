package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Timeline 时间线 — 垂直展示带有时间戳的事件序列。
 *
 * 用法：
 * <pre>{@code
 *   List<AstTimeline.Item> items = new ArrayList<>();
 *   items.add(new AstTimeline.Item("2026-08-01", "项目启动", AstTimeline.Type.PRIMARY));
 *   items.add(new AstTimeline.Item("2026-08-10", "P1 完成", AstTimeline.Type.SUCCESS));
 *   items.add(new AstTimeline.Item("2026-08-21", "P2 进行中", AstTimeline.Type.WARNING));
 *   AstTimeline tl = new AstTimeline(items);
 *   frame.add(tl);
 *   tl.setItems(refreshed);                  // 批六 B3：整组替换（W15-T1 起空表容空=清空；null/含 null 元素 IAE）
 *   tl.setItem(1, new Item("2026-09-20", "单项换", Type.INFO));  // W15-T1：单项替换
 *   tl.clearItems();                         // W15-T1：清空（可再 setItems/addItem 重建）
 *   tl.addItem(new Item("2026-09-30", "验收", Type.DANGER));  // 尾部追加
 * }</pre>
 *
 * 设计：
 *  - 垂直布局，左侧 20px 处一条灰色竖线（BORDER_BASE，2px 宽）。
 *  - 每个 item：左侧时间戳节点（圆形，类型色填充），右侧内容（标题/描述/时间戳紧凑成组）。
 *  - 节点直径 12px，与标题行垂直对齐；带图标时节点放大到 20px（类型色填充 + 16px 白色图标）。
 *  - 类型色：PRIMARY/SUCCESS/WARNING/DANGER/INFO。
 *  - 缺陷5a 间距 token 体系（邻近法则：组内 ≤ 组间 50%，见 Theme 间距层注释）：
 *      组间（条目之间）= getSpaceLg()=24；组内：上下内边距 getSpaceSm()=8、
 *      标题→描述 getSpaceSm()=8、描述→时间戳（无描述时 标题→时间戳）getSpaceXs()=4。
 *      前后对照（前=硬编码）：条目间 16px；标题基线 top+22、时间戳沉底 top+ROW_H-12
 *      （ROW_H=72 固定）——无描述条目 标题↔时间戳 视觉间隔≈38px，反比条目间 16px 还大
 *      （组内 > 组间，邻近倒挂）；现按内容派生行高，条目内紧凑成组、条目间留白明显放大。
 *  - 缺陷5b 描述过长：按宽度（CJK 友好）折行最多 2 行，末行超宽以省略号（…）截断。
 *  - 缺陷5c 查看全部：被截断的条目 hover 300ms（同 {@link AstTooltip} 延迟）后，
 *      在该行下方弹出轻量气泡（共享 AnimatedPopup，展示完整描述）；短描述不触发。
 *  - 时间戳文字 TEXT_REGULAR 13px，标题 TEXT_MAIN 粗体，描述 TEXT_REGULAR 13px。
 *  - 卡片 hover 时背景过渡到 FILL_BASE（Animator 150ms easeInOut）。
 *  - 对比度：标题/描述/时间戳均白底，断言校验。
 */
public class AstTimeline extends AstDisplayComponent {

    /** BOLD 派生字缓存（批二十二性能清偿：原每处调用 new Font；主题切换经键失效）。 */
    private Font boldFontCache;
    private org.swelement.core.theme.Theme boldFontTheme;

    Font cachedBoldFont() {
        if (boldFontCache == null || boldFontTheme != theme()) {
            boldFontCache = theme().getFontBase().deriveFont(Font.BOLD);
            boldFontTheme = theme();
        }
        return boldFontCache;
    }

    /** 节点类型枚举，对应不同的主题色。 */
    public enum Type { PRIMARY, SUCCESS, WARNING, DANGER, INFO }

    /** 时间线事件项 */
    public static final class Item {
        /** 时间戳字符串 */
        public final String timestamp;
        /** 事件标题 */
        public final String title;
        /** 事件描述（可为 null） */
        public final String description;
        /** 事件类型 */
        public final Type type;
        /** 节点图标；{@code null} 表示不启用，画默认的 12px 类型色实心圆点。 */
        public final AstIcon.Type icon;
        /** 自定义内容组件（B3 反馈修复；可为 null）。设置后该项在时间戳下方渲染该组件（如卡片/标签/按钮）。 */
        public final JComponent content;

        /**
         * 构造简略项（无描述、无图标）。
         *
         * @param timestamp 时间戳
         * @param title     标题
         * @param type      类型
         */
        public Item(String timestamp, String title, Type type) { this(timestamp, title, null, type, null, null); }
        /**
         * 构造完整项（含描述、无图标）。
         *
         * @param timestamp   时间戳
         * @param title       标题
         * @param description 描述
         * @param type        类型
         */
        public Item(String timestamp, String title, String description, Type type) {
            this(timestamp, title, description, type, null, null);
        }
        /**
         * 构造带图标项（无描述）。
         *
         * @param timestamp 时间戳
         * @param title     标题
         * @param type      类型
         * @param icon      图标类型
         */
        public Item(String timestamp, String title, Type type, AstIcon.Type icon) {
            this(timestamp, title, null, type, icon, null);
        }
        /**
         * 完整构造器（无自定义内容）。
         *
         * @param timestamp   时间戳
         * @param title       标题
         * @param description 描述（可为 null）
         * @param type        类型
         * @param icon        图标类型（可为 null）
         * @throws IllegalArgumentException 如果 timestamp、title 或 type 为 null
         */
        public Item(String timestamp, String title, String description, Type type, AstIcon.Type icon) {
            this(timestamp, title, description, type, icon, null);
        }
        /**
         * 完整构造器（含自定义内容，B3 反馈修复）：content 渲染在时间戳下方、项带底部，
         * 高度参与布局（preferred 随之增长），宽度对齐文字区。
         *
         * @param timestamp   时间戳
         * @param title       标题
         * @param description 描述（可为 null）
         * @param type        类型
         * @param icon        图标类型（可为 null）
         * @param content     自定义内容组件（可为 null）
         * @throws IllegalArgumentException 如果 timestamp、title 或 type 为 null
         */
        public Item(String timestamp, String title, String description, Type type, AstIcon.Type icon, JComponent content) {
            if (timestamp == null) throw new IllegalArgumentException("timestamp must not be null");
            if (title == null) throw new IllegalArgumentException("title must not be null");
            if (type == null) throw new IllegalArgumentException("type must not be null");
            this.timestamp = timestamp; this.title = title; this.description = description;
            this.type = type; this.icon = icon; this.content = content;
        }
        /**
         * 构造自定义内容项（无描述、无图标，B3 反馈修复）。
         *
         * @param timestamp 时间戳
         * @param title     标题
         * @param type      类型
         * @param content   自定义内容组件
         */
        public Item(String timestamp, String title, Type type, JComponent content) {
            this(timestamp, title, null, type, null, content);
        }

        /**
         * 获取节点图标类型。
         *
         * @return 节点图标类型
         */
        public AstIcon.Type getIcon() { return icon; }

        /**
         * 获取自定义内容组件（B3）。
         *
         * @return 自定义内容组件；未设置为 null
         */
        public JComponent getContent() { return content; }
    }

    /** 事件项列表（构造后可经 {@link #setItems}/{@link #addItem} 变更，变更走统一失效路径） */
    private List<Item> items;
    /** 节点 X 坐标（距左侧） */
    private static final int NODE_X = 20;
    /** 无图标节点的直径 */
    private static final int NODE_D = 12;
    /** 带图标节点的直径（20px） */
    private static final int ICON_NODE_D = 20;   // P3.4：带图标时节点放大
    /** 节点内图标尺寸 */
    private static final int ICON_SIZE = 16;     // 节点内图标尺寸
    /** 竖线 X 坐标（居中于节点） */
    private static final int LINE_X = NODE_X; // 竖线 x 居中于节点
    /** 竖线宽度 */
    private static final int LINE_W = 2;
    /** 卡片包裹开关（评审批 D：可选、默认关——EP 时间线为纯文字列，1px 边框卡片属过度装饰）。 */
    private boolean cardEnabled = false;
    /** 卡片起始 X 坐标（= Space.XXL=48：间距不随主题变化，常量直取并注释 token 出处；S2 引用化，值不变）。 */
    private static final int CARD_X = 48;
    /** 卡片内边距。间距 S2：12 系→16（= Space.MD；绘制/折行宽公式 2*CARD_PAD 常量跟随）。 */
    private static final int CARD_PAD = 16;

    // ===== 缺陷5a：留白 token（语义见类注释；邻近法则：组内 ≤ 组间的 50%） =====
    /** 条目内上下内边距（组内）。 */
    private int rowPadV() { return theme().getSpaceSm(); }
    /** 标题与描述之间距（组内）。 */
    private int gapTitleDesc() { return theme().getSpaceSm(); }
    /** 描述（或无描述时的标题）与时间戳之间距（组内）。 */
    private int gapToTimestamp() { return theme().getSpaceXs(); }
    /** 条目与条目之间距（组间）。 */
    private int gapItem() { return theme().getSpaceLg(); }

    // ===== 布局缓存（宽度/主题变化后重算） =====
    private String layoutKey;
    private int[] itemTop;
    private int[] itemH;
    /** 每项描述折行结果（≤2 行；无描述为 null）。 */
    private String[][] descLines;
    /** 每项描述是否被截断（触发「查看全部」气泡）。 */
    private boolean[] descClipped;
    private int totalHeight;

    /**
     * 构造时间线组件。
     *
     * @param items 事件项列表，不可为 null、空或包含 null 元素
     * @throws IllegalArgumentException 如果 items 或任一 item 为 null，或 items 为空
     */
    public AstTimeline(List<Item> items) {
        if (items == null) throw failConstruction("items must not be null");
        if (items.isEmpty()) throw failConstruction("items must not be empty");
        for (Item it : items) if (it == null) throw failConstruction("item must not be null");
        this.items = new ArrayList<Item>(items);
        setLayout(null);   // B3：content 子件由 doLayout 手工定位（无布局管理器参与）
        syncContentChildren();
        for (int i = 0; i < this.items.size(); i++) {
            final int fi = i;
            // M3#16：hover_i 通道 = 项卡行带脏区（卡片底淡染在项带内；hover 不改文字墨）
            anim.register("hover_" + i, theme().getAnimFast(), Easing::easeInOut,
                    () -> itemDirtyBounds(fi));
        }
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                int hovered = hitItem(e.getY());
                for (int i = 0; i < AstTimeline.this.items.size(); i++) {
                    float target = (i == hovered) ? 1f : 0f;
                    if (Math.abs(anim.getProgress("hover_" + i) - target) > 0.01f) {
                        anim.goTo("hover_" + i, target);
                    }
                }
                updateDescPopup(hovered);
            }
        });
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseExited(java.awt.event.MouseEvent e) {
                for (int i = 0; i < items.size(); i++) {
                    anim.goTo("hover_" + i, 0f);
                }
                cancelDescPopup();
            }
            // W6 批次 B（T3）：条目点击手势仲裁——hover 淡染/「查看全部」气泡是 hover 语义
            // 不动，点击独立走 press/release（AstHeatmap 统一口径：左键 + 无拖拽 <4px）
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                if (e.getButton() == java.awt.event.MouseEvent.BUTTON1) itemClickPress = e.getPoint();
            }
            @Override public void mouseReleased(java.awt.event.MouseEvent e) {
                boolean plainClick = e.getButton() == java.awt.event.MouseEvent.BUTTON1
                        && itemClickPress != null
                        && itemClickPress.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                itemClickPress = null;
                if (!plainClick) return;
                int hit = hitItem(e.getY());
                if (hit >= 0) fireItemClick(hit);
            }
        });
    }

    /**
     * 行命中反算（W6 批次 B 抽出，点击派发与 hover 同几何）：y 落入项带
     * {@code [itemTop[i], itemTop[i]+itemH[i])} → 条目序；行间空隙（gapItem 组间带）/带外
     * → -1。x 不参与（行带全宽，与 mouseMoved 同口径）。
     */
    private int hitItem(int y) {
        ensureLayout(Math.max(getWidth(), 1));
        if (itemTop == null) return -1;
        for (int i = 0; i < items.size(); i++) {
            if (y >= itemTop[i] && y < itemTop[i] + itemH[i]) return i;
        }
        return -1;
    }

    /** 点击起点（拖拽判据，W6 批次 B）：BUTTON1 按下点，release 距离 &lt; 4px 才算点击。 */
    private Point itemClickPress;

    // ==================== 条目点击回调（W6 批次 B，T3） ====================

    /**
     * 条目点击监听注册表（多播监听（强引用，开发规范 §8.1））。
     */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Integer>> itemClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Integer>>();

    /**
     * 注册条目点击监听（mouseReleased 左键、无拖拽（&lt;4px）且 hitItem 命中项带时回调
     * 条目序（items 列表下标，与 hover 行命中同几何）；行间空隙不派发。
     *
     * @param l 监听器（null 抛 IAE）
     * @throws IllegalArgumentException l 为 null
     */
    public void addItemClickListener(java.util.function.Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        itemClickListeners.add(l);
    }

    /** 注销条目点击监听（未注册时无操作）。 */
    public void removeItemClickListener(java.util.function.Consumer<Integer> l) {
        itemClickListeners.remove(l);
    }

    /** 条目点击派发（mouseReleased 左键无拖拽且 hitItem 命中时；内部）。 */
    private void fireItemClick(int index) {
        for (java.util.function.Consumer<Integer> l : itemClickListeners.snapshot()) {
            l.accept(Integer.valueOf(index));
        }
    }

    // ==================== 批六 B3：可变 items（setItems 整组替换 / addItem 尾部追加） ====================

    /**
     * 整组替换事件项（批六 B3，spec §批六追加·B3；W15-T1 陷阱⑥修正）。
     * 守卫口径：newItems 为 null 或包含 null 元素抛 {@link IllegalArgumentException}
     * （消息与构造器同串）；<b>空表容空</b>——setItems(空表) 不再抛，等效
     * {@link #clearItems()}（清空语义：项数 0、首选高 0，组件保持可重建），
     * 传入非空列表恢复原整组替换语义。<b>构造器守卫不变</b>（构造仍要求非空起步）。
     * 契约变化点（W15-T1）：原「空表 IAE」经此修正放开——行为变化随 T7 CHANGELOG。
     * 替换为入参的防御拷贝，此后布局缓存作废、首选尺寸按新列表动态重算
     * （{@link #getPreferredSize} 非构造期定格），hover 通道随新长度对齐并复位，
     * revalidate + repaint。悬停中的「查看全部」气泡（若在显示）随替换收起——
     * 旧行索引语义已失效。
     *
     * @param newItems 新事件项列表，不可为 null 或包含 null 元素（可为空）
     * @throws IllegalArgumentException 如果 newItems 或任一 item 为 null
     */
    public void setItems(List<Item> newItems) {
        if (newItems == null) throw new IllegalArgumentException("items must not be null");
        for (Item it : newItems) if (it == null) throw new IllegalArgumentException("item must not be null");
        this.items = new ArrayList<Item>(newItems);   // 整组替换内部列表引用（防御拷贝）
        syncContentChildren();
        itemsChanged();
    }

    /**
     * 单项替换事件项（W15-T1）：第 idx 项替换为 item，其余项不动（引用与行位保持）。
     * 与 {@link #setItems} 同失效路径——content 子件全量同步、布局缓存作废重算、
     * hover 进度复位、revalidate + repaint。程序性结构变更，不派发条目点击等事件
     * （与 AstCollapse.removeItem 不发 change 同口径）。
     *
     * @param idx  被替换项索引
     * @param item 新事件项，不可为 null
     * @throws IndexOutOfBoundsException 如果 idx 越界
     * @throws IllegalArgumentException  如果 item 为 null
     */
    public void setItem(int idx, Item item) {
        if (idx < 0 || idx >= items.size()) throw new IndexOutOfBoundsException("idx " + idx);
        if (item == null) throw new IllegalArgumentException("item must not be null");
        items.set(idx, item);
        syncContentChildren();
        itemsChanged();
    }

    /**
     * 清空全部事件项（W15-T1）：与 {@link #setItems}(空表) 等效——项数 0、
     * content 子件全量摘除、空表首选高 0（竖线不画、行命中恒 -1），组件保持可用、
     * 可经 {@link #setItems}/{@link #addItem} 重建。程序性结构变更，不派发条目
     * 点击等事件。
     */
    public void clearItems() {
        items.clear();
        syncContentChildren();
        itemsChanged();
    }

    /**
     * 当前事件项快照（W11 getters；装配序）。防御性副本——外部修改返回列表不影响内部装配。
     *
     * @return 项列表快照（非 null；构造非空起步，setItems 可传空表，此时返回空快照）
     */
    public List<Item> getItems() { return new ArrayList<Item>(items); }

    /**
     * 当前事件项数（W11 getters）。
     *
     * @return 项数
     */
    public int getItemCount() { return items.size(); }

    /**
     * 尾部追加一个事件项（批六 B3）：同 {@link #setItems} 的失效路径——布局缓存作废、
     * 首选尺寸重算、追加点 hover 通道注册、revalidate + repaint。既有行位置不动
     * （追加不改变前缀布局结果）。
     *
     * @param item 追加的事件项，不可为 null
     * @throws IllegalArgumentException 如果 item 为 null
     */
    public void addItem(Item item) {
        if (item == null) throw new IllegalArgumentException("item must not be null");
        items.add(item);
        if (item.content != null) add(item.content);
        itemsChanged();
    }

    /**
     * 同步自定义内容组件为容器子件（B3）：先清空再按当前 items 重建
     * （构造与 setItems 共用；addItem 走增量 add）。子件实际位置由 {@link #doLayout} 定位。
     */
    private void syncContentChildren() {
        removeAll();
        for (Item it : items) if (it.content != null) add(it.content);
    }

    /**
     * 项集合变更的公共失效路径（setItems/addItem 共用）：
     * 布局缓存作废（{@link #ensureLayout} 按当前 items 重算——首选尺寸随之动态变化）+
     * hover 通道对齐新长度（缺者按构造同式注册；全量进度复位 0——新列表行是别的条目，
     * 旧 hover 淡染不得移植）+ revalidate/repaint。
     */
    private void itemsChanged() {
        cancelDescPopup();   // 待触发/在显的「查看全部」气泡随内容变更收起（旧行索引语义已变）
        anim.stopAll();   // 停掉进行中的 hover 过渡（缩列表后的多余尾通道此后不再被读取）
        for (int i = 0; i < items.size(); i++) {
            final int fi = i;
            String ch = "hover_" + i;
            if (!anim.has(ch)) {
                anim.register(ch, theme().getAnimFast(), Easing::easeInOut,
                        () -> itemDirtyBounds(fi));
            }
            anim.setProgress(ch, 0f);
        }
        layoutKey = null;   // 宽度+主题键失效 → ensureLayout 重算 itemTop/itemH/desc*/totalHeight
        revalidate();
        repaint();
    }

    /**
     * 获取指定类型对应的主题色。
     *
     * @param t 类型枚举
     * @return 对应主题色
     */
    private Color typeColor(Type t) {
        switch (t) {
            case PRIMARY: return theme().getPrimary();
            case SUCCESS: return theme().getSuccess();
            case WARNING: return theme().getWarning();
            case DANGER: return theme().getDanger();
            case INFO: default: return theme().getInfo();
        }
    }

    // ==================== 缺陷5：布局（间距 token + 描述两行截断） ====================

    /**
     * 项卡行带脏区（M3#16，hover_i 通道）：hover 视觉效应 = 卡片底 fillBlank→fillBase
     * 淡染（cardEnabled 时）——完全落在项带 [itemTop, itemTop+itemH] 内；节点/文字/时间戳
     * 不随 hover 变。原地 alpha 类——单 bounds；项间 hover 迁移的旧项带由管理器并集记忆覆盖。
     *
     * @return 项带矩形（全组件宽）；未布局/索引无效返回 null（整绘兜底）
     */
    Rectangle itemDirtyBounds(int i) {
        if (getWidth() <= 0 || getHeight() <= 0) return null;
        ensureLayout(Math.max(getWidth(), 1));
        if (itemTop == null || i < 0 || i >= itemTop.length) return null;
        return new Rectangle(0, itemTop[i], getWidth(), itemH[i]);
    }

    /**
     * 计算布局（每项 top/height、描述折行与截断标记、总高）。
     * 以宽度 + 主题名为缓存键；描述行宽取决于组件宽度。
     *
     * @param w 参与计算的组件宽度（getPreferredSize 传首选宽 440）
     */
    private void ensureLayout(int w) {
        String key = w + "@" + theme().getName();
        if (layoutKey != null && layoutKey.equals(key)) return;
        int textW = Math.max(20, w - CARD_X - 4 - 2 * CARD_PAD);
        FontMetrics tfm = getFontMetrics(cachedBoldFont());
        FontMetrics sfm = getFontMetrics(theme().getFontSmall());
        int n = items.size();
        itemTop = new int[n]; itemH = new int[n];
        descLines = new String[n][]; descClipped = new boolean[n];
        int y = 0;
        for (int i = 0; i < n; i++) {
            Item it = items.get(i);
            int contentH = tfm.getHeight();
            if (it.description != null) {
                WrapResult wr = wrapDesc(sfm, it.description, textW, 2); // 缺陷5b：最多 2 行
                descLines[i] = wr.lines;
                descClipped[i] = wr.clipped;
                contentH += gapTitleDesc() + wr.lines.length * sfm.getHeight();
            }
            contentH += gapToTimestamp() + sfm.getHeight();
            if (it.content != null) {
                // B3：自定义内容占位——时间戳下方、项带底部，间距复用组内 token
                contentH += gapTitleDesc() + it.content.getPreferredSize().height;
            }
            itemH[i] = rowPadV() * 2 + contentH;
            itemTop[i] = y;
            y += itemH[i] + gapItem();
        }
        totalHeight = n == 0 ? 0 : y - gapItem();   // W15-T1 空表容空：空表总高 0（否则为 -gapItem）
        layoutKey = key;
    }

    /** 描述折行结果：行数组 + 是否发生省略号截断。 */
    private static final class WrapResult {
        final String[] lines;
        final boolean clipped;
        WrapResult(String[] lines, boolean clipped) { this.lines = lines; this.clipped = clipped; }
    }

    /**
     * 缺陷5b：按宽度折行（CJK 友好逐字折行，支持 \n 强制分行），最多 maxLines 行；
     * 超出行数或末行超宽时以省略号（…）截断。
     */
    private static WrapResult wrapDesc(FontMetrics fm, String text, int maxW, int maxLines) {
        java.util.List<String> raw = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\n') { raw.add(cur.toString()); cur.setLength(0); continue; }
            String t = cur.toString() + ch;
            if (fm.stringWidth(t) > maxW && cur.length() > 0) {
                raw.add(cur.toString());
                cur = new StringBuilder(String.valueOf(ch));
            } else {
                cur.append(ch);
            }
        }
        if (cur.length() > 0) raw.add(cur.toString());
        String[] out;
        boolean clipped;
        if (raw.size() <= maxLines) {
            out = raw.toArray(new String[0]);
            clipped = false;
            if (out.length > 0) {
                String last = out[out.length - 1];
                if (fm.stringWidth(last) > maxW) {
                    out[out.length - 1] = ellipsize(fm, last, maxW);
                    clipped = true;
                }
            }
        } else {
            out = new String[maxLines];
            for (int i = 0; i < maxLines - 1; i++) out[i] = raw.get(i);
            StringBuilder sb = new StringBuilder(raw.get(maxLines - 1));
            for (int i = maxLines; i < raw.size(); i++) sb.append(raw.get(i));
            out[maxLines - 1] = ellipsize(fm, sb.toString(), maxW);
            clipped = true;
        }
        return new WrapResult(out, clipped);
    }

    /** 获取首选尺寸：宽度 440px，高度按条目内容与间距 token 派生。 */
    @Override public Dimension getPreferredSize() {
        ensureLayout(440);
        return new Dimension(440, totalHeight);
    }
    /** 获取最小尺寸：宽度 320px，高度至少一条目（空表为 0——W15-T1 空表容空）。 */
    @Override public Dimension getMinimumSize() {
        ensureLayout(440);
        return new Dimension(320, itemH.length == 0 ? 0 : itemH[0]);
    }
    /** 禁用优化绘制以确保动画过渡正确。 */
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 定位自定义内容子件（B3）：每项 content 占项带底部槽位——
     * x 对齐文字区（CARD_X+CARD_PAD 起），y 贴项带底内边距上沿，宽=textW、高=content 首选高。
     * （ensureLayout 已为其预留高度，见 contentH 累加处。）
     */
    @Override public void doLayout() {
        super.doLayout();
        ensureLayout(Math.max(getWidth(), 1));
        if (itemTop == null) return;
        int textW = Math.max(20, getWidth() - CARD_X - 4 - 2 * CARD_PAD);
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            if (it.content == null) continue;
            int ch = it.content.getPreferredSize().height;
            int cy = itemTop[i] + itemH[i] - rowPadV() - ch;
            it.content.setBounds(CARD_X + CARD_PAD, cy, textW, ch);
        }
    }

    /**
     * 设置内容卡片包裹开关（评审批 D）。默认关闭（纯文字列）；
     * 开启后每项内容渲染 1px 边框圆角卡片（含 hover 底过渡）。
     *
     * @param b true 显示卡片包裹
     */
    public void setCardEnabled(boolean b) { this.cardEnabled = b; repaint(); }

    /**
     * 查询内容卡片包裹开关。
     *
     * @return true 显示卡片
     */
    public boolean isCardEnabled() { return cardEnabled; }

    /** 自绘时间线：竖线 + 类型色节点 + 内容卡片 + 标题/描述/时间戳文字。 */
    @Override protected void paintComponent(Graphics g) {
        ensureLayout(Math.max(getWidth(), 1));
        Graphics2D g2 = createGraphics(g);
        int n = items.size();
        int totalH = totalHeight;
        // 竖线
        g2.setColor(theme().getBorderBase());
        g2.setStroke(new BasicStroke(LINE_W));
        g2.drawLine(LINE_X, 0, LINE_X, totalH);
        FontMetrics tfm = g2.getFontMetrics(cachedBoldFont());
        FontMetrics sfm = g2.getFontMetrics(theme().getFontSmall());
        int textW = Math.max(20, getWidth() - CARD_X - 4 - 2 * CARD_PAD);
        // 每项
        for (int i = 0; i < n; i++) {
            Item it = items.get(i);
            int top = itemTop[i];
            int h = itemH[i];
            float hover = anim.getProgress("hover_" + i);
            int titleH = tfm.getHeight();
            int descLineCount = descLines[i] == null ? 0 : descLines[i].length;
            // 节点：与标题行垂直对齐（top + rowPadV + titleH/2）
            int nodeCY = top + rowPadV() + titleH / 2;
            Color tc = typeColor(it.type);
            if (it.icon != null) {
                // 带图标：节点放大到 20px，类型色填充 + 内部 16px 白色图标。
                // 白色图标属「白字彩底实心态」，沿用官方配色，不做 AA 断言。
                float ir = ICON_NODE_D / 2f;
                Ellipse2D inode = new Ellipse2D.Float(NODE_X - ir, nodeCY - ir, ICON_NODE_D, ICON_NODE_D);
                g2.setColor(tc);
                g2.fill(inode);
                Graphics2D ig = (Graphics2D) g2.create();
                ig.translate(Math.round(NODE_X - ICON_SIZE/2f), Math.round(nodeCY - ICON_SIZE/2f));
                AstIcon.paintIcon(ig, it.icon, Color.WHITE, ICON_SIZE, 0f);
                ig.dispose();
            } else {
                // 素节点：类型色小圆点（实心语义色小点家族，同 AstBadge/AstTag 例外口径）。
                // WCAG 1.4.11 豁免：节点为竖线上的位置标记，条目信息由相邻文字
                // （标题/时间戳/描述）承载；类型色为补充强调，非理解内容的必需图形。
                Ellipse2D node = new Ellipse2D.Float(NODE_X - NODE_D/2f, nodeCY - NODE_D/2f, NODE_D, NODE_D);
                g2.setColor(tc);
                g2.fill(node);
                // 评审批 D：节点白色 α220 2px 描边移除（fillBlank 底上属多余装饰）
            }
            // 卡片（评审批 D：卡片包裹可选、默认关——EP 时间线为纯文字列；
            // 开启时保留 fillBlank→fillBase 悬停渐变与 1px 边框）
            Color bg = theme().getFillBlank();
            int cardY = top;
            int cardW = getWidth() - CARD_X - 4;
            if (cardEnabled) {
                bg = lerp(theme().getFillBlank(), theme().getFillBase(), hover);
                g2.setColor(bg);
                g2.fillRoundRect(CARD_X, cardY, cardW, h, theme().getRadiusBase(), theme().getRadiusBase());
                g2.setColor(theme().getBorderBase());
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(CARD_X, cardY, cardW, h, theme().getRadiusBase(), theme().getRadiusBase());
            }
            // 文字基线（组内紧凑：标题 → 8 → 描述行×N → 4 → 时间戳）
            int titleBaseline = top + rowPadV() + tfm.getAscent();
            int tsBaseline = top + rowPadV() + titleH
                    + (descLineCount > 0 ? gapTitleDesc() + descLineCount * sfm.getHeight() : 0)
                    + gapToTimestamp() + sfm.getAscent();
            // 标题
            g2.setFont(cachedBoldFont());
            g2.setColor(theme().getTextPrimary());
            assertContrast(theme().getTextPrimary(), bg, "AstTimeline title");
            g2.drawString(ellipsize(g2, tfm, it.title, textW), CARD_X + CARD_PAD, titleBaseline);
            // 描述（如有，最多 2 行，末行省略号截断）
            if (descLines[i] != null) {
                g2.setFont(theme().getFontSmall());
                g2.setColor(theme().getTextRegular());
                int dy = top + rowPadV() + titleH + gapTitleDesc() + sfm.getAscent();
                for (String ln : descLines[i]) {
                    g2.drawString(ln, CARD_X + CARD_PAD, dy);
                    dy += sfm.getHeight();
                }
            }
            // 时间戳
            g2.setFont(theme().getFontSmall());
            g2.setColor(theme().getTextRegular());
            assertContrast(theme().getTextRegular(), bg, "AstTimeline timestamp");
            g2.drawString(ellipsize(g2, sfm, it.timestamp, textW), CARD_X + CARD_PAD, tsBaseline);
        }
        g2.dispose();
    }

    /** 字符串超长时截断并省略号（...）替换。 */
    private static String ellipsize(FontMetrics fm, String s, int maxW) {
        if (fm.stringWidth(s) <= maxW) return s;
        String ell = "\u2026";
        while (s.length() > 0 && fm.stringWidth(s) + fm.stringWidth(ell) > maxW) s = s.substring(0, s.length()-1);
        return s + ell;
    }
    /** paint 内便捷重载。 */
    private static String ellipsize(Graphics2D g2, FontMetrics fm, String s, int maxW) { return ellipsize(fm, s, maxW); }

    // ==================== 缺陷5c：查看全部气泡（长描述 hover） ====================

    /** 气泡最大宽度（px）。 */
    private static final int BUBBLE_MAX_W = 320;
    /** 气泡内边距：左右 12px / 上下 8px。 */
    private static final int BUBBLE_PAD_X = 12, BUBBLE_PAD_Y = 8;
    /** 共享弹层（与 AstTooltip 同模式：全局单例，避免每次 hover 创建 HeavyWeight Window）。 */
    private static final AnimatedPopup descPopup = new AnimatedPopup();
    /** 气泡自绘面板：fillBlank 底 + borderBase 圆角边框 + fontSmall 全文。 */
    private static final AstAbstractComponent descBalloon = new AstAbstractComponent() {
        @Override protected void selfCheck() { }
        @Override public boolean isOptimizedDrawingEnabled() { return false; }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            int w = getWidth(), h = getHeight();
            Color bg = theme().getFillBlank();
            Color fg = theme().getTextPrimary();
            assertContrast(fg, bg, "AstTimeline desc bubble text");
            int r = theme().getRadiusBase() * 2; // S-6：浮层档 arc=直径语义
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, w, h, r, r);
            g2.setColor(theme().getBorderBase());
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(0, 0, w - 1, h - 1, r, r);
            g2.setColor(fg);
            g2.setFont(theme().getFontSmall());
            FontMetrics fm = g2.getFontMetrics();
            int y = BUBBLE_PAD_Y + fm.getAscent();
            for (String ln : bubbleLines()) {
                g2.drawString(ln, BUBBLE_PAD_X, y);
                y += fm.getHeight();
            }
            g2.dispose();
        }
        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(theme().getFontSmall());
            java.util.List<String> lines = wrapBubble(fm, descBubbleText, BUBBLE_MAX_W - 2 * BUBBLE_PAD_X);
            int w = 2 * BUBBLE_PAD_X;
            for (String ln : lines) w = Math.max(w, 2 * BUBBLE_PAD_X + fm.stringWidth(ln));
            int h = 2 * BUBBLE_PAD_Y + lines.size() * fm.getHeight();
            return new Dimension(Math.min(BUBBLE_MAX_W, w), h);
        }
        @Override public Dimension getMinimumSize() { return getPreferredSize(); }
    };
    /** 当前气泡文本（完整描述）。 */
    private static String descBubbleText = "";

    static {
        descPopup.getContent().setLayout(new BorderLayout());
        descPopup.getContent().add(descBalloon, BorderLayout.CENTER);
        AnimatedPopup.registerGlobal(descPopup, AnimatedPopup.PopupLayer.TOOL);
    }

    /** 气泡文本按宽折行（无行数上限——「查看全部」展示完整文案）。 */
    private static java.util.List<String> wrapBubble(FontMetrics fm, String text, int maxW) {
        WrapResult wr = wrapDesc(fm, text, maxW, Integer.MAX_VALUE);
        java.util.List<String> out = new ArrayList<String>();
        for (String s : wr.lines) out.add(s);
        return out;
    }
    /** paint/getPreferredSize 共用的折行结果。 */
    private static java.util.List<String> bubbleLines() {
        // 终审 B1 修复：theme() 是 AstAbstractComponent 的 protected 方法，
        // 从静态上下文以超类类型限定访问（descBalloon.theme()）违反 JLS 6.6.2，编译失败；
        // 改取 ThemeManager 当前主题（与原 Write 版一致的最小改动）。
        FontMetrics fm = descBalloon.getFontMetrics(
                org.swelement.core.theme.ThemeManager.getCurrent().getFontSmall());
        return wrapBubble(fm, descBubbleText, BUBBLE_MAX_W - 2 * BUBBLE_PAD_X);
    }

    /** 当前气泡正在展示的条目行（-1 = 无）。 */
    private int shownRow = -1;

    /**
     * 悬浮行变化：被截断条目 → 300ms（同 AstTooltip 延迟）后弹出「查看全部」气泡；
     * 其他行/移出 → 取消定时并收起气泡。同一行已显示时不重置定时（避免微小抖动反复闪烁）。
     */
    private void updateDescPopup(final int row) {
        if (row >= 0 && descClipped[row] && shownRow == row && descPopup.getParent() != null) return;
        cancelDescPopup();
        if (row < 0 || !descClipped[row]) return; // 短描述（未截断）不触发
        Timer tm = new Timer(AstTooltip.effectiveShowDelay(), null);   // I4：token 化延迟
        tm.setRepeats(false);
        tm.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) {
            showDescPopup(row);
        }});
        descTimer = tm;
        tm.start();
    }

    /** 待触发的气泡定时器（同一时刻至多一个）。 */
    private Timer descTimer;

    /** 取消待触发的气泡定时器并收起已显示的气泡。 */
    private void cancelDescPopup() {
        if (descTimer != null) { descTimer.stop(); descTimer = null; }
        if (descPopup.getParent() != null) descPopup.setVisible(false);
        shownRow = -1;
    }

    /**
     * 显示「查看全部」气泡：优先在该行下方 4px（getSpaceXs），纵向放不下则放行顶上方。
     * 两种位置都不覆盖悬浮行本身——否则气泡会截走鼠标导致 hover 抖动循环。
     *
     * @param row 悬浮条目索引
     */
    private void showDescPopup(int row) {
        if (!isShowing()) return;
        Item it = items.get(row);
        descBubbleText = it.description;
        descBalloon.setSize(descBalloon.getPreferredSize());
        int bubbleTotal = descBalloon.getHeight() + 2 * AnimatedPopup.shadowPad();
        int bx = CARD_X;
        int by = itemTop[row] + itemH[row] + theme().getSpaceXs();
        if (by + bubbleTotal > getHeight()) {
            by = itemTop[row] - bubbleTotal - theme().getSpaceXs();
        }
        descPopup.show(this, bx, by);
        shownRow = row;
    }

    /** 自检：验证空值校验、preferredSize、离屏绘制、对比度断言、带图标节点、结构像素校验、
     *  间距 token 几何、长描述两行截断、查看全部气泡。 */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        try { new AstTimeline(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null items must throw"; threw = false;
        try { new AstTimeline(new ArrayList<Item>()); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "empty items must throw"; threw = false;
        List<Item> bad = new ArrayList<Item>(); bad.add(null);
        try { new AstTimeline(bad); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null item must throw"; threw = false;
        try { new Item(null, "x", Type.PRIMARY); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null timestamp must throw"; threw = false;
        try { new Item("t", null, Type.PRIMARY); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null title must throw"; threw = false;
        try { new Item("t", "x", null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null type must throw";

        List<Item> items = new ArrayList<Item>();
        items.add(new Item("2026-08-01", "项目启动", Type.PRIMARY));
        items.add(new Item("2026-08-10", "P1 完成", "全部组件完成并自检通过", Type.SUCCESS));
        items.add(new Item("2026-08-21", "P2 进行中", Type.WARNING));
        AstTimeline tl = new AstTimeline(items);
        assert tl.getPreferredSize().width == 440;

        // W11 getters 钉：写入→读回一致（防御性快照）
        List<Item> w11items = new ArrayList<Item>();
        w11items.add(new Item("2026-11-14 08:00", "W11-甲", Type.PRIMARY));
        w11items.add(new Item("2026-11-14 09:00", "W11-乙", Type.SUCCESS));
        AstTimeline w11tl = new AstTimeline(w11items);
        assert w11tl.getItemCount() == 2 : "getItemCount 读回, got " + w11tl.getItemCount();
        assert w11items.equals(w11tl.getItems()) : "getItems 读回等值";
        w11tl.getItems().clear();
        assert w11tl.getItemCount() == 2 : "getItems 防御性快照（清外部副本不伤内部）";

        // ===== 缺陷5a：间距 token 几何断言 =====
        // 组间：条目间 = getSpaceLg()；组内：上下内边距/标题→描述 = getSpaceSm()，
        // 描述（或无描述时标题）→时间戳 = getSpaceXs()；行高按内容派生。
        // 邻近法则：组内(4/8) ≤ 组间(24) 的 50%（12）。
        assert theme().getSpaceXs() <= theme().getSpaceLg() / 2 && theme().getSpaceSm() <= theme().getSpaceLg() / 2
                : "邻近法则：组内间距不得超过组间的 50%";
        FontMetrics tfm = tl.getFontMetrics(cachedBoldFont());
        FontMetrics sfm = tl.getFontMetrics(theme().getFontSmall());
        int rowNoDesc = theme().getSpaceSm() * 2 + tfm.getHeight()
                + theme().getSpaceXs() + sfm.getHeight();
        int rowDesc = theme().getSpaceSm() * 2 + tfm.getHeight() + theme().getSpaceSm()
                + sfm.getHeight() + theme().getSpaceXs() + sfm.getHeight(); // 描述 1 行
        int expectedH = 2 * rowNoDesc + rowDesc + 2 * theme().getSpaceLg();
        assert tl.getPreferredSize().height == expectedH
                : "高度应为 token 派生值, got " + tl.getPreferredSize().height + " expect " + expectedH;
        // 标题行与时间戳行的组内间距必须小于条目间距的一半（视觉成组）
        assert tl.gapToTimestamp() < tl.gapItem() / 2 && tl.gapTitleDesc() < tl.gapItem() / 2
                : "组内间距应 < 组间 50%";

        // 离屏绘制校验对比度断言
        tl.setSize(440, tl.getPreferredSize().height);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                440, tl.getPreferredSize().height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { tl.paint(gg); } finally { gg.dispose(); }
        // 节点区域像素应有颜色（PRIMARY 蓝色）：节点与标题行对齐
        int nodeCY0 = theme().getSpaceSm() + tfm.getHeight() / 2;
        int nodePx = img.getRGB(20, nodeCY0);
        int a = (nodePx >>> 24) & 0xFF;
        assert a > 120 : "节点绘制不透明 alpha=" + a;
        // 标题墨迹存在（替代旧单像素采样：区域级断言更稳且更强）
        int titleInk = 0;
        for (int x = 60; x < 110; x++)
            for (int y = Math.max(0, nodeCY0 - 10); y <= nodeCY0 + 10; y++) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 120) titleInk++;
            }
        assert titleInk > 20 : "标题墨迹应存在, titleInk=" + titleInk;

        // ===== P3.4：带图标 =====
        Item iconItem = new Item("2026-09-01", "里程碑", "带图标节点", Type.PRIMARY, AstIcon.Type.STAR);
        assert iconItem.icon == AstIcon.Type.STAR : "icon set";
        assert iconItem.getIcon() == AstIcon.Type.STAR : "getIcon";
        Item noIcon3 = new Item("2026-09-02", "普通", Type.INFO);
        assert noIcon3.icon == null : "3-arg default icon null";
        Item noIcon4 = new Item("2026-09-03", "普通", "描述", Type.SUCCESS);
        assert noIcon4.icon == null : "4-arg default icon null";
        Item iconShort = new Item("2026-09-04", "带图标", Type.WARNING, AstIcon.Type.CHECK);
        assert iconShort.icon == AstIcon.Type.CHECK : "4-arg with icon";

        // 混合列表：第 0 项带图标（节点放大到 20px），第 1 项不带（仍是 12px 圆点）
        List<Item> mixed = new ArrayList<Item>();
        mixed.add(new Item("2026-09-01", "带图标", Type.PRIMARY, AstIcon.Type.STAR));
        mixed.add(new Item("2026-09-02", "无图标", Type.INFO));
        AstTimeline mtl = new AstTimeline(mixed);
        int mh = mtl.getPreferredSize().height;
        mtl.setSize(440, mh);
        java.awt.image.BufferedImage mimg = new java.awt.image.BufferedImage(
                440, mh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D mgg = mimg.createGraphics();
        try { mtl.paint(mgg); } finally { mgg.dispose(); }

        // 绘制级断言：距节点中心水平 8px 处 —— 位于 12px 圆点之外、20px 图标圆之内。
        // 第 0 项（带图标）此处应被 PRIMARY 填充；第 1 项（无图标）此处不应被类型色填充。
        int primRgb = theme().getPrimary().getRGB() & 0xFFFFFF;
        int infoRgb = theme().getInfo().getRGB() & 0xFFFFFF;
        int px0 = mimg.getRGB(NODE_X + 8, nodeCY0);
        assert ((px0 >>> 24) & 0xFF) > 120 : "icon node opaque, alpha=" + ((px0 >>> 24) & 0xFF);
        assert (px0 & 0xFFFFFF) == primRgb
                : "icon node enlarged to 20px (PRIMARY painted at r=8), got " + Integer.toHexString(px0 & 0xFFFFFF);
        int top1 = mtl.itemH[0] + theme().getSpaceLg();
        int px1 = mimg.getRGB(NODE_X + 8, top1 + nodeCY0);
        boolean painted1 = ((px1 >>> 24) & 0xFF) > 120 && (px1 & 0xFFFFFF) == infoRgb;
        assert !painted1 : "plain node must stay 12px (nothing painted at r=8)";

        // ===== B3 反馈修复：自定义内容组件（Item content 槽位）=====
        JButton custom = new JButton("操作");
        Item withContent = new Item("2026-10-01", "带内容", Type.PRIMARY, custom);
        assert withContent.getContent() == custom : "content set";
        assert new Item("2026-10-01", "普通", Type.INFO).getContent() == null : "默认 content null";
        List<Item> cItems = new ArrayList<Item>();
        cItems.add(new Item("2026-10-01", "无内容", Type.INFO));
        cItems.add(withContent);
        AstTimeline ctl = new AstTimeline(cItems);
        assert ctl.isAncestorOf(custom) : "content 应挂为时间线子件";
        // 高度：带内容项比同构无内容项高出 gapTitleDesc + content 首选高
        List<Item> pItems = new ArrayList<Item>();
        pItems.add(new Item("2026-10-01", "无内容", Type.INFO));
        pItems.add(new Item("2026-10-01", "带内容", Type.PRIMARY));
        int pH = new AstTimeline(pItems).getPreferredSize().height;
        int cH = ctl.getPreferredSize().height;
        assert cH == pH + theme().getSpaceSm() + custom.getPreferredSize().height
                : "content 高度应计入 preferred, Δ=" + (cH - pH);
        // doLayout 定位：x 对齐文字区、宽=textW、底边贴项带底内边距、位于时间戳之下
        ctl.setSize(440, cH);
        ctl.doLayout();
        Rectangle cb = custom.getBounds();
        int top2 = ctl.itemTop[1], bandH = ctl.itemH[1];
        int textW2 = 440 - CARD_X - 4 - 2 * CARD_PAD;
        assert cb.x == CARD_X + CARD_PAD : "content x 应对齐文字区, got " + cb.x;
        assert cb.width == textW2 : "content 宽应=textW, got " + cb.width;
        assert cb.y + cb.height == top2 + bandH - theme().getSpaceSm()
                : "content 底边应贴项带底内边距, got " + (cb.y + cb.height)
                  + " expect " + (top2 + bandH - theme().getSpaceSm());
        int tsBottom2 = top2 + theme().getSpaceSm() + tfm.getHeight() + theme().getSpaceXs() + sfm.getHeight();
        assert cb.y >= tsBottom2 : "content 应位于时间戳下方, y=" + cb.y + " 时间戳底=" + tsBottom2;

        // ---- dark 白底回归：卡片底 token 化后，深色主题下卡片底像素应为 fillBlank ----
        // （卡片底曾硬编码 Color.WHITE，dark 下白底浅字；参照 AstTree 修复模式 → finally 恢复主题）
        String savedTlTheme = theme().getName();
        final Throwable[] tlDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    assertContrast(theme().getTextPrimary(), dfb, "AstTimeline title (" + dark + ")");
                    AstTimeline dtl = new AstTimeline(items);
                    dtl.setCardEnabled(true); // 评审批 D 后卡片默认关：本测试验证的是「卡片底 token 化」，须显式开启
                    dtl.setSize(440, dtl.getPreferredSize().height);
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            440, dtl.getPreferredSize().height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dtl.paint(dgg); } finally { dgg.dispose(); }
                    // 首行卡片内部右侧无文字区（标题/时间戳起于 x=60，右侧留白）
                    int dNodeCY = theme().getSpaceSm()
                            + dtl.getFontMetrics(cachedBoldFont()).getHeight() / 2;
                    int px = dimg.getRGB(400, dNodeCY);
                    int dSample = Math.abs(((px >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((px >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((px & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " 卡片底应为 fillBlank, px=" + px;
                }
            } catch (Throwable t) { tlDarkErr[0] = t; }
        }}); } catch (Throwable t) { tlDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedTlTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedTlTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (tlDarkErr[0] != null) throw new RuntimeException(tlDarkErr[0]);
        assert savedTlTheme.equals(theme().getName()) : "Timeline dark 分支后主题现场应恢复";

        // 评审批 D：卡片默认关、节点无白描边
        {
            java.util.List<Item> ttItems = new ArrayList<Item>();
            ttItems.add(new Item("2026-08-01", "项目启动", Type.PRIMARY));
            AstTimeline tt = new AstTimeline(ttItems);
            assert !tt.isCardEnabled() : "卡片包裹应默认关闭（评审批 D）";
            tt.setCardEnabled(true);
            assert tt.isCardEnabled() : "setCardEnabled(true) 应生效";
        }

        // ===== 缺陷5b：长描述 → 最多 2 行 + 末行省略号；短描述不截断 =====
        List<Item> longItems = new ArrayList<Item>();
        longItems.add(new Item("2026-09-01", "长描述事件",
                "这是一段非常长的事件描述文字，用于验证自动折行与省略号截断：内容应当被限制在最多两行以内，"
                        + "超出的部分以省略号结尾，并且悬浮该条目时会弹出查看全部的气泡卡片。",
                Type.WARNING));
        longItems.add(new Item("2026-09-02", "短描述事件", "短描述", Type.INFO));
        AstTimeline ltl = new AstTimeline(longItems);
        ltl.setSize(440, ltl.getPreferredSize().height);
        ltl.ensureLayout(440);
        assert ltl.descLines[0].length == 2
                : "长描述应折行为 2 行, got " + ltl.descLines[0].length;
        assert ltl.descLines[0][1].endsWith("\u2026") : "末行应以省略号结尾, got: " + ltl.descLines[0][1];
        assert ltl.descClipped[0] : "长描述应标记为已截断（触发查看全部）";
        assert !ltl.descClipped[1] && "短描述".equals(ltl.descLines[1][0])
                : "短描述不应截断";
        // 渲染级：两条描述行带均有文字墨迹
        java.awt.image.BufferedImage limg = new java.awt.image.BufferedImage(
                440, ltl.getPreferredSize().height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D lg = limg.createGraphics();
        try { ltl.paint(lg); } finally { lg.dispose(); }
        FontMetrics lsfm = ltl.getFontMetrics(theme().getFontSmall());
        int lTitleH = ltl.getFontMetrics(cachedBoldFont()).getHeight();
        for (int line = 0; line < 2; line++) {
            int bandY = theme().getSpaceSm() + lTitleH + theme().getSpaceSm()
                    + line * lsfm.getHeight() + lsfm.getAscent();
            int ink = 0;
            for (int x = 60; x < 200; x++)
                for (int y = bandY - lsfm.getAscent(); y <= bandY + lsfm.getDescent(); y++) {
                    if (((limg.getRGB(x, y) >>> 24) & 0xFF) > 120) ink++;
                }
            assert ink > 10 : "描述第 " + (line + 1) + " 行应有墨迹, ink=" + ink;
        }

        // ===== 缺陷5c：hover 截断条目 → 300ms 后气泡含完整描述；短描述不触发 =====
        final Throwable[] errPop = {null};
        final JFrame[] popFrame = {null};
        final AstTimeline[] btlRef = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    popFrame[0] = new JFrame("Timeline bubble SC");
                    popFrame[0].getContentPane().setLayout(null);
                    popFrame[0].setSize(560, 480);
                    btlRef[0] = new AstTimeline(longItems);
                    btlRef[0].setBounds(40, 40, 440, btlRef[0].getPreferredSize().height);
                    popFrame[0].getContentPane().add(btlRef[0]);
                    popFrame[0].setVisible(true);
                    // hover 第 0 行（长描述、已截断）：行内标题区
                    btlRef[0].dispatchEvent(new java.awt.event.MouseEvent(btlRef[0],
                            java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                            100, theme().getSpaceSm() + 6, 0, false));
                } catch (Throwable t) { errPop[0] = t; }
            }});
            // 覆盖 300ms 延迟 + 弹层开启：有界轮询挂载 + 周期重发 hover——
            // descPopup 为静态共享弹层，负载下首派发可能丢失/被重置（本会话五次闪断，
            // 长停滞形态 5s 轮询不覆盖）；每 ~800ms 重发同一 hover 事件重臂 descTimer，
            // 上限 15s（正常轮次首个 300ms 即挂载，轮询立即退出，与旧固定 sleep 等快）
            long mountDeadline = System.currentTimeMillis() + 15000;
            long lastDispatch = System.currentTimeMillis();
            boolean interrupted = false;
            while (descPopup.getParent() == null && System.currentTimeMillis() < mountDeadline) {
                try { Thread.sleep(25); } catch (InterruptedException e) { interrupted = true; break; }
                if (System.currentTimeMillis() - lastDispatch >= 800) {
                    lastDispatch = System.currentTimeMillis();
                    final AstTimeline src = btlRef[0];
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        src.dispatchEvent(new java.awt.event.MouseEvent(src,
                                java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                                100, theme().getSpaceSm() + 6, 0, false));
                    }});
                }
            }
            assert !interrupted : "mount poll interrupted";
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert descPopup.getParent() != null : "悬浮已截断条目后气泡应已挂载显示";
                    assert descBubbleText.contains("查看全部的气泡卡片")
                            : "气泡应承载完整描述全文（未被截断）";
                    // 气泡面板离屏渲染：全文墨迹存在
                    descBalloon.setSize(descBalloon.getPreferredSize());
                    java.awt.image.BufferedImage bimg = new java.awt.image.BufferedImage(
                            Math.max(1, descBalloon.getWidth()), Math.max(1, descBalloon.getHeight()),
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D bg2 = bimg.createGraphics();
                    try { descBalloon.paint(bg2); } finally { bg2.dispose(); }
                    int bubbleInk = 0;
                    for (int x = 0; x < bimg.getWidth(); x++)
                        for (int y = 0; y < bimg.getHeight(); y++) {
                            if (((bimg.getRGB(x, y) >>> 24) & 0xFF) > 120) bubbleInk++;
                        }
                    assert bubbleInk > 50 : "气泡面板应渲染全文墨迹, bubbleInk=" + bubbleInk;
                    // hover 短描述行（第 1 行）：不触发气泡，先前气泡应已收起
                    btlRef[0].dispatchEvent(new java.awt.event.MouseEvent(btlRef[0],
                            java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                            100, btlRef[0].itemH[0] + theme().getSpaceLg() + theme().getSpaceSm() + 4, 0, false));
                } catch (Throwable t) { errPop[0] = t; }
            }});
            Thread.sleep(600); // 延迟窗口 + 动画余量
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert descPopup.getParent() == null
                            : "悬浮短描述条目不应弹出气泡（且先前气泡应已收起）";
                    // 复位 hover 第 0 行验证收起路径（再进截断行 → 定时启动 → 延迟窗口内移出 → 不弹出）
                    btlRef[0].dispatchEvent(new java.awt.event.MouseEvent(btlRef[0],
                            java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                            100, theme().getSpaceSm() + 6, 0, false));
                    btlRef[0].dispatchEvent(new java.awt.event.MouseEvent(btlRef[0],
                            java.awt.event.MouseEvent.MOUSE_EXITED, System.currentTimeMillis() + 5, 0,
                            -1, -1, 0, false));
                } catch (Throwable t) { errPop[0] = t; }
            }});
            Thread.sleep(600);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert descPopup.getParent() == null : "延迟窗口内移出不得弹出气泡";
                } catch (Throwable t) { errPop[0] = t; } finally {
                    // 收尾：强制收起共享弹层（停掉动画 Timer），否则自检 JVM 无法退出（AstTooltip 同款教训）
                    descPopup.setVisible(false);
                    assert descPopup.getParent() == null : "共享气泡弹层自检后必须脱离层级";
                    if (popFrame[0] != null) popFrame[0].dispose();
                }
            }});
        } catch (Throwable t) { errPop[0] = t; }
        if (errPop[0] != null) throw new RuntimeException(errPop[0]);

        // ---- M3#16 hover_i 项带脏区像素不变：两帧差分 confined + 双路 samePixels ----
        // 注：hover 视觉效应只在 cardEnabled（卡片底淡染）时存在，测试须开启。
        {
            List<Item> hitems = new ArrayList<Item>();
            hitems.add(new Item("2026-08-01", "启动", Type.PRIMARY));
            hitems.add(new Item("2026-08-10", "里程碑", "描述文字", Type.SUCCESS));
            hitems.add(new Item("2026-08-21", "验收", Type.WARNING));
            AstTimeline ht = new AstTimeline(hitems);
            ht.setCardEnabled(true);
            int hw = 440, hh = Math.max(1, ht.getPreferredSize().height);
            ht.setSize(hw, hh);
            ht.anim.get("hover_1").go(0f, 1f);
            ht.anim.get("hover_1").stop();   // 冻结帧值（progress 保留），隔离真实时钟 tick
            Rectangle r1 = ht.itemDirtyBounds(1);
            java.awt.image.BufferedImage i1 = new java.awt.image.BufferedImage(
                    hw, hh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g1 = i1.createGraphics();
            try { ht.paint(g1); } finally { g1.dispose(); }
            ht.anim.get("hover_1").go(0.5f, 1f);
            ht.anim.get("hover_1").stop();   // 冻结半程帧值
            Rectangle r2 = ht.itemDirtyBounds(1);
            // ① 新鲜画布整绘帧 B：与帧 A 差分 = 纯通道视觉变化（不受旧帧 AA 累积干扰）
            java.awt.image.BufferedImage i2f = new java.awt.image.BufferedImage(
                    hw, hh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gf = i2f.createGraphics();
            try { ht.paint(gf); } finally { gf.dispose(); }
            Rectangle dirty = r1.union(r2);
            assert AstTabs.diffConfined(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "timeline hover 两帧差分应限于项带 " + dirty;
            assert AstTabs.anyDiff(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "timeline hover 应在项带内产生实际差异";
            // ② 双路等价（同前帧内容）：整绘路 = i1 之上无裁剪重绘；脏区路 = i1 之上裁剪重绘。
            //    AstTimeline 无背景填充，整绘路会顺带重画带外静态文字（LCD AA 在旧帧上多累积
            //    一步——真实全量重绘同样存在且收敛），故等价断言限定脏区内逐位一致。
            java.awt.image.BufferedImage i2 = new java.awt.image.BufferedImage(
                    hw, hh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = i2.createGraphics();
            g2.drawImage(i1, 0, 0, null);
            try { ht.paint(g2); } finally { g2.dispose(); }
            java.awt.image.BufferedImage i3 = new java.awt.image.BufferedImage(
                    hw, hh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g3 = i3.createGraphics();
            g3.drawImage(i1, 0, 0, null);
            g3.setClip(dirty);
            try { ht.paint(g3); } finally { g3.dispose(); }
            assert AstTabs.samePixelsInRect(i2, i3, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "timeline hover 项带裁剪重绘应与整绘（同前帧）逐位一致";
            ht.anim.stopAll();
        }

        // ===== 批六 B3：可变 items（setItems 整组替换 / addItem 尾部追加，spec §批六追加·B3） =====
        {
            // 守卫：与构造同口径（null / 空 / 含 null 元素），失败不得污染现场
            List<Item> b3Seed = new ArrayList<Item>();
            b3Seed.add(new Item("2026-10-01", "种子", Type.INFO));
            AstTimeline b3Mt = new AstTimeline(b3Seed);
            int b3SeedH = b3Mt.getPreferredSize().height;   // 构造期已缓存种子布局
            assert b3SeedH == rowNoDesc : "种子单条目高应为 token 行高, got " + b3SeedH;
            try { b3Mt.setItems(null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setItems(null) 应 IAE"; threw = false;
            // W15-T1 陷阱⑥修正：setItems(空表) 容空——原「空表应 IAE」断言随修正移除，
            // 空表容空钉移至下方 W15-T1 专块（避免污染本块「守卫失败不得污染现场」前提）
            List<Item> b3Bad = new ArrayList<Item>();
            b3Bad.add(new Item("t", "x", Type.INFO));
            b3Bad.add(null);
            try { b3Mt.setItems(b3Bad); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setItems(含 null 元素) 应 IAE"; threw = false;
            try { b3Mt.addItem(null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "addItem(null) 应 IAE"; threw = false;
            assert b3Mt.getPreferredSize().height == b3SeedH : "守卫失败不得污染现场（应仍为种子高度）";

            // 整组替换：首选尺寸/布局数组随新列表动态重算（非构造期定格——种子布局已被读定格在先）
            AstTimeline b3Direct = new AstTimeline(items);  // 与上文 tl 同源三条目（2 无描述 + 1 单行描述）
            b3Mt.setItems(items);
            assert b3Mt.getPreferredSize().height == expectedH
                    : "setItems 后首选高应按新三条目重算 " + expectedH
                      + ", got " + b3Mt.getPreferredSize().height;
            b3Mt.ensureLayout(440);
            assert b3Mt.itemTop.length == items.size() : "布局数组长度应随新列表";
            for (int i = 0; i < items.size(); i++) {
                assert b3Mt.anim.has("hover_" + i) : "hover 通道应随新列表长度对齐 i=" + i;
                assert b3Mt.anim.getProgress("hover_" + i) == 0f : "替换后 hover 进度应复位 i=" + i;
            }

            // 等价证明：构造 N 项 vs 种子构造 + setItems 同 N 项 —— 离屏渲染逐位一致
            b3Direct.setSize(440, b3Direct.getPreferredSize().height);
            java.awt.image.BufferedImage b3ImgDirect = new java.awt.image.BufferedImage(
                    440, expectedH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D b3Gd = b3ImgDirect.createGraphics();
            try { b3Direct.paint(b3Gd); } finally { b3Gd.dispose(); }
            b3Mt.setSize(440, b3Mt.getPreferredSize().height);
            java.awt.image.BufferedImage b3ImgMut = new java.awt.image.BufferedImage(
                    440, b3Mt.getPreferredSize().height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D b3Gm = b3ImgMut.createGraphics();
            try { b3Mt.paint(b3Gm); } finally { b3Gm.dispose(); }
            assert AstTabs.samePixels(b3ImgDirect, b3ImgMut)
                    : "构造 N 项 vs 种子构造+setItems(N) 默认渲染应逐位一致";

            // addItem 尾部追加：高度 +1 行 + 1 组间距；尾项 DANGER 节点像素存在；尾行 hover 通道就绪
            b3Mt.addItem(new Item("2026-10-12", "终检", Type.DANGER));
            int b3AfterAddH = expectedH + theme().getSpaceLg() + rowNoDesc;
            assert b3Mt.getPreferredSize().height == b3AfterAddH
                    : "addItem 后高应增一行+组间距 " + b3AfterAddH
                      + ", got " + b3Mt.getPreferredSize().height;
            assert b3Mt.anim.has("hover_" + items.size()) : "追加行 hover 通道应注册";
            b3Mt.setSize(440, b3Mt.getPreferredSize().height);
            java.awt.image.BufferedImage b3ImgAdd = new java.awt.image.BufferedImage(
                    440, b3AfterAddH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D b3Ga = b3ImgAdd.createGraphics();
            try { b3Mt.paint(b3Ga); } finally { b3Ga.dispose(); }
            int b3TailTop = b3Mt.itemTop[items.size()];
            int b3TailCY = b3TailTop + theme().getSpaceSm() + tfm.getHeight() / 2;
            int b3TailPx = b3ImgAdd.getRGB(NODE_X, b3TailCY);
            assert ((b3TailPx >>> 24) & 0xFF) > 120
                    : "addItem 尾项节点应绘制, alpha=" + ((b3TailPx >>> 24) & 0xFF);
            assert (b3TailPx & 0xFFFFFF) == (theme().getDanger().getRGB() & 0xFFFFFF)
                    : "尾项节点应为 DANGER 色, got " + Integer.toHexString(b3TailPx & 0xFFFFFF);

            // 往返幂等：再 setItems 回三条目 → 渲染仍与构造路径逐位一致
            b3Mt.setItems(items);
            assert b3Mt.getPreferredSize().height == expectedH : "往返替换后高应复原";
            b3Mt.setSize(440, expectedH);
            java.awt.image.BufferedImage b3ImgBack = new java.awt.image.BufferedImage(
                    440, expectedH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D b3Gb = b3ImgBack.createGraphics();
            try { b3Mt.paint(b3Gb); } finally { b3Gb.dispose(); }
            assert AstTabs.samePixels(b3ImgDirect, b3ImgBack) : "往返 setItems 渲染应与构造等价";
        }

        // ===== W15-T1：setItem 单项替换 / clearItems / setItems 空表容空（陷阱⑥修正） =====
        {
            // -- setItem 单项替换：读回更新 + 高度按新项 token 重算 + 邻项不动 --
            AstTimeline sitl = new AstTimeline(items);   // 与上文同源三条目（2 无描述 + 1 单行描述）
            int threeNoDescH = 3 * rowNoDesc + 2 * theme().getSpaceLg();   // 全无描述三条目高
            assert sitl.getPreferredSize().height == expectedH : "钉前提：种子为 2 无描述 + 1 描述";
            Item w15rep = new Item("2026-11-17", "单项替换", Type.DANGER);
            sitl.setItem(1, w15rep);
            assert sitl.getItemCount() == 3 : "setItem 不改项数, got " + sitl.getItemCount();
            assert sitl.getItems().get(1) == w15rep : "setItem(1) 后 getItems(1) 应更新";
            assert sitl.getItems().get(0) == items.get(0) && sitl.getItems().get(2) == items.get(2)
                    : "setItem 邻项不动";
            assert sitl.getPreferredSize().height == threeNoDescH
                    : "setItem 换入无描述项后高应按 token 重算, got " + sitl.getPreferredSize().height
                      + " expect " + threeNoDescH;
            // 守卫：越界 IOOBE / null IAE；失败不得污染现场
            try { sitl.setItem(3, w15rep); } catch (IndexOutOfBoundsException e) { threw = true; }
            assert threw : "setItem 越界应 IOOBE"; threw = false;
            try { sitl.setItem(-1, w15rep); } catch (IndexOutOfBoundsException e) { threw = true; }
            assert threw : "setItem 负索引应 IOOBE"; threw = false;
            try { sitl.setItem(0, null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setItem(null) 应 IAE"; threw = false;
            assert sitl.getPreferredSize().height == threeNoDescH : "setItem 守卫失败不得污染现场";
            // content 槽位：换入带 content 项 → 挂为子件；再换走 → 摘除
            JButton w15btn = new JButton("W15");
            Item w15withC = new Item("2026-11-17", "带内容", Type.INFO, w15btn);
            sitl.setItem(2, w15withC);
            assert sitl.isAncestorOf(w15btn) : "setItem 换入 content 应挂为子件";
            sitl.setItem(2, w15rep);
            assert !sitl.isAncestorOf(w15btn) : "setItem 换出旧 content 应摘除";
            assert sitl.getItems().get(2) == w15rep : "content 换出后读回应为新项";

            // -- 渲染等价：构造全无描述三条目 vs 种子构造 + setItem 替换 —— 逐位一致 --
            List<Item> w15nd = new ArrayList<Item>();
            w15nd.add(new Item("2026-08-01", "项目启动", Type.PRIMARY));
            w15nd.add(new Item("2026-08-10", "P1 完成", Type.SUCCESS));
            w15nd.add(new Item("2026-08-21", "P2 进行中", Type.WARNING));
            AstTimeline w15ndDirect = new AstTimeline(w15nd);
            w15ndDirect.setSize(440, threeNoDescH);
            java.awt.image.BufferedImage w15ImgDirect = new java.awt.image.BufferedImage(
                    440, threeNoDescH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D w15Gd = w15ImgDirect.createGraphics();
            try { w15ndDirect.paint(w15Gd); } finally { w15Gd.dispose(); }
            AstTimeline w15ndMut = new AstTimeline(items);
            w15ndMut.setItem(1, w15nd.get(1));
            assert w15ndMut.getPreferredSize().height == threeNoDescH : "setItem 路径高应与构造路径一致";
            w15ndMut.setSize(440, threeNoDescH);
            java.awt.image.BufferedImage w15ImgMut = new java.awt.image.BufferedImage(
                    440, threeNoDescH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D w15Gm = w15ImgMut.createGraphics();
            try { w15ndMut.paint(w15Gm); } finally { w15Gm.dispose(); }
            assert AstTabs.samePixels(w15ImgDirect, w15ImgMut)
                    : "构造 N 项 vs 种子构造+setItem(N) 渲染应逐位一致";

            // -- clearItems：清空 + 空表几何（首选高 0）+ 空表渲染不崩 + 重建 --
            AstTimeline citl = new AstTimeline(w15nd);
            citl.clearItems();
            assert citl.getItemCount() == 0 : "clearItems 后项数 0, got " + citl.getItemCount();
            assert citl.getItems().isEmpty() : "clearItems 后快照空";
            assert citl.getPreferredSize().height == 0
                    : "空表首选高应为 0, got " + citl.getPreferredSize().height;
            assert citl.getMinimumSize().height == 0
                    : "空表最小高应为 0, got " + citl.getMinimumSize().height;
            citl.setSize(440, 1);
            java.awt.image.BufferedImage cimg = new java.awt.image.BufferedImage(
                    440, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D cg = cimg.createGraphics();
            try { citl.paint(cg); } finally { cg.dispose(); }
            assert citl.hitItem(0) == -1 : "空表行命中应 -1";
            citl.addItem(new Item("2026-11-17", "重建", Type.INFO));
            assert citl.getItemCount() == 1 : "clearItems 后 addItem 可重建";
            assert citl.getPreferredSize().height == rowNoDesc
                    : "重建后高应回到单条目 token 行高, got " + citl.getPreferredSize().height;

            // -- setItems 空表容空（陷阱⑥修正）：不抛且清空；与 clearItems 等效；非空恢复原语义 --
            AstTimeline etl = new AstTimeline(w15nd);
            assert etl.getPreferredSize().height == threeNoDescH : "钉前提：容空前非空";
            etl.setItems(new ArrayList<Item>());   // W15-T1 起不抛（原 IAE 契约修正）
            assert etl.getItemCount() == 0 : "setItems(空表) 应容空清空, got " + etl.getItemCount();
            assert etl.getItems().isEmpty() : "setItems(空表) 后快照空";
            assert etl.getPreferredSize().height == 0 : "setItems(空表) 后首选高 0";
            etl.setItems(w15nd);   // 非空恢复原语义
            assert etl.getItemCount() == 3 && etl.getPreferredSize().height == threeNoDescH
                    : "容空后 setItems 非空应恢复原语义";
            // clearItems 与 setItems(空) 等效：两路清空-重建后渲染逐位一致
            citl.clearItems();
            assert citl.getItemCount() == 0 : "clearItems 再清空";
            citl.setItems(w15nd);
            citl.setSize(440, threeNoDescH);
            java.awt.image.BufferedImage cimg2 = new java.awt.image.BufferedImage(
                    440, threeNoDescH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D cg2 = cimg2.createGraphics();
            try { citl.paint(cg2); } finally { cg2.dispose(); }
            assert AstTabs.samePixels(w15ImgDirect, cimg2)
                    : "clearItems ↔ setItems 往返后渲染应与构造等价";
        }

        // ===== W6 批次 B（T3）：条目点击回调 Robot 钉 =====
        // 正钉（Robot 左键单击探针命中项带中心 → 恰派发一次，条目序与 hitItem 探针一致）
        // + 反钉1 行间空隙（gapItem 组间带）不派发 + 反钉2 右键不派发 + 反钉3 拖拽
        // （±40px release）不派发。夹具取无描述三条目（descClipped 全 false——「查看全部」
        // 气泡是 hover 语义，钉内不参与，防弹层遮挡）。真窗 + Robot（AstChart ⑬ 先例形态，
        // 经 AstHeatmap 矩阵件共用 helper）；finally 停泊光标（selfCheckParkCursor 纪律）。
        // headless / Robot 不可用环境跳过（打印说明）。
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robotT3 = null;
            try {
                robotT3 = new java.awt.Robot();
            } catch (java.awt.AWTException e) {
                System.out.println("AstTimeline click pin skipped: Robot unavailable (" + e + ")");
            }
            if (robotT3 != null) {
                javax.swing.JFrame pinFrameT3 = null;
                try {
                    robotT3.setAutoDelay(40);
                    List<Item> pinItems = new ArrayList<Item>();
                    pinItems.add(new Item("2026-11-01", "条目甲", Type.PRIMARY));
                    pinItems.add(new Item("2026-11-02", "条目乙", Type.SUCCESS));
                    pinItems.add(new Item("2026-11-03", "条目丙", Type.WARNING));
                    AstTimeline pinT3 = new AstTimeline(pinItems);
                    pinFrameT3 = AstHeatmap.selfCheckMatrixHostFrame(pinT3);
                    for (int i = 0; i < 20 && !pinT3.isShowing(); i++) AstChart.pumpEdt();
                    assert pinT3.isShowing() : "T3 宿主窗应完成显示";
                    robotT3.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 首轮屏上 paint 沉降（布局缓存就绪）
                    // 纵向探针：4px 步进扫 hitItem 找首个命中条目 → 该项带中心为点击点
                    int probeT3 = -1;
                    for (int y = 0; y < pinT3.getHeight() && probeT3 < 0; y += 4) {
                        if (pinT3.hitItem(y) >= 0) probeT3 = pinT3.hitItem(y);
                    }
                    assert probeT3 >= 0 : "T3 探针应找到命中条目";
                    final int hitXT3 = pinT3.getWidth() / 2;
                    final int hitYT3 = pinT3.itemTop[probeT3] + pinT3.itemH[probeT3] / 2;
                    final java.util.List<Integer> hitsT3 = java.util.Collections.synchronizedList(
                            new java.util.ArrayList<Integer>());
                    final java.util.function.Consumer<Integer> heldT3 =
                            new java.util.function.Consumer<Integer>() {
                                public void accept(Integer index) { hitsT3.add(index); }
                            };
                    pinT3.addItemClickListener(heldT3);
                    // 正钉：项带中心左键单击 → 恰派发一次，条目序与探针一致
                    assert AstHeatmap.selfCheckMatrixRobotClick(robotT3, pinT3, hitXT3, hitYT3,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "T3 正钉 Robot 点击应执行";
                    for (int i = 0; i < 25 && hitsT3.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hitsT3.size() == 1 : "T3 正钉：条目点击应恰派发一次, got " + hitsT3.size();
                    assert hitsT3.get(0).intValue() == probeT3
                            : "T3 正钉：派发条目序应与探针一致, got " + hitsT3.get(0) + " exp " + probeT3;
                    // 反钉1：行间空隙（首项底与次项顶之间的 gapItem 带中点）→ 不派发
                    int gapYT3 = pinT3.itemTop[0] + pinT3.itemH[0] + theme().getSpaceLg() / 2;
                    assert pinT3.hitItem(gapYT3) == -1 : "T3 反钉1 前提：空隙点应无命中";
                    assert AstHeatmap.selfCheckMatrixRobotClick(robotT3, pinT3, hitXT3, gapYT3,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "T3 反钉1 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hitsT3.size() == 1 : "T3 反钉1：行间空隙点击不应派发, got " + hitsT3.size();
                    // 反钉2：右键（BUTTON3）命中项带 → 不派发
                    assert AstHeatmap.selfCheckMatrixRobotClick(robotT3, pinT3, hitXT3, hitYT3,
                            java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 0, 0)
                            : "T3 反钉2 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hitsT3.size() == 1 : "T3 反钉2：右键点击不应派发, got " + hitsT3.size();
                    // 反钉3（W6 T3，评审 Important#2 口径）：press 后纵向拖出 40px 再 release → 不派发
                    int dragDyT3 = hitYT3 + 40 < pinT3.getHeight() - 4 ? 40 : -40;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robotT3, pinT3, hitXT3, hitYT3,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, dragDyT3)
                            : "T3 反钉3 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hitsT3.size() == 1 : "T3 反钉3：拖拽释放不应派发, got " + hitsT3.size();
                } finally {
                    if (pinFrameT3 != null) {
                        AstChart.selfCheckParkCursor(robotT3, pinFrameT3); // 光标停左下角（AstChart ⑬ 纪律）
                        pinFrameT3.dispose();
                    }
                }
            }
        }

        System.out.println("AstTimeline self-check OK");
    }
    /**
     * 主入口：运行自检。
     *
     * @param args 命令行参数（本方法不使用）
     */
    public static void main(String[] args) {
        List<Item> items = new ArrayList<Item>();
        items.add(new Item("2026-08-01", "test", Type.PRIMARY));
        new AstTimeline(items).selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：列表。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.LIST;
    }
}
