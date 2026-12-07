package org.swelement.framework;

import java.awt.Container;
import java.awt.event.MouseEvent;
import java.lang.ref.WeakReference;
import javax.swing.JButton;
import javax.swing.JPanel;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * HoverRelay 回调生命周期的检查（开发规范 §12.1：新增检查写成 JUnit）。
 * 门禁的 JUnit 通道不带 -ea，所以一律用 Assert 断言；不开窗口，无头环境可跑。
 * <p>钉住 2026-12-07 最终审查发现的缺陷：匿名回调只被登记表的弱引用持有，一次垃圾回收之后
 * 悬停接力静默停摆。创建回调的代码都放在独立方法里，返回后测试帧里不留强引用。</p>
 */
public class HoverRelayTest {

    @Test
    public void anonymousHostSurvivesGc() {
        JPanel owner = new JPanel();
        JButton inner = new JButton("inner");
        owner.add(inner);
        int[] calls = {0};
        registerAnonymous(owner, calls);
        forceGc();
        dispatch(inner, MouseEvent.MOUSE_ENTERED);
        assertEquals("匿名回调在垃圾回收之后仍应被驱动", 1, calls[0]);
        HoverRelay.untrack(owner);
        dispatch(inner, MouseEvent.MOUSE_ENTERED);
        assertEquals("untrack(宿主) 之后不再驱动", 1, calls[0]);
    }

    @Test
    public void registryDoesNotPinTheOwner() {
        // 与库内七处同款：回调捕获宿主。登记表若强持回调，宿主就永远回收不掉
        WeakReference<Container> owner = trackWithSelfCapturingHost();
        forceGc();
        assertNull("登记表不得钉住宿主", owner.get());
    }

    @Test
    public void untrackSingleHostReleasesItsHold() {
        JPanel owner = new JPanel();
        WeakReference<HoverRelay.Host> host = trackThenUntrack(owner);
        forceGc();
        assertNull("摘除后的回调不得继续被宿主持有", host.get());
    }

    private static void registerAnonymous(Container owner, final int[] calls) {
        HoverRelay.track(owner, new HoverRelay.Host() {
            @Override public void descendantEntered() { calls[0]++; }
            @Override public void descendantExited()  { calls[0]--; }
        });
    }

    private static WeakReference<Container> trackWithSelfCapturingHost() {
        final JPanel owner = new JPanel();
        HoverRelay.track(owner, new HoverRelay.Host() {
            @Override public void descendantEntered() { owner.repaint(); }
            @Override public void descendantExited()  { owner.repaint(); }
        });
        return new WeakReference<Container>(owner);
    }

    private static WeakReference<HoverRelay.Host> trackThenUntrack(Container owner) {
        HoverRelay.Host h = new HoverRelay.Host() {
            @Override public void descendantEntered() { }
            @Override public void descendantExited()  { }
        };
        HoverRelay.track(owner, h);
        HoverRelay.untrack(owner, h);
        return new WeakReference<HoverRelay.Host>(h);
    }

    private static void dispatch(java.awt.Component c, int id) {
        c.dispatchEvent(new MouseEvent(c, id, System.currentTimeMillis(), 0, 1, 1, 1, false));
    }

    private static void forceGc() {
        WeakReference<Object> canary = new WeakReference<Object>(new Object());
        for (int i = 0; i < 100 && canary.get() != null; i++) {
            System.gc();
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        assertNull("垃圾回收未发生（哨兵仍存活），本用例失去意义", canary.get());
    }
}
