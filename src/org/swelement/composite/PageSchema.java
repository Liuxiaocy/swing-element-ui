package org.swelement.composite;

import org.swelement.framework.util.MiniJson;
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.DynamicFormSchema;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * 封闭词汇表页面 schema（Agent-Ready Phase 4 · R11 · D5/D6/D7）——
 * 「一句话→JSON→页面→可运行应用」的契约层：模型按本类词汇表产出 JSON，
 * {@link #validate} 严格校验（未知键/未知 type 一律拒绝，错误消息
 * {@code "<jsonPath>: <原因>"} 逐路径可回喂，绝不静默降级），合法后
 * {@link #build} 组装既有聚合组件，{@link #toJson} 输出规范化形式。
 *
 * <h3>词汇表 v1（四个节点类型）</h3>
 * <pre>
 * {"schemaVersion":1,"page":{
 *   "type":"shell",
 *   "title":"设备管理",
 *   "nav":[{"id":"dash","label":"指标总览","icon":"SETTING"},   // icon 取值见 AstIcon.Type（大小写不敏感）
 *          {"id":"list","label":"设备台账"}],
 *   "pages":{
 *     "dash":{"type":"kpi","columns":3,"items":[                // columns∈[1,6] 缺省 3
 *       {"label":"OEE","value":"86.5","unit":"%","trend":"up","delta":"+2.1"}]},
 *     "list":{"type":"crud","title":"设备台账",
 *       "columns":[{"key":"code","label":"编号"},...],           // key 唯一；label 显示名
 *       "filters":[{"key":"code","label":"编号","kind":"TEXT"},
 *                  {"key":"status","label":"状态","kind":"SELECT","options":["运行","停机"]}],
 *       "rows":[["CNC-01","主轴","运行"],...]},                  // 行长 = 列数；单元格标量
 *     "new":{"type":"form","fields":[...DynamicFormSchema 原样契约...]}}
 *   ,"form":{"type":"form","fields":[...]}}}                    // shell 级附属表单（可选）
 * </pre>
 *
 * <h3>节点规则</h3>
 * <ul>
 *   <li><b>顶层</b>：仅 {@code schemaVersion}(必填，=1) 与 {@code page}(必填) 两键；
 *       page.type ∈ shell/kpi/crud/form（单页免壳直出）</li>
 *   <li><b>shell</b>：title 必填非空；nav 1-12 项（id 唯一非空、label 非空、icon 白名单）；
 *       pages 1-12 项且每项为 kpi/crud/form 之一（不嵌套 shell）；nav↔pages 双向匹配
 *       （nav 项必须有对应 page，pages 多余键拒绝）；form 可选（附属表单）</li>
 *   <li><b>kpi</b>：columns∈[1,6] 缺省 3；items ≥1，每项 label 必填，
 *       value/unit 可选字符串、trend∈up/down/flat（v1 仅校验，build 不渲染——
 *       与 KpiCardSpec.trend 迷你图 API 不同构）、delta 可解析带符号数值</li>
 *   <li><b>crud</b>：columns ≥1（key/label 必填非空、key 唯一）；filters 可选
 *       （kind∈TEXT/SELECT/DATE/NUMBER；SELECT 必带非空 options、非 SELECT 禁 options）；
 *       rows 每行长 = 列数、单元格为标量</li>
 *   <li><b>form</b>：字段结构原样复用 {@link DynamicFormSchema} 契约与校验，
 *       其错误消息拼本层路径前缀（如 {@code page.form.fields[2]: ...}）</li>
 * </ul>
 *
 * <h3>分层</h3>
 * 校验层（validate/toJson 及其辅助）零 Swing 触碰——纯 MiniJson+集合+DynamicFormSchema
 * 委托，icon 白名单以枚举名快照内嵌（selfCheck 校验与 {@link AstIcon.Type} 同步），
 * 由此 JUnit 数据层测试不触 EDT；组件组装仅存在于 build 段。
 *
 * <h3>用法</h3>
 * <pre>
 * List&lt;String&gt; errs = PageSchema.validate(json);      // 空 = 合法，否则逐行回喂模型
 * if (errs.isEmpty()) {
 *     JComponent page = PageSchema.build(json);         // 建议 EDT 上调用
 *     String canonical = PageSchema.toJson(json);       // 规范化（幂等）
 * }
 * </pre>
 *
 * @see DynamicFormSchema
 * @see AstShellPage
 * @see AstKpiBoard
 * @see AstCrudPage
 */
public final class PageSchema {
    private PageSchema() {
    }

    /** 当前词汇表版本（schemaVersion 必填且必须等于此值）。 */
    public static final int SCHEMA_VERSION = 1;

    /** kpi 墙列数缺省值（缺省时 columns 键可省）。 */
    static final int DEFAULT_KPI_COLUMNS = 3;

    /** crud 列宽缺省值（v1 词汇表无 width 键；AstTableColumn 要求 ≥24）。 */
    static final int DEFAULT_COLUMN_WIDTH = 120;

    /** nav/pages 条目数边界。 */
    static final int MIN_NAV = 1, MAX_NAV = 12;

    /** 节点类型全集（page.type 合法域）。 */
    private static final Set<String> NODE_TYPES = allowedKeys("shell", "kpi", "crud", "form");

    /** pages 项类型域（shell 不嵌套 shell——v1 边界）。 */
    private static final Set<String> PAGE_NODE_TYPES = allowedKeys("kpi", "crud", "form");

    /** kpi trend 合法域。 */
    private static final Set<String> TRENDS = allowedKeys("up", "down", "flat");

    /** 筛选 kind 合法域（与 AstFilterBar.FilterFieldSpec.Type 同名同集；build 经 valueOf 消费）。 */
    private static final Set<String> FILTER_KINDS = allowedKeys("TEXT", "SELECT", "DATE", "NUMBER");

    /**
     * icon 白名单——{@link AstIcon.Type} 枚举名快照（grep 于 2026-10-29，87 项；
     * 2026-11-03 同步 AI/Agent 10 项 + 通用补充 15 项 = 112 项）。
     * 校验层不加载 Swing 类，快照与枚举的同步由 selfCheck 断言兜底。
     */
    static final Set<String> ICON_NAMES = allowedKeys(
            "CHECK", "CLOSE", "ARROW_UP", "ARROW_DOWN", "ARROW_LEFT", "ARROW_RIGHT",
            "PLUS", "MINUS", "SEARCH", "INFO", "SUCCESS", "WARNING", "ERROR",
            "SETTING", "USER", "EYE", "REFRESH", "EDIT", "DELETE", "EYE_OFF", "BACK",
            "CALENDAR", "CLOCK", "STAR", "STAR_FILLED", "BELL", "MESSAGE", "MORE",
            "MENU", "LINK", "LOCATION", "PHONE", "CAMERA", "COLLECTION", "UPLOAD",
            "DOWNLOAD", "LOCK", "UNLOCK", "SORT", "FILTER_FILLED", "FULL_SCREEN",
            "COPY", "SHARE", "PRINT", "CIRCLE_CHECK", "CIRCLE_CLOSE", "CIRCLE_WARNING",
            "CIRCLE_INFO", "QUESTION", "LOADING", "CARET_UP", "CARET_DOWN",
            "CARET_LEFT", "CARET_RIGHT", "CHEVRON_UP", "CHEVRON_DOWN", "CHEVRON_LEFT",
            "CHEVRON_RIGHT", "DOUBLE_CHEVRON_LEFT", "DOUBLE_CHEVRON_RIGHT",
            "DELETE_FILLED", "EQUIPMENT", "RUN", "STOP", "IDLE", "DOWN", "MAINTENANCE",
            "WAFER", "DIE", "CASSETTE", "LOT", "MATERIAL", "WAREHOUSE", "TEMPERATURE",
            "PRESSURE", "FLOW", "POWER", "RECIPE", "THICKNESS", "SPLIT", "MERGE",
            "BYPASS", "REWORK", "BARCODE", "QRCODE", "SCAN", "ROUTE", "TRAVEL_CARD",
            "ROBOT", "BRAIN", "SPARKLES", "CHAT_AI", "TERMINAL", "CPU", "GRAPH",
            "MICROPHONE", "SEND", "LIGHTNING",
            "FILE", "FOLDER", "SAVE", "UNDO", "REDO", "PLAY", "PAUSE",
            "ZOOM_IN", "ZOOM_OUT", "VOLUME", "VOLUME_OFF", "USER_GROUP", "HEART",
            "SHIELD", "CODE");

    // ==================== 公共签名 ====================

    /**
     * 校验页面 JSON（不抛；空 = 合法）。
     *
     * @param json JSON 文本（null/语法错误均回报为错误，不抛）
     * @return 错误列表，每条形如 {@code "<jsonPath>: <原因>"}（可直接逐行回喂模型）
     */
    public static List<String> validate(String json) {
        List<String> errs = new ArrayList<String>();
        Object root;
        try {
            root = MiniJson.parse(json);
        } catch (IllegalArgumentException e) {
            errs.add("JSON 语法错误: " + e.getMessage());
            return errs;
        }
        if (!(root instanceof Map)) {
            errs.add("顶层必须是 JSON 对象 {\"schemaVersion\":1,\"page\":{...}}");
            return errs;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> top = (Map<String, Object>) root;
        checkKeys(top, "", allowedKeys("schemaVersion", "page"), errs);
        Object version = top.get("schemaVersion");
        if (!(version instanceof Number) || ((Number) version).doubleValue() != SCHEMA_VERSION) {
            errs.add("schemaVersion: 必须为 " + SCHEMA_VERSION + "（当前词汇表版本）");
        }
        Object page = top.get("page");
        if (!(page instanceof Map)) {
            errs.add("page: page 节点必填且必须是对象");
            return errs;
        }
        validateNode((Map<String, Object>) page, "page", NODE_TYPES, errs);
        return errs;
    }

    /**
     * 规范化输出（键序固定、icon/type 归一、缺省不显式展开）；幂等（不动点）。
     *
     * @param json 合法页面 JSON
     * @return 规范化 JSON 文本
     * @throws IllegalArgumentException 输入未通过 {@link #validate}（残余问题显式暴露）
     */
    public static String toJson(String json) {
        List<String> errs = validate(json);
        if (!errs.isEmpty()) throw new IllegalArgumentException(errs.get(0));
        @SuppressWarnings("unchecked")
        Map<String, Object> top = (Map<String, Object>) MiniJson.parse(json);
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("schemaVersion", Double.valueOf(SCHEMA_VERSION));
        out.put("page", canonicalPage((Map<String, Object>) top.get("page")));
        return MiniJson.write(out);
    }

    /**
     * 组装页面组件（合法前提下；残余问题 IAE）。建议 EDT 调用（组装真实 Swing 组件；
     * selfCheck 即以 invokeAndWait 包裹验证）。
     *
     * @param json 合法页面 JSON
     * @return shell → {@link AstShellPage}（带附属表单时为下挂组合容器）；
     *         kpi → {@link AstKpiBoard}；crud → {@link AstCrudPage}（有 title 时外包
     *         {@link AstSectionCard}）；form → {@link AstDynamicForm}
     * @throws IllegalArgumentException 输入未通过 {@link #validate}（首错附总数）
     */
    public static JComponent build(String json) {
        List<String> errs = validate(json);
        if (!errs.isEmpty()) {
            throw new IllegalArgumentException("PageSchema 校验失败（共 " + errs.size() + " 处）: "
                    + errs.get(0) + (errs.size() > 1 ? " 等" : ""));
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> top = (Map<String, Object>) MiniJson.parse(json);
        return buildNode((Map<String, Object>) top.get("page"));
    }

    // ==================== 校验层（零 Swing） ====================

    /** 节点分发校验：type 必填且在允许域内，按类型走各自规则。 */
    private static void validateNode(Map<String, Object> node, String path, Set<String> allowedTypes,
                                     List<String> errs) {
        Object type = node.get("type");
        if (!(type instanceof String) || ((String) type).trim().isEmpty()) {
            errs.add(path + ".type: 节点 type 必填（" + allowedTypes + "）");
            return;
        }
        String t = (String) type;
        if (!allowedTypes.contains(t)) {
            errs.add(path + ".type: 未知 type \"" + t + "\"（" + allowedTypes + "）");
            return;
        }
        if ("shell".equals(t)) validateShell(node, path, errs);
        else if ("kpi".equals(t)) validateKpi(node, path, errs);
        else if ("crud".equals(t)) validateCrud(node, path, errs);
        else validateFormNode(node, path, errs);
    }

    /** shell：title/nav/pages 必填 + form 可选 + nav↔pages 双向匹配。 */
    private static void validateShell(Map<String, Object> node, String path, List<String> errs) {
        checkKeys(node, path, allowedKeys("type", "title", "nav", "pages", "form"), errs);
        requireNonEmptyString(node.get("title"), path + ".title", errs);
        Object nav = node.get("nav");
        Set<String> ids = new HashSet<String>();
        boolean navOk = nav instanceof List;
        if (!navOk) {
            errs.add(path + ".nav: nav 必填且必须是数组（" + MIN_NAV + "-" + MAX_NAV + " 项）");
        } else {
            List<?> items = (List<?>) nav;
            if (items.size() < MIN_NAV || items.size() > MAX_NAV) {
                errs.add(path + ".nav: nav 须 " + MIN_NAV + "-" + MAX_NAV + " 项（当前 "
                        + items.size() + "）");
            }
            for (int i = 0; i < items.size(); i++) {
                String at = path + ".nav[" + i + "]";
                if (!(items.get(i) instanceof Map)) {
                    errs.add(at + ": nav 项必须是对象");
                    continue;
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> it = (Map<String, Object>) items.get(i);
                checkKeys(it, at, allowedKeys("id", "label", "icon"), errs);
                Object id = it.get("id");
                requireNonEmptyString(id, at + ".id", errs);
                if (id instanceof String) {
                    if (!ids.add((String) id)) errs.add(at + ".id: nav id 重复 \"" + id + "\"");
                }
                requireNonEmptyString(it.get("label"), at + ".label", errs);
                Object icon = it.get("icon");
                if (icon != null) {
                    String up = icon instanceof String ? ((String) icon).trim().toUpperCase(Locale.ROOT) : null;
                    if (up == null || !ICON_NAMES.contains(up)) {
                        errs.add(at + ".icon: 非法 icon \"" + icon + "\"（白名单见 AstIcon.Type，大小写不敏感）");
                    }
                }
            }
        }
        Object pages = node.get("pages");
        if (!(pages instanceof Map)) {
            errs.add(path + ".pages: pages 必填且必须是对象（" + MIN_NAV + "-" + MAX_NAV + " 项）");
        } else {
            @SuppressWarnings("unchecked")
            Map<String, Object> pm = (Map<String, Object>) pages;
            if (pm.size() < MIN_NAV || pm.size() > MAX_NAV) {
                errs.add(path + ".pages: pages 须 " + MIN_NAV + "-" + MAX_NAV + " 项（当前 "
                        + pm.size() + "）");
            }
            for (Map.Entry<String, Object> e : pm.entrySet()) {
                String at = path + ".pages." + e.getKey();
                if (!(e.getValue() instanceof Map)) {
                    errs.add(at + ": 页节点必须是对象");
                    continue;
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> child = (Map<String, Object>) e.getValue();
                validateNode(child, at, PAGE_NODE_TYPES, errs);
                if (navOk && !ids.contains(e.getKey())) {
                    errs.add(at + ": 多余页（无 nav 项引用）");
                }
            }
            if (navOk) {
                for (String id : ids) {
                    if (!pm.containsKey(id)) {
                        errs.add(path + ".nav: id \"" + id + "\" 无对应 page");
                    }
                }
            }
        }
        Object form = node.get("form");
        if (form != null) {
            if (!(form instanceof Map)) {
                errs.add(path + ".form: form 节点必须是对象");
            } else {
                validateFormNode((Map<String, Object>) form, path + ".form", errs);
            }
        }
    }

    /** kpi：columns∈[1,6] 缺省 3；items ≥1，label 必填，value/unit/trend/delta 可选。 */
    private static void validateKpi(Map<String, Object> node, String path, List<String> errs) {
        checkKeys(node, path, allowedKeys("type", "columns", "items"), errs);
        Object cols = node.get("columns");
        if (cols != null && !(cols instanceof Number && ((Number) cols).doubleValue() >= 1
                && ((Number) cols).doubleValue() <= 6
                && ((Number) cols).doubleValue() == Math.rint(((Number) cols).doubleValue()))) {
            errs.add(path + ".columns: columns 必须为 1-6 的整数（缺省 " + DEFAULT_KPI_COLUMNS + "）");
        }
        Object items = node.get("items");
        if (!(items instanceof List)) {
            errs.add(path + ".items: items 必填且必须是数组");
            return;
        }
        List<?> list = (List<?>) items;
        if (list.isEmpty()) {
            errs.add(path + ".items: items 至少 1 项");
        }
        for (int i = 0; i < list.size(); i++) {
            String at = path + ".items[" + i + "]";
            if (!(list.get(i) instanceof Map)) {
                errs.add(at + ": 指标项必须是对象");
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> it = (Map<String, Object>) list.get(i);
            checkKeys(it, at, allowedKeys("label", "value", "unit", "trend", "delta"), errs);
            requireNonEmptyString(it.get("label"), at + ".label", errs);
            Object v = it.get("value");
            if (v != null && !(v instanceof String)) errs.add(at + ".value: value 必须是字符串");
            Object u = it.get("unit");
            if (u != null && !(u instanceof String)) errs.add(at + ".unit: unit 必须是字符串");
            Object trend = it.get("trend");
            if (trend != null && !(trend instanceof String && TRENDS.contains(trend))) {
                errs.add(at + ".trend: trend 必须为 " + TRENDS + "（当前 \"" + trend + "\"）");
            }
            Object delta = it.get("delta");
            if (delta != null) {
                String why = delta instanceof String ? parseSignedDouble((String) delta) : "必须是字符串";
                if (why != null) errs.add(at + ".delta: delta 须可解析为带符号数值（如 \"+2.1\"）: " + why);
            }
        }
    }

    /** crud：columns ≥1（key 唯一）；filters kind 枚举 + SELECT options 规则；rows 行长/标量。 */
    private static void validateCrud(Map<String, Object> node, String path, List<String> errs) {
        checkKeys(node, path, allowedKeys("type", "title", "columns", "filters", "rows"), errs);
        Object title = node.get("title");
        if (title != null && !(title instanceof String && !((String) title).trim().isEmpty())) {
            errs.add(path + ".title: title 必须是非空字符串");
        }
        Object columns = node.get("columns");
        if (!(columns instanceof List) || ((List<?>) columns).isEmpty()) {
            errs.add(path + ".columns: columns 必填且为非空数组");
            return;
        }
        List<?> cols = (List<?>) columns;
        Set<String> keys = new HashSet<String>();
        for (int i = 0; i < cols.size(); i++) {
            String at = path + ".columns[" + i + "]";
            if (!(cols.get(i) instanceof Map)) {
                errs.add(at + ": 列必须是对象");
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> c = (Map<String, Object>) cols.get(i);
            checkKeys(c, at, allowedKeys("key", "label"), errs);
            Object key = c.get("key");
            requireNonEmptyString(key, at + ".key", errs);
            if (key instanceof String && !keys.add((String) key)) {
                errs.add(at + ".key: 列 key 重复 \"" + key + "\"");
            }
            requireNonEmptyString(c.get("label"), at + ".label", errs);
        }
        Object filters = node.get("filters");
        if (filters != null) {
            if (!(filters instanceof List)) {
                errs.add(path + ".filters: filters 必须是数组");
            } else {
                Set<String> fkeys = new HashSet<String>();
                List<?> fl = (List<?>) filters;
                for (int i = 0; i < fl.size(); i++) {
                    String at = path + ".filters[" + i + "]";
                    if (!(fl.get(i) instanceof Map)) {
                        errs.add(at + ": 筛选项必须是对象");
                        continue;
                    }
                    @SuppressWarnings("unchecked")
                    Map<String, Object> f = (Map<String, Object>) fl.get(i);
                    checkKeys(f, at, allowedKeys("key", "label", "kind", "options"), errs);
                    Object key = f.get("key");
                    requireNonEmptyString(key, at + ".key", errs);
                    if (key instanceof String && !fkeys.add((String) key)) {
                        errs.add(at + ".key: 筛选 key 重复 \"" + key + "\"");
                    }
                    requireNonEmptyString(f.get("label"), at + ".label", errs);
                    Object kind = f.get("kind");
                    boolean isSelect = kind instanceof String && "SELECT".equals(kind);
                    if (!(kind instanceof String) || !FILTER_KINDS.contains(kind)) {
                        errs.add(at + ".kind: kind 必须为 " + FILTER_KINDS + "（当前 \"" + kind + "\"）");
                    }
                    Object opts = f.get("options");
                    if (isSelect) {
                        boolean ok = opts instanceof List && !((List<?>) opts).isEmpty();
                        if (!ok) {
                            errs.add(at + ".options: kind=SELECT 必须携带非空字符串数组 options");
                        } else if (!allStrings((List<?>) opts)) {
                            errs.add(at + ".options: options 元素必须是字符串");
                        }
                    } else if (opts != null) {
                        errs.add(at + ".options: 仅 kind=SELECT 允许 options");
                    }
                }
            }
        }
        Object rows = node.get("rows");
        if (!(rows instanceof List)) {
            errs.add(path + ".rows: rows 必填且必须是数组");
            return;
        }
        for (int i = 0; i < ((List<?>) rows).size(); i++) {
            String at = path + ".rows[" + i + "]";
            Object row = ((List<?>) rows).get(i);
            if (!(row instanceof List)) {
                errs.add(at + ": 行必须是数组");
                continue;
            }
            List<?> cells = (List<?>) row;
            if (cells.size() != cols.size()) {
                errs.add(at + ": 行长 " + cells.size() + " != 列数 " + cols.size());
            }
            for (int j = 0; j < cells.size(); j++) {
                Object cell = cells.get(j);
                if (!(cell instanceof String || cell instanceof Number || cell instanceof Boolean)) {
                    errs.add(at + "[" + j + "]: 单元格必须是标量（字符串/数值/布尔）");
                }
            }
        }
    }

    /**
     * form 节点：字段原样委托 {@link DynamicFormSchema}（其错误消息拼本层路径前缀，
     * 形如 {@code page.form.fields[2]: label 必填且非空}）。
     */
    private static void validateFormNode(Map<String, Object> node, String path, List<String> errs) {
        checkKeys(node, path, allowedKeys("type", "fields"), errs);
        Object type = node.get("type");
        if (!"form".equals(type)) {
            errs.add(path + ".type: form 节点 type 必须为 \"form\"");
        }
        Object fields = node.get("fields");
        // fields 缺失/非数组分报两种错误（四点八#5，与 nav 错误索引精度同族）：
        // 路径精确到 <path>.fields，且「缺失」与「类型错」文案可区分，模型回喂可定位
        if (fields == null) {
            errs.add(path + ".fields: fields 必填（form 节点缺失 fields 键）");
        } else if (!(fields instanceof List)) {
            errs.add(path + ".fields: fields 必须是数组（当前 " + jsonKind(fields) + "）");
        } else {
            Map<String, Object> wrapped = new LinkedHashMap<String, Object>();
            wrapped.put("fields", fields);
            for (String e : DynamicFormSchema.validate(MiniJson.write(wrapped))) {
                errs.add(prefixFormErr(path, e));
            }
        }
    }

    /** DFS 错误 → 本层路径：fields[i] 段改写为 {@code <path>.fields[i]: <原因>}，其余挂 {@code <path>:}。 */
    private static String prefixFormErr(String path, String err) {
        if (err.startsWith("fields[") && err.indexOf("] ") > 0) {
            int i = err.indexOf("] ");
            return path + "." + err.substring(0, i + 1) + ": " + err.substring(i + 2);
        }
        return path + ": " + err;
    }

    /** 未知键逐个回报（封闭词汇表：一律拒绝）。 */
    private static void checkKeys(Map<String, Object> m, String path, Set<String> allowed, List<String> errs) {
        for (String k : m.keySet()) {
            if (!allowed.contains(k)) errs.add(path + (path.isEmpty() ? "" : ".") + k + ": 未知键 \"" + k + "\"（允许: " + allowed + "）");
        }
    }

    private static void requireNonEmptyString(Object v, String at, List<String> errs) {
        if (!(v instanceof String) || ((String) v).trim().isEmpty()) {
            errs.add(at + ": 必填且为非空字符串");
        }
    }

    private static boolean allStrings(List<?> list) {
        for (Object o : list) if (!(o instanceof String)) return false;
        return true;
    }

    /** 解析后 JSON 值的种类名（错误消息「当前 对象/字符串/…」回显用）。 */
    private static String jsonKind(Object v) {
        if (v instanceof Map) return "对象";
        if (v instanceof List) return "数组";
        if (v instanceof String) return "字符串";
        if (v instanceof Number) return "数值";
        if (v instanceof Boolean) return "布尔";
        return v.getClass().getSimpleName();
    }

    /** 带符号数值解析（"+2.1"/"-1.5"/"2.1"）；返回 null=合法，否则原因。 */
    private static String parseSignedDouble(String s) {
        try {
            double d = Double.parseDouble(s.trim());
            if (Double.isNaN(d) || Double.isInfinite(d)) return "非有限数值";
            return null;
        } catch (NumberFormatException e) {
            return "\"" + s + "\"";
        }
    }

    // ==================== 规范化层（零 Swing） ====================

    /** 页节点 → 规范形（固定键序；icon 大写归一；form 字段委托 DynamicFormSchema 规范化）。 */
    private static Map<String, Object> canonicalPage(Map<String, Object> node) {
        String type = (String) node.get("type");
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("type", type);
        if ("shell".equals(type)) {
            m.put("title", node.get("title"));
            List<Object> nav = new ArrayList<Object>();
            for (Object o : (List<?>) node.get("nav")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> it = (Map<String, Object>) o;
                Map<String, Object> n = new LinkedHashMap<String, Object>();
                n.put("id", it.get("id"));
                n.put("label", it.get("label"));
                if (it.get("icon") != null) {
                    n.put("icon", ((String) it.get("icon")).trim().toUpperCase(Locale.ROOT));
                }
                nav.add(n);
            }
            m.put("nav", nav);
            Map<String, Object> pages = new LinkedHashMap<String, Object>();
            for (Map.Entry<String, Object> e : ((Map<String, Object>) node.get("pages")).entrySet()) {
                pages.put(e.getKey(), canonicalPage((Map<String, Object>) e.getValue()));
            }
            m.put("pages", pages);
            if (node.get("form") != null) m.put("form", canonicalPage((Map<String, Object>) node.get("form")));
        } else if ("kpi".equals(type)) {
            if (node.get("columns") != null) m.put("columns", node.get("columns"));
            List<Object> items = new ArrayList<Object>();
            for (Object o : (List<?>) node.get("items")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> it = (Map<String, Object>) o;
                Map<String, Object> n = new LinkedHashMap<String, Object>();
                n.put("label", it.get("label"));
                if (it.get("value") != null) n.put("value", it.get("value"));
                if (it.get("unit") != null) n.put("unit", it.get("unit"));
                if (it.get("trend") != null) n.put("trend", it.get("trend"));
                if (it.get("delta") != null) n.put("delta", it.get("delta"));
                items.add(n);
            }
            m.put("items", items);
        } else if ("crud".equals(type)) {
            if (node.get("title") != null) m.put("title", node.get("title"));
            List<Object> cols = new ArrayList<Object>();
            for (Object o : (List<?>) node.get("columns")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> c = (Map<String, Object>) o;
                Map<String, Object> n = new LinkedHashMap<String, Object>();
                n.put("key", c.get("key"));
                n.put("label", c.get("label"));
                cols.add(n);
            }
            m.put("columns", cols);
            if (node.get("filters") != null) {
                List<Object> fs = new ArrayList<Object>();
                for (Object o : (List<?>) node.get("filters")) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> f = (Map<String, Object>) o;
                    Map<String, Object> n = new LinkedHashMap<String, Object>();
                    n.put("key", f.get("key"));
                    n.put("label", f.get("label"));
                    n.put("kind", f.get("kind"));
                    if (f.get("options") != null) n.put("options", f.get("options"));
                    fs.add(n);
                }
                m.put("filters", fs);
            }
            m.put("rows", node.get("rows"));
        } else {
            m.put("fields", canonicalFields(node.get("fields")));
        }
        return m;
    }

    /** form 字段列表规范化：委托 DynamicFormSchema（键序/type 归一/缺省省略）。 */
    private static List<Object> canonicalFields(Object fields) {
        Map<String, Object> wrapped = new LinkedHashMap<String, Object>();
        wrapped.put("fields", fields);
        String canonical = DynamicFormSchema.toJson(DynamicFormSchema.fromJson(MiniJson.write(wrapped)));
        @SuppressWarnings("unchecked")
        Map<String, Object> back = (Map<String, Object>) MiniJson.parse(canonical);
        @SuppressWarnings("unchecked")
        List<Object> out = (List<Object>) back.get("fields");
        return out;
    }

    // ==================== build 层（组件组装；建议 EDT） ====================

    /** 页节点分发组装（validate 已保证结构合法，残余问题 IAE）。 */
    private static JComponent buildNode(Map<String, Object> node) {
        String type = (String) node.get("type");
        if ("shell".equals(type)) return buildShell(node);
        if ("kpi".equals(type)) return buildKpi(node);
        if ("crud".equals(type)) return buildCrud(node);
        return buildFormNode(node);
    }

    private static JComponent buildShell(Map<String, Object> node) {
        AstShellPage shell = new AstShellPage();
        shell.setTitle((String) node.get("title"));
        List<AstShellPage.NavItem> items = new ArrayList<AstShellPage.NavItem>();
        @SuppressWarnings("unchecked")
        Map<String, Object> pages = (Map<String, Object>) node.get("pages");
        for (Object o : (List<?>) node.get("nav")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> it = (Map<String, Object>) o;
            String id = (String) it.get("id");
            AstShellPage.NavItem ni = new AstShellPage.NavItem(id, (String) it.get("label"),
                    buildNode((Map<String, Object>) pages.get(id)));
            if (it.get("icon") != null) {
                ni.icon(AstIcon.Type.valueOf(((String) it.get("icon")).trim().toUpperCase(Locale.ROOT)));
            }
            items.add(ni);
        }
        shell.setNav(items);   // 自动落 DFS 首页
        if (node.get("form") != null) {
            // shell 级附属表单：内容区下方下挂（不虚构 nav 项——词汇表外零发明）。
            // SOUTH 带内按 preferred 宽度居中（GridBagLayout 缺省约束）——Task 2 渲染
            // 实证 BorderLayout.CENTER 会把输入框拉满整幅至窗口右缘（零右边距，
            // 且横跨侧栏下方与内容栅格脱节），居中后两侧留白对称（W1 单点裁定）
            JComponent form = buildFormNode((Map<String, Object>) node.get("form"));
            JPanel wrap = new JPanel(new java.awt.BorderLayout());
            wrap.add(shell, java.awt.BorderLayout.CENTER);
            JPanel south = new JPanel(new java.awt.GridBagLayout());
            south.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
            south.add(form, new java.awt.GridBagConstraints());
            wrap.add(south, java.awt.BorderLayout.SOUTH);
            return wrap;
        }
        return shell;
    }

    private static JComponent buildKpi(Map<String, Object> node) {
        int columns = node.get("columns") instanceof Number
                ? (int) Math.rint(((Number) node.get("columns")).doubleValue())
                : DEFAULT_KPI_COLUMNS;
        AstKpiBoard board = new AstKpiBoard(columns);
        for (Object o : (List<?>) node.get("items")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> it = (Map<String, Object>) o;
            AstKpiBoard.KpiCardSpec spec = new AstKpiBoard.KpiCardSpec((String) it.get("label"));
            if (it.get("value") != null) spec.valueText((String) it.get("value"));
            if (it.get("unit") != null) spec.unit((String) it.get("unit"));
            if (it.get("delta") != null) {
                spec.delta(Double.parseDouble(((String) it.get("delta")).trim()));
            }
            // schema trend(up/down/flat) 为方向语义；KpiCardSpec.trend(double...) 为迷你图
            // 数据点——不同构，v1 不透传（校验保留词汇，见类 javadoc「分层」）
            board.addKpi(spec);
        }
        return board;
    }

    private static JComponent buildCrud(Map<String, Object> node) {
        AstCrudPage page = new AstCrudPage();
        List<AstTableColumn> cols = new ArrayList<AstTableColumn>();
        for (Object o : (List<?>) node.get("columns")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> c = (Map<String, Object>) o;
            cols.add(new AstTableColumn((String) c.get("label"), DEFAULT_COLUMN_WIDTH));
        }
        page.setColumns(cols.toArray(new AstTableColumn[0]));
        if (node.get("filters") != null) {
            List<AstFilterBar.FilterFieldSpec> specs = new ArrayList<AstFilterBar.FilterFieldSpec>();
            for (Object o : (List<?>) node.get("filters")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> f = (Map<String, Object>) o;
                AstFilterBar.FilterFieldSpec spec = new AstFilterBar.FilterFieldSpec(
                        (String) f.get("label"),
                        AstFilterBar.FilterFieldSpec.Type.valueOf((String) f.get("kind")));
                if (f.get("options") != null) {
                    List<String> opts = new ArrayList<String>();
                    for (Object ov : (List<?>) f.get("options")) opts.add((String) ov);
                    spec.options(opts);
                }
                specs.add(spec);
            }
            page.setFilterFields(specs.toArray(new AstFilterBar.FilterFieldSpec[0]));
        }
        List<Object[]> rows = new ArrayList<Object[]>();
        for (Object o : (List<?>) node.get("rows")) {
            List<?> cells = (List<?>) o;
            Object[] row = new Object[cells.size()];
            for (int i = 0; i < cells.size(); i++) row[i] = displayValue(cells.get(i));
            rows.add(row);
        }
        page.setData(rows);
        if (node.get("title") != null) {
            return new AstSectionCard((String) node.get("title")).setContent(page);
        }
        return page;
    }

    /** 单元格显示值：整值 Double → Long（避免 "3.0"）；其余标量原样。 */
    private static Object displayValue(Object cell) {
        if (cell instanceof Double) {
            double d = (Double) cell;
            if (d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) < 1e15) return Long.valueOf((long) d);
        }
        return cell;
    }

    private static JComponent buildFormNode(Map<String, Object> node) {
        Map<String, Object> wrapped = new LinkedHashMap<String, Object>();
        wrapped.put("fields", node.get("fields"));
        AstDynamicForm form = new AstDynamicForm();
        for (AstDynamicForm.FieldSpec spec : DynamicFormSchema.fromJson(MiniJson.write(wrapped))) {
            form.addFieldSpec(spec);
        }
        form.build();
        return form;
    }

    // ==================== 自检 ====================

    /**
     * 自检（{@code java -ea} 下运行）：合法样例零错误 / 逐类负例（缺 schemaVersion、
     * 顶层未知键、未知 type、kpi columns=7 与 0、crud 行长不齐、nav 无对应 page、
     * pages 多余键、SELECT 缺 options、icon 白名单外）/ form 负例透传（路径前缀）/
     * toJson 往返（合法性保持 + 幂等 + icon 归一）/ 白名单与枚举同步 /
     * build 组件组装断言（EDT invokeAndWait：shell 首页 id、kpi 卡数、crud 列数、
     * form 字段数、非法输入 IAE）。
     */
    static void selfCheck() {
        final String sample =
                "{\"schemaVersion\":1,\"page\":{"
                + "\"type\":\"shell\",\"title\":\"设备管理\","
                + "\"nav\":[{\"id\":\"dash\",\"label\":\"指标总览\",\"icon\":\"setting\"},"
                +          "{\"id\":\"list\",\"label\":\"设备台账\",\"icon\":\"EQUIPMENT\"}],"
                + "\"pages\":{"
                +   "\"dash\":{\"type\":\"kpi\",\"columns\":3,\"items\":["
                +     "{\"label\":\"OEE\",\"value\":\"86.5\",\"unit\":\"%\",\"trend\":\"up\",\"delta\":\"+2.1\"},"
                +     "{\"label\":\"良率\",\"value\":\"98.2\",\"unit\":\"%\",\"trend\":\"flat\"}]},"
                +   "\"list\":{\"type\":\"crud\",\"title\":\"设备台账\","
                +     "\"columns\":[{\"key\":\"code\",\"label\":\"编号\"},{\"key\":\"name\",\"label\":\"名称\"},{\"key\":\"status\",\"label\":\"状态\"}],"
                +     "\"filters\":[{\"key\":\"code\",\"label\":\"编号\",\"kind\":\"TEXT\"},"
                +                "{\"key\":\"status\",\"label\":\"状态\",\"kind\":\"SELECT\",\"options\":[\"运行\",\"停机\"]}],"
                +     "\"rows\":[[\"CNC-01\",\"主轴\",\"运行\"],[\"CNC-02\",\"夹具\",\"停机\"]]}},"
                + "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"报修原因\",\"type\":\"TEXT\"}]}}}";
        // 合法样例
        List<String> errs = validate(sample);
        assert errs.isEmpty() : "合法样例应零错误, got " + errs;
        // 逐类负例
        assert !validate(sample.replaceFirst("\\{\"schemaVersion\":1,", "{")).isEmpty() : "缺 schemaVersion 捕获";
        assert !validate(sample.replace("{\"schemaVersion\":1,\"page\":", "{\"schemaVersion\":1,\"extra\":0,\"page\":")).isEmpty() : "顶层未知键捕获";
        assert !validate(sample.replace("\"type\":\"shell\"", "\"type\":\"bogus\"")).isEmpty() : "未知 type 捕获";
        assert !validate(sample.replace("\"columns\":3", "\"columns\":7")).isEmpty() : "kpi columns=7 捕获";
        assert !validate(sample.replace("\"columns\":3", "\"columns\":0")).isEmpty() : "kpi columns=0 捕获";
        assert !validate(sample.replace("[\"CNC-02\",\"夹具\",\"停机\"]", "[\"CNC-02\",\"夹具\"]")).isEmpty() : "crud 行长不齐捕获";
        assert !validate(sample.replace("{\"id\":\"dash\",", "{\"id\":\"ghost\",")).isEmpty() : "nav 无对应 page 捕获";
        assert !validate(sample.replace("\"dash\":{\"type\":\"kpi\"", "\"spare\":{\"type\":\"kpi\"")).isEmpty() : "pages 多余键捕获";
        assert !validate(sample.replace(",\"kind\":\"SELECT\",\"options\":[\"运行\",\"停机\"]", "")).isEmpty() : "SELECT 缺 options 捕获";
        assert !validate(sample.replace("\"icon\":\"setting\"", "\"icon\":\"dashboard\"")).isEmpty() : "白名单外 icon 捕获";
        // form 负例透传（路径前缀）
        List<String> formErrs = validate(sample.replace(
                "\"form\":{\"type\":\"form\",\"fields\":[{\"label\":\"报修原因\",\"type\":\"TEXT\"}]}",
                "\"form\":{\"type\":\"form\",\"fields\":[{\"type\":\"TEXT\"}]}"));
        assert formErrs.size() == 1 && formErrs.get(0).startsWith("page.form.fields[0]: ")
                : "form 负例透传 + 路径前缀, got " + formErrs;
        // toJson 往返：合法性保持 + 幂等 + icon 归一
        String canonical = toJson(sample);
        assert validate(canonical).isEmpty() : "规范化输出保持合法";
        assert toJson(canonical).equals(canonical) : "toJson 幂等（不动点）";
        assert canonical.contains("\"icon\":\"SETTING\"") : "icon 归一为大写枚举名";
        // 白名单与枚举同步（快照防漂移——双向：快照项皆可 valueOf = 无杜撰；
        // 枚举项皆在快照 = 无遗漏，否则 validate 会静默拒绝合法 icon/kind 且消息误导）
        for (String name : ICON_NAMES) {
            AstIcon.Type.valueOf(name);
        }
        for (AstIcon.Type t : AstIcon.Type.values()) {
            assert ICON_NAMES.contains(t.name())
                    : "ICON_NAMES 快照缺枚举项 " + t.name() + "（AstIcon.Type 新增图标须同步词汇表）";
        }
        for (String kind : FILTER_KINDS) {
            AstFilterBar.FilterFieldSpec.Type.valueOf(kind);
        }
        for (AstFilterBar.FilterFieldSpec.Type t : AstFilterBar.FilterFieldSpec.Type.values()) {
            assert FILTER_KINDS.contains(t.name())
                    : "FILTER_KINDS 快照缺枚举项 " + t.name() + "（FilterFieldSpec.Type 变更须同步词汇表）";
        }
        // build 断言（EDT 纪律：invokeAndWait 包裹）
        final JComponent[] built = new JComponent[1];
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() { built[0] = build(sample); }
            });
        } catch (Exception e) {
            throw new IllegalStateException("selfCheck EDT 段失败: " + e, e);
        }
        assert built[0] instanceof JPanel : "shell+form 返回下挂组合容器";
        AstShellPage shell = (AstShellPage) ((JPanel) built[0]).getComponent(0);
        assert "dash".equals(shell.getCurrentPageId()) : "setNav 自动落首页";
        final JComponent[] single = new JComponent[3];
        final String kpiOnly = "{\"schemaVersion\":1,\"page\":{\"type\":\"kpi\",\"items\":["
                + "{\"label\":\"OEE\"},{\"label\":\"良率\"}]}}";
        final String crudOnly = "{\"schemaVersion\":1,\"page\":{\"type\":\"crud\","
                + "\"columns\":[{\"key\":\"code\",\"label\":\"编号\"},{\"key\":\"name\",\"label\":\"名称\"}],"
                + "\"rows\":[[\"CNC-01\",\"主轴\"]]}}";
        final String formOnly = "{\"schemaVersion\":1,\"page\":{\"type\":\"form\",\"fields\":["
                + "{\"label\":\"a\",\"type\":\"TEXT\"},{\"label\":\"b\",\"type\":\"SELECT\",\"options\":[\"x\"]}]}}";
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    single[0] = build(kpiOnly);
                    single[1] = build(crudOnly);
                    single[2] = build(formOnly);
                }
            });
        } catch (Exception e) {
            throw new IllegalStateException("selfCheck EDT 段失败: " + e, e);
        }
        assert single[0] instanceof AstKpiBoard && ((AstKpiBoard) single[0]).getKpiCount() == 2
                : "kpi 免壳直出（columns 缺省 3）+ 卡数";
        assert single[1] instanceof AstCrudPage && ((AstCrudPage) single[1]).getTable().getColumnCount() == 2
                : "crud 免壳直出（无 title 不包 SectionCard）+ 列数";
        assert single[2] instanceof AstDynamicForm : "form 免壳直出";
        // 非法输入 IAE
        boolean threw = false;
        try { build(sample.replace("\"columns\":3", "\"columns\":9")); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "build 对非法输入抛 IAE";
        threw = false;
        try { toJson(sample.replace("\"columns\":3", "\"columns\":9")); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "toJson 对非法输入抛 IAE";
        System.out.println("PageSchema self-check OK");
    }

    /** 自检入口（{@code java -ea -cp out org.swelement.composite.PageSchema --selfcheck}）。 */
    public static void main(String[] args) {
        if (args != null && args.length > 0 && "--selfcheck".equals(args[0])) {
            selfCheck();
            return;
        }
        System.out.println("用法: java -ea -cp out org.swelement.composite.PageSchema --selfcheck");
    }

    // ==================== 小工具 ====================

    /** 词汇表允许键集合（插入序——错误消息中「允许: [...]」确定性输出；LinkedHashSet
     *  可变，方法名按用途 allowedKeys 而非不可变语义，四点八#3）。 */
    private static Set<String> allowedKeys(String... items) {
        return new LinkedHashSet<String>(Arrays.asList(items));
    }
}
