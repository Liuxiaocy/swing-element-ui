package org.swelement.framework;

import org.swelement.ui.AstSelect;
import org.swelement.ui.AstTree;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

/**
 * UI 大数据探针（阶段三·数据驱动续）：AstSelect 万级选项下拉 / AstTree 万级节点树真实成本测量。
 * <p>
 * <b>定位</b>：手动 runner（同 {@link BenchRunner} 惯例，<b>不在门禁脚本清单——零脚本改动</b>），
 * 只做<b>测量</b>：窗口化 / 远程搜索 / 懒加载实现本身另立项，由本探针数据决定。独立于
 * BenchRunner（不 import 其成员）以保持其稳定。
 * <p>
 * <b>运行</b>：{@code java -cp out org.swelement.framework.UiLargeBench}（需显示环境——弹层挂
 * 真窗分层窗格；headless 下全部场景写 {@code "skipped:headless"}）。输出
 * {@code benchmark-ui-large.json} + 控制台（JSON 为运行产物，<b>不入库</b>）。
 * <p>
 * <b>场景</b>（spec §2，AstSelect 为 filterable 单选，选项 {@code 物料%06d} MES 语义）：
 * <ol>
 *   <li>{@code select.build.{500,2000,10000}}：构造 + 选项注入。现场核对：无公开 setOptions
 *       API、{@code rebuildList} 为私有且仅由弹层打开（showPopup）触发——数据注入成本归入
 *       {@code select.open.10000} 计时，本场景量「数据注入」本体；</li>
 *   <li>{@code select.open.10000}：真窗 + EDT 合成按下（同 AstSelect 自检配方：
 *       installPress → handlePress → togglePopup → showPopup）触发 rebuildList（P3-③ 后 =
 *       O(n) 数据段扫描 + 窗口化布局 O(可见)）+ 弹层 show（同步路径），再整帧离屏绘制一次
 *       ——「打开 → 首帧」总成本；</li>
 *   <li>{@code select.filter.10000}：筛选输入框 {@code setText("物料")}（2 字符，命中全部
 *       1 万选项——重建最坏口径）后经弹层打开（showPopup 读 field.getText()）计时 rebuildList
 *       + 重绘。P3-③ 后 field 另有 document listener 实时路径（弹层开着键入即过滤），本场景
 *       保持「重开应用」计时口径与前窗口化前数据可比。另含未计时机制守卫：子串命中可独立
 *       计算的子集，证明「文本 → rebuildList」管路真实生效；</li>
 *   <li>{@code select.mem.mb}：10k 选项 heap 增量（gc×2 前后差值，<b>指示性口径非精确</b>；
 *       P3-③ 窗口化后弹层驻留组件 ≤ 视口 ± 缓冲（≤12 行），驻留主体为 1 万 Option 数据对象）；</li>
 *   <li>{@code tree.build.10000}：10101 节点（100 组 × 100 子 + 根）模型构建 + 组件构造；</li>
 *   <li>{@code tree.expandAll.10000}：expandAll + 整帧绘制一并计时；</li>
 *   <li>{@code tree.paint}：展开态整帧 Median of 30（暖 10 帧，同 BenchRunner 帧场景惯例）。</li>
 * </ol>
 * <p>
 * <b>口径</b>：一次性场景每轮自含状态重置，首轮超 {@code #SINGLE_SHOT_THRESHOLD} 改单发、
 * 其余 3 轮取中位（同 BenchRunner --large）；单轮计时上限 60 s——超时记
 * {@code "aborted:timeout"}（<b>超时即数据</b>：万级选项若 blow 掉该盒正是要量化的症状），
 * 超时盒经 worker 线程 join 实现，盒触发且 EDT 无响应时剩余场景直接记超时标记。
 * 正确性守卫（选项数 / 弹层真实子行数 / 节点数 / 展开态）失败即响亮抛出（不写 JSON）。
 */
public final class UiLargeBench {

    /** 输出 JSON（运行产物，不入库——与 BenchRunner 产物同惯例）。 */
    private static final String OUT_JSON = "benchmark-ui-large.json";

    /** 场景结果收集表（场景名 -> 中位毫秒 / 状态标记字符串）。 */
    private static final Map<String, Object> RESULTS = new LinkedHashMap<String, Object>();

    /** headless 跳过标记值。 */
    private static final String SKIPPED_HEADLESS = "skipped:headless";
    /** 超时中止标记值（超时即数据）。 */
    private static final String ABORTED_TIMEOUT = "aborted:timeout";

    /** 一次性场景轮数（每轮自含状态重置，同 BenchRunner --large 惯例）。 */
    private static final int ONESHOT_N = 3;
    /** 帧场景暖帧数（同 BenchRunner）。 */
    private static final int WARMUP = 10;
    /** 帧场景计时帧数（同 BenchRunner，取中位）。 */
    private static final int MEASURE = 30;

    /** 单轮计时上限 60 s：超过记 aborted:timeout（超时即数据）。 */
    private static final long SCENE_TIMEOUT_NS = 60L * 1000000000L;
    /** 首轮超 30 s 改单发口径（不再补轮取中位），控制慢场景总时长。 */
    private static final long SINGLE_SHOT_THRESHOLD_NS = 30L * 1000000000L;
    /** 单轮计时上限（毫秒换算）。 */
    private static final long SCENE_TIMEOUT_MS = SCENE_TIMEOUT_NS / 1000000L;
    /** 帧场景累计预算（暖帧 + 计时共用，超过截断，保底 3 样本取中位）。 */
    private static final long FRAME_BUDGET_NS = 60L * 1000000000L;
    /** 帧场景硬盒：预算截断逻辑（60 s）之上再加 hang 保护宽限。 */
    private static final long FRAME_BOX_MS = 75_000L;
    /** EDT 存活 ping 的盒式上限。 */
    private static final long EDT_PING_MS = 10_000L;
    /** 弹层可见有界轮询上限。 */
    private static final long POPUP_WAIT_MS = 2_000L;

    /** AstSelect 三档规模。 */
    private static final int[] SELECT_SIZES = {500, 2000, 10000};
    /** AstTree 规模：100 组 × 100 子 + 根 = 10101 节点。 */
    private static final int TREE_GROUPS = 100, TREE_CHILDREN = 100;

    /**
     * 窗口化弹层子组件数上界（P3-③ 后口径）：可见 6 行 ± ROW_H 缓冲（同 AstSelect selfCheck
     * 的 ≤ 12 结构不变量）。
     */
    private static final int WINDOWED_ROW_CAP = 12;
    /**
     * AstSelect 选项行高（AstSelect.ROW_H 为 private，此处对齐其固定值 32——该值由
     * AstSelect selfCheck 断言钉死，若变更本守卫的条目总高核对将响亮失败）。
     */
    private static final int SELECT_ROW_H = 32;

    /** filter 场景键入的 2 字符（MES 前缀，命中全部 1 万选项——重建最坏口径，同 spec「键入 2 字符」）。 */
    private static final String FILTER_2CH = "物料";
    /** filter 机制守卫子串：命中可独立计算的子集，证明「文本 → rebuildList」管路真实生效。 */
    private static final String FILTER_SUBSET = "0009";

    /** 全部场景键（headless 下按序写 skipped:headless）。 */
    private static final String[] ALL_KEYS = {
            "select.build.500", "select.build.2000", "select.build.10000",
            "select.open.10000", "select.filter.10000", "select.mem.mb",
            "tree.build.10000", "tree.expandAll.10000", "tree.paint",
    };

    /** 承载窗（真窗：弹层挂其分层窗格；屏外定位避免抢焦点，同 AstSelect/AstContextMenu 自检惯例）。 */
    private static JFrame benchFrame;
    /** 承载窗整帧离屏画布（含分层窗格上的弹层）。 */
    private static BufferedImage benchImg;
    /** EDT 是否已判定无响应（超时盒触发后 ping 失败——剩余场景直接记 aborted:timeout）。 */
    private static boolean edtDead = false;
    /** 最近一次开弹层 / 筛选场景的分项耗时 ns：{rebuild+show, 首帧绘制}（控制台旁证）。 */
    private static long[] lastBreakdown;

    /** 在 EDT 上执行的一轮计时操作（每轮自含状态重置）。 */
    private interface EdtOp { long run(); }

    private UiLargeBench() { }

    /**
     * 探针入口：全场景跑批 + JSON / 控制台输出。
     *
     * @param args 命令行参数（未使用）
     * @throws Exception 守卫失败或 IO 失败（响亮抛出，不写 JSON）
     */
    public static void main(String[] args) throws Exception {
        printEnv();
        if (GraphicsEnvironment.isHeadless()) {
            for (String key : ALL_KEYS) recordValue(key, SKIPPED_HEADLESS);
            writeJson(OUT_JSON);
            System.out.println("UiLargeBench done (headless，全场景 skipped) -> " + OUT_JSON);
            return;
        }
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { createBenchFrame(); } });
            runSelectScenes();
            runTreeScenes();
        } finally {
            if (!edtDead) {
                try {
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        if (benchFrame != null) { benchFrame.dispose(); benchFrame = null; }
                    }});
                } catch (Throwable ignored) { /* 不掩盖原始结果 */ }
            }
        }
        writeJson(OUT_JSON);
        System.out.println("UiLargeBench done -> " + OUT_JSON);
        if (edtDead) {
            // EDT 已卡死：非 daemon 的 AWT 线程会挂住 JVM 正常退出——标记均已记录，直接退出
            System.out.println("（EDT 无响应，进程直接退出；超时标记均已写入 JSON）");
            System.exit(0);
        }
    }

    // ==================== AstSelect 场景 ====================

    /** AstSelect 全场景：build 三档 / open / filter / mem。 */
    private static void runSelectScenes() {
        System.out.println("select suite: filterable 单选，选项 物料%06d（MES 语义），规模 "
                + Arrays.toString(SELECT_SIZES));

        // ---- select.build.{500,2000,10000}：构造 + 选项注入（计时本体）。----
        // 现场核对：无公开 setOptions API；rebuildList 为私有、仅由弹层打开触发——
        // 重建成本归入 select.open.10000，本场景量数据注入本体。
        for (final int n : SELECT_SIZES) {
            oneShot("select.build." + n, new EdtOp() { public long run() {
                long t0 = System.nanoTime();
                AstSelect s = new AstSelect(false, true);
                for (int i = 1; i <= n; i++) {
                    String lb = optionLabel(i);
                    s.addOption(new AstSelect.Option(lb, lb));
                }
                long ns = System.nanoTime() - t0;
                guard(s.getOptions().size() == n,
                        "注入后选项数应为 " + n + "，实际 " + s.getOptions().size());
                return ns;
            }});
        }

        // ---- select.open.10000：真窗 + EDT 合成按下 → rebuildList(10k)+弹层 show → 首次整帧绘制。----
        lastBreakdown = null;
        oneShot("select.open.10000", new EdtOp() { public long run() {
            AstSelect s = freshSelect(10000);            // 未计时：每轮自含重建
            showInBench(s, BorderLayout.NORTH);
            long t0 = System.nanoTime();
            press(s);                                    // → togglePopup → showPopup（同步路径）
            long openNs = System.nanoTime() - t0;        // rebuildList（数据段 + 窗口化布局）+ popup.show
            awaitPopup();
            long paintNs = paintFull();                  // 首次整帧绘制（含弹层）
            guardPopupRows(10000, "select.open");
            press(s);                                    // 未计时收尾：收起弹层（自分层窗格摘除）
            lastBreakdown = new long[]{openNs, paintNs};
            return openNs + paintNs;
        }});
        printBreakdown();

        // ---- select.filter.10000：键入 2 字符（命中全部 1 万——重建最坏口径）→ rebuildList + 重绘。----
        // P3-③ 后 field 带 document listener（键入实时过滤）。本场景保持与前窗口化前一致的
        // 「重开应用」计时口径（弹层打开，showPopup 读 field.getText()），前后对照可比；键入
        // 本身（实时路径 rebuild）不计时。
        lastBreakdown = null;
        oneShot("select.filter.10000", new EdtOp() { public long run() {
            AstSelect s = freshSelect(10000);            // 未计时：每轮自含重建
            showInBench(s, BorderLayout.NORTH);
            press(s);                                    // 未计时：空筛选打开（全量 10k 基态）
            awaitPopup();
            JTextField f = findTextField(s);
            guard(f != null, "filterable Select 组件树内未找到筛选输入框 JTextField");
            f.setText(FILTER_2CH);                       // 合成键入 2 字符（P3-③ 后即时触发实时重建，未计时）
            press(s);                                    // 未计时：收起
            long t0 = System.nanoTime();
            press(s);                                    // 计时：showPopup → rebuildList("物料") + popup.show
            long openNs = System.nanoTime() - t0;
            awaitPopup();
            long paintNs = paintFull();                  // 筛选重建后首次整帧绘制
            guardPopupRows(10000, "select.filter");      // "物料"命中全部 → 数据段仍 1 万条目（最坏口径守卫）
            // 机制守卫（未计时）：子串命中可独立计算的子集 → 证明「文本 → rebuildList」管路真实生效
            f.setText(FILTER_SUBSET);
            press(s);
            press(s);
            awaitPopup();
            guardPopupRows(expectedMatches(FILTER_SUBSET, 10000),
                    "select.filter.plumbing(" + FILTER_SUBSET + ")");
            press(s);                                    // 收尾收起
            lastBreakdown = new long[]{openNs, paintNs};
            return openNs + paintNs;
        }});
        printBreakdown();

        // ---- select.mem.mb：10k 选项 heap 增量（gc×2 差值，指示性口径非精确）。----
        // 口径：全新空 Select 挂窗（自身与窗体分配在快照前完成）→ gc×2 → before → 注入 10k 选项
        // + 弹层一次重建（P3-③ 窗口化后弹层驻留组件 ≤ 视口 ± 缓冲（≤12 行），驻留主体为
        // 1 万 Option 数据对象）→ gc×2 → after → 差值 MB。
        final AstSelect[] memHolder = new AstSelect[1];
        Long memReady = edtBoxed(new Callable<Long>() { public Long call() {
            memHolder[0] = new AstSelect(false, true);
            showInBench(memHolder[0], BorderLayout.NORTH);
            return Long.valueOf(1);
        }}, SCENE_TIMEOUT_MS);
        if (memReady == null) { timeoutMarker("select.mem.mb"); return; }
        gc2();
        long before = usedHeap();
        Long memDone = edtBoxed(new Callable<Long>() { public Long call() {
            AstSelect s = memHolder[0];
            for (int i = 1; i <= 10000; i++) {
                String lb = optionLabel(i);
                s.addOption(new AstSelect.Option(lb, lb));
            }
            guard(s.getOptions().size() == 10000, "heap 场景注入后选项数应为 10000，实际 " + s.getOptions().size());
            press(s);                                    // 弹层重建：窗口化后驻留组件 ≤ 视口 ± 缓冲
            awaitPopup();
            guardPopupRows(10000, "select.mem");
            return Long.valueOf(1);
        }}, SCENE_TIMEOUT_MS);
        if (memDone == null) { timeoutMarker("select.mem.mb"); return; }
        gc2();
        double mb = (usedHeap() - before) / (1024.0 * 1024.0);
        recordValue("select.mem.mb", Double.valueOf(Math.round(mb * 10.0) / 10.0));
        edtBoxed(new Callable<Long>() { public Long call() {
            press(memHolder[0]);                         // 收尾收起
            return Long.valueOf(1);
        }}, SCENE_TIMEOUT_MS);
    }

    // ==================== AstTree 场景 ====================

    /** AstTree 全场景：build / expandAll / paint。 */
    private static void runTreeScenes() {
        System.out.println("tree suite: " + TREE_GROUPS + " 组 × " + TREE_CHILDREN
                + " 子 + 根 = " + (1 + TREE_GROUPS + TREE_GROUPS * TREE_CHILDREN) + " 节点");

        // ---- tree.build.10000：模型构建 + 组件构造（计时本体）。----
        oneShot("tree.build.10000", new EdtOp() { public long run() {
            long t0 = System.nanoTime();
            AstTree.TreeNode root = buildTree();
            new AstTree(root);
            long ns = System.nanoTime() - t0;
            guardTreeShape(root);
            return ns;
        }});

        // ---- tree.expandAll.10000：expandAll + 整帧绘制一并计时（每轮全新树未计时重建）。----
        final AstTree[] expandedTree = new AstTree[1];
        lastBreakdown = null;
        oneShot("tree.expandAll.10000", new EdtOp() { public long run() {
            AstTree tree = new AstTree(buildTree());     // 未计时：每轮自含重建
            showInBench(tree, BorderLayout.CENTER);
            long t0 = System.nanoTime();
            tree.expandAll();
            long paintNs = paintFull();                  // 展开后整帧绘制一并计时（spec 场景口径）
            long ns = System.nanoTime() - t0;
            guardExpanded(tree);
            expandedTree[0] = tree;
            lastBreakdown = new long[]{ns - paintNs, paintNs};
            return ns;
        }});
        printBreakdown();

        // ---- tree.paint：展开态整帧 Median of 30（暖 10 帧）。----
        if (expandedTree[0] == null && !RESULTS.containsKey("tree.expandAll.10000")) {
            recordValue("tree.paint", ABORTED_TIMEOUT);
            return;
        }
        if (RESULTS.get("tree.expandAll.10000") instanceof String) {
            System.out.printf("%-22s skipped（前置 expandAll 场景未产出展开态树）%n", "tree.paint");
            recordValue("tree.paint", ABORTED_TIMEOUT);
            return;
        }
        frameScene("tree.paint", new Runnable() { public void run() { paintFull(); }});
    }

    // ==================== 场景驱动（同 BenchRunner --large 惯例：60s 盒 + 3 轮中位 / 帧预算） ====================

    /**
     * 一次性场景通用驱动：每轮自含状态重置；首轮超 60 s 记 aborted:timeout（超时即数据）、
     * 超 30 s 改单发口径、其余补足 3 轮取中位。
     */
    private static void oneShot(String name, final EdtOp op) {
        if (edtDead) { recordValue(name, ABORTED_TIMEOUT); return; }
        Long first = edtBoxed(toCallable(op), SCENE_TIMEOUT_MS);
        if (first == null || first.longValue() > SCENE_TIMEOUT_NS) { timeoutMarker(name); return; }
        if (first.longValue() > SINGLE_SHOT_THRESHOLD_NS) {
            System.out.printf("%-22s 单发口径（首轮 %.0f ms ≥ 30 s，不补轮取中位）%n",
                    name, first.longValue() / 1e6);
            recordValue(name, Double.valueOf(first.longValue() / 1e6));
            return;
        }
        long[] nanos = new long[ONESHOT_N];
        nanos[0] = first.longValue();
        for (int i = 1; i < nanos.length; i++) {
            Long v = edtBoxed(toCallable(op), SCENE_TIMEOUT_MS);
            if (v == null || v.longValue() > SCENE_TIMEOUT_NS) { timeoutMarker(name); return; }
            nanos[i] = v.longValue();
        }
        record(name, nanos);
    }

    /**
     * 帧场景通用驱动：暖帧后计时至多 30 帧，共享 60 s 预算——超预算截断（保底 3 样本取中位）；
     * 整段经 75 s 硬盒保护（预算截断逻辑之上再加 hang 保护）。
     */
    private static void frameScene(String name, final Runnable paintOnce) {
        if (edtDead) { recordValue(name, ABORTED_TIMEOUT); return; }
        final long deadline = System.nanoTime() + FRAME_BUDGET_NS;
        Object r = edtBoxed(new Callable<Object>() { public Object call() {
            for (int i = 0; i < WARMUP; i++) {
                paintOnce.run();
                if (System.nanoTime() > deadline) return ABORTED_TIMEOUT;
            }
            final long[] samples = new long[MEASURE];
            int n = 0;
            for (int i = 0; i < MEASURE; i++) {
                long t0 = System.nanoTime();
                paintOnce.run();
                samples[n++] = System.nanoTime() - t0;
                if (System.nanoTime() > deadline && n >= 3) break;
            }
            if (n == 0) return ABORTED_TIMEOUT;
            if (n < MEASURE) System.out.printf("%-22s 预算截断：仅 %d/%d 样本%n", name, n, MEASURE);
            Arrays.sort(samples, 0, n);
            return Double.valueOf(samples[n / 2] / 1e6);
        }}, FRAME_BOX_MS);
        if (r == null) { timeoutMarker(name); return; }
        if (ABORTED_TIMEOUT.equals(r)) {
            System.out.printf("%-22s ABORTED：超 %d s 预算（超时即数据）%n",
                    name, FRAME_BUDGET_NS / 1000000000L);
            recordValue(name, ABORTED_TIMEOUT);
            return;
        }
        recordValue(name, r);
    }

    /**
     * EDT 盒式执行：worker 线程内 invokeAndWait 把操作派上 EDT，主线程 join(boxMs) 有界等待。
     * <p>
     * 超时返回 {@code null}（EDT 可能仍在忙——随后以 {@link #edtAlive()} 判定是否级联中止；
     * 超时本身即数据）。守卫 / 断言异常响亮传播（不写 JSON，同 BenchRunner 守卫口径）。
     */
    private static <T> T edtBoxed(final Callable<T> op, long boxMs) {
        final AtomicReference<T> result = new AtomicReference<T>();
        final AtomicReference<Throwable> error = new AtomicReference<Throwable>();
        Thread worker = new Thread(new Runnable() { public void run() {
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { result.set(op.call()); } catch (Throwable t) { error.set(t); }
                }});
            } catch (Throwable t) { error.set(t); }
        }}, "ui-large-bench-edt");
        worker.start();
        try { worker.join(boxMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        if (worker.isAlive()) return null;
        if (error.get() != null) {
            throw new IllegalStateException("ui-large 探针场景执行失败: " + error.get(), error.get());
        }
        return result.get();
    }

    /** 超时标记：响亮记录 + EDT 存活判定（无响应则置级联标记，剩余场景直接记超时）。 */
    private static void timeoutMarker(String name) {
        System.out.printf("%-22s ABORTED：单轮超 %d s 上限（超时即数据）%n", name, SCENE_TIMEOUT_NS / 1000000000L);
        recordValue(name, ABORTED_TIMEOUT);
        if (!edtAlive()) {
            edtDead = true;
            System.out.println("EDT 无响应——剩余场景直接记 " + ABORTED_TIMEOUT
                    + "（万级场景卡死 EDT 本身即结构性发现）");
        }
    }

    /** EDT 存活 ping（盒式 no-op invokeAndWait）。 */
    private static boolean edtAlive() {
        return edtBoxed(new Callable<Object>() { public Object call() { return Boolean.TRUE; } },
                EDT_PING_MS) != null;
    }

    private static Callable<Long> toCallable(final EdtOp op) {
        return new Callable<Long>() { public Long call() { return Long.valueOf(op.run()); }};
    }

    // ==================== 现场驱动辅助（公开事件路径，不修改组件） ====================

    /** MES 语义选项标签：物料%06d（1 起）。 */
    private static String optionLabel(int i) { return String.format("物料%06d", i); }

    /** 构建 10101 节点树夹具：根 + 100 分组 × 100 子（物料%06d MES 语义）。 */
    private static AstTree.TreeNode buildTree() {
        AstTree.TreeNode root = new AstTree.TreeNode("root");
        for (int g = 0; g < TREE_GROUPS; g++) {
            AstTree.TreeNode grp = new AstTree.TreeNode(String.format("物料分组%02d", g));
            for (int c = 0; c < TREE_CHILDREN; c++) {
                grp.addChild(new AstTree.TreeNode(optionLabel(g * TREE_CHILDREN + c + 1)));
            }
            root.addChild(grp);
        }
        return root;
    }

    /** 全新 filterable 单选 + n 个选项（守卫响亮）。 */
    private static AstSelect freshSelect(int n) {
        AstSelect s = new AstSelect(false, true);
        for (int i = 1; i <= n; i++) {
            String lb = optionLabel(i);
            s.addOption(new AstSelect.Option(lb, lb));
        }
        guard(s.getOptions().size() == n, "注入后选项数应为 " + n + "，实际 " + s.getOptions().size());
        return s;
    }

    /**
     * 合成按下（公开事件路径，同 AstSelect 自检配方）：installPress → handlePress →
     * isClearHit? 清空 : togglePopup。弹层收 / 展均经此驱动。
     */
    private static void press(Component c) {
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, 10, 10, 0, false));
    }

    /** 把组件挂上承载窗并同步验证布局（真窗：弹层挂其分层窗格）。 */
    private static void showInBench(Component c, Object constraints) {
        benchFrame.getContentPane().removeAll();
        benchFrame.getContentPane().add(c, constraints);
        benchFrame.revalidate();
        benchFrame.validate();
        benchFrame.repaint();
    }

    /** 在承载窗分层窗格内找**可见**的 AnimatedPopup（弹层 show 为同步路径，按自检同款类名匹配）。 */
    private static JComponent findPopup() {
        JLayeredPane lp = benchFrame.getLayeredPane();
        for (Component c : lp.getComponents()) {
            if (c.getClass().getName().contains("AnimatedPopup") && c.isShowing()) return (JComponent) c;
        }
        return null;
    }

    /** 有界轮询等弹层可见（show 为同步路径，轮询为保险）。须在 EDT 上调用。 */
    private static JComponent awaitPopup() {
        long deadline = System.currentTimeMillis() + POPUP_WAIT_MS;
        JComponent p = findPopup();
        while (p == null && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(10); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
            p = findPopup();
        }
        guard(p != null, "弹层未在承载窗分层窗格可见（" + POPUP_WAIT_MS + " ms 内）");
        return p;
    }

    /**
     * 打开态守卫（P3-③ 窗口化口径适配，Ruling-2）：沿「弹层 → 内容面板 → 选项滚动面板 → 视图列表」核对——
     * <ol>
     *   <li><b>组件段</b>：子组件数 ∈ [1, {@link #WINDOWED_ROW_CAP}]——窗口化不变量
     *       （仅视口 ±ROW_H 缓冲内的条目实例化，防测空壳语义不变：行必须真实存在）；</li>
     *   <li><b>数据段</b>：视图首选高 == 期望条目数 × {@link #SELECT_ROW_H}——rebuildList
     *       数据段产出的条目总数精确等于期望（替代原「全量子组件数 == 期望」的筛选精确性证明，
     *       期望值仍由 {@link #expectedMatches(String, int)} 按组件同规则独立计算）。</li>
     * </ol>
     */
    private static void guardPopupRows(int expect, String where) {
        JComponent pop = awaitPopup();
        Container content = (Container) pop.getComponent(0);
        JScrollPane sp = null;
        for (Component c : content.getComponents()) {
            if (c instanceof JScrollPane) sp = (JScrollPane) c;
        }
        guard(sp != null, where + "：弹层内容未找到选项滚动面板");
        Container list = (Container) sp.getViewport().getView();
        int rows = list.getComponentCount();
        guard(rows >= 1 && rows <= WINDOWED_ROW_CAP,
                where + "：窗口化后选项行子组件数应 ∈ [1," + WINDOWED_ROW_CAP + "]，实际 " + rows);
        int entriesH = list.getPreferredSize().height;
        guard(entriesH == expect * SELECT_ROW_H,
                where + "：数据段条目总高应为 " + expect + "×" + SELECT_ROW_H + "=" + (expect * SELECT_ROW_H)
                        + "，实际 " + entriesH);
    }

    /** 树形守卫：总节点数 / 分组数 / 每组子数（防测空壳）。 */
    private static void guardTreeShape(AstTree.TreeNode root) {
        guard(root.getChildren().size() == TREE_GROUPS,
                "分组数应为 " + TREE_GROUPS + "，实际 " + root.getChildren().size());
        for (AstTree.TreeNode g : root.getChildren()) {
            guard(g.getChildren().size() == TREE_CHILDREN,
                    "每组子节点数应为 " + TREE_CHILDREN + "，实际 " + g.getChildren().size());
        }
        guard(countNodes(root) == 1 + TREE_GROUPS + TREE_GROUPS * TREE_CHILDREN,
                "节点总数应为 " + (1 + TREE_GROUPS + TREE_GROUPS * TREE_CHILDREN) + "，实际 " + countNodes(root));
    }

    /** 展开态守卫：根与全部分组均展开（叶无子不判）。 */
    private static void guardExpanded(AstTree tree) {
        AstTree.TreeNode root = tree.getRoot();
        guard(root.isExpanded(), "tree.expandAll：根节点应展开");
        for (AstTree.TreeNode g : root.getChildren()) {
            guard(g.isExpanded(), "tree.expandAll：分组 " + g.label + " 应展开");
        }
    }

    private static int countNodes(AstTree.TreeNode n) {
        int c = 1;
        for (AstTree.TreeNode child : n.getChildren()) c += countNodes(child);
        return c;
    }

    /** 独立期望计算（同组件 matches 规则：忽略大小写 contains）——机制守卫的期望值来源。 */
    private static int expectedMatches(String query, int n) {
        String needle = query.toLowerCase();
        int c = 0;
        for (int i = 1; i <= n; i++) {
            if (optionLabel(i).toLowerCase().contains(needle)) c++;
        }
        return c;
    }

    /** 深度优先查找组件树内的筛选输入框（私有 field 的公开树内定位，同 BenchRunner findTable 惯例）。 */
    private static JTextField findTextField(Container c) {
        for (Component ch : c.getComponents()) {
            if (ch instanceof JTextField) return (JTextField) ch;
            if (ch instanceof Container) {
                JTextField found = findTextField((Container) ch);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** 整帧离屏绘制（含分层窗格上的弹层），返回耗时 ns。 */
    private static long paintFull() {
        if (benchImg == null) {
            benchImg = new BufferedImage(Math.max(1, benchFrame.getWidth()), Math.max(1, benchFrame.getHeight()),
                    BufferedImage.TYPE_INT_ARGB);
        }
        long t0 = System.nanoTime();
        Graphics2D g = benchImg.createGraphics();
        try { benchFrame.paint(g); } finally { g.dispose(); }
        return System.nanoTime() - t0;
    }

    private static void createBenchFrame() {
        benchFrame = new JFrame("ui-large-bench");
        benchFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        benchFrame.getContentPane().setLayout(new BorderLayout());
        benchFrame.setSize(460, 420);
        benchFrame.setLocation(-3000, -3000);   // 屏外：不抢焦点；整帧离屏绘制与屏上同口径
        benchFrame.setVisible(true);
        benchFrame.validate();
    }

    /** 分项旁证打印（rebuild+show 与首帧绘制，首轮之后最后一次的分项）。 */
    private static void printBreakdown() {
        if (lastBreakdown == null) return;
        System.out.printf("  └ 分项（旁证）：rebuild+show %.1f ms + 首帧整帧绘制 %.1f ms%n",
                lastBreakdown[0] / 1e6, lastBreakdown[1] / 1e6);
    }

    // ==================== 输出与环境（同 BenchRunner 格式惯例） ====================

    /** 打印探针环境（结果解读用，不写入 JSON）。 */
    private static void printEnv() {
        System.out.println("java   : " + System.getProperty("java.version")
                + " (" + System.getProperty("java.vm.name") + ")");
        System.out.println("os     : " + System.getProperty("os.name")
                + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch"));
        System.out.println("headless: " + GraphicsEnvironment.isHeadless());
        System.out.println("oneshot: " + ONESHOT_N + " rounds median (first > 30s single-shot, > 60s aborted)");
        System.out.println("frames : warmup " + WARMUP + ", measure " + MEASURE + " (median)");
        System.out.println();
    }

    /** 记录中位毫秒（一次性场景）。 */
    private static void record(String name, long[] nanos) {
        long[] sorted = nanos.clone();
        Arrays.sort(sorted);
        double medianMs = sorted[sorted.length / 2] / 1e6;
        RESULTS.put(name, Double.valueOf(medianMs));
        System.out.printf("%-22s median %.3f ms%n", name, medianMs);
    }

    /** 记录非中位值：单发毫秒、heap MB、状态标记（skipped:headless / aborted:timeout）。 */
    private static void recordValue(String name, Object value) {
        RESULTS.put(name, value);
        System.out.printf("%-22s %s%n", name, value);
    }

    /** 正确性守卫：失败即响亮抛出（不写 JSON，同 BenchRunner 守卫口径）。 */
    private static void guard(boolean ok, String msg) {
        if (!ok) throw new IllegalStateException("ui-large 探针守卫失败: " + msg);
    }

    /** Full GC ×2 后取已用堆（heap 口径的采样动作，System.gc 在 Java 8 默认为同步 Full GC）。 */
    private static void gc2() {
        System.gc();
        System.gc();
    }

    /** 当前已用堆（totalMemory - freeMemory）。 */
    private static long usedHeap() {
        Runtime rt = Runtime.getRuntime();
        return rt.totalMemory() - rt.freeMemory();
    }

    private static void writeJson(String path) throws IOException {
        StringBuilder sb = new StringBuilder("{\n");
        int n = 0;
        for (Map.Entry<String, Object> e : RESULTS.entrySet()) {
            sb.append("  \"").append(e.getKey()).append("\": ").append(jsonValue(e.getValue()));
            if (++n < RESULTS.size()) sb.append(',');
            sb.append('\n');
        }
        sb.append("}\n");
        File f = new File(path);
        FileWriter w = new FileWriter(f);
        w.write(sb.toString());
        w.close();
    }

    /** JSON 值序列化：数字直出；字符串带转义（skipped / aborted 标记）。 */
    private static String jsonValue(Object v) {
        if (!(v instanceof CharSequence)) return String.valueOf(v);
        String s = v.toString();
        StringBuilder sb = new StringBuilder(s.length() + 2).append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') sb.append('\\');
            sb.append(c);
        }
        return sb.append('"').toString();
    }
}
