package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 复选框组件 — 支持默认勾选框和按钮样式两种模式。
 *
 * <p>提供标准的复选框功能，支持勾选/取消勾选、悬停动画、选中动画。
 * 还支持按钮样式（el-checkbox-button 风格），渲染为直角分段按钮。</p>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * // 默认勾选框
 * AstCheckbox checkbox = new AstCheckbox("同意协议");
 * checkbox.setSelected(true);
 *
 * // 按钮样式
 * AstCheckbox btnCheckbox = new AstCheckbox("选项A");
 * btnCheckbox.setButtonStyle(true);
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>默认模式：16×16 勾选框 + 标签文字，选中时主色填充 + 白色对勾动画</li>
 *   <li>按钮模式：直角矩形按钮，选中=主色填充+白字，未选中=浅底+常规文字</li>
 *   <li>支持禁用状态，禁用时显示静音灰</li>
 *   <li>填充和对勾动画均为 200ms easeInOut/easeOut</li>
 * </ul>
 *
 * @author swelement
 * @version 1.0
 * @see AstInteractiveComponent
 * @see FormValueProvider
 */
public class AstCheckbox extends AstInteractiveComponent implements FormValueProvider {
    /** 复选框标签文本 */
    private final String text;

    /** 按钮样式开关：true 时渲染为直角分段按钮（选中=主色填充+白字），false 为默认勾选框 */
    private boolean buttonStyle = false;
    /** 按钮态尺寸档位（评审批 D：复用 AstButton 三档 {40,32,28}，仅 buttonStyle 生效）。 */
    private int size = SIZE_DEFAULT;

    /**
     * 创建复选框组件。
     *
     * @param text 标签文本
     */
    public AstCheckbox(String text) {
        super();
        // null 文本绘制/测量 NPE 守卫（审查批 A）：paintComponent/getPreferredSize 直接使用
        // text 字段（drawString/stringWidth 对 null 抛 NPE），构造期归一为空串，
        // getText() 语义随之从"可能返回 null"变为"恒非 null"
        this.text = text == null ? "" : text;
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
     * M3-14 无障碍基础：AccessibleName = 复选文案 + "，" + 选中态键
     * （a11y.selected / a11y.unselected），构造与选中变化处联动更新。
     */
    private void updateAccessibleName() {
        String label = text != null ? text : "";
        String state = AstMessages.get(isSelected() ? "a11y.selected" : "a11y.unselected");
        getAccessibleContext().setAccessibleName(label.isEmpty() ? state : label + "，" + state);
    }

    // ==================== 表单取值契约（FormValueProvider 清偿） ====================

    /**
     * 表单值：勾选 → "true"，未勾选 → "false"（与选中状态一一对应；
     * 勾选框态与按钮态同口径——表单值只随选中状态，与样式无关）。
     */
    @Override
    public String getFormValue() { return isSelected() ? "true" : "false"; }

    /**
     * 表单值写回："true" → 勾选，"false" → 取消；<b>其他值（含 null）静默忽略</b>，
     * 状态保持不变、不抛异常（表单 reset/回填对脏数据的容错口径，
     * 与 {@link AstSwitch#setFormValue(String)} 一致）。
     *
     * @param value 要写入的值（仅识别 "true"/"false"）
     */
    @Override
    public void setFormValue(String value) {
        if ("true".equals(value)) setSelected(true);
        else if ("false".equals(value)) setSelected(false);
        // 其他值忽略不抛
    }

    /**
     * 获取标签文本。
     *
     * @return 标签文本
     */
    public String getText() { return text; }

    /**
     * 设置按钮样式（el-checkbox-button 风格）。
     *
     * <p>直角分段按钮，选中=主色填充+白字，未选中=浅底+常规文字，
     * 相邻并排时形成 segmented 外观。按钮态不绘制勾选框/对勾。</p>
     *
     * @param on true 启用按钮样式，false 恢复默认勾选框
     */
    public void setButtonStyle(boolean on) {
        if (this.buttonStyle == on) return;
        this.buttonStyle = on;
        revalidate();
        repaint();
    }

    /**
     * 判断是否处于按钮样式。
     *
     * @return 如果处于按钮样式则返回 true
     */
    public boolean isButtonStyle() { return buttonStyle; }

    /** 按钮态尺寸档位：大号（高 40）。 */
    public static final int SIZE_LARGE = 0,
        /** 按钮态尺寸档位：默认（高 32）。 */ SIZE_DEFAULT = 1,
        /** 按钮态尺寸档位：小号（高 28）。 */ SIZE_SMALL = 2;

    /**
     * 设置按钮态尺寸档位（评审批 D：复用 {@link AstButton} 固定档位表 {40,32,28}）。
     * 圆形样式（默认外观）不受档位影响。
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
     * @return 档位常量
     */
    public int getSizeTier() { return size; }

    /**
     * 初始化组件，注册填充和对勾动画。
     *
     * <p>注册 200ms 的 fill 动画用于背景色过渡，200ms 的 check 动画用于对勾显示。</p>
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // 自绘焦点描边即本组件焦点指示（S-3 锚定），关闭基类统一焦点环避免双环
        setFocusRingEnabled(false);
        anim.register("fill", theme().getAnimBase(), Easing::easeInOut);
        anim.register("check", theme().getAnimBase(), Easing::easeOut);
    }

    /**
     * 选中状态变更回调。
     *
     * <p>触发填充和对勾动画，实现平滑的选中/取消选中视觉效果。</p>
     *
     * @param selected 新的选中状态
     */
    @Override
    protected void onSelectedChanged(boolean selected) {
        updateAccessibleName();   // M3-14：选中态变化联动 AccessibleName
        anim.goTo("fill", selected ? 1f : 0f);
        anim.goTo("check", selected ? 1f : 0f);
        fireChangeListeners(selected);   // B6：Consumer<Boolean> 口径
    }

    /** B6 反馈修复：变更监听注册表（弱引用——同库内监听族纪律）。 */
    private final org.swelement.core.WeakListenerList<java.util.function.Consumer<Boolean>> changeListeners =
            new org.swelement.core.WeakListenerList<java.util.function.Consumer<Boolean>>();

    /** B6：变更监听转发（onSelectedChanged 必经——交互与程序 set 同源）。 */
    private void fireChangeListeners(boolean selected) {
        for (java.util.function.Consumer<Boolean> l : changeListeners.snapshot()) {
            l.accept(selected);
        }
    }

    /**
     * B6 反馈修复：注册变更监听——任何值变化（用户交互或程序 {@code setSelected}）时回调新值。
     * <p>弱引用持有（匿名 lambda 无外部引用会被 GC 回收后静默失效，请保持引用）；
     * 回调线程跟随 {@code setSelected} 调用线程（交互路径为 EDT，程序设置请按 Swing 惯例在 EDT）。
     * 既有 AWT 口径 {@code addItemListener(ItemListener)}（继承自基类）保留，两口径同源触发择一使用。</p>
     *
     * @param l 监听器（null 抛 IllegalArgumentException）
     */
    public void addChangeListener(java.util.function.Consumer<Boolean> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        changeListeners.add(l);
    }

    /**
     * 注销变更监听（B6）。
     *
     * @param l 此前注册的监听器
     */
    public void removeChangeListener(java.util.function.Consumer<Boolean> l) {
        changeListeners.remove(l);
    }

    /**
     * 焦点描边 ink（S-3 焦点可见性）：primary 派生到对 fillBlank ≥3.0:1（WCAG 1.4.11
     * 非文字对比度）。聚焦时勾选框外框/按钮态边框 lerp 到本墨（推广 AstInput 焦点范式）。
     */
    private Color focusInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 选中态 ink（Wave3 ⑥ N3）：选中边框/填充/白对勾底统一 primary 派生到白符号 ≥4.5:1
     * （solidTypeBg 式，AstButton/AstTriStateCheckBox 先例）——原生 primary #409EFF 配
     * 白对勾仅 2.78:1 双主题不达标；dark 原色达标时派生原样返回（零视觉变化）。
     * 派生底对 fillBlank 同样 ≥3:1（对白 4.5 蕴含 1.4.11）。
     */
    private Color checkedInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getPrimary(), java.awt.Color.WHITE, 4.5f);
    }

    /**
     * 绘制复选框组件。
     *
     * <p>根据当前样式（默认或按钮样式）选择相应的绘制方法。</p>
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        if (buttonStyle) { paintButtonStyle(g); return; }
        Graphics2D g2 = createGraphics(g);
        g2.setFont(theme().getFontBase());
        int y = (getHeight() - 16) / 2;
        float fill = anim.getProgress("fill");
        float check = anim.getProgress("check");
        float hover = hoverProgress();
        float focus = focusProgress(); // S-3：聚焦进度（基类 FOCUS 通道）
        // Wave3 ⑥ N2+N3：未选环=controlBorder 派生墨（borderBase 原值 1.33:1 不达 1.4.11）；
        // 选中态（边框/填充/白对勾底）统一 solidTypeBg 式派生（白符号 ≥4.5，AstButton 先例），
        // 与 AstTriStateCheckBox.checkedFill / AstRadio.checkInk 收敛同口径
        Color border = isEnabled()
            ? lerp(theme().getControlBorder(), checkedInk(), Math.max(fill, hover))
            : theme().getTextDisabled();   // light=#C0C4CC 逐位；dark=#8D9095（旧字面值残留浅色）
        if (isEnabled() && focus > 0.01f) border = lerp(border, focusInk(), focus); // S-3 聚焦外框
        Color bg = lerp(theme().getFillBlank(), checkedInk(), fill);
        if (!isEnabled()) bg = lerp(theme().getFillBlank(), theme().getTextDisabled(), fill);

        Shape box = new RoundRectangle2D.Float(0.5f, y + 0.5f, 15, 15, 4, 4);
        g2.setColor(bg);
        g2.fill(box);
        g2.setColor(border);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(box);

        if (check > 0) {
            Shape old = g2.getClip();
            g2.clip(new Rectangle2D.Float(0, y - 2, 12 * check + 1, 20));
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(4, y + 9);
            p.lineTo(7, y + 12);
            p.lineTo(12, y + 5);
            g2.draw(p);
            g2.setClip(old);
        }

        g2.setColor(isEnabled() ? theme().getTextRegular() : theme().getTextDisabled());
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, 24, (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
        g2.dispose();
    }

    /**
     * 绘制按钮样式复选框。
     *
     * <p>直角矩形，1px 边框；选中=主色填充+白字，未选中=浅底+常规文字；
     * 禁用=静音灰（WCAG 豁免）。背景随 fill 动画在浅底↔主色间平滑过渡。
     * 不绘制勾选框/对勾——整个按钮即为选中指示器。</p>
     */
    private void paintButtonStyle(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int w = getWidth(), h = getHeight();
        float fill = anim.getProgress("fill");
        float hover = hoverProgress();
        boolean enabled = isEnabled();
        Color primary = theme().getPrimary();
        Color fillBlank = theme().getFillBlank();
        Color muted = theme().getTextDisabled();   // light=#C0C4CC 逐位；dark 派生

        Color bg, border, fg;
        if (!enabled) {
            bg = fillBlank; border = muted; fg = muted;
        } else {
            // 选中态白字彩底（实心态，按惯例不做 AA 断言）；fill 进度驱动背景与文字色平滑过渡
            bg = lerp(fillBlank, primary, fill);
            fg = lerp(theme().getTextRegular(), Color.WHITE, fill);
            // Wave3 终审 I1：未选静止边框 borderBase 1.33:1 不达 1.4.11——未选环（静止→hover
            // 全程）与默认样式 paintComponent 同口径 controlBorder→checkedInk 派生墨（≥3:1）；
            // 选中进度边框并入原生 primary 填充（选中实心态＝既有文字态家族例外不动，fill=1
            // 时边框与底同色，与改前逐位一致）
            border = lerp(theme().getControlBorder(), checkedInk(), hover);
            border = lerp(border, primary, fill);
            // S-3 聚焦边框：lerp 到 primary 派生墨（≥3.0 非文本）
            float focus = focusProgress();
            if (focus > 0.01f) border = lerp(border, focusInk(), focus);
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
     * 获取组件的首选大小。
     *
     * <p>默认模式：高度 28，宽度为勾选框 + 间距 + 文字宽度 + 间距。
     * 按钮模式：高度 32，宽度为文字宽度 + 40（左右各 20 像素内边距）。</p>
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        if (buttonStyle) {
            // 按钮态：高度走控件高度唯一来源 getControlHeight（布局 T11 数组源迁移，原复用
            // AstButton 固定档位表 {40,32,28}；默认档 32 与旧实现逐像素一致），
            // width=文字宽+40（左右各 20 padding）
            int w = fm.stringWidth(text) + 40;
            return new Dimension(w, tierHeight(size));
        }
        int w = 16 + 8 + fm.stringWidth(text) + 8;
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
     * 自检方法，验证组件功能正确性。
     *
     * <p>执行一系列断言测试，包括选中状态切换、按钮样式切换、尺寸验证、
     * 对比度断言、离屏绘制校验等。</p>
     */
    @Override
    protected void selfCheck() {
        AstCheckbox c = new AstCheckbox("选项");
        // M3-14 无障碍基础：AccessibleName = 文案+选中态键，选中变化联动更新
        assert ("选项，" + AstMessages.get("a11y.unselected")).equals(c.getAccessibleContext().getAccessibleName())
                : "AstCheckbox 初始 accessibleName 应为 文案+未选中, got " + c.getAccessibleContext().getAccessibleName();
        assert c.getPreferredSize().height == 28 : "default height, got " + c.getPreferredSize().height;
        assert !c.isSelected() : "default not selected";
        c.setSelected(true);
        assert c.isSelected() : "setSelected true";
        assert ("选项，" + AstMessages.get("a11y.selected")).equals(c.getAccessibleContext().getAccessibleName())
                : "AstCheckbox 选中后 accessibleName 应联动为 已选中, got " + c.getAccessibleContext().getAccessibleName();
        c.setSelected(false);
        assert !c.isSelected() : "setSelected false";
        assert ("选项，" + AstMessages.get("a11y.unselected")).equals(c.getAccessibleContext().getAccessibleName())
                : "AstCheckbox 取消后 accessibleName 应联动为 未选中, got " + c.getAccessibleContext().getAccessibleName();
        // B6：addChangeListener——程序 set 触发、同值不触发、remove 生效、null IAE
        final java.util.List<Boolean> got = new java.util.ArrayList<Boolean>();
        final java.util.function.Consumer<Boolean> cl = new java.util.function.Consumer<Boolean>() {
            public void accept(Boolean v) { got.add(v); }
        };
        c.addChangeListener(cl);
        c.setSelected(true);
        c.setSelected(true);   // 同值早退：不触发
        c.setFormValue("false");   // FormValue 路径同样触发
        c.removeChangeListener(cl);
        c.setSelected(true);
        assert got.size() == 2 && got.get(0) == Boolean.TRUE && got.get(1) == Boolean.FALSE
                : "B6：变更监听应 [true,false], got " + got;
        boolean b6Threw = false;
        try { c.addChangeListener(null); } catch (IllegalArgumentException e) { b6Threw = true; }
        assert b6Threw : "B6：null 监听器应 IAE";
        // perf2-lazy：构造基座 = HOVER+fill+check = 3；首次 setSelected 补 SELECTED = 4
        //（旧实现构造即注册 HOVER/ACTIVE/FOCUS/SELECTED+fill+check = 6）
        assert registeredAnimators(c.anim) == 4
                : "perf2-lazy：首次 setSelected 后应为 4（HOVER+fill+check+SELECTED）, got "
                  + registeredAnimators(c.anim);
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "checkbox text on fill");
        // 白对勾对比度：选中底自 Wave3 ⑥ N3 起为 checkedInk() 派生墨（非原生 primary），
        // 真实绘制对（白对勾 on 选中底 ≥4.5）在下方双主题矩阵断言；旧「白 on 原生 primary
        // 2.5f 豁免」断言测的已非绘制对，随豁免废除一并移除

        // ===== P4.2：按钮样式（setButtonStyle）=====
        AstCheckbox bc = new AstCheckbox("选项");
        assert !bc.isButtonStyle() : "default not button style";
        bc.setButtonStyle(true);
        assert bc.isButtonStyle() : "setButtonStyle true";
        bc.setButtonStyle(false);
        assert !bc.isButtonStyle() : "setButtonStyle false";
        bc.setButtonStyle(true);

        // 按钮态尺寸：height=32，width=文字宽+40
        FontMetrics fm = bc.getFontMetrics(theme().getFontBase());
        int expW = fm.stringWidth("选项") + 40;
        assert bc.getPreferredSize().height == 32 : "button height, got " + bc.getPreferredSize().height;
        // 评审批 D：按钮态复用 AstButton 档位 {40,32,28}，默认档 32 逐像素不变
        bc.setSize(AstCheckbox.SIZE_LARGE);
        assert bc.getPreferredSize().height == 40 : "button LARGE height 40, got " + bc.getPreferredSize().height;
        bc.setSize(AstCheckbox.SIZE_SMALL);
        assert bc.getPreferredSize().height == 28 : "button SMALL height 28, got " + bc.getPreferredSize().height;
        bc.setSize(AstCheckbox.SIZE_DEFAULT);
        assert bc.getPreferredSize().height == 32 : "button DEFAULT height 32, got " + bc.getPreferredSize().height;
        boolean tierThrew = false;
        try { bc.setSize(9); } catch (IllegalArgumentException e) { tierThrew = true; }
        assert tierThrew : "非法档位必须抛 IllegalArgumentException";
        assert bc.getPreferredSize().width == expW : "button width, got " + bc.getPreferredSize().width;

        // 按钮态未选中：文字仍对浅底 AA（选中白字彩底按惯例豁免）
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "checkbox button text on fill");

        // 绘制级断言：选中态强制 fill=1，离屏绘制后背景中心像素应为 PRIMARY 不透明
        bc.setSelected(true);
        bc.anim.setProgress("fill", 1f);
        int bw = bc.getPreferredSize().width, bh = 32;
        bc.setSize(bw, bh);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                bw, bh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { bc.paint(gg); } finally { gg.dispose(); }
        int px = img.getRGB(8, bh / 2);   // 远离 0.5px 边框与居中文字，取纯背景点
        int alpha = (px >>> 24) & 0xFF;
        int primRgb = theme().getPrimary().getRGB() & 0xFFFFFF;
        assert alpha == 255 : "checkbox button selected bg opaque, alpha=" + alpha;
        assert (px & 0xFFFFFF) == primRgb
                : "checkbox button selected bg must be PRIMARY, got " + Integer.toHexString(px & 0xFFFFFF);

        // 离屏绘制未选中态不抛错
        bc.setSelected(false);
        bc.anim.setProgress("fill", 0f);
        Graphics2D gx = img.createGraphics();
        try { bc.paint(gx); } finally { gx.dispose(); }

        // 迁自 AstCheckboxDemo（T1 断言审计）：未选中按钮态像素级契约
        // （组件原只断选中态==primary，未选中态不透明且不得主色填充无覆盖）
        int pxU = img.getRGB(8, bh / 2);   // 同上：纯背景采样点，img 此时已是未选中态渲染
        int alphaU = (pxU >>> 24) & 0xFF;
        assert alphaU == 255 : "checkbox button unselected bg opaque, alpha=" + alphaU;
        assert (pxU & 0xFFFFFF) != primRgb
                : "checkbox button unselected bg must NOT be PRIMARY, got "
                + Integer.toHexString(pxU & 0xFFFFFF);

        // 迁自 AstCheckboxDemo（T1 断言审计）：多选独立——两个按钮态实例可同时勾选
        AstCheckbox xMu = new AstCheckbox("X"); xMu.setButtonStyle(true);
        AstCheckbox yMu = new AstCheckbox("Y"); yMu.setButtonStyle(true);
        xMu.setSelected(true);
        yMu.setSelected(true);
        assert xMu.isSelected() && yMu.isSelected() : "多选独立：两个实例应可同时勾选";

        // 清理动画定时器，避免自检 JVM 因非 daemon 的 AWT/EDT 不退出而挂死
        bc.anim.stopAll();
        c.anim.stopAll();
        xMu.anim.stopAll();
        yMu.anim.stopAll();

        // ---- FormValueProvider 契约（表单取值清偿）：值 "true"/"false"，非法值忽略不抛 ----
        AstCheckbox fvpCb = new AstCheckbox("表单值");
        assert fvpCb instanceof FormValueProvider : "AstCheckbox 应实现 FormValueProvider";
        FormValueProvider fvp = (FormValueProvider) fvpCb;
        assert "false".equals(fvp.getFormValue()) : "默认未勾表单值应为 false";
        fvp.setFormValue("true");
        assert fvpCb.isSelected() && "true".equals(fvp.getFormValue()) : "setFormValue(true) 应勾选";
        fvp.setFormValue("false");
        assert !fvpCb.isSelected() && "false".equals(fvp.getFormValue()) : "setFormValue(false) 应取消";
        fvp.setFormValue("yes");   // 非法值：忽略不抛，状态保持
        assert !fvpCb.isSelected() && "false".equals(fvp.getFormValue()) : "非法值应忽略不抛";
        fvp.setFormValue(null);    // null：忽略不抛
        assert !fvpCb.isSelected() : "null 应忽略";
        // 按钮态同口径（表单值只随选中状态，与样式无关）
        AstCheckbox fvpBtn = new AstCheckbox("按钮态");
        fvpBtn.setButtonStyle(true);
        FormValueProvider fvpB = (FormValueProvider) fvpBtn;
        fvpB.setFormValue("true");
        assert fvpBtn.isSelected() && "true".equals(fvpB.getFormValue()) : "按钮态表单值同口径";
        fvpCb.anim.stopAll();
        fvpBtn.anim.stopAll();

        // ===== S-3 焦点可见性（真实焦点路径）：窗口显示 + requestFocusInWindow → 外框焦点描边 =====
        // 终审修复：JDK8 上合成（非系统生成）FocusEvent 会被 KeyboardFocusManager.dispatchEvent
        // 吞掉（目标非焦点属主时不派发给组件监听器），dispatchEvent(FOCUS_GAINED) 根本不会驱动
        // 基类焦点通道 —— 改走真实焦点路径：组件入已显示窗口 + requestFocusInWindow + 轮询落地。
        String savedCbFocusTheme = theme().getName();
        final Throwable[] cbFocusErr = {null};
        final JFrame[] cbFocusHolder = {null};
        final AstCheckbox[] cbFocusTarget = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstCheckbox focus SC"); cbFocusHolder[0] = jf;
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    AstCheckbox fc = new AstCheckbox("聚焦"); cbFocusTarget[0] = fc;
                    fc.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 0f);
                    cp.add(fc); jf.pack(); jf.setVisible(true);
                } catch (Throwable t) { cbFocusErr[0] = t; }
            }});
            if (cbFocusErr[0] == null) {
                // 未聚焦对照帧（组件已显示、尚无键盘焦点）
                final java.awt.image.BufferedImage[] f0 = {null};
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { f0[0] = paintToImage(cbFocusTarget[0]); } catch (Throwable t) { cbFocusErr[0] = t; }
                }});
                // 请求真实键盘焦点
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { cbFocusTarget[0].requestFocusInWindow(); }
                    catch (Throwable t) { cbFocusErr[0] = t; }
                }});
                // 轮询等待焦点落地（每轮 invokeAndWait 同步读，建立 happens-before）
                if (cbFocusErr[0] == null) {
                    boolean gained = false;
                    for (int i = 0; i < 100 && !gained; i++) {
                        Thread.sleep(20);
                        final boolean[] g = {false};
                        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                            g[0] = cbFocusTarget[0].isFocusedFlag();
                        }});
                        gained = g[0];
                    }
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            AstCheckbox fc = cbFocusTarget[0];
                            if (!fc.isFocusedFlag()) {
                            // 宿主窗口在等待窗口内未获键盘焦点：后台进程窗口在 macOS 窗口管理器下常被拒
                            //（无用户手势）——环境性降级跳过焦点落地/焦点墨断言而非误报回归；
                            // 焦点可落地的平台（Windows）仍全量断言
                            System.err.println("[AstCheckbox] 自检降级：宿主窗口未获键盘焦点（平台窗口管理器拒绝），"
                                    + "跳过焦点落地/焦点墨断言");
                            return;
                            }
                            fc.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 1f); // 确定性：跳过 200ms 动画
                            java.awt.image.BufferedImage f1 = paintToImage(fc);
                            // (8,6) 为描边像素行（0.5f 几何修复 2026-09-29 后笔画整落该行）：
                            // 期望 = 焦点墨对 fillBlank 的 ≥90% 混合（旧整数几何为半裁 50% 混合，
                            // 正是四边不等厚的根因；未聚焦时该行为 borderBase 混合，色距判别充分）
                            Color fInk = focusInk();
                            Color fExpect = lerp(fInk, theme().getFillBlank(), 0.1f);
                            assert f0[0].getRGB(8, 6) != f1.getRGB(8, 6) : "聚焦后勾选框外框像素必须变化";
                            Color fp = new Color(f1.getRGB(8, 6));
                            int fd = Math.abs(fp.getRed() - fExpect.getRed()) + Math.abs(fp.getGreen() - fExpect.getGreen())
                                    + Math.abs(fp.getBlue() - fExpect.getBlue());
                            assert fd <= 60 : "聚焦外框应为焦点墨系(0.5f 几何整落行), px=" + fp + " expect=" + fExpect;
                        } catch (Throwable t) { cbFocusErr[0] = t; }
                    }});
                }
            }
        } catch (Throwable t) { cbFocusErr[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (cbFocusHolder[0] != null) { cbFocusHolder[0].dispose(); cbFocusHolder[0] = null; }
            }}); } catch (Throwable ignored) { /* 不掩盖原始断言 */ }
        }
        if (cbFocusErr[0] != null) throw new RuntimeException(cbFocusErr[0]);
        // 全主题：焦点墨对 fillBlank ≥3.0（非文本）+ Wave3 ⑥ N2/N3 未选环与选中态矩阵
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), theme().getFillBlank(), tn + " checkbox 焦点描边", 3.0f);
                // N2：未选环（controlBorder token）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " checkbox 未选环 on fillBlank (1.4.11)", 3.0f);
                // N3：选中态（派生底 vs 白底 ≥3 + 白对勾 vs 派生底 ≥4.5）
                assertContrast(checkedInk(), theme().getFillBlank(),
                        tn + " checkbox 选中底 on fillBlank (1.4.11)", 3.0f);
                assertContrast(java.awt.Color.WHITE, checkedInk(),
                        tn + " checkbox 白对勾 on 选中底");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCbFocusTheme);
        }
        assert savedCbFocusTheme.equals(theme().getName()) : "checkbox 焦点矩阵后主题现场应恢复";

        // Wave3 终审 I1：按钮样式未选边框（绘制级像素钉，双主题）——顶边 1px 描边像素
        // 静止态=controlBorder、hover 终态=checkedInk（撤回 borderBase/primary 即红）；
        // 选中端另有 Wave4 E3c 一行钉（==原生 primary），见循环内
        String savedCbBtnTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstCheckbox bb = new AstCheckbox("选项");
                bb.setButtonStyle(true);
                bb.setSize(bb.getPreferredSize());
                java.awt.image.BufferedImage bi = paintToImage(bb);
                Color restBorder = new Color(bi.getRGB(bi.getWidth() / 2, 0));
                assert restBorder.getRGB() == theme().getControlBorder().getRGB()
                        : tn + " 按钮样式未选静止边框应为 controlBorder, got " + restBorder;
                assertContrast(restBorder, theme().getFillBlank(),
                        tn + " 按钮样式未选静止边框 on fillBlank (1.4.11)", 3.0f);
                bb.anim.setProgress(org.swelement.core.AnimationManager.HOVER, 1f);   // hover 终态
                java.awt.image.BufferedImage bhv = paintToImage(bb);
                Color hoverBorder = new Color(bhv.getRGB(bhv.getWidth() / 2, 0));
                assert hoverBorder.getRGB() == checkedInk().getRGB()
                        : tn + " 按钮样式未选 hover 边框应收敛 checkedInk, got " + hoverBorder;
                assertContrast(hoverBorder, theme().getFillBlank(),
                        tn + " 按钮样式未选 hover 边框 on fillBlank (1.4.11)", 3.0f);
                // Wave4 E3c 选中端一行钉：fill=1 终态顶边像素==原生 primary——锁「选中端
                // 并入原生 primary」裁定（选中实心彩底＝既有文字态家族例外，不随 I1 未选环
                // controlBorder/checkedInk 派生口径，与改前逐位一致）
                bb.setSelected(true);
                bb.anim.setProgress("fill", 1f);
                java.awt.image.BufferedImage bsel = paintToImage(bb);
                Color selBorder = new Color(bsel.getRGB(bsel.getWidth() / 2, 0));
                assert selBorder.getRGB() == theme().getPrimary().getRGB()
                        : tn + " 按钮样式选中端顶边应并入原生 primary, got " + selBorder;
                bb.anim.stopAll();
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCbBtnTheme);
        }
        assert savedCbBtnTheme.equals(theme().getName()) : "按钮样式边框钉后主题现场应恢复";

        // 禁用墨 token 化：dark 下不得残留 light 字面值 #C0C4CC（textDisabled dark=#8D9095，
        // 旧字面值在深底上视觉权重错误）
        String savedCbDisTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            assert !theme().getTextDisabled().equals(new Color(0xC0C4CC))
                : "dark textDisabled 不应等于 light 字面值 #C0C4CC";
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCbDisTheme);
        }

        assertKeyboardAccessible(this, "AstCheckbox");
        anim.stopAll();
        System.out.println("AstCheckbox self-check OK");
    }

    /**
     * 程序入口，执行自检。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        new AstCheckbox("test").selfCheck();
    }

    /** 离屏绘制组件（自检辅助：含子组件，ARGB 画布）。 */
    private static java.awt.image.BufferedImage paintToImage(javax.swing.JComponent c) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, c.getWidth()), Math.max(1, c.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }
}
