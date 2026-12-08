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

    /** 产品代码与测试代码的分界：selfCheck 或 main 的声明行。 */
    static final Pattern TEST_ENTRY = Pattern.compile("\\bvoid\\s+(selfCheck|main)\\s*\\(");

    /** 顶层类型成员的缩进；嵌套类型里的成员比它深。 */
    private static final int TOP_LEVEL_INDENT = 4;

    /**
     * 产品代码的截止行下标（不含）：第一个**顶层** {@code selfCheck}/{@code main} 声明，且方法体不为空；
     * 没有这样的行则返回行数（整文件都是产品代码）。
     *
     * <p>分界只认顶层声明。嵌套类型里重写的 {@code selfCheck} 不是测试入口，它后面的代码仍可能是产品代码
     * （{@code AstDialog} 的卡片内部类在文件中部重写了它，后面的确认回调、关闭守卫都是产品代码），
     * 这些方法体由 {@link #nestedTestBodies} 给出，扫描时跳过。方法体为空的声明（同一行写完的、花括号
     * 分两行写的、左花括号写在签名下一行的）不算分界：空方法体里没有测试代码。
     *
     * <p>调用前须已用 {@link #strip} 去掉注释和字面量，花括号配对才可靠。</p>
     */
    static int productCodeCut(List<String> stripped) {
        for (int i = 0; i < stripped.size(); i++) {
            if (!TEST_ENTRY.matcher(stripped.get(i)).find()) {
                continue;
            }
            int end = bodyEnd(stripped, i);
            if (isBlankBody(stripped, i, end)) {
                i = end;
                continue;
            }
            if (indentOf(stripped.get(i)) <= TOP_LEVEL_INDENT) {
                return i;
            }
            i = end;
        }
        return stripped.size();
    }

    /**
     * 分界之前、嵌套类型里 {@code selfCheck}/{@code main} 的方法体范围（起止行下标，含头不含尾）。
     * 这些是测试代码，扫描产品代码时用 {@link #covers} 跳过。
     */
    static List<int[]> nestedTestBodies(List<String> stripped) {
        List<int[]> out = new ArrayList<int[]>();
        int cut = productCodeCut(stripped);
        for (int i = 0; i < cut; i++) {
            if (!TEST_ENTRY.matcher(stripped.get(i)).find()) {
                continue;
            }
            int end = bodyEnd(stripped, i);
            if (end < cut) {
                out.add(new int[] {i, end + 1});
            }
            i = end;
        }
        return out;
    }

    /** 行下标是否落在某个范围里（范围含头不含尾）。 */
    static boolean covers(List<int[]> ranges, int line) {
        for (int[] r : ranges) {
            if (line >= r[0] && line < r[1]) {
                return true;
            }
        }
        return false;
    }

    /** 方法体结束行的下标：从声明行起按花括号配对。 */
    static int bodyEnd(List<String> stripped, int decl) {
        int depth = 0;
        boolean opened = false;
        for (int i = decl; i < stripped.size(); i++) {
            for (char c : stripped.get(i).toCharArray()) {
                if (c == '{') {
                    depth++;
                    opened = true;
                } else if (c == '}') {
                    depth--;
                }
            }
            if (opened && depth == 0) {
                return i;
            }
        }
        return stripped.size() - 1;
    }

    /**
     * 方法体是否为空：只看左花括号之后、结束行上最后一个右花括号之前的内容。左花括号可以写在签名的
     * 下一行，方法体可以跨多行。{@code end} 是 {@link #bodyEnd} 给出的方法体结束行下标。
     *
     * <p>没有方法体的声明（{@code abstract}、接口方法）自己没有花括号，{@link #bodyEnd} 给出的是它后面
     * 第一个块的结束行，这里看到的也就是那个块。全库只有 {@code AstAbstractComponent} 一处顶层的抽象
     * {@code selfCheck()}，它后面是自检辅助方法，按「非空、顶层」算分界，与收紧之前一致。</p>
     */
    static boolean isBlankBody(List<String> stripped, int decl, int end) {
        StringBuilder b = new StringBuilder();
        boolean opened = false;     // 是否已越过左花括号
        for (int i = decl; i <= end; i++) {
            String line = stripped.get(i);
            int from = 0;
            if (!opened) {
                int brace = line.indexOf('{');
                if (brace < 0) {
                    continue;
                }
                opened = true;
                from = brace + 1;
            }
            int to = i == end ? line.lastIndexOf('}') : line.length();
            if (to > from) {
                b.append(line, from, to);
            }
        }
        return b.toString().trim().isEmpty();
    }

    /** 行首缩进的列数：空格算 1 列，Tab 算到下一个 4 列的制表位。 */
    static int indentOf(String line) {
        int cols = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == ' ') {
                cols++;
            } else if (c == '\t') {
                cols += 4 - cols % 4;
            } else {
                break;
            }
        }
        return cols;
    }
}
