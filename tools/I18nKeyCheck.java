import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文案键门禁：源码里直接写在 {@code AstMessages.get("…")} / {@code getFmt("…")} 实参上的键
 * 必须在 messages.properties 里有定义。
 *
 * <p>三元表达式两支的字面量都查；用加号拼接的不查。实参是变量或数组元素的查不到——这一类
 * 由自检覆盖：自检运行期出现缺键告警时门禁判失败（tools/run-checks.py）。三个语言包之间的
 * 键集一致性由 AstMessages 的自检把关。</p>
 *
 * <p>已知会误报的形态（当前代码库里都是 0 处，报出来即可见）：第一个实参是嵌套调用时内层
 * 字面量被当成键；字符字面量里的括号会干扰实参截取；{@code "前缀." + (条件 ? "a" : "b")}
 * 里三元的两支被当成完整键去查。</p>
 *
 * <p>用法：java -cp out I18nKeyCheck [项目根目录]；{@code --selftest} 只跑内置用例。
 * 退出码：0 通过；1 有缺失键；2 环境错误。</p>
 */
public class I18nKeyCheck {

    private static final Pattern CALL = Pattern.compile("\\bAstMessages\\s*\\.\\s*(get|getFmt)\\s*\\(");
    private static final Pattern LITERAL = Pattern.compile("\"([^\"\r\n]*)\"");

    public static void main(String[] args) throws IOException {
        if (args.length > 0 && "--selftest".equals(args[0])) {
            selftest();
            return;
        }
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path props = root.resolve("src/org/swelement/resources/messages.properties");
        if (!Files.isRegularFile(props)) {
            System.err.println("ERROR: 未找到 " + props + "（请在项目根目录运行）");
            System.exit(2);
        }
        Set<String> keys = loadKeys(props);
        final Path src = root.resolve("src").resolve("org").resolve("swelement");
        final List<Path> files = new ArrayList<Path>();
        Files.walkFileTree(src, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.toString().endsWith(".java")) files.add(file);
                return FileVisitResult.CONTINUE;
            }
        });

        int missing = 0;
        int checked = 0;
        for (Path f : files) {
            List<String> lines = SourceScan.strip(Files.readAllLines(f, StandardCharsets.UTF_8), true);
            String text = String.join("\n", lines);
            Matcher m = CALL.matcher(text);
            while (m.find()) {
                String arg = firstArgument(text, m.end());
                for (String lit : completeLiterals(arg)) {
                    checked++;
                    if (!keys.contains(lit)) {
                        missing++;
                        int line = countChar(text, '\n', m.start()) + 1;
                        System.err.println("FAIL " + src.relativize(f) + ":" + line
                                + " 文案键未在 messages.properties 中定义: " + lit);
                    }
                }
            }
        }
        System.out.println("I18nKeyCheck: 查过 " + checked + " 处字面量键");
        if (missing > 0) {
            System.err.println("I18nKeyCheck: FAILED, " + missing + " 处缺失");
            System.exit(1);
        }
        System.out.println("I18nKeyCheck OK");
    }

    /** 从 from 起取第一个实参的文本：到深度为 0 的逗号或右括号为止（可跨行）。 */
    static String firstArgument(String text, int from) {
        int depth = 0;
        int i = from;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '"') {
                i++;
                while (i < text.length() && text.charAt(i) != '"') {
                    if (text.charAt(i) == '\\') i++;
                    i++;
                }
            } else if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' && depth == 0) {
                break;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            } else if (c == ',' && depth == 0) {
                break;
            }
            i++;
        }
        return text.substring(from, Math.min(i, text.length()));
    }

    /**
     * 实参里「完整充当键」的字面量：后面（跳过空白）紧跟右括号、逗号、问号或冒号。
     * 后面是加号的属于拼接前缀，不算键。
     */
    static List<String> completeLiterals(String arg) {
        List<String> out = new ArrayList<String>();
        Matcher m = LITERAL.matcher(arg);
        while (m.find()) {
            int after = m.end();
            while (after < arg.length() && Character.isWhitespace(arg.charAt(after))) after++;
            if (after >= arg.length() || "),?:".indexOf(arg.charAt(after)) >= 0) {
                out.add(m.group(1));
            }
        }
        return out;
    }

    private static Set<String> loadKeys(Path props) throws IOException {
        Set<String> keys = new LinkedHashSet<String>();
        for (String line : Files.readAllLines(props, StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#") || t.startsWith("!")) continue;
            int eq = indexOfUnescaped(t);
            if (eq > 0) keys.add(t.substring(0, eq).trim());
        }
        return keys;
    }

    /** 键与值的分界：第一个没被反斜杠转义的 = 或 :。 */
    private static int indexOfUnescaped(String t) {
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if ((c == '=' || c == ':') && (i == 0 || t.charAt(i - 1) != '\\')) return i;
        }
        return -1;
    }

    private static int countChar(String s, char c, int upto) {
        int n = 0;
        for (int i = 0; i < upto && i < s.length(); i++) {
            if (s.charAt(i) == c) n++;
        }
        return n;
    }

    /** 内置用例：三元、拼接前缀、跨行调用、getFmt。失败时退出码 1。 */
    private static void selftest() {
        String text = String.join("\n",
                "String a = AstMessages.get(cond ? \"x.yes\" : \"x.no\");",
                "String b = AstMessages.get(\"prefix.\" + suffix, 1);",
                "String c = AstMessages.getFmt(",
                "        \"fmt.key\", arg);",
                "String d = AstMessages.get(\"plain.key\");");
        List<String> found = new ArrayList<String>();
        Matcher m = CALL.matcher(text);
        while (m.find()) {
            found.addAll(completeLiterals(firstArgument(text, m.end())));
        }
        List<String> expected = new ArrayList<String>(
                java.util.Arrays.asList("x.yes", "x.no", "fmt.key", "plain.key"));
        if (!found.equals(expected)) {
            System.err.println("I18nKeyCheck selftest FAILED: got " + found + ", want " + expected);
            System.exit(1);
        }
        System.out.println("I18nKeyCheck selftest OK");
    }
}
