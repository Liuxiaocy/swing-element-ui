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
import org.swelement.core.AnimatedPopup;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Space;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.util.ChartExportUtil;
import org.swelement.ui.AstAlarmPanel;
import org.swelement.ui.AstAlert;
import org.swelement.ui.AstAutoComplete;
import org.swelement.ui.AstAvatar;
import org.swelement.ui.AstBadge;
import org.swelement.ui.AstBarChart;
import org.swelement.ui.AstBoxPlotChart;
import org.swelement.ui.AstBreadcrumb;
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
import org.swelement.ui.AstRadarChart;
import org.swelement.ui.AstRadio;
import org.swelement.ui.AstRate;
import org.swelement.ui.AstRichTooltip;
import org.swelement.ui.AstRichTooltipManager;
import org.swelement.ui.AstRow;
import org.swelement.ui.AstSankey;
import org.swelement.ui.AstScanField;
import org.swelement.ui.AstScatterChart;
import org.swelement.ui.AstSegmented;
import org.swelement.ui.AstSection;
import org.swelement.ui.AstSelect;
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
import org.swelement.ui.AstTextArea;
import org.swelement.ui.AstTimePicker;
import org.swelement.ui.AstTimeline;
import org.swelement.ui.AstTooltip;
import org.swelement.ui.AstTransfer;
import org.swelement.ui.AstTree;
import org.swelement.ui.AstUpload;
import org.swelement.ui.AstTreemap;
import org.swelement.ui.AstTriStateCheckBox;
import org.swelement.ui.AstWaferMap;
import org.swelement.ui.AstWaterfallChart;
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
import java.util.function.Supplier;

/**
 * 组件展示中心（Component Showcase）— 类前端组件框架官网的全组件展示面板。
 *
 * <p>展示面板本身完全由本框架自己的组件搭建：
 * <ul>
 *   <li>整体骨架：{@link AstContainer}（HORIZONTAL：header 工具条 + aside 菜单 + main 内容区）</li>
 *   <li>左侧导航：{@link AstMenu} 竖向菜单，分类分组（基础/输入/数据展示/图表/反馈/导航/其他/布局），
 *       使用 2.0 的子菜单多开能力（{@code setUniqueOpen(false)}），多个分类可同时展开</li>
 *   <li>顶部工具条：{@link AstInput} 搜索框（150ms 轮询实时过滤菜单项——按中文显示名/英文类名/
 *       关键词匹配，无匹配的分类整体隐藏）+ {@link AstSegmented} 主题切换
 *       （element-light / element-dark 双主题即时切换）
 *       + {@link AstStyledLabel} 标题</li>
 *   <li>中央内容区：{@link JScrollPane} 包裹的示例面板，点菜单项切换</li>
 * </ul>
 *
 * <p>注册表驱动：{@link #REGISTRY} 为 {@code LinkedHashMap<分类, List<Entry>>}，
 * {@link Entry} = {英文类名（导航键）, 中文显示名, 关键词, Supplier&lt;JComponent&gt; 示例工厂
 * [, String codeSample 示例代码片段（试点组件）]}。
 * 菜单/概览网格/详情页标题显示中文组件名（按钮、输入框、级联选择器……）。
 * 覆盖 ui 包全部 83 个公开组件（64 widget + 19 图表，图表页恢复自退役 AstChartDemo——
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
     *       断言注册表条目数 ≥ {@link #MIN_REGISTRY}(83) 且 ≥ 覆盖清单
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
    static final int MIN_REGISTRY = 83;

    /** 覆盖核对清单：ui 包全部公开组件（83 项 = 64 widget + 19 图表）。 */
    static final String[] EXPECTED_COMPONENTS = { "AstStatistic",
            // 基础组件
            "AstButton", "AstIcon", "AstStyledLabel", "AstTag", "AstDivider", "AstCard",
            "AstAvatar", "AstBadge", "AstContainer",
            // 输入组件
            "AstInput", "AstTextArea", "AstFloatField", "AstInputNumber", "AstSelect",
            "AstAutoComplete", "AstCheckbox", "AstRadio", "AstTriStateCheckBox", "AstSwitch",
            "AstSlider", "AstRate", "AstDatePicker", "AstTimePicker", "AstCalendar",
            "AstCascader", "AstTransfer", "AstForm",
            // 输入组件（MES 扩展批：扫码输入框 / 动态表单）
            "AstScanField", "AstDynamicForm",
            // 数据展示
            "AstTable", "AstCollapse", "AstCarousel", "AstTimeline", "AstTree",
            "AstProgress", "AstCircularProgress",
            // 数据展示（MES 扩展批：描述列表 / 附件上传 / 列表页）
            "AstDescriptions", "AstUpload", "AstListPage",
            // 反馈
            "AstAlert", "AstMessage", "AstNotification", "AstMessageBox", "AstDialog",
            "AstDrawer", "AstLoading", "AstProgressOverlay", "AstPopover", "AstTooltip",
            "AstRichTooltip",
            // 反馈（MES 扩展批：报警面板）
            "AstAlarmPanel",
            // 导航
            "AstMenu", "AstTabs", "AstBreadcrumb", "AstPagination", "AstDropdown",
            "AstSplitButton", "AstSteps", "AstSegmented",
            // 导航（MES 扩展批：右键菜单 / 向导）
            "AstContextMenu", "AstWizard",
            // 其他
            "AstEmpty", "AstCloseButton",
            // 图表组件（数据可视化 V4-V7；暗色图表批 T3 入册）
            "AstBarChart", "AstLineChart", "AstPieChart", "AstScatterChart", "AstRadarChart",
            "AstBoxPlotChart", "AstCandlestickChart", "AstWaterfallChart", "AstFunnel", "AstGauge",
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

    /** 示例条目：组件类名 + 中文显示名 + 搜索关键词 + 示例面板工厂（+ 可选示例代码片段）。 */
    static final class Entry {
        /** 组件类名（导航键，必须唯一）。 */
        final String name;
        /** 菜单/概览/详情页显示的中文名（如「按钮」「级联选择器」）。 */
        final String displayName;
        /** 搜索关键词（空格分隔，匹配时不区分大小写）。 */
        final String keywords;
        /** 示例面板工厂：真实实例化该组件并排布核心状态。 */
        final Supplier<JComponent> factory;
        /**
         * 示例代码片段（demo 收敛 T3）：8-20 行与页面内容一致的真实 API 用法，
         * 「示例代码」按钮弹出查看。null = 非试点组件暂不配；
         * {@link SampleCodeCheck} 挂 build 校验其类型/方法签名不漂移。
         */
        final String codeSample;

        Entry(String name, String displayName, String keywords, Supplier<JComponent> factory) {
            this(name, displayName, keywords, factory, null);
        }

        Entry(String name, String displayName, String keywords, Supplier<JComponent> factory, String codeSample) {
            this.name = name;
            this.displayName = displayName;
            this.keywords = keywords;
            this.factory = factory;
            this.codeSample = codeSample;
        }
    }

    /** 八大分类名（顺序即菜单顺序；「布局」为布局体系 P1/P2 实景页，非单组件 Entry）。 */
    private static final String CAT_BASIC = "基础组件";
    private static final String CAT_INPUT = "输入组件";
    private static final String CAT_DATA = "数据展示";
    private static final String CAT_CHART = "图表";
    private static final String CAT_FEEDBACK = "反馈";
    private static final String CAT_NAV = "导航";
    private static final String CAT_OTHER = "其他";
    private static final String CAT_LAYOUT = "布局";

    /**
     * 注册表：分类 → 条目列表（LinkedHashMap 保持插入顺序）。
     */
    private static final LinkedHashMap<String, List<Entry>> REGISTRY = new LinkedHashMap<String, List<Entry>>();
    /** 组件名 → 所属分类（reg() 时同步维护，供详情页面包屑文案）。 */
    private static final Map<String, String> ENTRY_CATEGORY = new LinkedHashMap<String, String>();

    /** 取/建分类桶。 */
    private static List<Entry> cat(String category) {
        List<Entry> l = REGISTRY.get(category);
        if (l == null) {
            l = new ArrayList<Entry>();
            REGISTRY.put(category, l);
        }
        return l;
    }

    /** 注册一条 Entry（name = 类名导航键；displayName = 菜单/概览显示的中文名）。 */
    private static void reg(String category, String name, String displayName, String keywords, Supplier<JComponent> factory) {
        reg(category, name, displayName, keywords, factory, null);
    }

    /** 注册一条带示例代码片段的 Entry（试点组件，T3）。 */
    private static void reg(String category, String name, String displayName, String keywords,
                            Supplier<JComponent> factory, String codeSample) {
        cat(category).add(new Entry(name, displayName, keywords, factory, codeSample));
        ENTRY_CATEGORY.put(name, category);
    }

    /** 全部条目（跨分类扁平、按注册顺序）。 */
    static List<Entry> allEntries() {
        List<Entry> all = new ArrayList<Entry>();
        for (List<Entry> l : REGISTRY.values()) all.addAll(l);
        return all;
    }

    /** 注册表条目总数。 */
    static int totalEntries() { return allEntries().size(); }

    /** 按组件名查找 Entry；无则 null。 */
    static Entry findEntry(String name) {
        for (Entry e : allEntries()) if (e.name.equals(name)) return e;
        return null;
    }

    /** 关键词归一化：小写、去首尾空白。 */
    private static String normalize(String q) {
        return q == null ? "" : q.trim().toLowerCase();
    }

    /** 匹配规则：中文名、英文名或关键词包含查询串（不区分大小写；空串匹配全部）。 */
    static boolean matches(Entry e, String query) {
        String q = normalize(query);
        if (q.isEmpty()) return true;
        return e.displayName.toLowerCase().contains(q)
                || e.name.toLowerCase().contains(q)
                || e.keywords.toLowerCase().contains(q);
    }

    static {
        buildRegistry();
    }

    /** 展示矩阵试点组件（demo 收敛 T2/T3）：尺寸档位/主题对照分区 + codeSample 覆盖清单。 */
    static final String[] PILOT_COMPONENTS = {
            "AstButton", "AstInput", "AstSelect", "AstDatePicker",
            "AstDialog", "AstTable", "AstPagination", "AstForm",
    };

    // ==================== 示例代码片段（T3，与页面内容一致；SampleCodeCheck 校验签名不漂移） ====================

    private static final String CODE_SAMPLE_BUTTON =
            "AstButton ok = new AstButton(\"确定\", AstButton.PRIMARY, false);\n" +
            "AstButton plain = new AstButton(\"朴素\", AstButton.PRIMARY, true);   // plain 朴素\n" +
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
            "AstInput pwd = new AstInput(\"请输入密码\", AstInput.PASSWORD);\n" +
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
     * 构建全量注册表（84 条 = ui 包 83 个公开组件 Entry（64 widget + 19 图表）+ 1 页「布局体系」实景；
     * displayName = 菜单/概览显示中文名）。图表 15 条为暗色图表批 T3 自退役 AstChartDemo（d582830）
     * 恢复改写：每图一页，页内保留原对数色标开关（热力/日历热力）与「导出 PNG」按钮（全图）；
     * MES 扩展批新增控制图/帕累托/晶圆图/甘特 4 条与折线/柱状/散点页的双轴·实时开关，
     * 另补描述列表/上传/右键菜单/扫码框/动态表单/向导/报警面板/列表页 8 条。
     */
    private static void buildRegistry() {
        // ---------- 基础组件 ----------
        reg(CAT_BASIC, "AstButton", "按钮", "button 按钮 click primary success warning danger plain round circle loading",
                new Supplier<JComponent>() { public JComponent get() { return demoButton(); } }, CODE_SAMPLE_BUTTON);
        reg(CAT_BASIC, "AstIcon", "图标", "icon 图标 vector check search setting",
                new Supplier<JComponent>() { public JComponent get() { return demoIcon(); } });
        reg(CAT_BASIC, "AstStyledLabel", "富文本标签", "styled label 富文本 标签 文字",
                new Supplier<JComponent>() { public JComponent get() { return demoStyledLabel(); } });
        reg(CAT_BASIC, "AstTag", "标签", "tag 标签 closable plain",
                new Supplier<JComponent>() { public JComponent get() { return demoTag(); } });
        reg(CAT_BASIC, "AstDivider", "分割线", "divider 分割线 分隔",
                new Supplier<JComponent>() { public JComponent get() { return demoDivider(); } });
        reg(CAT_BASIC, "AstCard", "卡片", "card 卡片 shadow 阴影",
                new Supplier<JComponent>() { public JComponent get() { return demoCard(); } });
        reg(CAT_BASIC, "AstAvatar", "头像", "avatar 头像 circle square",
                new Supplier<JComponent>() { public JComponent get() { return demoAvatar(); } });
        reg(CAT_BASIC, "AstBadge", "徽标", "badge 徽标 角标 dot count",
                new Supplier<JComponent>() { public JComponent get() { return demoBadge(); } });
        reg(CAT_BASIC, "AstContainer", "布局容器", "container 布局容器 layout header aside main footer",
                new Supplier<JComponent>() { public JComponent get() { return demoContainer(); } });

        // ---------- 输入组件 ----------
        reg(CAT_INPUT, "AstInput", "输入框", "input 输入框 text password search 搜索",
                new Supplier<JComponent>() { public JComponent get() { return demoInput(); } }, CODE_SAMPLE_INPUT);
        reg(CAT_INPUT, "AstTextArea", "多行输入框", "textarea 多行输入 文本域",
                new Supplier<JComponent>() { public JComponent get() { return demoTextArea(); } });
        reg(CAT_INPUT, "AstFloatField", "浮动标签输入框", "float field 浮动标签输入",
                new Supplier<JComponent>() { public JComponent get() { return demoFloatField(); } });
        reg(CAT_INPUT, "AstInputNumber", "数字输入框", "input number 数字输入 计数器 step",
                new Supplier<JComponent>() { public JComponent get() { return demoInputNumber(); } });
        reg(CAT_INPUT, "AstSelect", "选择器", "select 选择器 下拉 multiple filterable",
                new Supplier<JComponent>() { public JComponent get() { return demoSelect(); } }, CODE_SAMPLE_SELECT);
        reg(CAT_INPUT, "AstAutoComplete", "自动补全", "autocomplete 自动补全 候选",
                new Supplier<JComponent>() { public JComponent get() { return demoAutoComplete(); } });
        reg(CAT_INPUT, "AstCheckbox", "多选框", "checkbox 多选 复选框 button",
                new Supplier<JComponent>() { public JComponent get() { return demoCheckbox(); } });
        reg(CAT_INPUT, "AstRadio", "单选框", "radio 单选 group",
                new Supplier<JComponent>() { public JComponent get() { return demoRadio(); } });
        reg(CAT_INPUT, "AstTriStateCheckBox", "三态复选框", "tri state 三态 复选 indeterminate",
                new Supplier<JComponent>() { public JComponent get() { return demoTriStateCheckBox(); } });
        reg(CAT_INPUT, "AstSwitch", "开关", "switch 开关 toggle draggable",
                new Supplier<JComponent>() { public JComponent get() { return demoSwitch(); } });
        reg(CAT_INPUT, "AstSlider", "滑动输入条", "slider 滑块 滑杆 滑动输入条",
                new Supplier<JComponent>() { public JComponent get() { return demoSlider(); } });
        reg(CAT_INPUT, "AstRate", "评分", "rate 评分 star 星级 half",
                new Supplier<JComponent>() { public JComponent get() { return demoRate(); } });
        reg(CAT_INPUT, "AstDatePicker", "日期选择器", "date picker 日期选择 calendar range",
                new Supplier<JComponent>() { public JComponent get() { return demoDatePicker(); } }, CODE_SAMPLE_DATE_PICKER);
        reg(CAT_INPUT, "AstTimePicker", "时间选择器", "time picker 时间选择 seconds",
                new Supplier<JComponent>() { public JComponent get() { return demoTimePicker(); } });
        reg(CAT_INPUT, "AstCalendar", "日历", "calendar 日历 面板 month",
                new Supplier<JComponent>() { public JComponent get() { return demoCalendar(); } });
        reg(CAT_INPUT, "AstCascader", "级联选择器", "cascader 级联选择 级联选择器 path",
                new Supplier<JComponent>() { public JComponent get() { return demoCascader(); } });
        reg(CAT_INPUT, "AstTransfer", "穿梭框", "transfer 穿梭框 穿梭 双栏",
                new Supplier<JComponent>() { public JComponent get() { return demoTransfer(); } });
        reg(CAT_INPUT, "AstForm", "表单", "form 表单 校验 validate rule",
                new Supplier<JComponent>() { public JComponent get() { return demoForm(); } }, CODE_SAMPLE_FORM);
        // 输入组件 MES 扩展批：扫码输入框（回车提交）/ 动态表单（schema 驱动，AstForm 子类）
        reg(CAT_INPUT, "AstScanField", "扫码输入框", "scan field 扫码输入框 扫码枪 批码 报工 enter",
                new Supplier<JComponent>() { public JComponent get() { return demoScanField(); } });
        reg(CAT_INPUT, "AstDynamicForm", "动态表单", "dynamic form 动态表单 schema 检点 spec 校验",
                new Supplier<JComponent>() { public JComponent get() { return demoDynamicForm(); } });

        // ---------- 数据展示 ----------
        reg(CAT_DATA, "AstTable", "表格", "table 表格 data grid 列",
                new Supplier<JComponent>() { public JComponent get() { return demoTable(); } }, CODE_SAMPLE_TABLE);
        reg(CAT_DATA, "AstCollapse", "折叠面板", "collapse 折叠面板 accordion 手风琴",
                new Supplier<JComponent>() { public JComponent get() { return demoCollapse(); } });
        reg(CAT_DATA, "AstCarousel", "走马灯", "carousel 走马灯 轮播 slide",
                new Supplier<JComponent>() { public JComponent get() { return demoCarousel(); } });
        reg(CAT_DATA, "AstTimeline", "时间线", "timeline 时间线 活动",
                new Supplier<JComponent>() { public JComponent get() { return demoTimeline(); } });
        reg(CAT_DATA, "AstTree", "树形控件", "tree 树形节点 树形控件 hierarchy",
                new Supplier<JComponent>() { public JComponent get() { return demoTree(); } });
        reg(CAT_DATA, "AstProgress", "进度条", "progress 进度条 linear",
                new Supplier<JComponent>() { public JComponent get() { return demoProgress(); } });
        reg(CAT_DATA, "AstCircularProgress", "进度环", "circular progress 环形进度 进度环 indeterminate",
                new Supplier<JComponent>() { public JComponent get() { return demoCircularProgress(); } });
        // 数据展示 MES 扩展批：描述列表 / 附件上传 / 列表页模板（工单列表页实景）
        reg(CAT_DATA, "AstDescriptions", "描述列表", "descriptions 描述列表 键值 工单详情 详情",
                new Supplier<JComponent>() { public JComponent get() { return demoDescriptions(); } });
        reg(CAT_DATA, "AstUpload", "附件上传", "upload 附件上传 上传队列 进度 拖拽 重试",
                new Supplier<JComponent>() { public JComponent get() { return demoUpload(); } });
        reg(CAT_DATA, "AstListPage", "列表页", "list page 列表页 工单 筛选 分页 模板 bind",
                new Supplier<JComponent>() { public JComponent get() { return demoListPage(); } });

        // ---------- 图表（数据可视化 V4-V7）：每图一页；页构建代码恢复自退役 AstChartDemo
        // （git d582830）适配 showcase 的 reg()/Supplier 模式；V6 对数色标开关与 V7 导出 PNG 按钮随页回归 ----
        reg(CAT_DATA, "AstStatistic", "统计数值", "statistic 统计 数值 指标 delta",
                new Supplier<JComponent>() {
                    public JComponent get() { return demoStatistic(); }
                }, CODE_SAMPLE_STATISTIC);
        reg(CAT_CHART, "AstBarChart", "柱状图", "bar chart 柱状图 分组 堆叠 stacked horizontal 双轴",
                new Supplier<JComponent>() { public JComponent get() { return demoBarChart(); } }, CODE_SAMPLE_BAR);
        reg(CAT_CHART, "AstLineChart", "折线图", "line chart 折线图 平滑 面积 smooth area 多系列 双轴 实时",
                new Supplier<JComponent>() { public JComponent get() { return demoLineChart(); } }, CODE_SAMPLE_LINE);
        reg(CAT_CHART, "AstPieChart", "饼图", "pie chart 饼图 环形 donut 引导线标签 label",
                new Supplier<JComponent>() { public JComponent get() { return demoPieChart(); } }, CODE_SAMPLE_PIE);
        reg(CAT_CHART, "AstScatterChart", "散点图", "scatter chart 散点图 气泡 bubble brush 框选 双轴",
                new Supplier<JComponent>() { public JComponent get() { return demoScatterChart(); } }, CODE_SAMPLE_SCATTER);
        reg(CAT_CHART, "AstRadarChart", "雷达图", "radar chart 雷达图 多维 极坐标",
                new Supplier<JComponent>() { public JComponent get() { return demoRadarChart(); } }, CODE_SAMPLE_RADAR);
        reg(CAT_CHART, "AstBoxPlotChart", "箱线图", "box plot 箱线图 五数 中位数 异常点 outlier",
                new Supplier<JComponent>() { public JComponent get() { return demoBoxPlotChart(); } }, CODE_SAMPLE_BOX);
        reg(CAT_CHART, "AstCandlestickChart", "K 线图", "candlestick k线 蜡烛图 涨跌 dataZoom candle",
                new Supplier<JComponent>() { public JComponent get() { return demoCandlestickChart(); } }, CODE_SAMPLE_CANDLE);
        reg(CAT_CHART, "AstWaterfallChart", "瀑布图", "waterfall chart 瀑布图 增量 合计 total",
                new Supplier<JComponent>() { public JComponent get() { return demoWaterfallChart(); } }, CODE_SAMPLE_WATERFALL);
        reg(CAT_CHART, "AstFunnel", "漏斗图", "funnel chart 漏斗图 转化",
                new Supplier<JComponent>() { public JComponent get() { return demoFunnel(); } }, CODE_SAMPLE_FUNNEL);
        reg(CAT_CHART, "AstGauge", "仪表盘", "gauge chart 仪表盘 进度 阈值",
                new Supplier<JComponent>() { public JComponent get() { return demoGauge(); } }, CODE_SAMPLE_GAUGE);
        reg(CAT_CHART, "AstHeatmap", "热力图", "heatmap chart 热力图 色标 对数 log colorscale",
                new Supplier<JComponent>() { public JComponent get() { return demoHeatmap(); } }, CODE_SAMPLE_HEATMAP);
        reg(CAT_CHART, "AstCalendarHeatmap", "日历热力图", "calendar heatmap 日历热力图 活跃 打卡 色标",
                new Supplier<JComponent>() { public JComponent get() { return demoCalendarHeatmap(); } }, CODE_SAMPLE_CALENDAR);
        reg(CAT_CHART, "AstSankey", "桑基图", "sankey chart 桑基图 能量流 流量",
                new Supplier<JComponent>() { public JComponent get() { return demoSankey(); } }, CODE_SAMPLE_SANKEY);
        reg(CAT_CHART, "AstTreemap", "矩形树图", "treemap chart 矩形树图 下钻 squarify",
                new Supplier<JComponent>() { public JComponent get() { return demoTreemap(); } }, CODE_SAMPLE_TREEMAP);
        reg(CAT_CHART, "AstSparkline", "迷你图", "sparkline chart 迷你图 走势 趋势线 sparkbar",
                new Supplier<JComponent>() { public JComponent get() { return demoSparkline(); } }, CODE_SAMPLE_SPARKLINE);
        // MES 图表扩展批：SPC 控制图 / 帕累托 / 晶圆图 / 甘特（每图一页，同 chartCompare + 导出惯例）
        reg(CAT_CHART, "AstControlChart", "控制图", "control chart 控制图 SPC 判异 I-MR Nelson UCL Cp Cpk 过程能力",
                new Supplier<JComponent>() { public JComponent get() { return demoControlChart(); } });
        reg(CAT_CHART, "AstParetoChart", "帕累托图", "pareto chart 帕累托图 不良分类 主次 排列 80% 累积",
                new Supplier<JComponent>() { public JComponent get() { return demoParetoChart(); } });
        reg(CAT_CHART, "AstWaferMap", "晶圆图", "wafer map 晶圆图 die 比对 良品 不良 半导体 缺陷",
                new Supplier<JComponent>() { public JComponent get() { return demoWaferMap(); } });
        reg(CAT_CHART, "AstGantt", "甘特图", "gantt chart 甘特图 工序 排程 工单 进度 当前线",
                new Supplier<JComponent>() { public JComponent get() { return demoGantt(); } });

        // ---------- 反馈 ----------
        reg(CAT_FEEDBACK, "AstAlert", "警告提示", "alert 警告 提示条 警告提示 closable",
                new Supplier<JComponent>() { public JComponent get() { return demoAlert(); } });
        reg(CAT_FEEDBACK, "AstMessage", "消息提示", "message 消息提示 toast 全局",
                new Supplier<JComponent>() { public JComponent get() { return demoMessage(); } });
        reg(CAT_FEEDBACK, "AstNotification", "通知", "notification 通知 角落",
                new Supplier<JComponent>() { public JComponent get() { return demoNotification(); } });
        reg(CAT_FEEDBACK, "AstMessageBox", "弹框", "message box 弹框 alert confirm",
                new Supplier<JComponent>() { public JComponent get() { return demoMessageBox(); } });
        reg(CAT_FEEDBACK, "AstDialog", "对话框", "dialog 对话框 modal 模态",
                new Supplier<JComponent>() { public JComponent get() { return demoDialog(); } }, CODE_SAMPLE_DIALOG);
        reg(CAT_FEEDBACK, "AstDrawer", "抽屉", "drawer 抽屉 滑出",
                new Supplier<JComponent>() { public JComponent get() { return demoDrawer(); } });
        reg(CAT_FEEDBACK, "AstLoading", "加载中", "loading 加载 加载中 遮罩 spinner wrap",
                new Supplier<JComponent>() { public JComponent get() { return demoLoading(); } });
        reg(CAT_FEEDBACK, "AstProgressOverlay", "进度遮罩", "progress overlay 进度遮罩 全屏",
                new Supplier<JComponent>() { public JComponent get() { return demoProgressOverlay(); } });
        reg(CAT_FEEDBACK, "AstPopover", "弹出卡片", "popover 弹出卡片 点击",
                new Supplier<JComponent>() { public JComponent get() { return demoPopover(); } });
        reg(CAT_FEEDBACK, "AstTooltip", "文字提示", "tooltip 文字提示 hover",
                new Supplier<JComponent>() { public JComponent get() { return demoTooltip(); } });
        reg(CAT_FEEDBACK, "AstRichTooltip", "富文本提示", "rich tooltip 富提示 富文本提示 标题描述",
                new Supplier<JComponent>() { public JComponent get() { return demoRichTooltip(); } });
        // 反馈 MES 扩展批：报警面板（车间报警墙）
        reg(CAT_FEEDBACK, "AstAlarmPanel", "报警面板", "alarm panel 报警面板 报警 确认 呼吸 车间",
                new Supplier<JComponent>() { public JComponent get() { return demoAlarmPanel(); } });

        // ---------- 导航 ----------
        reg(CAT_NAV, "AstMenu", "菜单", "menu 菜单 导航 vertical unique-open",
                new Supplier<JComponent>() { public JComponent get() { return demoMenu(); } });
        reg(CAT_NAV, "AstTabs", "标签页", "tabs 标签页 选项卡 vertical",
                new Supplier<JComponent>() { public JComponent get() { return demoTabs(); } });
        reg(CAT_NAV, "AstBreadcrumb", "面包屑", "breadcrumb 面包屑 路径",
                new Supplier<JComponent>() { public JComponent get() { return demoBreadcrumb(); } });
        reg(CAT_NAV, "AstPagination", "分页", "pagination 分页 页码",
                new Supplier<JComponent>() { public JComponent get() { return demoPagination(); } }, CODE_SAMPLE_PAGINATION);
        reg(CAT_NAV, "AstDropdown", "下拉菜单", "dropdown 下拉菜单",
                new Supplier<JComponent>() { public JComponent get() { return demoDropdown(); } });
        reg(CAT_NAV, "AstSplitButton", "拆分按钮", "split button 拆分按钮",
                new Supplier<JComponent>() { public JComponent get() { return demoSplitButton(); } });
        reg(CAT_NAV, "AstSteps", "步骤条", "steps 步骤条 流程",
                new Supplier<JComponent>() { public JComponent get() { return demoSteps(); } });
        reg(CAT_NAV, "AstSegmented", "分段控制器", "segmented 分段控制器 segment",
                new Supplier<JComponent>() { public JComponent get() { return demoSegmented(); } });
        // 导航 MES 扩展批：右键菜单（表格行）/ 向导（步骤校验流程）
        reg(CAT_NAV, "AstContextMenu", "右键菜单", "context menu 右键菜单 弹出菜单 危险项 分隔线",
                new Supplier<JComponent>() { public JComponent get() { return demoContextMenu(); } });
        reg(CAT_NAV, "AstWizard", "向导", "wizard 向导 步骤 点检 流程 校验",
                new Supplier<JComponent>() { public JComponent get() { return demoWizard(); } });

        // ---------- 其他 ----------
        reg(CAT_OTHER, "AstEmpty", "空状态", "empty 空状态 无数据",
                new Supplier<JComponent>() { public JComponent get() { return demoEmpty(); } });
        reg(CAT_OTHER, "AstCloseButton", "关闭按钮", "close button 关闭按钮",
                new Supplier<JComponent>() { public JComponent get() { return demoCloseButton(); } });

        // ---------- 布局 ----------
        // 布局体系（P1 原语 + P2 结构/模板）实景页：一页四节由 AstSection 组织——
        // ①Row/Column/Space/Panel 原语混排 ②AstGrid 筛选区 + AstForm 双列 + setActions
        // ③AstListPage 实景（AstTable 3 列×25 行假数据 + AstPagination bind 真实翻页）
        // ④AstSplit 主从 + AstContainer 三 setter。
        // 注意：关键词会被详情页路径标签原样展示，须保持简短（过长会撑出横向滚动）。
        reg(CAT_LAYOUT, "LayoutSystem", "布局体系",
                "layout 布局 布局体系 row column grid form listpage split container",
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
        frame = new JFrame("Swing Element UI · 组件展示中心");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(buildRoot());
        frame.setSize(1200, 760);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);

        // 搜索实时过滤：AstInput 未暴露文档监听，用 150ms EDT Timer 轮询比对文本
        searchTimer = new javax.swing.Timer(150, new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { pollSearch(); }
        });
        searchTimer.start();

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
        rootContainer = new AstContainer(AstContainer.HORIZONTAL);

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
        rootContainer.setAside(menuScroll);

        // 中央：JScrollPane 包裹示例面板
        centerHost = new JPanel(new BorderLayout());
        centerHost.setBackground(ThemeManager.getCurrent().getFillBlank());
        centerScroll = new JScrollPane(centerHost);
        centerScroll.setBorder(null);
        centerScroll.getVerticalScrollBar().setUnitIncrement(20);
        rootContainer.setMain(centerScroll);

        rebuildMenu();
        navigate(HOME_KEY);
        return rootContainer;
    }

    /** 顶部工具条：标题 + 搜索框 + 主题分段切换。 */
    private static JComponent buildToolbar() {
        toolbar = new JPanel(new BorderLayout(16, 0));
        toolbar.setBorder(new EmptyBorder(0, 16, 0, 16));

        // 左：AstStyledLabel 标题（主色加粗 + 默认正文）
        AstStyledLabel title = new AstStyledLabel("Swing Element UI 组件展示");
        title.addStyleRange(0, 16, AstStyledLabel.StyleRange.builder()
                .fg(ThemeManager.getCurrent().getPrimary()).bold().build());
        JPanel west = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        west.setOpaque(false);
        west.add(title);
        toolbar.add(west, BorderLayout.WEST);

        // 中：搜索框（实时过滤菜单项）
        searchBox = new AstInput("搜索组件名或关键词…");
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
        JLabel themeTip = lbl("主题");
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
        m.setMode(AstMenu.MODE_VERTICAL);
        m.setUniqueOpen(false);
        navPositions.clear();
        navPositions.put(HOME_KEY, new int[]{0, -1});
        m.addMenuItem("全部组件概览", new Runnable() { public void run() { navigate(HOME_KEY); } });

        int parent = 0;
        for (Map.Entry<String, List<Entry>> c : REGISTRY.entrySet()) {
            List<Entry> hits = new ArrayList<Entry>();
            for (Entry e : c.getValue()) if (matches(e, filter)) hits.add(e);
            if (hits.isEmpty()) continue;               // 无匹配分类隐藏
            parent++;
            String[] labels = new String[hits.size()];
            Runnable[] actions = new Runnable[hits.size()];
            int sub = 0;
            for (Entry e : hits) {
                final String key = e.name;
                labels[sub] = e.displayName;            // 菜单显示中文组件名
                actions[sub] = new Runnable() { public void run() { navigate(key); } };
                navPositions.put(key, new int[]{parent, sub});
                sub++;
            }
            m.addSubMenu(c.getKey() + "（" + hits.size() + "）", labels, actions);
        }
        return m;
    }

    /**
     * 菜单结构（供 selfcheck 断言行数）：{分类父项数, 匹配子项总数}。
     */
    static int[] menuStructure(String filter) {
        int parents = 0, subs = 0;
        for (List<Entry> l : REGISTRY.values()) {
            int n = 0;
            for (Entry e : l) if (matches(e, filter)) n++;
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
        currentKey = key;
        Entry e = HOME_KEY.equals(key) ? null : findEntry(key);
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
        JLabel title = new JLabel("全部组件概览");
        title.setFont(t.getFontLarge().deriveFont(Font.BOLD));
        title.setForeground(t.getTextPrimary());
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(title);
        JLabel desc = lbl("共 " + totalEntries() + " 个组件 · 点击组件名查看示例 · 顶部搜索框可实时过滤左侧菜单");
        desc.setBorder(new EmptyBorder(4, 0, 4, 0));
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(desc);
        for (Map.Entry<String, List<Entry>> c : REGISTRY.entrySet()) {
            p.add(caption(c.getKey() + "（" + c.getValue().size() + "）"));
            JPanel grid = new JPanel(new GridLayout(0, 4, 8, 8));
            grid.setOpaque(false);
            grid.setAlignmentX(Component.LEFT_ALIGNMENT);
            for (final Entry e : c.getValue()) {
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
    private static JComponent buildSection(Entry e) {
        Theme t = ThemeManager.getCurrent();
        JPanel p = vstack();
        JLabel title = new JLabel(e.displayName);
        title.setFont(t.getFontLarge().deriveFont(Font.BOLD));
        title.setForeground(t.getTextPrimary());
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(title);
        JLabel path = lbl(e.name + " · 分类：" + ENTRY_CATEGORY.get(e.name) + " · 关键词：" + e.keywords);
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
            AstButton codeBtn = new AstButton("示例代码");
            codeBtn.setTextStyle(true);
            codeBtn.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent ev) { showCodeSample(e); }
            });
            JPanel codeBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            codeBar.setOpaque(false);
            codeBar.setAlignmentX(Component.LEFT_ALIGNMENT);
            codeBar.add(lbl("本页 API 用法片段（试点组件 + 图表全量，防漂移经 SampleCodeCheck 编译级校验）："));
            codeBar.add(codeBtn);
            p.add(codeBar);
        }
        return p;
    }

    /** 弹出示例代码查看器：模态 AstDialog 包裹只读等宽文本区与「复制到剪贴板」按钮。 */
    private static void showCodeSample(final Entry e) {
        if (frame == null) return;
        AstDialog.show(frame, "示例代码 · " + e.name, buildCodeViewerBody(e.codeSample),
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
        AstButton copyBtn = new AstButton("复制到剪贴板", AstButton.PRIMARY, false);
        copyBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                try {
                    String text = area.getSelectedText() != null ? area.getSelectedText() : area.getText();
                    java.awt.datatransfer.StringSelection sel =
                            new java.awt.datatransfer.StringSelection(text);
                    java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, null);
                    feedback.setText("已复制到剪贴板");
                } catch (Exception ex) {
                    feedback.setText("复制失败：" + ex.getMessage());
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

    /** 一行（可选说明前缀）：FlowLayout 左对齐。 */
    private static JPanel row(Object caption, JComponent... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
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
        l.setBorder(new EmptyBorder(10, 0, 2, 0));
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
    /** 固定首选尺寸。 */
    private static JComponent fixed(JComponent c, int w, int h) {
        c.setPreferredSize(new Dimension(w, h));
        return c;
    }

    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

    private static JComponent demoButton() {
        JPanel p = vstack();
        p.add(section("类型（default / primary / success / warning / danger / info）",
                row(null, new AstButton("Default"),
                    new AstButton("Primary", AstButton.PRIMARY, false),
                    new AstButton("Success", AstButton.SUCCESS, false),
                    new AstButton("Warning", AstButton.WARNING, false),
                    new AstButton("Danger", AstButton.DANGER, false),
                    new AstButton("Info", AstButton.INFO, false))
        ));
        JPanel plainRow = row(null,
                new AstButton("Plain", AstButton.PRIMARY, true),
                new AstButton("Plain", AstButton.SUCCESS, true),
                new AstButton("Plain", AstButton.DANGER, true));
        AstButton textStyle = new AstButton("Text Button");
        textStyle.setTextStyle(true);
        plainRow.add(textStyle);
        p.add(section("朴素 plain 与文本 text",
                plainRow
        ));
        AstButton large = new AstButton("Large", AstButton.PRIMARY, false);
        large.setSize(AstButton.SIZE_LARGE);
        AstButton small = new AstButton("Small", AstButton.PRIMARY, false);
        small.setSize(AstButton.SIZE_SMALL);
        AstButton round = new AstButton("Round", AstButton.PRIMARY, false);
        round.setRound(true);
        AstButton circle = new AstButton("", AstButton.PRIMARY, false);
        circle.setCircle(true);
        circle.setIcon(new AstIcon(AstIcon.Type.PLUS));
        AstButton disabled = new AstButton("禁用", AstButton.PRIMARY, false);
        disabled.setEnabled(false);
        AstButton loading = new AstButton("加载中", AstButton.PRIMARY, false);
        loading.setLoading(true);
        p.add(section("尺寸 / 圆角 / 图标 / 状态",
                row(null, large, small, round, circle, disabled, loading)
        ));
        AstButton iconLeft = new AstButton("下载模板", AstButton.PRIMARY, false);
        iconLeft.setIcon(new AstIcon(AstIcon.Type.DOWNLOAD));   // 对照：默认 ICON_LEFT
        AstButton iconRight = new AstButton("下载模板", AstButton.PRIMARY, false);
        iconRight.setIcon(new AstIcon(AstIcon.Type.DOWNLOAD));
        iconRight.setIconPosition(AstButton.ICON_RIGHT);        // 图标挪到文字右侧
        // setLoadingText（批次④）：自定义加载文案（默认「加载中」）；点击进入加载态，
        // 1.8s 单发定时器自动恢复——定时器不重发、无累积（页面重建时随组件一并丢弃）
        final AstButton submitLoading = new AstButton("提交报工", AstButton.PRIMARY, false);
        submitLoading.setLoadingText("报工提交中…");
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
        p.add(section("图标方位 / 加载文案",
                row(null, iconLeft, iconRight, lbl("ICON_RIGHT 图标居右"),
                    submitLoading, lbl("点击看自定义加载文案"))
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 / 明暗对照 / 交互演示 ----
        AstButton tierA = new AstButton("确定", AstButton.PRIMARY, false);
        AstButton tierB = new AstButton("次要");
        AstButton tierC = new AstButton("禁用", AstButton.PRIMARY, false);
        tierC.setEnabled(false);
        p.add(ShowcaseSections.sizeTierRow(tierA, tierB, tierC));
        p.add(ShowcaseSections.themeCompare("AstButton", new Supplier<JComponent>() {
            public JComponent get() { return buttonCompareUnit(); }
        }));
        final int[] clicks = {0};
        final JLabel clickEcho = lbl("点击次数：0");
        AstButton clickMe = new AstButton("点我", AstButton.PRIMARY, false);
        clickMe.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                clicks[0]++;
                clickEcho.setText("点击次数：" + clicks[0]);
            }
        });
        p.add(ShowcaseSections.interactionArea("点击按钮实时回显点击次数", row(null, clickMe, clickEcho)));
        return p;
    }

    /** 明暗对照单元（AstButton 页）：一行典型变体按钮，左右栏各构建一次。 */
    private static JComponent buttonCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        u.add(new AstButton("Default"));
        u.add(new AstButton("Primary", AstButton.PRIMARY, false));
        u.add(new AstButton("Success", AstButton.SUCCESS, false));
        u.add(new AstButton("Danger", AstButton.DANGER, false));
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
     * 全部图标的中文显示名（下标即 {@link AstIcon.Type} 枚举序，长度须与 Type 数量一致）。
     * <p>文案取自 AstIcon.java 各枚举常量的中文 javadoc。</p>
     */
    static final String[] ICON_NAMES_ZH = {
            // 基础操作
            "对勾", "关闭", "向上箭头", "向下箭头", "向左箭头", "向右箭头",
            "加号", "减号", "搜索", "信息", "成功", "警告", "错误", "设置", "用户",
            "查看", "刷新", "编辑", "删除", "隐藏",
            // 内容与媒体 / 状态（枚举序）
            "日历", "时钟", "星标", "实心星标", "铃铛", "消息", "更多", "菜单", "链接", "定位",
            "电话", "相机", "收藏夹", "上传", "下载", "锁定", "解锁", "排序", "筛选", "全屏",
            "复制", "分享", "打印", "圆形对勾", "圆形叉号", "圆形警告", "圆形信息", "问号", "加载", "细上箭头",
            // 细箭头 / V 形 / 双 V 形 / 实心删除
            "细下箭头", "细左箭头", "细右箭头", "V形上箭头", "V形下箭头", "V形左箭头", "V形右箭头",
            "双V形左箭头", "双V形右箭头", "实心删除",
            // MES 行业（2026-09-23 扩展，枚举序：设备状态 / 晶圆物料 / 工艺参数 / 批次操作 / 扫码流转）
            "机台", "运行", "停机", "待机", "故障", "保养",
            "晶圆", "芯粒", "硅片盒", "批次", "物料", "仓库",
            "温度", "压力", "流量", "电力", "配方", "厚度",
            "拆批", "合批", "跳站", "返工",
            "条码", "二维码", "扫码", "工序流转", "随工单",
    };

    /** 图标中文名（Type → 中文映射）。 */
    static String iconNameZh(AstIcon.Type t) { return ICON_NAMES_ZH[t.ordinal()]; }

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

            JLabel name = new JLabel(iconNameZh(type), SwingConstants.CENTER);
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
        if (ICON_NAMES_ZH.length != types.length)
            throw new IllegalStateException("ICON_NAMES_ZH 与 AstIcon.Type 数量不一致: "
                    + ICON_NAMES_ZH.length + " vs " + types.length);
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
        p.add(section("全部图标（" + AstIcon.Type.values().length + " 枚 · 每行 10 枚 · 中文名对照）",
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
        r2.add(lbl("← 旋转中"));
        r2.add(spin);
        p.add(section("语义色 + 尺寸 + 旋转",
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
        AstStyledLabel l1 = new AstStyledLabel("Swing Element UI — 组件总览");
        l1.addStyleRange(0, 16, AstStyledLabel.StyleRange.builder()
                .fg(ThemeManager.getCurrent().getPrimary()).bold().build());
        l1.addStyleRange(19, 4, AstStyledLabel.StyleRange.builder().underline().build());
        AstStyledLabel l2 = new AstStyledLabel("警告：磁盘空间不足（高亮背景）");
        l2.addStyleRange(0, 2, AstStyledLabel.StyleRange.builder()
                .fg(ThemeManager.getCurrent().getDanger()).bold().build());
        l2.addStyleRange(11, 9, AstStyledLabel.StyleRange.builder()
                .bg(ThemeManager.getCurrent().getWarning()).build());
        p.add(section("富文本区间（fg / bg / 粗体 / 下划线）",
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
        AstStyledLabel a = new AstStyledLabel("Swing Element UI — 组件总览");
        a.addStyleRange(0, 16, AstStyledLabel.StyleRange.builder()
                .fg(ThemeManager.getCurrent().getPrimary()).bold().build());
        AstStyledLabel b = new AstStyledLabel("警告：磁盘空间不足");
        b.addStyleRange(0, 2, AstStyledLabel.StyleRange.builder()
                .fg(ThemeManager.getCurrent().getDanger()).bold().build());
        u.add(a);
        u.add(b);
        return u;
    }

    private static JComponent demoTag() {
        JPanel p = vstack();
        p.add(section("五种类型 + plain 效果",
                row(null, new AstTag("Primary", AstTag.PRIMARY, false),
                    new AstTag("Success", AstTag.SUCCESS, false),
                    new AstTag("Warning", AstTag.WARNING, false),
                    new AstTag("Danger", AstTag.DANGER, false),
                    new AstTag("Info", AstTag.INFO, false))
        ));
        AstTag plain = new AstTag("Plain", AstTag.PRIMARY, false);
        plain.setEffect(AstTag.EFFECT_PLAIN);
        AstTag closable = new AstTag("可关闭", AstTag.DANGER, true);
        AstTag disabled = new AstTag("禁用", AstTag.INFO, false);
        disabled.setEnabled(false);
        p.add(section("plain / closable / 禁用",
                row(null, plain, closable, disabled)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstTag("档位标签", AstTag.PRIMARY, false)));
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
        String[] closableNames = {"主轴-01", "主轴-03", "转台-02"};
        for (int i = 0; i < closableNames.length; i++) {
            final AstTag ct = new AstTag(closableNames[i], AstTag.PRIMARY, true);
            ct.setOnClosed(new Runnable() {
                public void run() {
                    tagHost.remove(ct);
                    tagHost.revalidate();
                    tagHost.repaint();
                    tagEcho.setText("已下挂标签：" + ct.getText() + "（setOnClosed 回调移除本体）");
                }
            });
            tagHost.add(ct);
        }
        AstTag light = new AstTag("EFFECT_LIGHT", AstTag.SUCCESS, false);
        light.setEffect(AstTag.EFFECT_LIGHT);   // 默认效果显式声明：浅彩底 + 同系描边
        tagHost.add(light);
        p.add(section("可关闭标签 + setOnClosed 回显（关闭动画完成后回调）",
                ShowcaseSections.interactionArea("点标签行尾 × 关闭，setOnClosed 回调回显最近关闭项",
                    row(null, tagHost, tagEcho))
        ));
        return p;
    }

    /** 明暗对照单元（AstTag 页）：三类型 + plain 一行标签。 */
    private static JComponent tagCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstTag pl = new AstTag("Plain", AstTag.PRIMARY, false);
        pl.setEffect(AstTag.EFFECT_PLAIN);
        u.add(new AstTag("Primary", AstTag.PRIMARY, false));
        u.add(new AstTag("Success", AstTag.SUCCESS, false));
        u.add(new AstTag("Danger", AstTag.DANGER, false));
        u.add(pl);
        return u;
    }

    private static JComponent demoDivider() {
        JPanel p = vstack();
        p.add(section("水平分割线（文字左 / 中 / 右对齐）",
                row(null, fixed(new AstDivider(AstDivider.HORIZONTAL, "左对齐", AstDivider.ALIGN_LEFT), 280, 24)),
                row(null, fixed(new AstDivider(AstDivider.HORIZONTAL, "居中"), 280, 24)),
                row(null, fixed(new AstDivider(AstDivider.HORIZONTAL, "右对齐", AstDivider.ALIGN_RIGHT), 280, 24))
        ));
        p.add(section("垂直分割线",
                row(null, new AstButton("上一页"), new AstDivider(AstDivider.VERTICAL),
                    new AstButton("下一页"), new AstDivider(AstDivider.VERTICAL),
                    new AstButton("刷新"))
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
        AstDivider h = new AstDivider(AstDivider.HORIZONTAL, "居中");
        h.setBackground(ThemeManager.getCurrent().getFillBlank());
        u.add(fixed(h, 280, 24));
        u.add(new AstButton("上一页"));
        u.add(new AstDivider(AstDivider.VERTICAL));
        u.add(new AstButton("下一页"));
        return u;
    }

    private static JComponent demoCard() {
        JPanel p = vstack();
        AstCard simple = new AstCard("基础卡片");
        JPanel sc = new JPanel(new GridLayout(2, 1, 0, 4));
        sc.setOpaque(false);
        sc.add(lbl("近 30 天订单量 1,024 单"));
        sc.add(lbl("较上周增长 12%"));
        simple.setContent(sc);
        AstCard hover = new AstCard("Hover 阴影", true, AstCard.Shadow.HOVER);
        JPanel hc = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        hc.setOpaque(false);
        hc.add(new AstButton("操作", AstButton.PRIMARY, true));
        hc.add(new AstButton("详情", AstButton.DEFAULT, false));
        hover.setContent(hc);
        p.add(section("基础卡片 / hover 阴影卡片",
                row(null, fixed(simple, 260, 140), fixed(hover, 260, 140))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstCard 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstCard", new Supplier<JComponent>() {
            public JComponent get() { return cardCompareUnit(); }
        }));

        // ---- addHeaderAction 标题栏操作区（demo 补齐批 3）：标题行右侧追加
        //     操作按钮（可多次调用依序追加），动作回显到 interactionArea。
        AstCard device = new AstCard("CNC-07 设备概览");
        JPanel dc = new JPanel(new GridLayout(2, 1, 0, 4));
        dc.setOpaque(false);
        dc.add(lbl("当前程序：O0042 精铣"));
        dc.add(lbl("主轴负载 62% / 油温 41℃"));
        device.setContent(dc);
        final JLabel cardEcho = lbl(" ");
        AstButton refresh = new AstButton("刷新", AstButton.PRIMARY, false);
        refresh.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { cardEcho.setText("已刷新：负载 62% / 油温 41℃"); }
        });
        AstButton exportCard = new AstButton("导出", AstButton.DEFAULT, false);
        exportCard.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { cardEcho.setText("设备概览已导出 CSV"); }
        });
        device.addHeaderAction(refresh);
        device.addHeaderAction(exportCard);
        p.add(section("标题栏操作按钮区（addHeaderAction：刷新 / 导出）",
                ShowcaseSections.interactionArea("标题栏右侧操作按钮（addHeaderAction 追加），点击回显动作",
                    row(null, fixed(device, 300, 130), cardEcho))
        ));
        return p;
    }

    /** 明暗对照单元（AstCard 页）：带内容的基础卡片。 */
    private static JComponent cardCompareUnit() {
        AstCard card = new AstCard("基础卡片");
        JPanel cc = new JPanel(new GridLayout(2, 1, 0, 4));
        cc.setOpaque(false);
        cc.add(lbl("近 30 天订单量 1,024 单"));
        cc.add(lbl("较上周增长 12%"));
        card.setContent(cc);
        return fixed(card, 240, 110);
    }

    private static JComponent demoAvatar() {
        JPanel p = vstack();
        p.add(section("形状与尺寸（circle / square）",
                row(null, new AstAvatar('S', 48, AstAvatar.CIRCLE),
                    new AstAvatar(new Color(0x67C23A), "El", 48, AstAvatar.SQUARE),
                    new AstAvatar('U', 32, AstAvatar.CIRCLE),
                    new AstAvatar(new Color(0xE6A23C), "Admin", 64, AstAvatar.SQUARE))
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
        AstAvatar pic = new AstAvatar(new javax.swing.ImageIcon(face), 64, AstAvatar.CIRCLE);
        AstAvatar picBadge = new AstAvatar(new javax.swing.ImageIcon(face), 64, AstAvatar.SQUARE);
        picBadge.setBadgeCount(5);
        AstAvatar picDot = new AstAvatar(new javax.swing.ImageIcon(face), 48, AstAvatar.CIRCLE);
        picDot.setBadgeDot(true);
        p.add(section("图片头像（BufferedImage→ImageIcon）+ setBadgeCount / setBadgeDot",
                row(null, pic, lbl("纯图片"), picBadge, lbl("setBadgeCount(5)"),
                    picDot, lbl("setBadgeDot(true)"))
        ));
        return p;
    }

    /** 明暗对照单元（AstAvatar 页）：文字头像 / 色底头像两枚。 */
    private static JComponent avatarCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        u.add(new AstAvatar('S', 48, AstAvatar.CIRCLE));
        u.add(new AstAvatar(new Color(0x67C23A), "El", 48, AstAvatar.SQUARE));
        return u;
    }

    private static JComponent demoBadge() {
        JPanel p = vstack();
        AstBadge count = new AstBadge();
        count.setContent(new AstButton("评论"));
        count.setCount(12);
        AstBadge dot = new AstBadge();
        dot.setContent(new AstButton("消息"));
        dot.setDot(true);
        AstBadge overflow = new AstBadge();
        overflow.setContent(new AstButton("待办"));
        overflow.setMax(9);
        overflow.setCount(99);
        AstBadge avatarBadge = new AstBadge();
        avatarBadge.setContent(new AstAvatar('A', 48, AstAvatar.CIRCLE));
        avatarBadge.setCount(6);
        p.add(section("数字徽标 / 圆点徽标 / 超上限",
                row(null, count, dot, overflow, avatarBadge)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstBadge tierBadge = new AstBadge();
        tierBadge.setContent(new AstButton("档位"));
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
        p.add(section("setType 四色型（默认 DANGER，下方为其余四色）",
                row(null, badgeBoxes)
        ));
        return p;
    }

    /** 明暗对照单元（AstBadge 页）：数字徽标 / 圆点徽标。 */
    private static JComponent badgeCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        u.setOpaque(false);
        AstBadge cnt = new AstBadge();
        cnt.setContent(new AstButton("评论"));
        cnt.setCount(12);
        AstBadge dotB = new AstBadge();
        dotB.setContent(new AstButton("消息"));
        dotB.setDot(true);
        u.add(cnt);
        u.add(dotB);
        return u;
    }

    private static JComponent demoContainer() {
        JPanel p = vstack();
        AstContainer c = new AstContainer(AstContainer.HORIZONTAL);
        JLabel head = lbl("Header 页头");
        head.setHorizontalAlignment(SwingConstants.CENTER);
        c.setHeader(head);
        JLabel aside = lbl("Aside 侧栏");
        aside.setHorizontalAlignment(SwingConstants.CENTER);
        c.setAside(aside);
        JLabel main = lbl("Main 主内容区");
        main.setHorizontalAlignment(SwingConstants.CENTER);
        c.setMain(main);
        JLabel foot = lbl("Footer 页脚");
        foot.setHorizontalAlignment(SwingConstants.CENTER);
        c.setFooter(foot);
        p.add(section("布局容器（header / aside / main / footer）— 本展示页骨架即由它搭建",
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
        AstContainer unit = new AstContainer(AstContainer.HORIZONTAL);
        JLabel head = lbl("Header 页头");
        head.setHorizontalAlignment(SwingConstants.CENTER);
        unit.setHeader(head);
        JLabel aside = lbl("Aside 侧栏");
        aside.setHorizontalAlignment(SwingConstants.CENTER);
        unit.setAside(aside);
        JLabel main = lbl("Main 主内容区");
        main.setHorizontalAlignment(SwingConstants.CENTER);
        unit.setMain(main);
        JLabel foot = lbl("Footer 页脚");
        foot.setHorizontalAlignment(SwingConstants.CENTER);
        unit.setFooter(foot);
        return fixed(unit, 440, 180);
    }

    private static JComponent demoInput() {
        JPanel p = vstack();
        AstInput large = new AstInput("大号输入框");
        large.setSize(AstInput.SIZE_LARGE);
        large.setColumns(14);
        AstInput def = new AstInput("默认输入框");
        def.setColumns(14);
        AstInput small = new AstInput("小号输入框");
        small.setSize(AstInput.SIZE_SMALL);
        small.setColumns(14);
        AstInput pwd = new AstInput("请输入密码", AstInput.PASSWORD);
        pwd.setColumns(14);
        AstInput search = new AstInput("搜索关键词");
        search.setPrefixIcon(AstIcon.SEARCH);
        search.setColumns(14);
        AstInput disabled = new AstInput("禁用状态");
        disabled.setColumns(14);
        disabled.setEnabled(false);
        p.add(section("尺寸档位 / 密码 / 前缀图标",
                row(null, large, def, small),
                row(null, pwd, search, disabled)
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 / 明暗对照 / 交互演示 ----
        AstInput tierIn1 = new AstInput("档位输入甲");
        tierIn1.setColumns(12);
        AstInput tierIn2 = new AstInput("档位输入乙");
        tierIn2.setColumns(12);
        p.add(ShowcaseSections.sizeTierRow(tierIn1, tierIn2));
        p.add(ShowcaseSections.themeCompare("AstInput", new Supplier<JComponent>() {
            public JComponent get() { return inputCompareUnit(); }
        }));
        // AstInput 未暴露文档监听（顶部搜索框同款约束，见 pollSearch）：交互演示用按钮回显文本
        final AstInput liveInput = new AstInput("输入点什么…");
        liveInput.setColumns(12);
        final JLabel inputEcho = lbl("（尚未读取）");
        AstButton readBtn = new AstButton("读取内容");
        readBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                inputEcho.setText("内容：" + liveInput.getText());
            }
        });
        p.add(ShowcaseSections.interactionArea("输入文本后点「读取内容」回显（AstInput 未暴露文档监听）",
                row(null, liveInput, readBtn, inputEcho)));

        // ---- 输入建议候选：setSuggestions 候选集 + setShowSuggestionsOnFocus 聚焦即弹 ----
        AstInput suggest = new AstInput("输入工单号，如 WO-2609-018");
        suggest.setColumns(16);
        suggest.setSuggestions("WO-2609-018", "WO-2609-021", "WO-2609-023", "WO-2609-025");
        suggest.setShowSuggestionsOnFocus(true);
        p.add(section("输入建议（setSuggestions 候选集 · 聚焦/输入触发候选浮层）",
                row(null, suggest, lbl("聚焦即弹候选 · ↑↓ 选择 Enter 回写"))
        ));

        // ---- 长度限制 / 后缀图标 ----
        AstInput limited = new AstInput("最多 8 字符");
        limited.setColumns(12);
        limited.setMaxLength(8);
        AstInput suffixed = new AstInput("工艺参数设定值");
        suffixed.setColumns(12);
        suffixed.setSuffixIcon(AstIcon.SETTING);
        p.add(section("长度限制与后缀图标（setMaxLength / setSuffixIcon）",
                row(null, limited, lbl("超出 8 字符被拦截"), suffixed, lbl("后缀 SETTING 图标"))
        ));

        // ---- 复合型输入框：框内嵌前缀/后缀组件 ----
        AstInput site = new AstInput("swelement-ui");
        site.setColumns(12);
        site.setPrefixComponent(new JLabel("http://"));
        AstInput qty = new AstInput("480");
        qty.setColumns(8);
        qty.setSuffixComponent(new JLabel(" 件"));
        p.add(section("复合输入框（setPrefixComponent / setSuffixComponent 框内嵌组件）",
                row(null, site, lbl("前缀 http://"), qty, lbl("后缀 单位"))
        ));
        return p;
    }

    /** 明暗对照单元（AstInput 页）：默认 / 禁用两枚输入框。 */
    private static JComponent inputCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstInput a = new AstInput("请输入内容");
        a.setColumns(12);
        AstInput d = new AstInput("禁用状态");
        d.setColumns(12);
        d.setEnabled(false);
        u.add(a);
        u.add(d);
        return u;
    }

    private static JComponent demoTextArea() {
        JPanel p = vstack();
        AstTextArea disabled = new AstTextArea("禁用状态", 4, 20);
        disabled.setEnabled(false);
        p.add(section("多行文本（正常 / 禁用）",
                row(null, new AstTextArea("请输入多行内容", 4, 24), fixed(disabled, 240, 90))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstTextArea("档位文本域", 2, 18)));
        p.add(ShowcaseSections.themeCompare("AstTextArea", new Supplier<JComponent>() {
            public JComponent get() { return textAreaCompareUnit(); }
        }));

        // ---- 失败态：setInvalid 红框（表单校验未通过时的视觉口径）----
        AstTextArea bad = new AstTextArea("不良原因描述：密封面划伤，长度超差……", 3, 18);
        bad.setInvalid(true);
        p.add(section("校验失败态（setInvalid 红框）",
                row(null, bad, lbl("红框 = 表单校验未通过"))
        ));
        return p;
    }

    /** 明暗对照单元（AstTextArea 页）：正常 / 禁用两枚文本域。 */
    private static JComponent textAreaCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstTextArea d = new AstTextArea("禁用状态", 3, 14);
        d.setEnabled(false);
        u.add(new AstTextArea("请输入多行内容", 3, 14));
        u.add(d);
        return u;
    }

    private static JComponent demoFloatField() {
        JPanel p = vstack();
        AstFloatField f1 = new AstFloatField("用户名");
        f1.setText("element");
        p.add(section("浮动标签输入（聚焦/有值时标签上浮）",
                row(null, f1, new AstFloatField("请输入邮箱"))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstFloatField("档位输入")));
        p.add(ShowcaseSections.themeCompare("AstFloatField", new Supplier<JComponent>() {
            public JComponent get() { return floatFieldCompareUnit(); }
        }));

        // ---- 前导图标 / 禁用态 / 错误文案态 ----
        AstFloatField scan = new AstFloatField("扫码录入 SN 码");
        scan.setLeadingIcon(AstIcon.Type.SEARCH);
        AstFloatField lock = new AstFloatField("只读字段（禁用）");
        lock.setText("WO-2609-018");
        lock.setEnabled(false);
        p.add(section("前导图标与禁用态（setLeadingIcon / setEnabled）",
                row(null, scan, lock, lbl("禁用后不可编辑"))
        ));
        final AstFloatField voltage = new AstFloatField("电压偏差（V）");
        voltage.setText("380.5");
        AstButton markErr = new AstButton("标记超差");
        markErr.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                voltage.setError("超出允差 ±0.5V，请复测后录入");
            }
        });
        AstButton clearErr = new AstButton("清除错误");
        clearErr.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { voltage.clearError(); }
        });
        p.add(section("错误文案态（setError / clearError）",
                ShowcaseSections.interactionArea("setError 标注错误文案，clearError 恢复",
                    row(null, voltage, markErr, clearErr))
        ));
        return p;
    }

    /** 明暗对照单元（AstFloatField 页）：有值 / 空占位两枚。 */
    private static JComponent floatFieldCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstFloatField f = new AstFloatField("用户名");
        f.setText("element");
        u.add(f);
        u.add(new AstFloatField("请输入邮箱"));
        return u;
    }

    private static JComponent demoInputNumber() {
        JPanel p = vstack();
        AstInputNumber n1 = new AstInputNumber(0, 100, 1, 10);
        AstInputNumber n2 = new AstInputNumber(0, 10, 0.1, 1.5, 1);
        AstInputNumber n3 = new AstInputNumber(0, 100, 1, 0);
        n3.setEnabled(false);
        p.add(section("数字输入（步进 / 精度 / 禁用）",
                row(null, n1, n2, n3, lbl("min=0 max=100 step=1 · 精度 1 位小数 · 禁用"))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstInputNumber(0, 100, 1, 10)));
        p.add(ShowcaseSections.themeCompare("AstInputNumber", new Supplier<JComponent>() {
            public JComponent get() { return inputNumberCompareUnit(); }
        }));
        // setValueListener 值变化监听：步进/提交即时回显
        final AstInputNumber liveNum = new AstInputNumber(0, 100, 1, 10);
        final JLabel numEcho = lbl("当前值：10.0");
        liveNum.setValueListener(new java.util.function.Consumer<Double>() {
            public void accept(Double v) { numEcho.setText("当前值：" + v); }
        });
        p.add(ShowcaseSections.interactionArea("步进或输入提交后 setValueListener 实时回显",
                row(null, liveNum, numEcho)));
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
        AstSelect single = new AstSelect(new String[]{"北京", "上海", "广州", "深圳"});
        single.setSelectedValue("上海");
        p.add(section("单选（默认选中）",
                row(null, single, lbl("← 点击展开下拉"))
        ));
        AstSelect multi = new AstSelect(true, true);
        multi.addOption(new AstSelect.Option("Java", "java"));
        multi.addOption(new AstSelect.Option("Kotlin", "kotlin"));
        multi.addOption(new AstSelect.Option("Groovy", "groovy", null, true));
        multi.addOption(new AstSelect.Option("Scala", "scala"));
        p.add(section("多选 + 可过滤 + 禁用项",
                row(null, multi)
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 / 明暗对照 / 交互演示 ----
        p.add(ShowcaseSections.sizeTierRow(new AstSelect(new String[]{"北京", "上海", "广州"})));
        p.add(ShowcaseSections.themeCompare("AstSelect", new Supplier<JComponent>() {
            public JComponent get() { return selectCompareUnit(); }
        }));
        // AstSelect 未暴露选择监听：交互演示用按钮回显选中值
        final AstSelect liveSel = new AstSelect(new String[]{"春", "夏", "秋", "冬"});
        final JLabel selEcho = lbl("（尚未读取）");
        AstButton selBtn = new AstButton("读取选中");
        selBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                selEcho.setText("选中：" + liveSel.getSelectedValue());
            }
        });
        p.add(ShowcaseSections.interactionArea("选择后点「读取选中」回显（AstSelect 未暴露选择监听）",
                row(null, liveSel, selBtn, selEcho)));

        // ---- Option 分组：第 3 参 group 作为下拉分组标题（4 参构造，第 4 参 = 禁用）----
        AstSelect grouped = new AstSelect(false, false);
        grouped.addOption(new AstSelect.Option("加工中心 MC-500", "mc500", "机加工段", false));
        grouped.addOption(new AstSelect.Option("数控车床 CK-6140", "ck6140", "机加工段", false));
        grouped.addOption(new AstSelect.Option("三坐标测量机", "cmm", "检测工段", false));
        grouped.addOption(new AstSelect.Option("影像仪（维保中）", "vision", "检测工段", true));
        grouped.addOption(new AstSelect.Option("AGV 转运车 01", "agv01", "物流工段", false));
        p.add(section("选项分组（Option 第 3 参 group · 下拉分组标题）",
                row(null, grouped, lbl("下拉按工段分组 · 维保中为禁用项"))
        ));
        return p;
    }

    /** 明暗对照单元（AstSelect 页）：单选默认值 + 多选两枚。 */
    private static JComponent selectCompareUnit() {
        JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        u.setOpaque(false);
        AstSelect a = new AstSelect(new String[]{"北京", "上海", "广州", "深圳"});
        a.setSelectedValue("上海");
        AstSelect b = new AstSelect(true, true);
        b.addOption(new AstSelect.Option("Java", "java"));
        b.addOption(new AstSelect.Option("Kotlin", "kotlin"));
        u.add(a);
        u.add(b);
        return u;
    }

    private static JComponent demoAutoComplete() {
        JPanel p = vstack();
        AstInput input = new AstInput("请输入框架名");
        input.setColumns(18);
        AstAutoComplete ac = new AstAutoComplete(input);
        ac.setSuggestions("Swing", "SWT", "JavaFX", "Element UI", "Element Plus", "FlatLaf");
        ac.addCompletionListener(new java.util.function.Consumer<String>() {
            public void accept(String v) { System.out.println("[ComponentShowcase] AutoComplete 选中: " + v); }
        });
        p.add(section("自动补全（输入触发候选浮层，↑↓ 选择 Enter 回写）",
                row(null, ac)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstInput tierAcInput = new AstInput("档位自动补全");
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
        AstInput in = new AstInput("请输入框架名");
        in.setColumns(16);
        AstAutoComplete ac = new AstAutoComplete(in);
        ac.setSuggestions("Swing", "SWT", "JavaFX", "Element UI");
        u.add(ac);
        return u;
    }

    private static JComponent demoCheckbox() {
        JPanel p = vstack();
        AstCheckbox c1 = new AstCheckbox("备选项");
        AstCheckbox c2 = new AstCheckbox("选中项");
        c2.setSelected(true);
        AstCheckbox c3 = new AstCheckbox("禁用");
        c3.setEnabled(false);
        AstCheckbox c4 = new AstCheckbox("按钮样式");
        c4.setButtonStyle(true);
        AstCheckbox c5 = new AstCheckbox("按钮选中");
        c5.setButtonStyle(true);
        c5.setSelected(true);
        p.add(section("多选框（选中 / 未选 / 禁用 / 按钮样式）",
                row(null, c1, c2, c3, c4, c5)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstCheckbox tierCb = new AstCheckbox("档位多选");
        AstCheckbox tierCbBtn = new AstCheckbox("按钮档位");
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
        AstCheckbox sel = new AstCheckbox("选中项");
        sel.setSelected(true);
        AstCheckbox dis = new AstCheckbox("禁用");
        dis.setEnabled(false);
        AstCheckbox btn = new AstCheckbox("按钮样式");
        btn.setButtonStyle(true);
        u.add(new AstCheckbox("备选项"));
        u.add(sel);
        u.add(dis);
        u.add(btn);
        return u;
    }

    private static JComponent demoRadio() {
        JPanel p = vstack();
        AstRadio.Group g1 = new AstRadio.Group();
        AstRadio r1 = new AstRadio("上海");
        AstRadio r2 = new AstRadio("北京");
        AstRadio r3 = new AstRadio("广州");
        r2.setSelected(true);
        g1.add(r1);
        g1.add(r2);
        g1.add(r3);
        p.add(section("单选组（Group 互斥）",
                row(null, r1, r2, r3)
        ));
        AstRadio.Group g2 = new AstRadio.Group();
        AstRadio b1 = new AstRadio("日");
        AstRadio b2 = new AstRadio("周");
        AstRadio b3 = new AstRadio("月");
        b1.setButtonStyle(true);
        b2.setButtonStyle(true);
        b3.setButtonStyle(true);
        b2.setSelected(true);
        g2.add(b1);
        g2.add(b2);
        g2.add(b3);
        p.add(section("按钮样式单选组",
                row(null, b1, b2, b3)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstRadio tierR1 = new AstRadio("档位甲");
        AstRadio tierR2 = new AstRadio("档位乙");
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
        AstRadio r1 = new AstRadio("上海");
        AstRadio r2 = new AstRadio("北京");
        r2.setSelected(true);
        u.add(r1);
        u.add(r2);
        AstRadio b1 = new AstRadio("日");
        AstRadio b2 = new AstRadio("周");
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
        p.add(section("三态复选（未选 / 半选 / 全选）",
                row(null, t1, lbl("未选"), t2, lbl("半选"), t3, lbl("全选"))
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
        p.add(section("开关（开 / 关 / 禁用 / 可拖拽）",
                row(null, on, lbl("开"), off, lbl("关"), dis, lbl("禁用"), drag, lbl("可拖拽"))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstSwitch 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstSwitch", new Supplier<JComponent>() {
            public JComponent get() { return switchCompareUnit(); }
        }));

        // ---- addItemListener 状态回显：MES 设备启停开关 ----
        final AstSwitch pump = new AstSwitch();
        final JLabel swEcho = lbl("当前状态：已停机");
        pump.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                swEcho.setText(pump.isSelected() ? "当前状态：运行中" : "当前状态：已停机");
            }
        });
        p.add(ShowcaseSections.interactionArea("切换冷却泵开关，addItemListener 实时回显状态",
                row(null, pump, lbl("冷却泵"), swEcho)));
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
        p.add(section("滑块（正常 / 禁用）",
                row(null, fixed(s1, 220, 36), fixed(s2, 220, 36), lbl("0–100"))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstSlider 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstSlider", new Supplier<JComponent>() {
            public JComponent get() { return sliderCompareUnit(); }
        }));

        // ---- addChangeListener 拖动回显：高频回调只 setText，不做布局 ----
        final AstSlider liveSlider = new AstSlider(0, 100, 40);
        final JLabel sliderEcho = lbl("送丝速度：40");
        liveSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent e) {
                sliderEcho.setText("送丝速度：" + liveSlider.getValue());
            }
        });
        p.add(ShowcaseSections.interactionArea("拖动滑块，addChangeListener 实时回显（高频回调轻量刷新）",
                row(null, fixed(liveSlider, 220, 36), sliderEcho)));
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
        p.add(section("评分（整数 / 半星 / 只读 / 大号）",
                row(null, r1, r2, r3, lbl("只读"), r4, lbl("大号"))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstRate()));
        p.add(ShowcaseSections.themeCompare("AstRate", new Supplier<JComponent>() {
            public JComponent get() { return rateCompareUnit(); }
        }));

        // ---- setValueListener 评分回显 ----
        final AstRate liveRate = new AstRate(5, true, 0f);
        final JLabel rateEcho = lbl("当前评分：0.0");
        liveRate.setValueListener(new java.util.function.Consumer<Float>() {
            public void accept(Float v) { rateEcho.setText("当前评分：" + v); }
        });
        p.add(ShowcaseSections.interactionArea("点选星级，setValueListener 实时回显（半星粒度）",
                row(null, liveRate, rateEcho)));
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
        p.add(section("日期选择（默认 / 带初值 / 小号）",
                row(null, d1, d2, d3, lbl("← 点击展开日历面板"))
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 / 明暗对照 / 交互演示 ----
        p.add(ShowcaseSections.sizeTierRow(new AstDatePicker()));
        p.add(ShowcaseSections.themeCompare("AstDatePicker", new Supplier<JComponent>() {
            public JComponent get() { return datePickerCompareUnit(); }
        }));
        final JLabel dateEcho = lbl("（尚未选择）");
        AstDatePicker liveDp = new AstDatePicker();
        liveDp.setDateChangeListener(new java.util.function.Consumer<LocalDate>() {
            public void accept(LocalDate d) { dateEcho.setText("已选：" + d); }
        });
        p.add(ShowcaseSections.interactionArea("点击展开日历选择日期，监听器实时回显",
                row(null, liveDp, dateEcho)));

        // ---- 区间选择：setRangeMode 开关（开 = 起止两端日期）----
        final AstDatePicker rangeDp = new AstDatePicker();
        final AstSwitch rangeOn = new AstSwitch();
        rangeOn.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                rangeDp.setRangeMode(rangeOn.isSelected());
            }
        });
        p.add(section("区间选择（setRangeMode 起止两端）",
                row(null, rangeDp, rangeOn, lbl("开 = 区间模式，先选起日后选止日"))
        ));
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
        p.add(section("时间选择（含秒 / 不含秒）",
                row(null, new AstTimePicker(true), new AstTimePicker(false),
                    lbl("← 点击展开时间列表"))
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
        final JLabel tpEcho = lbl("（尚未选时）");
        liveTp.setTimeChangeListener(new java.util.function.Consumer<int[]>() {
            public void accept(int[] hms) {
                tpEcho.setText(String.format("已选 %02d:%02d:%02d", hms[0], hms[1], hms[2]));
            }
        });
        p.add(section("区间模式（setRangeMode + setTimeRange 白班 08:00:00–17:30:00）",
                row(null, shiftTp, tpRangeOn, lbl("开 = 区间两端预置白班时段")),
                ShowcaseSections.interactionArea("点选时/分/秒列块后 setTimeChangeListener 实时回显",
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
        p.add(section("日历面板（默认选中今天）",
                row(null, cal)
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstCalendar 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstCalendar", new Supplier<JComponent>() {
            public JComponent get() { return calendarCompareUnit(); }
        }));

        // ---- setDateListener 点选回显：int[] = {年, 月(0 起), 日} ----
        final JLabel calEcho = lbl("（尚未点选日期）");
        cal.setDateListener(new java.util.function.Consumer<int[]>() {
            public void accept(int[] ymd) {
                calEcho.setText(String.format("点选日期：%d-%02d-%02d", ymd[0], ymd[1] + 1, ymd[2]));
            }
        });
        p.add(ShowcaseSections.interactionArea("在上方日历点选任意日期，setDateListener 实时回显",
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
        AstCascader.Option east = new AstCascader.Option("华东");
        AstCascader.Option sh = new AstCascader.Option("上海");
        sh.addChild(new AstCascader.Option("浦东新区"));
        sh.addChild(new AstCascader.Option("徐汇区"));
        east.addChild(sh);
        east.addChild(new AstCascader.Option("杭州"));
        AstCascader.Option south = new AstCascader.Option("华南");
        AstCascader.Option gz = new AstCascader.Option("广州");
        gz.addChild(new AstCascader.Option("天河区"));
        south.addChild(gz);
        south.addChild(new AstCascader.Option("深圳"));
        List<AstCascader.Option> opts = new ArrayList<AstCascader.Option>();
        opts.add(east);
        opts.add(south);
        p.add(section("级联选择（三级）",
                row(null, new AstCascader(opts, 3), lbl("← 逐级点选"))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstCascader(cascaderSampleOptions(), 3)));
        p.add(ShowcaseSections.themeCompare("AstCascader", new Supplier<JComponent>() {
            public JComponent get() { return cascaderCompareUnit(); }
        }));

        // ---- 多选级联 + 选择监听：叶级勾选多路径，路径实时回显 ----
        final AstCascader multiCas = new AstCascader(cascaderSampleOptions(), 3);
        multiCas.setMultiple(true);
        final JLabel casEcho = lbl("（尚未勾选）");
        multiCas.setSelectionListener(new java.util.function.Consumer<List<String>>() {
            public void accept(List<String> path) {
                StringBuilder sb = new StringBuilder("最近勾选路径：");
                for (int i = 0; i < path.size(); i++) {
                    if (i > 0) sb.append(" / ");
                    sb.append(path.get(i));
                }
                casEcho.setText(sb.toString());
            }
        });
        p.add(ShowcaseSections.interactionArea("setMultiple 多选级联 · 叶级勾选触发 setSelectionListener 回显",
                row(null, multiCas, casEcho)));
        return p;
    }

    /** 级联样例数据（华东/华南两级树）：档位行与对照单元各自新建，避免共享 Option 树。 */
    private static List<AstCascader.Option> cascaderSampleOptions() {
        AstCascader.Option east = new AstCascader.Option("华东");
        AstCascader.Option sh = new AstCascader.Option("上海");
        sh.addChild(new AstCascader.Option("浦东新区"));
        east.addChild(sh);
        east.addChild(new AstCascader.Option("杭州"));
        AstCascader.Option south = new AstCascader.Option("华南");
        AstCascader.Option gz = new AstCascader.Option("广州");
        gz.addChild(new AstCascader.Option("天河区"));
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

    private static JComponent demoTransfer() {
        JPanel p = vstack();
        List<AstTransfer.Item> items = new ArrayList<AstTransfer.Item>();
        String[] names = {"设计稿", "需求文档", "接口定义", "单元测试", "部署脚本", "监控面板"};
        for (int i = 0; i < names.length; i++) items.add(new AstTransfer.Item("k" + i, names[i]));
        AstTransfer tr = new AstTransfer(items);
        tr.setTitles("全部条目", "已选条目");
        tr.setFilterable(true);
        tr.setSelectedKeys(Arrays.asList("k0", "k2"));
        p.add(section("穿梭框（可过滤 + 预选）",
                row(null, tr)
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstTransfer(transferSampleItems())));
        p.add(ShowcaseSections.themeCompare("AstTransfer", new Supplier<JComponent>() {
            public JComponent get() { return transferCompareUnit(); }
        }));

        // ---- setChangeListener 穿梭结果回显：回调只做轻量文本拼接 ----
        final AstTransfer liveTr = new AstTransfer(transferSampleItems());
        liveTr.setTitles("待检项", "本次点检项");
        final JLabel trEcho = lbl("已选 0 项");
        liveTr.setChangeListener(new java.util.function.Consumer<List<AstTransfer.Item>>() {
            public void accept(List<AstTransfer.Item> items) {
                trEcho.setText("已选 " + items.size() + " 项");
            }
        });
        p.add(ShowcaseSections.interactionArea("左右穿梭条目，setChangeListener 实时回显已选数",
                row(null, liveTr, trEcho)));
        return p;
    }

    /** 穿梭框样例数据：档位行与对照单元各自新建，避免共享 Item 列表。 */
    private static List<AstTransfer.Item> transferSampleItems() {
        List<AstTransfer.Item> items = new ArrayList<AstTransfer.Item>();
        String[] names = {"设计稿", "需求文档", "接口定义", "单元测试", "部署脚本", "监控面板"};
        for (int i = 0; i < names.length; i++) items.add(new AstTransfer.Item("k" + i, names[i]));
        return items;
    }

    /** 明暗对照单元（AstTransfer 页）：可过滤 + 预选两列。 */
    private static JComponent transferCompareUnit() {
        AstTransfer tr = new AstTransfer(transferSampleItems());
        tr.setTitles("全部条目", "已选条目");
        tr.setFilterable(true);
        tr.setSelectedKeys(Arrays.asList("k0", "k2"));
        return tr;
    }

    private static JComponent demoForm() {
        JPanel p = vstack();
        final AstForm form = new AstForm();
        AstInput username = new AstInput("请输入用户名");
        username.setColumns(16);
        form.addField("用户名", username, new AstForm.RequiredRule(), new AstForm.MinLengthRule(3));
        AstInput email = new AstInput("请输入邮箱");
        email.setColumns(16);
        form.addField("邮箱", email, new AstForm.RequiredRule(), new AstForm.EmailRule());
        final JLabel echo = lbl("点击「校验」查看结果");
        AstButton validate = new AstButton("校验", AstButton.PRIMARY, false);
        validate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                echo.setText(form.validateForm() ? "校验通过" : "校验失败：" + form.getErrors());
            }
        });
        p.add(section("表单 + 校验规则（必填 / 最小长度 / 邮箱）",
                row(null, form, validate, echo)
        ));

        // ---- 标签位置三态 + 一键还原：setLabelPosition(POS_*) / reset ----
        final AstSegmented posSeg = new AstSegmented();
        posSeg.addItem("左");
        posSeg.addItem("上");
        posSeg.addItem("右");
        posSeg.setSelectedIndex(0);
        posSeg.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int index) {
                form.setLabelPosition(index == 0 ? AstForm.POS_LEFT
                        : index == 1 ? AstForm.POS_TOP : AstForm.POS_RIGHT);
            }
        });
        AstButton resetBtn = new AstButton("一键还原");
        resetBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { form.reset(); }
        });
        p.add(section("标签位置与一键还原（setLabelPosition 左/上/右 · reset）",
                row(null, posSeg, resetBtn, lbl("切换标签位置 · 还原初始值并清除错误"))
        ));

        // ---- 三种校验规则：MaxLengthRule / RegexRule / TypeRule（报工录入样本）----
        final AstForm report = new AstForm();
        AstInput wo = new AstInput("如 WO-2609-018");
        wo.setColumns(14);
        report.addField("工单号", wo, new AstForm.RequiredRule(),
                new AstForm.RegexRule("^WO-\\d{4}-\\d{3}$", "工单号须为 WO-XXXX-XXX（4 位年月 + 3 位流水）"));
        AstInput param = new AstInput("如 OP40-CD8");
        param.setColumns(14);
        report.addField("工艺参数代码", param, new AstForm.MaxLengthRule(8));
        AstInput qtyIn = new AstInput("如 480");
        qtyIn.setColumns(14);
        report.addField("报工数量", qtyIn, new AstForm.TypeRule(AstForm.TypeRule.Kind.NUMBER));
        AstInput dateIn = new AstInput("如 2026-09-26");
        dateIn.setColumns(14);
        report.addField("报工日期", dateIn, new AstForm.TypeRule(AstForm.TypeRule.Kind.DATE));
        final JLabel ruleEcho = lbl("点击「校验报工」查看三种规则结果");
        AstButton ruleBtn = new AstButton("校验报工", AstButton.PRIMARY, false);
        ruleBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                ruleEcho.setText(report.validateForm() ? "报工校验通过"
                        : "校验失败：" + report.getErrors());
            }
        });
        p.add(section("校验规则（MaxLengthRule / RegexRule / TypeRule 报工录入）",
                row(null, report, ruleBtn, ruleEcho)
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 + 明暗对照
        //     （交互演示省略：上方表单已带「校验」按钮与结果回显）----
        AstForm tierForm = new AstForm();
        AstInput tierUser = new AstInput("请输入用户名");
        tierUser.setColumns(14);
        tierForm.addField("用户名", tierUser, new AstForm.RequiredRule());
        p.add(ShowcaseSections.sizeTierRow(tierForm));
        p.add(ShowcaseSections.themeCompare("AstForm", new Supplier<JComponent>() {
            public JComponent get() { return formCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstForm 页）：单字段表单 + 必填规则。 */
    private static JComponent formCompareUnit() {
        AstForm f = new AstForm();
        AstInput user = new AstInput("请输入用户名");
        user.setColumns(14);
        f.addField("用户名", user, new AstForm.RequiredRule());
        return f;
    }

    private static JComponent demoTable() {
        JPanel p = vstack();

        // ---- 基础数据表：单击选中 / 列头排序 / 双击单元格编辑（2.0 语义）----
        // 表宽/列宽放大到页面可用宽（用户反馈 2026-09-27「明明还有空间，却以较小宽度省略文本」）：
        // 容器宽 860 ≈ 页面内容宽 948 减 section 内距后的可用级，列宽总和 856 相应加大，
        // 文字完整展示优先（列总和留 4px 余量防边缘 1px 横向滚动条）。下同。
        AstTable table = new AstTable(new AstTableColumn[]{
                new AstTableColumn("姓名", 240),
                new AstTableColumn("工号", 140, AstTable.Align.CENTER),
                new AstTableColumn("部门", 256),
                new AstTableColumn("入职日期", 220, AstTable.Align.CENTER),
        });
        String[] depts = {"平台研发", "业务中台", "基础架构", "质量保障"};
        for (int i = 1; i <= 6; i++) {
            table.addRow("员工" + i, 1000 + i, depts[i % depts.length], "2023-0" + (i % 9 + 1) + "-15");
        }
        fixed(table, 860, 190);
        p.add(section("基础数据表（4 列 × 6 行 · 单击选中 / 列头排序 / 双击单元格编辑）",
                row(null, table, lbl("编辑提交写覆盖层并标脏（见下方脏行区），Esc 取消"))
        ));

        // ---- 列筛选 + 空状态：setFilter 按列包含匹配；筛到 0 行时 setEmptyComponent 显示于视口中央 ----
        final AstTable wo = new AstTable(new AstTableColumn[]{
                new AstTableColumn("工单号", 256),
                new AstTableColumn("产线", 220, AstTable.Align.CENTER),
                new AstTableColumn("计划数量", 200, AstTable.Align.RIGHT),
                new AstTableColumn("不良数", 180, AstTable.Align.RIGHT),
        });
        final List<Object[]> woData = new ArrayList<Object[]>();
        woData.add(new Object[]{"WO-2609-018", "S2 缸体线", 480, 4});
        woData.add(new Object[]{"WO-2609-019", "S1 缸盖线", 240, 2});
        woData.add(new Object[]{"WO-2609-021", "S2 缸体线", 120, 1});
        woData.add(new Object[]{"WO-2609-023", "S3 曲轴线", 360, 9});
        woData.add(new Object[]{"WO-2609-025", "S1 缸盖线", 300, 3});
        woData.add(new Object[]{"WO-2609-027", "S2 缸体线", 200, 5});
        wo.setRows(woData);
        wo.setEmptyComponent(new AstEmpty("无匹配工单（筛选无结果）"));
        fixed(wo, 860, 235);
        final JLabel filterEcho = lbl("输入产线子串应用筛选；表头漏斗图标可逐列筛选（窄列隐藏入口）");
        final AstInput lineQuery = new AstInput("如：S2 / 缸盖");
        lineQuery.setColumns(12);
        AstButton applyFilter = new AstButton("应用筛选", AstButton.PRIMARY, false);
        applyFilter.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                String q = lineQuery.getText().trim();
                wo.setFilter(1, q);   // 空查询 = 清除该列条件（内核既有语义）
                filterEcho.setText(q.isEmpty()
                        ? "查询为空：该列筛选已清除，可见 " + wo.getRowCount() + "/6 行"
                        : "产线包含「" + q + "」：可见 " + wo.getRowCount()
                                + "/6 行（筛到 0 行触发空状态显示）");
            }
        });
        AstButton clearFilterBtn = new AstButton("清除筛选");
        clearFilterBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                wo.clearFilter();
                filterEcho.setText("已 clearFilter：可见 " + wo.getRowCount() + "/6 行（空状态随之退场）");
            }
        });
        p.add(section("列筛选与空状态（setFilter / clearFilter / setEmptyComponent）",
                ShowcaseSections.interactionArea("setFilter 为无障碍路径（多列 AND · 列包含匹配）；筛到 0 行时 AstEmpty 居中显示",
                    row(null, wo),
                    row("产线筛选：", lineQuery, applyFilter, clearFilterBtn, filterEcho))
        ));

        // ---- 导出与复制：toTsv / copyTsvToClipboard / exportCsv 均按当前视图（排序 + 筛选后） ----
        final JLabel exportEcho = lbl("导出取值编辑覆盖层优先（所见即所得）；展开详情/合计行不参与");
        AstButton copyTsv = new AstButton("复制 TSV", AstButton.PRIMARY, false);
        copyTsv.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                wo.copyTsvToClipboard();
                exportEcho.setText("已复制 " + wo.getRowCount() + " 行 × " + wo.getColumnCount()
                        + " 列 TSV 到剪贴板（Excel 可直接粘贴）");
            }
        });
        AstButton previewTsv = new AstButton("预览 TSV");
        previewTsv.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                String tsv = wo.toTsv();   // \t 分列、\r\n 分行，首行为叶子列标题
                exportEcho.setText("TSV 共 " + (tsv.split("\r\n").length - 1) + " 数据行 + 表头；首行："
                        + tsv.substring(0, tsv.indexOf('\r')));
            }
        });
        AstButton exportCsvBtn = new AstButton("导出 CSV 文件");
        exportCsvBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                try {
                    File csv = tempSampleFile("工单导出.csv", 8);   // 已存在的目标文件，exportCsv 覆写
                    wo.exportCsv(csv);
                    exportEcho.setText("已导出 " + wo.getRowCount() + " 行 CSV（RFC 4180 · UTF-8 带 BOM）→ "
                            + csv.getName());
                } catch (IOException ex) {
                    exportEcho.setText("导出失败：" + ex.getMessage());
                }
            }
        });
        p.add(section("导出与复制（toTsv / copyTsvToClipboard / exportCsv · 导出当前视图）",
                row(null, copyTsv, previewTsv, exportCsvBtn, exportEcho)
        ));

        // ---- 表尾合计行：SUM / AVG / COUNT 三聚合器注册（独立表尾组件，token 取色）----
        final AstTable sum = new AstTable(new AstTableColumn[]{
                new AstTableColumn("产品", 256),
                new AstTableColumn("计划数量", 200, AstTable.Align.RIGHT),
                new AstTableColumn("不良数", 200, AstTable.Align.RIGHT),
                new AstTableColumn("返修数", 200, AstTable.Align.RIGHT),
        });
        sum.addRow("变速箱壳体", 480, 4, 1);
        sum.addRow("轮毂端盖", 240, 2, 0);
        sum.addRow("转向节", 120, 1, 0);
        sum.addRow("曲轴", 360, 9, 2);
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
        p.add(section("表尾合计行（SUM 求和 / AVG 平均 / COUNT 计数 · setSummary / clearSummary）",
                row(null, sum),
                row(null, lbl("合计"), summaryOn,
                    lbl("产品=COUNT 4 · 计划数量=SUM 1200 · 不良数=AVG 4.0 · 返修数=SUM 3"))
        ));

        // ---- 合并单元格 + 行状态：setSpan 行/列合并（渲染语义）与 setRowStatus 整行着色 ----
        final AstTable plan = new AstTable(new AstTableColumn[]{
                new AstTableColumn("产线", 200),
                new AstTableColumn("工单号", 220),
                new AstTableColumn("工艺路线", 316),
                new AstTableColumn("数量", 120, AstTable.Align.RIGHT),
        });
        final List<Object[]> planData = new ArrayList<Object[]>();
        planData.add(new Object[]{"S2 缸体线", "WO-2609-018", "OP10→OP20→OP40", 480});
        planData.add(new Object[]{"S2 缸体线", "WO-2609-021", "OP10→OP20", 120});
        planData.add(new Object[]{"S1 缸盖线", "WO-2609-023", "OP10→OP30（含外协热处理，说明文本较长）", 360});
        planData.add(new Object[]{"S1 缸盖线", "WO-2609-025", "OP10", 300});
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
        p.add(section("合并单元格与行状态（setSpan 行/列合并 · setRowStatus 着色）",
                row(null, plan),
                row(null, lbl("合并"), spanOn, lbl("行状态"), statusOn,
                    lbl("合并为渲染语义——被覆盖格取值仍按各自叶子格；排序/筛选后合并区随视图重算"))
        ));

        // ---- 多选：MULTIPLE 模式（Ctrl 单击勾选 / Shift 区间 / Ctrl+A 全选）----
        final AstTable pick = new AstTable(new AstTableColumn[]{
                new AstTableColumn("工单号", 300),
                new AstTableColumn("产品", 300),
                new AstTableColumn("数量", 256, AstTable.Align.RIGHT),
        });
        pick.addRow("WO-2609-018", "变速箱壳体", 480);
        pick.addRow("WO-2609-019", "轮毂端盖", 240);
        pick.addRow("WO-2609-021", "转向节", 120);
        pick.addRow("WO-2609-023", "曲轴", 360);
        final AstSwitch multiOn = new AstSwitch();
        multiOn.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                pick.setSelectionMode(multiOn.isSelected()
                        ? AstTableModel.SelectionMode.MULTIPLE   // 切换模式清空当前选择（既有语义）
                        : AstTableModel.SelectionMode.SINGLE);
            }
        });
        final JLabel pickEcho = lbl("开多选后 Ctrl+单击勾选多行，再点「读取多选」");
        AstButton readPick = new AstButton("读取多选", AstButton.PRIMARY, false);
        readPick.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int[] rows = pick.getSelectedRows();   // 数据视图行号口径（升序）
                pickEcho.setText(rows.length == 0 ? "当前无选中行"
                        : "已选 " + rows.length + " 行（0 起行号）：" + Arrays.toString(rows));
            }
        });
        fixed(pick, 860, 170);
        p.add(section("多选（setSelectionMode MULTIPLE · Ctrl 单击勾选 / Shift 区间 / Ctrl+A 全选）",
                row(null, pick),
                row(null, lbl("多选"), multiOn, readPick, pickEcho)
        ));

        // ---- 冻结列 + 多级表头：Fixed.LEFT/RIGHT 元数据驱动内核冻结带；children 声明分组表头 ----
        AstTable frozen = new AstTable(new AstTableColumn[]{
                new AstTableColumn("工单号", 200, AstTable.Align.LEFT, false, AstTableColumn.Fixed.LEFT, null),
                new AstTableColumn("生产实绩", Arrays.asList(
                        new AstTableColumn("计划数量", 180, AstTable.Align.RIGHT),
                        new AstTableColumn("完工数量", 180, AstTable.Align.RIGHT),
                        new AstTableColumn("不良数", 160, AstTable.Align.RIGHT),
                        new AstTableColumn("直通率", 200, AstTable.Align.RIGHT))),
                new AstTableColumn("操作", 180, AstTable.Align.CENTER, false, AstTableColumn.Fixed.RIGHT, null),
        });
        frozen.addRow("WO-2609-018", 480, 472, 4, "98.3%", "派工");
        frozen.addRow("WO-2609-019", 240, 236, 2, "99.2%", "暂停");
        frozen.addRow("WO-2609-021", 120, 120, 0, "100%", "完工");
        frozen.addRow("WO-2609-023", 360, 351, 9, "94.2%", "派工");
        frozen.addRow("WO-2609-025", 300, 288, 3, "97.6%", "报工");
        fixed(frozen, 860, 240);
        p.add(section("冻结列与多级表头（Fixed.LEFT / Fixed.RIGHT · children 分组两段式表头）",
                row(null, frozen),
                row(null, lbl("总列宽 1100px 超出 860px 视口——横向滚动时工单号固定左缘、操作固定右缘、生产实绩四列滚动（本例保留溢出以演示冻结）"))
        ));

        // ---- 行展开：setRowExpandText 按行返回详情文本，行首箭头切换（与树形模式互斥）----
        final String[] woDetails = {
                "工序进度：OP40 精加工加工中 · 设备 CNC-07 · 责任班组 甲班",
                "工序进度：OP20 铣面完成待转序 · 设备 CNC-03 · 责任班组 乙班",
                "工序进度：首件检验合格已批量放开 · 检验员 林芳",
                "工序进度：OP30 外协热处理在途 · 预计 09-28 回线",
        };
        AstTable expand = new AstTable(new AstTableColumn[]{
                new AstTableColumn("工单号", 300),
                new AstTableColumn("产品", 320),
                new AstTableColumn("数量", 236, AstTable.Align.RIGHT),
        });
        String[] exProducts = {"变速箱壳体", "轮毂端盖", "转向节", "曲轴"};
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
        p.add(section("行展开详情（setRowExpandText · 行首箭头展开 / 收起）",
                row(null, expand),
                row(null, lbl("平表 + C7 展开（与树形模式互斥——树形展开见下方 BOM 区）；双击单元格为编辑，展开走行首箭头"))
        ));

        // ---- 单元格编辑器 + 脏行批提交：列元数据 editor(NUMBER/COMBO)；编辑提交写覆盖层即标脏 ----
        final AstTable edit = new AstTable(new AstTableColumn[]{
                new AstTableColumn("工单号", 200),
                new AstTableColumn("完工数量", 200, AstTable.Align.RIGHT)
                        .editor(AstTableColumn.EditorType.NUMBER),
                new AstTableColumn("质检结论", 216, AstTable.Align.CENTER)
                        .editor(AstTableColumn.EditorType.COMBO, new String[]{"合格", "返修", "报废"}),
                new AstTableColumn("备注", 240),
        });
        edit.addRow("WO-2609-018", 472, "合格", "首件已检");
        edit.addRow("WO-2609-019", 236, "返修", "OP20 尺寸超差");
        edit.addRow("WO-2609-021", 120, "合格", "—");
        edit.addRow("WO-2609-023", 356, "返修", "外观划伤");
        final JLabel dirtyEcho = lbl("双击单元格进入编辑（Enter 提交 / Esc 取消）→ 提交即写覆盖层并标脏");
        AstButton checkDirty = new AstButton("检测脏行");
        checkDirty.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int[] dirty = edit.getDirtyRows();   // 数据视图行号（升序；被筛选隐藏的脏行不出现）
                dirtyEcho.setText(dirty.length == 0 ? "当前无脏行（isRowDirty 全 false）"
                        : "脏行 " + dirty.length + " 行（0 起行号）：" + Arrays.toString(dirty));
            }
        });
        AstButton commitDirty = new AstButton("提交脏行", AstButton.PRIMARY, false);
        commitDirty.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int n = edit.getDirtyRows().length;
                edit.commitDirtyRows();   // 遍历脏格经 CellEditListener 通知（库内回调）后清覆盖层与脏标记
                dirtyEcho.setText(n == 0 ? "无脏行可提交"
                        : "已提交 " + n + " 行编辑：覆盖层清除、显示回模型原值（持久化在监听回调落库）");
            }
        });
        AstButton discardDirty = new AstButton("丢弃编辑");
        discardDirty.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                edit.discardDirtyRows();   // 清编辑覆盖层与脏标记，值回模型原值
                dirtyEcho.setText("已丢弃全部未提交编辑（值回模型原值）");
            }
        });
        fixed(edit, 860, 170);
        p.add(section("单元格编辑器与脏行批提交（editor NUMBER/COMBO · getDirtyRows / commitDirtyRows / discardDirtyRows）",
                ShowcaseSections.interactionArea("双击编辑（NUMBER 非法输入拒绝提交 / COMBO 选项 = 列元数据）→ Enter 提交产生脏行 → 批量提交 / 丢弃",
                    row(null, edit),
                    row("脏行：", checkDirty, commitDirty, discardDirty, dirtyEcho))
        ));

        // ---- Excel 粘贴导入（同表）：聚焦后 Ctrl+V → TSV 矩形事务写入 → onPasted 聚合回调 ----
        final JLabel pasteEcho = lbl("粘贴事务：从当前选中单元格起写入，逐格按列编辑器类型校验，任一不符整批拒绝");
        edit.setPasteListener(new AstTable.PasteListener() {
            public void onPasted(int rowCount, int colCount, int firstRow, int lastRow) {
                pasteEcho.setText("粘贴完成：写入 " + rowCount + " 行 × " + colCount
                        + " 列（数据行 " + firstRow + "–" + lastRow + "，已标脏可在上方批量提交）");
            }
        });
        AstButton makeTsv = new AstButton("构造示例 TSV 到剪贴板", AstButton.PRIMARY, false);
        makeTsv.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                String tsv = "WO-2609-099\t96\nWO-2609-100\t48";   // 对齐前两列（工单号 / 完工数量）
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
                        new java.awt.datatransfer.StringSelection(tsv), null);
                pasteEcho.setText("已写入 2×2 示例 TSV——点击表格「工单号」列任一单元格后按 Ctrl+V（无选中回落首格）");
            }
        });
        p.add(section("Excel 粘贴导入（setPasteListener · 表格聚焦后 Ctrl+V 写入 TSV 矩形）",
                ShowcaseSections.interactionArea("Excel 复制区域后可直接粘贴导入（TSV 口径，写入覆盖层并标脏）",
                    row(null, makeTsv, pasteEcho))
        ));

        // ---- 树形层级（V2 树表格）：BOM 三层——经 getModel().addRow(parentRaw, ...) 父行
        //      先行登记激活树模式，expandAll 默认展开，点击行首箭头可收起 / 展开 ----
        AstTable bom = new AstTable(new AstTableColumn[]{
                new AstTableColumn("物料", 356),
                new AstTableColumn("规格", 280),
                new AstTableColumn("单台用量", 220, AstTable.Align.RIGHT),
        });
        AstTableModel bomModel = bom.getModel();
        // 树形登记统一 addRow(parent, new Object[]{...}) 形式（与 addRow(Object...) 重载消歧）
        int bomRoot = bomModel.addRow(-1, new Object[]{"XF-300 变速箱总成", "—", "1"});
        int upper = bomModel.addRow(bomRoot, new Object[]{"上壳体总成", "XF-300-A", "1"});
        bomModel.addRow(upper, new Object[]{"轴承座", "ZC-62", "2"});
        bomModel.addRow(upper, new Object[]{"密封垫", "MF-80", "1"});
        int lower = bomModel.addRow(bomRoot, new Object[]{"下壳体总成", "XF-300-B", "1"});
        bomModel.addRow(lower, new Object[]{"放油塞", "FY-12", "1"});
        bomModel.addRow(bomRoot, new Object[]{"齿轮轴", "CL-35", "4"});
        bomModel.expandAll();
        fixed(bom, 860, 190);
        p.add(section("树形表格（BOM 三层 · 父行先行登记 · 行首箭头展开 / 收起）",
                row(null, bom)
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 + 明暗对照
        //     （交互演示省略：上方示例表格本身已可点行选中 / 列头排序）----
        AstTable tierTable = new AstTable(new AstTableColumn[]{
                new AstTableColumn("姓名", 90),
                new AstTableColumn("工号", 70, AstTable.Align.CENTER),
                new AstTableColumn("部门", 100),
        });
        for (int i = 1; i <= 3; i++) tierTable.addRow("员工" + i, 2000 + i, "平台研发");
        fixed(tierTable, 280, 110);
        p.add(ShowcaseSections.sizeTierRow(tierTable));
        p.add(ShowcaseSections.themeCompare("AstTable", new Supplier<JComponent>() {
            public JComponent get() { return tableCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstTable 页）：3 列 × 3 行小表。 */
    private static JComponent tableCompareUnit() {
        AstTable t2 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("姓名", 90),
                new AstTableColumn("工号", 70, AstTable.Align.CENTER),
                new AstTableColumn("部门", 100),
        });
        for (int i = 1; i <= 3; i++) t2.addRow("员工" + i, 2000 + i, "平台研发");
        fixed(t2, 280, 110);
        return t2;
    }

    // ---- MES 组件补齐批（描述列表 / 附件上传 / 右键菜单 / 扫码框 / 动态表单 / 向导 /
    //      报警面板 / 工单列表页；匿名内部类与 vstack/caption/row/lbl/fixed 助手同周边惯例） ----

    private static JComponent demoDescriptions() {
        JPanel p = vstack();
        AstDescriptions bordered = new AstDescriptions(3);
        bordered.setTitle("工单 WO-2609-018");
        bordered.addItem("产品", "XF-300 变速箱壳体");
        bordered.addItem("产线", "S2 缸体线");
        bordered.addItem("状态", "加工中");
        bordered.addItem("计划数", "480 件");
        bordered.addItem("完工数", "352 件");
        bordered.addItem("负责人", "陈晨");
        bordered.addItem("备注", "OP40 外协热处理延误 4 小时，已通知计划员调整后续工序排程并同步追补班次", 3);   // 跨三列
        AstDescriptions plain = new AstDescriptions(2);
        plain.setTitle("批次摘要（无边框 · 标签右对齐）");
        plain.setBorderVisible(false);
        plain.setLabelAlign(AstDescriptions.Align.RIGHT);
        plain.addItem("批次号", "LOT-2609-118");
        plain.addItem("投料", "铝锭 A356");
        plain.addItem("熔炼炉次", "F-07");
        plain.addItem("检验员", "林芳");
        JPanel pair = new JPanel(new GridLayout(1, 2, 16, 0));
        pair.setOpaque(false);
        pair.add(fixed(bordered, 560, 156));
        pair.add(fixed(plain, 340, 122));
        p.add(section("描述列表（工单详情键值对 · 边框 / 无边框 · 跨列）",
                pair,
                row(null, lbl("超宽文本省略号截断，悬停显示完整内容"))
        ));
        p.add(ShowcaseSections.themeCompare("AstDescriptions", new Supplier<JComponent>() {
            public JComponent get() {
                AstDescriptions d = new AstDescriptions(2);
                d.setTitle("工单 WO-2609-021");
                d.addItem("产品", "转向节");
                d.addItem("状态", "已完工");
                d.addItem("完工数", "120 件");
                d.addItem("负责人", "王磊");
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
        // 模拟传输（业务实现 UploadHandler，本库零网络依赖）：每 120ms 随机步进上报进度，
        // 到 100 判定成败——「质检报告扫描件」模拟存储桶故障持续失败，供行内「重试」演示
        upload.setUploadHandler(new AstUpload.UploadHandler() {
            public void upload(final AstUpload.Item item, final AstUpload.Callback cb) {
                final boolean alwaysFail = item.getName().contains("质检报告");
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
                            cb.failure("存储桶不可写（模拟 502）");
                        } else {
                            cb.progress(pct);
                        }
                    }
                });
                timer[0].start();
            }
        });
        // 预置 3 个真实临时文件入队（addFiles 要求文件存在）；取消/移除/重试均为面板行内交互
        upload.addFiles(tempSampleFile("工单WO-2609-018图纸.pdf", 64 * 1024),
                tempSampleFile("首件检验记录.csv", 8 * 1024),
                tempSampleFile("质检报告扫描件.pdf", 96 * 1024));
        // ---- setLimit + setAcceptFilter（demo 补齐批 3）：上限 4——已预置 3 条，
        //      「再添加一个示例文件」首次点击入队成第 4 条，再点即触发「超限被拒」
        //      （addFiles 返回拒绝数，上方 echo 的超限分支就此激活）；类型过滤器对
        //      编程式追加/拖入统一生效，白名单外被静默忽略（不计拒绝数）。
        upload.setLimit(4);
        upload.setAcceptFilter(new java.io.FileFilter() {
            public boolean accept(File pathname) {
                String n = pathname.getName().toLowerCase();
                return n.endsWith(".pdf") || n.endsWith(".csv") || n.endsWith(".docx");
            }
        });
        final JLabel echo = lbl(" ");
        upload.addListener(new AstUpload.Listener() {
            public void onChanged(AstUpload.Item item) {
                echo.setText("最近变化：" + item.getName() + " → " + item.getStatus()
                        + (item.getStatus() == AstUpload.Item.Status.FAILED ? "（行内「重试」可重发）" : ""));
            }
        });
        AstButton addMore = new AstButton("再添加一个示例文件");
        addMore.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                int rejected = upload.addFiles(tempSampleFile(
                        "工艺变更单-" + (System.currentTimeMillis() % 1000) + ".pdf", 24 * 1024));
                echo.setText(rejected > 0 ? "超限被拒 " + rejected + " 个" : "已入队开始传输");
            }
        });
        JPanel p = vstack();
        p.add(caption("附件上传（队列状态机 WAITING→UPLOADING→SUCCESS/FAILED/CANCELED）"));
        p.add(row(null, fixed(upload, 440, 200)));
        p.add(row("操作：", addMore, echo,
                lbl("拖文件进面板入队；悬停行尾 × 移除；失败行「重试」")));
        // ---- 类型过滤演示行：白名单 .pdf/.csv/.docx——.tmp 追加被静默忽略 ----
        AstButton addTmp = new AstButton("添加 .tmp（被过滤器忽略）");
        addTmp.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                int before = upload.getItems().size();
                upload.addFiles(tempSampleFile(
                        "临时导出-" + (System.currentTimeMillis() % 1000) + ".tmp", 4 * 1024));
                echo.setText(upload.getItems().size() == before
                        ? "已滤除：.tmp 不在白名单（setAcceptFilter 静默忽略，不计拒绝数）"
                        : ".tmp 意外入队（过滤器未生效？）");
            }
        });
        p.add(row("限额/过滤：", addTmp,
                lbl("setLimit(4)：第 5 条起「超限被拒」；白名单 .pdf / .csv / .docx")));
        return p;
    }

    private static JComponent demoContextMenu() {
        final AstTable table = new AstTable(new AstTableColumn[]{
                new AstTableColumn("工单号", 256),
                new AstTableColumn("产品", 256),
                new AstTableColumn("数量", 160, AstTable.Align.RIGHT),
                new AstTableColumn("状态", 184, AstTable.Align.CENTER),
        });
        table.addRow("WO-2609-018", "变速箱壳体", 480, "加工中");
        table.addRow("WO-2609-019", "轮毂端盖", 240, "待开工");
        table.addRow("WO-2609-021", "转向节", 120, "已完工");
        final JLabel echo = lbl("在表格行上点右键呼出菜单（↑↓ 移动 · Enter 触发 · Esc 关闭）");
        final AstContextMenu menu = new AstContextMenu();
        menu.addItem("复制行数据", new Runnable() {
            public void run() {
                int r = table.getSelectedRow();
                if (r < 0) return;
                StringBuilder sb = new StringBuilder();
                for (int c = 0; c < table.getColumnCount(); c++) sb.append(table.getValueAt(r, c)).append('\t');
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
                        new java.awt.datatransfer.StringSelection(sb.toString()), null);
                echo.setText("已复制第 " + (r + 1) + " 行到剪贴板：" + table.getValueAt(r, 0));
            }
        });
        menu.addItem("导出工单 CSV", new Runnable() {
            public void run() {
                int r = table.getSelectedRow();
                echo.setText(r >= 0 ? "已导出 " + table.getValueAt(r, 0) + ".csv（模拟）" : "未选中行");
            }
        });
        menu.addItem("查看工艺路线", new Runnable() {
            public void run() { echo.setText("打开工艺路线详情（模拟）"); }
        });
        menu.addItem("派工（无权限）", null, false);   // 禁用项：可见、灰、不可触发
        menu.addDivider();
        menu.addItemDanger("报废工单", new Runnable() {
            public void run() { echo.setText("工单已报废（危险项，模拟）"); }
        });
        table.setContextMenu(menu);
        JPanel p = vstack();
        p.add(caption("右键菜单（表格行右键 · 常规 / 禁用 / 分隔线 / 危险项）"));
        p.add(row(null, fixed(table, 860, 120)));
        p.add(row(null, echo));
        return p;
    }

    private static JComponent demoScanField() {
        final java.text.SimpleDateFormat timeFmt = new java.text.SimpleDateFormat("HH:mm:ss");
        JPanel p = vstack();
        p.add(caption("扫码输入框（扫码枪语义：字符流 + Enter 提交 · 空码脉冲 · 同码去重）"));
        final AstScanField scan = new AstScanField("扫描批次条码（如 LOT-2609-118|OK）");
        scan.setColumns(34);
        final AstTable log = new AstTable(new AstTableColumn[]{
                new AstTableColumn("批次条码", 380),
                new AstTableColumn("判定", 240, AstTable.Align.CENTER),
                new AstTableColumn("扫码时间", 236, AstTable.Align.CENTER),
        });
        log.addRow("LOT-2609-116", "OK", timeFmt.format(new java.util.Date()));
        log.addRow("LOT-2609-117", "NG", timeFmt.format(new java.util.Date()));
        // 回车提交回调（EDT）：解析「条码|判定」，无「|」按待检入账
        scan.setScanListener(new java.util.function.Consumer<String>() {
            public void accept(String code) {
                String lot = code;
                String verdict = "待检";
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
        p.add(row(null, lbl("同码 500ms 窗口内重复扫入会被去重（仍清空重聚焦）；空码回车触发 danger 脉冲")));
        return p;
    }

    private static JComponent demoDynamicForm() {
        JPanel p = vstack();
        p.add(caption("动态表单（FieldSpec schema 驱动 · MES 开柜检点表）"));
        final AstDynamicForm form = new AstDynamicForm();
        form.addFieldSpec(new AstDynamicForm.FieldSpec("检点人", AstDynamicForm.InputType.TEXT)
                .required(true).defaultValue("陈晨"));
        form.addFieldSpec(new AstDynamicForm.FieldSpec("柜号", AstDynamicForm.InputType.SELECT)
                .options("PLC 柜 A-01", "PLC 柜 A-02", "动力柜 B-01").required(true));
        form.addFieldSpec(new AstDynamicForm.FieldSpec("柜门铅封完好", AstDynamicForm.InputType.CHECKBOX)
                .required(true));
        // FieldSpec.regex()：schema 级正则校验钩子（build 时编译为 RegexRule）
        form.addFieldSpec(new AstDynamicForm.FieldSpec("关联工单号", AstDynamicForm.InputType.TEXT)
                .regex("^WO-\\d{4}-\\d{3}$"));
        form.addFieldSpec(new AstDynamicForm.FieldSpec("电压偏差（V）", AstDynamicForm.InputType.NUMBER)
                .defaultValue("0"));
        form.addFieldSpec(new AstDynamicForm.FieldSpec("检点日期", AstDynamicForm.InputType.DATE)
                .defaultValue(java.time.LocalDate.now().toString()));
        form.build();   // 构建期一次性展开（等价逐个 addField + 内建规则）
        final JLabel echo = lbl("勾选铅封完好后点击「提交检点」");
        AstButton submit = new AstButton("提交检点", AstButton.PRIMARY, false);
        submit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (form.validateForm()) {
                    echo.setText("检点记录已提交（模拟）：柜号 " + ((AstSelect) form.getField("柜号")).getFormValue());
                } else {
                    echo.setText("校验失败：" + form.getErrors());
                }
            }
        });
        p.add(row(null, form, submit, echo));
        return p;
    }

    private static JComponent demoWizard() {
        final AstWizard wizard = new AstWizard();
        // 步骤一：安全确认——两项未勾齐时校验器阻止下一步（V1 校验失败不展示文案，
        // 提示由本 demo 页的 echo 行承载）
        JPanel step1 = new JPanel(new GridLayout(0, 1));
        step1.setOpaque(false);
        final AstCheckbox locked = new AstCheckbox("已执行挂牌上锁（LOTO）");
        final AstCheckbox powered = new AstCheckbox("已确认断电、气路泄压");
        step1.add(locked);
        step1.add(powered);
        // 步骤二：点检作业
        JPanel step2 = new JPanel(new GridLayout(0, 1));
        step2.setOpaque(false);
        step2.add(new AstCheckbox("导轨无拉伤、锈蚀"));
        step2.add(new AstCheckbox("丝杠润滑正常"));
        step2.add(new AstCheckbox("防护门联锁有效"));
        final AstInput remark = new AstInput("异常备注（可空）");
        remark.setColumns(24);
        step2.add(remark);
        // 步骤三：确认提交
        JPanel step3 = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        step3.setOpaque(false);
        step3.add(lbl("确认前三步信息无误后点击「完成」归档点检记录。"));
        wizard.addStep("安全确认", step1, new AstWizard.StepValidator() {
            public boolean validateStep() { return locked.isSelected() && powered.isSelected(); }
        });
        wizard.addStep("点检作业", step2);
        wizard.addStep("确认提交", step3);
        final JLabel echo = lbl(" ");
        wizard.setFinishAction(new Runnable() {
            public void run() { echo.setText("设备点检记录已归档（模拟），可继续下一台设备"); }
        });
        JPanel p = vstack();
        p.add(caption("向导（设备点检三步流程 · 步骤校验 · 末步「完成」）"));
        p.add(row(null, fixed(wizard, 640, 260)));
        p.add(row(null, echo, lbl("步骤一未勾齐时「下一步」被校验阻止")));
        return p;
    }

    private static JComponent demoAlarmPanel() {
        final AstAlarmPanel panel = new AstAlarmPanel();
        long now = System.currentTimeMillis();
        // 种子报警：未确认 CRITICAL 在前并呼吸；同级时间倒序（新在前）
        panel.addAlarm(AstAlarmPanel.AlarmLevel.CRITICAL, "OP40 热处理炉温超上限 812°C", now - 3600_000L);
        panel.addAlarm(AstAlarmPanel.AlarmLevel.CRITICAL, "空压站主管路压力低 0.42MPa", now - 1200_000L);
        panel.addAlarm(AstAlarmPanel.AlarmLevel.WARNING, "S2 缸体线刀具寿命剩余 5%", now - 1800_000L);
        panel.addAlarm(AstAlarmPanel.AlarmLevel.INFO, "WO-2609-021 已完工入库", now - 600_000L);
        final JLabel echo = lbl(" ");
        panel.setAlarmListener(new AstAlarmPanel.AlarmListener() {
            public void onAdd(long alarmId, AstAlarmPanel.AlarmLevel level) { }
            public void onAcknowledge(long alarmId, AstAlarmPanel.AlarmLevel level) {
                echo.setText("已确认报警 #" + alarmId + "（呼吸停止，条目保留在已确认组）");
            }
            public void onRemove(long alarmId, AstAlarmPanel.AlarmLevel level) {
                echo.setText("报警 #" + alarmId + " 已解除移除");
            }
        });
        final long[] lastId = {0};
        AstButton addBtn = new AstButton("模拟新报警");
        addBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                lastId[0] = panel.addAlarm(AstAlarmPanel.AlarmLevel.WARNING,
                        "刀具寿命预警 " + new java.text.SimpleDateFormat("HH:mm:ss")
                                .format(new java.util.Date()),
                        System.currentTimeMillis());
            }
        });
        AstButton removeBtn = new AstButton("移除最近报警");
        removeBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                if (lastId[0] > 0) panel.removeAlarm(lastId[0]);
            }
        });
        AstButton ackAllBtn = new AstButton("全部确认");
        ackAllBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                panel.acknowledgeAll();
                echo.setText("已全部确认（未确认 " + panel.getUnacknowledgedCount() + " 条）");
            }
        });
        JPanel p = vstack();
        p.add(caption("报警面板（车间报警墙 · 等级排序 · 未确认 CRITICAL 呼吸）"));
        p.add(row(null, fixed(panel, 420, 300)));
        p.add(row("操作：", addBtn, removeBtn, ackAllBtn, echo,
                lbl("行内「确认」按钮逐条确认")));
        return p;
    }

    /** 工单列表页（AstListPage 模板实景）：AstGrid 筛选 + 工具行 + 5 列工单表 + bind 真实翻页。 */
    private static JComponent demoListPage() {
        final AstTable table = new AstTable(new AstTableColumn[]{
                new AstTableColumn("工单号", 200),
                new AstTableColumn("产品", 200),
                new AstTableColumn("产线", 160),
                new AstTableColumn("数量", 120, AstTable.Align.RIGHT),
                new AstTableColumn("状态", 160, AstTable.Align.CENTER),
        });
        List<Object[]> allRows = new ArrayList<Object[]>();     // 26 行循环生成
        String[] prods = {"变速箱壳体", "轮毂端盖", "转向节", "制动卡钳"};
        String[] lines = {"S1 壳体线", "S2 缸体线", "S3 装配线"};
        String[] states = {"待开工", "加工中", "已完工", "暂停"};
        for (int i = 1; i <= 26; i++) {
            allRows.add(new Object[]{String.format("WO-2609-%03d", i),
                    prods[i % prods.length], lines[i % lines.length],
                    40 * i + 80, states[i % states.length]});
        }
        // 筛选区：AstGrid(2)，操作行跨两列（查询/重置动作由业务承载，模板只管布局——同布局页惯例）
        AstGrid filter = new AstGrid(2);
        AstRow kw = new AstRow(Space.SM);
        kw.add(lbl("关键词"));
        AstInput kwInput = new AstInput("工单号 / 产品");
        kwInput.setColumns(16);
        kw.add(kwInput);
        filter.add(kw);
        AstRow st = new AstRow(Space.SM);
        st.add(lbl("状态"));
        st.add(new AstSelect(new String[]{"全部", "待开工", "加工中", "已完工", "暂停"}));
        filter.add(st);
        AstRow ops = new AstRow(Space.SM);
        ops.add(new AstButton("查询", AstButton.PRIMARY, false));
        ops.add(new AstButton("重置"));
        filter.add(ops, 2);
        // 工具行：主操作居左，「刷新」推到行尾
        AstRow toolbarRow = new AstRow();
        toolbarRow.add(new AstButton("新增工单", AstButton.PRIMARY, false));
        toolbarRow.add(new AstButton("批量派工"));
        toolbarRow.add(AstSpace.hglue(), AstRow.FILL);
        toolbarRow.add(new AstButton("刷新"));
        AstPagination pager = new AstPagination(26, 8, 1);     // 26 ÷ 8/页 = 4 页
        AstListPage page = new AstListPage();
        page.setFilter(filter);
        page.setToolbar(toolbarRow);
        page.setTable(table);
        page.setPagination(pager);
        AstListPage.bind(table, pager, allRows, 8);             // 翻页回调真实切片灌表
        fixed(page, 860, 470);
        JPanel p = vstack();
        p.add(caption("列表页模板（工单列表 · 筛选 + 工具行 + 表格 + 分页 bind 联动）"));
        p.add(row(null, page));
        return p;
    }

    private static JComponent demoCollapse() {
        JPanel p = vstack();
        // 高度自适应（用户反馈 2026-09-27「所有面板都展开后，展开面板高度自动减小，内容被截断」）：
        // 此前 fixed(c, 300, 160) 钉死首选高度——多面板全展开时总首选高 > 160，Item 最大高度
        // 又等于自身首选（AstCollapse 契约），空间不足即压缩展开项 → 内容截断。改为不钉高度，
        // 首选高度完全随展开动画动态增长（CollapseItem 逐帧 revalidate），全展开不再截断；
        // 仅给宽度下限保持两栏观感。
        AstCollapse c = collapseDemo(false, 300);
        c.addItem("一致性 Consistency", lbl("与现实生活一致、与平台一致。"));
        c.addItem("反馈 Feedback", lbl("通过样式与动效给用户明确的反馈。"));
        c.addItem("效率 Efficiency", lbl("简化流程、清晰意图。"));
        c.expand(0);
        AstCollapse acc = collapseDemo(true, 300);
        acc.setAccordion(true);
        acc.addItem("手风琴 A", lbl("同一时刻只展开一项。"));
        acc.addItem("手风琴 B", lbl("展开新项自动收起旧项。"));
        p.add(section("折叠面板（多开 / 手风琴）",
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
        watched.addItem("点检班次一", lbl("08:00 已完成 32 项点检。"));
        watched.addItem("点检班次二", lbl("16:00 进行中，剩余 5 项。"));
        watched.addItem("夜班交接", lbl("22:00 交接记录待确认。"));
        watched.expand(0);
        final JLabel colEcho = lbl("当前展开索引：[0]");
        watched.setChangeListener(new java.util.function.Consumer<int[]>() {
            public void accept(int[] open) {
                colEcho.setText("当前展开索引：" + Arrays.toString(open));
            }
        });
        p.add(section("setChangeListener 展开项回显（消费当前展开索引全集）",
                ShowcaseSections.interactionArea("点标题栏展开/收起，setChangeListener 全量回显展开项索引",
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
        col.addItem("一致性 Consistency", lbl("与现实生活一致、与平台一致。"));
        col.addItem("反馈 Feedback", lbl("通过样式与动效给用户明确的反馈。"));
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
        final JLabel carEcho = lbl("自动轮播：关");
        autoplay.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                car.setAutoplay(autoplay.isSelected());
                carEcho.setText(autoplay.isSelected()
                        ? "自动轮播：开（3 秒一切换，悬停暂停）" : "自动轮播：关");
            }
        });
        p.add(section("走马灯（圆点指示器 / 左右箭头 / autoplay 关闭）",
                row(null, fixed(car, 560, 200)),
                ShowcaseSections.interactionArea("打开开关启动 3 秒自动轮播；鼠标悬停于走马灯上暂停，移出恢复",
                    row(null, autoplay, lbl("自动轮播"), carEcho))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstCarousel 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstCarousel", new Supplier<JComponent>() {
            public JComponent get() { return carouselCompareUnit(); }
        }));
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
                new AstTimeline.Item("2026-09-01", "发布 2.0", AstTimeline.Type.PRIMARY),
                new AstTimeline.Item("2026-08-20", "修复暗色主题回归", AstTimeline.Type.SUCCESS),
                new AstTimeline.Item("2026-08-10", "性能优化：共享动画时钟", AstTimeline.Type.INFO),
                new AstTimeline.Item("2026-07-30", "发现内存泄漏", AstTimeline.Type.DANGER));
        AstTimeline tl = new AstTimeline(items);
        p.add(section("时间线（类型色节点）",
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
                new AstTimeline.Item("2026-09-26 08:10", "首件检验通过",
                        "抽检 3 件全尺寸合格，允许批量投产", AstTimeline.Type.SUCCESS),
                new AstTimeline.Item("2026-09-26 09:35", "刀具寿命预警",
                        "T03 铣刀剩余寿命 8%，建议换刀后再继续加工", AstTimeline.Type.WARNING),
                new AstTimeline.Item("2026-09-26 11:20", "批次完工入库",
                        "WO-2609-018 共 120 件全部入库，待 OQC 抽检", AstTimeline.Type.PRIMARY));
        AstTimeline mesTl = new AstTimeline(mesItems);
        mesTl.setCardEnabled(true);
        p.add(section("卡片化（setCardEnabled）+ 描述行 + WARNING 型",
                row(null, fixed(mesTl, 420, 260))
        ));
        return p;
    }

    /** 明暗对照单元（AstTimeline 页）：类型色节点时间线。 */
    private static JComponent timelineCompareUnit() {
        List<AstTimeline.Item> unitItems = Arrays.asList(
                new AstTimeline.Item("2026-09-01", "发布 2.0", AstTimeline.Type.PRIMARY),
                new AstTimeline.Item("2026-08-20", "修复暗色主题回归", AstTimeline.Type.SUCCESS),
                new AstTimeline.Item("2026-08-10", "性能优化：共享动画时钟", AstTimeline.Type.INFO));
        return fixed(new AstTimeline(unitItems), 320, 180);
    }

    private static JComponent demoTree() {
        JPanel p = vstack();
        AstTree.TreeNode root = new AstTree.TreeNode("组件库");
        AstTree.TreeNode basic = new AstTree.TreeNode("基础组件");
        basic.addChild(new AstTree.TreeNode("AstButton"));
        basic.addChild(new AstTree.TreeNode("AstTag"));
        AstTree.TreeNode data = new AstTree.TreeNode("数据展示");
        data.addChild(new AstTree.TreeNode("AstTable"));
        data.addChild(new AstTree.TreeNode("AstTree"));
        root.addChild(basic);
        root.addChild(data);
        AstTree tree = new AstTree(root);
        tree.expandAll();
        p.add(section("树形节点（默认展开）",
                row(null, fixed(tree, 280, 220))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstTree tierTree = new AstTree(treeSampleRoot());
        tierTree.expandAll();
        p.add(ShowcaseSections.sizeTierRow(tierTree));
        p.add(ShowcaseSections.themeCompare("AstTree", new Supplier<JComponent>() {
            public JComponent get() { return treeCompareUnit(); }
        }));
        return p;
    }

    /** 树样例数据（组件库两级树）：档位行与对照单元各自新建，避免共享节点树。 */
    private static AstTree.TreeNode treeSampleRoot() {
        AstTree.TreeNode root = new AstTree.TreeNode("组件库");
        AstTree.TreeNode basic = new AstTree.TreeNode("基础组件");
        basic.addChild(new AstTree.TreeNode("AstButton"));
        basic.addChild(new AstTree.TreeNode("AstTag"));
        AstTree.TreeNode data = new AstTree.TreeNode("数据展示");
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
        p.add(section("线性进度条（带文本 / 禁用）",
                row(null, fixed(p1, 240, 20), fixed(p2, 240, 20), lbl("70% / 30%（禁用）"))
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
        final JLabel dynEcho = lbl("待启动");
        final javax.swing.Timer[] dynTimer = {null};
        final int[] dynPct = {0};
        AstButton startDyn = new AstButton("模拟导入批次数据", AstButton.PRIMARY, false);
        startDyn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (dynTimer[0] != null && dynTimer[0].isRunning()) return;   // 幂等：运行中忽略
                dynPct[0] = 0;
                dyn.setValue(0);
                dynEcho.setText("导入中… 0%");
                dynTimer[0] = new javax.swing.Timer(100, new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent ev) {
                        dynPct[0] += 3 + java.util.concurrent.ThreadLocalRandom.current().nextInt(6);
                        if (dynPct[0] >= 100) {
                            dynPct[0] = 100;
                            dyn.setValue(100);
                            dynEcho.setText("导入完成：1,024 行已写入");
                            ((javax.swing.Timer) ev.getSource()).stop();
                        } else {
                            dyn.setValue(dynPct[0]);
                            dynEcho.setText("导入中… " + dynPct[0] + "%");
                        }
                    }
                });
                dynTimer[0].start();
            }
        });
        p.add(section("setValue 动态推进（按钮 + 定时器模拟导入进度）",
                ShowcaseSections.interactionArea("点按钮启动：Timer 每 100ms 随机步进 setValue，到 100% 停表",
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
        p.add(section("环形进度（75% / 不确定态）",
                row(null, c1, c2, lbl("75% / 不确定"))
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
        p.add(section("四种类型 + 可关闭",
                row(null, fixed(new AstAlert(AstAlert.SUCCESS, "成功提示", "操作已成功完成", false), 560, 72)),
                row(null, fixed(new AstAlert(AstAlert.WARNING, "警告提示", "磁盘空间即将耗尽", false), 560, 72)),
                row(null, fixed(new AstAlert(AstAlert.INFO, "信息提示", "新版本可用，请及时升级", false), 560, 72)),
                row(null, fixed(new AstAlert(AstAlert.ERROR, "错误提示", "网络连接失败，请重试（可关闭）", true), 560, 72))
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
        u.add(fixed(new AstAlert(AstAlert.SUCCESS, "成功提示", "操作已成功完成", false), 440, 64));
        u.add(fixed(new AstAlert(AstAlert.ERROR, "错误提示", "网络连接失败，请重试", true), 440, 64));
        return u;
    }

    /** 静态弹出型组件的触发按钮。 */
    private static AstButton trigger(String text, final Runnable action) {
        AstButton b = new AstButton(text, AstButton.PRIMARY, false);
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { action.run(); }
        });
        return b;
    }

    private static JComponent demoMessage() {
        JPanel p = vstack();
        p.add(section("全局消息提示（点击触发，右上角浮现自动消失）",
                row(null,
                    trigger("Info", new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO, "这是一条信息提示");
                    }}),
                    trigger("Success", new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.SUCCESS, "保存成功");
                    }}),
                    trigger("Warning", new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.WARNING, "请注意操作风险");
                    }}),
                    trigger("Error", new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.ERROR, "操作失败");
                    }}))
        ));
        // ---- 自定义停留时长（demo 补齐批 3）：show(owner, type, text, durationMs)
        //     四参重载；默认 3000ms，此处 6000ms（下限 500ms 以下被组件钳到 500）。
        p.add(section("自定义停留时长（show 四参重载：6 秒后消失）",
                row(null,
                    trigger("6 秒 Warning", new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.WARNING,
                    "离线暂存已启用，网络恢复后自动回传（6 秒后消失）", 6000);
                    }}),
                    trigger("1 秒 Success", new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.SUCCESS,
                    "参数已下发（1 秒后消失）", 1000);
                    }}))
        ));
        // ---- 展示矩阵 rollout 批 2：themeCompare 豁免——AstMessage 为全局 toast（右上角浮现自动消失），
        //      卡片 ToastCard 为包私有、无公开 preview API，且不透明度依赖 show() 专用入场动画，
        //      构建期无有意义静态形态（豁免清单见 rollout 批 2 报告）----
        return p;
    }

    private static JComponent demoNotification() {
        JPanel p = vstack();
        p.add(section("通知（点击触发 + 静态预览卡）",
                row(null,
                    trigger("弹出 Success 通知", new Runnable() { public void run() {
                    if (frame != null) AstNotification.show(frame, AstNotification.NotificationType.SUCCESS,
                    "构建成功", "module-swing 2.0 已发布");
                    }}),
                    trigger("弹出 Error 通知", new Runnable() { public void run() {
                    if (frame != null) AstNotification.show(frame, AstNotification.NotificationType.ERROR,
                    "构建失败", "请查看 CI 日志");
                    }}))
        ));
        // ---- 四角 Position（demo 补齐批 3）：show 六参重载末段指定弹出角落；
        //     默认 TOP_RIGHT（上两个按钮即默认位），此处补 TOP_LEFT / BOTTOM_LEFT /
        //     BOTTOM_RIGHT 三个非默认角；停留 3 秒。
        JPanel previews = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        previews.setOpaque(false);
        previews.setAlignmentX(Component.LEFT_ALIGNMENT);
        previews.add(AstNotification.preview(AstNotification.NotificationType.INFO, "信息", "静态预览卡（不弹出）"));
        previews.add(AstNotification.preview(AstNotification.NotificationType.WARNING, "警告", "静态预览卡（不弹出）"));
        p.add(section("四角弹出位置（Position.TOP_LEFT / BOTTOM_LEFT / BOTTOM_RIGHT）",
                row(null,
                    trigger("左上 TOP_LEFT", new Runnable() { public void run() {
                    if (frame == null) return;
                    AstNotification.show(frame, AstNotification.NotificationType.INFO,
                    "同步开始", "TOP_LEFT 角弹出", 3000, AstNotification.Position.TOP_LEFT);
                    }}),
                    trigger("左下 BOTTOM_LEFT", new Runnable() { public void run() {
                    if (frame == null) return;
                    AstNotification.show(frame, AstNotification.NotificationType.WARNING,
                    "料站低位", "BOTTOM_LEFT 角弹出", 3000, AstNotification.Position.BOTTOM_LEFT);
                    }}),
                    trigger("右下 BOTTOM_RIGHT", new Runnable() { public void run() {
                    if (frame == null) return;
                    AstNotification.show(frame, AstNotification.NotificationType.SUCCESS,
                    "批次完工", "BOTTOM_RIGHT 角弹出", 3000, AstNotification.Position.BOTTOM_RIGHT);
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
        u.add(AstNotification.preview(AstNotification.NotificationType.INFO, "构建成功", "module-swing 2.0 已发布"));
        u.add(AstNotification.preview(AstNotification.NotificationType.WARNING, "磁盘空间", "剩余空间不足 10%"));
        return u;
    }

    private static JComponent demoMessageBox() {
        JPanel p = vstack();
        p.add(section("弹框（alert / confirm，点击触发）",
                row(null,
                    trigger("Alert", new Runnable() { public void run() {
                    if (frame != null) AstMessageBox.alert(frame, "这是一条 Alert 提示");
                    }}),
                    trigger("Confirm", new Runnable() { public void run() {
                    if (frame != null) AstMessageBox.confirm(frame, "确认删除该条记录？",
                    new AstMessageBox.ConfirmCallback() {
                    public void onConfirm() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.SUCCESS, "已删除");
                    }
                    });
                    }}))
        ));
        p.add(section("四类型图标",
                row(null,
                    AstMessageBox.makeIconPanel(AstMessageBox.MessageBoxType.INFO),
                    AstMessageBox.makeIconPanel(AstMessageBox.MessageBoxType.SUCCESS),
                    AstMessageBox.makeIconPanel(AstMessageBox.MessageBoxType.WARNING),
                    AstMessageBox.makeIconPanel(AstMessageBox.MessageBoxType.ERROR))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照（confirm 卡片形态：AstMessageBox 弹框即
        //      AstDialog.makeCard + 图标面板正文，公开 API 组装，参照 Dialog 试点 dialogCompareUnit 先例；
        //      AstMessageBox 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstMessageBox", new Supplier<JComponent>() {
            public JComponent get() { return messageBoxCompareUnit(); }
        }));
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
        JLabel msg = new JLabel("<html><div style='width:360px;'>确认删除该条记录？</div></html>", JLabel.LEFT);
        msg.setFont(ThemeManager.getCurrent().getFontBase());
        msg.setForeground(ThemeManager.getCurrent().getTextRegular());
        wrap.add(msg, BorderLayout.CENTER);
        JComponent card = AstDialog.makeCard("确认", "确 定", "取 消", wrap, null, null);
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
        p.add(section("对话框（点击触发，模态 + OK/Cancel 回调）",
                row(null, trigger("打开对话框", new Runnable() { public void run() {
                    if (frame == null) return;
                    JPanel body = new JPanel(new BorderLayout(0, 6));
                    body.setOpaque(false);
                    body.add(lbl("请在下方填写备注："), BorderLayout.NORTH);
                    body.add(new AstTextArea("备注内容…", 3, 22), BorderLayout.CENTER);
                    AstDialog.show(frame, "自定义对话框", body, new AstDialog.ResultCallback() {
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
        return p;
    }

    /** 明暗对照单元（AstDialog 页）：makeCard 卡片（离屏 paint，不触发回调）。 */
    private static JComponent dialogCompareUnit() {
        JPanel body = new JPanel(new BorderLayout(0, 6));
        body.setOpaque(false);
        body.add(lbl("请在下方填写备注："), BorderLayout.NORTH);
        body.add(new AstTextArea("备注内容…", 3, 22), BorderLayout.CENTER);
        JComponent card = AstDialog.makeCard("自定义对话框", "确 定", "取 消", body, null, null);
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
        p.add(section("抽屉（点击触发，从右侧滑出）",
                row(null, trigger("打开右侧抽屉", new Runnable() { public void run() {
                    if (frame == null) return;
                    JPanel body = new JPanel(new GridLayout(0, 1, 0, 8));
                    body.setOpaque(false);
                    body.add(lbl("抽屉标题：设置"));
                    body.add(new AstCheckbox("启用动画"));
                    body.add(new AstCheckbox("跟随主题"));
                    body.add(new AstSwitch());
                    AstDrawer.show(frame, AstDrawer.Direction.RIGHT, "设置", body);
                    }}), lbl("另支持 LEFT / TOP / BOTTOM 方向"))
        ));

        // ---- 三方向抽屉（demo 补齐批 3）：Direction.LEFT / TOP / BOTTOM 各一触发
        //     按钮；抽屉点遮罩或关闭钮即收起（组件自带），不锁死 demo。
        p.add(section("LEFT / TOP / BOTTOM 方向（show 第二参指定滑出方向）",
                row(null,
                    trigger("左侧 LEFT", new Runnable() { public void run() {
                    if (frame == null) return;
                    JPanel body = new JPanel(new GridLayout(0, 1, 0, 8));
                    body.setOpaque(false);
                    body.add(lbl("工序导航"));
                    body.add(new AstCheckbox("车削"));
                    body.add(new AstCheckbox("铣削"));
                    body.add(new AstCheckbox("磨削"));
                    AstDrawer.show(frame, AstDrawer.Direction.LEFT, "工序导航", body);
                    }}),
                    trigger("顶部 TOP", new Runnable() { public void run() {
                    if (frame == null) return;
                    JPanel body = new JPanel(new GridLayout(0, 1, 0, 6));
                    body.setOpaque(false);
                    body.add(lbl("系统消息： nightly 备份将在 02:00 执行"));
                    body.add(lbl("当前班次：白班（08:00 - 16:00）"));
                    AstDrawer.show(frame, AstDrawer.Direction.TOP, "通知栏", body);
                    }}),
                    trigger("底部 BOTTOM", new Runnable() { public void run() {
                    if (frame == null) return;
                    JPanel body = new JPanel(new GridLayout(0, 1, 0, 6));
                    body.setOpaque(false);
                    body.add(lbl("WO-2609-018：120/120 件完工"));
                    body.add(lbl("OQC 抽检通过率 100%"));
                    AstDrawer.show(frame, AstDrawer.Direction.BOTTOM, "批次摘要", body);
                    }}))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照（右侧滑出卡片形态；DrawerPanel 包私有 → 按组件自检
        //      同款离屏路径反射构建；AstDrawer 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstDrawer", new Supplier<JComponent>() {
            public JComponent get() { return drawerCompareUnit(); }
        }));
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
        body.add(lbl("抽屉标题：设置"));
        body.add(new AstCheckbox("启用动画"));
        body.add(new AstSwitch());
        try {
            Class<?> cls = Class.forName("org.swelement.ui.AstDrawer$DrawerPanel");
            java.lang.reflect.Constructor<?> ctor = cls.getDeclaredConstructor(
                    AstDrawer.Direction.class, String.class, JComponent.class,
                    int.class, Dimension.class, Runnable.class, Runnable.class);
            ctor.setAccessible(true);
            JComponent card = (JComponent) ctor.newInstance(
                    AstDrawer.Direction.RIGHT, "设置", body, 320, new Dimension(800, 600), null, null);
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
        AstCard target = new AstCard("数据面板");
        JPanel tc = new JPanel(new GridLayout(2, 1, 0, 4));
        tc.setOpaque(false);
        tc.add(lbl("订单量 1,024"));
        tc.add(lbl("转化率 3.2%"));
        target.setContent(tc);
        final AstLoading loading = new AstLoading(AstLoading.Mode.WRAP, target);
        p.add(section("局部加载遮罩（WRAP 模式，show / hide 切换）",
                row(null, fixed(loading, 260, 130),
                    trigger("开始加载", new Runnable() { public void run() { loading.showLoading("拼命加载中…"); }}),
                    trigger("停止加载", new Runnable() { public void run() { loading.hideLoading(); }}))
        ));
        // ---- 展示矩阵 rollout 批 2：themeCompare 豁免——AstLoading 为局部加载遮罩
        //      （WRAP / FULLSCREEN 两档均为「叠于宿主面板之上的遮罩」形态），遮罩内为旋转
        //      spinner 动画，构建期静态快照无独立意义（豁免清单见 rollout 批 2 报告）----

        // ---- FULLSCREEN 全屏遮罩（demo 补齐批 3）：作为宿主窗口 GlassPane，全屏冻结
        //     鼠标/键盘事件；防锁死——2.5 秒后 Timer 自动 hideLoading 解冻（组件契约：
        //     hideLoading 淡出后 FULLSCREEN 自行 setVisible(false)）。
        // 审查 Minor④：两功能块页面整页面板化——全屏遮罩块同样入 section 卡片
        final AstLoading[] fsLoader = {null};
        p.add(section("全屏遮罩（Mode.FULLSCREEN：GlassPane 冻结输入，2.5 秒自动解除）",
                row(null,
                trigger("全屏提交（自动关闭）", new Runnable() { public void run() {
                    if (frame == null) return;
                    if (fsLoader[0] == null) {          // 惰性单例：首次点击才装 GlassPane
                        fsLoader[0] = new AstLoading(AstLoading.Mode.FULLSCREEN, null);
                        frame.setGlassPane(fsLoader[0]);
                    }
                    fsLoader[0].showLoading("正在提交报工数据…（2.5 秒后自动解除）");
                    new javax.swing.Timer(2500, new java.awt.event.ActionListener() {
                        public void actionPerformed(java.awt.event.ActionEvent e) {
                            ((javax.swing.Timer) e.getSource()).stop();
                            fsLoader[0].hideLoading();
                        }
                    }).start();
                }}),
                lbl("全屏期间鼠标/键盘被冻结（演示限时自动解锁）"))));
        return p;
    }

    private static JComponent demoProgressOverlay() {
        JPanel p = vstack();
        p.add(caption("进度遮罩（install / remove，2.5s 自动移除）"));
        final JPanel target = new JPanel(new GridLayout(2, 1, 0, 4));
        target.setBackground(ThemeManager.getCurrent().getFillBase());
        target.add(lbl("导出任务运行中…"));
        target.add(lbl("点击「安装遮罩」观察冻结效果"));
        fixed(target, 300, 90);
        final AstProgressOverlay.Handle[] handle = {null};
        p.add(row(null, target,
                trigger("安装遮罩", new Runnable() { public void run() {
                    if (handle[0] != null) return;      // 幂等：已装则忽略
                    handle[0] = AstProgressOverlay.install(target);
                    new javax.swing.Timer(2500, new java.awt.event.ActionListener() {
                        public void actionPerformed(java.awt.event.ActionEvent e) {
                            if (handle[0] != null && handle[0].isInstalled()) handle[0].remove();
                            handle[0] = null;
                        }
                    }).start();
                }}),
                lbl("组件需已挂到窗口层级（JLayeredPane 祖先）")));
        // ---- 展示矩阵 rollout 批 2：themeCompare 豁免——AstProgressOverlay 为全屏进度遮罩
        //      （install 到 JLayeredPane 祖先、自动移除定时器），无构建期静态面板形态
        //      （豁免清单见 rollout 批 2 报告）----
        return p;
    }

    private static JComponent demoPopover() {
        JPanel p = vstack();
        JPanel body = new JPanel(new GridLayout(2, 1, 0, 4));
        body.setOpaque(false);
        body.add(lbl("这里是 Popover 正文。"));
        body.add(lbl("点击外部区域关闭。"));
        AstPopover pop = new AstPopover("提示", body, AnimatedPopup.Direction.BELOW, "点我展开 Popover");
        p.add(section("弹出卡片（点击触发器展开）",
                row(null, pop)
        ));

        // ---- 悬停触发 + 弹出方位（批次④）：setTrigger(HOVER)——悬停弹出、移出收起；
        //      LEFT/RIGHT 非 BELOW 方位构造实例 ----
        JPanel hoverBody = new JPanel(new GridLayout(1, 1, 0, 4));
        hoverBody.setOpaque(false);
        hoverBody.add(lbl("悬停弹出，移出自动收起。"));
        AstPopover hover = new AstPopover("悬停卡片", hoverBody, AnimatedPopup.Direction.ABOVE, "悬停我（HOVER·ABOVE）");
        hover.setTrigger(AstPopover.Trigger.HOVER);
        JPanel leftBody = new JPanel(new GridLayout(1, 1, 0, 4));
        leftBody.setOpaque(false);
        leftBody.add(lbl("气泡出现在触发器左侧。"));
        AstPopover leftPop = new AstPopover("左侧弹出", leftBody, AnimatedPopup.Direction.LEFT, "左侧 LEFT");
        JPanel rightBody = new JPanel(new GridLayout(1, 1, 0, 4));
        rightBody.setOpaque(false);
        rightBody.add(lbl("气泡出现在触发器右侧。"));
        AstPopover rightPop = new AstPopover("右侧弹出", rightBody, AnimatedPopup.Direction.RIGHT, "右侧 RIGHT");
        p.add(section("悬停触发 + 弹出方位（setTrigger(HOVER) / Direction 构造）",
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
        body.add(lbl("这里是 Popover 正文。"));
        body.add(lbl("点击外部区域关闭。"));
        try {
            Class<?> cls = Class.forName("org.swelement.ui.AstPopover$CardPanel");
            java.lang.reflect.Constructor<?> ctor = cls.getDeclaredConstructor(String.class, JComponent.class);
            ctor.setAccessible(true);
            return (JComponent) ctor.newInstance("提示", body);
        } catch (Exception e) {
            throw new IllegalStateException("AstPopover.CardPanel 反射构建失败", e);
        }
    }

    private static JComponent demoTooltip() {
        JPanel p = vstack();
        AstButton b1 = new AstButton("保存");
        AstTooltip.attach(b1, "保存当前文档（Ctrl+S）");
        AstButton b2 = new AstButton("删除");
        AstTooltip.attach(b2, "删除选中记录，不可恢复");
        p.add(section("文字提示（悬停 500ms 弹出）",
                row(null, b1, b2)
        ));

        // ---- 四向方位 + 浅色效果（批次④）：attach 三/四参重载——ABOVE/LEFT/RIGHT 三向 +
        //      双参默认 BELOW；Effect.LIGHT 走公开 attach(target,text,dir,effect) 路径 ----
        AstButton below = new AstButton("下方·默认");
        AstTooltip.attach(below, "默认 BELOW · DARK");
        AstButton above = new AstButton("上方");
        AstTooltip.attach(above, "弹出在按钮上方", AnimatedPopup.Direction.ABOVE);
        AstButton left = new AstButton("左侧");
        AstTooltip.attach(left, "弹出在按钮左侧", AnimatedPopup.Direction.LEFT);
        AstButton right = new AstButton("右侧");
        AstTooltip.attach(right, "弹出在按钮右侧", AnimatedPopup.Direction.RIGHT);
        AstButton light = new AstButton("浅色效果");
        AstTooltip.attach(light, "Effect.LIGHT 浅色气泡", AnimatedPopup.Direction.BELOW, AstTooltip.Effect.LIGHT);
        p.add(section("四向方位 + 浅色效果（attach 重载）",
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
            tf.set(null, "保存当前文档（Ctrl+S）");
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
        AstButton save = new AstButton("保存");
        mgr.register(save, new AstRichTooltip("保存文档", "Ctrl + S 保存当前文档到本地"));
        AstButton shortcut = new AstButton("命令面板");
        mgr.register(shortcut, new AstRichTooltip("命令面板", "Ctrl + Shift + P 打开，输入命令名快速执行"));
        p.add(section("富文本提示（标题 + 描述，AstRichTooltipManager 注册）",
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
            setContent.invoke(panel, "保存文档", new String[]{"Ctrl + S 保存当前文档到本地"});
            panel.setSize(panel.getPreferredSize());
            return panel;
        } catch (Exception e) {
            throw new IllegalStateException("AstRichTooltip.TooltipPanel 反射构建失败", e);
        }
    }

    private static JComponent demoMenu() {
        JPanel p = vstack();
        AstMenu h = new AstMenu();
        h.addMenuItem("处理中心", null);
        h.addMenuItem("我的工作台", null);
        h.addSubMenu("消息", new String[]{"未读", "已读"}, new Runnable[]{null, null});
        h.setActive(0);
        p.add(section("水平菜单（子菜单弹层）",
                row(null, h)
        ));
        AstMenu v = new AstMenu();
        v.setMode(AstMenu.MODE_VERTICAL);
        v.addMenuItem("首页", null);
        v.addSubMenu("组件", new String[]{"基础", "输入", "反馈"}, new Runnable[]{null, null, null});
        v.addMenuItem("设置", null);
        v.setExpanded(1);
        p.add(section("竖向菜单（子菜单内联手风琴，本页左侧导航的同族）",
                row(null, fixed(v, 220, 6 * 40))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照
        //     （AstMenu 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstMenu", new Supplier<JComponent>() {
            public JComponent get() { return menuCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstMenu 页）：竖向菜单（子菜单内联展开），每栏各自新建实例。 */
    private static JComponent menuCompareUnit() {
        AstMenu v = new AstMenu();
        v.setMode(AstMenu.MODE_VERTICAL);
        v.addMenuItem("首页", null);
        v.addSubMenu("组件", new String[]{"基础", "输入", "反馈"}, new Runnable[]{null, null, null});
        v.addMenuItem("设置", null);
        v.setExpanded(1);
        return fixed(v, 220, 6 * 40);
    }

    private static JComponent demoTabs() {
        JPanel p = vstack();
        AstTabs h = new AstTabs();
        h.addTab("用户管理", lbl("用户管理：增删改查。"));
        h.addTab("角色权限", lbl("角色权限：RBAC 模型。"));
        h.addTab("操作日志", lbl("操作日志：审计追踪。"));
        p.add(section("水平标签页",
                row(null, fixed(h, 480, 160))
        ));
        AstTabs v = new AstTabs();
        v.setMode(AstTabs.MODE_VERTICAL);
        v.setSidebarWidth(160);
        v.addTab("概览", lbl("概览内容。"));
        v.addTab("订单", lbl("订单内容。"));
        p.add(section("竖向标签页",
                row(null, fixed(v, 420, 140))
        ));

        // ---- 可关闭标签页（批次④）：setTabClosable 在标题行尾绘 ×，点击关闭并移除面板；
        //      addTabCloseListener 收到移除前索引。AstTabs 无标签数查询 → demo 侧维护标题镜像回显；
        //      「还原」按钮先摘监听再清场重建（removeTab 同样会触发关闭监听）----
        final AstTabs closable = new AstTabs();
        final String[] closeTitles = {"待办工单", "处理中", "已完成", "已归档"};
        for (int i = 0; i < closeTitles.length; i++) {
            closable.addTab(closeTitles[i], lbl(closeTitles[i] + "：工单明细内容。"));
            closable.setTabClosable(i, true);
        }
        final java.util.List<String> remainTitles = new ArrayList<String>(Arrays.asList(closeTitles));
        final JLabel tabsCloseEcho = lbl("点标签行尾 × 关闭（当前 4 张）");
        final java.util.function.Consumer<Integer> closeListener = new java.util.function.Consumer<Integer>() {
            public void accept(Integer idx) {
                String removed = remainTitles.remove(idx.intValue());
                tabsCloseEcho.setText("已关闭：「" + removed + "」（index " + idx + "），剩余 "
                        + remainTitles.size() + " 张");
            }
        };
        closable.addTabCloseListener(closeListener);
        AstButton restoreTabs = new AstButton("还原标签页");
        restoreTabs.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                closable.removeTabCloseListener(closeListener);
                while (!remainTitles.isEmpty()) {
                    remainTitles.remove(0);
                    closable.removeTab(0);
                }
                for (int i = 0; i < closeTitles.length; i++) {
                    closable.addTab(closeTitles[i], lbl(closeTitles[i] + "：工单明细内容。"));
                    closable.setTabClosable(i, true);
                }
                remainTitles.addAll(Arrays.asList(closeTitles));
                closable.addTabCloseListener(closeListener);
                tabsCloseEcho.setText("已还原 4 张标签——点 × 再次关闭");
            }
        });
        p.add(section("可关闭标签页（setTabClosable + addTabCloseListener）",
                ShowcaseSections.interactionArea("× 关闭 → addTabCloseListener 回调回显（索引为移除前值）",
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
        h.addTab("用户管理", lbl("用户管理：增删改查。"));
        h.addTab("角色权限", lbl("角色权限：RBAC 模型。"));
        h.addTab("操作日志", lbl("操作日志：审计追踪。"));
        return fixed(h, 440, 120);
    }

    private static JComponent demoBreadcrumb() {
        JPanel p = vstack();
        final JLabel echo = lbl("点击：—");
        AstBreadcrumb bc = new AstBreadcrumb(new ArrayList<String>(Arrays.asList("首页", "组件", "AstBreadcrumb")));
        bc.setSeparator("/");
        bc.setItemClickListener(new java.util.function.Consumer<Integer>() {
            public void accept(Integer idx) { echo.setText("点击：index " + idx); }
        });
        p.add(section("面包屑（分隔符 + 点击回调）",
                row(null, bc, echo)
        ));

        // ---- 展示矩阵 rollout 批 2：themeCompare——组件 idle 项对比度断言原硬编码 Color.WHITE
        //      对照面（暗色捕获必炸），已由 8b5d1ae 修复为 theme().getFillBlank()（暗色探针实证），
        //      豁免解除：8b5d1ae 前的原始说明见 rollout 批 2 报告 ----
        p.add(ShowcaseSections.themeCompare("AstBreadcrumb", new Supplier<JComponent>() {
            public JComponent get() {
                return new AstBreadcrumb(new ArrayList<String>(Arrays.asList("首页", "组件", "AstBreadcrumb")));
            }
        }));
        return p;
    }

    private static JComponent demoPagination() {
        JPanel p = vstack();
        final JLabel echo = lbl("当前页：3");
        AstPagination p1 = new AstPagination(200, 10, 3);
        p1.addPageChangeListener(new java.util.function.IntConsumer() {
            public void accept(int page) { echo.setText("当前页：" + page); }
        });
        AstPagination p2 = new AstPagination(120, 10, 2);
        p2.setSize(AstPagination.SIZE_SMALL);
        p.add(section("分页（默认 / 小号，页码变化回显）",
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
        AstDropdown dd = new AstDropdown("更多操作", new AstDropdown.Item[]{
                new AstDropdown.Item("导入数据", new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) { System.out.println("导入"); }}),
                new AstDropdown.Item("导出数据", new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) { System.out.println("导出"); }}),
                new AstDropdown.Item("归档", new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) { System.out.println("归档"); }}),
        });
        p.add(section("下拉菜单（点击触发器展开）",
                row(null, dd)
        ));

        // ---- 方向构造重载（批次④）：AstDropdown(String, Item[], AnimatedPopup.Direction.ABOVE)
        //      ——菜单向上展开（默认 BELOW），适合页面底部工具条 ----
        AstDropdown ddAbove = new AstDropdown("向上展开", new AstDropdown.Item[]{
                new AstDropdown.Item("置顶", null),
                new AstDropdown.Item("刷新列表", null),
        }, AnimatedPopup.Direction.ABOVE);
        p.add(section("方向构造重载（菜单向上展开）",
                row(null, ddAbove, lbl("AnimatedPopup.Direction.ABOVE（默认 BELOW）"))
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
        return new AstDropdown("更多操作", new AstDropdown.Item[]{
                new AstDropdown.Item("导入数据", null),
                new AstDropdown.Item("导出数据", null),
                new AstDropdown.Item("归档", null),
        });
    }

    private static JComponent demoSplitButton() {
        JPanel p = vstack();
        AstSplitButton sb = new AstSplitButton("保存");
        sb.setAction(new Runnable() { public void run() { System.out.println("[ComponentShowcase] split 主动作"); }});
        sb.setMenuSupplier(new Supplier<JComponent>() {
            public JComponent get() {
                JPanel m = new JPanel(new GridLayout(0, 1, 0, 2));
                m.add(new AstButton("另存为…", AstButton.DEFAULT, false));
                m.add(new AstButton("导出 PDF", AstButton.DEFAULT, false));
                m.add(new AstButton("打印预览", AstButton.DEFAULT, false));
                return m;
            }
        });
        // 禁用对照（批次④）：setEnabled(false)——主动作与菜单区一并灰化、点击无响应
        AstSplitButton sbDisabled = new AstSplitButton("保存");
        sbDisabled.setMenuSupplier(new Supplier<JComponent>() {
            public JComponent get() {
                JPanel m = new JPanel(new GridLayout(0, 1, 0, 2));
                m.add(new AstButton("另存为…", AstButton.DEFAULT, false));
                return m;
            }
        });
        sbDisabled.setEnabled(false);
        p.add(section("拆分按钮（主动作 + 菜单区）",
                row(null, sb, sbDisabled, lbl("右侧禁用（setEnabled false）"))
        ));

        // ---- 展示矩阵 rollout 批 2：尺寸档位 / 明暗对照 ----
        p.add(ShowcaseSections.sizeTierRow(new AstSplitButton("保存")));
        p.add(ShowcaseSections.themeCompare("AstSplitButton", new Supplier<JComponent>() {
            public JComponent get() { return splitButtonCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstSplitButton 页）：主动作 + 菜单区触发器静态形态。 */
    private static JComponent splitButtonCompareUnit() {
        AstSplitButton sb = new AstSplitButton("保存");
        sb.setMenuSupplier(new Supplier<JComponent>() {
            public JComponent get() {
                JPanel m = new JPanel(new GridLayout(0, 1, 0, 2));
                m.add(new AstButton("另存为…", AstButton.DEFAULT, false));
                m.add(new AstButton("导出 PDF", AstButton.DEFAULT, false));
                return m;
            }
        });
        return sb;
    }

    private static JComponent demoSteps() {
        JPanel p = vstack();
        AstSteps s = new AstSteps(Arrays.asList("注册账号", "完善信息", "验证邮箱", "完成"));
        s.setCurrent(1);
        p.add(section("步骤条（当前第 2 步）",
                row(null, s)
        ));
        AstSteps simple = new AstSteps(Arrays.asList("提交订单", "支付", "发货", "签收"));
        simple.setSimple(true);
        simple.setCurrent(2);
        p.add(section("简单模式（simple）",
                row(null, simple)
        ));

        // ---- 竖向 + 状态覆写 + 程序步进（批次④）：setDirection(VERTICAL) 竖向实例；
        //      setStepStatus 显式 SUCCESS（绿底对勾）/ ERROR（红底叉）覆盖 current 自动推导；
        //      next()/prev() 程序步进（末步/首步返回 false 不动），步进结果实时回显 ----
        final AstSteps vert = new AstSteps(Arrays.asList("领料", "装配", "质检", "入库"));
        vert.setDirection(AstSteps.Direction.VERTICAL);
        vert.setCurrent(1);
        vert.setStepStatus(0, AstSteps.Status.SUCCESS);
        vert.setStepStatus(2, AstSteps.Status.ERROR);
        final JLabel stepEcho = lbl("当前步：1（装配）· 首步 SUCCESS · 质检步 ERROR");
        AstButton prevStep = new AstButton("上一步");
        prevStep.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!vert.prev()) {
                    stepEcho.setText("已是第一步，prev() 返回 false 不动");
                } else {
                    stepEcho.setText("当前步：" + vert.getCurrent() + "（prev）");
                }
            }
        });
        AstButton nextStep = new AstButton("下一步", AstButton.PRIMARY, false);
        nextStep.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!vert.next()) {
                    stepEcho.setText("已是最后一步，next() 返回 false 不动");
                } else {
                    stepEcho.setText("当前步：" + vert.getCurrent() + "（next）");
                }
            }
        });
        p.add(section("竖向 + 状态覆写 + 程序步进（setDirection / setStepStatus / next / prev）",
                row(null, fixed(vert, 200, 244)),
                ShowcaseSections.interactionArea("next()/prev() 程序步进；显式状态不被步进覆盖",
                    row(null, prevStep, nextStep, stepEcho))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照
        //     （AstSteps 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstSteps", new Supplier<JComponent>() {
            public JComponent get() { return stepsCompareUnit(); }
        }));
        return p;
    }

    /** 明暗对照单元（AstSteps 页）：四步流程当前第 2 步。 */
    private static JComponent stepsCompareUnit() {
        AstSteps s = new AstSteps(Arrays.asList("注册账号", "完善信息", "验证邮箱", "完成"));
        s.setCurrent(1);
        return s;
    }

    private static JComponent demoSegmented() {
        JPanel p = vstack();
        final JLabel echo = lbl("选中：日（index 0）");
        AstSegmented seg = new AstSegmented();
        seg.addItem("日").addItem("周").addItem("月");
        seg.setSelectedIndex(0);
        seg.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int index) { echo.setText("选中：index " + index); }
        });
        AstSegmented icons = new AstSegmented();
        icons.addItem(new AstIcon(AstIcon.Type.CHECK))
             .addItem("新建", new AstIcon(AstIcon.Type.PLUS))
             .addItem("查找", new AstIcon(AstIcon.Type.SEARCH));
        icons.setSelectedIndex(1);
        AstSegmented disabled = new AstSegmented();
        disabled.addItem("列表").addItem("看板").addItem("日历");
        disabled.setSelectedIndex(2);
        disabled.setEnabled(false);
        p.add(section("分段控制器（文字 / 图标 / 禁用）— 顶部主题切换即它",
                row(null, seg, echo),
                row(null, icons, disabled, lbl("图标段 / 禁用"))
        ));

        // ---- 展示矩阵 rollout 批 2：尺寸档位 / 明暗对照 ----
        AstSegmented tierSeg = new AstSegmented();
        tierSeg.addItem("日").addItem("周").addItem("月");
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
        a.addItem("日").addItem("周").addItem("月");
        a.setSelectedIndex(1);
        AstSegmented d = new AstSegmented();
        d.addItem("列表").addItem("看板");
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
        AstStatistic users = new AstStatistic("活跃用户", 12864);
        users.setDelta(12.5);
        AstStatistic orders = new AstStatistic("订单量", 3021);
        orders.setDelta(-3.2);
        AstStatistic amount = new AstStatistic("成交额", 986500);
        amount.setFormat(java.text.NumberFormat.getNumberInstance());
        p.add(section("统计数值 / 增长率 delta",
                row(null, users, orders, amount)
        ));

        // ---- 展示矩阵：明暗对照 ----
        p.add(ShowcaseSections.themeCompare("AstStatistic", new Supplier<JComponent>() {
            public JComponent get() { return demoStatisticInner(); }
        }));

        // ---- attachSparkline 迷你趋势图（demo 补齐批 3）：统计值下挂 AstSparkline
        //     （varargs double 序列即整条曲线），随数值组件同宽绘制。
        AstStatistic yield = new AstStatistic("近 7 日产出（件）", 1826);
        yield.setDelta(8.4);
        yield.attachSparkline(new AstSparkline(1420, 1560, 1495, 1680, 1735, 1790, 1826));
        p.add(section("attachSparkline（统计值挂 7 点迷你趋势）",
                row(null, fixed(yield, 280, 120))
        ));
        return p;
    }

    private static JComponent demoStatisticInner() {
        JPanel p = vstack();
        AstStatistic users = new AstStatistic("活跃用户", 12864);
        users.setDelta(12.5);
        p.add(row(null, users));
        return p;
    }

    private static JComponent demoEmpty() {
        JPanel p = vstack();
        AstEmpty e1 = new AstEmpty("暂无数据");
        AstEmpty e2 = new AstEmpty("还没有项目，创建一个吧");
        e2.setIconType(AstIcon.Type.SEARCH);
        AstButton create = new AstButton("立即创建", AstButton.PRIMARY, false);
        e2.setAction(create);
        p.add(section("空状态（默认 / 自定义图标 + 动作按钮）",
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
        AstEmpty e3 = new AstEmpty("载具内无在制工件");
        e3.setImage(new javax.swing.ImageIcon(emptyImg));
        p.add(section("自定义图片空态（setImage：空料盒示意，代码生成图）",
                row(null, fixed(e3, 280, 200))
        ));
        return p;
    }

    /** 明暗对照单元（AstEmpty 页）：默认 / 自定义图标 + 动作按钮 两枚空状态。 */
    private static JComponent emptyCompareUnit() {
        AstEmpty e1 = new AstEmpty("暂无数据");
        AstEmpty e2 = new AstEmpty("还没有项目，创建一个吧");
        e2.setIconType(AstIcon.Type.SEARCH);
        e2.setAction(new AstButton("立即创建", AstButton.PRIMARY, false));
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
        final JLabel closeEcho = lbl("setOnClose 回调：未触发");
        AstCloseButton cb = new AstCloseButton();
        cb.setOnClose(new Runnable() {
            public void run() {
                closedCount[0]++;
                closeEcho.setText("setOnClose 回调：已触发 " + closedCount[0] + " 次");
            }
        });
        AstCloseButton cbDisabled = new AstCloseButton(32);
        cbDisabled.setEnabled(false);
        p.add(section("关闭按钮（默认 20 / 大号 32）",
                row(null, new AstCloseButton(), new AstCloseButton(32)),
                ShowcaseSections.interactionArea("点 × 触发 setOnClose 回调回显；右侧禁用态点击无响应",
                    row(null, cb, cbDisabled, lbl("禁用（setEnabled false）"), closeEcho))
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
        AstSection s = new AstSection("① 布局原语 · AstRow / AstColumn / AstSpace / AstPanel",
                "行+竖列+留白弹簧+面板双模式混排；FILL 撑满剩余宽，间距全部经 Space 档位");

        // AstRow：默认 SM(8) 行距；末格 AstRow.FILL 撑满剩余宽
        // （区块内容列默认按 preferred 宽堆叠——FILL 语义需把所在行拉满区块宽才可见）
        AstRow row = new AstRow();
        row.add(new AstTag("AstRow 默认 SM(8) 行距", AstTag.PRIMARY, false));
        row.add(new AstButton("按钮 A"));
        row.add(new AstButton("按钮 B"));
        row.add(fillCell("AstRow.FILL → 撑满剩余宽"), AstRow.FILL);
        s.getContentColumn().add(row, AstColumn.FILL_WIDTH);

        // AstColumn：块间 SM(8)；末项 AstColumn.FILL_WIDTH 撑满列宽
        AstColumn col = new AstColumn(Space.SM);
        AstInput prefInput = new AstInput("preferred 宽（columns=18）");
        prefInput.setColumns(18);
        col.add(prefInput);
        col.add(new AstInput("AstColumn.FILL_WIDTH → 撑满列宽"), AstColumn.FILL_WIDTH);
        s.getContentColumn().add(col, AstColumn.FILL_WIDTH);

        // AstSpace：定档水平留白 + hglue 弹簧（在 AstRow 里需 FILL 标记才吸收剩余宽）
        AstRow spacer = new AstRow();
        spacer.add(lbl("左"));
        spacer.add(AstSpace.h(Space.XL));
        spacer.add(lbl("← 隔 AstSpace.h(XL)"));
        spacer.add(AstSpace.hglue(), AstRow.FILL);
        spacer.add(lbl("hglue 弹簧(FILL) 推右 → 右"));
        s.getContentColumn().add(spacer, AstColumn.FILL_WIDTH);

        // AstRow 纵向对齐（批次④）：同行「高个按钮 + 矮个标签」的 VAlign 对照——
        // TOP 顶线 / BOTTOM 底线（默认 CENTER 已由本节其余行隐式演示）
        AstRow rTop = new AstRow(Space.SM, AstRow.VAlign.TOP);
        AstButton tallA = new AstButton("主操作", AstButton.PRIMARY, false);
        tallA.setSize(AstButton.SIZE_LARGE);
        rTop.add(tallA);
        rTop.add(lbl("VAlign.TOP：短项贴行顶"));
        rTop.add(new AstButton("普通项"));
        s.getContentColumn().add(rTop, AstColumn.FILL_WIDTH);
        AstRow rBottom = new AstRow(Space.SM, AstRow.VAlign.BOTTOM);
        AstButton tallB = new AstButton("主操作", AstButton.PRIMARY, false);
        tallB.setSize(AstButton.SIZE_LARGE);
        rBottom.add(tallB);
        rBottom.add(lbl("VAlign.BOTTOM：短项贴行底"));
        rBottom.add(new AstButton("普通项"));
        s.getContentColumn().add(rBottom, AstColumn.FILL_WIDTH);

        // AstSpace 竖向（批次④）：v(XL) 定档竖向留白 + vglue 竖向弹簧（推底）——
        // 弹簧需纵向弹性感知的宿主布局，这里用 BoxLayout.Y_AXIS 的 AstPanel(true)
        // （AstColumn 块级堆叠不吞竖向剩余高，vglue 无效）
        AstPanel vhost = new AstPanel(true);
        vhost.setPadding(Space.MD);
        vhost.setLayout(new BoxLayout(vhost, BoxLayout.Y_AXIS));
        JLabel vtop = lbl("上");
        vtop.setAlignmentX(Component.LEFT_ALIGNMENT);
        vhost.add(vtop);
        vhost.add(AstSpace.v(Space.XL));
        JLabel vmid = lbl("↓ 隔 AstSpace.v(XL)");
        vmid.setAlignmentX(Component.LEFT_ALIGNMENT);
        vhost.add(vmid);
        vhost.add(AstSpace.vglue());
        JLabel vbottom = lbl("vglue 竖向弹簧推底 → 下");
        vbottom.setAlignmentX(Component.LEFT_ALIGNMENT);
        vhost.add(vbottom);
        fixed(vhost, 340, 150);
        s.getContentColumn().add(vhost);

        // AstPanel：透明分组模式（背景由父级决定） vs 面板模式（fillBlank 底 + 边 + 圆角 + MD 内边距）
        AstRow panels = new AstRow(Space.MD);
        AstPanel transparent = new AstPanel();
        transparent.add(lbl("AstPanel() 透明分组：背景由父级决定"));
        fixed(transparent, 340, 64);
        AstPanel bordered = new AstPanel(true);
        bordered.setPadding(Space.MD);
        bordered.add(lbl("AstPanel(true) 面板 + setPadding(MD)"));
        fixed(bordered, 340, 64);
        panels.add(transparent);
        panels.add(bordered);
        s.add(panels);
        return s;
    }

    /** 第②节：AstGrid(2) 筛选区（末行 span=2 跨列）+ AstForm 双列表单（setLabelWidthAuto + setActions）。 */
    private static JComponent layoutGridFormSection() {
        AstSection s = new AstSection("② 结构层 · AstGrid 筛选区 + AstForm 双列表单",
                "AstGrid(2) 两列筛选区（操作行 span 跨两列）；AstForm 双列 + setActions");

        // 两列筛选区：Grid 顺序填充，查询/重置操作行跨两列
        AstGrid filter = new AstGrid(2);
        AstRow kw = new AstRow(Space.SM);
        kw.add(lbl("关键词"));
        AstInput kwInput = new AstInput("订单号 / 客户");
        kwInput.setColumns(16);
        kw.add(kwInput);
        filter.add(kw);
        AstRow st = new AstRow(Space.SM);
        st.add(lbl("状态"));
        st.add(new AstSelect(new String[]{"全部", "待付款", "已发货", "已完成"}));
        filter.add(st);
        AstRow ops = new AstRow(Space.SM);
        ops.add(new AstButton("查询", AstButton.PRIMARY, false));
        ops.add(new AstButton("重置"));
        filter.add(ops, 2);
        s.getContentColumn().add(filter, AstColumn.FILL_WIDTH); // 筛选区拉满区块宽（两列均分）

        // AstGrid(int, Space, Space) 构造重载（批次④）：自定义间距档——三列信息格取
        // 列距 LG(24) / 行距 XS(4)（单参构造默认 MD(16)/SM(8)），与上方筛选区对照
        AstGrid tight = new AstGrid(3, Space.LG, Space.XS);
        for (int i = 0; i < 6; i++) {
            tight.add(fillCell("格 " + (i + 1)));
        }
        s.getContentColumn().add(tight, AstColumn.FILL_WIDTH);

        // 双列表单：4 字段两行铺开 + 动作行（提交触发整表校验回显）
        final AstForm form = new AstForm();
        form.setColumns(2);
        form.setLabelWidthAuto();
        AstInput name = new AstInput("请输入姓名");
        name.setColumns(14);
        form.addField("姓名", name, new AstForm.RequiredRule());
        AstInput email = new AstInput("请输入邮箱");
        email.setColumns(14);
        form.addField("邮箱", email, new AstForm.EmailRule());
        form.addField("城市", new AstSelect(new String[]{"北京", "上海", "广州", "深圳"}));
        AstInput phone = new AstInput("请输入手机号");
        phone.setColumns(14);
        form.addField("手机号", phone, new AstForm.PhoneRule());
        final JLabel echo = lbl("点击「提交」触发整表校验");
        AstButton submit = new AstButton("提交", AstButton.PRIMARY, false);
        submit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                echo.setText(form.validateForm() ? "校验通过" : "校验失败：" + form.getErrors());
            }
        });
        form.setActions(submit, new AstButton("重置"), echo);
        s.add(form);
        return s;
    }

    /**
     * 第③节：AstListPage 列表页实景——AstGrid 筛选 + AstRow 工具行 + AstTable
     * 3 列×25 行假数据 + AstPagination 经 {@link AstListPage#bind} 联动（翻页真实切片）。
     */
    private static JComponent layoutListPageSection() {
        AstSection s = new AstSection("③ 模板层 · AstListPage 列表页实景",
                "筛选 + 工具行 + AstTable 3 列×25 行假数据 + 分页——bind 联动翻页真实可用");

        final AstTable table = new AstTable(new AstTable.Column[]{
                new AstTable.Column("订单号", 300),
                new AstTable.Column("客户", 300),
                new AstTable.Column("金额（元）", 240, AstTable.Align.RIGHT),
        });
        List<Object[]> allRows = new ArrayList<Object[]>();     // 25 行循环生成
        String[] customers = {"陈晨", "林芳", "王磊", "赵敏", "李强"};
        for (int i = 1; i <= 25; i++) {
            allRows.add(new Object[]{String.format("SO-2026-%04d", i),
                    customers[i % customers.length], i * 137 + 9});
        }

        // 筛选区：AstGrid(2)，操作行跨两列
        AstGrid filter = new AstGrid(2);
        AstRow kw = new AstRow(Space.SM);
        kw.add(lbl("关键词"));
        AstInput kwInput = new AstInput("订单号 / 客户");
        kwInput.setColumns(16);
        kw.add(kwInput);
        filter.add(kw);
        AstRow range = new AstRow(Space.SM);
        range.add(lbl("金额区间"));
        range.add(new AstSelect(new String[]{"全部", "0-1000", "1000-3000", "3000 以上"}));
        filter.add(range);
        AstRow ops = new AstRow(Space.SM);
        ops.add(new AstButton("查询", AstButton.PRIMARY, false));
        ops.add(new AstButton("重置"));
        filter.add(ops, 2);

        // 工具行：主操作居左，hglue 弹簧(FILL 标记)把「刷新」推到行尾
        AstRow toolbarRow = new AstRow();
        toolbarRow.add(new AstButton("新增订单", AstButton.PRIMARY, false));
        toolbarRow.add(new AstButton("批量导出"));
        toolbarRow.add(AstSpace.hglue(), AstRow.FILL);
        toolbarRow.add(new AstButton("刷新"));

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
        AstSection s = new AstSection("④ 结构层 · AstSplit 主从分栏 + AstContainer 尺寸可配",
                "AstSplit 1px 主题色分隔线可拖拽；AstContainer 页头/侧栏/页脚尺寸可配");

        // AstSplit：左主（组织多选）右从（详情面板）
        AstColumn master = new AstColumn(Space.SM);
        master.add(lbl("组织（主栏）"));
        String[] orgs = {"平台研发部", "业务中台部", "基础架构部", "质量保障部"};
        for (int i = 0; i < orgs.length; i++) {
            AstCheckbox cb = new AstCheckbox(orgs[i]);
            if (i == 0) cb.setSelected(true);
            master.add(cb);
        }
        AstPanel detail = new AstPanel(true);
        detail.setLayout(new BorderLayout(0, ThemeManager.getCurrent().getSpaceSm()));
        detail.setPadding(Space.MD);
        AstColumn detailCol = new AstColumn(Space.SM);
        detailCol.add(lbl("已选组织：平台研发部"));
        detailCol.add(lbl("成员 32 人 · 本季度交付 6 个项目"));
        detailCol.add(lbl("负责人：陈晨"));
        detail.add(detailCol, BorderLayout.NORTH);
        AstSplit split = new AstSplit(master, detail);
        fixed(split, 860, 200);
        s.add(split);

        // AstSplit 竖向分栏 + 权重（批次④）：setOrientation(VERTICAL_SPLIT) 上下布局；
        // setResizeWeight(0.7)——容器尺寸增减时增量空间 70% 分给上栏（默认 0.5 对半，
        // 拖动位置仍可自由调整，权重只决定「额外空间」的分配倾向）
        AstColumn topPane = new AstColumn(Space.XS);
        topPane.add(lbl("上栏（工单概览）· resizeWeight=0.7"));
        topPane.add(lbl("分隔线可拖拽；窗口变高时增量按权重 70/30 分配"));
        AstColumn bottomPane = new AstColumn(Space.XS);
        bottomPane.add(lbl("下栏（工序明细）· 剩余 30%"));
        AstSplit vsplit = new AstSplit(topPane, bottomPane);
        vsplit.setOrientation(javax.swing.JSplitPane.VERTICAL_SPLIT);
        vsplit.setResizeWeight(0.7);
        fixed(vsplit, 860, 180);
        s.add(vsplit);

        // AstContainer：三 setter 把默认 64/220/48 调成 48/180/40（均高于下限 40/160/32）
        AstContainer c = new AstContainer(AstContainer.HORIZONTAL);
        c.setHeaderHeight(48);
        c.setAsideWidth(180);
        c.setFooterHeight(40);
        JLabel head = lbl("Header 48px（默认 64）");
        head.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel aside = lbl("Aside 180px（默认 220）");
        aside.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel main = lbl("Main 主内容区");
        main.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel foot = lbl("Footer 40px（默认 48）");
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
        AstButton b = new AstButton("导出 PNG");
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                JFileChooser chooser = new JFileChooser();
                chooser.setSelectedFile(new File(name + ".png"));
                if (chooser.showSaveDialog(chart) != JFileChooser.APPROVE_OPTION) return;   // 用户取消：静默
                try {
                    File out = ChartExportUtil.writePNG(chart, chooser.getSelectedFile(), 2, null);
                    JOptionPane.showMessageDialog(chart, "已导出：" + out.getAbsolutePath(),
                            "导出成功", JOptionPane.INFORMATION_MESSAGE);
                } catch (IOException ex) {
                    JOptionPane.showMessageDialog(chart, "导出失败：" + String.valueOf(ex.getMessage()),
                            "导出错误", JOptionPane.ERROR_MESSAGE);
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
        bar.setTitle("月度收支");
        bar.setAxisNames("月份", "金额（元）");   // 轴名称（AstChart 基类）
        // 选中/取消都触发 ItemEvent：统一读 isSelected() 应用，保证开/关双向生效（退役 demo 惯例）
        final AstSwitch stacked = new AstSwitch();
        stacked.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) { bar.setStacked(stacked.isSelected()); }
        });
        // 「副轴」开关（通用双 Y 轴 V2）：开 = 「达成率」系列 setSeriesAxis(s, 1) 登记右副轴
        // + setSecondaryAxisName——金额（元）与百分比量纲分离，不互相压扁量程；
        // 默认关：系列隐藏 + 主轴登记，既有单轴观感零回归
        final Series rateSeries = new Series("达成率（%）", 96.2d, 104.8d, 88.5d);
        rateSeries.setVisible(false);
        final AstSwitch dualAxis = new AstSwitch();
        dualAxis.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                ChartData d = bar.getChartData();
                if (dualAxis.isSelected()) {
                    if (!d.getSeries().contains(rateSeries)) d.addSeries(rateSeries);
                    bar.setSeriesAxis(rateSeries, 1);
                    bar.setSecondaryAxisName("达成率（%）");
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
        final AstButton refLines = new AstButton("加参考线");
        refLines.addActionListener(new java.awt.event.ActionListener() {
            boolean added = false;
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!added) {
                    bar.addReferenceLine(20d, "目标 20", new Color(0x67C23A), false);
                    bar.addReferenceLine(28d, "阈值 28", new Color(0xF56C6C), true);
                    added = true;
                    refLines.setText("清除参考线");
                } else {
                    bar.clearReferenceLines();
                    added = false;
                    refLines.setText("加参考线");
                }
            }
        });
        JPanel p = vstack();
        p.add(caption("柱状图（分组 / 堆叠 / 双 Y 轴 / 横排 / 色板 / 参考线）"));
        p.add(row(null, fixed(bar, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstBarChart", bar),
                lbl("堆叠"), stacked, lbl("副轴"), dualAxis, lbl("副轴：达成率（%）走右轴")));
        p.add(row("属性：", lbl("横排"), horizontal, lbl("自定义配色"), palette,
                refLines, lbl("参考线：目标实线 + 阈值虚线（可增删）")));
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
        line.setTitle("2025 年城市月度销量对比（吨）");
        line.setAxisNames("月份", "销量（吨）");   // 轴名称（AstChart 基类）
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
        final Series rateSeries = new Series("不良率（%）",
                2.4d, 2.1d, 2.8d, 2.2d, 1.9d, 2.6d, 2.3d, 2.0d, 2.5d, 2.2d, 1.8d, 2.1d);
        rateSeries.setVisible(false);
        final AstSwitch dualAxis = new AstSwitch();
        dualAxis.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                ChartData d = line.getChartData();
                if (dualAxis.isSelected()) {
                    if (!d.getSeries().contains(rateSeries)) d.addSeries(rateSeries);
                    line.setSeriesAxis(rateSeries, 1);
                    line.setSecondaryAxisName("不良率（%）");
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
        p.add(caption("折线图（多系列对比 · 平滑 / 面积 / 双 Y 轴 / 实时滑动窗口）"));
        p.add(row(null, fixed(line, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstLineChart", line), lbl("平滑"), smooth,
                lbl("面积"), area, lbl("副轴"), dualAxis, lbl("实时"), realtime,
                lbl("实时：100ms 追加 + 40 点滑窗")));
        p.add(chartCompare("AstLineChart", new Supplier<JComponent>() {
            public JComponent get() { return newLineChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoPieChart() {
        final AstPieChart pie = newPieChart();
        pie.setTitle("流量来源");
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
        p.add(caption("饼图 / 环形图（引导线标签防重叠）"));
        p.add(row(null, fixed(pie, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstPieChart", pie),
                lbl("环形"), donut, lbl("图例竖排"), vLegend));
        p.add(chartCompare("AstPieChart", new Supplier<JComponent>() {
            public JComponent get() { return newPieChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoScatterChart() {
        final AstScatterChart scatter = newScatterChart();
        scatter.setTitle("销售分布");
        scatter.setAxisNames("广告投入", "销量");   // 轴名称（AstChart 基类）
        // 框选刷选开关（V5）：AstSwitch 接 setBrushEnabled，BrushListener 回调回显命中数
        final JLabel brushInfo = lbl("框选关");
        final AstSwitch brush = new AstSwitch();
        brush.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                scatter.setBrushEnabled(brush.isSelected());
                brushInfo.setText(brush.isSelected() ? "拖拽绘图区选择数据点" : "框选关");
            }
        });
        scatter.addBrushListener(new AstChart.BrushListener() {
            public void brushSelected(List<Integer> indices, List<double[]> points) {
                brushInfo.setText("框选：选中 " + indices.size() + " 个点");
            }
            public void brushCleared() { brushInfo.setText("框选：选区已清除"); }
        });
        // 「副轴」开关（散点双 Y 轴 V2+）：散点走 XYSeries，登记用 AstScatterChart 自有的
        // setSeriesAxis(XYSeries, 1)（基类 Series 版不适用），副轴名称仍走基类——
        // 销量（件）与转化率（%）量纲分离；默认关：系列隐藏，既有观感零回归
        final XYSeries rateSeries = new XYSeries("转化率（%）",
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
                    scatter.setSecondaryAxisName("转化率（%）");
                } else {
                    scatter.setSeriesAxis(rateSeries, 0);
                    scatter.setSecondaryAxisName(null);
                    d.removeXYSeries(rateSeries);
                }
            }
        });
        JPanel p = vstack();
        p.add(caption("散点图 / 气泡图（框选刷选 / 双 Y 轴）"));
        p.add(row(null, fixed(scatter, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstScatterChart", scatter), lbl("框选"), brush,
                lbl("副轴"), dualAxis, brushInfo));
        p.add(chartCompare("AstScatterChart", new Supplier<JComponent>() {
            public JComponent get() { return newScatterChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoRadarChart() {
        final AstRadarChart radar = newRadarChart();
        radar.setTitle("能力雷达");
        JPanel p = vstack();
        p.add(caption("雷达图（多维对比）"));
        p.add(row(null, fixed(radar, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstRadarChart", radar)));
        p.add(chartCompare("AstRadarChart", new Supplier<JComponent>() {
            public JComponent get() { return newRadarChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoBoxPlotChart() {
        final AstBoxPlotChart box = newBoxPlotChart();
        box.setTitle("三组评分分布");
        JPanel p = vstack();
        p.add(caption("箱线图（五数概括 / 异常点空心圆）"));
        p.add(row(null, fixed(box, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstBoxPlotChart", box)));
        p.add(chartCompare("AstBoxPlotChart", new Supplier<JComponent>() {
            public JComponent get() { return newBoxPlotChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoCandlestickChart() {
        final AstCandlestickChart candle = newCandlestickChart();
        candle.setTitle("近 12 日 K 线（滑块缩放）");
        // 涨跌配色切换：INTERNATIONAL（绿涨红跌）/ CHINA（红涨绿跌），统一读 isSelected() 双向生效
        final AstSwitch intl = new AstSwitch();
        intl.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                candle.setColorMode(intl.isSelected() ? ColorMode.INTERNATIONAL : ColorMode.CHINA);
            }
        });
        JPanel p = vstack();
        p.add(caption("K 线图（涨跌配色 / dataZoom 缩放）"));
        p.add(row(null, fixed(candle, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstCandlestickChart", candle), lbl("国际配色"), intl));
        p.add(chartCompare("AstCandlestickChart", new Supplier<JComponent>() {
            public JComponent get() { return newCandlestickChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoWaterfallChart() {
        final AstWaterfallChart waterfall = newWaterfallChart();
        waterfall.setTitle("月度收支增量");
        JPanel p = vstack();
        p.add(caption("瀑布图（增量分解 · 末项合计柱）"));
        p.add(row(null, fixed(waterfall, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstWaterfallChart", waterfall)));
        p.add(chartCompare("AstWaterfallChart", new Supplier<JComponent>() {
            public JComponent get() { return newWaterfallChart(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoFunnel() {
        final AstFunnel funnel = newFunnel();
        JPanel p = vstack();
        p.add(caption("转化漏斗（访问 → 咨询 → 成交）"));
        p.add(row(null, fixed(funnel, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstFunnel", funnel)));
        p.add(chartCompare("AstFunnel", new Supplier<JComponent>() {
            public JComponent get() { return newFunnel(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoGauge() {
        final AstGauge gauge = newGauge();
        // 「拖动设定」滑块（批次④）：setValue 驱动指针动画（animSlow 缓动，值域越界自动钳制）；
        // AstSlider 联动 + 回显当前值——拖动跨 60/85 阈值可见分段变色
        final AstSlider gaugeSlider = new AstSlider(0, 100, 72);
        final JLabel gaugeEcho = lbl("设备负载：72");
        gaugeSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent e) {
                int v = gaugeSlider.getValue();
                gauge.setValue(v);
                gaugeEcho.setText("设备负载：" + v);
            }
        });
        JPanel p = vstack();
        p.add(caption("仪表盘（阈值分段变色：正常 / 警告 / 危险 · 滑块联动 setValue）"));
        p.add(row(null, fixed(gauge, 300, 240)));
        p.add(row("操作：", exportPngButton("AstGauge", gauge),
                fixed(gaugeSlider, 200, 36), gaugeEcho, lbl("拖动滑块 → setValue 指针动画")));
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
        p.add(caption("访问热力图（NaN 空格 · 对数色标热切换）"));
        p.add(row(null, fixed(heat, CHART_W, 240)));
        p.add(row("操作：", exportPngButton("AstHeatmap", heat), lbl("对数色标"), logScale));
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
        p.add(caption("日历热力图（近 8 周活跃 · 对数色标热切换）"));
        p.add(row(null, fixed(cal, CHART_W, 140)));
        p.add(row("操作：", exportPngButton("AstCalendarHeatmap", cal), lbl("对数色标"), logScale));
        p.add(chartCompare("AstCalendarHeatmap", new Supplier<JComponent>() {
            public JComponent get() { return newCalendarHeatmap(); }
        }, 440, 120));
        return p;
    }

    private static JComponent demoSankey() {
        final AstSankey sankey = newSankey();
        JPanel p = vstack();
        p.add(caption("桑基图（能量流：电源 → 电网 → 用途）"));
        p.add(row(null, fixed(sankey, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstSankey", sankey)));
        p.add(chartCompare("AstSankey", new Supplier<JComponent>() {
            public JComponent get() { return newSankey(); }
        }, 440, 260));
        return p;
    }

    private static JComponent demoTreemap() {
        final AstTreemap treemap = newTreemap();
        JLabel hint = lbl("点击分组矩形下钻，drillUp 返回上一级");
        AstButton up = new AstButton("返回上一级");
        up.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) { treemap.drillUp(); }
        });
        JPanel p = vstack();
        p.add(caption("矩形树图（两层树 · 点击下钻）"));
        p.add(row(null, fixed(treemap, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstTreemap", treemap), up, hint));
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
        p.add(caption("迷你图（Sparkline：走势折线 / 柱状两形态）"));
        p.add(row(null, line, bars));
        p.add(row("操作：", exportPngButton("AstSparkline", line),
                lbl("嵌入 AstTable 趋势列 / AstStatistic 的压缩走势图")));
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
        rules.addItem("Nelson 全四");
        rules.addItem("仅 R1");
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
        final String runUpId = "连续3点递增";
        final AstButton customBtn = new AstButton("自定义规则：连续 3 点递增");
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
        p.add(caption("SPC 单值控制图（CL/UCL/LCL · Nelson 判异 · I-MR 联图 · Cp/Cpk 角标）"));
        p.add(row(null, fixed(cc, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstControlChart", cc),
                lbl("MR 副图"), mr, lbl("判异规则"), rules, customBtn));
        p.add(row(null, info));
        p.add(chartCompare("AstControlChart", new Supplier<JComponent>() {
            public JComponent get() { return newControlChart(); }
        }, 440, 260));
        return p;
    }

    /** 控制图页信息行刷新：判异点数（启用规则 ∪ 自定义规则并集）+ Cp/Cpk 能力摘要。 */
    private static void refreshControlInfo(AstControlChart cc, JLabel info) {
        String cap = cc.getCapabilitySummary();
        info.setText("判异点 " + cc.getViolations().size() + " 个"
                + (cap.isEmpty() ? "" : "　" + cap) + "（悬停失控点查看规则归因）");
    }

    private static JComponent demoParetoChart() {
        final AstParetoChart pareto = newParetoChart();
        JPanel p = vstack();
        p.add(caption("帕累托图（不良分类降序柱 + 累积 % 折线 + 80% 参考线）"));
        p.add(row(null, fixed(pareto, CHART_W, CHART_H)));
        p.add(row("操作：", exportPngButton("AstParetoChart", pareto),
                lbl("悬停柱顶查看频次 / 占比 / 累积 %")));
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
        w.setCategory(1, "良品", w.categoryColor(1));
        w.setCategory(2, "不良", w.categoryColor(2));
        w.setCategory(3, "边缘", w.categoryColor(3));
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
        p.add(caption("晶圆图（die 网格 · 缺陷分布 · 双晶圆比对模式）"));
        p.add(row(null, fixed(wafer, 340, 320)));
        p.add(row("操作：", exportPngButton("AstWaferMap", wafer),
                lbl("比对模式"), compare, lbl("红框 = 与基线异码 die；悬停查看 die 坐标与基线值")));
        p.add(chartCompare("AstWaferMap", new Supplier<JComponent>() {
            public JComponent get() { return newWaferComponent(); }
        }, 320, 300));
        return p;
    }

    private static JComponent demoGantt() {
        final AstGantt gantt = newGantt();
        JPanel p = vstack();
        p.add(caption("工单工序甘特（并行工序 · 状态类别 · 当前线 · 悬停气泡）"));
        p.add(row(null, fixed(gantt, CHART_W, 300)));
        p.add(row("操作：", exportPngButton("AstGantt", gantt),
                lbl("悬停色块查看工序起止；红 = 延误（OP40 外协）")));
        p.add(chartCompare("AstGantt", new Supplier<JComponent>() {
            public JComponent get() { return newGantt(); }
        }, 440, 240));
        return p;
    }

    // ---- 图表数据工厂（样本数据逐字保留自退役 AstChartDemo buildX；页面与明暗对照共用） ----

    private static AstBarChart newBarChart() {
        ChartData d = new ChartData(Arrays.asList("一", "二", "三"));
        d.addSeries(new Series("A", 10d, 30d, 20d));
        d.addSeries(new Series("B", 15d, 10d, 25d));
        return new AstBarChart(d);
    }

    /** 3 系列 × 12 月销量对比（退役 demo multiLinePage 样本）。 */
    private static AstLineChart newLineChart() {
        ChartData d = new ChartData(Arrays.asList(
                "1月", "2月", "3月", "4月", "5月", "6月",
                "7月", "8月", "9月", "10月", "11月", "12月"));
        d.addSeries(new Series("北京", 82d, 78d, 90d, 86d, 95d, 102d,
                118d, 112d, 96d, 88d, 92d, 108d));
        d.addSeries(new Series("上海", 70d, 74d, 68d, 82d, 88d, 94d,
                105d, 99d, 108d, 96d, 84d, 90d));
        d.addSeries(new Series("广州", 55d, 60d, 64d, 58d, 72d, 80d,
                86d, 92d, 84d, 76d, 68d, 74d));
        return new AstLineChart(d);
    }

    private static AstPieChart newPieChart() {
        ChartData d = new ChartData(Arrays.asList("甲", "乙", "丙"));
        d.addSeries(new Series("V", 40d, 30d, 30d));
        return new AstPieChart(d);
    }

    private static AstRadarChart newRadarChart() {
        ChartData d = new ChartData(Arrays.asList("产品", "价格", "服务", "速度"));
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
        g.setLabel("完成率");
        return g;
    }

    private static AstFunnel newFunnel() {
        ChartData d = new ChartData(Arrays.asList("访问", "咨询", "成交"));
        d.addSeries(new Series("转化", 100d, 60d, 30d));
        return new AstFunnel(d);
    }

    /** 12 根构造烛（阴阳混合），开 dataZoom 展示缩放滑块（退役 demo 样本）。 */
    private static AstCandlestickChart newCandlestickChart() {
        CandleData d = new CandleData(Arrays.asList(
                "1日", "2日", "3日", "4日", "5日", "6日",
                "7日", "8日", "9日", "10日", "11日", "12日"));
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
        ChartData d = new ChartData(Arrays.asList("薪资", "副业", "房租", "日用", "结余"));
        d.addSeries(new Series("收支", 120d, 80d, -40d, 60d, 220d));
        AstWaterfallChart c = new AstWaterfallChart(d);
        c.setTotalItem(4);
        return c;
    }

    /** 3 类目五数 + 各 1-2 异常点（异常点在须线之外，验证空心圆绘制）。 */
    private static AstBoxPlotChart newBoxPlotChart() {
        BoxPlotData d = new BoxPlotData();
        d.add("甲组", 60, 70, 78, 85, 95);
        d.addOutlier("甲组", 52);
        d.addOutlier("甲组", 102);
        d.add("乙组", 55, 65, 72, 80, 88);
        d.addOutlier("乙组", 45);
        d.add("丙组", 62, 71, 76, 83, 92);
        d.addOutlier("丙组", 99);
        return new AstBoxPlotChart(d);
    }

    private static AstHeatmap newHeatmap() {
        HeatmapData d = new HeatmapData(
                Arrays.asList("一", "二", "三"),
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
        TreemapNode tree = TreemapNode.group("全渠道", Arrays.asList(
                TreemapNode.group("华东", Arrays.asList(
                        TreemapNode.leaf("上海", 60), TreemapNode.leaf("苏州", 25),
                        TreemapNode.leaf("杭州", 18))),
                TreemapNode.group("华北", Arrays.asList(
                        TreemapNode.leaf("北京", 45), TreemapNode.leaf("天津", 20))),
                TreemapNode.leaf("华南", 30)));
        return new AstTreemap(tree);
    }

    /** 能量流三列样本：源 2（火电/水电）→ 中 1（电网）→ 目标 2（工业/民用）。 */
    private static AstSankey newSankey() {
        SankeyData d = new SankeyData();
        d.addNode("火电");
        d.addNode("水电");
        d.addNode("电网");
        d.addNode("工业");
        d.addNode("民用");
        d.addLink("火电", "电网", 60);
        d.addLink("水电", "电网", 40);
        d.addLink("电网", "工业", 55);
        d.addLink("电网", "民用", 45);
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
        c.setTitle("OP40 孔径 SPC 控制图（mm）");
        // X 轴名称在 I-MR 联图下定位 V1 未适配（组件 javadoc 口径），联图页不设
        c.setAxisNames(null, "孔径（mm）");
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
        c.setTitle("一周不良品分类帕累托（件）");
        c.setParetoData(
                new String[]{"划伤", "尺寸超差", "毛刺", "污渍", "装配错位", "焊点虚焊", "其他"},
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
        rows.add(Arrays.asList(new GanttBar(t0 + 8 * H, t0 + 11 * H, "下料 120 件", 3)));
        rows.add(Arrays.asList(                       // 并行工序：两班组同占一行
                new GanttBar(t0 + 11 * H, t0 + 14 * H, "车削·一班", 1),
                new GanttBar(t0 + 11 * H, t0 + 13 * H, "车削·二班", 1)));
        rows.add(Arrays.asList(new GanttBar(t0 + 14 * H, t0 + 17 * H, "铣键槽", 4)));
        rows.add(Arrays.asList(new GanttBar(t0 + 13 * H, t0 + 21 * H, "热处理·外协", 2)));
        rows.add(Arrays.asList(new GanttBar(t0 + 21 * H, t0 + 24 * H, "精磨", 1)));
        rows.add(Arrays.asList(new GanttBar(t0 + 32 * H, t0 + 34 * H, "终检", 4)));
        AstGantt g = new AstGantt();
        g.setGanttData(new GanttData(
                Arrays.asList("OP10 下料", "OP20 车削", "OP30 铣键槽",
                        "OP40 热处理", "OP50 精磨", "OP60 终检"),
                rows));
        g.setCategory(1, "进行中", g.categoryColor(1));   // 色取默认 token 派生墨回注（setCategory 须非 null）
        g.setCategory(2, "延误", g.categoryColor(2));
        g.setCategory(3, "已完成", g.categoryColor(3));
        g.setCategory(4, "待开工", g.categoryColor(4));
        g.setNowLine(Long.valueOf(t0 + 14 * H));
        return g;
    }

    // ==================== 自检 =====================

    /** 离屏绘制组件（断言渲染不抛异常；尺寸钳制防止超大面板）。 */
    private static void paintOffscreen(JComponent c) {
        Dimension d = c.getPreferredSize();
        int w = Math.max(1, Math.min(d.width <= 0 ? 320 : d.width, 900));
        int h = Math.max(1, Math.min(d.height <= 0 ? 120 : d.height, 720));
        c.setSize(w, h);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
    }

    /**
     * 无头自检（{@code java -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck}）：
     * ① 注册表完整性（条目数 ≥ {@link #MIN_REGISTRY}(83)、覆盖 {@link #EXPECTED_COMPONENTS} 全集、
     * 名字唯一、每分类非空、中文显示名全量合规 + 抽样 5 个中文名 + 中文/英文搜索命中
     * + MES 补齐批新项关键词可检出——registry 直查与菜单过滤双路径）；
     * ② 全量示例工厂无异常实例化（面板非 null 断言 + 构建计数）+ 离屏绘制；
     * ③ 首页概览构建 + AstIcon 方块网格
     * （60 格 / 每行恰好 10 枚换行 / 图标格内四向等距居中 / 无横向溢出 / 每格中文名 / 抽样 3 格）；
     * ④ 菜单过滤行数（全量 / 命中 / 无匹配只剩概览行）；⑤ AstProgressOverlay 真实安装/移除；
     * ⑥ 根骨架离屏绘制；⑦ 双主题 setCurrent 往返不抛异常 + 正文/底色对比度。
     * 全部通过打印 OK 后 {@code System.exit(0)}。
     */
    static void selfCheck() {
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
                    for (Map.Entry<String, List<Entry>> c : REGISTRY.entrySet()) {
                        assert !c.getValue().isEmpty() : "分类不得为空: " + c.getKey();
                        for (Entry e : c.getValue()) {
                            total++;
                            names.add(e.name);
                            assert e.keywords != null : "keywords 不得为 null: " + e.name;
                            assert e.factory != null : "factory 不得为 null: " + e.name;
                        }
                    }
                    assert total >= MIN_REGISTRY
                            : "注册表条目数须 ≥ " + MIN_REGISTRY + ", got " + total;
                    assert names.size() == total : "组件名必须唯一: names=" + names.size() + " total=" + total;
                    assert REGISTRY.size() >= 5 : "分类数须 ≥ 5, got " + REGISTRY.size();
                    for (String expect : EXPECTED_COMPONENTS) {
                        assert findEntry(expect) != null : "缺少组件 Entry: " + expect;
                    }
                    // ---- T3：试点组件 codeSample 必须配齐（8 组件试点）----
                    for (String pilot : PILOT_COMPONENTS) {
                        Entry pe = findEntry(pilot);
                        assert pe != null && pe.codeSample != null && !pe.codeSample.isEmpty()
                                : "试点组件缺 codeSample: " + pilot;
                    }
                    assert totalEntries() == total : "totalEntries 与遍历计数一致";

                    // ---- ①b 菜单中文化：displayName 全量合规 + 抽样 5 个中文名 + 中文/英文搜索命中 ----
                    Set<String> dispNames = new LinkedHashSet<String>();
                    for (Entry e : allEntries()) {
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
                        Entry e = findEntry(s[0]);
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
                            {"AstDynamicForm", "动态表单"}, {"AstWizard", "向导"},
                            {"AstAlarmPanel", "报警"}, {"AstListPage", "列表页"},
                            // 既有图表页新增能力开关同样可检索
                            {"AstLineChart", "双轴"}, {"AstLineChart", "实时"}, {"AstBarChart", "双轴"},
                    };
                    for (String[] hit : newEntryHits) {
                        Entry ne = findEntry(hit[0]);
                        assert ne != null && matches(ne, hit[1])
                                : "新组件 " + hit[0] + " 应可按关键词「" + hit[1] + "」检出";
                    }
                    buildMenu("扫码");
                    assert navPositions.containsKey("AstScanField") : "搜索「扫码」应命中 AstScanField";
                    buildMenu("帕累托");
                    assert navPositions.containsKey("AstParetoChart") : "搜索「帕累托」应命中 AstParetoChart";
                    buildMenu("");                         // 恢复全量导航键（⑤ 重建菜单会再次覆盖）

                    // ---- ② 根骨架 + 宿主窗口（ProgressOverlay 需要 JLayeredPane 祖先）----
                    frame = new JFrame("ComponentShowcase SC");
                    frame.setSize(1160, 720);
                    rootRef[0] = buildRoot();
                    frame.setContentPane(rootRef[0]);
                    frame.setVisible(true);

                    // ---- ③ 全量工厂实例化 + 离屏绘制（每条工厂真实实例化组件；
                    //      smoke 收口：非 null 断言 + 构建计数随 OK 行输出）----
                    int built = 0;
                    for (Entry e : allEntries()) {
                        JComponent panel = e.factory.get();     // 抛异常即失败
                        assert panel != null : "示例工厂应构建非 null 面板: " + e.name;
                        paintOffscreen(panel);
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
                    assert AstIcon.Type.values().length == 87 && ICON_NAMES_ZH.length == 87
                            : "图标总数应为 87, got types=" + AstIcon.Type.values().length
                              + " names=" + ICON_NAMES_ZH.length;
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
                        String expect = iconNameZh(cell.type);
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
                + " (min required " + MIN_REGISTRY + "), categories=" + REGISTRY.size()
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
