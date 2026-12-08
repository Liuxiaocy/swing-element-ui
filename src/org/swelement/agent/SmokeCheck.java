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

    /**
     * 不参与冒烟的目录条目：fqcn → 原因。只收两类：本身不是 JComponent 的弹层封装类，和没有公共构造器
     * 的工具类。构造参数一律由反射工厂合成（定向样本 → 稀疏默认值 → 富默认值，见 UiRenderTool#instantiate）
     * ——合不出来先补工厂，不往这里加；JUnit 的 UiRenderToolTest 按这个口径检查本表。
     */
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
        SKIP.put("org.swelement.ui.AstScrollBarUI", "无公共构造器（废弃的转发别名，实现在 org.swelement.framework.AstScrollBarUI；UIManager UI 委托），工厂无法实例化");
        SKIP.put("org.swelement.ui.AstSpace", "无公共构造器（私有 + h()/v() 静态工厂），工厂无法实例化");
        SKIP.put("org.swelement.ui.AstTooltip", "无公共构造器（附着式浮层，经宿主 API 使用），工厂无法实例化");
    }

    /** {@link #SKIP} 的只读视图：JUnit 检查这张表的口径用。 */
    static java.util.Map<String, String> skipTable() {
        return java.util.Collections.unmodifiableMap(SKIP);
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
