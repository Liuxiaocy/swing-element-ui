package org.swelement.framework.util;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

/**
 * i18n 文案服务（P1-E）：ResourceBundle 承载 + Locale 切换 + 四级取值链
 * （目标语言包 → 基础包 messages.properties（zh-CN 内容）→ 代码内嵌 DEFAULTS 中文
 * 默认表 → key 本身兜底；缺键在 -ea 下构建期即爆，见 DEFAULTS 断言闸）。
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

    // ==================== 代码级中文默认表（裸键防线） ====================

    /**
     * 全量键的中文默认值（与基础包 messages.properties 同源同值）。四级取值链：
     * 当前语言包 → 基础包 → {@link #DEFAULTS} → key 本身。
     * <p>存在意义（用户裁定「任何情况下不出现裸键，中文默认」）：运行环境 classpath
     * 上的 properties 过期/缺失/被清理时（旧 IDE 输出目录、部分拷贝的部署包），
     * 界面仍显示正确中文而非键名。en 值不内嵌——en 由 en 包覆盖，缺项按中文默认
     * （en 包 completeness 自检防漂移，见 selfCheck）。</p>
     * <p>同步纪律：键/值改动必须同步本表与三包（selfCheck 双向断言 DEFAULTS ⇄ 基础包）。
     * 由 build-probe2/DumpDefaults 运行时 dump 机械生成，禁手抄。</p>
     */
    private static final java.util.Map<String, String> DEFAULTS = new java.util.HashMap<String, String>();
    static {
        DEFAULTS.put("alarm.accessible.summary", "报警面板：未确认 {0} 条，共 {1} 条");
        DEFAULTS.put("alarm.confirm", "确认");
        DEFAULTS.put("alarm.empty", "无报警");
        DEFAULTS.put("alarm.title", "报警");
        DEFAULTS.put("alarm.unacknowledged", "未确认 {0}");
        DEFAULTS.put("boxplot.max", "最大值");
        DEFAULTS.put("boxplot.median", "中位数");
        DEFAULTS.put("boxplot.min", "最小值");
        DEFAULTS.put("boxplot.outliers", "异常点");
        DEFAULTS.put("boxplot.outliers.count", "{0} 个");
        DEFAULTS.put("button.loading", "加载中");
        DEFAULTS.put("calendar.month.short", "{0}月");
        DEFAULTS.put("calendar.month.title", "{0} 年 {1} 月");
        DEFAULTS.put("calendar.weekday.fri", "五");
        DEFAULTS.put("calendar.weekday.mon", "一");
        DEFAULTS.put("calendar.weekday.sat", "六");
        DEFAULTS.put("calendar.weekday.sun", "日");
        DEFAULTS.put("calendar.weekday.thu", "四");
        DEFAULTS.put("calendar.weekday.tue", "二");
        DEFAULTS.put("calendar.weekday.wed", "三");
        DEFAULTS.put("candlestick.change", "涨跌幅");
        DEFAULTS.put("candlestick.close", "收");
        DEFAULTS.put("candlestick.high", "高");
        DEFAULTS.put("candlestick.low", "低");
        DEFAULTS.put("candlestick.open", "开");
        DEFAULTS.put("cascader.placeholder", "请选择");
        DEFAULTS.put("common.title.error", "错误");
        DEFAULTS.put("common.title.info", "信息");
        DEFAULTS.put("common.title.success", "成功");
        DEFAULTS.put("common.title.warning", "警告");
        DEFAULTS.put("controlchart.normal", "正常");
        DEFAULTS.put("controlchart.rule", "判异");
        DEFAULTS.put("controlchart.value", "值");
        DEFAULTS.put("controlchart.violation", "违规：{0}");
        DEFAULTS.put("datepicker.placeholder", "选择日期");
        DEFAULTS.put("datepicker.range.separator", "  至  ");
        DEFAULTS.put("datepicker.today.hint", "点击今天: {0}");
        DEFAULTS.put("descriptions.accessible.name", "{0}：{1} 项");
        DEFAULTS.put("descriptions.title.default", "描述列表");
        DEFAULTS.put("dynamicform.rule.invalid-format", "{0} 格式不正确");
        DEFAULTS.put("dynamicform.rule.must-check", "{0} 必须勾选");
        DEFAULTS.put("empty.default", "暂无数据");
        DEFAULTS.put("form.validation.date", "{0}日期格式应为 yyyy-MM-dd");
        DEFAULTS.put("form.validation.email", "邮箱格式不正确");
        DEFAULTS.put("form.validation.maxlength", "{0}不超过{1}个字符");
        DEFAULTS.put("form.validation.minlength", "{0}至少{1}个字符");
        DEFAULTS.put("form.validation.number", "{0}必须是数字");
        DEFAULTS.put("form.validation.phone", "手机号格式不正确");
        DEFAULTS.put("form.validation.required", "{0}不能为空");
        DEFAULTS.put("messagebox.button.cancel", "取消");
        DEFAULTS.put("messagebox.button.ok", "确定");
        DEFAULTS.put("messagebox.question.title", "确认");
        DEFAULTS.put("messagebox.title.default", "消息");
        DEFAULTS.put("pagination.go-to", "前往");
        DEFAULTS.put("pagination.page", "页");
        DEFAULTS.put("pagination.total", "共 {0} 条");
        DEFAULTS.put("pareto.accessible.summary", "帕累托图：共 {0} 项，首位 {1} {2}");
        DEFAULTS.put("pareto.legend.count", "频次");
        DEFAULTS.put("pareto.legend.cumulative", "累积%");
        DEFAULTS.put("pie.item", "项目 {0}");
        DEFAULTS.put("pie.percent", "占比");
        DEFAULTS.put("radar.dimension", "维度 {0}");
        DEFAULTS.put("radar.min.dimensions", "雷达图至少需要 3 个维度");
        DEFAULTS.put("scanfield.accessible.name", "扫码输入：{0}");
        DEFAULTS.put("scatter.size", "大小");
        DEFAULTS.put("select.no-match", "无匹配数据");
        DEFAULTS.put("select.selected.count", "已选 {0} 项");
        DEFAULTS.put("table.filter.clear", "清除");
        DEFAULTS.put("table.filter.contains", "包含…");
        DEFAULTS.put("table.filter.title", "筛选");
        DEFAULTS.put("table.paste.rejected", "粘贴被拒绝：第 {0} 行第 {1} 格「{2}」与列「{3}」类型不符");
        DEFAULTS.put("table.paste.unavailable", "粘贴失败：剪贴板内容不可用");
        DEFAULTS.put("table.summary.total", "合计");
        DEFAULTS.put("timepicker.hour", "时");
        DEFAULTS.put("timepicker.minute", "分");
        DEFAULTS.put("timepicker.second", "秒");
        DEFAULTS.put("transfer.empty", "无数据");
        DEFAULTS.put("transfer.title.left", "列表");
        DEFAULTS.put("transfer.title.right", "已选");
        DEFAULTS.put("upload.accessible.name", "附件上传：{0} 个条目");
        DEFAULTS.put("upload.canceled", "已取消");
        DEFAULTS.put("upload.clear-completed", "清除已完成");
        DEFAULTS.put("upload.completed", "{0}/{1} 已完成");
        DEFAULTS.put("upload.empty.hint", "拖拽文件到此处，或点击选择");
        DEFAULTS.put("upload.failed", "失败：{0}");
        DEFAULTS.put("upload.failed.default", "传输失败");
        DEFAULTS.put("upload.filter.description", "允许的文件");
        DEFAULTS.put("upload.pick", "选择文件");
        DEFAULTS.put("upload.retry", "重试");
        DEFAULTS.put("upload.waiting", "等待");
        DEFAULTS.put("wafermap.baseline", "基线: {0}");
        DEFAULTS.put("waterfall.cumulative", "累计");
        DEFAULTS.put("waterfall.increment", "增量");
        DEFAULTS.put("wizard.finish", "完成");
        DEFAULTS.put("wizard.next", "下一步");
        DEFAULTS.put("wizard.prev", "上一步");
        DEFAULTS.put("wizard.step.accessible", "向导步骤：{0}");
    }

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
                // 三级回落终点 → 第四级：代码内嵌中文默认表（裸键防线——运行环境
                // classpath 上的 properties 过期/缺失时界面仍显示正确中文）。
                // DEFAULTS 仍缺 = 键名笔误/表漂移：门禁/自检全程 -ea 立即爆；生产回落 key。
                String fb = DEFAULTS.get(key);
                if (fb != null) return fb;
                assert false : "i18n 键在三包与 DEFAULTS 中均缺失: " + key;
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
        "pagination.total", "pagination.go-to", "pagination.page",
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
        "upload.empty.hint", "upload.pick", "upload.clear-completed", "upload.retry",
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
        "select.no-match", "select.selected.count",
        // AstTable（1）
        "table.summary.total",
        // AstForm（1）
        "form.validation.date",
        // AstDynamicForm（2）
        "dynamicform.rule.must-check", "dynamicform.rule.invalid-format",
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

    /** 自检：zh 默认值 / setLocale(ENGLISH) 英文值 / 四级取值链 / getFmt 参数化 / IAE / 切换回 zh / 三包 completeness。 */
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
        // DEFAULTS ⇄ 基础包 双向一致（内嵌中文默认表与资源包防漂移；新增键漏同步即红）
        java.util.Set<String> baseKeys = new java.util.HashSet<String>(base6.keySet());
        java.util.Set<String> onlyDef = new java.util.HashSet<String>(DEFAULTS.keySet());
        onlyDef.removeAll(baseKeys);
        java.util.Set<String> onlyBase = new java.util.HashSet<String>(baseKeys);
        onlyBase.removeAll(DEFAULTS.keySet());
        assert DEFAULTS.keySet().equals(baseKeys)
            : "DEFAULTS 与基础包键集不一致, 仅表有: " + new java.util.TreeSet<String>(onlyDef)
              + ", 仅包有: " + new java.util.TreeSet<String>(onlyBase);
        for (String k : DEFAULTS.keySet())
            assert DEFAULTS.get(k).equals(base6.getString(k))
                : "DEFAULTS 值与基础包不一致: " + k;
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
