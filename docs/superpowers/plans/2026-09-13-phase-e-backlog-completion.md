# 框架优化 Phase E（收尾：go 直驱迁移 + Behavior + dark 主题 + 清账）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 清偿全部 backlog——状态过渡类 `anim.go` 直驱调用点迁移到中断续接、O6.2 HoverFadeBehavior 落地、ElementDarkTheme 交付、零星 nit 清账、spec/guidelines 文档收口。

**Architecture:** `AnimationManager` 增加中断续接透传 `goTo(name, target)`（内部 playTo）；90 处生产 `anim.go` 调用点按动画语义二分——状态过渡类（hover/focus/fill/thumb/arrow/fade/border/check/dot）迁 `goTo`，效果重放类（shake/pop/open/slide/in/load/error/switch/indX-Y-W-H/content）合法保留 `go` 并登记；新增 `HoverFadeBehavior` 封装"鼠标进入/离开 → hover 动画"样板并试点迁移 3 个组件；`ElementDarkTheme` 按 Element Plus dark 色板实现全部 token 并通过全状态对比度断言；文档层关闭"条件任务"。

**Tech Stack:** Java 8（`--release 8`）、零依赖、Swing；自检 = `java -ea` 断言；全量回归 `python tools/run-checks.py`。

**Spec:** `docs/superpowers/specs/2026-09-12-smoothness-optimization-design.md`（§4 O5 余项/O6.2/O8 余项、§5 动效规范"禁止闪回重播"、§7 组件盘点）

## Global Constraints

- Java 8 语法；零外部依赖；动画回调只在 EDT。
- 迁移判据（E-Task 2 核心，逐点执行）：
  - **规则 A（迁移 goTo）**：状态语义动画——名字 ∈ {hover, focus, fill, thumb, border, check, dot, arrow, fade}，无论 from 是 `anim.getProgress(N)` 还是字面 0：`anim.go(N, from, to)` → `anim.goTo(N, to)`。
  - **规则 B（保留 go）**：效果/一次性重放动画——名字 ∈ {shake, pop, open, slide, content, in, load, error, switch, indX, indY, indW, indH}；每处保留并在报告登记"保留清单（文件:行 + 理由）"。
  - 遇到名单之外的名字或语义含糊的调用点：停下报告，不得凭感觉迁移。
- 公开 API 只增不改；既有组件视觉（除状态过渡的中断续接这一目标行为外）不得变化；全部既有 selfCheck 断言保留。
- 编译：`"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -encoding UTF-8 -d out @out/sources.txt`；自检 `"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out <类>`；全量 `python tools/run-checks.py`；新增源文件后重新生成 sources.txt。
- 提交中文 Conventional Commits，每 Task 一提交；时序断言偶发失败重跑一次。

---

### Task 1: AnimationManager.goTo 透传（中断续接公开化）

**Files:**
- Modify: `src/org/swelement/core/AnimationManager.java`（stop(name) 方法附近追加）

**Interfaces:**
- Consumes: `Animator.playTo(float)`（Phase A）。
- Produces: `public void goTo(String name, float target)`——从当前进度续接到 target（未注册名称安全跳过，与 start/stop 一致）；javadoc 注明与 `go(name,from,to)` 的语义差异（续接 vs 重放）。

- [ ] **Step 1: selfCheck 追加断言（RED）**

`AnimationManager.selfCheck()` 追加：

```java
        // goTo：中断续接透传（未注册安全、已注册走 playTo 语义）
        mgr2.goTo("no-such", 1f); // 未注册不抛异常
        AnimationManager mgr3 = new AnimationManager(comp);
        mgr3.register("gt", 200, Easing::linear);
        mgr3.setProgress("gt", 0.5f);
        mgr3.goTo("gt", 1f);
        AnimationClock.getInstance().tickAll();
        float gp = mgr3.getProgress("gt");
        assert gp >= 0.5f && gp <= 0.6f : "goTo 应从当前进度续接, got " + gp;
        mgr3.stopAll();
```

- [ ] **Step 2: 确认 RED**（编译错误：goTo 不存在）

- [ ] **Step 3: 实现（GREEN）**

```java
    /**
     * 中断续接：从当前进度过渡到 target（{@link Animator#playTo} 语义）。
     * <p>与 {@link #go(String, float, float)}（从头重放）相对——状态类动画
     * （hover/focus 等）应使用本方法，满足动效规范"禁止闪回重播"。
     * 未注册名称安全跳过。
     *
     * @param name   动画名称
     * @param target 目标进度
     */
    public void goTo(String name, float target) {
        Animator anim = animations.get(name);
        if (anim != null) {
            anim.playTo(target);
        }
    }
```

- [ ] **Step 4: GREEN + 提交**

Run: 编译 → `java -ea -cp out org.swelement.core.AnimationManager` → OK。

```bash
git add src/org/swelement/core/AnimationManager.java
git commit -m "feat(core): AnimationManager 新增 goTo 中断续接透传（Task 1/6）"
```

---

### Task 2: 状态过渡类 go 调用点迁移（规则 A/B，约 90 处）

**Files:**
- Modify: 35 个 ui 文件中命中规则的调用点（逐点判定）

**Interfaces:**
- Consumes: `AnimationManager.goTo`（Task 1）。
- Produces: 状态过渡类动画全部中断续接；保留清单（效果重放类）登记于报告。

- [ ] **Step 1: 全量清点（不改动）**

Run: `grep -rn "anim\.go(" src/org/swelement/ui --include=*.java | grep -v selfCheck` 输出全部调用点，按规则 A/B 预分类成表（文件:行、动画名、判定、现调用形）。这份表进报告，作为迁移与审查的基准。

- [ ] **Step 2: 按规则迁移（每文件改完即编译一次）**

- 规则 A 点：`anim.go(N, <expr>, X)` → `anim.goTo(N, X)`（X 原样保留；若 X 非字面而依赖旧 from 的计算，保持语义等价改写并登记）。
- 规则 B 点：不动（报告登记）。
- 同文件内相邻的 `anim.setProgress(N, ...)` 配套逻辑不动。

- [ ] **Step 3: 全量验证**

Run: 编译 → 对**所有被改动文件**逐一 `java -ea` 跑 selfCheck（报告中列出清单与结果）→ `python tools/run-checks.py` → 75/75。

- [ ] **Step 4: 提交**

```bash
git add -A src/org/swelement/ui
git commit -m "refactor(ui): 状态过渡类动画迁移 goTo 中断续接，效果重放类保留 go（Task 2/6）"
```

---

### Task 3: HoverFadeBehavior（O6.2）

**Files:**
- Create: `src/org/swelement/framework/HoverFadeBehavior.java`
- Modify: `src/org/swelement/ui/AstCloseButton.java`、`src/org/swelement/ui/AstSlider.java`、`src/org/swelement/ui/AstCard.java`（试点迁移，3 个最简组件）

**Interfaces:**
- Consumes: `AnimationManager.start/stop`（已是 playTo 语义）。
- Produces: `HoverFadeBehavior.attach(JComponent owner, AnimationManager anim)`——安装 MouseListener（enter→`anim.start(HOVER)`（enabled 时）、exit→`anim.stop(HOVER)`），返回可拆卸句柄 `detach()`；组件侧删除等价样板。

- [ ] **Step 1: 实现 Behavior + selfCheck**

```java
package org.swelement.framework;

import org.swelement.core.AnimationManager;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * 悬停淡入淡出行为：封装"鼠标进入 → hover 动画启动、离开 → 停止"的样板
 * （WebLaF AnimationBehavior 模式，spec §3.3）。
 * <p>hover 动画名取 {@link AnimationManager#HOVER}；组件需先
 * {@code anim.register(AnimationManager.HOVER, ...)}。
 * 禁用态由组件既有的 enabled 处理负责，本类只响应进入/离开。
 */
public final class HoverFadeBehavior extends MouseAdapter {

    private final AnimationManager anim;
    private boolean attached;

    private HoverFadeBehavior(AnimationManager anim) { this.anim = anim; }

    /** 安装到组件并返回行为句柄（重复 attach 同一返回值幂等）。 */
    public static HoverFadeBehavior attach(java.awt.Component component, AnimationManager anim) {
        final HoverFadeBehavior b = new HoverFadeBehavior(anim);
        component.addMouseListener(b);
        b.attached = true;
        return b;
    }

    /** 拆卸（组件从层级移除等场景）。 */
    public void detach(java.awt.Component component) {
        if (attached) {
            component.removeMouseListener(this);
            attached = false;
        }
    }

    @Override
    public void mouseEntered(MouseEvent e) {
        if (attached) anim.start(AnimationManager.HOVER);
    }

    @Override
    public void mouseExited(MouseEvent e) {
        if (attached) anim.stop(AnimationManager.HOVER);
    }
}
```

selfCheck（Behavior 内 main）：注册 hover 的面板 attach 后 `mouseEntered` 事件（`dispatchEvent` 或直接调 `b.mouseEntered(null)`）→ progress 朝 1；`mouseExited` → 朝 0；detach 后事件不再驱动。

- [ ] **Step 2: 试点迁移 3 组件**

每个组件：删除等价 MouseListener 样板（进入/离开 → hover 动画的那个 listener；含 enabled 判断的语义迁到行为外保持不变——若组件 enter 有 `isEnabled()` 判断，用匿名覆盖或保留原 listener 不迁移该组件，报告中说明选择），替换为 `HoverFadeBehavior.attach(this, anim)`。组件 selfCheck 全绿。

- [ ] **Step 3: 回归 + 提交**

Run: 编译 → `java -ea` 跑 AstCloseButton/AstSlider/AstCard → OK；全量 75/75。

```bash
git add src/org/swelement/framework/HoverFadeBehavior.java src/org/swelement/ui/AstCloseButton.java src/org/swelement/ui/AstSlider.java src/org/swelement/ui/AstCard.java
git commit -m "feat(framework): HoverFadeBehavior 抽象并试点迁移三组件（Task 3/6）"
```

---

### Task 4: ElementDarkTheme（dark 主题交付）

**Files:**
- Create: `src/org/swelement/core/theme/ElementDarkTheme.java`
- Modify: `src/org/swelement/core/theme/ThemeManager.java`（ensureDefaultTheme 同时注册 dark，便于切换演示与 BenchRunner 场景 3 生效）

**Interfaces:**
- Consumes: Theme 接口全部 getter + hoverSurface/pressSurface default。
- Produces: `ElementDarkTheme`（name = "element-dark"）；ThemeManager.ensureDefaultTheme 注册双主题。

- [ ] **Step 1: 实现 ElementDarkTheme**

色板参照 Element Plus dark（bg #141414、面板 #1d1d1d、fill #303030 系列、文字 #E5EAF3/#CFD3DC/#A3A6AD/#8D9095、边框 #4C4D4F/#414243/#363637；primary 沿用 #409EFF 系或其 dark 变体 #409EFF 保持一致）。要求：

1. 实现 Theme 全部方法（结构照抄 ElementLightTheme）。
2. `hoverSurface/pressSurface` **不覆写**（默认公式在 dark 上：hover 向亮 20%、press 向暗 10%——与 Radiance dark 的 surfaceBright/Dim 叠加一致）；若 selfCheck 对比度断言失败再评估覆写，覆写必须同步更新 AstButton 护栏并报告。
3. selfCheck：全部 token 值断言（结构同 ElementLightTheme）+ **全状态对比度矩阵**——对每类文字 token × 每类填充/派生面（fillBlank/fillBase/hoverSurface(fillBlank)/pressSurface(fillBlank)/hoverSurface(primary) 等）跑 `assertContrast`，≥4.5:1；textDisabled 等弱文字允许按既有基类规则用低阈值断言或豁免（与 ElementLightTheme 同口径）。
4. 深底白字组件（实心按钮等）在 dark 下仍成立。

- [ ] **Step 2: ThemeManager 注册 + selfCheck**

`ensureDefaultTheme()` 改为注册 light + dark 两个（幂等不重复注册）；ThemeManager.selfCheck 的"双主题顺序/切换"断言按新现状适配（注意：现有断言假设 themes 里只有一个默认主题的用例需同步）。BenchRunner 场景 3（theme.switch）从此有数据。

- [ ] **Step 3: 验证 + 提交**

Run: 编译 → `java -ea` 跑 ElementDarkTheme、ThemeManager、ElementLightTheme、AstButton（护栏在双主题下都过： setCurrent 往返后护栏断言仍成立——AstButton.selfCheck 里加"切 dark 再切回"的护栏复验）→ 全量 75/76（新增 ElementDarkTheme 行）。

```bash
git add src/org/swelement/core/theme/ElementDarkTheme.java src/org/swelement/core/theme/ThemeManager.java src/org/swelement/ui/AstButton.java run-checks.bat
git commit -m "feat(theme): ElementDarkTheme dark 主题交付，双主题默认注册（Task 4/6）"
```

（run-checks.bat 加 `"%JRUN%" -ea -cp out org.swelement.core.theme.ElementDarkTheme || set /a FAILED+=1`。）

---

### Task 5: 零星 nit 清账 + 文档收口

**Files:**
- Modify: `docs/superpowers/specs/component-design-guidelines.md`、`docs/superpowers/specs/2026-09-12-smoothness-optimization-design.md`
- Modify（注释级）：`AnimationManager.java`（pressSurface 措辞相关的 Theme.java 注释统一）、`ThemeTransition.java` javadoc（onClose/EDT 补句）等 ledger 记录的注释项

**Interfaces:**
- Produces: backlog 全部关闭或显式裁定。

- [ ] **Step 1: 代码注释级清账（各 1-2 行，逐条对应历次 ledger deferred）**

1. Theme.pressSurface 注释"90% 压暗"统一为"factor 0.9（保留 90%，即压暗 10%）"。
2. ThemeTransition javadoc 补："排队项从未显示即被清理时其 onClose 不回调"；"有可见窗口时必须在 EDT 调用"。
3. AstMessage doHide 兜底分支补注释（依赖 purge 清理的既有形态）。

- [ ] **Step 2: 文档收口（spec 设计文档末尾追加"实施状态"章节）**

```markdown
## 8. 实施状态（2026-09-13 收官）

| 项 | 状态 |
|---|---|
| O1 动画引擎 / O2 弹层快照 / O3 主题淡化 / O5 派生公式 / O6 生命周期 / O7 基准 / O8.1-8.3 | ✅ Phase A-D 落地 |
| 状态过渡类 go 直驱迁移 / O6.2 Behavior / dark 主题 | ✅ Phase E 落地 |
| O4.2 HiDPI 两条坑（paintAtScale1x、非整数缩放整组件重绘） | ⏸ 关闭为条件任务：仅在实际出现"1px 线条发虚/动画残影"症状时启动（spec 原注） |
| i18n / RTL | ⏸ 关闭为条件任务：国际化需求出现时启动（spec 原注）；启动时按 WebLaF 注册式方案（§3.3） |
| O5 剩余组件（AstCloseButton 等） | ✅ 已裁定：常量 token 带对比度断言，保留不迁 |
| 91 处 go 直驱 | ✅ Phase E：状态类迁移 goTo，效果重放类保留并登记 |
```

guidelines 追加"HiDPI 注意事项"小节（两条坑的防护描述：动画期间非整数缩放用整组件重绘；1px 线条按物理像素画——症状出现时按此实施）。

- [ ] **Step 3: 全量回归 + 提交**

Run: 编译 → `python tools/run-checks.py` → 75/75（如新增自检行则 76/76）。

```bash
git add docs src/org/swelement/core/theme/Theme.java src/org/swelement/core/theme/ThemeTransition.java src/org/swelement/ui/AstMessage.java
git commit -m "docs: backlog 清账与 spec 实施状态收口（Task 5/6）"
```

---

### Task 6: 全量回归终验

- [ ] Step 1: 重新生成 sources.txt → 编译 → `python tools/run-checks.py` 全绿。
- [ ] Step 2: 报告（无提交，除非 bat 漂移）。

---

## Self-Review 记录

- **Spec 覆盖**：91 处 go 迁移（T2）、O6.2（T3）、dark 主题（T4，backlog 明示项）、nit 清账与条件任务显式关闭（T5）。i18n/RTL 与 HiDPI 以"条件任务关闭"方式完成而非硬造——spec 原文即如此约定，属合理完成。
- **占位符**：T2 迁移以规则 + 逐点判定表驱动（90 处逐一罗列代码不现实，规则与验证闭环是等价物）；其余代码完整。
- **风险预案**：T2 遇名单外名字/语义含糊 → 停下报告；T4 dark 对比度断言失败 → 允许调整 dark 色值（报告记录），覆写公式属最后手段且须同步护栏。
