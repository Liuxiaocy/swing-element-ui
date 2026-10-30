package org.swelement.agent;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;

import org.swelement.framework.util.MiniJson;

/** CatalogTool——components.json 目录查询（R5-3）。
 *  用法（须在仓库根执行）：
 *  <pre>java -cp out org.swelement.agent.CatalogTool --list [--layer ui|composite]
 *    java -cp out org.swelement.agent.CatalogTool --show &lt;短名|FQCN&gt;
 *    java -cp out org.swelement.agent.CatalogTool --selfcheck</pre>
 *  --list 每行 {@code name fqcn layer doc}；--show 输出该组件完整条目 JSON。
 *  注意：MiniJson.parse 的数字一律是 Double——count 转 int 须走 Number.intValue()。 */
public final class CatalogTool {

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        if (args.length < 1) {
            System.err.println("usage: CatalogTool --list [--layer ui|composite]"
                    + " | --show <短名|FQCN> | --selfcheck");
            System.exit(2);
        }
        if ("--list".equals(args[0])) {
            String layer = strArg(args, "--layer", null);
            for (Object e : catalog().values()) {
                Map<?, ?> m = (Map<?, ?>) e;
                String l = String.valueOf(m.get("layer"));
                if (layer != null && !layer.equals(l)) continue;
                System.out.println(m.get("name") + " " + m.get("fqcn") + " " + l + " " + m.get("doc"));
            }
        } else if ("--show".equals(args[0])) {
            if (args.length < 2) { System.err.println("--show 需要一个短名或 FQCN"); System.exit(2); }
            Map<?, ?> m = (Map<?, ?>) catalog().get(resolve(args[1]));
            if (m == null) { System.err.println("catalog 里找不到: " + args[1]); System.exit(1); }
            System.out.println(MiniJson.write(m));
        } else {
            System.err.println("unknown flag: " + args[0]);
            System.exit(2);
        }
    }

    /** 解析 docs/generated/components.json → components 映射（FQCN → 条目）。 */
    static Map<String, Object> catalog() throws Exception {
        Object o = MiniJson.parse(new String(Files.readAllBytes(
                new File("docs/generated/components.json").toPath()), StandardCharsets.UTF_8));
        @SuppressWarnings("unchecked")
        Map<String, Object> comps = (Map<String, Object>) ((Map<?, ?>) o).get("components");
        return comps;
    }

    /** 短名（button/crudpage/AstButton，大小写不敏感）或 FQCN → FQCN；解析失败抛
     *  IllegalArgumentException（与 UiRenderTool 各持一份实现——本批保持逐提交可独立编译，
     *  收敛时机见报告遗留项）。 */
    static String resolve(String target) throws Exception {
        if (target.indexOf('.') >= 0) return target;
        for (Object e : catalog().values()) {
            Map<?, ?> m = (Map<?, ?>) e;
            String name = String.valueOf(m.get("name"));
            String doc = String.valueOf(m.get("doc"));
            int slash = Math.max(doc.lastIndexOf('/'), doc.lastIndexOf('\\'));
            String docBase = slash >= 0 ? doc.substring(slash + 1).replaceAll("(?i)\\.md$", "") : doc;
            String noAst = name.toLowerCase().startsWith("ast") ? name.substring(3) : name;
            if (target.equalsIgnoreCase(name) || target.equalsIgnoreCase(noAst)
                    || target.equalsIgnoreCase(docBase)) {
                return String.valueOf(m.get("fqcn"));
            }
        }
        throw new IllegalArgumentException("catalog 里找不到短名: " + target);
    }

    static String strArg(String[] a, String k, String dflt) {
        for (int i = 1; i < a.length - 1; i++) if (k.equals(a[i])) return a[i + 1];
        return dflt;
    }

    static void selfCheck() throws Exception {
        Object top = MiniJson.parse(new String(Files.readAllBytes(
                new File("docs/generated/components.json").toPath()), StandardCharsets.UTF_8));
        int count = ((Number) ((Map<?, ?>) top).get("count")).intValue();   // Double → int
        assert count > 100 : "count 应 >100，实际 " + count;
        assert ((Number) ((Map<?, ?>) top).get("count")) instanceof Double
                : "MiniJson 数字口径应为 Double（转型须经 Number.intValue()）";
        Map<String, Object> comps = catalog();
        Map<?, ?> button = (Map<?, ?>) comps.get("org.swelement.ui.AstButton");
        assert button != null : "AstButton 应在目录中";
        assert String.valueOf(button.get("doc")).endsWith("button.md") : "AstButton 条目应有 doc";
        assert "org.swelement.ui.AstButton".equals(resolve("button")) : "短名 button 应解析到 AstButton";
        assert "org.swelement.ui.AstButton".equals(resolve("org.swelement.ui.AstButton"))
                : "FQCN 应直通";
        boolean threw = false;
        try { resolve("definitely-not-a-widget"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "未知短名应拒绝";
        System.out.println("CatalogTool selfCheck OK (count=" + count + ")");
    }
}
