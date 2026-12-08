package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * 分段控制器。
 *
 * <p>横向分段容器：单选，选中段呈「下沉」深色底白字（dark 主题派生为白色叠加，
 * 文字色经对比度矩阵验证），未选中段透明、段间 1px 细分隔线，
 * 整体胶囊圆角（S-6 控件档 4px）。三档高度 {40,32,28}（布局 T11 档位化：
 * 原固定 24 离群归档，默认档 32 与输入家族对齐；选中段/分隔线/内容绘制
 * 全部随高度自适应）。</p>
 *
 * <h3>功能特性：</h3>
 * <ul>
 *   <li>{@code addItem(String)} / {@code addItem(AstIcon)} / {@code addItem(String, AstIcon)}
 *       添加段（文字与图标至少其一）</li>
 *   <li>{@code setSelectedIndex(int)} / {@code getSelectedIndex()}：程序化选中（-1 = 无选中）</li>
 *   <li>{@code setSize(int)} / {@code getSizeTier()}：尺寸档位（{@link #SIZE_LARGE} /
 *       {@link #SIZE_DEFAULT} / {@link #SIZE_SMALL}，序数与全库一致）</li>
 *   <li>{@code addSelectionListener(IntConsumer)}：选中变化回调（参数为段下标，EDT 上执行）</li>
 *   <li>{@code removeItem(int)} / {@code clearItems()} / {@code setItems(String...)}：运行时段增删
 *       与批量替换（W10-T1）——选中钳制为程序性复位，<b>不发</b> selection 事件</li>
 *   <li>鼠标按下即选中；悬停未选中段淡灰底，hover 动画走 {@code anim.goTo} 中断续接
 *       （快速划过多段不闪回重播）</li>
 *   <li>键盘可达：← / → 切换选中段（两端钳制），Space / Enter 重发当前选中
 *       （复用基类激活绑定）</li>
 * </ul>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * AstSegmented seg = new AstSegmented();
 * seg.addItem("日"); seg.addItem("周"); seg.addItem("月");
 * seg.setSelectedIndex(0);
 * seg.addSelectionListener(i -> System.out.println("选中 " + i));
 * }</pre>
 *
 * <p>结构照库内模式：自绘 JComponent（AstInteractiveComponent）+ theme() 取色 +
 * AnimationManager + selfCheck + main。</p>
 */
public class AstSegmented extends AstInteractiveComponent {

    /** 尺寸档位：大号（高 40）。 */
    public static final int SIZE_LARGE = 0,
        /** 尺寸档位：默认（高 32，布局 T11 档位化基准档，与输入家族对齐）。 */ SIZE_DEFAULT = 1,
        /** 尺寸档位：小号（高 28）。 */ SIZE_SMALL = 2;

    /** 整体胶囊圆角半径：S-6 控件档收敛 6→4（与 AstButton 半径 4px 对齐；arc=直径语义绘制为 RADIUS*2） */
    static final int RADIUS = 4;
    /** 段内容左右内边距（间距 S1：12→16 = getSpaceMd() 尺码档，静态常量直取）。 */
    static final int PAD_X = 16;
    /** 图标与文字间距（间距 S1：4→8 = getSpaceSm() 尺码档，静态常量直取）。 */
    static final int ICON_GAP = 8;

    /**
     * 选中段「下沉」叠加色 alpha（light 主题：rgba(0,0,0,0.78)）。
     * dark 主题派生为白色叠加（见 {@link #selOverlay()}）。
     */
    private static final int SEL_ALPHA_LIGHT = (int) Math.round(0.78 * 255); // ≈199
    /** dark 主题选中段白色叠加 alpha（0.25，合成后白字对比度 ≥ 4.5:1） */
    private static final int SEL_ALPHA_DARK = (int) Math.round(0.25 * 255);  // ≈64
    /** light 主题 hover 未选中段淡灰底 alpha（黑叠加，最大值） */
    private static final int HOVER_ALPHA_LIGHT = 36;
    /** dark 主题 hover 未选中段淡灰底 alpha（白叠加，最大值） */
    private static final int HOVER_ALPHA_DARK = 46;

    /** 段数据：文字与图标至少其一非 null */
    private static final class Segment {
        final String text;
        final AstIcon icon;
        Segment(String text, AstIcon icon) {
            this.text = text;
            this.icon = icon;
        }
    }

    /** 段列表 */
    private final List<Segment> segments = new ArrayList<Segment>();
    /** 选中变化监听器（参数 = 段下标） */
    private final List<IntConsumer> selectionListeners = new ArrayList<IntConsumer>();
    /** 当前选中下标，-1 = 无选中 */
    private int selectedIndex = -1;
    /** 当前悬停段下标，-1 = 无 */
    private int hoverIndex = -1;
    /** hover 动画当前作用的段（M3#16 脏区供应商用）：退出淡出（hoverIndex=-1）仍作用在
     *  原 hover 段——段号独立记忆，不随 hoverIndex 清空。 */
    private int hoverBandIdx = -1;
    /** 当前尺寸档位（布局 T11 档位化） */
    private int sizeTier = SIZE_DEFAULT;

    // ---- 选中底滑动动画（评审批 D，参照 AstTabs 指示器 indX/indW 模式）----
    /** 选中底左缘滑动起点/终点（px） */
    private float selLeftFrom, selLeftTo;
    /** 选中底宽度滑动起点/终点（px）：进入时 0→段宽生长，取消选中时段宽→0 收缩 */
    private float selWFrom, selWTo;
    /** 选中底是否已初始化（首次选中不播入场动画前的空态） */
    private boolean selAnimInit;

    /**
     * 构造空分段控制器（无选中）。
     */
    public AstSegmented() {
        // initComponent 由基类构造器调用（注册动画 / 监听 / 键盘）
    }

    /** 非切换型控件：点击选中目标段，选中状态由 selectedIndex 维护。 */
    @Override
    protected boolean isToggleMode() { return false; }

    /**
     * 初始化：基准字号走主题 token，注册 segHover（hover 段淡灰底）与 selSlide
     * （选中底滑动）两个带脏区的动画通道，安装按下选中/hover 跟踪监听。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // 自绘焦点描边即本组件焦点指示（S-3 锚定），关闭基类统一焦点环避免双环
        setFocusRingEnabled(false);
        // 排版：基准字号随主题 token
        setFont(theme().getFontBase());
        // hover 淡灰底动画：goTo 中断续接（快速划过多段速度连续、无闪回）
        // M3#16 通道级脏区：segHover = hover 段矩形；selSlide = 滑块滑动包络
        anim.register("segHover", theme().getAnimFast(), Easing::easeInOut, this::segHoverDirtyBounds);
        // 选中底滑动动画：base 档（220ms，S-10 三档收敛；评审 200ms 就近映射，同 AstTabs 指示器）
        anim.register("selSlide", theme().getAnimBase(), Easing::easeInOut, this::selSlideDirtyBounds);
        // 鼠标：按下选中、移动跟踪 hover 段
        addMouseListener(new MouseAdapter() {
            /**
             * 按下（仅左键、启用态）：命中段即选中。
             *
             * @param e 鼠标事件
             */
            @Override
            public void mousePressed(MouseEvent e) {
                if (!isEnabled() || !SwingUtilities.isLeftMouseButton(e)) return;
                int idx = segmentAt(e.getX());
                if (idx >= 0) setSelectedIndex(idx);
            }

            /**
             * 移出：清 hover 段（禁用时忽略）。
             *
             * @param e 鼠标事件（未使用）
             */
            @Override
            public void mouseExited(MouseEvent e) {
                if (!isEnabled()) return;
                updateHover(-1);
            }
        });
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            /**
             * 移动：跟踪 hover 段变化。
             *
             * @param e 鼠标事件
             */
            @Override
            public void mouseMoved(MouseEvent e) {
                updateHover(segmentAt(e.getX()));
            }
        });
        // 键盘：← / → 切换选中段（两端钳制）
        addKeyListener(new KeyAdapter() {
            /**
             * 键盘：← / → 切换选中段（两端钳制）并消耗事件。
             *
             * @param e 按键事件
             */
            @Override
            public void keyPressed(KeyEvent e) {
                if (!isEnabled() || segments.isEmpty()) return;
                if (e.getKeyCode() == KeyEvent.VK_RIGHT) {
                    moveSelection(1);
                    e.consume();
                } else if (e.getKeyCode() == KeyEvent.VK_LEFT) {
                    moveSelection(-1);
                    e.consume();
                }
            }
        });
    }

    // ==================== 公开 API ====================

    /**
     * 添加一个纯文字段。
     *
     * @param text 段文字，不能为 null
     * @return this（链式调用）
     * @throws IllegalArgumentException 当 text 为 null 时
     */
    public AstSegmented addItem(String text) {
        return addItem(text, null);
    }

    /**
     * 添加一个纯图标段。
     *
     * @param icon 段图标，不能为 null
     * @return this（链式调用）
     * @throws IllegalArgumentException 当 icon 为 null 时
     */
    public AstSegmented addItem(AstIcon icon) {
        return addItem(null, icon);
    }

    /**
     * 添加一个「文字 + 图标」段（两者至少其一非 null）。
     *
     * @param text 段文字，可为 null（此时 icon 不能为 null）
     * @param icon 段图标，可为 null（此时 text 不能为 null）
     * @return this（链式调用）
     * @throws IllegalArgumentException 当 text 与 icon 同时为 null 时
     */
    public AstSegmented addItem(String text, AstIcon icon) {
        if (text == null && icon == null) {
            throw new IllegalArgumentException("segment needs text or icon");
        }
        segments.add(new Segment(text, icon));
        revalidate();
        repaint();
        return this;
    }

    /**
     * 段数量。
     *
     * @return 段数量
     */
    public int getItemCount() { return segments.size(); }

    // ==================== 运行时项变更（W10-T1） ====================

    /**
     * 移除第 index 个段（W10-T1）。
     * <p>选中钳制（<b>程序性复位，不发</b> {@code selection} 事件——与用户选择可区分，
     * 监听方按需主动读 {@link #getSelectedIndex()}）：删选中之前的段 → 选中随位移减一；
     * 删选中本身 → 钳到剩余末位；删至空 → -1。hover 段/记忆段按同一规则重映射，
     * 选中底滑动带直接吸附新几何（不播滑动动画——结构复位非用户切换）。</p>
     *
     * @param index 段下标（0 起）
     * @throws IndexOutOfBoundsException index 越界
     */
    public void removeItem(int index) {
        if (index < 0 || index >= segments.size()) throw new IndexOutOfBoundsException("index " + index);
        segments.remove(index);
        applyStructureChange(index);
    }

    /**
     * 清空全部段（W10-T1）：选中复位 -1（程序性复位，不发 selection 事件）。
     */
    public void clearItems() {
        segments.clear();
        applyStructureChange(-1);
    }

    /**
     * 批量替换段（W10-T1）＝ {@code clearItems()} + 逐 {@code addItem(String)}；
     * 选中复位 -1（程序性复位，不发 selection 事件）。
     *
     * @param items 段文字序列；数组不可为 null（null 元素在 addItem 处 IAE；空数组 = 仅清空）
     * @throws IllegalArgumentException items 为 null 或含 null 元素
     */
    public void setItems(String... items) {
        if (items == null) throw new IllegalArgumentException("items must not be null");
        clearItems();
        for (String s : items) addItem(s);
    }

    /**
     * 结构变更（removeItem/clearItems）后的选中/hover/滑动带复位。
     * removedAt = 被删段原下标（-1 表示全清）。
     */
    private void applyStructureChange(int removedAt) {
        int n = segments.size();
        if (removedAt < 0) {
            selectedIndex = -1;
        } else if (selectedIndex > removedAt) {
            selectedIndex--;                       // 位移：之后的段减一
        } else if (selectedIndex == removedAt) {
            selectedIndex = n - 1;                 // 删中选中：钳剩余末位（空 → -1）
        }                                          // 之前的段：选中不变
        hoverIndex = remapIndex(hoverIndex, removedAt, n);
        hoverBandIdx = remapIndex(hoverBandIdx, removedAt, n);
        updateAccessibleName();
        snapSelBand();
        revalidate();
        repaint();
    }

    /** 结构变更下标重映射：删点之后减一、命中删点清 -1（hover 类不保位）、全清 -1。 */
    private static int remapIndex(int v, int removedAt, int newSize) {
        if (v < 0) return v;
        if (removedAt < 0) return -1;
        if (v > removedAt) return v - 1;
        if (v == removedAt) return -1;
        return v < newSize ? v : -1;
    }

    /** 结构变更后选中底带直接吸附新几何（from=to=目标、进度落 1——不播滑动动画）。 */
    private void snapSelBand() {
        selAnimInit = true;   // 非空态起步，跳过首次选中入场空态
        if (selectedIndex >= 0 && selectedIndex < segments.size()) {
            int[] w = segmentWidths();
            selLeftFrom = selLeftTo = leftOf(w, selectedIndex);
            selWFrom = selWTo = Math.max(0, w[selectedIndex] - 1);
        } else {
            selWFrom = selWTo = 0;   // 无选中：带收缩为 0
        }
        anim.get("selSlide").stop();
        anim.setProgress("selSlide", 1f);
    }

    /**
     * 设置尺寸档位并刷新布局与绘制（布局 T11 档位化）。
     *
     * @param t 尺寸档位：{@link #SIZE_LARGE} / {@link #SIZE_DEFAULT} / {@link #SIZE_SMALL}
     * @throws IllegalArgumentException 当 t 不在有效范围内时抛出
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        sizeTier = t;
        revalidate();
        repaint();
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
     * 查询当前尺寸档位。
     *
     * @return 尺寸档位常量：SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL
     */
    public int getSizeTier() { return sizeTier; }

    /**
     * 当前档位高度（px）。布局 T11 数组源迁移（demo 收敛 T0）：高度唯一来源 =
     * {@code theme().getControlHeight(SizeTier.of(t))}，本类不再私有维护 {40,32,28} 字面量。
     * 包私有：自检共用。
     */
    int tierHeight() { return theme().getControlHeight(SizeTier.of(sizeTier)); }

    /**
     * 设置选中段下标。
     *
     * @param i 目标下标（0..count-1），-1 表示取消选中；越界忽略；
     *          与当前值相同则为空操作（不重复通知）
     */
    public void setSelectedIndex(int i) {
        if (i < -1 || i >= segments.size() || i == selectedIndex) return;
        int old = selectedIndex;
        selectedIndex = i;
        slideSelection(old, i);
        updateAccessibleName();   // M3-14：切换选中段联动 AccessibleName
        fireSelectionChanged(i);
        repaint();
    }

    /**
     * M3-14 无障碍基础：{@code java.awt.Component.getAccessibleContext()} 默认返回 null
     * （JComponent 不覆写），照 JPanel/AstButton 口径惰性创建
     * {@link JComponent.AccessibleJComponent}，选中段语义经 AccessibleName 暴露给辅助技术。
     */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new JComponent.AccessibleJComponent() { };
        }
        return accessibleContext;
    }

    /**
     * M3-14 无障碍基础：AccessibleName = 当前选中段文字（屏幕阅读器可读的语义名）。
     * 纯图标段无文字可读，回落既有键 {@code a11y.value}（「当前值：{0}」）携带段下标；
     * 取消选中（-1）不设，避免清空已有语义（AstButton 同口径）。
     */
    private void updateAccessibleName() {
        if (selectedIndex < 0) return;
        Segment s = segments.get(selectedIndex);
        String name = s.text != null ? s.text : AstMessages.getFmt("a11y.value", selectedIndex);
        getAccessibleContext().setAccessibleName(name);
    }

    /**
     * 选中底滑动（评审批 D）：把当前插值中的左缘/宽度捕获为新起点（中断续接，无闪回），
     * 再向目标段左缘/宽度插值。取消选中（-1）宽度收缩至 0，从无选中进入宽度自 0 生长。
     * 参照 AstTabs.slideIndicator 同款公式。
     */
    private void slideSelection(int oldIdx, int newIdx) {
        int[] w = segmentWidths();
        float p = anim.getProgress("selSlide");
        float curLeft = selLeftFrom + (selLeftTo - selLeftFrom) * p;
        float curW = selWFrom + (selWTo - selWFrom) * p;
        if (!selAnimInit) {
            selAnimInit = true;
            curLeft = newIdx >= 0 ? leftOf(w, newIdx) : 0;
            curW = 0;
        }
        selLeftFrom = curLeft;
        selWFrom = Math.max(0, curW);
        if (newIdx >= 0) {
            selLeftTo = leftOf(w, newIdx);
            selWTo = w[newIdx] - 1;
        } else {
            // 收缩：保持左缘在旧选中段内，宽度归 0
            selLeftTo = curLeft;
            selWTo = 0;
        }
        anim.go("selSlide", 0f, 1f);
    }

    /** 段 i 的左边界（基于给定段宽数组，避免重复计算）。 */
    private static int leftOf(int[] widths, int i) {
        int acc = 0;
        for (int k = 0; k < i; k++) acc += widths[k];
        return acc;
    }

    /**
     * 当前选中段下标。
     *
     * @return 选中下标，无选中返回 -1
     */
    public int getSelectedIndex() { return selectedIndex; }

    /**
     * 添加选中变化监听器（在 EDT 上执行，参数为段下标）。
     *
     * @param l 监听器，不能为 null
     */
    public void addSelectionListener(IntConsumer l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        selectionListeners.add(l);
    }

    /**
     * 移除选中变化监听器。
     *
     * @param l 监听器
     */
    public void removeSelectionListener(IntConsumer l) {
        selectionListeners.remove(l);
    }

    /**
     * 键盘激活（Space / Enter）触发：重发当前选中下标（与点击已选中段语义一致）。
     * 无选中或禁用时为空操作。
     */
    @Override
    public void doClick() {
        if (!isEnabled() || selectedIndex < 0) return;
        fireSelectionChanged(selectedIndex);
    }

    /**
     * 首选尺寸：Σ 段宽 × 当前档位高（{40,32,28}，默认 32）。段宽 = 内容宽（图标 + 间距 + 文字）+ 2 × PAD_X。
     */
    @Override
    public Dimension getPreferredSize() {
        return new Dimension(totalWidth(), tierHeight());
    }

    /**
     * 最小尺寸 = 首选尺寸（分段控件不压缩）。
     */
    @Override
    public Dimension getMinimumSize() { return getPreferredSize(); }

    // ==================== 命中与几何 ====================

    /**
     * 各段宽度（内容宽 + 2 × PAD_X），按段序排列。
     * 包私有：供绘制 / 命中 / 首选尺寸 / 自检共用。
     */
    int[] segmentWidths() {
        FontMetrics fm = getFontMetrics(getFont());
        int[] w = new int[segments.size()];
        for (int i = 0; i < segments.size(); i++) {
            Segment s = segments.get(i);
            int cw = 0;
            if (s.icon != null) cw += s.icon.getSizeValue();
            if (s.icon != null && s.text != null) cw += ICON_GAP;
            if (s.text != null) cw += fm.stringWidth(s.text);
            w[i] = cw + 2 * PAD_X;
        }
        return w;
    }

    /** 总宽：Σ 段宽。 */
    private int totalWidth() {
        int[] w = segmentWidths();
        int sum = 0;
        for (int v : w) sum += v;
        return sum;
    }

    /**
     * x 坐标 → 段下标（0 起）；落在组件水平范围之外返回 -1。
     * 包私有：供鼠标命中与自检共用。
     */
    int segmentAt(int x) {
        if (x < 0) return -1;
        int[] w = segmentWidths();
        int acc = 0;
        for (int i = 0; i < w.length; i++) {
            acc += w[i];
            if (x < acc) return i;
        }
        return -1;
    }

    /** 段 i 的左边界 x。 */
    private int segmentLeft(int i) {
        int[] w = segmentWidths();
        int acc = 0;
        for (int k = 0; k < i; k++) acc += w[k];
        return acc;
    }

    // ==================== 交互状态 ====================

    /** 更新悬停段：变化时驱动 segHover 动画（goTo 中断续接，回调在 EDT）。 */
    private void updateHover(int idx) {
        if (idx == hoverIndex) return;
        // 批 B：置 -1 前记忆原段（渐出仍作用原段，paint 判定消费 hoverBandIdx；
        // 与 move-in 路径的 M3#16 记忆写在一处）
        if (idx >= 0) hoverBandIdx = idx;
        else if (hoverIndex >= 0) hoverBandIdx = hoverIndex;
        hoverIndex = idx;
        anim.goTo("segHover", hoverIndex >= 0 ? 1f : 0f);
        repaint();
    }

    // ==================== M3#16 通道级脏区供应商 ====================

    /**
     * hover 段脏区（segHover 通道）：hover 淡灰叠加（fillRect 段矩形）是唯一视觉效应，
     * 全限在 hover 段内（文字/分隔线/选中底不随 segHover 变）。原地 alpha 类——单
     * bounds；段间 hover 迁移的旧段矩形由管理器 per-channel 并集记忆覆盖。
     */
    Rectangle segHoverDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0
                || hoverBandIdx < 0 || hoverBandIdx >= segments.size()) return null;
        int[] w = segmentWidths();
        return new Rectangle(segmentLeft(hoverBandIdx), 0, w[hoverBandIdx], getHeight());
    }

    /**
     * 选中滑块脏区（selSlide 通道）：起点 ∪ 终点 ∪ 当前插值的水平包络——滑块全程可驻
     * 位置全集（中断续接时 slideSelection 已把当前插值捕获为新 From，包络同步收窄恒覆盖）。
     * 选中段文字变色在 setSelectedIndex 时由整绘覆盖（不随 selSlide 帧变化）。
     */
    Rectangle selSlideDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0) return null;
        float p = anim.getProgress("selSlide");
        float curL = selLeftFrom + (selLeftTo - selLeftFrom) * p;
        float curW = selWFrom + (selWTo - selWFrom) * p;
        float l = Math.min(Math.min(curL, selLeftFrom), selLeftTo);
        float r = Math.max(Math.max(curL + curW, selLeftFrom + selWFrom), selLeftTo + selWTo);
        int x0 = (int) Math.floor(l);
        int x1 = (int) Math.ceil(r);
        if (x1 - x0 <= 0) return null;   // 无选中空态（宽 0）→ 整绘兜底
        return new Rectangle(x0, 0, x1 - x0, getHeight());
    }

    /** ← / → 键移动选中段（两端钳制；无选中时任意方向选中第 0 段）。 */
    private void moveSelection(int delta) {
        int target = selectedIndex < 0 ? 0 : Math.max(0, Math.min(segments.size() - 1, selectedIndex + delta));
        setSelectedIndex(target);
    }

    private void fireSelectionChanged(int index) {
        for (IntConsumer l : selectionListeners.toArray(new IntConsumer[0])) {
            l.accept(index);
        }
    }

    /**
     * 启停控件：禁用时静默清空 hover 段并把 hover 过渡进度归零（不触发动画）。
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            updateHoverQuiet();
            anim.setProgress("segHover", 0f);
        }
        repaint();
    }

    /** 禁用时清空 hover 段标记（不触发动画）。 */
    private void updateHoverQuiet() { hoverIndex = -1; }

    /** 主题切换：刷新字号 token 并重绘。 */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme, org.swelement.core.theme.Theme newTheme) {
        setFont(newTheme.getFontBase());
        revalidate();
        repaint();
    }

    // ==================== 色彩派生 ====================

    /**
     * 不透明底色上叠加半透明色的合成结果（供绘制对照与对比度断言）。
     * 包私有：自检用同一公式断言，避免「绘制与断言两套算法」漂移。
     */
    static Color composite(Color overlay, Color base) {
        float a = overlay.getAlpha() / 255f;
        int r = Math.round(overlay.getRed() * a + base.getRed() * (1 - a));
        int g = Math.round(overlay.getGreen() * a + base.getGreen() * (1 - a));
        int b = Math.round(overlay.getBlue() * a + base.getBlue() * (1 - a));
        return new Color(r, g, b);
    }

    /** 轨道底色（整体胶囊填充）：fillLight token。 */
    private Color trackColor() { return theme().getFillLight(); }

    /**
     * 胶囊外框/段分隔线墨（Wave3 ⑥ N8，1.4.11 ≥3:1）：borderBase 派生到对轨道面
     * （fillLight，框内侧的最不利相邻面）≥3:1——原值对白底 1.33:1 白底上分段件整体
     * 几乎不可辨；对页面底（fillBlank）自动 ≥3（fillBlank 恒在 fillLight 更不利一侧）。
     */
    private Color frameInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getBorderBase(), theme().getFillLight(), 3.0f);
    }

    /** 选中段叠加色：light = 黑 0.78（mac sink），dark = 白 0.25（合成后白字仍达标）。 */
    private Color selOverlay() {
        return theme().isDark()
                ? new Color(255, 255, 255, SEL_ALPHA_DARK)
                : new Color(0, 0, 0, SEL_ALPHA_LIGHT);
    }

    /** 未选中段 hover 淡灰底叠加色（乘 hover 动画进度）。 */
    private Color hoverOverlay(float progress) {
        int alpha = Math.round((theme().isDark() ? HOVER_ALPHA_DARK : HOVER_ALPHA_LIGHT) * progress);
        return theme().isDark() ? new Color(255, 255, 255, alpha) : new Color(0, 0, 0, alpha);
    }

    /** 选中段文字色：合成底上取可达标者（light → 白，dark → 白）。 */
    private Color selectedTextColor() {
        return pickTextColorForBg(composite(selOverlay(), trackColor()));
    }

    /** 未选中段文字色（getTextPrimary，合成到轨道上断言）。 */
    private Color unselectedTextColor() { return theme().getTextPrimary(); }

    /**
     * 禁用段文字色（批次二 · 6 收口）：直接取主题禁用令牌 {@code theme().getTextDisabled()}
     * （对浅/暗轨道 fillLight 均 >= 3:1，见规范 §3.2）。
     */
    private Color disabledTextColor() {
        return theme().getTextDisabled();
    }

    /**
     * 禁用态选中段底色（批次二 · 6 审查修复）：启用态暗色 {@link #selOverlay()} 合成在
     * {@code fillLight #262727} 上为 {@code #5C5D5D}，禁用墨 {@code #8D9095} 对它仅 2.06:1。
     * 禁用态改用下沉面（dark 取 {@code fillBlank #141414}，5.75:1；light 取
     * {@code borderLighter #EBEEF5}，3.02:1），保留选中段区分且双主题均 >= 3:1。
     */
    private Color disabledSelBg() {
        return theme().isDark() ? theme().getFillBlank() : theme().getBorderLighter();
    }

    // ==================== 绘制 ====================

    /**
     * 自绘分段控件：整体胶囊轨道 + 选中底随 selSlide 通道在段间滑动 + 未选中段
     * hover 淡灰叠加 + 图标/文字（选中态主色）。
     */
    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            int[] widths = segmentWidths();
            Color track = trackColor();
            float hover = anim.getProgress("segHover");

            // 整体胶囊轨道
            g2.setColor(track);
            g2.fill(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, RADIUS * 2f, RADIUS * 2f));

            // 选中 sink 底：随 selSlide 通道在段间滑动（评审批 D，参照 Tabs 指示器）
            float sp = anim.getProgress("selSlide");
            float selLeft = selLeftFrom + (selLeftTo - selLeftFrom) * sp;
            float selW = selWFrom + (selWTo - selWFrom) * sp;
            if (selW > 0.01f) {
                g2.setColor(isEnabled() ? selOverlay() : disabledSelBg());
                g2.fill(new RoundRectangle2D.Float(selLeft, 0, selW, h - 1, RADIUS * 2f, RADIUS * 2f));
            }

            // 未选中段 hover 淡灰叠加
            // 批 B：hover 判定消费记忆段——渐出期间 hoverIndex=-1 但 hoverBandIdx 记住原段，
            // 淡灰叠加随 goTo(0f) 渐隐而非瞬断（与 segHoverDirtyBounds 同源）
            for (int i = 0; i < widths.length; i++) {
                int x = segmentLeft(i);
                if (i != selectedIndex && (i == hoverIndex || i == hoverBandIdx) && isEnabled() && hover > 0.01f) {
                    g2.setColor(hoverOverlay(hover));
                    g2.fillRect(x, 1, widths[i] - 1, h - 2);
                }
            }

            // 段间 1px 分隔细线（上下内缩，不与胶囊描边相接；Wave3 ⑥ N8 随外框同墨派生）
            g2.setColor(frameInk());
            int acc = 0;
            for (int i = 0; i < widths.length - 1; i++) {
                acc += widths[i];
                g2.drawLine(acc, 4, acc, h - 5);
            }

            // 段内容（图标 + 文字，水平居中）
            FontMetrics fm = g2.getFontMetrics();
            for (int i = 0; i < widths.length; i++) {
                Segment s = segments.get(i);
                int x = segmentLeft(i);
                Color color = !isEnabled() ? disabledTextColor()
                        : (i == selectedIndex ? selectedTextColor() : unselectedTextColor());
                int contentW = 0;
                if (s.icon != null) contentW += s.icon.getSizeValue();
                if (s.icon != null && s.text != null) contentW += ICON_GAP;
                if (s.text != null) contentW += fm.stringWidth(s.text);
                float cx = x + (widths[i] - contentW) / 2f;
                float baseline = (h - fm.getHeight()) / 2f + fm.getAscent();
                if (s.icon != null) {
                    int ix = Math.round(cx);
                    int iy = (h - s.icon.getSizeValue()) / 2;
                    Graphics2D gi = (Graphics2D) g2.create();
                    gi.translate(ix, iy);
                    AstIcon.paintIcon(gi, s.icon.getTypeEnum(), color, s.icon.getSizeValue(), s.icon.getSpinPhase());
                    gi.dispose();
                    cx += s.icon.getSizeValue() + (s.text != null ? ICON_GAP : 0);
                }
                if (s.text != null) {
                    g2.setColor(color);
                    g2.drawString(s.text, cx, baseline);
                }
            }

            // 胶囊描边（1px；Wave3 ⑥ N8：frameInk 派生墨——borderBase 原值对
            // 白底 1.33:1 白底上分段件整体几乎不可辨，控件边界须 ≥3:1）
            g2.setColor(frameInk());
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 2, h - 2, RADIUS * 2f - 1, RADIUS * 2f - 1));

            // 焦点环（primary 派生 ink，随 focus 动画淡入至全不透明）
            // 本组件唯一焦点指示（胶囊描边不随焦点变化）→ 满环对轨道面须 ≥3.0（WCAG 1.4.11）
            float focus = focusProgress();
            if (focus > 0.01f) {
                Color ink = org.swelement.core.ElementTheme.ensureContrast(
                        theme().getPrimary(), theme().getFillLight(), 3.0f);
                g2.setColor(new Color(ink.getRed(), ink.getGreen(), ink.getBlue(),
                        Math.round(255 * focus)));
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 2, h - 2, RADIUS * 2f - 1, RADIUS * 2f - 1));
            }
        } finally {
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    /**
     * 自检（六组断言 + 对比度矩阵 + 主题分支）：
     * ① 构造守卫（text/icon 至少其一）；
     * ② 几何与绘制尺寸（三档高度 {40,32,28} 与非法档位守卫 / 首选尺寸 / segmentAt 命中 /
     *    离屏像素：选中 sink、未选中轨道、分隔线、LARGE 档绘制自适应）；
     * ③ 选中交互（按下选中 / 监听器触发 / 同值去重 / 越界忽略 / 超界点击 / 禁用不触发 / doClick）；
     * ④ 键盘 ← / →（移动与两端钳制）；
     * ⑤ hover 动画（goTo 中断续接：进入淡灰、退出回轨道，像素断言）；
     * ⑥ 对比度（selected/unselected/disabled/hover 文字 × 默认主题 + element-dark 分支）。
     */
    @Override
    protected void selfCheck() {
        AstSegmented seg = this;

        // ---- 组①：构造守卫 ----
        boolean threw = false;
        try { new AstSegmented().addItem((String) null, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "text/icon 全空必须抛 IllegalArgumentException";
        assert new AstSegmented().addItem("a").addItem(new AstIcon(AstIcon.Type.CHECK)) != null : "纯图标段应可添加";
        AstSegmented iconSeg0 = new AstSegmented().addItem("a");
        iconSeg0.addItem(new AstIcon(AstIcon.Type.CHECK));
        // 纯图标段计数生效（demo 迁移：组件原只断 addItem 返回非 null，未断计数）
        assert iconSeg0.getItemCount() == 2 : "纯图标段应计入段数, got " + iconSeg0.getItemCount();
        // M3-14 无障碍基础：纯图标段选中 → AccessibleName 回落既有键 a11y.value（当前值：{0}）
        iconSeg0.setSelectedIndex(1);
        assert AstMessages.getFmt("a11y.value", 1).equals(iconSeg0.getAccessibleContext().getAccessibleName())
                : "纯图标段 accessibleName 应回落 a11y.value, got " + iconSeg0.getAccessibleContext().getAccessibleName();

        // ---- 组②：几何与绘制 ----
        seg.addItem("日").addItem("周").addItem("月");
        assert seg.getItemCount() == 3 : "addItem 应累计 3 段";

        // ---- 布局 T11：三档高度 {40,32,28}（默认档 32）+ 非法档位守卫 ----
        assert seg.getSizeTier() == SIZE_DEFAULT : "默认档应为 SIZE_DEFAULT";
        assert seg.getPreferredSize().height == 32 : "默认档高应为 32, got " + seg.getPreferredSize().height;
        seg.setSize(SIZE_LARGE);
        assert seg.getPreferredSize().height == 40 : "LARGE 档高应为 40, got " + seg.getPreferredSize().height;
        seg.setSize(SIZE_SMALL);
        assert seg.getPreferredSize().height == 28 : "SMALL 档高应为 28, got " + seg.getPreferredSize().height;
        boolean tierThrew = false;
        try { seg.setSize(9); } catch (IllegalArgumentException e) { tierThrew = true; }
        assert tierThrew : "非法档位必须抛 IllegalArgumentException";
        seg.setSize(SIZE_DEFAULT);

        int[] widths = seg.segmentWidths();
        int sum = widths[0] + widths[1] + widths[2];
        int h = seg.tierHeight();
        assert seg.getPreferredSize().width == sum && seg.getPreferredSize().height == h
                : "首选尺寸应为 Σ段宽×" + h + ", got " + seg.getPreferredSize();
        seg.setSize(sum, h);
        assert seg.segmentAt(0) == 0 : "x=0 应命中段 0";
        assert seg.segmentAt(widths[0] - 1) == 0 : "段 0 末像素应命中段 0";
        assert seg.segmentAt(widths[0]) == 1 : "段 0 后应命中段 1";
        assert seg.segmentAt(sum) == -1 && seg.segmentAt(-1) == -1 : "范围外应返回 -1";

        seg.settleSel(1, 1f);
        BufferedImage bi = snap(seg);
        Color track = trackColor();
        // 采样点取段内左缘（PAD 区，避开文字笔画）：段 0 左缘 x=3，段 1 左缘 x=widths[0]+3
        int[] selPx = rgb(bi, widths[0] + 3, h / 2);
        int[] selExpect = rgbOf(composite(selOverlay(), track));
        assert near(selPx, selExpect, 14)
                : "选中段应呈 sink 深底, expect " + hex(selExpect) + " got " + hex(selPx);
        // 未选中段（段 0 左缘）
        int[] unPx = rgb(bi, 3, h / 2);
        assert near(unPx, rgbOf(track), 10)
                : "未选中段应为轨道色, expect " + hex(rgbOf(track)) + " got " + hex(unPx);
        // 分隔线（段 0 / 段 1 边界，上内缩区）
        int[] sepPx = rgb(bi, widths[0], 4);
        assert sepPx[0] < track.getRed() + 6 : "分隔线应比轨道深, got " + hex(sepPx);

        // ---- 组③：选中交互 ----
        seg.setSelectedIndex(-1);                      // 重置：组②已选中段 1（此时尚无监听器）
        final int[] fired = { -2 };
        IntConsumer listener = v -> fired[0] = v;
        seg.addSelectionListener(listener);
        press(seg, widths[0] + widths[1] / 2);        // 按下段 1
        assert seg.getSelectedIndex() == 1 && fired[0] == 1 : "按下段 1 应选中并通知";
        // M3-14 无障碍基础：AccessibleName 非空（= 当前选中段文字）
        assert "周".equals(seg.getAccessibleContext().getAccessibleName())
                : "选中段 1 后 accessibleName 应为「周」, got " + seg.getAccessibleContext().getAccessibleName();
        press(seg, 10);                                // 按下段 0
        assert seg.getSelectedIndex() == 0 && fired[0] == 0 : "按下段 0 应选中并通知";
        seg.setSelectedIndex(2);                       // 程序化选中
        assert seg.getSelectedIndex() == 2 && fired[0] == 2 : "setSelectedIndex 应通知";
        // M3-14：切换后 AccessibleName 已更新
        assert "月".equals(seg.getAccessibleContext().getAccessibleName())
                : "程序化切到段 2 后 accessibleName 应联动为「月」, got " + seg.getAccessibleContext().getAccessibleName();
        fired[0] = -1;
        seg.setSelectedIndex(2);                       // 同值去重
        assert fired[0] == -1 : "同值 setSelectedIndex 不得重复通知";
        seg.setSelectedIndex(99);                      // 越界忽略
        assert seg.getSelectedIndex() == 2 : "范围外下标应被忽略, got " + seg.getSelectedIndex(); // demo 迁移：原此处无断言
        seg.setSelectedIndex(-1);                      // 取消选中允许
        assert seg.getSelectedIndex() == -1 : "setSelectedIndex(-1) 应取消选中";
        press(seg, sum + 5);                           // 组件外 x：无选中变化
        assert fired[0] == -1 : "范围外点击不得触发";
        press(seg, 10);                                // 恢复选中段 0
        assert seg.getSelectedIndex() == 0 : "重新选中段 0";
        fired[0] = -1;
        seg.setEnabled(false);
        press(seg, 10);
        assert fired[0] == -1 && seg.getSelectedIndex() == 0 : "禁用按下不得触发";
        seg.setEnabled(true);
        seg.removeSelectionListener(listener);
        seg.doClick();
        assert fired[0] == -1 : "移除监听器后 doClick 不得通知";

        // 键盘可达：doClick 重发选中下标
        final int[] kb = { -1 };
        seg.addSelectionListener(v -> kb[0] = v);
        seg.setSelectedIndex(1);
        seg.doClick();
        assert kb[0] == 1 : "doClick 应重发选中下标（键盘 Space/Enter 路径）";

        // ---- 组④：键盘 ← / →（合成 KeyEvent 仅在组件位于已显示窗口时进入分发管线，
        //      故包进 invokeAndWait + 离屏可见 JFrame，模式同 AstDropdown 自检）----
        final Throwable[] kerr = { null };
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame kf = new JFrame("AstSegmented key SC");
                try {
                    kf.getContentPane().setLayout(new FlowLayout());
                    kf.getContentPane().add(seg);
                    kf.setSize(320, 80);
                    kf.setLocation(-3000, -3000);
                    kf.setVisible(true);
                    seg.setSelectedIndex(1);
                    key(seg, KeyEvent.VK_RIGHT);
                    assert seg.getSelectedIndex() == 2 : "→ 应移动到段 2";
                    key(seg, KeyEvent.VK_RIGHT);
                    assert seg.getSelectedIndex() == 2 : "末段 → 应钳制";
                    key(seg, KeyEvent.VK_LEFT);
                    assert seg.getSelectedIndex() == 1 : "← 应移回段 1";
                    seg.setSelectedIndex(0);
                    key(seg, KeyEvent.VK_LEFT);
                    assert seg.getSelectedIndex() == 0 : "首段 ← 应钳制";
                } finally {
                    kf.getContentPane().remove(seg);
                    kf.dispose();
                }
            }});
        } catch (Throwable t) { kerr[0] = t; }
        if (kerr[0] != null) throw new RuntimeException("键盘自检异常", kerr[0]);

        // ---- 组⑤：hover 动画（goTo 中断续接）----
        seg.settleSel(0, 1f);                         // settle：选中底已落位段 0
        enter(seg, widths[0] + widths[1] / 2);         // 悬停未选中段 1
        sleep(220);
        int[] hovPx = rgb(snap(seg), widths[0] + 3, h / 2);
        int[] hovExpect = rgbOf(composite(hoverOverlay(1f), track));
        assert near(hovPx, hovExpect, 20)
                : "hover 段应呈淡灰底, expect " + hex(hovExpect) + " got " + hex(hovPx);
        exit(seg);                                     // 离开 → 回轨道色
        sleep(220);
        int[] outPx = rgb(snap(seg), widths[0] + 3, h / 2);
        assert near(outPx, rgbOf(track), 14) : "退出 hover 应回轨道色, got " + hex(outPx);

        // ---- 评审批 D：选中底 200ms 级滑动动画（base 档，参照 Tabs 指示器）----
        // a) 通道时长 = base 档（S-10 三档收敛，评审 200ms 就近映射）
        assert anim.get("selSlide").getBaseDurationMs() == theme().getAnimBase()
                : "选中底滑动应为 base 档, got " + anim.get("selSlide").getBaseDurationMs();
        // b) 滑动到位：切换后 progress=1 时 overlay 左缘/宽度 = 目标段几何（像素断言）
        seg.settleSel(2, 1f);
        int[] seg2Px = rgb(snap(seg), widths[0] + widths[1] + 3, h / 2);
        int[] seg2Expect = rgbOf(composite(selOverlay(), track));
        assert near(seg2Px, seg2Expect, 14)
                : "滑动落位后段 2 应呈 sink 深底, expect " + hex(seg2Expect) + " got " + hex(seg2Px);
        int[] seg0Px = rgb(snap(seg), 3, h / 2);
        assert near(seg0Px, rgbOf(track), 10)
                : "滑动落位后段 0 应回轨道色, got " + hex(seg0Px);
        // c) 中断续接：动画进行中（progress=0.5）再次切换，起点应捕获当前插值位置（无闪回）
        seg.settleSel(0, 0.5f);                       // 停在段 2→段 0 半程
        float midLeft = seg.selLeftFrom + (seg.selLeftTo - seg.selLeftFrom) * 0.5f;
        seg.setSelectedIndex(1);                        // 半程打断 → 目标段 1
        float newFrom = seg.selLeftFrom;
        assert Math.abs(newFrom - midLeft) <= 1.0f
                : "中断续接应捕获当前插值位置, mid=" + midLeft + " newFrom=" + newFrom;
        seg.settleSel(-2, 1f);                          // 仅落值（选择已由上一行设置）
        // d) 取消选中：宽度收缩至 0（无 overlay）
        seg.settleSel(-1, 1f);
        assert seg.selWTo == 0f : "取消选中宽度应收缩至 0";
        seg.settleSel(0, 1f);

        // e) 布局 T11：档位切换后选中段绘制随高度自适应（LARGE 档 40 像素断言）
        seg.setSize(SIZE_LARGE);
        seg.setSize(sum, seg.tierHeight());
        int[] bigPx = rgb(snap(seg), 3, seg.getHeight() / 2);
        assert near(bigPx, rgbOf(composite(selOverlay(), track)), 14)
                : "LARGE 档选中段应呈 sink 深底（绘制随高度适配）, got " + hex(bigPx);
        int[] bigTrackPx = rgb(snap(seg), widths[0] + 3, seg.getHeight() / 2);
        assert near(bigTrackPx, rgbOf(track), 10)
                : "LARGE 档未选中段应为轨道色, got " + hex(bigTrackPx);
        seg.setSize(SIZE_DEFAULT);
        seg.setSize(sum, h);

        // ---- 组⑥：对比度矩阵（默认主题）----
        assertContrast(selectedTextColor(), composite(selOverlay(), track), "AstSegmented selected/disabled-bg");
        assertContrast(unselectedTextColor(), track, "AstSegmented unselected/track");
        assertContrast(disabledTextColor(), track, "AstSegmented disabled/track", 3.0f);
        assertContrast(unselectedTextColor(), composite(hoverOverlay(1f), track), "AstSegmented hover/track");

        // dark 主题分支：token 派生颜色在深色轨道上同样达标
        String saved = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            Color darkTrack = trackColor();
            assertContrast(selectedTextColor(), composite(selOverlay(), darkTrack), "AstSegmented[dark] selected/dark-track");
            assertContrast(unselectedTextColor(), darkTrack, "AstSegmented[dark] unselected/dark-track");
            assertContrast(disabledTextColor(), darkTrack, "AstSegmented[dark] disabled/dark-track", 3.0f);
            assertContrast(unselectedTextColor(), composite(hoverOverlay(1f), darkTrack), "AstSegmented[dark] hover/dark-track");
        } finally {
            if (!theme().getName().equals(saved)) {
                org.swelement.core.theme.ThemeManager.setCurrent(saved);
            }
        }

        assertKeyboardAccessible(seg, "AstSegmented");

        // ---- 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：焦点环（对绘制实际使用的色断言）----
        // 焦点环是本组件唯一的焦点指示（胶囊描边不随焦点变化）→ 满环须 ≥3.0。
        // 轨道为 fillLight，是最不利相邻面。
        String savedSegRingTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(
                        org.swelement.core.ElementTheme.ensureContrast(
                                theme().getPrimary(), theme().getFillLight(), 3.0f),
                        theme().getFillLight(), tn + " AstSegmented 焦点环 on 轨道面", 3.0f);
                // Wave3 ⑥ N8：胶囊外框+段分隔线（frameInk 派生墨）对轨道面/页面底 ≥3:1
                assertContrast(frameInk(), theme().getFillLight(),
                        tn + " AstSegmented 外框 on 轨道面 (1.4.11)", 3.0f);
                assertContrast(frameInk(), theme().getFillBlank(),
                        tn + " AstSegmented 外框 on 页面底 (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedSegRingTheme);
        }
        assert savedSegRingTheme.equals(theme().getName()) : "AstSegmented 非文字矩阵后主题现场应恢复";

        // ---- M3#16 通道级脏区像素不变：selSlide 滑块包络 + segHover 段带 ----
        // 协议：新鲜画布两帧差分（通道视觉变化 confined）；双路等价按「同前帧内容下
        // 脏区内逐位一致」（组件胶囊描边/文字 AA 在旧帧上重画会多累积一步，带外差异
        // 属真实全量重绘同样存在的既有属性）。驱动用 anim.get(ch).go(v,1)+stop 冻结帧值。
        {
            AstSegmented sg = new AstSegmented();
            sg.addItem("一");
            sg.addItem("二两");
            sg.addItem("三");
            sg.setSize(300, 32);
            // ① selSlide：段 0 落定后滑向段 2（选中段文字变色由 setSelectedIndex 整绘覆盖）
            sg.settleSel(0, 1f);
            sg.setSelectedIndex(2);
            sg.anim.get("selSlide").stop();   // 冻结起点帧（滑块在段 0）
            Rectangle r1 = sg.selSlideDirtyBounds();
            BufferedImage i1 = snap(sg);
            sg.anim.get("selSlide").go(0.5f, 1f);
            sg.anim.get("selSlide").stop();   // 冻结半程帧
            Rectangle r2 = sg.selSlideDirtyBounds();
            BufferedImage i2f = snap(sg);
            Rectangle dirty = r1.union(r2);
            assert AstTabs.diffConfined(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "segmented 滑块两帧差分应限于包络 " + dirty;
            assert AstTabs.anyDiff(i1, i2f, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "segmented 滑块应在包络内产生实际差异";
            BufferedImage i2 = snapOver(sg, i1);
            BufferedImage i3 = snapClip(sg, i1, dirty);
            assert AstTabs.samePixelsInRect(i2, i3, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "segmented 滑块包络裁剪重绘应与整绘（同前帧）逐位一致";

            // ② segHover：真实事件路径 hover 段 1，半程淡染帧
            AstSegmented sh = new AstSegmented();
            sh.addItem("一");
            sh.addItem("二两");
            sh.addItem("三");
            sh.setSize(300, 32);
            sh.dispatchEvent(new MouseEvent(sh, MouseEvent.MOUSE_MOVED,
                    System.currentTimeMillis(), 0, 95, 16, 0, false));
            sh.anim.get("segHover").stop();   // 冻结起点帧（无淡染）
            Rectangle h1 = sh.segHoverDirtyBounds();
            BufferedImage j1 = snap(sh);
            assert h1 != null && h1.x > 0 : "hover 段 1 应落在段 1 矩形, got " + h1;
            sh.anim.get("segHover").go(0.5f, 1f);
            sh.anim.get("segHover").stop();   // 冻结半程帧
            Rectangle h2 = sh.segHoverDirtyBounds();
            BufferedImage j2f = snap(sh);
            Rectangle hDirty = h1.union(h2);
            assert AstTabs.diffConfined(j1, j2f, hDirty.x, hDirty.y,
                    hDirty.x + hDirty.width - 1, hDirty.y + hDirty.height - 1)
                    : "segmented hover 两帧差分应限于段带 " + hDirty;
            assert AstTabs.anyDiff(j1, j2f, hDirty.x, hDirty.y,
                    hDirty.x + hDirty.width - 1, hDirty.y + hDirty.height - 1)
                    : "segmented hover 应在段带内产生实际差异";
            BufferedImage j2 = snapOver(sh, j1);
            BufferedImage j3 = snapClip(sh, j1, hDirty);
            assert AstTabs.samePixelsInRect(j2, j3, hDirty.x, hDirty.y,
                    hDirty.x + hDirty.width - 1, hDirty.y + hDirty.height - 1)
                    : "segmented hover 段带裁剪重绘应与整绘（同前帧）逐位一致";
            sh.anim.stopAll();
            sg.anim.stopAll();
        }

        // ---- 批 B：hover 渐出消费记忆段——mouseExited 后 hoverIndex=-1，淡出帧原段仍受染 ----
        {
            AstSegmented sb = new AstSegmented();
            sb.addItem("一"); sb.addItem("二"); sb.addItem("三");
            sb.setSize(sb.getPreferredSize().width, 32);
            sb.hoverIndex = -1;                       // mouseExited 后现场
            sb.hoverBandIdx = 1;                      // 记忆段 = 原 hover 段
            sb.anim.setProgress("segHover", 1f);      // 渐出起始帧（淡出动画自进度 1 起步）
            BufferedImage sbi = snap(sb);
            int[] sbW = sb.segmentWidths();
            int[] sbExpect = rgbOf(composite(hoverOverlay(1f), trackColor()));
            int[] sbGot = rgb(sbi, sbW[0] + 3, 16);
            assert near(sbGot, sbExpect, 20)
                    : "批B 渐出起始帧原段应仍受 hover 淡染, expect " + hex(sbExpect) + " got " + hex(sbGot);
            int[] sbIdle = rgb(sbi, sbW[0] + sbW[1] + 3, 16);
            assert near(sbIdle, rgbOf(trackColor()), 14)
                    : "批B 非记忆段应回轨道色, got " + hex(sbIdle);
            sb.anim.stopAll();
        }

        // ---- W10-T1：removeItem / clearItems / setItems + 选中钳制 ----
        {
            AstSegmented ms = new AstSegmented();
            ms.addItem("A"); ms.addItem("B"); ms.addItem("C"); ms.addItem("D");
            final int[] msFired = {0};
            ms.addSelectionListener(v -> msFired[0]++);
            ms.setSelectedIndex(0);                       // 删非选中（尾）：选中不变
            msFired[0] = 0;
            ms.removeItem(3);
            assert ms.getItemCount() == 3 && ms.getSelectedIndex() == 0
                    : "删非选中 → 选中不变, got " + ms.getSelectedIndex();
            ms.setSelectedIndex(1);                       // 选中 B（index 1）
            msFired[0] = 0;
            ms.removeItem(0);                             // 删选中之前的项（A）
            assert ms.getSelectedIndex() == 0 : "删选中前的项 → 选中随位移减一, got " + ms.getSelectedIndex();
            // 现有 [B, C] 选中 0=B；切到末位 C 再删——钳制可区分（无钳制会残留越界 1）
            ms.setSelectedIndex(1);
            msFired[0] = 0;
            ms.removeItem(1);                             // 删选中末位 C → 钳剩余末位 0
            assert ms.getSelectedIndex() == 0
                    : "删选中末位 → 应钳剩余末位 0, got " + ms.getSelectedIndex();
            assert msFired[0] == 0 : "钳制/位移是程序性复位，不发选择事件";
            ms.removeItem(0);                             // 删选中 B（余空）→ 空 → -1
            assert ms.getItemCount() == 0 && ms.getSelectedIndex() == -1
                    : "删至空 → 选中应 -1, got " + ms.getSelectedIndex();
            assert msFired[0] == 0 : "删至空复位同样不发选择事件";
            boolean msThrew = false;
            try { ms.removeItem(0); } catch (IndexOutOfBoundsException e) { msThrew = true; }
            assert msThrew : "removeItem 越界应 IOOBE";
            // setItems：批量替换 + 选中复位
            ms.setItems("X", "Y");
            assert ms.getItemCount() == 2 : "setItems 应批量替换, got " + ms.getItemCount();
            assert ms.getSelectedIndex() == -1 : "setItems 后选中应复位 -1";
            assert msFired[0] == 0 : "setItems 复位不发选择事件";
            boolean siThrew = false;
            try { ms.setItems((String[]) null); } catch (IllegalArgumentException e) { siThrew = true; }
            assert siThrew : "setItems(null) 应 IAE";
            siThrew = false;
            try { ms.setItems("甲", null); } catch (IllegalArgumentException e) { siThrew = true; }
            assert siThrew : "setItems 含 null 元素应 IAE（addItem 同口径）";
            // clearItems：空 + 无选中
            ms.setSelectedIndex(0);
            msFired[0] = 0;
            ms.clearItems();
            assert ms.getItemCount() == 0 && ms.getSelectedIndex() == -1
                    : "clearItems 后应空且无选中";
            assert msFired[0] == 0 : "clearItems 复位不发选择事件";
        }

        System.out.println("AstSegmented self-check OK");
    }

    // ==================== 自检辅助 ====================

    /** 在上一帧内容之上无裁剪整绘（M3#16 双路等价参照——真实 RepaintManager 语义）。 */
    private static BufferedImage snapOver(AstSegmented seg, BufferedImage prev) {
        BufferedImage bi = new BufferedImage(prev.getWidth(), prev.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D gx = bi.createGraphics();
        gx.drawImage(prev, 0, 0, null);
        seg.paint(gx);
        gx.dispose();
        return bi;
    }

    /** 在上一帧内容之上按脏区裁剪重绘（M3#16 双路等价脏区路）。 */
    private static BufferedImage snapClip(AstSegmented seg, BufferedImage prev, Rectangle clip) {
        BufferedImage bi = new BufferedImage(prev.getWidth(), prev.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D gx = bi.createGraphics();
        gx.drawImage(prev, 0, 0, null);
        gx.setClip(clip);
        seg.paint(gx);
        gx.dispose();
        return bi;
    }
    private static BufferedImage snap(AstSegmented seg) {
        BufferedImage bi = new BufferedImage(Math.max(1, seg.getWidth()), Math.max(1, seg.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D gx = bi.createGraphics();
        seg.paint(gx);
        gx.dispose();
        return bi;
    }

    /**
     * 确定性 settle（自检竞态修复 2026-09-30）：{@code setSelectedIndex} 启动 selSlide 后，
     * main 线程直接 {@code setProgress} 与 EDT 时钟在途 tick 存在 TOCTOU——{@code tickAll}
     * 快照迭代中的 {@code Animator.tick} 可晚于 settle 写回 elapsed 值（覆写 1f →
     * 「选中段应呈 sink 深底」像素断言负载敏感偶发红，6 次 4 败实证）。本助手把
     * 「选段（可选）+落值」收进 EDT 单线程执行，与时钟 tick 天然串行——settle 返回后
     * 该通道已 stop 且无任何并发写者，后续 main 线程读数/离屏快照确定。
     *
     * @param s        目标组件
     * @param idx      要设置的选中段；-2 = 不动选择（仅落值）；-1 = 取消选中
     * @param progress 落位进度值
     */
    private void settleSel(final int idx, final float progress) {
        final AstSegmented self = this;
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (idx != -2 && self.getSelectedIndex() != idx) self.setSelectedIndex(idx);
                self.anim.setProgress("selSlide", progress);
            }});
        } catch (Throwable t) {
            throw new RuntimeException("settleSel 失败 idx=" + idx, t);
        }
    }

    private static int[] rgb(BufferedImage bi, int x, int y) {
        int px = bi.getRGB(x, y);
        return new int[] { (px >> 16) & 0xFF, (px >> 8) & 0xFF, px & 0xFF };
    }

    private static int[] rgbOf(Color c) {
        return new int[] { c.getRed(), c.getGreen(), c.getBlue() };
    }

    private static boolean near(int[] a, int[] b, int tol) {
        return Math.abs(a[0] - b[0]) <= tol && Math.abs(a[1] - b[1]) <= tol && Math.abs(a[2] - b[2]) <= tol;
    }

    private static String hex(int[] c) {
        return String.format("#%02X%02X%02X", c[0], c[1], c[2]);
    }

    private static void press(AstSegmented seg, int x) {
        seg.dispatchEvent(new MouseEvent(seg, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK,
                x, seg.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
    }

    private static void enter(AstSegmented seg, int x) {
        seg.dispatchEvent(new MouseEvent(seg, MouseEvent.MOUSE_ENTERED,
                System.currentTimeMillis(), 0, x, seg.getHeight() / 2, 0, false));
        seg.dispatchEvent(new MouseEvent(seg, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, x, seg.getHeight() / 2, 0, false));
    }

    private static void exit(AstSegmented seg) {
        seg.dispatchEvent(new MouseEvent(seg, MouseEvent.MOUSE_EXITED,
                System.currentTimeMillis(), 0, -1, -1, 0, false));
    }

    private static void key(AstSegmented seg, int vk) {
        seg.dispatchEvent(new KeyEvent(seg, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, vk, KeyEvent.CHAR_UNDEFINED));
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { }
    }

    /**
     * 程序入口：运行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstSegmented().selfCheck();
    }
}
