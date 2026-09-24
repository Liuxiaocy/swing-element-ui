package org.swelement.framework.util;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.geom.Rectangle2D;
import javax.swing.JPanel;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import org.swelement.ui.AstTable;

/**
 * 打印工具：将任意 {@link Component}（travel card、晶圆图、描述列表等整页面板均可）转为
 * 适宽缩放 + 纵向分页切片的 {@link Printable}，并提供 PrinterJob 便捷入口。
 * <p>
 * 与 {@link ChartExportUtil}/{@link TableExportUtil} 同包同风格：全静态、final 类、私有构造。
 * 零第三方依赖（{@code java.awt.print} 为 JDK 自带）。
 * </p>
 * <p>
 * 分页模型（可无头自检的核心数学）：
 * <ul>
 *   <li>适宽缩放 {@code scale = min(1.0, 可打印宽 / 组件全宽)}——只缩小不放大，
 *       窄组件按原尺寸水平居中；</li>
 *   <li>页高（组件坐标）{@code sliceH = 可打印高 / scale}；页数
 *       {@code = ⌈组件全高 / sliceH⌉}；</li>
 *   <li>第 i 页绘制：{@code translate(可打印原点)} → {@code scale} → 水平居中偏移 →
 *       {@code translate(0, -i×sliceH)} → <b>clip 本页切片</b>后 {@code c.print(g2)}
 *       ——正确性优先：每页整绘 + 裁剪；超大表格（数百页）的性能优化 V2 再做。</li>
 * </ul>
 * </p>
 * <p>
 * 尺寸管理约定：{@link #componentPrintable(Component)} 创建时即将组件临时置为 preferred
 * 尺寸且<b>不恢复</b>——调用方拥有尺寸管理；{@link #printComponent}/{@link #printTable}
 * 则在 {@code finally} 中恢复组件原尺寸。AstTable 的 preferred 尺寸即全表
 * （当前排序 + 过滤视图，与导出口径一致），故 printTable = 全表跨页打印。
 * </p>
 * <p>
 * 线程约定：须在 <b>EDT（Event Dispatch Thread）</b>上调用（内部走 {@code c.print}，
 * 与 Swing 组件渲染同一线程约束）。
 * </p>
 * <p>
 * V1 边界：打印预览 UI、页眉/页脚定制、横向便捷 API（接受 PageFormat 参数即可）、
 * PDF 导出、AstTable 冻结带打印特殊处理（打印为全表普通渲染）均不在 V1 范围。
 * 自检口径：分页数学与绘制以 BufferedImage + 自构 Paper（已知可打印区）无头驱动；
 * 真实 PrinterJob（需 OS 打印机）不在自检范围，便捷入口仅冒烟参数校验。
 * </p>
 */
public final class PrintUtil {

    /** ceil 容差：切片页数比值贴着整数（浮点噪声如 3.0000000000000004）时不虚增一页。 */
    private static final double CEIL_EPS = 1e-9;

    private PrintUtil() {
    }

    /**
     * 将组件转为适宽缩放 + 纵向分页切片的 {@link Printable}。
     * <p>
     * 创建时即把组件临时置为 preferred 尺寸（且不恢复）——<b>尺寸管理归调用方</b>。
     * 分页按传入的 {@link PageFormat} 现算：同一 Printable 可用于不同纸张。
     * 组件窄于可打印区时按原尺寸水平居中（不放大）。
     * </p>
     *
     * @param c 待打印组件（preferred 宽高须 &gt; 0；须已在 EDT 上）
     * @return Printable（每页整绘 + 切片裁剪；index ≥ 页数返回 {@code NO_SUCH_PAGE}）
     * @throws IllegalArgumentException c 为 null，或 preferred 宽/高 ≤ 0（附值）
     */
    public static Printable componentPrintable(Component c) {
        Dimension pref = validate(c);
        c.setSize(pref);   // 尺寸管理归调用方：此处置 preferred 且不恢复（javadoc 声明）
        final double fullW = pref.width;
        final double fullH = pref.height;
        return new Printable() {
            @Override public int print(Graphics graphics, PageFormat fmt, int index) throws PrinterException {
                if (!(graphics instanceof Graphics2D))
                    throw new PrinterException("print requires a Graphics2D, got "
                            + graphics.getClass().getName());
                double iw = fmt.getImageableWidth();
                double ih = fmt.getImageableHeight();
                if (iw <= 0 || ih <= 0) return Printable.NO_SUCH_PAGE;   // 退化纸张防御
                double scale = Math.min(1.0, iw / fullW);
                double sliceH = ih / scale;                    // 页高（组件坐标）
                int pages = (int) Math.max(1L, (long) Math.ceil(fullH / sliceH - CEIL_EPS));
                if (index < 0 || index >= pages) return Printable.NO_SUCH_PAGE;

                Graphics2D g2 = (Graphics2D) graphics.create();
                try {
                    g2.translate(fmt.getImageableX(), fmt.getImageableY());
                    g2.scale(scale, scale);
                    // 水平居中偏移（组件坐标；须在 clip 前做——Java2D 的 clip 按调用时变换固化在设备空间）
                    double centerX = Math.max(0.0, (iw / scale - fullW) / 2.0);
                    g2.translate(centerX, 0.0);
                    g2.translate(0.0, -index * sliceH);
                    g2.clip(new Rectangle2D.Double(0.0, index * sliceH, fullW, sliceH));
                    c.print(g2);   // 每页整绘 + 裁剪（正确性优先；大表性能 V2）
                } finally {
                    g2.dispose();
                }
                return Printable.PAGE_EXISTS;
            }
        };
    }

    /**
     * 便捷打印组件：PrinterJob + 可选系统打印对话框。
     * <p>
     * 打印前把组件临时置为 preferred 尺寸，打印结束（含取消/异常）在 {@code finally}
     * 中恢复原尺寸。作业名显示在系统打印队列。
     * </p>
     *
     * @param c          待打印组件（非 null，preferred 宽高 &gt; 0；须已在 EDT 上）
     * @param jobName    打印作业名（非 null）
     * @param showDialog true = 先弹系统打印对话框（用户取消则不打印）
     * @throws PrinterException       打印失败
     * @throws IllegalArgumentException c / jobName 为 null，或 preferred 宽/高 ≤ 0（附值）
     */
    public static void printComponent(Component c, String jobName, boolean showDialog) throws PrinterException {
        validate(c);
        if (jobName == null) throw new IllegalArgumentException("jobName must not be null");
        doPrint(c, jobName, showDialog);
    }

    /**
     * 便捷打印表格全表：{@link AstTable} 的 preferred 尺寸即全表
     * （<b>当前排序 + 过滤视图</b>的全表，与 {@code exportCsv}/剪贴板导出口径一致），
     * 跨页分片由 {@link #componentPrintable(Component)} 完成。尺寸 {@code finally} 恢复。
     *
     * @param table      待打印表格（非 null；打印为全表普通渲染——冻结带按普通列）
     * @param jobName    打印作业名（非 null）
     * @param showDialog true = 先弹系统打印对话框（用户取消则不打印）
     * @throws PrinterException       打印失败
     * @throws IllegalArgumentException table / jobName 为 null，或全表尺寸 ≤ 0（附值）
     */
    public static void printTable(AstTable table, String jobName, boolean showDialog) throws PrinterException {
        printComponent(table, jobName, showDialog);
    }

    /** PrinterJob 主流程：可选对话框 → 置 preferred → setPrintable → print → finally 恢复原尺寸。 */
    private static void doPrint(Component c, String jobName, boolean showDialog) throws PrinterException {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(jobName);
        Dimension old = c.getSize();
        try {
            if (showDialog && !job.printDialog()) return;   // 用户取消 → finally 仍恢复尺寸
            c.setSize(c.getPreferredSize());
            job.setPrintable(componentPrintable(c), job.defaultPage());
            job.print();
        } finally {
            c.setSize(old);   // 恢复原尺寸（取消/异常路径同样恢复）
        }
    }

    /** 参数校验：c 非空且 preferred 宽高 &gt; 0（消息附值）；返回 preferred 尺寸。 */
    private static Dimension validate(Component c) {
        if (c == null) throw new IllegalArgumentException("component must not be null");
        Dimension pref = c.getPreferredSize();
        if (pref == null) throw new IllegalArgumentException("component getPreferredSize() returned null: " + c);
        if (pref.width <= 0 || pref.height <= 0)
            throw new IllegalArgumentException("component preferred size must be positive, got "
                    + pref.width + "x" + pref.height);
        return pref;
    }

    /**
     * 自检：分页数学与绘制以 BufferedImage + 自构 Paper 无头驱动
     * （页数/切片/适宽缩放/水平居中全断言 + IAE 全套 + 便捷入口参数冒烟）。
     * 真实 PrinterJob（需 OS 打印机）不在自检范围——便捷入口只走参数校验路径，
     * 校验先于 {@code PrinterJob.getPrinterJob()}，故无头/无打印机环境安全。
     * 仅在 -ea 开启时生效。
     */
    static void selfCheck() throws PrinterException {
        // ---- 夹具：400×2000 面板，白底 + 顶/中/底三个特征黑块（墨迹判定用「非背景」）----
        JPanel panel = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, 400, 100);       // 顶部块：组件 y [0, 100]
                g.fillRect(0, 950, 400, 100);     // 中部块：组件 y [950, 1050]
                g.fillRect(0, 1900, 400, 100);    // 底部块：组件 y [1900, 2000]
            }
        };
        panel.setPreferredSize(new Dimension(400, 2000));
        Printable p = PrintUtil.componentPrintable(panel);
        assert panel.getWidth() == 400 && panel.getHeight() == 2000
                : "创建即置 preferred 尺寸, got " + panel.getWidth() + "x" + panel.getHeight();

        // ---- 自构 Paper：可打印区 300×500pt，边距 36（页 372×572）----
        PageFormat pf = pageFormat(300, 500, 36, 36);
        // 期望：scale = 300/400 = 0.75；sliceH = 500/0.75 ≈ 666.7（组件坐标）；
        // 页数 = ⌈2000/666.7⌉ = 3。（规格 §3 示例「⌈2000/500⌉=4」为算术笔误——
        // 页高须除以 scale，规范化公式 ⌈fullH/sliceH⌉ = 3。）
        BufferedImage[] pages = new BufferedImage[3];
        for (int i = 0; i < 3; i++) pages[i] = render(p, pf, i, Printable.PAGE_EXISTS);
        render(p, pf, 3, Printable.NO_SUCH_PAGE);

        // ② 切片正确：page0 只含顶部块；page1 只含中部块；末页只含底部块
        //    （组件→页 y：×0.75 + 36。顶块→page0 y[36,111]；中块→page1 y[248.5,323.5]；
        //     底块→page2 y[461,536]。断言带均避开块缘 ≥9px。）
        assert ink(pages[0], 50, 100, 40, 330) > 200 : "page0 应含顶部块墨迹";
        assert ink(pages[0], 130, 560, 0, 372) == 0 : "page0 顶块以下应无墨迹（无底部串页）";
        assert ink(pages[1], 260, 310, 40, 330) > 200 : "page1 应含中部块墨迹";
        assert ink(pages[1], 40, 230, 0, 372) == 0 && ink(pages[1], 340, 560, 0, 372) == 0
                : "page1 中块带外应无墨迹";
        assert ink(pages[2], 470, 525, 40, 330) > 200 : "末页应含底部块墨迹";
        assert ink(pages[2], 40, 440, 0, 372) == 0 : "末页底块以上应无墨迹（无顶部残留）";

        // ③ 适宽缩放 0.75：顶块横向 [0,400]→页 x[36,336)，落位 ±2px
        int[] span = inkSpanX(pages[0], 50, 100);
        assert span[0] >= 34 && span[0] <= 38 : "块左缘应在 36±2, got " + span[0];
        assert span[1] >= 333 && span[1] <= 337 : "块右缘应在 335±2, got " + span[1];

        // ④ 窄组件水平居中：150×120（scale=1 不放大），可打印宽 300 → 左右留白各 75
        JPanel narrow = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        narrow.setPreferredSize(new Dimension(150, 120));
        Printable pn = PrintUtil.componentPrintable(narrow);
        BufferedImage one = render(pn, pf, 0, Printable.PAGE_EXISTS);
        render(pn, pf, 1, Printable.NO_SUCH_PAGE);   // ⌈120/500⌉ = 1 页
        int[] ns = inkSpanX(one, 40, 80);
        int left = ns[0] - 36;
        int right = 335 - ns[1];
        assert left >= 73 && left <= 77 : "窄组件左留白应 75±2, got " + left;
        assert Math.abs(left - right) <= 2 : "左右留白应对称, got left=" + left + " right=" + right;

        // ⑤ IAE 全套（null c/jobName、零尺寸；便捷入口仅参数校验路径——不触真实打印）
        boolean threw = false;
        try { PrintUtil.componentPrintable(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 组件应抛 IAE";
        threw = false;
        try {
            JPanel z = new JPanel();
            z.setPreferredSize(new Dimension(0, 100));
            PrintUtil.componentPrintable(z);
        } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "零宽 preferred 应抛 IAE";
        threw = false;
        try {
            JPanel z = new JPanel();
            z.setPreferredSize(new Dimension(400, 0));
            PrintUtil.componentPrintable(z);
        } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "零高 preferred 应抛 IAE";
        // 零尺寸消息须附值（house rule）
        JPanel zero = new JPanel();
        zero.setPreferredSize(new Dimension(0, 100));
        try {
            PrintUtil.componentPrintable(zero);
            throw new AssertionError("zero preferred width must be rejected");
        } catch (IllegalArgumentException e) {
            assert e.getMessage().contains("0x100") : "IAE 消息须附尺寸值, got " + e.getMessage();
        }
        threw = false;
        try { PrintUtil.printComponent(null, "job", false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "printComponent null 组件应抛 IAE";
        threw = false;
        try { PrintUtil.printComponent(panel, null, false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "printComponent null jobName 应抛 IAE";
        threw = false;
        try { PrintUtil.printTable(null, "job", false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "printTable null 表格应抛 IAE";
        threw = false;
        try {
            AstTable t = new AstTable(new AstTable.Column[] {
                    new AstTable.Column("列A", 120), new AstTable.Column("列B", 120) });
            PrintUtil.printTable(t, null, false);
        } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "printTable null jobName 应抛 IAE";
        System.out.println("PrintUtil self-check OK");
    }

    // ---- 自检辅助（仅 selfCheck 使用） ----

    /** 自构纵向 PageFormat：paper 尺寸 = 可打印区 + 2×边距。 */
    private static PageFormat pageFormat(int iw, int ih, int mx, int my) {
        Paper paper = new Paper();
        paper.setSize(iw + 2 * mx, ih + 2 * my);
        paper.setImageableArea(mx, my, iw, ih);
        PageFormat pf = new PageFormat();
        pf.setPaper(paper);
        return pf;
    }

    /** 白底整页渲染并断言返回码。 */
    private static BufferedImage render(Printable p, PageFormat pf, int index, int expected) throws PrinterException {
        BufferedImage img = new BufferedImage((int) Math.ceil(pf.getWidth()), (int) Math.ceil(pf.getHeight()),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, img.getWidth(), img.getHeight());
            int r = p.print(g, pf, index);
            assert r == expected : "print(" + index + ") 应返回 " + expected + ", got " + r;
        } finally {
            g.dispose();
        }
        return img;
    }

    /** 统计区域非白像素数（墨迹 = 非背景判定，规避打印色域映射）。 */
    private static int ink(BufferedImage img, int y0, int y1, int x0, int x1) {
        int bg = Color.WHITE.getRGB();
        int n = 0;
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++)
                if (img.getRGB(x, y) != bg) n++;
        return n;
    }

    /** 行带 [y0,y1) 内最左/最右墨迹像素 x（整页横扫）。 */
    private static int[] inkSpanX(BufferedImage img, int y0, int y1) {
        int bg = Color.WHITE.getRGB();
        int minX = -1;
        int maxX = -1;
        for (int x = 0; x < img.getWidth(); x++)
            for (int y = y0; y < y1; y++)
                if (img.getRGB(x, y) != bg) {
                    if (minX < 0) minX = x;
                    maxX = x;
                    break;
                }
        assert minX >= 0 : "行带内应有墨迹";
        return new int[] { minX, maxX };
    }

    /** main：跑自检。 */
    public static void main(String[] args) throws PrinterException {
        selfCheck();
    }
}
