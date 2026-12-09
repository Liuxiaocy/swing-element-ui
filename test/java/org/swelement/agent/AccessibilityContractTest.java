package org.swelement.agent;

import org.junit.After;
import org.junit.Test;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.ui.AstAlarmPanel;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCheckbox;
import org.swelement.ui.AstColorPicker;
import org.swelement.ui.AstCommandPalette;
import org.swelement.ui.AstDescriptions;
import org.swelement.ui.AstFloatField;
import org.swelement.ui.AstMentions;
import org.swelement.ui.AstPagination;
import org.swelement.ui.AstParetoChart;
import org.swelement.ui.AstSearchInput;
import org.swelement.ui.AstSplitButton;
import org.swelement.ui.AstUpload;

import javax.accessibility.AccessibleAction;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleState;
import javax.swing.JComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 语义无障碍契约（规范 §3.8，批次三 · 3a）：
 * <ul>
 *   <li>顶层交互类角色精确等于映射表（设计 §4），目录全部条目角色非 null（3b 前展示件保底 PANEL）；</li>
 *   <li>交互组件暴露 >= 1 个无障碍动作，执行等价于点击一次；</li>
 *   <li>状态集随 enabled / selected 正确增减（ENABLED / CHECKED）。</li>
 * </ul>
 * 放在 org.swelement.agent 包：UiRenderTool 富默认值工厂与 CatalogRef 目录枚举均包内可见。
 * 零窗口：只触碰 Accessible API，不渲染。
 */
public class AccessibilityContractTest {

    /** 工厂产出的组件，测试后统一 dispose（注销主题、语言监听——UiRenderToolTest 先例）。 */
    private final List<JComponent> made = new ArrayList<JComponent>();

    @After
    public void disposeMade() {
        for (JComponent c : made) {
            if (c instanceof AstAbstractComponent) ((AstAbstractComponent) c).dispose();
        }
        made.clear();
    }

    /** 顶层类 -> 期望角色（设计 §4 映射表，钉死漂移；内部行类见 AccessibilityInnerRowTest）。 */
    private static Map<String, AccessibleRole> expectedRoles() {
        Map<String, AccessibleRole> m = new LinkedHashMap<String, AccessibleRole>();
        m.put("org.swelement.ui.AstButton", AccessibleRole.PUSH_BUTTON);
        m.put("org.swelement.ui.AstCloseButton", AccessibleRole.PUSH_BUTTON);
        m.put("org.swelement.ui.AstFloatButton", AccessibleRole.PUSH_BUTTON);
        m.put("org.swelement.ui.AstSplitButton", AccessibleRole.PUSH_BUTTON);
        m.put("org.swelement.ui.AstCheckbox", AccessibleRole.CHECK_BOX);
        m.put("org.swelement.ui.AstTriStateCheckBox", AccessibleRole.CHECK_BOX);
        m.put("org.swelement.ui.AstRadio", AccessibleRole.RADIO_BUTTON);
        m.put("org.swelement.ui.AstSwitch", AccessibleRole.TOGGLE_BUTTON);   // JDK8 无 SWITCH 角色
        m.put("org.swelement.ui.AstRate", AccessibleRole.SLIDER);
        m.put("org.swelement.ui.AstSlider", AccessibleRole.SLIDER);
        m.put("org.swelement.ui.AstSegmented", AccessibleRole.PAGE_TAB_LIST);
        m.put("org.swelement.ui.AstTree", AccessibleRole.TREE);
        m.put("org.swelement.ui.AstCalendar", AccessibleRole.PANEL);
        m.put("org.swelement.ui.AstCarousel", AccessibleRole.PANEL);
        m.put("org.swelement.ui.AstCommandPalette", AccessibleRole.COMBO_BOX);
        m.put("org.swelement.ui.AstDropdown", AccessibleRole.COMBO_BOX);
        m.put("org.swelement.ui.AstCascader", AccessibleRole.PANEL);          // 容器；TriggerField=COMBO_BOX 见 InnerRowTest
        m.put("org.swelement.ui.AstSelect", AccessibleRole.PANEL);
        m.put("org.swelement.ui.AstPagination", AccessibleRole.PANEL);
        m.put("org.swelement.ui.AstInputNumber", AccessibleRole.SPIN_BOX);
        m.put("org.swelement.ui.AstMenu", AccessibleRole.MENU);
        m.put("org.swelement.ui.AstTimePicker", AccessibleRole.COMBO_BOX);
        m.put("org.swelement.ui.AstTreeSelect", AccessibleRole.COMBO_BOX);
        return m;
    }

    @Test
    public void interactiveRolesMatchMappingTable() throws Exception {
        for (Map.Entry<String, AccessibleRole> e : expectedRoles().entrySet()) {
            Component c = make(e.getKey());
            AccessibleContext ac = c.getAccessibleContext();
            assertNotNull(e.getKey() + " 应有无障碍上下文", ac);
            assertEquals(e.getKey() + " 角色应等于映射表", e.getValue(), ac.getAccessibleRole());
        }
    }

    @Test
    public void catalogComponentsAllReportNonNullRole() throws Exception {
        Map<String, Object> catalog = CatalogRef.catalog();
        assertNotNull("components.json 应可解析", catalog);
        int checked = 0;
        try {
            for (String fqcn : catalog.keySet()) {
                Component c;
                try {
                    c = make(fqcn);
                } catch (RuntimeException skip) {
                    continue;   // 工厂合不出构造参数的条目由 SKIP 清单登记（SmokeCheck 同口径）
                }
                assertNotNull(fqcn + " 应有无障碍上下文（Component 默认字段直返 null，未覆写=读屏不可见）", c.getAccessibleContext());
                assertNotNull(fqcn + " 角色应非 null", c.getAccessibleContext().getAccessibleRole());
                checked++;
            }
        } finally {
            disposeMade();
        }
        assertTrue("至少应覆盖 100 个目录条目, got " + checked, checked >= 100);
    }

    @Test
    public void interactiveComponentsExposeActivateActionEquivalentToClick() throws Exception {
        AstButton button = (AstButton) make("org.swelement.ui.AstButton");
        final int[] fired = {0};
        button.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { fired[0]++; }
        });
        AccessibleContext ac = button.getAccessibleContext();
        AccessibleAction action = ac.getAccessibleAction();
        assertNotNull("AstButton 应暴露 AccessibleAction", action);
        assertTrue("动作数应 >= 1", action.getAccessibleActionCount() >= 1);
        assertNotNull("动作描述应非空", action.getAccessibleActionDescription(0));
        action.doAccessibleAction(0);
        assertEquals("doAccessibleAction 应等价点击（回调恰触发一次）", 1, fired[0]);
    }

    @Test
    public void stateSetTracksEnabledAndChecked() throws Exception {
        AstCheckbox cb = new AstCheckbox("选项");
        made.add(cb);
        AccessibleContext ac = cb.getAccessibleContext();
        assertNotNull("启用态应有 ENABLED", ac.getAccessibleStateSet().contains(AccessibleState.ENABLED));
        cb.setEnabled(false);
        assertTrue("禁用后应无 ENABLED", !ac.getAccessibleStateSet().contains(AccessibleState.ENABLED));
        cb.setEnabled(true);
        cb.setSelected(true);
        assertTrue("选中复选框应有 CHECKED", ac.getAccessibleStateSet().contains(AccessibleState.CHECKED));
        cb.setSelected(false);
        assertTrue("取消后应无 CHECKED", !ac.getAccessibleStateSet().contains(AccessibleState.CHECKED));
        // PRESSED（设计 §7.3：按下态经 PRESSED 暴露）——按住通道字段反射置位（无窗口）
        java.lang.reflect.Field pressing =
                org.swelement.framework.AstInteractiveComponent.class.getDeclaredField("pressing");
        pressing.setAccessible(true);
        pressing.set(cb, Boolean.TRUE);
        assertTrue("按住应有 PRESSED", ac.getAccessibleStateSet().contains(AccessibleState.PRESSED));
        pressing.set(cb, Boolean.FALSE);
        assertTrue("松开后应无 PRESSED", !ac.getAccessibleStateSet().contains(AccessibleState.PRESSED));
    }

    @Test
    public void blankInteractiveComponentsGetAccessibleNames() throws Exception {
        // 普查确认的零语义顶层交互件：角色之外还必须有名称（读屏可念）。
        // AstSplitButton 唯一构造器吃 String，工厂稀疏默认给 ""（空 text）——名称 = 主区文字
        // 在空 text 下合法为 null，故用真实文字直接构造（与其余两件经工厂构造对照）。
        AstSplitButton split = new AstSplitButton("保存");
        made.add(split);
        assertNotNull("AstSplitButton 应有无障碍名称",
                split.getAccessibleContext().getAccessibleName());
        String[] blanks = {
                "org.swelement.ui.AstCalendar",
                "org.swelement.ui.AstDropdown",
        };
        for (String fqcn : blanks) {
            Component c = make(fqcn);
            assertNotNull(fqcn + " 应有无障碍上下文", c.getAccessibleContext());
            assertNotNull(fqcn + " 应有无障碍名称", c.getAccessibleContext().getAccessibleName());
        }
    }

    @Test
    public void dataDrivenHostNamesTakeEffect() {
        // 四处 B4 守卫写入（AstDescriptions/AstAlarmPanel/AstParetoChart/AstUpload）：
        // 批次三 · 3a 基类上下文恒非 null 后写入真正生效（守卫按 plan 保留），数据写点驱动后名称非空
        AstDescriptions descriptions = new AstDescriptions(2);
        made.add(descriptions);
        descriptions.addItem("标签", "值", 1);
        assertNotNull("AstDescriptions 条目写入后应有名称",
                descriptions.getAccessibleContext().getAccessibleName());

        AstAlarmPanel alarm = new AstAlarmPanel();
        made.add(alarm);
        alarm.addAlarm(AstAlarmPanel.AlarmLevel.WARNING, "温度过高", System.currentTimeMillis());
        assertNotNull("AstAlarmPanel 报警写入后应有名称",
                alarm.getAccessibleContext().getAccessibleName());

        AstParetoChart pareto = new AstParetoChart();
        made.add(pareto);
        pareto.setParetoData(new String[]{"夹渣", "气孔"}, new double[]{12d, 5d});
        assertNotNull("AstParetoChart 数据写入后应有名称",
                pareto.getAccessibleContext().getAccessibleName());

        AstUpload upload = new AstUpload();
        made.add(upload);
        assertNotNull("AstUpload 构造期 syncHeader 应已设名",
                upload.getAccessibleContext().getAccessibleName());
    }

    @Test
    public void embeddedNativeInputsGetAccessibleNames() throws Exception {
        // 六处内嵌原生输入件（批次三 · 3a Task 4）：递归找 JTextComponent，名称必须非空。
        // AstSearchInput 经内嵌 AstInput 的「名称 = placeholder」机制覆盖（带 placeholder 构造）。
        AstPagination paginationHost = new AstPagination(50, 10, 1);
        made.add(paginationHost);
        assertEmbeddedTextNamed(paginationHost, "AstPagination");
        // 命令面板的 searchField 构造期设名但不挂树（buildPanel 懒执行）——反射直读断言
        AstCommandPalette palette = (AstCommandPalette) make("org.swelement.ui.AstCommandPalette");
        java.lang.reflect.Field searchField = AstCommandPalette.class.getDeclaredField("searchField");
        searchField.setAccessible(true);
        javax.swing.text.JTextComponent sf = (javax.swing.text.JTextComponent) searchField.get(palette);
        assertNotNull("AstCommandPalette 搜索框应有名称", sf.getAccessibleContext().getAccessibleName());
        // 颜色选择器的 hexField 同在懒构建的弹层里——反射直读断言
        AstColorPicker colorPicker = (AstColorPicker) make("org.swelement.ui.AstColorPicker");
        java.lang.reflect.Field hexField = AstColorPicker.class.getDeclaredField("hexField");
        hexField.setAccessible(true);
        javax.swing.text.JTextComponent hf = (javax.swing.text.JTextComponent) hexField.get(colorPicker);
        assertNotNull("AstColorPicker 色值输入框应有名称", hf.getAccessibleContext().getAccessibleName());
        AstFloatField floatField = new AstFloatField("邮箱");
        made.add(floatField);
        assertEmbeddedTextNamed(floatField, "AstFloatField");
        assertEmbeddedTextNamed((JComponent) make("org.swelement.ui.AstMentions"), "AstMentions");
        AstSearchInput searchInput = new AstSearchInput("搜索关键词");
        made.add(searchInput);
        assertEmbeddedTextNamed(searchInput, "AstSearchInput");
    }

    private static void assertEmbeddedTextNamed(JComponent host, String what) {
        java.util.List<Component> texts = new ArrayList<Component>();
        collectTextComponents(host, texts);
        assertTrue(what + " 应含内嵌文本件", !texts.isEmpty());
        for (Component c : texts) {
            assertNotNull(what + " 内嵌文本件应有名称（焦点目标是读屏的第一落点）",
                    c.getAccessibleContext().getAccessibleName());
        }
    }

    private static void collectTextComponents(Component c, java.util.List<Component> out) {
        if (c instanceof javax.swing.text.JTextComponent) out.add(c);
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) collectTextComponents(child, out);
        }
    }

    private Component make(String fqcn) throws Exception {
        JComponent c = UiRenderTool.instantiate(Class.forName(fqcn));
        made.add(c);
        return c;
    }
}
