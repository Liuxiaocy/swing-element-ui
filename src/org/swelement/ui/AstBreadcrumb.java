package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.framework.AstAbstractComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * 面包屑导航 — Element UI Breadcrumb 的 Java Swing 实现。
 *
 * <p>路径式导航组件，分隔符为 "/"，每段可点击（最后一段为当前页不可点）。</p>
 *
 * <h3>功能特性：</h3>
 * <ul>
 *   <li>水平排列的路径导航，每段文字为 TEXT_MAIN 色</li>
 *   <li>鼠标悬停时变 PRIMARY 色并带下划线动画（最后一段除外）</li>
 *   <li>最后一段为当前页：TEXT_PRIMARY 色 + BOLD（S-4 修复，原 textPlaceholder 对比度不达标；不可点击）</li>
 *   <li>分隔符为 TEXT_PLACEHOLDER 色</li>
 *   <li>文字超宽自动省略（…）</li>
 *   <li>支持点击事件回调</li>
 * </ul>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * AstBreadcrumb bc = new AstBreadcrumb(Arrays.asList("首页", "用户管理", "详情"));
 * bc.setSeparator("/");
 * bc.addItemClickListener(idx -> System.out.println("点击第 " + idx + " 段"));
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>继承自 {@link AstAbstractComponent}，自定义绘制</li>
 *   <li>hover 动画通过 {@code hover} 动画器（150ms easeInOut）实现颜色和下划线渐变</li>
 *   <li>通过 {@code isOptimizedDrawingEnabled} 返回 false 允许子组件绘制重叠</li>
 *   <li>各段文字最大宽度 200px，超出以省略号截断</li>
 * </ul>
 */
public class AstBreadcrumb extends AstAbstractComponent {
    /** 面包屑路径项列表。 */
    private final List<String> items = new ArrayList<String>();
    /** 项前置图标（2026-11-07 功能④；与 items 平行，短于 items 时余项 null 补齐）。 */
    private final List<AstIcon.Type> iconFlags = new ArrayList<AstIcon.Type>();
    /** 分隔符文本，默认为 "/"。 */
    private String separator = "/";
    /** 点击事件监听器，接收被点击项的索引。 */
    private Consumer<Integer> itemClickListener;
    /** A5：项点击多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Integer>> itemClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Integer>>();
    /** 当前鼠标悬停的项索引，-1 表示无悬停。 */
    private int hoverIndex = -1;
    /** hover 动画当前作用的项（M3#16 脏区供应商用）：退出淡出（hoverIndex=-1）仍作用在
     *  原项——项号独立记忆，不随 hoverIndex 清空。 */
    private int hoverBandIdx = -1;

    /** 文字左右内边距（像素）。 */
    private static final int ITEM_PAD = 8;
    /** 分隔符左右间距（像素）。评审批 D：两侧合计 12→8（SEP_PAD 6→4）。 */
    private static final int SEP_PAD = 4;
    /** 行高（像素）。评审批 D：24→28（点击区提升）。 */
    private static final int ROW_H = 28;

    /**
     * 初始化组件，注册 hover 动画。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // M3#16 通道级脏区：hover 通道 = hover 项带（文字 lerp + 下划线全限项内）
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut, this::hoverItemDirtyBounds);
    }

    /**
     * hover 项带脏区（M3#16，"hover" 通道）：hover 视觉效应 = 项文字色 lerp + 下划线
     * 淡入，全限在项矩形（含 ITEM_PAD）内。度量循环与 paintComponent/itemIndexAt 同式
     * （末段 BOLD 用 lastSegmentFont 度量，分隔符随当前项字体度量累计）。
     * 原地 alpha 类——单 bounds；项间 hover 迁移旧项带由管理器并集记忆覆盖。
     *
     * @return 项带矩形；未布局/无 hover 记忆返回 null（整绘兜底）
     */
    Rectangle hoverItemDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0) return null;
        int idx = hoverIndex >= 0 ? hoverIndex : hoverBandIdx;
        if (idx < 0 || idx >= items.size()) return null;
        FontMetrics fm = getFontMetrics(theme().getFontSmall());
        int x = 0;
        int itemW = 0;
        for (int i = 0; i <= idx; i++) {
            boolean isLast = (i == items.size() - 1);
            FontMetrics m = isLast ? getFontMetrics(lastSegmentFont()) : fm;
            String clipped = clip(m, items.get(i), 200);
            // 功能④修正（2026-11-07）：脏区矩形与绘制/命中同口径计入图标宽
            itemW = m.stringWidth(clipped) + 2 * ITEM_PAD
                    + (i < iconFlags.size() && iconFlags.get(i) != null
                            ? itemIconSize() + theme().getSpaceXs() : 0);
            if (i < idx) x += itemW + m.stringWidth(separator) + 2 * SEP_PAD;
        }
        return new Rectangle(x, 0, itemW, ROW_H);
    }

    /**
     * 构造空面包屑导航。
     */
    public AstBreadcrumb() { this(new ArrayList<String>()); }

    /**
     * 使用指定路径项构造面包屑导航。
     *
     * @param items 路径项列表，不能包含 {@code null} 元素
     * @throws IllegalArgumentException 当 {@code items} 为 {@code null} 或包含 {@code null} 时抛出
     */
    public AstBreadcrumb(List<String> items) {
        try {
            setItems0(items);   // 校验在 setItems0 里：构造期抛出要先摘监听
        } catch (RuntimeException e) {
            throw failConstruction(e);
        }
        addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) {
                hoverIndex = -1; anim.goTo("hover", 0f);
            }
            @Override public void mousePressed(MouseEvent e) {
                int idx = itemIndexAt(e.getPoint());
                if (idx < 0 || idx >= items.size() - 1) return; // 末段不可点
                if (itemClickListener != null) itemClickListener.accept(idx);   // legacy 槽先（原体）
                for (java.util.function.Consumer<Integer> l : itemClickListeners.snapshot()) l.accept(idx);   // A5 多播
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                int idx = itemIndexAt(e.getPoint());
                if (idx != hoverIndex) {
                    hoverIndex = idx;
                    // 末段不 hover 高亮
                    if (idx == items.size() - 1) idx = -1;
                    if (idx >= 0) hoverBandIdx = idx;   // M3#16：淡出沿用原项记忆
                    anim.goTo("hover", idx >= 0 ? 1f : 0f);
                }
            }
        });
    }

    /**
     * 内部设置路径项，执行参数校验。
     *
     * @param items 路径项列表
     * @throws IllegalArgumentException 当参数为 {@code null} 或包含 {@code null} 时抛出
     */
    private void setItems0(List<String> items) {
        if (items == null) throw new IllegalArgumentException("items must not be null");
        for (String s : items) if (s == null) throw new IllegalArgumentException("item must not be null");
        this.items.clear();
        this.items.addAll(items);
        // 图标表随 items 重建对齐（图标经 setItemIcon 设置后 items 整组替换时图标语义
        // 已随旧路径失效——重建为全 null，调用方按新路径重设）
        iconFlags.clear();
        while (iconFlags.size() < this.items.size()) iconFlags.add(null);
    }

    /**
     * 设置项前置图标（2026-11-07 反馈功能④）：图标画在项文字前（尺寸随行高），
     * 项宽自动计入。null 清除。
     *
     * @param index 项索引（越界抛 IAE）
     * @param icon  图标类型（null = 无图标）
     */
    public void setItemIcon(int index, AstIcon.Type icon) {
        if (index < 0 || index >= items.size())
            throw new IllegalArgumentException("index out of range: " + index);
        iconFlags.set(index, icon);
        revalidate();
        repaint();
    }

    /** 项图标尺寸（功能④）：行高内缩 md（与 Menu/Tabs 同口径）。 */
    private int itemIconSize() { return ROW_H - theme().getSpaceMd(); }

    /**
     * 设置路径项列表并刷新显示。
     *
     * @param items 新的路径项列表
     */
    public void setItems(List<String> items) {
        setItems0(items);
        hoverIndex = -1;
        revalidate(); repaint();
    }

    /**
     * 设置分隔符文本。
     *
     * @param s 分隔符文本，不能为 {@code null}
     * @throws IllegalArgumentException 当 {@code s} 为 {@code null} 时抛出
     */
    public void setSeparator(String s) {
        if (s == null) throw new IllegalArgumentException("separator must not be null");
        this.separator = s;
        revalidate(); repaint();
    }

    /**
     * 设置点击事件监听器。点击非最后一段时触发，回调参数为被点击项的索引。
     *
     * @param l 点击监听器，不能为 {@code null}
     * @throws IllegalArgumentException 当 {@code l} 为 {@code null} 时抛出
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addItemClickListener} /
     *     {@link #removeItemClickListener}。
     */
    @Deprecated
    public void setItemClickListener(Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.itemClickListener = l;
    }

    /** A5：注册项点击监听（多播，注册序触发；仅点击非末段路径回调，末段不可点——legacy 口径不变）。null 抛 IAE。 */
    public void addItemClickListener(java.util.function.Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        itemClickListeners.add(l);
    }

    /** A5：注销项点击监听。null/未注册无操作。 */
    public void removeItemClickListener(java.util.function.Consumer<Integer> l) { itemClickListeners.remove(l); }

    /**
     * 获取路径项列表的副本。
     *
     * @return 路径项列表
     */
    public List<String> getItems() { return new ArrayList<String>(items); }

    /** M3-14 无障碍基础（批四十回填）：语义名 = 路径（" / " 连接，每次取用即刷新）。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new javax.swing.JComponent.AccessibleJComponent() { };
        }
        StringBuilder path = new StringBuilder();
        for (String s : items) {
            if (path.length() > 0) path.append(" / ");
            path.append(s);
        }
        accessibleContext.setAccessibleName(path.toString());
        return accessibleContext;
    }

    /**
     * 计算首选尺寸：所有路径项和分隔符的水平宽度之和，高度固定为 28px（评审批 D）。
     *
     * @return 首选尺寸
     */
    @Override public Dimension getPreferredSize() {
        Graphics g = getGraphics();
        FontMetrics fm = (g == null) ? null : g.getFontMetrics(theme().getFontSmall());
        FontMetrics fmLast = (g == null) ? null : g.getFontMetrics(lastSegmentFont()); // S-4：末段 BOLD 度量
        int w = 0;
        for (int i = 0; i < items.size(); i++) {
            boolean isLast = (i == items.size() - 1);
            FontMetrics m = isLast ? fmLast : fm;
            int itemW = (m == null) ? items.get(i).length() * 14 + 2 * ITEM_PAD : m.stringWidth(items.get(i)) + 2 * ITEM_PAD;
            itemW += (i < iconFlags.size() && iconFlags.get(i) != null)
                    ? itemIconSize() + theme().getSpaceXs() : 0;   // 功能④：图标计入项宽
            w += itemW;
            if (i < items.size() - 1) {
                int sepW = (m == null) ? separator.length() * 8 + 2 * SEP_PAD : m.stringWidth(separator) + 2 * SEP_PAD;
                w += sepW;
            }
        }
        return new Dimension(Math.max(w, 40), ROW_H);
    }
    /**
     * 获取最小尺寸：最小宽度 40px，高度固定 28px（评审批 D）。
     *
     * @return 最小尺寸
     */
    @Override public Dimension getMinimumSize() { return new Dimension(40, ROW_H); }

    /**
     * 禁用优化绘制，允许子组件绘制重叠（hover 下划线可能超出文字边界）。
     *
     * @return 始终返回 {@code false}
     */
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 绘制面包屑：依次绘制各路径项文字、hover 下划线和分隔符。
     */
    /**
     * 溢出可见起点（2026-11-30 审计修复）：总宽 ≤ 组件宽返回 0；溢出时从末项向前累计，
     * 尽量多留近端项，被跳过的最前段折叠为一个 "…"（Element 同款语义）。首项保留优先——
     * 只有首项本身也放不下时才返回 1（直接从第二项画起）。
     */
    private int visibleFrom(FontMetrics fm) {
        int width = Math.max(60, getWidth());
        // 全量宽（与 paint/itemIndexAt 同式度量）
        int total = 0;
        for (int i = 0; i < items.size(); i++) {
            boolean isLast = i == items.size() - 1;
            FontMetrics m = isLast ? getFontMetrics(lastSegmentFont()) : fm;
            String clipped = clip(m, items.get(i), 200);
            total += m.stringWidth(clipped) + 2 * ITEM_PAD
                    + (i < iconFlags.size() && iconFlags.get(i) != null ? itemIconSize() + theme().getSpaceXs() : 0);
            if (i < items.size() - 1) total += m.stringWidth(separator) + 2 * SEP_PAD;
        }
        if (total <= width) return 0;
        int ellW = fm.stringWidth("…") + 2 * ITEM_PAD + fm.stringWidth(separator) + 2 * SEP_PAD;
        int budget = width - ellW;
        // 从末项向前累计到放不下为止
        int acc = 0;
        int from = items.size();   // 全部放不下 → 从 1 起（首项也折叠）
        for (int i = items.size() - 1; i >= 1; i--) {
            boolean isLast = i == items.size() - 1;
            FontMetrics m = isLast ? getFontMetrics(lastSegmentFont()) : fm;
            String clipped = clip(m, items.get(i), 200);
            acc += m.stringWidth(clipped) + 2 * ITEM_PAD
                    + (i < iconFlags.size() && iconFlags.get(i) != null ? itemIconSize() + theme().getSpaceXs() : 0);
            if (i < items.size() - 1) acc += m.stringWidth(separator) + 2 * SEP_PAD;
            if (acc > budget) { from = i + 1; break; }
            from = i;
        }
        return Math.min(items.size(), Math.max(1, from));
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float hoverAlpha = anim.getProgress("hover");
        g2.setFont(theme().getFontSmall()); // S-9：面包屑行文字 → small 档 14
        FontMetrics fm = g2.getFontMetrics();
        int x = 0;
        int y = (ROW_H - fm.getHeight()) / 2 + fm.getAscent();
        int from = visibleFrom(fm);
        if (from > 0) {   // 溢出折叠：跳过的前段以 "…" 呈现（提示有更多层级）
            g2.setColor(theme().getTextPlaceholder());
            g2.drawString("…", ITEM_PAD, y);
            x = ITEM_PAD * 2 + fm.stringWidth("…") + fm.stringWidth(separator) + 2 * SEP_PAD;
        }
        for (int i = from; i < items.size(); i++) {
            boolean isLast = (i == items.size() - 1);
            boolean isHovered = (i == hoverIndex && !isLast && hoverAlpha > 0.01f);
            Color textColor;
            if (isLast) {
                // S-4 修复：末段（当前页）= textPrimary + BOLD（EP 惯例）。
                // 原实现 textPlaceholder #C0C4CC 对白底仅 ~1.9:1——当前页是用户最需确认的信息，
                // 却是全行最淡的字。
                textColor = theme().getTextPrimary();
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstBreadcrumb 末段（当前页）");
            } else if (isHovered) {
                textColor = lerp(theme().getTextPrimary(), hoverInk(), hoverAlpha);
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstBreadcrumb idle item");
            } else {
                textColor = theme().getTextPrimary();
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstBreadcrumb idle item");
            }
            String label = items.get(i);
            int maxItemW = 200;
            // S-4：末段用 BOLD 字体与其度量（裁剪/宽度累计一致，避免 BOLD 渲染溢出预算）；S-9：行文字 → small 档
            Font segFont = isLast ? lastSegmentFont() : theme().getFontSmall();
            g2.setFont(segFont);
            FontMetrics segFm = g2.getFontMetrics(segFont);
            String clipped = clip(segFm, label, maxItemW);
            g2.setColor(textColor);
            // 功能④（2026-11-07）：项前置图标（有图标时文字右移图标宽 + 间距）。
            // paintIcon 画在 (0,0)..(size,size)——先 translate 到项内位置再画
            int itemX = x + ITEM_PAD;
            AstIcon.Type bic = iconFlags.get(i);
            if (bic != null) {
                Graphics2D ig = (Graphics2D) g2.create();
                ig.translate(itemX, (ROW_H - itemIconSize()) / 2);
                AstIcon.paintIcon(ig, bic, textColor, itemIconSize(), 0f);
                ig.dispose();
                itemX += itemIconSize() + theme().getSpaceXs();
            }
            g2.drawString(clipped, itemX, y);
            // hover 下划线（功能④修正：起点越过图标区，画在文字下）
            if (isHovered) {
                int tw = segFm.stringWidth(clipped);
                int uy = y + 2;
                Color primary = hoverInk(); // 下划线与文字同墨：非文字元素 ≥3.0 由文字级派生覆盖
                Color under = new Color(primary.getRed(), primary.getGreen(), primary.getBlue(), Math.round(255 * hoverAlpha));
                g2.setColor(under);
                g2.setStroke(new BasicStroke(1f));
                g2.drawLine(itemX, uy, itemX + tw, uy);
            }
            // 功能④修正（2026-11-07）：x 步进漏计图标宽——图标画在项内但步进只算文字宽，
            // 下一项/分隔符与文字重合。项实际占宽 = 图标（如有）+ 文字 + 2×ITEM_PAD
            x += (bic != null ? itemIconSize() + theme().getSpaceXs() : 0)
                    + segFm.stringWidth(clipped) + 2 * ITEM_PAD;
            // separator
            if (!isLast) {
                g2.setColor(theme().getTextPlaceholder());
                g2.drawString(separator, x + SEP_PAD, y);
                x += segFm.stringWidth(separator) + 2 * SEP_PAD;
            }
        }
        g2.dispose();
    }

    /**
     * 根据点击坐标计算被点击的路径项索引。
     *
     * @param p 点击坐标（组件坐标系）
     * @return 路径项索引，未命中任何项时返回 -1
     */
    private int itemIndexAt(Point p) {
        Graphics g = getGraphics();
        if (g == null) return -1;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setFont(theme().getFontSmall());
        FontMetrics fm = g2.getFontMetrics();
        int x = 0;
        int idx = -1;
        int from = visibleFrom(fm);
        if (from > 0) {
            x = ITEM_PAD * 2 + fm.stringWidth("…") + fm.stringWidth(separator) + 2 * SEP_PAD;
            if (p.x < x) return -1;   // "…" 区
        }
        for (int i = from; i < items.size(); i++) {
            boolean isLast = (i == items.size() - 1);
            FontMetrics m = isLast ? g2.getFontMetrics(lastSegmentFont()) : fm; // S-4：末段 BOLD 度量
            String clipped = clip(m, items.get(i), 200);
            // 功能④修正（2026-11-07）：命中矩形与绘制同口径计入图标宽（原式漏计——
            // 图标把文字右移后悬停区仍按纯文字宽算，与实际项位置错开）
            int itemW = m.stringWidth(clipped) + 2 * ITEM_PAD
                    + (i < iconFlags.size() && iconFlags.get(i) != null
                            ? itemIconSize() + theme().getSpaceXs() : 0);
            int segEnd = x + itemW;
            if (p.x >= x && p.x < segEnd && p.y >= 0 && p.y < ROW_H) { idx = i; break; }
            x = segEnd;
            if (i < items.size() - 1) x += m.stringWidth(separator) + 2 * SEP_PAD;
        }
        g2.dispose();
        return idx;
    }

    /**
     * 截断字符串，超出宽度时以省略号（…）结尾。
     *
     * @param fm   字体度量信息
     * @param text 原始字符串
     * @param maxW 最大宽度（像素）
     * @return 截断后的字符串
     */
    private static String clip(FontMetrics fm, String text, int maxW) {
        if (fm.stringWidth(text) <= maxW) return text;
        String ell = "\u2026";
        int ellW = fm.stringWidth(ell);
        if (maxW <= ellW) return ell;
        String t = text;
        while (t.length() > 0 && fm.stringWidth(t) + ellW > maxW) t = t.substring(0, t.length() - 1);
        return t + ell;
    }

    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /**
     * hover 末态墨：主色沿"远离页面底"方向加深到 ≥ 4.5:1（AstTabs.selectedInk 同式，
     * 对照面为宿主页面底 fillBlank——light #FFFFFF 与旧白底一致，dark 下随主题）。
     * <p>原实现 hover 文字与下划线直接用生主色：对白仅 2.78:1（light/dark），
     * 文字全不达 AA，下划线也低于非文字 3.0 下限（light/dark）。
     * 派生墨保留主色相（#409EFF→#3077BF、#0A84FF→#0974DF），视觉变化仅色值微调。</p>
     */
    Color hoverInk() { return ElementTheme.ensureContrastMemo(theme().getPrimary(), theme().getFillBlank(), 4.5f); }

    /**
     * 末段（当前页）字体：{@code fontSmall + BOLD}（S-4 强调字重 + S-9 行文字 small 档 14，EP 惯例——当前页加粗强调）。
     * <p>绘制与自检共用同一公式；常规段仍用 {@code fontSmall} 常规字重（非 BOLD 回归断言兜底）。</p>
     */
    private Font lastSegFontCache;        // BOLD 派生字缓存（批二十二性能清偿：原每帧/每度量 new）
    private org.swelement.core.theme.Theme lastSegFontTheme;   // 主题切换失效键
    Font lastSegmentFont() {
        if (lastSegFontCache == null || lastSegFontTheme != theme()) {
            lastSegFontCache = theme().getFontSmall().deriveFont(Font.BOLD);
            lastSegFontTheme = theme();
        }
        return lastSegFontCache;
    }

    // --- Self-check ---
    /**
     * 自检方法：验证参数校验、路径项管理、对比度和点击事件。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        try { new AstBreadcrumb(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null items"; threw = false;
        try { new AstBreadcrumb(Arrays.asList("a", null)); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null item"; threw = false;
        try { new AstBreadcrumb().setSeparator(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null separator"; threw = false;
        try { new AstBreadcrumb().setItemClickListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null listener";

        AstBreadcrumb bc = new AstBreadcrumb(Arrays.asList("首页", "用户管理", "详情"));
        assert bc.getItems().size() == 3 : "3 items";
        bc.setItems(Arrays.asList("a", "b"));
        assert bc.getItems().size() == 2 : "2 after setItems";
        assert bc.getAccessibleContext().getAccessibleName() != null
                && bc.getAccessibleContext().getAccessibleName().contains(" / ")
                : "M3-14 语义名 = 路径拼接";

        // 对比度
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "breadcrumb text on white");

        // listener + paint + click on EDT
        final int[] clicked = {-99};
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("BC SC");
            jf.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            try {
                AstBreadcrumb b = new AstBreadcrumb(Arrays.asList("首页", "用户管理", "详情"));
                b.setItemClickListener(idx -> clicked[0] = idx);
                jf.getContentPane().setLayout(new FlowLayout());
                jf.getContentPane().add(b); jf.pack();
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(b.getPreferredSize().width, 28, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                gg.setColor(Color.WHITE); gg.fillRect(0, 0, img.getWidth(), img.getHeight());
                try { b.paint(gg); } finally { gg.dispose(); }
                // Click item 0 (首页)
                b.dispatchEvent(new MouseEvent(b, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, 10, 10, 1, false));
                try { Thread.sleep(30); } catch (Throwable ignore) {}
                assert clicked[0] == 0 : "clicked item 0; actual=" + clicked[0];
                // Click last item (详情) → not clickable
                clicked[0] = -99;
                int lastX = b.getPreferredSize().width - 30;
                b.dispatchEvent(new MouseEvent(b, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, lastX, 10, 1, false));
                try { Thread.sleep(30); } catch (Throwable ignore) {}
                assert clicked[0] == -99 : "last item not clickable; actual=" + clicked[0];
            } finally {
                jf.dispose();
            }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- 四主题对比度矩阵：hover 末态墨（lerp 终点色）on fillBlank 页面底（对绘制实际使用的色断言）----
        String savedBcInkTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(hoverInk(), theme().getFillBlank(), tn + " AstBreadcrumb hover 末态墨 on 页面底");
                // S-4：末段（当前页）textPrimary + BOLD——对页面底 ≥4.5:1（原 textPlaceholder 仅 ~1.9:1）
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                        tn + " AstBreadcrumb 末段（当前页）");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedBcInkTheme);
        }
        assert savedBcInkTheme.equals(theme().getName()) : "Breadcrumb 对比度矩阵后主题现场应恢复";

        // ---- S-4 回归：末段 BOLD + 非 BOLD 回归 + 离屏末段墨迹为 textPrimary 系 ----
        assert lastSegmentFont().isBold() : "末段（当前页）必须为 BOLD（EP 惯例）";
        assert !theme().getFontSmall().isBold() : "常规段必须保持非 BOLD（回归检查）";
        // S-9 字号映射：面包屑行文字 = small 档（末段 BOLD 同档 14px）
        assert theme().getFontSmall().getSize2D() == 14f
                : "面包屑行文字应为 small 档 14px, got " + theme().getFontSmall().getSize2D();
        assert lastSegmentFont().getSize2D() == 14f
                : "末段字体应为 small 档 14px, got " + lastSegmentFont().getSize2D();
        final Throwable[] bcErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstBreadcrumb b4 = new AstBreadcrumb(Arrays.asList("首页", "用户管理", "详情"));
                JFrame jf4 = new JFrame("BC S4 SC");
                jf4.getContentPane().setLayout(new FlowLayout());
                jf4.getContentPane().add(b4); jf4.pack();
                int w4 = b4.getPreferredSize().width;
                java.awt.image.BufferedImage img4 = new java.awt.image.BufferedImage(w4, 28, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg4 = img4.createGraphics();
                gg4.setColor(Color.WHITE); gg4.fillRect(0, 0, w4, 28);
                try { b4.paint(gg4); } finally { gg4.dispose(); }
                // 末段区域（右侧 60px）应存在 textPrimary 系墨迹（修复前为 textPlaceholder 浅灰）
                Color tp = theme().getTextPrimary();
                int inkHits = 0;
                for (int x = Math.max(0, w4 - 60); x < w4; x++)
                    for (int y = 0; y < 28; y++) {
                        Color p = new Color(img4.getRGB(x, y));
                        int d = Math.abs(p.getRed() - tp.getRed()) + Math.abs(p.getGreen() - tp.getGreen())
                                + Math.abs(p.getBlue() - tp.getBlue());
                        if (d <= 60) inkHits++;
                    }
                assert inkHits > 5 : "末段墨迹应为 textPrimary 系, hits=" + inkHits + " tp=" + tp;
                jf4.dispose();
            } catch (Throwable t) { bcErr[0] = t; }
        }}); } catch (Throwable t) { bcErr[0] = t; }
        if (bcErr[0] != null) throw new RuntimeException(bcErr[0]);

        // 评审批 D：行高 28、分隔符间距合计 8
        {
            AstBreadcrumb bcD = new AstBreadcrumb(java.util.Arrays.asList("首页", "列表", "详情"));
            assert bcD.getPreferredSize().height == 28
                    : "行高应为 28（评审批 D 24→28）, got " + bcD.getPreferredSize().height;
        }
        // ---- M3#16 hover 通道脏区像素不变：两帧差分 confined + 双路等价 ----
        // 动画帧唯一视觉变化 = 项 1 文字色 lerp + 下划线淡入（透明底组件：双路等价按
        // 同前帧内容下脏区内逐位一致，见 AstTabs.samePixelsInRect 注释）。
        {
            AstBreadcrumb hb = new AstBreadcrumb(Arrays.asList("首页", "用户管理", "详情"));
            int hw = Math.max(hb.getPreferredSize().width, 40);
            hb.setSize(hw, ROW_H);
            hb.hoverIndex = 1;
            hb.hoverBandIdx = 1;   // 不派发鼠标事件，直接指定动画作用项
            hb.anim.get("hover").go(0f, 1f);
            hb.anim.get("hover").stop();   // 冻结起点帧值，隔离真实时钟 tick
            Rectangle r1 = hb.hoverItemDirtyBounds();
            java.awt.image.BufferedImage i1 = new java.awt.image.BufferedImage(
                    hw, ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g1 = i1.createGraphics();
            try { hb.paint(g1); } finally { g1.dispose(); }
            hb.anim.get("hover").go(0.5f, 1f);
            hb.anim.get("hover").stop();   // 冻结半程帧值
            Rectangle r2 = hb.hoverItemDirtyBounds();
            java.awt.image.BufferedImage i2f = new java.awt.image.BufferedImage(
                    hw, ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gf = i2f.createGraphics();
            try { hb.paint(gf); } finally { gf.dispose(); }
            Rectangle dirty = r1.union(r2);
            assert AstTabs.diffConfined(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "breadcrumb hover 两帧差分应限于项带 " + dirty;
            assert AstTabs.anyDiff(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "breadcrumb hover 应在项带内产生实际差异";
            java.awt.image.BufferedImage i2 = new java.awt.image.BufferedImage(
                    hw, ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = i2.createGraphics();
            g2.drawImage(i1, 0, 0, null);
            try { hb.paint(g2); } finally { g2.dispose(); }
            java.awt.image.BufferedImage i3 = new java.awt.image.BufferedImage(
                    hw, ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g3 = i3.createGraphics();
            g3.drawImage(i1, 0, 0, null);
            g3.setClip(dirty);
            try { hb.paint(g3); } finally { g3.dispose(); }
            assert AstTabs.samePixelsInRect(i2, i3, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "breadcrumb hover 项带裁剪重绘应与整绘（同前帧）逐位一致";
            hb.anim.stopAll();
        }

        // ---- A5：监听器多播（itemClickListener；样板同 AstInputNumber/AstCascader）----
        // 触发走用户路径：合成点击段（既有范式——可见窗 pack + MOUSE_PRESSED(10,10) = 首段；
        // itemIndexAt 依赖 getGraphics，须 displayable；末段不可点口径不变）
        {
            final AstBreadcrumb a5bc = new AstBreadcrumb(Arrays.asList("首页", "用户管理", "详情"));
            final java.util.List<String> a5bcOrder = new java.util.ArrayList<String>();
            java.util.function.Consumer<Integer> a5bcL1 = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                public void accept(Integer idx) { a5bcOrder.add("一:" + idx); }
            };
            java.util.function.Consumer<Integer> a5bcL2 = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                public void accept(Integer idx) { a5bcOrder.add("二:" + idx); }
            };
            a5bc.addItemClickListener(a5bcL1);
            a5bc.addItemClickListener(a5bcL2);
            final Throwable[] a5bcErr = {null};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame jf = new JFrame("BC A5 SC");
                jf.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                try {
                    jf.getContentPane().setLayout(new FlowLayout());
                    jf.getContentPane().add(a5bc); jf.pack();
                    // ① 双监听按注册序都触发
                    a5bc.dispatchEvent(new MouseEvent(a5bc, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 10, 10, 1, false));
                    assert a5bcOrder.equals(java.util.Arrays.asList("一:0", "二:0"))
                            : "① 双监听注册序触发: " + a5bcOrder;
                    // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
                    a5bcOrder.clear();
                    a5bc.removeItemClickListener(a5bcL1);
                    a5bc.removeItemClickListener(a5bcL1);
                    a5bc.removeItemClickListener(null);
                    a5bc.removeItemClickListener(v -> {});
                    a5bc.dispatchEvent(new MouseEvent(a5bc, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 10, 10, 1, false));
                    assert a5bcOrder.equals(java.util.Arrays.asList("二:0"))
                            : "③ remove 幂等后仅 l2: " + a5bcOrder;
                    // ⑤ 旧 setter 回归：legacy 槽先/多播后（null IAE 已于文首断言）
                    a5bcOrder.clear();
                    a5bc.setItemClickListener(new java.util.function.Consumer<Integer>() {
                        /** 收听。 */
                        public void accept(Integer idx) { a5bcOrder.add("旧:" + idx); }
                    });
                    a5bc.dispatchEvent(new MouseEvent(a5bc, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 10, 10, 1, false));
                    assert a5bcOrder.equals(java.util.Arrays.asList("旧:0", "二:0"))
                            : "⑤ legacy 先/多播后: " + a5bcOrder;
                    // 末段不可点回归：右端点击不得触发任何监听
                    a5bcOrder.clear();
                    int lastX = a5bc.getPreferredSize().width - 10;
                    a5bc.dispatchEvent(new MouseEvent(a5bc, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, lastX, 10, 1, false));
                    assert a5bcOrder.isEmpty() : "末段不可点：任何监听不得触发, got " + a5bcOrder;
                } finally {
                    jf.dispose();
                }
            }}); } catch (Throwable t) { a5bcErr[0] = t; }
            if (a5bcErr[0] != null) throw new RuntimeException(a5bcErr[0]);
            // ④ add(null) IAE
            boolean a5bcThrew = false;
            try { a5bc.addItemClickListener(null); } catch (IllegalArgumentException e) { a5bcThrew = true; }
            assert a5bcThrew : "④ addItemClickListener(null) 应抛 IAE";
        }

        System.out.println("AstBreadcrumb self-check OK");
    }

    /**
     * 自检入口：执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstBreadcrumb().selfCheck();
    }
}
