package org.swelement.demo.showcase;

import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCheckbox;
import org.swelement.ui.AstPagination;
import org.swelement.ui.AstRadio;
import org.swelement.ui.AstRate;
import org.swelement.ui.AstSection;
import org.swelement.ui.AstSegmented;
import org.swelement.ui.AstSlider;
import org.swelement.ui.AstSwitch;
import org.swelement.ui.AstTriStateCheckBox;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.util.function.Supplier;

import static org.swelement.demo.showcase.ShowcaseKit.CAT_A11Y;
import static org.swelement.demo.showcase.ShowcaseKit.lblWrap;
import static org.swelement.demo.showcase.ShowcaseKit.reg;
import static org.swelement.demo.showcase.ShowcaseKit.row;
import static org.swelement.demo.showcase.ShowcaseKit.vstack;

/**
 * Showcase「demo.category.a11y」分类页（批次三 · 3a）：读屏语义演示——
 * 交互件的角色（AccessibleRole）/ 名称（AccessibleName）/ 状态（AccessibleStateSet）
 * 与状态切换的实时播报演示；NVDA 人工验收步骤见 {@code docs/testing/nvda-checklist.md}。
 * 注册键 {@code A11yDemo} 非组件条目（不进 EXPECTED_COMPONENTS 覆盖清单，
 * 与概览页同为演示入口）。
 */
public final class A11yPages {
    private A11yPages() { }

    /** 注册本分类示例条目（单条：无障碍演示页）。 */
    public static void register() {
        reg(CAT_A11Y, "A11yDemo", AstMessages.get("demo.component.a11y"),
                AstMessages.get("demo.keywords.a11y"),
                new Supplier<JComponent>() { public JComponent get() { return demoA11y(); } });
    }

    /** 无障碍演示页：语义说明区 + 交互件状态区（启用/选中实时切换）。 */
    private static JComponent demoA11y() {
        JPanel page = vstack();

        // ---- ① 语义说明区：读屏朗读口径 ----
        AstSection intro = new AstSection(AstMessages.get("demo.a11y.section-title"),
                AstMessages.get("demo.a11y.section-desc"));
        intro.add(lblWrap(AstMessages.get("demo.a11y.section-hint")));
        page.add(intro);

        // ---- ② 交互件与状态区：读屏听角色/名称/状态，切换钮实时改变 ENABLED/CHECKED ----
        AstSection controls = new AstSection(AstMessages.get("demo.a11y.controls-title"),
                AstMessages.get("demo.a11y.controls-desc"));

        final AstButton button = new AstButton(AstMessages.get("demo.a11y.btn-primary"),
                AstButton.Type.PRIMARY, false);
        final AstSwitch sw = new AstSwitch();
        final AstCheckbox checkbox = new AstCheckbox(AstMessages.get("demo.a11y.checkbox"));
        final AstRadio radio = new AstRadio(AstMessages.get("demo.a11y.radio"));
        final AstTriStateCheckBox triState = new AstTriStateCheckBox(AstMessages.get("demo.a11y.tristate"));
        final AstSlider slider = new AstSlider(0, 100, 40);
        final AstRate rate = new AstRate(5, false, 3f);
        final AstSegmented segmented = new AstSegmented();
        segmented.addItem(AstMessages.get("demo.a11y.seg-day"));
        segmented.addItem(AstMessages.get("demo.a11y.seg-week"));
        segmented.addItem(AstMessages.get("demo.a11y.seg-month"));
        segmented.setSelectedIndex(1);
        final AstPagination pagination = new AstPagination(50, 10, 1);

        controls.add(row(null, button, sw));
        controls.add(row(null, checkbox, radio, triState));
        controls.add(row(AstMessages.get("demo.a11y.row-slider"), slider));
        controls.add(row(AstMessages.get("demo.a11y.row-rate"), rate));
        controls.add(row(AstMessages.get("demo.a11y.row-segmented"), segmented));
        controls.add(row(AstMessages.get("demo.a11y.row-pagination"), pagination));

        // 状态切换钮（演示 StateSet 增减的实时播报）
        final AstButton toggleEnabled = new AstButton(AstMessages.get("demo.a11y.toggle-enabled"),
                AstButton.Type.DEFAULT, false);
        toggleEnabled.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                boolean enable = !button.isEnabled();
                button.setEnabled(enable);
                sw.setEnabled(enable);
                checkbox.setEnabled(enable);
                radio.setEnabled(enable);
                triState.setEnabled(enable);
                slider.setEnabled(enable);
                rate.setEnabled(enable);
                segmented.setEnabled(enable);
                pagination.setEnabled(enable);
            }
        });
        final AstButton toggleChecked = new AstButton(AstMessages.get("demo.a11y.toggle-checked"),
                AstButton.Type.DEFAULT, false);
        toggleChecked.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                checkbox.setSelected(!checkbox.isSelected());
                radio.setSelected(!radio.isSelected());
                sw.setSelected(!sw.isSelected());
                triState.doClick();   // 三态循环：未选 → 半选 → 全选
            }
        });
        controls.add(row(null, toggleEnabled, toggleChecked));
        page.add(controls);

        // ---- ③ 验收清单指引 ----
        AstSection checklist = new AstSection(AstMessages.get("demo.a11y.checklist-title"),
                AstMessages.get("demo.a11y.checklist-desc"));
        checklist.add(lblWrap(AstMessages.get("demo.a11y.checklist-hint")));
        page.add(checklist);

        return page;
    }
}
