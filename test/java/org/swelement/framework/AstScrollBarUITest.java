package org.swelement.framework;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JScrollBar;
import javax.swing.UIManager;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;
import org.swelement.ui.AstButton;

/**
 * 主题化滚动条 UI 的位置（2026-12-08）：实现放在 framework 包，因为组件基类 {@link AstAbstractComponent}
 * 在每个组件的构造器里全局安装它，而 framework 不得引用 ui（规范 §2.1）。ui 包的同名类保留为废弃的
 * 转发别名，六个公共静态方法原样可用。
 * <p>
 * 行为变更：滚动条的 UI 从此是 {@code org.swelement.framework.AstScrollBarUI} 的实例，
 * {@code getUI() instanceof org.swelement.ui.AstScrollBarUI} 不再成立。
 * 不断言像素，不开窗口。
 */
public class AstScrollBarUITest {

    @After
    public void leaveNothingInstalledGlobally() {
        AstScrollBarUI.restore();   // 不依赖测试先后：离开本类时 UIManager 里没有本库的滚动条 UI
    }

    @Test
    public void baseClassInstallsTheFrameworkImplementation() {
        AstScrollBarUI.restore();
        Assert.assertFalse("前置：回退之后 UIManager 里不是本库的滚动条 UI",
                String.valueOf(UIManager.getDefaults().get("ScrollBarUI")).contains("AstScrollBarUI"));
        AstButton button = new AstButton("");   // 任意一个组件的构造都会让基类做一次全局安装
        button.dispose();
        Assert.assertEquals(AstScrollBarUI.class.getName(), UIManager.getDefaults().get("ScrollBarUI"));
        Assert.assertTrue(new JScrollPane(new JPanel()).getVerticalScrollBar().getUI() instanceof AstScrollBarUI);
    }

    @SuppressWarnings("deprecation")
    @Test
    public void oldNameForwardsToTheFrameworkImplementation() {
        AstScrollBarUI.restore();   // 从「没装」起步，下面的断言才证明得了转发
        JScrollPane pane = new JScrollPane(new JPanel());
        Assert.assertFalse(pane.getVerticalScrollBar().getUI() instanceof AstScrollBarUI);
        org.swelement.ui.AstScrollBarUI.install(pane);
        Assert.assertTrue(pane.getVerticalScrollBar().getUI() instanceof AstScrollBarUI);
        Assert.assertTrue(pane.getHorizontalScrollBar().getUI() instanceof AstScrollBarUI);
        Assert.assertEquals(8, pane.getVerticalScrollBar().getPreferredSize().width);
        Assert.assertEquals(16, pane.getVerticalScrollBar().getUnitIncrement());
        Assert.assertTrue(org.swelement.ui.AstScrollBarUI.createUI(new JScrollBar()) instanceof AstScrollBarUI);
        try {
            org.swelement.ui.AstScrollBarUI.installGlobally();
            Assert.assertTrue(new JScrollBar().getUI() instanceof AstScrollBarUI);
        } finally {
            AstScrollBarUI.restore();   // 新旧两个名字共用同一份安装现场
        }
        Assert.assertFalse(new JScrollPane(new JPanel()).getVerticalScrollBar().getUI() instanceof AstScrollBarUI);
        org.swelement.ui.AstScrollBarUI.selfCheck();   // 旧入口照常可用（JUnit 入口不带 -ea，断言不生效，代码路径照跑）
    }

    @SuppressWarnings("deprecation")
    @Test
    public void oldNameKeepsItsPublicSurfaceAndStaysUninstantiable() throws Exception {
        Class<?> old = org.swelement.ui.AstScrollBarUI.class;
        Assert.assertTrue("旧名标了 @Deprecated", old.isAnnotationPresent(Deprecated.class));
        Assert.assertSame("父类不变", BasicScrollBarUI.class, old.getSuperclass());
        for (Constructor<?> c : old.getDeclaredConstructors()) {
            Assert.assertFalse("旧名一直不可实例化", Modifier.isPublic(c.getModifiers()));
        }
        Set<String> names = new HashSet<String>();
        for (Method m : old.getDeclaredMethods()) {
            if (Modifier.isPublic(m.getModifiers())) names.add(m.getName());
        }
        Assert.assertEquals(new HashSet<String>(Arrays.asList(
                "createUI", "installGlobally", "restore", "install", "selfCheck", "main")), names);
        // 返回类型逐个核对；参数类型由 getMethod 的查找隐含
        Assert.assertEquals(ComponentUI.class, old.getMethod("createUI", JComponent.class).getReturnType());
        Assert.assertSame(void.class, old.getMethod("install", JScrollPane.class).getReturnType());
        Assert.assertSame(void.class, old.getMethod("installGlobally").getReturnType());
        Assert.assertSame(void.class, old.getMethod("restore").getReturnType());
        Assert.assertSame(void.class, old.getMethod("selfCheck").getReturnType());
        Assert.assertSame(void.class, old.getMethod("main", String[].class).getReturnType());
    }
}
