package org.swelement.ui;

import org.junit.After;
import org.junit.Test;
import org.swelement.framework.AstAbstractComponent;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 内部交互行类的无障碍契约（批次三 · 3a，设计 §4 映射表的后 9 行）。
 * 行类是私有内部类：经父组件构造 + 反射读私有成员/调私有重建方法取出行实例
 * （仅测试通道使用；断言面与顶层类一致——角色精确、动作 >= 1、名称非空）。
 */
public class AccessibilityInnerRowTest {

    /** 直构/反射构造的组件，测试后统一 dispose（注销主题、语言监听——UiRenderToolTest 先例）。 */
    private final List<JComponent> made = new ArrayList<JComponent>();

    @After
    public void disposeMade() {
        for (JComponent c : made) {
            if (c instanceof AstAbstractComponent) ((AstAbstractComponent) c).dispose();
        }
        made.clear();
    }

    private void track(JComponent c) {
        made.add(c);
    }

    @Test
    public void cascaderTriggerAndRows() throws Exception {
        AstCascader.Option hd = new AstCascader.Option("华东");
        hd.addChild(new AstCascader.Option("上海"));
        AstCascader cascader = new AstCascader(java.util.Collections.singletonList(hd), 1);
        track(cascader);
        JComponent trigger = findBySimpleName(cascader, "TriggerField");
        assertRow(trigger, "AstCascader$TriggerField", AccessibleRole.COMBO_BOX);

        invoke(cascader, "rebuildColumns");
        List<?> columns = cast(field(cascader, "columns"), List.class);
        assertTrue("级联列应已重建", columns.size() >= 1);
        JComponent row = findBySimpleName((Container) columns.get(0), "CascaderRow");
        assertRow(row, "AstCascader$CascaderRow", AccessibleRole.LIST_ITEM);
    }

    @Test
    public void dropdownItemRows() throws Exception {
        AstDropdown dropdown = new AstDropdown("菜单",
                new AstDropdown.Item[]{ new AstDropdown.Item("正常", null) });
        track(dropdown);
        List<?> rows = cast(field(dropdown, "rows"), List.class);
        assertTrue("下拉行应已构建", rows.size() >= 1);
        assertRow((JComponent) rows.get(0), "AstDropdown$ItemRow", AccessibleRole.LIST_ITEM);
    }

    @Test
    public void paginationPageButtons() throws Exception {
        AstPagination pagination = new AstPagination(50, 10, 1);
        track(pagination);
        List<JComponent> buttons = findAllBySimpleName(pagination, "PageButton");
        assertTrue("分页应含页码按钮", buttons.size() >= 3);
        for (JComponent b : buttons) {
            assertRow(b, "AstPagination$PageButton", AccessibleRole.PUSH_BUTTON);
        }
    }

    @Test
    public void menuSubItems() throws Exception {
        // SubMenuItem 只在横向 flyout（openSubmenuAt）创建——竖向是自绘，无组件实例。
        // 构造器仅字段赋值/动画通道登记/监听挂接（无窗口副作用），经反射直接构造：
        AstMenu menu = new AstMenu();
        menu.setMode(AstMenu.MODE_HORIZONTAL);
        track(menu);
        Class<?> cls = Class.forName("org.swelement.ui.AstMenu$SubMenuItem");
        java.lang.reflect.Constructor<?> ctor = cls.getDeclaredConstructor(
                AstMenu.class, String.class, Runnable.class, int.class, int.class);
        ctor.setAccessible(true);
        List<JComponent> subs = new ArrayList<JComponent>();
        subs.add(trackCast(ctor.newInstance(menu, "快速入门", null, 0, 0)));
        subs.add(trackCast(ctor.newInstance(menu, "开发者指南", null, 0, 1)));
        for (JComponent s : subs) {
            assertRow(s, "AstMenu$SubMenuItem", AccessibleRole.MENU_ITEM);
        }
    }

    @Test
    public void inputNumberStepButtons() throws Exception {
        AstInputNumber number = new AstInputNumber(0, 100, 1, 50);
        track(number);
        List<JComponent> steps = findAllBySimpleName(number, "StepButton");
        assertEquals("步进按钮应有 +/- 两枚", 2, steps.size());
        for (JComponent s : steps) {
            assertRow(s, "AstInputNumber$StepButton", AccessibleRole.PUSH_BUTTON);
        }
    }

    @Test
    public void formFieldContainer() throws Exception {
        AstForm form = new AstForm();
        track(form);
        form.addField("名称", new AstInput("占位"));
        JComponent fieldRow = findBySimpleName(form, "FormField");
        assertRow(fieldRow, "AstForm$FormField", AccessibleRole.PANEL);
    }

    @Test
    public void selectOptionAndSelectAllRows() throws Exception {
        // 选项行由 layoutWindow 按视口窗口化实例化（依赖视口尺寸），SelectAllRow 挂弹层
        // NORTH——零窗口测试均不可达，与 menuSubItems 同口径经反射构造：
        // OptionRow(Option) / SelectAllRow()，构造器无窗口副作用。
        AstSelect multi = new AstSelect(true, false);
        track(multi);
        AstSelect.Option bj = new AstSelect.Option("北京", "bj");
        Class<?> rowCls = Class.forName("org.swelement.ui.AstSelect$OptionRow");
        java.lang.reflect.Constructor<?> rowCtor =
                rowCls.getDeclaredConstructor(AstSelect.class, AstSelect.Option.class);
        rowCtor.setAccessible(true);
        assertRow(trackCast(rowCtor.newInstance(multi, bj)), "AstSelect$OptionRow", AccessibleRole.LIST_ITEM);

        Class<?> allCls = Class.forName("org.swelement.ui.AstSelect$SelectAllRow");
        java.lang.reflect.Constructor<?> allCtor = allCls.getDeclaredConstructor(AstSelect.class);
        allCtor.setAccessible(true);
        assertRow(trackCast(allCtor.newInstance(multi)), "AstSelect$SelectAllRow", AccessibleRole.CHECK_BOX);
    }

    private static void assertRow(JComponent row, String what, AccessibleRole role) {
        assertNotNull(what + " 实例应能取到", row);
        AccessibleContext ac = row.getAccessibleContext();
        assertNotNull(what + " 应有无障碍上下文", ac);
        assertEquals(what + " 角色应等于映射表", role, ac.getAccessibleRole());
        assertNotNull(what + " 应暴露动作", ac.getAccessibleAction());
        assertTrue(what + " 动作数应 >= 1", ac.getAccessibleAction().getAccessibleActionCount() >= 1);
        assertNotNull(what + " 应有无障碍名称", ac.getAccessibleName());
    }

    /** 反射构造产物转型并登记 dispose。 */
    private JComponent trackCast(Object o) {
        JComponent c = (JComponent) o;
        track(c);
        return c;
    }

    private static Object field(Object owner, String name) throws Exception {
        Field f = owner.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(owner);
    }

    private static Object invoke(Object owner, String name, Object... args) throws Exception {
        Class<?>[] types = new Class<?>[args.length];
        for (int i = 0; i < args.length; i++) types[i] = args[i].getClass();
        Method m = owner.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(owner, args);
    }

    @SuppressWarnings("unchecked")
    private static <T> T cast(Object o, Class<T> type) {
        return type.cast(o);
    }

    private static JComponent findBySimpleName(Container root, String simpleName) {
        List<JComponent> all = findAllBySimpleName(root, simpleName);
        return all.isEmpty() ? null : all.get(0);
    }

    private static List<JComponent> findAllBySimpleName(Container root, String simpleName) {
        List<JComponent> out = new ArrayList<JComponent>();
        walk(root, simpleName, out);
        return out;
    }

    private static void walk(Container c, String simpleName, List<JComponent> out) {
        for (Component ch : c.getComponents()) {
            if (simpleName.equals(ch.getClass().getSimpleName()) && ch instanceof JComponent) {
                out.add((JComponent) ch);
            }
            if (ch instanceof Container) walk((Container) ch, simpleName, out);
        }
    }
}
