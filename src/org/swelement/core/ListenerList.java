package org.swelement.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 强引用监听器注册表（开发规范 §8.1）。组件级事件一律用它：监听器由组件持有，
 * 组件被回收时一起回收，匿名 lambda 可以直接传入。
 * <p>只有进程级注册表才用 {@link WeakListenerList}（那里的持有者是静态管理器，
 * 强引用会让从未上屏的组件泄漏）。</p>
 *
 * <p>语义不变量：identity 去重幂等注册、快照遍历、全操作 synchronized。
 * 方法集与 {@link WeakListenerList} 逐一相同，迁移时只改声明类型。
 * 监听器异常由广播方处理：组件级广播不逐个捕获，异常沿调用栈冒出。存量例外（广播循环里已逐监听器捕获并记录类名的
 * {@code AstForm.fireFieldChange}、{@code AstPagination.firePageSizeChange}、{@code AstWizard}）
 * 保持不动，见决策日志 D27。</p>
 *
 * <p>{@code add(null)} 忽略：存量注册口的 javadoc 写明「null 忽略」，容器保持这一口径；
 * 新增注册口在入口自己抛 IllegalArgumentException（开发规范 §8.1）。</p>
 */
public final class ListenerList<T> {
    /** 底层表。 */
    private final List<T> list = new ArrayList<T>();

    /**
     * 注册监听器（null 忽略；identity 去重幂等）。
     *
     * @param l 监听器
     */
    public synchronized void add(T l) {
        if (l == null) {
            return;
        }
        for (T t : list) {
            if (t == l) {
                return;
            }
        }
        list.add(l);
    }

    /**
     * 摘除监听器（null 忽略；幂等）。
     *
     * @param l 监听器
     */
    public synchronized void remove(T l) {
        if (l == null) {
            return;
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i) == l) {
                list.remove(i);
            }
        }
    }

    /** 清空全部。 */
    public synchronized void clear() {
        list.clear();
    }

    /**
     * 监听器快照（与注册序一致的拷贝；广播前取快照，回调里增删监听器不影响本次遍历）。
     *
     * @return 监听器列表（拷贝）
     */
    public synchronized List<T> snapshot() {
        return new ArrayList<T>(list);
    }

    /**
     * 是否含指定监听器（identity）。
     *
     * @param l 监听器
     * @return 含该实例返回 true
     */
    public synchronized boolean contains(T l) {
        if (l == null) {
            return false;
        }
        for (T t : list) {
            if (t == l) {
                return true;
            }
        }
        return false;
    }

    /**
     * 监听器数。方法名沿用 WeakListenerList 的叫法，保持两者 API 一致。
     *
     * @return 数量
     */
    public synchronized int liveCount() {
        return list.size();
    }
}
