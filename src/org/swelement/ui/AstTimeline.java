package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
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
 * }</pre>
 *
 * 设计：
 *  - 垂直布局，左侧 20px 处一条灰色竖线（BORDER_BASE，2px 宽）。
 *  - 每个 item：左侧时间戳节点（圆形，类型色填充），右侧内容卡片（白底 BORDER_BASE 边框圆角）。
 *  - 节点直径 12px，类型色：PRIMARY/SUCCESS/WARNING/DANGER/INFO。
 *  - 时间戳文字 TEXT_SECONDARY 13px，标题 TEXT_MAIN 粗体 14px，描述 TEXT_REGULAR 13px。
 *  - 卡片 hover 时背景过渡到 FILL_BASE（Animator 150ms easeInOut）。
 *  - 对比度：标题/描述/时间戳均白底，断言校验。
 */
public class AstTimeline extends AstDisplayComponent {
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

        /**
         * 构造简略项（无描述、无图标）。
         *
         * @param timestamp 时间戳
         * @param title     标题
         * @param type      类型
         */
        public Item(String timestamp, String title, Type type) { this(timestamp, title, null, type, null); }
        /**
         * 构造完整项（含描述、无图标）。
         *
         * @param timestamp   时间戳
         * @param title       标题
         * @param description 描述
         * @param type        类型
         */
        public Item(String timestamp, String title, String description, Type type) {
            this(timestamp, title, description, type, null);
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
            this(timestamp, title, null, type, icon);
        }
        /**
         * 完整构造器。
         *
         * @param timestamp   时间戳
         * @param title       标题
         * @param description 描述（可为 null）
         * @param type        类型
         * @param icon        图标类型（可为 null）
         * @throws IllegalArgumentException 如果 timestamp、title 或 type 为 null
         */
        public Item(String timestamp, String title, String description, Type type, AstIcon.Type icon) {
            if (timestamp == null) throw new IllegalArgumentException("timestamp must not be null");
            if (title == null) throw new IllegalArgumentException("title must not be null");
            if (type == null) throw new IllegalArgumentException("type must not be null");
            this.timestamp = timestamp; this.title = title; this.description = description;
            this.type = type; this.icon = icon;
        }

        /**
         * 获取节点图标类型。
         *
         * @return 节点图标类型
         */
        public AstIcon.Type getIcon() { return icon; }
    }

    /** 事件项列表（构造后不可变） */
    private final List<Item> items;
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
    /** 卡片起始 X 坐标 */
    private static final int CARD_X = 48;
    /** 卡片内边距 */
    private static final int CARD_PAD = 12;
    /** 每项高度 */
    private static final int ROW_H = 72;
    /** 相邻项间距 */
    private static final int GAP = 16;

    /**
     * 构造时间线组件。
     *
     * @param items 事件项列表，不可为 null、空或包含 null 元素
     * @throws IllegalArgumentException 如果 items 或任一 item 为 null，或 items 为空
     */
    public AstTimeline(List<Item> items) {
        if (items == null) throw new IllegalArgumentException("items must not be null");
        if (items.isEmpty()) throw new IllegalArgumentException("items must not be empty");
        for (Item it : items) if (it == null) throw new IllegalArgumentException("item must not be null");
        this.items = new ArrayList<Item>(items);
        for (int i = 0; i < this.items.size(); i++) {
            anim.register("hover_" + i, theme().getAnimFast(), Easing::easeInOut);
        }
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                int y = e.getY();
                int hovered = -1;
                for (int i = 0; i < AstTimeline.this.items.size(); i++) {
                    int top = i * (ROW_H + GAP);
                    if (y >= top && y < top + ROW_H) { hovered = i; break; }
                }
                for (int i = 0; i < AstTimeline.this.items.size(); i++) {
                    float target = (i == hovered) ? 1f : 0f;
                    if (Math.abs(anim.getProgress("hover_" + i) - target) > 0.01f) {
                        anim.goTo("hover_" + i, target);
                    }
                }
            }
        });
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseExited(java.awt.event.MouseEvent e) {
                for (int i = 0; i < items.size(); i++) {
                    anim.goTo("hover_" + i, 0f);
                }
            }
        });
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

    /** 获取首选尺寸：宽度 440px，高度由项数计算。 */
    @Override public Dimension getPreferredSize() {
        int n = items.size();
        int h = n * ROW_H + (n - 1) * GAP;
        return new Dimension(440, h);
    }
    /** 获取最小尺寸：宽度 320px，高度至少一行。 */
    @Override public Dimension getMinimumSize() { return new Dimension(320, ROW_H); }
    /** 禁用优化绘制以确保动画过渡正确。 */
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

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

    /** 自绘时间线：竖线 + 类型色节点 + 内容卡片 + 标题/时间戳/描述文字。 */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int n = items.size();
        int totalH = n * ROW_H + (n - 1) * GAP;
        // 竖线
        g2.setColor(theme().getBorderBase());
        g2.setStroke(new BasicStroke(LINE_W));
        g2.drawLine(LINE_X, 0, LINE_X, totalH);
        // 每项
        for (int i = 0; i < n; i++) {
            Item it = items.get(i);
            int top = i * (ROW_H + GAP);
            float hover = anim.getProgress("hover_" + i);
            // 节点
            Color tc = typeColor(it.type);
            if (it.icon != null) {
                // 带图标：节点放大到 20px，类型色填充 + 内部 16px 白色图标。
                // 白色图标属「白字彩底实心态」，沿用官方配色，不做 AA 断言。
                float ir = ICON_NODE_D / 2f;
                Ellipse2D inode = new Ellipse2D.Float(NODE_X - ir, top + ROW_H/2f - ir, ICON_NODE_D, ICON_NODE_D);
                g2.setColor(tc);
                g2.fill(inode);
                Graphics2D ig = (Graphics2D) g2.create();
                ig.translate(Math.round(NODE_X - ICON_SIZE/2f), Math.round(top + ROW_H/2f - ICON_SIZE/2f));
                AstIcon.paintIcon(ig, it.icon, Color.WHITE, ICON_SIZE, 0f);
                ig.dispose();
            } else {
                // 素节点：类型色小圆点（实心语义色小点家族，同 AstBadge/AstTag 例外口径）。
                // WCAG 1.4.11 豁免：节点为竖线上的位置标记，条目信息由相邻卡片文字
                // （标题/时间戳/描述）承载；类型色为补充强调，非理解内容的必需图形。
                Ellipse2D node = new Ellipse2D.Float(NODE_X - NODE_D/2f, top + ROW_H/2f - NODE_D/2f, NODE_D, NODE_D);
                g2.setColor(tc);
                g2.fill(node);
                // 评审批 D：节点白色 α220 2px 描边移除（fillBlank 底上属多余装饰）
            }
            // 卡片（评审批 D：卡片包裹可选、默认关——EP 时间线为纯文字列；
            // 开启时保留 fillBlank→fillBase 悬停渐变与 1px 边框）
            Color bg = theme().getFillBlank();
            // 卡片几何提到开关之外（标题/时间戳省略宽度也依赖 cardW；cardY 定位文字行）
            int cardY = top;
            int cardW = getWidth() - CARD_X - 4;
            if (cardEnabled) {
                int cardH = ROW_H;
                bg = lerp(theme().getFillBlank(), theme().getFillBase(), hover);
                g2.setColor(bg);
                g2.fillRoundRect(CARD_X, cardY, cardW, cardH, theme().getRadiusBase(), theme().getRadiusBase());
                g2.setColor(theme().getBorderBase());
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(CARD_X, cardY, cardW, cardH, theme().getRadiusBase(), theme().getRadiusBase());
            }
            // 文字
            g2.setFont(theme().getFontBase().deriveFont(Font.BOLD));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(theme().getTextPrimary());
            assertContrast(theme().getTextPrimary(), bg, "AstTimeline title");
            g2.drawString(ellipsize(g2, fm, it.title, cardW - 2 * CARD_PAD), CARD_X + CARD_PAD, cardY + 22);
            // 时间戳
            g2.setFont(theme().getFontSmall());
            fm = g2.getFontMetrics();
            g2.setColor(theme().getTextRegular());
            assertContrast(theme().getTextRegular(), bg, "AstTimeline timestamp");
            g2.drawString(ellipsize(g2, fm, it.timestamp, cardW - 2 * CARD_PAD), CARD_X + CARD_PAD, cardY + ROW_H - 12);
            // 描述（如有）
            if (it.description != null) {
                g2.setFont(theme().getFontSmall());
                fm = g2.getFontMetrics();
                g2.setColor(theme().getTextRegular());
                String desc = ellipsize(g2, fm, it.description, cardW - 2 * CARD_PAD);
                int descX = CARD_X + CARD_PAD;
                int descY = cardY + 22 + fm.getHeight() + 2;
                if (descY < cardY + ROW_H - 18) {
                    g2.drawString(desc, descX, descY);
                }
            }
        }
        g2.dispose();
    }

    /** 字符串超长时截断并省略号（...）替换。 */
    private static String ellipsize(Graphics2D g2, FontMetrics fm, String s, int maxW) {
        if (fm.stringWidth(s) <= maxW) return s;
        String ell = "\u2026";
        while (s.length() > 0 && fm.stringWidth(s) + fm.stringWidth(ell) > maxW) s = s.substring(0, s.length()-1);
        return s + ell;
    }

    /** 自检：验证空值校验、preferredSize、离屏绘制、对比度断言、带图标节点、结构像素校验。 */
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
        assert tl.getPreferredSize().height == 3 * 72 + 2 * 16 : "preferredHeight";
        assert tl.getPreferredSize().width == 440;

        // 离屏绘制校验对比度断言
        tl.setSize(440, tl.getPreferredSize().height);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                440, tl.getPreferredSize().height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { tl.paint(gg); } finally { gg.dispose(); }
        // 节点区域像素应有颜色（PRIMARY 蓝色）
        int nodePx = img.getRGB(20, 36);
        int a = (nodePx >>> 24) & 0xFF;
        assert a > 120 : "节点绘制不透明 alpha=" + a;
        // 卡片区像素应不透明
        int cardPx = img.getRGB(60, 10);
        int ca = (cardPx >>> 24) & 0xFF;
        assert ca > 120 : "卡片绘制不透明 alpha=" + ca;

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
        int px0 = mimg.getRGB(NODE_X + 8, ROW_H / 2);
        assert ((px0 >>> 24) & 0xFF) > 120 : "icon node opaque, alpha=" + ((px0 >>> 24) & 0xFF);
        assert (px0 & 0xFFFFFF) == primRgb
                : "icon node enlarged to 20px (PRIMARY painted at r=8), got " + Integer.toHexString(px0 & 0xFFFFFF);
        int px1 = mimg.getRGB(NODE_X + 8, (ROW_H + GAP) + ROW_H / 2);
        boolean painted1 = ((px1 >>> 24) & 0xFF) > 120 && (px1 & 0xFFFFFF) == infoRgb;
        assert !painted1 : "plain node must stay 12px (nothing painted at r=8)";

        // ---- dark 白底回归：卡片底 token 化后，深色主题下卡片底像素应为 fillBlank ----
        // （卡片底曾硬编码 Color.WHITE，dark 下白底浅字；参照 AstTree 修复模式 → finally 恢复主题）
        String savedTlTheme = theme().getName();
        final Throwable[] tlDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark", "element-mac-dark"}) {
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
                    int px = dimg.getRGB(400, 40);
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
}
