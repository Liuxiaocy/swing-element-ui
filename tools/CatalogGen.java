import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.swelement.core.theme.ElementDarkTheme;
import org.swelement.core.theme.ElementLightTheme;
import org.swelement.core.theme.ThemeTokenExporter;
import org.swelement.framework.util.MiniJson;

/**
 * CatalogGen —— 生成机器可读组件目录与主题 token 清单（docs/generated/）。
 *
 * 用法：
 *   java -cp out CatalogGen              生成/刷新 3 个 JSON（components.json + tokens 两份）
 *   java -cp out CatalogGen --verify     门禁：与库内文件逐字节比对，不一致 exit 1
 *   java -ea -cp out CatalogGen --selfcheck
 *
 * 设计约束（design-points D1/A3/A5/H6）：
 *  - 输出确定性：类名排序 + Map 保序（MiniJson.write 契约），无时间戳——同源必同文；
 *  - 只存路径引用（doc/selfCheck/screenshots），不复制文档内容（防双源漂移）；
 *  - 四覆盖校验 v1：每个收录组件必须有文档页（独立页或 DOC_ALIAS）+ selfCheck 已入
 *    run-checks.bat 清单，缺一即 ERROR 并 exit 1（把 CONTRIBUTING 人规变机器门禁）。
 *
 * 收录口径（控制器裁定 2026-10-29，Ruling 2）：
 *  - 默认收录 ui/composite 两层全部 Ast* 类；
 *  - DOC_ALIAS：组件真实存在但文档落在另一页（每条映射的页面均已核实含该组件规格/示例）；
 *  - EXCLUDED：不在 README 组件总览表且无独立文档页的内部件（归属依据逐项 grep 核实）；
 *  - KNOWN_DOC_GAPS：README 组件总览表在列但 docs/ 全树零文档覆盖的真实缺口——
 *    收录 + docGap 标记，文档项降级为 WARNING 不阻断（补齐 <name>.md 后移出即恢复严格门禁）。
 */
public final class CatalogGen {

    private static final Path GEN_DIR = Paths.get("docs", "generated");
    private static final Path SRC_ROOT = Paths.get("src", "org", "swelement");
    private static final Path CHECKS_BAT = Paths.get("run-checks.bat");
    private static final Path SHOT_DIR = Paths.get("docs", "screenshots");
    private static final List<String> LAYERS =
            Collections.unmodifiableList(Arrays.asList("ui", "composite"));

    /** 文档别名：fqcn → 实际文档页（页面存在性与内容归属均已逐一核实）。 */
    private static final Map<String, String> DOC_ALIAS = new LinkedHashMap<String, String>();
    static {
        // crudpage.md 17 处 AstFilterBar/AstListPage 实景（FilterBar 联动节 + 四槽布局）；
        // api-checklist.md「组合层」条目与「迁移注记」同口径。
        DOC_ALIAS.put("org.swelement.composite.AstListPage", "docs/components/crudpage.md");
        // crudpage.md「FilterBar 联动」节覆盖规格/值类型/事件边界（api-checklist 台账口径）。
        DOC_ALIAS.put("org.swelement.composite.AstFilterBar", "docs/components/crudpage.md");
        // masterview.md 4 处 AstMasterDetailView（主从视图整页文档，README 索引落此页）。
        DOC_ALIAS.put("org.swelement.composite.AstMasterDetailView", "docs/components/masterview.md");
        // 独立文档页，仅文件名带 ast 前缀（非 docName 约定名）；api-checklist 反馈族台账在列。
        DOC_ALIAS.put("org.swelement.ui.AstContextMenu", "docs/components/astcontextmenu.md");
        // sankeychart.md 4 处 AstSankey；台账图表族以「SankeyChart」登记（B 档命名）。
        DOC_ALIAS.put("org.swelement.ui.AstSankey", "docs/components/sankeychart.md");
        // async-and-throttle.md「AstProgressOverlay（面板级遮罩）」节：install/remove API + 可编译示例。
        DOC_ALIAS.put("org.swelement.ui.AstProgressOverlay", "docs/framework/async-and-throttle.md");
    }

    /** 排除：无独立文档页、不在 README 组件总览表的内部件（归属依据逐项 grep docs/ 核实）。 */
    private static final Set<String> EXCLUDED = new LinkedHashSet<String>(Arrays.asList(
        // @Deprecated 薄别名 extends composite.AstListPage（源码核实，下大版本删除）；
        // run-checks.bat:541 经本别名跑（继承的）composite selfCheck；api-checklist「迁移注记」。
        "org.swelement.ui.AstListPage",
        // 图表族基类：规格经 19 张图表页覆盖（barchart/linechart/.../printing.md 均引用）。
        "org.swelement.ui.AstChart",
        // 经 tooltip.md 提及；api-checklist「中频待补」在列，独立页待补。
        "org.swelement.ui.AstRichTooltip",
        // 富提示内部管理器，docs/ 全树零提及（纯内部件）。
        "org.swelement.ui.AstRichTooltipManager",
        // 仅 theme-system.md 提及（表单域类型口径）；api-checklist「中频待补」在列。
        "org.swelement.ui.AstFloatField",
        // docs/ 全树零提及；api-checklist「中频待补」在列。
        "org.swelement.ui.AstSplitButton",
        // docs/ 全树零提及；api-checklist「低频/基础待补」在列。
        "org.swelement.ui.AstTriStateCheckBox",
        // docs/ 全树零提及；api-checklist「低频/基础待补」在列。
        "org.swelement.ui.AstStyledLabel",
        // —— 布局族 7 件：api-checklist「布局族（缺用户侧布局文档）」整族在列；
        // 体系设计稿在 docs/superpowers/specs/2026-09-21-layout-system-design.md（过程稿，不校验）；
        // migration-guide.md:20 的家族提及属迁移实景引用，非组件文档。
        "org.swelement.ui.AstRow",          // getting-started/crudpage/migration-guide 仅实景引用
        "org.swelement.ui.AstColumn",       // getting-started/migration-guide 仅实景引用
        "org.swelement.ui.AstGrid",         // crudpage/kpiboard 等页及 migration-guide 仅实景引用
        "org.swelement.ui.AstPanel",        // docs/ 全树零提及（全树复核 2026-10-29）
        "org.swelement.ui.AstSection",      // formlist/spcanalysispage 等页仅实景引用（SectionCard 属组合层另一件）
        "org.swelement.ui.AstSplit",        // masterview/shellpage 等页仅实景引用
        "org.swelement.ui.AstSpace",        // 仅 migration-guide.md:20 实景引用（Row/Column/Grid 家族并列提及）
        // —— Table 内部件 4 件：规格经 table.md（旗舰页）/getting-started.md 覆盖；
        //    AstTableColumn 亦未入 run-checks.bat 清单（内部件不单列）。
        "org.swelement.ui.AstTableCore",
        "org.swelement.ui.AstTableModel",
        "org.swelement.ui.AstTableBridgeModel",
        "org.swelement.ui.AstTableColumn"
    ));

    /**
     * 已知文档缺口：README 组件总览表在列、docs/ 全树零覆盖（控制器 2026-10-29 裁定：
     * 收录 + docGap 标记，文档项降级 WARNING；补齐 docs/components/&lt;name&gt;.md 后
     * 从本集合移除即自动恢复严格 ERROR 门禁）。
     */
    private static final Set<String> KNOWN_DOC_GAPS = new LinkedHashSet<String>(Arrays.asList(
        // README「表单」在列；api-checklist「中频待补」在列；docs/ 仅台账自记。
        "org.swelement.ui.AstAutoComplete",
        // README「表单」在列；docs/ 全树零提及，连 api-checklist 台账都未登记（已上报 concerns）。
        "org.swelement.ui.AstSearchInput",
        // README「数据展示」在列；api-checklist「中频待补」在列；loading.md 的「环形进度」
        // 指 Loading 自身旋转指示器，非本件。
        "org.swelement.ui.AstCircularProgress",
        // README「反馈 & 导航 & 其他」在列；api-checklist「中频待补」在列；spcanalysispage.md 仅实景引用。
        "org.swelement.ui.AstSegmented"
    ));

    /** selfCheck 清单别名：bat 中以弃用薄别名跑到的（继承）selfCheck。 */
    private static final Map<String, String> SELF_CHECK_BAT_ALIAS = Collections.singletonMap(
        // run-checks.bat:541 为 org.swelement.ui.AstListPage（薄别名未覆写 selfCheck，
        // 实际执行 composite.AstListPage.selfCheck）。
        "org.swelement.composite.AstListPage", "org.swelement.ui.AstListPage");

    public static void main(String[] args) throws IOException {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        boolean verify = args.length > 0 && "--verify".equals(args[0]);

        List<String> errors = new ArrayList<String>();
        String components = buildComponentsJson(errors);
        if (!errors.isEmpty()) {
            for (String e : errors) System.out.println("ERROR: " + e);
            System.out.println("四覆盖校验失败 " + errors.size() + " 项（缺文档页或缺自检清单项）");
            System.exit(1);
        }

        if (verify) {
            verifySame("components.json", components);
            verifySame("tokens-light.json", ThemeTokenExporter.toJson(new ElementLightTheme()));
            verifySame("tokens-dark.json", ThemeTokenExporter.toJson(new ElementDarkTheme()));
            System.out.println("CatalogGen verify OK (3 files)");
        } else {
            write(GEN_DIR.resolve("components.json"), components);
            write(GEN_DIR.resolve("tokens-light.json"), ThemeTokenExporter.toJson(new ElementLightTheme()));
            write(GEN_DIR.resolve("tokens-dark.json"), ThemeTokenExporter.toJson(new ElementDarkTheme()));
            System.out.println("CatalogGen wrote 3 files under docs/generated/");
        }
    }

    /** 组件目录：ui/composite 两层的 Ast* 类（EXCLUDED 除外），键为 fqcn（TreeMap 保证字典序稳定）。 */
    static String buildComponentsJson(List<String> errors) throws IOException {
        return buildComponentsJson(readFileIfExists(CHECKS_BAT), errors);
    }

    /** 同上，bat 清单文本可注入（selfCheck 反向验证用）。 */
    static String buildComponentsJson(String bat, List<String> errors) throws IOException {
        Map<String, Object> catalog = new TreeMap<String, Object>();
        int total = 0;
        for (String layer : LAYERS) {
            File dir = SRC_ROOT.resolve(layer).toFile();
            File[] files = dir == null ? null : dir.listFiles();
            if (files == null) continue;
            List<String> names = new ArrayList<String>();
            for (File f : files) {
                String n = f.getName();
                if (n.endsWith(".java") && n.startsWith("Ast")) names.add(n.substring(0, n.length() - 5));
            }
            Collections.sort(names);
            for (String cls : names) {
                String fqcn = "org.swelement." + layer + "." + cls;
                if (EXCLUDED.contains(fqcn)) continue;
                String docName = cls.substring(3).toLowerCase();   // AstCrudPage -> crudpage
                String docRel = DOC_ALIAS.containsKey(fqcn)
                        ? DOC_ALIAS.get(fqcn)
                        : "docs/components/" + docName + ".md";
                String selfCheckCmd = "java -ea -cp out " + fqcn;
                boolean gap = KNOWN_DOC_GAPS.contains(fqcn);
                if (gap) {
                    if (new File(docRel).isFile()) {
                        System.out.println("INFO: " + fqcn + " 文档页已补齐（" + docRel
                                + "），请从 KNOWN_DOC_GAPS 移除以恢复严格门禁");
                    } else {
                        System.out.println("WARNING: " + fqcn + " README 在列但缺文档页 " + docRel
                                + "（KNOWN_DOC_GAPS，已标 docGap=true）");
                    }
                } else if (!new File(docRel).isFile()) {
                    errors.add(fqcn + " 缺文档页 " + docRel);
                }
                String batKey = SELF_CHECK_BAT_ALIAS.containsKey(fqcn)
                        ? SELF_CHECK_BAT_ALIAS.get(fqcn) : fqcn;
                if (!batLists(bat, batKey)) {
                    errors.add(fqcn + " 的 selfCheck 未入 run-checks.bat 清单");
                }
                Map<String, Object> m = new LinkedHashMap<String, Object>();
                m.put("name", cls);
                m.put("fqcn", fqcn);
                m.put("layer", layer);
                m.put("doc", docRel);
                if (gap) m.put("docGap", Boolean.TRUE);
                m.put("selfCheck", selfCheckCmd);
                m.put("screenshots", screenshotsFor(docName));
                catalog.put(fqcn, m);
                total++;
            }
        }
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("schemaVersion", 1);
        root.put("count", total);
        root.put("components", catalog);
        return MiniJson.write(root);
    }

    /**
     * bat 清单命中判定：**行内 token 精确匹配**——某行按空白切分后存在与 fqcn 完全相等
     * 的 token 才算命中。禁止子串 contains：收录集中存在同层前缀对（AstProgress/AstProgressOverlay、
     * AstInput/AstInputNumber、AstMessage/AstMessageBox、AstCalendar/AstCalendarHeatmap、
     * AstTree/AstTreeSelect），子串匹配会让较长者的清单行给较短者静默放行。
     */
    private static boolean batLists(String bat, String fqcn) {
        if (bat == null) return false;
        for (String line : bat.split("\\r?\\n")) {
            for (String tok : line.trim().split("\\s+")) {
                if (tok.equals(fqcn)) return true;
            }
        }
        return false;
    }

    /** 截图引用：docs/screenshots/ 下以组件 docName 开头的 png（列表有序，可空）。 */
    private static List<String> screenshotsFor(String docName) {
        List<String> out = new ArrayList<String>();
        File[] fs = SHOT_DIR.toFile().listFiles();
        if (fs == null) return out;
        Arrays.sort(fs);
        for (File f : fs) {
            String n = f.getName();
            if (n.endsWith(".png") && (n.startsWith(docName + "-") || n.equals(docName + ".png"))) {
                out.add("docs/screenshots/" + n);
            }
        }
        return out;
    }

    private static void verifySame(String name, String expected) throws IOException {
        Path p = GEN_DIR.resolve(name);
        if (!p.toFile().isFile()) { System.out.println("ERROR: 缺文件 " + p); System.exit(1); }
        String actual = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).replace("\r\n", "\n").trim();
        if (!actual.equals(expected.trim())) {
            System.out.println("ERROR: " + name + " 与源不同步——请运行 java -cp out CatalogGen 刷新");
            System.exit(1);
        }
    }

    private static void write(Path p, String content) throws IOException {
        Files.createDirectories(p.getParent());
        Files.write(p, (content + System.lineSeparator()).getBytes(StandardCharsets.UTF_8));
    }

    private static String readFileIfExists(Path p) throws IOException {
        return p.toFile().isFile() ? new String(Files.readAllBytes(p), StandardCharsets.UTF_8) : null;
    }

    static void selfCheck() throws IOException {
        List<String> errs1 = new ArrayList<String>();
        String a = buildComponentsJson(errs1);
        List<String> errs2 = new ArrayList<String>();
        String b = buildComponentsJson(errs2);
        assert a.equals(b) : "两次生成结果必须逐字节一致（确定性）";
        assert errs1.equals(errs2) : "两次校验结论必须一致";
        assert errs1.isEmpty() : "四覆盖校验当前应当全绿（否则收录口径或 bat 清单发生漂移）";
        assert a.contains("\"schemaVersion\":1") : "schemaVersion 字段必须在";
        assert a.contains("org.swelement.ui.AstButton") : "AstButton 必须在目录中";
        assert a.contains("org.swelement.composite.AstCrudPage") : "AstCrudPage 必须在目录中";
        assert a.contains("org.swelement.ui.AstSankey") : "AstSankey（DOC_ALIAS→sankeychart.md）必须在目录中";
        assert a.contains("\"docGap\":true") : "已知文档缺口必须带 docGap 标记";
        assert !a.contains("org.swelement.ui.AstListPage\"") : "弃用薄别名 ui.AstListPage 不得收录";

        // 反向验证（bat 行内 token 精确匹配必须真实抓漏）：从内存中的 bat 文本删掉
        // AstProgress 的清单行后，其校验必须立即失败——且 AstProgressOverlay 的清单行
        // 仍在，若退化为子串匹配，该行会替 AstProgress 静默放行，本断言即红。
        String bat = readFileIfExists(CHECKS_BAT);
        assert bat != null : "run-checks.bat 必须存在";
        StringBuilder mutated = new StringBuilder();
        for (String line : bat.split("\\r?\\n", -1)) {
            if (!batLists(line, "org.swelement.ui.AstProgress")) mutated.append(line).append('\n');
        }
        List<String> errs3 = new ArrayList<String>();
        buildComponentsJson(mutated.toString(), errs3);
        assert errs3.size() == 1
                && errs3.get(0).contains("org.swelement.ui.AstProgress 的 selfCheck 未入")
                : "删掉 AstProgress 清单行后必须恰好该项校验失败，实际：" + errs3;
        System.out.println("CatalogGen selfCheck OK");
    }
}
