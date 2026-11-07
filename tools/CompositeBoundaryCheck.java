import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 组合层边界门禁（静态源码检查，参照 {@code tools/DocSnippetCheck.java} 先例的形态：
 * default 包、javac 编译到 out/、由 run-checks 调用、退出码表达结果）。
 *
 * 断言三条（spec 2026-09-30-composite-components-design §2「组合层标识体系」）：
 *   1. 依赖单向：ui/core/framework/chart 四包源码零 {@code import org.swelement.composite}
 *      （含静态 import）——组合层可依赖基础层，反向禁止。违规打印文件与行号。
 *   2. 场景后缀词表封闭：composite 包内 {@code Ast*.java} 类名必须匹配
 *      {@code Ast\w+(Page|Dialog|Bar|Board|View|Drawer|List|Card|Log)\.java}——
 *      后缀词表 v1 封闭枚举 {Page,Dialog,Bar,Board,View}，2026-10-05 批七入层扩至 v2
 *      （+Drawer/FormDrawer、+List/AstFormList、+Skeleton/AstSkeleton——随类合并，
 *      批七 feat 分支漏更词表致 HEAD 门禁红，本收尾批补更）；2026-10-06 批八双骨架统一
 *      为单组件 ui.AstSkeleton（组合层类撤除），词表收 v3（-Skeleton）；同日批十 ProCard
 *      对齐扩 v4（+Card/AstSectionCard）；同日批十八交接班扩 v5（+Log/AstHandoverLog
 *      ——日志类聚合件真实类别）。非 {@code Ast} 前缀的
 *      契约类型（如 {@code DataLoader.java}）不占场景后缀，豁免。
 *   3. 组合层零 setAccessible 反射（A3）
 *
 * 用法：javac -encoding UTF-8 -d out tools\CompositeBoundaryCheck.java
 *       java -cp out CompositeBoundaryCheck [项目根目录]
 * 退出码：0 = 通过；1 = 存在违规；2 = 环境错误（src 目录缺失等）。
 */
public class CompositeBoundaryCheck {

    /** 基础层四包（禁止反向依赖组合层的方向守卫范围）。 */
    private static final String[] BASE_PACKAGES = {"ui", "core", "framework", "chart"};

    /** 违规 import：普通/静态 import org.swelement.composite[.子项]。 */
    private static final Pattern COMPOSITE_IMPORT =
            Pattern.compile("^\\s*import\\s+(static\\s+)?org\\.swelement\\.composite(\\.[\\w.]+)?\\s*;");

    /** composite 包内组件类名词表：Ast + 业务名词（可空）+ 场景后缀
     *  （v5：v4 + Log——批十八 AstHandoverLog〔交接班日志〕；Card 批十、Skeleton 批八收掉）。 */
    private static final Pattern SCENE_SUFFIX =
            Pattern.compile("^Ast\\w*(Page|Dialog|Bar|Board|View|Drawer|List|Card|Log)\\.java$");

    /** 规则③：组合层禁止穿透基础件的反射（A3 弃反射守护；正则匹配调用形态）。 */
    private static final Pattern SET_ACCESSIBLE =
            Pattern.compile("\\.setAccessible\\s*\\(");

    private static int violations = 0;

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path src = root.resolve("src").resolve("org").resolve("swelement");
        if (!Files.isDirectory(src)) {
            System.err.println("ERROR: 未找到 src/org/swelement 目录（请在项目根目录运行）");
            System.exit(2);
        }

        // ① 依赖单向：四包零 composite import
        for (String pkg : BASE_PACKAGES) {
            checkNoCompositeImport(src.resolve(pkg));
        }
        // ② 场景后缀词表：composite 包 Ast*.java 后缀封闭
        checkSceneSuffix(src.resolve("composite"));
        // ③ A3：组合层源码零 setAccessible（穿透基础件内部结构的反射——经公开 API 承载，
        //    2026-11-07 A3 批弃用；新增即违规）
        checkNoSetAccessible(src.resolve("composite"));

        if (violations > 0) {
            System.err.println("CompositeBoundaryCheck: FAILED, " + violations + " 处违规");
            System.exit(1);
        }
        System.out.println("CompositeBoundaryCheck OK");
    }

    /** 断言 dir 下所有 .java 源码无组合层反向 import。目录不存在时视为通过（如 chart 尚未建）。 */
    private static void checkNoCompositeImport(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) return;
        for (Path f : collectJavaFiles(dir)) {
            List<String> lines;
            try {
                lines = Files.readAllLines(f, StandardCharsets.UTF_8);
            } catch (IOException e) {
                System.err.println("FAIL " + f + " 无法读取: " + e.getMessage());
                violations++;
                continue;
            }
            for (int i = 0; i < lines.size(); i++) {
                Matcher m = COMPOSITE_IMPORT.matcher(lines.get(i));
                if (m.find()) {
                    violations++;
                    System.err.println("FAIL " + f + ":" + (i + 1)
                            + " 基础层包不得 import 组合层（依赖单向 composite→基础层）: "
                            + lines.get(i).trim());
                }
            }
        }
    }

    /** 断言 composite 包内 Ast 前缀类名的场景后缀 ∈ v2 词表
     *  {Page,Dialog,Bar,Board,View,Drawer,List,Card,Log}。 */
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
                System.err.println("FAIL " + f
                        + " 组合层组件类名后缀必须 ∈ {Page,Dialog,Bar,Board,View,Drawer,List,Card,Log}（词表 v5 封闭）: " + name);
            }
        }
    }

    /** 断言 composite 包源码无 .setAccessible( 调用（A3 守护）。 */
    private static void checkNoSetAccessible(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            System.err.println("ERROR: 未找到 src/org/swelement/composite 目录");
            System.exit(2);
        }
        for (Path f : collectJavaFiles(dir)) {
            List<String> lines;
            try {
                lines = Files.readAllLines(f, StandardCharsets.UTF_8);
            } catch (IOException e) {
                System.err.println("FAIL " + f + " 无法读取: " + e.getMessage());
                violations++;
                continue;
            }
            for (int i = 0; i < lines.size(); i++) {
                if (SET_ACCESSIBLE.matcher(lines.get(i)).find()) {
                    violations++;
                    System.err.println("FAIL " + f + ":" + (i + 1)
                            + " 组合层禁止 setAccessible（穿透基础件内部——用基础层公开 API 承载；A3 弃反射裁定）: "
                            + lines.get(i).trim());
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
