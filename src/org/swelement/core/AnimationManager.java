package org.swelement.core;

import javax.swing.JComponent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 动画管理器，统一管理组件的所有命名动画。
 * <p>
 * 每个组件持有一个 AnimationManager 实例，通过名称注册和控制多个动画。
 * 所有动画更新都会触发所属组件的 repaint()。
 * <p>
 * perf2-lazy（2026-09-30）：三集合（animations/progress/driven）延迟到首次
 * {@link #register} 分配——未注册前 get/has/getProgress 走「未注册」分支（get=null、
 * has=false、getProgress=0f），与旧空集合语义逐位一致；配合通道级惰性注册
 * （见 AstInteractiveComponent#ensureChannel），纯展示组件零动画常驻、交互组件
 * 构造期只付基座通道。
 */
public class AnimationManager {
    /** 悬停动画名称常量 */
    public static final String HOVER = "hover";
    /** 聚焦动画名称常量 */
    public static final String FOCUS = "focus";
    /** 激活动画名称常量 */
    public static final String ACTIVE = "active";
    /** 按下动画名称常量 */
    public static final String PRESS = "press";
    /** 打开动画名称常量 */
    public static final String OPEN = "open";
    /** 关闭动画名称常量 */
    public static final String CLOSE = "close";
    /** 选中动画名称常量 */
    public static final String SELECTED = "selected";

    private final JComponent owner;
    /**
     * 已注册动画（name → Animator）。perf2-lazy：null = 从未 register 过——延迟到
     * 首次 register 按需分配，纯展示组件（图表/表格等从不注册通道）常驻省 3 个空 HashMap
     * （≈48B×3）；所有读接口对 null 走「未注册」分支，语义与空集合逐位一致。
     */
    private Map<String, Animator> animations;
    /**
     * 动画进度（name → 当前进度）。null = 从未写入。perf2-lazy 惰性分配同 {@link #animations}；
     * 未注册名的 getProgress 恒返回 0f——与「已注册未驱动」的种子 0f（register 时
     * {@code progress.put(name, 0f)}）渲染完全一致，是通道级惰性注册效果不变的论证基础。
     */
    private Map<String, Float> progress;
    /** 已被驱动过（监听器已输出过帧）的动画名：有连续性，start/stop 走 playTo 续接。
     *  perf2-lazy：null = 从未 register，惰性分配同上。 */
    private Set<String> driven;
    private boolean disposed;

    /**
     * 创建动画管理器。
     * <p>perf2-lazy：不再预分配任何集合——animations/progress/driven 三集合延迟到首次
     * {@link #register} 时一并分配；分配前 get/has/getProgress 呈「未注册」语义（get 返回
     * null、has 返回 false、getProgress 返回 0f），与旧实现空集合上的返回值逐位相同，
     * 语义零变化。
     *
     * @param owner 所属组件，不能为 null
     * @throws IllegalArgumentException 如果 owner 为 null
     */
    public AnimationManager(JComponent owner) {
        if (owner == null) {
            throw new IllegalArgumentException("owner cannot be null");
        }
        this.owner = owner;
        this.animations = null;
        this.progress = null;
        this.driven = null;
        this.disposed = false;
    }

    /**
     * 注册命名动画，返回创建的 Animator。
     * <p>
     * 动画回调会自动更新进度映射并触发 owner.repaint()。
     * 如果名称已存在，将覆盖原有动画。
     * <p>名称已存在时：停止旧 Animator（含从共享时钟注销）并替换，保留同名进度值，重置该名称的连续性基线（下次 start 视为首次驱动）。
     * <p>
     * 创建的 Animator 装配可见性门控（perf-idle ④）：{@code showingGate = owner::isShowing}——
     * 宿主不在显示中（隐藏卡页/最小化窗口/打包未显示窗口，未触发 removeNotify）时共享时钟
     * 跳过其<b>循环动画</b>（goLoop）的帧，空闲 CPU 回收核心；一次性动画不门控（onComplete
     * 携带可观察副作用且自释放，行为逐位不变——AstTag 反例与完整论证见
     * {@link Animator#showingGate}）。
     *
     * @param name       动画名称
     * @param durationMs 动画持续时间（毫秒）
     * @param easing     缓动函数
     * @return 创建的 Animator 实例
     */
    public Animator register(final String name, int durationMs, Easing easing) {
        checkDisposed();
        // perf2-lazy：首次 register 时按需分配。三集合各自独立判空——setProgress 可能已
        // 单独分配 progress（非零写入），此处不得整组重建丢弃既有进度。
        if (animations == null) {
            animations = new HashMap<String, Animator>();
        }
        if (progress == null) {
            progress = new HashMap<String, Float>();
        }
        if (driven == null) {
            driven = new HashSet<String>();
        }
        Animator anim = new Animator(durationMs, easing, new Animator.Listener() {
            public void update(float value) {
                driven.add(name);
                progress.put(name, value);
                owner.repaint();
            }
        });
        anim.showingGate = owner::isShowing;   // perf-idle ④：循环动画在隐藏宿主上不再逐帧驱动
        Animator old = animations.put(name, anim);
        if (old != null) {
            old.stop(); // 覆盖时停掉旧动画器，避免其残帧继续污染同名进度
        }
        driven.remove(name); // 新动画器尚未驱动，无连续性
        if (!progress.containsKey(name)) {
            progress.put(name, 0f);
        }
        return anim;
    }

    /**
     * 获取指定名称的动画器。
     *
     * @param name 动画名称
     * @return 动画器实例，未注册返回 null
     */
    public Animator get(String name) {
        return animations != null ? animations.get(name) : null;
    }

    /**
     * 获取指定动画的当前进度值。
     *
     * @param name 动画名称
     * @return 进度值 [0, 1]，未注册返回 0
     */
    public float getProgress(String name) {
        if (progress == null) return 0f;   // perf2-lazy：未分配 = 未注册，与空集合返回值一致
        Float p = progress.get(name);
        return p != null ? p : 0f;
    }

    /**
     * 判断是否存在指定名称的动画。
     *
     * @param name 动画名称
     * @return true 表示已注册
     */
    public boolean has(String name) {
        return animations != null && animations.containsKey(name);
    }

    /**
     * 驱动动画续接到 1（进入状态，可中断重定目标）。
     * 动画已被驱动过时，从当前进度出发续接过渡到 1，时长按剩余路程缩放，
     * 速度连续、画面无跳变；从未驱动过时，从当前进度开始一次完整过渡。
     *
     * @param name 动画名称
     */
    public void start(String name) {
        checkDisposed();
        Animator anim = animations != null ? animations.get(name) : null;
        if (anim == null) return;
        if (driven.contains(name)) {
            anim.playTo(1f);
        } else {
            anim.go(getProgress(name), 1f);
        }
    }

    /**
     * 驱动动画续接到 0（退出状态，可中断重定目标）。
     * 动画已被驱动过时，从当前进度出发续接过渡到 0，时长按剩余路程缩放，
     * 速度连续、画面无跳变；从未驱动过且进度非零时，从当前进度开始一次完整过渡。
     *
     * @param name 动画名称
     */
    public void stop(String name) {
        Animator anim = animations != null ? animations.get(name) : null;
        if (anim == null) return;
        if (driven.contains(name)) {
            anim.playTo(0f);
        } else if (getProgress(name) > 0f) {
            anim.go(getProgress(name), 0f);
        }
        // 未驱动且进度为 0：本就停在 0，无需动画
    }

    /**
     * 驱动动画从 from 到 to。
     *
     * @param name 动画名称
     * @param from 起始值
     * @param to   结束值
     */
    public void go(String name, float from, float to) {
        checkDisposed();
        Animator anim = animations != null ? animations.get(name) : null;
        if (anim != null) {
            anim.go(from, to);
        }
    }

    /**
     * 中断续接：从当前进度过渡到 target（{@link Animator#playTo} 语义）。
     * <p>与 {@link #go(String, float, float)}（从头重放）相对——状态类动画
     * （hover/focus 等）应使用本方法，满足动效规范"禁止闪回重播"。
     * <p>动画已被驱动过（监听器输出过帧）时走 {@link Animator#playTo} 从当前值续接；
     * 否则（从未驱动，含 {@link #setProgress} 硬重置后）从管理器记录的当前进度起一次
     * 完整过渡——与 {@link #start}/{@link #stop} 的连续性判定一致，避免 Animator 内部
     * lastValue（NaN 或旧值）与进度映射脱节后续接起点错误。
     * 未注册名称安全跳过。
     *
     * @param name   动画名称
     * @param target 目标进度
     */
    public void goTo(String name, float target) {
        Animator anim = animations != null ? animations.get(name) : null;
        if (anim == null) return;
        if (driven.contains(name)) {
            anim.playTo(target);
        } else {
            anim.go(getProgress(name), target);
        }
    }

    /**
     * 立即设置进度（不带动画，停止当前动画）。
     * 值会自动钳制到 [0, 1] 范围。
     * <p>perf2-lazy 惰性集合下的写时分配语义（与旧实现逐位等价的论证）：进度映射为 null
     * 且写入值为 0 时<b>跳过写入</b>——getProgress 对缺失名本就返回 0f，可观察行为不变，
     * 且 removeNotify 对未注册名的 0 复位（图表等纯展示组件的常态路径）不再触发集合分配；
     * 写入值非 0 时按需分配进度映射并写入（自检的确定性跳动画路径
     * {@code setProgress(FOCUS, 1f)} 依赖此读回语义），不注册 Animator——注册计数不变。
     *
     * @param name  动画名称
     * @param value 进度值
     */
    public void setProgress(String name, float value) {
        float clamped = Math.max(0f, Math.min(1f, value));
        Animator anim = animations != null ? animations.get(name) : null;
        if (anim != null) {
            anim.stop();
        }
        if (driven != null) {
            driven.remove(name); // 位置被硬重置，旧续接基线作废，下次 start/stop 从新进度起全程过渡
        }
        if (clamped != 0f || progress != null) {
            if (progress == null) {
                progress = new HashMap<String, Float>();   // perf2-lazy：非零写入按需分配
            }
            progress.put(name, clamped);
        }
        owner.repaint();
    }

    /**
     * 停止所有动画。（perf2-lazy：未分配集合时为 no-op——无动画可停，语义一致。）
     */
    public void stopAll() {
        if (animations == null) return;
        for (Animator anim : animations.values()) {
            anim.stop();
        }
    }

    /**
     * 销毁：停止所有动画并清空资源。
     * 调用后所有动画被清除，getProgress 返回 0。
     * <p>perf2-lazy：清空改为置 null（比旧空集合再省 3 个空 HashMap 壳）。
     */
    public void dispose() {
        stopAll();
        animations = null;
        progress = null;
        driven = null;
        disposed = true;
    }

    /**
     * 已注册动画通道数（perf2-lazy 自检口径，包私有）。
     * <p>供构造期内存断言：N 个交互组件构造后总数应为 N×基座通道数（标准通道仅 HOVER，
     * 各组件另有自有构造期通道，如 AstButton 的 load）；未分配集合返回 0。
     *
     * @return 已注册通道数
     */
    int registeredCount() {
        return animations != null ? animations.size() : 0;
    }

    /** dispose 后调用即抛（销毁语义落地——原 disposed 标志只写不读，审核指出的静默失效）。 */
    private void checkDisposed() {
        if (disposed) throw new IllegalStateException("AnimationManager disposed");
    }

    // === 自检 ===

    /**
     * 自检方法，验证 AnimationManager 的各项功能。
     * 仅在 -ea 开启时生效。
     */
    static void selfCheck() {
        // 注：mgr/mgr2/mgr3 的宿主刻意保持游离——perf-idle ④ 门控只作用于循环模式（goLoop）
        // 动画，一次性动画（go/playTo）不门控，下方推进类断言语义不变、无需真实窗口。
        JComponent comp = new javax.swing.JPanel();
        AnimationManager mgr = new AnimationManager(comp);

        // 基本操作：register / has / get / getProgress
        assert !mgr.has("test") : "should not have unregistered animation";
        assert mgr.get("test") == null : "get should return null for unregistered";
        assert mgr.getProgress("test") == 0f : "getProgress should return 0 for unregistered";

        Animator anim = mgr.register("test", 200, Easing::linear);
        assert anim != null : "register should return Animator";
        assert mgr.has("test") : "should have registered animation";
        assert mgr.get("test") == anim : "get should return registered Animator";
        assert mgr.getProgress("test") == 0f : "initial progress should be 0";

        // setProgress 立即生效
        mgr.setProgress("test", 0.5f);
        assert mgr.getProgress("test") == 0.5f : "setProgress should take effect immediately";

        // setProgress 钳制 [0,1]
        mgr.setProgress("test", -0.5f);
        assert mgr.getProgress("test") == 0f : "setProgress should clamp to 0";
        mgr.setProgress("test", 1.5f);
        assert mgr.getProgress("test") == 1f : "setProgress should clamp to 1";

        // 注册多个动画
        mgr.register("hover", 150, Easing::easeOut);
        mgr.register("focus", 100, Easing::easeInOut);
        assert mgr.has("hover") : "should have hover";
        assert mgr.has("focus") : "should have focus";
        assert mgr.has("test") : "should still have test";

        // stopAll 停止所有
        mgr.setProgress("hover", 0.8f);
        mgr.setProgress("focus", 0.6f);
        mgr.stopAll();
        // stopAll 只停止动画，不改变进度值
        assert mgr.getProgress("hover") == 0.8f : "stopAll should not change progress";
        assert mgr.getProgress("focus") == 0.6f : "stopAll should not change progress";

        // dispose 清除所有
        mgr.dispose();
        assert !mgr.has("test") : "dispose should clear test";
        assert !mgr.has("hover") : "dispose should clear hover";
        assert !mgr.has("focus") : "dispose should clear focus";
        assert mgr.getProgress("test") == 0f : "getProgress should return 0 after dispose";
        // dispose 后调用抛 ISE（销毁语义落地）
        boolean disThrew = false;
        try { mgr.start("test"); } catch (IllegalStateException e) { disThrew = true; }
        assert disThrew : "dispose 后 start 应抛 IllegalStateException";
        disThrew = false;
        try { mgr.go("test", 0f, 1f); } catch (IllegalStateException e) { disThrew = true; }
        assert disThrew : "dispose 后 go 应抛 IllegalStateException";

        // null owner 抛 IllegalArgumentException
        try {
            new AnimationManager(null);
            assert false : "should have thrown IllegalArgumentException for null owner";
        } catch (IllegalArgumentException expected) {
            // ok
        }

        // ---- perf2-lazy：三集合惰性分配——未 register 前全部接口走「未注册」分支（语义零变化）----
        AnimationManager lazy = new AnimationManager(comp);
        assert lazy.registeredCount() == 0 : "未 register 前注册计数应为 0";
        assert !lazy.has("x") : "惰性集合：未注册名 has=false";
        assert lazy.get("x") == null : "惰性集合：未注册名 get=null";
        assert lazy.getProgress("x") == 0f
                : "惰性集合：未注册名进度=0（与已注册未驱动的种子 0f 渲染一致）";
        lazy.start("x"); lazy.stop("x"); lazy.go("x", 0f, 1f); lazy.goTo("x", 1f);   // 未注册安全不抛
        lazy.stopAll();   // null 集合安全
        lazy.setProgress("x", 0f);   // null 集合 + 0 值：跳过写入（getProgress 仍 0f，可观察行为等价）
        assert lazy.registeredCount() == 0 : "setProgress(x, 0) 不得触发集合分配";
        lazy.setProgress("x", 0.5f); // 非零值按需写入进度（removeNotify 复位/自检确定性路径依赖）
        assert lazy.getProgress("x") == 0.5f : "非零 setProgress 应可读回";
        assert lazy.registeredCount() == 0 : "写进度不等于注册（不建 Animator）";
        Animator lazyAnim = lazy.register("x", 200, Easing::linear);   // 首次 register 触发分配
        assert lazy.registeredCount() == 1 : "首次 register 后计数应为 1";
        assert lazyAnim != null : "惰性路径 register 应返回 Animator";
        assert lazy.getProgress("x") == 0.5f
                : "register 覆盖同名保留既有进度（首次驱动时注册语义的进度连续前提）";
        lazy.dispose();   // 已分配集合的 dispose 路径
        assert lazy.registeredCount() == 0 : "dispose 后计数归零";
        AnimationManager lazy2 = new AnimationManager(comp);
        lazy2.dispose();  // 未分配集合的 dispose 路径（null 安全）
        assert lazy2.registeredCount() == 0 : "未分配 dispose 后计数为 0";

        // 中途反向续接：stop 后首帧应从当前进度出发，无跳变（线性缓动 10ms 步进 = 0.05 恒速）
        AnimationManager mgr2 = new AnimationManager(comp);
        mgr2.register("ret", 200, Easing::linear);
        mgr2.start("ret");
        try { Thread.sleep(40); } catch (InterruptedException ignored) { }
        AnimationClock.getInstance().tickAll();
        float p1 = mgr2.getProgress("ret");
        assert p1 > 0f && p1 < 1f : "40ms 后应处于中间进度, got " + p1;
        mgr2.stop("ret");
        AnimationClock.getInstance().tickAll();
        float p2 = mgr2.getProgress("ret");
        assert Math.abs(p2 - p1) <= 0.06f : "反向续接首帧无跳变, before=" + p1 + " after=" + p2;
        // 连续 tick 后进度应严格向 0 收敛（恒速）
        float p3 = p2;
        for (int i = 0; i < 3; i++) {
            try { Thread.sleep(10); } catch (InterruptedException ignored) { }
            AnimationClock.getInstance().tickAll();
            float pn = mgr2.getProgress("ret");
            assert pn < p3 : "反向续接后应持续收敛, " + p3 + " -> " + pn;
            p3 = pn;
        }
        mgr2.stopAll();

        // goTo：中断续接透传（未注册安全、已注册走 playTo 语义）
        mgr2.goTo("no-such", 1f); // 未注册不抛异常
        AnimationManager mgr3 = new AnimationManager(comp);
        mgr3.register("gt", 200, Easing::linear);
        mgr3.setProgress("gt", 0.5f);
        mgr3.goTo("gt", 1f);
        AnimationClock.getInstance().tickAll();
        float gp = mgr3.getProgress("gt");
        assert gp >= 0.5f && gp <= 0.6f : "goTo 应从当前进度续接, got " + gp;
        mgr3.stopAll();

        // ---- perf-idle ④ tick 门控：隐藏但未 removeNotify（CardLayout 隐藏页）不再被驱动 ----
        javax.swing.JPanel cardHost = new javax.swing.JPanel(new java.awt.CardLayout());
        javax.swing.JPanel shownPage = new javax.swing.JPanel();
        javax.swing.JPanel hiddenPage = new javax.swing.JPanel();
        cardHost.add(shownPage, "A");
        cardHost.add(hiddenPage, "B");
        javax.swing.JFrame gateFrame = new javax.swing.JFrame();
        gateFrame.getContentPane().add(cardHost);
        gateFrame.setSize(200, 120);
        gateFrame.setVisible(true);   // Window.show 同步 validate：A 卡显示、B 卡隐藏（均未 removeNotify）
        assert !hiddenPage.isShowing() && hiddenPage.isDisplayable()
                : "前置：B 卡应处于「隐藏但未 removeNotify」形态";
        AnimationManager gm = new AnimationManager(hiddenPage);
        gm.register("spin", 100, Easing::linear);
        gm.get("spin").goLoop(100);
        AnimationClock.getInstance().tickAll();
        float g1 = gm.getProgress("spin");
        assert AnimationClock.getInstance().activeCount() >= 1
                : "隐藏页 goLoop 仍注册时钟（注册关系保留，重显续播的前提）";
        try { Thread.sleep(60); } catch (InterruptedException ignored) { }
        AnimationClock.getInstance().tickAll();
        float g2 = gm.getProgress("spin");
        assert g2 == g1 : "隐藏页动画不得被 tickAll 驱动（update 不再增长）, " + g1 + " -> " + g2;
        assert gm.get("spin").isRunning() : "隐藏页动画运行态保留（门控只跳帧，不注销）";
        // 反向锁定：一次性动画（go/playTo）不门控——隐藏页上照常推进并完成（onComplete 携带
        // 可观察副作用，冻结会推迟完成时机；AstTag.close 的 onClosed 即实例）
        AnimationManager gs = new AnimationManager(hiddenPage);
        gs.register("once", 100, Easing::linear);
        gs.goTo("once", 1f);
        try { Thread.sleep(140); } catch (InterruptedException ignored) { }
        AnimationClock.getInstance().tickAll();
        assert gs.getProgress("once") >= 0.99f
                : "一次性动画不得被门控冻结, got " + gs.getProgress("once");
        gs.stopAll();
        ((java.awt.CardLayout) cardHost.getLayout()).show(cardHost, "B");
        assert hiddenPage.isShowing() : "前置：切卡后 B 页应 isShowing";
        AnimationClock.getInstance().tickAll();
        float g3 = gm.getProgress("spin");
        assert g3 != g2 : "重显后应恢复驱动（墙钟相位续播）, " + g2 + " -> " + g3;
        gm.get("spin").stop();
        assert AnimationClock.getInstance().activeCount() == 0
                || !gm.get("spin").isRunning() : "门控用例收尾应清空时钟";
        gateFrame.dispose();

        System.out.println("AnimationManager self-check OK");
    }

    /**
     * 主方法，运行自检。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
