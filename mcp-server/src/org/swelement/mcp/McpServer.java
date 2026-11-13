package org.swelement.mcp;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FilenameFilter;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.swelement.agent.CatalogTool;
import org.swelement.agent.ImpactTool;
import org.swelement.agent.SchemaRunner;
import org.swelement.agent.ThemeTool;
import org.swelement.agent.UiRenderTool;
import org.swelement.agent.UiVerifyTool;
import org.swelement.composite.PageSchema;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeTokenExporter;
import org.swelement.framework.util.MiniJson;

/** McpServer——stdio MCP server（agent-ready P2 Task 4，R7）。
 *  传输：stdin 每行一个 JSON-RPC 2.0 请求（UTF-8），stdout 每行一个响应
 *  （{@link MiniJson#write} 单行）；无 id 的 notification 一律不回包。
 *  <pre>java -cp "out;mcp-server\classes" org.swelement.mcp.McpServer   （仓库根执行）
 *    java -cp … org.swelement.mcp.McpServer --selfcheck</pre>
 *  <p><b>定位：薄壳映射，零业务逻辑。</b>9 个工具全部转发既有 agent 工具
 *  （CatalogTool/ThemeTool/UiRenderTool/UiVerifyTool/ImpactTool + PageSchema×SchemaRunner），
 *  本类只做 JSON-RPC 分帧、
 *  参数白名单与日志。methods：{@code initialize} / {@code notifications/*}（静默）/
 *  {@code ping} / {@code tools/list} / {@code tools/call}；未知 method → error
 *  -32601，解析异常 → -32700，参数白名单/未知工具/缺必填参数 → -32602，工具抛异常 → -32603
 *  带 data{message,hint}（validate-not-throw：工具自身的结构化红如
 *  {ok:false,error:RENDER_FAILED} 是正常 result，不升级为 JSON-RPC error）。
 *  <p><b>-32602 口径（agent-ready P4 迁移）</b>：缺必填参数是<b>协议级</b>错误——
 *  dispatch 在调用工具前按注册表 required 键检查，缺键 -32602 data{message,hint}
 *  （此前按工具异常 -32603，README 已文档化的迁移意向在此兑现）；而<b>业务空结果</b>
 *  （page_preview 的 schema 校验失败 failures 回喂、impact 的未知短名
 *  TARGET_NOT_FOUND）是合法调用的正常 result（isError:true），不混入协议错误。
 *  <p><b>权限模型</b>：注册表每项带 tier——read_only（纯读/纯计算）与 tmp_write
 *  （render/example/page_preview，产物只写系统临时目录）。server 端强制：所有工具一律参数键白名单，
 *  out/path 类键无条件拒绝（渲染输出目录由 server 固定为 tmpdir，不给调用方开口子；
 *  UiRenderTool.outDir 白名单是第二道防线；page_preview 同落 tmpdir，schema 直传
 *  无路径参数）。
 *  <p><b>日志</b>：每次 tools/call 一行 JSONL 写 {@code .agent-logs/mcp-YYYYMMDD.jsonl}
 *  （仓库根解析：user.dir 逐级向上找 run-checks.bat/.git，算法同
 *  UiRenderTool.findRepoRoot——彼处包私有不可跨包引用；找不到则落 user.dir），
 *  启动时清理 &gt;7 天旧文件（{@link LogRotator#purgeOld}）。 */
public final class McpServer {

    private static final String PROTOCOL_VERSION = "2025-06-18";
    private static final String SERVER_NAME = "swing-element-ui";
    /** 与 pom.xml &lt;version&gt; 同步维护（发版时一处 pom 一处此处）。 */
    private static final String SERVER_VERSION = "1.13.0";

    // ---------------- 工具注册表（name → 定义；LinkedHashMap 保 tools/list 稳定序） ----------------

    /** 工具定义：tier ∈ {read_only, tmp_write}；whitelist 为 server 端强制的参数键白名单；
     *  required 为必填键（缺键 → 协议级 -32602，dispatch 分发前拦截；inputSchema 的
     *  required 同源于此——单一事实源，不双持）。 */
    private static final class ToolDef {
        final String name;
        final String description;
        final String tier;
        final Set<String> whitelist;
        final List<String> required;
        /** 工具抛异常时 -32603 data.hint（回喂给模型的自救提示）。 */
        final String hint;
        ToolDef(String name, String description, String tier, String hint,
                String[] required, String... whitelist) {
            this.name = name;
            this.description = description;
            this.tier = tier;
            this.hint = hint;
            this.required = Arrays.asList(required);
            this.whitelist = new HashSet<String>(Arrays.asList(whitelist));
        }
    }

    private static final Map<String, ToolDef> REGISTRY = buildRegistry();

    private static Map<String, ToolDef> buildRegistry() {
        Map<String, ToolDef> m = new LinkedHashMap<String, ToolDef>();
        m.put("list_components", new ToolDef("list_components",
                "列出组件目录（docs/generated/components.json）：每项 {name,fqcn,layer,doc}，可按 layer 过滤",
                "read_only", "在仓库根启动 MCP server（components.json 按当前目录相对解析）",
                new String[0], "layer"));
        m.put("show_component", new ToolDef("show_component",
                "查单个组件的目录条目（短名如 button 或 FQCN），返回该组件完整条目 JSON",
                "read_only", "短名大小写不敏感，也可省略 Ast 前缀；全部短名见 list_components",
                new String[] { "name" }, "name"));
        m.put("theme_tokens", new ToolDef("theme_tokens",
                "导出主题 design tokens（Figma Tokens 格式，顶层键 = 主题名）",
                "read_only", "theme 支持 light | dark | 自定义主题 FQCN（公共无参构造、实现 Theme）",
                new String[] { "theme" }, "theme"));
        m.put("contrast", new ToolDef("contrast",
                "WCAG 2.1 对比度预检：{ratio(两位小数), aa(≥4.5 判定)}——颜色选型第一道门",
                "read_only", "fg/bg 须为 #RRGGBB（# 可省略）", new String[] { "fg", "bg" }, "fg", "bg"));
        m.put("render", new ToolDef("render",
                "L1 反射工厂离屏渲染组件 → PNG + 组件树快照 JSON（写入系统临时目录；"
                        + "out/path 类参数一律拒绝，输出目录由 server 固定）",
                "tmp_write", "target 用短名或 FQCN（见 list_components）；headless 环境返回 HEADLESS_UNSUPPORTED",
                new String[] { "target" }, "target", "w", "h", "theme", "scale"));
        m.put("example", new ToolDef("example",
                "L3 渲染 Showcase 真实示例面板 → PNG + 快照（业务级排版，写入系统临时目录；"
                        + "out/path 类参数一律拒绝）",
                "tmp_write", "name 为 Showcase 条目名（如 AstButton）；缺省尺寸 800x600",
                new String[] { "name" }, "name", "w", "h", "theme", "scale"));
        m.put("verify", new ToolDef("verify",
                "子进程执行单组件 selfCheck，返回 {ok, exitCode, failures[], hint}（约 1-2s）",
                "read_only", "fqcn 须为完整类名（如 org.swelement.ui.AstButton）；在仓库根启动",
                new String[] { "fqcn" }, "fqcn"));
        m.put("page_preview", new ToolDef("page_preview",
                "页面 schema 预检+离屏预览：PageSchema 校验（非法 → failures 逐行回喂不抛）"
                        + "→ build → PNG + 组件树快照（写系统临时目录）",
                "tmp_write", "schema 为 PageSchema JSON 字符串（schemaVersion:1 封闭词汇表，"
                        + "type ∈ shell/kpi/crud/form）", new String[] { "schema" }, "schema"));
        m.put("impact", new ToolDef("impact",
                "import 静态扫描影响面反查：{target, direct:[引用方 FQCN…], count}"
                        + "——重命名/改构造签名前的第一道门（扫 src 主源集，直接引用一层）"
                        + "。结果为静态近似超集：import 精确匹配 + 同包词边界 token"
                        + "（注释/javadoc 文字会计入，宁多勿漏）",
                "read_only", "target 用短名或 FQCN；未知短名回 TARGET_NOT_FOUND；在仓库根启动",
                new String[] { "target" }, "target"));
        return m;
    }

    // ---------------- 入口 ----------------

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        LogRotator.purgeOld(7);
        if (repoRoot() == null)
            System.err.println("[mcp] WARN: 未解析到仓库根（user.dir 向上无 run-checks.bat/.git）——"
                    + "list_components/show_component/verify 需从仓库根启动");
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        PrintStream out = new PrintStream(System.out, true, "UTF-8");
        String line;
        while ((line = in.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String resp = dispatch(line);          // null=notification 无响应
            if (resp != null) { out.println(resp); out.flush(); }
        }
    }

    /** 单请求分发：line → 响应 JSON（null=notification 不回包）。 */
    static String dispatch(String line) {
        Object v;
        try {
            v = MiniJson.parse(line);
        } catch (RuntimeException e) {
            return error(null, -32700, "Parse error", e.getMessage(), null);
        }
        if (!(v instanceof Map))
            return error(null, -32600, "Invalid Request", "请求须为 JSON 对象", null);
        Map<String, Object> req = cast(v);
        if (!req.containsKey("method"))
            return error(req.get("id"), -32600, "Invalid Request", "method 缺失", null);
        String method = String.valueOf(req.get("method"));
        if (method.startsWith("notifications/")) return null;   // 静默（有无 id 均不回包）
        if (!req.containsKey("id")) return null;                // 无 id = notification，不回包
        Object id = req.get("id");
        if ("initialize".equals(method)) return result(id, initializeResult());
        if ("ping".equals(method)) return result(id, new LinkedHashMap<String, Object>());
        if ("tools/list".equals(method)) return result(id, toolsListResult());
        if ("tools/call".equals(method)) return callTool(id, req.get("params"));
        return error(id, -32601, "Method not found", "未知 method: " + method,
                "支持 initialize / ping / tools/list / tools/call");
    }

    // ---------------- methods ----------------

    private static Map<String, Object> initializeResult() {
        Map<String, Object> caps = new LinkedHashMap<String, Object>();
        caps.put("tools", new LinkedHashMap<String, Object>());
        Map<String, Object> si = new LinkedHashMap<String, Object>();
        si.put("name", SERVER_NAME);
        si.put("version", SERVER_VERSION);
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("protocolVersion", PROTOCOL_VERSION);
        r.put("capabilities", caps);
        r.put("serverInfo", si);
        return r;
    }

    private static Map<String, Object> toolsListResult() {
        List<Object> tools = new ArrayList<Object>();
        for (ToolDef d : REGISTRY.values()) {
            Map<String, Object> t = new LinkedHashMap<String, Object>();
            t.put("name", d.name);
            t.put("description", d.description);
            t.put("inputSchema", inputSchema(d));
            tools.add(t);
        }
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("tools", tools);
        return r;
    }

    /** 最小 JSON Schema（type=object + properties + required；required 与 dispatch 前的
     *  -32602 检查同源于 ToolDef.required——单一事实源；枚举值随工具）。 */
    private static Map<String, Object> inputSchema(ToolDef d) {
        Map<String, Object> props = new LinkedHashMap<String, Object>();
        if ("list_components".equals(d.name)) {
            props.put("layer", prop("string", "可选层过滤", "ui", "composite"));
        } else if ("show_component".equals(d.name)) {
            props.put("name", prop("string", "组件短名（button）或 FQCN"));
        } else if ("theme_tokens".equals(d.name)) {
            props.put("theme", prop("string", "light | dark | 自定义主题 FQCN（公共无参构造，如 com.example.MyTheme）"));
        } else if ("contrast".equals(d.name)) {
            props.put("fg", prop("string", "前景色 #RRGGBB"));
            props.put("bg", prop("string", "背景色 #RRGGBB"));
        } else if ("render".equals(d.name)) {
            props.put("target", prop("string", "组件短名或 FQCN"));
            props.put("w", prop("integer", "宽（缺省 360）"));
            props.put("h", prop("integer", "高（缺省 200）"));
            props.put("theme", prop("string", "light | dark | 自定义主题 FQCN（未注册名按类反射实例化）"));
            props.put("scale", prop("integer", "缩放倍数（缺省 1）"));
        } else if ("example".equals(d.name)) {
            props.put("name", prop("string", "Showcase 条目名（如 AstButton）"));
            props.put("w", prop("integer", "宽（缺省 800）"));
            props.put("h", prop("integer", "高（缺省 600）"));
            props.put("theme", prop("string", "light | dark | 自定义主题 FQCN（未注册名按类反射实例化）"));
            props.put("scale", prop("integer", "缩放倍数（缺省 1）"));
        } else if ("page_preview".equals(d.name)) {
            props.put("schema", prop("string", "PageSchema 页面 JSON 字符串"
                    + "（{\"schemaVersion\":1,\"page\":{\"type\":\"kpi\",\"items\":[…]}}）"));
        } else if ("impact".equals(d.name)) {
            props.put("target", prop("string", "组件短名（button）或 FQCN"));
        } else {   // verify
            props.put("fqcn", prop("string", "组件完整类名"));
        }
        List<Object> required = new ArrayList<Object>();
        for (String k : d.required) required.add(k);
        Map<String, Object> schema = new LinkedHashMap<String, Object>();
        schema.put("type", "object");
        schema.put("properties", props);
        schema.put("required", required);
        schema.put("additionalProperties", Boolean.FALSE);
        return schema;
    }

    private static Map<String, Object> prop(String type, String description, String... enumVals) {
        Map<String, Object> p = new LinkedHashMap<String, Object>();
        p.put("type", type);
        p.put("description", description);
        if (enumVals.length > 0) p.put("enum", new ArrayList<Object>(Arrays.asList(enumVals)));
        return p;
    }

    // ---------------- tools/call ----------------

    /** tools/call：白名单校验 → required 缺参 -32602 → 工具转发 → MCP content 包装 + JSONL 日志。 */
    private static String callTool(Object id, Object paramsObj) {
        if (!(paramsObj instanceof Map))
            return error(id, -32602, "Invalid params", "tools/call 需要 params:{name, arguments}", null);
        Map<String, Object> params = cast(paramsObj);
        String name = String.valueOf(params.get("name"));
        ToolDef def = REGISTRY.get(name);
        if (def == null) {
            log(id, name, false, 0, "未知工具");
            return error(id, -32602, "Invalid params", "未知工具: " + name, "tools/list 查看全部工具");
        }
        Map<String, Object> arguments = params.get("arguments") instanceof Map
                ? cast(params.get("arguments")) : new LinkedHashMap<String, Object>();
        // server 端强制：参数键白名单（out/path 类键在此硬拒，tier 无关）
        for (String k : arguments.keySet()) {
            if (!def.whitelist.contains(k)) {
                String low = k.toLowerCase();
                String hint = (low.contains("out") || low.contains("path"))
                        ? "输出路径参数被拒绝：渲染产物固定写入系统临时目录（java.io.tmpdir），不可指定"
                        : "该工具允许的参数键: " + def.whitelist;
                log(id, name, false, 0, "参数不在白名单: " + k);
                return error(id, -32602, "Invalid params", "参数不在白名单: " + k, hint);
            }
        }
        // -32602 迁移：缺必填参数是协议级错误，dispatch 分发前拦截（此前工具内
        // str() 抛 IAE → -32603；README 已文档化的迁移意向兑现）。键缺失与显式
        // null 同拒；空串/非法值是业务语义（如 page_preview 的 failures 回喂），不走此
        for (String k : def.required) {
            if (arguments.get(k) == null) {
                log(id, name, false, 0, "缺少必填参数: " + k);
                return error(id, -32602, "Invalid params", "缺少必填参数: " + k, def.hint);
            }
        }
        long t0 = System.currentTimeMillis();
        try {
            Map<String, Object> r = invoke(def, arguments);
            log(id, name, true, System.currentTimeMillis() - t0, null);
            return result(id, contentResult(r));
        } catch (Exception e) {
            String msg = String.valueOf(e);
            log(id, name, false, System.currentTimeMillis() - t0, msg);
            return error(id, -32603, "Tool execution failed", msg, def.hint);
        }
    }

    /** 工具转发（本类唯一"业务"入口：单行委托为主；page_preview/impact 的业务空
     *  结果分支也只做结构化包装，校验/扫描本体仍在工具单份实现里）。 */
    private static Map<String, Object> invoke(ToolDef def, Map<String, Object> a) throws Exception {
        if ("list_components".equals(def.name)) {
            String layer = a.get("layer") == null ? null : String.valueOf(a.get("layer"));
            List<Object> list = new ArrayList<Object>();
            for (Object e : CatalogTool.catalog().values()) {
                Map<?, ?> m = (Map<?, ?>) e;
                if (layer != null && !layer.equals(String.valueOf(m.get("layer")))) continue;
                Map<String, Object> item = new LinkedHashMap<String, Object>();
                item.put("name", m.get("name"));
                item.put("fqcn", m.get("fqcn"));
                item.put("layer", m.get("layer"));
                item.put("doc", m.get("doc"));
                list.add(item);
            }
            Map<String, Object> r = new LinkedHashMap<String, Object>();
            r.put("count", Integer.valueOf(list.size()));
            r.put("components", list);
            return r;
        }
        if ("show_component".equals(def.name)) {
            Map<?, ?> e = (Map<?, ?>) CatalogTool.catalog().get(CatalogTool.resolve(str(a, "name")));
            if (e == null) throw new IllegalArgumentException("catalog 里找不到: " + str(a, "name"));
            @SuppressWarnings("unchecked")
            Map<String, Object> r = (Map<String, Object>) e;
            return r;
        }
        if ("theme_tokens".equals(def.name)) {
            // 与 ThemeTool --tokens 同一实现（ThemeTokenExporter 是库内唯一 token 导出）；
            // A1 反馈修复：theme 解析收敛 ThemeTool.resolveTheme 单份实现——
            // light | dark | 自定义主题 FQCN（公共无参构造、实现 Theme）
            Theme t = ThemeTool.resolveTheme(str(a, "theme"));
            @SuppressWarnings("unchecked")
            Map<String, Object> r = (Map<String, Object>) MiniJson.parse(ThemeTokenExporter.toJson(t));
            return r;
        }
        if ("contrast".equals(def.name))
            return ThemeTool.contrast(str(a, "fg"), str(a, "bg"));
        if ("render".equals(def.name))
            return UiRenderTool.render(renderArgs(str(a, "target"), a));   // 无 --out：tmpdir 缺省
        if ("example".equals(def.name))
            return UiRenderTool.render(exampleArgs(str(a, "name"), a));    // --example 走同一 render 入口
        if ("page_preview".equals(def.name)) {
            // validate-not-throw：schema 非法是合法调用的空结果语义——failures 逐行
            // 回喂（isError:true），不抛、不升级协议错（与 SchemaRunner CLI 同一纪律）
            String schema = str(a, "schema");
            List<String> failures = PageSchema.validate(schema);   // 语法错误也回报为 failures，不抛
            if (!failures.isEmpty()) {
                Map<String, Object> r = new LinkedHashMap<String, Object>();
                r.put("ok", Boolean.FALSE);
                r.put("failures", new ArrayList<Object>(failures));
                return r;
            }
            // 合法 → SchemaRunner --png 同一实现（单份）：tmpdir 白名单离屏渲染
            return SchemaRunner.pngRender(new String[] { "--png" }, schema, "page_preview");
        }
        if ("impact".equals(def.name)) {
            try {
                return ImpactTool.impact(str(a, "target"));
            } catch (IllegalArgumentException e) {   // 未知短名：业务空结果语义，不升级协议错
                Map<String, Object> r = new LinkedHashMap<String, Object>();
                r.put("ok", Boolean.FALSE);
                r.put("error", "TARGET_NOT_FOUND");
                r.put("message", e.getMessage());
                r.put("hint", "短名大小写不敏感（可省略 Ast 前缀）；全部短名见 list_components；"
                        + "FQCN 直通不查存在性（幽灵类回空影响面）");
                return r;
            }
        }
        // verify
        return UiVerifyTool.verify(str(a, "fqcn"));
    }

    /** render/example 参数 → UiRenderTool CLI args 形态（永不拼 --out）。
     *  MiniJson 数字一律 Double：数值参数经 Number.intValue() 转 int 再字符串化
     *  （String.valueOf(Double) 会得 "360.0"，UiRenderTool.intArg 的 parseInt 必炸）。 */
    private static String[] renderArgs(String target, Map<String, Object> a) {
        List<String> l = new ArrayList<String>();
        l.add(target);
        appendOpts(l, a);
        return l.toArray(new String[l.size()]);
    }

    private static String[] exampleArgs(String name, Map<String, Object> a) {
        List<String> l = new ArrayList<String>();
        l.add("--example");
        l.add(name);
        appendOpts(l, a);
        return l.toArray(new String[l.size()]);
    }

    private static void appendOpts(List<String> l, Map<String, Object> a) {
        String w = numStr(a, "w"), h = numStr(a, "h"), scale = numStr(a, "scale");
        String theme = a.get("theme") == null ? null : String.valueOf(a.get("theme"));
        if (w != null) { l.add("--w"); l.add(w); }
        if (h != null) { l.add("--h"); l.add(h); }
        if (theme != null) { l.add("--theme"); l.add(theme); }
        if (scale != null) { l.add("--scale"); l.add(scale); }
    }

    /** 取必填字符串参数。callTool 已在分发前按 required 键 -32602 拦截，此处缺参
     *  理论不可达——保留为纵深防御（未来新增工具漏标 required 时不至于 NPE）。 */
    private static String str(Map<String, Object> a, String k) {
        Object v = a.get(k);
        if (v == null) throw new IllegalArgumentException("缺少必填参数: " + k);
        return String.valueOf(v);
    }

    private static String numStr(Map<String, Object> a, String k) {
        Object v = a.get(k);
        if (v == null) return null;
        if (v instanceof Number) return String.valueOf(((Number) v).intValue());
        return String.valueOf(v);
    }

    /** 工具结果 → MCP content 包装（text 内嵌结果 JSON；ok:false 升级 isError 而非 error）。 */
    private static Map<String, Object> contentResult(Map<String, Object> r) {
        Map<String, Object> text = new LinkedHashMap<String, Object>();
        text.put("type", "text");
        text.put("text", MiniJson.write(r));
        List<Object> content = new ArrayList<Object>();
        content.add(text);
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("content", content);
        out.put("isError", Boolean.valueOf(Boolean.FALSE.equals(r.get("ok"))));
        return out;
    }

    // ---------------- 响应构造 ----------------

    private static String result(Object id, Map<String, Object> resultMap) {
        Map<String, Object> resp = new LinkedHashMap<String, Object>();
        resp.put("jsonrpc", "2.0");
        resp.put("id", id);
        resp.put("result", resultMap);
        return MiniJson.write(resp);
    }

    private static String error(Object id, int code, String message, String data, String hint) {
        Map<String, Object> d = new LinkedHashMap<String, Object>();
        d.put("message", data);
        if (hint != null) d.put("hint", hint);
        Map<String, Object> e = new LinkedHashMap<String, Object>();
        e.put("code", Integer.valueOf(code));
        e.put("message", message);
        e.put("data", d);
        Map<String, Object> resp = new LinkedHashMap<String, Object>();
        resp.put("jsonrpc", "2.0");
        resp.put("id", id);
        resp.put("error", e);
        return MiniJson.write(resp);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object o) { return (Map<String, Object>) o; }

    // ---------------- 日志（.agent-logs JSONL，7 天轮转） ----------------

    /** 日志落盘与轮转（独立于四件套的 server 自有职责，嵌套类保持单文件分发）。 */
    static final class LogRotator {
        static File dir() {
            File base = repoRoot();
            return new File(base != null ? base : new File(System.getProperty("user.dir")), ".agent-logs");
        }

        static File fileFor(long millis) {
            return new File(dir(), "mcp-" + new SimpleDateFormat("yyyyMMdd").format(new Date(millis)) + ".jsonl");
        }

        static synchronized void append(Map<String, Object> entry) {
            try {
                dir().mkdirs();
                Files.write(fileFor(System.currentTimeMillis()).toPath(),
                        (MiniJson.write(entry) + "\n").getBytes(StandardCharsets.UTF_8),
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Exception ignore) {
                // 日志尽力而为：写败不阻断 JSON-RPC 响应
            }
        }

        /** 删除 lastModified 早于 now-days 的 mcp-*.jsonl，返回删除数。 */
        static int purgeOld(int days) {
            File[] old = dir().listFiles(new FilenameFilter() {
                public boolean accept(File dir, String n) { return n.startsWith("mcp-") && n.endsWith(".jsonl"); }
            });
            if (old == null) return 0;
            long cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L;
            int n = 0;
            for (File f : old)
                if (f.lastModified() < cutoff && f.delete()) n++;
            return n;
        }
    }

    private static void log(Object id, String tool, boolean ok, long ms, String err) {
        Map<String, Object> e = new LinkedHashMap<String, Object>();
        e.put("ts", Long.valueOf(System.currentTimeMillis()));
        e.put("id", id);
        e.put("tool", tool);
        e.put("ok", Boolean.valueOf(ok));
        e.put("ms", Long.valueOf(ms));
        if (err != null) e.put("err", err);
        LogRotator.append(e);
    }

    /** 仓库根解析：user.dir 逐级向上找 run-checks.bat / .git（算法同
     *  UiRenderTool.findRepoRoot——彼处包私有，MCP 跨包不可引用，语义保持一致）。 */
    static File repoRoot() {
        try {
            File dir = new File(System.getProperty("user.dir")).getCanonicalFile();
            while (dir != null) {
                if (new File(dir, "run-checks.bat").exists() || new File(dir, ".git").exists()) return dir;
                dir = dir.getParentFile();
            }
            return null;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    // ---------------- selfcheck ----------------

    static void selfCheck() throws Exception {
        // 1) initialize 往返
        Map<String, Object> initResp = roundTrip(
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}");
        Map<String, Object> init = cast(initResp.get("result"));
        assert "2025-06-18".equals(init.get("protocolVersion")) : initResp;
        assert cast(init.get("capabilities")).containsKey("tools") : init;
        Map<String, Object> si = cast(init.get("serverInfo"));
        assert SERVER_NAME.equals(si.get("name")) && SERVER_VERSION.equals(si.get("version")) : si;
        // ping + 字符串 id 回带
        Map<String, Object> ping = roundTrip(
                "{\"jsonrpc\":\"2.0\",\"id\":\"abc\",\"method\":\"ping\"}");
        assert "abc".equals(ping.get("id")) && cast(ping.get("result")).isEmpty() : ping;
        // 2) tools/list：9 工具，name/description/inputSchema 齐
        Map<String, Object> tl = roundTrip(
                "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}");
        List<?> tools = (List<?>) cast(tl.get("result")).get("tools");
        assert tools.size() == 9 : "应 9 工具，实际 " + tools.size();
        Set<String> names = new HashSet<String>();
        for (Object t : tools) {
            Map<String, Object> tm = cast(t);
            names.add(String.valueOf(tm.get("name")));
            assert tm.get("description") != null && tm.get("inputSchema") != null : tm;
            assert "object".equals(cast(tm.get("inputSchema")).get("type")) : tm;
        }
        assert names.equals(new HashSet<String>(Arrays.asList("list_components", "show_component",
                "theme_tokens", "contrast", "render", "example", "verify",
                "page_preview", "impact"))) : names;
        // 3) tools/call contrast（纯计算，无 cwd/headless 依赖）
        Map<String, Object> ct = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"contrast\",\"arguments\":{\"fg\":\"#000000\",\"bg\":\"#ffffff\"}}}");
        assert !ct.containsKey("error") : ct;
        Map<String, Object> ctRes = cast(ct.get("result"));
        assert !Boolean.TRUE.equals(ctRes.get("isError")) : ctRes;
        Map<String, Object> contrast = cast(MiniJson.parse(textOf(ctRes)));
        double ratio = ((Number) contrast.get("ratio")).doubleValue();
        assert ratio >= 20 && ratio <= 22 : "黑白对比度应≈21: " + ratio;
        assert Boolean.TRUE.equals(contrast.get("aa")) : contrast;
        // 3b) -32602 迁移：缺必填参数是协议级错误（此前工具异常 -32603）——分发前拦截
        Map<String, Object> missFg = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":30,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"contrast\",\"arguments\":{\"bg\":\"#ffffff\"}}}");
        assert errCode(missFg) == -32602 : "contrast 缺 fg 应 -32602（迁移后）: " + missFg;
        assert String.valueOf(cast(missFg.get("error")).get("data")).contains("fg") : missFg;
        Map<String, Object> missSchema = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":31,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"page_preview\",\"arguments\":{}}}");
        assert errCode(missSchema) == -32602 : "page_preview 缺 schema 应 -32602: " + missSchema;
        // 3c) page_preview 合法样例：validate → build → 离屏 tmpdir，ok:true + png/snapshot
        String valid = "{\"schemaVersion\":1,\"page\":{\"type\":\"kpi\",\"items\":[{\"label\":\"OEE\"}]}}";
        Map<String, Object> pp = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":32,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"page_preview\",\"arguments\":{\"schema\":" + quote(valid) + "}}}");
        assert !pp.containsKey("error") : pp;
        Map<String, Object> ppRes = cast(pp.get("result"));
        assert !Boolean.TRUE.equals(ppRes.get("isError")) : ppRes;
        Map<String, Object> preview = cast(MiniJson.parse(textOf(ppRes)));
        assert Boolean.TRUE.equals(preview.get("ok")) : preview;
        assert new File(String.valueOf(preview.get("png"))).length() > 0 : "预览 PNG 应非空: " + preview;
        assert ((Number) preview.get("nodeCount")).intValue() >= 1 : preview;
        // 3d) page_preview 非法样例：failures 逐行回喂（isError:true 正常 result，不抛）
        Map<String, Object> ppBad = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":33,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"page_preview\",\"arguments\":{\"schema\":\"{not json\"}}}");
        assert !ppBad.containsKey("error") : "非法 schema 不得升级 JSON-RPC error: " + ppBad;
        Map<String, Object> badRes = cast(ppBad.get("result"));
        assert Boolean.TRUE.equals(badRes.get("isError")) : badRes;
        Map<String, Object> failures = cast(MiniJson.parse(textOf(badRes)));
        assert Boolean.FALSE.equals(failures.get("ok"))
                && ((List<?>) failures.get("failures")).size() >= 1 : failures;
        // 3e) impact：AstButton 影响 ≥1（src 扫描，须在仓库根）；未知短名 TARGET_NOT_FOUND
        Map<String, Object> im = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":34,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"impact\",\"arguments\":{\"target\":\"button\"}}}");
        assert !im.containsKey("error") : im;
        Map<String, Object> impactRes = cast(MiniJson.parse(textOf(cast(im.get("result")))));
        assert "org.swelement.ui.AstButton".equals(impactRes.get("target"))
                && ((Number) impactRes.get("count")).intValue() >= 1 : impactRes;
        Map<String, Object> imMiss = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":35,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"impact\",\"arguments\":{\"target\":\"definitely-not-a-name\"}}}");
        assert !imMiss.containsKey("error") : "未知短名是业务空结果，不是协议错: " + imMiss;
        Map<String, Object> tnf = cast(MiniJson.parse(textOf(cast(imMiss.get("result")))));
        assert Boolean.FALSE.equals(tnf.get("ok"))
                && "TARGET_NOT_FOUND".equals(tnf.get("error")) : tnf;
        // 3f) A1 反馈修复：theme_tokens 自定义主题 FQCN（ThemeTool.resolveTheme 反射实例化，
        //     覆写 getter 的子类导出覆写值）；非法主题名沿既有口径 → 工具异常 -32603
        Map<String, Object> ttFqcn = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":36,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"theme_tokens\",\"arguments\":{\"theme\":"
                + quote("org.swelement.agent.ThemeTool$ProbeCustomTheme") + "}}}");
        assert !ttFqcn.containsKey("error") : ttFqcn;
        Map<String, Object> ttRes = cast(ttFqcn.get("result"));
        assert !Boolean.TRUE.equals(ttRes.get("isError")) : ttRes;
        Map<String, Object> customTokens = cast(MiniJson.parse(textOf(ttRes)));
        assert String.valueOf(customTokens).contains("#0B7A8A")
                : "自定义主题 tokens 应含覆写主色: " + customTokens;
        Map<String, Object> ttBad = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":37,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"theme_tokens\",\"arguments\":{\"theme\":\"no.such.Theme\"}}}");
        assert errCode(ttBad) == -32603 : "非法主题名沿工具异常口径 -32603: " + ttBad;
        // 4) 注册表 tier 完整性 + 白名单不含 out/path 类键
        for (ToolDef d : REGISTRY.values()) {
            assert "read_only".equals(d.tier) || "tmp_write".equals(d.tier)
                    : "tier 必须标注: " + d.name;
            for (String k : d.whitelist) {
                String low = k.toLowerCase();
                assert !low.contains("out") && !low.contains("path")
                        : d.name + " 白名单不得含 out/path 类键: " + k;
            }
            // required ⊆ whitelist：必填键若不在白名单，合法调用会被白名单先拒——矛盾
            for (String k : d.required)
                assert d.whitelist.contains(k) : d.name + " required 键必须在白名单内: " + k;
        }
        assert "tmp_write".equals(REGISTRY.get("render").tier)
                && "tmp_write".equals(REGISTRY.get("example").tier) : "渲染类工具应为 tmp_write";
        assert "read_only".equals(REGISTRY.get("verify").tier) : "verify 应为 read_only";
        assert "tmp_write".equals(REGISTRY.get("page_preview").tier)
                : "page_preview 应为 tmp_write（产物 PNG/快照只写系统临时目录——按注册表自身"
                + " tier 定义归类，Ruling 2026-10-30 修正）";
        assert "read_only".equals(REGISTRY.get("impact").tier)
                : "impact 应为 read_only（纯读反查，无产物）";
        // 5) render 参数白名单硬拒 out/path（server 端强制，先于工具执行）
        Map<String, Object> rejOut = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"render\",\"arguments\":{\"target\":\"button\",\"out\":\"D:/somewhere\"}}}");
        assert errCode(rejOut) == -32602 : "out 参数应 -32602 拒绝: " + rejOut;
        assert String.valueOf(rejOut).contains("out") : rejOut;
        Map<String, Object> rejPath = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"render\",\"arguments\":{\"target\":\"button\",\"path\":\"D:/x\"}}}");
        assert errCode(rejPath) == -32602 : "path 参数应 -32602 拒绝: " + rejPath;
        assert String.valueOf(cast(rejPath.get("error")).get("data")).contains("临时目录")
                : "拒绝消息应指明固定 tmpdir: " + rejPath;
        // 6) notification 静默 / 未知 method -32601 / 解析异常 -32700 / 未知工具 -32602
        assert dispatch("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}") == null
                : "notification 不回包";
        assert errCode(roundTrip("{\"jsonrpc\":\"2.0\",\"id\":6,\"method\":\"no/such/method\"}")) == -32601
                : "未知 method 应 -32601";
        assert errCode(roundTrip("{not json")) == -32700 : "解析异常应 -32700";
        Map<String, Object> unkTool = roundTrip("{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"no_such_tool\",\"arguments\":{}}}");
        assert errCode(unkTool) == -32602 : "未知工具应 -32602: " + unkTool;
        // 7) 日志写入与清理路径
        Map<String, Object> entry = new LinkedHashMap<String, Object>();
        entry.put("ts", Long.valueOf(System.currentTimeMillis()));
        entry.put("id", "selfcheck");
        entry.put("tool", "selfcheck-probe");
        entry.put("ok", Boolean.TRUE);
        entry.put("ms", Long.valueOf(0));
        LogRotator.append(entry);
        File today = LogRotator.fileFor(System.currentTimeMillis());
        assert today.isFile() : "日志文件应存在: " + today;
        List<String> lines = Files.readAllLines(today.toPath(), StandardCharsets.UTF_8);
        Map<String, Object> last = cast(MiniJson.parse(lines.get(lines.size() - 1)));
        assert "selfcheck-probe".equals(last.get("tool")) : last;
        File ancient = new File(LogRotator.dir(), "mcp-20200101.jsonl");
        Files.write(ancient.toPath(), "x\n".getBytes(StandardCharsets.UTF_8));
        boolean stamped = ancient.setLastModified(0L);
        assert stamped || ancient.lastModified() < System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
                : "旧文件 mtime 应已回拨";
        assert LogRotator.purgeOld(7) >= 1 : "过期日志应被清理";
        assert !ancient.exists() : "2020 年文件必须删除";
        assert today.isFile() : "当日日志不得被误删";
        System.out.println("McpServer selfCheck OK (tools=9, log=" + LogRotator.dir().getName() + ")");
    }

    /** 任意文本 → JSON 字符串字面量（MiniJson.write 单值形态；selfCheck 内嵌请求行用）。 */
    private static String quote(String s) { return MiniJson.write(s); }

    /** dispatch → parse → Map（往返断言的公共取值形态）。 */
    private static Map<String, Object> roundTrip(String request) {
        String resp = dispatch(request);
        assert resp != null : "请求应有响应: " + request;
        return cast(MiniJson.parse(resp));
    }

    private static int errCode(Map<String, Object> resp) {
        return ((Number) cast(resp.get("error")).get("code")).intValue();
    }

    private static String textOf(Map<String, Object> callResult) {
        return String.valueOf(cast(((List<?>) callResult.get("content")).get(0)).get("text"));
    }
}
