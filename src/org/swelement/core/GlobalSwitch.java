package org.swelement.core;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;

import javax.swing.SwingUtilities;

/**
 * 全局切换的线程契约（开发规范 §6.2）：主题、密度、语言三个切换入口都经这里执行。库内部使用，应用不必调用。
 * <p>
 * 调用线程是 EDT，或者没有窗口正在显示（离屏自检、报表导出、渲染工具）：切换在调用线程上同步执行。
 * 有窗口正在显示而调用线程不是 EDT：整个切换投递到 EDT，调用立即返回，切换稍后才生效。这是违规调用，
 * 每个入口每个进程告警一次，带上调用位置。
 * <p>
 * 参数校验由入口在调用线程上先做完；「与当前值相同则不切换」和旧值的捕获放在 switcher 里，真正执行时才判断。
 */
public final class GlobalSwitch {

    private static final AstLog.Logger LOG = AstLog.get(GlobalSwitch.class);

    /** 已经告警过的入口（每个入口每个进程一次）。 */
    private static final Set<String> WARNED = Collections.synchronizedSet(new HashSet<String>());

    /** 是否有窗口正在显示。包私有：检查不开窗口，换一个可控的判定来演练「有窗口显示」。 */
    static volatile BooleanSupplier windowsShowing = new BooleanSupplier() {
        public boolean getAsBoolean() {
            for (java.awt.Window w : java.awt.Window.getWindows()) {
                if (w.isShowing()) {
                    return true;
                }
            }
            return false;
        }
    };

    private GlobalSwitch() {
    }

    /**
     * 执行一次全局切换。
     *
     * @param entry 入口名，出现在告警里，如 ThemeManager.setCurrent
     * @param switcher 真正的切换；参数校验已由入口做完
     * @throws IllegalArgumentException switcher 为 null
     */
    public static void run(final String entry, final Runnable switcher) {
        if (switcher == null) {
            throw new IllegalArgumentException("switcher must not be null");
        }
        if (SwingUtilities.isEventDispatchThread() || !windowsShowing.getAsBoolean()) {
            switcher.run();
            return;
        }
        if (WARNED.add(entry)) {
            LOG.warn(entry + " was called off the EDT while windows are showing (" + caller()
                    + "); the switch is posted to the EDT and completes later");
        }
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                try {
                    switcher.run();
                } catch (RuntimeException e) {
                    LOG.error(entry + " failed on the EDT after being posted from another thread", e);
                }
            }
        });
    }

    /** 调用位置：栈上第一个不属于本类和承载入口的两个管理器类的帧。只在告警时算。 */
    private static String caller() {
        final String self = GlobalSwitch.class.getName();
        final String themeManager = "org.swelement.core.theme.ThemeManager";
        final String messages = "org.swelement.framework.util.AstMessages";
        for (StackTraceElement f : new Throwable().getStackTrace()) {
            String c = f.getClassName();
            // 精确匹配（含各自的匿名类）：endsWith 会误跳应用侧的同名类
            if (c.equals(self) || c.startsWith(self + "$") || c.startsWith(themeManager + "$")
                    || c.equals(themeManager) || c.startsWith(messages + "$") || c.equals(messages)) {
                continue;
            }
            return "thread " + Thread.currentThread().getName() + " at " + f;
        }
        return "thread " + Thread.currentThread().getName();
    }
}
