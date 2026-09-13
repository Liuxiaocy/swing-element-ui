# 框架优化 Phase C（O5 主题派生公式层 + O4 文字亚像素）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把散落在组件里的 hover/press 颜色数学统一为 ElementTheme/Theme 的派生公式层（Radiance"体块感派生、文字对比度恒定"模型），并让文字渲染接入系统桌面 AA 提示（LCD 亚像素）。

**Architecture:** `ElementTheme` 新增 `lighten/darken`（与旧组件私有实现逐位一致的纯算法）；`Theme` 接口新增 default 派生方法 `hoverSurface/pressSurface`（默认 20% 提亮 / 90% 压暗，dark 主题可覆写）；AstButton 删除私有 `shade/mixWithWhite` 全部改用公式层（零视觉漂移，特征断言守护）；`AstAbstractComponent.createGraphics` 优先应用 `awt.font.desktophints`。

**Tech Stack:** Java 8（`--release 8`）、零依赖、Swing；自检 = `java -ea` 断言；全量回归 `python tools/run-checks.py`（沙箱禁 cmd.exe）。

**Spec:** `docs/superpowers/specs/2026-09-12-smoothness-optimization-design.md`（§4 O4/O5、§3.2 Radiance 公式、§5 动效规范）

## Global Constraints

- Java 8 语法；零外部依赖。
- **零视觉漂移**：颜色迁移前后逐位一致（特征断言守护）；所有既有 WCAG 对比度断言保留且必须通过。
- `Theme` 公开 API 只增不改（default 方法不破坏 MockTheme 等既有实现）；`ElementTheme` 只增不改。
- 颜色不落静态常量，全部经 ThemeManager/参数传入（ElementTheme 现有纪律）。
- 编译：`"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -encoding UTF-8 -d out @out/sources.txt`；自检：`"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out <类>`；全量：`python tools/run-checks.py`。
- 提交中文 Conventional Commits，每 Task 一提交。

---

### Task 1: ElementTheme.lighten/darken（颜色派生算法层）

**Files:**
- Modify: `src/org/swelement/core/ElementTheme.java`（lerp 系工具后追加）

**Interfaces:**
- Produces: `public static Color lighten(Color c, float amount)`（向白插值，与旧组件私有 mixWithWhite 逐位一致）；`public static Color darken(Color c, float factor)`（通道乘法压暗，与旧 shade 逐位一致）。

- [ ] **Step 1: selfCheck 追加失败断言（RED）**

`ElementTheme.selfCheck()` 中 `assertContrast(textPrimary(), ...)` 之前插入：

```java
        // lighten/darken：与组件旧私有实现逐位一致（迁移零漂移的数学基础）
        Color probe = new Color(0x40, 0x9E, 0xFF);
        Color light = lighten(probe, 0.2f);
        assert light.getRed() == Math.round(0x40 * 0.8f + 255 * 0.2f) : "lighten R";
        assert light.getGreen() == Math.round(0x9E * 0.8f + 255 * 0.2f) : "lighten G";
        assert light.getBlue() == Math.round(0xFF * 0.8f + 255 * 0.2f) : "lighten B";
        assert lighten(probe, 0f).equals(probe) && lighten(probe, 1f).equals(Color.WHITE) : "lighten 端点";
        Color dark = darken(probe, 0.9f);
        assert dark.getRed() == Math.round(0x40 * 0.9f) : "darken R";
        assert dark.getBlue() == Math.round(0xFF * 0.9f) : "darken B";
        assert darken(probe, 1f).equals(probe) : "darken 恒等端点";
```

- [ ] **Step 2: 确认 RED**（编译错误：lighten/darken 不存在）

Run: 编译 → 预期 `找不到符号: 方法 lighten`。

- [ ] **Step 3: 实现（GREEN）**

`lerp(int,int,float)` 重载之后追加：

```java
    /**
     * 向白色提亮（Radiance 体块感派生的亮向操作）。
     * <p>与旧组件私有 mixWithWhite 逐位一致：{@code round(c*(1-amount) + 255*amount)}。
     *
     * @param c      原始颜色
     * @param amount 白色占比 [0,1]，越大越亮
     * @return 提亮后的颜色
     */
    public static Color lighten(Color c, float amount) {
        return lerp(c, Color.WHITE, amount);
    }

    /**
     * 通道等比压暗（Radiance 体块感派生的暗向操作）。
     * <p>与旧组件私有 shade 逐位一致：{@code round(channel * factor)}。
     *
     * @param c      原始颜色
     * @param factor 缩放因子 (0,1]，越小越暗
     * @return 压暗后的颜色
     */
    public static Color darken(Color c, float factor) {
        return new Color(
                Math.round(c.getRed() * factor),
                Math.round(c.getGreen() * factor),
                Math.round(c.getBlue() * factor));
    }
```

（`lerp(Color,Color,float)` 内部即 `round(c*(1-t)+255t)`，端点 0/1 严格成立——若有浮点边界偏差以实测断言为准修正实现而不是放宽断言。）

- [ ] **Step 4: GREEN + 提交**

Run: 编译 → `java -ea -cp out org.swelement.core.ElementTheme` → `ElementTheme self-check OK`。

```bash
git add src/org/swelement/core/ElementTheme.java
git commit -m "feat(core): ElementTheme 新增 lighten/darken 颜色派生算法（Task 1/5）"
```

---

### Task 2: Theme 接口 default 派生方法（hoverSurface/pressSurface）

**Files:**
- Modify: `src/org/swelement/core/theme/Theme.java`（扩展方法区追加）

**Interfaces:**
- Consumes: `ElementTheme.lighten/darken`（Task 1）。
- Produces: `default Color hoverSurface(Color surface)` = `lighten(surface, 0.2f)`；`default Color pressSurface(Color surface)` = `darken(surface, 0.9f)`。dark 主题将来覆写即可改变全框架按压感。

- [ ] **Step 1: ElementLightTheme.selfCheck 追加契约断言（RED）**

`ElementLightTheme` 自检（现有 token 值断言之后）追加：

```java
        // 派生公式契约：hover=20% 提亮、press=90% 压暗（Radiance 体块感模型，文字/边框 token 不参与）
        Color probe = new Color(0x40, 0x9E, 0xFF);
        assert theme.hoverSurface(probe).equals(ElementTheme.lighten(probe, 0.2f)) : "hoverSurface 契约";
        assert theme.pressSurface(probe).equals(ElementTheme.darken(probe, 0.9f)) : "pressSurface 契约";
        // 体块感派生不得改变文字 token 的可用性：派生后仍应与深色文字保持对比度
        ElementTheme.assertContrast(theme.getTextRegular(), theme.hoverSurface(Color.WHITE), "textRegular on hoverSurface");
        ElementTheme.assertContrast(theme.getTextRegular(), theme.pressSurface(Color.WHITE), "textRegular on pressSurface");
```

（import 需补 `org.swelement.core.ElementTheme`；`theme` 为该自检中已有的 ElementLightTheme 实例，以实际变量名为准。）

- [ ] **Step 2: 确认 RED**（编译错误：hoverSurface 不存在）

- [ ] **Step 3: 实现（GREEN）**

`Theme.java` 的 `getSize(String)` 之后追加：

```java
    // 状态派生（体块感公式）

    /**
     * 未选中表面色的悬停态：向亮提携 20%（Radiance 体块感模型）。
     * <p>仅改变"体块感"；文字（onContainer）与边框（outline）token 不参与派生，
     * 文字对比度不受 hover 影响。dark 主题可覆写为向暗插值。
     *
     * @param surface 表面基准色
     * @return 悬停态表面色
     */
    default Color hoverSurface(Color surface) {
        return org.swelement.core.ElementTheme.lighten(surface, 0.2f);
    }

    /**
     * 未选中表面色的按下态：等比压暗 10%。
     * <p>体块感公式的暗向操作；dark 主题可覆写。
     *
     * @param surface 表面基准色
     * @return 按下态表面色
     */
    default Color pressSurface(Color surface) {
        return org.swelement.core.ElementTheme.darken(surface, 0.9f);
    }
```

- [ ] **Step 4: GREEN + 回归 + 提交**

Run: 编译 → `java -ea` 跑 `org.swelement.core.theme.ElementLightTheme`、`org.swelement.core.theme.ThemeManager`（MockTheme 不受 default 方法影响）→ OK。

```bash
git add src/org/swelement/core/theme/Theme.java src/org/swelement/core/theme/ElementLightTheme.java
git commit -m "feat(theme): Theme 新增 hoverSurface/pressSurface 体块感派生公式（Task 2/5）"
```

---

### Task 3: AstButton 手调色迁移（去私有化，零漂移）

**Files:**
- Modify: `src/org/swelement/ui/AstButton.java`（删私有 shade/mixWithWhite，调用点替换）

**Interfaces:**
- Consumes: `ElementTheme.lighten/darken`（Task 1）、`theme().hoverSurface()/pressSurface()`（Task 2）。
- Produces: 组件层不再有颜色数学副本。

- [ ] **Step 1: 先加特征断言（迁移护栏，加在 AstButton.selfCheck 现有对比度断言之前）**

```java
        // 零漂移护栏：迁移后公式输出必须与旧手调数学逐位一致
        Color probe = new Color(0x40, 0x9E, 0xFF);
        assert hoverBg(PRIMARY).equals(ElementTheme.lighten(baseBg(PRIMARY), 0.2f)) : "hoverBg 公式漂移";
        assert hoverBg(PRIMARY).equals(theme().hoverSurface(baseBg(PRIMARY))) : "hoverSurface 与 lighten(0.2) 漂移";
        assert activeBg(PRIMARY).equals(ElementTheme.darken(baseBg(PRIMARY), 0.9f)) : "activeBg 公式漂移";
        assert activeBg(PRIMARY).equals(theme().pressSurface(baseBg(PRIMARY))) : "pressSurface 与 darken(0.9) 漂移";
        assert plainBg(PRIMARY).equals(ElementTheme.lighten(typeColor(PRIMARY), 0.9f)) : "plainBg 公式漂移";
```

（import 补 `org.swelement.core.ElementTheme`；PRIMARY 为本类常量。）此时断言应**直接通过**（旧实现即此数学）——这是重构护栏不是 RED；若任何一条失败，说明旧数学与推断不符，停下报告差异，不得继续迁移。

- [ ] **Step 2: 迁移（护栏全绿下进行）**

1. 删除私有方法 `shade(Color,float)` 与 `mixWithWhite(Color,float)`（AstButton.java:560-590 附近）。
2. 全部调用点替换（IDE 逐个编译错误驱动）：
   - `mixWithWhite(x, a)` → `ElementTheme.lighten(x, a)`
   - `shade(x, f)` → `ElementTheme.darken(x, f)`
   - `hoverBg(int type)` 非 DEFAULT 分支 `mixWithWhite(baseBg(type), 0.2f)` → `theme().hoverSurface(baseBg(type))`
   - `activeBg(int type)` 非 DEFAULT 分支 `shade(baseBg(type), 0.9f)` → `theme().pressSurface(baseBg(type))`
   - DEFAULT 分支与其他 plain/text 方法保持显式 amount 调 `ElementTheme.lighten/darken`。
3. Step 1 特征断言中的 `ElementTheme.lighten(baseBg(PRIMARY), 0.2f)` 等左式保留（它们对照的是新实现）。

- [ ] **Step 3: 验证 + 提交**

Run: 编译 → `java -ea -cp out org.swelement.ui.AstButton` → `AstButton self-check OK`（特征断言 + 全部对比度断言）。

```bash
git add src/org/swelement/ui/AstButton.java
git commit -m "refactor(ui): AstButton 手调色迁移至主题派生公式，删除私有颜色数学（Task 3/5）"
```

---

### Task 4: O4 文字渲染接入系统桌面 AA 提示

**Files:**
- Modify: `src/org/swelement/framework/AstAbstractComponent.java`（createGraphics，约 :101-107）

**Interfaces:**
- Produces: `createGraphics` 优先应用 `Toolkit.getDesktopProperty("awt.font.desktophints")`（LCD 亚像素），取不到回落现有 `TEXT_ANTIALIAS_ON`。

- [ ] **Step 1: selfCheck 追加断言（RED）**

`AstAbstractComponent` 的 `selfCheckRemoveNotify()` 之外新增静态自检 `selfCheckGraphics()`（main 调用两个）：

```java
    /** 自检：createGraphics 应用系统桌面文字 AA 提示（LCD 亚像素），无则回落灰度 AA。 */
    static void selfCheckGraphics() {
        AstInteractiveComponent comp = new AstInteractiveComponent() {
            @Override protected void selfCheck() { }
        };
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(10, 10, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g2 = comp.createGraphics(img.getGraphics());
        try {
            Object hints = java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
            Object actual = g2.getRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING);
            if (hints instanceof java.util.Map) {
                @SuppressWarnings("unchecked")
                java.util.Map<java.awt.RenderingHints.Key, Object> map = (java.util.Map<java.awt.RenderingHints.Key, Object>) hints;
                Object expected = map.get(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING);
                if (expected != null) {
                    assert expected.equals(actual) : "desktophints 存在时文字 AA 应取系统值, expected=" + expected + " actual=" + actual;
                } else {
                    assert java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON.equals(actual) : "无 TEXT 键时回落 ON";
                }
            } else {
                assert java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON.equals(actual) : "无 desktophints 时回落 ON";
            }
        } finally {
            g2.dispose();
        }
        System.out.println("AstAbstractComponent graphics self-check OK");
    }

    public static void main(String[] args) throws Exception {
        selfCheckGraphics();
        selfCheckRemoveNotify();
    }
```

（main 若已存在则合并调用。）

- [ ] **Step 2: 确认 RED**

Run: 编译 → `java -ea -cp out org.swelement.framework.AstAbstractComponent`
Expected: FAIL——当前 createGraphics 固定 `TEXT_ANTIALIAS_ON`，而 Windows 桌面默认返回 LCD 值（若沙箱 headless 无 desktophints 则回落分支直接过——此时 RED 不复现，照常实现并在报告注明"RED 未复现（环境无桌面提示）"）。

- [ ] **Step 3: 实现（GREEN）**

`createGraphics()` 改为：

```java
    protected Graphics2D createGraphics(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        // 系统桌面文字 AA（LCD 亚像素）优先——覆盖上面的灰度默认值；不可用环境静默回落
        Object desktopHints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (desktopHints instanceof Map) {
            try {
                @SuppressWarnings("unchecked")
                Map<RenderingHints.Key, Object> hints = (Map<RenderingHints.Key, Object>) desktopHints;
                g2.addRenderingHints(hints);
            } catch (ClassCastException ignored) {
                // 非 JDK 期望的 map 类型，保持默认
            }
        }
        return g2;
    }
```

（import 补 `java.awt.Toolkit`、`java.util.Map`；javadoc 更新说明优先级。）

- [ ] **Step 4: GREEN + 回归 + 提交**

Run: 编译 → `java -ea` 跑 `org.swelement.framework.AstAbstractComponent`、`org.swelement.ui.AstButton`、`org.swelement.ui.AstInput` → OK。

```bash
git add src/org/swelement/framework/AstAbstractComponent.java
git commit -m "feat(framework): 文字渲染接入系统桌面 AA 提示（LCD 亚像素）（Task 4/5）"
```

---

### Task 5: 全量回归收口

**Files:**
- 无新文件（ElementTheme/ElementLightTheme/ThemeManager/AstAbstractComponent 自检均已扩）。

- [ ] **Step 1: 全量回归**

Run: 编译 → `python tools/run-checks.py`
Expected: ALL 75 CHECKS PASSED。偶发时序失败重跑一次确认。

- [ ] **Step 2: spec 勾稽（本计划不改 spec——O5 的"token 分组重命名"与"91 处 go 直驱迁移"经裁定不在本期，spec §6 分期表保持）**

Run: 无代码动作；执行者在报告中确认三条裁定已记录于 SDD ledger。

- [ ] **Step 3: 提交（如有 run-checks 编号漂移等收尾改动则一并；无则空提交跳过，报告注明）**

---

## Self-Review 记录

- **Spec 覆盖**：O5 的落地形态按盘点收窄——"token 分组重命名（surface/outline/onContainer）"不做（现有 getter 已是语义 token，纯重命名 churn，记 Ruling）；"派生公式 + 组件迁移"落 Task 1-3（AstButton 是唯一颜色数学副本持有者；AstCloseButton 为带断言的常量 token 保留；其余组件已是 lerp(token) 公式）；"hover/press 不影响文字对比度"以 Task 2 对比度断言落地。O4 全落 Task 4。
- **有意收窄（Ruling 备案）**：91 处存量 `anim.go` 直驱调用点迁移、O6.2 Behavior 抽象、AstLoading/AstIcon Timer 迁移仍挂 backlog；阴影半径接主题 token 延后。
- **占位符**：无；代码完整。
- **类型一致性**：`lighten(Color,float)/darken(Color,float)` 在 Task 1 定义、Task 2/3 消费；`hoverSurface/pressSurface` 在 Task 2 定义（Theme default）、Task 3 消费。
- **风险预案**：Task 3 特征断言若失败即停（说明旧数学与推断不符）；Task 4 的 RED 在无桌面提示环境不复现属预期，报告注明即可。
