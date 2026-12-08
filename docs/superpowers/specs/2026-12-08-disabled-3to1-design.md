# 批次二 · 6：禁用态对比度统一 3:1 与唯一令牌收口

- **日期**：2026-12-08
- **状态**：已完成（明暗两主题前后对比已获用户确认，全量门禁通过）
- **关联**：2026-12-07 禁用态 3:1 用户裁定；开发规范 §3.2；`AGENTS.md`

## 1. 背景与现状盘点

2026-12-07 裁定禁用态文字和图标统一按对底 **≥ 3:1** 执行，禁用墨**唯一来源为 `theme().getTextDisabled()`**
（不得手写灰、不得借用 `getTextPlaceholder()`、不得由各组件自行派生）；**loading 不算禁用态，仍按 4.5:1**。

盘点当前主线（`290aa8b8`）后，确认全库存在五类偏差：

1. **浅色令牌本身不达标**：`ElementLightTheme.TEXT_DISABLED` 仍是 `#C0C4CC`（对白底 1.75:1、对 `fillBase` 1.63:1）。
   暗色 `ElementDarkTheme.TEXT_DISABLED` 为 `#8D9095`（对 `fillBlank` 5.75、`fillLight`/`overlaySurface` 4.68、
   `fillBase` 4.12、`AstContextMenu.hoverFill` 4.13、`hover(fillBlank)` 3.09、`press(fillBlank)` 5.85——全 6 面已达标）。
2. **三类历史绕道并存**：
   - 手写灰（3 处）：`AstCascader:1437` / `AstSelect:2224` 写死 `#C0C4CC`，`AstTimePicker:1038` 写死 `#BFBFBF`；
   - 借用占位符令牌（4 处）：`AstCloseButton:256`、`AstInputNumber:734`、`AstRate:481,486`、`AstTree:359`；
   - 组件自派生 4.5:1（13 处）：`AstCascader`、`AstSelect`、`AstTimePicker`、`AstMenu`、`AstTree` 暗色分支（5 处），
     `AstContextMenu`、`AstDropdown`、`AstPagination`、`AstRadio`、`AstSwitch`、`AstSegmented`、`AstSplitButton`
     双主题分支（7 处），以及 `PrintUtil` 预览按钮（1 处，`ensureContrast(textSecondary, fillBlank, 4.5f)`）。
3. **一批组件禁用态直接用 `getTextRegular()`**（无视觉静音区分）：`AstButton` 禁用分支（默认/朴素/文本/链接）、
   `AstColorPicker`、`AstDatePicker`（禁用日）、`AstTimePicker`（触发框）、`AstCascader`（触发框）、`AstTreeSelect`
   （触发框）、`AstSelect`（单选 `display`）；加上 4 个组合件自检中镜像 `AstButton` 禁用口径的断言
   （`AstToolLifeView`、`AstWorkOrderReportPage`、`AstTraceabilityView`、`AstFormDrawer`）。
4. **loading 与禁用耦合（2 处）与浮动标签双用（1 处）**：
   - `AstSwitch` 用 `boolean dimmed = !isEnabled() || loading` 把轨道、滑块、加载旋转图标和旁注全部绑定到同一个
     `disabledInk()`；改为 token 3:1 时若不拆开，loading 态的旁注和加载图标会被降到 3:1。
   - `AstButton.setLoading(true)` 内部会调 `setEnabled(false)`，而 `paintComponent` 的 `if (link)` / `else if (textStyle)`
     分支排在 `else if (loading)` 之前；直接把两处的 `!isEnabled()` 改为 `getTextDisabled()` 会让 link/text 的 loading
     态误落进禁用墨。
   - `AstFloatField.dimmedTextColor()` 同时用于「启用态浮动标签」（须 ≥ 4.5:1）和「禁用态文字/图标」；必须拆开。
5. **Swing 内嵌文本域禁用前景色未接管（9 个组件）**：`AstInput`、`AstTextArea`、`AstInputNumber`、`AstFloatField`、
   `AstSelect`（filterable `field`）、`AstMentions`、`AstPagination`（跳页框 `jumper`）、`AstTransfer`（左右搜索框）
   与 `AstMarkdown`（内嵌 `JTextPane`）此前从未调用 `JTextComponent.setDisabledTextColor(...)`。Swing 的 `BasicTextUI` 在禁用态
   忽略 `foreground`、改用 LAF 的 `TextField.inactiveForeground`，导致浅色与令牌脱节、暗色失真。

另有一处关联工具缺陷：`tools/DocScreenshotGen.java:280` 仍引用已随 Mac 主题退场删除的 `MacTrafficLights`，导致
截图工具无法编译。一并在本批移除该死引用。

## 2. 令牌选型与对比度核算

### 2.1 浅色主题：`ensureContrast(#C0C4CC, FILL_BLANK, 3.3f)` → `#86898F`

`ElementLightTheme` 的 `TEXT_DISABLED` 改为构造期派生静态常量（与 `DANGER_TEXT` / `CONTROL_BORDER` / `TRACK_BG` 同式）：

```java
/** 禁用文字色：原浅灰 #C0C4CC 向黑派生至对白底 ≥ 3.3:1（#86898F，覆盖全部浅色禁用底面 ≥ 3:1）。 */
private static final Color TEXT_DISABLED = ElementTheme.ensureContrast(
        new Color(0xC0C4CC), FILL_BLANK, 3.3f);
```

为何取 `3.3f` 而不是 `3.0f` 或 `3.1f`（按 `ElementTheme.ensureContrast` 2.5% 步进实算）：

| 候选公式 | 派生色值 | 对 `fillBlank` `#FFFFFF` | 对 `fillLight` `#FAFAFA` | 对 `fillBase` `#F5F7FA` | 对菜单 hover `#F0F7FF` | 对 `borderLighter` `#EBEEF5` |
|---|---:|---:|---:|---:|---:|---:|
| `3.0f` on blank | `#909399` | 3.08 | 2.95（不达） | 2.87（不达） | 2.85（不达） | 2.65（不达） |
| `3.0f` on fillBase / `3.1f` on blank | `#8B8E94` | 3.28 | 3.15 | 3.06 | 3.04 | 2.83（不达） |
| **`3.3f` on blank（采用）** | **`#86898F`** | **3.51** | **3.36** | **3.27** | **3.25** | **3.02** |

`#86898F` 在全部浅色禁用底面上均满足 ≥ 3:1（含 10% 余量，留出反锯齿与灰底余度），同时与 `TEXT_REGULAR`（`#606266`，
6.11:1）保持明显亮度分层（亮度差 0.128 ≫ 0.02），且在 `AstCheckbox` 勾选+禁用态下对白对勾也达到 3.51:1（原 `#C0C4CC`
对白仅 1.75:1）。

### 2.2 暗色主题：保持 `#8D9095` 不动

`ElementDarkTheme.TEXT_DISABLED`（`#8D9095`）对暗色全部常用与状态面均已满足 ≥ 3:1：

| 暗色表面 | 色值 | 对比度 |
|---|---|---:|
| `fillBlank` | `#141414` | 5.75 |
| `fillLight` / `overlaySurface` | `#262727` | 4.68 |
| `AstContextMenu.hoverFill` | `#283138` | 4.13 |
| `fillBase` | `#303030` | 4.12 |
| `hover(fillBlank)` | `#434343` | 3.09 |
| `press(fillBlank)` | `#121212` | 5.85 |

暗色令牌值与 `ElementDarkTheme.selfCheck()` 的 RGB 断言和全 6 面 3.0f 矩阵断言均无需改动。

## 3. 组件整改方案

### 3.1 唯一令牌收口（清退手写灰、占位借用、4.5 自派生、`textRegular` 替身）

所有禁用文字/图标统一改为取 `theme().getTextDisabled()`：

- **手写灰 → token**：`AstCascader.disabledInk()`、`AstSelect.disabledInk()`、`AstTimePicker.TimePanel.disabledItemInk()`；
- **借用 `getTextPlaceholder()` → token**：`AstCloseButton`（× 图标）、`AstInputNumber`（步进 +/− 图标）、`AstRate`（禁用星形填充/描边）、`AstTree.rowDisabledInk()`；
- **自派生 4.5:1 → token**：`AstMenu.disabledInk()`、`AstContextMenu.disabledInk(...)`、`AstDropdown.disabledInk()`、`AstPagination.disabledInk()`、`AstRadio.disabledInk()`、`AstSegmented.disabledTextColor()`、`AstSplitButton.textColor()`（禁用分支）、`PrintUtil` 预览按钮（`!m.isEnabled()` 分支，且将禁用态对比断言排在 `PRIMARY` 原色检查之前）；
- **禁用态原用 `getTextRegular()` → token**：`AstButton`（default/plain/textStyle/link 禁用分支）、`AstColorPicker`（触发框禁用文字）、`AstDatePicker`（禁用日格）、`AstTimePicker`（触发框禁用文字）、`AstCascader`（触发框禁用路径与 `+N` 溢出计数）、`AstTreeSelect`（触发框禁用路径）、`AstSelect`（单选 `display` 禁用文字）。

### 3.2 loading 与禁用拆分、浮动标签拆分

- **`AstButton`**：`link` 与 `textStyle` 分支显式区分 `!isEnabled() && !loading`（走 `theme().getTextDisabled()`）与 `loading`（走 `linkFg(type)` / `textStyleFg()`，保持 ≥ 4.5:1）；普通/朴素按钮本就先判 `else if (loading)` 再判 `else if (!isEnabled())`，禁用分支改 `theme().getTextDisabled()` 即可。
- **`AstSwitch`**：保留 `loadingInk()` = `ElementTheme.fadeUntilContrast(theme().getTextRegular(), theme().getFillBlank(), 4.5f)` 专供加载态（加载图标、加载态旁注、加载态轨道/滑块淡出基准），`disabledInk()` 改为直接返回 `theme().getTextDisabled()` 专供禁用态；同时禁用且加载时轨道/旁注按禁用淡出、滑块上的加载旋转图标仍用 `loadingInk()` 以保证在滑块上清晰可见。
- **`AstFloatField`**：保留 `dimmedTextColor()` 给启用态浮动标签（仍 ≥ 4.5:1）；禁用态下内嵌输入框（`setDisabledTextColor` + `setForeground`）、前导图标和浮动标签均改用 `theme().getTextDisabled()`。

### 3.3 Swing 内嵌文本域禁用前景色同步

以下 9 个包裹原始 Swing `JTextComponent` 的组件，在构造器与 `onThemeUpdated` 中统一设置
`setDisabledTextColor(theme().getTextDisabled())`：

- `AstInput`（同步补齐 `onThemeUpdated` 对 `field.setForeground(newTheme.getTextPrimary())` 的刷新）；
- `AstTextArea`；
- `AstInputNumber`（`syncFieldLook()`）；
- `AstFloatField`（构造器 + `setEnabled` + `onThemeUpdated`）；
- `AstSelect`（`filterable` 模式下的 `field`，覆写 `onThemeUpdated` 刷新）；
- `AstMentions`（`textArea`，覆写 `onThemeUpdated` 刷新）；
- `AstPagination`（跳页框 `jumper`，`applyJumperTokens()`）；
- `AstTransfer`（左右搜索框 `leftSearch`/`rightSearch`）；
- `AstMarkdown`（内嵌 `JTextPane`，`applyTextBasics()`）。

`AstDatePicker.editor`、`AstTreeSelect.searchField`、`AstAutoComplete`、`AstSearchInput` 内部复用 `AstInput`，自动继承。

### 3.4 断言与存量自检迁移（遵循「存量 `selfCheck` 冻结，只改已有断言」）

- 全部禁用态 `assertContrast` 调用统一改为 4 参 `3.0f`、前景改为 `getTextDisabled()`（含 4 个组合件自检里镜像 `AstButton` 禁用口径的断言：`AstToolLifeView`、`AstWorkOrderReportPage`、`AstTraceabilityView`、`AstFormDrawer`）；
- 6 处旧 RGB/像素钉按新口径更新：`ElementLightTheme:504`（`#86898F` + 派生互证 + `fillBlank`/`fillBase` 3.0f 断言）、`AstMenu:1912` / `AstSelect:3356` / `AstTimePicker:1559`（改为双主题统一断言 `== theme().getTextDisabled()` + 3.0f 对比度 + 不残留旧灰）、`AstCloseButton:376` 与 `AstRate:810`（改对照 `theme().getTextDisabled()`）；
- 禁用态视觉与契约的新测试全部写成 JUnit（`test/java/org/swelement/core/theme/DisabledTokenTest.java` 与 `test/java/org/swelement/ui/DisabledStateContractTest.java`），不开窗口，跨 JDK 8/11/17/21。

## 4. 工具、产物与文档同步

- 修复 `tools/DocScreenshotGen.java:280` 死引用（删 `MacTrafficLights` 一行），使截图工具恢复编译；
- 刷新 `docs/generated/tokens-light.json`（经 `CatalogGen` 生成，禁止手改）；
- 经用户确认前后对比图后，刷新发生禁用视觉变化的 4 张截图 `docs/screenshots/{button,checkbox,radio,switch}-disabled.png`（`slider-disabled.png` 与空占位 `input-disabled.png` 本批无禁用色变化，不动）；
- 更新 `docs/decision-log.md`、`docs/superpowers/specs/component-design-guidelines.md` §3.2（去掉「迁移中」）、`AGENTS.md` 与 `CHANGELOG.md`。

## 5. 视觉确认门禁

浅色主题下两类组件的视觉变化方向相反（手写灰/占位灰变深、4.5 自派生变浅、`textRegular` 变灰）。
代码实现完成且单测通过后、**提交与合入 `main` 之前**，必须在明暗两主题各自真实底色（`#FFFFFF` / `#141414`）下生成覆盖四类形态的前后对比图，提交给用户目检确认。用户确认后才进入审查、全量门禁与合入。

## 6. 兼容性

无公共 API 签名增减。视觉行为变化仅限于禁用态颜色按 2026-12-07 裁定收敛至统一令牌（浅色 `#86898F`，暗色 `#8D9095`），CHANGELOG 按 `feat` / 视觉口径收口记录。
