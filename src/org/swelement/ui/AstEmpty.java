package org.swelement.ui;

import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstIcon;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * 空状态 Empty — 用于数据为空、无权限、出错等场景的占位展示。
 *
 * 用法：
 *   AstEmpty empty = new AstEmpty("暂无数据");
 *   empty.setImage(customIcon);              // 自定义插图（优先级最高）
 *   empty.setIconType(AstIcon.SEARCH);       // 或指定 AstIcon 类型作为插图
 *   empty.setDescription("没有找到相关内容");
 *   empty.setAction(new AstButton("刷新", AstButton.Type.PRIMARY, false)); // 可选操作按钮
 *
 * 设计：
 *  - 竖向布局：插图（自定义 Icon / AstIcon / 内置默认空插图）→ 描述文字 → 可选操作按钮。
 *  - 三者作为**一个整体居中**：既水平居中，也在容器内垂直居中（父容器被拉高时不会
 *    出现「图标钉顶、文字居中、按钮掉底」）。可用 {@link #setIconSize(int)} 调整插图。
 *  - 描述走主题 TEXT_REGULAR（WCAG AA），插图墨走 textPlaceholder token，纯装饰不断言对比度。
 *  - 纯展示组件（AstDisplayComponent 子类），默认箭头光标。
 */
public class AstEmpty extends AstDisplayComponent {
    /** 自定义插图（最高优先级，覆盖 iconType）。 */
    private Icon image;        // 自定义插图（最高优先）
    /** AstIcon 序数值（image 为空时绘制；-1 = 内置默认空插图）。 */
    private int iconType = -1; // AstIcon 序数值（image 为空时绘制；-1 = 内置默认空插图）
    /** 插图尺寸（像素），受 {@link #ICON_MIN_SIZE} 和 {@link #ICON_MAX_SIZE} 钳制。 */
    private int iconSize = 64;
    /** 描述文字（默认取资源包 empty.default；业务显式传入/设置的文案不迁移）。 */
    private String description = AstMessages.get("empty.default");
    /** 可选操作区（按钮/链接）。 */
    private JComponent action;

    /** 四周边距。间距 S2：12 系→16（md 档）；下方墨迹带扫描探针公式同步（yy 从字面 12 改引 PAD）。 */
    static final int PAD = 16;
    /** 图标与描述文字之间的间距。间距 S2：12→16。 */
    private static final int GAP_ICON_TEXT = 16;
    /** 描述文字与操作按钮之间的间距。间距 S2：20→24（lg 档，文案↔按钮主拔高）。 */
    private static final int GAP_TEXT_ACTION = 24;
    /** 描述文字行高。 */
    private static final int DESC_LINE_H = 22;
    /** 插图尺寸允许区间（AstIcon 静态绘制器上限为 64，见 {@link #effIconSize()}）。 */
    public static final int ICON_MIN_SIZE = 24, ICON_MAX_SIZE = 160;

    /** 创建默认空状态组件，描述为"暂无数据"。 */
    public AstEmpty() { }

    /**
     * 创建指定描述文字的空状态组件。
     *
     * @param description 描述文字
     */
    public AstEmpty(String description) { this.description = description; }

    /**
     * 设置描述文字。
     *
     * @param d 描述文字（null 会转换为空字符串）
     */
    public void setDescription(String d) {
        if (d == null) d = "";
        this.description = d; revalidate(); repaint();
    }
    /**
     * 获取当前描述文字。
     *
     * @return 描述文字
     */
    public String getDescription() { return description; }

    /** 自定义插图（Icon）。设置后忽略 iconType。
     * @param img 自定义插图（Icon），可为 null
     */
    public void setImage(Icon img) { this.image = img; this.iconType = -1; revalidate(); repaint(); }

    /** 用 AstIcon 类型作为插图（覆盖自定义 image）。
     * @param astIconType AstIcon 类型（ordinal 值），-1 表示清除自定义 image
     */
    public void setIconType(int astIconType) { this.iconType = astIconType; this.image = null; revalidate(); repaint(); }

    /**
     * 用 {@link AstIcon.Type} 指定插图（类型安全写法，等价于 {@code setIconType(t.ordinal())}）。
     * 传 {@code null} 回到内置默认空插图。
     *
     * @param t AstIcon 类型；传 {@code null} 回到内置默认空插图
     */
    public void setIconType(AstIcon.Type t) { setIconType(t == null ? -1 : t.ordinal()); }

    /**
     * 设置插图尺寸，值会被钳制在 [{@link #ICON_MIN_SIZE}, {@link #ICON_MAX_SIZE}] 范围内。
     *
     * @param s 插图尺寸（像素）
     */
    public void setIconSize(int s) { this.iconSize = Math.max(ICON_MIN_SIZE, Math.min(ICON_MAX_SIZE, s)); revalidate(); repaint(); }

    /** 可选操作区（按钮/链接）。传 null 移除。
     * @param a 操作区组件，传 null 移除
     */
    public void setAction(JComponent a) {
        if (this.action != null) remove(this.action);
        this.action = a;
        if (a != null) { a.setAlignmentX(0.5f); add(a); }
        revalidate(); repaint();
    }
    /**
     * 获取当前操作区组件。
     *
     * @return 操作区组件，未设置返回 null
     */
    public JComponent getAction() { return action; }

    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /*
     * AstIcon 静态绘制器只接受 [8,64] 的边长，且坐标原点即图标左上角。
     * iconType 路径必须用这个夹紧后的边长，否则「按 iconSize 预留的布局」会与
     * 「实际绘制的 64px」不一致（曾出现 72 预留 / 64 实画，内容块尺寸算错）。
     */
    /**
     * 计算实际生效的插图尺寸（iconType 路径钳制到 AstIcon 上限 64px）。
     *
     * @return 生效的插图边长
     */
    private int effIconSize() { return Math.max(8, Math.min(64, iconSize)); }

    /** 获取插图实际绘制宽度。 */
    private int imgW() {
        if (image != null) return image.getIconWidth();
        return iconType >= 0 ? effIconSize() : iconSize;
    }
    /** 获取插图实际绘制高度。 */
    private int imgH() {
        if (image != null) return image.getIconHeight();
        return iconType >= 0 ? effIconSize() : iconSize;
    }

    /** 基础宽度：不含描述折行计算（否则 getPreferredSize 会递归调用自己）。 */
    private int baseWidth() {
        int w = Math.max(imgW(), 200);
        if (action != null) w = Math.max(w, action.getPreferredSize().width + 2 * PAD);
        return w;
    }
    /** 折行计算用的宽度：已布局时用真实宽度，否则退回首选宽度。 */
    private int wrapWidth() { return getWidth() > 0 ? getWidth() : baseWidth(); }

    private int descLines() {
        if (description == null || description.isEmpty()) return 1;
        int per = Math.max(8, Math.max(120, wrapWidth() - 2 * PAD) / 15);
        return Math.max(1, (description.length() + per - 1) / per);
    }
    private int descHeight() { return descLines() * DESC_LINE_H; }

    /**
     * 「图标 + 描述 + 按钮」整块的高度。
     * 三者必须作为**一个整体**参与布局/绘制，否则父容器一拉高就会出现
     * 「图标钉在顶部、文字居中、按钮掉到最底部」——这正是本次修复的缺陷。
     */
    private int blockHeight() {
        int h = imgH() + GAP_ICON_TEXT + descHeight();
        if (action != null) h += GAP_TEXT_ACTION + action.getPreferredSize().height;
        return h;
    }
    /** 内容块顶端 y：整体垂直居中；组件比内容还矮时退化为 PAD。 */
    private int blockTop() { return Math.max(PAD, (getHeight() - blockHeight()) / 2); }

    @Override public Dimension getPreferredSize() {
        return new Dimension(baseWidth(), 2 * PAD + blockHeight());
    }

    /** 纵向不应被父容器拉伸（BoxLayout 会读 maximumSize 决定分多少高度）。 */
    @Override public Dimension getMaximumSize() {
        Dimension p = getPreferredSize();
        return new Dimension(Integer.MAX_VALUE, p.height);
    }

    @Override public void doLayout() {
        if (action != null) {
            Dimension ps = action.getPreferredSize();
            int ax = (getWidth() - ps.width) / 2;
            int ay = blockTop() + imgH() + GAP_ICON_TEXT + descHeight() + GAP_TEXT_ACTION;
            action.setBounds(ax, ay, ps.width, ps.height);
        }
    }

    /**
     * 绘制空状态组件：插图（自定义 Icon / AstIcon / 内置默认插图）→ 描述文字 → 可选操作按钮。
     * 三者作为整体水平和垂直居中。
     */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int cx = getWidth() / 2;
        int iw = imgW(), ih = imgH();
        int ix = cx - iw / 2, iy = blockTop();
        if (image != null) {
            image.paintIcon(this, g2, ix, iy);
        } else if (iconType >= 0 && iconType < AstIcon.Type.values().length) {
            // AstIcon.paintIcon 的坐标原点就是「图标左上角」——它**不会**自己定位。
            // 所以必须先把画布平移到居中位置，否则图标会被画在 (0,0)，
            // 即父容器左上角（这就是「icon 跑到左上角」的直接成因）。
            Graphics2D ig = (Graphics2D) g2.create();
            ig.translate(ix, iy);
            try {
                AstIcon.paintIcon(ig, AstIcon.Type.values()[iconType], theme().getTextRegular(), effIconSize(), 0f);
            } finally {
                ig.dispose();
            }
        } else {
            paintDefaultIllustration(g2, ix, iy, iw, ih);
        }
        // 描述
        g2.setColor(theme().getTextRegular());
        // S-1：断言基准面 fillBlank（light #FFFFFF 与旧 WHITE 一致；dark 下断言不再失真）
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstEmpty description");
        Font f = theme().getFontSmall();
        g2.setFont(f);
        FontMetrics fm = g2.getFontMetrics(f);
        int dy = iy + ih + GAP_ICON_TEXT;
        drawWrappedCenter(g2, description, cx, dy, getWidth() - 2 * PAD, fm);
        g2.dispose();
    }

    /**
     * 绘制内置默认空插图：轻灰圆角"盒子" + 一条盖线 + 圆点装饰，纯装饰性。
     *
     * @param g2 图形上下文
     * @param x  插图左上角 x
     * @param y  插图左上角 y
     * @param w  插图宽度
     * @param h  插图高度
     */
    private void paintDefaultIllustration(Graphics2D g2, int x, int y, int w, int h) {
        // S-1 token 化：插图墨 = textPlaceholder（light #C0C4CC 与旧硬编码逐位一致；dark 随主题浅灰）
        Color line = theme().getTextPlaceholder();
        g2.setColor(line);
        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int pad = (int) (w * 0.18);
        int bx = x + pad, by = y + pad, bw = w - pad * 2, bh = h - pad * 2;
        g2.drawRoundRect(bx, by, bw, bh, 10, 10);
        // 盖线
        g2.drawLine(bx + bw * 2 / 10, by + bh / 2, bx + bw * 8 / 10, by + bh / 2);
        // 一个小圆点（装饰）
        g2.fillOval(x + w / 2 - 4, by + bh * 3 / 4, 8, 8);
    }

    /**
     * 居中按宽度折行绘制描述文字。
     *
     * @param g2   图形上下文
     * @param text 描述文字
     * @param cx   水平居中 x 坐标
     * @param top  文字起始 y 坐标
     * @param maxW 最大行宽
     * @param fm   字体度量信息
     */
    private void drawWrappedCenter(Graphics2D g2, String text, int cx, int top, int maxW, FontMetrics fm) {
        if (text == null || text.isEmpty()) return;
        int per = Math.max(8, maxW / 15);
        java.util.List<String> lines = new java.util.ArrayList<String>();
        int i = 0;
        while (i < text.length()) {
            int end = Math.min(text.length(), i + per);
            lines.add(text.substring(i, end));
            i = end;
        }
        int ly = top + fm.getAscent();
        for (String ln : lines) {
            int lw = fm.stringWidth(ln);
            g2.drawString(ln, cx - lw / 2, ly);
            ly += DESC_LINE_H;
        }
    }

    // --- self-check ---
    /**
     * 断言自检：null 描述容忍、自定义描述/图标/操作按钮渲染不透明像素、默认插图
     * 带确有绘制。
     */
    @Override
    protected void selfCheck() {
        ThemeManager.ensureDefaultTheme();
        boolean threw = false;
        try { AstEmpty e = new AstEmpty(null); } catch (Throwable t) { threw = true; }
        assert !threw : "null description must be tolerated";

        AstEmpty e = new AstEmpty("暂无数据");
        e.setDescription("没有找到相关内容");
        e.setIconType(AstIcon.INFO);
        e.setAction(new AstButton("刷新", AstButton.Type.PRIMARY, false));
        e.setSize(e.getPreferredSize());
        e.doLayout();
        BufferedImage img = new BufferedImage(Math.max(1, e.getWidth()), Math.max(1, e.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { e.paint(gg); } finally { gg.dispose(); }
        int px = img.getRGB(Math.min(e.getWidth() - 1, e.getWidth() / 2), Math.min(e.getHeight() - 1, e.getHeight() - 20));
        int a = (px >>> 24) & 0xFF;
        assert a > 120 : "AstEmpty 绘制不透明 alpha=" + a;

        // 默认插图路径（无 image / 无 iconType）
        AstEmpty e2 = new AstEmpty();
        e2.setSize(e2.getPreferredSize());
        BufferedImage img2 = new BufferedImage(Math.max(1, e2.getWidth()), Math.max(1, e2.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg2 = img2.createGraphics();
        try { e2.paint(gg2); } finally { gg2.dispose(); }
        // 默认插图绘在顶部插图带（y∈[PAD, PAD+iconSize]，S2 探针公式化跟随），扫描该带确认确有像素被画出
        int ih = 64; // 默认 iconSize
        boolean drew = false;
        for (int yy = PAD; yy < PAD + ih && !drew; yy++) {
            for (int xx = 0; xx < img2.getWidth(); xx++) {
                if ((img2.getRGB(xx, yy) >>> 24 & 0xFF) > 0) { drew = true; break; }
            }
        }
        assert drew : "AstEmpty 默认插图应绘制出像素";

        // 回归（2026-09-11）：内容块必须「水平 + 垂直」整体居中，且图标-文字-按钮紧凑成组。
        //   缺陷 1：iconType 路径调用 AstIcon.paintIcon 时未平移画布 → 图标画在 (0,0)，跑到左上角。
        //   缺陷 2：doLayout 把按钮钉在 getHeight()-PAD-h、绘制把图标钉在 top=12 →
        //          父容器一拉高，三者被拉开成「图标顶、文字中、按钮底」。
        //   缺陷 3：iconType 路径按 min(64,iconSize) 绘制，而布局按 iconSize 预留 → 尺寸不一致。
        AstEmpty ec = new AstEmpty("暂无数据");
        ec.setIconType(AstIcon.INFO);
        ec.setIconSize(64);
        ec.setAction(new AstButton("重试", AstButton.Type.PRIMARY, false));
        final int wideW = 420, tallH = 520;
        ec.setSize(wideW, tallH);
        ec.doLayout();
        BufferedImage cimg = new BufferedImage(wideW, tallH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D cg = cimg.createGraphics();
        try { ec.paint(cg); } finally { cg.dispose(); }
        int minX = Integer.MAX_VALUE, maxX = -1, minY = Integer.MAX_VALUE, maxY = -1;
        for (int yy = 0; yy < tallH; yy++) {
            for (int xx = 0; xx < wideW; xx++) {
                int argb = cimg.getRGB(xx, yy);
                if (((argb >>> 24) & 0xFF) < 8) continue;              // 透明：无墨迹
                if ((argb & 0xFFFFFF) == 0xFFFFFF) continue;           // 纯白：背景
                if (xx < minX) minX = xx;
                if (xx > maxX) maxX = xx;
                if (yy < minY) minY = yy;
                if (yy > maxY) maxY = yy;
            }
        }
        assert maxX >= 0 : "AstEmpty 应绘制出内容墨迹";
        int inkCx = (minX + maxX) / 2;
        assert Math.abs(inkCx - wideW / 2) <= 2
                : "内容应水平居中：墨迹中心 x=" + inkCx + "，容器中心=" + (wideW / 2)
                  + "（图标未平移会被画在左上角）";
        assert minY > PAD
                : "内容块应整体垂直居中而非钉顶：墨迹最高行=" + minY + "（PAD=" + PAD + "）";
        int inkCy = (minY + maxY) / 2;
        assert Math.abs(inkCy - tallH / 2) <= 6
                : "内容块应整体垂直居中：墨迹中心 y=" + inkCy + "，容器中心=" + (tallH / 2);
        int btnTop = ec.getAction().getY();
        int btnBottom = btnTop + ec.getAction().getHeight();
        assert btnTop < minY + ec.blockHeight()
                : "按钮必须紧随内容块，不得被钉到容器底部：按钮 y=" + btnTop
                  + "，内容块 [" + minY + ", " + (minY + ec.blockHeight()) + "]";
        int expectedBtnTop = ec.blockTop() + ec.imgH() + GAP_ICON_TEXT + ec.descHeight() + GAP_TEXT_ACTION;
        assert btnTop == expectedBtnTop
                : "按钮应紧接描述文字（间隔 " + GAP_TEXT_ACTION + "px）而非钉底：实际 y=" + btnTop
                  + "，应为 " + expectedBtnTop + "（按钮底=" + btnBottom + "，容器高=" + tallH + "）";
        // 布局与绘制必须用同一个夹紧后的插图边长（曾按 iconSize=72 预留、按 64 实画）
        AstEmpty e72 = new AstEmpty();
        e72.setIconType(AstIcon.INFO);
        e72.setIconSize(72);
        assert e72.imgW() == 64 && e72.imgH() == 64
                : "iconType 路径插图边长应与 AstIcon 上限一致（64），实际=" + e72.imgW();

        // ---- S-1 回归：插图墨 token 化 + 断言基准面 fillBlank ----
        // 1) light 零变化证据：textPlaceholder 在 element-light 下必须等于旧硬编码 #C0C4CC
        String savedEmptyTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-light");
            assert theme().getTextPlaceholder().getRGB() == new Color(0xC0C4CC).getRGB()
                    : "light textPlaceholder 必须等于旧硬编码 #C0C4CC, got " + theme().getTextPlaceholder();
            // 2) 全主题：描述字对 fillBlank ≥4.5:1（paint 内断言基准面已由 WHITE 改 fillBlank）
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(theme().getTextRegular(), theme().getFillBlank(), tn + " AstEmpty 描述字");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedEmptyTheme);
        }
        assert savedEmptyTheme.equals(theme().getName()) : "AstEmpty 主题矩阵后现场应恢复";
        // 3) dark 离屏渲染：默认插图以 textPlaceholder 派生墨实际绘出（fillBlank 打底后采样）
        final Throwable[] emptyErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    String savedDark = AstEmpty.this.theme().getName();
                    try {
                        for (String tn : new String[]{"element-dark"}) {
                            org.swelement.core.theme.ThemeManager.setCurrent(tn);
                            AstEmpty de = new AstEmpty();
                            de.setSize(de.getPreferredSize());
                            BufferedImage dimg = new BufferedImage(de.getWidth(), de.getHeight(), BufferedImage.TYPE_INT_ARGB);
                            Graphics2D dg = dimg.createGraphics();
                            dg.setColor(theme().getFillBlank()); // 打底：半透明 token 墨按实际可见色合成
                            dg.fillRect(0, 0, dimg.getWidth(), dimg.getHeight());
                            try { de.paint(dg); } finally { dg.dispose(); }
                            Color ink = org.swelement.core.ElementTheme.composite(
                                    theme().getTextPlaceholder(), theme().getFillBlank());
                            int hits = 0;
                            // 插图带 y∈[PAD, PAD+64]（默认 iconSize=64，S2 探针公式化跟随，见上方 drew 扫描口径）
                            for (int yy = PAD; yy < PAD + 64; yy++)
                                for (int xx = 0; xx < dimg.getWidth(); xx++) {
                                    Color p = new Color(dimg.getRGB(xx, yy));
                                    int d = Math.abs(p.getRed() - ink.getRed())
                                            + Math.abs(p.getGreen() - ink.getGreen())
                                            + Math.abs(p.getBlue() - ink.getBlue());
                                    if (d <= 30) hits++;
                                }
                            assert hits > 3 : tn + " 默认插图应以 textPlaceholder 派生墨绘制, hits=" + hits + " ink=" + ink;
                        }
                    } finally {
                        org.swelement.core.theme.ThemeManager.setCurrent(savedDark);
                    }
                } catch (Throwable t) { emptyErr[0] = t; }
            }});
        } catch (Throwable t) { emptyErr[0] = t; }
        if (emptyErr[0] != null) throw new RuntimeException(emptyErr[0]);

        // ---- P1-E i18n 探针：默认描述取资源包（V1 语义：切换后新构造的实例取新语言）----
        java.util.Locale savedLoc = AstMessages.getLocale();
        AstMessages.setLocale(java.util.Locale.ENGLISH);
        try {
            assert "No data".equals(new AstEmpty().getDescription())
                    : "EN 下默认描述应为 No data, got " + new AstEmpty().getDescription();
        } finally {
            AstMessages.setLocale(savedLoc);
        }
        assert "暂无数据".equals(new AstEmpty().getDescription())
                : "恢复 zh 后默认描述应为 暂无数据, got " + new AstEmpty().getDescription();

        System.out.println("AstEmpty self-check OK");
    }
    /**
     * 自检入口：对默认空态执行 {@code selfCheck}。
     */
    public static void main(String[] args) { new AstEmpty().selfCheck(); }
}
