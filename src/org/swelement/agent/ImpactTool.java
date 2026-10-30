package org.swelement.agent;

import java.io.File;
import java.io.FileFilter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;

import org.swelement.framework.util.MiniJson;

/** ImpactTool——import 静态扫描影响面反查（Agent-Ready Phase 4 · R12/四点七③）：
 * 回答「动这个组件会砸到谁」——重命名/改构造签名前的第一道门。
 * <pre>java -cp out org.swelement.agent.ImpactTool &lt;FQCN|短名&gt; | --selfcheck</pre>
 * （须在仓库根执行：递归扫 {@code src} 下全部 .java，短名解析读 docs/generated/components.json）
 * stdout 单行 JSON {@code {target, direct:[fqcn…], count}}。direct（直接引用方）两种口径：
 * <ol>
 *   <li><b>import 精确匹配</b>——import 语句导入名与 target FQCN 全等（{@code import static}
 *       成员引用与 {@code a.b.*} 通配按定义不算精确匹配，不计）；</li>
 *   <li><b>同包免 import</b>——同包文件的代码体（非 import 行）按词边界
 *       {@code \bSimpleName\b} 出现 target 简名 token（Java 同包免 import 的语言语义；
 *       javadoc {@code @link} 文字同计——静态近似，宁多勿漏，回喂模型自行甄别）。</li>
 * </ol>
 * target 自身文件（自引用）不计；direct 按 FQCN 字典序输出（TreeSet，确定性）。
 * <p>口径边界：只扫 src 主源集（test/tools 不计）；「间接影响」（引用方的引用方）
 * 不展开——direct 是反查一层，传递闭包由调用方按需迭代。短名解析复用
 * {@link CatalogRef}（单份实现：name / 去 Ast 前缀 / doc 文件名，大小写不敏感），
 * 未知短名抛 IllegalArgumentException → CLI exit 2（MCP 侧回喂 TARGET_NOT_FOUND）。
 */
public final class ImpactTool {

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        if (args.length < 1) {
            System.err.println("usage: ImpactTool <FQCN|短名> | --selfcheck   （须在仓库根执行）");
            System.exit(2);
        }
        try {
            System.out.println(MiniJson.write(impact(args[0])));
        } catch (IllegalArgumentException e) {   // 短名解析失败：干净消息而非栈（同 UiRenderTool）
            System.err.println(e.getMessage());
            System.exit(2);
        }
    }

    /** target（FQCN 直通；短名走 catalog）→ {target, direct:[fqcn…], count}。
     *  供 CLI 与 MCP server（impact 工具）共用的单份实现。 */
    public static Map<String, Object> impact(String target) throws Exception {
        String fqcn = CatalogRef.resolve(target);
        String simple = fqcn.substring(fqcn.lastIndexOf('.') + 1);
        String pkg = packageOf(fqcn);
        Pattern token = Pattern.compile("\\b" + Pattern.quote(simple) + "\\b");
        TreeSet<String> direct = new TreeSet<String>();   // 字典序 = 跨运行确定性
        List<File> files = new ArrayList<File>();
        collectJavaFiles(new File("src"), files);
        for (File f : files) {
            List<String> lines = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
            String fileFqcn = fileFqcn(f, lines);
            if (fqcn.equals(fileFqcn)) continue;         // 自引用不计
            boolean samePkg = pkg.equals(packageOf(fileFqcn));
            for (String raw : lines) {
                String imported = imported(raw.trim());
                if (imported != null) {
                    if (fqcn.equals(imported)) { direct.add(fileFqcn); break; }
                } else if (samePkg && token.matcher(raw).find()) {
                    direct.add(fileFqcn); break;
                }
            }
        }
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("target", fqcn);
        r.put("direct", new ArrayList<Object>(direct));
        r.put("count", Integer.valueOf(direct.size()));
        return r;
    }

    /** import 行 → 导入名（`import [static] a.b.C;` → a.b.C）；非 import 行 → null。
     *  static 成员（a.b.C.CONST）与通配（a.b.*）返回原文——与任何类 FQCN 不全等，
     *  按「精确匹配」口径自然排除。 */
    private static String imported(String line) {
        if (!line.startsWith("import ")) return null;
        String t = line.substring(7).trim();
        if (t.startsWith("static ")) t = t.substring(7).trim();
        int semi = t.indexOf(';');
        return semi < 0 ? null : t.substring(0, semi).trim();
    }

    /** 文件身份 = package 声明 + 文件名去扩展（direct 的输出单位）。 */
    private static String fileFqcn(File f, List<String> lines) {
        String pkg = "";
        for (String raw : lines) {
            String t = raw.trim();
            if (t.startsWith("package ")) {
                int semi = t.indexOf(';');
                if (semi > 8) pkg = t.substring(8, semi).trim();
                break;
            }
        }
        String name = f.getName().replaceAll("\\.java$", "");
        return pkg.isEmpty() ? name : pkg + "." + name;
    }

    private static String packageOf(String fqcn) {
        int dot = fqcn.lastIndexOf('.');
        return dot >= 0 ? fqcn.substring(0, dot) : "";
    }

    /** 递归收集 *.java（只扫 src 主源集）。 */
    private static void collectJavaFiles(File dir, List<File> out) {
        File[] subs = dir.listFiles(new FileFilter() {
            public boolean accept(File f) { return f.isDirectory(); }
        });
        if (subs != null) for (File s : subs) collectJavaFiles(s, out);
        File[] javas = dir.listFiles(new FileFilter() {
            public boolean accept(File f) { return f.getName().endsWith(".java"); }
        });
        if (javas != null) for (File j : javas) out.add(j);
    }

    // ==================== 自检 ====================

    /** 自检（{@code java -ea -cp out} 下运行）：AstButton/AstTable 影响 ≥1（import +
     *  同包双路，主源集实证）；短名 button 与 FQCN 结果全等；幽灵类 count=0 且
     *  direct 空；direct 字典序；同包免 import 口径单独实证（存在非 import 引用方）；
     *  未知短名抛 IAE。 */
    static void selfCheck() {
        try {
            Map<String, Object> button = impact("org.swelement.ui.AstButton");
            assert ((Number) button.get("count")).intValue() >= 1 : button;
            assert "org.swelement.ui.AstButton".equals(button.get("target")) : button;
            assert impact("button").equals(button) : "短名 button 应等价 FQCN 结果（CatalogRef 单份口径）";
            assert ((Number) impact("org.swelement.ui.AstTable").get("count")).intValue() >= 1
                    : "AstTable 影响 ≥1（简报 3.1 样例）";
            // 同包免 import 口径实证：direct 中至少一个同包（org.swelement.ui）且
            // 该文件无任何 AstButton import（纯同包 token 命中）
            List<?> d = (List<?>) button.get("direct");
            boolean samePkgHit = false;
            for (Object o : d) {
                String fq = String.valueOf(o);
                if (!fq.startsWith("org.swelement.ui.")) continue;
                List<String> lines = Files.readAllLines(
                        new File("src/" + fq.replace('.', '/') + ".java").toPath(),
                        StandardCharsets.UTF_8);
                boolean hasImport = false;
                for (String raw : lines) if (imported(raw.trim()) != null
                        && imported(raw.trim()).endsWith(".AstButton")) { hasImport = true; break; }
                if (!hasImport) { samePkgHit = true; break; }
            }
            assert samePkgHit : "同包免 import 口径应至少命中一个 org.swelement.ui 内文件: " + d;
            // 幽灵类：FQCN 直通不查存在性，结果为空影响面
            Map<String, Object> ghost = impact("org.swelement.ui.NoSuchGhostForSure");
            assert ((Number) ghost.get("count")).intValue() == 0
                    && ((List<?>) ghost.get("direct")).isEmpty() : ghost;
            // 字典序确定性
            for (int i = 1; i < d.size(); i++)
                assert d.get(i - 1).toString().compareTo(d.get(i).toString()) < 0 : d;
            // 未知短名（无点）→ CatalogRef IAE（CLI exit 2 / MCP TARGET_NOT_FOUND 的上游）
            boolean threw = false;
            try { impact("definitely-not-a-short-name"); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "未知短名应抛 IllegalArgumentException";
            System.out.println("ImpactTool selfCheck OK (AstButton direct=" + button.get("count") + ")");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
