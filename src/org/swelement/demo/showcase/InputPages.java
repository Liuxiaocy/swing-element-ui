package org.swelement.demo.showcase;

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
import org.swelement.ui.AstMentions;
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
import org.swelement.demo.ShowcaseRegistry;
import org.swelement.demo.ShowcaseSections;

import static org.swelement.demo.showcase.ShowcaseKit.*;

/**
 * Showcase「demo.category.input」分类页（agent-ready P2 Task 3 自 ComponentShowcase 拆出）。
 * register() = 原 buildRegistry 内本分类 reg() 调用块原样搬移（注册顺序不变）；
 * 示例工厂方法逐行搬移，面板构造逻辑零改动。
 */
public final class InputPages {
    private InputPages() { }

    /** 注册本分类全部示例条目（顺序 = 原 buildRegistry 内注册顺序）。 */
    public static void register() {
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
        // F8 批（2026-10-29）：提及输入（@ 触发弹人选；H1 缺口入册）
        reg(CAT_INPUT, "AstMentions", AstMessages.get("demo.component.mentions"), AstMessages.get("demo.keywords.mentions"),
                new Supplier<JComponent>() { public JComponent get() { return demoMentions(); } });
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
    }

    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

    /** 提及输入（F8）：@ 弹人选；提及名单经回调回显（文档 listener 用法同构）。 */
    private static JComponent demoMentions() {
        JPanel p = vstack();
        final AstMentions m = new AstMentions();
        m.setItems("张三", "李四", "王五", "赵六");
        final AstMentions mDis = new AstMentions();
        mDis.setItems("张三", "李四");
        mDis.setEnabled(false);
        final JLabel mentioned = lbl(AstMessages.get("demo.mentions.nobody"));
        java.util.function.Consumer<java.util.List<String>> echo = new java.util.function.Consumer<java.util.List<String>>() {
            /** 提及变更回显（DocumentListener 线程 = EDT，直接 setText 安全）。 */
            public void accept(java.util.List<String> names) {
                mentioned.setText(AstMessages.getFmt("demo.mentions.listed", String.join("、", names)));
            }
        };
        // A5 弱引用纪律：addMentionListener 自 A5 起为弱引用多播（此前单槽强持），匿名实例无外部强引用
        // 会被 GC 后回显静默失效——经 client property 挂在事件源上强持，生命周期 = 组件（AstFilterBar
        // textWiredListeners 字段强持同款；不用静态表：showcase 每次进页重建面板，静态表会把旧面板树钉住泄漏）
        m.putClientProperty("demo.a5.mentionEcho", echo);
        m.addMentionListener(echo);
        p.add(section(AstMessages.get("demo.mentions.section"),
                row(null, m, mDis, lbl(AstMessages.get("demo.common.disabled")),
                        mentioned, lbl(AstMessages.get("demo.mentions.hint")))
        ));

        // ---- Enter 提交（W11-T3）：setSubmitListener(Consumer<String>)——弹层关 Enter /
        //      Ctrl+Enter 提交全文、Shift+Enter 换行；@ 候选弹层开时 Enter 仍为选中候选。
        //      独立实例（提交景专享，避免与上文提及景争父容器）。----
        final AstMentions ms = new AstMentions();
        ms.setItems("张三", "李四");
        final JLabel submitEcho = lbl(AstMessages.get("demo.mentions.submit-init"));
        final java.util.function.Consumer<String> onSubmit = new java.util.function.Consumer<String>() {
            /** 提交回显（键位路径 = EDT，直接 setText 安全）。 */
            public void accept(String text) {
                submitEcho.setText(AstMessages.getFmt("demo.mentions.submit-echo", text));
            }
        };
        // A5 弱引用纪律：submitListeners 为弱引用多播——client property 挂事件源强持（同上文 echo）
        ms.putClientProperty("demo.a5.mentionSubmit", onSubmit);
        ms.setSubmitListener(onSubmit);
        p.add(section(AstMessages.get("demo.mentions.submit-title"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.mentions.submit-hint"),
                        row(null, ms, submitEcho))
        ));

        // ---- 对象提及（W12-T2）：setItems(List<T>, Function) 名单提炼——@ 交互仍按名字，
        //      getMentionedItems() 与 getMentioned() 同序回对象本体（业务拿到真实载荷新通道）----
        final AstMentions mo = new AstMentions();
        java.util.List<AstTransfer.Item> staff = new java.util.ArrayList<AstTransfer.Item>();
        staff.add(new AstTransfer.Item("E-1001", "陈志强"));
        staff.add(new AstTransfer.Item("E-1002", "林晓芸"));
        staff.add(new AstTransfer.Item("E-1003", "赵国栋"));
        mo.setItems(staff, new java.util.function.Function<AstTransfer.Item, String>() {
            public String apply(AstTransfer.Item it) { return it.label; }
        });
        final JLabel objEcho = lbl(AstMessages.get("demo.mentions.w12-obj-init"));
        final java.util.function.Consumer<java.util.List<String>> objMentionEcho =
                new java.util.function.Consumer<java.util.List<String>>() {
            public void accept(java.util.List<String> names) {
                StringBuilder sb = new StringBuilder();
                for (Object it : mo.getMentionedItems()) {   // 对象通道：与 names 同序回本体
                    if (sb.length() > 0) sb.append("、");
                    sb.append(((AstTransfer.Item) it).key);
                }
                objEcho.setText(names.isEmpty()
                        ? AstMessages.get("demo.mentions.w12-obj-init")
                        : AstMessages.getFmt("demo.mentions.w12-obj-echo", sb.toString()));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详上文 echo）
        mo.putClientProperty("demo.a5.mentionObjEcho", objMentionEcho);
        mo.addMentionListener(objMentionEcho);

        // ---- 远程检索通道（W12-T2）：setSearchListener（独占槽）——文本变化即回调 (全文, sink)，
        //      任意线程 sink.accept(候选池) 回填；回填后组件自行按光标处 @ 查询词过滤（回填不回环），
        //      仍在名单内的名字保留对象映射（getMentionedItems 回对象本体）。
        //      2026-11-27 修复：监听只负责回「候选池」——原演示拿含 @ 的全文去筛姓名（"@x" 永远
        //      0 命中）再照回空表，第一个字符敲下去名单就被清空，此后 @ 再无任何反应。----
        mo.setSearchListener(new java.util.function.BiConsumer<String, java.util.function.Consumer<java.util.List<String>>>() {
            public void accept(String text, java.util.function.Consumer<java.util.List<String>> sink) {
                // 演示：模拟远端检索——取正在键入的 @ 查询词，远端按「文字包含 + 拼音（全拼/首字母缩写）」
                // 返回候选池（2026-11-29 用户实测：预过滤只按文字包含时，拼音查询回空池——组件侧的
                // 拼音匹配永远轮不到）；未处于 @ 触发中（空查询）回全量名单。真实场景替换为远程查询即可，
                // 过滤口径与组件本地一致（PinyinTable.matches：文字包含 + 纯 ASCII 字母时拼音双口径）。
                String q = trailingMentionQuery(text);
                java.util.List<String> pool = new java.util.ArrayList<String>();
                for (AstTransfer.Item it : staff) {
                    if (q.isEmpty() || org.swelement.framework.util.PinyinTable.matches(it.label, q)) pool.add(it.label);
                }
                sink.accept(pool);
            }
        });
        p.add(section(AstMessages.get("demo.mentions.w12-obj-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.mentions.w12-obj-tip"),
                        row(null, mo, objEcho))
        ));
        return p;
    }

    /**
     * 演示辅助（AstMentions 远程检索景）：取正在键入的 @ 查询词——自文本末尾向前到最近的 {@code @}、
     * 中间无空白的片段；末尾不在 @ 触发词内（无 @ 或其间有空白）返回空串。
     *
     * @param text 提及输入当前全文
     * @return @ 之后的查询词（未触发为空串）
     */
    private static String trailingMentionQuery(String text) {
        if (text == null) return "";
        int i = text.length() - 1;
        while (i >= 0 && !Character.isWhitespace(text.charAt(i)) && text.charAt(i) != '@') i--;
        return i >= 0 && text.charAt(i) == '@' ? text.substring(i + 1) : "";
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

        // ---- 只读编辑开关（W12-T1）：setEditable(false) 停输入不禁用——isEditable 读回 ----
        final AstInput roInput = new AstInput(AstMessages.get("demo.input.w12-ro-ph"));
        roInput.setColumns(12);
        roInput.setText("WO-2609-018");
        final AstButton roToggle = new AstButton(AstMessages.get("demo.input.w12-ro-toggle"));
        final JLabel roEcho = lbl(AstMessages.get("demo.input.w12-ro-edit"));
        roToggle.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                boolean next = !roInput.isEditable();
                roInput.setEditable(next);   // 只读=停输入（文本仍可选中复制），与 setEnabled(false) 禁用区分
                roEcho.setText(AstMessages.get(next
                        ? "demo.input.w12-ro-edit" : "demo.input.w12-ro-readonly"));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.input.w12-ro-tip"),
                row(null, roInput, roToggle, roEcho)));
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
        // 基础：搜索图标 + 输入 + 搜索按钮，回车/按钮触发 addSearchListener 回显
        final AstSearchInput search = new AstSearchInput(AstMessages.get("demo.search.placeholder"));
        search.setColumns(22);
        final JLabel echo = lbl(AstMessages.get("demo.search.echo-init"));
        final java.util.function.Consumer<String> onSearch = new java.util.function.Consumer<String>() {
            public void accept(String keyword) {
                echo.setText(AstMessages.getFmt("demo.search.echo", keyword));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        search.putClientProperty("demo.a5.searchEcho", onSearch);
        search.addSearchListener(onSearch);
        final AstSearchInput searchDis = new AstSearchInput(AstMessages.get("demo.search.placeholder"));
        searchDis.setColumns(16);
        searchDis.setEnabled(false);
        p.add(section(AstMessages.get("demo.search.section"),
                row(null, search, searchDis, lbl(AstMessages.get("demo.common.disabled")), echo),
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
        final java.util.function.Consumer<String> onLiveSearch = new java.util.function.Consumer<String>() {
            public void accept(String text) {
                advEcho.setText(AstMessages.get("demo.advint.echo-prefix") + text);
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        advSi.putClientProperty("demo.a5.liveSearchEcho", onLiveSearch);
        advSi.addSearchListener(onLiveSearch);
        JPanel advRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        advRow.setOpaque(false);
        advRow.add(advSi);
        advRow.add(advEcho);
        p.add(section(AstMessages.get("demo.search.advint-title"),
                lbl(AstMessages.get("demo.search.advint-hint")), advRow));

        // ---- 禁用级联（W12-T1）：setEnabled(false) 同步内嵌 input+button 双口——
        //      单独禁内层任何一口的漏配不再出现（T1 selfCheck 双口断言同口径）。----
        final AstSearchInput cascadeSi = new AstSearchInput(AstMessages.get("demo.search.placeholder"));
        cascadeSi.setColumns(18);
        final AstButton siDisable = new AstButton(AstMessages.get("demo.search.w12-disable"));
        final AstButton siEnable = new AstButton(AstMessages.get("demo.search.w12-enable"));
        siDisable.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { cascadeSi.setEnabled(false); }
        });
        siEnable.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { cascadeSi.setEnabled(true); }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.search.w12-tip"),
                row(null, cascadeSi, siDisable, siEnable)));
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

        // ---- 字数上限与只读（W12-T1）：setMaxLength 截断+右下角计数 / setEditable(false) 只读 ----
        AstTextArea limited = new AstTextArea(AstMessages.get("demo.textarea.w12-limit-ph"), 3, 16);
        limited.setMaxLength(10);   // 超限输入截为前缀，右下角出现「当前/上限」计数
        limited.setText(AstMessages.get("demo.textarea.w12-limit-text"));
        AstTextArea ro = new AstTextArea(AstMessages.get("demo.textarea.w12-ro-ph"), 3, 14);
        ro.setText(AstMessages.get("demo.textarea.w12-ro-text"));
        ro.setEditable(false);      // 只读：停输入不禁用（内容仍可选中复制）
        p.add(section(AstMessages.get("demo.textarea.w12-section"),
                row(null, limited, lbl(AstMessages.get("demo.textarea.w12-limit-hint")),
                        ro, lbl(AstMessages.get("demo.textarea.w12-ro-hint")))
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

        // ---- 表单集成（W9 FormValueProvider）：放进 AstForm 参与校验/取值/回填 ----
        final AstForm ffForm = new AstForm();
        final String ffLabel = AstMessages.get("demo.float-field.form-label");
        AstFloatField ffEquip = new AstFloatField(AstMessages.get("demo.float-field.form-ph"));
        ffForm.addField(ffLabel, ffEquip, new AstForm.RequiredRule());
        final JLabel ffEcho = lbl(AstMessages.get("demo.float-field.form-echo-init"));
        AstButton ffValidate = new AstButton(AstMessages.get("demo.form.validate"), AstButton.Type.PRIMARY, false);
        ffValidate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (ffForm.validateField(ffLabel)) {
                    ffEcho.setText(AstMessages.getFmt("demo.float-field.form-echo",
                            ffForm.getValues().get(ffLabel)));   // 机器格式 = 输入文本
                } else {
                    ffEcho.setText(AstMessages.getFmt("demo.form.fail", ffForm.getErrors()));
                }
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.float-field.form-tip"),
                row(null, ffForm, ffValidate, ffEcho)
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
        // addValueListener 值变化监听：步进/提交即时回显
        final AstInputNumber liveNum = new AstInputNumber(0, 100, 1, 10);
        final JLabel numEcho = lbl(AstMessages.get("demo.input-number.echo-init"));
        final java.util.function.Consumer<Double> onNumValue = new java.util.function.Consumer<Double>() {
            public void accept(Double v) { numEcho.setText(AstMessages.getFmt("demo.input-number.echo", v)); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        liveNum.putClientProperty("demo.a5.numEcho", onNumValue);
        liveNum.addValueListener(onNumValue);
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.input-number.tip"),
                row(null, liveNum, numEcho)));
        // ---- 高级交互（2026-10-23 二期）提示节 ----
        p.add(section(AstMessages.get("demo.input-number.advint-title"),
                lbl(AstMessages.get("demo.input-number.advint-hint"))));

        // ---- 量程/步进运行时调整 + 可空语义（W12-T1/T5）：setRange·setStep 即时生效；
        //      clear() 显式进空态（占位显示、getFormValue ""），getValueOrNull 判空——
        //      写值（步进/输入）恒解除空态。----
        final AstInputNumber dynNum = new AstInputNumber(0, 100, 1, 10);
        dynNum.setPlaceholder(AstMessages.get("demo.input-number.w12-ph"));
        final JLabel numEcho2 = lbl(echoNum(dynNum));
        final AstButton rangeBtn = new AstButton(AstMessages.get("demo.input-number.w12-range"));
        rangeBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dynNum.setRange(0, 10);   // 运行时收窄量程：越界值经 setValue 通道滚动钳制回边界
                dynNum.setStep(2);
                numEcho2.setText(echoNum(dynNum));
            }
        });
        final AstButton numClear = new AstButton(AstMessages.get("demo.input-number.w12-clear"));
        numClear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dynNum.clear();   // 显式进空态：占位显示、getFormValue ""、getValueOrNull null
                numEcho2.setText(echoNum(dynNum));
            }
        });
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        final java.util.function.Consumer<Double> onNumValue2 = new java.util.function.Consumer<Double>() {
            public void accept(Double v) { numEcho2.setText(echoNum(dynNum)); }
        };
        dynNum.putClientProperty("demo.a5.numEcho2", onNumValue2);
        dynNum.addValueListener(onNumValue2);
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.input-number.w12-tip"),
                row(null, dynNum, rangeBtn, numClear, numEcho2)));
        return p;
    }
    /** W12-T5 数字可空回显：getValueOrNull 空/非空两态一行（getFormValue 同屏对照）。 */
    private static String echoNum(AstInputNumber n) {
        Double v = n.getValueOrNull();
        return AstMessages.getFmt("demo.input-number.w12-echo", v, n.getFormValue());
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
        AstSelect disSel = new AstSelect(new String[]{AstMessages.get("demo.city.beijing"),
                AstMessages.get("demo.city.shanghai"), AstMessages.get("demo.city.guangzhou")});
        disSel.setEnabled(false);
        p.add(section(AstMessages.get("demo.select.single-section"),
                row(null, single, disSel, lbl(AstMessages.get("demo.common.disabled")),
                        lbl(AstMessages.get("demo.select.open-hint")))
        ));

        // ---- W2-3：远程搜索 + allowCreate（模拟服务端 300ms · 去抖走主题 token；选中集随刷新保留）----
        AstSelect remote = new AstSelect(false, true);
        remote.setAllowCreate(true);
        remote.setRemoteOptionsProvider(new AstSelect.RemoteOptionsProvider() {
            /** 模拟服务端：键入检索 300ms 延迟；空关键词（面板初开）免延迟直接回池——
             * 2026-11-30 用户实测：面板先显示、数据隔一会才到；本地即可给的初屏数据直接显示，
             * 键入检索仍保留模拟延迟以演示去抖/取数态。 */
            public java.util.List<AstSelect.Option> fetch(String keyword) throws Exception {
                if (keyword == null || keyword.isEmpty()) return pool(keyword);
                Thread.sleep(300);
                return pool(keyword);
            }

            /** 候选池：空关键词全量，键入按包含过滤。 */
            private java.util.List<AstSelect.Option> pool(String keyword) {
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
        multi.setOptionDisabled("scala", true);   // 运行时禁用：按值定位后以禁用实例替换（弹层灰显不可点）
        p.add(section(AstMessages.get("demo.select.multi-section"),
                row(null, multi, lbl(AstMessages.get("demo.select.opt-disable-hint")))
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

        // ---- 多选回显 + 占位（W12-T3）：setSelectedValues 按值集合替换回填（未匹配忽略）；
        //      getSelectedValues 读回值集；单选空选择显示 setPlaceholder 占位文本 ----
        AstSelect valueSel = new AstSelect(true, false);
        valueSel.addOption(new AstSelect.Option(AstMessages.get("demo.select.w12-op-grind"), "grind"));
        valueSel.addOption(new AstSelect.Option(AstMessages.get("demo.select.w12-op-assemble"), "assemble"));
        valueSel.addOption(new AstSelect.Option(AstMessages.get("demo.select.w12-op-inspect"), "inspect"));
        valueSel.setSelectedValues(java.util.Arrays.asList("grind", "inspect"));   // 按值回填两项
        AstSelect phSel = new AstSelect(new String[]{AstMessages.get("demo.city.beijing"),
                AstMessages.get("demo.city.shanghai"), AstMessages.get("demo.city.guangzhou")});
        phSel.setPlaceholder(AstMessages.get("demo.select.w12-ph"));
        p.add(section(AstMessages.get("demo.select.w12-section"),
                row(null, valueSel, lbl(AstMessages.get("demo.select.w12-values-hint"))),
                row(null, phSel, lbl(AstMessages.get("demo.select.w12-ph-hint")))
        ));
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
        AstInput disAcIn = new AstInput(AstMessages.get("demo.autocomplete.placeholder"));
        disAcIn.setColumns(14);
        AstAutoComplete acDis = new AstAutoComplete(disAcIn);
        acDis.setSuggestions("Swing", "SWT");
        acDis.setEnabled(false);
        p.add(section(AstMessages.get("demo.autocomplete.section"),
                row(null, ac, acDis, lbl(AstMessages.get("demo.common.disabled")))
        ));

        // ---- 展示矩阵 rollout 批 1：尺寸档位 / 明暗对照 ----
        AstInput tierAcInput = new AstInput(AstMessages.get("demo.autocomplete.tier"));
        tierAcInput.setColumns(14);
        p.add(ShowcaseSections.sizeTierRow(new AstAutoComplete(tierAcInput)));
        p.add(ShowcaseSections.themeCompare("AstAutoComplete", new Supplier<JComponent>() {
            public JComponent get() { return autoCompleteCompareUnit(); }
        }));

        // ---- 表单集成（W9 FormValueProvider）：放进 AstForm 参与校验/取值（确认候选即文本）----
        final AstForm acForm = new AstForm();
        final String acLabel = AstMessages.get("demo.autocomplete.form-label");
        AstInput acFormIn = new AstInput(AstMessages.get("demo.autocomplete.form-ph"));
        acFormIn.setColumns(14);
        AstAutoComplete acField = new AstAutoComplete(acFormIn);
        acField.setSuggestions("SMT-01", "SMT-02", "AOI-01", "ASM-03");
        acForm.addField(acLabel, acField, new AstForm.RequiredRule());
        final JLabel acFormEcho = lbl(AstMessages.get("demo.autocomplete.form-echo-init"));
        AstButton acValidate = new AstButton(AstMessages.get("demo.form.validate"), AstButton.Type.PRIMARY, false);
        acValidate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (acForm.validateField(acLabel)) {
                    acFormEcho.setText(AstMessages.getFmt("demo.autocomplete.form-echo",
                            acForm.getValues().get(acLabel)));   // 取值 = 内嵌输入框文本
                } else {
                    acFormEcho.setText(AstMessages.getFmt("demo.form.fail", acForm.getErrors()));
                }
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.autocomplete.form-tip"),
                row(null, acForm, acValidate, acFormEcho)
        ));

        // ---- 对象候选（W12-T2）：setSuggestions(List<T>, Function) 提炼文案——弹层显示提炼值，
        //      addObjectCompletionListener 回对象本体（字符串通道 addCompletionListener 同存双轨）；
        //      下行 provider 键入停顿防抖后取候选（contains 过滤仍生效——如实口径）----
        AstInput eqIn = new AstInput(AstMessages.get("demo.autocomplete.w12-obj-ph"));
        eqIn.setColumns(16);
        AstAutoComplete eqAc = new AstAutoComplete(eqIn);
        java.util.List<AstTransfer.Item> eqs = new java.util.ArrayList<AstTransfer.Item>();
        eqs.add(new AstTransfer.Item("EQ-001", "SMT 贴片机-01"));
        eqs.add(new AstTransfer.Item("EQ-002", "SMT 贴片机-02"));
        eqs.add(new AstTransfer.Item("EQ-010", "AOI 检测机-01"));
        eqs.add(new AstTransfer.Item("EQ-020", "回流焊-01"));
        eqAc.setSuggestions(eqs, new java.util.function.Function<AstTransfer.Item, String>() {
            public String apply(AstTransfer.Item it) { return it.label; }
        });
        final JLabel eqEcho = lbl(AstMessages.get("demo.autocomplete.w12-obj-init"));
        final java.util.function.Consumer<Object> onEqCompletion = new java.util.function.Consumer<Object>() {
            public void accept(Object v) {
                eqEcho.setText(AstMessages.getFmt("demo.autocomplete.w12-obj-echo",
                        ((AstTransfer.Item) v).key, ((AstTransfer.Item) v).label));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        eqAc.putClientProperty("demo.a5.eqEcho", onEqCompletion);
        eqAc.addObjectCompletionListener(onEqCompletion);
        p.add(section(AstMessages.get("demo.autocomplete.w12-obj-section"),
                row(null, eqAc, eqEcho)
        ));

        // ---- 远程候选供给器（W12-T2）：setSuggestionProvider 后台防抖取候选（结果仍按
        //      contains 过滤、至多 8 条——与本地候选同管道，如实口径见 docs）----
        AstInput remoteIn = new AstInput(AstMessages.get("demo.autocomplete.w12-provider-ph"));
        remoteIn.setColumns(16);
        AstAutoComplete remoteAc = new AstAutoComplete(remoteIn);
        remoteAc.setSuggestionProvider(new java.util.function.Function<String, java.util.List<String>>() {
            public java.util.List<String> apply(String keyword) {
                java.util.List<String> out = new java.util.ArrayList<String>();
                String[] pool = {"WO-2609-018", "WO-2609-021", "WO-2610-001", "WO-2611-005"};
                for (String s : pool) {
                    if (s.contains(keyword)) out.add(s);   // 模拟服务端检索
                }
                return out;
            }
        });
        p.add(section(AstMessages.get("demo.autocomplete.w12-provider-section"),
                row(null, remoteAc, lbl(AstMessages.get("demo.autocomplete.w12-provider-hint")))
        ));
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

        // ---- Group 多选族（W13-T5）：分号拼接串约定（getSelectedItems/setSelectedItems）+
        //      达限阻断（setMax 后超额勾选被静默拦截——组值不变、回调不触发）+ 整组回调；
        //      Group 不入 FormValueProvider 面（AstForm 取值不收 Group——W13 登记）----
        final AstCheckbox.Group w13Grp = new AstCheckbox.Group();
        AstCheckbox w13g1 = new AstCheckbox(AstMessages.get("demo.checkbox.w13-op-a"));
        AstCheckbox w13g2 = new AstCheckbox(AstMessages.get("demo.checkbox.w13-op-b"));
        AstCheckbox w13g3 = new AstCheckbox(AstMessages.get("demo.checkbox.w13-op-c"));
        w13Grp.add(w13g1);
        w13Grp.add(w13g2);
        w13Grp.add(w13g3);
        w13Grp.setMax(2);   // 达限：已选 2 件再勾第 3 件被阻断（无状态变化 → 回调不触发）
        final JLabel w13GrpEcho = lbl(AstMessages.get("demo.checkbox.w13-init"));
        final java.util.function.Consumer<String> onW13Grp = new java.util.function.Consumer<String>() {
            public void accept(String items) {
                w13GrpEcho.setText(AstMessages.getFmt("demo.checkbox.w13-echo",
                        items == null || items.isEmpty() ? "''" : items));
            }
        };
        // A5 弱引用纪律：Group 非 JComponent（无 client property 口）——强持挂首成员组件上
        // （生命周期 = 面板；组监听表为弱引用，匿名实例无外部强引用会被 GC 后静默失效）
        w13g1.putClientProperty("demo.a5.w13GrpEcho", onW13Grp);
        w13Grp.addChangeListener(onW13Grp);
        AstButton w13GrpFill = new AstButton(AstMessages.get("demo.checkbox.w13-fill"));
        w13GrpFill.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // 分号串回填：列出的勾选、未列出的取消（整组替换语义；达限项静默不生效）
                w13Grp.setSelectedItems(AstMessages.get("demo.checkbox.w13-op-a")
                        + ";" + AstMessages.get("demo.checkbox.w13-op-c"));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.checkbox.w13-tip"),
                row(null, w13g1, w13g2, w13g3, w13GrpFill, w13GrpEcho)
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
        AstRadio rDis = new AstRadio(AstMessages.get("demo.common.disabled"));
        rDis.setEnabled(false);
        p.add(section(AstMessages.get("demo.radio.section"),
                row(null, r1, r2, r3, rDis, lbl(AstMessages.get("demo.common.disabled")))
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

        // ---- 整组回调 + 索引口（W13-T2）：addChangeListener 回新选中件（互斥落定后触发；
        //      clearSelection/取消因无「新选中件」不回调）；setSelectedIndex 经成员
        //      setSelected(true) 通道（互斥与回调同源）；getSelectedIndex 与 getSelected()
        //      的 null 口径互补——无选中 -1 ----
        final AstRadio.Group w13g = new AstRadio.Group();
        AstRadio w13r1 = new AstRadio(AstMessages.get("demo.radio.w13-opt-a"));
        AstRadio w13r2 = new AstRadio(AstMessages.get("demo.radio.w13-opt-b"));
        AstRadio w13r3 = new AstRadio(AstMessages.get("demo.radio.w13-opt-c"));
        w13g.add(w13r1);
        w13g.add(w13r2);
        w13g.add(w13r3);
        final JLabel w13GEcho = lbl(AstMessages.get("demo.radio.w13-init"));
        final java.util.function.Consumer<AstRadio> onW13Group = new java.util.function.Consumer<AstRadio>() {
            public void accept(AstRadio r) {
                w13GEcho.setText(AstMessages.getFmt("demo.radio.w13-echo", r.getText(),
                        Integer.valueOf(w13g.getSelectedIndex())));
            }
        };
        // A5 弱引用纪律：Radio.Group 非 JComponent（无 client property 口）——强持挂首成员
        // 单选钮上（生命周期 = 面板；组监听表为弱引用，详 demoMentions）
        w13r1.putClientProperty("demo.a5.w13GroupEcho", onW13Group);
        w13g.addChangeListener(onW13Group);
        AstButton w13Pick = new AstButton(AstMessages.get("demo.radio.w13-pick"));
        w13Pick.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w13g.setSelectedIndex(0);   // 索引口：越界抛 IndexOutOfBoundsException 且不改组状态
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.radio.w13-tip"),
                row(null, w13r1, w13r2, w13r3, w13Pick, w13GEcho)
        ));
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
        AstTriStateCheckBox t4 = new AstTriStateCheckBox();
        t4.setState(AstTriStateCheckBox.State.INDETERMINATE);   // 半选 + 禁用叠加态
        t4.setEnabled(false);
        p.add(section(AstMessages.get("demo.tri-state.section"),
                row(null, t1, lbl(AstMessages.get("demo.tri-state.unchecked")), t2,
                        lbl(AstMessages.get("demo.tri-state.indeterminate")), t3,
                        lbl(AstMessages.get("demo.tri-state.checked")), t4,
                        lbl(AstMessages.get("demo.common.disabled")))
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstTriStateCheckBox 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstTriStateCheckBox", new Supplier<JComponent>() {
            public JComponent get() { return triStateCheckBoxCompareUnit(); }
        }));

        // ---- 表单集成（W9 FormValueProvider）：三态机器串 "true"/"false"/"null"（半选）----
        final AstForm tsForm = new AstForm();
        final String tsLabel = AstMessages.get("demo.tri-state.form-label");
        final AstTriStateCheckBox tsField = new AstTriStateCheckBox();
        tsField.setState(AstTriStateCheckBox.State.INDETERMINATE);
        tsForm.addField(tsLabel, tsField);
        final JLabel tsEcho = lbl(AstMessages.get("demo.tri-state.form-echo-init"));
        AstButton tsCycle = new AstButton(AstMessages.get("demo.tri-state.form-cycle"));
        tsCycle.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                tsField.doClick();   // 循环推进：半选 → 选中 → 未选
                tsEcho.setText(AstMessages.getFmt("demo.tri-state.form-echo",
                        tsForm.getValues().get(tsLabel)));
            }
        });
        AstButton tsFill = new AstButton(AstMessages.get("demo.tri-state.form-fill"));
        tsFill.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                tsForm.setValues(java.util.Collections.singletonMap(tsLabel, "null"));   // 回填半选
                tsEcho.setText(AstMessages.getFmt("demo.tri-state.form-echo",
                        tsForm.getValues().get(tsLabel)));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.tri-state.form-tip"),
                row(null, tsForm, tsCycle, tsFill, tsEcho)
        ));

        // ---- 文本形态（W13-T3）：text 构造 / setText 换标签——方框靠左 + 右侧标签文本
        //      （首选宽随文本拓宽），AccessibleName 合成「标签，状态名」；null 归一空串
        //      回无标签形态（既有 24×24 口径零变化）----
        AstTriStateCheckBox w13t1 = new AstTriStateCheckBox(AstMessages.get("demo.tri-state.w13-text"));
        w13t1.setState(AstTriStateCheckBox.State.INDETERMINATE);
        AstTriStateCheckBox w13t2 = new AstTriStateCheckBox();
        w13t2.setText(AstMessages.get("demo.tri-state.w13-text-swap"));
        p.add(section(AstMessages.get("demo.tri-state.w13-section"),
                row(null, w13t1, w13t2, lbl(AstMessages.get("demo.tri-state.w13-hint")))
        ));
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

        // ---- 变体扩展（2026-12-06，二轮优化）：文字描述 / 内嵌文字 / 自定义图标 / 加载状态 ----
        // 文字描述（旁注模式）：开关固定居左、文字固定居右、内容随状态切换
        //（二轮裁定：去掉原「文字换边」跳动感）
        AstSwitch withText = new AstSwitch();
        withText.setActiveText(AstMessages.get("demo.switch.text-on"));
        withText.setInactiveText(AstMessages.get("demo.switch.text-off"));
        withText.setSelected(true);
        AstSwitch withTextOff = new AstSwitch();
        withTextOff.setActiveText(AstMessages.get("demo.switch.text-on"));
        withTextOff.setInactiveText(AstMessages.get("demo.switch.text-off"));
        p.add(section(AstMessages.get("demo.switch.text-section"),
                row(null, withText, withTextOff)
        ));

        // 内嵌文字（inlinePrompt 变体）：文字显示在轨道点内与滑块相反一侧（白墨小字）
        AstSwitch inlineOn = new AstSwitch();
        inlineOn.setInlinePrompt(true);
        inlineOn.setActiveText(AstMessages.get("demo.switch.inline-on"));
        inlineOn.setInactiveText(AstMessages.get("demo.switch.inline-off"));
        inlineOn.setSelected(true);
        AstSwitch inlineOff = new AstSwitch();
        inlineOff.setInlinePrompt(true);
        inlineOff.setActiveText(AstMessages.get("demo.switch.inline-on"));
        inlineOff.setInactiveText(AstMessages.get("demo.switch.inline-off"));
        p.add(section(AstMessages.get("demo.switch.inline-section"),
                row(null, inlineOn, inlineOff)
        ));

        // 自定义图标：内置轨道内白色墨（开态 EYE 居左空白区 / 关态 EYE_OFF 居右空白区）
        AstSwitch withIcon = new AstSwitch();
        withIcon.setActiveIcon(AstIcon.Type.EYE);
        withIcon.setInactiveIcon(AstIcon.Type.EYE_OFF);
        withIcon.setSelected(true);
        AstSwitch withIconOff = new AstSwitch();
        withIconOff.setActiveIcon(AstIcon.Type.EYE);
        withIconOff.setInactiveIcon(AstIcon.Type.EYE_OFF);
        p.add(section(AstMessages.get("demo.switch.icon-section"),
                row(null, withIcon, withIconOff)
        ));

        // 加载状态（二轮裁定）：标记连续旋转 + 视觉向禁用态看齐（与正常开关有区分）+
        // 交互阻止（点击/拖拽/键盘）；程序 setSelected 不受限。静态展示景（不挂异步
        // Timer——离页即弃的演示页不带定时器纪律负担；旋转由组件内部 loadSpin 驱动）
        AstSwitch loadingOn = new AstSwitch();
        loadingOn.setSelected(true);
        loadingOn.setLoading(true);
        AstSwitch loadingOff = new AstSwitch();
        loadingOff.setLoading(true);
        p.add(section(AstMessages.get("demo.switch.loading-section"),
                row(null, loadingOn, lbl(AstMessages.get("demo.switch.loading-on")),
                        loadingOff, lbl(AstMessages.get("demo.switch.loading-on")))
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

        // ---- 翻转前拦截（W13-T3）：setBeforeChange 谓词入参=拟翻转目标态，返回 false 否决
        //      当次翻转（状态/回调均不变）——前三路（鼠标点击/拖拽落定/键盘）受拦；
        //      程序式 setSelected/setFormValue 不受约束；veto ≠ 禁用（单次否决，enabled 不变）----
        final AstSwitch w13Guard = new AstSwitch();
        w13Guard.setSelected(true);
        final JLabel w13GuardEcho = lbl(AstMessages.get("demo.switch.w13-init"));
        w13Guard.setBeforeChange(new java.util.function.Predicate<Boolean>() {
            public boolean test(Boolean target) {
                boolean allow = !target;   // 拟翻转「开」一律拦截：单次否决，状态停原侧
                w13GuardEcho.setText(AstMessages.get(allow
                        ? "demo.switch.w13-allow" : "demo.switch.w13-veto"));
                return allow;
            }
        });
        AstButton w13ProgOn = new AstButton(AstMessages.get("demo.switch.w13-prog"));
        w13ProgOn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w13Guard.setSelected(true);   // 程序式：不经拦截窗口，照常翻转
                w13GuardEcho.setText(AstMessages.get("demo.switch.w13-prog-echo"));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.switch.w13-tip"),
                row(null, w13Guard, w13ProgOn, w13GuardEcho)
        ));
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

        // ---- 步进单元 + 运行时值域（W13-T2，推翻 W11「构造定格」）：setStep 键盘 ←/→ ±step、
        //      ↑ ±10·step、滚轮每档 ±step（step 默认 1 与旧版逐位一致）；setMin/setMax 运行时
        //      改界——越界旧值经 setValue 通道重钳+圆点重定位（界内同值短路不误触监听器）；
        //      getValueIsAdjusting 仅鼠标拖拽路径置位（Swing 同名惯例）----
        final AstSlider w13s = new AstSlider(0, 100, 90);
        final JLabel w13sEcho = lbl(AstMessages.get("demo.slider.w13-init"));
        w13s.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent e) {
                w13sEcho.setText(AstMessages.getFmt("demo.slider.w13-value",
                        Integer.valueOf(w13s.getValue()),
                        AstMessages.get(w13s.getValueIsAdjusting()
                                ? "demo.slider.w13-adjusting" : "demo.slider.w13-idle")));
            }
        });
        AstButton w13Step = new AstButton(AstMessages.get("demo.slider.w13-step"));
        w13Step.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w13s.setStep(5);   // <= 0 抛 IAE；非整数步进每键就近取整落 int 值域
                w13sEcho.setText(AstMessages.getFmt("demo.slider.w13-step-echo",
                        String.valueOf(w13s.getStep())));
            }
        });
        AstButton w13Range = new AstButton(AstMessages.get("demo.slider.w13-range"));
        w13Range.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w13s.setMin(20);   // 构造定格推翻：运行时改界，旧值 90 → 重钳 80（echo 见回调）
                w13s.setMax(80);
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.slider.w13-tip"),
                row(null, fixed(w13s, 220, 36), w13Step, w13Range, w13sEcho)
        ));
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

        // ---- addValueListener 评分回显 ----
        final AstRate liveRate = new AstRate(5, true, 0f);
        final JLabel rateEcho = lbl(AstMessages.get("demo.rate.echo-init"));
        final java.util.function.Consumer<Float> onRateValue = new java.util.function.Consumer<Float>() {
            public void accept(Float v) { rateEcho.setText(AstMessages.getFmt("demo.rate.echo", v)); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        liveRate.putClientProperty("demo.a5.rateEcho", onRateValue);
        liveRate.addValueListener(onRateValue);
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.rate.tip"),
                row(null, liveRate, rateEcho)));
        // ---- 高级交互（2026-10-23 二期）提示节 ----
        p.add(section(AstMessages.get("demo.rate.advint-title"),
                lbl(AstMessages.get("demo.rate.advint-hint"))));

        // ---- 只读展示值（W13-T3）：setDisplayValue 另立存储——[0,max] 任意小数（绕过
        //      setValue 的 0.5 步进断言；NaN/越界 IAE），绘制按半星粒度取档、a11y 精确展示
        //      任意小数；真实评分与表单值不受影响；非只读态调用 IAE，退出只读联动清除覆盖 ----
        final AstRate w13dv = new AstRate(5, false, 5f);
        w13dv.setReadOnly(true);
        final JLabel w13dvEcho = lbl(AstMessages.get("demo.rate.w13-init"));
        AstButton w13dvBtn = new AstButton(AstMessages.get("demo.rate.w13-show"));
        w13dvBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w13dv.setDisplayValue(3.7f);   // 3.7 → 三颗全星 + 第四颗半星（与 3.5 真值同绘）
                w13dvEcho.setText(AstMessages.getFmt("demo.rate.w13-echo",
                        String.valueOf(w13dv.getValue())));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.rate.w13-tip"),
                row(null, w13dv, w13dvBtn, w13dvEcho)
        ));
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
        AstDatePicker dDis = new AstDatePicker();
        dDis.setEnabled(false);
        // 周末禁选（demo 补齐）：setDisabledDate(Predicate<LocalDate>) 命中日灰显不可点
        AstDatePicker dWknd = new AstDatePicker();
        dWknd.setDisabledDate(new java.util.function.Predicate<LocalDate>() {
            public boolean test(LocalDate d) { return d.getDayOfWeek().getValue() >= 6; }
        });
        p.add(section(AstMessages.get("demo.date-picker.section"),
                row(null, d1, d2, d3, lbl(AstMessages.get("demo.date-picker.open-hint"))),
                row(null, dDis, lbl(AstMessages.get("demo.common.disabled")),
                        dWknd, lbl(AstMessages.get("demo.date-picker.weekend-disabled-hint")))
        ));

        // ---- 展示矩阵（T2 试点）：尺寸档位 / 明暗对照 / 交互演示 ----
        p.add(ShowcaseSections.sizeTierRow(new AstDatePicker()));
        p.add(ShowcaseSections.themeCompare("AstDatePicker", new Supplier<JComponent>() {
            public JComponent get() { return datePickerCompareUnit(); }
        }));
        final JLabel dateEcho = lbl(AstMessages.get("demo.date-picker.not-selected"));
        AstDatePicker liveDp = new AstDatePicker();
        final java.util.function.Consumer<LocalDate> onDate = new java.util.function.Consumer<LocalDate>() {
            public void accept(LocalDate d) { dateEcho.setText(AstMessages.getFmt("demo.date-picker.selected", d)); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        liveDp.putClientProperty("demo.a5.dateEcho", onDate);
        liveDp.addDateChangeListener(onDate);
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

        // ---- 粒度面板 + 直输（W12-T4）：setPickerType 月/年/周面板——值序列化随粒度
        //      （既有选中保留，重新格式化）；setEditable(true) 触发框换直输编辑框，
        //      ENTER 经 setFormValue 通道解析落值 ----
        final AstDatePicker gran = new AstDatePicker();
        gran.setDate(LocalDate.of(2026, 8, 21));
        final AstSegmented typeSeg = new AstSegmented();
        typeSeg.addItem(AstMessages.get("demo.date-picker.w12-day"));
        typeSeg.addItem(AstMessages.get("demo.date-picker.w12-month"));
        typeSeg.addItem(AstMessages.get("demo.date-picker.w12-year"));
        typeSeg.addItem(AstMessages.get("demo.date-picker.w12-week"));
        typeSeg.setSelectedIndex(0);
        final JLabel granEcho = lbl(AstMessages.getFmt("demo.date-picker.w12-echo",
                gran.getFormValue(), AstMessages.get("demo.date-picker.w12-edit-off")));
        typeSeg.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int index) {
                gran.setPickerType(index == 1 ? AstDatePicker.PickerType.MONTH
                        : index == 2 ? AstDatePicker.PickerType.YEAR
                        : index == 3 ? AstDatePicker.PickerType.WEEK
                        : AstDatePicker.PickerType.DAY);
                granEcho.setText(granEchoText(gran));
            }
        });
        final AstButton editBtn = new AstButton(AstMessages.get("demo.date-picker.w12-edit-btn"));
        editBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                gran.setEditable(!gran.isEditable());
                granEcho.setText(granEchoText(gran));
            }
        });
        p.add(section(AstMessages.get("demo.date-picker.w12-section"),
                row(null, gran, typeSeg, editBtn, granEcho),
                lbl(AstMessages.get("demo.date-picker.w12-hint"))
        ));
        // ---- 高级交互（2026-10-23 二期）提示节 ----
        p.add(section(AstMessages.get("demo.date-picker.advint-title"),
                lbl(AstMessages.get("demo.date-picker.advint-hint"))));
        return p;
    }
    /** W12-T4 粒度回显：getFormValue（按当前粒度序列化）+ 直输开/关两态。 */
    private static String granEchoText(AstDatePicker dp) {
        return AstMessages.getFmt("demo.date-picker.w12-echo", dp.getFormValue(),
                AstMessages.get(dp.isEditable()
                        ? "demo.date-picker.w12-edit-on" : "demo.date-picker.w12-edit-off"));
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
        AstTimePicker disTp = new AstTimePicker(true);
        disTp.setEnabled(false);
        p.add(section(AstMessages.get("demo.time-picker.section"),
                row(null, new AstTimePicker(true), new AstTimePicker(false), disTp,
                    lbl(AstMessages.get("demo.common.disabled")),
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
        // addTimeChangeListener 时间变化监听：点选列块后即时回显
        final AstTimePicker liveTp = new AstTimePicker(true);
        final JLabel tpEcho = lbl(AstMessages.get("demo.time-picker.not-selected"));
        final java.util.function.Consumer<int[]> onTime = new java.util.function.Consumer<int[]>() {
            public void accept(int[] hms) {
                tpEcho.setText(AstMessages.getFmt("demo.time-picker.selected",
                        String.format("%02d:%02d:%02d", hms[0], hms[1], hms[2])));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        liveTp.putClientProperty("demo.a5.timeEcho", onTime);
        liveTp.addTimeChangeListener(onTime);

        // 区间两面板广播（W12-T5）：起始/结束面板选值各广播一次（载荷区分侧别 START/END）
        final JLabel rangeEcho = lbl(AstMessages.get("demo.time-picker.w12-range-init"));
        final java.util.function.BiConsumer<AstTimePicker.RangeSide, int[]> onRange =
                new java.util.function.BiConsumer<AstTimePicker.RangeSide, int[]>() {
            public void accept(AstTimePicker.RangeSide side, int[] hms) {
                rangeEcho.setText(AstMessages.getFmt("demo.time-picker.w12-range-echo",
                        side.name(), String.format("%02d:%02d:%02d", hms[0], hms[1], hms[2])));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        shiftTp.putClientProperty("demo.a5.timeRangeEcho", onRange);
        shiftTp.addTimeRangeChangeListener(onRange);
        p.add(section(AstMessages.get("demo.time-picker.range-section"),
                row(null, shiftTp, tpRangeOn, lbl(AstMessages.get("demo.time-picker.range-hint")), rangeEcho),
                ShowcaseSections.interactionArea(AstMessages.get("demo.time-picker.tip"),
                    row(null, liveTp, tpEcho))
        ));

        // ---- 可空语义（W12-T5）：clear() 显式进空态（占位显示、getFormValue ""、isEmpty true）；
        //      setTime/弹层选值恒解除空态——判空以 isEmpty/getValueOrNull 为准 ----
        final AstTimePicker emptyTp = new AstTimePicker(true);
        emptyTp.setPlaceholder(AstMessages.get("demo.time-picker.w12-ph"));
        final JLabel emptyEcho = lbl(emptyEchoText(emptyTp));
        final AstButton tpClear = new AstButton(AstMessages.get("demo.time-picker.w12-clear"));
        tpClear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                emptyTp.clear();
                emptyEcho.setText(emptyEchoText(emptyTp));
            }
        });
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        final java.util.function.Consumer<int[]> onEmptyTime = new java.util.function.Consumer<int[]>() {
            public void accept(int[] hms) { emptyEcho.setText(emptyEchoText(emptyTp)); }
        };
        emptyTp.putClientProperty("demo.a5.emptyTimeEcho", onEmptyTime);
        emptyTp.addTimeChangeListener(onEmptyTime);
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.time-picker.w12-tip"),
                row(null, emptyTp, tpClear, emptyEcho)));

        // ---- 表单集成（W9 FormValueProvider）：机器格式单值 "HH:mm[:ss]" / 区间 "start~end" ----
        final AstForm tpForm = new AstForm();
        final String tpFormLabel = AstMessages.get("demo.time-picker.form-label");
        final String tpRangeLabel = AstMessages.get("demo.time-picker.form-range-label");
        AstTimePicker tpFormField = new AstTimePicker(true);   // 含秒构造 → 表单值恒含秒
        tpFormField.setTime(9, 30, 15);
        tpForm.addField(tpFormLabel, tpFormField);
        AstTimePicker tpFormRange = new AstTimePicker(true);
        tpFormRange.setRangeMode(true);
        tpFormRange.setTimeRange(8, 0, 0, 17, 30, 0);
        tpForm.addField(tpRangeLabel, tpFormRange);
        final JLabel tpFormEcho = lbl(AstMessages.get("demo.time-picker.form-echo-init"));
        AstButton tpValsBtn = new AstButton(AstMessages.get("demo.time-picker.form-values"));
        tpValsBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                Map<String, String> vals = tpForm.getValues();
                tpFormEcho.setText(AstMessages.getFmt("demo.time-picker.form-echo",
                        vals.get(tpFormLabel), vals.get(tpRangeLabel)));
            }
        });
        AstButton tpFillBtn = new AstButton(AstMessages.get("demo.time-picker.form-fill"));
        tpFillBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                Map<String, String> fill = new LinkedHashMap<String, String>();
                fill.put(tpFormLabel, "14:05");            // 秒缺省为 0 → 含秒构造回读 "14:05:00"
                fill.put(tpRangeLabel, "09:00:00~18:00:00");
                tpForm.setValues(fill);                    // 非法/空回填复位构造初值，不抛
                tpFormEcho.setText(AstMessages.getFmt("demo.time-picker.form-echo",
                        tpForm.getValues().get(tpFormLabel), tpForm.getValues().get(tpRangeLabel)));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.time-picker.form-tip"),
                row(null, tpForm, tpValsBtn, tpFillBtn, tpFormEcho)
        ));
        return p;
    }
    /** W12-T5 可空回显：isEmpty 两态一行（空=占位+getFormValue ""；非空=格式化时间）。 */
    private static String emptyEchoText(AstTimePicker tp) {
        if (tp.isEmpty()) return AstMessages.get("demo.time-picker.w12-empty");
        int[] t = tp.getTime();
        return AstMessages.getFmt("demo.time-picker.w12-value",
                String.format("%02d:%02d:%02d", t[0], t[1], t[2]));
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

        // ---- addDateListener 点选回显：int[] = {年, 月(0 起), 日} ----
        final JLabel calEcho = lbl(AstMessages.get("demo.calendar.not-picked"));
        final java.util.function.Consumer<int[]> onCalDate = new java.util.function.Consumer<int[]>() {
            public void accept(int[] ymd) {
                calEcho.setText(AstMessages.getFmt("demo.calendar.picked",
                        String.format("%d-%02d-%02d", ymd[0], ymd[1] + 1, ymd[2])));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        cal.putClientProperty("demo.a5.calEcho", onCalDate);
        cal.addDateListener(onCalDate);
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.calendar.tip"),
                row(null, calEcho)));

        // ---- 显示月口 + 月份监听 + 周起始 + 日期标记（W13-T5）：addMonthChangeListener 回
        //      (old, new) YearMonth——四向导航与 setDisplayedMonth 单点派发；
        //      setDisplayedMonth 直达显示月；setFirstDayOfWeek 表头自该日起重排+首日偏移重算；
        //      setDateMarkers 日期键圆点标记（周起始切换导致格位变化时随日期移位；null 清除）----
        final AstCalendar w13cal = new AstCalendar();
        java.time.LocalDate w13Today = java.time.LocalDate.now();
        java.util.Map<java.time.LocalDate, AstCalendar.Marker> w13Marks =
                new java.util.LinkedHashMap<java.time.LocalDate, AstCalendar.Marker>();
        w13Marks.put(w13Today, new AstCalendar.Marker(new Color(0x2E, 0x7D, 0x32)));
        w13Marks.put(w13Today.plusDays(3), new AstCalendar.Marker(new Color(0xC6, 0x28, 0x28)));
        w13cal.setDateMarkers(w13Marks);   // 防御性拷贝（后续调用方改动不影响组件）
        final JLabel w13CalEcho = lbl(AstMessages.get("demo.calendar.w13-init"));
        final java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth> onW13Month =
                new java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth>() {
            public void accept(java.time.YearMonth oldYm, java.time.YearMonth newYm) {
                w13CalEcho.setText(AstMessages.getFmt("demo.calendar.w13-month",
                        oldYm.toString(), newYm.toString()));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        w13cal.putClientProperty("demo.a5.w13MonthEcho", onW13Month);
        w13cal.addMonthChangeListener(onW13Month);
        AstButton w13Next = new AstButton(AstMessages.get("demo.calendar.w13-next"));
        w13Next.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w13cal.setDisplayedMonth(w13cal.getDisplayedYearMonth().plusMonths(1));
            }
        });
        AstButton w13Monday = new AstButton(AstMessages.get("demo.calendar.w13-monday"));
        w13Monday.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w13cal.setFirstDayOfWeek(java.util.Calendar.MONDAY);   // 超出 1..7 抛 IAE
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.calendar.w13-tip"),
                row(null, w13cal, w13Next, w13Monday, w13CalEcho)
        ));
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
        AstCascader.Option xuhuiOpt = new AstCascader.Option(AstMessages.get("demo.region.xuhui"));
        xuhuiOpt.setDisabled(true);   // 单项禁用（demo 补齐）：面板点击/键盘均拦截、hover 不高亮
        sh.addChild(xuhuiOpt);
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
                row(null, new AstCascader(opts, 3), lbl(AstMessages.get("demo.cascader.pick-hint")),
                        lbl(AstMessages.get("demo.cascader.disabled-hint")))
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
        final java.util.function.Consumer<List<String>> onPath = new java.util.function.Consumer<List<String>>() {
            public void accept(List<String> path) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < path.size(); i++) {
                    if (i > 0) sb.append(" / ");
                    sb.append(path.get(i));
                }
                casEcho.setText(AstMessages.getFmt("demo.cascader.path", sb.toString()));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        multiCas.putClientProperty("demo.a5.casEcho", onPath);
        multiCas.addSelectionListener(onPath);
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.cascader.tip"),
                row(null, multiCas, casEcho)));

        // ---- 值通道 + checkStrictly（W12-T3）：Option(label, value) 带值构造——勾选后
        //      getSelectedValues 回值集、getCheckedOptions 回 Option 对象（null 值按 label 兜底）；
        //      setCheckStrictly(true) 任意级可选、父子勾选不联动 ----
        AstCascader.Option ws = new AstCascader.Option(AstMessages.get("demo.region.east"), "EAST");
        AstCascader.Option wsh = new AstCascader.Option(AstMessages.get("demo.region.shanghai"), "SH");
        wsh.addChild(new AstCascader.Option(AstMessages.get("demo.region.pudong"), "PUDONG"));
        wsh.addChild(new AstCascader.Option(AstMessages.get("demo.region.xuhui"), "XUHUI"));
        ws.addChild(wsh);
        ws.addChild(new AstCascader.Option(AstMessages.get("demo.region.hangzhou"), "HZ"));
        List<AstCascader.Option> valOpts = new ArrayList<AstCascader.Option>();
        valOpts.add(ws);
        final AstCascader valCas = new AstCascader(valOpts, 3);
        valCas.setMultiple(true);
        final JLabel valEcho = lbl(AstMessages.get("demo.cascader.w12-values-init"));
        final AstButton valRead = new AstButton(AstMessages.get("demo.cascader.w12-read"));
        valRead.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                valEcho.setText(AstMessages.getFmt("demo.cascader.w12-values-echo",
                        valCas.getSelectedValues(),
                        Integer.valueOf(valCas.getCheckedOptions().size())));
            }
        });
        final AstSwitch strictlyOn = new AstSwitch();
        strictlyOn.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                valCas.setCheckStrictly(strictlyOn.isSelected());   // 父级行补画勾选框
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.cascader.w12-tip"),
                row(null, valCas, strictlyOn, lbl(AstMessages.get("demo.cascader.w12-strictly")), valRead, valEcho)));

        // ---- 空构造异步模式（W12-T3 契约变化）：无选项空面板可开——setOptions 灌入后可用
        //      （选项异步加载场景；灌入清空既有选中/勾选状态）----
        final AstCascader asyncCas = new AstCascader(new ArrayList<AstCascader.Option>(), 3);
        final AstButton loadBtn = new AstButton(AstMessages.get("demo.cascader.w12-load"));
        loadBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                asyncCas.setOptions(cascaderSampleOptions());   // 全量替换根选项（防御拷贝+重装配）
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.cascader.w12-async-tip"),
                row(null, asyncCas, loadBtn)));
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
        final Consumer<String> onTreePath = new Consumer<String>() {
            public void accept(String path) {
                tsEcho.setText(path.isEmpty()
                        ? AstMessages.get("demo.tree-select.none")
                        : AstMessages.getFmt("demo.tree-select.selected", path));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        fts.putClientProperty("demo.a5.treeSelectEcho", onTreePath);
        fts.addSelectionListener(onTreePath);
        p.add(section(AstMessages.get("demo.tree-select.filter-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.tree-select.hint"),
                        row(null, fts, tsEcho))
        ));

        // ---- 多选（W12-T4）：翻转语义点选 + 触发框标签流（× 移除）；徐汇禁用（不可选）、
        //      根节点经可选谓词拒绝；addNodesSelectionListener 集合快照回显（仅多选触发）----
        AstTreeSelect.Node mEast = new AstTreeSelect.Node(AstMessages.get("demo.region.east"));
        AstTreeSelect.Node mSh = new AstTreeSelect.Node(AstMessages.get("demo.region.shanghai"));
        AstTreeSelect.Node pudong = new AstTreeSelect.Node(AstMessages.get("demo.region.pudong"));
        AstTreeSelect.Node xuhui = new AstTreeSelect.Node(AstMessages.get("demo.region.xuhui"));
        xuhui.setDisabled(true);   // 禁用节点：弹层不高亮不可点、程序写入口一并拒绝
        mSh.addChild(pudong);
        mSh.addChild(xuhui);
        mEast.addChild(mSh);
        mEast.addChild(new AstTreeSelect.Node(AstMessages.get("demo.region.hangzhou")));
        final AstTreeSelect mts = new AstTreeSelect(mEast);
        mts.setMultiple(true);
        mts.setNodeSelectable(new java.util.function.Predicate<AstTreeSelect.Node>() {
            public boolean test(AstTreeSelect.Node n) { return n != mEast; }   // 根节点不可选（谓词拒≠）
        });
        final JLabel nodesEcho = lbl(AstMessages.get("demo.tree-select.w12-init"));
        final java.util.function.Consumer<java.util.List<AstTreeSelect.Node>> onNodes =
                new java.util.function.Consumer<java.util.List<AstTreeSelect.Node>>() {
            public void accept(java.util.List<AstTreeSelect.Node> nodes) {
                StringBuilder sb = new StringBuilder();
                for (AstTreeSelect.Node n : nodes) {
                    if (sb.length() > 0) sb.append("、");
                    sb.append(n.label);
                }
                nodesEcho.setText(AstMessages.getFmt("demo.tree-select.w12-echo",
                        Integer.valueOf(nodes.size()), sb.toString()));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        mts.putClientProperty("demo.a5.treeNodesEcho", onNodes);
        mts.addNodesSelectionListener(onNodes);
        final AstButton fillNodes = new AstButton(AstMessages.get("demo.tree-select.w12-fill"));
        fillNodes.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // 程序回填（替换语义）：禁用/谓词拒的节点被剔除——只落可选集；
                // 集合实际变化经 addNodesSelectionListener 回显（上方 echo）
                java.util.List<AstTreeSelect.Node> pick = new java.util.ArrayList<AstTreeSelect.Node>();
                pick.add(pudong);
                pick.add(mSh);
                pick.add(xuhui);   // 禁用 → 剔除
                mts.setSelectedNodes(pick);
            }
        });
        p.add(section(AstMessages.get("demo.tree-select.w12-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.tree-select.w12-tip"),
                        row(null, mts, fillNodes, nodesEcho))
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

        // ---- addChangeListener 穿梭结果回显：回调只做轻量文本拼接 ----
        final AstTransfer liveTr = new AstTransfer(transferSampleItems());
        liveTr.setTitles(AstMessages.get("demo.transfer.title-todo"), AstMessages.get("demo.transfer.title-done"));
        final JLabel trEcho = lbl(AstMessages.getFmt("demo.transfer.selected-count", 0));
        final java.util.function.Consumer<List<AstTransfer.Item>> onTransfer =
                new java.util.function.Consumer<List<AstTransfer.Item>>() {
            public void accept(List<AstTransfer.Item> items) {
                trEcho.setText(AstMessages.getFmt("demo.transfer.selected-count", items.size()));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        liveTr.putClientProperty("demo.a5.transferEcho", onTransfer);
        liveTr.addChangeListener(onTransfer);
        // ---- 程序灌入（W7 批次 B）：异步 setData(新集)——AsyncTasks 后台取数（600ms 模拟
        //      服务端延迟）→ EDT 原子替换备选集合：已选（右端）与左右临时勾选一并清空，
        //      不触发 changeListener（灌入≠用户选择；对照上方勾选/穿梭的计数回显）----
        final AstButton reloadBtn = new AstButton(AstMessages.get("demo.transfer.reload-btn"));
        final JLabel reloadEcho = lbl(" ");
        reloadBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                reloadEcho.setText("...");
                AsyncTasks.run(new AsyncTasks.BackgroundTask<java.util.List<AstTransfer.Item>>() {
                    public java.util.List<AstTransfer.Item> run() throws Exception {
                        Thread.sleep(600);   // 模拟服务端取数延迟
                        java.util.List<AstTransfer.Item> fresh = new java.util.ArrayList<AstTransfer.Item>();
                        for (int i = 0; i < 7; i++) {   // 新集 7 项（key 全新——旧已选随旧数据退役）
                            fresh.add(new AstTransfer.Item("n" + i, "JOB-" + (2600 + i)));
                        }
                        return fresh;
                    }
                }, new AsyncTasks.SuccessCallback<java.util.List<AstTransfer.Item>>() {
                    public void onSuccess(java.util.List<AstTransfer.Item> fresh) {
                        liveTr.setData(fresh);   // 原子替换：校验失败旧数据保持（null/重复 key IAE）
                        reloadEcho.setText(AstMessages.getFmt("demo.transfer.reload-echo",
                                Integer.valueOf(fresh.size())));
                    }
                });
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.transfer.tip"),
                row(null, liveTr, trEcho, reloadBtn, reloadEcho)));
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

        // ---- W14-T3 实景（move 解封 + 勾选态回显）：setCheckedKeys 预置勾选（标题栏三态
        //      INDETERMINATE；getSelectedKeys 空、change 不触发——≠ setSelectedKeys）；
        //      moveToRight/moveToLeft 与按钮同一实现同一通路（无勾选 no-op 不派发）；
        //      change 回调回显已选数（A5 弱引用纪律：client property 挂事件源强持）----
        final AstTransfer w14Tr = new AstTransfer(transferSampleItems());
        w14Tr.setTitles(AstMessages.get("demo.transfer.title-all"), AstMessages.get("demo.transfer.title-selected"));
        final JLabel w14TrEcho = lbl(AstMessages.getFmt("demo.transfer.selected-count", 0));
        final java.util.function.Consumer<List<AstTransfer.Item>> onW14Transfer =
                new java.util.function.Consumer<List<AstTransfer.Item>>() {
            public void accept(List<AstTransfer.Item> items) {
                w14TrEcho.setText(AstMessages.getFmt("demo.transfer.selected-count", items.size()));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        w14Tr.putClientProperty("demo.a5.w14Transfer", onW14Transfer);
        w14Tr.addChangeListener(onW14Transfer);
        AstButton w14Check = new AstButton(AstMessages.get("demo.transfer.w14-check"));
        w14Check.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // 勾选回显：标题栏三态，已选端不动、change 不触发（程序勾选≠穿梭）
                w14Tr.setCheckedKeys(java.util.Arrays.asList("k0", "k2"));
            }
        });
        AstButton w14MoveRight = new AstButton(AstMessages.get("demo.transfer.w14-right"), AstButton.Type.PRIMARY, false);
        w14MoveRight.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14Tr.moveToRight();   // 勾选 → 右端（与按钮同一通路，change 照常派发）
            }
        });
        AstButton w14MoveLeft = new AstButton(AstMessages.get("demo.transfer.w14-left"));
        w14MoveLeft.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // 左移只搬右端勾选项（move 不携带勾选态——右移后右端无勾选则 no-op）；
                // 先把右端已选项勾选（setCheckedKeys 双侧登记）再移回——确定性演示
                w14Tr.setCheckedKeys(w14Tr.getSelectedKeys());
                w14Tr.moveToLeft();
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.transfer.w14-tip"),
                row(null, w14Tr, w14Check, w14MoveRight, w14MoveLeft, w14TrEcho)));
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
        // 字段级禁用（demo 补齐）：setFieldEnabled(label,false) 邮箱灰显不可编辑（仍参与校验）
        form.setFieldEnabled(AstMessages.get("demo.form.label-email"), false);
        final JLabel echo = lbl(AstMessages.get("demo.form.echo-init"));
        AstButton validate = new AstButton(AstMessages.get("demo.form.validate"), AstButton.Type.PRIMARY, false);
        validate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                echo.setText(form.validateForm() ? AstMessages.get("demo.form.pass")
                        : AstMessages.getFmt("demo.form.fail", form.getErrors()));
            }
        });
        p.add(section(AstMessages.get("demo.form.section"),
                row(null, form, validate, echo, lbl(AstMessages.get("demo.form.field-disabled-hint")))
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

        // ---- 表单运行时面（W9 批次 C）：动态增删字段 removeField/addField + 服务端错误
        //      setFieldError + 部分校验 validateField（范围外不亮错）+ 失败定位
        //      focusField/scrollToField + 批量取值回填 getValues/setValues ----
        final AstForm w9 = new AstForm();
        final String w9EmpLabel = AstMessages.get("demo.form.w9-label-emp");
        final String w9PhoneLabel = AstMessages.get("demo.form.w9-label-phone");
        AstInput w9Emp = new AstInput(AstMessages.get("demo.form.w9-ph-emp"));
        w9Emp.setColumns(14);
        w9.addField(w9EmpLabel, w9Emp, new AstForm.RequiredRule(),
                new AstForm.RegexRule("^W\\d{4}$", AstMessages.get("demo.form.w9-emp-rule")));
        AstInput w9Phone = new AstInput(AstMessages.get("demo.form.w9-ph-phone"));
        w9Phone.setColumns(14);
        w9.addField(w9PhoneLabel, w9Phone, new AstForm.RequiredRule(), new AstForm.PhoneRule());
        final JLabel w9Echo = lbl(AstMessages.get("demo.form.w9-echo-init"));
        // 部分校验：只圈手机号——工号留空也不红（范围外错误不写入）
        AstButton w9PhoneBtn = new AstButton(AstMessages.get("demo.form.w9-validate-phone"), AstButton.Type.PRIMARY, false);
        w9PhoneBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w9Echo.setText(w9.validateField(w9PhoneLabel)
                        ? AstMessages.get("demo.form.w9-phone-ok")
                        : AstMessages.getFmt("demo.form.w9-phone-fail", w9.getErrors().get(w9PhoneLabel)));
            }
        });
        // 动态增删：移除后工号即时退出布局/校验/取值面（未命中 no-op）；添加按钮重建同规格字段
        final AstButton w9RemoveBtn = new AstButton(AstMessages.get("demo.form.w9-remove-emp"));
        final AstButton w9AddBtn = new AstButton(AstMessages.get("demo.form.w9-add-emp"));
        // 服务端错误按钮组（工号在场才有注入目标——移除后禁用避免 setFieldError IAE）
        final AstButton w9ServerBtn = new AstButton(AstMessages.get("demo.form.w9-server-err"));
        final AstButton w9ServerClearBtn = new AstButton(AstMessages.get("demo.form.w9-server-clear"));
        w9AddBtn.setEnabled(false);
        w9RemoveBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w9.removeField(w9EmpLabel);   // fields/布局行/错误态三面同步摘除
                w9RemoveBtn.setEnabled(false);
                w9AddBtn.setEnabled(true);
                w9ServerBtn.setEnabled(false);
                w9ServerClearBtn.setEnabled(false);
                w9Echo.setText(AstMessages.get("demo.form.w9-removed"));
            }
        });
        w9AddBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstInput emp = new AstInput(AstMessages.get("demo.form.w9-ph-emp"));
                emp.setColumns(14);
                w9.addField(w9EmpLabel, emp, new AstForm.RequiredRule(),
                        new AstForm.RegexRule("^W\\d{4}$", AstMessages.get("demo.form.w9-emp-rule")));
                w9RemoveBtn.setEnabled(true);
                w9AddBtn.setEnabled(false);
                w9ServerBtn.setEnabled(true);
                w9ServerClearBtn.setEnabled(true);
                w9Echo.setText(AstMessages.get("demo.form.w9-added"));
            }
        });
        // 服务端错误：范围校验通过后模拟服务端驳回（编辑该字段规则通过即随复检通道消除）
        w9ServerBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (w9.validateField(w9EmpLabel, w9PhoneLabel)) {
                    w9.setFieldError(w9EmpLabel, AstMessages.get("demo.form.w9-server-msg"));
                    w9Echo.setText(AstMessages.get("demo.form.w9-server-echo"));
                } else {
                    w9Echo.setText(AstMessages.getFmt("demo.form.fail", w9.getErrors()));
                }
            }
        });
        w9ServerClearBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w9.setFieldError(w9EmpLabel, null);   // null = 清除该字段服务端错误
                w9Echo.setText(AstMessages.get("demo.form.w9-server-cleared"));
            }
        });
        // 失败定位：聚焦 + 滚动首个出错字段（与校验按钮组合使用）
        AstButton w9LocateBtn = new AstButton(AstMessages.get("demo.form.w9-locate"));
        w9LocateBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                Map<String, String> errs = w9.getErrors();
                if (errs.isEmpty()) {
                    w9Echo.setText(AstMessages.get("demo.form.w9-locate-none"));
                    return;
                }
                String first = errs.keySet().iterator().next();
                w9.scrollToField(first);
                w9.focusField(first);
                w9Echo.setText(AstMessages.getFmt("demo.form.w9-locate-done", first));
            }
        });
        // 批量取值回填：getValues 快照（仅 provider 字段）→ setValues 原样回写（未命中忽略）
        AstButton w9ValsBtn = new AstButton(AstMessages.get("demo.form.w9-values-btn"));
        w9ValsBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                Map<String, String> snapshot = w9.getValues();
                w9.setValues(snapshot);
                StringBuilder sb = new StringBuilder();
                for (Map.Entry<String, String> en : snapshot.entrySet()) {
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append(en.getKey()).append("=")
                            .append(en.getValue().isEmpty() ? "''" : en.getValue());
                }
                w9Echo.setText(AstMessages.getFmt("demo.form.w9-values-echo", sb.toString()));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.form.w9-tip"),
                row(null, w9, w9Echo),
                row(null, w9PhoneBtn, w9RemoveBtn, w9AddBtn, w9ServerBtn, w9ServerClearBtn, w9LocateBtn, w9ValsBtn)
        ));

        // ---- 字段规则整体替换 + 值变化监听（W13-T1）：setFieldRules 以新规则数组整体替换
        //      addField 登记的规则（非追加——旧规则全部退场；既有错误态同步清除：错误行/
        //      红框/getErrors 聚合一并消失）；addFieldChangeListener 对适配表内字段
        //      （AstInput/AstTextArea/AstAutoComplete/AstSwitch/AstCheckbox/
        //      AstTriStateCheckBox/AstRate 七类）值变化回调 (label, 新值)——裸件与未适配件
        //      （AstSelect/AstInputNumber/AstDatePicker 等）不触发（javadoc 口径写死）----
        final AstForm w13Form = new AstForm();
        final String w13LotLabel = AstMessages.get("demo.form.w13-label");
        AstInput w13Lot = new AstInput(AstMessages.get("demo.form.w13-ph"));
        w13Lot.setColumns(14);
        w13Form.addField(w13LotLabel, w13Lot, new AstForm.MaxLengthRule(8));
        final JLabel w13FEcho = lbl(AstMessages.get("demo.form.w13-echo-init"));
        final java.util.function.BiConsumer<String, String> onW13Field =
                new java.util.function.BiConsumer<String, String>() {
            public void accept(String label, String value) {
                w13FEcho.setText(AstMessages.getFmt("demo.form.w13-change", label,
                        value == null || value.isEmpty() ? "''" : value));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        w13Form.putClientProperty("demo.a5.w13FieldEcho", onW13Field);
        w13Form.addFieldChangeListener(onW13Field);
        final AstButton w13Rules = new AstButton(AstMessages.get("demo.form.w13-rules-btn"));
        w13Rules.addActionListener(new java.awt.event.ActionListener() {
            private boolean strict;
            public void actionPerformed(java.awt.event.ActionEvent e) {
                strict = !strict;
                if (strict) {
                    // 整体替换：MaxLengthRule(8) → 必填 + 工号正则（旧规则全部退场，错误态同步清除）
                    w13Form.setFieldRules(w13LotLabel, new AstForm.RequiredRule(),
                            new AstForm.RegexRule("^W\\d{4}$", AstMessages.get("demo.form.w13-lot-rule")));
                } else {
                    w13Form.setFieldRules(w13LotLabel, new AstForm.MaxLengthRule(8));
                }
                w13FEcho.setText(AstMessages.get("demo.form.w13-rules-echo"));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.form.w13-tip"),
                row(null, w13Form, w13Rules, w13FEcho)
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
        final java.util.function.Consumer<String> onScan = new java.util.function.Consumer<String>() {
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
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        scan.putClientProperty("demo.a5.scanLog", onScan);
        scan.addScanListener(onScan);
        p.add(row(null, scan));
        p.add(row(null, fixed(log, 860, 130)));
        p.add(row(null, lbl(AstMessages.get("demo.scanfield.dedup-hint"))));

        // ---- 异常信号脉冲（W12-T1）：signalError 触发与空码同款 danger 派生墨三峰脉冲
        //      （≈450ms 后自动复位——isPulseActive 既有观测口）——上位系统驳回条码时的视觉反馈。----
        final AstButton sigBtn = new AstButton(AstMessages.get("demo.scanfield.w12-signal"));
        sigBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { scan.signalError(); }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.scanfield.w12-tip"),
                row(null, sigBtn)));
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

        // ---- 运行时规格增删与重建（W9）：removeFieldSpec 摘规格不自动重建（过渡态字段行仍在）
        //      → rebuild 按剩余规格原样重展开（字段行消失、值复位 defaultValue）----
        final JLabel w9Echo = lbl(AstMessages.get("demo.dynamicform.w9-echo-init"));
        AstButton rmSpec = new AstButton(AstMessages.get("demo.dynamicform.w9-remove"));
        rmSpec.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                form.removeFieldSpec(AstMessages.get("demo.dynamicform.related-wo"));   // 未命中 no-op
                w9Echo.setText(AstMessages.getFmt("demo.dynamicform.w9-echo",
                        Integer.valueOf(form.getSpecCount()), String.valueOf(form.isBuilt())));
            }
        });
        AstButton rebuild = new AstButton(AstMessages.get("demo.dynamicform.w9-rebuild"));
        rebuild.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                form.rebuild();   // 显式解锁重建：clearFields → build 按剩余规格
                w9Echo.setText(AstMessages.getFmt("demo.dynamicform.w9-echo",
                        Integer.valueOf(form.getSpecCount()), String.valueOf(form.isBuilt())));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.dynamicform.w9-tip"),
                row(null, rmSpec, rebuild, w9Echo)
        ));

        // ---- 值变化联动监听（W13-T1 继承口径）：addFieldChangeListener 对 build/rebuild
        //      展开的字段同样按类型挂适配器——已适配七类（AstInput/AstCheckbox 等）变化回显
        //      (label, 新值)；AstSelect/AstInputNumber/AstDatePicker 等未适配件不触发
        //      （适配表与「不触发的组件」清单见 AstForm.addFieldChangeListener javadoc；
        //      removeFieldSpec+rebuild 重建后适配器随新字段行重新挂载，监听续用）----
        final JLabel w13dynEcho = lbl(AstMessages.get("demo.dynamicform.w13-echo-init"));
        final java.util.function.BiConsumer<String, String> onW13Dyn =
                new java.util.function.BiConsumer<String, String>() {
            public void accept(String label, String value) {
                w13dynEcho.setText(AstMessages.getFmt("demo.dynamicform.w13-echo", label,
                        value == null || value.isEmpty() ? "''" : value));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        form.putClientProperty("demo.a5.w13DynEcho", onW13Dyn);
        form.addFieldChangeListener(onW13Dyn);
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.dynamicform.w13-tip"),
                row(null, w13dynEcho)
        ));
        return p;
    }
}
