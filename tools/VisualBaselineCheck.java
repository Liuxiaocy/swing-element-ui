import org.swelement.core.Animator;
import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstAlert;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstCarousel;
import org.swelement.ui.AstDescriptions;
import org.swelement.ui.AstDivider;
import org.swelement.ui.AstForm;
import org.swelement.ui.AstSection;
import org.swelement.ui.AstSteps;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTimeline;
import org.swelement.ui.AstTransfer;
import org.swelement.ui.AstAvatar;
import org.swelement.ui.AstAvatarGroup;
import org.swelement.ui.AstBadge;
import org.swelement.ui.AstBarcode;
import org.swelement.ui.AstBreadcrumb;
import org.swelement.ui.AstBulletChart;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstQrCode;
import org.swelement.ui.AstResult;
import org.swelement.ui.AstStyledLabel;
import org.swelement.ui.AstTag;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 视觉回归基线比对（批三十六建、批五十七扩至 13、批六十四扩至 18 并修空渲染、
 * Wave5 ⑤扩至 22——Transfer/Carousel/Table 合计行/AstForm 四边角场景）——
 * README 已知限制「视觉回归基线备案项」的条件落地：
 * 离屏渲染一组<b>静态</b>组件（无动画通道——动画帧时序不可基线化）与基线 PNG 逐像素
 * 比对，超阈值即失败。
 * <p>
 * 刻意不入 run-checks 183 链：<b>字体度量随机器差异</b>会让像素级断言跨机器不可移植
 * （本会话已实证两类环境性像素抖动）——定位为同机跨版本回归工具（主题/组件重构后
 * 跑一次，捕捉非预期视觉漂移）。
 * <p>
 * 用法：
 * <pre>
 *   java -cp out tools.VisualBaselineCheck --refresh    # 生成/刷新基线（docs/screenshots-baseline/）
 *   java -cp out tools.VisualBaselineCheck              # 比对（默认容差 0.2% 像素差）
 *   java -cp out tools.VisualBaselineCheck --tolerance 0.5
 * </pre>
 * 退出码 0 = 全过 / 1 = 有漂移 / 2 = 基线缺失（先 --refresh）。
 */
public class VisualBaselineCheck {

    /** 基线目录。 */
    static final File BASELINE_DIR = new File("docs/screenshots-baseline");
    /** 渲染尺寸（统一）。 */
    static final int W = 360, H = 160;

    /** 单项：名称 + 组件工厂。 */
    static final class Item {
        final String name;
        final JComponent component;
        Item(String name, JComponent component) {
            this.name = name;
            this.component = component;
        }
    }

    public static void main(String[] args) throws Exception {
        boolean refresh = false;
        double tolerancePct = 0.2;
        for (int i = 0; i < args.length; i++) {
            if ("--refresh".equals(args[i])) refresh = true;
            if ("--tolerance".equals(args[i]) && i + 1 < args.length) {
                tolerancePct = Double.parseDouble(args[++i]);
            }
        }
        final boolean ref = refresh;
        final double tol = tolerancePct;
        final List<Item> items = new ArrayList<Item>();
        final int[] rc = {0};
        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                // 触发主题注册（组件构造先于 setCurrent——本会话实证的顺序坑）
                new AstTag("init", AstTag.Type.INFO, false);
                ThemeManager.setCurrent("element-light");
                // 批六十四修复：关全局动画（入场淡入通道停 0 进度会让 alert/result 离屏渲染
                // 全空白——基线自批三十六起对这两件是「空过」；关动画即快照终态，全件确定性）
                boolean prevAnim = Animator.isAnimationsEnabled();
                Animator.setAnimationsEnabled(false);
                items.add(new Item("tag", new AstTag("待检", AstTag.Type.WARNING, false)));
                items.add(new Item("alert", new AstAlert(AstAlert.Type.WARNING, "预警：气压低于下限", null, false)));
                items.add(new Item("divider", new AstDivider(AstDivider.Direction.HORIZONTAL)));
                items.add(new Item("empty", new AstEmpty()));
                items.add(new Item("styled-label", new AstStyledLabel("批次 LOT-2609-118")));
                // 批五十七扩容：静态件 +8（无动画通道——帧时序不可基线化的约束不变）
                items.add(new Item("avatar", new AstAvatar('张', 40, AstAvatar.AvatarShape.CIRCLE)));
                items.add(new Item("avatar-group", buildAvatarGroup()));
                AstBadge badge = new AstBadge();
                badge.setCount(9);   // 数字徽标（setter 口径）
                items.add(new Item("badge", badge));
                items.add(new Item("breadcrumb", new AstBreadcrumb(
                        java.util.Arrays.asList("车间", "产线一", "工单"))));
                items.add(new Item("result", new AstResult(AstResult.Type.SUCCESS, "报工完成")));
                items.add(new Item("qr-code", new AstQrCode("BASELINE-01")));
                items.add(new Item("barcode", newAstBarcode()));
                items.add(new Item("bullet", new AstBulletChart(
                        new AstBulletChart.BulletRow("OEE", 82.5, 85, 0, 100, 60, 80))));
                // 批六十四扩容：静态壳 +5（Card/Section/Steps/Timeline/Descriptions——均无动画通道；
                // Statistic 有 count-up 动画、Steps.setCurrent 有进度驱动，刻意不入基线）
                items.add(new Item("card", new AstCard("设备状态卡")));
                items.add(new Item("section", new AstSection("生产概览", "当日产能与完成率")));
                items.add(new Item("steps", new AstSteps(java.util.Arrays.asList("领料", "加工", "报工"))));
                items.add(new Item("timeline", buildTimeline()));
                AstDescriptions desc = new AstDescriptions(2);
                desc.addItem("工单", "WO-20261013-001");
                desc.addItem("产线", "SMT-1");
                desc.addItem("状态", "进行中");
                desc.addItem("优先级", "高");
                items.add(new Item("descriptions", desc));
                // Wave5 ⑤扩容：Wave4 C1-C4 边角视觉的基线看守（均静态无动画通道；
                // Carousel autoplay 默认关、构造后静止——确定性两跑零漂移后才入基线）
                items.add(new Item("transfer", new AstTransfer(java.util.Arrays.asList(
                        new AstTransfer.Item("k1", "选项甲"), new AstTransfer.Item("k2", "选项乙"),
                        new AstTransfer.Item("k3", "选项丙"), new AstTransfer.Item("k4", "选项丁")))));
                items.add(new Item("carousel", new AstCarousel(buildCarouselSlides())));
                AstTable sumTable = new AstTable(new AstTableColumn[]{
                        new AstTableColumn("科目", 110), new AstTableColumn("数值", 90)});
                sumTable.addRow("一月", 120);
                sumTable.addRow("二月", 80);
                sumTable.addRow("三月", 200);
                sumTable.setSummary(1, null);   // 默认求和——C4 合计线随基线
                items.add(new Item("table-summary", sumTable));
                AstForm form = new AstForm();   // C3 路径：裸 JTextField 经 addField 入表（兜底边框 controlBorder）
                form.addField("名称", new javax.swing.JTextField());
                form.addField("数量", new javax.swing.JTextField());
                items.add(new Item("ast-form", form));
                if (!BASELINE_DIR.exists() && !ref) {
                    System.out.println("baseline missing: run with --refresh first");
                    rc[0] = 2;
                    return;
                }
                BASELINE_DIR.mkdirs();
                int failures = 0;
                for (Item it : items) {
                    BufferedImage now = render(it.component);
                    // 批六十四闸门：渲染近空白（≤100 不透明像素）直接失败——批三十六起
                    // alert/result 因动画 0 进度 + 单层 doLayout 空渲染而「空过」两批无人察觉
                    //（阈值取 100：空渲染为 0，而 badge 等小件合法内容即有 300+ 像素）
                    int opq = 0;
                    outer:
                    for (int y = 0; y < H; y++) {
                        for (int x = 0; x < W; x++) {
                            if (((now.getRGB(x, y) >>> 24) & 0xFF) > 10 && ++opq > 100) break outer;
                        }
                    }
                    if (opq <= 100) {
                        System.out.println("[BLANK] " + it.name + ": only " + opq + " opaque pixels");
                        failures++;
                        continue;
                    }
                    File png = new File(BASELINE_DIR, it.name + ".png");
                    if (ref) {
                        ImageIO.write(now, "png", png);
                        System.out.println("[refresh] " + it.name);
                        continue;
                    }
                    if (!png.exists()) {
                        System.out.println("[MISSING] " + it.name);
                        failures++;
                        continue;
                    }
                    BufferedImage base = ImageIO.read(png);
                    if (base.getWidth() != W || base.getHeight() != H) {
                        System.out.println("[SIZE] " + it.name + ": baseline "
                                + base.getWidth() + "x" + base.getHeight());
                        failures++;
                        continue;
                    }
                    int diff = 0;
                    for (int y = 0; y < H; y++) {
                        for (int x = 0; x < W; x++) {
                            int a = base.getRGB(x, y), b = now.getRGB(x, y);
                            if (Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) > 10
                                    || Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) > 10
                                    || Math.abs((a & 0xFF) - (b & 0xFF)) > 10
                                    || Math.abs((a >>> 24 & 0xFF) - (b >>> 24 & 0xFF)) > 10) {
                                diff++;
                            }
                        }
                    }
                    double pct = diff * 100.0 / (W * H);
                    if (pct > tol) {
                        System.out.println(String.format("[DRIFT] %s: %.3f%% pixels differ (tolerance %.2f%%)",
                                it.name, pct, tol));
                        failures++;
                    } else {
                        System.out.println(String.format("[ok] %s: %.3f%%", it.name, pct));
                    }
                }
                Animator.setAnimationsEnabled(prevAnim);
                if (ref) {
                    System.out.println("baseline refreshed: " + items.size() + " items -> " + BASELINE_DIR);
                } else if (failures > 0) {
                    System.out.println("VISUAL BASELINE: " + failures + " item(s) drifted");
                    rc[0] = 1;
                } else {
                    System.out.println("VISUAL BASELINE OK (" + items.size() + " items)");
                }
            } catch (Exception e) {
                e.printStackTrace();
                rc[0] = 1;
            }
        }});
        System.exit(rc[0]);
    }

    static JComponent buildAvatarGroup() {
        AstAvatarGroup g = new AstAvatarGroup();
        g.addMembers("张", "李", "王");
        g.setOverflow(2);
        return g;
    }

    static JComponent newAstBarcode() {
        return new AstBarcode("BASELINE-01");
    }

    static JComponent buildTimeline() {
        return new AstTimeline(java.util.Arrays.asList(
                new AstTimeline.Item("08:00", "开机点检", AstTimeline.Type.SUCCESS),
                new AstTimeline.Item("10:30", "首件送检", AstTimeline.Type.PRIMARY),
                new AstTimeline.Item("16:00", "换线预警", AstTimeline.Type.WARNING)));
    }

    /** Wave5 ⑤扩容：3 张文字幻灯片（主题色底 + slideTitleFont 白字大标题——仿库内自检
     *  夹具 makeSlides 形态，基线只需确定性文字面；autoplay 默认关，构造即静止）。 */
    static java.util.List<AstCarousel.SlidePainter> buildCarouselSlides() {
        final Color[] bgs = {ThemeManager.getCurrent().getPrimary(),
                ThemeManager.getCurrent().getSuccess(), ThemeManager.getCurrent().getWarning()};
        final String[] titles = {"产能总览", "设备状态", "告警趋势"};
        java.util.List<AstCarousel.SlidePainter> slides = new ArrayList<AstCarousel.SlidePainter>();
        for (int i = 0; i < titles.length; i++) {
            final Color bg = bgs[i];
            final String title = titles[i];
            slides.add(new AstCarousel.SlidePainter() {
                public void paint(Graphics2D g, int w, int h) {
                    g.setColor(bg);
                    g.fillRect(0, 0, w, h);
                    g.setColor(Color.WHITE);
                    g.setFont(AstCarousel.slideTitleFont());
                    FontMetrics fm = g.getFontMetrics();
                    g.drawString(title, (w - fm.stringWidth(title)) / 2,
                            (h - fm.getHeight()) / 2 + fm.getAscent());
                }
            });
        }
        return slides;
    }

    /** 离屏渲染（setSize + 深布局——validate 需挂窗 peer、单层 doLayout 不落嵌套子 bounds，本会话实证）。 */
    static BufferedImage render(JComponent c) {
        c.setSize(new Dimension(W, H));
        deepLayout(c);
        BufferedImage bi = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            c.paint(g);
        } finally {
            g.dispose();
        }
        return bi;
    }

    /** 递归 doLayout：Container.doLayout 只落本层子 bounds，嵌套容器须逐层再排（离屏口径）。 */
    static void deepLayout(Component c) {
        c.doLayout();
        if (c instanceof Container) {
            for (Component ch : ((Container) c).getComponents()) deepLayout(ch);
        }
    }
}
