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
import org.swelement.ui.AstEllipsis;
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
 * Showcase「demo.category.basic」分类页（agent-ready P2 Task 3 自 ComponentShowcase 拆出）。
 * register() = 原 buildRegistry 内本分类 reg() 调用块原样搬移（注册顺序不变）；
 * 示例工厂方法逐行搬移，面板构造逻辑零改动。
 */
public final class BasicPages {
    private BasicPages() { }

    /** 注册本分类全部示例条目（顺序 = 原 buildRegistry 内注册顺序）。 */
    public static void register() {
        // ---------- 基础组件 ----------
        reg(CAT_BASIC, "AstButton", AstMessages.get("demo.component.button"), AstMessages.get("demo.keywords.button"),
                new Supplier<JComponent>() { public JComponent get() { return demoButton(); } }, CODE_SAMPLE_BUTTON);
        reg(CAT_BASIC, "AstIcon", AstMessages.get("demo.component.icon"), AstMessages.get("demo.keywords.icon"),
                new Supplier<JComponent>() { public JComponent get() { return demoIcon(); } });
        reg(CAT_BASIC, "AstStyledLabel", AstMessages.get("demo.component.styled-label"), AstMessages.get("demo.keywords.styled-label"),
                new Supplier<JComponent>() { public JComponent get() { return demoStyledLabel(); } });
        // F6 批（2026-10-26）：文本省略（超宽自动截断 + tooltip 全文；H1 缺口入册）
        reg(CAT_BASIC, "AstEllipsis", AstMessages.get("demo.component.ellipsis"), AstMessages.get("demo.keywords.ellipsis"),
                new Supplier<JComponent>() { public JComponent get() { return demoEllipsis(); } });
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
    }

    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

    /** 文本省略（F6）：容器变窄自动截断 + tooltip 全文；setText 热更新。 */
    private static JComponent demoEllipsis() {
        JPanel p = vstack();
        AstEllipsis longText = new AstEllipsis("超长设备编号 WO-2609-021-CNC-01（工序 40）");
        AstEllipsis hot = new AstEllipsis("短文本不截断");
        hot.setText("setText 热更新后的长文本 WO-2609-022-EDM-07");   // 热更新 tooltip 同步
        p.add(section(AstMessages.get("demo.ellipsis.section"),
                row(null, fixed(longText, 160, 32), fixed(hot, 200, 32),
                        lbl(AstMessages.get("demo.ellipsis.hint")))
        ));

        // ---- 字体/前景基准（W15-T3）：setFont/setForeground 作度量与绘制基准（覆写口只写
        //      用户字段——主题切换保留用户基准）；null 清除回落主题 token
        //      （fontBase/textPrimary 对称口径）----
        final AstEllipsis w15El = new AstEllipsis(AstMessages.get("demo.ellipsis.w15-text"));
        final JLabel w15ElEcho = lbl(AstMessages.getFmt("demo.ellipsis.w15-echo",
                Integer.valueOf(w15El.getPreferredSize().height)));
        AstButton w15ElFont = new AstButton(AstMessages.get("demo.ellipsis.w15-font"), AstButton.Type.PRIMARY, false);
        w15ElFont.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15El.setFont(w15El.getFont().deriveFont(20f));   // 大字号作基准——首选高随之增长
                w15ElEcho.setText(AstMessages.getFmt("demo.ellipsis.w15-echo",
                        Integer.valueOf(w15El.getPreferredSize().height)));
            }
        });
        final boolean[] w15ElFg = {false};
        AstButton w15ElFgBtn = new AstButton(AstMessages.get("demo.ellipsis.w15-fg"));
        w15ElFgBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15ElFg[0] = !w15ElFg[0];
                w15El.setForeground(w15ElFg[0] ? new Color(0x9B59B6) : null);   // null 清除回落主题
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.ellipsis.w15-tip"),
                row(null, w15El, w15ElFont, w15ElFgBtn, w15ElEcho)
        ));
        return p;
    }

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

        // 2026-11-03：AI/Agent 组动态演示——SPARKLES 呼吸（AI 闪烁感）/ CPU 自旋（算力）/
        // LIGHTNING 呼吸（快速推理）；新型与既有 spin/pulse 动画机制零新增地组合
        JPanel r3 = row(null);
        AstIcon aiSpark = new AstIcon(AstIcon.Type.SPARKLES, t.getPrimary(), 20);
        aiSpark.setPulseEnabled(true);
        AstIcon aiCpu = new AstIcon(AstIcon.Type.CPU, t.getPrimary(), 20);
        aiCpu.setSpinEnabled(true);
        AstIcon aiBolt = new AstIcon(AstIcon.Type.LIGHTNING, t.getPrimary(), 20);
        aiBolt.setPulseEnabled(true);
        r3.add(lbl(AstMessages.get("demo.icon.ai-hint")));
        r3.add(aiSpark);
        r3.add(aiCpu);
        r3.add(aiBolt);
        p.add(section(AstMessages.get("demo.icon.ai-section"),
                r3
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstIcon 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstIcon", new Supplier<JComponent>() {
            public JComponent get() { return iconCompareUnit(); }
        }));

        // ---- 跟随主题（W15-T3）：setColor(null) 推翻原 IAE——null = 跟随主题（状态图标取
        //      语义 token、其余取 textRegular，主题切换后下次绘制自动换色）；setThemeColor()
        //      具名口与 setColor(null) 等效；一参便捷构造器是「构造时刻主题色快照」不跟随
        //      ——要跟随须构造后显式 setThemeColor()/setColor(null)（构造器 null IAE 契约
        //      不变）。行为变化随 W15 CHANGELOG 声明 ----
        final AstIcon w15Icon = new AstIcon(AstIcon.Type.SETTING, ThemeManager.getCurrent().getPrimary(), 28);
        final JLabel w15IconEcho = lbl(AstMessages.get("demo.icon.w15-fixed"));
        AstButton w15Follow = new AstButton(AstMessages.get("demo.icon.w15-follow"), AstButton.Type.PRIMARY, false);
        w15Follow.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Icon.setColor(null);   // null 跟随主题（原 IAE 推翻）
                w15IconEcho.setText(AstMessages.get("demo.icon.w15-follow-echo"));
            }
        });
        AstButton w15Theme = new AstButton(AstMessages.get("demo.icon.w15-theme"));
        w15Theme.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Icon.setThemeColor();   // 具名口：与 setColor(null) 等效
                w15IconEcho.setText(AstMessages.get("demo.icon.w15-follow-echo"));
            }
        });
        AstButton w15Pin = new AstButton(AstMessages.get("demo.icon.w15-pin"));
        w15Pin.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Icon.setColor(ThemeManager.getCurrent().getDanger());   // 显式色恒定
                w15IconEcho.setText(AstMessages.get("demo.icon.w15-fixed"));
            }
        });
        p.add(section(AstMessages.get("demo.icon.w15-section"),
                row(null, w15Icon, w15Follow, w15Theme, w15Pin, w15IconEcho,
                        lbl(AstMessages.get("demo.icon.w15-hint")))
        ));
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

        // ---- 范围点击回调（W6 批次 B）：addRangeClickListener——mouseReleased 左键、无拖拽
        //      且命中字符落在 addStyleRange 登记的样式区间内（重叠后添加者胜出）时回调
        //      (字符序, 该范围对象)；默认区间普通文字不派发。命中几何走 getCharIndexAt
        //      （本波提公开，与 paint 分段绘制同源）----
        final JLabel rangeEcho = lbl(AstMessages.get("demo.styled-label.click-echo-init"));
        final java.util.function.BiConsumer<Integer, AstStyledLabel.StyleRange> onRangeClick =
                new java.util.function.BiConsumer<Integer, AstStyledLabel.StyleRange>() {
            public void accept(Integer charIdx, AstStyledLabel.StyleRange style) {
                rangeEcho.setText(AstMessages.getFmt("demo.styled-label.click-echo", charIdx));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        l1.putClientProperty("demo.a5.styledLabelRangeClick", onRangeClick);
        l1.addRangeClickListener(onRangeClick);
        p.add(section(AstMessages.get("demo.styled-label.section"),
                row(null, l1),
                row(null, l2),
                ShowcaseSections.interactionArea(AstMessages.get("demo.styled-label.click-echo-init"), rangeEcho)
        ));

        // ---- 展示矩阵 rollout 批 1：明暗对照
        //     （AstStyledLabel 无 setSize(SizeTier) 档位 API，无尺寸档位区）----
        p.add(ShowcaseSections.themeCompare("AstStyledLabel", new Supplier<JComponent>() {
            public JComponent get() { return styledLabelCompareUnit(); }
        }));

        // ---- 字体/前景基准（W15-T3）：setFont/setForeground 作基准（原 onThemeUpdated
        //      强制重置解除——主题切换后用户基准保留）；null 清除回落主题 token ----
        final AstStyledLabel w15Sl = new AstStyledLabel(AstMessages.get("demo.styled-label.w15-text"));
        final JLabel w15SlEcho = lbl(AstMessages.getFmt("demo.styled-label.w15-echo",
                Integer.valueOf(w15Sl.getPreferredSize().height)));
        AstButton w15SlFont = new AstButton(AstMessages.get("demo.styled-label.w15-font"), AstButton.Type.PRIMARY, false);
        w15SlFont.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Sl.setFont(w15Sl.getFont().deriveFont(20f));   // 用户字体基准——首选高随之增长
                w15SlEcho.setText(AstMessages.getFmt("demo.styled-label.w15-echo",
                        Integer.valueOf(w15Sl.getPreferredSize().height)));
            }
        });
        final boolean[] w15SlFg = {false};
        AstButton w15SlFgBtn = new AstButton(AstMessages.get("demo.styled-label.w15-fg"));
        w15SlFgBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15SlFg[0] = !w15SlFg[0];
                w15Sl.setForeground(w15SlFg[0] ? new Color(0x409EFF) : null);   // null 清除回落
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.styled-label.w15-tip"),
                row(null, w15Sl, w15SlFont, w15SlFgBtn, w15SlEcho)
        ));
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

        // ---- 运行时 setType（W10 批次 D）：芯片底/边/字色 paint 期按当前 type 从 token
        //     派生——setType 赋值 + repaint 即生效（此前换色系只能销毁重建）；
        //     配套 getType() 读口回显当前类型枚举名。
        final AstTag w10Tag = new AstTag(AstMessages.get("demo.tag.w10-running"), AstTag.Type.SUCCESS, false);
        final JLabel w10TagEcho = lbl(AstMessages.getFmt("demo.tag.w10-echo", "SUCCESS"));
        AstButton w10TagToggle = new AstButton(AstMessages.get("demo.tag.w10-toggle"), AstButton.Type.PRIMARY, false);
        w10TagToggle.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                boolean running = w10Tag.getType() == AstTag.Type.SUCCESS;
                w10Tag.setType(running ? AstTag.Type.DANGER : AstTag.Type.SUCCESS);
                w10Tag.setText(AstMessages.get(running ? "demo.tag.w10-stopped" : "demo.tag.w10-running"));
                w10TagEcho.setText(AstMessages.getFmt("demo.tag.w10-echo", w10Tag.getType().name()));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.tag.w10-tip"),
                row(null, w10Tag, w10TagToggle, w10TagEcho)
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
        // ---- 自定义线色/文字色（颜色变体展示批）：setLineColor/setTextColor（均非 null，传 null 抛 IAE）；
        //      文字为消费方全责——ensureContrast 对 section 底（fillLight）推到 ≥4.5 AA，线色同色随行；
        //      显式背景随宿主 section 卡（挖底「显式背景优先」，离屏快照无宿主底，同 dividerCompareUnit 口径）----
        Color divInk = ElementTheme.ensureContrast(ThemeManager.getCurrent().getPrimary(),
                ThemeManager.getCurrent().getFillLight(), 4.5f);
        AstDivider customDiv = new AstDivider(AstDivider.Direction.HORIZONTAL, AstMessages.get("demo.divider.align-center"));
        customDiv.setBackground(ThemeManager.getCurrent().getFillLight());
        customDiv.setLineColor(divInk);
        customDiv.setTextColor(divInk);
        p.add(section(AstMessages.get("demo.divider.horizontal"),
                row(null, fixed(new AstDivider(AstDivider.Direction.HORIZONTAL, AstMessages.get("demo.divider.align-left"), AstDivider.Alignment.LEFT), 280, 24)),
                row(null, fixed(new AstDivider(AstDivider.Direction.HORIZONTAL, AstMessages.get("demo.divider.align-center")), 280, 24)),
                row(null, fixed(new AstDivider(AstDivider.Direction.HORIZONTAL, AstMessages.get("demo.divider.align-right"), AstDivider.Alignment.RIGHT), 280, 24)),
                row(null, fixed(customDiv, 280, 24), lbl(AstMessages.get("demo.divider.color-hint")))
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

        // ---- 运行时 setTitle（W10 批次 D）：标题由 paintComponent 自绘（无标题子标签）
        //     ——改字段 + revalidate + repaint；空串即无头卡片（标题栏出现/消失改变布局
        //     几何，故 revalidate 必须）。null 落空串，getTitle() 回显当前标题。
        final AstCard w10Card = new AstCard(AstMessages.get("demo.card.w10-title"));
        JPanel w10Body = new JPanel(new GridLayout(2, 1, 0, 4));
        w10Body.setOpaque(false);
        w10Body.add(lbl(AstMessages.get("demo.card.program")));
        w10Body.add(lbl(AstMessages.get("demo.card.load")));
        w10Card.setContent(w10Body);
        final JLabel w10CardEcho = lbl(AstMessages.getFmt("demo.card.w10-echo",
                AstMessages.get("demo.card.w10-title")));
        AstButton w10CardToggle = new AstButton(AstMessages.get("demo.card.w10-toggle"), AstButton.Type.PRIMARY, false);
        w10CardToggle.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                boolean headed = w10Card.getTitle().length() > 0;
                w10Card.setTitle(headed ? "" : AstMessages.get("demo.card.w10-title"));
                w10CardEcho.setText(AstMessages.getFmt("demo.card.w10-echo", w10Card.getTitle()));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.card.w10-tip"),
                row(null, fixed(w10Card, 300, 130), w10CardToggle, w10CardEcho)
        ));

        // ---- 自定义头部与内边距（W15-T3）：setHeader 占满 48px 标题栏区（内置标题不绘、
        //      addHeaderAction 操作区让位隐藏），null 摘除恢复默认标题栏；setBodyPadding
        //      档位/逐边双口、null 清除回落 getSpaceGroup()——双 overload 下裸传 null
        //      编译歧义，须显式转型 (Insets) null ----
        final AstCard w15HeaderCard = new AstCard(AstMessages.get("demo.card.w15-title"));
        JPanel w15HeaderBody = new JPanel(new GridLayout(2, 1, 0, 4));
        w15HeaderBody.setOpaque(false);
        w15HeaderBody.add(lbl(AstMessages.get("demo.card.orders")));
        w15HeaderBody.add(lbl(AstMessages.get("demo.card.growth")));
        w15HeaderCard.setContent(w15HeaderBody);
        final boolean[] w15HeadOn = {false};
        final JLabel w15CardEcho = lbl(AstMessages.get("demo.card.w15-header-off"));
        AstButton w15HeaderBtn = new AstButton(AstMessages.get("demo.card.w15-header"), AstButton.Type.PRIMARY, false);
        w15HeaderBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15HeadOn[0] = !w15HeadOn[0];
                if (w15HeadOn[0]) {
                    JPanel h = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
                    h.setOpaque(false);
                    h.add(new AstIcon(AstIcon.Type.CPU, ThemeManager.getCurrent().getPrimary(), 18));
                    h.add(lbl(AstMessages.get("demo.card.w15-header-text")));
                    w15HeaderCard.setHeader(h);   // 自定义头部占标题栏区
                } else {
                    w15HeaderCard.setHeader(null);   // 摘除恢复默认标题栏
                }
                w15CardEcho.setText(AstMessages.get(w15HeadOn[0]
                        ? "demo.card.w15-header-on" : "demo.card.w15-header-off"));
            }
        });
        final boolean[] w15Pad = {false};
        AstButton w15PadBtn = new AstButton(AstMessages.get("demo.card.w15-pad"), AstButton.Type.DEFAULT, false);
        w15PadBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Pad[0] = !w15Pad[0];
                if (w15Pad[0]) {
                    w15HeaderCard.setBodyPadding(new Insets(20, 24, 20, 24));   // 逐边口（首选高随之变化）
                } else {
                    w15HeaderCard.setBodyPadding((java.awt.Insets) null);   // 显式转型清除（裸 null 歧义）
                }
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.card.w15-tip"),
                row(null, w15HeaderCard, w15HeaderBtn, w15PadBtn, w15CardEcho)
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

        // ---- W14-T1 解封实景：setText/setIcon/setFit 运行时改（不可变契约破——CHANGELOG 声明）。
        //      文本头像按钮换文本（null 归一空串）；图片头像按钮换图标（非 null 压过文本、
        //      null 回文本模式）；setFit 仅作用图标模式（CONTAIN 原尺寸居中 / COVER 等比放大
        //      铺满并沿形状路径裁剪；null 抛 IAE）----
        final AstAvatar w14a = new AstAvatar('S', 48, AstAvatar.AvatarShape.CIRCLE);
        final AstAvatar w14p = new AstAvatar(new javax.swing.ImageIcon(face), 48, AstAvatar.AvatarShape.SQUARE);
        final JLabel w14FitEcho = lbl("Fit=CONTAIN");
        AstButton w14Text = new AstButton(AstMessages.get("demo.avatar.w14-text"));
        w14Text.addActionListener(new java.awt.event.ActionListener() {
            private boolean alt;
            public void actionPerformed(java.awt.event.ActionEvent e) {
                alt = !alt;
                w14a.setText(alt ? "W14" : "S");   // 运行时改文本（重绘即时生效）
            }
        });
        AstButton w14Icon = new AstButton(AstMessages.get("demo.avatar.w14-icon"));
        w14Icon.addActionListener(new java.awt.event.ActionListener() {
            private boolean withIcon = true;
            public void actionPerformed(java.awt.event.ActionEvent e) {
                withIcon = !withIcon;
                w14p.setIcon(withIcon ? new javax.swing.ImageIcon(face) : null);   // null 回文本模式
            }
        });
        AstButton w14Fit = new AstButton(AstMessages.get("demo.avatar.w14-fit"));
        w14Fit.addActionListener(new java.awt.event.ActionListener() {
            private boolean cover;
            public void actionPerformed(java.awt.event.ActionEvent e) {
                cover = !cover;
                w14p.setFit(cover ? AstAvatar.Fit.COVER : AstAvatar.Fit.CONTAIN);
                w14FitEcho.setText("Fit=" + (cover ? "COVER" : "CONTAIN"));
            }
        });
        p.add(section(AstMessages.get("demo.avatar.w14-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.avatar.w14-tip"),
                        row(null, w14a, w14Text, w14p, w14Icon, w14Fit, w14FitEcho))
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
        final AstContainer c = new AstContainer(AstContainer.Direction.HORIZONTAL);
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

        // ---- aside 折叠（W15-T3）：setAsideCollapsed(true) 隐藏侧栏槽、主区吸收其宽
        //      （ASIDE_W 220）；恢复复位侧栏宽；isAsideCollapsed 读回 ----
        final JLabel w15AsideEcho = lbl(AstMessages.getFmt("demo.container.w15-echo", Boolean.FALSE));
        final boolean[] w15Aside = {false};
        AstButton w15AsideBtn = new AstButton(AstMessages.get("demo.container.w15-collapse"), AstButton.Type.PRIMARY, false);
        w15AsideBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Aside[0] = !w15Aside[0];
                c.setAsideCollapsed(w15Aside[0]);   // 折叠：侧栏槽隐藏、主区扩展恰 ASIDE_W
                w15AsideEcho.setText(AstMessages.getFmt("demo.container.w15-echo",
                        Boolean.valueOf(c.isAsideCollapsed())));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.container.w15-tip"),
                row(null, w15AsideBtn, w15AsideEcho)
        ));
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
        // ---- W14-T1 实景：setNameTooltipEnabled(true)——悬停成员头像弹全名提示
        //      （复用 AstTooltip 共享弹层/停驻延迟机制；默认 false 无提示——零变化口径；
        //      下方「操作班组」悬停任一枚：提示=全名（如「张三丰」），非头像单字「张」）----
        final AstAvatarGroup tipped = new AstAvatarGroup();
        tipped.addMembers("张三丰", "李四光", "王五");
        tipped.setNameTooltipEnabled(true);
        p.add(row(null, tipped, lbl(AstMessages.get("demo.avatargroup.w14-hint"))));
        p.add(row(null, lbl(AstMessages.get("demo.avatargroup.hint"))));
        return p;
    }
}
