# 批次二 · 6：禁用态对比度统一 3:1 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将浅色主题 `getTextDisabled()` 派生至对白 ≥ 3.3:1（`#86898F`）、保持暗色 `#8D9095` 不动，把全库所有禁用态文字/图标和内嵌 Swing 文本域的禁用前景色收口到唯一令牌，拆分 `AstButton`/`AstSwitch` 的 loading 与禁用态，迁移全部禁用态对比度断言到 3:1，顺带修复 `tools/DocScreenshotGen.java` 死引用，并在合入前产出明暗两主题前后对比图交用户确认。

**Architecture:** 令牌层在 `ElementLightTheme` 用 `ElementTheme.ensureContrast(new Color(0xC0C4CC), FILL_BLANK, 3.3f)` 静态一次派生 `#86898F`，`ElementDarkTheme` 保持 `#8D9095`；组件层删除全部手写灰、占位符借用和 4.5:1 自派生，统一委托 `theme().getTextDisabled()`，同时通过 `JTextComponent.setDisabledTextColor` 接管 6 个内嵌文本域的禁用色；新契约检查落在两个无窗 JUnit 测试类，存量 `selfCheck` 只改已有断言。

**Tech Stack:** Java 8（Swing/AWT）、JUnit 4（`org.junit.Assert`）、Python 3（仓库工具与门禁脚本）。

**Spec:** `docs/superpowers/specs/2026-12-08-disabled-3to1-design.md`

## Global Constraints

- 严格遵循 `AGENTS.md` 与 `docs/superpowers/specs/component-design-guidelines.md`：启用态与 loading ≥ 4.5:1；禁用态 ≥ 3:1 且禁用墨只取 `theme().getTextDisabled()`。
- 存量 `selfCheck` 冻结：只改已有断言，不往 `selfCheck` 塞新检查块；新增检查写进 `test/java/.../*Test.java`（用 `org.junit.Assert`，不开窗口，不依赖系统语言/字符集，跨 JDK 8/11/17/21）。
- 产品代码不得出现运行期 `assert`（`RuntimeAssertCheck` 门禁）；Java 注释不得含 `\uXXXX` 字面转义；文件换行保持 CRLF（Java、`.bat`、`docs/superpowers/**/*.md`）。
- 编译/自检严格串行，动手前确认无其他编译/自检进程；不杀非自己启动的 Java 进程（尤其主仓 `McpServer`）。
- 视觉确认硬门禁：**合入 `main` 前必须先产出明暗两主题真实底色的前后对比图交用户确认**；任何提交前必须跑全量门禁，且只在用户要求时推送远端。

---

### Task 1: 捕获改前真底色对比板 & 写失败的 JUnit 契约测试（RED）

**Files:**
- Create (scratch, gitignored): `tmp-scratch/DisBoardGen.java`
- Create: `test/java/org/swelement/core/theme/DisabledTokenTest.java`
- Create: `test/java/org/swelement/ui/DisabledStateContractTest.java`

**Interfaces:**
- Consumes: `ElementLightTheme`, `ElementDarkTheme`, `ElementTheme.contrastRatio/ensureContrast/luminance/lerp`, `ThemeManager`, and UI components' existing constructors, `setEnabled`, `setLoading`, package-private `disabledInk()` / `rowDisabledInk()` / `TimePanel.disabledItemInk()`.
- Produces: 两组在基线上确定性失败的 JUnit 契约测试 + 基线真底色对照板 `tmp-scratch/dis-board-before-{light,dark}.png`。

- [ ] **Step 1: 在工作树编译基线 `out/` 并用 `tmp-scratch/DisBoardGen.java` 生成改前明暗两张真底色对比板**

基线编译（在工作树）：
```bash
python tmp-scratch/run-cwd.py "D:\Program Files\code\swing-element-ui-wt" bat build.bat
```
用 `DisBoardGen` 分别在 `element-light`（底 `#FFFFFF`）与 `element-dark`（底 `#141414`）离屏绘制四组代表组件（手写/占位灰、4.5 自派生、`textRegular` 替身 + loading 对照、内嵌文本域带值禁用）到 `tmp-scratch/dis-board-before-light.png` 与 `tmp-scratch/dis-board-before-dark.png`。

- [ ] **Step 2: 写 `test/java/org/swelement/core/theme/DisabledTokenTest.java`**

```java
package org.swelement.core.theme;

import org.junit.Test;
import org.swelement.core.ElementTheme;

import java.awt.Color;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 禁用文字色令牌契约（2026-12-07 裁定，批次二 · 6 收口）：
 * <ul>
 *   <li>浅色由 {@code #C0C4CC} 经 {@code ensureContrast(..., FILL_BLANK, 3.3f)} 派生为 {@code #86898F}，
 *       覆盖全库浅色禁用底面均 ≥ 3.0:1 且与常规文字有明显亮度分层；</li>
 *   <li>暗色保持 {@code #8D9095} 不动，覆盖暗色全部 6 个状态面及右键菜单 hover 底均 ≥ 3.0:1。</li>
 * </ul>
 */
public class DisabledTokenTest {

    @Test
    public void lightTextDisabledDerivedAndMeetsThreeToOneOnAllDisabledSurfaces() {
        ElementLightTheme light = new ElementLightTheme();
        Color dis = light.getTextDisabled();
        Color expected = ElementTheme.ensureContrast(new Color(0xC0C4CC), light.getFillBlank(), 3.3f);
        assertEquals("light textDisabled 应等于 ensureContrast(#C0C4CC, fillBlank, 3.3f)", expected, dis);
        assertEquals("light textDisabled 派生色值应为 #86898F", new Color(0x86898F), dis);

        Color menuHover = ElementTheme.lerp(light.getOverlaySurface(), light.getPrimary(), 0.08f);
        Color[] surfaces = {
                light.getFillBlank(),
                light.getFillLight(),
                light.getFillBase(),
                light.getOverlaySurface(),
                menuHover,
                light.getBorderLighter()
        };
        String[] names = { "fillBlank", "fillLight", "fillBase", "overlaySurface", "menuHover", "borderLighter" };
        for (int i = 0; i < surfaces.length; i++) {
            float r = ElementTheme.contrastRatio(dis, surfaces[i]);
            assertTrue("light textDisabled vs " + names[i] + " 应 ≥ 3.0:1, got " + r, r >= 3.0f);
        }
        float lumGap = Math.abs(ElementTheme.luminance(dis) - ElementTheme.luminance(light.getTextRegular()));
        assertTrue("light textDisabled 应与 textRegular 拉开亮度层次, gap=" + lumGap, lumGap > 0.02f);
        assertTrue("light checked-disabled 勾选框白对勾对 textDisabled 底应 ≥ 3.0:1",
                ElementTheme.contrastRatio(Color.WHITE, dis) >= 3.0f);
    }

    @Test
    public void darkTextDisabledUnchangedAndMeetsThreeToOneOnAllSurfaces() {
        ElementDarkTheme dark = new ElementDarkTheme();
        Color dis = dark.getTextDisabled();
        assertEquals("dark textDisabled 保持 #8D9095 不动", new Color(0x8D9095), dis);

        Color menuHover = ElementTheme.lerp(dark.getOverlaySurface(), dark.getPrimary(), 0.08f);
        Color[] surfaces = {
                dark.getFillBlank(),
                dark.getFillLight(),
                dark.getOverlaySurface(),
                dark.getFillBase(),
                dark.hoverSurface(dark.getFillBlank()),
                dark.pressSurface(dark.getFillBlank()),
                menuHover
        };
        String[] names = {
                "fillBlank", "fillLight", "overlaySurface", "fillBase",
                "hover(fillBlank)", "press(fillBlank)", "menuHover"
        };
        for (int i = 0; i < surfaces.length; i++) {
            float r = ElementTheme.contrastRatio(dis, surfaces[i]);
            assertTrue("dark textDisabled vs " + names[i] + " 应 ≥ 3.0:1, got " + r, r >= 3.0f);
        }
        float lumGap = Math.abs(ElementTheme.luminance(dis) - ElementTheme.luminance(dark.getTextRegular()));
        assertTrue("dark textDisabled 应与 textRegular 拉开亮度层次, gap=" + lumGap, lumGap > 0.02f);
    }
}
```

- [ ] **Step 3: 写 `test/java/org/swelement/ui/DisabledStateContractTest.java`**

放在 `org.swelement.ui` 包内以便直接核验包私有 `disabledInk()` / `rowDisabledInk()` / `TimePanel.disabledItemInk()`，并覆盖：
1. `disabledInkHelpersAlwaysReturnThemeToken`：在 `element-light` 与 `element-dark` 两主题下断言 `AstCascader`、`AstSelect`、`AstMenu`、`AstContextMenu`（常规/hover 两态）、`AstDropdown`、`AstPagination`、`AstTree`、`AstTimePicker.TimePanel` 的禁用墨方法全部精确返回 `ThemeManager.getCurrent().getTextDisabled()`；
2. `embeddedTextComponentsSyncDisabledTextColorAcrossThemes`：在浅色构造、切暗色再切回浅色后，递归查 `AstInput`、`AstTextArea`、`AstInputNumber`、`AstFloatField`、`AstSelect(filterable)`、`AstMentions` 内嵌的所有 `JTextComponent`，断言 `getDisabledTextColor()` 始终等于当前 `ThemeManager.getCurrent().getTextDisabled()`；
3. `buttonDisabledUsesTokenWhileLinkAndTextLoadingPreserveAA`：离屏绘制 `AstButton`（default/plain/text/link 禁用态，以及 link/text 的 loading 态），断言在明暗两主题下禁用文字像素命中 `getTextDisabled()` 而非 `getTextRegular()`，且 link/text 在 `setLoading(true)` 时的文字像素保持与底面 ≥ 4.5:1（不因内部 `setEnabled(false)` 误入禁用墨）；
4. `switchSeparatesDisabledTokenFromLoadingAA`：在明暗两主题下离屏绘制 `AstSwitch`（带旁注文字），断言禁用态旁注像素命中 `getTextDisabled()`，加载态旁注像素保持 ≥ 4.5:1（且非 `getTextDisabled()`，浅色主题下两者可明确区分）。

全部用例不开窗口，在 `finally` 中恢复原主题与动画开关。

- [ ] **Step 4: 运行两个新测试确认 RED**

```bash
python tmp-scratch/run-test-full.py "D:\Program Files\code\swing-element-ui-wt" test/java/org/swelement/core/theme/DisabledTokenTest.java org.swelement.core.theme.DisabledTokenTest tmp-scratch/red-token.txt
python tmp-scratch/run-test-full.py "D:\Program Files\code\swing-element-ui-wt" test/java/org/swelement/ui/DisabledStateContractTest.java org.swelement.ui.DisabledStateContractTest tmp-scratch/red-ui.txt
```
Expected: FAIL（`DisabledTokenTest` 的浅色用例报 expected `#86898F` but was `#C0C4CC`；`DisabledStateContractTest` 的 4 个用例全部失败）。

---

### Task 2: 主题令牌派生、`ElementTheme` 注释同步、死工具修复与 tokens 刷新

**Files:**
- Modify: `src/org/swelement/core/theme/ElementLightTheme.java:60-62,503-506`
- Modify: `src/org/swelement/core/ElementTheme.java:265-270,644-646`
- Modify: `tools/DocScreenshotGen.java:279-281`
- Regenerate: `docs/generated/tokens-light.json`

**Interfaces:**
- Consumes: `ElementTheme.ensureContrast(Color, Color, float)`
- Produces: `ElementLightTheme.getTextDisabled()` 返回 `#86898F`；`tools/DocScreenshotGen.java` 可编译。

- [ ] **Step 1: 修改 `ElementLightTheme.java`**

1. 第 60-61 行（注意：将 `TEXT_DISABLED` 移到 `FILL_BLANK` 常量声明之后，或放在派生 token 区块，避免静态字段前向引用编译错误！）：
   在「派生 token」区块（`DANGER_TEXT` 附近，第 110 行之后）声明：
   ```java
   /** 禁用文字色：原浅灰 #C0C4CC 向黑派生至对白底 ≥ 3.3:1（#86898F，覆盖全部浅色禁用底面 ≥ 3:1）。 */
   private static final Color TEXT_DISABLED = ElementTheme.ensureContrast(
           new Color(0xC0C4CC), FILL_BLANK, 3.3f);
   ```
   删除第 60-61 行旧的 `TEXT_DISABLED = new Color(0xC0C4CC);`。
2. `selfCheck()` 第 504 行更新为常量锚定 + 派生互证 + `fillBlank`/`fillBase` 3.0f 断言（同 `DANGER_TEXT` / `CONTROL_BORDER` 风格）：
   ```java
   assert theme.getTextDisabled().getRGB() == new Color(0x86898F).getRGB()
           : "TEXT_DISABLED (derived >=3.3 on white) mismatch, got " + theme.getTextDisabled();
   assert theme.getTextDisabled().getRGB() == ElementTheme.ensureContrast(
           new Color(0xC0C4CC), theme.getFillBlank(), 3.3f).getRGB()
           : "light textDisabled 应等于 ensureContrast 派生值（常量锚定与派生互证）";
   ElementTheme.assertContrast(theme.getTextDisabled(), theme.getFillBlank(),
           "light textDisabled vs fillBlank", 3.0f);
   ElementTheme.assertContrast(theme.getTextDisabled(), theme.getFillBase(),
           "light textDisabled vs fillBase", 3.0f);
   ```

- [ ] **Step 2: 同步 `ElementTheme.java` 与 `tools/DocScreenshotGen.java`**

1. `ElementTheme.java` 第 265-269 行、644-646 行注释去掉把 `#C0C4CC` 称作现行 `textDisabled` 或「AA 对禁用态同样要求 ≥ 4.5:1」的陈旧表述（数学断言字面量 `0xC0C4CC` 保留）。
2. `tools/DocScreenshotGen.java` 删除第 280 行死引用 `render("traffic-lights.png", new MacTrafficLights());`。

- [ ] **Step 3: 增量编译并运行 `DisabledTokenTest` + `ElementLightTheme` / `ElementDarkTheme` / `ElementTheme` 自检 + 刷新 `tokens-light.json`**

验证 `DisabledTokenTest` 转 GREEN、`DocScreenshotGen.java` 可编译、`CatalogGen` 刷新 `docs/generated/tokens-light.json` 后 `"textDisabled":"#86898F"` 落盘（`tokens-dark.json` 逐字节不变）。

---

### Task 3: 清退手写灰、占位借用与 4.5 自派生（14 个组件 + `PrintUtil`）

**Files:**
- Modify: `src/org/swelement/ui/AstCascader.java`（`disabledInk` + 触发框禁用分支）
- Modify: `src/org/swelement/ui/AstSelect.java`（`disabledInk` + `display` 禁用分支 + `field` 禁用色 + `onThemeUpdated` + `selfCheck`）
- Modify: `src/org/swelement/ui/AstTimePicker.java`（触发框禁用分支 + `TimePanel.disabledItemInk` + `selfCheck`）
- Modify: `src/org/swelement/ui/AstCloseButton.java`（绘制 + `selfCheck`）
- Modify: `src/org/swelement/ui/AstInputNumber.java`（`syncFieldLook` 补 `setDisabledTextColor` + 步进按钮禁用墨）
- Modify: `src/org/swelement/ui/AstRate.java`（星形禁用墨 + `selfCheck`）
- Modify: `src/org/swelement/ui/AstTree.java`（`rowDisabledInk` + `selfCheck`）
- Modify: `src/org/swelement/ui/AstMenu.java`（`disabledInk` + `selfCheck`）
- Modify: `src/org/swelement/ui/AstContextMenu.java`（`disabledInk` + `selfCheck`）
- Modify: `src/org/swelement/ui/AstDropdown.java`（`disabledInk` + 绘制断言 + `selfCheck`）
- Modify: `src/org/swelement/ui/AstPagination.java`（`disabledInk` + `selfCheck`）
- Modify: `src/org/swelement/ui/AstRadio.java`（`disabledInk` + `selfCheck`）
- Modify: `src/org/swelement/ui/AstSegmented.java`（`disabledTextColor` + `selfCheck`）
- Modify: `src/org/swelement/ui/AstSplitButton.java`（`textColor` 禁用分支 + `selfCheck`）
- Modify: `src/org/swelement/framework/util/PrintUtil.java`（预览按钮禁用分支）

**Interfaces:**
- Consumes: `Theme.getTextDisabled()`（浅色 `#86898F`、暗色 `#8D9095`）
- Produces: 上述全部类禁用墨直取 `theme().getTextDisabled()`，无手写灰/占位借用/自派生；断言均走 `3.0f`。

- [ ] **Step 1: 逐类替换禁用墨与对应断言（精确落点）**

1. `AstCascader.java`：`disabledInk()` 改为 `return theme().getTextDisabled();`；触发框第 960-965 行溢出 `+N` 与第 973-978 行路径文本在 `!isEnabled()` 时改 `theme().getTextDisabled()` 并按 `3.0f` 断言对 `fillBase`。
2. `AstSelect.java`：`disabledInk()` 改为 `return theme().getTextDisabled();`；`display` 第 194 行改为 `!AstSelect.this.isEnabled() ? theme().getTextDisabled() : (showingPlaceholder ? theme().getTextPlaceholder() : theme().getTextRegular())`；构造器 `filterable` 块增加 `field.setDisabledTextColor(theme().getTextDisabled());`，并覆写 `onThemeUpdated` 刷新 `field.setDisabledTextColor(newTheme.getTextDisabled())`（以及 `field.setForeground(newTheme.getTextPrimary())` / `field.setCaretColor(newTheme.getTextPrimary())` 若未刷）；`selfCheck` 第 3356 行改为 `assert disabledInk().equals(theme().getTextDisabled())` + `assertContrast(disabledInk(), theme().getFillBlank(), "light AstSelect 禁用项墨", 3.0f)`，第 3372 行改为 `3.0f`。
3. `AstTimePicker.java`：第 698-699 行改 `theme().getTextDisabled()` + `3.0f`；`TimePanel.disabledItemInk()` 改为 `return org.swelement.core.theme.ThemeManager.getCurrent().getTextDisabled();`；`selfCheck` 第 1558-1566 行改为双主题统一 `assert TimePanel.disabledItemInk().equals(theme().getTextDisabled())` + `assertContrast(..., 3.0f)` + `!= 0xBFBFBF`；第 1762 行改 `theme().getTextDisabled()` + `3.0f`。
4. `AstCloseButton.java`：第 256 行改为 `theme().getTextDisabled()`；`selfCheck` 第 376-378 行改为与 `Color want = theme().getTextDisabled();` 比对（容差 ±10）。
5. `AstInputNumber.java`：`syncFieldLook()` 增加 `field.setDisabledTextColor(theme().getTextDisabled());`；步进按钮第 734 行改为 `theme().getTextDisabled()`，第 735 行补 `else assertContrast(ink, bg, "AstInputNumber btn disabled", 3.0f);`。
6. `AstRate.java`：第 481、486 行改为 `theme().getTextDisabled()`；`selfCheck` 第 810 行改为 `Color dis = rt.theme().getTextDisabled();`。
7. `AstTree.java`：`rowDisabledInk()` 改为 `return theme().getTextDisabled();`；`selfCheck` 第 2506 行改为 `3.0f`。
8. `AstMenu.java`：`disabledInk()` 改为 `return theme().getTextDisabled();`；`selfCheck` 第 1911-1918 行改为双主题统一 `assert disabledInk().equals(theme().getTextDisabled())` + `assertContrast(disabledInk(), rowFill(), tn + " AstMenu 子项禁用墨", 3.0f)` + `!= 0xC0C4CC`。
9. `AstContextMenu.java`：`disabledInk()` 与 `disabledInk(boolean hovered)` 均改为 `return theme().getTextDisabled();`；`selfCheck` 第 518-519 行改为 `3.0f`。
10. `AstDropdown.java`：`disabledInk()` 改为 `return theme().getTextDisabled();`；第 563、1032 行改为 `3.0f`。
11. `AstPagination.java`：`disabledInk()` 改为 `return theme().getTextDisabled();`；第 744 行改为 `3.0f`。
12. `AstRadio.java`：`disabledInk()` 改为 `return theme().getTextDisabled();`；第 597 行改为 `3.0f`。
13. `AstSegmented.java`：`disabledTextColor()` 改为 `return theme().getTextDisabled();`；第 982、992 行改为 `3.0f`。
14. `AstSplitButton.java`：`textColor()` 禁用分支改为 `return theme().getTextDisabled();`；第 703、713 行改为 `3.0f`。
15. `PrintUtil.java`：第 1706 行改为 `fg = theme.getTextDisabled();`；第 1728-1733 行改为先判 `!m.isEnabled()` 走 `assertContrast(fg, bg, ..., 3.0f)`，再判 `else if (type == PRIMARY)`，再判 `else` 走 `4.5f`。

- [ ] **Step 2: 编译并运行这 15 个类的 `selfCheck`**

确认全部 15 个自检通过（`java -ea` 退出码 0）。

---

### Task 4: 拆分 loading/禁用、清退其余 `getTextRegular` 禁用替身与内嵌文本域禁用色同步

**Files:**
- Modify: `src/org/swelement/ui/AstButton.java`（禁用分支 + link/textStyle loading 拆分 + `selfCheck`）
- Modify: `src/org/swelement/ui/AstSwitch.java`（拆分 `disabledInk()` 与 `loadingInk()`）
- Modify: `src/org/swelement/ui/AstColorPicker.java`（触发框禁用 + `selfCheck`）
- Modify: `src/org/swelement/ui/AstDatePicker.java`（禁用日 + `selfCheck`）
- Modify: `src/org/swelement/ui/AstTreeSelect.java`（触发框禁用路径）
- Modify: `src/org/swelement/ui/AstFloatField.java`（拆开浮动标签 `dimmedTextColor` 与禁用 `getTextDisabled` + `setDisabledTextColor` + `selfCheck`）
- Modify: `src/org/swelement/ui/AstInput.java`（构造器 + `onThemeUpdated` 同步 `setDisabledTextColor` 与 `setForeground`）
- Modify: `src/org/swelement/ui/AstTextArea.java`（构造器 + `onThemeUpdated` 同步 `setDisabledTextColor`）
- Modify: `src/org/swelement/ui/AstMentions.java`（构造器 + `onThemeUpdated` 同步 `setDisabledTextColor`）
- Modify: `src/org/swelement/ui/AstCheckbox.java`（清理两处陈旧 `#C0C4CC` 注释）
- Modify: `src/org/swelement/composite/AstToolLifeView.java`（`selfCheck` 禁用钮断言）
- Modify: `src/org/swelement/composite/AstWorkOrderReportPage.java`（`selfCheck` 禁用钮断言）
- Modify: `src/org/swelement/composite/AstTraceabilityView.java`（`selfCheck` 禁用钮断言）
- Modify: `src/org/swelement/composite/AstFormDrawer.java`（`selfCheck` 禁用钮断言）

**Interfaces:**
- Consumes: `Theme.getTextDisabled()`, `ElementTheme.fadeUntilContrast`
- Produces: 全库禁用态收口完成；`DisabledTokenTest` 与 `DisabledStateContractTest` 全绿。

- [ ] **Step 1: `AstButton.java` 与 `AstSwitch.java`（含 loading 拆分）**

1. `AstButton.java`：
   - `if (link)`：`fg = loading ? linkFg(type) : (!isEnabled() ? theme().getTextDisabled() : lerp(linkFg(type), linkHoverFg(type), hover));`
   - `else if (textStyle)`：
     ```java
     if (loading) {
         bg = new Color(0, 0, 0, 0);
         fg = textStyleFg();
         border = new Color(0, 0, 0, 0);
     } else if (!isEnabled()) {
         bg = new Color(0, 0, 0, 0);
         fg = theme().getTextDisabled();
         border = new Color(0, 0, 0, 0);
     } else {
         bg = textStyleFill(hover);
         fg = textStyleFg();
         border = new Color(0, 0, 0, 0);
     }
     ```
   - `else if (!isEnabled())`：第 971 行 `fg = theme().getTextDisabled();`。
   - `selfCheck`：第 1483-1484 行改 `assertContrast(theme().getTextDisabled(), theme().getFillBase(), "disabled on gray", 3.0f);` 与 `assertContrast(theme().getTextDisabled(), theme().getFillBlank(), "disabled on white", 3.0f);`；第 1585 行改 `assertContrast(db.theme().getTextDisabled(), db.theme().getFillBase(), "dark AstButton 禁用文字 on 禁用底", 3.0f);`。
2. `AstSwitch.java`：
   - `disabledInk()` 改为 `return theme().getTextDisabled();`。
   - 新增 `private Color loadingInk()` 返回 `ElementTheme.fadeUntilContrast(theme().getTextRegular(), theme().getFillBlank(), 4.5f)`（保持加载态 4.5:1）。
   - `paintComponent`：
     ```java
     boolean dis = !isEnabled();
     boolean dimmed = dis || loading;
     Color dimInk = dis ? disabledInk() : loadingInk();
     ```
     轨道、滑块、内嵌文字在 `dimmed` 时向 `dimInk` 淡出；加载旋转图标（`if (loading)`）用 `loadingInk()`；旁注文字用 `dis ? disabledInk() : (loading ? loadingInk() : theme().getTextRegular())`。

- [ ] **Step 2: 其余组件与 4 个组合件自检**

1. `AstColorPicker.java`：第 385-386 行、第 666 行改 `theme().getTextDisabled()` + `3.0f`。
2. `AstDatePicker.java`：第 1449-1450 行、第 3090 行改 `theme().getTextDisabled()` + `3.0f`。
3. `AstTreeSelect.java`：第 1564-1570 行在 `!isEnabled()` 时改用 `theme().getTextDisabled()` 并按 `3.0f` 断言对 `fillBase`。
4. `AstFloatField.java`：构造器加 `field.setDisabledTextColor(theme().getTextDisabled());`；`setEnabled` 改 `field.setForeground(enabled ? theme().getTextPrimary() : theme().getTextDisabled());` + `field.setDisabledTextColor(theme().getTextDisabled());`；前导图标第 601 行与浮动标签第 610 行在 `!isEnabled()` 时改 `theme().getTextDisabled()`（启用态浮动标签仍用 `dimmedTextColor()` 保 4.5:1）；`onThemeUpdated` 改 `field.setForeground(isEnabled() ? newTheme.getTextPrimary() : newTheme.getTextDisabled());` + `field.setDisabledTextColor(newTheme.getTextDisabled());` + `field.setCaretColor(field.getForeground());`；`selfCheck` 第 909 行改 `assertContrast(theme().getTextDisabled(), bg, "AstFloatField disabled-text", 3.0f);`。
5. `AstInput.java`：构造器第 214 行补 `field.setDisabledTextColor(theme().getTextDisabled());`；`onThemeUpdated` 补 `field.setForeground(newTheme.getTextPrimary());` 与 `field.setDisabledTextColor(newTheme.getTextDisabled());`。
6. `AstTextArea.java`：构造器第 163 行与 `onThemeUpdated` 第 523 行各补 `area.setDisabledTextColor(...getTextDisabled());`。
7. `AstMentions.java`：构造器第 101 行补 `textArea.setDisabledTextColor(theme().getTextDisabled());`，覆写 `onThemeUpdated` 同步 `textArea.setDisabledTextColor(newTheme.getTextDisabled());`。
8. `AstCheckbox.java`：更新第 523、569 行陈旧 `#C0C4CC` 注释。
9. `AstToolLifeView.java:981-984`、`AstWorkOrderReportPage.java:1125-1128`、`AstTraceabilityView.java:768-769,774-777`、`AstFormDrawer.java:954-957`：改 `getTextDisabled()` + `3.0f`。

- [ ] **Step 3: 跑 `DisabledTokenTest`、`DisabledStateContractTest` 与受影响自检（GREEN）**

```bash
python tmp-scratch/run-test-full.py "D:\Program Files\code\swing-element-ui-wt" test/java/org/swelement/core/theme/DisabledTokenTest.java org.swelement.core.theme.DisabledTokenTest tmp-scratch/green-token.txt
python tmp-scratch/run-test-full.py "D:\Program Files\code\swing-element-ui-wt" test/java/org/swelement/ui/DisabledStateContractTest.java org.swelement.ui.DisabledStateContractTest tmp-scratch/green-ui.txt
python tools/quick-checks.py
```
Expected: 全部 GREEN。

---

### Task 5: 生成明暗两主题前后对比图交用户确认（合入硬门禁）

**Files:**
- Generate (scratch, gitignored): `tmp-scratch/dis-board-after-{light,dark}.png`, `tmp-scratch/dis-compare-{light,dark}.png`

- [ ] **Step 1: 在工作树编译后的 `out/` 上运行 `DisBoardGen` 生成改后明暗两张对比板**
- [ ] **Step 2: 用 Python（PIL/标准库或 Java `BufferedImage`）把改前与改后左右并排拼成 `tmp-scratch/dis-compare-light.png` 与 `tmp-scratch/dis-compare-dark.png`（带标题标明「改前 / 改后」与分组标签）**
- [ ] **Step 3: 用 Read 工具自检两张拼接图无裁切/错位，并连同路径与视觉变化摘要提交给用户确认**
- [ ] **Step 4: 等待用户确认（未确认绝不合入 `main`）**

---

### Task 6: 文档/截图同步、两路只读审查、全量门禁与合入 `main`

**Files:**
- Modify: `docs/decision-log.md`
- Modify: `docs/superpowers/specs/component-design-guidelines.md`（§3.2 去掉「迁移中」）
- Modify: `AGENTS.md`（禁用态行去掉「存量组件的统一整改排在批次二」）
- Modify: `CHANGELOG.md`（`[未发布]` 记一笔）
- Regenerate: `docs/screenshots/{button,checkbox,input,radio,slider,switch}-disabled.png`

- [ ] **Step 1: 用户确认视觉后，刷新 6 张文档禁用截图并同步上述 4 份文档**
- [ ] **Step 2: 派两路只读 general-purpose 审查 agent（正确性路 + 规范/质量路），修复全部阻塞与应改项**
- [ ] **Step 3: 在三份 JDK（8u311、8u514、26）上验证新增 JUnit 测试，再在工作树跑全量 4 阶段门禁**

```bash
python tmp-scratch/gate-run.py "D:\Program Files\code\swing-element-ui-wt" "dis3to1"
python tmp-scratch/gate-summary.py "dis3to1"
python tmp-scratch/eol-check.py "D:\Program Files\code\swing-element-ui-wt"
```

- [ ] **Step 4: 按实测结果回填下方执行记录（门禁完后再改纯文字并快检重跑 `DocSnippetCheck`），在工作树提交并快进合入 `main`，清理工作树（不推送远端）**

---

## 执行记录

- 执行中补充发现（已在工作树内一并修齐）：
  1. 快检首跑抓出 4 处遗漏：`AstDropdown.ItemRow.paintComponent` 在禁用 3.0f 断言之后还有一条无守卫的
     `assertContrast(textColor, bgOpaque, "AstDropdown.ItemRow hover-text")`（按 4.5 拦截了禁用行，加
     `if (item.enabled)` 守卫）；`AstDatePicker:3074`、`AstTimePicker:1733`、`AstColorPicker:632` 的自检
     像素断言仍写死期待 `textRegular`（改为期待 `textDisabled`）。
  2. 前后对比板目检抓出 4 处禁用态图标仍未跟随令牌：`AstTimePicker` 右侧时钟图标（原 `textRegular`）与
     `AstSelect`/`AstCascader`/`AstTreeSelect` 右侧下拉箭头（原 `textPlaceholder`），在 `!isEnabled()` 时
     均改取 `theme().getTextDisabled()`（启用态不动）。
  3. `DisabledStateContractTest` 补了第 5 个用例覆盖触发框/控件渲染与 `AstFloatField` 启用标签 4.5 vs 禁用
     令牌；`renderOffscreen` 改为递归布局以覆盖 `AstSelect` 内嵌子面板。两套新测试在 JDK 8u311、Temurin 8u514、
     JDK 26 上全部通过。
- 视觉确认：已生成明暗两主题各自真实底色（`#FFFFFF` / `#141414`）的四组前后左右对比板（`dis-compare-light.png` /
  `dis-compare-dark.png`），覆盖手写/占位灰变深、4.5 自派生变浅、`textRegular` 替身静音、内嵌文本域禁用前景色
  以及 `AstSwitch`/`AstButton` 加载态对照，已交用户目检确认（用户回复「没问题」）。
- 审查发现（两路只读审查：正确性路 + 规范/测试/文档路，全部阻塞与应改已修齐）：
  1. **阻塞 1（正确性路）**：`AstSegmented` 禁用态仍绘完整暗色 `selOverlay()`（`#5C5D5D`），`#8D9095` 落其上仅 2.06:1 —— 禁用态选中段改为下沉底 `disabledSelBg()`（暗色 `fillBlank` 5.75:1 / 浅色 `borderLighter` 3.02:1）。
  2. **阻塞 2（正确性路）**：`AstTimePicker.TimePanel` 列表渲染器对禁用项调 `c.setEnabled(false)`，Swing `BasicLabelUI` 会忽略 `foreground` 退回 LAF 默认灰 —— 改为保持 `c.setEnabled(true)` 并显式设 `c.setBackground(theme().getFillBlank())`（点击拦截仍由 `applySelection` 守卫）。
  3. **阻塞 3 + 应改（规范/测试路）**：`DisabledStateContractTest` 原用中文像素采样存在跨 OS/CI 字体栅格断崖与 `AstSegmented` 误采分隔线假绿，且 4 处加载/启用断言在暗色下仅判 `>= 4.5` 存在假绿 —— 整体重写为 `ColorRecordingGraphics2D` 绘制期精确颜色捕获，零字体栅格依赖、双主题精确等值断言，并补齐 `AstSegmented` 已选+禁用、`TimePanel` 禁用行渲染器、`AstSwitch` 滑块加载标记与 `inlinePrompt`、以及 9 个 `JTextComponent` 的回归覆盖。
  4. **其余应改与采纳建议**：`AstSwitch` 滑块上旋转加载标记改对实际滑块底 `knobColor` 派生 `>= 4.5:1`（原 2.57–2.92:1）、`inlinePrompt` 在淡出轨道上保持白墨（原跌至 2.24:1）；补齐 `AstPagination.jumper`、`AstTransfer` 左右搜索框与 `AstMarkdown.pane` 的 `setDisabledTextColor`（全库共 9 个内嵌 `JTextComponent`）；`PrintUtil.PreviewButton` 禁用 `PRIMARY` 改 `fillBase` + `borderLight` 边框并对启用态原色检查加静息守卫；同步 `ElementLightTheme.getTextDisabled()` javadoc 与规范 §4.1；统一三份文档中「13 处自派生」「9 个内嵌文本域」「4 张变化截图」统计口径并还原未发生禁用色变化的 `slider-disabled.png` / `input-disabled.png`；移除 `AstInputNumber` 绘制期新增 `assertContrast`（按 §12.1）、精简 `ElementLightTheme.selfCheck()` 保持冻结区最小改动、补齐 3 处 `onThemeUpdated` 判空守卫并清理相邻陈旧注释。
- 门禁与收尾：审查修复全部落地后跑完四阶段全量门禁，四个阶段退出码全 0（清单以 `run-checks.bat` 为准），
  JUnit 两入口（`--junit` 与 `run-tests.bat`）一致 `OK (225 tests)`（套件 218 -> 225：新增
  `DisabledTokenTest` 2 例 + `DisabledStateContractTest` 5 例）；新增两套 JUnit 在 JDK 8u311、Temurin 8u514、
  JDK 26 三份 JDK 上全部通过。换行核对：43 个变更/新增文本文件全部纯 CRLF、无混用。门禁跑完后仅更新本节
  与设计文档状态行（纯文字），随即快检重跑 `DocSnippetCheck`。
- 提交号：（随本批次快进合入 `main`，见 `git log`）。
