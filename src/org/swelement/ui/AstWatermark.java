package org.swelement.ui;

import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;

/**
 * 水印（批三十二）——在任意内容之上平铺旋转文字水印：打印防泄密、追溯截图带工号、
 * 预览件版权标注。包装式容器（内容居中承载，水印在 {@link #paint} 子层之后叠加——
 * 内容照常交互，水印纯装饰不挡鼠标事件）。
 * <p>
 * <b>双模式</b>（批六十三）：文字水印（默认）或图片水印（{@link #setTile(Image)} /
 * {@link #setTile(Icon)}——Logo / 工章 / 二维码铭牌平铺，与文字互斥，setTile(null) 回文字）。
 * <p>
 * <b>视觉口径</b>：文字 = textPrimary 经透明度派生（{@link #setOpacity(float)}，默认
 * 0.10f——刻意低对比是水印的反溯源功能属性，非内容文字，不适用 AA 对比度口径；内容
 * 层自身对比度由宿主组件既有 token 保证，水印叠加后内容仍可读由自检烟雾验证）；平铺
 * 网格间距 {@link #setGap(int)}（默认 100px）；旋转角 {@link #setRotation(double)}
 * （默认 -22°，AntD 同款）。双主题各取本主题 textPrimary——暗色主题下呈浅色水印。
 * <p>
 * 用法：
 * <pre>
 *   AstWatermark wm = new AstWatermark(reportCard, "内审资料 · 张三");
 *   wm.setGap(120);
 *   wm.setRotation(-30);
 *   panel.add(wm);                 // 原位替换 reportCard 即得水印版
 *   wm.setText("工号 10086");      // 换水印文字（重绘）
 *   wm.setTile(companyLogo);       // 切图片水印（平铺 Logo，与文字互斥；null 切回文字）
 * </pre>
 * <p>
 * V1 边界：图片水印单图平铺（批六十三清偿）；全窗口水印 = 包最外层内容即可（无独立
 * RootPane 覆盖模式）；无防删除校验（水印是 UI 层威慑，截图溯源归业务）；拖影 /
 * 动效水印不做。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstWatermark extends AstContainerComponent {

    /** 被包装内容。 */
    private final JComponent content;
    /** 水印文字（多行以 '\n' 分隔——绘制按行拆分，W15-T3）。 */
    private String text;
    /** 水印可见性（默认 true——W15-T3 开关，false 时只绘内容层）。 */
    private boolean watermarkVisible = true;
    /** 平铺间距（px，两方向同距）。 */
    private int gap = 100;
    /** 旋转角（度，逆时针为正——绘制取负）。 */
    private double rotationDeg = -22;
    /** 透明度（0.02..0.30，默认 0.10）。 */
    private float opacity = 0.10f;
    /** 图片水印图（与 tileIcon / 文字互斥；null = 非图片模式）。 */
    private Image tileImage;
    /** 图标水印（与 tileImage / 文字互斥；null = 非图标模式）。 */
    private Icon tileIcon;
    /** 图片水印边长上限（水印不应成为内容主体）。 */
    static final int TILE_MAX = 512;

    /**
     * 构造水印容器。
     *
     * @param content 被包装内容，null 抛 IllegalArgumentException
     * @param text    水印文字，null 或空白抛 IllegalArgumentException
     */
    public AstWatermark(JComponent content, String text) {
        if (content == null) throw new IllegalArgumentException("content must not be null");
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("text must not be null or empty");
        }
        this.content = content;
        this.text = text;
        setLayout(new BorderLayout());
        add(content, BorderLayout.CENTER);
        setOpaque(false);
    }

    // ==================== 属性 API ====================

    /**
     * 换水印文字（单行）。1.11.0 的原签名，按规范 §9.3 保留：W15-T3 把它换成可变参
     * {@link #setText(String...)} 时漏留旧签名，按 1.11.0 编译的使用方运行期会抛
     * NoSuchMethodError（源码调用不受影响——可变参吃单参）。委托给可变参版，校验口径
     * 一致（null/空白抛 IllegalArgumentException）。
     *
     * @param text 水印文字（null/空白抛 IllegalArgumentException）
     */
    public void setText(String text) {
        setText(new String[] { text });
    }

    /**
     * 换水印文字（重绘；W15-T3 起可变参多行口）。
     *
     * <p>多参调用按 {@code '\n'} 连接为多行水印文本（{@link #getText()} 读回含
     * {@code '\n'}；绘制按 {@code '\n'} 拆行，行距 = 字体行高）；单参调用绑定到上方的单参重载 {@link #setText(String)}
     * （1.11.0 的原签名），行为一致。契约写死：{@code lines} 为 null/空参、或拼接后全文空白、
     * 或任一元素为 null 时抛 {@code IllegalArgumentException}（消息沿用既有
     * 「text must not be null or empty」口径；行内空串元素合法——绘制为空行）。</p>
     *
     * @param lines 水印文字行（可变参；null/空白抛 IllegalArgumentException）
     */
    public void setText(String... lines) {
        if (lines == null || lines.length == 0) {
            throw new IllegalArgumentException("text must not be null or empty");
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (lines[i] == null) {
                throw new IllegalArgumentException("text must not be null or empty");
            }
            if (i > 0) sb.append('\n');
            sb.append(lines[i]);
        }
        String joined = sb.toString();
        if (joined.trim().isEmpty()) {
            throw new IllegalArgumentException("text must not be null or empty");
        }
        if (joined.equals(text)) return;
        this.text = joined;
        repaint();
    }

    /** @return 水印文字（多行以 '\n' 分隔） */
    public String getText() { return text; }

    /**
     * 设置水印可见性（W15-T3）：{@code false} 时只绘内容层（不绘水印平铺），恢复
     * {@code true} 重现；默认 {@code true}（零变化）。同值调用无操作。
     *
     * @param visible true 显示水印，false 隐藏
     */
    public void setWatermarkVisible(boolean visible) {
        if (this.watermarkVisible == visible) return;
        this.watermarkVisible = visible;
        repaint();
    }

    /** @return 水印是否可见（默认 true） */
    public boolean isWatermarkVisible() { return watermarkVisible; }

    /**
     * 重绘原点声明（W15-T3 修正坑④）：水印以 {@link #paint} 覆盖<b>整个</b> bounds
     * 叠加于内容之上，子组件（内容层）任意区域的脏区重绘都必须提升为整个水印容器
     * 重绘，否则脏区上方的水印墨迹不会被重画（滚动容器内水印随视口重绘漂移/残缺）。
     * 返回 {@code true} 后 RepaintManager 将本组件作为重绘原点（Swing 语义，
     * JViewport 同款），滚动容器内水印不再漂移。
     */
    @Override
    public boolean isPaintingOrigin() {
        return true;
    }

    /**
     * 平铺间距（两方向同距）。
     *
     * @param px 间距，&lt; 24 抛 IllegalArgumentException（间距过密失去水印节律）
     */
    public void setGap(int px) {
        if (px < 24) throw new IllegalArgumentException("gap must be >= 24, got " + px);
        if (px == gap) return;
        this.gap = px;
        repaint();
    }

    /** @return 平铺间距（px） */
    public int getGap() { return gap; }

    /**
     * 旋转角（度）。
     *
     * @param deg 角度，超 ±90 抛 IllegalArgumentException
     */
    public void setRotation(double deg) {
        if (deg < -90 || deg > 90) {
            throw new IllegalArgumentException("rotation must be -90..90, got " + deg);
        }
        if (deg == rotationDeg) return;
        this.rotationDeg = deg;
        repaint();
    }

    /** @return 旋转角（度） */
    public double getRotation() { return rotationDeg; }

    /**
     * 透明度。
     *
     * @param f 透明度 0.02..0.30（越上限水印抢内容视线），越界抛 IllegalArgumentException
     */
    public void setOpacity(float f) {
        if (f < 0.02f || f > 0.30f) {
            throw new IllegalArgumentException("opacity must be 0.02..0.30, got " + f);
        }
        if (f == opacity) return;
        this.opacity = f;
        repaint();
    }

    /** @return 透明度 */
    public float getOpacity() { return opacity; }

    /**
     * 切图片水印（平铺 Logo；与文字模式互斥，重复调用换图）。
     *
     * @param image 已加载图片（建议 BufferedImage），null 切回文字模式；
     *              宽/高 ≤ 0（未加载）或 &gt; 512 抛 IllegalArgumentException
     */
    public void setTile(Image image) {
        if (image != null) {
            int w = image.getWidth(null), h = image.getHeight(null);
            if (w <= 0 || h <= 0) {
                throw new IllegalArgumentException("tile image not loaded (size " + w + "x" + h + ")");
            }
            if (w > TILE_MAX || h > TILE_MAX) {
                throw new IllegalArgumentException("tile image max " + TILE_MAX + "px, got " + w + "x" + h);
            }
        }
        this.tileImage = image;
        this.tileIcon = null;
        repaint();
    }

    /**
     * 切图标水印（与 {@link #setTile(Image)} 等价，适配 Icon 源）。
     *
     * @param icon 图标，null 切回文字模式；宽/高 &gt; 512 抛 IllegalArgumentException
     */
    public void setTile(Icon icon) {
        if (icon != null && (icon.getIconWidth() > TILE_MAX || icon.getIconHeight() > TILE_MAX)) {
            throw new IllegalArgumentException("tile icon max " + TILE_MAX + "px, got "
                    + icon.getIconWidth() + "x" + icon.getIconHeight());
        }
        this.tileIcon = icon;
        this.tileImage = null;
        repaint();
    }

    /** @return 图片水印图（非图片模式为 null） */
    public Image getTileImage() { return tileImage; }

    /** @return 图标水印（非图标模式为 null） */
    public Icon getTileIcon() { return tileIcon; }

    /** @return 被包装内容 */
    public JComponent getContent() { return content; }

    // ==================== 尺寸与绘制 ====================

    /** 首选尺寸 = 内容首选（水印是叠加层不占位）。 */
    @Override
    public Dimension getPreferredSize() {
        return content.getPreferredSize();
    }

    /** 绘制：子层照常，随后平铺水印（旋转 + 透明 textPrimary）；隐藏态只绘内容层。 */
    @Override
    public void paint(Graphics g) {
        super.paint(g);
        if (!watermarkVisible) return;   // W15-T3 可见性开关：false 不绘水印（零差异）
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Theme t = ThemeManager.getCurrent();
            Color base = t.getTextPrimary();
            Color ink = new Color(base.getRed(), base.getGreen(), base.getBlue(),
                    Math.round(opacity * 255));
            int w = getWidth(), h = getHeight();
            if (tileImage != null || tileIcon != null) {         // 图片水印：平铺图（步进 = 图尺寸 + gap）
                int tw = tileImage != null ? tileImage.getWidth(null) : tileIcon.getIconWidth();
                int th = tileImage != null ? tileImage.getHeight(null) : tileIcon.getIconHeight();
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity));
                int stepX = tw + gap, stepY = th + gap;
                int margin = (int) (Math.max(tw, th) * 1.5);     // 旋转 footprint 外扩
                for (int y = -margin; y < h + margin; y += stepY) {
                    for (int x = -margin; x < w + margin; x += stepX) {
                        g2.translate(x, y);
                        g2.rotate(Math.toRadians(rotationDeg));
                        if (tileImage != null) g2.drawImage(tileImage, -tw / 2, -th / 2, null);
                        else tileIcon.paintIcon(this, g2, -tw / 2, -th / 2);
                        g2.rotate(-Math.toRadians(rotationDeg));
                        g2.translate(-x, -y);
                    }
                }
            } else {                                             // 文字水印（W15-T3 多行：\n 拆行）
                g2.setColor(ink);
                Font f = t.getFontBase();
                g2.setFont(f);
                java.awt.FontMetrics fm = g2.getFontMetrics(f);
                String[] lines = text.split("\n", -1);
                int lineH = fm.getHeight();
                int maxLineW = 0;
                for (String line : lines) maxLineW = Math.max(maxLineW, fm.stringWidth(line));
                // 网格覆盖：旋转后文字 footprint 外扩，负边距起铺避免角落空洞
                // （单行 = max(串宽, 行高)——与历史公式逐位一致，零变化）
                int margin = Math.max(maxLineW, lineH * lines.length);
                for (int y = -margin; y < h + margin; y += gap) {
                    for (int x = -margin; x < w + margin; x += gap) {
                        g2.translate(x, y);
                        g2.rotate(Math.toRadians(rotationDeg));
                        for (int i = 0; i < lines.length; i++) {
                            g2.drawString(lines[i], 0, i * lineH);
                        }
                        g2.rotate(-Math.toRadians(rotationDeg));
                        g2.translate(-x, -y);
                    }
                }
            }
        } finally {
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    /**
     * 自检（批三十二建、批六十三增图片水印）：构造 IAE / 属性域（gap/rotation/opacity 越界
     * IAE + 同值直返）/ 图片域（超限 IAE、Icon/Image 互斥、null 回文字）/
     * 首选尺寸透传 / 内容交互不受阻（watermark 不透明度为装饰透明态）/
     * 双主题渲染烟雾（水印淡墨像素存在 + 内容文字像素仍显著——叠加可读性）。
     * EDT 岛。
     */
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstWatermark self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① 构造 IAE ----
        AstCard card = new AstCard("内容卡");
        threw = false;
        try { new AstWatermark(null, "wm"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 内容应 IAE";
        threw = false;
        try { new AstWatermark(card, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 文字应 IAE";
        threw = false;
        try { new AstWatermark(card, "  "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空白文字应 IAE";

        // ---- ② 属性域 + 同值直返 ----
        AstWatermark wm = new AstWatermark(card, "内审资料 · 张三");
        assert "内审资料 · 张三".equals(wm.getText()) && wm.getContent() == card : "基础访问器";
        assert wm.getGap() == 100 && wm.getRotation() == -22 && Math.abs(wm.getOpacity() - 0.10f) < 1e-6
                : "默认 gap=100 / rot=-22 / opacity=0.10";
        threw = false;
        try { wm.setGap(23); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "gap < 24 应 IAE";
        threw = false;
        try { wm.setRotation(91); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "rotation > 90 应 IAE";
        threw = false;
        try { wm.setOpacity(0.31f); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "opacity > 0.30 应 IAE";
        threw = false;
        try { wm.setOpacity(0.01f); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "opacity < 0.02 应 IAE";
        wm.setText("工号 10086");
        assert "工号 10086".equals(wm.getText()) : "换文字";
        wm.setGap(120);
        wm.setRotation(-30);
        wm.setOpacity(0.15f);
        assert wm.getGap() == 120 && wm.getRotation() == -30
                && Math.abs(wm.getOpacity() - 0.15f) < 1e-6 : "属性生效";

        // ---- ③ 首选尺寸透传 ----
        AstCard sized = new AstCard("尺寸卡");
        Dimension expect = sized.getPreferredSize();
        AstWatermark wrap = new AstWatermark(sized, "wm");
        assert wrap.getPreferredSize().equals(expect) : "首选尺寸透传内容层";

        // ---- ④ 双主题渲染烟雾：水印存在（双图差分）+ 内容文字仍显著 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                AstCard probeCard = new AstCard("内容 CONTENT");
                AstWatermark probe = new AstWatermark(probeCard, "WM 水印");
                probe.setSize(360, 240);
                probe.doLayout();   // 布局子层（validate 需挂窗 peer，离屏场景 doLayout 才落 bounds）
                probeCard.setSize(360, 240);
                probeCard.doLayout();
                // 基准图（无水印）：同内容单独绘制
                java.awt.image.BufferedImage plain = new java.awt.image.BufferedImage(
                        360, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gp = plain.createGraphics();
                try { probeCard.paint(gp); } finally { gp.dispose(); }
                // 水印图
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        360, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = bi.createGraphics();
                try { probe.paint(g); } finally { g.dispose(); }
                // 差分：水印混合改动底色的像素（水印在底色之上混合——不能按淡墨原色找）
                int diff = 0;
                for (int y = 0; y < 240; y += 2) {
                    for (int x = 0; x < 360; x += 2) {
                        int a = plain.getRGB(x, y), b = bi.getRGB(x, y);
                        if (Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) > 4
                                || Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) > 4
                                || Math.abs((a & 0xFF) - (b & 0xFF)) > 4) diff++;
                    }
                }
                assert diff > 200 : tn + " 水印差分像素应显著, got " + diff;
                // 内容文字像素（不透明 textPrimary）仍显著——叠加后内容可读
                Color base = ThemeManager.getCurrent().getTextPrimary();
                int contentPx = 0;
                for (int y = 0; y < 240; y++) {
                    for (int x = 0; x < 360; x++) {
                        int px = bi.getRGB(x, y);
                        if (((px >>> 24) & 0xFF) > 200
                                && Math.abs(((px >> 16) & 0xFF) - base.getRed()) < 12
                                && Math.abs(((px >> 8) & 0xFF) - base.getGreen()) < 12
                                && Math.abs((px & 0xFF) - base.getBlue()) < 12) {
                            contentPx++;
                        }
                    }
                }
                assert contentPx > 100 : tn + " 内容文字像素仍显著, got " + contentPx;
            }

            // ---- ⑤ 图片水印：域 / 互斥 / 双主题渲染烟雾 ----
            AstCard imgCard = new AstCard("图片水印内容");
            AstWatermark imgWm = new AstWatermark(imgCard, "文字底");
            assert imgWm.getTileImage() == null && imgWm.getTileIcon() == null : "默认文字模式";
            java.awt.image.BufferedImage logo = new java.awt.image.BufferedImage(
                    24, 24, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D lg = logo.createGraphics();
            try {
                lg.setColor(new Color(60, 90, 220, 255));
                lg.fillRect(0, 0, 24, 24);
                lg.setColor(Color.WHITE);
                lg.fillRect(6, 6, 12, 12);
            } finally { lg.dispose(); }
            imgWm.setTile(logo);
            assert imgWm.getTileImage() == logo && imgWm.getTileIcon() == null : "Image 模式";
            javax.swing.ImageIcon icon = new javax.swing.ImageIcon(logo);
            imgWm.setTile(icon);
            assert imgWm.getTileIcon() == icon && imgWm.getTileImage() == null : "Icon 模式（与 Image 互斥）";
            imgWm.setTile((Image) null);
            assert imgWm.getTileImage() == null && imgWm.getTileIcon() == null : "null 切回文字模式";
            threw = false;
            try { imgWm.setTile(new java.awt.image.BufferedImage(
                    513, 8, java.awt.image.BufferedImage.TYPE_INT_ARGB)); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "tile > 512 应 IAE";
            threw = false;
            try { imgWm.setTile(new javax.swing.ImageIcon(new java.awt.image.BufferedImage(
                    8, 600, java.awt.image.BufferedImage.TYPE_INT_ARGB))); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "icon > 512 应 IAE";
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                AstCard tileCard = new AstCard("TILE 内容");
                AstWatermark tileProbe = new AstWatermark(tileCard, "底");
                tileProbe.setTile(logo);
                tileProbe.setGap(80);
                tileProbe.setSize(360, 240);
                tileProbe.doLayout();
                tileCard.setSize(360, 240);
                tileCard.doLayout();
                java.awt.image.BufferedImage plainImg = new java.awt.image.BufferedImage(
                        360, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gp2 = plainImg.createGraphics();
                try { tileCard.paint(gp2); } finally { gp2.dispose(); }
                java.awt.image.BufferedImage tileImg = new java.awt.image.BufferedImage(
                        360, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gt = tileImg.createGraphics();
                try { tileProbe.paint(gt); } finally { gt.dispose(); }
                int tileDiff = 0;
                for (int y = 0; y < 240; y += 2) {
                    for (int x = 0; x < 360; x += 2) {
                        int a = plainImg.getRGB(x, y), b = tileImg.getRGB(x, y);
                        if (Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) > 4
                                || Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) > 4
                                || Math.abs((a & 0xFF) - (b & 0xFF)) > 4) tileDiff++;
                    }
                }
                assert tileDiff > 100 : tn + " 图片水印差分像素应显著, got " + tileDiff;
                Color base2 = ThemeManager.getCurrent().getTextPrimary();
                int contentPx2 = 0;
                for (int y = 0; y < 240; y++) {
                    for (int x = 0; x < 360; x++) {
                        int px = tileImg.getRGB(x, y);
                        if (((px >>> 24) & 0xFF) > 200
                                && Math.abs(((px >> 16) & 0xFF) - base2.getRed()) < 12
                                && Math.abs(((px >> 8) & 0xFF) - base2.getGreen()) < 12
                                && Math.abs((px & 0xFF) - base2.getBlue()) < 12) {
                            contentPx2++;
                        }
                    }
                }
                assert contentPx2 > 100 : tn + " 图片模式下内容文字像素仍显著, got " + contentPx2;
            }
        } finally {
            ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "自检应恢复主题现场";

        // ---- ⑥ W15-T3：可见性开关 / 多行（\n 拆行）/ isPaintingOrigin（坑④）----
        // （仍在 EDT 上——runSelfCheck 整体经 selfCheck 的 invokeAndWait 派发）
        // ⑥a 可见性开关：默认 true 零变化；false 不绘水印（与无水印基准逐像素一致）
        AstCard visCard = new AstCard("可见性内容 CONTENT");
        AstWatermark vis = new AstWatermark(visCard, "可见性 WM");
        assert vis.isWatermarkVisible() : "水印默认可见（零变化）";
        vis.setSize(360, 240);
        vis.doLayout();
        visCard.setSize(360, 240);
        visCard.doLayout();
        java.awt.image.BufferedImage plainVis = new java.awt.image.BufferedImage(
                360, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gpv = plainVis.createGraphics();
        try { visCard.paint(gpv); } finally { gpv.dispose(); }
        vis.setWatermarkVisible(false);
        assert !vis.isWatermarkVisible() : "setWatermarkVisible(false) 读回";
        java.awt.image.BufferedImage hiddenVis = new java.awt.image.BufferedImage(
                360, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D ghv = hiddenVis.createGraphics();
        try { vis.paint(ghv); } finally { ghv.dispose(); }
        int hiddenDiff = 0;
        for (int y = 0; y < 240; y += 2) {
            for (int x = 0; x < 360; x += 2) {
                if (plainVis.getRGB(x, y) != hiddenVis.getRGB(x, y)) hiddenDiff++;
            }
        }
        assert hiddenDiff == 0 : "visible=false 应不绘水印（与纯内容逐像素一致）, diff=" + hiddenDiff;
        vis.setWatermarkVisible(true);
        assert vis.isWatermarkVisible() : "恢复可见读回";
        java.awt.image.BufferedImage shownVis = new java.awt.image.BufferedImage(
                360, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gsv = shownVis.createGraphics();
        try { vis.paint(gsv); } finally { gsv.dispose(); }
        int shownDiff = 0;
        for (int y = 0; y < 240; y += 2) {
            for (int x = 0; x < 360; x += 2) {
                if (plainVis.getRGB(x, y) != shownVis.getRGB(x, y)) shownDiff++;
            }
        }
        assert shownDiff > 100 : "恢复可见应重现水印, diff=" + shownDiff;

        // ⑥b 多行（\n 拆行）：两行版相对单行版下方多出一行墨迹（差分显著增多）
        AstCard mlCardA = new AstCard("多行基准 CONTENT");
        AstCard mlCardB = new AstCard("多行基准 CONTENT");
        AstWatermark mlA = new AstWatermark(mlCardA, "行甲");
        AstWatermark mlB = new AstWatermark(mlCardB, "行甲\n行乙");
        assert "行甲\n行乙".equals(mlB.getText()) : "多行 getText 以 \\n 连接";
        mlA.setSize(360, 240); mlA.doLayout(); mlCardA.setSize(360, 240); mlCardA.doLayout();
        mlB.setSize(360, 240); mlB.doLayout(); mlCardB.setSize(360, 240); mlCardB.doLayout();
        int inkA = diffVsPlain(mlCardA, mlA);
        int inkB = diffVsPlain(mlCardB, mlB);
        assert inkA > 100 : "前置：单行水印墨迹显著, got " + inkA;
        assert inkB > inkA : "多行水印应多出一行墨迹（差分增多）, " + inkB + " vs " + inkA;
        // ⑥c setText(String...) 契约：多参连接 / 单参兼容 / null・空参・全空白 IAE（既有口径写死）
        mlB.setText("工号 10086", "内审资料 · 张三");
        assert "工号 10086\n内审资料 · 张三".equals(mlB.getText()) : "多参 setText 以 \\n 连接";
        mlB.setText("单行回退");
        assert "单行回退".equals(mlB.getText()) : "单参 setText 兼容（可变参退化）";
        threw = false;
        try { mlB.setText(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setText() 空参应 IAE";
        threw = false;
        try { mlB.setText((String[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setText(null) 应 IAE";
        threw = false;
        try { mlB.setText("行甲", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setText 含 null 行应 IAE";
        threw = false;
        try { mlB.setText("  \n  "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "全空白应 IAE";
        // ⑥d isPaintingOrigin（坑④）：水印容器声明为重绘原点——子区重绘提升为整件重绘，
        //     滚动容器内水印不随视口重绘漂移（Swing RepaintManager 语义）
        assert mlB.isPaintingOrigin() : "坑④：isPaintingOrigin 应返回 true";
    }

    /** W15-T3 ⑥ 辅助：水印渲染图与纯内容基准图的差分像素数（步长 2 网格采样）。 */
    private static int diffVsPlain(AstCard plainCard, AstWatermark wm) {
        java.awt.image.BufferedImage plain = new java.awt.image.BufferedImage(
                360, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gp = plain.createGraphics();
        try { plainCard.paint(gp); } finally { gp.dispose(); }
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                360, 240, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { wm.paint(g); } finally { g.dispose(); }
        int diff = 0;
        for (int y = 0; y < 240; y += 2) {
            for (int x = 0; x < 360; x += 2) {
                if (plain.getRGB(x, y) != bi.getRGB(x, y)) diff++;
            }
        }
        return diff;
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstWatermark host = new AstWatermark(new AstCard("SELF"), "SELF-CHECK");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含渲染烟雾的重量级自检显式退出——库内既定口径
    }
}
