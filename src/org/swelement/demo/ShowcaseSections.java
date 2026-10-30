package org.swelement.demo;

import org.swelement.core.Animator;
import org.swelement.framework.util.AstMessages;
import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstSection;
import org.swelement.ui.AstSegmented;

import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 展示矩阵标准分区工厂（demo 收敛 T2，spec §5.1）——ComponentShowcase 各组件页复用的三个 static 分区：
 *
 * <ul>
 *   <li>{@link #sizeTierRow(JComponent...)}：一行同档控件 + LARGE/DEFAULT/SMALL 档位切换
 *       （AstSegmented 按钮组，选中即实时对每个控件反射调用 {@code setSize(SizeTier)}）；
 *       无 SizeTier API 的控件自动跳过。</li>
 *   <li>{@link #themeCompare(String, Supplier)}：明暗主题对照双栏。左栏 = 当前主题的活组件；
 *       右栏 = element-dark 快照图。<b>快照方案</b>：首次构建时临时
 *       {@code ThemeManager.setCurrent("element-dark")} → 目标控件离屏 paint 到
 *       {@link BufferedImage} → {@code finally} 恢复原主题；快照按 cacheKey 缓存
 *       （静态 Map），重复进入试点页直接复用图，<b>绝不重复切全局主题</b>。
 *       捕获期间捕获计数 +1（{@link #isCapturing()} = 计数&gt;0，可重入），
 *       ComponentShowcase 的主题监听据此跳过整体重建
 *       （否则临时切换会触发重建风暴）。</li>
 *   <li>{@link #interactionArea(String, JComponent...)}：交互演示分区（AstSection 包裹 + 提示文案），
 *       内容由各组件页自带。</li>
 * </ul>
 *
 * <p>线程约定：三个工厂必须在 EDT 上调用（setCurrent / 组件构建均为 Swing 约定）。
 *
 * <p>自检：{@code java -ea -cp out org.swelement.demo.ShowcaseSections}
 * （三工厂基本断言：快照非空且确为暗色底、主题现场恢复、缓存防重复捕获、
 * sizeTierRow 子组件数与档位切换真实生效、交互区子组件数、捕获期间 isCapturing 探针）。
 */
public final class ShowcaseSections {

    /** 快照统一使用的暗色主题名（与 ComponentShowcase.THEME_NAMES 的 Dark 对应）。 */
    static final String DARK_THEME = "element-dark";

    /**
     * 单元行最大宽（px，活单元与快照共用上限）：保证双栏 + 列间距不撑出横向滚动条。
     * 2026-10-04 排版审查修正 460→410：全场景最窄可用宽 = section 内（页面内容宽 948
     * − vstack 边框 32 − 竖滚动条 15 − section 左右内距 50 ≈ 851），双栏需 ≤851−12=839
     * → 取 410（832，留 7px 余量；顶层 vstack 场景 410×2+12+32=864 更宽裕）。
     */
    private static final int MAX_UNIT_W = 410;

    /** 快照图最大高（px）：多数单元行 ≤80，上限 300 为 AstDialog 卡片（标题栏+内容+按钮栏 ≈252）留量。 */
    private static final int MAX_UNIT_H = 300;

    /** 暗色快照缓存：cacheKey → 快照图。命中即不再切全局主题（防重复捕获）。 */
    private static final Map<String, BufferedImage> DARK_SNAPSHOTS = new LinkedHashMap<String, BufferedImage>();

    /** 捕获计数（自检断言「缓存防重复捕获」用）。 */
    private static int captureCount;

    /**
     * 快照捕获嵌套计数（可重入）：&gt;0 表示捕获进行中，ComponentShowcase 主题监听
     * 据此跳过整体重建。仅经 {@link #enterCapture()}/{@link #exitCapture()} 成对增减，
     * 嵌套捕获（如 unitFactory 内再建 themeCompare）不会互相复位。
     */
    private static int captureDepth;

    /** 捕获进行中？（包私有：ComponentShowcase 主题监听查询；语义 = 捕获计数 &gt; 0）。 */
    static boolean isCapturing() { return captureDepth > 0; }

    /** 进入快照捕获：计数 +1。私有，仅与 {@link #exitCapture()} 成对使用。 */
    private static void enterCapture() { captureDepth++; }

    /** 退出快照捕获：计数 -1，递减到 0 才复位「捕获进行中」标志语义。私有成对方法。 */
    private static void exitCapture() { captureDepth--; }

    /** 累计真实捕获次数（自检用）。 */
    static int captureCount() { return captureCount; }

    private ShowcaseSections() { }

    // ==================== ① 尺寸档位行 ====================

    /**
     * 尺寸档位分区：一行同档控件 + LARGE/DEFAULT/SMALL 档位切换按钮组（AstSegmented）。
     * 选中档位即对每个控件反射调用 {@code setSize(SizeTier)} 实时切换（高度 40/32/28）；
     * 无该 API 的控件自动跳过。
     */
    public static AstSection sizeTierRow(JComponent... controls) {
        AstSection s = new AstSection(AstMessages.get("demo.matrix.size-title"),
                AstMessages.get("demo.matrix.size-desc"));
        final AstSegmented tiers = new AstSegmented();
        tiers.addItem("LARGE");
        tiers.addItem("DEFAULT");
        tiers.addItem("SMALL");
        tiers.setSelectedIndex(SizeTier.DEFAULT.ordinal());
        tiers.addSelectionListener(new java.util.function.IntConsumer() {
            public void accept(int index) {
                if (index < 0 || index >= SizeTier.values().length) return;
                SizeTier tier = SizeTier.values()[index];
                for (JComponent c : controls) applyTier(c, tier);
                s.getContentColumn().revalidate();
                s.getContentColumn().repaint();
            }
        });
        JPanel segRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        segRow.setOpaque(false);
        segRow.add(lbl(AstMessages.get("demo.matrix.tier-label")));
        segRow.add(tiers);
        s.add(segRow);
        JPanel ctrlRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        ctrlRow.setOpaque(false);
        for (JComponent c : controls) ctrlRow.add(c);
        s.add(ctrlRow);
        return s;
    }

    /** 反射调用 {@code setSize(SizeTier)}；无该 API 的控件跳过（如 AstDialog 无档位概念）。 */
    static void applyTier(JComponent c, SizeTier tier) {
        try {
            Method m = c.getClass().getMethod("setSize", SizeTier.class);
            m.invoke(c, tier);
        } catch (NoSuchMethodException ignored) {
            // 无 SizeTier 档位 API 的控件：静默跳过
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("setSize(SizeTier) 调用失败: " + c.getClass().getSimpleName(), e);
        }
    }

    // ==================== ② 明暗主题对照 ====================

    /**
     * 明暗主题对照分区：左栏 = 当前主题的活组件（unitFactory 产物），右栏 = element-dark 快照图。
     * 首次构建真实捕获（临时切暗 → 离屏 paint → finally 恢复），之后按 cacheKey 命中缓存直接复用。
     *
     * @param cacheKey     快照缓存键（试点页内唯一即可，惯例用组件类名）
     * @param unitFactory  单元行工厂（左右栏各调一次；仅在真实捕获时第二次调用）
     */
    public static JComponent themeCompare(String cacheKey, Supplier<JComponent> unitFactory) {
        AstSection s = new AstSection(AstMessages.get("demo.matrix.theme-title"),
                AstMessages.get("demo.matrix.theme-desc"));
        JPanel cols = new JPanel(new GridLayout(1, 2, 12, 0));
        cols.setOpaque(false);
        cols.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel lightCol = new JPanel(new BorderLayout());
        lightCol.setOpaque(false);
        lightCol.add(lbl(AstMessages.get("demo.matrix.light-col")), BorderLayout.NORTH);
        JComponent lightUnit = unitFactory.get();
        // 活单元与快照同上限钳宽（2026-10-04 排版审查：此前左栏不限宽——DialogCard 等
        // 超宽实卡（实测 643px）与右栏 460 快照失真且把页面撑出横向滚动条）。钳宽后由
        // 单元自身布局重排（流式内容换行，不截断），与快照口径对称。
        Dimension ud = lightUnit.getPreferredSize();
        if (ud.width > MAX_UNIT_W) lightUnit.setPreferredSize(new Dimension(MAX_UNIT_W, ud.height));
        lightUnit.setAlignmentX(Component.LEFT_ALIGNMENT);
        lightCol.add(lightUnit, BorderLayout.CENTER);

        JPanel darkCol = new JPanel(new BorderLayout());
        darkCol.setOpaque(false);
        darkCol.add(lbl(AstMessages.get("demo.matrix.dark-col")), BorderLayout.NORTH);
        JComponent snapshotView = snapshotView(cacheKey, unitFactory);
        snapshotView.setAlignmentX(Component.LEFT_ALIGNMENT);
        darkCol.add(snapshotView, BorderLayout.CENTER);

        cols.add(lightCol);
        cols.add(darkCol);
        s.add(cols);
        return s;
    }

    /** 快照视图：缓存命中复用图；未命中真实捕获。
     *  包私有：超宽单元（如 643px 弹框卡 > 双栏上限）改上下排对照的 demo 页复用
     *  （themeCompare 双栏放不下的活卡全宽展示 + 本视图作暗色对照行，语义保留）。 */
    public static JComponent snapshotView(String cacheKey, Supplier<JComponent> unitFactory) {
        BufferedImage img = DARK_SNAPSHOTS.get(cacheKey);
        if (img == null) img = captureDarkSnapshot(cacheKey, unitFactory);
        JLabel view = new JLabel(new ImageIcon(img));
        view.setOpaque(false);
        return view;
    }

    /**
     * 真实捕获暗色快照：临时 setCurrent(element-dark) → 构建单元并离屏 paint → finally 恢复原主题。
     * 捕获期间禁用全局动画（ThemeTransition 退化为直接执行，无窗口快照覆盖层），
     * 且经 {@link #enterCapture()}/{@link #exitCapture()} 置位捕获计数
     * （{@link #isCapturing()} = 计数&gt;0）令 ComponentShowcase 主题监听跳过整体重建。
     */
    private static BufferedImage captureDarkSnapshot(String cacheKey, Supplier<JComponent> unitFactory) {
        String savedTheme = ThemeManager.getCurrent().getName();
        boolean savedAnim = Animator.isAnimationsEnabled();
        enterCapture();
        try {
            Animator.setAnimationsEnabled(false);
            ThemeManager.setCurrent(DARK_THEME);
            JComponent unit = unitFactory.get();
            BufferedImage img = paintUnit(unit);
            DARK_SNAPSHOTS.put(cacheKey, img);
            captureCount++;
            return img;
        } finally {
            ThemeManager.setCurrent(savedTheme);   // 先恢复主题（监听器在 exitCapture 复位前触发，被守卫跳过）
            Animator.setAnimationsEnabled(savedAnim);
            exitCapture();                          // 递减到 0 才复位「捕获进行中」语义
        }
    }

    /** 离屏绘制单元：preferred 尺寸（钳制）→ 逐层 doLayout（无 peer 布局）→ 暗色底上 paint。 */
    private static BufferedImage paintUnit(JComponent unit) {
        Dimension d = unit.getPreferredSize();
        int w = Math.max(1, Math.min(d.width <= 0 ? 320 : d.width, MAX_UNIT_W));
        int h = Math.max(1, Math.min(d.height <= 0 ? 48 : d.height, MAX_UNIT_H));
        unit.setSize(w, h);
        deepLayout(unit);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setColor(ThemeManager.getCurrent().getFillBlank());   // 暗色页面底色，与浅色栏页底对应
            g.fillRect(0, 0, w, h);
            unit.paint(g);
        } finally {
            g.dispose();
        }
        return img;
    }

    /** 逐层 doLayout（离屏无 peer，validate 不生效）：父层布局完再布局子容器。 */
    private static void deepLayout(Container c) {
        c.doLayout();
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component child = c.getComponent(i);
            if (child instanceof Container) deepLayout((Container) child);
        }
    }

    /** 取缓存快照（自检断言用；可能为 null 表示尚未捕获）。 */
    static BufferedImage snapshotFor(String cacheKey) { return DARK_SNAPSHOTS.get(cacheKey); }

    // ==================== ③ 交互演示区 ====================

    /** 交互演示分区：AstSection 包裹 + 提示文案，内容组件由各组件页自带。 */
    public static AstSection interactionArea(String tip, JComponent... content) {
        AstSection s = new AstSection(AstMessages.get("demo.matrix.interaction-title"), tip);
        for (JComponent c : content) s.add(c);
        return s;
    }

    // ==================== 小部件 ====================

    /** 主题正文色小标签（构建时取当前主题色；页面随主题切换整体重建）。 */
    private static JLabel lbl(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(ThemeManager.getCurrent().getTextRegular());
        l.setFont(ThemeManager.getCurrent().getFontSmall());
        return l;
    }

    // ==================== 自检 ====================

    /**
     * 三工厂基本断言（须在 EDT 调用、默认主题已就绪）：
     * ① sizeTierRow 子组件数 + 档位切换真实生效（40/32/28）；
     * ② themeCompare 快照非空且确为暗色底、主题现场恢复、同 key 复用缓存不重复捕获；
     * ③ interactionArea 子组件数；
     * ④ isCapturing 探针：临时主题监听在捕获期间观察到 capturing=true、结束后复位 false（终审 Minor-3）。
     */
    static void checkBasics() {
        String before = ThemeManager.getCurrent().getName();
        Theme t = ThemeManager.getCurrent();

        // ---- ① sizeTierRow：子组件数 + 档位实时切换 ----
        AstButton b1 = new AstButton("档位甲", AstButton.Type.PRIMARY, false);
        AstButton b2 = new AstButton("档位乙", AstButton.Type.PRIMARY, false);
        AstSection tierSec = sizeTierRow(b1, b2);
        assert tierSec.getContentColumn().getComponentCount() == 2
                : "sizeTierRow 内容列应含「档位行 + 控件行」2 块, got "
                  + tierSec.getContentColumn().getComponentCount();
        JPanel ctrlRow = (JPanel) tierSec.getContentColumn().getComponent(1);
        assert ctrlRow.getComponentCount() == 2 : "控件行子组件数应为 2, got " + ctrlRow.getComponentCount();
        int hDefault = b1.getPreferredSize().height;
        applyTier(b1, SizeTier.LARGE);
        int hLarge = b1.getPreferredSize().height;
        applyTier(b1, SizeTier.SMALL);
        int hSmall = b1.getPreferredSize().height;
        applyTier(b1, SizeTier.DEFAULT);
        assert hLarge == t.getControlHeight(SizeTier.LARGE) && hDefault == t.getControlHeight(SizeTier.DEFAULT)
                && hSmall == t.getControlHeight(SizeTier.SMALL)
                : "档位切换应真实生效（40/32/28）, got " + hLarge + "/" + hDefault + "/" + hSmall;

        // ---- ② themeCompare：快照非空且暗色底、主题现场恢复、缓存复用 ----
        java.util.function.Supplier<JComponent> unit = new Supplier<JComponent>() {
            public JComponent get() {
                JPanel u = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
                u.setOpaque(false);
                u.add(new AstButton("浅暗对照", AstButton.Type.PRIMARY, false));
                AstButton d = new AstButton("禁用", AstButton.Type.PRIMARY, false);
                d.setEnabled(false);
                u.add(d);
                return u;
            }
        };
        int capturesBefore = captureCount;
        JComponent cmp = themeCompare("check.basic", unit);
        assert cmp instanceof AstSection : "themeCompare 应返回 AstSection";
        assert before.equals(ThemeManager.getCurrent().getName()) : "快照构建后主题现场必须恢复";
        BufferedImage snap = snapshotFor("check.basic");
        assert snap != null : "快照应已缓存";
        assert snap.getWidth() > 0 && snap.getHeight() > 0 : "快照尺寸必须非空";
        Color corner = new Color(snap.getRGB(0, 0));
        assert corner.getRed() + corner.getGreen() + corner.getBlue() < 200
                : "快照底色应为暗色（fillBlank 0x141414）, got " + corner;
        themeCompare("check.basic", unit);
        assert captureCount == capturesBefore + 1 : "同 key 二次构建不得重复捕获, got " + captureCount;

        // ---- ③ interactionArea：子组件数 ----
        AstSection ia = interactionArea("提示文案", new JLabel("内容一"), new JLabel("内容二"));
        assert ia.getContentColumn().getComponentCount() == 2
                : "interactionArea 子组件数应为 2, got " + ia.getContentColumn().getComponentCount();

        // ---- ④ isCapturing 探针（终审 Minor-3）：捕获期间主题回调必须观察到 capturing=true，
        //      结束后复位 false（ComponentShowcase 主题监听的早退守卫据此免于重建风暴）----
        final java.util.List<Boolean> captureFlags = new java.util.ArrayList<Boolean>();
        ThemeManager.ThemeChangeListener probe = new ThemeManager.ThemeChangeListener() {
            public void onThemeChanged(Theme oldTheme, Theme newTheme) {
                captureFlags.add(isCapturing());   // 记录每次回调现场的 capturing 值
            }
        };
        ThemeManager.addThemeChangeListener(probe);
        try {
            // 专用缓存 key：保证真实捕获（缓存命中不会 setCurrent、探针收不到回调）
            themeCompare("check.capture.probe", new Supplier<JComponent>() {
                public JComponent get() { return new AstButton("探针", AstButton.Type.PRIMARY, false); }
            });
        } finally {
            ThemeManager.removeThemeChangeListener(probe);   // 用后注销，不污染后续监听
        }
        assert !captureFlags.isEmpty() : "捕获探针：专用 key 应真实捕获并触发主题回调, got " + captureFlags;
        assert captureFlags.contains(true) : "捕获期间主题回调应观察到 isCapturing()==true, got " + captureFlags;
        assert !isCapturing() : "捕获结束后 isCapturing() 必须复位 false";

        assert before.equals(ThemeManager.getCurrent().getName()) : "checkBasics 结束主题现场应恢复";
    }

    /** 单类自检入口：{@code java -ea -cp out org.swelement.demo.ShowcaseSections}。 */
    public static void main(String[] args) throws Exception {
        final Throwable[] err = {null};
        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                ThemeManager.ensureDefaultTheme();
                checkBasics();
            } catch (Throwable t) { err[0] = t; }
        }});
        if (err[0] != null) {
            err[0].printStackTrace();
            System.err.println("ShowcaseSections self-check FAILED");
            System.exit(1);
        }
        System.out.println("ShowcaseSections self-check OK — captures=" + captureCount);
        System.exit(0);
    }
}
