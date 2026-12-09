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
 *   <li>禁用态（批次二 · 6 收口）：轨道/滑块/旁注统一取主题禁用令牌 {@code getTextDisabled()}
 *       （>= 3:1），不消费 hover/focus 通道；启用/禁用立即重绘</li>
 *   <li>hover 零视觉变化（2026-12-06 用户裁定）：hover 1px 轨道描边已移除（原 S-1
 *       反馈项）——开关的视觉语义只随状态走，悬停不改任何颜色</li>
 *   <li>文字描述（2026-12-06 变体扩展，二轮优化）：setActiveText/setInactiveText——
 *       开关固定居左、文字固定居右、内容随状态切换（原「文字换边」跳动感已去除）；
 *       setInlinePrompt(true) 内嵌变体：文字画在轨道点内（与滑块相反一侧白墨小字，
 *       Element inline-prompt 口径；同侧内置图标让位）</li>
 *   <li>加载状态（2026-12-06 二轮裁定；批次二 · 6 拆分）：setLoading(true)——滑块上加载标记
 *       对滑块底色派生 >= 4.5:1、旁注文字走 {@code loadingInk()} 保 >= 4.5:1 + 视觉类禁用淡出 +
 *       交互全阻止（点击/拖拽/键盘）；程序 setSelected 不受限</li>
 *   <li>聚焦零视觉变化（2026-11-28 用户裁定）：开关不绘制任何聚焦反馈（原 1.5px 焦点
 *       描边已移除；键盘可达性由 Space 绑定直驱翻转承担）</li>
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
 * sw.addChangeListener(v -> System.out.println("开关=" + v));           // B6：Consumer 口径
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

    /** B6 反馈修复：变更监听注册表（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Boolean>> changeListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Boolean>>();

    /** B6：变更监听转发（onSelectedChanged 必经——交互与程序 set 同源）。 */
    private void fireChangeListeners(boolean selected) {
        for (java.util.function.Consumer<Boolean> l : changeListeners.snapshot()) {
            l.accept(selected);
        }
    }

    /**
     * B6 反馈修复：注册变更监听——任何值变化（用户交互或程序 {@code setSelected}）时回调新值。
     * <p>监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入；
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
     * beforeChange 在此判定。加载态下不进入窗口（交互被阻止，程序 setSelected 仍可用）。
     */
    @Override
    public void doClick() {
        if (loading) return;   // 加载态阻止键盘/程序点击路径的交互翻转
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
        // 加载态吞掉一切点击（不派发基类——点击翻转/按压视觉均不发生；程序 setSelected 不经此路）
        if (loading && (e.getID() == MouseEvent.MOUSE_PRESSED
                || e.getID() == MouseEvent.MOUSE_RELEASED
                || e.getID() == MouseEvent.MOUSE_CLICKED)) {
            e.consume();
            return;
        }
        if (!interactionBlocked() && draggable && SwingUtilities.isLeftMouseButton(e)) {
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
        if (beforeChange != null && !interactionBlocked()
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
        if (draggable && dragging && !interactionBlocked() && e.getID() == MouseEvent.MOUSE_DRAGGED) {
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

    // ==================== 变体扩展（2026-12-06）：文字描述 / 自定义图标 / 加载状态 ====================

    /** 选中态旁注文字（Element active-text 口径：开态显示在开关左侧）；null = 无。 */
    private String activeText;
    /** 未选中态旁注文字（Element inactive-text 口径：关态显示在开关右侧）；null = 无。 */
    private String inactiveText;
    /** 选中态内置图标（开态画在轨道左侧空白区，白色墨）；null = 无。 */
    private AstIcon.Type activeIcon;
    /** 未选中态内置图标（关态画在轨道右侧空白区，白色墨）；null = 无。 */
    private AstIcon.Type inactiveIcon;

    /**
     * 设置选中态旁注文字（开态显示在开关左侧；Element active-text 同款）。
     * 传 {@code null} 清除。
     *
     * @param t 旁注文字（null = 清除）
     */
    public void setActiveText(String t) {
        this.activeText = t;
        updateAccessibleName();
        revalidate();
        repaint();
    }

    /** 查询选中态旁注文字（null = 无）。 */
    public String getActiveText() { return activeText; }

    /**
     * 设置未选中态旁注文字（关态显示在开关右侧；Element inactive-text 同款）。
     * 传 {@code null} 清除。
     *
     * @param t 旁注文字（null = 清除）
     */
    public void setInactiveText(String t) {
        this.inactiveText = t;
        updateAccessibleName();
        revalidate();
        repaint();
    }

    /** 查询未选中态旁注文字（null = 无）。 */
    public String getInactiveText() { return inactiveText; }

    /**
     * 设置选中态内置图标（开态画在轨道左侧空白区，白色墨——白对开态轨道原色走
     * 「实心填充白字豁免」）。传 {@code null} 清除。
     *
     * @param icon 图标类型（null = 清除）
     */
    public void setActiveIcon(AstIcon.Type icon) {
        this.activeIcon = icon;
        repaint();
    }

    /** 查询选中态内置图标（null = 无）。 */
    public AstIcon.Type getActiveIcon() { return activeIcon; }

    /**
     * 设置未选中态内置图标（关态画在轨道右侧空白区，白色墨——白对关态轨道派生墨
     * ≥3:1（1.4.11），selfCheck 轨道矩阵已断言）。传 {@code null} 清除。
     *
     * @param icon 图标类型（null = 清除）
     */
    public void setInactiveIcon(AstIcon.Type icon) {
        this.inactiveIcon = icon;
        repaint();
    }

    /** 查询未选中态内置图标（null = 无）。 */
    public AstIcon.Type getInactiveIcon() { return inactiveIcon; }

    /**
     * 设置加载态（2026-12-06 变体扩展）：true 时滑块上绘制<b>旋转</b>加载标记并<b>阻止
     * 一切交互翻转</b>（点击/拖拽/键盘；程序式 {@link #setSelected} 不受约束）；视觉向
     * 禁用态看齐（轨道/滑块整体淡出，与正常开关有区分——2026-12-06 二轮裁定）。
     * 与 beforeChange 单次 veto、{@link #setEnabled(boolean)} 持续禁用语义相互独立。
     *
     * @param loading true = 加载中
     */
    public void setLoading(boolean loading) {
        this.loading = loading;
        if (loading) {
            dragging = false;
            dragMoved = false;
            if (Animator.isAnimationsEnabled()) loadSpin.goLoop(1000);   // 旋转循环（动画全局禁用时不启，静态标记）
            else loadSpin.stop();
        } else {
            loadSpin.stop();
        }
        repaint();
    }

    /** 查询加载态。 */
    public boolean isLoading() { return loading; }

    /**
     * 设置内嵌文字变体（Element inline-prompt 口径，2026-12-06）：true 时旁注文字
     * （{@link #setActiveText}/{@link #setInactiveText}）画在<b>轨道点内</b>与滑块相反
     * 一侧（白墨小字，典型单字「开/关」），轨道外不再绘制；同侧内置图标让位。
     * false（默认）= 旁注模式：开关固定居左、文字固定居右、内容随状态切换。
     *
     * @param b true = 文字内嵌轨道
     */
    public void setInlinePrompt(boolean b) {
        if (inlinePrompt == b) return;
        inlinePrompt = b;
        revalidate();
        repaint();
    }

    /** 查询内嵌文字变体开关。 */
    public boolean isInlinePrompt() { return inlinePrompt; }

    /** 交互是否被阻止：禁用或加载态（点击/拖拽/键盘三路共同闸门）。 */
    private boolean interactionBlocked() { return !isEnabled() || loading; }

    /**
     * 禁用态统一墨色（批次二 · 6 收口）：直接取主题禁用令牌 {@code theme().getTextDisabled()}
     * （>= 3:1，见规范 §3.2）。
     */
    private Color disabledInk() {
        return theme().getTextDisabled();
    }

    /**
     * 加载态淡出墨（规范 §3.2：loading 不算禁用态，仍按 >= 4.5:1）：textRegular 向底面淡出到
     * 刚好 >= 4.5:1，供加载旋转标记、加载态旁注与轨道/滑块类禁用淡出使用。
     */
    private Color loadingInk() {
        return org.swelement.core.ElementTheme.fadeUntilContrast(
                theme().getTextRegular(), theme().getFillBlank(), 4.5f);
    }

    /**
     * 加载态（2026-12-06 变体扩展）：true 时滑块上绘制旋转加载标记并阻止一切交互翻转
     * （点击/拖拽/键盘与 {@link #setBeforeChange} 的单次 veto 不同——加载是持续态）。
     * 二轮裁定（2026-12-06）：加载态视觉向禁用态看齐（轨道/滑块整体淡出）——与正常
     * 开关有区分；加载标记随 {@link #loadSpin} 通道连续旋转。
     */
    private boolean loading = false;
    /** 内嵌文字变体（Element inline-prompt 口径）：true 时旁注文字画在轨道点内
     *  （与滑块相反一侧，白墨小字），轨道外不再绘制；同侧内置图标让位。 */
    private boolean inlinePrompt = false;
    /** 加载标记当前旋转角（弧度，loadSpin 循环相位映射）。 */
    private float loadAngle = 0f;
    /** 加载标记旋转循环（共享时钟 Animator，线性相位 0→1 映射 0→2π；AstLoading spinLoop 同式）。 */
    private final Animator loadSpin = new Animator(1000, Easing::linear, new Animator.Listener() {
        /** 循环相位回调：映射为 0..2π 旋转角并重绘（开关小组件全域重绘已够便宜）。 */
        public void update(float v) {
            loadAngle = v * 2f * (float) Math.PI;
            repaint();
        }
    });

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
        // 开关不绘制任何聚焦视觉（2026-11-28 用户裁定），基类统一焦点环保持关闭
        setFocusRingEnabled(false);
        updateAccessibleName();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3a 设计 §4 映射表）：开关（JDK 8 无 SWITCH 角色，Swing 自绘开关的标准近似）。
     * 上下文由基类统一提供（角色/名称钩子 + 交互动作/状态），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.TOGGLE_BUTTON;
    }

    /**
     * 勾选语义：选中态以 CHECKED 暴露（读屏播报「已选中」而非列表选中）。
     */
    @Override
    protected javax.accessibility.AccessibleState selectedAccessibleState() {
        return javax.accessibility.AccessibleState.CHECKED;
    }
    /**
     * 语义名（批次三 · 3a）：旁注文字（设置了 activeText/inactiveText 时优先用
     * 对应侧文字），无旁注时用中性开关名（a11y.switch，不随状态切换）——
     * 开/关态改经 AccessibleState.CHECKED 暴露。构造与切换处联动更新。
     */
    private void updateAccessibleName() {
        String byText = isSelected() ? activeText : inactiveText;
        getAccessibleContext().setAccessibleName(byText != null && !byText.isEmpty()
                ? byText : AstMessages.get("a11y.switch"));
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
     * 开态轨道 ink：primary 原色（2026-11-28 用户裁定「统一提亮」，AstButton solidTypeBg 同步）。
     * 原实现派生到白滑块 ≥4.5:1（#409EFF→#3077BF）已随「实心填充白字豁免」规则修订废弃；
     * 白滑块在原色上走豁免（视觉惯例例外）。
     */
    Color trackOn() {
        return theme().getPrimary();
    }

    /**
     * 绘制开关组件。
     * 绘制顺序：渐变轨道（灰色→PRIMARY）→ 轨道内图标 / 内嵌文字（与滑块相反一侧，
     * 白墨）→ 白色圆形滑块 → 加载标记（加载态：滑块变暗类禁用 + 对滑块底派生 >= 4.5:1
     * 旋转标记）→ 旁注文字（开关固定居左、文字固定居右，内容随状态切换）。
     * hover 零视觉变化（2026-12-06 用户裁定）；焦点零视觉变化（2026-11-28 裁定）。
     * 加载态（2026-12-06 二轮裁定；批次二 · 6 拆分）：轨道/滑块向 {@code loadingInk()} 淡出、
     * 滑块上加载标记对滑块底色保 >= 4.5:1、旁注保 >= 4.5:1；交互全阻止。
     * 禁用态（S-1 终审悬空项）：轨道/滑块整体向 disabledInk 淡出，不消费 hover/focus 通道。
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float slide = anim.getProgress("slide");
        // 布局：轨道固定居左（48 宽默认档）；旁注文字固定居右、内容随状态切换
        // （2026-12-06 用户裁定优化：去掉原「文字换边」的跳动感）
        FontMetrics fm = g2.getFontMetrics(theme().getFontSmall());
        int pillW = 48;
        int h = getHeight() - 1;
        int pillX = 0;
        String sideText = isSelected() ? activeText : inactiveText;
        boolean hasText = sideText != null && !sideText.isEmpty();
        int w = pillW - 1;
        // 轨道颜色：关态轨道色（controlBorder 派生墨，Wave3 ⑥ N4）到开态派生 ink 之间插值；
        // 禁用向 disabledInk 淡出，加载态向 loadingInk 淡出（批次二 · 6 拆分：loading 保 4.5:1）
        boolean dis = !isEnabled();
        boolean dimmed = dis || loading;
        Color dimInk = dis ? disabledInk() : loadingInk();
        Color track = lerp(trackOff(), trackOn(), slide);
        if (dimmed) track = lerp(track, dimInk, 0.55f);
        g2.setColor(track);
        g2.fill(new RoundRectangle2D.Float(pillX, 0, w, h, h, h));
        boolean inlineText = inlinePrompt && hasText;
        // 轨道内图标：开态 activeIcon 画轨道左侧空白区（thumb 在右）、关态 inactiveIcon
        // 画右侧（thumb 在左）——白墨。inlinePrompt 有文字时同侧冲突，文字优先、图标让位
        if (!inlineText) {
            int isz = Math.max(8, h - 13);
            AstIcon.Type innerIcon = isSelected() ? activeIcon : inactiveIcon;
            if (innerIcon != null) {
                int ix = pillX + (isSelected() ? 5 : pillW - isz - 5);
                int iy = (h - isz) / 2;
                Graphics2D ig = (Graphics2D) g2.create();
                ig.translate(ix, iy);
                AstIcon.paintIcon(ig, innerIcon, Color.WHITE, isz, 0f);
                ig.dispose();
            }
        }
        // 滑块：白色圆形；禁用/加载时向 dimInk 轻淡出 0.35（保留明度分离，不糊成一块）
        int knob = h - 4;
        int x = pillX + Math.round(2 + slide * (pillW - knob - 3));
        Color knobColor = !dimmed ? Color.WHITE : lerp(Color.WHITE, dimInk, 0.35f);
        g2.setColor(knobColor);
        g2.fillOval(x, 2, knob, knob);
        // 内嵌文字（inlinePrompt 变体，2026-12-06）：文字画在轨道内与滑块相反一侧，
        // 保持白墨（同轨道内图标 innerIcon，禁用/加载态轨道已淡出，再淡文字会把对比度压到 < 3:1）
        if (inlineText) {
            g2.setFont(theme().getFontSmall());
            g2.setColor(Color.WHITE);
            int tw = fm.stringWidth(sideText);
            int tx = pillX + (isSelected() ? 6 : pillW - tw - 7);
            int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(sideText, tx, ty);
        }
        // 加载标记（2026-12-06 二轮裁定；批次二 · 6 审查修复）：叠加在滑块上随 loadSpin 通道旋转，
        // 对实际滑块底色 knobColor 派生 >= 4.5:1（双主题下变暗滑块均为浅灰，避免暗底墨落在浅滑块上对比度不足）
        if (loading) {
            int lg = Math.max(8, knob - 9);
            Color spinInk = org.swelement.core.ElementTheme.ensureContrastMemo(
                    theme().getTextRegular(), knobColor, 4.5f);
            Graphics2D lg2 = (Graphics2D) g2.create();
            lg2.translate(x + (knob - lg) / 2, 2 + (knob - lg) / 2);
            lg2.rotate(loadAngle, lg / 2f, lg / 2f);
            AstIcon.paintIcon(lg2, AstIcon.Type.LOADING, spinInk, lg, 0f);
            lg2.dispose();
        }
        // 旁注文字（非内嵌变体）：启用 textRegular；禁用取 textDisabled；加载取 loadingInk（>= 4.5:1）
        if (hasText && !inlineText) {
            g2.setFont(theme().getFontSmall());
            g2.setColor(dis ? disabledInk() : (loading ? loadingInk() : theme().getTextRegular()));
            int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(sideText, pillW + theme().getSpaceSm(), ty);
        }
        // 焦点不绘制任何视觉变化（2026-11-28 用户裁定：开关组件不需要聚焦变化）。
        g2.dispose();
    }

    /**
     * hover 描边基墨：primary 派生到对 fillBlank ≥3.0:1（WCAG 1.4.11 非文字对比度）。
     * 原为 S-3 焦点描边墨，聚焦视觉移除后由 hover 独用（{@link #hoverInk()}）。
     */
    private Color focusInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 获取首选尺寸：轨道 48×26（评审批 D S-14 热区）+ 旁注文字预留宽（旁注模式取
     * 两侧文字较宽者——pref 不随选中态抖动；内嵌文字模式或无文字时即 48×26）。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        if (inlinePrompt) return new Dimension(48, 26);
        int extra = 0;
        FontMetrics fm = getFontMetrics(theme().getFontSmall());
        if (activeText != null && !activeText.isEmpty()) {
            extra = Math.max(extra, fm.stringWidth(activeText) + theme().getSpaceSm());
        }
        if (inactiveText != null && !inactiveText.isEmpty()) {
            extra = Math.max(extra, fm.stringWidth(inactiveText) + theme().getSpaceSm());
        }
        return new Dimension(48 + extra, 26);
    }

    /**
     * 运行组件自检：验证默认状态、选中切换、对比度和键盘可访问性。
     */
    @Override
    protected void selfCheck() {
        // S-10 时长 token：滑块滑移 = slow 档（页面级滑移）
        assert anim.get("slide").getBaseDurationMs() == theme().getAnimSlow()
                : "Switch slide 时长应为 slow 档, got " + anim.get("slide").getBaseDurationMs();
        AstSwitch s = new AstSwitch();
        // 批次三 · 3a：无旁注时名称 = 中性开关名（开/关态经 CHECKED 暴露，不随状态切换）
        assert AstMessages.get("a11y.switch").equals(s.getAccessibleContext().getAccessibleName())
                : "AstSwitch 初始 accessibleName 应为中性开关名, got " + s.getAccessibleContext().getAccessibleName();
        // S-14 热区：默认 48×26（原 44×22）
        assert s.getPreferredSize().width == 48 : "default width, got " + s.getPreferredSize().width;
        assert s.getPreferredSize().height == 26 : "default height, got " + s.getPreferredSize().height;
        assert !s.isSelected() : "default not selected";
        s.setSelected(true);
        assert s.isSelected() : "setSelected true";
        assert AstMessages.get("a11y.switch").equals(s.getAccessibleContext().getAccessibleName())
                : "AstSwitch 开态 accessibleName 应保持中性开关名（开态经 CHECKED）, got " + s.getAccessibleContext().getAccessibleName();
        s.setSelected(false);
        assert !s.isSelected() : "setSelected false";
        assert AstMessages.get("a11y.switch").equals(s.getAccessibleContext().getAccessibleName())
                : "AstSwitch 关态 accessibleName 应保持中性开关名, got " + s.getAccessibleContext().getAccessibleName();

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

        // ---- 变体扩展（2026-12-06）：文字描述 / 自定义图标 / 加载状态 ----
        {
            AstSwitch vs = new AstSwitch();
            assert vs.getActiveText() == null && vs.getInactiveText() == null : "默认无旁注文字";
            assert vs.getActiveIcon() == null && vs.getInactiveIcon() == null : "默认无内置图标";
            assert !vs.isLoading() : "默认非加载态";
            // ① 文字：pref 随较宽侧增长（不随选中抖动）、a11y 随态切换旁注、null 清除
            vs.setActiveText("夜间模式");
            vs.setInactiveText("日间模式");
            FontMetrics vfm = vs.getFontMetrics(vs.theme().getFontSmall());
            int expectW = 48 + Math.max(vfm.stringWidth("夜间模式"), vfm.stringWidth("日间模式"))
                    + vs.theme().getSpaceSm();
            assert vs.getPreferredSize().width == expectW
                    : "① pref 应 48+较宽旁注, got " + vs.getPreferredSize().width + " expect " + expectW;
            vs.setSelected(true);
            assert "夜间模式".equals(vs.getAccessibleContext().getAccessibleName())
                    : "① 开态 a11y 应用 activeText, got " + vs.getAccessibleContext().getAccessibleName();
            vs.setSelected(false);
            assert "日间模式".equals(vs.getAccessibleContext().getAccessibleName())
                    : "① 关态 a11y 应用 inactiveText";
            vs.setActiveText(null);
            assert vs.getActiveText() == null : "① setActiveText(null) 清除";
            // ①b 布局（2026-12-06 二轮优化）：开关固定居左、文字固定居右——两态轨道左缘
            //    都在 x≈0、右侧带都有文字墨（原「文字换边」跳动感回归钉）
            {
                final AstSwitch fs = new AstSwitch();
                fs.setActiveText("夜间模式");
                fs.setInactiveText("日间模式");
                fs.setSize(fs.getPreferredSize());
                boolean prevFa = Animator.isAnimationsEnabled();
                Animator.setAnimationsEnabled(false);
                final Throwable[] faErr = {null};
                try {
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            String savedFa = fs.theme().getName();
                            try {
                                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                                fs.setSelected(true);
                                java.awt.image.BufferedImage iOn = fs.paintOverFill();
                                fs.setSelected(false);
                                java.awt.image.BufferedImage iOff = fs.paintOverFill();
                                // 轨道固定居左：ON 态滑块在右 → (6,13) 露轨道墨；
                                // OFF 态滑块在左 → (6,13) 是白滑块内部（纯白）。两态共同证明
                                // 轨道占左半、未随文字换边
                                assert (iOn.getRGB(6, 13) & 0xFFFFFF) != 0xFFFFFF
                                        : "①b 开态 (6,13) 应露轨道墨（滑块在右）, got "
                                          + new Color(iOn.getRGB(6, 13));
                                assert (iOff.getRGB(6, 13) & 0xFFFFFF) == 0xFFFFFF
                                        : "①b 关态 (6,13) 应是白滑块内部（滑块在左）, got "
                                          + new Color(iOff.getRGB(6, 13));
                                int wExpect = fs.getPreferredSize().width;
                                int inkOn = 0, inkOff = 0;
                                for (int x = 52; x < wExpect; x++)
                                    for (int y = 4; y < 22; y++) {
                                        if ((iOn.getRGB(x, y) & 0xFFFFFF) < 0x909090) inkOn++;
                                        if ((iOff.getRGB(x, y) & 0xFFFFFF) < 0x909090) inkOff++;
                                    }
                                assert inkOn > 3 && inkOff > 3
                                        : "①b 两态文字都应固定居右, on=" + inkOn + " off=" + inkOff;
                            } finally {
                                org.swelement.core.theme.ThemeManager.setCurrent(savedFa);
                            }
                        } catch (Throwable t) { faErr[0] = t; }
                    }});
                } catch (Throwable t) { faErr[0] = t; } finally {
                    Animator.setAnimationsEnabled(prevFa);
                }
                if (faErr[0] != null) throw new RuntimeException(faErr[0]);
            }
            // ②b 内嵌文字（inlinePrompt，2026-12-06）：pref 回 48；文字画在轨道点内与
            //    滑块相反一侧（白墨）
            {
                AstSwitch inl = new AstSwitch();
                inl.setActiveText("开");
                inl.setInactiveText("关");
                inl.setInlinePrompt(true);
                assert inl.isInlinePrompt() : "②b setInlinePrompt 生效";
                assert inl.getPreferredSize().width == 48 : "②b 内嵌模式 pref 应 48, got "
                        + inl.getPreferredSize().width;
                boolean prevIa = Animator.isAnimationsEnabled();
                Animator.setAnimationsEnabled(false);
                final Throwable[] iaErr = {null};
                try {
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            String savedIa = inl.theme().getName();
                            try {
                                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                                inl.setSize(48, 26);
                                inl.setSelected(false);   // 关态：thumb 左，内嵌「关」在右侧带
                                java.awt.image.BufferedImage ii = inl.paintOverFill();
                                int wRight = 0;
                                for (int x = 28; x < 45; x++)
                                    for (int y = 6; y < 20; y++)
                                        if ((ii.getRGB(x, y) & 0xFFFFFF) >= 0xF8F8F8) wRight++;
                                assert wRight > 3 : "②b 关态内嵌文字应在右侧带, hits=" + wRight;
                                inl.setSelected(true);    // 开态：thumb 右，内嵌「开」在左侧带
                                java.awt.image.BufferedImage ii2 = inl.paintOverFill();
                                int wLeft = 0;
                                for (int x = 3; x < 20; x++)
                                    for (int y = 6; y < 20; y++)
                                        if ((ii2.getRGB(x, y) & 0xFFFFFF) >= 0xF8F8F8) wLeft++;
                                assert wLeft > 3 : "②b 开态内嵌文字应在左侧带, hits=" + wLeft;
                                inl.setInlinePrompt(false);
                            } finally {
                                org.swelement.core.theme.ThemeManager.setCurrent(savedIa);
                            }
                        } catch (Throwable t) { iaErr[0] = t; }
                    }});
                } catch (Throwable t) { iaErr[0] = t; } finally {
                    Animator.setAnimationsEnabled(prevIa);
                }
                if (iaErr[0] != null) throw new RuntimeException(iaErr[0]);
            }
            // ② 图标（离屏像素）：关态 inactiveIcon 在轨道右侧空白区绘出（白墨，thumb 在左不重叠）
            boolean prevIc = Animator.isAnimationsEnabled();
            Animator.setAnimationsEnabled(false);
            final Throwable[] icErr = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        AstSwitch ic = new AstSwitch();
                        ic.setSize(ic.getPreferredSize());
                        ic.setInactiveIcon(AstIcon.Type.BELL);
                        ic.anim.setProgress("slide", 0f);   // 关位：thumb 在左，图标带在右
                        java.awt.image.BufferedImage img = ic.paintOverFill();
                        int isz = Math.max(8, ic.getHeight() - 14);
                        int ix0 = 48 - isz - 5;
                        int whiteInk = 0;
                        for (int x = ix0; x < ix0 + isz; x++)
                            for (int y = 4; y < ic.getHeight() - 4; y++)   // 内带行：避开轨道圆角 AA 白底混入
                                if ((img.getRGB(x, y) & 0xFFFFFF) >= 0xF8F8F8) whiteInk++;
                        assert whiteInk > 5 : "② 关态内置图标应在右侧空白区绘出, hits=" + whiteInk;
                        ic.setInactiveIcon(null);
                        java.awt.image.BufferedImage img2 = ic.paintOverFill();
                        int whiteInk2 = 0;
                        for (int x = ix0; x < ix0 + isz; x++)
                            for (int y = 4; y < ic.getHeight() - 4; y++)
                                if ((img2.getRGB(x, y) & 0xFFFFFF) >= 0xF8F8F8) whiteInk2++;
                        assert whiteInk2 == 0 : "② 清除图标后右侧不得再有白墨, hits=" + whiteInk2;
                    } catch (Throwable t) { icErr[0] = t; }
                }});
            } catch (Throwable t) { icErr[0] = t; } finally {
                Animator.setAnimationsEnabled(prevIc);
            }
            if (icErr[0] != null) throw new RuntimeException(icErr[0]);
            // ③ 加载态：点击/键盘翻转全部阻止、滑块出现加载标记（disabledInk 深墨）、
            //    视觉向禁用淡出（类禁用区分——2026-12-06 二轮裁定）、程序 setSelected 不受限
            boolean prevLd = Animator.isAnimationsEnabled();
            Animator.setAnimationsEnabled(false);
            final AstSwitch ls = new AstSwitch();
            ls.setSize(ls.getPreferredSize());
            final Throwable[] ldErr = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        ls.setLoading(true);
                        assert ls.isLoading() : "③ setLoading(true) 生效";
                        int lw = ls.getWidth() - 2, lh = ls.getHeight() - 1;
                        int lKnob = lh - 4, lMaxX = lw - lKnob - 3;
                        int lMy = lh / 2;
                        int lRight = Math.min(ls.getWidth() - 2, lMaxX + lKnob / 2 + 6);
                        long lNow = System.currentTimeMillis();
                        ls.dispatchEvent(new MouseEvent(ls, MouseEvent.MOUSE_PRESSED, lNow, 0, lRight, lMy, 1, false, MouseEvent.BUTTON1));
                        ls.dispatchEvent(new MouseEvent(ls, MouseEvent.MOUSE_RELEASED, lNow, 0, lRight, lMy, 1, false, MouseEvent.BUTTON1));
                        assert !ls.isSelected() : "③ 加载态点击不得翻转";
                        ls.doClick();
                        assert !ls.isSelected() : "③ 加载态 doClick 不得翻转";
                        // 加载标记像素：thumb 区（左侧）出现 disabledInk 深墨（变暗滑块上的旋转标记）
                        java.awt.image.BufferedImage lImg = ls.paintOverFill();
                        int mark = 0;
                        for (int x = 4; x < 21; x++)
                            for (int y = 4; y < 21; y++)
                                if ((lImg.getRGB(x, y) & 0xFFFFFF) < 0xC0C0C0) mark++;
                        assert mark > 4 : "③ 加载标记应在滑块上绘出（disabledInk 墨系）, hits=" + mark;
                        // 类禁用区分：加载态轨道向 disabledInk 淡出，与正常开关轨道有像素差
                        AstSwitch nl2 = new AstSwitch();
                        nl2.setSize(nl2.getPreferredSize());
                        java.awt.image.BufferedImage nImg = nl2.paintOverFill();
                        int tDiff = chDiff(new Color(lImg.getRGB(44, 13)), new Color(nImg.getRGB(44, 13)));
                        assert tDiff >= 6 : "③ 加载态轨道应向禁用淡出（与正常开关有区分）, diff=" + tDiff;
                        ls.setSelected(true);
                        assert ls.isSelected() : "③ 程序 setSelected 不受加载约束";
                        ls.setLoading(false);
                        ls.doClick();
                        assert !ls.isSelected() : "③ 解除加载后 doClick 恢复翻转";
                    } catch (Throwable t) { ldErr[0] = t; }
                }});
            } catch (Throwable t) { ldErr[0] = t; } finally {
                Animator.setAnimationsEnabled(prevLd);
            }
            if (ldErr[0] != null) throw new RuntimeException(ldErr[0]);
            // ③c 加载标记旋转（2026-12-06 二轮裁定）：动画启用下 loadSpin 循环推进 loadAngle
            //（循环模式按 perf-idle 门控只在宿主可显示时 tick——ls 须挂真实窗口）
            boolean prevRot = Animator.isAnimationsEnabled();
            Animator.setAnimationsEnabled(true);
            final float[] a0 = {0f};
            final float[] a1 = {0f};
            final Throwable[] rotErr = {null};
            final JFrame[] rotHolder = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JFrame rjf = new JFrame("AstSwitch spin SC");
                        rotHolder[0] = rjf;
                        rjf.getContentPane().setLayout(new FlowLayout());
                        rjf.getContentPane().add(ls);
                        rjf.pack();
                        rjf.setVisible(true);
                        ls.setLoading(true);
                        a0[0] = ls.loadAngle;
                    } catch (Throwable t) { rotErr[0] = t; }
                }});
                if (rotErr[0] == null) {
                    Thread.sleep(300);
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() { a1[0] = ls.loadAngle; }});
                    assert Math.abs(a1[0] - a0[0]) > 0.05f
                            : "③c 加载标记应随时间旋转, a0=" + a0[0] + " a1=" + a1[0];
                }
            } catch (Throwable t) { rotErr[0] = t; } finally {
                try {
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        ls.setLoading(false);
                        if (rotHolder[0] != null) { rotHolder[0].dispose(); rotHolder[0] = null; }
                    }});
                } catch (Throwable ignored) { /* 不掩盖原始断言 */ }
                Animator.setAnimationsEnabled(prevRot);
            }
            if (rotErr[0] != null) throw new RuntimeException(rotErr[0]);
        }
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
                // 2026-11-28 裁定修订：开态轨道 = primary 原色（白滑块走「实心填充白字豁免」），
                // 契约从 ≥3:1 对比断言改为原色等值断言（防派生回潮再压暗）
                assert trackOn().getRGB() == theme().getPrimary().getRGB()
                        : tn + " 开态轨道应为 primary 原色（提亮裁定）, got " + trackOn();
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
                        // 3) hover 零视觉变化（2026-12-06 用户裁定，hover 1px 描边已移除）：
                        //    合成进入事件驱动 hover=1（基类通道保留）后画面与基线逐位一致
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
                        for (int px = 0; px < hn.getWidth(); px++) {
                            assert hn.getRGB(px, 13) == hb.getRGB(px, 13)
                                    : "hover 不得产生任何像素变化 @x=" + px
                                      + " hover=" + new Color(hn.getRGB(px, 13))
                                      + " baseline=" + new Color(hb.getRGB(px, 13));
                        }
                        // 4) 聚焦零视觉变化（2026-11-28 用户裁定：开关不需要聚焦变化）：
                        //    同一悬停实例上 focus 进度置 1 后与仅悬停画面逐位一致（原 1.5px 焦点描边已移除）
                        hs.anim.setProgress(AnimationManager.FOCUS, 1f);
                        java.awt.image.BufferedImage hf = hs.paintOverFill();
                        for (int fx = 0; fx < hf.getWidth(); fx++) {
                            if (hf.getRGB(fx, 13) != hn.getRGB(fx, 13)) {
                                throw new AssertionError("聚焦不得产生任何像素变化 @x=" + fx
                                        + " hover+focus=" + new Color(hf.getRGB(fx, 13))
                                        + " hoverOnly=" + new Color(hn.getRGB(fx, 13)));
                            }
                        }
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
        // hover 描边移除（2026-12-06 用户裁定）——原「hover 墨对 fillBlank ≥3.0」矩阵随之废弃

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

            // ③ 键盘路：Space 绑定动作直驱（W12-T1 assertKeyBindingThenFire 先例，不依赖焦点派发）→ 不翻转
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
                            // 聚焦零视觉变化（2026-11-28 用户裁定）：focus=1 与基线逐位一致
                            //（原断言"聚焦后轨道左沿像素必须变化"随 1.5px 焦点描边移除而反转）
                            for (int sx = 0; sx < s1.getWidth(); sx++) {
                                assert s1.getRGB(sx, 11) == s0[0].getRGB(sx, 11)
                                        : "聚焦不得产生任何像素变化 @x=" + sx
                                        + " focus=" + new Color(s1.getRGB(sx, 11))
                                        + " baseline=" + new Color(s0[0].getRGB(sx, 11));
                            }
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
