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
 * Showcase「demo.category.composite」分类页（agent-ready P2 Task 3 自 ComponentShowcase 拆出）。
 * register() = 原 buildRegistry 内本分类 reg() 调用块原样搬移（注册顺序不变）；
 * 示例工厂方法逐行搬移，面板构造逻辑零改动。
 */
public final class CompositePages {
    private CompositePages() { }

    /** 注册本分类全部示例条目（顺序 = 原 buildRegistry 内注册顺序）。 */
    public static void register() {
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
    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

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

        // ---- W17-T2 实景（一景一族新 API）：「行级操作」setRowActions——每行行尾一枚
        //      「详情」钮（内层表覆盖层形态：钮区消费点击、其余区域穿透），回调收
        //      (数据视图行号, 标签) 所见即所点，与上方工具栏 CRUD 三通道正交并存；
        //      「装载回调」setOnLoaded/setOnLoadError 仅异步模式触发（内存切片同步落表
        //      不触发）——切「切异步模式」或「模拟一次加载失败」即见回显；「回填筛选/
        //      复位/读回」setFilterValues（走与查询按钮同一链路：页号回 1+双模式重载）/
        //      resetFilter/getFilterBar（与内部同源实例）；「加载态」setLoading 手动脉冲
        //      0.9s（异步装载期组件自动进出——同一开关）
        final JLabel w17Echo = lbl(AstMessages.get("demo.w17.crud.echo-init"));
        final int[] loadedOk = {0};
        page.setOnLoaded(new Runnable() {
            public void run() {
                loadedOk[0]++;
                w17Echo.setText(AstMessages.getFmt("demo.w17.crud.echo-loaded", Integer.valueOf(loadedOk[0])));
            }
        });
        page.setOnLoadError(new Consumer<Throwable>() {
            public void accept(Throwable t) {
                w17Echo.setText(AstMessages.getFmt("demo.w17.crud.echo-error",
                        t == null ? "-" : String.valueOf(t.getMessage())));
            }
        });
        page.setRowActions(Arrays.asList(AstMessages.get("demo.w17.crud.row-action")),
                new BiConsumer<Integer, String>() {
                    public void accept(Integer row, String label) {
                        Object code = page.getTable().getValueAt(row.intValue(), 0);
                        w17Echo.setText(AstMessages.getFmt("demo.w17.crud.echo-action",
                                label, String.valueOf(code), row));
                    }
                });
        final AstButton fillBtn = new AstButton(AstMessages.get("demo.w17.crud.fill"), AstButton.Type.PRIMARY, false);
        fillBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                Map<String, Object> v = new LinkedHashMap<String, Object>();
                v.put(colName, mats[0]);
                v.put(colType, types[1]);
                page.setFilterValues(v);   // 未命中标签静默 no-op；缺席字段保持原值
                w17Echo.setText(AstMessages.get("demo.w17.crud.echo-filled"));
            }
        });
        final AstButton resetBtn = new AstButton(AstMessages.get("demo.w17.crud.reset"));
        resetBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                page.resetFilter();   // 全字段回规格默认 → FilterBar reset 同语义
                w17Echo.setText(AstMessages.get("demo.w17.crud.echo-reset"));
            }
        });
        final AstButton barBtn = new AstButton(AstMessages.get("demo.w17.crud.bar"));
        barBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstFilterBar fb = page.getFilterBar();   // getFilterBarForTest 转正——同一字段同源
                w17Echo.setText(AstMessages.getFmt("demo.w17.crud.echo-bar",
                        fb == null ? Integer.valueOf(0) : Integer.valueOf(fb.collectParams().size())));
            }
        });
        final AstButton loadStateBtn = new AstButton(AstMessages.get("demo.w17.crud.loading"));
        loadStateBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                pulseLoading(new Runnable() { public void run() { page.setLoading(true); } },
                        new Runnable() { public void run() { page.setLoading(false); } });
            }
        });

        page.setData(rows);
        fixed(page, 880, 470);
        // ---- FilterBar 选项热替换（W7 批次 B）：独立小节——setOptions(标签, 新选项)单字段
        //      重建；当前值在新集内静默保留（零通知），不在则回落首项 + onParamsChanged
        //      恰一次（程序灌入路径唯一一次通知）。注意：setOptions 会改写共享
        //      FilterFieldSpec 的选项集——同 spec 跨板复用须各持副本 ----
        final AstFilterBar fbar = new AstFilterBar(
                new AstFilterBar.FilterFieldSpec(colName, AstFilterBar.FilterFieldSpec.Type.TEXT),
                new AstFilterBar.FilterFieldSpec(colType, AstFilterBar.FilterFieldSpec.Type.SELECT)
                        .options(Arrays.asList(types)).defaultValue(types[1]));
        final JLabel filterEcho = lbl(AstMessages.get("demo.crudpage.filter-echo-init"));
        final int[] paramChanges = {0};
        fbar.setOnParamsChanged(new Runnable() {
            public void run() {   // 用户改选 or 灌入回落——两种值实际变化的路径共用本通道
                paramChanges[0]++;
                filterEcho.setText(AstMessages.getFmt("demo.crudpage.filter-echo",
                        String.valueOf(fbar.collectParams().get(colType)), Integer.valueOf(paramChanges[0])));
            }
        });
        final AstButton swapBtn = new AstButton(AstMessages.get("demo.crudpage.filter-swap"));
        final boolean[] swapped = {false};
        swapBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // 交替两组：两项子集（通常不含当前值 → 回落首项+恰一次通知）↔ 全量
                //（回落后的首项在集内 → 静默保留零通知）
                List<String> opts = swapped[0] ? Arrays.asList(types)
                        : Arrays.asList(types[0], types[3]);
                fbar.setOptions(colType, opts);
                swapped[0] = !swapped[0];
                filterEcho.setText(AstMessages.getFmt("demo.crudpage.filter-echo",
                        String.valueOf(fbar.collectParams().get(colType)), Integer.valueOf(paramChanges[0])));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.crudpage.section"),
                row(null, lbl(AstMessages.get("demo.crudpage.memory-hint"))),
                row(null, lblWrap(AstMessages.get("demo.crudpage.async-hint"))),
                row(null, page),
                row(null, lbl(AstMessages.get("demo.crudpage.toolbar-hint"))),
                row(null, lbl(AstMessages.get("demo.crudpage.dirty-hint"))),
                row(null, lbl(AstMessages.get("demo.crudpage.colpanel-hint"))),
                row(AstMessages.get("demo.common.ops"), modeBtn, failBtn, colBtn, modeLbl, echo),
                row(AstMessages.get("demo.w17"), fillBtn, resetBtn, barBtn, loadStateBtn, w17Echo)
        ));
        p.add(section(AstMessages.get("demo.crudpage.filterbar-live"),
                row(null, fbar),
                row(AstMessages.get("demo.common.ops"), swapBtn, filterEcho)
        ));
        return p;
    }
    /**
     * 聚合组件页（AstFormDialog Spec 驱动弹窗表单，组合层 composite 包）：
     * 三个按钮——同步提交（名称空首提校验失败保窗 → 补值再提成功 toast）、
     * 编辑回填（setInitialValues 三字段 → 提交回显新旧名）、异步提交
     * （A3 AsyncSubmitListener + 2 秒真后台延迟：组件托管 loading/关闭锁/防重复；首提 fail 保窗 +
     * 按钮恢复 + 错误提示，次提 success 关窗——AstDialog.Completion 异步结算契约的实景示范）。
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

        // ---- 异步提交（A3 AsyncSubmitListener）：组件托管 loading/关闭锁/防重复；
        //      首提 fail("...") 演示恢复+错误提示，次提 success 关窗 ----
        final AstButton asyncBtn = new AstButton(AstMessages.get("demo.formdialog.async-btn"));
        final int[] submits = {0};
        asyncBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                new AstFormDialog(AstMessages.get("demo.formdialog.async-title"),
                        crudFieldSpecs(colName, colType, colQty, types, AstMessages.get("demo.crudpage.mat-1")))
                        .show(ownerOf(asyncBtn), new AstFormDialog.AsyncSubmitListener() {
                            public void onSubmit(final Map<String, String> values, final org.swelement.ui.AstDialog.Completion done) {
                                submits[0]++;
                                AsyncTasks.run(new AsyncTasks.BackgroundTask<Boolean>() {
                                    public Boolean run() throws Exception {
                                        try { Thread.sleep(2000); }               // 2 秒模拟保存往返
                                        catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                                        if (submits[0] % 2 == 1) throw new IllegalStateException(
                                                AstMessages.get("demo.formdialog.boom-title"));
                                        return Boolean.TRUE;
                                    }
                                }, new AsyncTasks.SuccessCallback<Boolean>() {
                                    public void onSuccess(Boolean r) {
                                        echo.setText(AstMessages.getFmt("demo.formdialog.async-done",
                                                submits[0], values.get(colName), values.get(colQty)));
                                        done.success();                            // 关窗
                                    }
                                }, new AsyncTasks.FailureCallback() {
                                    public void onFailure(Exception ex) {
                                        echo.setText(AstMessages.getFmt("demo.formdialog.async-boom", submits[0]));
                                        done.fail(ex.getMessage());               // 保窗 + 错误提示
                                    }
                                });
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
    /** 宿主 GlassPane 子树 BFS 定位卡片内 PRIMARY 按钮（抽屉演示校验失败回显挂 listener 用；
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
        // ---- 单卡增量更新（W7 批次 B）：updateKpi(标题, 值)——只推「产量」卡（对照上方
        //      「刷新数据」整组重建：他卡不重滚、无重建闪烁），走 Statistic 既有 400ms
        //      滚动且从当前显示值起步 ----
        final String outputTitle = AstMessages.get("demo.kpiboard.kpi-output");
        final AstButton pushBtn = new AstButton(AstMessages.get("demo.kpiboard.push"));
        final JLabel pushEcho = lbl(" ");
        pushBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                state[0][0] = round3(state[0][0] * (1 + (rnd.nextDouble() * 0.04 - 0.02)));   // 产量 ±2%
                board.updateKpi(outputTitle, state[0][0]);   // 未命中 no-op；他卡动画不重启
                pushEcho.setText(AstMessages.getFmt("demo.kpiboard.push-echo",
                        outputTitle, Double.valueOf(state[0][0])));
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

        // ---- W17-T4 实景：「单卡移除」removeKpi——updateKpi 同款 title 定位（首个命中；
        //      未命中含 null 静默 no-op），整墙重建生效、实时通道不受影响；「加载态」
        //      setLoading 手动脉冲 0.9s——LIST 型骨架铺满本件（纯手动开关，需显式退出）
        final JLabel w17Echo = lbl(" ");
        final String defectTitle = AstMessages.get("demo.kpiboard.kpi-defect");
        final AstButton rmKpiBtn = new AstButton(AstMessages.get("demo.w17.kpi.remove"), AstButton.Type.PRIMARY, false);
        rmKpiBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                board.removeKpi(defectTitle);   // 首次点击移除；此后未命中 no-op（计数不动）
                w17Echo.setText(AstMessages.getFmt("demo.w17.kpi.echo-remove",
                        Integer.valueOf(board.getKpiCount())));
            }
        });
        final AstButton loadStateBtn = new AstButton(AstMessages.get("demo.w17.kpi.loading"));
        loadStateBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                pulseLoading(new Runnable() { public void run() { board.setLoading(true); } },
                        new Runnable() { public void run() { board.setLoading(false); } });
                w17Echo.setText(AstMessages.get("demo.w17.kpi.echo-loading"));
            }
        });
        fixed(board, 880, 480);
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.kpiboard.section"),
                row(null, lbl(AstMessages.get("demo.kpiboard.hint-scroll"))),
                row(null, board),
                row(null, lblWrap(AstMessages.get("demo.kpiboard.hint-badge"))),
                row(null, lblWrap(AstMessages.get("demo.kpiboard.hint-live"))),
                row(AstMessages.get("demo.common.ops"), refreshBtn, pushBtn, pushEcho,
                        lbl(AstMessages.get("demo.kpiboard.live")), live),
                row(AstMessages.get("demo.w17"), rmKpiBtn, loadStateBtn, w17Echo)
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
    /** W17 实景：各组件「加载态」手动脉冲共用节拍——进入后 900ms 自动退出（一次性
     *  Timer 零常驻时钟；组件各自 setLoading(boolean) 统一模式即设即生效）。 */
    private static void pulseLoading(final Runnable enter, final Runnable exit) {
        enter.run();
        javax.swing.Timer t = new javax.swing.Timer(900, new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { exit.run(); }
        });
        t.setRepeats(false);
        t.start();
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
        // ---- W17-T1 实景（一景一族新 API）：「选中回调」setOnSelectionChanged——用户点击/
        //      键盘、程序 setSelectedRawRow（上方清除钮同样触发收 null）、数据重灌清选三路统一
        //      覆盖，同值重选不重发；「行增量三件」addMasterRow/updateMasterRow/removeMasterRow
        //      仅内存模式可用（loader 模式下 demo 先自查提示不触发 ISE）；updateMasterRow 选中
        //      行时右侧详情立即联动重渲染；「加载态」setLoading 手动脉冲 0.9s 自动退出（loader
        //      取数期组件自动进出——同一开关）；「刷新详情」refreshDetail 重置同值短路键重走
        //      renderer（选中行号未变，不触发选择回调）
        final JLabel w17Echo = lbl(AstMessages.get("demo.w17.mv.echo-init"));
        view.setOnSelectionChanged(new Consumer<Object[]>() {
            public void accept(Object[] v) {
                w17Echo.setText(v == null
                        ? AstMessages.get("demo.w17.mv.echo-cleared")
                        : AstMessages.getFmt("demo.w17.mv.echo-sel", String.valueOf(v[0])));
            }
        });
        final int[] added = {0};   // 净追加行数（内存模式视图行数 = rows.size() + added[0]）
        final AstButton addRowBtn = new AstButton(AstMessages.get("demo.w17.mv.add"), AstButton.Type.PRIMARY, false);
        addRowBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (loaderMode[0]) {
                    w17Echo.setText(AstMessages.get("demo.w17.mv.echo-loader"));
                    return;
                }
                added[0]++;
                int i = added[0];
                view.addMasterRow(new Object[]{String.format("M-%03d", 12 + i),
                        mats[i % mats.length], types[i % types.length]});
                w17Echo.setText(AstMessages.getFmt("demo.w17.mv.echo-added",
                        String.format("M-%03d", 12 + i), Integer.valueOf(12 + added[0])));
            }
        });
        final AstButton updBtn = new AstButton(AstMessages.get("demo.w17.mv.update"));
        updBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int sel = view.getSelectedRawRow();
                Object[] cur = view.getSelectedRowValues();
                if (loaderMode[0] || sel < 0 || cur == null) {
                    w17Echo.setText(AstMessages.get(loaderMode[0]
                            ? "demo.w17.mv.echo-loader" : "demo.w17.mv.echo-no-sel"));
                    return;
                }
                view.updateMasterRow(sel, new Object[]{cur[0], cur[1],
                        types[(sel + 1) % types.length]});   // 类型位轮换一格——选中行详情即时重渲染
                w17Echo.setText(AstMessages.getFmt("demo.w17.mv.echo-updated", String.valueOf(cur[0])));
            }
        });
        final AstButton rmBtn = new AstButton(AstMessages.get("demo.w17.mv.remove"));
        rmBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (loaderMode[0]) {
                    w17Echo.setText(AstMessages.get("demo.w17.mv.echo-loader"));
                    return;
                }
                if (added[0] <= 0) {
                    w17Echo.setText(AstMessages.get("demo.w17.mv.echo-remove-base"));
                    return;   // 预置 12 行不在本景删除范围（防把演示数据删空）
                }
                int last = 12 + added[0] - 1;
                view.removeMasterRow(last);
                added[0]--;
                w17Echo.setText(AstMessages.getFmt("demo.w17.mv.echo-removed",
                        Integer.valueOf(12 + added[0]), Integer.valueOf(12 + added[0])));
            }
        });
        final AstButton loadStateBtn = new AstButton(AstMessages.get("demo.w17.mv.loading"));
        loadStateBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                pulseLoading(new Runnable() { public void run() { view.setLoading(true); } },
                        new Runnable() { public void run() { view.setLoading(false); } });
            }
        });
        final AstButton refreshBtn = new AstButton(AstMessages.get("demo.w17.mv.refresh"));
        refreshBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                view.refreshDetail();
                w17Echo.setText(AstMessages.get("demo.w17.mv.echo-refreshed"));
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
                row(AstMessages.get("demo.common.ops"), clearBtn, loadBtn, echo),
                row(AstMessages.get("demo.w17"), addRowBtn, updBtn, rmBtn, loadStateBtn, refreshBtn, w17Echo)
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
        // ---- W17-T6 实景：「增量样本」appendSamples——逐值走底层 appendSample 单通道
        //      （all-or-nothing 预校验；末点 10.25 超 USL 新增违规点，判异清单/能力面板联动）；
        //      「规格限清除/重设」clearSpecLimits——立项 javadoc 明文留白即补（参考线随撤、
        //      角标随隐、面板回未设置；未设时幂等）↔ setLslUsl 重设；「违规点击/模式回调」
        //      setOnViolationClicked（判异清单行真实点击，(行号,违规下标) 快照）/
        //      setOnModeChanged（分段与程序 setShowMr/setSubgroupSize 统一，仅实际变化触发）；
        //      「透出」isShowMr/getSubgroupSize——页级读数与底层一致；「加载态」setLoading
        //      手动脉冲（主图区骨架，分段/双面板不遮）
        final JLabel w17Echo = lbl(" ");
        page.setOnViolationClicked(new java.util.function.BiConsumer<Integer, Integer>() {
            public void accept(Integer row, Integer idx) {
                w17Echo.setText(AstMessages.getFmt("demo.w17.spc.echo-viol", row, idx));
            }
        });
        page.setOnModeChanged(new java.util.function.IntConsumer() {
            public void accept(int mode) {
                w17Echo.setText(AstMessages.getFmt("demo.w17.spc.echo-mode",
                        Integer.valueOf(mode), Boolean.valueOf(page.isShowMr()),
                        Integer.valueOf(page.getSubgroupSize())));
            }
        });
        final AstButton appendBtn = new AstButton(AstMessages.get("demo.w17.spc.append"), AstButton.Type.PRIMARY, false);
        appendBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // 5 点批：末点超 USL 10.2 → 新违规点（X̄-R 子组 n=5 下恰补一组满组）
                page.appendSamples(new double[]{10.01, 10.02, 10.01, 10.03, 10.25});
                w17Echo.setText(AstMessages.get("demo.w17.spc.echo-append"));
            }
        });
        final AstButton specBtn = new AstButton(AstMessages.get("demo.w17.spc.clearspec"));
        final boolean[] specOn = {true};
        specBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                specOn[0] = !specOn[0];
                if (specOn[0]) {
                    page.setLslUsl(9.8, 10.2);   // 清后可重设（通道不受影响）
                    w17Echo.setText(AstMessages.get("demo.w17.spc.echo-set"));
                } else {
                    page.clearSpecLimits();   // 未设规格限调用幂等
                    w17Echo.setText(AstMessages.get("demo.w17.spc.echo-clear"));
                }
                specBtn.setText(AstMessages.get(specOn[0]
                        ? "demo.w17.spc.clearspec" : "demo.w17.spc.setspec"));
            }
        });
        final AstButton loadStateBtn = new AstButton(AstMessages.get("demo.w17.spc.loading"));
        loadStateBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                pulseLoading(new Runnable() { public void run() { page.setLoading(true); } },
                        new Runnable() { public void run() { page.setLoading(false); } });
                w17Echo.setText(AstMessages.get("demo.w17.spc.echo-loading"));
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
                        lbl(AstMessages.get("demo.spcpage.rules-label")), rulesSeg),
                row(AstMessages.get("demo.w17"), appendBtn, specBtn, loadStateBtn, w17Echo)
        ));
        return p;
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
        // ---- 增量移除设备卡（W7 批次 B）：removeDevice(id)——按 id 摘卡（整墙重建语义，
        //      故障计数随 rebuild 重算；未命中/再点静默 no-op——数据源抖动不炸 UI）----
        final AstButton removeBtn = new AstButton(AstMessages.get("demo.devicemonitor.remove-btn"));
        final JLabel removeEcho = lbl(" ");
        removeBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                wall.removeDevice("OVEN-02");   // 首点摘除故障炉；再点未命中静默 no-op
                removeEcho.setText(AstMessages.getFmt("demo.devicemonitor.remove-echo",
                        Integer.valueOf(wall.getDeviceCount())));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.devicemonitor.section"),
                row(null, lblWrap(AstMessages.get("demo.devicemonitor.hint-status"))),
                row(null, wall),
                row(null, lblWrap(AstMessages.get("demo.devicemonitor.hint-metrics"))),
                row(null, lblWrap(AstMessages.get("demo.devicemonitor.hint-live"))),
                row(AstMessages.get("demo.common.ops"), lbl(AstMessages.get("demo.devicemonitor.live")), live,
                        removeBtn, removeEcho)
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
        // ---- W17-T5 实景（一景一族新 API）：「账本删改」updateReport/removeReport——按
        //      引用同一性定位（ReportEntry 不可变故 update 收 (target,updated) 引用对位），
        //      未命中静默 no-op、汇总与今日表同步重算；「表单回填」setFormValues——值填充
        //      ≠选项列表 setter（不动 setStations/setTeams 维护的 SELECT 选项集，null 保留
        //      现值）；「只读」setReadOnly——提交/删改拒，addReport/setFormValues 预灌不拒；
        //      「提交中」setSubmitting——按钮禁用防重（与未设工单/只读禁用并联调和）；
        //      「异步报工」setOnReport——配置后提交走异步：校验通过收 (entry, finish)，
        //      落列/拒绝由收尾消费者负责（重复调用忽略——首个结果生效；600ms 后首单落列
        //      次单驳回对照）；两通道共存写死：异步配置期同步 ReportListener 挂起，null
        //      清除后恢复
        final JLabel w17Echo = lbl(" ");
        final AstButton updBtn = new AstButton(AstMessages.get("demo.w17.wo.update"), AstButton.Type.PRIMARY, false);
        updBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                java.util.List<AstWorkOrderReportPage.ReportEntry> snap = page.getReports();   // 同引用快照
                if (snap.isEmpty()) {
                    w17Echo.setText(AstMessages.get("demo.w17.wo.echo-remove-none"));
                    return;
                }
                AstWorkOrderReportPage.ReportEntry first = snap.get(0);
                page.updateReport(first, new AstWorkOrderReportPage.ReportEntry(
                        first.getTime(), first.getStation(), first.getGood() + 10,
                        first.getDefect(), first.getScrap(), first.getTeam()));
                w17Echo.setText(AstMessages.getFmt("demo.w17.wo.echo-update",
                        String.valueOf(first.getTime()), Integer.valueOf(page.getSummary().getTotal())));
            }
        });
        final AstButton rmBtn = new AstButton(AstMessages.get("demo.w17.wo.remove"));
        rmBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                java.util.List<AstWorkOrderReportPage.ReportEntry> snap = page.getReports();
                if (snap.isEmpty()) {
                    w17Echo.setText(AstMessages.get("demo.w17.wo.echo-remove-none"));
                    return;
                }
                page.removeReport(snap.get(snap.size() - 1));
                w17Echo.setText(AstMessages.getFmt("demo.w17.wo.echo-remove",
                        Integer.valueOf(page.getEntryCount())));
            }
        });
        final AstButton formBtn = new AstButton(AstMessages.get("demo.w17.wo.form"));
        formBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // null = 保留现值；数值串不做域校验（提交时表单规则统一把关）
                page.setFormValues("CNC-01", teamA, "120", "2", "0");
                w17Echo.setText(AstMessages.get("demo.w17.wo.echo-form"));
            }
        });
        final AstSwitch roSw = new AstSwitch();
        roSw.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                page.setReadOnly(roSw.isSelected());
                w17Echo.setText(AstMessages.get(roSw.isSelected()
                        ? "demo.w17.wo.echo-ro-on" : "demo.w17.wo.echo-ro-off"));
            }
        });
        final AstSwitch submittingSw = new AstSwitch();
        submittingSw.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                page.setSubmitting(submittingSw.isSelected());   // 纯手动开关，需显式退出
                w17Echo.setText(AstMessages.get(submittingSw.isSelected()
                        ? "demo.w17.wo.echo-sub-on" : "demo.w17.wo.echo-sub-off"));
            }
        });
        final AstSwitch asyncSw = new AstSwitch();
        final int[] asyncSeq = {0};
        asyncSw.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (!asyncSw.isSelected()) {
                    page.setOnReport(null);   // 清除异步 → 同步通道恢复生效
                    w17Echo.setText(AstMessages.get("demo.w17.wo.echo-async-off"));
                    return;
                }
                page.setOnReport(new java.util.function.BiConsumer<
                        AstWorkOrderReportPage.ReportEntry, java.util.function.Consumer<Boolean>>() {
                    public void accept(final AstWorkOrderReportPage.ReportEntry entry,
                            final java.util.function.Consumer<Boolean> finish) {
                        final boolean ok = ++asyncSeq[0] % 2 == 1;   // 首单受理落列 / 次单驳回对照
                        w17Echo.setText(AstMessages.getFmt(ok
                                ? "demo.w17.wo.echo-async-accept" : "demo.w17.wo.echo-async-reject",
                                entry.getTime()));
                        javax.swing.Timer t = new javax.swing.Timer(600, new java.awt.event.ActionListener() {
                            public void actionPerformed(java.awt.event.ActionEvent ev) {
                                finish.accept(Boolean.valueOf(ok));   // 收尾可任意线程（内部 marshal 回 EDT）；重复调用忽略
                                w17Echo.setText(AstMessages.getFmt("demo.w17.wo.echo-async-done",
                                        entry.getTime(), Boolean.valueOf(ok)));
                            }
                        });
                        t.setRepeats(false);
                        t.start();
                    }
                });
                w17Echo.setText(AstMessages.get("demo.w17.wo.echo-async-on"));
            }
        });
        // 2026-11-30 用户实测缺陷修复：原 fixed(page, 880, 660) 把页面钉死在 660 高——
        // 页面自然首选高 ~891（报工表单三段），CENTER 段被压到 175，表单下部（合格数量等）
        // 被裁掉半行。改为钉宽不钉高：高度取当时自然首选（数据变化经 setPreferredSize 钉住
        // 是演示意图——防 BoxLayout 拉伸；高度随内容走不再截断）。
        fixed(page, 880, page.getPreferredSize().height);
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
                row(null, echoSum),
                row(AstMessages.get("demo.w17"), updBtn, rmBtn, formBtn,
                        lbl(AstMessages.get("demo.w17.wo.ro")), roSw, w17Echo),
                row(AstMessages.get("demo.w17"), lbl(AstMessages.get("demo.w17.wo.submitting")), submittingSw,
                        lbl(AstMessages.get("demo.w17.wo.async")), asyncSw)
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
        final AstBomExplorerView.BomNode bomRoot = buildDemoBom();   // W17 实景持根引用（程序选中用）
        view.setBom(bomRoot);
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
        // ---- W17-T6 实景：「选中回调」setOnSelect——点击/键盘、程序 select/selectByMaterial、
        //      重灌与展开清选统一覆盖（清选收 null；同节点重选不重发）；「程序选中」select——
        //      登记序定位+祖先链展开+滚动+回调（下方「重灌 BOM」后旧引用池外→no-op 静默，
        //      正好演示守卫口径）；「按值定位」selectByMaterial——DFS 先序首个精确匹配
        //      （区分大小写），重灌后仍可按物料号命中新树
        final JLabel w17Echo = lbl(" ");
        view.setOnSelect(new Consumer<AstBomExplorerView.BomNode>() {
            public void accept(AstBomExplorerView.BomNode n) {
                w17Echo.setText(n == null
                        ? AstMessages.get("demo.w17.bom.echo-cleared")
                        : AstMessages.getFmt("demo.w17.bom.echo-select", n.getMaterial()));
            }
        });
        final AstButton selBtn = new AstButton(AstMessages.get("demo.w17.bom.select"), AstButton.Type.PRIMARY, false);
        selBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                view.select(bomRoot.children().get(0));   // XF-300-A 半成品节点（原引用）
                // 命中即回调（回显经 setOnSelect 通道）；池外未命中选中与回调均不变
            }
        });
        final AstButton matBtn = new AstButton(AstMessages.get("demo.w17.bom.bymat"));
        matBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                view.selectByMaterial("CL-35");   // 齿轮轴原料：物料号中性不翻译
            }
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
                        expandBtn, collapseBtn, customBtn, reloadBtn, bomEcho),
                row(AstMessages.get("demo.w17"), selBtn, matBtn, w17Echo)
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
        // ---- W17-T5 实景：「程序选中/定位」setSelected（树内深度首个批号命中）/selectLot
        //      （命中经 AstTree.scrollToNode 展开祖先链+滚动；未命中均静默 no-op）——选中
        //      后上方 150ms 轮询回显同步更新；「清空」clearTrace——新开通道不走 setTrace(null)
        //      IAE，树回占位、选择随根清空，时间线不受影响（重灌 setTrace 恢复）；「富时间线」
        //      setTimelineItems——AstTimeline.Item 原样装载（类型/时间戳调用方携带，与文案
        //      通道两通道混用互认）；「加载态」setLoading 手动脉冲（主区分栏整体骨架）
        final JLabel w17Echo = lbl(" ");
        final AstButton selBtn = new AstButton(AstMessages.get("demo.w17.trace.sel"), AstButton.Type.PRIMARY, false);
        selBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                view.setSelected("RM-2610-012");   // null/空串 IAE；未命中静默 no-op
                w17Echo.setText(AstMessages.get("demo.w17.trace.echo-sel"));
            }
        });
        final AstButton locateBtn = new AstButton(AstMessages.get("demo.w17.trace.locate"));
        locateBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                view.selectLot("SF-2610-044");   // 展开 SF→FG 祖先链并滚动行可见
                w17Echo.setText(AstMessages.get("demo.w17.trace.echo-locate"));
            }
        });
        final AstButton clearBtn = new AstButton(AstMessages.get("demo.w17.trace.clear"));
        final boolean[] cleared = {false};
        clearBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                cleared[0] = !cleared[0];
                if (cleared[0]) {
                    view.clearTrace();   // 初态未设谱系调用幂等不炸
                    w17Echo.setText(AstMessages.get("demo.w17.trace.echo-clear"));
                } else {
                    view.setTrace(buildDemoTrace());   // 清空后 setTrace 照常重建
                    w17Echo.setText(AstMessages.get("demo.w17.trace.echo-restore"));
                }
                clearBtn.setText(AstMessages.get(cleared[0]
                        ? "demo.w17.trace.restore" : "demo.w17.trace.clear"));
            }
        });
        final AstButton richBtn = new AstButton(AstMessages.get("demo.w17.trace.rich"));
        richBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                view.setTimelineItems(Arrays.asList(
                        new AstTimeline.Item("09-26 09:12", AstMessages.get("demo.w17.trace.t1"), AstTimeline.Type.INFO),
                        new AstTimeline.Item("09-28 14:30", AstMessages.get("demo.w17.trace.t2"), AstTimeline.Type.PRIMARY),
                        new AstTimeline.Item("10-01 08:00", AstMessages.get("demo.w17.trace.t3"), AstTimeline.Type.SUCCESS)));
                w17Echo.setText(AstMessages.get("demo.w17.trace.echo-rich"));
            }
        });
        final AstButton loadStateBtn = new AstButton(AstMessages.get("demo.w17.trace.loading"));
        loadStateBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                pulseLoading(new Runnable() { public void run() { view.setLoading(true); } },
                        new Runnable() { public void run() { view.setLoading(false); } });
                w17Echo.setText(AstMessages.get("demo.w17.trace.echo-loading"));
            }
        });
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
                        lbl(AstMessages.get("demo.trace.echo-label")), traceEcho),
                row(AstMessages.get("demo.w17"), selBtn, locateBtn, clearBtn, richBtn, loadStateBtn, w17Echo)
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
        final Consumer<String> onPage = new Consumer<String>() {
            public void accept(String id) { pageEcho.setText(AstMessages.getFmt("demo.shell.page-echo", id)); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        shell.putClientProperty("demo.a5.pageEcho", onPage);
        shell.addPageChangeListener(onPage);                   // 先挂回调：setNav 自动落首叶即触发一次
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
        // ---- W17-T4 实景：「动态页树」addPage/removePage——setNav 全量装配外的挂载/摘除
        //      （父级按 id 现树定位；id 全树唯一校验，重复/未知 IAE——demo 先自查防炸）；
        //      移除当前显示页退到父级页或首个含内容页；「页头操作区」setPageExtra——页标题
        //      行右侧附加组件（重建后存活，null=清除）
        final JLabel w17Echo = lbl(" ");
        final boolean[] weekly = {false};
        final AstButton addPageBtn = new AstButton(AstMessages.get("demo.w17.shell.add"), AstButton.Type.PRIMARY, false);
        addPageBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (weekly[0]) {
                    w17Echo.setText(AstMessages.get("demo.w17.shell.echo-dup"));
                    return;   // 重复 id IAE 守卫前置自查
                }
                weekly[0] = true;
                shell.addPage("prod", new AstShellPage.NavItem("prod.weekly",
                        AstMessages.get("demo.w17.shell.page-title"), lbl(AstMessages.get("demo.w17.shell.page-content"))));
                w17Echo.setText(AstMessages.get("demo.w17.shell.echo-add"));
            }
        });
        final AstButton rmPageBtn = new AstButton(AstMessages.get("demo.w17.shell.remove"));
        rmPageBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!weekly[0]) {
                    w17Echo.setText(AstMessages.get("demo.w17.shell.echo-remove-none"));
                    return;   // 未知 id IAE 守卫前置自查
                }
                weekly[0] = false;
                shell.removePage("prod.weekly");   // 摘节点及整个子树；当前页保持（非当前页不触发回调）
                w17Echo.setText(AstMessages.get("demo.w17.shell.echo-remove"));
            }
        });
        final AstButton extraBtn = new AstButton(AstMessages.get("demo.w17.shell.extra"));
        final boolean[] extraOn = {false};
        extraBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                extraOn[0] = !extraOn[0];
                shell.setPageExtra("dash.overview", extraOn[0]
                        ? new AstButton(AstMessages.get("demo.w17.shell.extra-btn"))
                        : null);   // null = 清除附加区
                w17Echo.setText(AstMessages.get(extraOn[0]
                        ? "demo.w17.shell.echo-extra" : "demo.w17.shell.echo-extra-clear"));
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
                row(AstMessages.get("demo.common.ops"), collapseBtn, pageEcho),
                row(AstMessages.get("demo.w17"), addPageBtn, rmPageBtn, extraBtn, w17Echo)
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
        // ---- W17-T4 实景：「点击/勾选回调」setOnRecordClick/setOnCheckedChanged——内部
        //      MouseAdapter/ItemListener 转公开，负载为在档 RecordSpec 规范引用（程序
        //      setRecordChecked/setAllChecked 与全选头联动逐行同样触发）；「增量增删」
        //      addRecord/removeRecord——内存模式专用（loader 模式 ISE），removeRecord 按
        //      引用同一性定位、未命中静默 no-op、跨页勾选集同步清出
        final JLabel w17Echo = lbl(" ");
        list.setOnRecordClick(new java.util.function.BiConsumer<AstRecordList.RecordSpec, java.awt.event.MouseEvent>() {
            public void accept(AstRecordList.RecordSpec r, java.awt.event.MouseEvent e) {
                w17Echo.setText(AstMessages.getFmt("demo.w17.record.echo-click", r.getTitle()));
            }
        });
        list.setOnCheckedChanged(new java.util.function.BiConsumer<AstRecordList.RecordSpec, Boolean>() {
            public void accept(AstRecordList.RecordSpec r, Boolean checked) {
                w17Echo.setText(AstMessages.getFmt("demo.w17.record.echo-checked",
                        r.getTitle(), checked));
            }
        });
        final java.util.List<AstRecordList.RecordSpec> added = new ArrayList<AstRecordList.RecordSpec>();
        final int[] recSeq = {1};
        final AstButton addBtn = new AstButton(AstMessages.get("demo.w17.record.add"), AstButton.Type.PRIMARY, false);
        addBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstRecordList.RecordSpec r = new AstRecordList.RecordSpec(
                        AstMessages.getFmt("demo.w17.record.add-title", Integer.valueOf(recSeq[0]++)))
                        .tag(AstMessages.get("demo.w17.record.add-tag"), AstTag.Type.SUCCESS)
                        .description(AstMessages.get("demo.w17.record.add-desc"));
                added.add(r);
                list.addRecord(r);   // 内存模式：total 随视图重算、当前页重渲染
                w17Echo.setText(AstMessages.getFmt("demo.w17.record.echo-add", r.getTitle()));
            }
        });
        final AstButton rmBtn = new AstButton(AstMessages.get("demo.w17.record.remove"));
        rmBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (added.isEmpty()) {
                    w17Echo.setText(AstMessages.get("demo.w17.record.echo-remove-none"));
                    return;
                }
                AstRecordList.RecordSpec r = added.remove(added.size() - 1);
                list.removeRecord(r);   // 引用同一性定位（本景追加的原引用——恒命中）
                w17Echo.setText(AstMessages.getFmt("demo.w17.record.echo-remove", r.getTitle()));
            }
        });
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
                        echo),
                row(AstMessages.get("demo.w17"), addBtn, rmBtn, w17Echo)
        ));
        return p;
    }
    private static JComponent demoChecklistCard() {
        JPanel p = vstack();
        p.add(caption(AstMessages.get("demo.checklistcard.section")));
        final AstChecklistCard card = new AstChecklistCard("CNC-01 班前点检 · 2026-10-10 早班");
        card.setInfo("立式加工中心 VMC-850", "CNC-01", "张三");
        final AstChecklistCard.CheckItem iLubricate = new AstChecklistCard.CheckItem("导轨润滑").cycle("每周");
        final AstChecklistCard.CheckItem iEstop = new AstChecklistCard.CheckItem("急停按钮").standard("按下复位有效").cycle("班前");
        card.setItems(
                new AstChecklistCard.CheckItem("液压油位").standard("两刻度线之间").cycle("班前"),
                new AstChecklistCard.CheckItem("气压").standard("0.5±0.05 MPa").cycle("班前"),
                iLubricate,
                iEstop);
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
        // ---- W17-T3 实景：「判定回调」setOnItemChanged——程序 okItem/abnormalItem 与行内钮
        //      点击同路统一覆盖，同值重判也通知；「回显」loadResults 按项目名恢复点检态
        //      （未在档名跳过；submitted 拒、readOnly 不拒；状态恢复不触发判定回调）；
        //      「只读」setReadOnly——判定/备注/提交全拒，比 submitted 更强（submitted 两态
        //      均拒、setItems 重灌后仍持续）
        final JLabel w17Echo = lbl(" ");
        card.setOnItemChanged(new java.util.function.BiConsumer<AstChecklistCard.CheckItem, Boolean>() {
            public void accept(AstChecklistCard.CheckItem it, Boolean ok) {
                w17Echo.setText(AstMessages.getFmt("demo.w17.checklist.echo-judged",
                        it.getName(), ok));
            }
        });
        final AstButton loadBtn = new AstButton(AstMessages.get("demo.w17.checklist.load"), AstButton.Type.PRIMARY, false);
        loadBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                java.util.Map<String, Boolean> m = new LinkedHashMap<String, Boolean>();
                m.put(iLubricate.getName(), Boolean.TRUE);
                m.put(iEstop.getName(), Boolean.FALSE);   // 急停复查异常——覆盖先前 ok
                boolean ok = card.loadResults(m);
                w17Echo.setText(AstMessages.getFmt("demo.w17.checklist.echo-load", Boolean.valueOf(ok)));
            }
        });
        final AstSwitch ro = new AstSwitch();
        ro.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                card.setReadOnly(ro.isSelected());
                w17Echo.setText(AstMessages.get(ro.isSelected()
                        ? "demo.w17.checklist.echo-ro-on" : "demo.w17.checklist.echo-ro-off"));
            }
        });
        p.add(row(null, fixed(card, 720, 320)));
        p.add(row(AstMessages.get("demo.w17"), loadBtn, lbl(AstMessages.get("demo.w17.checklist.ro")), ro, w17Echo));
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
        // ---- 单刀增量用量更新（W7 批次 B）：updateUsage(刀具, 新累计)——T01 每次推进
        //      15 分钟（防倒退：新值 < 当前累计抛 IAE；统计头/行内寿命条随寿命比重派生）----
        final AstButton pushBtn = new AstButton(AstMessages.get("demo.toollife.push"));
        final JLabel pushEcho = lbl(" ");
        pushBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int next = Math.min(t1.getUsedMinutes() + 15, t1.getLifeMinutes() * 2);   // 域上界钳制（寿命×2）
                view.updateUsage(t1, next);   // 面板外/倒退/超域由组件 IAE 守卫（demo 不触发）
                pushEcho.setText(AstMessages.getFmt("demo.toollife.push-echo",
                        t1.getCode(), Integer.valueOf(next)));
            }
        });
        // ---- W17-T5 实景：「点击回调」setOnToolClicked——整行可点（REPLACED 历史刀行也可
        //      追溯）；「追加」addTool——尾部追加+统计头刷新（身份去重、只读态不拒——预灌口）；
        //      「查刀」findTool——装配序首个命中，未命中 null；「换刀守卫」setReplaceGuard
        //      ——replace 流转前收待流转刀具，false 阻断（readOnly 先拒、守卫仅在可写态被
        //      咨询）；「只读」setReadOnly——composite 域统一模式本域首例（流转/用量拒，
        //      setTools/addTool 预灌不拒）；「加载态」setLoading 手动脉冲（统计头不遮）
        final JLabel w17Echo = lbl(" ");
        view.setOnToolClicked(new java.util.function.BiConsumer<AstToolLifeView.ToolItem, java.awt.event.MouseEvent>() {
            public void accept(AstToolLifeView.ToolItem tool, java.awt.event.MouseEvent e) {
                w17Echo.setText(AstMessages.getFmt("demo.w17.tool.echo-click", tool.getCode()));
            }
        });
        final int[] toolSeq = {5};
        final AstButton addToolBtn = new AstButton(AstMessages.get("demo.w17.tool.add"), AstButton.Type.PRIMARY, false);
        addToolBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstToolLifeView.ToolItem t = new AstToolLifeView.ToolItem(
                        String.format("T%02d", toolSeq[0]++),
                        AstMessages.get("demo.w17.tool.name"), 100, 800).station("CNC-04");
                view.addTool(t);   // 已在面板内的实例静默丢弃（身份去重）——本景恒新实例
                w17Echo.setText(AstMessages.getFmt("demo.w17.tool.echo-add",
                        t.getCode(), Integer.valueOf(view.getToolCount())));
            }
        });
        final AstButton findBtn = new AstButton(AstMessages.get("demo.w17.tool.find"));
        findBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstToolLifeView.ToolItem f = view.findTool("T03");   // null IAE；未命中返回 null
                w17Echo.setText(f == null
                        ? AstMessages.get("demo.w17.tool.echo-find-none")
                        : AstMessages.getFmt("demo.w17.tool.echo-find", f.getCode(), f.getStation()));
            }
        });
        final AstSwitch guardSw = new AstSwitch();
        guardSw.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                // 守卫：T03（铰刀·到期 100%）换刀需审批——false 阻断（状态/统计/回调均不动）
                view.setReplaceGuard(guardSw.isSelected()
                        ? new java.util.function.Predicate<AstToolLifeView.ToolItem>() {
                            public boolean test(AstToolLifeView.ToolItem tool) {
                                boolean allowed = !t3.getCode().equals(tool.getCode());
                                if (!allowed) w17Echo.setText(AstMessages.getFmt(
                                        "demo.w17.tool.echo-guard-block", tool.getCode()));
                                return allowed;
                            }
                        }
                        : null);   // null = 清除不拦截（守卫抛异常按拒处理留痕——demo 不触发）
                w17Echo.setText(AstMessages.get(guardSw.isSelected()
                        ? "demo.w17.tool.echo-guard-on" : "demo.w17.tool.echo-guard-off"));
            }
        });
        final AstSwitch roSw = new AstSwitch();
        roSw.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                view.setReadOnly(roSw.isSelected());
                w17Echo.setText(AstMessages.get(roSw.isSelected()
                        ? "demo.w17.tool.echo-ro-on" : "demo.w17.tool.echo-ro-off"));
            }
        });
        final AstButton loadStateBtn = new AstButton(AstMessages.get("demo.w17.tool.loading"));
        loadStateBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                pulseLoading(new Runnable() { public void run() { view.setLoading(true); } },
                        new Runnable() { public void run() { view.setLoading(false); } });
                w17Echo.setText(AstMessages.get("demo.w17.tool.echo-loading"));
            }
        });
        p.add(row(null, fixed(view, 760, 300)));
        p.add(row(AstMessages.get("demo.common.ops"), pushBtn, pushEcho));
        p.add(row(AstMessages.get("demo.w17"), addToolBtn, findBtn,
                lbl(AstMessages.get("demo.w17.tool.guard")), guardSw,
                lbl(AstMessages.get("demo.w17.tool.ro")), roSw, loadStateBtn, w17Echo));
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
        // ---- 追加工单（W7 批次 B）：addOrder(工单)——首点补上 L2 中班空槽（版位可视化），
        //      再点同槽位竖排堆叠（冲突布局与 setOrders 装配一致）；新产线会即时派生新行 ----
        final AstButton addBtn = new AstButton(AstMessages.get("demo.scheduleboard.add-btn"));
        final JLabel addEcho = lbl(" ");
        final int[] seq = {6};
        addBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                board.addOrder(new AstScheduleBoard.WorkOrder(
                        String.format("WO-2601-%03d", seq[0]++), "L2 二号线", "中班", 260)
                        .product("端盖法兰"));
                addEcho.setText(AstMessages.getFmt("demo.scheduleboard.add-echo",
                        Integer.valueOf(board.getOrderCount())));
            }
        });
        // ---- W17-T2 实景：「移除」removeOrder 按单号命中即移（行区全量重建+统计头刷新；
        //      被移的恰是选中单时清选中）——自高向低找现存单号，板空后未命中 no-op 静默
        //      （计数/选中/渲染均不动）；「加载态」setLoading 手动脉冲 0.9s——LIST 型骨架
        //      只遮行区、统计头在卡外不被遮（遮卡不遮头）
        final JLabel w17Echo = lbl(" ");
        final AstButton removeBtn = new AstButton(AstMessages.get("demo.w17.sb.remove"), AstButton.Type.PRIMARY, false);
        removeBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                for (int n = 99; n >= 1; n--) {
                    String no = String.format("WO-2601-%03d", n);
                    if (board.findOrder(no) != null) {   // 未命中返回 null（W11 读口）
                        board.removeOrder(no);
                        w17Echo.setText(AstMessages.getFmt("demo.w17.sb.echo-remove",
                                no, Integer.valueOf(board.getOrderCount())));
                        return;
                    }
                }
                w17Echo.setText(AstMessages.get("demo.w17.sb.echo-empty"));   // 全空：未命中 no-op
            }
        });
        final AstButton loadStateBtn = new AstButton(AstMessages.get("demo.w17.sb.loading"));
        loadStateBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                pulseLoading(new Runnable() { public void run() { board.setLoading(true); } },
                        new Runnable() { public void run() { board.setLoading(false); } });
                w17Echo.setText(AstMessages.get("demo.w17.sb.echo-loading"));
            }
        });
        p.add(row(null, fixed(board, 880, 360)));
        p.add(row(AstMessages.get("demo.common.ops"), addBtn, addEcho));
        p.add(row(AstMessages.get("demo.w17"), removeBtn, loadStateBtn, w17Echo));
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
        // ---- W17-T3 实景：「判定回调」setOnItemJudged（judge 落点：程序 pass/fail 与行内钮
        //      同路；setResults 整态恢复不触发）；「整态灌入」setResults——判定态+让步+提交锁
        //      三面一次落位（让步需有 FAIL、提交需全判——违者 IAE 整卡不动）；「撤销提交锁」
        //      reopen——只撤锁不改数据（判定/让步保留，复检改判后再提交）；「只读」
        //      setReadOnly——比 submitted 更强（reopen 不撤只读）；「改题」setTitle——补转发
        //      ui/AstCard 运行时改题口
        final JLabel w17Echo = lbl(" ");
        card.setOnItemJudged(new java.util.function.BiConsumer<AstIqcCard.IqcItem, AstIqcCard.ItemResult>() {
            public void accept(AstIqcCard.IqcItem it, AstIqcCard.ItemResult r) {
                w17Echo.setText(AstMessages.getFmt("demo.w17.iqc.echo-judged", it.getName(), r.name()));
            }
        });
        final AstButton fillBtn = new AstButton(AstMessages.get("demo.w17.iqc.fill"), AstButton.Type.PRIMARY, false);
        fillBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                // 整态恢复：PASS/FAIL/UNTESTED + 让步开（有 FAIL 合法）+ 未提交——覆盖提交锁
                card.setResults(new AstIqcCard.ItemResult[]{
                        AstIqcCard.ItemResult.PASS, AstIqcCard.ItemResult.FAIL,
                        AstIqcCard.ItemResult.UNTESTED}, true, false);
                w17Echo.setText(AstMessages.get("demo.w17.iqc.echo-fill"));
            }
        });
        final AstButton reopenBtn = new AstButton(AstMessages.get("demo.w17.iqc.reopen"));
        reopenBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                boolean changed = card.reopen();   // 未提交态 no-op 返回 false
                w17Echo.setText(AstMessages.getFmt("demo.w17.iqc.echo-reopen", Boolean.valueOf(changed)));
            }
        });
        final AstButton titleBtn = new AstButton(AstMessages.get("demo.w17.iqc.title"));
        final int[] titleSeq = {0};
        titleBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                titleSeq[0]++;
                card.setTitle(AstMessages.getFmt("demo.iqc.title") + " #" + titleSeq[0]);   // null 归一空串
                w17Echo.setText(AstMessages.getFmt("demo.w17.iqc.echo-title", Integer.valueOf(titleSeq[0])));
            }
        });
        final AstSwitch ro = new AstSwitch();
        ro.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                card.setReadOnly(ro.isSelected());
                w17Echo.setText(AstMessages.get(ro.isSelected()
                        ? "demo.w17.iqc.echo-ro-on" : "demo.w17.iqc.echo-ro-off"));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.iqc.section"),
                row(null, lblWrap(AstMessages.get("demo.iqc.hint"))),
                row(null, fixed(card, 560, 360)),
                row(AstMessages.get("demo.w17"), fillBtn, reopenBtn, titleBtn,
                        lbl(AstMessages.get("demo.w17.iqc.ro")), ro, w17Echo)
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
        // ---- 追加交接记录（W7 批次 B）：addEntry(记录)——入列后交接区滚动到底（新记录
        //      即时可见）；程序灌入不触发 onConfirmed（确认流转回调专属）----
        final AstButton addBtn = new AstButton(AstMessages.get("demo.handover.add-btn"));
        final JLabel addEcho = lbl(" ");
        final int[] seq = {1};
        addBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                log.addEntry(new AstHandoverLog.HandoverEntry(AstMessages.get("demo.handover.shift-3"))
                        .toShift(AstMessages.get("demo.handover.shift-1"))
                        .from(AstMessages.get("demo.approval.actor-3"))
                        .to(AstMessages.get("demo.approval.actor-1"))
                        .time("22:0" + Math.min(seq[0]++, 9))
                        .note(AstMessages.get("demo.handover.n1")));
                addEcho.setText(AstMessages.getFmt("demo.handover.add-echo",
                        Integer.valueOf(log.getEntryCount())));
            }
        });
        // ---- W17-T6 实景：「班次当前用户」setCurrentUser——卡头标签即时反映 + 此后新入列
        //      记录 from==null 时缺省填当前用户（显式 from(...) 优先不覆盖；既有记录不追溯
        //      改写——上方「追加交接」恒显式 from，对照观察）；「待办增量」addTodo——setTodos
        //      全量替换外（同实例重复 IAE 校验先行；程序灌入不触发 onTodoCompleted）
        final JLabel w17Echo = lbl(" ");
        final AstButton userBtn = new AstButton(AstMessages.get("demo.w17.handover.user"), AstButton.Type.PRIMARY, false);
        userBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                log.setCurrentUser(AstMessages.get("demo.approval.actor-3"));   // null/空白 = 清除
                log.addEntry(new AstHandoverLog.HandoverEntry(AstMessages.get("demo.handover.shift-3"))
                        .toShift(AstMessages.get("demo.handover.shift-1"))
                        .to(AstMessages.get("demo.approval.actor-1"))   // 不带 from——缺省源=当前用户
                        .time("22:30").note(AstMessages.get("demo.w17.handover.n-user")));
                w17Echo.setText(AstMessages.getFmt("demo.w17.handover.echo-user",
                        log.getCurrentUser(), Integer.valueOf(log.getEntryCount())));
            }
        });
        final int[] todoSeq = {1};
        final AstButton todoBtn = new AstButton(AstMessages.get("demo.w17.handover.todo"));
        todoBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                log.addTodo(new AstHandoverLog.TodoItem(AstMessages.getFmt(
                        "demo.w17.handover.todo-item", Integer.valueOf(todoSeq[0]++))).carried(1));
                w17Echo.setText(AstMessages.getFmt("demo.w17.handover.echo-todo",
                        Integer.valueOf(log.getTodoCount())));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.handover.section"),
                row(null, lblWrap(AstMessages.get("demo.handover.hint"))),
                row(null, fixed(log, 640, 380)),
                row(AstMessages.get("demo.common.ops"), addBtn, addEcho),
                row(AstMessages.get("demo.w17"), userBtn, todoBtn, w17Echo)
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
        // ---- 追加呼叫（W7 批次 B）：addCall(呼叫)——入列+统计头刷新；程序灌入不触发
        //      onCallChanged（对照上方行内流转的 toast——本按钮点多少次都不弹）----
        final AstButton addBtn = new AstButton(AstMessages.get("demo.andon.add-btn"));
        final int[] seq = {1};
        addBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                board.addCall(new AstAndonBoard.AndonCall(
                        AstAndonBoard.CallType.MATERIAL, "T7").line("L1")
                        .reporter(AstMessages.get("demo.approval.actor-2"))
                        .time("14:4" + Math.min(seq[0]++, 9)));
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
                        } })),
                row(AstMessages.get("demo.common.ops"), addBtn,
                        lbl(AstMessages.get("demo.andon.add-hint")))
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
        // ---- W17-T3 实景：「追加记录」addRecord——时间线尾部追加并立即同步渲染（null IAE
        //      与全量口同口径）；「预填意见」setComment——getComment 读口对称面，与用户键入
        //      同路（后续同意/驳回按当前输入框值回调）
        final JLabel w17Echo = lbl(" ");
        final int[] recSeq = {1};
        final AstButton addRecBtn = new AstButton(AstMessages.get("demo.w17.approval.add"), AstButton.Type.PRIMARY, false);
        addRecBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int n = recSeq[0]++;
                view.addRecord(new AstApprovalView.ApprovalRecord(AstMessages.get("demo.approval.actor-2"))
                        .action(n % 2 == 0 ? AstApprovalView.Action.SUBMITTED : AstApprovalView.Action.TRANSFERRED)
                        .time(String.format("10-06 14:%02d", Math.min(n * 5, 59))));
                w17Echo.setText(AstMessages.getFmt("demo.w17.approval.echo-add",
                        Integer.valueOf(view.getRecordCount())));
            }
        });
        final AstButton draftBtn = new AstButton(AstMessages.get("demo.w17.approval.draft"));
        draftBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                view.setComment(AstMessages.get("demo.w17.approval.draft-text"));   // null 归一空串
                w17Echo.setText(AstMessages.get("demo.w17.approval.echo-draft"));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.approval.section"),
                row(null, lblWrap(AstMessages.get("demo.approval.hint"))),
                row(null, fixed(view, 460, 420)),
                row(AstMessages.get("demo.w17"), addRecBtn, draftBtn, w17Echo)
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
        // ---- W17-T3 实景：「编辑钮开关」setEditable(false) 隐藏卡头编辑钮（挡的是 UI 入口
        //      钮，setEditing 程序状态通道仍可进编辑——语义分工写死）；「保存拦截」
        //      setOnBeforeSave——表单结构校验通过后、值落 items 前触发，返回 false 阻止
        //      （值不落、保持编辑态、SaveListener 不发）；demo 守卫=「位置」清空即拒
        final String lblLoc = AstMessages.get("demo.desc-card.f-loc");
        final JLabel w17Echo = lbl(" ");
        final java.util.function.Predicate<Map<String, String>> guardPredicate =
                new java.util.function.Predicate<Map<String, String>>() {
                    public boolean test(Map<String, String> candidate) {
                        String loc = candidate.get(lblLoc);
                        if (loc == null || loc.trim().isEmpty()) {
                            w17Echo.setText(AstMessages.get("demo.w17.desccard.echo-blocked"));
                            return false;   // fail-closed：拒绝归业务自呈现（拒绝提示入回显）
                        }
                        return true;
                    }
                };
        card.setOnBeforeSave(guardPredicate);
        final AstSwitch btnSw = new AstSwitch();
        btnSw.setSelected(true);
        btnSw.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                card.setEditable(btnSw.isSelected());
                w17Echo.setText(AstMessages.get(btnSw.isSelected()
                        ? "demo.w17.desccard.echo-btn-on" : "demo.w17.desccard.echo-btn-off"));
            }
        });
        final AstSwitch guardSw = new AstSwitch();
        guardSw.setSelected(true);
        guardSw.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                card.setOnBeforeSave(guardSw.isSelected() ? guardPredicate : null);   // null = 清除直通
                w17Echo.setText(AstMessages.get(guardSw.isSelected()
                        ? "demo.w17.desccard.echo-guard-on" : "demo.w17.desccard.echo-guard-off"));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.desc-card.section"),
                row(null, lblWrap(AstMessages.get("demo.desc-card.hint"))),
                row(null, fixed(card, 460, 300)),
                row(AstMessages.get("demo.w17"),
                        lbl(AstMessages.get("demo.w17.desccard.btn")), btnSw,
                        lbl(AstMessages.get("demo.w17.desccard.guard")), guardSw, w17Echo)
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

        // ---- W17-T4 实景：「页签回调」setOnTabChanged（AstTabs 三入口单点收口 (old,new)；
        //      setTabs 装配初选为基线不触发）；「折叠回调」setOnCollapsedChanged（程序
        //      setCollapsed 与折叠钮点击同路，仅实际翻转触发）；「改题」setTitle——补转发
        //      ui/AstCard 运行时改题口（构造期空白题 IAE、运行时允许 null/空串）
        final JLabel w17Echo = lbl(" ");
        tabbed.setOnTabChanged(new java.util.function.BiConsumer<Integer, Integer>() {
            public void accept(Integer oldIdx, Integer newIdx) {
                w17Echo.setText(AstMessages.getFmt("demo.w17.section.echo-tab", oldIdx, newIdx));
            }
        });
        stats.setOnCollapsedChanged(new Consumer<Boolean>() {
            public void accept(Boolean collapsed) {
                w17Echo.setText(AstMessages.getFmt("demo.w17.section.echo-collapse", collapsed));
            }
        });
        final AstButton titleBtn = new AstButton(AstMessages.get("demo.w17.section.title"));
        titleBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                tabbed.setTitle(AstMessages.get("demo.w17.section.new-title"));   // null 归一空串
                w17Echo.setText(AstMessages.getFmt("demo.w17.section.echo-title", tabbed.getTitle()));
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.section-card.section"),
                row(null, lblWrap(AstMessages.get("demo.section-card.hint"))),
                row(null, fixed(stats, 360, 220),
                        fixed(tabbed, 360, 220),
                        trigger(AstMessages.get("demo.section-card.toggle-loading"), new Runnable() { public void run() {
                            tabbed.setLoading(!tabbed.isLoading());
                        } })),
                row(AstMessages.get("demo.w17"), titleBtn, w17Echo)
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
}
