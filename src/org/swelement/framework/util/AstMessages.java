package org.swelement.framework.util;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

import org.swelement.core.AstLog;
import org.swelement.core.GlobalSwitch;

/**
 * i18n 文案服务（P1-E）：ResourceBundle 承载 + Locale 切换 + 两级取值链
 * （当前语言包——父链通到基础包 messages.properties（中文）—— → key 本身兜底；
 * 回落终点是键名本身并每键告警一次，键名笔误由门禁 I18nKeyCheck 静态发现，自检运行期
 * 出现缺键告警时门禁判失败（tools/run-checks.py））。资源包整个不在类路径上时界面显示键名，
 * 并每个进程打一条 error 说明原因（2026-12-08 两处同步：基础包 + 英文包，不再内嵌默认表）。
 * <p>
 * JDK 8 适配：自定义 Control 以 UTF-8 读 properties（默认 ISO-8859-1 会乱码）。
 * V1 语义：{@link #setLocale} 后新取值生效；已渲染组件不自动刷新（V2 全局监听）。
 * 线程：静态状态都是 volatile，get 线程安全；切换的线程契约见 {@link #setLocale}。
 * </p>
 */
public final class AstMessages {
    /** 资源基名。 */
    public static final String BUNDLE_BASE = "org.swelement.resources.messages";

    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstMessages.class);

    private static volatile Locale locale = Locale.SIMPLIFIED_CHINESE;
    private static volatile ResourceBundle bundle = null;
    /** 最近一次加载失败的语言：ResourceBundle 找不到包靠抛异常表达，逐次取文案都抛一遍太贵，同一语言只试一次。 */
    private static volatile Locale loadFailedFor;

    /**
     * 取包用的类加载器。默认是一个私有垫片（父委托到真实加载器）：ResourceBundle 的缓存键只含
     * （包名、语言、类加载器）不含 Control，应用若抢先用默认 Control 读过同一资源包（JDK 8 上按
     * ISO-8859-1 解码），垫片的缓存键与它的不同，库里取到的仍是 UTF-8 的那份（设计文档 2026-12-08，
     * 决策日志其六的收口）。垫片的 getResourceAsStream 直接委托真实加载器的同名方法：宿主若只在
     * 流级覆写加载器（虚拟化/解密类加载器），行为与改造前逐字节相同。创建垫片受 SecurityManager
     * 限制时告警一次并退回真实加载器——那时串味风险回来，但比整库类初始化失败好。
     * 包私有：检查换一个找不到资源的加载器，演练「资源包缺失」。
     */
    static volatile ClassLoader loader = defaultLoader();

    /** 垫片工厂：静态初始化期调用；SecurityManager 拦「createClassLoader」权限时降级为真实加载器。 */
    private static ClassLoader defaultLoader() {
        final ClassLoader real = AstMessages.class.getClassLoader();
        try {
            return new ClassLoader(real) {
                @Override
                public java.io.InputStream getResourceAsStream(String name) {
                    return real.getResourceAsStream(name);   // 与改造前「直接用真实加载器读流」等价
                }
            };
        } catch (SecurityException e) {
            LOG.warn("无法创建垫片类加载器（SecurityManager），资源包缓存键与应用共享，"
                    + "默认 Control 先读可能串味: " + e);
            return real;
        }
    }

    /** 资源包缺失的说明已打过（每进程一次）。 */
    private static final java.util.concurrent.atomic.AtomicBoolean BUNDLE_MISSING_REPORTED =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    /** 已告警过的缺失文案键（每键每进程告警一次，防刷屏）。 */
    private static final java.util.Set<String> MISSING_WARNED =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

    /** 缺失文案键告警（每键每进程一次）。 */
    private static void warnMissingKey(String key) {
        if (MISSING_WARNED.add(key)) {
            LOG.warn("缺少文案键，界面显示键名: " + key);
        }
    }

    private AstMessages() {
    }

    private static final ResourceBundle.Control UTF8_CONTROL = new ResourceBundle.Control() {
        // 记录在案（审查定档 defer）：本 Control 无视请求的 format（java.class/java.properties），
        // 一律按 properties 读取——本库资源只有 .properties 一种形态。

        // 不按 JVM 默认语言回退：JDK 的默认做法是目标语言包找不到时再按系统默认语言找一轮，
        // 英文系统上 ja 因此拿到英文，行为随运行机器的系统语言而变（GitHub windows-latest 的
        // 系统语言是 en-US，CI 上自检③因此失败，2026-12-07）。取值链写明的是「目标语言包 →
        // 基础包」，与机器无关。
        @Override
        public Locale getFallbackLocale(String baseName, Locale locale) {
            return null;
        }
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

    /**
     * 语言变更监听器（批二十四 V2 兑现——已渲染组件自动刷新的广播通道）。
     * <p>镜像 {@code ThemeManager.ThemeChangeListener} 范式：identity 去重幂等注册、
     * 快照遍历、单监听器异常不阻断其他（经 AstLog 留痕）。广播在执行切换的线程上同步内联：
     * 有窗口显示时就是 EDT（线程契约见 {@link #setLocale}）。
     */
    public interface LocaleChangeListener {
        /**
         * 语言已切换（bundle 已指向新语言——监听器内取值即新文案）。
         *
         * @param oldLocale 旧语言
         * @param newLocale 新语言
         */
        void onLocaleChanged(Locale oldLocale, Locale newLocale);
    }

    /**
     * 监听器表（identity 语义；A1 · 2026-10-26 弱引用化——离屏构造组件随 GC 自动出表，
     * 活组件强达不丢广播；WeakListenerList 全操作 synchronized）。
     */
    private static final org.swelement.core.WeakListenerList<LocaleChangeListener> localeListeners =
            new org.swelement.core.WeakListenerList<LocaleChangeListener>();

    /**
     * 注册语言变更监听器（identity 去重幂等——重复注册同一实例只保留一条；null 忽略）。
     *
     * @param l 监听器；null 忽略
     */
    public static void addLocaleChangeListener(LocaleChangeListener l) {
        localeListeners.add(l);
    }

    /**
     * 摘除语言变更监听器（幂等；null 忽略）。
     *
     * @param l 监听器；null 忽略
     */
    public static void removeLocaleChangeListener(LocaleChangeListener l) {
        localeListeners.remove(l);
    }

    /** 广播语言变更（活监听器快照——顺带清理死引用；单监听器 RuntimeException 留痕不阻断）。 */
    private static void fireLocaleChanged(Locale oldL, Locale newL) {
        java.util.List<LocaleChangeListener> snapshot = localeListeners.snapshot();
        for (LocaleChangeListener l : snapshot) {
            try {
                l.onLocaleChanged(oldL, newL);
            } catch (RuntimeException e) {
                LOG.warn("locale listener threw: " + e);
            }
        }
    }

    /**
     * 切换语言（null → IAE）；此后 {@link #get} 走新语言，并同步广播
     * {@link LocaleChangeListener}（批二十四 V2：已渲染组件经基类默认钩
     * revalidate+repaint 自动刷新；构造期缓存文案的组件重写 onLocaleUpdated 重建）。
     * <p>
     * 线程契约（开发规范 §6.2，{@link org.swelement.core.GlobalSwitch}）：调用线程是 EDT 或者没有窗口正在显示时，
     * 切换在调用线程上同步执行；有窗口正在显示而从别的线程调用时，切换投递到 EDT、稍后才生效，并告警一次。
     * null 校验留在调用线程上。清缓存和发布新语言在同一段临界区里做，并发的 {@link #get} 不会把旧语言包写回缓存。
     */
    public static void setLocale(final Locale l) {
        if (l == null) throw new IllegalArgumentException("locale must not be null");
        GlobalSwitch.run("AstMessages.setLocale", new Runnable() { public void run() {
            Locale old;
            synchronized (AstMessages.class) {
                // 与 get 的懒加载同一段临界区：清缓存和发布新语言之间，不夹着一次旧语言包的写回。
                // 先清后发布：并发的 get 看到空缓存时一定会重新加载
                old = locale;
                bundle = null;
                loadFailedFor = null;
                locale = l;
            }
            if (!old.equals(l)) fireLocaleChanged(old, l);
        }});
    }

    /** 当前语言。 */
    public static Locale getLocale() {
        return locale;
    }

    /** 取文案：当前语言包（父链通到基础包）→ key 本身（永不抛；缺键告警一次）。 */
    public static String get(String key) {
        if (key == null || key.isEmpty()) throw new IllegalArgumentException("key must not be null or empty: " + key);
        // 并发不变量：synchronized 段之后不得再读 volatile bundle——并发 setLocale 置 null
        // 会让复评 NPE（违背"永不抛"契约）；全程用局部变量 b 承载。
        ResourceBundle b = bundle;
        while (b == null) {
            synchronized (AstMessages.class) {
                b = bundle;                               // 等锁期间别的线程可能已经加载好了
                if (b != null) break;
                Locale target = locale;
                if (target.equals(loadFailedFor)) break;  // 这一语言已经试过：资源包整个不在类路径上（见 loadBundle）
                ResourceBundle loaded = loadBundle(target);
                if (target.equals(locale)) {             // 同锁不变量下的第二道防线：setLocale 与本段同一段临界区，
                                           // 加载期间语言本不会变；防线防的是将来把 setLocale 挪出临界区的回归
                    if (loaded == null) loadFailedFor = target;
                    b = bundle = loaded;
                    break;
                }
            }
        }
        if (b == null) {
            // 资源包整个不在类路径上：已每进程告警一次（见 loadBundle），这里只显示键名
            return key;
        }
        try {
            return b.getString(key);
        } catch (java.util.MissingResourceException e) {
            // 取值链的终点：返回键名并告警一次。不用 assert（开发规范 §12.1）——
            // -da 下静默、-ea 下抛错，行为随启动参数变，也违背本方法「永不抛」的约定。
            // 键名笔误由门禁的 I18nKeyCheck 静态发现。
            warnMissingKey(key);
            return key;
        }
    }

    /**
     * 按语言加载资源包。类路径上一份都没有时返回 null，并每个进程只打一条 error 说明原因（带资源基名）——
     * 原先这种打包或部署的错误被代码内嵌的默认表盖住，界面上看不出来。
     */
    private static ResourceBundle loadBundle(Locale target) {
        try {
            return ResourceBundle.getBundle(BUNDLE_BASE, target, loader, UTF8_CONTROL);
        } catch (java.util.MissingResourceException e) {
            if (BUNDLE_MISSING_REPORTED.compareAndSet(false, true)) {
                LOG.error("文案资源包不在类路径上，界面显示键名：找不到 " + BUNDLE_BASE + ".properties");
            }
            return null;
        }
    }

    /** 参数化文案（MessageFormat，按当前 Locale）。 */
    public static String getFmt(String key, Object... args) {
        return new java.text.MessageFormat(get(key), locale).format(args, new StringBuffer(), null).toString();
    }

    // ==================== 自检（java -ea）====================

    /** 两包 18 键（spec §3 Inventory + P2-C pareto.legend.*）：逐一可取且非空——键位缺失/空值即刻暴露。 */
    private static final String[] KEYS = {
        "common.title.info", "common.title.success", "common.title.warning", "common.title.error",
        "messagebox.button.ok", "messagebox.button.cancel",
        "pagination.total", "pagination.go-to", "pagination.page",
        "empty.default",
        "form.validation.required", "form.validation.minlength", "form.validation.maxlength",
        "form.validation.email", "form.validation.phone", "form.validation.number",
        "pareto.legend.count", "pareto.legend.cumulative",
    };

    /** i18n 批 1 新增键（34；spec 2026-09-27-i18n-assessment §6 首批清单）：两包齐落断言用。 */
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

    /** i18n 批 2 新增键（45；spec 2026-09-27-i18n-assessment §4 批 2 清单）：两包齐落断言用。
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

    /** i18n 批 3 新增键（4；2026-09-28 路线图批次 A：AstForm 校验规则补齐）：两包齐落断言用。 */
    private static final String[] BATCH3_KEYS = {
        "form.validation.range", "form.validation.date-range",
        "form.validation.cross.date-after", "form.validation.cross.equals",
    };

    /** i18n 批 4 新增键（2；2026-09-28 SPC MR 副图判异/hover）：两包齐落断言用。
     *  判异行复用 controlchart.rule/violation/normal（既有键）。 */
    private static final String[] BATCH4_KEYS = {
        "spc.mr.value", "spc.mr.ucl",
    };

    /** i18n 批 5 新增键（6；2026-09-28 SPC X̄-R 子组变体 hover/图题）：两包齐落断言用。
     *  判异行复用 controlchart.rule/violation/normal（既有键）。 */
    private static final String[] BATCH5_KEYS = {
        "spc.xbar.mean", "spc.xbar.range", "spc.xbar.ucl", "spc.xbar.lcl",
        "spc.xbar.r-ucl", "spc.xbar.r-lcl",
    };

    /** i18n 批 6 新增键（2；2026-09-30 组合层首期：AstFilterBar 声明式筛选条）：两包齐落断言用。 */
    private static final String[] BATCH6_KEYS = {
        "filterbar.query", "filterbar.reset",
    };

    /** i18n 批 7 新增键（2；2026-09-30 组合层首期：AstFormDialog Spec 驱动弹窗表单。
     *  取消按钮复用 messagebox.button.cancel，不另立键）：两包齐落断言用。 */
    private static final String[] BATCH7_KEYS = {
        "formdialog.submit", "formdialog.saving",
    };

    /** i18n 批 8 新增键（11；2026-09-30 组合层首期：AstCrudPage 三通道工作台。
     *  确认框标题/按钮复用 messagebox.* 既有键）：两包齐落断言用。 */
    private static final String[] BATCH8_KEYS = {
        "crudpage.create", "crudpage.delete", "crudpage.delete-confirm", "crudpage.delete-none",
        "crudpage.dirty-commit", "crudpage.dirty-confirm-commit", "crudpage.dirty-confirm-discard",
        "crudpage.dirty-count", "crudpage.dirty-discard", "crudpage.load-error",
        "crudpage.load-error-title",
    };

    /** i18n 批 9 新增键（55；2026-09-30 组合层 demo 批：Showcase「聚合组件」分类 +
     *  AstCrudPage/AstFormDialog 两演示节文案。节点内文案键复用 demo.crudpage.col-*
     *  列名键作 FilterBar 字段标签/FormDialog 字段标签，跨页复用同 demo.status.* 先例）：
     *  两包齐落断言用。 */
    private static final String[] BATCH9_KEYS = {
        // 注册表（分类 + 两 Entry 的显示名/关键词）
        "demo.category.composite",
        "demo.component.crudpage", "demo.keywords.crudpage",
        "demo.component.formdialog", "demo.keywords.formdialog",
        // AstCrudPage 演示节（33）
        "demo.crudpage.async-hint", "demo.crudpage.col-code", "demo.crudpage.col-date",
        "demo.crudpage.col-name", "demo.crudpage.col-qty", "demo.crudpage.col-type",
        "demo.crudpage.create-title", "demo.crudpage.deleted", "demo.crudpage.dirty-hint",
        "demo.crudpage.echo-created", "demo.crudpage.echo-deleted", "demo.crudpage.echo-init",
        "demo.crudpage.echo-updated", "demo.crudpage.edit-title", "demo.crudpage.fail-armed",
        "demo.crudpage.fail-next", "demo.crudpage.mat-1", "demo.crudpage.mat-2",
        "demo.crudpage.mat-3", "demo.crudpage.mat-4", "demo.crudpage.mat-5", "demo.crudpage.mat-6",
        "demo.crudpage.memory-hint", "demo.crudpage.mode-async", "demo.crudpage.mode-memory",
        "demo.crudpage.section", "demo.crudpage.to-async", "demo.crudpage.to-memory",
        "demo.crudpage.toolbar-hint", "demo.crudpage.type-aux", "demo.crudpage.type-raw",
        "demo.crudpage.type-spare", "demo.crudpage.type-std",
        // AstFormDialog 演示节（17）
        "demo.formdialog.async-boom", "demo.formdialog.async-btn", "demo.formdialog.async-done",
        "demo.formdialog.async-hint", "demo.formdialog.async-title", "demo.formdialog.boom-title",
        "demo.formdialog.contract-hint",
        "demo.formdialog.create-title", "demo.formdialog.echo-init", "demo.formdialog.edit-btn",
        "demo.formdialog.edit-echo", "demo.formdialog.edit-hint", "demo.formdialog.edit-title",
        "demo.formdialog.saved", "demo.formdialog.section", "demo.formdialog.sync-btn",
        "demo.formdialog.sync-hint",
    };

    /** i18n 批 10 新增键（1；2026-09-30 组合层批二：AstMasterDetailView 主从视图占位文案）：
     *  两包齐落断言用。 */
    private static final String[] BATCH10_KEYS = {
        "masterview.placeholder",
    };

    /** i18n 批 11 新增键（45；2026-09-30 组合层批二收尾：KpiBoard/MasterDetailView 演示节
     *  ——注册表 4 + 指标墙节 23 + 主从视图节 18）：两包齐落断言用。 */
    private static final String[] BATCH11_KEYS = {
        "demo.component.kpiboard", "demo.component.masterview",
        "demo.keywords.kpiboard", "demo.keywords.masterview",
        // AstKpiBoard 演示节（23）
        "demo.kpiboard.section", "demo.kpiboard.hint-scroll", "demo.kpiboard.hint-badge",
        "demo.kpiboard.refresh", "demo.kpiboard.click-toast",
        "demo.kpiboard.unit-pcs", "demo.kpiboard.unit-percent", "demo.kpiboard.unit-kwh",
        "demo.kpiboard.unit-min", "demo.kpiboard.unit-sec", "demo.kpiboard.unit-order",
        "demo.kpiboard.kpi-output", "demo.kpiboard.kpi-yield", "demo.kpiboard.kpi-oee",
        "demo.kpiboard.kpi-energy", "demo.kpiboard.kpi-wip", "demo.kpiboard.kpi-takt",
        "demo.kpiboard.kpi-fpy", "demo.kpiboard.kpi-downtime", "demo.kpiboard.kpi-shipment",
        "demo.kpiboard.kpi-attendance", "demo.kpiboard.kpi-defect", "demo.kpiboard.kpi-grade",
        // AstMasterDetailView 演示节（18；列名/类型/前六物料复用 demo.crudpage.*，备注标签
        // 复用 demo.descriptions.label-remark）
        "demo.masterview.section", "demo.masterview.hint-select", "demo.masterview.hint-renderer",
        "demo.masterview.hint-boundary", "demo.masterview.clear-sel", "demo.masterview.clear-echo",
        "demo.masterview.select-echo", "demo.masterview.echo-init", "demo.masterview.detail-title",
        "demo.masterview.mat-7", "demo.masterview.mat-8", "demo.masterview.mat-9",
        "demo.masterview.mat-10", "demo.masterview.mat-11", "demo.masterview.mat-12",
        "demo.masterview.remark-a", "demo.masterview.remark-b", "demo.masterview.remark-c",
    };


    /** i18n 批 12 新增键（21+6；2026-09-30 组合层批三双件合并：AstSpcAnalysisPage 21 键 +
     *  AstDeviceMonitorView 6 键。I-MR/X̄-R/I、Cp/Cpk/σ̂/μ、Nelson、"USL"/"LSL"、
     *  "MR-UCL"/"R-UCL"/"R-LCL" 为 SPC 标准记号不翻译；判异行复用 controlchart.* 既有键）：
     *  两包齐落断言用。 */
    private static final String[] BATCH12_KEYS = {
        // 模式切换（AstSegmented 三段）
        "spcpage.mode.imr", "spcpage.mode.xbar-r", "spcpage.mode.i",
        // 底部双面板标题 + 判异清单三列名
        "spcpage.panel.violations", "spcpage.panel.capability",
        "spcpage.col.sample", "spcpage.col.rule", "spcpage.col.desc",
        // 能力面板五条目 + 未设规格限占位
        "spcpage.cap.cp", "spcpage.cap.cpk", "spcpage.cap.sigma", "spcpage.cap.mean",
        "spcpage.cap.violation-ratio", "spcpage.spec-unset",
        // 判异规则说明（Nelson R1-R4 + 内建超限规则三 id）
        "spcpage.rule.r1", "spcpage.rule.r2", "spcpage.rule.r3", "spcpage.rule.r4",
        "spcpage.rule.mr-ucl", "spcpage.rule.r-ucl", "spcpage.rule.r-lcl",
        // 设备监控墙（状态五名〔四态 + 未设默认〕+ 空态描述）
        "devicemonitor.empty", "devicemonitor.status.fault", "devicemonitor.status.idle",
        "devicemonitor.status.offline", "devicemonitor.status.running",
        "devicemonitor.status.unset",
    };

    /** i18n 批 13 新增键（36；2026-09-30 组合层批三收尾：SpcAnalysisPage/DeviceMonitorView
     *  演示节——注册表 4 + SPC 分析页节 12 + 设备监控墙节 20。SPC 记号 / 单位为 locale
     *  中性串；节点内复用 demo.common.ops）：两包齐落断言用。 */
    private static final String[] BATCH13_KEYS = {
        "demo.component.spcpage", "demo.component.devicemonitor",
        "demo.keywords.spcpage", "demo.keywords.devicemonitor",
        // AstSpcAnalysisPage 演示节（12）
        "demo.spcpage.section", "demo.spcpage.hint-mode", "demo.spcpage.hint-panels",
        "demo.spcpage.hint-spec", "demo.spcpage.hint-labels", "demo.spcpage.sample-label",
        "demo.spcpage.sample-spike", "demo.spcpage.sample-drift", "demo.spcpage.sample-steady",
        "demo.spcpage.rules-label", "demo.spcpage.rules-all", "demo.spcpage.rules-r1",
        // AstDeviceMonitorView 演示节（20）
        "demo.devicemonitor.section", "demo.devicemonitor.hint-status",
        "demo.devicemonitor.hint-metrics", "demo.devicemonitor.hint-live",
        "demo.devicemonitor.live", "demo.devicemonitor.fault-toast",
        "demo.devicemonitor.dev-cnc", "demo.devicemonitor.dev-agv",
        "demo.devicemonitor.dev-oven", "demo.devicemonitor.dev-air",
        "demo.devicemonitor.dev-inspect", "demo.devicemonitor.dev-assembly",
        "demo.devicemonitor.dev-washer", "demo.devicemonitor.dev-conveyor",
        "demo.devicemonitor.m-load", "demo.devicemonitor.m-speed",
        "demo.devicemonitor.m-furnace", "demo.devicemonitor.m-oxygen",
        "demo.devicemonitor.m-pressure", "demo.devicemonitor.m-takt",
    };

    /** i18n 批 14 新增键（1+2；2026-09-30 双件合并：AstWizard 校验错误兜底 1 键 +
     *  AstUpload 队列摘要联动 2 键——DynamicForm UPLOAD 摘要行「N 个文件 / N 个文件，
     *  M 个失败」）：两包齐落断言用。 */
    private static final String[] BATCH14_KEYS = {
        "wizard.validation-failed",
        "form.field.upload-failed", "form.field.upload-summary",
    };

    /** i18n 批 15 新增键（6；2026-09-30 组合层复审 docs/demo 批：demoWizard 定制错误
     *  文案路（validateMessage → demo.wizard.step-error）1 键 + demoUpload 队列摘要
     *  演示行（按钮/行标/边界提示/分号文件名/回显）5 键）：两包齐落断言用。 */
    private static final String[] BATCH15_KEYS = {
        "demo.wizard.step-error",
        "demo.upload.summary-btn", "demo.upload.summary-echo",
        "demo.upload.summary-hint", "demo.upload.summary-row-label",
        "demo.upload.file-semicolon",
    };

    /** i18n 批 16 新增键（26+17+8；2026-10-01 组合层批四三件合并：AstWorkOrderReportPage
     *  工单报工台 26 键〔工单卡 7/表单 7/下拉占位 1/今日报工 7/汇总 3/全零警告 1〕+
     *  AstBomExplorerView BOM 浏览器 17 键〔树表五列名/详情六标签/详情标题/占位/空 BOM/类型三名〕+
     *  AstTraceabilityView 批次追溯 8 键〔占位/空时间线/步骤单位/Kind 四名/后缀〕）：
     *  两包齐落断言用。 */
    private static final String[] BATCH16_KEYS = {
        "woreport.wo.title", "woreport.wo.id", "woreport.wo.material",
        "woreport.wo.planned", "woreport.wo.completed", "woreport.wo.progress",
        "woreport.wo-empty",
        "woreport.form.title", "woreport.form.station", "woreport.form.team",
        "woreport.form.good", "woreport.form.defect", "woreport.form.scrap",
        "woreport.form.submit",
        "woreport.option.placeholder",
        "woreport.today.title", "woreport.col.time", "woreport.col.station",
        "woreport.col.good", "woreport.col.defect", "woreport.col.scrap",
        "woreport.col.team",
        "woreport.sum.good", "woreport.sum.defect", "woreport.sum.scrap",
        "woreport.warn-all-zero",
        "bom.col.material", "bom.col.name", "bom.col.qty", "bom.col.unit", "bom.col.type",
        "bom.detail.title",
        "bom.detail.material", "bom.detail.name", "bom.detail.qty",
        "bom.detail.unit", "bom.detail.type", "bom.detail.depth",
        "bom.placeholder", "bom.empty",
        "bom.type.raw", "bom.type.semifinished", "bom.type.finished",
        "trace.placeholder", "trace.timeline.empty", "trace.step.unit",
        "trace.kind.incoming", "trace.kind.process", "trace.kind.product", "trace.kind.shipment",
        "trace.kind.suffix",
    };

    /** i18n 批 17 新增键（60；2026-10-01 组合层批四收尾：三件演示节——AstWorkOrderReportPage
     *  22 键〔注册 2 + 节 1 + 提示 7 + 物料/工位/班组 6 + 工单切换 2 + 回显 4〕+
     *  AstBomExplorerView 17 键〔注册 2 + 节 1 + 提示 6 + 按钮 4 + 回显 2 + renderer 详情 2〕+
     *  AstTraceabilityView 21 键〔注册 2 + 节 1 + 提示 5 + 回显 4 + 物料 4 + 工序步骤 5〕
     *  ——节点名复用既有 demo.bom.assembly 等 7 键，renderer 详情标签复用 bom.detail.*）：
     *  两包齐落断言用。 */
    private static final String[] BATCH17_KEYS = {
        "demo.component.woreport", "demo.keywords.woreport",
        "demo.woreport.section", "demo.woreport.hint-wo", "demo.woreport.hint-form",
        "demo.woreport.hint-zero", "demo.woreport.hint-continue", "demo.woreport.hint-reject",
        "demo.woreport.hint-today", "demo.woreport.hint-unset", "demo.woreport.wo-material",
        "demo.woreport.st-bending", "demo.woreport.st-welding",
        "demo.woreport.team-a", "demo.woreport.team-b", "demo.woreport.team-c",
        "demo.woreport.wo-clear-btn", "demo.woreport.wo-set-btn",
        "demo.woreport.echo-label", "demo.woreport.echo-init",
        "demo.woreport.echo", "demo.woreport.echo-sum",
        "demo.component.bomexplorer", "demo.keywords.bomexplorer",
        "demo.bom.section", "demo.bom.hint-tree", "demo.bom.hint-select",
        "demo.bom.hint-renderer", "demo.bom.hint-qty", "demo.bom.hint-split",
        "demo.bom.hint-reload", "demo.bom.expand-all", "demo.bom.collapse-all",
        "demo.bom.custom-btn", "demo.bom.reload-btn", "demo.bom.echo-init",
        "demo.bom.echo", "demo.bom.render-title", "demo.bom.rd-children",
        "demo.component.traceability", "demo.keywords.traceability",
        "demo.trace.section", "demo.trace.hint-genealogy", "demo.trace.hint-suffix",
        "demo.trace.hint-timeline", "demo.trace.hint-weight", "demo.trace.hint-select",
        "demo.trace.echo-label", "demo.trace.echo-init", "demo.trace.echo",
        "demo.trace.none", "demo.trace.mat-finished", "demo.trace.mat-blank",
        "demo.trace.mat-ingot", "demo.trace.mat-steel",
        "demo.trace.step-1", "demo.trace.step-2", "demo.trace.step-3",
        "demo.trace.step-4", "demo.trace.step-5",
    };

    /** i18n 批 18 新增键（批五追加 V2-3/V2-4：AstMasterDetailView loader 失败呈现 +
     *  AstFormDialog 分步导航文案）：两包齐落断言用。 */
    private static final String[] BATCH18_KEYS = {
        "formdialog.step.next", "formdialog.step.prev",
        "masterview.load-error", "masterview.load-error-title",
    };

    /** i18n 批 19 新增键（15；2026-10-01 批六消费方升级 demo V2 四节增强——CrudPage 列设置
     *  开关 3 键 + KpiBoard 实时更新开关 2 键 + MasterDetailView 切异步开关 4 键 +
     *  FormDialog 分步表单按钮 6 键；另改值 1 键 demo.trace.hint-suffix——追溯节点视觉从
     *  文本后缀升级真彩类型点，非新增故不入本清单）：两包齐落断言用。 */
    private static final String[] BATCH19_KEYS = {
        "demo.crudpage.colpanel-on", "demo.crudpage.colpanel-off", "demo.crudpage.colpanel-hint",
        "demo.kpiboard.hint-live", "demo.kpiboard.live",
        "demo.masterview.hint-loader", "demo.masterview.to-loader",
        "demo.masterview.to-memory", "demo.masterview.loader-echo",
        "demo.formdialog.steps-btn", "demo.formdialog.steps-title",
        "demo.formdialog.step-basic", "demo.formdialog.step-confirm",
        "demo.formdialog.steps-echo", "demo.formdialog.steps-hint",
    };

    /** i18n 批 20 新增键（3+4；2026-10-05 批七合并：P1 AstShellPage 工作台壳 3 键
     *  〔折叠 tooltip 双态 + 产品名默认〕+ P3 AstFormList 动态字段组 4 键〔组标题/
     *  删除/添加/空态〕；P2 AstSkeleton 1 键随其分支、P4 FormDrawer 零新键复用
     *  formdialog.*）：两包齐落断言用。 */
    private static final String[] BATCH20_KEYS = {
        "shell.collapse", "shell.expand", "shell.title.default",
        "formlist.group-title", "formlist.remove", "formlist.add", "formlist.empty",
    };

    /** i18n 批 21 新增键（54；2026-10-05 批七收尾 demo、2026-10-06 批八缩编 65→54——聚合分类四节——P1 AstShellPage
     *  工作台壳 27 键〔component/keywords + section/4 hints + 折叠·退出·页回显 + 三组
     *  菜单 8 名 + 四子页示意 4 + 工单表格 5〕+ P2 AstSkeleton 骨架屏 12 键〔六型行 +
     *  呼吸 + 数据↔骨架切换 + 真内容 4〕+ P3 AstFormList 动态字段组 14 键〔模板/收集/
     *  预填 + 类型三选 + 字段 2〕+ P4 AstFormDrawer 抽屉表单 12 键〔三路 echo + 两字段
     *  + 打开按钮〕；FormDrawer 组件键零新增复用 formdialog.*，本批全为 demo.* 键。
     *  2026-10-06 批八修订：双骨架统一为 ui.AstSkeleton 单组件（组合层类撤除），原 P2 骨架
     *  12 键缩 1——hint-kinds 保留并改八型口径，其余 11 键删除；skeleton.accessible.name
     *  与风格三键入账批 24）：两包齐落断言用。 */
    private static final String[] BATCH21_KEYS = {
        "demo.component.shellpage", "demo.keywords.shellpage",
        "demo.shell.section", "demo.shell.hint-nav", "demo.shell.hint-collapse",
        "demo.shell.hint-userarea", "demo.shell.hint-echo",
        "demo.shell.collapse", "demo.shell.logout", "demo.shell.page-echo",
        "demo.shell.nav-dashboard", "demo.shell.nav-overview", "demo.shell.nav-devices",
        "demo.shell.nav-production", "demo.shell.nav-orders", "demo.shell.nav-report",
        "demo.shell.nav-quality", "demo.shell.nav-spc",
        "demo.shell.page-overview", "demo.shell.page-devices",
        "demo.shell.page-report", "demo.shell.page-spc",
        "demo.shell.order-col-no", "demo.shell.order-col-status",
        "demo.shell.order-status-run", "demo.shell.order-status-wait", "demo.shell.order-status-done",
        "demo.skeleton.hint-kinds",
        "demo.component.formlist", "demo.keywords.formlist",
        "demo.formlist.section", "demo.formlist.hint", "demo.formlist.hint-collect",
        "demo.formlist.group-label", "demo.formlist.field-type", "demo.formlist.field-phone",
        "demo.formlist.type-mobile", "demo.formlist.type-tel", "demo.formlist.type-email",
        "demo.formlist.collect", "demo.formlist.collected", "demo.formlist.echo-init",
        "demo.component.formdrawer", "demo.keywords.formdrawer",
        "demo.formdrawer.section", "demo.formdrawer.hint", "demo.formdrawer.open-btn",
        "demo.formdrawer.title", "demo.formdrawer.field-name", "demo.formdrawer.field-qty",
        "demo.formdrawer.echo-init", "demo.formdrawer.echo-submitted",
        "demo.formdrawer.echo-invalid", "demo.formdrawer.echo-cancel",
    };

    /** i18n 批 21 新增键（9；2026-10-03 AstTreeSelect 树形选择组件——组件级筛选提示 1 键 +
     *  demo 页注册 2 键 + 两节标题/占位/提示/回显 6 键）：两包齐落断言用。 */
    private static final String[] BATCH22_KEYS = {
        "tree-select.filter-hint",
        "demo.component.tree-select", "demo.keywords.tree-select",
        "demo.tree-select.section", "demo.tree-select.filter-section",
        "demo.tree-select.placeholder", "demo.tree-select.hint",
        "demo.tree-select.selected", "demo.tree-select.none",
    };

    /** i18n 批 23 新增键（11；2026-10-03 远端 3c3c4aa ui.AstSkeleton 基础件 demo——四形态
     *  静态展示 + setActive 加载切换 + 扫光开关；原远端批号 20，2026-10-05 批七合并时
     *  本会话批 20 已被 shell+formlist 占用而改host至此；批八 2026-10-06 双骨架统一后本批
     *  全部 11 键为统一件服务，section/keywords 值已更新八型口径）：两包齐落断言用。 */
    private static final String[] BATCH23_KEYS = {
        "demo.component.skeleton", "demo.keywords.skeleton",
        "demo.skeleton.section", "demo.skeleton.switch-section",
        "demo.skeleton.start", "demo.skeleton.stop",
        "demo.skeleton.anim-on", "demo.skeleton.anim-off",
        "demo.skeleton.title", "demo.skeleton.loaded-1", "demo.skeleton.loaded-2",
    };

    /** i18n 批 24 新增/补账键（4；2026-10-06 批八双骨架统一为 ui.AstSkeleton 单组件——
     *  八型 Kind + 双动画风格 + setActive 交叉淡化）：风格切换按钮 2 键〔SHIMMER 扫光 /
     *  PULSE 呼吸〕+ 动画口径提示 1 键；另补账 skeleton.accessible.name（组合层骨架件
     *  2026-10-05 随类落的组件键，其批声明在批七合并中蒸发、此前无批次承载；批 21 缩编
     *  删除的 11 个组合层旧键见批 21 注释）：两包齐落断言用。 */
    private static final String[] BATCH24_KEYS = {
        "demo.skeleton.style-shimmer", "demo.skeleton.style-pulse",
        "demo.skeleton.hint-anim",
        "skeleton.accessible.name",
    };

    /** i18n 批 25 新增键（1；2026-10-06 批九 AstRecordList 记录列表〔ProList 对应〕——
     *  组件级仅全选头 1 键：行内容经 RecordSpec 由业务自备、加载态复用 AstSkeleton、
     *  空态复用 AstEmpty、装载错误复用 crudpage.load-error-*，demo 键随 demo 节批入账）：
     *  两包齐落断言用。 */
    private static final String[] BATCH25_KEYS = {
        "record-list.select-all",
    };

    /** i18n 批 26 新增键（9；2026-10-06 批九收尾 demo：AstRecordList 记录列表（ProList 对应）
     *  聚合分类一节——component/keywords + section/hint + 详情·刷新·勾选回显三钮 +
     *  勾选计数回显 {0} + 工位元信息样例）：两包齐落断言用。 */
    /** i18n 批 27 新增键（2；2026-10-06 批十 AstSectionCard 区块卡〔ProCard 对应〕——
     *  折叠钮文案双态（折叠态显示「展开」/展开态显示「折叠」），demo 键随 demo 节批入账）：
     *  两包齐落断言用。 */
    private static final String[] BATCH27_KEYS = {
        "section-card.collapse", "section-card.expand",
    };

    /** i18n 批 28 新增键（11；2026-10-06 批十收尾 demo：AstSectionCard 区块卡（ProCard 对应）
     *  聚合分类一节——component/keywords + section/hint + 双卡标题·页签·统计行 + 切换加载钮）：
     *  两包齐落断言用。 */
    /** i18n 批 29 新增键（1；2026-10-06 批十一 AstRecordList V2——跨页选择 demo 开关；hint 值更新随本批）。 */
    private static final String[] BATCH29_KEYS = {
        "demo.record-list.cross-page",
    };

    /** i18n 批 30 新增键（2；2026-10-06 批十三 AstDescCard 描述卡〔ProDescriptions 对应〕——
     *  编辑钮文案双态（浏览态「编辑」/编辑态「保存」），demo 键随 demo 节批入账）。 */
    private static final String[] BATCH30_KEYS = {
        "desc-card.edit", "desc-card.save",
    };

    /** i18n 批 31 新增键（12；2026-10-06 批十三收尾 demo：AstDescCard 描述卡
     *  （ProDescriptions 对应）聚合分类一节——component/keywords + section/hint +
     *  卡标题/四字段标签·值 + 保存通知两键）。 */
    /** i18n 批 32 新增键（1；2026-10-06 批十四 V2 体验清偿——DescCard 取消编辑钮；hover/split 无键）。 */
    private static final String[] BATCH32_KEYS = {
        "desc-card.cancel",
    };

    /** i18n 批 33 新增键（12；2026-10-06 批十六 AstApprovalView 审批流〔新场景〕——
     *  状态三/动作五/意见标签/驳回必填提示/同意驳回双钮，demo 键随 demo 节批入账）。 */
    /** i18n 批 34 新增键（10；2026-10-06 批十六收尾 demo：AstApprovalView 审批视图
     *  聚合分类一节——component/keywords + section/hint + 单号/三审批人/退回意见/回显）。 */
    /** i18n 批 35 新增键（13；2026-10-06 批十七 AstAndonBoard 安灯呼叫〔新场景〕——
     *  类型四/状态四/操作三钮/统计行/响应人回显，demo 键随 demo 节批入账）。 */
    /** i18n 批 36 新增键（11；2026-10-06 批十七收尾 demo：AstAndonBoard 安灯看板
     *  聚合分类一节——component/keywords + section/hint + 单号/两描述/变更通知/回显/过滤双钮）。 */
    /** i18n 批 37 新增键（11；2026-10-06 批十八 AstHandoverLog 交接班〔新场景〕——
     *  待办/交接两节标题与空态/班次警示/状态双态/确认钮/确认人/未完成计数，demo 键随 demo 批入账）。 */
    /** i18n 批 38 新增键（14；2026-10-06 批十八收尾 demo：AstHandoverLog 交接班
     *  聚合分类一节——component/keywords + section/hint + 单号/三班次/三待办/两说明/确认通知）。 */
    /** i18n 批 39 新增键（16；2026-10-06 批十九 AstIqcCard 来料检验〔新场景〕——
     *  信息三/列三/项目判定双钮/结论四态/提交·让步钮/未判提示/已提交，demo 键随 demo 批入账）。 */
    /** i18n 批 40 新增键（16；2026-10-06 批十九收尾 demo：AstIqcCard 来料检验
     *  聚合分类一节——component/keywords + section/hint + 单号/物料/批次/供应商/三项目六规格 + 提交通知）。 */
    /** i18n 批 41 新增键（1；2026-10-06 批二十复审——AstAndonBoard 行内响应钮默认响应人标识）。 */
    private static final String[] BATCH41_KEYS = {
        "andon.responder-default",
    };

    /** i18n 批 42 新增键（4；2026-10-10 批二十六 AstBarcode 条码：component/keywords +
     *  section/hint——Code 128-B 一维码展示组件，与扫码输入框成对）。 */
    private static final String[] BATCH42_KEYS = {
        "demo.component.barcode", "demo.keywords.barcode",
        "demo.barcode.section", "demo.barcode.hint",
    };

    /** i18n 批 43 新增键（4；2026-10-10 批二十七 AstQrCode 二维码：component/keywords +
     *  section/hint——QR Model 2 展示组件，码制三件套之二）。 */
    private static final String[] BATCH43_KEYS = {
        "demo.component.qrcode", "demo.keywords.qrcode",
        "demo.qrcode.section", "demo.qrcode.hint",
    };

    /** i18n 批 44 新增键（8；2026-10-10 批二十八 AstScheduleBoard 排产看板：
     *  统计头 / 列头 / 行负载 / 数量比 / 四状态名——组件级键）。 */
    private static final String[] BATCH44_KEYS = {
        "scheduleboard.summary", "scheduleboard.col-line",
        "scheduleboard.line-load", "scheduleboard.qty-fmt",
        "scheduleboard.status.planned", "scheduleboard.status.running",
        "scheduleboard.status.done", "scheduleboard.status.delayed",
    };

    /** i18n 批 45 新增键（4；2026-10-10 批二十八 demo：排产看板演示节）。 */
    private static final String[] BATCH45_KEYS = {
        "demo.component.schedule-board", "demo.keywords.schedule-board",
        "demo.scheduleboard.section", "demo.scheduleboard.hint",
    };

    /** i18n 批 46 新增键（15；2026-10-10 批二十九 AstChecklistCard 设备点检卡：
     *  头部三字段 / 列三 / 双判定钮与提交 / 三态结论 / 未检提示与已提交 / 备注前缀）。 */
    private static final String[] BATCH46_KEYS = {
        "checklist.info.device", "checklist.info.code", "checklist.info.checker",
        "checklist.col-item", "checklist.col-standard", "checklist.col-cycle",
        "checklist.btn-ok", "checklist.btn-abnormal", "checklist.btn-submit",
        "checklist.result.pending", "checklist.result.all-ok", "checklist.result.abnormal",
        "checklist.unchecked-hint", "checklist.submitted", "checklist.note-prefix",
    };

    /** i18n 批 47 新增键（4；2026-10-10 批二十九 demo：点检卡演示节）。 */
    private static final String[] BATCH47_KEYS = {
        "demo.component.checklist-card", "demo.keywords.checklist-card",
        "demo.checklistcard.section", "demo.checklistcard.hint",
    };

    /** i18n 批 48 新增键（4；2026-10-10 批三十二 AstWatermark 水印：component/keywords +
     *  section/hint——包装式水印容器）。 */
    private static final String[] BATCH48_KEYS = {
        "demo.component.watermark", "demo.keywords.watermark",
        "demo.watermark.section", "demo.watermark.hint",
    };

    /** i18n 批 49 新增键（4；2026-10-10 批三十三 AstBulletChart 子弹图：component/keywords +
     *  section/hint——第 20 图）。 */
    private static final String[] BATCH49_KEYS = {
        "demo.component.bullet-chart", "demo.keywords.bullet-chart",
        "demo.bulletchart.section", "demo.bulletchart.hint",
    };

    /** i18n 批 50 新增键（4；2026-10-10 批三十九 AstTour 新手引导：三导航钮 + 步号）。 */
    private static final String[] BATCH50_KEYS = {
        "tour.btn-prev", "tour.btn-next", "tour.btn-done", "tour.step-of",
    };

    /** i18n 批 51 新增键（5；2026-10-10 批三十九 demo：新手引导演示节）。 */
    private static final String[] BATCH51_KEYS = {
        "demo.component.tour", "demo.keywords.tour",
        "demo.tour.section", "demo.tour.hint", "demo.tour.start",
    };

    /** i18n 批 52 新增键（1；2026-10-11 批四十 AstTable 无障碍语义名）。 */
    private static final String[] BATCH52_KEYS = {
        "table.accessible.name",
    };

    /** i18n 批 53 新增键（7；2026-10-11 批四十五 AstResult 结果页：component/keywords/section/hint + 三钮文案）。 */
    private static final String[] BATCH53_KEYS = {
        "demo.component.result", "demo.keywords.result", "demo.result.section", "demo.result.hint",
        "demo.result.print", "demo.result.back", "demo.result.retry",
    };

    /** i18n 批 54 新增键（7；2026-10-11 批四十六 AstFloatButton：component/keywords/section/hint + 两钮文案 + 滚动示例文）。 */
    private static final String[] BATCH54_KEYS = {
        "demo.component.float-button", "demo.keywords.float-button", "demo.floatbutton.section", "demo.floatbutton.hint",
        "demo.floatbutton.top", "demo.floatbutton.new-wo", "demo.floatbutton.lorem",
    };

    /** i18n 批 55 新增键（2；2026-10-11 批四十七无障碍第三批：Steps/Transfer 语义名——locale-neutral 无需翻译）。 */
    private static final String[] BATCH55_KEYS = {
        "steps.accessible.name", "transfer.accessible.name",
    };

    /** i18n 批 56 新增键（5；2026-10-11 批四十八 AstAnchor 锚点导航：component/keywords/section/hint + 段落名）。 */
    private static final String[] BATCH56_KEYS = {
        "demo.component.anchor", "demo.keywords.anchor", "demo.anchor.section", "demo.anchor.hint", "demo.anchor.sect",
    };

    /** i18n 批 57 新增键（8；2026-10-11 批四十九 AstToolLifeView：统计头/四状态/分钟格式/换刀钮）。 */
    private static final String[] BATCH57_KEYS = {
        "toollife.summary", "toollife.minutes", "toollife.btn-replace",
        "toollife.status.active", "toollife.status.warning", "toollife.status.expired", "toollife.status.replaced",
    };

    /** i18n 批 58 新增键（4；2026-10-11 批四十九 demo：刀具寿命演示节）。 */
    private static final String[] BATCH58_KEYS = {
        "demo.component.toollife", "demo.keywords.toollife", "demo.toollife.section", "demo.toollife.hint",
    };

    /** i18n 批 59 新增键（5；2026-10-11 批五十一 AstAffix 吸顶条：component/keywords/section/hint/段落名）。 */
    private static final String[] BATCH59_KEYS = {
        "demo.component.affix", "demo.keywords.affix", "demo.affix.section", "demo.affix.hint", "demo.affix.sect",
    };

    /** i18n 批 60 新增键（4；2026-10-11 批五十二 AstAvatarGroup 头像组：component/keywords/section/hint）。 */
    private static final String[] BATCH60_KEYS = {
        "demo.component.avatar-group", "demo.keywords.avatar-group", "demo.avatargroup.section", "demo.avatargroup.hint",
    };

    /** i18n 批 61 新增键（1；2026-10-11 批五十三 AstCarousel 语义名——locale-neutral）。 */
    private static final String[] BATCH61_KEYS = {
        "carousel.accessible.name",
    };

    private static final String[] BATCH62_KEYS = {
        "demo.icon.pulse-hint",
    };

    private static final String[] BATCH63_KEYS = {
        "demo.icon.drawin-replay",
        "demo.icon.drawin-hint",
        "demo.result.switch",
    };

    private static final String[] BATCH40_KEYS = {
        "demo.component.iqc", "demo.keywords.iqc",
        "demo.iqc.section", "demo.iqc.hint",
        "demo.iqc.title", "demo.iqc.material",
        "demo.iqc.batch", "demo.iqc.supplier",
        "demo.iqc.i1", "demo.iqc.i1s", "demo.iqc.i1m",
        "demo.iqc.i2", "demo.iqc.i2s", "demo.iqc.i2m",
        "demo.iqc.i3", "demo.iqc.i3s", "demo.iqc.submitted-title",
    };

    private static final String[] BATCH39_KEYS = {
        "iqc.info.material", "iqc.info.batch", "iqc.info.supplier",
        "iqc.col-item", "iqc.col-spec", "iqc.col-method",
        "iqc.btn-pass", "iqc.btn-fail",
        "iqc.verdict.pending", "iqc.verdict.pass", "iqc.verdict.fail", "iqc.verdict.concession",
        "iqc.btn-submit", "iqc.btn-concession", "iqc.untested-hint", "iqc.submitted",
    };

    private static final String[] BATCH38_KEYS = {
        "demo.component.handover", "demo.keywords.handover",
        "demo.handover.section", "demo.handover.hint",
        "demo.handover.title", "demo.handover.shift-1",
        "demo.handover.shift-2", "demo.handover.shift-3",
        "demo.handover.t1", "demo.handover.t2", "demo.handover.t3",
        "demo.handover.n1", "demo.handover.n2", "demo.handover.confirmed",
    };

    private static final String[] BATCH37_KEYS = {
        "handover.todo-section", "handover.todo-empty", "handover.carried-fmt",
        "handover.entry-section", "handover.entry-empty",
        "handover.status-pending", "handover.status-confirmed",
        "handover.btn-confirm", "handover.confirmed-by-fmt", "handover.open-count-fmt",
    };

    private static final String[] BATCH36_KEYS = {
        "demo.component.andon", "demo.keywords.andon",
        "demo.andon.section", "demo.andon.hint",
        "demo.andon.title", "demo.andon.d1", "demo.andon.d2",
        "demo.andon.changed", "demo.andon.echo",
        "demo.andon.filter-open", "demo.andon.filter-all",
    };

    private static final String[] BATCH35_KEYS = {
        "andon.type.equipment", "andon.type.quality", "andon.type.material", "andon.type.help",
        "andon.status.open", "andon.status.responding", "andon.status.resolved", "andon.status.escalated",
        "andon.btn-respond", "andon.btn-resolve", "andon.btn-escalate",
        "andon.summary", "andon.responder-fmt",
    };

    private static final String[] BATCH34_KEYS = {
        "demo.component.approval", "demo.keywords.approval",
        "demo.approval.section", "demo.approval.hint",
        "demo.approval.title", "demo.approval.actor-1",
        "demo.approval.actor-2", "demo.approval.actor-3",
        "demo.approval.c1", "demo.approval.echo",
    };

    private static final String[] BATCH33_KEYS = {
        "approval.status.pending", "approval.status.approved", "approval.status.rejected",
        "approval.action.submitted", "approval.action.approved", "approval.action.rejected",
        "approval.action.returned", "approval.action.transferred",
        "approval.comment-label", "approval.comment-required",
        "approval.btn-approve", "approval.btn-reject",
    };

    private static final String[] BATCH31_KEYS = {
        "demo.component.desc-card", "demo.keywords.desc-card",
        "demo.desc-card.section", "demo.desc-card.hint",
        "demo.desc-card.title", "demo.desc-card.f-no",
        "demo.desc-card.f-owner", "demo.desc-card.owner",
        "demo.desc-card.f-loc", "demo.desc-card.f-date",
        "demo.desc-card.saved-title", "demo.desc-card.saved",
    };

    private static final String[] BATCH28_KEYS = {
        "demo.component.section-card", "demo.keywords.section-card",
        "demo.section-card.section", "demo.section-card.hint",
        "demo.section-card.title-stats", "demo.section-card.tab-live",
        "demo.section-card.tab-history", "demo.section-card.live-row-1",
        "demo.section-card.live-row-2", "demo.section-card.history-row",
        "demo.section-card.toggle-loading",
    };

    private static final String[] BATCH26_KEYS = {
        "demo.component.record-list", "demo.keywords.record-list",
        "demo.record-list.section", "demo.record-list.hint",
        "demo.record-list.detail", "demo.record-list.refresh",
        "demo.record-list.checked", "demo.record-list.checked-echo",
        "demo.record-list.extra-t3",
    };

    /** 自检：zh 默认值 / setLocale(ENGLISH) 英文值 / 两级取值链 / getFmt 参数化 / IAE / 切换回 zh / 两包 completeness。 */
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
        // 批 3 锚点：范围规则文案（数值槽传字符串，分组规避口径同上）
        assert "数量 必须在 1 与 100 之间".equals(getFmt("form.validation.range", "数量", "1", "100"))
                : "zh form.validation.range=" + getFmt("form.validation.range", "数量", "1", "100");
        // 批 4 锚点：MR 副图 hover 行名（AstControlChart I-MR 联图）
        assert "移动极差".equals(get("spc.mr.value"))
                : "zh spc.mr.value=" + get("spc.mr.value");
        assert "MR 上限".equals(get("spc.mr.ucl"))
                : "zh spc.mr.ucl=" + get("spc.mr.ucl");
        // 批 5 锚点：X̄-R 子组 hover 行名（AstControlChart X̄-R 联图）
        assert "子组均值".equals(get("spc.xbar.mean"))
                : "zh spc.xbar.mean=" + get("spc.xbar.mean");
        assert "子组极差".equals(get("spc.xbar.range"))
                : "zh spc.xbar.range=" + get("spc.xbar.range");
        assert "X̄ 上限".equals(get("spc.xbar.ucl"))
                : "zh spc.xbar.ucl=" + get("spc.xbar.ucl");
        assert "X̄ 下限".equals(get("spc.xbar.lcl"))
                : "zh spc.xbar.lcl=" + get("spc.xbar.lcl");
        assert "R 上限".equals(get("spc.xbar.r-ucl"))
                : "zh spc.xbar.r-ucl=" + get("spc.xbar.r-ucl");
        assert "R 下限".equals(get("spc.xbar.r-lcl"))
                : "zh spc.xbar.r-lcl=" + get("spc.xbar.r-lcl");
        // 批 6 锚点：FilterBar 查询/重置按钮文案
        assert "查询".equals(get("filterbar.query"))
                : "zh filterbar.query=" + get("filterbar.query");
        assert "重置".equals(get("filterbar.reset"))
                : "zh filterbar.reset=" + get("filterbar.reset");
        // 批 7 锚点：FormDialog 提交按钮/异步 loading 文案
        assert "提交".equals(get("formdialog.submit"))
                : "zh formdialog.submit=" + get("formdialog.submit");
        assert "保存中…".equals(get("formdialog.saving"))
                : "zh formdialog.saving=" + get("formdialog.saving");
        // 批 8 锚点（组合层 CrudPage 三通道/脏条/删除确认/加载失败）
        assert "新增".equals(get("crudpage.create"))
                : "zh crudpage.create=" + get("crudpage.create");
        assert "删除".equals(get("crudpage.delete"))
                : "zh crudpage.delete=" + get("crudpage.delete");
        assert "2 行已修改".equals(getFmt("crudpage.dirty-count", 2))
                : "zh crudpage.dirty-count(2)=" + getFmt("crudpage.dirty-count", 2);
        assert "确认删除选中的 3 行？".equals(getFmt("crudpage.delete-confirm", 3))
                : "zh crudpage.delete-confirm(3)=" + getFmt("crudpage.delete-confirm", 3);
        // 批 9 锚点（组合层 demo：聚合组件分类 + CrudPage/FormDialog 演示节）
        assert "聚合组件".equals(get("demo.category.composite"))
                : "zh demo.category.composite=" + get("demo.category.composite");
        assert "增删改查页".equals(get("demo.component.crudpage"))
                : "zh demo.component.crudpage=" + get("demo.component.crudpage");
        assert "弹窗表单".equals(get("demo.component.formdialog"))
                : "zh demo.component.formdialog=" + get("demo.component.formdialog");
        assert "已删除 2 行（清单与分页已重载）".equals(getFmt("demo.crudpage.deleted", 2))
                : "zh demo.crudpage.deleted(2)=" + getFmt("demo.crudpage.deleted", 2);
        assert "编辑提交：轴承座 → 铝锭 A356".equals(getFmt("demo.formdialog.edit-echo", "轴承座", "铝锭 A356"))
                : "zh demo.formdialog.edit-echo=" + getFmt("demo.formdialog.edit-echo", "轴承座", "铝锭 A356");
        // 批 10 锚点（组合层批二 MasterDetailView 占位）
        assert "选择左侧条目查看详情".equals(get("masterview.placeholder"))
                : "zh masterview.placeholder=" + get("masterview.placeholder");
        // 批 11 锚点（组合层批二收尾 demo：KpiBoard/MasterDetailView 演示节）
        assert "指标墙".equals(get("demo.component.kpiboard"))
                : "zh demo.component.kpiboard=" + get("demo.component.kpiboard");
        assert "主从视图".equals(get("demo.component.masterview"))
                : "zh demo.component.masterview=" + get("demo.component.masterview");
        assert "点击卡片：今日产量".equals(getFmt("demo.kpiboard.click-toast", "今日产量"))
                : "zh demo.kpiboard.click-toast=" + getFmt("demo.kpiboard.click-toast", "今日产量");
        assert "已选中：M-001（铝锭 A356）".equals(getFmt("demo.masterview.select-echo", "M-001", "铝锭 A356"))
                : "zh demo.masterview.select-echo=" + getFmt("demo.masterview.select-echo", "M-001", "铝锭 A356");

        // 批 12 锚点（组合层批三 SPC 分析页）
        assert "判异清单".equals(get("spcpage.panel.violations"))
                : "zh spcpage.panel.violations=" + get("spcpage.panel.violations");
        assert "未设置".equals(get("spcpage.spec-unset"))
                : "zh spcpage.spec-unset=" + get("spcpage.spec-unset");
        assert "单点超出 3σ 控制限".equals(get("spcpage.rule.r1"))
                : "zh spcpage.rule.r1=" + get("spcpage.rule.r1");
        assert "I-MR".equals(get("spcpage.mode.imr")) && "I".equals(get("spcpage.mode.i"))
                : "zh spcpage.mode.* 标准记号=" + get("spcpage.mode.imr") + "/" + get("spcpage.mode.i");

        // 批 12 锚点（组合层批三 AstDeviceMonitorView 设备监控墙：空态/状态名）
        assert "暂无设备".equals(get("devicemonitor.empty"))
                : "zh devicemonitor.empty=" + get("devicemonitor.empty");
        assert "故障".equals(get("devicemonitor.status.fault"))
                : "zh devicemonitor.status.fault=" + get("devicemonitor.status.fault");
        assert "未知".equals(get("devicemonitor.status.unset"))
                : "zh devicemonitor.status.unset=" + get("devicemonitor.status.unset");
        // 批 13 锚点（组合层批三收尾 demo：SPC 分析页 / 设备监控墙演示节）
        assert "SPC 分析页".equals(get("demo.component.spcpage"))
                : "zh demo.component.spcpage=" + get("demo.component.spcpage");
        assert "设备监控墙".equals(get("demo.component.devicemonitor"))
                : "zh demo.component.devicemonitor=" + get("demo.component.devicemonitor");
        assert "热处理炉（OVEN-02）处于故障状态，请派工检修"
                .equals(getFmt("demo.devicemonitor.fault-toast", "热处理炉", "OVEN-02"))
                : "zh demo.devicemonitor.fault-toast=" + getFmt("demo.devicemonitor.fault-toast", "热处理炉", "OVEN-02");
        // 批 14 锚点（AstWizard 校验错误行兜底文案）
        assert "校验未通过，请检查当前步骤".equals(get("wizard.validation-failed"))
                : "zh wizard.validation-failed=" + get("wizard.validation-failed");
        // 批 14 锚点（AstUpload 队列摘要联动：DynamicForm UPLOAD 字段摘要行；数值槽传字符串防千位分组）
        assert "3 个文件".equals(getFmt("form.field.upload-summary", "3"))
                : "zh form.field.upload-summary(3)=" + getFmt("form.field.upload-summary", "3");
        assert "2 个文件，1 个失败".equals(getFmt("form.field.upload-failed", "2", "1"))
                : "zh form.field.upload-failed(2,1)=" + getFmt("form.field.upload-failed", "2", "1");
        // 批 15 锚点（组合层复审 docs/demo 批：向导定制错误文案 + 上传队列摘要演示行）
        assert "该步骤未通过安全确认".equals(get("demo.wizard.step-error"))
                : "zh demo.wizard.step-error=" + get("demo.wizard.step-error");
        assert "摘要：2 条 / 失败 1；名单 [ 受控点检;变更单-v7.pdf ]；表单值 受控点检;变更单-v7.pdf（分号名切分膨胀）"
                .equals(getFmt("demo.upload.summary-echo", 2, 1, "受控点检;变更单-v7.pdf", "受控点检;变更单-v7.pdf"))
                : "zh demo.upload.summary-echo=" + getFmt("demo.upload.summary-echo", 2, 1,
                        "受控点检;变更单-v7.pdf", "受控点检;变更单-v7.pdf");
        // 批 16 锚点（组合层批四 AstWorkOrderReportPage 工单报工台）
        assert "报工".equals(get("woreport.form.submit"))
                : "zh woreport.form.submit=" + get("woreport.form.submit");
        assert "合格数量".equals(get("woreport.form.good"))
                && "报废数量".equals(get("woreport.form.scrap")) : "zh 表单数量字段标签";
        assert "工单信息".equals(get("woreport.wo.title"))
                && "今日报工".equals(get("woreport.today.title")) : "zh 三节标题";
        assert "未设置工单，请先调用 setWorkOrder".equals(get("woreport.wo-empty"))
                : "zh woreport.wo-empty=" + get("woreport.wo-empty");
        assert "合格/不良/报废不能全为 0".equals(get("woreport.warn-all-zero"))
                : "zh woreport.warn-all-zero=" + get("woreport.warn-all-zero");
        assert "累计报废".equals(get("woreport.sum.scrap")) : "zh 汇总名";
        // 批 16 锚点（组合层批四 AstTraceabilityView 批次追溯：占位/Kind 四名/后缀/步骤槽）
        assert "输入批次号查看谱系".equals(get("trace.placeholder"))
                : "zh trace.placeholder=" + get("trace.placeholder");
        assert "暂无工序时间线".equals(get("trace.timeline.empty"))
                : "zh trace.timeline.empty=" + get("trace.timeline.empty");
        assert "来料".equals(get("trace.kind.incoming")) && "工序".equals(get("trace.kind.process"))
                && "成品".equals(get("trace.kind.product")) && "出货".equals(get("trace.kind.shipment"))
                : "zh trace.kind.* 四名=" + get("trace.kind.incoming") + "/" + get("trace.kind.process")
                  + "/" + get("trace.kind.product") + "/" + get("trace.kind.shipment");
        assert "[来料]".equals(getFmt("trace.kind.suffix", "来料"))
                : "zh trace.kind.suffix(来料)=" + getFmt("trace.kind.suffix", "来料");
        assert "步骤 03".equals(getFmt("trace.step.unit", "03"))
                : "zh trace.step.unit(03)=" + getFmt("trace.step.unit", "03");
        // 批 17 锚点（组合层批四收尾 demo：工单报工台 / BOM 浏览器 / 批次追溯演示节；
        //      数值槽传字符串防千位分组——demo.kpiBoard/上传摘要同口径）
        assert "工单报工台".equals(get("demo.component.woreport"))
                : "zh demo.component.woreport=" + get("demo.component.woreport");
        assert "BOM 浏览器".equals(get("demo.component.bomexplorer"))
                : "zh demo.component.bomexplorer=" + get("demo.component.bomexplorer");
        assert "批次追溯".equals(get("demo.component.traceability"))
                : "zh demo.component.traceability=" + get("demo.component.traceability");
        assert "10:05:47 · 折弯 · 合格 74 / 不良 4 / 报废 2 · 甲班"
                .equals(getFmt("demo.woreport.echo", "10:05:47", "折弯", "74", "4", "2", "甲班"))
                : "zh demo.woreport.echo=" + getFmt("demo.woreport.echo",
                        "10:05:47", "折弯", "74", "4", "2", "甲班");
        assert "今日累计：合格 258 · 不良 9 · 报废 3 · 合计 270"
                .equals(getFmt("demo.woreport.echo-sum", "258", "9", "3", "270"))
                : "zh demo.woreport.echo-sum=" + getFmt("demo.woreport.echo-sum", "258", "9", "3", "270");
        assert "选中：ZC-62 · 轴承座（用量 2 个）"
                .equals(getFmt("demo.bom.echo", "ZC-62", "轴承座", "2", "个"))
                : "zh demo.bom.echo=" + getFmt("demo.bom.echo", "ZC-62", "轴承座", "2", "个");
        assert "批号 RM-2610-012 · 工序 — · 时间 2026-09-27"
                .equals(getFmt("demo.trace.echo", "RM-2610-012",
                        get("demo.trace.none"), "2026-09-27"))
                : "zh demo.trace.echo=" + getFmt("demo.trace.echo", "RM-2610-012",
                        get("demo.trace.none"), "2026-09-27");
        // 批 19 锚点（批六消费方升级 demo V2 四节增强；数值槽传字符串防千位分组）
        assert "开启列设置".equals(get("demo.crudpage.colpanel-on"))
                && "实时更新".equals(get("demo.kpiboard.live"))
                && "基本信息".equals(get("demo.formdialog.step-basic"))
                : "zh 批 19 三节按钮/步骤名";
        assert "分步提交：轴承座 × 18".equals(getFmt("demo.formdialog.steps-echo", "轴承座", "18"))
                : "zh demo.formdialog.steps-echo=" + getFmt("demo.formdialog.steps-echo", "轴承座", "18");
        assert get("demo.trace.hint-suffix").contains("真彩类型点")
                : "zh demo.trace.hint-suffix 应已改值为真彩类型点描述, got " + get("demo.trace.hint-suffix");
        // 批 20 锚点（批七 P1 AstShellPage 工作台壳：折叠钮 tooltip 双态 + 产品名默认值）
        assert "折叠侧栏".equals(get("shell.collapse"))
                : "zh shell.collapse=" + get("shell.collapse");
        assert "展开侧栏".equals(get("shell.expand"))
                : "zh shell.expand=" + get("shell.expand");
        assert "中后台工作台".equals(get("shell.title.default"))
                : "zh shell.title.default=" + get("shell.title.default");
        // 批 21 锚点（批七收尾 demo：聚合分类四节中文名 + 两处参数化回显）
        assert "工作台壳".equals(get("demo.component.shellpage"))
                : "zh demo.component.shellpage=" + get("demo.component.shellpage");
        assert "抽屉表单".equals(get("demo.component.formdrawer"))
                : "zh demo.component.formdrawer=" + get("demo.component.formdrawer");
        assert "当前页：prod.orders".equals(getFmt("demo.shell.page-echo", "prod.orders"))
                : "zh demo.shell.page-echo(prod.orders)=" + getFmt("demo.shell.page-echo", "prod.orders");
        assert "2 组：甲".equals(getFmt("demo.formlist.collected", "2", "甲"))
                : "zh demo.formlist.collected(2,甲)=" + getFmt("demo.formlist.collected", "2", "甲");
        assert "提交：轴承座 × 18（返回 true → 关抽屉）"
                .equals(getFmt("demo.formdrawer.echo-submitted", "轴承座", "18"))
                : "zh demo.formdrawer.echo-submitted=" + getFmt("demo.formdrawer.echo-submitted", "轴承座", "18");
        // 批 20 锚点（AstSkeleton 骨架屏 demo：组件名 + 切换节标题）
        assert "骨架屏".equals(get("demo.component.skeleton"))
                : "zh demo.component.skeleton=" + get("demo.component.skeleton");
        assert "加载切换（段落 5 行 · setActive 骨架↔内容 200ms 交叉过渡 · 扫光开关）"
                .equals(get("demo.skeleton.switch-section"))
                : "zh demo.skeleton.switch-section=" + get("demo.skeleton.switch-section");
        // 批 21 锚点（AstTreeSelect 树形选择：组件名 + 筛选提示 + 回显格式）
        assert "树形选择".equals(get("demo.component.tree-select"))
                : "zh demo.component.tree-select=" + get("demo.component.tree-select");
        assert "输入关键词过滤".equals(get("tree-select.filter-hint"))
                : "zh tree-select.filter-hint=" + get("tree-select.filter-hint");
        assert "当前选中：华东区/上海/浦东新区"
                .equals(getFmt("demo.tree-select.selected", "华东区/上海/浦东新区"))
                : "zh demo.tree-select.selected=" + getFmt("demo.tree-select.selected", "华东区/上海/浦东新区");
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
        assert "数量 must be between 1 and 100".equals(getFmt("form.validation.range", "数量", "1", "100"))
                : "en form.validation.range=" + getFmt("form.validation.range", "数量", "1", "100");
        assert "Moving range".equals(get("spc.mr.value"))
                : "en spc.mr.value=" + get("spc.mr.value");
        assert "MR UCL".equals(get("spc.mr.ucl"))
                : "en spc.mr.ucl=" + get("spc.mr.ucl");
        assert "Subgroup mean".equals(get("spc.xbar.mean"))
                : "en spc.xbar.mean=" + get("spc.xbar.mean");
        assert "Subgroup range".equals(get("spc.xbar.range"))
                : "en spc.xbar.range=" + get("spc.xbar.range");
        assert "X̄ UCL".equals(get("spc.xbar.ucl"))
                : "en spc.xbar.ucl=" + get("spc.xbar.ucl");
        assert "X̄ LCL".equals(get("spc.xbar.lcl"))
                : "en spc.xbar.lcl=" + get("spc.xbar.lcl");
        assert "R UCL".equals(get("spc.xbar.r-ucl"))
                : "en spc.xbar.r-ucl=" + get("spc.xbar.r-ucl");
        assert "R LCL".equals(get("spc.xbar.r-lcl"))
                : "en spc.xbar.r-lcl=" + get("spc.xbar.r-lcl");
        // 批 6 锚点（组合层 FilterBar）
        assert "Query".equals(get("filterbar.query"))
                : "en filterbar.query=" + get("filterbar.query");
        assert "Reset".equals(get("filterbar.reset"))
                : "en filterbar.reset=" + get("filterbar.reset");
        // 批 7 锚点（组合层 FormDialog）
        assert "Submit".equals(get("formdialog.submit"))
                : "en formdialog.submit=" + get("formdialog.submit");
        assert "Saving…".equals(get("formdialog.saving"))
                : "en formdialog.saving=" + get("formdialog.saving");
        // 批 8 锚点（组合层 CrudPage）
        assert "Create".equals(get("crudpage.create"))
                : "en crudpage.create=" + get("crudpage.create");
        assert "Delete".equals(get("crudpage.delete"))
                : "en crudpage.delete=" + get("crudpage.delete");
        assert "2 rows modified".equals(getFmt("crudpage.dirty-count", 2))
                : "en crudpage.dirty-count(2)=" + getFmt("crudpage.dirty-count", 2);
        // 批 9 锚点（组合层 demo）
        assert "Composite".equals(get("demo.category.composite"))
                : "en demo.category.composite=" + get("demo.category.composite");
        assert "CRUD page".equals(get("demo.component.crudpage"))
                : "en demo.component.crudpage=" + get("demo.component.crudpage");
        assert "Form dialog".equals(get("demo.component.formdialog"))
                : "en demo.component.formdialog=" + get("demo.component.formdialog");
        // 批 10 锚点（组合层批二 MasterDetailView 占位）
        assert "Select an item to view details".equals(get("masterview.placeholder"))
                : "en masterview.placeholder=" + get("masterview.placeholder");
        // 批 11 锚点（组合层批二收尾 demo）
        assert "KPI board".equals(get("demo.component.kpiboard"))
                : "en demo.component.kpiboard=" + get("demo.component.kpiboard");
        assert "Master-detail view".equals(get("demo.component.masterview"))
                : "en demo.component.masterview=" + get("demo.component.masterview");

        // 批 12 锚点（组合层批三 SPC 分析页）
        assert "Rule violations".equals(get("spcpage.panel.violations"))
                : "en spcpage.panel.violations=" + get("spcpage.panel.violations");
        assert "Not set".equals(get("spcpage.spec-unset"))
                : "en spcpage.spec-unset=" + get("spcpage.spec-unset");
        assert "One point beyond 3σ control limits".equals(get("spcpage.rule.r1"))
                : "en spcpage.rule.r1=" + get("spcpage.rule.r1");

        // 批 12 锚点（组合层批三 AstDeviceMonitorView 设备监控墙：空态/状态名）
        assert "No devices".equals(get("devicemonitor.empty"))
                : "en devicemonitor.empty=" + get("devicemonitor.empty");
        assert "Fault".equals(get("devicemonitor.status.fault"))
                : "en devicemonitor.status.fault=" + get("devicemonitor.status.fault");
        assert "Unknown".equals(get("devicemonitor.status.unset"))
                : "en devicemonitor.status.unset=" + get("devicemonitor.status.unset");
        // 批 13 锚点（组合层批三收尾 demo）
        assert "SPC analysis page".equals(get("demo.component.spcpage"))
                : "en demo.component.spcpage=" + get("demo.component.spcpage");
        assert "Device monitor wall".equals(get("demo.component.devicemonitor"))
                : "en demo.component.devicemonitor=" + get("demo.component.devicemonitor");
        // 批 14 锚点（AstWizard 校验错误行兜底文案）
        assert "Validation failed. Please check the current step."
                .equals(get("wizard.validation-failed"))
                : "en wizard.validation-failed=" + get("wizard.validation-failed");
        // 批 14 锚点（AstUpload 队列摘要联动：DynamicForm UPLOAD 字段摘要行）
        assert "3 files".equals(getFmt("form.field.upload-summary", "3"))
                : "en form.field.upload-summary(3)=" + getFmt("form.field.upload-summary", "3");
        assert "2 files, 1 failed".equals(getFmt("form.field.upload-failed", "2", "1"))
                : "en form.field.upload-failed(2,1)=" + getFmt("form.field.upload-failed", "2", "1");
        // 批 15 锚点（组合层复审 docs/demo 批：向导定制错误文案 + 上传队列摘要演示行）
        assert "This step has not passed the safety confirmation".equals(get("demo.wizard.step-error"))
                : "en demo.wizard.step-error=" + get("demo.wizard.step-error");
        assert "Queue summary".equals(get("demo.upload.summary-btn"))
                : "en demo.upload.summary-btn=" + get("demo.upload.summary-btn");
        // 批 16 锚点（组合层批四 AstWorkOrderReportPage 工单报工台）
        assert "Report".equals(get("woreport.form.submit"))
                : "en woreport.form.submit=" + get("woreport.form.submit");
        assert "Good qty".equals(get("woreport.form.good"))
                && "Scrap qty".equals(get("woreport.form.scrap")) : "en 表单数量字段标签";
        assert "Work order info".equals(get("woreport.wo.title"))
                && "Today's reports".equals(get("woreport.today.title")) : "en 三节标题";
        assert "No work order set. Call setWorkOrder first.".equals(get("woreport.wo-empty"))
                : "en woreport.wo-empty=" + get("woreport.wo-empty");
        assert "Good/defect/scrap cannot all be zero".equals(get("woreport.warn-all-zero"))
                : "en woreport.warn-all-zero=" + get("woreport.warn-all-zero");
        // 批 16 锚点（组合层批四 AstTraceabilityView 批次追溯）
        assert "Enter a lot number to view its genealogy".equals(get("trace.placeholder"))
                : "en trace.placeholder=" + get("trace.placeholder");
        assert "No process timeline".equals(get("trace.timeline.empty"))
                : "en trace.timeline.empty=" + get("trace.timeline.empty");
        assert "Incoming".equals(get("trace.kind.incoming")) && "Process".equals(get("trace.kind.process"))
                && "Product".equals(get("trace.kind.product")) && "Shipment".equals(get("trace.kind.shipment"))
                : "en trace.kind.* 四名=" + get("trace.kind.incoming") + "/" + get("trace.kind.process")
                  + "/" + get("trace.kind.product") + "/" + get("trace.kind.shipment");
        assert "[Incoming]".equals(getFmt("trace.kind.suffix", "Incoming"))
                : "en trace.kind.suffix(Incoming)=" + getFmt("trace.kind.suffix", "Incoming");
        assert "Step 03".equals(getFmt("trace.step.unit", "03"))
                : "en trace.step.unit(03)=" + getFmt("trace.step.unit", "03");
        // 批 17 锚点（组合层批四收尾 demo：三件演示节）
        assert "Work order report desk".equals(get("demo.component.woreport"))
                : "en demo.component.woreport=" + get("demo.component.woreport");
        assert "BOM explorer".equals(get("demo.component.bomexplorer"))
                : "en demo.component.bomexplorer=" + get("demo.component.bomexplorer");
        assert "Lot traceability".equals(get("demo.component.traceability"))
                : "en demo.component.traceability=" + get("demo.component.traceability");
        assert "10:05:47 · Bending · good 74 / defect 4 / scrap 2 · Shift A"
                .equals(getFmt("demo.woreport.echo", "10:05:47", "Bending", "74", "4", "2", "Shift A"))
                : "en demo.woreport.echo=" + getFmt("demo.woreport.echo",
                        "10:05:47", "Bending", "74", "4", "2", "Shift A");
        assert "Selected: ZC-62 · Bearing seat (qty 2 pcs)"
                .equals(getFmt("demo.bom.echo", "ZC-62", "Bearing seat", "2", "pcs"))
                : "en demo.bom.echo=" + getFmt("demo.bom.echo", "ZC-62", "Bearing seat", "2", "pcs");
        assert "Lot RM-2610-012 · process — · time 2026-09-27"
                .equals(getFmt("demo.trace.echo", "RM-2610-012", get("demo.trace.none"), "2026-09-27"))
                : "en demo.trace.echo=" + getFmt("demo.trace.echo", "RM-2610-012",
                        get("demo.trace.none"), "2026-09-27");
        // 批 20 锚点（批七 P1 AstShellPage 工作台壳：折叠钮 tooltip 双态 + 产品名默认值）
        assert "Collapse sidebar".equals(get("shell.collapse"))
                : "en shell.collapse=" + get("shell.collapse");
        assert "Expand sidebar".equals(get("shell.expand"))
                : "en shell.expand=" + get("shell.expand");
        assert "Admin workbench".equals(get("shell.title.default"))
                : "en shell.title.default=" + get("shell.title.default");
        // 批 21 锚点（批七收尾 demo：聚合分类四节英文名 + 两处参数化回显）
        assert "Workbench shell".equals(get("demo.component.shellpage"))
                : "en demo.component.shellpage=" + get("demo.component.shellpage");
        assert "Drawer form".equals(get("demo.component.formdrawer"))
                : "en demo.component.formdrawer=" + get("demo.component.formdrawer");
        assert "Current page: prod.orders".equals(getFmt("demo.shell.page-echo", "prod.orders"))
                : "en demo.shell.page-echo(prod.orders)=" + getFmt("demo.shell.page-echo", "prod.orders");
        assert "Submitted: ZC-62 × 18 (returned true → drawer closed)"
                .equals(getFmt("demo.formdrawer.echo-submitted", "ZC-62", "18"))
                : "en demo.formdrawer.echo-submitted=" + getFmt("demo.formdrawer.echo-submitted", "ZC-62", "18");
        // 批 20 锚点（AstSkeleton 骨架屏 demo）
        assert "Skeleton".equals(get("demo.component.skeleton"))
                : "en demo.component.skeleton=" + get("demo.component.skeleton");
        assert "Load finished".equals(get("demo.skeleton.stop"))
                : "en demo.skeleton.stop=" + get("demo.skeleton.stop");
        // 批 21 锚点（AstTreeSelect 树形选择：组件名 + 筛选提示）
        assert "TreeSelect".equals(get("demo.component.tree-select"))
                : "en demo.component.tree-select=" + get("demo.component.tree-select");
        assert "Type to filter".equals(get("tree-select.filter-hint"))
                : "en tree-select.filter-hint=" + get("tree-select.filter-hint");
        for (String k : KEYS) {
            String v = get(k);
            if ("pagination.page".equals(k)) {
                assert "".equals(v) : "en pagination.page 应为空串: '" + v + "'";
                continue;
            }
            assert v != null && !v.isEmpty() : "en 包 18 键应全可取且非空: " + k + "=" + v;
        }

        // ③ 两级取值链的回落。两包键位一致（spec 强制），键级"en 缺键→基础包"经公共 API 不可触发；
        //    回落以包级演练：无语言包的 locale（ja）→ 基础包 zh-CN 值。
        setLocale(Locale.JAPANESE);
        assert "信息".equals(get("common.title.info"))
                : "ja 应回落基础包取 zh-CN 值, got " + get("common.title.info");
        // 第 2 级：基础包也没有这个键 → 回落键名本身并告警一次，
        // 开不开 -ea 都不抛（键名笔误由门禁 I18nKeyCheck 静态发现；自检输出出现缺键告警
        // 时 tools/run-checks.py 判失败）——预期的告警行收进缓冲区，不往控制台漏
        // （漏了门禁会判失败）。
        setLocale(Locale.ENGLISH);
        java.io.PrintStream oldErr = System.err;
        java.io.ByteArrayOutputStream warnBuf = new java.io.ByteArrayOutputStream();
        System.setErr(new java.io.PrintStream(warnBuf, true));
        try {
            String v = get("no.such.key");
            assert "no.such.key".equals(v) : "缺键应返回 key 本身, got " + v;
        } finally {
            System.setErr(oldErr);
        }
        assert new String(warnBuf.toByteArray(), java.nio.charset.StandardCharsets.UTF_8)
                .contains("no.such.key")
            : "缺键告警应带键名, got " + warnBuf.toString();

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

        // ⑥ 两包 completeness（i18n 批 1 起；2026-12-08 两处同步：基础包 + en 包，zh_CN 包与
        //    代码内嵌默认表已删）：键集相等 + 批键清单齐落（基础包 keySet ⊇ BATCH*_KEYS）+ en 值非空。
        //    显式加载两包（不经 get 缓存），键位漂移/漏落即刻暴露。
        ResourceBundle base6 = ResourceBundle.getBundle(BUNDLE_BASE, Locale.ROOT, UTF8_CONTROL);
        ResourceBundle en6 = ResourceBundle.getBundle(BUNDLE_BASE, Locale.ENGLISH, UTF8_CONTROL);
        // 包真身校验：若 messages_en.properties 缺失，getBundle 会静默回落基础包，
        // 键集相等断言即空转——先断言命中本语言包。
        assert Locale.ENGLISH.equals(en6.getLocale())
                : "en 应命中 messages_en.properties, got locale=" + en6.getLocale();
        assert base6.keySet().equals(en6.keySet())
                : "基础包与 en 包键集不一致, 仅基础包有: " + diffKeys(base6, en6) + ", 仅 en 有: " + diffKeys(en6, base6);
        for (String k : BATCH1_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 1 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH2_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 2 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH3_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 3 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH4_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 4 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH5_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 5 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH6_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 6 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH7_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 7 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH8_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 8 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH9_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 9 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH10_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 10 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH11_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 11 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH12_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 12 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH13_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 13 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH14_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 14 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH15_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 15 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH16_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 16 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH17_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 17 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH18_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 18 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH19_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 19 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH20_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 20 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH21_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 21 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH22_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 22 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH23_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 23 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH24_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 24 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH25_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 25 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH26_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 26 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH27_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 27 键两包应齐落, 缺失: " + k;
        }

        for (String k : BATCH28_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 28 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH29_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 29 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH30_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 30 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH31_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 31 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH32_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 32 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH33_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 33 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH34_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 34 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH35_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 35 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH36_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 36 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH37_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 37 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH38_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 38 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH39_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 39 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH40_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 40 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH41_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 41 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH42_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 42 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH43_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 43 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH44_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 44 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH45_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 45 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH46_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 46 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH47_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 47 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH48_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 48 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH49_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 49 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH50_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 50 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH51_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 51 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH52_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 52 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH53_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 53 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH54_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 54 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH55_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 55 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH56_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 56 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH57_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 57 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH58_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 58 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH59_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 59 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH60_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 60 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH61_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 61 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH62_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 62 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH63_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 63 键两包应齐落, 缺失: " + k;
        }
        for (String k : BATCH1_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 1 键不得为空串: " + k;
        }
        for (String k : BATCH2_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 2 键不得为空串: " + k;
        }
        for (String k : BATCH3_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 3 键不得为空串: " + k;
        }
        for (String k : BATCH4_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 4 键不得为空串: " + k;
        }
        for (String k : BATCH5_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 5 键不得为空串: " + k;
        }
        for (String k : BATCH6_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 6 键不得为空串: " + k;
        }
        for (String k : BATCH7_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 7 键不得为空串: " + k;
        }
        for (String k : BATCH8_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 8 键不得为空串: " + k;
        }
        for (String k : BATCH9_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 9 键不得为空串: " + k;
        }
        for (String k : BATCH10_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 10 键不得为空串: " + k;
        }
        for (String k : BATCH11_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 11 键不得为空串: " + k;
        }
        for (String k : BATCH12_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 12 键不得为空串: " + k;
        }
        for (String k : BATCH13_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 13 键不得为空串: " + k;
        }
        for (String k : BATCH14_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 14 键不得为空串: " + k;
        }
        for (String k : BATCH15_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 15 键不得为空串: " + k;
        }
        for (String k : BATCH16_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 16 键不得为空串: " + k;
        }
        for (String k : BATCH17_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 17 键不得为空串: " + k;
        }
        for (String k : BATCH18_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 18 键不得为空串: " + k;
        }
        for (String k : BATCH19_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 19 键不得为空串: " + k;
        }
        for (String k : BATCH20_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 20 键不得为空串: " + k;
        }
        for (String k : BATCH21_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 21 键不得为空串: " + k;
        }
        for (String k : BATCH22_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 22 键不得为空串: " + k;
        }
        for (String k : BATCH23_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 23 键不得为空串: " + k;
        }
        for (String k : BATCH24_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 24 键不得为空串: " + k;
        }
        for (String k : BATCH25_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 25 键不得为空串: " + k;
        }
        for (String k : BATCH26_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 26 键不得为空串: " + k;
        }
        for (String k : BATCH27_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 27 键不得为空串: " + k;
        }

        for (String k : BATCH28_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 28 键不得为空串: " + k;
        }
        for (String k : BATCH29_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 29 键不得为空串: " + k;
        }
        for (String k : BATCH30_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 30 键不得为空串: " + k;
        }
        for (String k : BATCH31_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 31 键不得为空串: " + k;
        }
        for (String k : BATCH32_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 32 键不得为空串: " + k;
        }
        for (String k : BATCH33_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 33 键不得为空串: " + k;
        }
        for (String k : BATCH34_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 34 键不得为空串: " + k;
        }
        for (String k : BATCH35_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 35 键不得为空串: " + k;
        }
        for (String k : BATCH36_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 36 键不得为空串: " + k;
        }
        for (String k : BATCH37_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 37 键不得为空串: " + k;
        }
        for (String k : BATCH38_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 38 键不得为空串: " + k;
        }
        for (String k : BATCH39_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 39 键不得为空串: " + k;
        }
        for (String k : BATCH40_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 40 键不得为空串: " + k;
        }
        for (String k : BATCH41_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 41 键不得为空串: " + k;
        }
        for (String k : BATCH42_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 42 键不得为空串: " + k;
        }
        for (String k : BATCH43_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 43 键不得为空串: " + k;
        }
        for (String k : BATCH44_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 44 键不得为空串: " + k;
        }
        for (String k : BATCH45_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 45 键不得为空串: " + k;
        }
        for (String k : BATCH46_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 46 键不得为空串: " + k;
        }
        for (String k : BATCH47_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 47 键不得为空串: " + k;
        }
        for (String k : BATCH48_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 48 键不得为空串: " + k;
        }
        for (String k : BATCH49_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 49 键不得为空串: " + k;
        }
        for (String k : BATCH50_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 50 键不得为空串: " + k;
        }
        for (String k : BATCH51_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 51 键不得为空串: " + k;
        }
        for (String k : BATCH52_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 52 键不得为空串: " + k;
        }
        for (String k : BATCH53_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 53 键不得为空串: " + k;
        }
        for (String k : BATCH54_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 54 键不得为空串: " + k;
        }
        for (String k : BATCH55_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 55 键不得为空串: " + k;
        }
        for (String k : BATCH56_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 56 键不得为空串: " + k;
        }
        for (String k : BATCH57_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 57 键不得为空串: " + k;
        }
        for (String k : BATCH58_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 58 键不得为空串: " + k;
        }
        for (String k : BATCH59_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 59 键不得为空串: " + k;
        }
        for (String k : BATCH60_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 60 键不得为空串: " + k;
        }
        for (String k : BATCH61_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 61 键不得为空串: " + k;
        }
        for (String k : BATCH62_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 62 键不得为空串: " + k;
        }
        for (String k : BATCH63_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 63 键不得为空串: " + k;
        }
        // demo 演示批起泛化：en 包任意键不得为空串（唯一白名单例外 pagination.page，spec §3）
        for (String k : en6.keySet()) {
            if ("pagination.page".equals(k)) continue;
            assert !en6.getString(k).isEmpty() : "en 包键不得为空串（白名单仅 pagination.page）: " + k;
        }

        // ---- A1 · 2026-10-26 弱引用泄漏防护：离屏注册、强引用即弃 → GC 后自动出表 ----
        int leakBase = localeListeners.liveCount();
        registerOffscreenLocaleProbe();
        assert localeListeners.liveCount() == leakBase + 1 : "离屏注册后活监听器应 +1";
        boolean purged = false;
        for (int i = 0; i < 50 && !purged; i++) {
            System.gc();
            try { Thread.sleep(10); } catch (InterruptedException ignore) { }
            purged = localeListeners.liveCount() == leakBase;
        }
        assert purged : "离屏语言监听器应随 GC 自动出表（A1 弱引用注册表）";

        System.out.println("AstMessages self-check OK");
    }

    /** A1 泄漏探针：独立方法内离屏注册（帧弹出即无强引用）。 */
    private static void registerOffscreenLocaleProbe() {
        addLocaleChangeListener(new LocaleChangeListener() {
            /** 空回调（仅注册表语义测试用）。 */
            public void onLocaleChanged(Locale oldLocale, Locale newLocale) { }
        });
    }

    /** completeness 断言辅助：a 键集中不在 b 键集里的键（消息用；不修改任一集合）。 */
    private static java.util.Set<String> diffKeys(ResourceBundle a, ResourceBundle b) {
        java.util.Set<String> d = new java.util.TreeSet<String>(a.keySet());
        d.removeAll(b.keySet());
        return d;
    }
}
