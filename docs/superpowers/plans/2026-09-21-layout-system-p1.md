# 布局体系 P1 实施计划（Layout System P1）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 落地布局体系 P1 批次（spec T1-T7）：Space/SizeTier 枚举与 Theme.getControlHeight、五个布局原语（AstRow/AstColumn/AstSpace/AstPanel/AstSection）、AstGrid 结构栅格、AstForm 多列升级、Dialog/Drawer/Card 间距 token 化、确定性四律写入规范。

**Architecture:** 枚举层挂在 core/theme（Space 解析尺码层 token；SizeTier 桥接既有 0/1/2 int 常量）；布局原语全部手写 LayoutManager（不用 BoxLayout/FlowLayout，从根上规避对齐陷阱），继承既有 AstContainerComponent 基类获得主题监听；AstForm 字段区从"BoxLayout+strut"重构为内部 AstGrid，单列行为逐像素兼容。

**Tech Stack:** Java 8 Swing，零第三方依赖；测试 = 各组件 `selfCheck()` 断言（`java -ea -cp out <类名>` 运行），聚合入口 `run-checks.bat`（当前 139 条）。

**Spec:** `docs/superpowers/specs/2026-09-21-layout-system-design.md`（本计划实现其 §5/§6/§7.2/§7.4/§3 与 §10 的 P1 任务 T1-T7；执行者需同时读 spec 对应节）。

## Global Constraints

- JDK 8 语法（无 var/record/switch 表达式），零第三方依赖。
- 所有间距必须经 `Space` 枚举或 Theme token，禁止新魔法常量（guidelines 既有硬规则）；语义默认值：Row gap=SM(8)=inline、Column gap=MD(16)=element、Grid=(MD 列距, SM 行距)。
- 每个新组件：中文 javadoc（用法 + 设计要点，参照 AstContainer 风格）+ `selfCheck()` 几何断言（像素级，均分场景 ±1px）+ `main()` 入口 + run-checks.bat 条目。
- 绘制文字的组件必须在 selfCheck 中 `assertContrast(fg, bg, where)`（WCAG AA，AGENTS.md 最高优先级）。本计划只有 AstSection 绘制文字。
- 验证命令（Git Bash）：编译 `cmd //c build.bat`；单类自检 `java -ea -cp out org.swelement.ui.<类名>`；全量 `cmd //c build.bat && cmd //c run-checks.bat`。
- run-checks.bat 追加条目模式：在 `echo [139/...]` 块之后、`echo.` 汇总之前插入新条目，并用 sed 把所有 `/N]` 分母 +1：`sed -i 's|/139]|/140]|g' run-checks.bat`（按任务实际数字）。
- 本轮**不新建独立 demo 类**（spec §13 约定）；不触碰 mac 相关代码（退役属 P2/T10b）。
- 提交信息风格：`feat(layout): ...` / `refactor(layout): ...`，中文描述。
- TDD：本项目的"测试"即 selfCheck 断言。每个任务先写全 selfCheck 断言（RED：编译失败或断言失败），再实现使其通过（GREEN），然后全量 run-checks，最后提交。

---

### Task 1: Space / SizeTier 枚举 + Theme.getControlHeight，删除死代码 getSize(String)

**Files:**
- Create: `src/org/swelement/core/theme/Space.java`
- Create: `src/org/swelement/core/theme/SizeTier.java`
- Modify: `src/org/swelement/core/theme/Theme.java`（加 getControlHeight；删 `int getSize(String key)` 方法及 javadoc）
- Modify: `src/org/swelement/core/theme/ElementLightTheme.java`、`ElementDarkTheme.java`、`ElementMacTheme.java`、`ElementMacDarkTheme.java`（删 getSize 实现 + selfCheck 中 getSize 断言）
- Modify: `src/org/swelement/core/theme/ThemeManager.java`（删桩类 getSize 行；grep 检查 selfCheck）
- Modify: `src/org/swelement/core/ElementTheme.java`（删 probe 匿名类 getSize 行；grep 检查）
- Modify: `run-checks.bat`（+2 条，139→141）

**Interfaces:**
- Produces: `enum Space { XS,SM,MD,LG,XL,XXL; public int resolve(Theme t); }`；`enum SizeTier { LARGE,DEFAULT,SMALL; public static SizeTier of(int legacy); }`；`Theme.default int getControlHeight(SizeTier)` → {40,32,28}。后续所有任务消费这三个符号。

- [ ] **Step 1: 创建 Space.java（含自检）**

```java
package org.swelement.core.theme;

/**
 * 间距档位枚举 —— 布局 API 的唯一间距参数形态（确定性律 1：间距唯一定义）。
 * <p>六档与 Theme 尺码层一一对应：XS=4 SM=8 MD=16 LG=24 XL=32 XXL=48（间距不随主题变化）。
 * <p>语义层（inline/element/group/section）不进枚举：语义是各布局组件**默认值**的选择
 * （如 AstRow 默认 SM），由构造器表达；API 面只暴露 6 档尺码，参数空间最小化。
 */
public enum Space {
    /** 尺码层 xs：4px。 */
    XS { @Override public int resolve(Theme t) { return t.getSpaceXs(); } },
    /** 尺码层 sm：8px，语义 inline 档。 */
    SM { @Override public int resolve(Theme t) { return t.getSpaceSm(); } },
    /** 尺码层 md：16px，语义 element 档。 */
    MD { @Override public int resolve(Theme t) { return t.getSpaceMd(); } },
    /** 尺码层 lg：24px，语义 group 档。 */
    LG { @Override public int resolve(Theme t) { return t.getSpaceLg(); } },
    /** 尺码层 xl：32px。 */
    XL { @Override public int resolve(Theme t) { return t.getSpaceXl(); } },
    /** 尺码层 xxl：48px，语义 section 档。 */
    XXL { @Override public int resolve(Theme t) { return t.getSpaceXxl(); } };

    /** 解析为当前主题像素值（只委托尺码层 getter，不新增数值来源）。 */
    public abstract int resolve(Theme t);

    /** 自检：六档解析值与尺码层 getter 恒等，且等于 4/8/16/24/32/48（全主题一致）。 */
    public static void main(String[] args) {
        ThemeManager.ensureDefaultTheme();
        Theme t = ThemeManager.getCurrent();
        int[] expected = {4, 8, 16, 24, 32, 48};
        Space[] tiers = {XS, SM, MD, LG, XL, XXL};
        for (int i = 0; i < tiers.length; i++) {
            assert tiers[i].resolve(t) == expected[i]
                    : tiers[i] + " 应解析为 " + expected[i] + ", got " + tiers[i].resolve(t);
        }
        assert XS.resolve(t) == t.getSpaceXs() && SM.resolve(t) == t.getSpaceSm()
                && MD.resolve(t) == t.getSpaceMd() && LG.resolve(t) == t.getSpaceLg()
                && XL.resolve(t) == t.getSpaceXl() && XXL.resolve(t) == t.getSpaceXxl()
                : "resolve 必须与尺码层 getter 恒等";
        System.out.println("Space self-check OK");
    }
}
```

- [ ] **Step 2: 创建 SizeTier.java（含自检）**

```java
package org.swelement.core.theme;

/**
 * 控件尺寸档位枚举 —— 控件高度的唯一表达（确定性律 2：尺寸唯一定义）。
 * <p>序数 0/1/2 与全部既有组件的 SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2 int 常量对齐；
 * 高度取值经 {@link Theme#getControlHeight(SizeTier)}（40/32/28，全主题唯一）。
 */
public enum SizeTier {
    /** 大号（高度 40px）。 */
    LARGE,
    /** 默认（高度 32px）。 */
    DEFAULT,
    /** 小号（高度 28px）。 */
    SMALL;

    /** 旧 int 档位（0/1/2）桥接；非法值抛 IllegalArgumentException（与各组件 setSize(int) 行为一致）。 */
    public static SizeTier of(int legacy) {
        if (legacy < 0 || legacy > 2) throw new IllegalArgumentException("size tier: " + legacy);
        return values()[legacy];
    }

    /** 自检：序数桥接、非法值、三档高度。 */
    public static void main(String[] args) {
        assert of(0) == LARGE && of(1) == DEFAULT && of(2) == SMALL : "桥接 0/1/2";
        assert LARGE.ordinal() == 0 && DEFAULT.ordinal() == 1 && SMALL.ordinal() == 2
                : "序数必须与 SIZE_* int 常量对齐";
        boolean threw = false;
        try { of(3); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "非法档位必须抛 IAE";
        ThemeManager.ensureDefaultTheme();
        Theme t = ThemeManager.getCurrent();
        assert t.getControlHeight(LARGE) == 40 : "LARGE=40, got " + t.getControlHeight(LARGE);
        assert t.getControlHeight(DEFAULT) == 32 : "DEFAULT=32, got " + t.getControlHeight(DEFAULT);
        assert t.getControlHeight(SMALL) == 28 : "SMALL=28, got " + t.getControlHeight(SMALL);
        System.out.println("SizeTier self-check OK");
    }
}
```

- [ ] **Step 3: Theme.java 加 getControlHeight（此时编译报错 = RED：枚举 main 断言引用了尚不存在的方法）**

在 `Theme.java` 的 `getSpaceSection()` 方法之后、`getControlVPad()` 之前插入：

```java
    // ==================== 控件高度（确定性律 2） ====================

    /**
     * 控件高度唯一来源：三档 40/32/28，全主题唯一，无任何主题覆写。
     * <p>组件档位数组（SIZE_HEIGHT 等）应逐步迁移为读本方法（spec T11）；
     * Mac 主题已确认退役（spec §12），不存在过渡期双轨。
     *
     * @param tier 尺寸档位
     * @return 档位对应控件高度（px）
     */
    default int getControlHeight(SizeTier tier) {
        return tier == SizeTier.LARGE ? 40 : tier == SizeTier.DEFAULT ? 32 : 28;
    }
```

同时**删除** Theme 接口中的抽象方法及其 javadoc：

```java
    /**
     * 根据键名获取尺寸值，支持动态查询非预定义的设计 token。
     *
     * @param key 尺寸键名，如 "radiusSmall"、"radiusBase" 等
     * @return 对应的尺寸值，未命中时返回 -1
     */
    int getSize(String key);
```

- [ ] **Step 4: 清除全部 getSize(String) 实现与断言**

```bash
grep -rn "getSize(String" src
```

预期命中并逐处删除（删整方法/整行/整条断言，保留其余代码）：
- `ElementLightTheme.java:~202`（`public int getSize(String key)` 方法体）与 selfCheck 中 `getSize("radiusBase")`、`getSize("nonexistent")`、`getSize(null)` 三条断言
- `ElementDarkTheme.java:~219`、`ElementMacTheme.java:~214`、`ElementMacDarkTheme.java:~219`（同上模式：实现 + selfCheck 断言）
- `ThemeManager.java:~460`（桩类一行 `public int getSize(String key) { return -1; }`；另 grep `ThemeManager` 的 selfCheck 是否断言 getSize，有则删）
- `ElementTheme.java:~256`（probe 匿名类一行 `public int getSize(String k) { return -1; }`；同样 grep 该文件 selfCheck）

注意：`getSize()` 无参形式（Swing `Component.getSize()`）**不是**目标，grep 模式必须带 `(String`。

- [ ] **Step 5: 编译 + 单类自检（GREEN）**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.core.theme.Space
java -ea -cp out org.swelement.core.theme.SizeTier
java -ea -cp out org.swelement.core.theme.ElementLightTheme
java -ea -cp out org.swelement.core.theme.ElementDarkTheme
java -ea -cp out org.swelement.core.theme.ElementMacTheme
java -ea -cp out org.swelement.core.theme.ElementMacDarkTheme
java -ea -cp out org.swelement.core.theme.ThemeManager
java -ea -cp out org.swelement.core.ElementTheme
```

预期全部输出各自 self-check OK。

- [ ] **Step 6: run-checks.bat 追加 2 条（139→141）**

在 `echo [139/139] Checking ChartExportUtil...` 块之后、`echo.` 汇总之前插入：

```bat
echo [140/141] Checking Space...
"%JRUN%" -ea -cp out org.swelement.core.theme.Space || set /a FAILED+=1
set /a TOTAL+=1

echo [141/141] Checking SizeTier...
"%JRUN%" -ea -cp out org.swelement.core.theme.SizeTier || set /a FAILED+=1
set /a TOTAL+=1
```

然后统一改分母：

```bash
sed -i 's|/139]|/141]|g' run-checks.bat
```

- [ ] **Step 7: 全量验证**

```bash
cmd //c build.bat && cmd //c run-checks.bat
```

预期 `ALL 141 CHECKS PASSED`。

- [ ] **Step 8: Commit**

```bash
git add -A src run-checks.bat
git commit -m "feat(layout): Space/SizeTier 枚举与 Theme.getControlHeight，删除死代码 getSize(String)（布局 T1）"
```

---

### Task 2: AstSpace 占位组件

**Files:**
- Create: `src/org/swelement/ui/AstSpace.java`
- Modify: `run-checks.bat`（+1，141→142）

**Interfaces:**
- Consumes: Task 1 的 `Space.resolve(Theme)`。
- Produces: `AstSpace.h(Space)` / `AstSpace.v(Space)` / `AstSpace.hglue()` / `AstSpace.vglue()`（static 工厂，返回 AstSpace）。

- [ ] **Step 1: 创建 AstSpace.java（完整实现 + 自检一次到位；工厂产物断言即测试）**

```java
package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstAbstractComponent;

import java.awt.Dimension;

/**
 * 占位组件 —— token 化的 strut/glue 替代品（确定性律 1）。
 * <p>方向性语义与 Box.createHorizontalStrut / createVerticalStrut 一致：
 * 占位组件的零维保证它不参与交叉轴的 preferredSize 计算
 * （正方形占位会撑高所在 Row / 撑宽所在 Column，属设计错误，已排除——spec §6.3）。
 *
 * 用法：
 *   row.add(AstSpace.h(Space.MD));   // 水平 16px 占位
 *   col.add(AstSpace.vglue());       // 垂直弹性（把后续内容推到底）
 */
public final class AstSpace extends AstAbstractComponent {

    /** 私有构造：尺寸与弹性维度由工厂方法决定。 */
    private AstSpace(int w, int h, boolean glueX, boolean glueY) {
        setPreferredSize(new Dimension(w, h));
        setMinimumSize(new Dimension(0, 0));
        setMaximumSize(new Dimension(
                glueX ? Integer.MAX_VALUE : w,
                glueY ? Integer.MAX_VALUE : h));
    }

    /** 水平占位：宽=token 值，高 0（不撑高所在 Row）。 */
    public static AstSpace h(Space space) {
        ThemeManager.ensureDefaultTheme();
        return new AstSpace(space.resolve(ThemeManager.getCurrent()), 0, false, false);
    }

    /** 垂直占位：高=token 值，宽 0（不撑宽所在 Column）。 */
    public static AstSpace v(Space space) {
        ThemeManager.ensureDefaultTheme();
        return new AstSpace(0, space.resolve(ThemeManager.getCurrent()), false, false);
    }

    /** 水平弹性：宽随容器伸缩（0..MAX），高 0。 */
    public static AstSpace hglue() { return new AstSpace(0, 0, true, false); }

    /** 垂直弹性：高随容器伸缩（0..MAX），宽 0。 */
    public static AstSpace vglue() { return new AstSpace(0, 0, false, true); }

    @Override protected void selfCheck() { } // 断言集中在 main（工厂产物断言）

    /** 自检：四工厂的尺寸三件套（preferred/minimum/maximum）精确断言。 */
    public static void main(String[] args) {
        ThemeManager.ensureDefaultTheme();
        Theme t = ThemeManager.getCurrent();
        AstSpace h16 = AstSpace.h(Space.MD);
        assert h16.getPreferredSize().equals(new Dimension(16, 0))
                : "h(MD) preferred 应为 (16,0), got " + h16.getPreferredSize();
        assert h16.getMaximumSize().width == 16 : "h 占位不横向弹性";
        AstSpace v24 = AstSpace.v(Space.LG);
        assert v24.getPreferredSize().equals(new Dimension(0, 24))
                : "v(LG) preferred 应为 (0,24), got " + v24.getPreferredSize();
        AstSpace hg = AstSpace.hglue();
        assert hg.getPreferredSize().width == 0 && hg.getMaximumSize().width == Integer.MAX_VALUE
                && hg.getPreferredSize().height == 0
                : "hglue 应为 0 高、横向弹性";
        AstSpace vg = AstSpace.vglue();
        assert vg.getPreferredSize().height == 0 && vg.getMaximumSize().height == Integer.MAX_VALUE
                && vg.getPreferredSize().width == 0
                : "vglue 应为 0 宽、纵向弹性";
        System.out.println("AstSpace self-check OK");
    }
}
```

- [ ] **Step 2: 编译 + 单类自检**

```bash
cmd //c build.bat && java -ea -cp out org.swelement.ui.AstSpace
```

预期 `AstSpace self-check OK`。

- [ ] **Step 3: run-checks.bat 追加 1 条（141→142）**

插入（同 Task 1 Step 6 位置）：

```bat
echo [142/142] Checking AstSpace...
"%JRUN%" -ea -cp out org.swelement.ui.AstSpace || set /a FAILED+=1
set /a TOTAL+=1
```

```bash
sed -i 's|/141]|/142]|g' run-checks.bat
```

- [ ] **Step 4: 全量验证 + Commit**

```bash
cmd //c build.bat && cmd //c run-checks.bat
git add -A src run-checks.bat
git commit -m "feat(layout): AstSpace 方向性占位组件——token 化 strut/glue（布局 T2）"
```

---

### Task 3: AstRow 水平排列原语

**Files:**
- Create: `src/org/swelement/ui/AstRow.java`
- Modify: `run-checks.bat`（+1，142→143）

**Interfaces:**
- Consumes: Task 1 `Space`。
- Produces: `AstRow()` / `AstRow(Space)` / `AstRow(Space, VAlign)`；`add(Component)` / `add(Component, boolean FILL)`；`enum VAlign { TOP, CENTER, BOTTOM }`；`getPreferredSize/getMinimumSize` 契约（min==pref）。Task 6（AstSection）与 demo 页消费。

- [ ] **Step 1: 创建 AstRow.java —— 先写 selfCheck 全部断言 + API 空壳（RED）**

创建文件，包含完整 javadoc、字段、构造器、`RowLayout` **先留桩**（`preferredLayoutSize` 返回 `new Dimension(0,0)`、`layoutContainer` 空方法体），`selfCheck()` 写全（下方 Step 2 代码）。运行断言失败 = RED。

- [ ] **Step 2: selfCheck 断言（写入类内）**

```java
    @Override protected void selfCheck() {
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                // —— 默认构造：gap=SM(8)、垂直居中、preferred 契约 ——
                AstRow row = new AstRow();
                AstButton b = new AstButton("保存");
                JLabel l = new JLabel("说明文字"); l.setFont(theme().getFontBase());
                row.add(l); row.add(b);
                int expectW = l.getPreferredSize().width + b.getPreferredSize().width + theme().getSpaceSm();
                assert row.getPreferredSize().width == expectW
                        : "preferred 宽=Σ+gap, 期望 " + expectW + " got " + row.getPreferredSize().width;
                assert row.getMinimumSize().width == expectW : "minimum=preferred（永不压缩）";
                row.setSize(500, 80); row.doLayout();
                int g = b.getX() - (l.getX() + l.getWidth());
                assert g == theme().getSpaceSm() : "默认 gap 应为 sm=" + theme().getSpaceSm() + ", got " + g;
                int lc = l.getY() + l.getHeight() / 2, bc = b.getY() + b.getHeight() / 2;
                assert lc == bc : "垂直居中：中心线应共线, label=" + lc + " button=" + bc;
                // —— 无 FILL：多余空间留尾部不分配 ——
                assert l.getWidth() == l.getPreferredSize().width : "自然子项宽度不被拉伸";
                // —— FILL：吃满剩余；多个 FILL 均分 ——
                JTextField in = new JTextField(10); row.add(in, AstRow.FILL);
                row.doLayout();
                int tail = 500 - (in.getX() + in.getWidth());
                assert tail == 0 : "FILL 应吃满剩余, 尾部剩 " + tail;
                JTextField in2 = new JTextField(10); row.add(in2, AstRow.FILL);
                row.doLayout();
                assert Math.abs(in.getWidth() - in2.getWidth()) <= 1
                        : "两个 FILL 应均分剩余: " + in.getWidth() + " vs " + in2.getWidth();
                // —— 自定义 gap / VAlign ——
                AstRow r24 = new AstRow(Space.LG);
                JLabel a1 = new JLabel("A"), a2 = new JLabel("B");
                r24.add(a1); r24.add(a2); r24.setSize(300, 60); r24.doLayout();
                assert a2.getX() - (a1.getX() + a1.getWidth()) == theme().getSpaceLg() : "LG gap=24";
                AstRow rTop = new AstRow(Space.SM, VAlign.TOP);
                rTop.add(a1); rTop.add(a2); rTop.setSize(300, 60); rTop.doLayout();
                assert a1.getY() == 0 : "TOP 对齐应贴顶";
                // —— 超高子项不压缩：宽度保持 preferred ——
                AstRow tiny = new AstRow();
                tiny.add(a1); tiny.setSize(10, 20); tiny.doLayout();
                assert a1.getWidth() == a1.getPreferredSize().width : "容器小于 preferred 时子项宽度不压缩";
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstRow self-check OK");
    }
```

- [ ] **Step 3: 运行确认 RED**

```bash
cmd //c build.bat && java -ea -cp out org.swelement.ui.AstRow
```

预期 AssertionError（桩布局下 gap/中心线断言失败）。

- [ ] **Step 4: 实现 RowLayout（GREEN）**

```java
package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 水平排列原语 —— 组件水平排布的规范容器（确定性律 3/4）。
 *
 * 用法：
 *   AstRow row = new AstRow();            // gap=SM(8)=语义 inline，垂直居中
 *   row.add(label); row.add(input);
 *   row.add(input, AstRow.FILL);          // 显式声明才吃剩余空间（多个 FILL 均分）
 *
 * 设计要点：
 *  - 手写 LayoutManager，不用 BoxLayout/FlowLayout：子项无需 setAlignmentX/setMaximumSize
 *    防御（BoxLayout 两大陷阱由组件内部消化——spec §6.1）
 *  - preferred = Σ子项宽 + gap×(n-1)，高 = 最高子项；minimum = preferred（永不压缩）
 *  - 无 FILL 时多余空间留尾部不分配；子项高度始终取各自 preferred（不纵向拉伸）
 */
public class AstRow extends AstContainerComponent {
    /** 垂直对齐方式。 */
    public enum VAlign { TOP, CENTER, BOTTOM }
    /** add(c, FILL)：子项声明吃剩余空间。 */
    public static final boolean FILL = true;

    /** 间距档位（默认 SM=8，即语义 inline 档）。 */
    private final Space gap;
    /** 垂直对齐（默认 CENTER：同档控件中心线共线，确定性律 2）。 */
    private final VAlign align;
    /** 显式声明 FILL 的子项。 */
    private final List<Component> fills = new ArrayList<Component>();

    /** 默认构造：gap=SM，垂直居中。 */
    public AstRow() { this(Space.SM, VAlign.CENTER); }

    /** 指定间距档位，垂直居中。 */
    public AstRow(Space gap) { this(gap, VAlign.CENTER); }

    /** 指定间距档位与垂直对齐。 */
    public AstRow(Space gap, VAlign align) {
        this.gap = gap;
        this.align = align;
        setLayout(new RowLayout());
    }

    /** 自然尺寸加入（清除该子项的 FILL 标记）。 */
    @Override public Component add(Component c) { fills.remove(c); return super.add(c); }

    /** 加入并声明是否 FILL。 */
    public Component add(Component c, boolean fill) {
        Component r = super.add(c);
        if (fill) { if (!fills.contains(c)) fills.add(c); } else { fills.remove(c); }
        return r;
    }

    @Override public void remove(Component c) { fills.remove(c); super.remove(c); }

    @Override public void removeAll() { fills.clear(); super.removeAll(); }

    @Override public Dimension getMinimumSize() { return getPreferredSize(); }

    private final class RowLayout implements LayoutManager {
        public void addLayoutComponent(String name, Component comp) { }
        public void removeLayoutComponent(Component comp) { }

        public Dimension preferredLayoutSize(Container parent) {
            int g = gap.resolve(theme());
            int w = 0, h = 0, n = 0;
            for (Component c : parent.getComponents()) {
                if (!c.isVisible()) continue;
                Dimension p = c.getPreferredSize();
                w += p.width;
                h = Math.max(h, p.height);
                n++;
            }
            if (n > 1) w += g * (n - 1);
            return new Dimension(w, h);
        }

        public Dimension minimumLayoutSize(Container parent) { return preferredLayoutSize(parent); }

        public void layoutContainer(Container parent) {
            Component[] cs = parent.getComponents();
            int g = gap.resolve(theme());
            int prefW = 0, visible = 0, visibleFills = 0;
            for (Component c : cs) {
                if (!c.isVisible()) continue;
                prefW += c.getPreferredSize().width;
                visible++;
                if (fills.contains(c)) visibleFills++;
            }
            if (visible > 1) prefW += g * (visible - 1);
            int fillW = 0;
            if (visibleFills > 0 && parent.getWidth() > prefW) {
                fillW = (parent.getWidth() - prefW) / visibleFills;
            }
            int x = 0;
            for (Component c : cs) {
                if (!c.isVisible()) continue;
                Dimension p = c.getPreferredSize();
                int cw = p.width + (fills.contains(c) ? fillW : 0);
                c.setBounds(x, alignY(parent.getHeight(), p.height), cw, p.height);
                x += cw + g;
            }
        }
    }

    /** 垂直对齐取 y；子项高度恒为 preferred（不拉伸），容器过小时贴 0 不裁顶。 */
    private int alignY(int rowH, int childH) {
        switch (align) {
            case TOP: return 0;
            case BOTTOM: return Math.max(0, rowH - childH);
            default: return Math.max(0, (rowH - childH) / 2);
        }
    }

    // selfCheck() 见 Step 2；main 见下
    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstRow().selfCheck(); }
}
```

- [ ] **Step 5: 运行确认 GREEN**

```bash
cmd //c build.bat && java -ea -cp out org.swelement.ui.AstRow
```

- [ ] **Step 6: run-checks.bat 追加 1 条（142→143）+ 全量 + Commit**

```bat
echo [143/143] Checking AstRow...
"%JRUN%" -ea -cp out org.swelement.ui.AstRow || set /a FAILED+=1
set /a TOTAL+=1
```

```bash
sed -i 's|/142]|/143]|g' run-checks.bat
cmd //c build.bat && cmd //c run-checks.bat
git add -A src run-checks.bat
git commit -m "feat(layout): AstRow 水平排列原语——FILL 权重/垂直居中/无压缩契约（布局 T2）"
```

---

### Task 4: AstColumn 垂直排列原语

**Files:**
- Create: `src/org/swelement/ui/AstColumn.java`
- Modify: `run-checks.bat`（+1，143→144）

**Interfaces:**
- Consumes: Task 1 `Space`。
- Produces: `AstColumn()` / `AstColumn(Space)`；`add(Component)` / `add(Component, boolean FILL_WIDTH)`；`public static final boolean FILL_WIDTH = true`；min==pref 契约。Task 6（AstSection 内部消费）。

- [ ] **Step 1: 创建 AstColumn.java（selfCheck 先行的完整文件；先留桩布局跑 RED 再实现，同 Task 3 模式）**

实现（与 AstRow 对称，差异点：默认 gap=MD(16)=语义 element；子项水平靠左、宽度=各自 preferred 不被拉伸；FILL_WIDTH 子项宽度吃满列宽）：

```java
package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 垂直排列原语 —— 组件纵向堆叠的规范容器（确定性律 3/4）。
 *
 * 用法：
 *   AstColumn col = new AstColumn();      // gap=MD(16)=语义 element
 *   col.add(title); col.add(row);
 *   col.add(table, AstColumn.FILL_WIDTH); // 宽度吃满列宽
 *
 * 设计要点：
 *  - 子项水平一律靠左、宽度=各自 preferred（杜绝 BoxLayout X-stretching 陷阱，
 *    用户不再需要 setAlignmentX/setMaximumSize 防御——spec §6.2）
 *  - preferred 宽 = 最宽子项 preferred 宽；minimum = preferred（永不压缩）
 *  - 父容器强拉 Column 宽时子项仍靠左不变形；仅 FILL_WIDTH 子项宽度跟随列宽
 */
public class AstColumn extends AstContainerComponent {
    /** add(c, FILL_WIDTH)：子项宽度吃满列宽。 */
    public static final boolean FILL_WIDTH = true;

    /** 间距档位（默认 MD=16，即语义 element 档）。 */
    private final Space gap;
    /** 显式声明 FILL_WIDTH 的子项。 */
    private final List<Component> fills = new ArrayList<Component>();

    /** 默认构造：gap=MD(16)。 */
    public AstColumn() { this(Space.MD); }

    /** 指定间距档位。 */
    public AstColumn(Space gap) {
        this.gap = gap;
        setLayout(new ColumnLayout());
    }

    /** 自然宽度加入（清除 FILL_WIDTH 标记）。 */
    @Override public Component add(Component c) { fills.remove(c); return super.add(c); }

    /** 加入并声明是否 FILL_WIDTH。 */
    public Component add(Component c, boolean fillWidth) {
        Component r = super.add(c);
        if (fillWidth) { if (!fills.contains(c)) fills.add(c); } else { fills.remove(c); }
        return r;
    }

    @Override public void remove(Component c) { fills.remove(c); super.remove(c); }

    @Override public void removeAll() { fills.clear(); super.removeAll(); }

    @Override public Dimension getMinimumSize() { return getPreferredSize(); }

    private final class ColumnLayout implements LayoutManager {
        public void addLayoutComponent(String name, Component comp) { }
        public void removeLayoutComponent(Component comp) { }

        public Dimension preferredLayoutSize(Container parent) {
            int g = gap.resolve(theme());
            int w = 0, h = 0, n = 0;
            for (Component c : parent.getComponents()) {
                if (!c.isVisible()) continue;
                Dimension p = c.getPreferredSize();
                w = Math.max(w, p.width);
                h += p.height;
                n++;
            }
            if (n > 1) h += g * (n - 1);
            return new Dimension(w, h);
        }

        public Dimension minimumLayoutSize(Container parent) { return preferredLayoutSize(parent); }

        public void layoutContainer(Container parent) {
            int g = gap.resolve(theme());
            int y = 0;
            for (Component c : parent.getComponents()) {
                if (!c.isVisible()) continue;
                Dimension p = c.getPreferredSize();
                int cw = fills.contains(c) ? parent.getWidth() : p.width;
                c.setBounds(0, y, cw, p.height);
                y += p.height + g;
            }
        }
    }

    @Override protected void selfCheck() {
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstColumn col = new AstColumn();
                JLabel a = new JLabel("标题甲"); a.setFont(theme().getFontBase());
                JLabel b = new JLabel("内容乙更长一些"); b.setFont(theme().getFontBase());
                col.add(a); col.add(b);
                // gap 默认 MD(16)；preferred 宽=最宽子项
                col.setSize(col.getPreferredSize().width, 200); col.doLayout();
                int g = b.getY() - (a.getY() + a.getHeight());
                assert g == theme().getSpaceMd() : "默认 gap 应为 md=" + theme().getSpaceMd() + ", got " + g;
                assert col.getPreferredSize().width == b.getPreferredSize().width
                        : "preferred 宽=最宽子项, got " + col.getPreferredSize().width;
                assert col.getMinimumSize().width == col.getPreferredSize().width : "minimum=preferred";
                // 拉宽列：子项仍靠左、宽度不变形
                col.setSize(500, 200); col.doLayout();
                assert a.getX() == 0 && b.getX() == 0 : "子项水平靠左";
                assert a.getWidth() == a.getPreferredSize().width : "自然子项宽度不被拉伸";
                // FILL_WIDTH：宽度吃满列宽
                JTextField wide = new JTextField(10);
                col.add(wide, AstColumn.FILL_WIDTH);
                col.doLayout();
                assert wide.getWidth() == 500 : "FILL_WIDTH 应吃满列宽, got " + wide.getWidth();
                // 自定义 gap
                AstColumn c8 = new AstColumn(Space.SM);
                JLabel x1 = new JLabel("A"), x2 = new JLabel("B");
                c8.add(x1); c8.add(x2); c8.setSize(100, 200); c8.doLayout();
                assert x2.getY() - (x1.getY() + x1.getHeight()) == theme().getSpaceSm() : "SM gap=8";
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstColumn self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstColumn().selfCheck(); }
}
```

- [ ] **Step 2: 验证（本任务文件一次写全：实现 + selfCheck；跑通即 GREEN）**

```bash
cmd //c build.bat && java -ea -cp out org.swelement.ui.AstColumn
```

预期 `AstColumn self-check OK`。若失败，按断言信息修 ColumnLayout 后重跑。

- [ ] **Step 3: run-checks.bat 追加 1 条（143→144）+ 全量 + Commit**

```bat
echo [144/144] Checking AstColumn...
"%JRUN%" -ea -cp out org.swelement.ui.AstColumn || set /a FAILED+=1
set /a TOTAL+=1
```

```bash
sed -i 's|/143]|/144]|g' run-checks.bat
cmd //c build.bat && cmd //c run-checks.bat
git add -A src run-checks.bat
git commit -m "feat(layout): AstColumn 垂直排列原语——靠左不拉伸/FILL_WIDTH（布局 T2）"
```

---

### Task 5: AstPanel 主题安全面板（裸 Swing 组件适配桥）

**Files:**
- Create: `src/org/swelement/ui/AstPanel.java`
- Modify: `run-checks.bat`（+1，144→145）

**Interfaces:**
- Consumes: Task 1 `Space`；基类 `paintContainer()`（`AstContainerComponent.java:95-107`）。
- Produces: `AstPanel()`（透明，FlowLayout）/ `AstPanel(LayoutManager)` / `AstPanel(boolean bordered)` / `setPadding(Space)`。

- [ ] **Step 1: 创建 AstPanel.java（完整实现 + selfCheck；像素探针断言即测试）**

```java
package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * 主题安全的通用面板 —— 裸 Swing 组件接入 Ast* 体系的适配桥（spec §6.5）。
 * <p>裸 JPanel 不透明、用 L&amp;F 默认背景，暗色主题下是亮色补丁；Ast* 全家在基类
 * setOpaque(false) 并注册 ThemeManager 监听。本组件把第三方/JDK 组件包一层即获得正确主题行为。
 *
 * 用法：
 *   AstPanel p = new AstPanel();          // 透明分组（默认）：不绘制背景
 *   AstPanel card = new AstPanel(true);   // 面板模式：fillBlank 底+borderBase 边+主题圆角
 *   p.setPadding(Space.MD);               // 四边 16px 内边距（token 化 EmptyBorder）
 */
public class AstPanel extends AstContainerComponent {
    /** 是否绘制面板外观（透明模式零绘制）。 */
    private final boolean bordered;

    /** 透明分组模式（默认，FlowLayout 与 JPanel 认知一致）："主题安全的 JPanel"。 */
    public AstPanel() { this(new FlowLayout(), false); }

    /** 透明分组模式，指定布局管理器。 */
    public AstPanel(LayoutManager lm) { this(lm, false); }

    /** 面板模式：绘制基类 paintContainer（fillBlank 底 + borderBase 边 + 主题圆角）。 */
    public AstPanel(boolean bordered) { this(new FlowLayout(), bordered); }

    private AstPanel(LayoutManager lm, boolean bordered) {
        setLayout(lm);
        this.bordered = bordered;
        setOpaque(false);
    }

    /** 四边统一内边距（token 化 EmptyBorder，替代手写像素）。 */
    public void setPadding(Space space) {
        int p = space.resolve(theme());
        setBorder(BorderFactory.createEmptyBorder(p, p, p, p));
    }

    @Override protected void paintComponent(Graphics g) {
        if (!bordered) return; // 透明模式零绘制：背景由父级决定
        super.paintComponent(g);
        Graphics2D g2 = createGraphics(g);
        paintContainer(g2);    // 基类能力：fillBlank 底 + borderBase 边 + 主题圆角
        g2.dispose();
    }

    @Override protected void selfCheck() {
        // 透明模式：中心像素必须完全透明（不绘制任何背景）
        AstPanel t = new AstPanel(new BorderLayout());
        t.setSize(300, 200);
        BufferedImage img = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { t.paint(gg); } finally { gg.dispose(); }
        int center = img.getRGB(150, 100);
        assert (center >>> 24) == 0
                : "透明模式中心像素应全透明, got " + Integer.toHexString(center);
        // setPadding：Insets 四边=token
        t.setPadding(Space.MD);
        assert t.getInsets().top == 16 && t.getInsets().left == 16
                && t.getInsets().bottom == 16 && t.getInsets().right == 16
                : "setPadding(MD) 四边应为 16, got " + t.getInsets();
        // 面板模式：中心像素=fillBlank（基类 paintContainer 填充）
        AstPanel b = new AstPanel(true);
        b.setSize(300, 200);
        BufferedImage img2 = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg2 = img2.createGraphics();
        try { b.paint(gg2); } finally { gg2.dispose(); }
        int c2 = img2.getRGB(150, 100);
        assert c2 == theme().getFillBlank().getRGB()
                : "面板模式中心像素应为 fillBlank, got " + Integer.toHexString(c2)
                  + " 期望 " + Integer.toHexString(theme().getFillBlank().getRGB());
        System.out.println("AstPanel self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstPanel(false).selfCheck(); }
}
```

- [ ] **Step 2: 编译 + 单类自检**

```bash
cmd //c build.bat && java -ea -cp out org.swelement.ui.AstPanel
```

预期 `AstPanel self-check OK`。

- [ ] **Step 3: run-checks.bat 追加 1 条（144→145）+ 全量 + Commit**

```bat
echo [145/145] Checking AstPanel...
"%JRUN%" -ea -cp out org.swelement.ui.AstPanel || set /a FAILED+=1
set /a TOTAL+=1
```

```bash
sed -i 's|/144]|/145]|g' run-checks.bat
cmd //c build.bat && cmd //c run-checks.bat
git add -A src run-checks.bat
git commit -m "feat(layout): AstPanel 主题安全面板——透明/面板双模式适配桥（布局 T2b）"
```

---

### Task 6: AstSection 区块骨架

**Files:**
- Create: `src/org/swelement/ui/AstSection.java`
- Modify: `run-checks.bat`（+1，145→146）

**Interfaces:**
- Consumes: Task 4 `AstColumn(Space)`、Task 1 `Space`。
- Produces: `AstSection(String)` / `AstSection(String, String)`；`add(Component)`（内容块纵向堆叠，块间 MD）；排版契约：标题-说明 XS(4)、说明-内容 SM(8)。

- [ ] **Step 1: 创建 AstSection.java（完整实现 + selfCheck 几何断言）**

```java
package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;

/**
 * 区块骨架 —— "标题 + 说明 + 内容"的页面分区容器（spec §6.4）。
 * <p>10 个 demo 各自复制私有 section() 帮助方法即此组件的需求实证。
 *
 * 用法：
 *   AstSection sec = new AstSection("基础用法", "展示常规用法");
 *   sec.add(form);
 *
 * 设计要点：
 *  - 排版：标题(base 加粗) - 说明 XS(4) - 内容 SM(8)；内容块之间 MD(16)
 *  - 区块底部大间距（section 档）由外部 AstColumn gap 或页面承担，
 *    Section 自身不带底部间距，避免双层间距叠加
 */
public class AstSection extends AstContainerComponent {
    /** 区块标题。 */
    private final JLabel title;
    /** 区块说明（可为 null）。 */
    private final JLabel desc;
    /** 内容堆叠列（块间 MD）。 */
    private final AstColumn content;

    /** 仅标题的区块。 */
    public AstSection(String title) { this(title, null); }

    /** 标题 + 说明的区块（说明为空串/null 时不显示说明行）。 */
    public AstSection(String title, String description) {
        setLayout(new BorderLayout(0, theme().getSpaceSm())); // 头部-内容 sm(8)
        this.title = new JLabel(title == null ? "" : title);
        this.title.setFont(theme().getFontBase().deriveFont(Font.BOLD));
        this.title.setForeground(theme().getTextPrimary());
        assertContrast(theme().getTextPrimary(), Color.WHITE, "AstSection title");
        AstColumn head = new AstColumn(Space.XS); // 标题-说明 xs(4)
        head.add(this.title);
        if (description != null && !description.isEmpty()) {
            this.desc = new JLabel(description);
            this.desc.setFont(theme().getFontBase());
            this.desc.setForeground(theme().getTextRegular());
            assertContrast(theme().getTextRegular(), Color.WHITE, "AstSection desc");
            head.add(this.desc);
        } else {
            this.desc = null;
        }
        add(head, BorderLayout.NORTH);
        content = new AstColumn(Space.MD); // 内容块间 element(16)
        add(content, BorderLayout.CENTER);
    }

    /** 追加内容块（纵向堆叠，块间 MD）。 */
    @Override public Component add(Component c) { return content.add(c); }

    @Override public void remove(Component c) { content.remove(c); }

    @Override public void removeAll() { content.removeAll(); }

    /** 获取内容堆叠容器（高级用法：直接操作内部列）。 */
    public AstColumn getContentColumn() { return content; }

    @Override protected void selfCheck() {
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstSection sec = new AstSection("基础用法", "展示常规用法");
                JLabel blockA = new JLabel("块甲"); blockA.setFont(theme().getFontBase());
                JLabel blockB = new JLabel("块乙"); blockB.setFont(theme().getFontBase());
                sec.add(blockA); sec.add(blockB);
                sec.setSize(400, sec.getPreferredSize().height); sec.doLayout();
                // 标题-说明 xs(4)
                int gapTD = sec.desc.getY() - (sec.title.getY() + sec.title.getHeight());
                assert gapTD == theme().getSpaceXs()
                        : "标题-说明间距应为 xs=" + theme().getSpaceXs() + ", got " + gapTD;
                // 说明-内容 sm(8)——注意坐标系：内容块 y 相对内部 content 列，先换算到 Section 坐标
                int gapDC = (content.getY() + blockA.getY())
                        - (sec.desc.getY() + sec.desc.getHeight());
                assert gapDC == theme().getSpaceSm()
                        : "说明-内容间距应为 sm=" + theme().getSpaceSm() + ", got " + gapDC;
                // 内容块间 md(16)
                int gapBB = blockB.getY() - (blockA.getY() + blockA.getHeight());
                assert gapBB == theme().getSpaceMd()
                        : "内容块间距应为 md=" + theme().getSpaceMd() + ", got " + gapBB;
                // 无说明：标题-内容 sm(8)
                AstSection sec2 = new AstSection("仅标题");
                JLabel only = new JLabel("内容"); only.setFont(theme().getFontBase());
                sec2.add(only);
                sec2.setSize(400, sec2.getPreferredSize().height); sec2.doLayout();
                int gapTC = (sec2.content.getY() + only.getY())
                        - (sec2.title.getY() + sec2.title.getHeight());
                assert gapTC == theme().getSpaceSm()
                        : "无说明时标题-内容间距应为 sm, got " + gapTC;
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstSection self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstSection("自检").selfCheck(); }
}
```

- [ ] **Step 2: 编译 + 单类自检 + run-checks（145→146）+ 全量 + Commit**

```bash
cmd //c build.bat && java -ea -cp out org.swelement.ui.AstSection
```

```bat
echo [146/146] Checking AstSection...
"%JRUN%" -ea -cp out org.swelement.ui.AstSection || set /a FAILED+=1
set /a TOTAL+=1
```

```bash
sed -i 's|/145]|/146]|g' run-checks.bat
cmd //c build.bat && cmd //c run-checks.bat
git add -A src run-checks.bat
git commit -m "feat(layout): AstSection 区块骨架——demo section() 的库化（布局 T3）"
```

---

### Task 7: AstGrid 定宽列栅格

**Files:**
- Create: `src/org/swelement/ui/AstGrid.java`
- Modify: `run-checks.bat`（+1，146→147）

**Interfaces:**
- Consumes: Task 1 `Space`。
- Produces: `AstGrid(int columns)`（1..8，默认列距 MD、行距 SM）/ `AstGrid(int, Space hGap, Space vGap)`；`add(Component)`（默认 span 1）/ `add(Component, int span)`（覆盖 Container.add(Component,int) 的 index 语义，javadoc 明示）；列等宽（±1px）、子项水平拉伸填满格宽、行高=行内最大 preferred、min==pref。Task 8（AstForm）消费。

- [ ] **Step 1: 创建 AstGrid.java（selfCheck 先行：先写文件但 Grid2Layout 留桩，跑 RED）**

- [ ] **Step 2: 完整实现**

```java
package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 定宽列栅格 —— 表单/筛选区专用的结构栅格（spec §7.1）。
 *
 * 用法：
 *   AstGrid grid = new AstGrid(2);        // 2 列，列距 ELEMENT(16)，行距 INLINE(8)
 *   grid.add(fieldA); grid.add(fieldB);   // 行优先顺序填充
 *   grid.add(memo, 2);                    // 跨 2 列
 *
 * 设计要点：
 *  - 列等宽：布局时可用宽度均分给各列（±1px）；preferred 宽=各列自然需求之和
 *  - 栅格是"块级"语义：填满父容器宽度（与 AstRow 的"不拉伸"相反，javadoc 已明示）
 *  - 子项在格内水平拉伸填满格宽（表单控件期望等宽）；行高=行内最大 preferred，顶部对齐
 *  - minimum = preferred（确定性律 4：永不压缩）；span 超出剩余列自动换行起排
 *  - add(c, span) 覆盖 Container.add(Component,int) 的 index 语义：本组件无 index 用途
 */
public class AstGrid extends AstContainerComponent {
    /** 列数（1..8）。 */
    private final int columns;
    /** 列间距档位（默认 MD=16=语义 element）。 */
    private final Space hGap;
    /** 行间距档位（默认 SM=8=语义 inline）。 */
    private final Space vGap;
    /** 顺序条目（含 span）。 */
    private final List<Item> items = new ArrayList<Item>();

    private static final class Item {
        final Component c; final int span;
        Item(Component c, int span) { this.c = c; this.span = span; }
    }

    /** 默认行距 INLINE(8)、列距 ELEMENT(16)。 */
    public AstGrid(int columns) { this(columns, Space.MD, Space.SM); }

    /** 全参构造。columns 越界（<1 或 >8）抛 IAE。 */
    public AstGrid(int columns, Space hGap, Space vGap) {
        if (columns < 1 || columns > 8) throw new IllegalArgumentException("columns: " + columns);
        this.columns = columns;
        this.hGap = hGap;
        this.vGap = vGap;
        setLayout(new Grid2Layout());
    }

    /** 顺序填充，span=1。 */
    @Override public Component add(Component c) { return add(c, 1); }

    /** 顺序填充并跨列。span 越界（<1 或 >columns）抛 IAE。 */
    @Override public Component add(Component c, int span) {
        if (c == null) throw new IllegalArgumentException("child must not be null");
        if (span < 1 || span > columns) {
            throw new IllegalArgumentException("span " + span + " 超出列数 " + columns);
        }
        items.add(new Item(c, span));
        return super.add(c);
    }

    @Override public void remove(Component c) {
        for (int i = items.size() - 1; i >= 0; i--) if (items.get(i).c == c) items.remove(i);
        super.remove(c);
    }

    @Override public void removeAll() { items.clear(); super.removeAll(); }

    @Override public Dimension getMinimumSize() { return getPreferredSize(); }

    /** 行主序分箱：span 放不进当前行剩余列则换行。 */
    private List<List<Item>> rowsOf() {
        List<List<Item>> rows = new ArrayList<List<Item>>();
        List<Item> cur = new ArrayList<Item>();
        int used = 0;
        for (Item it : items) {
            if (!it.c.isVisible()) continue;
            if (used + it.span > columns) { rows.add(cur); cur = new ArrayList<Item>(); used = 0; }
            cur.add(it);
            used += it.span;
        }
        if (!cur.isEmpty()) rows.add(cur);
        return rows;
    }

    private final class Grid2Layout implements LayoutManager {
        public void addLayoutComponent(String name, Component comp) { }
        public void removeLayoutComponent(Component comp) { }

        public Dimension preferredLayoutSize(Container parent) {
            int hg = hGap.resolve(theme()), vg = vGap.resolve(theme());
            int[] colW = new int[columns];
            int h = 0, rows = 0;
            for (List<Item> row : rowsOf()) {
                int rowH = 0;
                int col = 0;
                for (Item it : row) {
                    Dimension p = it.c.getPreferredSize();
                    rowH = Math.max(rowH, p.height);
                    // 跨列项宽度均摊到覆盖列（近似：每列承担 width/span 再减跨列 gap）
                    int share = (p.width - (it.span - 1) * hg) / it.span;
                    for (int k = 0; k < it.span && col + k < columns; k++) {
                        colW[col + k] = Math.max(colW[col + k], share);
                    }
                    col += it.span;
                }
                h += rowH;
                rows++;
            }
            if (rows > 1) h += vg * (rows - 1);
            int w = 0;
            for (int cw : colW) w += cw;
            if (columns > 1) w += hg * (columns - 1);
            return new Dimension(w, h);
        }

        public Dimension minimumLayoutSize(Container parent) { return preferredLayoutSize(parent); }

        public void layoutContainer(Container parent) {
            int hg = hGap.resolve(theme()), vg = vGap.resolve(theme());
            int W = parent.getWidth();
            int colW = (W - hg * (columns - 1)) / columns;
            int rem = (W - hg * (columns - 1)) - colW * columns; // 余数补给首列
            int y = 0;
            for (List<Item> row : rowsOf()) {
                int rowH = 0, col = 0;
                for (Item it : row) rowH = Math.max(rowH, it.c.getPreferredSize().height);
                for (Item it : row) {
                    int extraFirst = (col == 0) ? rem : 0; // 仅当行从第 0 列起
                    int x = extraFirst;
                    for (int k = 0; k < col; k++) x += colW + hg;
                    int width = colW * it.span + hg * (it.span - 1) + (col == 0 ? rem : 0);
                    it.c.setBounds(x, y, width, it.c.getPreferredSize().height);
                    col += it.span;
                }
                y += rowH + vg;
            }
        }
    }

    @Override protected void selfCheck() {
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                // 两列均分 + 列距 + 行距
                AstGrid g2 = new AstGrid(2);
                JTextField f1 = new JTextField(10), f2 = new JTextField(10);
                JTextField f3 = new JTextField(10);
                g2.add(f1); g2.add(f2); g2.add(f3); // 3 项：第一行 2 个，第二行 1 个
                g2.setSize(400, 300); g2.doLayout();
                int expectCol = (400 - theme().getSpaceMd()) / 2;
                assert Math.abs(f1.getWidth() - expectCol) <= 1
                        : "格宽应=列宽 " + expectCol + "±1（水平拉伸填满格）, got " + f1.getWidth();
                int hGapPx = f2.getX() - (f1.getX() + f1.getWidth());
                assert Math.abs(hGapPx - theme().getSpaceMd()) <= 1
                        : "列距应为 md=" + theme().getSpaceMd() + ", got " + hGapPx;
                assert f1.getY() == f2.getY() : "行优先：前两项同行";
                int vGapPx = f3.getY() - (f1.getY() + f1.getHeight());
                assert vGapPx == theme().getSpaceSm()
                        : "行距应为 sm=" + theme().getSpaceSm() + ", got " + vGapPx;
                // 跨列
                AstGrid g3 = new AstGrid(2);
                JTextField full = new JTextField(10);
                g3.add(full, 2);
                g3.setSize(400, 100); g3.doLayout();
                assert Math.abs(full.getWidth() - 400) <= 1
                        : "span=2 应满宽, got " + full.getWidth();
                // 越界抛 IAE
                boolean threw = false;
                try { g3.add(new JTextField(), 3); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "span>columns 必须抛 IAE";
                threw = false;
                try { new AstGrid(0); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "columns=0 必须抛 IAE";
                // minimum=preferred
                AstGrid g4 = new AstGrid(2);
                g4.add(new JTextField(10)); g4.add(new JTextField(10));
                assert g4.getMinimumSize().width == g4.getPreferredSize().width : "minimum=preferred";
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstGrid self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstGrid(2).selfCheck(); }
}
```

- [ ] **Step 3: RED→GREEN 验证**

```bash
cmd //c build.bat && java -ea -cp out org.swelement.ui.AstGrid
```

- [ ] **Step 4: run-checks.bat 追加 1 条（146→147）+ 全量 + Commit**

```bat
echo [147/147] Checking AstGrid...
"%JRUN%" -ea -cp out org.swelement.ui.AstGrid || set /a FAILED+=1
set /a TOTAL+=1
```

```bash
sed -i 's|/146]|/147]|g' run-checks.bat
cmd //c build.bat && cmd //c run-checks.bat
git add -A src run-checks.bat
git commit -m "feat(layout): AstGrid 定宽列栅格——等宽/跨列/块级填满（布局 T4）"
```

---

### Task 8: AstForm 升级（多列 / 自适应标签宽 / 按钮区）

**Files:**
- Modify: `src/org/swelement/ui/AstForm.java`
- Modify: `run-checks.bat`（无新条目，AstForm 已有）

**Interfaces:**
- Consumes: Task 7 `AstGrid(int, Space, Space)`、Task 1 `Space`。
- Produces: `setColumns(int)`（1..4）/ `getColumns()` / `setLabelWidthAuto()` / `setActions(Component...)`。既有 API（addField/validateForm/setSize(int) 等）全部不变。

- [ ] **Step 1: 在既有 selfCheck 中先写新断言（RED）**

在 `selfCheck()` 的 EDT runnable 内、`jf.dispose();` 之前插入（此时代码不编译——新 API 不存在——即 RED）：

```java
            // --- 布局体系 T5：多列 / 自适应标签宽 / 按钮区 ---
            AstForm f2 = new AstForm();
            f2.setColumns(2);
            JTextField a1 = new JTextField("", 10), a2 = new JTextField("", 10);
            f2.addField("字段一", a1); f2.addField("字段二", a2);
            FormField fa = f2.fields.get(0), fb = f2.fields.get(1);
            JFrame jf2b = new JFrame();
            jf2b.getContentPane().setLayout(new BorderLayout());
            jf2b.getContentPane().add(f2, BorderLayout.CENTER);
            jf2b.setSize(416, 300);
            jf2b.validate();
            int expectedCol = (f2.getWidth() - theme().getSpaceMd()) / 2;
            assert fa.getY() == fb.getY() : "行优先：前两字段同行";
            assert Math.abs(fb.getX() - (fa.getX() + expectedCol + theme().getSpaceMd())) <= 1
                    : "列距应为 md=16, fa.x=" + fa.getX() + " fb.x=" + fb.getX();
            assert Math.abs(fa.getWidth() - expectedCol) <= 1
                    : "字段行应拉伸填满格宽 " + expectedCol + "±1, got " + fa.getWidth();
            jf2b.dispose();
            // 自适应标签宽：按最宽标签（含星号）测量
            AstForm f3 = new AstForm();
            f3.addField("姓名", new JTextField("", 10));
            f3.addField("电子邮箱地址", new JTextField("", 10), new RequiredRule());
            f3.setLabelWidthAuto();
            int expectW = Math.max(
                    f3.fields.get(0).lbl.getPreferredSize().width,
                    f3.fields.get(1).lbl.getPreferredSize().width
                            + f3.fields.get(1).star.getPreferredSize().width);
            assert f3.labelWidth == expectW
                    : "auto 标签宽应为 " + expectW + ", got " + f3.labelWidth;
            // 按钮区：左对齐、按钮间 INLINE(8)、与字段区上边距 GROUP(24)
            AstForm f4 = new AstForm();
            f4.addField("姓名", new JTextField("", 10));
            AstButton okB = new AstButton("保存"), cancelB = new AstButton("取消");
            f4.setActions(okB, cancelB);
            JFrame jf4 = new JFrame();
            jf4.setContentPane(f4);
            jf4.pack();
            int btnGap = cancelB.getX() - (okB.getX() + okB.getWidth());
            assert btnGap == theme().getSpaceSm() : "按钮间距应为 sm=8, got " + btnGap;
            assert okB.getX() == 0 : "按钮区应左对齐";
            assert f4.actionsPanel.getInsets().top == theme().getSpaceGroup()
                    : "按钮区与字段区间距(上边距)应为 lg=24";
            jf4.dispose();
```

- [ ] **Step 2: 改造 AstForm（GREEN）**

改动一：imports 增加 `import org.swelement.core.theme.Space;`

改动二：字段区（`private int labelWidth = 100;` 之后）增加：

```java
    /** 字段区栅格：columns 列，列距 ELEMENT(16)，行距 GROUP(24)——单列时与旧版逐像素一致。 */
    private AstGrid fieldsGrid;
    /** 列数（1..4）。 */
    private int columns = 1;
    /** 标签宽度自适应开关。 */
    private boolean labelWidthAuto = false;
    /** 按钮区面板（setActions 后非 null）。 */
    private JPanel actionsPanel;
```

改动三：构造器整体替换：

```java
    /** 创建表单：字段区为单列 AstGrid（行为与旧版 BoxLayout+strut 逐像素一致），背景透明。 */
    public AstForm() {
        setLayout(new BorderLayout());
        setOpaque(false);
        fieldsGrid = new AstGrid(1, Space.MD, Space.LG);
        add(fieldsGrid, BorderLayout.CENTER);
    }
```

改动四：`addField` 尾部（原 `add(field); ... add(Box.createVerticalStrut(theme().getSpaceGroup()));` 两段）替换为：

```java
        fields.add(field);
        fieldsGrid.add(field);
        if (labelWidthAuto) applyAutoLabelWidth();
```

（删除原 strut 行——栅格行距 LG(24) 取代之；`// 邻近法则...` 注释块一并迁移到构造器或删除。）

改动五：`setLabelWidth` 增加一行关闭自适应：

```java
    public void setLabelWidth(int w) {
        if (w < 0) throw new IllegalArgumentException("label width");
        this.labelWidthAuto = false;
        this.labelWidth = w;
    }
```

改动六：新增三个公开方法 + 私有测量（放在 `getSizeTier()` 之后）：

```java
    /**
     * 设置表单列数（1..4，默认 1）。字段按行优先顺序填充；
     * 列间距 ELEMENT(16)，行间距沿用单列行为的 GROUP(24)。
     *
     * @param columns 列数
     * @throws IllegalArgumentException columns 越界时
     */
    public void setColumns(int columns) {
        if (columns < 1 || columns > 4) throw new IllegalArgumentException("columns: " + columns);
        this.columns = columns;
        remove(fieldsGrid);
        fieldsGrid = new AstGrid(columns, Space.MD, Space.LG);
        for (FormField f : fields) fieldsGrid.add(f);
        add(fieldsGrid, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    /** 获取当前列数。 */
    public int getColumns() { return columns; }

    /**
     * 标签宽度自适应：按最宽标签（含必填星号）测量。显式 setLabelWidth 优先级更高。
     */
    public void setLabelWidthAuto() {
        this.labelWidthAuto = true;
        applyAutoLabelWidth();
    }

    /**
     * 表单按钮区：左对齐（页面表单习惯）、按钮间 INLINE(8)、与字段区间距 GROUP(24)。
     *
     * @param buttons 按钮组件（至少一个，不能含 null）
     * @throws IllegalArgumentException 参数为空或含 null
     */
    public void setActions(Component... buttons) {
        if (buttons == null || buttons.length == 0) {
            throw new IllegalArgumentException("buttons must not be empty");
        }
        if (actionsPanel != null) remove(actionsPanel);
        actionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, theme().getSpaceSm(), 0));
        actionsPanel.setOpaque(false);
        for (Component b : buttons) {
            if (b == null) throw new IllegalArgumentException("button must not be null");
            actionsPanel.add(b);
        }
        actionsPanel.setBorder(BorderFactory.createEmptyBorder(theme().getSpaceGroup(), 0, 0, 0));
        add(actionsPanel, BorderLayout.SOUTH);
        revalidate();
        repaint();
    }

    /** 测量所有标签（含星号）的最大自然宽度并应用。 */
    private void applyAutoLabelWidth() {
        int max = 0;
        for (FormField f : fields) {
            int w = f.lbl.getPreferredSize().width
                    + (f.star != null ? f.star.getPreferredSize().width : 0);
            max = Math.max(max, w);
        }
        if (max > 0) {
            labelWidth = max;
            for (FormField f : fields) f.updateLabelCellHeight();
        }
        revalidate();
        repaint();
    }
```

改动七：selfCheck 既有断言的四处适配（旧 → 新，逐字替换）：

1. strut 循环段：
```java
            for (int i = 1; i < form.getComponentCount(); i += 2) {
                int strutH = ((JComponent) form.getComponent(i)).getPreferredSize().height;
                assert strutH == theme().getSpaceLg()
                        : "字段间距(组间)应为 getSpaceLg()=" + theme().getSpaceLg() + ", got " + strutH;
            }
```
→
```java
            // 组间（字段-字段）= lg：栅格行距取代 strut，改几何断言（布局 T5）
            FormField fA = form.fields.get(0), fB2 = form.fields.get(1);
            int fieldGap = fB2.getY() - (fA.getY() + fA.getHeight());
            assert fieldGap == theme().getSpaceLg()
                    : "字段间距(组间)应为 getSpaceLg()=" + theme().getSpaceLg() + ", got " + fieldGap;
```

2. `BorderLayout fieldLayout = (BorderLayout) ((JComponent) form.getComponent(0)).getLayout();`
→ `BorderLayout fieldLayout = (BorderLayout) form.fields.get(0).getLayout();`

3. `FormField tierRow = (FormField) form.getComponent(0);`
→ `FormField tierRow = form.fields.get(0);`

4. `FormField topRow = (FormField) topForm.getComponent(0);`
→ `FormField topRow = topForm.fields.get(0);`

- [ ] **Step 3: 编译 + 单类自检（含 RED 断言转 GREEN）**

```bash
cmd //c build.bat && java -ea -cp out org.swelement.ui.AstForm
```

预期 `AstForm self-check OK`（既有全部断言 + 新增 T5 断言通过）。

- [ ] **Step 4: 全量验证（AstFormDemo 等既有 demo 依赖方不回归）+ Commit**

```bash
cmd //c build.bat && cmd //c run-checks.bat
git add -A src
git commit -m "feat(layout): AstForm 多列/自适应标签宽/按钮区——字段区迁移 AstGrid（布局 T5）"
```

---

### Task 9: AstDialog / AstDrawer / AstCard 间距 token 化

**Files:**
- Modify: `src/org/swelement/ui/AstDialog.java`（3 处）
- Modify: `src/org/swelement/ui/AstDrawer.java`（2 处）
- Modify: `src/org/swelement/ui/AstCard.java`（1 处）
- Modify: `docs/superpowers/specs/2026-09-21-layout-system-design.md`（§7.4 footer 行视觉影响更正）
- Modify: `run-checks.bat`（无新条目）

**Interfaces:**
- Consumes: Theme 既有 `getSpaceGroup/getSpaceMd/getSpaceLg/getSpaceElement`。
- Produces: 无新 API；纯来源收敛（Dialog/Drawer 数值不变，Card 12→16、Dialog footer 12/16→16/24 为微调）。

- [ ] **Step 1: AstDialog.java 三处替换**

1. 标题缩进（`g2.drawString(title, 24, baseY);`）：
```java
                    g2.drawString(title, theme().getSpaceGroup(), baseY);
```
2. body 内边距（`bodyWrap.setBorder(new EmptyBorder(24, 24, 24, 24));`）：
```java
                    int pad = theme().getSpaceGroup(); // 语义 group → lg=24，与 AstDrawer 同源
                    bodyWrap.setBorder(new EmptyBorder(pad, pad, pad, pad));
```
3. footer 布局（`footer.setLayout(new FlowLayout(FlowLayout.RIGHT, 12, 16));`）：
```java
                    // 语义：按钮间 inline→md(16)、垂直 base→lg(24)（token 化微调，spec §7.4 已更正）
                    footer.setLayout(new FlowLayout(FlowLayout.RIGHT, theme().getSpaceMd(), theme().getSpaceLg()));
```

- [ ] **Step 2: AstDrawer.java 两处替换**

1. `g2.drawString(t, 24, baseY);` → `g2.drawString(t, theme().getSpaceGroup(), baseY);`
2. `bodyWrap.setBorder(new EmptyBorder(24, 24, 24, 24));` →
```java
            int pad = theme().getSpaceGroup(); // 与 AstDialog body 同源
            bodyWrap.setBorder(new EmptyBorder(pad, pad, pad, pad));
```

- [ ] **Step 3: AstCard.java 一处替换 + javadoc 更新**

```java
    /** 默认内容间距（= getSpaceElement()，尺码层 md=16；间距不随主题变化，常量直取 16）。 */
    public static final int DEFAULT_CONTENT_GAP = 16;
```

selfCheck 中 `AstCard.DEFAULT_CONTENT_GAP` 引用自动跟随，无需改动。

- [ ] **Step 4: spec §7.4 行更正（诚实记录 footer 微调）**

| 位置 | 现值 | 改为 | 视觉变化 |
|---|---|---|---|
| AstDialog footer 布局 `:312` | (RIGHT,12,16) | (RIGHT, md, lg) | 按钮间 12→16、垂直 16→24（微调，入风险表） |

将 spec 表中该行的"无"改为"按钮间 12→16（微调）"，并在 §9.4 风险表补一行"Dialog footer 按钮间距 12→16"。

- [ ] **Step 5: grep 三个组件 selfCheck 是否断言旧值（12/16/24 字面量几何断言），有则同步更新**

```bash
grep -n "12\|== 24\|16" src/org/swelement/ui/AstDialog.java | grep assert
grep -n "== 12" src/org/swelement/ui/AstCard.java
```

- [ ] **Step 6: 编译 + 三组件自检 + 全量 + Commit**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstDialog
java -ea -cp out org.swelement.ui.AstDrawer
java -ea -cp out org.swelement.ui.AstCard
cmd //c run-checks.bat
git add -A src docs
git commit -m "refactor(layout): Dialog/Drawer/Card 间距接入语义 token——来源收敛（布局 T6）"
```

---

### Task 10: 确定性四律写入 component-design-guidelines.md

**Files:**
- Modify: `docs/superpowers/specs/component-design-guidelines.md`
- Modify: `progress.md`（P1 批次记录）

**Interfaces:**
- Consumes: spec §3 原文。
- Produces: 规范条款（后续组件评审依据）。

- [ ] **Step 1: 在 guidelines「间距与排版 token」章节之后追加小节**

```markdown
## 确定性四律（2026-09-21 增，布局体系）

> 完整设计见 `docs/superpowers/specs/2026-09-21-layout-system-design.md`。

1. **间距唯一定义**：布局类 API 的 gap/spacing 参数只接受 `Space` 枚举（XS..XXL → 4/8/16/24/32/48），不接受任意像素。任何两屏的间距语言必然一致。
2. **尺寸唯一定义**：`SizeTier` 枚举与 `Theme.getControlHeight(SizeTier)` 是控件高度唯一来源（40/32/28，全主题唯一）；同档同行控件中心线必然对齐。
3. **默认值即推荐值**：布局组件零参构造 = 规范正确布局（AstRow 默认 gap=INLINE 且垂直居中；AstColumn 默认 gap=ELEMENT 且水平靠左）。不写参数就是对的；写了参数也只有 6 档可选。
4. **preferredSize 契约**：布局原语（AstRow/AstColumn/AstGrid）永不压缩子组件低于其 preferredSize（minimum=preferred），拉伸只发生在显式 FILL/FILL_WIDTH 声明。布局原语内部处理 maximumSize/alignmentX，业务代码不得再手写 setAlignmentX/setMaximumSize 防御。

新组件硬规则补充：布局类新组件间距参数一律 `Space` 枚举；尺寸档位一律 `setSize(SizeTier)`（枚举版为推荐入口，旧 int 版兼容保留）。
```

- [ ] **Step 2: progress.md 追加 P1 记录（一行批次条目：日期 + 布局体系 P1 + 新组件清单 + run-checks 147）**

- [ ] **Step 3: 验证（文档任务无代码验证；跑一次全量确认库仍绿）+ Commit**

```bash
cmd //c build.bat && cmd //c run-checks.bat
git add docs progress.md
git commit -m "docs(layout): 确定性四律写入组件设计规范（布局 T7）"
```

---

## 任务依赖图

```
Task 1 (枚举/Theme)
  ├─ Task 2 (AstSpace)
  ├─ Task 3 (AstRow) ──┐
  └─ Task 4 (AstColumn)┤→ Task 6 (AstSection)
                        └→ Task 7 (AstGrid) → Task 8 (AstForm)
Task 5 (AstPanel) 独立（仅依赖 Task 1）
Task 9 (token 化) 独立（仅依赖既有 Theme）
Task 10 (规范文档) 收尾
顺序执行：1 → 2 → 3 → 4 → 5 → 6 → 7 → 8 → 9 → 10
```
