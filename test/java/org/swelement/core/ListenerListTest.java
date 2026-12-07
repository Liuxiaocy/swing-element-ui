package org.swelement.core;

import java.lang.ref.WeakReference;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * ListenerList 的检查（开发规范 §12.1：新增检查写成 JUnit，不放类内 selfCheck）。
 * 门禁用 JUnitCore 运行且不带 -ea，所以一律用 Assert 断言。
 */
public class ListenerListTest {

    @Test
    public void firesInRegistrationOrderAndDedupesByIdentity() {
        ListenerList<StringBuilder> l = new ListenerList<StringBuilder>();
        StringBuilder a = new StringBuilder("a");
        l.add(a);
        l.add(a);                       // 同一实例重复注册：幂等
        l.add(new StringBuilder("b"));
        assertEquals(2, l.liveCount());
        List<StringBuilder> snap = l.snapshot();
        assertSame(a, snap.get(0));
        assertEquals("b", snap.get(1).toString());
    }

    @Test
    public void equalButDistinctInstancesAreBothKept() {
        ListenerList<String> l = new ListenerList<String>();
        l.add("x");
        l.add(new String("x"));         // equals 相等但不是同一实例：都保留
        assertEquals(2, l.liveCount());
    }

    @Test
    public void removeAndNullHandling() {
        ListenerList<String> l = new ListenerList<String>();
        l.add(null);                    // 容器忽略 null（组件层的 add 口自己抛 IAE）
        assertFalse(l.contains(null));
        assertEquals(0, l.liveCount());
        l.add("a");
        assertTrue(l.contains("a"));
        l.remove("a");
        l.remove("a");                  // 未注册：什么也不做
        l.remove(null);
        assertFalse(l.contains("a"));
        assertEquals(0, l.liveCount());
    }

    @Test
    public void snapshotIsDefensiveCopy() {
        ListenerList<String> l = new ListenerList<String>();
        l.add("a");
        List<String> snap = l.snapshot();
        snap.add("b");                  // 改快照不影响表
        assertEquals(1, l.liveCount());
        l.clear();
        assertEquals(0, l.liveCount());
    }

    @Test
    public void anonymousListenerWithoutExternalReferenceSurvivesGc() {
        // 弱引用出问题的正是这种写法：匿名 lambda 直接传入，没有任何外部引用
        final int[] hits = {0};
        ListenerList<Runnable> l = new ListenerList<Runnable>();
        l.add(() -> hits[0]++);
        forceGc();
        for (Runnable r : l.snapshot()) {
            r.run();
        }
        assertEquals("组件强引用持有监听器，GC 之后仍应回调", 1, hits[0]);
    }

    @Test
    public void ownerWithStrongListenerIsCollectableOnceUnreachable() {
        // 强引用的方向是「持有者 → 监听器」：持有者被丢弃后两者一起回收，不泄漏
        WeakReference<Object> owner = newOwnerWithListener();
        for (int i = 0; i < 100 && owner.get() != null; i++) {
            System.gc();
            sleep(5);
        }
        assertNull("持有者不可达后应连同其监听器一起被回收", owner.get());
    }

    private static WeakReference<Object> newOwnerWithListener() {
        ListenerList<Runnable> l = new ListenerList<Runnable>();
        l.add(() -> { });
        return new WeakReference<Object>(l);
    }

    private static void forceGc() {
        WeakReference<Object> canary = newCanary();
        for (int i = 0; i < 100 && canary.get() != null; i++) {
            System.gc();
            sleep(5);
        }
        assertNull("GC 哨兵应出表（System.gc 未生效则本用例失去意义）", canary.get());
    }

    private static WeakReference<Object> newCanary() {
        return new WeakReference<Object>(new Object());
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
