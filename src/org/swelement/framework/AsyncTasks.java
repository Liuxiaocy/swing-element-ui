package org.swelement.framework;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingWorker;
import org.swelement.core.AstLog;

/**
 * EDT 安全异步任务：后台线程执行 {@link BackgroundTask}，结果/异常统一回 EDT 调用回调。
 * 基于 {@link SwingWorker}；返回 worker 供调用方 {@code cancel(true)}（取消后回调被跳过）。
 * 典型用途：MES 页面后台取数/查询/导出——与 AstProgressOverlay/AstLoading 的对接模式见
 * {@code docs/framework/async-and-throttle.md}（文档约定，不做代码耦合）。
 * <p>
 * 保证：回调必在 <b>EDT</b>；异常解包为原始异常（去 {@code ExecutionException} 壳）；
 * {@code InterruptedException} 恢复中断标记；回调自身抛 RuntimeException 仅记 error 日志（AstLog）（Error 不拦——批二十一复审口径收窄）（不杀 EDT、不影响另一回调）。
 * 默认失败处理 = 记 error 日志（AstLog，带栈轨迹）。
 * </p>
 */
public final class AsyncTasks {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AsyncTasks.class);

    private AsyncTasks() {
    }

    /** 后台任务：在工作线程执行（可抛异常）；实现不得触碰 Swing 组件。 */
    public interface BackgroundTask<T> {
        /** 在工作线程执行。 */
        T run() throws Exception;
    }

    /** 成功回调：在 EDT 执行。 */
    public interface SuccessCallback<T> {
        /** 在 EDT 执行。 */
        void onSuccess(T result);
    }

    /** 失败回调：在 EDT 执行，收原始异常。 */
    public interface FailureCallback {
        /** 在 EDT 执行。 */
        void onFailure(Exception e);
    }

    private static final FailureCallback DEFAULT_FAILURE = new FailureCallback() {
        @Override
        public void onFailure(Exception e) {
            LOG.error("background task failed", e);
        }
    };

    /**
     * 执行异步任务（默认失败处理 = 记 error 日志，AstLog）。
     *
     * @param task       后台任务（非 null）
     * @param onSuccess  成功回调（非 null，EDT）
     * @return 已启动的 worker（可 {@code cancel(true)}；取消后回调被跳过）
     */
    public static <T> SwingWorker<T, Void> run(BackgroundTask<T> task, SuccessCallback<T> onSuccess) {
        return run(task, onSuccess, DEFAULT_FAILURE);
    }

    /**
     * 执行异步任务（显式失败回调）。
     *
     * @param task       后台任务（非 null）
     * @param onSuccess  成功回调（非 null，EDT）
     * @param onFailure  失败回调（非 null，EDT，收原始异常）
     * @return 已启动的 worker
     */
    public static <T> SwingWorker<T, Void> run(BackgroundTask<T> task, SuccessCallback<T> onSuccess,
            FailureCallback onFailure) {
        if (task == null || onSuccess == null || onFailure == null)
            throw new IllegalArgumentException("task/callback must not be null");
        SwingWorker<T, Void> worker = new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return task.run();
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                try {
                    T result = get();
                    safely(() -> onSuccess.onSuccess(result));
                } catch (ExecutionException e) {
                    Exception cause = e.getCause() instanceof Exception ? (Exception) e.getCause() : e;
                    safely(() -> onFailure.onFailure(cause));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    safely(() -> onFailure.onFailure(e));
                } catch (java.util.concurrent.CancellationException e) {
                    // cancel 与 done 的竞态：静默跳过
                }
            }
        };
        worker.execute();
        return worker;
    }

    private static void safely(Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            LOG.error("callback threw", e);
        }
    }

    /** 自检：成功回值/EDT、异常解包、默认失败不崩、取消跳过回调、null 校验（CountDownLatch 5s 上限）。 */
    static void selfCheck() {
        // 成功路径：回值 + EDT 回调
        final CountDownLatch done1 = new CountDownLatch(1);
        final Integer[] got = {null};
        final boolean[] onEdt = {false};
        SwingWorker<Integer, Void> w = AsyncTasks.run(() -> 42, r -> {
            onEdt[0] = javax.swing.SwingUtilities.isEventDispatchThread();
            got[0] = r;
            done1.countDown();
        });
        assert w != null : "worker returned";
        await(done1);
        assert got[0] != null && got[0] == 42 : "success result, got " + got[0];
        assert onEdt[0] : "callback on EDT";

        // 失败路径：原始异常解包
        final CountDownLatch done2 = new CountDownLatch(1);
        final Exception[] err = {null};
        AsyncTasks.run(() -> {
            throw new IllegalStateException("boom");
        }, r -> done2.countDown(), e -> {
            err[0] = e;
            done2.countDown();
        });
        await(done2);
        assert err[0] instanceof IllegalStateException && "boom".equals(err[0].getMessage())
                : "unwrapped original exception, got " + err[0];

        // 默认失败路径（System.err）不崩、worker 完成
        SwingWorker<Integer, Void> w3 = AsyncTasks.run(() -> {
            throw new RuntimeException("silent");
        }, r -> {
        });
        awaitDone(w3);
        assert w3.isDone() : "default-failure worker settles";

        // 取消：回调被跳过
        final CountDownLatch never = new CountDownLatch(1);
        final boolean[] invoked = {false};
        SwingWorker<Integer, Void> w4 = AsyncTasks.run(() -> {
            Thread.sleep(200);
            return 1;
        }, r -> {
            invoked[0] = true;
            never.countDown();
        }, e -> {
            invoked[0] = true;
            never.countDown();
        });
        w4.cancel(true);
        awaitDone(w4);
        try {
            Thread.sleep(50); // 给潜在误回调留窗口
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        assert !invoked[0] : "cancelled task must not invoke callbacks";

        // null 校验
        boolean threw = false;
        try {
            AsyncTasks.run(null, r -> {
            });
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "null task rejected";
        System.out.println("AsyncTasks self-check OK");
    }

    private static void await(CountDownLatch latch) {
        try {
            assert latch.await(5, TimeUnit.SECONDS) : "callback within 5s";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            assert false : "interrupted while awaiting callback";
        }
    }

    private static void awaitDone(SwingWorker<?, ?> w) {
        long deadline = System.currentTimeMillis() + 5000;
        while (!w.isDone() && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** main：跑自检。 */
    public static void main(String[] args) { selfCheck(); }
}
