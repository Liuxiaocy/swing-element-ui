# 数据可视化组件 V5 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 库级横向五件（NaN 统一拒绝/退化域设防/zoom 消费方契约/menuGroup 常量化/selfcheck 去重）+ Treemap（squarify）+ Sankey（迭代松弛）+ 框选刷选（BrushListener）。

**Architecture:** 库级批次先行（T1-T2，先清地基）；Squarify/SankeyLayout 为 chart 包纯函数（headless 单测）；AstTreemap/AstSankey 走独立轻量路线（extends AstDisplayComponent，同 Sparkline/Gauge/Heatmap 先例）；Brush 落 AstChart 基类（与 zoom 并存，拖拽期间优先）。

**Tech Stack:** JDK 8（`--release 8`）、零依赖、Swing/Java2D、内嵌 selfCheck（`java -ea`）。

**Spec:** `docs/superpowers/specs/2026-09-19-data-visualization-v5-design.md`（计划从 spec 论证，两份一起读）

## Global Constraints

- JDK 8：禁用 JDK 9+ API（`java.awt.geom.Point2D.Double` 可用）；零依赖；依赖方向 `ui → chart → core` 无环。
- 颜色一律主题 token/色板；图形尺寸常量 `static final` + 注释；文字色策略沿用先例（axisTextColor / 本地 labelTextColor）。
- 对比度：文字实际绘制色 ≥4.5:1；非文字图形豁免。
- NaN 策略（V5 裁定）：模型层统一拒绝（错误消息统一 `"... must be finite: ..."`）；热力图元素级 NaN=空格保留、Series/XYSeries null 空缺保留。
- 新组件通道：AstTreemap "fade"、AstSankey "fade"（400ms easeOut 或 `Math.max(1, theme().getAnimSlow())`——实现前 grep AstCandlestickChart 构造器确认批 D 现状并对齐）。
- 每类含 selfCheck 与 main；关键渲染断言配反向验证（处方选影响探针的形态）。
- 提交格式：`feat(chart)|feat(ui)|feat(demo)|docs(chart)|fix(...): <内容>（可视化 V5 T<任务号>）`，每任务一个提交。
- 构建验证：`cmd //c build.bat`（BUILD OK）；自检 `java -ea -cp out <全限定类名>`；全量 `cmd //c run-checks.bat`（ALL … CHECKS PASSED）。
- 文档示例只写「可出现在方法体内的语句」+ 显式 import，API 与本计划代码逐字一致且可运行。
- 并发会话防护：开工前 `git branch --show-current` 核实；checkout 被切走即报 BLOCKED。

---

### Task 1: 库级批次①②——NaN 统一拒绝 + 退化域设防

**Files:**
- Modify: `src/org/swelement/chart/Candle.java`（构造 NaN/∞ → IAE）
- Modify: `src/org/swelement/chart/BoxPlotData.java`（add/addOutlier NaN/∞ → IAE）
- Modify: `src/org/swelement/chart/ChartZoom.java`（setRange NaN/∞ → IAE，在钳制前）
- Modify: `src/org/swelement/chart/CalendarHeatmapData.java`（put NaN/∞ → IAE）
- Modify: `src/org/swelement/chart/HeatmapData.java`（构造元素级 ∞ → IAE；NaN 保留空格）
- Modify: `src/org/swelement/ui/AstCandlestickChart.java` / `src/org/swelement/ui/AstBoxPlotChart.java`（domainForTest 全等值 → hi=lo+1）
- 各文件 selfCheck 补断言

**Interfaces:**
- Produces: 行为收紧（拒绝非法输入提前暴露）；统一消息格式 `"... must be finite: " + v`

- [ ] **Step 1: 五模型 NaN/∞ 拒绝**

每个模型在数值入口处加检查（Candle 在构造器最先、BoxPlotData.add 六参逐一、ChartZoom.setRange 两参、CalendarHeatmapData.put、HeatmapData 构造逐元素查 ∞）:

```java
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            throw new IllegalArgumentException("value must be finite: " + v);
        }
```

（私有辅助可各文件内联；不建共享工具类——五个类分属不同语义域，YAGNI。）

各 selfCheck 追加：

```java
        // V5 T1：NaN/∞ 统一拒绝
        double[] bads = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double bad : bads) {
            boolean threw = false;
            try { /* 对应构造/方法(bad) */ } catch (IllegalArgumentException e) {
                threw = e.getMessage().contains("must be finite");
            }
            assert threw : "非有限值应抛 must be finite, got " + bad;
        }
```

（HeatmapData 元素级：`{1d, Double.POSITIVE_INFINITY}` → IAE；`{1d, Double.NaN}` 仍为空格不抛——两者都断言。）

- [ ] **Step 2: 退化域设防（candle/box）**

`AstCandlestickChart.domainForTest`（全等值时 pad=0）：dmax−dmin < 1e-12 → `return new double[]{dmin, dmin + 1d};`（AstWaterfallChart `hi=lo+1` 先例）。`AstBoxPlotChart` 同改。各 selfCheck 补：全等值数据渲染不抛异常 + Y 轴刻度文字有像素（左缘不裁——采样绘图区左侧 labelTextColor 带内存在文字色像素）。

- [ ] **Step 3: 验证**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.chart.Candle
java -ea -cp out org.swelement.chart.BoxPlotData
java -ea -cp out org.swelement.chart.ChartZoom
java -ea -cp out org.swelement.chart.CalendarHeatmapData
java -ea -cp out org.swelement.chart.HeatmapData
java -ea -cp out org.swelement.ui.AstCandlestickChart
java -ea -cp out org.swelement.ui.AstBoxPlotChart
```
Expected: 全 OK。**既有断言回归注意**：ChartZoom selfCheck 的 NaN 相关断言如有（T7 无）；HeatmapData 既有 ∞ 相关断言若与 ∞ 拒绝冲突（V3 T3 曾用 POSITIVE_INFINITY 数据测雷达，但 HeatmapData 自检若无 ∞ 用例则无冲突；若有，改用大有限值）——更新并在报告说明。

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/chart/Candle.java src/org/swelement/chart/BoxPlotData.java src/org/swelement/chart/ChartZoom.java src/org/swelement/chart/CalendarHeatmapData.java src/org/swelement/chart/HeatmapData.java src/org/swelement/ui/AstCandlestickChart.java src/org/swelement/ui/AstBoxPlotChart.java
git commit -m "fix(chart): NaN/∞ 统一拒绝与退化域设防——库级批次①②（可视化 V5 T1）"
```

---

### Task 2: 库级批次③④⑤——zoom 契约 + menuGroup 常量 + selfcheck 去重

**Files:**
- Modify: `src/org/swelement/ui/AstChart.java`（supportsZoom 钩子 + setZoomEnabled 校验 + javadoc）
- Modify: `src/org/swelement/ui/AstLineChart.java` / `AstScatterChart.java` / `AstCandlestickChart.java`（覆写 supportsZoom=true）
- Modify: `src/org/swelement/demo/AstChartDemo.java`（MENU_* 常量）
- Modify: `run-checks.bat` / `build.bat`（selfcheck 去重）

**Interfaces:**
- Produces:
  - `protected boolean supportsZoom()`（AstChart 默认 false；Line/Scatter/Candlestick 覆写 true）
  - `setZoomEnabled(true)` 对 `!supportsZoom()` 抛 `IllegalArgumentException("zoom not supported by this chart type (supported: line, scatter, candlestick)")`

- [ ] **Step 1: supportsZoom 钩子**

AstChart:

```java
    /** 是否支持 dataZoom（默认 false；支持者覆写返回 true——当前消费方：折线/散点/K 线）。 */
    protected boolean supportsZoom() { return false; }

    public void setZoomEnabled(boolean b) {
        if (b && !supportsZoom()) {
            throw new IllegalArgumentException(
                    "zoom not supported by this chart type (supported: line, scatter, candlestick)");
        }
        // 既有实现不变
    }
```

三个消费子类各加 `@Override protected boolean supportsZoom() { return true; }`。
各子类 selfCheck 补：折线/散点/K 线 setZoomEnabled(true) 不抛；AstBarChart selfCheck 补 setZoomEnabled(true) 抛 IAE 断言（代表性不支持者）。

- [ ] **Step 2: menuGroup 常量化**

AstChartDemo:

```java
    static final String MENU_BASIC = "基础图表";
    static final String MENU_POLAR = "极坐标";
    static final String MENU_STAT = "分布统计";
    static final String MENU_HEAT = "热力日历";
    static final String MENU_INTEGRATED = "集成展示";
```

PageSpec 注册与（若 buildMenuBar 有字面分组判断）全部改用常量；selfCheck 补「注册表 menuGroup 值 ∈ 五常量」断言。

- [ ] **Step 3: selfcheck 去重**

run-checks.bat：删除步号 109/118/125 三处 `AstChartDemo --selfcheck`（行 457/493/521 附近——先 grep 实况），保留末位 133；其后步号顺移（109 之后全部 −1）；分母 133→130 全文件替换。build.bat 删除 V2/V3 扩展块中的重复 Demo 项（保留 V4 块一处）。

- [ ] **Step 4: 验证**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstChart
java -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
cmd //c run-checks.bat
```
Expected: 全 OK；run-checks `ALL 130 CHECKS PASSED`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstChart.java src/org/swelement/ui/AstLineChart.java src/org/swelement/ui/AstScatterChart.java src/org/swelement/ui/AstCandlestickChart.java src/org/swelement/ui/AstBarChart.java src/org/swelement/demo/AstChartDemo.java run-checks.bat build.bat
git commit -m "fix(ui): zoom 消费方契约/menuGroup 常量化/selfcheck 去重——库级批次③④⑤（可视化 V5 T2）"
```

---

### Task 3: TreemapNode + Squarify

**Files:**
- Create: `src/org/swelement/chart/TreemapNode.java`
- Create: `src/org/swelement/chart/Squarify.java`

**Interfaces:**
- Produces:
  - `TreemapNode.leaf(String name, double value)`（name 非空、value > 0 有限 IAE）；`group(String name, List<TreemapNode> children)`（children 非空 IAE）；`getName/getValue/getChildren/isLeaf`（group 值=子值和；不可变）
  - `Squarify.layout(TreemapNode root, double w, double h)` → `List<Rect>`（w/h ≤0 或总值为 0 IAE）；`Rect{getX/getY/getW/getH/getNode/getPath()int[]}`（path[0]=顶层子树序号链）
  - squarify 算法：子节点按值降序；逐「行」填充——向当前行加入下一节点若最差纵横比不劣化，否则定型当前行（沿容器短边排布）并递归剩余区域；**同层兄弟为分组节点时递归其子域**（分组矩形内再 squarify，叶子 path 记完整链）
  - selfCheck：面积守恒（Σ叶面积 = w×h，1e-6）、纵横比 ≤2（常规树 [100,60,30,...,5]）、单叶满铺、两级树递归、退化（叶值悬殊 10000:1 不抛）、IAE（负值/null/空 children/零总值）

- [ ] **Steps**: 骨架+selfCheck → RED → 实现 → GREEN → 提交 `feat(chart): TreemapNode/Squarify 树图布局（可视化 V5 T3）`

---

### Task 4: AstTreemap

**Files:**
- Create: `src/org/swelement/ui/AstTreemap.java`

**Interfaces:**
- Consumes: T3；AstDisplayComponent（theme/anim/createGraphics/assertContrast/selfCheck）；ChartPalette
- Produces:
  - `AstTreemap(TreemapNode root)`（null IAE）；`setRoot(TreemapNode)`；`drillDown(int... path)`（相对当前根；非法路径 IAE）；`drillUp()`
  - 包私有 `List<Squarify.Rect> currentRectsForTest()`

- [ ] **Step 1: 完整文件（paintComponent 桩 + selfCheck 完整）→ RED → 实现 → GREEN → 提交**

绘制语义：当前根（初始 root；下钻后为子树）经 `Squarify.layout(current, w−2×pad, h−2×pad)` 平移绘制；叶色 = `palette().seriesColor(path[0])`（顶层子树着色，下钻后按子树内序重排——保持色相对比）；矩形 1px 间隙（stroke 背景色描边即可）；标签（名称 + 值 formatTick）在 rect 宽高 ≥ 2×caption 行高时显示（labelTextColor 本地策略，先例 AstHeatmap）；hover 叶子 → tooltip「路径名链： 值」；点击有子节点的叶子 → drillDown（"fade" 通道 alpha 渐入重布局）；drillUp 恢复父级（栈）。

selfCheck：叶子像素（首叶=色板色）、两级下钻（点击后子叶出现）、drillUp 恢复、标签条件（大矩形有文字像素/微小矩形无）、hover、IAE（非法路径）、super 无（非 AstChart 子类则自含）；构造/断言禁动画区；反向验证（下钻后仍画旧根 → 真实 AssertionError → 还原）。

- [ ] **提交**: `feat(ui): AstTreemap 矩形树图——squarify着色/标签/hover/下钻（可视化 V5 T4）`

---

### Task 5: SankeyData

**Files:**
- Create: `src/org/swelement/chart/SankeyData.java`

**Interfaces:**
- Produces:
  - `addNode(String)`（null/空串/重复 IAE）；`addLink(String src, String dst, double value)`（节点未命中/值 ≤0 或非有限/自环 src==dst IAE；**成环 DFS 检测** IAE "would create a cycle"）；`getNodes()`（不可变）；`getLinks()`（不可变 `List<Link>`，`Link{getSrc/getDst/getValue}` 不可变）；`nodeThroughput(String)`（入流+出流；未命中 IAE）；`int nodeCount()/linkCount()`
  - listener 同 ChartData 风格（`SankeyDataListener.dataChanged()`）
  - selfCheck：建图/查吞吐、五组 IAE（重复节点/null/未命中/自环/负值）、**成环**（A→B 后 B→A 抛）、无环多级链合法、listener、不可变视图

- [ ] **Steps**: 桩+selfCheck → RED → 实现（成环 DFS：从 dst 沿既有链接向 src 反向遍历）→ GREEN → 提交 `feat(chart): SankeyData 桑基数据模型——无环校验/吞吐（可视化 V5 T5）`

---

### Task 6: SankeyLayout

**Files:**
- Create: `src/org/swelement/chart/SankeyLayout.java`

**Interfaces:**
- Produces:
  - `static Result layout(SankeyData data, double width, double height, double nodeWidth, double gap)`（参数 ≤0 IAE；数据空 IAE）
  - `Result{Point2D.Double nodePosition(String), double nodeHeight(String), List<Segment> linkSegments()}`；`Segment{double sx, sy0, sy1, tx, ty0, ty1, width}`（源/目标侧上下沿 y）
  - 算法（spec §5.2）：列分层（无入边=列 0，其余=最长路径深度，经拓扑序 DP）；同列排序初始按名称、重心松弛 3 轮（每节点移向相邻列连线重心均值）；节点高 = throughput/maxThroughput × (height − gaps)；连线在节点侧的偏移按该节点各连线值比例分配（宽 = value/nodeThroughput(src) × nodeHeight(src)）
  - selfCheck：守恒（每节点 Σ入带宽=Σ出带宽=节点高，1e-6）、同列无重叠（排序后 y 递增）、x 严格分层（col 差 = nodeWidth+gap 倍数）、单链/单节点退化、IAE

- [ ] **Steps**: 骨架+selfCheck → RED → 实现 → GREEN → 提交 `feat(chart): SankeyLayout 布局——列分层/重心松弛/流量守恒（可视化 V5 T6）`

---

### Task 7: AstSankey

**Files:**
- Create: `src/org/swelement/ui/AstSankey.java`

**Interfaces:**
- Consumes: T5/T6；AstDisplayComponent；ChartPalette；ScreenLayer
- Produces:
  - `AstSankey(SankeyData data)`（null IAE）；`setSankeyData`
  - 包私有 `SankeyLayout.Result lastLayoutForTest()`

- [ ] **Step 1: 完整文件（paintComponent 桩 + selfCheck 完整）→ RED → 实现 → GREEN → 提交**

绘制语义：`SankeyLayout.layout(data, w−2pad, h−2pad, NODE_W(14), gap 8)` 平移绘制；节点矩形（色板按序 fillBlank 描边 1px）；节点名标签（首列右侧、末列左侧、中列右侧，caption/labelTextColor 本地策略）；连线三次贝塞尔（`Curve2D`——手绘 Path2D：moveTo(sx, syMid)，ctrl (midX, syMid)/(midX, tyMid)，lineTo(tx, tyMid) 沿带宽描边——**粗线用填充带**：上下沿各一条贝塞尔路径围合填充，源色 alpha 0.35）；hover：节点（名称+吞吐）与连线（x 中点处 y 落在带宽内 → src → dst： 值）；"fade" 通道。

selfCheck：节点像素（首节点=色板 0）、连线像素（中点采样 alpha 门限 ≥40，源色混合）、标签、hover 节点与连线、布局守恒（lastLayoutForTest 复算）、IAE、禁动画区；反向验证（连线宽计算破坏 → 连线像素断言真实 AssertionError → 还原）。

- [ ] **提交**: `feat(ui): AstSankey 桑基图——贝塞尔流量连线/hover/布局（可视化 V5 T7）`

---

### Task 8: Brush 框选刷选（基类）

**Files:**
- Modify: `src/org/swelement/ui/AstChart.java`

**Interfaces:**
- Produces:
  - `public interface BrushListener { void brushSelected(List<Integer> pointIndices, List<double[]> selectedPoints); void brushCleared(); }`（AstChart 内嵌接口）
  - `setBrushEnabled(boolean)/isBrushEnabled()`（默认 false；与 zoom 并存——**brush 拖拽期间优先于 zoom band 命中**）
  - `addBrushListener/removeBrushListener(BrushListener)`
  - `protected void fireBrushSelected(List<Integer>, List<double[]>)`（子类回调入口）
  - `protected Rectangle brushRectForTest()`（自检）
  - 常量 BRUSH_FILL_ALPHA=0.15f
  - 交互：mousePressed（plot 内且非 zoomBand 且 brushEnabled）→ 开始选区并抑制 zoom/图例；mouseDragged 更新选区矩形 + repaint；mouseReleased → 子类 `hitTest(Point topLeft, Point bottomRight)`（新抽象：`protected abstract List<Integer> hitTestBrush(Rectangle selection)`——散点返回点索引、折线返回类目索引；**三处消费方 T9 实现**）→ fireBrushSelected（同步收集 selectedPoints 由子类 hitTest 的重载 `hitTestBrushDetails` 或由 fire 前调 `protected List<double[]> brushPoints(List<Integer>)` 抽象）；选区外单击 → `brushCleared()` 全员回调。
  - 绘制：paintComponent 末尾 `paintBrushSelection(g2)`（primary alpha 0.15 填充 + borderBase 虚线边框——dash {4,3}）

- [ ] **Step 1: 基类集成（接线以源码实况为准；press/drag/release 链在 zoom 判定之后、图例之前）**

selfCheck（基类，匿名桩实现 hitTestBrush 返回固定索引）：① 选区绘制（拖拽后选区矩形内出现 primary 混合像素）；② release 回调触发（listener 计数+参数）；③ 选区外单击 → brushCleared；④ brush 拖拽期间 zoom 拖动不触发（先 press 选区内→drag→release，zoom.getEnd() 不变）；⑤ brushEnabled=false 时行为与现状一致（回归）；反向验证（hitTest 破坏 → 回调参数断言真实 AssertionError → 还原）。禁动画区；全量 build.bat 回归（基类改动，14 组件）。

- [ ] **提交**: `feat(ui): AstChart 框选刷选——选区绘制/BrushListener/zoom并存（可视化 V5 T8）`

---

### Task 9: Brush 消费（散点/折线）+ Demo 新页

**Files:**
- Modify: `src/org/swelement/ui/AstScatterChart.java`（hitTestBrush：选区内点索引+坐标）
- Modify: `src/org/swelement/ui/AstLineChart.java`（hitTestBrush：选区覆盖类目索引+坐标）
- Modify: `src/org/swelement/demo/AstChartDemo.java`（treemap/sankey 两页注册 + 散点页 brush 开关）

**Interfaces:**
- Produces: 两子类 `hitTestBrush` 实现（zoom 窗口子集下按**绝对索引**返回——T8 一致性纪律）；Demo treemap 页（两层树 + 下钻提示）、sankey 页（能量流样本：源→中间→目标三列）、散点页 brush 开关（AstSwitch + listener 打印选中数到 JLabel——Demo 演示回调）

- [ ] **Step 1: 消费实现 + Demo**

散点 hitTestBrush：遍历可见点（zoom 裁剪后），`selection.contains(px, py)` 收集绝对索引与坐标。折线：类目带中心落在选区 x 区间内即命中。各 selfCheck 补：拖拽（dispatchEvent 序列）覆盖已知点 → listener 收到正确索引；基类全量回归。

- [ ] **Step 2: 验证**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstScatterChart
java -ea -cp out org.swelement.ui.AstLineChart
java -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
```
Expected: 全 OK（Demo 16 页×明暗=32 项）。

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/ui/AstScatterChart.java src/org/swelement/ui/AstLineChart.java src/org/swelement/demo/AstChartDemo.java
git commit -m "feat(ui): 散点/折线框选消费与Demo树图桑基页（可视化 V5 T9）"
```

---

### Task 10: 文档、登记与全量接入

**Files:**
- Create: `docs/components/treemap.md`、`docs/components/sankeychart.md`
- Modify: `README.md`（2 行 + brush/库级说明）、`build.bat`、`run-checks.bat`、`progress.md`

**Interfaces:**
- Consumes: T3-T9 全部公开 API（示例逐字一致且可运行）

- [ ] **Step 1: 2 篇文档**（写前 grep 源码核对签名）

treemap.md 示例:

```java
import java.util.Arrays;

TreemapNode tree = TreemapNode.group("销售",
        Arrays.asList(
                TreemapNode.group("华东", Arrays.asList(
                        TreemapNode.leaf("上海", 120), TreemapNode.leaf("杭州", 80))),
                TreemapNode.group("华北", Arrays.asList(
                        TreemapNode.leaf("北京", 95), TreemapNode.leaf("天津", 55)))));
AstTreemap treemap = new AstTreemap(tree);
```

sankeychart.md 示例:

```java
SankeyData data = new SankeyData();
data.addNode("煤炭"); data.addNode("风电"); data.addNode("电网"); data.addNode("用户");
data.addLink("煤炭", "电网", 300);
data.addLink("风电", "电网", 150);
data.addLink("电网", "用户", 450);
AstSankey sankey = new AstSankey(data);
```

- [ ] **Step 2: README 2 行**（SankeyChart/Sankey 系、Treemap 按字母序落位——grep 邻行核对）+ 库级变更注记（NaN 拒绝为破坏性收紧，progress 注明）

- [ ] **Step 3: bat 接入**

build.bat（Docs consistency 前）追加 7 项：TreemapNode/Squarify/SankeyData/SankeyLayout/AstTreemap/AstSankey/AstChartDemo --selfcheck。run-checks.bat：当前最大步号 130（T2 去重后），追加 7 项步号 131-137、分母 130→137 全文件替换。

- [ ] **Step 4: progress.md V5 段**（库级五件/两新图/brush/Demo/文档；V6 留对数分位色标/雷达负值/3D/色板覆写 API；**破坏性变更注记**：NaN 拒绝）

- [ ] **Step 5: 全量验证**

```bash
cmd //c build.bat
cmd //c run-checks.bat
```
Expected: BUILD OK + `ALL 137 CHECKS PASSED`。

- [ ] **Step 6: 提交**

```bash
git add docs/components/treemap.md docs/components/sankeychart.md README.md build.bat run-checks.bat progress.md
git commit -m "docs(chart): 可视化 V5 两篇文档与 README/bat/progress 全量接入（可视化 V5 T10）"
```

---

## 计划自审记录（writing-plans Self-Review）

1. **Spec 覆盖**：spec §3.1→T1；§3.2→T1；§3.3→T2；§3.4→T2；§3.5→T2；§4→T3/T4；§5→T5/T6/T7；§6→T8/T9；§7→各任务；§8 清单→T9/T10；§10 风险（Sankey 稠密/Squarify 悬殊/brush-zoom 并存/NaN 破坏性）均落对应任务说明。
2. **占位符扫描**：无 TBD/TODO；T4/T7 组件采用「绘制语义 + 骨架接线」粒度（AstHeatmap/AstFunnel 完整参照先例）；T8 基类交互接线以源码实况为准（V4 T8 同款授权）。
3. **类型一致性**：`BrushListener` 内嵌 AstChart（T8 定义/T9 消费）；`hitTestBrush(Rectangle)` 抽象由散点/折线实现；Squarify.Rect.getPath→AstTreemap 着色/下钻；SankeyLayout.Result→AstSankey 消费；found 极值/快照遍历先例延续。
4. **历轮教训内建**：禁动画区断言；paint/locate 一致性（brush 命中与绘制同区）；stagger 归一先例；NaN 统一消息格式；并发会话防护；示例可运行。
