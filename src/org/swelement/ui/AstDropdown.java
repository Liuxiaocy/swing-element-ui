package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.event.ActionListener;
import java.util.ArrayList;

/**
 * 下拉菜单组件 — 包装一个按钮作为 invoker，点击展开/收起菜单项。
 * 支持 BELOW/ABOVE/LEFT/RIGHT 四个方向（默认 BELOW）。
 * 菜单项支持 hover 高亮，8 项以内显示为纯列表；≥9 项自动包裹 JScrollPane。
 * 用法：
 *   AstDropdown.Item[] items = new AstDropdown.Item[]{
 *       new AstDropdown.Item("添加", e -&gt; addAction()),
 *       new AstDropdown.Item("删除", e -&gt; deleteAction()),
 *       new AstDropdown.Item("导出", null),
 *   };
 *   AstDropdown dd = new AstDropdown("操作菜单", items);
 *   frame.add(dd);
 */
public class AstDropdown extends AstInteractiveComponent {
    /**
     * 下拉菜单项数据模型。
     * <p>
     * 每个菜单项由标签文字和可选的动作监听器组成。
     */
    public static final class Item {
        /** 菜单项标签文字。 */
        public final String label;
        /** 菜单项点击时执行的动作（可为 null，表示不可点击的占位项）。 */
        public final ActionListener action;

        /**
         * 构造菜单项。
         *
         * @param label  标签文字，不能为 null
         * @param action 点击动作（可为 null）
         * @throws IllegalArgumentException 当 label 为 null 时
         */
        public Item(String label, ActionListener action) {
            if (label == null) throw new IllegalArgumentException("label must not be null");
            this.label = label; this.action = action;
        }
    }

    /** 触发按钮（invoker），点击后展开/收起菜单。 */
    private final AstButton invoker;
    /** 动画弹出层，管理菜单的显示/隐藏动画。 */
    private final AnimatedPopup popup;
    /** 菜单展开方向。 */
    private final AnimatedPopup.Direction dir;
    /** 菜单项数组（防御性拷贝）。 */
    private final Item[] items;
    /** 菜单内容滚动面板（viewport）。 */
    private final JPanel scrollView; // viewport (Box Y layout of ItemRows)
    /** 菜单项行列表。 */
    private final ArrayList<ItemRow> rows;
    /** 菜单是否处于展开状态。 */
    private boolean open;
    /** 键盘导航高亮行（rows 下标；-1 = 无。W11-T2，AstContextMenu activeIndex 同语义）。 */
    int activeRow = -1;
    /** 每行高度（像素）。评审批 D：36→32（S-12 选项行高档）。 */
    private static final int ROW_H = 32;
    /** 菜单项行左右内距（间距 S3/R1：14→16 = getSpaceMd() 尺码档，静态常量直取）。 */
    private static final int ROW_PAD_X = 16;
    /** 弹层面板上下留白（间距 S3：6→8 = getSpaceSm() 尺码档；左右 0——行自带左右内距）。 */
    private static final int PANEL_VPAD = 8;
    /** 分隔线相对弹层左右边的内缩（间距 S3/R1：12→16 = getSpaceMd() 尺码档，与行内距同值对齐）。 */
    private static final int SEP_INSET = 16;
    /** 可见行数上限，超出后自动包裹 JScrollPane。 */
    private static final int MAX_VISIBLE = 8;

    /**
     * 创建下拉菜单，默认向下展开。
     *
     * @param invokerLabel 触发按钮上的文字
     * @param items        菜单项数组，至少包含一个元素
     */
    public AstDropdown(String invokerLabel, Item[] items) { this(invokerLabel, items, AnimatedPopup.Direction.BELOW); }

    /**
     * 创建指定展开方向的下拉菜单。
     *
     * @param invokerLabel 触发按钮上的文字
     * @param items        菜单项数组，至少包含一个元素
     * @param dir          展开方向
     * @throws IllegalArgumentException 当参数为 null 或 items 为空时
     */
    public AstDropdown(String invokerLabel, Item[] items, AnimatedPopup.Direction dir) {
        if (invokerLabel == null) throw new IllegalArgumentException("invokerLabel must not be null");
        if (items == null) throw new IllegalArgumentException("items array must not be null");
        if (items.length == 0) throw new IllegalArgumentException("items array must have at least one entry");
        if (dir == null) throw new IllegalArgumentException("direction must not be null");
        for (Item it : items) if (it == null) throw new IllegalArgumentException("item must not be null");
        this.items = items.clone(); // defensive copy
        this.dir = dir;
        // 评审批 D：触发器「▾」文本字符箭头 → AstButton 右置矢量 caret 图标
        //（与 AstSelect 手绘矢量箭头风格统一；AstButton 对 AstIcon 自动跟随按钮前景色）
        this.invoker = new AstButton(invokerLabel, AstButton.Type.PRIMARY, false);
        this.invoker.setIcon(new AstIcon(AstIcon.Type.CARET_DOWN, Color.WHITE, 16));
        this.invoker.setIconPosition(AstButton.IconSide.RIGHT);
        this.popup = new AnimatedPopup();
        // 菜单内容与弹层边缘留白（间距 S3：上下 6→8 = getSpaceSm()，菜单项不贴弹层顶/底边）：
        // 左/右为 0 —— 菜单项行自带 16px 左右内距（ROW_PAD_X）。
        popup.getContent().setBorder(BorderFactory.createEmptyBorder(PANEL_VPAD, 0, PANEL_VPAD, 0));
        popup.setDismissListener(new Runnable() { public void run() {
            open = false;
            setKbdActive(-1);   // 外部点击/Esc 关闭收口：键盘高亮复位（W11-T2）
        }});
        this.scrollView = new JPanel();
        scrollView.setLayout(new BoxLayout(scrollView, BoxLayout.Y_AXIS));
        scrollView.setOpaque(false);
        // W11-T2 弹层键盘导航（AstContextMenu MenuPanel 装载段照抄形态：WHEN_FOCUSED 绑定 +
        // ActionMap 动作；show 后 scrollView 取得焦点）：↑↓ 循环移高亮、ENTER 触发+收起、ESC 收起。
        // 弹层关闭键位不变——绑定只在 scrollView 持有焦点时解析（仅 showDropdown 后发生），
        // 关闭态焦点在 invoker（AstButton 既有 Space/Enter 激活），容器不参与 Tab 顺序。
        scrollView.setFocusable(true);
        InputMap kbdIm = scrollView.getInputMap(JComponent.WHEN_FOCUSED);
        kbdIm.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "astdd-down");
        kbdIm.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "astdd-up");
        kbdIm.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "astdd-enter");
        kbdIm.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "astdd-esc");
        ActionMap kbdAm = scrollView.getActionMap();
        kbdAm.put("astdd-down", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { if (open) moveActive(1); }
        });
        kbdAm.put("astdd-up", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { if (open) moveActive(-1); }
        });
        kbdAm.put("astdd-enter", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { triggerActive(); }
        });
        kbdAm.put("astdd-esc", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { hideDropdown(); }
        });
        this.rows = new ArrayList<ItemRow>(items.length);
        for (Item it : items) {
            ItemRow row = new ItemRow(it);
            rows.add(row);
            scrollView.add(row);
            // separator: thin BORDER_BASE line between rows
            if (rows.size() < items.length) scrollView.add(new Separator());
        }
        // M3-14 无障碍基础：菜单弹层容器 AccessibleName = 触发器标题（invoker 按钮
        // 自身已由 AstButton 以文字设名；行项不逐项设——JLabel 子项天然可读）
        scrollView.getAccessibleContext().setAccessibleName(invokerLabel);
        AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
        // Invoker click = toggle
        final ActionListener toggleL = new ActionListener() { public void actionPerformed(ActionEvent e) { toggle(); }};
        this.invoker.addActionListener(toggleL);
        // Layout: invoker fills AstDropdown's size; simple BorderLayout; AstDropdown preferred size = button's pref
        setLayout(new BorderLayout());
        add(invoker, BorderLayout.CENTER);
    }

    /**
     * 禁用级联（审核 F13）：Swing {@code setEnabled} 不传染子组件——不级联则
     * {@code setEnabled(false)} 后 invoker 仍可点击展开菜单。
     */
    @Override
    public void setEnabled(boolean en) {
        super.setEnabled(en);
        invoker.setEnabled(en);
    }

    /**
     * 容器自身不参与 Tab 顺序：触发器由内部 AstButton 承担焦点与键盘激活，
     * 否则 Tab 会先后停在 AstDropdown 与内部按钮上，产生两个焦点位。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        setFocusable(false);
    }

    /**
     * 下拉菜单不是切换型控件：开合状态由 open 字段维护，selected 无意义。
     */
    @Override
    protected boolean isToggleMode() { return false; }

    /**
     * 手动展开下拉菜单。
     * 如果菜单已展开则不执行任何操作。
     * <p>W11-T2 键盘可达性：展开后首项高亮（activeRow = 首个可导航行，AstContextMenu
     * 「弹出即首项激活」同款）且菜单面板取得焦点（↑↓/Enter/Esc 键盘绑定挂面板
     * WHEN_FOCUSED）。</p>
     */
    public void showDropdown() {
        if (open) return;
        open = true;
        updatePopupPrefSize();
        popup.show(this, dir);
        setKbdActive(firstNavigableRow());   // 弹出即首项高亮
        focusMenuWhenShown();                // 键盘可达（真实按键走 WHEN_FOCUSED 绑定）
    }

    /**
     * 弹层面板聚焦（W11-T2）：开场快照动画期间 content 被临时隐藏（AnimatedPopup
     * {@code beginOpen} 语义——快照期 {@code isSnapshotAnimating()==true}），隐藏组件
     * 不可聚焦，立即 {@code requestFocusInWindow} 必然失败——invokeLater 轮询至快照
     * 结束再请求焦点；期间弹层被关闭（{@code !open}）则放弃。
     */
    private void focusMenuWhenShown() {
        if (!open) return;
        if (popup.isSnapshotAnimating()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() { focusMenuWhenShown(); } });
            return;
        }
        scrollView.requestFocusInWindow();
    }

    /**
     * 手动收起下拉菜单（带滑出动画）。
     * 如果菜单已收起则不执行任何操作。收起时键盘高亮复位（activeRow = -1）。
     */
    public void hideDropdown() {
        if (!open) return;
        open = false;
        setKbdActive(-1);
        popup.hideWithAnimation(null);
    }

    /** 切换下拉菜单的展开/收起状态。 */
    public void toggle() { if (open) hideDropdown(); else showDropdown(); }

    /** 查询下拉菜单是否处于展开状态。
     * @return 若下拉菜单处于展开状态返回 {@code true}，否则返回 {@code false}
     */
    public boolean isOpen() { return open; }

    /**
     * 首个可导航行索引（W11-T2 键盘导航；无可导航行时 -1）。
     */
    private int firstNavigableRow() {
        for (int i = 0; i < rows.size(); i++) if (isRowNavigable(i)) return i;
        return -1;
    }

    /**
     * 键盘导航行可达性（T3 禁用概念接入点）：当前全部行可导航。T3 引入禁用项时在本方法
     * 返回 false（或在子类覆写），{@link #moveActive(int)} 的循环移动将自动跳过禁用行
     * （AstContextMenu.moveActive 跳分隔线同构）——本任务不实现禁用语义。
     *
     * @param i rows 下标
     * @return 该行是否可被键盘高亮
     */
    boolean isRowNavigable(int i) { return true; }

    /**
     * ↑↓ 循环移动键盘高亮（跳过不可导航行；AstContextMenu.moveActive 同款循环语义）。
     * 高亮视觉复用行的既有 hover 通道（goTo 1f/0f——与鼠标 hover 同一绘制路径与对比度口径）。
     *
     * @param delta 移动方向（1 = ↓，-1 = ↑）
     */
    private void moveActive(int delta) {
        int n = rows.size();
        if (n == 0) return;
        int i = activeRow;
        for (int step = 0; step < n; step++) {          // 至多绕一圈
            i = ((i + delta) % n + n) % n;              // 循环（↑ 从 0 绕到末尾）
            if (isRowNavigable(i)) { setKbdActive(i); return; }
        }
    }

    /**
     * 置键盘高亮行（i = -1 复位）：旧行 hover 通道回落、新行淡入（同一绘制路径）。
     *
     * @param i rows 下标（-1 = 无高亮）
     */
    private void setKbdActive(int i) {
        if (i == activeRow) return;
        if (activeRow >= 0 && activeRow < rows.size()) rows.get(activeRow).setKbdHover(false);
        activeRow = i;
        if (i >= 0 && i < rows.size()) rows.get(i).setKbdHover(true);
    }

    /**
     * 触发当前键盘高亮行（ENTER）：执行菜单项动作并收起菜单（ItemRow.mousePressed
     * 同一契约——action 为 null 的占位项仅收起不触发）。
     */
    private void triggerActive() {
        if (!open) return;
        int i = activeRow;
        if (i < 0 || i >= rows.size()) return;
        Item it = rows.get(i).item;
        if (it.action != null) {
            it.action.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, it.label));
        }
        hideDropdown();
    }

    /**
     * 设置触发按钮文字（不含下拉箭头后缀）。
     *
     * @param s 新的触发按钮文字，不能为 null
     * @throws IllegalArgumentException 当 s 为 null 时
     */
    public void setInvokerText(String s) {
        if (s == null) throw new IllegalArgumentException("invoker text must not be null");
        invoker.setText(s);
        // M3-14：标题变化联动菜单弹层容器 AccessibleName
        scrollView.getAccessibleContext().setAccessibleName(s);
    }

    /**
     * 获取触发按钮文字（不含下拉箭头后缀）。
     *
     * @return 触发按钮文字
     */
    public String getInvokerText() {
        return invoker.getText(); // 矢量 caret 为图标，不再拼在文字里（评审批 D）
    }

    @Override public Dimension getPreferredSize() { return invoker.getPreferredSize(); }
    @Override public Dimension getMinimumSize() { return invoker.getMinimumSize(); }

    /**
     * 更新弹出菜单的首选尺寸。
     * <p>
     * 宽度跟随内容：菜单项首选宽（label + 左右 14px 内距）超过触发器宽度时按内容加宽，
     * 否则长菜单项文字被截断（用户反馈「内容文字被截断、没有根据内容调整大小」）。
     * 当菜单项超过 {@link #MAX_VISIBLE} 个时自动包裹 JScrollPane（限高加在滚动面板上）。
     * <p>
     * <b>注意</b>：不得对 popup 本身 {@code setPreferredSize} ——
     * {@link AnimatedPopup#show} 把弹层首选尺寸当作「含 2×阴影外扩」的总 bounds 使用，
     * 显式设置会把内容区每边压缩 {@code AnimatedPopup.shadowPad()}（=8px），
     * 造成文字右/下截断。上下 6px 留白由构造器里的内容边框给出，
     * 弹层总尺寸由布局自动累加（内容首选尺寸 + 边框 insets + 阴影外扩）。
     */
    private void updatePopupPrefSize() {
        int invokerW = Math.max(140, getWidth());
        invokerW = Math.min(360, invokerW);
        int maxRowW = 0;
        for (ItemRow r : rows) maxRowW = Math.max(maxRowW, r.getPreferredSize().width);
        int w = Math.max(invokerW, maxRowW);
        int totalRows = rows.size();
        // add separators: totalRows - 1 of 1px each
        int separators = Math.max(0, totalRows - 1);
        int viewH = totalRows * ROW_H + separators;
        boolean useScroll = totalRows > MAX_VISIBLE;
        int visibleH = useScroll ? (MAX_VISIBLE * ROW_H + (MAX_VISIBLE-1)) : viewH;
        // popup content: if scroll wrap scrollView in JScrollPane; if not, add scrollView directly.
        Container cc = popup.getContent();
        cc.removeAll();
        if (useScroll) {
            JScrollPane sp = new JScrollPane(scrollView, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            sp.setBorder(null); sp.setOpaque(false);
            sp.getViewport().setOpaque(false);
            sp.setPreferredSize(new Dimension(w, visibleH));
            cc.add(sp, BorderLayout.CENTER);
        } else {
            scrollView.setPreferredSize(new Dimension(w, visibleH));
            cc.add(scrollView, BorderLayout.CENTER);
        }
    }

    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 菜单项之间的分隔线组件。
     * 1px 高的水平线条，颜色为 BORDER_BASE。
     */
    private final class Separator extends AstDisplayComponent {
        Separator() { }
        @Override public Dimension getPreferredSize() { return new Dimension(10, 1); }
        @Override public Dimension getMinimumSize() { return getPreferredSize(); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 1); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            g2.setColor(theme().getBorderBase());
            g2.drawLine(SEP_INSET, 0, Math.max(SEP_INSET + 1, getWidth() - SEP_INSET), 0);
            g2.dispose();
        }
        @Override protected void selfCheck() { }
    }

    /**
     * 单个菜单项行组件。
     * <p>
     * 支持 hover 高亮动画（PRIMARY 色淡入），点击执行菜单项动作并自动收起菜单。
     * 不维持 selected 状态（非切换型控件）。
     */
    final class ItemRow extends AstInteractiveComponent {
        final Item item;
        private final JLabel lbl;

        ItemRow(final Item item) {
            this.item = item;
            setLayout(new BorderLayout());
            anim.register("hover", theme().getAnimFast(), Easing::easeInOut);
            setFont(theme().getFontSmall()); // S-9：菜单行文字走主题字体（原 LAF 字体），small 档 14
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) {
                    if (isEnabled()) { anim.stop("hover"); anim.goTo("hover", 1f); }
                }
                @Override public void mouseExited(MouseEvent e) {
                    if (isEnabled()) { anim.stop("hover"); anim.goTo("hover", 0f); }
                }
                @Override public void mousePressed(MouseEvent e) {
                    if (!isEnabled()) return;
                    if (!open) return; // 已关闭/关闭动画中的陈旧行不再触发（快速连点只生效一次）
                    if (item.action != null) item.action.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, item.label));
                    // Clicked an item → close dropdown
                    hideDropdown();
                }
            });
            // Label: left/right padding via EmptyBorder（间距 S3：14→16，ROW_PAD_X 常量源）
            lbl = new JLabel(item.label);
            lbl.setFont(theme().getFontSmall()); // S-9：菜单行文字 → small 档 14
            lbl.setBorder(BorderFactory.createEmptyBorder(0, ROW_PAD_X, 0, ROW_PAD_X));
            add(lbl, BorderLayout.CENTER);
        }

        @Override public Dimension getPreferredSize() { return new Dimension(Math.max(140, super.getPreferredSize().width), ROW_H); }
        @Override public Dimension getMinimumSize() { return new Dimension(100, ROW_H); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            float hover = anim.getProgress("hover");
            // 行底 = 主题 fillBlank（light #FFFFFF 零变化；dark 下不再白底浅字）
            Color bg = theme().getFillBlank();
            Color textColor = theme().getTextPrimary();
            if (hover > 0.01f) {
                // Primary tinted background, alpha based on hover
                int a = Math.round(18 * hover);
                Color p = theme().getPrimary();
                bg = new Color(p.getRed(), p.getGreen(), p.getBlue(), a);
                // Blend text color toward primary 加深变体（生主色末态对白 2.78:1 不达 AA）
                textColor = lerp(theme().getTextPrimary(), hoverInk(), hover);
            }
            assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstDropdown.ItemRow idle");
            // W11-T2 修复：半透明淡染底必须先合成到底色再断言（luminance 不计 α——原断言把
            // α18 淡染当生主色比，仅 hover=0/1 两个端点侥幸通过；键盘高亮动画首次触发真实
            // 中间态重绘后暴露）。合成面与 hoverInk() 派生底同源，全动画区间端点 ≥4.5 保证。
            Color bgOpaque = (hover > 0.01f)
                    ? ElementTheme.composite(bg, theme().getFillBlank())
                    : bg;
            assertContrast(textColor, bgOpaque, "AstDropdown.ItemRow hover-text");
            g2.setColor(bg);
            g2.fillRect(0, 0, getWidth(), getHeight());
            // Update JLabel foreground so text matches hover lerp
            lbl.setForeground(textColor);
            g2.dispose();
        }

        /** 菜单项不是切换型控件：点击执行动作后菜单关闭，不维持 selected 状态。 */
        @Override protected boolean isToggleMode() { return false; }

        /**
         * 键盘高亮驱动（W11-T2）：复用本行既有 hover 动画通道（与鼠标 hover 同一绘制路径
         * 与对比度口径——外层 setKbdActive 经本方法淡入/回落，禁用/启用态与鼠标路径一致）。
         *
         * @param on true = 键盘高亮淡入，false = 回落
         */
        void setKbdHover(boolean on) {
            if (!isEnabled()) return;
            anim.goTo("hover", on ? 1f : 0f);
        }

        @Override public boolean isOptimizedDrawingEnabled() { return false; }

        @Override protected void selfCheck() { }
    }

    /**
     * 在容器树中按类名片段查找子组件（BFS 遍历）。
     *
     * @param c        起始容器
     * @param namePart 类名中要匹配的片段
     * @param idx      匹配结果中的索引（0-based）
     * @return 找到的组件，未找到返回 null
     */
    private static Component findChildByName(Container c, String namePart, int idx) {
        if (c == null) return null;
        java.util.ArrayList<Component> out = new java.util.ArrayList<Component>();
        java.util.Queue<Container> q = new java.util.LinkedList<Container>(); q.add(c);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch.getClass().getName().contains(namePart)) out.add(ch);
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return idx < out.size() ? out.get(idx) : null;
    }

    /**
     * 在容器树中按显示文字查找子组件（BFS 遍历）。
     *
     * @param c    起始容器
     * @param text 要匹配的文字
     * @return 找到的组件，未找到返回 null
     */
    private static Component findChildByText(Container c, String text) {
        if (c == null || text == null) return null;
        java.util.Queue<Container> q = new java.util.LinkedList<Container>(); q.add(c);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof JLabel) {
                    if (text.equals(((JLabel) ch).getText())) return ch;
                } else if (ch instanceof AstButton) {
                    if (text.equals(((AstButton) ch).getText())) return ch;
                } else if (ch instanceof AbstractButton) {
                    if (text.equals(((AbstractButton) ch).getText())) return ch;
                }
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return null;
    }


    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /**
     * hover 末态墨：主色对"满 hover 淡染合成面"（α18 主色叠 fillBlank 行底，light ≈ #F2F8FF）派生到 ≥ 4.5:1
     * （AstBreadcrumb.hoverInk 同族公式，对照面取实际行底合成色）。
     * <p>原实现 hover 文字 lerp 终点为生主色：对白仅 2.78:1（light/dark），全不达 AA。</p>
     */
    Color hoverInk() {
        Color p = theme().getPrimary();
        Color hoverFill = ElementTheme.composite(new Color(p.getRed(), p.getGreen(), p.getBlue(), 18), theme().getFillBlank());
        return ElementTheme.ensureContrast(p, hoverFill, 4.5f);
    }
    // --- Self-check ---
    /**
     * 断言自检：构造 null/空条目 IAE、禁用级联到 invoker、文案 roundtrip 与 EDT
     * 实窗展开/选择回调。
     */
    @Override
    protected void selfCheck() {
        // Constructor null guards
        boolean threw = false;
        try { new AstDropdown(null, new Item[]{ new Item("a", null) }); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null invokerLabel must throw"; threw = false;
        try { new AstDropdown("x", null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null items array must throw"; threw = false;
        try { new AstDropdown("x", new Item[0]); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "empty items array must throw"; threw = false;
        try { new AstDropdown("x", new Item[]{ new Item("a", null) }, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null dir must throw"; threw = false;
        try { new AstDropdown("x", new Item[]{ null }); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null item must throw";
        // disabled 级联（审核 F13）：setEnabled(false) 必须传染 invoker（否则禁用后仍可展开菜单）
        AstDropdown ddis = new AstDropdown("禁用", new Item[]{ new Item("a", null) });
        ddis.setEnabled(false);
        assert !ddis.invoker.isEnabled() : "setEnabled(false) 应级联禁用 invoker";
        ddis.setEnabled(true);
        assert ddis.invoker.isEnabled() : "setEnabled(true) 应级联恢复 invoker";
        // setInvokerText/getInvokerText roundtrip
        AstDropdown dd0 = this;
        assert "菜单".equals(dd0.getInvokerText()) : "getInvokerText incorrect, got: " + dd0.getInvokerText();
        // M3-14 无障碍基础：菜单弹层容器 AccessibleName = 标题（构造确立，非空）
        assert "菜单".equals(dd0.scrollView.getAccessibleContext().getAccessibleName())
                : "菜单容器 accessibleName 应为标题「菜单」, got " + dd0.scrollView.getAccessibleContext().getAccessibleName();
        dd0.setInvokerText("新名称");
        assert "新名称".equals(dd0.getInvokerText()) : "setInvokerText incorrect";
        // M3-14：标题变化联动更新
        assert "新名称".equals(dd0.scrollView.getAccessibleContext().getAccessibleName())
                : "setInvokerText 后菜单容器 accessibleName 应联动为「新名称」, got " + dd0.scrollView.getAccessibleContext().getAccessibleName();

        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("AstDropdown SC"); jf.setSize(600, 500); jf.setVisible(true);
            final int[] fireCount = {0};
            AstDropdown dd = new AstDropdown("菜单", new Item[]{
                new Item("操作1", new ActionListener() { public void actionPerformed(ActionEvent e) { fireCount[0]++; }}),
                new Item("操作2", null)
            });
            JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(dd); jf.validate(); // 不 pack：保留 600×500
            dd.showDropdown();
            assert dd.isOpen() : "showDropdown should open";
            JLayeredPane lp = jf.getLayeredPane();
            AnimatedPopup popup = null;
            for (int i = 0; i < lp.getComponentCount(); i++) if (lp.getComponent(i) instanceof AnimatedPopup) { popup = (AnimatedPopup) lp.getComponent(i); break; }
            assert popup != null : "popup found after showDropdown";
            Component row = findChildByName(popup, "ItemRow", 0);
            assert row != null : "row found";
            row.dispatchEvent(new MouseEvent(row, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, row.getWidth()/2, row.getHeight()/2, 1, false));
            try { Thread.sleep(20); } catch (Throwable ignore) {}
            row.dispatchEvent(new MouseEvent(row, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, row.getWidth()/2, row.getHeight()/2, 1, false));
            try { Thread.sleep(40); } catch (Throwable ignore) {}
            assert fireCount[0] == 1 : "action fired once; actual="+fireCount[0];
            assert !dd.isOpen() : "after click dropdown closes";

            // Long scrollable dropdown: 10 items → popup uses JScrollPane scrollView child
            Item[] many = new Item[10];
            for (int i = 0; i < many.length; i++) many[i] = new Item("Item-"+i, null);
            AstDropdown ddLong = new AstDropdown("Long", many);
            JFrame jf2 = new JFrame(); jf2.setSize(600, 500); jf2.getContentPane().setLayout(new FlowLayout());
            jf2.getContentPane().add(ddLong); jf2.validate(); jf2.setVisible(true); // 不 pack：保留 600×500
            ddLong.showDropdown();
            lp = jf2.getLayeredPane();
            AnimatedPopup popup2 = null;
            for (int i = 0; i < lp.getComponentCount(); i++) if (lp.getComponent(i) instanceof AnimatedPopup) { popup2 = (AnimatedPopup) lp.getComponent(i); break; }
            assert popup2 != null : "long popup found";
            // popup2.content → first component should be JScrollPane (scroll > MAX_VISIBLE rows)
            boolean hasScrollPane = findChildByName(popup2, "JScrollPane", 0) != null;
            assert hasScrollPane : "10-item dropdown should use JScrollPane";

            // Off-screen paint an ItemRow to trigger assertContrast
            AstDropdown shortDd = new AstDropdown("T", new Item[]{ new Item("abcdefg", null) });
            ItemRow r = shortDd.new ItemRow(new Item("Short Label", null));
            r.setBounds(0, 0, 240, ROW_H);
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(240, ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = img.createGraphics();
            try { r.paint(gg); } finally { gg.dispose(); }
            int px = img.getRGB(10, 18); int alphaPx = (px >>> 24) & 0xFF;
            assert alphaPx > 100 : "row painted opaque enough";
            // hover row paint — trigger via mouse event
            r.dispatchEvent(new MouseEvent(r, MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(), 0, 120, 18, 0, false));
            // wait for animation
            try { Thread.sleep(220); } catch (Throwable ignore) {}
            img = new java.awt.image.BufferedImage(240, ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            gg = img.createGraphics();
            try { r.paint(gg); } finally { gg.dispose(); }
            int hoverPx = img.getRGB(120, 18); // center
            int hp = (hoverPx >>> 24) & 0xFF;
            assert hp > 100 : "hover row still opaque";
            dd.hideDropdown();
            ddLong.hideDropdown();
            jf.dispose(); jf2.dispose();
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- W11-T2 弹层键盘导航钉（AstContextMenu 移植：InputMap/ActionMap 装载照抄形态）：
        //      ↑↓ 移高亮（循环）、ENTER 触发 action + 收起、ESC 收起；弹层关闭键位不变。
        //      Ruling-4 dispatchEvent 直派形态（真窗 + 焦点 + KEY_PRESSED 直派）；
        //      独立块 + finally 收窗——断言失败不得挂死自检 JVM（err2 块同款纪律）。----
        final Throwable[] kbdErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (GraphicsEnvironment.isHeadless()) return;
                final JFrame[] kf = {null};
                try {
                    final int[] kbdFired = {0};
                    final AstDropdown kdd = new AstDropdown("键盘菜单", new Item[]{
                        new Item("甲", new ActionListener() { public void actionPerformed(ActionEvent e) { kbdFired[0]++; }}),
                        new Item("乙", null),   // 占位项（action null）：ENTER 仅收起不触发
                        new Item("丙", new ActionListener() { public void actionPerformed(ActionEvent e) { kbdFired[0] += 10; }})
                    });
                    JFrame f = new JFrame("AstDropdown KBD SC");
                    kf[0] = f;
                    f.getContentPane().setLayout(new FlowLayout());
                    f.getContentPane().add(kdd);
                    f.setSize(400, 200);
                    f.setVisible(true);
                    kdd.showDropdown();
                    assert kdd.isOpen() : "键盘钉前置：弹层展开";
                    AwaitUtil.edtAwait(() -> kdd.scrollView.isFocusOwner(), 3000, "Dropdown 键盘钉前置：弹层面板应获焦");
                    assert kdd.activeRow == 0 : "展开即首项高亮, got " + kdd.activeRow;
                    InputMap kim = kdd.scrollView.getInputMap(JComponent.WHEN_FOCUSED);
                    assert kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0)) != null : "DOWN 绑定存在";
                    assert kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0)) != null : "UP 绑定存在";
                    assert kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)) != null : "ENTER 绑定存在";
                    assert kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)) != null : "ESC 绑定存在";
                    Component kbdTarget = kdd.scrollView;
                    kbdTarget.dispatchEvent(new KeyEvent(kbdTarget, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
                    assert kdd.activeRow == 1 : "↓ 应到乙, got " + kdd.activeRow;
                    kbdTarget.dispatchEvent(new KeyEvent(kbdTarget, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
                    assert kdd.activeRow == 2 : "↓ 应到丙, got " + kdd.activeRow;
                    kbdTarget.dispatchEvent(new KeyEvent(kbdTarget, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
                    kbdTarget.dispatchEvent(new KeyEvent(kbdTarget, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
                    assert kdd.activeRow == 0 : "↑×2 应回甲, got " + kdd.activeRow;
                    kbdTarget.dispatchEvent(new KeyEvent(kbdTarget, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
                    assert kdd.activeRow == 1 : "前置：高亮乙（占位项）";
                    // ENTER 占位项：无 action → 仅收起、不触发（变异钉：删 ENTER 绑定 → 触发钉红）
                    kbdTarget.dispatchEvent(new KeyEvent(kbdTarget, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
                    assert !kdd.isOpen() : "ENTER（占位项）应收起";
                    assert kbdFired[0] == 0 : "占位项 ENTER 不得触发动作, fired=" + kbdFired[0];
                    assert kdd.activeRow == -1 : "收起后高亮复位, got " + kdd.activeRow;
                    // 重开 → 高亮复位首项 → ENTER 甲：触发 + 收起
                    kdd.showDropdown();
                    AwaitUtil.edtAwait(() -> kdd.scrollView.isFocusOwner(), 3000, "重开弹层面板应再获焦");
                    assert kdd.activeRow == 0 : "重开高亮复位首项, got " + kdd.activeRow;
                    kbdTarget.dispatchEvent(new KeyEvent(kbdTarget, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
                    assert kbdFired[0] == 1 : "ENTER 应触发首项动作, fired=" + kbdFired[0];
                    assert !kdd.isOpen() : "ENTER 触发后应收起";
                    // 重开 → ↑ 从首项循环到末项（ContextMenu 同款循环语义）→ ESC 收起
                    kdd.showDropdown();
                    AwaitUtil.edtAwait(() -> kdd.scrollView.isFocusOwner(), 3000, "重开（ESC 用例）弹层面板应再获焦");
                    kbdTarget.dispatchEvent(new KeyEvent(kbdTarget, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
                    assert kdd.activeRow == 2 : "↑ 首项应循环到末项丙, got " + kdd.activeRow;
                    kbdTarget.dispatchEvent(new KeyEvent(kbdTarget, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
                    assert !kdd.isOpen() : "ESC 应收起";
                    // 弹层关闭键位不变：invoker 承担焦点与 Space/Enter 激活（AstButton 既有通道），容器不参与
                    assert !kdd.isFocusable() : "容器不应参与 Tab 顺序（既有口径不变）";
                } finally {
                    if (kf[0] != null) kf[0].dispose();
                }
            }});
        } catch (Throwable t) { kbdErr[0] = t; }
        if (kbdErr[0] != null) throw new RuntimeException(kbdErr[0]);
        // --- 回归：弹层尺寸随内容调整（阴影外扩不得压缩内容区，长菜单项不截断）---
        final Throwable[] err2 = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (GraphicsEnvironment.isHeadless()) return;
            final JFrame[] f3 = {null};
            try {
                int n = 4;
                AstDropdown.Item[] longItems = new AstDropdown.Item[n];
                for (int i = 0; i < n; i++) longItems[i] = new AstDropdown.Item("这是一个非常非常长的菜单项文字内容测试" + i, null);
                AstDropdown ddL = new AstDropdown("长项", longItems);
                JFrame jf3 = new JFrame("AstDropdown size SC");
                f3[0] = jf3;
                jf3.getContentPane().setLayout(new FlowLayout());
                jf3.getContentPane().add(ddL);
                jf3.setSize(600, 500); // 原 pack 会缩成首选小尺寸，弹层须能在窗口内承载（分层窗格断言前提）
                jf3.setLocation(-3000, -3000);
                jf3.setVisible(true);
                ddL.showDropdown();
                JLayeredPane lp3 = jf3.getLayeredPane();
                AnimatedPopup p3 = null;
                for (int i = 0; i < lp3.getComponentCount(); i++)
                    if (lp3.getComponent(i) instanceof AnimatedPopup) { p3 = (AnimatedPopup) lp3.getComponent(i); break; }
                assert p3 != null : "popup found after showDropdown";
                int shadowPad = AnimatedPopup.shadowPad();
                // content → scrollView（4 行 ≤ MAX_VISIBLE，不包滚动）
                Container scv = (Container) p3.getContent().getComponent(0);
                int maxRowW = 0, sumRowH = 0, sepH = 0;
                for (Component c : scv.getComponents()) {
                    if (c.getClass().getName().contains("ItemRow")) {
                        maxRowW = Math.max(maxRowW, c.getPreferredSize().width);
                        sumRowH += c.getPreferredSize().height;
                    } else {
                        sepH += c.getPreferredSize().height;   // 行间 1px 分隔线
                    }
                }
                assert maxRowW > 300 : "长菜单项行首选宽应明显大于触发器宽（内容驱动），实际=" + maxRowW;
                // show() 时按「弹层首选尺寸 = 内容首选 + 上下 8px 留白 + 四周阴影外扩」定 bounds；
                // 断言读 bounds（show 后 content 因快照动画不可见，此时再读首选尺寸只会得到 insets）。
                assert p3.getWidth() >= maxRowW + 2 * shadowPad
                        : "弹层宽应覆盖最宽菜单项 + 阴影外扩，实际=" + p3.getWidth() + " vs " + (maxRowW + 2 * shadowPad);
                assert p3.getHeight() == sumRowH + sepH + 2 * PANEL_VPAD + 2 * shadowPad
                        : "弹层高应为 行高和+2*PANEL_VPAD(上下留白)+2*阴影外扩，实际=" + p3.getHeight()
                          + " 期望=" + (sumRowH + sepH + 2 * PANEL_VPAD + 2 * shadowPad);
                // 显示后内容区不得被阴影外扩压缩（截断回归）
                assert scv.getWidth() >= maxRowW
                        : "显示后 scrollView 宽应 ≥ 最宽菜单项（内容不被截断），实际=" + scv.getWidth() + " vs " + maxRowW;
                assert scv.getHeight() >= sumRowH + sepH
                        : "显示后 scrollView 高应容纳所有菜单项，实际=" + scv.getHeight() + " vs " + (sumRowH + sepH);
                Insets cin = p3.getContent().getInsets();
                assert cin.top == PANEL_VPAD && cin.bottom == PANEL_VPAD
                        : "菜单弹层上下留白应为 8px，实际 top=" + cin.top + " bottom=" + cin.bottom;
                ddL.hideDropdown();
            } finally {
                if (f3[0] != null) f3[0].dispose();   // 断言失败也必须收窗，否则 AWT 线程挂死自检 JVM
            }
        }}); } catch (Throwable t) { err2[0] = t; }
        if (err2[0] != null) throw new RuntimeException(err2[0]);

        // ---- 四主题对比度矩阵：hover 末态墨（lerp 终点色）on fillBlank 行底（对绘制实际使用的色断言）----
        String savedDdInkTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(hoverInk(), theme().getFillBlank(), tn + " AstDropdown hover 末态墨 on fillBlank 行底");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedDdInkTheme);
        }
        assert savedDdInkTheme.equals(theme().getName()) : "Dropdown 对比度矩阵后主题现场应恢复";

        // ---- dark 白底回归：行底 token 化后，深色主题下行底像素应为 fillBlank ----
        String savedDdDarkTheme = theme().getName();
        final Throwable[] ddDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                            "AstDropdown idle row (" + dark + ")");
                    AstDropdown ddm = new AstDropdown("菜单", new Item[]{ new Item("操作1", null), new Item("操作2", null) });
                    ItemRow row = ddm.new ItemRow(new Item("操作1", null));
                    row.setSize(row.getPreferredSize());
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            row.getWidth(), row.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { row.paint(dgg); } finally { dgg.dispose(); }
                    Color dfb = theme().getFillBlank();
                    int px = dimg.getRGB(4, row.getHeight() / 2);
                    int dSample = Math.abs(((px >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((px >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((px & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " 行底应为 fillBlank, px=" + px;
                }
            } catch (Throwable t) { ddDarkErr[0] = t; }
        }}); } catch (Throwable t) { ddDarkErr[0] = t; }
        org.swelement.core.theme.ThemeManager.setCurrent(savedDdDarkTheme);
        if (ddDarkErr[0] != null) throw new RuntimeException(ddDarkErr[0]);
        assert savedDdDarkTheme.equals(theme().getName()) : "Dropdown dark 分支后主题现场应恢复";

        // 评审批 D：行高 32、触发器矢量 caret（文字不再带 ▾ 后缀）
        assert ROW_H == 32 : "行高应为 32（评审批 D 36→32）";
        assert !getInvokerText().contains("▾") : "触发器文字不应再拼接 ▾ 字符";
        assert invoker.getIcon() != null : "触发器应有矢量 caret 图标";
        System.out.println("AstDropdown self-check OK");
    }
    /**
     * 自检入口：对两条目样例执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstDropdown("菜单", new Item[]{ new Item("操作1", null), new Item("操作2", null) }).selfCheck();
    }
}
