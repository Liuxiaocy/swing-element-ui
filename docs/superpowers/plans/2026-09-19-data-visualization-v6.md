# 数据可视化组件 V6 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 色标家族扩展（LogColorScale/QuantileColorScale）、Sankey 列垂直居中、AstChart.setPalette 组件级色板、TreemapNode name 空串对齐、雷达负值语义定案（文档）。

**Architecture:** 两个新色标为 ColorScale 纯实现（热力图零改动消费）；Sankey 居中是 layout 内单点平移（守恒不变量不变）；setPalette 在 palette() 单点拦截（全家族生效，V1 T3 契约）。

**Tech Stack:** JDK 8（`--release 8`）、零依赖、内嵌 selfCheck（`java -ea`）。

**Spec:** `docs/superpowers/specs/2026-09-19-data-visualization-v6-design.md`（计划从 spec 论证，两份一起读）

## Global Constraints

- JDK 8：禁用 JDK 9+ API；零依赖；依赖方向 `ui → chart → core` 无环。
- 颜色一律主题 token/色板/用户覆写；NaN/∞ 统一拒绝口径（"must be finite"）延续。
- 每类含 selfCheck 与 main；关键渲染断言配反向验证。
- 提交格式：`feat(chart)|fix(chart)|feat(ui)|feat(demo)|docs(chart): <内容>（可视化 V6 T<任务号>）`，每任务一个提交。
- 构建验证：`cmd //c build.bat`（BUILD OK）；自检 `java -ea -cp out <全限定类名>`；全量 `cmd //c run-checks.bat`（ALL … CHECKS PASSED）。
- 文档示例只写「可出现在方法体内的语句」+ 显式 import，API 与本计划代码逐字一致且可运行。
- 并发会话防护：开工前 `git branch --show-current` 核实；checkout 被切走即报 BLOCKED。

---

### Task 1: LogColorScale + QuantileColorScale

**Files:**
- Create: `src/org/swelement/chart/LogColorScale.java`
- Create: `src/org/swelement/chart/QuantileColorScale.java`

**Interfaces:**
- Consumes: `ColorScale`（V3 接口：colorFor 归一 [0,1]、越界钳制、NaN 走 low）
- Produces:
  - `LogColorScale(Color low, Color high)` / `(Color low, Color high, double base)`（base ≥ 2 IAE；null 色 IAE）
  - 感知重映射：`t' = log(1 + (base−1)·t) / log(base)`，再 `lerp(low, high, t')`——端点精确（t=0→low、t=1→high）、单调（base>1 时 t' ≥ t，中点色偏 high 侧）
  - `QuantileColorScale(double[] breakpoints, Color[] colors)`（断点严格递增 IAE；colors.length == breakpoints.length + 1 IAE；null IAE）——分段线性：t 落 [bᵢ, bᵢ₊₁] → lerp(colors[i], colors[i+1], (t−bᵢ)/(bᵢ₊₁−bᵢ))；t < b₀ → colors[0]（即 lerp 退化端点）；t > 末断点 → colors[last]；NaN → colors[0]
  - 两类 selfCheck + main

- [ ] **Step 1: 写骨架（colorFor 桩 + 完整 selfCheck）→ RED → 实现 → GREEN**

selfCheck 关键断言（LogColorScale）:

```java
        LogColorScale s = new LogColorScale(new Color(0x000000), new Color(0xFFFFFF), 10d);
        assert s.colorFor(0d).getRed() == 0 : "端点精确 low";
        assert s.colorFor(1d).getRed() == 255 : "端点精确 high";
        // 单调 + log 感知（中点偏 high：t'=log(1+9×0.5)/log(10)=log(5.5)/log(10)≈0.740）
        double half = s.colorFor(0.5d).getRed();
        assert half > 128 + 20 : "log 感知中点应偏 high 侧, got " + half;
        assert Math.abs(half - 255.0 * 0.740) <= 1.5 : "中点重映射数值精确, got " + half;
        double prev = -1;
        for (int i = 0; i <= 20; i++) {
            double v = s.colorFor(i / 20d).getRed();
            assert v >= prev : "单调";
            prev = v;
        }
        assert s.colorFor(Double.NaN).getRed() == 0 : "NaN 走 low";
        boolean threw = false;
        try { new LogColorScale(Color.BLACK, Color.WHITE, 1d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "base < 2 应抛 IAE";
```

selfCheck 关键断言（QuantileColorScale）:

```java
        QuantileColorScale q = new QuantileColorScale(
                new double[]{0.25, 0.75},
                new Color[]{new Color(0x000000), new Color(0x808080), new Color(0xFFFFFF)});
        assert q.colorFor(0d).getRed() == 0 : "首段起点";
        assert Math.abs(q.colorFor(0.125d).getRed() - 64) <= 1 : "首段中点";
        assert Math.abs(q.colorFor(0.25d).getRed() - 128) <= 1 : "断点边界精确（段终点色）";
        assert Math.abs(q.colorFor(0.5d).getRed() - 128) <= 1 : "段内（0.25-0.75 中点）";
        assert q.colorFor(1d).getRed() == 255 : "末段终点";
        assert q.colorFor(-1d).getRed() == 0 && q.colorFor(2d).getRed() == 255 : "越界钳制";
        assert q.colorFor(Double.NaN).getRed() == 0 : "NaN 走首段 low";
        boolean threw = false;
        try { new QuantileColorScale(new double[]{0.5, 0.25}, new Color[]{Color.BLACK, Color.GRAY, Color.WHITE}); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "断点逆序应抛 IAE";
        threw = false;
        try { new QuantileColorScale(new double[]{0.5}, new Color[]{Color.BLACK, Color.WHITE, Color.GRAY}); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "colors 数量不匹配应抛 IAE";
```

- [ ] **Step 2: 提交**

```bash
git add src/org/swelement/chart/LogColorScale.java src/org/swelement/chart/QuantileColorScale.java
git commit -m "feat(chart): LogColorScale/QuantileColorScale 色标家族扩展（可视化 V6 T1）"
```

---

### Task 2: Sankey 列垂直居中

**Files:**
- Modify: `src/org/swelement/chart/SankeyLayout.java`（节点 y 定位居中 + selfCheck 更新）

**Interfaces:**
- Produces: 行为变更（列内容高 < height 时列内容垂直居中；超出维持顶对齐）；守恒不变量不变

- [ ] **Step 1: 修改**

锚点（当前 y 累计，~:113-122 区域——`ys.put` 前的逐列循环）：列内首节点 y 现为自顶（列起始 y）开始累加。修改：列内容总高 `contentH = Σhᵢ + (n−1)×gap`；`offset = Math.max(0, (height − contentH) / 2)`；列内 y 从 `列基线 + offset` 开始累加。实现前先读当前循环实况（y 累计变量名/列基线来源），以源码为准最小 diff 接线。

selfCheck 更新：
- 既有手算基准（样本 1 gap=0：h = 50/100/300/75/75，height=300）——S1/S2 列内容高 150+gap、M 列 300、T 列 150：**M 列满高居中偏移 0 不变；S 列内容 150 < 300 → 偏移 75**。基准中受 y 影响的断言（节点 position/段 sy/ty 七字段）需按新 y 平移更新——逐值重算并报告说明。
- 新增居中断言：`r1.nodePosition("S1").y ≈ 75`（(300−150)/2）；S 列末节点 y + h + 0 ≈ 300 − 75 对称。
- 守恒/无重叠断言回归（平移不变量）。

- [ ] **Step 2: 验证 + 提交**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.chart.SankeyLayout
```
Expected: `SankeyLayout self-check OK`（含更新后基准）。

```bash
git add src/org/swelement/chart/SankeyLayout.java
git commit -m "feat(chart): Sankey 列内容垂直居中（可视化 V6 T2）"
```

---

### Task 3: AstChart.setPalette 组件级色板

**Files:**
- Modify: `src/org/swelement/ui/AstChart.java`（setPalette/clearPalette/isPaletteOverridden + palette() 拦截 + selfCheck）

**Interfaces:**
- Produces:
  - `public void setPalette(Color... colors)`（null/空参=清除；元素 null=该槽回落默认表）
  - `public void clearPalette()`
  - `public boolean isPaletteOverridden()`
  - 优先级：数据级（Series.setOverrideColor）> 组件级（setPalette）> 默认表（现 effectiveColor 序不变——数据级在其上游已先行）
  - 槽位语义 = 系列绝对序；超槽位循环取模同默认表
  - 主题切换后覆写仍生效（覆写槽独立于主题——onThemeUpdated 重解析默认表后包装仍应用）

- [ ] **Step 1: 实现（锚点已核实：palette 字段 :63、palette() :508-510、onThemeUpdated :951）**

```java
    private Color[] paletteOverride;

    /**
     * 组件级色板覆写（V6 spec §5）：null/空参清除；元素 null 表示该槽回落主题默认表。
     * 优先级：数据级（Series.setOverrideColor）> 本方法 > 主题默认表。
     * 槽位语义 = 系列绝对序；超槽位循环取模同默认表；主题切换后覆写仍生效。
     */
    public void setPalette(Color... colors) {
        paletteOverride = (colors == null || colors.length == 0) ? null
                : java.util.Arrays.copyOf(colors, colors.length);
        repaint();
    }

    public void clearPalette() { setPalette(); }

    public boolean isPaletteOverridden() { return paletteOverride != null; }
```

palette() 拦截（现实现 `if (palette == null) palette = ChartPalette.resolve(theme()); return palette;`）改为:

```java
    protected ChartPalette palette() {
        if (palette == null) palette = ChartPalette.resolve(theme());
        if (paletteOverride == null) return palette;
        return new ChartPalette() {   // 匿名包装：覆写槽优先，其余回落解析结果
            public Color seriesColor(int index) {
                int i = Math.floorMod(index, paletteOverride.length);
                Color c = paletteOverride[i];
                return c != null ? c : palette.seriesColor(index);
            }
            public int colorCount() { return palette.colorCount(); }
        };
    }
```

（ChartPalette 是接口（V3 T1），匿名包装成立；每次调用新建开销可接受——paint 每帧每系列一次调用，V6 规模无碍，javadoc 注明。注意 palette 字段缓存语义：覆写存在时不缓存包装对象（每次新实例），或缓存于独立字段——实现取简单形态并报告。）

- [ ] **Step 2: selfCheck（AstBarChart 代表）**

```java
        // ⑩ V6 T3：组件级色板覆写
        AstBarChart pc = new AstBarChart(sampleBar());
        pc.setSize(480, 320);
        boolean prev9 = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            Color custom = new Color(0x123456);
            pc.setPalette(custom, null, null, null, null, null, null, null);
            assert pc.isPaletteOverridden() : "覆写生效";
            BufferedImage im9 = renderBar(pc);
            Rectangle pl9 = pc.lastPlotRect();
            int cx9 = (int) (pl9.x + new CategoryScale(3).bandCenter(0) * pl9.width) - 8;
            assert colorNear(im9, cx9, pl9.y + pl9.height - 10, custom, 20) : "覆写后首柱应为自定义色";
            // null 槽回落：第二系列柱仍为默认色板 1 色
            assert colorNear(im9, /* 第二系列柱探针 */, palette1Color, 20) : "null 槽应回落默认";
            pc.clearPalette();
            assert !pc.isPaletteOverridden() : "clear 恢复";
            // 数据级仍最优先：Series.setOverrideColor 与 setPalette 并存时 overrideColor 胜
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev9);
        }
```

（探针坐标复用 AstBarChart selfCheck 既有模式；`renderBar/colorNear` 为其既有辅助。数据级优先混用断言：series0.setOverrideColor(ORANGE) + setPalette(青) → 首柱 = ORANGE。）

- [ ] **Step 3: 验证 + 提交**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstChart
java -ea -cp out org.swelement.ui.AstBarChart
```
Expected: 全 OK（14 组件全量回归——palette() 是全家族入口）。

```bash
git add src/org/swelement/ui/AstChart.java src/org/swelement/ui/AstBarChart.java
git commit -m "feat(ui): AstChart.setPalette 组件级色板覆写——单点拦截全家族（可视化 V6 T3）"
```

---

### Task 4: TreemapNode 空串对齐 + 雷达负值语义定案

**Files:**
- Modify: `src/org/swelement/chart/TreemapNode.java`（name null 或 trim 空 → IAE，两工厂 + selfCheck）
- Modify: `src/org/swelement/ui/AstRadarChart.java`（类 javadoc 负值语义定案）
- Modify: `docs/components/radarchart.md`（语义定案节）

**Interfaces:**
- Produces: `TreemapNode` name 校验对齐 SankeyData（null 或 trim 后空 → IAE "name cannot be null or blank"）

- [ ] **Step 1: 实现 + selfCheck 补空串断言（""/“   ”两用例）**

AstRadarChart 类 javadoc 追加：

```java
 * <p><b>负值语义（V6 定案）</b>：负值维度按 0 绘制（钳圆心）且 tooltip 显示 0——与饼图/漏斗
 * 的 clamp-0 策略同族；负值不参与值域计算。该语义自 V1 起即为本组件行为，V6 正式定案。
```

radarchart.md 增补「负值语义」小节（同文案）。

- [ ] **Step 2: 验证 + 提交**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.chart.TreemapNode
java -ea -cp out org.swelement.ui.AstRadarChart
```

```bash
git add src/org/swelement/chart/TreemapNode.java src/org/swelement/ui/AstRadarChart.java docs/components/radarchart.md
git commit -m "fix(chart): TreemapNode name 空串对齐/雷达负值语义定案（可视化 V6 T4）"
```

---

### Task 5: Demo 色标开关 + 文档、登记与全量接入

**Files:**
- Modify: `src/org/swelement/demo/AstChartDemo.java`（热力图页「线性/对数」AstSwitch：切换 `AstHeatmap.setColorScale(new LinearColorScale...) / new LogColorScale...`）
- Create: 无新文档——`docs/components/heatmap.md` 增补「色标扩展」节（LogColorScale/QuantileColorScale 示例 + 适用场景）
- Modify: `README.md`（色标扩展 1 行注记）、`build.bat`、`run-checks.bat`、`progress.md`

**Interfaces:**
- Consumes: T1-T4 全部

- [ ] **Step 1: Demo 开关 + heatmap.md 增补**

heatmap.md 增补示例:

```java
import java.awt.Color;

ColorScale logScale = new LogColorScale(new Color(0x409EFF), new Color(0xF56C6C));
AstHeatmap heatmap = new AstHeatmap(data, logScale); // 右偏数据用对数感知色标
```

- [ ] **Step 2: bat 接入**

build.bat（Docs consistency 前）追加 2 项：LogColorScale、QuantileColorScale。run-checks.bat：当前最大步号 136 → 追加步号 137-138、分母 136→138 全文件替换、模式同构。

- [ ] **Step 3: progress.md V6 段**（打磨批次四件 + 色标扩展 + 雷达定案；V7 留 3D 独立立项/主题化色板 UI/图表导出）

- [ ] **Step 4: 全量验证**

```bash
cmd //c build.bat
cmd //c run-checks.bat
```
Expected: BUILD OK + `ALL 138 CHECKS PASSED`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/demo/AstChartDemo.java docs/components/heatmap.md README.md build.bat run-checks.bat progress.md
git commit -m "docs(chart): 可视化 V6 色标扩展 Demo/文档与 README/bat/progress 全量接入（可视化 V6 T5）"
```

---

## 计划自审记录（writing-plans Self-Review）

1. **Spec 覆盖**：spec §3→T1；§4→T2；§5→T3；§6→T4；§7→各任务；§8 清单→T5；§10 风险（基准平移/主题切换交互/正值域语义）均落对应任务说明。
2. **占位符扫描**：T2/T3 的「以源码实况为准接线」为 V4/V5 先例授权（锚点已核实给出）；T3 Step 2 有一处探针占位注释（`/* 第二系列柱探针 */`）——实现者按 AstBarChart selfCheck 既有 ② 的第二系列柱探针坐标复用，属既有锚点引用非缺失。
3. **类型一致性**：ColorScale 契约（NaN 走 low）两新类遵守；ChartPalette 接口匿名包装（V3 T1 接口两方法）；palette 字段缓存语义（覆写时不缓存包装）在 T3 说明；TreemapNode 消息格式对齐 SankeyData。
4. **历轮教训内建**：禁动画区断言；探针复用既有辅助；全量回归（palette() 拦截影响全家族）；并发防护；算术 slip 防范（bat 步号先 grep 实况——136 已核实）。
