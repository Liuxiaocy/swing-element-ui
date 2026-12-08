package org.swelement.framework;

import org.swelement.core.theme.ThemeManager;
import javax.swing.*;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;

/**
 * 主题化滚动条 UI（B4 反馈修复 · 2026-11-02）——深色主题下系统滚动条刺眼的根治方案。
 * <p>消费方不再需要自写 60 行 BasicScrollBarUI 子类（swing-project-hub UP4 配方框架化）。
 * 颜色全部走主题 token（明暗自适应），滚动条变细（默认 8px）。</p>
 *
 * <p>2026-12-08 从 {@code org.swelement.ui} 下沉到 framework 包：组件基类
 * {@link AstAbstractComponent} 在每个组件的构造器里全局安装本类，而 framework 不得引用 ui（规范 §2.1）。
 * ui 包的同名类保留为废弃的转发别名。</p>
 *
 * <p>两种安装口（W15-T5）：</p>
 * <pre>
 * JScrollPane sp = ...;
 * AstScrollBarUI.install(sp);          // 单容器：一行安装（既有实例就地替换）
 * AstScrollBarUI.installGlobally();    // 全局：此后【新建】的 JScrollBar/JScrollPane
 *                                      //   滚动条 UI 均为本类（UIManager.put 类名）；
 *                                      //   既有实例不追溯；AstScrollBarUI.restore() 回退
 * </pre>
 */
public final class AstScrollBarUI extends BasicScrollBarUI {
    /** 滚动条宽。 */
    private static final int BAR_W = 8;

    /** UIManager defaults 键（{@link JScrollBar} 的 UIClassID）。 */
    private static final String SCROLL_BAR_UI_KEY = "ScrollBarUI";
    /** installGlobally 是否在挂（幂等重入位/恢复位）。 */
    private static boolean globalInstalled;
    /** installGlobally 首次安装前 {@link #SCROLL_BAR_UI_KEY} 的 defaults 现场（restore 回填）。 */
    private static Object savedGlobalUi;

    private AstScrollBarUI() {
    }

    /**
     * UIManager 工厂口（公开，W15-T5）：全局安装（{@link #installGlobally()}）路径下
     * UIManager 反射调用的标准入口。每次调用返回<b>新实例</b>（不共享单例）。
     *
     * @param c 目标组件（本实现不读取其状态，可为 null）
     * @return 新 {@link AstScrollBarUI} 实例
     */
    public static ComponentUI createUI(JComponent c) {
        return new AstScrollBarUI();
    }

    /**
     * 全局安装主题化滚动条（W15-T5）：{@code UIManager.put("ScrollBarUI", AstScrollBarUI.class.getName())}
     * ——此后<b>新建</b>的 {@link JScrollBar}
     * （含新 {@link JScrollPane} 内建滚动条）updateUI 时解析为本类。<b>既有实例不追溯</b>
     * （UIManager 默认表只在组件创建/updateUI 时读取；既有容器请走 {@link #install(JScrollPane)}）。
     * <p>重复调用幂等（首次现场只记一次，{@link #restore()} 一次即回原值）。
     * 配套 {@link #restore()} 回退；调用方负责在自检/临时场景 finally 恢复
     * （UIDefaults 污染会波及同进程后续组件创建）。</p>
     * <p>注意：本类为 BasicScrollBarUI 子类、颜色取库主题 token——在非 Basic 系 LaF 下
     * 全局安装即有意以本主题观感覆盖该 LaF 滚动条。</p>
     */
    public static void installGlobally() {
        if (!globalInstalled) {
            savedGlobalUi = UIManager.getDefaults().get(SCROLL_BAR_UI_KEY);
            globalInstalled = true;
        }
        UIManager.put(SCROLL_BAR_UI_KEY, AstScrollBarUI.class.getName());
    }

    /**
     * 回退 {@link #installGlobally()}：将 {@code ScrollBarUI} defaults 键回填为
     * 首次安装前的值（原值为 null/缺省 → 移除该键，恢复 LaF 内建解析）。
     * 未安装时调用为无操作（幂等，不抛）。
     */
    public static void restore() {
        if (!globalInstalled) return;
        globalInstalled = false;
        Object prev = savedGlobalUi;
        savedGlobalUi = null;
        if (prev == null) {
            UIManager.getDefaults().remove(SCROLL_BAR_UI_KEY);   // put(key, null) 在 Hashtable 契约下 NPE，缺省态用移除
        } else {
            UIManager.put(SCROLL_BAR_UI_KEY, prev);
        }
    }

    /**
     * 安装主题化滚动条到指定 JScrollPane（明暗自适应，重复调用幂等）。
     *
     * @param sp 滚动容器（null IAE）
     */
    public static void install(JScrollPane sp) {
        if (sp == null) throw new IllegalArgumentException("scrollPane must not be null");
        sp.getVerticalScrollBar().setUI(new AstScrollBarUI());
        sp.getHorizontalScrollBar().setUI(new AstScrollBarUI());
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(BAR_W, 0));
        sp.getHorizontalScrollBar().setPreferredSize(new Dimension(0, BAR_W));
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.getHorizontalScrollBar().setUnitIncrement(16);
    }

    @Override
    protected void configureScrollBarColors() {
        thumbColor = thumbColor();   // Wave3 ⑥ N9：滑块墨与 paintThumb 同源（派生 ≥3:1；字段仅 L&F 兜底，paint 期实时取）
        trackColor = ThemeManager.getCurrent().getFillBase();
        thumbDarkShadowColor = ThemeManager.getCurrent().getBorderLight();
        thumbHighlightColor = ThemeManager.getCurrent().getBorderLighter();
        trackHighlightColor = ThemeManager.getCurrent().getBorderLighter();
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return zeroButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return zeroButton();
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
        if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(thumbColor());
        g2.fillRoundRect(thumbBounds.x, thumbBounds.y, thumbBounds.width, thumbBounds.height, 4, 4);
        g2.dispose();
    }

    /**
     * 滑块墨（Wave3 ⑥ N9，1.4.11 ≥3:1）：滚动把手是操作件——borderBase 派生到对轨道
     * （fillBase）≥3:1（原值 1.24/1.56 不达标；AstInput.addonSeparatorInk 同款公式）。
     */
    static Color thumbColor() {
        org.swelement.core.theme.Theme t = ThemeManager.getCurrent();
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                t.getBorderBase(), t.getFillBase(), 3.0f);
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(ThemeManager.getCurrent().getFillBase());
        g2.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
        g2.dispose();
    }

    /** 零尺寸隐形按钮。 */
    private static JButton zeroButton() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        b.setMinimumSize(new Dimension(0, 0));
        b.setMaximumSize(new Dimension(0, 0));
        b.setFocusable(false);
        return b;
    }

    /**
     * 自检：install 后垂直/水平 UI 已替换 / 按钮零尺寸 / 首选宽 8。
     */
    public static void selfCheck() {
        JScrollPane sp = new JScrollPane(new JPanel());
        AstScrollBarUI.install(sp);
        assert sp.getVerticalScrollBar().getUI() instanceof AstScrollBarUI : "垂直滚动条 UI 已替换";
        assert sp.getHorizontalScrollBar().getUI() instanceof AstScrollBarUI : "水平滚动条 UI 已替换";
        assert sp.getVerticalScrollBar().getPreferredSize().width == BAR_W : "首选宽 8";
        assert sp.getVerticalScrollBar().getUnitIncrement() == 16 : "滚动步进 16";
        boolean threw = false;
        try { AstScrollBarUI.install(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "install(null) IAE";
        AstScrollBarUI.install(sp);   // 幂等
        // Wave3 ⑥ N9：滑块墨对轨道（fillBase）双主题 ≥3:1（1.4.11）
        String savedSbTheme = ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                org.swelement.core.ElementTheme.assertContrast(thumbColor(),
                        ThemeManager.getCurrent().getFillBase(),
                        tn + " AstScrollBarUI 滑块 on 轨道 (1.4.11)", 3.0f);
            }
        } finally {
            ThemeManager.setCurrent(savedSbTheme);
        }

        // ---- W15-T5：installGlobally/createUI/restore 钉——UIManager.put 全局替换只对
        //      新建 JScrollBar/JScrollPane 生效（既有实例不追溯）；restore 回填现场
        //      （finally 必恢复——UIDefaults 污染会波及后续自检）----
        final String sbKey = "ScrollBarUI";
        final Object sbBefore = UIManager.getDefaults().get(sbKey);
        final JScrollPane prePane = new JScrollPane(new JPanel());   // 安装前建——不追溯断言基准
        final javax.swing.plaf.ComponentUI c1 = AstScrollBarUI.createUI(new JScrollBar());
        final javax.swing.plaf.ComponentUI c2 = AstScrollBarUI.createUI(new JScrollBar());
        assert c1 instanceof AstScrollBarUI && c2 instanceof AstScrollBarUI
                : "createUI 公开返回 AstScrollBarUI 实例";
        assert c1 != c2 : "createUI 每次调用应新实例（UIManager 工厂契约，不共享单例）";
        try {
            AstScrollBarUI.installGlobally();
            AstScrollBarUI.installGlobally();   // 幂等重入不得覆盖首次现场（restore 一次即回原值）
            final JScrollPane postPane = new JScrollPane(new JPanel());   // 安装后新建——即时生效
            assert postPane.getVerticalScrollBar().getUI() instanceof AstScrollBarUI
                    : "installGlobally 后新建 JScrollPane 垂直滚动条 UI 应为 AstScrollBarUI";
            assert postPane.getHorizontalScrollBar().getUI() instanceof AstScrollBarUI
                    : "installGlobally 后新建 JScrollPane 水平滚动条 UI 应为 AstScrollBarUI";
            assert new JScrollBar().getUI() instanceof AstScrollBarUI
                    : "installGlobally 后新建 JScrollBar 应为 AstScrollBarUI";
            assert !(prePane.getVerticalScrollBar().getUI() instanceof AstScrollBarUI)
                    : "installGlobally 不追溯既有 JScrollPane（仅新建生效）";
        } finally {
            AstScrollBarUI.restore();   // 现场恢复（UIDefaults 污染波及后续自检，必须 finally）
        }
        final Object sbAfter = UIManager.getDefaults().get(sbKey);
        assert java.util.Objects.equals(sbBefore, sbAfter)
                : "restore 应回填 installGlobally 前的 ScrollBarUI 现场, before=" + sbBefore
                        + " after=" + sbAfter;
        final JScrollPane restoredPane = new JScrollPane(new JPanel());
        assert !(restoredPane.getVerticalScrollBar().getUI() instanceof AstScrollBarUI)
                : "restore 后新建 JScrollPane 应回退原 UI";
        AstScrollBarUI.restore();   // 未安装态 restore 幂等 no-op（不抛不污染）

        System.out.println("AstScrollBarUI self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { selfCheck(); }
}
