package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.AstInteractiveComponent;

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
    /** 每行高度（像素）。 */
    private static final int ROW_H = 36;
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
        this.invoker = new AstButton(invokerLabel + "  ▾", AstButton.PRIMARY, false);
        this.popup = new AnimatedPopup();
        popup.setDismissListener(new Runnable() { public void run() { open = false; }});
        this.scrollView = new JPanel();
        scrollView.setLayout(new BoxLayout(scrollView, BoxLayout.Y_AXIS));
        scrollView.setOpaque(false);
        this.rows = new ArrayList<ItemRow>(items.length);
        for (Item it : items) {
            ItemRow row = new ItemRow(it);
            rows.add(row);
            scrollView.add(row);
            // separator: thin BORDER_BASE line between rows
            if (rows.size() < items.length) scrollView.add(new Separator());
        }
        AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
        // Invoker click = toggle
        final ActionListener toggleL = new ActionListener() { public void actionPerformed(ActionEvent e) { toggle(); }};
        this.invoker.addActionListener(toggleL);
        // Layout: invoker fills AstDropdown's size; simple BorderLayout; AstDropdown preferred size = button's pref
        setLayout(new BorderLayout());
        add(invoker, BorderLayout.CENTER);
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
     */
    public void showDropdown() {
        if (open) return;
        open = true;
        updatePopupPrefSize();
        popup.show(this, dir);
    }

    /**
     * 手动收起下拉菜单（带滑出动画）。
     * 如果菜单已收起则不执行任何操作。
     */
    public void hideDropdown() {
        if (!open) return;
        open = false;
        popup.hideWithAnimation(null);
    }

    /** 切换下拉菜单的展开/收起状态。 */
    public void toggle() { if (open) hideDropdown(); else showDropdown(); }

    /** 查询下拉菜单是否处于展开状态。
     * @return 若下拉菜单处于展开状态返回 {@code true}，否则返回 {@code false}
     */
    public boolean isOpen() { return open; }

    /**
     * 设置触发按钮文字（不含下拉箭头后缀）。
     *
     * @param s 新的触发按钮文字，不能为 null
     * @throws IllegalArgumentException 当 s 为 null 时
     */
    public void setInvokerText(String s) {
        if (s == null) throw new IllegalArgumentException("invoker text must not be null");
        invoker.setText(s + "  ▾");
    }

    /**
     * 获取触发按钮文字（不含下拉箭头后缀）。
     *
     * @return 触发按钮文字
     */
    public String getInvokerText() {
        String raw = invoker.getText();
        int idx = raw.lastIndexOf("  ▾");
        return idx == -1 ? raw : raw.substring(0, idx);
    }

    @Override public Dimension getPreferredSize() { return invoker.getPreferredSize(); }
    @Override public Dimension getMinimumSize() { return invoker.getMinimumSize(); }

    /**
     * 更新弹出菜单的首选尺寸。
     * 当菜单项超过 {@link #MAX_VISIBLE} 个时自动包裹 JScrollPane。
     */
    private void updatePopupPrefSize() {
        int invokerW = Math.max(140, getWidth());
        invokerW = Math.min(360, invokerW);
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
            sp.setPreferredSize(new Dimension(invokerW, visibleH));
            cc.add(sp, BorderLayout.CENTER);
        } else {
            scrollView.setPreferredSize(new Dimension(invokerW, visibleH));
            cc.add(scrollView, BorderLayout.CENTER);
        }
        popup.setPreferredSize(new Dimension(invokerW, visibleH + 4));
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
            g2.drawLine(12, 0, Math.max(13, getWidth()-12), 0);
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
            anim.register("hover", 150, Easing::easeInOut);
            setFont(UIManager.getFont("Label.font"));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) {
                    if (isEnabled()) { anim.stop("hover"); anim.go("hover", anim.getProgress("hover"), 1f); }
                }
                @Override public void mouseExited(MouseEvent e) {
                    if (isEnabled()) { anim.stop("hover"); anim.go("hover", anim.getProgress("hover"), 0f); }
                }
                @Override public void mousePressed(MouseEvent e) {
                    if (!isEnabled()) return;
                    if (!open) return; // 已关闭/关闭动画中的陈旧行不再触发（快速连点只生效一次）
                    if (item.action != null) item.action.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, item.label));
                    // Clicked an item → close dropdown
                    hideDropdown();
                }
            });
            // Label: left-padding via EmptyBorder
            lbl = new JLabel(item.label);
            lbl.setFont(getFont().deriveFont(14f));
            lbl.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 14));
            add(lbl, BorderLayout.CENTER);
        }

        @Override public Dimension getPreferredSize() { return new Dimension(Math.max(140, super.getPreferredSize().width), ROW_H); }
        @Override public Dimension getMinimumSize() { return new Dimension(100, ROW_H); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            float hover = anim.getProgress("hover");
            Color bg = Color.WHITE;
            Color textColor = theme().getTextPrimary();
            if (hover > 0.01f) {
                // Primary tinted background, alpha based on hover
                int a = Math.round(18 * hover);
                Color p = theme().getPrimary();
                bg = new Color(p.getRed(), p.getGreen(), p.getBlue(), a);
                // Blend text color toward PRIMARY by hover
                textColor = lerp(theme().getTextPrimary(), theme().getPrimary(), hover);
            }
            assertContrast(theme().getTextPrimary(), Color.WHITE, "AstDropdown.ItemRow idle");
            assertContrast(textColor, Color.WHITE, "AstDropdown.ItemRow hover-text");
            g2.setColor(bg);
            g2.fillRect(0, 0, getWidth(), getHeight());
            // Update JLabel foreground so text matches hover lerp
            lbl.setForeground(textColor);
            g2.dispose();
        }

        /** 菜单项不是切换型控件：点击执行动作后菜单关闭，不维持 selected 状态。 */
        @Override protected boolean isToggleMode() { return false; }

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

    // --- Self-check ---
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
        // setInvokerText/getInvokerText roundtrip
        AstDropdown dd0 = this;
        assert "菜单".equals(dd0.getInvokerText()) : "getInvokerText incorrect, got: " + dd0.getInvokerText();
        dd0.setInvokerText("新名称");
        assert "新名称".equals(dd0.getInvokerText()) : "setInvokerText incorrect";

        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("AstDropdown SC"); jf.setSize(600, 500); jf.setVisible(true);
            final int[] fireCount = {0};
            AstDropdown dd = new AstDropdown("菜单", new Item[]{
                new Item("操作1", new ActionListener() { public void actionPerformed(ActionEvent e) { fireCount[0]++; }}),
                new Item("操作2", null)
            });
            JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(dd); jf.pack();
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
            jf2.getContentPane().add(ddLong); jf2.pack(); jf2.setVisible(true);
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
        System.out.println("AstDropdown self-check OK");
    }
    public static void main(String[] args) {
        new AstDropdown("菜单", new Item[]{ new Item("操作1", null), new Item("操作2", null) }).selfCheck();
    }
}
