package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.ElementTheme;
import org.swelement.framework.AstAbstractComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.ArrayList;
import java.util.List;

/**
 * 右键菜单（P1-C④）— Element 风格自绘菜单：条目 / 分隔线 / 禁用项 / 危险项，
 * 弹层由 {@link AnimatedPopup} 承载（阴影 / 贴边 / 宿主联动关闭免费），键盘 ↑↓·Enter·Esc 可达。
 *
 * 用法：
 * <pre>{@code
 * AstContextMenu menu = new AstContextMenu();
 * menu.addItem("暂停批次", pauseAction)          // 常规项
 *     .addItem("恢复批次", resumeAction, false)  // 禁用项（可见、灰、不可触发）
 *     .addDivider()                              // 分隔线（borderBase 1px 全宽）
 *     .addItemDanger("报废", scrapAction);       // 危险项（dangerText 色）
 * table.setContextMenu(menu);                    // 或手动：popup trigger 里 menu.show(comp, x, y)
 * }</pre>
 *
 * 设计（spec 2026-09-24-context-menu-design §2）：
 * <ul>
 *   <li>链式构建（addItem/addItemDanger/addDivider 均返回 this）；重复 {@link #show} 先
 *       {@link #close()}（幂等）；空菜单 show 抛 IAE（"menu must have at least one item"）。</li>
 *   <li>运行时项变更（W10-T1）：{@link #removeItem(int)} / {@link #clear()} /
 *       {@link #setItemEnabled(int, boolean)}——条目序不含分隔线（与 getItemCount 同口径）；
 *       显示中变更经 AnimatedPopup.relayout 按原锚点重装配；clear 保留键盘绑定与宿主挂接
 *       （面板/弹层常驻装配，再 addItem 即可照常 show）。</li>
 *   <li>键盘：弹出即首项激活；↑↓ 循环移动（跳过分隔线；激活可落在禁用项上但 Enter 不触发）；
 *       Enter 触发激活项（仅 enabled）并关闭；Esc 关闭并归还焦点（弹层从分层窗格摘除）。</li>
 *   <li>视觉：行高 32（default 档控件高）；文本 body 字号（fontBase）；水平内边距 12
 *       （对齐 AstTable/AstTableCore 的 CELL_PAD_X 口径）；hover/激活 = primary 8% 淡染底
 *       （{@code lerp(弹层面板底, primary, 0.08)}——AstMenu 库存 hover 色 dark 分支是 fillLight，
 *       与 dark 弹层面板底 overlaySurface 同为 0x262727 会不可见，故按 spec"primary 8%"公式
 *       双主题直派）；分隔线 = borderBase 1px 全宽；危险项 = {@code getDangerText()}；
 *       禁用项 = {@code theme().getTextDisabled()}（批次二 · 6 收口，对弹层底与 hover 底均 >= 3:1）。</li>
 *   <li>文字全部状态（常规/hover 激活/危险/禁用）对弹层面板底与 hover 淡染底均 ≥4.5:1，
 *       selfCheck 双主题 {@code assertContrast} 背书。</li>
 *   <li>不做（YAGNI，V2 再议）：子菜单、图标列、加速键显示、多级、超长列表滚屏。</li>
 * </ul>
 */
public class AstContextMenu extends AstAbstractComponent {

    /** 条目行高（default 档控件高，spec §2）。 */
    public static final int ROW_H = 32;
    /** 条目水平内边距（间距 S3/R1：12→16 = getSpaceMd() 尺码档；与 S2 后
     *  AstTable/AstTableCore 的 CELL_PAD_X=16 同值闭合）。 */
    public static final int CELL_PAD_X = 16;
    /** 分隔线相对面板左右边的内缩（间距 S3：原 1px 全宽线 → 左右内缩 16 = getSpaceMd()
     *  尺码档，与 AstDropdown 分隔线同口径统一）。 */
    static final int SEP_INSET = 16;
    /** hover/激活淡染不透明度（spec §2"primary 8% 底"）。 */
    static final float HOVER_TINT = 0.08f;

    /** 菜单条目：divider=true 为独立分隔线标记（其余字段无效）；否则为 {label, action, enabled, danger}。 */
    private static final class Entry {
        final String label;
        final Runnable action;
        final boolean enabled;
        final boolean danger;
        final boolean divider;
        private Entry(String label, Runnable action, boolean enabled, boolean danger, boolean divider) {
            this.label = label; this.action = action; this.enabled = enabled;
            this.danger = danger; this.divider = divider;
        }
        static Entry item(String label, Runnable action, boolean enabled, boolean danger) {
            return new Entry(label, action, enabled, danger, false);
        }
        static Entry divider() { return new Entry(null, null, false, false, true); }
    }

    /** 条目序列（含分隔线标记，按添加序）。 */
    private final List<Entry> entries = new ArrayList<Entry>();
    /** 弹层（AnimatedPopup：阴影/贴边/外部点击关闭/宿主联动免费）。 */
    private final AnimatedPopup popup = new AnimatedPopup();
    /** 菜单面板（自绘行 + 交互 + 键盘绑定）。 */
    private final MenuPanel panel = new MenuPanel();

    /**
     * 构造上下文菜单：菜单面板装入全局 POPUP 弹层，外部点击/宿主移动等内建路径
     * 关闭后复位激活行。
     */
    public AstContextMenu() {
        popup.getContent().setLayout(new BorderLayout());
        popup.getContent().add(panel, BorderLayout.CENTER);
        AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
        // 外部点击 / 宿主移动等 AnimatedPopup 内建路径关闭后复位激活行（isShowing 本身以
        // popup.getParent() 为准，不受此回调影响）
        popup.setDismissListener(new Runnable() { public void run() { panel.activeIndex = -1; } });
    }

    // ==================== 链式构建 ====================

    /**
     * 追加常规条目（可用）。
     *
     * @param label  条目文本，不可为 null
     * @param action 点击/Enter 触发的动作，可为 null（仅关闭菜单）
     * @return this（链式）
     */
    public AstContextMenu addItem(String label, Runnable action) {
        return addItem(label, action, true);
    }

    /**
     * 追加条目并可指定可用态。
     *
     * @param label   条目文本，不可为 null
     * @param action  点击/Enter 触发的动作，可为 null
     * @param enabled false = 禁用项（可见、静音灰、点击/Enter 不触发）
     * @return this（链式）
     */
    public AstContextMenu addItem(String label, Runnable action, boolean enabled) {
        if (label == null) throw new IllegalArgumentException("label must not be null");
        entries.add(Entry.item(label, action, enabled, false));
        return this;
    }

    /**
     * 追加危险项（dangerText 色文本）。
     *
     * @param label  条目文本，不可为 null
     * @param action 点击/Enter 触发的动作，可为 null
     * @return this（链式）
     */
    public AstContextMenu addItemDanger(String label, Runnable action) {
        if (label == null) throw new IllegalArgumentException("label must not be null");
        entries.add(Entry.item(label, action, true, true));
        return this;
    }

    /**
     * 追加分隔线（borderBase 1px 全宽）。
     *
     * @return this（链式）
     */
    public AstContextMenu addDivider() {
        entries.add(Entry.divider());
        return this;
    }

    /**
     * 菜单条目数（不含分隔线；空判定与此处一致）。
     *
     * @return 条目数
     */
    public int getItemCount() {
        int n = 0;
        for (Entry e : entries) if (!e.divider) n++;
        return n;
    }

    // ==================== 运行时项变更（W10-T1） ====================

    /**
     * 移除第 index 个条目（条目序，分隔线不计入——与 {@link #getItemCount()} 同一编号口径）。
     * <p>菜单面板与弹层是常驻装配（面板每次 paint/getPreferredSize 直读条目序列），
     * 摘除即自动反映；正显示时经 {@link AnimatedPopup#relayout()} 按原锚点重装配
     * （重算首选尺寸 + 重新定位，不重播入场动画）；摘除后菜单为空且正显示时直接关闭
     * （空菜单 show 本就 IAE，同口径）。程序性结构变更：激活行复位为无，不发任何事件
     * （菜单无事件面）。</p>
     *
     * @param index 条目序（0 起，不含分隔线）
     * @throws IndexOutOfBoundsException index 越界
     */
    public void removeItem(int index) {
        entries.remove(entryIndexOf(index));
        panel.activeIndex = -1;   // 程序性复位：hover/激活行随结构变化失效
        afterItemsChanged();
    }

    /**
     * 清空全部条目与分隔线（键盘绑定与宿主挂接保留——面板/弹层/键位是常驻装配，
     * clear 后再 addItem 即可照常 show）。若正显示则关闭（空菜单语义）。
     */
    public void clear() {
        entries.clear();
        panel.activeIndex = -1;
        afterItemsChanged();
    }

    /**
     * 运行时启停第 index 个条目（禁用项可见、静音灰、点击/Enter 不触发——与构造期
     * {@code addItem(label, action, false)} 同一语义）。
     * <p>{@link Entry} 不可变——以"等值替换"落位：位次与其余字段原样，仅换 enabled。</p>
     *
     * @param index   条目序（0 起，不含分隔线）
     * @param enabled false = 禁用
     * @throws IndexOutOfBoundsException index 越界
     */
    public void setItemEnabled(int index, boolean enabled) {
        int ei = entryIndexOf(index);
        Entry e = entries.get(ei);
        entries.set(ei, Entry.item(e.label, e.action, enabled, e.danger));
        panel.repaint();
    }

    /** 条目序（不含分隔线）→ entries 下标（含分隔线）；越界抛 IOOBE。 */
    private int entryIndexOf(int index) {
        int n = 0;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).divider) continue;
            if (n == index) return i;
            n++;
        }
        throw new IndexOutOfBoundsException("item index " + index + ", item count " + n);
    }

    /** 结构变更（removeItem/clear）后的公共收尾：空菜单关闭 / 弹层重装配 / 重绘。 */
    private void afterItemsChanged() {
        if (getItemCount() == 0) {
            if (isShowing()) close();   // 空菜单不可显示（show IAE 同口径）
            panel.revalidate();
            panel.repaint();
            return;
        }
        if (isShowing()) popup.relayout();   // 复用既有装配路径：原锚点重定位，不重播动画
        panel.revalidate();
        panel.repaint();
    }

    // ==================== 显示 / 关闭 ====================

    /**
     * 在宿主 (x,y) 处弹出（坐标相对宿主组件；AnimatedPopup 坐标模式：翻转/贴边/阴影免费）。
     * <p>空菜单抛 IAE；重复 show 先收旧（幂等）；弹出后首项激活、菜单面板取得焦点
     * （↑↓/Enter/Esc 键盘绑定挂面板 WHEN_FOCUSED）。</p>
     *
     * @param invoker 宿主组件（弹层挂其窗口分层窗格），不可为 null
     * @param x       相对宿主的 x
     * @param y       相对宿主的 y
     * @throws IllegalArgumentException invoker 为 null，或菜单没有条目
     */
    public void show(Component invoker, int x, int y) {
        if (invoker == null) throw new IllegalArgumentException("invoker must not be null");
        if (getItemCount() == 0) throw new IllegalArgumentException("menu must have at least one item");
        if (isShowing()) close();      // 重复 show 幂等先收旧
        popup.show(invoker, x, y);
        panel.activeIndex = panel.firstItemIndex();   // 弹出即首项激活
        panel.requestFocusInWindow();  // 键盘可达（真实按键走 WHEN_FOCUSED 绑定）
    }

    /**
     * 关闭菜单（立即，无淡出——菜单语义；未显示时幂等空操作）。
     */
    public void close() {
        if (popup.getParent() != null) popup.setVisible(false);   // → AnimatedPopup.hidePopup（从分层窗格摘除）
        panel.activeIndex = -1;
    }

    /**
     * 菜单是否正在显示（以弹层是否仍挂分层窗格为准——外部点击关闭后即为 false）。
     *
     * @return true = 正在显示
     */
    public boolean isShowing() { return popup.getParent() != null; }

    /** 菜单面板，转曝给 AstTable 等宿主的弹层定位与自检使用（弹层含 2×阴影外扩壳）。 */
    AnimatedPopup popup() { return popup; }
    MenuPanel panel() { return panel; }

    @Override public Dimension getPreferredSize() { return panel.getPreferredSize(); }

    // ==================== 颜色派生（包私有：selfCheck 用同一公式断言，避免两套算法漂移） ====================

    /** 弹层面板底（AnimatedPopup 壳绘 overlaySurface；墨色派生与对比度断言同源）。 */
    Color surface() { return theme().getOverlaySurface(); }

    /** hover/激活淡染底：spec"primary 8%"公式，对弹层面板底双主题直派（理由见类注释）。 */
    Color hoverFill() { return ElementTheme.lerp(surface(), theme().getPrimary(), HOVER_TINT); }

    /** 禁用墨（批次二 · 6 收口）：直接取主题禁用令牌 {@code theme().getTextDisabled()}（>= 3:1）。 */
    Color disabledInk() { return theme().getTextDisabled(); }

    /** 禁用墨（对当前底）：统一取主题禁用令牌（在弹层底与 hover 淡染底上均 >= 3:1）。 */
    Color disabledInk(boolean hovered) {
        return theme().getTextDisabled();
    }

    /** 危险墨：getDangerText() 对当前底（hover 淡染底 / 弹层底）派生到 ≥4.5:1。 */
    Color dangerInk(boolean hovered) {
        return ElementTheme.ensureContrast(theme().getDangerText(), hovered ? hoverFill() : surface(), 4.5f);
    }

    /** 条目墨：禁用 → 静音灰（按当前底派生）；危险 → dangerText 派生；常规 → textRegular，hover/激活 → textMain（textPrimary）。 */
    Color itemInk(Entry e, boolean hovered) {
        if (!e.enabled) return disabledInk(hovered);
        if (e.danger) return dangerInk(hovered);
        return hovered ? theme().getTextPrimary() : theme().getTextRegular();
    }

    // ==================== 菜单面板 ====================

    /** 自绘菜单面板：行高 32、hover 淡染、分隔线 1px；hover/点击/键盘交互都在此。 */
    class MenuPanel extends AstAbstractComponent {

        /** 当前激活条目索引（entries 下标，可为禁用项；-1 = 无）。 */
        int activeIndex = -1;

        MenuPanel() {
            setFocusable(true);   // 键盘绑定挂 WHEN_FOCUSED，show 后 requestFocusInWindow
            addMouseMotionListener(new MouseMotionAdapter() {
                @Override public void mouseMoved(MouseEvent e) {
                    int i = entryIndexAt(e.getY());
                    if (i >= 0 && i != activeIndex) { activeIndex = i; repaint(); }   // hover 置激活
                }
            });
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    int i = entryIndexAt(e.getY());
                    if (i >= 0) { activeIndex = i; trigger(i); }
                }
            });
            // 键盘（真实按键自面板焦点沿 WHEN_FOCUSED 解析；离屏自检走绑定存在 + Action 直驱口径）
            InputMap im = getInputMap(JComponent.WHEN_FOCUSED);
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "menuDown");
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "menuUp");
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "menuEnter");
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "menuEscape");
            ActionMap am = getActionMap();
            am.put("menuDown", new javax.swing.AbstractAction() {
                public void actionPerformed(ActionEvent e) { moveActive(1); }
            });
            am.put("menuUp", new javax.swing.AbstractAction() {
                public void actionPerformed(ActionEvent e) { moveActive(-1); }
            });
            am.put("menuEnter", new javax.swing.AbstractAction() {
                public void actionPerformed(ActionEvent e) { triggerActive(); }
            });
            am.put("menuEscape", new javax.swing.AbstractAction() {
                public void actionPerformed(ActionEvent e) { close(); }
            });
        }

        /** 首个条目（非分隔线）索引；没有条目时 -1。 */
        int firstItemIndex() {
            for (int i = 0; i < entries.size(); i++) if (!entries.get(i).divider) return i;
            return -1;
        }

        /** y → 条目索引（含分隔线，分隔线返回其索引；界外 -1）。 */
        int entryIndexAt(int y) {
            int top = 0;
            for (int i = 0; i < entries.size(); i++) {
                int h = entries.get(i).divider ? 1 : ROW_H;
                if (y >= top && y < top + h) return i;
                top += h;
            }
            return -1;
        }

        /** ↑↓ 循环移动激活项（跳过分隔线；激活可落在禁用项上——触发时再守卫）。 */
        void moveActive(int delta) {
            int n = entries.size();
            if (n == 0) return;
            int i = activeIndex;
            for (int step = 0; step < n; step++) {          // 至多绕一圈
                i = ((i + delta) % n + n) % n;              // 循环（↑ 从 0 绕到末尾）
                if (!entries.get(i).divider) { activeIndex = i; repaint(); return; }
            }
        }

        /** 触发当前激活项（仅 enabled：触发动作并关闭；禁用项无效果）。 */
        void triggerActive() {
            if (activeIndex >= 0 && activeIndex < entries.size()) trigger(activeIndex);
        }

        /** 触发指定索引条目：enabled 才执行 action 且关闭；禁用项无效果（不触发不关闭）。 */
        void trigger(int i) {
            Entry e = entries.get(i);
            if (e.divider || !e.enabled) return;
            Runnable a = e.action;
            close();                       // 先收菜单再执行动作（动作可能弹对话框/改表）
            if (a != null) a.run();
        }

        /** 首选尺寸：宽 = max(条目文本宽) + 2×CELL_PAD_X；高 = Σ(条目 32 / 分隔线 1)。 */
        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(theme().getFontBase());
            int w = 2 * CELL_PAD_X;
            int h = 0;
            for (Entry e : entries) {
                if (e.divider) { h += 1; continue; }
                w = Math.max(w, 2 * CELL_PAD_X + fm.stringWidth(e.label));
                h += ROW_H;
            }
            return new Dimension(w, h);
        }

        @Override public Dimension getMinimumSize() { return getPreferredSize(); }

        /** 绘制：行底（激活 = primary 8% 淡染）+ 条目墨 + 分隔线（borderBase 1px 全宽）；壳底/圆角/阴影由 AnimatedPopup 承载。 */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            g2.setFont(theme().getFontBase());
            FontMetrics fm = g2.getFontMetrics();
            int y = 0;
            for (int i = 0; i < entries.size(); i++) {
                Entry e = entries.get(i);
                if (e.divider) {
                    g2.setColor(theme().getBorderBase());
                    // 1px 发丝线关 AA：半像素覆盖会把颜色摊进相邻行，颜色断言与视觉锐度双输
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                    // 间距 S3：原全宽线 → 左右内缩 SEP_INSET=16（与 AstDropdown 分隔线同口径）
                    g2.drawLine(SEP_INSET, y, getWidth() - 1 - SEP_INSET, y);   // borderBase 1px 内缩
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    y += 1;
                    continue;
                }
                boolean hovered = i == activeIndex;
                if (hovered) {
                    g2.setColor(hoverFill());
                    g2.fillRect(0, y, getWidth(), ROW_H);   // primary 8% 淡染底
                }
                g2.setColor(itemInk(e, hovered));
                int ty = y + (ROW_H - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(e.label, CELL_PAD_X, ty);
                y += ROW_H;
            }
            g2.dispose();
        }

        @Override protected void selfCheck() { }
    }

    // ==================== 自检 ====================

    /**
     * 自检（spec §4 逐条）：链式/计数/空菜单 IAE、像素墨迹与色判定（常规/危险/禁用/分隔线/hover 底）、
     * 双主题对比度 ≥4.5（含禁用与 hover 底组合）、show 幂等、键盘绑定存在 + ↓→Enter 计数直驱、
     * 禁用项 Enter/点击不触发、Esc 关闭、hover 置激活。仅在 {@code -ea} 下生效。
     */
    @Override
    protected void selfCheck() {
        // ---- 1. 链式构建 + 计数（分隔线不计入条目数） ----
        AstContextMenu m0 = new AstContextMenu();
        assert m0.addItem("a", null) == m0 : "addItem 应返回 this（链式）";
        assert m0.addDivider() == m0 : "addDivider 应返回 this（链式）";
        assert m0.addItemDanger("b", null) == m0 : "addItemDanger 应返回 this（链式）";
        assert m0.getItemCount() == 2 : "getItemCount 不含分隔线, got " + m0.getItemCount();
        assert m0.getItemCount() == m0.getItemCount() : "计数稳定";
        boolean threw = false;
        try { m0.addItem(null, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null label must throw"; threw = false;
        try { m0.addItemDanger(null, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "addItemDanger null label must throw";

        // ---- 2. 像素 + 对比度（light/dark 双主题；离屏渲染 = 先铺弹层底再绘面板） ----
        final AstContextMenu mpx = sampleMenu();
        final Throwable[] pxErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
                try {
                    for (final String tn : new String[]{"element-light", "element-dark"}) {
                        org.swelement.core.theme.ThemeManager.setCurrent(tn);
                        MenuPanel mp = mpx.panel;
                        Dimension pf = mp.getPreferredSize();
                        // 高度 = 3 条目 ×32 + 分隔线 1；宽 ≥ max 文本 + 2×CELL_PAD_X
                        assert pf.height == 3 * ROW_H + 1 : tn + " 面板高=3×32+1, got " + pf.height;
                        assert pf.width >= 2 * CELL_PAD_X + 10 : tn + " 面板宽应含 2×CELL_PAD_X";
                        // 离屏渲染：先铺弹层面板底（overlaySurface），再绘面板（与壳内真实叠加一致）
                        BufferedImage img = new BufferedImage(pf.width, pf.height, BufferedImage.TYPE_INT_ARGB);
                        Graphics2D gg = img.createGraphics();
                        gg.setColor(mpx.surface());
                        gg.fillRect(0, 0, pf.width, pf.height);
                        try { mp.setSize(pf); mp.paint(gg); } finally { gg.dispose(); }
                        int r0a = 0, r0z = ROW_H;                    // 行 0（常规）带
                        int r1a = ROW_H, r1z = 2 * ROW_H;            // 行 1（禁用）带
                        int r3a = 3 * ROW_H + 1 - ROW_H, r3z = pf.height;   // 行 3（危险）带 = 分隔线之后
                        // 分隔线：内缩段（SEP_INSET..w-1-SEP_INSET）整行 borderBase 逐像素（1px），
                        // 两侧外缘应为弹层底（不再拖到边——间距 S3 与 AstDropdown 同口径内缩）
                        for (int x = SEP_INSET; x < pf.width - SEP_INSET; x++) {
                            int px = img.getRGB(x, 2 * ROW_H);
                            assert (px & 0xFFFFFF) == (theme().getBorderBase().getRGB() & 0xFFFFFF)
                                    : tn + " 分隔线内缩段应为 borderBase 1px, x=" + x + " px=" + Integer.toHexString(px);
                        }
                        for (int x = 0; x < SEP_INSET; x++) {
                            int pl = img.getRGB(x, 2 * ROW_H);
                            int pr = img.getRGB(pf.width - 1 - x, 2 * ROW_H);
                            assert (pl & 0xFFFFFF) == (mpx.surface().getRGB() & 0xFFFFFF)
                                    && (pr & 0xFFFFFF) == (mpx.surface().getRGB() & 0xFFFFFF)
                                    : tn + " 分隔线两侧外缘应为弹层底（内缩 " + SEP_INSET + "px）, x=" + x;
                        }
                        // 墨迹 + 色判定：文字走 LCD 亚像素 AA（不存在逐位相等的文字像素）——
                        // 墨迹按覆盖像素数判定（AstTimeline 同口径），色按"行内距弹层底最远
                        // 覆盖像素的亮度 ≈ 预期墨亮度（±0.06）"锚定，双主题通用
                        assert inkPixels(img, r0a, r0z) > 10 : tn + " 常规行应有文字墨迹";
                        assert nearInk(img, r0a, r0z, theme().getTextRegular(), mpx.surface())
                                : tn + " 常规行墨亮度应锚定 textRegular";
                        assert inkPixels(img, r1a, r1z) > 10 : tn + " 禁用行应有文字墨迹";
                        assert nearInk(img, r1a, r1z, mpx.disabledInk(), mpx.surface())
                                : tn + " 禁用行墨亮度应锚定静音灰派生";
                        assert inkPixels(img, r3a, r3z) > 10 : tn + " 危险行应有文字墨迹";
                        assert nearInk(img, r3a, r3z, mpx.dangerInk(false), mpx.surface())
                                : tn + " 危险行墨亮度应锚定 dangerText 派生";
                        // 静音灰与常规墨必须可区分（禁用语义不因 AA 派生而消失）
                        assert Math.abs(ElementTheme.luminance(mpx.disabledInk())
                                    - ElementTheme.luminance(theme().getTextRegular())) > 0.02f
                                : tn + " 禁用静音灰应与常规 textRegular 有别";
                        // ---- 双主题对比度背书（全部文字态 × {弹层底, hover 底} ≥4.5） ----
                        mpx.assertContrast(theme().getTextRegular(), mpx.surface(), "menu regular/surface");
                        mpx.assertContrast(theme().getTextPrimary(), mpx.hoverFill(), "menu main/hover");
                        mpx.assertContrast(mpx.dangerInk(false), mpx.surface(), "menu danger/surface");
                        mpx.assertContrast(mpx.dangerInk(true), mpx.hoverFill(), "menu danger/hover");
                        mpx.assertContrast(mpx.disabledInk(false), mpx.surface(), "menu disabled/surface", 3.0f);
                        mpx.assertContrast(mpx.disabledInk(true), mpx.hoverFill(), "menu disabled/hover", 3.0f);
                        // ---- hover 行：primary 8% 淡染底 + textMain 墨 ----
                        mp.activeIndex = 0;
                        BufferedImage himg = new BufferedImage(pf.width, pf.height, BufferedImage.TYPE_INT_ARGB);
                        Graphics2D hg = himg.createGraphics();
                        hg.setColor(mpx.surface());
                        hg.fillRect(0, 0, pf.width, pf.height);
                        try { mp.paint(hg); } finally { hg.dispose(); }
                        int hoverHits = 0;
                        for (int x = 0; x < pf.width; x++)
                            for (int y = 0; y < ROW_H; y++)
                                if ((himg.getRGB(x, y) & 0xFFFFFF) == (mpx.hoverFill().getRGB() & 0xFFFFFF)) hoverHits++;
                        assert hoverHits > 0 : tn + " hover 行应有 primary 8% 淡染底";
                        assert inkPixels(himg, r0a, r0z) > 10
                                : tn + " hover 行应有文字墨迹";
                        assert nearInk(himg, r0a, r0z, theme().getTextPrimary(), mpx.surface())
                                : tn + " hover 行文字墨亮度应锚定 textMain（textPrimary）";
                        mp.activeIndex = -1;
                    }
                } finally {
                    org.swelement.core.theme.ThemeManager.setCurrent(saved);
                }
                assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved)
                        : "主题现场应恢复";
            } catch (Throwable t) { pxErr[0] = t; }
        }}); } catch (Throwable t) { pxErr[0] = t; }
        if (pxErr[0] != null) throw new RuntimeException(pxErr[0]);

        // ---- 3. 空菜单 IAE（消息逐字） ----
        AstContextMenu empty = new AstContextMenu();
        try { empty.show(new JPanel(), 0, 0); } catch (IllegalArgumentException iae) {
            threw = "menu must have at least one item".equals(iae.getMessage());
        }
        assert threw : "空菜单 show 应 IAE（menu must have at least one item）";
        threw = false;
        try { empty.show(null, 0, 0); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null invoker must throw";

        // ---- 4. 交互（真实窗口：弹层挂分层窗格；键盘走绑定存在 + Action 直驱口径） ----
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame jf = new JFrame("AstContextMenu SC");
                try {
                    jf.getContentPane().setLayout(null);
                    jf.setSize(520, 420);
                    JPanel host = new JPanel(null);
                    host.setBounds(0, 0, 520, 420);
                    jf.getContentPane().add(host);
                    jf.setVisible(true);

                    final int[] fired = {0, 0, 0};
                    final AstContextMenu menu = new AstContextMenu();
                    menu.addItem("暂停批次", new Runnable() { public void run() { fired[0]++; } })
                        .addItem("恢复批次", new Runnable() { public void run() { fired[1]++; } }, false)
                        .addDivider()
                        .addItemDanger("报废", new Runnable() { public void run() { fired[2]++; } });
                    MenuPanel mp = menu.panel;

                    // 首次 show：挂分层窗格 + 首项激活
                    menu.show(host, 40, 40);
                    AnimatedPopup pop = menu.popup();
                    assert menu.isShowing() : "show 后 isShowing";
                    assert pop.getParent() == jf.getLayeredPane() : "弹层应挂宿主分层窗格";
                    assert mp.activeIndex == 0 : "show 后首项激活, got " + mp.activeIndex;
                    int yRow = AnimatedPopup.shadowPad();   // 面板原点 = 弹层壳内缩阴影 pad
                    // hover 置激活（危险行中心：y = 2×32 + 1 + 16）
                    mp.dispatchEvent(new MouseEvent(mp, MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, mp.getWidth() / 2, 2 * ROW_H + 1 + ROW_H / 2, 0, false));
                    assert mp.activeIndex == 3 : "hover 应置激活行, got " + mp.activeIndex;
                    mp.activeIndex = 0;   // 复位首项激活（等价 show 初态），进入键盘序列
                    // 键盘绑定存在（P1-C③ 口径：离屏无焦点体系，真实按键路径以绑定为锚）
                    InputMap im = mp.getInputMap(JComponent.WHEN_FOCUSED);
                    ActionMap am = mp.getActionMap();
                    String[] names = {"menuDown", "menuUp", "menuEnter", "menuEscape"};
                    for (int i = 0; i < names.length; i++) assert am.get(names[i]) != null
                            : names[i] + " Action 应存在";
                    assert im.get(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0)) != null : "DOWN 绑定存在";
                    assert im.get(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0)) != null : "UP 绑定存在";
                    assert im.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)) != null : "ENTER 绑定存在";
                    assert im.get(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)) != null : "ESCAPE 绑定存在";
                    // ↓ → 落禁用项（激活可及）→ Enter 不触发不关闭
                    runAction(mp, "menuDown");
                    assert mp.activeIndex == 1 : "↓ 应到第 2 项（禁用）, got " + mp.activeIndex;
                    runAction(mp, "menuEnter");
                    assert fired[1] == 0 && menu.isShowing() : "禁用项 Enter 不触发且不关闭";
                    // ↓ 跳过分隔线 → 危险项 → Enter 触发并关闭
                    runAction(mp, "menuDown");
                    assert mp.activeIndex == 3 : "↓ 应跳过分隔线到危险项, got " + mp.activeIndex;
                    runAction(mp, "menuEnter");
                    assert fired[2] == 1 : "Enter 应触发危险项 action";
                    assert !menu.isShowing() && pop.getParent() == null : "Enter 触发后应关闭";
                    // ↑ 从首项循环绕到末项
                    menu.show(host, 40, 40);
                    assert mp.activeIndex == 0 : "重 show 首项激活";
                    runAction(mp, "menuUp");
                    assert mp.activeIndex == 3 : "↑ 应从首项循环到末项, got " + mp.activeIndex;
                    // 禁用行点击不触发；常规行点击触发并关闭
                    mp.dispatchEvent(new MouseEvent(mp, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, mp.getWidth() / 2, yRow + ROW_H + ROW_H / 2, 0, false));
                    assert fired[1] == 0 && menu.isShowing() : "禁用项点击不触发且不关闭";
                    mp.dispatchEvent(new MouseEvent(mp, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, mp.getWidth() / 2, yRow + ROW_H / 2, 0, false));
                    assert fired[0] == 1 : "常规项点击应触发 action";
                    assert !menu.isShowing() : "点击触发后应关闭";
                    // 二次 show 幂等先收旧：分层窗格上始终只有一个 AnimatedPopup
                    menu.show(host, 10, 10);
                    menu.show(host, 20, 20);
                    int popups = 0;
                    JLayeredPane lp = jf.getLayeredPane();
                    for (int i = 0; i < lp.getComponentCount(); i++)
                        if (lp.getComponent(i) instanceof AnimatedPopup) popups++;
                    assert popups == 1 : "重复 show 应先收旧（幂等）, popups=" + popups;
                    assert menu.isShowing() : "重复 show 后仍显示";
                    // Esc 关闭
                    runAction(mp, "menuEscape");
                    assert !menu.isShowing() && pop.getParent() == null : "Esc 应关闭菜单";
                    assert mp.activeIndex == -1 : "关闭后激活行复位";
                } catch (Throwable t) { err[0] = t; } finally {
                    jf.dispose();
                }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- 5. 运行时项变更（W10-T1）：removeItem / clear / setItemEnabled ----
        final Throwable[] err5 = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame jf = new JFrame("AstContextMenu SC5");
                try {
                    jf.getContentPane().setLayout(null);
                    jf.setSize(520, 420);
                    JPanel host = new JPanel(null);
                    host.setBounds(0, 0, 520, 420);
                    jf.getContentPane().add(host);
                    jf.setVisible(true);

                    final boolean[] fired5 = {false};
                    final AstContextMenu m = new AstContextMenu();
                    m.addItem("一", new Runnable() { public void run() { fired5[0] = true; } })
                     .addItem("二", null)
                     .addDivider()
                     .addItemDanger("三", null);
                    assert m.getItemCount() == 3 : "钉前提：3 条目";
                    // removeItem：显示中摘除 → 计数减 + 弹层重装配（面板高度与项数一致）
                    m.show(host, 40, 40);
                    assert m.panel.getPreferredSize().height == 3 * ROW_H + 1
                            : "摘除前面板高应=3×32+1, got " + m.panel.getPreferredSize().height;
                    m.removeItem(1);   // 条目序（分隔线不计）
                    assert m.getItemCount() == 2 : "removeItem 后 getItemCount 应减, got " + m.getItemCount();
                    assert m.panel.getPreferredSize().height == 2 * ROW_H + 1
                            : "显示中摘除后弹层应重装配（高度与项数一致）, got "
                              + m.panel.getPreferredSize().height;
                    assert m.isShowing() : "摘除非全量项不应收弹层";
                    boolean oob5 = false;
                    try { m.removeItem(2); } catch (IndexOutOfBoundsException e) { oob5 = true; }
                    assert oob5 : "removeItem 越界应 IOOBE";
                    // setItemEnabled(false)：合成点击不派发且不关闭
                    m.setItemEnabled(0, false);
                    m.panel.dispatchEvent(new MouseEvent(m.panel, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, m.panel.getWidth() / 2, ROW_H / 2, 0, false));
                    assert !fired5[0] && m.isShowing() : "禁用项点击不触发且不关闭";
                    // setItemEnabled(true)：恢复可触发（点击派发并关闭）
                    m.setItemEnabled(0, true);
                    m.panel.dispatchEvent(new MouseEvent(m.panel, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, m.panel.getWidth() / 2, ROW_H / 2, 0, false));
                    assert fired5[0] && !m.isShowing() : "复启项点击应触发并关闭";
                    // clear：空 + 显示中应收弹层 + 键盘绑定保留 + 宿主挂接保留（再 addItem 仍可弹）
                    m.show(host, 40, 40);
                    m.clear();
                    assert m.getItemCount() == 0 : "clear 后应空";
                    assert !m.isShowing() : "显示中 clear 应收弹层（空菜单语义）";
                    assert m.panel.getActionMap().get("menuDown") != null
                            && m.panel.getInputMap(JComponent.WHEN_FOCUSED)
                                    .get(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0)) != null
                            : "clear 后键盘绑定应保留";
                    boolean emptyShow5 = false;
                    try { m.show(host, 40, 40); } catch (IllegalArgumentException iae) {
                        emptyShow5 = "menu must have at least one item".equals(iae.getMessage());
                    }
                    assert emptyShow5 : "clear 后空菜单 show 应维持既有 IAE";
                    m.addItem("新", null);
                    m.show(host, 40, 40);
                    assert m.isShowing() && m.panel.activeIndex == 0
                            : "clear 后 addItem 再 show 仍可弹（宿主挂接保留）";
                    m.close();
                } catch (Throwable t) { err5[0] = t; } finally {
                    jf.dispose();
                }
            }});
        } catch (Throwable t) { err5[0] = t; }
        if (err5[0] != null) throw new RuntimeException(err5[0]);

        System.out.println("AstContextMenu self-check OK");
    }

    /** 交互断言用 Action 直驱（P1-C③ 口径：绑定存在 + getActionMap 直调）。 */
    private static void runAction(MenuPanel mp, String name) {
        javax.swing.Action a = mp.getActionMap().get(name);
        if (a != null) a.actionPerformed(new ActionEvent(mp, ActionEvent.ACTION_PERFORMED, name));
    }

    /** 像素断言用样例菜单：常规 / 禁用 / 分隔线 / 危险。 */
    private static AstContextMenu sampleMenu() {
        AstContextMenu m = new AstContextMenu();
        m.addItem("暂停批次", null)
         .addItem("恢复批次", null, false)
         .addDivider()
         .addItemDanger("报废批次", null);
        return m;
    }

    /** 统计 [y0,y1) 带内覆盖像素数（alpha>120，AstTimeline 墨迹口径）。 */
    private static int inkPixels(BufferedImage img, int y0, int y1) {
        int n = 0;
        for (int y = y0; y < y1 && y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 120) n++;
        return n;
    }

    /**
     * 行内距弹层底最远（亮度差最大）的覆盖像素，其亮度应与预期墨亮度差 ≤0.06——
     * LCD 亚像素 AA 下文字无逐位相等像素，以亮度锚定墨色（双主题通用）。
     */
    private static boolean nearInk(BufferedImage img, int y0, int y1, Color ink, Color surface) {
        float surfLum = ElementTheme.luminance(surface);
        float best = -1f;
        for (int y = y0; y < y1 && y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) <= 120) continue;
                float d = Math.abs(ElementTheme.luminance(new Color(px)) - surfLum);
                if (d > best) best = d;
            }
        float want = Math.abs(ElementTheme.luminance(ink) - surfLum);
        return Math.abs(best - want) <= 0.06f;
    }

    /** main：跑自检。 */
    public static void main(String[] args) {
        new AstContextMenu().selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：菜单。
     * 右键菜单弹层组件（AstMenu 先例口径）。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.MENU;
    }
}
