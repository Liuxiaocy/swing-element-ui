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
import org.swelement.ui.AstMessage;
import org.swelement.ui.AstMessageBox;
import org.swelement.ui.AstModelStatus;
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
import org.swelement.ui.AstTypewriter;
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
 * Showcase「demo.category.feedback」分类页（agent-ready P2 Task 3 自 ComponentShowcase 拆出）。
 * register() = 原 buildRegistry 内本分类 reg() 调用块原样搬移（注册顺序不变）；
 * 示例工厂方法逐行搬移，面板构造逻辑零改动。
 */
public final class FeedbackPages {
    private FeedbackPages() { }

    /** 注册本分类全部示例条目（顺序 = 原 buildRegistry 内注册顺序）。 */
    /**
     * 内容展示修复演示（2026-11-30 四域审计修复批次）：逐项可视化本批修复——
     * 图标（下载杆/压力居中）、Tabs 运行时增删与溢出滚动、长消息通知、大正文弹框滚动、
     * 选择器长选项省略、面包屑溢出折叠、步骤条槽宽省略、Markdown 代码块背景、表格日期列、
     * Tag null 安全、递归禁用、空态占位。
     */
    private static JComponent demoContentAudit() {
        JPanel p = vstack();

        // ---- 图标：下载杆修正 + 压力居中 ----
        JPanel iconRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 16, 4));
        iconRow.setOpaque(false);
        for (org.swelement.ui.AstIcon.Type t : new org.swelement.ui.AstIcon.Type[]{
                org.swelement.ui.AstIcon.Type.DOWNLOAD, org.swelement.ui.AstIcon.Type.UPLOAD,
                org.swelement.ui.AstIcon.Type.PRESSURE}) {
            JPanel box = new javax.swing.JPanel();
            box.setOpaque(false);
            org.swelement.ui.AstIcon ic = new org.swelement.ui.AstIcon(t, java.awt.Color.BLACK, 24);
            box.add(ic);
            iconRow.add(box);
        }
        iconRow.add(lbl("下载（杆已补）/ 上传 / 压力（已居中）"));
        p.add(section("图标：下载杆 + 压力居中", row(null, iconRow)));

        // ---- Tabs：运行时 addTab（revalidate）+ 超宽滚动 ----
        AstTabs auditTabs = new AstTabs(new String[]{"概览", "明细", "配置"}, 0);
        for (int i = 0; i < 3; i++) {
            JPanel page = new JPanel();
            page.add(new JLabel("页 " + i + " 内容"));
            auditTabs.addTab("页 " + i, page);
        }
        final int[] addSeq = {3};
        AstButton addBtn = new AstButton("运行时 addTab（验证不白板）", AstButton.Type.PRIMARY, false);
        addBtn.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) {
            JPanel page = new JPanel();
            page.add(new JLabel("运行时新增页 " + addSeq[0] + " 内容——立即可见"));
            auditTabs.addTab("新增 " + addSeq[0], page);
            auditTabs.setSelectedIndex(auditTabs.getTabCount() - 1);
            addSeq[0]++;
        }});
        p.add(section("Tabs：运行时 addTab（修复后立即可见）+ 滚轮滚动表头",
                row(null, auditTabs), row(null, addBtn)));

        // ---- Notification：长消息 + 超长标题 ----
        AstButton longMsgBtn = new AstButton("发长消息通知（120 字，省略号收尾）");
        longMsgBtn.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 12; i++) sb.append("这是一段用于验证折行与省略号的中文长消息。");
            AstNotification.show(SwingUtilities.getWindowAncestor(longMsgBtn),
                    AstNotification.NotificationType.INFO, "长消息通知", sb.toString());
        }});
        AstButton longTitleBtn = new AstButton("发超长标题通知（不压 × 钮）");
        longTitleBtn.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 60; i++) sb.append("长");
            AstNotification.show(SwingUtilities.getWindowAncestor(longTitleBtn),
                    AstNotification.NotificationType.WARNING, sb.toString(), "正文正常");
        }});
        p.add(section("通知：长消息折行+省略号 / 超长标题截断", row(null, longMsgBtn, longTitleBtn)));

        // ---- AstDialog：大正文滚动 ----
        AstButton bigBodyBtn = new AstButton("打开大正文弹框（900px 高，可滚）");
        bigBodyBtn.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) {
            JPanel tall = new JPanel();
            tall.setLayout(new javax.swing.BoxLayout(tall, javax.swing.BoxLayout.Y_AXIS));
            for (int i = 1; i <= 20; i++) tall.add(new JLabel("正文行 " + i + "——整块内容可滚动查看，不再被 640px 钳制裁掉"));
            AstDialog.show(SwingUtilities.getWindowAncestor(bigBodyBtn), "大正文弹框（滚动兜底）", tall, null);
        }});
        p.add(section("弹框：大正文滚动兜底", row(null, bigBodyBtn)));

        // ---- AstSelect：长选项省略 + tooltip ----
        AstSelect longSel = new AstSelect(false, true);
        longSel.addOption(new AstSelect.Option("这是一个非常非常非常长的选项标签用于验证下拉列表中的省略号与悬停提示行为是否正确生效", "这是一个非常非常非常长的选项标签用于验证下拉列表中的省略号与悬停提示行为是否正确生效"));
        longSel.addOption(new AstSelect.Option("短选项", "短选项"));
        longSel.addOption(new AstSelect.Option("另一个也相当长的选项标签用来填满弹层宽度并触发截断逻辑", "另一个也相当长的选项标签用来填满弹层宽度并触发截断逻辑"));
        p.add(section("选择器：长选项省略号 + 悬停 tooltip", row(null, longSel)));

        // ---- AstBreadcrumb：12 项溢出折叠为 … ----
        java.util.List<String> crumbItems = new java.util.ArrayList<String>();
        for (int i = 1; i <= 12; i++) crumbItems.add("层级" + i);
        AstBreadcrumb crumb = new AstBreadcrumb(crumbItems);
        crumb.setPreferredSize(new java.awt.Dimension(380, 26));
        p.add(section("面包屑：溢出首段折叠为 …（380 宽放 12 层级）",
                row(null, fixed(crumb, 380, 26))));

        // ---- AstSteps：长标签槽宽省略 ----
        AstSteps steps = new AstSteps(java.util.Arrays.asList(
                "这是一个很长的第一步标签", "第二步也很长", "第三步同样不短", "完"));
        p.add(section("步骤条：长标签按槽宽省略（不重叠）", row(null, fixed(steps, 420, 120))));

        // ---- AstMarkdown：窄容器代码块背景 ----
        org.swelement.ui.AstMarkdown md = new org.swelement.ui.AstMarkdown();
        md.setMarkdown("## 代码块背景\n\n```java\n// 暗色主题下应有 fillLight 背景带\nSystem.out.println(\"hello\");\nint x = 1;\n```\n\n正文段落紧随其后。");
        p.add(section("Markdown：代码块背景带（切暗色更明显）", row(null, fixed(md, 300, 220))));

        // ---- AstTable：Date 列 ISO 格式化 ----
        AstTable dateTable = new AstTable(new AstTableColumn[]{
                new AstTableColumn("物料", 140),
                new AstTableColumn("更新日期", 110, AstTable.Align.CENTER)});
        dateTable.addRow("M-001", new java.util.Date(0));
        dateTable.addRow("M-002", new java.util.Date(86400000L * 19000));
        p.add(section("表格：Date 值 ISO 格式化（原英文长串硬裁）", row(null, fixed(dateTable, 300, 120))));

        // ---- AstTag：null 文本安全 ----
        AstTag nullTag = new AstTag((String) null, AstTag.Type.PRIMARY, false);
        nullTag.setText(null);   // 修复前 NPE
        nullTag.setText("null 文本已归一");
        p.add(section("标签：setText(null) 不再 NPE", row(null, nullTag)));

        // ---- 递归禁用 ----
        AstCard disCard = new AstCard("整体禁用演示");
        JPanel disBody = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 4));
        disBody.setOpaque(false);
        javax.swing.JButton inner = new javax.swing.JButton("卡内按钮");
        disBody.add(inner);
        disCard.setContent(disBody);
        org.swelement.ui.AstSwitch disSw = new org.swelement.ui.AstSwitch();
        disSw.addItemListener(new java.awt.event.ItemListener() { public void itemStateChanged(java.awt.event.ItemEvent e) {
            boolean on = e.getStateChange() == java.awt.event.ItemEvent.SELECTED;
            disCard.setEnabled(!on);
            org.swelement.framework.util.EnablePropagation.setDeep(disCard, !on);
        }});
        p.add(section("递归禁用：EnablePropagation.setDeep（原子件仍可点）",
                row(null, disSw, lbl("开=整体禁用"), disCard)));

        // ---- 空态占位 ----
        org.swelement.ui.AstCarousel emptyCarousel = new org.swelement.ui.AstCarousel(
                java.util.Arrays.asList(new org.swelement.ui.AstCarousel.SlidePainter() {
                    public void paint(java.awt.Graphics2D g, int w, int h) { }
                }));
        AstButton clearCar = new AstButton("删空幻灯片 → 空态提示");
        clearCar.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) {
            while (emptyCarousel.getSlideCount() > 0) emptyCarousel.removeSlide(0);
        }});
        p.add(section("空态占位：Carousel 删空 / Collapse 清空", row(null, emptyCarousel, clearCar)));

        // ---- AstCollapse：展开内容内边距（用户点名贴边修复） ----
        AstCollapse padCollapse = new AstCollapse();
        JPanel padBody = new JPanel();
        padBody.setLayout(new javax.swing.BoxLayout(padBody, javax.swing.BoxLayout.Y_AXIS));
        padBody.setOpaque(false);
        padBody.add(new JLabel("展开面板内容——左缘对齐标题文字（24px），不再贴边"));
        padBody.add(new JLabel("第二行内容。上下各 8px 呼吸，右缘 24px。"));
        padCollapse.addItem("折叠项（展开看内容内边距）", padBody);
        padCollapse.expandAll();
        p.add(section("折叠面板：展开内容内边距 24/8（用户点名贴边修复）",
                row(null, fixed(padCollapse, 460, 156))));


        return p;
    }
    public static void register() {
        reg(CAT_FEEDBACK, "ContentAudit", "内容展示修复演示", "内容 展示 修复 审计 下载 压力 tabs 通知 截断 省略",
                new java.util.function.Supplier<JComponent>() { public JComponent get() { return demoContentAudit(); } });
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
        // AI 组件族 B5（2026-11-02）：流式打字机 / 模型推理状态——LLM 流式反馈上屏与
        // 推理周期状态指示，语义归反馈分类（过程反馈/状态回显）
        reg(CAT_FEEDBACK, "AstTypewriter", AstMessages.get("demo.component.typewriter"), AstMessages.get("demo.keywords.typewriter"),
                new Supplier<JComponent>() { public JComponent get() { return demoTypewriter(); } });
        reg(CAT_FEEDBACK, "AstModelStatus", AstMessages.get("demo.component.model-status"), AstMessages.get("demo.keywords.model-status"),
                new Supplier<JComponent>() { public JComponent get() { return demoModelStatus(); } });
    }

    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

    private static JComponent demoAlarmPanel() {
        final AstAlarmPanel panel = new AstAlarmPanel();
        long now = System.currentTimeMillis();
        // 种子报警：未确认 CRITICAL 在前并呼吸；同级时间倒序（新在前）
        final long w15SeedId = panel.addAlarm(AstAlarmPanel.AlarmLevel.CRITICAL, AstMessages.get("demo.alarm.furnace"), now - 3600_000L);
        panel.addAlarm(AstAlarmPanel.AlarmLevel.CRITICAL, AstMessages.get("demo.alarm.air"), now - 1200_000L);
        panel.addAlarm(AstAlarmPanel.AlarmLevel.WARNING, AstMessages.get("demo.alarm.tool-life"), now - 1800_000L);
        panel.addAlarm(AstAlarmPanel.AlarmLevel.INFO, AstMessages.get("demo.alarm.stocked"), now - 600_000L);
        final JLabel echo = lbl(" ");
        final AstAlarmPanel.AlarmListener onAlarm = new AstAlarmPanel.AlarmListener() {
            public void onAdd(long alarmId, AstAlarmPanel.AlarmLevel level) { }
            public void onAcknowledge(long alarmId, AstAlarmPanel.AlarmLevel level) {
                echo.setText(AstMessages.getFmt("demo.alarm.acked", alarmId));
            }
            public void onRemove(long alarmId, AstAlarmPanel.AlarmLevel level) {
                echo.setText(AstMessages.getFmt("demo.alarm.removed", alarmId));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        panel.putClientProperty("demo.a5.alarmEcho", onAlarm);
        panel.addAlarmListener(onAlarm);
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
        // ---- 行点击回调（W6 批次 B）：addRowClickListener——mouseReleased 左键、无拖拽、
        //      命中条目行且不在行右缘「确认」按钮区时回调行序（确认区保留既有确认语义不派发）----
        final JLabel rowClickEcho = lbl(AstMessages.get("demo.alarm.click-echo-init"));
        final java.util.function.Consumer<Integer> onRowClick = new java.util.function.Consumer<Integer>() {
            public void accept(Integer row) {
                rowClickEcho.setText(AstMessages.getFmt("demo.alarm.click-echo", row));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        panel.putClientProperty("demo.a5.alarmRowClick", onRowClick);
        panel.addRowClickListener(onRowClick);
        p.add(row(AstMessages.get("demo.common.ops"), addBtn, removeBtn, ackAllBtn, echo,
                lbl(AstMessages.get("demo.alarm.row-hint"))));
        p.add(row(null, rowClickEcho));
        // ---- 读回三件（W15-T1）：getAlarms() 排序视图快照（防御性副本——清外部不伤内部）/
        //      getAlarm(id) 全字段只读快照（不存在返回 null）/ isAcknowledged(id)
        //      （不存在返回 false，与 acknowledge/removeAlarm「不存在无操作」同口径）----
        final JLabel w15AlarmEcho = lbl(AstMessages.get("demo.alarm.w15-idle"));
        AstButton w15ReadOne = new AstButton(AstMessages.get("demo.alarm.w15-read-one"));
        w15ReadOne.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                AstAlarmPanel.AlarmInfo info = panel.getAlarm(w15SeedId);
                w15AlarmEcho.setText(info == null
                        ? AstMessages.get("demo.alarm.w15-missing")
                        : AstMessages.getFmt("demo.alarm.w15-one",
                                Long.valueOf(info.id), info.level, Boolean.valueOf(info.acknowledged)));
            }
        });
        AstButton w15ReadAll = new AstButton(AstMessages.get("demo.alarm.w15-read-all"));
        w15ReadAll.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                w15AlarmEcho.setText(AstMessages.getFmt("demo.alarm.w15-all",
                        Integer.valueOf(panel.getAlarms().size())));
            }
        });
        AstButton w15ReadAck = new AstButton(AstMessages.get("demo.alarm.w15-read-ack"));
        w15ReadAck.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                w15AlarmEcho.setText(AstMessages.getFmt("demo.alarm.w15-ack",
                        Boolean.valueOf(panel.isAcknowledged(w15SeedId))));
            }
        });
        p.add(row(AstMessages.get("demo.alarm.w15-tip"), w15ReadOne, w15ReadAll, w15ReadAck, w15AlarmEcho));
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
        // 自定义图标与色（demo 补齐）：setIcon(Type, Color) 覆盖四型固定映射（null 双参恢复按型）
        AstResult customIcon = new AstResult(AstResult.Type.SUCCESS, AstMessages.get("demo.common.completed"));
        customIcon.setIcon(AstIcon.Type.STAR_FILLED, new Color(0xE6A23C));
        p.add(row(null, fixed(customIcon, 360, 280), lbl(AstMessages.get("demo.result.custom-icon-hint"))));
        p.add(row(null, lbl(AstMessages.get("demo.result.hint"))));
        return p;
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

        // ---- W14-T5 实景：addCloseListener 关闭通知（多播）。× 点击独立通知通路（行为变化——
        //      原实现 × 硬编码 close(()->{}) 会覆盖清程序回调，现改为广播通知+不触碰回调；
        //      程序 close(Runnable) 不发 × 通知——两通路独立）；A5 弱引用纪律：client property
        //      挂事件源强持（匿名实例无外部强引用会被 GC 后静默失效）----
        final AstAlert w14a = new AstAlert(AstAlert.Type.WARNING, AstMessages.get("demo.alert.w14-title"),
                AstMessages.get("demo.alert.w14-body"), true);
        final JLabel alertCloseEcho = lbl(AstMessages.get("demo.alert.w14-init"));
        final Runnable onAlertClose = new Runnable() {
            public void run() { alertCloseEcho.setText(AstMessages.get("demo.alert.w14-closed")); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件）
        w14a.putClientProperty("demo.a5.alertClose", onAlertClose);
        w14a.addCloseListener(onAlertClose);
        p.add(section(AstMessages.get("demo.alert.w14-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.alert.w14-tip"),
                        row(null, fixed(w14a, 560, 72), alertCloseEcho))
        ));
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

        // ---- W14-T5 实景：按 key 单条编程关闭。show 五参重载末参 key（非空时与 close 关联）；
        //      close(owner,key) 恰关带键单条（已关/未知 key no-op 不误伤）；closeAll(owner)
        //      全清可见条目（排队项不动 FIFO 保持）----
        p.add(section(AstMessages.get("demo.message.w14-section"),
                row(null,
                    trigger(AstMessages.get("demo.message.w14-pop"), new Runnable() { public void run() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                    AstMessages.get("demo.message.w14-text"), 10000, "demo-job-done");   // key 关联
                    }}),
                    trigger(AstMessages.get("demo.message.w14-close"), new Runnable() { public void run() {
                    if (frame != null) AstMessage.close(frame, "demo-job-done");   // 恰关带键单条
                    }}),
                    trigger(AstMessages.get("demo.message.w14-close-all"), new Runnable() { public void run() {
                    if (frame != null) AstMessage.closeAll(frame);   // 全清可见条目
                    }}))
        ));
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
                    }}),
                    // ---- 正文点击回调（W6 批次 B）：show 第 8 参 onClick——mouseReleased 左键、
                    //      无拖拽且点击卡片正文（关闭按钮区除外）→ 回调并关闭卡片；×/超时/
                    //      dismissAll/owner 清算路径不触发（onClose 照常）----
                    trigger(AstMessages.get("demo.notification.click-pop"), new Runnable() { public void run() {
                    if (frame == null) return;
                    AstNotification.show(frame, AstNotification.NotificationType.INFO,
                    AstMessages.get("demo.notification.click-title"), AstMessages.get("demo.notification.click-desc"),
                    5000, AstNotification.Position.TOP_RIGHT, null, new Runnable() { public void run() {
                        AstMessage.show(frame, AstMessage.MessageType.SUCCESS,
                                AstMessages.get("demo.notification.click-opened"));
                    }});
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

        // ---- W14-T5 实景：key 关联单条关闭。show 九参全参入口（第 9 参 key；同 key 多次 show
        //      各自成条——Notification 无 Message 式合并）；dismiss(owner,key) 恰关同 key 可见条
        //      （排队未显示项不受影响 FIFO 保持；onClose 照常）----
        p.add(section(AstMessages.get("demo.notification.w14-section"),
                row(null,
                    trigger(AstMessages.get("demo.notification.w14-pop"), new Runnable() { public void run() {
                    if (frame == null) return;
                    AstNotification.show(frame, AstNotification.NotificationType.SUCCESS,
                    AstMessages.get("demo.notification.w14-title"), AstMessages.get("demo.notification.w14-text"),
                    10000, AstNotification.Position.TOP_RIGHT, null, null, "demo-sync-done");   // key 关联
                    }}),
                    trigger(AstMessages.get("demo.notification.w14-dismiss"), new Runnable() { public void run() {
                    if (frame != null) AstNotification.dismiss(frame, "demo-sync-done");   // 恰关同 key 条
                    }}))
        ));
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

        // ---- W14-T5 实景：prompt 输入式消息框（复用 confirm 卡片形态 + 正文下挂输入框）。
        //      确定 → onConfirm 携带输入框当前文本（空串允许确认，V1 不校验）；取消/×/Esc → onCancel ----
        p.add(section(AstMessages.get("demo.messagebox.w14-section"),
                row(null,
                    trigger(AstMessages.get("demo.messagebox.w14-prompt"), new Runnable() { public void run() {
                    if (frame == null) return;
                    AstMessageBox.prompt(frame, AstMessages.get("demo.messagebox.w14-text"),
                    AstMessages.get("demo.messagebox.w14-init"), new AstMessageBox.PromptCallback() {
                    public void onConfirm(String inputValue) {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.SUCCESS,
                    AstMessages.getFmt("demo.messagebox.w14-confirm", inputValue));
                    }
                    public void onCancel() {
                    if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                    AstMessages.get("demo.messagebox.w14-cancel"));
                    }
                    });
                    }}))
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

        // ---- W14-T5 实景：veto 拦截器。setBeforeCloseHandler(owner, handler) 须在 show 后调用
        //      （作用于当前卡片；随卡片生命周期——下次 show 默认无拦截）。仅用户路径征询
        //      （×/取消按钮/Esc/遮罩；确定按钮不征询）；false 阻止本次关闭；程序 close 不征询。
        //      演示口径：前 2 次征询否决（提示未保存），之后放行 ----
        p.add(section(AstMessages.get("demo.dialog.w14-section"),
                row(null, trigger(AstMessages.get("demo.dialog.w14-open"), new Runnable() { public void run() {
                    if (frame == null) return;
                    final int[] vetoes = {2};   // 前 2 次用户关闭尝试否决
                    JPanel w14Body = new JPanel(new BorderLayout());
                    w14Body.setOpaque(false);
                    w14Body.add(lbl(AstMessages.get("demo.dialog.w14-body")), BorderLayout.CENTER);
                    AstDialog.show(frame, AstMessages.get("demo.dialog.w14-title"), w14Body,
                            new AstDialog.ResultCallback() {
                                public void onResult(int resultCode) { /* 演示无需结算 */ }
                            });
                    AstDialog.setBeforeCloseHandler(frame, new java.util.function.BooleanSupplier() {
                        public boolean getAsBoolean() {
                            if (vetoes[0] > 0) {
                                vetoes[0]--;
                                AstMessage.show(frame, AstMessage.MessageType.WARNING,
                                        AstMessages.getFmt("demo.dialog.w14-veto", vetoes[0]));
                                return false;   // 阻止本次用户关闭（弹窗保持显示）
                            }
                            return true;   // 放行
                        }
                    });
                }})),
                lbl(AstMessages.get("demo.dialog.w14-tip"))));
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

        // ---- W14-T5 实景：veto 拦截器（与 AstDialog.setBeforeCloseHandler 同名 API 同契约——
        //      仅用户路径 ×/Esc/遮罩征询；false 阻止；程序 close 不征询；null 清除）。
        //      演示口径：前 1 次征询否决，之后放行 ----
        p.add(section(AstMessages.get("demo.drawer.w14-section"),
                row(null, trigger(AstMessages.get("demo.drawer.w14-open"), new Runnable() { public void run() {
                    if (frame == null) return;
                    final int[] vetoes = {1};
                    JPanel w14Body = new JPanel(new BorderLayout());
                    w14Body.setOpaque(false);
                    w14Body.add(lbl(AstMessages.get("demo.drawer.w14-body")), BorderLayout.CENTER);
                    AstDrawer.show(frame, AstDrawer.Direction.RIGHT,
                            AstMessages.get("demo.drawer.w14-title"), w14Body, 360, null);
                    AstDrawer.setBeforeCloseHandler(frame, new java.util.function.BooleanSupplier() {
                        public boolean getAsBoolean() {
                            if (vetoes[0] > 0) {
                                vetoes[0]--;
                                AstMessage.show(frame, AstMessage.MessageType.WARNING,
                                        AstMessages.getFmt("demo.drawer.w14-veto", vetoes[0]));
                                return false;
                            }
                            return true;
                        }
                    });
                }})),
                lbl(AstMessages.get("demo.drawer.w14-tip"))));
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
        // ---- 自定义纱罩底色（颜色变体展示批）：setBgColor 遮罩底色（含 alpha；null 回落模式默认色
        //      WRAP=主题 fillBlank）——danger token 半透明纱示例，构建时取主题 token（明暗各自可读）----
        Theme ldTint = ThemeManager.getCurrent();
        AstCard tintTarget = new AstCard(AstMessages.get("demo.loading.panel"));
        JPanel tintContent = new JPanel(new GridLayout(2, 1, 0, 4));
        tintContent.setOpaque(false);
        tintContent.add(lbl(AstMessages.get("demo.loading.orders")));
        tintContent.add(lbl(AstMessages.get("demo.loading.conv")));
        tintTarget.setContent(tintContent);
        final AstLoading tintLoading = new AstLoading(AstLoading.Mode.WRAP, tintTarget);
        Color ldDanger = ldTint.getDanger();
        tintLoading.setBgColor(new Color(ldDanger.getRed(), ldDanger.getGreen(), ldDanger.getBlue(), 0x50));
        p.add(section(AstMessages.get("demo.loading.section"),
                row(null, fixed(loading, 260, 130),
                    trigger(AstMessages.get("demo.loading.start"), new Runnable() { public void run() { loading.showLoading(AstMessages.get("demo.loading.text")); }}),
                    trigger(AstMessages.get("demo.loading.stop"), new Runnable() { public void run() { loading.hideLoading(); }})),
                row(null, fixed(tintLoading, 260, 130),
                    trigger(AstMessages.get("demo.loading.start"), new Runnable() { public void run() { tintLoading.showLoading(AstMessages.get("demo.loading.text")); }}),
                    lbl(AstMessages.get("demo.loading.bg-hint")))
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

        // ---- W14-T6 实景：service 一行式全屏加载。AstLoading.service(owner, text) 内部完成
        //      FULLSCREEN 实例装配 + setGlassPane + showLoading（替换宿主既有 glassPane 且
        //      不还原装配——调用方如需还原自行暂存，javadoc 写死；零全局登记，生命周期归调用方）；
        //      防锁死——2.5 秒后返回实例 hideLoading() 收口 ----
        p.add(section(AstMessages.get("demo.loading.w14-section"),
                row(null,
                trigger(AstMessages.get("demo.loading.w14-btn"), new Runnable() { public void run() {
                    if (frame == null) return;
                    final AstLoading svc = AstLoading.service(frame, AstMessages.get("demo.loading.w14-text"));
                    new javax.swing.Timer(2500, new java.awt.event.ActionListener() {
                        public void actionPerformed(java.awt.event.ActionEvent e) {
                            ((javax.swing.Timer) e.getSource()).stop();
                            svc.hideLoading();   // 调用方收口（anim.stop + setProgress(0) + 隐藏）
                        }
                    }).start();
                }}),
                lbl(AstMessages.get("demo.loading.w14-hint")))));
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

        // ---- W14-T6 实景：文案槽 + run 一行式。install(target, text) 幂等同句柄+文案更新；
        //      Handle.setText 热更新文案（spinner 中心下方一行）；run(target, text, body)
        //      执行任务体并 finally 自动卸载（异常路径同样卸载）----
        p.add(section(AstMessages.get("demo.progress-overlay.w14-section"),
                row(null, target,
                    trigger(AstMessages.get("demo.progress-overlay.w14-install"), new Runnable() { public void run() {
                        if (handle[0] != null) return;   // 幂等：已装则忽略
                        handle[0] = AstProgressOverlay.install(target, AstMessages.get("demo.progress-overlay.w14-text"));
                        javax.swing.Timer autoRemove = new javax.swing.Timer(3500, new java.awt.event.ActionListener() {
                            public void actionPerformed(java.awt.event.ActionEvent e) {
                                if (handle[0] != null && handle[0].isInstalled()) handle[0].remove();
                                handle[0] = null;
                            }
                        });
                        autoRemove.setRepeats(false);
                        autoRemove.start();
                    }}),
                    trigger(AstMessages.get("demo.progress-overlay.w14-run"), new Runnable() { public void run() {
                        // run = 同步便捷门面：任务体在调用线程（EDT）执行——短暂阻塞属 API 契约
                        // （异步任务请用 install + Handle.remove，javadoc 写死）；finally 自动卸载
                        AstProgressOverlay.run(target, AstMessages.get("demo.progress-overlay.w14-run-text"),
                                new Runnable() { public void run() {
                                    try { Thread.sleep(800); } catch (InterruptedException ignored) { }   // 模拟同步任务体
                                }});
                    }}),
                    lbl(AstMessages.get("demo.progress-overlay.w14-hint")))));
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

        // ---- W14-T6 实景：虚拟锚 + open 事件三口。showPopover(锚, 区) 程序化弹到指定锚定区
        //      （锚坐标系命中区——表格行内组件等无需入行布局；锚离层回落内部触发器锚定）；
        //      addOpenChangeListener 回 true/false（所有翻转路径集中 fire）+ setOnShow/setOnHide ----
        JPanel w14PopBody = new JPanel(new GridLayout(1, 1, 0, 4));
        w14PopBody.setOpaque(false);
        w14PopBody.add(lbl(AstMessages.get("demo.popover.w14-body")));
        final AstPopover w14Pop = new AstPopover(AstMessages.get("demo.popover.w14-title"), w14PopBody,
                AnimatedPopup.Direction.BELOW, AstMessages.get("demo.popover.w14-trigger"));
        final JLabel popOpenEcho = lbl(AstMessages.get("demo.popover.w14-init"));
        final java.util.function.Consumer<Boolean> onPopOpen = new java.util.function.Consumer<Boolean>() {
            public void accept(Boolean openState) {
                popOpenEcho.setText(AstMessages.getFmt("demo.popover.w14-echo",
                        Boolean.valueOf(openState.booleanValue())));
            }
        };
        w14Pop.addOpenChangeListener(onPopOpen);   // 强引用注册表（A5 快照广播逐监听器隔离）
        w14Pop.setOnShow(new Runnable() { public void run() {
            popOpenEcho.setText(AstMessages.get("demo.popover.w14-on-show"));   // open=true 同源钩子
        } });
        w14Pop.setOnHide(new Runnable() { public void run() {
            popOpenEcho.setText(AstMessages.get("demo.popover.w14-on-hide"));   // open=false 同源钩子（含 dismiss 路径）
        } });
        AstButton w14PopShow = new AstButton(AstMessages.get("demo.popover.w14-show"), AstButton.Type.PRIMARY, false);
        w14PopShow.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // 虚拟锚：锚=本按钮、区=按钮 bounds 下半（弹层锚定按钮底缘而非触发器中心）
                Rectangle area = new Rectangle(0, w14PopShow.getHeight() / 2,
                        w14PopShow.getWidth(), w14PopShow.getHeight() / 2);
                w14Pop.showPopover(w14PopShow, area);
            }
        });
        AstButton w14PopHide = new AstButton(AstMessages.get("demo.popover.w14-hide"));
        w14PopHide.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { w14Pop.hidePopover(); }
        });
        p.add(section(AstMessages.get("demo.popover.w14-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.popover.w14-tip"),
                        row(null, w14Pop, w14PopShow, w14PopHide, popOpenEcho))
        ));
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
        // 图标变体（demo 补齐）：setIconType(AstIcon.Type) 换消息行图标（null 回默认 QUESTION）
        AstPopconfirm warnIcon = new AstPopconfirm(AstMessages.get("demo.popconfirm.report-msg"),
                AstMessages.get("demo.popconfirm.report-trigger"));
        warnIcon.setIconType(AstIcon.Type.WARNING);
        AstPopconfirm dangerIcon = new AstPopconfirm(AstMessages.get("demo.popconfirm.delete-msg"),
                AstMessages.get("demo.popconfirm.delete-trigger"));
        dangerIcon.setIconType(AstIcon.Type.ERROR);
        p.add(section(AstMessages.get("demo.popconfirm.section2"),
                row(null, normal, warnIcon, dangerIcon, lbl(AstMessages.get("demo.popconfirm.icon-hint")))
        ));
        p.add(section(AstMessages.get("demo.popconfirm.section2"),
                row(null, normal)
        ));

        // ---- W14-T6 实景：虚拟锚（与 Popover showPopover(anchor,area) 统一 SPI）。
        //      showPopconfirm(锚, 区) 程序化把确认卡片弹到指定锚定区——组件本体无需入行布局
        //      （表格行内「删除」按钮等场景）；锚离层回落内部触发件锚定 ----
        // pc 组件本体不入窗（正是虚拟锚 SPI 适用形态）；虚拟锚弹层内确认/取消照常回调
        final AstPopconfirm w14pc = new AstPopconfirm(AstMessages.get("demo.popconfirm.w14-msg"),
                AstMessages.get("demo.popconfirm.w14-trigger"));
        w14pc.setConfirmType(AstButton.Type.DANGER);
        w14pc.setOnConfirm(new Runnable() {
            public void run() { result[0].setText(AstMessages.get("demo.popconfirm.w14-confirmed")); }
        });
        w14pc.setOnCancel(new Runnable() {
            public void run() { result[0].setText(AstMessages.get("demo.popconfirm.w14-cancelled")); }
        });
        AstButton w14pcHost = new AstButton(AstMessages.get("demo.popconfirm.w14-host"), AstButton.Type.DANGER, false);
        w14pcHost.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // 虚拟锚：锚=宿主按钮、区=按钮整格（卡片弹到按钮上方——Popconfirm 默认 ABOVE）
                w14pc.showPopconfirm(w14pcHost, new Rectangle(w14pcHost.getSize()));
            }
        });
        p.add(section(AstMessages.get("demo.popconfirm.w14-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.popconfirm.w14-tip"),
                        row(null, w14pcHost, result[0]))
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

        // ---- W14-T6 实景：manual 编程式提示。show(target, text) 直挂共享弹层（生命周期完全由
        //      调用方控制——manual 显示期悬停不抢弹层、退出路径也让位）；hide() 全局收起并解除
        //      manual 占用（悬停驱动自动恢复）；isShowing() = 共享弹层已挂载（含淡出期间）----
        final AstButton w14manual = new AstButton(AstMessages.get("demo.tooltip.w14-target"));
        AstTooltip.attach(w14manual, AstMessages.get("demo.tooltip.w14-hover-tip"));   // 同件兼悬停：互斥由 manual 占用保证
        final JLabel tooltipEcho = lbl(AstMessages.get("demo.tooltip.w14-init"));
        AstButton w14Show = new AstButton(AstMessages.get("demo.tooltip.w14-show"), AstButton.Type.PRIMARY, false);
        w14Show.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstTooltip.show(w14manual, AstMessages.get("demo.tooltip.w14-manual-text"));
                tooltipEcho.setText(AstMessages.get(AstTooltip.isShowing()
                        ? "demo.tooltip.w14-shown" : "demo.tooltip.w14-init"));
            }
        });
        AstButton w14Hide = new AstButton(AstMessages.get("demo.tooltip.w14-hide"));
        w14Hide.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstTooltip.hide();   // 收起共享弹层（无论 manual 或悬停来源）
                tooltipEcho.setText(AstMessages.get("demo.tooltip.w14-hidden"));
            }
        });
        p.add(section(AstMessages.get("demo.tooltip.w14-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.tooltip.w14-tip"),
                        row(null, w14manual, w14Show, w14Hide, tooltipEcho))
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

    // ==================== AI 组件族 B5（2026-11-02）：流式打字机 / 模型推理状态 ====================

    /** ModelStatus「模拟推理」的 token 步进随机源（每分片 +3~9）。 */
    private static final java.util.Random MODEL_STATUS_RANDOM = new java.util.Random();

    /**
     * Typewriter 演示页（AI 组件族 B5）：200ms 分片定时器流式上屏（预置中英混排分片，
     * 展示统一逐字折行 char-level wrapping），分片放完自动 complete()（停光标 + 完成
     * 回调状态行回显）；「重播」setText("") 清空重流。定时器走
     * ShowcaseKit.typewriterDemoTimer 熄火簿记（页面重建/离页停表）。
     */
    private static JComponent demoTypewriter() {
        stopTypewriterDemoTimer();
        final AstTypewriter tw = new AstTypewriter();
        final JLabel echo = lbl(AstMessages.get("demo.typewriter.echo-streaming"));
        final Runnable onDone = new Runnable() {
            /** 完成回调（complete() 状态迁移时触发一次）：状态行回显终态。 */
            public void run() { echo.setText(AstMessages.get("demo.typewriter.echo-done")); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        tw.putClientProperty("demo.a5.typewriter", onDone);
        tw.addCompletionListener(onDone);
        // 预置分片：中英混排 + \n 强制分行（流式上屏的折行口径演示素材）
        final String[] chunks = {
                "Typewriter 流式打字机：LLM 回复分片逐段上屏，",
                "流式态末行携带打字光标（方波闪烁）。\n",
                "中英混排时统一逐字折行（char-level wrapping）。\n",
                "complete() 结束流式态：停光标并触发完成回调（幂等，不重复触发）。"
        };
        final int[] idx = {0};
        final Runnable[] start = new Runnable[1];
        start[0] = new Runnable() {
            /** 开流：清空复位非流式 → 起 200ms 分片定时器（进页自动跑一次，「重播」复用）。 */
            public void run() {
                stopTypewriterDemoTimer();
                tw.setText("");                        // 整体替换并复位（不触发完成回调）
                idx[0] = 0;
                echo.setText(AstMessages.get("demo.typewriter.echo-streaming"));
                ShowcaseKit.typewriterDemoTimer = new javax.swing.Timer(200,
                        new java.awt.event.ActionListener() {
                            public void actionPerformed(java.awt.event.ActionEvent e) {
                                if (idx[0] < chunks.length) {
                                    tw.append(chunks[idx[0]++]);   // EDT 定时分片上屏
                                } else {
                                    stopTypewriterDemoTimer();
                                    tw.complete();                 // 流末收尾：停光标 + 完成回调
                                }
                            }
                        });
                ShowcaseKit.typewriterDemoTimer.start();
            }
        };
        start[0].run();
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.typewriter.section"),
                row(null, fixed(tw, 540, 240)),
                row(null, trigger(AstMessages.get("demo.typewriter.replay"),
                        new Runnable() { public void run() { start[0].run(); } }), echo)
        ));
        // 功能ⓧ3（2026-11-07）：typeAll 逐字打印——interval 步进等宽节奏（与分片流式对照）
        final AstTypewriter tw2 = new AstTypewriter();
        final JLabel echo2 = lbl(AstMessages.get("demo.typewriter.echo-streaming"));
        final Runnable onDone2 = new Runnable() {
            /** 完成回调：typeAll 完稿自动 complete()（同分片路径）。 */
            public void run() { echo2.setText(AstMessages.get("demo.typewriter.echo-done")); }
        };
        // A5 弱引用纪律：同上，挂各自事件源强持（tw2 与 tw 实例不同，同名 key 无冲突）
        tw2.putClientProperty("demo.a5.typewriter", onDone2);
        tw2.addCompletionListener(onDone2);
        final Runnable[] typeStart = new Runnable[1];
        typeStart[0] = new Runnable() {
            /** 逐字重播：typeAll(全文, 40ms/字)——自动流式 + 完稿 complete。 */
            public void run() {
                echo2.setText(AstMessages.get("demo.typewriter.echo-streaming"));
                tw2.typeAll(AstMessages.get("demo.typewriter.typeall-text"), 40);
            }
        };
        typeStart[0].run();   // 进页自动跑一次
        JPanel tp2 = vstack();
        tp2.add(section(AstMessages.get("demo.typewriter.typeall-section"),
                row(null, fixed(tw2, 540, 200)),
                row(null, trigger(AstMessages.get("demo.typewriter.typeall-replay"),
                        new Runnable() { public void run() { typeStart[0].run(); } }), echo2)
        ));
        p.add(tp2);

        // ---- stop/finishNow（W15-T2）：stop 中途停——已打文字保留、不触发完成回调；
        //      finishNow 中途调用立即全文上屏 + 完成回调恰一次（无打印 no-op）；
        //      complete() 既有语义不变（只切流式态、不停逐字表——坑①行为核验钉同口径）----
        final AstTypewriter w15Tw = new AstTypewriter();
        final JLabel w15TwEcho = lbl(AstMessages.get("demo.typewriter.w15-idle"));
        final Runnable w15TwDone = new Runnable() {
            public void run() { w15TwEcho.setText(AstMessages.get("demo.typewriter.w15-done")); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        w15Tw.putClientProperty("demo.a5.typewriter", w15TwDone);
        w15Tw.addCompletionListener(w15TwDone);
        final Runnable[] w15TypeStart = new Runnable[1];
        w15TypeStart[0] = new Runnable() {
            public void run() {
                w15TwEcho.setText(AstMessages.get("demo.typewriter.w15-idle"));
                w15Tw.typeAll(AstMessages.get("demo.typewriter.w15-text"), 80);   // 慢拍留出 stop 窗口
            }
        };
        AstButton w15TwReplay = new AstButton(AstMessages.get("demo.typewriter.w15-replay"), AstButton.Type.PRIMARY, false);
        w15TwReplay.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { w15TypeStart[0].run(); }
        });
        AstButton w15TwStop = new AstButton(AstMessages.get("demo.typewriter.w15-stop"));
        w15TwStop.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Tw.stop();   // 停表保留已打文字；完成回调不触发
                w15TwEcho.setText(AstMessages.get("demo.typewriter.w15-stopped"));
            }
        });
        AstButton w15TwFinish = new AstButton(AstMessages.get("demo.typewriter.w15-finish"));
        w15TwFinish.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Tw.finishNow();   // 立即全文 + 完成回调恰一次
            }
        });
        w15TypeStart[0].run();   // 进页自动跑一次
        JPanel tp3 = vstack();
        tp3.add(section(AstMessages.get("demo.typewriter.w15-section"),
                row(null, fixed(w15Tw, 540, 120)),
                row(null, w15TwReplay, w15TwStop, w15TwFinish, w15TwEcho)
        ));
        p.add(tp3);
        p.add(row(null, lbl(AstMessages.get("demo.typewriter.hint"))));
        return p;
    }

    /**
     * ModelStatus 演示页（AI 组件族 B5）：五状态按钮直切单态 + 「模拟推理」SwingWorker
     * 全周期（THINKING 300ms → STREAMING 逐 100ms 喂 token +3~9 → 2s 后 DONE 定格）+
     * 「模拟失败」ERROR；回显行演示 getState()/getTokenCount() 读取口径。Worker 走
     * ShowcaseKit.modelStatusWorker 熄火簿记（离页/页面重建 cancel(true)）。
     */
    private static JComponent demoModelStatus() {
        stopModelStatusWorker();
        final AstModelStatus status = new AstModelStatus();
        final JLabel echo = lbl(" ");
        final Runnable refresh = new Runnable() {
            /** 回显 getState()/getTokenCount()（组件文案行之外的读取 API 演示）。 */
            public void run() {
                echo.setText(AstMessages.getFmt("demo.model-status.echo",
                        status.getState(), status.getTokenCount()));
            }
        };
        refresh.run();
        JPanel stateRow = row(null);
        for (final AstModelStatus.State s : AstModelStatus.State.values()) {
            // 按钮文案复用组件自带 model.status.* i18n 键（State 枚举名小写派生，同 iconKey 口径）
            AstButton b = new AstButton(AstMessages.get(
                    "model.status." + s.name().toLowerCase(java.util.Locale.ROOT)));
            b.addActionListener(new java.awt.event.ActionListener() {
                /** 直切单态（THINKING 三点弹跳 / STREAMING 实时统计等状态内建表现自走）。 */
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    stopModelStatusWorker();
                    status.setState(s);
                    refresh.run();
                }
            });
            stateRow.add(b);
        }
        AstButton simulate = trigger(AstMessages.get("demo.model-status.simulate"), new Runnable() {
            public void run() {
                stopModelStatusWorker();
                ShowcaseKit.modelStatusWorker = new SwingWorker<Void, Void>() {
                    @Override protected Void doInBackground() {
                        try {
                            status.setState(AstModelStatus.State.THINKING);   // 思考 300ms
                            Thread.sleep(300);
                            if (isCancelled()) return null;
                            status.setState(AstModelStatus.State.STREAMING);  // 生成 2s：逐 100ms 喂 token
                            int tokens = 0;
                            long deadline = System.currentTimeMillis() + 2000;
                            while (System.currentTimeMillis() < deadline) {
                                Thread.sleep(100);
                                if (isCancelled()) return null;
                                tokens += 3 + MODEL_STATUS_RANDOM.nextInt(7);   // +3~9
                                status.updateTokens(tokens);                    // 任意线程可调
                            }
                            status.setState(AstModelStatus.State.DONE);       // 定格统计终值
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();   // 熄火中断：安静退出（页面已弃）
                        }
                        return null;
                    }
                    @Override protected void done() { refresh.run(); }   // done() 在 EDT：回显终态
                };
                ShowcaseKit.modelStatusWorker.execute();
            }
        });
        AstButton fail = new AstButton(AstMessages.get("demo.model-status.fail"), AstButton.Type.DANGER, false);
        fail.addActionListener(new java.awt.event.ActionListener() {
            /** 模拟失败：ERROR（danger ✗ + 重试提示文案）。 */
            public void actionPerformed(java.awt.event.ActionEvent e) {
                stopModelStatusWorker();
                status.setState(AstModelStatus.State.ERROR);
                refresh.run();
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.model-status.section"),
                row(null, status),
                stateRow,
                row(null, simulate, fail, echo)
        ));
        // ---- 自定义错误文案与 CANCELLED（W15-T4）：两参 setState(ERROR, 文案) 语义 =
        //      setState + setErrorMessage 按序（同态重设文案仍更新）；setErrorMessage(null)
        //      显式清除回落 i18n 默认；CANCELLED 态按钮已随上方 State.values() 派生自动出现
        //      （枚举值 + model.status.cancelled 键即直切——demo 零改动实景，T4 申报口径）----
        AstButton w15Custom = new AstButton(AstMessages.get("demo.model-status.w15-custom"), AstButton.Type.DANGER, false);
        w15Custom.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                stopModelStatusWorker();
                status.setState(AstModelStatus.State.ERROR,
                        AstMessages.get("demo.model-status.w15-msg"));   // 自定义文案替代默认
                refresh.run();
            }
        });
        AstButton w15ClearMsg = new AstButton(AstMessages.get("demo.model-status.w15-clear"));
        w15ClearMsg.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                status.setErrorMessage(null);   // ERROR 态清除：回落 i18n 默认文案
                refresh.run();
            }
        });
        p.add(row(null, w15Custom, w15ClearMsg,
                lbl(AstMessages.get("demo.model-status.w15-hint"))));
        p.add(row(null, lbl(AstMessages.get("demo.model-status.hint"))));
        return p;
    }
}
