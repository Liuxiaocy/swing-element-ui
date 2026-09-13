package org.swelement.framework;

import org.swelement.core.AnimationManager;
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
 * 故 BenchRunner 置于本包以获得同包访问权，从而按「setProgress 后 paint」的确定性
 * 方法论驱动 hover 进度——无需反射、不修改任何库代码。
 * <p>
 * hover 行（{@code BodyView.hoverRow}，private）通过向表体分发合成
 * {@code MOUSE_MOVED} 事件走公开事件路径设置，与真实交互一致。
 * <p>
 * 运行：{@code java -cp out org.swelement.benchmark.BenchRunner [--out 文件]}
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

        final AstTable.BodyView body = table.getBodyView();

        // 场景 2 前置：经公开事件路径设置 hover 行（hoverRow 为 private，只能由 mouseMoved 监听器写入）
        body.dispatchEvent(new MouseEvent(body, MouseEvent.MOUSE_MOVED,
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

        // 场景 2：行 hover 动态渲染（progress 0→1 步进 paint，动态场景比静态更值得优化）
        for (int i = 0; i < WARMUP; i++) {
            body.anim.setProgress(AnimationManager.HOVER, i / (float) WARMUP);
            paintFrame(table, img);
        }
        long[] hoverNanos = new long[MEASURE];
        for (int i = 0; i < MEASURE; i++) {
            float p = i / (float) (MEASURE - 1);
            body.anim.setProgress(AnimationManager.HOVER, p);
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
