package org.swelement.framework;

import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 框架性能基准（Radiance LightBeam 方法论）：离屏缓存后计时。
 * <p>
 * 静态场景测整帧渲染毫秒；动态场景测高频交互路径（hover 连续变化、主题切换）。
 * 运行 10 暖帧填满绘制缓存后，对稳态帧计时 N 轮取中位数。结果写 JSON 便于回归对比。
 * <p>
 * <b>包位置说明：</b>本类依赖 {@code AstAbstractComponent.anim}（protected，
 * 声明于 {@code org.swelement.framework}）。protected 成员对声明类所在包内代码可达，
 * 故 BenchRunner 置于本包以获得同包访问权（AstTable 2.0 前用于驱动 hover 动画进度；
 * 2.0 内核 hover 为无动画即时路径，场景 2 改经公开 mouseMoved 事件驱动）。
 * <p>
 * hover 行经向内核 JTable 分发合成 {@code MOUSE_MOVED} 事件走公开事件路径设置，
 * 与真实交互一致（AstTable 2.0：内核为 {@code AstTableCore} 内的 {@link JTable}，
 * 经组件树遍历取得）。
 * <p>
 * 运行：{@code java -cp out org.swelement.framework.BenchRunner [--out 文件]}
 * （需显示环境；不要加入 run-checks——性能数字不是断言。）
 */
public final class BenchRunner {

    private static final int WARMUP = 10;
    private static final int MEASURE = 30;

    /** 场景结果收集表（场景名 -> 稳态帧中位毫秒）。 */
    private static final Map<String, Double> RESULTS = new LinkedHashMap<String, Double>();

    private BenchRunner() { }

    public static void main(String[] args) throws Exception {
        String out = "benchmark-results.json";
        for (int i = 0; i < args.length - 1; i++) {
            if ("--out".equals(args[i])) out = args[i + 1];
        }
        printEnv();
        SwingUtilities.invokeAndWait(new Runnable() { public void run() { runScenes(); } });
        writeJson(out);
        System.out.println("BenchRunner done -> " + out);
    }

    /** 打印基准环境（用于结果解读，不写入 JSON）。 */
    private static void printEnv() {
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        System.out.println("java   : " + System.getProperty("java.version")
                + " (" + System.getProperty("java.vm.name") + ")");
        System.out.println("os     : " + System.getProperty("os.name")
                + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch"));
        System.out.println("headless: " + GraphicsEnvironment.isHeadless());
        GraphicsDevice dev = ge.getDefaultScreenDevice();
        DisplayMode dm = dev.getDisplayMode();
        System.out.println("display: " + dev.getIDstring() + " " + dm.getWidth() + "x" + dm.getHeight()
                + " @" + dm.getRefreshRate() + "Hz");
        System.out.println("warmup : " + WARMUP + " frames, measure: " + MEASURE + " frames (median)");
        System.out.println();
    }

    private static void record(String name, long[] nanos) {
        Arrays.sort(nanos);
        double medianMs = nanos[nanos.length / 2] / 1e6;
        RESULTS.put(name, medianMs);
        System.out.printf("%-24s median %.3f ms%n", name, medianMs);
    }

    private static void runScenes() {
        // 构建基准表格：4 列 × 20 行（行高 32px，表体内部滚动，同 demo C1 模式，不套 JScrollPane）
        AstTable table = new AstTable(new AstTableColumn[]{
                new AstTableColumn("姓名", 110),
                new AstTableColumn("工号", 90),
                new AstTableColumn("部门", 150),
                new AstTableColumn("入职日期", 130),
        });
        String[] depts = {"平台研发部", "产品设计部", "运营部", "市场部"};
        for (int i = 1; i <= 20; i++) {
            table.addRow("员工" + i, 1000 + i, depts[i % depts.length], "2023-0" + (i % 9 + 1) + "-15");
        }
        table.setPreferredSize(new Dimension(600, 400));

        JFrame frame = new JFrame("bench");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.getContentPane().setLayout(new BorderLayout());
        frame.getContentPane().add(table, BorderLayout.CENTER);
        frame.setSize(620, 420);
        frame.setVisible(true);
        table.revalidate();
        table.repaint();

        // 定位 2.0 内核真实 JTable（AstTable → AstTableCore → JScrollPane → JTable）
        final JTable jtable = findTable(table);

        // 场景 2 前置：经公开事件路径设置 hover 行（内核 mouseMoved 监听器写入 hoverRow）
        jtable.dispatchEvent(new MouseEvent(jtable, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 10, 16, 0, false));

        BufferedImage img = new BufferedImage(table.getWidth(), table.getHeight(), BufferedImage.TYPE_INT_ARGB);

        // 场景 1：表格整帧静态渲染（暖 10 帧填满绘制缓存后测 30 帧）
        for (int i = 0; i < WARMUP; i++) paintFrame(table, img);
        long[] staticNanos = new long[MEASURE];
        for (int i = 0; i < MEASURE; i++) {
            long t0 = System.nanoTime();
            paintFrame(table, img);
            staticNanos[i] = System.nanoTime() - t0;
        }
        record("table.static.frame", staticNanos);

        // 场景 2：行 hover 动态渲染（2.0 hover 为无动画即时路径：两行间交替 mouseMoved
        // 驱动真实 hover 切换路径，动态场景比静态更值得优化）
        int rh = jtable.getRowHeight();
        for (int i = 0; i < WARMUP; i++) {
            moveHover(jtable, rh, i);
            paintFrame(table, img);
        }
        long[] hoverNanos = new long[MEASURE];
        for (int i = 0; i < MEASURE; i++) {
            moveHover(jtable, rh, i);
            long t0 = System.nanoTime();
            paintFrame(table, img);
            hoverNanos[i] = System.nanoTime() - t0;
        }
        record("table.hover.frame", hoverNanos);

        // 场景 3：主题切换（setCurrent 全组件重绘的实际成本，ms/次）。
        // 只注册了默认主题时跳过（JSON 不含该键），属预期。
        List<String> themes = org.swelement.core.theme.ThemeManager.getAvailableThemes();
        if (themes.size() >= 2) {
            long[] themeNanos = new long[Math.min(MEASURE, themes.size() - 1)];
            for (int i = 0; i < themeNanos.length; i++) {
                long t0 = System.nanoTime();
                org.swelement.core.theme.ThemeManager.setCurrent(themes.get((i + 1) % themes.size()));
                themeNanos[i] = System.nanoTime() - t0;
            }
            record("theme.switch.ms", themeNanos);
        } else {
            System.out.printf("%-24s skipped (only %d theme registered)%n", "theme.switch.ms", themes.size());
        }

        frame.dispose();
    }

    /** 对表格执行一次整帧离屏绘制。 */
    private static void paintFrame(JComponent c, BufferedImage img) {
        Graphics2D g = img.createGraphics();
        try {
            c.paint(g);
        } finally {
            g.dispose();
        }
    }

    /** 在偶/奇帧间切换 hover 行（合成 MOUSE_MOVED，行 0 ↔ 行 1 交替）。 */
    private static void moveHover(JTable t, int rowH, int frame) {
        int y = (frame % 2) * rowH + rowH / 2;
        t.dispatchEvent(new MouseEvent(t, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 10, y, 0, false));
    }

    /** 深度优先查找组件树内的第一个 JTable（AstTable 2.0 内核表格）。 */
    private static JTable findTable(java.awt.Container c) {
        for (java.awt.Component ch : c.getComponents()) {
            if (ch instanceof JTable) return (JTable) ch;
            if (ch instanceof java.awt.Container) {
                JTable found = findTable((java.awt.Container) ch);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void writeJson(String path) throws IOException {
        StringBuilder sb = new StringBuilder("{\n");
        int n = 0;
        for (Map.Entry<String, Double> e : RESULTS.entrySet()) {
            sb.append("  \"").append(e.getKey()).append("\": ").append(e.getValue());
            if (++n < RESULTS.size()) sb.append(',');
            sb.append('\n');
        }
        sb.append("}\n");
        FileWriter w = new FileWriter(path);
        w.write(sb.toString());
        w.close();
    }
}
