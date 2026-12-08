import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 分层门禁（开发规范 §2.1），三条检查：
 *   1. 依赖方向：五个包的产品代码只能引用「可以引用」的那些包（含全限定名的内联引用；
 *      注释和字符串字面量不算引用）。产品代码指每个文件里第一个顶层 {@code selfCheck(} 或
 *      {@code main(} 声明之前的代码，嵌套类型里重写的 {@code selfCheck()} 的方法体除外
 *      （规则见 {@link SourceScan#productCodeCut}）。
 *      引用五个分层包之外的任何 {@code org.swelement.*} 顶层包（demo/agent 等）也算
 *      违规——demo/agent 不进产品 jar，产品代码引用它们运行期必然 NoClassDefFoundError。
 *      存量例外登记在 {@link #EXCEPTIONS}，不得再增加；例外消失后必须从清单删掉，
 *      否则这里报 stale。
 *   2. 场景后缀词表封闭：composite 包内 {@code Ast*.java} 类名必须以
 *      Page/Dialog/Bar/Board/View/Drawer/List/Card/Log 结尾（非 Ast 前缀的契约类型豁免）。
 *   3. 组合层零 {@code setAccessible(} 反射。
 *
 * <p>用法：java -cp out LayerBoundaryCheck [项目根目录]。退出码：0 通过；1 存在违规；2 环境错误。</p>
 */
public class LayerBoundaryCheck {

    /** 包 → 可以引用的包（开发规范 §2.1 的表；引用自己总是允许的）。 */
    private static final Map<String, Set<String>> ALLOWED = new HashMap<String, Set<String>>();

    /** 存量例外（开发规范 §2.1 登记）：相对 src/org/swelement 的路径 → 允许额外引用的顶层包。 */
    private static final Map<String, String> EXCEPTIONS = new LinkedHashMap<String, String>();

    static {
        ALLOWED.put("core", new HashSet<String>());
        ALLOWED.put("chart", new HashSet<String>());
        ALLOWED.get("chart").add("core");
        ALLOWED.put("framework", new HashSet<String>());
        ALLOWED.get("framework").add("core");
        ALLOWED.put("ui", new HashSet<String>());
        ALLOWED.get("ui").add("core");
        ALLOWED.get("ui").add("chart");
        ALLOWED.get("ui").add("framework");
        ALLOWED.put("composite", new HashSet<String>());
        ALLOWED.get("composite").add("core");
        ALLOWED.get("composite").add("chart");
        ALLOWED.get("composite").add("framework");
        ALLOWED.get("composite").add("ui");

        EXCEPTIONS.put("framework/util/AstBindings.java", "ui");       // 引用 FormValueProvider
        EXCEPTIONS.put("framework/BenchRunner.java", "ui");            // 基准工具
        EXCEPTIONS.put("framework/MemoryProbe.java", "ui");
        EXCEPTIONS.put("framework/UiLargeBench.java", "ui");
        EXCEPTIONS.put("ui/AstListPage.java", "composite");            // 已废弃的薄别名
    }

    private static final Pattern REF = Pattern.compile("\\borg\\.swelement\\.(\\w+)\\b");
    private static final Pattern SCENE_SUFFIX =
            Pattern.compile("^Ast\\w*(Page|Dialog|Bar|Board|View|Drawer|List|Card|Log)\\.java$");
    private static final Pattern SET_ACCESSIBLE = Pattern.compile("\\.setAccessible\\s*\\(");

    private static int violations = 0;

    public static void main(String[] args) throws IOException {
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path src = root.resolve("src").resolve("org").resolve("swelement");
        if (!Files.isDirectory(src)) {
            System.err.println("ERROR: 未找到 src/org/swelement 目录（请在项目根目录运行）");
            System.exit(2);
        }
        // ① 依赖方向
        Set<String> usedExceptions = new HashSet<String>();
        for (String pkg : new String[] {"core", "chart", "framework", "ui", "composite"}) {
            Path dir = src.resolve(pkg);
            if (!Files.isDirectory(dir)) continue;
            for (Path f : collectJavaFiles(dir)) {
                usedExceptions.addAll(checkDependencyDirection(src, f, pkg));
            }
        }
        for (String stale : EXCEPTIONS.keySet()) {
            if (!usedExceptions.contains(stale)) {
                violations++;
                System.err.println("FAIL " + stale + " 例外已不再违规——从 LayerBoundaryCheck.EXCEPTIONS "
                        + "和开发规范 §2.1 的存量例外里删掉它");
            }
        }
        // ② 场景后缀词表
        checkSceneSuffix(src.resolve("composite"));
        // ③ 组合层零 setAccessible
        checkNoSetAccessible(src.resolve("composite"));

        if (violations > 0) {
            System.err.println("LayerBoundaryCheck: FAILED, " + violations + " 处违规");
            System.exit(1);
        }
        System.out.println("LayerBoundaryCheck OK");
    }

    /** 检查一个文件的产品代码部分的包引用；返回它用到的例外条目。 */
    private static Set<String> checkDependencyDirection(Path src, Path f, String pkg) throws IOException {
        Set<String> used = new HashSet<String>();
        List<String> lines = SourceScan.strip(Files.readAllLines(f, StandardCharsets.UTF_8), false);
        int cut = SourceScan.productCodeCut(lines);
        List<int[]> testBodies = SourceScan.nestedTestBodies(lines);
        String rel = src.relativize(f).toString().replace('\\', '/');
        Set<String> allowed = ALLOWED.get(pkg);
        for (int i = 0; i < cut; i++) {
            if (SourceScan.covers(testBodies, i)) {
                continue;       // 嵌套类型里 selfCheck 的方法体是测试代码
            }
            Matcher m = REF.matcher(lines.get(i));
            while (m.find()) {
                String dst = m.group(1);
                if (dst.equals(pkg) || allowed.contains(dst)) continue;
                String extra = EXCEPTIONS.get(rel);
                if (dst.equals(extra)) {
                    used.add(rel);
                    continue;
                }
                violations++;
                if (!ALLOWED.containsKey(dst)) {
                    System.err.println("FAIL " + rel + ":" + (i + 1) + " 包依赖方向违规：" + pkg
                            + " 不得引用 " + dst + "（不在五个分层包之内；demo/agent 不进产品 jar，"
                            + "运行期必然 NoClassDefFoundError）: " + lines.get(i).trim());
                } else {
                    System.err.println("FAIL " + rel + ":" + (i + 1) + " 包依赖方向违规：" + pkg
                            + " 不得引用 " + dst + "（开发规范 §2.1）: " + lines.get(i).trim());
                }
            }
        }
        return used;
    }

    /** 断言 composite 包内 Ast 前缀类名的场景后缀在词表内。 */
    private static void checkSceneSuffix(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            System.err.println("ERROR: 未找到 src/org/swelement/composite 目录");
            System.exit(2);
        }
        for (Path f : collectJavaFiles(dir)) {
            String name = f.getFileName().toString();
            if (!name.startsWith("Ast")) continue;   // 契约类型（DataLoader 等）不占场景后缀
            if (!SCENE_SUFFIX.matcher(name).find()) {
                violations++;
                System.err.println("FAIL " + f + " 组合层组件类名后缀必须以 Page/Dialog/Bar/Board/View/Drawer/List/Card/Log 结束: " + name);
            }
        }
    }

    /** 断言 composite 包源码无 .setAccessible( 调用。 */
    private static void checkNoSetAccessible(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            System.err.println("ERROR: 未找到 src/org/swelement/composite 目录");
            System.exit(2);
        }
        for (Path f : collectJavaFiles(dir)) {
            List<String> lines = Files.readAllLines(f, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                if (SET_ACCESSIBLE.matcher(lines.get(i)).find()) {
                    violations++;
                    System.err.println("FAIL " + f + ":" + (i + 1)
                            + " 组合层禁止 setAccessible（用基础层公开 API 承载）: " + lines.get(i).trim());
                }
            }
        }
    }

    private static List<Path> collectJavaFiles(Path dir) throws IOException {
        final List<Path> out = new ArrayList<Path>();
        Files.walkFileTree(dir, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.toString().endsWith(".java")) out.add(file);
                return FileVisitResult.CONTINUE;
            }
        });
        return out;
    }
}
