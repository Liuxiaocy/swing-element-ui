package org.swelement.ui;

import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Transfer 穿梭框 — 双列多选转移组件，左列为可选数据，右列为已选数据。
 *
 * 用法：
 * <pre>{@code
 *   List<AstTransfer.Item> data = new ArrayList<>();
 *   data.add(new AstTransfer.Item("1", "选项一"));
 *   data.add(new AstTransfer.Item("2", "选项二"));
 *   AstTransfer tf = new AstTransfer(data);
 *   tf.addChangeListener(selected -> System.out.println("已选 " + selected.size() + " 项"));
 *   frame.add(tf);
 *
 *   // 预设已选：
 *   tf.setSelectedKeys(Arrays.asList("2"));
 * }</pre>
 *
 * 设计：
 *  - 左面板：标题"列表" + 选项列表（JList，每项带勾选框），底部计数 X/Y。
 *  - 中间：垂直排列两个按钮"→"（移到右）、"←"（移到左）。
 *  - 右面板：标题"已选" + 已选项列表 + 底部计数。
 *  - 勾选框：自定义 CellRenderer 显示 □/☑ + label；选中项 PRIMARY 高亮。
 *  - 过滤：setFilterable(true) 后标题下方出现搜索框（简化：直接 JTextField + 过滤）。
 *  - 对比度：面板标题 TEXT_MAIN 白底；计数 TEXT_SECONDARY 白底；勾选框图标 TEXT_REGULAR。
 */
public class AstTransfer extends AstContainerComponent {
    /**
     * 穿梭框数据项。
     * key 为唯一标识，label 为显示文本。
     */
    public static final class Item {
        public final String key;
        public final String label;
        /**
         * 创建数据项。
         * @param key 唯一标识，不能为 null
         * @param label 显示文本，不能为 null
         */
        public Item(String key, String label) {
            if (key == null) throw new IllegalArgumentException("key must not be null");
            if (label == null) throw new IllegalArgumentException("label must not be null");
            this.key = key; this.label = label;
        }
    }

    private final java.util.LinkedHashMap<String, Item> allItems = new java.util.LinkedHashMap<String, Item>();
    private final java.util.LinkedHashSet<String> rightKeys = new java.util.LinkedHashSet<String>();
    // 临时勾选（待转移）
    private final java.util.LinkedHashSet<String> leftChecked = new java.util.LinkedHashSet<String>();
    private final java.util.LinkedHashSet<String> rightChecked = new java.util.LinkedHashSet<String>();
    private Consumer<List<Item>> changeListener;
    /** A5：转移变化多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<List<Item>>> changeListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<List<Item>>>();
    private boolean filterable = false;
    private String leftFilter = "";
    private String rightFilter = "";

    private JList<String> leftList, rightList;
    private DefaultListModel<String> leftModel, rightModel;
    private JLabel leftCount, rightCount;
    /** II1 面板级全选开关（默认关）。 */
    private boolean selectAllEnabled = false;
    /** II1 左右面板标题栏三态全选框（makeHeader 装配，开关控制可见性）。 */
    private AstTriStateCheckBox leftAllBox, rightAllBox;
    /** 派生态回写防递归（refreshHeaderChecks 的 setState 会再触发 ItemListener）。 */
    private boolean syncingAllBoxes;
    private JTextField leftSearch, rightSearch;

    // --- 尺寸档位（对齐 Element UI）---
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    /** 各档位行高（px）：S-12 选项行高统一两档 32/28（原 {32,28,24}，small 档不再另设 24），
     *  与 Select 选项 32（基准）/28（小档）节奏对齐；与 small 档 14px 字号配套。 */
    private static final int[] TIER_ROW_H = {32, 28, 28};
    private int tier = SIZE_DEFAULT;
    private int rowH = 28;
    private Font cellFont;

    // --- 布局常量 ---
    /** 与构造器里 {@code new BorderLayout(8, 0)} 的 hgap 一致。 */
    private static final int GAP_H = 8;
    private static final int SIDE_PANEL_W = 220;
    private static final int MIN_SIDE_PANEL_W = 180;
    /** 转移按钮左右至少留白，保证文字不贴按钮边缘（间距 S1：10→16 = getSpaceMd() 尺码档，静态常量直取）。 */
    private static final int BTN_MARGIN_H = 16;
    private static final int MIN_BUTTON_W = 48;

    /**
     * 勾选框 ink（勾选态边框 + 对勾）：primary 派生到对行底 fillBlank ≥3.0:1
     * （WCAG 1.4.11 非文字对比度；勾选状态的图形载体。AstTree.checkedFill ×0.9 加深同族；
     *   light fillBlank #FFFFFF 与旧白底一致）。
     *
     * @return 派生后的勾选框 ink
     */
    private static Color checkInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                org.swelement.core.theme.ThemeManager.getCurrent().getPrimary(),
                org.swelement.core.theme.ThemeManager.getCurrent().getFillBlank(), 3.0f);
    }

    // --- F4: 自定义文案与空态（i18n 批 2：默认值 key 化，自定义 setter 不变）---
    private String leftTitle = AstMessages.get("transfer.title.left");
    private String rightTitle = AstMessages.get("transfer.title.right");
    private String toRightText = "\u2192";
    private String toLeftText = "\u2190";
    private String emptyText = AstMessages.get("transfer.empty"); // ≠ empty.default（保形独立键，keymap 契约 6）
    private JLabel leftTitleLbl, rightTitleLbl;
    private AstButton toRightBtn, toLeftBtn;

    /**
     * 构造函数。
     * @param items 数据项列表，不能为 null，列表中也不能包含 null 元素
     * @throws IllegalArgumentException 如果 items 或其中任一 Item 为 null
     */
    public AstTransfer(List<Item> items) {
        try {
            allItems.putAll(assembleItems(items));   // 校验在 assembleItems 里：构造期抛出要先摘监听
        } catch (RuntimeException e) {
            throw failConstruction(e);
        }
        setFont(theme().getFontSmall()); // S-9：容器字体走主题（原 LAF 字体）；单元格/搜索/计数本就显式 small 档
        cellFont = theme().getFontSmall();
        applyTier();
        setLayout(new BorderLayout(8, 0));

        // 2026-11-30 间距审计：外沿原 0 贴边——md(16) 呼吸
        setBorder(new javax.swing.border.EmptyBorder(theme().getSpaceMd(), theme().getSpaceMd(), theme().getSpaceMd(), theme().getSpaceMd()));        add(buildLeftPanel(), BorderLayout.WEST);
        add(buildCenterPanel(), BorderLayout.CENTER);
        add(buildRightPanel(), BorderLayout.EAST);
        refreshModels();
    }

    /**
     * 数据装配（构造与 {@link #setData} 同源防漂移）：null 列表/null 项/重复 key 抛
     * IAE（重复 key 静默覆盖致 getSelected 丢项——批二十一复审口径），装配序返回。
     */
    private static java.util.LinkedHashMap<String, Item> assembleItems(List<Item> items) {
        if (items == null) throw new IllegalArgumentException("items must not be null");
        java.util.LinkedHashMap<String, Item> out = new java.util.LinkedHashMap<String, Item>();
        for (Item it : items) {
            if (it == null) throw new IllegalArgumentException("item must not be null");
            if (out.containsKey(it.key)) {
                throw new IllegalArgumentException("duplicate item key: " + it.key);
            }
            out.put(it.key, it);
        }
        return out;
    }

    /** A5：注册转移变化监听（多播，注册序触发）。null 抛 IAE。 */
    public void addChangeListener(java.util.function.Consumer<List<Item>> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        changeListeners.add(l);
    }

    /** A5：注销转移变化监听。null/未注册无操作。 */
    public void removeChangeListener(java.util.function.Consumer<List<Item>> l) { changeListeners.remove(l); }

    /**
     * 设置数据转移变化监听器。
     * 当用户通过勾选框和转移按钮操作数据时回调。
     * @param l 监听器回调，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addChangeListener} /
     *     {@link #removeChangeListener}。
     */
    @Deprecated
    public void setChangeListener(Consumer<List<Item>> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.changeListener = l;
    }

    /**
     * 是否启用搜索过滤功能。
     * 开启后在左右面板标题下方显示搜索框，可通过输入文本过滤列表。
     * @param f true 启用过滤，false 禁用
     */
    public void setFilterable(boolean f) {
        this.filterable = f;
        leftSearch.setVisible(f);
        rightSearch.setVisible(f);
        revalidate(); repaint();
    }

    /**
     * 是否启用顶部过滤框（默认 false）。
     */
    public boolean isFilterable() { return filterable; }

    /**
     * 程序灌入新数据集（W7-T2 增量口）：整体替换备选集合并重建两端列表模型
     * （校验与构造装配<b>同源</b>——null 列表/null 项/重复 key 抛 IAE；先装配后替换，
     * 校验失败时旧数据原样保持）。程序灌入≠用户操作：已选（右侧）、左右临时勾选
     * 一并清空，<b>不触发</b> changeListener（与 AndonBoard.addCall 同口径——数据装载
     * 不冒充用户选择）；过滤条件保留（refreshModels 按既有过滤重放）。
     *
     * @param items 新数据项列表，不能为 null，也不能包含 null 元素或重复 key
     * @throws IllegalArgumentException items 为 null、含 null 元素或含重复 key
     */
    public void setData(List<Item> items) {
        java.util.LinkedHashMap<String, Item> fresh = assembleItems(items);
        allItems.clear();
        allItems.putAll(fresh);
        rightKeys.clear();
        leftChecked.clear();
        rightChecked.clear();
        refreshModels();
    }

    /**
     * 预设已选数据项（右面板数据）。
     * 会清空之前的已选项，只保留传入的 key 对应的数据项。
     * 无效的 key（不在 allItems 中）会被忽略。
     *
     * @param keys 要设为已选的 key 集合，不能为 null
     * @throws IllegalArgumentException 如果 keys 为 null
     */
    public void setSelectedKeys(java.util.Collection<String> keys) {
        if (keys == null) throw new IllegalArgumentException("keys must not be null");
        rightKeys.clear();
        for (String k : keys) {
            if (k != null && allItems.containsKey(k)) rightKeys.add(k);
        }
        leftChecked.clear(); rightChecked.clear();
        refreshModels();
        fireChange();
    }

    /**
     * 返回当前已选数据项列表（按 key 顺序）。
     *
     * @return 当前已选数据项列表
     */
    public List<Item> getSelected() {
        List<Item> out = new ArrayList<Item>();
        for (String k : rightKeys) out.add(allItems.get(k));
        return out;
    }

    /**
     * 返回当前已选数据的 key 列表。
     *
     * @return 当前已选数据的 key 列表
     */
    /** M3-14 无障碍基础（批四十七回填）：语义名 = 待选/已选计数（locale-neutral，每次取用即刷新）。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new javax.swing.JComponent.AccessibleJComponent() { };
        }
        accessibleContext.setAccessibleName(org.swelement.framework.util.AstMessages.getFmt(
                "transfer.accessible.name", leftModel.size(), rightModel.size()));
        return accessibleContext;
    }

    public List<String> getSelectedKeys() {
        List<String> out = new ArrayList<String>();
        out.addAll(rightKeys);
        return out;
    }

    /** 构建左侧面板：标题、搜索框、选项列表、计数统计。 */
    private JComponent buildLeftPanel() {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(220, 240));
        p.setBorder(BorderFactory.createEmptyBorder()); // 归零内衬：非间距值，用标准空边框（spec §9.3 结构例外）
        leftSearch = new JTextField();
        leftSearch.setFont(theme().getFontSmall());
        leftSearch.setDisabledTextColor(theme().getTextDisabled());
        leftSearch.setBorder(BorderFactory.createCompoundBorder(
            roundedBorder(),
            BorderFactory.createEmptyBorder(2, theme().getSpaceSm(), 2, theme().getSpaceSm()))); // S1：搜索框左右垫 6→8（sm token）
        leftSearch.setVisible(false);
        leftSearch.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) {
            leftFilter = leftSearch.getText().trim().toLowerCase(java.util.Locale.ROOT);
            refreshModels();
        }});
        // header + search 用 BoxLayout 纵向堆叠在 NORTH 区（BorderLayout 每个方位只能放一个组件）
        JPanel top = new JPanel(); top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS)); top.setOpaque(false);
        top.add(makeHeader(leftTitle, true));
        top.add(leftSearch);
        p.removeAll();
        p.add(top, BorderLayout.NORTH);
        leftModel = new DefaultListModel<String>();
        leftList = makeList(leftModel);
        leftList.setCellRenderer(new TransferCellRenderer(true));
        leftList.setFont(theme().getFontSmall());
        leftList.setBackground(theme().getFillBlank());
        leftList.setSelectionBackground(theme().getFillBase());
        leftList.setSelectionForeground(theme().getTextPrimary());
        leftList.setVisibleRowCount(8);
        leftList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                int idx = leftList.locationToIndex(e.getPoint());
                if (idx < 0) return;
                String key = leftModel.get(idx);
                toggleSet(leftChecked, key);
                leftList.repaint();
            }
        });
        JScrollPane sp = new JScrollPane(leftList);
        sp.setBorder(roundedBorder()); // S-6：列表外框圆角 4（控件档）
        p.add(sp, BorderLayout.CENTER);
        leftCount = new JLabel("0 / 0");
        leftCount.setFont(theme().getFontSmall());
        leftCount.setForeground(theme().getTextRegular());
        leftCount.setBorder(new EmptyBorder(theme().getSpaceXs(), theme().getSpaceXs(), 0, 0)); // 归档：4→spaceXs（spec §9.3）
        p.add(leftCount, BorderLayout.SOUTH);
        return p;
    }

    /** 构建右侧面板：标题、搜索框、已选项列表、计数统计。 */
    private JComponent buildRightPanel() {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(SIDE_PANEL_W, 240));
        JPanel top = new JPanel(); top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS)); top.setOpaque(false);
        top.add(makeHeader(rightTitle, false));
        rightSearch = new JTextField();
        rightSearch.setFont(theme().getFontSmall());
        rightSearch.setDisabledTextColor(theme().getTextDisabled());
        rightSearch.setBorder(BorderFactory.createCompoundBorder(
            roundedBorder(),
            BorderFactory.createEmptyBorder(2, theme().getSpaceSm(), 2, theme().getSpaceSm()))); // S1：搜索框左右垫 6→8（sm token）
        rightSearch.setVisible(false);
        rightSearch.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) {
            rightFilter = rightSearch.getText().trim().toLowerCase(java.util.Locale.ROOT);
            refreshModels();
        }});
        top.add(rightSearch);
        p.add(top, BorderLayout.NORTH);
        rightModel = new DefaultListModel<String>();
        rightList = makeList(rightModel);
        rightList.setCellRenderer(new TransferCellRenderer(false));
        rightList.setFont(theme().getFontSmall());
        rightList.setBackground(theme().getFillBlank());
        rightList.setSelectionBackground(theme().getFillBase());
        rightList.setSelectionForeground(theme().getTextPrimary());
        rightList.setVisibleRowCount(8);
        rightList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                int idx = rightList.locationToIndex(e.getPoint());
                if (idx < 0) return;
                String key = rightModel.get(idx);
                toggleSet(rightChecked, key);
                rightList.repaint();
            }
        });
        JScrollPane sp = new JScrollPane(rightList);
        sp.setBorder(roundedBorder()); // S-6：列表外框圆角 4（控件档）
        p.add(sp, BorderLayout.CENTER);
        rightCount = new JLabel("0 / 0");
        rightCount.setFont(theme().getFontSmall());
        rightCount.setForeground(theme().getTextRegular());
        rightCount.setBorder(new EmptyBorder(theme().getSpaceXs(), theme().getSpaceXs(), 0, 0)); // 归档：4→spaceXs（spec §9.3）
        p.add(rightCount, BorderLayout.SOUTH);
        return p;
    }

    /** 构建中间面板：垂直排列"移到右"和"移到左"两个转移按钮。 */
    private JComponent buildCenterPanel() {
        JPanel p = new JPanel(); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); p.setOpaque(false);
        p.add(Box.createVerticalGlue());
        toRightBtn = new AstButton(toRightText, AstButton.Type.PRIMARY, false);
        sizeButton(toRightBtn, toRightText);
        toRightBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        toRightBtn.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { moveToRight(); }});
        p.add(toRightBtn);
        p.add(Box.createVerticalStrut(12));
        toLeftBtn = new AstButton(toLeftText, AstButton.Type.DEFAULT, false);
        sizeButton(toLeftBtn, toLeftText);
        toLeftBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        toLeftBtn.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { moveToLeft(); }});
        p.add(toLeftBtn);
        p.add(Box.createVerticalGlue());
        return p;
    }

    /**
     * S-6 圆角语义统一：1px 圆角线框（控件档——半径 4px（radiusBase，arc=直径 8））。
     * 替代原直角 {@code LineBorder}，与输入家族外观一致；
     * 描边色绘制时实时取主题 controlBorder（Wave4 C1 随族——注释原称「与输入家族一致」
     * 却取 borderBase，现改控件边框墨唯一取色口，1.4.11 ≥3:1；主题切换免重建）。
     */
    private final class RoundedLineBorder extends AbstractBorder {
        @Override public Insets getBorderInsets(Component c) { return new Insets(1, 1, 1, 1); }
        @Override public boolean isBorderOpaque() { return false; }
        /** 圆角半径（px）：radiusBase（4）。 */
        float radius() { return theme().getRadiusBase(); }
        @Override public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(theme().getControlBorder());   // Wave4 C1：borderBase → controlBorder（随输入族）
            g2.setStroke(new BasicStroke(1f));
            float r = radius();
            g2.draw(new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, w - 1f, h - 1f, r * 2f, r * 2f));
            g2.dispose();
        }
    }

    /** S-6：统一圆角线框工厂（左右列表滚动面板与搜索框共用）。 */
    private RoundedLineBorder roundedBorder() { return new RoundedLineBorder(); }

    /** 创建面板头部组件，包含标题文字。 */
    private JComponent makeHeader(String title, boolean left) {
        JPanel h = new JPanel(new BorderLayout());
        h.setOpaque(false);
        JLabel lbl = new JLabel(title);
        lbl.setFont(theme().getFontBase().deriveFont(Font.BOLD));
        lbl.setForeground(theme().getTextPrimary());
        lbl.setBorder(new EmptyBorder(0, 0, theme().getSpaceSm(), 0)); // 归档：8→spaceSm（spec §9.3）
        h.add(lbl, BorderLayout.WEST);
        if (left) leftTitleLbl = lbl; else rightTitleLbl = lbl;
        // II1 面板级三态全选框：无选/半选/全选（可见项口径，过滤时只作用于过滤结果）
        AstTriStateCheckBox box = buildSelectAllBox(left);
        box.setVisible(selectAllEnabled);
        box.setToolTipText(AstMessages.get("transfer.selectAll"));
        h.add(box, BorderLayout.EAST);
        if (left) leftAllBox = box; else rightAllBox = box;
        return h;
    }

    /** 创建带空态绘制的 JList，当列表为空时在列表区居中绘制空态提示文本。 */
    private JList<String> makeList(DefaultListModel<String> model) {
        return new JList<String>(model) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getModel().getSize() == 0 && !emptyText.isEmpty()) {
                    paintEmptyHint(g, this);
                }
            }
        };
    }

    /** 在列表区空态时居中绘制提示文本，使用 TEXT_REGULAR 颜色保证 WCAG AA 对比度。 */
    private void paintEmptyHint(Graphics g, JList<?> list) {
        // 空态提示是功能性文本，用 TEXT_REGULAR（6.1:1）而非 TEXT_PLACEHOLDER（1.7:1，不达 WCAG AA）
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstTransfer empty hint on fillBlank");
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setFont(theme().getFontSmall());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(theme().getTextRegular());
        g2.drawString(emptyText,
                (list.getWidth() - fm.stringWidth(emptyText)) / 2,
                list.getHeight() / 2 - fm.getHeight() / 2 + fm.getAscent());
        g2.dispose();
    }

    // --- F4 公开 API ---

    /**
     * 自定义左右两侧面板的标题文字。
     * @param left 左侧标题，不能为 null
     * @param right 右侧标题，不能为 null
     * @throws IllegalArgumentException 如果任意参数为 null
     */
    public void setTitles(String left, String right) {
        if (left == null) throw new IllegalArgumentException("left title must not be null");
        if (right == null) throw new IllegalArgumentException("right title must not be null");
        this.leftTitle = left;
        this.rightTitle = right;
        if (leftTitleLbl != null) leftTitleLbl.setText(left);
        if (rightTitleLbl != null) rightTitleLbl.setText(right);
        revalidate();
        repaint();
    }

    /**
     * 返回 {左标题, 右标题}。
     *
     * @return 长度为 2 的数组，依次为左、右面板标题
     */
    public String[] getTitles() { return new String[]{leftTitle, rightTitle}; }

    /**
     * 自定义中间两个转移按钮的显示文案。
     * 按钮宽度会随文案内容自适应，避免文字截断。
     * @param toRight 右移按钮文案，不能为 null
     * @param toLeft 左移按钮文案，不能为 null
     * @throws IllegalArgumentException 如果任意参数为 null
     */
    public void setButtonTexts(String toRight, String toLeft) {
        if (toRight == null) throw new IllegalArgumentException("toRight text must not be null");
        if (toLeft == null) throw new IllegalArgumentException("toLeft text must not be null");
        this.toRightText = toRight;
        this.toLeftText = toLeft;
        if (toRightBtn != null) { toRightBtn.setText(toRight); sizeButton(toRightBtn, toRight); }
        if (toLeftBtn != null) { toLeftBtn.setText(toLeft); sizeButton(toLeftBtn, toLeft); }
        revalidate();
        repaint();
    }

    /**
     * 返回 {右移按钮文案, 左移按钮文案}。
     *
     * @return 长度为 2 的数组，依次为右移、左移按钮文案
     */
    public String[] getButtonTexts() { return new String[]{toRightText, toLeftText}; }


    /**
     * 自定义列表为空时的提示文案。
     * 传入空串则不显示空态提示。
     * @param t 空态提示文本，不能为 null
     * @throws IllegalArgumentException 如果 t 为 null
     */
    public void setEmptyText(String t) {
        if (t == null) throw new IllegalArgumentException("empty text must not be null");
        this.emptyText = t;
        repaint();
    }

    /**
     * 返回当前空态提示文案。
     *
     * @return 当前空态提示文案
     */
    public String getEmptyText() { return emptyText; }

    /**
     * 将按钮的尺寸约束设置为文案自算宽度，防止 BoxLayout 将按钮压窄导致文字截断。
     * maximumSize 和 minimumSize 都同步设置，因为 BoxLayout 会从 preferred 压向 minimum。
     */
    private void sizeButton(AstButton b, String text) {
        Dimension p = b.getPreferredSize();
        Dimension d = new Dimension(Math.max(MIN_BUTTON_W, p.width), p.height);
        b.setMaximumSize(d);
        b.setMinimumSize(d);
    }

    /**
     * 将左面板勾选的项转移到右面板（已选）（W14-T3 解封——原私有 moveRight 提公开）。
     * <p>编程口与「→」按钮<b>同一实现同一通路</b>（按钮 actionPerformed 亦调本方法）：
     * 转移后刷新两面板并经 {@code fireChange} 派发（legacy 单槽先、A5 多播后，与按钮路径
     * 同源）。左面板无勾选项时为 no-op（不刷新不派发）。转移只动右面板已选集合，
     * 勾选态随后清空（转移完成语义）。</p>
     */
    public void moveToRight() {
        if (leftChecked.isEmpty()) return;
        for (String k : leftChecked) rightKeys.add(k);
        leftChecked.clear();
        refreshModels();
        fireChange();
    }

    /**
     * 将右面板勾选的项转移回左面板（可选）（W14-T3 解封——原私有 moveLeft 提公开）。
     * <p>编程口与「←」按钮同一实现同一通路（同 {@link #moveToRight()}）：移回后刷新并经
     * {@code fireChange} 派发。右面板无勾选项时为 no-op（不刷新不派发）。</p>
     */
    public void moveToLeft() {
        if (rightChecked.isEmpty()) return;
        for (String k : rightChecked) rightKeys.remove(k);
        rightChecked.clear();
        refreshModels();
        fireChange();
    }

    /**
     * 设置左右面板的临时勾选态（W14-T3；待转移标记回显——<b>≠ {@link #setSelectedKeys}
     * 的右面板内容预设</b>）。先清空两侧既有勾选再按传入 key 逐项登记：key 在右面板
     * （已选）登记右勾选、在左面板（待选）登记左勾选、无效 key（不在数据集中，含 null
     * 元素）忽略。仅改勾选标记与计数/标题栏三态派生，<b>不移动任何数据项、不改已选
     * 内容、不触发 change 监听器</b>（与勾选框点击路径同口径——勾选本身不是转移）。
     * 业务侧随后调 {@link #moveToRight()} / {@link #moveToLeft()} 完成转移（经 fireChange
     * 派发）。
     *
     * @param keys 要勾选的 key 集合，不能为 null
     * @throws IllegalArgumentException 如果 keys 为 null
     */
    public void setCheckedKeys(java.util.Collection<String> keys) {
        if (keys == null) throw new IllegalArgumentException("keys must not be null");
        leftChecked.clear();
        rightChecked.clear();
        for (String k : keys) {
            if (k == null || !allItems.containsKey(k)) continue;   // 无效 key 忽略（setSelectedKeys 同口径）
            if (rightKeys.contains(k)) rightChecked.add(k); else leftChecked.add(k);
        }
        refreshModels();
    }

    /** 在集合中切换 key 的存在状态（存在则移除，不存在则添加）。 */
    private void toggleSet(java.util.Set<String> set, String key) {
        if (set.contains(key)) set.remove(key); else set.add(key);
    }

    /** 根据当前已选状态和过滤条件刷新左右面板的模型数据。 */
    private void refreshModels() {
        leftModel.clear(); rightModel.clear();
        int leftTotal = 0, rightTotal = 0;
        for (Item it : allItems.values()) {
            if (rightKeys.contains(it.key)) {
                if (rightFilter.isEmpty() || it.label.toLowerCase(java.util.Locale.ROOT).contains(rightFilter)) {
                    rightModel.addElement(it.key);
                    rightTotal++;
                }
            } else {
                if (leftFilter.isEmpty() || it.label.toLowerCase(java.util.Locale.ROOT).contains(leftFilter)) {
                    leftModel.addElement(it.key);
                    leftTotal++;
                }
            }
        }
        leftCount.setText(leftChecked.size() + " / " + leftTotal);
        rightCount.setText(rightChecked.size() + " / " + rightTotal);
        refreshHeaderChecks();
    }

    // ==================== II1 面板全选/反选 ====================

    /**
     * 构建面板标题栏三态全选框。点击语义（覆盖三态循环）：
     * 进入 SELECTED → 勾选当前可见项全部；离开 SELECTED → 清除可见项勾选。
     * 勾选集合变化后 refreshHeaderChecks 回写派生态（无选/半选/全选）。
     *
     * @param left true=左面板（备选），false=右面板（已选）
     */
    private AstTriStateCheckBox buildSelectAllBox(final boolean left) {
        AstTriStateCheckBox box = new AstTriStateCheckBox();
        box.addItemListener(new java.awt.event.ItemListener() {
            /** 全选/取消：按点击方向批量改可见项勾选（syncing 期回写不响应）。 */
            @Override public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (syncingAllBoxes) return;
                syncingAllBoxes = true;
                try {
                    if (e.getStateChange() == java.awt.event.ItemEvent.SELECTED) {
                        checkAllVisible(left);
                    } else {
                        uncheckAllVisible(left);
                    }
                    refreshModels();
                    fireChange();
                } finally {
                    syncingAllBoxes = false;
                }
            }
        });
        return box;
    }

    /** 勾选面板当前可见项（过滤时只选过滤结果）。 */
    void checkAllVisible(boolean left) {
        DefaultListModel<String> m = left ? leftModel : rightModel;
        java.util.Set<String> checked = left ? leftChecked : rightChecked;
        for (int i = 0; i < m.size(); i++) checked.add(m.get(i));
    }

    /** 清除面板当前可见项的勾选。 */
    void uncheckAllVisible(boolean left) {
        DefaultListModel<String> m = left ? leftModel : rightModel;
        java.util.Set<String> checked = left ? leftChecked : rightChecked;
        for (int i = 0; i < m.size(); i++) checked.remove(m.get(i));
    }

    /** 由勾选/可见数量派生标题栏三态框状态（无选/半选/全选；回写期防递归）。 */
    private void refreshHeaderChecks() {
        if (leftAllBox == null || rightAllBox == null) return;
        syncingAllBoxes = true;
        try {
            leftAllBox.setState(deriveAllState(leftChecked.size(), leftModel.size()));
            rightAllBox.setState(deriveAllState(rightChecked.size(), rightModel.size()));
        } finally {
            syncingAllBoxes = false;
        }
    }

    /** 派生态：0 选或无可见=UNSELECTED；全可见已选=SELECTED；其余=INDETERMINATE。 */
    private static AstTriStateCheckBox.State deriveAllState(int checked, int visible) {
        if (visible == 0 || checked == 0) return AstTriStateCheckBox.State.UNSELECTED;
        if (checked >= visible) return AstTriStateCheckBox.State.SELECTED;
        return AstTriStateCheckBox.State.INDETERMINATE;
    }

    /**
     * 设置面板级全选开关（II1）：开启后两面板标题栏出现三态全选框
     * （无选→点击全选可见项；全选→点击清空可见项；半选=部分勾选）。
     * 默认 false。
     *
     * @param enabled true 开启
     */
    public void setSelectAllEnabled(boolean enabled) {
        this.selectAllEnabled = enabled;
        if (leftAllBox != null) leftAllBox.setVisible(enabled);
        if (rightAllBox != null) rightAllBox.setVisible(enabled);
        revalidate();
        repaint();
    }

    /** 面板级全选开关当前状态。 */
    public boolean isSelectAllEnabled() { return selectAllEnabled; }

    /** 触发变化监听器回调（legacy 槽先、A5 多播后，每监听独立快照列表）。 */
    private void fireChange() {
        if (changeListener != null) changeListener.accept(getSelected());             // legacy 槽先（原体）
        for (java.util.function.Consumer<List<Item>> l : changeListeners.snapshot()) l.accept(getSelected()); // A5 多播
    }

    /**
     * 计算组件的首选尺寸。
     * 高度随尺寸档位行高线性缩放，宽度为两侧面板 + 中列按钮区域之和。
     */
    @Override public Dimension getPreferredSize() {
        int h = 260 + (rowH - 28) * 8; // 基准 260，随档位行高线性缩放
        return new Dimension(2 * SIDE_PANEL_W + 2 * GAP_H + centerColumnWidth(), h);
    }

    /**
     * 计算组件的最小尺寸。
     * 左右面板可压缩到 180px，中列必须保住按钮所需最小宽度。
     */
    @Override public Dimension getMinimumSize() {
        // 左右面板可压缩到 180，中列必须保住按钮所需宽度（否则文案被夹断）
        return new Dimension(2 * MIN_SIDE_PANEL_W + 2 * GAP_H + centerColumnWidth(), 200);
    }

    /**
     * 根据中间两个转移按钮的实际文案宽度反推中列所需宽度。
     * 确保容器足够宽以容纳按钮文案，防止 BoxLayout 将按钮压窄导致文字截断。
     *
     * @return 中列宽度（px）
     */
    public int centerColumnWidth() {
        int w = MIN_BUTTON_W;
        for (AstButton b : new AstButton[]{ toRightBtn, toLeftBtn }) {
            if (b != null) w = Math.max(w, b.getPreferredSize().width + 2 * BTN_MARGIN_H);
        }
        return w;
    }
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    // --- 尺寸档位（对齐 Element UI）---
    /**
     * 设置组件尺寸档位。
     * @param tier 尺寸档位：SIZE_LARGE(0)、SIZE_DEFAULT(1)、SIZE_SMALL(2)
     * @throws IllegalArgumentException 如果 tier 超出范围
     */
    public void setSize(int tier) {
        if (tier < SIZE_LARGE || tier > SIZE_SMALL) throw new IllegalArgumentException("tier out of range: " + tier);
        this.tier = tier;
        applyTier();
        revalidate();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /** 应用尺寸档位配置：行高、字体大小、可视行数。 */
    private void applyTier() {
        this.rowH = TIER_ROW_H[tier];
        this.cellFont = theme().getFontSmall();
        // JList 可视行数随档位调整（整体高度同步变化）
        if (leftList != null) { leftList.setVisibleRowCount(8 - tier); rightList.setVisibleRowCount(8 - tier); }
    }

    /**
     * 自定义列表单元格渲染器：绘制勾选框（□/☑）和标签文本。
     * 选中项使用 PRIMARY 高亮背景，勾选框使用主题主色或边框色。
     */
    private class TransferCellRenderer implements ListCellRenderer<String> {
        private final boolean leftSide;
        /**
         * 创建渲染器实例。
         * @param left true 表示左面板渲染器，false 表示右面板渲染器
         */
        TransferCellRenderer(boolean left) { this.leftSide = left; }

        /**
         * 渲染单元格组件，绘制勾选框和标签。
         * @param list 关联的 JList
         * @param key 当前单元格的 key
         * @param index 当前单元格索引
         * @param isSelected 当前行是否被选中
         * @param cellHasFocus 当前单元格是否有焦点
         * @return 渲染后的 JPanel 组件
         */
        @Override public java.awt.Component getListCellRendererComponent(JList<? extends String> list, String key, int index, boolean isSelected, boolean cellHasFocus) {
            JPanel row = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    boolean checked = (leftSide && leftChecked.contains(key)) || (!leftSide && rightChecked.contains(key));
                    // 始终填充行底（fillBlank：light #FFFFFF 零变化、dark 下不再白底浅字；
                    // 保证文字对比度断言成立 + 行不透明）
                    g2.setColor(theme().getFillBlank());
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    if (isSelected) {
                        g2.setColor(theme().getFillBase());
                        g2.fillRect(0, 0, getWidth(), getHeight());
                    }
                    // 勾选框 □/☑（勾选态边框与对勾用派生 ink：对行底 fillBlank ≥3.0，WCAG 1.4.11）
                    // 间距 S1：勾选框左缘 10→16（md token）、框-文字 gap 6→8（sm token）
                    Color checkInk = checkInk();
                    int bx = theme().getSpaceMd(), by = (getHeight() - 14) / 2, bs = 14;
                    g2.setColor(checked ? checkInk : theme().getControlBorder());
                    g2.setStroke(new BasicStroke(1.4f));
                    g2.drawRoundRect(bx, by, bs, bs, 2, 2);
                    if (checked) {
                        g2.setColor(checkInk);
                        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g2.drawLine(bx+3, by+7, bx+6, by+10);
                        g2.drawLine(bx+6, by+10, bx+11, by+4);
                    }
                    // 文字
                    Item it = allItems.get(key);
                    String label = it == null ? key : it.label;
                    g2.setColor(theme().getTextPrimary());
                    assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstTransfer cell text");
                    g2.setFont(cellFont);
                    FontMetrics fm = g2.getFontMetrics();
                    int tx = bx + bs + theme().getSpaceSm(); // 文字左缘 = 勾选框 + gap（S1 公式化）
                    int baseY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                    String t = label; int maxW = getWidth() - tx - 2; // 右缘余量 2 维持旧观感（textX 30→38 后公式化）
                    if (fm.stringWidth(t) > maxW) {
                        String ell = "\u2026";
                        while (t.length() > 0 && fm.stringWidth(t) + fm.stringWidth(ell) > maxW) t = t.substring(0, t.length()-1);
                        t = t + ell;
                    }
                    g2.drawString(t, tx, baseY);
                    g2.dispose();
                }
            };
            row.setOpaque(false);
            row.setPreferredSize(new Dimension(list.getVisibleRowCount() > 0 ? 200 : 200, rowH));
            return row;
        }
    }

    /** 离屏渲染整个穿梭框组件（递归布局后绘制）。 */
    private static java.awt.image.BufferedImage renderTransfer(AstTransfer t) {
        t.setBounds(0, 0, 520, 260);
        layoutAll(t);
        java.awt.image.BufferedImage img =
            new java.awt.image.BufferedImage(520, 260, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { t.paint(g); } finally { g.dispose(); }
        return img;
    }

    /** 递归布局：对组件树逐层执行 doLayout，用于离屏渲染时铺展整棵子树。 */
    private static void layoutAll(java.awt.Component c) {
        c.doLayout();
        if (c instanceof java.awt.Container) {
            for (java.awt.Component ch : ((java.awt.Container) c).getComponents()) layoutAll(ch);
        }
    }

    /** 统计指定矩形区域内深色像素数量，用于校验空态文本是否被正确渲染。 */
    private static int countDark(java.awt.image.BufferedImage img, int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y1); y++) {
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x1); x++) {
                int p = img.getRGB(x, y);
                int a = (p >>> 24) & 0xFF;
                if (a < 100) continue;
                int r = (p >>> 16) & 0xFF, g = (p >>> 8) & 0xFF, b = p & 0xFF;
                if (r < 200 && g < 200 && b < 200) n++;
            }
        }
        return n;
    }

    /**
     * 主题切换时刷新列表底色：left/right JList 的 setBackground 是构建期快照属性，
     * 不随 paint 读取 token，需在此同步（dark 下不得残留构建期的白色列表底）。
     */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme, org.swelement.core.theme.Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        // 标题/计数 JLabel 构建期快照色滞留修复（2026-10-05 审查）
        java.awt.Color tp = newTheme.getTextPrimary(), tr = newTheme.getTextRegular();
        // 先递归刷标题色，再显式覆盖计数色（二审修复：上版顺序反了——递归把计数覆盖为 titlePrimary）
        for (java.awt.Component c : getComponents()) refreshHeaderColors(c, tp);
        if (leftCount != null) leftCount.setForeground(tr);
        if (rightCount != null) rightCount.setForeground(tr);
        // 选中态配色同源刷新（二审新发现：构建期快照切主题后滞留）
        if (leftList != null) {
            leftList.setSelectionBackground(newTheme.getFillBase());
            leftList.setSelectionForeground(newTheme.getTextPrimary());
        }
        if (rightList != null) {
            rightList.setSelectionBackground(newTheme.getFillBase());
            rightList.setSelectionForeground(newTheme.getTextPrimary());
        }
        if (leftList != null) leftList.setBackground(newTheme.getFillBlank());
        if (rightList != null) rightList.setBackground(newTheme.getFillBlank());
        if (leftSearch != null) leftSearch.setDisabledTextColor(newTheme.getTextDisabled());
        if (rightSearch != null) rightSearch.setDisabledTextColor(newTheme.getTextDisabled());
    }
    /** 递归刷新 JLabel 前景色为当前主题文字色（onThemeUpdated 联动）。 */
    private static void refreshHeaderColors(java.awt.Component c, java.awt.Color color) {
        if (c instanceof JLabel) c.setForeground(color);
        if (c instanceof java.awt.Container) {
            for (java.awt.Component k : ((java.awt.Container) c).getComponents()) refreshHeaderColors(k, color);
        }
    }


    /**
     * 自检方法：覆盖参数校验、数据转移逻辑、过滤功能、尺寸档位、自定义文案、空态渲染等。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        try { new AstTransfer(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null items must throw"; threw = false;
        try { new AstTransfer(new ArrayList<Item>() {{ add(null); }}); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null item must throw"; threw = false;
        try { new AstTransfer(new ArrayList<Item>()).setChangeListener(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null listener must throw"; threw = false;
        try { new AstTransfer(new ArrayList<Item>()).setSelectedKeys(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null keys must throw";

        // S-6 圆角线框：半径 = radiusBase（arc=直径语义 → 4px），角点无像素、边缘有描边
        AstTransfer rbOwner = new AstTransfer(new ArrayList<Item>());
        RoundedLineBorder rb = rbOwner.roundedBorder();
        assert rb.radius() == theme().getRadiusBase()
                : "Transfer 列表外框圆角应为 radiusBase, got " + rb.radius();
        Insets rbi2 = rb.getBorderInsets(rbOwner);
        assert rbi2.top == 1 && rbi2.left == 1 && rbi2.bottom == 1 && rbi2.right == 1
                : "Transfer 圆角框 insets 应为 1px, got " + rbi2;
        java.awt.image.BufferedImage rbi = new java.awt.image.BufferedImage(
                40, 20, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D rbg = rbi.createGraphics();
        try { rb.paintBorder(rbOwner, rbg, 0, 0, 40, 20); } finally { rbg.dispose(); }
        assert ((rbi.getRGB(0, 0) >>> 24) & 0xFF) < 8 : "Transfer 圆角框角点应无像素（圆角）";
        assert ((rbi.getRGB(0, 10) >>> 24) & 0xFF) > 200 : "Transfer 圆角框左缘中点应有描边";
        // Wave4 C1 像素钉：描边色 == controlBorder（撤修回 borderBase 即红——1.33:1 不达 1.4.11）
        {
            int p = rbi.getRGB(0, 10);
            Color got = new Color((p >> 16) & 0xFF, (p >> 8) & 0xFF, p & 0xFF);
            Color expect = theme().getControlBorder();
            int dd = Math.abs(got.getRed() - expect.getRed())
                    + Math.abs(got.getGreen() - expect.getGreen())
                    + Math.abs(got.getBlue() - expect.getBlue());
            assert dd <= 40 : "Transfer 圆角框描边应为 controlBorder, got " + got + " expect≈" + expect;
            assert !got.equals(new Color(theme().getBorderBase().getRGB()))
                    : "Transfer 圆角框描边不得为 borderBase（C1 修复前形态）";
        }

        // S-12 行高统一：选项行两档 32/28（large/default+small），不再有 24 档
        assert TIER_ROW_H[0] == 32 && TIER_ROW_H[1] == 28 && TIER_ROW_H[2] == 28
                : "Transfer 行高应收敛为 {32,28,28}, got " + java.util.Arrays.toString(TIER_ROW_H);

        List<Item> data = new ArrayList<Item>();
        data.add(new Item("1", "苹果"));
        data.add(new Item("2", "香蕉"));
        data.add(new Item("3", "橙子"));
        AstTransfer tf = new AstTransfer(data);
        assert tf.getSelected().size() == 0 : "初始已选为空";
        tf.setSelectedKeys(java.util.Arrays.asList("2"));
        assert tf.getSelectedKeys().equals(java.util.Arrays.asList("2")) : "预设已选 2";
        // 无效 key 被忽略
        tf.setSelectedKeys(java.util.Arrays.asList("99"));
        assert tf.getSelected().size() == 0 : "无效 key 被忽略";

        final int[] fired = {0};
        tf.setChangeListener(new Consumer<List<Item>>() { public void accept(List<Item> sel) { fired[0]++; }});
        // 左面板勾选 1 和 3 → 移到右
        tf.leftChecked.add("1"); tf.leftChecked.add("3");
        tf.moveToRight();
        assert tf.getSelectedKeys().size() == 2 : "moveToRight 后 2 项";
        assert tf.getSelectedKeys().contains("1") && tf.getSelectedKeys().contains("3");
        assert fired[0] == 1 : "changeListener 触发一次 fired=" + fired[0];
        // 右面板勾选 1 → 移到左
        tf.rightChecked.add("1");
        tf.moveToLeft();
        assert !tf.getSelectedKeys().contains("1") : "moveLeft 后 1 不在右";
        assert tf.getSelectedKeys().contains("3");
        assert fired[0] == 2 : "changeListener 第二次 fired=" + fired[0];

        // ---- A5：监听器多播样板全套（照抄 AstInputNumber 形态，Consumer<List<Item>>）----
        List<Item> a5data = new ArrayList<Item>();
        a5data.add(new Item("k1", "甲"));
        a5data.add(new Item("k2", "乙"));
        AstTransfer ta5 = new AstTransfer(a5data);
        final java.util.List<String> a5order = new java.util.ArrayList<String>();
        java.util.function.Consumer<List<Item>> l1 = sel -> a5order.add("一:" + sel.size());
        java.util.function.Consumer<List<Item>> l2 = sel -> a5order.add("二:" + sel.size());
        ta5.addChangeListener(l1);
        ta5.addChangeListener(l2);
        ta5.setSelectedKeys(java.util.Arrays.asList("k1"));   // 经 fire 点
        assert a5order.equals(java.util.Arrays.asList("一:1", "二:1"))
                : "① 双监听注册序触发: " + a5order;
        a5order.clear();
        ta5.removeChangeListener(l1);
        ta5.removeChangeListener(l1);
        ta5.removeChangeListener(null);
        ta5.removeChangeListener(sel -> {});
        ta5.setSelectedKeys(java.util.Arrays.asList("k2"));
        assert a5order.equals(java.util.Arrays.asList("二:1"))
                : "③ remove 幂等后仅 l2: " + a5order;
        boolean a5threw = false;
        try { ta5.addChangeListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
        assert a5threw : "④ add(null) 应抛 IAE";
        java.util.function.Consumer<List<Item>> l3 = sel -> a5order.add("三:" + sel.size());
        ta5.setChangeListener(l3);
        a5threw = false;
        try { ta5.setChangeListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
        assert a5threw : "⑤ 旧 setter null 仍抛 IAE（原行为原样）";
        a5order.clear();
        ta5.setSelectedKeys(java.util.Arrays.asList("k1", "k2"));
        assert a5order.equals(java.util.Arrays.asList("三:2", "二:2"))
                : "⑤ legacy 先/多播后: " + a5order;

        // --- II1 面板全选/反选（三态头） ---
        assert !tf.isSelectAllEnabled() : "面板全选默认关";
        tf.setSelectAllEnabled(true);
        assert tf.isSelectAllEnabled() && tf.leftAllBox.isVisible() && tf.rightAllBox.isVisible()
                : "开启后两面板三态框应可见";
        assert tf.leftAllBox.getState() == AstTriStateCheckBox.State.UNSELECTED : "初始应无选";
        tf.checkAllVisible(true);
        tf.refreshModels();
        assert tf.leftChecked.size() == 2 : "左全选应勾 2 可见项(1 已移右后左余 2,3), got " + tf.leftChecked.size();
        assert tf.leftAllBox.getState() == AstTriStateCheckBox.State.SELECTED : "全勾后应全选态";
        tf.uncheckAllVisible(true);
        tf.refreshModels();
        assert tf.leftChecked.isEmpty() && tf.leftAllBox.getState() == AstTriStateCheckBox.State.UNSELECTED
                : "清空后应无选态";
        // 半选派生：勾 3 一项
        tf.leftChecked.add("3");
        tf.refreshModels();
        assert tf.leftAllBox.getState() == AstTriStateCheckBox.State.INDETERMINATE : "部分勾选应半选态";

        // filterable 开关
        tf.setFilterable(true);
        assert tf.isFilterable();

        // EDT + 渲染校验
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstTransfer SC"); jf.setSize(800, 600); jf.setVisible(true);
                    List<Item> d2 = new ArrayList<Item>();
                    for (int i = 0; i < 5; i++) d2.add(new Item("k"+i, "项"+i));
                    AstTransfer t2 = new AstTransfer(d2);
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    cp.add(t2); jf.pack();
                    assert t2.getPreferredSize().width > 0;
                    // 离屏绘制 CellRenderer
                    JList<String> dummy = new JList<String>(new String[]{"k0"});
                    TransferCellRenderer r = t2.new TransferCellRenderer(true);
                    java.awt.Component c = r.getListCellRendererComponent(dummy, "k0", 0, false, false);
                    c.setSize(200, 28);
                    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(200, 28, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D gg = img.createGraphics();
                    try { c.paint(gg); } finally { gg.dispose(); }
                    int px = img.getRGB(2, 10); int a = (px >>> 24) & 0xFF;
                    assert a > 100 : "cell rendered alpha=" + a;
                    jf.dispose();
                } catch (Throwable e) { err[0] = e; }
            }});
        } catch (Throwable e) { err[0] = e; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // 尺寸档位（R1）：整体高度随档位单调缩放，非法档位抛异常
        AstTransfer tf3 = new AstTransfer(data);
        tf3.setSize(AstTransfer.SIZE_LARGE);
        int hL = tf3.getPreferredSize().height;
        tf3.setSize(AstTransfer.SIZE_DEFAULT);
        int hD = tf3.getPreferredSize().height;
        tf3.setSize(AstTransfer.SIZE_SMALL);
        int hS = tf3.getPreferredSize().height;
        // S-12 行高统一后 Transfer 只有两档行高节奏：large 32 > default/small 28（原 24 小档取消）
        assert hL > hD && hD == hS : "AstTransfer 档位高度应为 L>D==S（S-12 两档 32/28）, got "
                + hL + "," + hD + "," + hS;
        threw = false;
        try { tf3.setSize(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstTransfer 非法档位应抛异常";

        // --- F4: setTitles / setButtonTexts / 空态 ---
        AstTransfer tf4 = new AstTransfer(data);
        assert tf4.getTitles()[0].equals(AstMessages.get("transfer.title.left")) : "默认左标题（M2 同源比较）";
        assert tf4.getTitles()[1].equals(AstMessages.get("transfer.title.right")) : "默认右标题（M2 同源比较）";
        tf4.setTitles("待选列表", "已选列表");
        assert tf4.getTitles()[0].equals("待选列表") : "左标题";
        assert tf4.getTitles()[1].equals("已选列表") : "右标题";
        // 标题必须落到真实 JLabel，而不只是改了字段
        assert tf4.leftTitleLbl.getText().equals("待选列表") : "左标题未同步到 JLabel: " + tf4.leftTitleLbl.getText();
        assert tf4.rightTitleLbl.getText().equals("已选列表") : "右标题未同步到 JLabel: " + tf4.rightTitleLbl.getText();
        threw = false;
        try { tf4.setTitles(null, "x"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 左标题应抛异常";
        threw = false;
        try { tf4.setTitles("x", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 右标题应抛异常";

        assert tf4.getButtonTexts()[0].equals("\u2192") : "默认右移文案";
        assert tf4.getButtonTexts()[1].equals("\u2190") : "默认左移文案";
        int wArrow = tf4.toRightBtn.getMaximumSize().width;
        tf4.setButtonTexts("添加", "移除");
        assert tf4.toRightBtn.getText().equals("添加") : "右移文案未同步到按钮";
        assert tf4.toLeftBtn.getText().equals("移除") : "左移文案未同步到按钮";
        int wText = tf4.toRightBtn.getMaximumSize().width;
        assert wText > wArrow : "长文案按钮上限应变宽以免截断, got " + wArrow + " -> " + wText;
        tf4.setButtonTexts("全部添加到右侧", "全部移除到左侧");
        int wLong = tf4.toRightBtn.getMaximumSize().width;
        assert wLong > wText : "更长文案上限应更宽, got " + wText + " -> " + wLong;
        // 核心：上限不得小于 AstButton 自算的宽度，否则 BoxLayout 会夹紧导致文案截断
        assert wLong >= tf4.toRightBtn.getPreferredSize().width
            : "按钮上限 " + wLong + " 小于自算宽度 " + tf4.toRightBtn.getPreferredSize().width + "，文案会被截断";

        // 中列宽度必须由按钮文案反推：只放宽 maximumSize 不够，容器本身也得够宽
        // （历史问题：总宽写死 520 → 中列 520-220-220-16 = 64px，中文按钮被夹到 64px → 文字贴边/截断）
        int needBtn = Math.max(tf4.toRightBtn.getPreferredSize().width, tf4.toLeftBtn.getPreferredSize().width);
        assert tf4.centerColumnWidth() >= needBtn + 2 * BTN_MARGIN_H
            : "中列宽 " + tf4.centerColumnWidth() + " 不足：按钮需 " + needBtn + "px + 两侧留白 " + (2 * BTN_MARGIN_H);
        assert tf4.getPreferredSize().width >= 2 * SIDE_PANEL_W + 2 * GAP_H + tf4.centerColumnWidth()
            : "首选宽度未把中列所需宽度算进去，实际 " + tf4.getPreferredSize().width;
        // 布局级：按自身首选尺寸铺开后，按钮实际宽度不得小于文案所需宽度
        AstTransfer tl = new AstTransfer(data);
        tl.setButtonTexts("添加", "移除");
        tl.setSize(tl.getPreferredSize());
        layoutAll(tl);
        for (AstButton b : new AstButton[]{ tl.toRightBtn, tl.toLeftBtn }) {
            assert b.getWidth() >= b.getPreferredSize().width
                : "转移按钮被夹窄：实际宽 " + b.getWidth() + " < 文案所需 " + b.getPreferredSize().width
                  + "，文字会贴边/截断（按钮文案=\"" + b.getText() + "\"）";
        }
        threw = false;
        try { tf4.setButtonTexts(null, "x"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 右移文案应抛异常";
        threw = false;
        try { tf4.setButtonTexts("x", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 左移文案应抛异常";

        // 绘制级：左列清空后应居中绘制空态「无数据」，置空后不再绘制
        AstTransfer tf5 = new AstTransfer(data);
        tf5.setEmptyText("无数据");
        assert tf5.getEmptyText().equals("无数据") : "空态文案";
        tf5.setSelectedKeys(java.util.Arrays.asList("1", "2", "3")); // 左列清空
        int withHint = countDark(renderTransfer(tf5), 20, 80, 190, 180);
        tf5.setEmptyText("");
        int noHint = countDark(renderTransfer(tf5), 20, 80, 190, 180);
        assert withHint > 30 : "空态应绘制「无数据」文本, darkPixels=" + withHint;
        assert noHint == 0 : "setEmptyText(\"\") 后不应再绘制空态, darkPixels=" + noHint;
        threw = false;
        try { tf5.setEmptyText(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 空态文案应抛异常";

        // ---- 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：勾选框（对绘制实际使用的色断言）----
        // 勾选框边框 + 对勾均为 primary 状态色（勾选状态的图形载体）→ 须 ≥3.0（fillBlank 行底）。
        String savedXferTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(checkInk(), theme().getFillBlank(), tn + " AstTransfer 勾选框 on 行底", 3.0f);
                // Wave3 ⑥ N2：未选环（controlBorder token，1.4.11 ≥3:1）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstTransfer 未选环 on 行底 (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedXferTheme);
        }
        assert savedXferTheme.equals(theme().getName()) : "AstTransfer 自检应恢复原主题现场";

        // ---- dark 白底回归：列表行底 token 化后，深色主题下行底应为 fillBlank 且文字可见 ----
        // （列表/渲染行底曾硬编码 Color.WHITE，dark 下白底浅字；离屏整框渲染统计 → finally 恢复主题）
        String savedXferDarkTheme = theme().getName();
        final Throwable[] xferDarkErr = {null};
        try { javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    assertContrast(theme().getTextPrimary(), dfb, "AstTransfer cell text (" + dark + ")");
                    assert leftList.getBackground().equals(dfb) && rightList.getBackground().equals(dfb)
                            : dark + " 列表 setBackground 应为 fillBlank";
                    java.awt.image.BufferedImage dimg = renderTransfer(AstTransfer.this);
                    int fbCount = 0, whiteCount = 0;
                    for (int y = 0; y < dimg.getHeight(); y++)
                        for (int x = 0; x < dimg.getWidth(); x++) {
                            int p = dimg.getRGB(x, y);
                            if ((p >>> 24) < 8) continue;
                            int dS = Math.abs(((p >> 16) & 0xFF) - dfb.getRed())
                                    + Math.abs(((p >> 8) & 0xFF) - dfb.getGreen())
                                    + Math.abs((p & 0xFF) - dfb.getBlue());
                            if (dS <= 6) fbCount++;
                            if ((p & 0xFFFFFF) == 0xFFFFFF) whiteCount++;
                        }
                    assert fbCount > 5000 : dark + " 列表行底应大面积为 fillBlank, fbCount=" + fbCount;
                    assert whiteCount < 50 : dark + " 不应残留纯白行底, whiteCount=" + whiteCount;
                }
            } catch (Throwable t) { xferDarkErr[0] = t; }
        }}); } catch (Throwable t) { xferDarkErr[0] = t; }
        org.swelement.core.theme.ThemeManager.setCurrent(savedXferDarkTheme);
        if (xferDarkErr[0] != null) throw new RuntimeException(xferDarkErr[0]);
        assert savedXferDarkTheme.equals(theme().getName()) : "AstTransfer dark 分支后主题现场应恢复";

        // ---- W7-T2（2026-11-12）setData：程序灌入重置两端模型（选中清空、不触发 change）----
        List<Item> d7a = new ArrayList<Item>();
        d7a.add(new Item("1", "苹果"));
        d7a.add(new Item("2", "香蕉"));
        d7a.add(new Item("3", "橙子"));
        AstTransfer t7 = new AstTransfer(d7a);
        t7.setSelectedKeys(java.util.Arrays.asList("2"));
        t7.leftChecked.add("1");   // 预置临时勾选痕迹
        final int[] fired7 = {0};
        t7.setChangeListener(new Consumer<List<Item>>() { public void accept(List<Item> sel) { fired7[0]++; }});
        List<Item> d7b = new ArrayList<Item>();
        d7b.add(new Item("x", "甲"));
        d7b.add(new Item("y", "乙"));
        t7.setData(d7b);
        assert t7.rightModel.size() == 0 : "setData 后已选端应清空";
        assert t7.leftModel.size() == 2 : "新集应全落待选端, got " + t7.leftModel.size();
        assert t7.leftModel.get(0).equals("x") && t7.leftModel.get(1).equals("y")
                : "待选端内容与序应==新集";
        assert !t7.leftModel.contains("1") && !t7.rightModel.contains("2")
                : "旧数据不得残留";
        assert t7.getSelectedKeys().isEmpty() : "选中键应清空（getSelectedKeys 空）";
        assert t7.leftChecked.isEmpty() : "临时勾选应清空";
        assert fired7[0] == 0 : "程序灌入不得触发 changeListener, got " + fired7[0];
        // 旧 key 随旧数据退役（setData 后 setSelectedKeys 旧键被忽略）
        t7.setSelectedKeys(java.util.Arrays.asList("1"));
        assert t7.getSelectedKeys().isEmpty() : "旧 key 应随旧数据退役";
        // IAE 家族（与构造装配同源：null 列表 / null 项 / 重复 key）——先装配后替换，失败不半灌
        threw = false;
        try { t7.setData(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setData(null) 应 IAE";
        threw = false;
        List<Item> d7bad = new ArrayList<Item>();
        d7bad.add(new Item("ok", "好"));
        d7bad.add(null);
        try { t7.setData(d7bad); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setData 含 null 项应 IAE";
        assert t7.leftModel.size() == 2 : "校验失败的 setData 不得半灌（原子替换）";
        threw = false;
        List<Item> d7dup = new ArrayList<Item>();
        d7dup.add(new Item("dup", "甲"));
        d7dup.add(new Item("dup", "乙"));
        try { t7.setData(d7dup); } catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("dup"); }
        assert threw : "setData 重复 key 应 IAE 附 key";

        // ==================== W14-T3：moveToRight/moveToLeft 解封 + setCheckedKeys 勾选态 ====================

        // --- moveToRight/moveToLeft（编程口与按钮同一通路——走 fireChange，legacy+多播同派发）---
        List<Item> mvd = new ArrayList<Item>();
        mvd.add(new Item("m1", "甲")); mvd.add(new Item("m2", "乙")); mvd.add(new Item("m3", "丙"));
        AstTransfer tmv = new AstTransfer(mvd);
        final int[] mvFired = {0};
        java.util.function.Consumer<List<Item>> mvL = sel -> mvFired[0]++;
        tmv.addChangeListener(mvL);
        tmv.leftChecked.add("m1");
        tmv.moveToRight();
        assert tmv.getSelectedKeys().equals(java.util.Arrays.asList("m1")) : "moveToRight 编程口转移";
        assert mvFired[0] == 1 : "moveToRight 走 fireChange 通路（与按钮同源）";
        tmv.rightChecked.add("m1");
        tmv.moveToLeft();
        assert tmv.getSelectedKeys().isEmpty() : "moveToLeft 编程口移回";
        assert mvFired[0] == 2 : "moveToLeft 同样经 fireChange 派发";
        tmv.removeChangeListener(mvL);

        // --- setCheckedKeys：左右面板勾选态回显（≠ setSelectedKeys 右面板内容预设）---
        AstTransfer tck = new AstTransfer(mvd);
        final int[] ckFired = {0};
        tck.addChangeListener(sel -> ckFired[0]++);
        tck.setCheckedKeys(java.util.Arrays.asList("m1", "m3"));
        assert tck.leftChecked.size() == 2 && tck.leftChecked.contains("m1") && tck.leftChecked.contains("m3")
                : "左面板勾选态回显";
        assert tck.getSelectedKeys().isEmpty() : "勾选态不动已选内容（≠ setSelectedKeys）";
        assert ckFired[0] == 0 : "勾选不触发 change（未发生转移）";
        assert tck.leftAllBox.getState() == AstTriStateCheckBox.State.INDETERMINATE
                : "标题栏三态随勾选派生（2/3 = 半选）";
        tck.setCheckedKeys(java.util.Arrays.asList("m2"));
        assert tck.leftChecked.size() == 1 && tck.leftChecked.contains("m2")
                : "重复设置覆盖（先清后设）";
        // 已选端 key 的勾选落到右面板
        tck.setSelectedKeys(java.util.Arrays.asList("m3"));
        tck.setCheckedKeys(java.util.Arrays.asList("m3", "m2"));
        assert tck.rightChecked.contains("m3") && !tck.leftChecked.contains("m3")
                && tck.leftChecked.contains("m2")
                : "已选端 key 勾选入 rightChecked，待选端 key 入 leftChecked";
        // 无效 key 忽略；null 抛 IAE（同 setSelectedKeys 口径）
        tck.setCheckedKeys(java.util.Arrays.asList("nope"));
        assert tck.leftChecked.isEmpty() && tck.rightChecked.isEmpty()
                : "无效 key 忽略（先清后设后全空）";
        boolean ckIae = false;
        try { tck.setCheckedKeys(null); } catch (IllegalArgumentException e) { ckIae = true; }
        assert ckIae : "setCheckedKeys(null) 应 IAE（同 setSelectedKeys）";
        assert ckFired[0] == 1 : "setCheckedKeys 全程不触发 change（唯一一次 fire 来自 setSelectedKeys(m3)）, got "
                + ckFired[0];

        System.out.println("AstTransfer self-check OK");
    }
    /**
     * 自检入口：执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstTransfer(new ArrayList<Item>()).selfCheck();
    }
}
