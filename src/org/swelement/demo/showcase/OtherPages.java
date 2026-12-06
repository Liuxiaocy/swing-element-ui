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
import org.swelement.ui.AstChatList;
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
import org.swelement.ui.AstScrollBarUI;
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
 * Showcase「demo.category.other」分类页（agent-ready P2 Task 3 自 ComponentShowcase 拆出）。
 * register() = 原 buildRegistry 内本分类 reg() 调用块原样搬移（注册顺序不变）；
 * 示例工厂方法逐行搬移，面板构造逻辑零改动。
 */
public final class OtherPages {
    private OtherPages() { }

    /** 注册本分类全部示例条目（顺序 = 原 buildRegistry 内注册顺序）。 */
    public static void register() {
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
        // AI 组件族 B5（2026-11-02）：聊天气泡列表——LLM 对话交互场景件，语义归其他
        // 分类（与 LLMForm 同为 AI/LLM 应用层入口，非基础件/数据展示）
        reg(CAT_OTHER, "AstChatList", AstMessages.get("demo.component.chatlist"), AstMessages.get("demo.keywords.chatlist"),
                new Supplier<JComponent>() { public JComponent get() { return demoChatList(); } });

        // ---------- 高级交互总览（2026-10-23 一期基座 + 二期组件族，spec advanced-interactions）----------
        reg(CAT_OTHER, "AdvancedInteractions", AstMessages.get("demo.component.advint"), AstMessages.get("demo.keywords.advint"),
                new Supplier<JComponent>() { public JComponent get() { return demoAdvancedInteractions(); } });

        // ---------- 键盘可达性集中页（W11-T3 交付面）：T2 键盘族六件实景——可聚焦遍历 +
        //              Space/Enter 激活 + 闭合态展开键 + Dropdown 弹层 ↑↓EnterEsc（禁用项跳过）----------
        reg(CAT_OTHER, "KeyboardTour", AstMessages.get("demo.component.keyboard-tour"), AstMessages.get("demo.keywords.keyboard-tour"),
                new Supplier<JComponent>() { public JComponent get() { return demoKeyboardTour(); } });
    }

    /**
     * 键盘可达性集中演示页（W11-T3 交付面）：W11-T2 键盘族六件实景，全程不碰鼠标——
     * ① Space / Enter 激活（AstButton / AstCloseButton / AstFloatButton；Backtop 的键盘
     *   回顶见其组件页——需要滚动容器实景）；② 闭合态展开键（AstSelect / AstTreeSelect：
     *   聚焦后 ↓ / Enter / Space 直接展开候选弹层）；③ 弹层键盘导航（AstDropdown ↑↓ 移
     *   高亮、Enter 触发、Esc 收起；禁用项跳过——W11-T3 动态项景联动）。
     * 全页控件均可 Tab 遍历；激活计数回显经 i18n（demo.kbd.*）。
     */
    private static JComponent demoKeyboardTour() {
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.component.keyboard-tour"),
                lbl(AstMessages.get("demo.kbd.intro"))));

        // ---- ① Space / Enter 激活（W11-T2：图标钮 doClick 派发——审计缺陷修复后键盘可达）----
        final int[] fired = {0};
        final JLabel firedEcho = lbl(AstMessages.getFmt("demo.kbd.fired", Integer.valueOf(0)));
        final java.awt.event.ActionListener kbdAct = new java.awt.event.ActionListener() {
            /** 激活计数回显（键位路径 = EDT，直接 setText 安全）。 */
            public void actionPerformed(java.awt.event.ActionEvent e) {
                fired[0]++;
                firedEcho.setText(AstMessages.getFmt("demo.kbd.fired", Integer.valueOf(fired[0])));
            }
        };
        AstButton tourBtn = new AstButton("AstButton", AstButton.Type.PRIMARY, false);
        tourBtn.addActionListener(kbdAct);
        AstCloseButton tourClose = new AstCloseButton(24);
        tourClose.addActionListener(kbdAct);
        AstFloatButton tourFloat = new AstFloatButton(AstIcon.Type.PLUS, "FloatButton");
        tourFloat.addActionListener(kbdAct);
        // 三件监听表均强持有（AstButton EventListenerList / CloseButton·FloatButton ArrayList），
        // 匿名 kbdAct 无 GC 失效风险——A5 弱引用纪律不适用（弱引用表组件才需 client property 强持）
        p.add(section(AstMessages.get("demo.kbd.act-title"),
                lbl(AstMessages.get("demo.kbd.act-hint")),
                row(null, tourBtn, tourClose, tourFloat, firedEcho)));

        // ---- ② 闭合态展开键（W11-T2：Select/TreeSelect 闭合态 ↓/Enter/Space 展开——
        //      此前闭合态无键响应系审计缺陷，已修复）----
        AstSelect tourSelect = new AstSelect(new String[]{"AOI-01", "SPI-11", "REFLOW-3"});
        AstTreeSelect.Node tourRoot = new AstTreeSelect.Node(AstMessages.get("demo.region.east"));
        AstTreeSelect.Node tourSh = new AstTreeSelect.Node(AstMessages.get("demo.region.shanghai"));
        tourSh.addChild(new AstTreeSelect.Node(AstMessages.get("demo.region.pudong")));
        tourSh.addChild(new AstTreeSelect.Node(AstMessages.get("demo.region.xuhui")));
        tourRoot.addChild(tourSh);
        tourRoot.addChild(new AstTreeSelect.Node(AstMessages.get("demo.region.hangzhou")));
        AstTreeSelect tourTree = new AstTreeSelect(tourRoot);
        p.add(section(AstMessages.get("demo.kbd.closed-title"),
                lbl(AstMessages.get("demo.kbd.closed-hint")),
                row(null, tourSelect, tourTree)));

        // ---- ③ 弹层键盘导航（W11-T2 移植 ContextMenu + W11-T3 禁用项跳过）----
        AstDropdown tourDd = new AstDropdown(AstMessages.get("demo.dropdown.more"), new AstDropdown.Item[]{
                new AstDropdown.Item(AstMessages.get("demo.dropdown.import"), null),
                new AstDropdown.Item(AstMessages.get("demo.dropdown.export"), null, false),   // 禁用项：↑↓ 跳过、灰显
                new AstDropdown.Item(AstMessages.get("demo.dropdown.archive"), null),
        });
        p.add(section(AstMessages.get("demo.kbd.dd-title"),
                lbl(AstMessages.get("demo.kbd.dd-hint")),
                row(null, tourDd)));
        return p;
    }

    /**
     * 聚合组件页（AstIqcCard 来料检验，新场景批十九 2026-10-06）：轴承来料抽检——
     * 三检验项目逐项判定（可改判）、结论建议实时刷新（待检/合格/不合格）、任一不合格
     * 时「让步接收」可用、全判后提交（回调 + 全卡锁定）。
     */
    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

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
        final AstColorPicker cpDis = new AstColorPicker(new java.awt.Color(0x90, 0x93, 0x99));
        cpDis.setEnabled(false);
        final JPanel preview = new JPanel();
        preview.setPreferredSize(new java.awt.Dimension(80, 40));
        preview.setBackground(cp.getColor());
        final java.util.function.Consumer<java.awt.Color> onColor = new java.util.function.Consumer<java.awt.Color>() {
            /** 预览联动。 */
            public void accept(java.awt.Color c) { preview.setBackground(c); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        cp.putClientProperty("demo.a5.colorPreview", onColor);
        cp.addColorListener(onColor);
        p.add(section(AstMessages.get("demo.colorpicker.section"),
                row(null, cp, preview, cpDis, lbl(AstMessages.get("demo.common.disabled")),
                        lbl(AstMessages.get("demo.colorpicker.hint")))
        ));
        // 尺寸档位（demo 补齐）：setSize(SizeTier) LARGE/DEFAULT/SMALL 三档
        p.add(ShowcaseSections.sizeTierRow(new AstColorPicker(new java.awt.Color(0x67, 0xC2, 0x3A))));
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

        // ---- W14-T6 实景：引导编程面。goTo(i) 跳步（越界 no-op）；start(root, startIdx)
        //      指定起始步（越界/负值 IAE）；setOnStepChange 回步下标（start/goTo/next/previous
        //      经 refreshStep 单点）；setShowClose(true) 步卡挂 ×（直派 end+onFinished）；
        //      setMaskBlocking(true)+setTargetAreaClickable(false) 组合：遮罩全拦截、洞仅高亮
        //      （引导期防误操作）——语义矩阵见组件文档 ----
        final AstTag g1 = new AstTag(AstMessages.get("demo.tour.w14-g1"), AstTag.Type.WARNING, false);
        final AstTag g2 = new AstTag(AstMessages.get("demo.tour.w14-g2"), AstTag.Type.INFO, false);
        JPanel w14Targets = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 16, 8));
        w14Targets.setOpaque(false);
        w14Targets.add(g1);
        w14Targets.add(g2);
        final AstTour w14tour = new AstTour(
                new AstTour.TourStep(g1, AstMessages.get("demo.tour.w14-s1t"), AstMessages.get("demo.tour.w14-s1d")),
                new AstTour.TourStep(g2, AstMessages.get("demo.tour.w14-s2t"), AstMessages.get("demo.tour.w14-s2d")));
        final JLabel tourEcho = lbl(AstMessages.get("demo.tour.w14-init"));
        w14tour.setOnStepChange(new java.util.function.Consumer<Integer>() {
            public void accept(Integer idx) {
                tourEcho.setText(AstMessages.getFmt("demo.tour.w14-echo", idx));
            }
        });
        w14tour.setShowClose(true);          // 步卡 × 钮（点击 = end + onFinished）
        w14tour.setMaskBlocking(true);       // 遮罩全拦截（默认 false 洞内外均透传——零变化口径）
        w14tour.setTargetAreaClickable(false);
        AstButton w14StartAt = new AstButton(AstMessages.get("demo.tour.w14-start-at"));
        w14StartAt.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14tour.start(javax.swing.SwingUtilities.getRootPane((java.awt.Component) e.getSource()), 1);   // 第 2 步起
            }
        });
        AstButton w14Go = new AstButton(AstMessages.get("demo.tour.w14-go"));
        w14Go.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14tour.goTo(0);   // 跳回第 1 步（越界 no-op；onStepChange 回新下标）
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.tour.w14-tip"),
                row(null, w14Targets),
                row(null, w14StartAt, w14Go, tourEcho)));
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

        // ---- 可见性与多行（W15-T3）：setWatermarkVisible(false) 整件不绘水印（内容照常
        //      交互，逐像素等于纯内容）；setText(String...) 多行（多参 \n 连接、单参退化
        //      兼容）；isPaintingOrigin()=true 使子区脏区提升为整件重绘（滚动容器内水印
        //      不漂移——坑④，行为钉已入 selfCheck）----
        final AstCard w15WmHost = new AstCard(AstMessages.get("demo.watermark.w15-host"));
        JPanel w15WmBody = new JPanel(new GridLayout(2, 1, 0, 4));
        w15WmBody.setOpaque(false);
        w15WmBody.add(lbl(AstMessages.get("demo.watermark.w15-line-1")));
        w15WmBody.add(lbl(AstMessages.get("demo.watermark.w15-line-2")));
        w15WmHost.setContent(w15WmBody);
        final AstWatermark wm15 = new AstWatermark(w15WmHost, AstMessages.get("demo.watermark.w15-text"));
        final boolean[] wm15On = {true};
        AstButton wm15Vis = new AstButton(AstMessages.get("demo.watermark.w15-toggle"), AstButton.Type.PRIMARY, false);
        wm15Vis.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                wm15On[0] = !wm15On[0];
                wm15.setWatermarkVisible(wm15On[0]);   // false：水印不绘（内容照常）
            }
        });
        final boolean[] wm15Two = {false};
        AstButton wm15Lines = new AstButton(AstMessages.get("demo.watermark.w15-lines"));
        wm15Lines.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                wm15Two[0] = !wm15Two[0];
                if (wm15Two[0]) {
                    wm15.setText(AstMessages.get("demo.watermark.w15-text"),
                            AstMessages.get("demo.watermark.w15-line-b"));   // 多参：\n 连接两行
                } else {
                    wm15.setText(AstMessages.get("demo.watermark.w15-text"));   // 单参退化兼容
                }
            }
        });
        p.add(ShowcaseSections.interactionArea(
                AstMessages.getFmt("demo.watermark.w15-tip", String.valueOf(wm15.isPaintingOrigin())),
                row(null, fixed(wm15, 380, 160), wm15Vis, wm15Lines)
        ));
        return p;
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
        final java.util.function.Consumer<AstTree.TreeNode> onNodeDbl = new java.util.function.Consumer<AstTree.TreeNode>() {
            public void accept(AstTree.TreeNode n) {
                if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                        AstMessages.get("demo.advint.dbl-prefix") + n.label);
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        tree.putClientProperty("demo.a5.nodeDbl", onNodeDbl);
        tree.addNodeDoubleClickListener(onNodeDbl);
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
        final java.util.function.Consumer<Integer> onRowDbl = new java.util.function.Consumer<Integer>() {
            public void accept(Integer row) {
                if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                        AstMessages.get("demo.advint.dbl-prefix") + "行 " + row);
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        tbl.putClientProperty("demo.a5.rowDbl", onRowDbl);
        tbl.addRowDoubleClickListener(onRowDbl);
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
        final java.util.function.Consumer<String> onLiveSearch = new java.util.function.Consumer<String>() {
            public void accept(String text) {
                echo.setText(AstMessages.get("demo.advint.echo-prefix") + text);
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        si.putClientProperty("demo.a5.liveSearchEcho", onLiveSearch);
        si.addSearchListener(onLiveSearch);
        JPanel delayRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 4));
        delayRow.setOpaque(false);
        delayRow.add(menu);
        delayRow.add(si);
        delayRow.add(echo);
        p.add(section(AstMessages.get("demo.advint.delay-title"),
                lbl(AstMessages.get("demo.advint.delay-hint")), delayRow));

        // ---- ⑦ 全局滚动条主题（W15-T5）：installGlobally 置 UIManager「ScrollBarUI」键——
        //      只对之后新建的 JScrollBar/JScrollPane 生效（既有实例不追溯）；restore 现场
        //      回退（未安装态幂等 no-op；原值为缺省走 remove 而非 put null）----
        final JPanel sbHolder = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        sbHolder.setOpaque(false);
        sbHolder.add(lbl(AstMessages.get("demo.advint.sb-holder-init")));
        AstButton sbInstall = new AstButton(AstMessages.get("demo.advint.sb-install"), AstButton.Type.PRIMARY, false);
        sbInstall.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstScrollBarUI.installGlobally();
                sbHolder.removeAll();
                sbHolder.add(newScrollBarProbe());   // 安装后新建：滚动条 UI = AstScrollBarUI 细条
                sbHolder.revalidate();
                sbHolder.repaint();
            }
        });
        AstButton sbRestore = new AstButton(AstMessages.get("demo.advint.sb-restore"));
        sbRestore.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstScrollBarUI.restore();
                sbHolder.removeAll();
                sbHolder.add(newScrollBarProbe());   // 回退后新建：回到原 UI（如 Metal）
                sbHolder.revalidate();
                sbHolder.repaint();
            }
        });
        p.add(section(AstMessages.get("demo.advint.sb-title"),
                lbl(AstMessages.get("demo.advint.sb-tip")),
                row(null, sbInstall, sbRestore),
                sbHolder));
        return p;
    }
    /** W15-T5 滚动条探针：多行文本滚动容器（每次调用新建——全局安装只对新建生效）。 */
    private static JComponent newScrollBarProbe() {
        javax.swing.JTextArea area = new javax.swing.JTextArea(AstMessages.get("demo.advint.sb-text"));
        area.setEditable(false);
        area.setLineWrap(true);
        javax.swing.JScrollPane pane = new javax.swing.JScrollPane(area);
        pane.setPreferredSize(new Dimension(320, 120));
        return pane;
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

        // ---- 插图尺寸对比（demo 补齐）：setIconSize(px) 钳制在 [24,160]，两档直观对照 ----
        AstEmpty eSmall = new AstEmpty(AstMessages.get("demo.empty.carrier"));
        eSmall.setIconSize(32);
        AstEmpty eLarge = new AstEmpty(AstMessages.get("demo.empty.carrier"));
        eLarge.setIconSize(120);
        p.add(section(AstMessages.get("demo.empty.size-section"),
                row(null, fixed(eSmall, 220, 150), fixed(eLarge, 220, 150))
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
        // ---- 自定义色（颜色变体展示批）：setColor × 符号默认色 / setHoverColor 悬停色（均非 null）——
        //      主色常态、danger 悬停，语义 token 随主题重建取构建时值 ----
        Theme cbTint = ThemeManager.getCurrent();
        AstCloseButton cbColor = new AstCloseButton();
        cbColor.setColor(cbTint.getPrimary());
        cbColor.setHoverColor(cbTint.getDanger());
        p.add(section(AstMessages.get("demo.closebutton.section"),
                row(null, new AstCloseButton(), new AstCloseButton(32), cbColor,
                    lbl(AstMessages.get("demo.closebutton.color-hint"))),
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

    // ==================== AI 组件族 B5（2026-11-02）：聊天气泡列表 ====================

    /**
     * ChatList 演示页（AI 组件族 B5）：预置一轮历史对话 + AstInput「发送」把输入作为
     * USER 气泡入列 → beginStreaming → EDT Timer 分片 appendStreaming 模拟回复 →
     * endStreaming 换装 Markdown 终渲（append 与 end 同出该 EDT 定时器，同一线程口径
     * 不丢尾片）。定时器走 ShowcaseKit.chatStreamTimer 熄火簿记（页面重建/离页停表）。
     */
    private static JComponent demoChatList() {
        stopChatStreamTimer();
        final AstChatList chat = new AstChatList();
        chat.addMessage(AstChatList.Role.USER, "用三句话介绍一下流式渲染");
        chat.addMessage(AstChatList.Role.ASSISTANT,
                "**流式渲染**指分片到达逐段上屏：\n\n- 降低首字等待\n- 视觉反馈连续\n- 结束换装 Markdown 终渲");
        chat.addMessage(AstChatList.Role.USER, "收到，谢谢！");
        final AstInput input = new AstInput(AstMessages.get("demo.chatlist.placeholder"));
        input.setColumns(22);
        // 模拟回复分片：内联 markdown 语法（endStreaming 终渲后可见粗体/斜体/列表）
        final String[] reply = {
                "收到！流式回复经 **打字机** 逐片上屏，",
                "结束后换装 *Markdown* 终渲：",
                "\n\n- appendStreaming 任意线程可调\n- endStreaming 保留原文可回读"
        };
        AstButton send = trigger(AstMessages.get("demo.chatlist.send"), new Runnable() {
            /** 发送：USER 气泡入列 → 流式模拟（分片与收尾同出本 EDT 定时器）。 */
            public void run() {
                String text = input.getText() == null ? "" : input.getText().trim();
                if (text.isEmpty() || chat.isStreaming()) return;   // 空输入/流式中忽略
                chat.addMessage(AstChatList.Role.USER, text);
                input.setText("");
                chat.beginStreaming();
                stopChatStreamTimer();
                final int[] i = {0};
                ShowcaseKit.chatStreamTimer = new javax.swing.Timer(300, new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) {
                        if (i[0] < reply.length) {
                            chat.appendStreaming(reply[i[0]++]);   // EDT 口径分片
                        } else {
                            stopChatStreamTimer();
                            chat.endStreaming();                   // 同 EDT 口径收尾（不丢尾片）
                        }
                    }
                });
                ShowcaseKit.chatStreamTimer.start();
            }
        });
        javax.swing.JScrollPane sp = new javax.swing.JScrollPane(chat);
        sp.setPreferredSize(new java.awt.Dimension(560, 320));
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.chatlist.section"),
                row(null, sp),
                row(null, input, send)
        ));
        p.add(row(null, lbl(AstMessages.get("demo.chatlist.hint"))));

        // ---- 五件（W15-T2）：scrollToBottom 显式贴底（无视 sticky/autoScroll）；setAutoScroll
        //      贴底跟随开关（默认 true 零变化，距底 40px 阈值带内跟随）；removeLastMessage
        //      删末条（空表 no-op）；setThinking 独立思考行（不占消息计数）；addLinkListener
        //      经助手气泡 relay 收**链接文本**。A5 弱引用纪律：link 回调 client property 强持 ----
        chat.addMessage(AstChatList.Role.ASSISTANT, AstMessages.get("demo.chatlist.w15-link-msg"));
        final JLabel chatLinkEcho = lbl(AstMessages.get("demo.chatlist.w15-link-echo"));
        final java.util.function.Consumer<String> onChatLink = new java.util.function.Consumer<String>() {
            public void accept(String linkText) {
                chatLinkEcho.setText(AstMessages.getFmt("demo.chatlist.w15-link-hit", linkText));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        chat.putClientProperty("demo.a5.chatLink", onChatLink);
        chat.addLinkListener(onChatLink);
        AstButton chatScroll = new AstButton(AstMessages.get("demo.chatlist.w15-scroll"));
        chatScroll.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { chat.scrollToBottom(); }
        });
        AstButton chatRemove = new AstButton(AstMessages.get("demo.chatlist.w15-remove"));
        chatRemove.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { chat.removeLastMessage(); }
        });
        AstButton chatThink = new AstButton(AstMessages.get("demo.chatlist.w15-thinking"));
        chatThink.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                chat.setThinking(!chat.isThinking());   // 思考行独立于消息计数
            }
        });
        final javax.swing.JToggleButton chatAuto = new javax.swing.JToggleButton(
                AstMessages.get("demo.chatlist.w15-auto"), Boolean.valueOf(chat.isAutoScroll()));
        chatAuto.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                chat.setAutoScroll(chatAuto.isSelected());   // false：贴底带内追加不跟随
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.chatlist.w15-tip"),
                row(null, chatScroll, chatAuto, chatRemove, chatThink, chatLinkEcho)
        ));
        return p;
    }
}
