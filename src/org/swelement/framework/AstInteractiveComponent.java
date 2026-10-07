package org.swelement.framework;

import org.swelement.core.AnimationManager;
import org.swelement.core.Easing;

import java.awt.Cursor;
import java.awt.ItemSelectable;
import java.awt.event.*;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.EventListenerList;

/**
 * 交互组件基类。
 * <p>
 * 继承自 {@link AstAbstractComponent}，自动管理三种标准交互状态：
 * <ul>
 *   <li>hover（悬停）— 鼠标进入/离开</li>
 *   <li>active（激活/按下）— 鼠标按下/释放</li>
 *   <li>focus（聚焦）— 键盘焦点获得/失去</li>
 * </ul>
 * <p>
 * 每种状态对应一个同名动画，状态切换时自动驱动动画过渡。
 * 子类可通过 {@link #hoverProgress()}、{@link #activeProgress()}、{@link #focusProgress()}
 * 获取当前动画进度，并在绘制时使用。
 * <p>
 * <b>perf2-lazy（2026-09-30）</b>：四通道中仅 HOVER 构造期注册；ACTIVE/FOCUS/SELECTED
 * 延迟到首次驱动点经 {@link #ensureChannel} 注册（未注册名 getProgress 恒 0f，与旧
 * 「已注册未驱动」的种子 0f 渲染一致，效果不变），构造期每组件省 3 个 Animator。
 * <p>
 * 仅在组件启用（isEnabled()）时响应交互事件。
 */
public abstract class AstInteractiveComponent extends AstAbstractComponent
        implements ItemSelectable {

    /** 键盘触发"激活"动作的标准 ActionMap 键 */
    public static final String ACTION_ACTIVATE = "swelement.activate";

    /** 是否处于悬停状态 */
    private boolean hovering = false;
    /** 是否处于按下状态 */
    private boolean pressing = false;
    /** 是否处于聚焦状态 */
    private boolean focused = false;
    /** 是否处于选中状态 */
    private boolean selected = false;
    /** sticky 行为：鼠标按下标记（按下后移出再释放仍切换） */
    private boolean pressStarted = false;
    /** 选中状态监听器列表 */
    private final EventListenerList itemListenerList = new EventListenerList();

    /**
     * 初始化交互组件：注册标准动画、安装事件监听、启用键盘可达性、设置手型光标。
     * <p>
     * perf2-lazy（2026-09-30）：仅 HOVER 保持构造期注册——它是事实上最高频通道（收益小），
     * 且 {@code AstAbstractComponent.selfCheckRemoveNotify} 以 {@code anim.has(HOVER)} /
     * {@code get(HOVER)} 锚定「注册不因移出显示层级而丢」的生命周期契约。ACTIVE / FOCUS /
     * SELECTED 改为<b>首次驱动点注册</b>（{@link #ensureChannel}）：未注册名 getProgress
     * 返回 0f，与旧「构造期注册、从未驱动」的种子进度 0f 渲染完全一致，效果不变；21 个交互
     * 组件子类每个构造期少付 3 个 Animator（≈80B/个 + 匿名监听 + HashMap 节点 + Float 盒）。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // 注册悬停动画（唯一构造期注册的标准通道，见方法 javadoc 论证）
        anim.register(AnimationManager.HOVER, theme().getAnimFast(), Easing::easeInOut);
        // 安装事件监听
        installInteractionListeners();
        // 键盘可达性：企业应用硬需求，所有交互组件默认可聚焦且可用键盘激活
        installKeyboardSupport();
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    // ==================== 惰性通道注册（perf2-lazy） ====================

    /**
     * 确保交互状态通道已注册（perf2-lazy：ACTIVE/FOCUS/SELECTED 首次驱动点注册）。
     * <p>
     * <b>效果不变论证</b>：AnimationManager 对未注册名 getProgress 返回 0f，与旧实现
     * 「构造期注册、从未驱动」的种子进度 0f 渲染完全一致；本方法在首次 start/go 前补注册，
     * {@code register} 的同名覆盖语义（停旧 Animator、<b>保留同名进度</b>、清连续性基线）
     * 保证补注册不产生任何进度跳变——补注册前进度映射若已有值（setProgress 写入），
     * 首次驱动从该值出发，与旧实现行为相同。已注册时为纯查询 no-op。
     * <p>
     * 时长取 {@code theme()} 当前档位：Theme 接口档位为常量默认（fast=150/base=220），
     * 全库无主题覆写，驱动期取值与旧构造期取值恒等。
     * <p>
     * protected 供子类直驱点接线（如 AstSwitch thumb 拖动直驱 ACTIVE）。
     *
     * @param name       通道名（AnimationManager.ACTIVE / FOCUS / SELECTED）
     * @param durationMs 动画时长（毫秒）
     */
    protected final void ensureChannel(String name, int durationMs) {
        if (!anim.has(name)) {
            anim.register(name, durationMs, Easing::easeInOut);
        }
    }

    /**
     * 惰性通道停止接线（perf2-lazy）：仅当进度非 0（停止确会产生 0 向过渡）时先补注册再停，
     * 避免 hover-only 常规路径（未按下即移出、未聚焦即禁用）把通道建起来，白费惰性。
     * <p>
     * 语义等价论证：进度为 0 且未注册时 stop 本就是 no-op（未驱动 + 进度 0 无过渡可播），
     * 与旧实现「已注册 + 未驱动 + 进度 0」的 stop 行为一致；进度非 0 时通道必已被驱动注册
     * （ensure 变 no-op），或进度经 setProgress 硬置（此时注册保留进度、清连续性基线，
     * stop 走 {@code go(p, 0)}——与旧实现 setProgress 后 stop 的分支完全相同）。
     *
     * @param name       通道名
     * @param durationMs 动画时长（毫秒）
     */
    private void stopChannel(String name, int durationMs) {
        if (anim.getProgress(name) != 0f) {
            ensureChannel(name, durationMs);
        }
        anim.stop(name);
    }

    // ==================== 键盘可达性 ====================

    /**
     * 安装键盘支持。
     * <p>
     * 启用焦点并将 Space / Enter 绑定到激活动作，使每个交互组件都能纯键盘操作。
     * 子类若需方向键导航，应重写 {@link #installArrowKeyBindings(InputMap)}。
     */
    private void installKeyboardSupport() {
        setFocusable(true);
        InputMap im = getInputMap(WHEN_FOCUSED);
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), ACTION_ACTIVATE);
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), ACTION_ACTIVATE);
        ActionMap am = getActionMap();
        am.put(ACTION_ACTIVATE, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                doClick();
            }
        });
        installArrowKeyBindings(im);
    }

    /**
     * 方向键绑定钩子，子类可重写以补充自身导航键。
     * <p>
     * 默认不绑定任何方向键。Slider、Tabs、Menu、Table 等组件应重写此方法。
     *
     * @param im 组件的 WHEN_FOCUSED InputMap
     */
    protected void installArrowKeyBindings(InputMap im) { }

    /**
     * 以编程方式触发一次点击，等价于用户按下并释放该组件。
     * <p>
     * 键盘激活（Space / Enter）与自动化测试均可调用此方法。
     * 组件禁用时为空操作。
     */
    public void doClick() {
        if (!isEnabled()) return;
        // 短暂的按下视觉反馈
        pressing = true;
        ensureChannel(AnimationManager.ACTIVE, theme().getAnimFast());   // perf2-lazy：首驱点注册
        anim.start(AnimationManager.ACTIVE);
        onActiveChanged(true);
        performAction();
        pressing = false;
        stopChannel(AnimationManager.ACTIVE, theme().getAnimFast());
        onActiveChanged(false);
        repaint();
    }

    /**
     * 执行一次动作：切换模式下翻转选中状态，并触发动作钩子。
     * <p>
     * 鼠标释放与键盘激活共用此路径，保证两种输入方式行为一致。
     */
    private void performAction() {
        if (isToggleMode()) {
            setSelected(!selected);
        }
        onActionPerformed();
    }

    /**
     * 安装交互事件监听器（鼠标、焦点）。
     * <p>
     * 注册匿名 {@link MouseAdapter} 和 {@link FocusAdapter}，分别驱动：
     * <ul>
     *   <li>hover 状态 — 鼠标进入/离开时启动/停止 hover 动画</li>
     *   <li>active 状态 — 鼠标按下/释放时启动/停止 active 动画，并触发 sticky 行为</li>
     *   <li>focus 状态 — 焦点获得/失去时启动/停止 focus 动画</li>
     * </ul>
     * 所有事件在组件禁用（!isEnabled()）时均为空操作。
     */
    private void installInteractionListeners() {
        // 鼠标监听：驱动 hover 和 active 状态
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!isEnabled()) return;
                hovering = true;
                anim.start(AnimationManager.HOVER);
                onHoverChanged(true);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!isEnabled()) return;
                hovering = false;
                pressing = false;
                anim.stop(AnimationManager.HOVER);
                stopChannel(AnimationManager.ACTIVE, theme().getAnimFast());   // perf2-lazy
                onHoverChanged(false);
                onActiveChanged(false);
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (!isEnabled()) return;
                if (SwingUtilities.isLeftMouseButton(e)) {
                    pressing = true;
                    pressStarted = true;
                    ensureChannel(AnimationManager.ACTIVE, theme().getAnimFast());   // perf2-lazy：首驱点注册
                    anim.start(AnimationManager.ACTIVE);
                    onActiveChanged(true);
                    // 请求焦点
                    requestFocusInWindow();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (!isEnabled()) return;
                if (pressing) {
                    pressing = false;
                    stopChannel(AnimationManager.ACTIVE, theme().getAnimFast());   // perf2-lazy
                    onActiveChanged(false);
                }
                // sticky 行为：只要 pressStarted 为 true，释放时切换选中状态（仅切换模式下）
                if (pressStarted) {
                    pressStarted = false;
                    performAction();
                }
            }
        });

        // 焦点监听：驱动 focus 状态
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                if (!isEnabled()) return;
                focused = true;
                ensureChannel(AnimationManager.FOCUS, theme().getAnimBase());   // perf2-lazy：首驱点注册
                anim.start(AnimationManager.FOCUS);
                onFocusChanged(true);
            }

            @Override
            public void focusLost(FocusEvent e) {
                if (!isEnabled()) return;
                focused = false;
                stopChannel(AnimationManager.FOCUS, theme().getAnimBase());   // perf2-lazy
                onFocusChanged(false);
            }
        });
    }

    // ==================== 便捷进度获取 ====================

    /**
     * 获取悬停动画当前进度。
     *
     * @return 进度值 [0, 1]
     */
    protected float hoverProgress() {
        return anim.getProgress(AnimationManager.HOVER);
    }

    /**
     * 获取激活动画当前进度。
     *
     * @return 进度值 [0, 1]
     */
    protected float activeProgress() {
        return anim.getProgress(AnimationManager.ACTIVE);
    }

    /**
     * 获取聚焦动画当前进度。
     *
     * @return 进度值 [0, 1]
     */
    protected float focusProgress() {
        return anim.getProgress(AnimationManager.FOCUS);
    }

    /**
     * 获取选中动画当前进度。
     *
     * @return 进度值 [0, 1]
     */
    protected float selectedProgress() {
        return anim.getProgress(AnimationManager.SELECTED);
    }

    // ==================== 状态查询 ====================

    /**
     * 查询是否处于悬停状态。
     *
     * @return true 表示悬停中
     */
    protected boolean isHovering() {
        return hovering;
    }

    /**
     * 查询是否处于按下状态。
     *
     * @return true 表示按下中
     */
    protected boolean isPressing() {
        return pressing;
    }

    /**
     * 查询是否处于聚焦状态。
     * 方法名避免与 JComponent 的 isFocused() 冲突。
     *
     * @return true 表示聚焦中
     */
    protected boolean isFocusedFlag() {
        return focused;
    }

    /**
     * 查询是否处于选中状态。
     *
     * @return true 表示选中
     */
    public boolean isSelected() {
        return selected;
    }

    /** 出层复位布尔交互态（批二十一复审遗留小项）：基类 removeNotify 已复位动画进度，
     *  但 hovering/pressing 布尔与进度是两条状态——不复位则悬停中摘层的组件 re-add 后
     *  isHovering()==true 而进度为 0（状态与视觉背离）。 */
    @Override
    public void removeNotify() {
        hovering = false;
        pressing = false;
        super.removeNotify();
    }

    /**
     * 设置选中状态。
     * <p>
     * 状态变化时触发选中动画和 ItemListener 通知。
     *
     * @param selected true 选中，false 取消选中
     */
    public void setSelected(boolean selected) {
        if (this.selected == selected) return;
        boolean old = this.selected;
        this.selected = selected;
        ensureChannel(AnimationManager.SELECTED, theme().getAnimBase());   // perf2-lazy：首驱点注册
        anim.go(AnimationManager.SELECTED, old ? 1f : 0f, selected ? 1f : 0f);
        fireItemStateChanged(selected);
        onSelectedChanged(selected);
    }

    // ==================== 状态变更钩子 ====================

    /**
     * 悬停状态变更钩子，子类可重写。
     *
     * @param hovering true 表示进入悬停，false 表示离开悬停
     */
    protected void onHoverChanged(boolean hovering) {}

    /**
     * 激活状态变更钩子，子类可重写。
     *
     * @param active true 表示进入激活（按下），false 表示退出激活
     */
    protected void onActiveChanged(boolean active) {}

    /**
     * 聚焦状态变更钩子，子类可重写。
     *
     * @param focused true 表示获得焦点，false 表示失去焦点
     */
    protected void onFocusChanged(boolean focused) {}

    /**
     * 选中状态变更钩子，子类可重写。
     *
     * @param selected true 表示选中，false 表示取消选中
     */
    protected void onSelectedChanged(boolean selected) {}

    /**
     * 是否为切换模式。
     * <p>
     * 切换模式下，鼠标点击会自动切换选中状态（如 Switch、Checkbox、Radio）。
     * 非切换模式下，点击仅触发动作事件，不改变选中状态（如 Button）。
     *
     * @return true 表示切换模式，false 表示动作模式
     */
    protected boolean isToggleMode() {
        return true;
    }

    /**
     * 动作触发钩子，子类可重写。
     * <p>
     * 每次鼠标按下并释放（完成一次点击）时调用，无论是否为切换模式。
     */
    protected void onActionPerformed() {}

    // ==================== 选中状态监听器 ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public Object[] getSelectedObjects() {
        if (selected) {
            return new Object[] { this };
        }
        return null;
    }

    /**
     * 添加选中状态变更监听器。
     *
     * @param l 监听器
     */
    @Override
    public void addItemListener(ItemListener l) {
        itemListenerList.add(ItemListener.class, l);
    }

    /**
     * 移除选中状态变更监听器。
     *
     * @param l 监听器
     */
    @Override
    public void removeItemListener(ItemListener l) {
        itemListenerList.remove(ItemListener.class, l);
    }

    /**
     * 触发选中状态变更事件。
     *
     * @param selected 当前选中状态
     */
    protected void fireItemStateChanged(boolean selected) {
        ItemEvent e = new ItemEvent(this, ItemEvent.ITEM_STATE_CHANGED, this,
                selected ? ItemEvent.SELECTED : ItemEvent.DESELECTED);
        for (ItemListener l : itemListenerList.getListeners(ItemListener.class)) {
            l.itemStateChanged(e);
        }
    }

    // ==================== 惰性注册内存自检辅助（perf2-lazy） ====================

    /**
     * 读取管理器的已注册通道数（自检内存口径）。
     * <p>AnimationManager#registeredCount 为 core 包私有自检口径；framework/ui 包的
     * selfCheck 经反射取数（构造 N 个组件后断言总数 == N×基座通道数）。反射失败直接抛
     * RuntimeException（自检环境无安全管理器，setAccessible 恒可用）。
     *
     * @param mgr 目标管理器
     * @return 已注册通道数
     */
    protected static int registeredAnimators(AnimationManager mgr) {
        try {
            java.lang.reflect.Method m = AnimationManager.class.getDeclaredMethod("registeredCount");
            m.setAccessible(true);
            return (Integer) m.invoke(mgr);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("registeredCount 反射读取失败", e);
        }
    }

    // ==================== 禁用态处理 ====================

    /**
     * 设置组件启用状态。
     * <p>
     * 禁用时重置所有交互状态并停止对应动画，确保组件回到初始视觉状态。
     *
     * @param enabled true 启用，false 禁用
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            hovering = false;
            pressing = false;
            focused = false;
            pressStarted = false;
            anim.stop(AnimationManager.HOVER);
            // perf2-lazy：三惰性通道经 stopChannel 接线（进度为 0 时不建通道，语义等价论证见该方法）
            stopChannel(AnimationManager.ACTIVE, theme().getAnimFast());
            stopChannel(AnimationManager.FOCUS, theme().getAnimBase());
            stopChannel(AnimationManager.SELECTED, theme().getAnimBase());
        }
    }

    // ==================== 键盘可达性自检 ====================

    /**
     * 键盘可达性断言（结构 + 行为）。
     * <p>
     * 每个交互组件的 selfCheck() 都应调用此方法，<b>传入被测组件实例本身</b>（不要传 selfCheck
     * 的宿主实例，因为基类方法以 selfCheck 调用者为 this，会做错对象上的 doClick）。
     * <p>
     * 除校验可聚焦与键绑定外，对切换模式组件还会真实调用 {@link #doClick()} 验证动作路径
     * 被触发，避免断言停留在"字段存在"层面而实际功能失效。
     *
     * @param target 被测组件实例（一般为 selfCheck 内的测试变量）
     * @param where  组件名，用于断言失败信息定位
     */
    protected void assertKeyboardAccessible(AstInteractiveComponent target, String where) {
        assert target.isFocusable() : "[KEYBOARD FAIL " + where + "] 交互组件必须可聚焦";
        InputMap im = target.getInputMap(WHEN_FOCUSED);
        assert im != null : "[KEYBOARD FAIL " + where + "] 缺少 WHEN_FOCUSED InputMap";
        assert im.get(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0)) != null
                : "[KEYBOARD FAIL " + where + "] 未绑定 Space 激活";
        assert im.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)) != null
                : "[KEYBOARD FAIL " + where + "] 未绑定 Enter 激活";
        assert target.getActionMap().get(ACTION_ACTIVATE) != null
                : "[KEYBOARD FAIL " + where + "] 缺少激活动作";

        // 行为级断言：切换模式组件必须能通过键盘真正改变状态
        if (target.isToggleMode()) {
            boolean before = target.isSelected();
            target.doClick();
            assert target.isSelected() != before
                    : "[KEYBOARD FAIL " + where + "] doClick() 未切换选中状态，键盘激活未走真实动作路径";
            target.doClick();
            assert target.isSelected() == before
                    : "[KEYBOARD FAIL " + where + "] 二次 doClick() 未复位选中状态";
        }
    }

    /**
     * 断言 doClick() 能触发目标组件的动作钩子。
     * <p>
     * 非切换模式组件（如 Button）用此方法：传入目标组件与计数器，
     * doClick() 后计数器应当递增。
     *
     * @param target     被测组件实例
     * @param where      组件名
     * @param actionFire 由目标组件动作钩子递增的计数器
     */
    protected void assertDoClickFiresAction(AstInteractiveComponent target, String where, int[] actionFire) {
        assert target.isFocusable() : "[KEYBOARD FAIL " + where + "] 交互组件必须可聚焦";
        InputMap im = target.getInputMap(WHEN_FOCUSED);
        assert im != null
                && im.get(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0)) != null
                && im.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)) != null
                : "[KEYBOARD FAIL " + where + "] 缺少 Space/Enter 激活绑定";
        int before = actionFire[0];
        target.doClick();
        assert actionFire[0] > before
                : "[KEYBOARD FAIL " + where + "] doClick() 未触发动作钩子，键盘激活无效";
    }
}
