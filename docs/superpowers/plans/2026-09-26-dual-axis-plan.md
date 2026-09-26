# 通用双 Y 轴实施计划（V2 备忘池）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** AstChart 基类通用副轴机制（系列逐个登记左/右轴）+ AstLineChart/AstBarChart 接入，默认渲染逐像素零变化。

**Architecture:** Pareto 的「外层 plot 不动 + 内层收缩矩形」零风险方案上收基类：`axisInsets` 契约不动，基类持有系列→轴身份登记与右轴通用绘制，子类在 paintPlot 内收缩 inner 并按系列分域渲染；子类 `domain()` 参数化消除主/副域重复。

**Tech Stack:** Java 8；零新文件、零新依赖、零脚本改动。

**Spec:** `docs/superpowers/specs/2026-09-26-dual-axis-design.md`（§3 管线、§4 值域口径、§6 扫描清单、§7 自检门禁为其裁决）

## Global Constraints

- 零新文件、零脚本改动；既有全部检查项不回退。
- **默认零回归红线**：未登记副轴时渲染逐像素同旧（samePixels：从未开启实例 vs set→unset 回环，AstControlChart :792/:798 同款断言，selfCheck 本地同构助手）。
- 副轴开启时 §6 扫描清单全点改用 inner；关闭时每点计算值与旧逐值相同。
- IAE 消息附违规值；堆叠=分轴独立 pos/neg 累计；参考线只并入主轴域。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T4 收尾 run-checks.bat。

## File Structure

- Modify: `src/org/swelement/ui/AstChart.java`（T1）
- Modify: `src/org/swelement/ui/AstLineChart.java`（T2）
- Modify: `src/org/swelement/ui/AstBarChart.java`（T3）
- Modify: `docs/components/linechart.md`、`docs/components/barchart.md`、`CHANGELOG.md`（T4）

---

### Task 1: AstChart 基类副轴机制

**Files:**
- Modify: `src/org/swelement/ui/AstChart.java`

**Interfaces:**
- Produces:
  - `public void setSeriesAxis(Series s, int axis)`（0/1 之外 IAE 附值；null s → IAE；按 IdentityHashMap 登记；变更 repaint）
  - `public void setSeriesAxis(int seriesIndex, int axis)`（data 为 null 或越界 → IAE）
  - `public int getSeriesAxis(Series s)`（null/未登记 → 0）
  - `public void setSecondaryAxisName(String name)` / `getSecondaryAxisName()`（默认 null）
  - `protected boolean hasSecondarySeries()`
  - `protected void paintSecondaryYAxis(Graphics2D g2, Rectangle plot, LinearScale ys, double[] ticks)`
  - `protected int secondaryBandWidth(FontMetrics fm, double[] ticks)`

- [ ] **Step 1: RED（行为断言先行）**

AstChart selfCheck（既有 selfCheck 尾部追加，用既有图表子类实例承载断言）：
登记/查询/兜底（未登记→0）；`axis=2`/`setSeriesAxis(-1,…)`/null → IAE 附值；身份语义——
removeSeries 后重查不串位、同名新 Series 实例不继承登记；`hasSecondarySeries` 随可见性切换；
现实现无这些 API → **RED**（编译失败"找不到符号"）。

- [ ] **Step 2: 实现（GREEN）**

1. `IdentityHashMap<Series,Integer> seriesAxis` + 两个 setSeriesAxis 重载 + getSeriesAxis 兜底。
2. `hasSecondarySeries`：data 非空且存在 `isVisible() && getSeriesAxis==1`。
3. `secondaryBandWidth(fm, ticks)`：最宽 `formatTick` + spaceXs（+ 名称非空时 `fm.getHeight() + spaceXs`）——与左轴 axisInsets 口径镜像。
4. `paintSecondaryYAxis`：右缘竖线（borderLighter）+ 右侧刻度文字（axisTextColor，`plot.x+plot.width+gap` 左对齐，域外刻度防御同 paintYAxis）+ 名称非空时旋转 +90°（刻度带外侧一格间距 + ascent，垂直居中，+2 基线微调同 paintAxisNames）。javadoc 注明调用位次（轴/网格后、参考线与系列前）。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstChart.java
git commit -m "feat(chart): 基类通用副轴机制——系列轴登记与右轴通用绘制（V2 双轴）"
```

---

### Task 2: AstLineChart 接入双轴

**Files:**
- Modify: `src/org/swelement/ui/AstLineChart.java`

**Interfaces:**
- Consumes: T1 全部。
- Produces: 包私有 `Rectangle innerPlotRect()`（selfCheck 探针，Pareto 同款）。

- [ ] **Step 1: RED（像素断言先行）**

selfCheck 追加（spec §7 对应项）：
① 零回归——从未开启 vs `set→unset` 回环 samePixels 逐字节；② 开启后 `innerPlotRect().width == lastPlotRect().width - secondaryBandWidth`、右脊线像素探针、左轴刻度位不变；③ 分域——主 0..1000/副 0..100，副值 50 落 inner 垂直中点 ±1px；④ hover 命中副轴系列点 hitSeries 正确；⑤ 副轴全 NaN/全等值退化；⑥ brush 类目命中仍正确（inner 口径）。现实现无 → **RED**。

- [ ] **Step 2: 实现（GREEN）**

1. `domain()` 参数化：`private double[] domain(List<double[]> arrays)`（padding/退化/参考线折叠规则原样；参考线折叠仅主轴调用传入），主域=全量可见数组、副域=副轴可见数组；副轴 `tickAlignedScale`。
2. `paintPlot`：`hasSecondarySeries()` → 计算 secTicks/secVs/rightBand → `innerPlot` 收缩缓存；§6 清单逐点改 inner（paintYAxis/paintXLabels/paintXGridLines/paintReferenceLines/系列循环/crosshair）；系列循环按 `getSeriesAxis` 选 vs/secVs。
3. `paintZoomThumb`：副轴系列按副域渲染。
4. `locateHover`/`hitTestBrush`/`brushPoints`：包含与几何改 inner + 各自分域（locateHover 副轴关闭时取 lastPlotRect，开启时取 innerPlot——即统一走 innerPlot 兜底 lastPlotRect）。
5. 收尾自问 §6 清单每点：关闭时逐值同旧？（samePixels 断言兜底）

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstLineChart.java
git commit -m "feat(chart): 折线图双 Y 轴接入——内层收缩与分域渲染（V2 双轴）"
```

---

### Task 3: AstBarChart 接入双轴

**Files:**
- Modify: `src/org/swelement/ui/AstBarChart.java`

**Interfaces:**
- Consumes: T1 全部。
- Produces: 包私有 `Rectangle innerPlotRect()`。

- [ ] **Step 1: RED（像素断言先行）**

selfCheck 追加：① 同 T2-①② 零回归与几何门禁（Bar 版）；② 分域——副轴柱顶像素断言（0..100 副值 50 → inner 中点）；③ **堆叠分轴**——堆叠+混轴：主/副各自 pos/neg 累计、各轴柱顶像素断言；④ enter 生长副轴系列自副轴零点起（探针）；⑤ hover 副轴柱命中；⑥ 横向模式+副轴登记：不崩、按主轴渲染（§1 非目标行为锁定）。现实现无 → **RED**。

- [ ] **Step 2: 实现（GREEN）**

1. `domain()` 参数化同 T2（分组=副轴系列逐值极值；**堆叠=分轴独立 pos/neg 累计**）；参考线折叠仅主轴。
2. `paintPlot`：inner 收缩 + §6 清单逐点（分组柱宽/偏移、堆叠 running y-offset 按轴独立、enter yFrom/yTo 各自轴、零基线 `plotY(secVs, inner, 0d)`）；横向模式遇副轴登记系列直接按主轴渲染（文档口径）。
3. `locateHover`/`hitTestBrush`/`brushPoints`：inner + 分域，同 T2-4。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstBarChart.java
git commit -m "feat(chart): 柱状图双 Y 轴接入——分域堆叠与零基线（V2 双轴）"
```

---

### Task 4: 组件页 + CHANGELOG + 收尾

**Files:**
- Modify: `docs/components/linechart.md`、`docs/components/barchart.md`、`CHANGELOG.md`

- [ ] **Step 1:** 两组件页各追加「双 Y 轴（副轴）」节：setSeriesAxis + setSecondaryAxisName 片段（可编译）+ MES 场景示例（不良数柱 × 良率% 线）+ V1 边界（横向模式按主轴、副轴参考线不做、其余图种按需追加）。
- [ ] **Step 2: CHANGELOG：**

```markdown
- 图表通用双 Y 轴（V2 备忘池）：AstChart 新增系列轴登记 setSeriesAxis 与副轴名称/右轴通用绘制；折线图、柱状图接入（堆叠分轴独立累计、缩略条分域）；默认未登记渲染逐像素零变化。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 4: 提交**

```bash
git add docs/components/linechart.md docs/components/barchart.md CHANGELOG.md
git commit -m "docs(chart): 双 Y 轴组件页节与 CHANGELOG 条目（V2 双轴）"
```

## 验收标准（整计划）

1. 默认零回归 samePixels 门禁全绿（Line/Bar 各一套：从未开启 vs 回环）。
2. 分域正确性像素断言全绿（含堆叠分轴、缩略条分域、hover/brush inner 口径）。
3. IAE 守卫与身份语义断言全绿；退化路径（全 NaN/全等值/全副轴）不崩。
4. build.bat / run-checks.bat 全绿（组件页片段真实编译）。
5. 每任务一提交，触及文件限定（T1 AstChart；T2 Line；T3 Bar；T4 三 docs）。
