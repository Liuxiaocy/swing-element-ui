# 批次三 · 3a：交互件语义无障碍 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** 基类提供角色/状态/名称/动作的统一无障碍实现，28 个交互类声明具体角色并完成名称迁移（状态走 StateSet），修复死代码与内嵌件名称，JUnit 门禁钉 + 无障碍演示页 + NVDA 验收清单。

**Architecture:** `AstAbstractComponent` 钩子式惰性 `AccessibleAstComponent`（角色钩子 + 名称钩子），`AstInteractiveComponent` 加 `AccessibleAstInteractive`（StateSet 补 PRESSED/选中态、AccessibleAction 转发 `doClick()`）；组件层只覆写 `accessibleRole()` / `selectedAccessibleState()` / `accessibleName()`；契约测试零窗口反射实例化 + 父组件挖掘内部行类。

**Tech Stack:** Java 8（Swing `javax.accessibility`）、JUnit 4（`org.junit.Assert`）、Python 3（门禁脚本）。

**Spec:** `docs/superpowers/specs/2026-12-09-accessibility-3a-design.md`

## Global Constraints

- 严格遵循 `AGENTS.md` 与规范：存量 `selfCheck` 冻结（只改已有断言）；新检查全部写 JUnit（零窗口、不依赖系统语言/字符集/字体栅格、跨 JDK 8/11/17/21）。
- 产品代码零运行期 `assert`；Java 注释不得含 `\uXXXX` 字面转义；换行 CRLF。
- JDK 8 `AccessibleRole` 无 `SWITCH`——`AstSwitch` 用 `TOGGLE_BUTTON`。
- 编译/自检串行；不杀非自己启动的 Java 进程；全量门禁在最后一次跟踪文件变更之后、提交之前跑；提交格式 `<type>(<scope>): 中文描述`；实现者不提交。
- i18n 键三处同步（基础包 + en + ja 或现有语言包全集）；临时脚本走主仓 `tmp-scratch/`。

---

### Task 1: 契约测试先行（RED）

**Files:**
- Create: `test/java/org/swelement/framework/AccessibilityContractTest.java`
  （执行修订：实际落 `test/java/org/swelement/agent/AccessibilityContractTest.java`——
  `UiRenderTool.instantiate` 与 `CatalogRef.catalog()` 均为 org.swelement.agent 包内可见，
  契约测试须同包；与 UiRenderToolTest 同包先例一致）
- Create: `test/java/org/swelement/ui/AccessibilityInnerRowTest.java`

**Interfaces:**
- Consumes: `UiRenderTool` 工厂（`org.swelement.agent`，富默认值实例化）、`ThemeManager`、`AstMessages.get`。
- Produces: 角色映射表常量（两测试类各自内联，见下）供实现期对照。

- [x] **Step 1: 写 `AccessibilityContractTest`（顶层交互类 + 展示件保底）**

```java
package org.swelement.framework;

import org.junit.Test;
import org.swelement.agent.UiRenderTool;
import org.swelement.core.theme.ThemeManager;

import javax.accessibility.AccessibleAction;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleState;
import javax.accessibility.AccessibleStateSet;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 语义无障碍契约（规范 §3.8，批次三 · 3a）：
 * 角色精确映射 + 交互动作 >= 1 且执行等价点击 + 状态集随 enabled/selected 正确增减。
 * 零窗口：只触碰 Accessible API，不渲染。
 */
public class AccessibilityContractTest {

    /** 顶层交互类 -> 期望角色（设计 §4 映射表，钉死漂移）。 */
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
        m.put("org.swelement.ui.AstCascader", AccessibleRole.PANEL);          // 容器；TriggerField 是 COMBO_BOX（InnerRowTest 钉）
        m.put("org.swelement.ui.AstSelect", AccessibleRole.PANEL);
        m.put("org.swelement.ui.AstPagination", AccessibleRole.PANEL);
        m.put("org.swelement.ui.AstInputNumber", AccessibleRole.SPIN_BOX);
        m.put("org.swelement.ui.AstMenu", AccessibleRole.MENU);
        m.put("org.swelement.ui.AstTimePicker", AccessibleRole.COMBO_BOX);
        m.put("org.swelement.ui.AstTreeSelect", AccessibleRole.COMBO_BOX);
        return m;
    }

    @Test
    public void interactiveRolesMatchMappingTable() {
        for (Map.Entry<String, AccessibleRole> e : expectedRoles().entrySet()) {
            Object c = instantiate(e.getKey());
            AccessibleContext ac = ((java.awt.Component) c).getAccessibleContext();
            assertNotNull(e.getKey() + " 应有无障碍上下文", ac);
            assertEquals(e.getKey() + " 角色应等于映射表", e.getValue(), ac.getAccessibleRole());
        }
    }

    @Test
    public void catalogComponentsAllReportNonNullRole() {
        // 全目录条目：3b 前展示件保底 PANEL；断言非 null 防漂移（UiRenderTool.instantiate 全量）
        int checked = 0;
        for (String fqcn : org.swelement.agent.Catalog.entries()) {   // 执行期以 components.json 实际入口为准
            Object c = instantiate(fqcn);
            if (c instanceof java.awt.Component) {
                assertNotNull(fqcn + " 角色应非 null",
                        ((java.awt.Component) c).getAccessibleContext().getAccessibleRole());
                checked++;
            }
        }
        assertTrue("至少应覆盖 100 个目录条目, got " + checked, checked >= 100);
    }

    @Test
    public void interactiveComponentsExposeActivateActionEquivalentToClick() {
        Object button = instantiate("org.swelement.ui.AstButton");
        final int[] fired = {0};
        ((org.swelement.ui.AstButton) button).addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { fired[0]++; }
        });
        AccessibleContext ac = ((java.awt.Component) button).getAccessibleContext();
        AccessibleAction action = ac.getAccessibleAction();
        assertNotNull("AstButton 应暴露 AccessibleAction", action);
        assertTrue("动作数应 >= 1", action.getAccessibleActionCount() >= 1);
        assertNotNull("动作描述应非空", action.getAccessibleActionDescription(0));
        action.doAccessibleAction(0);
        assertEquals("doAccessibleAction 应等价点击（回调触发一次）", 1, fired[0]);
    }

    @Test
    public void stateSetTracksEnabledAndSelected() {
        org.swelement.ui.AstCheckbox cb = new org.swelement.ui.AstCheckbox("选项");
        AccessibleContext ac = cb.getAccessibleContext();
        assertTrue("启用态应有 ENABLED", ac.getAccessibleStateSet().contains(AccessibleState.ENABLED));
        cb.setEnabled(false);
        assertTrue("禁用后应无 ENABLED", !ac.getAccessibleStateSet().contains(AccessibleState.ENABLED));
        cb.setEnabled(true);
        cb.setSelected(true);
        assertTrue("选中复选框应有 CHECKED", ac.getAccessibleStateSet().contains(AccessibleState.CHECKED));
        cb.setSelected(false);
        assertTrue("取消后应无 CHECKED", !ac.getAccessibleStateSet().contains(AccessibleState.CHECKED));
    }

    private static Object instantiate(String fqcn) {
        try {
            return UiRenderTool.instantiate(Class.forName(fqcn));
        } catch (ClassNotFoundException e) {
            throw new AssertionError("类不存在: " + fqcn, e);
        }
    }
}
```

注：`org.swelement.agent.Catalog.entries()` 若不存在等价入口，改读 `docs/generated/components.json`
（测试工作目录 = 仓库根）或复用 `UiRenderTool` 已有的目录枚举——执行期以现有 API 为准，
保持「全目录条目断言」语义不变。

- [x] **Step 2: 写 `AccessibilityInnerRowTest`（9 个内部行类，包内可见挖掘）**

覆盖：`AstCascader$TriggerField`(COMBO_BOX)、`AstCascader$CascaderRow`(LIST_ITEM)、
`AstDropdown$ItemRow`(LIST_ITEM)、`AstPagination$PageButton`(PUSH_BUTTON)、`AstMenu$SubMenuItem`(MENU_ITEM)、
`AstInputNumber$StepButton`(PUSH_BUTTON)、`AstForm$FormField`(PANEL)、`AstSelect$SelectAllRow`(CHECK_BOX)、
`AstSelect$OptionRow`(LIST_ITEM)。构造父组件后经包内 API（`rebuildList` / `rows` / `getComponents()` 递归）
取出实例断言角色与 `getAccessibleActionCount() >= 1`。

- [x] **Step 3: 跑两套测试确认 RED**

```bash
python tmp-scratch/run-test-full.py "D:\Program Files\code\swing-element-ui-wt" test/java/org/swelement/framework/AccessibilityContractTest.java org.swelement.framework.AccessibilityContractTest tmp-scratch/red-a11y1.txt
python tmp-scratch/run-test-full.py "D:\Program Files\code\swing-element-ui-wt" test/java/org/swelement/ui/AccessibilityInnerRowTest.java org.swelement.ui.AccessibilityInnerRowTest tmp-scratch/red-a11y2.txt
```
Expected: FAIL（角色恒 PANEL、无 AccessibleAction、名称钩子缺失）。

### Task 2: 基类实现 + i18n 键（GREEN 第一段）

**Files:**
- Modify: `src/org/swelement/framework/AstAbstractComponent.java`
- Modify: `src/org/swelement/framework/AstInteractiveComponent.java`
- Modify: `src/org/swelement/resources/messages.properties` + 各语言包

**Interfaces:**
- Produces: `protected AccessibleRole accessibleRole()`、`protected String accessibleName()`、
  `protected class AccessibleAstComponent`（framework）、`protected AccessibleState selectedAccessibleState()`、
  `protected class AccessibleAstInteractive`（interactive）；i18n 键 `a11y.action.activate`。

- [x] **Step 1: `AstAbstractComponent` 加设计 §3 的覆写与两个钩子（代码见设计文档，逐字落地）**
- [x] **Step 2: `AstInteractiveComponent` 加 `AccessibleAstInteractive` 与 `selectedAccessibleState()`（代码见设计 §3）**
- [x] **Step 3: i18n 三处同步加 `a11y.action.activate`（激活/Activate/有効化）**
- [x] **Step 4: 跑 Task 1 两套测试——`stateSetTracksEnabledAndSelected` 与 action 断言应转绿（角色断言仍红）**

### Task 3: 28 个交互类角色声明 + 名称迁移（GREEN 第二段）

**Files:**
- Modify: `src/org/swelement/ui/` 下 28 个类（清单 = 设计 §4 映射表）+ `AstSelect` / `AstPagination` /
  `AstInputNumber` / `AstCascader` / `AstForm` / `AstMenu` / `AstDropdown`（内部行类所在宿主）

**Interfaces:**
- Consumes: Task 2 的三个钩子。
- Produces: 全部交互类角色 = 映射表；名称无选中前缀、状态走 StateSet。

- [x] **Step 1: 逐类落地 `accessibleRole()`（+ CHECKED 族覆写 `selectedAccessibleState()`）**
- [x] **Step 2: 名称迁移——17 个已有覆写删旧覆写（联动 setAccessibleName 保留写点 / 匿名 getAccessibleName 挪 `accessibleName()` 钩子）；27 个组件去选中前缀（半选保留 `a11y.partial`）**
- [x] **Step 3: 11 个空白类补角色与名称；`AstTimePicker`/`AstTreeSelect`/`AstCascader`/`AstSelect` 禁用名走既有占位**
- [x] **Step 4: 跑 Task 1 两套测试转 GREEN；受影响组件 selfCheck 经 `quick-checks.py --files ...` 逐一过**

### Task 4: 死代码修复 + 内嵌件设名

**Files:**
- Modify: `AstAlarmPanel:450`、`AstDescriptions:249`、`AstParetoChart:145`、`AstUpload:928`
- Modify: `AstCommandPalette`、`AstColorPicker`、`AstPagination`、`AstMentions`、`AstFloatField`、`AstSearchInput`

- [x] **Step 1: 四处死代码改为经基类 context 核实后设名（守卫保留）**
- [x] **Step 2: 六处内嵌原生输入件构造期设 `accessibleName`（i18n 缺键补三语言包）**
- [x] **Step 3: 名称钉用例补进 `AccessibilityContractTest`（死代码 4 组件 + 内嵌件递归断言非空）并转绿**

### Task 5: 演示页 + 验收清单 + 文档

**Files:**
- Modify: `src/org/swelement/demo/showcase/ComponentShowcase.java`（或对应页面类）+ `demo.a11y.*` 三语言包
- Create: `docs/testing/nvda-checklist.md`
- Modify: 规范 §3.8、`docs/decision-log.md`、`CHANGELOG.md`、（如需）`AGENTS.md`

- [x] **Step 1: 无障碍演示节（按钮/开关/复选/单选/滑块/分段/分页 + 状态切换钮）+ DocSnippetCheck 过**
- [x] **Step 2: NVDA 验收清单（组件 × 操作 × 预期朗读）**
- [x] **Step 3: 规范 §3.8 去「迁移中」（注明 3b 范围）、决策日志、CHANGELOG（行为变更单列）**

### Task 6: 审查 + 全量门禁 + 合入

- [x] **Step 1: 三份 JDK（8u311、8u514、26）跑两套新 JUnit**
- [x] **Step 2: 两路只读审查（正确性 / 规范质量），修齐全部阻塞与应改**
- [x] **Step 3: 全量四阶段门禁 + 换行核对 + 回填执行记录 + 快检 DocSnippetCheck**
- [x] **Step 4: 提交合入 `main`（不推送）**

---

## 执行记录

- 执行修订（相对本计划的结构性偏差）：
  - 契约测试落 `org.swelement.agent` 包（工厂/目录枚举包内可见，见 Task 1 备注）；
  - `menuSubItems`/`selectOptionAndSelectAllRows` 改为反射构造内部行类（SubMenuItem 只在
    横向 flyout 创建、竖向自绘；选项行走视口窗口化实例化，SelectAllRow 挂弹层 NORTH——
    零窗口测试不可达）；
  - Task 4「四处守卫式写入」核实后按 plan 保留守卫（基类上下文恒非 null 后写入自然生效），
    但实锤 `AstChart` 旧覆写每次读取都把 title 写回显式名、覆盖子类写点
    （`AstParetoChart` 数据摘要名实测丢失）——超出计划加做迁移为名称钩子；
  - `AstSearchInput` 内嵌件经 `AstInput` 的「名称 = placeholder」机制覆盖（带 placeholder
    构造即有名；空 placeholder 不设名是 AstInput 既有口径），本批无代码变更；
  - 新增 i18n 键超出清单：`pagination.prev/next(-disabled)`、`inputnumber.step.increase/
    decrease`（PageButton/StepButton 钩子所需）、`mentions.field.accessible`；
  - 内部行类钩子插入时 `SelectAllRow` 曾插在构造器 javadoc 与构造器之间且引用了不存在的
    `select.select-all` 键（实为 camelCase 的 `select.selectAll`）——重排并改键。
- 审查发现（两路只读审查：正确性 / 规范质量，均无阻塞）：
  - 正确性 4 应改已修齐：`AstSelect` 全选行 CHECKED 在筛选/选项变化路径同步（rebuildList
    收口）；`AstPagination` 补 `setEnabled` 级联（AstInputNumber 先例，rebuild 后重放）；
    `AccessibilityInnerRowTest` 补 `@After` dispose；`AccessibilityContractTest` 三处直构
    收进 made + 补 PRESSED 断言（设计 §7.3 契约缺口）。
  - 规范 6 应改已修齐：CHANGELOG 删覆写计数 17→21（git diff 实数）+ scope 加 demo + 补记
    停用键/级联/同步；规范 §3.8 注明存量 17 处展示件旧覆写为 3b 过渡豁免；NVDA 清单 C1/D2
    一致化（禁用=Tab 跳过 + 对象导航听「不可用」）、A6–A9 去未绑定 label 前缀、B8 数字页
    读数与容器摘要名的对象导航口径；设计文档状态改「已完成」+「三语言包」措辞改实况
    （zh + en 两包）；en `demo.keywords.a11y` 去中文词；TriState 三处旧口径 javadoc/注释跟新。
  - 建议采纳：停用键 `a11y.selected/unselected/state-on/state-off` ×2 包清退（全库零引用）；
    decision-log 条目前空行；A11yPages `lblWrap` 静态导入统一；`categoryIcon` 映射
    CAT_A11Y→EYE；本条 Task 1 路径备注。
  - 不采纳（有意取舍，记录）：`SelectAllRow` 名称恒「全选」而勾选后可见文案「取消全选」
    （WCAG 2.5.3 Label-in-Name 有出入）——名称稳定 + CHECKED 表状态是设计裁定口径；
    `doAccessibleAction` 禁用时仍返回 true——与 JDK `AbstractButton` 的 a11y 实现同口径。
- 门禁与收尾：契约测试 7+7 GREEN；快检终态 38/38 + JUnit 239 全绿；三 JDK
  （8u311 / Temurin 8u514 / JDK 26）两套 JUnit 复验全过；EOL 43 文件全 CRLF；
  全量四阶段门禁结果见提交前门禁日志（ALL PASSED 后方提交）。
- 提交号：本批合入 main 的提交（`git log --grep 批次三` 可查；提交格式
  `feat(framework,ui,demo): 交互件语义无障碍（角色/状态/动作/名称 + 基类钩子）`）。
