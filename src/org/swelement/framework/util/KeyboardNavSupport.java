package org.swelement.framework.util;

import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.event.KeyEvent;

/**
 * 键盘导航混入（2026-10-23 高级交互 I3）。
 * <p>
 * 收敛全库方向键导航为同一契约：<b>方向键移动激活行 + clamp 不回绕 + 滚动入窗 +
 * 激活行视觉与鼠标 hover 同款</b>。各组件键位经基类
 * {@code AstInteractiveComponent.installArrowKeyBindings(InputMap)} 钩子装到
 * WHEN_FOCUSED（不劫持弹层内键位——弹层键由弹层自行装卸，先例 AstSelect）。
 * <p>
 * 本类提供两件东西：
 * <ul>
 *   <li>{@link #clamp}——环形禁止的索引移动（越界保持原值，与 Tab 焦点环绕语义相区分：
 *       列表导航业界惯例首尾停驻，如 macOS/Windows 原生列表）</li>
 *   <li>{@link #assertArrowNavigable}——组件 selfCheck 用的键位结构断言
 *       （对齐 {@code assertKeyboardAccessible} 范式）</li>
 * </ul>
 */
public final class KeyboardNavSupport {

    private KeyboardNavSupport() { }

    /**
     * 环形禁止的索引移动：{@code idx + delta} 钳制到 {@code [0, count-1]}，越界保持原 idx。
     *
     * @param idx   当前索引（不合法时原样返回）
     * @param delta 移动量（正=向后/下，负=向前/上）
     * @param count 条目总数
     * @return 钳制后的索引；count&le;0 时返回 idx
     */
    public static int clamp(int idx, int delta, int count) {
        if (count <= 0) return idx;
        if (idx < 0) return 0;
        int next = idx + delta;
        if (next < 0) return idx;
        if (next >= count) return idx;
        return next;
    }

    /**
     * 键盘可达性断言（方向键结构断言）：被测组件 WHEN_FOCUSED InputMap 必须为每个
     * 给定键码（无修饰键）装有绑定。供各组件 selfCheck 调用。
     *
     * @param target   被测组件实例
     * @param keyCodes 期望已绑定的键码数组（如 {VK_UP, VK_DOWN}）
     * @param where    组件名，用于断言失败信息定位
     */
    public static void assertArrowNavigable(JComponent target, int[] keyCodes, String where) {
        InputMap im = target.getInputMap(JComponent.WHEN_FOCUSED);
        assert im != null : "[KEYBOARD FAIL " + where + "] 缺少 WHEN_FOCUSED InputMap";
        for (int keyCode : keyCodes) {
            assert im.get(KeyStroke.getKeyStroke(keyCode, 0)) != null
                    : "[KEYBOARD FAIL " + where + "] 未绑定方向键 "
                    + KeyEvent.getKeyText(keyCode);
        }
    }

    /** 自检：clamp 边界六例 + assertArrowNavigable 正负路径（负路径须真实 AssertionError）。 */
    static void selfCheck() {
        // clamp：常规 / 首停驻 / 尾停驻 / 越界保持 / count<=0 原样 / 负 idx 归零
        assert clamp(2, 1, 5) == 3 : "常规移动";
        assert clamp(0, -1, 5) == 0 : "首停驻（不回绕到尾）";
        assert clamp(4, 1, 5) == 4 : "尾停驻（不回绕到首）";
        assert clamp(0, -3, 5) == 0 : "越界大幅前移保持首";
        assert clamp(2, 1, 0) == 2 : "count<=0 原样返回";
        assert clamp(-1, 1, 5) == 0 : "负 idx 归零";

        // assertArrowNavigable 正路径：装好键的组件通过
        javax.swing.JPanel ok = new javax.swing.JPanel();
        ok.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "up");
        ok.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "down");
        assertArrowNavigable(ok, new int[]{KeyEvent.VK_UP, KeyEvent.VK_DOWN}, "probe-ok");

        // 负路径：裸组件（未装键）必须抛 AssertionError
        boolean threw = false;
        try {
            assertArrowNavigable(new javax.swing.JPanel(), new int[]{KeyEvent.VK_UP}, "probe-bare");
        } catch (AssertionError expected) { threw = true; }
        assert threw : "裸组件未装方向键应抛 AssertionError";

        // 负路径 2：只装了一半
        threw = false;
        javax.swing.JPanel half = new javax.swing.JPanel();
        half.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "up");
        try {
            assertArrowNavigable(half, new int[]{KeyEvent.VK_UP, KeyEvent.VK_LEFT}, "probe-half");
        } catch (AssertionError expected) { threw = true; }
        assert threw : "缺 LEFT 键应抛 AssertionError";

        System.out.println("KeyboardNavSupport self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { selfCheck(); }
}
