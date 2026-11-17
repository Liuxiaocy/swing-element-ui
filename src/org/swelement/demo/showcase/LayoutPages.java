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
import org.swelement.composite.AstListPage;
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
 * Showcase「demo.category.layout」分类页（agent-ready P2 Task 3 自 ComponentShowcase 拆出）。
 * register() = 原 buildRegistry 内本分类 reg() 调用块原样搬移（注册顺序不变）；
 * 示例工厂方法逐行搬移，面板构造逻辑零改动。
 */
public final class LayoutPages {
    private LayoutPages() { }

    /** 注册本分类全部示例条目（顺序 = 原 buildRegistry 内注册顺序）。 */
    public static void register() {
        // ---------- 布局 ----------
        // 布局体系（P1 原语 + P2 结构/模板）实景页：一页四节由 AstSection 组织——
        // ①Row/Column/Space/Panel 原语混排 ②AstGrid 筛选区 + AstForm 双列 + setActions
        // ③AstListPage 实景（AstTable 3 列×25 行假数据 + AstPagination bind 真实翻页）
        // ④AstSplit 主从 + AstContainer 三 setter。
        // 注意：关键词会被详情页路径标签原样展示，须保持简短（过长会撑出横向滚动）。
        reg(CAT_LAYOUT, "LayoutSystem", AstMessages.get("demo.component.layout-system"), AstMessages.get("demo.keywords.layout-system"),
                new Supplier<JComponent>() { public JComponent get() { return demoLayout(); } });
    }

    /**
     * 「布局体系」页：消费布局全家福——原语（{@link AstRow}/{@link AstColumn}/
     * {@link AstSpace}/{@link AstPanel}/{@link AstSection}）、结构（{@link AstGrid}/
     * {@link AstForm}/{@link AstSplit}/{@link AstContainer}）与模板（{@link AstListPage}），
     * 四节实景由 {@link AstSection} 组织。间距全部经 {@link Space} 档位，不出现手写像素。
     */
    // ==================== 布局体系实景页（P1 原语 + P2 结构/模板，一页四节） ====================

    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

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
        p.add(layoutSectionWriteSection());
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

        // ---- 运行时 setColumns（W10 批次 D）：分箱/首选尺寸/排布每次按列数现算——改
        //      列数 + revalidate + repaint，不重挂任何子项（重复 add(c, span) 令子项
        //      消失的既有陷阱零接触）；新列数小于既有 span 时布局期按列数钳制为满行宽
        //      （末格 span 2 在 1 列下占满整行）。列数界 1..8，与构造器同口径。
        final AstGrid w10Grid = new AstGrid(2);
        for (int i = 0; i < 5; i++) {
            w10Grid.add(fillCell(AstMessages.getFmt("demo.layout.cell", i + 1)));
        }
        w10Grid.add(fillCell(AstMessages.get("demo.grid.w10-last")), 2);   // 末格跨 2 列（收窄时钳制）
        final JLabel w10GridEcho = lbl(AstMessages.getFmt("demo.grid.w10-echo", 2));
        final int[] w10GridCols = {2};
        AstButton w10GridBtn = new AstButton(AstMessages.get("demo.grid.w10-toggle"), AstButton.Type.PRIMARY, false);
        w10GridBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w10GridCols[0] = w10GridCols[0] == 2 ? 3 : (w10GridCols[0] == 3 ? 1 : 2);   // 2 → 3 → 1 循环
                w10Grid.setColumns(w10GridCols[0]);
                w10GridEcho.setText(AstMessages.getFmt("demo.grid.w10-echo", w10GridCols[0]));
            }
        });
        s.getContentColumn().add(w10Grid, AstColumn.FILL_WIDTH);
        s.getContentColumn().add(row(null, w10GridBtn, w10GridEcho));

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
        final AstSplit split = new AstSplit(master, detail);
        fixed(split, 860, 200);
        s.add(split);

        // ---- 折叠族（W15-T3）：setFirstCollapsed(true) 左栏槽宽归零（再展开回折叠前位置）；
        //      isCollapsed 读回；setInitialRatio 仅首显生效——本 split 构建期显式设 0.6
        //      （首显分隔线即 0.6W），既有 setResizeWeight 同步首显比例的耦合不受影响 ----
        split.setInitialRatio(0.6);   // 构建期设置 = 首显生效（仅改首显、不动 resizeWeight）
        final JLabel w15SplitEcho = lbl(AstMessages.getFmt("demo.layout.w15-split-echo",
                Boolean.FALSE, Double.valueOf(split.getInitialRatio())));
        final boolean[] w15Fold = {false};
        AstButton w15FoldFirst = new AstButton(AstMessages.get("demo.layout.w15-fold-first"), AstButton.Type.PRIMARY, false);
        w15FoldFirst.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Fold[0] = !w15Fold[0];
                split.setFirstCollapsed(w15Fold[0]);   // 折叠左栏（槽宽归零）/ 展开（回折叠前位置）
                w15SplitEcho.setText(AstMessages.getFmt("demo.layout.w15-split-echo",
                        Boolean.valueOf(split.isCollapsed()), Double.valueOf(split.getInitialRatio())));
            }
        });
        s.getContentColumn().add(row(null, w15FoldFirst, w15SplitEcho));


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
        final AstContainer c = new AstContainer(AstContainer.Direction.HORIZONTAL);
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

        // ---- aside 折叠（W15-T3）：setAsideCollapsed(true) 侧栏槽隐藏、主区吸收其宽；
        //      恢复复位侧栏宽（180）；isAsideCollapsed 读回 ----
        final JLabel w15AsideEcho = lbl(AstMessages.getFmt("demo.layout.w15-aside-echo", Boolean.FALSE));
        final boolean[] w15Aside = {false};
        AstButton w15AsideBtn = new AstButton(AstMessages.get("demo.layout.w15-aside-collapse"), AstButton.Type.PRIMARY, false);
        w15AsideBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Aside[0] = !w15Aside[0];
                c.setAsideCollapsed(w15Aside[0]);
                w15AsideEcho.setText(AstMessages.getFmt("demo.layout.w15-aside-echo",
                        Boolean.valueOf(c.isAsideCollapsed())));
            }
        });
        s.getContentColumn().add(row(null, w15AsideBtn, w15AsideEcho));
        return s;
    }
    /**
     * 第⑤节（W15-T3）：AstSection 写口实景——setTitle/setDescription 运行时改
     * （标题标签实写重排；说明行 null 隐藏且首选高回落；读回对称）。
     */
    private static JComponent layoutSectionWriteSection() {
        AstSection s = new AstSection(AstMessages.get("demo.layout.s5-title"),
                AstMessages.get("demo.layout.s5-desc"));

        final AstSection target = new AstSection(AstMessages.get("demo.layout.w15-target-title"),
                AstMessages.get("demo.layout.w15-target-desc"));
        target.getContentColumn().add(lbl(AstMessages.get("demo.layout.w15-target-body")));
        s.getContentColumn().add(target, AstColumn.FILL_WIDTH);

        AstButton w15TitleBtn = new AstButton(AstMessages.get("demo.layout.w15-set-title"), AstButton.Type.PRIMARY, false);
        w15TitleBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                target.setTitle(AstMessages.get("demo.layout.w15-title-new"));   // 标题标签实写+重排
            }
        });
        AstButton w15DescBtn = new AstButton(AstMessages.get("demo.layout.w15-set-desc"));
        w15DescBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                target.setDescription(AstMessages.get("demo.layout.w15-desc-new"));   // 说明行可见
            }
        });
        AstButton w15DescClear = new AstButton(AstMessages.get("demo.layout.w15-clear-desc"));
        w15DescClear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                target.setDescription(null);   // 读回 null + 说明行隐藏 + 首选高回落
            }
        });
        s.getContentColumn().add(row(null, w15TitleBtn, w15DescBtn, w15DescClear));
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
}
