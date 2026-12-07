package org.swelement.ui;

import java.awt.event.MouseEvent;
import javax.swing.JButton;
import javax.swing.JPanel;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * AstRichTooltipManager 悬停接力回调的登记与摘除（开发规范 §12.1：新增检查写成 JUnit；
 * 门禁的 JUnit 通道不带 -ea，所以一律用 Assert 断言；不开窗口，无头环境可跑）。
 * <p>背景：HoverRelay.track 把回调挂在宿主上持有，回调不再被垃圾回收清走，
 * 所以覆盖注册必须先摘旧回调，否则注销之后旧回调仍被驱动。</p>
 */
public class AstRichTooltipManagerTest {

    @Test
    public void unregisterStopsTheRelayEvenAfterReRegister() {
        AstRichTooltipManager mgr = AstRichTooltipManager.getInstance();
        JPanel host = new JPanel();
        JButton inner = new JButton("inner");
        host.add(inner);
        try {
            mgr.register(host, new AstRichTooltip("标题", "描述"));
            mgr.register(host, new AstRichTooltip("覆盖", "重复注册覆盖旧值"));
            mgr.unregister(host);
            dispatch(inner, MouseEvent.MOUSE_ENTERED);
            assertFalse("注销后不得再有接力回调被驱动（重复注册时旧回调应已被摘掉）",
                    mgr.isPendingFor(host));
        } finally {
            mgr.unregister(host);   // 幂等；顺带取消可能残留的待弹计时
        }
    }

    @Test
    public void reRegisterKeepsTheRelayWorking() {
        AstRichTooltipManager mgr = AstRichTooltipManager.getInstance();
        JPanel host = new JPanel();
        JButton inner = new JButton("inner");
        host.add(inner);
        try {
            mgr.register(host, new AstRichTooltip("标题", "描述"));
            mgr.register(host, new AstRichTooltip("覆盖", "重复注册覆盖旧值"));
            dispatch(inner, MouseEvent.MOUSE_ENTERED);
            assertTrue("重复注册后新的接力回调应被驱动", mgr.isPendingFor(host));
        } finally {
            mgr.unregister(host);   // 立即取消待弹计时，不给弹层打开窗口的机会
        }
        assertFalse(mgr.isPendingFor(host));
    }

    private static void dispatch(java.awt.Component c, int id) {
        c.dispatchEvent(new MouseEvent(c, id, System.currentTimeMillis(), 0, 1, 1, 1, false));
    }
}
