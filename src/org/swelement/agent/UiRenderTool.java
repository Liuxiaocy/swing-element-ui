package org.swelement.agent;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import org.swelement.core.Animator;
import org.swelement.core.theme.ThemeManager;
import org.swelement.demo.ShowcaseRegistry;
import org.swelement.framework.util.ChartExportUtil;
import org.swelement.framework.util.MiniJson;

/** UiRenderTool——L1 反射工厂离屏渲染 + 组件树结构化快照（D4/D8/D11）；L3 {@code --example}
 *  渲染 Showcase 注册表真实示例面板（agent-ready P1 Task 5）。
 *  用法（须在仓库根执行）：
 *  <pre>java -cp out org.swelement.agent.UiRenderTool &lt;FQCN|短名&gt;
 *      [--w 360] [--h 200] [--theme light|dark|element-light|element-dark] [--scale 1]
 *      [--out &lt;仓库外已存在目录&gt;]
 *      | --example &lt;Showcase 条目名&gt; [--w 800] [--h 600] [--theme …] [--scale …] [--out …]
 *      | --selfcheck</pre>
 *  产物：输出目录下 {@code <SimpleName>.png} + {@code <SimpleName>.snapshot.json}
 *  （--example 模式以条目 name 为文件基名——demo 工厂多返回匿名 JPanel，按类名命名会互相覆盖）；
 *  stdout 一行 {ok, outDir, png, snapshot, nodeCount | error}（--example 另含 example/category/displayName）。
 *  <p>白名单三态：缺省 --out 取 java.io.tmpdir；--out 给了但目录不存在 → 拒绝；
 *  --out 位于仓库内（仓库根自 user.dir 逐级向上找 run-checks.bat/.git 判定，从仓库
 *  子目录运行同样命中——终审 I1）→ 拒绝（渲染产物永不污染工作树）。
 *  <p>--example 与 FQCN 参数互斥（--example 优先）；条目未注册 →
 *  {ok:false, error:"EXAMPLE_NOT_FOUND", hint:…查看全部}。示例工厂在 EDT 执行
 *  （与 ComponentShowcase selfCheck 同约定），缺省尺寸 800x600（demo 面板为整页排版，
 *  L1 的 360x200 会大面积裁切）。
 *  <p>EDT 线程约定（P2-2.2）：{@link #render} 入口设 {@link SwingUtilities}
 *  {@code isEventDispatchThread()} 防护——EDT 上调用抛 IllegalStateException（内部
 *  invokeAndWait 在 EDT 上会抛 Error，须前置为可诊断异常）。L1 反射实例化保持在
 *  EDT 外（理由：纯建对象图、无事件派发假设，失败面是构造器反射错，EDT 外抛错更
 *  干净且缩短 EDT 临界区）；L3 示例工厂保持 EDT 内执行（理由：demo 工厂可能注册
 *  监听/触碰 Swing 单例状态，与 ComponentShowcase selfCheck 的「工厂须在 EDT」约定
 *  一致）——两者差异是「裸对象构造」与「带 UI 副作用的工厂」的边界。
 *  <p>headless：构造/渲染期 HeadlessException → {ok:false, error:"HEADLESS_UNSUPPORTED"}。 */
public final class UiRenderTool {

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        if (args.length < 1) {
            System.err.println("usage: UiRenderTool <FQCN|短名> [--w N] [--h N]"
                    + " [--theme light|dark] [--scale N] [--out 仓库外已存在目录]"
                    + " | --example <Showcase条目名> [同上选项] | --selfcheck");
            System.exit(2);
        }
        try {
            System.out.println(MiniJson.write(render(args)));
        } catch (IllegalArgumentException e) {   // --out 白名单拒绝等参数错：给干净消息而非栈
            System.err.println(e.getMessage());
            System.exit(2);
        } catch (IllegalStateException e) {   // EDT 防护等编程错：同为干净消息（P2-2.2）
            System.err.println(e.getMessage());
            System.exit(2);
        }
    }

    public static Map<String, Object> render(String[] args) throws Exception {
        // EDT 防护（P2-2.2）：render 内部用 invokeAndWait 落 EDT——若调用方已在 EDT，
        // invokeAndWait 会抛不可诊断的 Error（"Cannot call invokeAndWait from the event
        // dispatcher thread"），前置为明确异常
        if (SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException(
                    "render() 不得在 EDT 上调用（内部 invokeAndWait 会死锁式失败），请在普通线程调用");
        // L3：--example <name> 与 FQCN 参数互斥，--example 优先
        int ex = argIndex(args, "--example");
        if (ex >= 0) {
            if (ex + 1 >= args.length)
                throw new IllegalArgumentException("--example 须跟示例名（如 --example AstButton）");
            return renderExample(args, args[ex + 1]);
        }
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        String target = args[0];
        int w = intArg(args, "--w", 360), h = intArg(args, "--h", 200), scale = intArg(args, "--scale", 1);
        String theme = themeArg(args);
        File outDir = outDir(args);
        r.put("outDir", outDir.getAbsolutePath());
        try {
            // 先注册主题再构造组件（VisualBaselineCheck 实证的顺序坑：setCurrent 先于组件构造）
            ThemeManager.ensureDefaultTheme();
            if (theme != null) ThemeManager.setCurrent(theme);
            // L1 反射实例化刻意留在 EDT 外（见类头 javadoc 线程约定）：纯建对象图、
            // 失败面是构造器反射错，EDT 外抛错更干净且缩短 EDT 临界区
            final JComponent c = instantiate(Class.forName(CatalogRef.resolve(target)));
            renderAndSnapshot(r, outDir, c.getClass().getSimpleName(), w, h, scale,
                    new Supplier<JComponent>() { public JComponent get() { return c; } });
        } catch (java.awt.HeadlessException he) {
            r.put("ok", Boolean.FALSE); r.put("error", "HEADLESS_UNSUPPORTED");
        } catch (Exception e) {
            // 展到根因再回喂：InvocationTargetException 之类包装消息本身无诊断价值
            Throwable cause = e;
            while (cause.getCause() != null && cause != cause.getCause()) cause = cause.getCause();
            if (cause instanceof java.awt.HeadlessException) {
                r.put("ok", Boolean.FALSE); r.put("error", "HEADLESS_UNSUPPORTED");
            } else {
                r.put("ok", Boolean.FALSE); r.put("error", "RENDER_FAILED: " + cause);
            }
        }
        return r;
    }

    /** L3 示例渲染（--example &lt;name&gt;）：ShowcaseRegistry 真实示例面板（业务级排版，
     *  非反射裸实例）。注册表由 ComponentShowcase 类装载 static 块构建（Class.forName 触发）；
     *  未注册名 → 结构化红 {ok:false, error:"EXAMPLE_NOT_FOUND", hint}。 */
    static Map<String, Object> renderExample(String[] args, String name) throws Exception {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("example", name);
        Class.forName("org.swelement.demo.ComponentShowcase");   // 触发 static 块 buildRegistry()
        ShowcaseRegistry.ExampleEntry e = resolveExample(name);
        if (e == null) {
            r.put("ok", Boolean.FALSE);
            r.put("error", "EXAMPLE_NOT_FOUND");
            r.put("hint", "java -cp out org.swelement.demo.ComponentShowcase 查看全部");
            return r;
        }
        r.put("category", e.category);
        r.put("displayName", e.displayName);
        File outDir = outDir(args);
        r.put("outDir", outDir.getAbsolutePath());
        try {
            ThemeManager.ensureDefaultTheme();
            String theme = themeArg(args);
            if (theme != null) ThemeManager.setCurrent(theme);
            renderAndSnapshot(r, outDir, e.name,
                    intArg(args, "--w", 800), intArg(args, "--h", 600), intArg(args, "--scale", 1),
                    e.factory);
        } catch (java.awt.HeadlessException he) {
            r.put("ok", Boolean.FALSE); r.put("error", "HEADLESS_UNSUPPORTED");
        } catch (Exception ex) {
            Throwable cause = ex;
            while (cause.getCause() != null && cause != cause.getCause()) cause = cause.getCause();
            if (cause instanceof java.awt.HeadlessException) {
                r.put("ok", Boolean.FALSE); r.put("error", "HEADLESS_UNSUPPORTED");
            } else {
                r.put("ok", Boolean.FALSE); r.put("error", "RENDER_FAILED: " + cause);
            }
        }
        return r;
    }

    /** L3 名称解析：先精确 {@link ShowcaseRegistry#byName}；再宽容回退——大小写不敏感 +
     *  容忍省略 Ast 前缀（button → AstButton，同 L1 短名哲学；注册表另有 ThemeEditor /
     *  LLMForm / AdvancedInteractions / LayoutSystem 四个非 Ast 页）；仍未命中返回 null。 */
    static ShowcaseRegistry.ExampleEntry resolveExample(String name) {
        ShowcaseRegistry.ExampleEntry e = ShowcaseRegistry.byName(name);
        if (e != null) return e;
        for (ShowcaseRegistry.ExampleEntry c : ShowcaseRegistry.all()) {
            if (c.name.equalsIgnoreCase(name) || c.name.equalsIgnoreCase("Ast" + name)) return c;
        }
        return null;
    }

    /** 渲染+快照核心（L1/L3 共用）：关全局动画取终态 → EDT 内由 supplier 取组件 →
     *  深布局 → PNG + 组件树快照 → 恢复动画。supplier 取组件在 EDT 内——L3 传 demo
     *  工厂（工厂须在 EDT，见类头线程约定），L1 传预构建实例的直取 supplier（实例化
     *  已在 EDT 外完成）。快照写失败不整体红：PNG 是主产物，降级
     *  {snapshotWritten:false} 且不写 snapshot 字段（成功路径保持原 snapshot 字段）。
     *  其余异常照常上抛，由调用方按根因分类回喂。 */
    static void renderAndSnapshot(Map<String, Object> r, File outDir, String fileBase,
            int w, int h, int scale, final Supplier<JComponent> supplier) throws Exception {
        final File png = new File(outDir, fileBase + ".png");
        final File snap = new File(outDir, fileBase + ".snapshot.json");
        final int[] nodeCount = new int[1];
        final boolean[] snapWritten = { false };
        // 关全局动画取终态快照（VisualBaselineCheck 批六十四实证：0 进度动画会离屏渲染全空白）
        final boolean prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent c = supplier.get();
                deepLayout(c, w, h);
                try { ChartExportUtil.writePNG(c, png, scale, Color.WHITE); }
                catch (Exception e) { throw new RuntimeException(e); }
                try {
                    writeSnapshot(c, snap, nodeCount);
                    snapWritten[0] = true;
                } catch (Exception e) {
                    // 快照可选（P2-2.2）：降级信号走结果字段而非整体失败
                    //（nodeCount 已在 writeSnapshot 内先落，写败不吞树统计）
                }
            }});
        } finally {
            Animator.setAnimationsEnabled(prevAnim);
        }
        r.put("ok", Boolean.TRUE);
        r.put("png", png.getAbsolutePath());
        if (snapWritten[0]) r.put("snapshot", snap.getAbsolutePath());
        else r.put("snapshotWritten", Boolean.FALSE);
        r.put("nodeCount", Integer.valueOf(nodeCount[0]));
    }

    /** 主题参数：light/dark 归一化为 ThemeManager 注册名 element-light/element-dark，
      *  完整注册名（或自注册主题名）原样透传。 */
    static String themeArg(String[] args) {
        String t = strArg(args, "--theme", null);
        if (t == null) return null;
        if ("light".equalsIgnoreCase(t)) return "element-light";
        if ("dark".equalsIgnoreCase(t)) return "element-dark";
        return t;
    }

    /** FQCN 直用；短名解析收敛至包内共享 {@link CatalogRef}（P2-2.2，与 CatalogTool
     *  单份实现）——name / 去 Ast 前缀的 name / doc 文件名（大小写不敏感）→ fqcn。 */

    /** L1 反射工厂：优先公共无参构造（全目录仅 AstCrudPage/AstListPage 有）；
     *  缺失时选参数最少的<b>公共</b>构造（{@link Class#getConstructor} 口径——
     *  {@code getDeclaredConstructor} 会命中私有构造、newInstance 必抛
     *  IllegalAccessException）并合成默认实参——boolean→false、数值→0、char→空格、
     *  String→""（如 AstButton("测试")→AstButton("")）、枚举→首常量、其余引用→null。
     *  最短参数并列时按「参数类型全名拼接」字典序稳定化（getConstructors 顺序是
     *  JVM 返回序、跨运行不保证——并列时选定哪个构造须可复现，P2-2.2）。 */
    static JComponent instantiate(Class<?> k) throws Exception {
        try {
            return (JComponent) k.getConstructor().newInstance();
        } catch (NoSuchMethodException noZeroArg) {
            Constructor<?> best = bestPublicConstructor(k);
            if (best == null) throw new IllegalStateException("无可公共调用的构造器: " + k.getName());
            Object[] argv = new Object[best.getParameterCount()];
            for (int i = 0; i < argv.length; i++) argv[i] = defaultArg(best.getParameterTypes()[i]);
            return (JComponent) best.newInstance(argv);
        }
    }

    /** 参数最少的公共构造；并列取「参数类型全名拼接」（逗号连接 getName()）字典序
     *  最小者——确定性并列裁决（P2-2.2）。无公共构造返回 null。 */
    static Constructor<?> bestPublicConstructor(Class<?> k) {
        Constructor<?> best = null;
        String bestKey = null;
        for (Constructor<?> c : k.getConstructors()) {
            if (best == null || c.getParameterCount() < best.getParameterCount()) {
                best = c;
                bestKey = paramKey(c);
            } else if (c.getParameterCount() == best.getParameterCount()) {
                String key = paramKey(c);
                if (key.compareTo(bestKey) < 0) { best = c; bestKey = key; }
            }
        }
        return best;
    }

    private static String paramKey(Constructor<?> c) {
        StringBuilder sb = new StringBuilder();
        for (Class<?> t : c.getParameterTypes()) sb.append(t.getName()).append(',');
        return sb.toString();
    }

    private static Object defaultArg(Class<?> t) {
        if (t == boolean.class) return Boolean.FALSE;
        if (t == int.class) return Integer.valueOf(0);
        if (t == long.class) return Long.valueOf(0L);
        if (t == double.class) return Double.valueOf(0d);
        if (t == float.class) return Float.valueOf(0f);
        if (t == short.class) return Short.valueOf((short) 0);
        if (t == byte.class) return Byte.valueOf((byte) 0);
        if (t == char.class) return Character.valueOf(' ');
        if (t == String.class) return "";
        if (t.isEnum()) return t.getEnumConstants()[0];
        return null;
    }

    /** 深布局：根按 CLI 尺寸 setSize 后自顶向下逐层 doLayout——对齐
     *  tools/VisualBaselineCheck 的同名实现（Container.doLayout 只落本层子 bounds，
     *  嵌套容器须逐层再排；简报伪码按子当前宽高重设子 setSize 会覆盖布局管理器
     *  刚算好的 bounds，故弃用）。 */
    static void deepLayout(JComponent root, int w, int h) {
        root.setSize(w, h);
        deepLayout((Component) root);
    }

    private static void deepLayout(Component c) {
        c.doLayout();
        if (c instanceof Container) {
            for (Component ch : ((Container) c).getComponents()) deepLayout(ch);
        }
    }

    /** DFS 快照：{schemaVersion, count, root}——root 每 node 含
     *  path/cls/name/text/bounds/enabled/visible/children（text 尽力提取，无则 null；
     *  bounds 用 List——MiniJson 不序列化原生数组）。节点数（含根）经 nodeCountOut[0]
     *  先于写文件落位——写败上抛 IOException 时树统计不丢（P2-2.2：由
     *  renderAndSnapshot 降级 snapshotWritten:false，不再静默吞——静默会让结果带一个
     *  不存在文件的路径）。 */
    static void writeSnapshot(JComponent c, File f, int[] nodeCountOut) throws java.io.IOException {
        Map<String, Object> root = node(c, "");
        int[] n = new int[1];
        children(c, root, "", n);
        nodeCountOut[0] = n[0] + 1;
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("schemaVersion", Integer.valueOf(1));
        out.put("count", Integer.valueOf(n[0] + 1));
        out.put("root", root);
        Files.write(f.toPath(), (MiniJson.write(out) + "\n").getBytes(StandardCharsets.UTF_8));
    }

    private static void children(JComponent c, Map<String, Object> parent, String path, int[] n) {
        for (int i = 0; i < c.getComponentCount(); i++) {
            if (!(c.getComponent(i) instanceof JComponent)) continue;
            JComponent ch = (JComponent) c.getComponent(i);
            String p = path + "/" + i;
            n[0]++;
            Map<String, Object> m = node(ch, p);
            parent.put("c" + i, m);
            children(ch, m, p, n);
        }
    }

    private static Map<String, Object> node(JComponent c, String path) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("path", path);
        m.put("cls", c.getClass().getName());
        String nm = c.getAccessibleContext() != null
                ? c.getAccessibleContext().getAccessibleName() : null;
        m.put("name", nm != null ? nm : c.getName());
        m.put("text", textOf(c));
        m.put("bounds", Arrays.asList(Integer.valueOf(c.getX()), Integer.valueOf(c.getY()),
                Integer.valueOf(c.getWidth()), Integer.valueOf(c.getHeight())));
        m.put("enabled", Boolean.valueOf(c.isEnabled()));
        m.put("visible", Boolean.valueOf(c.isVisible()));
        return m;
    }

    private static String textOf(javax.swing.JComponent c) {
        if (c instanceof javax.swing.AbstractButton) return ((javax.swing.AbstractButton) c).getText();
        if (c instanceof javax.swing.text.JTextComponent) return ((javax.swing.text.JTextComponent) c).getText();
        if (c instanceof javax.swing.JLabel) return ((javax.swing.JLabel) c).getText();
        return null;
    }

    /** 输出目录白名单：缺省 java.io.tmpdir；--out 必须是已存在目录，且当解析到仓库根
     *  （{@link #findRepoRoot} 自 user.dir 逐级向上找标记；找不到标记 = 仓库外，仅要求
     *  目录存在）时拒绝一切仓库内路径。 */
    static File outDir(String[] args) throws java.io.IOException {
        String p = strArg(args, "--out", null);
        if (p == null) return new File(System.getProperty("java.io.tmpdir"));
        File f = new File(p);
        if (!f.isDirectory()) throw new IllegalArgumentException("--out 必须是已存在目录: " + p);
        File root = repoRoot();
        if (root != null && isInside(f, root)) {
            throw new IllegalArgumentException(
                    "--out 仓库内路径禁止（渲染产物只允许写到仓库外目录）: " + p);
        }
        return f;
    }

    /** 当前进程的仓库根（user.dir 起步向上解析）。 */
    static File repoRoot() {
        return findRepoRoot(new File(System.getProperty("user.dir")));
    }

    /** 仓库根解析（终审 I1）：从 startDir 逐级向上找标记（run-checks.bat 或 .git——
     *  .git 用 exists 而非 isDirectory，兼容 worktree 的 .git 文件形态），命中即返回该
     *  目录 canonical File；到盘符仍未命中返回 null（调用方按仓库外处理）。此前只看
     *  CWD 的 run-checks.bat，从仓库子目录（如 src/）运行 {@code --out ../docs} 会被
     *  绕过——向上解析后任何子目录运行都命中同一根。 */
    static File findRepoRoot(File startDir) {
        try {
            File dir = startDir.getCanonicalFile();
            while (dir != null) {
                if (new File(dir, "run-checks.bat").exists()
                        || new File(dir, ".git").exists()) return dir;
                dir = dir.getParentFile();
            }
            return null;
        } catch (java.io.IOException e) {
            return null;   // canonical 解析失败按仓库外兜底（白名单退化为仅要求目录存在）
        }
    }

    private static boolean isInside(File f, File repoRoot) throws java.io.IOException {
        String a = f.getCanonicalPath();
        String b = repoRoot.getCanonicalPath();
        if (File.separatorChar == '\\') { a = a.toLowerCase(); b = b.toLowerCase(); } // Windows 盘符大小写
        return a.equals(b) || a.startsWith(b + File.separator);
    }

    static int intArg(String[] a, String k, int dflt) {
        String v = strArg(a, k, null);
        return v == null ? dflt : Integer.parseInt(v);
    }

    static String strArg(String[] a, String k, String dflt) {
        for (int i = 1; i < a.length - 1; i++) if (k.equals(a[i])) return a[i + 1];
        return dflt;
    }

    /** 全参位置查选项名（strArg 只扫 1..n-2 且要求成对值，--example 居首位时查不到）。 */
    static int argIndex(String[] a, String k) {
        for (int i = 0; i < a.length; i++) if (k.equals(a[i])) return i;
        return -1;
    }

    static void selfCheck() {
        try {
            Map<String, Object> r = render(new String[] { "org.swelement.ui.AstButton", "--theme", "light" });
            // headless 与有显示同断言（H5 实证：BufferedImage 离屏渲染在 -Djava.awt.headless=true
            // 下对 AstButton 照常 ok:true——无显示 CI 上本 selfCheck 不应无端红）；
            // HEADLESS_UNSUPPORTED 仅作「组件触碰窗口工具包」的结构化兜底，不作断言目标
            assert Boolean.TRUE.equals(r.get("ok")) : String.valueOf(r);
            assert new File(String.valueOf(r.get("png"))).length() > 0 : "PNG 应非空";
            assert r.get("snapshot") != null
                    && new File(String.valueOf(r.get("snapshot"))).length() > 0
                    : "成功路径应保留 snapshot 字段且文件非空（P2-2.2）";
            assert !r.containsKey("snapshotWritten")
                    : "成功路径不应出现 snapshotWritten 字段（P2-2.2，失败专属）";
            assert ((Number) r.get("nodeCount")).intValue() >= 1 : "快照至少含根节点";
            Map<String, Object> red = render(new String[] { "org.swelement.ui.NoSuchClassForSure" });
            assert Boolean.FALSE.equals(red.get("ok"))
                    && String.valueOf(red.get("error")).startsWith("RENDER_FAILED") : String.valueOf(red);
            // 快照写失败降级（P2-2.2）：目录占位 snapshot 目标路径 → 写必败，但 PNG 成功
            // 即整体 ok，snapshot 字段省略 + 显式 snapshotWritten:false
            java.nio.file.Path snapFailDir = java.nio.file.Files.createTempDirectory("uirender-snapfail");
            try {
                new File(snapFailDir.toFile(), "AstButton.snapshot.json").mkdir();
                Map<String, Object> sf = render(new String[] { "org.swelement.ui.AstButton",
                        "--out", snapFailDir.toFile().getAbsolutePath() });
                assert Boolean.TRUE.equals(sf.get("ok")) : "PNG 成功即 ok（快照可选）: " + sf;
                assert !sf.containsKey("snapshot") : "快照失败须省略 snapshot 字段: " + sf;
                assert Boolean.FALSE.equals(sf.get("snapshotWritten"))
                        : "快照失败须显式 snapshotWritten:false: " + sf;
                assert ((Number) sf.get("nodeCount")).intValue() >= 1 : "树遍历不受快照写败影响";
                assert new File(String.valueOf(sf.get("png"))).length() > 0 : "PNG 仍应非空";
            } finally {
                new File(snapFailDir.toFile(), "AstButton.png").delete();
                new File(snapFailDir.toFile(), "AstButton.snapshot.json").delete();
                snapFailDir.toFile().delete();
            }
            // L3 示例渲染：真实示例面板 ok（PNG/快照产物齐）+ 未注册名结构化红
            Map<String, Object> ex = render(new String[] { "--example", "AstButton", "--theme", "light" });
            assert Boolean.TRUE.equals(ex.get("ok")) : String.valueOf(ex);
            assert new File(String.valueOf(ex.get("png"))).length() > 0 : "示例 PNG 应非空";
            assert ((Number) ex.get("nodeCount")).intValue() >= 1 : "示例快照至少含根节点";
            Map<String, Object> exMiss = render(new String[] { "--example", "NoSuchExampleForSure" });
            assert Boolean.FALSE.equals(exMiss.get("ok"))
                    && "EXAMPLE_NOT_FOUND".equals(exMiss.get("error"))
                    && String.valueOf(exMiss.get("hint")).contains("ComponentShowcase")
                    : String.valueOf(exMiss);
            // EDT 防护（P2-2.2）：EDT 上调 render 须抛 IllegalStateException（内部
            // invokeAndWait 在 EDT 上是 Error，前置为可诊断异常）
            final boolean[] edtThrew = { false };
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    render(new String[] { "org.swelement.ui.AstButton" });
                } catch (IllegalStateException e) {
                    edtThrew[0] = true;
                } catch (Exception e) {
                    edtThrew[0] = false;
                }
            }});
            assert edtThrew[0] : "EDT 上调用 render() 应抛 IllegalStateException";
            // 构造选择确定性（P2-2.2）：最短参数并列按「参数类型全名拼接」字典序
            //（java.lang.StringBuffer < java.lang.StringBuilder）稳定裁决
            assert bestPublicConstructor(TieProbe.class).getParameterTypes()[0] == StringBuffer.class
                    : "并列最短构造须按参数类型全名字典序稳定选择";
            // getConstructor 口径（P2-2.2）：私有无参构造不得命中——旧 getDeclaredConstructor
            // 形态会选中它且 newInstance 必抛 IllegalAccessException
            assert NoPublicZeroProbe.class.getDeclaredConstructor().getParameterCount() == 0
                    : "前置：探针确有（私有）无参构造";
            assert !java.lang.reflect.Modifier.isPublic(
                    NoPublicZeroProbe.class.getDeclaredConstructor().getModifiers())
                    : "前置：该无参构造确为私有";
            assert bestPublicConstructor(NoPublicZeroProbe.class).getParameterCount() == 1
                    : "私有无参构造不应被选中，应落公共 1 参构造";
            // 白名单三态：tmpdir 接受 / 不存在目录拒绝 / 仓库内目录拒绝
            assert outDir(new String[] { "x" })
                    .equals(new File(System.getProperty("java.io.tmpdir"))) : "缺省应取 tmpdir";
            boolean threw = false;
            try { outDir(new String[] { "x", "--out", "docs/definitely-not-a-dir" }); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "--out 不存在目录必须拒绝";
            threw = false;
            try { outDir(new String[] { "x", "--out", "docs" }); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "--out 仓库内路径必须拒绝";
            // I1 仓库根向上解析：run-checks.bat 清单内运行根必须可解析，且从仓库子目录
            // （src/、深层 src/org/swelement/agent）出发解析到同一 canonical 根——
            // 模拟子目录场景直接单测解析函数，不必切换真实工作目录
            File root = repoRoot();
            assert root != null : "仓库内运行（run-checks.bat 清单）仓库根必须可解析";
            assert root.equals(findRepoRoot(new File("src")))
                    && root.equals(findRepoRoot(new File("src/org/swelement/agent")))
                    : "子目录运行必须解析到同一仓库根: " + root;
            // 模拟子目录场景的路径判定：src/ 下 --out ../docs 的相对路径仍应判在根内
            assert isInside(new File("src/../docs"), root) : "src/../docs 应判为仓库内路径";
            assert "org.swelement.ui.AstButton".equals(CatalogRef.resolve("button"))
                    : "短名 button 应解析到 AstButton（CatalogRef 共享实现）";
            System.out.println("UiRenderTool selfCheck OK");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** P2-2.2 构造选择确定性探针：两个公共构造参数数并列（均 1 参），类型全名字典序
     *  StringBuffer &lt; StringBuilder，期望稳定选中前者。 */
    public static class TieProbe {
        public TieProbe(StringBuffer b) { }
        public TieProbe(StringBuilder b) { }
    }

    /** P2-2.2 getConstructor 口径探针：私有无参 + 公共 1 参——反射选择不得命中私有者。 */
    public static class NoPublicZeroProbe {
        private NoPublicZeroProbe() { }
        public NoPublicZeroProbe(String s) { }
    }
}
