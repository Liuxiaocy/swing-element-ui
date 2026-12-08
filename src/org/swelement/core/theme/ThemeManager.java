package org.swelement.core.theme;

import org.swelement.core.AstLog;
import org.swelement.core.GlobalSwitch;
import org.swelement.core.WeakListenerList;

import java.util.*;
import java.awt.Color;
import java.awt.Font;

/**
 * 主题管理器，负责主题的注册、切换和监听。
 * <p>
 * 采用静态单例模式，提供全局统一的主题管理。支持主题注册、切换、监听变更事件等功能。
 * </p>
 *
 * <h3>用法示例</h3>
 * <pre>{@code
 * // 注册自定义主题
 * ThemeManager.registerTheme(new MyCustomTheme());
 *
 * // 切换主题
 * ThemeManager.setCurrent("my-custom-theme");
 *
 * // 监听主题变更
 * ThemeManager.addThemeChangeListener((oldTheme, newTheme) -> {
 *     // 更新组件样式
 * });
 * }</pre>
 *
 * <h3>设计要点</h3>
 * <ul>
 *   <li>第一个注册的主题自动成为当前主题</li>
 *   <li>主题切换通过名称标识，触发所有监听器</li>
 *   <li>监听器异常不影响其他监听器执行</li>
 *   <li>懒加载机制确保首次访问时有可用主题</li>
 *   <li>线程契约（开发规范 §6.2）：有窗口显示时切换在 EDT 上执行，见 {@link org.swelement.core.GlobalSwitch}</li>
 * </ul>
 */
public final class ThemeManager {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(ThemeManager.class);

    /** 已注册的主题映射表，按注册顺序排列。多线程注册和读取是常态（getCurrent 首访时懒注册），读写各自同步。 */
    private static final Map<String, Theme> themes =
            Collections.synchronizedMap(new LinkedHashMap<String, Theme>());

    /** 全局密度档（W3-2 · 2026-10-26）：DEFAULT 与历史梯零漂移；切换复用主题广播。 */
    private static volatile Density density = Density.DEFAULT;

    /** 主题变更监听器列表 */
    /**
     * 主题变更监听表（A1 · 2026-10-26 弱引用化）：除本表外无强引用的监听器随 GC 自动出表
     * （离屏构造组件不再被钉死）；活组件可从窗口树强达，广播语义与强引用表一致。
     * WeakListenerList 全操作 synchronized（旧裸 ArrayList 有构造线程/EDT 注册竞态，顺带收敛）。
     */
    private static final WeakListenerList<ThemeChangeListener> listeners = new WeakListenerList<ThemeChangeListener>();

    /** 当前激活的主题 */
    private static volatile Theme current;

    /** 私有构造函数，防止实例化 */
    private ThemeManager() {}

    /**
     * 全局文字抗锯齿：在任何组件绘制前启用系统级 ClearType（LCD 亚像素），
     * 解决小字号锯齿问题。必须早于 L&F 与组件创建执行。
     */
    static {
        if (System.getProperty("awt.useSystemAAFontSettings") == null) {
            System.setProperty("awt.useSystemAAFontSettings", "on");
        }
        if (System.getProperty("swing.aatext") == null) {
            System.setProperty("swing.aatext", "true");
        }
    }

    /**
     * 注册主题到管理器。
     * <p>
     * 第一个注册的主题会自动成为当前主题。
     * </p>
     *
     * @param theme 要注册的主题实例
     * @throws IllegalArgumentException 如果 theme 为 null
     */
    /**
     * 获取全局密度档（W3-2；默认 DEFAULT = 历史 40/32/28 梯）。
     *
     * @return 密度档
     */
    public static Density getDensity() { return density; }

    /**
     * 设置全局密度档：变化时复用主题变更广播（old==new==当前主题；{@link Theme#getControlHeight}
     * 档位唯一来源联动）。
     *
     * <p>
     * 线程契约（开发规范 §6.2，{@link org.swelement.core.GlobalSwitch}）：调用线程是 EDT 或者没有窗口正在显示时，
     * 切换在调用线程上同步执行；有窗口正在显示而从别的线程调用时，切换投递到 EDT、稍后才生效，并告警一次。
     * null 校验留在调用线程上。
     *
     * @param d 密度档
     * @throws IllegalArgumentException d 为 null
     */
    public static void setDensity(final Density d) {
        if (d == null) throw new IllegalArgumentException("density must not be null");
        GlobalSwitch.run("ThemeManager.setDensity", new Runnable() { public void run() {
            if (d == density) return;
            density = d;
            Theme cur = getCurrent();
            fireThemeChanged(cur, cur);
        }});
    }

    /** Register a theme. The first registered theme becomes the default current theme.
     * synchronized：多线程注册时「第一个注册的成为当前主题」和 {@link #ensureDefaultTheme} 的幂等都靠它。
     * @param theme 要注册的主题实例 */
    public static synchronized void registerTheme(Theme theme) {
        if (theme == null) {
            throw new IllegalArgumentException("theme must not be null");
        }
        themes.put(theme.getName(), theme);
        if (current == null) {
            current = theme;
        }
    }

    /**
     * 获取当前主题。
     * <p>
     * 首次调用时会懒加载注册默认主题（ElementLightTheme），确保始终返回有效主题。
     * </p>
     *
     * @return 当前主题实例
     */
    /** Get the current theme. Lazily registers the default theme on first access so that
     *  even callers running before any component has been constructed get a valid theme.
     * @return 当前主题实例 */
    public static Theme getCurrent() {
        Theme t = current;
        if (t == null) {
            ensureDefaultTheme();     // synchronized：两个线程同时首访也只注册一轮
            t = current;
        }
        return t;
    }

    /**
     * 切换到指定名称的主题。
     * <p>
     * 切换成功后会通知所有监听器。如果切换到同名主题，则不触发通知。
     * </p>
     *
     * @param themeName 目标主题名称
     * @throws IllegalArgumentException 如果 themeName 为 null 或主题未注册
     */
    /** Switch to a different theme by name. Notifies all listeners.
     * <p>
     * 线程契约（开发规范 §6.2，{@link org.swelement.core.GlobalSwitch}）：调用线程是 EDT 或者没有窗口正在显示时，
     * 切换在调用线程上同步执行；有窗口正在显示而从别的线程调用时，切换投递到 EDT、稍后才生效，并告警一次。
     * 参数校验留在调用线程上；「同名不切换」在真正执行时判断。
     *
     * @param themeName 目标主题名称
     * @throws IllegalArgumentException if not found */
    public static void setCurrent(final String themeName) {
        if (themeName == null) {
            throw new IllegalArgumentException("themeName must not be null");
        }
        if (themes.get(themeName) == null) {
            throw new IllegalArgumentException("theme not found: " + themeName);
        }
        GlobalSwitch.run("ThemeManager.setCurrent", new Runnable() { public void run() {
            Theme newTheme = themes.get(themeName);
            Theme oldTheme = current;
            if (newTheme == null || (oldTheme != null && oldTheme.getName().equals(themeName))) {
                return;   // 校验之后主题没了（本库没有注销接口，防御）；同名不触发通知
            }
            ThemeTransition.crossFade(new Runnable() { public void run() {
                current = newTheme;
                fireThemeChanged(oldTheme, newTheme);
            }});
        }});
    }

    /**
     * 获取所有已注册主题的名称列表。
     *
     * @return 主题名称列表，按注册顺序排列
     */
    /** Get list of all registered theme names (in registration order).
     * @return 主题名称列表，按注册顺序排列 */
    public static List<String> getAvailableThemes() {
        synchronized (themes) {
            return new ArrayList<String>(themes.keySet());
        }
    }

    /**
     * 添加主题变更监听器。
     *
     * @param listener 监听器实例，为 null 时忽略
     */
    /** Add a theme change listener. Safe to call with null (ignored). Idempotent per listener
     *  instance（identity 去重）：组件 addNotify 重注册与 removeNotify 摘除成对而不双挂，
     *  不重复回调、不残留幽灵监听。
     * @param listener 监听器实例，为 null 时忽略 */
    public static void addThemeChangeListener(ThemeChangeListener listener) {
        listeners.add(listener);   // null 忽略 + identity 去重幂等（WeakListenerList 语义）
    }

    /**
     * 移除主题变更监听器。
     *
     * @param listener 要移除的监听器实例
     */
    /** Remove a theme change listener. Safe to call with null (ignored).
     * @param listener 要移除的监听器实例 */
    public static void removeThemeChangeListener(ThemeChangeListener listener) {
        listeners.remove(listener);   // null 忽略、幂等
    }

    /**
     * 确保默认主题已注册。
     * <p>
     * 幂等注册两个内置主题（{@link ElementLightTheme} 与 {@link ElementDarkTheme}）：
     * 缺失哪个就补注册哪个，已注册的不动，current 始终保持为第一个注册的主题（element-light）。
     * </p>
     */
    /** Ensure default themes are registered. Idempotently registers the two built-in themes
     *  (element-light + element-dark); missing ones are added, existing ones untouched. */
    public static synchronized void ensureDefaultTheme() {
        // 先把缺的内置主题注册全，最后才发布 current：current 是 volatile，经 getCurrent() 拿到
        // 非 null 的线程必然同时看到两个内置主题都已注册（若走 registerTheme，注册 element-light
        // 时就把 current 置为非 null，并发方此刻 setCurrent("element-dark") 会吃「theme not found」）
        if (!themes.containsKey("element-light")) {
            themes.put("element-light", new ElementLightTheme());
        }
        if (!themes.containsKey("element-dark")) {
            themes.put("element-dark", new ElementDarkTheme());
        }
        if (current == null) {
            current = themes.get("element-light");
        }
    }

    /**
     * 触发主题变更事件，通知所有监听器。
     *
     * @param oldTheme 旧主题
     * @param newTheme 新主题
     */
    private static void fireThemeChanged(Theme oldTheme, Theme newTheme) {
        // 活监听器快照（顺带清理死引用），单个监听器异常不影响其他
        List<ThemeChangeListener> snapshot = listeners.snapshot();
        for (ThemeChangeListener l : snapshot) {
            try {
                l.onThemeChanged(oldTheme, newTheme);
            } catch (RuntimeException e) {
                // 单个监听器异常不影响其他——但留痕（批二十一复审：空 catch 零日志）；
                // B7：附监听器类名（半构造僵尸/真缺陷一眼定位）
                LOG.warn("theme listener " + l.getClass().getName() + " threw: " + e);
            }
        }
    }

    /**
     * 主题变更监听器接口。
     * <p>
     * 实现此接口以监听主题切换事件，用于更新组件样式。
     * </p>
     */
    /** Listener interface for theme change events. */
    public interface ThemeChangeListener {

        /**
         * 主题变更时调用。
         *
         * @param oldTheme 旧主题
         * @param newTheme 新主题
         */
        void onThemeChanged(Theme oldTheme, Theme newTheme);
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        // 保存现场
        Map<String, Theme> savedThemes = new LinkedHashMap<String, Theme>(themes);
        Theme savedCurrent = current;
        List<ThemeChangeListener> savedListeners = listeners.snapshot();

        try {
            // 重置状态用于测试
            themes.clear();
            current = null;
            listeners.clear();

            // 测试1: null 主题抛 IllegalArgumentException
            try {
                registerTheme(null);
                assert false : "registerTheme(null) should throw";
            } catch (IllegalArgumentException expected) { /* ok */ }

            // 测试2: 注册第一个主题成为 current
            Theme themeA = new MockTheme("theme-a");
            registerTheme(themeA);
            assert getCurrent() == themeA : "first registered should be current";

            // 测试3: 注册第二个不改变 current
            Theme themeB = new MockTheme("theme-b");
            registerTheme(themeB);
            assert getCurrent() == themeA : "second register should not change current";

            // 测试4: getAvailableThemes 返回正确顺序
            List<String> available = getAvailableThemes();
            assert available.size() == 2 : "should have 2 themes";
            assert "theme-a".equals(available.get(0)) : "first should be theme-a";
            assert "theme-b".equals(available.get(1)) : "second should be theme-b";

            // 测试5: setCurrent 切换并触发监听器
            final Theme[] oldRef = new Theme[1];
            final Theme[] newRef = new Theme[1];
            final int[] count = new int[1];
            ThemeChangeListener listener = new ThemeChangeListener() {
                public void onThemeChanged(Theme oldTheme, Theme newTheme) {
                    oldRef[0] = oldTheme;
                    newRef[0] = newTheme;
                    count[0]++;
                }
            };
            addThemeChangeListener(listener);

            setCurrent("theme-b");
            assert getCurrent() == themeB : "current should be theme-b";
            assert count[0] == 1 : "listener should be called once";
            assert oldRef[0] == themeA : "old theme should be theme-a";
            assert newRef[0] == themeB : "new theme should be theme-b";

            // 测试6: 切换到相同主题不触发通知
            count[0] = 0;
            setCurrent("theme-b");
            assert count[0] == 0 : "same theme should not trigger listener";

            // 测试7: 移除监听器后不再触发
            removeThemeChangeListener(listener);
            count[0] = 0;
            setCurrent("theme-a");
            assert count[0] == 0 : "removed listener should not be called";

            // 测试8: 未知主题抛 IllegalArgumentException
            try {
                setCurrent("nonexistent");
                assert false : "setCurrent(nonexistent) should throw";
            } catch (IllegalArgumentException expected) { /* ok */ }

            // 测试9: null 主题名抛 IllegalArgumentException
            try {
                setCurrent(null);
                assert false : "setCurrent(null) should throw";
            } catch (IllegalArgumentException expected) { /* ok */ }

            // 测试10: 监听器异常不影响其他监听器
            ThemeChangeListener badListener = new ThemeChangeListener() {
                public void onThemeChanged(Theme oldTheme, Theme newTheme) {
                    throw new RuntimeException("bad listener");
                }
            };
            ThemeChangeListener goodListener = new ThemeChangeListener() {
                public void onThemeChanged(Theme oldTheme, Theme newTheme) {
                    count[0]++;
                }
            };
            count[0] = 0;
            addThemeChangeListener(badListener);
            addThemeChangeListener(goodListener);
            setCurrent("theme-b");
            assert count[0] == 1 : "good listener should still be called after bad one throws";
            removeThemeChangeListener(badListener);
            removeThemeChangeListener(goodListener);

            // 测试11: ensureDefaultTheme 幂等注册双主题（light/dark）
            themes.clear();
            current = null;
            ensureDefaultTheme();
            assert getCurrent() != null : "ensureDefaultTheme should register a theme";
            assert "element-light".equals(getCurrent().getName()) : "default current theme should be element-light";
            assert themes.containsKey("element-light") : "element-light should be registered";
            assert themes.containsKey("element-dark") : "element-dark should be registered";
            assert themes.size() == 2 : "ensureDefaultTheme should register exactly two built-in themes, actual=" + themes.size();
            // 再次调用不重复注册
            int sizeBefore = themes.size();
            ensureDefaultTheme();
            assert themes.size() == sizeBefore : "ensureDefaultTheme should not register again";
            // 部分缺失时只补注册缺失的那个（幂等语义）
            themes.remove("element-dark");
            current = themes.get("element-light");
            ensureDefaultTheme();
            assert themes.size() == 2 && themes.containsKey("element-dark")
                    : "ensureDefaultTheme should re-register only the missing theme";
            assert getCurrent() == themes.get("element-light")
                    : "ensureDefaultTheme must not change current when light exists";
            // 注册顺序：light → dark
            List<String> builtIn = new ArrayList<String>(themes.keySet());
            assert "element-light".equals(builtIn.get(0)) && "element-dark".equals(builtIn.get(1))
                    : "built-in themes registration order mismatch: " + builtIn;

            // 测试12: 双主题 setCurrent 往返
            setCurrent("element-dark");
            assert "element-dark".equals(getCurrent().getName()) : "should switch to element-dark";
            assert getCurrent().isDark() : "element-dark should be dark";
            setCurrent("element-light");
            assert "element-light".equals(getCurrent().getName()) : "should switch back to element-light";

            // 测试12.5: map 层派生 token —— light 保留历史字面值（组件迁移渲染逐位不变），
            // dark 为派生公式（AntD map token 语义：seed→map 派生，组件禁止直写字面值）
            setCurrent("element-light");
            Theme lightT = getCurrent();
            assert lightT.getPrimaryFillTint().getRGB() == new Color(0xEC, 0xF5, 0xFF).getRGB()
                    : "light primaryFillTint 应为历史字面值 #ECF5FF";
            assert lightT.getPrimaryBorderTint().getRGB() == new Color(0xC6, 0xE2, 0xFF).getRGB()
                    : "light primaryBorderTint 应为历史字面值 #C6E2FF";
            assert lightT.getPrimaryTextDeep().getRGB() == new Color(0x1D, 0x6F, 0xB5).getRGB()
                    : "light primaryTextDeep 应为历史字面值 #1D6FB5";
            // link token（审核 §三.2 补缺）：默认 primary 同源 + hover 深化
            assert lightT.getLink().getRGB() == lightT.getPrimary().getRGB()
                    : "link 默认应与 primary 同源（Element 惯例）";
            assert lightT.getLinkHover().getRGB() == lightT.getPrimaryTextDeep().getRGB()
                    : "linkHover 默认应为 primaryTextDeep";
            setCurrent("element-dark");
            Theme darkT = getCurrent();
            Color dp = darkT.getPrimary();
            assert darkT.getPrimaryFillTint().equals(new Color(dp.getRed(), dp.getGreen(), dp.getBlue(), 18))
                    : "dark primaryFillTint 应为 α18 主色";
            assert darkT.getPrimaryBorderTint().getAlpha() == 255
                    : "dark primaryBorderTint 应为不透明（可作 lerp 终点）";
            assert darkT.getPrimaryTextDeep().getRGB()
                    == org.swelement.core.ElementTheme.ensureContrast(dp, darkT.getFillBlank(), 4.5f).getRGB()
                    : "dark primaryTextDeep 应为 ensureContrast 派生";
            setCurrent("element-light");

            // 测试12.55（perf 2026-09-29）: 派生 token 落两内置主题 static final 字段 ——
            // (a) 连取两次同实例（paint 期取 token 零分配、零派生计算）；
            // (b) 值与接口默认公式逐位相等（字段构造期由同一公式算出，防缓存错值）。
            // hover/press 表面派生为参数化方法，无法落单值字段，以值键 LRU 缓存
            // 覆写达成同等的「同参同实例」保证。
            for (Theme t : new Theme[]{ lightT, darkT }) {
                String n = t.getName();
                assert t.getDangerText() == t.getDangerText() : n + " dangerText 应为同实例（static final 字段）";
                assert t.getPrimaryFillTint() == t.getPrimaryFillTint() : n + " primaryFillTint 应为同实例";
                assert t.getPrimaryBorderTint() == t.getPrimaryBorderTint() : n + " primaryBorderTint 应为同实例";
                assert t.getPrimaryTextDeep() == t.getPrimaryTextDeep() : n + " primaryTextDeep 应为同实例";
                assert t.getTooltipDarkBg() == t.getTooltipDarkBg() : n + " tooltipDarkBg 应为同实例";
                assert t.getTooltipDarkFg() == t.getTooltipDarkFg() : n + " tooltipDarkFg 应为同实例";
                // (b) 值与接口默认公式逐位相等（覆写只许缓存，不许改值）
                assert t.getDangerText().getRGB() == org.swelement.core.ElementTheme.ensureContrast(
                        t.getDanger(), t.getFillBlank(), 4.5f).getRGB()
                        : n + " dangerText 值应等于接口默认公式派生";
                assert t.getTooltipDarkBg().getRGB() == new Color(0x30, 0x31, 0x33).getRGB()
                        : n + " tooltipDarkBg 值应等于默认字面值 #303133";
                assert t.getTooltipDarkFg().equals(Color.WHITE) : n + " tooltipDarkFg 值应为白";
                // hover/press：同参同实例 + 值与默认公式逐位一致
                Color surfaceProbe = new Color(0x40, 0x9E, 0xFF);
                assert t.hoverSurface(surfaceProbe) == t.hoverSurface(surfaceProbe)
                        : n + " hoverSurface 同参应命中缓存同实例";
                assert t.pressSurface(surfaceProbe) == t.pressSurface(surfaceProbe)
                        : n + " pressSurface 同参应命中缓存同实例";
                assert t.hoverSurface(surfaceProbe).equals(
                        org.swelement.core.ElementTheme.lighten(surfaceProbe, 0.2f))
                        : n + " hoverSurface 值应等于默认公式（lighten 0.2）";
                assert t.pressSurface(surfaceProbe).equals(
                        org.swelement.core.ElementTheme.darken(surfaceProbe, 0.9f))
                        : n + " pressSurface 值应等于默认公式（darken 0.9）";
            }

            // 测试12.6: 阴影 token 单源（视觉轮 2026-09-28，值不变迁移）——AstCard 自绘
            // 阴影 baseAlpha 历史字面值 HOVER=52/ALWAYS=30 原值入 token（sm/md 档，javadoc
            // 引 guidelines「阴影现状与目标档位」节），双主题统一 default、不覆写即继承
            for (Theme t : themes.values()) {
                assert t.getShadowAlphaSm() == 22
                        : t.getName() + " shadowAlphaSm 应为调轻后字面值 22, got " + t.getShadowAlphaSm();
                assert t.getShadowAlphaMd() == 40
                        : t.getName() + " shadowAlphaMd 应为调轻后字面值 40, got " + t.getShadowAlphaMd();
            }

            // 测试12.7: 交互延迟 token 族（2026-10-23 高级交互 I4）——延迟非动画，独立成族；
            // 双主题统一 default、不覆写即继承；焦点环 token 委托 primaryTextDeep（同实例语义）
            Theme delayProbe = new MockTheme("delay-probe");
            assert delayProbe.getDelayTooltipShow() == 300 : "delayTooltipShow should be 300";
            assert delayProbe.getDelayPopoverShow() == 200 : "delayPopoverShow should be 200";
            assert delayProbe.getDelayPopoverHide() == 120 : "delayPopoverHide should be 120";
            assert delayProbe.getDelayMenuOpen() == 300 : "delayMenuOpen should be 300";
            assert delayProbe.getDelayDebounce() == 200 : "delayDebounce should be 200";
            for (Theme t : themes.values()) {
                assert t.getDelayTooltipShow() == 300 && t.getDelayPopoverShow() == 200
                        && t.getDelayPopoverHide() == 120 && t.getDelayMenuOpen() == 300
                        && t.getDelayDebounce() == 200
                        : "delay tokens must be uniform across themes: " + t.getName();
                assert t.getFocusRing().equals(t.getPrimaryTextDeep())
                        : t.getName() + " focusRing 应委托 primaryTextDeep";
            }

            // 测试12.8: 控件边框墨 token（Wave3 ⑥ 2026-11-10，1.4.11 ≥3:1）——默认公式
            // ensureContrast(borderBase, fillBlank, 3f)；内置主题 static final 覆写
            //（同实例 + 值与默认公式逐位相等双锚定，getDangerText 族同款先例）
            for (Theme t : themes.values()) {
                assert t.getControlBorder() == t.getControlBorder()
                        : t.getName() + " controlBorder 应为同实例（static final 字段）";
                assert t.getControlBorder().getRGB() == org.swelement.core.ElementTheme.ensureContrast(
                        t.getBorderBase(), t.getFillBlank(), 3f).getRGB()
                        : t.getName() + " controlBorder 值应等于默认公式派生";
                org.swelement.core.ElementTheme.assertContrast(t.getControlBorder(), t.getFillBlank(),
                        t.getName() + " controlBorder vs fillBlank (1.4.11)", 3f);
                // 轨道/底槽墨（N5/N6 轨道族 token）：同 instance+值双锚定 + ≥3:1
                assert t.getTrackBg() == t.getTrackBg()
                        : t.getName() + " trackBg 应为同实例（static final 字段）";
                assert t.getTrackBg().getRGB() == org.swelement.core.ElementTheme.ensureContrast(
                        t.getBorderLighter(), t.getFillBlank(), 3f).getRGB()
                        : t.getName() + " trackBg 值应等于默认公式派生";
                org.swelement.core.ElementTheme.assertContrast(t.getTrackBg(), t.getFillBlank(),
                        t.getName() + " trackBg vs fillBlank (1.4.11)", 3f);
            }

            // 测试13: 间距 token 体系 —— 接口 default 值精确断言（4/8pt 栅格、Airbnb 式克制集，
            // 全主题统一值、不随明暗变化，不覆写即继承）
            Theme mock = new MockTheme("token-probe");
            assert mock.getSpaceXs() == 4 : "spaceXs should be 4";
            assert mock.getSpaceSm() == 8 : "spaceSm should be 8";
            assert mock.getSpaceMd() == 16 : "spaceMd should be 16";
            assert mock.getSpaceLg() == 24 : "spaceLg should be 24";
            assert mock.getSpaceXl() == 32 : "spaceXl should be 32";
            assert mock.getSpaceXxl() == 48 : "spaceXxl should be 48";
            // 两个内置主题间距 token 必须与接口默认值逐一相同（明暗一致）
            for (Theme t : themes.values()) {
                assert t.getSpaceXs() == 4 && t.getSpaceSm() == 8 && t.getSpaceMd() == 16
                        && t.getSpaceLg() == 24 && t.getSpaceXl() == 32 && t.getSpaceXxl() == 48
                        : "spacing tokens must be uniform across themes: " + t.getName();
            }
            // 语义间距层（spacing-semantic T1）：用途命名，只引用尺码层（semantic → primitive）。
            // 断言映射关系本身（而非像素值），尺码层取值已由上方断言精确锚定
            assert mock.getSpaceInline() == mock.getSpaceSm() : "spaceInline should alias spaceSm";
            assert mock.getSpaceElement() == mock.getSpaceMd() : "spaceElement should alias spaceMd";
            assert mock.getSpaceGroup() == mock.getSpaceLg() : "spaceGroup should alias spaceLg";
            assert mock.getSpaceSection() == mock.getSpaceXxl() : "spaceSection should alias spaceXxl";
            // 内置主题同样继承语义映射（不覆写 = 全主题统一）
            for (Theme t : themes.values()) {
                assert t.getSpaceInline() == t.getSpaceSm() && t.getSpaceElement() == t.getSpaceMd()
                        && t.getSpaceGroup() == t.getSpaceLg() && t.getSpaceSection() == t.getSpaceXxl()
                        : "semantic spacing must alias scale tokens uniformly: " + t.getName();
            }

            // 测试14: 排版预设 —— 派生自三档字体（14/16/18），不做第二套字号来源
            assert mock.getFontTitle().equals(mock.getFontLarge()) : "fontTitle should derive from fontLarge";
            assert mock.getFontSubtitle().equals(mock.getFontBase().deriveFont(Font.BOLD))
                    : "fontSubtitle should be fontBase bolded";
            assert mock.getFontSubtitle().getStyle() == Font.BOLD : "fontSubtitle style should be BOLD";
            assert mock.getFontBody().equals(mock.getFontBase()) : "fontBody should equal fontBase";
            assert mock.getFontBody().getStyle() == Font.PLAIN : "fontBody style should be PLAIN";
            assert mock.getFontCaption().equals(mock.getFontSmall()) : "fontCaption should equal fontSmall";
            // 内置主题的预设派生关系一致
            for (Theme t : themes.values()) {
                assert t.getFontTitle().equals(t.getFontLarge()) : "fontTitle derivation: " + t.getName();
                assert t.getFontSubtitle().equals(t.getFontBase().deriveFont(Font.BOLD))
                        : "fontSubtitle derivation: " + t.getName();
                assert t.getFontSubtitle().getStyle() == Font.BOLD : "fontSubtitle BOLD: " + t.getName();
                assert t.getFontBody().equals(t.getFontBase()) : "fontBody derivation: " + t.getName();
                assert t.getFontCaption().equals(t.getFontSmall()) : "fontCaption derivation: " + t.getName();
            }

            // 测试15: 浮层/卡片表面 token（overlaySurface）—— light=0xFFFFFF（与浅色 fillBlank 等值，
            // 零视觉变化）、dark=0x262727（提亮一级，与 fillLight 同源的 EP 暗色弹层标准色）
            assert themes.get("element-light").getOverlaySurface().getRGB() == new Color(0xFFFFFF).getRGB()
                    : "element-light overlaySurface should be 0xFFFFFF";
            assert themes.get("element-light").getOverlaySurface().getRGB()
                    == themes.get("element-light").getFillBlank().getRGB()
                    : "light overlaySurface must equal light fillBlank (zero visual change)";
            assert themes.get("element-dark").getOverlaySurface().getRGB() == new Color(0x262727).getRGB()
                    : "element-dark overlaySurface should be 0x262727";
            assert themes.get("element-dark").getOverlaySurface().getRGB()
                    != themes.get("element-dark").getFillBlank().getRGB()
                    : "dark overlaySurface must differ from dark fillBlank (layering)";

            // 测试16: 危险文字色 token（dangerText，红字文本 AA 修复）——
            // light = 接口默认派生（ensureContrast(danger, fillBlank, 4.5) → #BE5454，对白底 4.58:1）；
            // dark = 覆写别名 getDanger（danger 对 0x141414 已 6.36:1）
            Color lightDangerText = themes.get("element-light").getDangerText();
            assert lightDangerText.getRGB() == new Color(0xBE5454).getRGB()
                    : "element-light dangerText should be deepened danger 0xBE5454, got " + lightDangerText;
            assert lightDangerText.getRGB() != themes.get("element-light").getDanger().getRGB()
                    : "light dangerText must differ from raw danger (AA 修复前提)";
            org.swelement.core.ElementTheme.assertContrast(lightDangerText,
                    themes.get("element-light").getFillBlank(), "element-light dangerText/白底");
            assert themes.get("element-dark").getDangerText().getRGB()
                    == themes.get("element-dark").getDanger().getRGB()
                    : "element-dark dangerText should alias getDanger (already AA on dark fillBlank)";
            // 默认派生互证：浅色常量锚定值必须能由 ensureContrast 复现（同一 ElementTheme.luminance 口径）
            assert lightDangerText.getRGB() == org.swelement.core.ElementTheme.ensureContrast(
                    themes.get("element-light").getDanger(),
                    themes.get("element-light").getFillBlank(), 4.5f).getRGB()
                    : "light dangerText must equal ensureContrast derivation";

            // 测试17（A1 · 2026-10-26）: 弱引用泄漏防护——离屏注册、强引用即弃 → GC 后自动出表。
            // 经独立方法注册（帧弹出即无强引用；内联 new 有栈槽驻留风险）。
            int leakBase = listeners.liveCount();
            registerOffscreenListenerProbe();
            assert listeners.liveCount() == leakBase + 1 : "离屏注册后活监听器应 +1";
            boolean purged = false;
            for (int i = 0; i < 50 && !purged; i++) {
                System.gc();
                try { Thread.sleep(10); } catch (InterruptedException ignore) { }
                purged = listeners.liveCount() == leakBase;
            }
            assert purged : "离屏监听器应随 GC 自动出表（A1 弱引用注册表）";

            System.out.println("ThemeManager self-check OK");
        } finally {
            // 恢复现场
            themes.clear();
            themes.putAll(savedThemes);
            current = savedCurrent;
            listeners.clear();
            for (ThemeChangeListener l : savedListeners) listeners.add(l);
        }
    }

    /**
     * 自检入口：执行 {@code selfCheck()}——注册/默认主题/切换/监听通知、
     * 派生 token 双主题回归等断言，结束后恢复注册表现场
     * （用法：{@code java -ea org.swelement.core.theme.ThemeManager}）。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        selfCheck();
    }

    /** A1 泄漏探针：独立方法内离屏注册（帧弹出即无强引用）。 */
    private static void registerOffscreenListenerProbe() {
        addThemeChangeListener(new ThemeChangeListener() {
            /** 空回调（仅注册表语义测试用）。 */
            public void onThemeChanged(Theme oldTheme, Theme newTheme) { }
        });
    }

    // 自检用的 Mock 主题
    private static class MockTheme implements Theme {
        private final String name;

        MockTheme(String name) {
            this.name = name;
        }

        /**
         * Mock 主题名（构造注入的自检桩，验证注册与切换按名寻址）。
         *
         * @return 构造时传入的固定名串
         */
        public String getName() { return name; }
        /**
         * 主色桩值：AWT {@code Color.BLUE}（自检 Mock 主题，非设计 token）。
         *
         * @return Color.BLUE
         */
        public Color getPrimary() { return Color.BLUE; }
        /**
         * 成功色桩值：AWT {@code Color.GREEN}。
         *
         * @return Color.GREEN
         */
        public Color getSuccess() { return Color.GREEN; }
        /**
         * 警告色桩值：AWT {@code Color.YELLOW}。
         *
         * @return Color.YELLOW
         */
        public Color getWarning() { return Color.YELLOW; }
        /**
         * 危险色桩值：AWT {@code Color.RED}。
         *
         * @return Color.RED
         */
        public Color getDanger() { return Color.RED; }
        /**
         * 信息色桩值：AWT {@code Color.GRAY}。
         *
         * @return Color.GRAY
         */
        public Color getInfo() { return Color.GRAY; }
        /**
         * 主文字色桩值：AWT {@code Color.BLACK}。
         *
         * @return Color.BLACK
         */
        public Color getTextPrimary() { return Color.BLACK; }
        /**
         * 常规文字色桩值：AWT {@code Color.DARK_GRAY}。
         *
         * @return Color.DARK_GRAY
         */
        public Color getTextRegular() { return Color.DARK_GRAY; }
        /**
         * 次要文字色桩值：AWT {@code Color.GRAY}。
         *
         * @return Color.GRAY
         */
        public Color getTextSecondary() { return Color.GRAY; }
        /**
         * 占位文字色桩值：AWT {@code Color.LIGHT_GRAY}。
         *
         * @return Color.LIGHT_GRAY
         */
        public Color getTextPlaceholder() { return Color.LIGHT_GRAY; }
        /**
         * 禁用文字色桩值：AWT {@code Color.LIGHT_GRAY}（与占位同值）。
         *
         * @return Color.LIGHT_GRAY
         */
        public Color getTextDisabled() { return Color.LIGHT_GRAY; }
        /**
         * 基础边框色桩值：AWT {@code Color.GRAY}。
         *
         * @return Color.GRAY
         */
        public Color getBorderBase() { return Color.GRAY; }
        /**
         * 浅色边框桩值：AWT {@code Color.LIGHT_GRAY}。
         *
         * @return Color.LIGHT_GRAY
         */
        public Color getBorderLight() { return Color.LIGHT_GRAY; }
        /**
         * 更浅边框桩值：AWT {@code Color.WHITE}。
         *
         * @return Color.WHITE
         */
        public Color getBorderLighter() { return Color.WHITE; }
        /**
         * 空白填充桩值：AWT {@code Color.WHITE}。
         *
         * @return Color.WHITE
         */
        public Color getFillBlank() { return Color.WHITE; }
        /**
         * 基础填充桩值：AWT {@code Color.LIGHT_GRAY}。
         *
         * @return Color.LIGHT_GRAY
         */
        public Color getFillBase() { return Color.LIGHT_GRAY; }
        /**
         * 浅色填充桩值：AWT {@code Color.WHITE}。
         *
         * @return Color.WHITE
         */
        public Color getFillLight() { return Color.WHITE; }
        /**
         * 小圆角桩值（与内置主题一致的 2px）。
         *
         * @return 2（px）
         */
        public int getRadiusSmall() { return 2; }
        /**
         * 基础圆角桩值（与内置主题一致的 4px）。
         *
         * @return 4（px）
         */
        public int getRadiusBase() { return 4; }
        /**
         * 大圆角桩值（与内置主题一致的 8px）。
         *
         * @return 8（px）
         */
        public int getRadiusLarge() { return 8; }
        /**
         * 小号字体桩值：Dialog 13px PLAIN（每次新建，自检用量可忽略）。
         *
         * @return 新建的 Font 实例
         */
        public Font getFontSmall() { return new Font("Dialog", Font.PLAIN, 13); }
        /**
         * 基础字体桩值：Dialog 14px PLAIN。
         *
         * @return 新建的 Font 实例
         */
        public Font getFontBase() { return new Font("Dialog", Font.PLAIN, 14); }
        /**
         * 大号字体桩值：Dialog 17px PLAIN。
         *
         * @return 新建的 Font 实例
         */
        public Font getFontLarge() { return new Font("Dialog", Font.PLAIN, 17); }
        /**
         * 扩展颜色键查询桩：恒未命中（自检不消费扩展 token）。
         *
         * @param key 颜色键名（任意）
         * @return 恒 null
         */
        public Color getColor(String key) { return null; }
        /**
         * 扩展字体键查询桩：恒未命中。
         *
         * @param key 字体键名（任意）
         * @return 恒 null
         */
        public Font getFont(String key) { return null; }
    }
}
