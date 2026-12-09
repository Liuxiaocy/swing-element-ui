package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Command Palette 命令面板（W4-1/N1 · 2026-10-26）——Ctrl+K 唤起的居中搜索面板：
 * 模糊输入 → 匹配命令/页面/动作 → 键盘直达执行。现代桌面应用的「第二导航入口」，
 * {@link AstShellPage} 工作台壳的搭配件（工业软件功能深、菜单层级多，命令面板是效率倍增器）。
 *
 * <pre>
 * AstCommandPalette palette = new AstCommandPalette();
 * palette.register("nav.device", "设备监控", "Device monitor", () -> gotoPage("device"));
 * palette.register("act.export", "导出当前页", "Export", this::exportCurrent);
 * palette.setHotKey(javax.swing.KeyStroke.getKeyStroke("control K"));
 * frame.add(palette);   // 组件零尺寸（1×1）——只为挂在窗口树内承载热键
 * </pre>
 *
 * <p>交互（spec 2026-10-26-w4-batch §N1）：</p>
 * <ul>
 *   <li>热键（默认 Ctrl+K，{@link #setHotKey} 可换）或 {@link #showPalette()} 唤起；
 *       弹层 TOP_CENTER 居中（AnimatedPopup 自带阴影/开合动画/外部点击关闭）。</li>
 *   <li>键入实时过滤（title/keywords 大小写不敏感 contains，title 命中排前；空查询列全部）；
 *       ↑/↓ 移动激活行（clamp 不环绕）；Enter 执行激活命令后收起；Esc/外部点击收起
 *       （AnimatedPopup 全局栈）；鼠标点击行 = 执行该命令。</li>
 *   <li>命令注册幂等（同 id 覆盖）；动作在 EDT 执行；面板关闭后搜索词与激活行复位。</li>
 * </ul>
 *
 * <p>线程口径：全部公开方法 EDT。</p>
 */
public class AstCommandPalette extends AstInteractiveComponent {
    /** 行高（含上下留白）。 */
    private static final int ROW_H = 34;
    /** 最大可见行数（超出滚动）。 */
    private static final int MAX_VISIBLE_ROWS = 9;
    /** 面板宽。 */
    private static final int PANEL_W = 460;
    /** 搜索框高。 */
    private static final int FIELD_H = 40;

    /** 命令条目。 */
    public static final class Command {
        /** 命令 id（注册幂等键）。 */
        public final String id;
        /** 标题（匹配与展示主体）。 */
        public final String title;
        /** 关键词（空格分隔，辅助匹配；可空）。 */
        public final String keywords;
        /** 动作（EDT）。 */
        final Runnable action;

        /**
         * 创建命令。
         *
         * @param id       命令 id
         * @param title    标题
         * @param keywords 关键词（可 null）
         * @param action   动作
         */
        Command(String id, String title, String keywords, Runnable action) {
            this.id = id;
            this.title = title;
            this.keywords = keywords;
            this.action = action;
        }
    }

    /** 注册命令表（保持注册序）。 */
    private final List<Command> commands = new ArrayList<Command>();
    /** 当前过滤视图（show 期由 filter 重建）。 */
    private final List<Command> view = new ArrayList<Command>();
    /** 弹层。 */
    private final AnimatedPopup popup = new AnimatedPopup();
    /** 弹层是否已懒注册。 */
    private boolean popupRegistered;
    /** 打开态。 */
    private boolean open;
    /** 激活行（view 坐标；-1 = 无）。 */
    private int activeIndex = -1;
    /** 搜索框。 */
    private final JTextField searchField = new JTextField();
    /** 命令行列表（null 布局自管）。 */
    private final JPanel listPanel = new JPanel(null);
    /** 热键（默认 Ctrl+K）。 */
    private KeyStroke hotKey = KeyStroke.getKeyStroke(KeyEvent.VK_K, java.awt.event.InputEvent.CTRL_DOWN_MASK);

    /**
     * 创建命令面板（组件零尺寸——挂窗口树内承载热键，不占布局位）。
     */
    /** M1：入树时重挂热键（从 CardLayout 隐藏页切回后 Ctrl+K 恢复）。 */
    @Override
    public void addNotify() {
        super.addNotify();
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(hotKey, "palette-open");
    }

    /** M1：出树时摘热键（防移除后仍占全局键位）。 */
    @Override
    public void removeNotify() {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).remove(hotKey);
        super.removeNotify();
    }

        public AstCommandPalette() {
        setPreferredSize(new Dimension(1, 1));
        setMaximumSize(new Dimension(1, 1));
        popup.setDismissListener(new Runnable() {
            /** 外部点击 / Esc：仅同步 open 态。 */
            public void run() { open = false; }
        });
        installHotKey();
        // 批次三 · 3a：内嵌原生输入件构造期设名（名称 = 占位提示，AstInput 同口径；
        // buildPanel 懒执行不可依赖）
        searchField.getAccessibleContext().setAccessibleName(AstMessages.get("palette.placeholder"));
    }

    /**
     * 注册命令（幂等：同 id 覆盖旧命令）。
     *
     * @param id       命令 id（非空）
     * @param title    标题（非空）
     * @param keywords 匹配关键词（可 null/空）
     * @param action   动作（null IAE）
     * @return this（链式）
     * @throws IllegalArgumentException id/title 空白或 action 为 null
     */
    public AstCommandPalette register(String id, String title, String keywords, Runnable action) {
        if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("id must not be blank");
        if (title == null || title.trim().isEmpty()) throw new IllegalArgumentException("title must not be blank");
        if (action == null) throw new IllegalArgumentException("action must not be null");
        unregister(id);
        commands.add(new Command(id, title, keywords, action));
        return this;
    }

    /**
     * 注销命令（幂等）。
     *
     * @param id 命令 id
     */
    public void unregister(String id) {
        for (int i = commands.size() - 1; i >= 0; i--) {
            if (commands.get(i).id.equals(id)) commands.remove(i);
        }
    }

    /**
     * 注册命令数（探针）。
     *
     * @return 数量
     */
    public int getCommandCount() { return commands.size(); }

    /**
     * 设置唤起热键（默认 Ctrl+K；WHEN_IN_FOCUSED_WINDOW——面板组件须在目标窗口树内）。
     *
     * @param ks 热键（null IAE）
     */
    public void setHotKey(KeyStroke ks) {
        if (ks == null) throw new IllegalArgumentException("hotKey must not be null");
        getInputMap(WHEN_IN_FOCUSED_WINDOW).remove(hotKey);
        this.hotKey = ks;
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(ks, "palette-open");
    }

    private void installHotKey() {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(hotKey, "palette-open");
        getActionMap().put("palette-open", new AbstractAction() {
            /** 热键唤起。 */
            public void actionPerformed(ActionEvent e) { if (isEnabled()) toggle(); }
        });
    }

    /**
     * 显示面板（EDT；重复调用不重复打开）。打开即重建过滤视图与键位。
     */
    public void showPalette() {
        if (open) return;
        if (!popupRegistered) {
            AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
            popupRegistered = true;
        }
        open = true;
        searchField.setText("");
        rebuildView();
        Container cc = popup.getContent();
        cc.removeAll();
        cc.setLayout(new BorderLayout());
        cc.add(buildPanel(), BorderLayout.CENTER);
        popup.show(this, AnimatedPopup.Direction.TOP_CENTER);
        searchField.requestFocusInWindow();
    }

    /** 隐藏面板（EDT）。 */
    public void hidePalette() {
        if (!open) return;
        open = false;
        popup.hideWithAnimation(null);
    }

    /** 唤起/收起切换。 */
    public void toggle() { if (open) hidePalette(); else showPalette(); }

    /**
     * 面板是否打开。
     *
     * @return true 表示打开
     */
    public boolean isOpen() { return open; }

    /**
     * 当前激活行（view 坐标；探针/selfCheck 用）。
     *
     * @return 激活行索引；无匹配或关闭返回 -1
     */
    public int getActiveIndex() { return open ? activeIndex : -1; }

    /** 组装面板内容（搜索框 + 命令行列表）。 */
    private JComponent buildPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 0));
        panel.setOpaque(false);
        // 搜索框
        JPanel fieldWrap = new JPanel(new BorderLayout());
        fieldWrap.setOpaque(false);
        fieldWrap.setBorder(javax.swing.BorderFactory.createEmptyBorder(
                theme().getSpaceSm(), theme().getSpaceSm(), 0, theme().getSpaceSm()));
        searchField.setFont(theme().getFontBase());
        searchField.setToolTipText(AstMessages.get("palette.placeholder"));
        searchField.setPreferredSize(new Dimension(PANEL_W - 2 * theme().getSpaceSm(), FIELD_H));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            /** 键入 → 重建视图。 */
            @Override public void insertUpdate(DocumentEvent e) { filterChanged(); }
            /** 删除 → 重建视图。 */
            @Override public void removeUpdate(DocumentEvent e) { filterChanged(); }
            /** 无语义操作 → 重建视图。 */
            @Override public void changedUpdate(DocumentEvent e) { filterChanged(); }
        });
        searchField.addActionListener(new AbstractAction() {
            /** 搜索框内 Enter = 执行激活命令。 */
            public void actionPerformed(ActionEvent e) { executeActive(); }
        });
        // ↑↓ 导航（搜索框持有焦点——绑定在其上）
        javax.swing.InputMap fim = searchField.getInputMap(JComponent.WHEN_FOCUSED);
        javax.swing.ActionMap fam = searchField.getActionMap();
        fim.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "palette-up");
        fim.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "palette-down");
        fam.put("palette-up", new AbstractAction() {
            /** ↑ 移动。 */
            public void actionPerformed(ActionEvent e) { moveActive(-1); }
        });
        fam.put("palette-down", new AbstractAction() {
            /** ↓ 移动。 */
            public void actionPerformed(ActionEvent e) { moveActive(1); }
        });
        fieldWrap.add(searchField, BorderLayout.CENTER);
        // 列表
        layoutRows();
        JScrollPane sp = new JScrollPane(listPanel, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setPreferredSize(new Dimension(PANEL_W, Math.min(view.size(), MAX_VISIBLE_ROWS) * ROW_H + theme().getSpaceSm()));
        panel.add(fieldWrap, BorderLayout.NORTH);
        panel.add(sp, BorderLayout.CENTER);
        return panel;
    }

    /** 键入过滤（title 命中排前，其次 keywords；空查询列全部）。 */
    private void filterChanged() {
        rebuildView();
        layoutRows();
        listPanel.repaint();
        // 行数变化 → 弹层重排
        Container top = listPanel.getTopLevelAncestor();
        if (top instanceof Window) { ((Window) top).validate(); }
        popup.relayout();
    }

    /** 重建过滤视图（保持注册序内排序：title 命中在前）。 */
    private void rebuildView() {
        String q = searchField.getText().trim().toLowerCase(Locale.ROOT);
        view.clear();
        List<Command> kwHits = new ArrayList<Command>();
        for (Command c : commands) {
            if (q.isEmpty()) { view.add(c); continue; }
            if (c.title.toLowerCase(Locale.ROOT).contains(q)) view.add(c);
            else if (c.keywords != null && c.keywords.toLowerCase(Locale.ROOT).contains(q)) kwHits.add(c);
        }
        view.addAll(kwHits);
        activeIndex = view.isEmpty() ? -1 : 0;
    }

    /** 布局命令行（null 布局自管；每行 CommandRow）。 */
    private void layoutRows() {
        listPanel.removeAll();
        int w = PANEL_W;
        int h = Math.max(ROW_H * view.size(), ROW_H);
        for (int i = 0; i < view.size(); i++) {
            CommandRow row = new CommandRow(view.get(i), i);
            row.setBounds(0, i * ROW_H, w, ROW_H);
            listPanel.add(row);
        }
        listPanel.setPreferredSize(new Dimension(w, h));
        listPanel.setOpaque(false);
        listPanel.revalidate();
    }

    /** ↑/↓ 移动激活行（clamp 不环绕）。 */
    private void moveActive(int delta) {
        if (view.isEmpty()) return;
        int next = activeIndex + delta;
        if (next < 0) next = 0;
        if (next > view.size() - 1) next = view.size() - 1;
        activeIndex = next;
        listPanel.repaint();
    }

    /** 执行激活命令（先收起再执行——回调里弹窗/导航不与关闭链冲突）。 */
    private void executeActive() {
        if (activeIndex < 0 || activeIndex >= view.size()) return;
        Command c = view.get(activeIndex);
        hidePalette();
        c.action.run();
    }

    /** 命令行（自绘：激活 = selectedBg + 白字；非激活 = fillBlank + textPrimary；点击执行）。 */
    private final class CommandRow extends JComponent {
        private final Command command;
        private final int index;

        /**
         * 创建行。
         *
         * @param c 命令
         * @param i view 坐标
         */
        CommandRow(final Command c, int i) {
            this.command = c;
            this.index = i;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new java.awt.event.MouseAdapter() {
                /** 点击 = 执行。 */
                @Override public void mousePressed(java.awt.event.MouseEvent e) {
                    activeIndex = index;
                    executeActive();
                }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean active = index == activeIndex;
            // 2026-11-28 提亮裁定：选中行底 = primary 原色（白字走实心填充豁免）
            Color bg = active ? theme().getPrimary() : theme().getFillBlank();
            g2.setColor(bg);
            g2.fillRect(0, 0, getWidth(), getHeight());
            Color ink = active ? Color.WHITE : theme().getTextPrimary();
            if (!active) assertContrast(ink, bg, "AstCommandPalette row");   // 选中行白字走豁免（2026-11-28）
            g2.setColor(ink);
            g2.setFont(theme().getFontBase());
            FontMetrics fm = g2.getFontMetrics();
            int tx = theme().getSpaceMd();
            int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            String text = command.title;
            if (fm.stringWidth(text) > getWidth() - 2 * tx) {
                while (text.length() > 1 && fm.stringWidth(text + "…") > getWidth() - 2 * tx) {
                    text = text.substring(0, text.length() - 1);
                }
                text = text + "…";
            }
            g2.drawString(text, tx, ty);
            if (!active && command.keywords != null && !command.keywords.trim().isEmpty()) {
                g2.setColor(theme().getTextSecondary());
                g2.setFont(theme().getFontSmall());
                FontMetrics km = g2.getFontMetrics();
                String kw = command.keywords;
                int kwW = km.stringWidth(kw);
                if (kwW < getWidth() / 3) g2.drawString(kw, getWidth() - kwW - theme().getSpaceMd(), ty);
            }
            g2.dispose();
        }
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3a 设计 §4 映射表）：组合框（检索选择）。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.COMBO_BOX;
    }

    /**
     * 语义名（M3-14 口径保留）。
     */
    @Override
    protected String accessibleName() {
        return AstMessages.get("palette.accessible");
    }

    /**
     * 断言自检：注册幂等/IAE；热键绑定；show → 弹层挂窗 + 视图全量；键入过滤与排序（title 前）；
     * ↑↓ 移动；Enter 执行计数与收起；点击行执行；关闭复位；卸载注册。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        AstCommandPalette p0 = new AstCommandPalette();
        try { p0.register(" ", "t", null, () -> { }); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空白 id 必须 IAE"; threw = false;
        try { p0.register("a", " ", null, () -> { }); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空白 title 必须 IAE"; threw = false;
        try { p0.register("a", "t", null, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null action 必须 IAE"; threw = false;
        try { p0.setHotKey(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 热键必须 IAE";
        final int[] hits = {0};
        p0.register("a", "导出当前页", "Export page", () -> hits[0] = hits[0] * 10 + 1);
        p0.register("a", "关于", "About", () -> hits[0] = hits[0] * 10 + 2);   // 同 id 覆盖 → 只剩「关于」
        assert p0.getCommandCount() == 1 : "同 id 覆盖幂等";
        p0.register("nav", "设备监控", "Device monitor", () -> hits[0] = hits[0] * 10 + 3);
        p0.unregister("a");
        assert p0.getCommandCount() == 1 : "注销后剩 1";

        final AstCommandPalette cp = new AstCommandPalette();
        cp.register("nav.device", "设备监控", "Device monitor", () -> hits[0] = hits[0] * 10 + 3);
        cp.register("act.export", "导出当前页", "Export page", () -> hits[0] = hits[0] * 10 + 1);
        cp.register("act.about", "关于", "Export 关于备选", () -> hits[0] = hits[0] * 10 + 2);
        // 热键绑定存在（WHEN_IN_FOCUSED_WINDOW）
        assert cp.getInputMap(WHEN_IN_FOCUSED_WINDOW).get(
                KeyStroke.getKeyStroke(KeyEvent.VK_K, java.awt.event.InputEvent.CTRL_DOWN_MASK)) != null
                : "默认 Ctrl+K 绑定应就位";
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("Palette SC"); jf.setSize(800, 600); jf.setVisible(true);
                    try {
                        JPanel cpn = (JPanel) jf.getContentPane(); cpn.setLayout(new FlowLayout()); cpn.add(cp); jf.validate();
                        cp.showPalette();
                        assert cp.isOpen() : "showPalette 应打开";
                        assert cp.getActiveIndex() == 0 : "空查询激活行 0";
                        assert cp.getCommandCount() == 3;
                        // 键入 "导出" → title 命中「导出当前页」排首
                        cp.searchField.setText("导出");
                        assert cp.view.size() == 1 && "导出当前页".equals(cp.view.get(0).title)
                                : "title 过滤应恰一命中, size=" + cp.view.size();
                        // 键入 "export" → keywords 命中两条（导出当前页 title、关于 keywords）title 在前
                        cp.searchField.setText("export");
                        assert cp.view.size() == 2 && "导出当前页".equals(cp.view.get(0).title)
                                : "keywords 命中且 title 排前, size=" + cp.view.size();
                        // ↑↓：0 → ↓ → 1
                        cp.searchField.getActionMap().get("palette-down").actionPerformed(
                                new ActionEvent(cp.searchField, 0, "palette-down"));
                        assert cp.getActiveIndex() == 1 : "↓ 到行 1";
                        // Enter（搜索框 action）= 执行行 1（关于）并收起
                        hits[0] = 0;
                        cp.searchField.getActionMap().get("palette-up").actionPerformed(
                                new ActionEvent(cp.searchField, 0, "palette-up"));
                        assert cp.getActiveIndex() == 0 : "↑ 回行 0";
                        cp.searchField.postActionEvent();
                        assert hits[0] == 1 : "Enter 执行行 0（导出当前页）, got " + hits[0];
                        assert !cp.isOpen() : "执行后收起";
                        assert cp.getActiveIndex() == -1 : "关闭后激活行复位";
                        // 点击行执行（重开 → 全量 → 点行 2 = 关于）
                        hits[0] = 0;
                        cp.showPalette();
                        java.awt.Component row2 = cp.listPanel.getComponent(2);
                        row2.dispatchEvent(new java.awt.event.MouseEvent(row2, java.awt.event.MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                                row2.getWidth() / 2, row2.getHeight() / 2, 1, false, java.awt.event.MouseEvent.BUTTON1));
                        assert hits[0] == 2 : "点击行执行（关于）, got " + hits[0];
                        assert !cp.isOpen();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        System.out.println("AstCommandPalette self-check OK");
    }

    /**
     * 自检入口。
     */
    public static void main(String[] args) {
        new AstCommandPalette().selfCheck();
    }
}
