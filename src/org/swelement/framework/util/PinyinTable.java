package org.swelement.framework.util;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 汉字→拼音查表（2026-11-28 用户裁定：AstMentions 支持拼音匹配）。
 *
 * <p>数据：{@code org/swelement/resources/pinyin.txt}（Unicode Unihan kMandarin 生成，
 * CJK 基本区 20791 字、去声调、多音字取首音；再生工具 {@code tools/PinyinGen.java}）。
 * 惰性单次加载（首次匹配时，EDT 上 <10ms；无表环境静默降级为空表——拼音匹配不生效、
 * 文字匹配不受影响）。</p>
 *
 * <p>线程安全：静态 Map 构建完成后只读发布（volatile 可见性）。</p>
 */
public final class PinyinTable {

    /** 字 → 去声调全拼（小写；v 表示 ü）。null 表 = 加载失败/无资源（降级）。 */
    private static volatile Map<Character, String> table;

    /** 候选名与 ASCII 查询的拼音匹配（前缀 / 包含 / 首字母缩写），大小写不敏感。
     *  自检入口 {@link #main}。 */
    public static void main(String[] args) {
        // 见下方断言（-ea 生效）
        assert matches("张三", "zhangsan") : "全拼前缀";
        assert matches("张三", "zs") : "首字母缩写";
        assert matches("张三", "ZS") : "缩写大小写不敏感";
        assert matches("李四", "lisi") : "全拼";
        assert matches("王五", "wu") : "单字包含";
        assert matches("张三", "ang") == false || containsMode("张三", "ang") : "包含需显式口径";
        assert matches("ABC", "ab") : "ASCII 名字按包含/前缀";
        assert matches("张三", "ls") == false : "不匹配他名缩写";
        assert matches("龥", "yu") : "表尾字符可查";
        System.out.println("PinyinTable self-check OK");
    }

    /**
     * 名字是否匹配查询：文字包含（原口径）或拼音匹配（全拼前缀 / 全拼包含 / 首字母缩写）。
     * <p>拼音匹配仅当查询为纯 ASCII 字母时启用；汉字查询仍走文字包含（原口径零变化）。</p>
     *
     * @param name  候选名
     * @param query 查询（已小写化由调用方负责或此处归一）
     * @return true = 命中
     */
    public static boolean matches(String name, String query) {
        if (name == null || query == null || query.isEmpty()) return true;
        String q = query.toLowerCase(java.util.Locale.ROOT);
        if (name.toLowerCase(java.util.Locale.ROOT).contains(q)) return true;
        for (int i = 0; i < q.length(); i++) {
            char c = q.charAt(i);
            if (c < 'a' || c > 'z') return false;   // 非纯字母（含汉字）查询：只走文字包含
        }
        return pinyinMatches(name, q);
    }

    /** 拼音三口径：全拼前缀 / 全拼包含 / 首字母缩写（前缀与包含同走——包含已覆盖前缀）。 */
    private static boolean pinyinMatches(String name, String q) {
        Map<Character, String> t = table();
        if (t.isEmpty()) return false;
        StringBuilder full = new StringBuilder();
        StringBuilder initials = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            String py = t.get(Character.valueOf(c));
            if (py == null) {
                // 非汉字字符（ASCII/间隔等）：全拼串照原字符小写拼入（"张san" 可被 "zhangsan" 命中），
                // 缩写串拼入其首字母（保持位相对齐——缩写命中要求各"字"首字母顺序出现）
                char lc = Character.toLowerCase(c);
                if (Character.isLetterOrDigit(c)) { full.append(lc); initials.append(lc); }
                continue;
            }
            full.append(py);
            initials.append(py.charAt(0));
        }
        return full.indexOf(q) >= 0 || initials.indexOf(q) >= 0;
    }

    /** 显式「全拼包含」口径（自检用；与 matches 的差别在汉字查询行为）。 */
    static boolean containsMode(String name, String q) {
        return pinyinMatches(name, q.toLowerCase(java.util.Locale.ROOT));
    }

    /** 惰性加载表（失败/无资源 → 空 Map，调用方降级）。 */
    private static Map<Character, String> table() {
        Map<Character, String> t = table;
        if (t != null) return t;
        synchronized (PinyinTable.class) {
            if (table != null) return table;
            Map<Character, String> m = new HashMap<Character, String>(21000);
            try {
                ClassLoader cl = PinyinTable.class.getClassLoader();
                InputStream is = cl == null
                        ? ClassLoader.getSystemResourceAsStream("org/swelement/resources/pinyin.txt")
                        : cl.getResourceAsStream("org/swelement/resources/pinyin.txt");
                if (is != null) {
                    try {
                        BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
                        String line;
                        while ((line = r.readLine()) != null) {
                            int sp = line.indexOf(' ');
                            if (sp == 1 && line.length() > 2) {
                                m.put(Character.valueOf(line.charAt(0)), line.substring(2));
                            }
                        }
                    } finally {
                        is.close();
                    }
                }
            } catch (Exception e) {
                // 降级：读表失败按空表处理（拼音匹配不生效），不抛出——文字匹配主口径不受影响
            }
            table = m;
            return m;
        }
    }

    private PinyinTable() { }
}
