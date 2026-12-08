package org.swelement.ui;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;

/**
 * <b>已弃用</b>（2026-12-08）：主题化滚动条 UI 已下沉到
 * {@link org.swelement.framework.AstScrollBarUI}——组件基类 {@code AstAbstractComponent} 在 framework 包，
 * 它在每个组件的构造器里全局安装本类，引用 ui 包违反分层规则（规范 §2.1）。
 * <p>本类只剩转发：六个公共静态方法原签名保留，全部交给新址；既有调用不用改也能编译、照常生效。
 * 父类仍是 {@link BasicScrollBarUI}、构造器仍是私有的（不可实例化）：类型层级和公共 API 面都没有增减。
 * 下个主版本删除本类，请尽早换用新址。</p>
 *
 * @deprecated 2026-12-08 起改用 {@link org.swelement.framework.AstScrollBarUI}。
 */
@Deprecated
public final class AstScrollBarUI extends BasicScrollBarUI {

    private AstScrollBarUI() {
    }

    /** @deprecated 2026-12-08 起改用 {@link org.swelement.framework.AstScrollBarUI#createUI(JComponent)}。 */
    @Deprecated
    public static ComponentUI createUI(JComponent c) {
        return org.swelement.framework.AstScrollBarUI.createUI(c);
    }

    /** @deprecated 2026-12-08 起改用 {@link org.swelement.framework.AstScrollBarUI#installGlobally()}。 */
    @Deprecated
    public static void installGlobally() {
        org.swelement.framework.AstScrollBarUI.installGlobally();
    }

    /** @deprecated 2026-12-08 起改用 {@link org.swelement.framework.AstScrollBarUI#restore()}。 */
    @Deprecated
    public static void restore() {
        org.swelement.framework.AstScrollBarUI.restore();
    }

    /** @deprecated 2026-12-08 起改用 {@link org.swelement.framework.AstScrollBarUI#install(JScrollPane)}。 */
    @Deprecated
    public static void install(JScrollPane sp) {
        org.swelement.framework.AstScrollBarUI.install(sp);
    }

    /** @deprecated 2026-12-08 起改用 {@link org.swelement.framework.AstScrollBarUI#selfCheck()}。 */
    @Deprecated
    public static void selfCheck() {
        org.swelement.framework.AstScrollBarUI.selfCheck();
    }

    /** @deprecated 2026-12-08 起改用 {@link org.swelement.framework.AstScrollBarUI#main(String[])}。 */
    @Deprecated
    public static void main(String[] args) {
        org.swelement.framework.AstScrollBarUI.main(args);
    }
}
