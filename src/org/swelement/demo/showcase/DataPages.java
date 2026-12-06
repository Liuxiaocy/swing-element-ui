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
import org.swelement.ui.AstImage;
import org.swelement.ui.AstInput;
import org.swelement.ui.AstInputNumber;
import org.swelement.ui.AstLineChart;
import org.swelement.composite.AstListPage;
import org.swelement.ui.AstLoading;
import org.swelement.ui.AstMarkdown;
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
 * Showcase「demo.category.data」分类页（agent-ready P2 Task 3 自 ComponentShowcase 拆出）。
 * register() = 原 buildRegistry 内本分类 reg() 调用块原样搬移（注册顺序不变）；
 * 示例工厂方法逐行搬移，面板构造逻辑零改动。
 */
public final class DataPages {
    private DataPages() { }

    /** 注册本分类全部示例条目（顺序 = 原 buildRegistry 内注册顺序）。 */
    public static void register() {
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
        // F6 批（2026-10-26）：图片预览（缩略图 + 点击全屏预览；H1 缺口入册）
        reg(CAT_DATA, "AstImage", AstMessages.get("demo.component.image"), AstMessages.get("demo.keywords.image"),
                new Supplier<JComponent>() { public JComponent get() { return demoImage(); } });

        reg(CAT_DATA, "AstStatistic", AstMessages.get("demo.component.statistic"), AstMessages.get("demo.keywords.statistic"),
                new Supplier<JComponent>() {
                    public JComponent get() { return demoStatistic(); }
                }, CODE_SAMPLE_STATISTIC);
        // AI 组件族 B5（2026-11-02）：markdown 渲染——LLM 回复富文本内容展示件，
        // 语义归数据展示分类（与 AstDescriptions/AstImage 同为内容渲染展示）
        reg(CAT_DATA, "AstMarkdown", AstMessages.get("demo.component.markdown"), AstMessages.get("demo.keywords.markdown"),
                new Supplier<JComponent>() { public JComponent get() { return demoMarkdown(); } });
    }

    // ==================== 示例工厂（每组件一个，展示核心状态） ====================

    /** 图片预览（F6）：代码绘制的样例图两种缩略位（点击开全屏预览——无头自检仅构建不点击）。 */
    private static JComponent demoImage() {
        JPanel p = vstack();
        BufferedImage src = new BufferedImage(240, 160, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = src.createGraphics();
        g.setPaint(new GradientPaint(0, 0, new Color(0x409EFF), 240, 160, new Color(0x67C23A)));
        g.fillRect(0, 0, 240, 160);
        g.setColor(Color.WHITE);
        g.setFont(g.getFont().deriveFont(Font.BOLD, 20f));
        g.drawString("SWING ELEMENT UI", 22, 90);
        g.dispose();
        AstImage thumb = new AstImage(src, 120, 80);    // 缩略位 120×80（保持宽高比居中）
        AstImage wide = new AstImage(src, 240, 160);
        p.add(section(AstMessages.get("demo.image.section"),
                row(null, thumb, wide, lbl(AstMessages.get("demo.image.hint")))
        ));

        // ---- 运行时换图（W10 批次 D）：setImage 按新图宽高重算等比缩放并 revalidate +
        //      repaint（正开着的全屏预览下一帧取到新图）；缩略框是构造契约——首选尺寸
        //      不随图变（120×80 保持，切换后回显自证）。null 抛 IAE（对齐构造器惯例）。
        final BufferedImage alt = new BufferedImage(160, 160, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = alt.createGraphics();
        g2.setPaint(new GradientPaint(0, 0, new Color(0xE6A23C), 0, 160, new Color(0xF56C6C)));
        g2.fillRect(0, 0, 160, 160);
        g2.setColor(Color.WHITE);
        g2.setFont(g2.getFont().deriveFont(Font.BOLD, 20f));
        g2.drawString("ALT VIEW", 18, 88);
        g2.dispose();
        final boolean[] swapped = {false};
        final AstImage w10Img = new AstImage(src, 120, 80);
        final JLabel w10ImgEcho = lbl(AstMessages.getFmt("demo.image.w10-echo",
                Integer.valueOf(w10Img.getPreferredSize().width),
                Integer.valueOf(w10Img.getPreferredSize().height)));
        AstButton w10ImgBtn = new AstButton(AstMessages.get("demo.image.w10-swap"), AstButton.Type.PRIMARY, false);
        w10ImgBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                swapped[0] = !swapped[0];
                w10Img.setImage(swapped[0] ? alt : src);   // 换图：内容按新图等比重算，缩略框不动
                w10ImgEcho.setText(AstMessages.getFmt("demo.image.w10-echo",
                        Integer.valueOf(w10Img.getPreferredSize().width),
                        Integer.valueOf(w10Img.getPreferredSize().height)));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.image.w10-tip"),
                row(null, w10Img, w10ImgBtn, w10ImgEcho)
        ));

        // ---- 多图预览（2026-12-06 查看逻辑优化展示）：setPreviewImages 程序化通道——
        //      打开即画廊：←→ / 屏侧箭头翻页、底部计数条、右上角关闭钮与图外背景点击关闭
        final BufferedImage third = new BufferedImage(180, 120, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gGal = third.createGraphics();
        gGal.setPaint(new GradientPaint(0, 0, new Color(0x909399), 180, 120, new Color(0x303133)));
        gGal.fillRect(0, 0, 180, 120);
        gGal.setColor(Color.WHITE);
        gGal.setFont(gGal.getFont().deriveFont(Font.BOLD, 18f));
        gGal.drawString("GALLERY", 34, 66);
        gGal.dispose();
        AstButton multiBtn = new AstButton(AstMessages.get("demo.image.multi-open"),
                AstButton.Type.PRIMARY, false);
        multiBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                java.util.List<Image> gallery = new java.util.ArrayList<Image>();
                gallery.add(src);
                gallery.add(alt);
                gallery.add(third);
                thumb.setPreviewImages(gallery, 0);   // 程序化通道：调用即开（不受 previewEnabled 影响）
            }
        });
        p.add(section(AstMessages.get("demo.image.multi-section"),
                row(null, multiBtn, lbl(AstMessages.get("demo.image.multi-hint")))
        ));

        // ---- 异步加载状态机（W15-T2）：setSource(URL) 后台 worker 只跑 ImageIO.read、
        //      回填全经 invokeLater 路由（三态回调恒在 EDT）；失败落 errorPlaceholder +
        //      FAILED 回调；慢源返回时代次不匹配即 EDT 丢弃。素材用本地临时文件 URL
        //      （file 协议不触网——坏字节文件演示失败通路）。A5 弱引用纪律：loadListener
        //      经 client property 强持 ----
        final BufferedImage w15Pic = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g3 = w15Pic.createGraphics();
        g3.setPaint(new GradientPaint(0, 0, new Color(0x67C23A), 120, 80, new Color(0x409EFF)));
        g3.fillRect(0, 0, 120, 80);
        g3.dispose();
        final java.net.URL w15Good = toTempPngUrl(w15Pic);
        final java.net.URL w15Bad = toTempBrokenUrl();
        final AstImage w15Img = new AstImage(w15Pic, 160, 100);
        BufferedImage w15Err = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D ge = w15Err.createGraphics();
        ge.setColor(new Color(0xF56C6C));
        ge.fillRect(0, 0, 120, 80);
        ge.dispose();
        w15Img.setErrorPlaceholder(new javax.swing.ImageIcon(w15Err));   // 失败占位
        final JLabel w15State = lbl(AstMessages.getFmt("demo.image.w15-state", w15Img.getLoadState()));
        final java.util.function.Consumer<AstImage.LoadState> onLoad =
                new java.util.function.Consumer<AstImage.LoadState>() {
            public void accept(AstImage.LoadState s) {
                w15State.setText(AstMessages.getFmt("demo.image.w15-state", s));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        w15Img.putClientProperty("demo.a5.imageLoad", onLoad);
        w15Img.addLoadListener(onLoad);
        AstButton w15LoadGood = new AstButton(AstMessages.get("demo.image.w15-good"), AstButton.Type.PRIMARY, false);
        w15LoadGood.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { w15Img.setSource(w15Good); }
        });
        AstButton w15LoadBad = new AstButton(AstMessages.get("demo.image.w15-bad"));
        w15LoadBad.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { w15Img.setSource(w15Bad); }
        });
        final javax.swing.JToggleButton w15Preview = new javax.swing.JToggleButton(
                AstMessages.get("demo.image.w15-preview"), Boolean.valueOf(w15Img.isPreviewEnabled()));
        w15Preview.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Img.setPreviewEnabled(w15Preview.isSelected());   // false 时点击不开预览窗
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.image.w15-tip"),
                row(null, w15Img, w15LoadGood, w15LoadBad, w15Preview, w15State)
        ));

        // ---- 图标模式（demo 补齐）：Icon 构造与 setIcon(Icon) 运行时换装——Icon 栅格化
        //      为 Image 后走 setImage 通道（缩略框 120×80 构造契约不动）；加载失败占位
        //      setErrorPlaceholder(Icon) 的实景见上方 W15 异步加载行（红色占位图）----
        java.awt.Color imgInk = ThemeManager.getCurrent().getTextRegular();
        AstImage iconImg = new AstImage(new AstIcon(AstIcon.Type.CAMERA, imgInk, 64), 120, 80);
        AstImage iconSwap = new AstImage(src, 120, 80);
        iconSwap.setIcon(new AstIcon(AstIcon.Type.FILE, imgInk, 64));   // Icon 通道换装
        p.add(section(AstMessages.get("demo.image.icon-section"),
                row(null, iconImg, iconSwap)
        ));
        return p;
    }
    /** W15-T2 演示素材：BufferedImage → 本地临时 PNG（deleteOnExit）→ file 协议 URL（不触网）。 */
    private static java.net.URL toTempPngUrl(BufferedImage img) {
        try {
            File f = File.createTempFile("w15-demo-img", ".png");
            f.deleteOnExit();
            javax.imageio.ImageIO.write(img, "png", f);
            return f.toURI().toURL();
        } catch (IOException ex) {
            throw new RuntimeException(ex);
        }
    }
    /** W15-T2 演示素材：非图片字节临时文件 URL（ImageIO.read 必失败——加载失败通路演示）。 */
    private static java.net.URL toTempBrokenUrl() {
        try {
            File f = File.createTempFile("w15-demo-bad", ".bin");
            f.deleteOnExit();
            java.io.FileOutputStream out = new java.io.FileOutputStream(f);
            try { out.write("not an image".getBytes("UTF-8")); } finally { out.close(); }
            return f.toURI().toURL();
        } catch (IOException ex) {
            throw new RuntimeException(ex);
        }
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
        // ---- 行/单元格自定义色（颜色变体展示批）：setRowBackground / setCellBackground /
        //      setCellForeground / setRowForeground 各一例。底色配语义 token（格墨由内核对
        //      实效底 composite 派生 AA）；自定义墨为消费方全责——getDangerText() /
        //      ensureContrast(primary, fillBlank, 4.5) 保证对格底 ≥4.5 ----
        Theme tint = ThemeManager.getCurrent();
        AstTable colored = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.col-name"), 150),
                new AstTableColumn(AstMessages.get("demo.table.col-id"), 110, AstTable.Align.CENTER),
                new AstTableColumn(AstMessages.get("demo.table.col-dept"), 180),
        });
        for (int i = 1; i <= 4; i++) {
            colored.addRow(AstMessages.getFmt("demo.table.staff", i), 2000 + i, depts[i % depts.length]);
        }
        colored.setRowBackground(1, tint.getSuccess());   // 整行底色（success 语义高亮）
        colored.setCellBackground(2, 1, tint.getWarning());   // 单格底色（warning）
        colored.setCellForeground(2, 2, tint.getDangerText());   // 单格墨色（danger 文本安全档）
        colored.setRowForeground(3, ElementTheme.ensureContrast(
                tint.getPrimary(), tint.getFillBlank(), 4.5f));   // 整行墨色（主色推到 AA）
        p.add(section(AstMessages.get("demo.table.basic-section"),
                row(null, table),                       // 860 表独占一行（排版审查：表+提示同排撑宽 1227 出横向滚动）
                row(null, lbl(AstMessages.get("demo.table.basic-hint"))),
                row(null, colored),
                row(null, lbl(AstMessages.get("demo.table.color-hint")))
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
        final AstTable.PasteListener onPaste = new AstTable.PasteListener() {
            public void onPasted(int rowCount, int colCount, int firstRow, int lastRow) {
                pasteEcho.setText(AstMessages.getFmt("demo.table.pasted", rowCount, colCount, firstRow, lastRow));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        edit.putClientProperty("demo.a5.pasteEcho", onPaste);
        edit.addPasteListener(onPaste);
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
        final java.util.function.Consumer<Integer> onRowDbl = new java.util.function.Consumer<Integer>() {
            public void accept(Integer row) {
                if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                        AstMessages.get("demo.advint.dbl-prefix") + "行 " + row);
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        advTbl.putClientProperty("demo.a5.rowDbl", onRowDbl);
        advTbl.addRowDoubleClickListener(onRowDbl);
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

        // ---- W14-T3 实景（树形门面三委托）：setRowExpanded/expandAll/collapseAll——门面
        //      委托模型 treeExpanded 系统（与 C7 详情行两套状态各归各；越界 IAE）----
        AstTableColumn[] w14Cols = {
                new AstTableColumn(AstMessages.get("demo.table.w14-col-item"), 160),
                new AstTableColumn(AstMessages.get("demo.table.w14-col-qty"), 90, AstTable.Align.RIGHT)};
        AstTableModel w14Model = new AstTableModel(Arrays.asList(w14Cols));
        int w14Root = w14Model.addRow(-1, new Object[]{AstMessages.get("demo.table.w14-root"), Integer.valueOf(1)});
        w14Model.addRow(w14Root, new Object[]{AstMessages.get("demo.table.w14-child-a"), Integer.valueOf(2)});
        w14Model.addRow(w14Root, new Object[]{AstMessages.get("demo.table.w14-child-b"), Integer.valueOf(1)});
        final AstTable w14Tree = new AstTable(w14Model);   // 默认全收起（视图 = 根集）
        AstButton w14Expand = new AstButton(AstMessages.get("demo.table.w14-expand"));
        w14Expand.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { w14Tree.expandAll(); }
        });
        AstButton w14Collapse = new AstButton(AstMessages.get("demo.table.w14-collapse"));
        w14Collapse.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { w14Tree.collapseAll(); }
        });
        AstButton w14One = new AstButton(AstMessages.get("demo.table.w14-one"));
        w14One.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { w14Tree.setRowExpanded(0, true); }
        });
        p.add(section(AstMessages.get("demo.table.w14-tree-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.table.w14-tree-tip"),
                        row(null, fixed(w14Tree, 300, 150), w14Expand, w14Collapse, w14One))
        ));

        // ---- W14-T3 实景（平表定位插行）：insertRow(位, values...)——先校验后收口+raw 键控
        //      状态平移（编辑中收口/撤销栈/底色墨全平移；树模式 IAE 拒绝——平表专用）；
        //      排序/筛选激活下落「视图位」（与 addRow 同管道自动成立）----
        final AstTable w14Flat = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("demo.table.w14-col-item"), 160),
                new AstTableColumn(AstMessages.get("demo.table.w14-col-qty"), 90, AstTable.Align.RIGHT)});
        w14Flat.addRow(AstMessages.get("demo.table.w14-row-1"), Integer.valueOf(10));
        w14Flat.addRow(AstMessages.get("demo.table.w14-row-2"), Integer.valueOf(30));
        AstButton w14Insert = new AstButton(AstMessages.get("demo.table.w14-insert"));
        w14Insert.addActionListener(new java.awt.event.ActionListener() {
            private boolean alt;
            public void actionPerformed(java.awt.event.ActionEvent e) {
                alt = !alt;
                w14Flat.insertRow(1, AstMessages.get(alt
                        ? "demo.table.w14-new-a" : "demo.table.w14-new-b"), Integer.valueOf(20));
            }
        });
        p.add(section(AstMessages.get("demo.table.w14-insert-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.table.w14-insert-tip"),
                        row(null, fixed(w14Flat, 300, 130), w14Insert))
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

        // ---- 运行时 setColumns（W10 批次 D）：条目数据不动，排布/列槽等分/首选宽按
        //      新列数在下一次布局现算（无重建）；既有 span 超列数时按列数钳制为满行宽
        //      ——「备注」span 3 在 2 列下占满整行。
        final AstDescriptions w10Desc = new AstDescriptions(3);
        w10Desc.setTitle(AstMessages.getFmt("demo.descriptions.wo", "WO-2609-018"));
        w10Desc.addItem(AstMessages.get("demo.common.product"), AstMessages.get("demo.product.gearbox-housing"));
        w10Desc.addItem(AstMessages.get("demo.descriptions.label-line"), AstMessages.get("demo.line.s2-cylinder"));
        w10Desc.addItem(AstMessages.get("demo.descriptions.label-status"), AstMessages.get("demo.status.processing"));
        w10Desc.addItem(AstMessages.get("demo.descriptions.label-owner"), AstMessages.get("demo.person.chen"));
        w10Desc.addItem(AstMessages.get("demo.descriptions.label-remark"), AstMessages.get("demo.descriptions.remark"), 3);
        final JLabel w10DescEcho = lbl(AstMessages.getFmt("demo.descriptions.w10-echo", 3));
        final int[] w10Cols = {3};
        AstButton w10DescBtn = new AstButton(AstMessages.get("demo.descriptions.w10-toggle"), AstButton.Type.PRIMARY, false);
        w10DescBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w10Cols[0] = w10Cols[0] == 3 ? 2 : (w10Cols[0] == 2 ? 4 : 3);   // 3 → 2 → 4 循环
                w10Desc.setColumns(w10Cols[0]);
                w10DescEcho.setText(AstMessages.getFmt("demo.descriptions.w10-echo", w10Desc.getColumns()));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.descriptions.w10-tip"),
                row(null, w10Desc, w10DescBtn, w10DescEcho)   // 不钉高：列数切换后行数随首选自然增减
        ));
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
        // 整体禁用实例（demo 补齐，W13-T4 级联契约）：setEnabled(false) 面板内上传钮/拖拽全拦截
        AstUpload uploadDis = new AstUpload();
        uploadDis.setEnabled(false);
        p.add(row(null, fixed(upload, 440, 200), fixed(uploadDis, 220, 200),
                lbl(AstMessages.get("demo.common.disabled"))));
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
        // ---- W13-T4 交付面：onRemoved 移除回调（推翻「移除不触发」——行内 × 与程序
        //      remove(Item) 双路同源；UPLOADING/已移除等静默路径不通知）+ RejectReason
        //      拒绝归因（addFiles 超限 OVER_LIMIT / acceptFilter 滤除 FILTERED_OUT——
        //      点「再添加示例文件」超限或「类型过滤演示」滤除即见）+ addUploadedItem
        //      合成回显（登记即 SUCCESS、绕过 dispatch——不触发 handler 与 onChanged）----
        final JLabel w13UplEcho = lbl(AstMessages.get("demo.upload.w13-init"));
        final AstUpload.Listener w13Removed = new AstUpload.Listener() {
            public void onChanged(AstUpload.Item item) { /* 移除监听只关心 onRemoved */ }
            public void onRemoved(AstUpload.Item item) {
                w13UplEcho.setText(AstMessages.getFmt("demo.upload.w13-removed", item.getName()));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 demoMentions）
        upload.putClientProperty("demo.a5.w13Removed", w13Removed);
        upload.addRemoveListener(w13Removed);
        final java.util.function.BiConsumer<File, AstUpload.RejectReason> onW13Reject =
                new java.util.function.BiConsumer<File, AstUpload.RejectReason>() {
            public void accept(File f, AstUpload.RejectReason reason) {
                w13UplEcho.setText(AstMessages.getFmt("demo.upload.w13-reject",
                        f.getName(), reason.name()));
            }
        };
        upload.putClientProperty("demo.a5.w13Reject", onW13Reject);
        upload.addRejectListener(onW13Reject);
        AstButton w13EchoBtn = new AstButton(AstMessages.get("demo.upload.w13-echo-btn"));
        w13EchoBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) {
                upload.addUploadedItem(AstMessages.getFmt("demo.upload.w13-echo-name",
                        System.currentTimeMillis() % 1000), 128 * 1024);
                // 合成条目绕过 dispatch（onChanged 不触发）——计数经拉取口对账
                w13UplEcho.setText(AstMessages.getFmt("demo.upload.w13-echo-done",
                        Integer.valueOf(upload.getFileCount())));
            }
        });
        p.add(row(AstMessages.get("demo.upload.w13-row-label"), w13EchoBtn, w13UplEcho));
        p.add(row(null, lblWrap(AstMessages.get("demo.upload.w13-hint"))));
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
        // ---- 版本容量查询（W16-T4）：requiredVersion(content, ecLevel) EC 入签名——版本
        //      容量依赖纠错档+模式；与 canEncode（恒按最宽 L 档判定）的口径差实景：
        //      同 2953 字节内容（v40-L 满载，自检同款样本）L 档恰容 v40、M 档超容量 −1
        //      而 canEncode 仍 true——三态对照（W16-T5 评审勘误：原 280B·M 实容 v12
        //      非 −1，教学意图落空）。
        //      回显值构建期真跑查询（非写死文案） ----
        final String urlContent = "https://mes.example.com/lot/LOT-2609-118";
        final StringBuilder fullLoad = new StringBuilder();
        for (int i = 0; i < 2953; i++) fullLoad.append('x');   // 2953 字节纯小写（字节模式·v40-L 满载）
        JLabel verEcho = lbl(AstMessages.getFmt("demo.qrcode.w16-echo",
                Integer.valueOf(AstQrCode.requiredVersion(urlContent, 1)),          // M
                Integer.valueOf(AstQrCode.requiredVersion("SN-20261007-001", 3)),   // H
                Integer.valueOf(AstQrCode.requiredVersion(fullLoad.toString(), 1)))); // M：2953B 超 v40-M → −1
        p.add(row(null, verEcho, lbl(AstMessages.get("demo.qrcode.hint"))));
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

        // ---- addChangeListener 展开回显（demo 补齐批 3）：Consumer<int[]> 接收
        //     当前全部展开项索引（非增量事件），展开/收起均以全量数组通知。
        final AstCollapse watched = collapseDemo(false, 300);
        watched.addItem(AstMessages.get("demo.collapse.shift-a"), lbl(AstMessages.get("demo.collapse.shift-a-body")));
        watched.addItem(AstMessages.get("demo.collapse.shift-b"), lbl(AstMessages.get("demo.collapse.shift-b-body")));
        watched.addItem(AstMessages.get("demo.collapse.handover"), lbl(AstMessages.get("demo.collapse.handover-body")));
        watched.expand(0);
        final JLabel colEcho = lbl(AstMessages.get("demo.collapse.echo-init"));
        final java.util.function.Consumer<int[]> onCollapse = new java.util.function.Consumer<int[]>() {
            public void accept(int[] open) {
                colEcho.setText(AstMessages.getFmt("demo.collapse.echo", Arrays.toString(open)));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        watched.putClientProperty("demo.a5.collapseEcho", onCollapse);
        watched.addChangeListener(onCollapse);
        p.add(section(AstMessages.get("demo.collapse.change-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.collapse.change-tip"),
                    row(null, watched, colEcho))
        ));

        // ---- 运行时项变更（W10 批次 D）：removeItem 摘组——展开状态随项本体走（isOpen
        //      按新序自然重映射，点击标题 toggle 正确索引）；程序性结构变更不发 change
        //      事件（与选中钳制同口径），展开集回显按需主动读 getOpenIndices()。
        final AstCollapse w10Col = collapseDemo(false, 300);
        w10Col.addItem(AstMessages.get("demo.collapse.shift-a"), lbl(AstMessages.get("demo.collapse.shift-a-body")));
        w10Col.addItem(AstMessages.get("demo.collapse.shift-b"), lbl(AstMessages.get("demo.collapse.shift-b-body")));
        w10Col.addItem(AstMessages.get("demo.collapse.handover"), lbl(AstMessages.get("demo.collapse.handover-body")));
        w10Col.expand(1);
        final JLabel w10ColEcho = lbl(AstMessages.getFmt("demo.collapse.w10-echo",
                3, Arrays.toString(new int[]{1})));
        AstButton w10ColRemove = new AstButton(AstMessages.get("demo.collapse.w10-remove"), AstButton.Type.PRIMARY, false);
        w10ColRemove.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (w10Col.getItemCount() == 0) return;
                w10Col.removeItem(0);   // 删首组：其后各组的展开语义按新序整体左移一位
                w10ColEcho.setText(AstMessages.getFmt("demo.collapse.w10-echo",
                        w10Col.getItemCount(), Arrays.toString(w10Col.getOpenIndices())));
            }
        });
        AstButton w10ColClear = new AstButton(AstMessages.get("demo.collapse.w10-clear"), AstButton.Type.DEFAULT, false);
        w10ColClear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w10Col.clearItems();
                w10ColEcho.setText(AstMessages.getFmt("demo.collapse.w10-echo",
                        w10Col.getItemCount(), Arrays.toString(w10Col.getOpenIndices())));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.collapse.w10-tip"),
                row(null, w10Col, w10ColRemove, w10ColClear, w10ColEcho)
        ));

        // ---- 懒加载单项重测（W15-T1）：refreshItem(位) 按内容现测项高（项高构造期定格，
        //      异步装回内容的场景装完后调用一次即可；与构造同式钳 40 下限；越界 IOOBE）----
        final AstCollapse w15Col = collapseDemo(false, 300);
        final JPanel w15Lazy = new JPanel(new GridLayout(0, 1, 0, 2));
        w15Lazy.setOpaque(false);
        w15Lazy.add(lbl(AstMessages.get("demo.collapse.w15-placeholder")));
        w15Col.addItem(AstMessages.get("demo.collapse.w15-title"), w15Lazy);
        w15Col.expand(0);
        AstButton w15Load = new AstButton(AstMessages.get("demo.collapse.w15-load"), AstButton.Type.PRIMARY, false);
        w15Load.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Lazy.add(lbl(AstMessages.get("demo.collapse.w15-line-a")));
                w15Lazy.add(lbl(AstMessages.get("demo.collapse.w15-line-b")));
                w15Col.refreshItem(0);   // 内容装回后重测——项高按新内容增长
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.collapse.w15-tip"),
                row(null, w15Col, w15Load)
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
        // ---- 幻灯片点击回调（W6 批次 B）：addSlideClickListener——左键无拖拽且落点在
        //      幻灯片主体（非箭头手势边带、非指示点带）时回调当前张序；既有手势语义优先 ----
        final JLabel slideEcho = lbl(AstMessages.get("demo.carousel.click-echo-init"));
        final java.util.function.Consumer<Integer> onSlideClick = new java.util.function.Consumer<Integer>() {
            public void accept(Integer slide) {
                slideEcho.setText(AstMessages.getFmt("demo.carousel.click-echo", slide));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        car.putClientProperty("demo.a5.carouselSlideClick", onSlideClick);
        car.addSlideClickListener(onSlideClick);
        // W10 运行时参数景改用 setHeight 定高（200）——不再 fixed() 钉首选尺寸：
        // 显式 setPreferredSize 优先于 setHeight 的首选/最小推导，钉了按钮就调不动高度。
        car.setHeight(200);
        p.add(section(AstMessages.get("demo.carousel.section"),
                row(null, car),
                ShowcaseSections.interactionArea(AstMessages.get("demo.carousel.tip"),
                    row(null, autoplay, lbl(AstMessages.get("demo.carousel.autoplay-label")), carEcho),
                    row(null, slideEcho))
        ));

        // ---- 运行时参数与幻灯片变更（W10 批次 D）：setInterval 自动播放中重臂（停表再
        //      起，节奏自此刻重计；autoplay 关闭时只记录，下次起表生效）/ setHeight 首选
        //      与最小尺寸随之（宽仍 480）/ addSlide·removeSlide 张序钳制；空列表空态下
        //      next/prev 无操作、goTo 抛 IOOBE，addSlide 后当前张归 0 恢复。
        final JLabel w10CarEcho = lbl(AstMessages.getFmt("demo.carousel.w10-echo",
                car.getSlideCount(), car.getCurrent(), Integer.valueOf(car.getInterval())));
        final boolean[] fast = {false};
        AstButton w10IntervalBtn = new AstButton(AstMessages.get("demo.carousel.w10-interval"), AstButton.Type.PRIMARY, false);
        w10IntervalBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                fast[0] = !fast[0];
                car.setInterval(fast[0] ? 1000 : 3000);   // 计时器在跑则重臂（悬停暂停语义不变）
                w10CarEcho.setText(AstMessages.getFmt("demo.carousel.w10-echo",
                        car.getSlideCount(), car.getCurrent(), Integer.valueOf(car.getInterval())));
            }
        });
        final boolean[] tall = {false};
        AstButton w10HeightBtn = new AstButton(AstMessages.get("demo.carousel.w10-height"), AstButton.Type.DEFAULT, false);
        w10HeightBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                tall[0] = !tall[0];
                car.setHeight(tall[0] ? 320 : 200);   // 首选/最小高度随之 revalidate（宽仍 480）
                w10CarEcho.setText(AstMessages.getFmt("demo.carousel.w10-echo",
                        car.getSlideCount(), car.getCurrent(), Integer.valueOf(car.getInterval())));
            }
        });
        AstButton w10AddBtn = new AstButton(AstMessages.get("demo.carousel.w10-add"), AstButton.Type.DEFAULT, false);
        w10AddBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                car.addSlide(w10SlidePainter(car.getSlideCount() + 1));   // 末尾追加，当前张不变
                w10CarEcho.setText(AstMessages.getFmt("demo.carousel.w10-echo",
                        car.getSlideCount(), car.getCurrent(), Integer.valueOf(car.getInterval())));
            }
        });
        AstButton w10RemoveBtn = new AstButton(AstMessages.get("demo.carousel.w10-remove"), AstButton.Type.DEFAULT, false);
        w10RemoveBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (car.getSlideCount() == 0) return;    // 空态：next/prev 无操作、goTo IOOBE
                car.removeSlide(car.getSlideCount() - 1); // 移除末张；删空进入空态（当前 -1）
                w10CarEcho.setText(AstMessages.getFmt("demo.carousel.w10-echo",
                        car.getSlideCount(), car.getCurrent(), Integer.valueOf(car.getInterval())));
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.carousel.w10-tip"),
                row(null, w10IntervalBtn, w10HeightBtn, w10AddBtn, w10RemoveBtn, w10CarEcho)
        ));

        // ---- 切换回调（W11-T3）：addChangeListener(BiConsumer<Integer,Integer>)——五路
        //      （←/→ 键、指示点、聚焦滚轮、自动播放、程序 next/prev/goTo）全经 goTo 单通道，
        //      切换即回调 (旧张, 新张)；结构变更（增删/整体替换）不派发。----
        final JLabel changeEcho = lbl(AstMessages.get("demo.carousel.change-init"));
        final java.util.function.BiConsumer<Integer, Integer> onSlideChange =
                new java.util.function.BiConsumer<Integer, Integer>() {
                    public void accept(Integer o, Integer n) {
                        changeEcho.setText(AstMessages.getFmt("demo.carousel.change-echo", o, n));
                    }
                };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        car.putClientProperty("demo.a5.carouselChange", onSlideChange);
        car.addChangeListener(onSlideChange);
        p.add(section(AstMessages.get("demo.carousel.change-title"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.carousel.change-hint"),
                        row(null, changeEcho))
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
    /** W10 走马灯追加景 painter：固定深墨字 + 序号（与页内三张同款绘制/对比度口径）。 */
    private static AstCarousel.SlidePainter w10SlidePainter(final int idx) {
        final Color bg = new Color(0x909399);   // Element info 灰
        final Color ink = new Color(0x303133);  // 与页内三张同一固定深墨（AA 断言自证）
        ElementTheme.assertContrast(ink, bg, "W10 Slide " + idx);
        return new AstCarousel.SlidePainter() {
            public void paint(Graphics2D g, int w, int h) {
                g.setColor(bg);
                g.fillRect(0, 0, w, h);
                g.setColor(ink);
                g.setFont(ThemeManager.getCurrent().getFontLarge().deriveFont(Font.BOLD));
                g.drawString("Slide " + idx, 32, h / 2 + 8);
            }
        };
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
        // ---- 条目点击回调（W6 批次 B）：addItemClickListener——左键无拖拽（<4px）且命中
        //      项带时回调条目序（items 列表下标，与 hover 行命中同几何）；行间空隙不派发 ----
        final JLabel tlEcho = lbl(AstMessages.get("demo.timeline.click-echo-init"));
        final java.util.function.Consumer<Integer> onTlItemClick = new java.util.function.Consumer<Integer>() {
            public void accept(Integer index) {
                tlEcho.setText(AstMessages.getFmt("demo.timeline.click-echo", index));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        tl.putClientProperty("demo.a5.timelineItemClick", onTlItemClick);
        tl.addItemClickListener(onTlItemClick);
        p.add(section(AstMessages.get("demo.timeline.section"),
                row(null, fixed(tl, 360, 240)),
                ShowcaseSections.interactionArea(AstMessages.get("demo.timeline.click-echo-init"), tlEcho)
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

        // ---- 单项更新与清空（W15-T1）：setItem(位, 新项) 只换槽位不整表重建（高按 token
        //      重算）；clearItems() 全清；setItems(空表) 契约变化——原「空表 IAE」放开为
        //      等效 clearItems（行为变化，随 W15 CHANGELOG 声明）；构造器仍要求非空起步 ----
        final List<AstTimeline.Item> w15Seed = new ArrayList<AstTimeline.Item>();
        w15Seed.add(new AstTimeline.Item("09:00", AstMessages.get("demo.timeline.w15-a"), AstTimeline.Type.PRIMARY));
        w15Seed.add(new AstTimeline.Item("10:30", AstMessages.get("demo.timeline.w15-b"), AstTimeline.Type.SUCCESS));
        w15Seed.add(new AstTimeline.Item("11:45", AstMessages.get("demo.timeline.w15-c"), AstTimeline.Type.INFO));
        final AstTimeline w15Tl = new AstTimeline(w15Seed);
        final JLabel w15TlEcho = lbl(AstMessages.getFmt("demo.timeline.w15-echo", Integer.valueOf(3)));
        AstButton w15Update = new AstButton(AstMessages.get("demo.timeline.w15-update"), AstButton.Type.PRIMARY, false);
        w15Update.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (w15Tl.getItemCount() == 0) return;
                w15Tl.setItem(1, new AstTimeline.Item("10:32",
                        AstMessages.get("demo.timeline.w15-updated"), AstTimeline.Type.WARNING));   // 单项替换
                w15TlEcho.setText(AstMessages.getFmt("demo.timeline.w15-echo", Integer.valueOf(w15Tl.getItemCount())));
            }
        });
        AstButton w15Clear = new AstButton(AstMessages.get("demo.timeline.w15-clear"));
        w15Clear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Tl.clearItems();   // 全清：首选高 0，addItem/setItems 可重建
                w15TlEcho.setText(AstMessages.getFmt("demo.timeline.w15-echo", Integer.valueOf(w15Tl.getItemCount())));
            }
        });
        AstButton w15Empty = new AstButton(AstMessages.get("demo.timeline.w15-empty"));
        w15Empty.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Tl.setItems(new ArrayList<AstTimeline.Item>());   // 空表容空（契约变化）——不抛，等效清空
                w15TlEcho.setText(AstMessages.getFmt("demo.timeline.w15-echo", Integer.valueOf(w15Tl.getItemCount())));
            }
        });
        AstButton w15Restore = new AstButton(AstMessages.get("demo.timeline.w15-restore"));
        w15Restore.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Tl.setItems(new ArrayList<AstTimeline.Item>(w15Seed));   // 非空恢复原语义
                w15TlEcho.setText(AstMessages.getFmt("demo.timeline.w15-echo", Integer.valueOf(w15Tl.getItemCount())));
            }
        });
        p.add(section(AstMessages.get("demo.timeline.w15-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.timeline.w15-tip"),
                        row(null, fixed(w15Tl, 300, 220), w15Update, w15Clear, w15Empty, w15Restore, w15TlEcho))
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
        final AstTree.TreeNode data = new AstTree.TreeNode(AstMessages.get("demo.tree.data"));
        data.addChild(new AstTree.TreeNode("AstTable"));
        data.addChild(new AstTree.TreeNode("AstTree"));
        root.addChild(basic);
        root.addChild(data);
        final AstTree tree = new AstTree(root);
        tree.expandAll();
        // ---- 节点自定义色（颜色变体展示批）：setNodeColor(节点, 色) 走 B1 前置色点同通道渲染，
        //      文字墨对实际行底派生 AA（消费方选色无需自保对比度）；null = 清除该节点设置 ----
        tree.setNodeColor(basic, ThemeManager.getCurrent().getWarning());
        tree.setNodeColor(data, ThemeManager.getCurrent().getSuccess());
        // ---- 运行时增量增删（W7 批次 B）：appendChild(父, 子)/removeNode(节点)——模型变更
        //      直接触发扁平行重建，不必再 setRoot(同根) 绕路；兄弟节点的展开/选中态按
        //      节点身份保留（栈式进出：先增的后删）----
        final java.util.List<AstTree.TreeNode> addedNodes = new java.util.ArrayList<AstTree.TreeNode>();
        final AstButton addBtn = new AstButton(AstMessages.get("demo.tree.add-btn"));
        addBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstTree.TreeNode n = new AstTree.TreeNode("AstChart-" + (addedNodes.size() + 1));
                tree.appendChild(data, n);   // 展开父下新子即时可见
                addedNodes.add(n);
            }
        });
        final AstButton removeBtn = new AstButton(AstMessages.get("demo.tree.remove-btn"));
        removeBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!addedNodes.isEmpty()) {
                    tree.removeNode(addedNodes.remove(addedNodes.size() - 1));   // 含子树移除
                }
            }
        });
        p.add(section(AstMessages.get("demo.tree.section"),
                row(null, fixed(tree, 280, 220)),
                row(AstMessages.get("demo.common.ops"), addBtn, removeBtn),
                row(null, disTree(), lbl(AstMessages.get("demo.common.disabled"))),
                row(null, lbl(AstMessages.get("demo.tree.node-color-hint")))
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
        final java.util.function.Consumer<AstTree.TreeNode> onNodeDbl = new java.util.function.Consumer<AstTree.TreeNode>() {
            public void accept(AstTree.TreeNode n) {
                if (frame != null) AstMessage.show(frame, AstMessage.MessageType.INFO,
                        AstMessages.get("demo.advint.dbl-prefix") + n.label);
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        advTree.putClientProperty("demo.a5.nodeDbl", onNodeDbl);
        advTree.addNodeDoubleClickListener(onNodeDbl);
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

        // ---- W14-T3 实景（搜索过滤）：filter(关键字) 命中路径自动展开呈现（不改节点 expanded
        //      字段——清除后按既有展开态恢复）；setFilter(谓词) 同管道；filter("")/setFilter(null)
        //      清除全量恢复；无命中 → 零可见行 ----
        final AstTree w14Tree = new AstTree(treeSampleRoot());
        w14Tree.expandAll();
        final AstInput w14FilterIn = new AstInput(AstMessages.get("demo.tree.w14-ph"));
        w14FilterIn.setColumns(12);
        final JLabel treeFilterEcho = lbl(" ");
        AstButton w14FilterGo = new AstButton(AstMessages.get("demo.tree.w14-filter"));
        w14FilterGo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14Tree.filter(w14FilterIn.getText());   // 命中路径自动展开（呈现层，不改字段）
                treeFilterEcho.setText(AstMessages.getFmt("demo.tree.w14-echo", w14FilterIn.getText()));
            }
        });
        AstButton w14FilterClear = new AstButton(AstMessages.get("demo.tree.w14-clear"));
        w14FilterClear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w14Tree.filter("");   // 清除 → 全量恢复（按既有展开态）
                w14FilterIn.setText("");
                treeFilterEcho.setText(AstMessages.get("demo.tree.w14-cleared"));
            }
        });
        p.add(section(AstMessages.get("demo.tree.w14-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.tree.w14-tip"),
                        row(null, fixed(w14Tree, 280, 180), w14FilterIn, w14FilterGo, w14FilterClear, treeFilterEcho))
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
    /**
     * 整树禁用实例（demo 补齐）：setEnabled(false) 全树行静默、点击/展开/勾选全拦截。
     * 行级禁用谓词 setRowDisabledPredicate 为包内可见 API（供 AstTreeSelect 弹层用），
     * demo 页不作展示。
     */
    private static JComponent disTree() {
        AstTree dis = new AstTree(treeSampleRoot());
        dis.expandAll();
        dis.setEnabled(false);
        return fixed(dis, 240, 180);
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

        // ---- 静态色变体矩阵（颜色变体展示批）：六实例并排一眼对照——默认派生 / setStatus
        //      三语义态 / setColor 单色 / setColorStops 渐变；显式覆盖优先级 stops > color >
        //      状态色 > 主题派生（与下方 W15 交互区的按钮循环切换互补，静态各占一槽）----
        AstProgress cDef = new AstProgress(70);
        cDef.setShowText(true);
        AstProgress cOk = new AstProgress(100);
        cOk.setShowText(true);
        cOk.setStatus(AstProgress.Status.SUCCESS);
        AstProgress cWarn = new AstProgress(80);
        cWarn.setShowText(true);
        cWarn.setStatus(AstProgress.Status.WARNING);
        AstProgress cErr = new AstProgress(45);
        cErr.setShowText(true);
        cErr.setStatus(AstProgress.Status.EXCEPTION);
        AstProgress cCustom = new AstProgress(60);
        cCustom.setShowText(true);
        cCustom.setColor(new Color(0x9254DE));
        LinkedHashMap<Float, Color> gradStops = new LinkedHashMap<Float, Color>();
        gradStops.put(Float.valueOf(0f), new Color(0x409EFF));
        gradStops.put(Float.valueOf(1f), new Color(0x9254DE));
        AstProgress cGrad = new AstProgress(88);
        cGrad.setShowText(true);
        cGrad.setColorStops(gradStops);
        p.add(section(AstMessages.get("demo.progress.color-section"),
                row(null, fixed(cDef, 200, 20), fixed(cOk, 200, 20), fixed(cWarn, 200, 20)),
                row(null, fixed(cErr, 200, 20), fixed(cCustom, 200, 20), fixed(cGrad, 200, 20)),
                row(null, lbl(AstMessages.get("demo.progress.color-hint")))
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

        // ---- 显式覆盖四件（W15-T4）：setColor/setColorStops 显式覆盖优先于主题派生（跨主题
        //      切换持续优先、null 清除回落）；优先级 stops > color > 派生（渐变最具体）；
        //      setStrokeWidth 描边宽（默认 6 == 既有写死值零变化）；setFormat 文案槽
        //      （IntFunction 全责，null 回落内建「66%」）----
        final AstProgress w15Bar = new AstProgress(66);
        w15Bar.setShowText(true);
        final int[] w15Style = {0};
        AstButton w15StyleBtn = new AstButton(AstMessages.get("demo.progress.w15-style"), AstButton.Type.PRIMARY, false);
        w15StyleBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Style[0] = (w15Style[0] + 1) % 3;   // 默认派生 → 显式色 → 渐变循环
                if (w15Style[0] == 1) {
                    w15Bar.setColorStops(null);
                    w15Bar.setColor(new Color(0x9B59B6));             // 显式色优先于派生
                } else if (w15Style[0] == 2) {
                    java.util.Map<Float, Color> stops = new LinkedHashMap<Float, Color>();
                    stops.put(Float.valueOf(0f), new Color(0xF56C6C));
                    stops.put(Float.valueOf(1f), new Color(0x409EFF));
                    w15Bar.setColorStops(stops);                      // 渐变优先级最高
                } else {
                    w15Bar.setColor(null);                            // 逐级 null 回落主题派生
                }
            }
        });
        final boolean[] w15Thick = {false};
        AstButton w15StrokeBtn = new AstButton(AstMessages.get("demo.progress.w15-stroke"));
        w15StrokeBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Thick[0] = !w15Thick[0];
                w15Bar.setStrokeWidth(w15Thick[0] ? 12 : 6);
            }
        });
        final boolean[] w15Fmt = {false};
        AstButton w15FmtBtn = new AstButton(AstMessages.get("demo.progress.w15-format"));
        w15FmtBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Fmt[0] = !w15Fmt[0];
                w15Bar.setFormat(w15Fmt[0]
                        ? new java.util.function.IntFunction<String>() {
                            public String apply(int v) { return "DEV-" + v; }   // 文案全责
                        }
                        : null);                                      // null 回落内建
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.progress.w15-tip"),
                row(null, fixed(w15Bar, 280, 22), w15StyleBtn, w15StrokeBtn, w15FmtBtn)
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

        // ---- 文本开关与状态语义色（W15-T4）：setShowText 环心文字开关（默认 false 零变化）；
        //      setStatus(SUCCESS/EXCEPTION) 语义 token 派生弧色（对比度派生与主色同公式、
        //      双主题 ≥3:1）；setStatus(null) 回落主色派生；setFormat 文案槽 ----
        final AstCircularProgress w15Circ = new AstCircularProgress();
        w15Circ.setValue(62);
        w15Circ.setDiameter(72);
        final boolean[] w15Show = {false};
        AstButton w15ShowBtn = new AstButton(AstMessages.get("demo.circular.w15-show"), AstButton.Type.PRIMARY, false);
        w15ShowBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Show[0] = !w15Show[0];
                w15Circ.setShowText(w15Show[0]);   // 环心文字（内建「62%」）
            }
        });
        AstButton w15Ok = new AstButton(AstMessages.get("demo.circular.w15-success"));
        w15Ok.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Circ.setStatus(AstCircularProgress.Status.SUCCESS);
            }
        });
        AstButton w15Bad = new AstButton(AstMessages.get("demo.circular.w15-exception"));
        w15Bad.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Circ.setStatus(AstCircularProgress.Status.EXCEPTION);
            }
        });
        AstButton w15Revert = new AstButton(AstMessages.get("demo.circular.w15-revert"));
        w15Revert.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Circ.setStatus(null);   // 回落主色派生
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.circular.w15-tip"),
                row(null, w15Circ, w15ShowBtn, w15Ok, w15Bad, w15Revert)
        ));

        // ---- 语义状态色静态行（颜色变体展示批）：三环并排——默认主色派生 / setStatus(SUCCESS) /
        //      setStatus(EXCEPTION)；环心文字开（内建百分比）静态对照，null 回落见上方交互区 ----
        AstCircularProgress sDef = new AstCircularProgress();
        sDef.setValue(70);
        sDef.setDiameter(72);
        sDef.setShowText(true);
        AstCircularProgress sOk = new AstCircularProgress();
        sOk.setValue(100);
        sOk.setDiameter(72);
        sOk.setShowText(true);
        sOk.setStatus(AstCircularProgress.Status.SUCCESS);
        AstCircularProgress sErr = new AstCircularProgress();
        sErr.setValue(40);
        sErr.setDiameter(72);
        sErr.setShowText(true);
        sErr.setStatus(AstCircularProgress.Status.EXCEPTION);
        p.add(section(AstMessages.get("demo.circular-progress.status-section"),
                row(null, sDef, sOk, sErr, lbl(AstMessages.get("demo.circular.status-hint")))
        ));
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

        // ---- 倒计时三件（W15-T1）：startCountdown(秒)——整数秒起步递减（javax.swing.Timer
        //      每秒一拍经 setValue 通道滚动入格）；stopCountdown 中途停冻结值不触发回调；
        //      setOnFinish 单槽回调至 0 恰一次（重复 start 停旧表按新秒重起步）。
        //      A5 弱引用纪律：finish 回调经 client property 强持 ----
        final AstStatistic w15Countdown = new AstStatistic(AstMessages.get("demo.statistic.w15-label"), 5);
        final JLabel w15CdEcho = lbl(AstMessages.get("demo.statistic.w15-idle"));
        final Runnable w15OnFinish = new Runnable() {
            public void run() { w15CdEcho.setText(AstMessages.get("demo.statistic.w15-finish")); }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        w15Countdown.putClientProperty("demo.a5.statisticFinish", w15OnFinish);
        w15Countdown.setOnFinish(w15OnFinish);
        AstButton w15CdStart = new AstButton(AstMessages.get("demo.statistic.w15-start"), AstButton.Type.PRIMARY, false);
        w15CdStart.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15CdEcho.setText(AstMessages.get("demo.statistic.w15-running"));
                w15Countdown.startCountdown(5);   // 秒起步=5，每秒递减
            }
        });
        AstButton w15CdStop = new AstButton(AstMessages.get("demo.statistic.w15-stop"));
        w15CdStop.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                w15Countdown.stopCountdown();   // 中途停：冻结当前值
                w15CdEcho.setText(AstMessages.getFmt("demo.statistic.w15-stopped",
                        Integer.valueOf((int) w15Countdown.getValue())));
            }
        });
        p.add(section(AstMessages.get("demo.statistic.w15-section"),
                ShowcaseSections.interactionArea(AstMessages.get("demo.statistic.w15-tip"),
                        row(null, w15Countdown, w15CdStart, w15CdStop, w15CdEcho))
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

    // ==================== AI 组件族 B5（2026-11-02）：Markdown 渲染 ====================

    /** 样例一：全语法巡礼（标题/段落/粗斜/行内码/链接/双列表/引用/HR/代码块）。
     *  避开三星 {@code ***} 语法——解析器 v1 已知退化，台账在案。 */
    private static final String MARKDOWN_SAMPLE_FULL =
            "# 认识 AstMarkdown\n\n"
            + "零依赖 markdown 渲染：支持 **粗体**、*斜体*、`行内代码` 与 [链接](https://example.com)。\n\n"
            + "## 特性清单\n\n- 流式回复终渲\n- 明暗主题全量 token\n- 任意线程 setMarkdown\n\n"
            + "## 使用步骤\n\n1. setMarkdown 设置原文\n2. 块级状态机解析\n3. JTextPane 渲染\n\n"
            + "> LLM 回复的 markdown 子集 → Swing 富文本展示。\n\n---\n\n"
            + "```java\nAstMarkdown md = new AstMarkdown();\nmd.setMarkdown(\"# 回答\");\n```\n";

    /** 样例二：LLM 数据分析回复风（粗体结论 + 有序建议 + 引用出处 + HR + 无序脚注）。 */
    private static final String MARKDOWN_SAMPLE_REPORT =
            "## 报工数据分析\n\n"
            + "本批 **520 件** 检出 *尺寸超差* 3 件，直通率 `99.42%`。\n\n"
            + "1. 超差集中在轴径 `φ20+0/-0.01`\n2. 建议复核对刀补偿\n\n"
            + "> 结论基于 SPC 控制图最近 25 组采样。\n\n---\n\n"
            + "- 数据来源：在线测量站\n- 更新节奏：每 2 小时\n";

    /**
     * Markdown 演示页（AI 组件族 B5）：预置两份多语法样例文，「切换样例」setMarkdown
     * 整体替换重渲，回显行演示 getBlockCount() 顶层块数读取（连续列表项合并为一组块）。
     */
    private static JComponent demoMarkdown() {
        final AstMarkdown md = new AstMarkdown();
        final String[] samples = { MARKDOWN_SAMPLE_FULL, MARKDOWN_SAMPLE_REPORT };
        final boolean[] alt = {false};
        final JLabel echo = lbl(" ");
        final Runnable refresh = new Runnable() {
            /** 回显顶层块数。 */
            public void run() {
                echo.setText(AstMessages.getFmt("demo.markdown.blocks", md.getBlockCount()));
            }
        };
        md.setMarkdown(samples[0]);
        refresh.run();
        AstButton swap = trigger(AstMessages.get("demo.markdown.swap"), new Runnable() {
            /** 两份样例文整体替换重渲（setMarkdown null 亦可清空）。 */
            public void run() {
                alt[0] = !alt[0];
                md.setMarkdown(samples[alt[0] ? 1 : 0]);
                refresh.run();
            }
        });
        JPanel p = vstack();
        p.add(section(AstMessages.get("demo.markdown.section"),
                row(null, fixed(md, 560, 420), swap, echo)
        ));
        p.add(row(null, lbl(AstMessages.get("demo.markdown.hint"))));

        // ---- 流式追加与链接回调（W15-T2）：appendMarkdown(分片) 增量合入（文档对象身份
        //      恒定不重建——已渲染样式/链接属性保留）；addLinkListener 收**链接文本**
        //      （URL 不入模型）；空分片/null no-op。A5 弱引用纪律：link 回调强持 ----
        final AstMarkdown w15Md = new AstMarkdown();
        w15Md.setMarkdown(AstMessages.get("demo.markdown.w15-seed"));
        final JLabel w15MdEcho = lbl(AstMessages.get("demo.markdown.w15-link-echo"));
        final java.util.function.Consumer<String> w15OnLink =
                new java.util.function.Consumer<String>() {
            public void accept(String linkText) {
                w15MdEcho.setText(AstMessages.getFmt("demo.markdown.w15-link-hit", linkText));
            }
        };
        // A5 弱引用纪律：client property 挂事件源强持（生命周期 = 组件；详 InputPages.demoMentions）
        w15Md.putClientProperty("demo.a5.markdownLink", w15OnLink);
        w15Md.addLinkListener(w15OnLink);
        final String[] w15Chunks = AstMessages.get("demo.markdown.w15-chunks").split("\\|");
        final int[] w15Ci = {0};
        AstButton w15Append = new AstButton(AstMessages.get("demo.markdown.w15-append"), AstButton.Type.PRIMARY, false);
        w15Append.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (w15Ci[0] >= w15Chunks.length) { w15Ci[0] = 0; }   // 分片追完循环重放
                w15Md.appendMarkdown(w15Chunks[w15Ci[0]++]);          // 增量合入不重建文档
            }
        });
        p.add(ShowcaseSections.interactionArea(AstMessages.get("demo.markdown.w15-tip"),
                row(null, fixed(w15Md, 420, 180), w15Append, w15MdEcho)
        ));
        return p;
    }
}
