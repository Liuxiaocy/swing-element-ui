import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** 源码扫描的共用工具：去掉注释（可选去掉字符串字面量），保留行数与行内位置。default 包，仅供 tools/ 下的门禁使用。 */
final class SourceScan {

    private SourceScan() { }

    /**
     * 逐行去注释；{@code keepStrings} 为 false 时把字符串和字符字面量换成空串。
     * 被去掉的注释换成一个空格，避免两侧的标记粘连成一个。
     */
    static List<String> strip(List<String> lines, boolean keepStrings) {
        List<String> out = new ArrayList<String>(lines.size());
        boolean inBlock = false;
        for (String line : lines) {
            StringBuilder b = new StringBuilder(line.length());
            int i = 0;
            int n = line.length();
            while (i < n) {
                if (inBlock) {
                    int end = line.indexOf("*/", i);
                    if (end < 0) {
                        i = n;
                    } else {
                        inBlock = false;
                        i = end + 2;
                    }
                    continue;
                }
                if (line.startsWith("/*", i)) {
                    inBlock = true;
                    b.append(' ');
                    i += 2;
                    continue;
                }
                if (line.startsWith("//", i)) break;
                char c = line.charAt(i);
                if (c == '"' || c == '\'') {
                    int start = i;
                    i++;
                    while (i < n && line.charAt(i) != c) {
                        if (line.charAt(i) == '\\') i++;
                        i++;
                    }
                    if (i < n) i++;   // 未闭合的字面量（非法源码）到行尾即止，不越界
                    if (keepStrings) {
                        b.append(line, start, i);
                    } else {
                        b.append(c == '"' ? "\"\"" : "''");
                    }
                    continue;
                }
                b.append(c);
                i++;
            }
            out.add(b.toString());
        }
        return out;
    }

    /** 产品代码与测试代码的分界：第一个 selfCheck 或 main 的声明行。 */
    static final Pattern TEST_ENTRY = Pattern.compile("\\bvoid\\s+(selfCheck|main)\\s*\\(");

    /** 同一行内写完的空方法体声明（如内部类覆盖的空 selfCheck()）——不算分界。 */
    static final Pattern EMPTY_BODY = Pattern.compile("\\{\\s*\\}\\s*$");

    /**
     * 产品代码的截止行下标（不含）：遇到第一个 {@code selfCheck}/{@code main} 声明且该行
     * 不是同一行内写完的空方法体才算分界；没有这样的行则返回行数（整文件都是产品代码）。
     *
     * <p>已知限制：跨多行写完的空方法体（声明行之后「{ }」另起一行）仍会被当成分界。
     */
    static int productCodeCut(List<String> stripped) {
        for (int i = 0; i < stripped.size(); i++) {
            String line = stripped.get(i);
            if (TEST_ENTRY.matcher(line).find() && !EMPTY_BODY.matcher(line).find()) {
                return i;
            }
        }
        return stripped.size();
    }
}
