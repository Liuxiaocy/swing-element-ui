import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 拼音表生成器（2026-11-28 用户裁定：AstMentions 支持拼音匹配，Unihan 内置表方案）。
 *
 * <p>数据源：Unicode Unihan 数据库 kMandarin 字段（https://www.unicode.org/Public/UCD/latest/ucd/Unihan.zip
 * 解出的 Unihan_Readings.txt，一次性网络下载）。取 CJK 基本区（U+4E00–U+9FA5）每字第一个
 * （最常用）读音，<b>去声调</b>（匹配只关心字母）；多音字取首音（109 个多音字按 kMandarin
 * 惯序首音即常用音）。</p>
 *
 * <p>输出：每行「字 拼音」UTF-8 文本（约 2 万行 / ~170KB），作为运行时资源
 * {@code src/org/swelement/resources/pinyin.txt}（build.bat 与 messages*.properties 同目录拷贝）。
 * 运行时加载见 {@code org.swelement.framework.util.PinyinTable}。</p>
 *
 * <p>用法（JDK 8，仓库根目录）：
 * <pre>  javac -encoding UTF-8 -d build-tools tools/PinyinGen.java
 *   java -cp build-tools PinyinGen &lt;Unihan_Readings.txt 路径&gt; &lt;输出 pinyin.txt 路径&gt;</pre>
 * 重跑幂等：同输入必得逐字节相同输出（ entries 按 Unicode 码点序写出）。</p>
 */
public final class PinyinGen {

    /** 声调记号 → 基本字母（ü 保留，匹配侧同口径归一 v/u 不做——候选名以 ASCII 查询为主）。 */
    private static final String[][] TONE_MAP = {
            {"ā", "a"}, {"á", "a"}, {"ǎ", "a"}, {"à", "a"},
            {"ē", "e"}, {"é", "e"}, {"ě", "e"}, {"è", "e"},
            {"ī", "i"}, {"í", "i"}, {"ǐ", "i"}, {"ì", "i"},
            {"ō", "o"}, {"ó", "o"}, {"ǒ", "o"}, {"ò", "o"},
            {"ū", "u"}, {"ú", "u"}, {"ǔ", "u"}, {"ù", "u"},
            {"ǖ", "v"}, {"ǘ", "v"}, {"ǚ", "v"}, {"ǜ", "v"}, {"ü", "v"},
            {"ń", "n"}, {"ň", "n"}, {"ǹ", "n"},
            {"ḿ", "m"}, {"m̀", "m"},
    };

    /** kMandarin 行：U+4E2D\tkMandarin\tzhōng。 */
    private static final Pattern LINE = Pattern.compile("^U\\+([0-9A-Fa-f]{4,5})\\tkMandarin\\t(\\S+)$");

    /**
     * 入口。
     *
     * @param args [0] = Unihan_Readings.txt；[1] = 输出 pinyin.txt
     * @throws IOException 读写失败
     */
    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("用法: java PinyinGen <Unihan_Readings.txt> <pinyin.txt>");
            System.exit(2);
        }
        // CJK 基本区，按码点序：LinkedHashMap 不必——直接装桶数组（码点即下标）
        String[] table = new String[0x9FA6];
        int count = 0;
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(new FileInputStream(args[0]), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                Matcher m = LINE.matcher(line);
                if (!m.matches()) continue;
                int cp = Integer.parseInt(m.group(1), 16);
                if (cp < 0x4E00 || cp > 0x9FA5) continue;
                if (table[cp] != null) continue;   // 首个（最常用）读音胜出
                table[cp] = stripTone(m.group(2));
                count++;
            }
        }
        try (BufferedWriter w = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(args[1]), StandardCharsets.UTF_8))) {
            for (int cp = 0x4E00; cp <= 0x9FA5; cp++) {
                if (table[cp] == null) continue;
                w.write(cp);
                w.write(' ');
                w.write(table[cp]);
                w.write('\n');
            }
        }
        List<String> sample = new ArrayList<String>();
        for (int cp = 0x4E00; sample.size() < 3 && cp <= 0x9FA5; cp++) {
            if (table[cp] != null) sample.add(String.valueOf((char) cp) + "=" + table[cp]);
        }
        System.out.println("pinyin.txt: " + count + " chars, sample " + sample
                + "（张=" + table['张'] + " 李=" + table['李'] + " 王=" + table['王'] + "）");
    }

    private static String stripTone(String s) {
        for (String[] p : TONE_MAP) s = s.replace(p[0], p[1]);
        return s;
    }

    private PinyinGen() { }
}
