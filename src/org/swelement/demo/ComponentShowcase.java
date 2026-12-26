package org.swelement.demo;

import org.swelement.chart.BoxPlotData;
import org.swelement.chart.CalendarHeatmapData;
import org.swelement.chart.Candle;
import org.swelement.chart.CandleData;
import org.swelement.chart.ChartData;
import org.swelement.chart.ColorMode;
import org.swelement.chart.GanttBar;
import org.swelement.chart.GanttData;
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.chart.LogColorScale;
import org.swelement.chart.SankeyData;
import org.swelement.chart.Series;
import org.swelement.chart.SpcStatistics.SpcRule;
import org.swelement.chart.TreemapNode;
import org.swelement.chart.WaferMapData;
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;
import org.swelement.composite.AstBomExplorerView;
import org.swelement.composite.AstChecklistCard;
import org.swelement.composite.AstCrudPage;
import org.swelement.composite.AstDeviceMonitorView;
import org.swelement.composite.AstFilterBar;
import org.swelement.composite.AstFormDialog;
import org.swelement.composite.AstFormDrawer;
import org.swelement.composite.AstRecordList;
import org.swelement.composite.AstAndonBoard;
import org.swelement.composite.AstHandoverLog;
import org.swelement.composite.AstIqcCard;
import org.swelement.composite.AstApprovalView;
import org.swelement.composite.AstDescCard;
import org.swelement.composite.AstSectionCard;
import org.swelement.composite.AstFormList;
import org.swelement.composite.AstKpiBoard;
import org.swelement.composite.AstMasterDetailView;
import org.swelement.composite.AstScheduleBoard;
import org.swelement.composite.AstShellPage;
import org.swelement.composite.AstSpcAnalysisPage;
import org.swelement.composite.AstToolLifeView;
import org.swelement.composite.AstTraceabilityView;
import org.swelement.composite.AstWorkOrderReportPage;
import org.swelement.composite.DataLoader;
import org.swelement.core.AnimatedPopup;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.Space;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.demo.ShowcaseRegistry.ExampleEntry;
import org.swelement.framework.AsyncTasks;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.ChartExportUtil;
import org.swelement.ui.AstAlarmPanel;
import org.swelement.ui.AstAffix;
import org.swelement.ui.AstAlert;
import org.swelement.ui.AstAnchor;
import org.swelement.ui.AstAutoComplete;
import org.swelement.ui.AstAvatar;
import org.swelement.ui.AstAvatarGroup;
import org.swelement.ui.AstBadge;
import org.swelement.ui.AstBarcode;
import org.swelement.ui.AstBarChart;
import org.swelement.ui.AstBoxPlotChart;
import org.swelement.ui.AstBreadcrumb;
import org.swelement.ui.AstBulletChart;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCalendar;
import org.swelement.ui.AstCalendarHeatmap;
import org.swelement.ui.AstCandlestickChart;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstCarousel;
import org.swelement.ui.AstCascader;
import org.swelement.ui.AstChart;
import org.swelement.ui.AstCheckbox;
import org.swelement.ui.AstCircularProgress;
import org.swelement.ui.AstCloseButton;
import org.swelement.ui.AstCollapse;
import org.swelement.ui.AstColumn;
import org.swelement.ui.AstContainer;
import org.swelement.ui.AstContextMenu;
import org.swelement.ui.AstControlChart;
import org.swelement.ui.AstDatePicker;
import org.swelement.ui.AstDescriptions;
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstDivider;
import org.swelement.ui.AstDrawer;
import org.swelement.ui.AstDropdown;
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstPopconfirm;
import org.swelement.ui.AstBacktop;
import org.swelement.ui.AstCommandPalette;
import org.swelement.ui.DynamicFormSchema;
import org.swelement.ui.AstColorPicker;
import org.swelement.core.theme.BrandTheme;
import org.swelement.ui.AstFloatButton;
import org.swelement.ui.AstFloatField;
import org.swelement.ui.AstForm;
import org.swelement.ui.AstFunnel;
import org.swelement.ui.AstGantt;
import org.swelement.ui.AstGauge;
import org.swelement.ui.AstGrid;
import org.swelement.ui.AstHeatmap;
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstInput;
import org.swelement.ui.AstInputNumber;
import org.swelement.ui.AstLineChart;
import org.swelement.ui.AstLoading;
import org.swelement.ui.AstMenu;
import org.swelement.ui.AstMessage;
import org.swelement.ui.AstMessageBox;
import org.swelement.ui.AstNotification;
import org.swelement.ui.AstPageHeader;
import org.swelement.ui.AstPagination;
import org.swelement.ui.AstPanel;
import org.swelement.ui.AstParetoChart;
import org.swelement.ui.AstPieChart;
import org.swelement.ui.AstPopover;
import org.swelement.ui.AstProgress;
import org.swelement.ui.AstProgressOverlay;
import org.swelement.ui.AstQrCode;
import org.swelement.ui.AstRadarChart;
import org.swelement.ui.AstRadio;
import org.swelement.ui.AstRate;
import org.swelement.ui.AstResult;
import org.swelement.ui.AstRichTooltip;
import org.swelement.ui.AstRichTooltipManager;
import org.swelement.ui.AstRow;
import org.swelement.ui.AstSankey;
import org.swelement.ui.AstScanField;
import org.swelement.ui.AstScatterChart;
import org.swelement.ui.AstSearchInput;
import org.swelement.ui.AstSegmented;
import org.swelement.ui.AstSection;
import org.swelement.ui.AstSelect;
import org.swelement.ui.AstSkeleton;
import org.swelement.ui.AstSlider;
import org.swelement.ui.AstSpace;
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstSplit;
import org.swelement.ui.AstSplitButton;
import org.swelement.ui.AstStatistic;
import org.swelement.ui.AstSteps;
import org.swelement.ui.AstStyledLabel;
import org.swelement.ui.AstSwitch;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;
import org.swelement.ui.AstTabs;
import org.swelement.ui.AstTag;
import org.swelement.ui.AstTour;
import org.swelement.ui.AstTextArea;
import org.swelement.ui.AstTimePicker;
import org.swelement.ui.AstTimeline;
import org.swelement.ui.AstTooltip;
import org.swelement.ui.AstTransfer;
import org.swelement.ui.AstTree;
import org.swelement.ui.AstTreeSelect;
import org.swelement.ui.AstUpload;
import org.swelement.ui.AstTreemap;
import org.swelement.ui.AstTriStateCheckBox;
import org.swelement.ui.AstWaferMap;
import org.swelement.ui.AstWaterfallChart;
import org.swelement.ui.AstWatermark;
import org.swelement.ui.AstWizard;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.swelement.demo.showcase.A11yPages;
import org.swelement.demo.showcase.BasicPages;
import org.swelement.demo.showcase.ShowcaseKit;
import org.swelement.demo.showcase.ChartPages;
import org.swelement.demo.showcase.CompositePages;
import org.swelement.demo.showcase.DataPages;
import org.swelement.demo.showcase.FeedbackPages;
import org.swelement.demo.showcase.InputPages;
import org.swelement.demo.showcase.LayoutPages;
import org.swelement.demo.showcase.NavPages;
import org.swelement.demo.showcase.OtherPages;

import static org.swelement.demo.showcase.ShowcaseKit.*;

/**
 * 组件展示中心（Component Showcase）— 类前端组件框架官网的全组件展示面板。
 *
 * <p>展示面板本身完全由本框架自己的组件搭建：
 * <ul>
 *   <li>整体骨架：{@link AstContainer}（HORIZONTAL：header 工具条 + aside 菜单 + main 内容区）</li>
 *   <li>左侧导航：{@link AstMenu} 竖向菜单，分类分组（基础/输入/数据展示/图表/反馈/导航/其他/
 *       聚合组件/布局），
 *       使用 2.0 的子菜单多开能力（{@code setUniqueOpen(false)}），多个分类可同时展开</li>
 *   <li>顶部工具条：{@link AstInput} 搜索框（150ms 轮询实时过滤菜单项——按中文显示名/英文类名/
 *       关键词匹配，无匹配的分类整体隐藏）+ {@link AstSegmented} 主题切换
 *       （element-light / element-dark 双主题即时切换）
 *       + {@link AstStyledLabel} 标题</li>
 *   <li>中央内容区：{@link JScrollPane} 包裹的示例面板，点菜单项切换</li>
 * </ul>
 *
 * <p>分类页拆分（agent-ready P2 Task 3）：reg() 调用块与示例工厂按九分类迁至
 * showcase 包（BasicPages/InputPages/DataPages/ChartPages/FeedbackPages/NavPages/
 * OtherPages/CompositePages/LayoutPages，公共辅助见 ShowcaseKit）；本类保留骨架
 * （窗口/菜单/导航/自检），buildRegistry 顺序装配各分类页。
 * <p>注册表驱动（存储外移至 {@link ShowcaseRegistry}）：{@code LinkedHashMap<分类, List<ExampleEntry>>}，
 * {@link ShowcaseRegistry.ExampleEntry} = {英文类名（导航键）, 中文显示名, 关键词, Supplier&lt;JComponent&gt; 示例工厂
 * [, String codeSample 示例代码片段（试点组件）]}。
 * 菜单/概览网格/详情页标题显示中文组件名（按钮、输入框、级联选择器……）。
 * 覆盖 ui 包全部 101 个公开组件（81 widget + 20 图表，图表页恢复自退役 AstChartDemo——
 * 暗色图表批 T3；MES 扩展批新增 SPC 控制图/帕累托/晶圆图/甘特与描述列表/上传/
 * 右键菜单/扫码框/动态表单/向导/报警面板/列表页；
 * AstTableColumn / AstTableModel 等模型支撑类
 * 通过 AstTable 示例真实实例化，不单列 Entry），每个组件至少一条 Entry 且
 * 示例工厂真实实例化该组件并展示核心状态（正常 / 禁用 / 主要变体）。
 * {@link AstMessage} / {@link AstNotification} 等静态弹出型组件提供触发按钮。
 *
 * <p>默认首页为「全部组件概览」：按分类网格列出所有组件名，点击跳转对应示例。
 *
 * <p>双模式约定（同 AstTabsDemo / AstSegmentedDemo）：
 * <ul>
 *   <li>无参：GUI 展示（EDT 启动）</li>
 *   <li>{@code --selfcheck}：无头构建注册表全部示例面板（invokeAndWait）+
     *       断言注册表条目数 ≥ {@link #MIN_REGISTRY}(139) 且 ≥ 覆盖清单
 *       {@link #EXPECTED_COMPONENTS} 的每一项、每条工厂无异常实例化并离屏绘制、
 *       菜单过滤行数、双主题 setCurrent 往返不抛异常、
 *       {@link ShowcaseSections} 三工厂基本断言（尺寸档位/明暗快照/交互区）、
 *       试点组件 codeSample 配齐与示例代码查看器构建，打印 OK 后退出</li>
 * </ul>
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck}
 */
public class ComponentShowcase {

    // ==================== 注册表 ====================

    /** 注册表条目数下限：当前注册表实际规模（130 条组件 Entry + 9 条非组件演示页，
     *  明细见 docs/framework/component-taxonomy.md §3）。下调即意味着演示页被删，须同步本常量。 */
    static final int MIN_REGISTRY = 139;

    /** 覆盖核对清单：ui 包公开组件（108 项 = 88 widget + 20 图表）。
     *  <p>不含 9 项：7 个布局件（AstRow/AstColumn/AstGrid/AstPanel/AstSection/AstSplit/AstSpace，
     *  由布局分类的 LayoutSystem 单页整体演示，无独立 Entry，见文末豁免注释）+
     *  AstRichTooltipManager / AstScrollBarUI（非 widget，已文档化豁免）。 */
    static final String[] EXPECTED_COMPONENTS = { "AstStatistic",
            // 基础组件
            "AstButton", "AstIcon", "AstStyledLabel", "AstEllipsis", "AstTag", "AstDivider", "AstCard",
            "AstAvatar", "AstAvatarGroup", "AstBadge", "AstContainer",
            // 输入组件
            "AstInput", "AstSearchInput", "AstTextArea", "AstFloatField", "AstInputNumber", "AstSelect",
            "AstAutoComplete", "AstMentions", "AstCheckbox", "AstRadio", "AstTriStateCheckBox", "AstSwitch",
            "AstSlider", "AstRate", "AstDatePicker", "AstTimePicker", "AstCalendar",
            "AstCascader", "AstTreeSelect", "AstTransfer", "AstForm",
            // 输入组件（MES 扩展批：扫码输入框 / 动态表单）
            "AstScanField", "AstDynamicForm",
            // 数据展示
            "AstTable", "AstCollapse", "AstCarousel", "AstTimeline", "AstTree",
            "AstProgress", "AstCircularProgress",
            // 数据展示（MES 扩展批：描述列表 / 附件上传 / 列表页）
            "AstDescriptions", "AstUpload", "AstListPage",
            // 数据展示（MES 扩展批二十六：条码 / 批二十七：二维码）
            "AstBarcode", "AstQrCode", "AstImage",
            // 数据展示（AI 组件族 B5：markdown 渲染）
            "AstMarkdown",
            // 其他（批三十二：水印 / 批三十九：新手引导）
            "AstWatermark", "AstTour",
            // 反馈
            "AstAlert", "AstMessage", "AstResult", "AstNotification", "AstMessageBox", "AstDialog",
            "AstDrawer", "AstLoading", "AstSkeleton", "AstProgressOverlay", "AstPopconfirm", "AstPopover", "AstTooltip",
            "AstRichTooltip",
            // 反馈（MES 扩展批：报警面板）
            "AstAlarmPanel",
            // 反馈（AI 组件族 B5：流式打字机 / 模型推理状态）
            "AstTypewriter", "AstModelStatus",
            // 导航
            "AstMenu", "AstTabs", "AstBreadcrumb", "AstAnchor", "AstAffix", "AstPagination", "AstDropdown",
            "AstSplitButton", "AstSteps", "AstSegmented",
            // 导航（MES 扩展批：右键菜单 / 向导）
            "AstContextMenu", "AstWizard",
            // 导航（页头，2026-12-05：el-page-header 同款）
            "AstPageHeader",
            // 其他
            "AstEmpty", "AstCloseButton", "AstFloatButton", "AstBacktop",
            // 其他（配色选择 / 命令面板：此前漏登记，2026-12-26 B0 补齐）
            "AstColorPicker", "AstCommandPalette",
            // 其他（AI 组件族 B5：聊天气泡列表）
            "AstChatList",
            // 图表组件（数据可视化 V4-V7；暗色图表批 T3 入册）
            "AstBarChart", "AstLineChart", "AstPieChart", "AstScatterChart", "AstRadarChart",
            "AstBoxPlotChart", "AstCandlestickChart", "AstWaterfallChart", "AstFunnel", "AstGauge", "AstBulletChart",
            "AstHeatmap", "AstCalendarHeatmap", "AstSankey", "AstTreemap", "AstSparkline",
            // 图表组件（MES 扩展批：SPC/帕累托/晶圆/甘特）
            "AstControlChart", "AstParetoChart", "AstWaferMap", "AstGantt",
    };
    // 豁免（非 widget，不入清单，终审账面补记）：
    // - AstRichTooltipManager：管理器单例（非组件），已由 demoRichTooltip 经
    //   getInstance().register(...) 真实调用；
    // - AstScrollBarUI：滚动条 UI 委托（非组件），由宿主 JScrollPane 装配路径覆盖；
    // - 7 个布局件（AstRow/AstColumn/AstGrid/AstPanel/AstSection/AstSplit/AstSpace）：
    //   由 CAT_LAYOUT 的 LayoutSystem 单页整体演示，无独立 ExampleEntry；
    // - AstTableColumn / AstTableModel：表格列/模型支撑类，已由 demoTable 随
    //   AstTable 真实实例化（包私有 AstTableCore / AstTableBridgeModel 同随）；
    // - FormValueProvider / FormInvalidMarker：接口，非组件。

    /**
     * 注册表存储已外移 {@link ShowcaseRegistry}（agent-ready P1 Task 5）：
     * 本类仅保留薄委托/别名——全部 {@code reg(...)} 调用点零改动，
     * 访问器（allEntries/findEntry）语义与抽取前一致。
     */

    /** 全部条目（跨分类扁平、按注册顺序；薄别名 → ShowcaseRegistry.all()）。 */
    static List<ExampleEntry> allEntries() {
        return ShowcaseRegistry.all();
    }

    /** 注册表条目总数。 */
    static int totalEntries() { return ShowcaseRegistry.total(); }

    /** 按组件名查找 ExampleEntry；无则 null（薄别名 → ShowcaseRegistry.byName()）。 */
    static ExampleEntry findEntry(String name) {
        return ShowcaseRegistry.byName(name);
    }

    /** 关键词归一化：小写、去首尾空白。 */
    private static String normalize(String q) {
        return q == null ? "" : q.trim().toLowerCase();
    }

    /** 匹配规则：中文名、英文名或关键词包含查询串（不区分大小写；空串匹配全部）。 */
    static boolean matches(ExampleEntry e, String query) {
        String q = normalize(query);
        if (q.isEmpty()) return true;
        return e.displayName.toLowerCase().contains(q)
                || e.name.toLowerCase().contains(q)
                || e.keywords.toLowerCase().contains(q);
    }

    static {
        // demo 随系统语言取值（V1：注册表在类装载期定格一次；zh 环境与既有中文观感零差异，
        // 无对应语言包的 locale 经取值链回落基础包 zh-CN）
        AstMessages.setLocale(java.util.Locale.getDefault());
        buildRegistry();
    }

    /** 展示矩阵试点组件（demo 收敛 T2/T3）：尺寸档位/主题对照分区 + codeSample 覆盖清单。 */
    static final String[] PILOT_COMPONENTS = {
            "AstButton", "AstInput", "AstSelect", "AstDatePicker",
            "AstDialog", "AstTable", "AstPagination", "AstForm",
    };

    /**
     * 构建全量注册表：按原注册顺序顺序调用九个分类页的 register()
     * （agent-ready P2 Task 3 拆分：reg() 调用块与示例工厂已按分类迁至 showcase 包，
     * LinkedHashMap 分类序 = 菜单结构保持等价；条目计数注释见各分类页与本类 selfCheck 输出）。
     */
    private static void buildRegistry() {
        ShowcaseRegistry.clear();   // 幂等清场：selfCheck 锁 zh 后重建（防条目翻倍）
        BasicPages.register();
        InputPages.register();
        DataPages.register();
        ChartPages.register();
        FeedbackPages.register();
        NavPages.register();
        OtherPages.register();
        CompositePages.register();
        LayoutPages.register();
        A11yPages.register();   // 批次三 · 3a：无障碍演示分类（侧栏末位）
    }

    // ==================== 双主题 ====================

    private static final String[] THEME_NAMES = {
            "element-light", "element-dark",
    };
    private static final String[] THEME_LABELS = { "Element", "Dark" };

    // ==================== UI 状态 ====================

    private static final String HOME_KEY = "@home";

    private static AstContainer rootContainer;
    private static JPanel toolbar;
    private static JPanel menuHost;
    private static AstMenu menu;
    private static JScrollPane centerScroll;
    private static JPanel centerHost;
    private static AstInput searchBox;
    private static AstSegmented themeSeg;
    private static javax.swing.Timer searchTimer;
    /** 导航折叠开关按钮（工具条左端，2026-12-05；字形随态切换）。 */
    private static AstButton collapseBtn;
    /** 导航折叠态：语言/主题 chrome 整体重建后经 {@link #applyNavCollapsed()} 重放（静态字段即现场）。 */
    private static boolean navCollapsed = false;
    /** 侧栏滚动宿主（aside 槽）。AstContainer.setAside 会把槽 pref 宽钉在 ASIDE_W——
     *  折叠窄条 64px 须由 {@link #applyNavCollapsed()} 显式同步槽宽（库语义是定宽槽，不改）。 */
    private static JScrollPane navScroll;
    /** 页头当前实例（navigate 重建；selfCheck 断言存在性/内容用）。 */
    private static AstPageHeader currentPageHeader;
    /** 浏览历史（最近访问的组件键，末尾=当前页；HOME 不入列）。去重移末 + 封顶 {@link #HISTORY_CAP}。 */
    private static final java.util.List<String> pageHistory = new java.util.ArrayList<String>();
    /** 历史封顶条数（超出裁最旧）。 */
    private static final int HISTORY_CAP = 10;

    /** 当前生效的搜索过滤串（已应用进菜单的）。 */
    private static String appliedFilter = "";
    /** 菜单重建计数（selfcheck 用于断言归一化后不逐 tick 重建）。 */
    private static int rebuildCounter = 0;
    /** 当前显示的导航键：{@link #HOME_KEY} 或组件名。 */
    private static String currentKey = HOME_KEY;
    /** 当前菜单里 可导航键 → {父项索引, 子项索引}（buildMenu 时同步重建）。 */
    private static final Map<String, int[]> navPositions = new LinkedHashMap<String, int[]>();

    /**
     * 语言切换后整体重建 chrome + 当前示例（批二十四 V2：组件经基类钩自动刷新，
     * showcase 宿主自身的 demo 文案在构建期取值——监听器里重建才能换语言）。
     * <p>静态字段强持（宿主应用级生命周期，进程存续期唯一窗口）：AstMessages 监听表为
     * 弱引用（WeakListenerList），匿名实例直接内联进注册参数则无外部强引用，GC 后静默
     * 失效——页面级监听不得照搬此形态（showcase 每次进页重建面板，静态表会把旧面板树
     * 钉住泄漏；页面级监听器已由组件强引用持有，无需另持）。</p>
     */
    private static final AstMessages.LocaleChangeListener LOCALE_REBUILD = new AstMessages.LocaleChangeListener() {
        public void onLocaleChanged(java.util.Locale oldL, java.util.Locale newL) {
            if (ShowcaseSections.isCapturing()) return;   // 快照捕获期禁切换重建
            SwingUtilities.invokeLater(new Runnable() { public void run() {
                if (frame == null) return;
                frame.setContentPane(buildRoot());
                frame.validate();
                frame.repaint();
            }});
        }
    };

    /**
     * 主题切换后整体重建 chrome + 当前示例，保证所有自绘文本立即随主题。
     * 静态字段强持理由同 {@link #LOCALE_REBUILD}（ThemeManager 监听表同为弱引用）。
     */
    private static final ThemeManager.ThemeChangeListener THEME_REBUILD = new ThemeManager.ThemeChangeListener() {
        public void onThemeChanged(Theme oldTheme, Theme newTheme) {
            if (ShowcaseSections.isCapturing()) return; // 快照捕获期间的临时明暗切换不得整体重建（防重建风暴）
            SwingUtilities.invokeLater(new Runnable() { public void run() {
                if (frame == null) return;
                frame.setContentPane(buildRoot());
                frame.validate();
                frame.repaint();
            }});
        }
    };

    // ==================== 入口 ====================

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    /** GUI 模式：EDT 构建展示窗口。 */
    private static void start() {
        frame = new JFrame(AstMessages.get("demo.app.title"));
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        // W4-1：全局命令面板——挂窗口树承载 Ctrl+K（示例三命令：跳页/主题/密度）
        sharedPalette = new AstCommandPalette();
        sharedPalette.register("nav.table", AstMessages.get("demo.component.table"),
                "table", new Runnable() { public void run() { navigate("AstTable"); } });
        sharedPalette.register("theme.dark", AstMessages.get("demo.themer.reset"),
                "theme reset", new Runnable() { public void run() { navigate(currentKey); } });
        sharedPalette.register("palette.demo", AstMessages.get("demo.component.palette"),
                "ctrl k", new Runnable() { public void run() { navigate("AstCommandPalette"); } });
        frame.setContentPane(buildRoot());
        // 命令面板挂 layered pane 零位（不占布局——frame.add 会顶掉 BorderLayout.CENTER 主内容）
        frame.getLayeredPane().add(sharedPalette, javax.swing.JLayeredPane.DEFAULT_LAYER);
        sharedPalette.setBounds(0, 0, 1, 1);
        frame.setSize(1200, 760);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);

        // 搜索实时过滤：AstInput 未暴露文档监听，用 150ms EDT Timer 轮询比对文本
        searchTimer = new javax.swing.Timer(150, new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { pollSearch(); }
        });
        searchTimer.start();

        // 语言/主题切换后整体重建 chrome + 当前示例：两监听表均为弱引用，注册静态字段
        // 强持的实例（内联匿名无外部强引用会被 GC 后静默失效；持有理由与页面级差异详字段注释）
        AstMessages.addLocaleChangeListener(LOCALE_REBUILD);
        ThemeManager.addThemeChangeListener(THEME_REBUILD);
    }

    // ==================== 骨架搭建 ====================

    /**
     * 构建整体骨架：AstContainer(HORIZONTAL) = header 工具条 + aside 菜单 + main 内容区。
     * 包私有可见：selfcheck 复用。
     */
    static JComponent buildRoot() {
        rootContainer = new AstContainer(AstContainer.Direction.HORIZONTAL);

        rootContainer.setHeader(buildToolbar());

        // 左侧：AstMenu 竖向导航（2.0 多开：多个分类可同时展开）
        menuHost = new JPanel(new BorderLayout());
        menuHost.setBackground(ThemeManager.getCurrent().getFillBlank());
        navScroll = new JScrollPane(menuHost,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        navScroll.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1,
                ThemeManager.getCurrent().getBorderBase()));
        navScroll.getViewport().setBackground(ThemeManager.getCurrent().getFillBlank());
        // 滚轮/箭头单位增量对齐中央区 20px 口径（JPanel 默认 1px/格——菜单几十项时
        // 滚动极慢，用户反馈「垂直滚动很小」；与下方 centerScroll 同款）
        navScroll.getVerticalScrollBar().setUnitIncrement(20);
        rootContainer.setAside(navScroll);

        // 中央：JScrollPane 包裹示例面板
        centerHost = new JPanel(new BorderLayout());
        centerHost.setBackground(ThemeManager.getCurrent().getFillBlank());
        centerScroll = new JScrollPane(centerHost);
        centerScroll.setBorder(null);
        centerScroll.getVerticalScrollBar().setUnitIncrement(20);
        rootContainer.setMain(centerScroll);

        rebuildMenu();
        // currentKey 而非 HOME_KEY：主题切换整体重建后保持当前示例页（注释与行为对齐；
        // 首次启动 currentKey 初值即 HOME_KEY，行为不变）
        navigate(currentKey);
        return rootContainer;
    }

    /** 顶部工具条：标题 + 搜索框 + 主题分段切换。 */
    private static JComponent buildToolbar() {
        toolbar = new JPanel(new BorderLayout(16, 0));
        toolbar.setBorder(new EmptyBorder(0, 16, 0, 16));

        // 左：AstStyledLabel 标题（主色加粗 + 默认正文）
        AstStyledLabel title = new AstStyledLabel(AstMessages.get("demo.toolbar.title"));
        // 样式区按英文前缀实际长度计算（zh/en 标题同以 "Swing Element UI" 开头；
        // 硬编码 16 恰好双语言成立但文案一改即错。addStyleRange 越界钳制，无需守卫）
        int titleAccentLen = Math.min("Swing Element UI".length(),
                AstMessages.get("demo.toolbar.title").length());
        title.addStyleRange(0, titleAccentLen, AstStyledLabel.StyleRange.builder()
                .fg(ThemeManager.getCurrent().getPrimary()).bold().build());
        JPanel west = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        west.setOpaque(false);
        // 导航折叠开关（2026-12-05）：双箭头字形随态切换（收起=向右指向展开方向，
        // 展开=向左指向收起方向）+ tooltip；AstIcon 实例随态重建（setIcon(Icon)）
        collapseBtn = new AstButton("", AstButton.Type.DEFAULT, true);
        collapseBtn.setIcon(new AstIcon(navCollapsed ? AstIcon.Type.DOUBLE_CHEVRON_RIGHT
                : AstIcon.Type.DOUBLE_CHEVRON_LEFT));
        collapseBtn.setToolTipText(AstMessages.get(navCollapsed
                ? "demo.menu.expand" : "demo.menu.collapse"));
        collapseBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { toggleNavCollapsed(); }
        });
        west.add(collapseBtn);
        west.add(title);
        toolbar.add(west, BorderLayout.WEST);

        // 中：搜索框（实时过滤菜单项）
        searchBox = new AstInput(AstMessages.get("demo.toolbar.search-placeholder"));
        searchBox.setPrefixIcon(AstIcon.SEARCH);
        searchBox.setColumns(18);
        if (!appliedFilter.isEmpty()) searchBox.setText(appliedFilter);
        JPanel center = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        center.setOpaque(false);
        center.add(searchBox);
        toolbar.add(center, BorderLayout.CENTER);

        // 右：主题切换（AstSegmented 四段）
        themeSeg = new AstSegmented();
        for (String label : THEME_LABELS) themeSeg.addItem(label);
        themeSeg.setSelectedIndex(Math.max(0, Arrays.asList(THEME_NAMES)
                .indexOf(ThemeManager.getCurrent().getName())));
        themeSeg.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int index) {
                if (index >= 0 && index < THEME_NAMES.length) ThemeManager.setCurrent(THEME_NAMES[index]);
            }
        });
        JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        east.setOpaque(false);
        JLabel themeTip = lbl(AstMessages.get("demo.toolbar.theme"));
        east.add(themeTip);
        east.add(themeSeg);
        toolbar.add(east, BorderLayout.EAST);

        applyToolbarTheme();
        return toolbar;
    }

    /** 工具条/菜单宿主/内容区的主题底色（buildRoot 与主题监听共用）。 */
    private static void applyToolbarTheme() {
        Theme t = ThemeManager.getCurrent();
        toolbar.setBackground(t.getFillLight());
        if (menuHost != null) menuHost.setBackground(t.getFillBlank());
        if (centerHost != null) centerHost.setBackground(t.getFillBlank());
    }

    // ==================== 菜单与导航 ====================

    /** 搜索轮询：文本变化才重建菜单。 */
    private static void pollSearch() {
        if (searchBox == null) return;
        // 与 appliedFilter 同口径归一（trim + 小写）：否则含大写的查询每个 tick 都误判
        // 「有变化」→ 整个 AstMenu 逐周期重建、展开态被反复清空（终审 Medium 修复）
        String q = normalize(searchBox.getText());
        if (!q.equals(appliedFilter)) rebuildMenuWith(q);
    }

    /** 用当前过滤串重建菜单。 */
    private static void rebuildMenu() { rebuildMenuWith(appliedFilter); }

    /** 用指定过滤串重建左侧菜单（过滤后无匹配的分类整体隐藏）。 */
    private static void rebuildMenuWith(String filter) {
        appliedFilter = normalize(filter);
        rebuildCounter++;
        menu = buildMenu(appliedFilter);
        if (menuHost != null) {
            menuHost.removeAll();
            menuHost.add(menu, BorderLayout.NORTH);
            menuHost.revalidate();
            menuHost.repaint();
        }
        // 折叠态重放（2026-12-05）：语言/主题/搜索三条重建路径都过这里——
        // 新 AstMenu 实例不带旧 collapsed 现场，统一由 applyNavCollapsed 重放
        applyNavCollapsed();
        syncMenuActive(currentKey);
    }

    /**
     * 切换导航折叠态（工具条开关回调，2026-12-05）。
     * 收起/展开仅作用于菜单本体（AstMenu.setCollapsed，Ant inlineCollapsed 逻辑），
     * 侧栏列宽随菜单首选宽自动收放（viewport 视图 pref 驱动）。
     */
    private static void toggleNavCollapsed() {
        navCollapsed = !navCollapsed;
        applyNavCollapsed();
    }

    /** 把折叠现场应用到当前菜单/开关按钮/侧栏槽宽（重建路径与开关回调共用）。 */
    private static void applyNavCollapsed() {
        if (menu != null) menu.setCollapsed(navCollapsed);
        if (collapseBtn != null) {
            collapseBtn.setIcon(new AstIcon(navCollapsed ? AstIcon.Type.DOUBLE_CHEVRON_RIGHT
                    : AstIcon.Type.DOUBLE_CHEVRON_LEFT));
            collapseBtn.setToolTipText(AstMessages.get(navCollapsed
                    ? "demo.menu.expand" : "demo.menu.collapse"));
        }
        // 侧栏槽宽同步（宽度缺陷修复 2026-12-05）：AstContainer.setAside 把槽 pref 宽钉在
        // ASIDE_W（定宽槽设计，显式 pref 永远覆盖内容驱动的宽度）——菜单收成 64px 后槽
        // 不跟随即「折叠后菜单宽度没变」的根因；槽宽由 demo 侧显式同步（64 ↔ ASIDE_W）
        if (navScroll != null) {
            int w = navCollapsed ? 64 : AstContainer.ASIDE_W;
            navScroll.setPreferredSize(new Dimension(w,
                    navScroll.getPreferredSize().height));
        }
        if (menuHost != null) {
            menuHost.revalidate();
            menuHost.repaint();
        }
    }

    /**
     * 按注册表 + 过滤串构建竖向菜单。
     * 第 0 项固定为「全部组件概览」；其后每个有匹配条目的分类一个子菜单父项。
     * 多开：{@code setUniqueOpen(false)}（2.0 能力，多个分类同时展开）。
     */
    private static AstMenu buildMenu(String filter) {
        AstMenu m = new AstMenu();
        m.setMode(AstMenu.Mode.VERTICAL);
        m.setUniqueOpen(false);
        navPositions.clear();
        navPositions.put(HOME_KEY, new int[]{0, -1});
        m.addMenuItem(AstMessages.get("demo.menu.overview"), AstIcon.Type.COLLECTION,
                new Runnable() { public void run() { navigate(HOME_KEY); } });   // 功能ⓧ4：菜单图标

        int parent = 0;
        for (String catKey : ShowcaseRegistry.categories()) {
            List<ExampleEntry> hits = new ArrayList<ExampleEntry>();
            for (ExampleEntry e : ShowcaseRegistry.byCategory(catKey)) if (matches(e, filter)) hits.add(e);
            if (hits.isEmpty()) continue;               // 无匹配分类隐藏
            parent++;
            String[] labels = new String[hits.size()];
            Runnable[] actions = new Runnable[hits.size()];
            int sub = 0;
            for (ExampleEntry e : hits) {
                final String key = e.name;
                labels[sub] = e.displayName;            // 菜单显示中文组件名
                actions[sub] = new Runnable() { public void run() { navigate(key); } };
                navPositions.put(key, new int[]{parent, sub});
                sub++;
            }
            m.addSubMenu(AstMessages.getFmt("demo.common.category-count", AstMessages.get(catKey), hits.size()), labels, actions);
            // 功能ⓧ4：分类父项挂图标（分类→图标映射，未命中不挂）
            m.setItemIconForLastEntry(categoryIcon(catKey));
        }
        return m;
    }

    /**
     * 菜单结构（供 selfcheck 断言行数）：{分类父项数, 匹配子项总数}。
     */
    static int[] menuStructure(String filter) {
        int parents = 0, subs = 0;
        for (String catKey : ShowcaseRegistry.categories()) {
            int n = 0;
            for (ExampleEntry e : ShowcaseRegistry.byCategory(catKey)) if (matches(e, filter)) n++;
            if (n > 0) { parents++; subs += n; }
        }
        return new int[]{parents, subs};
    }

    /** 同步菜单激活项到指定导航键（键被过滤掉时仅清除高亮）。 */
    private static void syncMenuActive(String key) {
        if (menu == null) return;
        int[] pos = navPositions.get(key);
        if (pos != null) menu.setActive(pos[0], pos[1]);
        else menu.setActive(-1);
    }

    /** 分类→图标映射（功能ⓧ4：侧栏菜单分类父项；未命中返回 null 不挂）。 */
    private static AstIcon.Type categoryIcon(String catKey) {
        if (ShowcaseKit.CAT_BASIC.equals(catKey)) return AstIcon.Type.STAR;
        if (ShowcaseKit.CAT_INPUT.equals(catKey)) return AstIcon.Type.EDIT;
        if (ShowcaseKit.CAT_DATA.equals(catKey)) return AstIcon.Type.FILE;
        if (ShowcaseKit.CAT_CHART.equals(catKey)) return AstIcon.Type.GRAPH;
        if (ShowcaseKit.CAT_FEEDBACK.equals(catKey)) return AstIcon.Type.BELL;
        if (ShowcaseKit.CAT_NAV.equals(catKey)) return AstIcon.Type.MENU;
        if (ShowcaseKit.CAT_OTHER.equals(catKey)) return AstIcon.Type.SPARKLES;
        if (ShowcaseKit.CAT_COMPOSITE.equals(catKey)) return AstIcon.Type.EQUIPMENT;
        if (ShowcaseKit.CAT_LAYOUT.equals(catKey)) return AstIcon.Type.ROBOT;
        if (ShowcaseKit.CAT_A11Y.equals(catKey)) return AstIcon.Type.EYE;   // 批次三 · 3a
        return null;
    }

    /** 切换中央内容区到指定导航键。 */
    private static void navigate(String key) {
        // 离页全局熄火：循环演示定时器/Worker（设备监控 800ms / 追溯回显 150ms / 折线实时
        // 100ms / 实时监控实景 500ms / 打字机流式 200ms / 聊天流式回复 300ms / ModelStatus 模拟推理 Worker）
        // 原本只「进页停旧」，离开页面后继续对已脱离层级的组件轮询且经 TimerQueue 强引用
        // 旧页面组件树不可 GC——导航切换时统一停表（null 安全，幂等；目标页构建时自行
        // 重建自身定时器）
        stopDeviceMonitorTimer();
        stopTraceEchoTimer();
        stopLineRealtimeTimer();
        stopLiveMonitorTimer();
        stopTypewriterDemoTimer();
        stopChatStreamTimer();
        stopModelStatusWorker();
        currentKey = key;
        ExampleEntry e = HOME_KEY.equals(key) ? null : findEntry(key);
        JComponent content = e == null ? buildOverview() : buildSection(e);
        recordPageVisit(key);
        JComponent header = buildPageHeader();   // HOME 返回 null（概览不挂页头）
        if (centerHost != null) {
            centerHost.removeAll();
            if (header != null) centerHost.add(header, BorderLayout.NORTH);
            centerHost.add(content, BorderLayout.CENTER);
            centerHost.revalidate();
            centerHost.repaint();
            if (centerScroll != null) centerScroll.getVerticalScrollBar().setValue(0);
        }
        syncMenuActive(key);
    }

    // ==================== 页头导航历史（AstPageHeader 实用接入，2026-12-05） ====================

    /**
     * 记录一次页面访问：去重移末（重访即置顶到末尾）+ 封顶裁最旧；HOME 不入列
     * （概览是导航基点，历史里都是组件页，back 走空即回概览）。
     */
    private static void recordPageVisit(String key) {
        if (HOME_KEY.equals(key)) return;
        pageHistory.remove(key);
        pageHistory.add(key);
        while (pageHistory.size() > HISTORY_CAP) pageHistory.remove(0);
    }

    /** 组件键 → 展示名（chips/页头内容共用）。 */
    private static String displayNameOf(String key) {
        ExampleEntry e = findEntry(key);
        return e == null ? key : e.displayName;
    }

    /**
     * 返回上一个使用页面：当前页退出历史，落到新的末尾项；历史空了回概览。
     * （navigate 会把目标重新移末——本就在末尾，顺序不变。）
     */
    private static void navigateBack() {
        pageHistory.remove(currentKey);
        String target = pageHistory.isEmpty() ? HOME_KEY
                : pageHistory.get(pageHistory.size() - 1);
        navigate(target);
    }

    /** 关闭历史条目（chip 的 × ）：移出历史；关的是当前页则等价返回上一页。 */
    private static void closeHistoryEntry(String key) {
        pageHistory.remove(key);
        if (HOME_KEY.equals(currentKey) || key.equals(currentKey)) {
            navigateBack();
            return;
        }
        navigate(currentKey);   // 重建页头（chip 消失），页面内容原样重挂
    }

    /**
     * 构建中央页头（AstPageHeader 实用接入）：内容标题 = 当前组件页名；back = 返回
     * 上一个使用页面；extra = 历史浏览 chips（点击跳转、× 关闭）。HOME 无页头。
     */
    private static JComponent buildPageHeader() {
        if (HOME_KEY.equals(currentKey)) {
            currentPageHeader = null;
            return null;
        }
        final AstPageHeader ph = new AstPageHeader(displayNameOf(currentKey));
        Runnable backAction = new Runnable() {
            public void run() { navigateBack(); }
        };
        ph.addBackListener(backAction);
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        chips.setOpaque(false);
        for (final String k : pageHistory) {
            JPanel chip = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
            chip.setOpaque(false);
            boolean current = k.equals(currentKey);
            AstButton jump = new AstButton(displayNameOf(k), AstButton.Type.DEFAULT, !current);
            // 当前页 chip 高亮（实心态）；其余朴素描边
            jump.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) { navigate(k); }
            });
            AstCloseButton close = new AstCloseButton(14);
            close.setOnClose(new Runnable() {
                public void run() { closeHistoryEntry(k); }
            });
            chip.add(jump);
            chip.add(close);
            chips.add(chip);
        }
        // 二轮布局优化（2026-12-06 用户反馈）：①历史 chips 从页头 far-right extra 槽移到
        // 标题右侧固定流式排布——不同页面标题宽度不同，chips 挂 extra 右对齐时视觉上挂在
        // 远端、随页面切换内容宽度变化观感漂移；AstPageHeader 组件保持 Element 右对齐
        // extra 语义不变，demo 侧改用组合式：[页头(返回+标题)] + [chips] 左对齐紧凑成条。
        // ②条不再随 BorderLayout NORTH 拉伸成全页宽——FlowLayout 按内容收敛（页头保持
        // 自身首选宽），视觉上是独立工具条组件而非通栏页带
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.setOpaque(false);
        bar.add(ph);
        bar.add(chips);
        currentPageHeader = ph;
        return bar;
    }

    // ==================== 页面构建 ====================

    /** 首页「全部组件概览」：按分类网格列出所有组件名，点击跳转。 */
    private static JComponent buildOverview() {
        Theme t = ThemeManager.getCurrent();
        JPanel p = vstack();
        JLabel title = new JLabel(AstMessages.get("demo.overview.title"));
        title.setFont(t.getFontLarge().deriveFont(Font.BOLD));
        title.setForeground(t.getTextPrimary());
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(title);
        JLabel desc = lbl(AstMessages.getFmt("demo.overview.desc", totalEntries()));
        desc.setBorder(new EmptyBorder(4, 0, 4, 0));
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(desc);
        for (String catKey : ShowcaseRegistry.categories()) {
            List<ExampleEntry> catEntries = ShowcaseRegistry.byCategory(catKey);
            p.add(caption(AstMessages.getFmt("demo.common.category-count", AstMessages.get(catKey), catEntries.size())));
            JPanel grid = new JPanel(new GridLayout(0, 4, 8, 8));
            grid.setOpaque(false);
            grid.setAlignmentX(Component.LEFT_ALIGNMENT);
            for (final ExampleEntry e : catEntries) {
                AstButton b = new AstButton(e.displayName);    // 概览网格同步中文组件名
                b.setTextStyle(true);
                b.addActionListener(new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent ev) { navigate(e.name); }
                });
                grid.add(b);
            }
            p.add(grid);
        }
        return p;
    }

    /** 单组件示例页：中文大标题（含英文类名）+ 分类路径 + 工厂面板（+ 试点组件「示例代码」入口）。 */
    private static JComponent buildSection(ExampleEntry e) {
        Theme t = ThemeManager.getCurrent();
        JPanel p = vstack();
        JLabel title = new JLabel(e.displayName);
        title.setFont(t.getFontLarge().deriveFont(Font.BOLD));
        title.setForeground(t.getTextPrimary());
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(title);
        JLabel path = lbl(AstMessages.getFmt("demo.section.path", e.name,
                AstMessages.get(ShowcaseRegistry.categoryOf(e.name)), e.keywords));
        path.setBorder(new EmptyBorder(2, 0, 8, 0));
        path.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(path);
        // 离开当前详情页先停实时定时器（审查 Minor ①）：Line 实时开关开启时导航到其他
        // 组件页，被替换的图表会以 10Hz 永久追加——空安全停止，非 Line 页为 no-op。
        // Carousel 自动轮播同理（审查 R1）：整页重建不停表则旧实例 Timer 泄漏累积；
        // AI 组件族 B5 三件同口径（打字机/聊天定时器 + ModelStatus Worker）
        stopLineRealtimeTimer();
        stopLiveMonitorTimer();
        stopCarouselAutoplay();
        stopTypewriterDemoTimer();
        stopChatStreamTimer();
        stopModelStatusWorker();
        JComponent demo = e.factory.get();
        demo.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(demo);
        if (e.codeSample != null) {
            AstButton codeBtn = new AstButton(AstMessages.get("demo.section.code-btn"));
            codeBtn.setTextStyle(true);
            codeBtn.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent ev) { showCodeSample(e); }
            });
            JPanel codeBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            codeBar.setOpaque(false);
            codeBar.setAlignmentX(Component.LEFT_ALIGNMENT);
            codeBar.add(lbl(AstMessages.get("demo.section.code-hint")));
            codeBar.add(codeBtn);
            p.add(codeBar);
        }
        return p;
    }

    /** 弹出示例代码查看器：模态 AstDialog 包裹只读等宽文本区与「复制到剪贴板」按钮。 */
    private static void showCodeSample(final ExampleEntry e) {
        if (frame == null) return;
        AstDialog.show(frame, AstMessages.getFmt("demo.code.title", e.name), buildCodeViewerBody(e.codeSample),
                new AstDialog.ResultCallback() {
                    public void onResult(int resultCode) { /* 仅关闭 */ }
                });
    }

    /**
     * 示例代码查看器主体（demo 收敛 T3）：只读等宽 {@link JTextArea}（主题 token 配色）
     * + 「复制到剪贴板」按钮（有选区时复制选区，回显提示）。
     * 包私有可见：selfCheck 构建与离屏绘制复用。
     */
    static JComponent buildCodeViewerBody(String code) {
        final JTextArea area = new JTextArea(code, 18, 62);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        Theme t = ThemeManager.getCurrent();
        area.setForeground(t.getTextRegular());
        area.setBackground(t.getFillLight());
        area.setCaretColor(t.getTextRegular());
        area.setBorder(new EmptyBorder(8, 8, 8, 8));
        JScrollPane scroll = new JScrollPane(area);
        final JLabel feedback = lbl(" ");
        AstButton copyBtn = new AstButton(AstMessages.get("demo.code.copy"), AstButton.Type.PRIMARY, false);
        copyBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                try {
                    String text = area.getSelectedText() != null ? area.getSelectedText() : area.getText();
                    java.awt.datatransfer.StringSelection sel =
                            new java.awt.datatransfer.StringSelection(text);
                    java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, null);
                    feedback.setText(AstMessages.get("demo.code.copied"));
                } catch (Exception ex) {
                    feedback.setText(AstMessages.getFmt("demo.code.copy-failed", ex.getMessage()));
                }
            }
        });
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bar.setOpaque(false);
        bar.add(feedback);
        bar.add(copyBtn);
        JPanel root = new JPanel(new BorderLayout(0, 8));
        root.setOpaque(false);
        root.add(scroll, BorderLayout.CENTER);
        root.add(bar, BorderLayout.SOUTH);
        return root;
    }

    // ==================== 自检 =====================

    /**
     * 离屏绘制组件（断言渲染不抛异常；尺寸钳制防止超大面板）。
     * 绘前深布局（口径同 tools/VisualBaselineCheck.render：validate 需挂窗 peer，
     * 单层 doLayout 不落嵌套子 bounds——不深布局则 paint 出纯背景，R10 断言必误报）。
     *
     * @return 绘制结果图像，供像素级断言（{@link #assertRendered}）复用
     */
    private static BufferedImage paintOffscreen(JComponent c) {
        Dimension d = c.getPreferredSize();
        int w = Math.max(1, Math.min(d.width <= 0 ? 320 : d.width, 900));
        int h = Math.max(1, Math.min(d.height <= 0 ? 120 : d.height, 720));
        c.setSize(w, h);
        deepLayout(c);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }

    /** 递归 doLayout：Container.doLayout 只落本层子 bounds，嵌套容器须逐层再排（离屏口径，同 VisualBaselineCheck）。 */
    private static void deepLayout(Component c) {
        c.doLayout();
        if (c instanceof Container) {
            for (Component ch : ((Container) c).getComponents()) deepLayout(ch);
        }
    }

    /**
     * R10 渲染冒烟闸门（2026-10-30）：示例面板离屏绘制后不得空渲染。
     * <p>
     * 口径同 tools/VisualBaselineCheck 批六十四空渲染闸门（阈值 100：空渲染为 0，
     * 而 badge 等小件合法内容即有 300+ 像素）——以采样直方图的众数色为背景参照，
     * 统计全图与其不同的像素数；空渲染（只刷背景）计数为 0，正常面板的文字/
     * 组件/边框内容远超阈值。构建成功但 paint 后全空的面板在此直接失败，
     * 失败消息含 Entry 名与像素计数。
     *
     * @param e   示例条目（失败消息锚点）
     * @param img {@link #paintOffscreen} 的绘制结果
     */
    private static void assertRendered(ExampleEntry e, BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        // 背景参照：每 4 像素取 1 的采样直方图众数色（抗 (0,0) 恰为内容色的偏差）
        LinkedHashMap<Integer, Integer> hist = new LinkedHashMap<Integer, Integer>();
        for (int i = 0; i < px.length; i += 4) {
            Integer old = hist.get(px[i]);
            hist.put(px[i], old == null ? 1 : old + 1);
        }
        int bg = px[0], best = -1;
        for (Map.Entry<Integer, Integer> en : hist.entrySet()) {
            if (en.getValue() > best) { best = en.getValue(); bg = en.getKey(); }
        }
        int diff = 0;
        for (int i = 0; i < px.length; i++) {
            if (px[i] != bg) diff++;
        }
        assert diff > 100 : "[BLANK] " + e.name + " 空渲染：仅 " + diff + " 个与背景不同的像素"
                + "（须 >100，口径同 VisualBaselineCheck 空渲染闸门；面板 " + w + "x" + h + "）";
    }

    /**
     * 无头自检（{@code java -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck}）：
     * ① 注册表完整性（条目数 ≥ {@link #MIN_REGISTRY}(139)、覆盖 {@link #EXPECTED_COMPONENTS} 全集、
     * 名字唯一、每分类非空、中文显示名全量合规 + 抽样 5 个中文名 + 中文/英文搜索命中
     * + MES 补齐批新项关键词可检出——registry 直查与菜单过滤双路径）；
     * ② 全量示例工厂无异常实例化（面板非 null 断言 + 构建计数）+ 离屏绘制
     * （R10 渲染冒烟闸门：每面板非空像素断言，与背景不同的像素数须 >100——
     * 口径同 VisualBaselineCheck 空渲染闸门，空渲染面板在此直接失败）；
     * ③ 首页概览构建 + AstIcon 方块网格
     * （60 格 / 每行恰好 10 枚换行 / 图标格内四向等距居中 / 无横向溢出 / 每格中文名 / 抽样 3 格）；
     * ④ 菜单过滤行数（全量 / 命中 / 无匹配只剩概览行）；⑤ AstProgressOverlay 真实安装/移除；
     * ⑥ 根骨架离屏绘制；⑦ 双主题 setCurrent 往返不抛异常 + 正文/底色对比度。
     * 全部通过打印 OK 后 {@code System.exit(0)}。
     */
    static void selfCheck() {
        // 自检锁定 zh：注册表/菜单/图标名/关键词断言均为中文锚点，与运行机系统语言解耦
        AstMessages.setLocale(java.util.Locale.SIMPLIFIED_CHINESE);
        buildRegistry();
        final Throwable[] err = {null};
        // 跨 EDT 阶段共享：根骨架 / 全量菜单结构 / 进度遮罩句柄
        final JComponent[] rootRef = {null};
        final int[] all = {0, 0};
        final int[] smokeBuilt = {0};   // ③ 全量工厂成功构建的面板数（收尾统计输出）
        final AstProgressOverlay.Handle[] overlayRef = {null};

        // ============ 阶段 A：构建 + 注册表断言 + 收起态菜单 + 展开全部分类 ============
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    // ---- ① 注册表完整性 ----
                    int total = 0;
                    Set<String> names = new LinkedHashSet<String>();
                    for (String catKey : ShowcaseRegistry.categories()) {
                        List<ExampleEntry> catEntries = ShowcaseRegistry.byCategory(catKey);
                        assert !catEntries.isEmpty() : "分类不得为空: " + catKey;
                        for (ExampleEntry e : catEntries) {
                            total++;
                            names.add(e.name);
                            assert e.keywords != null : "keywords 不得为 null: " + e.name;
                            assert e.factory != null : "factory 不得为 null: " + e.name;
                        }
                    }
                    assert total >= MIN_REGISTRY
                            : "注册表条目数须 ≥ " + MIN_REGISTRY + ", got " + total;
                    assert names.size() == total : "组件名必须唯一: names=" + names.size() + " total=" + total;
                    assert ShowcaseRegistry.categoryCount() >= 5
                            : "分类数须 ≥ 5, got " + ShowcaseRegistry.categoryCount();
                    for (String expect : EXPECTED_COMPONENTS) {
                        assert findEntry(expect) != null : "缺少组件 Entry: " + expect;
                    }
                    // ---- T3：试点组件 codeSample 必须配齐（8 组件试点）----
                    for (String pilot : PILOT_COMPONENTS) {
                        ExampleEntry pe = findEntry(pilot);
                        assert pe != null && pe.codeSample != null && !pe.codeSample.isEmpty()
                                : "试点组件缺 codeSample: " + pilot;
                    }
                    assert totalEntries() == total : "totalEntries 与遍历计数一致";

                    // ---- ①b 菜单中文化：displayName 全量合规 + 抽样 5 个中文名 + 中文/英文搜索命中 ----
                    Set<String> dispNames = new LinkedHashSet<String>();
                    for (ExampleEntry e : allEntries()) {
                        assert e.displayName != null && !e.displayName.isEmpty()
                                : "displayName 不得为空: " + e.name;
                        assert !e.displayName.startsWith("Ast")
                                : "菜单显示名应为中文组件名（非类名）: " + e.name + " → " + e.displayName;
                        dispNames.add(e.displayName);
                    }
                    assert dispNames.size() == total
                            : "中文显示名必须唯一: " + dispNames.size() + " vs " + total;
                    String[][] sampleZh = {
                            {"AstButton", "按钮"}, {"AstCascader", "级联选择器"}, {"AstSlider", "滑动输入条"},
                            {"AstCircularProgress", "进度环"}, {"AstLoading", "加载中"},
                    };
                    for (String[] s : sampleZh) {
                        ExampleEntry e = findEntry(s[0]);
                        assert e != null && s[1].equals(e.displayName)
                                : "抽样中文名: " + s[0] + " 应为「" + s[1]
                                  + "」, got " + (e == null ? "null" : e.displayName);
                    }
                    // 搜索匹配：中文名 / 英文类名 / 关键词 三者任一包含即命中
                    buildMenu("按钮");
                    assert navPositions.containsKey("AstButton") : "搜索「按钮」应命中 AstButton 条目";
                    assert menuStructure("按钮")[1] >= 1 : "搜索「按钮」应至少命中一条";
                    buildMenu("级联");
                    assert navPositions.containsKey("AstCascader") : "搜索「级联」应命中 AstCascader";
                    buildMenu("AstButton");
                    assert navPositions.containsKey("AstButton") : "搜索英文类名应仍命中 AstButton";
                    // ---- ①c MES 补齐批（2026-09-27）新项关键词可检出：registry 关键词直查
                    //      + 菜单过滤路径抽样（保证新组件可被搜索找到）----
                    String[][] newEntryHits = {
                            {"AstControlChart", "判异"}, {"AstControlChart", "SPC"},
                            {"AstParetoChart", "帕累托"}, {"AstWaferMap", "晶圆"},
                            {"AstWaferMap", "比对"}, {"AstGantt", "甘特"},
                            {"AstDescriptions", "描述列表"}, {"AstUpload", "上传"},
                            {"AstContextMenu", "右键"}, {"AstScanField", "扫码"},
                            {"AstSearchInput", "搜索框"}, {"AstSearchInput", "回车"},
                            // AstSkeleton（2026-10-03 入册；2026-10-06 批八统一双骨架——八型+双风格关键词可检出）
                            {"AstSkeleton", "骨架屏"}, {"AstSkeleton", "扫光"},
                            {"AstSkeleton", "呼吸"}, {"AstSkeleton", "TABLE"},
                            // AstTreeSelect（2026-10-03）：树形选择新组件关键词可检出
                            {"AstTreeSelect", "树形选择"}, {"AstTreeSelect", "下拉树"},
                            {"AstDynamicForm", "动态表单"}, {"AstWizard", "向导"},
                            {"AstAlarmPanel", "报警"}, {"AstListPage", "列表页"},
                            // 既有图表页新增能力开关同样可检索
                            {"AstLineChart", "双轴"}, {"AstLineChart", "实时"}, {"AstBarChart", "双轴"},
                            // 组合层 demo 批（2026-09-30）：聚合组件分类两 Entry 关键词可检出
                            {"AstCrudPage", "增删改查"}, {"AstCrudPage", "脏行"},
                            {"AstFormDialog", "弹窗表单"}, {"AstFormDialog", "保窗"},
                            // 组合层批二收尾 demo（2026-09-30）：指标墙/主从视图两 Entry 关键词可检出
                            {"AstKpiBoard", "指标墙"}, {"AstKpiBoard", "sparkline"},
                            {"AstMasterDetailView", "主从"}, {"AstMasterDetailView", "联动"},
                            // 组合层批三收尾 demo（2026-09-30）：SPC 分析页/设备监控墙两 Entry 关键词可检出
                            {"AstSpcAnalysisPage", "判异"}, {"AstSpcAnalysisPage", "规格限"},
                            {"AstDeviceMonitorView", "监控"}, {"AstDeviceMonitorView", "实时"},
                            // 组合层批四收尾 demo（2026-10-01）：工单报工台/BOM 浏览器/批次追溯三 Entry 关键词可检出
                            {"AstWorkOrderReportPage", "报工"}, {"AstWorkOrderReportPage", "工位"},
                            {"AstBomExplorerView", "BOM"}, {"AstBomExplorerView", "物料清单"},
                            {"AstTraceabilityView", "追溯"}, {"AstTraceabilityView", "谱系"},
                            // 组合层批七收尾 demo（2026-10-05）：工作台壳/动态字段组/抽屉表单 Entry 关键词可检出
                            //（骨架屏条目批八双骨架统一后归反馈分类，风格关键词检出见反馈分类段）
                            {"AstShellPage", "工作台"}, {"AstShellPage", "折叠"},
                            {"AstFormList", "字段组"}, {"AstFormList", "联系方式"},
                            {"AstFormDrawer", "抽屉"}, {"AstFormDrawer", "校验"},
                            // 组合层批九（2026-10-06）：记录列表 Entry 关键词可检出
                            {"AstRecordList", "记录列表"}, {"AstRecordList", "全选"},
                            // 组合层批十（2026-10-06）：区块卡 Entry 关键词可检出
                            {"AstSectionCard", "区块卡"}, {"AstSectionCard", "折叠"},
                            // 组合层批十三（2026-10-06）：描述卡 Entry 关键词可检出
                            {"AstDescCard", "描述卡"}, {"AstDescCard", "编辑"},
                            // 组合层批十六（2026-10-06）：审批视图 Entry 关键词可检出
                            {"AstApprovalView", "审批"}, {"AstApprovalView", "驳回"},
                            // 组合层批十七（2026-10-06）：安灯看板 Entry 关键词可检出
                            {"AstAndonBoard", "安灯"}, {"AstAndonBoard", "升级"},
                            // 组合层批十八（2026-10-06）：交接班 Entry 关键词可检出
                            {"AstHandoverLog", "交接班"}, {"AstHandoverLog", "待办"},
                            // 组合层批十九（2026-10-06）：来料检验 Entry 关键词可检出
                            {"AstIqcCard", "来料检验"}, {"AstIqcCard", "让步"},
                            // AI 组件族 B5（2026-11-02）：四组件 Entry 关键词可检出
                            {"AstTypewriter", "打字"}, {"AstMarkdown", "渲染"},
                            {"AstChatList", "气泡"}, {"AstModelStatus", "推理"},
                    };
                    for (String[] hit : newEntryHits) {
                        ExampleEntry ne = findEntry(hit[0]);
                        assert ne != null && matches(ne, hit[1])
                                : "新组件 " + hit[0] + " 应可按关键词「" + hit[1] + "」检出";
                    }
                    buildMenu("扫码");
                    assert navPositions.containsKey("AstScanField") : "搜索「扫码」应命中 AstScanField";
                    buildMenu("搜索框");
                    assert navPositions.containsKey("AstSearchInput") : "搜索「搜索框」应命中 AstSearchInput";
                    buildMenu("帕累托");
                    assert navPositions.containsKey("AstParetoChart") : "搜索「帕累托」应命中 AstParetoChart";
                    buildMenu("增删改查");
                    assert navPositions.containsKey("AstCrudPage") : "搜索「增删改查」应命中 AstCrudPage（聚合组件分类）";
                    buildMenu("指标墙");
                    assert navPositions.containsKey("AstKpiBoard") : "搜索「指标墙」应命中 AstKpiBoard（聚合组件分类）";
                    buildMenu("主从");
                    assert navPositions.containsKey("AstMasterDetailView") : "搜索「主从」应命中 AstMasterDetailView（聚合组件分类）";
                    buildMenu("SPC 分析");
                    assert navPositions.containsKey("AstSpcAnalysisPage") : "搜索「SPC 分析」应命中 AstSpcAnalysisPage（聚合组件分类）";
                    buildMenu("设备监控");
                    assert navPositions.containsKey("AstDeviceMonitorView") : "搜索「设备监控」应命中 AstDeviceMonitorView（聚合组件分类）";
                    buildMenu("工单报工");
                    assert navPositions.containsKey("AstWorkOrderReportPage") : "搜索「工单报工」应命中 AstWorkOrderReportPage（聚合组件分类）";
                    buildMenu("BOM 浏览");
                    assert navPositions.containsKey("AstBomExplorerView") : "搜索「BOM 浏览」应命中 AstBomExplorerView（聚合组件分类）";
                    buildMenu("批次追溯");
                    assert navPositions.containsKey("AstTraceabilityView") : "搜索「批次追溯」应命中 AstTraceabilityView（聚合组件分类）";
                    buildMenu("工作台壳");
                    assert navPositions.containsKey("AstShellPage") : "搜索「工作台壳」应命中 AstShellPage（聚合组件分类）";
                    buildMenu("骨架屏");
                    assert navPositions.containsKey("AstSkeleton") : "搜索「骨架屏」应命中 AstSkeleton（反馈分类，批八统一件）";
                    buildMenu("动态字段组");
                    assert navPositions.containsKey("AstFormList") : "搜索「动态字段组」应命中 AstFormList（聚合组件分类）";
                    buildMenu("抽屉表单");
                    assert navPositions.containsKey("AstFormDrawer") : "搜索「抽屉表单」应命中 AstFormDrawer（聚合组件分类）";
                    buildMenu("记录列表");
                    assert navPositions.containsKey("AstRecordList") : "搜索「记录列表」应命中 AstRecordList（聚合组件分类）";
                    buildMenu("区块卡");
                    assert navPositions.containsKey("AstSectionCard") : "搜索「区块卡」应命中 AstSectionCard（聚合组件分类）";
                    buildMenu("描述卡");
                    assert navPositions.containsKey("AstDescCard") : "搜索「描述卡」应命中 AstDescCard（聚合组件分类）";
                    buildMenu("审批");
                    assert navPositions.containsKey("AstApprovalView") : "搜索「审批」应命中 AstApprovalView（聚合组件分类）";
                    buildMenu("安灯");
                    assert navPositions.containsKey("AstAndonBoard") : "搜索「安灯」应命中 AstAndonBoard（聚合组件分类）";
                    buildMenu("交接班");
                    assert navPositions.containsKey("AstHandoverLog") : "搜索「交接班」应命中 AstHandoverLog（聚合组件分类）";
                    buildMenu("来料检验");
                    assert navPositions.containsKey("AstIqcCard") : "搜索「来料检验」应命中 AstIqcCard（聚合组件分类）";
                    buildMenu("打字机");
                    assert navPositions.containsKey("AstTypewriter") : "搜索「打字机」应命中 AstTypewriter（反馈分类，AI 组件族 B5）";
                    buildMenu("Markdown");
                    assert navPositions.containsKey("AstMarkdown") : "搜索「Markdown」应命中 AstMarkdown（数据展示分类，AI 组件族 B5）";
                    buildMenu("聊天气泡");
                    assert navPositions.containsKey("AstChatList") : "搜索「聊天气泡」应命中 AstChatList（其他分类，AI 组件族 B5）";
                    buildMenu("推理状态");
                    assert navPositions.containsKey("AstModelStatus") : "搜索「推理状态」应命中 AstModelStatus（反馈分类，AI 组件族 B5）";
                    buildMenu("");                         // 恢复全量导航键（⑤ 重建菜单会再次覆盖）

                    // ---- ② 根骨架 + 宿主窗口（ProgressOverlay 需要 JLayeredPane 祖先）----
                    frame = new JFrame("ComponentShowcase SC");
                    frame.setSize(1160, 720);
                    rootRef[0] = buildRoot();
                    frame.setContentPane(rootRef[0]);
                    frame.setVisible(true);

                    // ---- ③ 全量工厂实例化 + 离屏绘制（每条工厂真实实例化组件；
                    //      smoke 收口：非 null 断言 + 构建计数随 OK 行输出；
                    //      R10 渲染冒烟闸门：每面板非空像素断言）----
                    int built = 0;
                    for (ExampleEntry e : allEntries()) {
                        JComponent panel = e.factory.get();     // 抛异常即失败
                        assert panel != null : "示例工厂应构建非 null 面板: " + e.name;
                        assertRendered(e, paintOffscreen(panel));
                        built++;
                    }
                    assert built == totalEntries()
                            : "全量工厂构建数应与注册表条目数一致: " + built + " vs " + totalEntries();
                    smokeBuilt[0] = built;

                    // ---- ③b 展示矩阵分区（T2）：ShowcaseSections 三工厂基本断言 ----
                    ShowcaseSections.checkBasics();

                    // ---- ③c 示例代码查看器（T3）：主体构建 + 离屏绘制 + 文字/底色对比度 + 详情页入口 ----
                    JComponent viewer = buildCodeViewerBody(findEntry("AstButton").codeSample);
                    paintOffscreen(viewer);
                    ElementTheme.assertContrast(ThemeManager.getCurrent().getTextRegular(),
                            ThemeManager.getCurrent().getFillLight(), "示例代码查看器 文字/底色");
                    // 详情页含「示例代码」入口按钮（试点组件），构建 + 离屏绘制不抛异常
                    paintOffscreen(buildSection(findEntry("AstButton")));

                    // ---- ④ 首页概览 ----
                    paintOffscreen(buildOverview());

                    // ---- ④b AstIcon 方块网格：113 格（BACK 入册）/ 每行 10 枚换行 / 图标格内四向居中 / 无横向溢出 ----
                    JPanel iconGrid = createIconGrid();
                    assert AstIcon.Type.values().length == 113
                            : "图标总数应为 113（BACK 入册）, got types=" + AstIcon.Type.values().length;
                    assert iconGrid.getComponentCount() == 113
                            : "图标网格格数应 = 113, got " + iconGrid.getComponentCount();
                    Theme thm = ThemeManager.getCurrent();
                    GridLayout iconLayout = (GridLayout) iconGrid.getLayout();
                    assert iconLayout.getHgap() == thm.getSpaceSm() && iconLayout.getVgap() == thm.getSpaceSm()
                            : "网格格间距应用 spaceSm token, got "
                              + iconLayout.getHgap() + "/" + iconLayout.getVgap();
                    // 离屏布局（无 peer）：标准容器宽 = 默认 1200 窗口主区内容宽（1200 − aside 220 − vstack 左右留白 32）。
                    // 两遍布局（先量总高再定高重排），逐层 doLayout 级联：网格 → 格(GridBag) → 方块(GridBag)
                    int stdW = 1200 - AstContainer.ASIDE_W - 32;
                    iconGrid.setSize(stdW, 4000);
                    iconGrid.doLayout();
                    int maxBottom = 0;
                    for (int i = 0; i < iconGrid.getComponentCount(); i++) {
                        Component cell = iconGrid.getComponent(i);
                        maxBottom = Math.max(maxBottom, cell.getY() + cell.getHeight());
                    }
                    assert maxBottom > 0 : "图标格应已布局出非零高度";
                    iconGrid.setSize(stdW, maxBottom);
                    iconGrid.doLayout();
                    for (int i = 0; i < iconGrid.getComponentCount(); i++) {
                        JComponent cell = (JComponent) iconGrid.getComponent(i);
                        cell.doLayout();                    // 格内 GridBagLayout：方块 + 中文名
                        cell.getComponent(0).doLayout();    // 方块内 GridBagLayout：30px 图标定位
                    }

                    // 竖向换行：每行恰好 10 枚——同 y 为同行，每逢 10 枚 y 跳增（112 枚 = 12 行）
                    int rowCount = 0;
                    for (int i = 0; i < iconGrid.getComponentCount(); i++) {
                        Component cell = iconGrid.getComponent(i);
                        if (i % ICON_GRID_COLS == 0) {
                            rowCount++;
                            if (i > 0) {
                                Component prevRowHead = iconGrid.getComponent(i - ICON_GRID_COLS);
                                assert cell.getY() > prevRowHead.getY()
                                        : "第 " + i + " 枚应换行（y 须大于上一行首枚）";
                            }
                        } else {
                            assert cell.getY() == iconGrid.getComponent(i - 1).getY()
                                    : "第 " + i + " 枚应与前一枚同行（不满 10 不换行）";
                        }
                    }
                    assert rowCount == 12 : "112 枚 ÷ 每行 10 枚应得 12 行（向上取整）, got " + rowCount;

                    // 无横向溢出：网格 preferred 宽 ≤ 视口宽（标准容器），网格宽 = 容器宽，全部格落在网格内
                    assert iconGrid.getPreferredSize().width <= stdW
                            : "网格 preferred 宽应 ≤ 视口宽（消灭横向滚动条）, got "
                              + iconGrid.getPreferredSize().width + " vs " + stdW;
                    assert iconGrid.getWidth() == stdW
                            : "网格宽应随容器宽（格宽均分）, got " + iconGrid.getWidth() + " vs " + stdW;
                    for (int i = 0; i < iconGrid.getComponentCount(); i++) {
                        Component cell = iconGrid.getComponent(i);
                        assert cell.getX() >= 0 && cell.getX() + cell.getWidth() <= iconGrid.getWidth()
                                : "第 " + i + " 格横向溢出网格: x=" + cell.getX()
                                  + " right=" + (cell.getX() + cell.getWidth())
                                  + " gridW=" + iconGrid.getWidth();
                    }

                    // 离屏绘制一遍：每格「2 子组件、图标 30px 四向等距居中、中文名正确、墨迹落在方块内」
                    BufferedImage gridImg = new BufferedImage(stdW, iconGrid.getHeight(), BufferedImage.TYPE_INT_ARGB);
                    Graphics2D ggi = gridImg.createGraphics();
                    try { iconGrid.paint(ggi); } finally { ggi.dispose(); }
                    Color tileBg = thm.getFillLight();
                    for (int i = 0; i < iconGrid.getComponentCount(); i++) {
                        IconGridCell cell = (IconGridCell) iconGrid.getComponent(i);
                        assert cell.getComponentCount() == 2 : "每格应含「方块 + 中文名」两个子组件: #" + i;
                        JLabel nameLbl = (JLabel) cell.getComponent(1);
                        String expect = iconName(cell.type);
                        assert expect != null && !expect.isEmpty() && expect.equals(nameLbl.getText())
                                : "第 " + i + " 格中文名应为「" + expect + "」, got「" + nameLbl.getText() + "」";
                        // 图标居中：方块内唯一子组件（30px 图标）四向留白对称（±2px，布局舍入容差）
                        JComponent tileComp = (JComponent) cell.getComponent(0);
                        assert tileComp.getComponentCount() == 1 : "方块内应仅含图标一个子组件: #" + i;
                        Component iconComp = tileComp.getComponent(0);
                        assert iconComp.getWidth() == ICON_SIZE && iconComp.getHeight() == ICON_SIZE
                                : "图标绘制尺寸应保持 " + ICON_SIZE + "px, got "
                                  + iconComp.getWidth() + "x" + iconComp.getHeight() + " #" + i;
                        int padL = iconComp.getX();
                        int padR = tileComp.getWidth() - iconComp.getX() - iconComp.getWidth();
                        int padT = iconComp.getY();
                        int padB = tileComp.getHeight() - iconComp.getY() - iconComp.getHeight();
                        assert Math.abs(padL - padR) <= 2 && Math.abs(padT - padB) <= 2
                                : "第 " + i + " 格（" + expect + "）图标应水平+垂直居中（等距留白 ±2px）"
                                  + ": L" + padL + " R" + padR + " T" + padT + " B" + padB;
                        // 图标墨迹：方块内部（避开 1px 描边与外部透明区）应检出与 fillLight 色差 > 24 的像素
                        Rectangle tb = tileComp.getBounds();
                        tb.translate(cell.getX(), cell.getY());
                        int ink = 0;
                        for (int y = tb.y + 2; y < tb.y + tb.height - 2 && ink < 3; y++)
                            for (int x = tb.x + 2; x < tb.x + tb.width - 2 && ink < 3; x++) {
                                int p = gridImg.getRGB(x, y);
                                int d = Math.abs(((p >> 16) & 0xFF) - tileBg.getRed())
                                        + Math.abs(((p >> 8) & 0xFF) - tileBg.getGreen())
                                        + Math.abs((p & 0xFF) - tileBg.getBlue());
                                if (d > 24) ink++;
                            }
                        assert ink >= 3 : "第 " + i + " 格（" + expect + "）方块内应检出图标墨迹, ink=" + ink;
                    }
                    // 抽样 3 格中文名文字正确（独立字面量，防映射数组整体错位）
                    int[] iconSampleIdx = {0, 8, 60};   // BACK 插 ordinal 20 → 后段索引整体 +1（实心删除 59→60）
                    String[] iconSampleZh = {"对勾", "搜索", "实心删除"};
                    for (int si = 0; si < iconSampleIdx.length; si++) {
                        IconGridCell cell = (IconGridCell) iconGrid.getComponent(iconSampleIdx[si]);
                        assert cell.type == AstIcon.Type.values()[iconSampleIdx[si]]
                                : "抽样格类型应按枚举序: #" + iconSampleIdx[si];
                        JLabel nameLbl = (JLabel) cell.getComponent(1);
                        assert iconSampleZh[si].equals(nameLbl.getText())
                                : "抽样格 " + iconSampleIdx[si] + " 中文名应为「" + iconSampleZh[si]
                                  + "」, got「" + nameLbl.getText() + "」";
                    }

                    // 横向滚动仅降级：容器窄于「方块可容下限」时网格宽守住下限（此时才出现横向滚动条）；
                    // 600px 标准窄容器验证：格仍全部落在网格内，网格不越出容器
                    int narrowW = 600;
                    iconGrid.setSize(narrowW, 4000);
                    iconGrid.doLayout();
                    int minGridW = ICON_GRID_COLS * ICON_TILE + (ICON_GRID_COLS - 1) * thm.getSpaceSm();
                    assert iconGrid.getPreferredSize().width == minGridW
                            : "过窄容器(" + narrowW + "px)网格 preferred 宽应守住方块可容下限 "
                              + minGridW + "（降级出横向滚动）, got " + iconGrid.getPreferredSize().width;
                    for (int i = 0; i < iconGrid.getComponentCount(); i++) {
                        Component cell = iconGrid.getComponent(i);
                        assert cell.getX() >= 0 && cell.getX() + cell.getWidth() <= narrowW
                                : "窄容器下第 " + i + " 格仍不得溢出网格: right="
                                  + (cell.getX() + cell.getWidth()) + " vs " + narrowW;
                    }

                    // 纵向滚动包裹：JScrollPane 可视 3 行（余下纵向滚动），区块 pref 宽 ≤ 页面内容宽
                    JComponent iconGridScroll = buildIconGrid();
                    assert iconGridScroll instanceof JScrollPane : "图标网格应以 JScrollPane 包裹（纵向滚动）";
                    JScrollPane iconScroll = (JScrollPane) iconGridScroll;
                    assert iconScroll.getPreferredSize().width <= stdW - 32
                            : "网格区块 preferred 宽应 ≤ 页面内容宽（外层页面不出现横向滚动条）, got "
                              + iconScroll.getPreferredSize().width;
                    assert iconScroll.getPreferredSize().height < iconGrid.getPreferredSize().height
                            : "可视高度应小于网格总高（纵向滚动生效）";

                    // ---- ⑤ 菜单（收起态）：AstMenu 竖向收起高度 = (1 概览 + 分类父项) × 40 ----
                    rebuildMenu();
                    all[0] = menuStructure("")[0];
                    all[1] = menuStructure("")[1];
                    assert all[0] >= 5 && all[1] >= MIN_REGISTRY : "全量结构: " + Arrays.toString(all);
                    assert menu.getPreferredSize().height == (1 + all[0]) * 40
                            : "收起态菜单 = 1 概览行 + 分类父项行, got " + menu.getPreferredSize().height
                            + "（期望 " + (1 + all[0]) * 40 + "）";
                    // 展开全部分类（2.0 多开）；动画走完后的展开态高度在阶段 B 断言
                    for (int i = 1; i <= all[0]; i++) menu.setExpanded(i);

                    // ---- ⑥ AstProgressOverlay 真实安装 + 触发移除（需窗口层级）----
                    // remove() 走 200ms 淡出，isInstalled 在淡出收尾才翻 false → 阶段 B 断言
                    AstProgressOverlay.Handle h = AstProgressOverlay.install(centerHost);
                    assert h.isInstalled() : "overlay 应处于安装态";
                    h.remove();
                    overlayRef[0] = h;

                    // ---- ⑦ 根骨架离屏绘制 ----
                    rootRef[0].setSize(1100, 680);
                    rootRef[0].invalidate();
                    rootRef[0].validate();
                    paintOffscreen(rootRef[0]);
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) failSelfCheck(err[0]);

        // 主线程等待：EDT 保持空闲事件循环，AstMenu 展开（220ms）动画得以走完
        try { Thread.sleep(600); } catch (InterruptedException ignore) {}

        // ============ 阶段 B：展开态高度 + 搜索过滤 + 双主题往返 ============
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    // ---- ⑤b 展开态：高度应累计全部子项行 ----
                    // AstMenu 竖向行高：父项/概览行 40px，内联子项行 36px（SUB_ROW_H，见 AstMenu）
                    assert menu.getPreferredSize().height == (1 + all[0]) * 40 + all[1] * 36
                            : "展开态菜单应累计全部子项, got " + menu.getPreferredSize().height
                            + "（期望 " + ((1 + all[0]) * 40 + all[1] * 36) + "）";

                    // ---- ⑥b 进度遮罩淡出（200ms）应已在阶段间完成收尾 ----
                    assert !overlayRef[0].isInstalled()
                            : "remove 后遮罩应已完成移除";

                    // ---- ⑤c 搜索过滤 ----
                    rebuildMenuWith("table");
                    int[] f = menuStructure("table");
                    assert f[0] >= 1 && f[1] >= 1 : "table 过滤应命中: " + Arrays.toString(f);
                    assert menu.getPreferredSize().height == (1 + f[0]) * 40
                            : "过滤后收起态行数, got " + menu.getPreferredSize().height
                            + "（期望 " + (1 + f[0]) * 40 + "）";
                    assert navPositions.size() == 1 + f[1] : "过滤后导航键 = 概览 + 命中组件";
                    rebuildMenuWith("no-such-component-zzz");
                    assert menu.getPreferredSize().height == 40
                            : "无匹配只剩概览一行, got " + menu.getPreferredSize().height;
                    assert navPositions.size() == 1 : "无匹配时只有概览可导航";
                    rebuildMenuWith("");
                    assert navPositions.size() == 1 + totalEntries() : "全量导航键应含概览+全部组件";

                    // ---- ⑤d 搜索归一：混合大小写查询归一后稳定，同一文本不逐 tick 重建 ----
                    rebuildCounter = 0;
                    searchBox.setText("TaBle");
                    pollSearch();
                    assert "table".equals(appliedFilter) : "查询应归一化后入 appliedFilter";
                    assert rebuildCounter == 1 : "归一化变化应恰好重建一次, got " + rebuildCounter;
                    pollSearch();                       // 第二个轮询周期：同一文本
                    assert rebuildCounter == 1 : "混合大小写同一查询不得重复重建（大小写归一回归）, got "
                            + rebuildCounter;
                    searchBox.setText("");
                    pollSearch();
                    assert "".equals(appliedFilter) && rebuildCounter == 2
                            : "清空应恢复全量且恰好再重建一次, appliedFilter=" + appliedFilter
                            + " rebuildCounter=" + rebuildCounter;
                    assert navPositions.size() == 1 + totalEntries() : "清空后导航键应恢复全量";

                    // ---- ⑤e 导航折叠（2026-12-05）：工具条开关 → AstMenu 收起窄条 + 重建重放 ----
                    {
                        navCollapsed = false;
                        applyNavCollapsed();
                        assert menu != null && !menu.isCollapsed() : "⑤e 前置：菜单展开态";
                        int wOpen = menu.getPreferredSize().width;
                        toggleNavCollapsed();
                        assert menu.isCollapsed() : "⑤e 开关后应收起";
                        assert menu.getPreferredSize().width == 64
                                : "⑤e 收起窄条宽应 64, got " + menu.getPreferredSize().width;
                        assert collapseBtn != null
                                && AstMessages.get("demo.menu.expand").equals(collapseBtn.getToolTipText())
                                : "⑤e 开关 tooltip 随态切换";
                        rebuildMenuWith("");      // 重建路径重放折叠态（新实例不带现场）
                        assert menu.isCollapsed() : "⑤e 重建后应重放收起态";
                        assert menu.getPreferredSize().width == 64 : "⑤e 重建后宽应 64";
                        toggleNavCollapsed();
                        assert !menu.isCollapsed() : "⑤e 再切回展开";
                        assert menu.getPreferredSize().width == wOpen
                                : "⑤e 展开应回原宽 " + wOpen + ", got " + menu.getPreferredSize().width;
                        // ⑤g 侧栏槽宽随折叠同步（宽度缺陷回归钉：setAside 钉 pref 宽 ASIDE_W，
                        // 槽不跟随菜单 64px 即「折叠后菜单宽度没变」）
                        assert navScroll != null : "⑤g navScroll 已挂";
                        assert navScroll.getPreferredSize().width == AstContainer.ASIDE_W
                                : "⑤g 展开槽宽应回 ASIDE_W, got " + navScroll.getPreferredSize().width;
                        toggleNavCollapsed();
                        assert navScroll.getPreferredSize().width == 64
                                : "⑤g 收起槽宽应 64, got " + navScroll.getPreferredSize().width;
                        toggleNavCollapsed();
                    }

                    // ---- ⑤f 页头导航历史（AstPageHeader 实用接入）：记录/返回/跳转/关闭/去重/封顶 ----
                    {
                        pageHistory.clear();
                        navigate(HOME_KEY);
                        assert currentPageHeader == null : "⑤f 概览无页头";
                        navigate("AstButton");
                        assert pageHistory.equals(java.util.Arrays.asList("AstButton"))
                                : "⑤f 记录首访, got " + pageHistory;
                        assert currentPageHeader != null
                                && displayNameOf("AstButton").equals(currentPageHeader.getContent())
                                : "⑤f 页头内容 = 当前组件页名";
                        navigate("AstTable");
                        assert pageHistory.equals(java.util.Arrays.asList("AstButton", "AstTable"))
                                : "⑤f 顺序追加, got " + pageHistory;
                        navigate("AstButton");   // 重访 → 去重移末
                        assert pageHistory.equals(java.util.Arrays.asList("AstTable", "AstButton"))
                                : "⑤f 去重移末, got " + pageHistory;
                        // back：当前页退出历史，落新末尾
                        navigateBack();
                        assert "AstTable".equals(currentKey) : "⑤f back 落上一使用页, got " + currentKey;
                        assert pageHistory.equals(java.util.Arrays.asList("AstTable"))
                                : "⑤f back 移除当前页, got " + pageHistory;
                        assert currentPageHeader != null
                                && displayNameOf("AstTable").equals(currentPageHeader.getContent())
                                : "⑤f back 后页头随新页刷新";
                        // 关闭非当前 chip：历史移除、页面不动
                        navigate("AstButton");   // [AstTable, AstButton]
                        closeHistoryEntry("AstTable");
                        assert "AstButton".equals(currentKey) : "⑤f 关闭非当前 chip 页面不动";
                        assert pageHistory.equals(java.util.Arrays.asList("AstButton"))
                                : "⑤f 关闭移除条目, got " + pageHistory;
                        assert currentPageHeader != null : "⑤f 页头仍在";
                        // 关闭当前 chip：等价返回上一页
                        navigate("AstTable");    // [AstButton, AstTable]
                        closeHistoryEntry("AstTable");
                        assert "AstButton".equals(currentKey) : "⑤f 关闭当前 chip = 返回上一页, got " + currentKey;
                        assert pageHistory.equals(java.util.Arrays.asList("AstButton"))
                                : "⑤f 关闭当前后历史, got " + pageHistory;
                        // 封顶：11 个去重键连访 → size==10，最旧被裁
                        pageHistory.clear();
                        String[] seq = {"AstButton", "AstTable", "AstCard", "AstSwitch", "AstTag",
                                "AstTree", "AstTabs", "AstSelect", "AstInput", "AstDialog", "AstMenu"};
                        for (String k : seq) navigate(k);
                        assert pageHistory.size() == HISTORY_CAP
                                : "⑤f 历史封顶 " + HISTORY_CAP + ", got " + pageHistory.size();
                        assert !pageHistory.contains("AstButton") : "⑤f 最旧被裁";
                        assert "AstMenu".equals(pageHistory.get(pageHistory.size() - 1))
                                : "⑤f 最新在末尾";
                        // 历史空 back → 回概览且页头隐藏
                        pageHistory.clear();
                        navigate("AstTag");
                        navigateBack();
                        assert HOME_KEY.equals(currentKey) : "⑤f 历史空 back 回概览, got " + currentKey;
                        assert currentPageHeader == null : "⑤f 概览页头隐藏";
                    }

                    // ---- ⑧ 双主题切换往返（setCurrent 即时生效 + 绘制 + 对比度）----
                    String saved = ThemeManager.getCurrent().getName();
                    for (String tn : THEME_NAMES) {
                        ThemeManager.setCurrent(tn);            // 不抛异常即通过（要求 5）
                        assert tn.equals(ThemeManager.getCurrent().getName())
                                : "主题应即时切换到 " + tn;
                        rootRef[0].invalidate();
                        rootRef[0].validate();
                        paintOffscreen(rootRef[0]);
                        ElementTheme.assertContrast(ThemeManager.getCurrent().getTextRegular(),
                                ThemeManager.getCurrent().getFillBlank(),
                                tn + " 正文/底色");
                        // 图标方块网格：中文名（textRegular on 页面底色）与图标墨（textRegular on 方块浅底）
                        ElementTheme.assertContrast(ThemeManager.getCurrent().getTextRegular(),
                                ThemeManager.getCurrent().getFillBlank(),
                                tn + " 图标格中文名/页面底色");
                        ElementTheme.assertContrast(ThemeManager.getCurrent().getTextRegular(),
                                ThemeManager.getCurrent().getFillLight(),
                                tn + " 图标墨/方块浅底");
                    }
                    ThemeManager.setCurrent(saved);
                    assert saved.equals(ThemeManager.getCurrent().getName()) : "主题现场应恢复";

                    frame.dispose();
                    frame = null;
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) failSelfCheck(err[0]);
        System.out.println("ComponentShowcase self-check OK — registry entries=" + totalEntries()
                + ", components covered=" + EXPECTED_COMPONENTS.length + "/" + EXPECTED_COMPONENTS.length
                + " (min required " + MIN_REGISTRY + "), categories=" + ShowcaseRegistry.categoryCount()
                + "；smoke：共 " + smokeBuilt[0] + " 项示例面板全部构建成功");
        System.exit(0);
    }

    /** 自检失败收尾：无条件退出（EDT 非 daemon，普通抛出可能挂住进程）。 */
    private static void failSelfCheck(Throwable cause) {
        cause.printStackTrace();
        System.err.println("ComponentShowcase self-check FAILED");
        Runtime.getRuntime().halt(1);
    }
}
