package org.swelement.ui;

import org.swelement.core.AnimationManager;
import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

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
 *   <li>禁用态（S-1 终审悬空项）：轨道/滑块整体向 disabledInk（fadeUntilContrast 派生，
 *       评审批 D 库内 disabled 口径）淡出，不消费 hover/focus 通道；启用/禁用立即重绘</li>
 *   <li>hover 反馈（S-1 终审悬空项）：1px 轨道描边（primary 派生 ≥3.0，同批 A 焦点描边
 *       语言；1.5px 焦点描边画在其上，同现时焦点不被遮盖）</li>
 *   <li>继承 {@link AstInteractiveComponent}，支持键盘操作和鼠标点击</li>
 *   <li>翻转前拦截（W13-T3）：{@code #setBeforeChange(Predicate)} 五路翻转入口中
 *       点击/拖拽落定/键盘空格三路受拦截（拒绝则该次翻转不发生、回调不触发），
 *       程序式 setSelected/setFormValue 不约束；veto 是单次否决，与
 *       {@code #setEnabled(boolean)} 持续禁用语义相互独立</li>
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
 * sw.addItemListener(e -> System.out.println("开关状态变更"));          // AWT 口径
 * sw.addChangeListener(v -> System.out.println("开关=" + v));           // B6：Consumer 口径（弱引用，匿名 lambda 请保持外部引用）
 * }</pre>
 *
 * @see AstInteractiveComponent
 * @see FormValueProvider
 */
public class AstSwitch extends AstInteractiveComponent implements FormValueProvider {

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

    /** W13-T3：翻转前拦截谓词（null = 无拦截）。仅约束交互翻转三路（见 setBeforeChange javadoc）。 */
    private java.util.function.Predicate<Boolean> beforeChange;
    /** W13-T3：交互翻转窗口标志——点击释放/拖拽落定/键盘 doClick 三路窗口内置 true，
     *  程序式 setSelected/setFormValue 不进窗口（不受约束的关键）。 */
    private boolean interactionToggle;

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
        updateAccessibleName();   // M3-14：开/关切换联动 AccessibleName
        anim.goTo("slide", selected ? 0.95f : 0.05f);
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
     * 既有 AWT 口径 {@code addItemListener(ItemListener)}（继承自基类，类头示例即它）保留，
     * 两口径同源触发择一使用。</p>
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

    // ==================== 翻转前拦截（W13-T3 beforeChange，Element UI before-change 口径） ====================

    /**
     * 设置翻转前拦截谓词（W13-T3）。
     * <p><b>五路翻转入口，前三路拦截、后两路不约束</b>（javadoc 写死）：</p>
     * <ul>
     *   <li><b>鼠标点击</b>（按下/释放走基类 performAction）——拦截</li>
     *   <li><b>拖拽落定</b>（{@link #setDraggable(boolean)} 启用下松开按过半判定）——拦截，
     *       被拒时滑块动画弹回原侧，状态与回调均不变</li>
     *   <li><b>键盘空格 / Enter</b>（键绑定动作 → {@link #doClick()}）——拦截</li>
     *   <li>程序式 {@link #setSelected(boolean)}——<b>不约束</b>（照常翻转）</li>
     *   <li>程序式 {@link #setFormValue(String)}——<b>不约束</b>（照常翻转）</li>
     * </ul>
     * <p>谓词入参为<b>拟翻转到的目标状态</b>（true=开 / false=关）；返回 true 放行本次翻转，
     * 返回 false 拦截——该次翻转不发生（状态、ItemListener / {@code addChangeListener} 回调
     * 均不变）。拟翻转目标与当前状态相同时本就不翻转、不询问谓词。</p>
     * <p><b>veto ≠ 禁用</b>（与 {@link #setEnabled(boolean)} 区分，写死）：拦截是<b>单次</b>
     * 否决当次翻转，不改变组件 enabled 状态——veto 后下一次放行的翻转照常发生；
     * 禁用是持续态（一切交互翻转均不发生），但两者对程序式设置均无约束。
     * {@link #doClick()} 为键盘激活/用户点击的程序等价入口，归入交互翻转面（受拦截）。</p>
     *
     * @param guard 拦截谓词，null = 清除拦截（无拦截，既有行为）
     */
    public void setBeforeChange(java.util.function.Predicate<Boolean> guard) {
        this.beforeChange = guard;
    }

    /** 查询当前翻转前拦截谓词（W13-T3 伴随读口；null = 无拦截）。 */
    public java.util.function.Predicate<Boolean> getBeforeChange() { return beforeChange; }

    /**
     * 翻转统一拦截点（W13-T3）：仅当处于交互翻转窗口（点击释放 / 拖拽落定 / 键盘 doClick
     * 三路内置，见 {@link #interactionToggle}）且 beforeChange 拒绝目标态时，本次翻转被
     * veto——静默返回，状态与回调均不变。程序式调用（含 {@link #setFormValue(String)}）
     * 不进窗口、不受约束（javadoc 写死口径）。
     */
    @Override
    public void setSelected(boolean sel) {
        if (interactionToggle && beforeChange != null && sel != isSelected()
                && !beforeChange.test(sel)) {
            return;   // veto：本次交互翻转被拦截——状态与回调均不变
        }
        super.setSelected(sel);
    }

    /**
     * 键盘激活（Space/Enter 键绑定动作）与程序点击共用入口（W13-T3）：进入交互翻转
     * 窗口后走基类 doClick——翻转经 {@link #setSelected(boolean)} 统一拦截点，
     * beforeChange 在此判定。
     */
    @Override
    public void doClick() {
        interactionToggle = true;
        try {
            super.doClick();
        } finally {
            interactionToggle = false;
        }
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
                ensureChannel(AnimationManager.ACTIVE, theme().getAnimFast());   // perf2-lazy：thumb 直驱 ACTIVE，首驱点注册
                anim.start(AnimationManager.ACTIVE);
                onActiveChanged(true);
                requestFocusInWindow();
                e.consume();
                return;
            }
            if (id == MouseEvent.MOUSE_RELEASED && dragging) {
                dragging = false;
                anim.stop(AnimationManager.ACTIVE);   // 按下点已 ensureChannel 注册，直接停
                onActiveChanged(false);
                boolean target = dragMoved ? dragFactor > 0.5f : !isSelected();
                if (target != isSelected()) {
                    // W13-T3：拖拽落定翻转进入交互窗口——beforeChange 在 setSelected
                    // 统一拦截点判定，拒绝即不翻转（状态与回调均不变）
                    interactionToggle = true;
                    try { setSelected(target); } finally { interactionToggle = false; }
                }
                // 归位：一律回到「实际状态」对应位置——原位/拖回原侧松手与 veto 弹回都经此条；
                // 翻转成功时与 onSelectedChanged 的 goTo 同目标（playTo 续接，无视觉差异）
                anim.goTo("slide", isSelected() ? 0.95f : 0.05f);
                e.consume();
                return;
            }
        }
        if (beforeChange != null && isEnabled()
                && e.getID() == MouseEvent.MOUSE_RELEASED && SwingUtilities.isLeftMouseButton(e)) {
            // W13-T3：普通点击（非拖拽）释放——交互翻转窗口内走基类 mouseReleased→
            // performAction→setSelected，beforeChange 在统一拦截点判定（拒绝即不翻转，
            // 按压视觉复位等基类收尾照常执行，无 sticky 残留）
            interactionToggle = true;
            try {
                super.processMouseEvent(e);
            } finally {
                interactionToggle = false;
            }
            return;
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
        // 圆心距离判定（评审轻微-2）：绘制端是 fillOval 圆，矩形外接框四角与轨道下缘
        // 1-3px 不再误判为 thumb（setDraggable 下会误进拖动而不是切换）；
        // +2px 热区补偿维持可点性；y 上界随圆判定天然收紧到轨道内
        float cx = tx + knob / 2f, cy = 2f + knob / 2f;
        return Math.hypot(mx - cx, my - cy) <= knob / 2f + 2;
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
     * 禁用统一淡出墨（S-1 终审悬空项）：textRegular 沿"淡向底面"方向派生到刚好 ≥4.5:1
     * （评审批 D 同款口径，与 AstRadio/AstSelect/AstPagination disabled 一致）。禁用控件
     * WCAG 1.4.3/1.4.11 豁免，本派生仅保证"淡出但仍可辨"的最低可读下限。
     */
    private Color disabledInk() {
        return org.swelement.core.ElementTheme.fadeUntilContrast(
                theme().getTextRegular(), theme().getFillBlank(), 4.5f);
    }

    /**
     * hover 描边 ink（S-1 终审悬空项）：与焦点描边同语言 —— primary 派生到对 fillBlank
     * ≥3.0（WCAG 1.4.11 非文本）。hover 1px、焦点 1.5px，两者同现时焦点带更粗且后画覆盖。
     */
    private Color hoverInk() {
        return focusInk();
    }

    /**
     * 禁用时终止拖动态，避免拖到一半被程序禁用后状态残留；
     * 同时立即重绘（S-1：禁用轨道/滑块整体淡出，视觉必须随启用状态切换）。
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            dragging = false;
            dragMoved = false;
        }
        repaint();
    }

    /**
     * 创建开关组件，初始状态为未选中。
     */
    public AstSwitch() {
        // 自绘轨道焦点描边即本组件焦点指示（S-3 断言锚定），关闭基类统一焦点环避免双环
        setFocusRingEnabled(false);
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
     * M3-14 无障碍基础：AccessibleName = 开关状态键（构造器无 label 参数，
     * a11y.state-on / a11y.state-off），构造与切换处联动更新。
     */
    private void updateAccessibleName() {
        getAccessibleContext().setAccessibleName(
                AstMessages.get(isSelected() ? "a11y.state-on" : "a11y.state-off"));
    }

    // ==================== 表单取值契约（FormValueProvider 清偿） ====================

    /**
     * 表单值：开 → "true"，关 → "false"（与选中状态一一对应，供
     * {@code AstForm#validateForm} 取值 / DynamicForm SWITCH 字段使用）。
     */
    @Override
    public String getFormValue() { return isSelected() ? "true" : "false"; }

    /**
     * 表单值写回："true" → 开，"false" → 关；<b>其他值（含 null）静默忽略</b>，
     * 状态保持不变、不抛异常（表单 reset/回填对脏数据的容错口径，
     * 与 {@link AstCheckbox#setFormValue(String)} 一致）。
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
     * 关态轨道色（Wave3 ⑥ N4，1.4.11 ≥3:1）：controlBorder 派生墨——历史 light 字面量
     * #DCDFE6 对白底仅 1.33:1（S-1 时代 dark 派生面亦仅 1.75:1），轨道是开关 off 态的
     * 状态图形载体；白滑块对派生轨道同样 ≥3:1（黑白对称面）。
     */
    Color trackOff() {
        return theme().getControlBorder();
    }

    /**
     * 开态轨道 ink（Wave3 ⑥ N4）：primary 派生到白滑块 ≥4.5:1（solidTypeBg 式，
     * AstButton/AstTriStateCheckBox 先例）——原生 primary #409EFF 配白滑块仅 2.78:1
     * 双主题不达标；派生底对 fillBlank 同样 ≥3:1。
     */
    Color trackOn() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getPrimary(), java.awt.Color.WHITE, 4.5f);
    }

    /**
     * 绘制开关组件。
     * 绘制顺序：渐变轨道（灰色→PRIMARY）→ 白色圆形滑块 → hover 1px 描边 → 焦点 1.5px 描边。
     * 滑块的 X 坐标由动画进度控制，实现平滑滑动效果。
     * 禁用态（S-1 终审悬空项）：轨道/滑块整体向 disabledInk 淡出（开关色被抽掉、
     * on/off 差异仍可辨），不消费 hover/focus 通道。
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float slide = anim.getProgress("slide");
        int w = getWidth() - 1, h = getHeight() - 1;
        // 轨道颜色：关态轨道色（controlBorder 派生墨，Wave3 ⑥ N4）到开态派生 ink 之间插值；
        // 禁用时整条轨道向 disabledInk 淡出 0.55（评审批 D disabled 口径）
        Color track = lerp(trackOff(), trackOn(), slide);
        if (!isEnabled()) track = lerp(track, disabledInk(), 0.55f);
        g2.setColor(track);
        g2.fill(new RoundRectangle2D.Float(0, 0, w, h, h, h));
        // 滑块：白色圆形；禁用时向 disabledInk 轻淡出 0.35（保留与轨道的明度分离，不糊成一块）
        int knob = h - 4;
        int x = Math.round(2 + slide * (w - knob - 3));
        g2.setColor(isEnabled() ? Color.WHITE : lerp(Color.WHITE, disabledInk(), 0.35f));
        g2.fillOval(x, 2, knob, knob);
        // S-1 hover 反馈：1px 轨道描边（同批 A 焦点描边语言：primary 派生 ≥3.0 非文本；
        // 禁用不消费 hover 通道——基类禁用时已停 hover，此处再以 isEnabled 双保险）
        float hover = isEnabled() ? hoverProgress() : 0f;
        if (hover > 0.01f) {
            g2.setColor(hoverInk());
            g2.setStroke(new BasicStroke(1f));
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, h - 1f, h - 1f));
        }
        // S-3 焦点可见性：聚焦时轨道 1.5px primary 派生描边（≥3.0 非文本；推广 AstInput 焦点范式）。
        // 画在 hover 之后：两者同现时 1.5px 焦点带完整覆盖 1px hover 带（外缘同为 0、内缘 1.5>1），
        // hover 永不遮盖焦点描边；禁用同 hover 一并不消费。
        float focus = isEnabled() ? focusProgress() : 0f;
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
        // M3-14 无障碍基础：AccessibleName = 开关状态键，切换联动更新
        assert AstMessages.get("a11y.state-off").equals(s.getAccessibleContext().getAccessibleName())
                : "AstSwitch 初始 accessibleName 应为 已关闭, got " + s.getAccessibleContext().getAccessibleName();
        // S-14 热区：默认 48×26（原 44×22）
        assert s.getPreferredSize().width == 48 : "default width, got " + s.getPreferredSize().width;
        assert s.getPreferredSize().height == 26 : "default height, got " + s.getPreferredSize().height;
        assert !s.isSelected() : "default not selected";
        s.setSelected(true);
        assert s.isSelected() : "setSelected true";
        assert AstMessages.get("a11y.state-on").equals(s.getAccessibleContext().getAccessibleName())
                : "AstSwitch 开态 accessibleName 应联动为 已开启, got " + s.getAccessibleContext().getAccessibleName();
        s.setSelected(false);
        assert !s.isSelected() : "setSelected false";
        assert AstMessages.get("a11y.state-off").equals(s.getAccessibleContext().getAccessibleName())
                : "AstSwitch 关态 accessibleName 应联动为 已关闭, got " + s.getAccessibleContext().getAccessibleName();

        // ---- FormValueProvider 契约（表单取值清偿）：值 "true"/"false"，非法值忽略不抛 ----
        AstSwitch fvpSw = new AstSwitch();
        assert fvpSw instanceof FormValueProvider : "AstSwitch 应实现 FormValueProvider";
        FormValueProvider fvp = (FormValueProvider) fvpSw;
        assert "false".equals(fvp.getFormValue()) : "默认关态表单值应为 false";
        fvp.setFormValue("true");
        assert fvpSw.isSelected() && "true".equals(fvp.getFormValue()) : "setFormValue(true) 应开";
        fvp.setFormValue("false");
        assert !fvpSw.isSelected() && "false".equals(fvp.getFormValue()) : "setFormValue(false) 应关";
        fvp.setFormValue("maybe");   // 非法值：忽略不抛，状态保持
        assert !fvpSw.isSelected() && "false".equals(fvp.getFormValue()) : "非法值应忽略不抛";
        fvp.setFormValue(null);      // null：忽略不抛
        assert !fvpSw.isSelected() : "null 应忽略";
        // B6：addChangeListener——程序 set/FormValue 触发、同值不触发、remove 生效、null IAE
        final java.util.List<Boolean> swGot = new java.util.ArrayList<Boolean>();
        final java.util.function.Consumer<Boolean> swCl = new java.util.function.Consumer<Boolean>() {
            public void accept(Boolean v) { swGot.add(v); }
        };
        fvpSw.addChangeListener(swCl);
        fvpSw.setSelected(true);
        fvpSw.setSelected(true);   // 同值早退：不触发
        fvp.setFormValue("false");
        fvpSw.removeChangeListener(swCl);
        fvpSw.setSelected(true);
        assert swGot.size() == 2 && swGot.get(0) == Boolean.TRUE && swGot.get(1) == Boolean.FALSE
                : "B6：变更监听应 [true,false], got " + swGot;
        boolean swB6 = false;
        try { fvpSw.addChangeListener(null); } catch (IllegalArgumentException e) { swB6 = true; }
        assert swB6 : "B6：null 监听器应 IAE";
        // 对比度：白色滑块 vs 选中轨道色（PRIMARY）
        // 滑块为图形元素，WCAG 2.1 非文本对比度（1.4.11）要求 3:1
        // Wave3 ⑥ N4 修复：旧「2.5f 设计一致性豁免」（白滑块 on 生 primary 2.78:1）作废——
        // 开轨改 solidTypeBg 式派生（白滑块 ≥4.5），关轨改 controlBorder（≥3 对 fillBlank）
        // ---- Wave3 ⑥ N4 回归：轨道两端 + 白滑块全态双主题矩阵 ----
        String savedSwitchTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                Color off = trackOff();
                assert off.getRGB() == theme().getControlBorder().getRGB()
                        : tn + " 关态轨道应为 controlBorder 派生墨, got " + off;
                assertContrast(off, theme().getFillBlank(), tn + " 关态轨道 on 页面底 (1.4.11)", 3.0f);
                assertContrast(Color.WHITE, off, tn + " 白滑块 on 关态轨道", 3.0f);
                assertContrast(trackOn(), theme().getFillBlank(), tn + " 开态轨道 on 页面底 (1.4.11)", 3.0f);
                assertContrast(Color.WHITE, trackOn(), tn + " 白滑块 on 开态轨道", 3.0f);
            }
            // dark：派生轨道为深色面（不再整条浅灰），白滑块对比度 ≥ 3:1（非文本）
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            Color off = trackOff();
            assert org.swelement.core.ElementTheme.luminance(off) < 0.2f
                    : "element-dark 关态轨道应为深色面, luminance=" + org.swelement.core.ElementTheme.luminance(off);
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

        // ---- S-1 终审悬空项：disabled 整体视觉 + hover 反馈 ----
        // 断言确定性：临时关闭全局动画 → 通道直接落终值，无需等时钟（AstSlider hover 回归同口径）
        boolean swDisPrevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        final Throwable[] disErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    String savedDisTheme = theme().getName();
                    try {
                        // 1) light/dark 两主题 × 开/关两位置：禁用 vs 启用，轨道与滑块像素必须都变，
                        //    且禁用后滑块与轨道不得糊成一块（明度分离保留）
                        for (String tn : new String[]{"element-light", "element-dark"}) {
                            org.swelement.core.theme.ThemeManager.setCurrent(tn);
                            for (final float pos : new float[]{0f, 0.95f}) {
                                AstSwitch en = new AstSwitch();
                                AstSwitch da = new AstSwitch();
                                da.setEnabled(false);
                                en.setSize(48, 26);
                                da.setSize(48, 26);
                                en.anim.setProgress("slide", pos);
                                da.anim.setProgress("slide", pos);
                                java.awt.image.BufferedImage enImg = en.paintOverFill();
                                java.awt.image.BufferedImage daImg = da.paintOverFill();
                                // 采样点：开位（0.95）滑块在右端 → 轨道采左端、滑块采 (34,12)；关位反之
                                int tpx = pos > 0.5f ? 4 : en.getWidth() - 4;
                                int tpy = en.getHeight() / 2;
                                int kx = pos > 0.5f ? 34 : 12, ky = 12;
                                Color enTrack = new Color(enImg.getRGB(tpx, tpy));
                                Color daTrack = new Color(daImg.getRGB(tpx, tpy));
                                Color enKnob = new Color(enImg.getRGB(kx, ky));
                                Color daKnob = new Color(daImg.getRGB(kx, ky));
                                int dT = chDiff(enTrack, daTrack);
                                int dK = chDiff(enKnob, daKnob);
                                assert dT >= 6 : tn + " 禁用轨道像素必须变化, diff=" + dT
                                        + " en=" + enTrack + " dis=" + daTrack;
                                assert dK >= 6 : tn + " 禁用滑块像素必须变化, diff=" + dK
                                        + " en=" + enKnob + " dis=" + daKnob;
                                int sep = chDiff(daKnob, daTrack);
                                assert sep >= 30 : tn + " 禁用滑块/轨道分离度不足（不得糊成一块）, diff=" + sep
                                        + " knob=" + daKnob + " track=" + daTrack;
                            }
                        }
                        // 2) 禁用 + hover 进度置 1：禁用不消费 hover 通道 → 不得绘制描边（与基线逐位一致）
                        org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                        AstSwitch dh = new AstSwitch();
                        dh.setSize(48, 26);
                        dh.setEnabled(false);
                        dh.anim.setProgress(AnimationManager.HOVER, 1f);
                        java.awt.image.BufferedImage dhImg = dh.paintOverFill();
                        AstSwitch db = new AstSwitch();
                        db.setSize(48, 26);
                        db.setEnabled(false);
                        java.awt.image.BufferedImage dbImg = db.paintOverFill();
                        assert dhImg.getRGB(0, 13) == dbImg.getRGB(0, 13)
                                : "禁用态不得绘制 hover 描边, got=" + new Color(dhImg.getRGB(0, 13))
                                  + " baseline=" + new Color(dbImg.getRGB(0, 13));
                        // 3) hover（合成进入事件，AstSlider 同口径）：基类驱动 hover=1 + 1px 描边像素 ≈ hoverInk
                        AstSwitch hs = new AstSwitch();
                        hs.setSize(48, 26);
                        hs.dispatchEvent(new MouseEvent(hs, MouseEvent.MOUSE_ENTERED,
                                System.currentTimeMillis(), 0, 24, 13, 0, false));
                        assert hs.anim.getProgress(AnimationManager.HOVER) == 1f
                                : "MOUSE_ENTERED 应驱动 hover=1（基类接管），got "
                                  + hs.anim.getProgress(AnimationManager.HOVER);
                        AstSwitch hb0 = new AstSwitch();
                        hb0.setSize(48, 26);
                        java.awt.image.BufferedImage hb = hb0.paintOverFill();
                        java.awt.image.BufferedImage hn = hs.paintOverFill();
                        Color hInk = hs.hoverInk();
                        Color hp = new Color(hn.getRGB(0, 13));
                        assert chDiff(hp, new Color(hb.getRGB(0, 13))) >= 6
                                : "hover 后轨道边沿像素必须变化, got=" + hp;
                        int hd = chDiff(hp, hInk);
                        assert hd <= 90 : "hover 描边像素应为 hover 墨系, px=" + hp + " ink=" + hInk;
                        // 4) hover + focus 同现：焦点描边不被 hover 遮盖 —— 1.5px 焦点带比 1px hover 带
                        //    更宽，边沿外一圈（x=1）像素在纯 hover 下为轨道色、加焦点后应明显靠近焦点墨
                        hs.anim.setProgress(AnimationManager.FOCUS, 1f);
                        java.awt.image.BufferedImage hf = hs.paintOverFill();
                        Color fInk = hs.focusInk();
                        Color edge0 = new Color(hf.getRGB(0, 13));
                        Color edge1 = new Color(hf.getRGB(1, 13));
                        int d0 = chDiff(edge0, fInk);
                        assert d0 <= 90 : "hover+focus 同现时边沿像素应为焦点墨系, px=" + edge0
                                + " ink=" + fInk;
                        int d1 = chDiff(edge1, fInk) - chDiff(new Color(hn.getRGB(1, 13)), fInk);
                        assert d1 < -20 : "焦点 1.5px 带应比 hover 1px 带更宽（x=1 处被焦点墨覆盖）, delta=" + d1;
                    } finally {
                        org.swelement.core.theme.ThemeManager.setCurrent(savedDisTheme);
                    }
                } catch (Throwable t) { disErr[0] = t; }
            }});
        } catch (Throwable t) { disErr[0] = t; }
        finally {
            Animator.setAnimationsEnabled(swDisPrevAnim);
        }
        if (disErr[0] != null) throw new RuntimeException(disErr[0]);
        // 全主题：hover 墨 = focusInk（primary 派生）对 fillBlank ≥3.0（非文本）
        String savedHovTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(hoverInk(), theme().getFillBlank(), tn + " switch hover 描边", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedHovTheme);
        }
        assert savedHovTheme.equals(theme().getName()) : "switch hover 矩阵后主题现场应恢复";

        // ---- 拖动增强自检（Radiance JSwitch selection-factor 参考）----
        // 禁用全局动画：goTo/go 直接跳终值，归位断言确定性（跑完恢复原开关）
        boolean prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        try {
            AstSwitch d = new AstSwitch();
            // 评审中-11：拖动自检必须在真实首选尺寸（48×26）下验证——旧 44×22 写死时
            // maxX 恰好与新尺寸同值（纯属巧合），几何从未在新尺寸下跑过
            d.setSize(d.getPreferredSize());
            // 几何量全部现算（与 paintComponent/updateDragFactor 同式）：48×26 → w=47,h=25,knob=21
            int sw = d.getWidth() - 1, sh = d.getHeight() - 1;
            int knob = sh - 4, minX = 2, maxX = sw - knob - 3;
            int my = sh / 2;                                     // 事件统一 y（thumb 圆心带内）
            int xThumbLo = minX + Math.round(0.05f * (maxX - minX)) + knob / 2; // 关位 thumb 中心
            int xThumbHi = minX + Math.round(0.95f * (maxX - minX)) + knob / 2; // 开位 thumb 中心
            int xTrackRight = Math.min(d.getWidth() - 2, maxX + knob / 2 + 6);  // 轨道右侧非 thumb 区
            long now = System.currentTimeMillis();
            MouseEvent press, release, drag;
            press = new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, xTrackRight, my, 1, false, MouseEvent.BUTTON1);
            release = new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, xTrackRight, my, 1, false, MouseEvent.BUTTON1);

            // ---- 拖动默认禁用（mac 批 3 反馈裁定）：不 setDraggable(true) 时拖动手势不进入拖动逻辑 ----
            assert !d.isDraggable() : "拖动应默认禁用";
            // thumb 按下：不进入拖动态、不改写 slide 进度（新构造组件 slide 停在初始 0）
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, xThumbLo, my, 1, false, MouseEvent.BUTTON1));
            assert !d.dragging : "默认禁用拖动时按下 thumb 不得进入拖动态";
            assert d.anim.getProgress("slide") == 0f
                    : "默认禁用拖动时按下 thumb 不得改写 slide 进度, got " + d.anim.getProgress("slide");
            // 拖动手势不跟手
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, xTrackRight, my, 1, false, MouseEvent.BUTTON1));
            assert d.anim.getProgress("slide") == 0f
                    : "默认禁用拖动时 MOUSE_DRAGGED 不得改写 slide 进度, got " + d.anim.getProgress("slide");
            // 释放按普通点击处理：切换不变
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, xThumbLo, my, 1, false, MouseEvent.BUTTON1));
            assert !d.dragging && d.isSelected()
                    : "默认禁用拖动时 thumb 按下/释放应按普通点击切换为开";
            d.setSelected(false); // 复位，后续点击回归断言沿用原有序列

            // 点击回归：非 thumb 区域（轨道右侧）按下释放 → 切换（行为不变）
            d.dispatchEvent(press);
            d.dispatchEvent(release);
            assert d.isSelected() : "轨道区点击应切换为开（行为回归）";
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, xTrackRight, my, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, xTrackRight, my, 1, false, MouseEvent.BUTTON1));
            assert !d.isSelected() : "轨道区点击应切换为关（行为回归）";

            // 启用拖动：以下拖动/过半判定断言均在 setDraggable(true) 前置下运行
            d.setDraggable(true);
            assert d.isDraggable() : "setDraggable(true) 应生效";

            // thumb 点击（无位移）→ 切换（slide=0.05 关位，xThumbLo 为 thumb 圆心带）
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, xThumbLo, my, 1, false, MouseEvent.BUTTON1));
            assert d.dragging : "按下 thumb 应进入拖动态";
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, xThumbLo, my, 1, false, MouseEvent.BUTTON1));
            assert !d.dragging : "释放后应退出拖动态";
            assert d.isSelected() : "thumb 无位移点击应切换为开";

            // 拖动：因子 0→1 连续跟手（slide 通道硬置进度，逐点线性映射精确断言）
            d.setSelected(false); // 复位（动画禁用立即到 0.05）
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, xThumbLo, my, 1, false, MouseEvent.BUTTON1));
            assert Math.abs(d.dragFactor - 0.05f) <= 0.03f
                    : "按下位置应对应当前因子, got " + d.dragFactor;
            float prevFactor = -1f;
            for (int x = 0; x <= sw; x += 1) {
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
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, xThumbHi, my, 1, false, MouseEvent.BUTTON1));
            assert d.dragging : "开位按下 thumb 应进入拖动态";
            int x20 = minX + Math.round(0.2f * (maxX - minX)) + knob / 2;
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, x20, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, x20, 11, 1, false, MouseEvent.BUTTON1));
            assert !d.isSelected() : "拖回不足半程（0.2）松开应为关";
            assert Math.abs(d.anim.getProgress("slide") - 0.05f) <= 0.01f
                    : "松开后应动画归位到关位 0.05, got " + d.anim.getProgress("slide");

            // 未过半回弹：从关拖到 0.4 松开 → 仍关，归位回关位
            int x40 = minX + Math.round(0.4f * (maxX - minX)) + knob / 2;
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, xThumbLo, my, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, x40, my, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, x40, my, 1, false, MouseEvent.BUTTON1));
            assert !d.isSelected() : "未过半（0.4）松开应保持关";
            assert Math.abs(d.anim.getProgress("slide") - 0.05f) <= 0.01f
                    : "未过半松开应动画归位回关位 0.05, got " + d.anim.getProgress("slide");

            // 过半上翻：从关拖到 0.6 松开 → 开（与上一条对称覆盖 >0.5 判定）
            int x60 = minX + Math.round(0.6f * (maxX - minX)) + knob / 2;
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, xThumbLo, my, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, x60, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, x60, 11, 1, false, MouseEvent.BUTTON1));
            assert d.isSelected() : "拖过半程（0.6）松开应为开";

            // 恰好半程（0.5）：判定为关（严格 > 0.5 才开）
            d.setSelected(false);
            int x50 = minX + Math.round(0.5f * (maxX - minX)) + knob / 2;
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, xThumbLo, my, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_DRAGGED, now, 0, x50, 11, 1, false, MouseEvent.BUTTON1));
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_RELEASED, now, 0, x50, 11, 1, false, MouseEvent.BUTTON1));
            assert !d.isSelected() : "恰好半程（0.5）松开应为关（严格 >0.5 判定）";

            // 禁用打断：拖动中 setEnabled(false) 应终止拖动态
            d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_PRESSED, now, 0, xThumbLo, my, 1, false, MouseEvent.BUTTON1));
            d.setEnabled(false);
            assert !d.dragging : "禁用应终止拖动态";
            d.setEnabled(true);
        } finally {
            Animator.setAnimationsEnabled(prevAnim);
        }

        // ---- W13-T3：beforeChange 五路翻转拦截钉（点击/拖拽落定/键盘空格三路拦；程序 setSelected/setFormValue 不拦）----
        // 动画禁用：goTo 立即落终值，弹回断言确定性
        boolean prevBcAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        try {
            AstSwitch bs = new AstSwitch();
            bs.setSize(bs.getPreferredSize());
            assert bs.beforeChange == null : "默认 beforeChange 应为 null（无拦截）";
            final java.util.List<Boolean> bcGot = new java.util.ArrayList<Boolean>();
            final java.util.function.Consumer<Boolean> bcCl = new java.util.function.Consumer<Boolean>() {
                public void accept(Boolean v) { bcGot.add(v); }
            };
            bs.addChangeListener(bcCl);
            // 谓词：拒绝一切翻转（返回 false = 拦截该次交互翻转）
            java.util.function.Predicate<Boolean> denyAll = new java.util.function.Predicate<Boolean>() {
                public boolean test(Boolean v) { return false; }
            };
            bs.setBeforeChange(denyAll);
            assert bs.beforeChange == denyAll : "setBeforeChange 应生效";

            // 几何（同拖动自检公式，48×26 → w=47,h=25,knob=21）
            int bw = bs.getWidth() - 1, bh = bs.getHeight() - 1;
            int bKnob = bh - 4, bMinX = 2, bMaxX = bw - bKnob - 3;
            int bMy = bh / 2;
            int bxThumbLo = bMinX + Math.round(0.05f * (bMaxX - bMinX)) + bKnob / 2;
            int bxTrackRight = Math.min(bs.getWidth() - 2, bMaxX + bKnob / 2 + 6);
            long bNow = System.currentTimeMillis();

            // ① 点击路：非 thumb 区按下/释放 → 不翻转、回调不触发
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_PRESSED, bNow, 0, bxTrackRight, bMy, 1, false, MouseEvent.BUTTON1));
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_RELEASED, bNow, 0, bxTrackRight, bMy, 1, false, MouseEvent.BUTTON1));
            assert !bs.isSelected() : "① beforeChange 拒绝时点击不应翻转";
            assert !bs.dragging : "① 点击不应进入拖动态";
            assert bcGot.isEmpty() : "① 拦截时回调不应触发, got " + bcGot;

            // ② 拖拽落定路：thumb 按下 → 拖过半程 → 释放 → 不翻转且 slide 弹回关位
            bs.setDraggable(true);
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_PRESSED, bNow, 0, bxThumbLo, bMy, 1, false, MouseEvent.BUTTON1));
            assert bs.dragging : "② 前置：veto 下 thumb 按下仍应进入拖动态（落定才判 veto）";
            int bx80 = bMinX + Math.round(0.8f * (bMaxX - bMinX)) + bKnob / 2;
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_DRAGGED, bNow, 0, bx80, bMy, 1, false, MouseEvent.BUTTON1));
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_RELEASED, bNow, 0, bx80, bMy, 1, false, MouseEvent.BUTTON1));
            assert !bs.dragging && !bs.isSelected() : "② beforeChange 拒绝时拖拽落定不应翻转";
            assert Math.abs(bs.anim.getProgress("slide") - 0.05f) <= 0.01f
                    : "② 拦截后 slide 应弹回关位 0.05, got " + bs.anim.getProgress("slide");
            assert bcGot.isEmpty() : "② 拦截时回调不应触发, got " + bcGot;
            bs.setDraggable(false);

            // ③ 键盘路：Space 绑定动作直驱（W12-T1 fireKey 先例，不依赖焦点派发）→ 不翻转
            Object bcKeyName = bs.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                    .get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_SPACE, 0));
            javax.swing.Action bcKeyAction = bs.getActionMap().get(bcKeyName);
            assert bcKeyAction != null : "③ Space 键绑定应存在";
            bcKeyAction.actionPerformed(new java.awt.event.ActionEvent(bs, 0, "space"));
            assert !bs.isSelected() : "③ beforeChange 拒绝时键盘空格不应翻转";
            assert bcGot.isEmpty() : "③ 拦截时回调不应触发, got " + bcGot;

            // ④ 程序 setSelected / setFormValue 不受约束（javadoc 写死口径）
            bs.setSelected(true);
            assert bs.isSelected() : "④ 程序 setSelected 不应被 beforeChange 约束";
            assert bcGot.size() == 1 && bcGot.get(0) == Boolean.TRUE : "④ 程序翻转应照常触发回调, got " + bcGot;
            bs.setFormValue("false");
            assert !bs.isSelected() : "④ 程序 setFormValue 不应被 beforeChange 约束";

            // ⑤ veto≠禁用：换允许谓词后交互翻转恢复；setEnabled(false) 仍独立生效
            bs.setBeforeChange(new java.util.function.Predicate<Boolean>() {
                public boolean test(Boolean v) { return true; }
            });
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_PRESSED, bNow, 0, bxTrackRight, bMy, 1, false, MouseEvent.BUTTON1));
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_RELEASED, bNow, 0, bxTrackRight, bMy, 1, false, MouseEvent.BUTTON1));
            assert bs.isSelected() : "⑤ 允许谓词下点击应恢复翻转（veto 是单次拦截非持续禁用）";
            bs.setEnabled(false);
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_PRESSED, bNow, 0, bxTrackRight, bMy, 1, false, MouseEvent.BUTTON1));
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_RELEASED, bNow, 0, bxTrackRight, bMy, 1, false, MouseEvent.BUTTON1));
            assert bs.isSelected() : "⑤ setEnabled(false) 禁用下点击仍不翻转（禁用语义独立）";
            bs.setEnabled(true);

            // ⑥ null predicate = 清除拦截
            bs.setBeforeChange(null);
            assert bs.beforeChange == null : "⑥ setBeforeChange(null) 应清除拦截";
            bs.setSelected(false);
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_PRESSED, bNow, 0, bxTrackRight, bMy, 1, false, MouseEvent.BUTTON1));
            bs.dispatchEvent(new MouseEvent(bs, MouseEvent.MOUSE_RELEASED, bNow, 0, bxTrackRight, bMy, 1, false, MouseEvent.BUTTON1));
            assert bs.isSelected() : "⑥ 清除拦截后点击应照常翻转";
            assert bcGot.size() == 5 && bcGot.get(0) == Boolean.TRUE && bcGot.get(1) == Boolean.FALSE
                    && bcGot.get(2) == Boolean.TRUE && bcGot.get(3) == Boolean.FALSE
                    && bcGot.get(4) == Boolean.TRUE
                    : "⑥ 回调序列应 [T,F,T,F,T]（veto 段零事件）, got " + bcGot;
            bs.removeChangeListener(bcCl);
            bs.anim.stopAll();
        } finally {
            Animator.setAnimationsEnabled(prevBcAnim);
        }

        assertKeyboardAccessible(this, "AstSwitch");
        // 高级交互 I1：统一焦点环机制（本组件默认关环走自绘描边，机制经此断言仍全覆盖）
        assertFocusRingBehavior(new AstSwitch(), "AstSwitch");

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
                            if (!fs.isFocusedFlag()) {
                            // 宿主窗口在等待窗口内未获键盘焦点：后台进程窗口在 macOS 窗口管理器下常被拒
                            //（无用户手势）——环境性降级跳过焦点落地/焦点墨断言而非误报回归；
                            // 焦点可落地的平台（Windows）仍全量断言
                            System.err.println("[AstSwitch] 自检降级：宿主窗口未获键盘焦点（平台窗口管理器拒绝），"
                                    + "跳过焦点落地/焦点墨断言");
                            return;
                            }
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
            for (String tn : new String[]{"element-light", "element-dark"}) {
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

    /**
     * 离屏绘制开关（自检辅助）：先铺 fillBlank 底色再 paintComponent（RGB 画布），
     * 混合语义与真实面板一致。
     */
    private java.awt.image.BufferedImage paintOverFill() {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, getWidth()), Math.max(1, getHeight()), java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setColor(theme().getFillBlank());
            g.fillRect(0, 0, img.getWidth(), img.getHeight());
            paintComponent(g);
        } finally {
            g.dispose();
        }
        return img;
    }

    /** 三通道差之和（自检辅助：像素级变化量）。 */
    private static int chDiff(Color a, Color b) {
        return Math.abs(a.getRed() - b.getRed())
                + Math.abs(a.getGreen() - b.getGreen())
                + Math.abs(a.getBlue() - b.getBlue());
    }
}
