package org.swelement.core;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 弱引用监听器注册表，只用于进程级注册表（{@code ThemeManager} 的主题监听、{@code AstMessages}
 * 的语言监听——开发规范 §8.2）。这两处的持有者是静态管理器，与进程同寿，而每个组件在构造时
 * 就向它们注册，强引用会让从未上屏的组件永远回收不了。
 * <p>防呆兜底层：除本表外无任何强引用的监听器（离屏构造、业务侧已弃用的组件）随 GC 自动出表；
 * <b>活</b>监听器（可从窗口树/业务字段强达）的弱引用始终存活，广播语义与强引用表逐字一致。
 * 与显式注销（removeNotify/dispose）构成双轨：weak 兜底防漏，显式注销保证时序确定。</p>
 * <p>组件级事件一律用 {@link ListenerList}（强引用）：匿名 lambda 直接传入不会被垃圾回收
 * 静默吞掉。历史与取舍见决策日志 D27。</p>
 *
 * <p>语义不变量：identity 去重幂等注册（活引用中已含同实例则跳过）、快照遍历顺带清理死引用、
 * 全操作 synchronized（旧裸 ArrayList 存在构造线程与 EDT 的注册竞态，顺带收敛）。
 * 单监听器异常隔离由消费方在广播循环承担（本表只管注册表语义）。</p>
 *
 * <p>内部工具，无独立门禁条目——覆盖经两个消费方（ThemeManager/AstMessages）自检。</p>
 */
public final class WeakListenerList<T> {
    /** 底层弱引用表。 */
    private final List<WeakReference<T>> list = new ArrayList<WeakReference<T>>();

    /**
     * 注册监听器（null 忽略；identity 去重幂等）。
     *
     * @param l 监听器
     */
    public synchronized void add(T l) {
        if (l == null) return;
        purge();
        for (WeakReference<T> r : list) {
            if (r.get() == l) return;
        }
        list.add(new WeakReference<T>(l));
    }

    /**
     * 摘除监听器（null 忽略；幂等）。
     *
     * @param l 监听器
     */
    public synchronized void remove(T l) {
        if (l == null) return;
        Iterator<WeakReference<T>> it = list.iterator();
        while (it.hasNext()) {
            T t = it.next().get();
            if (t == l || t == null) it.remove();
        }
    }

    /** 清空全部（自检保存/恢复现场用）。 */
    public synchronized void clear() {
        list.clear();
    }

    /**
     * 活监听器快照（顺带清理死引用；顺序与注册序一致）。
     *
     * @return 活监听器列表（拷贝）
     */
    public synchronized List<T> snapshot() {
        List<T> out = new ArrayList<T>(list.size());
        Iterator<WeakReference<T>> it = list.iterator();
        while (it.hasNext()) {
            T t = it.next().get();
            if (t == null) it.remove();
            else out.add(t);
        }
        return out;
    }

    /**
     * 是否含指定活监听器（identity）。
     *
     * @param l 监听器
     * @return 含活实例返回 true
     */
    public synchronized boolean contains(T l) {
        if (l == null) return false;
        for (WeakReference<T> r : list) {
            if (r.get() == l) return true;
        }
        return false;
    }

    /**
     * 活监听器数（顺带清理死引用）。
     *
     * @return 数量
     */
    public synchronized int liveCount() {
        purge();
        return list.size();
    }

    /** 清理已死引用（调用方须持锁）。 */
    private void purge() {
        Iterator<WeakReference<T>> it = list.iterator();
        while (it.hasNext()) {
            if (it.next().get() == null) it.remove();
        }
    }
}
