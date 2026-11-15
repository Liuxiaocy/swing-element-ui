package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.function.Consumer;

/**
 * 评分组件 — Element UI Rate 的 Java 实现。
 * 支持星星个数、半星、hover 预览、只读模式、只读展示值（W13-T3：另立存储绕过
 * setValue 精度断言，显示串精确展示任意小数）、清除。
 *
 * 用法：
 *   AstRate rate = new AstRate(5, true); // 5星，允许半星
 *   rate.setValue(3.5f);
 *   rate.addValueListener(v -&gt; System.out.println("评分: " + v));  // 弱引用持有：匿名 lambda 需保持外部引用
 *
 * 设计：5 边星形自绘；已选星用 WARNING 金色填充，未选为 BORDER_BASE；
 * hover 时实时预览（不改变 value，仅视觉），离开恢复。点击设置 value。
 * 半星：左半填充 + 右半边框。动画：hover 缩放 1.0→1.12（150ms easeOut）。
 */
public class AstRate extends AstInteractiveComponent implements FormValueProvider {
    private int max = 5;
    private float value;
    private boolean allowHalf;
    private boolean readOnly;
    /** W13-T3：只读展示值覆盖（另立存储，不经 {@link #setValue(float)} 精度断言；null = 无覆盖。
     *  仅只读态可写（非只读态调用抛 IAE），退出只读联动清除。真实值 getValue/getFormValue 不受影响。 */
    private Float displayValue;
    private Consumer<Float> valueListener;
    /** A5：值变化多播监听（弱引用——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。 */
    private final org.swelement.core.WeakListenerList<java.util.function.Consumer<Float>> valueListeners =
            new org.swelement.core.WeakListenerList<java.util.function.Consumer<Float>>();
    private int starSize = 24;
    /** 星间距（评审批 D S-14：4→6，缝隙不再计入相邻星命中，见 valueAt；间距 S1：6→8 = getSpaceSm() 尺码档）。 */
    private int gap = 8;

    private float hoverValue = -1f; // -1 = no hover
    /** hover 动画当前作用的星（M3#16 脏区供应商用）：退出淡出（hoverValue=-1）仍作用在
     *  原星——星号独立记忆，不随 hoverValue 清空。 */
    private int hoverBandIdx = -1;

    /**
     * hover 星脏区（M3#16，"hover" 通道）：动画帧的唯一视觉效应 = hover 星 1.0→1.12 缩放
     * ——该星外扩矩形即全集（星间距 ≥8px，邻星不越界；预览填充切换在 mouseMoved 整绘时
     * 已完成）。原地 alpha/缩放类——单 bounds；hover 迁移旧星窗由管理器并集记忆覆盖。
     *
     * @return 星矩形（1.12 缩放 + AA 裕度）；未布局/无 hover 记忆返回 null（整绘兜底）
     */
    Rectangle hoverStarDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0) return null;
        int idx = hoverValue >= 0 ? Math.round(hoverValue) - 1 : hoverBandIdx;
        if (idx < 0 || idx >= max) return null;
        float cx = 2 + idx * (starSize + gap) + starSize / 2f;
        float cy = 2 + starSize / 2f;
        float r = starSize / 2f * 1.12f + 1f;
        int x0 = Math.max(0, (int) Math.floor(cx - r));
        int y0 = Math.max(0, (int) Math.floor(cy - r));
        int x1 = Math.min(getWidth(), (int) Math.ceil(cx + r));
        int y1 = Math.min(getHeight(), (int) Math.ceil(cy + r));
        if (x1 - x0 <= 0 || y1 - y0 <= 0) return null;
        return new Rectangle(x0, y0, x1 - x0, y1 - y0);   // 钳到组件界（视觉变化不可能越界）
    }

    /**
     * 创建 5 星评分组件，不允许半星，初始值 0。
     */
    public AstRate() { this(5, false); }

    /**
     * 创建指定最大星数的评分组件。
     *
     * @param max       最大星数（1~20）
     * @param allowHalf 是否允许半星评分
     */
    public AstRate(int max, boolean allowHalf) { this(max, allowHalf, 0f); }

    /**
     * 创建指定参数的评分组件。
     *
     * @param max          最大星数（1~20）
     * @param allowHalf    是否允许半星评分
     * @param initialValue 初始值（0~max），半星模式下必须是 0.5 的倍数
     * @throws IllegalArgumentException 参数不合法时抛出
     */
    public AstRate(int max, boolean allowHalf, float initialValue) {
        if (max < 1 || max > 20) throw new IllegalArgumentException("max must be in [1,20]");
        if (initialValue < 0 || initialValue > max)
            throw new IllegalArgumentException("initialValue out of range");
        if (allowHalf && initialValue * 2 != Math.floor(initialValue * 2))
            throw new IllegalArgumentException("half value must be multiple of 0.5");
        if (!allowHalf && initialValue != Math.floor(initialValue))
            throw new IllegalArgumentException("non-half value must be integer");
        this.max = max;
        this.allowHalf = allowHalf;
        this.value = initialValue;
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut, this::hoverStarDirtyBounds);
        // 焦点由基类 AstInteractiveComponent.installKeyboardSupport() 统一设置
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                if (readOnly || !isEnabled()) return;
                float hv = valueAt(e.getPoint());
                if (hv != hoverValue) {
                    hoverValue = hv;
                    if (hv >= 0) hoverBandIdx = Math.round(hv) - 1;   // M3#16：淡出沿用原星记忆
                    anim.stop("hover");
                    anim.goTo("hover", 1f);
                    repaint();
                }
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) {
                if (readOnly || !isEnabled()) return;
                // 批 B：置 -1 前记忆原星——渐出缩放仍作用原星（paint 判定消费 hoverBandIdx）
                if (hoverValue >= 0f) hoverBandIdx = Math.round(hoverValue) - 1;
                hoverValue = -1f;
                anim.stop("hover");
                anim.goTo("hover", 0f);
                repaint();
            }
            @Override public void mousePressed(MouseEvent e) {
                if (readOnly || !isEnabled()) return;
                float v = valueAt(e.getPoint());
                if (v <= 0f) return; // 空隙/界外为死区：不误清评分（评审批 D S-14 命中剔除缝隙）
                if (v == value) {
                    // 同值再次点击 → 清除
                    setValue(0f);
                } else {
                    setValue(v);
                }
            }
        });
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
     * M3-14 无障碍基础：AccessibleName = a11y.star（当前分值）。显示串三分支（W13-T3 写死）：
     * <ul>
     *   <li>只读展示值覆盖（{@link #setDisplayValue(float)}）：任意小数精确展示（如 "3.7"，
     *       整数展示值同样不带小数点，与既有口径一致）</li>
     *   <li>整数：不带小数点（"4"）——既有口径</li>
     *   <li>半星：一位小数（"3.5"）——既有口径</li>
     * </ul>
     * 后两支口径同 {@link #getFormValue()}（无展示覆盖时零变化）；构造、setValue 与
     * setDisplayValue 处联动更新。
     */
    private void updateAccessibleName() {
        String shown;
        if (displayValue != null) {
            shown = displayValue == Math.floor(displayValue)
                    ? String.valueOf(displayValue.longValue()) : String.valueOf(displayValue);
        } else {
            shown = value == (long) value ? String.valueOf((long) value) : String.valueOf(value);
        }
        getAccessibleContext().setAccessibleName(AstMessages.getFmt("a11y.star", shown));
    }

    /**
     * 获取当前评分值。
     *
     * @return 当前评分值
     */
    public float getValue() { return value; }

    /**
     * 设置评分值，触发重绘并通知监听器。
     *
     * @param v 评分值（0~max），半星模式下必须是 0.5 的倍数
     * @throws IllegalArgumentException 值超出范围或不符合精度要求时抛出
     */
    public void setValue(float v) {
        if (v < 0 || v > max) throw new IllegalArgumentException("value out of range");
        if (allowHalf && v * 2 != Math.floor(v * 2))
            throw new IllegalArgumentException("half value must be multiple of 0.5");
        if (!allowHalf && v != Math.floor(v))
            throw new IllegalArgumentException("non-half value must be integer");
        this.value = v;
        updateAccessibleName();   // M3-14：分值变化联动 AccessibleName
        repaint();
        if (valueListener != null) valueListener.accept(v);                           // legacy 槽先（原体）
        for (java.util.function.Consumer<Float> l : valueListeners.snapshot()) l.accept(v);       // A5 多播
    }

    /**
     * 评分不是切换型控件：selected 状态对评分无意义。
     * 覆写为 false，避免激活时翻转一个无人消费的状态字段。
     */
    @Override
    protected boolean isToggleMode() { return false; }

    /**
     * II2 方向键盘（基类钩子接入）：←/→ 评分 ∓1（钳 0~max，无环绕）。
     */
    @Override
    protected void installArrowKeyBindings(javax.swing.InputMap im) {
        javax.swing.ActionMap am = getActionMap();
        int[][] keys = {{java.awt.event.KeyEvent.VK_LEFT, -1}, {java.awt.event.KeyEvent.VK_RIGHT, 1}};
        for (int[] k : keys) {
            final int delta = k[1];
            String name = "rate-step-" + k[0];
            im.put(javax.swing.KeyStroke.getKeyStroke(k[0], 0), name);
            am.put(name, new javax.swing.AbstractAction() {
                /** 按键 ±1 星（启用态；钳 0~max——Rate.setValue 越界抛 IAE 不钳制）。 */
                @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                    if (isEnabled()) setValue(Math.max(0f, Math.min(max, value + delta)));
                }
            });
        }
    }

    // ==================== 表单取值契约（FormValueProvider 清偿） ====================

    /**
     * 表单值：当前评分的数字串（取值域 [0, max]，见 {@link #setValue(float)}）。
     * 整数值不带小数点（"4"），半星值一位小数（"3.5"）。
     * W13-T3：只读展示值覆盖（{@link #setDisplayValue(float)}）不影响表单值——
     * 仍为真实评分值（展示语义仅及绘制与 AccessibleName）。
     */
    @Override
    public String getFormValue() {
        return value == (long) value ? String.valueOf((long) value) : String.valueOf(value);
    }

    /**
     * 表单值写回：数字串解析后<b>钳制到取值域 [0, max] 并对齐步进</b>
     * （允许半星 → 最近的 0.5 倍数；不允许 → 最近整数），经 {@link #setValue(float)}
     * 单一写入口生效（重绘 + 监听器通知）。
     * <b>null 或不可解析的值静默忽略</b>、不抛异常（表单 reset/回填对脏数据的容错口径）。
     *
     * @param value 数字串（如 "3"、"3.5"；越界值钳制到域内）
     */
    @Override
    public void setFormValue(String value) {
        if (value == null) return;
        float v;
        try {
            v = Float.parseFloat(value.trim());
        } catch (NumberFormatException e) {
            return;   // 不可解析：忽略不抛
        }
        if (v < 0f) v = 0f;
        if (v > max) v = max;
        float snapped = allowHalf ? Math.round(v * 2f) / 2f : Math.round(v);
        if (snapped != this.value) setValue(snapped);
    }

    /** A5：注册评分值变化监听（多播，注册序触发）。null 抛 IAE。 */
    public void addValueListener(java.util.function.Consumer<Float> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        valueListeners.add(l);
    }

    /** A5：注销评分值变化监听。null/未注册无操作。 */
    public void removeValueListener(java.util.function.Consumer<Float> l) { valueListeners.remove(l); }

    /**
     * 设置评分值变化监听器。
     *
     * @param l 监听器，不可为 null
     * @throws IllegalArgumentException 监听器为 null 时抛出
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addValueListener} /
     *     {@link #removeValueListener}。
     */
    @Deprecated
    public void setValueListener(Consumer<Float> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.valueListener = l;
    }

    /**
     * 设置只读模式，只读时用户交互无效。
     * W13-T3 联动：退出只读（false）清除只读展示值覆盖（{@link #setDisplayValue(float)}），
     * 显示回退真实评分值；进入只读不改动既有展示覆盖。
     *
     * @param ro true 设为只读
     */
    public void setReadOnly(boolean ro) {
        this.readOnly = ro;
        if (!ro && displayValue != null) {
            displayValue = null;
            updateAccessibleName();
        }
        repaint();
    }

    /**
     * 设置只读展示值（W13-T3）。
     * <p><b>读语义落定（写死）：</b>仅 {@link #setReadOnly(boolean)} 只读态下允许调用——
     * 非只读态调用抛 {@link IllegalArgumentException}（与 {@link #setValue(float)} 严格校验
     * 口径一致）；退出只读（{@code setReadOnly(false)}）联动清除展示覆盖。</p>
     * <p><b>另立存储、绕过精度断言：</b>展示值写入独立字段（{@code displayValue}），不经
     * {@link #setValue(float)} 的 0.5 步进校验——[0, max] 内任意小数合法（如 3.7；越界仍抛
     * IAE）。{@link #getValue()} / {@link #getFormValue()} 不受影响，仍返回真实评分值。</p>
     * <p><b>展示口径：</b>绘制按半星粒度取档（如 3.7 → 三颗全星 + 第四颗半星，与 3.5 真值
     * 逐像素一致）；AccessibleName 显示串精确展示任意小数（如「3.7 星」）。</p>
     *
     * @param v 展示值（[0, max] 内任意小数；NaN 不表示任何数值，一并拒绝）
     * @throws IllegalArgumentException 非只读态调用，或值越界 [0, max]（含 NaN/±Infinity）时抛出
     */
    public void setDisplayValue(float v) {
        if (!readOnly) throw new IllegalArgumentException("setDisplayValue requires readOnly mode");
        // 全序比较形态（W13-T6 收口）：旧式 `v < 0 || v > max` 对 NaN 两半均 false 会放行——
        // 否定合取使 NaN 落入越界分支（±Infinity 既有形态本就拒绝，口径不变）
        if (!(v >= 0 && v <= max)) throw new IllegalArgumentException("value out of range");
        displayValue = v;
        updateAccessibleName();
        repaint();
    }

    /**
     * 启停联动（批 B）：hover 中被禁用时 mouseExited 的 readOnly/禁用早退不再有机会清
     * 预览分，而 paint 判定义只豁免 readOnly 不豁免禁用——预览金星将永不清除。
     * 禁用即静默清 hover 预览（hoverValue 与记忆星 hoverBandIdx）并把 hover 通道进度
     * 归零（不播退出动画；禁用是模式切换，瞬时清除符合直觉）。
     *
     * @param enabled true 启用，false 禁用
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled && (hoverValue >= 0f || hoverBandIdx >= 0)) {
            hoverValue = -1f;
            hoverBandIdx = -1;
            anim.stop("hover");
            anim.setProgress("hover", 0f);
            repaint();
        }
    }

    /**
     * 设置星星像素大小（12~48）。
     *
     * @param s 星星像素大小
     * @throws IllegalArgumentException 大小超出范围时抛出
     */
    public void setStarSize(int s) {
        if (s < 12 || s > 48) throw new IllegalArgumentException("starSize must be in [12,48]");
        this.starSize = s; revalidate(); repaint();
    }

    // --- 尺寸档位 ---
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    private static final int[] TIER_STAR = {30, 24, 18};

    /**
     * 设置尺寸档位（对齐 Element UI）：星星大小分别为 30/24/18 像素。
     *
     * @param t 档位索引：SIZE_LARGE(0) / SIZE_DEFAULT(1) / SIZE_SMALL(2)
     * @throws IllegalArgumentException 档位超出范围时抛出
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("tier out of range: " + t);
        setStarSize(TIER_STAR[t]);
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /**
     * 星形"已选"ink（满星/半星填充与同色细描边，画在 fillBlank 星底上）：
     * warning 派生到对星底 ≥3.0:1（WCAG 1.4.11 非文字对比度）。
     * <p>对照面是 drawStar 里的星底圆（fillBlank：light #FFFFFF 与旧白底一致，dark 随主题）；
     * 组件内没有数字评分文字承担同一信息（WCAG 1.4.11 冗余豁免不成立），
     * 故按达标派生而非豁免。</p>
     *
     * @return 派生后的星形 ink
     */
    private Color starInk() {
        return org.swelement.core.ElementTheme.ensureContrast(theme().getWarning(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 空星边框 ink（画在 fillBlank 星底上）：borderBase 派生到对星底 ≥3.0:1（WCAG 1.4.11）。
     * <p>空星是"未选中"语义、已选星已传达同一信息（冗余装饰可豁免），但
     * borderBase 对底仅 ~1.4:1（light {@code #DCDFE6}=1.33，描边几乎不可见），
     * 视觉上也影响可用性，故仍按达标派生。token 带 alpha 时，
     * {@link org.swelement.core.ElementTheme#ensureContrast} 内部先合成到
     * 星底再推进，落点为刚好达标的中间灰（light ≈ {@code #8F9196}），
     * 视觉上仍是"浅灰描边的空星"（selfCheck 有中性灰守护断言）。</p>
     *
     * @return 派生后的空星边框色（不透明）
     */
    private Color emptyStarInk() {
        return org.swelement.core.ElementTheme.ensureContrast(theme().getBorderBase(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 计算首选尺寸：宽度 = 星数 × 星大小 + 间距，高度 = 星大小 + 4。
     *
     * @return 首选尺寸
     */
    @Override public Dimension getPreferredSize() {
        int w = max * starSize + (max - 1) * gap + 4;
        return new Dimension(w, starSize + 4);
    }
    @Override public Dimension getMinimumSize() { return getPreferredSize(); }
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 绘制评分星星：遍历每颗星，根据当前值/hover 值决定填充比例，
     * 支持半星渲染和 hover 缩放动画。
     *
     * @param g 图形上下文
     */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float hoverAnim = anim.getProgress("hover");
        // W13-T3：只读展示值覆盖（另立存储，半星粒度取档绘制）；hover 预览仅非只读生效，
        // 与展示覆盖互斥（只读态 hoverValue 恒 -1，双保险）
        float shown = (hoverValue >= 0 && !readOnly) ? hoverValue
                : (displayValue != null ? displayValue : value);
        for (int i = 0; i < max; i++) {
            float cx = 2 + i * (starSize + gap) + starSize / 2f;
            float cy = 2 + starSize / 2f;
            float starVal = i + 1; // this star represents full value up to i+1
            float filled;
            if (shown >= starVal) filled = 1f;
            else if (shown >= starVal - 0.5f) filled = 0.5f;
            else filled = 0f;
            // 批 B：渐出判定消费记忆星——mouseExited 后 hoverValue=-1 但 hoverBandIdx 记住
            // 原 hover 星，缩放随 goTo(0f) 渐回 1.0 而非瞬跳（与 hoverStarDirtyBounds 同源）
            boolean isHovered = (hoverValue >= 0 && !readOnly)
                && hoverValue >= starVal - 0.5f && hoverValue < starVal + 0.5f
                || (hoverValue >= starVal && i == (int) hoverValue - 1)
                || (hoverValue < 0 && !readOnly && i == hoverBandIdx);
            float scale = (isHovered && hoverAnim > 0f) ? (1f + 0.12f * hoverAnim) : 1f;
            drawStar(g2, cx, cy, starSize / 2f, filled, scale);
        }
        g2.dispose();
    }

    /**
     * 绘制单颗星星：支持全填充、半填充（左半填充+右半边框）和空星。
     *
     * @param g2     图形上下文
     * @param cx     星星中心 x
     * @param cy     星星中心 y
     * @param r      星星外圈半径
     * @param filled 填充比例：0f 空星、0.5f 半星、1f 全星
     * @param scale  缩放比例（hover 动画使用）
     */
    private void drawStar(Graphics2D g2, float cx, float cy, float r, float filled, float scale) {
        Graphics2D g = (Graphics2D) g2.create();
        if (scale != 1f) {
            g.translate(cx, cy);
            g.scale(scale, scale);
            g.translate(-cx, -cy);
        }
        Path2D star = starPath(cx, cy, r);
        // 禁用灰化（评审批 D）：占位灰填充/描边（WCAG 1.4.3 disabled 豁免，同 AstCloseButton 口径）
        boolean dis = !isEnabled();
        Color ink = dis ? theme().getTextPlaceholder() : starInk();
        // 星底 = fillBlank（light #FFFFFF 与旧白底逐像素一致；dark 下不再白色星底）
        Color starBase = theme().getFillBlank();
        Color fillCol = (filled > 0f) ? ink : starBase;
        Color borderCol = (filled > 0f) ? ink
                : (dis ? theme().getTextPlaceholder() : emptyStarInk());
        // 背景：星底圆（避免穿透）
        g.setColor(starBase);
        g.fill(star);
        if (filled == 0.5f) {
            // 半星：左半填充
            g.setColor(ink);
            g.setClip(new Rectangle2D.Float(cx - r, cy - r, r, r * 2));
            g.fill(star);
            g.setClip(null);
            // 边框全部
            g.setColor(borderCol);
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(star);
        } else if (filled == 1f) {
            g.setColor(fillCol);
            g.fill(star);
            // 全填充无边框或细边框同色
            g.setColor(borderCol);
            g.setStroke(new BasicStroke(0.5f));
            g.draw(star);
        } else {
            // 空星：边框
            g.setColor(borderCol);
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(star);
        }
        g.dispose();
    }

    /**
     * 生成五角星路径：10 个顶点交替使用外圈半径和内圈半径（0.4r）。
     *
     * @param cx 中心 x
     * @param cy 中心 y
     * @param r  外圈半径
     * @return 五角星 Path2D
     */
    private static Path2D starPath(float cx, float cy, float r) {
        Path2D p = new Path2D.Float();
        double outer = r;
        double inner = r * 0.4;
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 5;
            double rr = (i % 2 == 0) ? outer : inner;
            float x = cx + (float) Math.cos(ang) * (float) rr;
            float y = cy + (float) Math.sin(ang) * (float) rr;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }

    /**
     * 根据鼠标坐标计算对应的评分值（支持半星）。
     *
     * @param p 鼠标坐标（组件内坐标）
     * @return 对应的评分值
     */
    private float valueAt(Point p) {
        int idx = (p.x - 2) / (starSize + gap);
        // 评审轻微-4：越界/缝隙死区返回 -1（「无值」语义，与 hoverValue 缺省一致）——
        // 旧返回 0f 是合法分值，mouseMoved 把缝隙死区写进 hoverValue → 预览每次划过
        // 缝隙就从当前分闪回 0 分（五颗全空）再跳下一颗
        if (idx < 0 || idx >= max) return -1f;
        int within = (p.x - 2) - idx * (starSize + gap);
        // 评审批 D S-14：星间缝隙（within >= starSize）不计入相邻星命中 → 死区
        if (within >= starSize) return -1f;
        if (allowHalf && within < starSize / 2) return idx + 0.5f;
        return idx + 1f;
    }

    /**
     * 自检：验证参数校验、值设置、半星、监听器、尺寸档位、离屏渲染、点击交互等。
     */
    @Override
    protected void selfCheck() {
        // M3-14 无障碍基础：AccessibleName = a11y.star（分值），setValue 联动更新
        AstRate a11yRate = new AstRate(5, true, 3.5f);
        assert AstMessages.getFmt("a11y.star", "3.5").equals(a11yRate.getAccessibleContext().getAccessibleName())
                : "AstRate 初始 accessibleName 应为 3.5 星, got " + a11yRate.getAccessibleContext().getAccessibleName();
        a11yRate.setValue(4f);
        assert AstMessages.getFmt("a11y.star", "4").equals(a11yRate.getAccessibleContext().getAccessibleName())
                : "AstRate 改值后 accessibleName 应联动为 4 星, got " + a11yRate.getAccessibleContext().getAccessibleName();
        boolean threw = false;
        try { new AstRate(0, false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "max 0"; threw = false;
        try { new AstRate(21, false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "max 21"; threw = false;
        try { new AstRate(5, false, 6f); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "initialValue > max"; threw = false;
        try { new AstRate(5, false, 1.5f); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "non-integer on non-half"; threw = false;
        try { new AstRate(5, true, 1.3f); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "non-0.5 multiple on half"; threw = false;
        AstRate r0 = new AstRate(5, false);
        threw = false;
        try { r0.setValue(6f); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setValue > max"; threw = false;
        try { r0.setValue(1.5f); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setValue half on non-half"; threw = false;
        try { r0.setValueListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null listener"; threw = false;
        try { r0.setStarSize(5); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "starSize too small";

        // ---- FormValueProvider 契约（表单取值清偿）：数字串（0..max），写回解析 + 域内钳制 ----
        AstRate fvpRate = new AstRate(5, true, 2.5f);
        assert fvpRate instanceof FormValueProvider : "AstRate 应实现 FormValueProvider";
        FormValueProvider rfvp = (FormValueProvider) fvpRate;
        assert "2.5".equals(rfvp.getFormValue()) : "初始值数字串, got " + rfvp.getFormValue();
        rfvp.setFormValue("4");
        assert fvpRate.getValue() == 4f && "4".equals(rfvp.getFormValue()) : "整数串写入";
        rfvp.setFormValue("3.5");
        assert fvpRate.getValue() == 3.5f && "3.5".equals(rfvp.getFormValue()) : "半星串写入";
        rfvp.setFormValue("9");
        assert fvpRate.getValue() == 5f : "越界应钳制到 max=5, got " + fvpRate.getValue();
        rfvp.setFormValue("-2");
        assert fvpRate.getValue() == 0f : "负值应钳制到 0, got " + fvpRate.getValue();
        assert "0".equals(rfvp.getFormValue()) : "钳 0 后数字串, got " + rfvp.getFormValue();
        rfvp.setFormValue("3.7");   // 非 0.5 步进：对齐最近半星
        assert fvpRate.getValue() == 3.5f : "非步进值应对齐 0.5 步进, got " + fvpRate.getValue();
        rfvp.setFormValue("abc");   // 不可解析：忽略不抛
        assert fvpRate.getValue() == 3.5f : "不可解析应忽略";
        rfvp.setFormValue(null);    // null：忽略不抛
        assert fvpRate.getValue() == 3.5f : "null 应忽略";
        // 非半星实例：步进对齐到整数
        AstRate fvpInt = new AstRate(5, false);
        FormValueProvider ifvp = (FormValueProvider) fvpInt;
        ifvp.setFormValue("3.7");
        assert fvpInt.getValue() == 4f : "非半星模式应对齐最近整数, got " + fvpInt.getValue();
        assert "4".equals(ifvp.getFormValue()) : "整数格式化, got " + ifvp.getFormValue();

        // ---- W13-T3：setDisplayValue 只读展示值钉（另立存储绕过 setValue 精度断言 + 显示串第三分支）----
        {
            AstRate dv = new AstRate(5, true, 2.5f);
            // 非只读态调用 → IAE（读语义落定，javadoc 写死）
            boolean dvThrew = false;
            try { dv.setDisplayValue(3.7f); } catch (IllegalArgumentException e) { dvThrew = true; }
            assert dvThrew : "非只读态 setDisplayValue 应 IAE";
            assert dv.getValue() == 2.5f : "IAE 后真实值不被破坏";
            // 只读态：任意小数展示值（绕过 setValue 的 0.5 步进精度断言）
            dv.setReadOnly(true);
            dv.setDisplayValue(3.7f);
            assert dv.getValue() == 2.5f : "展示值应另立存储，不写回真实值, got " + dv.getValue();
            // 显示串第三分支：a11y 星名精确展示任意小数 "3.7"
            assert AstMessages.getFmt("a11y.star", "3.7").equals(dv.getAccessibleContext().getAccessibleName())
                    : "只读展示值 a11y 应为 3.7 星, got " + dv.getAccessibleContext().getAccessibleName();
            // 精度断言未破：setValue(3.7) 仍 IAE
            dvThrew = false;
            try { dv.setValue(3.7f); } catch (IllegalArgumentException e) { dvThrew = true; }
            assert dvThrew : "setValue 任意小数仍应 IAE（精度断言未破）";
            assert dv.getValue() == 2.5f : "setValue IAE 后真实值不被破坏";
            // 表单值不受展示覆盖影响（getFormValue 仍真实值 "2.5"）
            assert "2.5".equals(((FormValueProvider) dv).getFormValue())
                    : "展示覆盖不应影响表单值, got " + ((FormValueProvider) dv).getFormValue();
            // 整数展示值：显示串不带小数点（既有口径一致）
            dv.setDisplayValue(4f);
            assert AstMessages.getFmt("a11y.star", "4").equals(dv.getAccessibleContext().getAccessibleName())
                    : "整数展示值 a11y 应为 4 星, got " + dv.getAccessibleContext().getAccessibleName();
            // 越界 IAE 且显示串/真实值不被破坏
            dvThrew = false;
            try { dv.setDisplayValue(6f); } catch (IllegalArgumentException e) { dvThrew = true; }
            assert dvThrew : "展示值 > max 应 IAE";
            dvThrew = false;
            try { dv.setDisplayValue(-0.5f); } catch (IllegalArgumentException e) { dvThrew = true; }
            assert dvThrew : "展示值 < 0 应 IAE";
            // NaN 收口钉（W13-T6）：NaN 与 0/max 比较均 false——旧式 `v < 0 || v > max` 会放行
            dvThrew = false;
            try { dv.setDisplayValue(Float.NaN); } catch (IllegalArgumentException e) { dvThrew = true; }
            assert dvThrew : "展示值 NaN 应 IAE（否定合取全序比较收口）";
            assert dv.getValue() == 2.5f : "NaN IAE 后真实值不被破坏";
            assert AstMessages.getFmt("a11y.star", "4").equals(dv.getAccessibleContext().getAccessibleName())
                    : "越界 IAE 后显示串不被破坏";
            assert dv.getValue() == 2.5f : "越界 IAE 后真实值不被破坏";
            // 绘制钉：3.7 展示 == 3.5 真值逐像素（半星粒度取档：3 全星 + 第 4 星半星）
            dv.setDisplayValue(3.7f);
            AstRate ref = new AstRate(5, true, 3.5f);
            ref.setReadOnly(true);
            dv.setSize(dv.getPreferredSize());
            ref.setSize(ref.getPreferredSize());
            java.awt.image.BufferedImage dvImg = new java.awt.image.BufferedImage(
                    dv.getWidth(), dv.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D dvG = dvImg.createGraphics();
            try { dv.paint(dvG); } finally { dvG.dispose(); }
            java.awt.image.BufferedImage refImg = new java.awt.image.BufferedImage(
                    ref.getWidth(), ref.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D refG = refImg.createGraphics();
            try { ref.paint(refG); } finally { refG.dispose(); }
            assert dvImg.getWidth() == refImg.getWidth() && dvImg.getHeight() == refImg.getHeight()
                    : "绘制钉前置：两实例尺寸应一致";
            assert AstTabs.samePixelsInRect(dvImg, refImg, 0, 0, dvImg.getWidth() - 1, dvImg.getHeight() - 1)
                    : "3.7 展示绘制应与 3.5 真值逐像素一致（半星粒度取档）";
            // setReadOnly(false) 联动清除展示覆盖，回真实值
            dv.setReadOnly(false);
            assert AstMessages.getFmt("a11y.star", "2.5").equals(dv.getAccessibleContext().getAccessibleName())
                    : "退出只读应清除展示覆盖回真实值 2.5, got " + dv.getAccessibleContext().getAccessibleName();
            dvThrew = false;
            try { dv.setDisplayValue(1f); } catch (IllegalArgumentException e) { dvThrew = true; }
            assert dvThrew : "退出只读后 setDisplayValue 应再次 IAE";
            dv.anim.stopAll();
            ref.anim.stopAll();
        }

        AstRate r = this;
        assert r.getValue() == 2.5f : "value 2.5";
        r.setValue(4f);
        assert r.getValue() == 4f : "value 4";
        // half values
        AstRate rh = new AstRate(5, true);
        rh.setValue(3.5f);
        assert rh.getValue() == 3.5f : "half value 3.5";
        // integer only
        AstRate ri = new AstRate(5, false);
        ri.setValue(3f);
        assert ri.getValue() == 3f : "integer value 3";

        // listener
        final float[] got = {-1f};
        r.setValueListener(v -> got[0] = v);
        r.setValue(1f);
        assert got[0] == 1f : "listener fired";

        // ---- A5：监听器多播样板全套（照抄 AstInputNumber 形态，Consumer<Float>）----
        AstRate ra = new AstRate(5, false, 0f);
        final java.util.List<String> a5order = new java.util.ArrayList<String>();
        java.util.function.Consumer<Float> l1 = v -> a5order.add("一:" + v);
        java.util.function.Consumer<Float> l2 = v -> a5order.add("二:" + v);
        ra.addValueListener(l1);
        ra.addValueListener(l2);
        ra.setValue(1f);   // 经 fire 点
        assert a5order.equals(java.util.Arrays.asList("一:1.0", "二:1.0"))
                : "① 双监听注册序触发: " + a5order;
        a5order.clear();
        ra.removeValueListener(l1);
        ra.removeValueListener(l1);
        ra.removeValueListener(null);
        ra.removeValueListener(v -> {});
        ra.setValue(2f);
        assert a5order.equals(java.util.Arrays.asList("二:2.0"))
                : "③ remove 幂等后仅 l2: " + a5order;
        boolean a5threw = false;
        try { ra.addValueListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
        assert a5threw : "④ add(null) 应抛 IAE";
        java.util.function.Consumer<Float> l3 = v -> a5order.add("三:" + v);
        ra.setValueListener(l3);
        a5threw = false;
        try { ra.setValueListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
        assert a5threw : "⑤ 旧 setter null 仍抛 IAE（原行为原样）";
        a5order.clear();
        ra.setValue(3f);
        assert a5order.equals(java.util.Arrays.asList("三:3.0", "二:3.0"))
                : "⑤ legacy 先/多播后: " + a5order;

        // valueAt test（间距 S1：星距 6→8 后，算式改引 r2.starSize/r2.gap 常量——公式化跟随，禁字面钉死）
        AstRate r2 = new AstRate(5, true, 0);
        assert r2.valueAt(new Point(2 + 0 * (r2.starSize + r2.gap) + 5, 10)) == 0.5f : "first star left half → 0.5";
        assert r2.valueAt(new Point(2 + 0 * (r2.starSize + r2.gap) + 18, 10)) == 1f : "first star right half → 1";
        // 评审批 D S-14：缝隙（within ≥ starSize）为死区，不计入相邻星命中；
        // 评审轻微-4：死区语义改为 -1（无值），不再返回合法分值 0
        assert r2.valueAt(new Point(2 + 0 * (r2.starSize + r2.gap) + 25, 10)) == -1f : "gap 内应为死区 -1";
        assert r2.valueAt(new Point(2 + 5 * (r2.starSize + r2.gap) + 5, 10)) == -1f
                : "末星右侧界外应为死区 -1（评审轻微-4）";
        assert r2.valueAt(new Point(2 + 2 * (r2.starSize + r2.gap) + 5, 10)) == 2.5f : "third star left → 2.5";
        assert r2.valueAt(new Point(2 + 4 * (r2.starSize + r2.gap) + 18, 10)) == 5f : "last star right → 5";

        // --- 尺寸档位：星大小随档位变化（30/24/18），非法档位抛异常 ---
        AstRate rs = new AstRate(5, false);
        assert rs.getPreferredSize().height == 24 + 4 : "default star h=" + rs.getPreferredSize().height;
        rs.setSize(SIZE_LARGE);
        assert rs.getPreferredSize().height == 30 + 4 : "large star h=" + rs.getPreferredSize().height;
        rs.setSize(SIZE_SMALL);
        assert rs.getPreferredSize().height == 18 + 4 : "small star h=" + rs.getPreferredSize().height;
        threw = false;
        try { rs.setSize(7); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "invalid tier must throw";

        // Paint + EDT click test
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("Rate SC");
            jf.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            try {
                AstRate rt = new AstRate(5, true, 0);
                final float[] clicked = {-1f};
                rt.setValueListener(v -> clicked[0] = v);
                jf.getContentPane().setLayout(new FlowLayout());
                jf.getContentPane().add(rt); jf.pack();
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(rt.getPreferredSize().width, 28, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                gg.setColor(Color.WHITE); gg.fillRect(0, 0, img.getWidth(), img.getHeight());
                try { rt.paint(gg); } finally { gg.dispose(); }
                // Click 3rd star right half → value 3
                int x = 2 + 2 * (24 + 6) + 18;
                rt.dispatchEvent(new MouseEvent(rt, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0, x, 10, 0, false));
                rt.dispatchEvent(new MouseEvent(rt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, x, 10, 1, false));
                try { Thread.sleep(30); } catch (Throwable ignore) {}
                assert clicked[0] == 3f : "clicked → 3; actual=" + clicked[0];
                // Click same again → clear
                rt.dispatchEvent(new MouseEvent(rt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, x, 10, 1, false));
                try { Thread.sleep(30); } catch (Throwable ignore) {}
                assert clicked[0] == 0f : "clicked again → 0; actual=" + clicked[0];
                // Half click
                int xh = 2 + 1 * (24 + 6) + 5;
                rt.dispatchEvent(new MouseEvent(rt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, xh, 10, 1, false));
                try { Thread.sleep(30); } catch (Throwable ignore) {}
                assert clicked[0] == 1.5f : "half click → 1.5; actual=" + clicked[0];
                // readOnly: click does nothing
                rt.setReadOnly(true);
                rt.setValue(2f);
                rt.dispatchEvent(new MouseEvent(rt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, x, 10, 1, false));
                try { Thread.sleep(30); } catch (Throwable ignore) {}
                assert rt.getValue() == 2f : "readOnly preserves value";
                // disabled（评审批 D）：点击无效 + 灰化渲染（填充应为占位灰而非 warning 金）
                rt.setReadOnly(false);
                rt.setEnabled(false);
                rt.setValue(3f);
                rt.dispatchEvent(new MouseEvent(rt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, x, 10, 1, false));
                try { Thread.sleep(30); } catch (Throwable ignore) {}
                assert rt.getValue() == 3f : "disabled preserves value";
                java.awt.image.BufferedImage disImg = new java.awt.image.BufferedImage(
                        rt.getPreferredSize().width, rt.getPreferredSize().height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D disg = disImg.createGraphics();
                try { rt.paint(disg); } finally { disg.dispose(); }
                Color ph = rt.theme().getTextPlaceholder();
                // 第 3 星（index 2）中心应为灰色填充
                int cxDis = 2 + 2 * (24 + 6) + 12;
                int dpx = disImg.getRGB(cxDis, disImg.getHeight() / 2);
                int dR = (dpx >> 16) & 0xFF, dG = (dpx >> 8) & 0xFF, dB = dpx & 0xFF;
                assert Math.abs(dR - ph.getRed()) <= 12 && Math.abs(dG - ph.getGreen()) <= 12 && Math.abs(dB - ph.getBlue()) <= 12
                        : "disabled 满星应为占位灰 " + ph + ", got rgb=" + dR + "," + dG + "," + dB;
                rt.setEnabled(true);
                rt.setValue(0f);
            } finally {
                jf.dispose();
            }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：满星/半星填充与同色描边
        //      画在 fillBlank 星底上，是"已选"信息的唯一载体（组件内无数字评分文字冗余，
        //      豁免不成立）→ warning 必须派生到达标（对绘制实际使用的色断言）----
        String savedRateTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(starInk(), theme().getFillBlank(), tn + " rate 满星填充 on 星底", 3.0f);
                // 色相语义守护：warning 派生只许向黑推进、保留"红>绿>蓝"的金色相，
                // 偏离明显（蓝反超绿/红）即视为派生失败，应改走豁免裁定
                Color ink = starInk();
                assert ink.getRed() > ink.getGreen() && ink.getGreen() > ink.getBlue()
                        : tn + " rate warning 派生色相偏离金色语义: RGB(" + ink.getRed()
                          + "," + ink.getGreen() + "," + ink.getBlue() + ")";
                // 空星边框（对星底）≥3.0（WCAG 1.4.11）：borderBase 原值仅 ~1.4:1，
                // 派生落点须仍是中性灰系（浅灰描边空星语义），不许突兀偏色
                Color emptyInk = emptyStarInk();
                assertContrast(emptyInk, theme().getFillBlank(), tn + " rate 空星边框 on 星底", 3.0f);
                int spread = Math.max(emptyInk.getRed(), Math.max(emptyInk.getGreen(), emptyInk.getBlue()))
                           - Math.min(emptyInk.getRed(), Math.min(emptyInk.getGreen(), emptyInk.getBlue()));
                assert spread <= 8 : tn + " rate 空星边框派生偏离中性灰: RGB("
                        + emptyInk.getRed() + "," + emptyInk.getGreen() + "," + emptyInk.getBlue() + ")";
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedRateTheme);
        }
        assert savedRateTheme.equals(theme().getName()) : "AstRate 自检应恢复原主题现场";

        // ---- dark 白底回归：星底 token 化后，深色主题下空星底应为 fillBlank 而非纯白 ----
        // （星底圆曾硬编码 Color.WHITE，dark 下白色星底刺眼；离屏采样末星中心验证 → finally 恢复主题）
        String savedRateDarkTheme = theme().getName();
        final Throwable[] rateDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    AstRate drt = new AstRate(5, true, 0);
                    drt.setSize(drt.getPreferredSize());
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            drt.getPreferredSize().width, drt.getPreferredSize().height,
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { drt.paint(dgg); } finally { dgg.dispose(); }
                    // 末星（index 4，空星）中心：x = 2 + 4*(starSize+gap) + starSize/2, y = 高度中心
                    int ss = drt.starSize, gp = drt.gap;
                    int sx = 2 + 4 * (ss + gp) + ss / 2, sy = dimg.getHeight() / 2;
                    int dpx = dimg.getRGB(sx, sy);
                    assert ((dpx >>> 24) & 0xFF) > 200 : dark + " 空星应绘制星底, px=" + dpx;
                    int dSample = Math.abs(((dpx >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((dpx >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((dpx & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " 空星底应为 fillBlank, px=" + dpx;
                }
            } catch (Throwable t) { rateDarkErr[0] = t; }
        }}); } catch (Throwable t) { rateDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedRateDarkTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedRateDarkTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (rateDarkErr[0] != null) throw new RuntimeException(rateDarkErr[0]);
        assert savedRateDarkTheme.equals(theme().getName()) : "Rate dark 分支后主题现场应恢复";

        assertKeyboardAccessible(this, "AstRate");

        // ---- M3#16 hover 通道脏区像素不变：两帧差分 confined + 双路等价 ----
        // 动画帧唯一视觉变化 = hover 星缩放（预览填充切换在 mouseMoved 整绘完成）。
        {
            AstRate hr = new AstRate(5, false, 0);
            int hw = hr.getPreferredSize().width, hh = hr.getPreferredSize().height;
            hr.setSize(hw, hh);
            hr.hoverValue = 2f;   // hover 值 2 → 第 2 星缩放（不派发鼠标事件，直接指定）
            hr.hoverBandIdx = Math.round(2f) - 1;   // 与 mouseMoved 的记忆公式同源
            hr.anim.get("hover").go(0f, 1f);
            hr.anim.get("hover").stop();   // 冻结起点帧值，隔离真实时钟 tick
            Rectangle hr1 = hr.hoverStarDirtyBounds();
            java.awt.image.BufferedImage i1 = new java.awt.image.BufferedImage(
                    hw, hh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g1 = i1.createGraphics();
            try { hr.paint(g1); } finally { g1.dispose(); }
            hr.anim.get("hover").go(0.5f, 1f);
            hr.anim.get("hover").stop();   // 冻结半程帧值（星放大 6%）
            Rectangle hr2 = hr.hoverStarDirtyBounds();
            java.awt.image.BufferedImage i2f = new java.awt.image.BufferedImage(
                    hw, hh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gf = i2f.createGraphics();
            try { hr.paint(gf); } finally { gf.dispose(); }
            Rectangle dirty = hr1.union(hr2);
            assert AstTabs.diffConfined(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "rate hover 两帧差分应限于星窗 " + dirty;
            assert AstTabs.anyDiff(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "rate hover 缩放应在星窗内产生实际差异";
            // 双路等价：同前帧内容下，整绘路 vs 裁剪路在脏区内逐位一致
            java.awt.image.BufferedImage i2 = new java.awt.image.BufferedImage(
                    hw, hh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = i2.createGraphics();
            g2.drawImage(i1, 0, 0, null);
            try { hr.paint(g2); } finally { g2.dispose(); }
            java.awt.image.BufferedImage i3 = new java.awt.image.BufferedImage(
                    hw, hh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g3 = i3.createGraphics();
            g3.drawImage(i1, 0, 0, null);
            g3.setClip(dirty);
            try { hr.paint(g3); } finally { g3.dispose(); }
            assert AstTabs.samePixelsInRect(i2, i3, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "rate hover 星窗裁剪重绘应与整绘（同前帧）逐位一致";
            hr.anim.stopAll();
        }

        // ---- 批 B：hover 渐出消费记忆星 + hover 中被禁用清除预览分 ----
        {
            // ① 渐出：hoverValue=-1 + hoverBandIdx=1 时，淡出进度 1→0 两帧在记忆星窗内有实际差异
            //    （修复前 hoverValue<0 时 isHovered 恒 false，两帧逐位相同——缩放瞬跳）
            AstRate fb = new AstRate(5, false, 0);
            int fw = fb.getPreferredSize().width, fh = fb.getPreferredSize().height;
            fb.setSize(fw, fh);
            fb.hoverValue = -1f;              // mouseExited 后现场
            fb.hoverBandIdx = 1;              // 记忆星 = 原 hover 星
            fb.anim.setProgress("hover", 1f);
            java.awt.image.BufferedImage f1 = new java.awt.image.BufferedImage(
                    fw, fh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D fg1 = f1.createGraphics();
            try { fb.paint(fg1); } finally { fg1.dispose(); }
            fb.anim.setProgress("hover", 0f);
            java.awt.image.BufferedImage f2 = new java.awt.image.BufferedImage(
                    fw, fh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D fg2 = f2.createGraphics();
            try { fb.paint(fg2); } finally { fg2.dispose(); }
            int sw = fb.starSize + fb.gap;
            assert AstTabs.anyDiff(f1, f2, 2 + sw, 2, 2 + sw + fb.starSize - 1, 2 + fb.starSize - 1)
                    : "批B 渐出期间记忆星应随进度收缩（帧差非空）";
            fb.anim.stopAll();

            // ② hover 中被禁用：mouseExited 早退不再清 → 禁用即清（否则预览金星永不清除）
            AstRate db = new AstRate(5, false, 0);
            db.setSize(db.getPreferredSize().width, db.getPreferredSize().height);
            db.dispatchEvent(new MouseEvent(db, MouseEvent.MOUSE_MOVED,
                    System.currentTimeMillis(), 0,
                    2 + 2 * (db.starSize + db.gap) + db.starSize / 2, db.starSize / 2 + 2, 0, false));
            assert db.hoverValue == 3f : "批B 前置：悬停第 3 星应预览 3, got " + db.hoverValue;
            db.setEnabled(false);
            assert db.hoverValue == -1f && db.hoverBandIdx == -1
                    : "批B 禁用应清除 hover 预览（hoverValue/hoverBandIdx）";
            db.setEnabled(true);
        }

        // ---- II2 方向键盘：键位结构 + 行为（钳 0~max 无环绕） ----
        AstRate kr = new AstRate(5, false, 0f);
        org.swelement.framework.util.KeyboardNavSupport.assertArrowNavigable(kr,
                new int[]{java.awt.event.KeyEvent.VK_LEFT, java.awt.event.KeyEvent.VK_RIGHT}, "AstRate");
        Object n1 = kr.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                .get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0));
        kr.getActionMap().get(n1).actionPerformed(new java.awt.event.ActionEvent(kr, 0, "k"));
        assert kr.getValue() == 1f : "→ 应 +1 星, got " + kr.getValue();
        Object n2 = kr.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                .get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0));
        kr.getActionMap().get(n2).actionPerformed(new java.awt.event.ActionEvent(kr, 0, "k"));
        kr.getActionMap().get(n2).actionPerformed(new java.awt.event.ActionEvent(kr, 0, "k"));
        assert kr.getValue() == 0f : "← 两次应回 0, got " + kr.getValue();
        kr.getActionMap().get(n2).actionPerformed(new java.awt.event.ActionEvent(kr, 0, "k"));
        assert kr.getValue() == 0f : "0 处 ← 应保持（无环绕）";

        System.out.println("AstRate self-check OK");
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstRate(5, true, 2.5f).selfCheck();
    }
}
