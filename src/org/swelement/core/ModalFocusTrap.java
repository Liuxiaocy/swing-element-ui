package org.swelement.core;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.FocusTraversalPolicy;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * 模态焦点陷阱（2026-10-23 高级交互 I2）。
 * <p>
 * 把 Tab/Shift-Tab 焦点遍历约束在指定容器（模态卡片）子树内：尾→首环绕，
 * scope 外组件一律钳回首组件——Tab 不再逃逸到被遮罩的底层控件。
 * 附带初始焦点定位：安装后请求指定组件获得焦点（如对话框 OK 按钮）。
 * <p>
 * 机制：自定义 {@link FocusTraversalPolicy} 安装到<b>宿主 Window</b>（policy 仅
 * Window 级生效），uninstall 恢复原 policy（含 null——恢复为框架默认链）。
 * scope 子树可聚焦清单<b>每次遍历实时收集</b>（卡片内容动态变化无需重装）。
 * <p>
 * 与 GlassPane 的 previousFocusOwner 归还通道正交：归还走 requestFocusInWindow
 * 直达，不经过 policy。
 * <p>
 * 生命周期约定：模态开（如 AstDialog.show）install、模态关（onClosed 通道）uninstall；
 * uninstall 幂等。嵌套安装后进先出（对话框上叠对话框各自持有句柄，后卸的恢复到
 * 自己保存的快照——即内层卸载恢复外层陷阱 policy，语义正确）。
 */
public final class ModalFocusTrap {

    private final Window window;
    private final FocusTraversalPolicy saved;
    private boolean active;

    private ModalFocusTrap(Window window, FocusTraversalPolicy saved) {
        this.window = window;
        this.saved = saved;
        this.active = true;
    }

    /**
     * 在 window 上安装焦点陷阱：Tab/Shift-Tab 循环限定在 scope 子树内。
     *
     * @param scope         焦点循环范围容器（模态卡片）
     * @param window        宿主窗口（policy 安装目标；scope 必须在该窗口层级内）
     * @param initialFocus  初始焦点组件（null=scope 内首个可聚焦组件）
     * @return 陷阱句柄（uninstall 用）
     * @throws IllegalArgumentException scope 或 window 为 null
     */
    public static ModalFocusTrap install(Container scope, Window window, Component initialFocus) {
        if (scope == null) throw new IllegalArgumentException("scope must not be null");
        if (window == null) throw new IllegalArgumentException("window must not be null");
        ModalFocusTrap trap = new ModalFocusTrap(window, window.getFocusTraversalPolicy());
        window.setFocusTraversalPolicy(new TrapPolicy(scope, initialFocus));
        if (initialFocus != null) {
            final Component target = initialFocus;
            SwingUtilities.invokeLater(new Runnable() { public void run() {
                if (target.isDisplayable() && target.isFocusable()) target.requestFocusInWindow();
            }});
        }
        return trap;
    }

    /**
     * 卸载陷阱并恢复安装前的 policy。幂等：二次调用无操作。
     */
    public void uninstall() {
        if (!active) return;
        active = false;
        window.setFocusTraversalPolicy(saved);
    }

    /** 是否处于安装态（自检口径）。 */
    public boolean isActiveForTest() { return active; }

    /**
     * 陷阱 policy：循环域 = scope 子树可聚焦组件（实时收集）；域外一律钳回首组件
     * （首组件 = initialFocus 仍可用 ? initialFocus : 域内第一个）。
     */
    private static final class TrapPolicy extends FocusTraversalPolicy {
        private final Container scope;
        private final Component initialFocus;

        TrapPolicy(Container scope, Component initialFocus) {
            this.scope = scope;
            this.initialFocus = initialFocus;
        }

        /** 可聚焦判定：可见 + 启用 + focusable（未挂显示层级时以 visible/enabled 为准，自检离屏可达）。 */
        private static boolean accept(Component c) {
            return c.isVisible() && c.isEnabled() && c.isFocusable();
        }

        /** DFS 收集 scope 子树内（<b>不含 scope 自身</b>——模态卡片容器非叶子控件，
         *  卡片自身可聚焦但不应进入 Tab 循环）可聚焦组件。 */
        private List<Component> collect() {
            List<Component> list = new ArrayList<Component>();
            java.util.Deque<Component> stack = new java.util.ArrayDeque<Component>();
            for (int i = scope.getComponentCount() - 1; i >= 0; i--) stack.push(scope.getComponent(i));
            while (!stack.isEmpty()) {
                Component c = stack.pop();
                if (accept(c)) list.add(c);
                if (c instanceof Container) {
                    Container cc = (Container) c;
                    for (int i = cc.getComponentCount() - 1; i >= 0; i--) stack.push(cc.getComponent(i));
                }
            }
            return list;
        }

        private Component first(List<Component> list) {
            if (initialFocus != null && accept(initialFocus)) return initialFocus;
            return list.isEmpty() ? null : list.get(0);
        }

        /** {@inheritDoc} 域内顺序后继（尾→首环绕）；域外/未找到 → 首组件。 */
        @Override
        public Component getComponentAfter(Container aContainer, Component aComponent) {
            List<Component> list = collect();
            if (list.isEmpty()) return first(list);
            int i = list.indexOf(aComponent);
            if (i < 0) return first(list);
            return list.get((i + 1) % list.size());
        }

        /** {@inheritDoc} 域内顺序前驱（首→尾环绕）；域外/未找到 → 尾组件。 */
        @Override
        public Component getComponentBefore(Container aContainer, Component aComponent) {
            List<Component> list = collect();
            if (list.isEmpty()) return null;
            int i = list.indexOf(aComponent);
            if (i < 0) return list.get(list.size() - 1);
            return list.get((i - 1 + list.size()) % list.size());
        }

        /** {@inheritDoc} 首组件 = initialFocus（可用时）。 */
        @Override
        public Component getFirstComponent(Container aContainer) {
            return first(collect());
        }

        /** {@inheritDoc} 默认组件与首组件同源。 */
        @Override
        public Component getDefaultComponent(Container aContainer) {
            return first(collect());
        }

        /** {@inheritDoc} 尾组件（Shift-Tab 起点回绕锚）。 */
        @Override
        public Component getLastComponent(Container aContainer) {
            List<Component> list = collect();
            return list.isEmpty() ? null : list.get(list.size() - 1);
        }
    }

    /** 自检：null 参数 IAE / 循环环绕 / 域外钳制 / uninstall 恢复（含 null policy）/ 幂等 / 嵌套恢复。 */
    static void selfCheck() {
        boolean threw = false;
        try { install(null, new javax.swing.JFrame(), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null scope 应抛 IAE"; threw = false;
        try { install(new javax.swing.JPanel(), null, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null window 应抛 IAE";

        javax.swing.JFrame jf = new javax.swing.JFrame();
        try {
            jf.setSize(300, 200);
            javax.swing.JPanel outside = new javax.swing.JPanel();
            javax.swing.JButton outsideBtn = new javax.swing.JButton("outside");
            outside.add(outsideBtn);
            javax.swing.JPanel scope = new javax.swing.JPanel();
            javax.swing.JButton b1 = new javax.swing.JButton("b1");
            javax.swing.JButton b2 = new javax.swing.JButton("b2");
            javax.swing.JButton b3 = new javax.swing.JButton("b3");
            scope.add(b1); scope.add(b2); scope.add(b3);
            javax.swing.JPanel root = new javax.swing.JPanel();
            root.add(outside); root.add(scope);
            jf.setContentPane(root);
            jf.setVisible(true);

            FocusTraversalPolicy original = jf.getFocusTraversalPolicy();
            ModalFocusTrap trap = install(scope, jf, b2);
            FocusTraversalPolicy installed = jf.getFocusTraversalPolicy();
            assert installed != original : "安装后应为陷阱 policy";
            assert trap.isActiveForTest() : "安装态";
            // initialFocus 生效
            assert installed.getFirstComponent(jf) == b2 : "first 应为 initialFocus b2";
            assert installed.getDefaultComponent(jf) == b2 : "default 应同 first";
            // 循环环绕：尾→首 / 首→尾
            assert installed.getComponentAfter(jf, b3) == b1 : "b3 之后应环绕到 b1";
            assert installed.getComponentBefore(jf, b1) == b3 : "b1 之前应环绕到 b3";
            // 域外钳制：scope 外组件 → 首组件（initialFocus）
            assert installed.getComponentAfter(jf, outsideBtn) == b2 : "域外应钳回首组件";
            assert installed.getComponentBefore(jf, outsideBtn) == b3 : "域外 before 应钳尾组件";
            assert installed.getLastComponent(jf) == b3 : "尾组件为 b3";

            // uninstall 恢复 + 幂等
            trap.uninstall();
            assert jf.getFocusTraversalPolicy() == original : "卸载应恢复原 policy";
            trap.uninstall();   // 幂等，不得二次覆盖
            assert jf.getFocusTraversalPolicy() == original : "二次 uninstall 无操作";

            // 嵌套：内层卸载恢复外层陷阱（后进先出）
            ModalFocusTrap outer = install(scope, jf, b1);
            FocusTraversalPolicy outerPolicy = jf.getFocusTraversalPolicy();
            javax.swing.JPanel scope2 = new javax.swing.JPanel();
            javax.swing.JButton c1 = new javax.swing.JButton("c1");
            scope2.add(c1);
            ModalFocusTrap inner = install(scope2, jf, c1);
            assert jf.getFocusTraversalPolicy() != outerPolicy : "内层接管";
            inner.uninstall();
            assert jf.getFocusTraversalPolicy() == outerPolicy : "内层卸载应恢复外层陷阱";
            outer.uninstall();
            assert jf.getFocusTraversalPolicy() == original : "最外层卸载恢复原始";
        } finally {
            jf.dispose();
        }
        System.out.println("ModalFocusTrap self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { selfCheck(); }
}
