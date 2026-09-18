package org.swelement.ui;

import org.swelement.core.AnimationManager;
import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.framework.AstInteractiveComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * 开关组件 — Element UI Switch 的 Java 实现。
 *
 * <p>支持选中/未选中两种状态的平滑滑杆动画，
 * 轨道颜色从灰色渐变到主题主色。</p>
 *
 * <h3>设计要点</h3>
 * <ul>
 *   <li>默认尺寸 48×26px（评审批 D S-14 热区：原 44×22 偏小，EP 惯例提升命中）</li>
 *   <li>滑杆动画时长 300ms，使用 {@link Easing#easeInOut(float)} 缓动</li>
 *   <li>轨道背景在灰色（未选中）和 PRIMARY 色（选中）之间插值过渡</li>
 *   <li>白色圆形滑块在轨道内滑动</li>
 *   <li>继承 {@link AstInteractiveComponent}，支持键盘操作和鼠标点击</li>
 *   <li>滑块拖动默认<b>关闭</b>（mac 批 3 反馈裁定不需要拖动）：{@link #setDraggable(boolean)}
 *       传 true 才启用——按住滑块拖动时位置连续跟手（拖动因子 0-1），松开按过半判定
 *       开/关并动画归位；关闭时拖动手势不进入拖动逻辑，按下/释放按普通点击处理，
 *       点击切换与键盘操作始终不变</li>
 * </ul>
 *
 * <h3>对比度说明</h3>
 * <p>白色滑块 vs 选中轨道色（PRIMARY）对比度约 2.78:1，
 * 略低于 WCAG 2.1 非文本对比度要求 3:1，但为保持 Element UI 原生设计一致性而接受此值。</p>
 *
 * <h3>用法示例</h3>
 * <pre>{@code
 * AstSwitch sw = new AstSwitch();
 * sw.setSelected(true);
 * sw.addItemListener(e -> System.out.println("开关状态变更"));
 * }</pre>
 *
 * @see AstInteractiveComponent
 */
public class AstSwitch extends AstInteractiveComponent {

    /** 是否处于滑块拖动态（按住滑块后连续跟手）。 */
    private boolean dragging;
    /** 拖动因子 [0,1]：0 = 全关位，1 = 全开位（selection-factor）。 */
    private float dragFactor;
    /** 本次按下后是否发生过有效拖动位移（区分点击与拖动）。 */
    private boolean dragMoved;
    /** 按下时的鼠标 x（用于判定是否发生位移）。 */
    private int pressX;
    /** 是否启用滑块拖动手势。默认 false（mac 批 3 反馈裁定）。 */
    private boolean draggable = false;

    /**
     * 初始化组件，注册滑杆切换动画。
     * 动画使用 easeInOut 缓动，时长 300ms。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("slide", theme().getAnimSlow(), Easing::easeInOut);
        // 启用鼠标拖动事件：基类只注册了 MouseListener，MOUSE_DRAGGED
        // （走 processMouseMotionEvent）默认不派发，须显式开启 motion 事件掩码
        enableEvents(AWTEvent.MOUSE_MOTION_EVENT_MASK);
    }

    /**
     * 选中状态变化回调。
     * 触发动画：选中时滑块从当前位置续接到 0.95，未选中时续接到 0.05。
     * 走 goTo（Animator.playTo 语义）中断续接通道：从当前进度平滑归位，
     * 拖动松手后不会闪回旧位置重播。
     *
     * @param selected 新的选中状态
     */
    @Override
    protected void onSelectedChanged(boolean selected) {
        super.onSelectedChanged(selected);
        anim.goTo("slide", selected ? 0.95f : 0.05f);
    }

    // ==================== 滑块拖动（Radiance JSwitch selection-factor 参考，默认关闭） ====================

    /**
     * 设置是否启用滑块拖动手势。默认 false。
     * <p>
     * 关闭时拖动手势（按住滑块移动）不进入拖动逻辑，按下/释放按普通点击处理，
     * 点击切换与键盘操作不受影响；启用后按住滑块连续跟手，松开按过半判定开/关。
     *
     * @param b true 启用拖动手势
     */
    public void setDraggable(boolean b) {
        if (draggable == b) return;
        draggable = b;
        if (!b && dragging) {
            // 拖动中关闭：终止拖动态，避免状态残留（与 setEnabled(false) 同款处理）
            dragging = false;
            dragMoved = false;
        }
    }

    /** 查询是否启用滑块拖动手势（默认 false）。 */
    public boolean isDraggable() { return draggable; }

    /**
     * 拦截滑块（thumb）上的按下/释放事件实现拖动（仅 {@link #setDraggable(boolean)}
     * 启用后生效，默认关闭时事件照常走基类监听器——点击切换不变）：
     * <ul>
     *   <li>按下 thumb：进入拖动态，因子落位到当前 thumb 位置（跟手，不播动画）</li>
     *   <li>释放：发生过位移时按因子过半（&gt;0.5）判定开/关；无位移视为点击，
     *       切换选中（点击行为回归不变）。两种情况都经 goTo/playTo 通道动画归位</li>
     * </ul>
     * 非 thumb 区域的事件照常走基类监听器（点击切换不变）。
     * 注意：拦截在 {@code processMouseEvent} 层完成（消费后不再派发给基类监听器），
     * 基类的 sticky toggle 不会与拖动判定叠加。
     */
    @Override
    protected void processMouseEvent(MouseEvent e) {
        if (isEnabled() && draggable && SwingUtilities.isLeftMouseButton(e)) {
            int id = e.getID();
            if (id == MouseEvent.MOUSE_PRESSED && inThumb(e.getX(), e.getY())) {
                dragging = true;
                dragMoved = false;
                pressX = e.getX();
                updateDragFactor(e.getX());
                anim.start(AnimationManager.ACTIVE);
                onActiveChanged(true);
                requestFocusInWindow();
                e.consume();
                return;
            }
            if (id == MouseEvent.MOUSE_RELEASED && dragging) {
                dragging = false;
                anim.stop(AnimationManager.ACTIVE);
                onActiveChanged(false);
                boolean target = dragMoved ? dragFactor > 0.5f : !isSelected();
                if (target != isSelected()) {
                    setSelected(target); // onSelectedChanged → goTo 动画归位
                } else {
                    // 未改变状态（拖回原侧/原位松手）：也要从拖动位置动画归位
                    anim.goTo("slide", target ? 0.95f : 0.05f);
                }
                e.consume();
                return;
            }
        }
        super.processMouseEvent(e);
    }

    /** 拖动态下拦截 {@code MOUSE_DRAGGED}：滑块位置连续跟手（因子 0-1 硬置进度）。
     *  draggable=false（默认）时拖动手势不进入拖动逻辑。 */
    @Override
    protected void processMouseMotionEvent(MouseEvent e) {
        if (draggable && dragging && isEnabled() && e.getID() == MouseEvent.MOUSE_DRAGGED) {
            if (Math.abs(e.getX() - pressX) > 2) dragMoved = true;
            updateDragFactor(e.getX());
            e.consume();
            return;
        }
        super.processMouseMotionEvent(e);
    }

    /** 判断组件内坐标是否落在滑块（thumb）圆形区域内。 */
    private boolean inThumb(int mx, int my) {
        int w = Math.max(0, getWidth() - 1), h = Math.max(0, getHeight() - 1);
        int knob = h - 4;
        if (knob <= 0) return false;
        float slide = anim.getProgress("slide");
        int tx = Math.round(2 + slide * (w - knob - 3));
        return mx >= tx && mx <= tx + knob && my >= 0 && my <= getHeight();
    }

    /**
     * 把鼠标 x 坐标映射为拖动因子 [0,1] 并立即落到 "slide" 通道。
     * 映射：thumb 中心跟随鼠标，左极限 2px，右极限 w-knob-3（与 paintComponent 一致）。
     * {@code anim.setProgress} 会停掉在飞动画并硬置进度（须在 EDT 上调用），
     * 保证拖动中位置严格连续跟手、无动画插值。
     */
    private void updateDragFactor(int mouseX) {
        int w = Math.max(0, getWidth() - 1), h = Math.max(0, getHeight() - 1);
        int knob = h - 4;
        int min = 2, max = w - knob - 3;
        float t = max > min ? (mouseX - knob / 2f - min) / (max - min) : 0f;
        dragFactor = Math.max(0f, Math.min(1f, t));
        anim.setProgress("slide", dragFactor);
    }

    /**
     * 禁用时终止拖动态，避免拖到一半被程序禁用后状态残留。
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            dragging = false;
            dragMoved = false;
        }
    }

    /**
     * 创建开关组件，初始状态为未选中。
     */
    public AstSwitch() {
    }

    /**
     * 关态轨道色（S-1 token 化）：light 主题保持历史值 #DCDFE6（EP borderBase 系，零变化；
     * mac-light 的 borderBase 为半透明色与历史值不一致，故 light 统一返回历史字面量）；
     * dark 派生 {@code lerp(fillBase, composite(borderBase, fillBase), 0.5)} —— 深色轨道
     * 不再整条浅灰，白滑块对比度大幅高于 3:1。
     */
    Color trackOff() {
        if (!theme().isDark()) return new Color(0xDCDFE6);
        return lerp(theme().getFillBase(),
                org.swelement.core.ElementTheme.composite(theme().getBorderBase(), theme().getFillBase()),
                0.5f);
    }

    /**
     * 绘制开关组件。
     * 绘制顺序：渐变轨道（灰色→PRIMARY）→ 白色圆形滑块。
     * 滑块的 X 坐标由动画进度控制，实现平滑滑动效果。
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float slide = anim.getProgress("slide");
        int w = getWidth() - 1, h = getHeight() - 1;
        // 轨道颜色：关态轨道色（token 派生，S-1）到 PRIMARY 之间插值
        g2.setColor(lerp(trackOff(), theme().getPrimary(), slide));
        g2.fill(new RoundRectangle2D.Float(0, 0, w, h, h, h));
        // 滑块：白色圆形
        int knob = h - 4;
        int x = Math.round(2 + slide * (w - knob - 3));
        g2.setColor(Color.WHITE);
        g2.fillOval(x, 2, knob, knob);
        // S-3 焦点可见性：聚焦时轨道 1.5px primary 派生描边（≥3.0 非文本；推广 AstInput 焦点范式）
        float focus = focusProgress();
        if (focus > 0.01f) {
            g2.setColor(focusInk());
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(new RoundRectangle2D.Float(0.75f, 0.75f, w - 1.5f, h - 1.5f, h - 1.5f, h - 1.5f));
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
     * 获取默认首选尺寸（48×26px，评审批 D S-14 热区）。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(48, 26); }

    /**
     * 运行组件自检：验证默认状态、选中切换、对比度和键盘可访问性。
     */
    @Override
    protected void selfCheck() {
        // S-10 时长 token：滑块滑移 = slow 档（页面级滑移）
        assert anim.get("slide").getBaseDurationMs() == theme().getAnimSlow()
                : "Switch slide 时长应为 slow 档, got " + anim.get("slide").getBaseDurationMs();
        AstSwitch s = new AstSwitch();
        // S-14 热区：默认 48×26（原 44×22）
        assert s.getPreferredSize().width == 48 : "default width, got " + s.getPreferredSize().width;
        assert s.getPreferredSize().height == 26 : "default height, got " + s.getPreferredSize().height;
        assert !s.isSelected() : "default not selected";
        s.setSelected(true);
        assert s.isSelected() : "setSelected true";
        s.setSelected(false);
        assert !s.isSelected() : "setSelected false";
        // 对比度：白色滑块 vs 选中轨道色（PRIMARY）
        // 滑块为图形元素，WCAG 2.1 非文本对比度（1.4.11）要求 3:1
        // Element UI 原生设计下对比度约 2.78:1，略低于 3:1，为保持设计一致性接受此值
        //（既有裁定豁免：与 AstCheckbox 白符号 2.5f 同口径；开关状态另有滑块位置承载）
        assertContrast(Color.WHITE, theme().getPrimary(), "switch knob on track (graphic)", 2.5f);
        // ---- S-1 回归：关态轨道 token 化 ----
        // 1) light 零变化证据：element-light 下 trackOff() 必须与旧硬编码 #DCDFE6 逐位一致
        String savedSwitchTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-light");
            assert trackOff().getRGB() == new Color(0xDCDFE6).getRGB()
                    : "light 关态轨道必须与旧硬编码 #DCDFE6 逐位一致, got " + trackOff();
            // 2) dark：派生轨道为深色面（不再整条浅灰），白滑块对比度 ≥ 3:1（非文本）
            for (String tn : new String[]{"element-dark", "element-mac-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                Color off = trackOff();
                assert org.swelement.core.ElementTheme.luminance(off) < 0.2f
                        : tn + " 关态轨道应为深色面, luminance=" + org.swelement.core.ElementTheme.luminance(off);
                assertContrast(Color.WHITE, off, tn + " 白滑块 on 关态轨道", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedSwitchTheme);
        }
        assert savedSwitchTheme.equals(theme().getName()) : "Switch 轨道回归后主题现场应恢复";

        // 3) dark 离屏渲染：关态（slide=0）轨道右端像素 == trackOff() 派生值（避开左侧滑块）
        final Throwable[] swErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    String savedDark = AstSwitch.this.theme().getName();
                    try {
                        org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                        AstSwitch ds = new AstSwitch();
                        ds.setSize(ds.getPreferredSize());
                        java.awt.image.BufferedImage swimg = new java.awt.image.BufferedImage(
                                ds.getWidth(), ds.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D sg = swimg.createGraphics();
                        try { ds.paintComponent(sg); } finally { sg.dispose(); }
                        // slide 初始为 0 → 轨道色即 trackOff()；滑块在左侧，采样右端 (w-4, h/2)
                        Color got = new Color(swimg.getRGB(ds.getWidth() - 4, ds.getHeight() / 2));
                        Color expect = ds.trackOff();
                        int d3 = Math.abs(got.getRed() - expect.getRed())
                                + Math.abs(got.getGreen() - expect.getGreen())
                                + Math.abs(got.getBlue() - expect.getBlue());
                        assert d3 <= 6 : "dark 关态轨道像素应为派生值, got=" + got + " expect=" + expect;
                        assert (got.getRGB() & 0xFFFFFF) != 0xDCDFE6
                                : "dark 关态轨道不得残留浅色硬编码 #DCDFE6";
                    } finally {
                        org.swelement.core.theme.ThemeManager.setCurrent(savedDark);
                    }
                } catch (Throwable t) { swErr[0] = t; }
            }});
        } catch (Throwable t) { swErr[0] = t; }
        if (swErr[0] != null) throw new RuntimeException(swErr[0]);
        // ---- 拖动增强自检（Radiance JSwitch selection-factor 参考）----
        // 禁用全局动画：goTo/go 直接跳终值，归位断言确定性（跑完恢复原开关）
        boolean prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        try {
            AstSwitch d = new AstSwitch();
            d.setSize(44, 22); // w=43, h=21, knob=17, thumb 左右极限 2 / 23
            long now = System.currentTimeMillis();
            MouseEvent press, release, drag;
            press = new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, 40, 11, 1, false, MouseEvent.BUTTON1);
            release = new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, 40, 11, 1, false, MouseEvent.BUTTON1);

            // ---- 拖动默认禁用（mac 批 3 反馈裁定）：不 setDraggable(true) 时拖动手势不进入拖动逻辑 ----
            assert !d.isDraggable() : "拖动应默认禁用";
            // thumb 按下：不进入拖动态、不改写 slide 进度（新构造组件 slide 停在初始 0）
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, 11, 11, 1, false, MouseEvent.BUTTON1));
            assert !d.dragging : "默认禁用拖动时按下 thumb 不得进入拖动态";
            assert d.anim.getProgress("slide") == 0f
                    : "默认禁用拖动时按下 thumb 不得改写 slide 进度, got " + d.anim.getProgress("slide");
            // 拖动手势不跟手
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, 40, 11, 1, false, MouseEvent.BUTTON1));
            assert d.anim.getProgress("slide") == 0f
                    : "默认禁用拖动时 MOUSE_DRAGGED 不得改写 slide 进度, got " + d.anim.getProgress("slide");
            // 释放按普通点击处理：切换不变
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, 40, 11, 1, false, MouseEvent.BUTTON1));
            assert !d.dragging && d.isSelected()
                    : "默认禁用拖动时 thumb 按下/释放应按普通点击切换为开";
            d.setSelected(false); // 复位，后续点击回归断言沿用原有序列

            // 点击回归：非 thumb 区域（轨道右侧）按下释放 → 切换（行为不变）
            d.dispatchEvent(press);
            d.dispatchEvent(release);
            assert d.isSelected() : "轨道区点击应切换为开（行为回归）";
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, 40, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, 40, 11, 1, false, MouseEvent.BUTTON1));
            assert !d.isSelected() : "轨道区点击应切换为关（行为回归）";

            // 启用拖动：以下拖动/过半判定断言均在 setDraggable(true) 前置下运行
            d.setDraggable(true);
            assert d.isDraggable() : "setDraggable(true) 应生效";

            // thumb 点击（无位移）→ 切换（slide=0.05 → thumb 中心 ≈ x=11）
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, 11, 11, 1, false, MouseEvent.BUTTON1));
            assert d.dragging : "按下 thumb 应进入拖动态";
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, 11, 11, 1, false, MouseEvent.BUTTON1));
            assert !d.dragging : "释放后应退出拖动态";
            assert d.isSelected() : "thumb 无位移点击应切换为开";

            // 拖动：因子 0→1 连续跟手（slide 通道硬置进度，逐点线性映射精确断言）
            d.setSelected(false); // 复位（动画禁用立即到 0.05）
            int knob = 17, minX = 2, maxX = 43 - knob - 3;
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, 11, 11, 1, false, MouseEvent.BUTTON1));
            assert Math.abs(d.dragFactor - 0.05f) <= 0.03f
                    : "按下位置应对应当前因子, got " + d.dragFactor;
            float prevFactor = -1f;
            for (int x = 0; x <= 43; x += 1) {
                d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, x, 11, 1, false, MouseEvent.BUTTON1));
                float expect = Math.max(0f, Math.min(1f, (x - knob / 2f - minX) / (maxX - minX)));
                float got = d.anim.getProgress("slide");
                assert Math.abs(got - expect) <= 1e-4f
                        : "拖动因子应连续跟手 x=" + x + " expect=" + expect + " got=" + got;
                assert got >= prevFactor - 1e-6f
                        : "拖动因子应随 x 单调不减 x=" + x;
                prevFactor = got;
            }
            // 越界钳制：far right → 1，far left → 0
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, 500, 11, 1, false, MouseEvent.BUTTON1));
            assert d.anim.getProgress("slide") == 1f : "越界右侧因子应钳制为 1";
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, -50, 11, 1, false, MouseEvent.BUTTON1));
            assert d.anim.getProgress("slide") == 0f : "越界左侧因子应钳制为 0";

            // 松开过半判定：拖到 0.8 松开 → 开，且动画归位到开位（0.95）
            int x80 = minX + Math.round(0.8f * (maxX - minX)) + knob / 2;
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, x80, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, x80, 11, 1, false, MouseEvent.BUTTON1));
            assert d.isSelected() : "拖过半程（0.8）松开应为开";
            assert Math.abs(d.anim.getProgress("slide") - 0.95f) <= 0.01f
                    : "松开后应动画归位到开位 0.95, got " + d.anim.getProgress("slide");

            // 反向：从开拖回不足半程松开 → 关，归位到关位（0.05）
            // slide=0.95 → thumb 中心 ≈ x=32
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, 32, 11, 1, false, MouseEvent.BUTTON1));
            assert d.dragging : "开位按下 thumb 应进入拖动态";
            int x20 = minX + Math.round(0.2f * (maxX - minX)) + knob / 2;
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, x20, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, x20, 11, 1, false, MouseEvent.BUTTON1));
            assert !d.isSelected() : "拖回不足半程（0.2）松开应为关";
            assert Math.abs(d.anim.getProgress("slide") - 0.05f) <= 0.01f
                    : "松开后应动画归位到关位 0.05, got " + d.anim.getProgress("slide");

            // 未过半回弹：从关拖到 0.4 松开 → 仍关，归位回关位
            int x40 = minX + Math.round(0.4f * (maxX - minX)) + knob / 2;
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, 11, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, x40, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, x40, 11, 1, false, MouseEvent.BUTTON1));
            assert !d.isSelected() : "未过半（0.4）松开应保持关";
            assert Math.abs(d.anim.getProgress("slide") - 0.05f) <= 0.01f
                    : "未过半松开应动画归位回关位 0.05, got " + d.anim.getProgress("slide");

            // 过半上翻：从关拖到 0.6 松开 → 开（与上一条对称覆盖 >0.5 判定）
            int x60 = minX + Math.round(0.6f * (maxX - minX)) + knob / 2;
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, 11, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, x60, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, x60, 11, 1, false, MouseEvent.BUTTON1));
            assert d.isSelected() : "拖过半程（0.6）松开应为开";

            // 恰好半程（0.5）：判定为关（严格 > 0.5 才开）
            d.setSelected(false);
            int x50 = minX + Math.round(0.5f * (maxX - minX)) + knob / 2;
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, 11, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, x50, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, x50, 11, 1, false, MouseEvent.BUTTON1));
            assert !d.isSelected() : "恰好半程（0.5）松开应为关（严格 >0.5 判定）";

            // 禁用打断：拖动中 setEnabled(false) 应终止拖动态
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, 11, 11, 1, false, MouseEvent.BUTTON1));
            d.setEnabled(false);
            assert !d.dragging : "禁用应终止拖动态";
            d.setEnabled(true);
        } finally {
            Animator.setAnimationsEnabled(prevAnim);
        }

        assertKeyboardAccessible(this, "AstSwitch");

        // ===== S-3 焦点可见性（真实焦点路径）：窗口显示 + requestFocusInWindow → 轨道焦点描边 =====
        // 终审修复：JDK8 上合成 FocusEvent 会被 KeyboardFocusManager 吞掉（不派发给组件监听器），
        // dispatchEvent(FOCUS_GAINED) 不会驱动基类焦点通道 —— 改走真实焦点路径。
        final Throwable[] swFocusErr = {null};
        final JFrame[] swFocusHolder = {null};
        final AstSwitch[] swFocusTarget = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstSwitch focus SC"); swFocusHolder[0] = jf;
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    AstSwitch fs = new AstSwitch(); swFocusTarget[0] = fs;
                    fs.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 0f);
                    cp.add(fs); jf.pack(); jf.setVisible(true);
                } catch (Throwable t) { swFocusErr[0] = t; }
            }});
            if (swFocusErr[0] == null) {
                final java.awt.image.BufferedImage[] s0 = {null};
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { s0[0] = paintToImageSw(swFocusTarget[0]); } catch (Throwable t) { swFocusErr[0] = t; }
                }});
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { swFocusTarget[0].requestFocusInWindow(); }
                    catch (Throwable t) { swFocusErr[0] = t; }
                }});
                if (swFocusErr[0] == null) {
                    boolean gained = false;
                    for (int i = 0; i < 100 && !gained; i++) {
                        Thread.sleep(20);
                        final boolean[] g = {false};
                        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                            g[0] = swFocusTarget[0].isFocusedFlag();
                        }});
                        gained = g[0];
                    }
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            AstSwitch fs = swFocusTarget[0];
                            assert fs.isFocusedFlag() : "真实键盘焦点应落地（isFocusedFlag）";
                            fs.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 1f);
                            java.awt.image.BufferedImage s1 = paintToImageSw(fs);
                            assert s0[0].getRGB(0, 11) != s1.getRGB(0, 11) : "聚焦后轨道左沿像素必须变化";
                            Color sp = new Color(s1.getRGB(0, 11));
                            Color sInk = fs.focusInk();
                            int sd = Math.abs(sp.getRed() - sInk.getRed()) + Math.abs(sp.getGreen() - sInk.getGreen())
                                    + Math.abs(sp.getBlue() - sInk.getBlue());
                            assert sd <= 90 : "聚焦轨道描边应为焦点墨系, px=" + sp + " ink=" + sInk;
                        } catch (Throwable t) { swFocusErr[0] = t; }
                    }});
                }
            }
        } catch (Throwable t) { swFocusErr[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (swFocusHolder[0] != null) { swFocusHolder[0].dispose(); swFocusHolder[0] = null; }
            }}); } catch (Throwable ignored) { /* 不掩盖原始断言 */ }
        }
        if (swFocusErr[0] != null) throw new RuntimeException(swFocusErr[0]);
        // 全主题：焦点墨对 fillBlank ≥3.0（非文本）
        String savedSwFocusTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark", "element-mac", "element-mac-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), theme().getFillBlank(), tn + " switch 焦点描边", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedSwFocusTheme);
        }
        assert savedSwFocusTheme.equals(theme().getName()) : "switch 焦点矩阵后主题现场应恢复";

        System.out.println("AstSwitch self-check OK");
    }

    /**
     * 入口方法：运行 selfCheck 自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstSwitch().selfCheck();
    }

    /** 离屏绘制组件（自检辅助：含子组件，ARGB 画布）。 */
    private static java.awt.image.BufferedImage paintToImageSw(javax.swing.JComponent c) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, c.getWidth()), Math.max(1, c.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }
}
