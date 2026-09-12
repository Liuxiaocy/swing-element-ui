package org.swelement.core;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

/**
 * 核心动画引擎：基于线性+缓动插值的定时动画器，支持完成回调。
 * <p>
 * 内部使用 {@link javax.swing.Timer}（16ms 帧间隔）驱动，所有回调均在 EDT 上执行，
 * 无需手动处理线程同步。典型用法：
 * <pre>{@code
 * Animator anim = new Animator(200, Easing::easeOut, v -> {
 *     component.repaint();
 * });
 * anim.go(0f, 1f);
 * }</pre>
 *
 * @see Easing
 * @see AnimationManager
 */
public class Animator {

    /** 动画持续时间（毫秒） */
    private final int durationMs;
    /** 缓动函数 */
    private final Easing easing;
    /** 值更新回调 */
    private final Listener listener;
    /** 底层定时器（16ms 间隔 ≈ 60fps） */
    private final Timer timer;
    private float from;
    private float to;
    private long startTime;
    /** 动画结束回调，可能为 null */
    private Runnable onComplete;

    /**
     * 创建动画器。
     *
     * @param durationMs 动画持续时间（毫秒）
     * @param easing     缓动函数
     * @param listener   值更新回调，每帧触发
     */
    public Animator(int durationMs, Easing easing, Listener listener) {
        this.durationMs = durationMs;
        this.easing = easing;
        this.listener = listener;
        this.timer = new Timer(16, null);
        this.timer.setCoalesce(true);
    }

    /**
     * 启动新动画：从 {@code from} 过渡到 {@code to}。
     * <p>
     * 会取消正在进行的动画，并清除之前注册的 onComplete 回调。
     *
     * @param from 起始值
     * @param to   目标值
     */
    public void go(float from, float to) {
        stop();            // cancels prior + clears pending onComplete (via stop clearing)
        this.onComplete = null; // explicitly clear completion callback registered by a previous 3-arg call
        this.from = from;
        this.to = to;
        startTime = System.currentTimeMillis();
        ActionListener tick = new ActionListener() {
            public void actionPerformed(ActionEvent e) { tick(); }
        };
        for (ActionListener al : timer.getActionListeners()) timer.removeActionListener(al);
        timer.addActionListener(tick);
        timer.start();
        listener.update(from);
    }

    /**
     * 启动新动画并在结束时执行回调。
     * <p>
     * 等价于先调用 {@link #go(float, float)}，再设置 onComplete。
     * 回调在 EDT 上执行一次；被取消的动画不会触发回调。
     *
     * @param from       起始值
     * @param to         目标值
     * @param onComplete 动画结束回调，可为 null
     */
    public void go(float from, float to, Runnable onComplete) {
        go(from, to);
        this.onComplete = onComplete; // 2-arg cleared any prior, set fresh after
    }

    /**
     * 停止当前动画。不会触发 onComplete 回调，可安全多次调用。
     */
    public void stop() {
        timer.stop();
        // Clear action listeners — no stray tick firing after stop
        for (ActionListener al : timer.getActionListeners()) timer.removeActionListener(al);
        // Clear pending onComplete so a subsequent start doesn't inherit stale callback
        this.onComplete = null;
    }

    /** 供 AnimationClock 推进一帧（包私有）。 */
    void tick() { tickFrame(); }

    /** 原 private void tick() 重命名为 tickFrame()，逻辑不变。 */
    void tickFrame() {
        long elapsed = System.currentTimeMillis() - startTime;
        float t = Math.min(1f, (float) elapsed / (float) Math.max(1, durationMs));
        float eased = easing.apply(t);
        float v = from + (to - from) * eased;
        listener.update(v);
        if (t >= 1f) {
            timer.stop();
            Runnable cb = this.onComplete;
            this.onComplete = null;
            if (cb != null) cb.run();
        }
    }

    /**
     * 动画值更新回调接口。
     * <p>
     * 每帧由动画器调用，传入当前插值后的浮点进度值。
     */
    public interface Listener {
        /**
         * 动画值更新时调用。
         *
         * @param value 当前帧的插值结果，范围由动画的 from/to 决定
         */
        void update(float value);
    }
}
