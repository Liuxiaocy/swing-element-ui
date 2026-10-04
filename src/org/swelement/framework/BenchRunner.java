package org.swelement.framework;

import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 框架性能基准（Radiance LightBeam 方法论）：离屏缓存后计时。
 * <p>
 * 静态场景测整帧渲染毫秒；动态场景测高频交互路径（hover 连续变化、主题切换）。
 * 运行 10 暖帧填满绘制缓存后，对稳态帧计时 N 轮取中位数。结果写 JSON 便于回归对比。
 * <p>
 * <b>--large 套件（100k 行表格探针，阶段三开局）：</b>{@code BenchRunner --large}
 * 灌入 100,000 行 × 8 列 MES 批次表（批次号/晶圆号/工位/工序/状态/数量/时间戳/备注），
 * 测七场景 + heap.delta，写 {@code benchmark-large.json}（独立文件，不覆写既有结果）：
 * 一次性场景（灌入/排序/过滤/清筛选/导出）每轮自含状态重置后计时，
 * 帧场景（视口渲染）暖帧后测 N 帧取中位。正确性守卫失败即响亮抛出（不写 JSON）。
 * headless 下渲染/导出场景写 {@code "skipped:headless"}；单轮超 120 s 的场景写
 * {@code "aborted:timeout"}（超时即数据）。heap.delta 为 GC 后堆增量，<b>指示性口径非精确</b>。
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
 * 运行：{@code java -cp out org.swelement.framework.BenchRunner [--large] [--out 文件]}
 * （帧套件需显示环境；不要加入 run-checks——性能数字不是断言。）
 */
public final class BenchRunner {

    private static final int WARMUP = 10;
    private static final int MEASURE = 30;

    /** 场景结果收集表（场景名 -> 中位毫秒 / 状态标记字符串等）。 */
    private static final Map<String, Object> RESULTS = new LinkedHashMap<String, Object>();

    private BenchRunner() { }

    /**
     * 基准入口：解析 {@code --large}（100k 行大表套件）与 {@code --out <文件>}（结果 JSON
     * 路径，缺省按套件取 benchmark-results.json / benchmark-large.json）；打印环境信息后
     * 在 EDT 跑场景（帧渲染需显示环境，headless 场景写 skipped 标记），最后写 JSON。
     *
     * @param args 可选 --large、--out &lt;文件&gt;
     * @throws Exception 场景执行失败、EDT 等待中断或 JSON 写盘失败时
     */
    public static void main(String[] args) throws Exception {
        String out = null;
        boolean large = false;
        for (int i = 0; i < args.length; i++) {
            if ("--large".equals(args[i])) large = true;
            else if ("--out".equals(args[i]) && i + 1 < args.length) out = args[++i];
        }
        if (out == null) out = large ? "benchmark-large.json" : "benchmark-results.json";
        printEnv();
        final boolean fLarge = large;
        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (fLarge) runLargeScenes(); else runFrameScenes();
        }});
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
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("display: (headless，帧渲染/导出场景将写 skipped:headless)");
        } else {
            GraphicsDevice dev = ge.getDefaultScreenDevice();
            DisplayMode dm = dev.getDisplayMode();
            System.out.println("display: " + dev.getIDstring() + " " + dm.getWidth() + "x" + dm.getHeight()
                    + " @" + dm.getRefreshRate() + "Hz");
        }
        System.out.println("warmup : " + WARMUP + " frames, measure: " + MEASURE + " frames (median)");
        System.out.println();
    }

    private static void record(String name, long[] nanos) {
        Arrays.sort(nanos);
        double medianMs = nanos[nanos.length / 2] / 1e6;
        RESULTS.put(name, Double.valueOf(medianMs));
        System.out.printf("%-24s median %.3f ms%n", name, medianMs);
    }

    /** 记录非中位值：单发毫秒数、状态标记（skipped:headless / aborted:timeout）、heap.delta.mb。 */
    private static void recordValue(String name, Object value) {
        RESULTS.put(name, value);
        System.out.printf("%-24s %s%n", name, value);
    }

    /** 既有帧渲染套件（逐字保留；无参运行时入口，行为不变）。 */
    private static void runFrameScenes() {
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
        for (Map.Entry<String, Object> e : RESULTS.entrySet()) {
            sb.append("  \"").append(e.getKey()).append("\": ").append(jsonValue(e.getValue()));
            if (++n < RESULTS.size()) sb.append(',');
            sb.append('\n');
        }
        sb.append("}\n");
        FileWriter w = new FileWriter(path);
        w.write(sb.toString());
        w.close();
    }

    /** JSON 值序列化：数字直出；字符串带转义（skipped/aborted 标记）。 */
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

    // ==================== --large 套件（100k 行 × 8 列 MES 批次表探针） ====================

    /** 夹具行数。 */
    private static final int LARGE_ROWS = 100000;
    /** 一次性场景轮数（每轮自含状态重置）。 */
    private static final int LARGE_ONESHOT_N = 3;
    /** 一次性场景单轮中止上限：超过即中止场景写 aborted:timeout（超时即数据）。 */
    private static final long SCENE_TIMEOUT_NS = 120L * 1000000000L;
    /** 首轮超过该值改单发口径（不再凑 3 轮中位），控制慢场景总时长。 */
    private static final long SINGLE_SHOT_THRESHOLD_NS = 30L * 1000000000L;
    /** 帧场景累计预算（暖帧+计时共用）：超过即中止/截断，保底 3 样本取中位。 */
    private static final long FRAME_BUDGET_NS = 120L * 1000000000L;
    /** 夹具洗牌种子（固定，保证两轮运行同分布可比）。 */
    private static final long FIXTURE_SEED = 20260925L;
    /** 过滤探针子串：命中备注列 i%10==0 的行，恰好 ~10%。 */
    private static final String FILTER_QUERY = "待复检";
    /** 备注列叶子索引（过滤探针目标列）。 */
    private static final int REMARK_LEAF = 7;

    /** headless 跳过标记值。 */
    private static final String SKIPPED_HEADLESS = "skipped:headless";

    /** 大表场景承载窗（跨场景复用，换表重挂）。 */
    private static JFrame largeFrame;

    /** 一次性场景操作：执行一轮（自含状态重置），返回耗时 ns。 */
    private interface TimedOp { long run(); }

    /**
     * 100k 行七场景 + heap.delta 探针。全程 EDT（invokeAndWait 进入）。
     * <p>
     * 重置口径：一次性场景每轮全新空表重建（灌入/排序/过滤/清筛选会改动库内状态，
     * 复用表会带入前轮残态）；导出为只读复用帧场景表；heap.delta 用全新空表单独灌入。
     */
    private static void runLargeScenes() {
        boolean headless = GraphicsEnvironment.isHeadless();
        System.out.println("large suite: " + LARGE_ROWS + " rows x 8 cols, fixture seed " + FIXTURE_SEED);
        // 夹具先行：计时口径不含夹具构建。行序固定种子洗牌——避免升序输入触发 TimSort
        // 有序快路径虚低 sort 场景成本（真实业务乱序口径）。
        final List<Object[]> rows = buildRows(LARGE_ROWS);

        // 场景 1 ingest.setRows：全新空表首灌（计时仅 setRows 本体；灌后行数守卫）。
        oneShot("ingest.setRows", new TimedOp() { public long run() {
            AstTable t = newLargeTable();
            showLarge(t, headless);
            long t0 = System.nanoTime();
            t.setRows(rows);
            long ns = System.nanoTime() - t0;
            guard(t.getModel().viewRowCount() == LARGE_ROWS,
                    "灌入后可见行数应为 " + LARGE_ROWS + "，实际 " + t.getModel().viewRowCount());
            return ns;
        }});

        // 场景 2 sort.leaf0：全新表灌满（未计时）后全量升序排序一次。
        oneShot("sort.leaf0", new TimedOp() { public long run() {
            AstTable t = newLargeTable();
            showLarge(t, headless);
            t.setRows(rows);
            long t0 = System.nanoTime();
            t.setSort(0, AstTableModel.SortDir.ASC);
            long ns = System.nanoTime() - t0;
            // 守卫：排序后首行 = 全局最小批次号（洗牌夹具），数量列同步为 1。
            Object first = t.getValueAt(0, 0);
            guard("L0000001".equals(first), "排序后首行应为 L0000001，实际 " + first);
            Object qty = t.getValueAt(0, 5);
            guard(Integer.valueOf(1).equals(qty), "排序后首行数量应为 1，实际 " + qty);
            return ns;
        }});

        // 场景 3 filter.substring10pct：全新表灌满（未计时）后按备注列子串过滤（命中 ~10%）。
        oneShot("filter.substring10pct", new TimedOp() { public long run() {
            AstTable t = newLargeTable();
            showLarge(t, headless);
            t.setRows(rows);
            long t0 = System.nanoTime();
            t.setFilter(REMARK_LEAF, FILTER_QUERY);
            long ns = System.nanoTime() - t0;
            // 守卫取 AstTable.getRowCount()（当前筛选下桥行数=可见行口径）——内核 setFilter 走
            // JTable TableRowFilter、不经模型 view，故不可用 model.viewRowCount() 判定。
            int expect = LARGE_ROWS / 10;
            int vis = t.getRowCount();
            guard(vis >= expect - expect / 50 && vis <= expect + expect / 50,
                    "过滤后可见行数应 ~10%±2%（" + (expect - expect / 50) + ".." + (expect + expect / 50) + "），实际 " + vis);
            return ns;
        }});

        // 场景 4 filter.clear：全新表灌满+过滤为前置态（均未计时），计时 clearFilter。
        oneShot("filter.clear", new TimedOp() { public long run() {
            AstTable t = newLargeTable();
            showLarge(t, headless);
            t.setRows(rows);
            t.setFilter(REMARK_LEAF, FILTER_QUERY);
            long t0 = System.nanoTime();
            t.clearFilter();
            long ns = System.nanoTime() - t0;
            guard(t.getRowCount() == LARGE_ROWS,
                    "清筛选后可见行数应为 " + LARGE_ROWS + "，实际 " + t.getRowCount());
            return ns;
        }});

        if (headless) {
            recordValue("viewport.frame@50k", SKIPPED_HEADLESS);
            recordValue("viewport.frame@random", SKIPPED_HEADLESS);
            recordValue("export.csv", SKIPPED_HEADLESS);
        } else {
            // 帧场景共用表：全量 100k、无排序无过滤（绘制/滚动不改变数据态，一次灌满即可）。
            final AstTable t = newLargeTable();
            showLarge(t, false);
            t.setRows(rows);
            final JTable jt = findTable(t);
            guard(jt != null, "组件树内未找到内核 JTable");
            final BufferedImage img = new BufferedImage(Math.max(1, t.getWidth()), Math.max(1, t.getHeight()),
                    BufferedImage.TYPE_INT_ARGB);

            // 场景 5 viewport.frame@50k：滚至第 5 万行后稳态整帧（计时仅绘制本体——回答「是否 O(视口)」）。
            positionRow(jt, 50000);
            frameScene("viewport.frame@50k", new Runnable() { public void run() { paintFrame(t, img); } });

            // 场景 6 viewport.frame@random：随机跳行 + 绘制一并计时（口径：真实滚动交互成本，
            // 跳行 setViewPosition 与整帧绘制同测；固定种子保证两轮运行可复现）。
            final Random rnd = new Random(FIXTURE_SEED);
            frameScene("viewport.frame@random", new Runnable() { public void run() {
                positionRow(jt, rnd.nextInt(LARGE_ROWS));
                paintFrame(t, img);
            }});

            // 场景 7 export.csv：exportCsv 全表（视图=全量无排序无过滤；只读操作复用同表
            // 连测 3 轮取中位——导出不改库内状态，无残态可累积；计时含写盘）。
            final File csv;
            try {
                csv = File.createTempFile("bench-large-export", ".csv");
            } catch (IOException e) {
                throw new RuntimeException("创建导出临时文件失败: " + e.getMessage(), e);
            }
            try {
                oneShot("export.csv", new TimedOp() { public long run() {
                    long t0 = System.nanoTime();
                    try {
                        t.exportCsv(csv);
                    } catch (IOException e) {
                        throw new RuntimeException("CSV 导出失败: " + e.getMessage(), e);
                    }
                    return System.nanoTime() - t0;
                }});
            } finally {
                csv.delete();
            }
        }

        // 场景 8 heap.delta：GC×2 → used → 全新空表灌入 → GC×2 → used → 差值 MB。
        // 口径（指示性非精确）：夹具列表在两次快照间均存活、天然扣除；差值 ≈ 表内核留存成本。
        AstTable heapTable = newLargeTable();
        showLarge(heapTable, headless);
        gc2();
        long before = usedHeap();
        long t0 = System.nanoTime();
        heapTable.setRows(rows);
        long ingestNs = System.nanoTime() - t0;
        gc2();
        double mb = (usedHeap() - before) / (1024.0 * 1024.0);
        recordValue("heap.delta.mb", Double.valueOf(Math.round(mb * 10.0) / 10.0));
        System.out.printf("(heap 场景第 4 次灌入对照: %.0f ms——单发口径，仅作稳定性旁证)%n", ingestNs / 1e6);

        if (largeFrame != null) largeFrame.dispose();
    }

    /** 一次性场景通用驱动：先跑 1 轮——超 120 s 中止（aborted:timeout）、30 s 内补足 3 轮取中位、其余单发。 */
    private static void oneShot(String name, TimedOp op) {
        long first = op.run();
        if (first > SCENE_TIMEOUT_NS) {
            System.out.printf("%-24s ABORTED：首轮 %.0f ms 超 %d s 上限（超时即数据）%n",
                    name, first / 1e6, SCENE_TIMEOUT_NS / 1000000000L);
            recordValue(name, "aborted:timeout");
            return;
        }
        if (first > SINGLE_SHOT_THRESHOLD_NS) {
            System.out.printf("%-24s 单发口径（首轮 %.0f ms ≥ 30 s，不补轮取中位）%n", name, first / 1e6);
            recordValue(name, Double.valueOf(first / 1e6));
            return;
        }
        long[] nanos = new long[LARGE_ONESHOT_N];
        nanos[0] = first;
        for (int i = 1; i < nanos.length; i++) nanos[i] = op.run();
        record(name, nanos);
    }

    /** 帧场景通用驱动：暖帧后计时至多 MEASURE 帧；共享 120 s 预算——超预算截断（保底 3 样本取中位）。 */
    private static void frameScene(String name, Runnable paintOnce) {
        long deadline = System.nanoTime() + FRAME_BUDGET_NS;
        for (int i = 0; i < WARMUP; i++) {
            paintOnce.run();
            if (System.nanoTime() > deadline) {
                System.out.printf("%-24s ABORTED：暖帧阶段超 %d s 预算（超时即数据）%n",
                        name, FRAME_BUDGET_NS / 1000000000L);
                recordValue(name, "aborted:timeout");
                return;
            }
        }
        long[] samples = new long[MEASURE];
        int n = 0;
        for (int i = 0; i < MEASURE; i++) {
            long t0 = System.nanoTime();
            paintOnce.run();
            samples[n++] = System.nanoTime() - t0;
            if (System.nanoTime() > deadline && n >= 3) break;
        }
        if (n < MEASURE) System.out.printf("%-24s 预算截断：仅 %d/%d 样本%n", name, n, MEASURE);
        record(name, Arrays.copyOf(samples, n));
    }

    /**
     * 构建夹具：100k × 8 列 MES 批次表（批次号 L%07d、晶圆号 5000 片循环、工位 20 值循环、
     * 工序 8 值循环、状态 4 值循环、数量递增、时间戳递增、备注含 i%10==0 的「待复检」）。
     * 行序按固定种子洗牌（真实业务乱序口径；避免升序输入触发 TimSort 有序快路径虚低排序成本）。
     */
    private static List<Object[]> buildRows(int n) {
        String[] stations = new String[20];
        for (int i = 0; i < stations.length; i++) stations[i] = String.format("ST-%02d", i + 1);
        String[] processes = {"清洗", "光刻", "刻蚀", "注入", "薄膜", "CMP", "量测", "封装"};
        String[] statuses = {"运行中", "已完成", "排队中", "已暂停"};
        long tsBase = new GregorianCalendar(2026, Calendar.SEPTEMBER, 1, 8, 0, 0).getTimeInMillis();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        List<Object[]> rows = new ArrayList<Object[]>(n);
        for (int i = 1; i <= n; i++) {
            rows.add(new Object[]{
                    String.format("L%07d", i),                    // 批次号
                    String.format("W%06d", (i - 1) % 5000 + 1),   // 晶圆号
                    stations[i % stations.length],                // 工位
                    processes[i % processes.length],              // 工序
                    statuses[i % statuses.length],                // 状态（4 值循环）
                    Integer.valueOf(i),                           // 数量（递增）
                    fmt.format(tsBase + i * 60000L),              // 时间戳（每批次 1 分钟递增）
                    (i % 10 == 0) ? "待复检批次" : "正常批次",     // 备注（过滤探针命中 ~10%）
            });
        }
        Collections.shuffle(rows, new Random(FIXTURE_SEED));
        return rows;
    }

    /** 构建大表夹具表格（8 列 MES 批次口径；每场景独立重建，保证互不带残态）。 */
    private static AstTable newLargeTable() {
        return new AstTable(new AstTableColumn[]{
                new AstTableColumn("批次号", 110),
                new AstTableColumn("晶圆号", 100),
                new AstTableColumn("工位", 80),
                new AstTableColumn("工序", 90),
                new AstTableColumn("状态", 90),
                new AstTableColumn("数量", 80),
                new AstTableColumn("时间戳", 160),
                new AstTableColumn("备注", 120),
        });
    }

    /** 承载显示大表（headless 下跳过——模型场景 1-4/heap 不需显示环境）。 */
    private static void showLarge(AstTable t, boolean headless) {
        if (headless) return;
        if (largeFrame == null) {
            largeFrame = new JFrame("bench-large");
            largeFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            largeFrame.getContentPane().setLayout(new BorderLayout());
            largeFrame.setSize(640, 440);
        } else {
            largeFrame.getContentPane().removeAll();
        }
        t.setPreferredSize(new Dimension(600, 400));
        largeFrame.getContentPane().add(t, BorderLayout.CENTER);
        largeFrame.setVisible(true);
        t.revalidate();
        t.repaint();
    }

    /** 将内核视口定位到指定数据视图行行首（直接 setViewPosition，确定性强、绕开滚动特判）。 */
    private static void positionRow(JTable jt, int row) {
        Rectangle cell = jt.getCellRect(row, 0, true);
        if (jt.getParent() instanceof JViewport) {
            ((JViewport) jt.getParent()).setViewPosition(new Point(cell.x, cell.y));
        }
    }

    /** 正确性守卫：失败即响亮抛出（不写 JSON），消息含实际值。 */
    private static void guard(boolean ok, String msg) {
        if (!ok) throw new IllegalStateException("large 套件守卫失败: " + msg);
    }

    /** Full GC ×2 后取已用堆（heap.delta 口径的采样动作，System.gc 在 Java 8 默认为同步 Full GC）。 */
    private static void gc2() {
        System.gc();
        System.gc();
    }

    /** 当前已用堆（totalMemory - freeMemory）。 */
    private static long usedHeap() {
        Runtime rt = Runtime.getRuntime();
        return rt.totalMemory() - rt.freeMemory();
    }
}
