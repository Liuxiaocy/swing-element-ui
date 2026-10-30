package org.swelement.agent;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;

import org.swelement.framework.util.MiniJson;

/** CatalogRef——components.json 目录解析的包内共享实现（agent-ready P2 Task 2.2 收敛）。
 *  此前 UiRenderTool 与 CatalogTool 各持一份逐字重复的 catalog/resolve（当时为「逐提交
 *  可独立编译」刻意双持，见 CatalogTool 旧注释备案）——收敛为单份后，短名解析口径
 *  （name / 去掉 Ast 前缀的 name / doc 文件名，均大小写不敏感）只需改一处。
 *  注意：MiniJson.parse 的数字一律是 Double——count 转 int 须走 Number.intValue()。 */
final class CatalogRef {

    private CatalogRef() {}

    /** 解析 docs/generated/components.json → components 映射（FQCN → 条目）。 */
    static Map<String, Object> catalog() throws Exception {
        Object o = MiniJson.parse(new String(Files.readAllBytes(
                new File("docs/generated/components.json").toPath()), StandardCharsets.UTF_8));
        @SuppressWarnings("unchecked")
        Map<String, Object> comps = (Map<String, Object>) ((Map<?, ?>) o).get("components");
        return comps;
    }

    /** FQCN 直通；短名（如 button/crudpage/AstButton）查条目的 name / 去掉 Ast 前缀的
     *  name / doc 文件名（均大小写不敏感）映射到 fqcn；解析失败抛
     *  IllegalArgumentException（调用方回喂给 agent）。 */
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
}
