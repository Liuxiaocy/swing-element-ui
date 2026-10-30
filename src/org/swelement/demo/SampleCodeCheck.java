package org.swelement.demo;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URI;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * 示例代码签名校验（demo 收敛 T3，spec §5.2 防漂移门禁）——两级校验：
 * <ol>
 *   <li>名称级：代码中出现的 {@code Ast\w+} 类型名必须在编译产物（out/）的
 *       {@code org.swelement.ui} 包真实存在（Class.forName）；代码中 {@code \.(\w+)\(} 形式提及的
 *       方法名必须存在于被引用 Ast* 类型的公开方法集（含继承，忽略 java.lang.Object 继承方法）；
 *       接收者类型不做静态绑定，取全部被引用类型公开方法的并集判定；嵌套类型引用
 *       （如 {@code AstSelect.Option(} / {@code AstDialog.ResultCallback}）按 getDeclaredClasses 判定。</li>
 *   <li>编译级（跟进项已交付）：javax.tools 系统编译器把每段 codeSample <b>全文</b>（含
 *       {@code // sample: skip} 标记行——编译无法跳行）合成为
 *       {@code public class SampleProbe<N> { void probe(java.awt.Window owner) { … } }}
 *       一次性真实编译；诊断行号减去 preamble 行数映射回样本内行号，逐错误列明
 *       样本名 + 行号 + 错误行文本。参数个数/顺序错误自此由编译器把关。
 *       合成探针 imports：org.swelement.ui / org.swelement.core.theme / javax.swing / java.awt /
 *       java.time（skip 行的 LocalDate 必须可解析）。</li>
 * </ol>
 * 行级豁免：行内含 {@code // sample: skip} 的行跳过名称级 1/2（用于片段中组件之外的标准库调用）；
 * 编译级全文编译，不跳行。
 * <p><b>误报面（仅名称级，按需 skip）</b>：名称级为「字面正则 + 并集」而非编译级分析——字符串字面量或
 * 注释内出现的 {@code .xxx(} 形态、以及与 java.lang.Object 方法重名的调用（toString/equals 等，
 * 本就从并集剔除）会被当作方法提及；遇到此类行在行尾加 {@code // sample: skip} 即可豁免。
 * 任一失败（名称级或编译级）列明细并 exit 1；全绿打印 OK。挂载于 build.bat（DocSnippetCheck 之后）。
 *
 * <p>用法：{@code java -cp out org.swelement.demo.SampleCodeCheck}（无需 -ea）。
 * 运行环境无系统编译器（JRE）时明确报错并 exit 1。

 * <p>漏报面：参数顺序/个数漏报已由编译级校验消除（DIALOG 样本参数顺序错误曾从名称级校验漏过）；
 * 名称级校验保留用于类型漂移的友好提示（正则并集报错更可读），构造器签名由编译级真实校验。
*/
public class SampleCodeCheck {

    /** Ast* 类型名字面量。 */
    private static final Pattern TYPE = Pattern.compile("Ast\\w+");

    /** 形如 .method( 的方法提及。 */
    private static final Pattern CALL = Pattern.compile("\\.(\\w+)\\(");

    /** 构造表达式（new FQN(...)）：构造器签名由 ① 类型存在性兜底，不参与 ② 方法并集判定。 */
    private static final Pattern NEW_EXPR = Pattern.compile("\\bnew\\s+[A-Za-z_$][\\w.$]*");

    /** 行级豁免标记。 */
    static final String SKIP_MARK = "// sample: skip";

    /** 组件包（示例代码只用 ui 包公开组件）。 */
    static final String UI_PACKAGE = "org.swelement.ui.";

    /**
     * 合成探针 preamble 行数（诊断行号 − 此值 = 样本内 1-based 行号）：
     * 4 个 ruled imports + java.time.* + 空行 + 类/方法声明单行。
     */
    private static final int PREAMBLE_LINES = 7;

    /** 合成探针 imports（① ruled 四包；java.time 为 skip 行 LocalDate 必需）。 */
    private static final String[] PROBE_IMPORTS = {
            "import org.swelement.ui.*;",
            "import org.swelement.core.theme.*;",
            "import javax.swing.*;",
            "import java.awt.*;",
            "import java.time.*;",
    };

    /** 待编译探针：样本名 + 样本全文（编译级全文校验，skip 标记不生效）。 */
    private static final class Probe {
        final String name;
        final String code;
        Probe(String name, String code) { this.name = name; this.code = code; }
    }

    /** CharSequence 内存源文件（免落盘）。 */
    private static final class CharSequenceSource extends SimpleJavaFileObject {
        private final String content;
        CharSequenceSource(String className, String content) {
            super(URI.create("string:///" + className + ".java"), Kind.SOURCE);
            this.content = content;
        }
        @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) { return content; }
    }

    private SampleCodeCheck() { }

    public static void main(String[] args) {
        List<String> errors = new ArrayList<String>();
        List<Probe> probes = new ArrayList<Probe>();
        int samples = 0;
        int skippedLines = 0;
        int typeHits = 0;
        // 经 ComponentShowcase 访问（类装载 static 块构建注册表）；Entry 类型已外移 ShowcaseRegistry
        for (ShowcaseRegistry.ExampleEntry e : ComponentShowcase.allEntries()) {
            String code = e.codeSample;
            if (code == null || code.isEmpty()) continue;
            samples++;
            probes.add(new Probe(e.name, code));
            List<String> lines = Arrays.asList(code.split("\n", -1));

            // ---- ① 收集 Ast* 类型名（豁免行除外）并解析公开方法集 ----
            Set<String> typeNames = new LinkedHashSet<String>();
            for (String line : lines) {
                if (line.contains(SKIP_MARK)) { skippedLines++; continue; }
                Matcher m = TYPE.matcher(line);
                while (m.find()) typeNames.add(m.group());
            }
            Set<String> methodUnion = new HashSet<String>();
            Set<String> nestedUnion = new HashSet<String>();
            for (String tn : typeNames) {
                Class<?> c;
                try {
                    c = Class.forName(UI_PACKAGE + tn);
                } catch (Throwable ex) {
                    errors.add("[" + e.name + "] 类型不存在: org.swelement.ui." + tn
                            + "（示例代码引用了不存在的组件类）");
                    continue;
                }
                typeHits++;
                Set<String> names = new HashSet<String>();
                for (Method m : c.getMethods()) names.add(m.getName());
                for (Method om : Object.class.getMethods()) names.remove(om.getName());
                methodUnion.addAll(names);
                for (Class<?> nested : c.getDeclaredClasses()) {
                    String simple = nested.getName();
                    simple = simple.substring(simple.lastIndexOf('.') + 1);
                    int dollar = simple.indexOf('$');
                    if (dollar >= 0) simple = simple.substring(dollar + 1);
                    nestedUnion.add(simple);
                }
            }

            // ---- ② 方法提及必须落在公开方法/嵌套类型并集内（构造表达式先剔除，
            //      避免 new java.awt.event.ActionListener( 之类误报为 .ActionListener( 调用）----
            for (String line : lines) {
                if (line.contains(SKIP_MARK)) continue;
                Matcher m = CALL.matcher(NEW_EXPR.matcher(line).replaceAll(""));
                while (m.find()) {
                    String name = m.group(1);
                    if (methodUnion.contains(name) || nestedUnion.contains(name)) continue;
                    errors.add("[" + e.name + "] 方法 ." + name + "( 不在任何被引用 Ast* 类型"
                            + "（" + typeNames + "）的公开方法/嵌套类型中——示例代码与组件 API 漂移");
                }
            }
        }

        // 名称级失败即刻红（既有行为）；编译级在名称级全绿后接力。
        if (!errors.isEmpty()) fail(errors);

        // ---- ③ 编译级：每段 codeSample 全文合成 SampleProbe<N> 真实编译（跟进项）----
        int compiled = compileProbes(probes, errors);
        if (!errors.isEmpty()) fail(errors);

        System.out.println("SampleCodeCheck OK — " + samples + " 个示例片段、"
                + typeHits + " 个 Ast* 类型签名校验通过（豁免行 " + skippedLines + "）、"
                + compiled + " 段样本编译校验通过");
    }

    /** 统一失败出口：列明细并 exit 1。 */
    private static void fail(List<String> errors) {
        System.err.println("SampleCodeCheck FAILED — " + errors.size() + " 处漂移：");
        for (String err : errors) System.err.println("  " + err);
        System.exit(1);
    }

    /**
     * 编译级校验：全部探针合成源文件后一次性真实编译（隔离诊断靠类名 {@code SampleProbe<N>} 序号）。
     * 返回编译单元数；错误（含样本名+样本内行号+行文本）追加进 errors。
     * 运行环境无系统编译器（JRE）时明确报错并 exit 1。
     */
    private static int compileProbes(List<Probe> probes, List<String> errors) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            System.err.println("SampleCodeCheck FAILED — 运行环境无系统编译器（JRE？），编译校验不可用");
            System.exit(1);
        }

        // 合成源文件：preamble（imports + 空行 + 类/方法声明单行）+ 样本全文 + 收尾
        List<JavaFileObject> units = new ArrayList<JavaFileObject>();
        Map<String, Probe> byClass = new LinkedHashMap<String, Probe>();
        for (int i = 0; i < probes.size(); i++) {
            Probe p = probes.get(i);
            String className = "SampleProbe" + (i + 1);
            StringBuilder src = new StringBuilder();
            for (String imp : PROBE_IMPORTS) src.append(imp).append('\n');
            src.append('\n');
            src.append("public class ").append(className)
               .append(" { void probe(java.awt.Window owner) {\n");
            src.append(p.code);
            if (!p.code.endsWith("\n")) src.append('\n');
            src.append("} }\n");
            units.add(new CharSequenceSource(className, src.toString()));
            byClass.put(className, p);
        }

        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<JavaFileObject>();
        StandardJavaFileManager fm = compiler.getStandardFileManager(diagnostics, null, null);
        File tmpOut = null;
        try {
            tmpOut = Files.createTempDirectory("sampleprobe").toFile();   // .class 产物落临时目录，不污染 out/
            JavaCompiler.CompilationTask task = compiler.getTask(null, fm, diagnostics,
                    Arrays.asList("-classpath", System.getProperty("java.class.path"),
                                  "-d", tmpOut.getAbsolutePath()),
                    null, units);
            task.call();
        } catch (Exception ex) {
            errors.add("[编译门禁] 编译任务执行异常: " + ex);
            return units.size();
        } finally {
            deleteRecursively(tmpOut);
        }

        // 诊断映射回样本：行号 − preamble 行数 = 样本内 1-based 行号
        for (Diagnostic<? extends JavaFileObject> d : diagnostics.getDiagnostics()) {
            if (d.getKind() != Diagnostic.Kind.ERROR) continue;
            Probe p = null;
            if (d.getSource() != null) {
                String path = d.getSource().getName();               // e.g. /SampleProbe3.java（URI path 形态不定，取尾段）
                int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
                p = byClass.get(path.substring(slash + 1).replace(".java", ""));
            }
            String sampleName = p != null ? p.name : "(未知样本)";
            long sampleLine = d.getLineNumber() - PREAMBLE_LINES;
            String lineText = "";
            if (p != null) {
                List<String> lines = Arrays.asList(p.code.split("\n", -1));
                if (sampleLine >= 1 && sampleLine <= lines.size()) lineText = lines.get((int) sampleLine - 1);
            }
            String where = sampleLine >= 1 ? "行" + sampleLine : "preamble 行" + d.getLineNumber();
            errors.add("[" + sampleName + "] 编译失败 " + where + ": " + d.getMessage(null)
                    + (lineText.isEmpty() ? "" : " ｜ 行文本: " + lineText.trim()));
        }
        return units.size();
    }

    /** best-effort 递归删除（探针临时输出目录）。 */
    private static void deleteRecursively(File f) {
        if (f == null) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteRecursively(k);
        f.delete();
    }
}
