# P1-D②③ SPC 统计工具 + AstControlChart 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** `chart/SpcStatistics`（I-MR 统计量 + Nelson 1-4 判异 + Cp/Cpk 纯函数）与 `ui/AstControlChart`（单值控制图：三控制线、判异点标红、能力角标）。

**Architecture:** 纯函数统计类独立自检（数值精确断言）；组件 extends `AstChart`，三控制线自绘并入值域（不占用户参考线 API——规格限由用户 addReferenceLine 自加），判异点常显标红（danger 派生墨），hover 最近点。

**Tech Stack:** Java 8 Swing；零新依赖、两个新文件。

**Spec:** `docs/superpowers/specs/2026-09-24-spc-chart-design.md`（§2-5；统计公式与判异口径为其裁决）

## Global Constraints

- 零第三方依赖、JDK 8；两个新文件：`src/org/swelement/chart/SpcStatistics.java`、`src/org/swelement/ui/AstControlChart.java`。
- 统计公式：σ̂=MR̄/1.128（D2 常量具名注释 n=2）；判异 Nelson 1-4（R1 3σ/R2 9 同侧/R3 6 单调/R4 14 交替；=cl 断 R2 链、相等断 R3/R4 链）；违规=整段 run 标注、合并升序去重。
- 校验消息附值（V5 契约 + P1-A 终审教训）："values must be finite"、"at least 2 finite values required: n=…"、"usl must be > lsl: usl=…, lsl=…"。
- 组件色全 token：控制线/判异点墨现场对齐 `refLineInk` 派生（P1-D①），角标 textPrimary；对比度断言双主题。
- 无 span/无动画新增；画线/Graphics 纪律对齐 AstLineChart（create/dispose、抗锯齿）。
- 脚本挂项两次（/126→/127→/128），字节安全 python 命令；每任务一提交。
- 行号锚为 2026-09-24 快照（main@f668e1d），AstChart 子类契约（axisInsets/paintPlot/locateHover/hitTestBrush/brushPoints）现场对齐；TipRow 构造现场读。

## File Structure

- Create: `src/org/swelement/chart/SpcStatistics.java`（T1）
- Modify: `build.bat`、`run-checks.bat`（T1 挂项 /126→/127）
- Create: `src/org/swelement/ui/AstControlChart.java`（T2）
- Modify: `build.bat`、`run-checks.bat`（T2 挂项 /127→/128）
- Create: `docs/components/controlchart.md`、Modify: `CHANGELOG.md`（T3）

---

### Task 1: SpcStatistics + 脚本挂项（126→127）

**Files:**
- Create: `src/org/swelement/chart/SpcStatistics.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces（T2 消费的精确契约）:
  - `mean(double[])`、`movingRanges(double[])`（n−1 长）、`meanMovingRange(double[])`、`sigmaFromMR(double[])`
  - `imrLimits(double[])` → `double[]{cl, ucl, lcl}`
  - `cp(double[], double usl, double lsl)`、`cpk(double[], double, double)`
  - `java.util.List<Integer> nelsonViolations(double[] v, double cl, double sigma)`

- [ ] **Step 1: RED**——`java -ea -cp out org.swelement.chart.SpcStatistics` → `ClassNotFoundException`。

- [ ] **Step 2: 实现类 + selfCheck（GREEN；数值断言为规格）**

实现要点（完整公式）：

```java
package org.swelement.chart;

import java.util.ArrayList;
import java.util.List;

/**
 * SPC 统计工具（I-MR）：均值/移动极差/σ̂/控制限/Cp/Cpk 与 Nelson 1-4 判异。
 * 全静态 final + 私有构造；零 UI 依赖（ui 层消费）。σ̂ = MR̄/D2（D2=1.128，n=2 移动极差组常数）。
 * 判异口径（spec §2）：R1 |x−cl|>3σ；R2 连续≥9 同侧（=cl 断链）；R3 连续≥6 单调升/降（相等断链）；
 * R4 连续≥14 交替上下。违规标注 = 整段 run 全部点；多规则合并升序去重。
 * 校验：NaN/±∞ → IAE "values must be finite"；n<2 → IAE（消息附 n）；usl≤lsl → IAE（消息附值）。
 */
public final class SpcStatistics {
    /** 移动极差 σ 估计系数 d2（子组 n=2）。 */
    public static final double D2 = 1.128;

    private SpcStatistics() {
    }

    public static double mean(double[] v) {
        checkFinite(v);
        if (v.length == 0) throw new IllegalArgumentException("values must not be empty");
        double s = 0;
        for (double x : v) s += x;
        return s / v.length;
    }

    public static double[] movingRanges(double[] v) {
        checkFinite(v);
        if (v.length < 2) throw new IllegalArgumentException("at least 2 values required: n=" + v.length);
        double[] mr = new double[v.length - 1];
        for (int i = 1; i < v.length; i++) mr[i - 1] = Math.abs(v[i] - v[i - 1]);
        return mr;
    }

    public static double meanMovingRange(double[] v) {
        return mean(movingRanges(v));
    }

    public static double sigmaFromMR(double[] v) {
        return meanMovingRange(v) / D2;
    }

    /** I-MR 控制限 {CL, UCL, LCL}。 */
    public static double[] imrLimits(double[] v) {
        double cl = mean(v);
        double sigma = sigmaFromMR(v);
        return new double[]{cl, cl + 3 * sigma, cl - 3 * sigma};
    }

    public static double cp(double[] v, double usl, double lsl) {
        checkSpec(usl, lsl);
        double sigma = sigmaFromMR(v);
        return (usl - lsl) / (6 * sigma);
    }

    public static double cpk(double[] v, double usl, double lsl) {
        checkSpec(usl, lsl);
        double mu = mean(v);
        double sigma = sigmaFromMR(v);
        return Math.min((usl - mu) / (3 * sigma), (mu - lsl) / (3 * sigma));
    }

    /** Nelson 1-4 判异：违规点索引合并升序去重（整段 run 标注）。 */
    public static List<Integer> nelsonViolations(double[] v, double cl, double sigma) {
        checkFinite(v);
        if (sigma <= 0 || !Double.isFinite(sigma))
            throw new IllegalArgumentException("sigma must be finite and > 0: " + sigma);
        List<Integer> out = new ArrayList<Integer>();
        // R1
        for (int i = 0; i < v.length; i++)
            if (Math.abs(v[i] - cl) > 3 * sigma && !out.contains(i)) out.add(i);
        // R2：连续 ≥9 同侧
        markRuns(v, out, 9, new RunTest() {
            public boolean keep(double prev, double cur, double cl) {
                return (cur - cl) * (prev - cl) > 0 && Math.signum(cur - cl) == Math.signum(prev - cl);
            }
        }, cl);
        // R3：连续 ≥6 单调
        markRuns(v, out, 6, new RunTest() {
            public boolean keep(double prev, double cur, double cl) {
                return cur != prev;
            }
        }, cl, true);
        // R4：连续 ≥14 交替
        markRuns(v, out, 14, new RunTest() {
            public boolean keep(double prev, double cur, double cl) { return true; }
        }, cl, false, true);
        Collections.sort(out);
        return out;
    }
    // …markRuns 辅助按 R2/R3/R4 各自的游程谓词实现（升/降方向交替判定），
    //   实现细节现场完成；四规则语义以 selfCheck 的专属序列断言为规格。
```

⚠️ 上面的 `markRuns/RunTest` 骨架仅示意意图——实现者按 R2/R3/R4 定义直接写三条清晰循环
（各自独立方法或一个带模式参数的私有循环），不必套此抽象。**判异实现的真规格 = Step 3 断言的六个序列**：

selfCheck 断言（全部精确索引集）：
```java
        // 手算样例：{10,11,12,10,11}
        double[] s = {10, 11, 12, 10, 11};
        assert Math.abs(mean(s) - 10.8) < 1e-9;
        double sigma = sigmaFromMR(s);
        assert Math.abs(sigma - 1.25 / 1.128) < 1e-12;
        double[] lim = imrLimits(s);
        assert Math.abs(lim[0] - 10.8) < 1e-9 && Math.abs(lim[1] - (10.8 + 3 * sigma)) < 1e-9
                && Math.abs(lim[2] - (10.8 - 3 * sigma)) < 1e-9;
        double usl = 14.0, lsl = 8.0;
        // Cp=(14−8)/(6σ)、Cpk=min((14−10.8),(10.8−8))/(3σ)——手算值 <1e-9 断言
        // R1：{CL, CL−0.5σ, CL+4σ} → 违规 = {2}
        // R2：9 个连续 CL+0.5σ → 违规索引 = 该 9 点全部（0..8）
        // R3：严格递增 6 点 → 违规 = 该 6 点；第 3 点相等打断 → 违规集相应变化
        // R4：严格交替 14 点 → 违规 = 0..13；13 点 → 空
        // 合并去重：R1+R2 复合序列 → 升序唯一
        // IAE：NaN、±∞、n<2 的 sigma/limits/cp/cpk、usl<=lsl（消息含 "usl must be > lsl"）
```

- [ ] **Step 3: 快速循环（GREEN）**

Run: javac（-encoding UTF-8 + JDK8 路径）+ `java -ea ...SpcStatistics` → `SpcStatistics self-check OK`

- [ ] **Step 4: 脚本挂项 + 重编号 /126→/127**（build.bat 三行式块 + run-checks 两行项 + python 命令，P1-C④ 同款）

- [ ] **Step 5: `cmd //c build.bat` → 0；`cmd //c run-checks.bat` → `ALL 127 CHECKS PASSED`**

- [ ] **Step 6: 提交**

```bash
git add src/org/swelement/chart/SpcStatistics.java build.bat run-checks.bat
git commit -m "feat(chart): SpcStatistics——I-MR 统计量/Nelson 1-4 判异/Cp-Cpk（P1-D②）"
```

---

### Task 2: AstControlChart 组件 + 脚本挂项（127→128）

**Files:**
- Create: `src/org/swelement/ui/AstControlChart.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Consumes: T1 `SpcStatistics`（imrLimits/nelsonViolations/cp/cpk/sigmaFromMR）；基类 `paintReferenceLines`（用户规格线）、`plotY`、`foldReferenceDomain`（用户线）、`HoverInfo/TipRow`、主题 token。
- Produces:
  - `public void setSamples(double[] values)`（唯一数据入口；finite 校验同 T1 口径）
  - `public void setSpecLimits(double usl, double lsl)` / `public void clearSpecLimits()`
  - `public java.util.List<Integer> getViolations()`；`public double[] getControlLimits()`
  - `public String getCapabilitySummary()`（"σ̂=0.0126 Cp=1.42 Cpk=1.31"；未设规格限 → ""）

- [ ] **Step 1: RED**——调用不存在组件的 selfCheck 先行（编译失败）。

- [ ] **Step 2: 组件实现（核心代码如下；样式常量/字体口径现场对齐 AstLineChart）**

关键实现点（paintPlot 主链）：

```java
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        double[] v = samples;                       // setSamples 缓存
        if (v == null || v.length < 2) return;
        double[] lim = SpcStatistics.imrLimits(v);  // {cl,ucl,lcl}
        // 值域：数据极值 ∪ 控制线 ∪ 用户参考线（foldReferenceDomain），再 DOMAIN_PAD
        // …（dm 计算后：dm = foldControl(dm, lim)；再 niceTicks/tickAlignedScale，式样照 AstLineChart）
        paintYAxis(...); paintXLabels(...); paintXGridLines(...);
        paintReferenceLines(g2, plot, vs, enterP);  // 用户规格线（P1-D① API）
        paintControlLines(g2, plot, vs, lim);       // CL 实线 + UCL/LCL 虚线（1px，文本色系同 refLine 惯例；
                                                    //  线旁小标签 "CL"/"UCL"/"LCL" caption 右对齐）
        // 序列折线（全 finite，单 runs 无断）： AstLineChart 式 buildStrokePath 简化版
        // 判异点：for idx in violations → danger 派生墨实心圆 r=4（圆心=(bandCenter(idx), plotY(vs, v[idx]))）
        // 角标：specLimits != null → 左上角 caption 文本 getCapabilitySummary()（textPrimary）
        // hover 高亮点（若有）照 AstLineChart 惯例小圆
    }
```

- `setSamples`：finite 校验（IAE 同 T1 消息）→ 缓存 values → 构造 `ChartData`（类目 "1".."n"，单 Series "I"）→ `setChartData` → 重算 violations → `repaint()`。
- `getViolations()`：`SpcStatistics.nelsonViolations(values, cl, sigma)`（缓存）。
- hover：`locateHover(px,py)` → 最近样本点距离 ≤ 阈值（现场对齐 AstLineChart 口径）→ HoverInfo（tipTitle=样本号；TipRow：值 + 违规规则号或"正常"）。
- `hitTestBrush/brushPoints`：空实现（brush 未启用）。
- selfCheck 像素断言（挂进组件 selfCheck；离屏渲染助手现场复用/内备）：

```java
        // P1-D②③：SPC 控制图像素断言
        // ⑴ 三控制线墨迹在位（CL 行 y 处横贯墨迹；UCL/LCL 各自 y 处同法）
        // ⑵ 判异红点：构造含超限点（CL+4σ̂）的序列 → 该点位置 danger 墨圆存在；正常点无红标
        // ⑶ 角标：setSpecLimits 后左上角区域有文本墨迹（基线对照：未设无角标）
        // ⑷ hover TipRow：合成 locateHover 于首点 → 值正确；违规点 → 文本含 "Nelson"
        // ⑸ 对比度：角标 textPrimary vs fillBlank ≥4.5、判异点墨 vs row 底 ≥3:1（双主题）
        // ⑹ 值域并入：UCL 高于全部数据时图仍可见控制线（线 y 在绘图区内）
```

- [ ] **Step 3: 快速循环（GREEN）→ 脚本挂项 /127→/128 → `build.bat` → 0 → `run-checks.bat` → `ALL 128 CHECKS PASSED`**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstControlChart.java build.bat run-checks.bat
git commit -m "feat(chart): AstControlChart 单值控制图——三控制线/Nelson 判异标红/Cp-Cpk 角标（P1-D③）"
```

---

### Task 3: 组件页 + CHANGELOG + 收尾

**Files:**
- Create: `docs/components/controlchart.md`
- Modify: `CHANGELOG.md`

- [ ] **Step 1: 组件页**（照 docs/components/ 现有页结构；片段真实编译）：setSamples/setSpecLimits/addReferenceLine(USL,LSL) 示例、判异口径表（Nelson 1-4）、V1 边界（MR 联图 V2、数据须全有限）。

- [ ] **Step 2: CHANGELOG**（[未发布]）：

```markdown
- SPC 控制图（P1-D②③）：新增 chart.SpcStatistics（I-MR 统计量/Nelson 1-4 判异/Cp-Cpk 纯函数）与 ui.AstControlChart（单值控制图：CL/UCL/LCL 自绘、判异点标红、Cp/Cpk 能力角标、最近点 hover；规格限经 addReferenceLine 自加）。自检 126→128 项。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 4: 提交**

```bash
git add docs/components/controlchart.md CHANGELOG.md
git commit -m "docs(chart): 控制图组件页与 CHANGELOG 条目（P1-D②③）"
```

## 验收标准（整计划）

1. SpcStatistics 公式精确（手算样例 <1e-9）、Nelson 四规则索引集断言、IAE 全套。
2. 组件：三控制线/判异红点/角标/hover 全部像素+行为断言；规格限经用户参考线互不干扰；值域并入控制线。
3. 脚本 126→127→128 推进一致；`build.bat`/`run-checks.bat` 全绿（组件页片段真实编译）。
4. 每任务一提交，触及文件限定。
