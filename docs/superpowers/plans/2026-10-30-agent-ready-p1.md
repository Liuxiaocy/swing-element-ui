# Agent-Ready Phase 2（P1：单项回路 + Agent 工具门面 + 示例注册表 + 遗留清偿）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 建成 `org.swelement.agent` 工具门面（验证/渲染/目录/主题四件，含结构化快照与白名单）、`run-checks.py` 单项秒级回路、Showcase 示例注册表可复用；清偿 Phase 1 终审遗留清单。

**Architecture:** 全部纯新增或薄改：`tools/run-checks.py` 加参数；`src/org/swelement/agent/` 新包四类（各带 selfCheck，自动入 --discover）；Showcase 的 REGISTRY 存储抽到 `ShowcaseRegistry`（ComponentShowcase 改为委托，行为不变）；四个 docGap 文档页补齐并清空 KNOWN_DOC_GAPS。

**Tech Stack:** Java 8 / Swing / 零运行时依赖 / Python 3 / MiniJson（parse 数字一律 Double）。

**Spec:** [2026-10-29-agent-ready-master-plan.md](2026-10-29-agent-ready-master-plan.md)（R4/R5/R6 + §四点五遗留清单）、[../specs/2026-10-29-agent-ready-design-points.md](../specs/2026-10-29-agent-ready-design-points.md)（D3/D4/D8/D10/D11；H1/H2/H4/H5 spike 结论见下）。

**分支:** `feature/agent-ready-p1`（自 main 46653a0 切出）

**Spike 结论（2026-10-30，已验证）:**
- H1 ✓：`reg(category, name, displayName, keywords, factory[, codeSample])` 注册表存在（~129 调用点 vs 目录 121 组件）；精确对账在 Task 4 做。
- H5 ✗（全量）：`-Djava.awt.headless=true` 下 `ComponentShowcase --selfcheck` 抛 `java.awt.HeadlessException`——渲染工具必须**按组件** catch HeadlessException 返回结构化错误（`HEADLESS_UNSUPPORTED`），默认假设非 headless 环境（CI windows/macos runner 有桌面会话）。
- H2 ✗：`run-visual.bat` 中文注释被 GBK 控制台误切导致 compile 步骤直接失败（既有缺陷）——Task 6 修复并本机验证。
- H4：在 Task 2 内验证（AssertionError 消息可回喂）。

## Global Constraints

- 零新增依赖；提交格式 `type(scope): 中文描述`；每任务验证步骤必须实跑留证
- agent 包四类**零依赖**（仅 java.* 与 org.swelement.*），每个带 `static void selfCheck()` + main（自动被 `--discover` 扫到，须入 run-checks.bat 清单）
- 渲染输出白名单：默认 `java.io.tmpdir`，`--out` 显式目录必须已存在；**永不写仓库内路径**
- 结构化结果一律 `{ok:..., error?/failures?..., hint?}`（D10 validate-not-throw）；JSON 用 MiniJson
- ThemeManager API：`ensureDefaultTheme()` / `setCurrent(String themeName)`（注册名）；**先 setCurrent 再构造组件**以避开 crossFade 动画路径
- Task 4 的 Showcase 改动行为等价：run-checks [173] ShowcaseSections demo 矩阵与 SampleCodeCheck 必须保持全绿

---

### Task 1: run-checks.py 增 --single 与 --json（R4）

**Files:** Modify `tools/run-checks.py`（main() 的 sys.argv 手工解析处，约 213-218 行）

**Interfaces:**
- Produces: `python tools/run-checks.py --single <FQCN> [--json]`（单项秒级回路）；`--json` 亦可与全量/`--limit` 组合，输出 JSON 数组 `[{"idx":int,"cmd":str,"status":"PASS|FAIL","elapsed_ms":int}]` 到 stdout（非 JSON 的进度行进 stderr，保证 stdout 可被 `json.loads` 直接解析）

- [ ] Step 1: `--single` 分支——解析 FQCN → 构造单条命令 `"java -ea -cp out <FQCN>"`（沿用现有 JDK 探测与命令执行函数）→ 执行 → 透传子进程退出码为本脚本退出码；类不在清单时提示"先 build"并以 exit 2 结束
- [ ] Step 2: `--json` 支持——在现有执行循环外再包一层：捕获 (idx, cmd, status, elapsed)，结束时 stdout 打印 `json.dumps(list, ensure_ascii=False)`；与 `--single` 组合时输出单元素数组
- [ ] Step 3: 验证（三跑）: ① `python tools/run-checks.py --single org.swelement.ui.AstButton --json` → stdout 合法 JSON、status PASS、exit 0；② `--single org.swelement.ui.NoSuchClass` → exit 2 + 提示；③ `--limit 3 --json` → 3 元素数组
- [ ] Step 4: Commit `feat(tools): run-checks.py 增 --single 秒级单项回路与 --json 结构化输出`

### Task 2: UiVerifyTool——单组件自检子进程化、结构化回喂（R5-1，验证 H4）

**Files:** Create `src/org/swelement/agent/UiVerifyTool.java`（default 约 150 行，完整代码如下）

**Interfaces:**
- Consumes: `MiniJson.write`；`docs/generated/components.json`（可选读取 hint）
- Produces: `java -cp out org.swelement.agent.UiVerifyTool <FQCN>` → stdout 一行 JSON `{ok, fqcn, exitCode, durationMs, failures[], hint}`；`static void selfCheck()`

```java
package org.swelement.agent;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.swelement.framework.util.MiniJson;

/** UiVerifyTool——子进程执行单组件 selfCheck 并返回结构化结果（D3/D10）。
 *  用法：java -cp out org.swelement.agent.UiVerifyTool <FQCN>
 *  输出：单行 JSON {ok, fqcn, exitCode, durationMs, failures[], hint}（failures 为输出中含
 *  Exception/AssertionError/FAILED 的行，前 20 条；hint 为 components.json 里的文档页路径）。 */
public final class UiVerifyTool {
    private static final long TIMEOUT_MS = 120_000L;

    public static void main(String[] args) throws Exception {
        if (args.length < 1) { System.err.println("usage: UiVerifyTool <FQCN>"); System.exit(2); }
        System.out.println(MiniJson.write(verify(args[0])));
    }

    public static Map<String, Object> verify(String fqcn) {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("fqcn", fqcn);
        long t0 = System.currentTimeMillis();
        try {
            ProcessBuilder pb = new ProcessBuilder("java", "-ea", "-cp", "out", fqcn);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            List<String> failures = new ArrayList<String>();
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while ((line = in.readLine()) != null) {
                if (line.contains("Exception") || line.contains("AssertionError")
                        || line.contains("FAILED")) {
                    if (failures.size() < 20) failures.add(line.trim());
                }
            }
            if (!p.waitFor(TIMEOUT_MS - (System.currentTimeMillis() - t0), java.util.concurrent.TimeUnit.MILLISECONDS)) {
                p.destroyForcibly();
                r.put("ok", false); r.put("error", "TIMEOUT");
                return r;
            }
            r.put("exitCode", p.exitValue());
            r.put("ok", p.exitValue() == 0);
            r.put("failures", failures);
        } catch (Exception e) {
            r.put("ok", false); r.put("error", "LAUNCH_FAILED: " + e);
        }
        r.put("durationMs", System.currentTimeMillis() - t0);
        r.put("hint", docHint(fqcn));
        return r;
    }

    /** 从 components.json 找该组件的文档页路径（找不到返回 null，不抛）。 */
    private static String docHint(String fqcn) {
        try {
            Object o = MiniJson.parse(new String(java.nio.file.Files.readAllBytes(
                    new File("docs/generated/components.json").toPath()), StandardCharsets.UTF_8));
            Object comp = ((Map<?, ?>) o).get("components");
            Object e = comp instanceof Map ? ((Map<?, ?>) comp).get(fqcn) : null;
            if (e instanceof Map) { Object d = ((Map<?, ?>) e).get("doc"); return d == null ? null : d.toString(); }
        } catch (Exception ignore) { /* hint 可选 */ }
        return null;
    }

    static void selfCheck() {
        Map<String, Object> green = verify("org.swelement.ui.AstButton");
        assert Boolean.TRUE.equals(green.get("ok")) : "AstButton selfCheck 应当绿: " + green;
        assert green.get("hint") != null : "hint 应解析出文档页";
        Map<String, Object> red = verify("org.swelement.ui.NoSuchClassForSure");
        assert Boolean.FALSE.equals(red.get("ok")) : "不存在类应当红: " + red;
        assert Integer.valueOf(1).equals(red.get("exitCode")) || red.get("exitCode") != null;
        System.out.println("UiVerifyTool selfCheck OK");
    }

    public static void main0(String[] a) { } // （占位防重名，实现时删去）
}
```
（实现时注意：上面 main0 是笔误占位，删掉；selfCheck 供 `-ea` 断言，main 供直跑。）

- [ ] Step 1: 写入文件（去掉 main0 占位）；编译 `javac -encoding UTF-8 -cp out -d out src/org/swelement/agent/UiVerifyTool.java`
- [ ] Step 2: 验证 ① `java -cp out org.swelement.agent.UiVerifyTool org.swelement.ui.AstButton` → ok:true 且 hint 非空；② 坏 FQCN → ok:false 结构化（**H4 落地**：确认 failures 行含可回喂的断言消息——用 `java -ea -cp out org.swelement.ui.AstTable` 之类真实绿项再取一个已知红项观察消息质量，结论写报告）
- [ ] Step 3: `java -ea -cp out org.swelement.agent.UiVerifyTool --selfcheck`（main 里识别该参数调 selfCheck）→ OK
- [ ] Step 4: Commit `feat(agent): UiVerifyTool——单组件自检子进程化、结构化结果可回喂`

### Task 3: UiRenderTool——L1 反射渲染 + 结构化快照 + 白名单（R5-2）

**Files:** Create `src/org/swelement/agent/UiRenderTool.java`（约 200 行，核心代码如下；deepLayout 参照 `tools/VisualBaselineCheck.java` 同名实现思路：setSize 后递归 doLayout）

**Interfaces:**
- Consumes: `ChartExportUtil.writePNG(JComponent, File, scale, Color)`（EDT）；`ThemeManager.ensureDefaultTheme()/setCurrent(String)`；`MiniJson`
- Produces: `java -cp out org.swelement.agent.UiRenderTool <FQCN|目录短名> [--w 360] [--h 200] [--theme light|dark] [--scale 1] [--out <已存在目录>]` → 输出目录下 `<SimpleName>.png` + `<SimpleName>.snapshot.json`；stdout 一行 `{ok, png, snapshot, nodeCount|error}`

```java
package org.swelement.agent;

import java.awt.Color; import java.awt.GraphicsEnvironment; import java.io.File;
import java.util.LinkedHashMap; import java.util.Map;
import javax.swing.JComponent; import javax.swing.SwingUtilities;

import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.util.ChartExportUtil;
import org.swelement.framework.util.MiniJson;

/** UiRenderTool——L1 反射零参工厂离屏渲染 + 组件树结构化快照（D4/D8/D11）。
 *  白名单：输出目录 = --out（必须已存在）否则 java.io.tmpdir；永不写仓库路径。
 *  headless：构造/渲染期 catch HeadlessException → {ok:false, error:"HEADLESS_UNSUPPORTED"}。 */
public final class UiRenderTool {
    public static void main(String[] args) throws Exception {
        if (args.length < 1 || "--selfcheck".equals(args[0])) {
            if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
            System.err.println("usage: UiRenderTool <FQCN|短名> [--w N] [--h N] [--theme light|dark] [--scale N] [--out dir]");
            System.exit(2);
        }
        System.out.println(MiniJson.write(render(args)));
    }

    public static Map<String, Object> render(String[] args) throws Exception {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        String target = args[0];
        int w = intArg(args, "--w", 360), h = intArg(args, "--h", 200), scale = intArg(args, "--scale", 1);
        String theme = strArg(args, "--theme", null);
        File outDir = outDir(args);
        r.put("outDir", outDir.getAbsolutePath());
        try {
            if (theme != null) { ThemeManager.ensureDefaultTheme(); ThemeManager.setCurrent(theme); }
            final JComponent c = (JComponent) Class.forName(resolve(target)).newInstance();
            final File png = new File(outDir, c.getClass().getSimpleName() + ".png");
            final File snap = new File(outDir, c.getClass().getSimpleName() + ".snapshot.json");
            final int[] nodeCount = new int[1];
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                deepLayout(c, w, h);
                try { ChartExportUtil.writePNG(c, png, scale, Color.WHITE); } catch (Exception e) { throw new RuntimeException(e); }
                nodeCount[0] = writeSnapshot(c, snap);
            }});
            r.put("ok", true); r.put("png", png.getAbsolutePath());
            r.put("snapshot", snap.getAbsolutePath()); r.put("nodeCount", nodeCount[0]);
        } catch (java.awt.HeadlessException he) {
            r.put("ok", false); r.put("error", "HEADLESS_UNSUPPORTED");
        } catch (Exception e) {
            r.put("ok", false); r.put("error", "RENDER_FAILED: " + e);
        }
        return r;
    }

    /** FQCN 直用；短名（如 button/crudpage）查 components.json 的 name/fqcn 映射。 */
    static String resolve(String target) throws Exception {
        if (target.indexOf('.') >= 0) return target;
        Object o = MiniJson.parse(new String(java.nio.file.Files.readAllBytes(
                new File("docs/generated/components.json").toPath()), "UTF-8"));
        for (Object e : ((Map<?, ?>) ((Map<?, ?>) o).get("components")).values()) {
            Map<?, ?> m = (Map<?, ?>) e;
            if (target.equalsIgnoreCase(String.valueOf(m.get("name")))) return String.valueOf(m.get("fqcn"));
        }
        throw new IllegalArgumentException("catalog 里找不到短名: " + target);
    }

    /** 递归布局：未设尺寸的容器用 preferredSize，自顶向下 doLayout（思路同 VisualBaselineCheck.deepLayout）。 */
    static void deepLayout(JComponent c, int w, int h) {
        c.setSize(w, h);
        if (c.getLayout() != null) c.doLayout();
        for (int i = 0; i < c.getComponentCount(); i++) {
            java.awt.Component ch = c.getComponent(i);
            if (ch instanceof JComponent) deepLayout((JComponent) ch, ch.getWidth(), ch.getHeight());
        }
    }

    /** DFS 快照：path/cls/name/text/bounds/enabled/visible/children（text 仅对按钮/文本类尽力提取）。 */
    static int writeSnapshot(JComponent c, File f) {
        Map<String, Object> root = node(c, "");
        int[] n = new int[1];
        children(c, root, "", n);
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("schemaVersion", 1); out.put("count", n[0] + 1); out.put("root", root);
        try { java.nio.file.Files.write(f.toPath(), (MiniJson.write(out) + "\n").getBytes("UTF-8")); } catch (Exception ignore) {}
        return n[0] + 1;
    }
    private static void children(JComponent c, Map<String, Object> parent, String path, int[] n) {
        for (int i = 0; i < c.getComponentCount(); i++) {
            if (!(c.getComponent(i) instanceof JComponent)) continue;
            JComponent ch = (JComponent) c.getComponent(i);
            String p = path + "/" + i; n[0]++;
            Map<String, Object> m = node(ch, p);
            parent.put("c" + i, m); children(ch, m, p, n);
        }
    }
    private static Map<String, Object> node(JComponent c, String path) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("path", path); m.put("cls", c.getClass().getName());
        String nm = c.getAccessibleContext() != null ? c.getAccessibleContext().getAccessibleName() : null;
        m.put("name", nm != null ? nm : c.getName());
        m.put("text", textOf(c));
        m.put("bounds", new int[] {c.getX(), c.getY(), c.getWidth(), c.getHeight()});
        m.put("enabled", c.isEnabled()); m.put("visible", c.isVisible());
        return m;
    }
    private static String textOf(javax.swing.JComponent c) {
        if (c instanceof javax.swing.AbstractButton) return ((javax.swing.AbstractButton) c).getText();
        if (c instanceof javax.swing.text.JTextComponent) return ((javax.swing.text.JTextComponent) c).getText();
        if (c instanceof javax.swing.JLabel) return ((javax.swing.JLabel) c).getText();
        return null;
    }

    static File outDir(String[] args) {
        String p = strArg(args, "--out", null);
        if (p != null) { File f = new File(p); if (!f.isDirectory()) throw new IllegalArgumentException("--out 必须是已存在目录: " + p); return f; }
        return new File(System.getProperty("java.io.tmpdir"));
    }
    static int intArg(String[] a, String k, int dflt) { String v = strArg(a, k, null); return v == null ? dflt : Integer.parseInt(v); }
    static String strArg(String[] a, String k, String dflt) { for (int i = 1; i < a.length - 1; i++) if (k.equals(a[i])) return a[i + 1]; return dflt; }

    static void selfCheck() {
        try {
            Map<String, Object> r = render(new String[] { "org.swelement.ui.AstButton", "--theme", "light" });
            if (GraphicsEnvironment.isHeadless()) {
                assert Boolean.FALSE.equals(r.get("ok")) && "HEADLESS_UNSUPPORTED".equals(r.get("error")) : r;
            } else {
                assert Boolean.TRUE.equals(r.get("ok")) : r;
                assert new File(String.valueOf(r.get("png"))).length() > 0 : "PNG 应非空";
                assert ((Integer) r.get("nodeCount")).intValue() >= 1 : "快照至少含根节点";
            }
            File bad = new File("docs/definitely-not-a-dir");
            boolean threw = false;
            try { outDir(new String[] { "x", "--out", bad.getPath() }); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "--out 不存在目录必须拒绝";
            System.out.println("UiRenderTool selfCheck OK");
        } catch (Exception e) { throw new RuntimeException(e); }
    }
}
```

- [ ] Step 1: 写入并编译；验证 ① `java -cp out org.swelement.agent.UiRenderTool org.swelement.composite.AstCrudPage --w 800 --h 600` → ok:true、tmpdir 下 PNG 非空 + snapshot.json 可被 `MiniJson.parse` 解析且 count>1；② 短名 `button` → 等价 FQCN 渲染；③ `--out docs` → 拒绝（仓库路径已存在也会被渲染进仓库？**注意**：`docs` 目录存在会被接受——补一条白名单规则：拒绝仓库根判定——用 `new File("run-checks.bat").exists()` 判定当前在仓库内，若 --out 位于仓库内则拒绝，写入代码与 selfCheck 断言）
- [ ] Step 2: headless 验证：`java -Djava.awt.headless=true -cp out org.swelement.agent.UiRenderTool org.swelement.ui.AstButton` → `{ok:false,error:"HEADLESS_UNSUPPORTED"}`（H5 结论落地）
- [ ] Step 3: `--selfcheck` 绿；Commit `feat(agent): UiRenderTool——L1 反射渲染+组件树快照+输出白名单`

### Task 4: CatalogTool + ThemeTool（R5-3）

**Files:** Create `src/org/swelement/agent/CatalogTool.java`（~80 行）、`src/org/swelement/agent/ThemeTool.java`（~90 行）

**Interfaces:**
- CatalogTool: `--list [--layer ui|composite]`（每行 `name fqcn layer doc`）、`--show <短名|FQCN>`（输出该组件完整条目 JSON）；数据源 components.json（MiniJson.parse，**count 是 Double 要转 int**）
- ThemeTool: `--tokens light|dark`（输出 ThemeTokenExporter.toJson(new ElementLightTheme()/ElementDarkTheme())）、`--contrast <#fg> <#bg>`（输出 `{ratio, aa:bool}`；ratio 用 `ElementTheme` 公共 luminance/对比度算法——先 grep 其 public static 签名，若无现成 ratio 函数则用 luminance 按 WCAG 公式组合，≤10 行）
- 两者各带 selfCheck（CatalogTool：parse 成功、count>100、AstButton 在；ThemeTool：黑白 ratio≈21±1、AA 判定正确）

- [ ] Step 1-3: 写入、编译、验证三条 CLI 路径 + selfCheck 各一
- [ ] Step 4: Commit `feat(agent): CatalogTool 与 ThemeTool——目录查询与主题/对比度预检`

### Task 5: ShowcaseRegistry 抽取 + UiRenderTool L3（R6，完成 H1 对账）

**Files:** Create `src/org/swelement/demo/ShowcaseRegistry.java`；Modify `src/org/swelement/demo/ComponentShowcase.java`（REGISTRY/ENTRY_CATEGORY/Entry/allEntries/findEntry 迁出，reg() 改委托）；Modify `src/org/swelement/agent/UiRenderTool.java`（加 `--example <name>` 走 ShowcaseRegistry 工厂）

**Interfaces:**
- ShowcaseRegistry：`public static final class ExampleEntry {public final String category,name,displayName,keywords,codeSample; public final java.util.function.Supplier<JComponent> factory;}` + `public static void reg(...)`（原私有签名公开化）+ `public static List<ExampleEntry> all()` + `public static ExampleEntry byName(String)`（未找到返回 null）
- ComponentShowcase：reg/cat/Entry 的引用全部改为 ShowcaseRegistry（内部可保留同名薄别名方法，调用点不动，**diff 最小化**）
- UiRenderTool：`--example <name>` 分支 → `ShowcaseRegistry.byName(name)`，null → `{ok:false,error:"EXAMPLE_NOT_FOUND",hint:"java -cp out org.swelement.demo.ComponentShowcase 查看全部"}`；非 null → EDT 取 factory.get() 走同一渲染/快照路径
- **H1 对账**（写入报告）：ShowcaseRegistry.all() 的 name 集合 vs components.json 的 name 集合——列出双方差集并给出定性（组件多示例/非组件页/真缺口）

- [ ] Step 1: 抽取（行为不变）；`javac` 全量编译 + `java -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck` 绿
- [ ] Step 2: 门禁等价：run-checks.bat 中 [173] ShowcaseSections 矩阵项单独跑绿（从 bat 中 grep 原命令执行）+ SampleCodeCheck 绿（build.bat 段或 bat 内对应项）
- [ ] Step 3: UiRenderTool `--example` 分支 + 验证（`--example button` 渲染 ok；`--example nosuch` → 结构化红）
- [ ] Step 4: H1 对账表；Commit `refactor(demo): ShowcaseRegistry 抽取（示例工厂可复用）+ UiRenderTool L3 --example`

### Task 6: 四个 docGap 文档页 + KNOWN_DOC_GAPS 清空（遗留①）+ 遗留小件（遗留②③④⑤ + run-visual 修复）

**Files:**
- Create `docs/components/autocomplete.md`、`circularprogress.md`、`searchinput.md`、`segmented.md`（模板同 `docs/components/button.md`：中英标题/一句话简介/基本用法 java 块[**必须真编译，DocSnippetCheck 会扫**]/属性表/自检命令行；内容按各组件源码公共 API 如实写，无截图可暂缺）
- Modify `tools/CatalogGen.java`（KNOWN_DOC_GAPS 清空；selfCheck 中 docGap 存在性断言改为**不存在性**断言）
- Modify `run-checks.bat`（[209][210] 的 javac 行补 ` || set /a FAILED+=1`）；`all-gates.bat` 头部中文 rem 改英文；`.gitignore` 补 `bin/`、`build/`；`run-visual.bat` 中文注释误切修复（定位被 GBK 误切的行改英文/调整结构）；`docs/framework/api-checklist.md` 对账（与 components.json 实际清单核对，补缺删过时）

- [ ] Step 1: 四页写入 → `java -cp out DocSnippetCheck .` 绿（示例编译过）
- [ ] Step 2: CatalogGen 改动 → `java -cp out CatalogGen` 重新生成（docGap 字段消失、count 不变 121）→ `--verify` 与 `--selfcheck` 绿（注意 selfCheck 断言方向已改）
- [ ] Step 3: 遗留小件逐项（bat 两处、.gitignore、run-visual、api-checklist）；run-visual 本机验证：`cmd //c run-visual.bat` 跑到基线比对结束（18 项 PASS 或容差内，修复前是 compile failed——**修复证据必须贴前后对比**）
- [ ] Step 4: Commit（建议 3 个：`docs(components): 补齐 4 个 docGap 组件文档页`+`fix(tools): CatalogGen 清空 KNOWN_DOC_GAPS（四覆盖恢复严格）`+`chore(gates): 遗留小件——javac 计数/all-gates 注释/ignore/run-visual 误切/api-checklist 对账`）

### Task 7: 门禁挂载 + 阶段收尾

**Files:** Modify `run-checks.bat`（追加 4 项：agent 四类各一——每项先 `javac` 编译该类再 `java -ea -cp out <类> --selfcheck`，格式照 [90]/[209] 现有模式）；`CHANGELOG.md`、`progress.md`

- [ ] Step 1: bat 追加 4 项（TOTAL 210→214），全量 `cmd //c run-checks.bat` 绿
- [ ] Step 2: `cmd //c all-gates.bat` 三段全绿（build 会全量编译 src 含 agent 包）
- [ ] Step 3: CHANGELOG [未发布] 登记（UiVerifyTool/UiRenderTool/CatalogTool/ThemeTool/--single/--json/ShowcaseRegistry/四页/遗留清偿）；progress.md 批次段（含门禁证据与哈希）
- [ ] Step 4: Commit `docs(changelog): Agent-Ready Phase 2 登记（all-gates 214 项全绿）`（合并动作留给收尾流程，同 Phase 1 Ruling 4）

## Self-Review 记录

- **Spec 覆盖**：R4=T1、R5=T2/T3/T4、R6=T5、遗留①②③④⑤+H2 发现=T6、门禁与登记=T7；spike H4=T2 Step2、H1=T5 Step4、H5=T3 Step2、H2=T6 Step3。
- **接口一致性**：UiRenderTool.resolve 与 CatalogTool 共用 components.json 的 name/fqcn 字段；ShowcaseRegistry.byName 是 UiRenderTool --example 的唯一依赖；--single/--json 命名与 master plan R4 一致。
- **占位符**：ThemeTool 对比度算法给了"先 grep 再组合"的确定路径（≤10 行 WCAG 公式，非 TBD）；deepLayout 指名参照 VisualBaselineCheck 同名实现。
- **已知张力**：UiRenderTool 代码含仓库内路径拒绝规则的补充（Task 3 Step 1 ③），实现者须落实到代码而不只是说明。
