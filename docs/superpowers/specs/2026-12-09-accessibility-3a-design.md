# 批次三 · 3a：交互件语义无障碍（角色 / 状态 / 动作 / 名称）

- **日期**：2026-12-09
- **状态**：已获用户设计确认（范围切分 / NVDA 分工 / 状态口径三项裁定），已完成
  （两路审查修齐 + 全量门禁通过；执行记录见同日 plan）
- **关联**：`docs/superpowers/specs/2026-12-07-standards-revision-and-remediation-design.md` §5 批次三；
  规范 §3.8「语义无障碍」；决策日志 2026-12-09 三项裁定

## 1. 现状（全库普查结论）

- 4 个基类（`AstAbstractComponent` / `AstInteractiveComponent` / `AstDisplayComponent` / `AstContainerComponent`）无任何
  `Accessible` 代码；`AccessibleRole` / `AccessibleStateSet` / `AccessibleAction` 全库 **0 命中**——§3.8 的角色、状态、
  动作三项要求完全未落地。
- `getAccessibleContext()` 覆写 38 处（全部在 ui 包，composite 0 处），全部只设「名称」：
  静态 6、匿名实时覆写 5、写点联动 27。
- 交互基类子类共 **28 个**（19 顶层 + 9 内部行类），其中 11 个零语义。
- **全库性事实（RED 阶段实测修正）**：JDK 8 的 `JComponent` 并未覆写 `getAccessibleContext()`，
  它继承 `java.awt.Component` 的**字段直返实现（默认 null，不惰性创建）**——惰性创建只存在于
  `JButton`/`JPanel` 等具体组件的各自覆写。因此**凡不在 38 处覆写清单里的组件（约七成，含全部
  composite 与多数展示件），`getAccessibleContext()` 返回 null，读屏完全不可见**。
  基类覆写把全库一次性从 null 拉到有语义——本批最重要的修复面。
- 4 处守卫式写入（`AstAlarmPanel:450`、`AstDescriptions:249`、`AstParetoChart:145`、`AstUpload:928`）：
  守卫从未真正执行过（当时 context 恒 null），语义缺失，名称来源待核实补齐。
- ≥6 处内嵌原生输入件未设名（`AstCommandPalette` / `AstColorPicker` / `AstPagination` / `AstMentions` /
  `AstFloatField` / `AstSearchInput`）。
- 选中/开关态目前靠「拼文本进名称」表达（27 个组件）。

## 2. 用户裁定（2026-12-09）

1. **范围**：3a 只做交互件（基类设施 + 28 个交互类 + 空白补齐 + 死代码修复 + 内嵌件设名 + 门禁钉）；
   展示/容器件与 composite 的具体角色声明排 3b（本批只享受基类保底 PANEL + 扫描钉非 null）。
2. **NVDA 分工**：门禁级结构/状态/动作断言 + `ComponentShowcase` 无障碍演示节 + NVDA 人工验收清单；
   NVDA 实测由用户执行。
3. **状态口径**：选中/开关态走 `AccessibleStateSet`，名称留纯内容；分页「第 x/y 页」、滑块「当前值」
   这类复合信息保留在名称。

## 3. 基类 API（核心设计）

**方案：基类钩子式内部类**（否决「扫描钉强制各组件自覆写」——152 处样板且展示件无兜底）。

```java
// AstAbstractComponent（复用 JComponent 自带的 protected accessibleContext 字段）
@Override
public AccessibleContext getAccessibleContext() {
    if (accessibleContext == null) accessibleContext = new AccessibleAstComponent();
    return accessibleContext;
}

/** 无障碍上下文：角色经组件钩子声明，名称先取显式 setAccessibleName、否则走 accessibleName() 钩子。 */
protected class AccessibleAstComponent extends JComponent.AccessibleJComponent {
    @Override public AccessibleRole getAccessibleRole() { return accessibleRole(); }
    @Override public String getAccessibleName() {
        String n = super.getAccessibleName();
        return n != null ? n : AstAbstractComponent.this.accessibleName();
    }
}

/** 组件声明无障碍角色（子类覆写；默认 PANEL——3b 前展示件的保底）。 */
protected AccessibleRole accessibleRole() { return AccessibleRole.PANEL; }

/** 名称钩子（子类覆写返回派生名称；默认 null=无名）。 */
protected String accessibleName() { return null; }
```

`AstInteractiveComponent` 再加一层：

```java
@Override
public AccessibleContext getAccessibleContext() {
    if (accessibleContext == null) accessibleContext = new AccessibleAstInteractive();
    return accessibleContext;
}

/** 交互件上下文：StateSet 补 PRESSED 与选中态；AccessibleAction 转发 doClick()（等价键盘激活）。 */
protected class AccessibleAstInteractive extends AccessibleAstComponent implements AccessibleAction {
    @Override public AccessibleStateSet getAccessibleStateSet() {
        AccessibleStateSet s = super.getAccessibleStateSet();   // ENABLED/FOCUSED/FOCUSABLE/VISIBLE 由 Swing 自动维护
        if (pressing) s.add(AccessibleState.PRESSED);
        AccessibleState sel = selectedAccessibleState();
        if (selected && sel != null) s.add(sel);
        return s;
    }
    @Override public AccessibleAction getAccessibleAction() { return this; }
    @Override public int getAccessibleActionCount() { return 1; }
    @Override public String getAccessibleActionDescription(int i) {
        return i == 0 ? AstMessages.get("a11y.action.activate") : null;
    }
    @Override public void doAccessibleAction(int i) { if (i == 0) doClick(); }
}

/** 选中态的语义角色：列表/页签语义 SELECTED（默认）；复选/单选/开关族覆写返回 CHECKED。 */
protected AccessibleState selectedAccessibleState() { return AccessibleState.SELECTED; }
```

两个已核实的技术事实：

- **JDK 8 `AccessibleRole` 无 `SWITCH`**（63 个常量清单核对过）——`AstSwitch` 用 `TOGGLE_BUTTON`
  （Swing 自绘开关的标准近似）。
- `installKeyboardSupport()` 构造期恒装 `ACTION_ACTIVATE` → `doClick()`，故 `doAccessibleAction` 直接转发
  `doClick()`，不需要走 ActionMap 间接层。

## 4. 组件角色映射表（28 个交互类）

| 组件 | 角色 | 选中态 | 名称来源 |
|---|---|---|---|
| `AstButton` | `PUSH_BUTTON` | — | 文字（联动保留） |
| `AstCloseButton` | `PUSH_BUTTON` | — | i18n `a11y.close`（既有） |
| `AstFloatButton` | `PUSH_BUTTON` | — | tooltip/图标名（既有） |
| `AstSplitButton` | `PUSH_BUTTON` | — | 文字 |
| `AstCheckbox` | `CHECK_BOX` | `CHECKED` | 文字（去选中前缀） |
| `AstTriStateCheckBox` | `CHECK_BOX` | `CHECKED`（半选走名称后缀 `a11y.partial`） | 文字 |
| `AstRadio` | `RADIO_BUTTON` | `CHECKED` | 文字（去前缀） |
| `AstSwitch` | `TOGGLE_BUTTON` | `CHECKED` | 旁注文字或 `a11y.switch`（去开/关前缀） |
| `AstRate` | `SLIDER` | — | `a11y.value` 当前分值（既有键） |
| `AstSlider` | `SLIDER` | — | `a11y.value` 当前值（既有键） |
| `AstSegmented` | `PAGE_TAB_LIST` | `SELECTED` | 当前段文字 |
| `AstTree` | `TREE` | `SELECTED` | 既有节点派生名 |
| `AstCalendar` | `PANEL` | `SELECTED` | `a11y.calendar` 年月名（新键） |
| `AstCarousel` | `PANEL` | `SELECTED` | 既有轮播名 |
| `AstCommandPalette` | `COMBO_BOX` | — | 既有 i18n 名 |
| `AstDropdown` | `COMBO_BOX` | — | 触发文字 |
| `AstDropdown$ItemRow` | `LIST_ITEM` | `SELECTED` | 行文字 |
| `AstCascader$TriggerField` | `COMBO_BOX` | — | 路径/占位 |
| `AstCascader$CascaderRow` | `LIST_ITEM` | `SELECTED` | 行文字 |
| `AstSelect$OptionRow` | `LIST_ITEM` | `SELECTED` | 行文字 |
| `AstSelect$SelectAllRow` | `CHECK_BOX` | `CHECKED` | 全选文案 |
| `AstMenu` | `MENU` | `SELECTED` | 既有菜单名 |
| `AstMenu$SubMenuItem` | `MENU_ITEM` | `SELECTED` | 菜单项文字 |
| `AstPagination$PageButton` | `PUSH_BUTTON` | — | `a11y.page` 页码（既有键） |
| `AstInputNumber$StepButton` | `PUSH_BUTTON` | — | 加/减（`inputnumber.step.increase/decrease` 新键） |
| `AstForm$FormField` | `PANEL` | — | 标签 |
| `AstTimePicker` | `COMBO_BOX` | — | 当前时间/占位 |
| `AstTreeSelect` | `COMBO_BOX` | — | 路径/占位 |

映射表钉进 JUnit（见 §7），漂移即红。执行中若个别语义有更好选择（如 `AstCalendar`），
按「读屏怎么念最自然」微调并同步本表与测试。

## 5. 迁移策略（最小扰动）

- **17 个已有覆写的交互类**：删各自的 `getAccessibleContext()` 覆写，改覆写 `accessibleRole()`
  （必要时 `selectedAccessibleState()` 返回 `CHECKED`）。名称两路归一：
  - 写点联动 `setAccessibleName` 的：保留属性写点（基类 context 恒非 null，直接生效）；
  - 匿名覆写 `getAccessibleName()` 的（`AstCommandPalette` 等）：逻辑挪进 `accessibleName()` 钩子。
- **11 个空白类**：补 `accessibleRole()` + 名称（内部行类从行数据取）。
- **状态文本拆出**：27 个组件去掉名称里的选中/开关前缀（`a11y.selected`/`a11y.state-on` 等键随之停用或复用），
  半选保留 `a11y.partial` 后缀（无对应 AccessibleState）。
- **4 处死代码**：核实名称来源后改为经基类 context 设置（守卫保留，语义补齐）。
- **内嵌原生输入件**：构造期设 `accessibleName`（`AstCommandPalette` 搜索框、`AstColorPicker` hex 框、
  `AstPagination` 跳页框与 JLabel、`AstMentions` 文本域、`AstFloatField`、`AstSearchInput`）。

## 6. i18n

新键（现有语言包 zh 基础包 + en 同步）：`a11y.action.activate`（激活/Activate）、`a11y.calendar`（{0}年{1}月）、
`inputnumber.step.increase` / `inputnumber.step.decrease`（增加/减少）。停用键在执行中盘点，
不预先删除（3b 顺带清理）。

## 7. 门禁钉（JUnit，规范 §12 测试通道）

`test/java/org/swelement/framework/AccessibilityContractTest.java` + 内部行类断言放
`test/java/org/swelement/ui/`（包内可见私有时走父组件挖掘）。零窗口、不渲染、不依赖字体栅格：

1. **角色钉**：UiRenderTool 富默认值工厂实例化目录条目 → 断言 `getAccessibleRole()` 非 null；
   28 个交互类断言角色精确等于 §4 映射表（当前全 PANEL → RED）。
2. **动作钉**：交互类断言 `getAccessibleActionCount() >= 1` 且描述非空；抽样（`AstButton`/`AstCheckbox`）
   断言 `doAccessibleAction(0)` 触发一次点击回调。
3. **状态钉**：抽样断言 `setEnabled(false)` 后 state 无 `ENABLED`、恢复后有；`setSelected(true)` 后
   `CHECKED`/`SELECTED` 按映射出现；按下态经 `PRESSED` 暴露（合成鼠标按下）。
4. **名称钉**：死代码 4 组件 + 11 空白类 + 内嵌件递归断言名称非空。
5. **内部行类**：经父组件构造 + 包内 API（如 `rebuildList` / `rows`）取出行实例断言角色与动作。

## 8. 演示页与验收

- `ComponentShowcase` 加「无障碍」演示节：按钮 / 开关 / 复选 / 单选 / 滑块 / 分段 / 分页各一，
  配状态切换钮；`demo.a11y.*` 文案键两语言包（zh/en）同步。
- `docs/testing/nvda-checklist.md`：NVDA 人工验收清单（组件 × 操作 × 预期朗读），实测由用户执行。

## 9. 文档收尾

规范 §3.8 去「迁移中」（注明 3b 展示件仍迁移中）、决策日志记本批裁定与取舍、CHANGELOG 记行为变更
（读屏下名称不再含选中前缀、组件有了角色/状态/动作）。

## 10. 兼容性

无公共 API 签名增减（`getAccessibleContext` 是 `Accessible` 接口既有方法的重写，JComponent 默认本来就有）。
行为变化仅在读屏语义层：角色从恒 PANEL 变为具体角色、名称不再拼选中前缀、新增动作与状态——
CHANGELOG 单列。
