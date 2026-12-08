package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import java.awt.*;
import javax.swing.*;

/**
 * 单选按钮组件 — Element UI Radio 的 Java Swing 实现。
 * <p>
 * 支持两种外观模式：默认圆形单选按钮和按钮样式（el-radio-button 风格）。
 * 圆形模式：选中时显示主色圆点 + 边框高亮，未选中为灰色边框。
 * 按钮模式：选中时主色填充 + 白字，未选中为浅底 + 常规文字。
 * </p>
 *
 * <p>用法示例：</p>
 * <pre>{@code
 * AstRadio radio = new AstRadio("选项A");
 * AstRadio.Group group = new AstRadio.Group();
 * group.add(radio);
 * group.add(new AstRadio("选项B"));
 * radio.setSelected(true);
 * }</pre>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>继承 AstInteractiveComponent，支持键盘焦点与悬停动画</li>
 *   <li>Group 内部类管理互斥选中逻辑</li>
 *   <li>按钮模式与圆形模式共享动画通道（dot/border/fill），互不干扰</li>
 *   <li>按钮模式三档尺寸 {@code setSize(int)} / {@code getSizeTier()}（布局 T11 档位化：
 *       借用 AstButton 固定档位表 {40,32,28}，默认档 32 与旧版逐像素一致；
 *       圆形模式不受档位影响）</li>
 *   <li>所有状态满足 WCAG 2.1 AA 对比度要求（disabled 状态除外）</li>
 * </ul>
 */
public class AstRadio extends AstInteractiveComponent {
    /** 按钮文本。 */
    private final String text;
    /** 按钮样式开关：true 时渲染为直角分段按钮（选中=主色填充+白字），false 为默认圆形单选。 */
    private boolean buttonStyle = false;

    /** 按钮态尺寸档位：大号（高 40）。 */
    public static final int SIZE_LARGE = 0,
        /** 按钮态尺寸档位：默认（高 32）。 */ SIZE_DEFAULT = 1,
        /** 按钮态尺寸档位：小号（高 28）。 */ SIZE_SMALL = 2;

    /** 按钮态尺寸档位（布局 T11 档位化：借用 {@link AstButton} 档位表 {40,32,28}，仅 buttonStyle 生效）。 */
    private int size = SIZE_DEFAULT;

    /**
     * 初始化组件：注册圆点、边框、填充三个动画通道。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // 自绘焦点描边即本组件焦点指示（S-3 锚定），关闭基类统一焦点环避免双环
        setFocusRingEnabled(false);
        anim.register("dot", theme().getAnimBase(), Easing::easeOut);
        anim.register("border", theme().getAnimBase(), Easing::easeInOut);
        // 按钮态背景填充动画（未选中=浅底，选中=主色），与圆形态 dot/border 共存互不干扰
        anim.register("fill", theme().getAnimBase(), Easing::easeInOut);
    }

    /**
     * 选中状态变化时触发对应动画。
     *
     * @param selected 当前选中状态
     */
    @Override
    protected void onSelectedChanged(boolean selected) {
        super.onSelectedChanged(selected);
        updateAccessibleName();   // M3-14：选中态变化联动 AccessibleName
        anim.goTo("border", selected ? 1f : 0f);
        anim.goTo("dot", selected ? 1f : 0f);
        anim.goTo("fill", selected ? 1f : 0f);
        if (selectionChangeHook != null) selectionChangeHook.run();
    }

    /**
     * 设置按钮样式（el-radio-button 风格）：直角分段按钮，选中=主色填充+白字，
     * 未选中=浅底+常规文字，相邻并排时形成 segmented 外观。
     *
     * @param on true 启用按钮样式，false 恢复默认圆形单选
     */
    public void setButtonStyle(boolean on) {
        if (this.buttonStyle == on) return;
        this.buttonStyle = on;
        revalidate();
        repaint();
    }

    /**
     * @return 是否处于按钮样式
     */
    public boolean isButtonStyle() { return buttonStyle; }

    /**
     * 设置按钮态尺寸档位（布局 T11 档位化：借用 {@link AstButton} 固定档位表 {40,32,28}，
     * 与 AstCheckbox 同一做法）。圆形样式（默认外观）不受档位影响。
     *
     * @param t 档位：{@link #SIZE_LARGE} / {@link #SIZE_DEFAULT} / {@link #SIZE_SMALL}
     * @throws IllegalArgumentException 档位非法时抛出
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        this.size = t;
        revalidate();
        repaint();
    }

    /**
     * 设置按钮态尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。圆形样式不受档位影响。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /**
     * 查询按钮态尺寸档位。
     *
     * @return 档位常量：SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL
     */
    public int getSizeTier() { return size; }

    /**
     * 创建指定文本的单选按钮。
     *
     * @param text 按钮显示文本
     */
    public AstRadio(String text) {
        this.text = text;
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
     * M3-14 无障碍基础：AccessibleName = 单选文案 + "，" + 选中态键
     * （a11y.selected / a11y.unselected），构造与选中变化处联动更新。
     */
    private void updateAccessibleName() {
        String label = text != null ? text : "";
        String state = AstMessages.get(isSelected() ? "a11y.selected" : "a11y.unselected");
        getAccessibleContext().setAccessibleName(label.isEmpty() ? state : label + "，" + state);
    }

    /**
     * 获取按钮文本。
     *
     * @return 按钮文本
     */
    public String getText() { return text; }

    /**
     * 单选按钮分组：组内同一时间只有一个被选中。
     * <p>
     * 通过 {@link #add(AstRadio)} 添加按钮，自动管理互斥选中逻辑。
     * 选中变化通过 {@link AstRadio#selectionChangeHook} 回调触发。
     * </p>
     */
    public static class Group {
        /** 日志记录器（开发规范 §10）：名字沿用原来的 [AstRadio.Group] 标签。 */
        private static final AstLog.Logger LOG = AstLog.get("AstRadio.Group");

        private final java.util.List<AstRadio> radios = new java.util.ArrayList<AstRadio>();
        private AstRadio selected;
        /** 整组选中变化监听表（W13-T2；多播监听，强引用，开发规范 §8.1；快照遍历 + 消费方逐监听器隔离）。 */
        private final org.swelement.core.ListenerList<java.util.function.Consumer<AstRadio>> groupListeners =
                new org.swelement.core.ListenerList<java.util.function.Consumer<AstRadio>>();

        /**
         * 将单选按钮添加到分组，自动监听选中变化。
         *
         * @param radio 要添加的单选按钮，null 时忽略
         */
        public void add(final AstRadio radio) {
            if (radio == null) return;
            radios.add(radio);
            if (radio.isSelected()) {
                if (selected != null) selected.setSelected(false);
                selected = radio;
            }
            // 监听选中变化：通过包装 onSelectedChanged 实现
            final Group group = this;
            final Runnable prevHook = radio.selectionChangeHook;
            radio.selectionChangeHook = new Runnable() {
                /**
                 * 选中变化钩子：链式执行前驱钩子后通知组（组维护单选互斥）。
                 */
                public void run() {
                    if (prevHook != null) prevHook.run();
                    group.onRadioSelected(radio);
                }
            };
        }

        /**
         * 处理组内按钮选中变化：取消旧选中，更新当前选中。
         *
         * @param radio 新选中的按钮
         */
        void onRadioSelected(AstRadio radio) {
            if (radio.isSelected() && selected != radio) {
                AstRadio old = selected;
                selected = radio;
                if (old != null) old.setSelected(false);
                fireGroupChange(radio);   // W13-T2：互斥落定后回调，入参=新选中件
            }
        }

        /**
         * 触发整组选中变化回调（W13-T2）：按注册序多播；单个监听器抛出的 RuntimeException
         * 逐个隔离并留痕（ThemeManager/AstForm fireFieldChange 先例），不影响其余监听器
         * 与选中流程。
         *
         * @param radio 新选中的单选按钮
         */
        private void fireGroupChange(AstRadio radio) {
            for (java.util.function.Consumer<AstRadio> l : groupListeners.snapshot()) {
                try {
                    l.accept(radio);
                } catch (RuntimeException e) {
                    LOG.warn("change listener " + l.getClass().getName() + " threw: " + e);
                }
            }
        }

        /**
         * 添加整组选中变化监听器（W13-T2，A5 多播口径）：组内任一成员<b>成为选中件</b>时回调，
         * 入参=新选中的单选按钮。覆盖两条路径——成员自身 {@code setSelected(true)}
         * （经 {@link AstRadio#selectionChangeHook} 包私有钩子链式衔接）与
         * {@link #setSelectedIndex(int)} 索引口；{@link #clearSelection()} 与取消选中
         * 因无「新选中件」不回调；重复选中同一件不重复触发（与 {@code setValue} 家族
         * 同值不触发口径一致）。回调时组互斥已落定（{@code getSelected()==入参}）。
         *
         * @param l 监听器，null 时抛 IllegalArgumentException
         * @throws IllegalArgumentException l 为 null
         */
        public void addChangeListener(java.util.function.Consumer<AstRadio> l) {
            if (l == null) throw new IllegalArgumentException("listener must not be null");
            groupListeners.add(l);
        }

        /**
         * 注销整组选中变化监听器（W13-T2）。null/未注册为无操作。
         *
         * @param l 要注销的监听器
         */
        public void removeChangeListener(java.util.function.Consumer<AstRadio> l) {
            groupListeners.remove(l);
        }

        /**
         * 按索引选中组内单选按钮（W13-T2）：经成员既有 {@code setSelected(true)} 通道
         * 走组互斥与整组回调；索引越界抛异常且不改动组状态。
         *
         * @param index 组内索引（{@link #add(AstRadio)} 添加顺序）
         * @throws IndexOutOfBoundsException index 为负或不小于组内件数（含空组）
         */
        public void setSelectedIndex(int index) {
            if (index < 0 || index >= radios.size())
                throw new IndexOutOfBoundsException(
                        "radio index out of bounds: " + index + " (size=" + radios.size() + ")");
            radios.get(index).setSelected(true);
        }

        /**
         * @return 当前选中件在组内的索引（add 顺序）；无选中时 -1
         *         （与 {@link #getSelected()} 的 null 口径互补）
         */
        public int getSelectedIndex() {
            return selected == null ? -1 : radios.indexOf(selected);
        }

        /**
         * @return 当前组内选中的按钮，无选中时返回 null
         */
        public AstRadio getSelected() { return selected; }

        /**
         * 清除组内所有按钮的选中状态。
         */
        public void clearSelection() {
            if (selected != null) { selected.setSelected(false); selected = null; }
        }
    }

    /** 内部使用：选中变化钩子，供 Group 等外部机制监听。 */
    Runnable selectionChangeHook;

    /**
     * 选中态 ink（圆形样式选中描边 + 内点）：primary 派生到对白底 ≥3.0:1
     * （WCAG 1.4.11 非文字对比度；选中状态图形载体，底面 fillBlank）。
     * <p>按钮样式选中态（实心彩底白字）遵循 Element 惯例，属既有文字态家族例外，不走本公式。</p>
     *
     * @return 派生后的选中 ink
     */
    private Color checkInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 禁用态统一淡出墨：textRegular 沿"淡向底面"方向派生到刚好 ≥4.5:1
     * （评审批 D：圆形态原 paint 不判断 isEnabled、禁用无任何视觉变化；
     * 外圈/内点/文字统一用本墨；按钮模式原硬编码 #C0C4CC 亦收敛于此）。
     * 禁用控件 WCAG 1.4.3/1.4.11 豁免，本派生仅保证"淡出但仍可辨"的最低可读下限。
     */
    private Color disabledInk() {
        return org.swelement.core.ElementTheme.fadeUntilContrast(
                theme().getTextRegular(), theme().getFillBlank(), 4.5f);
    }

    /**
     * 绘制圆形单选按钮或按钮样式，根据 {@link #buttonStyle} 分派。
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        if (buttonStyle) { paintButtonStyle(g); return; }
        Graphics2D g2 = createGraphics(g);
        float dot = anim.getProgress("dot");
        float border = anim.getProgress("border");
        float hover = hoverProgress();
        // S-3 焦点可见性：聚焦时外圈描边进入选中同款 primary 派生墨（checkInk 已 ≥3.0 非文本）
        float focus = focusProgress();
        int cy = getHeight() / 2;
        int r = 8;
        int cx = r + 2;
        // 禁用态（评审批 D）：外圈/内点/文字统一淡出，不消费 hover/focus 通道
        boolean dis = !isEnabled();
        Color borderColor = dis ? disabledInk()
                : lerp(theme().getControlBorder(), checkInk(), Math.max(border, Math.max(hover, focus)));
        g2.setColor(theme().getFillBlank());
        g2.fillOval(cx - r, cy - r, r * 2, r * 2);
        g2.setColor(borderColor);
        g2.setStroke(new BasicStroke(1f));
        g2.drawOval(cx - r, cy - r, r * 2, r * 2);
        if (dot > 0.01f) {
            int innerR = (int) (4 * Math.sqrt(dot));
            g2.setColor(dis ? disabledInk() : checkInk());
            g2.fillOval(cx - innerR, cy - innerR, innerR * 2, innerR * 2);
        }
        g2.setColor(dis ? disabledInk() : theme().getTextRegular());
        g2.setFont(theme().getFontBase());
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, cx + r + 8, cy + fm.getAscent() / 2 - fm.getDescent());
        g2.dispose();
    }

    /**
     * 按钮样式绘制：直角矩形，1px 边框；选中=主色填充+白字，未选中=浅底+常规文字；
     * 禁用=静音灰（WCAG 豁免）。背景随 fill 动画在浅底↔主色间平滑过渡。
     */
    private void paintButtonStyle(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int w = getWidth(), h = getHeight();
        float fill = anim.getProgress("fill");
        float hover = hoverProgress();
        boolean enabled = isEnabled();
        Color primary = theme().getPrimary();
        Color fillBlank = theme().getFillBlank();
        // 评审批 D：禁用灰 #C0C4CC → fadeUntilContrast 派生（dark 下不再生硬浅灰）
        Color muted = disabledInk();

        Color bg, border, fg;
        if (!enabled) {
            bg = fillBlank; border = muted; fg = muted;
        } else {
            // 选中态白字彩底（实心态，按惯例不做 AA 断言）；fill 进度驱动背景与文字色平滑过渡
            bg = lerp(fillBlank, primary, fill);
            fg = lerp(theme().getTextRegular(), Color.WHITE, fill);
            // Wave3 终审 I1：未选静止边框 borderBase 1.33:1 不达 1.4.11——未选环（静止→hover
            // 全程）与圆形样式 paintComponent 同口径 controlBorder→checkInk 派生墨（≥3:1）；
            // 选中进度边框并入原生 primary 填充（选中实心态＝既有文字态家族例外不动，fill=1
            // 时边框与底同色，与改前逐位一致）
            border = lerp(theme().getControlBorder(), checkInk(), hover);
            border = lerp(border, primary, fill);
            // S-3 聚焦边框：lerp 到 primary 派生墨（≥3.0 非文本）
            float focus = focusProgress();
            if (focus > 0.01f) border = lerp(border, checkInk(), focus);
        }

        g2.setColor(bg);
        g2.fillRect(0, 0, w, h);
        g2.setColor(border);
        // 直角 1px 边框（四边各 1px 实色条，保证清晰锐利）
        g2.fillRect(0, 0, w, 1);
        g2.fillRect(0, h - 1, w, 1);
        g2.fillRect(0, 0, 1, h);
        g2.fillRect(w - 1, 0, 1, h);

        g2.setFont(theme().getFontBase());
        FontMetrics fm = g2.getFontMetrics();
        int tx = (w - fm.stringWidth(text)) / 2;
        int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
        g2.setColor(fg);
        g2.drawString(text, tx, ty);
        g2.dispose();
    }

    /**
     * 根据按钮样式返回首选尺寸：按钮态高度走控件高度唯一来源 getControlHeight
     * （布局 T11 数组源迁移，原复用 AstButton 档位表 {40,32,28}，默认 32）
     * + 文字宽+40，圆形态 28 高。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        if (buttonStyle) {
            // 按钮态：高度走 getControlHeight（布局 T11 数组源迁移，与 AstCheckbox 同源；
            // 默认档 32 与旧实现逐像素一致），width=文字宽+40（左右各 20 padding）
            int w = fm.stringWidth(text) + 40;
            return new Dimension(w, tierHeight(size));
        }
        int w = 20 + 8 + fm.stringWidth(text) + 8;
        int h = 28;
        return new Dimension(w, h);
    }

    /**
     * 按钮态档位高度（px）：控件高度唯一来源 {@code theme().getControlHeight(SizeTier.of(t))}
     * （布局 T11 数组源迁移，原复用 {@link AstButton} 固定档位表 {40,32,28}）。
     *
     * @param t 尺寸档位（SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL）
     * @return 档位对应高度（px）
     */
    private int tierHeight(int t) {
        return theme().getControlHeight(SizeTier.of(t));
    }

    /**
     * 自检：验证尺寸、选中状态切换、按钮样式、对比度、离屏渲染等。
     */
    @Override
    protected void selfCheck() {
        AstRadio r = new AstRadio("选项");
        // M3-14 无障碍基础：AccessibleName = 文案+选中态键，选中变化联动更新
        assert ("选项，" + AstMessages.get("a11y.unselected")).equals(r.getAccessibleContext().getAccessibleName())
                : "AstRadio 初始 accessibleName 应为 文案+未选中, got " + r.getAccessibleContext().getAccessibleName();
        assert r.getPreferredSize().height == 28 : "default height, got " + r.getPreferredSize().height;
        assert !r.isSelected() : "default not selected";
        r.setSelected(true);
        assert r.isSelected() : "setSelected true";
        assert ("选项，" + AstMessages.get("a11y.selected")).equals(r.getAccessibleContext().getAccessibleName())
                : "AstRadio 选中后 accessibleName 应联动为 已选中, got " + r.getAccessibleContext().getAccessibleName();
        r.setSelected(false);
        assert !r.isSelected() : "setSelected false";
        assert ("选项，" + AstMessages.get("a11y.unselected")).equals(r.getAccessibleContext().getAccessibleName())
                : "AstRadio 取消后 accessibleName 应联动为 未选中, got " + r.getAccessibleContext().getAccessibleName();
        // 对比度：文字 vs 背景（填充色）
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "radio text on fill");
        assertKeyboardAccessible(this, "AstRadio");

        // ===== P4.1：按钮样式（setButtonStyle）=====
        AstRadio br = new AstRadio("选项");
        assert !br.isButtonStyle() : "default not button style";
        br.setButtonStyle(true);
        assert br.isButtonStyle() : "setButtonStyle true";
        br.setButtonStyle(false);
        assert !br.isButtonStyle() : "setButtonStyle false";
        br.setButtonStyle(true);

        // 按钮态尺寸：height=32，width=文字宽+40
        FontMetrics fm = br.getFontMetrics(theme().getFontBase());
        int expW = fm.stringWidth("选项") + 40;
        assert br.getPreferredSize().height == 32 : "button height, got " + br.getPreferredSize().height;
        assert br.getPreferredSize().width == expW : "button width, got " + br.getPreferredSize().width;

        // ---- 布局 T11：按钮态三档高度（借用 AstButton 档位表 {40,32,28}，默认档 32 逐像素不变）----
        assert br.getSizeTier() == SIZE_DEFAULT : "默认档应为 SIZE_DEFAULT";
        br.setSize(SIZE_LARGE);
        assert br.getPreferredSize().height == 40 : "button LARGE height 40, got " + br.getPreferredSize().height;
        br.setSize(SIZE_SMALL);
        assert br.getPreferredSize().height == 28 : "button SMALL height 28, got " + br.getPreferredSize().height;
        br.setSize(SIZE_DEFAULT);
        assert br.getPreferredSize().height == 32 : "button DEFAULT height 32, got " + br.getPreferredSize().height;
        boolean tierThrew = false;
        try { br.setSize(9); } catch (IllegalArgumentException e) { tierThrew = true; }
        assert tierThrew : "非法档位必须抛 IllegalArgumentException";
        // 圆形态不受档位影响
        AstRadio circle = new AstRadio("选项");
        circle.setSize(SIZE_LARGE);
        assert circle.getPreferredSize().height == 28 : "圆形模式高度不受档位影响, got " + circle.getPreferredSize().height;
        circle.anim.stopAll();

        // 按钮态未选中：文字仍对浅底 AA（选中白字彩底按惯例豁免）
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "radio button text on fill");

        // 绘制级断言：选中态强制 fill=1，离屏绘制后背景中心像素应为 PRIMARY 不透明
        br.setSelected(true);
        br.anim.setProgress("fill", 1f);
        int bw = br.getPreferredSize().width, bh = 32;
        br.setSize(bw, bh);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                bw, bh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { br.paint(gg); } finally { gg.dispose(); }
        int px = img.getRGB(8, bh / 2);   // 远离 0.5px 边框与居中文字，取纯背景点
        int alpha = (px >>> 24) & 0xFF;
        int primRgb = theme().getPrimary().getRGB() & 0xFFFFFF;
        assert alpha == 255 : "button selected bg opaque, alpha=" + alpha;
        assert (px & 0xFFFFFF) == primRgb
                : "button selected bg must be PRIMARY, got " + Integer.toHexString(px & 0xFFFFFF);

        // 离屏绘制未选中态不抛错
        br.setSelected(false);
        br.anim.setProgress("fill", 0f);
        Graphics2D gx = img.createGraphics();
        try { br.paint(gx); } finally { gx.dispose(); }
        // 未选中按钮态像素回归（demo 迁移）：背景不透明且不得主色填充（组件原只断选中态 == PRIMARY）
        int upx = img.getRGB(8, bh / 2);
        int ualpha = (upx >>> 24) & 0xFF;
        assert ualpha == 255 : "button unselected bg opaque, alpha=" + ualpha;
        assert (upx & 0xFFFFFF) != primRgb
                : "button unselected bg must NOT be PRIMARY, got " + Integer.toHexString(upx & 0xFFFFFF);

        // ---- Group 互斥 + 按钮样式组合（demo 迁移：组件原无 Group 契约断言）----
        AstRadio rx = new AstRadio("X"); rx.setButtonStyle(true);
        AstRadio ry = new AstRadio("Y"); ry.setButtonStyle(true);
        rx.setSelected(true);
        AstRadio.Group rg = new AstRadio.Group();
        rg.add(rx); rg.add(ry);
        assert rg.getSelected() == rx : "group initial selected";
        ry.setSelected(true);
        assert !rx.isSelected() && ry.isSelected() : "group exclusivity";

        // ---- W13-T2：Group 索引口（setSelectedIndex/getSelectedIndex）+ 整组回调（Consumer 收到选中件）----
        AstRadio g0 = new AstRadio("甲");
        AstRadio g1 = new AstRadio("乙");
        AstRadio g2 = new AstRadio("丙");
        AstRadio.Group gi = new AstRadio.Group();
        gi.add(g0); gi.add(g1); gi.add(g2);
        final java.util.List<AstRadio> gotSel = new java.util.ArrayList<AstRadio>();
        final java.util.function.Consumer<AstRadio> groupCb = new java.util.function.Consumer<AstRadio>() {
            public void accept(AstRadio r) { gotSel.add(r); }
        };
        gi.addChangeListener(groupCb);
        gi.setSelectedIndex(1);
        assert gi.getSelected() == g1 && g1.isSelected() : "setSelectedIndex(1) 应选中第 2 件";
        assert gi.getSelectedIndex() == 1 : "getSelectedIndex 应读回 1, got " + gi.getSelectedIndex();
        assert gotSel.size() == 1 && gotSel.get(0) == g1 : "组回调应收到新选中件 g1, got " + gotSel;
        gi.setSelectedIndex(2);
        assert gi.getSelected() == g2 && gi.getSelectedIndex() == 2 : "setSelectedIndex(2) 后索引口应读回 2";
        assert !g1.isSelected() : "组互斥：索引切换后旧件应取消";
        assert gotSel.size() == 2 && gotSel.get(1) == g2 : "第二次选择回调应收到 g2, got " + gotSel;
        // 成员自身 setSelected 路径同样触发整组回调（:236 包私有钩子链式衔接口径）
        g0.setSelected(true);
        assert gotSel.size() == 3 && gotSel.get(2) == g0 : "成员 setSelected 路径应触发组回调收到 g0, got " + gotSel;
        assert gi.getSelectedIndex() == 0 : "成员直选后索引口应读回 0, got " + gi.getSelectedIndex();
        // 已选件重复 setSelected(true)：不重复触发（同值不触发口径，与 setValue 家族一致）
        int selCntBefore = gotSel.size();
        g0.setSelected(true);
        assert gotSel.size() == selCntBefore : "重复选中同件不得重复触发组回调";
        // 越界（含负值）必须 IOOBE，且不得破坏组状态
        boolean giIobe = false;
        try { gi.setSelectedIndex(3); } catch (IndexOutOfBoundsException e) { giIobe = true; }
        assert giIobe : "setSelectedIndex(3) 越界必须抛 IndexOutOfBoundsException";
        giIobe = false;
        try { gi.setSelectedIndex(-1); } catch (IndexOutOfBoundsException e) { giIobe = true; }
        assert giIobe : "setSelectedIndex(-1) 负索引必须抛 IndexOutOfBoundsException";
        assert gi.getSelected() == g0 && gi.getSelectedIndex() == 0 : "越界异常不得破坏组状态";
        // clearSelection（无「新选中件」）不触发回调；索引口径回落 -1（与 getSelected() null 互补）
        selCntBefore = gotSel.size();
        gi.clearSelection();
        assert gotSel.size() == selCntBefore : "clearSelection 无新选中件不触发组回调";
        assert gi.getSelectedIndex() == -1 : "无选中时 getSelectedIndex 应为 -1, got " + gi.getSelectedIndex();
        // null 监听器拒绝（A5/W12 listener 口径先例）
        boolean giNpe = false;
        try { gi.addChangeListener(null); } catch (IllegalArgumentException e) { giNpe = true; }
        assert giNpe : "addChangeListener(null) 必须抛 IllegalArgumentException";

        // ---- 评审批 D：disabled 分支（圆形淡出 + 按钮模式灰派生）----
        Color disInk = disabledInk();
        assertContrast(disInk, theme().getFillBlank(), "AstRadio 禁用淡出墨 on fillBlank");
        assert !disInk.equals(theme().getTextRegular()) : "禁用墨应较 textRegular 淡出";
        // 圆形禁用：选中态 + 禁用 → 内点中心应为淡出墨（非 primary 系 checkInk）
        AstRadio dr = new AstRadio("选项");
        dr.setSelected(true);
        dr.anim.setProgress("dot", 1f);
        dr.anim.setProgress("border", 1f);
        dr.setEnabled(false);
        dr.setSize(dr.getPreferredSize());
        java.awt.image.BufferedImage dimg = paintToImage(dr);
        int dpx = dimg.getRGB(10, dr.getHeight() / 2); // 内点中心 (cx=10, cy=h/2)
        Color dgot = new Color((dpx >> 16) & 0xFF, (dpx >> 8) & 0xFF, dpx & 0xFF);
        assert dgot.equals(disInk)
                : "圆形禁用内点应为淡出墨 " + disInk + ", got " + dgot;
        dr.setEnabled(true);
        // 按钮模式禁用：顶边框应为派生灰（非硬编码 #C0C4CC）
        AstRadio db = new AstRadio("选项");
        db.setButtonStyle(true);
        db.setEnabled(false);
        db.setSize(db.getPreferredSize());
        java.awt.image.BufferedImage dbimg = paintToImage(db);
        int bpx = dbimg.getRGB(db.getWidth() / 2, 0); // 顶边 1px 实色边框
        Color bgot = new Color((bpx >> 16) & 0xFF, (bpx >> 8) & 0xFF, bpx & 0xFF);
        assert bgot.equals(disInk) : "按钮禁用边框应为派生灰 " + disInk + ", got " + bgot;
        assert bgot.getRGB() != new Color(0xC0C4CC).getRGB() : "禁用边框不得残留 #C0C4CC 硬编码";

        // 清理动画定时器，避免自检 JVM 因非 daemon 的 AWT/EDT 不退出而挂死
        br.anim.stopAll();
        r.anim.stopAll();
        anim.stopAll();

        // ---- 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：选中描边 + 内点（对绘制实际使用的色断言）----
        // 圆形样式选中态的 primary 描边与内点是选中状态的图形载体 → 须 ≥3.0（底面 fillBlank）。
        // 按钮样式选中态（实心彩底白字）遵循 Element 惯例，属既有文字态家族例外，不在本矩阵。
        // 未选中描边（Wave3 ⑥ N2 起 = controlBorder 派生墨）：结构边界是 1.4.11 适用面，
        // borderBase 原值对白底 1.33:1 不达标，不再「按惯例保留」。
        String savedRadioTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(checkInk(), theme().getFillBlank(), tn + " AstRadio 选中描边/内点 on 白底", 3.0f);
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstRadio 未选环 on 白底 (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedRadioTheme);
        }
        assert savedRadioTheme.equals(theme().getName()) : "AstRadio 自检应恢复原主题现场";

        // Wave3 终审 I1：按钮样式未选边框（绘制级像素钉，双主题）——顶边 1px 描边像素
        // 静止态=controlBorder、hover 终态=checkInk（撤回 borderBase/primary 即红）；
        // 按钮样式选中态（实心彩底白字）遵循 Element 惯例属既有文字态家族例外，不在本钉范围
        String savedRadioBtnTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstRadio rb = new AstRadio("选项");
                rb.setButtonStyle(true);
                rb.setSize(rb.getPreferredSize());
                java.awt.image.BufferedImage bi = paintToImage(rb);
                Color restBorder = new Color(bi.getRGB(bi.getWidth() / 2, 0));
                assert restBorder.getRGB() == theme().getControlBorder().getRGB()
                        : tn + " AstRadio 按钮样式未选静止边框应为 controlBorder, got " + restBorder;
                assertContrast(restBorder, theme().getFillBlank(),
                        tn + " AstRadio 按钮样式未选静止边框 on fillBlank (1.4.11)", 3.0f);
                rb.anim.setProgress(org.swelement.core.AnimationManager.HOVER, 1f);   // hover 终态
                java.awt.image.BufferedImage bhv = paintToImage(rb);
                Color hoverBorder = new Color(bhv.getRGB(bhv.getWidth() / 2, 0));
                assert hoverBorder.getRGB() == checkInk().getRGB()
                        : tn + " AstRadio 按钮样式未选 hover 边框应收敛 checkInk, got " + hoverBorder;
                assertContrast(hoverBorder, theme().getFillBlank(),
                        tn + " AstRadio 按钮样式未选 hover 边框 on fillBlank (1.4.11)", 3.0f);
                rb.anim.stopAll();
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedRadioBtnTheme);
        }
        assert savedRadioBtnTheme.equals(theme().getName()) : "AstRadio 按钮样式边框钉后主题现场应恢复";

        // ===== S-3 焦点可见性（真实焦点路径）：窗口显示 + requestFocusInWindow → 外圈焦点描边 =====
        // 终审修复：JDK8 上合成 FocusEvent 会被 KeyboardFocusManager 吞掉（不派发给组件监听器），
        // dispatchEvent(FOCUS_GAINED) 不会驱动基类焦点通道 —— 改走真实焦点路径。
        final Throwable[] rFocusErr = {null};
        final JFrame[] rFocusHolder = {null};
        final AstRadio[] rFocusTarget = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstRadio focus SC"); rFocusHolder[0] = jf;
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    AstRadio fr = new AstRadio("聚焦"); rFocusTarget[0] = fr;
                    fr.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 0f);
                    cp.add(fr); jf.pack(); jf.setVisible(true);
                } catch (Throwable t) { rFocusErr[0] = t; }
            }});
            if (rFocusErr[0] == null) {
                final java.awt.image.BufferedImage[] r0 = {null};
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { r0[0] = paintToImage(rFocusTarget[0]); } catch (Throwable t) { rFocusErr[0] = t; }
                }});
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { rFocusTarget[0].requestFocusInWindow(); }
                    catch (Throwable t) { rFocusErr[0] = t; }
                }});
                if (rFocusErr[0] == null) {
                    boolean gained = false;
                    for (int i = 0; i < 100 && !gained; i++) {
                        Thread.sleep(20);
                        final boolean[] g = {false};
                        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                            g[0] = rFocusTarget[0].isFocusedFlag();
                        }});
                        gained = g[0];
                    }
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            AstRadio fr = rFocusTarget[0];
                            if (!fr.isFocusedFlag()) {
                            // 宿主窗口在等待窗口内未获键盘焦点：后台进程窗口在 macOS 窗口管理器下常被拒
                            //（无用户手势）——环境性降级跳过焦点落地/焦点墨断言而非误报回归；
                            // 焦点可落地的平台（Windows）仍全量断言
                            System.err.println("[AstRadio] 自检降级：宿主窗口未获键盘焦点（平台窗口管理器拒绝），"
                                    + "跳过焦点落地/焦点墨断言");
                            return;
                            }
                            fr.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 1f);
                            java.awt.image.BufferedImage r1 = paintToImage(fr);
                            // 圆外圈顶点 (10, 6)（r=8、cy=getHeight()/2=14）：1px 描边中心压在像素边界
                            // → AA 50% 混合，期望 = lerp(checkInk, fillBlank, 0.5)；
                            // 未聚焦为 borderBase 50% 混合（色距 >100，判别充分）
                            Color rInk = checkInk();
                            Color rExpect = lerp(rInk, theme().getFillBlank(), 0.5f);
                            assert r0[0].getRGB(10, 6) != r1.getRGB(10, 6) : "聚焦后单选外圈像素必须变化";
                            Color rp = new Color(r1.getRGB(10, 6));
                            int rd = Math.abs(rp.getRed() - rExpect.getRed()) + Math.abs(rp.getGreen() - rExpect.getGreen())
                                    + Math.abs(rp.getBlue() - rExpect.getBlue());
                            assert rd <= 60 : "聚焦外圈应为 checkInk 系(AA 50% 混合), px=" + rp + " expect=" + rExpect;
                        } catch (Throwable t) { rFocusErr[0] = t; }
                    }});
                }
            }
        } catch (Throwable t) { rFocusErr[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (rFocusHolder[0] != null) { rFocusHolder[0].dispose(); rFocusHolder[0] = null; }
            }}); } catch (Throwable ignored) { /* 不掩盖原始断言 */ }
        }
        if (rFocusErr[0] != null) throw new RuntimeException(rFocusErr[0]);

        System.out.println("AstRadio self-check OK");
    }

    /** 离屏绘制组件（自检辅助：含子组件，ARGB 画布）。 */
    private static java.awt.image.BufferedImage paintToImage(javax.swing.JComponent c) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, c.getWidth()), Math.max(1, c.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }

    /**
     * 程序入口，执行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstRadio("test").selfCheck();
    }
}
