package org.swelement.framework.util;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

/**
 * i18n 文案服务（P1-E）：ResourceBundle 承载 + Locale 切换 + 三级回落
 * （目标语言 → 基础包 messages.properties（zh-CN 内容）→ key 本身）。
 * <p>
 * JDK 8 适配：自定义 Control 以 UTF-8 读 properties（默认 ISO-8859-1 会乱码）。
 * V1 语义：{@link #setLocale} 后新取值生效；已渲染组件不自动刷新（V2 全局监听）。
 * 线程：bundle 缓存 volatile，get 线程安全。
 * </p>
 */
public final class AstMessages {
    /** 资源基名。 */
    public static final String BUNDLE_BASE = "org.swelement.resources.messages";

    private static volatile Locale locale = Locale.SIMPLIFIED_CHINESE;
    private static volatile ResourceBundle bundle = null;

    private AstMessages() {
    }

    private static final ResourceBundle.Control UTF8_CONTROL = new ResourceBundle.Control() {
        // 记录在案（审查定档 defer）：本 Control 无视请求的 format（java.class/java.properties），
        // 一律按 properties 读取——本库资源只有 .properties 一种形态。
        @Override
        public ResourceBundle newBundle(String baseName, Locale l, String format,
                ClassLoader loader, boolean reload) throws IllegalAccessException, java.lang.InstantiationException, java.io.IOException {
            String rn = toBundleName(baseName, l);
            String rn2 = toResourceName(rn, "properties");
            try (InputStream is = loader.getResourceAsStream(rn2)) {
                if (is == null) return null;
                return new PropertyResourceBundle(new InputStreamReader(is, StandardCharsets.UTF_8));
            }
        }
    };

    /** 切换语言（null → IAE）；此后 {@link #get} 走新语言，已渲染组件不自动刷新（V1）。 */
    public static void setLocale(Locale l) {
        if (l == null) throw new IllegalArgumentException("locale must not be null");
        locale = l;
        bundle = null;
    }

    /** 当前语言。 */
    public static Locale getLocale() {
        return locale;
    }

    /** 取文案：目标语言 → 基础包（zh-CN）→ key 本身（永不抛）。 */
    public static String get(String key) {
        if (key == null || key.isEmpty()) throw new IllegalArgumentException("key must not be null or empty: " + key);
        try {
            // 并发不变量：synchronized 段之后不得再读 volatile bundle——并发 setLocale 置 null
            // 会让复评 NPE（违背"永不抛"契约）；全程用局部变量 b 承载。
            ResourceBundle b = bundle;
            if (b == null) {
                synchronized (AstMessages.class) {
                    b = bundle;
                    if (b == null) {
                        b = ResourceBundle.getBundle(BUNDLE_BASE, locale, UTF8_CONTROL);
                        bundle = b;
                    }
                }
            }
            return b.getString(key);
        } catch (java.util.MissingResourceException e) {
            try {
                ResourceBundle base = ResourceBundle.getBundle(BUNDLE_BASE, Locale.ROOT, UTF8_CONTROL);
                return base.getString(key);
            } catch (java.util.MissingResourceException e2) {
                // 三级回落终点仍缺键 = 资源/类不同步（旧构建产物混跑）或键名笔误。
                // 门禁/自检全程 -ea：此处立即爆，把「静默裸键上界面」变成构建期错误；
                // 生产（无 -ea）维持静默回落键名，契约不变。
                assert false : "i18n 键在三包中均缺失（检查 out 内 resources 是否为最新构建）: " + key;
                return key;
            }
        }
    }

    /** 参数化文案（MessageFormat，按当前 Locale）。 */
    public static String getFmt(String key, Object... args) {
        return new java.text.MessageFormat(get(key), locale).format(args, new StringBuffer(), null).toString();
    }

    // ==================== 自检（java -ea）====================

    /** 三包 18 键（spec §3 Inventory + P2-C pareto.legend.*）：逐一可取且非空——键位缺失/空值即刻暴露。 */
    private static final String[] KEYS = {
        "common.title.info", "common.title.success", "common.title.warning", "common.title.error",
        "messagebox.button.ok", "messagebox.button.cancel",
        "pagination.total", "pagination.goTo", "pagination.page",
        "empty.default",
        "form.validation.required", "form.validation.minlength", "form.validation.maxlength",
        "form.validation.email", "form.validation.phone", "form.validation.number",
        "pareto.legend.count", "pareto.legend.cumulative",
    };

    /** i18n 批 1 新增键（34；spec 2026-09-27-i18n-assessment §6 首批清单）：三包齐落断言用。 */
    private static final String[] BATCH1_KEYS = {
        // AstTableCore（5）：筛选弹层（确定复用 messagebox.button.ok）+ 粘贴反馈
        "table.filter.contains", "table.filter.clear", "table.filter.title",
        "table.paste.unavailable", "table.paste.rejected",
        // AstUpload（11）
        "upload.empty.hint", "upload.pick", "upload.clearCompleted", "upload.retry",
        "upload.waiting", "upload.canceled", "upload.accessible.name", "upload.completed",
        "upload.filter.description", "upload.failed", "upload.failed.default",
        // AstWizard（4）
        "wizard.prev", "wizard.next", "wizard.finish", "wizard.step.accessible",
        // AstAlarmPanel（5）
        "alarm.title", "alarm.unacknowledged", "alarm.empty", "alarm.confirm", "alarm.accessible.summary",
        // AstMessageBox（2）
        "messagebox.question.title", "messagebox.title.default",
        // AstButton（1）
        "button.loading",
        // AstSelect（2）
        "select.noMatch", "select.selected.count",
        // AstTable（1）
        "table.summary.total",
        // AstForm（1）
        "form.validation.date",
        // AstDynamicForm（2）
        "dynamicform.rule.mustCheck", "dynamicform.rule.invalidFormat",
    };

    /** i18n 批 2 新增键（45；spec 2026-09-27-i18n-assessment §4 批 2 清单）：三包齐落断言用。
     *  复用既有键不在清单（TimePicker「确定」→ messagebox.button.ok、Pie/Radar「暂无数据」→
     *  empty.default、Waterfall「合计」→ table.summary.total）。 */
    private static final String[] BATCH2_KEYS = {
        // AstDatePicker（12 处；星期 7 键与月份标题为日历族共用）
        "datepicker.placeholder", "datepicker.range.separator", "datepicker.today.hint",
        "calendar.weekday.sun", "calendar.weekday.mon", "calendar.weekday.tue", "calendar.weekday.wed",
        "calendar.weekday.thu", "calendar.weekday.fri", "calendar.weekday.sat",
        "calendar.month.title",
        // AstCalendar（8 处：星期 7 键 + 月份标题，均共用）
        // AstTimePicker（4 处：时/分/秒 3 键；「确定」复用 messagebox.button.ok）
        "timepicker.hour", "timepicker.minute", "timepicker.second",
        // AstCalendarHeatmap（4 处：月份短标签 + 星期 mon/wed/fri 共用）
        "calendar.month.short",
        // AstTransfer（3 处）
        "transfer.title.left", "transfer.title.right", "transfer.empty",
        // AstCascader（1 处）
        "cascader.placeholder",
        // AstScanField（1 处）
        "scanfield.accessible.name",
        // AstDescriptions（4 处）
        "descriptions.title.default", "descriptions.accessible.name",
        // AstControlChart（4 处）
        "controlchart.value", "controlchart.rule", "controlchart.violation", "controlchart.normal",
        // AstBoxPlotChart（5 处）
        "boxplot.min", "boxplot.median", "boxplot.max", "boxplot.outliers", "boxplot.outliers.count",
        // AstCandlestickChart（5 处）
        "candlestick.open", "candlestick.high", "candlestick.low", "candlestick.close", "candlestick.change",
        // AstWaterfallChart（3 处；「合计」复用 table.summary.total）
        "waterfall.increment", "waterfall.cumulative",
        // AstPieChart（3 处；「暂无数据」复用 empty.default）
        "pie.percent", "pie.item",
        // AstRadarChart（3 处；「暂无数据」复用 empty.default）
        "radar.min.dimensions", "radar.dimension",
        // AstScatterChart（1 处）
        "scatter.size",
        // AstWaferMap（1 处）
        "wafermap.baseline",
        // AstParetoChart（2 处）
        "pareto.accessible.summary",
    };

    /** 自检：zh 默认值 / setLocale(ENGLISH) 英文值 / 三级回落 / getFmt 参数化 / IAE / 切换回 zh / 三包 completeness。 */
    public static void main(String[] args) {
        // ① zh 默认值（基础包 = zh-CN 内容）
        assert "信息".equals(get("common.title.info"))
                : "zh common.title.info=" + get("common.title.info");
        assert "确定".equals(get("messagebox.button.ok"))
                : "zh messagebox.button.ok=" + get("messagebox.button.ok");
        assert "暂无数据".equals(get("empty.default"))
                : "zh empty.default=" + get("empty.default");
        // 组合保形：AstPagination selfCheck 逐字断言 "共 100 条"（{0} 两侧空格必须在包值里）
        assert "共 100 条".equals(getFmt("pagination.total", 100))
                : "zh pagination.total(100)=" + getFmt("pagination.total", 100);
        // 批 2 保形锚点①：区间分隔符两侧各两空格（properties 以 \u0020 转义防首尾剥除）
        assert "  至  ".equals(get("datepicker.range.separator"))
                : "zh datepicker.range.separator=[" + get("datepicker.range.separator") + "]";
        // 批 2 保形锚点②：月份标题参数传字符串——MessageFormat 数值参数会千位分组
        // （2026 → "2,026"），且 Calendar 月份需 "%02d" 补零，故批 2 数值槽一律传
        // String.valueOf/String.format（keymap 契约，G1/G2 迁移同此口径）
        assert "2026 年 08 月".equals(getFmt("calendar.month.title", "2026", "08"))
                : "zh calendar.month.title(2026,08)=" + getFmt("calendar.month.title", "2026", "08");
        Locale zhDefault = getLocale();
        assert Locale.SIMPLIFIED_CHINESE.equals(zhDefault) : "默认 locale 应为 zh-CN: " + zhDefault;

        // ② setLocale(ENGLISH) → 英文值（V1：新取值生效）
        setLocale(Locale.ENGLISH);
        assert "Info".equals(get("common.title.info"))
                : "en common.title.info=" + get("common.title.info");
        assert "OK".equals(get("messagebox.button.ok"))
                : "en messagebox.button.ok=" + get("messagebox.button.ok");
        assert "No data".equals(get("empty.default"))
                : "en empty.default=" + get("empty.default");
        assert "Total 100".equals(getFmt("pagination.total", 100))
                : "en pagination.total(100)=" + getFmt("pagination.total", 100);
        assert "姓名 is required".equals(getFmt("form.validation.required", "姓名"))
                : "en required=" + getFmt("form.validation.required", "姓名");
        for (String k : KEYS) {
            String v = get(k);
            if ("pagination.page".equals(k)) {
                assert "".equals(v) : "en pagination.page 应为空串: '" + v + "'";
                continue;
            }
            assert v != null && !v.isEmpty() : "en 包 18 键应全可取且非空: " + k + "=" + v;
        }

        // ③ 三级回落。三包键位一致（spec 强制），键级"en 缺键→基础包"经公共 API 不可触发；
        //    回落第 2 级以包级演练：无语言包的 locale（ja）→ 基础包 zh-CN 值。
        setLocale(Locale.JAPANESE);
        assert "信息".equals(get("common.title.info"))
                : "ja 应回落基础包取 zh-CN 值, got " + get("common.title.info");
        // 第 3 级：双缺（当前包缺 + 基础包缺）。两种形态都钉：-ea 门禁下缺键闸门立即
        // AssertionError（缺键=资源/类不同步或笔误，构建期错误——见 get 内闸门）；无 -ea
        // 生产维持「永不抛」回落 key 本身。
        setLocale(Locale.ENGLISH);
        try {
            String v = get("no.such.key");
            assert "no.such.key".equals(v) : "双缺应返回 key 本身, got " + v;
        } catch (AssertionError gate) {
            assert String.valueOf(gate.getMessage()).contains("no.such.key")
                : "缺键闸门消息应附键名, got " + gate.getMessage();
        }

        // ④ IAE（key/空 key/null locale）
        boolean threw = false;
        try { get(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null key 必须 IAE";
        threw = false;
        try { get(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空 key 必须 IAE";
        threw = false;
        try { setLocale(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null locale 必须 IAE";
        assert Locale.ENGLISH.equals(getLocale()) : "setLocale(null) 后 locale 应保持不变";

        // ⑤ 切换回 zh：恢复默认现场
        setLocale(Locale.SIMPLIFIED_CHINESE);
        assert "信息".equals(get("common.title.info"))
                : "切回 zh 后应恢复中文值, got " + get("common.title.info");
        assert Locale.SIMPLIFIED_CHINESE.equals(getLocale()) : "getLocale 应为 zh-CN";

        // ⑥ 三包 completeness（i18n 批 1 起）：键集两两相等 + 基础包值 == zh 包值
        //    + 批 1/批 2 键清单齐落（三包 keySet ⊇ BATCH1_KEYS/BATCH2_KEYS）+ en 值非空。
        //    显式加载三包（不经 get 缓存），键位漂移/漏落即刻暴露。
        ResourceBundle base6 = ResourceBundle.getBundle(BUNDLE_BASE, Locale.ROOT, UTF8_CONTROL);
        ResourceBundle zh6 = ResourceBundle.getBundle(BUNDLE_BASE, new Locale("zh", "CN"), UTF8_CONTROL);
        ResourceBundle en6 = ResourceBundle.getBundle(BUNDLE_BASE, Locale.ENGLISH, UTF8_CONTROL);
        // 包真身校验：若 messages_zh_CN/_en.properties 缺失，getBundle 会静默回落基础包，
        // 键集相等断言即空转——先断言各自命中本语言包。
        assert new Locale("zh", "CN").equals(zh6.getLocale())
                : "zh_CN 应命中 messages_zh_CN.properties, got locale=" + zh6.getLocale();
        assert Locale.ENGLISH.equals(en6.getLocale())
                : "en 应命中 messages_en.properties, got locale=" + en6.getLocale();
        assert base6.keySet().equals(zh6.keySet())
                : "基础包与 zh_CN 包键集不一致, 仅基础包有: " + diffKeys(base6, zh6) + ", 仅 zh 有: " + diffKeys(zh6, base6);
        assert base6.keySet().equals(en6.keySet())
                : "基础包与 en 包键集不一致, 仅基础包有: " + diffKeys(base6, en6) + ", 仅 en 有: " + diffKeys(en6, base6);
        for (String k : BATCH1_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 1 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH2_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 2 键三包应齐落, 缺失: " + k;
        }
        for (String k : base6.keySet()) {
            assert base6.getString(k).equals(zh6.getString(k))
                    : "基础包值应与 zh_CN 包同值: " + k + " '" + base6.getString(k) + "' vs '" + zh6.getString(k) + "'";
        }
        for (String k : BATCH1_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 1 键不得为空串: " + k;
        }
        for (String k : BATCH2_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 2 键不得为空串: " + k;
        }

        System.out.println("AstMessages self-check OK");
    }

    /** completeness 断言辅助：a 键集中不在 b 键集里的键（消息用；不修改任一集合）。 */
    private static java.util.Set<String> diffKeys(ResourceBundle a, ResourceBundle b) {
        java.util.Set<String> d = new java.util.TreeSet<String>(a.keySet());
        d.removeAll(b.keySet());
        return d;
    }
}
