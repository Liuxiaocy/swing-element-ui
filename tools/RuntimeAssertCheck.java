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
 * 运行期 assert 门禁（开发规范 §12.1：产品代码不得有改变行为的 assert）。
 *
 * <p>扫描 src/org/swelement 下（demo、agent 包不进产品 jar，跳过）的每个 .java：
 * 第一个顶层 {@code void selfCheck(} 或 {@code void main(} 之前的代码是产品代码，其中不得出现 assert。
 * 空方法体的声明不算分界；嵌套类型里重写的 {@code selfCheck()} 不是测试入口，它的方法体是测试代码，跳过
 * （规则见 {@link SourceScan#productCodeCut}）。
 * 唯一例外是以 assert 开头命名的测试辅助方法（如 {@code assertKeyboardAccessible}），它们只在自检里被调用。</p>
 *
 * <p>已知盲区：自检方法之后才定义的内部类不在扫描范围内，靠评审把关。</p>
 *
 * <p>用法：java -cp out RuntimeAssertCheck [项目根目录]。退出码：0 通过；1 存在违规；2 环境错误。</p>
 */
public class RuntimeAssertCheck {

    /** 方法声明（近似）：带访问或 static/final/synchronized/abstract 修饰的「方法名(…」。 */
    private static final Pattern METHOD = Pattern.compile(
            "^\\s*(?:(?:public|protected|private|static|final|synchronized|abstract)\\s+)+"
            + "[\\w.<>\\[\\],?\\s]+?\\s+(\\w+)\\s*\\([^;]*$");

    /** METHOD 可能误认成声明的控制关键字。 */
    private static final Pattern CONTROL = Pattern.compile(
            "if|for|while|switch|catch|return|new|else|try|do|synchronized|throw");

    private static final Pattern ASSERT = Pattern.compile("\\bassert\\b");


    /**
     * METHOD 认不出的声明：构造器（没有返回类型）、不带修饰符的方法、接口默认方法、同一行带注解的声明。
     * 不单独认的话它们不会重置「当前方法」，里面的 assert 会沿用上一个方法的 assert* 豁免。
     * 单独一个标识符后跟左括号只认大写开头的（构造器写法）；小写的多半是跨行的调用语句，不算声明。
     */
    private static final Pattern BARE_DECL = Pattern.compile(
            "^\\s*(?:@\\w+(?:\\([^;]*\\))?\\s+)*"
            + "(?:(?:public|protected|private|static|final|synchronized|abstract|default|native)\\s+)*"
            + "(?!(?:return|new|else|throw|case|assert)\\b)"
            + "(?:[\\w.<>\\[\\],?]+\\s+(\\w+)|([A-Z]\\w*))\\s*\\(");

    public static void main(String[] args) throws IOException {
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
            List<String> lines = SourceScan.strip(raw, false);
            int cut = SourceScan.productCodeCut(lines);
            List<int[]> testBodies = SourceScan.nestedTestBodies(lines);
            String method = "";
            for (int i = 0; i < cut; i++) {
                String line = lines.get(i);
                if (SourceScan.covers(testBodies, i)) {
                    continue;       // 嵌套类型里 selfCheck 的方法体是测试代码
                }
                Matcher mm = METHOD.matcher(line);
                if (mm.find()) {
                    if (!CONTROL.matcher(mm.group(1)).matches()) method = mm.group(1);
                } else if ((mm = BARE_DECL.matcher(line)).find()) {
                    String name = mm.group(1) != null ? mm.group(1) : mm.group(2);
                    if (!CONTROL.matcher(name).matches()) method = name;
                }
                if (ASSERT.matcher(line).find() && !method.startsWith("assert")) {
                    violations++;
                    System.err.println("FAIL " + src.relativize(f) + ":" + (i + 1)
                            + " 产品代码不得有 assert（开发规范 §12.1）：必须生效的检查用显式异常，"
                            + "开发期检查用 ElementTheme.check，测试辅助方法以 assert 开头命名: " + raw.get(i).trim());
                }
            }
        }

        if (violations > 0) {
            System.err.println("RuntimeAssertCheck: FAILED, " + violations + " 处违规");
            System.exit(1);
        }
        System.out.println("RuntimeAssertCheck OK");
    }
}
