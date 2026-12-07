package org.swelement.agent;

import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.HeadlessException;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.swelement.core.Animator;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.util.AstMessages;

/**
 * 离屏冒烟检查（开发规范 §14.2）：把组件目录里的每个组件实例化、布局、绘制一遍，再逐个切到
 * 其它主题、切到英文各绘制一遍。只断言「不抛异常」——不断言像素、不依赖字体栅格，所以能在
 * JDK 8 之外的运行时和无显示环境（{@code -Djava.awt.headless=true}）上运行。
 *
 * <p>三类不算失败：无显示环境下构造不了的（根因是 HeadlessException，计入 headless-unsupported）、
 * 不是 JComponent 的目录条目、{@link #SKIP} 里登记并写明原因的。</p>
 *
 * <p>用法：java -Djava.awt.headless=true -cp out org.swelement.agent.SmokeCheck [项目根目录]。
 * 退出码：0 通过；1 有失败；2 环境错误（组件目录缺失）。</p>
 */
public final class SmokeCheck {

    private static final int W = 360;
    private static final int H = 240;
    private static final Pattern FQCN = Pattern.compile("\"fqcn\"\\s*:\\s*\"([^\"]+)\"");

    /** 不参与冒烟的目录条目：fqcn → 原因。反射工厂合不出合适构造参数、或本身就要真实窗口的组件才登记。 */
    private static final java.util.Map<String, String> SKIP = new java.util.LinkedHashMap<String, String>();
    static {
        // —— 非 JComponent 的目录条目：弹层封装类（内部持有真实窗口，工厂强转 JComponent 抛 ClassCastException）
        SKIP.put("org.swelement.composite.AstFormDialog", "非 JComponent：表单弹窗封装类（需宿主窗口），工厂强转 JComponent 抛 ClassCastException");
        SKIP.put("org.swelement.composite.AstFormDrawer", "非 JComponent：表单抽屉封装类（需宿主窗口），工厂强转 JComponent 抛 ClassCastException");
        SKIP.put("org.swelement.ui.AstDialog", "非 JComponent：对话框封装类（需宿主窗口），工厂强转 JComponent 抛 ClassCastException");
        SKIP.put("org.swelement.ui.AstDrawer", "非 JComponent：抽屉弹层封装类（需宿主窗口），工厂强转 JComponent 抛 ClassCastException");
        SKIP.put("org.swelement.ui.AstMessage", "非 JComponent：全局消息弹层封装类，工厂强转 JComponent 抛 ClassCastException");
        SKIP.put("org.swelement.ui.AstMessageBox", "非 JComponent：模态消息框封装类，工厂强转 JComponent 抛 ClassCastException");
        SKIP.put("org.swelement.ui.AstNotification", "非 JComponent：通知弹层封装类，工厂强转 JComponent 抛 ClassCastException");
        SKIP.put("org.swelement.ui.AstRichTooltip", "非 JComponent：富提示浮层封装类，工厂强转 JComponent 抛 ClassCastException");

        // —— 无公共构造器：反射工厂 IllegalStateException（「无可公共调用的构造器」）
        SKIP.put("org.swelement.ui.AstProgressOverlay", "无公共构造器（私有 + 静态 install(JComponent) 附着式），工厂无法实例化");
        SKIP.put("org.swelement.ui.AstRichTooltipManager", "无公共构造器（私有 + getInstance() 单例），工厂无法实例化");
        SKIP.put("org.swelement.ui.AstScrollBarUI", "无公共构造器（UIManager UI 委托，经 installGlobally 全局安装），工厂无法实例化");
        SKIP.put("org.swelement.ui.AstSpace", "无公共构造器（私有 + h()/v() 静态工厂），工厂无法实例化");
        SKIP.put("org.swelement.ui.AstTooltip", "无公共构造器（附着式浮层，经宿主 API 使用），工厂无法实例化");

        // —— 构造必选参数合不出：工厂只能合成空串/0/null/空集合，被构造器校验拒绝（工具限制，非组件缺陷）
        SKIP.put("org.swelement.composite.AstAndonBoard", "构造 (String title) 的 title 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.composite.AstApprovalView", "构造 (String title) 的 title 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.composite.AstChecklistCard", "构造 (String title) 的 title 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.composite.AstDescCard", "构造 (String title) 的 title 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.composite.AstDeviceMonitorView", "构造 (int columns) 的 columns 限 1..6，工厂只能合成 0");
        SKIP.put("org.swelement.composite.AstFormList", "构造 (String groupLabel, GroupSpec) 的 groupLabel 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.composite.AstHandoverLog", "构造 (String title) 的 title 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.composite.AstIqcCard", "构造 (String title) 的 title 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.composite.AstKpiBoard", "构造 (int columns) 的 columns 限 1..6，工厂只能合成 0");
        SKIP.put("org.swelement.composite.AstScheduleBoard", "构造 (String title, String[]) 的 title 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.composite.AstSectionCard", "构造 (String title) 的 title 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.composite.AstToolLifeView", "构造 (String title) 的 title 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.ui.AstAnchor", "构造 (AnchorItem[]) 的 anchors 必非空，元素 AnchorItem 合不出 → 零长数组被拒");
        SKIP.put("org.swelement.ui.AstBarcode", "构造 (String text) 的 text 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.ui.AstBulletChart", "构造 (BulletRow[]) 的 rows 必非空，元素 BulletRow 合不出 → 零长数组被拒");
        SKIP.put("org.swelement.ui.AstCarousel", "构造 (List slides) 的 slides 必非空，工厂只能合成空 List");
        SKIP.put("org.swelement.ui.AstCascader", "构造 (List, int levels) 的 levels 须 >= 1，工厂只能合成 0");
        SKIP.put("org.swelement.ui.AstDescriptions", "构造 (int columns) 的 columns 须 >= 1，工厂只能合成 0");
        SKIP.put("org.swelement.ui.AstGauge", "构造 (double min, double value, double max) 要求 min < max，工厂全合成 0.0");
        SKIP.put("org.swelement.ui.AstGrid", "构造 (int columns) 的 columns 须 >= 1，工厂只能合成 0");
        SKIP.put("org.swelement.ui.AstImage", "构造 (Image/Icon, int, int) 的 image 必非 null，JDK 类型工厂不合成 → null 被拒");
        SKIP.put("org.swelement.ui.AstInputNumber", "构造 (double, double, double step, int) 的 step 须 > 0，工厂只能合成 0.0");
        SKIP.put("org.swelement.ui.AstQrCode", "构造 (String text) 的 text 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.ui.AstResult", "构造 (Type, String title) 的 title 必非空，工厂只能合成空串");
        SKIP.put("org.swelement.ui.AstSankey", "构造 (SankeyData) 可过，但工厂合成空数据在绘制时被 SankeyLayout 拒绝（至少一个节点）");
        SKIP.put("org.swelement.ui.AstSplit", "构造 (Component, Component) 两参必非 null，JDK 类型工厂不合成 → null 被拒");
        SKIP.put("org.swelement.ui.AstSteps", "构造 (List steps) 的 steps 必非空，工厂只能合成空 List");
        SKIP.put("org.swelement.ui.AstTable", "构造 (Column[]) 的 cols 至少一列，元素 Column 合不出 → 零长数组被拒");
        SKIP.put("org.swelement.ui.AstTimeline", "构造 (List items) 的 items 必非空，工厂只能合成空 List");
        SKIP.put("org.swelement.ui.AstTour", "构造 (TourStep[]) 的 steps 必非空，元素 TourStep 合不出 → 零长数组被拒");
        SKIP.put("org.swelement.ui.AstTreemap", "构造 (TreemapNode root) 的 root 必非 null，TreemapNode 无公共无参构造、采样失败 → null 被拒");
        SKIP.put("org.swelement.ui.AstWatermark", "构造 (JComponent, String text) 的 text 必非空，工厂只能合成空串");
    }

    private SmokeCheck() { }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        List<String> fqcms = catalog(root.resolve("docs/generated/components.json"));
        if (fqcms.isEmpty()) {
            System.err.println("ERROR: docs/generated/components.json 缺失或为空");
            System.exit(2);
        }
        System.out.println("SmokeCheck: java=" + System.getProperty("java.version")
                + ", headless=" + GraphicsEnvironment.isHeadless()
                + ", components=" + fqcms.size());
        boolean animations = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);   // 切主题直接跳到终值
        int ok = 0;
        int headless = 0;
        int notComponent = 0;
        int skipped = 0;
        List<String> failures = new ArrayList<String>();
        try {
            for (String fq : fqcms) {
                if (SKIP.containsKey(fq)) {
                    skipped++;
                    continue;
                }
                String r = runOnEdt(fq);
                if (r == null) {
                    ok++;
                } else if ("HEADLESS_UNSUPPORTED".equals(r)) {
                    headless++;
                } else if ("NOT_A_COMPONENT".equals(r)) {
                    notComponent++;
                } else {
                    failures.add(fq + " -> " + r);
                }
            }
        } finally {
            Animator.setAnimationsEnabled(animations);
        }
        System.out.println("SmokeCheck: ok=" + ok + ", headless-unsupported=" + headless
                + ", not-a-component=" + notComponent + ", skipped=" + skipped
                + ", failed=" + failures.size());
        for (String f : failures) {
            System.err.println("FAIL " + f);
        }
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("SmokeCheck OK");
        System.exit(0);   // 显式退出：不依赖 AWT 的自动关停行为，保证门禁永不挂住
    }

    /** 在 EDT 上对一个目录条目做完整练习；返回 null（通过）或结果类别。 */
    static String runOnEdt(final String fq) {
        final String[] result = new String[1];
        final Throwable[] error = new Throwable[1];
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                @Override public void run() {
                    try {
                        result[0] = exercise(fq);
                    } catch (Throwable t) {
                        error[0] = t;
                    }
                }
            });
        } catch (Exception e) {
            error[0] = e;
        }
        if (error[0] == null) return result[0];
        return "HEADLESS_UNSUPPORTED".equals(UiRenderTool.classifyRenderError(error[0]))
                ? "HEADLESS_UNSUPPORTED" : "FAILED: " + error[0];
    }

    /** 实例化 → 布局 → 绘制；再逐个切到其它主题、切到英文各绘制一遍。返回 null 表示通过。 */
    static String exercise(String fq) throws Exception {
        Class<?> k;
        try {
            k = Class.forName(fq);
        } catch (ClassNotFoundException e) {
            return "CLASS_NOT_FOUND";
        }
        JComponent c = UiRenderTool.instantiate(k);
        if (c == null) return "NOT_A_COMPONENT";
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        UiRenderTool.deepLayout(c, W, H);
        paint(c, img);

        Theme theme = ThemeManager.getCurrent();
        List<String> others = new ArrayList<String>(ThemeManager.getAvailableThemes());
        others.remove(theme.getName());
        Locale locale = AstMessages.getLocale();
        try {
            for (String name : others) {
                ThemeManager.setCurrent(name);
                paint(c, img);
            }
            AstMessages.setLocale(Locale.ENGLISH);
            paint(c, img);
        } finally {
            AstMessages.setLocale(locale);
            ThemeManager.setCurrent(theme.getName());
        }
        return null;
    }

    static void paint(JComponent c, BufferedImage img) {
        Graphics2D g = img.createGraphics();
        try {
            c.paint(g);
        } finally {
            g.dispose();
        }
    }

    static List<String> catalog(Path json) throws Exception {
        List<String> out = new ArrayList<String>();
        if (!Files.isRegularFile(json)) return out;
        Matcher m = FQCN.matcher(new String(Files.readAllBytes(json), StandardCharsets.UTF_8));
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }
}
