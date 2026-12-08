import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 控制台直写门禁（开发规范 §10）：产品代码只经 AstLog 输出日志。
 *
 * <p>扫描 src/org/swelement 下（demo、agent 包不进产品 jar，跳过）的每个 .java：
 * 第一个顶层 {@code void selfCheck(} 或 {@code void main(} 之前的代码是产品代码（嵌套类型里重写的
 * {@code selfCheck()} 的方法体除外），其中不得出现 {@code System.err}、{@code System.out}，
 * 也不得出现不带参数的 {@code printStackTrace()}（它直写 System.err）。注释和字符串字面量不算。
 * 自检代码里截获 System.err 做断言、往控制台打诊断，是允许的。分界的认定规则见 {@link SourceScan#productCodeCut}。</p>
 *
 * <p>唯一的豁免是 AstLog 的默认输出端：{@code AstLog.java} 里内部类 {@code StderrSink} 的类体，
 * 它就是往 System.err 写的那一处。这个声明找不到了（改名、挪位置），这里报「豁免点失效」，不让豁免落空。</p>
 *
 * <p>每次运行先过一遍内置用例（{@link #selftest}），再扫真树：分界规则和豁免点被改坏时，门禁自己先红。</p>
 *
 * <p>已知盲区：测试入口之后才定义的类型和方法不在扫描范围内（例如 {@code PrintUtil} 的打印预览面板，
 * 排在它的 {@code selfCheck()} 之后），靠评审把关。</p>
 *
 * <p>用法：java -cp out LogDirectWriteCheck [项目根目录]。退出码：0 通过；1 存在违规或内置用例失败；2 环境错误。</p>
 */
public class LogDirectWriteCheck {

    private static final Pattern DIRECT = Pattern.compile(
            "\\bSystem\\s*\\.\\s*(err|out)\\b|\\.\\s*printStackTrace\\s*\\(\\s*\\)");

    /** 全库唯一允许直写控制台的文件：AstLog 的默认输出端在它里面。 */
    private static final Path LOG_SINK_OWNER = Paths.get("org", "swelement", "core", "AstLog.java");

    private static final Pattern LOG_SINK_DECL =
            Pattern.compile("^\\s*private static final class StderrSink implements Sink \\{");

    public static void main(String[] args) throws IOException {
        selftest();
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        final Path src = root.resolve("src").resolve("org").resolve("swelement");
        if (!Files.isDirectory(src)) {
            System.err.println("ERROR: 未找到 src/org/swelement 目录（请在项目根目录运行）");
            System.exit(2);
        }
        final List<Path> files = new ArrayList<Path>();
        Files.walkFileTree(src, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                return dir.endsWith("demo") || dir.endsWith("agent")
                        ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.toString().endsWith(".java")) files.add(file);
                return FileVisitResult.CONTINUE;
            }
        });

        int violations = 0;
        for (Path f : files) {
            List<String> raw = Files.readAllLines(f, StandardCharsets.UTF_8);
            for (int i : directWrites(raw, f.endsWith(LOG_SINK_OWNER))) {
                violations++;
                if (i < 0) {
                    System.err.println("FAIL " + src.relativize(f) + " 豁免点失效：没找到 AstLog 默认输出端的类声明"
                            + " private static final class StderrSink implements Sink——它改名或挪了位置，要同步本门禁");
                } else {
                    System.err.println("FAIL " + src.relativize(f) + ":" + (i + 1)
                            + " 产品代码不得直接写控制台（开发规范 §10）：改用 AstLog，"
                            + "private static final AstLog.Logger LOG = AstLog.get(本类.class);: " + raw.get(i).trim());
                }
            }
        }

        if (violations > 0) {
            System.err.println("LogDirectWriteCheck: FAILED, " + violations + " 处违规");
            System.exit(1);
        }
        System.out.println("LogDirectWriteCheck OK");
    }

    /**
     * 一个文件里的违规行下标（升序）。{@code sinkOwner} 为 true 时豁免 AstLog 默认输出端的类体，
     * 豁免点找不到时结果末尾带一个 -1。
     */
    static List<Integer> directWrites(List<String> raw, boolean sinkOwner) {
        List<String> lines = SourceScan.strip(raw, false);
        int cut = SourceScan.productCodeCut(lines);
        List<int[]> testBodies = SourceScan.nestedTestBodies(lines);
        int[] exempt = sinkOwner ? sinkBody(lines) : null;      // 默认输出端的类体范围（行下标，含头不含尾）
        List<Integer> out = new ArrayList<Integer>();
        for (int i = 0; i < cut; i++) {
            if (exempt != null && i >= exempt[0] && i < exempt[1]) {
                continue;
            }
            if (SourceScan.covers(testBodies, i)) {
                continue;       // 嵌套类型里 selfCheck 的方法体是测试代码
            }
            if (DIRECT.matcher(lines.get(i)).find()) {
                out.add(i);
            }
        }
        if (sinkOwner && exempt == null) {
            out.add(-1);
        }
        return out;
    }

    /** AstLog 默认输出端的类体范围（行下标，含头不含尾）；找不到类声明时返回 null。 */
    static int[] sinkBody(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            if (LOG_SINK_DECL.matcher(lines.get(i)).find()) {
                for (int j = i + 1; j < lines.size(); j++) {
                    if (lines.get(j).trim().equals("}")
                            && SourceScan.indentOf(lines.get(j)) == SourceScan.indentOf(lines.get(i))) {
                        return new int[] {i + 1, j};
                    }
                }
            }
        }
        return null;
    }

    /**
     * 内置用例，源码放在内存里（不依赖真树）：干净文件、五种写法、嵌套类型里的 selfCheck、空方法体的三种写法
     * （同一行写完、分两行、左花括号写在签名的下一行）、Tab 缩进、豁免点的两个方向。任何一条与期望不符，
     * 退出码 1。
     */
    static void selftest() {
        int failed = 0;
        failed += expect("干净文件：AstLog、注释和字面量里的提及、分界之后的写、一行写完的空方法体", Arrays.asList(
                "package org.swelement.sample;",
                "import org.swelement.core.AstLog;",
                "/** Doc comment that mentions System.err and System.out: not code. */",
                "public class Clean {",
                "    private static final AstLog.Logger LOG = AstLog.get(Clean.class);",
                "    private static final String NOTE = \"literal System.err.println(\\\"x\\\") e.printStackTrace();\";",
                "",
                "    static final class Inner {",
                "        public void selfCheck() {}",
                "    }",
                "",
                "    public void run() {",
                "        // System.err.println(\"commented out\"); e.printStackTrace();",
                "        LOG.warn(\"via the facade\");",
                "    }",
                "",
                "    public static void selfCheck(String[] args) {",
                "        System.err.println(\"diagnostic from self-check code is fine\");",
                "        new RuntimeException(\"probe\").printStackTrace();",
                "        System.out.println(\"ok here too\");",
                "    }",
                "}"), false, new int[0]);
        failed += expect("五种写法各报一行，分界之后的不报", Arrays.asList(
                "package org.swelement.sample;",
                "public class Bad {",
                "    static final class Inner {",
                "        public void selfCheck() {}",
                "    }",
                "",
                "    void a() {",
                "        System.err.println(\"one\");",
                "    }",
                "    void b() {",
                "        System . out . println(\"two\");",
                "    }",
                "    void c() {",
                "        e.printStackTrace();",
                "    }",
                "    void d() {",
                "        ex.printStackTrace( System.err );",
                "    }",
                "    void e() {",
                "        java.io.PrintStream p = System.err;",
                "    }",
                "",
                "    public static void selfCheck(String[] args) {",
                "        System.err.println(\"after the boundary: not scanned\");",
                "    }",
                "}"), false, new int[] {7, 10, 13, 16, 19});
        failed += expect("嵌套类型里的 selfCheck 不是分界：它的方法体不报，它后面的产品代码照报", Arrays.asList(
                "public class Card extends AstDialog.Card {",
                "    static final class Inner {",
                "        public void selfCheck() {",
                "            System.err.println(\"diagnostic inside a nested selfCheck body\");",
                "            assert width > 0;",
                "        }",
                "        void confirm() {",
                "            System.err.println(\"product code after the nested selfCheck\");",
                "        }",
                "    }",
                "    static void selfCheck() {",
                "        System.out.println(\"after the boundary\");",
                "    }",
                "}"), false, new int[] {7});
        failed += expect("顶层的空方法体（同一行写完）不算分界", Arrays.asList(
                "public class One {",
                "    public void selfCheck() {}",
                "    void go() {",
                "        System.out.println(\"leak after an empty one-line selfCheck\");",
                "    }",
                "    public static void main(String[] args) {",
                "        System.err.println(\"ok here\");",
                "    }",
                "}"), false, new int[] {3});
        failed += expect("分两行写的空方法体不算分界", Arrays.asList(
                "public class Two {",
                "    public void selfCheck() {",
                "    }",
                "    void go() {",
                "        e.printStackTrace();",
                "    }",
                "    public static void main(String[] args) {",
                "        System.err.println(\"ok here\");",
                "    }",
                "}"), false, new int[] {4});
        failed += expect("豁免：AstLog 默认输出端类体里的不报，同类里豁免范围之外的照报", Arrays.asList(
                "package org.swelement.core;",
                "",
                "public final class AstLog {",
                "    interface Sink { void log(String line); }",
                "",
                "    static Charset targetCharset(Object probe) {",
                "        Charset cs = (Charset) probe;      // System.err is read by the caller",
                "        return cs;",
                "    }",
                "",
                "    private static void helper() {",
                "        System.err.println(\"leak outside the default sink\");",
                "    }",
                "",
                "    private static final class StderrSink implements Sink {",
                "        public void log(String line) {",
                "            java.io.PrintStream err = System.err;",
                "            err.println(line);",
                "        }",
                "    }",
                "}"), true, new int[] {11});
        failed += expect("豁免点失效：找不到 StderrSink 的类声明时报 -1，直写照报", Arrays.asList(
                "package org.swelement.core;",
                "",
                "public final class AstLog {",
                "    interface Sink { void log(String line); }",
                "",
                "    private static final class ConsoleSink implements Sink {",
                "        public void log(String line) {",
                "            System.err.println(line);",
                "        }",
                "    }",
                "}"), true, new int[] {7, -1});
        failed += expect("左花括号写在签名下一行的空方法体不算分界", Arrays.asList(
                "public class Three {",
                "    public void selfCheck()",
                "    {",
                "    }",
                "    void go() {",
                "        System.out.println(\"leak after an empty selfCheck whose brace is on the next line\");",
                "    }",
                "    public static void main(String[] args) {",
                "        System.err.println(\"ok here\");",
                "    }",
                "}"), false, new int[] {5});
        failed += expect("Tab 缩进：嵌套类型里的 selfCheck 仍不是分界，顶层的仍是", Arrays.asList(
                "public class Tabs {",
                "\tstatic final class Inner {",
                "\t\tpublic void selfCheck() {",
                "\t\t\tSystem.err.println(\"diagnostic inside a nested selfCheck body\");",
                "\t\t}",
                "\t\tvoid confirm() {",
                "\t\t\tSystem.err.println(\"product code after the nested selfCheck\");",
                "\t}",
                "\tstatic void selfCheck() {",
                "\t\tSystem.out.println(\"after the boundary\");",
                "\t}",
                "}"), false, new int[] {6});
        if (failed > 0) {
            System.err.println("LogDirectWriteCheck selftest FAILED, " + failed + " 条用例不符");
            System.exit(1);
        }
        System.out.println("LogDirectWriteCheck selftest OK (9 条)");
    }

    private static int expect(String name, List<String> raw, boolean sinkOwner, int[] want) {
        List<Integer> got = directWrites(raw, sinkOwner);
        List<Integer> expected = new ArrayList<Integer>();
        for (int w : want) {
            expected.add(w);
        }
        if (!got.equals(expected)) {
            System.err.println("LogDirectWriteCheck selftest FAILED: " + name + "; got " + got
                    + ", want " + Arrays.toString(want));
            return 1;
        }
        return 0;
    }
}
