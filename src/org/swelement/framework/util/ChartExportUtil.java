package org.swelement.framework.util;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JPanel;
import org.swelement.core.theme.ThemeManager;

/**
 * 图表导出工具：将任意 {@link JComponent}（图表组件或整页面板均可）渲染为高分辨率 PNG 文件。
 * <p>
 * 与 {@link PaintingHelper} 同包——导出本质是组件渲染（内部走 {@code c.paint(g)}），而非图表专属逻辑；
 * 「Chart」前缀因主场景是图表，通用组件亦可导出。全组件零改动受益。
 * </p>
 * <p>
 * 线程约定：须在 <b>EDT（Event Dispatch Thread）</b>上调用（内部走 {@code c.paint}，与 Swing 组件渲染同一线程约束）。
 * </p>
 * <p>
 * scale 建议 1-4：图像按组件尺寸 × scale 分配 {@code TYPE_INT_ARGB} 内存，
 * 高 scale 内存峰值可观（如 4000×3000 ≈ 48MB ARGB），导出超大图前请评估内存余量。
 * </p>
 * <p>
 * 所有方法均为 public static，类为 final 且构造函数私有，禁止实例化。零依赖（{@code javax.imageio} 为 JDK 自带）。
 * </p>
 */
public final class ChartExportUtil {

    private ChartExportUtil() {}

    /**
     * 将组件渲染为 PNG 写入 out。
     * <p>
     * scale ≥ 1（否则抛 IAE）；background 为 null 时使用当前主题的 fillBlank（避免导出透明 PNG）。
     * 图像尺寸 = 组件尺寸 × scale；返回 out 便于链式调用。
     * </p>
     *
     * @param c          待导出组件（须已在 EDT 上完成尺寸布局）
     * @param out        目标 PNG 文件
     * @param scale      放大倍数，≥ 1（建议 1-4，见类注释内存说明）
     * @param background 背景色；null = 当前主题 fillBlank
     * @return out（便于链式）
     * @throws IOException          PNG 写入失败
     * @throws IllegalArgumentException c / out 为 null，或 scale &lt; 1
     */
    public static File writePNG(JComponent c, File out, int scale, Color background) throws IOException {
        if (c == null || out == null) throw new IllegalArgumentException("component and file cannot be null");
        if (scale < 1) throw new IllegalArgumentException("scale must be >= 1: " + scale);
        if (c.getWidth() <= 0 || c.getHeight() <= 0)
            throw new IllegalArgumentException("component has zero size (not laid out?): "
                    + c.getWidth() + "x" + c.getHeight());
        Color bg = background != null ? background : ThemeManager.getCurrent().getFillBlank();
        BufferedImage img = new BufferedImage(c.getWidth() * scale, c.getHeight() * scale,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            g2.scale(scale, scale);
            g2.setColor(bg);
            g2.fillRect(0, 0, c.getWidth(), c.getHeight());
            c.paint(g2);
        } finally {
            g2.dispose();
        }
        ImageIO.write(img, "png", out);
        return out;
    }

    /**
     * 自检方法，验证导出尺寸、内容、背景与参数校验。
     * 仅在 -ea 开启时生效。
     */
    static void selfCheck() throws IOException {
        // 以一个已知内容的小面板为被导对象（primary 色方块，探针可控）。
        // 探针要求：非透明（不自行铺底色）+ 内缩 4px 方块，四周留出边缘——
        // 否则组件铺满全部像素，导出背景色无处呈现，「角点 = 指定背景」断言不可满足。
        JPanel panel = new JPanel() {
            protected void paintComponent(Graphics g) {
                g.setColor(new Color(0x409EFF));
                g.fillRect(4, 4, getWidth() - 8, getHeight() - 8);
            }
        };
        panel.setOpaque(false);
        panel.setSize(40, 30);
        File tmp = File.createTempFile("chartexport", ".png");
        // 显式背景探针须为非 fillBlank 色——否则实现退化为恒用 fillBlank 时断言无判别力
        Color explicitBg = new Color(0xFFEEDD);
        ChartExportUtil.writePNG(panel, tmp, 2, explicitBg);
        BufferedImage back = ImageIO.read(tmp);
        assert back.getWidth() == 80 && back.getHeight() == 60 : "尺寸 = 组件 × scale, got "
                + back.getWidth() + "x" + back.getHeight();
        assert back.getRGB(1, 1) == explicitBg.getRGB() : "背景色应生效（角点）";
        assert back.getRGB(20, 15) == new Color(0x409EFF).getRGB() : "内容像素应存在";
        tmp.delete();
        // null 背景 → fillBlank（非透明：alpha 255）
        File tmp2 = File.createTempFile("chartexport2", ".png");
        ChartExportUtil.writePNG(panel, tmp2, 1, null);
        BufferedImage b2 = ImageIO.read(tmp2);
        assert b2.getWidth() == 40 && b2.getHeight() == 30 : "scale = 1 尺寸应不变, got "
                + b2.getWidth() + "x" + b2.getHeight();
        assert ((b2.getRGB(0, 0) >>> 24) & 0xFF) == 255 : "null 背景应为 fillBlank 不透明";
        tmp2.delete();
        // IAE 组
        boolean threw = false;
        try { ChartExportUtil.writePNG(panel, tmp, 0, Color.WHITE); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "scale < 1 应抛 IAE";
        threw = false;
        try { ChartExportUtil.writePNG(null, tmp, 1, Color.WHITE); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 组件应抛 IAE";
        threw = false;
        try { ChartExportUtil.writePNG(panel, null, 1, Color.WHITE); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 文件应抛 IAE";
    }

    /**
     * 主方法，运行自检。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) throws IOException {
        selfCheck();
        System.out.println("ChartExportUtil self-check OK");
    }
}
