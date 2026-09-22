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

    /** 标签标题列表 */
    private final List<String> titles = new ArrayList<String>();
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
    /** 内容面板的卡片布局管理器 */
    private final CardLayout cards = new CardLayout();
    /** 内容面板集合，CardLayout 按索引切换显示 */
    private final JPanel cardPanel = new JPanel(cards) {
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
        anim.register("indX", theme().getAnimBase(), Easing::easeInOut);
        anim.register("indW", theme().getAnimBase(), Easing::easeInOut);
        anim.register("indY", theme().getAnimBase(), Easing::easeInOut);   // 竖向模式指示器（左侧竖条）
        anim.register("indH", theme().getAnimBase(), Easing::easeInOut);
        anim.register("content", theme().getAnimBase(), Easing::easeInOut);
        anim.setProgress("content", 1f);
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
            public void mousePressed(MouseEvent e) {
                if (!isEnabled()) return;
                int idx = tabIndexAt(e.getX(), e.getY());
                if (idx >= 0) setSelectedIndex(idx);
            }
            public void mouseExited(MouseEvent e) {
                if (hoverIndex != -1) { hoverIndex = -1; repaint(); }
            }
        });
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            public void mouseMoved(MouseEvent e) {
                if (!isEnabled()) return;
                int idx = tabIndexAt(e.getX(), e.getY());
                if (idx != hoverIndex) { hoverIndex = idx; repaint(); }
            }
        });
        addKeyListener(new KeyAdapter() {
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
     * @param tabTitles   标签标题数组
     * @param initialIndex 初始选中索引，范围为 0 到数组长度-1
     */
    public AstTabs(String[] tabTitles, int initialIndex) {
        this();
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
        cardPanel.add(panel, String.valueOf(titles.size() - 1));
        if (titles.size() == 1) cards.show(cardPanel, "0");
        repaint();
    }

    /**
     * 获取当前选中的标签索引。
     *
     * @return 选中索引，默认 0
     */
    public int getSelectedIndex() { return selected; }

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

    /**
     * 设置当前选中的标签索引。
     *
     * @param i 目标索引，超出范围或与当前值相同则忽略
     * @throws IndexOutOfBoundsException 如果 i 为负或 &gt;= 标签数量
     */
    public void setSelectedIndex(int i) {
        if (i < 0 || i >= titles.size() || i == selected) return;
        selected = i;
        cards.show(cardPanel, String.valueOf(i));
        anim.go("content", 0f, 1f);
        slideIndicator();
        repaint();
        fireStateChanged();
    }

    /** 计算每个标签的 X 坐标位置数组，从左到右排列。 */
    private int[] tabPositions() {
        FontMetrics fm = getFontMetrics(theme().getFontSmall());
        int[] xs = new int[titles.size()];
        int x = 0;
        for (int i = 0; i < titles.size(); i++) {
            xs[i] = x;
            x += 24 + fm.stringWidth(titles.get(i));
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
        int x = 0;
        FontMetrics fm = getFontMetrics(theme().getFontSmall());
        for (int i = 0; i < titles.size(); i++) {
            int w = 24 + fm.stringWidth(titles.get(i));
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
        if (mode == MODE_VERTICAL) {
            // 结构尺寸豁免（spec §9.3）：左内距=sidebarWidth 布局偏移量，非间距 token。
            cardPanel.setBorder(new EmptyBorder(0, sidebarWidth, 0, 0));
        } else {
            // 结构尺寸豁免（spec §9.3）：上内距=HEADER_H 标题栏高度常量，非间距 token。
            cardPanel.setBorder(new EmptyBorder(HEADER_H, 0, 0, 0));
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
                int w = 24 + fm.stringWidth(titles.get(i));
                if (i == selected) {
                    indXFrom = indXFrom + (indXTo - indXFrom) * anim.getProgress("indX");
                    indWFrom = indWFrom + (indWTo - indWFrom) * anim.getProgress("indW");
                    // 评审批 D：指示条宽 = 文字宽 + 8（原覆盖整个标签宽含 12px padding）
                    indXTo = x + (w - (fm.stringWidth(titles.get(i)) + 8)) / 2;
                    indWTo = fm.stringWidth(titles.get(i)) + 8;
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
        g2.setFont(theme().getFontSmall()); // S-9：标签为行文字 → small 档 14
        FontMetrics fm = g2.getFontMetrics();
        int[] xs = tabPositions();
        for (int i = 0; i < titles.size(); i++) {
            Color label = i == selected ? selectedInk()
                    : (i == hoverIndex ? hoverInk() : theme().getTextPrimary());
            g2.setColor(label);
            assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstTabs unselected text on fillBlank");
            if (mode == MODE_VERTICAL) {
                g2.drawString(titles.get(i), 12, i * ROW_H + (ROW_H - fm.getHeight()) / 2f + fm.getAscent());
            } else {
                g2.drawString(titles.get(i), xs[i] + 12, (HEADER_H - fm.getHeight()) / 2f + fm.getAscent());
            }
        }
        if (!indicatorInit && !titles.isEmpty()) {
            indicatorInit = true;
            indXFrom = xs[selected] + (24 - (fm.stringWidth(titles.get(selected)) + 8)) / 2;
            indXTo = indXFrom;
            indWFrom = fm.stringWidth(titles.get(selected)) + 8; // 评审批 D：文字宽+8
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

    /** 获取 preferred size，竖向模式根据标签数量计算高度。 */
    @Override
    public Dimension getPreferredSize() {
        if (mode == MODE_VERTICAL) {
            int h = Math.max(titles.size() * ROW_H, 200);
            return new Dimension(sidebarWidth + CONTENT_W, h);
        }
        return new Dimension(480, 240);
    }

    // --- Self-check ---

    /** 自检：验证标签增删、选中切换、事件派发、绘制、对比度、竖向模式及边界参数等。 */
    @Override
    protected void selfCheck() {
        // S-9 字号映射：标签行文字 = small 档 14（tabPositions 度量与 token 绑定）
        AstTabs f9 = new AstTabs(new String[]{"Tab1", "Tab2"}, 0);
        int[] xs = f9.tabPositions();
        assert xs[1] == 24 + f9.getFontMetrics(theme().getFontSmall()).stringWidth("Tab1")
                : "标签宽度度量应基于 small 档 14, xs[1]=" + xs[1];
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
            // 评审批 D 后指示条 = 文字宽+8 且在标签内居中（起点 = 标签起点+8），
            // 采样点取 (xs[1]+12, HEADER_H-1) 落在条内。
            int indX1 = 24 + t.getFontMetrics(theme().getFontSmall()).stringWidth("A");
            Color ind = new Color(img.getRGB(indX1 + 12, HEADER_H - 1), true);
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
                // 指示器（选中标签 1）：评审批 D 后条 = 文字宽+8 且在标签内居中（起点 = xs[1]+8），
                // 采样点取 xs[1]+12 落在条内
                int sx = 24 + getFontMetrics(theme().getFontSmall()).stringWidth("A") + 12;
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
            assert Math.abs(tw.indWTo - (tfm.stringWidth("标签一") + 8)) < 0.51f
                    : "指示条宽应为文字宽+8, got " + tw.indWTo;
            // hover 跟踪
            tw.dispatchEvent(new java.awt.event.MouseEvent(tw, java.awt.event.MouseEvent.MOUSE_MOVED,
                    System.currentTimeMillis(), 0, 5, 10, 0, false));
            assert tw.hoverIndex == 0 : "hover 应落在标签 0, got " + tw.hoverIndex;
            tw.dispatchEvent(new java.awt.event.MouseEvent(tw, java.awt.event.MouseEvent.MOUSE_EXITED,
                    System.currentTimeMillis(), 0, -1, -1, 0, false));
            assert tw.hoverIndex == -1 : "退出 hover 应清空";
        }
        System.out.println("AstTabs self-check OK");
    }

    public static void main(String[] args) {
        new AstTabs().selfCheck();
    }
}
