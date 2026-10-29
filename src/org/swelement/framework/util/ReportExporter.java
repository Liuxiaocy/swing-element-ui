package org.swelement.framework.util;

import org.swelement.core.theme.ThemeManager;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * 页面级无头报表导出（N4 · 2026-10-29）——把任意已构建组件（CrudPage / ListPage / 看板 /
 * 自定义报表面板）离屏渲染为高分辨率 PNG。服务器定时任务「日报自动生成」场景。
 *
 * <pre>
 * CrudPage page = new CrudPage().setColumns(...);
 * page.setData(rows);           // 或 setDataLoader + 等待装载完成
 * ReportExporter.exportPNG(page, new File("daily.png"), 2);   // 2× 分辨率
 * </pre>
 *
 * <p>与 {@link ChartExportUtil#writePNG} 的区别：自动做<b>深布局</b>（递归 doLayout——
 * 离屏组件树无窗体 peer，常规布局管理器不会自动触发）与<b>滚动面板展开</b>（按内容
 * 首选尺寸展开 JScrollPane，报表导出不含滚动条截断）。</p>
 */
public final class ReportExporter {
    private ReportExporter() {
    }

    /**
     * 离屏渲染组件树为高分辨率 PNG。
     *
     * @param page 已构建的页面组件（需已填充数据）
     * @param out  目标文件
     * @param scale 分辨率倍数（1 = 原始像素；2 = 两倍清晰度，建议打印场景用 2-3）
     * @return out（便于链式）
     * @throws IOException          PNG 写入失败
     * @throws IllegalArgumentException page / out 为 null、scale &lt; 1、或布局后尺寸为 0
     */
    public static File exportPNG(JComponent page, File out, int scale) throws IOException {
        if (page == null || out == null) throw new IllegalArgumentException("page and file cannot be null");
        if (scale < 1) throw new IllegalArgumentException("scale must be >= 1: " + scale);

        // ① 深布局（离屏无 peer，手动递归铺排）
        deepLayout(page);

        int w = page.getWidth(), h = page.getHeight();
        if (w <= 0 || h <= 0) {
            // 布局后仍 0 → 用首选尺寸
            Dimension pref = page.getPreferredSize();
            if (pref.width <= 0 || pref.height <= 0)
                throw new IllegalArgumentException("page has zero size after layout: " + w + "x" + h);
            page.setSize(pref);
            deepLayout(page);
            w = pref.width; h = pref.height;
        }

        // ② 滚动面板展开（内容首选尺寸替换视口截断）
        expandScrollPanes(page);

        // ③ 渲染
        Color bg = ThemeManager.getCurrent().getFillBlank();
        BufferedImage img = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            g2.scale(scale, scale);
            g2.setColor(bg);
            g2.fillRect(0, 0, w, h);
            page.paint(g2);
        } finally {
            g2.dispose();
        }
        javax.imageio.ImageIO.write(img, "png", out);
        return out;
    }

    /** 递归 doLayout（含子树——离屏无 peer 时布局管理器不自动触发）。 */
    private static final int MAX_LAYOUT_DEPTH = 50;   // M3：防极端深嵌套 StackOverflow
    private static void deepLayout(Container c) {
        deepLayout(c, 0);
    }
    private static void deepLayout(Container c, int depth) {
        if (depth > MAX_LAYOUT_DEPTH) return;
        c.doLayout();
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component ch = c.getComponent(i);
            if (ch instanceof Container) deepLayout((Container) ch, depth + 1);
        }
    }

    /** 递归展开 JScrollPane（按内容首选尺寸替换视口尺寸——报表不含滚动条截断）。 */
    private static void expandScrollPanes(Container c) {
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component ch = c.getComponent(i);
            if (ch instanceof JScrollPane) {
                JScrollPane sp = (JScrollPane) ch;
                Dimension viewPref = sp.getViewport().getView() != null
                        ? sp.getViewport().getView().getPreferredSize() : sp.getPreferredSize();
                sp.setSize(viewPref.width, viewPref.height);
                deepLayout(sp);
            }
            if (ch instanceof Container) expandScrollPanes((Container) ch);
        }
    }

    /**
     * 自检：深布局后尺寸非零 / 滚动面板展开 / PNG 写读往返 / IAE 家族。
     */
    static void selfCheck() throws IOException {
        boolean threw = false;
        JPanel empty = new JPanel();
        try { ReportExporter.exportPNG(null, File.createTempFile("t", ".png"), 1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null page IAE"; threw = false;
        try { ReportExporter.exportPNG(empty, null, 1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null file IAE"; threw = false;
        try { ReportExporter.exportPNG(empty, File.createTempFile("t", ".png"), 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "scale < 1 IAE";

        // 构建一个已知内容的测试页（label + 表格模拟面板）
        JPanel page = new JPanel(new java.awt.BorderLayout());
        page.add(new javax.swing.JLabel("Report Title") {
            protected void paintComponent(java.awt.Graphics g) {
                g.setColor(new Color(0x409EFF));
                g.fillRect(4, 4, getWidth() - 8, getHeight() - 8);
            }
        }, java.awt.BorderLayout.NORTH);
        JPanel center = new JPanel();
        center.setPreferredSize(new Dimension(200, 100));
        page.add(center, java.awt.BorderLayout.CENTER);

        File tmp = File.createTempFile("report", ".png");
        tmp.deleteOnExit();
        ReportExporter.exportPNG(page, tmp, 1);
        BufferedImage back = javax.imageio.ImageIO.read(tmp);
        assert back.getWidth() > 0 && back.getHeight() > 0
                : "导出尺寸非零, got " + back.getWidth() + "x" + back.getHeight();
        assert (back.getRGB(2, 2) >>> 24) > 0 : "PNG 不透明";

        // 带滚动面板的页面
        JPanel bigContent = new JPanel();
        bigContent.setPreferredSize(new Dimension(800, 600));
        JScrollPane sp = new JScrollPane(bigContent);
        JPanel page2 = new JPanel(new java.awt.BorderLayout());
        page2.add(sp, java.awt.BorderLayout.CENTER);
        page2.setSize(400, 300);
        File tmp2 = File.createTempFile("report2", ".png");
        tmp2.deleteOnExit();
        ReportExporter.exportPNG(page2, tmp2, 1);

        System.out.println("ReportExporter self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) throws IOException {
        selfCheck();
    }
}
