# Map Token 层落地与暗色硬编码治理实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在 Theme 接口落地 AntD 式 map 派生层（主色淡染填充/描边/深文字三个 token），把组件层残留的主色/禁用色硬编码迁到令牌，修订指导已删 API 的过时规范文档。

**Architecture:** Theme 接口新增 3 个 default 派生方法（light 返回历史字面值保渲染逐位不变，dark 从 primary 派生）。组件迁移后 light 渲染**逐位不变**（本批硬约束），dark 只在既有缺陷处变化（按钮禁用态不可读、禁用描边浅色、checkbox/menu 禁用墨）。沿用 `getDangerText():83` 的「ensureContrast 派生 + selfCheck 断言」范式与 AstInput 图标墨的「light 字面值逐位回归钉」范式。

**Tech Stack:** Java 8（接口 default 方法）、项目 -ea selfCheck 体系、run-checks.bat 门禁（145 项）。

**Spec:** 系统审核报告 §三（令牌体系 vs AntD）+ `docs/superpowers/specs/component-design-guidelines.md`（本批同时修订该文档）。

## Global Constraints

- **light 主题渲染逐位不变**：所有 light 分支历史字面值（#ECF5FF / #C6E2FF / #1d6fb5 / #C0C4CC / #F5F7FA / #E4E7ED）必须原值进入 token 或由既有 token 承载；每处迁移配「light 逐位回归钉」断言。
- dark 只允许三类变化：按钮禁用态底/边（1.4:1 不可读缺陷修复）、按钮 plain DEFAULT hover 描边（刺眼浅蓝）、checkbox 禁用墨（浅色字面值）。AstMenu 暗色 activeFill 用 getFillLight 的既有选择**不改**。
- 可跳过项（本批不动，避免 light 视觉变化）：AstCheckbox 勾选框圆角 4（getRadiusBase 语义为 ×2，直改会变形）。
- 既有约束沿用：JDK 1.8、`cmd //c build.bat`、单类自检 `"C:\Program Files\Java\jdk1.8.0_311\bin\java.exe" -ea -cp out <FQCN>`、每任务一提交（`fix/refactor(scope): 中文描述`）、分支 `refactor/map-token`。
- 文档措辞与代码同步改（T6），防「规范制造 token 逃逸」复发。

---

### Task 1: Theme 接口三个 map 派生 token

**Files:**
- Modify: `src/org/swelement/core/theme/Theme.java`（getDangerText :83 附近新增三个 default）、`src/org/swelement/core/theme/ThemeManager.java`（selfCheck 内加双主题回归钉）

**Interfaces:**
- Produces（后续任务消费，签名固定）:
  - `default Color getPrimaryFillTint()` — light=`new Color(0xEC,0xF5,0xFF)`（不透明）；dark=`new Color(primary.r, primary.g, primary.b, 18)`（α18 半透明，与 AstButton 既有 dark 渲染逐位一致）
  - `default Color getPrimaryBorderTint()` — light=`new Color(0xC6,0xE2,0xFF)`（不透明）；dark=`ElementTheme.composite(new Color(primary.r,primary.g,primary.b,60), getFillBase())`（不透明主色淡染，可作 lerp 终点不消失）
  - `default Color getPrimaryTextDeep()` — light=`new Color(0x1D,0x6F,0xB5)`；dark=`ElementTheme.ensureContrast(getPrimary(), getFillBlank(), 4.5f)`（与 AstCloseButton.defaultHoverInk dark 分支逐位一致）

- [ ] **Step 1: ThemeManager.selfCheck 加双主题回归钉（RED=编译错误）**

```java
        // map 层回归钉：light 保留历史字面值（渲染逐位不变），dark 为派生公式
        String savedMapTokTheme = getCurrent().getName();
        try {
            setCurrent("element-light");
            Theme lt = getCurrent();
            assert lt.getPrimaryFillTint().getRGB() == new Color(0xEC, 0xF5, 0xFF).getRGB() : "light primaryFillTint 历史字面值";
            assert lt.getPrimaryBorderTint().getRGB() == new Color(0xC6, 0xE2, 0xFF).getRGB() : "light primaryBorderTint 历史字面值";
            assert lt.getPrimaryTextDeep().getRGB() == new Color(0x1D, 0x6F, 0xB5).getRGB() : "light primaryTextDeep 历史字面值";
            setCurrent("element-dark");
            Theme dk = getCurrent();
            Color dp = dk.getPrimary();
            assert dk.getPrimaryFillTint().equals(new Color(dp.getRed(), dp.getGreen(), dp.getBlue(), 18)) : "dark primaryFillTint=α18 主色";
            assert dk.getPrimaryTextDeep().getRGB()
                == org.swelement.core.ElementTheme.ensureContrast(dp, dk.getFillBlank(), 4.5f).getRGB() : "dark primaryTextDeep 派生公式";
        } finally {
            setCurrent(savedMapTokTheme);
        }
```

（插入位置：ThemeManager.selfCheck 既有主题切换断言附近；`Theme` 类型该文件已 import。）

- [ ] **Step 2: 实现三个 default（Theme.java，getDangerText 之后）**

```java
    /**
     * 主色淡染填充面（map token，AntD primary-light-9 对应物）。
     * <p>light = 历史字面值 #ECF5FF（渲染逐位不变）；dark = α18 主色半透明
     * （调用方叠加在自身底色上，与既有 dark 渲染一致）。AstButton 文字按钮
     * hover 淡染/对比参照面、AstMenu active 填充的 light 分支共用。
     *
     * @return 主色淡染填充
     */
    default Color getPrimaryFillTint() {
        if (isDark()) {
            Color p = getPrimary();
            return new Color(p.getRed(), p.getGreen(), p.getBlue(), 18);
        }
        return new Color(0xEC, 0xF5, 0xFF);
    }

    /**
     * 主色淡染描边（map token，AntD primary-light-5 对应物）。
     * <p>light = 历史字面值 #C6E2FF；dark = α60 主色对 fillBase 合成的**不透明**
     * 淡染（旧实现 dark 下直用 light 字面值成刺眼浅蓝；不透明保证可作 lerp 终点）。
     *
     * @return 主色淡染描边
     */
    default Color getPrimaryBorderTint() {
        if (isDark()) {
            Color p = getPrimary();
            return org.swelement.core.ElementTheme.composite(
                    new Color(p.getRed(), p.getGreen(), p.getBlue(), 60), getFillBase());
        }
        return new Color(0xC6, 0xE2, 0xFF);
    }

    /**
     * 主色深文字变体（map token）：原生 primary 在 light 白底仅 2.78:1，文字场景需深化。
     * <p>light = 历史字面值 #1D6FB5；dark = {@code ensureContrast(primary, fillBlank, 4.5)}
     * （dark primary 本达标则原样返回）。AstCloseButton hover 墨共用。
     *
     * @return 主色深文字变体
     */
    default Color getPrimaryTextDeep() {
        if (isDark()) {
            return org.swelement.core.ElementTheme.ensureContrast(getPrimary(), getFillBlank(), 4.5f);
        }
        return new Color(0x1D, 0x6F, 0xB5);
    }
```

- [ ] **Step 3: GREEN + 编译 + 提交**

Run: `cmd //c build.bat`（exit 0）→ java -ea ThemeManager（OK）

```bash
git add src/org/swelement/core/theme/Theme.java src/org/swelement/core/theme/ThemeManager.java
git commit -m "feat(theme): map 层三 token——primaryFillTint/primaryBorderTint/primaryTextDeep（light 字面值逐位，dark 派生）"
```

---

### Task 2: AstButton 迁移（4 处硬编码 + 暗色禁用矩阵）

**Files:**
- Modify: `src/org/swelement/ui/AstButton.java`（:592-612 textStyleFill/textStyleFg、:750/:769 hover 边框、:755/:757 禁用态、selfCheck）

- [ ] **Step 1: selfCheck 加暗色禁用断言（RED，1.4:1 实证）**

在 AstButton.selfCheck 既有主题矩阵附近加：

```java
        // 暗色禁用态矩阵（缺陷：禁用底/边硬编码 light 字面值，dark textRegular 对 #F5F7FA 仅 ~1.4:1）
        String savedBtnDisTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            AstButton db = new AstButton("禁用");
            db.setEnabled(false);
            assertContrast(disabledFg(), disabledBg(), "dark AstButton 禁用文字 on 禁用底");
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedBtnDisTheme);
        }
```

（`disabledFg()/disabledBg()` 为 paint 禁用分支实际用色的同源私有助手——随 Step 2 迁移一起落；若 paint 内联则抽方法供 paint 与断言共用，参照 AstInput.disabledBorder 范式。）

Run: java -ea AstButton → Expected: RED（对比度 ~1.4:1）

- [ ] **Step 2: 实现（四处迁移，light 逐位不变）**

```java
    // :592-598 文字按钮 hover 淡染（token 已含主题差异：light 不透明/dark α18）
    private Color textStyleFill(float hover) {
        Color base = theme().getPrimaryFillTint();
        return new Color(base.getRed(), base.getGreen(), base.getBlue(),
                Math.round(base.getAlpha() * hover));
    }

    // :604-612 文字按钮墨（dark 参照面 = α18 淡染合成，公式不变仅改取值来源）
    private Color textStyleFg() {
        Color tint = theme().getPrimaryFillTint();
        Color ref = theme().isDark()
                ? ElementTheme.composite(tint, theme().getFillBlank())
                : tint;
        return ElementTheme.ensureContrast(theme().getPrimary(), ref, 4.5f);
    }
```

:750 与 :769 两处 `lerp(theme().getBorderBase(), new Color(0xC6E2FF), hover)` → `lerp(theme().getBorderBase(), theme().getPrimaryBorderTint(), hover)`。
:755 `new Color(0xF5F7FA)` → `theme().getFillBase()`（ElementLightTheme.FILL_BASE=#F5F7FA 逐位，dark 自动切深底）；:757 `new Color(0xE4E7ED)` → `theme().getBorderLight()`（=#E4E7ED 逐位）。

- [ ] **Step 3: GREEN（含既有 light 断言零变化）+ 编译 + 提交**

```bash
git add src/org/swelement/ui/AstButton.java
git commit -m "refactor(button): 主色淡染/禁用态迁移 map token 与既有令牌——修复 dark 禁用态 1.4:1 不可读与刺眼浅蓝 hover 边"
```

---

### Task 3: AstMenu activeFill 迁移

**Files:**
- Modify: `src/org/swelement/ui/AstMenu.java`（:91 常量删除、:804 activeFill）

- [ ] **Step 1: 迁移（无自检引用 ACTIVE_FILL，grep 已证）**

```java
    // :804（dark 分支保持 getFillLight 的既有选择不动）
    Color activeFill() {
        return theme().isDark() ? theme().getFillLight() : theme().getPrimaryFillTint();
    }
```

删除 :91 `static final Color ACTIVE_FILL = new Color(0xEC, 0xF5, 0xFF);`（javadoc 若引用同步删）。

- [ ] **Step 2: AstMenu.selfCheck 加 light 逐位钉**

```java
        // activeFill light 历史字面值回归钉（原 ACTIVE_FILL 常量迁 map token）
        org.swelement.core.theme.ThemeManager.setCurrent("element-light");
        assert activeFill().getRGB() == new Color(0xEC, 0xF5, 0xFF).getRGB()
            : "light activeFill 必须与历史字面值 #ECF5FF 逐位一致";
```

（放入既有主题矩阵的 light 档位；执行时按 AstMenu.selfCheck 结构对齐 save/restore 写法。）

- [ ] **Step 3: GREEN + 编译 + 提交**

```bash
git add src/org/swelement/ui/AstMenu.java
git commit -m "refactor(menu): activeFill light 分支迁 primaryFillTint token"
```

---

### Task 4: AstCloseButton hover 墨迁移

**Files:**
- Modify: `src/org/swelement/ui/AstCloseButton.java`（:65-70 defaultHoverInk）

- [ ] **Step 1: 迁移**

```java
    /**
     * 默认 hover 墨（S-1 token 化，map token 承载）：公式整体迁
     * {@link org.swelement.core.theme.Theme#getPrimaryTextDeep}——light=#1d6fb5
     * 历史字面值（零变化）、dark=ensureContrast(primary, fillBlank, 4.5)。
     * 宿主组件（AstTag/AstAlert 等）设置的颜色不受本默认值影响。
     */
    private Color defaultHoverInk() {
        return theme().getPrimaryTextDeep();
    }
```

- [ ] **Step 2: 既有自检即回归钉**（:294 light 逐位断言、dark 派生断言继续覆盖）

Run: java -ea AstCloseButton → Expected: 全绿（token 公式与原实现逐位一致）

- [ ] **Step 3: 编译 + 提交**

```bash
git add src/org/swelement/ui/AstCloseButton.java
git commit -m "refactor(close-button): hover 墨迁 primaryTextDeep map token"
```

---

### Task 5: 禁用墨字面值清理（AstCheckbox ×4 + AstMenu disabledInk）

**Files:**
- Modify: `src/org/swelement/ui/AstCheckbox.java`（:180/:183/:205/:227）、`src/org/swelement/ui/AstMenu.java`（:835）

- [ ] **Step 1: 迁移（Theme.getTextDisabled() light=#C0C4CC 逐位、dark=#8D9095 自动生效）**

AstCheckbox 四处 `new Color(0xC0C4CC)` → `theme().getTextDisabled()`；:227 的局部 `Color muted = new Color(0xC0C4CC);` → `Color muted = theme().getTextDisabled();`。
AstMenu:835 `if (!theme().isDark()) return new Color(0xC0C4CC);` → `if (!theme().isDark()) return theme().getTextDisabled();`（dark 分支保留）。

- [ ] **Step 2: AstCheckbox.selfCheck 加暗色禁用墨钉**

在 selfCheck 主题相关断言附近（save/restore 写法）：

```java
        // 禁用墨 token 化：dark 下不得残留 light 字面值 #C0C4CC（textDisabled dark=#8D9095）
        String savedCbTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            assert !theme().getTextDisabled().equals(new Color(0xC0C4CC))
                : "dark textDisabled 不应等于 light 字面值";
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCbTheme);
        }
```

（AstMenu:1107-1111 既有 disabledInk 双分支断言继续覆盖菜单侧。）

- [ ] **Step 3: GREEN + 编译 + 提交**

```bash
git add src/org/swelement/ui/AstCheckbox.java src/org/swelement/ui/AstMenu.java
git commit -m "refactor(checkbox,menu): 禁用墨迁 textDisabled token——dark 不再残留 light 字面值"
```

---

### Task 6: 规范文档修订（止住 token 逃逸源）

**Files:**
- Modify: `docs/superpowers/specs/component-design-guidelines.md`（:49-50 深色变体表、:66-78 静态常量段、:94 与 :194 时长矛盾）

- [ ] **Step 1: 三处修订**（执行时读上下文后精确改写，原则如下）

1. :49-50 深色变体表：`#1d6fb5`/`#2d6b18`/`#ECF5FF` 列改为指向 `Theme.getPrimaryTextDeep()/getPrimaryFillTint()`（注明「light 历史字面值已入 Theme 派生方法，组件禁止直写字面值」；SUCCESS 深变体暂无消费方，标注「如有需求按 getDangerText 范式加 token，勿直写」）。
2. :66-78 `ElementTheme.PRIMARY/SUCCESS/FONT` 静态常量段：改写为实例令牌 `theme().getPrimary()/getSuccess()/getFontBase()`，并显著注明「ElementTheme 静态色/字体常量已删除，文档旧稿会导致编译失败」。
3. :94「hover 200ms，active 120ms」与 :194「hover/press 100–150ms」统一为 token 口径：hover/active 走 `getAnimFast()=150`、标准过渡 `getAnimBase()=220`、展开类 `getAnimSlow()=300`，与 Theme.java:289-308 及库内动效表一致。

- [ ] **Step 2: 文档一致性门禁**

Run: `cmd //c build.bat`（尾部 DocSnippetCheck 会校验文档示例可编译性）
Expected: exit 0（若 DocSnippetCheck 因改写命中旧 API 断言，按新 token 口径同步示例）

- [ ] **Step 3: 提交**

```bash
git add docs/superpowers/specs/component-design-guidelines.md
git commit -m "docs(specs): 组件设计规范对齐令牌体系——静态常量段改实例令牌、深色变体表指向 map token、动效时长统一三档 token"
```

---

### Task 7: AstRichTooltip 自检固定 sleep 改轮询（门禁抖动根治）

**Files:**
- Modify: `src/org/swelement/ui/AstRichTooltip.java`（:299-304）

**背景：** 2026-09-28 门禁实测：show 后固定 `Thread.sleep(1000)` 在门禁持续负载下偶发超时（动画 500ms 延迟 + 300ms 余量被挤占），单独复跑即绿。

- [ ] **Step 1: 改轮询等待**

```java
        // 3) hover 延迟 500ms 后弹出：轮询等待（固定 sleep 在门禁负载下抖动，2026-09-28 实证），
        //    上限 4s 覆盖 500ms 延迟 + 300ms 动画 + 负载余量
        long deadline = System.currentTimeMillis() + 4000;
        while (System.currentTimeMillis() < deadline) {
            final boolean[] ready = {false};
            onEDT(new Runnable() { public void run() {
                ready[0] = mgr.shownInvoker() == btn[0] && panel.isShowing()
                        && sharedPopup.getContent().isVisible();
            }});
            if (ready[0]) break;
            try { Thread.sleep(50); } catch (InterruptedException ignore) {}
        }
        onEDT(new Runnable() { public void run() {
            // ……既有断言原样保留……
```

（`mgr/btn/panel/sharedPopup` 引用形态按现有代码的 holder 数组/有效 final 情况对齐。）

- [ ] **Step 2: GREEN ×2 连跑（稳健性证据）**

Run: java -ea AstRichTooltip 连续两次 → Expected: 均 OK

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/ui/AstRichTooltip.java
git commit -m "fix(rich-tooltip): 自检固定 sleep 改 4s 轮询——根治门禁负载下偶发超时"
```

---

### Task 8: 全量门禁 + CHANGELOG

- [ ] **Step 1:** `cmd //c build.bat && cmd //c run-checks.bat` → `ALL 145 CHECKS PASSED`
- [ ] **Step 2:** CHANGELOG `[未发布]` 记录（map token 三件套 + 六处组件迁移 + 文档对齐 + RichTooltip 轮询；强调 light 逐位不变）
- [ ] **Step 3:** 收尾报告（修复对照表 + 分支处置菜单）

## Self-Review 记录

- 覆盖核对：审核报告 §三 F1（map 层缺口→T1）、F2（按钮暗色禁用→T2）、F4（checkbox→T5）、F9（派生公式收敛→部分：淡染族入 token；按钮私有 darken 因子群不动，属体块感公式非本批）、F11（guidelines→T6）、F19（tooltip DARK 硬编码→**未含**，属 overlaySurface 反相派生设计题，入待办池）、时序抖动→T7。
- 逐位不变证明链：#ECF5FF/#C6E2FF/#1d6fb5/#C0C4CC/#F5F7FA/#E4E7ED 均验证过与 ElementLightTheme 常量或 token light 分支逐位相等（grep 证据在会话）。
- 类型一致性：三 token 签名在 T1 Produces 固定，T2-T5 消费同名。
