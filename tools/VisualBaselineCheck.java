import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstAlert;
import org.swelement.ui.AstDivider;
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
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 视觉回归基线比对（批三十六）——README 已知限制「视觉回归基线备案项」的条件落地：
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
                if (!BASELINE_DIR.exists() && !ref) {
                    System.out.println("baseline missing: run with --refresh first");
                    rc[0] = 2;
                    return;
                }
                BASELINE_DIR.mkdirs();
                int failures = 0;
                for (Item it : items) {
                    BufferedImage now = render(it.component);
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

    /** 离屏渲染（setSize + doLayout——validate 需挂窗 peer，本会话实证）。 */
    static BufferedImage render(JComponent c) {
        c.setSize(new Dimension(W, H));
        c.doLayout();
        BufferedImage bi = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            c.paint(g);
        } finally {
            g.dispose();
        }
        return bi;
    }
}
