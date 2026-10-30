package org.swelement.agent;

import java.awt.Dimension;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.swelement.composite.PageSchema;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.util.MiniJson;

/** SchemaRunner——{@link PageSchema} 的 agent 薄壳（Agent-Ready Phase 4 · R11/N1）：
 * 合法 JSON 页面直出可运行窗口，或离屏渲染 PNG+组件树快照供模型自检，两种模式
 * 共享同一份「validate → 错误逐行回喂 → build」纪律。
 * <pre>java -cp out org.swelement.agent.SchemaRunner &lt;page.json&gt; [--png] [--out 仓库外已存在目录]
 *     | --selfcheck</pre>
 * <ul>
 *   <li><b>窗口模式（缺省）</b>：validate → build → EDT 上 JFrame 展示（窗口标题 =
 *       schema title，无 title 用 "PageSchema"；关闭即退出；尺寸自适应组件
 *       preferredSize、上限 {@value #MAX_W}x{@value #MAX_H}、屏幕居中）</li>
 *   <li><b>--png</b>：不弹窗。复用 {@link UiRenderTool} 的渲染纪律（离屏
 *       BufferedImage → PNG + 组件树快照；关全局动画取终态；工厂在 EDT 内——
 *       build 触真实组件与 UI 单例，同 UiRenderTool L3 线程约定）。输出落
 *       <b>tmpdir 白名单</b>（缺省 java.io.tmpdir；--out 须为已存在目录且在仓库外，
 *       复用 {@link UiRenderTool#outDir} 三态判定，渲染产物永不污染工作树）；
 *       文件基名 = 输入文件名去扩展名。stdout 单行 JSON
 *       {ok, outDir, png, snapshot, nodeCount}（快照写失败降级
 *       snapshotWritten:false，同 UiRenderTool）</li>
 * </ul>
 * <p>错误路径（两模式一致，exit code 见括号）：schema 非法 → failures 列表
 * <b>逐行</b>打印 stdout 回喂模型（1）；文件缺失/不可读 → 单行结构化错误
 * {ok:false, error:"FILE_READ_FAILED: …"}（1）；渲染异常 → 单行
 * {ok:false, error:"RENDER_FAILED: …"}（1）；参数缺失 → usage（2）。
 * <p>EDT 纪律：png/窗口入口自 {@code isEventDispatchThread()} 防护（内部
 * invokeAndWait 在 EDT 上会抛不可诊断 Error，前置为 IllegalStateException）；
 * 组件工厂（PageSchema.build）一律 EDT 内执行。
 * <p>进程退出：窗口模式成功后 main 直接返回（保持 EDT 存活，关窗 EXIT_ON_CLOSE
 * 收尾）；其余路径显式 System.exit 传递 exit code（invokeAndWait 启动的 EDT
 * 不保证随 main 返回终止，gate 判 ERRORLEVEL 需确定性）。
 */
public final class SchemaRunner {

    /** 窗口/离屏尺寸上限（preferredSize 超出按此封顶；不足不放大）。 */
    static final int MAX_W = 1280, MAX_H = 800;

    public static void main(String[] args) throws Exception {
        if (args != null && args.length > 0 && "--selfcheck".equals(args[0])) {
            selfCheck();
            return;
        }
        if (args == null || args.length < 1 || args[0].startsWith("--")) {
            System.err.println("usage: SchemaRunner <page.json> [--png] [--out 仓库外已存在目录] | --selfcheck");
            System.exit(2);
        }
        int code;
        try {
            code = run(args);
        } catch (IllegalArgumentException e) {   // --out 白名单拒绝等参数错：干净消息而非栈（同 UiRenderTool）
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        } catch (IllegalStateException e) {   // EDT 防护等编程错
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        }
        if (code != 0 || UiRenderTool.argIndex(args, "--png") >= 0) System.exit(code);
        // 窗口模式成功：不 System.exit——EDT 存活，关窗时 EXIT_ON_CLOSE 退出
    }

    /** 单次执行（供 main 与 selfCheck）：返回 exit code；输出纪律见类头。 */
    static int run(String[] args) throws Exception {
        String path = args[0];
        String json = readSchemaFile(path);
        if (json == null) return 1;   // 结构化错误行已打印
        List<String> failures = PageSchema.validate(json);
        if (!failures.isEmpty()) {
            for (String f : failures) System.out.println(f);   // 逐行回喂
            return 1;
        }
        if (UiRenderTool.argIndex(args, "--png") >= 0) return runPng(args, json, path);
        showWindow(json);
        return 0;
    }

    /** run() 的 --png 分支本体（run 委托此处；selfCheck 直调注入失败以断言退出码）：
     * 打印单行结果 JSON，退出码按 ok 映射——渲染失败（RENDER_FAILED/
     * HEADLESS_UNSUPPORTED）= 1，CLI 契约，消费方按 exit code 机器判定
     * （W2 Important-1：此前恒 return 0，与类头/报告的 exit 表不符）。 */
    static int runPng(String[] args, String json, String path) throws Exception {
        Map<String, Object> r = pngRender(args, json, fileBase(path));
        System.out.println(MiniJson.write(r));
        return Boolean.TRUE.equals(r.get("ok")) ? 0 : 1;
    }

    /** 读 schema 文件（UTF-8）；失败打印单行结构化错误并返回 null。 */
    static String readSchemaFile(String path) {
        try {
            return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            Map<String, Object> r = new LinkedHashMap<String, Object>();
            r.put("ok", Boolean.FALSE);
            // IOException 消息通常已含路径（如「系统找不到指定的文件。」上下文）；
            // null/空时兜底回显路径，保证错误行可定位到输入文件
            String msg = e.getMessage();
            r.put("error", "FILE_READ_FAILED: " + ((msg == null || msg.isEmpty()) ? path : msg));
            System.out.println(MiniJson.write(r));
            return null;
        }
    }

    /** --png 核心：EDT 内 build → preferredSize 封顶定尺寸 → UiRenderTool 渲染+快照。
     *  返回结果 map（ok:true 含 png/snapshot/nodeCount；ok:false 含 error），不打印。
     *  public 供 MCP server（org.swelement.mcp，跨包）page_preview 工具复用——
     *  「validate → build → 离屏」单份实现，MCP 侧只做参数分发（薄壳约定）。 */
    public static Map<String, Object> pngRender(String[] args, String json, String fileBase) throws Exception {
        if (SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException("pngRender() 不得在 EDT 上调用（内部 invokeAndWait 会死锁式失败）");
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        File outDir = UiRenderTool.outDir(args);   // 白名单三态（缺省 tmpdir / 仓库内拒绝 / 须存在）
        r.put("outDir", outDir.getAbsolutePath());
        try {
            // 主题注册先于组件构造（VisualBaselineCheck 实证顺序坑）
            ThemeManager.ensureDefaultTheme();
            final JComponent[] page = new JComponent[1];
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { page[0] = PageSchema.build(json); } });
            Dimension d = cappedSize(page[0].getPreferredSize());
            final Supplier<JComponent> same = new Supplier<JComponent>() {
                public JComponent get() { return page[0]; }
            };
            UiRenderTool.renderAndSnapshot(r, outDir, fileBase, d.width, d.height, 1, same);
        } catch (Exception e) {
            Throwable cause = e;
            while (cause.getCause() != null && cause != cause.getCause()) cause = cause.getCause();
            r.put("ok", Boolean.FALSE);
            r.put("error", cause instanceof java.awt.HeadlessException
                    ? "HEADLESS_UNSUPPORTED" : "RENDER_FAILED: " + cause);
        }
        return r;
    }

    /** 窗口模式：EDT 内 build+JFrame（pack 自适应 preferredSize，封顶居中，关窗退出）。
     * headless 环境无窗口工具包 → 前置为可诊断 IllegalStateException（提示改走 --png），
     * 同 UiRenderTool 对 HeadlessException 的结构化兜底哲学。 */
    static void showWindow(final String json) throws Exception {
        if (SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException("showWindow() 不得在 EDT 上调用（内部 invokeAndWait 会死锁式失败）");
        ThemeManager.ensureDefaultTheme();
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent page = PageSchema.build(json);
                JFrame frame = new JFrame(titleOf(json));
                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                frame.getContentPane().add(page, java.awt.BorderLayout.CENTER);
                frame.pack();   // 自适应 preferredSize
                frame.setSize(Math.min(frame.getWidth(), MAX_W), Math.min(frame.getHeight(), MAX_H));
                frame.setLocationRelativeTo(null);   // 屏幕居中
                frame.setVisible(true);
            }});
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            if (cause instanceof java.awt.HeadlessException)
                throw new IllegalStateException("窗口模式需要图形环境（headless 下请用 --png 离屏模式）");
            if (cause instanceof RuntimeException) throw (RuntimeException) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw new IllegalStateException("窗口展示失败: " + cause, cause);
        }
    }

    /** preferredSize → 渲染尺寸：各维独立封顶 {@value #MAX_W}x{@value #MAX_H}，
     * 下限 1 兜底（空树退化时仍产出可写 PNG/窗口）。 */
    static Dimension cappedSize(Dimension pref) {
        return new Dimension(Math.max(1, Math.min(pref.width, MAX_W)),
                Math.max(1, Math.min(pref.height, MAX_H)));
    }

    /** 窗口标题：shell 的 page.title（非空时），否则 "PageSchema"。 */
    static String titleOf(String json) {
        try {
            Object root = MiniJson.parse(json);
            if (root instanceof Map) {
                Object page = ((Map<?, ?>) root).get("page");
                if (page instanceof Map) {
                    Object t = ((Map<?, ?>) page).get("title");
                    if (t instanceof String && !((String) t).trim().isEmpty()) return (String) t;
                }
            }
        } catch (IllegalArgumentException ignored) {   // build 已过 validate，此处只兜底
        }
        return "PageSchema";
    }

    /** 输入文件名去目录与扩展名（空则 "page"）——PNG/快照文件基名。 */
    static String fileBase(String path) {
        String n = new File(path).getName();
        int dot = n.lastIndexOf('.');
        if (dot > 0) n = n.substring(0, dot);
        return n.isEmpty() ? "page" : n;
    }

    // ==================== 自检 ====================

    /**
     * 自检（{@code java -ea} 下运行）：合法样例（计划 Task1 样例实证版，自包含常量）
     * 走 --png 全路径断言 ok:true + PNG 非空 + 快照 MiniJson 可解析且 count 与
     * nodeCount 一致（pngRender 直调断产物，run() 全链路断成功 exit 0）；渲染失败
     * （经 runPng 注入）断言 exit 1 + 单行 {ok:false, RENDER_FAILED}（W2 Important-1）；
     * 非法样例断言 failures 逐行回喂格式 + exit 1；文件缺失断言单行结构化错误；
     * EDT 防护；尺寸封顶/标题提取纯函数边界。窗口模式不实测弹窗（无人值守环境），
     * 其代码路径经 --png 的 build 段 + cappedSize/titleOf 断言覆盖。
     */
    static void selfCheck() {
        try {
            final String sample =
                    "{\"schemaVersion\":1,\"page\":{"
                    + "\"type\":\"shell\",\"title\":\"设备管理\","
                    + "\"nav\":[{\"id\":\"dash\",\"label\":\"指标总览\",\"icon\":\"setting\"},"
                    +          "{\"id\":\"list\",\"label\":\"设备台账\",\"icon\":\"EQUIPMENT\"}],"
                    + "\"pages\":{"
                    +   "\"dash\":{\"type\":\"kpi\",\"columns\":3,\"items\":["
                    +     "{\"label\":\"OEE\",\"value\":\"86.5\",\"unit\":\"%\",\"trend\":\"up\",\"delta\":\"+2.1\"},"
                    +     "{\"label\":\"良率\",\"value\":\"98.2\",\"unit\":\"%\",\"trend\":\"flat\"}]},"
                    +   "\"list\":{\"type\":\"crud\",\"title\":\"设备台账\","
                    +     "\"columns\":[{\"key\":\"code\",\"label\":\"编号\"},{\"key\":\"name\",\"label\":\"名称\"},{\"key\":\"status\",\"label\":\"状态\"}],"
                    +     "\"filters\":[{\"key\":\"code\",\"label\":\"编号\",\"kind\":\"TEXT\"},"
                    +                "{\"key\":\"status\",\"label\":\"状态\",\"kind\":\"SELECT\",\"options\":[\"运行\",\"停机\"]}],"
                    +     "\"rows\":[[\"CNC-01\",\"主轴\",\"运行\"],[\"CNC-02\",\"夹具\",\"停机\"]]}},"
                    + "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"报修原因\",\"type\":\"TEXT\"}]}}}";
            final String invalid = "{\"schemaVersion\":2,\"extra\":1,\"page\":{\"type\":\"bogus\"}}";
            java.nio.file.Path dir = Files.createTempDirectory("schemarunner-check");
            try {
                File jsonFile = new File(dir.toFile(), "sample.json");
                Files.write(jsonFile.toPath(), sample.getBytes(StandardCharsets.UTF_8));
                // --png 全路径×2：pngRender 直调断言产物（ok/snapshot/快照可解析）；
                // run() 全链路断言成功退出码 0 + 单行 JSON ok:true
                Map<String, Object> r = pngRender(
                        new String[] { jsonFile.getPath(), "--png", "--out", dir.toString() },
                        sample, "sample");
                assert Boolean.TRUE.equals(r.get("ok")) : String.valueOf(r);
                assert r.get("snapshot") != null : "成功路径应保留 snapshot 字段: " + r;
                assert new File(String.valueOf(r.get("png"))).length() > 0 : "PNG 应非空";
                File snap = new File(String.valueOf(r.get("snapshot")));
                assert snap.length() > 0 : "快照应非空";
                Object parsed = MiniJson.parse(
                        new String(Files.readAllBytes(snap.toPath()), StandardCharsets.UTF_8));
                assert parsed instanceof Map && ((Number) ((Map<?, ?>) parsed).get("count")).intValue() >= 1
                        : "快照须可解析且含 count";
                assert ((Number) r.get("nodeCount")).intValue()
                        == ((Number) ((Map<?, ?>) parsed).get("count")).intValue()
                        : "nodeCount 应与快照 count 一致";
                StringBuilder win = new StringBuilder();
                int winCode = runCapturing(new String[] { jsonFile.getPath(), "--png", "--out", dir.toString() }, win);
                assert winCode == 0 : "--png 成功应 exit 0, got " + winCode + ": " + win;
                Object okLine = MiniJson.parse(win.toString().trim());
                assert okLine instanceof Map && Boolean.TRUE.equals(((Map<?, ?>) okLine).get("ok"))
                        : "成功 stdout 须为单行 {ok:true,…}: " + win;
                // 非法样例：failures 逐行回喂（3 处：未知键/schemaVersion/未知 type）+ exit 1
                File badFile = new File(dir.toFile(), "bad.json");
                Files.write(badFile.toPath(), invalid.getBytes(StandardCharsets.UTF_8));
                StringBuilder out = new StringBuilder();
                int code = runCapturing(new String[] { badFile.getPath(), "--png" }, out);
                assert code == 1 : "非法样例应 exit 1, got " + code;
                String[] lines = out.toString().trim().split("\\r?\\n");
                assert lines.length == 3 : "failures 应逐行回喂 3 行, got " + lines.length + ": " + out;
                for (String line : lines) {
                    assert line.indexOf(": ") > 0 && !line.startsWith(" ")
                            : "回喂行须为 \"<jsonPath>: <原因>\": " + line;
                }
                // 文件缺失：单行结构化错误 + exit 1
                out.setLength(0);
                code = runCapturing(new String[] { new File(dir.toFile(), "nope.json").getPath(), "--png" }, out);
                assert code == 1 : "文件缺失应 exit 1, got " + code;
                Object err = MiniJson.parse(out.toString().trim());
                assert err instanceof Map && Boolean.FALSE.equals(((Map<?, ?>) err).get("ok"))
                        && String.valueOf(((Map<?, ?>) err).get("error")).startsWith("FILE_READ_FAILED")
                        : "文件缺失须回单行 {ok:false, error:FILE_READ_FAILED…}: " + out;
                // EDT 防护：EDT 上调 pngRender 须抛 IllegalStateException
                final boolean[] edtThrew = { false };
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { pngRender(new String[] { "--png" }, sample, "x"); }
                    catch (IllegalStateException e) { edtThrew[0] = true; }
                    catch (Exception e) { edtThrew[0] = false; }
                }});
                assert edtThrew[0] : "EDT 上调用 pngRender() 应抛 IllegalStateException";
                // 渲染失败退出码（W2 Important-1）：经 runPng（run() 的 --png 分支本体）
                // 注入失败断言退出码 1。平台实证（JDK8/Windows）：目录或只读文件占位
                // PNG 目标均被 ImageIO 静默替换、缓存写失败回退内存缓存——IO 侧无法
                // 确定性强制渲染失败（UiRenderTool snapfail 探针只对 Files.write 的
                // 快照有效）；故以 validate 过不了 build 的 json 触发 pngRender 的
                // catch（任何渲染异常同落此分支）→ ok:false + RENDER_FAILED + exit 1
                out.setLength(0);
                code = captureOut(new Thunk() { public int run() throws Exception {
                    return runPng(new String[] { "probe.json", "--png", "--out", dir.toString() },
                            invalid, "probe.json");
                }}, out);
                assert code == 1 : "渲染失败应 exit 1, got " + code + ": " + out;
                Object rf = MiniJson.parse(out.toString().trim());
                assert rf instanceof Map && Boolean.FALSE.equals(((Map<?, ?>) rf).get("ok"))
                        && String.valueOf(((Map<?, ?>) rf).get("error")).startsWith("RENDER_FAILED")
                        : "渲染失败须回单行 {ok:false, error:RENDER_FAILED…}: " + out;
                // 纯函数边界：封顶不放大、极小值兜底、标题缺省
                assert cappedSize(new Dimension(2000, 900)).equals(new Dimension(MAX_W, MAX_H)) : "超限应封顶";
                assert cappedSize(new Dimension(300, 200)).equals(new Dimension(300, 200)) : "不足不应放大";
                assert cappedSize(new Dimension(0, 0)).width >= 1 && cappedSize(new Dimension(0, 0)).height >= 1
                        : "退化 preferredSize 应兜底 ≥1";
                assert "设备管理".equals(titleOf(sample)) : "标题应取 schema title";
                assert "PageSchema".equals(titleOf(
                        "{\"schemaVersion\":1,\"page\":{\"type\":\"kpi\",\"items\":[{\"label\":\"a\"}]}}"))
                        : "无 title 页应缺省 PageSchema";
                assert "sample".equals(fileBase("somewhere/sample.json"))
                        && "x".equals(fileBase("dir/x")) && "y".equals(fileBase("y."))
                        : "文件基名提取（去目录与扩展名）";
            } finally {
                for (String n : new String[] { "sample.json", "bad.json", "sample.png", "sample.snapshot.json" }) {
                    new File(dir.toFile(), n).delete();
                }
                dir.toFile().delete();
            }
            System.out.println("SchemaRunner selfCheck OK");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** 捕获 stdout 的执行体（selfCheck 注入 runPng 等任意入口断言 CLI 输出与退出码）。 */
    interface Thunk {
        int run() throws Exception;
    }

    /** 执行 thunk/run 并捕获 stdout（selfCheck 断言 CLI 输出格式用；exit code 返回值携带）。 */
    static int captureOut(Thunk t, StringBuilder out) throws Exception {
        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
        PrintStream old = System.out;
        System.setOut(new PrintStream(buf, true, "UTF-8"));
        try {
            return t.run();
        } finally {
            System.setOut(old);
            out.append(new String(buf.toByteArray(), StandardCharsets.UTF_8));
        }
    }

    /** run(args) 的捕获执行便捷形态（匿名类内以类名限定 run，避免与 Thunk.run 同名遮蔽）。 */
    static int runCapturing(String[] args, StringBuilder out) throws Exception {
        return captureOut(new Thunk() { public int run() throws Exception { return SchemaRunner.run(args); } }, out);
    }
}
