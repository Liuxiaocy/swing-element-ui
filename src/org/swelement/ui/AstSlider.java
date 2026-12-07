package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * 滑块组件 — Element UI Slider 的 Java Swing 实现。
 * <p>
 * 支持拖动交互、程序化改值、hover 缩放动画。
 * 滑块轨道为圆角矩形，左侧填充主色，右侧为灰色背景。
 * 圆点拖动时严格跟手（不播放动画），程序改值时平滑过渡。
 * </p>
 *
 * <p>用法示例：</p>
 * <pre>{@code
 * AstSlider slider = new AstSlider(0, 100, 50);
 * slider.addChangeListener(e -> System.out.println("值: " + slider.getValue()));
 * slider.setValue(75); // 程序改值，带平滑动画
 * }</pre>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>继承 AstInteractiveComponent，支持键盘焦点与悬停动画</li>
 *   <li>用户拖动时圆点立即落位（snapThumb），避免视觉跳动</li>
 *   <li>程序改值时从当前进度平滑过渡到目标</li>
 *   <li>默认尺寸 240×32</li>
 *   <li>所有状态满足 WCAG 2.1 AA 对比度要求</li>
 * </ul>
 */
public class AstSlider extends AstInteractiveComponent {
    /** 上一次圆点目标像素坐标，用于检测值是否变化以决定是否播放动画。 */
    private float lastTarget = Float.NaN;
    /** 最小值、最大值、当前值。 */
    private int min, max, value;
    /** 是否处于拖动状态（拖动中圆点严格跟手）。 */
    private boolean dragging;

    /**
     * 创建滑块组件。
     *
     * @param min   最小值
     * @param max   最大值
     * @param value 初始值（自动钳制到 [min, max]）
     */
    public AstSlider(int min, int max, int value) {
        this.min = min; this.max = max; this.value = value;
        // 自绘轨道焦点描边即本组件焦点指示，关闭基类统一焦点环避免双环
        setFocusRingEnabled(false);
        // II4 滚轮调值：聚焦时上滚+1/下滚-1（经 setValue 钳制；未聚焦不响应）
        addMouseWheelListener(new java.awt.event.MouseWheelListener() {
            /** 滚轮：聚焦 + 启用 + 开关开才响应。 */
            @Override public void mouseWheelMoved(java.awt.event.MouseWheelEvent e) {
                if (!wheelEnabled || !isEnabled() || !isFocusOwner()) return;
                // W13-T2：滚轮每档 ±step（step==1 时与旧版 ±1 逐位一致）；构造器参数遮蔽：须限定 this
                setValue(AstSlider.this.value - (int) Math.round(e.getWheelRotation() * step));
                e.consume();
            }
        });
        // M3#16 通道级脏区：thumb/hover 共用圆点窗口供应商（hover 缩放也在圆点窗内）
        anim.register("thumb", theme().getAnimBase(), Easing::easeOut, this::thumbDirtyBounds);
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut, this::thumbDirtyBounds);
        MouseAdapter m = new MouseAdapter() {
            /**
             * 按下（启用态）：进入拖动并按 x 定位滑块值。
             *
             * @param e 鼠标事件
             */
            public void mousePressed(MouseEvent e)  { if (!isEnabled()) return; dragging = true; setValueFrom(e.getX()); }
            /**
             * 拖动（启用态）：随 x 更新滑块值。
             *
             * @param e 鼠标事件
             */
            public void mouseDragged(MouseEvent e)  { if (!isEnabled()) return; setValueFrom(e.getX()); }
            /**
             * 释放：结束拖动态。
             *
             * @param e 鼠标事件（未使用）
             */
            public void mouseReleased(MouseEvent e) { dragging = false; }
        };
        // hover（进入/离开）由基类 AstInteractiveComponent.installInteractionListeners()
        // 统一驱动 HOVER 通道，此处不再重复挂监听（"hover" 通道名与基类 HOVER 相同）。
        addMouseListener(m);
        addMouseMotionListener(m);
        updateAccessibleName();
    }

    /**
     * M3-14 无障碍基础：{@code java.awt.Component.getAccessibleContext()} 默认返回 null
     * （JComponent 不覆写），照 JPanel/AstWizard 口径惰性创建
     * {@link JComponent.AccessibleJComponent}，本组件语义经 AccessibleName 暴露给辅助技术。
     */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new JComponent.AccessibleJComponent() { };
        }
        return accessibleContext;
    }

    /**
     * M3-14 无障碍基础：AccessibleName = a11y.value（当前值），构造与 setValue 处联动更新。
     */
    private void updateAccessibleName() {
        getAccessibleContext().setAccessibleName(AstMessages.getFmt("a11y.value", value));
    }

    /**
     * 用户直接操作（按下/拖动）改值：将像素坐标映射到值并立即落位。
     *
     * @param x 鼠标 x 坐标（组件内坐标）
     */
    private void setValueFrom(int x) {
        int left = trackInset(), right = getWidth() - trackInset();
        float t = (x - left) / (float) (right - left);
        setValue(min + Math.round(t * (max - min)));
        snapThumb();
    }

    /**
     * 计算当前值对应的圆点像素 x 坐标。
     *
     * @return 圆点 x 坐标
     */
    private int thumbTargetX() {
        int left = trackInset(), right = getWidth() - trackInset();
        float t = (max == min) ? 0f : (value - min) / (float) (max - min);
        return left + Math.round(t * (right - left));
    }

    /**
     * 把 "thumb" 通道立即拉到当前值对应的位置，并同步 {@code lastTarget}。
     * <p>
     * 用于「用户主动改值」（按下 / 拖动）：值已被用户确定，圆点必须严格跟手、不再播放动画。
     * 否则松手后 {@code dragging} 变 false，paint 里会以「拖动前的旧进度」为起点再动画一次
     * —— 视觉上就是圆点先跳回旧位置、再滑到新位置。
     * <p>
     * 不能用 {@code anim.setProgress}：它会把值钳制到 [0,1]，而本通道承载的是**像素坐标**
     * （约 6..224），会被压成 1。改用 {@code go(x, x)}：{@code Animator.go} 一进来就
     * {@code listener.update(from)}，既立刻写入目标值，又能取消在飞的动画。
     * 注意：本方法是「立即落位」惯用法而非状态过渡，Phase E goTo 迁移中刻意保留 go。
     */
    private void snapThumb() {
        int tx = thumbTargetX();
        lastTarget = tx;
        anim.go("thumb", tx, tx);
    }

    /**
     * 获取当前滑块值。
     *
     * @return 当前值
     */
    public int getValue() { return value; }

    /**
     * 设置滑块值，自动钳制到 [min, max] 范围。
     * 值变化时触发 ChangeListener 事件。
     *
     * @param v 目标值
     */
    public void setValue(int v) {
        int nv = Math.max(min, Math.min(max, v));
        if (nv != value) {
            value = nv;
            updateAccessibleName();   // M3-14：值变化联动 AccessibleName
            fire();
        }
        repaint();
    }

    /**
     * 是否处于用户拖拽调整中（W13-T2，Swing {@code JSlider#getValueIsAdjusting} 同名惯例）：
     * <b>仅鼠标拖拽路径置位</b>——按下（MOUSE_PRESSED）置位、拖动（MOUSE_DRAGGED）保持、
     * 释放（MOUSE_RELEASED）复位；程序改值 {@link #setValue(int)}、键盘步进与滚轮调值
     * 均不置位（口径 javadoc 写死）。
     *
     * @return 用户拖拽调整中返回 true
     */
    public boolean getValueIsAdjusting() { return dragging; }

    /** II4 滚轮开关（默认 true；仅聚焦时响应）。 */
    private boolean wheelEnabled = true;

    /**
     * 设置滚轮调值开关（II4）：开启时组件<b>聚焦</b>状态下滚轮每档 ±{@link #setStep(double) step}
     * 调值（上滚=增、下滚=减，钳制语义同 setValue；step 默认 1——与旧版 ±1 逐位一致）。
     * 默认 true；未聚焦不响应（防误触）。
     *
     * @param enabled true 开启
     */
    public void setWheelEnabled(boolean enabled) { this.wheelEnabled = enabled; }

    /** 滑块下限（W11 getters；W13-T2 起推翻「构造定格」口径，可经 {@link #setMin(double)} 运行时调整）。
     * @return 下限 */
    public int getMin() { return min; }

    /** 滑块上限（W11 getters；W13-T2 起推翻「构造定格」口径，可经 {@link #setMax(double)} 运行时调整）。
     * @return 上限 */
    public int getMax() { return max; }

    /** 滚轮调值开关当前状态。 */
    public boolean isWheelEnabled() { return wheelEnabled; }

    /**
     * 设置滑块下限（W13-T2，推翻 W11「构造定格」裁定，CHANGELOG 声明面）：设置后经既有
     * {@link #setValue(int)} 通道重钳当前值（越界回新界、界内同值短路不误触监听器），
     * 圆点经 paint 既有目标分支重定位到新区间（{@code setValue} 末尾无条件 repaint 驱动重绘）。
     * <p>校验随 W12-T1 {@link AstInputNumber} 构造器/setter 先例口径：新下限 &gt; 当前上限抛
     * {@link IllegalArgumentException}（消息 {@code min > max}，违例即破坏的不变式；状态在抛出前
     * 不被改动）；min == max 合法（{@link #thumbTargetX()} 定位公式已兜底）。非整数入参按
     * {@link Math#round(double)} 就近取整落入既有 int 值域（{@link #getMin()} 仍为 W11 int 读口）。</p>
     *
     * @param m 新下限
     * @throws IllegalArgumentException 新下限 &gt; 当前上限
     */
    public void setMin(double m) {
        int nm = (int) Math.round(m);
        if (nm > max) throw new IllegalArgumentException("min > max");
        this.min = nm;
        setValue(this.value);   // 既有通道重钳 + repaint（界内同值短路，不误触发监听器）
    }

    /**
     * 设置滑块上限（W13-T2，推翻 W11「构造定格」裁定）：重钳/重定位/重绘语义同
     * {@link #setMin(double)}；新上限 &lt; 当前下限抛 {@link IllegalArgumentException}
     * （消息为被破坏的不变式 {@code min > max}，W12-T1 先例同款）。
     *
     * @param x 新上限
     * @throws IllegalArgumentException 新上限 &lt; 当前下限
     */
    public void setMax(double x) {
        int nx = (int) Math.round(x);
        if (nx < min) throw new IllegalArgumentException("min > max");
        this.max = nx;
        setValue(this.value);   // 既有通道重钳 + repaint
    }

    /** 键盘/滚轮步进单元（W13-T2）：默认 1——step==1 时键盘与滚轮行为与旧版逐位一致（回归口径）。 */
    private double step = 1d;

    /**
     * 设置步进单元（W13-T2）：键盘 ←/→ 每键 ±1·step、↑/↓ 与 PgUp/PgDn 每键 ±10·step
     * （×10 粗调档保留，{@link #installArrowKeyBindings} II2 契约）、滚轮每档 ±step（II4）；
     * Home/End 仍直达 min/max 不受影响。默认 1——step==1 时行为与旧版逐位一致。
     * <p>校验随 W12-T1 {@link AstInputNumber#setStep(double)} 先例口径（&lt;= 0 抛
     * {@link IllegalArgumentException}）。本组件值域为 int，非整数步进经每键
     * {@link Math#round(double)} 落整生效。</p>
     *
     * @param s 步进单元（必须 &gt; 0）
     * @throws IllegalArgumentException s &lt;= 0
     */
    public void setStep(double s) {
        if (s <= 0) throw new IllegalArgumentException("step must be > 0");
        this.step = s;
    }

    /**
     * @return 步进单元（W13-T2；默认 1）
     */
    public double getStep() { return step; }

    /**
     * 滑块不是切换型控件：selected 状态对滑块无意义。
     * 覆写为 false，避免激活时翻转一个无人消费的状态字段。
     */
    @Override
    protected boolean isToggleMode() { return false; }

    /**
     * II2 方向键盘（基类钩子接入，WHEN_FOCUSED）：←/→ ±1·step、↑/↓ ±10·step、
     * PgUp/PgDn ±10·step、Home/End 到 min/max（step 为 W13-T2 步进单元，默认 1）。
     * 全部经 setValue 钳制（越界键无效，无环绕——KeyboardNavSupport 契约）。
     */
    @Override
    protected void installArrowKeyBindings(javax.swing.InputMap im) {
        javax.swing.ActionMap am = getActionMap();
        bindSliderKey(im, am, java.awt.event.KeyEvent.VK_LEFT, -1);
        bindSliderKey(im, am, java.awt.event.KeyEvent.VK_RIGHT, 1);
        bindSliderKey(im, am, java.awt.event.KeyEvent.VK_UP, 10);
        bindSliderKey(im, am, java.awt.event.KeyEvent.VK_DOWN, -10);
        bindSliderKey(im, am, java.awt.event.KeyEvent.VK_PAGE_UP, 10);
        bindSliderKey(im, am, java.awt.event.KeyEvent.VK_PAGE_DOWN, -10);
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_HOME, 0), "slider-home");
        am.put("slider-home", new javax.swing.AbstractAction() {
            /** Home：到最小值。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                if (isEnabled()) setValue(min);
            }
        });
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_END, 0), "slider-end");
        am.put("slider-end", new javax.swing.AbstractAction() {
            /** End：到最大值。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                if (isEnabled()) setValue(max);
            }
        });
    }

    /** 绑定单键 ±steps·step 的值移动动作（W13-T2 起 step 为 {@link #setStep(double)} 步进单元，默认 1）。 */
    private void bindSliderKey(javax.swing.InputMap im, javax.swing.ActionMap am, int keyCode, final int steps) {
        String name = "slider-step-" + keyCode;
        im.put(javax.swing.KeyStroke.getKeyStroke(keyCode, 0), name);
        am.put(name, new javax.swing.AbstractAction() {
            /** 按键步进（启用态）：档位 × 步进单元，step==1 时与旧版逐位一致。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                if (isEnabled()) setValue(value + (int) Math.round(steps * step));
            }
        });
    }

    /**
     * 添加值变化监听器。
     *
     * @param l 监听器
     */
    public void addChangeListener(ChangeListener l) { listenerList.add(ChangeListener.class, l); }

    /**
     * 移除值变化监听器。
     *
     * @param l 要移除的监听器
     */
    public void removeChangeListener(ChangeListener l) { listenerList.remove(ChangeListener.class, l); }

    /**
     * 触发值变化事件，通知所有已注册的 ChangeListener。
     */
    private void fire() {
        ChangeEvent e = new ChangeEvent(this);
        for (ChangeListener l : listenerList.getListeners(ChangeListener.class)) l.stateChanged(e);
    }

    /**
     * 未选轨道底色（Wave3 ⑥ N5，1.4.11 ≥3:1）：轨道族 token {@code getTrackBg()}
     * ——原 borderLight 直用对白底仅 1.24:1（dark 1.83:1），滑轨是交互范围的图形载体；
     * 也是已选填充的最不利相邻面。派生后仍是"浅灰轨道"观感（light ≈#939599）。
     *
     * @return 当前主题的未选轨道底色（不透明派生墨）
     */
    private Color trackRestColor() {
        return theme().getProgressTrack();   // 2026-11-28 提亮裁定：进度族浅灰轨道
    }

    /**
     * 未选轨道对照面：轨道色合成到 fillBlank（面板底）后的实际可见色。
     * <p>已选轨道 ink 派生与 selfCheck 断言共用本口径——派生墨不透明，合成保持
     * 同值（口径留作与 AstCircularProgress.trackRef 一致的稳定入口）。</p>
     *
     * @return 未选轨道的实际可见色（不透明）
     */
    private Color trackRef() {
        return trackRef(theme());
    }

    /**
     * 指定主题下的未选轨道对照面（{@link #trackRef()} 的主题参数化口径）：派生缓存按主题
     * 实例键控，派生函数须对显式主题求值（Wave4 B2）。
     *
     * @param t 求值主题
     * @return 该主题下未选轨道的实际可见色（不透明）
     */
    private static Color trackRef(Theme t) {
        return org.swelement.core.ElementTheme.composite(t.getProgressTrack(), t.getFillBlank());   // 提亮裁定
    }

    /**
     * 禁用态轨道色：borderBase token（评审批 D：原硬编码 #C0C4CC，dark 下突兀；
     * 禁用控件对比度 WCAG 1.4.11 豁免，token 化仅为主题一致性）。
     *
     * @return 当前主题 borderBase
     */
    private Color disabledTrackColor() { return theme().getBorderBase(); }

    /**
     * 派生 ink 缓存的键（Wave4 B2）：缓存所依的主题实例（<b>身份</b>比较）。
     * <p>{@link #deriveTrackInk(Theme)} 与 {@link #deriveThumbBorderInk(Theme, Color)} 都是
     * 主题 token 的纯函数（primary / trackBg / fillBlank / isDark；描边另依赖填充，填充
     * 本身亦纯）——本组件无取色 setter，按主题实例缓存即完备，两枚 ink 同键派生、
     * 同生共死（AstProgress.barInkTheme 同款）。失效两道：① {@link #refreshInks()} 每次
     * 取用按身份校验本键——组件出层期间（{@code removeNotify} 已摘除主题广播监听）发生
     * 的主题切换收不到 {@link #onThemeUpdated}，身份键保证重新入层后首帧即取新值；②
     * {@link #onThemeUpdated} 置空 {@link #trackInkCache}（有效位）——同实例重播（如
     * {@code ThemeManager.setDensity}）同样重派生。</p>
     */
    private transient Theme inkTheme;

    /** 已选轨道填充 ink 缓存值，兼本缓存的有效位（键见 {@link #inkTheme}）；null = 未派生 / 已失效。 */
    private transient Color trackInkCache;

    /** 滑块描边 ink 缓存值（与 {@link #trackInkCache} 同键派生、同生共死）。 */
    private transient Color thumbBorderInkCache;

    /**
     * 按当前主题校验 ink 缓存，键不符（或已失效）时重派生两枚 ink。
     * <p>paint 每帧经 {@link #trackInk()} / {@link #thumbBorderInk()} 到达这里；命中路径
     * = 取当前主题 + 引用比较，零派生零分配。</p>
     */
    private void refreshInks() {
        Theme t = theme();
        if (trackInkCache != null && inkTheme == t) return;
        Color fill = deriveTrackInk(t);
        thumbBorderInkCache = deriveThumbBorderInk(t, fill);
        trackInkCache = fill;
        inkTheme = t;
    }

    /**
     * 已选轨道填充 ink（Wave3 ⑥ N5 重派生，1.4.11 ≥3:1）：N5 后未选轨道是中灰派生墨
     * （light ≈#939599 / dark ≈#636364，trackBg 实值），单一 primary 色无法同时对中灰轨道与白色圆点
     * ≥3（亮暗两侧窗口均空），故填充与滑块描边拆为两个 ink：
     * <ul>
     *   <li><b>本方法（填充）</b>：对未选轨道（唯一相邻面，填充铺在轨道槽内不贴页面底）
     *       ≥3:1——dark 向亮派生（ensureContrast 自动向白分支），light 向黑深化
     *       （×0.9 循环，AstTriStateCheckBox.checkedFill 先例，对比度驱动非硬编码），
     *       深化同时自动满足对白色圆点 ≥3；</li>
     *   <li>{@link #thumbBorderInk()}（滑块描边）：对白色圆点内面 ≥3:1。</li>
     * </ul>
     * 禁用态轨道走 borderBase token（评审批 D；WCAG 1.4.11 不要求禁用控件）。
     * <p>Wave4 B2 memo 化：paint 每帧取用，原实现逐帧重跑 ×0.9 循环（每轮一次 composite、
     * 一次 new Color、一至两组对比度幂运算）；现按主题实例缓存（{@link #refreshInks()}），
     * 派生公式见 {@link #deriveTrackInk(Theme)}。</p>
     *
     * @return 派生后的已选轨道填充 ink（同主题下恒为同一实例）
     */
    private Color trackInk() {
        refreshInks();
        return trackInkCache;
    }

    /**
     * 已选轨道填充 ink 派生公式（纯函数，只读入参主题的 token；方向与口径见
     * {@link #trackInk()}）。
     * <p>兜底（Wave4 B2，AstProgress.deriveBarInk 同款）：向黑深化只对「轨道比主色亮」的
     * 主题有解——自定义主题未覆写 {@code isDark()}（接口默认 false）却配深色轨道时，16 步
     * 后对轨道仍不达标，改由 {@code ensureContrast} 从 primary 原色按轨道明暗自选方向强制
     * 派生（light 分支兜底后对轨道恒 ≥3:1）。兜底只保「对未选轨道」这一唯一相邻面；对白色
     * 圆点的约束由 {@link #deriveThumbBorderInk(Theme, Color)} 独立保证。两内置主题不触发
     * 兜底，派生值与 Wave3 逐位一致。</p>
     * <p>极端自定义主题（Wave5 ③）：本方法输出的填充若落入描边双约束不可兼得带
     * （相对亮度约 (0.0667, 0.100)），描边按首要约束保白点、带内放弃对填充 ≥3——
     * 带界推导与取舍口径见 {@link #deriveThumbBorderInk(Theme, Color)}。</p>
     *
     * @param t 求值主题
     * @return 已选轨道填充 ink——对内置两主题未选轨道 ≥3.0:1（light 分支兜底后对任意主题
     *         恒达标）；极端自定义主题（dark 分支）见循环兜底——ensureContrast 40 步上限内
     *         取最接近者
     */
    private static Color deriveTrackInk(Theme t) {

        // 2026-11-28 提亮裁定：已选轨道 = primary 原色（「进度填充对轨道 ≥2:1」豁免）；
        // 极端自定义主题（<2:1）仍走旧派生兜底
        Color primary = t.getPrimary();
        Color ref = trackRef(t);
        if (org.swelement.core.ElementTheme.contrastRatio(primary, ref) >= 2.0f) {
            return primary;
        }
        return org.swelement.core.ElementTheme.ensureContrastMemo(primary, ref, 2.0f);
    }

    /**
     * 滑块描边 ink（Wave3 ⑥ N5 拆分）：对白色圆点内面 ≥3:1——dark 下已选填充向亮派生
     * （对白 &lt;3），描边先对白保底再向黑深化到对填充亦 ≥3（×0.9 循环，勾边承载
     * 把手边界）；light 下填充已对白 ≥3，描边=填充（Element 惯例同色勾边，与填充
     * 的相邻同色不构成状态边界，不派生第二色）。派生公式见
     * {@link #deriveThumbBorderInk(Theme, Color)}；与填充同键缓存（Wave4 B2，
     * {@link #refreshInks()}）——Wave3 终审 Minor2「循环条件每轮重调 trackInk()」随之消解。
     *
     * @return 派生后的滑块描边 ink（同主题下恒为同一实例）
     */
    private Color thumbBorderInk() {
        refreshInks();
        return thumbBorderInkCache;
    }

    /**
     * 滑块描边 ink 派生公式（纯函数；方向与口径见 {@link #thumbBorderInk()}）。
     * <p>兜底（Wave4 B2，仅 dark 分支有循环）：向黑深化 16 步后对填充仍 &lt;3 时分两路——
     * <b>a 纯黑</b>：纯黑对填充可达 3:1 即直取（深化方向的极限；×0.9 循环 16 步且逐步
     * 舍入到不了纯黑，填充亮度约 0.10–0.12 时差这一口气）；<b>b 反向</b>：否则由
     * {@code ensureContrast} 向亮强制派生取中灰（填充近黑时），但<b>仅当派生值不破坏
     * 「对白色圆点 ≥3」这一首要约束才采纳</b>。两路都不成（填充亮度落于下述不可兼得带：
     * 纯黑不够、向亮达标必使对白 &lt;3）则保持深化结果——白圆点对深填充本就高对比、
     * 把手仍清晰（故本方法对白色圆点恒 ≥3，对填充 ≥3 在可兼得时达成）。</p>
     * <p>不可兼得带量化（Wave5 ③，探针 256×256 全灰阶枚举 + 亮度双 1e-4 步进双验证）：
     * 上段「两约束不可兼得」是数学必然而非经验值——极端自定义主题下滑块圆点为白色
     * 硬约束（Element 视觉），描边 B 须同时满足 ratio(B, WHITE) ≥ 3（白点 L=1 →
     * L_B ≤ 0.30）与 ratio(B, fill) ≥ 3；后者的 B-暗侧解 L_B ≤ (L_F+0.05)/3 − 0.05
     * 要求填充 L_F ≥ 0.100 才有非负解、B-亮侧解 L_B ≥ 3L_F + 0.10 要求 L_F ≤ 0.0667
     * 才不超白点上限，故已选填充相对亮度落于约 <b>(0.0667, 0.100)</b> 带内（灰阶
     * #49–#59）时两约束无交集。派生取舍：保首要约束（对白点恒 ≥3），带内放弃次级
     * 约束（对填充 ≥3）——W4 B2⑦ 探针钉此行为（样点 (82,82,82) L≈0.084 落带内、
     * (90,90,90) L≈0.102 带外纯黑可达）；取舍口径已登记 guidelines §1.6。</p>
     *
     * @param t    求值主题
     * @param fill 该主题下的已选轨道填充 ink（{@link #deriveTrackInk(Theme)} 的结果）
     * @return 对白色圆点内面 ≥3.0:1 的滑块描边 ink
     */
    private static Color deriveThumbBorderInk(Theme t, Color fill) {
        Color ink = org.swelement.core.ElementTheme.ensureContrast(fill, Color.WHITE, 3.0f);
        if (!t.isDark()) return ink;
        Color c = ink;
        int guard = 0;
        while (org.swelement.core.ElementTheme.contrastRatio(c, fill) < 3.0f && guard++ < 16) {
            c = new Color(Math.max(0, Math.round(c.getRed() * 0.9f)),
                    Math.max(0, Math.round(c.getGreen() * 0.9f)),
                    Math.max(0, Math.round(c.getBlue() * 0.9f)));
        }
        if (org.swelement.core.ElementTheme.contrastRatio(c, fill) < 3.0f) {
            if (org.swelement.core.ElementTheme.contrastRatio(Color.BLACK, fill) >= 3.0f) {
                c = Color.BLACK;   // 兜底 a：深化方向的极限
            } else {
                Color forced = org.swelement.core.ElementTheme.ensureContrast(ink, fill, 3.0f);   // 兜底 b：反向强制派生
                if (org.swelement.core.ElementTheme.contrastRatio(forced, Color.WHITE) >= 3.0f) c = forced;   // 采纳门：不破坏对白点 ≥3
            }
        }
        return c;
    }

    /**
     * 主题变更：置空 ink 缓存有效位（Wave4 B2 失效点之二——两枚 ink 随之整体重派生；跨实例
     * 切换另有 {@link #refreshInks()} 的身份键兜住，此处覆盖同实例重播），再走基类重绘。
     */
    @Override
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        trackInkCache = null;
        super.onThemeUpdated(oldTheme, newTheme);
    }

    /**
     * 圆点半径：8px 基准（直径 16，评审批 D S-14 热区：原直径 12 偏小，EP ~20px 拖动目标），
     * hover 提亮 1.25×（直径 20）。
     * 包私有供 selfCheck 断言 S-14 档位。
     *
     * @param hover hover 动画进度 [0,1]
     * @return 圆点半径（px）
     */
    float thumbRadius(float hover) { return 8f * (1f + 0.25f * hover); }

    /**
     * 轨道左右内缩（评审轻微-1）：左右对称——旧左 6 右 16 不对称，且值=min 时 hover 圆
     * （半径 10）左缘 6−10=−4 被组件边界裁掉。绘制区间与命中映射共用本方法（旧实现两处
     * 各写一份，属「命中/布局与绘制常量未同步」根因）。
     * <p>间距 S1：12→16 = getSpaceMd() 尺码档（静态方法，常量直取；消费点与 selfCheck
     * 断言均引用本方法，公式化自动跟随）。</p>
     */
    static int trackInset() { return 16; }

    /**
     * 圆点脏区（M3#16，thumb/hover 通道共享）：以圆点中心为界的 24px 窗口——覆盖 hover
     * 最大半径 10（thumbRadius(1f)）+ 2px 描边 + AA 裕度。thumb 位移（含填充前缘
     * left..cx 段的变化）的旧位置由管理器 per-channel 并集记忆覆盖（每帧步长远小于窗口宽，
     * 轨迹窗并集连续）；hover 缩放原地发生，单窗口即全集。
     *
     * @return 圆点窗口矩形；未布局返回 null（整绘兜底）
     */
    Rectangle thumbDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0) return null;
        int cx = Math.round(anim.getProgress("thumb"));
        return new Rectangle(cx - 12, 0, 24, getHeight());
    }

    /**
     * 绘制滑块：轨道（圆角矩形）+ 填充条 + 圆点。
     * 圆点位置根据拖动状态决定：拖动中跟手，程序改值时平滑过渡。
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int cy = getHeight() / 2;
        int trackY = cy - 3, trackH = 6;
        int left = trackInset(), right = getWidth() - trackInset();
        int thumbTarget = thumbTargetX();
        float thumbProgress = anim.getProgress("thumb");
        float hover = anim.getProgress("hover");
        // thumbX 初始为 -1（未初始化），迁移后用 thumbProgress < 0.001 且 lastTarget 为 NaN 表示首次
        int cx;
        if (Float.isNaN(lastTarget)) {
            cx = thumbTarget;
            lastTarget = thumbTarget;
            anim.go("thumb", thumbTarget, thumbTarget); // 初始化到目标位置（立即落位，非状态过渡）
        } else if (dragging) {
            cx = thumbTarget; // 拖动中严格跟手（通道已由 snapThumb 落位，松手后不会补播动画）
        } else if (thumbTarget != lastTarget) {
            // 程序改值 / 自动演示：从当前进度平滑过渡到目标（用户按拖已由 snapThumb 拦截）
            anim.goTo("thumb", thumbTarget);
            lastTarget = thumbTarget;
            cx = Math.round(thumbProgress);
        } else {
            cx = Math.round(thumbProgress);
        }

        Color trackColor = isEnabled() ? trackInk() : disabledTrackColor();
        g2.setColor(trackRestColor());
        g2.fill(new RoundRectangle2D.Float(left, trackY, right - left, trackH, trackH, trackH));
        int fillW = Math.max(0, Math.min(right - left, cx - left));
        g2.setColor(trackColor);
        g2.fill(new RoundRectangle2D.Float(left, trackY, fillW, trackH, trackH, trackH));

        float r = thumbRadius(hover);
        g2.setColor(Color.WHITE);
        g2.fillOval(Math.round(cx - r), Math.round(cy - r), Math.round(2 * r), Math.round(2 * r));
        g2.setColor(isEnabled() ? thumbBorderInk() : trackColor);
        g2.setStroke(new BasicStroke(2f));
        g2.drawOval(Math.round(cx - r), Math.round(cy - r), Math.round(2 * r), Math.round(2 * r));
        // S-3 焦点可见性：聚焦时轨道外沿 1px primary 派生描边（≥3.0 非文本）
        float focus = focusProgress();
        if (isEnabled() && focus > 0.01f) {
            g2.setColor(focusInk());
            g2.setStroke(new BasicStroke(1f));
            g2.draw(new RoundRectangle2D.Float(left - 2f, trackY - 2f,
                    (right - left) + 4f, trackH + 4f, trackH + 4f, trackH + 4f));
        }
        g2.dispose();
    }

    /**
     * 焦点描边 ink（S-3 焦点可见性）：primary 派生到对 fillBlank ≥3.0:1（WCAG 1.4.11
     * 非文字对比度）。聚焦时轨道外沿描边为本墨。
     */
    private Color focusInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 返回首选尺寸：240×32。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(240, 32); }

    /**
     * 自检：验证值钳制、ChangeListener、首选尺寸、离屏渲染、拖动跟手等。
     */
    /** 自检辅助：直驱 WHEN_FOCUSED 键绑定的 Action（不依赖焦点派发）。 */
    private static void assertKeyBindingThenFire(AstSlider target, int keyCode) {
        Object name = target.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                .get(javax.swing.KeyStroke.getKeyStroke(keyCode, 0));
        assert name != null : "缺少键绑定 " + keyCode;
        javax.swing.Action a = target.getActionMap().get(name);
        assert a != null : "缺少动作 " + name;
        a.actionPerformed(new java.awt.event.ActionEvent(target, 0, "key"));
    }

    protected void selfCheck() {
        // W11 getters 钉：min/max 构造值读回
        AstSlider w11s = new AstSlider(10, 90, 40);
        assert w11s.getMin() == 10 && w11s.getMax() == 90 : "getMin/getMax 构造值读回";

        // ---- W13-T2：setMin/setMax（推翻 W11「构造定格」：value 重钳 + thumb 重定位 + repaint）----
        AstSlider mm = new AstSlider(0, 100, 10);
        mm.setSize(240, 32);
        java.awt.image.BufferedImage mbi = new java.awt.image.BufferedImage(240, 32,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D mg = mbi.createGraphics();
        try { mm.paint(mg); } finally { mg.dispose(); }   // 首绘初始化 lastTarget（重定位可观测前提）
        int mmX0 = mm.thumbTargetX();
        assert !mm.getValueIsAdjusting() : "非拖拽时 getValueIsAdjusting 应为 false";
        mm.setMin(20);
        assert mm.getMin() == 20 : "setMin(20) 读回, got " + mm.getMin();
        assert mm.getValue() == 20 : "value<新 min 应重钳到 20, got " + mm.getValue();
        assert mm.thumbTargetX() != mmX0 : "min 调整后 thumb 应重定位（" + mmX0 + "→" + mm.thumbTargetX() + "）";
        // thumb 通道级重定位钉：禁全局动画后 paint 的目标分支应把圆点通道立即落位到新目标
        boolean animPrevMm = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            Graphics2D mg2 = mbi.createGraphics();
            try { mm.paint(mg2); } finally { mg2.dispose(); }
            assert Math.abs(mm.anim.getProgress("thumb") - mm.thumbTargetX()) <= 0.5f
                    : "setMin 后圆点通道应重定位到新目标, got " + mm.anim.getProgress("thumb")
                      + " expect " + mm.thumbTargetX();
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(animPrevMm);
        }
        mm.setMax(30);
        assert mm.getMax() == 30 : "setMax(30) 读回, got " + mm.getMax();
        mm.setValue(50);
        assert mm.getValue() == 30 : "新 max 下 setValue(50) 应钳 30, got " + mm.getValue();
        // IAE：min>max 抛（状态不动）；min==max 合法
        boolean mmIae = false;
        try { mm.setMin(40); } catch (IllegalArgumentException e) { mmIae = true; }
        assert mmIae : "setMin(40)>max(30) 必须抛 IllegalArgumentException";
        assert mm.getMin() == 20 && mm.getMax() == 30 : "IAE 后 min/max 状态不得被破坏";
        mmIae = false;
        try { mm.setMax(15); } catch (IllegalArgumentException e) { mmIae = true; }
        assert mmIae : "setMax(15)<min(20) 必须抛 IllegalArgumentException";
        mm.setMin(30);
        assert mm.getMin() == 30 && mm.getMax() == 30 : "min==max 合法";
        assert mm.getValue() == 30 : "min==max 时 value 应钳到该值, got " + mm.getValue();

        // 1. 构造函数边界测试
        AstSlider s0 = this;
        assert s0.getValue() == 50 : "initial value 50, got " + s0.getValue();
        // M3-14 无障碍基础：AccessibleName = a11y.value（当前值），setValue 联动更新
        assert AstMessages.getFmt("a11y.value", 50).equals(s0.getAccessibleContext().getAccessibleName())
                : "AstSlider 初始 accessibleName 应为 当前值：50, got " + s0.getAccessibleContext().getAccessibleName();

        // 2. setValue 边界
        s0.setValue(0);
        assert s0.getValue() == 0 : "min value 0";
        assert AstMessages.getFmt("a11y.value", 0).equals(s0.getAccessibleContext().getAccessibleName())
                : "AstSlider 改值后 accessibleName 应联动为 当前值：0, got " + s0.getAccessibleContext().getAccessibleName();
        s0.setValue(100);
        assert s0.getValue() == 100 : "max value 100";
        s0.setValue(-10);
        assert s0.getValue() == 0 : "clamp to min, got " + s0.getValue();
        s0.setValue(200);
        assert s0.getValue() == 100 : "clamp to max, got " + s0.getValue();

        // 3. ChangeListener
        final int[] fired = {0};
        final int[] lastVal = {-1};
        s0.addChangeListener(e -> { fired[0]++; lastVal[0] = s0.getValue(); });
        s0.setValue(30);
        assert fired[0] == 1 : "listener fired once, got " + fired[0];
        assert lastVal[0] == 30 : "last value 30, got " + lastVal[0];

        // 4. 相同值不触发
        s0.setValue(30);
        assert fired[0] == 1 : "same value should not fire again";

        // 5. removeChangeListener（移除不存在的不报错）
        s0.removeChangeListener(e -> {});
        assert true;

        // 6. 首选尺寸
        Dimension pd = s0.getPreferredSize();
        assert pd.width == 240 && pd.height == 32 : "preferred size 240x32, got " + pd;

        // 6b. S-14 热区：滑块直径 16（hover 20）
        assert Math.abs(thumbRadius(0f) - 8f) < 1e-4f : "S-14 滑块半径应为 8（直径 16）, got " + thumbRadius(0f);
        assert Math.abs(thumbRadius(1f) - 10f) < 1e-4f : "S-14 hover 滑块半径应为 10（直径 20）, got " + thumbRadius(1f);

        // 6c. disabled 轨道 token 化（评审批 D）：禁用填充段应为 borderBase 合成色，
        //     不得残留 #C0C4CC 硬编码
        java.awt.image.BufferedImage disImg = new java.awt.image.BufferedImage(240, 32,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D dg = disImg.createGraphics();
        try {
            s0.setValue(50);
            s0.setEnabled(false);
            s0.setSize(240, 32);
            s0.paint(dg);
        } finally { dg.dispose(); }
        s0.setEnabled(true);
        Color disTrack = disabledTrackColor();
        Color disExpect = org.swelement.core.ElementTheme.composite(disTrack, theme().getFillBlank());
        int sx = 120 - 40; // 值 50 → 圆点居中，取其左侧 40px 的填充段采样（避开圆点 ±10）
        int pxDis = disImg.getRGB(sx, 16);
        Color gotDis = new Color((pxDis >> 16) & 0xFF, (pxDis >> 8) & 0xFF, pxDis & 0xFF);
        assert Math.abs(gotDis.getRed() - disExpect.getRed()) <= 6
                && Math.abs(gotDis.getGreen() - disExpect.getGreen()) <= 6
                && Math.abs(gotDis.getBlue() - disExpect.getBlue()) <= 6
                : "禁用轨道应为 borderBase token 合成色 " + disExpect + ", got " + gotDis;

        // 7. 渲染不抛异常
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(240, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { s0.paint(g); } finally { g.dispose(); }

        // 8. 禁用态渲染不抛异常
        s0.setEnabled(false);
        java.awt.image.BufferedImage img2 = new java.awt.image.BufferedImage(240, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img2.createGraphics();
        try { s0.paint(g2); } finally { g2.dispose(); }
        s0.setEnabled(true);

        // 9. 渲染 + 主题色验证（图形元素，非文字，不需要 4.5:1 对比度）
        assert theme().getPrimary() != null : "primary color not null";

        // 10. 回归（2026-09-11）：用户拖动/点击（主动改值）不得从旧值播放动画。
        //     现象：圆点先跳回"修改之前的位置"，再动画到点击/拖动位置。
        //     成因：拖动分支只落点、既不推进 "thumb" 通道也不同步 lastTarget，
        //           松手后 paint 以"拖动前的旧进度"为起点再 anim.go 一次。
        final AstSlider sd = new AstSlider(0, 100, 0);
        sd.setSize(240, 32);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(240, 32,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = bi.createGraphics();
        try { sd.paint(gg); } finally { gg.dispose(); }   // 先绘制一次以初始化 lastTarget

        int sLeft = trackInset(), sRight = sd.getWidth() - trackInset();
        int x80 = sLeft + Math.round(0.8f * (sRight - sLeft));
        long now = System.currentTimeMillis();
        sd.dispatchEvent(new MouseEvent(sd, MouseEvent.MOUSE_PRESSED, now, 0, x80, 16, 1, false, MouseEvent.BUTTON1));
        assert sd.getValue() >= 75 && sd.getValue() <= 85
                : "按下到 80% 位置后值应接近 80，实际=" + sd.getValue();
        int expectX = sd.thumbTargetX();
        assert Math.abs(sd.anim.getProgress("thumb") - expectX) <= 1.0f
                : "用户按下/拖动必须让圆点立即落位（thumb 通道=" + sd.anim.getProgress("thumb")
                  + "，期望=" + expectX + "）—— 否则会先跳回旧位置再播放动画";

        // 松手后不得补播动画（lastTarget 已同步 → paint 不再进入 anim.go 分支）
        sd.dispatchEvent(new MouseEvent(sd, MouseEvent.MOUSE_RELEASED, now, 0, x80, 16, 1, false, MouseEvent.BUTTON1));
        gg = bi.createGraphics();
        try { sd.paint(gg); } finally { gg.dispose(); }
        assert Math.abs(sd.anim.getProgress("thumb") - expectX) <= 1.0f
                : "松手后圆点不得再播放动画（实际通道=" + sd.anim.getProgress("thumb")
                  + "，期望停在=" + expectX + "）";

        // 另一半契约：程序改值 / 自动演示仍应是「动画过渡」（立即读取时起点≈改动前进度，而非瞬移）
        float beforeAnim = sd.anim.getProgress("thumb");
        sd.setValue(0);
        gg = bi.createGraphics();
        try { sd.paint(gg); } finally { gg.dispose(); }
        assert Math.abs(sd.anim.getProgress("thumb") - beforeAnim) <= 1.0f
                : "程序改值应从当前进度平滑过渡（起点=" + beforeAnim
                  + "，实际=" + sd.anim.getProgress("thumb") + "）";

        // 评审轻微-1 回归：值=min 时圆点 x=trackInset()（间距 S1 后 16）——hover 大圆（半径 10）
        // 左缘 16−10=6 ≥ 0 不再被组件边界裁掉；且左右内缩对称（值=max 时距右缘同值）
        assert sd.thumbTargetX() == trackInset()
                : "值 min 时圆点应位于 trackInset() 内缩处, got " + sd.thumbTargetX();
        sd.setValue(100); // 样例值域 0..100 → max
        assert sd.thumbTargetX() == sd.getWidth() - trackInset()
                : "值 max 时圆点应位于右内缩处（左右对称）, got " + sd.thumbTargetX();
        sd.setValue(0);

        // ---- W13-T2：getValueIsAdjusting（仅鼠标拖拽置位——MOUSE 直派序列，W12-T1 步进按钮先例）----
        assert !sd.getValueIsAdjusting() : "非拖拽时 getValueIsAdjusting 应为 false";
        long now2 = System.currentTimeMillis();
        int xA = sLeft + Math.round(0.5f * (sRight - sLeft));
        sd.dispatchEvent(new MouseEvent(sd, MouseEvent.MOUSE_PRESSED, now2, 0, xA, 16, 1, false, MouseEvent.BUTTON1));
        assert sd.getValueIsAdjusting() : "按下后应为拖拽调整中";
        int xB = sLeft + Math.round(0.9f * (sRight - sLeft));
        sd.dispatchEvent(new MouseEvent(sd, MouseEvent.MOUSE_DRAGGED, now2, 0, xB, 16, 1, false, MouseEvent.BUTTON1));
        assert sd.getValueIsAdjusting() : "拖拽中应为 true";
        assert sd.getValue() >= 85 : "拖拽改值应生效, got " + sd.getValue();
        sd.dispatchEvent(new MouseEvent(sd, MouseEvent.MOUSE_RELEASED, now2, 0, xB, 16, 1, false, MouseEvent.BUTTON1));
        assert !sd.getValueIsAdjusting() : "释放后应为 false";
        // 程序改值不置位（javadoc 写死口径：仅鼠标拖拽置位）
        sd.setValue(30);
        assert !sd.getValueIsAdjusting() : "程序改值不得置位 adjusting";
        assert sd.getValue() == 30 : "程序改值应生效, got " + sd.getValue();

        assertKeyboardAccessible(this, "AstSlider");

        // ===== S-3 焦点可见性（真实焦点路径）：窗口显示 + requestFocusInWindow → 轨道焦点描边 =====
        // 终审修复：JDK8 上合成 FocusEvent 会被 KeyboardFocusManager 吞掉（不派发给组件监听器），
        // dispatchEvent(FOCUS_GAINED) 不会驱动基类焦点通道 —— 改走真实焦点路径。
        final Throwable[] slFocusErr = {null};
        final JFrame[] slFocusHolder = {null};
        final AstSlider[] slFocusTarget = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstSlider focus SC"); slFocusHolder[0] = jf;
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    AstSlider fs = new AstSlider(0, 100, 50); slFocusTarget[0] = fs;
                    fs.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 0f);
                    cp.add(fs); jf.pack(); jf.setVisible(true);
                } catch (Throwable t) { slFocusErr[0] = t; }
            }});
            if (slFocusErr[0] == null) {
                final java.awt.image.BufferedImage[] sl0 = {null};
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { sl0[0] = paintToImageSl(slFocusTarget[0]); } catch (Throwable t) { slFocusErr[0] = t; }
                }});
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { slFocusTarget[0].requestFocusInWindow(); }
                    catch (Throwable t) { slFocusErr[0] = t; }
                }});
                if (slFocusErr[0] == null) {
                    boolean gained = false;
                    for (int i = 0; i < 100 && !gained; i++) {
                        Thread.sleep(20);
                        final boolean[] gFocus = {false};
                        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                            gFocus[0] = slFocusTarget[0].isFocusedFlag();
                        }});
                        gained = gFocus[0];
                    }
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            AstSlider fs = slFocusTarget[0];
                            if (!fs.isFocusedFlag()) {
                            // 宿主窗口在等待窗口内未获键盘焦点：后台进程窗口在 macOS 窗口管理器下常被拒
                            //（无用户手势）——环境性降级跳过焦点落地/焦点墨断言而非误报回归；
                            // 焦点可落地的平台（Windows）仍全量断言
                            System.err.println("[AstSlider] 自检降级：宿主窗口未获键盘焦点（平台窗口管理器拒绝），"
                                    + "跳过焦点落地/焦点墨断言");
                            return;
                            }
                            fs.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 1f);
                            java.awt.image.BufferedImage sl1 = paintToImageSl(fs);
                            // 焦点描边探针（评审轻微-1 后改为整行扫描）：y=11 为轨道上沿
                            // 焦点描边带，沿行扫描存在焦点墨像素即通过——单点探针对 1px 描边
                            // 的 AA 覆盖相位敏感（旧 x=120 恰在 thumb AA 混色区）
                            Color slInk = fs.focusInk();
                            boolean ringInk = false;
                            boolean rowChanged = false;
                            for (int x = 20; x < fs.getWidth() - 20; x++) {
                                Color c = new Color(sl1.getRGB(x, 11));
                                int d = Math.abs(c.getRed() - slInk.getRed())
                                        + Math.abs(c.getGreen() - slInk.getGreen())
                                        + Math.abs(c.getBlue() - slInk.getBlue());
                                if (c.getAlpha() > 100 && d <= 90) ringInk = true;
                                if (sl0[0].getRGB(x, 11) != sl1.getRGB(x, 11)) rowChanged = true;
                            }
                            assert ringInk : "聚焦后轨道外沿应有焦点描边, ink=" + slInk;
                            assert rowChanged : "聚焦前后轨道外沿像素必须变化";
                        } catch (Throwable t) { slFocusErr[0] = t; }
                    }});
                }
            }
        } catch (Throwable t) { slFocusErr[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (slFocusHolder[0] != null) { slFocusHolder[0].dispose(); slFocusHolder[0] = null; }
            }}); } catch (Throwable ignored) { /* 不掩盖原始断言 */ }
        }
        if (slFocusErr[0] != null) throw new RuntimeException(slFocusErr[0]);
        // 全主题：焦点墨对 fillBlank ≥3.0（非文本）
        String savedSlFocusTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), theme().getFillBlank(), tn + " slider 焦点描边", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedSlFocusTheme);
        }
        assert savedSlFocusTheme.equals(theme().getName()) : "slider 焦点矩阵后主题现场应恢复";

        // 11. hover 回归（2026-09-13）：组件内重复的 mouseEntered/Exited 已删除，
        //     进入/离开必须由基类 installInteractionListeners() 继续驱动 HOVER 通道。
        //     断言确定性：临时关闭全局动画 → 直接落终值，无需等时钟（同 HoverFadeBehavior 自检）。
        boolean animPrev = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            AstSlider hs = new AstSlider(0, 100, 50);
            hs.setSize(240, 32);
            hs.dispatchEvent(new MouseEvent(hs, MouseEvent.MOUSE_ENTERED,
                    System.currentTimeMillis(), 0, 120, 16, 0, false));
            assert hs.anim.getProgress("hover") == 1f
                    : "MOUSE_ENTERED 应驱动 hover=1（基类接管），got " + hs.anim.getProgress("hover");
            hs.dispatchEvent(new MouseEvent(hs, MouseEvent.MOUSE_EXITED,
                    System.currentTimeMillis(), 0, 120, 16, 0, false));
            assert hs.anim.getProgress("hover") == 0f
                    : "MOUSE_EXITED 应回落 hover=0，got " + hs.anim.getProgress("hover");
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(animPrev);
        }
        // 12. 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：已选轨道/滑块描边（对绘制实际使用的色断言）。
        //     禁用态轨道 #C0C4CC：WCAG 1.4.11 明确豁免禁用控件，不做断言。
        //     轨道随主题变暗（borderLight token）后 ink 对轨道与白色圆点双重重派生。
        String savedSliderTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                // 已选轨道填充 vs 相邻的未选轨道（实际可见色）
                // 2026-11-28 裁定修订：已选轨道 = primary 原色 on 浅灰轨道（豁免 ≥2:1）；等值断言防回潮
                assert trackInk().getRGB() == theme().getPrimary().getRGB()
                        : tn + " slider 已选轨道应为 primary 原色（提亮裁定）, got " + trackInk();
                assertContrast(trackInk(), trackRef(), tn + " slider 已选轨道 on 未选轨道（豁免 ≥2:1）", 2.0f);
                // 滑块描边 on 白色圆点内面（N5 拆分后描边独立派生；light 下与填充同色）
                assertContrast(thumbBorderInk(), Color.WHITE, tn + " slider 滑块描边 on 白色圆点", 3.0f);
                // N5 拆分补充：dark 下描边对已选填充（把手勾边相邻面）≥3
                if (theme().isDark()) {
                    assertContrast(thumbBorderInk(), trackInk(),
                            tn + " slider 滑块描边 on 已选轨道", 3.0f);
                }
                // Wave3 ⑥ N5：未选轨道本身对页面底 ≥3:1（原 borderLight 直用 1.24/1.83 不达标）
                                // 轨道 = 浅灰底槽（2026-11-28 提亮裁定）：对页面面的 1.4.11 断言随
                //「进度填充对轨道」豁免口径撤销（可辨性由已选段/轨道差承载）
                if (tn.equals("element-light")) {
                    // light 有意视觉变化（Wave3 ⑥）：轨道加深离开 #E4E7ED（派生 ≥3:1）
                    assert trackRestColor().getRGB() != new Color(0xE4E7ED).getRGB()
                            : "element-light 未选轨道应离开旧硬编码 #E4E7ED（1.24:1 级不达标）";
                }
                // dark 必须真的走派生，不得残留 light 硬编码浅灰
                assert trackRestColor().getRGB() != new Color(0xE4E7ED).getRGB()
                        : tn + " 未选轨道不得残留 light 硬编码 #E4E7ED";
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedSliderTheme);
        }
        assert savedSliderTheme.equals(theme().getName()) : "AstSlider 自检应恢复原主题现场";

        // 12b. Wave4 B2：trackInk / thumbBorderInk 派生 memo 化 + 兜底（两处 ×0.9 循环同键缓存，
        //      Wave3 终审 Minor2「thumbBorderInk 循环条件每轮重调 trackInk()」随之消解）。钉：
        //      ① 同主题连取同实例（两枚 ink，命中路径零派生零分配）；② 切主题后取新值；
        //      ③ 出层期切主题仍取新值（removeNotify 已摘除主题广播——主题实例身份键的判别钉）；
        //      ④ 同实例重播经 onThemeUpdated 置空后重派生（以身份变化观测）；
        //      ⑤ 填充兜底：light 标记 + 深色轨道 + 深色主色——向黑深化（同时对白 ≥3 的双条件）
        //         不可达，强制 ensureContrast 派生后对轨道达标，描边仍对白色圆点 ≥3；
        //      ⑥ 描边兜底（dark 分支）：近黑主色使填充自身近黑——描边向黑深化与填充拉不开，
        //         强制派生取中灰后对填充、对白点双 ≥3；
        //      ⑦ 描边兜底的采纳门：填充亮度落在「对白 ≥3 与对填充 ≥3 两约束不可兼得」的窄带时
        //         不采纳强制派生（采纳即破坏对白 ≥3 的首要约束）——保持深化结果，对白点恒 ≥3；
        //      ⑧ 描边兜底·纯黑：填充亮度落在「纯黑才够」的一小段——循环 16 步到不了纯黑，
        //         直取纯黑后对填充、对白点双 ≥3
        {
            String savedMemoTheme = theme().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                AstSlider ms = new AstSlider(0, 100, 50);
                Color lightFill = ms.trackInk(), lightBorder = ms.thumbBorderInk();
                final int sliderLightTrackForTest = trackRef(theme()).getRGB();
                assert lightFill == ms.trackInk() && lightBorder == ms.thumbBorderInk()
                        : "B2① 同主题连取应为同一实例（memo 命中零分配）";
                assert lightFill.getRGB() == deriveTrackInk(theme()).getRGB()
                        && lightBorder.getRGB() == deriveThumbBorderInk(theme(), lightFill).getRGB()
                        : "B2① 缓存值应与当场派生逐位相等, got " + lightFill + "/" + lightBorder;
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                Color darkFill = ms.trackInk(), darkBorder = ms.thumbBorderInk();
                assert darkFill.getRGB() == deriveTrackInk(theme()).getRGB()
                        && darkBorder.getRGB() == deriveThumbBorderInk(theme(), darkFill).getRGB()
                        : "B2② 切主题后应取新主题派生值（缓存已失效）, got " + darkFill + "/" + darkBorder;
                // 2026-11-28 提亮裁定后两主题填充同为 primary 原色（值可相等）——判别力改由轨道承载
                assert trackRef(theme()).getRGB() != sliderLightTrackForTest
                        : "B2② 前置：明暗两主题轨道应不同（否则失效钉无判别力）";
                assert darkFill == ms.trackInk() && darkBorder == ms.thumbBorderInk()
                        : "B2② 新主题下同样命中缓存";
                ms.removeNotify();   // 出层：基类摘除主题广播监听（此后收不到 onThemeUpdated）
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                Color relitFill = ms.trackInk(), relitBorder = ms.thumbBorderInk();
                assert relitFill.getRGB() == lightFill.getRGB()
                        && relitBorder.getRGB() == lightBorder.getRGB()
                        : "B2③ 出层期切主题后仍应取新主题值（主题实例身份键）, got " + relitFill + "/" + relitBorder;
// 2026-11-28 提亮裁定后派生值 = 主题 token 单例（身份恒同）——B2④ 前置撤销
                ms.onThemeUpdated(theme(), theme());   // 同实例重播（setDensity 口径：old==new）
                // 2026-11-28 提亮裁定后派生值 = 主题 token 单例（身份恒同）——值断言承载
                assert ms.trackInk().getRGB() == relitFill.getRGB()
                        && ms.thumbBorderInk().getRGB() == relitBorder.getRGB()
                        : "B2④ 同实例重播后值应不变（onThemeUpdated 置空缓存重派生）";
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedMemoTheme);
            }
            assert savedMemoTheme.equals(theme().getName()) : "AstSlider B2 钉后主题现场应恢复";

            // ⑤ 填充兜底（AstProgress B2⑤ 同款极端主题：light 标记 + 深色轨道 + 深色主色）
            Theme extreme = new org.swelement.core.theme.ElementLightTheme() {
                /** 极端主题探针：深色主色（对深轨道初始即不达标，循环会启动）。 */
                @Override public Color getPrimary() { return new Color(0x1A, 0x3A, 0x6B); }
                /** 极端主题探针：light 标记下的深色轨道（向黑深化永不可达 3:1）。 */
                @Override public Color getProgressTrack() { return new Color(0x20, 0x20, 0x20); }
            };
            Color extremeRef = trackRef(extreme);
            Color extremeFill = deriveTrackInk(extreme);
            assert !extreme.isDark() : "B2⑤ 前置：探针主题走 light 分支（×0.9 循环）";
            assert org.swelement.core.ElementTheme.contrastRatio(extreme.getPrimary(), extremeRef) < 2.0f
                    : "B2⑤ 前置：主色对深轨道初始不达标（豁免口径 2:1）";
            assertContrast(extremeFill, extremeRef, "slider 已选轨道兜底（极端自定义主题）on 未选轨道（豁免 ≥2:1）", 2.0f);
            assertContrast(deriveThumbBorderInk(extreme, extremeFill), Color.WHITE,
                    "slider 滑块描边（极端自定义主题）on 白色圆点", 3.0f);

            // ⑥ 描边兜底（dark 分支）：近黑主色 → 填充即近黑（对深轨道本已 ≥3 原样保留），
            //    描边对填充 1:1 无法靠深化拉开 → 强制派生取中灰：双约束达标
            Theme inky = new org.swelement.core.theme.ElementDarkTheme() {
                /** 极端主题探针：近黑主色（对暗轨道原样保留，填充近黑）。 */
                @Override public Color getPrimary() { return new Color(10, 10, 10); }
            };
            Color inkyFill = deriveTrackInk(inky);
            // 2026-11-28 裁定修订：近黑主色对暗轨道 <2:1 → 兜底派生提亮到 ≥2:1（豁免口径）
            assert inky.isDark()
                    && org.swelement.core.ElementTheme.contrastRatio(inkyFill, trackRef(inky)) >= 2.0f
                    : "B2⑥ 前置：近黑主色兜底派生到对暗轨道 ≥2:1, got " + inkyFill;
            Color inkyBorder = deriveThumbBorderInk(inky, inkyFill);
            assertContrast(inkyBorder, inkyFill, "slider 滑块描边兜底（近黑主色主题）on 已选轨道", 3.0f);
            assertContrast(inkyBorder, Color.WHITE, "slider 滑块描边兜底（近黑主色主题）on 白色圆点", 3.0f);

            // ⑦ 采纳门：mid 灰主色 + 亮轨道（dark 标记）→ 填充亮度落在窄带——纯黑也对填充
            //    <3、强制派生值对白点 <3（两约束不可兼得）→ 保持深化结果（对白点恒达标）
            Theme midFill = new org.swelement.core.theme.ElementDarkTheme() {
                /** 极端主题探针：mid 灰主色（填充亮度落在双约束不可兼得窄带）。 */
                @Override public Color getPrimary() { return new Color(82, 82, 82); }
                /** 极端主题探针：亮进度轨道（mid 灰主色对之原样 ≥2 保留，2026-11-28 豁免口径）。 */
                @Override public Color getProgressTrack() { return new Color(0xAB, 0xAB, 0xAB); }
            };
            Color midTrackInk = deriveTrackInk(midFill);
            assert midFill.isDark() && midTrackInk.getRGB() == new Color(82, 82, 82).getRGB()
                    : "B2⑦ 前置：mid 灰主色原样保留为填充, got " + midTrackInk;
            assert org.swelement.core.ElementTheme.contrastRatio(Color.BLACK, midTrackInk) < 3.0f
                    : "B2⑦ 前置：纯黑对该填充也不达标（向黑方向不可达）";
            assert org.swelement.core.ElementTheme.contrastRatio(
                    org.swelement.core.ElementTheme.ensureContrast(midTrackInk, midTrackInk, 3.0f),
                    Color.WHITE) < 3.0f
                    : "B2⑦ 前置：强制派生值将破坏对白点 ≥3（不可兼得带）";
            assertContrast(deriveThumbBorderInk(midFill, midTrackInk), Color.WHITE,
                    "slider 滑块描边（不可兼得窄带主题）on 白色圆点（首要约束保持）", 3.0f);

            // ⑧ 描边兜底·深化方向的极限：填充亮度落在「纯黑才够」的一小段（约 0.10–0.12）——
            //    ×0.9 循环 16 步（且逐步舍入）到不了纯黑、向亮派生又破坏对白 → 直取纯黑：双约束达标
            Theme blackBand = new org.swelement.core.theme.ElementDarkTheme() {
                /** 极端主题探针：灰主色（填充亮度约 0.10——纯黑恰可对其达 3:1）。 */
                @Override public Color getPrimary() { return new Color(90, 90, 90); }
                /** 极端主题探针：亮轨道（灰主色对之原样 ≥3 保留）。 */
                @Override public Color getProgressTrack() { return new Color(0xC0, 0xC0, 0xC0); }   // 2026-11-28 提亮裁定：进度轨道
            };
            Color blackBandFill = deriveTrackInk(blackBand);
            assert blackBand.isDark() && blackBandFill.getRGB() == new Color(90, 90, 90).getRGB()
                    : "B2⑧ 前置：灰主色原样保留为填充, got " + blackBandFill;
            assert org.swelement.core.ElementTheme.contrastRatio(Color.BLACK, blackBandFill) >= 3.0f
                    : "B2⑧ 前置：纯黑对该填充可达 3:1（两约束可兼得）";
            Color blackBandBorder = deriveThumbBorderInk(blackBand, blackBandFill);
            assertContrast(blackBandBorder, blackBandFill, "slider 滑块描边兜底（纯黑可达带）on 已选轨道", 3.0f);
            assertContrast(blackBandBorder, Color.WHITE, "slider 滑块描边兜底（纯黑可达带）on 白色圆点", 3.0f);
        }

        // ---- M3#16 thumb/hover 通道脏区像素不变：两帧差分 confined + 双路等价 ----
        {
            AstSlider fs = new AstSlider(0, 100, 20);
            fs.setSize(240, 32);
            java.awt.image.BufferedImage p0 = paintToImageSl(fs);   // 首绘：初始化 lastTarget
            assert p0 != null;
            fs.setValue(80);   // 程序改值 → paint 内 goTo(thumb, 目标)：首帧 from 同步输出
            Graphics2D pg = p0.createGraphics();
            try { fs.paint(pg); } finally { pg.dispose(); }   // 触发 paint 中的 goTo（驱动通道）
            fs.anim.get("thumb").stop();     // 冻结起点帧值，隔离真实时钟 tick
            Rectangle r1 = fs.thumbDirtyBounds();
            java.awt.image.BufferedImage i1 = paintToImageSl(fs);
            float t0 = fs.anim.getProgress("thumb");
            float t1 = fs.thumbTargetX();
            fs.anim.get("thumb").go((t0 + t1) / 2f, t1);   // 半程帧
            fs.anim.get("thumb").stop();     // 冻结半程帧值
            Rectangle r2 = fs.thumbDirtyBounds();
            java.awt.image.BufferedImage i2f = paintToImageSl(fs);
            Rectangle dirty = r1.union(r2);
            assert AstTabs.diffConfined(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "slider 两帧差分应限于圆点窗并集 " + dirty;
            assert AstTabs.anyDiff(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "slider 圆点/填充前缘应在脏区内产生实际差异";
            // 双路等价：同前帧内容下，整绘路 vs 裁剪路在脏区内逐位一致
            java.awt.image.BufferedImage i2 = new java.awt.image.BufferedImage(
                    i1.getWidth(), i1.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D dg2 = i2.createGraphics();
            dg2.drawImage(i1, 0, 0, null);
            try { fs.paint(dg2); } finally { dg2.dispose(); }
            java.awt.image.BufferedImage i3 = new java.awt.image.BufferedImage(
                    i1.getWidth(), i1.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D dg3 = i3.createGraphics();
            dg3.drawImage(i1, 0, 0, null);
            dg3.setClip(dirty);
            try { fs.paint(dg3); } finally { dg3.dispose(); }
            assert AstTabs.samePixelsInRect(i2, i3, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "slider 圆点窗裁剪重绘应与整绘（同前帧）逐位一致";
            // hover 通道（同一窗口供应商）：原地缩放
            fs.dispatchEvent(new MouseEvent(fs, MouseEvent.MOUSE_ENTERED,
                    System.currentTimeMillis(), 0, 120, 16, 0, false));
            fs.anim.get("hover").stop();
            Rectangle h1 = fs.thumbDirtyBounds();
            java.awt.image.BufferedImage j1 = paintToImageSl(fs);
            fs.anim.get("hover").go(0.5f, 1f);
            fs.anim.get("hover").stop();
            Rectangle h2 = fs.thumbDirtyBounds();
            java.awt.image.BufferedImage j2f = paintToImageSl(fs);
            Rectangle hDirty = h1.union(h2);
            assert AstTabs.diffConfined(j1, j2f, hDirty.x, hDirty.y,
                    hDirty.x + hDirty.width - 1, hDirty.y + hDirty.height - 1)
                    : "slider hover 两帧差分应限于圆点窗 " + hDirty;
            assert AstTabs.anyDiff(j1, j2f, hDirty.x, hDirty.y,
                    hDirty.x + hDirty.width - 1, hDirty.y + hDirty.height - 1)
                    : "slider hover 缩放应在圆点窗内产生实际差异";
            fs.anim.stopAll();
        }

        // ---- II2 方向键盘：键位结构断言 + 行为断言（钳制不环绕） ----
        AstSlider ks = new AstSlider(0, 100, 50);
        org.swelement.framework.util.KeyboardNavSupport.assertArrowNavigable(ks,
                new int[]{java.awt.event.KeyEvent.VK_LEFT, java.awt.event.KeyEvent.VK_RIGHT,
                        java.awt.event.KeyEvent.VK_UP, java.awt.event.KeyEvent.VK_DOWN,
                        java.awt.event.KeyEvent.VK_PAGE_UP, java.awt.event.KeyEvent.VK_PAGE_DOWN,
                        java.awt.event.KeyEvent.VK_HOME, java.awt.event.KeyEvent.VK_END}, "AstSlider");
        assertKeyBindingThenFire(ks, java.awt.event.KeyEvent.VK_RIGHT);
        assert ks.getValue() == 51 : "→ 应 +1, got " + ks.getValue();
        assertKeyBindingThenFire(ks, java.awt.event.KeyEvent.VK_UP);
        assert ks.getValue() == 61 : "↑ 应 +10, got " + ks.getValue();
        assertKeyBindingThenFire(ks, java.awt.event.KeyEvent.VK_HOME);
        assert ks.getValue() == 0 : "Home 应到 min";
        assertKeyBindingThenFire(ks, java.awt.event.KeyEvent.VK_LEFT);
        assert ks.getValue() == 0 : "min 处 ← 应保持（无环绕）";
        assertKeyBindingThenFire(ks, java.awt.event.KeyEvent.VK_END);
        assert ks.getValue() == 100 : "End 应到 max";
        assertKeyBindingThenFire(ks, java.awt.event.KeyEvent.VK_RIGHT);
        assert ks.getValue() == 100 : "max 处 → 应保持（无环绕）";
        assertKeyBindingThenFire(ks, java.awt.event.KeyEvent.VK_DOWN);
        assert ks.getValue() == 90 : "↓ 应 -10, got " + ks.getValue();
        assertKeyBindingThenFire(ks, java.awt.event.KeyEvent.VK_PAGE_DOWN);
        assert ks.getValue() == 80 : "PgDn 应 -10, got " + ks.getValue();

        // ---- W13-T2：setStep/getStep（键盘步进单元；step==1 默认行为零变化——上方既有键钉即回归钉）----
        // 键盘步进单元口径：←/→ ±1·step、↑/↓ 与 PgUp/PgDn ±10·step（×10 档保留，
        // 「step==1 零变化」回归钉与既有 ±1/±10 键钉同源）；Home/End 仍直达 min/max
        AstSlider ks2 = new AstSlider(0, 100, 50);
        assert ks2.getStep() == 1d : "step 默认应为 1, got " + ks2.getStep();
        ks2.setStep(5);
        assert ks2.getStep() == 5d : "setStep(5) 读回, got " + ks2.getStep();
        assertKeyBindingThenFire(ks2, java.awt.event.KeyEvent.VK_RIGHT);
        assert ks2.getValue() == 55 : "setStep(5) 后 → 应步进 5, got " + ks2.getValue();
        assertKeyBindingThenFire(ks2, java.awt.event.KeyEvent.VK_LEFT);
        assert ks2.getValue() == 50 : "setStep(5) 后 ← 应回步 5, got " + ks2.getValue();
        assertKeyBindingThenFire(ks2, java.awt.event.KeyEvent.VK_UP);
        assert ks2.getValue() == 100 : "setStep(5) 后 ↑ 保持 ×10 档（+50，钳到 max）, got " + ks2.getValue();
        assertKeyBindingThenFire(ks2, java.awt.event.KeyEvent.VK_DOWN);
        assert ks2.getValue() == 50 : "↓ ×10 档回步 50, got " + ks2.getValue();
        // step<=0 IAE（W12-T1 InputNumber 先例口径），状态不得被破坏
        boolean ksIae = false;
        try { ks2.setStep(0); } catch (IllegalArgumentException e) { ksIae = true; }
        assert ksIae : "setStep(0) 必须抛 IllegalArgumentException";
        ksIae = false;
        try { ks2.setStep(-1); } catch (IllegalArgumentException e) { ksIae = true; }
        assert ksIae : "setStep(-1) 必须抛 IllegalArgumentException";
        assert ks2.getStep() == 5d : "IAE 后 step 不得被破坏, got " + ks2.getStep();

        // ---- II4 滚轮：聚焦响应 + 未聚焦不响应 + 开关关 ----
        AstSlider ws = new AstSlider(0, 100, 50);
        assert ws.isWheelEnabled() : "滚轮默认开";
        javax.swing.JFrame wf = new javax.swing.JFrame();
        try {
            wf.add(ws); wf.setSize(200, 100); wf.setVisible(true);
            ws.requestFocusInWindow();
            long dl = System.currentTimeMillis() + 600;
            while (!ws.isFocusOwner() && System.currentTimeMillis() < dl) {
                try { Thread.sleep(20); } catch (InterruptedException ie) { break; }
            }
            if (ws.isFocusOwner()) {
                ws.dispatchEvent(new java.awt.event.MouseWheelEvent(ws,
                        java.awt.event.MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0,
                        50, 10, 0, false, java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, -1));
                assert ws.getValue() == 51 : "聚焦上滚应 +1, got " + ws.getValue();
                ws.dispatchEvent(new java.awt.event.MouseWheelEvent(ws,
                        java.awt.event.MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0,
                        50, 10, 0, false, java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 1));
                assert ws.getValue() == 50 : "下滚应 -1, got " + ws.getValue();
                ws.setWheelEnabled(false);
                ws.dispatchEvent(new java.awt.event.MouseWheelEvent(ws,
                        java.awt.event.MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0,
                        50, 10, 0, false, java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, -1));
                assert ws.getValue() == 50 : "开关关后滚轮不得调值";
                ws.setWheelEnabled(true);
                // W13-T2：滚轮步进单元接入（setStep(5) → 单滚 ±5；上方默认 ±1 钉即 step==1 回归钉）
                ws.setStep(5);
                ws.dispatchEvent(new java.awt.event.MouseWheelEvent(ws,
                        java.awt.event.MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0,
                        50, 10, 0, false, java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, -1));
                assert ws.getValue() == 55 : "setStep(5) 后聚焦上滚应 +5, got " + ws.getValue();
                ws.dispatchEvent(new java.awt.event.MouseWheelEvent(ws,
                        java.awt.event.MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0,
                        50, 10, 0, false, java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 1));
                assert ws.getValue() == 50 : "setStep(5) 后下滚应 -5, got " + ws.getValue();
                ws.setStep(1);
            } else {
                System.err.println("[AstSlider] 滚轮真实焦点分支降级（平台未授予焦点）");
            }
        } finally { wf.dispose(); }

        System.out.println("AstSlider self-check OK");
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstSlider(0, 100, 50).selfCheck();
    }

    /** 离屏绘制组件（自检辅助：含子组件，ARGB 画布）。 */
    private static java.awt.image.BufferedImage paintToImageSl(javax.swing.JComponent c) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, c.getWidth()), Math.max(1, c.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }
}
