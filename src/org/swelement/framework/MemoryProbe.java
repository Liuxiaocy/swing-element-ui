package org.swelement.framework;

import org.swelement.ui.AstButton;
import org.swelement.ui.AstCascader;
import org.swelement.ui.AstCheckbox;
import org.swelement.ui.AstPanel;
import org.swelement.ui.AstTable;

import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 内存探针（阶段三收尾 B4）——7×24 挂机口径的起步版：面板装配 / 表格构建 / 弹层开合
 * {@value #ROUNDS} 轮后 gc×2 堆对照。<b>指示性口径非精确</b>：只能给出「轮次后残留」
 * 的量级信号——Δ 为正不必然泄漏（Swing 内部缓存、弱引用清理节奏、JIT 元数据都在同一堆），
 * 连续多轮趋势对比（Δ 随轮次线性增长才是泄漏信号）才有意义。
 *
 * <p><b>定位</b>：手动 runner（照 {@link UiLargeBench} / BenchRunner 惯例，<b>不在门禁
 * 脚本清单——B4 零脚本改动</b>）。输出控制台 + {@code benchmark-memory-probe.json}
 * （运行产物，<b>不入库</b>，与 BenchRunner 产物同惯例）。
 *
 * <p><b>运行</b>：{@code java -cp out org.swelement.framework.MemoryProbe}（需显示环境
 * ——弹层挂真窗分层窗格；headless 下全部场景写 {@code "skipped:headless"}）。
 *
 * <p><b>场景</b>（每轮自含状态重置，轮内 EDT 执行——与组件自检同口径）：
 * <ol>
 *   <li>{@code panel.assemble}：AstPanel 装配子组件（按钮/勾选框）+ 整帧离屏绘制 + 拆卸；</li>
 *   <li>{@code table.build_paint}：AstTable（3 列 × 50 行，每轮新模型）+ 整帧离屏绘制；</li>
 *   <li>{@code popup.open_close}：AstCascader 弹层 showCascader/hideCascader（真窗分层窗格，
 *       单一宿主窗贯穿场景、场景毕 dispose——防挂 teardown 口径）。</li>
 * </ol>
 */
public final class MemoryProbe {

    /** 每场景开合轮次（spec §2：500 轮）。 */
    private static final int ROUNDS = 500;

    /** 输出 JSON（运行产物，不入库）。 */
    private static final String OUT_JSON = "benchmark-memory-probe.json";

    /** headless 跳过标记值。 */
    private static final String SKIPPED_HEADLESS = "skipped:headless";

    private MemoryProbe() { }

    /**
     * 探针入口：依次执行三场景（面板/表格/弹层），每场景前后各 gc×2 取 used heap，
     * 报告 Δ（bytes + MiB，指示性口径）并写 {@value #OUT_JSON}。
     *
     * @param args 未使用
     * @throws Exception EDT 调度失败时抛出
     */
    public static void main(String[] args) throws Exception {
        Map<String, Object> results = new LinkedHashMap<String, Object>();
        boolean headless = GraphicsEnvironment.isHeadless();
        if (headless) {
            results.put("panel.assemble", SKIPPED_HEADLESS);
            results.put("table.build_paint", SKIPPED_HEADLESS);
            results.put("popup.open_close", SKIPPED_HEADLESS);
        } else {
            results.put("panel.assemble", runPanel());
            results.put("table.build_paint", runTable());
            results.put("popup.open_close", runPopup());
        }
        // 控制台摘要
        System.out.println("==== MemoryProbe（指示性口径：Δ 为正不必然泄漏，看多轮趋势）====");
        for (Map.Entry<String, Object> e : results.entrySet()) {
            System.out.println("  " + e.getKey() + " = " + summary(e.getValue()));
        }
        // JSON（最小手写序列化：值仅为 String/Map/Number）
        StringBuilder json = new StringBuilder("{\n");
        int i = 0;
        for (Map.Entry<String, Object> e : results.entrySet()) {
            json.append("  \"").append(e.getKey()).append("\": ").append(toJson(e.getValue()));
            if (++i < results.size()) json.append(",");
            json.append("\n");
        }
        json.append("}\n");
        java.io.FileWriter w = null;
        try {
            w = new java.io.FileWriter(OUT_JSON);
            w.write(json.toString());
        } finally {
            if (w != null) w.close();
        }
        System.out.println("JSON written: " + OUT_JSON);
    }

    // ==================== 场景 ====================

    /** 面板装配/拆卸 500 轮（每轮：AstPanel + 子组件 + 离屏绘制 + removeAll）。 */
    private static Map<String, Object> runPanel() throws Exception {
        long before = gcAndUsed();
        for (int i = 0; i < ROUNDS; i++) {
            final int round = i;
            final Throwable[] err = {null};
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstPanel p = new AstPanel(new BorderLayout());
                    p.add(new AstButton("按钮" + round), BorderLayout.NORTH);
                    p.add(new AstCheckbox("勾选" + round), BorderLayout.CENTER);
                    p.setSize(200, 150);
                    paintOffscreen(p, 200, 150);
                    p.removeAll();
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
        }
        long after = gcAndUsed();
        return result(before, after);
    }

    /** 表格构建/绘制 500 轮（每轮：3 列 × 50 行新模型 + 整帧离屏绘制）。 */
    private static Map<String, Object> runTable() throws Exception {
        long before = gcAndUsed();
        for (int i = 0; i < ROUNDS; i++) {
            final Throwable[] err = {null};
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstTable t = new AstTable(new AstTable.Column[]{
                            new AstTable.Column("工位", 80),
                            new AstTable.Column("批次", 100),
                            new AstTable.Column("数量", 60)});
                    List<Object[]> rows = new ArrayList<Object[]>();
                    for (int r = 0; r < 50; r++) {
                        rows.add(new Object[]{"WS-" + r, "L2026-" + r, r});
                    }
                    t.setRows(rows);
                    t.setSize(400, 300);
                    t.doLayout();
                    paintOffscreen(t, 400, 300);
                } catch (Throwable x) { err[0] = x; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
        }
        long after = gcAndUsed();
        return result(before, after);
    }

    /** 弹层开合 500 轮（AstCascader showCascader/hideCascader，真窗分层窗格）。 */
    private static Map<String, Object> runPopup() throws Exception {
        final AstCascader.Option root = new AstCascader.Option("广东");
        AstCascader.Option gz = new AstCascader.Option("广州");
        gz.addChild(new AstCascader.Option("天河区"));
        root.addChild(gz);
        List<AstCascader.Option> opts = Arrays.asList(root);
        final AstCascader cascader = new AstCascader(opts, 2);
        final javax.swing.JFrame[] frame = {null};
        final java.util.concurrent.atomic.AtomicBoolean opened =
                new java.util.concurrent.atomic.AtomicBoolean();
        long before;
        try {
            // 弹层须挂真窗分层窗格（AnimatedPopup.show 经 getWindowAncestor 取宿主窗）——
            // 单一宿主窗贯穿场景，finally dispose（防挂 teardown 口径）
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("MemoryProbe popup");
                f.getContentPane().setLayout(new java.awt.FlowLayout());
                f.getContentPane().add(cascader);
                f.setSize(500, 400);
                f.setVisible(true);
                frame[0] = f;
            }});
            before = gcAndUsed();
            for (int i = 0; i < ROUNDS; i++) {
                final Throwable[] err = {null};
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        cascader.showCascader();
                        opened.set(cascader.isOpen());
                        cascader.hideCascader();
                    } catch (Throwable t) { err[0] = t; }
                }});
                if (err[0] != null) throw new RuntimeException(err[0]);
                if (!opened.get()) throw new IllegalStateException("popup round " + i + ": 弹层未打开");
            }
        } finally {
            if (frame[0] != null) {
                try {
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        frame[0].dispose();
                    }});
                } catch (Throwable ignored) { }
            }
        }
        long after = gcAndUsed();
        return result(before, after);
    }

    // ==================== 测量 ====================

    /** gc×2 后取 used heap（Runtime.gc 请求非强保证——指示性口径）。 */
    private static long gcAndUsed() {
        for (int i = 0; i < 2; i++) {
            System.gc();
            try { Thread.sleep(60); } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        Runtime rt = Runtime.getRuntime();
        return rt.totalMemory() - rt.freeMemory();
    }

    /** 场景结果表：轮次 + 前后 used heap + Δ。 */
    private static Map<String, Object> result(long before, long after) {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("rounds", ROUNDS);
        r.put("usedBeforeBytes", before);
        r.put("usedAfterBytes", after);
        r.put("deltaBytes", after - before);
        r.put("deltaMiB", Math.round((after - before) / 1024.0 / 1024.0 * 100.0) / 100.0);
        return r;
    }

    /** 离屏整帧绘制（触发完整 paint 路径）。 */
    private static void paintOffscreen(javax.swing.JComponent c, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            c.paint(g);
        } finally {
            g.dispose();
        }
    }

    /** 控制台摘要（Map → "rounds=500 delta=+3.20MiB"；字符串原样）。 */
    private static String summary(Object v) {
        if (!(v instanceof Map)) return String.valueOf(v);
        Map<?, ?> m = (Map<?, ?>) v;
        return "rounds=" + m.get("rounds")
                + " usedBefore=" + fmtMiB(m.get("usedBeforeBytes"))
                + " usedAfter=" + fmtMiB(m.get("usedAfterBytes"))
                + " delta=" + fmtMiB(m.get("deltaBytes"));
    }

    /** MiB 格式化（保留两位）。 */
    private static String fmtMiB(Object bytes) {
        long b = ((Number) bytes).longValue();
        return String.format("%.2fMiB", b / 1024.0 / 1024.0);
    }

    /** 最小 JSON 序列化（String/Map/Number）。 */
    private static String toJson(Object v) {
        if (v instanceof String) return "\"" + v + "\"";
        if (v instanceof Map) {
            StringBuilder sb = new StringBuilder("{");
            int i = 0;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (i++ > 0) sb.append(", ");
                sb.append("\"").append(e.getKey()).append("\": ").append(toJson(e.getValue()));
            }
            return sb.append("}").toString();
        }
        return String.valueOf(v);
    }
}
