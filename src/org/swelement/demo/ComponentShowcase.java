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
import org.swelement.ui.AstListPage;
import org.swelement.ui.AstLoading;
import org.swelement.ui.AstMenu;
import org.swelement.ui.AstMessage;
import org.swelement.ui.AstMessageBox;
import org.swelement.ui.AstNotification;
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
 * <p>注册表驱动（存储外移至 {@link ShowcaseRegistry}）：{@code LinkedHashMap<分类, List<ExampleEntry>>}，
 * {@link ShowcaseRegistry.ExampleEntry} = {英文类名（导航键）, 中文显示名, 关键词, Supplier&lt;JComponent&gt; 示例工厂
 * [, String codeSample 示例代码片段（试点组件）]}。
 * 菜单/概览网格/详情页标题显示中文组件名（按钮、输入框、级联选择器……）。
 * 覆盖 ui 包全部 96 个公开组件（76 widget + 20 图表，图表页恢复自退役 AstChartDemo——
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
     *       断言注册表条目数 ≥ {@link #MIN_REGISTRY}(86) 且 ≥ 覆盖清单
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

    /** 注册表条目数下限（验收硬指标：≥ ui 包公开组件数）。 */
    static final int MIN_REGISTRY = 98;

    /** 覆盖核对清单：ui 包全部公开组件（96 项 = 76 widget + 20 图表）。 */
    static final String[] EXPECTED_COMPONENTS = { "AstStatistic",
            // 基础组件
            "AstButton", "AstIcon", "AstStyledLabel", "AstTag", "AstDivider", "AstCard",
            "AstAvatar", "AstAvatarGroup", "AstBadge", "AstContainer",
            // 输入组件
            "AstInput", "AstSearchInput", "AstTextArea", "AstFloatField", "AstInputNumber", "AstSelect",
            "AstAutoComplete", "AstCheckbox", "AstRadio", "AstTriStateCheckBox", "AstSwitch",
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
            "AstBarcode", "AstQrCode",
            // 其他（批三十二：水印 / 批三十九：新手引导）
            "AstWatermark", "AstTour",
            // 反馈
            "AstAlert", "AstMessage", "AstResult", "AstNotification", "AstMessageBox", "AstDialog",
            "AstDrawer", "AstLoading", "AstSkeleton", "AstProgressOverlay", "AstPopconfirm", "AstPopover", "AstTooltip",
            "AstRichTooltip",
            // 反馈（MES 扩展批：报警面板）
            "AstAlarmPanel",
            // 导航
            "AstMenu", "AstTabs", "AstBreadcrumb", "AstAnchor", "AstAffix", "AstPagination", "AstDropdown",
            "AstSplitButton", "AstSteps", "AstSegmented",
            // 导航（MES 扩展批：右键菜单 / 向导）
            "AstContextMenu", "AstWizard",
            // 其他
            "AstEmpty", "AstCloseButton", "AstFloatButton", "AstBacktop",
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
    // - AstTableColumn / AstTableModel：表格列/模型支撑类，已由 demoTable 随
    //   AstTable 真实实例化（包私有 AstTableCore / AstTableBridgeModel 同随）；
    // - FormValueProvider / FormInvalidMarker：接口，非组件。

    /** 分类名（顺序即菜单顺序；「聚合组件」= 组合层 composite 包场景件；
     *  「布局」为布局体系 P1/P2 实景页，非单组件 ExampleEntry）。 */
    private static final String CAT_BASIC = "demo.category.basic";
    private static final String CAT_INPUT = "demo.category.input";
    private static final String CAT_DATA = "demo.category.data";
    private static final String CAT_CHART = "demo.category.chart";
    private static final String CAT_FEEDBACK = "demo.category.feedback";
    private static final String CAT_NAV = "demo.category.nav";
    private static final String CAT_OTHER = "demo.category.other";
    private static final String CAT_COMPOSITE = "demo.category.composite";
    private static final String CAT_LAYOUT = "demo.category.layout";

    /**
     * 注册表存储已外移 {@link ShowcaseRegistry}（agent-ready P1 Task 5）：
     * 本类仅保留薄委托/别名——全部 {@code reg(...)} 调用点零改动，
     * 访问器（allEntries/findEntry）语义与抽取前一致。
     */

    /** 注册一条 ExampleEntry（name = 类名导航键；displayName = 菜单/概览显示的中文名）。 */
    private static void reg(String category, String name, String displayName, String keywords, Supplier<JComponent> factory) {
        ShowcaseRegistry.reg(category, name, displayName, keywords, factory);
    }

    /** 注册一条带示例代码片段的 ExampleEntry（试点组件，T3）。 */
    private static void reg(String category, String name, String displayName, String keywords,
                            Supplier<JComponent> factory, String codeSample) {
        ShowcaseRegistry.reg(category, name, displayName, keywords, factory, codeSample);
    }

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
        // 无对应语言包的 locale 经四级取值链回落基础包 zh-CN）
        AstMessages.setLocale(java.util.Locale.getDefault());
        buildRegistry();
    }

    /** 展示矩阵试点组件（demo 收敛 T2/T3）：尺寸档位/主题对照分区 + codeSample 覆盖清单。 */
    static final String[] PILOT_COMPONENTS = {
            "AstButton", "AstInput", "AstSelect", "AstDatePicker",
            "AstDialog", "AstTable", "AstPagination", "AstForm",
    };

    // ==================== 示例代码片段（T3，与页面内容一致；SampleCodeCheck 校验签名不漂移） ====================

    private static final String CODE_SAMPLE_BUTTON =
            "AstButton ok = new AstButton(\"确定\", AstButton.Type.PRIMARY, false);\n" +
            "AstButton plain = new AstButton(\"朴素\", AstButton.Type.PRIMARY, true);   // plain 朴素\n" +
            "AstButton text = new AstButton(\"文本按钮\");\n" +
            "text.setTextStyle(true);                 // 文本按钮（无边框）\n" +
            "ok.setSize(SizeTier.LARGE);              // 档位 LARGE/DEFAULT/SMALL（高 40/32/28）\n" +
            "ok.setRound(true);                       // 圆角\n" +
            "ok.setLoading(true);                     // 加载中\n" +
            "text.setEnabled(false);                  // 禁用\n" +
            "text.addActionListener(new java.awt.event.ActionListener() {\n" +
            "    public void actionPerformed(java.awt.event.ActionEvent e) { /* 点击回调 */ }\n" +
            "});";

    private static final String CODE_SAMPLE_INPUT =
            "AstInput input = new AstInput(\"请输入内容\");              // 占位提示\n" +
            "AstInput pwd = new AstInput(\"请输入密码\", AstInput.Mode.PASSWORD);\n" +
            "input.setColumns(16);                    // 建议列宽\n" +
            "input.setPrefixIcon(AstIcon.SEARCH);     // 前缀图标\n" +
            "input.setSize(SizeTier.SMALL);           // 档位 LARGE/DEFAULT/SMALL\n" +
            "pwd.setEnabled(false);                   // 禁用\n" +
            "input.setFormValue(\"element\");          // 表单口径写入（等价 setText）\n" +
            "pwd.setInvalid(true);                    // 校验失败态（红框提示）\n" +
            "String v = input.getText();              // 取值";

    private static final String CODE_SAMPLE_SELECT =
            "AstSelect single = new AstSelect(new String[]{\"北京\", \"上海\", \"广州\", \"深圳\"});\n" +
            "single.setSelectedValue(\"上海\");         // 按值选中\n" +
            "AstSelect multi = new AstSelect(true, true);   // 多选 + 可过滤\n" +
            "multi.addOption(new AstSelect.Option(\"Java\", \"java\"));\n" +
            "multi.addOption(new AstSelect.Option(\"Groovy\", \"groovy\", null, true));  // 第 4 参 = 禁用项\n" +
            "multi.addOption(new AstSelect.Option(\"后端\", \"backend\", \"研发\", false));  // 第 3 参 = 分组名\n" +
            "single.setSize(SizeTier.DEFAULT);        // 档位 LARGE/DEFAULT/SMALL\n" +
            "single.setEnabled(false);                // 禁用\n" +
            "single.clearSelection();                 // 清空选中\n" +
            "Object v = single.getSelectedValue();    // 读取选中值";

    private static final String CODE_SAMPLE_DATE_PICKER =
            "AstDatePicker dp = new AstDatePicker();          // 默认今天\n" +
            "dp.setSize(SizeTier.SMALL);              // 档位 LARGE/DEFAULT/SMALL\n" +
            "AstDatePicker withValue = new AstDatePicker(LocalDate.now().plusDays(7)); // sample: skip（LocalDate 非组件 API）\n" +
            "dp.setEnabled(false);                    // 禁用\n" +
            "dp.setDateRange(LocalDate.now(), LocalDate.now().plusDays(30)); // sample: skip（同上）\n" +
            "dp.setDateChangeListener(new java.util.function.Consumer<LocalDate>() {\n" +
            "    public void accept(LocalDate d) { /* 选中日期回调 */ }\n" +
            "});";

    private static final String CODE_SAMPLE_DIALOG =
            "// owner: 宿主 Window（如 JFrame）；body 可为任意 JComponent\n" +
            "AstDialog.show(owner, \"自定义对话框\", new AstTextArea(\"备注内容…\", 3, 22),\n" +
            "        new AstDialog.ResultCallback() {\n" +
            "            public void onResult(int resultCode) {\n" +
            "                boolean ok = resultCode == AstDialog.RESULT_OK;   // 1=OK 2=CANCEL\n" +
            "            }\n" +
            "});\n" +
            "\n" +
            "// 自定义按钮文案（okText / cancelText 重载）\n" +
            "AstDialog.show(owner, \"删除确认\", \"删 除\", \"取 消\",\n" +
            "        new AstTextArea(\"该操作不可恢复\", 2, 22),\n" +
            "        new AstDialog.ResultCallback() {\n" +
            "            public void onResult(int resultCode) { /* 同一回调协议 */ }\n" +
            "});";

    private static final String CODE_SAMPLE_TABLE =
            "AstTable table = new AstTable(new AstTableColumn[]{\n" +
            "        new AstTableColumn(\"姓名\", 110),\n" +
            "        new AstTableColumn(\"工号\", 90, AstTable.Align.CENTER),\n" +
            "        new AstTableColumn(\"部门\", 150),\n" +
            "});\n" +
            "table.addRow(\"员工一\", 1001, \"平台研发\", \"2023-01-15\");   // 逐行追加\n" +
            "table.addRow(\"员工二\", 1002, \"业务中台\", \"2023-03-20\");\n" +
            "table.setSelectedRow(0);                 // 选中首行\n" +
            "int row = table.getSelectedRow();        // 读取选中行（数据视图口径）\n" +
            "table.setSize(SizeTier.DEFAULT);         // 档位 LARGE/DEFAULT/SMALL";

    private static final String CODE_SAMPLE_PAGINATION =
            "AstPagination pg = new AstPagination(200, 10, 3);   // 总条数 / 每页条数 / 当前页\n" +
            "pg.setSize(SizeTier.SMALL);              // 档位 LARGE/DEFAULT/SMALL\n" +
            "pg.setTotal(500);                        // 数据总量变化（重算总页数）\n" +
            "pg.setPageSize(20);                      // 每页条数变化\n" +
            "pg.addPageChangeListener(new java.util.function.IntConsumer() {\n" +
            "    public void accept(int page) { /* 翻页回调，page 为新页码 */ }\n" +
            "});\n" +
            "int size = pg.getPageSize();             // 读取当前每页条数";

    private static final String CODE_SAMPLE_FORM =
            "AstForm form = new AstForm();\n" +
            "AstInput user = new AstInput(\"请输入用户名\");\n" +
            "AstInput mail = new AstInput(\"请输入邮箱\");\n" +
            "form.addField(\"用户名\", user, new AstForm.RequiredRule(), new AstForm.MinLengthRule(3));\n" +
            "form.addField(\"邮箱\", mail, new AstForm.RequiredRule(), new AstForm.EmailRule());\n" +
            "boolean pass = form.validateForm();      // 整体校验\n" +
            "java.util.Map<String, String> errs = form.getErrors();   // 失败明细\n" +
            "form.setSize(SizeTier.DEFAULT);";

    // ---- 图表样本（暗色图表批 T3）：org.swelement.chart 数据类用 FQN（探针未 import 该包），
    //      非 Ast* 类型的方法调用行加 // sample: skip 豁免名称级校验（编译级仍全文真实编译）。----

    private static final String CODE_SAMPLE_BAR =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"一\", \"二\", \"三\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"A\", 10d, 30d, 20d));          // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"B\", 15d, 10d, 25d));          // sample: skip\n" +
            "AstBarChart bar = new AstBarChart(d);\n" +
            "bar.setTitle(\"月度收支\");                // 标题（AstChart 基类）\n" +
            "bar.setAxisNames(\"月份\", \"金额（元）\");    // 轴名称（null = 该轴不显示）\n" +
            "bar.setStacked(true);                    // 堆叠柱（false = 分组）\n" +
            "bar.setLegendVisible(true);              // 图例开关\n" +
            "bar.setPreferredSize(new Dimension(620, 340));   // 页面大展示位尺寸";

    private static final String CODE_SAMPLE_LINE =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"1月\", \"2月\", \"3月\", \"4月\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"北京\", 82d, 78d, 90d, 86d));  // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"上海\", 70d, 74d, 68d, 82d));  // sample: skip\n" +
            "AstLineChart line = new AstLineChart(d);\n" +
            "line.setTitle(\"季度趋势\");\n" +
            "line.setAxisNames(\"月份\", \"销量（吨）\");   // 轴名称（null = 该轴不显示）\n" +
            "line.setSmooth(true);                    // 平滑曲线\n" +
            "line.setArea(true);                      // 面积填充\n" +
            "line.setLegendVertical(true);            // 图例竖排\n" +
            "line.isLegendVisible();                  // 读取图例可见性";

    private static final String CODE_SAMPLE_PIE =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"甲\", \"乙\", \"丙\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"V\", 40d, 30d, 30d));          // sample: skip\n" +
            "AstPieChart pie = new AstPieChart(d);\n" +
            "pie.setTitle(\"流量来源\");\n" +
            "pie.setDonut(true);                      // 环形图（setDonutRatio 调内径占比）\n" +
            "pie.setLabelEnabled(true);               // 引导线标签\n" +
            "pie.setLabelLineLength(14);              // 引导线长度\n" +
            "pie.setLegendVertical(true);             // 图例竖排\n" +
            "pie.isDonut();                           // 读取环形态";

    private static final String CODE_SAMPLE_SCATTER =
            "org.swelement.chart.XYChartData d = new org.swelement.chart.XYChartData();  // sample: skip\n" +
            "d.addXYSeries(new org.swelement.chart.XYSeries(\"A\",   // sample: skip\n" +
            "        new double[]{10, 20}, new double[]{25, 40}));   // 每点 = {x, y}   // sample: skip\n" +
            "AstScatterChart scatter = new AstScatterChart(d);\n" +
            "scatter.setBubbleEnabled(true);          // 气泡模式（{x, y, size} 三维点）\n" +
            "scatter.setAxisNames(\"广告投入\", \"销量\");   // 轴名称（AstChart 基类）\n" +
            "scatter.setBrushEnabled(true);           // 框选刷选（与 dataZoom 并存，V5）\n" +
            "scatter.addBrushListener(new AstChart.BrushListener() {\n" +
            "    public void brushSelected(java.util.List<Integer> idx, java.util.List<double[]> pts) { }\n" +
            "    public void brushCleared() { }\n" +
            "});";

    private static final String CODE_SAMPLE_RADAR =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"产品\", \"价格\", \"服务\", \"速度\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"A\", 90d, 75d, 85d, 80d));     // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"B\", 78d, 88d, 70d, 92d));     // sample: skip\n" +
            "AstRadarChart radar = new AstRadarChart(d);\n" +
            "radar.setTitle(\"能力雷达\");\n" +
            "radar.setMax(100);                       // 固定最大值（缺省按系列值自适应）\n" +
            "radar.setLegendVisible(true);\n" +
            "radar.getChartData();                    // 读取数据";

    private static final String CODE_SAMPLE_BOX =
            "org.swelement.chart.BoxPlotData d = new org.swelement.chart.BoxPlotData();  // sample: skip\n" +
            "d.add(\"甲组\", 60, 70, 78, 85, 95);      // min / q1 / median / q3 / max   // sample: skip\n" +
            "d.addOutlier(\"甲组\", 52);                // 异常点：须线之外画空心圆   // sample: skip\n" +
            "d.addOutlier(\"甲组\", 102);               // sample: skip\n" +
            "d.add(\"乙组\", 55, 65, 72, 80, 88);      // sample: skip\n" +
            "d.addOutlier(\"乙组\", 45);                // sample: skip\n" +
            "AstBoxPlotChart box = new AstBoxPlotChart(d);\n" +
            "box.setTitle(\"三组评分分布\");\n" +
            "box.setLegendVisible(true);              // 图例开关（AstChart 基类）";

    private static final String CODE_SAMPLE_CANDLE =
            "org.swelement.chart.CandleData d = new org.swelement.chart.CandleData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"1日\", \"2日\", \"3日\"));   // sample: skip\n" +
            "d.addAll(java.util.Arrays.asList(   // sample: skip\n" +
            "        new org.swelement.chart.Candle(100, 104, 98, 103),   // open / high / low / close   // sample: skip\n" +
            "        new org.swelement.chart.Candle(103, 105, 101, 102)));  // sample: skip\n" +
            "AstCandlestickChart candle = new AstCandlestickChart(d);\n" +
            "candle.setTitle(\"近 12 日 K 线\");\n" +
            "candle.setZoomEnabled(true);             // dataZoom 缩放滑块\n" +
            "candle.setColorMode(org.swelement.chart.ColorMode.INTERNATIONAL);   // INTERNATIONAL / CHINA   // sample: skip\n" +
            "candle.getColorMode();                   // 读取当前涨跌配色";

    private static final String CODE_SAMPLE_WATERFALL =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"薪资\", \"副业\", \"房租\", \"日用\", \"结余\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"收支\", 120d, 80d, -40d, 60d, 220d));  // sample: skip\n" +
            "AstWaterfallChart wf = new AstWaterfallChart(d);\n" +
            "wf.setTitle(\"月度收支增量\");\n" +
            "wf.setTotalItem(4);                      // 末项标记为合计柱\n" +
            "wf.setColorMode(org.swelement.chart.ColorMode.CHINA);   // 涨跌配色   // sample: skip\n" +
            "int total = wf.getTotalItem();           // 读取合计柱下标";

    private static final String CODE_SAMPLE_FUNNEL =
            "org.swelement.chart.ChartData d = new org.swelement.chart.ChartData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"访问\", \"咨询\", \"成交\"));   // sample: skip\n" +
            "d.addSeries(new org.swelement.chart.Series(\"转化\", 100d, 60d, 30d));      // sample: skip\n" +
            "AstFunnel funnel = new AstFunnel(d);\n" +
            "funnel.setData(d);                       // 整体替换数据\n" +
            "funnel.getChartData();                   // 读取当前数据\n" +
            "funnel.setPreferredSize(new Dimension(620, 340));\n" +
            "funnel.setOpaque(false);                 // 透明底融入页面";

    private static final String CODE_SAMPLE_GAUGE =
            "AstGauge gauge = new AstGauge(72, 0, 100);   // 当前值 / min / max\n" +
            "gauge.setLabel(\"完成率\");                // 中心标签\n" +
            "gauge.setValue(88);                      // 更新数值（动画过渡到目标值）\n" +
            "gauge.setThresholds(60, 85);             // warn / danger 阈值（分段变色）\n" +
            "gauge.setColor(new Color(0x409EFF));     // 单色覆盖（null 恢复阈值配色）\n" +
            "double v = gauge.getValue();             // 读取当前值\n" +
            "double max = gauge.getMax();             // 读取量程上限\n" +
            "gauge.setPreferredSize(new Dimension(240, 200));";

    private static final String CODE_SAMPLE_HEATMAP =
            "org.swelement.chart.HeatmapData d = new org.swelement.chart.HeatmapData(   // sample: skip\n" +
            "        java.util.Arrays.asList(\"一\", \"二\", \"三\"),   // sample: skip\n" +
            "        java.util.Arrays.asList(\"A\", \"B\", \"C\", \"D\"),   // sample: skip\n" +
            "        new double[][]{{5d, 12d, 8d, 3d}, {9d, Double.NaN, 14d, 6d}, {2d, 7d, 11d, 16d}});   // NaN = 空格   // sample: skip\n" +
            "org.swelement.chart.LinearColorScale linear =\n" +
            "        org.swelement.chart.LinearColorScale.blueGreenRed();   // 线性预设色标   // sample: skip\n" +
            "AstHeatmap heat = new AstHeatmap(d, linear);\n" +
            "heat.setShowHeaders(true);               // 行 / 列表头\n" +
            "heat.setColorScale(new org.swelement.chart.LogColorScale(   // V6：对数色标热切换\n" +
            "        new Color(0x409EFF), new Color(0xF56C6C)));   // sample: skip\n" +
            "heat.getColorScale();                    // 读取当前色标";

    private static final String CODE_SAMPLE_CALENDAR =
            "org.swelement.chart.CalendarHeatmapData d =\n" +
            "        new org.swelement.chart.CalendarHeatmapData();   // sample: skip\n" +
            "d.put(LocalDate.now(), 2d);              // 单日数值   // sample: skip\n" +
            "d.put(LocalDate.now().minusDays(1), 5.5d);   // sample: skip\n" +
            "org.swelement.chart.LinearColorScale scale =\n" +
            "        org.swelement.chart.LinearColorScale.blueGreenRed();   // sample: skip\n" +
            "AstCalendarHeatmap cal = new AstCalendarHeatmap(d, scale);\n" +
            "cal.setLegendEnabled(true);              // 底部数值图例\n" +
            "cal.setColorScale(new org.swelement.chart.LogColorScale(   // V6：对数色标热切换\n" +
            "        new Color(0x409EFF), new Color(0xF56C6C)));   // sample: skip\n" +
            "cal.getColorScale();                     // 读取当前色标";

    private static final String CODE_SAMPLE_SANKEY =
            "org.swelement.chart.SankeyData d = new org.swelement.chart.SankeyData();  // sample: skip\n" +
            "d.addNode(\"火电\");                      // sample: skip\n" +
            "d.addNode(\"水电\");                      // sample: skip\n" +
            "d.addNode(\"电网\");                      // sample: skip\n" +
            "d.addNode(\"工业\");                      // sample: skip\n" +
            "d.addLink(\"火电\", \"电网\", 60);          // src / dst / value   // sample: skip\n" +
            "d.addLink(\"水电\", \"电网\", 40);          // sample: skip\n" +
            "d.addLink(\"电网\", \"工业\", 55);          // sample: skip\n" +
            "AstSankey sankey = new AstSankey(d);\n" +
            "sankey.setSankeyData(d);                 // 亦可整体替换数据\n" +
            "sankey.setPreferredSize(new Dimension(620, 360));";

    private static final String CODE_SAMPLE_TREEMAP =
            "org.swelement.chart.TreemapNode tree = org.swelement.chart.TreemapNode.group(\"全渠道\",   // sample: skip\n" +
            "        java.util.Arrays.asList(   // sample: skip\n" +
            "                org.swelement.chart.TreemapNode.group(\"华东\", java.util.Arrays.asList(   // sample: skip\n" +
            "                        org.swelement.chart.TreemapNode.leaf(\"上海\", 60),   // sample: skip\n" +
            "                        org.swelement.chart.TreemapNode.leaf(\"苏州\", 25))),   // sample: skip\n" +
            "                org.swelement.chart.TreemapNode.leaf(\"华南\", 30)));   // sample: skip\n" +
            "AstTreemap treemap = new AstTreemap(tree);\n" +
            "treemap.drillDown(0);                    // 按路径下钻到子树\n" +
            "treemap.drillUp();                       // 返回上一级\n" +
            "treemap.setPreferredSize(new Dimension(620, 360));";

    private static final String CODE_SAMPLE_SPARKLINE =
            "AstSparkline spark = new AstSparkline(5, 8, 6, 11, 9, 14, 12, 17);   // varargs 数值\n" +
            "spark.setType(AstSparkline.SparklineType.LINE);   // LINE 折线 / BAR 柱\n" +
            "spark.setColor(new Color(0x409EFF));     // 描线颜色\n" +
            "spark.setValues(new double[]{3, 5, 4, 8, 7, 10, 12, 11});   // 整体替换数据\n" +
            "double[] vals = spark.getValues();       // 读取数据（防御性副本）\n" +
            "spark.getType();                         // 读取当前形态\n" +
            "spark.setPreferredSize(new Dimension(160, 32));\n" +
            "spark.setOpaque(false);                  // 透明底（嵌入表格 / 指标卡）";
    private static final String CODE_SAMPLE_STATISTIC =
            "AstStatistic users = new AstStatistic(\"活跃用户\", 12864);\n" +            "users.setDelta(12.5);                      // 增长率（正负自动着色）\n" +            "users.setValue(15320);                     // 更新数值\n" +            "users.setLabel(\"日活\");                   // 更新标签\n" +            "users.setFormat(java.text.NumberFormat.getNumberInstance()); // 数值格式   // sample: skip";

    /**
     * 构建全量注册表（94 条 = ui 包 84 个公开组件 Entry（65 widget + 19 图表）+ 聚合组件批
     * 9 页 + 「布局体系」实景 1 页；displayName = 菜单/概览显示中文名）。
     * 图表 15 条为暗色图表批 T3 自退役 AstChartDemo（d582830）
     * 恢复改写：每图一页，页内保留原对数色标开关（热力/日历热力）与「导出 PNG」按钮（全图）；
     * MES 扩展批新增控制图/帕累托/晶圆图/甘特 4 条与折线/柱状/散点页的双轴·实时开关，
     * 另补描述列表/上传/右键菜单/扫码框/动态表单/向导/报警面板/列表页 8 条。
     */
    private static void buildRegistry() {
        ShowcaseRegistry.clear();   // 幂等清场：selfCheck 锁 zh 后重建（防条目翻倍）
        // ---------- 基础组件 ----------
        reg(CAT_BASIC, "AstButton", AstMessages.get("demo.component.button"), AstMessages.get("demo.keywords.button"),
                new Supplier<JComponent>() { public JComponent get() { return demoButton(); } }, CODE_SAMPLE_BUTTON);
        reg(CAT_BASIC, "AstIcon", AstMessages.get("demo.component.icon"), AstMessages.get("demo.keywords.icon"),
                new Supplier<JComponent>() { public JComponent get() { return demoIcon(); } });
        reg(CAT_BASIC, "AstStyledLabel", AstMessages.get("demo.component.styled-label"), AstMessages.get("demo.keywords.styled-label"),
                new Supplier<JComponent>() { public JComponent get() { return demoStyledLabel(); } });
        reg(CAT_BASIC, "AstTag", AstMessages.get("demo.component.tag"), AstMessages.get("demo.keywords.tag"),
                new Supplier<JComponent>() { public JComponent get() { return demoTag(); } });
        reg(CAT_BASIC, "AstDivider", AstMessages.get("demo.component.divider"), AstMessages.get("demo.keywords.divider"),
                new Supplier<JComponent>() { public JComponent get() { return demoDivider(); } });
        reg(CAT_BASIC, "AstCard", AstMessages.get("demo.component.card"), AstMessages.get("demo.keywords.card"),
                new Supplier<JComponent>() { public JComponent get() { return demoCard(); } });
        reg(CAT_BASIC, "AstAvatar", AstMessages.get("demo.component.avatar"), AstMessages.get("demo.keywords.avatar"),
                new Supplier<JComponent>() { public JComponent get() { return demoAvatar(); } });
                // 批五十二：头像组（AntD AvatarGroup 对齐）
        reg(CAT_BASIC, "AstAvatarGroup", AstMessages.get("demo.component.avatar-group"), AstMessages.get("demo.keywords.avatar-group"),
                new Supplier<JComponent>() { public JComponent get() { return demoAvatarGroup(); } });
        reg(CAT_BASIC, "AstBadge", AstMessages.get("demo.component.badge"), AstMessages.get("demo.keywords.badge"),
                new Supplier<JComponent>() { public JComponent get() { return demoBadge(); } });
        reg(CAT_BASIC, "AstContainer", AstMessages.get("demo.component.container"), AstMessages.get("demo.keywords.container"),
                new Supplier<JComponent>() { public JComponent get() { return demoContainer(); } });

        // ---------- 输入组件 ----------
        reg(CAT_INPUT, "AstInput", AstMessages.get("demo.component.input"), AstMessages.get("demo.keywords.input"),
                new Supplier<JComponent>() { public JComponent get() { return demoInput(); } }, CODE_SAMPLE_INPUT);
        reg(CAT_INPUT, "AstSearchInput", AstMessages.get("demo.component.search-input"), AstMessages.get("demo.keywords.search-input"),
                new Supplier<JComponent>() { public JComponent get() { return demoSearchInput(); } });
        reg(CAT_INPUT, "AstTextArea", AstMessages.get("demo.component.textarea"), AstMessages.get("demo.keywords.textarea"),
                new Supplier<JComponent>() { public JComponent get() { return demoTextArea(); } });
        reg(CAT_INPUT, "AstFloatField", AstMessages.get("demo.component.float-field"), AstMessages.get("demo.keywords.float-field"),
                new Supplier<JComponent>() { public JComponent get() { return demoFloatField(); } });
        reg(CAT_INPUT, "AstInputNumber", AstMessages.get("demo.component.input-number"), AstMessages.get("demo.keywords.input-number"),
                new Supplier<JComponent>() { public JComponent get() { return demoInputNumber(); } });
        reg(CAT_INPUT, "AstSelect", AstMessages.get("demo.component.select"), AstMessages.get("demo.keywords.select"),
                new Supplier<JComponent>() { public JComponent get() { return demoSelect(); } }, CODE_SAMPLE_SELECT);
        reg(CAT_INPUT, "AstAutoComplete", AstMessages.get("demo.component.autocomplete"), AstMessages.get("demo.keywords.autocomplete"),
                new Supplier<JComponent>() { public JComponent get() { return demoAutoComplete(); } });
        reg(CAT_INPUT, "AstCheckbox", AstMessages.get("demo.component.checkbox"), AstMessages.get("demo.keywords.checkbox"),
                new Supplier<JComponent>() { public JComponent get() { return demoCheckbox(); } });
        reg(CAT_INPUT, "AstRadio", AstMessages.get("demo.component.radio"), AstMessages.get("demo.keywords.radio"),
                new Supplier<JComponent>() { public JComponent get() { return demoRadio(); } });
        reg(CAT_INPUT, "AstTriStateCheckBox", AstMessages.get("demo.component.tri-state"), AstMessages.get("demo.keywords.tri-state"),
                new Supplier<JComponent>() { public JComponent get() { return demoTriStateCheckBox(); } });
        reg(CAT_INPUT, "AstSwitch", AstMessages.get("demo.component.switch"), AstMessages.get("demo.keywords.switch"),
                new Supplier<JComponent>() { public JComponent get() { return demoSwitch(); } });
        reg(CAT_INPUT, "AstSlider", AstMessages.get("demo.component.slider"), AstMessages.get("demo.keywords.slider"),
                new Supplier<JComponent>() { public JComponent get() { return demoSlider(); } });
        reg(CAT_INPUT, "AstRate", AstMessages.get("demo.component.rate"), AstMessages.get("demo.keywords.rate"),
                new Supplier<JComponent>() { public JComponent get() { return demoRate(); } });
        reg(CAT_INPUT, "AstDatePicker", AstMessages.get("demo.component.date-picker"), AstMessages.get("demo.keywords.date-picker"),
                new Supplier<JComponent>() { public JComponent get() { return demoDatePicker(); } }, CODE_SAMPLE_DATE_PICKER);
        reg(CAT_INPUT, "AstTimePicker", AstMessages.get("demo.component.time-picker"), AstMessages.get("demo.keywords.time-picker"),
                new Supplier<JComponent>() { public JComponent get() { return demoTimePicker(); } });
        reg(CAT_INPUT, "AstCalendar", AstMessages.get("demo.component.calendar"), AstMessages.get("demo.keywords.calendar"),
                new Supplier<JComponent>() { public JComponent get() { return demoCalendar(); } });
        reg(CAT_INPUT, "AstCascader", AstMessages.get("demo.component.cascader"), AstMessages.get("demo.keywords.cascader"),
                new Supplier<JComponent>() { public JComponent get() { return demoCascader(); } });
        // 层级选择件二：树形选择（下拉弹层内嵌 AstTree，路径单选 + filterable 实时过滤）
        reg(CAT_INPUT, "AstTreeSelect", AstMessages.get("demo.component.tree-select"), AstMessages.get("demo.keywords.tree-select"),
                new Supplier<JComponent>() { public JComponent get() { return demoTreeSelect(); } });
        reg(CAT_INPUT, "AstTransfer", AstMessages.get("demo.component.transfer"), AstMessages.get("demo.keywords.transfer"),
                new Supplier<JComponent>() { public JComponent get() { return demoTransfer(); } });
        reg(CAT_INPUT, "AstForm", AstMessages.get("demo.component.form"), AstMessages.get("demo.keywords.form"),
                new Supplier<JComponent>() { public JComponent get() { return demoForm(); } }, CODE_SAMPLE_FORM);
        // 输入组件 MES 扩展批：扫码输入框（回车提交）/ 动态表单（schema 驱动，AstForm 子类）
        reg(CAT_INPUT, "AstScanField", AstMessages.get("demo.component.scan-field"), AstMessages.get("demo.keywords.scan-field"),
                new Supplier<JComponent>() { public JComponent get() { return demoScanField(); } });
        reg(CAT_INPUT, "AstDynamicForm", AstMessages.get("demo.component.dynamic-form"), AstMessages.get("demo.keywords.dynamic-form"),
                new Supplier<JComponent>() { public JComponent get() { return demoDynamicForm(); } });

        // ---------- 数据展示 ----------
        reg(CAT_DATA, "AstTable", AstMessages.get("demo.component.table"), AstMessages.get("demo.keywords.table"),
                new Supplier<JComponent>() { public JComponent get() { return demoTable(); } }, CODE_SAMPLE_TABLE);
        reg(CAT_DATA, "AstCollapse", AstMessages.get("demo.component.collapse"), AstMessages.get("demo.keywords.collapse"),
                new Supplier<JComponent>() { public JComponent get() { return demoCollapse(); } });
        reg(CAT_DATA, "AstCarousel", AstMessages.get("demo.component.carousel"), AstMessages.get("demo.keywords.carousel"),
                new Supplier<JComponent>() { public JComponent get() { return demoCarousel(); } });
        reg(CAT_DATA, "AstTimeline", AstMessages.get("demo.component.timeline"), AstMessages.get("demo.keywords.timeline"),
                new Supplier<JComponent>() { public JComponent get() { return demoTimeline(); } });
        reg(CAT_DATA, "AstTree", AstMessages.get("demo.component.tree"), AstMessages.get("demo.keywords.tree"),
                new Supplier<JComponent>() { public JComponent get() { return demoTree(); } });
        reg(CAT_DATA, "AstProgress", AstMessages.get("demo.component.progress"), AstMessages.get("demo.keywords.progress"),
                new Supplier<JComponent>() { public JComponent get() { return demoProgress(); } });
        reg(CAT_DATA, "AstCircularProgress", AstMessages.get("demo.component.circular-progress"), AstMessages.get("demo.keywords.circular-progress"),
                new Supplier<JComponent>() { public JComponent get() { return demoCircularProgress(); } });
        // 数据展示 MES 扩展批：描述列表 / 附件上传 / 列表页模板（工单列表页实景）
        reg(CAT_DATA, "AstDescriptions", AstMessages.get("demo.component.descriptions"), AstMessages.get("demo.keywords.descriptions"),
                new Supplier<JComponent>() { public JComponent get() { return demoDescriptions(); } });
        reg(CAT_DATA, "AstUpload", AstMessages.get("demo.component.upload"), AstMessages.get("demo.keywords.upload"),
                new Supplier<JComponent>() { public JComponent get() { return demoUpload(); } });
        reg(CAT_DATA, "AstListPage", AstMessages.get("demo.component.list-page"), AstMessages.get("demo.keywords.list-page"),
                new Supplier<JComponent>() { public JComponent get() { return demoListPage(); } });
        // 数据展示 MES 扩展批二十六：条码（Code 128-B 一维码展示，与扫码输入一扫一显成对）
        reg(CAT_DATA, "AstBarcode", AstMessages.get("demo.component.barcode"), AstMessages.get("demo.keywords.barcode"),
                new Supplier<JComponent>() { public JComponent get() { return demoBarcode(); } });
        // 数据展示 MES 扩展批二十七：二维码（QR Model 2 + Reed-Solomon，码制三件套之二）
        reg(CAT_DATA, "AstQrCode", AstMessages.get("demo.component.qrcode"), AstMessages.get("demo.keywords.qrcode"),
                new Supplier<JComponent>() { public JComponent get() { return demoQrCode(); } });

        // ---------- 图表（数据可视化 V4-V7）：每图一页；页构建代码恢复自退役 AstChartDemo
        // （git d582830）适配 showcase 的 reg()/Supplier 模式；V6 对数色标开关与 V7 导出 PNG 按钮随页回归 ----
        reg(CAT_DATA, "AstStatistic", AstMessages.get("demo.component.statistic"), AstMessages.get("demo.keywords.statistic"),
                new Supplier<JComponent>() {
                    public JComponent get() { return demoStatistic(); }
                }, CODE_SAMPLE_STATISTIC);
        reg(CAT_CHART, "AstBarChart", AstMessages.get("demo.component.bar"), AstMessages.get("demo.keywords.bar"),
                new Supplier<JComponent>() { public JComponent get() { return demoBarChart(); } }, CODE_SAMPLE_BAR);
        reg(CAT_CHART, "AstLineChart", AstMessages.get("demo.component.line"), AstMessages.get("demo.keywords.line"),
                new Supplier<JComponent>() { public JComponent get() { return demoLineChart(); } }, CODE_SAMPLE_LINE);
        reg(CAT_CHART, "AstPieChart", AstMessages.get("demo.component.pie"), AstMessages.get("demo.keywords.pie"),
                new Supplier<JComponent>() { public JComponent get() { return demoPieChart(); } }, CODE_SAMPLE_PIE);
        reg(CAT_CHART, "AstScatterChart", AstMessages.get("demo.component.scatter"), AstMessages.get("demo.keywords.scatter"),
                new Supplier<JComponent>() { public JComponent get() { return demoScatterChart(); } }, CODE_SAMPLE_SCATTER);
        reg(CAT_CHART, "AstRadarChart", AstMessages.get("demo.component.radar"), AstMessages.get("demo.keywords.radar"),
                new Supplier<JComponent>() { public JComponent get() { return demoRadarChart(); } }, CODE_SAMPLE_RADAR);
        reg(CAT_CHART, "AstBoxPlotChart", AstMessages.get("demo.component.box-plot"), AstMessages.get("demo.keywords.box-plot"),
                new Supplier<JComponent>() { public JComponent get() { return demoBoxPlotChart(); } }, CODE_SAMPLE_BOX);
        reg(CAT_CHART, "AstCandlestickChart", AstMessages.get("demo.component.candlestick"), AstMessages.get("demo.keywords.candlestick"),
                new Supplier<JComponent>() { public JComponent get() { return demoCandlestickChart(); } }, CODE_SAMPLE_CANDLE);
        reg(CAT_CHART, "AstWaterfallChart", AstMessages.get("demo.component.waterfall"), AstMessages.get("demo.keywords.waterfall"),
                new Supplier<JComponent>() { public JComponent get() { return demoWaterfallChart(); } }, CODE_SAMPLE_WATERFALL);
        reg(CAT_CHART, "AstFunnel", AstMessages.get("demo.component.funnel"), AstMessages.get("demo.keywords.funnel"),
                new Supplier<JComponent>() { public JComponent get() { return demoFunnel(); } }, CODE_SAMPLE_FUNNEL);
        // 批三十三：子弹图（第 20 图——KPI 目标 vs 实际 vs 区间带）
        reg(CAT_CHART, "AstBulletChart", AstMessages.get("demo.component.bullet-chart"), AstMessages.get("demo.keywords.bullet-chart"),
                new Supplier<JComponent>() { public JComponent get() { return demoBulletChart(); } });
        reg(CAT_CHART, "AstGauge", AstMessages.get("demo.component.gauge"), AstMessages.get("demo.keywords.gauge"),
                new Supplier<JComponent>() { public JComponent get() { return demoGauge(); } }, CODE_SAMPLE_GAUGE);
        reg(CAT_CHART, "AstHeatmap", AstMessages.get("demo.component.heatmap"), AstMessages.get("demo.keywords.heatmap"),
                new Supplier<JComponent>() { public JComponent get() { return demoHeatmap(); } }, CODE_SAMPLE_HEATMAP);
        reg(CAT_CHART, "AstCalendarHeatmap", AstMessages.get("demo.component.calendar-heatmap"), AstMessages.get("demo.keywords.calendar-heatmap"),
                new Supplier<JComponent>() { public JComponent get() { return demoCalendarHeatmap(); } }, CODE_SAMPLE_CALENDAR);
        reg(CAT_CHART, "AstSankey", AstMessages.get("demo.component.sankey"), AstMessages.get("demo.keywords.sankey"),
                new Supplier<JComponent>() { public JComponent get() { return demoSankey(); } }, CODE_SAMPLE_SANKEY);
        reg(CAT_CHART, "AstTreemap", AstMessages.get("demo.component.treemap"), AstMessages.get("demo.keywords.treemap"),
                new Supplier<JComponent>() { public JComponent get() { return demoTreemap(); } }, CODE_SAMPLE_TREEMAP);
        reg(CAT_CHART, "AstSparkline", AstMessages.get("demo.component.sparkline"), AstMessages.get("demo.keywords.sparkline"),
                new Supplier<JComponent>() { public JComponent get() { return demoSparkline(); } }, CODE_SAMPLE_SPARKLINE);
        // MES 图表扩展批：SPC 控制图 / 帕累托 / 晶圆图 / 甘特（每图一页，同 chartCompare + 导出惯例）
        reg(CAT_CHART, "AstControlChart", AstMessages.get("demo.component.control"), AstMessages.get("demo.keywords.control"),
                new Supplier<JComponent>() { public JComponent get() { return demoControlChart(); } });
        reg(CAT_CHART, "AstParetoChart", AstMessages.get("demo.component.pareto"), AstMessages.get("demo.keywords.pareto"),
                new Supplier<JComponent>() { public JComponent get() { return demoParetoChart(); } });
        reg(CAT_CHART, "AstWaferMap", AstMessages.get("demo.component.wafer"), AstMessages.get("demo.keywords.wafer"),
                new Supplier<JComponent>() { public JComponent get() { return demoWaferMap(); } });
        reg(CAT_CHART, "AstGantt", AstMessages.get("demo.component.gantt"), AstMessages.get("demo.keywords.gantt"),
                new Supplier<JComponent>() { public JComponent get() { return demoGantt(); } });

        // ---------- 反馈 ----------
                // 批四十五：结果页（Element 对齐——流程收口反馈）
        reg(CAT_FEEDBACK, "AstResult", AstMessages.get("demo.component.result"), AstMessages.get("demo.keywords.result"),
                new Supplier<JComponent>() { public JComponent get() { return demoResult(); } });
        reg(CAT_FEEDBACK, "AstAlert", AstMessages.get("demo.component.alert"), AstMessages.get("demo.keywords.alert"),
                new Supplier<JComponent>() { public JComponent get() { return demoAlert(); } });
        reg(CAT_FEEDBACK, "AstMessage", AstMessages.get("demo.component.message"), AstMessages.get("demo.keywords.message"),
                new Supplier<JComponent>() { public JComponent get() { return demoMessage(); } });
        reg(CAT_FEEDBACK, "AstNotification", AstMessages.get("demo.component.notification"), AstMessages.get("demo.keywords.notification"),
                new Supplier<JComponent>() { public JComponent get() { return demoNotification(); } });
        reg(CAT_FEEDBACK, "AstMessageBox", AstMessages.get("demo.component.message-box"), AstMessages.get("demo.keywords.message-box"),
                new Supplier<JComponent>() { public JComponent get() { return demoMessageBox(); } });
        reg(CAT_FEEDBACK, "AstDialog", AstMessages.get("demo.component.dialog"), AstMessages.get("demo.keywords.dialog"),
                new Supplier<JComponent>() { public JComponent get() { return demoDialog(); } }, CODE_SAMPLE_DIALOG);
        reg(CAT_FEEDBACK, "AstDrawer", AstMessages.get("demo.component.drawer"), AstMessages.get("demo.keywords.drawer"),
                new Supplier<JComponent>() { public JComponent get() { return demoDrawer(); } });
        reg(CAT_FEEDBACK, "AstLoading", AstMessages.get("demo.component.loading"), AstMessages.get("demo.keywords.loading"),
                new Supplier<JComponent>() { public JComponent get() { return demoLoading(); } });
        reg(CAT_FEEDBACK, "AstSkeleton", AstMessages.get("demo.component.skeleton"), AstMessages.get("demo.keywords.skeleton"),
                new Supplier<JComponent>() { public JComponent get() { return demoSkeleton(); } });
        reg(CAT_FEEDBACK, "AstProgressOverlay", AstMessages.get("demo.component.progress-overlay"), AstMessages.get("demo.keywords.progress-overlay"),
                new Supplier<JComponent>() { public JComponent get() { return demoProgressOverlay(); } });
        reg(CAT_FEEDBACK, "AstPopover", AstMessages.get("demo.component.popover"), AstMessages.get("demo.keywords.popover"),
                new Supplier<JComponent>() { public JComponent get() { return demoPopover(); } });
        // W1-1：气泡确认框（Element Popconfirm 对齐）
        reg(CAT_FEEDBACK, "AstPopconfirm", AstMessages.get("demo.component.popconfirm"), AstMessages.get("demo.keywords.popconfirm"),
                new Supplier<JComponent>() { public JComponent get() { return demoPopconfirm(); } });
        reg(CAT_FEEDBACK, "AstTooltip", AstMessages.get("demo.component.tooltip"), AstMessages.get("demo.keywords.tooltip"),
                new Supplier<JComponent>() { public JComponent get() { return demoTooltip(); } });
        reg(CAT_FEEDBACK, "AstRichTooltip", AstMessages.get("demo.component.rich-tooltip"), AstMessages.get("demo.keywords.rich-tooltip"),
                new Supplier<JComponent>() { public JComponent get() { return demoRichTooltip(); } });
        // 反馈 MES 扩展批：报警面板（车间报警墙）
        reg(CAT_FEEDBACK, "AstAlarmPanel", AstMessages.get("demo.component.alarm-panel"), AstMessages.get("demo.keywords.alarm-panel"),
                new Supplier<JComponent>() { public JComponent get() { return demoAlarmPanel(); } });

        // ---------- 导航 ----------
        reg(CAT_NAV, "AstMenu", AstMessages.get("demo.component.menu"), AstMessages.get("demo.keywords.menu"),
                new Supplier<JComponent>() { public JComponent get() { return demoMenu(); } });
        reg(CAT_NAV, "AstTabs", AstMessages.get("demo.component.tabs"), AstMessages.get("demo.keywords.tabs"),
                new Supplier<JComponent>() { public JComponent get() { return demoTabs(); } });
                // 批四十八：锚点导航（AntD Anchor 对齐）
                // 批五十一：吸顶条（AntD Affix 对齐——列头机制 + 滚动态阴影）
        reg(CAT_NAV, "AstAffix", AstMessages.get("demo.component.affix"), AstMessages.get("demo.keywords.affix"),
                new Supplier<JComponent>() { public JComponent get() { return demoAffix(); } });
        reg(CAT_NAV, "AstAnchor", AstMessages.get("demo.component.anchor"), AstMessages.get("demo.keywords.anchor"),
                new Supplier<JComponent>() { public JComponent get() { return demoAnchor(); } });
        reg(CAT_NAV, "AstBreadcrumb", AstMessages.get("demo.component.breadcrumb"), AstMessages.get("demo.keywords.breadcrumb"),
                new Supplier<JComponent>() { public JComponent get() { return demoBreadcrumb(); } });
        reg(CAT_NAV, "AstPagination", AstMessages.get("demo.component.pagination"), AstMessages.get("demo.keywords.pagination"),
                new Supplier<JComponent>() { public JComponent get() { return demoPagination(); } }, CODE_SAMPLE_PAGINATION);
        reg(CAT_NAV, "AstDropdown", AstMessages.get("demo.component.dropdown"), AstMessages.get("demo.keywords.dropdown"),
                new Supplier<JComponent>() { public JComponent get() { return demoDropdown(); } });
        reg(CAT_NAV, "AstSplitButton", AstMessages.get("demo.component.split-button"), AstMessages.get("demo.keywords.split-button"),
                new Supplier<JComponent>() { public JComponent get() { return demoSplitButton(); } });
        reg(CAT_NAV, "AstSteps", AstMessages.get("demo.component.steps"), AstMessages.get("demo.keywords.steps"),
                new Supplier<JComponent>() { public JComponent get() { return demoSteps(); } });
        reg(CAT_NAV, "AstSegmented", AstMessages.get("demo.component.segmented"), AstMessages.get("demo.keywords.segmented"),
                new Supplier<JComponent>() { public JComponent get() { return demoSegmented(); } });
        // 导航 MES 扩展批：右键菜单（表格行）/ 向导（步骤校验流程）
        reg(CAT_NAV, "AstContextMenu", AstMessages.get("demo.component.context-menu"), AstMessages.get("demo.keywords.context-menu"),
                new Supplier<JComponent>() { public JComponent get() { return demoContextMenu(); } });
        reg(CAT_NAV, "AstWizard", AstMessages.get("demo.component.wizard"), AstMessages.get("demo.keywords.wizard"),
                new Supplier<JComponent>() { public JComponent get() { return demoWizard(); } });

        // ---------- 其他 ----------
        reg(CAT_OTHER, "AstEmpty", AstMessages.get("demo.component.empty"), AstMessages.get("demo.keywords.empty"),
                new Supplier<JComponent>() { public JComponent get() { return demoEmpty(); } });
        // 批三十九：新手引导（步骤化遮罩高亮）
        reg(CAT_OTHER, "AstTour", AstMessages.get("demo.component.tour"), AstMessages.get("demo.keywords.tour"),
                new Supplier<JComponent>() { public JComponent get() { return demoTour(); } });
        // 批三十二：水印（包装式装饰容器——Element/AntD 对齐补缺）
        reg(CAT_OTHER, "AstWatermark", AstMessages.get("demo.component.watermark"), AstMessages.get("demo.keywords.watermark"),
                new Supplier<JComponent>() { public JComponent get() { return demoWatermark(); } });
                // 批四十六：悬浮按钮（AntD FloatButton 对齐）
        reg(CAT_OTHER, "AstFloatButton", AstMessages.get("demo.component.float-button"), AstMessages.get("demo.keywords.float-button"),
                new Supplier<JComponent>() { public JComponent get() { return demoFloatButton(); } });
        // W1-3：回顶按钮（AntD BackTop 对齐）
        reg(CAT_OTHER, "AstBacktop", AstMessages.get("demo.component.backtop"), AstMessages.get("demo.keywords.backtop"),
                new Supplier<JComponent>() { public JComponent get() { return demoBacktop(); } });
        // W3-1：品牌主题热切（主题编辑器页）
        reg(CAT_OTHER, "ThemeEditor", AstMessages.get("demo.component.themer"), AstMessages.get("demo.keywords.themer"),
                new Supplier<JComponent>() { public JComponent get() { return demoThemer(); } });
        // W4-1：命令面板（Ctrl+K）
        reg(CAT_OTHER, "AstCommandPalette", AstMessages.get("demo.component.palette"), AstMessages.get("demo.keywords.palette"),
                new Supplier<JComponent>() { public JComponent get() { return demoPalette(); } });
        // W4-2：LLM 表单生成（贴 JSON → 校验 → 即时渲染）
        reg(CAT_OTHER, "LLMForm", AstMessages.get("demo.component.llmform"), AstMessages.get("demo.keywords.llmform"),
                new Supplier<JComponent>() { public JComponent get() { return demoLlmForm(); } });
        // W4-3：颜色选择器
        reg(CAT_OTHER, "AstColorPicker", AstMessages.get("demo.component.colorpicker"), AstMessages.get("demo.keywords.colorpicker"),
                new Supplier<JComponent>() { public JComponent get() { return demoColorPicker(); } });
        reg(CAT_OTHER, "AstCloseButton", AstMessages.get("demo.component.close-button"), AstMessages.get("demo.keywords.close-button"),
                new Supplier<JComponent>() { public JComponent get() { return demoCloseButton(); } });

        // ---------- 高级交互总览（2026-10-23 一期基座 + 二期组件族，spec advanced-interactions）----------
        reg(CAT_OTHER, "AdvancedInteractions", AstMessages.get("demo.component.advint"), AstMessages.get("demo.keywords.advint"),
                new Supplier<JComponent>() { public JComponent get() { return demoAdvancedInteractions(); } });

        // ---------- 聚合组件（组合层 composite 包；2026-09-30 demo 批）----------
        // AstFilterBar / DataLoader 无独立 Entry：FilterBar 经 AstCrudPage 演示节的
        // setFilterFields 声明接线真实实例化（TEXT/SELECT/DATE 三控件），DataLoader 经
        // 「切异步模式」内置示例 loader 真实装载（80ms 延迟 + 偶发失败路）。
        reg(CAT_COMPOSITE, "AstCrudPage", AstMessages.get("demo.component.crudpage"), AstMessages.get("demo.keywords.crudpage"),
                new Supplier<JComponent>() { public JComponent get() { return demoCrudPage(); } });
        reg(CAT_COMPOSITE, "AstFormDialog", AstMessages.get("demo.component.formdialog"), AstMessages.get("demo.keywords.formdialog"),
                new Supplier<JComponent>() { public JComponent get() { return demoFormDialog(); } });
        // 批二收尾（2026-09-30）：指标墙 + 主从视图两节
        reg(CAT_COMPOSITE, "AstKpiBoard", AstMessages.get("demo.component.kpiboard"), AstMessages.get("demo.keywords.kpiboard"),
                new Supplier<JComponent>() { public JComponent get() { return demoKpiBoard(); } });
        reg(CAT_COMPOSITE, "AstMasterDetailView", AstMessages.get("demo.component.masterview"), AstMessages.get("demo.keywords.masterview"),
                new Supplier<JComponent>() { public JComponent get() { return demoMasterDetailView(); } });
        // 批三收尾（2026-09-30）：SPC 分析工作台 + 设备监控墙两节
        reg(CAT_COMPOSITE, "AstSpcAnalysisPage", AstMessages.get("demo.component.spcpage"), AstMessages.get("demo.keywords.spcpage"),
                new Supplier<JComponent>() { public JComponent get() { return demoSpcAnalysisPage(); } });
        reg(CAT_COMPOSITE, "AstDeviceMonitorView", AstMessages.get("demo.component.devicemonitor"), AstMessages.get("demo.keywords.devicemonitor"),
                new Supplier<JComponent>() { public JComponent get() { return demoDeviceMonitorView(); } });
        // 批四收尾（2026-10-01）：工单报工台 + BOM 浏览器 + 批次追溯三节
        reg(CAT_COMPOSITE, "AstWorkOrderReportPage", AstMessages.get("demo.component.woreport"), AstMessages.get("demo.keywords.woreport"),
                new Supplier<JComponent>() { public JComponent get() { return demoWorkOrderReportPage(); } });
        reg(CAT_COMPOSITE, "AstBomExplorerView", AstMessages.get("demo.component.bomexplorer"), AstMessages.get("demo.keywords.bomexplorer"),
                new Supplier<JComponent>() { public JComponent get() { return demoBomExplorerView(); } });
        reg(CAT_COMPOSITE, "AstTraceabilityView", AstMessages.get("demo.component.traceability"), AstMessages.get("demo.keywords.traceability"),
                new Supplier<JComponent>() { public JComponent get() { return demoTraceabilityView(); } });
        // 批七收尾（2026-10-05）：工作台壳 + 骨架屏 + 动态字段组 + 抽屉表单四节
        reg(CAT_COMPOSITE, "AstShellPage", AstMessages.get("demo.component.shellpage"), AstMessages.get("demo.keywords.shellpage"),
                new Supplier<JComponent>() { public JComponent get() { return demoShellPage(); } });
        // 批八（2026-10-06）：双骨架统一为单组件 ui.AstSkeleton（八型 + 双风格 + setActive），
        // 组合层 AstSkeleton 撤除——聚合分类骨架条目随之移除，骨架屏归反馈分类（CAT_FEEDBACK）
        reg(CAT_COMPOSITE, "AstFormList", AstMessages.get("demo.component.formlist"), AstMessages.get("demo.keywords.formlist"),
                new Supplier<JComponent>() { public JComponent get() { return demoFormList(); } });
        reg(CAT_COMPOSITE, "AstFormDrawer", AstMessages.get("demo.component.formdrawer"), AstMessages.get("demo.keywords.formdrawer"),
                new Supplier<JComponent>() { public JComponent get() { return demoFormDrawer(); } });
        // 批九（2026-10-06）：AstRecordList 记录列表（ProList 对应）
        reg(CAT_COMPOSITE, "AstRecordList", AstMessages.get("demo.component.record-list"), AstMessages.get("demo.keywords.record-list"),
                new Supplier<JComponent>() { public JComponent get() { return demoRecordList(); } });
        // 批十（2026-10-06）：AstSectionCard 区块卡（ProCard 对应）
        reg(CAT_COMPOSITE, "AstSectionCard", AstMessages.get("demo.component.section-card"), AstMessages.get("demo.keywords.section-card"),
                new Supplier<JComponent>() { public JComponent get() { return demoSectionCard(); } });
        // 批十三（2026-10-06）：AstDescCard 描述卡（ProDescriptions 对应）
        reg(CAT_COMPOSITE, "AstDescCard", AstMessages.get("demo.component.desc-card"), AstMessages.get("demo.keywords.desc-card"),
                new Supplier<JComponent>() { public JComponent get() { return demoDescCard(); } });
        // 批十六（2026-10-06）：AstApprovalView 审批视图（新场景）
        reg(CAT_COMPOSITE, "AstApprovalView", AstMessages.get("demo.component.approval"), AstMessages.get("demo.keywords.approval"),
                new Supplier<JComponent>() { public JComponent get() { return demoApprovalView(); } });
        // 批十七（2026-10-06）：AstAndonBoard 安灯看板（新场景）
        reg(CAT_COMPOSITE, "AstAndonBoard", AstMessages.get("demo.component.andon"), AstMessages.get("demo.keywords.andon"),
                new Supplier<JComponent>() { public JComponent get() { return demoAndonBoard(); } });
        // 批十八（2026-10-06）：AstHandoverLog 交接班日志（新场景）
        reg(CAT_COMPOSITE, "AstHandoverLog", AstMessages.get("demo.component.handover"), AstMessages.get("demo.keywords.handover"),
                new Supplier<JComponent>() { public JComponent get() { return demoHandoverLog(); } });
        // 批十九（2026-10-06）：AstIqcCard 来料检验（新场景）
        reg(CAT_COMPOSITE, "AstIqcCard", AstMessages.get("demo.component.iqc"), AstMessages.get("demo.keywords.iqc"),
                new Supplier<JComponent>() { public JComponent get() { return demoIqcCard(); } });
        // 批二十八（2026-10-10）：AstScheduleBoard 排产看板（新场景，与安灯看板同族）
                // 批四十九（2026-10-11）：AstToolLifeView 刀具寿命（新场景，与设备监控同族）
        reg(CAT_COMPOSITE, "AstToolLifeView", AstMessages.get("demo.component.toollife"), AstMessages.get("demo.keywords.toollife"),
                new Supplier<JComponent>() { public JComponent get() { return demoToolLifeView(); } });
        reg(CAT_COMPOSITE, "AstScheduleBoard", AstMessages.get("demo.component.schedule-board"), AstMessages.get("demo.keywords.schedule-board"),
                new Supplier<JComponent>() { public JComponent get() { return demoScheduleBoard(); } });
        // 批二十九（2026-10-10）：AstChecklistCard 设备点检卡（新场景，与来料检验卡同构）
        reg(CAT_COMPOSITE, "AstChecklistCard", AstMessages.get("demo.component.checklist-card"), AstMessages.get("demo.keywords.checklist-card"),
                new Supplier<JComponent>() { public JComponent get() { return demoChecklistCard(); } });

        // ---------- 布局 ----------
        // 布局体系（P1 原语 + P2 结构/模板）实景页：一页四节由 AstSection 组织——
        // ①Row/Column/Space/Panel 原语混排 ②AstGrid 筛选区 + AstForm 双列 + setActions
        // ③AstListPage 实景（AstTable 3 列×25 行假数据 + AstPagination bind 真实翻页）
        // ④AstSplit 主从 + AstContainer 三 setter。
        // 注意：关键词会被详情页路径标签原样展示，须保持简短（过长会撑出横向滚动）。
        reg(CAT_LAYOUT, "LayoutSystem", AstMessages.get("demo.component.layout-system"), AstMessages.get("demo.keywords.layout-system"),
                new Supplier<JComponent>() { public JComponent get() { return demoLayout(); } });
    }

    // ==================== 双主题 ====================

    private static final String[] THEME_NAMES = {
            "element-light", "element-dark",
    };
    private static final String[] THEME_LABELS = { "Element", "Dark" };

    // ==================== UI 状态 ====================

    private static final String HOME_KEY = "@home";

    private static JFrame frame;
    private static AstContainer rootContainer;
    private static JPanel toolbar;
    private static JPanel menuHost;
    private static AstMenu menu;
    private static JScrollPane centerScroll;
    private static JPanel centerHost;
    private static AstInput searchBox;
    private static AstSegmented themeSeg;
    private static javax.swing.Timer searchTimer;

    /** 当前生效的搜索过滤串（已应用进菜单的）。 */
    private static String appliedFilter = "";
    /** 菜单重建计数（selfcheck 用于断言归一化后不逐 tick 重建）。 */
    private static int rebuildCounter = 0;
    /** 当前显示的导航键：{@link #HOME_KEY} 或组件名。 */
    private static String currentKey = HOME_KEY;
    /** 当前菜单里 可导航键 → {父项索引, 子项索引}（buildMenu 时同步重建）。 */
    private static final Map<String, int[]> navPositions = new LinkedHashMap<String, int[]>();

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

        // 语言切换后整体重建 chrome + 当前示例（批二十四 V2：组件经基类钩自动刷新，
        // showcase 宿主自身的 demo 文案在构建期取值——监听器里重建才能换语言）
        AstMessages.addLocaleChangeListener(new AstMessages.LocaleChangeListener() {
            public void onLocaleChanged(java.util.Locale oldL, java.util.Locale newL) {
                if (ShowcaseSections.isCapturing()) return;   // 快照捕获期禁切换重建
                SwingUtilities.invokeLater(new Runnable() { public void run() {
                    if (frame == null) return;
                    frame.setContentPane(buildRoot());
                    frame.validate();
                    frame.repaint();
                }});
            }
        });
        // 主题切换后整体重建 chrome + 当前示例，保证所有自绘文本立即随主题
        ThemeManager.addThemeChangeListener(new ThemeManager.ThemeChangeListener() {
            public void onThemeChanged(Theme oldTheme, Theme newTheme) {
                if (ShowcaseSections.isCapturing()) return; // 快照捕获期间的临时明暗切换不得整体重建（防重建风暴）
                SwingUtilities.invokeLater(new Runnable() { public void run() {
                    if (frame == null) return;
                    frame.setContentPane(buildRoot());
                    frame.validate();
                    frame.repaint();
                }});
            }
        });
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
        JScrollPane menuScroll = new JScrollPane(menuHost,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        menuScroll.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1,
                ThemeManager.getCurrent().getBorderBase()));
        menuScroll.getViewport().setBackground(ThemeManager.getCurrent().getFillBlank());
        // 滚轮/箭头单位增量对齐中央区 20px 口径（JPanel 默认 1px/格——菜单几十项时
        // 滚动极慢，用户反馈「垂直滚动很小」；与下方 centerScroll 同款）
        menuScroll.getVerticalScrollBar().setUnitIncrement(20);
        rootContainer.setAside(menuScroll);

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
        syncMenuActive(currentKey);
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
        m.addMenuItem(AstMessages.get("demo.menu.overview"), new Runnable() { public void run() { navigate(HOME_KEY); } });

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

    /** 切换中央内容区到指定导航键。 */
    private static void navigate(String key) {
        // 离页全局熄火：三个循环演示定时器（设备监控 800ms / 追溯回显 150ms / 折线实时
        // 100ms）原本只「进页停旧」，离开页面后继续对已脱离层级的组件轮询且经 TimerQueue
        // 强引用旧页面组件树不可 GC——导航切换时统一停表（null 安全，幂等；目标页构建
        // 时自行重建自身定时器）
        stopDeviceMonitorTimer();
        stopTraceEchoTimer();
        stopLineRealtimeTimer();
        currentKey = key;
        ExampleEntry e = HOME_KEY.equals(key) ? null : findEntry(key);
        JComponent content = e == null ? buildOverview() : buildSection(e);
        if (centerHost != null) {
            centerHost.removeAll();
            centerHost.add(content, BorderLayout.CENTER);
            centerHost.revalidate();
            centerHost.repaint();
            if (centerScroll != null) centerScroll.getVerticalScrollBar().setValue(0);
        }
        syncMenuActive(key);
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
        // Carousel 自动轮播同理（审查 R1）：整页重建不停表则旧实例 Timer 泄漏累积
        stopLineRealtimeTimer();
        stopCarouselAutoplay();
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

    // ==================== 通用小部件 ====================

    /**
     * 垂直排布容器（透明、主题由宿主决定）。
     * <p>统一靠左（用户需求）：BoxLayout 的子块横向位置由 {@code alignmentX} 决定，
     * JPanel 默认 0.5（居中）——直加进本容器且未显式设左对齐的图表/面板块此前会居中，
     * 与 row() 行（LEFT）在同一页面混排。{@code addImpl} 入口统一强制
     * {@code LEFT_ALIGNMENT}，覆盖全部演示单元的所有直加子块。</p>
     * <p>子块竖向间隔（用户反馈 2026-09-27「不同功能演示挤在一起，看起来很凌乱」）：
     * {@code addImpl} 入口在已有子块时自动插入 MD(16) 竖向刚体间隔——首个子块前与
     * 末尾不加。选型说明：入口单点插入一次覆盖全部演示页与页面骨架，调用侧零改动；
     * 逐页调用侧插入需改百余处、漏改风险高。</p>
     */
    private static JPanel vstack() {
        JPanel p = new JPanel() {
            @Override protected void addImpl(Component comp, Object constraints, int index) {
                if (comp instanceof JComponent) ((JComponent) comp).setAlignmentX(Component.LEFT_ALIGNMENT);
                if (getComponentCount() > 0) {   // 非首个子块：前置 MD 间隔（末尾自然不加）
                    super.addImpl(Box.createVerticalStrut(Space.MD.resolve(
                            ThemeManager.getCurrent())), null, getComponentCount());
                }
                super.addImpl(comp, constraints, index);
            }
        };
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(12, 16, 16, 16));
        return p;
    }

    /** 一行（可选说明前缀）：FlowLayout 左对齐；间距走 Space token（SM 水平/XS 垂直，
     *  2026-10-04 排版审查：原 (10,6) 魔法数与页面级 24 处 (8,4) 主流口径不一致）。 */
    private static JPanel row(Object caption, JComponent... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT,
                Space.SM.resolve(ThemeManager.getCurrent()), Space.XS.resolve(ThemeManager.getCurrent())));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (caption instanceof String) p.add(lbl((String) caption));
        for (JComponent c : cs) p.add(c);
        return p;
    }

    /** 小节标题。 */
    private static JLabel caption(String text) {
        JLabel l = new JLabel(text);
        l.setFont(ThemeManager.getCurrent().getFontBase().deriveFont(Font.BOLD));
        l.setForeground(ThemeManager.getCurrent().getTextPrimary());
        l.setBorder(new EmptyBorder(Space.SM.resolve(ThemeManager.getCurrent()), 0, 2, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    /** 主题正文色小标签（构建时取当前主题色；主题切换会整页重建）。 */
    private static JLabel lbl(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(ThemeManager.getCurrent().getTextRegular());
        l.setFont(ThemeManager.getCurrent().getFontSmall());
        return l;
    }

    /**
     * 折行段落标签（长提示文案专用）——自绘多行：CJK 任意字符断行、ASCII 词边界优先
     * （行内空格回退），preferred 宽恒 WRAP_W、高按行数。2026-10-04 排版审查：此前长
     * hint 用单行 lbl()，JLabel 首选宽 = 整段文本单行宽（最长 151 字 ≈1800px），把 6 个
     * 页面撑出横向滚动条；HTML body 定宽方案在 macOS JDK8 不参与 preferred 计算弃用。
     */
    private static JComponent lblWrap(String text) {
        WrapLabel l = new WrapLabel(text);
        l.setForeground(ThemeManager.getCurrent().getTextRegular());
        l.setFont(ThemeManager.getCurrent().getFontSmall());
        return l;
    }

    /** 折行宽度：页内容 948 − vstack 边框 32 − 竖滚动条 15 − 余量 = 848；section 内
     *  （948−32−50=866 可用）同样满足。中文标点行首禁则未实现（demo 提示文案可接受）。 */
    private static final int WRAP_W = 848;

    /** 自绘折行文本组件（lblWrap 的实现；字体/前景色由调用方设置）。 */
    private static final class WrapLabel extends JComponent {
        private final String text;
        private java.util.List<String> lines = java.util.Collections.emptyList();

        WrapLabel(String text) {
            this.text = text;
            setOpaque(false);
            setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        /** 贪心断行：不超宽则续；超宽时行内有空格则回退到最近空格（词优先），否则硬断。 */
        private void reflow() {
            FontMetrics fm = getFontMetrics(getFont());
            java.util.List<String> ls = new java.util.ArrayList<String>();
            StringBuilder cur = new StringBuilder();
            int lastSpace = -1;
            for (int i = 0; i < text.length(); i++) {
                char ch = text.charAt(i);
                if (ch == '\n') {                       // 显式换行尊重
                    ls.add(cur.toString());
                    cur.setLength(0);
                    lastSpace = -1;
                    continue;
                }
                if (fm.stringWidth(cur.toString() + ch) <= WRAP_W) {
                    if (ch == ' ') lastSpace = cur.length();
                    cur.append(ch);
                } else if (lastSpace > 0) {              // 词边界回退断行
                    ls.add(cur.substring(0, lastSpace));
                    cur.delete(0, lastSpace + 1);
                    cur.append(ch);
                    lastSpace = -1;
                } else {                                 // CJK/无空格：硬断
                    ls.add(cur.toString());
                    cur.setLength(0);
                    cur.append(ch);
                }
            }
            ls.add(cur.toString());
            lines = ls;
        }

        @Override public Dimension getPreferredSize() {
            reflow();
            FontMetrics fm = getFontMetrics(getFont());
            return new Dimension(WRAP_W, Math.max(1, lines.size()) * fm.getHeight() + 2);
        }

        @Override public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            reflow();
            Graphics2D g2 = (Graphics2D) g;
            g2.setFont(getFont());
            g2.setColor(getForeground());
            FontMetrics fm = g2.getFontMetrics();
            int y = fm.getAscent();
            for (String line : lines) {
                g2.drawString(line, 0, y);
                y += fm.getHeight();
            }
        }
    }

    /**
     * 功能演示区块面板（用户反馈 2026-09-27「不同功能演示挤在一起，看起来很凌乱」）：
     * 带标题的不透明子面板——fillLight 底 + borderLight 边框区分块面，内容内距取
     * Group 档 LG(24)，块内行间 SM(8)。作为 vstack 的子块，块间竖向间隔由 vstack
     * 统一插入 MD(16)。标题与三级正文色对 fillLight 的 ≥4.5:1 对比度由主题
     * 全状态对比度矩阵保证（ElementLightTheme / ElementDarkTheme selfCheck），
     * 区块内文字对比度不回退。
     *
     * <p>适用口径：各演示页的 caption 功能块（≥2 个功能块的页面整页面板化）；
     * ShowcaseSections 三工厂（尺寸档位 / 明暗对照 / 交互提示区）自带 AstSection
     * 标题结构，保持原样不双层面板。</p>
     */
    private static JComponent section(String title, Component... rows) {
        Theme t = ThemeManager.getCurrent();
        int pad = Space.LG.resolve(t);
        int gap = Space.SM.resolve(t);
        // 最大高动态跟随首选：内容运行时增高（如折叠面板全展开）不截断，
        // 外层 viewport/BoxLayout 拉伸时不纵向撑高。
        JPanel card = new JPanel() {
            @Override public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setOpaque(true);
        card.setBackground(t.getFillLight());
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(t.getBorderLight()),
                new EmptyBorder(pad, pad, pad, pad)));
        JLabel head = new JLabel(title);
        head.setFont(t.getFontBase().deriveFont(Font.BOLD));
        head.setForeground(t.getTextPrimary());
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.setBorder(new EmptyBorder(0, 0, gap, 0));
        card.add(head);
        for (int i = 0; i < rows.length; i++) {
            if (rows[i] instanceof JComponent) ((JComponent) rows[i]).setAlignmentX(Component.LEFT_ALIGNMENT);
            if (i > 0) card.add(Box.createVerticalStrut(gap));
            card.add(rows[i]);
        }
        return card;
    }
    /** 固定尺寸（preferred = max 同值：排版审查补 max 钳制——防拉伸容器中纵向/横向变形；
     *  所在 FlowLayout/GridLayout 场景不受影响）。 */
    private static JComponent fixed(JComponent c, int w, int h) {
        c.setPreferredSize(new Dimension(w, h));
        c.setMaximumSize(new Dimension(w, h));
        return c;
    }

    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

    private static JComponent demoButton() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.button.types"),
                row(null, new AstButton("Default"),
                    new AstButton("Primary", AstButton.Type.PRIMARY, false),
                    new AstButton("Success", AstButton.Type.SUCCESS, false),
                    new AstButton("Warning", AstButton.Type.WARNING, false),
                    new AstButton("Danger", AstButton.Type.DANGER, false),
                    new AstButton("Info", AstButton.Type.INFO, false))
        ));
        JPanel plainRow = row(null,
                new AstButton("Plain", AstButton.Type.PRIMARY, true),
                new AstButton("Plain", AstButton.Type.SUCCESS, true),
                new AstButton("Plain", AstButton.Type.DANGER, true));
        AstButton textStyle = new AstButton("Text Button");
        textStyle.setTextStyle(true);
        plainRow.add(textStyle);
        p.add(section(AstMessages.get("demo.button.plain-text"),
                plainRow
        ));
        AstButton large = new AstButton("Large", AstButton.Type.PRIMARY, false);
        large.setSize(SizeTier.LARGE);
        AstButton small = new AstButton("Small", AstButton.Type.PRIMARY, false);
        small.setSize(SizeTier.SMALL);
        AstButton round = new AstButton("Round", AstButton.Type.PRIMARY, false);
        round.setRound(true);
        AstButton circle = new AstButton("", AstButton.Type.PRIMARY, false);
        circle.setCircle(true);
        circle.setIcon(new AstIcon(AstIcon.Type.PLUS));
        AstButton disabled = new AstButton(AstMessages.get("demo.common.disabled"), AstButton.Type.PRIMARY, false);
        disabled.setEnabled(false);
        AstButton loading = new AstButton(AstMessages.get("button.loading"), AstButton.Type.PRIMARY, false);
        loading.setLoading(true);
        p.add(section(AstMessages.get("demo.button.sizes"),
                row(null, large, small, round, circle, disabled, loading)
        ));
        AstButton iconLeft = new AstButton(AstMessages.get("demo.button.download"), AstButton.Type.PRIMARY, false);
        iconLeft.setIcon(new AstIcon(AstIcon.Type.DOWNLOAD));   // 对照：默认 ICON_LEFT
        AstButton iconRight = new AstButton(AstMessages.get("demo.button.download"), AstButton.Type.PRIMARY, false);
        iconRight.setIcon(new AstIcon(AstIcon.Type.DOWNLOAD));
        iconRight.setIconPosition(AstButton.IconSide.RIGHT);        // 图标挪到文字右侧
        // setLoadingText（批次④）：自定义加载文案（默认「加载中」）；点击进入加载态，
        // 1.8s 单发定时器自动恢复——定时器不重发、无累积（页面重建时随组件一并丢弃）
        final AstButton submitLoading = new AstButton(AstMessages.get("demo.button.submit"), AstButton.Type.PRIMARY, false);
        submitLoading.setLoadingText(AstMessages.get("demo.button.submitting"));
        submitLoading.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (submitLoading.isLoading()) return;
                submitLoading.setLoading(true);
                javax.swing.Timer restore = new javax.swing.Timer(1800, new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent ev) { submitLoading.setLoading(false); }
                });
                restore.setRepeats(false);
                restore.start();
            }
        });
        p.add(section(AstMessages.get("demo.button.icon-pos"),
                row(null, iconLeft, iconRight, lbl(AstMessages.get("demo.button.icon-right-hint")),
                    submitLoading, lbl(AstMessages.get("demo.button.submit-hint")))
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 / 明暗对照 / 交互演示 ----
        AstButton tierA = new AstButton(AstMessages.get("messagebox.button.ok"), AstButton.Type.PRIMARY, false);
        AstButton tierB = new AstButton(AstMessages.get("demo.button.secondary"));
        AstButton tierC = new AstButton(AstMessages.get("demo.common.disabled"), AstButton.Type.PRIMARY, false);
        tierC.setEnabled(false);
        p.add(ShowcaseSections.sizeTierRow(tierA, tierB, tierC));
        p.add(ShowcaseSections.themeCompare("AstButton", new Supplier<JComponent>() {
            public JComponent get() { return buttonCompareUnit(); }
        }));
        final int[] clicks = {0};
        final JLabel clickEcho = lbl(AstMessages.getFmt("demo.button.click-echo", 0));
        AstButton clickMe = new AstButton(AstMessages.get("demo.button.click-me"), AstButton.Type.PRIMARY, false);
        clickMe.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                clicks[0]++;
                clickEcho.setText(AstMessages.getFmt("demo.button.click-echo", clicks[0]));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.button.interaction-tip"), row(null, clickMe, clickEcho)));
        return p;
    }

    /** 明暗对照单元（AstButton 页）：一行典型变体按钮，左右栏各构建一次。 */
    private static JComponent buttonCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        u.add(new AstButton("Default"));
        u.add(new AstButton("Primary", AstButton.Type.PRIMARY, false));
        u.add(new AstButton("Success", AstButton.Type.SUCCESS, false));
        u.add(new AstButton("Danger", AstButton.Type.DANGER, false));
        return u;
    }

    // ==================== AstIcon 方块网格 ====================

    /** 图标方块边长（px，72-80 视觉规格取 76）。 */
    static final int ICON_TILE = 76;

    /** 方块内图标绘制边长（px，28-32 规格取 30，GridBagLayout 居中放置）。 */
    static final int ICON_SIZE = 30;

    /** 每行图标格数：固定 10 枚，满 10 换行（竖向滚动浏览，消灭横向滚动条）。 */
    static final int ICON_GRID_COLS = 10;

    /** 图标格名义宽度（px）：76 方块 + 两侧留白，中文名可完整显示。 */
    static final int ICON_GRID_CELL_W = 96;

    /** 网格区块可视行数：JScrollPane 内一屏展示 3 行，余下纵向滚动。 */
    static final int ICON_GRID_VISIBLE_ROWS = 3;

    /**
     * 图标显示名 i18n 键（demo 演示批键化：Type 枚举名小写 + 下划线转连字符，
     * 如 CHECK → demo.icon.check；87 枚举派生键 + 3 个直用键（demo.icon.all /
     * semantic / spin-hint——图标页分区标题与提示，非枚举成员）= 90 键随三包 +
     * DEFAULTS 同源，缺键在 -ea 下经缺键闸门爆。注意：派生键 grep 不可见，
     * 删除任意 demo.icon.* 键前须核本方法调用链）。
     */
    static String iconKey(AstIcon.Type t) {
        return "demo.icon." + t.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
    }

    /** 图标显示名（Type → 当前语言名）。 */
    static String iconName(AstIcon.Type t) { return AstMessages.get(iconKey(t)); }

    /**
     * 图标方块格：76px 浅底描边方块（fillLight 底 + borderLighter 描边 token）内以
     * GridBagLayout（weight 双 1）四向等距居中放置 30px 图标，下方中文名
     * （fontSmall 14px + textRegular，页面底色上对比度达标）；
     * 格内方块与中文名间距取 {@code spaceSm} token。
     */
    private static final class IconGridCell extends JPanel {
        final AstIcon.Type type;

        IconGridCell(AstIcon.Type type) {
            super(new GridBagLayout());
            this.type = type;
            setOpaque(false);
            Theme t = ThemeManager.getCurrent();

            // 方块：固定 76×76，自身只绘制浅底 + 描边；30px 图标作为子组件由 GridBag 居中
            // （修复：旧实现 AstIcon.paintIcon 以方块原点起绘，图标贴左上角无留白）
            JComponent tile = new JComponent() {
                @Override public Dimension getPreferredSize() { return new Dimension(ICON_TILE, ICON_TILE); }
                @Override public Dimension getMinimumSize() { return getPreferredSize(); }
                @Override public Dimension getMaximumSize() { return getPreferredSize(); }
                @Override protected void paintComponent(Graphics g) {
                    Theme th = ThemeManager.getCurrent();
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setColor(th.getFillLight());
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    g2.setColor(th.getBorderLighter());
                    g2.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
                    g2.dispose();
                }
            };
            tile.setOpaque(false);
            tile.setLayout(new GridBagLayout());    // JComponent 默认布局为 null，须显式 GridBag
            GridBagConstraints tileC = new GridBagConstraints();
            tileC.gridx = 0;
            tileC.gridy = 0;
            tileC.weightx = 1.0;                        // 水平 weight 1 → 水平居中
            tileC.weighty = 1.0;                        // 垂直 weight 1 → 垂直居中
            tile.add(new AstIcon(type, t.getTextRegular(), ICON_SIZE), tileC);

            JLabel name = new JLabel(iconName(type), SwingConstants.CENTER);
            // 中文名用 textRegular：textSecondary 对 fillBlank 仅 3.08:1（light）不达 AA 4.5:1，
            // 对比度是最高优先级 → 取双主题均已断言达标的正文 token
            name.setFont(t.getFontSmall());
            name.setForeground(t.getTextRegular());
            GridBagConstraints nameC = new GridBagConstraints();
            nameC.gridx = 0;
            nameC.gridy = 1;
            nameC.weightx = 1.0;
            nameC.insets = new Insets(t.getSpaceInline(), 0, 0, 0); // 格内行内间距（语义层 inline）：方块 ↔ 中文名一眼读为一组
            add(tile, tileC);
            add(name, nameC);
            // 名义格宽 96（76 方块 + 两侧留白）；格高 = 方块 + 格内行间距(inline) + 中文名行高
            setPreferredSize(new Dimension(ICON_GRID_CELL_W,
                    ICON_TILE + t.getSpaceInline() + name.getPreferredSize().height));
        }
    }

    /**
     * 构建全部 87 枚图标的方块网格面板：{@code GridLayout(0, 10, spaceInline, spaceInline)}
     * 固定每行 10 枚、满 10 换行（87 枚 = 9 行）；网格宽随容器均分格宽
     * （832-1032px 区间格宽在 76-96 间自适应），preferred 宽下限 = 方块可容宽，
     * 容器更窄时才降级出现横向滚动。demoIcon 与 selfcheck 共用。
     */
    static JPanel createIconGrid() {
        AstIcon.Type[] types = AstIcon.Type.values();
        for (AstIcon.Type t : types) {   // 键化守卫：任一 demo.icon.* 缺键在 -ea 下立即爆
            assert !iconName(t).isEmpty() : "demo.icon.* 键缺失或为空: " + iconKey(t);
        }
        final int gap = ThemeManager.getCurrent().getSpaceInline();  // 格间距（语义层 inline：同一图标网格内条目之间的组内间距）
        // 方块可容下限：10 × 76 + 9 × 8 = 832，低于此宽方块被裁 → 降级横向滚动
        final int minGridW = ICON_GRID_COLS * ICON_TILE + (ICON_GRID_COLS - 1) * gap;
        JPanel grid = new JPanel(new GridLayout(0, ICON_GRID_COLS, gap, gap)) {
            @Override public Dimension getPreferredSize() {
                Dimension sup = super.getPreferredSize();
                // 已布局 → 网格宽随视口（下限 832，消灭横向滚动条）；未布局 → 名义最小宽
                return new Dimension(Math.max(minGridW, Math.max(getWidth(), 0)), sup.height);
            }
            @Override public Dimension getMinimumSize() {
                return new Dimension(minGridW, super.getMinimumSize().height);
            }
        };
        grid.setOpaque(false);
        for (AstIcon.Type t : types) grid.add(new IconGridCell(t));
        return grid;
    }

    /**
     * 构建图标网格展示区块：网格（每行 10 枚）经 GridBag wrapper 水平铺满视口、
     * 垂直居中，外包 JScrollPane —— 一屏可视 {@link #ICON_GRID_VISIBLE_ROWS} 行，
     * 余下纵向滚动；容器窄于方块可容下限时才降级出现横向滚动。
     * demoIcon 与 selfcheck 共用。
     */
    static JComponent buildIconGrid() {
        Theme t = ThemeManager.getCurrent();
        JPanel grid = createIconGrid();
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = 0;
        gc.weightx = 1.0;
        gc.weighty = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;     // 网格宽 = 视口宽（格宽随容器均分）
        gc.anchor = GridBagConstraints.CENTER;
        wrapper.add(grid, gc);

        JScrollPane scroll = new JScrollPane(wrapper);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(t.getFillBlank());
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        // 一屏可视 3 行（方块 + 中文名 + 格间距），余下纵向滚动
        int cellH = grid.getComponentCount() > 0
                ? grid.getComponent(0).getPreferredSize().height : ICON_TILE;
        int rows = Math.min(ICON_GRID_VISIBLE_ROWS, grid.getComponentCount());
        scroll.setPreferredSize(new Dimension(grid.getPreferredSize().width,
                rows * cellH + (rows - 1) * t.getSpaceInline()));
        return scroll;
    }

    private static JComponent demoIcon() {
        JPanel p = vstack();
        // 小节标题 ↔ 内容间距：语义层暂无对应用途（非内边距 element / 组间 group / 区块 section，
        // 改用任一语义档要么改变数值、要么让语义名失真），按 guidelines「间距使用规则 2」保留
        // 尺码层 md 档并在此说明，作为语义层扩充候补（标题-内容间距）。
        JComponent iconGrid = buildIconGrid();
        iconGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(section(AstMessages.getFmt("demo.icon.all", AstIcon.Type.values().length),
                Box.createVerticalStrut(ThemeManager.getCurrent().getSpaceMd()),
                iconGrid
        ));
        Theme t = ThemeManager.getCurrent();
        JPanel r2 = row(null,
                new AstIcon(AstIcon.Type.SUCCESS, t.getSuccess(), 20),
                new AstIcon(AstIcon.Type.WARNING, t.getWarning(), 20),
                new AstIcon(AstIcon.Type.ERROR, t.getDanger(), 20),
                new AstIcon(AstIcon.Type.INFO, t.getInfo(), 28),
                new AstIcon(AstIcon.Type.ARROW_UP, t.getTextRegular(), 16),
                new AstIcon(AstIcon.Type.ARROW_DOWN, t.getTextRegular(), 16));
        AstIcon spin = new AstIcon(AstIcon.Type.REFRESH, t.getPrimary(), 20);
        spin.setSpinEnabled(true);
        r2.add(lbl(AstMessages.get("demo.icon.spin-hint")));
        r2.add(spin);
        AstIcon pulse = new AstIcon(AstIcon.Type.ERROR, t.getDanger(), 20);   // 批六十九：呼吸（状态图标存在感）
        pulse.setPulseEnabled(true);
        r2.add(lbl(AstMessages.get("demo.icon.pulse-hint")));
        r2.add(pulse);
        // 批六十九二期：画入（√/× 圆环扫入 + 符号段长画入，重播演示）
        final AstIcon drawOk = new AstIcon(AstIcon.Type.CIRCLE_CHECK, t.getSuccess(), 20);
        final AstIcon drawNo = new AstIcon(AstIcon.Type.CIRCLE_CLOSE, t.getDanger(), 20);
        AstButton replay = new AstButton(AstMessages.get("demo.icon.drawin-replay"),
                AstButton.Type.DEFAULT, true);
        replay.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                drawOk.playDrawIn();
                drawNo.playDrawIn();
            }
        });
        r2.add(lbl(AstMessages.get("demo.icon.drawin-hint")));
        r2.add(drawOk);
        r2.add(drawNo);
        r2.add(replay);
        p.add(section(AstMessages.get("demo.icon.semantic"),
                r2
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstIcon 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstIcon", new Supplier<JComponent>() {
            public JComponent get() { return iconCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstIcon 页）：语义色 + 常规色一行图标（构建时取当前主题色）。 */
    private static JComponent iconCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        Theme t = ThemeManager.getCurrent();
        u.add(new AstIcon(AstIcon.Type.SUCCESS, t.getSuccess(), 20));
        u.add(new AstIcon(AstIcon.Type.WARNING, t.getWarning(), 20));
        u.add(new AstIcon(AstIcon.Type.ERROR, t.getDanger(), 20));
        u.add(new AstIcon(AstIcon.Type.INFO, t.getInfo(), 20));
        u.add(new AstIcon(AstIcon.Type.SETTING, t.getTextRegular(), 20));
        u.add(new AstIcon(AstIcon.Type.USER, t.getTextRegular(), 20));
        return u;
    }

    private static JComponent demoStyledLabel() {
        JPanel p = vstack();
        AstStyledLabel l1 = new AstStyledLabel(AstMessages.get("demo.styled-label.overview"));
        l1.addStyleRange(0, 16, AstStyledLabel.StyleRange.builder()
                .fg(ThemeManager.getCurrent().getPrimary()).bold().build());
        l1.addStyleRange(19, 4, AstStyledLabel.StyleRange.builder().underline().build());
        AstStyledLabel l2 = new AstStyledLabel(AstMessages.get("demo.styled-label.warn"));
        l2.addStyleRange(0, 2, AstStyledLabel.StyleRange.builder()
                .fg(ThemeManager.getCurrent().getDanger()).bold().build());
        l2.addStyleRange(11, 9, AstStyledLabel.StyleRange.builder()
                .bg(ThemeManager.getCurrent().getWarning()).build());
        p.add(section(AstMessages.get("demo.styled-label.section"),
                row(null, l1),
                row(null, l2)
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstStyledLabel 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstStyledLabel", new Supplier<JComponent>() {
            public JComponent get() { return styledLabelCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstStyledLabel 页）：主色加粗 + 警告色区间两枚富文本标签。 */
    private static JComponent styledLabelCompareUnit() {
        JPanel u = new JPanel(new GridLayout(0, 1, 0, 4));
        u.setOpaque(false);
        AstStyledLabel a = new AstStyledLabel(AstMessages.get("demo.styled-label.overview"));
        a.addStyleRange(0, 16, AstStyledLabel.StyleRange.builder()
                .fg(ThemeManager.getCurrent().getPrimary()).bold().build());
        AstStyledLabel b = new AstStyledLabel(AstMessages.get("demo.styled-label.warn-short"));
        b.addStyleRange(0, 2, AstStyledLabel.StyleRange.builder()
                .fg(ThemeManager.getCurrent().getDanger()).bold().build());
        u.add(a);
        u.add(b);
        return u;
    }

    private static JComponent demoTag() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.tag.types"),
                row(null, new AstTag("Primary", AstTag.Type.PRIMARY, false),
                    new AstTag("Success", AstTag.Type.SUCCESS, false),
                    new AstTag("Warning", AstTag.Type.WARNING, false),
                    new AstTag("Danger", AstTag.Type.DANGER, false),
                    new AstTag("Info", AstTag.Type.INFO, false))
        ));
        AstTag plain = new AstTag("Plain", AstTag.Type.PRIMARY, false);
        plain.setEffect(AstTag.Effect.PLAIN);
        AstTag closable = new AstTag(AstMessages.get("demo.tag.closable"), AstTag.Type.DANGER, true);
        AstTag disabled = new AstTag(AstMessages.get("demo.common.disabled"), AstTag.Type.INFO, false);
        disabled.setEnabled(false);
        p.add(section(AstMessages.get("demo.tag.plain-closable"),
                row(null, plain, closable, disabled)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstTag(AstMessages.get("demo.tag.tier"), AstTag.Type.PRIMARY, false)));
        p.add(ShowcaseSections.themeCompare("AstTag", new Supplier<JComponent>() {
            public JComponent get() { return tagCompareUnit(); }
        }));

        // ---- setOnClosed 关闭回调回显 + EFFECT_LIGHT（demo 补齐批 3）：点行尾 × 触发
        //     关闭收缩动画，动画完成后回调——移除标签本体由业务侧负责（API 契约），
        //     回调里同步回显 interactionArea。EFFECT_LIGHT 为默认效果（浅彩底 + 同系描边），
        //     与 EFFECT_PLAIN（页面底 + 彩边）对照展示。
        final JPanel tagHost = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        tagHost.setOpaque(false);
        final JLabel tagEcho = lbl(" ");
        String[] closableNames = {AstMessages.get("demo.tag.spindle-01"),
                AstMessages.get("demo.tag.spindle-03"), AstMessages.get("demo.tag.table-02")};
        for (int i = 0; i < closableNames.length; i++) {
            final AstTag ct = new AstTag(closableNames[i], AstTag.Type.PRIMARY, true);
            ct.setOnClosed(new Runnable() {
                public void run() {
                    tagHost.remove(ct);
                    tagHost.revalidate();
                    tagHost.repaint();
                    tagEcho.setText(AstMessages.getFmt("demo.tag.closed-echo", ct.getText()));
                }
            });
            tagHost.add(ct);
        }
        AstTag light = new AstTag("EFFECT_LIGHT", AstTag.Type.SUCCESS, false);
        light.setEffect(AstTag.Effect.LIGHT);   // 默认效果显式声明：浅彩底 + 同系描边
        tagHost.add(light);
        p.add(section(AstMessages.get("demo.tag.closed-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.tag.closed-tip"),
                    row(null, tagHost, tagEcho))
        ));
        return p;
    }

    /** 明暗对照单元（AstTag 页）：三类型 + plain 一行标签。 */
    private static JComponent tagCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstTag pl = new AstTag("Plain", AstTag.Type.PRIMARY, false);
        pl.setEffect(AstTag.Effect.PLAIN);
        u.add(new AstTag("Primary", AstTag.Type.PRIMARY, false));
        u.add(new AstTag("Success", AstTag.Type.SUCCESS, false));
        u.add(new AstTag("Danger", AstTag.Type.DANGER, false));
        u.add(pl);
        return u;
    }

    private static JComponent demoDivider() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.divider.horizontal"),
                row(null, fixed(new AstDivider(AstDivider.Direction.HORIZONTAL, AstMessages.get("demo.divider.align-left"), AstDivider.Alignment.LEFT), 280, 24)),
                row(null, fixed(new AstDivider(AstDivider.Direction.HORIZONTAL, AstMessages.get("demo.divider.align-center")), 280, 24)),
                row(null, fixed(new AstDivider(AstDivider.Direction.HORIZONTAL, AstMessages.get("demo.divider.align-right"), AstDivider.Alignment.RIGHT), 280, 24))
        ));
        p.add(section(AstMessages.get("demo.divider.vertical"),
                row(null, new AstButton(AstMessages.get("demo.divider.prev-page")), new AstDivider(AstDivider.Direction.VERTICAL),
                    new AstButton(AstMessages.get("demo.divider.next-page")), new AstDivider(AstDivider.Direction.VERTICAL),
                    new AstButton(AstMessages.get("demo.common.refresh")))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstDivider 无 setSize(SizeTier) 档位 API，无尺寸档位区；纯静态页按本批约定不加交互区）----
        p.add(ShowcaseSections.themeCompare("AstDivider", new Supplier<JComponent>() {
            public JComponent get() { return dividerCompareUnit(); }
        }));
        return p;
    }

    /**
     * 明暗对照单元（AstDivider 页）：带文字水平分割线 + 垂直分割线。
     * 分割线显式背景取当前主题 fillBlank——AstDivider 文字挖底「显式背景优先」，
     * 离屏快照没有宿主页面背景，不显式设值会落回 Swing 默认灰底，
     * 暗色捕获时与主题文字色对比度断言不过（明暗两栏均与页面底色一致）。
     */
    private static JComponent dividerCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstDivider h = new AstDivider(AstDivider.Direction.HORIZONTAL, AstMessages.get("demo.divider.align-center"));
        h.setBackground(ThemeManager.getCurrent().getFillBlank());
        u.add(fixed(h, 280, 24));
        u.add(new AstButton(AstMessages.get("demo.divider.prev-page")));
        u.add(new AstDivider(AstDivider.Direction.VERTICAL));
        u.add(new AstButton(AstMessages.get("demo.divider.next-page")));
        return u;
    }

    private static JComponent demoCard() {
        JPanel p = vstack();
        AstCard simple = new AstCard(AstMessages.get("demo.card.basic"));
        JPanel sc = new JPanel(new GridLayout(2, 1, 0, 4));
        sc.setOpaque(false);
        sc.add(lbl(AstMessages.get("demo.card.orders")));
        sc.add(lbl(AstMessages.get("demo.card.growth")));
        simple.setContent(sc);
        AstCard hover = new AstCard(AstMessages.get("demo.card.hover"), true, AstCard.Shadow.HOVER);
        JPanel hc = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        hc.setOpaque(false);
        hc.add(new AstButton(AstMessages.get("demo.card.action"), AstButton.Type.PRIMARY, true));
        hc.add(new AstButton(AstMessages.get("demo.card.detail"), AstButton.Type.DEFAULT, false));
        hover.setContent(hc);
        p.add(section(AstMessages.get("demo.card.section"),
                row(null, fixed(simple, 260, 140), fixed(hover, 260, 140))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstCard 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstCard", new Supplier<JComponent>() {
            public JComponent get() { return cardCompareUnit(); }
        }));

        // ---- addHeaderAction 标题栏操作区（demo 补齐批 3）：标题行右侧追加
        //     操作按钮（可多次调用依序追加），动作回显到 interactionArea。
        AstCard device = new AstCard(AstMessages.get("demo.card.device"));
        JPanel dc = new JPanel(new GridLayout(2, 1, 0, 4));
        dc.setOpaque(false);
        dc.add(lbl(AstMessages.get("demo.card.program")));
        dc.add(lbl(AstMessages.get("demo.card.load")));
        device.setContent(dc);
        final JLabel cardEcho = lbl(" ");
        AstButton refresh = new AstButton(AstMessages.get("demo.common.refresh"), AstButton.Type.PRIMARY, false);
        refresh.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { cardEcho.setText(AstMessages.get("demo.card.refreshed")); }
        });
        AstButton exportCard = new AstButton(AstMessages.get("demo.card.export"), AstButton.Type.DEFAULT, false);
        exportCard.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { cardEcho.setText(AstMessages.get("demo.card.exported")); }
        });
        device.addHeaderAction(refresh);
        device.addHeaderAction(exportCard);
        p.add(section(AstMessages.get("demo.card.header-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.card.header-tip"),
                    row(null, fixed(device, 300, 130), cardEcho))
        ));
        return p;
    }

    /** 明暗对照单元（AstCard 页）：带内容的基础卡片。 */
    private static JComponent cardCompareUnit() {
        AstCard card = new AstCard(AstMessages.get("demo.card.basic"));
        JPanel cc = new JPanel(new GridLayout(2, 1, 0, 4));
        cc.setOpaque(false);
        cc.add(lbl(AstMessages.get("demo.card.orders")));
        cc.add(lbl(AstMessages.get("demo.card.growth")));
        card.setContent(cc);
        return fixed(card, 240, 110);
    }

    private static JComponent demoAvatar() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.avatar.section"),
                row(null, new AstAvatar('S', 48, AstAvatar.AvatarShape.CIRCLE),
                    new AstAvatar(new Color(0x67C23A), "El", 48, AstAvatar.AvatarShape.SQUARE),
                    new AstAvatar('U', 32, AstAvatar.AvatarShape.CIRCLE),
                    new AstAvatar(new Color(0xE6A23C), "Admin", 64, AstAvatar.AvatarShape.SQUARE))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstAvatar 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstAvatar", new Supplier<JComponent>() {
            public JComponent get() { return avatarCompareUnit(); }
        }));

        // ---- 图片头像 + 角标（demo 补齐批 3）：无图片资源 → 代码生成 BufferedImage
        //     构造 ImageIcon（64×64 人形剪影，纯图形无文字，不涉对比度）；
        //     AstAvatar(ImageIcon, size, shape) 构造后 setBadgeCount/setBadgeDot 挂角标。
        BufferedImage face = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D fg2 = face.createGraphics();
        try {
            fg2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            fg2.setColor(new Color(0xD9ECFF));                    // 浅蓝底
            fg2.fillOval(0, 0, 64, 64);
            fg2.setColor(new Color(0x303133));                    // 深墨剪影
            fg2.fillOval(22, 12, 20, 20);                         // 头
            fg2.fillArc(12, 34, 40, 34, 0, 180);                  // 肩
        } finally {
            fg2.dispose();
        }
        AstAvatar pic = new AstAvatar(new javax.swing.ImageIcon(face), 64, AstAvatar.AvatarShape.CIRCLE);
        AstAvatar picBadge = new AstAvatar(new javax.swing.ImageIcon(face), 64, AstAvatar.AvatarShape.SQUARE);
        picBadge.setBadgeCount(5);
        AstAvatar picDot = new AstAvatar(new javax.swing.ImageIcon(face), 48, AstAvatar.AvatarShape.CIRCLE);
        picDot.setBadgeDot(true);
        p.add(section(AstMessages.get("demo.avatar.pic-section"),
                row(null, pic, lbl(AstMessages.get("demo.avatar.pic-only")), picBadge, lbl("setBadgeCount(5)"),
                    picDot, lbl("setBadgeDot(true)"))
        ));
        return p;
    }

    /** 明暗对照单元（AstAvatar 页）：文字头像 / 色底头像两枚。 */
    private static JComponent avatarCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        u.add(new AstAvatar('S', 48, AstAvatar.AvatarShape.CIRCLE));
        u.add(new AstAvatar(new Color(0x67C23A), "El", 48, AstAvatar.AvatarShape.SQUARE));
        return u;
    }

    private static JComponent demoBadge() {
        JPanel p = vstack();
        AstBadge count = new AstBadge();
        count.setContent(new AstButton(AstMessages.get("demo.badge.comment")));
        count.setCount(12);
        AstBadge dot = new AstBadge();
        dot.setContent(new AstButton(AstMessages.get("demo.badge.message")));
        dot.setDot(true);
        AstBadge overflow = new AstBadge();
        overflow.setContent(new AstButton(AstMessages.get("demo.badge.todo")));
        overflow.setMax(9);
        overflow.setCount(99);
        AstBadge avatarBadge = new AstBadge();
        avatarBadge.setContent(new AstAvatar('A', 48, AstAvatar.AvatarShape.CIRCLE));
        avatarBadge.setCount(6);
        p.add(section(AstMessages.get("demo.badge.section"),
                row(null, count, dot, overflow, avatarBadge)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstBadge tierBadge = new AstBadge();
        tierBadge.setContent(new AstButton(AstMessages.get("demo.badge.tier")));
        tierBadge.setCount(8);
        p.add(ShowcaseSections.sizeTierRow(tierBadge));
        p.add(ShowcaseSections.themeCompare("AstBadge", new Supplier<JComponent>() {
            public JComponent get() { return badgeCompareUnit(); }
        }));

        // ---- setType 四色型（demo 补齐批 3）：Type 枚举 PRIMARY/SUCCESS/WARNING/INFO
        //     （默认 DANGER 红，见上行超上限样例）；与 Element 语义色一一对应。
        AstBadge.Type[] badgeTypes = {
                AstBadge.Type.PRIMARY, AstBadge.Type.SUCCESS, AstBadge.Type.WARNING, AstBadge.Type.INFO};
        String[] badgeNames = {"PRIMARY", "SUCCESS", "WARNING", "INFO"};
        JComponent[] badgeBoxes = new JComponent[badgeTypes.length * 2];
        for (int i = 0; i < badgeTypes.length; i++) {
            AstBadge tb = new AstBadge();
            tb.setContent(new AstButton(badgeNames[i]));
            tb.setType(badgeTypes[i]);
            tb.setCount(3);
            badgeBoxes[i * 2] = tb;
            badgeBoxes[i * 2 + 1] = lbl(badgeNames[i]);
        }
        p.add(section(AstMessages.get("demo.badge.settype"),
                row(null, badgeBoxes)
        ));
        return p;
    }

    /** 明暗对照单元（AstBadge 页）：数字徽标 / 圆点徽标。 */
    private static JComponent badgeCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        u.setOpaque(false);
        AstBadge cnt = new AstBadge();
        cnt.setContent(new AstButton(AstMessages.get("demo.badge.comment")));
        cnt.setCount(12);
        AstBadge dotB = new AstBadge();
        dotB.setContent(new AstButton(AstMessages.get("demo.badge.message")));
        dotB.setDot(true);
        u.add(cnt);
        u.add(dotB);
        return u;
    }

    private static JComponent demoContainer() {
        JPanel p = vstack();
        AstContainer c = new AstContainer(AstContainer.Direction.HORIZONTAL);
        JLabel head = lbl(AstMessages.get("demo.container.header"));
        head.setHorizontalAlignment(SwingConstants.CENTER);
        c.setHeader(head);
        JLabel aside = lbl(AstMessages.get("demo.container.aside"));
        aside.setHorizontalAlignment(SwingConstants.CENTER);
        c.setAside(aside);
        JLabel main = lbl(AstMessages.get("demo.container.main"));
        main.setHorizontalAlignment(SwingConstants.CENTER);
        c.setMain(main);
        JLabel foot = lbl(AstMessages.get("demo.container.footer"));
        foot.setHorizontalAlignment(SwingConstants.CENTER);
        c.setFooter(foot);
        p.add(section(AstMessages.get("demo.container.section"),
                fixed(c, 660, 320)
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstContainer 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstContainer", new Supplier<JComponent>() {
            public JComponent get() { return containerCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstContainer 页）：四区域小型布局容器。 */
    private static JComponent containerCompareUnit() {
        AstContainer unit = new AstContainer(AstContainer.Direction.HORIZONTAL);
        JLabel head = lbl(AstMessages.get("demo.container.header"));
        head.setHorizontalAlignment(SwingConstants.CENTER);
        unit.setHeader(head);
        JLabel aside = lbl(AstMessages.get("demo.container.aside"));
        aside.setHorizontalAlignment(SwingConstants.CENTER);
        unit.setAside(aside);
        JLabel main = lbl(AstMessages.get("demo.container.main"));
        main.setHorizontalAlignment(SwingConstants.CENTER);
        unit.setMain(main);
        JLabel foot = lbl(AstMessages.get("demo.container.footer"));
        foot.setHorizontalAlignment(SwingConstants.CENTER);
        unit.setFooter(foot);
        return fixed(unit, 440, 180);
    }

    private static JComponent demoInput() {
        JPanel p = vstack();
        AstInput large = new AstInput(AstMessages.get("demo.input.large"));
        large.setSize(AstInput.SIZE_LARGE);
        large.setColumns(14);
        AstInput def = new AstInput(AstMessages.get("demo.input.default"));
        def.setColumns(14);
        AstInput small = new AstInput(AstMessages.get("demo.input.small"));
        small.setSize(AstInput.SIZE_SMALL);
        small.setColumns(14);
        AstInput pwd = new AstInput(AstMessages.get("demo.input.password"), AstInput.Mode.PASSWORD);
        pwd.setColumns(14);
        AstInput search = new AstInput(AstMessages.get("demo.input.search"));
        search.setPrefixIcon(AstIcon.SEARCH);
        search.setColumns(14);
        AstInput disabled = new AstInput(AstMessages.get("demo.input.disabled"));
        disabled.setColumns(14);
        disabled.setEnabled(false);
        p.add(section(AstMessages.get("demo.input.section"),
                row(null, large, def, small),
                row(null, pwd, search, disabled)
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 / 明暗对照 / 交互演示 ----
        AstInput tierIn1 = new AstInput(AstMessages.get("demo.input.tier-a"));
        tierIn1.setColumns(12);
        AstInput tierIn2 = new AstInput(AstMessages.get("demo.input.tier-b"));
        tierIn2.setColumns(12);
        p.add(ShowcaseSections.sizeTierRow(tierIn1, tierIn2));
        p.add(ShowcaseSections.themeCompare("AstInput", new Supplier<JComponent>() {
            public JComponent get() { return inputCompareUnit(); }
        }));
        // AstInput 未暴露文档监听（顶部搜索框同款约束，见 pollSearch）：交互演示用按钮回显文本
        final AstInput liveInput = new AstInput(AstMessages.get("demo.input.live"));
        liveInput.setColumns(12);
        final JLabel inputEcho = lbl(AstMessages.get("demo.common.not-read"));
        AstButton readBtn = new AstButton(AstMessages.get("demo.input.read"));
        readBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                inputEcho.setText(AstMessages.getFmt("demo.input.echo", liveInput.getText()));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.input.read-tip"),
                row(null, liveInput, readBtn, inputEcho)));

        // ---- 输入建议候选：setSuggestions 候选集 + setShowSuggestionsOnFocus 聚焦即弹 ----
        AstInput suggest = new AstInput(AstMessages.get("demo.input.suggest"));
        suggest.setColumns(16);
        suggest.setSuggestions("WO-2609-018", "WO-2609-021", "WO-2609-023", "WO-2609-025");
        suggest.setShowSuggestionsOnFocus(true);
        p.add(section(AstMessages.get("demo.input.suggest-section"),
                row(null, suggest, lbl(AstMessages.get("demo.input.suggest-hint")))
        ));

        // ---- 长度限制 / 后缀图标 ----
        AstInput limited = new AstInput(AstMessages.get("demo.input.limit"));
        limited.setColumns(12);
        limited.setMaxLength(8);
        AstInput suffixed = new AstInput(AstMessages.get("demo.input.param"));
        suffixed.setColumns(12);
        suffixed.setSuffixIcon(AstIcon.SETTING);
        p.add(section(AstMessages.get("demo.input.limit-section"),
                row(null, limited, lbl(AstMessages.get("demo.input.limit-hint")), suffixed, lbl(AstMessages.get("demo.input.suffix-hint")))
        ));

        // ---- 复合型输入框：框内嵌前缀/后缀组件 ----
        AstInput site = new AstInput("swelement-ui");
        site.setColumns(12);
        site.setPrefixComponent(new JLabel("http://"));
        AstInput qty = new AstInput("480");
        qty.setColumns(8);
        qty.setSuffixComponent(new JLabel(AstMessages.get("demo.input.unit-suffix")));
        p.add(section(AstMessages.get("demo.input.compound-section"),
                row(null, site, lbl(AstMessages.get("demo.input.prefix-hint")), qty, lbl(AstMessages.get("demo.input.unit-hint")))
        ));

        // ---- 前置/后置内容（addon）：自绘灰色拼接块（与上方复合型组件路径对照） ----
        AstInput domain = new AstInput("example");
        domain.setColumns(10);
        domain.setPrepend("https://");
        domain.setAppend(".com");
        p.add(section(AstMessages.get("demo.input.addon-section"),
                row(null, domain, lbl(AstMessages.get("demo.input.addon-hint")))
        ));
        return p;
    }

    /** 明暗对照单元（AstInput 页）：默认 / 禁用两枚输入框。 */
    private static JComponent inputCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstInput a = new AstInput(AstMessages.get("demo.input.placeholder"));
        a.setColumns(12);
        AstInput d = new AstInput(AstMessages.get("demo.input.disabled"));
        d.setColumns(12);
        d.setEnabled(false);
        u.add(a);
        u.add(d);
        return u;
    }

    /** 搜索框页（AstSearchInput）：基础交互回显 + 无按钮模式。 */
    private static JComponent demoSearchInput() {
        JPanel p = vstack();
        // 基础：搜索图标 + 输入 + 搜索按钮，回车/按钮触发 setSearchListener 回显
        final AstSearchInput search = new AstSearchInput(AstMessages.get("demo.search.placeholder"));
        search.setColumns(22);
        final JLabel echo = lbl(AstMessages.get("demo.search.echo-init"));
        search.setSearchListener(new java.util.function.Consumer<String>() {
            public void accept(String keyword) {
                echo.setText(AstMessages.getFmt("demo.search.echo", keyword));
            }
        });
        p.add(section(AstMessages.get("demo.search.section"),
                row(null, search, echo),
                row(null, lblWrap(AstMessages.get("demo.search.hint")))
        ));

        // 无按钮模式：setShowButton(false) 仅回车触发
        AstSearchInput noButton = new AstSearchInput(AstMessages.get("demo.search.placeholder"));
        noButton.setColumns(22);
        noButton.setShowButton(false);
        p.add(section(AstMessages.get("demo.search.no-button-section"),
                row(null, noButton)
        ));
        // ---- 高级交互（2026-10-23 二期）：实时去抖搜索（键入停顿约 0.2s 触发一次） ----
        final JLabel advEcho = lbl(AstMessages.get("demo.advint.echo-prefix"));
        AstSearchInput advSi = new AstSearchInput();
        advSi.setLiveSearchEnabled(true);
        advSi.setPreferredSize(new Dimension(240, advSi.getPreferredSize().height));
        advSi.setSearchListener(new java.util.function.Consumer<String>() {
            public void accept(String text) {
                advEcho.setText(AstMessages.get("demo.advint.echo-prefix") + text);
            }
        });
        JPanel advRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        advRow.setOpaque(false);
        advRow.add(advSi);
        advRow.add(advEcho);
        p.add(section(AstMessages.get("demo.search.advint-title"),
                lbl(AstMessages.get("demo.search.advint-hint")), advRow));
        return p;
    }

    private static JComponent demoTextArea() {
        JPanel p = vstack();
        AstTextArea disabled = new AstTextArea(AstMessages.get("demo.input.disabled"), 4, 20);
        disabled.setEnabled(false);
        p.add(section(AstMessages.get("demo.textarea.section"),
                row(null, new AstTextArea(AstMessages.get("demo.textarea.placeholder"), 4, 24), fixed(disabled, 240, 90))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstTextArea(AstMessages.get("demo.textarea.tier"), 2, 18)));
        p.add(ShowcaseSections.themeCompare("AstTextArea", new Supplier<JComponent>() {
            public JComponent get() { return textAreaCompareUnit(); }
        }));

        // ---- 失败态：setInvalid 红框（表单校验未通过时的视觉口径）----
        AstTextArea bad = new AstTextArea(AstMessages.get("demo.textarea.invalid-sample"), 3, 18);
        bad.setInvalid(true);
        p.add(section(AstMessages.get("demo.textarea.invalid-section"),
                row(null, bad, lbl(AstMessages.get("demo.textarea.invalid-hint")))
        ));
        return p;
    }

    /** 明暗对照单元（AstTextArea 页）：正常 / 禁用两枚文本域。 */
    private static JComponent textAreaCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstTextArea d = new AstTextArea(AstMessages.get("demo.input.disabled"), 3, 14);
        d.setEnabled(false);
        u.add(new AstTextArea(AstMessages.get("demo.textarea.placeholder"), 3, 14));
        u.add(d);
        return u;
    }

    private static JComponent demoFloatField() {
        JPanel p = vstack();
        AstFloatField f1 = new AstFloatField(AstMessages.get("demo.form.label-username"));
        f1.setText("element");
        p.add(section(AstMessages.get("demo.float-field.section"),
                row(null, f1, new AstFloatField(AstMessages.get("demo.float-field.email")))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstFloatField(AstMessages.get("demo.float-field.tier"))));
        p.add(ShowcaseSections.themeCompare("AstFloatField", new Supplier<JComponent>() {
            public JComponent get() { return floatFieldCompareUnit(); }
        }));

        // ---- 前导图标 / 禁用态 / 错误文案态 ----
        AstFloatField scan = new AstFloatField(AstMessages.get("demo.float-field.scan"));
        scan.setLeadingIcon(AstIcon.Type.SEARCH);
        AstFloatField lock = new AstFloatField(AstMessages.get("demo.float-field.readonly"));
        lock.setText("WO-2609-018");
        lock.setEnabled(false);
        p.add(section(AstMessages.get("demo.float-field.icon-section"),
                row(null, scan, lock, lbl(AstMessages.get("demo.float-field.disabled-hint")))
        ));
        final AstFloatField voltage = new AstFloatField(AstMessages.get("demo.float-field.voltage"));
        voltage.setText("380.5");
        AstButton markErr = new AstButton(AstMessages.get("demo.float-field.mark"));
        markErr.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                voltage.setError(AstMessages.get("demo.float-field.error"));
            }
        });
        AstButton clearErr = new AstButton(AstMessages.get("demo.float-field.clear"));
        clearErr.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { voltage.clearError(); }
        });
        p.add(section(AstMessages.get("demo.float-field.error-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.float-field.error-tip"),
                    row(null, voltage, markErr, clearErr))
        ));
        return p;
    }

    /** 明暗对照单元（AstFloatField 页）：有值 / 空占位两枚。 */
    private static JComponent floatFieldCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstFloatField f = new AstFloatField(AstMessages.get("demo.form.label-username"));
        f.setText("element");
        u.add(f);
        u.add(new AstFloatField(AstMessages.get("demo.float-field.email")));
        return u;
    }

    private static JComponent demoInputNumber() {
        JPanel p = vstack();
        AstInputNumber n1 = new AstInputNumber(0, 100, 1, 10);
        AstInputNumber n2 = new AstInputNumber(0, 10, 0.1, 1.5, 1);
        AstInputNumber n3 = new AstInputNumber(0, 100, 1, 0);
        n3.setEnabled(false);
        p.add(section(AstMessages.get("demo.input-number.section"),
                row(null, n1, n2, n3, lbl(AstMessages.get("demo.input-number.hint")))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstInputNumber(0, 100, 1, 10)));
        p.add(ShowcaseSections.themeCompare("AstInputNumber", new Supplier<JComponent>() {
            public JComponent get() { return inputNumberCompareUnit(); }
        }));
        // setValueListener 值变化监听：步进/提交即时回显
        final AstInputNumber liveNum = new AstInputNumber(0, 100, 1, 10);
        final JLabel numEcho = lbl(AstMessages.get("demo.input-number.echo-init"));
        liveNum.setValueListener(new java.util.function.Consumer<Double>() {
            public void accept(Double v) { numEcho.setText(AstMessages.getFmt("demo.input-number.echo", v)); }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.input-number.tip"),
                row(null, liveNum, numEcho)));
        // ---- 高级交互（2026-10-23 二期）提示节 ----
        p.add(section(AstMessages.get("demo.input-number.advint-title"),
                lbl(AstMessages.get("demo.input-number.advint-hint"))));
        return p;
    }

    /** 明暗对照单元（AstInputNumber 页）：正常 / 禁用两枚数字输入。 */
    private static JComponent inputNumberCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstInputNumber d = new AstInputNumber(0, 100, 1, 0);
        d.setEnabled(false);
        u.add(new AstInputNumber(0, 100, 1, 10));
        u.add(d);
        return u;
    }

    private static JComponent demoSelect() {
        JPanel p = vstack();
        AstSelect single = new AstSelect(new String[]{AstMessages.get("demo.city.beijing"),
                AstMessages.get("demo.city.shanghai"), AstMessages.get("demo.city.guangzhou"),
                AstMessages.get("demo.city.shenzhen")});
        single.setSelectedValue(AstMessages.get("demo.city.shanghai"));
        p.add(section(AstMessages.get("demo.select.single-section"),
                row(null, single, lbl(AstMessages.get("demo.select.open-hint")))
        ));

        // ---- W2-3：远程搜索 + allowCreate（模拟服务端 300ms · 去抖走主题 token；选中集随刷新保留）----
        AstSelect remote = new AstSelect(false, true);
        remote.setAllowCreate(true);
        remote.setRemoteOptionsProvider(new AstSelect.RemoteOptionsProvider() {
            /** 模拟服务端：300ms 延迟，含关键词的工单号候选。 */
            public java.util.List<AstSelect.Option> fetch(String keyword) throws Exception {
                Thread.sleep(300);
                java.util.List<AstSelect.Option> out = new java.util.ArrayList<AstSelect.Option>();
                String[] pool = {"WO-2609-021", "WO-2609-022", "WO-2610-001", "MT-轴承-6204", "MT-轴承-6205"};
                for (String s : pool) {
                    if (keyword == null || keyword.isEmpty() || s.contains(keyword)) {
                        out.add(new AstSelect.Option(s, s));
                    }
                }
                return out;
            }
        });
        p.add(section(AstMessages.get("demo.select.remote-section"),
                row(null, remote, lbl(AstMessages.get("demo.select.remote-hint")))
        ));
        AstSelect multi = new AstSelect(true, true);
        multi.addOption(new AstSelect.Option("Java", "java"));
        multi.addOption(new AstSelect.Option("Kotlin", "kotlin"));
        multi.addOption(new AstSelect.Option("Groovy", "groovy", null, true));
        multi.addOption(new AstSelect.Option("Scala", "scala"));
        p.add(section(AstMessages.get("demo.select.multi-section"),
                row(null, multi)
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 / 明暗对照 / 交互演示 ----
        p.add(ShowcaseSections.sizeTierRow(new AstSelect(new String[]{AstMessages.get("demo.city.beijing"),
                AstMessages.get("demo.city.shanghai"), AstMessages.get("demo.city.guangzhou")})));
        p.add(ShowcaseSections.themeCompare("AstSelect", new Supplier<JComponent>() {
            public JComponent get() { return selectCompareUnit(); }
        }));
        // AstSelect 未暴露选择监听：交互演示用按钮回显选中值
        final AstSelect liveSel = new AstSelect(new String[]{AstMessages.get("demo.season.spring"),
                AstMessages.get("demo.season.summer"), AstMessages.get("demo.season.autumn"),
                AstMessages.get("demo.season.winter")});
        final JLabel selEcho = lbl(AstMessages.get("demo.common.not-read"));
        AstButton selBtn = new AstButton(AstMessages.get("demo.select.read"));
        selBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                selEcho.setText(AstMessages.getFmt("demo.select.echo", liveSel.getSelectedValue()));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.select.read-tip"),
                row(null, liveSel, selBtn, selEcho)));

        // ---- Option 分组：第 3 参 group 作为下拉分组标题（4 参构造，第 4 参 = 禁用）----
        AstSelect grouped = new AstSelect(false, false);
        grouped.addOption(new AstSelect.Option(AstMessages.get("demo.select.mc"), "mc500", AstMessages.get("demo.select.group-machining"), false));
        grouped.addOption(new AstSelect.Option(AstMessages.get("demo.select.lathe"), "ck6140", AstMessages.get("demo.select.group-machining"), false));
        grouped.addOption(new AstSelect.Option(AstMessages.get("demo.select.cmm"), "cmm", AstMessages.get("demo.select.group-inspection"), false));
        grouped.addOption(new AstSelect.Option(AstMessages.get("demo.select.vision"), "vision", AstMessages.get("demo.select.group-inspection"), true));
        grouped.addOption(new AstSelect.Option(AstMessages.get("demo.select.agv"), "agv01", AstMessages.get("demo.select.group-logistics"), false));
        p.add(section(AstMessages.get("demo.select.group-section"),
                row(null, grouped, lbl(AstMessages.get("demo.select.group-hint")))
        ));
        // ---- 高级交互（2026-10-23 二期）：多选全选行 + 标签折叠 ----
        AstSelect advSel = new AstSelect(true, false);
        for (String v : new String[]{"AOI-01", "AOI-02", "SPI-11", "SPI-12", "REFLOW-3", "TEST-4"}) {
            advSel.addOption(new AstSelect.Option(v, v));
        }
        advSel.setSelectAllEnabled(true);
        advSel.setMaxTagCount(2);
        advSel.setPreferredSize(new Dimension(320, advSel.getPreferredSize().height));
        p.add(section(AstMessages.get("demo.select.advint-title"),
                lbl(AstMessages.get("demo.select.advint-hint")), advSel));
        return p;
    }

    /** 明暗对照单元（AstSelect 页）：单选默认值 + 多选两枚。 */
    private static JComponent selectCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstSelect a = new AstSelect(new String[]{AstMessages.get("demo.city.beijing"),
                AstMessages.get("demo.city.shanghai"), AstMessages.get("demo.city.guangzhou"),
                AstMessages.get("demo.city.shenzhen")});
        a.setSelectedValue(AstMessages.get("demo.city.shanghai"));
        AstSelect b = new AstSelect(true, true);
        b.addOption(new AstSelect.Option("Java", "java"));
        b.addOption(new AstSelect.Option("Kotlin", "kotlin"));
        u.add(a);
        u.add(b);
        return u;
    }

    private static JComponent demoAutoComplete() {
        JPanel p = vstack();
        AstInput input = new AstInput(AstMessages.get("demo.autocomplete.placeholder"));
        input.setColumns(18);
        AstAutoComplete ac = new AstAutoComplete(input);
        ac.setSuggestions("Swing", "SWT", "JavaFX", "Element UI", "Element Plus", "FlatLaf");
        ac.addCompletionListener(new java.util.function.Consumer<String>() {
            public void accept(String v) { System.out.println("[ComponentShowcase] AutoComplete 选中: " + v); }
        });
        p.add(section(AstMessages.get("demo.autocomplete.section"),
                row(null, ac)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstInput tierAcInput = new AstInput(AstMessages.get("demo.autocomplete.tier"));
        tierAcInput.setColumns(14);
        p.add(ShowcaseSections.sizeTierRow(new AstAutoComplete(tierAcInput)));
        p.add(ShowcaseSections.themeCompare("AstAutoComplete", new Supplier<JComponent>() {
            public JComponent get() { return autoCompleteCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstAutoComplete 页）：带候选集的补全输入行。 */
    private static JComponent autoCompleteCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstInput in = new AstInput(AstMessages.get("demo.autocomplete.placeholder"));
        in.setColumns(16);
        AstAutoComplete ac = new AstAutoComplete(in);
        ac.setSuggestions("Swing", "SWT", "JavaFX", "Element UI");
        u.add(ac);
        return u;
    }

    private static JComponent demoCheckbox() {
        JPanel p = vstack();
        AstCheckbox c1 = new AstCheckbox(AstMessages.get("demo.checkbox.option"));
        AstCheckbox c2 = new AstCheckbox(AstMessages.get("demo.checkbox.checked"));
        c2.setSelected(true);
        AstCheckbox c3 = new AstCheckbox(AstMessages.get("demo.common.disabled"));
        c3.setEnabled(false);
        AstCheckbox c4 = new AstCheckbox(AstMessages.get("demo.checkbox.btn-style"));
        c4.setButtonStyle(true);
        AstCheckbox c5 = new AstCheckbox(AstMessages.get("demo.checkbox.btn-checked"));
        c5.setButtonStyle(true);
        c5.setSelected(true);
        p.add(section(AstMessages.get("demo.checkbox.section"),
                row(null, c1, c2, c3, c4, c5)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstCheckbox tierCb = new AstCheckbox(AstMessages.get("demo.checkbox.tier"));
        AstCheckbox tierCbBtn = new AstCheckbox(AstMessages.get("demo.checkbox.tier-btn"));
        tierCbBtn.setButtonStyle(true);
        p.add(ShowcaseSections.sizeTierRow(tierCb, tierCbBtn));
        p.add(ShowcaseSections.themeCompare("AstCheckbox", new Supplier<JComponent>() {
            public JComponent get() { return checkboxCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstCheckbox 页）：选中 / 未选 / 禁用 / 按钮样式。 */
    private static JComponent checkboxCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstCheckbox sel = new AstCheckbox(AstMessages.get("demo.checkbox.checked"));
        sel.setSelected(true);
        AstCheckbox dis = new AstCheckbox(AstMessages.get("demo.common.disabled"));
        dis.setEnabled(false);
        AstCheckbox btn = new AstCheckbox(AstMessages.get("demo.checkbox.btn-style"));
        btn.setButtonStyle(true);
        u.add(new AstCheckbox(AstMessages.get("demo.checkbox.option")));
        u.add(sel);
        u.add(dis);
        u.add(btn);
        return u;
    }

    private static JComponent demoRadio() {
        JPanel p = vstack();
        AstRadio.Group g1 = new AstRadio.Group();
        AstRadio r1 = new AstRadio(AstMessages.get("demo.city.shanghai"));
        AstRadio r2 = new AstRadio(AstMessages.get("demo.city.beijing"));
        AstRadio r3 = new AstRadio(AstMessages.get("demo.city.guangzhou"));
        r2.setSelected(true);
        g1.add(r1);
        g1.add(r2);
        g1.add(r3);
        p.add(section(AstMessages.get("demo.radio.section"),
                row(null, r1, r2, r3)
        ));
        AstRadio.Group g2 = new AstRadio.Group();
        AstRadio b1 = new AstRadio(AstMessages.get("demo.common.day"));
        AstRadio b2 = new AstRadio(AstMessages.get("demo.common.week"));
        AstRadio b3 = new AstRadio(AstMessages.get("demo.common.month"));
        b1.setButtonStyle(true);
        b2.setButtonStyle(true);
        b3.setButtonStyle(true);
        b2.setSelected(true);
        g2.add(b1);
        g2.add(b2);
        g2.add(b3);
        p.add(section(AstMessages.get("demo.radio.btn-section"),
                row(null, b1, b2, b3)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstRadio tierR1 = new AstRadio(AstMessages.get("demo.radio.tier-a"));
        AstRadio tierR2 = new AstRadio(AstMessages.get("demo.radio.tier-b"));
        AstRadio.Group tierG = new AstRadio.Group();
        tierG.add(tierR1);
        tierG.add(tierR2);
        p.add(ShowcaseSections.sizeTierRow(tierR1, tierR2));
        p.add(ShowcaseSections.themeCompare("AstRadio", new Supplier<JComponent>() {
            public JComponent get() { return radioCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstRadio 页）：普通组（选中）/ 按钮样式组。 */
    private static JComponent radioCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstRadio r1 = new AstRadio(AstMessages.get("demo.city.shanghai"));
        AstRadio r2 = new AstRadio(AstMessages.get("demo.city.beijing"));
        r2.setSelected(true);
        u.add(r1);
        u.add(r2);
        AstRadio b1 = new AstRadio(AstMessages.get("demo.common.day"));
        AstRadio b2 = new AstRadio(AstMessages.get("demo.common.week"));
        b1.setButtonStyle(true);
        b2.setButtonStyle(true);
        b2.setSelected(true);
        u.add(b1);
        u.add(b2);
        return u;
    }

    private static JComponent demoTriStateCheckBox() {
        JPanel p = vstack();
        AstTriStateCheckBox t1 = new AstTriStateCheckBox();
        AstTriStateCheckBox t2 = new AstTriStateCheckBox();
        t2.setState(AstTriStateCheckBox.State.INDETERMINATE);
        AstTriStateCheckBox t3 = new AstTriStateCheckBox();
        t3.setState(AstTriStateCheckBox.State.SELECTED);
        p.add(section(AstMessages.get("demo.tri-state.section"),
                row(null, t1, lbl(AstMessages.get("demo.tri-state.unchecked")), t2,
                        lbl(AstMessages.get("demo.tri-state.indeterminate")), t3,
                        lbl(AstMessages.get("demo.tri-state.checked")))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstTriStateCheckBox 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstTriStateCheckBox", new Supplier<JComponent>() {
            public JComponent get() { return triStateCheckBoxCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstTriStateCheckBox 页）：未选 / 半选 / 全选三态。 */
    private static JComponent triStateCheckBoxCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstTriStateCheckBox t2 = new AstTriStateCheckBox();
        t2.setState(AstTriStateCheckBox.State.INDETERMINATE);
        AstTriStateCheckBox t3 = new AstTriStateCheckBox();
        t3.setState(AstTriStateCheckBox.State.SELECTED);
        u.add(new AstTriStateCheckBox());
        u.add(t2);
        u.add(t3);
        return u;
    }

    private static JComponent demoSwitch() {
        JPanel p = vstack();
        AstSwitch on = new AstSwitch();
        on.setSelected(true);
        AstSwitch off = new AstSwitch();
        AstSwitch dis = new AstSwitch();
        dis.setEnabled(false);
        AstSwitch drag = new AstSwitch();
        drag.setDraggable(true);
        drag.setSelected(true);
        p.add(section(AstMessages.get("demo.switch.section"),
                row(null, on, lbl(AstMessages.get("demo.common.on")), off,
                        lbl(AstMessages.get("demo.common.off")), dis,
                        lbl(AstMessages.get("demo.common.disabled")), drag,
                        lbl(AstMessages.get("demo.switch.draggable")))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstSwitch 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstSwitch", new Supplier<JComponent>() {
            public JComponent get() { return switchCompareUnit(); }
        }));

        // ---- addItemListener 状态回显：MES 设备启停开关 ----
        final AstSwitch pump = new AstSwitch();
        final JLabel swEcho = lbl(AstMessages.get("demo.switch.stopped"));
        pump.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                swEcho.setText(pump.isSelected()
                        ? AstMessages.get("demo.switch.running") : AstMessages.get("demo.switch.stopped"));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.switch.tip"),
                row(null, pump, lbl(AstMessages.get("demo.switch.pump")), swEcho)));
        return p;
    }

    /** 明暗对照单元（AstSwitch 页）：开 / 关 / 禁用。 */
    private static JComponent switchCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstSwitch on = new AstSwitch();
        on.setSelected(true);
        AstSwitch dis = new AstSwitch();
        dis.setEnabled(false);
        u.add(on);
        u.add(new AstSwitch());
        u.add(dis);
        return u;
    }

    private static JComponent demoSlider() {
        JPanel p = vstack();
        AstSlider s1 = new AstSlider(0, 100, 40);
        AstSlider s2 = new AstSlider(0, 100, 70);
        s2.setEnabled(false);
        p.add(section(AstMessages.get("demo.slider.section"),
                row(null, fixed(s1, 220, 36), fixed(s2, 220, 36), lbl("0–100"))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstSlider 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstSlider", new Supplier<JComponent>() {
            public JComponent get() { return sliderCompareUnit(); }
        }));

        // ---- addChangeListener 拖动回显：高频回调只 setText，不做布局 ----
        final AstSlider liveSlider = new AstSlider(0, 100, 40);
        final JLabel sliderEcho = lbl(AstMessages.get("demo.slider.echo-init"));
        liveSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent e) {
                sliderEcho.setText(AstMessages.getFmt("demo.slider.echo", liveSlider.getValue()));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.slider.tip"),
                row(null, fixed(liveSlider, 220, 36), sliderEcho)));
        // ---- 高级交互（2026-10-23 二期）提示节 ----
        p.add(section(AstMessages.get("demo.slider.advint-title"),
                lbl(AstMessages.get("demo.slider.advint-hint"))));
        return p;
    }

    /** 明暗对照单元（AstSlider 页）：正常 / 禁用两枚滑块。 */
    private static JComponent sliderCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstSlider s = new AstSlider(0, 100, 40);
        AstSlider d = new AstSlider(0, 100, 70);
        d.setEnabled(false);
        u.add(fixed(s, 200, 36));
        u.add(fixed(d, 200, 36));
        return u;
    }

    private static JComponent demoRate() {
        JPanel p = vstack();
        AstRate r1 = new AstRate();
        r1.setValue(3f);
        AstRate r2 = new AstRate(5, true, 3.5f);
        AstRate r3 = new AstRate(5, false, 5f);
        r3.setReadOnly(true);
        AstRate r4 = new AstRate(5, false, 2f);
        r4.setSize(AstRate.SIZE_LARGE);
        p.add(section(AstMessages.get("demo.rate.section"),
                row(null, r1, r2, r3, lbl(AstMessages.get("demo.rate.readonly")), r4,
                        lbl(AstMessages.get("demo.rate.large")))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstRate()));
        p.add(ShowcaseSections.themeCompare("AstRate", new Supplier<JComponent>() {
            public JComponent get() { return rateCompareUnit(); }
        }));

        // ---- setValueListener 评分回显 ----
        final AstRate liveRate = new AstRate(5, true, 0f);
        final JLabel rateEcho = lbl(AstMessages.get("demo.rate.echo-init"));
        liveRate.setValueListener(new java.util.function.Consumer<Float>() {
            public void accept(Float v) { rateEcho.setText(AstMessages.getFmt("demo.rate.echo", v)); }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.rate.tip"),
                row(null, liveRate, rateEcho)));
        // ---- 高级交互（2026-10-23 二期）提示节 ----
        p.add(section(AstMessages.get("demo.rate.advint-title"),
                lbl(AstMessages.get("demo.rate.advint-hint"))));
        return p;
    }

    /** 明暗对照单元（AstRate 页）：整数 / 半星 / 只读三枚评分。 */
    private static JComponent rateCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstRate half = new AstRate(5, true, 3.5f);
        AstRate ro = new AstRate(5, false, 5f);
        ro.setReadOnly(true);
        u.add(new AstRate());
        u.add(half);
        u.add(ro);
        return u;
    }

    private static JComponent demoDatePicker() {
        JPanel p = vstack();
        AstDatePicker d1 = new AstDatePicker();
        AstDatePicker d2 = new AstDatePicker(LocalDate.now().plusDays(7));
        AstDatePicker d3 = new AstDatePicker();
        d3.setSize(AstDatePicker.SIZE_SMALL);
        p.add(section(AstMessages.get("demo.date-picker.section"),
                row(null, d1, d2, d3, lbl(AstMessages.get("demo.date-picker.open-hint")))
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 / 明暗对照 / 交互演示 ----
        p.add(ShowcaseSections.sizeTierRow(new AstDatePicker()));
        p.add(ShowcaseSections.themeCompare("AstDatePicker", new Supplier<JComponent>() {
            public JComponent get() { return datePickerCompareUnit(); }
        }));
        final JLabel dateEcho = lbl(AstMessages.get("demo.date-picker.not-selected"));
        AstDatePicker liveDp = new AstDatePicker();
        liveDp.setDateChangeListener(new java.util.function.Consumer<LocalDate>() {
            public void accept(LocalDate d) { dateEcho.setText(AstMessages.getFmt("demo.date-picker.selected", d)); }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.date-picker.tip"),
                row(null, liveDp, dateEcho)));

        // ---- 区间选择：setRangeMode 开关（开 = 起止两端日期）----
        final AstDatePicker rangeDp = new AstDatePicker();
        final AstSwitch rangeOn = new AstSwitch();
        rangeOn.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                rangeDp.setRangeMode(rangeOn.isSelected());
            }
        });
        p.add(section(AstMessages.get("demo.date-picker.range-section"),
                row(null, rangeDp, rangeOn, lbl(AstMessages.get("demo.date-picker.range-hint")))
        ));
        // ---- W1-2 快捷选项：区间 + 快捷列（点击即选区间并收起）----
        final AstDatePicker scDp = new AstDatePicker();
        scDp.setRangeMode(true);
        scDp.setShortcuts(AstDatePicker.DateShortcut.today(), AstDatePicker.DateShortcut.lastNDays(7),
                AstDatePicker.DateShortcut.lastNDays(30), AstDatePicker.DateShortcut.thisMonth());
        p.add(section(AstMessages.get("demo.datepicker.shortcut-section"),
                row(null, scDp, lbl(AstMessages.get("demo.datepicker.shortcut-hint")))
        ));
        // ---- 高级交互（2026-10-23 二期）提示节 ----
        p.add(section(AstMessages.get("demo.date-picker.advint-title"),
                lbl(AstMessages.get("demo.date-picker.advint-hint"))));
        return p;
    }

    /** 明暗对照单元（AstDatePicker 页）：默认 / 带初值两枚。 */
    private static JComponent datePickerCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        u.add(new AstDatePicker());
        u.add(new AstDatePicker(LocalDate.now().plusDays(7)));
        return u;
    }

    private static JComponent demoTimePicker() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.time-picker.section"),
                row(null, new AstTimePicker(true), new AstTimePicker(false),
                    lbl(AstMessages.get("demo.time-picker.open-hint")))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstTimePicker(true)));
        p.add(ShowcaseSections.themeCompare("AstTimePicker", new Supplier<JComponent>() {
            public JComponent get() { return timePickerCompareUnit(); }
        }));

        // ---- 区间模式：setRangeMode 开关 + setTimeRange 预置起止（白班时段）----
        final AstTimePicker shiftTp = new AstTimePicker(true);
        final AstSwitch tpRangeOn = new AstSwitch();
        tpRangeOn.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (tpRangeOn.isSelected()) {
                    shiftTp.setRangeMode(true);
                    shiftTp.setTimeRange(8, 0, 0, 17, 30, 0);
                } else {
                    shiftTp.setRangeMode(false);
                }
            }
        });
        // setTimeChangeListener 时间变化监听：点选列块后即时回显
        final AstTimePicker liveTp = new AstTimePicker(true);
        final JLabel tpEcho = lbl(AstMessages.get("demo.time-picker.not-selected"));
        liveTp.setTimeChangeListener(new java.util.function.Consumer<int[]>() {
            public void accept(int[] hms) {
                tpEcho.setText(AstMessages.getFmt("demo.time-picker.selected",
                        String.format("%02d:%02d:%02d", hms[0], hms[1], hms[2])));
            }
        });
        p.add(section(AstMessages.get("demo.time-picker.range-section"),
                row(null, shiftTp, tpRangeOn, lbl(AstMessages.get("demo.time-picker.range-hint"))),
                ShowcaseSections.interactionArea(AstMessages.get("demo.time-picker.tip"),
                    row(null, liveTp, tpEcho))
        ));
        return p;
    }

    /** 明暗对照单元（AstTimePicker 页）：含秒 / 不含秒两枚。 */
    private static JComponent timePickerCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        u.add(new AstTimePicker(true));
        u.add(new AstTimePicker(false));
        return u;
    }

    private static JComponent demoCalendar() {
        JPanel p = vstack();
        AstCalendar cal = new AstCalendar();
        java.util.Calendar now = java.util.Calendar.getInstance();
        cal.setSelected(now.get(java.util.Calendar.YEAR),
                now.get(java.util.Calendar.MONTH), now.get(java.util.Calendar.DAY_OF_MONTH));
        p.add(section(AstMessages.get("demo.calendar.section"),
                row(null, cal)
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstCalendar 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstCalendar", new Supplier<JComponent>() {
            public JComponent get() { return calendarCompareUnit(); }
        }));

        // ---- setDateListener 点选回显：int[] = {年, 月(0 起), 日} ----
        final JLabel calEcho = lbl(AstMessages.get("demo.calendar.not-picked"));
        cal.setDateListener(new java.util.function.Consumer<int[]>() {
            public void accept(int[] ymd) {
                calEcho.setText(AstMessages.getFmt("demo.calendar.picked",
                        String.format("%d-%02d-%02d", ymd[0], ymd[1] + 1, ymd[2])));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.calendar.tip"),
                row(null, calEcho)));
        return p;
    }

    /** 明暗对照单元（AstCalendar 页）：默认选中今天的日历面板。 */
    private static JComponent calendarCompareUnit() {
        AstCalendar cal = new AstCalendar();
        java.util.Calendar now = java.util.Calendar.getInstance();
        cal.setSelected(now.get(java.util.Calendar.YEAR),
                now.get(java.util.Calendar.MONTH), now.get(java.util.Calendar.DAY_OF_MONTH));
        return cal;
    }

    private static JComponent demoCascader() {
        JPanel p = vstack();
        AstCascader.Option east = new AstCascader.Option(AstMessages.get("demo.region.east"));
        AstCascader.Option sh = new AstCascader.Option(AstMessages.get("demo.region.shanghai"));
        sh.addChild(new AstCascader.Option(AstMessages.get("demo.region.pudong")));
        sh.addChild(new AstCascader.Option(AstMessages.get("demo.region.xuhui")));
        east.addChild(sh);
        east.addChild(new AstCascader.Option(AstMessages.get("demo.region.hangzhou")));
        AstCascader.Option south = new AstCascader.Option(AstMessages.get("demo.region.south"));
        AstCascader.Option gz = new AstCascader.Option(AstMessages.get("demo.region.guangzhou"));
        gz.addChild(new AstCascader.Option(AstMessages.get("demo.region.tianhe")));
        south.addChild(gz);
        south.addChild(new AstCascader.Option(AstMessages.get("demo.city.shenzhen")));
        List<AstCascader.Option> opts = new ArrayList<AstCascader.Option>();
        opts.add(east);
        opts.add(south);
        p.add(section(AstMessages.get("demo.cascader.section"),
                row(null, new AstCascader(opts, 3), lbl(AstMessages.get("demo.cascader.pick-hint")))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstCascader(cascaderSampleOptions(), 3)));
        p.add(ShowcaseSections.themeCompare("AstCascader", new Supplier<JComponent>() {
            public JComponent get() { return cascaderCompareUnit(); }
        }));

        // ---- 多选级联 + 选择监听：叶级勾选多路径，路径实时回显 ----
        final AstCascader multiCas = new AstCascader(cascaderSampleOptions(), 3);
        multiCas.setMultiple(true);
        final JLabel casEcho = lbl(AstMessages.get("demo.cascader.not-checked"));
        multiCas.setSelectionListener(new java.util.function.Consumer<List<String>>() {
            public void accept(List<String> path) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < path.size(); i++) {
                    if (i > 0) sb.append(" / ");
                    sb.append(path.get(i));
                }
                casEcho.setText(AstMessages.getFmt("demo.cascader.path", sb.toString()));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.cascader.tip"),
                row(null, multiCas, casEcho)));
        return p;
    }

    /** 级联样例数据（华东/华南两级树）：档位行与对照单元各自新建，避免共享 Option 树。 */
    private static List<AstCascader.Option> cascaderSampleOptions() {
        AstCascader.Option east = new AstCascader.Option(AstMessages.get("demo.region.east"));
        AstCascader.Option sh = new AstCascader.Option(AstMessages.get("demo.region.shanghai"));
        sh.addChild(new AstCascader.Option(AstMessages.get("demo.region.pudong")));
        east.addChild(sh);
        east.addChild(new AstCascader.Option(AstMessages.get("demo.region.hangzhou")));
        AstCascader.Option south = new AstCascader.Option(AstMessages.get("demo.region.south"));
        AstCascader.Option gz = new AstCascader.Option(AstMessages.get("demo.region.guangzhou"));
        gz.addChild(new AstCascader.Option(AstMessages.get("demo.region.tianhe")));
        south.addChild(gz);
        List<AstCascader.Option> opts = new ArrayList<AstCascader.Option>();
        opts.add(east);
        opts.add(south);
        return opts;
    }

    /** 明暗对照单元（AstCascader 页）：三级级联选择器。 */
    private static JComponent cascaderCompareUnit() {
        return new AstCascader(cascaderSampleOptions(), 3);
    }

    /** 树形选择页（AstTreeSelect）：区域树单选（选中即关）+ 尺寸档位/明暗对照 + filterable 回显。 */
    private static JComponent demoTreeSelect() {
        JPanel p = vstack();
        // ① 基本用法：区域树单选，默认预选一条三级路径展示触发框路径显示
        AstTreeSelect ts = new AstTreeSelect(treeSelectSampleRoot());
        ts.setPlaceholder(AstMessages.get("demo.tree-select.placeholder"));
        ts.setSelectedPath(AstMessages.get("demo.region.east") + "/" + AstMessages.get("demo.region.shanghai")
                + "/" + AstMessages.get("demo.region.pudong"));
        p.add(section(AstMessages.get("demo.tree-select.section"),
                row(null, ts, lbl(AstMessages.get("demo.cascader.pick-hint")))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位（高 40/32/28）/ 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstTreeSelect(treeSelectSampleRoot())));
        p.add(ShowcaseSections.themeCompare("AstTreeSelect", new Supplier<JComponent>() {
            public JComponent get() { return treeSelectCompareUnit(); }
        }));

        // ② filterable：弹层顶部搜索框实时过滤（匹配节点的祖先保持可见），选中路径回显
        final AstTreeSelect fts = new AstTreeSelect(treeSelectSampleRoot());
        fts.setFilterable(true);
        fts.setPlaceholder(AstMessages.get("demo.tree-select.placeholder"));
        final JLabel tsEcho = lbl(AstMessages.get("demo.tree-select.none"));
        fts.setSelectionListener(new Consumer<String>() {
            public void accept(String path) {
                tsEcho.setText(path.isEmpty()
                        ? AstMessages.get("demo.tree-select.none")
                        : AstMessages.getFmt("demo.tree-select.selected", path));
            }
        });
        p.add(section(AstMessages.get("demo.tree-select.filter-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.tree-select.hint"),
                        row(null, fts, tsEcho))
        ));
        return p;
    }

    /** 树形选择样例数据（华东三级区域树）：各演示组件独立新建，避免共享 Node 树。 */
    private static AstTreeSelect.Node treeSelectSampleRoot() {
        AstTreeSelect.Node east = new AstTreeSelect.Node(AstMessages.get("demo.region.east"));
        AstTreeSelect.Node sh = new AstTreeSelect.Node(AstMessages.get("demo.region.shanghai"));
        sh.addChild(new AstTreeSelect.Node(AstMessages.get("demo.region.pudong")));
        sh.addChild(new AstTreeSelect.Node(AstMessages.get("demo.region.xuhui")));
        east.addChild(sh);
        east.addChild(new AstTreeSelect.Node(AstMessages.get("demo.region.hangzhou")));
        return east;
    }

    /** 明暗对照单元（AstTreeSelect 页）：预选三级路径的树形选择器。 */
    private static JComponent treeSelectCompareUnit() {
        AstTreeSelect unit = new AstTreeSelect(treeSelectSampleRoot());
        unit.setSelectedPath(AstMessages.get("demo.region.east") + "/" + AstMessages.get("demo.region.shanghai")
                + "/" + AstMessages.get("demo.region.pudong"));
        return unit;
    }

    private static JComponent demoTransfer() {
        JPanel p = vstack();
        List<AstTransfer.Item> items = new ArrayList<AstTransfer.Item>();
        String[] names = {AstMessages.get("demo.transfer.item-design"), AstMessages.get("demo.transfer.item-requirement"),
                AstMessages.get("demo.transfer.item-api"), AstMessages.get("demo.transfer.item-unit-test"),
                AstMessages.get("demo.transfer.item-deploy"), AstMessages.get("demo.transfer.item-monitor")};
        for (int i = 0; i < names.length; i++) items.add(new AstTransfer.Item("k" + i, names[i]));
        AstTransfer tr = new AstTransfer(items);
        tr.setTitles(AstMessages.get("demo.transfer.title-all"), AstMessages.get("demo.transfer.title-selected"));
        tr.setFilterable(true);
        tr.setSelectedKeys(Arrays.asList("k0", "k2"));
        p.add(section(AstMessages.get("demo.transfer.section"),
                row(null, tr)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstTransfer(transferSampleItems())));
        p.add(ShowcaseSections.themeCompare("AstTransfer", new Supplier<JComponent>() {
            public JComponent get() { return transferCompareUnit(); }
        }));

        // ---- setChangeListener 穿梭结果回显：回调只做轻量文本拼接 ----
        final AstTransfer liveTr = new AstTransfer(transferSampleItems());
        liveTr.setTitles(AstMessages.get("demo.transfer.title-todo"), AstMessages.get("demo.transfer.title-done"));
        final JLabel trEcho = lbl(AstMessages.getFmt("demo.transfer.selected-count", 0));
        liveTr.setChangeListener(new java.util.function.Consumer<List<AstTransfer.Item>>() {
            public void accept(List<AstTransfer.Item> items) {
                trEcho.setText(AstMessages.getFmt("demo.transfer.selected-count", items.size()));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.transfer.tip"),
                row(null, liveTr, trEcho)));
        // ---- 高级交互（2026-10-23 二期）：面板级三态全选头 ----------
        java.util.List<AstTransfer.Item> advItems = new java.util.ArrayList<AstTransfer.Item>();
        advItems.add(new AstTransfer.Item("a1", "CNC-500"));
        advItems.add(new AstTransfer.Item("a2", "CNC-800"));
        advItems.add(new AstTransfer.Item("a3", "EDM-200"));
        advItems.add(new AstTransfer.Item("a4", "WLM-100"));
        AstTransfer advTr = new AstTransfer(advItems);
        advTr.setSelectedKeys(java.util.Arrays.asList("a2", "a4"));
        advTr.setSelectAllEnabled(true);
        advTr.setPreferredSize(new Dimension(340, advTr.getPreferredSize().height));
        p.add(section(AstMessages.get("demo.transfer.advint-title"),
                lbl(AstMessages.get("demo.transfer.advint-hint")), advTr));
        return p;
    }

    /** 穿梭框样例数据：档位行与对照单元各自新建，避免共享 Item 列表。 */
    private static List<AstTransfer.Item> transferSampleItems() {
        List<AstTransfer.Item> items = new ArrayList<AstTransfer.Item>();
        String[] names = {AstMessages.get("demo.transfer.item-design"), AstMessages.get("demo.transfer.item-requirement"),
                AstMessages.get("demo.transfer.item-api"), AstMessages.get("demo.transfer.item-unit-test"),
                AstMessages.get("demo.transfer.item-deploy"), AstMessages.get("demo.transfer.item-monitor")};
        for (int i = 0; i < names.length; i++) items.add(new AstTransfer.Item("k" + i, names[i]));
        return items;
    }

    /** 明暗对照单元（AstTransfer 页）：可过滤 + 预选两列。 */
    private static JComponent transferCompareUnit() {
        AstTransfer tr = new AstTransfer(transferSampleItems());
        tr.setTitles(AstMessages.get("demo.transfer.title-all"), AstMessages.get("demo.transfer.title-selected"));
        tr.setFilterable(true);
        tr.setSelectedKeys(Arrays.asList("k0", "k2"));
        return tr;
    }

    private static JComponent demoForm() {
        JPanel p = vstack();
        final AstForm form = new AstForm();
        AstInput username = new AstInput(AstMessages.get("demo.form.username"));
        username.setColumns(16);
        form.addField(AstMessages.get("demo.form.label-username"), username, new AstForm.RequiredRule(), new AstForm.MinLengthRule(3));
        AstInput email = new AstInput(AstMessages.get("demo.float-field.email"));
        email.setColumns(16);
        form.addField(AstMessages.get("demo.form.label-email"), email, new AstForm.RequiredRule(), new AstForm.EmailRule());
        final JLabel echo = lbl(AstMessages.get("demo.form.echo-init"));
        AstButton validate = new AstButton(AstMessages.get("demo.form.validate"), AstButton.Type.PRIMARY, false);
        validate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                echo.setText(form.validateForm() ? AstMessages.get("demo.form.pass")
                        : AstMessages.getFmt("demo.form.fail", form.getErrors()));
            }
        });
        p.add(section(AstMessages.get("demo.form.section"),
                row(null, form, validate, echo)
        ));

        // ---- 异步校验（M2-8）：同步规则先行，后台 120ms 模拟查重（admin 已占用）----
        final AstForm asyncForm = new AstForm();
        final AstInput asyncUser = new AstInput(AstMessages.get("demo.form.async-label"));
        asyncUser.setColumns(14);
        asyncForm.addField(AstMessages.get("demo.form.async-label"), asyncUser,
                new AstForm.RequiredRule(), new AstForm.MinLengthRule(3),
                new AstForm.AsyncRule(new AstForm.AsyncRule.Checker() {
                    public String check(String value, String fieldLabel) {
                        try { Thread.sleep(120); }   // 模拟远程查重往返（后台线程）
                        catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                        return "admin".equals(value)
                                ? AstMessages.get("demo.form.async-echo-taken") : null;
                    }
                }));
        final JLabel asyncEcho = lbl(AstMessages.get("demo.form.async-hint"));
        AstButton asyncBtn = new AstButton(AstMessages.get("demo.form.validate"), AstButton.Type.PRIMARY, false);
        asyncBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                asyncEcho.setText(AstMessages.get("demo.form.async-hint"));
                asyncForm.validateFormAsync(new java.util.function.Consumer<Boolean>() {
                    public void accept(Boolean ok) {
                        asyncEcho.setText(ok ? AstMessages.get("demo.form.async-echo-ok")
                                : AstMessages.getFmt("demo.form.fail", asyncForm.getErrors()));
                    }
                });
            }
        });
        p.add(section(AstMessages.get("demo.form.async-section"),
                row(null, asyncForm, asyncBtn, asyncEcho)
        ));

        // ---- 标签位置三态 + 一键还原：setLabelPosition(POS_*) / reset ----
        final AstSegmented posSeg = new AstSegmented();
        posSeg.addItem(AstMessages.get("demo.form.pos-left"));
        posSeg.addItem(AstMessages.get("demo.form.pos-top"));
        posSeg.addItem(AstMessages.get("demo.form.pos-right"));
        posSeg.setSelectedIndex(0);
        posSeg.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int index) {
                form.setLabelPosition(index == 0 ? AstForm.LabelPosition.LEFT
                        : index == 1 ? AstForm.LabelPosition.TOP : AstForm.LabelPosition.RIGHT);
            }
        });
        AstButton resetBtn = new AstButton(AstMessages.get("demo.form.reset"));
        resetBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { form.reset(); }
        });
        p.add(section(AstMessages.get("demo.form.pos-section"),
                row(null, posSeg, resetBtn, lbl(AstMessages.get("demo.form.pos-hint")))
        ));

        // ---- 三种校验规则：MaxLengthRule / RegexRule / TypeRule（报工录入样本）----
        final AstForm report = new AstForm();
        AstInput wo = new AstInput(AstMessages.get("demo.form.wo-placeholder"));
        wo.setColumns(14);
        report.addField(AstMessages.get("demo.form.label-wo"), wo, new AstForm.RequiredRule(),
                new AstForm.RegexRule("^WO-\\d{4}-\\d{3}$", AstMessages.get("demo.form.wo-rule")));
        AstInput param = new AstInput(AstMessages.get("demo.form.param-placeholder"));
        param.setColumns(14);
        report.addField(AstMessages.get("demo.form.label-param"), param, new AstForm.MaxLengthRule(8));
        AstInput qtyIn = new AstInput(AstMessages.get("demo.form.qty-placeholder"));
        qtyIn.setColumns(14);
        report.addField(AstMessages.get("demo.form.label-qty"), qtyIn, new AstForm.TypeRule(AstForm.TypeRule.Kind.NUMBER));
        AstInput dateIn = new AstInput(AstMessages.get("demo.form.date-placeholder"));
        dateIn.setColumns(14);
        report.addField(AstMessages.get("demo.form.label-date"), dateIn, new AstForm.TypeRule(AstForm.TypeRule.Kind.DATE));
        final JLabel ruleEcho = lbl(AstMessages.get("demo.form.rule-echo-init"));
        AstButton ruleBtn = new AstButton(AstMessages.get("demo.form.validate-report"), AstButton.Type.PRIMARY, false);
        ruleBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                ruleEcho.setText(report.validateForm() ? AstMessages.get("demo.form.report-pass")
                        : AstMessages.getFmt("demo.form.fail", report.getErrors()));
            }
        });
        p.add(section(AstMessages.get("demo.form.rules-section"),
                row(null, report, ruleBtn, ruleEcho)
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 + 明暗对照
        //     （交互演示省略：上方表单已带「校验」按钮与结果回显）----
        AstForm tierForm = new AstForm();
        AstInput tierUser = new AstInput(AstMessages.get("demo.form.username"));
        tierUser.setColumns(14);
        tierForm.addField(AstMessages.get("demo.form.label-username"), tierUser, new AstForm.RequiredRule());
        p.add(ShowcaseSections.sizeTierRow(tierForm));
        p.add(ShowcaseSections.themeCompare("AstForm", new Supplier<JComponent>() {
            public JComponent get() { return formCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstForm 页）：单字段表单 + 必填规则。 */
    private static JComponent formCompareUnit() {
        AstForm f = new AstForm();
        AstInput user = new AstInput(AstMessages.get("demo.form.username"));
        user.setColumns(14);
        f.addField(AstMessages.get("demo.form.label-username"), user, new AstForm.RequiredRule());
        return f;
    }

    private static JComponent demoTable() {
        JPanel p = vstack();

        // ---- 基础数据表：单击选中 / 列头排序 / 双击单元格编辑（2.0 语义）----
        // 表宽/列宽放大到页面可用宽（用户反馈 2026-09-27「明明还有空间，却以较小宽度省略文本」）：
        // 容器宽 860 ≈ 页面内容宽 948 减 section 内距后的可用级，列宽总和 856 相应加大，
        // 文字完整展示优先（列总和留 4px 余量防边缘 1px 横向滚动条）。下同。
        AstTable table = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-name"), 240),
                new AstTableColumn(AstMessages.get("demo.table.col-id"), 140, AstTable.Align.CENTER),
                new AstTableColumn(AstMessages.get("demo.table.col-dept"), 256),
                new AstTableColumn(AstMessages.get("demo.table.col-hire-date"), 220, AstTable.Align.CENTER),
        });
        String[] depts = {AstMessages.get("demo.table.dept-platform"), AstMessages.get("demo.table.dept-biz"),
                AstMessages.get("demo.table.dept-infra"), AstMessages.get("demo.table.dept-qa")};
        for (int i = 1; i <= 6; i++) {
            table.addRow(AstMessages.getFmt("demo.table.staff", i), 1000 + i, depts[i % depts.length], "2023-0" + (i % 9 + 1) + "-15");
        }
        fixed(table, 860, 190);
        p.add(section(AstMessages.get("demo.table.basic-section"),
                row(null, table),                       // 860 表独占一行（排版审查：表+提示同排撑宽 1227 出横向滚动）
                row(null, lbl(AstMessages.get("demo.table.basic-hint")))
        ));

        // ---- 列筛选 + 空状态：setFilter 按列包含匹配；筛到 0 行时 setEmptyComponent 显示于视口中央 ----
        final AstTable wo = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-wo"), 256),
                new AstTableColumn(AstMessages.get("demo.table.col-line"), 220, AstTable.Align.CENTER),
                new AstTableColumn(AstMessages.get("demo.table.col-plan-qty"), 200, AstTable.Align.RIGHT),
                new AstTableColumn(AstMessages.get("demo.table.col-defect"), 180, AstTable.Align.RIGHT),
        });
        final List<Object[]> woData = new ArrayList<Object[]>();
        woData.add(new Object[]{"WO-2609-018", AstMessages.get("demo.line.s2-cylinder"), 480, 4});
        woData.add(new Object[]{"WO-2609-019", AstMessages.get("demo.line.s1-head"), 240, 2});
        woData.add(new Object[]{"WO-2609-021", AstMessages.get("demo.line.s2-cylinder"), 120, 1});
        woData.add(new Object[]{"WO-2609-023", AstMessages.get("demo.line.s3-crank"), 360, 9});
        woData.add(new Object[]{"WO-2609-025", AstMessages.get("demo.line.s1-head"), 300, 3});
        woData.add(new Object[]{"WO-2609-027", AstMessages.get("demo.line.s2-cylinder"), 200, 5});
        wo.setRows(woData);
        wo.setEmptyComponent(new AstEmpty(AstMessages.get("demo.table.filter-empty")));
        fixed(wo, 860, 235);
        final JLabel filterEcho = lbl(AstMessages.get("demo.table.filter-hint"));
        final AstInput lineQuery = new AstInput(AstMessages.get("demo.table.line-query-placeholder"));
        lineQuery.setColumns(12);
        AstButton applyFilter = new AstButton(AstMessages.get("demo.table.apply-filter"), AstButton.Type.PRIMARY, false);
        applyFilter.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                String q = lineQuery.getText().trim();
                wo.setFilter(1, q);   // 空查询 = 清除该列条件（内核既有语义）
                filterEcho.setText(q.isEmpty()
                        ? AstMessages.getFmt("demo.table.filter-cleared", wo.getRowCount(), 6)
                        : AstMessages.getFmt("demo.table.filter-applied", q, wo.getRowCount(), 6));
            }
        });
        AstButton clearFilterBtn = new AstButton(AstMessages.get("demo.table.clear-filter"));
        clearFilterBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                wo.clearFilter();
                filterEcho.setText(AstMessages.getFmt("demo.table.filter-cleared-all", wo.getRowCount(), 6));
            }
        });
        p.add(section(AstMessages.get("demo.table.filter-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.table.filter-tip"),
                    row(null, wo),
                    row(AstMessages.get("demo.table.filter-row-label"), lineQuery, applyFilter, clearFilterBtn, filterEcho))
        ));

        // ---- 导出与复制：toTsv / copyTsvToClipboard / exportCsv 均按当前视图（排序 + 筛选后） ----
        final JLabel exportEcho = lbl(AstMessages.get("demo.table.export-hint"));
        AstButton copyTsv = new AstButton(AstMessages.get("demo.table.copy-tsv"), AstButton.Type.PRIMARY, false);
        copyTsv.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                wo.copyTsvToClipboard();
                exportEcho.setText(AstMessages.getFmt("demo.table.copied", wo.getRowCount(), wo.getColumnCount()));
            }
        });
        AstButton previewTsv = new AstButton(AstMessages.get("demo.table.preview-tsv"));
        previewTsv.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                String tsv = wo.toTsv();   // \t 分列、\r\n 分行，首行为叶子列标题
                exportEcho.setText(AstMessages.getFmt("demo.table.preview",
                        tsv.split("\r\n").length - 1, tsv.substring(0, tsv.indexOf('\r'))));
            }
        });
        AstButton exportCsvBtn = new AstButton(AstMessages.get("demo.table.export-csv"));
        exportCsvBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                try {
                    File csv = tempSampleFile(AstMessages.get("demo.table.export-csv-name"), 8);   // 已存在的目标文件，exportCsv 覆写
                    wo.exportCsv(csv);
                    exportEcho.setText(AstMessages.getFmt("demo.table.exported", wo.getRowCount(), csv.getName()));
                } catch (IOException ex) {
                    exportEcho.setText(AstMessages.getFmt("demo.common.export-failed", ex.getMessage()));
                }
            }
        });
        p.add(section(AstMessages.get("demo.table.export-section"),
                row(null, copyTsv, previewTsv, exportCsvBtn, exportEcho)
        ));

        // ---- 表尾合计行：SUM / AVG / COUNT 三聚合器注册（独立表尾组件，token 取色）----
        final AstTable sum = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.common.product"), 256),
                new AstTableColumn(AstMessages.get("demo.table.col-plan-qty"), 200, AstTable.Align.RIGHT),
                new AstTableColumn(AstMessages.get("demo.table.col-defect"), 200, AstTable.Align.RIGHT),
                new AstTableColumn(AstMessages.get("demo.table.col-rework"), 200, AstTable.Align.RIGHT),
        });
        sum.addRow(AstMessages.get("demo.product.gearbox-housing"), 480, 4, 1);
        sum.addRow(AstMessages.get("demo.product.hub-cover"), 240, 2, 0);
        sum.addRow(AstMessages.get("demo.product.knuckle"), 120, 1, 0);
        sum.addRow(AstMessages.get("demo.product.crankshaft"), 360, 9, 2);
        final AstSwitch summaryOn = new AstSwitch();
        summaryOn.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (summaryOn.isSelected()) {
                    sum.setSummary(0, AstTableModel.COUNT);   // 产品列计数 = 4（替换「合计」标签位）
                    sum.setSummary(1, AstTableModel.SUM);     // 计划数量求和 = 1200
                    sum.setSummary(2, AstTableModel.AVG);     // 不良数平均 = 4.0
                    sum.setSummary(3, AstTableModel.SUM);     // 返修数求和 = 3
                } else {
                    sum.clearSummary();
                }
            }
        });
        fixed(sum, 860, 205);
        p.add(section(AstMessages.get("demo.table.summary-section"),
                row(null, sum),
                row(null, lbl(AstMessages.get("table.summary.total")), summaryOn,
                    lbl(AstMessages.get("demo.table.summary-hint")))
        ));

        // ---- 合并单元格 + 行状态：setSpan 行/列合并（渲染语义）与 setRowStatus 整行着色 ----
        final AstTable plan = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-line"), 200),
                new AstTableColumn(AstMessages.get("demo.table.col-wo"), 220),
                new AstTableColumn(AstMessages.get("demo.table.col-route"), 316),
                new AstTableColumn(AstMessages.get("demo.table.col-qty"), 120, AstTable.Align.RIGHT),
        });
        final List<Object[]> planData = new ArrayList<Object[]>();
        planData.add(new Object[]{AstMessages.get("demo.line.s2-cylinder"), "WO-2609-018", "OP10→OP20→OP40", 480});
        planData.add(new Object[]{AstMessages.get("demo.line.s2-cylinder"), "WO-2609-021", "OP10→OP20", 120});
        planData.add(new Object[]{AstMessages.get("demo.line.s1-head"), "WO-2609-023", AstMessages.get("demo.table.route-outsourced"), 360});
        planData.add(new Object[]{AstMessages.get("demo.line.s1-head"), "WO-2609-025", "OP10", 300});
        plan.setRows(planData);
        final AstSwitch spanOn = new AstSwitch();
        spanOn.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (spanOn.isSelected()) {
                    plan.setSpan(0, 0, 2, 1);   // 产线列：S2 跨 2 行（行合并）
                    plan.setSpan(2, 0, 2, 1);   // 产线列：S1 跨 2 行
                    plan.setSpan(2, 2, 1, 2);   // 第 3 行工艺路线横向跨「数量」列（列合并）
                } else {
                    plan.getModel().clearSpans();   // 模型侧清 span（无门面清除口）
                    plan.setRows(planData);         // 门面写入口触发内核重算（span 存在性缓存门控）
                }
            }
        });
        final AstSwitch statusOn = new AstSwitch();
        statusOn.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                // 行状态按 raw 行号；DEFAULT 恢复无色（Status 枚举见 AstTableModel）
                plan.setRowStatus(1, statusOn.isSelected() ? AstTableModel.Status.WARNING : AstTableModel.Status.DEFAULT);
                plan.setRowStatus(2, statusOn.isSelected() ? AstTableModel.Status.INFO : AstTableModel.Status.DEFAULT);
                plan.setRowStatus(3, statusOn.isSelected() ? AstTableModel.Status.DANGER : AstTableModel.Status.DEFAULT);
            }
        });
        fixed(plan, 860, 170);
        p.add(section(AstMessages.get("demo.table.span-section"),
                row(null, plan),
                row(null, lbl(AstMessages.get("demo.table.span-label")), spanOn, lbl(AstMessages.get("demo.table.rowstatus-label")), statusOn,
                    lbl(AstMessages.get("demo.table.span-hint")))
        ));

        // ---- 多选：MULTIPLE 模式（Ctrl 单击勾选 / Shift 区间 / Ctrl+A 全选）----
        final AstTable pick = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-wo"), 300),
                new AstTableColumn(AstMessages.get("demo.common.product"), 300),
                new AstTableColumn(AstMessages.get("demo.table.col-qty"), 256, AstTable.Align.RIGHT),
        });
        pick.addRow("WO-2609-018", AstMessages.get("demo.product.gearbox-housing"), 480);
        pick.addRow("WO-2609-019", AstMessages.get("demo.product.hub-cover"), 240);
        pick.addRow("WO-2609-021", AstMessages.get("demo.product.knuckle"), 120);
        pick.addRow("WO-2609-023", AstMessages.get("demo.product.crankshaft"), 360);
        final AstSwitch multiOn = new AstSwitch();
        multiOn.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                pick.setSelectionMode(multiOn.isSelected()
                        ? AstTableModel.SelectionMode.MULTIPLE   // 切换模式清空当前选择（既有语义）
                        : AstTableModel.SelectionMode.SINGLE);
            }
        });
        final JLabel pickEcho = lbl(AstMessages.get("demo.table.multi-echo-init"));
        AstButton readPick = new AstButton(AstMessages.get("demo.table.read-multi"), AstButton.Type.PRIMARY, false);
        readPick.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int[] rows = pick.getSelectedRows();   // 数据视图行号口径（升序）
                pickEcho.setText(rows.length == 0 ? AstMessages.get("demo.table.no-selection")
                        : AstMessages.getFmt("demo.table.selected-rows", rows.length, Arrays.toString(rows)));
            }
        });
        fixed(pick, 860, 170);
        p.add(section(AstMessages.get("demo.table.multi-section"),
                row(null, pick),
                row(null, lbl(AstMessages.get("demo.table.multi-label")), multiOn, readPick, pickEcho)
        ));

        // ---- 行拖拽排序：setDragSortable 开启 + addRowDragListener 回调回显（Esc 取消还原）----
        final AstTable drag = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-wo"), 400),
                new AstTableColumn(AstMessages.get("demo.common.product"), 460),
        });
        drag.addRow("WO-2609-018", AstMessages.get("demo.product.gearbox-housing"));
        drag.addRow("WO-2609-019", AstMessages.get("demo.product.hub-cover"));
        drag.addRow("WO-2609-021", AstMessages.get("demo.product.knuckle"));
        drag.addRow("WO-2609-023", AstMessages.get("demo.product.crankshaft"));
        drag.setDragSortable(true);   // 排序/筛选激活时开启会被忽略（数据重排无意义）
        final JLabel dragEcho = lbl(AstMessages.get("demo.table.drag-echo-init"));
        drag.addRowDragListener(new AstTable.RowDragListener() {
            public void onRowDragged(int fromRaw, int toRaw) {
                dragEcho.setText(AstMessages.getFmt("demo.table.drag-moved", fromRaw, toRaw));
            }
        });
        fixed(drag, 860, 170);
        p.add(section(AstMessages.get("demo.table.drag-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.table.drag-tip"),
                    row(null, drag),
                    row(null, dragEcho))
        ));

        // ---- 冻结列 + 多级表头：Fixed.LEFT/RIGHT 元数据驱动内核冻结带；children 声明分组表头 ----
        AstTable frozen = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-wo"), 200, AstTable.Align.LEFT, false, AstTableColumn.Fixed.LEFT, null),
                new AstTableColumn(AstMessages.get("demo.table.col-actuals"), Arrays.asList(
                        new AstTableColumn(AstMessages.get("demo.table.col-plan-qty"), 180, AstTable.Align.RIGHT),
                        new AstTableColumn(AstMessages.get("demo.table.col-done-qty"), 180, AstTable.Align.RIGHT),
                        new AstTableColumn(AstMessages.get("demo.table.col-defect"), 160, AstTable.Align.RIGHT),
                        new AstTableColumn(AstMessages.get("demo.table.col-yield"), 200, AstTable.Align.RIGHT))),
                new AstTableColumn(AstMessages.get("demo.table.col-action"), 180, AstTable.Align.CENTER, false, AstTableColumn.Fixed.RIGHT, null),
        });
        frozen.addRow("WO-2609-018", 480, 472, 4, "98.3%", AstMessages.get("demo.table.op-dispatch"));
        frozen.addRow("WO-2609-019", 240, 236, 2, "99.2%", AstMessages.get("demo.table.op-pause"));
        frozen.addRow("WO-2609-021", 120, 120, 0, "100%", AstMessages.get("demo.table.op-done"));
        frozen.addRow("WO-2609-023", 360, 351, 9, "94.2%", AstMessages.get("demo.table.op-dispatch"));
        frozen.addRow("WO-2609-025", 300, 288, 3, "97.6%", AstMessages.get("demo.table.op-report"));
        fixed(frozen, 860, 240);
        p.add(section(AstMessages.get("demo.table.frozen-section"),
                row(null, frozen),
                row(null, lbl(AstMessages.get("demo.table.frozen-hint")))
        ));

        // ---- 行展开：setRowExpandText 按行返回详情文本，行首箭头切换（与树形模式互斥）----
        final String[] woDetails = {
                AstMessages.get("demo.table.detail-1"),
                AstMessages.get("demo.table.detail-2"),
                AstMessages.get("demo.table.detail-3"),
                AstMessages.get("demo.table.detail-4"),
        };
        AstTable expand = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-wo"), 300),
                new AstTableColumn(AstMessages.get("demo.common.product"), 320),
                new AstTableColumn(AstMessages.get("demo.table.col-qty"), 236, AstTable.Align.RIGHT),
        });
        String[] exProducts = {AstMessages.get("demo.product.gearbox-housing"), AstMessages.get("demo.product.hub-cover"),
                AstMessages.get("demo.product.knuckle"), AstMessages.get("demo.product.crankshaft")};
        int[] exQtys = {480, 240, 120, 360};
        for (int i = 0; i < woDetails.length; i++) {
            expand.addRow("WO-2609-0" + (18 + i), exProducts[i], exQtys[i]);
        }
        expand.setRowExpandText(new java.util.function.Function<Integer, String>() {
            public String apply(Integer rawRow) {
                return rawRow != null && rawRow >= 0 && rawRow < woDetails.length ? woDetails[rawRow] : "";
            }
        });
        fixed(expand, 860, 170);
        p.add(section(AstMessages.get("demo.table.expand-section"),
                row(null, expand),
                row(null, lbl(AstMessages.get("demo.table.expand-hint")))
        ));

        // ---- 单元格编辑器 + 脏行批提交：列元数据 editor(NUMBER/COMBO)；编辑提交写覆盖层即标脏 ----
        final AstTable edit = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-wo"), 200),
                new AstTableColumn(AstMessages.get("demo.table.col-done-qty"), 200, AstTable.Align.RIGHT)
                        .editor(AstTableColumn.EditorType.NUMBER),
                new AstTableColumn(AstMessages.get("demo.table.col-qc"), 216, AstTable.Align.CENTER)
                        .editor(AstTableColumn.EditorType.COMBO, new String[]{AstMessages.get("demo.table.qc-pass"),
                                AstMessages.get("demo.table.qc-rework"), AstMessages.get("demo.table.qc-scrap")}),
                new AstTableColumn(AstMessages.get("demo.table.col-remark"), 240),
        });
        edit.addRow("WO-2609-018", 472, AstMessages.get("demo.table.qc-pass"), AstMessages.get("demo.table.remark-first-article"));
        edit.addRow("WO-2609-019", 236, AstMessages.get("demo.table.qc-rework"), AstMessages.get("demo.table.remark-op20"));
        edit.addRow("WO-2609-021", 120, AstMessages.get("demo.table.qc-pass"), "—");
        edit.addRow("WO-2609-023", 356, AstMessages.get("demo.table.qc-rework"), AstMessages.get("demo.table.remark-scratch"));
        final JLabel dirtyEcho = lbl(AstMessages.get("demo.table.dirty-hint"));
        AstButton checkDirty = new AstButton(AstMessages.get("demo.table.check-dirty"));
        checkDirty.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int[] dirty = edit.getDirtyRows();   // 数据视图行号（升序；被筛选隐藏的脏行不出现）
                dirtyEcho.setText(dirty.length == 0 ? AstMessages.get("demo.table.no-dirty")
                        : AstMessages.getFmt("demo.table.dirty-rows", dirty.length, Arrays.toString(dirty)));
            }
        });
        AstButton commitDirty = new AstButton(AstMessages.get("demo.table.commit-dirty"), AstButton.Type.PRIMARY, false);
        commitDirty.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int n = edit.getDirtyRows().length;
                edit.commitDirtyRows();   // 遍历脏格经 CellEditListener 通知（库内回调）后清覆盖层与脏标记
                dirtyEcho.setText(n == 0 ? AstMessages.get("demo.table.nothing-commit")
                        : AstMessages.getFmt("demo.table.committed", n));
            }
        });
        AstButton discardDirty = new AstButton(AstMessages.get("demo.table.discard"));
        discardDirty.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                edit.discardDirtyRows();   // 清编辑覆盖层与脏标记，值回模型原值
                dirtyEcho.setText(AstMessages.get("demo.table.discarded"));
            }
        });
        fixed(edit, 860, 170);
        p.add(section(AstMessages.get("demo.table.dirty-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.table.dirty-tip"),
                    row(null, edit),
                    row(AstMessages.get("demo.table.dirty-row-label"), checkDirty, commitDirty, discardDirty, dirtyEcho))
        ));

        // ---- Excel 粘贴导入（同表）：聚焦后 Ctrl+V → TSV 矩形事务写入 → onPasted 聚合回调 ----
        final JLabel pasteEcho = lbl(AstMessages.get("demo.table.paste-hint"));
        edit.setPasteListener(new AstTable.PasteListener() {
            public void onPasted(int rowCount, int colCount, int firstRow, int lastRow) {
                pasteEcho.setText(AstMessages.getFmt("demo.table.pasted", rowCount, colCount, firstRow, lastRow));
            }
        });
        AstButton makeTsv = new AstButton(AstMessages.get("demo.table.make-tsv"), AstButton.Type.PRIMARY, false);
        makeTsv.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                String tsv = "WO-2609-099\t96\nWO-2609-100\t48";   // 对齐前两列（工单号 / 完工数量）
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
                        new java.awt.datatransfer.StringSelection(tsv), null);
                pasteEcho.setText(AstMessages.get("demo.table.tsv-made"));
            }
        });
        p.add(section(AstMessages.get("demo.table.paste-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.table.paste-tip"),
                    row(null, makeTsv, pasteEcho))
        ));

        // ---- 树形层级（V2 树表格）：BOM 三层——经 getModel().addRow(parentRaw, ...) 父行
        //      先行登记激活树模式，expandAll 默认展开，点击行首箭头可收起 / 展开 ----
        AstTable bom = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-material"), 356),
                new AstTableColumn(AstMessages.get("demo.table.col-spec"), 280),
                new AstTableColumn(AstMessages.get("demo.table.col-usage"), 220, AstTable.Align.RIGHT),
        });
        AstTableModel bomModel = bom.getModel();
        // 树形登记统一 addRow(parent, new Object[]{...}) 形式（与 addRow(Object...) 重载消歧）
        int bomRoot = bomModel.addRow(-1, new Object[]{AstMessages.get("demo.bom.assembly"), "—", "1"});
        int upper = bomModel.addRow(bomRoot, new Object[]{AstMessages.get("demo.bom.upper"), "XF-300-A", "1"});
        bomModel.addRow(upper, new Object[]{AstMessages.get("demo.bom.bearing-seat"), "ZC-62", "2"});
        bomModel.addRow(upper, new Object[]{AstMessages.get("demo.bom.gasket"), "MF-80", "1"});
        int lower = bomModel.addRow(bomRoot, new Object[]{AstMessages.get("demo.bom.lower"), "XF-300-B", "1"});
        bomModel.addRow(lower, new Object[]{AstMessages.get("demo.bom.drain-plug"), "FY-12", "1"});
        bomModel.addRow(bomRoot, new Object[]{AstMessages.get("demo.bom.gear-shaft"), "CL-35", "4"});
        bomModel.expandAll();
        fixed(bom, 860, 190);
        p.add(section(AstMessages.get("demo.table.tree-section"),
                row(null, bom)
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 + 明暗对照
        //     （交互演示省略：上方示例表格本身已可点行选中 / 列头排序）----
        AstTable tierTable = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-name"), 90),
                new AstTableColumn(AstMessages.get("demo.table.col-id"), 70, AstTable.Align.CENTER),
                new AstTableColumn(AstMessages.get("demo.table.col-dept"), 100),
        });
        for (int i = 1; i <= 3; i++) tierTable.addRow(AstMessages.getFmt("demo.table.staff", i), 2000 + i, AstMessages.get("demo.table.dept-platform"));
        fixed(tierTable, 280, 110);
        p.add(ShowcaseSections.sizeTierRow(tierTable));
        p.add(ShowcaseSections.themeCompare("AstTable", new Supplier<JComponent>() {
            public JComponent get() { return tableCompareUnit(); }
        }));
        // ---- 高级交互（2026-10-23 二期）：行双击 + 行级右键菜单 ----------
        AstTable advTbl = new AstTable(new AstTable.Column[]{
                new AstTable.Column("批次", 110), new AstTable.Column("状态", 90)});
        advTbl.addRow("LOT-3101", "加工中");
        advTbl.addRow("LOT-3102", "待检");
        advTbl.setPreferredSize(new Dimension(260, 110));
        advTbl.setRowDoubleClickListener(new java.util.function.Consumer<Integer>() {
            public void accept(Integer row) {
                if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                        AstMessages.get("demo.advint.dbl-prefix") + "行 " + row);
            }
        });
        advTbl.setRowContextMenuProvider(new java.util.function.Function<Integer, AstContextMenu>() {
            public AstContextMenu apply(Integer row) {
                AstContextMenu m = new AstContextMenu();
                m.addItem(AstMessages.get("demo.advint.menu-ctx-view") + " 行 " + row, new Runnable() {
                    public void run() { if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                            AstMessages.get("demo.advint.menu-ctx-view") + " 行 " + row); }
                });
                return m;
            }
        });
        p.add(section(AstMessages.get("demo.table.advint-title"),
                lbl(AstMessages.get("demo.table.advint-hint")), advTbl));
                // ---- W2-5：实时刷新行闪示（变化行渐隐 · 10 轮后自停——perf-idle 定数自熄）----
        final AstTable flashTable = new AstTable(new AstTableColumn[]{new AstTableColumn("设备", 140), new AstTableColumn("状态", 120)});
        flashTable.setRowFlashOnUpdate(true);
        final String[][] st = {{"CNC-01", "运行"}, {"CNC-02", "运行"}, {"CNC-03", "运行"}};
        final int[] tick = {0};
        final javax.swing.Timer ft = new javax.swing.Timer(1500, null);
        ft.addActionListener(new java.awt.event.ActionListener() {
            /** 每轮翻一行状态 → 差异行闪示；10 轮自停。 */
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int row = tick[0] % 3;
                st[row][1] = "运行".equals(st[row][1]) ? "待机" : "运行";
                java.util.List<Object[]> next = new java.util.ArrayList<Object[]>();
                for (String[] r : st) next.add(new Object[]{r[0], r[1]});
                tick[0]++;
                if (tick[0] >= 10) ft.stop();
                flashTable.setRows(next);
            }
        });
        ft.setInitialDelay(800); ft.start();
        flashTable.setRows(java.util.Arrays.<Object[]>asList(new Object[]{st[0][0], st[0][1]},
                new Object[]{st[1][0], st[1][1]}, new Object[]{st[2][0], st[2][1]}));
        p.add(section(AstMessages.get("demo.table.flash-section"),
                row(null, fixed(flashTable, 320, 140), lbl(AstMessages.get("demo.table.flash-hint")))
        ));
        return p;
    }

    /** 明暗对照单元（AstTable 页）：3 列 × 3 行小表。 */
    private static JComponent tableCompareUnit() {
        AstTable t2 = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-name"), 90),
                new AstTableColumn(AstMessages.get("demo.table.col-id"), 70, AstTable.Align.CENTER),
                new AstTableColumn(AstMessages.get("demo.table.col-dept"), 100),
        });
        for (int i = 1; i <= 3; i++) t2.addRow(AstMessages.getFmt("demo.table.staff", i), 2000 + i, AstMessages.get("demo.table.dept-platform"));
        fixed(t2, 280, 110);
        return t2;
    }

    // ---- MES 组件补齐批（描述列表 / 附件上传 / 右键菜单 / 扫码框 / 动态表单 / 向导 /
    //      报警面板 / 工单列表页；匿名内部类与 vstack/caption/row/lbl/fixed 助手同周边惯例） ----

    private static JComponent demoDescriptions() {
        JPanel p = vstack();
        AstDescriptions bordered = new AstDescriptions(3);
        bordered.setTitle(AstMessages.getFmt("demo.descriptions.wo", "WO-2609-018"));
        bordered.addItem(AstMessages.get("demo.common.product"), AstMessages.get("demo.product.gearbox-housing"));
        bordered.addItem(AstMessages.get("demo.descriptions.label-line"), AstMessages.get("demo.line.s2-cylinder"));
        bordered.addItem(AstMessages.get("demo.descriptions.label-status"), AstMessages.get("demo.status.processing"));
        bordered.addItem(AstMessages.get("demo.descriptions.label-plan"), AstMessages.getFmt("demo.descriptions.qty", "480"));
        bordered.addItem(AstMessages.get("demo.descriptions.label-done"), AstMessages.getFmt("demo.descriptions.qty", "352"));
        bordered.addItem(AstMessages.get("demo.descriptions.label-owner"), AstMessages.get("demo.person.chen"));
        bordered.addItem(AstMessages.get("demo.descriptions.label-remark"), AstMessages.get("demo.descriptions.remark"), 3);   // 跨三列
        AstDescriptions plain = new AstDescriptions(2);
        plain.setTitle(AstMessages.get("demo.descriptions.plain-title"));
        plain.setBorderVisible(false);
        plain.setLabelAlign(AstDescriptions.Align.RIGHT);
        plain.addItem(AstMessages.get("demo.descriptions.label-lot"), "LOT-2609-118");
        plain.addItem(AstMessages.get("demo.descriptions.label-charge"), AstMessages.get("demo.descriptions.ingot"));
        plain.addItem(AstMessages.get("demo.descriptions.label-melt"), "F-07");
        plain.addItem(AstMessages.get("demo.descriptions.label-inspector"), AstMessages.get("demo.person.lin"));
        JPanel pair = new JPanel(new GridLayout(1, 2, 16, 0));
        pair.setOpaque(false);
        pair.add(fixed(bordered, 560, 156));
        pair.add(fixed(plain, 340, 122));
        p.add(section(AstMessages.get("demo.descriptions.section"),
                pair,
                row(null, lbl(AstMessages.get("demo.descriptions.hint")))
        ));
        p.add(ShowcaseSections.themeCompare("AstDescriptions", new Supplier<JComponent>() {
            public JComponent get() {
                AstDescriptions d = new AstDescriptions(2);
                d.setTitle(AstMessages.getFmt("demo.descriptions.wo", "WO-2609-021"));
                d.addItem(AstMessages.get("demo.common.product"), AstMessages.get("demo.product.knuckle"));
                d.addItem(AstMessages.get("demo.descriptions.label-status"), AstMessages.get("demo.status.done"));
                d.addItem(AstMessages.get("demo.descriptions.label-done"), AstMessages.getFmt("demo.descriptions.qty", "120"));
                d.addItem(AstMessages.get("demo.descriptions.label-owner"), AstMessages.get("demo.person.wang"));
                return fixed(d, 380, 124);
            }
        }));
        return p;
    }

    /** 在临时目录创建有实际字节数的示例文件（addFiles 要求存在且为普通文件；deleteOnExit 兜底清理）。 */
    private static File tempSampleFile(String name, int size) {
        try {
            File f = File.createTempFile("swe-demo-", "-" + name);
            java.io.FileOutputStream out = new java.io.FileOutputStream(f);
            try { out.write(new byte[size]); } finally { out.close(); }
            f.deleteOnExit();
            return f;
        } catch (IOException e) {
            throw new RuntimeException("创建上传示例文件失败: " + name, e);
        }
    }

    private static JComponent demoUpload() {
        final AstUpload upload = new AstUpload();
        final String reportSampleName = AstMessages.get("demo.upload.file-report");   // 恒败样本名（随语言取键）
        // 模拟传输（业务实现 UploadHandler，本库零网络依赖）：每 120ms 随机步进上报进度，
        // 到 100 判定成败——「质检报告扫描件」模拟存储桶故障持续失败，供行内「重试」演示
        upload.setUploadHandler(new AstUpload.UploadHandler() {
            public void upload(final AstUpload.Item item, final AstUpload.Callback cb) {
                final boolean alwaysFail = item.getName().equals(reportSampleName);
                final javax.swing.Timer[] timer = {null};
                timer[0] = new javax.swing.Timer(120, new java.awt.event.ActionListener() {
                    private int pct;
                    public void actionPerformed(java.awt.event.ActionEvent ev) {
                        pct += 8 + java.util.concurrent.ThreadLocalRandom.current().nextInt(10);
                        if (pct >= 100) {
                            timer[0].stop();
                            cb.success();
                        } else if (alwaysFail && pct >= 60) {
                            timer[0].stop();
                            cb.failure(AstMessages.get("demo.upload.mock-failure"));
                        } else {
                            cb.progress(pct);
                        }
                    }
                });
                timer[0].start();
            }
        });
        // 预置 3 个真实临时文件入队（addFiles 要求文件存在）；取消/移除/重试均为面板行内交互
        upload.addFiles(tempSampleFile(AstMessages.get("demo.upload.file-drawing"), 64 * 1024),
                tempSampleFile(AstMessages.get("demo.upload.file-inspection"), 8 * 1024),
                tempSampleFile(reportSampleName, 96 * 1024));
        // ---- setLimit + setAcceptFilter（demo 补齐批 3；白名单 2026-09-29 扩宽）：
        //      上限 4——已预置 3 条，「再添加一个示例文件」首次点击入队成第 4 条，
        //      再点即触发「超限被拒」（addFiles 返回拒绝数，上方 echo 的超限分支就此激活）；
        //      类型过滤器对编程式追加/拖入统一生效，白名单外被静默忽略（不计拒绝数）。
        //      白名单曾仅 .pdf/.csv/.docx——用户实测选择/拖入常规文件全被静默吞掉（误报
        //      "没反应"）；扩宽为常见办公/图片/日志类型，演示"过滤"语义的同时不再吞常规文件。
        upload.setLimit(4);
        upload.setAcceptFilter(new java.io.FileFilter() {
            public boolean accept(File pathname) {
                String n = pathname.getName().toLowerCase();
                return n.endsWith(".pdf") || n.endsWith(".csv") || n.endsWith(".docx")
                        || n.endsWith(".txt") || n.endsWith(".md") || n.endsWith(".log")
                        || n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".gif")
                        || n.endsWith(".xlsx") || n.endsWith(".xls") || n.endsWith(".zip");
            }
        });
        final JLabel echo = lbl(" ");
        upload.addListener(new AstUpload.Listener() {
            public void onChanged(AstUpload.Item item) {
                echo.setText(AstMessages.getFmt("demo.upload.changed", item.getName(), item.getStatus(),
                        item.getStatus() == AstUpload.Item.Status.FAILED ? AstMessages.get("demo.upload.retry-hint") : ""));
            }
        });
        AstButton addMore = new AstButton(AstMessages.get("demo.upload.add-more"));
        addMore.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                int rejected = upload.addFiles(tempSampleFile(AstMessages.getFmt(
                        "demo.upload.file-change", System.currentTimeMillis() % 1000), 24 * 1024));
                echo.setText(rejected > 0 ? AstMessages.getFmt("demo.upload.limit-rejected", rejected)
                        : AstMessages.get("demo.upload.enqueued"));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.upload.section")));
        p.add(row(null, fixed(upload, 440, 200)));
        p.add(row(AstMessages.get("demo.common.ops"), addMore, echo,
                lbl(AstMessages.get("demo.upload.drag-hint"))));
        // ---- 类型过滤演示行：白名单外（如 .tmp）被静默忽略；白名单为常见办公/图片/日志/压缩类型 ----
        AstButton addTmp = new AstButton(AstMessages.get("demo.upload.add-tmp"));
        addTmp.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                int before = upload.getItems().size();
                upload.addFiles(tempSampleFile(AstMessages.getFmt(
                        "demo.upload.file-tmp", System.currentTimeMillis() % 1000), 4 * 1024));
                echo.setText(upload.getItems().size() == before
                        ? AstMessages.get("demo.upload.filtered")
                        : AstMessages.get("demo.upload.tmp-leak"));
            }
        });
        p.add(row(AstMessages.get("demo.upload.filter-row-label"), addTmp));
        p.add(row(null, lblWrap(AstMessages.get("demo.upload.limit-hint"))));   // 折行段落独占一行（排版审查：与按钮同排 848+按钮 撑宽出横向滚动）
        // ---- 队列摘要 API 演示行：getFileCount/getFailedCount/getFileNames 对账 +
        //      分号文件名往返——临时文件名注入分号（Windows 文件名允许 ';'，白名单 .pdf 放行），
        //      getFileNames 列表无损承载 vs getFormValue 分号串切分膨胀（有损边界就地可见）；
        //      摘要行本身（「N 个文件，M 个失败」）见 AstDynamicForm UPLOAD 字段 ----
        AstButton summary = new AstButton(AstMessages.get("demo.upload.summary-btn"));
        summary.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                upload.addFiles(tempSampleFile(AstMessages.getFmt(
                        "demo.upload.file-semicolon", System.currentTimeMillis() % 1000), 4 * 1024));
                StringBuilder names = new StringBuilder();
                for (String n : upload.getFileNames()) {
                    if (names.length() > 0) names.append(", ");
                    names.append(n);
                }
                echo.setText(AstMessages.getFmt("demo.upload.summary-echo",
                        upload.getFileCount(), upload.getFailedCount(),
                        names.toString(), upload.getFormValue()));
            }
        });
        p.add(row(AstMessages.get("demo.upload.summary-row-label"), summary,
                lbl(AstMessages.get("demo.upload.summary-hint"))));
        return p;
    }

    private static JComponent demoContextMenu() {
        final AstTable table = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-wo"), 256),
                new AstTableColumn(AstMessages.get("demo.common.product"), 256),
                new AstTableColumn(AstMessages.get("demo.table.col-qty"), 160, AstTable.Align.RIGHT),
                new AstTableColumn(AstMessages.get("demo.contextmenu.col-status"), 184, AstTable.Align.CENTER),
        });
        table.addRow("WO-2609-018", AstMessages.get("demo.product.gearbox-housing"), 480, AstMessages.get("demo.status.processing"));
        table.addRow("WO-2609-019", AstMessages.get("demo.product.hub-cover"), 240, AstMessages.get("demo.status.pending"));
        table.addRow("WO-2609-021", AstMessages.get("demo.product.knuckle"), 120, AstMessages.get("demo.status.done"));
        final JLabel echo = lbl(AstMessages.get("demo.contextmenu.hint"));
        final AstContextMenu menu = new AstContextMenu();
        menu.addItem(AstMessages.get("demo.contextmenu.copy-row"), new Runnable() {
            public void run() {
                int r = table.getSelectedRow();
                if (r < 0) return;
                StringBuilder sb = new StringBuilder();
                for (int c = 0; c < table.getColumnCount(); c++) sb.append(table.getValueAt(r, c)).append('\t');
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
                        new java.awt.datatransfer.StringSelection(sb.toString()), null);
                echo.setText(AstMessages.getFmt("demo.contextmenu.copied", r + 1, table.getValueAt(r, 0)));
            }
        });
        menu.addItem(AstMessages.get("demo.contextmenu.export-csv"), new Runnable() {
            public void run() {
                int r = table.getSelectedRow();
                echo.setText(r >= 0 ? AstMessages.getFmt("demo.contextmenu.exported", table.getValueAt(r, 0))
                        : AstMessages.get("demo.contextmenu.no-row"));
            }
        });
        menu.addItem(AstMessages.get("demo.contextmenu.view-route"), new Runnable() {
            public void run() { echo.setText(AstMessages.get("demo.contextmenu.route-opened")); }
        });
        menu.addItem(AstMessages.get("demo.contextmenu.dispatch"), null, false);   // 禁用项：可见、灰、不可触发
        menu.addDivider();
        menu.addItemDanger(AstMessages.get("demo.contextmenu.scrap"), new Runnable() {
            public void run() { echo.setText(AstMessages.get("demo.contextmenu.scrapped")); }
        });
        table.setContextMenu(menu);
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.contextmenu.section")));
        p.add(row(null, fixed(table, 860, 120)));
        p.add(row(null, echo));
        return p;
    }

    private static JComponent demoScanField() {
        final java.text.SimpleDateFormat timeFmt = new java.text.SimpleDateFormat("HH:mm:ss");
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.scanfield.section")));
        final AstScanField scan = new AstScanField(AstMessages.get("demo.scanfield.placeholder"));
        scan.setColumns(34);
        final AstTable log = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.scanfield.col-barcode"), 380),
                new AstTableColumn(AstMessages.get("demo.scanfield.col-verdict"), 240, AstTable.Align.CENTER),
                new AstTableColumn(AstMessages.get("demo.scanfield.col-time"), 236, AstTable.Align.CENTER),
        });
        log.addRow("LOT-2609-116", "OK", timeFmt.format(new java.util.Date()));
        log.addRow("LOT-2609-117", "NG", timeFmt.format(new java.util.Date()));
        // 回车提交回调（EDT）：解析「条码|判定」，无「|」按待检入账
        scan.setScanListener(new java.util.function.Consumer<String>() {
            public void accept(String code) {
                String lot = code;
                String verdict = AstMessages.get("demo.scanfield.pending");
                int sep = code.indexOf('|');
                if (sep > 0) {
                    lot = code.substring(0, sep);
                    verdict = code.substring(sep + 1).trim().toUpperCase();
                }
                log.addRow(lot, verdict, timeFmt.format(new java.util.Date()));
            }
        });
        p.add(row(null, scan));
        p.add(row(null, fixed(log, 860, 130)));
        p.add(row(null, lbl(AstMessages.get("demo.scanfield.dedup-hint"))));
        return p;
    }

    private static JComponent demoBarcode() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.barcode.section")));
        // 批次条码（默认 X=2）：设备铭牌 / 标签打印区实景
        final AstBarcode lot = new AstBarcode("LOT-2609-118");
        lot.setBarHeight(48);
        // 序列号条码（X=3 + 高条）：演示模块宽/条高两档调参（越界值 IAE）
        final AstBarcode sn = new AstBarcode("SN-20261007-001");
        sn.setModuleWidth(3);
        sn.setBarHeight(64);
        JPanel cards = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 24, 8));
        cards.setOpaque(false);
        cards.add(lot);
        cards.add(sn);
        p.add(row(null, cards));
        p.add(row(null, lbl(AstMessages.get("demo.barcode.hint"))));
        return p;
    }

    private static JComponent demoQrCode() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.qrcode.section")));
        // 追溯链接（默认纠错 M，版本自选——39 字节 → v3）：扫码进批次详情页
        final AstQrCode url = new AstQrCode("https://mes.example.com/lot/LOT-2609-118");
        // 序列号高纠错 H（≈30% 可恢复——标签磨损场景）+ 小模块像素
        final AstQrCode sn = new AstQrCode("SN-20261007-001", AstQrCode.EcLevel.H);
        sn.setModuleWidth(3);
        JPanel cards = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 32, 8));
        cards.setOpaque(false);
        cards.add(url);
        cards.add(sn);
        p.add(row(null, cards));
        p.add(row(null, lbl(AstMessages.get("demo.qrcode.hint"))));
        return p;
    }

    private static JComponent demoDynamicForm() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.dynamicform.section")));
        final AstDynamicForm form = new AstDynamicForm();
        form.addFieldSpec(new AstDynamicForm.FieldSpec(AstMessages.get("demo.dynamicform.inspector"), AstDynamicForm.InputType.TEXT)
                .required(true).defaultValue(AstMessages.get("demo.person.chen")));
        form.addFieldSpec(new AstDynamicForm.FieldSpec(AstMessages.get("demo.dynamicform.cabinet"), AstDynamicForm.InputType.SELECT)
                .options(AstMessages.get("demo.dynamicform.cabinet-a1"), AstMessages.get("demo.dynamicform.cabinet-a2"),
                        AstMessages.get("demo.dynamicform.power-b1")).required(true));
        form.addFieldSpec(new AstDynamicForm.FieldSpec(AstMessages.get("demo.dynamicform.seal"), AstDynamicForm.InputType.CHECKBOX)
                .required(true));
        // FieldSpec.regex()：schema 级正则校验钩子（build 时编译为 RegexRule）
        form.addFieldSpec(new AstDynamicForm.FieldSpec(AstMessages.get("demo.dynamicform.related-wo"), AstDynamicForm.InputType.TEXT)
                .regex("^WO-\\d{4}-\\d{3}$"));
        form.addFieldSpec(new AstDynamicForm.FieldSpec(AstMessages.get("demo.dynamicform.voltage"), AstDynamicForm.InputType.NUMBER)
                .defaultValue("0"));
        form.addFieldSpec(new AstDynamicForm.FieldSpec(AstMessages.get("demo.dynamicform.date"), AstDynamicForm.InputType.DATE)
                .defaultValue(java.time.LocalDate.now().toString()));
        form.build();   // 构建期一次性展开（等价逐个 addField + 内建规则）
        final JLabel echo = lbl(AstMessages.get("demo.dynamicform.echo-init"));
        AstButton submit = new AstButton(AstMessages.get("demo.dynamicform.submit"), AstButton.Type.PRIMARY, false);
        submit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (form.validateForm()) {
                    echo.setText(AstMessages.getFmt("demo.dynamicform.submitted",
                            ((AstSelect) form.getField(AstMessages.get("demo.dynamicform.cabinet"))).getFormValue()));
                } else {
                    echo.setText(AstMessages.getFmt("demo.form.fail", form.getErrors()));
                }
            }
        });
        p.add(row(null, form, submit, echo));
        return p;
    }

    private static JComponent demoWizard() {
        final AstWizard wizard = new AstWizard();
        // 步骤一：安全确认——两项未勾齐时校验器阻止下一步，并覆写 validateMessage()
        // 走定制文案通道（i18n 键 demo.wizard.step-error）：错误行在按钮栏上方展示
        // 该文案 + 抖动，下一步成功或回退时收起；不覆写则兜底 wizard.validation-failed
        JPanel step1 = new JPanel(new GridLayout(0, 1));
        step1.setOpaque(false);
        final AstCheckbox locked = new AstCheckbox(AstMessages.get("demo.wizard.loto"));
        final AstCheckbox powered = new AstCheckbox(AstMessages.get("demo.wizard.powered"));
        step1.add(locked);
        step1.add(powered);
        // 步骤二：点检作业
        JPanel step2 = new JPanel(new GridLayout(0, 1));
        step2.setOpaque(false);
        step2.add(new AstCheckbox(AstMessages.get("demo.wizard.rail")));
        step2.add(new AstCheckbox(AstMessages.get("demo.wizard.screw")));
        step2.add(new AstCheckbox(AstMessages.get("demo.wizard.door")));
        final AstInput remark = new AstInput(AstMessages.get("demo.wizard.remark"));
        remark.setColumns(24);
        step2.add(remark);
        // 步骤三：确认提交
        JPanel step3 = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        step3.setOpaque(false);
        step3.add(lbl(AstMessages.get("demo.wizard.confirm-text")));
        wizard.addStep(AstMessages.get("demo.wizard.step-safety"), step1, new AstWizard.StepValidator() {
            public boolean validateStep() { return locked.isSelected() && powered.isSelected(); }

            @Override public String validateMessage() {   // 定制错误行文案（default 方法兼容扩展）
                return AstMessages.get("demo.wizard.step-error");
            }
        });
        wizard.addStep(AstMessages.get("demo.wizard.step-inspect"), step2);
        wizard.addStep(AstMessages.get("demo.wizard.step-confirm"), step3);
        final JLabel echo = lbl(" ");
        wizard.setFinishAction(new Runnable() {
            public void run() { echo.setText(AstMessages.get("demo.wizard.done")); }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.wizard.section")));
        p.add(row(null, fixed(wizard, 640, 260)));
        p.add(row(null, echo, lbl(AstMessages.get("demo.wizard.hint"))));
        return p;
    }

    private static JComponent demoAlarmPanel() {
        final AstAlarmPanel panel = new AstAlarmPanel();
        long now = System.currentTimeMillis();
        // 种子报警：未确认 CRITICAL 在前并呼吸；同级时间倒序（新在前）
        panel.addAlarm(AstAlarmPanel.AlarmLevel.CRITICAL, AstMessages.get("demo.alarm.furnace"), now - 3600_000L);
        panel.addAlarm(AstAlarmPanel.AlarmLevel.CRITICAL, AstMessages.get("demo.alarm.air"), now - 1200_000L);
        panel.addAlarm(AstAlarmPanel.AlarmLevel.WARNING, AstMessages.get("demo.alarm.tool-life"), now - 1800_000L);
        panel.addAlarm(AstAlarmPanel.AlarmLevel.INFO, AstMessages.get("demo.alarm.stocked"), now - 600_000L);
        final JLabel echo = lbl(" ");
        panel.setAlarmListener(new AstAlarmPanel.AlarmListener() {
            public void onAdd(long alarmId, AstAlarmPanel.AlarmLevel level) { }
            public void onAcknowledge(long alarmId, AstAlarmPanel.AlarmLevel level) {
                echo.setText(AstMessages.getFmt("demo.alarm.acked", alarmId));
            }
            public void onRemove(long alarmId, AstAlarmPanel.AlarmLevel level) {
                echo.setText(AstMessages.getFmt("demo.alarm.removed", alarmId));
            }
        });
        final long[] lastId = {0};
        AstButton addBtn = new AstButton(AstMessages.get("demo.alarm.add"));
        addBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                lastId[0] = panel.addAlarm(AstAlarmPanel.AlarmLevel.WARNING,
                        AstMessages.getFmt("demo.alarm.new-alarm", new java.text.SimpleDateFormat("HH:mm:ss")
                                .format(new java.util.Date())),
                        System.currentTimeMillis());
            }
        });
        AstButton removeBtn = new AstButton(AstMessages.get("demo.alarm.remove-last"));
        removeBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                if (lastId[0] > 0) panel.removeAlarm(lastId[0]);
            }
        });
        AstButton ackAllBtn = new AstButton(AstMessages.get("demo.alarm.ack-all"));
        ackAllBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                panel.acknowledgeAll();
                echo.setText(AstMessages.getFmt("demo.alarm.acked-all", panel.getUnacknowledgedCount()));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.alarm.section")));
        p.add(row(null, fixed(panel, 420, 300)));
        p.add(row(AstMessages.get("demo.common.ops"), addBtn, removeBtn, ackAllBtn, echo,
                lbl(AstMessages.get("demo.alarm.row-hint"))));
        return p;
    }

    /** 工单列表页（AstListPage 模板实景）：AstGrid 筛选 + 工具行 + 5 列工单表 + bind 真实翻页。 */
    private static JComponent demoListPage() {
        final AstTable table = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-wo"), 200),
                new AstTableColumn(AstMessages.get("demo.common.product"), 200),
                new AstTableColumn(AstMessages.get("demo.table.col-line"), 160),
                new AstTableColumn(AstMessages.get("demo.table.col-qty"), 120, AstTable.Align.RIGHT),
                new AstTableColumn(AstMessages.get("demo.contextmenu.col-status"), 160, AstTable.Align.CENTER),
        });
        List<Object[]> allRows = new ArrayList<Object[]>();     // 26 行循环生成
        String[] prods = {AstMessages.get("demo.product.gearbox-housing"), AstMessages.get("demo.product.hub-cover"),
                AstMessages.get("demo.product.knuckle"), AstMessages.get("demo.product.brake-caliper")};
        String[] lines = {AstMessages.get("demo.line.s1-head"), AstMessages.get("demo.line.s2-cylinder"),
                AstMessages.get("demo.line.s3-crank")};
        String[] states = {AstMessages.get("demo.status.pending"), AstMessages.get("demo.status.processing"),
                AstMessages.get("demo.status.done"), AstMessages.get("demo.status.paused")};
        for (int i = 1; i <= 26; i++) {
            allRows.add(new Object[]{String.format("WO-2609-%03d", i),
                    prods[i % prods.length], lines[i % lines.length],
                    40 * i + 80, states[i % states.length]});
        }
        // 筛选区：AstGrid(2)，操作行跨两列（查询/重置动作由业务承载，模板只管布局——同布局页惯例）
        AstGrid filter = new AstGrid(2);
        AstRow kw = new AstRow(Space.SM);
        kw.add(lbl(AstMessages.get("demo.filter.keywords")));
        AstInput kwInput = new AstInput(AstMessages.get("demo.listpage.kw-placeholder"));
        kwInput.setColumns(16);
        kw.add(kwInput);
        filter.add(kw);
        AstRow st = new AstRow(Space.SM);
        st.add(lbl(AstMessages.get("demo.filter.status")));
        st.add(new AstSelect(new String[]{AstMessages.get("demo.filter.all"), AstMessages.get("demo.status.pending"),
                AstMessages.get("demo.status.processing"), AstMessages.get("demo.status.done"),
                AstMessages.get("demo.status.paused")}));
        filter.add(st);
        AstRow ops = new AstRow(Space.SM);
        ops.add(new AstButton(AstMessages.get("demo.filter.search"), AstButton.Type.PRIMARY, false));
        ops.add(new AstButton(AstMessages.get("demo.filter.reset")));
        filter.add(ops, 2);
        // 工具行：主操作居左，「刷新」推到行尾
        AstRow toolbarRow = new AstRow();
        toolbarRow.add(new AstButton(AstMessages.get("demo.listpage.new-wo"), AstButton.Type.PRIMARY, false));
        toolbarRow.add(new AstButton(AstMessages.get("demo.listpage.batch-dispatch")));
        toolbarRow.add(AstSpace.hglue(), AstRow.FILL);
        toolbarRow.add(new AstButton(AstMessages.get("demo.common.refresh")));
        AstPagination pager = new AstPagination(26, 8, 1);     // 26 ÷ 8/页 = 4 页
        AstListPage page = new AstListPage();
        page.setFilter(filter);
        page.setToolbar(toolbarRow);
        page.setTable(table);
        page.setPagination(pager);
        AstListPage.bind(table, pager, allRows, 8);             // 翻页回调真实切片灌表
        fixed(page, 860, 470);
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.listpage.section")));
        p.add(row(null, page));
        return p;
    }

    /**
     * 聚合组件页（AstCrudPage 三通道工作台，组合层 composite 包）：
     * 内存模式物料清单（setData 全量 + 前端切片）+ 「切异步模式」内置示例 DataLoader
     * （80ms 模拟延迟 / 「模拟一次加载失败」触发 load-error Notification）+
     * FilterBar 声明筛选（物料名称 TEXT + 类型 SELECT + 更新日期 DATE）+
     * CRUD 三通道（onCreate → FormDialog 新增 / setRowEditor → 双击回填编辑 /
     * setDeleteConfirm → 勾选删除确认）+ 单元格编辑脏条（提交/放弃）+
     * 「列设置」开关（V2-1 setColumnPanelEnabled：工具栏列显示面板，勾掉列即时隐藏）。
     */
    private static JComponent demoCrudPage() {
        final String colCode = AstMessages.get("demo.crudpage.col-code");
        final String colName = AstMessages.get("demo.crudpage.col-name");
        final String colType = AstMessages.get("demo.crudpage.col-type");
        final String colQty = AstMessages.get("demo.crudpage.col-qty");
        final String colDate = AstMessages.get("demo.crudpage.col-date");
        final String[] mats = {AstMessages.get("demo.crudpage.mat-1"), AstMessages.get("demo.crudpage.mat-2"),
                AstMessages.get("demo.crudpage.mat-3"), AstMessages.get("demo.crudpage.mat-4"),
                AstMessages.get("demo.crudpage.mat-5"), AstMessages.get("demo.crudpage.mat-6")};
        final String[] types = {AstMessages.get("demo.crudpage.type-raw"), AstMessages.get("demo.crudpage.type-std"),
                AstMessages.get("demo.crudpage.type-aux"), AstMessages.get("demo.crudpage.type-spare")};
        // 共享数据源：内存全量 = loader 模拟服务端（增删改两模式共用一份清单；loader 快照读、EDT 写，synchronized 防竞态）
        final List<Object[]> rows = new ArrayList<Object[]>();
        for (int i = 1; i <= 23; i++) {
            rows.add(new Object[]{String.format("M-%03d", i), mats[i % mats.length], types[i % types.length],
                    40 * i + 60, LocalDate.of(2026, 9, 1 + i % 28)});
        }
        final boolean[] asyncMode = {false};
        final boolean[] failNext = {false};
        final AstCrudPage page = new AstCrudPage()
                .setColumns(new AstTableColumn(colCode, 120),
                        new AstTableColumn(colName, 190),
                        new AstTableColumn(colType, 90),
                        new AstTableColumn(colQty, 100, AstTable.Align.RIGHT),
                        new AstTableColumn(colDate, 120, AstTable.Align.CENTER));
        page.setFilterFields(
                new AstFilterBar.FilterFieldSpec(colName, AstFilterBar.FilterFieldSpec.Type.TEXT),
                new AstFilterBar.FilterFieldSpec(colType, AstFilterBar.FilterFieldSpec.Type.SELECT)
                        .options(Arrays.asList(types)),
                new AstFilterBar.FilterFieldSpec(colDate, AstFilterBar.FilterFieldSpec.Type.DATE));
        final JLabel echo = lbl(AstMessages.get("demo.crudpage.echo-init"));

        // ---- CRUD 通道①：新增（PRIMARY「新增」按钮 → FormDialog → 提交后重灌）----
        page.onCreate(new Runnable() { public void run() {
            AstFormDialog.show(ownerOf(page), AstMessages.get("demo.crudpage.create-title"),
                    crudFieldSpecs(colName, colType, colQty, types, null),
                    new AstFormDialog.SubmitListener() {
                        public boolean onSubmit(Map<String, String> values) {
                            int code = nextMaterialCode(rows);
                            synchronized (rows) {
                                rows.add(new Object[]{String.format("M-%03d", code), values.get(colName),
                                        values.get(colType), values.get(colQty), LocalDate.now()});
                            }
                            refreshCrudSource(rows, page, asyncMode[0]);
                            echo.setText(AstMessages.getFmt("demo.crudpage.echo-created", values.get(colName)));
                            return true;
                        }
                    });
        }});

        // ---- CRUD 通道②：行双击编辑（回填 initialValues → 提交按物料编码写回清单）----
        page.setRowEditor(new BiConsumer<AstTable, Integer>() {
            public void accept(final AstTable t, final Integer rawRow) {
                final String code = String.valueOf(t.getValueAt(rawRow, 0));
                final String oldName = String.valueOf(t.getValueAt(rawRow, 1));
                Map<String, String> init = new LinkedHashMap<String, String>();
                init.put(colName, oldName);
                init.put(colType, String.valueOf(t.getValueAt(rawRow, 2)));
                init.put(colQty, String.valueOf(t.getValueAt(rawRow, 3)));
                new AstFormDialog(AstMessages.get("demo.crudpage.edit-title"),
                        crudFieldSpecs(colName, colType, colQty, types, null))
                        .setInitialValues(init)
                        .show(ownerOf(page), new AstFormDialog.SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) {
                                synchronized (rows) {
                                    for (Object[] r : rows) {
                                        if (code.equals(String.valueOf(r[0]))) {
                                            r[1] = values.get(colName);
                                            r[2] = values.get(colType);
                                            r[3] = values.get(colQty);
                                            break;
                                        }
                                    }
                                }
                                refreshCrudSource(rows, page, asyncMode[0]);
                                echo.setText(AstMessages.getFmt("demo.crudpage.echo-updated", values.get(colName)));
                                return true;
                            }
                        });
            }
        });

        // ---- CRUD 通道③：勾选删除（确认后按物料编码移除；回调后 CrudPage 自动 reload）----
        page.setDeleteConfirm(new Consumer<int[]>() {
            public void accept(int[] rawRows) {
                Set<String> codes = new LinkedHashSet<String>();
                for (int r : rawRows) codes.add(String.valueOf(page.getTable().getValueAt(r, 0)));
                synchronized (rows) {
                    for (int i = rows.size() - 1; i >= 0; i--) {
                        if (codes.contains(String.valueOf(rows.get(i)[0]))) rows.remove(i);
                    }
                }
                refreshCrudSource(rows, page, asyncMode[0]);   // 内存模式 setData 重灌（自动 reload 只切旧拷贝）
                echo.setText(AstMessages.getFmt("demo.crudpage.echo-deleted", rawRows.length));
            }
        });

        // ---- 双模式切换 + 偶发失败演示按钮 ----
        final AstButton modeBtn = new AstButton(AstMessages.get("demo.crudpage.to-async"), AstButton.Type.PRIMARY, true);
        final AstButton failBtn = new AstButton(AstMessages.get("demo.crudpage.fail-next"));
        final JLabel modeLbl = lbl(AstMessages.get("demo.crudpage.mode-memory"));
        modeBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                asyncMode[0] = !asyncMode[0];
                if (asyncMode[0]) {
                    page.setDataLoader(new SampleMaterialLoader(rows, failNext,
                            new String[]{colName, colType, colQty, colDate, colCode}));
                    modeBtn.setText(AstMessages.get("demo.crudpage.to-memory"));
                    modeLbl.setText(AstMessages.get("demo.crudpage.mode-async"));
                } else {
                    page.setData(rows);
                    modeBtn.setText(AstMessages.get("demo.crudpage.to-async"));
                    modeLbl.setText(AstMessages.get("demo.crudpage.mode-memory"));
                }
            }
        });
        failBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                failNext[0] = true;                       // 装填：下一次 load 抛异常 → load-error Notification
                if (asyncMode[0]) page.reload();          // 异步模式立即触发（内存模式待切换后首个装载生效）
                echo.setText(AstMessages.get("demo.crudpage.fail-armed"));
            }
        });

        // ---- 列设置面板开关（V2-1 演示）：开 = 工具栏出现「列设置」按钮 → Popover 列显示面板，
        //      勾掉列即时隐藏（数据不丢，恢复即回）；关 = 撤按钮与面板（已隐藏列不自动恢复） ----
        final boolean[] colPanelOn = {false};
        final AstButton colBtn = new AstButton(AstMessages.get("demo.crudpage.colpanel-on"));
        colBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                colPanelOn[0] = !colPanelOn[0];
                page.setColumnPanelEnabled(colPanelOn[0]);
                colBtn.setText(AstMessages.get(colPanelOn[0]
                        ? "demo.crudpage.colpanel-off" : "demo.crudpage.colpanel-on"));
            }
        });

        page.setData(rows);
        fixed(page, 880, 470);
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.crudpage.section"),
                row(null, lbl(AstMessages.get("demo.crudpage.memory-hint"))),
                row(null, lblWrap(AstMessages.get("demo.crudpage.async-hint"))),
                row(null, page),
                row(null, lbl(AstMessages.get("demo.crudpage.toolbar-hint"))),
                row(null, lbl(AstMessages.get("demo.crudpage.dirty-hint"))),
                row(null, lbl(AstMessages.get("demo.crudpage.colpanel-hint"))),
                row(AstMessages.get("demo.common.ops"), modeBtn, failBtn, colBtn, modeLbl, echo)
        ));
        return p;
    }

    /**
     * 聚合组件页（AstFormDialog Spec 驱动弹窗表单，组合层 composite 包）：
     * 三个按钮——同步提交（名称空首提校验失败保窗 → 补值再提成功 toast）、
     * 编辑回填（setInitialValues 三字段 → 提交回显新旧名）、异步提交
     * （setAsync + 2 秒真后台延迟 + 首提故意抛异常保窗；后台完成后重放提交关窗——
     * SubmitListener 契约「先返回 false，完成后自行重新提交」的实景示范）。
     */
    private static JComponent demoFormDialog() {
        final String colName = AstMessages.get("demo.crudpage.col-name");
        final String colType = AstMessages.get("demo.crudpage.col-type");
        final String colQty = AstMessages.get("demo.crudpage.col-qty");
        final String[] types = {AstMessages.get("demo.crudpage.type-raw"), AstMessages.get("demo.crudpage.type-std"),
                AstMessages.get("demo.crudpage.type-aux"), AstMessages.get("demo.crudpage.type-spare")};
        final JLabel echo = lbl(AstMessages.get("demo.formdialog.echo-init"));

        // ---- 同步提交：名称默认空 → 首提校验失败保窗；补值再提 → 成功 toast + 关窗 ----
        final AstButton syncBtn = new AstButton(AstMessages.get("demo.formdialog.sync-btn"), AstButton.Type.PRIMARY, false);
        syncBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstFormDialog.show(ownerOf(syncBtn), AstMessages.get("demo.formdialog.create-title"),
                        crudFieldSpecs(colName, colType, colQty, types, null),
                        new AstFormDialog.SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) {
                                String done = AstMessages.getFmt("demo.formdialog.saved",
                                        values.get(colName), values.get(colQty));
                                AstMessage.success(done);
                                echo.setText(done);
                                return true;
                            }
                        });
            }
        });

        // ---- 编辑回填：三字段 initialValues → 提交回显「旧名 → 新名」 ----
        final AstButton editBtn = new AstButton(AstMessages.get("demo.formdialog.edit-btn"));
        editBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                Map<String, String> init = new LinkedHashMap<String, String>();
                init.put(colName, AstMessages.get("demo.crudpage.mat-2"));
                init.put(colType, AstMessages.get("demo.crudpage.type-std"));
                init.put(colQty, "18");
                final String oldName = init.get(colName);
                new AstFormDialog(AstMessages.get("demo.formdialog.edit-title"),
                        crudFieldSpecs(colName, colType, colQty, types, null))
                        .setInitialValues(init)
                        .show(ownerOf(editBtn), new AstFormDialog.SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) {
                                echo.setText(AstMessages.getFmt("demo.formdialog.edit-echo",
                                        oldName, values.get(colName)));
                                return true;
                            }
                        });
            }
        });

        // ---- 异步提交：setAsync + 2 秒真后台延迟；奇数次提交故意抛异常（保窗 + 按钮恢复），
        //      偶数次立即返回 false 保窗（EDT 不阻塞、loading 可见），后台完成后重放提交关窗 ----
        final AstButton asyncBtn = new AstButton(AstMessages.get("demo.formdialog.async-btn"));
        final int[] submits = {0};
        final boolean[] finishing = {false};
        asyncBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                new AstFormDialog(AstMessages.get("demo.formdialog.async-title"),
                        crudFieldSpecs(colName, colType, colQty, types, AstMessages.get("demo.crudpage.mat-1")))
                        .setAsync(true)
                        .show(ownerOf(asyncBtn), new AstFormDialog.SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) {
                                if (finishing[0]) return true;         // 后台完成后的重放路：返回 true → loading 中淡出关窗
                                submits[0]++;
                                if (submits[0] % 2 == 1) {             // 首提故意抛异常：保窗 + 恢复按钮
                                    echo.setText(AstMessages.getFmt("demo.formdialog.async-boom", submits[0]));
                                    throw new IllegalStateException(AstMessages.get("demo.formdialog.boom-title"));
                                }
                                echo.setText(AstMessages.getFmt("demo.formdialog.async-done",
                                        submits[0], values.get(colName), values.get(colQty)));
                                final Window owner = ownerOf(asyncBtn);
                                AsyncTasks.run(new AsyncTasks.BackgroundTask<Boolean>() {
                                    public Boolean run() {
                                        try { Thread.sleep(2000); }               // 2 秒模拟保存往返
                                        catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                                        return Boolean.TRUE;
                                    }
                                }, new AsyncTasks.SuccessCallback<Boolean>() {
                                    public void onSuccess(Boolean done) {
                                        finishing[0] = true;
                                        AstButton ok = findDialogPrimaryButton(owner);
                                        if (ok != null) ok.doClick();    // 完成后自行重新提交（重放路返回 true 关窗）
                                        else finishing[0] = false;       // 卡片已不在（用户已取消）：复位待下次
                                    }
                                }, new AsyncTasks.FailureCallback() {
                                    public void onFailure(Exception ex) { finishing[0] = false; }
                                });
                                return false;                            // 保窗：loading 持续 2 秒（EDT 不阻塞）
                            }
                        });
            }
        });

        // ---- 分步表单（V2-4 演示）：setSteps 两步（基本信息/确认提交）——FieldSpec.step
        //      标记归组（名称/类型 → 首步、数量 → 末步）；下一步逐步校验、末步走既有 onSubmit ----
        final AstButton stepsBtn = new AstButton(AstMessages.get("demo.formdialog.steps-btn"));
        stepsBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                final String stepBasic = AstMessages.get("demo.formdialog.step-basic");
                final String stepConfirm = AstMessages.get("demo.formdialog.step-confirm");
                AstDynamicForm.FieldSpec[] stepSpecs = {
                        new AstDynamicForm.FieldSpec(colName, AstDynamicForm.InputType.TEXT)
                                .required(true).step(stepBasic),
                        new AstDynamicForm.FieldSpec(colType, AstDynamicForm.InputType.SELECT)
                                .options(types).step(stepBasic),
                        new AstDynamicForm.FieldSpec(colQty, AstDynamicForm.InputType.NUMBER)
                                .defaultValue("18").step(stepConfirm)};
                new AstFormDialog(AstMessages.get("demo.formdialog.steps-title"), stepSpecs)
                        .setSteps(java.util.Arrays.asList(stepBasic, stepConfirm))
                        .show(ownerOf(stepsBtn), new AstFormDialog.SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) {
                                echo.setText(AstMessages.getFmt("demo.formdialog.steps-echo",
                                        values.get(colName), values.get(colQty)));
                                return true;
                            }
                        });
            }
        });

        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.formdialog.section"),
                row(null, lbl(AstMessages.get("demo.formdialog.contract-hint"))),
                row(AstMessages.get("demo.common.ops"), syncBtn, editBtn, asyncBtn, stepsBtn, echo),
                row(null, lbl(AstMessages.get("demo.formdialog.sync-hint"))),
                row(null, lbl(AstMessages.get("demo.formdialog.edit-hint"))),
                row(null, lbl(AstMessages.get("demo.formdialog.async-hint"))),
                row(null, lblWrap(AstMessages.get("demo.formdialog.steps-hint")))
        ));
        return p;
    }

    /** CrudPage/FormDialog 演示共享：物料三字段规格（名称必填 TEXT / 类型 SELECT / 数量 NUMBER
     *  默认 18）；defaultName 非空时作为名称默认值（异步页预填避开校验噪声）。 */
    private static AstDynamicForm.FieldSpec[] crudFieldSpecs(String nameLbl, String typeLbl, String qtyLbl,
                                                             String[] typeOptions, String defaultName) {
        AstDynamicForm.FieldSpec name = new AstDynamicForm.FieldSpec(nameLbl, AstDynamicForm.InputType.TEXT)
                .required(true);
        if (defaultName != null) name = name.defaultValue(defaultName);
        return new AstDynamicForm.FieldSpec[]{name,
                new AstDynamicForm.FieldSpec(typeLbl, AstDynamicForm.InputType.SELECT).options(typeOptions),
                new AstDynamicForm.FieldSpec(qtyLbl, AstDynamicForm.InputType.NUMBER).defaultValue("18")};
    }

    /** CrudPage 演示：数据源变更后按当前模式重灌（内存 = setData 重拷贝切片；异步 = reload 经 loader 快照）。 */
    private static void refreshCrudSource(List<Object[]> rows, AstCrudPage page, boolean asyncMode) {
        if (asyncMode) page.reload();
        else page.setData(rows);
    }

    /** CrudPage 演示：取下一个物料编码（M-NNN，现清单最大序号 + 1，删除后不复用）。 */
    private static int nextMaterialCode(List<Object[]> rows) {
        int max = 0;
        synchronized (rows) {
            for (Object[] r : rows) {
                String s = String.valueOf(r[0]);
                if (s.startsWith("M-")) {
                    try { max = Math.max(max, Integer.parseInt(s.substring(2))); }
                    catch (NumberFormatException ignore) { }
                }
            }
        }
        return max + 1;
    }

    /** 演示组件当前窗口祖先（弹层宿主；构建期离屏自检无窗口时为 null——弹层回调仅在用户交互后触发）。 */
    private static Window ownerOf(Component c) {
        return SwingUtilities.getWindowAncestor(c);
    }

    /** 宿主 GlassPane 子树 BFS 定位 AstDialog 卡片内 PRIMARY 按钮（异步完成重放提交用；
     *  AstFormDialog 自检同款定位法：卡内唯一 PRIMARY = 确定按钮）。 */
    private static AstButton findDialogPrimaryButton(Window owner) {
        if (!(owner instanceof javax.swing.RootPaneContainer)) return null;
        Component gp = ((javax.swing.RootPaneContainer) owner).getGlassPane();
        if (!(gp instanceof Container)) return null;
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(gp);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && ((AstButton) c).getType() == AstButton.Type.PRIMARY.ordinal()) return (AstButton) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** CrudPage 演示内置 DataLoader（异步模式示例）：共享物料清单快照 + 参数包含匹配
     *  （与内存模式同语义：参数键按列标题定位列、不区分大小写包含）+ 80ms 模拟远程往返 +
     *  failNext 偶发失败（load 抛异常 → CrudPage 经 AstNotification 呈现且数据/页号不动）。
     *  线程契约（DataLoader 类注释）：load 在工作线程执行，全程不触碰 Swing。 */
    private static final class SampleMaterialLoader implements DataLoader {
        private final List<Object[]> source;
        private final boolean[] failNext;
        private final String[] columnTitles;

        SampleMaterialLoader(List<Object[]> source, boolean[] failNext, String[] columnTitles) {
            this.source = source;
            this.failNext = failNext;
            this.columnTitles = columnTitles;
        }

        public DataLoader.PageResult load(int page, int pageSize, Map<String, Object> params) {
            if (failNext[0]) {
                failNext[0] = false;      // 一次性：失败后下次装载自动恢复
                throw new RuntimeException(AstMessages.get("demo.crudpage.fail-next"));
            }
            try { Thread.sleep(80); }     // 模拟远程往返延迟
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            List<Object[]> filtered = new ArrayList<Object[]>();
            synchronized (source) {
                for (Object[] r : source) if (matches(r, params)) filtered.add(r);
            }
            int from = Math.min((page - 1) * pageSize, filtered.size());
            int to = Math.min(from + pageSize, filtered.size());
            return new DataLoader.PageResult(
                    new ArrayList<Object[]>(filtered.subList(from, to)), filtered.size());
        }

        /** 参数包含匹配：键先按列标题定位列（无同名列则任意列），不区分大小写。 */
        private boolean matches(Object[] row, Map<String, Object> params) {
            for (Map.Entry<String, Object> param : params.entrySet()) {
                String needle = String.valueOf(param.getValue()).toLowerCase(java.util.Locale.ROOT);
                if (needle.isEmpty()) continue;
                Integer col = null;
                for (int i = 0; i < columnTitles.length; i++) {
                    if (columnTitles[i].equals(param.getKey())) { col = Integer.valueOf(i); break; }
                }
                if (col != null) {
                    int c = col.intValue();
                    if (c >= row.length || !containsIgnoreCase(row[c], needle)) return false;
                } else {
                    boolean any = false;
                    for (Object cell : row) if (containsIgnoreCase(cell, needle)) { any = true; break; }
                    if (!any) return false;
                }
            }
            return true;
        }

        private static boolean containsIgnoreCase(Object cell, String needle) {
            return cell != null && String.valueOf(cell).toLowerCase(java.util.Locale.ROOT).contains(needle);
        }
    }

    /**
     * 聚合组件页（AstKpiBoard 指标墙，组合层 composite 包）：4 列×3 卡 MES 指标看板——
     * 数值卡（unit 后缀 + Statistic 既有 400ms 滚动）、valueText 直显卡、trend sparkline 卡、
     * delta 正负各一（+8.2/-0.4/-12.0/-0.08）；「刷新数据」按钮 setKpis 整组替换（数值随机
     * 扰动后重放滚动动画，固定种子可复现）；产量/出货/等级三卡 onClick → Message toast；
     * 「实时更新」开关（V2-2）接 setLiveSource——800ms 周期 KpiValueSupplier 扰动 8 张
     * 数值卡（关 = setLiveSource(null,0) 停表，页面重建随 removeNotify 自熄）。
     */
    private static JComponent demoKpiBoard() {
        // 演示状态：state[0] = 8 张 value 卡当前值（产量/良率/能耗/节拍/直通率/停机/出货/不良率），
        // state[1..3] = 三张 trend 卡当前序列（能耗/节拍/出货）——刷新按钮原地扰动后整组重建
        final double[][] state = {
                {12800, 99.26, 42.6, 58.3, 96.8, 126, 9800, 0.74},
                {45.2, 44.6, 44.1, 43.8, 43.2, 42.9},
                {61.5, 60.2, 59.8, 58.9, 58.6, 58.3},
                {9100, 9250, 9400, 9550, 9680, 9800}};
        final java.util.Random rnd = new java.util.Random(20260930L);   // 固定种子：扰动序列可复现
        final AstKpiBoard board = new AstKpiBoard(4);
        for (AstKpiBoard.KpiCardSpec spec : kpiBoardSpecs(state[0],
                new double[][]{state[1], state[2], state[3]})) {
            board.addKpi(spec);
        }
        final AstButton refreshBtn = new AstButton(AstMessages.get("demo.kpiboard.refresh"), AstButton.Type.PRIMARY, false);
        refreshBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                for (int i = 0; i < state[0].length; i++) {           // 数值卡 ±6% 随机扰动
                    state[0][i] = round3(state[0][i] * (1 + (rnd.nextDouble() * 0.12 - 0.06)));
                }
                for (int t = 1; t <= 3; t++) {                        // trend 卡逐点 ±4% 扰动
                    for (int i = 0; i < state[t].length; i++) {
                        state[t][i] = round3(state[t][i] * (1 + (rnd.nextDouble() * 0.08 - 0.04)));
                    }
                }
                board.setKpis(kpiBoardSpecs(state[0],
                        new double[][]{state[1], state[2], state[3]}));   // 整组替换：清旧卡重建重放动画
            }
        });
        // 「实时更新」开关（V2-2 演示）：开 = setLiveSource 800ms 周期对 8 张数值卡 ±1%
        // 扰动（经 KpiValueSupplier 按标题取值，走 Statistic 既有 400ms 滚动）；关 =
        // setLiveSource(null, 0) 显式停表。页面重建自熄：换页/主题切换重建 demo 面板时旧
        // board 随面板卸载走 removeNotify 停表（V2-2 停表三路之二）——本节不直持 Timer，
        // 无需 devicemonitor 式 stopXxxTimer 静态自熄（彼处 wall.updateMetric 直持 Timer 才需要）
        final AstSwitch live = new AstSwitch();
        final Map<String, Integer> liveIdx = new LinkedHashMap<String, Integer>();
        liveIdx.put(AstMessages.get("demo.kpiboard.kpi-output"), 0);
        liveIdx.put(AstMessages.get("demo.kpiboard.kpi-yield"), 1);
        liveIdx.put(AstMessages.get("demo.kpiboard.kpi-energy"), 2);
        liveIdx.put(AstMessages.get("demo.kpiboard.kpi-takt"), 3);
        liveIdx.put(AstMessages.get("demo.kpiboard.kpi-fpy"), 4);
        liveIdx.put(AstMessages.get("demo.kpiboard.kpi-downtime"), 5);
        liveIdx.put(AstMessages.get("demo.kpiboard.kpi-shipment"), 6);
        liveIdx.put(AstMessages.get("demo.kpiboard.kpi-defect"), 7);
        live.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (live.isSelected()) {
                    board.setLiveSource(new AstKpiBoard.KpiValueSupplier() {
                        public double currentValue(String cardTitle) {
                            Integer i = liveIdx.get(cardTitle);
                            if (i == null) return 0d;   // valueText 卡（稼动率/在制/出勤/等级）：实时通道不改其直显
                            int idx = i.intValue();
                            state[0][idx] = round3(state[0][idx] * (1 + (rnd.nextDouble() * 0.02 - 0.01)));
                            return state[0][idx];
                        }
                    }, 800);
                } else {
                    board.setLiveSource(null, 0);      // 停表路①：开关关闭显式停
                }
            }
        });

        fixed(board, 880, 480);
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.kpiboard.section"),
                row(null, lbl(AstMessages.get("demo.kpiboard.hint-scroll"))),
                row(null, board),
                row(null, lblWrap(AstMessages.get("demo.kpiboard.hint-badge"))),
                row(null, lblWrap(AstMessages.get("demo.kpiboard.hint-live"))),
                row(AstMessages.get("demo.common.ops"), refreshBtn,
                        lbl(AstMessages.get("demo.kpiboard.live")), live)
        ));
        return p;
    }

    /** KpiBoard 演示：12 卡规格整组构建（values = value 卡当前值 / trends = 三张 trend 卡序列）。 */
    private static List<AstKpiBoard.KpiCardSpec> kpiBoardSpecs(double[] values, double[][] trends) {
        final String pcs = AstMessages.get("demo.kpiboard.unit-pcs");
        final String pct = AstMessages.get("demo.kpiboard.unit-percent");
        List<AstKpiBoard.KpiCardSpec> specs = new ArrayList<AstKpiBoard.KpiCardSpec>();
        // 行 1：产量（滚动+delta+点击）/ 良率（delta 负）/ 稼动率（valueText+delta）/ 能耗（trend）
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-output"))
                .value(values[0]).unit(pcs).delta(8.2)
                .onClick(kpiToast(AstMessages.get("demo.kpiboard.kpi-output"))));
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-yield"))
                .value(values[1]).unit(pct).delta(-0.4));
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-oee"))
                .valueText("87%").delta(3.1));
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-energy"))
                .value(values[2]).unit(AstMessages.get("demo.kpiboard.unit-kwh")).trend(trends[0]));
        // 行 2：在制（valueText+unit）/ 节拍（trend）/ 直通率（delta 正）/ 停机（delta 负）
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-wip"))
                .valueText("36").unit(AstMessages.get("demo.kpiboard.unit-order")));
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-takt"))
                .value(values[3]).unit(AstMessages.get("demo.kpiboard.unit-sec")).trend(trends[1]));
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-fpy"))
                .value(values[4]).unit(pct).delta(1.5));
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-downtime"))
                .value(values[5]).unit(AstMessages.get("demo.kpiboard.unit-min")).delta(-12.0));
        // 行 3：出货（trend+点击）/ 出勤（valueText）/ 不良率（delta 负）/ 等级（valueText+点击）
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-shipment"))
                .value(values[6]).unit(pcs).trend(trends[2])
                .onClick(kpiToast(AstMessages.get("demo.kpiboard.kpi-shipment"))));
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-attendance"))
                .valueText("142 / 148"));
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-defect"))
                .value(values[7]).unit(pct).delta(-0.08));
        specs.add(new AstKpiBoard.KpiCardSpec(AstMessages.get("demo.kpiboard.kpi-grade"))
                .valueText("A").onClick(kpiToast(AstMessages.get("demo.kpiboard.kpi-grade"))));
        return specs;
    }

    /** KpiBoard 演示：卡点击 toast 回调（标题入文案）。 */
    private static Runnable kpiToast(final String title) {
        return new Runnable() {
            public void run() {
                AstMessage.success(AstMessages.getFmt("demo.kpiboard.click-toast", title));
            }
        };
    }

    /** KpiBoard 演示：扰动值三位小数收口（避免浮点长尾串进滚动终值）。 */
    private static double round3(double v) {
        return Math.round(v * 1000d) / 1000d;
    }

    /**
     * 聚合组件页（AstMasterDetailView 主从视图，组合层 composite 包）：物料主数据 12 行——
     * 左 master 三列表（编码/名称/类型，前六物料复用 CrudPage 键）单选，右 detail 经
     * setDetailRenderer 按行渲染 AstDescriptions（编码/名称/类型/备注跨两列）；初始右侧占位
     * （masterview.placeholder），点击/键盘切行联动换装，「清除选择」setSelectedRawRow(-1) 回占位；
     * 「切异步」开关（V2-3）接 setMasterLoader——示例 DataLoader 80ms 延迟返回同数据切片，
     * 底部分页器出现（页大小 10 → 2 页），回拨经 setMasterData 收回内存模式。
     */
    private static JComponent demoMasterDetailView() {
        final String colCode = AstMessages.get("demo.crudpage.col-code");
        final String colName = AstMessages.get("demo.crudpage.col-name");
        final String colType = AstMessages.get("demo.crudpage.col-type");
        final String lblRemark = AstMessages.get("demo.descriptions.label-remark");
        final String[] mats = {
                AstMessages.get("demo.crudpage.mat-1"), AstMessages.get("demo.crudpage.mat-2"),
                AstMessages.get("demo.crudpage.mat-3"), AstMessages.get("demo.crudpage.mat-4"),
                AstMessages.get("demo.crudpage.mat-5"), AstMessages.get("demo.crudpage.mat-6"),
                AstMessages.get("demo.masterview.mat-7"), AstMessages.get("demo.masterview.mat-8"),
                AstMessages.get("demo.masterview.mat-9"), AstMessages.get("demo.masterview.mat-10"),
                AstMessages.get("demo.masterview.mat-11"), AstMessages.get("demo.masterview.mat-12")};
        final String[] types = {AstMessages.get("demo.crudpage.type-raw"), AstMessages.get("demo.crudpage.type-std"),
                AstMessages.get("demo.crudpage.type-aux"), AstMessages.get("demo.crudpage.type-spare")};
        final String[] remarks = {AstMessages.get("demo.masterview.remark-a"),
                AstMessages.get("demo.masterview.remark-b"), AstMessages.get("demo.masterview.remark-c")};
        final List<Object[]> rows = new ArrayList<Object[]>();
        for (int i = 0; i < mats.length; i++) {
            rows.add(new Object[]{String.format("M-%03d", i + 1), mats[i], types[i % types.length]});
        }
        final JLabel echo = lbl(AstMessages.get("demo.masterview.echo-init"));
        final AstMasterDetailView view = new AstMasterDetailView();
        view.setMasterColumns(new AstTableColumn(colCode, 110),
                new AstTableColumn(colName, 180), new AstTableColumn(colType, 90));
        view.setDetailRenderer(new java.util.function.BiFunction<Integer, Object[], JComponent>() {
            public JComponent apply(Integer row, Object[] v) {
                echo.setText(AstMessages.getFmt("demo.masterview.select-echo",
                        String.valueOf(v[0]), String.valueOf(v[1])));
                AstDescriptions d = new AstDescriptions(2);
                d.setTitle(AstMessages.getFmt("demo.masterview.detail-title", String.valueOf(v[0])));
                d.addItem(colCode, String.valueOf(v[0]));
                d.addItem(colName, String.valueOf(v[1]));
                d.addItem(colType, String.valueOf(v[2]));
                d.addItem(lblRemark, remarks[row.intValue() % remarks.length], 2);   // 备注跨两列
                return d;
            }
        });
        view.setMasterData(rows);
        final AstButton clearBtn = new AstButton(AstMessages.get("demo.masterview.clear-sel"));
        clearBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                view.setSelectedRawRow(-1);   // 清选 → 右侧回占位
                echo.setText(AstMessages.get("demo.masterview.clear-echo"));
            }
        });
        // 「切异步」开关（V2-3 演示）：loader 模式——setMasterLoader 接内置示例 DataLoader
        // （80ms 模拟延迟，快照读同一份 12 行数据切片；默认页大小 10 → 2 页，底部出现分页器，
        // 序号防串页）；与 setMasterData 互斥、后设者生效——开关回拨经 setMasterData 收回内存模式
        final boolean[] loaderMode = {false};
        final AstButton loadBtn = new AstButton(AstMessages.get("demo.masterview.to-loader"),
                AstButton.Type.PRIMARY, true);
        loadBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                loaderMode[0] = !loaderMode[0];
                if (loaderMode[0]) {
                    view.setMasterLoader(new DataLoader() {
                        public DataLoader.PageResult load(int page, int pageSize,
                                Map<String, Object> params) {
                            try { Thread.sleep(80); }   // 模拟远程往返延迟
                            catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                            List<Object[]> copy = new ArrayList<Object[]>();
                            int total;
                            synchronized (rows) {
                                total = rows.size();
                                int from = Math.min((page - 1) * pageSize, total);
                                int to = Math.min(from + pageSize, total);
                                for (Object[] r : rows.subList(from, to)) {
                                    copy.add(r.clone());   // 行值快照（同数据切片）
                                }
                            }
                            return new DataLoader.PageResult(copy, total);
                        }
                    });
                    loadBtn.setText(AstMessages.get("demo.masterview.to-memory"));
                    echo.setText(AstMessages.get("demo.masterview.loader-echo"));
                } else {
                    view.setMasterData(rows);   // 内存接管：loader 失效、分页器隐藏
                    loadBtn.setText(AstMessages.get("demo.masterview.to-loader"));
                }
            }
        });
        fixed(view, 880, 420);
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.masterview.section"),
                row(null, lbl(AstMessages.get("demo.masterview.hint-select"))),
                row(null, view),
                row(null, lbl(AstMessages.get("demo.masterview.hint-renderer"))),
                row(null, lbl(AstMessages.get("demo.masterview.hint-boundary"))),
                row(null, lblWrap(AstMessages.get("demo.masterview.hint-loader"))),
                row(AstMessages.get("demo.common.ops"), clearBtn, loadBtn, echo)
        ));
        return p;
    }

    /**
     * 聚合组件页（AstSpcAnalysisPage SPC 质量分析工作台，组合层 composite 包）：30 点
     * 含尖峰样本（下标 17 = 10.31 &gt; USL 10.2，批三 selfCheck SPIKE 同款构造口径）——
     * 顶部分段三模式可切换（I-MR ↔ X̄-R ↔ I，组件自身先解除互斥轴再落地，全程无 IAE）；
     * setLslUsl(9.8, 10.2) 规格限 → 主图 USL/LSL 默认墨色虚线参考线 + 能力面板 Cp/Cpk 行；
     * 「样本」三档重灌 setSamples（尖峰 / 漂移趋势 / 稳态平线）、「判异规则」全四 / 仅 R1；
     * 判异清单与过程能力面板随模式 / 规格限 / 规则集联动重算。
     */
    private static JComponent demoSpcAnalysisPage() {
        final AstSpcAnalysisPage page = new AstSpcAnalysisPage();
        // 三组等长样本（30 点：X̄-R 默认子组 n=5 时恰 6 组整除）
        final double[] spike = {
                10.02, 9.98, 10.01, 10.03, 9.99,
                10.00, 10.02, 9.97, 10.01, 10.00,
                9.99, 10.03, 10.02, 9.98, 10.01,
                10.00, 9.99, 10.31, 10.02, 9.98,
                10.01, 10.00, 10.02, 9.99, 10.03,
                10.00, 9.98, 10.01, 10.00, 10.02};
        final double[] drift = new double[30];
        for (int i = 0; i < drift.length; i++) drift[i] = round3(9.85 + 0.01 * i);   // 严格单调升 → Nelson R3
        final double[] steady = new double[30];
        java.util.Arrays.fill(steady, 10.00);                                        // 零变异平线（合法输入）
        final double[][] samples = {spike, drift, steady};
        page.setSamples(spike);
        page.setLslUsl(9.8, 10.2);   // 规格限：主图 USL/LSL 虚线参考线 + 能力面板 Cp/Cpk 行
        List<String> labels = new ArrayList<String>();
        for (int i = 0; i < spike.length; i++) labels.add(String.format("T%02d", i + 1));
        page.setSampleLabels(labels);   // 样本号列显示时间戳标签（X̄-R 下按子组号回退）
        // 样本三档：切换即 setSamples 整批重灌（清单/能力随联动收口重算）
        final AstSegmented sampleSeg = new AstSegmented();
        sampleSeg.addItem(AstMessages.get("demo.spcpage.sample-spike"));
        sampleSeg.addItem(AstMessages.get("demo.spcpage.sample-drift"));
        sampleSeg.addItem(AstMessages.get("demo.spcpage.sample-steady"));
        sampleSeg.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int idx) { page.setSamples(samples[idx]); }
        });
        sampleSeg.setSelectedIndex(0);
        // 判异规则两档：Nelson 全四（默认）/ 仅 R1（单点超 3σ）
        final AstSegmented rulesSeg = new AstSegmented();
        rulesSeg.addItem(AstMessages.get("demo.spcpage.rules-all"));
        rulesSeg.addItem(AstMessages.get("demo.spcpage.rules-r1"));
        rulesSeg.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int idx) {
                page.setViolationRules(idx == 1
                        ? new SpcRule[]{SpcRule.R1}
                        : new SpcRule[]{SpcRule.R1, SpcRule.R2, SpcRule.R3, SpcRule.R4});
            }
        });
        fixed(page, 880, 560);
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.spcpage.section"),
                row(null, lbl(AstMessages.get("demo.spcpage.hint-mode"))),
                row(null, page),
                row(null, lblWrap(AstMessages.get("demo.spcpage.hint-panels"))),
                row(null, lblWrap(AstMessages.get("demo.spcpage.hint-spec"))),
                row(null, lbl(AstMessages.get("demo.spcpage.hint-labels"))),
                row(AstMessages.get("demo.common.ops"),
                        lbl(AstMessages.get("demo.spcpage.sample-label")), sampleSeg,
                        lbl(AstMessages.get("demo.spcpage.rules-label")), rulesSeg)
        ));
        return p;
    }

    /** 设备监控墙「实时更新」演示的存活定时器：页面重建（主题切换等）重新进 demo 页时
     *  先停旧实例防累积（lineRealtimeTimer 同款周期任务自熄规范）。 */
    private static javax.swing.Timer deviceMonitorTimer;

    /** 停掉设备监控墙「实时更新」定时器（开关关闭 / 页面重建时调用；null 安全）。 */
    private static void stopDeviceMonitorTimer() {
        if (deviceMonitorTimer != null) {
            deviceMonitorTimer.stop();
            deviceMonitorTimer = null;
        }
    }

    /**
     * 聚合组件页（AstDeviceMonitorView 设备监控墙，组合层 composite 包）：8 设备 3 列卡墙
     * （CNC 加工中心 / AGV 运输车 / 热处理炉〔FAULT〕/ 气源机组 / 在线检测台 / 装配线 /
     * 清洗机〔OFFLINE·0 指标状态卡〕/ 输送线）——四态各有（运行中 ×3 / 待机 ×2 / 故障 ×1 /
     * 离线 ×1）；单指标卡内嵌 Statistic（400ms 滚动，CNC/检测台/输送线三卡带 trend）、
     * 热处理炉多指标紧凑行 + trend；「实时更新」开关挂 javax.swing.Timer 800ms 随机
     * 扰动 updateMetric 单点更新（不重建卡，trend 尾追；关闭即停表）；FAULT 卡点击
     * warning toast（setOnDeviceClick view 级回调回传 deviceId）。
     */
    private static JComponent demoDeviceMonitorView() {
        stopDeviceMonitorTimer();   // 页面重建（主题切换等）进入：上一实例的实时定时器必须停
        final String mLoad = AstMessages.get("demo.devicemonitor.m-load");
        final String mSpeed = AstMessages.get("demo.devicemonitor.m-speed");
        final String mFurnace = AstMessages.get("demo.devicemonitor.m-furnace");
        final String mOxygen = AstMessages.get("demo.devicemonitor.m-oxygen");
        final String mPressure = AstMessages.get("demo.devicemonitor.m-pressure");
        final String mTakt = AstMessages.get("demo.devicemonitor.m-takt");
        final AstDeviceMonitorView wall = new AstDeviceMonitorView(3);
        final Map<String, String> names = new java.util.LinkedHashMap<String, String>();   // id → 设备名（toast 用）
        final java.util.Set<String> faultIds = new java.util.HashSet<String>();             // FAULT 设备 id（toast 触发条件）
        // 8 设备：四态各有；单位取国际符号（% / ℃ / MPa / m/s / m/min / s）locale 中性不翻译
        wall.addDevice(new AstDeviceMonitorView.DeviceSpec("CNC-01", AstMessages.get("demo.devicemonitor.dev-cnc"))
                .status(AstDeviceMonitorView.DeviceStatus.RUNNING)
                .metric(mLoad, 62, "%").trend(mLoad, 55, 58, 60, 62));
        wall.addDevice(new AstDeviceMonitorView.DeviceSpec("AGV-03", AstMessages.get("demo.devicemonitor.dev-agv"))
                .status(AstDeviceMonitorView.DeviceStatus.RUNNING)
                .metric(mSpeed, 1.2, "m/s"));
        wall.addDevice(new AstDeviceMonitorView.DeviceSpec("OVEN-02", AstMessages.get("demo.devicemonitor.dev-oven"))
                .status(AstDeviceMonitorView.DeviceStatus.FAULT)
                .metric(mFurnace, 812, "\u2103").metric(mOxygen, 3.2, "%")
                .trend(mFurnace, 790, 800, 806, 812));
        wall.addDevice(new AstDeviceMonitorView.DeviceSpec("AIR-01", AstMessages.get("demo.devicemonitor.dev-air"))
                .status(AstDeviceMonitorView.DeviceStatus.IDLE)
                .metric(mPressure, 0.65, "MPa"));
        wall.addDevice(new AstDeviceMonitorView.DeviceSpec("INS-04", AstMessages.get("demo.devicemonitor.dev-inspect"))
                .status(AstDeviceMonitorView.DeviceStatus.RUNNING)
                .metric(mTakt, 45, "s").trend(mTakt, 48, 47, 46, 45));
        wall.addDevice(new AstDeviceMonitorView.DeviceSpec("ASM-01", AstMessages.get("demo.devicemonitor.dev-assembly"))
                .status(AstDeviceMonitorView.DeviceStatus.IDLE)
                .metric(mTakt, 58, "s"));
        wall.addDevice(new AstDeviceMonitorView.DeviceSpec("WSH-02", AstMessages.get("demo.devicemonitor.dev-washer"))
                .status(AstDeviceMonitorView.DeviceStatus.OFFLINE));   // 0 指标状态卡（离线停报）
        wall.addDevice(new AstDeviceMonitorView.DeviceSpec("CNV-05", AstMessages.get("demo.devicemonitor.dev-conveyor"))
                .status(AstDeviceMonitorView.DeviceStatus.RUNNING)
                .metric(mSpeed, 12.5, "m/min").trend(mSpeed, 11.8, 12.1, 12.0, 12.5));
        for (String[] dn : new String[][]{
                {"CNC-01", AstMessages.get("demo.devicemonitor.dev-cnc")},
                {"AGV-03", AstMessages.get("demo.devicemonitor.dev-agv")},
                {"OVEN-02", AstMessages.get("demo.devicemonitor.dev-oven")},
                {"AIR-01", AstMessages.get("demo.devicemonitor.dev-air")},
                {"INS-04", AstMessages.get("demo.devicemonitor.dev-inspect")},
                {"ASM-01", AstMessages.get("demo.devicemonitor.dev-assembly")},
                {"WSH-02", AstMessages.get("demo.devicemonitor.dev-washer")},
                {"CNV-05", AstMessages.get("demo.devicemonitor.dev-conveyor")}}) {
            names.put(dn[0], dn[1]);
        }
        faultIds.add("OVEN-02");
        wall.setOnDeviceClick(new java.util.function.Consumer<String>() {
            public void accept(String id) {
                if (faultIds.contains(id)) {   // FAULT 卡点击 → warning toast（其余卡静默）
                    AstMessage.warning(AstMessages.getFmt("demo.devicemonitor.fault-toast",
                            names.get(id), id));
                }
            }
        });
        // 「实时更新」开关：800ms 随机扰动 updateMetric（单点更新不重建卡，命中 trend 指标尾追）；
        // 关闭即停表（stopDeviceMonitorTimer），页面重建时 demo 入口先停防累积
        final AstSwitch live = new AstSwitch();
        final java.util.Random rnd = new java.util.Random(20260930L);   // 固定种子：扰动序列可复现
        final String[][] pool = {   // 实时通道指标池（标签与卡内同源——updateMetric 以标签寻址）
                {"CNC-01", mLoad}, {"OVEN-02", mFurnace}, {"OVEN-02", mOxygen},
                {"INS-04", mTakt}, {"CNV-05", mSpeed}, {"AIR-01", mPressure}};
        final double[] base = {62, 812, 3.2, 45, 12.5, 0.65};
        live.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (live.isSelected()) {
                    deviceMonitorTimer = new javax.swing.Timer(800, new java.awt.event.ActionListener() {
                        public void actionPerformed(java.awt.event.ActionEvent ev) {
                            int i = rnd.nextInt(pool.length);
                            wall.updateMetric(pool[i][0], pool[i][1],
                                    round3(base[i] * (1 + (rnd.nextDouble() * 0.1 - 0.05))));   // ±5% 扰动
                        }
                    });
                    deviceMonitorTimer.start();
                } else {
                    stopDeviceMonitorTimer();
                }
            }
        });
        fixed(wall, 880, 470);
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.devicemonitor.section"),
                row(null, lblWrap(AstMessages.get("demo.devicemonitor.hint-status"))),
                row(null, wall),
                row(null, lblWrap(AstMessages.get("demo.devicemonitor.hint-metrics"))),
                row(null, lblWrap(AstMessages.get("demo.devicemonitor.hint-live"))),
                row(AstMessages.get("demo.common.ops"), lbl(AstMessages.get("demo.devicemonitor.live")), live)
        ));
        return p;
    }

    /**
     * 聚合组件页（AstWorkOrderReportPage 工单报工台，组合层 composite 包）：示例工单
     * WO-2026-0448 铝合金支架（计划 500 / 已完成 320 → 进度条 64%）；工位四选
     * （CNC-01/CNC-02/折弯/焊接）+ 班组三选（甲/乙/丙）；预置三笔今日报工（累计
     * 258/9/3）；「报工」实操——五字段填报 → PRIMARY 报工按钮 → listener 回显本笔
     * （时间/工位/三量/班组）与今日累计汇总；「清空工单 / 重设工单」演示未设工单态
     * （AstEmpty 占位 + 按钮禁用，表单可预填）；表单校验：负数走字段错误行、三项
     * 全 0 走 warning toast（提示行文案可见）。
     */
    private static JComponent demoWorkOrderReportPage() {
        final AstWorkOrderReportPage page = new AstWorkOrderReportPage();
        // 示例工单：WO-2026-0448 铝合金支架，计划 500 / 已完成 320（进度条 64%）
        final AstWorkOrderReportPage.WorkOrder wo = new AstWorkOrderReportPage.WorkOrder(
                "WO-2026-0448", AstMessages.get("demo.woreport.wo-material"), 500, 320);
        page.setWorkOrder(wo);
        // 工位四选 + 班组三选（CNC-01/CNC-02 为中性编码不翻译）
        final String bending = AstMessages.get("demo.woreport.st-bending");
        final String teamA = AstMessages.get("demo.woreport.team-a");
        final String teamB = AstMessages.get("demo.woreport.team-b");
        final String teamC = AstMessages.get("demo.woreport.team-c");
        page.setStations(Arrays.asList("CNC-01", "CNC-02",
                bending, AstMessages.get("demo.woreport.st-welding")));
        page.setTeams(Arrays.asList(teamA, teamB, teamC));
        // 预置三笔今日报工（累计 258/9/3，合计 270——echo-sum 锚点同数）
        page.addReport(new AstWorkOrderReportPage.ReportEntry("08:15:20", "CNC-01", 96, 3, 1, teamA));
        page.addReport(new AstWorkOrderReportPage.ReportEntry("09:40:05", "CNC-02", 88, 2, 0, teamB));
        page.addReport(new AstWorkOrderReportPage.ReportEntry("10:05:47", bending, 74, 4, 2, teamC));
        // 「报工」实操回显：listener 收到本笔 entry + 含本笔的汇总快照（数值槽传字符串防千位分组）
        final JLabel echoEntry = lbl(AstMessages.get("demo.woreport.echo-init"));
        final JLabel echoSum = lbl(AstMessages.get("demo.woreport.echo-init"));
        page.setReportListener(new AstWorkOrderReportPage.ReportListener() {
            public void onReport(AstWorkOrderReportPage.ReportEntry entry,
                    AstWorkOrderReportPage.ReportSummary summary) {
                echoEntry.setText(AstMessages.getFmt("demo.woreport.echo",
                        entry.getTime(), entry.getStation(), String.valueOf(entry.getGood()),
                        String.valueOf(entry.getDefect()), String.valueOf(entry.getScrap()),
                        entry.getTeam()));
                echoSum.setText(AstMessages.getFmt("demo.woreport.echo-sum",
                        String.valueOf(summary.getGood()), String.valueOf(summary.getDefect()),
                        String.valueOf(summary.getScrap()), String.valueOf(summary.getTotal())));
            }
        });
        // 「清空工单 / 重设工单」：未设工单态演示（顶部占位 + 报工按钮禁用，表单可预填）
        final AstButton woToggle = new AstButton(AstMessages.get("demo.woreport.wo-clear-btn"));
        final boolean[] cleared = {false};
        woToggle.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                cleared[0] = !cleared[0];
                page.setWorkOrder(cleared[0] ? null : wo);
                woToggle.setText(AstMessages.get(cleared[0]
                        ? "demo.woreport.wo-set-btn" : "demo.woreport.wo-clear-btn"));
            }
        });
        fixed(page, 880, 660);
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.woreport.section"),
                row(null, lblWrap(AstMessages.get("demo.woreport.hint-wo"))),
                row(null, page),
                row(null, lblWrap(AstMessages.get("demo.woreport.hint-form"))),
                row(null, lbl(AstMessages.get("demo.woreport.hint-zero"))),
                row(null, lbl(AstMessages.get("demo.woreport.hint-continue"))),
                row(null, lbl(AstMessages.get("demo.woreport.hint-reject"))),
                row(null, lbl(AstMessages.get("demo.woreport.hint-today"))),
                row(null, lbl(AstMessages.get("demo.woreport.hint-unset"))),
                row(AstMessages.get("demo.common.ops"), woToggle,
                        lbl(AstMessages.get("demo.woreport.echo-label")), echoEntry),
                row(null, echoSum)
        ));
        return p;
    }

    /**
     * 聚合组件页（AstBomExplorerView BOM 浏览器，组合层 composite 包）：三层 BOM
     * XF-300 变速箱总成 → 两半成品（上/下壳体总成）→ 各原料（轴承座/密封垫/放油塞/
     * 齿轮轴，7 节点，节点名复用 AstTable 树模式演示同域键）；「全部展开 / 全部收起」
     * 按钮走模型展开集（清选回占位）；行选择 → 右侧默认六项详情联动；「自定义详情」
     * 按钮 setDetailRenderer 配置即生效（富详情 + 选中物料号回显；单向——V1 无恢复
     * 默认 API，点后自禁用防重复装配）；「重灌 BOM」演示 setBom 重建登记与映射并
     * 清空选择（右侧回占位，默认收起仅根可见）。
     */
    private static JComponent demoBomExplorerView() {
        final AstBomExplorerView view = new AstBomExplorerView();
        view.setBom(buildDemoBom());
        view.expandAll();
        final AstButton expandBtn = new AstButton(AstMessages.get("demo.bom.expand-all"), AstButton.Type.PRIMARY, false);
        expandBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { view.expandAll(); }
        });
        final AstButton collapseBtn = new AstButton(AstMessages.get("demo.bom.collapse-all"));
        collapseBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { view.collapseAll(); }
        });
        // 「自定义详情」：setDetailRenderer 配置即生效（有选中时立即按当前选中渲染，
        // 无选中保持占位）。单向演示——V1 无恢复默认渲染器 API，点击后自禁用防重复装配。
        final JLabel bomEcho = lbl(AstMessages.get("demo.bom.echo-init"));
        final AstButton customBtn = new AstButton(AstMessages.get("demo.bom.custom-btn"));
        customBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                view.setDetailRenderer(new java.util.function.Function<AstBomExplorerView.BomNode, JComponent>() {
                    public JComponent apply(AstBomExplorerView.BomNode n) {
                        bomEcho.setText(AstMessages.getFmt("demo.bom.echo", n.getMaterial(),
                                n.getName(), bomQtyText(n.getQty()), n.getUnit()));
                        return buildDemoBomDetail(n);
                    }
                });
                customBtn.setEnabled(false);
            }
        });
        // 「重灌 BOM」：setBom 重建登记与映射并清空选择（右侧回占位；默认收起仅根可见）
        final AstButton reloadBtn = new AstButton(AstMessages.get("demo.bom.reload-btn"));
        reloadBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { view.setBom(buildDemoBom()); }
        });
        fixed(view, 880, 520);
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.bom.section"),
                row(null, lbl(AstMessages.get("demo.bom.hint-tree"))),
                row(null, view),
                row(null, lbl(AstMessages.get("demo.bom.hint-select"))),
                row(null, lblWrap(AstMessages.get("demo.bom.hint-renderer"))),
                row(null, lbl(AstMessages.get("demo.bom.hint-qty"))),
                row(null, lbl(AstMessages.get("demo.bom.hint-split"))),
                row(null, lbl(AstMessages.get("demo.bom.hint-reload"))),
                row(AstMessages.get("demo.common.ops"),
                        expandBtn, collapseBtn, customBtn, reloadBtn, bomEcho)
        ));
        return p;
    }

    /** BOM 浏览器演示样本：三层 7 节点（成品 → 两半成品 → 各两原料；XF-300 域与
     *  AstTable 树模式演示同源，节点名复用 demo.bom.* 既有键；物料号/单位中性不翻译）。 */
    private static AstBomExplorerView.BomNode buildDemoBom() {
        return new AstBomExplorerView.BomNode("XF-300", AstMessages.get("demo.bom.assembly"), 1, "台")
                .child(new AstBomExplorerView.BomNode("XF-300-A", AstMessages.get("demo.bom.upper"), 1, "件")
                        .child(new AstBomExplorerView.BomNode("ZC-62", AstMessages.get("demo.bom.bearing-seat"), 2, "个"))
                        .child(new AstBomExplorerView.BomNode("MF-80", AstMessages.get("demo.bom.gasket"), 1, "片")))
                .child(new AstBomExplorerView.BomNode("XF-300-B", AstMessages.get("demo.bom.lower"), 1, "件")
                        .child(new AstBomExplorerView.BomNode("FY-12", AstMessages.get("demo.bom.drain-plug"), 1, "个"))
                        .child(new AstBomExplorerView.BomNode("CL-35", AstMessages.get("demo.bom.gear-shaft"), 4, "根")));
    }

    /** BOM 浏览器演示：自定义 renderer 富详情（AstDescriptions 四项；标签复用
     *  bom.detail.* 组件键，标题/子件数走 demo.bom.render-title / rd-children）。 */
    private static JComponent buildDemoBomDetail(AstBomExplorerView.BomNode n) {
        AstDescriptions d = new AstDescriptions(2);
        d.setTitle(AstMessages.get("demo.bom.render-title"));
        d.addItem(AstMessages.get("bom.detail.material"), n.getMaterial());
        d.addItem(AstMessages.get("bom.detail.name"), n.getName());
        d.addItem(AstMessages.get("bom.detail.qty"), bomQtyText(n.getQty()) + " " + n.getUnit());
        d.addItem(AstMessages.get("demo.bom.rd-children"), String.valueOf(n.children().size()));
        return d;
    }

    /** BOM 演示用量文案：整数值去小数尾（1.0 → "1"，AstBomExplorerView.qtyText 同口径）。 */
    private static String bomQtyText(double q) {
        return q == Math.rint(q) && !Double.isInfinite(q) && Math.abs(q) < 1e15
                ? String.valueOf((long) q) : String.valueOf(q);
    }

    /** 批次追溯「节点选择回显」演示的轮询定时器：页面重建（主题切换等）重新进 demo 页
     *  时先停旧实例防累积（deviceMonitorTimer 同款周期任务自熄规范）。 */
    private static javax.swing.Timer traceEchoTimer;

    /** 停掉批次追溯回显轮询定时器（null 安全）。 */
    private static void stopTraceEchoTimer() {
        if (traceEchoTimer != null) {
            traceEchoTimer.stop();
            traceEchoTimer = null;
        }
    }

    /**
     * 聚合组件页（AstTraceabilityView 批次追溯，组合层 composite 包）：三层谱系
     * FG-2610-118 V6 缸体[成品] ← SF-2610-044 缸体毛坯[工序]（再上溯铝合金锭 A356）
     * + 主轴钢[来料]；工序时间线五步（OP10 下料 → OP60 入库，序号槽「步骤 01」式）；
     * 节点选择回显批号/工序/时间（getSelected 拉取式——V1 无内置详情面板，150ms
     * 轮询演示外部联动；null 工序/时间以「—」占位）。
     */
    private static JComponent demoTraceabilityView() {
        stopTraceEchoTimer();   // 页面重建（主题切换等）进入：上一实例的回显轮询必须停
        final AstTraceabilityView view = new AstTraceabilityView();
        view.setTrace(buildDemoTrace());
        view.setTimeline(Arrays.asList(
                AstMessages.get("demo.trace.step-1"), AstMessages.get("demo.trace.step-2"),
                AstMessages.get("demo.trace.step-3"), AstMessages.get("demo.trace.step-4"),
                AstMessages.get("demo.trace.step-5")));
        // 节点选择回显：getSelected 拉取式轮询（150ms，pollSearch 同周期；身份比对防重复 setText）
        final JLabel traceEcho = lbl(AstMessages.get("demo.trace.echo-init"));
        final AstTraceabilityView.TraceNode[] lastSel = {null};
        traceEchoTimer = new javax.swing.Timer(150, new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstTraceabilityView.TraceNode sel = view.getSelected();
                if (sel == lastSel[0]) return;
                lastSel[0] = sel;
                if (sel == null) {
                    traceEcho.setText(AstMessages.get("demo.trace.echo-init"));
                    return;
                }
                String none = AstMessages.get("demo.trace.none");
                traceEcho.setText(AstMessages.getFmt("demo.trace.echo", sel.getLot(),
                        sel.getProcess() == null ? none : sel.getProcess(),
                        sel.getTime() == null ? none : sel.getTime()));
            }
        });
        traceEchoTimer.start();
        fixed(view, 880, 560);
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.trace.section"),
                row(null, lblWrap(AstMessages.get("demo.trace.hint-genealogy"))),
                row(null, view),
                row(null, lblWrap(AstMessages.get("demo.trace.hint-suffix"))),
                row(null, lbl(AstMessages.get("demo.trace.hint-timeline"))),
                row(null, lbl(AstMessages.get("demo.trace.hint-weight"))),
                row(null, lbl(AstMessages.get("demo.trace.hint-select"))),
                row(AstMessages.get("demo.common.ops"),
                        lbl(AstMessages.get("demo.trace.echo-label")), traceEcho)
        ));
        return p;
    }

    /** 批次追溯演示样本：三层谱系（成品批 ← 工序批〔再上溯来料〕+ 来料批 ×2；
     *  批号/日期为业务数据不翻译，工序复用 demo.trace.step-* 时间线步骤键）。 */
    private static AstTraceabilityView.TraceNode buildDemoTrace() {
        return new AstTraceabilityView.TraceNode("FG-2610-118",
                AstMessages.get("demo.trace.mat-finished"), AstMessages.get("demo.trace.step-4"),
                "2026-10-01", AstTraceabilityView.Kind.PRODUCT)
                .upstream(new AstTraceabilityView.TraceNode("SF-2610-044",
                        AstMessages.get("demo.trace.mat-blank"), AstMessages.get("demo.trace.step-2"),
                        "2026-09-28", AstTraceabilityView.Kind.PROCESS)
                        .upstream(new AstTraceabilityView.TraceNode("RM-2610-007",
                                AstMessages.get("demo.trace.mat-ingot"), null,
                                "2026-09-26", AstTraceabilityView.Kind.INCOMING)))
                .upstream(new AstTraceabilityView.TraceNode("RM-2610-012",
                        AstMessages.get("demo.trace.mat-steel"), null,
                        "2026-09-27", AstTraceabilityView.Kind.INCOMING));
    }

    /**
     * 聚合组件页（AstShellPage 工作台壳，组合层 composite 包，批七收尾 2026-10-05）：
     * 三组菜单树——仪表盘[概览+设备] / 生产[工单列表+报工] / 质量[SPC]（面包屑三级 =
     * 产品名›组›页；子页以简单 JLabel / 表格示意，不嵌其它 demo）；顶栏产品名
     * 「SW Element MES」+ setUserArea（AstAvatar 头像 + 退出按钮示意）；折叠切换演示
     * （宽版竖向菜单 ↔ 图标列）；onPageChanged 回显当前页——壳内每页页头自带面包屑
     * 随换页刷新（setItems 整表重建）。
     */
    private static JComponent demoShellPage() {
        final AstShellPage shell = new AstShellPage();
        shell.setTitle("SW Element MES");                      // 顶栏产品名 = 面包屑根（中性产品名不翻译）
        JPanel userArea = row(null,
                new AstAvatar('李', 28, AstAvatar.AvatarShape.CIRCLE),
                new AstButton(AstMessages.get("demo.shell.logout")));
        shell.setUserArea(userArea);
        final JLabel pageEcho = lbl(AstMessages.getFmt("demo.shell.page-echo", "dash.overview"));
        shell.setOnPageChanged(new Consumer<String>() {        // 先挂回调：setNav 自动落首叶即触发一次
            public void accept(String id) { pageEcho.setText(AstMessages.getFmt("demo.shell.page-echo", id)); }
        });
        shell.setNav(Arrays.asList(
                new AstShellPage.NavItem("dash", AstMessages.get("demo.shell.nav-dashboard"), null)
                        .child(new AstShellPage.NavItem("dash.overview", AstMessages.get("demo.shell.nav-overview"),
                                lbl(AstMessages.get("demo.shell.page-overview"))))
                        .child(new AstShellPage.NavItem("dash.devices", AstMessages.get("demo.shell.nav-devices"),
                                lbl(AstMessages.get("demo.shell.page-devices")))),
                new AstShellPage.NavItem("prod", AstMessages.get("demo.shell.nav-production"), null)
                        .child(new AstShellPage.NavItem("prod.orders", AstMessages.get("demo.shell.nav-orders"),
                                shellOrdersTable()))
                        .child(new AstShellPage.NavItem("prod.report", AstMessages.get("demo.shell.nav-report"),
                                lbl(AstMessages.get("demo.shell.page-report")))),
                new AstShellPage.NavItem("quality", AstMessages.get("demo.shell.nav-quality"), null)
                        .child(new AstShellPage.NavItem("quality.spc", AstMessages.get("demo.shell.nav-spc"),
                                lbl(AstMessages.get("demo.shell.page-spc"))))));
        final AstButton collapseBtn = new AstButton(AstMessages.get("demo.shell.collapse"));
        collapseBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                shell.setCollapsed(!shell.isCollapsed());
            }
        });
        fixed(shell, 880, 560);
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.shell.section"),
                row(null, lblWrap(AstMessages.get("demo.shell.hint-nav"))),
                row(null, shell),
                row(null, lbl(AstMessages.get("demo.shell.hint-collapse"))),
                row(null, lbl(AstMessages.get("demo.shell.hint-userarea"))),
                row(null, lblWrap(AstMessages.get("demo.shell.hint-echo"))),
                row(AstMessages.get("demo.common.ops"), collapseBtn, pageEcho)
        ));
        return p;
    }

    /** 工作台壳演示「工单列表」子页：普通 JTable 两列三行示意（任务书口径——子页简单
     *  JLabel/表格示意即可，不嵌其它 demo 件）。 */
    private static JComponent shellOrdersTable() {
        return new JScrollPane(new javax.swing.JTable(new Object[][]{
                {"WO-2026-0448", AstMessages.get("demo.shell.order-status-run")},
                {"WO-2026-0451", AstMessages.get("demo.shell.order-status-wait")},
                {"WO-2026-0455", AstMessages.get("demo.shell.order-status-done")}},
                new String[]{AstMessages.get("demo.shell.order-col-no"),
                        AstMessages.get("demo.shell.order-col-status")}));
    }

    /**
     * 聚合组件页（AstFormList 动态字段组，组合层 composite 包，批七收尾 2026-10-05）：
     * 「联系方式」组（类型 SELECT + 号码 TEXT 必填）；setValues 预填 2 组（演示编辑
     * 回填）；底部「添加」/ 组头「删除」实操（删除后序号自动重排 1..N）；「收集值」
     * 按钮回显 getValues 按组收集结果。
     */
    private static JComponent demoFormList() {
        final String typeL = AstMessages.get("demo.formlist.field-type");
        final String phoneL = AstMessages.get("demo.formlist.field-phone");
        final AstFormList list = new AstFormList(AstMessages.get("demo.formlist.group-label"),
                new AstFormList.GroupSpec(
                        new AstDynamicForm.FieldSpec(typeL, AstDynamicForm.InputType.SELECT)
                                .options(AstMessages.get("demo.formlist.type-mobile"),
                                        AstMessages.get("demo.formlist.type-tel"),
                                        AstMessages.get("demo.formlist.type-email")),
                        new AstDynamicForm.FieldSpec(phoneL, AstDynamicForm.InputType.TEXT).required(true)));
        List<Map<String, String>> preset = new ArrayList<Map<String, String>>();
        Map<String, String> g1 = new LinkedHashMap<String, String>();
        g1.put(typeL, AstMessages.get("demo.formlist.type-mobile"));
        g1.put(phoneL, "138-0013-8000");                       // 号码为业务数据不翻译
        Map<String, String> g2 = new LinkedHashMap<String, String>();
        g2.put(typeL, AstMessages.get("demo.formlist.type-tel"));
        g2.put(phoneL, "0571-8765-4321");
        preset.add(g1);
        preset.add(g2);
        list.setValues(preset);                                // 预填 2 组（不足补建 + 逐组回填）
        final JLabel echo = lbl(AstMessages.get("demo.formlist.echo-init"));
        final AstButton collectBtn = new AstButton(AstMessages.get("demo.formlist.collect"), AstButton.Type.PRIMARY, false);
        collectBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                List<Map<String, String>> vals = list.getValues();
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < vals.size(); i++) {
                    if (i > 0) sb.append("；");
                    sb.append(typeL).append("=").append(vals.get(i).get(typeL))
                            .append(", ").append(phoneL).append("=").append(vals.get(i).get(phoneL));
                }
                echo.setText(AstMessages.getFmt("demo.formlist.collected",
                        String.valueOf(vals.size()), sb.toString()));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.formlist.section"),
                row(null, lblWrap(AstMessages.get("demo.formlist.hint"))),
                row(null, list),
                row(null, lbl(AstMessages.get("demo.formlist.hint-collect"))),
                row(AstMessages.get("demo.common.ops"), collectBtn, echo)
        ));
        return p;
    }

    /**
     * 聚合组件页（AstFormDrawer 抽屉表单，组合层 composite 包，批七收尾 2026-10-05）：
     * 「抽屉编辑」按钮打开两字段表单（名称必填 + 数量默认 18）；三路 echo——提交
     * （SubmitListener 回显值并关抽屉）/ 校验失败（确定按钮追加 listener 读卡片内
     * AstDynamicForm 错误表——闸先行、失败保抽屉时错误非空）/ Esc·×·取消（宿主
     * GlassPane 容器监听：卡片被摘除且未提交 → AstDrawer 既有关闭契约不回调）。
     */
    private static JComponent demoFormDrawer() {
        final String nameL = AstMessages.get("demo.formdrawer.field-name");
        final String qtyL = AstMessages.get("demo.formdrawer.field-qty");
        final JLabel echo = lbl(AstMessages.get("demo.formdrawer.echo-init"));
        final AstButton openBtn = new AstButton(AstMessages.get("demo.formdrawer.open-btn"), AstButton.Type.PRIMARY, false);
        final java.awt.event.ContainerListener[] cancelWatch = {null};   // 每 show 会话一个，重开先摘旧
        openBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                final Window owner = ownerOf(openBtn);
                final boolean[] submitted = {false};
                new AstFormDrawer(AstMessages.get("demo.formdrawer.title"),
                        new AstDynamicForm.FieldSpec(nameL, AstDynamicForm.InputType.TEXT).required(true),
                        new AstDynamicForm.FieldSpec(qtyL, AstDynamicForm.InputType.NUMBER).defaultValue("18"))
                        .show(owner, new AstFormDialog.SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) {
                                submitted[0] = true;            // 先置位：后续卡片摘除不判为取消
                                echo.setText(AstMessages.getFmt("demo.formdrawer.echo-submitted",
                                        values.get(nameL), values.get(qtyL)));
                                return true;                    // true → 滑出关抽屉
                            }
                        });
                // 校验失败路：确定（PRIMARY）按钮追加 listener——校验闸先行（失败置错误行保抽屉），
                // 本 listener 后行读错误表；成功路 submitted 已置位不误报
                final AstDynamicForm form = findFormInDrawer(owner);
                AstButton ok = findDialogPrimaryButton(owner);
                if (form != null && ok != null) {
                    ok.addActionListener(new java.awt.event.ActionListener() {
                        public void actionPerformed(java.awt.event.ActionEvent ev) {
                            if (!submitted[0] && !form.getErrors().isEmpty()) {
                                echo.setText(AstMessages.get("demo.formdrawer.echo-invalid"));
                            }
                        }
                    });
                }
                // 取消路（Esc / × / 取消按钮 / 点遮罩）：AstDrawer 既有关闭契约不回调 onSubmit——
                // GlassPane 容器监听兜底侦测：抽屉卡片不在宿主且未提交 → 取消收场
                Component gpRaw = (owner instanceof javax.swing.RootPaneContainer)
                        ? ((javax.swing.RootPaneContainer) owner).getGlassPane() : null;
                if (gpRaw instanceof Container) {
                    final Container gp = (Container) gpRaw;
                    if (cancelWatch[0] != null) gp.removeContainerListener(cancelWatch[0]);
                    cancelWatch[0] = new java.awt.event.ContainerAdapter() {
                        public void componentRemoved(java.awt.event.ContainerEvent ev) {
                            if (submitted[0]) return;
                            if (findDrawerCardIn(owner) == null) {
                                echo.setText(AstMessages.get("demo.formdrawer.echo-cancel"));
                            }
                        }
                    };
                    gp.addContainerListener(cancelWatch[0]);
                }
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.formdrawer.section"),
                row(null, lblWrap(AstMessages.get("demo.formdrawer.hint"))),
                row(AstMessages.get("demo.common.ops"), openBtn, echo)
        ));
        return p;
    }

    /** FormDrawer 演示：宿主 GlassPane 子树 BFS 定位 AstDrawer 卡片（DrawerPanel 为
     *  ui 包包私有类，按类名匹配——AstFormDrawer.findDrawerCard 同范式）。 */
    private static JComponent findDrawerCardIn(Window owner) {
        if (!(owner instanceof javax.swing.RootPaneContainer)) return null;
        Component gp = ((javax.swing.RootPaneContainer) owner).getGlassPane();
        if (!(gp instanceof Container)) return null;
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(gp);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if ("org.swelement.ui.AstDrawer$DrawerPanel".equals(c.getClass().getName())) return (JComponent) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** FormDrawer 演示：抽屉卡片子树 BFS 定位 AstDynamicForm（校验失败路读错误表用）。 */
    private static AstDynamicForm findFormInDrawer(Window owner) {
        if (!(owner instanceof javax.swing.RootPaneContainer)) return null;
        Component gp = ((javax.swing.RootPaneContainer) owner).getGlassPane();
        if (!(gp instanceof Container)) return null;
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(gp);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstDynamicForm) return (AstDynamicForm) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /**
     * 聚合组件页（AstRecordList 记录列表，ProList 对应，批九 2026-10-06）：设备记录
     * 五要素富行（头像/标题+标签/描述/元信息/操作）×7，内存模式分页（pageSize 3）+
     * 勾选（全选头/行级/回显）+ 刷新按钮；loader 异步通道经 hint 文字说明（V1 demo 内存演示）。
     */
    private static JComponent demoRecordList() {
        final AstRecordList list = new AstRecordList();
        list.setSelectable(true);
        list.setCrossPageSelection(true);   // 批十一 V2：勾选跨页持久（翻页不丢）
        list.setPageSize(3);
        list.setData(deviceRecordSpecs());
        final JLabel echo = lbl(AstMessages.getFmt("demo.record-list.checked-echo", 0));
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.record-list.section"),
                row(null, lblWrap(AstMessages.get("demo.record-list.hint"))),
                row(null, fixed(list, 680, 380),
                        trigger(AstMessages.get("demo.record-list.refresh"), new Runnable() { public void run() { list.refresh(); } }),
                        trigger(AstMessages.get("demo.record-list.cross-page"), new Runnable() { public void run() {
                            list.setCrossPageSelection(!list.isCrossPageSelection());
                            echo.setText(AstMessages.getFmt("demo.record-list.checked-echo",
                                    list.getCheckedRecords().size()));
                        } }),
                        trigger(AstMessages.get("demo.record-list.checked"), new Runnable() { public void run() {
                            echo.setText(AstMessages.getFmt("demo.record-list.checked-echo",
                                    list.getCheckedRecords().size()));
                        } }),
                        echo)
        ));
        return p;
    }

    /**
     * 聚合组件页（AstIqcCard 来料检验，新场景批十九 2026-10-06）：轴承来料抽检——
     * 三检验项目逐项判定（可改判）、结论建议实时刷新（待检/合格/不合格）、任一不合格
     * 时「让步接收」可用、全判后提交（回调 + 全卡锁定）。
     */
    private static JComponent demoFloatButton() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.floatbutton.section")));
        final javax.swing.JTextArea area = new javax.swing.JTextArea(12, 44);
        area.setEditable(false);
        area.setText(AstMessages.get("demo.floatbutton.lorem"));
        final javax.swing.JScrollPane sp = new javax.swing.JScrollPane(area);
        final AstFloatButton top = new AstFloatButton(AstIcon.Type.CARET_UP,
                AstMessages.get("demo.floatbutton.top"));
        top.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                sp.getVerticalScrollBar().setValue(0);
            }
        });
        final AstFloatButton add = new AstFloatButton(AstIcon.Type.PLUS,
                AstMessages.get("demo.floatbutton.new-wo"));
        // 悬浮层：JLayeredPane 上层放钮、下层滚动内容（角位 Absolute 定位由宿主承担）
        final javax.swing.JLayeredPane layers = new javax.swing.JLayeredPane();
        layers.setPreferredSize(new java.awt.Dimension(560, 240));
        layers.add(sp, javax.swing.JLayeredPane.DEFAULT_LAYER);
        layers.add(top, Integer.valueOf(100));
        layers.add(add, Integer.valueOf(100));
        layers.addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentResized(java.awt.event.ComponentEvent e) {
                sp.setBounds(12, 12, layers.getWidth() - 24, layers.getHeight() - 24);
                // 钮 52×52（40 圆底 + 四周 6px hover 放大/投影余量）：定位按圆缘 12px 贴角
                // ——原点 = 容器边 − (D+PAD+6) = 58；两钮圆缘间距保持 8px
                top.setBounds(layers.getWidth() - 58, layers.getHeight() - 58, 52, 52);
                add.setBounds(layers.getWidth() - 106, layers.getHeight() - 58, 52, 52);
            }
        });
        p.add(row(null, fixed(layers, 560, 240)));
        p.add(row(null, lbl(AstMessages.get("demo.floatbutton.hint"))));
        return p;
    }

    /**
     * Backtop 演示页（W1-3）：长内容滚动区 + JLayeredPane 右下角回顶钮
     * （bind 滚动容器，滚过 400px 浮现，点击平滑回顶；角位定位由宿主承担——FloatButton 同款）。
     */
    private static JComponent demoBacktop() {
        JPanel p = vstack();
        final javax.swing.JTextArea area = new javax.swing.JTextArea(40, 40);
        area.setEditable(false);
        area.setText("line 0\n");
        for (int i = 1; i < 40; i++) area.append("line " + i + "\n");
        final javax.swing.JScrollPane sp = new javax.swing.JScrollPane(area);
        final AstBacktop top = new AstBacktop();
        // 悬浮层：下层滚动内容、上层角位回顶钮（componentResized 联动重定位）
        final javax.swing.JLayeredPane layers = new javax.swing.JLayeredPane();
        layers.setPreferredSize(new java.awt.Dimension(560, 260));
        layers.add(sp, javax.swing.JLayeredPane.DEFAULT_LAYER);
        layers.add(top, Integer.valueOf(100));
        layers.addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentResized(java.awt.event.ComponentEvent e) {
                sp.setBounds(12, 12, layers.getWidth() - 24, layers.getHeight() - 24);
                java.awt.Dimension ps = top.getPreferredSize();
                top.setBounds(layers.getWidth() - 20 - ps.width, layers.getHeight() - 20 - ps.height, ps.width, ps.height);
            }
        });
        top.bind(sp);
        p.add(section(AstMessages.get("demo.backtop.section"),
                row(null, fixed(layers, 560, 260))
        ));
        p.add(row(null, lbl(AstMessages.get("demo.backtop.hint"))));
        return p;
    }

    /** W4-3 颜色选择器 demo 页：选色 + 实时预览色块。 */
    private static JComponent demoColorPicker() {
        JPanel p = vstack();
        final AstColorPicker cp = new AstColorPicker(new java.awt.Color(0x40, 0x9E, 0xFF));
        final JPanel preview = new JPanel();
        preview.setPreferredSize(new java.awt.Dimension(80, 40));
        preview.setBackground(cp.getColor());
        cp.setColorListener(new java.util.function.Consumer<java.awt.Color>() {
            /** 预览联动。 */
            public void accept(java.awt.Color c) { preview.setBackground(c); }
        });
        p.add(section(AstMessages.get("demo.colorpicker.section"),
                row(null, cp, preview, lbl(AstMessages.get("demo.colorpicker.hint")))
        ));
        return p;
    }

    /** W4-2 LLM 表单生成页：schema 编辑区 + 生成钮 + 即时渲染区（错误精确回显）。 */
    private static JComponent demoLlmForm() {
        JPanel p = vstack();
        final javax.swing.JTextArea editor = new javax.swing.JTextArea(10, 34);
        editor.setText("{\"fields\":["
                + "{\"label\":\"设备编号\",\"type\":\"TEXT\",\"required\":true,\"regex\":\"^CNC-\\d+$\"},"
                + "{\"label\":\"产线\",\"type\":\"RADIO\",\"options\":[\"一线\",\"二线\",\"三线\"]},"
                + "{\"label\":\"点检日期\",\"type\":\"DATE\"},"
                + "{\"label\":\"润滑正常\",\"type\":\"SWITCH\",\"defaultValue\":\"true\"},"
                + "{\"label\":\"异常备注\",\"type\":\"TEXTAREA\"}]}");
        final JLabel status = lbl(AstMessages.get("demo.llmform.sample"));
        final JPanel host = new JPanel(new java.awt.BorderLayout());
        host.setOpaque(false);
        final AstButton build = new AstButton(AstMessages.get("demo.llmform.build"), AstButton.Type.PRIMARY, false);
        build.addActionListener(new java.awt.event.ActionListener() {
            /** 生成：校验 → 渲染或错误回显。 */
            public void actionPerformed(java.awt.event.ActionEvent e) {
                java.util.List<String> errs = DynamicFormSchema.validate(editor.getText());
                host.removeAll();
                if (errs.isEmpty()) {
                    AstDynamicForm form = new AstDynamicForm();
                    for (AstDynamicForm.FieldSpec s : DynamicFormSchema.fromJson(editor.getText())) form.addFieldSpec(s);
                    form.build();
                    host.add(form, java.awt.BorderLayout.CENTER);
                    status.setText(AstMessages.getFmt("demo.llmform.valid", form.getSpecCount()));
                } else {
                    StringBuilder sb = new StringBuilder("<html>");
                    for (String er : errs) sb.append(er).append("<br>");
                    status.setText(sb.append("</html>").toString());
                }
                host.revalidate();
                host.repaint();
            }
        });
        JPanel top = row(null, build, status);
        javax.swing.JScrollPane sp = new javax.swing.JScrollPane(editor);
        sp.setPreferredSize(new java.awt.Dimension(480, 180));
        p.add(section(AstMessages.get("demo.llmform.section"),
                top, row(null, sp), row(null, fixed(host, 480, 300)),
                row(null, lbl(AstMessages.get("demo.llmform.hint")))
        ));
        return p;
    }

    /** 全局命令面板实例（demo 页注册示例命令 + 挂 Showcase 窗承载 Ctrl+K）。 */
    private static AstCommandPalette sharedPalette;

    /** W4-1 命令面板 demo 页：说明 + 三条示例命令（点击/热键均可唤起）。 */
    private static JComponent demoPalette() {
        JPanel p = vstack();
        javax.swing.JButton openBtn = new javax.swing.JButton(AstMessages.get("demo.component.palette") + " (Ctrl+K)");
        openBtn.addActionListener(new java.awt.event.ActionListener() {
            /** 点钮唤起。 */
            public void actionPerformed(java.awt.event.ActionEvent e) { sharedPalette.showPalette(); }
        });
        p.add(section(AstMessages.get("demo.palette.section"),
                row(null, openBtn, lbl(AstMessages.get("demo.palette.hint")))
        ));
        return p;
    }

    /** W3-1 品牌主题热切页：预设品牌色板一键 overlay + 全库切换（过渡动画白得）+ 恢复默认。 */
    private static JComponent demoThemer() {
        JPanel p = vstack();
        final int[][] swatches = {
                {0x1E, 0x6F, 0xFF}, {0x00, 0x96, 0x88}, {0x7C, 0x4D, 0xFF},
                {0xE6, 0x5C, 0x00}, {0xC2, 0x18, 0x5B}, {0x2E, 0x7D, 0x32}};
        JPanel rowSw = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 8));
        rowSw.setOpaque(false);
        for (final int[] rgb : swatches) {
            final AstButton b = new AstButton(String.format("#%02X%02X%02X", rgb[0], rgb[1], rgb[2]),
                    AstButton.Type.DEFAULT, true);
            b.addActionListener(new java.awt.event.ActionListener() {
                /** 点色板：overlay 当前基座（保持明暗）→ 热切。 */
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    org.swelement.core.theme.Theme base = org.swelement.core.theme.ThemeManager.getCurrent().isDark()
                            ? (org.swelement.core.theme.Theme) new org.swelement.core.theme.ElementDarkTheme()
                            : (org.swelement.core.theme.Theme) new org.swelement.core.theme.ElementLightTheme();
                    org.swelement.core.theme.Theme brand = BrandTheme.overlay(base)
                            .primary(new java.awt.Color(rgb[0], rgb[1], rgb[2])).build();
                    org.swelement.core.theme.ThemeManager.setCurrent(brand.getName());
                }
            });
            rowSw.add(b);
        }
        final AstButton reset = new AstButton(AstMessages.get("demo.themer.reset"));
        reset.addActionListener(new java.awt.event.ActionListener() {
            /** 恢复 Element 默认主题。 */
            public void actionPerformed(java.awt.event.ActionEvent e) {
                org.swelement.core.theme.ThemeManager.setCurrent(
                        org.swelement.core.theme.ThemeManager.getCurrent().isDark() ? "element-dark" : "element-light");
            }
        });
        rowSw.add(reset);
        p.add(section(AstMessages.get("demo.themer.section"), rowSw));
        // W3-2 密度档切换（AstSegmented 三档——全库控件高度梯热切）
        final org.swelement.ui.AstSegmented densitySeg = new org.swelement.ui.AstSegmented()
                .addItem(AstMessages.get("demo.themer.density-compact"))
                .addItem(AstMessages.get("demo.themer.density-default"))
                .addItem(AstMessages.get("demo.themer.density-large"));
        densitySeg.addSelectionListener(new java.util.function.IntConsumer() {
            /** 档切换：COMPACT/DEFAULT/LARGE 热切（广播重排）。 */
            public void accept(int i) {
                org.swelement.core.theme.ThemeManager.setDensity(
                        i == 0 ? org.swelement.core.theme.Density.COMPACT
                                : i == 2 ? org.swelement.core.theme.Density.LARGE
                                : org.swelement.core.theme.Density.DEFAULT);
            }
        });
        densitySeg.setSelectedIndex(1);
        JPanel rowDen = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 8));
        rowDen.setOpaque(false);
        rowDen.add(lbl(AstMessages.get("demo.themer.density")));
        rowDen.add(densitySeg);
        p.add(section(AstMessages.get("demo.themer.section"), rowDen));
        p.add(row(null, lbl(AstMessages.get("demo.themer.hint"))));
        return p;
    }

    private static JComponent demoAvatarGroup() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.avatargroup.section")));
        // 早班班组：5 展示 + 3 超出
        final AstAvatarGroup shift = new AstAvatarGroup();
        shift.addMembers("张三", "李四", "王五", "赵六", "钱七");
        shift.setOverflow(3);
        // 审批链：2 展示
        final AstAvatarGroup chain = new AstAvatarGroup();
        chain.addMembers("孙九", "周十");
        chain.setSize(40);
        p.add(row(null, shift, chain));
        p.add(row(null, lbl(AstMessages.get("demo.avatargroup.hint"))));
        return p;
    }

    private static JComponent demoAffix() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.affix.section")));
        // 长内容 + 吸顶条（标题 + 操作钮），列头机制吸顶，滚动出现投影线
        JPanel longContent = new JPanel();
        longContent.setLayout(new javax.swing.BoxLayout(longContent, javax.swing.BoxLayout.Y_AXIS));
        for (int i = 1; i <= 6; i++) {
            AstCard seg = new AstCard(AstMessages.get("demo.affix.sect") + " " + i);
            seg.setPreferredSize(new java.awt.Dimension(560, 180));
            longContent.add(seg);
        }
        final javax.swing.JScrollPane sp = new javax.swing.JScrollPane(longContent);
        sp.setPreferredSize(new java.awt.Dimension(580, 260));
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setOpaque(false);
        bar.add(lbl("WO-2601-001 · " + AstMessages.get("demo.affix.sect") + " 1-6"), BorderLayout.CENTER);
        final AstAffix affix = new AstAffix(bar);
        affix.bind(sp);
        sp.setColumnHeaderView(affix);   // Swing 列头机制 = 原生吸顶（setColumnHeaderView 收组件）
        p.add(row(null, fixed(sp, 580, 280)));
        p.add(row(null, lbl(AstMessages.get("demo.affix.hint"))));
        return p;
    }

    private static JComponent demoAnchor() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.anchor.section")));
        // 三个目标段 + 滚动窗格 + 右侧锚点条（点击跳转 / 滚动联动高亮）
        JPanel content = new JPanel();
        content.setLayout(new javax.swing.BoxLayout(content, javax.swing.BoxLayout.Y_AXIS));
        AstCard[] secs = new AstCard[3];
        for (int i = 0; i < 3; i++) {
            secs[i] = new AstCard(AstMessages.get("demo.anchor.sect") + " " + (i + 1));
            secs[i].setPreferredSize(new java.awt.Dimension(560, 260));
            content.add(secs[i]);
        }
        final javax.swing.JScrollPane sp = new javax.swing.JScrollPane(content);
        sp.setPreferredSize(new java.awt.Dimension(580, 240));
        final AstAnchor anchor = new AstAnchor(
                new AstAnchor.AnchorItem(AstMessages.get("demo.anchor.sect") + " 1", secs[0]),
                new AstAnchor.AnchorItem(AstMessages.get("demo.anchor.sect") + " 2", secs[1]),
                new AstAnchor.AnchorItem(AstMessages.get("demo.anchor.sect") + " 3", secs[2]));
        anchor.bind(sp);
        JPanel duo = new JPanel(new BorderLayout(12, 0));
        duo.setOpaque(false);
        duo.add(sp, BorderLayout.CENTER);
        duo.add(anchor, BorderLayout.EAST);
        p.add(row(null, fixed(duo, 720, 260)));
        p.add(row(null, lbl(AstMessages.get("demo.anchor.hint"))));
        return p;
    }

    private static JComponent demoResult() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.result.section")));
        // 报工完成（SUCCESS + 副标题 + 双钮）
        final AstResult ok = new AstResult(AstResult.Type.SUCCESS, "报工完成");
        ok.setSubtitle("工单 WO-2601-001 · 产量 500 件 · 直通率 98.2%");
        ok.addAction(new AstButton(AstMessages.get("demo.result.print"), AstButton.Type.PRIMARY, false));
        ok.addAction(new AstButton(AstMessages.get("demo.result.back"), AstButton.Type.DEFAULT, false));
        // 提交失败（ERROR + 重试）
        final AstResult fail = new AstResult(AstResult.Type.ERROR, "提交失败");
        fail.setSubtitle("网络中断 · 已保留本地草稿");
        fail.addAction(new AstButton(AstMessages.get("demo.result.retry"), AstButton.Type.PRIMARY, false));
        JPanel duo = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 24, 8));
        duo.setOpaque(false);
        duo.add(fixed(ok, 360, 280));
        duo.add(fixed(fail, 360, 280));
        // 批六十九二期：换型触发图标画入（左卡循环 SUCCESS→WARNING→ERROR→INFO）
        final AstResult.Type[] cycle = {AstResult.Type.WARNING, AstResult.Type.ERROR,
                AstResult.Type.INFO, AstResult.Type.SUCCESS};
        final int[] ti = {0};
        AstButton swap = new AstButton(AstMessages.get("demo.result.switch"),
                AstButton.Type.PRIMARY, false);
        swap.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                ok.setType(cycle[ti[0] % cycle.length]);
                ti[0]++;
            }
        });
        p.add(row(null, duo));
        p.add(row(null, swap));
        p.add(row(null, lbl(AstMessages.get("demo.result.hint"))));
        return p;
    }

    private static JComponent demoTour() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.tour.section")));
        // 三个伪目标（真实场景 = 页面组件）+ 开始钮启动引导
        final AstTag t1 = new AstTag("目标一 · 筛选区", AstTag.Type.INFO, false);
        final AstTag t2 = new AstTag("目标二 · 工单表", AstTag.Type.PRIMARY, false);
        final AstTag t3 = new AstTag("目标三 · 导出组", AstTag.Type.SUCCESS, false);
        JPanel targets = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 16, 8));
        targets.setOpaque(false);
        targets.add(t1);
        targets.add(t2);
        targets.add(t3);
        final AstTour tour = new AstTour(
                new AstTour.TourStep(t1, "筛选", "按产线 / 日期过滤工单列表"),
                new AstTour.TourStep(t2, "工单表", "双击行进入工单详情"),
                new AstTour.TourStep(t3, "导出", "CSV / TSV / Excel / HTML / 打印五路导出"));
        AstButton start = new AstButton(AstMessages.get("demo.tour.start"), AstButton.Type.PRIMARY, false);
        start.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // 从事件源按钮向上取本演示页 RootPane（遮罩换装 glassPane）
                tour.start(javax.swing.SwingUtilities.getRootPane((java.awt.Component) e.getSource()));
            }
        });
        p.add(row(null, targets));
        p.add(row(null, start, lbl(AstMessages.get("demo.tour.hint"))));
        return p;
    }

    private static JComponent demoWatermark() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.watermark.section")));
        // 内层：来料检验实景卡（内容照常交互）——水印原位包装
        final AstIqcCard card = new AstIqcCard("IQC-20261010-01");
        card.setInfo("轴承 6204ZZ", "B-2210", "华东轴承");
        card.setItems(
                new AstIqcCard.IqcItem("外观").spec("无锈蚀划伤").method("目测"),
                new AstIqcCard.IqcItem("外径").spec("φ20+0/-0.01").method("千分尺"));
        final AstWatermark wm = new AstWatermark(card, "内审资料 · 张三");
        p.add(row(null, fixed(wm, 720, 300)));
        // 变体：更密 + 更陡
        final AstWatermark wm2 = new AstWatermark(new AstCard(AstMessages.get("demo.watermark.section")), "工号 10086");
        wm2.setGap(72);
        wm2.setRotation(-35);
        p.add(row(null, fixed(wm2, 360, 140)));
        p.add(row(null, lbl(AstMessages.get("demo.watermark.hint"))));
        return p;
    }

    private static JComponent demoChecklistCard() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.checklistcard.section")));
        final AstChecklistCard card = new AstChecklistCard("CNC-01 班前点检 · 2026-10-10 早班");
        card.setInfo("立式加工中心 VMC-850", "CNC-01", "张三");
        card.setItems(
                new AstChecklistCard.CheckItem("液压油位").standard("两刻度线之间").cycle("班前"),
                new AstChecklistCard.CheckItem("气压").standard("0.5±0.05 MPa").cycle("班前"),
                new AstChecklistCard.CheckItem("导轨润滑").cycle("每周"),
                new AstChecklistCard.CheckItem("急停按钮").standard("按下复位有效").cycle("班前"));
        // 实景：两项已点检正常、一项异常带备注、一项待检——提交钮因未检置灰
        card.okItem(0);
        card.abnormalItem(1);
        card.setAbnormalNote(1, "表压 0.32，低于下限——已报维修工单 GX-1024");
        card.okItem(3);
        card.setOnSubmit(new AstChecklistCard.SubmitListener() {
            public void onSubmit(AstChecklistCard.CheckResult r, java.util.List<Integer> abnormalIndexes) {
                AstNotification.success(AstMessages.get("checklist.submitted"),
                        r.name() + " · abnormal=" + abnormalIndexes);
            }
        });
        p.add(row(null, fixed(card, 720, 320)));
        p.add(row(null, lbl(AstMessages.get("demo.checklistcard.hint"))));
        return p;
    }

    private static JComponent demoToolLifeView() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.toollife.section")));
        final AstToolLifeView view = new AstToolLifeView("一号车间 · 刀具寿命");
        // 四态实景：临期 92% / 在用 20% / 到期 100% / 已换（60%）
        final AstToolLifeView.ToolItem t1 =
                new AstToolLifeView.ToolItem("T01", "φ12 立铣刀", 460, 500).station("CNC-01");
        final AstToolLifeView.ToolItem t2 =
                new AstToolLifeView.ToolItem("T02", "φ8 钻头", 120, 600).station("CNC-02");
        final AstToolLifeView.ToolItem t3 =
                new AstToolLifeView.ToolItem("T03", "φ10 铰刀", 300, 300).station("CNC-01");
        final AstToolLifeView.ToolItem t4 =
                new AstToolLifeView.ToolItem("T04", "φ16 面铣刀", 300, 500).station("CNC-03");
        view.setTools(t1, t2, t3, t4);
        view.replace(t4);
        view.setOnReplaced(new AstToolLifeView.ToolListener() {
            public void onReplaced(AstToolLifeView.ToolItem tool) {
                AstNotification.success(AstMessages.get("toollife.status.replaced"),
                        tool.getCode() + " · " + tool.getStation());
            }
        });
        p.add(row(null, fixed(view, 760, 300)));
        p.add(row(null, lbl(AstMessages.get("demo.toollife.hint"))));
        return p;
    }

    private static JComponent demoScheduleBoard() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.scheduleboard.section")));
        final AstScheduleBoard board = new AstScheduleBoard(
                "十月上旬 · 一车间排产", "早班", "中班", "夜班");
        // L1：早班执行中（增量汇报过）/ 中班已排 / 夜班延误
        final AstScheduleBoard.WorkOrder w1 =
                new AstScheduleBoard.WorkOrder("WO-2601-001", "L1 一号线", "早班", 500).product("XF-300 变速箱");
        final AstScheduleBoard.WorkOrder w2 =
                new AstScheduleBoard.WorkOrder("WO-2601-002", "L1 一号线", "中班", 400).product("轴承座");
        final AstScheduleBoard.WorkOrder w3 =
                new AstScheduleBoard.WorkOrder("WO-2601-003", "L1 一号线", "夜班", 350).product("输出轴");
        // L2：早班已完成 / 夜班已排（中班空槽——版位可视化）
        final AstScheduleBoard.WorkOrder w4 =
                new AstScheduleBoard.WorkOrder("WO-2601-004", "L2 二号线", "早班", 300).product("法兰盘");
        final AstScheduleBoard.WorkOrder w5 =
                new AstScheduleBoard.WorkOrder("WO-2601-005", "L2 二号线", "夜班", 200).product("端盖");
        board.setOrders(w1, w2, w3, w4, w5);
        board.start(w1);
        board.updateProgress(w1, 180);   // 执行中增量汇报（进度条 36%）
        board.complete(w4);
        board.delay(w3);
        // 点击选中回调：右下回显选中单号
        final JLabel echo = lbl("-");
        board.setOnOrderClicked(new AstScheduleBoard.OrderClickListener() {
            public void onOrderClicked(AstScheduleBoard.WorkOrder o) {
                echo.setText(o.getOrderNo());
            }
        });
        p.add(row(null, fixed(board, 880, 360)));
        p.add(row(null, lbl(AstMessages.get("demo.scheduleboard.hint")), echo));
        return p;
    }

    private static JComponent demoIqcCard() {
        final AstIqcCard card = new AstIqcCard(AstMessages.get("demo.iqc.title"));
        card.setInfo(AstMessages.get("demo.iqc.material"),
                AstMessages.get("demo.iqc.batch"), AstMessages.get("demo.iqc.supplier"));
        card.setItems(
                new AstIqcCard.IqcItem(AstMessages.get("demo.iqc.i1"))
                        .spec(AstMessages.get("demo.iqc.i1s")).method(AstMessages.get("demo.iqc.i1m")),
                new AstIqcCard.IqcItem(AstMessages.get("demo.iqc.i2"))
                        .spec(AstMessages.get("demo.iqc.i2s")).method(AstMessages.get("demo.iqc.i2m")),
                new AstIqcCard.IqcItem(AstMessages.get("demo.iqc.i3"))
                        .spec(AstMessages.get("demo.iqc.i3s")));
        card.setOnSubmit(new AstIqcCard.SubmitListener() {
            public void onSubmit(AstIqcCard.Verdict v, java.util.List<Integer> failIndexes, boolean concession) {
                AstNotification.success(AstMessages.get("demo.iqc.submitted-title"),
                        v.name() + (concession ? " · " + AstMessages.get("iqc.btn-concession") : "")
                                + " · fail=" + failIndexes);
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.iqc.section"),
                row(null, lblWrap(AstMessages.get("demo.iqc.hint"))),
                row(null, fixed(card, 560, 360))
        ));
        return p;
    }

    /**
     * 聚合组件页（AstHandoverLog 交接班日志，新场景批十八 2026-10-06）：早班→中班交接——
     * 待办移交（三项：一项第 2 班警示、一项完成划线）+ 交接记录（两条：一条已确认、一条
     * 待确认行内「确认」实操 → 状态翻转 + 通知回显）。
     */
    private static JComponent demoHandoverLog() {
        final AstHandoverLog log = new AstHandoverLog(AstMessages.get("demo.handover.title"));
        log.setTodos(
                new AstHandoverLog.TodoItem(AstMessages.get("demo.handover.t1")).carried(2),
                new AstHandoverLog.TodoItem(AstMessages.get("demo.handover.t2")),
                new AstHandoverLog.TodoItem(AstMessages.get("demo.handover.t3")));
        log.setEntries(
                new AstHandoverLog.HandoverEntry(AstMessages.get("demo.handover.shift-1"))
                        .toShift(AstMessages.get("demo.handover.shift-2"))
                        .from(AstMessages.get("demo.approval.actor-1"))
                        .to(AstMessages.get("demo.approval.actor-2")).time("06:00")
                        .note(AstMessages.get("demo.handover.n1")),
                new AstHandoverLog.HandoverEntry(AstMessages.get("demo.handover.shift-2"))
                        .toShift(AstMessages.get("demo.handover.shift-3"))
                        .from(AstMessages.get("demo.approval.actor-2"))
                        .to(AstMessages.get("demo.approval.actor-3")).time("14:00")
                        .note(AstMessages.get("demo.handover.n2")));
        log.setOnConfirmed(new AstHandoverLog.ConfirmListener() {
            public void onConfirmed(AstHandoverLog.HandoverEntry e, String by) {
                AstNotification.success(AstMessages.get("demo.handover.confirmed"),
                        AstMessages.getFmt("demo.approval.echo", by));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.handover.section"),
                row(null, lblWrap(AstMessages.get("demo.handover.hint"))),
                row(null, fixed(log, 640, 380))
        ));
        return p;
    }

    /**
     * 聚合组件页（AstAndonBoard 安灯看板，新场景批十七 2026-10-06）：一号产线四呼叫
     * （设备/质量/物料/求助各一）——统计头随流转刷新；行内操作（响应→解决/升级）实操，
     * 非法迁移拒绝（终态无钮）；状态过滤按钮（待响应视图 ↔ 全量）。
     */
    private static JComponent demoAndonBoard() {
        final AstAndonBoard board = new AstAndonBoard(AstMessages.get("demo.andon.title"));
        final AstAndonBoard.AndonCall c1 = new AstAndonBoard.AndonCall(
                AstAndonBoard.CallType.EQUIPMENT, "T3").line("L1")
                .reporter(AstMessages.get("demo.approval.actor-1")).time("14:02")
                .description(AstMessages.get("demo.andon.d1"));
        final AstAndonBoard.AndonCall c2 = new AstAndonBoard.AndonCall(
                AstAndonBoard.CallType.QUALITY, "T4").line("L1")
                .reporter(AstMessages.get("demo.approval.actor-2")).time("14:11")
                .description(AstMessages.get("demo.andon.d2"));
        final AstAndonBoard.AndonCall c3 = new AstAndonBoard.AndonCall(
                AstAndonBoard.CallType.MATERIAL, "T5").line("L1")
                .reporter(AstMessages.get("demo.approval.actor-3")).time("14:25");
        final AstAndonBoard.AndonCall c4 = new AstAndonBoard.AndonCall(
                AstAndonBoard.CallType.HELP, "T6").line("L1")
                .reporter(AstMessages.get("demo.approval.actor-1")).time("14:30");
        board.setCalls(c1, c2, c3, c4);
        board.setOnCallChanged(new AstAndonBoard.CallListener() {
            public void onCallChanged(AstAndonBoard.AndonCall call,
                    AstAndonBoard.CallStatus from, AstAndonBoard.CallStatus to) {
                AstNotification.info(AstMessages.get("demo.andon.changed"),
                        AstMessages.getFmt("demo.andon.echo", call.getStation(), to.name()));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.andon.section"),
                row(null, lblWrap(AstMessages.get("demo.andon.hint"))),
                row(null, fixed(board, 640, 360),
                        trigger(AstMessages.get("demo.andon.filter-open"), new Runnable() { public void run() {
                            board.statusFilter(AstAndonBoard.CallStatus.OPEN);
                        } }),
                        trigger(AstMessages.get("demo.andon.filter-all"), new Runnable() { public void run() {
                            board.statusFilter((AstAndonBoard.CallStatus[]) null);
                        } }))
        ));
        return p;
    }

    /**
     * 聚合组件页（AstApprovalView 审批视图，新场景批十六 2026-10-06）：工单报工审批——
     * 记录时间线（五种动作节点色）+ 待审批状态徽标 + 意见/同意/驳回实操（驳回空意见被门禁
     * 拦下红字提示；通过后业务驱动状态翻转、操作区收起）。
     */
    private static JComponent demoApprovalView() {
        final AstApprovalView view = new AstApprovalView(AstMessages.get("demo.approval.title"));
        view.setRecords(
                new AstApprovalView.ApprovalRecord(AstMessages.get("demo.approval.actor-1"))
                        .action(AstApprovalView.Action.SUBMITTED).time("10-06 09:12"),
                new AstApprovalView.ApprovalRecord(AstMessages.get("demo.approval.actor-2"))
                        .action(AstApprovalView.Action.RETURNED).time("10-06 11:40")
                        .comment(AstMessages.get("demo.approval.c1")),
                new AstApprovalView.ApprovalRecord(AstMessages.get("demo.approval.actor-3"))
                        .action(AstApprovalView.Action.TRANSFERRED).time("10-06 13:05"));
        view.setOnAction(new AstApprovalView.ActionListener() {
            public void onAction(boolean approved, String comment) {
                // 记录追加归业务（组件回调语义）；demo 演示状态翻转 + 回显
                view.setStatus(approved ? AstApprovalView.Status.APPROVED : AstApprovalView.Status.REJECTED);
                AstNotification.success(
                        AstMessages.get(approved ? "approval.status.approved" : "approval.status.rejected"),
                        AstMessages.getFmt("demo.approval.echo", comment));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.approval.section"),
                row(null, lblWrap(AstMessages.get("demo.approval.hint"))),
                row(null, fixed(view, 460, 420))
        ));
        return p;
    }

    /**
     * 聚合组件页（AstDescCard 描述卡，ProDescriptions 对应，批十三 2026-10-06）：
     * 设备档案四条目（编号必填）——「编辑」进编辑态（AstDynamicForm：必填校验/错误行
     * 白得）、「保存」提交（校验失败留编辑态、通过落值回浏览 + 通知回显）。
     */
    private static JComponent demoDescCard() {
        final AstDescCard card = new AstDescCard(AstMessages.get("demo.desc-card.title"));
        card.setItems(
                new AstDescCard.ItemSpec(AstMessages.get("demo.desc-card.f-no"))
                        .value("CNC-01").required(true),
                new AstDescCard.ItemSpec(AstMessages.get("demo.desc-card.f-owner"))
                        .value(AstMessages.get("demo.desc-card.owner")),
                new AstDescCard.ItemSpec(AstMessages.get("demo.desc-card.f-loc"))
                        .value(AstMessages.get("demo.record-list.extra-t3")),
                new AstDescCard.ItemSpec(AstMessages.get("demo.desc-card.f-date"))
                        .value("2026-03-12"));
        card.setOnSaved(new AstDescCard.SaveListener() {
            public void onSaved(java.util.Map<String, String> newValues) {
                AstNotification.success(AstMessages.get("demo.desc-card.saved-title"),
                        AstMessages.getFmt("demo.desc-card.saved", newValues.size()));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.desc-card.section"),
                row(null, lblWrap(AstMessages.get("demo.desc-card.hint"))),
                row(null, fixed(card, 460, 300))
        ));
        return p;
    }

    /**
     * 聚合组件页（AstSectionCard 区块卡，ProCard 对应，批十 2026-10-06）：① 折叠卡
     * （产能统计——setCollapsible + 头部 extra 元信息 + 单内容统计行）；② 页签卡
     * （实时/历史两页签 + 切换加载按钮——setLoading 骨架覆盖，循环仅加载期间运行）。
     */
    private static JComponent demoSectionCard() {
        AstSectionCard stats = new AstSectionCard(AstMessages.get("demo.section-card.title-stats"));
        stats.setCollapsible(true);
        stats.addExtra(lbl(AstMessages.get("demo.record-list.extra-t3")));
        JPanel statBody = vstack();
        statBody.add(row(null, lbl(AstMessages.get("demo.section-card.live-row-1"))));
        statBody.add(row(null, lbl(AstMessages.get("demo.section-card.live-row-2"))));
        stats.setContent(statBody);

        final AstSectionCard tabbed = new AstSectionCard(AstMessages.get("demo.section-card.title-stats"));
        tabbed.setTabs(AstMessages.get("demo.section-card.tab-live"),
                AstMessages.get("demo.section-card.tab-history"));
        JPanel live = vstack();
        live.add(row(null, lbl(AstMessages.get("demo.section-card.live-row-1"))));
        live.add(row(null, lbl(AstMessages.get("demo.section-card.live-row-2"))));
        tabbed.setTabContent(0, live);
        tabbed.setTabContent(1, row(null, lbl(AstMessages.get("demo.section-card.history-row"))));

        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.section-card.section"),
                row(null, lblWrap(AstMessages.get("demo.section-card.hint"))),
                row(null, fixed(stats, 360, 220),
                        fixed(tabbed, 360, 220),
                        trigger(AstMessages.get("demo.section-card.toggle-loading"), new Runnable() { public void run() {
                            tabbed.setLoading(!tabbed.isLoading());
                        } }))
        ));
        return p;
    }

    /** 设备记录样例数据（五要素各形态覆盖：头像有无/标签色档/描述行数/元信息/行操作）。 */
    private static java.util.List<AstRecordList.RecordSpec> deviceRecordSpecs() {
        java.util.List<AstRecordList.RecordSpec> rs = new java.util.ArrayList<AstRecordList.RecordSpec>();
        rs.add(new AstRecordList.RecordSpec("CNC-01 加工中心").tag("运行中", AstTag.Type.SUCCESS)
                .description("主轴 8,400 rpm · 温度 82°C", "当前工单 WO-2211 · 工序 精铣")
                .avatar('C').extra(lbl(AstMessages.get("demo.record-list.extra-t3")))
                .actions(new AstButton(AstMessages.get("demo.record-list.detail"), AstButton.Type.DEFAULT, true)));
        rs.add(new AstRecordList.RecordSpec("热处理炉 F-02").tag("升温中", AstTag.Type.WARNING)
                .description("炉温 612 ℃ · 保温 40min").avatar('F', new java.awt.Color(0xE6A23C)));
        rs.add(new AstRecordList.RecordSpec("AGV-02 搬运车").tag("充电", AstTag.Type.INFO)
                .description("电量 34% · 充电桩 P2"));
        rs.add(new AstRecordList.RecordSpec("质检台 Q-01").tag("空闲", AstTag.Type.INFO)
                .description("待检批次 0 · 上次完成 14:20"));
        rs.add(new AstRecordList.RecordSpec("CNC-02 车床").tag("报警", AstTag.Type.DANGER)
                .description("E201 液压过低 · 已停机", "责任人 王工")
                .avatar('C').extra(lbl(AstMessages.get("demo.record-list.extra-t3"))));
        rs.add(new AstRecordList.RecordSpec("装配线 L-01").tag("运行中", AstTag.Type.SUCCESS)
                .description("节拍 42s/件 · 在制 18"));
        rs.add(new AstRecordList.RecordSpec("空压机 A-01").tag("待机", AstTag.Type.WARNING)
                .description("压力 0.62 MPa"));
        return rs;
    }

    private static JComponent demoCollapse() {
        JPanel p = vstack();
        // 高度自适应（用户反馈 2026-09-27「所有面板都展开后，展开面板高度自动减小，内容被截断」）：
        // 此前 fixed(c, 300, 160) 钉死首选高度——多面板全展开时总首选高 > 160，Item 最大高度
        // 又等于自身首选（AstCollapse 契约），空间不足即压缩展开项 → 内容截断。改为不钉高度，
        // 首选高度完全随展开动画动态增长（CollapseItem 逐帧 revalidate），全展开不再截断；
        // 仅给宽度下限保持两栏观感。
        AstCollapse c = collapseDemo(false, 300);
        c.addItem(AstMessages.get("demo.collapse.consistency"), lbl(AstMessages.get("demo.collapse.consistency-body")));
        c.addItem(AstMessages.get("demo.collapse.feedback"), lbl(AstMessages.get("demo.collapse.feedback-body")));
        c.addItem(AstMessages.get("demo.collapse.efficiency"), lbl(AstMessages.get("demo.collapse.efficiency-body")));
        c.expand(0);
        AstCollapse acc = collapseDemo(true, 300);
        acc.setAccordion(true);
        acc.addItem(AstMessages.get("demo.collapse.accordion-a"), lbl(AstMessages.get("demo.collapse.accordion-a-body")));
        acc.addItem(AstMessages.get("demo.collapse.accordion-b"), lbl(AstMessages.get("demo.collapse.accordion-b-body")));
        p.add(section(AstMessages.get("demo.collapse.section"),
                row(null, c, acc)
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstCollapse 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstCollapse", new Supplier<JComponent>() {
            public JComponent get() { return collapseCompareUnit(); }
        }));

        // ---- setChangeListener 展开回显（demo 补齐批 3）：Consumer<int[]> 接收
        //     当前全部展开项索引（非增量事件），展开/收起均以全量数组通知。
        final AstCollapse watched = collapseDemo(false, 300);
        watched.addItem(AstMessages.get("demo.collapse.shift-a"), lbl(AstMessages.get("demo.collapse.shift-a-body")));
        watched.addItem(AstMessages.get("demo.collapse.shift-b"), lbl(AstMessages.get("demo.collapse.shift-b-body")));
        watched.addItem(AstMessages.get("demo.collapse.handover"), lbl(AstMessages.get("demo.collapse.handover-body")));
        watched.expand(0);
        final JLabel colEcho = lbl(AstMessages.get("demo.collapse.echo-init"));
        watched.setChangeListener(new java.util.function.Consumer<int[]>() {
            public void accept(int[] open) {
                colEcho.setText(AstMessages.getFmt("demo.collapse.echo", Arrays.toString(open)));
            }
        });
        p.add(section(AstMessages.get("demo.collapse.change-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.collapse.change-tip"),
                    row(null, watched, colEcho))
        ));
        return p;
    }

    /**
     * 折叠面板演示单元：宽 ≥ {@code minW}、高度完全自适应。
     * <p>覆盖 {@code getPreferredSize}：宽取「组件自然首选」与 {@code minW} 较大者，
     * 高保持 {@link AstCollapse} 动态首选（随展开/收起动画逐帧增长，全展开不截断）。
     * 禁止再对其套 {@code fixed(..., h)} 钉高度。</p>
     */
    private static AstCollapse collapseDemo(final boolean accordion, final int minW) {
        return new AstCollapse(accordion) {
            @Override public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                return new Dimension(Math.max(d.width, minW), d.height);
            }
        };
    }

    /** 明暗对照单元（AstCollapse 页）：多开折叠面板（首项展开）。 */
    private static JComponent collapseCompareUnit() {
        AstCollapse col = collapseDemo(false, 300);
        col.addItem(AstMessages.get("demo.collapse.consistency"), lbl(AstMessages.get("demo.collapse.consistency-body")));
        col.addItem(AstMessages.get("demo.collapse.feedback"), lbl(AstMessages.get("demo.collapse.feedback-body")));
        col.expand(0);
        return col;
    }

    private static JComponent demoCarousel() {
        stopCarouselAutoplay();   // 页面重建（主题切换等）进入：上一实例的自动轮播必须停
        JPanel p = vstack();
        // 幻灯文字 AA 化（对比度收尾 2026-09-23）：色板底为固定演示色，旧白字对三底仅
        // 2.78/2.25/1.95:1，违反 WCAG AA；改用深墨 0x303133（=浅色 textPrimary 字面，
        // 同 carouselCompareUnit 先例），对三底实测 4.68/5.80/5.95:1（循环内断言自证）。
        // 取固定值而非 ThemeManager.getCurrent().getTextPrimary()——暗色主题下是浅墨，
        // 对固定亮底不达标；themeCompare 快照栏（carouselCompareUnit）使用同一固定墨色字面值（独立 painter），底是语义彩色而非主题面，
        // 深墨在暗色快照中同样成立。
        final Color ink = new Color(0x303133);
        List<AstCarousel.SlidePainter> slides = new ArrayList<AstCarousel.SlidePainter>();
        Color[] bgs = {new Color(0x409EFF), new Color(0x67C23A), new Color(0xE6A23C)};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            final Color bg = bgs[i];
            ElementTheme.assertContrast(ink, bg, "Slide " + (idx + 1));
            slides.add(new AstCarousel.SlidePainter() {
                public void paint(Graphics2D g, int w, int h) {
                    g.setColor(bg);
                    g.fillRect(0, 0, w, h);
                    g.setColor(ink);
                    g.setFont(ThemeManager.getCurrent().getFontLarge().deriveFont(Font.BOLD));
                    g.drawString("Slide " + (idx + 1), 32, h / 2 + 8);
                }
            });
        }
        AstCarousel car = new AstCarousel(slides);
        car.setAutoplay(false);
        autoplayCarousel = car;   // 登记存活实例（离页停表用；开关关闭时 setAutoplay(false) 已停）

        // ---- setAutoplay 自动轮播开关（demo 补齐批 3）：开 = 3 秒间隔自动切下一张、
        //     循环；鼠标悬停容器时暂停（组件内置 hoverPaused，移出恢复）。
        //     开关接线沿用既有范式：AstSwitch + ItemListener 统一读 isSelected()。
        final AstSwitch autoplay = new AstSwitch();
        final JLabel carEcho = lbl(AstMessages.get("demo.carousel.autoplay-off"));
        autoplay.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                car.setAutoplay(autoplay.isSelected());
                carEcho.setText(autoplay.isSelected()
                        ? AstMessages.get("demo.carousel.autoplay-on") : AstMessages.get("demo.carousel.autoplay-off"));
            }
        });
        p.add(section(AstMessages.get("demo.carousel.section"),
                row(null, fixed(car, 560, 200)),
                ShowcaseSections.interactionArea(AstMessages.get("demo.carousel.tip"),
                    row(null, autoplay, lbl(AstMessages.get("demo.carousel.autoplay-label")), carEcho))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstCarousel 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstCarousel", new Supplier<JComponent>() {
            public JComponent get() { return carouselCompareUnit(); }
        }));
        // ---- 高级交互（2026-10-23 二期）提示节 ----
        p.add(section(AstMessages.get("demo.carousel.advint-title"),
                lbl(AstMessages.get("demo.carousel.advint-hint"))));
        return p;
    }

    /** 明暗对照单元（AstCarousel 页）：两页轮播（静态首帧，autoplay 关闭）。 */
    private static JComponent carouselCompareUnit() {
        List<AstCarousel.SlidePainter> unitSlides = new ArrayList<AstCarousel.SlidePainter>();
        final Color bgA = new Color(0x409EFF);
        final Color bgB = new Color(0x67C23A);
        // 墨色 AA 化（遗留清理 2026-09-23）：色板底为固定演示色，墨须对两块底都 ≥4.5:1。
        // 旧白字仅 2.78:1（0x409EFF）/ 2.25:1（0x67C23A），违反 WCAG AA；
        // 深蓝 0x1D39C4 实测同样不达标（3.10/3.84），改用深墨 0x303133（=浅色 textPrimary 字面）：
        // 对两块底实测 4.68:1 / 5.80:1（ElementTheme.luminance 口径，下方断言自证）。
        // 注意墨取固定值而非 ThemeManager.getCurrent().getTextPrimary()——暗色主题下 textPrimary
        // 是浅墨，对固定亮底反而低于 3:1。
        final Color ink = new Color(0x303133);
        ElementTheme.assertContrast(ink, bgA, "carouselCompareUnit 墨/主蓝底");
        ElementTheme.assertContrast(ink, bgB, "carouselCompareUnit 墨/成功绿底");
        unitSlides.add(new AstCarousel.SlidePainter() {
            public void paint(Graphics2D g, int w, int h) {
                g.setColor(bgA);
                g.fillRect(0, 0, w, h);
                g.setColor(ink);
                g.setFont(ThemeManager.getCurrent().getFontLarge().deriveFont(Font.BOLD));
                g.drawString("Slide 1", 24, h / 2 + 8);
            }
        });
        unitSlides.add(new AstCarousel.SlidePainter() {
            public void paint(Graphics2D g, int w, int h) {
                g.setColor(bgB);
                g.fillRect(0, 0, w, h);
                g.setColor(ink);
                g.setFont(ThemeManager.getCurrent().getFontLarge().deriveFont(Font.BOLD));
                g.drawString("Slide 2", 24, h / 2 + 8);
            }
        });
        AstCarousel unit = new AstCarousel(unitSlides);
        unit.setAutoplay(false);
        return fixed(unit, 440, 150);
    }

    private static JComponent demoTimeline() {
        JPanel p = vstack();
        List<AstTimeline.Item> items = Arrays.asList(
                new AstTimeline.Item("2026-09-01", AstMessages.get("demo.timeline.release"), AstTimeline.Type.PRIMARY),
                new AstTimeline.Item("2026-08-20", AstMessages.get("demo.timeline.fix-dark"), AstTimeline.Type.SUCCESS),
                new AstTimeline.Item("2026-08-10", AstMessages.get("demo.timeline.perf"), AstTimeline.Type.INFO),
                new AstTimeline.Item("2026-07-30", AstMessages.get("demo.timeline.leak"), AstTimeline.Type.DANGER));
        AstTimeline tl = new AstTimeline(items);
        p.add(section(AstMessages.get("demo.timeline.section"),
                row(null, fixed(tl, 360, 240))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstTimeline 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstTimeline", new Supplier<JComponent>() {
            public JComponent get() { return timelineCompareUnit(); }
        }));

        // ---- 卡片化 + 描述行 + WARNING 型（demo 补齐批 3）：setCardEnabled(true)
        //     每项独立卡片底；Item 四参构造第 3 参为描述行（最多 2 行自动折行）；
        //     Type.WARNING 警示色节点。
        List<AstTimeline.Item> mesItems = Arrays.asList(
                new AstTimeline.Item("2026-09-26 08:10", AstMessages.get("demo.timeline.first-article"),
                        AstMessages.get("demo.timeline.first-article-desc"), AstTimeline.Type.SUCCESS),
                new AstTimeline.Item("2026-09-26 09:35", AstMessages.get("demo.timeline.tool-warn"),
                        AstMessages.get("demo.timeline.tool-warn-desc"), AstTimeline.Type.WARNING),
                new AstTimeline.Item("2026-09-26 11:20", AstMessages.get("demo.timeline.lot-done"),
                        AstMessages.get("demo.timeline.lot-done-desc"), AstTimeline.Type.PRIMARY));
        AstTimeline mesTl = new AstTimeline(mesItems);
        mesTl.setCardEnabled(true);
        p.add(section(AstMessages.get("demo.timeline.card-section"),
                row(null, fixed(mesTl, 420, 260))
        ));
        return p;
    }

    /** 明暗对照单元（AstTimeline 页）：类型色节点时间线。 */
    private static JComponent timelineCompareUnit() {
        List<AstTimeline.Item> unitItems = Arrays.asList(
                new AstTimeline.Item("2026-09-01", AstMessages.get("demo.timeline.release"), AstTimeline.Type.PRIMARY),
                new AstTimeline.Item("2026-08-20", AstMessages.get("demo.timeline.fix-dark"), AstTimeline.Type.SUCCESS),
                new AstTimeline.Item("2026-08-10", AstMessages.get("demo.timeline.perf"), AstTimeline.Type.INFO));
        return fixed(new AstTimeline(unitItems), 320, 180);
    }

    private static JComponent demoTree() {
        JPanel p = vstack();
        AstTree.TreeNode root = new AstTree.TreeNode(AstMessages.get("demo.tree.root"));
        AstTree.TreeNode basic = new AstTree.TreeNode(AstMessages.get("demo.tree.basic"));
        basic.addChild(new AstTree.TreeNode("AstButton"));
        basic.addChild(new AstTree.TreeNode("AstTag"));
        AstTree.TreeNode data = new AstTree.TreeNode(AstMessages.get("demo.tree.data"));
        data.addChild(new AstTree.TreeNode("AstTable"));
        data.addChild(new AstTree.TreeNode("AstTree"));
        root.addChild(basic);
        root.addChild(data);
        AstTree tree = new AstTree(root);
        tree.expandAll();
        p.add(section(AstMessages.get("demo.tree.section"),
                row(null, fixed(tree, 280, 220))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstTree tierTree = new AstTree(treeSampleRoot());
        tierTree.expandAll();
        p.add(ShowcaseSections.sizeTierRow(tierTree));
        p.add(ShowcaseSections.themeCompare("AstTree", new Supplier<JComponent>() {
            public JComponent get() { return treeCompareUnit(); }
        }));
        // ---- 高级交互（2026-10-23 二期）：节点双击 + 右键菜单 ----
        AstTree.TreeNode advRoot = new AstTree.TreeNode("设备");
        AstTree.TreeNode advG1 = new AstTree.TreeNode("CNC");
        advG1.addChild(new AstTree.TreeNode("CNC-500"));
        advRoot.addChild(advG1);
        AstTree advTree = new AstTree(advRoot);
        advTree.setPreferredSize(new Dimension(240, 130));
        advTree.setNodeDoubleClickListener(new java.util.function.Consumer<AstTree.TreeNode>() {
            public void accept(AstTree.TreeNode n) {
                if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                        AstMessages.get("demo.advint.dbl-prefix") + n.label);
            }
        });
        advTree.setNodeContextMenuProvider(new java.util.function.Function<AstTree.TreeNode, AstContextMenu>() {
            public AstContextMenu apply(AstTree.TreeNode n) {
                AstContextMenu m = new AstContextMenu();
                m.addItem(AstMessages.get("demo.advint.menu-ctx-view") + ": " + n.label, new Runnable() {
                    public void run() { if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                            AstMessages.get("demo.advint.menu-ctx-view") + ": " + n.label); }
                });
                return m;
            }
        });
        p.add(section(AstMessages.get("demo.tree.advint-title"),
                lbl(AstMessages.get("demo.tree.advint-hint")), advTree));
                // ---- W2-4：懒装载子节点（车间A 按需取产线 · 状态保留）----
        AstTree.TreeNode lazyRoot = new AstTree.TreeNode("工厂");
        final AstTree.TreeNode lazyWs = new AstTree.TreeNode(AstMessages.get("demo.tree.lazy-section"));
        lazyWs.setLazyChildren(true);
        AstTree.TreeNode otherWs = new AstTree.TreeNode("车间B");
        otherWs.addChild(new AstTree.TreeNode("产线B1"));
        otherWs.setExpanded(true);
        lazyRoot.addChild(lazyWs); lazyRoot.addChild(otherWs); lazyRoot.setExpanded(true);
        AstTree lazyTree = new AstTree(lazyRoot);
        lazyTree.setChildLoader(new AstTree.ChildLoader() {
            /** 模拟异步装载：300ms 后两产线。 */
            public void loadChildren(final AstTree.TreeNode node, final java.util.function.Consumer<java.util.List<AstTree.TreeNode>> result) {
                final javax.swing.Timer[] holder = new javax.swing.Timer[1];
                holder[0] = new javax.swing.Timer(300, new java.awt.event.ActionListener() {
                    /** 到期投递子节点（EDT）。 */
                    public void actionPerformed(java.awt.event.ActionEvent e) {
                        java.util.List<AstTree.TreeNode> cs = new java.util.ArrayList<AstTree.TreeNode>();
                        cs.add(new AstTree.TreeNode("产线A1")); cs.add(new AstTree.TreeNode("产线A2"));
                        result.accept(cs);
                    }
                });
                holder[0].setRepeats(false); holder[0].start();
            }
        });
        p.add(section(AstMessages.get("demo.tree.lazy-section"),
                row(null, fixed(lazyTree, 320, 180), lbl(AstMessages.get("demo.tree.lazy-hint")))
        ));
        return p;
    }

    /** 树样例数据（组件库两级树）：档位行与对照单元各自新建，避免共享节点树。 */
    private static AstTree.TreeNode treeSampleRoot() {
        AstTree.TreeNode root = new AstTree.TreeNode(AstMessages.get("demo.tree.root"));
        AstTree.TreeNode basic = new AstTree.TreeNode(AstMessages.get("demo.tree.basic"));
        basic.addChild(new AstTree.TreeNode("AstButton"));
        basic.addChild(new AstTree.TreeNode("AstTag"));
        AstTree.TreeNode data = new AstTree.TreeNode(AstMessages.get("demo.tree.data"));
        data.addChild(new AstTree.TreeNode("AstTable"));
        root.addChild(basic);
        root.addChild(data);
        return root;
    }

    /** 明暗对照单元（AstTree 页）：默认展开的两级树。 */
    private static JComponent treeCompareUnit() {
        AstTree unit = new AstTree(treeSampleRoot());
        unit.expandAll();
        return fixed(unit, 260, 180);
    }

    private static JComponent demoProgress() {
        JPanel p = vstack();
        AstProgress p1 = new AstProgress(70);
        p1.setShowText(true);
        AstProgress p2 = new AstProgress(30);
        p2.setShowText(true);
        p2.setEnabled(false);
        p.add(section(AstMessages.get("demo.progress.section"),
                row(null, fixed(p1, 240, 20), fixed(p2, 240, 20), lbl(AstMessages.get("demo.progress.hint")))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstProgress 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstProgress", new Supplier<JComponent>() {
            public JComponent get() { return progressCompareUnit(); }
        }));

        // ---- setValue 动态推进（demo 补齐批 3）：按钮启动模拟导入，javax.swing.Timer
        //     每 100ms 随机步进 setValue 重绘；到 100 停表。回调只 setValue + setText，
        //     不做布局（与 addChangeListener 高频回调同款口径）。
        final AstProgress dyn = new AstProgress(0);
        dyn.setShowText(true);
        final JLabel dynEcho = lbl(AstMessages.get("demo.progress.idle"));
        final javax.swing.Timer[] dynTimer = {null};
        final int[] dynPct = {0};
        AstButton startDyn = new AstButton(AstMessages.get("demo.progress.start"), AstButton.Type.PRIMARY, false);
        startDyn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (dynTimer[0] != null && dynTimer[0].isRunning()) return;   // 幂等：运行中忽略
                dynPct[0] = 0;
                dyn.setValue(0);
                dynEcho.setText(AstMessages.get("demo.progress.importing0"));
                dynTimer[0] = new javax.swing.Timer(100, new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent ev) {
                        dynPct[0] += 3 + java.util.concurrent.ThreadLocalRandom.current().nextInt(6);
                        if (dynPct[0] >= 100) {
                            dynPct[0] = 100;
                            dyn.setValue(100);
                            dynEcho.setText(AstMessages.get("demo.progress.done"));
                            ((javax.swing.Timer) ev.getSource()).stop();
                        } else {
                            dyn.setValue(dynPct[0]);
                            dynEcho.setText(AstMessages.getFmt("demo.progress.importing", dynPct[0]));
                        }
                    }
                });
                dynTimer[0].start();
            }
        });
        p.add(section(AstMessages.get("demo.progress.dyn-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.progress.dyn-tip"),
                    row(null, fixed(dyn, 300, 20), startDyn, dynEcho))
        ));
        return p;
    }

    /** 明暗对照单元（AstProgress 页）：70% 带文本 / 30% 禁用。 */
    private static JComponent progressCompareUnit() {
        JPanel u = new JPanel(new GridLayout(0, 1, 0, 6));
        u.setOpaque(false);
        AstProgress a = new AstProgress(70);
        a.setShowText(true);
        AstProgress b = new AstProgress(30);
        b.setShowText(true);
        b.setEnabled(false);
        u.add(fixed(a, 240, 20));
        u.add(fixed(b, 240, 20));
        return u;
    }

    private static JComponent demoCircularProgress() {
        JPanel p = vstack();
        AstCircularProgress c1 = new AstCircularProgress();
        c1.setValue(75);
        c1.setDiameter(72);
        AstCircularProgress c2 = new AstCircularProgress();
        c2.setIndeterminate(true);
        c2.setDiameter(72);
        p.add(section(AstMessages.get("demo.circular.section"),
                row(null, c1, c2, lbl(AstMessages.get("demo.circular.hint")))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstCircularProgress 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstCircularProgress", new Supplier<JComponent>() {
            public JComponent get() { return circularProgressCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstCircularProgress 页）：75% / 不确定态两枚进度环。 */
    private static JComponent circularProgressCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstCircularProgress a = new AstCircularProgress();
        a.setValue(75);
        a.setDiameter(64);
        AstCircularProgress b = new AstCircularProgress();
        b.setIndeterminate(true);
        b.setDiameter(64);
        u.add(a);
        u.add(b);
        return u;
    }

    private static JComponent demoAlert() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.alert.section"),
                row(null, fixed(new AstAlert(AstAlert.Type.SUCCESS, AstMessages.get("demo.alert.title-success"), AstMessages.get("demo.alert.body-success"), false), 560, 72)),
                row(null, fixed(new AstAlert(AstAlert.Type.WARNING, AstMessages.get("demo.alert.title-warning"), AstMessages.get("demo.alert.body-warning"), false), 560, 72)),
                row(null, fixed(new AstAlert(AstAlert.Type.INFO, AstMessages.get("demo.alert.title-info"), AstMessages.get("demo.alert.body-info"), false), 560, 72)),
                row(null, fixed(new AstAlert(AstAlert.Type.ERROR, AstMessages.get("demo.alert.title-error"), AstMessages.get("demo.alert.body-error"), true), 560, 72))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照
        //     （AstAlert 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstAlert", new Supplier<JComponent>() {
            public JComponent get() { return alertCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstAlert 页）：成功 / 错误（可关闭）两条警告条。 */
    private static JComponent alertCompareUnit() {
        JPanel u = new JPanel(new GridLayout(0, 1, 0, 6));
        u.setOpaque(false);
        u.add(fixed(new AstAlert(AstAlert.Type.SUCCESS, AstMessages.get("demo.alert.title-success"), AstMessages.get("demo.alert.body-success"), false), 440, 64));
        u.add(fixed(new AstAlert(AstAlert.Type.ERROR, AstMessages.get("demo.alert.title-error"), AstMessages.get("demo.alert.body-error-short"), true), 440, 64));
        return u;
    }

    /** 静态弹出型组件的触发按钮。 */
    private static AstButton trigger(String text, final Runnable action) {
        AstButton b = new AstButton(text, AstButton.Type.PRIMARY, false);
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { action.run(); }
        });
        return b;
    }

    /**
     * 高级交互总览页（2026-10-23）：一期基座（焦点环/焦点陷阱/延迟 token）与二期组件族
     * （弹层元能力/方向键盘/滚轮/双击右键）的集中演示。六节：
     * ①键盘焦点环 ②弹层元能力 ③批量选择 ④键盘与滚轮 ⑤行级交互 ⑥延迟与去抖。
     */
    private static JComponent demoAdvancedInteractions() {
        final Theme t = ThemeManager.getCurrent();
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(0, 0, Space.LG.resolve(t), 0));

        // ---- ① 键盘焦点环（focus-visible）----
        JPanel focusRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        focusRow.setOpaque(false);
        focusRow.add(new AstButton(AstMessages.get("demo.advint.btn-a"), AstButton.Type.PRIMARY, false));
        focusRow.add(new AstButton(AstMessages.get("demo.advint.btn-b"), AstButton.Type.DEFAULT, false));
        focusRow.add(new AstSwitch());
        p.add(section(AstMessages.get("demo.advint.focus-title"),
                lbl(AstMessages.get("demo.advint.focus-hint")), focusRow));

        // ---- ② 弹层元能力（Dialog 遮罩关闭+拖动 / Drawer 拖宽）----
        p.add(section(AstMessages.get("demo.advint.popup-title"),
                row(null,
                    trigger(AstMessages.get("demo.advint.dialog-btn"), new Runnable() { public void run() {
                        if (frame == null) return;
                        AstDialog.setDefaultDismissOnMaskClick(true);
                        AstDialog.setDefaultDragEnabled(true);
                        JPanel body = new JPanel(new BorderLayout());
                        body.add(lbl(AstMessages.get("demo.advint.dialog-body")), BorderLayout.CENTER);
                        AstDialog.show(frame, AstMessages.get("demo.advint.dialog-title"), body,
                                new AstDialog.ResultCallback() {
                                    public void onResult(int resultCode) {   // 关闭即还原全局默认（模态保守）
                                        AstDialog.setDefaultDismissOnMaskClick(false);
                                        AstDialog.setDefaultDragEnabled(false);
                                    }
                                });
                    }}),
                    trigger(AstMessages.get("demo.advint.drawer-btn"), new Runnable() { public void run() {
                        if (frame == null) return;
                        AstDrawer.setResizeEnabled(true);
                        JPanel body = new JPanel(new BorderLayout());
                        body.add(lbl(AstMessages.get("demo.advint.drawer-body")), BorderLayout.CENTER);
                        AstDrawer.show(frame, AstDrawer.Direction.RIGHT,
                                AstMessages.get("demo.advint.drawer-btn"), body, 360,
                                new Runnable() { public void run() { AstDrawer.setResizeEnabled(false); } });
                    }})),
                lbl(AstMessages.get("demo.advint.dialog-tip"))));

        // ---- ③ 批量选择（Select 全选行+标签折叠 / Transfer 三态全选头）----
        AstSelect sel = new AstSelect(true, false);
        for (String v : new String[]{"AOI-01", "AOI-02", "SPI-11", "SPI-12", "REFLOW-3", "TEST-4"}) {
            sel.addOption(new AstSelect.Option(v, v));
        }
        sel.setSelectAllEnabled(true);
        sel.setMaxTagCount(2);
        sel.setPreferredSize(new Dimension(320, sel.getPreferredSize().height));
        java.util.List<AstTransfer.Item> items = new java.util.ArrayList<AstTransfer.Item>();
        items.add(new AstTransfer.Item("1", "CNC-500"));
        items.add(new AstTransfer.Item("2", "CNC-800"));
        items.add(new AstTransfer.Item("3", "EDM-200"));
        items.add(new AstTransfer.Item("4", "WLM-100"));
        AstTransfer tr = new AstTransfer(items);
        tr.setSelectedKeys(java.util.Arrays.asList("2", "4"));
        tr.setSelectAllEnabled(true);
        tr.setPreferredSize(new Dimension(360, tr.getPreferredSize().height));
        p.add(section(AstMessages.get("demo.advint.batch-title"),
                lbl(AstMessages.get("demo.advint.batch-hint")), sel, tr));

        // ---- ④ 键盘与滚轮（Slider/InputNumber/Rate/Steps/Carousel）----
        JPanel kbdRow1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 4));
        kbdRow1.setOpaque(false);
        AstSlider slider = new AstSlider(0, 100, 40);
        slider.setPreferredSize(new Dimension(220, slider.getPreferredSize().height));
        kbdRow1.add(slider);
        kbdRow1.add(new AstInputNumber(0, 100, 1, 40));
        kbdRow1.add(new AstRate(5, false, 3f));
        java.util.List<AstCarousel.SlidePainter> slides = new java.util.ArrayList<AstCarousel.SlidePainter>();
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            slides.add(new AstCarousel.SlidePainter() {
                public void paint(Graphics2D g, int w, int h) {
                    g.setColor(idx == 1 ? t.getPrimaryFillTint() : t.getFillBase());
                    g.fillRect(0, 0, w, h);
                    g.setColor(t.getTextPrimary());
                    g.setFont(t.getFontTitle());
                    String s = "Slide " + (idx + 1);
                    java.awt.FontMetrics fm = g.getFontMetrics();
                    g.drawString(s, (w - fm.stringWidth(s)) / 2, h / 2);
                }
            });
        }
        AstCarousel car = new AstCarousel(slides);
        car.setPreferredSize(new Dimension(360, 140));
        JPanel kbdRow2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 4));
        kbdRow2.setOpaque(false);
        kbdRow2.add(car);
        kbdRow2.add(new AstSteps(java.util.Arrays.asList("AOI", "SPI", "REFLOW", "TEST")));
        p.add(section(AstMessages.get("demo.advint.kbd-title"),
                lbl(AstMessages.get("demo.advint.kbd-hint")), kbdRow1, kbdRow2));

        // ---- ⑤ 行级交互（Tree/Table 双击 + 右键菜单）----
        AstTree.TreeNode root = new AstTree.TreeNode("车间");
        AstTree.TreeNode line1 = new AstTree.TreeNode("一期产线");
        line1.addChild(new AstTree.TreeNode("CNC-500"));
        line1.addChild(new AstTree.TreeNode("EDM-200"));
        AstTree.TreeNode line2 = new AstTree.TreeNode("二期产线");
        line2.addChild(new AstTree.TreeNode("WLM-100"));
        root.addChild(line1);
        root.addChild(line2);
        AstTree tree = new AstTree(root);
        tree.setPreferredSize(new Dimension(260, 180));
        tree.setNodeDoubleClickListener(new java.util.function.Consumer<AstTree.TreeNode>() {
            public void accept(AstTree.TreeNode n) {
                if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                        AstMessages.get("demo.advint.dbl-prefix") + n.label);
            }
        });
        tree.setNodeContextMenuProvider(new java.util.function.Function<AstTree.TreeNode, AstContextMenu>() {
            public AstContextMenu apply(AstTree.TreeNode n) {
                AstContextMenu m = new AstContextMenu();
                m.addItem(AstMessages.get("demo.advint.menu-ctx-view") + ": " + n.label, new Runnable() {
                    public void run() { if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                            AstMessages.get("demo.advint.menu-ctx-view") + ": " + n.label); }
                });
                return m;
            }
        });
        AstTable tbl = new AstTable(new AstTable.Column[]{
                new AstTable.Column("批次", 120), new AstTable.Column("状态", 100)});
        tbl.addRow("LOT-2101", "加工中");
        tbl.addRow("LOT-2102", "待检");
        tbl.addRow("LOT-2103", "完工");
        tbl.setPreferredSize(new Dimension(280, 140));
        tbl.setRowDoubleClickListener(new java.util.function.Consumer<Integer>() {
            public void accept(Integer row) {
                if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                        AstMessages.get("demo.advint.dbl-prefix") + "行 " + row);
            }
        });
        tbl.setRowContextMenuProvider(new java.util.function.Function<Integer, AstContextMenu>() {
            public AstContextMenu apply(Integer row) {
                AstContextMenu m = new AstContextMenu();
                m.addItem(AstMessages.get("demo.advint.menu-ctx-view") + " 行 " + row, new Runnable() {
                    public void run() { if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                            AstMessages.get("demo.advint.menu-ctx-view") + " 行 " + row); }
                });
                return m;
            }
        });
        p.add(section(AstMessages.get("demo.advint.row-title"),
                lbl(AstMessages.get("demo.advint.row-hint")),
                row(null, tree, tbl)));

        // ---- ⑥ 延迟与去抖（Menu 子菜单 hover 延迟 / SearchInput 实时搜索）----
        AstMenu menu = new AstMenu();
        menu.addMenuItem("文件", null);
        menu.addSubMenu("编辑", new String[]{"复制", "粘贴"}, new Runnable[]{null, null});
        menu.setPreferredSize(new Dimension(180, menu.getPreferredSize().height));
        final JLabel echo = lbl(AstMessages.get("demo.advint.echo-prefix"));
        AstSearchInput si = new AstSearchInput();
        si.setLiveSearchEnabled(true);
        si.setPreferredSize(new Dimension(240, si.getPreferredSize().height));
        si.setSearchListener(new java.util.function.Consumer<String>() {
            public void accept(String text) {
                echo.setText(AstMessages.get("demo.advint.echo-prefix") + text);
            }
        });
        JPanel delayRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 4));
        delayRow.setOpaque(false);
        delayRow.add(menu);
        delayRow.add(si);
        delayRow.add(echo);
        p.add(section(AstMessages.get("demo.advint.delay-title"),
                lbl(AstMessages.get("demo.advint.delay-hint")), delayRow));
        return p;
    }

    private static JComponent demoMessage() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.message.section"),
                row(null,
                    trigger("Info", new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO, AstMessages.get("demo.message.info"));
                    }}),
                    trigger("Success", new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.SUCCESS, AstMessages.get("demo.message.saved"));
                    }}),
                    trigger("Warning", new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.WARNING, AstMessages.get("demo.message.risk"));
                    }}),
                    trigger("Error", new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.ERROR, AstMessages.get("demo.message.failed"));
                    }}))
        ));
        // ---- 自定义停留时长（demo 补齐批 3）：show(owner, type, text, durationMs)
        //     四参重载；默认 3000ms，此处 6000ms（下限 500ms 以下被组件钳到 500）。
        p.add(section(AstMessages.get("demo.message.duration-section"),
                row(null,
                    trigger(AstMessages.get("demo.message.six-second-warning"), new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.WARNING,
                    AstMessages.get("demo.message.offline"), 6000);
                    }}),
                    trigger(AstMessages.get("demo.message.one-second-success"), new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.SUCCESS,
                    AstMessages.get("demo.message.params-sent"), 1000);
                    }}))
        ));
        // ---- 展示矩阵 rollout 批 2：themeCompare 豁免——AstMessage 为全局 toast（右上角浮现自动消失），
        //      卡片 ToastCard 为包私有、无公开 preview API，且不透明度依赖 show() 专用入场动画，
        //      构建期无有意义静态形态（豁免清单见 rollout 批 2 报告）----
        return p;
    }

    private static JComponent demoNotification() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.notification.section"),
                row(null,
                    trigger(AstMessages.get("demo.notification.pop-success"), new Runnable() { public void run() {
                    if (frame != null) AstNotification.show(frame, AstNotification.NotificationType.SUCCESS,
                    AstMessages.get("demo.notification.build-ok"), AstMessages.get("demo.notification.build-ok-desc"));
                    }}),
                    trigger(AstMessages.get("demo.notification.pop-error"), new Runnable() { public void run() {
                    if (frame != null) AstNotification.show(frame, AstNotification.NotificationType.ERROR,
                    AstMessages.get("demo.notification.build-fail"), AstMessages.get("demo.notification.build-fail-desc"));
                    }}))
        ));
        // ---- 四角 Position（demo 补齐批 3）：show 六参重载末段指定弹出角落；
        //     默认 TOP_RIGHT（上两个按钮即默认位），此处补 TOP_LEFT / BOTTOM_LEFT /
        //     BOTTOM_RIGHT 三个非默认角；停留 3 秒。
        JPanel previews = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        previews.setOpaque(false);
        previews.setAlignmentX(Component.LEFT_ALIGNMENT);
        previews.add(AstNotification.preview(AstNotification.NotificationType.INFO, AstMessages.get("demo.notification.preview-info"), AstMessages.get("demo.notification.preview-text")));
        previews.add(AstNotification.preview(AstNotification.NotificationType.WARNING, AstMessages.get("demo.notification.preview-warn"), AstMessages.get("demo.notification.preview-text")));
        p.add(section(AstMessages.get("demo.notification.pos-section"),
                row(null,
                    trigger(AstMessages.get("demo.notification.tl"), new Runnable() { public void run() {
                    if (frame == null) return;
                    AstNotification.show(frame, AstNotification.NotificationType.INFO,
                    AstMessages.get("demo.notification.sync"), AstMessages.get("demo.notification.tl-desc"), 3000, AstNotification.Position.TOP_LEFT);
                    }}),
                    trigger(AstMessages.get("demo.notification.bl"), new Runnable() { public void run() {
                    if (frame == null) return;
                    AstNotification.show(frame, AstNotification.NotificationType.WARNING,
                    AstMessages.get("demo.notification.feeder"), AstMessages.get("demo.notification.bl-desc"), 3000, AstNotification.Position.BOTTOM_LEFT);
                    }}),
                    trigger(AstMessages.get("demo.notification.br"), new Runnable() { public void run() {
                    if (frame == null) return;
                    AstNotification.show(frame, AstNotification.NotificationType.SUCCESS,
                    AstMessages.get("demo.notification.lot-done"), AstMessages.get("demo.notification.br-desc"), 3000, AstNotification.Position.BOTTOM_RIGHT);
                    }})),
                previews
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照（公开 preview() 静态预览卡即面板形态，实测 grep
        //      命中故不豁免；AstNotification 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstNotification", new Supplier<JComponent>() {
            public JComponent get() { return notificationCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstNotification 页）：两枚公开 preview 静态预览卡（不弹出、无定时器）。 */
    private static JComponent notificationCompareUnit() {
        JPanel u = new JPanel(new GridLayout(0, 1, 0, 6));
        u.setOpaque(false);
        u.add(AstNotification.preview(AstNotification.NotificationType.INFO, AstMessages.get("demo.notification.build-ok"), AstMessages.get("demo.notification.build-ok-desc")));
        u.add(AstNotification.preview(AstNotification.NotificationType.WARNING, AstMessages.get("demo.notification.disk"), AstMessages.get("demo.notification.disk-desc")));
        return u;
    }

    private static JComponent demoMessageBox() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.messagebox.section"),
                row(null,
                    trigger("Alert", new Runnable() { public void run() {
                    if (frame != null) AstMessageBox.alert(frame, AstMessages.get("demo.messagebox.alert-text"));
                    }}),
                    trigger("Confirm", new Runnable() { public void run() {
                    if (frame != null) AstMessageBox.confirm(frame, AstMessages.get("demo.messagebox.confirm-text"),
                    new AstMessageBox.ConfirmCallback() {
                    public void onConfirm() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.SUCCESS, AstMessages.get("demo.messagebox.deleted"));
                    }
                    });
                    }}))
        ));
        p.add(section(AstMessages.get("demo.messagebox.icons-section"),
                row(null,
                    AstMessageBox.makeIconPanel(AstMessageBox.MessageBoxType.INFO),
                    AstMessageBox.makeIconPanel(AstMessageBox.MessageBoxType.SUCCESS),
                    AstMessageBox.makeIconPanel(AstMessageBox.MessageBoxType.WARNING),
                    AstMessageBox.makeIconPanel(AstMessageBox.MessageBoxType.ERROR))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照（confirm 卡片形态：AstMessageBox 弹框即
        //      AstDialog.makeCard + 图标面板正文，公开 API 组装，参照 Dialog 试点 dialogCompareUnit 先例；
        //      AstMessageBox 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        // 排版审查（2026-10-04）：confirm 卡首选宽 643 > themeCompare 双栏上限 410——钳制对
        // 自算 preferred 的自绘卡无效，硬塞双栏必然横向溢出或裁剪；改上下排对照（活卡全宽
        // ≤ 页内容 916 无冲突 + 暗色快照行），明暗对照语义保留
        p.add(section(AstMessages.get("demo.matrix.theme-title"),
                row(null, messageBoxCompareUnit()),
                row(null, ShowcaseSections.snapshotView("AstMessageBox", new Supplier<JComponent>() {
                    public JComponent get() { return messageBoxCompareUnit(); }
                }))
        ));
        return p;
    }

    /**
     * 明暗对照单元（AstMessageBox 页）：confirm 卡片形态——与 {@link AstMessageBox#confirm} 的真实构成
     * 一致（AstDialog.makeCard + makeIconPanel 图标正文，正文结构同私有 buildBody）。
     * makeCard 离屏 paint 不触发回调；卡片整卡走「fade 通道」，setCardAlpha 包私有 → 反射置 1
     * （与 dialogCompareUnit 同款，仅 demo 展示用）。
     */
    private static JComponent messageBoxCompareUnit() {
        JPanel wrap = new JPanel(new BorderLayout(24, 8));
        wrap.setOpaque(false);
        JComponent icon = AstMessageBox.makeIconPanel(AstMessageBox.MessageBoxType.QUESTION);
        icon.setPreferredSize(new Dimension(64, 80));
        icon.setMinimumSize(new Dimension(64, 80));
        wrap.add(icon, BorderLayout.WEST);
        JLabel msg = new JLabel("<html><div style='width:360px;'>"
                + AstMessages.get("demo.messagebox.confirm-text") + "</div></html>", JLabel.LEFT);
        msg.setFont(ThemeManager.getCurrent().getFontBase());
        msg.setForeground(ThemeManager.getCurrent().getTextRegular());
        wrap.add(msg, BorderLayout.CENTER);
        JComponent card = AstDialog.makeCard(AstMessages.get("messagebox.question.title"),
                AstMessages.get("demo.dialog.btn-ok"), AstMessages.get("demo.dialog.btn-cancel"), wrap, null, null);
        try {
            java.lang.reflect.Method m = card.getClass().getDeclaredMethod("setCardAlpha", float.class);
            m.setAccessible(true);
            m.invoke(card, 1.0f);
        } catch (Exception e) {
            throw new IllegalStateException("DialogCardPanel.setCardAlpha 反射调用失败", e);
        }
        return card;
    }

    private static JComponent demoDialog() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.dialog.section"),
                row(null, trigger(AstMessages.get("demo.dialog.open"), new Runnable() { public void run() {
                    if (frame == null) return;
                    JPanel body = new JPanel(new BorderLayout(0, 6));
                    body.setOpaque(false);
                    body.add(lbl(AstMessages.get("demo.dialog.remark-label")), BorderLayout.NORTH);
                    body.add(new AstTextArea(AstMessages.get("demo.dialog.remark"), 3, 22), BorderLayout.CENTER);
                    AstDialog.show(frame, AstMessages.get("demo.dialog.title"), body, new AstDialog.ResultCallback() {
                    public void onResult(int resultCode) {
                    System.out.println("[ComponentShowcase] Dialog result=" + resultCode);
                    }
                    });
                    }}))
        ));

        // ---- 展示矩阵（T2 试点）：明暗对照（AstDialog 无 setSize(SizeTier) 档位 API，无尺寸档位区；
        //      交互演示省略：上方触发按钮即本页交互）----
        p.add(ShowcaseSections.themeCompare("AstDialog", new Supplier<JComponent>() {
            public JComponent get() { return dialogCompareUnit(); }
        }));
        // ---- 高级交互（2026-10-23 二期）：点遮罩关闭 + 标题栏拖动 ----------
        p.add(section(AstMessages.get("demo.dialog.advint-title"),
                row(null, trigger(AstMessages.get("demo.advint.dialog-btn"), new Runnable() { public void run() {
                    if (frame == null) return;
                    AstDialog.setDefaultDismissOnMaskClick(true);
                    AstDialog.setDefaultDragEnabled(true);
                    JPanel advBody = new JPanel(new BorderLayout());
                    advBody.add(lbl(AstMessages.get("demo.advint.dialog-body")), BorderLayout.CENTER);
                    AstDialog.show(frame, AstMessages.get("demo.advint.dialog-title"), advBody,
                            new AstDialog.ResultCallback() {
                                public void onResult(int resultCode) {   // 关闭即还原全局默认
                                    AstDialog.setDefaultDismissOnMaskClick(false);
                                    AstDialog.setDefaultDragEnabled(false);
                                }
                            });
                }})),
                lbl(AstMessages.get("demo.advint.dialog-tip"))));
        return p;
    }

    /** 明暗对照单元（AstDialog 页）：makeCard 卡片（离屏 paint，不触发回调）。 */
    private static JComponent dialogCompareUnit() {
        JPanel body = new JPanel(new BorderLayout(0, 6));
        body.setOpaque(false);
        body.add(lbl(AstMessages.get("demo.dialog.remark-label")), BorderLayout.NORTH);
        body.add(new AstTextArea(AstMessages.get("demo.dialog.remark"), 3, 22), BorderLayout.CENTER);
        JComponent card = AstDialog.makeCard(AstMessages.get("demo.dialog.title"),
                AstMessages.get("demo.dialog.btn-ok"), AstMessages.get("demo.dialog.btn-cancel"), body, null, null);
        // 卡片整卡走「fade 通道」淡入（常规由 AstDialog.show 触发 startFadeIn），
        // 静态展示需直接置满透明度；setCardAlpha 包私有 → 反射置 1（仅 demo 展示用）
        try {
            java.lang.reflect.Method m = card.getClass().getDeclaredMethod("setCardAlpha", float.class);
            m.setAccessible(true);
            m.invoke(card, 1.0f);
        } catch (Exception e) {
            throw new IllegalStateException("DialogCardPanel.setCardAlpha 反射调用失败", e);
        }
        return card;
    }

    private static JComponent demoDrawer() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.drawer.section"),
                row(null, trigger(AstMessages.get("demo.drawer.open-right"), new Runnable() { public void run() {
                    if (frame == null) return;
                    JPanel body = new JPanel(new GridLayout(0, 1, 0, 8));
                    body.setOpaque(false);
                    body.add(lbl(AstMessages.get("demo.drawer.title-settings-label")));
                    body.add(new AstCheckbox(AstMessages.get("demo.drawer.anim")));
                    body.add(new AstCheckbox(AstMessages.get("demo.drawer.follow-theme")));
                    body.add(new AstSwitch());
                    AstDrawer.show(frame, AstDrawer.Direction.RIGHT, AstMessages.get("demo.drawer.title-settings"), body);
                    }}), lbl(AstMessages.get("demo.drawer.dir-hint")))
        ));

        // ---- 三方向抽屉（demo 补齐批 3）：Direction.LEFT / TOP / BOTTOM 各一触发
        //     按钮；抽屉点遮罩或关闭钮即收起（组件自带），不锁死 demo。
        p.add(section(AstMessages.get("demo.drawer.dir-section"),
                row(null,
                    trigger(AstMessages.get("demo.drawer.left"), new Runnable() { public void run() {
                    if (frame == null) return;
                    JPanel body = new JPanel(new GridLayout(0, 1, 0, 8));
                    body.setOpaque(false);
                    body.add(lbl(AstMessages.get("demo.drawer.process-nav")));
                    body.add(new AstCheckbox(AstMessages.get("demo.drawer.turning")));
                    body.add(new AstCheckbox(AstMessages.get("demo.drawer.milling")));
                    body.add(new AstCheckbox(AstMessages.get("demo.drawer.grinding")));
                    AstDrawer.show(frame, AstDrawer.Direction.LEFT, AstMessages.get("demo.drawer.process-nav"), body);
                    }}),
                    trigger(AstMessages.get("demo.drawer.top"), new Runnable() { public void run() {
                    if (frame == null) return;
                    JPanel body = new JPanel(new GridLayout(0, 1, 0, 6));
                    body.setOpaque(false);
                    body.add(lbl(AstMessages.get("demo.drawer.nightly")));
                    body.add(lbl(AstMessages.get("demo.drawer.shift")));
                    AstDrawer.show(frame, AstDrawer.Direction.TOP, AstMessages.get("demo.drawer.title-notify"), body);
                    }}),
                    trigger(AstMessages.get("demo.drawer.bottom"), new Runnable() { public void run() {
                    if (frame == null) return;
                    JPanel body = new JPanel(new GridLayout(0, 1, 0, 6));
                    body.setOpaque(false);
                    body.add(lbl(AstMessages.get("demo.drawer.lot-summary")));
                    body.add(lbl(AstMessages.get("demo.drawer.oqc")));
                    AstDrawer.show(frame, AstDrawer.Direction.BOTTOM, AstMessages.get("demo.drawer.title-batch"), body);
                    }}))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照（右侧滑出卡片形态；DrawerPanel 包私有 → 按组件自检
        //      同款离屏路径反射构建；AstDrawer 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstDrawer", new Supplier<JComponent>() {
            public JComponent get() { return drawerCompareUnit(); }
        }));
        // ---- 高级交互（2026-10-23 二期）：边缘拖宽 ----------
        p.add(section(AstMessages.get("demo.drawer.advint-title"),
                row(null, trigger(AstMessages.get("demo.advint.drawer-btn"), new Runnable() { public void run() {
                    if (frame == null) return;
                    AstDrawer.setResizeEnabled(true);
                    JPanel advBody = new JPanel(new BorderLayout());
                    advBody.add(lbl(AstMessages.get("demo.advint.drawer-body")), BorderLayout.CENTER);
                    AstDrawer.show(frame, AstDrawer.Direction.RIGHT,
                            AstMessages.get("demo.advint.drawer-btn"), advBody, 360,
                            new Runnable() { public void run() { AstDrawer.setResizeEnabled(false); } });
                }}))));
        return p;
    }

    /**
     * 明暗对照单元（AstDrawer 页）：右侧滑出卡片静态形态。DrawerPanel 为包私有、正常仅能由
     * show() 挂到 GlassPane → 反射构建同构卡片（与 AstDrawer 自检的离屏绘制路径一致）：
     * placeIn 定位后 progress 置 1（卡片绘制透明度随动画进度变化，1 = 完全不透明）。
     * 不调 startSlideIn（无动画、无定时器残留）；快照高度经 paintUnit 钳制（600→300，底部裁剪）。
     */
    private static JComponent drawerCompareUnit() {
        JPanel body = new JPanel(new GridLayout(0, 1, 0, 8));
        body.setOpaque(false);
        body.add(lbl(AstMessages.get("demo.drawer.title-settings-label")));
        body.add(new AstCheckbox(AstMessages.get("demo.drawer.anim")));
        body.add(new AstSwitch());
        try {
            Class<?> cls = Class.forName("org.swelement.ui.AstDrawer$DrawerPanel");
            java.lang.reflect.Constructor<?> ctor = cls.getDeclaredConstructor(
                    AstDrawer.Direction.class, String.class, JComponent.class,
                    int.class, Dimension.class, Runnable.class, Runnable.class);
            ctor.setAccessible(true);
            JComponent card = (JComponent) ctor.newInstance(
                    AstDrawer.Direction.RIGHT, AstMessages.get("demo.drawer.title-settings"), body, 320, new Dimension(800, 600), null, null);
            java.lang.reflect.Method placeIn = cls.getDeclaredMethod("placeIn", Dimension.class);
            placeIn.setAccessible(true);
            placeIn.invoke(card, new Dimension(800, 600));
            java.lang.reflect.Field progress = cls.getDeclaredField("progress");
            progress.setAccessible(true);
            progress.setFloat(card, 1.0f);
            return card;
        } catch (Exception e) {
            throw new IllegalStateException("AstDrawer.DrawerPanel 反射构建失败", e);
        }
    }

    private static JComponent demoLoading() {
        JPanel p = vstack();
        AstCard target = new AstCard(AstMessages.get("demo.loading.panel"));
        JPanel tc = new JPanel(new GridLayout(2, 1, 0, 4));
        tc.setOpaque(false);
        tc.add(lbl(AstMessages.get("demo.loading.orders")));
        tc.add(lbl(AstMessages.get("demo.loading.conv")));
        target.setContent(tc);
        final AstLoading loading = new AstLoading(AstLoading.Mode.WRAP, target);
        p.add(section(AstMessages.get("demo.loading.section"),
                row(null, fixed(loading, 260, 130),
                    trigger(AstMessages.get("demo.loading.start"), new Runnable() { public void run() { loading.showLoading(AstMessages.get("demo.loading.text")); }}),
                    trigger(AstMessages.get("demo.loading.stop"), new Runnable() { public void run() { loading.hideLoading(); }}))
        ));
        // ---- 展示矩阵 rollout 批 2：themeCompare 豁免——AstLoading 为局部加载遮罩
        //      （WRAP / FULLSCREEN 两档均为「叠于宿主面板之上的遮罩」形态），遮罩内为旋转
        //      spinner 动画，构建期静态快照无独立意义（豁免清单见 rollout 批 2 报告）----

        // ---- FULLSCREEN 全屏遮罩（demo 补齐批 3）：作为宿主窗口 GlassPane，全屏冻结
        //     鼠标/键盘事件；防锁死——2.5 秒后 Timer 自动 hideLoading 解冻（组件契约：
        //     hideLoading 淡出后 FULLSCREEN 自行 setVisible(false)）。
        // 审查 Minor④：两功能块页面整页面板化——全屏遮罩块同样入 section 卡片
        final AstLoading[] fsLoader = {null};
        p.add(section(AstMessages.get("demo.loading.fs-section"),
                row(null,
                trigger(AstMessages.get("demo.loading.fs-btn"), new Runnable() { public void run() {
                    if (frame == null) return;
                    if (fsLoader[0] == null) {          // 惰性单例：首次点击才装 GlassPane
                        fsLoader[0] = new AstLoading(AstLoading.Mode.FULLSCREEN, null);
                        frame.setGlassPane(fsLoader[0]);
                    }
                    fsLoader[0].showLoading(AstMessages.get("demo.loading.fs-text"));
                    new javax.swing.Timer(2500, new java.awt.event.ActionListener() {
                        public void actionPerformed(java.awt.event.ActionEvent e) {
                            ((javax.swing.Timer) e.getSource()).stop();
                            fsLoader[0].hideLoading();
                        }
                    }).start();
                }}),
                lbl(AstMessages.get("demo.loading.fs-hint")))));
        return p;
    }

    /** 骨架屏页（AstSkeleton 批八统一件）：八型各一 + setActive 加载切换（200ms 交叉淡化）
     *  + 动画总开关 + SHIMMER/PULSE 双风格切换。 */
    private static JComponent demoSkeleton() {
        JPanel p = vstack();
        // ① 八型各一：文本条（AntD 收尾比）/ 标题条 / 头像圆 / 卡片壳 / 图片 / 按钮 / 表格 / 列表行
        p.add(section(AstMessages.get("demo.skeleton.section"),
                row(null, lblWrap(AstMessages.get("demo.skeleton.hint-kinds"))),
                row(null,
                        fixed(AstSkeleton.of(AstSkeleton.Kind.TEXT, 3), 250, 140),
                        fixed(AstSkeleton.of(AstSkeleton.Kind.TITLE, 2), 250, 110),
                        fixed(AstSkeleton.of(AstSkeleton.Kind.AVATAR, 1), 70, 70),
                        fixed(AstSkeleton.of(AstSkeleton.Kind.CARD, 3), 290, 240)),
                row(null,
                        fixed(AstSkeleton.of(AstSkeleton.Kind.IMAGE, 1), 250, 170),
                        fixed(AstSkeleton.of(AstSkeleton.Kind.BUTTON, 1), 112, 70),
                        fixed(AstSkeleton.of(AstSkeleton.Kind.TABLE, 4), 330, 320),
                        fixed(AstSkeleton.of(AstSkeleton.Kind.LIST, 3), 290, 260)),
                row(null, lblWrap(AstMessages.get("demo.skeleton.hint-anim")))
        ));

        // ② 加载切换：TABLE(5) 骨架 ↔ 设备状态卡——setActive(false) 骨架淡出、content 淡入
        final AstSkeleton sk = AstSkeleton.of(AstSkeleton.Kind.TABLE, 5);
        AstCard real = new AstCard(AstMessages.get("demo.skeleton.title"));
        JPanel rc = new JPanel(new GridLayout(2, 1, 0, 4));
        rc.setOpaque(false);
        rc.add(lbl(AstMessages.get("demo.skeleton.loaded-1")));
        rc.add(lbl(AstMessages.get("demo.skeleton.loaded-2")));
        real.setContent(rc);
        sk.setContent(real);
        p.add(section(AstMessages.get("demo.skeleton.switch-section"),
                row(null, fixed(sk, 330, 260),
                        trigger(AstMessages.get("demo.skeleton.start"), new Runnable() { public void run() { sk.setActive(true); } }),
                        trigger(AstMessages.get("demo.skeleton.stop"), new Runnable() { public void run() { sk.setActive(false); } }),
                        trigger(AstMessages.get("demo.skeleton.anim-on"), new Runnable() { public void run() { sk.setAnimated(true); } }),
                        trigger(AstMessages.get("demo.skeleton.anim-off"), new Runnable() { public void run() { sk.setAnimated(false); } }),
                        trigger(AstMessages.get("demo.skeleton.style-shimmer"), new Runnable() { public void run() { sk.setAnimationStyle(AstSkeleton.AnimationStyle.SHIMMER); } }),
                        trigger(AstMessages.get("demo.skeleton.style-pulse"), new Runnable() { public void run() { sk.setAnimationStyle(AstSkeleton.AnimationStyle.PULSE); } }))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照（静态灰块形态，快照捕获期全局动画禁用即静态块）----
        p.add(ShowcaseSections.themeCompare("AstSkeleton", new Supplier<JComponent>() {
            public JComponent get() { return skeletonCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstSkeleton 页）：文本条 + 列表行两枚骨架。 */
    private static JComponent skeletonCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        u.add(fixed(AstSkeleton.of(AstSkeleton.Kind.TEXT, 3), 210, 140));
        u.add(fixed(AstSkeleton.of(AstSkeleton.Kind.LIST, 2), 220, 180));
        return u;
    }

    private static JComponent demoProgressOverlay() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.progress-overlay.section")));
        final JPanel target = new JPanel(new GridLayout(2, 1, 0, 4));
        target.setBackground(ThemeManager.getCurrent().getFillBase());
        target.add(lbl(AstMessages.get("demo.progress-overlay.running")));
        target.add(lbl(AstMessages.get("demo.progress-overlay.click")));
        fixed(target, 300, 90);
        final AstProgressOverlay.Handle[] handle = {null};
        p.add(row(null, target,
                trigger(AstMessages.get("demo.progress-overlay.install"), new Runnable() { public void run() {
                    if (handle[0] != null) return;      // 幂等：已装则忽略
                    handle[0] = AstProgressOverlay.install(target);
                    // 单发自熄（setRepeats(false)）：默认 repeats=true 会永久空转——
                    // 首次触发置空 handle 后每 2.5s 空跑，多次点击累积（上方全屏 Loading 同款有显式 stop）
                    javax.swing.Timer autoRemove = new javax.swing.Timer(2500, new java.awt.event.ActionListener() {
                        public void actionPerformed(java.awt.event.ActionEvent e) {
                            if (handle[0] != null && handle[0].isInstalled()) handle[0].remove();
                            handle[0] = null;
                        }
                    });
                    autoRemove.setRepeats(false);
                    autoRemove.start();
                }}),
                lbl(AstMessages.get("demo.progress-overlay.mounted-hint"))));
        // ---- 展示矩阵 rollout 批 2：themeCompare 豁免——AstProgressOverlay 为全屏进度遮罩
        //      （install 到 JLayeredPane 祖先、自动移除定时器），无构建期静态面板形态
        //      （豁免清单见 rollout 批 2 报告）----
        return p;
    }

    private static JComponent demoPopover() {
        JPanel p = vstack();
        JPanel body = new JPanel(new GridLayout(2, 1, 0, 4));
        body.setOpaque(false);
        body.add(lbl(AstMessages.get("demo.popover.body")));
        body.add(lbl(AstMessages.get("demo.popover.close")));
        AstPopover pop = new AstPopover(AstMessages.get("demo.popover.title"), body, AnimatedPopup.Direction.BELOW, AstMessages.get("demo.popover.trigger"));
        p.add(section(AstMessages.get("demo.popover.section"),
                row(null, pop)
        ));

        // ---- 悬停触发 + 弹出方位（批次④）：setTrigger(HOVER)——悬停弹出、移出收起；
        //      LEFT/RIGHT 非 BELOW 方位构造实例 ----
        JPanel hoverBody = new JPanel(new GridLayout(1, 1, 0, 4));
        hoverBody.setOpaque(false);
        hoverBody.add(lbl(AstMessages.get("demo.popover.hover-body")));
        AstPopover hover = new AstPopover(AstMessages.get("demo.popover.hover-title"), hoverBody, AnimatedPopup.Direction.ABOVE, AstMessages.get("demo.popover.hover-trigger"));
        hover.setTrigger(AstPopover.Trigger.HOVER);
        JPanel leftBody = new JPanel(new GridLayout(1, 1, 0, 4));
        leftBody.setOpaque(false);
        leftBody.add(lbl(AstMessages.get("demo.popover.left-body")));
        AstPopover leftPop = new AstPopover(AstMessages.get("demo.popover.left-title"), leftBody, AnimatedPopup.Direction.LEFT, AstMessages.get("demo.popover.left-trigger"));
        JPanel rightBody = new JPanel(new GridLayout(1, 1, 0, 4));
        rightBody.setOpaque(false);
        rightBody.add(lbl(AstMessages.get("demo.popover.right-body")));
        AstPopover rightPop = new AstPopover(AstMessages.get("demo.popover.right-title"), rightBody, AnimatedPopup.Direction.RIGHT, AstMessages.get("demo.popover.right-trigger"));
        p.add(section(AstMessages.get("demo.popover.dir-section"),
                row(null, hover, leftPop, rightPop)
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照（CardPanel 内容卡片离屏展示，包私有 → 反射构建，
        //      不触碰共享弹层与触发器；AstPopover 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstPopover", new Supplier<JComponent>() {
            public JComponent get() { return popoverCompareUnit(); }
        }));
        return p;
    }

    /**
     * 明暗对照单元（AstPopover 页）：气泡内容卡片（标题栏 + 分隔线 + 正文）静态形态。
     * CardPanel 为私有内部类、每次弹出由 updatePopupContent 重建 → 反射构建同构卡片，
     * 纯静态布局（无定时器、不弹层）。
     */
    private static JComponent popoverCompareUnit() {
        JPanel body = new JPanel(new GridLayout(2, 1, 0, 4));
        body.setOpaque(false);
        body.add(lbl(AstMessages.get("demo.popover.body")));
        body.add(lbl(AstMessages.get("demo.popover.close")));
        try {
            Class<?> cls = Class.forName("org.swelement.ui.AstPopover$CardPanel");
            java.lang.reflect.Constructor<?> ctor = cls.getDeclaredConstructor(String.class, JComponent.class);
            ctor.setAccessible(true);
            return (JComponent) ctor.newInstance(AstMessages.get("demo.popover.title"), body);
        } catch (Exception e) {
            throw new IllegalStateException("AstPopover.CardPanel 反射构建失败", e);
        }
    }

    /**
     * Popconfirm 演示页（W1-1）：危险确认（wrap 既有删除钮 · DANGER 确认钮）+
     * 默认形态（自建触发钮 · PRIMARY 确认钮）+ 操作回显标签 + 明暗对照。
     */
    private static JComponent demoPopconfirm() {
        JPanel p = vstack();
        final JLabel[] result = {lbl(" ")};
        // 危险确认：wrap 既有删除钮（主场景——表格行删除等；确认钮改 DANGER）
        AstButton deleteBtn = new AstButton(AstMessages.get("demo.popconfirm.delete-trigger"), AstButton.Type.DANGER, false);
        AstPopconfirm danger = new AstPopconfirm(deleteBtn, AstMessages.get("demo.popconfirm.delete-msg"));
        danger.setConfirmType(AstButton.Type.DANGER);
        danger.setOnConfirm(new Runnable() {
            /** 确认回显。 */
            public void run() { result[0].setText(AstMessages.getFmt("demo.popconfirm.msg-confirmed", "WO-2609-021")); }
        });
        danger.setOnCancel(new Runnable() {
            /** 取消回显。 */
            public void run() { result[0].setText(AstMessages.getFmt("demo.popconfirm.msg-cancelled", "WO-2609-021")); }
        });
        // 默认形态：自建触发钮 + PRIMARY 确认钮
        AstPopconfirm normal = new AstPopconfirm(AstMessages.get("demo.popconfirm.report-msg"),
                AstMessages.get("demo.popconfirm.report-trigger"));
        normal.setOnConfirm(new Runnable() {
            /** 报工确认回显。 */
            public void run() { result[0].setText(AstMessages.getFmt("demo.popconfirm.msg-confirmed", "SHIFT-1026")); }
        });
        p.add(section(AstMessages.get("demo.popconfirm.section"),
                row(null, danger, result[0])
        ));
        p.add(section(AstMessages.get("demo.popconfirm.section2"),
                row(null, normal)
        ));
        p.add(ShowcaseSections.themeCompare("AstPopconfirm", new Supplier<JComponent>() {
            public JComponent get() { return popconfirmCompareUnit(); }
        }));
        return p;
    }

    /**
     * 明暗对照单元（Popconfirm 页）：确认卡片静态形态。ConfirmCard 为包内静态类 →
     * 反射构建同构卡片（AstPopover.CardPanel 先例），纯静态布局（无弹层、无定时器）。
     */
    private static JComponent popconfirmCompareUnit() {
        try {
            Class<?> cls = Class.forName("org.swelement.ui.AstPopconfirm$ConfirmCard");
            java.lang.reflect.Constructor<?> ctor = cls.getDeclaredConstructor(new Class[]{AstPopconfirm.class});
            ctor.setAccessible(true);
            return (JComponent) ctor.newInstance(new AstPopconfirm(new javax.swing.JButton("x"),
                    AstMessages.get("demo.popconfirm.delete-msg")));
        } catch (Exception e) {
            throw new IllegalStateException("AstPopconfirm.ConfirmCard 反射构建失败", e);
        }
    }

    private static JComponent demoTooltip() {
        JPanel p = vstack();
        AstButton b1 = new AstButton(AstMessages.get("demo.tooltip.save"));
        AstTooltip.attach(b1, AstMessages.get("demo.tooltip.save-tip"));
        AstButton b2 = new AstButton(AstMessages.get("demo.tooltip.delete"));
        AstTooltip.attach(b2, AstMessages.get("demo.tooltip.delete-tip"));
        p.add(section(AstMessages.get("demo.tooltip.section"),
                row(null, b1, b2)
        ));

        // ---- 四向方位 + 浅色效果（批次④）：attach 三/四参重载——ABOVE/LEFT/RIGHT 三向 +
        //      双参默认 BELOW；Effect.LIGHT 走公开 attach(target,text,dir,effect) 路径 ----
        AstButton below = new AstButton(AstMessages.get("demo.tooltip.below"));
        AstTooltip.attach(below, AstMessages.get("demo.tooltip.below-tip"));
        AstButton above = new AstButton(AstMessages.get("demo.tooltip.above"));
        AstTooltip.attach(above, AstMessages.get("demo.tooltip.above-tip"), AnimatedPopup.Direction.ABOVE);
        AstButton left = new AstButton(AstMessages.get("demo.tooltip.left"));
        AstTooltip.attach(left, AstMessages.get("demo.tooltip.left-tip"), AnimatedPopup.Direction.LEFT);
        AstButton right = new AstButton(AstMessages.get("demo.tooltip.right"));
        AstTooltip.attach(right, AstMessages.get("demo.tooltip.right-tip"), AnimatedPopup.Direction.RIGHT);
        AstButton light = new AstButton(AstMessages.get("demo.tooltip.light"));
        AstTooltip.attach(light, AstMessages.get("demo.tooltip.light-tip"), AnimatedPopup.Direction.BELOW, AstTooltip.Effect.LIGHT);
        p.add(section(AstMessages.get("demo.tooltip.dir-section"),
                row(null, below, above, left, right, light)
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照（balloon 内容气泡静态形态；balloon 为 attach 弹层内
        //      的共享单例，加入页面会使其脱离弹层父链 → 代理容器原位重绘（paint 委托，不改父子）；
        //      AstTooltip 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstTooltip", new Supplier<JComponent>() {
            public JComponent get() { return tooltipCompareUnit(); }
        }));
        return p;
    }

    /**
     * 明暗对照单元（AstTooltip 页）：balloon 内容气泡静态形态。balloon 是共享单例
     * （private static final），不能纳入页面层级（否则脱离弹层父链破坏真实 tooltip）→
     * 用代理容器 paint 委托原位重绘。文字/效果经反射写入 currentText/currentEffect
     * （真实 show 前总会重设，无残留影响）；LIGHT 效果取主题 fillBlank/textPrimary，
     * 明暗两栏均为主题真实配色（组件内 assertContrast 自校验）。
     */
    private static JComponent tooltipCompareUnit() {
        try {
            java.lang.reflect.Field bf = AstTooltip.class.getDeclaredField("balloon");
            bf.setAccessible(true);
            final JComponent balloon = (JComponent) bf.get(null);
            java.lang.reflect.Field tf = AstTooltip.class.getDeclaredField("currentText");
            tf.setAccessible(true);
            tf.set(null, AstMessages.get("demo.tooltip.save-tip"));
            java.lang.reflect.Field ef = AstTooltip.class.getDeclaredField("currentEffect");
            ef.setAccessible(true);
            ef.set(null, AstTooltip.Effect.LIGHT);
            JPanel u = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    balloon.setSize(getWidth(), getHeight());
                    balloon.paint(g);
                }
                @Override public Dimension getPreferredSize() { return balloon.getPreferredSize(); }
            };
            u.setOpaque(false);
            u.setAlignmentX(Component.LEFT_ALIGNMENT);
            return u;
        } catch (Exception e) {
            throw new IllegalStateException("AstTooltip balloon 反射访问失败", e);
        }
    }

    private static JComponent demoRichTooltip() {
        JPanel p = vstack();
        AstRichTooltipManager mgr = AstRichTooltipManager.getInstance();
        AstButton save = new AstButton(AstMessages.get("demo.tooltip.save"));
        mgr.register(save, new AstRichTooltip(AstMessages.get("demo.richtip.save-title"), AstMessages.get("demo.richtip.save-desc")));
        AstButton shortcut = new AstButton(AstMessages.get("demo.richtip.cmd"));
        mgr.register(shortcut, new AstRichTooltip(AstMessages.get("demo.richtip.cmd"), AstMessages.get("demo.richtip.cmd-desc")));
        p.add(section(AstMessages.get("demo.richtip.section"),
                row(null, save, shortcut)
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照（TooltipPanel 内容面板离屏展示，包私有 → 反射新建
        //      实例，不触碰 Manager 共享单例；AstRichTooltip 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstRichTooltip", new Supplier<JComponent>() {
            public JComponent get() { return richTooltipCompareUnit(); }
        }));
        return p;
    }

    /**
     * 明暗对照单元（AstRichTooltip 页）：内容面板（标题 + 多段描述）静态形态。
     * TooltipPanel 为包私有且 Manager 持有共享单例 → 反射「新建实例」（单例不可复用，
     * 加入页面会破坏真实弹出）+ 反射 setContent 灌内容。
     */
    private static JComponent richTooltipCompareUnit() {
        try {
            Class<?> cls = Class.forName("org.swelement.ui.AstRichTooltip$TooltipPanel");
            java.lang.reflect.Constructor<?> ctor = cls.getDeclaredConstructor();
            ctor.setAccessible(true);
            JComponent panel = (JComponent) ctor.newInstance();
            java.lang.reflect.Method setContent = cls.getDeclaredMethod("setContent", String.class, String[].class);
            setContent.setAccessible(true);
            setContent.invoke(panel, AstMessages.get("demo.richtip.save-title"),
                    new String[]{AstMessages.get("demo.richtip.save-desc")});
            panel.setSize(panel.getPreferredSize());
            return panel;
        } catch (Exception e) {
            throw new IllegalStateException("AstRichTooltip.TooltipPanel 反射构建失败", e);
        }
    }

    private static JComponent demoMenu() {
        JPanel p = vstack();
        AstMenu h = new AstMenu();
        h.addMenuItem(AstMessages.get("demo.menu.h-processing"), null);
        h.addMenuItem(AstMessages.get("demo.menu.h-workbench"), null);
        h.addSubMenu(AstMessages.get("demo.menu.h-messages"), new String[]{AstMessages.get("demo.menu.unread"), AstMessages.get("demo.menu.read")}, new Runnable[]{null, null});
        h.setActive(0);
        p.add(section(AstMessages.get("demo.menu.h-section"),
                row(null, h)
        ));
        AstMenu v = new AstMenu();
        v.setMode(AstMenu.Mode.VERTICAL);
        v.addMenuItem(AstMessages.get("demo.menu.v-home"), null);
        v.addSubMenu(AstMessages.get("demo.menu.v-components"), new String[]{AstMessages.get("demo.menu.v-basic"), AstMessages.get("demo.menu.v-input"), AstMessages.get("demo.menu.v-feedback")}, new Runnable[]{null, null, null});
        v.addMenuItem(AstMessages.get("demo.menu.v-settings"), null);
        v.setExpanded(1);
        p.add(section(AstMessages.get("demo.menu.v-section"),
                row(null, fixed(v, 220, 6 * 40))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照
        //     （AstMenu 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstMenu", new Supplier<JComponent>() {
            public JComponent get() { return menuCompareUnit(); }
        }));
        // ---- 高级交互（2026-10-23 二期）提示节 ----
        p.add(section(AstMessages.get("demo.menu.advint-title"),
                lbl(AstMessages.get("demo.menu.advint-hint"))));
        return p;
    }

    /** 明暗对照单元（AstMenu 页）：竖向菜单（子菜单内联展开），每栏各自新建实例。 */
    private static JComponent menuCompareUnit() {
        AstMenu v = new AstMenu();
        v.setMode(AstMenu.Mode.VERTICAL);
        v.addMenuItem(AstMessages.get("demo.menu.v-home"), null);
        v.addSubMenu(AstMessages.get("demo.menu.v-components"), new String[]{AstMessages.get("demo.menu.v-basic"), AstMessages.get("demo.menu.v-input"), AstMessages.get("demo.menu.v-feedback")}, new Runnable[]{null, null, null});
        v.addMenuItem(AstMessages.get("demo.menu.v-settings"), null);
        v.setExpanded(1);
        return fixed(v, 220, 6 * 40);
    }

    private static JComponent demoTabs() {
        JPanel p = vstack();
        AstTabs h = new AstTabs();
        h.addTab(AstMessages.get("demo.tabs.user"), lbl(AstMessages.get("demo.tabs.user-body")));
        h.addTab(AstMessages.get("demo.tabs.role"), lbl(AstMessages.get("demo.tabs.role-body")));
        h.addTab(AstMessages.get("demo.tabs.log"), lbl(AstMessages.get("demo.tabs.log-body")));
        p.add(section(AstMessages.get("demo.tabs.h-section"),
                row(null, fixed(h, 480, 160))
        ));
        AstTabs v = new AstTabs();
        v.setMode(AstTabs.MODE_VERTICAL);
        v.setSidebarWidth(160);
        v.addTab(AstMessages.get("demo.tabs.overview"), lbl(AstMessages.get("demo.tabs.overview-body")));
        v.addTab(AstMessages.get("demo.tabs.order"), lbl(AstMessages.get("demo.tabs.order-body")));
        p.add(section(AstMessages.get("demo.tabs.v-section"),
                row(null, fixed(v, 420, 140))
        ));

        // ---- 可关闭标签页（批次④）：setTabClosable 在标题行尾绘 ×，点击关闭并移除面板；
        //      addTabCloseListener 收到移除前索引。AstTabs 无标签数查询 → demo 侧维护标题镜像回显；
        //      「还原」按钮先摘监听再清场重建（removeTab 同样会触发关闭监听）----
        final AstTabs closable = new AstTabs();
        final String[] closeTitles = {AstMessages.get("demo.tabs.todo"), AstMessages.get("demo.tabs.doing"),
                AstMessages.get("demo.common.completed"), AstMessages.get("demo.tabs.archived")};
        for (int i = 0; i < closeTitles.length; i++) {
            closable.addTab(closeTitles[i], lbl(AstMessages.getFmt("demo.tabs.tab-body", closeTitles[i])));
            closable.setTabClosable(i, true);
        }
        final java.util.List<String> remainTitles = new ArrayList<String>(Arrays.asList(closeTitles));
        final JLabel tabsCloseEcho = lbl(AstMessages.get("demo.tabs.close-init"));
        final java.util.function.Consumer<Integer> closeListener = new java.util.function.Consumer<Integer>() {
            public void accept(Integer idx) {
                String removed = remainTitles.remove(idx.intValue());
                tabsCloseEcho.setText(AstMessages.getFmt("demo.tabs.closed", removed, idx, remainTitles.size()));
            }
        };
        closable.addTabCloseListener(closeListener);
        AstButton restoreTabs = new AstButton(AstMessages.get("demo.tabs.restore"));
        restoreTabs.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                closable.removeTabCloseListener(closeListener);
                while (!remainTitles.isEmpty()) {
                    remainTitles.remove(0);
                    closable.removeTab(0);
                }
                for (int i = 0; i < closeTitles.length; i++) {
                    closable.addTab(closeTitles[i], lbl(AstMessages.getFmt("demo.tabs.tab-body", closeTitles[i])));
                    closable.setTabClosable(i, true);
                }
                remainTitles.addAll(Arrays.asList(closeTitles));
                closable.addTabCloseListener(closeListener);
                tabsCloseEcho.setText(AstMessages.get("demo.tabs.restored"));
            }
        });
        p.add(section(AstMessages.get("demo.tabs.closable-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.tabs.closable-tip"),
                    row(null, fixed(closable, 480, 150), restoreTabs, tabsCloseEcho))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照
        //     （AstTabs 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstTabs", new Supplier<JComponent>() {
            public JComponent get() { return tabsCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstTabs 页）：三页水平标签页（默认选中首页）。 */
    private static JComponent tabsCompareUnit() {
        AstTabs h = new AstTabs();
        h.addTab(AstMessages.get("demo.tabs.user"), lbl(AstMessages.get("demo.tabs.user-body")));
        h.addTab(AstMessages.get("demo.tabs.role"), lbl(AstMessages.get("demo.tabs.role-body")));
        h.addTab(AstMessages.get("demo.tabs.log"), lbl(AstMessages.get("demo.tabs.log-body")));
        return fixed(h, 440, 120);
    }

    private static JComponent demoBreadcrumb() {
        JPanel p = vstack();
        final JLabel echo = lbl(AstMessages.get("demo.breadcrumb.echo-init"));
        AstBreadcrumb bc = new AstBreadcrumb(new ArrayList<String>(Arrays.asList(
                AstMessages.get("demo.breadcrumb.home"), AstMessages.get("demo.menu.v-components"), "AstBreadcrumb")));
        bc.setSeparator("/");
        bc.setItemClickListener(new java.util.function.Consumer<Integer>() {
            public void accept(Integer idx) { echo.setText(AstMessages.getFmt("demo.breadcrumb.echo", idx)); }
        });
        p.add(section(AstMessages.get("demo.breadcrumb.section"),
                row(null, bc, echo)
        ));

        // ---- 展示矩阵 rollout 批 2：themeCompare——组件 idle 项对比度断言原硬编码 Color.WHITE
        //      对照面（暗色捕获必炸），已由 8b5d1ae 修复为 theme().getFillBlank()（暗色探针实证），
        //      豁免解除：8b5d1ae 前的原始说明见 rollout 批 2 报告 ----
        p.add(ShowcaseSections.themeCompare("AstBreadcrumb", new Supplier<JComponent>() {
            public JComponent get() {
                return new AstBreadcrumb(new ArrayList<String>(Arrays.asList(
                        AstMessages.get("demo.breadcrumb.home"), AstMessages.get("demo.menu.v-components"), "AstBreadcrumb")));
            }
        }));
        return p;
    }

    private static JComponent demoPagination() {
        JPanel p = vstack();
        final JLabel echo = lbl(AstMessages.get("demo.pagination.echo-init"));
        AstPagination p1 = new AstPagination(200, 10, 3);
        p1.addPageChangeListener(new java.util.function.IntConsumer() {
            public void accept(int page) { echo.setText(AstMessages.getFmt("demo.pagination.echo", page)); }
        });
        AstPagination p2 = new AstPagination(120, 10, 2);
        p2.setSize(AstPagination.SIZE_SMALL);
        p.add(section(AstMessages.get("demo.pagination.section"),
                row(null, p1, echo),
                row(null, p2, lbl("SIZE_SMALL"))
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 + 明暗对照
        //     （交互演示省略：上方分页已带页码变化实时回显）----
        p.add(ShowcaseSections.sizeTierRow(new AstPagination(50, 10, 1)));
        p.add(ShowcaseSections.themeCompare("AstPagination", new Supplier<JComponent>() {
            public JComponent get() { return paginationCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstPagination 页）：200 条 · 每页 10 · 当前第 3 页。 */
    private static JComponent paginationCompareUnit() {
        return new AstPagination(200, 10, 3);
    }

    private static JComponent demoDropdown() {
        JPanel p = vstack();
        AstDropdown dd = new AstDropdown(AstMessages.get("demo.dropdown.more"), new AstDropdown.Item[]{
                new AstDropdown.Item(AstMessages.get("demo.dropdown.import"), new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) { System.out.println("导入"); }}),
                new AstDropdown.Item(AstMessages.get("demo.dropdown.export"), new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) { System.out.println("导出"); }}),
                new AstDropdown.Item(AstMessages.get("demo.dropdown.archive"), new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) { System.out.println("归档"); }}),
        });
        p.add(section(AstMessages.get("demo.dropdown.section"),
                row(null, dd)
        ));

        // ---- 方向构造重载（批次④）：AstDropdown(String, Item[], AnimatedPopup.Direction.ABOVE)
        //      ——菜单向上展开（默认 BELOW），适合页面底部工具条 ----
        AstDropdown ddAbove = new AstDropdown(AstMessages.get("demo.dropdown.up"), new AstDropdown.Item[]{
                new AstDropdown.Item(AstMessages.get("demo.dropdown.pin"), null),
                new AstDropdown.Item(AstMessages.get("demo.dropdown.refresh-list"), null),
        }, AnimatedPopup.Direction.ABOVE);
        p.add(section(AstMessages.get("demo.dropdown.up-section"),
                row(null, ddAbove, lbl(AstMessages.get("demo.dropdown.up-hint")))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照（触发器静态形态；下拉弹层为瞬态弹出、
        //      非构建期形态；AstDropdown 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstDropdown", new Supplier<JComponent>() {
            public JComponent get() { return dropdownCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstDropdown 页）：「更多操作」触发器静态形态（菜单项不带回调）。 */
    private static JComponent dropdownCompareUnit() {
        return new AstDropdown(AstMessages.get("demo.dropdown.more"), new AstDropdown.Item[]{
                new AstDropdown.Item(AstMessages.get("demo.dropdown.import"), null),
                new AstDropdown.Item(AstMessages.get("demo.dropdown.export"), null),
                new AstDropdown.Item(AstMessages.get("demo.dropdown.archive"), null),
        });
    }

    private static JComponent demoSplitButton() {
        JPanel p = vstack();
        AstSplitButton sb = new AstSplitButton(AstMessages.get("demo.tooltip.save"));
        sb.setAction(new Runnable() { public void run() { System.out.println("[ComponentShowcase] split 主动作"); }});
        sb.setMenuSupplier(new Supplier<JComponent>() {
            public JComponent get() {
                JPanel m = new JPanel(new GridLayout(0, 1, 0, 2));
                m.add(new AstButton(AstMessages.get("demo.splitbutton.save-as"), AstButton.Type.DEFAULT, false));
                m.add(new AstButton(AstMessages.get("demo.splitbutton.export-pdf"), AstButton.Type.DEFAULT, false));
                m.add(new AstButton(AstMessages.get("demo.splitbutton.print-preview"), AstButton.Type.DEFAULT, false));
                return m;
            }
        });
        // 禁用对照（批次④）：setEnabled(false)——主动作与菜单区一并灰化、点击无响应
        AstSplitButton sbDisabled = new AstSplitButton(AstMessages.get("demo.tooltip.save"));
        sbDisabled.setMenuSupplier(new Supplier<JComponent>() {
            public JComponent get() {
                JPanel m = new JPanel(new GridLayout(0, 1, 0, 2));
                m.add(new AstButton(AstMessages.get("demo.splitbutton.save-as"), AstButton.Type.DEFAULT, false));
                return m;
            }
        });
        sbDisabled.setEnabled(false);
        p.add(section(AstMessages.get("demo.splitbutton.section"),
                row(null, sb, sbDisabled, lbl(AstMessages.get("demo.splitbutton.disabled-hint")))
        ));

        // ---- 展示矩阵 rollout 批 2：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstSplitButton(AstMessages.get("demo.tooltip.save"))));
        p.add(ShowcaseSections.themeCompare("AstSplitButton", new Supplier<JComponent>() {
            public JComponent get() { return splitButtonCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstSplitButton 页）：主动作 + 菜单区触发器静态形态。 */
    private static JComponent splitButtonCompareUnit() {
        AstSplitButton sb = new AstSplitButton(AstMessages.get("demo.tooltip.save"));
        sb.setMenuSupplier(new Supplier<JComponent>() {
            public JComponent get() {
                JPanel m = new JPanel(new GridLayout(0, 1, 0, 2));
                m.add(new AstButton(AstMessages.get("demo.splitbutton.save-as"), AstButton.Type.DEFAULT, false));
                m.add(new AstButton(AstMessages.get("demo.splitbutton.export-pdf"), AstButton.Type.DEFAULT, false));
                return m;
            }
        });
        return sb;
    }

    private static JComponent demoSteps() {
        JPanel p = vstack();
        AstSteps s = new AstSteps(Arrays.asList(AstMessages.get("demo.steps.register"), AstMessages.get("demo.steps.profile"),
                AstMessages.get("demo.steps.verify"), AstMessages.get("wizard.finish")));
        s.setCurrent(1);
        p.add(section(AstMessages.get("demo.steps.section"),
                row(null, s)
        ));
        AstSteps simple = new AstSteps(Arrays.asList(AstMessages.get("demo.steps.place-order"), AstMessages.get("demo.steps.pay"),
                AstMessages.get("demo.steps.ship"), AstMessages.get("demo.steps.receive")));
        simple.setSimple(true);
        simple.setCurrent(2);
        p.add(section(AstMessages.get("demo.steps.simple-section"),
                row(null, simple)
        ));

        // ---- 竖向 + 状态覆写 + 程序步进（批次④）：setDirection(VERTICAL) 竖向实例；
        //      setStepStatus 显式 SUCCESS（绿底对勾）/ ERROR（红底叉）覆盖 current 自动推导；
        //      next()/prev() 程序步进（末步/首步返回 false 不动），步进结果实时回显 ----
        final AstSteps vert = new AstSteps(Arrays.asList(AstMessages.get("demo.steps.pick"), AstMessages.get("demo.steps.assemble"),
                AstMessages.get("demo.steps.qc"), AstMessages.get("demo.steps.stock")));
        vert.setDirection(AstSteps.Direction.VERTICAL);
        vert.setCurrent(1);
        vert.setStepStatus(0, AstSteps.Status.SUCCESS);
        vert.setStepStatus(2, AstSteps.Status.ERROR);
        final JLabel stepEcho = lbl(AstMessages.get("demo.steps.vert-echo-init"));
        AstButton prevStep = new AstButton(AstMessages.get("wizard.prev"));
        prevStep.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!vert.prev()) {
                    stepEcho.setText(AstMessages.get("demo.steps.first"));
                } else {
                    stepEcho.setText(AstMessages.getFmt("demo.steps.cur-prev", vert.getCurrent()));
                }
            }
        });
        AstButton nextStep = new AstButton(AstMessages.get("wizard.next"), AstButton.Type.PRIMARY, false);
        nextStep.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!vert.next()) {
                    stepEcho.setText(AstMessages.get("demo.steps.last"));
                } else {
                    stepEcho.setText(AstMessages.getFmt("demo.steps.cur-next", vert.getCurrent()));
                }
            }
        });
        p.add(section(AstMessages.get("demo.steps.vert-section"),
                row(null, fixed(vert, 200, 244)),
                ShowcaseSections.interactionArea(AstMessages.get("demo.steps.vert-tip"),
                    row(null, prevStep, nextStep, stepEcho))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照
        //     （AstSteps 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstSteps", new Supplier<JComponent>() {
            public JComponent get() { return stepsCompareUnit(); }
        }));
        // ---- 高级交互（2026-10-23 二期）提示节 ----
        p.add(section(AstMessages.get("demo.steps.advint-title"),
                lbl(AstMessages.get("demo.steps.advint-hint"))));
        return p;
    }

    /** 明暗对照单元（AstSteps 页）：四步流程当前第 2 步。 */
    private static JComponent stepsCompareUnit() {
        AstSteps s = new AstSteps(Arrays.asList(AstMessages.get("demo.steps.register"), AstMessages.get("demo.steps.profile"),
                AstMessages.get("demo.steps.verify"), AstMessages.get("wizard.finish")));
        s.setCurrent(1);
        return s;
    }

    private static JComponent demoSegmented() {
        JPanel p = vstack();
        final JLabel echo = lbl(AstMessages.get("demo.segmented.echo-init"));
        AstSegmented seg = new AstSegmented();
        seg.addItem(AstMessages.get("demo.common.day")).addItem(AstMessages.get("demo.common.week")).addItem(AstMessages.get("demo.common.month"));
        seg.setSelectedIndex(0);
        seg.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int index) { echo.setText(AstMessages.getFmt("demo.segmented.echo", index)); }
        });
        AstSegmented icons = new AstSegmented();
        icons.addItem(new AstIcon(AstIcon.Type.CHECK))
             .addItem(AstMessages.get("demo.segmented.new"), new AstIcon(AstIcon.Type.PLUS))
             .addItem(AstMessages.get("demo.segmented.find"), new AstIcon(AstIcon.Type.SEARCH));
        icons.setSelectedIndex(1);
        AstSegmented disabled = new AstSegmented();
        disabled.addItem(AstMessages.get("demo.segmented.list")).addItem(AstMessages.get("demo.segmented.board")).addItem(AstMessages.get("demo.segmented.calendar"));
        disabled.setSelectedIndex(2);
        disabled.setEnabled(false);
        p.add(section(AstMessages.get("demo.segmented.section"),
                row(null, seg, echo),
                row(null, icons, disabled, lbl(AstMessages.get("demo.segmented.hint")))
        ));

        // ---- 展示矩阵 rollout 批 2：尺寸档位 / 明暗对照 ----
        AstSegmented tierSeg = new AstSegmented();
        tierSeg.addItem(AstMessages.get("demo.common.day")).addItem(AstMessages.get("demo.common.week")).addItem(AstMessages.get("demo.common.month"));
        tierSeg.setSelectedIndex(0);
        p.add(ShowcaseSections.sizeTierRow(tierSeg));
        p.add(ShowcaseSections.themeCompare("AstSegmented", new Supplier<JComponent>() {
            public JComponent get() { return segmentedCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstSegmented 页）：文字段 + 禁用段。 */
    private static JComponent segmentedCompareUnit() {
        AstSegmented a = new AstSegmented();
        a.addItem(AstMessages.get("demo.common.day")).addItem(AstMessages.get("demo.common.week")).addItem(AstMessages.get("demo.common.month"));
        a.setSelectedIndex(1);
        AstSegmented d = new AstSegmented();
        d.addItem(AstMessages.get("demo.segmented.list")).addItem(AstMessages.get("demo.segmented.board"));
        d.setSelectedIndex(0);
        d.setEnabled(false);
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        u.add(a);
        u.add(d);
        return u;
    }

    private static JComponent demoStatistic() {
        JPanel p = vstack();
        AstStatistic users = new AstStatistic(AstMessages.get("demo.statistic.users"), 12864);
        users.setDelta(12.5);
        AstStatistic orders = new AstStatistic(AstMessages.get("demo.statistic.orders"), 3021);
        orders.setDelta(-3.2);
        AstStatistic amount = new AstStatistic(AstMessages.get("demo.statistic.amount"), 986500);
        amount.setFormat(java.text.NumberFormat.getNumberInstance());
        p.add(section(AstMessages.get("demo.statistic.section"),
                row(null, users, orders, amount)
        ));

        // ---- 展示矩阵：明暗对照 ----
        p.add(ShowcaseSections.themeCompare("AstStatistic", new Supplier<JComponent>() {
            public JComponent get() { return demoStatisticInner(); }
        }));

        // ---- attachSparkline 迷你趋势图（demo 补齐批 3）：统计值下挂 AstSparkline
        //     （varargs double 序列即整条曲线），随数值组件同宽绘制。
        AstStatistic yield = new AstStatistic(AstMessages.get("demo.statistic.yield"), 1826);
        yield.setDelta(8.4);
        yield.attachSparkline(new AstSparkline(1420, 1560, 1495, 1680, 1735, 1790, 1826));
        p.add(section(AstMessages.get("demo.statistic.spark-section"),
                row(null, fixed(yield, 280, 120))
        ));
        return p;
    }

    private static JComponent demoStatisticInner() {
        JPanel p = vstack();
        AstStatistic users = new AstStatistic(AstMessages.get("demo.statistic.users"), 12864);
        users.setDelta(12.5);
        p.add(row(null, users));
        return p;
    }

    private static JComponent demoEmpty() {
        JPanel p = vstack();
        AstEmpty e1 = new AstEmpty(AstMessages.get("empty.default"));
        AstEmpty e2 = new AstEmpty(AstMessages.get("demo.empty.custom"));
        e2.setIconType(AstIcon.Type.SEARCH);
        AstButton create = new AstButton(AstMessages.get("demo.empty.create"), AstButton.Type.PRIMARY, false);
        e2.setAction(create);
        p.add(section(AstMessages.get("demo.empty.section"),
                row(null, fixed(e1, 280, 200), fixed(e2, 280, 200))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照
        //     （AstEmpty 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstEmpty", new Supplier<JComponent>() {
            public JComponent get() { return emptyCompareUnit(); }
        }));

        // ---- setImage 自定义图片空态（demo 补齐批 3）：Icon 替换内置图标向量并置空
        //     iconType（再调 setIconType 可切回）。无图片资源 → 代码生成 BufferedImage
        //     构造 ImageIcon（64×48 空料盒示意，纯图形无文字，不涉文字对比度）。
        BufferedImage emptyImg = new BufferedImage(64, 48, BufferedImage.TYPE_INT_ARGB);
        Graphics2D eg = emptyImg.createGraphics();
        try {
            eg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            eg.setColor(new Color(0x909399));                       // 盒体描边灰
            eg.drawRoundRect(6, 12, 52, 30, 6, 6);                  // 料盒盒体
            eg.setColor(new Color(0xC0C4CC));                       // 盒盖浅灰
            eg.fillRect(6, 8, 52, 6);
            eg.setColor(new Color(0x909399));
            eg.drawLine(18, 20, 18, 34);                            // 盒内三格分隔
            eg.drawLine(32, 20, 32, 34);
            eg.drawLine(46, 20, 46, 34);
        } finally {
            eg.dispose();
        }
        AstEmpty e3 = new AstEmpty(AstMessages.get("demo.empty.carrier"));
        e3.setImage(new javax.swing.ImageIcon(emptyImg));
        p.add(section(AstMessages.get("demo.empty.image-section"),
                row(null, fixed(e3, 280, 200))
        ));
        return p;
    }

    /** 明暗对照单元（AstEmpty 页）：默认 / 自定义图标 + 动作按钮 两枚空状态。 */
    private static JComponent emptyCompareUnit() {
        AstEmpty e1 = new AstEmpty(AstMessages.get("empty.default"));
        AstEmpty e2 = new AstEmpty(AstMessages.get("demo.empty.custom"));
        e2.setIconType(AstIcon.Type.SEARCH);
        e2.setAction(new AstButton(AstMessages.get("demo.empty.create"), AstButton.Type.PRIMARY, false));
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        u.add(fixed(e1, 220, 150));
        u.add(fixed(e2, 220, 150));
        return u;
    }

    private static JComponent demoCloseButton() {
        JPanel p = vstack();

        // ---- 回调与禁用（批次④）：setOnClose 回调计数回显；setEnabled(false) 禁用态点击无响应 ----
        final int[] closedCount = {0};
        final JLabel closeEcho = lbl(AstMessages.get("demo.closebutton.echo-init"));
        AstCloseButton cb = new AstCloseButton();
        cb.setOnClose(new Runnable() {
            public void run() {
                closedCount[0]++;
                closeEcho.setText(AstMessages.getFmt("demo.closebutton.echo", closedCount[0]));
            }
        });
        AstCloseButton cbDisabled = new AstCloseButton(32);
        cbDisabled.setEnabled(false);
        p.add(section(AstMessages.get("demo.closebutton.section"),
                row(null, new AstCloseButton(), new AstCloseButton(32)),
                ShowcaseSections.interactionArea(AstMessages.get("demo.closebutton.tip"),
                    row(null, cb, cbDisabled, lbl(AstMessages.get("demo.closebutton.disabled-hint")), closeEcho))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照
        //     （AstCloseButton 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstCloseButton", new Supplier<JComponent>() {
            public JComponent get() { return closeButtonCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstCloseButton 页）：默认 20 / 大号 32 两枚。 */
    private static JComponent closeButtonCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        u.add(new AstCloseButton());
        u.add(new AstCloseButton(32));
        return u;
    }

    // ==================== 布局体系实景页（P1 原语 + P2 结构/模板，一页四节） ====================

    /**
     * 「布局体系」页：消费布局全家福——原语（{@link AstRow}/{@link AstColumn}/
     * {@link AstSpace}/{@link AstPanel}/{@link AstSection}）、结构（{@link AstGrid}/
     * {@link AstForm}/{@link AstSplit}/{@link AstContainer}）与模板（{@link AstListPage}），
     * 四节实景由 {@link AstSection} 组织。间距全部经 {@link Space} 档位，不出现手写像素。
     */
    private static JComponent demoLayout() {
        // 外层 chrome（buildSection 的 vstack）已带 16px 页边距——这里不再叠加边框，
        // 避免 860 定宽块 + 双层边框把页面撑出横向滚动
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.add(layoutPrimitivesSection());
        p.add(layoutGridFormSection());
        p.add(layoutListPageSection());
        p.add(layoutSplitContainerSection());
        return p;
    }

    /** 第①节：原语混排——AstRow(FILL) / AstColumn(FILL_WIDTH) / AstSpace 弹簧 / AstPanel 双模式。 */
    private static JComponent layoutPrimitivesSection() {
        AstSection s = new AstSection(AstMessages.get("demo.layout.s1-title"),
                AstMessages.get("demo.layout.s1-desc"));

        // AstRow：默认 SM(8) 行距；末格 AstRow.FILL 撑满剩余宽
        // （区块内容列默认按 preferred 宽堆叠——FILL 语义需把所在行拉满区块宽才可见）
        AstRow row = new AstRow();
        row.add(new AstTag(AstMessages.get("demo.layout.row-tag"), AstTag.Type.PRIMARY, false));
        row.add(new AstButton(AstMessages.get("demo.layout.btn-a")));
        row.add(new AstButton(AstMessages.get("demo.layout.btn-b")));
        row.add(fillCell(AstMessages.get("demo.layout.fill-cell")), AstRow.FILL);
        s.getContentColumn().add(row, AstColumn.FILL_WIDTH);

        // AstColumn：块间 SM(8)；末项 AstColumn.FILL_WIDTH 撑满列宽
        AstColumn col = new AstColumn(Space.SM);
        AstInput prefInput = new AstInput(AstMessages.get("demo.layout.pref-input"));
        prefInput.setColumns(18);
        col.add(prefInput);
        col.add(new AstInput(AstMessages.get("demo.layout.fill-input")), AstColumn.FILL_WIDTH);
        s.getContentColumn().add(col, AstColumn.FILL_WIDTH);

        // AstSpace：定档水平留白 + hglue 弹簧（在 AstRow 里需 FILL 标记才吸收剩余宽）
        AstRow spacer = new AstRow();
        spacer.add(lbl(AstMessages.get("demo.layout.left")));
        spacer.add(AstSpace.h(Space.XL));
        spacer.add(lbl(AstMessages.get("demo.layout.h-gap")));
        spacer.add(AstSpace.hglue(), AstRow.FILL);
        spacer.add(lbl(AstMessages.get("demo.layout.hglue")));
        s.getContentColumn().add(spacer, AstColumn.FILL_WIDTH);

        // AstRow 纵向对齐（批次④）：同行「高个按钮 + 矮个标签」的 VAlign 对照——
        // TOP 顶线 / BOTTOM 底线（默认 CENTER 已由本节其余行隐式演示）
        AstRow rTop = new AstRow(Space.SM, AstRow.VAlign.TOP);
        AstButton tallA = new AstButton(AstMessages.get("demo.layout.main-action"), AstButton.Type.PRIMARY, false);
        tallA.setSize(SizeTier.LARGE);
        rTop.add(tallA);
        rTop.add(lbl(AstMessages.get("demo.layout.valign-top")));
        rTop.add(new AstButton(AstMessages.get("demo.layout.normal-item")));
        s.getContentColumn().add(rTop, AstColumn.FILL_WIDTH);
        AstRow rBottom = new AstRow(Space.SM, AstRow.VAlign.BOTTOM);
        AstButton tallB = new AstButton(AstMessages.get("demo.layout.main-action"), AstButton.Type.PRIMARY, false);
        tallB.setSize(SizeTier.LARGE);
        rBottom.add(tallB);
        rBottom.add(lbl(AstMessages.get("demo.layout.valign-bottom")));
        rBottom.add(new AstButton(AstMessages.get("demo.layout.normal-item")));
        s.getContentColumn().add(rBottom, AstColumn.FILL_WIDTH);

        // AstSpace 竖向（批次④）：v(XL) 定档竖向留白 + vglue 竖向弹簧（推底）——
        // 弹簧需纵向弹性感知的宿主布局，这里用 BoxLayout.Y_AXIS 的 AstPanel(true)
        // （AstColumn 块级堆叠不吞竖向剩余高，vglue 无效）
        AstPanel vhost = new AstPanel(true);
        vhost.setPadding(Space.MD);
        vhost.setLayout(new BoxLayout(vhost, BoxLayout.Y_AXIS));
        JLabel vtop = lbl(AstMessages.get("demo.layout.top"));
        vtop.setAlignmentX(Component.LEFT_ALIGNMENT);
        vhost.add(vtop);
        vhost.add(AstSpace.v(Space.XL));
        JLabel vmid = lbl(AstMessages.get("demo.layout.v-gap"));
        vmid.setAlignmentX(Component.LEFT_ALIGNMENT);
        vhost.add(vmid);
        vhost.add(AstSpace.vglue());
        JLabel vbottom = lbl(AstMessages.get("demo.layout.vglue"));
        vbottom.setAlignmentX(Component.LEFT_ALIGNMENT);
        vhost.add(vbottom);
        fixed(vhost, 340, 150);
        s.getContentColumn().add(vhost);

        // AstPanel：透明分组模式（背景由父级决定） vs 面板模式（fillBlank 底 + 边 + 圆角 + MD 内边距）
        AstRow panels = new AstRow(Space.MD);
        AstPanel transparent = new AstPanel();
        transparent.add(lbl(AstMessages.get("demo.layout.panel-transparent")));
        fixed(transparent, 340, 64);
        AstPanel bordered = new AstPanel(true);
        bordered.setPadding(Space.MD);
        bordered.add(lbl(AstMessages.get("demo.layout.panel-bordered")));
        fixed(bordered, 340, 64);
        panels.add(transparent);
        panels.add(bordered);
        s.add(panels);
        return s;
    }

    /** 第②节：AstGrid(2) 筛选区（末行 span=2 跨列）+ AstForm 双列表单（setLabelWidthAuto + setActions）。 */
    private static JComponent layoutGridFormSection() {
        AstSection s = new AstSection(AstMessages.get("demo.layout.s2-title"),
                AstMessages.get("demo.layout.s2-desc"));

        // 两列筛选区：Grid 顺序填充，查询/重置操作行跨两列
        AstGrid filter = new AstGrid(2);
        AstRow kw = new AstRow(Space.SM);
        kw.add(lbl(AstMessages.get("demo.filter.keywords")));
        AstInput kwInput = new AstInput(AstMessages.get("demo.layout.kw-order"));
        kwInput.setColumns(16);
        kw.add(kwInput);
        filter.add(kw);
        AstRow st = new AstRow(Space.SM);
        st.add(lbl(AstMessages.get("demo.filter.status")));
        st.add(new AstSelect(new String[]{AstMessages.get("demo.filter.all"), AstMessages.get("demo.layout.st-pay-pending"),
                AstMessages.get("demo.layout.st-shipped"), AstMessages.get("demo.common.completed")}));
        filter.add(st);
        AstRow ops = new AstRow(Space.SM);
        ops.add(new AstButton(AstMessages.get("demo.filter.search"), AstButton.Type.PRIMARY, false));
        ops.add(new AstButton(AstMessages.get("demo.filter.reset")));
        filter.add(ops, 2);
        s.getContentColumn().add(filter, AstColumn.FILL_WIDTH); // 筛选区拉满区块宽（两列均分）

        // AstGrid(int, Space, Space) 构造重载（批次④）：自定义间距档——三列信息格取
        // 列距 LG(24) / 行距 XS(4)（单参构造默认 MD(16)/SM(8)），与上方筛选区对照
        AstGrid tight = new AstGrid(3, Space.LG, Space.XS);
        for (int i = 0; i < 6; i++) {
            tight.add(fillCell(AstMessages.getFmt("demo.layout.cell", i + 1)));
        }
        s.getContentColumn().add(tight, AstColumn.FILL_WIDTH);

        // 双列表单：4 字段两行铺开 + 动作行（提交触发整表校验回显）
        final AstForm form = new AstForm();
        form.setColumns(2);
        form.setLabelWidthAuto();
        AstInput name = new AstInput(AstMessages.get("demo.layout.f-name-ph"));
        name.setColumns(14);
        form.addField(AstMessages.get("demo.layout.f-name"), name, new AstForm.RequiredRule());
        AstInput email = new AstInput(AstMessages.get("demo.float-field.email"));
        email.setColumns(14);
        form.addField(AstMessages.get("demo.form.label-email"), email, new AstForm.EmailRule());
        form.addField(AstMessages.get("demo.layout.f-city"), new AstSelect(new String[]{AstMessages.get("demo.city.beijing"),
                AstMessages.get("demo.city.shanghai"), AstMessages.get("demo.city.guangzhou"),
                AstMessages.get("demo.city.shenzhen")}));
        AstInput phone = new AstInput(AstMessages.get("demo.layout.f-phone-ph"));
        phone.setColumns(14);
        form.addField(AstMessages.get("demo.layout.f-phone"), phone, new AstForm.PhoneRule());
        final JLabel echo = lbl(AstMessages.get("demo.layout.form-echo-init"));
        AstButton submit = new AstButton(AstMessages.get("demo.layout.submit"), AstButton.Type.PRIMARY, false);
        submit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                echo.setText(form.validateForm() ? AstMessages.get("demo.form.pass")
                        : AstMessages.getFmt("demo.form.fail", form.getErrors()));
            }
        });
        form.setActions(submit, new AstButton(AstMessages.get("demo.filter.reset")), echo);
        s.add(form);
        return s;
    }

    /**
     * 第③节：AstListPage 列表页实景——AstGrid 筛选 + AstRow 工具行 + AstTable
     * 3 列×25 行假数据 + AstPagination 经 {@link AstListPage#bind} 联动（翻页真实切片）。
     */
    private static JComponent layoutListPageSection() {
        AstSection s = new AstSection(AstMessages.get("demo.layout.s3-title"),
                AstMessages.get("demo.layout.s3-desc"));

        final AstTable table = new AstTable(new AstTable.Column[]{
                new AstTable.Column(AstMessages.get("demo.layout.col-order"), 300),
                new AstTable.Column(AstMessages.get("demo.layout.col-customer"), 300),
                new AstTable.Column(AstMessages.get("demo.layout.col-amount"), 240, AstTable.Align.RIGHT),
        });
        List<Object[]> allRows = new ArrayList<Object[]>();     // 25 行循环生成
        String[] customers = {AstMessages.get("demo.person.chen"), AstMessages.get("demo.person.lin"),
                AstMessages.get("demo.person.wang"), AstMessages.get("demo.person.zhao"), AstMessages.get("demo.person.li")};
        for (int i = 1; i <= 25; i++) {
            allRows.add(new Object[]{String.format("SO-2026-%04d", i),
                    customers[i % customers.length], i * 137 + 9});
        }

        // 筛选区：AstGrid(2)，操作行跨两列
        AstGrid filter = new AstGrid(2);
        AstRow kw = new AstRow(Space.SM);
        kw.add(lbl(AstMessages.get("demo.filter.keywords")));
        AstInput kwInput = new AstInput(AstMessages.get("demo.layout.kw-order"));
        kwInput.setColumns(16);
        kw.add(kwInput);
        filter.add(kw);
        AstRow range = new AstRow(Space.SM);
        range.add(lbl(AstMessages.get("demo.layout.amount-range")));
        range.add(new AstSelect(new String[]{AstMessages.get("demo.filter.all"), "0-1000", "1000-3000", AstMessages.get("demo.layout.gt3000")}));
        filter.add(range);
        AstRow ops = new AstRow(Space.SM);
        ops.add(new AstButton(AstMessages.get("demo.filter.search"), AstButton.Type.PRIMARY, false));
        ops.add(new AstButton(AstMessages.get("demo.filter.reset")));
        filter.add(ops, 2);

        // 工具行：主操作居左，hglue 弹簧(FILL 标记)把「刷新」推到行尾
        AstRow toolbarRow = new AstRow();
        toolbarRow.add(new AstButton(AstMessages.get("demo.layout.new-order"), AstButton.Type.PRIMARY, false));
        toolbarRow.add(new AstButton(AstMessages.get("demo.layout.batch-export")));
        toolbarRow.add(AstSpace.hglue(), AstRow.FILL);
        toolbarRow.add(new AstButton(AstMessages.get("demo.common.refresh")));

        AstPagination pager = new AstPagination(25, 10, 1);     // 25 ÷ 10/页 = 3 页
        AstListPage listPage = new AstListPage();
        listPage.setFilter(filter);
        listPage.setToolbar(toolbarRow);
        listPage.setTable(table);
        listPage.setPagination(pager);
        AstListPage.bind(table, pager, allRows, 10);            // 翻页回调真实切片灌表
        fixed(listPage, 860, 545);                              // 一页 10 行完整可见
        s.add(listPage);
        return s;
    }

    /** 第④节：AstSplit 主从分栏（可拖拽）+ AstContainer 三 setter（页头/侧栏/页脚尺寸可配）。 */
    private static JComponent layoutSplitContainerSection() {
        AstSection s = new AstSection(AstMessages.get("demo.layout.s4-title"),
                AstMessages.get("demo.layout.s4-desc"));

        // AstSplit：左主（组织多选）右从（详情面板）
        AstColumn master = new AstColumn(Space.SM);
        master.add(lbl(AstMessages.get("demo.layout.org")));
        String[] orgs = {AstMessages.get("demo.layout.org-platform"), AstMessages.get("demo.layout.org-biz"),
                AstMessages.get("demo.layout.org-infra"), AstMessages.get("demo.layout.org-qa")};
        for (int i = 0; i < orgs.length; i++) {
            AstCheckbox cb = new AstCheckbox(orgs[i]);
            if (i == 0) cb.setSelected(true);
            master.add(cb);
        }
        AstPanel detail = new AstPanel(true);
        detail.setLayout(new BorderLayout(0, ThemeManager.getCurrent().getSpaceSm()));
        detail.setPadding(Space.MD);
        AstColumn detailCol = new AstColumn(Space.SM);
        detailCol.add(lbl(AstMessages.get("demo.layout.selected-org")));
        detailCol.add(lbl(AstMessages.get("demo.layout.org-summary")));
        detailCol.add(lbl(AstMessages.get("demo.layout.org-owner")));
        detail.add(detailCol, BorderLayout.NORTH);
        AstSplit split = new AstSplit(master, detail);
        fixed(split, 860, 200);
        s.add(split);

        // AstSplit 竖向分栏 + 权重（批次④）：setOrientation(VERTICAL_SPLIT) 上下布局；
        // setResizeWeight(0.7)——容器尺寸增减时增量空间 70% 分给上栏（默认 0.5 对半，
        // 拖动位置仍可自由调整，权重只决定「额外空间」的分配倾向）
        AstColumn topPane = new AstColumn(Space.XS);
        topPane.add(lbl(AstMessages.get("demo.layout.top-pane")));
        topPane.add(lbl(AstMessages.get("demo.layout.resize-hint")));
        AstColumn bottomPane = new AstColumn(Space.XS);
        bottomPane.add(lbl(AstMessages.get("demo.layout.bottom-pane")));
        AstSplit vsplit = new AstSplit(topPane, bottomPane);
        vsplit.setOrientation(javax.swing.JSplitPane.VERTICAL_SPLIT);
        vsplit.setResizeWeight(0.7);
        fixed(vsplit, 860, 180);
        s.add(vsplit);

        // AstContainer：三 setter 把默认 64/220/48 调成 48/180/40（均高于下限 40/160/32）
        AstContainer c = new AstContainer(AstContainer.Direction.HORIZONTAL);
        c.setHeaderHeight(48);
        c.setAsideWidth(180);
        c.setFooterHeight(40);
        JLabel head = lbl(AstMessages.get("demo.layout.header-48"));
        head.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel aside = lbl(AstMessages.get("demo.layout.aside-180"));
        aside.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel main = lbl(AstMessages.get("demo.container.main"));
        main.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel foot = lbl(AstMessages.get("demo.layout.footer-40"));
        foot.setHorizontalAlignment(SwingConstants.CENTER);
        c.setHeader(head);
        c.setAside(aside);
        c.setMain(main);
        c.setFooter(foot);
        fixed(c, 860, 220);
        s.add(c);
        return s;
    }

    /** FILL 演示格：浅底居中文本（fillLight 底 / textRegular 字；主题切换随整页重建取新色）。 */
    private static JComponent fillCell(String text) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setOpaque(true);
        l.setBackground(ThemeManager.getCurrent().getFillLight());
        l.setForeground(ThemeManager.getCurrent().getTextRegular());
        l.setFont(ThemeManager.getCurrent().getFontSmall());
        return l;
    }

    /** 12 个月标签（复用 calendar.month.short：zh「1月」/ en「1M」）。 */
    private static List<String> monthLabels() {
        List<String> ms = new ArrayList<String>();
        for (int i = 1; i <= 12; i++) ms.add(AstMessages.getFmt("calendar.month.short", String.valueOf(i)));
        return ms;
    }

    /** K 线 12 日标签（demo.chart.day：zh「1日」/ en「Day 1」）。 */
    private static List<String> dayLabels() {
        List<String> ds = new ArrayList<String>();
        for (int i = 1; i <= 12; i++) ds.add(AstMessages.getFmt("demo.chart.day", i));
        return ds;
    }

    // ==================== 图表示例（CAT_CHART，暗色图表批 T3） ====================
    //
    // 15 个图表页自退役 AstChartDemo（git d582830）恢复改写：每图一页（用户裁定形态），
    // 样本数据逐字保留原 demo；V6/V7 能力随页回归——热力 / 日历热力页内置「对数色标」
    // AstSwitch 热切换（setColorScale），每个图表页内置「导出 PNG」按钮（ChartExportUtil）。
    // 图表组件本体零改动：色标 / 导出均为 demo 层调用既有公开 API。

    /** 图表主展示位尺寸（showcase 页面内容宽约 948，取 620×360 留边）。 */
    private static final int CHART_W = 620;
    private static final int CHART_H = 360;

    /**
     * 「导出 PNG」按钮（V7 能力回归，照抄退役 AstChartDemo 的导出实现，仅导出对象从整页
     * 收敛为当前图表）：JFileChooser 选目标文件（默认名 = 组件类名 + ".png"，用户取消静默返回），
     * {@link ChartExportUtil#writePNG} 以 scale = 2 高分辨率导出（背景 null = 当前主题 fillBlank）；
     * 成功 / 失败经 JOptionPane 回显。文件对话框只在点击时弹出——selfCheck 仅构建与离屏绘制，
     * 无头路径零弹窗。
     */
    private static AstButton exportPngButton(final String name, final JComponent chart) {
        AstButton b = new AstButton(AstMessages.get("demo.chart.export"));
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                JFileChooser chooser = new JFileChooser();
                chooser.setSelectedFile(new File(name + ".png"));
                if (chooser.showSaveDialog(chart) != JFileChooser.APPROVE_OPTION) return;   // 用户取消：静默
                try {
                    File out = ChartExportUtil.writePNG(chart, chooser.getSelectedFile(), 2, null);
                    JOptionPane.showMessageDialog(chart, AstMessages.getFmt("demo.chart.exported", out.getAbsolutePath()),
                            AstMessages.get("demo.chart.export-title"), JOptionPane.INFORMATION_MESSAGE);
                } catch (IOException ex) {
                    JOptionPane.showMessageDialog(chart, AstMessages.getFmt("demo.common.export-failed", String.valueOf(ex.getMessage())),
                            AstMessages.get("demo.chart.export-error-title"), JOptionPane.ERROR_MESSAGE);
                }
            }
        });
        return b;
    }

    /**
     * 图表页明暗主题对照分区：图表已全面 token 化，{@link ShowcaseSections#themeCompare} 直接适用。
     * unit = 同款图重建并缩至快照钳制（460×300）内的对照尺寸。
     */
    private static JComponent chartCompare(String cacheKey, final Supplier<JComponent> chartFactory,
                                           final int w, final int h) {
        return ShowcaseSections.themeCompare(cacheKey, new Supplier<JComponent>() {
            public JComponent get() {
                JComponent c = chartFactory.get();
                c.setPreferredSize(new Dimension(w, h));
                return c;
            }
        });
    }

    // ---- 19 个图表页（Entry 工厂；15 个暗色图表批样本数据与开关接线逐字恢复自退役
    //      AstChartDemo，4 个 MES 扩展批新写——SPC/帕累托/晶圆/甘特） ----

    private static JComponent demoBarChart() {
        final AstBarChart bar = newBarChart();
        bar.setTitle(AstMessages.get("demo.chart.bar.title"));
        bar.setAxisNames(AstMessages.get("demo.chart.bar.axis-x"), AstMessages.get("demo.chart.bar.axis-y"));   // 轴名称（AstChart 基类）
        // 选中/取消都触发 ItemEvent：统一读 isSelected() 应用，保证开/关双向生效（退役 demo 惯例）
        final AstSwitch stacked = new AstSwitch();
        stacked.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { bar.setStacked(stacked.isSelected()); }
        });
        // 「副轴」开关（通用双 Y 轴 V2）：开 = 「达成率」系列 setSeriesAxis(s, 1) 登记右副轴
        // + setSecondaryAxisName——金额（元）与百分比量纲分离，不互相压扁量程；
        // 默认关：系列隐藏 + 主轴登记，既有单轴观感零回归
        final Series rateSeries = new Series(AstMessages.get("demo.chart.bar.rate"), 96.2d, 104.8d, 88.5d);
        rateSeries.setVisible(false);
        final AstSwitch dualAxis = new AstSwitch();
        dualAxis.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                ChartData d = bar.getChartData();
                if (dualAxis.isSelected()) {
                    if (!d.getSeries().contains(rateSeries)) d.addSeries(rateSeries);
                    bar.setSeriesAxis(rateSeries, 1);
                    bar.setSecondaryAxisName(AstMessages.get("demo.chart.bar.rate"));
                } else {
                    bar.setSeriesAxis(rateSeries, 0);
                    bar.setSecondaryAxisName(null);
                    d.removeSeries(rateSeries);
                }
            }
        });
        // 「横排」开关（批次④）：setHorizontal(true) 转横向条形图——类目轴换到纵轴，
        // 类别名长 / 类目多时更易读；关 = 回竖向柱状
        final AstSwitch horizontal = new AstSwitch();
        horizontal.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { bar.setHorizontal(horizontal.isSelected()); }
        });
        // 「自定义配色」开关（批次④）：setPalette(Color...) 组件级色板覆写（V6 唯一入口，
        // 槽位 = 系列绝对序，超槽循环取模；主题切换后覆写仍生效），关 = clearPalette() 回主题默认表
        final AstSwitch palette = new AstSwitch();
        palette.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (palette.isSelected()) {
                    bar.setPalette(new Color(0x00A6A6), new Color(0xE6A23C));   // 青 / 琥珀 MES 双系列
                } else {
                    bar.clearPalette();
                }
            }
        });
        // 「参考线」开关（批次④；审查 R2 改可增删单开关）：addReferenceLine 四参重载——
        // 目标线（实线）/ 阈值线（dashed 虚线），标签随值画在轴侧；移除走
        // clearReferenceLines()（清除全部——成对添加成对清除）
        final AstButton refLines = new AstButton(AstMessages.get("demo.chart.add-refline"));
        refLines.addActionListener(new java.awt.event.ActionListener() {
            boolean added = false;
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!added) {
                    bar.addReferenceLine(20d, AstMessages.get("demo.chart.refline-target"), new Color(0x67C23A), false);
                    bar.addReferenceLine(28d, AstMessages.get("demo.chart.refline-threshold"), new Color(0xF56C6C), true);
                    added = true;
                    refLines.setText(AstMessages.get("demo.chart.clear-refline"));
                } else {
                    bar.clearReferenceLines();
                    added = false;
                    refLines.setText(AstMessages.get("demo.chart.add-refline"));
                }
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.bar.section")));
        p.add(row(null, fixed(bar, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstBarChart", bar),
                lbl(AstMessages.get("demo.chart.stacked")), stacked, lbl(AstMessages.get("demo.chart.secondary-axis")), dualAxis, lbl(AstMessages.get("demo.chart.bar.secondary-hint"))));
        p.add(row(AstMessages.get("demo.common.props"), lbl(AstMessages.get("demo.chart.horizontal")), horizontal, lbl(AstMessages.get("demo.chart.custom-palette")), palette,
                refLines, lbl(AstMessages.get("demo.chart.refline-hint"))));
        p.add(chartCompare("AstBarChart", new Supplier<JComponent>() {
            public JComponent get() { return newBarChart(); }
        }, 440, 260));
        return p;
    }

    /** 折线图「实时」演示的存活定时器：主题切换整页重建会重新进 demo 页，先停旧实例防累积。 */
    private static javax.swing.Timer lineRealtimeTimer;

    /** 停掉折线图「实时」演示定时器（开关关闭 / 页面重建时调用；null 安全）。 */
    private static void stopLineRealtimeTimer() {
        if (lineRealtimeTimer != null) {
            lineRealtimeTimer.stop();
            lineRealtimeTimer = null;
        }
    }

    /** 走马灯「自动轮播」演示的存活实例（审查 R1）：autoplay 开启时组件内部循环 Timer 由
     *  共享 TimerQueue 强引用，整页重建若不停表则旧实例累积且不可 GC（lineRealtimeTimer 同款）。 */
    private static AstCarousel autoplayCarousel;

    /** 停掉走马灯自动轮播（页面重建时调用；null 安全，setAutoplay(false) 幂等）。 */
    private static void stopCarouselAutoplay() {
        if (autoplayCarousel != null) {
            autoplayCarousel.setAutoplay(false);
            autoplayCarousel = null;
        }
    }

    private static JComponent demoLineChart() {
        stopLineRealtimeTimer();   // 页面重建（主题切换等）进入：上一实例的实时定时器必须停
        final AstLineChart line = newLineChart();
        line.setTitle(AstMessages.get("demo.chart.line.title"));
        line.setAxisNames(AstMessages.get("demo.chart.bar.axis-x"), AstMessages.get("demo.chart.line.axis-y"));   // 轴名称（AstChart 基类）
        final AstSwitch smooth = new AstSwitch();
        smooth.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { line.setSmooth(smooth.isSelected()); }
        });
        final AstSwitch area = new AstSwitch();
        area.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { line.setArea(area.isSelected()); }
        });
        // 「副轴」开关（通用双 Y 轴 V2）：开 = 「不良率」系列登记右副轴 + 副轴名称——
        // 销量（吨）与百分比量纲分离；默认关：系列隐藏，既有单轴观感零回归
        final Series rateSeries = new Series(AstMessages.get("demo.chart.line.defect-rate"),
                2.4d, 2.1d, 2.8d, 2.2d, 1.9d, 2.6d, 2.3d, 2.0d, 2.5d, 2.2d, 1.8d, 2.1d);
        rateSeries.setVisible(false);
        final AstSwitch dualAxis = new AstSwitch();
        dualAxis.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                ChartData d = line.getChartData();
                if (dualAxis.isSelected()) {
                    if (!d.getSeries().contains(rateSeries)) d.addSeries(rateSeries);
                    line.setSeriesAxis(rateSeries, 1);
                    line.setSecondaryAxisName(AstMessages.get("demo.chart.line.defect-rate"));
                } else {
                    line.setSeriesAxis(rateSeries, 0);
                    line.setSecondaryAxisName(null);
                    d.removeSeries(rateSeries);
                }
            }
        });
        // 「实时」开关（ChartData 滑动窗口）：开 = setWindowSize(40) 后 100ms 定时
        // append(时间戳, 值)，窗口满后最早采样滑出、曲线平滑左移；关 = 停定时器
        final AstSwitch realtime = new AstSwitch();
        realtime.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                stopLineRealtimeTimer();
                if (!realtime.isSelected()) return;
                final ChartData d = line.getChartData();
                d.setWindowSize(40);
                // append 的 values 长度必须等于系列数（含副轴开关追加的不良率）——逐系列生成
                lineRealtimeTimer = new javax.swing.Timer(100, new java.awt.event.ActionListener() {
                    private int seq;
                    public void actionPerformed(java.awt.event.ActionEvent ev) {
                        double[] vals = new double[d.getSeriesCount()];
                        for (int i = 0; i < vals.length; i++) {   // 各系列相位错开的模拟产线节拍
                            vals[i] = 70d + 40d * Math.abs(Math.sin((seq + i * 3) / 5.0));
                        }
                        seq++;
                        d.append(new java.text.SimpleDateFormat("HH:mm:ss")
                                .format(new java.util.Date()), vals);
                    }
                });
                lineRealtimeTimer.start();
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.line.section")));
        p.add(row(null, fixed(line, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstLineChart", line), lbl(AstMessages.get("demo.chart.smooth")), smooth,
                lbl(AstMessages.get("demo.chart.area")), area, lbl(AstMessages.get("demo.chart.secondary-axis")), dualAxis, lbl(AstMessages.get("demo.chart.realtime")), realtime,
                lbl(AstMessages.get("demo.chart.realtime-hint"))));
        p.add(chartCompare("AstLineChart", new Supplier<JComponent>() {
            public JComponent get() { return newLineChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoPieChart() {
        final AstPieChart pie = newPieChart();
        pie.setTitle(AstMessages.get("demo.chart.pie.title"));
        pie.setLabelEnabled(true);          // V3：引导线标签
        pie.setLabelLineLength(14);
        final AstSwitch donut = new AstSwitch();
        donut.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { pie.setDonut(donut.isSelected()); }
        });
        // 图例竖排：标签过长或图例项多时逐项下行更易读（退役 demo 用户需求）
        final AstSwitch vLegend = new AstSwitch();
        vLegend.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { pie.setLegendVertical(vLegend.isSelected()); }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.pie.section")));
        p.add(row(null, fixed(pie, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstPieChart", pie),
                lbl(AstMessages.get("demo.chart.donut")), donut, lbl(AstMessages.get("demo.chart.v-legend")), vLegend));
        p.add(chartCompare("AstPieChart", new Supplier<JComponent>() {
            public JComponent get() { return newPieChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoScatterChart() {
        final AstScatterChart scatter = newScatterChart();
        scatter.setTitle(AstMessages.get("demo.chart.scatter.title"));
        scatter.setAxisNames(AstMessages.get("demo.chart.scatter.axis-x"), AstMessages.get("demo.chart.scatter.axis-y"));   // 轴名称（AstChart 基类）
        // 框选刷选开关（V5）：AstSwitch 接 setBrushEnabled，BrushListener 回调回显命中数
        final JLabel brushInfo = lbl(AstMessages.get("demo.chart.brush-off"));
        final AstSwitch brush = new AstSwitch();
        brush.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                scatter.setBrushEnabled(brush.isSelected());
                brushInfo.setText(brush.isSelected() ? AstMessages.get("demo.chart.brush-on") : AstMessages.get("demo.chart.brush-off"));
            }
        });
        scatter.addBrushListener(new AstChart.BrushListener() {
            public void brushSelected(List<Integer> indices, List<double[]> points) {
                brushInfo.setText(AstMessages.getFmt("demo.chart.brush-selected", indices.size()));
            }
            public void brushCleared() { brushInfo.setText(AstMessages.get("demo.chart.brush-cleared")); }
        });
        // 「副轴」开关（散点双 Y 轴 V2+）：散点走 XYSeries，登记用 AstScatterChart 自有的
        // setSeriesAxis(XYSeries, 1)（基类 Series 版不适用），副轴名称仍走基类——
        // 销量（件）与转化率（%）量纲分离；默认关：系列隐藏，既有观感零回归
        final XYSeries rateSeries = new XYSeries(AstMessages.get("demo.chart.conversion"),
                new double[]{10, 4.2}, new double[]{20, 5.1},
                new double[]{15, 4.6}, new double[]{30, 5.8}, new double[]{6, 3.2});
        rateSeries.setVisible(false);
        final AstSwitch dualAxis = new AstSwitch();
        dualAxis.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                XYChartData d = scatter.getXYData();
                if (dualAxis.isSelected()) {
                    if (!d.getXYSeries().contains(rateSeries)) d.addXYSeries(rateSeries);
                    scatter.setSeriesAxis(rateSeries, 1);
                    scatter.setSecondaryAxisName(AstMessages.get("demo.chart.conversion"));
                } else {
                    scatter.setSeriesAxis(rateSeries, 0);
                    scatter.setSecondaryAxisName(null);
                    d.removeXYSeries(rateSeries);
                }
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.scatter.section")));
        p.add(row(null, fixed(scatter, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstScatterChart", scatter), lbl(AstMessages.get("demo.chart.brush")), brush,
                lbl(AstMessages.get("demo.chart.secondary-axis")), dualAxis, brushInfo));
        p.add(chartCompare("AstScatterChart", new Supplier<JComponent>() {
            public JComponent get() { return newScatterChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoRadarChart() {
        final AstRadarChart radar = newRadarChart();
        radar.setTitle(AstMessages.get("demo.chart.radar.title"));
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.radar.section")));
        p.add(row(null, fixed(radar, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstRadarChart", radar)));
        p.add(chartCompare("AstRadarChart", new Supplier<JComponent>() {
            public JComponent get() { return newRadarChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoBoxPlotChart() {
        final AstBoxPlotChart box = newBoxPlotChart();
        box.setTitle(AstMessages.get("demo.chart.box.title"));
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.box.section")));
        p.add(row(null, fixed(box, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstBoxPlotChart", box)));
        p.add(chartCompare("AstBoxPlotChart", new Supplier<JComponent>() {
            public JComponent get() { return newBoxPlotChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoCandlestickChart() {
        final AstCandlestickChart candle = newCandlestickChart();
        candle.setTitle(AstMessages.get("demo.chart.candle.title"));
        // 涨跌配色切换：INTERNATIONAL（绿涨红跌）/ CHINA（红涨绿跌），统一读 isSelected() 双向生效
        final AstSwitch intl = new AstSwitch();
        intl.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                candle.setColorMode(intl.isSelected() ? ColorMode.INTERNATIONAL : ColorMode.CHINA);
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.candle.section")));
        p.add(row(null, fixed(candle, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstCandlestickChart", candle), lbl(AstMessages.get("demo.chart.intl")), intl));
        p.add(chartCompare("AstCandlestickChart", new Supplier<JComponent>() {
            public JComponent get() { return newCandlestickChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoWaterfallChart() {
        final AstWaterfallChart waterfall = newWaterfallChart();
        waterfall.setTitle(AstMessages.get("demo.chart.waterfall.title"));
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.waterfall.section")));
        p.add(row(null, fixed(waterfall, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstWaterfallChart", waterfall)));
        p.add(chartCompare("AstWaterfallChart", new Supplier<JComponent>() {
            public JComponent get() { return newWaterfallChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoFunnel() {
        final AstFunnel funnel = newFunnel();
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.funnel.section")));
        p.add(row(null, fixed(funnel, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstFunnel", funnel)));
        p.add(chartCompare("AstFunnel", new Supplier<JComponent>() {
            public JComponent get() { return newFunnel(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoBulletChart() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.bulletchart.section")));
        final AstBulletChart chart = new AstBulletChart(
                new AstBulletChart.BulletRow("OEE", 82.5, 85, 0, 100, 60, 80),
                new AstBulletChart.BulletRow("FPY 直通率", 93.2, 95, 0, 100, 85, 92),
                new AstBulletChart.BulletRow("产出（件）", 1240, 1500, 0, 2000, 800, 1400),
                new AstBulletChart.BulletRow("能耗（kWh）", 4200, 3800, 0, 6000, 4500, 5200));
        p.add(row(null, fixed(chart, chart.getPreferredSize().width, chart.getPreferredSize().height)));
        p.add(row(null, lbl(AstMessages.get("demo.bulletchart.hint"))));
        return p;
    }

    private static JComponent demoGauge() {
        final AstGauge gauge = newGauge();
        // 「拖动设定」滑块（批次④）：setValue 驱动指针动画（animSlow 缓动，值域越界自动钳制）；
        // AstSlider 联动 + 回显当前值——拖动跨 60/85 阈值可见分段变色
        final AstSlider gaugeSlider = new AstSlider(0, 100, 72);
        final JLabel gaugeEcho = lbl(AstMessages.get("demo.chart.gauge.load-init"));
        gaugeSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent e) {
                int v = gaugeSlider.getValue();
                gauge.setValue(v);
                gaugeEcho.setText(AstMessages.getFmt("demo.chart.gauge.load", v));
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.gauge.section")));
        p.add(row(null, fixed(gauge, 300, 240)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstGauge", gauge),
                fixed(gaugeSlider, 200, 36), gaugeEcho, lbl(AstMessages.get("demo.chart.gauge.hint"))));
        p.add(chartCompare("AstGauge", new Supplier<JComponent>() {
            public JComponent get() { return newGauge(); }
        }, 240, 200));
        return p;
    }

    private static JComponent demoHeatmap() {
        final AstHeatmap heat = newHeatmap();
        // 「对数色标」开关（V6 能力回归）：AstSwitch 热切换 ColorScale——开 = LogColorScale
        // （色端点与 blueGreenRed 同款，右偏数据低值区获更多色阶分辨率），关 = 线性预设
        final AstSwitch logScale = new AstSwitch();
        logScale.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                heat.setColorScale(logScale.isSelected()
                        ? new LogColorScale(new Color(0x409EFF), new Color(0xF56C6C))
                        : LinearColorScale.blueGreenRed());
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.heatmap.section")));
        p.add(row(null, fixed(heat, CHART_W, 240)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstHeatmap", heat), lbl(AstMessages.get("demo.chart.log-scale")), logScale));
        p.add(chartCompare("AstHeatmap", new Supplier<JComponent>() {
            public JComponent get() { return newHeatmap(); }
        }, 440, 200));
        return p;
    }

    private static JComponent demoCalendarHeatmap() {
        final AstCalendarHeatmap cal = newCalendarHeatmap();
        // 「对数色标」开关（V6 能力回归，T3 补齐——退役 demo 日历页无开关，按任务口径与热力页对齐）
        final AstSwitch logScale = new AstSwitch();
        logScale.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                cal.setColorScale(logScale.isSelected()
                        ? new LogColorScale(new Color(0x409EFF), new Color(0xF56C6C))
                        : LinearColorScale.blueGreenRed());
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.calendar-heatmap.section")));
        p.add(row(null, fixed(cal, CHART_W, 140)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstCalendarHeatmap", cal), lbl(AstMessages.get("demo.chart.log-scale")), logScale));
        p.add(chartCompare("AstCalendarHeatmap", new Supplier<JComponent>() {
            public JComponent get() { return newCalendarHeatmap(); }
        }, 440, 120));
        return p;
    }

    private static JComponent demoSankey() {
        final AstSankey sankey = newSankey();
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.sankey.section")));
        p.add(row(null, fixed(sankey, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstSankey", sankey)));
        p.add(chartCompare("AstSankey", new Supplier<JComponent>() {
            public JComponent get() { return newSankey(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoTreemap() {
        final AstTreemap treemap = newTreemap();
        JLabel hint = lbl(AstMessages.get("demo.chart.treemap.hint"));
        AstButton up = new AstButton(AstMessages.get("demo.chart.up"));
        up.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) { treemap.drillUp(); }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.treemap.section")));
        p.add(row(null, fixed(treemap, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstTreemap", treemap), up, hint));
        p.add(chartCompare("AstTreemap", new Supplier<JComponent>() {
            public JComponent get() { return newTreemap(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoSparkline() {
        final AstSparkline line = new AstSparkline(5, 8, 6, 11, 9, 14, 12, 17);
        line.setPreferredSize(new Dimension(240, 64));
        final AstSparkline bars = new AstSparkline(3, 5, 4, 8, 7, 10, 12, 11);
        bars.setType(AstSparkline.SparklineType.BAR);
        bars.setPreferredSize(new Dimension(240, 64));
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.sparkline.section")));
        p.add(row(null, line, bars));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstSparkline", line),
                lbl(AstMessages.get("demo.chart.sparkline.hint"))));
        p.add(chartCompare("AstSparkline", new Supplier<JComponent>() {
            public JComponent get() {
                AstSparkline s = new AstSparkline(5, 8, 6, 11, 9, 14, 12, 17);
                s.setPreferredSize(new Dimension(240, 64));
                return s;
            }
        }, 240, 64));
        return p;
    }

    // ---- MES 图表扩展批（SPC 控制图 / 帕累托 / 晶圆图 / 甘特；开关接线沿用退役 demo 惯例） ----

    private static JComponent demoControlChart() {
        final AstControlChart cc = newControlChart();
        final JLabel info = lbl(" ");
        // 「MR 副图」开关（I-MR 联图）：开 = 主图下方追加移动极差副图（MR 柱 + MR UCL 虚线）
        final AstSwitch mr = new AstSwitch();
        mr.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { cc.setShowMr(mr.isSelected()); }
        });
        // 判异规则组合（Nelson 1-4 任选非空子集，默认全四）：全四 / 仅 R1（单点越 3σ）
        final AstSegmented rules = new AstSegmented();
        rules.addItem(AstMessages.get("demo.chart.control.nelson-all"));
        rules.addItem(AstMessages.get("demo.chart.control.r1-only"));
        rules.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int index) {
                cc.setViolationRules(index == 1
                        ? java.util.EnumSet.of(SpcRule.R1)
                        : java.util.EnumSet.allOf(SpcRule.class));
                refreshControlInfo(cc, info);
            }
        });
        rules.setSelectedIndex(0);
        // 「自定义规则」按钮：登记/注销「连续 3 点递增」自定义判异（与 Nelson 并行判定——
        // 违规并集标红，hover 归因显示规则 id），登记即重算
        final String runUpId = AstMessages.get("demo.chart.control.custom-id");
        final AstButton customBtn = new AstButton(AstMessages.get("demo.chart.control.custom-btn"));
        customBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                if (cc.getCustomRuleIds().contains(runUpId)) {
                    cc.removeCustomRule(runUpId);
                } else {
                    cc.addCustomRule(new AstControlChart.CustomRule() {
                        public String id() { return runUpId; }
                        public List<Integer> violations(double[] v, double cl, double sigma) {
                            List<Integer> hits = new ArrayList<Integer>();
                            for (int i = 2; i < v.length; i++) {
                                if (v[i] > v[i - 1] && v[i - 1] > v[i - 2]) hits.add(i);
                            }
                            return hits;
                        }
                    });
                }
                refreshControlInfo(cc, info);
            }
        });
        refreshControlInfo(cc, info);
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.control.section")));
        p.add(row(null, fixed(cc, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstControlChart", cc),
                lbl(AstMessages.get("demo.chart.control.mr")), mr, lbl(AstMessages.get("demo.chart.control.rules")), rules, customBtn));
        p.add(row(null, info));
        p.add(chartCompare("AstControlChart", new Supplier<JComponent>() {
            public JComponent get() { return newControlChart(); }
        }, 440, 260));
        return p;
    }

    /** 控制图页信息行刷新：判异点数（启用规则 ∪ 自定义规则并集）+ Cp/Cpk 能力摘要。 */
    private static void refreshControlInfo(AstControlChart cc, JLabel info) {
        String cap = cc.getCapabilitySummary();
        info.setText(AstMessages.getFmt("demo.chart.control.info", cc.getViolations().size(),
                cap.isEmpty() ? "" : AstMessages.getFmt("demo.chart.control.cap", cap)));
    }

    private static JComponent demoParetoChart() {
        final AstParetoChart pareto = newParetoChart();
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.pareto.section")));
        p.add(row(null, fixed(pareto, CHART_W, CHART_H)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstParetoChart", pareto),
                lbl(AstMessages.get("demo.chart.pareto.hint"))));
        p.add(chartCompare("AstParetoChart", new Supplier<JComponent>() {
            public JComponent get() { return newParetoChart(); }
        }, 440, 260));
        return p;
    }

    /** 晶圆图对照单元：注册 MES 中文类别 + 平边缺口 + 当前批数据（页面与明暗对照共用）。 */
    private static AstWaferMap newWaferComponent() {
        AstWaferMap w = new AstWaferMap();
        // setCategory 的色参须非 null（业务覆盖色）——取 categoryColor 读出的默认 token
        // 派生墨回注，仅换中文标签、配色与默认逐值一致（构建时解析，主题切换随整页重建）
        w.setCategory(1, AstMessages.get("demo.chart.wafer.good"), w.categoryColor(1));
        w.setCategory(2, AstMessages.get("demo.chart.wafer.defect"), w.categoryColor(2));
        w.setCategory(3, AstMessages.get("demo.chart.wafer.edge"), w.categoryColor(3));
        w.setNotch(AstWaferMap.NotchType.FLAT, AstWaferMap.Orientation.S);
        w.setWaferData(newWaferCodes(0));
        return w;
    }

    private static JComponent demoWaferMap() {
        final AstWaferMap wafer = newWaferComponent();
        // 「比对模式」开关（V2 比对）：设基线后逐 die 差分——异码全彩红框、同码降饱和；
        // 悬停气泡追加「基线: X」行
        final WaferMapData baseline = newWaferCodes(5);   // 基线批：缺陷散布错位几格
        final AstSwitch compare = new AstSwitch();
        compare.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (compare.isSelected()) wafer.setCompareAgainst(baseline);
                else wafer.clearCompareAgainst();
            }
        });
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.wafer.section")));
        p.add(row(null, fixed(wafer, 340, 320)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstWaferMap", wafer),
                lbl(AstMessages.get("demo.chart.wafer.compare")), compare, lbl(AstMessages.get("demo.chart.wafer.hint"))));
        p.add(chartCompare("AstWaferMap", new Supplier<JComponent>() {
            public JComponent get() { return newWaferComponent(); }
        }, 320, 300));
        return p;
    }

    private static JComponent demoGantt() {
        final AstGantt gantt = newGantt();
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.chart.gantt.section")));
        p.add(row(null, fixed(gantt, CHART_W, 300)));
        p.add(row(AstMessages.get("demo.common.ops"), exportPngButton("AstGantt", gantt),
                lbl(AstMessages.get("demo.chart.gantt.hint"))));
        p.add(chartCompare("AstGantt", new Supplier<JComponent>() {
            public JComponent get() { return newGantt(); }
        }, 440, 240));
        return p;
    }

    // ---- 图表数据工厂（样本数据逐字保留自退役 AstChartDemo buildX；页面与明暗对照共用） ----

    private static AstBarChart newBarChart() {
        ChartData d = new ChartData(Arrays.asList(AstMessages.get("demo.chart.sample-one"),
                AstMessages.get("demo.chart.sample-two"), AstMessages.get("demo.chart.sample-three")));
        d.addSeries(new Series("A", 10d, 30d, 20d));
        d.addSeries(new Series("B", 15d, 10d, 25d));
        return new AstBarChart(d);
    }

    /** 3 系列 × 12 月销量对比（退役 demo multiLinePage 样本）。 */
    private static AstLineChart newLineChart() {
        ChartData d = new ChartData(monthLabels());
        d.addSeries(new Series(AstMessages.get("demo.city.beijing"), 82d, 78d, 90d, 86d, 95d, 102d,
                118d, 112d, 96d, 88d, 92d, 108d));
        d.addSeries(new Series(AstMessages.get("demo.city.shanghai"), 70d, 74d, 68d, 82d, 88d, 94d,
                105d, 99d, 108d, 96d, 84d, 90d));
        d.addSeries(new Series(AstMessages.get("demo.city.guangzhou"), 55d, 60d, 64d, 58d, 72d, 80d,
                86d, 92d, 84d, 76d, 68d, 74d));
        return new AstLineChart(d);
    }

    private static AstPieChart newPieChart() {
        ChartData d = new ChartData(Arrays.asList(AstMessages.get("demo.chart.cat-a"),
                AstMessages.get("demo.chart.cat-b"), AstMessages.get("demo.chart.cat-c")));
        d.addSeries(new Series("V", 40d, 30d, 30d));
        return new AstPieChart(d);
    }

    private static AstRadarChart newRadarChart() {
        ChartData d = new ChartData(Arrays.asList(AstMessages.get("demo.common.product"),
                AstMessages.get("demo.chart.radar.price"), AstMessages.get("demo.chart.radar.service"),
                AstMessages.get("demo.chart.radar.speed")));
        d.addSeries(new Series("A", 90d, 75d, 85d, 80d));
        d.addSeries(new Series("B", 78d, 88d, 70d, 92d));
        AstRadarChart c = new AstRadarChart(d);
        c.setMax(100);
        return c;
    }

    private static AstScatterChart newScatterChart() {
        XYChartData d = new XYChartData();
        d.addXYSeries(new XYSeries("A",
                new double[]{10, 20}, new double[]{25, 40}, new double[]{40, 15}));
        d.addXYSeries(new XYSeries("B",
                new double[]{15, 30, 6}, new double[]{35, 10, 3}, new double[]{28, 18, 8}));
        AstScatterChart c = new AstScatterChart(d);
        c.setBubbleEnabled(true);
        return c;
    }

    private static AstGauge newGauge() {
        AstGauge g = new AstGauge(72, 0, 100);
        g.setLabel(AstMessages.get("demo.chart.gauge.label"));
        return g;
    }

    private static AstFunnel newFunnel() {
        ChartData d = new ChartData(Arrays.asList(AstMessages.get("demo.chart.visit"),
                AstMessages.get("demo.chart.consult"), AstMessages.get("demo.chart.deal")));
        d.addSeries(new Series(AstMessages.get("demo.chart.conversion-series"), 100d, 60d, 30d));
        return new AstFunnel(d);
    }

    /** 12 根构造烛（阴阳混合），开 dataZoom 展示缩放滑块（退役 demo 样本）。 */
    private static AstCandlestickChart newCandlestickChart() {
        CandleData d = new CandleData(dayLabels());
        d.addAll(Arrays.asList(
                new Candle(100, 104, 98, 103),
                new Candle(103, 105, 101, 102),
                new Candle(102, 106, 100, 105),
                new Candle(105, 107, 103, 104),
                new Candle(104, 110, 103, 109),
                new Candle(109, 112, 107, 111),
                new Candle(111, 113, 106, 107),
                new Candle(107, 108, 102, 103),
                new Candle(103, 109, 102, 108),
                new Candle(108, 114, 107, 113),
                new Candle(113, 115, 110, 111),
                new Candle(111, 117, 110, 116)));
        AstCandlestickChart c = new AstCandlestickChart(d);
        c.setZoomEnabled(true);
        return c;
    }

    /** 月度收支增量样本（正负混合）：120+80−40+60 = 220，末项标记合计柱。 */
    private static AstWaterfallChart newWaterfallChart() {
        ChartData d = new ChartData(Arrays.asList(AstMessages.get("demo.chart.salary"),
                AstMessages.get("demo.chart.side-job"), AstMessages.get("demo.chart.rent"),
                AstMessages.get("demo.chart.daily"), AstMessages.get("demo.chart.balance")));
        d.addSeries(new Series(AstMessages.get("demo.chart.cashflow"), 120d, 80d, -40d, 60d, 220d));
        AstWaterfallChart c = new AstWaterfallChart(d);
        c.setTotalItem(4);
        return c;
    }

    /** 3 类目五数 + 各 1-2 异常点（异常点在须线之外，验证空心圆绘制）。 */
    private static AstBoxPlotChart newBoxPlotChart() {
        BoxPlotData d = new BoxPlotData();
        d.add(AstMessages.get("demo.chart.group-a"), 60, 70, 78, 85, 95);
        d.addOutlier(AstMessages.get("demo.chart.group-a"), 52);
        d.addOutlier(AstMessages.get("demo.chart.group-a"), 102);
        d.add(AstMessages.get("demo.chart.group-b"), 55, 65, 72, 80, 88);
        d.addOutlier(AstMessages.get("demo.chart.group-b"), 45);
        d.add(AstMessages.get("demo.chart.group-c"), 62, 71, 76, 83, 92);
        d.addOutlier(AstMessages.get("demo.chart.group-c"), 99);
        return new AstBoxPlotChart(d);
    }

    private static AstHeatmap newHeatmap() {
        HeatmapData d = new HeatmapData(
                Arrays.asList(AstMessages.get("demo.chart.sample-one"),
                        AstMessages.get("demo.chart.sample-two"), AstMessages.get("demo.chart.sample-three")),
                Arrays.asList("A", "B", "C", "D"),
                new double[][]{{5d, 12d, 8d, 3d}, {9d, Double.NaN, 14d, 6d}, {2d, 7d, 11d, 16d}});
        return new AstHeatmap(d, LinearColorScale.blueGreenRed());
    }

    /** 近 8 周日值（周末低值）样本。 */
    private static AstCalendarHeatmap newCalendarHeatmap() {
        CalendarHeatmapData d = new CalendarHeatmapData();
        LocalDate today = LocalDate.now();
        for (int i = 55; i >= 0; i--) {   // 近 8 周
            LocalDate day = today.minusDays(i);
            d.put(day, day.getDayOfWeek().getValue() >= 6 ? 0.5d : 2d + (i % 7) * 1.8d);
        }
        return new AstCalendarHeatmap(d, LinearColorScale.blueGreenRed());
    }

    /** 两层树样本：根 → 华东{3 叶}/华北{2 叶}/华南 叶——点击分组矩形可下钻。 */
    private static AstTreemap newTreemap() {
        TreemapNode tree = TreemapNode.group(AstMessages.get("demo.chart.all-channels"), Arrays.asList(
                TreemapNode.group(AstMessages.get("demo.chart.east-cn"), Arrays.asList(
                        TreemapNode.leaf(AstMessages.get("demo.city.shanghai"), 60), TreemapNode.leaf(AstMessages.get("demo.chart.suzhou"), 25),
                        TreemapNode.leaf(AstMessages.get("demo.region.hangzhou"), 18))),
                TreemapNode.group(AstMessages.get("demo.chart.north-cn"), Arrays.asList(
                        TreemapNode.leaf(AstMessages.get("demo.city.beijing"), 45), TreemapNode.leaf(AstMessages.get("demo.chart.tianjin"), 20))),
                TreemapNode.leaf(AstMessages.get("demo.chart.south-cn"), 30)));
        return new AstTreemap(tree);
    }

    /** 能量流三列样本：源 2（火电/水电）→ 中 1（电网）→ 目标 2（工业/民用）。 */
    private static AstSankey newSankey() {
        SankeyData d = new SankeyData();
        d.addNode(AstMessages.get("demo.chart.thermal"));
        d.addNode(AstMessages.get("demo.chart.hydro"));
        d.addNode(AstMessages.get("demo.chart.grid"));
        d.addNode(AstMessages.get("demo.chart.industry"));
        d.addNode(AstMessages.get("demo.chart.residential"));
        d.addLink(AstMessages.get("demo.chart.thermal"), AstMessages.get("demo.chart.grid"), 60);
        d.addLink(AstMessages.get("demo.chart.hydro"), AstMessages.get("demo.chart.grid"), 40);
        d.addLink(AstMessages.get("demo.chart.grid"), AstMessages.get("demo.chart.industry"), 55);
        d.addLink(AstMessages.get("demo.chart.grid"), AstMessages.get("demo.chart.residential"), 45);
        return new AstSankey(d);
    }

    // ---- MES 图表扩展批数据工厂（页面与明暗对照共用；样本均为车间语义） ----

    /**
     * SPC 控制图样本：OP40 孔径 24 件抽检（mm）——第 5-8 点爬升触发 Nelson R3（6 点单调
     * 之前先被自定义「连续 3 点递增」捕获）、第 21 点 12.90 越出 UCL 触发 R1，
     * 规格限 12.60-12.80 供 Cp/Cpk 角标。
     */
    private static AstControlChart newControlChart() {
        AstControlChart c = new AstControlChart();
        c.setTitle(AstMessages.get("demo.chart.control.title"));
        // X 轴名称在 I-MR 联图下定位 V1 未适配（组件 javadoc 口径），联图页不设
        c.setAxisNames(null, AstMessages.get("demo.chart.control.axis-y"));
        c.setSamples(new double[]{
                12.70, 12.72, 12.69, 12.71, 12.73, 12.74, 12.76, 12.78, 12.80, 12.77,
                12.75, 12.72, 12.71, 12.70, 12.68, 12.69, 12.71, 12.73, 12.74, 12.72,
                12.90, 12.71, 12.70, 12.69});
        c.setSpecLimits(12.80, 12.60);
        return c;
    }

    /** 帕累托样本：一周不良品按类目件数（组件内稳定降序 + 累积 % 自算）。 */
    private static AstParetoChart newParetoChart() {
        AstParetoChart c = new AstParetoChart();
        c.setTitle(AstMessages.get("demo.chart.pareto.title"));
        c.setParetoData(
                new String[]{AstMessages.get("demo.chart.scratch"), AstMessages.get("demo.chart.oot"),
                        AstMessages.get("demo.chart.burr"), AstMessages.get("demo.chart.stain"),
                        AstMessages.get("demo.chart.misassembly"), AstMessages.get("demo.chart.cold-solder"),
                        AstMessages.get("demo.chart.others")},
                new double[]{86, 54, 31, 18, 12, 8, 5});
        return c;
    }

    /**
     * 晶圆 die 码矩阵（20×14，确定性伪随机缺陷散布）：die 中心出圆 = NONE 不画、
     * 边缘环 = 3、缺陷 = 2、其余良品 = 1；defectShift 错位散布——基线批与当前批
     * 各传不同值即可得到「几格差异」的比对样本。
     */
    private static WaferMapData newWaferCodes(int defectShift) {
        int rows = 20, cols = 14;
        int[][] codes = new int[rows][cols];
        double cx = (cols - 1) / 2.0, cy = (rows - 1) / 2.0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                double dx = (c - cx) / cx, dy = (r - cy) / cy;
                double dist = dx * dx + dy * dy;
                if (dist > 1.0) {
                    codes[r][c] = WaferMapData.NONE;      // 圆外：组件不画该 die
                } else if (dist > 0.82) {
                    codes[r][c] = 3;                       // 边缘环
                } else {
                    codes[r][c] = ((r * 31 + c * 17 + defectShift) % 19 == 0) ? 2 : 1;
                }
            }
        }
        return new WaferMapData(rows, cols, codes);
    }

    /**
     * 甘特样本：工单 WO-2609-018 六道工序——OP20 两班组并行、OP40 热处理外协延误
     * （cat 2）、次 日 OP60 终检待开工（cat 4）；当前线定在今日 14:00。
     * 时间域按「今天 08:00」起算，明暗对照两次构建同日内数值一致。
     */
    private static AstGantt newGantt() {
        long t0 = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli();
        long H = 3600_000L;
        List<List<GanttBar>> rows = new ArrayList<List<GanttBar>>();
        rows.add(Arrays.asList(new GanttBar(t0 + 8 * H, t0 + 11 * H, AstMessages.get("demo.chart.gantt.blanking"), 3)));
        rows.add(Arrays.asList(                       // 并行工序：两班组同占一行
                new GanttBar(t0 + 11 * H, t0 + 14 * H, AstMessages.get("demo.chart.gantt.turning-1"), 1),
                new GanttBar(t0 + 11 * H, t0 + 13 * H, AstMessages.get("demo.chart.gantt.turning-2"), 1)));
        rows.add(Arrays.asList(new GanttBar(t0 + 14 * H, t0 + 17 * H, AstMessages.get("demo.chart.gantt.keyway"), 4)));
        rows.add(Arrays.asList(new GanttBar(t0 + 13 * H, t0 + 21 * H, AstMessages.get("demo.chart.gantt.heat"), 2)));
        rows.add(Arrays.asList(new GanttBar(t0 + 21 * H, t0 + 24 * H, AstMessages.get("demo.chart.gantt.grinding"), 1)));
        rows.add(Arrays.asList(new GanttBar(t0 + 32 * H, t0 + 34 * H, AstMessages.get("demo.chart.gantt.final"), 4)));
        AstGantt g = new AstGantt();
        g.setGanttData(new GanttData(
                Arrays.asList(AstMessages.get("demo.chart.gantt.op10"), AstMessages.get("demo.chart.gantt.op20"),
                        AstMessages.get("demo.chart.gantt.op30"),
                        AstMessages.get("demo.chart.gantt.op40"), AstMessages.get("demo.chart.gantt.op50"),
                        AstMessages.get("demo.chart.gantt.op60")),
                rows));
        g.setCategory(1, AstMessages.get("demo.chart.gantt.in-progress"), g.categoryColor(1));   // 色取默认 token 派生墨回注（setCategory 须非 null）
        g.setCategory(2, AstMessages.get("demo.chart.gantt.delayed"), g.categoryColor(2));
        g.setCategory(3, AstMessages.get("demo.common.completed"), g.categoryColor(3));
        g.setCategory(4, AstMessages.get("demo.chart.gantt.pending"), g.categoryColor(4));
        g.setNowLine(Long.valueOf(t0 + 14 * H));
        return g;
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
     * ① 注册表完整性（条目数 ≥ {@link #MIN_REGISTRY}(86)、覆盖 {@link #EXPECTED_COMPONENTS} 全集、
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

                    // ---- ④b AstIcon 方块网格：87 格 / 每行 10 枚换行 / 图标格内四向居中 / 无横向溢出 ----
                    JPanel iconGrid = createIconGrid();
                    assert AstIcon.Type.values().length == 87
                            : "图标总数应为 87, got types=" + AstIcon.Type.values().length;
                    assert iconGrid.getComponentCount() == 87
                            : "图标网格格数应 = 87, got " + iconGrid.getComponentCount();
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

                    // 竖向换行：每行恰好 10 枚——同 y 为同行，每逢 10 枚 y 跳增（87 枚 = 9 行）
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
                    assert rowCount == 9 : "87 枚 ÷ 每行 10 枚应得 9 行, got " + rowCount;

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
                    int[] iconSampleIdx = {0, 8, 59};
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
