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
import org.swelement.ui.AstPageHeader;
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
 * Showcase「demo.category.nav」分类页（agent-ready P2 Task 3 自 ComponentShowcase 拆出）。
 * register() = 原 buildRegistry 内本分类 reg() 调用块原样搬移（注册顺序不变）；
 * 示例工厂方法逐行搬移，面板构造逻辑零改动。
 */
public final class NavPages {
    private NavPages() { }

    /** 注册本分类全部示例条目（顺序 = 原 buildRegistry 内注册顺序）。 */
    public static void register() {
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
        // 页头（2026-12-05）：el-page-header 同款——返回区回调 + 内容标题 + extra 右侧操作槽
        reg(CAT_NAV, "AstPageHeader", AstMessages.get("demo.component.page-header"), AstMessages.get("demo.keywords.page-header"),
                new Supplier<JComponent>() { public JComponent get() { return demoPageHeader(); } });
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
    }

    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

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

        // ---- 运行时条目变更（W10 批次 D）：setItemEnabled 等值替换启停（禁用项可见、
        //      静音灰、点击/Enter 不触发）/ removeItem 摘条目（正显示时弹层经 relayout
        //      按原锚点重装配，不重播入场动画）/ clear 清空（空菜单 show 本就 IAE——
        //      此处右键触发按 getItemCount 守卫）。条目序不含分隔线，与 getItemCount 同口径。
        final AstContextMenu w10Menu = new AstContextMenu();
        final JLabel w10MenuEcho = lbl(AstMessages.getFmt("demo.contextmenu.w10-echo", 4, "—"));
        fillW10Menu(w10Menu, w10MenuEcho);
        final JPanel w10Host = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        w10Host.setPreferredSize(new java.awt.Dimension(420, 56));
        w10Host.setMaximumSize(new java.awt.Dimension(420, 56));
        w10Host.setBorder(javax.swing.BorderFactory.createDashedBorder(
                ThemeManager.getCurrent().getBorderBase()));
        w10Host.add(lbl(AstMessages.get("demo.contextmenu.w10-host")));
        w10Host.addMouseListener(new java.awt.event.MouseAdapter() {
            private void maybeShow(java.awt.event.MouseEvent e) {
                if (!e.isPopupTrigger() || w10Menu.isShowing()) return;
                if (w10Menu.getItemCount() == 0) {   // 空菜单 show 抛 IAE——demo 侧守卫（库口径不变）
                    w10MenuEcho.setText(AstMessages.getFmt("demo.contextmenu.w10-echo", 0,
                            AstMessages.get("demo.contextmenu.w10-cleared")));
                    return;
                }
                w10Menu.show(w10Host, e.getX(), e.getY());
            }
            @Override public void mousePressed(java.awt.event.MouseEvent e) { maybeShow(e); }
            @Override public void mouseReleased(java.awt.event.MouseEvent e) { maybeShow(e); }
        });
        final boolean[] exportOn = {true};
        AstButton w10ToggleExport = new AstButton(AstMessages.get("demo.contextmenu.w10-disable"), AstButton.Type.PRIMARY, false);
        w10ToggleExport.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                exportOn[0] = !exportOn[0];
                w10ToggleExport.setText(AstMessages.get(exportOn[0]
                        ? "demo.contextmenu.w10-disable" : "demo.contextmenu.w10-enable"));
                w10Menu.setItemEnabled(1, exportOn[0]);   // 条目序不含分隔线：「导出」= 第 2 项
                w10MenuEcho.setText(AstMessages.getFmt("demo.contextmenu.w10-echo", w10Menu.getItemCount(),
                        AstMessages.get(exportOn[0] ? "demo.contextmenu.w10-enabled" : "demo.contextmenu.w10-disabled")));
            }
        });
        AstButton w10RemoveLast = new AstButton(AstMessages.get("demo.contextmenu.w10-remove"), AstButton.Type.DEFAULT, false);
        w10RemoveLast.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (w10Menu.getItemCount() == 0) return;
                w10Menu.removeItem(w10Menu.getItemCount() - 1);
                w10MenuEcho.setText(AstMessages.getFmt("demo.contextmenu.w10-echo", w10Menu.getItemCount(),
                        AstMessages.get("demo.contextmenu.w10-removed")));
            }
        });
        AstButton w10ClearMenu = new AstButton(AstMessages.get("demo.contextmenu.w10-clear"), AstButton.Type.DEFAULT, false);
        w10ClearMenu.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w10Menu.clear();
                w10MenuEcho.setText(AstMessages.getFmt("demo.contextmenu.w10-echo", w10Menu.getItemCount(),
                        AstMessages.get("demo.contextmenu.w10-cleared")));
            }
        });
        AstButton w10RebuildMenu = new AstButton(AstMessages.get("demo.contextmenu.w10-rebuild"), AstButton.Type.DEFAULT, false);
        w10RebuildMenu.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w10Menu.clear();                    // 幂等清场防重复追加分隔线
                fillW10Menu(w10Menu, w10MenuEcho);  // clear 后再 addItem 即可照常 show（常驻装配）
                w10MenuEcho.setText(AstMessages.getFmt("demo.contextmenu.w10-echo", w10Menu.getItemCount(),
                        AstMessages.get("demo.contextmenu.w10-rebuilt")));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.contextmenu.w10-tip"),
                row(null, w10Host, w10ToggleExport, w10RemoveLast, w10ClearMenu, w10RebuildMenu, w10MenuEcho)
        ));
        return p;
    }
    /** W10 条目变更景菜单装配：复制 / 导出 / 查看 + 分隔线 + 危险项报废（点击回显动作名）。 */
    private static void fillW10Menu(final AstContextMenu menu, final JLabel echo) {
        menu.addItem(AstMessages.get("demo.contextmenu.copy-row"), new Runnable() {
            public void run() { echo.setText(AstMessages.get("demo.contextmenu.copied-action")); }
        });
        menu.addItem(AstMessages.get("demo.contextmenu.export-csv"), new Runnable() {
            public void run() { echo.setText(AstMessages.get("demo.contextmenu.export-csv")); }
        });
        menu.addItem(AstMessages.get("demo.contextmenu.view-route"), new Runnable() {
            public void run() { echo.setText(AstMessages.get("demo.contextmenu.view-route")); }
        });
        menu.addDivider();
        menu.addItemDanger(AstMessages.get("demo.contextmenu.scrap"), new Runnable() {
            public void run() { echo.setText(AstMessages.get("demo.contextmenu.scrap")); }
        });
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

        // ---- W14-T2 实景：切步通知 (old,new) / 跳步（不过校验器）/ 重置。
        //      addStepChangeListener 挂 showStep 单点——next/previous/按钮/setCurrentStep/reset
        //      全走此路（校验阻止与同值不触发）；setCurrentStep 拒绝态也跳步成功（javadoc 写死）
        //      并收起错误行；reset 回步 0（通知 (last,0)）+ 收起错误行 + 按钮态还原 ----
        final AstWizard w14w = new AstWizard();
        JPanel w14BodyA = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        w14BodyA.setOpaque(false);
        w14BodyA.add(lbl(AstMessages.get("demo.wizard.w14-body-a")));
        JPanel w14BodyB = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        w14BodyB.setOpaque(false);
        w14BodyB.add(lbl(AstMessages.get("demo.wizard.w14-body-b")));
        w14w.addStep(AstMessages.get("demo.wizard.w14-step-a"), w14BodyA);
        w14w.addStep(AstMessages.get("demo.wizard.w14-step-b"), w14BodyB);
        final JLabel wizStepEcho = lbl(AstMessages.get("demo.wizard.w14-echo-init"));
        final java.util.function.BiConsumer<Integer, Integer> onWizStep = new java.util.function.BiConsumer<Integer, Integer>() {
            public void accept(Integer oldIdx, Integer newIdx) {
                wizStepEcho.setText(AstMessages.getFmt("demo.wizard.w14-echo", oldIdx, newIdx));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        w14w.putClientProperty("demo.a5.wizardStep", onWizStep);
        w14w.addStepChangeListener(onWizStep);
        AstButton w14Jump = new AstButton(AstMessages.get("demo.wizard.w14-jump"));
        w14Jump.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14w.setCurrentStep(1);   // 跳步：不过 validator（本例无校验器——拒绝态同样可跳）
            }
        });
        AstButton w14Reset = new AstButton(AstMessages.get("demo.wizard.w14-reset"));
        w14Reset.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14w.reset();   // 回步 0：经 showStep 单点 → 通知 (last, 0)
            }
        });
        p.add(section(AstMessages.get("demo.wizard.w14-section"),
                row(null, fixed(w14w, 520, 170)),
                ShowcaseSections.interactionArea(AstMessages.get("demo.wizard.w14-tip"),
                        row(null, w14Jump, w14Reset, wizStepEcho))));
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

        // ---- W14-T4 实景：编程滚动。scrollTo(索引)（bind 后直落视口坐标+激活该锚点）；
        //      scrollToAnchor(组件) 反向定位目标段（未知目标 no-op 不抛）----
        AstButton w14Scroll = new AstButton(AstMessages.get("demo.anchor.w14-scroll"));
        w14Scroll.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                anchor.scrollTo(2);   // 直落第 3 段（视口 y 钳制到底部）+ 底部锚点激活
            }
        });
        AstButton w14Back = new AstButton(AstMessages.get("demo.anchor.w14-back"));
        w14Back.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                anchor.scrollToAnchor(secs[0]);   // 反向定位回第 1 段 + 顶部锚点激活
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.anchor.w14-tip"),
                row(null, w14Scroll, w14Back, lbl(AstMessages.get("demo.anchor.hint")))));
        return p;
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

        // 收起窄条（2026-12-05，Ant inlineCollapsed 逻辑）：hover 父项右弹 flyout、
        // 叶子 tooltip、选中传导父项高亮——左侧示例栏的交互开关见工具条折叠按钮
        AstMenu c = new AstMenu();
        c.setMode(AstMenu.Mode.VERTICAL);
        c.addMenuItem(AstMessages.get("demo.menu.v-home"), AstIcon.Type.COLLECTION, null);
        c.addSubMenu(AstMessages.get("demo.menu.v-components"), AstIcon.Type.SETTING,
                new String[]{AstMessages.get("demo.menu.v-basic"), AstMessages.get("demo.menu.v-input"), AstMessages.get("demo.menu.v-feedback")},
                new Runnable[]{null, null, null});
        c.addMenuItem(AstMessages.get("demo.menu.v-settings"), AstIcon.Type.STAR, null);
        c.setActive(1, 0);   // 选中传导：父项行 activeFill 高亮
        c.setCollapsed(true);
        p.add(section(AstMessages.get("demo.menu.collapse-section"),
                row(null, fixed(c, 64, 3 * 40))
        ));

        // ---- 展示矩阵 rollout 批 2：明暗对照
        //     （AstMenu 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstMenu", new Supplier<JComponent>() {
            public JComponent get() { return menuCompareUnit(); }
        }));

        // ---- W14-T4 实景：动态增删 + 项级禁用。removeMenuItem 通道键缓存重建+已展开子菜单
        //      全收+active 映射前移；setItemEnabled(false) 后该项鼠标点击不可触发（isItemEnabled
        //      回读）；clearMenuItems 清空+active 清除+AccessibleName 清名 ----
        final AstMenu w14m = new AstMenu();
        w14m.addMenuItem(AstMessages.get("demo.menu.w14-m1"), null);
        w14m.addMenuItem(AstMessages.get("demo.menu.w14-m2"), null);
        w14m.addMenuItem(AstMessages.get("demo.menu.w14-m3"), null);
        w14m.setActive(0);
        final int[] w14Count = {3};   // demo 侧行数镜像（AstMenu 无条数查询）
        final JLabel menuEditEcho = lbl(AstMessages.getFmt("demo.menu.w14-echo", 3));
        AstButton w14Remove = new AstButton(AstMessages.get("demo.menu.w14-remove"));
        w14Remove.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (w14Count[0] == 0) return;
                w14m.removeMenuItem(0);   // 删首项：其余项索引前移、active 同步映射
                w14Count[0]--;
                menuEditEcho.setText(AstMessages.getFmt("demo.menu.w14-echo", w14Count[0]));
            }
        });
        AstButton w14Toggle = new AstButton(AstMessages.get("demo.menu.w14-toggle"));
        w14Toggle.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (w14Count[0] < 2) return;   // 至少两项才演示项级禁用
                boolean now = !w14m.isItemEnabled(1);
                w14m.setItemEnabled(1, now);   // 禁用行点击不触发（触发路径仅 mousePressed 已门控）
                menuEditEcho.setText(AstMessages.get(now
                        ? "demo.menu.w14-disabled" : "demo.menu.w14-enabled"));
            }
        });
        AstButton w14Clear = new AstButton(AstMessages.get("demo.menu.w14-clear"));
        w14Clear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14m.clearMenuItems();
                w14Count[0] = 0;
                menuEditEcho.setText(AstMessages.get("demo.menu.w14-cleared"));
            }
        });
        p.add(section(AstMessages.get("demo.menu.w14-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.menu.w14-tip"),
                        row(null, fixed(w14m, 220, 110), w14Remove, w14Toggle, w14Clear, menuEditEcho))));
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
        // ---- tab 点击回调（W6 批次 B）：addTabClickListener——mouseReleased 左键无拖拽且
        //      命中表头标签时回调页序，含重复点当前页（@tab-click 口径）；×/禁用不派发 ----
        final JLabel tabClickEcho = lbl(AstMessages.get("demo.tabs.click-echo-init"));
        final java.util.function.Consumer<Integer> onTabClick = new java.util.function.Consumer<Integer>() {
            public void accept(Integer tab) {
                tabClickEcho.setText(AstMessages.getFmt("demo.tabs.click-echo", tab));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        h.putClientProperty("demo.a5.tabsClick", onTabClick);
        h.addTabClickListener(onTabClick);
        p.add(section(AstMessages.get("demo.tabs.h-section"),
                row(null, fixed(h, 480, 160)),
                ShowcaseSections.interactionArea(AstMessages.get("demo.tabs.click-echo-init"), tabClickEcho)
        ));
        AstTabs v = new AstTabs();
        v.setMode(AstTabs.MODE_VERTICAL);
        v.setSidebarWidth(160);
        v.addTab(AstMessages.get("demo.tabs.overview"), lbl(AstMessages.get("demo.tabs.overview-body")));
        v.addTab(AstMessages.get("demo.tabs.order"), lbl(AstMessages.get("demo.tabs.order-body")));
        p.add(section(AstMessages.get("demo.tabs.v-section"),
                row(null, fixed(v, 420, 140))
        ));

        // ---- 图标标签页（功能ⓧ4，2026-11-07）：setTabIcon 在标题前置位绘图标，命中宽自动计入 ----
        AstTabs it = new AstTabs();
        it.addTab(AstMessages.get("demo.tabs.user"), lbl(AstMessages.get("demo.tabs.user-body")));
        it.addTab(AstMessages.get("demo.tabs.role"), lbl(AstMessages.get("demo.tabs.role-body")));
        it.addTab(AstMessages.get("demo.tabs.log"), lbl(AstMessages.get("demo.tabs.log-body")));
        it.setTabIcon(0, AstIcon.Type.USER);
        it.setTabIcon(1, AstIcon.Type.SETTING);
        it.setTabIcon(2, AstIcon.Type.FILE);
        p.add(section(AstMessages.get("demo.tabs.icon-section"),
                row(null, fixed(it, 500, 160))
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

        // ---- W14-T4 实景：标题 setter + 离开前拦截。setTabTitle 运行时改写（指示条宽/命中
        //      几何随新文字重排）；setBeforeLeaveListener 返回 false 否决切页——编程
        //      setSelectedIndex / 键盘方向键 / 点击表头三入口统一拦截；× 关闭是独立通路不受拦
        //      （行为声明见 CHANGELOG）----
        final AstTabs w14t = new AstTabs();
        w14t.addTab(AstMessages.get("demo.tabs.w14-t1"), lbl(AstMessages.get("demo.tabs.w14-b1")));
        w14t.addTab(AstMessages.get("demo.tabs.w14-t2"), lbl(AstMessages.get("demo.tabs.w14-b2")));
        w14t.addTab(AstMessages.get("demo.tabs.w14-t3"), lbl(AstMessages.get("demo.tabs.w14-b3")));
        AstButton w14Rename = new AstButton(AstMessages.get("demo.tabs.w14-rename"));
        w14Rename.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14t.setTabTitle(2, AstMessages.get("demo.tabs.w14-new-title"));   // 指示条宽重排
            }
        });
        final JLabel tabsLeaveEcho = lbl(AstMessages.get("demo.tabs.w14-echo-init"));
        w14t.setBeforeLeaveListener(new java.util.function.Predicate<Integer>() {
            public boolean test(Integer target) {
                boolean allow = target < 2;   // 第 3 页（索引 2）一律否决——三入口均被拦
                tabsLeaveEcho.setText(AstMessages.getFmt(allow
                        ? "demo.tabs.w14-allow" : "demo.tabs.w14-veto", target));
                return allow;
            }
        });
        p.add(section(AstMessages.get("demo.tabs.w14-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.tabs.w14-tip"),
                        row(null, fixed(w14t, 420, 150), w14Rename, tabsLeaveEcho))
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
        final java.util.function.Consumer<Integer> onItemClick = new java.util.function.Consumer<Integer>() {
            public void accept(Integer idx) { echo.setText(AstMessages.getFmt("demo.breadcrumb.echo", idx)); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        bc.putClientProperty("demo.a5.breadcrumbEcho", onItemClick);
        bc.addItemClickListener(onItemClick);
        p.add(section(AstMessages.get("demo.breadcrumb.section"),
                row(null, bc, echo)
        ));

        // ---- 展示矩阵 rollout 批 2：themeCompare——组件 idle 项对比度断言原硬编码 Color.WHITE
        //      对照面（暗色捕获必炸），已由 8b5d1ae 修复为 theme().getFillBlank()（暗色探针实证），
        //      豁免解除：8b5d1ae 前的原始说明见 rollout 批 2 报告 ----
        // ---- 项前置图标（功能ⓧ4，2026-11-07）：setItemIcon 在项文字前置位绘图标，项宽自动计入 ----
        AstBreadcrumb ibc = new AstBreadcrumb(new ArrayList<String>(Arrays.asList(
                AstMessages.get("demo.breadcrumb.home"), AstMessages.get("demo.menu.v-components"), "AstBreadcrumb")));
        ibc.setItemIcon(0, AstIcon.Type.ROBOT);
        ibc.setItemIcon(1, AstIcon.Type.SPARKLES);
        p.add(section(AstMessages.get("demo.breadcrumb.icon-section"),
                row(null, ibc)
        ));

        p.add(ShowcaseSections.themeCompare("AstBreadcrumb", new Supplier<JComponent>() {
            public JComponent get() {
                return new AstBreadcrumb(new ArrayList<String>(Arrays.asList(
                        AstMessages.get("demo.breadcrumb.home"), AstMessages.get("demo.menu.v-components"), "AstBreadcrumb")));
            }
        }));
        return p;
    }
    /** 页头（2026-12-05）：返回区点击回调回显 + 内容标题 + extra 右侧操作槽 + 显式标题变体 + 主题对比。 */
    private static JComponent demoPageHeader() {
        JPanel p = vstack();
        final JLabel echo = lbl(AstMessages.get("demo.pageheader.echo-init"));
        AstPageHeader ph = new AstPageHeader(AstMessages.get("demo.pageheader.content"));
        final Runnable onBack = new Runnable() {
            public void run() { echo.setText(AstMessages.get("demo.pageheader.echo-back")); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        ph.putClientProperty("demo.a5.pageheaderBack", onBack);
        ph.addBackListener(onBack);
        // extra 槽：右侧操作区（刷新按钮回显——证明 extra 已挂接且可交互）
        AstButton refresh = new AstButton(AstMessages.get("demo.pageheader.extra-refresh"),
                AstButton.Type.DEFAULT, true);
        refresh.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                echo.setText(AstMessages.get("demo.pageheader.echo-refresh"));
            }
        });
        ph.setExtra(refresh);
        p.add(section(AstMessages.get("demo.pageheader.section"), ph, echo));

        // 显式标题变体：setTitle 后不随 locale（无内容标题——纯返回条）
        AstPageHeader ph2 = new AstPageHeader("");
        ph2.setTitle(AstMessages.get("demo.pageheader.title-explicit"));
        p.add(section(AstMessages.get("demo.pageheader.title-section"), ph2));

        p.add(ShowcaseSections.themeCompare("AstPageHeader", new Supplier<JComponent>() {
            public JComponent get() {
                return new AstPageHeader(AstMessages.get("demo.pageheader.content"));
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

        // ---- W14-T3 实景：每页条数变化事件。setPageSize 每次调用（含同值）**重置回第 1 页**
        //      并派发 size-change（行为变化——CHANGELOG 声明）；页码监听不因重置触发（单一
        //      size 通知）；removePageSizeChangeListener 注销（add(null) IAE / remove(null) 无操作）----
        final AstPagination w14pg = new AstPagination(250, 10, 3);
        final JLabel pageSizeEcho = lbl(AstMessages.get("demo.pagination.w14-init"));
        final java.util.function.IntConsumer onPageSize = new java.util.function.IntConsumer() {
            public void accept(int size) {
                // 回调内 getCurrentPage() 已重置回 1——重置先于派发（T3 钉口径）
                pageSizeEcho.setText(AstMessages.getFmt("demo.pagination.w14-echo",
                        Integer.valueOf(size), Integer.valueOf(w14pg.getCurrentPage())));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        w14pg.putClientProperty("demo.a5.paginationSize", onPageSize);
        w14pg.addPageSizeChangeListener(onPageSize);
        AstButton w14Size20 = new AstButton(AstMessages.get("demo.pagination.w14-size20"));
        w14Size20.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14pg.setPageSize(20);
            }
        });
        AstButton w14Size50 = new AstButton(AstMessages.get("demo.pagination.w14-size50"));
        w14Size50.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14pg.setPageSize(50);
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.pagination.w14-tip"),
                row(null, w14pg, w14Size20, w14Size50, pageSizeEcho)));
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

        // ---- 动态项与禁用（W11-T3）：setItems/addItem/removeItem 运行时结构 + setItemEnabled
        //      启停——禁用项灰显、↑↓ 跳过、点击不触发、Enter 不触发但仍收起（展开实测）。----
        final AstDropdown ddDyn = new AstDropdown(AstMessages.get("demo.dropdown.more"), new AstDropdown.Item[]{
                new AstDropdown.Item(AstMessages.get("demo.dropdown.import"), null),
                new AstDropdown.Item(AstMessages.get("demo.dropdown.export"), null),
                new AstDropdown.Item(AstMessages.get("demo.dropdown.archive"), null),
        });
        final JLabel dynEcho = lbl(AstMessages.getFmt("demo.dropdown.dyn-echo",
                Integer.valueOf(ddDyn.getItemCount())));
        final AstDropdown dynRef = ddDyn;   // 匿名监听器捕获用 final 引用（AstButton 监听表强持有）
        final int[] seq = {0};
        AstButton dynDisable = new AstButton(AstMessages.get("demo.dropdown.dyn-disable"), AstButton.Type.DEFAULT, false);
        dynDisable.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dynRef.setItemEnabled(1, false);   // 「导出」= 项 1（导入/导出/归档）
                dynEcho.setText(AstMessages.getFmt("demo.dropdown.dyn-echo",
                        Integer.valueOf(dynRef.getItemCount())));
            }
        });
        AstButton dynEnable = new AstButton(AstMessages.get("demo.dropdown.dyn-enable"), AstButton.Type.DEFAULT, false);
        dynEnable.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dynRef.setItemEnabled(1, true);
                dynEcho.setText(AstMessages.getFmt("demo.dropdown.dyn-echo",
                        Integer.valueOf(dynRef.getItemCount())));
            }
        });
        AstButton dynAdd = new AstButton(AstMessages.get("demo.dropdown.dyn-add"), AstButton.Type.DEFAULT, false);
        dynAdd.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                seq[0]++;
                dynRef.addItem(new AstDropdown.Item(
                        AstMessages.getFmt("demo.dropdown.dyn-item", Integer.valueOf(seq[0])), null));
                dynEcho.setText(AstMessages.getFmt("demo.dropdown.dyn-echo",
                        Integer.valueOf(dynRef.getItemCount())));
            }
        });
        AstButton dynRemove = new AstButton(AstMessages.get("demo.dropdown.dyn-remove"), AstButton.Type.DEFAULT, false);
        dynRemove.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (dynRef.getItemCount() <= 1) return;   // 保留至少一项（摘空后 showDropdown 抛 IAE——组件契约）
                dynRef.removeItem(dynRef.getItemCount() - 1);
                dynEcho.setText(AstMessages.getFmt("demo.dropdown.dyn-echo",
                        Integer.valueOf(dynRef.getItemCount())));
            }
        });
        p.add(section(AstMessages.get("demo.dropdown.dyn-title"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.dropdown.dyn-hint"),
                        row(null, ddDyn, dynDisable, dynEnable, dynAdd, dynRemove, dynEcho))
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
        // ---- 步骤点击回调（W6 批次 B 行为升级）：addStepClickListener——点击派发升级为
        //      mouseReleased 左键 + 无拖拽（<4px）判据（统一手势仲裁口径），命中节点圆/标签带
        //      时回调步序；含当前步。旧 setStepClickListener 单槽口已弃用（真实触发自本波起）----
        final JLabel stepClickEcho = lbl(AstMessages.get("demo.steps.click-echo-init"));
        final java.util.function.Consumer<Integer> onStepClick = new java.util.function.Consumer<Integer>() {
            public void accept(Integer step) {
                stepClickEcho.setText(AstMessages.getFmt("demo.steps.click-echo", step));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        s.putClientProperty("demo.a5.stepsClick", onStepClick);
        s.addStepClickListener(onStepClick);
        s.setStepIcon(2, AstIcon.Type.MESSAGE);   // 自定义步骤图标（demo 补齐）：优先于序号/对勾/叉绘制
        p.add(section(AstMessages.get("demo.steps.section"),
                row(null, s, lbl(AstMessages.get("demo.steps.icon-hint"))),
                ShowcaseSections.interactionArea(AstMessages.get("demo.steps.click-echo-init"), stepClickEcho)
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

        // ---- W14-T2 实景：切步事件 + 步骤描述槽位。addChangeListener 载荷=新 current 索引
        //      （setCurrent/←→ 键盘/next/prev 全走单点派发）；setStepDescription 标签下方一行
        //      小字描述（null 清除；setSteps 整表替换清空）----
        final AstSteps w14s = new AstSteps(Arrays.asList(
                AstMessages.get("demo.steps.w14-s1"), AstMessages.get("demo.steps.w14-s2"),
                AstMessages.get("demo.steps.w14-s3")));
        w14s.setStepDescription(0, AstMessages.get("demo.steps.w14-d1"));
        w14s.setStepDescription(1, AstMessages.get("demo.steps.w14-d2"));
        final JLabel stepsChangeEcho = lbl(AstMessages.get("demo.steps.w14-echo-init"));
        final java.util.function.Consumer<Integer> onStepsChange = new java.util.function.Consumer<Integer>() {
            public void accept(Integer cur) {
                stepsChangeEcho.setText(AstMessages.getFmt("demo.steps.w14-echo", cur));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        w14s.putClientProperty("demo.a5.stepsChange", onStepsChange);
        w14s.addChangeListener(onStepsChange);
        AstButton w14StepSet = new AstButton(AstMessages.get("demo.steps.w14-set"), AstButton.Type.PRIMARY, false);
        w14StepSet.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14s.setCurrent(2);   // 程序路切步 → 切步事件回新索引（上方回显）
            }
        });
        p.add(section(AstMessages.get("demo.steps.w14-section"),
                row(null, w14s),
                ShowcaseSections.interactionArea(AstMessages.get("demo.steps.w14-tip"),
                        row(null, w14StepSet, stepsChangeEcho))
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

        // ---- 运行时段变更（W10 批次 D）：removeItem 删选中段→钳剩余末位（程序性复位，
        //      不发 selection 事件——监听方按需主动读 getSelectedIndex）；setItems 批量
        //      替换＝clearItems + 逐 addItem，选中复位 -1（null 数组抛 IAE）。
        final AstSegmented w10Seg = new AstSegmented();
        w10Seg.addItem(AstMessages.get("demo.common.day")).addItem(AstMessages.get("demo.common.week"))
              .addItem(AstMessages.get("demo.common.month"));
        w10Seg.setSelectedIndex(1);
        final JLabel w10SegEcho = lbl(AstMessages.getFmt("demo.segmented.w10-echo", 3, 1));
        AstButton w10SegRemove = new AstButton(AstMessages.get("demo.segmented.w10-remove"), AstButton.Type.PRIMARY, false);
        w10SegRemove.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                int sel = w10Seg.getSelectedIndex();
                if (sel >= 0) w10Seg.removeItem(sel);   // 删选中段：选中钳剩余末位（删空 → -1）
                w10SegEcho.setText(AstMessages.getFmt("demo.segmented.w10-echo",
                        w10Seg.getItemCount(), w10Seg.getSelectedIndex()));
            }
        });
        AstButton w10SegReset = new AstButton(AstMessages.get("demo.segmented.w10-reset"), AstButton.Type.DEFAULT, false);
        w10SegReset.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w10Seg.setItems(AstMessages.get("demo.segmented.w10-q1"),
                        AstMessages.get("demo.segmented.w10-q2"), AstMessages.get("demo.segmented.w10-q3"));
                w10SegEcho.setText(AstMessages.getFmt("demo.segmented.w10-echo",
                        w10Seg.getItemCount(), w10Seg.getSelectedIndex()));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.segmented.w10-tip"),
                row(null, w10Seg, w10SegRemove, w10SegReset, w10SegEcho)
        ));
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
}
