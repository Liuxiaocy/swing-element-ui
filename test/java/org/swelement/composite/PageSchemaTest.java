package org.swelement.composite;

import org.junit.Test;
import org.swelement.framework.util.MiniJson;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * PageSchema 封闭词汇表契约——纯数据层 JUnit 单测（Agent-Ready Phase 4 · Task 1）。
 * 只测 validate/toJson（零 Swing、不触 EDT；build 的组件组装断言在 --selfcheck EDT 路径）。
 * 覆盖：合法样例（shell 三页 + 顶层免壳单页）、schemaVersion/未知键/未知 type、
 * kpi columns 边界、crud 行长不齐/非标量单元格/SELECT 缺 options、nav↔pages 双向匹配、
 * icon 白名单（大小写归一）、form 节点 DynamicFormSchema 透传（路径前缀拼接）、
 * toJson 规范化往返（幂等 + icon 归一 + 合法性保持）、build 非法输入 IAE（数据层可测段）。
 */
public class PageSchemaTest {

    /** 计划样例全文（icon 换为白名单真名；form 字段落 DynamicFormSchema 真契约；补 form 页覆盖 pages 内 form）。 */
    private static final String SAMPLE =
            "{\"schemaVersion\":1,\"page\":{"
            + "\"type\":\"shell\","
            + "\"title\":\"设备管理\","
            + "\"nav\":[{\"id\":\"dash\",\"label\":\"指标总览\",\"icon\":\"setting\"},"
            +          "{\"id\":\"list\",\"label\":\"设备台账\",\"icon\":\"EQUIPMENT\"},"
            +          "{\"id\":\"new\",\"label\":\"新增设备\",\"icon\":\"PLUS\"}],"
            + "\"pages\":{"
            +   "\"dash\":{\"type\":\"kpi\",\"columns\":3,\"items\":["
            +     "{\"label\":\"OEE\",\"value\":\"86.5\",\"unit\":\"%\",\"trend\":\"up\",\"delta\":\"+2.1\"},"
            +     "{\"label\":\"良率\",\"value\":\"98.2\",\"unit\":\"%\",\"trend\":\"flat\"}]},"
            +   "\"list\":{\"type\":\"crud\",\"title\":\"设备台账\","
            +     "\"columns\":[{\"key\":\"code\",\"label\":\"编号\"},{\"key\":\"name\",\"label\":\"名称\"},{\"key\":\"status\",\"label\":\"状态\"}],"
            +     "\"filters\":[{\"key\":\"code\",\"label\":\"编号\",\"kind\":\"TEXT\"},"
            +                "{\"key\":\"status\",\"label\":\"状态\",\"kind\":\"SELECT\",\"options\":[\"运行\",\"停机\"]}],"
            +     "\"rows\":[[\"CNC-01\",\"主轴\",\"运行\"],[\"CNC-02\",\"夹具\",\"停机\"]]},"
            +   "\"new\":{\"type\":\"form\",\"fields\":["
            +     "{\"label\":\"设备编号\",\"type\":\"TEXT\",\"required\":true,\"regex\":\"^CNC-\\\\d+$\"},"
            +     "{\"label\":\"所在产线\",\"type\":\"SELECT\",\"options\":[\"一线\",\"二线\"]},"
            +     "{\"label\":\"备注\",\"type\":\"TEXTAREA\"}]}},"
            + "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"报修原因\",\"type\":\"TEXT\"}]}}}";

    private static List<String> v(String json) { return PageSchema.validate(json); }

    /** 拷贝样例并做一次文本替换（用例内小改写辅助）。 */
    private static String sampleReplace(String from, String to) {
        return SAMPLE.replace(from, to);
    }

    // ==================== 正例 ====================

    /** 计划合法样例全文零错误（icon 小写归一 + shell 级 form + pages 内 form 三态同测）。 */
    @Test
    public void validShellSamplePasses() {
        List<String> errs = v(SAMPLE);
        assertTrue("合法样例应零错误, got " + errs, errs.isEmpty());
    }

    /** 顶层免壳直出：kpi（columns 缺省）/ crud（无 title 无 filters）/ form 各自合法。 */
    @Test
    public void validSinglePageVariantsPass() {
        assertTrue(v("{\"schemaVersion\":1,\"page\":{\"type\":\"kpi\",\"items\":[{\"label\":\"OEE\"}]}}").isEmpty());
        assertTrue(v("{\"schemaVersion\":1,\"page\":{\"type\":\"crud\","
                + "\"columns\":[{\"key\":\"code\",\"label\":\"编号\"}],"
                + "\"rows\":[[\"CNC-01\"]]}}").isEmpty());
        assertTrue(v("{\"schemaVersion\":1,\"page\":{\"type\":\"form\",\"fields\":[{\"label\":\"x\",\"type\":\"TEXT\"}]}}").isEmpty());
    }

    // ==================== 顶层 / 节点骨架负例 ====================

    /** 缺 schemaVersion / page 必填拒绝。 */
    @Test
    public void missingRequiredTopKeysRejected() {
        List<String> errs = v(SAMPLE.replaceFirst("\\{\"schemaVersion\":1,", "{"));
        assertTrue(errs.toString(), errs.toString().contains("schemaVersion"));
        errs = v("{\"schemaVersion\":1}");
        assertTrue(errs.toString(), errs.toString().contains("page"));
    }

    /** 顶层未知键 / 非法 schemaVersion 值拒绝。 */
    @Test
    public void unknownTopKeyAndBadVersionRejected() {
        List<String> errs = v(sampleReplace("{\"schemaVersion\":1,\"page\":", "{\"schemaVersion\":1,\"extra\":0,\"page\":"));
        assertTrue(errs.toString(), errs.toString().contains("extra"));
        errs = v(sampleReplace("\"schemaVersion\":1", "\"schemaVersion\":2"));
        assertTrue(errs.toString(), errs.toString().contains("schemaVersion"));
        errs = v(sampleReplace("\"schemaVersion\":1", "\"schemaVersion\":\"1\""));
        assertTrue(errs.toString(), errs.toString().contains("schemaVersion"));
    }

    /** JSON 语法错误不抛、逐条回报。 */
    @Test
    public void syntaxErrorReportedNotThrown() {
        List<String> errs = v("{oops");
        assertTrue(!errs.isEmpty());
        errs = v(null);
        assertTrue(!errs.isEmpty());
    }

    /** 未知节点 type / 缺 type / shell 节点未知键拒绝；shell 不嵌套 shell。 */
    @Test
    public void unknownNodeTypeAndUnknownNodeKeyRejected() {
        List<String> errs = v(sampleReplace("\"type\":\"shell\"", "\"type\":\"dashboard\""));
        assertTrue(errs.toString(), errs.toString().contains("page.type"));
        errs = v(sampleReplace("\"type\":\"shell\",", "\"zz\":1,"));
        assertTrue(errs.toString(), errs.toString().contains("page.type"));
        errs = v(sampleReplace("\"title\":\"设备管理\",", "\"title\":\"设备管理\",\"foo\":1,"));
        assertTrue(errs.toString(), errs.toString().contains("page.foo"));
        errs = v(sampleReplace("\"new\":{\"type\":\"form\"", "\"new\":{\"type\":\"shell\""));
        assertTrue(errs.toString(), errs.toString().contains("page.pages.new.type"));
    }

    // ==================== shell nav/pages 负例 ====================

    /** nav 项必须有对应 page；pages 多余键（无 nav 引用）拒绝。 */
    @Test
    public void navPagesBidirectionalMatchEnforced() {
        List<String> errs = v(sampleReplace("{\"id\":\"new\",\"label\":\"新增设备\",\"icon\":\"PLUS\"}",
                "{\"id\":\"ghost\",\"label\":\"幽灵页\",\"icon\":\"PLUS\"}"));
        assertTrue(errs.toString(), errs.toString().contains("ghost"));
        errs = v(sampleReplace(",\"new\":{\"type\":\"form\"", ",\"spare\":{\"type\":\"form\""));
        assertTrue(errs.toString(), errs.toString().contains("spare"));
    }

    /** nav 1-12 项边界：0 项与 13 项拒绝；nav 项未知键拒绝。 */
    @Test
    public void navBoundsAndUnknownKeyRejected() {
        List<String> errs = v(sampleReplace(
                "\"nav\":[{\"id\":\"dash\",\"label\":\"指标总览\",\"icon\":\"setting\"},"
                + "{\"id\":\"list\",\"label\":\"设备台账\",\"icon\":\"EQUIPMENT\"},"
                + "{\"id\":\"new\",\"label\":\"新增设备\",\"icon\":\"PLUS\"}],",
                "\"nav\":[],"));
        assertTrue(errs.toString(), errs.toString().contains("page.nav"));
        StringBuilder thirteen = new StringBuilder();
        for (int i = 0; i < 13; i++) {
            if (i > 0) thirteen.append(',');
            thirteen.append("{\"id\":\"n").append(i).append("\",\"label\":\"页").append(i).append("\"}");
        }
        errs = v(sampleReplace(
                "\"nav\":[{\"id\":\"dash\",\"label\":\"指标总览\",\"icon\":\"setting\"},"
                + "{\"id\":\"list\",\"label\":\"设备台账\",\"icon\":\"EQUIPMENT\"},"
                + "{\"id\":\"new\",\"label\":\"新增设备\",\"icon\":\"PLUS\"}],",
                "\"nav\":[" + thirteen + "],"));
        assertTrue("13 项 nav 应拒绝", !errs.isEmpty());
        errs = v(sampleReplace("\"label\":\"指标总览\",\"icon\":\"setting\"",
                "\"label\":\"指标总览\",\"badge\":3,\"icon\":\"setting\""));
        assertTrue(errs.toString(), errs.toString().contains("page.nav[0].badge"));
    }

    /** icon 白名单：计划样例字面值 dashboard 不在 AstIcon.Type 枚举内——拒绝；小写合法名归一通过。 */
    @Test
    public void iconWhitelistEnforced() {
        List<String> errs = v(sampleReplace("\"icon\":\"setting\"", "\"icon\":\"dashboard\""));
        assertTrue("dashboard 非 AstIcon.Type 枚举名应拒绝", !errs.isEmpty());
        assertTrue(errs.toString(), errs.toString().contains("page.nav[0].icon"));
        errs = v(sampleReplace("\"icon\":\"EQUIPMENT\"", "\"icon\":\"no_such_icon\""));
        assertTrue(!errs.isEmpty());
    }

    // ==================== kpi 负例 ====================

    /** kpi columns 边界：0 与 7 拒绝（合法域 [1,6]）。 */
    @Test
    public void kpiColumnsBoundsEnforced() {
        assertTrue(!v(sampleReplace("\"columns\":3", "\"columns\":7")).isEmpty());
        assertTrue(!v(sampleReplace("\"columns\":3", "\"columns\":0")).isEmpty());
        List<String> errs = v(sampleReplace("\"columns\":3", "\"columns\":7"));
        assertTrue(errs.toString(), errs.toString().contains("columns"));
    }

    /** kpi item：label 必填、未知键拒绝、trend 枚举、delta 可解析数值。 */
    @Test
    public void kpiItemRulesEnforced() {
        List<String> errs = v(sampleReplace("{\"label\":\"OEE\",\"value\":\"86.5\"", "{\"value\":\"86.5\""));
        assertTrue(errs.toString(), errs.toString().contains("items[0].label"));
        errs = v(sampleReplace("\"trend\":\"up\",\"delta\":\"+2.1\"", "\"trend\":\"up\",\"color\":\"red\""));
        assertTrue(errs.toString(), errs.toString().contains("items[0].color"));
        errs = v(sampleReplace("\"trend\":\"up\"", "\"trend\":\"rising\""));
        assertTrue(errs.toString(), errs.toString().contains("trend"));
        errs = v(sampleReplace("\"delta\":\"+2.1\"", "\"delta\":\"约2%\""));
        assertTrue(errs.toString(), errs.toString().contains("delta"));
        errs = v("{\"schemaVersion\":1,\"page\":{\"type\":\"kpi\",\"columns\":3,\"items\":[]}}");
        assertTrue(errs.toString(), errs.toString().contains("items"));
    }

    // ==================== crud 负例 ====================

    /** crud 行长不齐拒绝（行长 = 列数）；非标量单元格拒绝。 */
    @Test
    public void crudRaggedRowAndNonScalarCellRejected() {
        List<String> errs = v(sampleReplace("[\"CNC-02\",\"夹具\",\"停机\"]", "[\"CNC-02\",\"夹具\"]"));
        assertTrue(errs.toString(), errs.toString().contains("rows[1]"));
        errs = v(sampleReplace("[\"CNC-01\",\"主轴\",\"运行\"]", "[\"CNC-01\",\"主轴\",{}]"));
        assertTrue(errs.toString(), errs.toString().contains("rows[0][2]"));
        errs = v(sampleReplace("[\"CNC-01\",\"主轴\",\"运行\"]", "[\"CNC-01\",\"主轴\",null]"));
        assertTrue(errs.toString(), errs.toString().contains("rows[0][2]"));
    }

    /** crud 列/筛选：key 唯一必填、kind 枚举、SELECT 必带非空 options、非 SELECT 带 options 拒绝。 */
    @Test
    public void crudColumnAndFilterRulesEnforced() {
        List<String> errs = v(sampleReplace("{\"key\":\"name\",\"label\":\"名称\"}", "{\"key\":\"code\",\"label\":\"名称\"}"));
        assertTrue(errs.toString(), errs.toString().contains("columns[1].key"));
        errs = v(sampleReplace("{\"key\":\"code\",\"label\":\"编号\",\"kind\":\"TEXT\"}",
                "{\"key\":\"code\",\"label\":\"编号\",\"kind\":\"TEXT\",\"options\":[\"x\"]}"));
        assertTrue(errs.toString(), errs.toString().contains("options"));
        errs = v(sampleReplace("{\"key\":\"status\",\"label\":\"状态\",\"kind\":\"SELECT\",\"options\":[\"运行\",\"停机\"]}",
                "{\"key\":\"status\",\"label\":\"状态\",\"kind\":\"SELECT\"}"));
        assertTrue("SELECT 缺 options 应拒绝", !errs.isEmpty());
        errs = v(sampleReplace("{\"key\":\"status\",\"label\":\"状态\",\"kind\":\"SELECT\",\"options\":[\"运行\",\"停机\"]}",
                "{\"key\":\"status\",\"label\":\"状态\",\"kind\":\"SELECT\",\"options\":[]}"));
        assertTrue("SELECT 空 options 应拒绝", !errs.isEmpty());
        errs = v(sampleReplace("\"kind\":\"TEXT\"", "\"kind\":\"RADIO\""));
        assertTrue(errs.toString(), errs.toString().contains("kind"));
    }

    // ==================== form 透传 ====================

    /** form 节点非法字段经 DynamicFormSchema 透传，且拼本层路径前缀（page.form.fields[i]: ...）。 */
    @Test
    public void formErrorsPassedThroughWithPathPrefix() {
        List<String> errs = v(sampleReplace(
                "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"报修原因\",\"type\":\"TEXT\"}]}",
                "\"form\":{\"type\":\"form\",\"fields\":[{\"type\":\"TEXT\"}]}"));
        assertTrue(errs.toString(), errs.toString().contains("page.form.fields[0]"));
        assertTrue(errs.toString(), errs.toString().contains("label"));
        errs = v(sampleReplace(
                "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"报修原因\",\"type\":\"TEXT\"}]}",
                "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"报修原因\",\"type\":\"BOGUS\"}]}"));
        assertTrue(errs.toString(), errs.toString().contains("page.form.fields[0]"));
        errs = v(sampleReplace(
                "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"报修原因\",\"type\":\"TEXT\"}]}",
                "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"x\",\"type\":\"TEXT\",\"foo\":1}]}"));
        assertTrue(errs.toString(), errs.toString().contains("page.form.fields[0]"));
        assertTrue(errs.toString(), errs.toString().contains("foo"));
        errs = v(sampleReplace(
                "\"new\":{\"type\":\"form\",\"fields\":["
                + "{\"label\":\"设备编号\",\"type\":\"TEXT\",\"required\":true,\"regex\":\"^CNC-\\\\d+$\"},",
                "\"new\":{\"type\":\"form\",\"fields\":["
                + "{\"label\":\"设备编号\",\"type\":\"TEXT\",\"regex\":\"(\"},"));
        assertTrue("pages 内 form 的非法 regex 透传", errs.toString().contains("page.pages.new.fields[0]"));
    }

    /** form 节点 fields 缺失与非数组分报两种错误（四点八#5）——路径精确到 .fields，文案可区分。 */
    @Test
    public void formFieldsMissingAndNonArrayReportedSeparately() {
        List<String> missing = v(sampleReplace(
                "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"报修原因\",\"type\":\"TEXT\"}]}",
                "\"form\":{\"type\":\"form\"}"));
        assertTrue("fields 缺失应恰报一处: " + missing, missing.size() == 1);
        assertTrue(missing.get(0), missing.get(0).startsWith("page.form.fields: ") && missing.get(0).contains("必填"));
        List<String> nonArray = v(sampleReplace(
                "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"报修原因\",\"type\":\"TEXT\"}]}",
                "\"form\":{\"type\":\"form\",\"fields\":\"nope\"}"));
        assertTrue("fields 非数组应恰报一处: " + nonArray, nonArray.size() == 1);
        assertTrue(nonArray.get(0), nonArray.get(0).startsWith("page.form.fields: ") && nonArray.get(0).contains("数组"));
        assertTrue("两种错误文案应可区分", !missing.get(0).equals(nonArray.get(0)));
    }

    // ==================== toJson 往返 ====================

    /** toJson：合法性保持、幂等（规范化不动点）、icon 归一大写、结构保真。 */
    @Test
    @SuppressWarnings("unchecked")
    public void toJsonRoundtripCanonical() {
        String canonical = PageSchema.toJson(SAMPLE);
        assertTrue("规范化输出应保持合法: " + PageSchema.validate(canonical),
                PageSchema.validate(canonical).isEmpty());
        assertTrue("toJson 幂等（不动点）", PageSchema.toJson(canonical).equals(canonical));
        assertTrue("icon 归一为大写枚举名: " + canonical, canonical.contains("\"icon\":\"SETTING\""));
        Map<String, Object> back = (Map<String, Object>) MiniJson.parse(canonical);
        assertEquals(Double.valueOf(1), back.get("schemaVersion"));
        Map<String, Object> page = (Map<String, Object>) back.get("page");
        assertEquals("shell", page.get("type"));
        List<Object> nav = (List<Object>) page.get("nav");
        assertEquals(3, nav.size());
        Map<String, Object> pages = (Map<String, Object>) page.get("pages");
        assertEquals("nav id 与 pages 键保真", true, pages.containsKey("dash") && pages.containsKey("list") && pages.containsKey("new"));
        Map<String, Object> listPage = (Map<String, Object>) pages.get("list");
        List<Object> rows = (List<Object>) listPage.get("rows");
        assertEquals(2, rows.size());
        Map<String, Object> shellForm = (Map<String, Object>) page.get("form");
        assertEquals("form", shellForm.get("type"));
        List<Object> formFields = (List<Object>) shellForm.get("fields");
        assertEquals(1, formFields.size());
        // 单页免壳样例的规范化往返
        String single = "{\"schemaVersion\":1,\"page\":{\"type\":\"kpi\",\"items\":[{\"label\":\"OEE\"}]}}";
        assertTrue(PageSchema.validate(PageSchema.toJson(single)).isEmpty());
    }

    /** toJson 对非法输入 IAE（残余问题显式暴露，不静默产出伪规范形）。 */
    @Test
    public void toJsonRejectsInvalid() {
        try {
            PageSchema.toJson(sampleReplace("\"columns\":3", "\"columns\":9"));
            fail("非法输入应抛 IAE");
        } catch (IllegalArgumentException expected) { /* ok */ }
    }

    /** build 对非法输入 IAE（validate 前置段——数据层可测，不触 EDT/组件）。 */
    @Test
    public void buildRejectsInvalidBeforeTouchingComponents() {
        try {
            PageSchema.build(sampleReplace("\"columns\":3", "\"columns\":7"));
            fail("非法输入 build 应抛 IAE");
        } catch (IllegalArgumentException expected) { /* ok */ }
        try {
            PageSchema.build("{\"schemaVersion\":1}");
            fail("结构残缺 build 应抛 IAE");
        } catch (IllegalArgumentException expected) { /* ok */ }
    }
}
